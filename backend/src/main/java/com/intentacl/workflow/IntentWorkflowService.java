package com.intentacl.workflow;

import com.intentacl.adapter.ControllerAdapter;
import com.intentacl.adapter.ControllerException;
import com.intentacl.adapter.ControllerRule;
import com.intentacl.adapter.RyuRuleMapper;
import com.intentacl.conflict.Conflict;
import com.intentacl.conflict.ConflictContext;
import com.intentacl.conflict.ConflictDetector;
import com.intentacl.conflict.ConflictReport;
import com.intentacl.conflict.ConflictType;
import com.intentacl.context.NetworkContext;
import com.intentacl.rule.Action;
import com.intentacl.rule.AclRule;
import com.intentacl.translation.TranslationResult;
import com.intentacl.translation.TranslationService;
import com.intentacl.validation.CandidateRule;
import com.intentacl.validation.RuleOperation;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Niyet ve iş akışı yöneticisi (YB-04): niyetten değişiklik kümesi üretir, uzman kararını işler ve
 * onaylanan kümeyi ağa uygular.
 *
 * <p>Akış: ağ okunur → niyet çevrilir (YB-07, silme niyetlerinde ağdaki kurallar modele verilir) →
 * çakışma denetimi her anahtar için ayrı yapılır (YB-09) → engelleyici çakışma varsa küme
 * {@link ChangeSetStatus#BLOCKED}, yoksa {@link ChangeSetStatus#PENDING_APPROVAL} olur. Onayda ağ
 * yeniden okunur ve denetim yinelenir; ancak ondan sonra uygulanır.
 *
 * <p>Uygulama sırası, geçiş sırasında korunan trafiğin kısa süreliğine bile kesilmemesi içindir:
 * önce ret kuralları silinir, sonra izin ve ret kuralları eklenir, en son izin kuralları silinir.
 * İlk iki aşamada ağ başlangıç durumundan, son iki aşamada da denetlenmiş son durumdan daha
 * kısıtlayıcı olamaz (izin eklemek ve ret silmek bir paketin kararını yalnızca izne doğru değiştirir).
 * Yani bu sıranın her ara durumu, başlangıçta ve sonda açık olan korunan trafiği açık bırakır.
 *
 * <p>Bir adımda denetleyici hata verirse yapılanlar ters sırayla geri alınır (SRS FR-36). Bir geri alma
 * adımı başarısız olursa geri almaya devam edilmez: kalan durum yine ileri sıranın bir ara durumudur,
 * dolayısıyla korunan trafiği engellemez; devam etmek ise bu güvenceyi bozabilirdi (ör. eski izni geri
 * koyamadan yeni izni silmek). Sonunda ağ yeniden okunur ve kümeden önceki durumla karşılaştırılır.
 *
 * <p>Korunan akış ihlali, ciddiyeti yapılandırmada ne olursa olsun kümeyi engeller.
 *
 * <p>IntentACL'in denetleyiciye yazan tek bileşen olduğu varsayılır. Onayda önce denetleyici
 * hazırlanır, sonra ağ okunur; başka bir yazar bu okuma ile yazma arasında ağı değiştirirse
 * yeniden denetim bunu göremez.
 *
 * <p>Onay ve ret aynı kilitle sıraya sokulur; aynı küme iki kez uygulanamaz. Çeviri uzun sürdüğü
 * için niyet girişi kilitlenmez.
 */
public class IntentWorkflowService {

    /** Niyet metninin en fazla uzunluğu (karakter). İstemi ve bağlam penceresini korur. */
    public static final int MAX_INTENT_LENGTH = 1000;

    private final TranslationService translator;
    private final ControllerAdapter controller;
    private final ConflictDetector detector;
    private final NetworkContext context;
    private final ChangeSetRepository repository;
    private final Clock clock;
    private final Object decisionLock = new Object();

    public IntentWorkflowService(TranslationService translator, ControllerAdapter controller,
                                 ConflictDetector detector, NetworkContext context,
                                 ChangeSetRepository repository, Clock clock) {
        this.translator = Objects.requireNonNull(translator, "translator");
        this.controller = Objects.requireNonNull(controller, "controller");
        this.detector = Objects.requireNonNull(detector, "detector");
        this.context = Objects.requireNonNull(context, "context");
        this.repository = Objects.requireNonNull(repository, "repository");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    /**
     * Niyeti çevirip değişiklik kümesi üretir ve saklar.
     *
     * @throws WorkflowException.InvalidInput metin boşsa ya da çok uzunsa
     * @throws ControllerException            ağ okunamazsa; ağın durumu bilinmeden çakışma denetimi
     *                                        yapılamayacağı için küme üretilmez
     */
    public ChangeSet submit(String intent, String submittedBy) {
        String text = required(intent, "Niyet metni");
        if (text.length() > MAX_INTENT_LENGTH) {
            throw new WorkflowException.InvalidInput("Niyet metni en fazla " + MAX_INTENT_LENGTH
                    + " karakter olabilir (" + text.length() + " karakter yazıldı)");
        }
        String who = required(submittedBy, "Niyeti giren");
        NetworkSnapshot network = NetworkSnapshot.of(controller.listRules());
        TranslationResult result = translator.translate(text, context.inventory(),
                network.toIr(context.inventory()));
        Instant now = clock.instant();
        TranslationSummary summary = TranslationSummary.of(result);

        ChangeSetStatus status;
        String detail;
        List<PlannedChange> changes = List.of();
        ConflictReport report = new ConflictReport(List.of());
        switch (result.outcome()) {
            case AMBIGUOUS -> {
                status = ChangeSetStatus.NEEDS_CLARIFICATION;
                detail = "Niyet kurala çevrilemeyecek kadar belirsiz. Modelin sorusu: "
                        + summary.question() + " Niyeti netleştirip yeniden girin.";
            }
            case FAILED -> {
                status = ChangeSetStatus.TRANSLATION_FAILED;
                detail = summary.failure();
            }
            default -> {
                changes = plan(result.rules(), network);
                report = detect(changes, network);
                status = blocks(report) ? ChangeSetStatus.BLOCKED : ChangeSetStatus.PENDING_APPROVAL;
                detail = describeReport(report);
            }
        }
        return repository.save(new ChangeSet(0, text, who, now, now, status, detail, summary, changes, report,
                null, List.of()));
    }

    /**
     * Uzman onayı: ağı yeniden okur, denetimi yineler ve kümeyi uygular.
     *
     * @return son durumu {@link ChangeSetStatus#APPLIED}, {@link ChangeSetStatus#APPLY_FAILED},
     *         {@link ChangeSetStatus#BLOCKED} ya da {@link ChangeSetStatus#OUTDATED} olan küme
     * @throws ControllerException denetleyici hazırlanamaz ya da ağ okunamazsa; ağa hiçbir şey
     *                             yazılmamıştır ve küme değişmeden onay bekler (yeniden denenebilir)
     */
    public ChangeSet approve(long id, String actor, String note) {
        String who = required(actor, "Onaylayan");
        synchronized (decisionLock) {
            ChangeSet cs = require(id);
            if (!cs.status().canBeApproved()) {
                throw new WorkflowException.InvalidTransition("Değişiklik kümesi #" + id + " " + cs.status()
                        + " durumunda; yalnızca onay bekleyen (PENDING_APPROVAL) bir küme onaylanabilir");
            }
            controller.prepare();
            NetworkSnapshot network = NetworkSnapshot.of(controller.listRules());
            Instant now = clock.instant();
            cs = cs.withDecision(new Decision(true, who, note, now));

            List<String> changed = changedDeleteTargets(cs.changes(), network);
            if (!changed.isEmpty()) {
                return repository.save(cs.transition(ChangeSetStatus.OUTDATED,
                        "Küme hazırlandıktan sonra ağ değişti: " + String.join("; ", changed)
                                + ". Hiçbir değişiklik uygulanmadı; niyeti yeniden girin.", now));
            }
            ConflictReport report = detect(cs.changes(), network);
            cs = cs.withConflicts(report);
            if (blocks(report)) {
                return repository.save(cs.transition(ChangeSetStatus.BLOCKED,
                        "Onay sırasında ağ yeniden okundu ve engelleyici çakışma bulundu; hiçbir değişiklik "
                                + "uygulanmadı (SRS FR-22).", now));
            }
            return repository.save(apply(cs, network, now));
        }
    }

    /**
     * Uzman reddi. Engelleyici çakışması olan kümeler de reddedilerek kapatılır.
     *
     * @param reason zorunlu gerekçe
     */
    public ChangeSet reject(long id, String actor, String reason) {
        String who = required(actor, "Reddeden");
        String why = required(reason, "Ret gerekçesi");
        synchronized (decisionLock) {
            ChangeSet cs = require(id);
            if (!cs.status().canBeRejected()) {
                throw new WorkflowException.InvalidTransition("Değişiklik kümesi #" + id + " " + cs.status()
                        + " durumunda; yalnızca onay bekleyen ya da engellenmiş bir küme reddedilebilir");
            }
            Instant now = clock.instant();
            return repository.save(cs.withDecision(new Decision(false, who, why, now))
                    .transition(ChangeSetStatus.REJECTED, "Uzman reddetti: " + why, now));
        }
    }

    public ChangeSet get(long id) {
        return require(id);
    }

    /** Bütün kümeler, en yeni önce; {@code status} verilirse yalnızca o durumdakiler. */
    public List<ChangeSet> list(ChangeSetStatus status) {
        return repository.findAll().stream().filter(cs -> status == null || cs.status() == status).toList();
    }

    /** Ağdaki kurallar, şu an denetleyiciden okunarak. */
    public NetworkSnapshot network() {
        return NetworkSnapshot.of(controller.listRules());
    }

    public NetworkContext context() {
        return context;
    }

    // ------------------------------------------------------------------ planlama ve denetim

    private static List<PlannedChange> plan(List<CandidateRule> candidates, NetworkSnapshot network) {
        List<PlannedChange> changes = new ArrayList<>();
        for (CandidateRule c : candidates) {
            if (c.isDelete()) {
                Integer target = c.deleteTargetIndex();
                if (target == null || target >= network.groups().size()) {
                    throw new IllegalStateException("Silme hedefi çözülmemiş: " + c.rule().describe());
                }
                NetworkSnapshot.RuleGroup group = network.groups().get(target);
                changes.add(new PlannedChange(RuleOperation.DELETE, group.rule(), c.sourceName(),
                        c.destinationName(), c.portName(), c.rationale(), group.controllerIds()));
            } else {
                changes.add(new PlannedChange(RuleOperation.ADD, c.rule(), c.sourceName(), c.destinationName(),
                        c.portName(), c.rationale(), List.of()));
            }
        }
        return changes;
    }

    /**
     * Çakışma denetimi her anahtar için ayrı yapılır: bir anahtardaki izin kuralı başka bir
     * anahtardaki trafiği korumaz. Aday kurallar bütün anahtarlara yazıldığı için her denetime girer.
     */
    private ConflictReport detect(List<PlannedChange> changes, NetworkSnapshot network) {
        List<AclRule> candidates = changes.stream().filter(c -> !c.isDelete()).map(PlannedChange::rule).toList();
        Set<String> deletedKeys = changes.stream().filter(PlannedChange::isDelete)
                .map(c -> RyuRuleMapper.contentKey(c.rule())).collect(Collectors.toSet());
        List<Conflict> all = new ArrayList<>();
        for (Map.Entry<String, List<AclRule>> e : network.rulesBySwitch().entrySet()) {
            List<AclRule> deleted = e.getValue().stream()
                    .filter(r -> deletedKeys.contains(RyuRuleMapper.contentKey(r))).toList();
            ConflictReport report = detector.detect(
                    new ConflictContext(e.getValue(), candidates, context.protectedFlows(), deleted));
            for (Conflict c : report.conflicts()) {
                if (!all.contains(c)) {
                    all.add(c);
                }
            }
        }
        return new ConflictReport(all);
    }

    /**
     * Silinecek kuralların ağda hâlâ, incelenen anahtarlarda durup durmadığı. Kimlikler değişmiş
     * olabilir (Ryu yeniden başlatıldıysa); içerik ve anahtar kümesi aynıysa sorun yoktur.
     */
    private static List<String> changedDeleteTargets(List<PlannedChange> changes, NetworkSnapshot network) {
        List<String> problems = new ArrayList<>();
        for (PlannedChange c : changes) {
            if (!c.isDelete()) {
                continue;
            }
            var group = network.groupOf(c.rule());
            if (group.isEmpty()) {
                problems.add("silinecek kural ağda artık yok: " + c.rule().describe());
            } else if (!switchesOf(group.get().controllerIds()).equals(switchesOf(c.controllerRuleIds()))) {
                problems.add("silinecek kural artık başka anahtarlarda da duruyor: " + c.rule().describe()
                        + " (incelenen " + c.controllerRuleIds() + ", şimdi " + group.get().controllerIds() + ")");
            }
        }
        return problems;
    }

    private static Set<String> switchesOf(List<String> controllerIds) {
        return controllerIds.stream().map(id -> id.substring(0, Math.max(0, id.indexOf('/'))))
                .collect(Collectors.toSet());
    }

    /**
     * Kümeyi engelleyen rapor: engelleyici ciddiyette bir çakışma ya da, ciddiyeti yapılandırmada
     * düşürülmüş olsa bile, korunan akış ihlali (SRS FR-21, FR-22).
     */
    static boolean blocks(ConflictReport report) {
        return report.hasBlocking() || !report.ofType(ConflictType.PROTECTED_FLOW_VIOLATION).isEmpty();
    }

    private static String describeReport(ConflictReport report) {
        if (blocks(report)) {
            return "Engelleyici çakışma var; küme onaylanamaz (SRS FR-22). Niyeti değiştirip yeniden girin "
                    + "ya da kümeyi reddedin.";
        }
        if (report.isEmpty()) {
            return "Çakışma yok; uzman onayı bekleniyor.";
        }
        return report.conflicts().size() + " engelleyici olmayan çakışma bulundu; uzman onayı bekleniyor.";
    }

    // ------------------------------------------------------------------ uygulama

    /** Geri alma adımı: ne yaptığı ve nasıl yapıldığı. */
    private record Undo(String description, Runnable action) {
    }

    private ChangeSet apply(ChangeSet cs, NetworkSnapshot network, Instant now) {
        List<String> log = new ArrayList<>();
        Deque<Undo> undo = new ArrayDeque<>();
        int applied = 0;
        try {
            for (PlannedChange c : ofKind(cs.changes(), true, Action.DENY)) {
                applied += deleteGroup(network.groupOf(c.rule()).orElseThrow(), log, undo);
            }
            for (Action action : List.of(Action.ALLOW, Action.DENY)) {
                for (PlannedChange c : ofKind(cs.changes(), false, action)) {
                    if (network.groupOf(c.rule()).isPresent()) {
                        // Aynı eşleşme ve öncelikle yeniden eklemek OpenFlow'da var olan girdinin yerine
                        // geçer; geri almada silinirse eski kural da kaybolurdu.
                        log.add("zaten ağda (aynı içerik ve öncelik), eklenmedi: " + c.rule().describe());
                        continue;
                    }
                    List<ControllerRule> created = controller.addRule(c.rule());
                    undo.push(new Undo("eklenen " + c.rule().describe() + " silindi",
                            () -> requireAllDeleted(controller.deleteRules(created))));
                    log.add("eklendi: " + c.rule().describe() + " → "
                            + created.stream().map(ControllerRule::controllerId).toList());
                    applied++;
                }
            }
            for (PlannedChange c : ofKind(cs.changes(), true, Action.ALLOW)) {
                applied += deleteGroup(network.groupOf(c.rule()).orElseThrow(), log, undo);
            }
        } catch (ControllerException e) {
            log.add("HATA: " + e.getMessage());
            List<String> notUndone = rollback(undo, log);
            String verification = verifyRestored(network, log);
            String detail = "Uygulama sırasında denetleyici hatası: " + e.getMessage() + ". "
                    + (notUndone.isEmpty() && verification == null
                    ? "Yapılan değişiklikler geri alındı; ağ yeniden okunarak kümeden önceki durumda olduğu doğrulandı."
                    : "UYARI: ağ kümeden önceki durumuna döndürülemedi, elle denetlenmeli. "
                            + (notUndone.isEmpty() ? "" : "Geri alınamayan adımlar: " + String.join("; ", notUndone)
                            + ". ") + (verification == null ? "" : verification));
            return cs.withApplyLog(log).transition(ChangeSetStatus.APPLY_FAILED, detail.strip(), now);
        }
        return cs.withApplyLog(log).transition(ChangeSetStatus.APPLIED,
                applied + " değişiklik ağa uygulandı.", now);
    }

    private static List<PlannedChange> ofKind(List<PlannedChange> changes, boolean delete, Action action) {
        return changes.stream().filter(c -> c.isDelete() == delete && c.rule().action() == action).toList();
    }

    /** Grubun bütün kopyalarını siler; her kopyanın geri alması onu yalnızca kendi anahtarına koyar. */
    private int deleteGroup(NetworkSnapshot.RuleGroup group, List<String> log, Deque<Undo> undo) {
        for (ControllerRule member : group.members()) {
            controller.deleteRule(member);
            undo.push(new Undo("silinen " + member.describe() + " yeniden eklendi",
                    () -> controller.addRule(member.rule(), member.switchId())));
            log.add("silindi: " + member.describe());
        }
        return 1;
    }

    private static void requireAllDeleted(List<ControllerRule> failed) {
        if (!failed.isEmpty()) {
            throw new ControllerException("silinemeyen kurallar: "
                    + failed.stream().map(ControllerRule::controllerId).toList(), null);
        }
    }

    /**
     * Geri alma adımlarını ters sırayla çalıştırır ve ilk başarısız adımda durur (gerekçesi sınıf
     * açıklamasında). Geri alınamayan ya da hiç denenmeyen adımları döndürür.
     */
    private static List<String> rollback(Deque<Undo> undo, List<String> log) {
        List<String> notUndone = new ArrayList<>();
        while (!undo.isEmpty()) {
            Undo step = undo.pop();
            try {
                step.action().run();
                log.add("geri alındı: " + step.description());
            } catch (ControllerException e) {
                notUndone.add(step.description() + " (" + e.getMessage() + ")");
                log.add("GERİ ALINAMADI: " + step.description() + " (" + e.getMessage() + ")");
                while (!undo.isEmpty()) {
                    Undo skipped = undo.pop();
                    notUndone.add(skipped.description() + " (denenmedi)");
                    log.add("geri alma durduruldu, denenmedi: " + skipped.description());
                }
            }
        }
        return notUndone;
    }

    /**
     * Ağı yeniden okuyup kümeden önceki durumla (anahtar ve içerik olarak; kimlikler değişebilir)
     * karşılaştırır. Aynıysa {@code null}, değilse farkı anlatan metin döner.
     */
    private String verifyRestored(NetworkSnapshot before, List<String> log) {
        List<String> now;
        try {
            now = fingerprint(NetworkSnapshot.of(controller.listRules()));
        } catch (ControllerException e) {
            log.add("doğrulama: ağ yeniden okunamadı (" + e.getMessage() + ")");
            return "Ağ yeniden okunamadığı için durumu doğrulanamadı.";
        }
        List<String> missing = new ArrayList<>(fingerprint(before));
        List<String> extra = new ArrayList<>();
        for (String f : now) {
            if (!missing.remove(f)) {
                extra.add(f);
            }
        }
        if (missing.isEmpty() && extra.isEmpty()) {
            log.add("doğrulama: ağ kümeden önceki durumla aynı");
            return null;
        }
        String diff = "Ağ yeniden okundu ve kümeden önceki durumdan farklı"
                + (missing.isEmpty() ? "" : "; eksik: " + missing) + (extra.isEmpty() ? "" : "; fazla: " + extra) + ".";
        log.add("doğrulama: " + diff);
        return diff;
    }

    private static List<String> fingerprint(NetworkSnapshot snapshot) {
        return snapshot.rules().stream()
                .map(r -> r.switchId() + " " + RyuRuleMapper.contentKey(r.rule()))
                .sorted()
                .toList();
    }

    // ------------------------------------------------------------------ yardımcılar

    private ChangeSet require(long id) {
        return repository.find(id).orElseThrow(() -> new WorkflowException.NotFound(id));
    }

    private static String required(String value, String what) {
        if (value == null || value.isBlank()) {
            throw new WorkflowException.InvalidInput(what + " boş olamaz");
        }
        return value.strip();
    }

}
