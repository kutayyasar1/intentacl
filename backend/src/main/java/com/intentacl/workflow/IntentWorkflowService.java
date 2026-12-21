package com.intentacl.workflow;

import com.intentacl.adapter.ControllerAdapter;
import com.intentacl.adapter.ControllerCallLog;
import com.intentacl.adapter.ControllerException;
import com.intentacl.adapter.ControllerRule;
import com.intentacl.adapter.RyuRuleMapper;
import com.intentacl.conflict.Conflict;
import com.intentacl.conflict.ConflictContext;
import com.intentacl.conflict.ConflictDetector;
import com.intentacl.conflict.ConflictReport;
import com.intentacl.conflict.ConflictType;
import com.intentacl.conflict.ProtectedFlow;
import com.intentacl.conflict.ProtectedFlowCheck;
import com.intentacl.context.Inventory;
import com.intentacl.context.InventoryException;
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
import java.util.Optional;
import java.util.Objects;
import java.util.Set;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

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

    private static final Logger LOG = LoggerFactory.getLogger(IntentWorkflowService.class);
    private static final tools.jackson.databind.ObjectMapper JSON = tools.jackson.databind.json.JsonMapper.builder()
            .build();

    /** Niyet metninin en fazla uzunluğu (karakter). İstemi ve bağlam penceresini korur. */
    public static final int MAX_INTENT_LENGTH = 1000;

    /** Niyeti giren ve karar veren adının en fazla uzunluğu (karakter). */
    public static final int MAX_NAME_LENGTH = 100;

    /** Açılışta yarıda kalmış bulunan kümelerin açıklamasının başı ({@link #recoverInterrupted()}). */
    public static final String INTERRUPTED_DETAIL = "UYARI: IntentACL bu kümeyi ağa uygularken kapandı.";

    private final TranslationService translator;
    private final ControllerAdapter controller;
    private final ConflictDetector detector;
    private final Supplier<NetworkContext> context;
    private final ChangeSetRepository repository;
    private final Clock clock;
    private final boolean separationOfDuties;
    private final Object decisionLock = new Object();

    /** Görevler ayrılığı kapalı kurar. */
    public IntentWorkflowService(TranslationService translator, ControllerAdapter controller,
                                 ConflictDetector detector, NetworkContext context,
                                 ChangeSetRepository repository, Clock clock) {
        this(translator, controller, detector, context, repository, clock, false);
    }

    /**
     * @param separationOfDuties açıksa kimse kendi girdiği niyetten oluşan kümeyi onaylayamaz (SRS FR-30'un
     *                           görevler ayrılığı maddesi; {@code intentacl.auth.separation-of-duties})
     */
    public IntentWorkflowService(TranslationService translator, ControllerAdapter controller,
                                 ConflictDetector detector, NetworkContext context,
                                 ChangeSetRepository repository, Clock clock, boolean separationOfDuties) {
        this(translator, controller, detector, fixed(context), repository, clock, separationOfDuties);
    }

    /**
     * @param context geçerli ağ bağlamını veren kaynak; envanter arayüzden değiştirildiğinde yeni bağlamı verir
     *                (UI-08). Her işlem başında bir kez okunur.
     */
    public IntentWorkflowService(TranslationService translator, ControllerAdapter controller,
                                 ConflictDetector detector, Supplier<NetworkContext> context,
                                 ChangeSetRepository repository, Clock clock, boolean separationOfDuties) {
        this.separationOfDuties = separationOfDuties;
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
        String who = name(submittedBy, "Niyeti giren");
        return repository.save(translate(text, who, "", null));
    }

    /** Niyeti çevirip kaydedilmemiş bir küme üretir; {@code expertFeedback} düzeltme isteğinde doludur. */
    private ChangeSet translate(String text, String who, String expertFeedback, Long revisionOf) {
        NetworkSnapshot network = NetworkSnapshot.of(controller.listRules());
        NetworkContext ctx = context(); // çeviri ve denetim aynı envanterle yapılır
        Inventory inventory = ctx.inventory();
        TranslationResult result = translator.translate(text, inventory, network.toIr(inventory), expertFeedback);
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
                report = detect(changes, network, ctx.protectedFlows());
                status = blocks(report) ? ChangeSetStatus.BLOCKED : ChangeSetStatus.PENDING_APPROVAL;
                detail = describeReport(report);
            }
        }
        return new ChangeSet(0, text, who, now, now, status, detail, summary, changes, report, null, List.of(),
                revisionOf, null);
    }

    /**
     * Uzmanın düzeltme isteği (SRS FR-30): gerekçe, önceki öneriyle birlikte modele geri bildirim olarak
     * verilir ve niyet yeniden çevrilir. Yeni bir küme üretilir (niyeti giren aynı kalır); eski küme
     * {@link ChangeSetStatus#REVISED} olur ve yeni kümeye bağlanır. Çeviri kilitsiz yapılır; bu arada
     * eski kümeye başka bir karar verildiyse yeni küme kaydedilmez.
     *
     * @return yeni küme
     * @throws ControllerException ağ okunamazsa; hiçbir şey kaydedilmez, eski küme değişmez
     */
    public ChangeSet revise(long id, String actor, String reason) {
        String who = name(actor, "Düzeltme isteyen");
        String why = required(reason, "Düzeltme gerekçesi");
        if (why.length() > MAX_INTENT_LENGTH) {
            throw new WorkflowException.InvalidInput("Düzeltme gerekçesi en fazla " + MAX_INTENT_LENGTH
                    + " karakter olabilir");
        }
        ChangeSet old = require(id);
        requireRevisable(old);
        ChangeSet translated = translate(old.intent(), old.submittedBy(), expertFeedback(old, why), old.id());
        ChangeSet fresh = translated.withDetail(who + " düzeltme istedi (#" + old.id() + ": " + why + "). "
                + translated.detail());
        synchronized (decisionLock) {
            ChangeSet current = require(id);
            requireRevisable(current);
            // Çeviri sürerken küme değiştiyse (ör. onayda ağ yeniden okunup BLOCKED oldu) uzman eski hâline
            // bakarak karar vermişti; düzeltme kaydedilmez.
            if (current.status() != old.status() || !current.updatedAt().equals(old.updatedAt())) {
                throw new WorkflowException.InvalidTransition("Değişiklik kümesi #" + id + " düzeltme sürerken değişti ("
                        + current.status() + "); sayfayı yenileyip yeniden karar verin");
            }
            Instant now = clock.instant();
            return repository.saveRevision(fresh, newId -> current.withDecision(new Decision(false, who, why, now))
                    .withRevision(current.revisionOf(), newId)
                    .transition(ChangeSetStatus.REVISED, "Uzman düzeltme istedi: " + why + " Niyet yeniden "
                            + "çevrildi: #" + newId + ".", now));
        }
    }

    private static void requireRevisable(ChangeSet cs) {
        if (cs.revertOf() != null) {
            throw new WorkflowException.InvalidTransition("Değişiklik kümesi #" + cs.id() + " bir geri alma kümesidir; "
                    + "çevrilecek bir niyeti yok. Reddedip #" + cs.revertOf() + " için yeniden geri alma isteyin");
        }
        if (cs.isRemoval()) {
            throw new WorkflowException.InvalidTransition("Değişiklik kümesi #" + cs.id() + " ağ durumu ekranından "
                    + "istenen bir kaldırmadır; çevrilecek bir niyeti yok. Reddedip yeniden isteyin");
        }
        if (!cs.status().canBeRevised()) {
            throw new WorkflowException.InvalidTransition("Değişiklik kümesi #" + cs.id() + " " + cs.status()
                    + " durumunda; yalnızca onay bekleyen ya da engellenmiş bir küme için düzeltme istenebilir");
        }
    }

    /** Modele verilen düzeltme notu: önceki öneri (ara temsil biçiminde) ve uzmanın gerekçesi. */
    private String expertFeedback(ChangeSet old, String why) {
        Inventory inventory = context().inventory();
        List<Map<String, Object>> previous = old.changes().stream().map(c -> {
            Map<String, Object> ir = new java.util.LinkedHashMap<>();
            ir.put(com.intentacl.validation.IrValidator.OPERATION, c.operation().irValue());
            ir.putAll(NetworkSnapshot.toIr(c.rule(), inventory));
            ir.put(com.intentacl.validation.IrValidator.RATIONALE, c.rationale() == null ? "-" : c.rationale());
            return ir;
        }).toList();
        return "UZMAN DÜZELTME İSTEĞİ\n"
                + "Bu isteğin önceki çevirisi ağ uzmanınca onaylanmadı. Önceki öneri:\n"
                + (previous.isEmpty() ? "(kural yok)" : JSON.writeValueAsString(previous)) + "\n"
                + "Uzmanın gerekçesi: " + why + "\n"
                + "Gerekçeyi dikkate alarak İSTEK bölümündeki isteği yeniden çevir; çıktı biçimi aynıdır. "
                + "Önceki öneri onaylanmadı, onu temel alma. Gerekçe isteğin ya da önceki önerinin bir "
                + "kısmıyla çelişiyorsa gerekçe geçerlidir: gerekçenin açık kalsın dediği trafiği engelleyen, "
                + "istemediği kuralı yazma.";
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
        String who = name(actor, "Onaylayan");
        synchronized (decisionLock) {
            ChangeSet cs = require(id);
            if (!cs.status().canBeApproved()) {
                throw new WorkflowException.InvalidTransition("Değişiklik kümesi #" + id + " " + cs.status()
                        + " durumunda; yalnızca onay bekleyen (PENDING_APPROVAL) bir küme onaylanabilir");
            }
            if (separationOfDuties && cs.submittedBy().equals(who)) {
                throw new WorkflowException.NotAllowed("Görevler ayrılığı: " + who + " kendi girdiği niyetten "
                        + "oluşan kümeyi onaylayamaz (#" + id + "); başka bir ağ uzmanı onaylamalı");
            }
            // Bu onaydaki denetleyici çağrıları (geri alma dahil) uygulama kaydında kümeye bağlanır (FR-41)
            try (ControllerCallLog.Scope ignored = ControllerCallLog.changeSet(id)) {
                controller.prepare();
                NetworkSnapshot network = NetworkSnapshot.of(controller.listRules());
                Instant now = clock.instant();
                cs = cs.withDecision(new Decision(true, who, note, now));

                List<String> changed = new ArrayList<>(changedDeleteTargets(cs.changes(), network));
                if (cs.revertOf() != null) {
                    changed.addAll(changedOwners(cs.changes(), cs.revertOf()));
                    changed.addAll(changedRestoreSwitches(cs.changes(), cs.revertOf()));
                }
                if (!changed.isEmpty()) {
                    return repository.save(cs.transition(ChangeSetStatus.OUTDATED,
                            "Küme hazırlandıktan sonra ağ değişti: " + String.join("; ", changed)
                                    + ". Hiçbir değişiklik uygulanmadı; niyeti yeniden girin.", now));
                }
                ConflictReport report = detect(cs.changes(), network, context().protectedFlows());
                cs = cs.withConflicts(report);
                if (blocks(report)) {
                    return repository.save(cs.transition(ChangeSetStatus.BLOCKED,
                            "Onay sırasında ağ yeniden okundu ve engelleyici çakışma bulundu; hiçbir değişiklik "
                                    + "uygulanmadı (SRS FR-22).", now));
                }
                ChangeSet applying = repository.save(cs.transition(ChangeSetStatus.APPLYING,
                        "Onaylandı; değişiklikler ağa uygulanıyor.", now));
                ChangeSet done = apply(applying, network);
                try {
                    return repository.save(done);
                } catch (RuntimeException e) {
                    // Ağ değişti ama sonuç yazılamadı: küme APPLYING'de kalır ve bir sonraki açılışta
                    // APPLY_FAILED yapılır. Gerçek sonucu en azından günlükte bırak.
                    LOG.error("Değişiklik kümesi #{} ağa uygulandı ama sonucu kaydedilemedi. Gerçek sonuç: {} — {}. "
                                    + "Uygulama kaydı: {}", id, done.status(), done.detail(), done.applyLog(), e);
                    throw e;
                }
            }
        }
    }

    /**
     * Uygulanmış bir kümeyi geri alma önerisi (SRS FR-39): kümenin tersini yapan <b>yeni</b> bir küme üretir.
     * Eklenen kurallar silinir, silinen kurallar aynı öncelikle yeniden eklenir. Ters küme de çakışma
     * denetiminden ve uzman onayından geçer; ağ, geri alma da olsa onaysız değişmez. Görevler ayrılığı açıksa
     * geri almayı isteyen uzman ters kümeyi kendisi onaylayamaz.
     *
     * <p>Yalnızca bu kümenin koyduğu kurallar silinir ({@link #ruleOrigins}): küme eklerken aynı içerikte bir
     * kural ağda zaten varsa ("zaten ağda, eklenmedi") ya da kural sonradan başka bir kümeyle silinip yeniden
     * eklendiyse ona dokunulmaz. Ağda artık bulunmayan eklemeler ve ağa yeniden konmuş silmeler atlanır.
     *
     * @return ters küme ({@link ChangeSetStatus#PENDING_APPROVAL} ya da engelleyici çakışmada
     *         {@link ChangeSetStatus#BLOCKED})
     * @throws WorkflowException.InvalidTransition küme uygulanmış değilse ya da geri alınacak bir şey kalmadıysa
     * @throws ControllerException                 ağ okunamazsa; hiçbir şey kaydedilmez
     */
    public ChangeSet revert(long id, String actor) {
        String who = name(actor, "Geri almayı isteyen");
        synchronized (decisionLock) {
            ChangeSet cs = require(id);
            if (cs.status() != ChangeSetStatus.APPLIED) {
                throw new WorkflowException.InvalidTransition("Değişiklik kümesi #" + id + " " + cs.status()
                        + " durumunda; yalnızca ağa uygulanmış (APPLIED) bir küme geri alınabilir");
            }
            List<ControllerRule> all = controller.listRules();
            NetworkSnapshot network = NetworkSnapshot.of(all);
            Set<String> switches = NetworkSnapshot.allRulesBySwitch(all).keySet();
            Map<String, ChangeSet> origins = ruleOrigins();
            List<PlannedChange> inverse = new ArrayList<>();
            List<String> skipped = new ArrayList<>();
            String why = "#" + id + " kümesi geri alınıyor";
            Set<String> deleting = new java.util.HashSet<>();
            for (PlannedChange c : cs.changes()) {
                if (c.isDelete()) {
                    Set<String> were = switchesOf(c.controllerRuleIds());
                    if (network.groupOf(c.rule()).isPresent()) {
                        skipped.add("ağa yeniden konmuş, eklenmedi: " + c.rule().describe());
                    } else if (!were.isEmpty() && !were.containsAll(switches)) {
                        // Geri ekleme bütün anahtarlara yazar; kural yalnızca bazılarındaydı
                        skipped.add("yalnızca " + String.join(", ", new java.util.TreeSet<>(were))
                                + " anahtarındaydı, elle geri eklenmeli: " + c.rule().describe());
                    } else {
                        inverse.add(new PlannedChange(RuleOperation.ADD, c.rule(), c.sourceName(), c.destinationName(),
                                c.portName(), why + " (silinen kural geri eklenir)", List.of()));
                    }
                    continue;
                }
                for (AclRule part : RyuRuleMapper.expand(c.rule())) {
                    Optional<NetworkSnapshot.RuleGroup> inNetwork = network.groupOf(part);
                    ChangeSet origin = origins.get(RyuRuleMapper.contentKey(part));
                    if (inNetwork.isEmpty()) {
                        skipped.add("ağda artık yok: " + part.describe());
                    } else if (origin == null || origin.id() != id) {
                        skipped.add("bu küme koymamış (" + (origin == null ? "IntentACL dışından" : "#" + origin.id())
                                + "), silinmedi: " + part.describe());
                    } else if (deleting.add(RyuRuleMapper.contentKey(part))) { // örtüşen aralıklar bir kez silinir
                        inverse.add(new PlannedChange(RuleOperation.DELETE, inNetwork.get().rule(), c.sourceName(),
                                c.destinationName(), c.portName(), why + " (eklenen kural silinir)",
                                inNetwork.get().controllerIds()));
                    }
                }
            }
            if (inverse.isEmpty()) {
                throw new WorkflowException.InvalidTransition("Değişiklik kümesi #" + id + " için geri alınacak bir "
                        + "şey kalmadı: " + String.join("; ", skipped));
            }
            ConflictReport report = detect(inverse, network, context().protectedFlows());
            ChangeSetStatus status = blocks(report) ? ChangeSetStatus.BLOCKED : ChangeSetStatus.PENDING_APPROVAL;
            Instant now = clock.instant();
            String detail = "Geri alma (SRS FR-39): #" + id + " kümesinin tersi. " + describeReport(report)
                    + (skipped.isEmpty() ? "" : " Atlananlar: " + String.join("; ", skipped) + ".");
            TranslationSummary none = new TranslationSummary(TranslationResult.Outcome.TRANSLATED, null, null, List.of());
            return repository.save(new ChangeSet(0, "#" + id + " kümesini geri al", who, now, now, status, detail, none,
                    inverse, report, null, List.of(), null, null, id));
        }
    }

    /**
     * Ağdaki bir kuralın kaldırılması için LLM'siz değişiklik kümesi üretir. Kural, ağ durumu ekranında
     * seçilir; böylece silinecek kuralın modelin aktif kurallar listesinden bulup kopyalaması gerekmez
     * (yerel modeller bu aramada zayıftır, docs/test-kanitlari.md 5. bölüm). Küme yine çakışma
     * denetiminden ve uzman onayından geçer; ayrım ilkesi açıksa onu isteyen kişi onaylayamaz.
     *
     * @param controllerId ağ durumu ekranındaki kuralın denetleyici kimliği; aynı içerikli kuralın bütün
     *                     anahtarlardaki kopyaları birlikte silinir
     * @param reason       kaldırma gerekçesi (değişiklik kümesinde ve denetim kaydında görünür)
     * @throws WorkflowException.InvalidInput kimlik ağda yoksa ya da gerekçe boş veya çok uzunsa
     * @throws ControllerException            ağ okunamazsa; hiçbir şey kaydedilmez
     */
    public ChangeSet requestRemoval(String controllerId, String actor, String reason) {
        String who = name(actor, "Kaldırmayı isteyen");
        String id = required(controllerId, "Kural kimliği");
        String why = required(reason, "Kaldırma gerekçesi");
        if (why.length() > MAX_NAME_LENGTH * 3) {
            throw new WorkflowException.InvalidInput("Kaldırma gerekçesi en fazla " + MAX_NAME_LENGTH * 3
                    + " karakter olabilir");
        }
        synchronized (decisionLock) {
            NetworkSnapshot network = NetworkSnapshot.of(controller.listRules());
            NetworkSnapshot.RuleGroup group = network.groups().stream()
                    .filter(g -> g.controllerIds().contains(id))
                    .findFirst()
                    .orElseThrow(() -> new WorkflowException.InvalidInput("Ağda '" + id + "' kimlikli bir kural yok "
                            + "(varsayılan politika kaldırılamaz); ağ durumu ekranını yenileyin"));
            Inventory inventory = context().inventory();
            AclRule rule = group.rule();
            PlannedChange removal = new PlannedChange(RuleOperation.DELETE, rule,
                    NetworkSnapshot.nameOf(rule.source(), inventory), NetworkSnapshot.nameOf(rule.destination(), inventory),
                    NetworkSnapshot.portNameOf(rule.protocol(), rule.destinationPort(), inventory), why,
                    group.controllerIds());
            List<PlannedChange> changes = List.of(removal);
            ConflictReport report = detect(changes, network, context().protectedFlows());
            ChangeSetStatus status = blocks(report) ? ChangeSetStatus.BLOCKED : ChangeSetStatus.PENDING_APPROVAL;
            Instant now = clock.instant();
            String intent = ChangeSet.REMOVAL_PREFIX + removal.sourceName() + " → " + removal.destinationName() + " "
                    + rule.protocol().irValue() + "/" + removal.portName() + " (" + rule.action().irValue() + ", öncelik "
                    + rule.priority() + ")";
            String detail = "Ağ durumu ekranından seçilen kuralın kaldırılması (LLM kullanılmadı). Gerekçe: " + why + ". "
                    + describeReport(report);
            TranslationSummary none = new TranslationSummary(TranslationResult.Outcome.TRANSLATED, null, null, List.of());
            return repository.save(new ChangeSet(0, intent, who, now, now, status, detail, none, changes, report, null,
                    List.of(), null, null, null));
        }
    }

    /**
     * Açılışta çağrılır: uygulama {@link ChangeSetStatus#APPLYING} durumundaki bir kümeyi ağa yazarken
     * kapanmışsa küme {@link ChangeSetStatus#APPLY_FAILED} yapılır. Yapılan adımlar uygulama kaydında
     * durur (her adımdan sonra kaydedilir), ama son adımın denetleyiciye ulaşıp ulaşmadığı bilinemez;
     * bu yüzden ağın elle denetlenmesi istenir. Otomatik geri alma yapılmaz: ağın o anki durumu
     * kümeden önceki durumla karşılaştırılamaz (başka bir değişiklik de uygulanmış olabilir).
     *
     * <p>Aynı durum, küme ağa tamamen uygulandığı hâlde sonucu veritabanına yazılamadıysa da oluşur;
     * gerçek sonuç o anda hata günlüğüne yazılır. Bu temkinli taraftadır: uygulanmış bir küme
     * "başarısız, elle denetle" görünür, tersi olmaz. Onaydaki {@code controller.prepare()} çağrısı
     * yalnızca güvenlik duvarını açıp varsayılan izin politikasını kurar; kümeye ait değildir ve
     * yinelenebilir, bu yüzden APPLYING kaydından önce yapılır.
     *
     * @return kapatılan küme sayısı
     */
    public int recoverInterrupted() {
        synchronized (decisionLock) {
            List<ChangeSet> interrupted = list(ChangeSetStatus.APPLYING);
            Instant now = clock.instant();
            for (ChangeSet cs : interrupted) {
                repository.save(cs.withApplyLog(List.of("KESİNTİ: IntentACL bu küme uygulanırken kapandı"))
                        .transition(ChangeSetStatus.APPLY_FAILED, INTERRUPTED_DETAIL
                                + " Uygulama kaydındaki adımlar yapıldı. Kayıtta olmayan adımların yapılıp yapılmadığı "
                                + "bilinmiyor: kayıttaki son adımdan sonraki adım kısmen yapılmış olabilir (ör. port "
                                + "aralığı denetleyicide birden çok kurala bölünür), bir adım kaydedilemediyse "
                                + "sonrakiler de yapılmış olabilir. Ağ elle denetlenmeli.", now));
            }
            return interrupted.size();
        }
    }

    /**
     * Uzman reddi. Engelleyici çakışması olan kümeler de reddedilerek kapatılır.
     *
     * @param reason zorunlu gerekçe
     */
    public ChangeSet reject(long id, String actor, String reason) {
        String who = name(actor, "Reddeden");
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

    /** Görevler ayrılığı açık mı (arayüz onay düğmesini buna göre gösterir). */
    public boolean separationOfDuties() {
        return separationOfDuties;
    }

    /** Kümenin durum geçmişi (denetim izi), en eski önce. */
    public List<StatusEvent> history(long id) {
        require(id);
        return repository.history(id);
    }

    /** Bütün kümeler, en yeni önce; {@code status} verilirse yalnızca o durumdakiler. */
    public List<ChangeSet> list(ChangeSetStatus status) {
        return status == null ? repository.findAll() : repository.findByStatus(status);
    }

    /**
     * Ağdaki kuralların kaynağı: hangi değişiklik kümesi koydu. Anahtar kuralın içeriğidir
     * ({@link RyuRuleMapper#contentKey}); denetleyici numaraları Ryu yeniden başlayınca sıfırlandığı için
     * numaraya bakılmaz. Uygulanmış kümeler uygulanma sırasıyla izlenir: kuralı ilk ekleyen küme kaynak
     * değil, kuralı en son gerçekten kuran küme sayılır (ağda zaten bulunduğu için eklenmeyen kural o kümenin
     * sayılmaz; Ryu yeniden başlayıp kuralları kaybettiyse kuralı yeniden kuran küme yeni kaynaktır; port
     * aralığı ağda port başına durduğu için her port ayrı anahtardır), bir küme kuralı silince kaynak
     * kalkar ve yeniden ekleyen küme yeni kaynak olur. Burada olmayan bir ağ kuralı IntentACL dışından
     * (elle ya da başka bir araçla) konmuştur.
     */
    /** Uygulama kaydında, ağda zaten bulunduğu için eklenmeyen kuralın satırı (ardından kuralın tanımı). */
    static final String ALREADY_PRESENT = "zaten ağda (aynı içerik ve öncelik), eklenmedi: ";

    public Map<String, ChangeSet> ruleOrigins() {
        List<ChangeSet> applied = new ArrayList<>(repository.findByStatus(ChangeSetStatus.APPLIED));
        applied.sort(java.util.Comparator.comparing(ChangeSet::updatedAt).thenComparingLong(ChangeSet::id));
        Map<String, ChangeSet> origins = new java.util.HashMap<>();
        for (ChangeSet cs : applied) {
            for (PlannedChange c : cs.changes()) {
                String key = RyuRuleMapper.contentKey(c.rule());
                if (c.isDelete()) {
                    origins.remove(key);
                } else if (!cs.applyLog().contains(ALREADY_PRESENT + c.rule().describe())) {
                    // Gerçekten kurulan kural: son kuran küme sahiptir (Ryu yeniden başlayıp kuralları
                    // kaybettiyse kuralı yeniden kuran küme). Port aralığı ağda port başına durur; zaten
                    // ağda olan portlar bu kümenin sayılmaz.
                    for (AclRule part : RyuRuleMapper.expand(c.rule())) {
                        if (!cs.applyLog().contains(ALREADY_PRESENT + part.describe())) {
                            origins.put(RyuRuleMapper.contentKey(part), cs);
                        }
                    }
                }
            }
        }
        return origins;
    }

    /** Ağdaki bütün kurallar anahtar başına, varsayılan politika dahil; şu an denetleyiciden okunarak (YB-13). */
    public Map<String, List<AclRule>> allRulesBySwitch() {
        return NetworkSnapshot.allRulesBySwitch(controller.listRules());
    }

    /** Ağdaki kurallar, şu an denetleyiciden okunarak. */
    public NetworkSnapshot network() {
        return NetworkSnapshot.of(controller.listRules());
    }

    /** Geçerli ağ bağlamı. */
    public NetworkContext context() {
        return context.get();
    }

    /**
     * İşlemi onay ve retlerle aynı kilit altında çalıştırır. Envanter bununla değiştirilir: bir onay
     * çakışma denetiminden ağa yazmaya kadar sürerken korunan akışlar değişemez.
     */
    public <T> T exclusively(Supplier<T> action) {
        synchronized (decisionLock) {
            return action.get();
        }
    }

    /**
     * Önerilen bağlamın korunan akışlarını ağdaki ret kurallarına karşı denetler (UI-08). Bir adres
     * değişikliği, ağda zaten duran bir ret kuralının korunan bir akışı kesmesine yol açmamalı. Denetim,
     * değişiklik kümelerindeki gibi tutucudur ({@link ProtectedFlowCheck}).
     *
     * @throws InventoryException.Invalid ağ okunamazsa ya da bir ret kuralı korunan bir akışı kesiyorsa
     */
    public void checkProtectedFlows(NetworkContext proposed) {
        if (proposed.protectedFlows().isEmpty()) {
            return;
        }
        NetworkSnapshot network;
        try {
            network = NetworkSnapshot.of(controller.listRules());
        } catch (ControllerException e) {
            throw new InventoryException.Invalid("Ağdaki kurallar okunamadı, korunan akışlar denetlenemedi; envanter "
                    + "değiştirilmedi: " + e.getMessage());
        }
        Set<String> problems = new java.util.LinkedHashSet<>();
        ProtectedFlowCheck check = new ProtectedFlowCheck();
        for (List<AclRule> rules : network.rulesBySwitch().values()) {
            for (Conflict c : check.check(new ConflictContext(List.of(), rules, proposed.protectedFlows(), List.of()))) {
                AclRule rule = rules.stream().filter(r -> r.id().equals(c.candidateRuleId())).findFirst().orElseThrow();
                String flow = proposed.protectedFlows().stream().filter(f -> f.id().equals(c.otherId()))
                        .map(ProtectedFlow::name).findFirst().orElse(c.otherId());
                problems.add("ağdaki ret kuralı (öncelik " + rule.priority() + ", " + rule.source() + " → "
                        + rule.destination() + ") “" + flow + "” korunan akışını keser");
            }
        }
        if (!problems.isEmpty()) {
            throw new InventoryException.Invalid("Bu değişiklikle " + String.join("; ", problems)
                    + ". Önce o kuralı kaldırın ya da adresi değiştirmeyin.");
        }
    }

    private static Supplier<NetworkContext> fixed(NetworkContext context) {
        Objects.requireNonNull(context, "context");
        return () -> context;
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
    private ConflictReport detect(List<PlannedChange> changes, NetworkSnapshot network,
                                  List<ProtectedFlow> protectedFlows) {
        List<AclRule> candidates = changes.stream().filter(c -> !c.isDelete()).map(PlannedChange::rule).toList();
        Set<String> deletedKeys = changes.stream().filter(PlannedChange::isDelete)
                .map(c -> RyuRuleMapper.contentKey(c.rule())).collect(Collectors.toSet());
        List<Conflict> all = new ArrayList<>();
        for (Map.Entry<String, List<AclRule>> e : network.rulesBySwitch().entrySet()) {
            List<AclRule> deleted = e.getValue().stream()
                    .filter(r -> deletedKeys.contains(RyuRuleMapper.contentKey(r))).toList();
            ConflictReport report = detector.detect(
                    new ConflictContext(e.getValue(), candidates, protectedFlows, deleted));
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

    /**
     * Geri alma kümesi hazırlandıktan sonra silinecek kuralların sahibi değişti mi (SRS FR-39)? Arada kural
     * başka bir kümeyle silinip aynısı yeniden kurulduysa, geri alma o kümenin kuralını silmemelidir.
     */
    private List<String> changedOwners(List<PlannedChange> changes, long revertOf) {
        Map<String, ChangeSet> origins = ruleOrigins();
        List<String> problems = new ArrayList<>();
        for (PlannedChange c : changes) {
            ChangeSet origin = c.isDelete() ? origins.get(RyuRuleMapper.contentKey(c.rule())) : null;
            if (c.isDelete() && (origin == null || origin.id() != revertOf)) {
                problems.add("silinecek kural artık #" + revertOf + " kümesinin değil ("
                        + (origin == null ? "IntentACL dışından" : "#" + origin.id()) + "): " + c.rule().describe());
            }
        }
        return problems;
    }

    /**
     * Geri eklenecek kural bütün anahtarlara yazılır; geri alma hazırlandıktan sonra yeni bir anahtar
     * bağlandıysa kural, eskiden bulunmadığı bir anahtara da yazılırdı.
     */
    private List<String> changedRestoreSwitches(List<PlannedChange> changes, long revertOf) {
        Set<String> switches = NetworkSnapshot.allRulesBySwitch(controller.listRules()).keySet();
        Map<String, Set<String>> were = new java.util.HashMap<>();
        repository.find(revertOf).ifPresent(original -> original.changes().stream().filter(PlannedChange::isDelete)
                .forEach(d -> were.put(RyuRuleMapper.contentKey(d.rule()), switchesOf(d.controllerRuleIds()))));
        List<String> problems = new ArrayList<>();
        for (PlannedChange c : changes) {
            Set<String> on = c.isDelete() ? null : were.get(RyuRuleMapper.contentKey(c.rule()));
            if (on != null && !on.isEmpty() && !on.containsAll(switches)) {
                problems.add("geri eklenecek kural yalnızca " + String.join(", ", new java.util.TreeSet<>(on))
                        + " anahtarındaydı, ağda şimdi başka anahtar da var: " + c.rule().describe());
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

    /**
     * Uygulama kaydı: her satır eklendiğinde küme {@link ChangeSetStatus#APPLYING} durumunda yeniden
     * kaydedilir, böylece uygulama yarıda kapanırsa hangi adımların yapıldığı bilinir. Kayıt
     * yazılamazsa uygulama durdurulmaz: ağa yazmayı yarıda kesmek ağı ara durumda bırakırdı.
     */
    private final class Journal extends ArrayList<String> {
        private final ChangeSet base;

        Journal(ChangeSet base) {
            this.base = base;
        }

        @Override
        public boolean add(String line) {
            super.add(line);
            try {
                repository.save(base.withApplyLog(this));
            } catch (RuntimeException e) {
                LOG.warn("Değişiklik kümesi #{} için uygulama kaydı yazılamadı: {}", base.id(), e.toString());
            }
            return true;
        }
    }

    private ChangeSet apply(ChangeSet cs, NetworkSnapshot network) {
        List<String> log = new Journal(cs);
        Deque<Undo> undo = new ArrayDeque<>();
        int applied = 0;
        try {
            for (PlannedChange c : ofKind(cs.changes(), true, Action.DENY)) {
                applied += deleteGroup(network.groupOf(c.rule()).orElseThrow(), log, undo);
            }
            Set<String> addedNow = new java.util.HashSet<>();
            for (Action action : List.of(Action.ALLOW, Action.DENY)) {
                for (PlannedChange c : ofKind(cs.changes(), false, action)) {
                    // Aynı eşleşme ve öncelikle yeniden eklemek OpenFlow'da var olan girdinin yerine geçer;
                    // geri almada silinirse eski kural da kaybolurdu. Port aralığı ağda port başına durduğu için
                    // her port ayrı denetlenir: yalnızca eksik portlar eklenir.
                    List<AclRule> parts = RyuRuleMapper.expand(c.rule());
                    List<AclRule> present = parts.stream().filter(p -> network.groupOf(p).isPresent()
                            || addedNow.contains(RyuRuleMapper.contentKey(p))).toList();
                    if (present.size() == parts.size()) {
                        log.add(ALREADY_PRESENT + c.rule().describe());
                        continue;
                    }
                    List<AclRule> toAdd = present.isEmpty() ? List.of(c.rule())
                            : parts.stream().filter(p -> !present.contains(p)).toList();
                    present.forEach(p -> log.add(ALREADY_PRESENT + p.describe()));
                    for (AclRule rule : toAdd) {
                        List<ControllerRule> created = controller.addRule(rule);
                        undo.push(new Undo("eklenen " + rule.describe() + " silindi",
                                () -> requireAllDeleted(controller.deleteRules(created))));
                        log.add("eklendi: " + rule.describe() + " → "
                                + created.stream().map(ControllerRule::controllerId).toList());
                        RyuRuleMapper.expand(rule).forEach(p -> addedNow.add(RyuRuleMapper.contentKey(p)));
                    }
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
            return cs.withApplyLog(log).transition(ChangeSetStatus.APPLY_FAILED, detail.strip(), clock.instant());
        }
        return cs.withApplyLog(log).transition(ChangeSetStatus.APPLIED,
                applied + " değişiklik ağa uygulandı.", clock.instant());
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

    private static String name(String value, String what) {
        String v = required(value, what);
        if (v.length() > MAX_NAME_LENGTH) {
            throw new WorkflowException.InvalidInput(what + " en fazla " + MAX_NAME_LENGTH + " karakter olabilir");
        }
        return v;
    }

    private static String required(String value, String what) {
        if (value == null || value.isBlank()) {
            throw new WorkflowException.InvalidInput(what + " boş olamaz");
        }
        if (value.indexOf('\0') >= 0) {
            // Veritabanı metni NUL karakterinde keser; uzunluk denetimi şaşar ve kayıt yarım kalırdı
            throw new WorkflowException.InvalidInput(what + " NUL karakteri içeremez");
        }
        return value.strip();
    }

}
