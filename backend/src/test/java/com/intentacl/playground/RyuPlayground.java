package com.intentacl.playground;

import com.intentacl.adapter.ControllerCallLog;
import com.intentacl.adapter.ControllerException;
import com.intentacl.adapter.ControllerRule;
import com.intentacl.adapter.RyuFirewallAdapter;
import com.intentacl.adapter.RyuProperties;
import com.intentacl.conflict.Conflict;
import com.intentacl.conflict.ConflictContext;
import com.intentacl.conflict.ConflictDetector;
import com.intentacl.conflict.ConflictReport;
import com.intentacl.conflict.ProtectedFlow;
import com.intentacl.conflict.Severity;
import com.intentacl.context.Inventory;
import com.intentacl.rule.AclRule;
import com.intentacl.rule.Action;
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
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * Kuralları gerçek denetleyiciye uygulayıp <b>ağda bırakan</b> deneme aracı (YB-12).
 *
 * <p>{@link ConflictPlayground} çakışma denetimini elle denemeye yarar; bu araç bir adım sonrasını
 * yapar: {@code backend/playground/uygulama-deneme.json} dosyasındaki kuralları envanter adlarıyla
 * okur, bağdaştırıcı üzerinden Ryu'ya uygular ve <b>silmez</b>, böylece Mininet'te trafikle
 * denenebilir. Çıktıda ağdaki kuralların önce/sonra listesi ve her kural için Mininet'te
 * çalıştırılacak komut ile beklenen sonuç yazılır.
 *
 * <p>{@code RyuIntegrationTest} ile farkı: o test kendi kurallarını sonunda siler ve bir doğrulama
 * testidir; bu araç hiçbir şeyi doğrulamaz, kuralları yerinde bırakır.
 *
 * <p>Dosyadaki {@code islem} alanı: {@code uygula} (öntanımlı), {@code listele} (yalnızca ağdaki
 * kuralları göster), {@code temizle} (IntentACL'in eklediği kuralları sil, öncelik 1'deki varsayılan
 * politikayı koru). {@code once_temizle} alanı {@code true} ise uygulamadan önce temizlik yapılır.
 *
 * <p>Çalıştırma (sanal makinede Ryu ve Mininet çalışırken):
 * {@code .\mvnw.cmd -pl backend -am test -Dtest=RyuPlaygroundTest "-Dintentacl.ryu.base-url=http://127.0.0.1:8080"}
 */
public final class RyuPlayground {

    static final String DEFAULT_FILE = "playground/uygulama-deneme.json";

    /** Test topolojisindeki hostlar: ad → adres (bkz. {@code agent/intentacl_topo.py}). */
    private static final Map<String, String> MININET = new LinkedHashMap<>();

    static {
        MININET.put("guest1", "10.0.3.15");
        MININET.put("guest2", "10.0.3.16");
        MININET.put("web", "10.0.1.10");
        MININET.put("acct", "10.0.2.10");
        MININET.put("mgmt", "10.0.9.10");
    }

    /** Kaynak host ararken bu sıra denenir (önce istemci gibi davranan hostlar). */
    private static final List<String> KAYNAK_SIRASI = List.of("guest1", "guest2", "mgmt", "acct", "web");
    /** Hedef host ararken bu sıra denenir (önce sunucular). */
    private static final List<String> HEDEF_SIRASI = List.of("web", "acct", "mgmt", "guest1", "guest2");

    /** Topolojide yalnızca bu adres, yalnızca bu portlarda dinliyor. */
    private static final String HTTP_SUNUCU = "10.0.1.10";
    private static final List<Integer> DINLENEN_PORTLAR = List.of(443, 80);

    private RyuPlayground() {
    }

    public static void main(String[] args) {
        String baseUrl = System.getProperty("intentacl.ryu.base-url", RyuProperties.DEFAULT_BASE_URL);
        System.out.println(run(args.length > 0 ? Path.of(args[0]) : findDefault(),
                RyuProperties.DEFAULTS.withBaseUrl(baseUrl)));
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
    public static String run(Path file, RyuProperties properties) {
        StringBuilder out = new StringBuilder();
        try {
            runInto(file, properties, out);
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
    private static void runInto(Path file, RyuProperties properties, StringBuilder out) throws IOException {
        if (!Files.exists(file)) {
            throw new IllegalArgumentException("Dosya bulunamadı: " + file.toAbsolutePath());
        }
        Map<String, Object> input = (Map<String, Object>) TestJson.parse(
                Files.readString(file, StandardCharsets.UTF_8));
        String islem = String.valueOf(input.getOrDefault("islem", "uygula")).trim().toLowerCase(Locale.ROOT);
        boolean onceTemizle = Boolean.TRUE.equals(input.get("once_temizle"));

        RyuFirewallAdapter adapter = new RyuFirewallAdapter(properties, ControllerCallLog.slf4j());
        out.append("\n=== Denetleyici ===\n  ").append(adapter.name()).append(" @ ").append(properties.baseUrl())
                .append("   (anahtar: ").append(properties.switchId())
                .append(", zaman aşımı: ").append(properties.timeout().toSeconds()).append(" sn)\n");

        switch (islem) {
            case "listele" -> {
                out.append("\n=== Ağdaki kurallar ===\n");
                appendControllerRules(adapter.listRules(), out);
            }
            case "temizle" -> {
                out.append("\n=== Temizlik ===\n");
                temizle(adapter, out);
            }
            case "uygula" -> uygula(file, input, adapter, onceTemizle, out);
            default -> throw new IllegalArgumentException(
                    "'islem' alanı uygula, listele veya temizle olmalı, verilen: " + islem);
        }
    }

    private static void uygula(Path file, Map<String, Object> input, RyuFirewallAdapter adapter,
                               boolean onceTemizle, StringBuilder out) throws IOException {
        String inventoryPath = (String) input.getOrDefault("envanter", "../../datasets/envanter.json");
        Inventory inventory = ConflictPlayground.loadInventory(
                file.toAbsolutePath().getParent().resolve(inventoryPath).normalize());
        List<CandidateRule> candidates = resolveRules(list(input, "kurallar"), inventory, out);
        if (candidates == null) {
            return;
        }
        if (candidates.isEmpty()) {
            out.append("\n'kurallar' listesi boş; uygulanacak bir şey yok.\n");
            return;
        }
        if (candidates.stream().anyMatch(CandidateRule::isDelete)) {
            out.append("\nBu araç yalnızca kural ekler; 'kurallar' içinde \"islem\": \"sil\" olan kural var.\n")
                    .append("Ağdaki IntentACL kurallarını silmek için dosyanın \"islem\" alanını \"temizle\" yapın;\n")
                    .append("tek bir kuralı cümleyle silmek için CeviriPlaygroundTest'i kullanın.\n");
            return;
        }
        List<ProtectedFlow> flows = ConflictPlayground.resolveFlows(list(input, "korunan_akislar"), inventory);
        boolean cakismaDenetimi = !Boolean.FALSE.equals(input.get("cakisma_denetimi"));

        // Aday kurallara c1, c2 ... kimliklerini ver; çakışma raporu bu kimlikleri kullanır.
        // Korunan akışlar k1, k2 ... aldığı için aday kurallar "c" ile başlar, karışmasın.
        List<AclRule> adaylar = new ArrayList<>();
        for (int i = 0; i < candidates.size(); i++) {
            AclRule r = candidates.get(i).rule();
            adaylar.add(new AclRule("c" + (i + 1), r.priority(), r.action(), r.source(), r.destination(),
                    r.protocol(), r.destinationPort()));
        }

        out.append("\n=== Ağdaki kurallar (önce) ===\n");
        appendControllerRules(adapter.listRules(), out);

        ControllerRule defaultPolicy = adapter.prepare();
        out.append("\n=== Hazırlık ===\n  Güvenlik duvarı modülü etkin. Varsayılan politika: ")
                .append(defaultPolicy.describe()).append('\n');

        if (onceTemizle) {
            out.append("\n=== Uygulamadan önce temizlik ===\n");
            temizle(adapter, out);
        }

        out.append("\n=== Uygulanacak kurallar ===\n");
        for (int i = 0; i < adaylar.size(); i++) {
            out.append("  ").append(describeCandidate(adaylar.get(i), candidates.get(i))).append('\n');
        }

        if (cakismaDenetimi && !cakismaDenetiminiGec(adapter, adaylar, flows, out)) {
            return;
        }

        out.append("\n=== Uygulanan kurallar ===\n");
        List<Applied> applied = new ArrayList<>();
        for (int i = 0; i < adaylar.size(); i++) {
            AclRule rule = adaylar.get(i);
            List<ControllerRule> created = adapter.addRule(rule);
            applied.add(new Applied(rule, candidates.get(i), created));
            out.append("  ").append(rule.id()).append("  → denetleyici kuralı: ")
                    .append(created.stream().map(ControllerRule::controllerId).toList()).append('\n');
        }

        out.append("\n=== Ağdaki kurallar (sonra) ===\n");
        appendControllerRules(adapter.listRules(), out);

        out.append("\n=== Mininet'te nasıl denenir ===\n");
        appendMininet(applied, out);

        out.append("\n=== Temizlik ===\n")
                .append("  Kurallar ağda BIRAKILDI, Mininet'te deneyebilirsiniz.\n")
                .append("  Silmek için dosyada \"islem\" alanını \"temizle\" yapıp aynı komutu çalıştırın.\n");
    }

    /**
     * Adayları ağda <b>hâlihazırda duran</b> kurallara ve korunan akışlara karşı denetler
     * (FR-19…FR-25). Engelleyici çakışma varsa {@code false} döner ve hiçbir kural uygulanmaz
     * (FR-22: değişiklik kümesi onay kuyruğuna gönderilmez).
     *
     * <p>Öncelik 1'deki varsayılan politika kuralı denetime katılmaz: o bir altyapı kuralıdır,
     * her IntentACL kuralı onu kısmen kapsar ve raporu gürültüye boğardı.
     */
    private static boolean cakismaDenetiminiGec(RyuFirewallAdapter adapter, List<AclRule> adaylar,
                                                List<ProtectedFlow> flows, StringBuilder out) {
        List<AclRule> aktif = adapter.listRules().stream()
                .filter(r -> !r.rule().isDefaultPolicy())
                .map(r -> {
                    AclRule a = r.rule();
                    return new AclRule(r.controllerId(), a.priority(), a.action(), a.source(), a.destination(),
                            a.protocol(), a.destinationPort());
                })
                .toList();

        out.append("\n=== Çakışma denetimi (FR-19…FR-25) ===\n")
                .append("  Ağdan okunan aktif kural: ").append(aktif.size())
                .append(" (öncelik 1'deki varsayılan politika hariç)")
                .append(", aday: ").append(adaylar.size())
                .append(", korunan akış: ").append(flows.size()).append('\n');
        for (AclRule a : aktif) {
            out.append("    aktif  ").append(a.describe()).append('\n');
        }
        for (ProtectedFlow f : flows) {
            out.append("    korunan akış ").append(f.id()).append("  ").append(f.name())
                    .append(": ").append(f.source()).append(" → ")
                    .append(f.destination()).append(' ').append(f.protocol().irValue())
                    .append(f.protocol().hasPorts() ? " " + f.destinationPort() : "").append('\n');
        }

        ConflictReport report = ConflictDetector.withDefaults()
                .detect(new ConflictContext(aktif, adaylar, flows));
        if (report.isEmpty()) {
            out.append("\n  Çakışma yok. Gerçek sistemde bu değişiklik kümesi onay kuyruğuna gönderilirdi.\n");
            return true;
        }
        out.append('\n').append("  ").append(report.conflicts().size())
                .append(" çakışma bulundu. En yüksek ciddiyet: ")
                .append(label(report.highestSeverity().orElseThrow())).append('\n');
        int n = 1;
        for (Conflict c : report.conflicts()) {
            out.append("\n  ").append(n++).append(") [").append(label(c.severity())).append("] ")
                    .append(c.type().displayName()).append(": ").append(c.candidateRuleId())
                    .append(" ↔ ").append(c.otherId()).append('\n')
                    .append("     ").append(c.description()).append('\n')
                    .append("     Kesişen trafik: ").append(c.intersection()).append('\n');
        }
        if (report.hasBlocking()) {
            out.append("\n  → ENGELLEYİCİ çakışma var: ağa HİÇBİR kural yazılmadı (FR-22).\n")
                    .append("    Gerçek sistemde değişiklik kümesi onay kuyruğuna gönderilmez.\n")
                    .append("    Kuralları düzeltip yeniden çalıştırın. Denetimi atlamak için dosyaya\n")
                    .append("    \"cakisma_denetimi\": false yazabilirsiniz (yalnızca deneme amaçlı).\n");
            return false;
        }
        out.append("\n  → ").append(report.hasWarning()
                        ? "Uyarı düzeyinde: gerçek sistemde uzman onaylarken açıklama yazmak zorunda (FR-23)."
                        : "Yalnızca bilgi düzeyinde: onayı etkilemez.")
                .append(" Kurallar uygulanıyor.\n");
        return true;
    }

    private static String label(Severity s) {
        return switch (s) {
            case BLOCKING -> "ENGELLEYİCİ";
            case WARNING -> "UYARI";
            case INFO -> "BİLGİ";
        };
    }

    /** IntentACL'in eklediği kuralları (öncelik ≥ 2) siler; varsayılan politikaya dokunmaz. */
    static void temizle(RyuFirewallAdapter adapter, StringBuilder out) {
        List<ControllerRule> mine = adapter.listRules().stream()
                .filter(r -> r.rule().priority() >= AclRule.MIN_PRIORITY)
                .toList();
        if (mine.isEmpty()) {
            out.append("  Silinecek IntentACL kuralı yok (öncelik 1'deki varsayılan politika korunur).\n");
            return;
        }
        List<ControllerRule> failed = adapter.deleteRules(mine);
        for (ControllerRule r : mine) {
            out.append(failed.contains(r) ? "  SİLİNEMEDİ  " : "  silindi     ").append(r.describe()).append('\n');
        }
        out.append("  ").append(mine.size() - failed.size()).append(" kural silindi");
        if (!failed.isEmpty()) {
            out.append(", ").append(failed.size()).append(" kural SİLİNEMEDİ");
        }
        out.append(". Varsayılan politika (öncelik 1) korundu.\n");
    }

    /**
     * Her trafik örneği için beklenen sonucu <b>kuralların tamamına</b> göre, öncelik sırasıyla
     * hesaplayıp yazdırır. Tek bir kurala bakmak yanıltıcı olurdu: düşük öncelikli bir "ret"
     * kuralı, kendisinden yüksek öncelikli bir "izin" kuralının kapsadığı trafiği engellemez.
     */
    private static void appendMininet(List<Applied> applied, StringBuilder out) {
        List<AclRule> rules = applied.stream().map(Applied::rule).toList();
        Map<String, Probe> probes = new LinkedHashMap<>();
        List<String> notlar = new ArrayList<>();

        for (Applied a : applied) {
            AclRule r = a.rule();
            Optional<String> hedef = hostIn(r.destination(), HEDEF_SIRASI, null);
            Optional<String> kaynak = hostIn(r.source(), KAYNAK_SIRASI, hedef.orElse(null));
            if (hedef.isEmpty() || kaynak.isEmpty()) {
                notlar.add(r.id() + ": kuralın " + (hedef.isEmpty() ? "hedefi" : "kaynağı")
                        + " test topolojisinde yok, trafikle denenemez");
                continue;
            }
            String src = kaynak.get();
            String dst = hedef.get();
            String srcIp = MININET.get(src);
            String dstIp = MININET.get(dst);

            // ping her hedefte işe yarar: dinleyen bir sunucu gerekmez.
            probe(probes, new Probe(src, srcIp, dst, dstIp, Protocol.ICMP, 0));
            // TCP yalnızca gerçekten dinlenen adres ve portlarda anlamlı.
            if (dstIp.equals(HTTP_SUNUCU)) {
                for (int port : DINLENEN_PORTLAR) {
                    probe(probes, new Probe(src, srcIp, dst, dstIp, Protocol.TCP, port));
                }
            }
            if (r.protocol() == Protocol.TCP
                    && !(dstIp.equals(HTTP_SUNUCU) && DINLENEN_PORTLAR.contains(r.destinationPort().from()))) {
                notlar.add(r.id() + ": " + dst + " üzerinde " + r.destinationPort()
                        + " portunu dinleyen sunucu yok, bu kural trafikle sınanamaz (topolojide yalnızca "
                        + HTTP_SUNUCU + " 80 ve 443'te dinliyor)");
            }
            if (r.protocol() == Protocol.UDP) {
                notlar.add(r.id() + ": topolojide UDP dinleyen hizmet yok, bu kural trafikle sınanamaz");
            }
        }

        if (probes.isEmpty()) {
            out.append("  Uygulanan kuralların hiçbiri test topolojisiyle denenemiyor.\n");
        } else {
            out.append("  Mininet CLI'sinde (mininet> satırında) çalıştırın. Beklenen sonuçlar kuralların\n")
                    .append("  tamamına göre hesaplandı: büyük öncelik sayısı önce değerlendirilir, eşleşen\n")
                    .append("  ilk kural kararı verir, hiçbiri eşleşmezse öncelik 1'deki varsayılan izin geçerlidir.\n");
            int n = 1;
            for (Probe p : probes.values()) {
                Optional<AclRule> decided = decide(rules, p);
                boolean izin = decided.map(r -> r.action() == Action.ALLOW).orElse(true);
                String karar = decided
                        .map(r -> r.id() + " [" + r.priority() + "] " + r.action().irValue())
                        .orElse("varsayılan politika [" + AclRule.DEFAULT_POLICY_PRIORITY + "] izin");
                out.append('\n').append("  ").append(n++).append(") ").append(p.srcHost()).append(" → ")
                        .append(p.dstHost()).append(' ').append(p.protocol().irValue())
                        .append(p.protocol() == Protocol.TCP ? "/" + p.port() : "").append('\n');
                if (p.protocol() == Protocol.TCP) {
                    out.append("     ").append(p.srcHost())
                            .append(" curl -s -m 3 -o /dev/null -w '%{http_code}\\n' http://")
                            .append(p.dstIp()).append(':').append(p.port()).append('\n')
                            .append("     beklenen: ").append(izin ? "200" : "000  (kural engelliyor)").append('\n');
                } else {
                    out.append("     ").append(p.srcHost()).append(" ping -c 2 -W 2 ").append(p.dstIp()).append('\n')
                            .append("     beklenen: ").append(izin ? "yanıt gelir" : "%100 paket kaybı").append('\n');
                }
                out.append("     karar veren: ").append(karar).append('\n');
            }
        }

        if (!notlar.isEmpty()) {
            out.append("\n  Notlar:\n");
            for (String not : notlar) {
                out.append("  - ").append(not).append('\n');
            }
        }
        out.append("\n  Karşılaştırma için: dosyada \"islem\": \"temizle\" ile kuralları kaldırıp aynı\n")
                .append("  komutları yeniden çalıştırın; varsayılan politika izin verdiği için hepsi geçmelidir.\n");
    }

    /** Denenecek tek bir trafik örneği. */
    private record Probe(String srcHost, String srcIp, String dstHost, String dstIp, Protocol protocol, int port) {
        String key() {
            return srcHost + ">" + dstHost + "/" + protocol + "/" + port;
        }
    }

    private static void probe(Map<String, Probe> probes, Probe p) {
        probes.putIfAbsent(p.key(), p);
    }

    /**
     * Kuralları öncelik sırasıyla (büyük değer önce, SRS Çizelge 2.5) değerlendirir ve kararı veren
     * ilk kuralı döndürür. Boş dönerse varsayılan politika geçerlidir.
     */
    private static Optional<AclRule> decide(List<AclRule> rules, Probe p) {
        return rules.stream()
                .sorted(Comparator.comparingInt(AclRule::priority).reversed())
                .filter(r -> matches(r, p))
                .findFirst();
    }

    private static boolean matches(AclRule r, Probe p) {
        if (!r.source().contains(IpPrefix.parse(p.srcIp())) || !r.destination().contains(IpPrefix.parse(p.dstIp()))) {
            return false;
        }
        if (r.protocol() != Protocol.ANY && r.protocol() != p.protocol()) {
            return false;
        }
        return !r.protocol().hasPorts() || r.destinationPort().contains(new PortRange(p.port(), p.port()));
    }

    // ------------------------------------------------------------------ yardımcılar

    /** Uygulanan kural, kullanıcının yazdığı adlar ve denetleyicide oluşan kurallar. */
    private record Applied(AclRule rule, CandidateRule candidate, List<ControllerRule> created) {
    }

    /**
     * Verilen önekin içine düşen ilk topoloji hostunu bulur. {@code haric} verilirse o host
     * atlanır (kaynak ile hedefin aynı host olmaması için).
     */
    private static Optional<String> hostIn(IpPrefix prefix, List<String> order, String haric) {
        for (String name : order) {
            if (name.equals(haric)) {
                continue;
            }
            if (prefix.contains(IpPrefix.parse(MININET.get(name)))) {
                return Optional.of(name);
            }
        }
        return Optional.empty();
    }

    private static String describeCandidate(AclRule r, CandidateRule c) {
        String port = r.protocol().hasPorts() ? " " + c.portName()
                + (c.portName().equals(r.destinationPort().toString()) ? "" : " (" + r.destinationPort() + ")") : "";
        return String.format("%-3s [%5d] %-4s %s → %s %s%s", r.id(), r.priority(), r.action().irValue(),
                named(c.sourceName(), r.source()), named(c.destinationName(), r.destination()),
                r.protocol().irValue(), port);
    }

    private static String named(String name, IpPrefix prefix) {
        String p = prefix.toString();
        return name.equals(p) || name.equals("any") ? p : name + " (" + p + ")";
    }

    static void appendControllerRules(List<ControllerRule> rules, StringBuilder out) {
        if (rules.isEmpty()) {
            out.append("  (ağda hiç kural yok)\n");
            return;
        }
        for (ControllerRule r : rules) {
            AclRule a = r.rule();
            out.append(String.format("  %-22s [%5d] %-4s %s → %s %s%s%s%n", r.controllerId(), a.priority(),
                    a.action().irValue(), a.source(), a.destination(), a.protocol().irValue(),
                    a.protocol().hasPorts() ? " " + a.destinationPort() : "",
                    a.isDefaultPolicy() ? "   (varsayılan politika)" : ""));
        }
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

    /** Kuralları doğrulayıcıdan geçirerek adları adreslere çevirir; hata varsa yazdırıp null döndürür. */
    @SuppressWarnings("unchecked")
    private static List<CandidateRule> resolveRules(List<Object> rules, Inventory inventory, StringBuilder out) {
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
            out.append("\n'kurallar' bölümünde hata var, hiçbir şey uygulanmadı:\n");
            for (ValidationIssue i : result.errors()) {
                out.append("  - ").append(i.path().replace(IrValidator.RULES, "kurallar")).append(": ")
                        .append(i.message()).append('\n');
            }
            return null;
        }
        return result.rules();
    }
}
