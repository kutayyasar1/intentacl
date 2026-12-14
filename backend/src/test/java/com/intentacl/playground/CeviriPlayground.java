package com.intentacl.playground;

import com.intentacl.adapter.ControllerCallLog;
import com.intentacl.adapter.ControllerException;
import com.intentacl.adapter.ControllerRule;
import com.intentacl.adapter.RyuFirewallAdapter;
import com.intentacl.adapter.RyuProperties;
import com.intentacl.adapter.RyuRuleMapper;
import com.intentacl.conflict.Conflict;
import com.intentacl.conflict.ConflictContext;
import com.intentacl.conflict.ConflictDetector;
import com.intentacl.conflict.ConflictReport;
import com.intentacl.conflict.ProtectedFlow;
import com.intentacl.conflict.Severity;
import com.intentacl.context.Inventory;
import com.intentacl.context.InventoryObject;
import com.intentacl.llm.LlmProperties;
import com.intentacl.llm.LlmProvider;
import com.intentacl.rule.AclRule;
import com.intentacl.rule.IpPrefix;
import com.intentacl.testutil.TestJson;
import com.intentacl.translation.PromptTemplate;
import com.intentacl.translation.TranslationAttempt;
import com.intentacl.translation.TranslationResult;
import com.intentacl.translation.TranslationService;
import com.intentacl.validation.CandidateRule;
import com.intentacl.validation.IrValidator;
import com.intentacl.validation.ValidationIssue;
import com.intentacl.validation.ValidationResult;

import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Niyet cümlesini elle yazıp zincirin tamamını görmek için araç.
 *
 * <p>Zincir şu sırayla çalışır ve her adımın çıktısı yazdırılır: niyet cümlesi → LLM'in ham
 * çıktısı (ara temsil JSON) → şema ve anlam doğrulaması (YB-08) → adların adreslere çözülmesi
 * (YB-05) → çakışma denetimi (YB-09) → Ryu'ya gidecek istek gövdesi (YB-12).
 *
 * <p>Öntanımlı olarak ağa hiçbir şey yazılmaz. {@code -Dintentacl.ryu.base-url=...} verilirse
 * kurallar <b>gerçek ağa uygulanır ve ağda bırakılır</b>; o zaman çakışma denetiminin tabanı da,
 * silme niyetlerinde modele verilen kural listesi de dosyadan değil denetleyiciden okunur.
 * Engelleyici çakışma varsa ağa hiçbir kural yazılmaz (FR-22).
 *
 * <p>Cümleleri {@code backend/playground/ceviri-deneme.json} dosyasına yazın, ya da tek bir cümle
 * için {@code -Dintentacl.niyet="..."} verin; o zaman dosyadaki liste yok sayılır.
 *
 * <p>Çalıştırma: {@code .\mvnw.cmd -pl backend -am test -Dtest=CeviriPlaygroundTest}. Ollama
 * çalışmıyorsa araç atlanır, bu yüzden {@code verify} LLM olmadan da çalışır.
 */
public final class CeviriPlayground {

    static final String DEFAULT_FILE = "playground/ceviri-deneme.json";

    /** Tek cümleyi komut satırından vermek için. Verilirse dosyadaki liste yok sayılır. */
    static final String INTENT_PROPERTY = "intentacl.niyet";
    /** Model adı; verilmezse dosyadaki, o da yoksa ayarlardaki öntanımlı model. */
    static final String MODEL_PROPERTY = "intentacl.deney.model";
    /** Ollama adresi; verilmezse dosyadaki, o da yoksa {@code http://localhost:11434}. */
    static final String ADDRESS_PROPERTY = "intentacl.deney.adres";
    /**
     * Ryu adresi. <b>Verilirse kurallar gerçek ağa yazılır</b> ve ağda bırakılır; ayrıca çakışma
     * denetiminin tabanı ile silme niyetlerinde modele verilen kural listesi dosyadan değil
     * <b>ağdan</b> okunur. Verilmezse hiçbir şey ağa yazılmaz.
     */
    static final String RYU_PROPERTY = "intentacl.ryu.base-url";

    private static final String LINE = "=".repeat(78);
    private static final String THIN = "-".repeat(78);

    private static final ObjectMapper JSON = JsonMapper.builder().build();

    private CeviriPlayground() {
    }

    public static void main(String[] args) {
        String report = run(args.length > 0 ? Path.of(args[0]) : findDefault());
        System.out.println(report);
        System.out.println("Raporun UTF-8 kopyası: " + save(report));
    }

    /** Proje kökünden ya da backend klasöründen çalıştırılmasına göre dosyayı bulur. */
    static Path findDefault() {
        for (Path p : List.of(Path.of(DEFAULT_FILE), Path.of("backend").resolve(DEFAULT_FILE))) {
            if (Files.exists(p)) {
                return p;
            }
        }
        return Path.of(DEFAULT_FILE);
    }

    /** Dosyayı çalıştırır ve raporu metin olarak döndürür. Hata olursa hatayı açıklayan metni döndürür. */
    public static String run(Path file) {
        StringBuilder out = new StringBuilder();
        try {
            runInto(file, out);
        } catch (ControllerException e) {
            out.append("\nDENETLEYİCİ HATASI: ").append(e.getMessage()).append('\n');
            if (!e.reachable()) {
                out.append("\nRyu'ya ulaşılamadı. Sırayla denetleyin:\n")
                        .append("  1. Sanal makinede ryu-manager çalışıyor mu?\n")
                        .append("  2. Mininet topolojisi açık ve anahtar bu denetleyiciye bağlı mı?\n")
                        .append("  3. Windows'tan erişim için port yönlendirmesi kurulu mu?\n")
                        .append("Ayrıntılar: docs/ryu-deneme-notlari.md bölüm 2.2 ve 5.\n");
            }
        } catch (Exception e) {
            out.append("\nHATA: ").append(e.getMessage()).append('\n');
        }
        return out.toString();
    }

    @SuppressWarnings("unchecked")
    private static void runInto(Path file, StringBuilder out) throws IOException {
        if (!Files.exists(file)) {
            throw new IllegalArgumentException("Dosya bulunamadı: " + file.toAbsolutePath());
        }
        Map<String, Object> input =
                (Map<String, Object>) TestJson.parse(Files.readString(file, StandardCharsets.UTF_8));

        String inventoryPath = (String) input.getOrDefault("envanter", "../../datasets/envanter.json");
        Path inventoryFile = file.toAbsolutePath().getParent().resolve(inventoryPath).normalize();
        Inventory inventory = ConflictPlayground.loadInventory(inventoryFile);

        List<Map<String, Object>> activeIr = irRules(list(input, "aktif_kurallar"));
        List<AclRule> activeRules = resolve(activeIr, "a", "aktif_kurallar", inventory, out);
        if (activeRules == null) {
            return;
        }
        List<ProtectedFlow> flows = ConflictPlayground.resolveFlows(list(input, "korunan_akislar"), inventory);

        String ryuUrl = System.getProperty(RYU_PROPERTY);
        RyuFirewallAdapter adapter = ryuUrl == null || ryuUrl.isBlank() ? null
                : new RyuFirewallAdapter(RyuProperties.DEFAULTS.withBaseUrl(ryuUrl.trim()),
                        ControllerCallLog.slf4j());

        List<String> intents = intents(input);
        if (intents.isEmpty()) {
            out.append("Çevrilecek niyet cümlesi yok: dosyadaki 'niyetler' listesi boş ve -D")
                    .append(INTENT_PROPERTY).append(" verilmemiş.\n");
            return;
        }

        LlmProperties properties = properties(input);
        TranslationService service =
                new TranslationService(LlmProvider.of(properties), new IrValidator(), properties);

        out.append(LINE).append('\n')
                .append("Model: ").append(properties.model())
                .append("   Adres: ").append(properties.baseUrl())
                .append("   İstem: ").append(PromptTemplate.VERSION)
                .append("   Sıcaklık: ").append(properties.temperature()).append('\n')
                .append("Envanter: ").append(inventoryFile).append('\n')
                .append("Niyet sayısı: ").append(intents.size())
                .append("   Ağdaki kural: ")
                .append(adapter == null ? String.valueOf(activeRules.size()) : "ağdan okunacak")
                .append("   Korunan akış: ").append(flows.size()).append('\n')
                .append(LINE).append('\n');

        if (adapter == null) {
            out.append("\nRyu adresi verilmedi: kurallar ağa YAZILMAZ, yalnızca gösterilir.\n")
                    .append("Ağa yazmak için -D").append(RYU_PROPERTY).append("=http://127.0.0.1:8080 ekleyin.\n");
            if (!activeRules.isEmpty()) {
                out.append("\nAğda duran kurallar (dosyadan, çakışma denetiminin tabanı):\n");
                appendRules(activeRules, out);
            }
        } else {
            out.append("\n=== Denetleyici ===\n  ").append(adapter.name()).append(" @ ").append(ryuUrl)
                    .append("\n  Kurallar GERÇEK AĞA uygulanacak ve ağda bırakılacak.\n")
                    .append("  Çakışma denetiminin tabanı ve silme niyetlerinde modele verilen kural\n")
                    .append("  listesi dosyadan değil denetleyiciden okunur; dosyadaki 'aktif_kurallar'\n")
                    .append("  yok sayılır.\n");
            ControllerRule defaultPolicy = adapter.prepare();
            out.append("  Güvenlik duvarı modülü etkin. Varsayılan politika: ")
                    .append(defaultPolicy.describe()).append('\n');
            if (Boolean.TRUE.equals(input.get("once_temizle"))) {
                out.append("\n=== Uygulamadan önce temizlik ===\n");
                RyuPlayground.temizle(adapter, out);
            }
            out.append("\n=== Ağdaki kurallar (önce) ===\n");
            RyuPlayground.appendControllerRules(adapter.listRules(), out);
        }

        int applied = 0;
        int n = 1;
        for (String intent : intents) {
            applied += translateInto(service, adapter, intent, n++, inventory, activeIr, activeRules,
                    flows, out);
        }

        if (adapter != null) {
            out.append("\n").append(LINE).append('\n')
                    .append("=== Ağdaki kurallar (sonra) ===\n");
            RyuPlayground.appendControllerRules(adapter.listRules(), out);
            if (applied == 0) {
                out.append("\nAğa hiçbir kural yazılmadı.\n");
            } else {
                out.append('\n').append(applied).append(" kural ağa yazıldı ve BIRAKILDI, Mininet'te")
                        .append(" deneyebilirsiniz.\nSilmek için bu dosyaya \"once_temizle\": true")
                        .append(" ekleyip aracı yeniden çalıştırın, ya da\nplayground/uygulama-deneme.json")
                        .append(" dosyasında \"islem\" alanını \"temizle\" yapıp\nRyuPlaygroundTest'i")
                        .append(" çalıştırın.\n");
            }
        }
    }

    // ------------------------------------------------------------------ tek bir niyet

    /** Tek bir niyeti çevirir, denetler ve ağ bağlıysa uygular. Ağa yazılan kural sayısını döndürür. */
    private static int translateInto(TranslationService service, RyuFirewallAdapter adapter,
                                     String intent, int number,
                                     Inventory inventory, List<Map<String, Object>> activeIr,
                                     List<AclRule> activeRules, List<ProtectedFlow> flows,
                                     StringBuilder out) {
        out.append('\n').append(LINE).append('\n')
                .append("NİYET ").append(number).append(": ").append(intent).append('\n')
                .append(THIN).append('\n');

        // Ağ bağlıysa taban her niyette yeniden okunur: bir önceki niyetin yazdığı kurallar da
        // sonrakinin çakışma denetimine girsin.
        if (adapter != null) {
            activeRules = networkRules(adapter);
            activeIr = activeRules.stream().map(r -> toIr(r, inventory)).toList();
        }

        TranslationResult result = service.translate(intent, inventory, activeIr);

        for (TranslationAttempt attempt : result.attempts()) {
            out.append("  deneme ").append(attempt.number()).append(": ").append(attempt.status())
                    .append(", ").append(attempt.durationMillis()).append(" ms, ")
                    .append(attempt.promptTokens()).append('+').append(attempt.completionTokens())
                    .append(" token\n");
            for (String error : attempt.errors()) {
                out.append("      hata: ").append(error).append('\n');
            }
        }

        out.append("\n  Modelin ham çıktısı:\n");
        appendIndented(pretty(result.lastAttempt().rawOutput()), out);

        switch (result.outcome()) {
            case AMBIGUOUS -> {
                out.append("\n  SONUÇ: Model niyeti belirsiz buldu, kural üretmedi (FR-11).\n")
                        .append("  Kullanıcıya sorulacak soru: ")
                        .append(result.clarificationQuestion().orElse("(soru yok)")).append('\n')
                        .append("  → Hiçbir kural üretilmediği için çakışma denetimi çalışmaz.\n");
                return 0;
            }
            case FAILED -> {
                out.append("\n  SONUÇ: Çeviri başarısız.\n")
                        .append("  Neden: ").append(result.failureSummary()).append('\n');
                return 0;
            }
            case TRANSLATED -> { /* aşağıda sürer */ }
        }

        List<AclRule> candidates = new ArrayList<>();
        out.append("\n  Üretilen kurallar (adlar envanterden adrese çözüldü):\n");
        int i = 1;
        for (CandidateRule c : result.rules()) {
            AclRule r = c.rule();
            AclRule renamed = new AclRule("c" + i++, r.priority(), r.action(), r.source(),
                    r.destination(), r.protocol(), r.destinationPort());
            candidates.add(renamed);
            out.append(String.format("    %-3s [%5d] %-4s %s → %s %s%s%n",
                    renamed.id(), renamed.priority(), renamed.action().irValue(),
                    named(c.sourceName(), r.source()), named(c.destinationName(), r.destination()),
                    r.protocol().irValue(),
                    r.protocol().hasPorts() ? " " + c.portName() + " (" + r.destinationPort() + ")" : ""));
            out.append("        gerekçe: ").append(c.rationale()).append('\n');
        }

        if (isEchoOfActive(candidates, activeRules)) {
            out.append("\n  NOT: Üretilen kuralların hepsi zaten ağda duruyor. Bu büyük olasılıkla bir\n")
                    .append("  silme niyeti; ara temsilde ekleme/silme ayrımını taşıyan bir alan olmadığı\n")
                    .append("  için araç bunu kesin olarak ayırt edemiyor (SRS FR-14, açık tasarım sorusu).\n")
                    .append("  Çakışma denetimi yine de aşağıda, ekleme varsayımıyla çalıştırıldı.\n");
        }

        ConflictReport report = ConflictDetector.withDefaults()
                .detect(new ConflictContext(activeRules, candidates, flows));
        out.append("\n  Çakışma denetimi (YB-09):\n");
        appendConflicts(report, out);

        out.append("\n  Ryu'ya gidecek istekler (YB-12):\n");
        for (AclRule rule : candidates) {
            for (Map<String, Object> body : RyuRuleMapper.toRequests(rule)) {
                out.append("    POST /firewall/rules/all  ").append(JSON.writeValueAsString(body)).append('\n');
            }
        }

        if (adapter == null) {
            out.append("\n  Ryu adresi verilmedi: bu istekler GÖNDERİLMEDİ.\n");
            return 0;
        }
        if (report.hasBlocking()) {
            out.append("\n  → Engelleyici çakışma olduğu için ağa HİÇBİR kural yazılmadı (FR-22).\n");
            return 0;
        }
        out.append("\n  Ağa uygulandı:\n");
        for (AclRule rule : candidates) {
            List<ControllerRule> created = adapter.addRule(rule);
            out.append("    ").append(rule.id()).append("  → denetleyici kuralı: ")
                    .append(created.stream().map(ControllerRule::controllerId).toList()).append('\n');
        }
        return candidates.size();
    }

    /** Ağdan okunan kurallar; öncelik 1'deki varsayılan politika denetime katılmaz. */
    private static List<AclRule> networkRules(RyuFirewallAdapter adapter) {
        return adapter.listRules().stream()
                .filter(r -> !r.rule().isDefaultPolicy())
                .map(r -> {
                    AclRule a = r.rule();
                    return new AclRule(r.controllerId(), a.priority(), a.action(), a.source(),
                            a.destination(), a.protocol(), a.destinationPort());
                })
                .toList();
    }

    /**
     * Ağdan okunan kuralı ara temsile çevirir; adresler envanterdeki adlara geri çevrilir, çünkü
     * istem modelden ad kullanmasını ister. Envanterde karşılığı olmayan adres olduğu gibi kalır.
     */
    private static Map<String, Object> toIr(AclRule rule, Inventory inventory) {
        Map<String, Object> ir = new LinkedHashMap<>();
        ir.put("oncelik", rule.priority());
        ir.put("eylem", rule.action().irValue());
        ir.put("kaynak", nameOf(rule.source(), inventory));
        ir.put("hedef", nameOf(rule.destination(), inventory));
        ir.put("protokol", rule.protocol().irValue());
        ir.put("hedef_port", rule.protocol().hasPorts() ? rule.destinationPort().toString() : "any");
        ir.put(IrValidator.RATIONALE, "-");
        return ir;
    }

    private static String nameOf(IpPrefix prefix, Inventory inventory) {
        return inventory.ownerOf(prefix).map(InventoryObject::name).orElseGet(prefix::toString);
    }

    // ------------------------------------------------------------------ yardımcılar

    private static void appendConflicts(ConflictReport report, StringBuilder out) {
        if (report.isEmpty()) {
            out.append("    Çakışma yok. Değişiklik kümesi onay kuyruğuna gönderilebilir.\n");
            return;
        }
        out.append("    ").append(report.conflicts().size()).append(" çakışma, en yüksek ciddiyet: ")
                .append(label(report.highestSeverity().orElseThrow())).append('\n');
        if (report.hasBlocking()) {
            out.append("    → Engelleyici çakışma: değişiklik kümesi onay kuyruğuna GÖNDERİLMEZ (FR-22).\n");
        } else if (report.hasWarning()) {
            out.append("    → Uyarı: uzman onaylarken açıklama yazmak zorunda (FR-23).\n");
        } else {
            out.append("    → Yalnızca bilgi düzeyinde: onayı etkilemez.\n");
        }
        int n = 1;
        for (Conflict c : report.conflicts()) {
            out.append("    ").append(n++).append(") [").append(label(c.severity())).append("] ")
                    .append(c.type().displayName()).append(": ").append(c.candidateRuleId())
                    .append(" ↔ ").append(c.otherId()).append('\n')
                    .append("       ").append(c.description()).append('\n');
        }
    }

    /** Üretilen kuralların hepsi ağda duruyor mu? Silme niyetlerini sezmek için. */
    private static boolean isEchoOfActive(List<AclRule> candidates, List<AclRule> activeRules) {
        if (candidates.isEmpty() || activeRules.isEmpty()) {
            return false;
        }
        Set<String> active = new LinkedHashSet<>();
        for (AclRule rule : activeRules) {
            active.add(RyuRuleMapper.contentKey(rule));
        }
        return candidates.stream().allMatch(c -> active.contains(RyuRuleMapper.contentKey(c)));
    }

    /** Komut satırındaki tek cümle, yoksa dosyadaki liste. */
    private static List<String> intents(Map<String, Object> input) {
        String single = System.getProperty(INTENT_PROPERTY);
        if (single != null && !single.isBlank()) {
            return List.of(single.trim());
        }
        List<String> intents = new ArrayList<>();
        for (Object o : list(input, "niyetler")) {
            String text = String.valueOf(o).trim();
            if (!text.isEmpty()) {
                intents.add(text);
            }
        }
        return intents;
    }

    /** Model ve adres: önce -D, sonra dosya, sonra öntanımlı. */
    private static LlmProperties properties(Map<String, Object> input) {
        String model = System.getProperty(MODEL_PROPERTY);
        if (model == null || model.isBlank()) {
            model = (String) input.get("model");
        }
        String address = System.getProperty(ADDRESS_PROPERTY);
        if (address == null || address.isBlank()) {
            address = (String) input.get("adres");
        }
        LlmProperties properties = LlmProperties.DEFAULTS;
        if (model != null && !model.isBlank()) {
            properties = properties.withModel(model.trim());
        }
        if (address != null && !address.isBlank()) {
            properties = properties.withBaseUrl(address.trim());
        }
        return properties;
    }

    /** gerekce alanı yazılmamış aktif kurallara "-" koyar; doğrulayıcı o alanı zorunlu tutar. */
    @SuppressWarnings("unchecked")
    private static List<Map<String, Object>> irRules(List<Object> rules) {
        List<Map<String, Object>> result = new ArrayList<>();
        for (Object r : rules) {
            if (!(r instanceof Map<?, ?> m)) {
                throw new IllegalArgumentException("'aktif_kurallar' içindeki her öğe nesne olmalı");
            }
            Map<String, Object> copy = new LinkedHashMap<>((Map<String, Object>) m);
            copy.putIfAbsent(IrValidator.RATIONALE, "-");
            result.add(copy);
        }
        return result;
    }

    /** Ara temsildeki kuralları doğrulayıcıdan geçirip adreslere çözer. Hata varsa null döndürür. */
    private static List<AclRule> resolve(List<Map<String, Object>> rules, String idPrefix, String section,
                                         Inventory inventory, StringBuilder out) {
        if (rules.isEmpty()) {
            return List.of();
        }
        Map<String, Object> envelope = new HashMap<>();
        envelope.put(IrValidator.STATUS, IrValidator.STATUS_OK);
        envelope.put(IrValidator.RULES, rules);
        ValidationResult result = new IrValidator().validate(envelope, inventory);
        if (!result.isValid()) {
            out.append("\n'").append(section).append("' bölümünde hata var, çeviri çalıştırılmadı:\n");
            for (ValidationIssue issue : result.errors()) {
                out.append("  - ").append(issue.path().replace(IrValidator.RULES, section)).append(": ")
                        .append(issue.message()).append('\n');
            }
            return null;
        }
        List<AclRule> resolved = new ArrayList<>();
        int n = 1;
        for (CandidateRule c : result.rules()) {
            AclRule r = c.rule();
            resolved.add(new AclRule(idPrefix + n++, r.priority(), r.action(), r.source(),
                    r.destination(), r.protocol(), r.destinationPort()));
        }
        return resolved;
    }

    @SuppressWarnings("unchecked")
    private static List<Object> list(Map<String, Object> input, String key) {
        Object v = input.get(key);
        if (v == null) {
            return List.of();
        }
        if (!(v instanceof List<?>)) {
            throw new IllegalArgumentException("'" + key + "' bir liste olmalı");
        }
        return (List<Object>) v;
    }

    /**
     * Raporu UTF-8 olarak {@code backend/target/ceviri-deneme.txt} dosyasına yazar ve yolu döndürür.
     *
     * <p>Windows konsolu UTF-8 değilse {@code →} ve Türkçe harfler ekranda bozuk görünür; dosya
     * kopyası düzgün okunur. Yazılamazsa hata mesajı döndürülür, araç yine de çalışmış olur.
     */
    static String save(String report) {
        Path target = Path.of("target").resolve("ceviri-deneme.txt");
        if (!Files.isDirectory(target.getParent())) {
            target = Path.of("backend").resolve(target);
        }
        try {
            Files.createDirectories(target.getParent());
            Files.writeString(target, report, StandardCharsets.UTF_8);
            return target.toAbsolutePath().toString();
        } catch (IOException e) {
            return "(yazılamadı: " + e.getMessage() + ")";
        }
    }

    /** JSON'u okunur biçime sokar; JSON değilse olduğu gibi döndürür. */
    static String pretty(String raw) {
        if (raw == null || raw.isBlank()) {
            return "(boş)";
        }
        try {
            return JSON.writerWithDefaultPrettyPrinter().writeValueAsString(JSON.readTree(raw));
        } catch (RuntimeException e) {
            return raw;
        }
    }

    private static void appendIndented(String text, StringBuilder out) {
        for (String line : text.split("\n", -1)) {
            out.append("    ").append(line).append('\n');
        }
    }

    private static void appendRules(List<AclRule> rules, StringBuilder out) {
        for (AclRule r : rules) {
            out.append(String.format("    %-3s [%5d] %-4s %s → %s %s%s%n", r.id(), r.priority(),
                    r.action().irValue(), r.source(), r.destination(), r.protocol().irValue(),
                    r.protocol().hasPorts() ? " " + r.destinationPort() : ""));
        }
    }

    private static String named(String name, IpPrefix prefix) {
        String p = prefix.toString();
        return name.equals(p) || name.equals("any") ? p : name + " (" + p + ")";
    }

    private static String label(Severity s) {
        return switch (s) {
            case BLOCKING -> "ENGELLEYİCİ";
            case WARNING -> "UYARI";
            case INFO -> "BİLGİ";
        };
    }
}
