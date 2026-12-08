package com.intentacl.playground;

import com.intentacl.conflict.Conflict;
import com.intentacl.conflict.ConflictContext;
import com.intentacl.conflict.ConflictDetector;
import com.intentacl.conflict.ConflictReport;
import com.intentacl.conflict.ProtectedFlow;
import com.intentacl.conflict.Severity;
import com.intentacl.context.Inventory;
import com.intentacl.context.InventoryObject;
import com.intentacl.context.InventoryObjectType;
import com.intentacl.context.ServiceDefinition;
import com.intentacl.rule.AclRule;
import com.intentacl.rule.IpPrefix;
import com.intentacl.rule.PortRange;
import com.intentacl.rule.Protocol;
import com.intentacl.testutil.TestJson;
import com.intentacl.validation.CandidateRule;
import com.intentacl.validation.IrValidator;
import com.intentacl.validation.ValidationIssue;
import com.intentacl.validation.ValidationResult;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Çakışma denetleyicisini elle denemek için araç.
 *
 * <p>{@code backend/playground/cakisma-deneme.json} dosyasındaki aktif kuralları, aday kuralları ve
 * korunan akışları okur; adları envanterden adreslere çevirir; çakışma denetimini çalıştırır ve
 * sonucu okunur biçimde yazdırır.
 *
 * <p>Çalıştırma: {@code .\mvnw.cmd test -Dtest=ConflictPlaygroundTest} ya da VS Code'da bu
 * sınıftaki {@code main} metodunun üstündeki "Run" bağlantısı. Başka bir dosya denemek için
 * dosya yolunu {@code main}'e argüman olarak verin.
 */
public final class ConflictPlayground {

    static final String DEFAULT_FILE = "playground/cakisma-deneme.json";

    private ConflictPlayground() {
    }

    public static void main(String[] args) {
        System.out.println(run(args.length > 0 ? Path.of(args[0]) : findDefault()));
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
        Map<String, Object> input = (Map<String, Object>) TestJson.parse(Files.readString(file, StandardCharsets.UTF_8));

        String inventoryPath = (String) input.getOrDefault("envanter", "../../datasets/envanter.json");
        Path inventoryFile = file.toAbsolutePath().getParent().resolve(inventoryPath).normalize();
        Inventory inventory = loadInventory(inventoryFile);

        List<RuleView> active = resolveRules(list(input, "aktif_kurallar"), "a", "aktif_kurallar", inventory, out);
        List<RuleView> candidates = resolveRules(list(input, "aday_kurallar"), "c", "aday_kurallar", inventory, out);
        List<ProtectedFlow> flows = resolveFlows(list(input, "korunan_akislar"), inventory);
        if (active == null || candidates == null) {
            return;
        }

        out.append("\n=== Aktif kurallar (ağda olan) ===\n");
        appendRules(active, out);
        out.append("\n=== Aday kurallar (eklenmek istenen) ===\n");
        appendRules(candidates, out);
        if (!flows.isEmpty()) {
            out.append("\n=== Korunan akışlar ===\n");
            for (ProtectedFlow f : flows) {
                out.append("  ").append(f.id()).append("  ").append(f.name()).append(": ")
                        .append(f.source()).append(" → ").append(f.destination()).append(' ')
                        .append(f.protocol().irValue())
                        .append(f.protocol().hasPorts() ? " " + f.destinationPort() : "").append('\n');
            }
        }

        ConflictReport report = ConflictDetector.withDefaults().detect(new ConflictContext(
                active.stream().map(RuleView::rule).toList(),
                candidates.stream().map(RuleView::rule).toList(),
                flows));

        out.append("\n=== Sonuç ===\n");
        if (report.isEmpty()) {
            out.append("Çakışma yok. Değişiklik kümesi onay kuyruğuna gönderilebilir.\n");
            return;
        }
        out.append(report.conflicts().size()).append(" çakışma bulundu. En yüksek ciddiyet: ")
                .append(label(report.highestSeverity().orElseThrow())).append('\n');
        if (report.hasBlocking()) {
            out.append("→ Engelleyici çakışma var: değişiklik kümesi onay kuyruğuna GÖNDERİLMEZ (FR-22).\n");
        } else if (report.hasWarning()) {
            out.append("→ Uyarı var: uzman onaylarken açıklama yazmak zorunda (FR-23).\n");
        } else {
            out.append("→ Yalnızca bilgi düzeyinde: onayı etkilemez.\n");
        }
        int n = 1;
        for (Conflict c : report.conflicts()) {
            out.append('\n').append(n++).append(") [").append(label(c.severity())).append("] ")
                    .append(c.type().displayName()).append(": ").append(c.candidateRuleId())
                    .append(" ↔ ").append(c.otherId()).append('\n')
                    .append("   ").append(c.description()).append('\n')
                    .append("   Kesişen trafik: ").append(c.intersection()).append('\n');
        }
    }

    // ------------------------------------------------------------------ yardımcılar

    /** Kural ve kullanıcının yazdığı adlar. */
    private record RuleView(AclRule rule, String sourceName, String destinationName, String portName) {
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

    @SuppressWarnings("unchecked")
    private static Inventory loadInventory(Path file) throws IOException {
        if (!Files.exists(file)) {
            throw new IllegalArgumentException("Envanter dosyası bulunamadı: " + file);
        }
        Map<String, Object> json = (Map<String, Object>) TestJson.parse(Files.readString(file, StandardCharsets.UTF_8));
        List<InventoryObject> objects = new ArrayList<>();
        for (Object o : (List<Object>) json.get("nesneler")) {
            Map<String, Object> m = (Map<String, Object>) o;
            objects.add(new InventoryObject((String) m.get("ad"), InventoryObjectType.fromValue((String) m.get("tur")),
                    (String) m.get("deger"), (String) m.get("aciklama")));
        }
        return new Inventory(objects);
    }

    /**
     * Kuralları doğrulayıcıdan geçirerek adları adreslere çevirir. gerekce alanı yazılmamışsa
     * "-" kabul edilir. Doğrulama hatası varsa hataları yazdırır ve null döndürür.
     */
    @SuppressWarnings("unchecked")
    private static List<RuleView> resolveRules(List<Object> rules, String idPrefix, String section,
                                               Inventory inventory, StringBuilder out) {
        if (rules.isEmpty()) {
            return List.of();
        }
        List<Object> withRationale = new ArrayList<>();
        for (Object r : rules) {
            if (r instanceof Map<?, ?> m) {
                Map<String, Object> copy = new LinkedHashMap<>((Map<String, Object>) m);
                copy.putIfAbsent(IrValidator.RATIONALE, "-");
                withRationale.add(copy);
            } else {
                withRationale.add(r);
            }
        }
        Map<String, Object> envelope = new HashMap<>();
        envelope.put(IrValidator.STATUS, IrValidator.STATUS_OK);
        envelope.put(IrValidator.RULES, withRationale);
        ValidationResult result = new IrValidator().validate(envelope, inventory);
        if (!result.isValid()) {
            out.append("\n'").append(section).append("' bölümünde hata var, çakışma denetimi yapılmadı:\n");
            for (ValidationIssue i : result.errors()) {
                out.append("  - ").append(i.path().replace(IrValidator.RULES, section)).append(": ")
                        .append(i.message()).append('\n');
            }
            return null;
        }
        List<RuleView> views = new ArrayList<>();
        int n = 1;
        for (CandidateRule c : result.rules()) {
            AclRule r = c.rule();
            AclRule renamed = new AclRule(idPrefix + n++, r.priority(), r.action(), r.source(), r.destination(),
                    r.protocol(), r.destinationPort());
            views.add(new RuleView(renamed, c.sourceName(), c.destinationName(), c.portName()));
        }
        return views;
    }

    @SuppressWarnings("unchecked")
    private static List<ProtectedFlow> resolveFlows(List<Object> flows, Inventory inventory) {
        List<ProtectedFlow> result = new ArrayList<>();
        int n = 1;
        for (Object o : flows) {
            Map<String, Object> m = (Map<String, Object>) o;
            Protocol protocol = Protocol.fromIr(String.valueOf(m.getOrDefault("protokol", "any")));
            String portText = String.valueOf(m.getOrDefault("hedef_port", "any"));
            PortRange port = inventory.resolveService(portText).map(ServiceDefinition::ports)
                    .orElseGet(() -> PortRange.parse(portText));
            result.add(new ProtectedFlow("k" + n++, String.valueOf(m.getOrDefault("ad", "korunan akış")),
                    address(String.valueOf(m.get("kaynak")), inventory),
                    address(String.valueOf(m.get("hedef")), inventory), protocol, port));
        }
        return result;
    }

    private static IpPrefix address(String text, Inventory inventory) {
        return inventory.resolveAddress(text).orElseGet(() -> IpPrefix.parse(text));
    }

    private static void appendRules(List<RuleView> rules, StringBuilder out) {
        if (rules.isEmpty()) {
            out.append("  (yok)\n");
            return;
        }
        for (RuleView v : rules) {
            AclRule r = v.rule();
            String port = r.protocol().hasPorts() ? " " + v.portName() + (v.portName().equals(r.destinationPort().toString()) ? "" : " (" + r.destinationPort() + ")") : "";
            out.append(String.format("  %-3s [%5d] %-4s %s → %s %s%s%n", r.id(), r.priority(), r.action().irValue(),
                    named(v.sourceName(), r.source()), named(v.destinationName(), r.destination()),
                    r.protocol().irValue(), port));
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
