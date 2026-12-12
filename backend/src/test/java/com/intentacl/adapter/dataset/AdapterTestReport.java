package com.intentacl.adapter.dataset;

import com.intentacl.adapter.ControllerCall;
import com.intentacl.adapter.dataset.AdapterCase.Operation;
import com.intentacl.testutil.JsonWriter;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Bağdaştırıcı test vakalarının raporu. Çakışma denetleyicisinin raporuyla aynı biçimdedir:
 * <ul>
 *   <li>{@code rapor.md}: insan tarafından okunacak özet; işlem bazında sayılar, kalan vakalar,
 *       bütün vakaların tablosu</li>
 *   <li>{@code rapor.json}: aynı bilgilerin makinece okunabilir hâli</li>
 *   <li>{@link #summary()}: konsola yazılan kısa özet</li>
 * </ul>
 *
 * <p>Ayrıca her vakada bağdaştırıcının kaydettiği REST çağrıları raporda yer alır; böylece
 * denetim kaydına (SRS FR-40) ne yazılacağı dosyadan görülebilir.
 */
public final class AdapterTestReport {

    private final List<AdapterCaseResult> results = new ArrayList<>();

    public synchronized void add(AdapterCaseResult result) {
        results.add(result);
    }

    public synchronized List<AdapterCaseResult> results() {
        return results.stream().sorted(Comparator.comparing(r -> r.testCase().id())).toList();
    }

    public long passedCount() {
        return results().stream().filter(AdapterCaseResult::passed).count();
    }

    /** Satır: işlem; değer: [vaka sayısı, geçen vaka sayısı]. */
    public Map<String, long[]> countsPerOperation() {
        Map<String, long[]> counts = new LinkedHashMap<>();
        for (Operation op : Operation.values()) {
            counts.put(op.name(), new long[2]);
        }
        for (AdapterCaseResult r : results()) {
            long[] c = counts.get(r.testCase().operation().name());
            c[0]++;
            if (r.passed()) {
                c[1]++;
            }
        }
        return counts;
    }

    /** Hiç vakası olmayan işlemler. Her işlemin en az bir vakası olmalıdır. */
    public List<String> operationsWithoutCases() {
        return countsPerOperation().entrySet().stream()
                .filter(e -> e.getValue()[0] == 0)
                .map(Map.Entry::getKey)
                .toList();
    }

    /** Toplam kaydedilen REST çağrısı sayısı. */
    public long totalCalls() {
        return results().stream().mapToLong(r -> r.calls().size()).sum();
    }

    // ------------------------------------------------------------------ çıktılar

    public String summary() {
        List<AdapterCaseResult> all = results();
        StringBuilder sb = new StringBuilder();
        sb.append("\n=== Ryu bağdaştırıcısı test vakaları ===\n");
        sb.append(String.format("Toplam: %d vaka, geçen: %d, kalan: %d, kaydedilen çağrı: %d%n",
                all.size(), passedCount(), all.size() - passedCount(), totalCalls()));
        sb.append(String.format("%-16s %6s %6s%n", "İşlem", "Vaka", "Geçen"));
        countsPerOperation().forEach((op, c) -> sb.append(String.format("%-16s %6d %6d%n", op, c[0], c[1])));
        for (AdapterCaseResult r : all) {
            if (!r.passed()) {
                sb.append('\n').append(r.describe());
            }
        }
        return sb.toString();
    }

    public void writeTo(Path dir) {
        try {
            Files.createDirectories(dir);
            Files.writeString(dir.resolve("rapor.md"), markdown(), StandardCharsets.UTF_8);
            Files.writeString(dir.resolve("rapor.json"), JsonWriter.write(json()), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    String markdown() {
        List<AdapterCaseResult> all = results();
        StringBuilder sb = new StringBuilder();
        sb.append("# Ryu bağdaştırıcısı (YB-12) test raporu\n\n");
        sb.append("- Tarih: ").append(OffsetDateTime.now().format(DateTimeFormatter.ISO_OFFSET_DATE_TIME))
                .append('\n');
        sb.append("- Toplam vaka: ").append(all.size()).append('\n');
        sb.append("- Geçen: ").append(passedCount()).append('\n');
        sb.append("- Kalan: ").append(all.size() - passedCount()).append('\n');
        sb.append("- Kaydedilen REST çağrısı: ").append(totalCalls()).append('\n');
        sb.append("- Toplam süre: ")
                .append(String.format("%.2f ms",
                        all.stream().mapToLong(AdapterCaseResult::durationMicros).sum() / 1000.0))
                .append("\n\n");
        sb.append("Her vaka beş yönden denetlenir: gönderilen istekler (yöntem, yol, gövde ve alan sırası), ")
                .append("işlemin döndürdüğü kurallar, beklenen sonuç ve hata iletisi, her istek için bir çağrı ")
                .append("kaydı (SRS FR-40) ve vakadaki hazır yanıtların tamamının kullanılmış olması.\n\n");
        sb.append("Yanıtlar, `docs/ryu-deneme-notlari.md` 6. bölümünde gerçek Ryu'dan kaydedilmiş ")
                .append("çıktılardır; bu testler sanal makine kapalıyken de çalışır. Gerçek Ryu'ya karşı ")
                .append("çalışan sınama: `RyuIntegrationTest`.\n\n");

        sb.append("## İşlem bazında\n\n| İşlem | Vaka | Geçen | Oran |\n|---|---:|---:|---:|\n");
        countsPerOperation().forEach((op, c) -> sb.append("| ").append(op.toLowerCase(java.util.Locale.ROOT))
                .append(" | ").append(c[0]).append(" | ").append(c[1]).append(" | ")
                .append(c[0] == 0 ? "-" : String.format("%%%.1f", 100.0 * c[1] / c[0])).append(" |\n"));

        sb.append("\n## Dosya bazında\n\n| Dosya | Vaka | Geçen |\n|---|---:|---:|\n");
        Map<String, long[]> perFile = new TreeMap<>();
        for (AdapterCaseResult r : all) {
            long[] c = perFile.computeIfAbsent(r.testCase().file(), k -> new long[2]);
            c[0]++;
            if (r.passed()) {
                c[1]++;
            }
        }
        perFile.forEach((f, c) -> sb.append("| ").append(f).append(" | ").append(c[0]).append(" | ")
                .append(c[1]).append(" |\n"));

        List<AdapterCaseResult> failed = all.stream().filter(r -> !r.passed()).toList();
        sb.append("\n## Kalan vakalar\n\n");
        if (failed.isEmpty()) {
            sb.append("Yok.\n");
        } else {
            for (AdapterCaseResult r : failed) {
                sb.append("```\n").append(r.describe()).append("```\n\n");
            }
        }

        sb.append("\n## Bütün vakalar\n\n");
        sb.append("| Vaka | İşlem | İstek | Kayıt | Sonuç | Süre (µs) | Durum |\n");
        sb.append("|---|---|---:|---:|---|---:|:---:|\n");
        for (AdapterCaseResult r : all) {
            sb.append("| ").append(r.testCase().name())
                    .append(" | ").append(r.testCase().operation().name().toLowerCase(java.util.Locale.ROOT))
                    .append(" | ").append(r.actualRequests().size())
                    .append(" | ").append(r.calls().size())
                    .append(" | ").append(r.errorMessage() == null ? "başarılı" : "hata")
                    .append(" | ").append(r.durationMicros())
                    .append(" | ").append(r.passed() ? "GEÇTİ" : "**KALDI**").append(" |\n");
        }
        return sb.toString();
    }

    Map<String, Object> json() {
        List<AdapterCaseResult> all = results();
        Map<String, Object> root = new LinkedHashMap<>();
        root.put("tarih", OffsetDateTime.now().format(DateTimeFormatter.ISO_OFFSET_DATE_TIME));
        root.put("toplam", all.size());
        root.put("gecen", passedCount());
        root.put("kalan", all.size() - passedCount());
        root.put("kaydedilen_cagri", totalCalls());

        Map<String, Object> operations = new LinkedHashMap<>();
        countsPerOperation().forEach((op, c) -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("vaka", c[0]);
            m.put("gecen", c[1]);
            operations.put(op.toLowerCase(java.util.Locale.ROOT), m);
        });
        root.put("islem_bazinda", operations);

        List<Object> cases = new ArrayList<>();
        for (AdapterCaseResult r : all) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("dosya", r.testCase().file());
            m.put("ad", r.testCase().name());
            m.put("islem", r.testCase().operation().name().toLowerCase(java.util.Locale.ROOT));
            m.put("sonuc", r.passed() ? "GECTI" : "KALDI");
            m.put("istekler", r.actualRequests().stream().map(req -> {
                Map<String, Object> q = new LinkedHashMap<>();
                q.put("yontem", req.method());
                q.put("yol", req.path());
                q.put("govde", req.body());
                return (Object) q;
            }).toList());
            m.put("cagrilar", r.calls().stream().map(ControllerCall::toJson).map(Object.class::cast).toList());
            m.put("hata", r.errorMessage() == null ? "" : r.errorMessage());
            m.put("ulasilabilir", r.reachable());
            m.put("sure_mikrosaniye", r.durationMicros());
            m.put("sorunlar", r.problems());
            cases.add(m);
        }
        root.put("vakalar", cases);
        return root;
    }
}
