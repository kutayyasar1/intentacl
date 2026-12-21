package com.intentacl.validation;

import com.intentacl.conflict.ConflictType;
import com.intentacl.conflict.RulePairClassifier;
import com.intentacl.context.Inventory;
import com.intentacl.context.InventoryObject;
import com.intentacl.context.InventoryObjectType;
import com.intentacl.context.ServiceDefinition;
import com.intentacl.rule.AclRule;
import com.intentacl.rule.Action;
import com.intentacl.rule.IpPrefix;
import com.intentacl.rule.PortRange;
import com.intentacl.rule.Protocol;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Şema ve anlam doğrulayıcı (YB-08). LLM çıktısını üç aşamada denetler (SDD 5.4):
 * <ol>
 *   <li>Şemaya uygunluk: zorunlu alanlar, fazladan alan, türler, izin verilen değerler
 *       (Ek A: {@code resources/schema/ara-temsil-v1.schema.json}; SRS FR-15)</li>
 *   <li>Değer denetimleri: CIDR, port, öncelik aralığı, envanter adları (SRS FR-16, FR-05)</li>
 *   <li>Tutarlılık: ICMP/any için port olmaması, hizmet–protokol uyumu, tekrar eden ya da aynı
 *       yanıttaki başka bir kural yüzünden gereksiz kalan kural, denetleyici sınırları (SRS FR-17)</li>
 * </ol>
 * Bütün bulgular tek seferde toplanır. Hata yoksa adlar envanterden adreslere çevrilir
 * (SDD TK-06) ve aday kurallar döndürülür.
 *
 * <p>Girdi, JSON'un Java karşılığıdır: {@code Map}, {@code List}, {@code String}, {@code Number},
 * {@code Boolean}, {@code null}. Ham metin, çeviri hizmetinde Jackson ile bu biçime ayrıştırılır
 * ({@code objectMapper.readValue(text, Object.class)}). LLM çıktısı güvenilmeyen veri kabul edilir
 * (SDD TK-07): yalnızca bu doğrulamadan geçen alanlar kullanılır.
 */
public class IrValidator {

    public static final String STATUS = "durum";
    public static final String QUESTION = "soru";
    public static final String RULES = "kurallar";

    public static final String STATUS_OK = "tamam";
    public static final String STATUS_AMBIGUOUS = "belirsiz";

    public static final String PRIORITY = "oncelik";
    public static final String ACTION = "eylem";
    public static final String SOURCE = "kaynak";
    public static final String DESTINATION = "hedef";
    public static final String PROTOCOL = "protokol";
    public static final String DESTINATION_PORT = "hedef_port";
    public static final String RATIONALE = "gerekce";
    public static final String OPERATION = "islem";

    /** Bir kuraldaki zorunlu alanlar, şemadaki sırayla. */
    public static final List<String> RULE_FIELDS =
            List.of(PRIORITY, ACTION, SOURCE, DESTINATION, PROTOCOL, DESTINATION_PORT, RATIONALE);

    /** Bir kuraldaki isteğe bağlı alanlar. {@code islem} yazılmazsa "ekle" kabul edilir. */
    public static final List<String> OPTIONAL_RULE_FIELDS = List.of(OPERATION);

    /**
     * Silme isteğinde ({@code "islem": "sil"}) yazılması zorunlu olmayan alanlar. Silme bir kuralı tarif eder;
     * yalnızca kaynak ve hedef zorunludur. Yazılmayan alan eşleşmede joker sayılır, öncelik yalnızca aynı tarife
     * uyan birden çok kural arasında seçim için kullanılır (istem v10).
     */
    public static final List<String> DELETE_OPTIONAL_FIELDS =
            List.of(PRIORITY, ACTION, PROTOCOL, DESTINATION_PORT, RATIONALE);

    private static final List<String> ALLOWED_RULE_FIELDS =
            java.util.stream.Stream.concat(RULE_FIELDS.stream(), OPTIONAL_RULE_FIELDS.stream()).toList();

    private static final Set<String> ROOT_FIELDS = Set.of(STATUS, QUESTION, RULES);
    private static final Pattern ADDRESS_LITERAL = Pattern.compile("^[0-9]{1,3}(\\.[0-9]{1,3}){3}(/[0-9]{1,2})?$");
    private static final Pattern PORT_LITERAL = Pattern.compile("^[0-9]{1,5}(-[0-9]{1,5})?$");
    private static final int MAX_TEXT = 500;

    private final ValidationOptions options;

    public IrValidator() {
        this(ValidationOptions.DEFAULTS);
    }

    public IrValidator(ValidationOptions options) {
        this.options = options;
    }

    /**
     * Aktif kurallar bilinmeden doğrular. Silme işlemli kuralların ({@code "islem": "sil"})
     * ağdaki karşılığı aranmaz; {@link CandidateRule#deleteTargetIndex()} boş kalır.
     */
    public ValidationResult validate(Object root, Inventory inventory) {
        return validate(root, inventory, null);
    }

    /**
     * Doğrular ve silme işlemli her kuralın aktif kurallar arasındaki karşılığını bulur
     * (SRS FR-14). Karşılığı olmayan silme isteği hatadır: model ağda olmayan bir kuralı
     * silmeye çalışıyordur, bu da yeniden denemeyle düzeltilebilir (SRS FR-10).
     *
     * @param activeRules ağdaki aktif kurallar, isteme konan ara temsil biçiminde; {@code null}
     *                    ise silme hedefleri aranmaz
     */
    public ValidationResult validate(Object root, Inventory inventory, List<Map<String, Object>> activeRules) {
        ValidationResult result = validateEnvelope(root, inventory);
        if (!result.isValid()) {
            return result;
        }
        if (activeRules != null && result.rules().stream().anyMatch(CandidateRule::isDelete)) {
            result = resolveDeleteTargets(result, inventory, activeRules, root);
            if (result.outcome() != ValidationResult.Outcome.VALID) {
                return result;
            }
        }
        return checkRedundantAdditions(result, activeRules == null ? List.of() : remainingActive(result, inventory,
                activeRules));
    }

    // ------------------------------------------------------------------ küme içi gereksizlik

    /**
     * Aynı yanıttaki iki eklenecek kural aynı eylemli ve biri diğerinin bütün trafiğini kapsıyorsa
     * (arada farklı eylemli bir kural da yoksa) biri hiçbir işe yaramaz. Bu, modelin istenmeyen
     * fazladan bir kural yazdığını gösterir: ör. uzman "yalnızca HTTP engellensin" dediği hâlde
     * HTTP kuralının yanına bütün TCP'yi engelleyen bir kural daha eklemesi. İkisi birlikte onaylansa
     * geniş olan kural istenenden fazlasını keser; bu yüzden hata sayılır ve model yeniden dener.
     * Hangisinin kalacağı modele bırakılır, çünkü doğru olan isteğe göre değişir. Ağdaki bir kuralla
     * gereksizlik ise çakışma denetiminde uyarı olarak kalır: yeni kural bilinçli olarak eskisini
     * genişletiyor olabilir.
     */
    private static ValidationResult checkRedundantAdditions(ValidationResult result, List<AclRule> remainingActive) {
        List<CandidateRule> additions = result.rules().stream().filter(c -> !c.isDelete()).toList();
        if (additions.size() < 2) {
            return result;
        }
        List<AclRule> all = new ArrayList<>(remainingActive);
        additions.forEach(c -> all.add(c.rule()));
        List<ValidationIssue> issues = new ArrayList<>(result.issues());
        boolean found = false;
        for (int i = 0; i < additions.size(); i++) {
            for (int j = i + 1; j < additions.size(); j++) {
                AclRule a = additions.get(i).rule();
                AclRule b = additions.get(j).rule();
                if (RulePairClassifier.classify(a, b, all).filter(t -> t == ConflictType.REDUNDANCY).isPresent()) {
                    found = true;
                    issues.add(ValidationIssue.error(IssueCode.REDUNDANT_RULE, RULES + "[" + indexOf(b.id()) + "]", "",
                            RULES + "[" + indexOf(a.id()) + "] ile aynı eylemde (" + a.action().irValue()
                                    + ") ve biri diğerinin bütün trafiğini kapsıyor; ikisinden biri gereksiz. "
                                    + "Yalnızca isteğin (varsa uzman gerekçesinin) istediği kuralı bırak, "
                                    + "istenmeyen kuralı çıkar"));
                }
            }
        }
        return found ? new ValidationResult(ValidationResult.Outcome.INVALID, issues, List.of(), null) : result;
    }

    /** Ağda kalacak aktif kurallar: adresi çözülebilenler, bu yanıtta silinmesi istenenler hariç. */
    /**
     * Yanıttaki silmeler uygulandıktan sonra ağda kalacak aktif kurallar (çözümlenmiş). Çözümlenemeyen
     * aktif kurallar atlanır; {@code activeRules} {@code null} ise boş liste.
     */
    public List<AclRule> remainingActive(ValidationResult result, Inventory inventory,
                                         List<Map<String, Object>> activeRules) {
        if (activeRules == null) {
            return List.of();
        }
        Set<Integer> deleted = new java.util.HashSet<>();
        for (CandidateRule c : result.rules()) {
            if (c.isDelete() && c.deleteTargetIndex() != null) {
                deleted.add(c.deleteTargetIndex());
            }
        }
        List<AclRule> resolved = resolveActive(activeRules, inventory);
        List<AclRule> remaining = new ArrayList<>();
        for (int i = 0; i < resolved.size(); i++) {
            if (resolved.get(i) != null && !deleted.contains(i)) {
                remaining.add(resolved.get(i));
            }
        }
        return remaining;
    }

    private ValidationResult validateEnvelope(Object root, Inventory inventory) {
        List<ValidationIssue> issues = new ArrayList<>();

        if (!(root instanceof Map<?, ?> map)) {
            issues.add(ValidationIssue.error(IssueCode.SCHEMA, "$", "",
                    "Yanıt bir JSON nesnesi olmalı: {\"durum\": ..., \"kurallar\": [...]}"));
            return new ValidationResult(ValidationResult.Outcome.INVALID, issues, List.of(), null);
        }

        for (Object key : map.keySet()) {
            if (!ROOT_FIELDS.contains(String.valueOf(key))) {
                issues.add(ValidationIssue.error(IssueCode.SCHEMA, String.valueOf(key), String.valueOf(key),
                        "Beklenmeyen alan. İzin verilen alanlar: durum, soru, kurallar"));
            }
        }

        // durum
        String status = null;
        if (!map.containsKey(STATUS)) {
            issues.add(ValidationIssue.error(IssueCode.SCHEMA, STATUS, "", "Zorunlu alan eksik (\"tamam\" veya \"belirsiz\")"));
        } else if (!(map.get(STATUS) instanceof String s) || !(s.equals(STATUS_OK) || s.equals(STATUS_AMBIGUOUS))) {
            issues.add(ValidationIssue.error(IssueCode.SCHEMA, STATUS, String.valueOf(map.get(STATUS)),
                    "Geçersiz değer; \"tamam\" veya \"belirsiz\" olmalı"));
        } else {
            status = s;
        }

        // soru
        String question = null;
        if (map.containsKey(QUESTION)) {
            question = checkText(map.get(QUESTION), QUESTION, issues);
        }
        if (STATUS_AMBIGUOUS.equals(status) && !map.containsKey(QUESTION)) {
            issues.add(ValidationIssue.error(IssueCode.SCHEMA, QUESTION, "",
                    "durum \"belirsiz\" ise kullanıcıya sorulacak soru zorunlu"));
        }

        // kurallar
        List<CandidateRule> candidates = new ArrayList<>();
        boolean rulesPresent = map.containsKey(RULES);
        if (STATUS_OK.equals(status) && !rulesPresent) {
            issues.add(ValidationIssue.error(IssueCode.SCHEMA, RULES, "", "durum \"tamam\" ise en az bir kural zorunlu"));
        }
        if (rulesPresent) {
            Object rulesValue = map.get(RULES);
            if (!(rulesValue instanceof List<?> list)) {
                issues.add(ValidationIssue.error(IssueCode.SCHEMA, RULES, "", "Kural listesi (JSON dizisi) olmalı"));
            } else {
                if (STATUS_AMBIGUOUS.equals(status) && !list.isEmpty()) {
                    issues.add(ValidationIssue.error(IssueCode.SCHEMA, RULES, "",
                            "durum \"belirsiz\" ise kural üretilmemeli; liste boş olmalı veya hiç yazılmamalı"));
                }
                if (STATUS_OK.equals(status) && list.isEmpty()) {
                    issues.add(ValidationIssue.error(IssueCode.SCHEMA, RULES, "", "durum \"tamam\" ise en az bir kural zorunlu"));
                }
                if (list.size() > options.maxRules()) {
                    issues.add(ValidationIssue.error(IssueCode.SCHEMA, RULES, Integer.toString(list.size()),
                            "En fazla " + options.maxRules() + " kural üretilebilir"));
                }
                for (int i = 0; i < list.size(); i++) {
                    validateRule(list.get(i), i, inventory, issues).ifPresent(candidates::add);
                }
                checkDuplicates(candidates, issues);
            }
        }

        boolean hasErrors = issues.stream().anyMatch(ValidationIssue::isError);
        if (hasErrors) {
            return new ValidationResult(ValidationResult.Outcome.INVALID, issues, List.of(), null);
        }
        if (STATUS_AMBIGUOUS.equals(status)) {
            return new ValidationResult(ValidationResult.Outcome.AMBIGUOUS, issues, List.of(), question);
        }
        return new ValidationResult(ValidationResult.Outcome.VALID, issues, candidates, null);
    }

    // ------------------------------------------------------------------ tek kural

    private Optional<CandidateRule> validateRule(Object value, int index, Inventory inventory,
                                                 List<ValidationIssue> issues) {
        String p = RULES + "[" + index + "]";
        if (!(value instanceof Map<?, ?> rule)) {
            issues.add(ValidationIssue.error(IssueCode.SCHEMA, p, "", "Kural bir JSON nesnesi olmalı"));
            return Optional.empty();
        }
        int before = errorCount(issues);

        for (Object key : rule.keySet()) {
            if (!ALLOWED_RULE_FIELDS.contains(String.valueOf(key))) {
                issues.add(ValidationIssue.error(IssueCode.SCHEMA, p + "." + key, String.valueOf(key),
                        "Beklenmeyen alan. İzin verilen alanlar: " + String.join(", ", ALLOWED_RULE_FIELDS)));
            }
        }
        boolean deleteRequest = RuleOperation.DELETE.irValue().equals(rule.get(OPERATION));
        for (String field : RULE_FIELDS) {
            if (!rule.containsKey(field) && !(deleteRequest && DELETE_OPTIONAL_FIELDS.contains(field))) {
                issues.add(ValidationIssue.error(IssueCode.SCHEMA, p + "." + field, "", "Zorunlu alan eksik"));
            }
        }

        Integer priority = rule.containsKey(PRIORITY) ? checkPriority(rule.get(PRIORITY), p + "." + PRIORITY, issues) : null;
        Action action = rule.containsKey(ACTION) ? checkAction(rule.get(ACTION), p + "." + ACTION, issues) : null;
        Protocol protocol = rule.containsKey(PROTOCOL) ? checkProtocol(rule.get(PROTOCOL), p + "." + PROTOCOL, issues) : null;
        String srcText = rule.containsKey(SOURCE) ? checkString(rule.get(SOURCE), p + "." + SOURCE, issues) : null;
        String dstText = rule.containsKey(DESTINATION) ? checkString(rule.get(DESTINATION), p + "." + DESTINATION, issues) : null;
        String portText = rule.containsKey(DESTINATION_PORT) ? checkString(rule.get(DESTINATION_PORT), p + "." + DESTINATION_PORT, issues) : null;
        String rationale = rule.containsKey(RATIONALE) ? checkText(rule.get(RATIONALE), p + "." + RATIONALE, issues) : null;
        RuleOperation operation = rule.containsKey(OPERATION)
                ? checkOperation(rule.get(OPERATION), p + "." + OPERATION, issues) : RuleOperation.ADD;

        IpPrefix src = srcText == null ? null : resolveAddress(srcText, p + "." + SOURCE, inventory, issues);
        IpPrefix dst = dstText == null ? null : resolveAddress(dstText, p + "." + DESTINATION, inventory, issues);
        ResolvedPort port = portText == null ? null : resolvePort(portText, p + "." + DESTINATION_PORT, inventory, issues);

        // Silme bir tarif olabilir: yazılmayan alanlar yer tutucuyla doldurulur, eşleşmede joker sayılır
        // (resolveDeleteTargets). Yer tutucular kurala girmez: eşleşen aktif kural adayın yerine geçer.
        if (operation == RuleOperation.DELETE) {
            if (!rule.containsKey(PRIORITY)) {
                priority = AclRule.MIN_PRIORITY;
            }
            if (!rule.containsKey(ACTION)) {
                action = Action.DENY;
            }
            if (!rule.containsKey(RATIONALE)) {
                rationale = "-";
            }
            if (!rule.containsKey(DESTINATION_PORT)) {
                portText = "any";
                port = new ResolvedPort(PortRange.ANY, null);
            }
            if (!rule.containsKey(PROTOCOL) && port != null) {
                if (port.service != null) {
                    protocol = port.service.protocol();
                } else if (port.range.isAny()) {
                    protocol = Protocol.ANY;
                } else {
                    issues.add(ValidationIssue.error(IssueCode.SCHEMA, p + "." + PROTOCOL, "",
                            "Silme isteğinde port numarası yazıldıysa protokol de yazılmalı (tcp veya udp)"));
                }
            }
        }

        // 3. aşama: tutarlılık
        if (protocol != null && port != null) {
            String pp = p + "." + DESTINATION_PORT;
            if (!protocol.hasPorts() && !port.range.isAny()) {
                issues.add(ValidationIssue.error(IssueCode.INCONSISTENT, pp, portText,
                        "\"" + protocol.irValue() + "\" protokolünde port belirtilemez; hedef_port \"any\" olmalı"));
            } else if (port.service != null && protocol != port.service.protocol()) {
                issues.add(ValidationIssue.error(IssueCode.INCONSISTENT, pp, portText,
                        "'" + portText + "' hizmeti " + port.service + " olarak tanımlı; protokol \""
                                + port.service.protocol().irValue() + "\" olmalı"));
            } else if (protocol.hasPorts() && !port.range.isAny()) {
                int size = port.range.to() - port.range.from() + 1;
                if (size > options.maxPortRangeSize()) {
                    issues.add(ValidationIssue.error(IssueCode.CONTROLLER_LIMIT, pp, portText,
                            "Port aralığı çok geniş (" + size + " port). Ryu tek port desteklediği için aralık en fazla "
                                    + options.maxPortRangeSize() + " port olabilir"));
                } else if (size > 1) {
                    issues.add(ValidationIssue.warning(IssueCode.PORT_RANGE_EXPANSION, pp, portText,
                            "Port aralığı denetleyicide " + size + " ayrı kurala bölünecek"));
                }
            }
        }
        if (src != null && dst != null && src.isAny() && dst.isAny()) {
            issues.add(ValidationIssue.warning(IssueCode.BROAD_RULE, p, "",
                    "Kaynak ve hedefin ikisi de \"any\"; kural ağdaki bütün trafiği etkiler"));
        }

        boolean ruleOk = errorCount(issues) == before
                && priority != null && action != null && protocol != null
                && src != null && dst != null && port != null && rationale != null && operation != null;
        if (!ruleOk) {
            return Optional.empty();
        }
        AclRule aclRule = new AclRule("c" + (index + 1), priority, action, src, dst, protocol,
                protocol.hasPorts() ? port.range : PortRange.ANY);
        return Optional.of(new CandidateRule(aclRule, srcText, dstText, portText, rationale, operation, null));
    }

    // ------------------------------------------------------------------ silme hedefleri

    /**
     * Silme işlemli kuralları aktif kurallarla eşleştirir (istem v10). Model kuralı kopyalamak zorunda
     * değildir, tarif eder: kaynak ve hedef zorunlu, yazılan her alan (eylem, protokol, port) eşleşmeli,
     * yazılmayan alan jokerdir. Öncelik yazıldıysa önce önceliği de tutan kural aranır; bulunmazsa öncelik
     * yok sayılır (model önceliği yanlış kopyalasa bile kural belliyse istek anlaşılmıştır).
     *
     * <p>Eşleşme yoksa ya da birden çok kural uyuyorsa sistem tahmin etmez ve model yeniden denenmez:
     * sonuç {@link ValidationResult.Outcome#AMBIGUOUS} olur ve kullanıcıya aday kuralları gösteren bir soru
     * sorulur. Yerel modeller listedeki benzer satırlardan doğru olanı seçmekte zayıftır; yeniden deneme
     * çoğu zaman listede olmayan bir kuralı uydurmasıyla sonuçlanıyordu (docs/test-kanitlari.md 5. bölüm).
     */
    private ValidationResult resolveDeleteTargets(ValidationResult result, Inventory inventory,
                                                  List<Map<String, Object>> activeRules, Object root) {
        List<AclRule> active = resolveActive(activeRules, inventory);
        List<Long> originalPriorities = activeRules.stream().map(r -> integralValue(r.get(PRIORITY))).toList();
        List<?> raw = (List<?>) ((Map<?, ?>) root).get(RULES);
        List<ValidationIssue> issues = new ArrayList<>(result.issues());
        Set<Integer> claimed = new java.util.HashSet<>();
        Map<String, Integer> targets = new HashMap<>();
        Map<String, List<Integer>> ambiguous = new HashMap<>();
        // Önce önceliği de tutan eşleşmeler dağıtılır; ancak sonra kalan istekler önceliksiz eşleştirilir.
        // Böylece bir isteğin tam eşi, başka bir isteğe "yaklaşık eş" olarak verilip kaybolmaz.
        for (CandidateRule candidate : result.rules()) {
            if (candidate.isDelete()) {
                Map<?, ?> given = (Map<?, ?>) raw.get(Integer.parseInt(indexOf(candidate.rule().id())));
                if (given.containsKey(PRIORITY)) {
                    List<Integer> exact = matchingTargets(candidate.rule(), given, active, originalPriorities, claimed,
                            true);
                    if (exact.size() == 1) {
                        claimed.add(exact.get(0));
                        targets.put(candidate.rule().id(), exact.get(0));
                    }
                }
            }
        }
        for (CandidateRule candidate : result.rules()) {
            if (candidate.isDelete() && !targets.containsKey(candidate.rule().id())) {
                Map<?, ?> given = (Map<?, ?>) raw.get(Integer.parseInt(indexOf(candidate.rule().id())));
                List<Integer> near = matchingTargets(candidate.rule(), given, active, originalPriorities, claimed, false);
                if (near.size() == 1) {
                    claimed.add(near.get(0));
                    targets.put(candidate.rule().id(), near.get(0));
                } else {
                    ambiguous.put(candidate.rule().id(), near);
                }
            }
        }
        if (!ambiguous.isEmpty()) {
            List<String> parts = new ArrayList<>();
            for (CandidateRule candidate : result.rules()) {
                List<Integer> near = ambiguous.get(candidate.rule().id());
                if (near == null) {
                    continue;
                }
                String path = RULES + "[" + indexOf(candidate.rule().id()) + "]";
                String wanted = describeRequest(candidate, (Map<?, ?>) raw.get(Integer.parseInt(indexOf(candidate.rule().id()))));
                if (near.isEmpty()) {
                    issues.add(ValidationIssue.warning(IssueCode.DELETE_TARGET_MISSING, path, "",
                            "Silinmesi istenen kural ağda yok: " + wanted));
                    List<Integer> samePair = new ArrayList<>();
                    for (int i = 0; i < active.size(); i++) {
                        AclRule r = active.get(i);
                        if (r != null && r.source().equals(candidate.rule().source())
                                && r.destination().equals(candidate.rule().destination())) {
                            samePair.add(i);
                        }
                    }
                    parts.add("Ağda bu tarife uyan bir kural yok: " + wanted + "."
                            + (samePair.isEmpty() ? " Bu kaynak ile hedef arasında hiç kural yok."
                            : " Bu kaynak ile hedef arasındaki kurallar: " + describeActive(samePair, activeRules) + "."));
                } else {
                    issues.add(ValidationIssue.warning(IssueCode.DELETE_TARGET_AMBIGUOUS, path, "",
                            "Silme isteğine birden fazla aktif kural uyuyor: " + wanted));
                    parts.add("Silme isteğine birden fazla kural uyuyor (" + wanted + "): "
                            + describeActive(near, activeRules) + ".");
                }
            }
            String question = String.join(" ", parts) + " Hangi kuralın kaldırılmasını istediğinizi belirtir misiniz?";
            return new ValidationResult(ValidationResult.Outcome.AMBIGUOUS, issues, List.of(), question);
        }
        List<CandidateRule> rules = new ArrayList<>();
        for (CandidateRule candidate : result.rules()) {
            if (!candidate.isDelete()) {
                rules.add(candidate);
                continue;
            }
            int target = targets.get(candidate.rule().id());
            AclRule matched = active.get(target);
            Map<String, Object> names = activeRules.get(target);
            Long priority = originalPriorities.get(target);
            AclRule asActive = new AclRule(candidate.rule().id(),
                    priority == null ? matched.priority() : (int) Math.max(AclRule.MIN_PRIORITY,
                            Math.min(AclRule.MAX_PRIORITY, priority)),
                    matched.action(), matched.source(), matched.destination(), matched.protocol(),
                    matched.destinationPort());
            rules.add(new CandidateRule(asActive, String.valueOf(names.get(SOURCE)),
                    String.valueOf(names.get(DESTINATION)), String.valueOf(names.get(DESTINATION_PORT)),
                    candidate.rationale(), RuleOperation.DELETE, target));
        }
        return new ValidationResult(ValidationResult.Outcome.VALID, issues, rules, null);
    }

    /** Silme isteğinin kullanıcıya gösterilecek tarifi; yazılmayan alanlar gösterilmez. */
    private static String describeRequest(CandidateRule candidate, Map<?, ?> given) {
        StringBuilder sb = new StringBuilder();
        if (given.containsKey(ACTION)) {
            sb.append(candidate.rule().action().irValue()).append(' ');
        }
        sb.append(candidate.sourceName()).append(" → ").append(candidate.destinationName());
        if (given.containsKey(PROTOCOL) || given.containsKey(DESTINATION_PORT)) {
            sb.append(' ').append(candidate.rule().protocol().irValue());
            if (given.containsKey(DESTINATION_PORT)) {
                sb.append('/').append(candidate.portName());
            }
        }
        return sb.toString();
    }

    /** Aktif kuralların isteme konan adlarıyla kısa tarifi, ör. "[1100] ret lab_net → db_server tcp/ssh". */
    private static String describeActive(List<Integer> indices, List<Map<String, Object>> activeRules) {
        List<String> out = new ArrayList<>();
        for (int i : indices) {
            Map<String, Object> r = activeRules.get(i);
            out.add("[" + r.get(PRIORITY) + "] " + r.get(ACTION) + " " + r.get(SOURCE) + " → " + r.get(DESTINATION) + " "
                    + r.get(PROTOCOL) + "/" + r.get(DESTINATION_PORT));
        }
        return String.join("; ", out);
    }

    /**
     * Aktif kuralları adresleri çözülmüş hâle getirir. Eşleşmede yalnızca eylem, adresler,
     * protokol ve port kullanıldığından gerekçe eksikliği, fazladan alan ya da IntentACL aralığı
     * dışındaki bir öncelik kuralı eşleşme dışı bırakmaz. Adresi çözülemeyen bir kural varsa
     * (envanter değişmiş olabilir) o sıra {@code null} kalır ve hiçbir silme isteğiyle eşleşmez.
     */
    private List<AclRule> resolveActive(List<Map<String, Object>> activeRules, Inventory inventory) {
        List<AclRule> resolved = new ArrayList<>();
        for (int i = 0; i < activeRules.size(); i++) {
            List<ValidationIssue> ignored = new ArrayList<>();
            Optional<CandidateRule> rule = validateRule(matchFieldsOf(activeRules.get(i)), i, inventory, ignored);
            resolved.add(rule.filter(r -> ignored.stream().noneMatch(ValidationIssue::isError))
                    .map(CandidateRule::rule).orElse(null));
        }
        return resolved;
    }

    /** Aktif kuralın eşleşme için gereken alanları; öncelik izinli aralığa kırpılır. */
    private static Object matchFieldsOf(Map<String, Object> activeRule) {
        Map<String, Object> copy = new HashMap<>();
        for (String field : List.of(ACTION, SOURCE, DESTINATION, PROTOCOL, DESTINATION_PORT)) {
            if (activeRule.containsKey(field)) {
                copy.put(field, activeRule.get(field));
            }
        }
        Long priority = integralValue(activeRule.get(PRIORITY));
        long clamped = priority == null ? AclRule.MIN_PRIORITY
                : Math.max(AclRule.MIN_PRIORITY, Math.min(AclRule.MAX_PRIORITY, priority));
        copy.put(PRIORITY, clamped);
        copy.put(RATIONALE, "-");
        return copy;
    }

    /**
     * İçeriği aynı ve henüz başka bir isteğe verilmemiş aktif kuralların sıraları.
     *
     * @param originalPriorities aktif kuralların listedeki özgün öncelikleri (kırpılmamış)
     * @param exact              {@code true} ise özgün öncelik de aynı olmalı
     */
    private static List<Integer> matchingTargets(AclRule wanted, Map<?, ?> given, List<AclRule> active,
                                                 List<Long> originalPriorities, Set<Integer> claimed, boolean exact) {
        boolean action = given.containsKey(ACTION);
        boolean protocol = given.containsKey(PROTOCOL) || given.containsKey(DESTINATION_PORT);
        boolean port = given.containsKey(DESTINATION_PORT);
        List<Integer> result = new ArrayList<>();
        for (int i = 0; i < active.size(); i++) {
            AclRule r = active.get(i);
            Long original = originalPriorities.get(i);
            if (r != null && !claimed.contains(i)
                    && r.source().equals(wanted.source()) && r.destination().equals(wanted.destination())
                    && (!action || r.action() == wanted.action())
                    && (!protocol || r.protocol() == wanted.protocol())
                    && (!port || r.destinationPort().equals(wanted.destinationPort()))
                    && (!exact || (original != null && original == wanted.priority()))) {
                result.add(i);
            }
        }
        return result;
    }

    // ------------------------------------------------------------------ alan denetimleri

    private Integer checkPriority(Object value, String path, List<ValidationIssue> issues) {
        Long n = integralValue(value);
        if (n == null) {
            issues.add(ValidationIssue.error(IssueCode.SCHEMA, path, String.valueOf(value),
                    "Tamsayı olmalı (tırnak içinde değil), ör. 1000"));
            return null;
        }
        if (n < AclRule.MIN_PRIORITY || n > AclRule.MAX_PRIORITY) {
            issues.add(ValidationIssue.error(IssueCode.INVALID_VALUE, path, String.valueOf(n),
                    "Öncelik " + AclRule.MIN_PRIORITY + "–" + AclRule.MAX_PRIORITY
                            + " aralığında olmalı (1 varsayılan politikaya ayrılmıştır)"));
            return null;
        }
        return n.intValue();
    }

    private static Long integralValue(Object value) {
        if (value instanceof Integer || value instanceof Long || value instanceof Short || value instanceof Byte) {
            return ((Number) value).longValue();
        }
        if (value instanceof BigInteger b) {
            return b.bitLength() < 63 ? b.longValue() : Long.MAX_VALUE;
        }
        if (value instanceof Double || value instanceof Float || value instanceof BigDecimal) {
            double d = ((Number) value).doubleValue();
            if (Double.isFinite(d) && d == Math.rint(d) && Math.abs(d) < 1e15) {
                return (long) d;
            }
        }
        return null;
    }

    private Action checkAction(Object value, String path, List<ValidationIssue> issues) {
        if (value instanceof String s && (s.equals("izin") || s.equals("ret"))) {
            return Action.fromIr(s);
        }
        issues.add(ValidationIssue.error(IssueCode.SCHEMA, path, String.valueOf(value), "\"izin\" veya \"ret\" olmalı"));
        return null;
    }

    private RuleOperation checkOperation(Object value, String path, List<ValidationIssue> issues) {
        RuleOperation op = value instanceof String s ? RuleOperation.fromIr(s) : null;
        if (op == null) {
            issues.add(ValidationIssue.error(IssueCode.SCHEMA, path, String.valueOf(value),
                    "\"ekle\" veya \"sil\" olmalı (yazılmazsa \"ekle\" kabul edilir)"));
        }
        return op;
    }

    private Protocol checkProtocol(Object value, String path, List<ValidationIssue> issues) {
        if (value instanceof String s && Set.of("tcp", "udp", "icmp", "any").contains(s)) {
            return Protocol.fromIr(s);
        }
        issues.add(ValidationIssue.error(IssueCode.SCHEMA, path, String.valueOf(value),
                "\"tcp\", \"udp\", \"icmp\" veya \"any\" olmalı"));
        return null;
    }

    private String checkString(Object value, String path, List<ValidationIssue> issues) {
        if (value instanceof String s) {
            return s;
        }
        issues.add(ValidationIssue.error(IssueCode.SCHEMA, path, String.valueOf(value), "Metin (string) olmalı"));
        return null;
    }

    private String checkText(Object value, String path, List<ValidationIssue> issues) {
        String s = checkString(value, path, issues);
        if (s == null) {
            return null;
        }
        if (s.isBlank()) {
            issues.add(ValidationIssue.error(IssueCode.SCHEMA, path, s, "Boş olamaz"));
            return null;
        }
        if (s.length() > MAX_TEXT) {
            issues.add(ValidationIssue.error(IssueCode.SCHEMA, path, "", "En fazla " + MAX_TEXT + " karakter olabilir"));
            return null;
        }
        return s;
    }

    private IpPrefix resolveAddress(String text, String path, Inventory inventory, List<ValidationIssue> issues) {
        if (text.equals("any")) {
            return IpPrefix.ANY;
        }
        if (ADDRESS_LITERAL.matcher(text).matches()) {
            IpPrefix prefix;
            try {
                prefix = IpPrefix.parse(text);
            } catch (IllegalArgumentException e) {
                issues.add(ValidationIssue.error(IssueCode.INVALID_VALUE, path, text, e.getMessage()));
                return null;
            }
            if (inventory.ownerOf(prefix).isEmpty()) {
                issues.add(ValidationIssue.warning(IssueCode.NOT_IN_INVENTORY, path, text,
                        "Adres envanterde tanımlı bir host veya alt ağa ait değil"));
            }
            return prefix;
        }
        if (InventoryObject.NAME_PATTERN.matcher(text).matches()) {
            Optional<InventoryObject> obj = inventory.find(text);
            if (obj.isEmpty()) {
                issues.add(ValidationIssue.error(IssueCode.UNKNOWN_NAME, path, text,
                        "Envanterde '" + text + "' adında bir nesne yok. Tanımlı adresler: "
                                + addressNames(inventory)));
                return null;
            }
            if (obj.get().type() == InventoryObjectType.SERVICE) {
                issues.add(ValidationIssue.error(IssueCode.INVALID_VALUE, path, text,
                        "'" + text + "' bir hizmet adı; bu alanda host veya alt ağ adı kullanılmalı (hizmetler hedef_port alanına yazılır)"));
                return null;
            }
            return obj.get().prefix();
        }
        issues.add(ValidationIssue.error(IssueCode.SCHEMA, path, text,
                "Geçersiz biçim; envanterdeki bir ad (küçük harf, ör. guest_net), \"any\" veya IPv4 CIDR olmalı"));
        return null;
    }

    private record ResolvedPort(PortRange range, ServiceDefinition service) {
    }

    private ResolvedPort resolvePort(String text, String path, Inventory inventory, List<ValidationIssue> issues) {
        if (text.equals("any")) {
            return new ResolvedPort(PortRange.ANY, null);
        }
        if (PORT_LITERAL.matcher(text).matches()) {
            try {
                return new ResolvedPort(PortRange.parse(text), null);
            } catch (IllegalArgumentException e) {
                issues.add(ValidationIssue.error(IssueCode.INVALID_VALUE, path, text, e.getMessage()));
                return null;
            }
        }
        if (InventoryObject.NAME_PATTERN.matcher(text).matches()) {
            Optional<InventoryObject> obj = inventory.find(text);
            if (obj.isEmpty()) {
                issues.add(ValidationIssue.error(IssueCode.UNKNOWN_NAME, path, text,
                        "Envanterde '" + text + "' adında bir hizmet yok. Tanımlı hizmetler: "
                                + listOrNone(inventory.namesOf(InventoryObjectType.SERVICE))));
                return null;
            }
            if (obj.get().type() != InventoryObjectType.SERVICE) {
                issues.add(ValidationIssue.error(IssueCode.INVALID_VALUE, path, text,
                        "'" + text + "' bir adres adı; hedef_port alanında hizmet adı, port veya \"any\" kullanılmalı"));
                return null;
            }
            ServiceDefinition service = obj.get().service();
            return new ResolvedPort(service.ports(), service);
        }
        issues.add(ValidationIssue.error(IssueCode.SCHEMA, path, text,
                "Geçersiz biçim; hizmet adı (ör. https), port (ör. 443), aralık (ör. 8000-8080) veya \"any\" olmalı"));
        return null;
    }

    private void checkDuplicates(List<CandidateRule> candidates, List<ValidationIssue> issues) {
        record Key(RuleOperation operation, int priority, Action action, IpPrefix src, IpPrefix dst,
                   Protocol protocol, PortRange port) {
        }
        Map<Key, String> seen = new HashMap<>();
        for (CandidateRule c : candidates) {
            AclRule r = c.rule();
            Key key = new Key(c.operation(), r.priority(), r.action(), r.source(), r.destination(), r.protocol(),
                    r.destinationPort());
            String index = indexOf(r.id());
            String first = seen.putIfAbsent(key, index);
            if (first != null) {
                issues.add(ValidationIssue.error(IssueCode.DUPLICATE_RULE, RULES + "[" + index + "]", "",
                        "kurallar[" + first + "] ile aynı kural; tekrar eden kurallar kaldırılmalı"));
            }
        }
    }

    private static String indexOf(String candidateId) {
        return Integer.toString(Integer.parseInt(candidateId.substring(1)) - 1);
    }

    private static String addressNames(Inventory inventory) {
        List<String> names = new ArrayList<>(inventory.namesOf(InventoryObjectType.HOST));
        names.addAll(inventory.namesOf(InventoryObjectType.SUBNET));
        names.sort(null);
        return listOrNone(names);
    }

    private static String listOrNone(List<String> names) {
        return names.isEmpty() ? "(yok)" : String.join(", ", names);
    }

    private static int errorCount(List<ValidationIssue> issues) {
        int n = 0;
        for (ValidationIssue i : issues) {
            if (i.isError()) {
                n++;
            }
        }
        return n;
    }

    /** {@link IssueCode#UNKNOWN_NAME} bulgusundaki bilinmeyen ad. */
    static String unknownNameOf(ValidationIssue issue) {
        return issue.value();
    }
}
