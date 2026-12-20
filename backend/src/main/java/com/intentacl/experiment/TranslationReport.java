package com.intentacl.experiment;

import com.intentacl.translation.PromptTemplate;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Çeviri deneyinin raporu: her niyet cümlesinin sonucu ve özet sayılar.
 *
 * <p>İki dosya yazar. Markdown rapor bitirme raporuna doğrudan alınabilecek özet çizelgeleri,
 * JSON dosyası ise her denemenin ham kaydını içerir (SRS FR-13: sağlayıcı, model, istem şablonu
 * sürümü, ham çıktı, gecikme, token sayıları, tahmini maliyet).
 */
public final class TranslationReport {

    private static final ObjectMapper JSON = JsonMapper.builder().build();

    private final String provider;
    private final String model;
    private final List<TranslationScorer.CaseScore> scores;
    private final long wallClockMillis;

    public TranslationReport(String provider, String model,
                             List<TranslationScorer.CaseScore> scores, long wallClockMillis) {
        this.provider = provider;
        this.model = model;
        this.scores = List.copyOf(scores);
        this.wallClockMillis = wallClockMillis;
    }

    public int total() {
        return scores.size();
    }

    public long correct() {
        return scores.stream().filter(TranslationScorer.CaseScore::isCorrect).count();
    }

    public double accuracy() {
        return total() == 0 ? 0.0 : 100.0 * correct() / total();
    }

    /**
     * Sağlayıcının hata döndürdüğü cümle sayısı. Modelin kendi arızasıdır (zaman aşımı, tekrar
     * sınırı, bozuk yanıt); doğruluk oranından ayrı bildirilmelidir, çünkü modelin niyeti yanlış
     * anlaması ile hiç yanıt verememesi farklı bulgulardır.
     */
    public long providerErrors() {
        return scores.stream().filter(s -> s.result().lastAttempt().status()
                == com.intentacl.translation.TranslationAttempt.Status.PROVIDER_ERROR).count();
    }

    /** Kalıba göre {toplam, doğru}. */
    public Map<String, long[]> byPattern() {
        return groupBy(TranslationScorer.CaseScore::pattern);
    }

    /** Sonuç türüne göre sayılar. */
    public Map<String, Long> outcomes() {
        return countBy(s -> s.outcome().name());
    }

    public List<TranslationScorer.CaseScore> scores() {
        return scores;
    }

    private Map<String, long[]> groupBy(java.util.function.Function<TranslationScorer.CaseScore, String> key) {
        Map<String, long[]> result = new TreeMap<>();
        for (TranslationScorer.CaseScore s : scores) {
            long[] counts = result.computeIfAbsent(key.apply(s), k -> new long[2]);
            counts[0]++;
            if (s.isCorrect()) {
                counts[1]++;
            }
        }
        return result;
    }

    private Map<String, Long> countBy(java.util.function.Function<TranslationScorer.CaseScore, String> key) {
        Map<String, Long> result = new TreeMap<>();
        for (TranslationScorer.CaseScore s : scores) {
            result.merge(key.apply(s), 1L, Long::sum);
        }
        return result;
    }

    private long[] latencies() {
        return scores.stream().mapToLong(s -> s.result().totalDurationMillis()).sorted().toArray();
    }

    /** Ortanca gecikme; deneyde ortalamadan daha bilgilendiricidir. */
    public long medianLatency() {
        long[] values = latencies();
        return values.length == 0 ? 0 : values[values.length / 2];
    }

    public long meanLatency() {
        long[] values = latencies();
        return values.length == 0 ? 0 : (long) java.util.Arrays.stream(values).average().orElse(0);
    }

    public int totalTokens() {
        return scores.stream().mapToInt(s -> s.result().totalTokens()).sum();
    }

    public double totalCost() {
        return scores.stream().mapToDouble(s -> s.result().totalCost()).sum();
    }

    // ------------------------------------------------------------------ yazma

    public void writeTo(Path directory) {
        try {
            Files.createDirectories(directory);
            Files.writeString(directory.resolve("ceviri-raporu.md"), markdown());
            Files.writeString(directory.resolve("ceviri-sonuclari.json"),
                    JSON.writerWithDefaultPrettyPrinter().writeValueAsString(json()));
            Files.writeString(directory.resolve("ceviri-sonuclari.csv"), csv());
        } catch (IOException e) {
            throw new UncheckedIOException("Rapor yazılamadı: " + directory, e);
        }
    }

    public String markdown() {
        StringBuilder sb = new StringBuilder();
        sb.append("# Çeviri deneyi raporu\n\n");
        sb.append("Bu dosya deney ekranı ya da `TranslationExperimentTest` tarafından üretilmiştir; elle düzenlenmez.\n\n");
        sb.append("| Alan | Değer |\n|---|---|\n");
        sb.append("| Sağlayıcı | ").append(provider).append(" |\n");
        sb.append("| Model | ").append(model).append(" |\n");
        sb.append("| İstem şablonu | ").append(PromptTemplate.VERSION).append(" |\n");
        sb.append("| Niyet cümlesi | ").append(total()).append(" |\n");
        sb.append("| Zaman | ").append(Instant.now()).append(" |\n");
        sb.append("| Toplam süre | ").append(wallClockMillis / 1000).append(" sn |\n\n");

        sb.append("## Genel sonuç\n\n");
        sb.append(String.format("**Doğruluk: %%%.1f** (%d / %d)%n%n", accuracy(), correct(), total()));

        sb.append("| Sonuç | Sayı | Oran |\n|---|---:|---:|\n");
        countBy(s -> s.outcome().name()).forEach((k, v) ->
                sb.append("| ").append(k).append(" | ").append(v).append(" | ")
                        .append(String.format("%%%.1f", 100.0 * v / total())).append(" |\n"));

        sb.append("\n## Kalıba göre doğruluk\n\n");
        appendGroup(sb, "Kalıp", groupBy(TranslationScorer.CaseScore::pattern));

        sb.append("\n## Deneme sayısı dağılımı\n\n");
        sb.append("SRS FR-10: şema hatasında en fazla iki yeniden deneme.\n\n");
        appendCounts(sb, "Deneme", countBy(s -> String.valueOf(s.attempts())));

        sb.append("\n## Sağlayıcı hataları\n\n");
        sb.append("Modelin hiç yanıt veremediği cümleler (zaman aşımı, tekrar sınırı, bozuk yanıt). ");
        sb.append("Niyeti yanlış anlamaktan ayrı bir bulgudur.\n\n");
        sb.append("| Ölçü | Değer |\n|---|---:|\n");
        sb.append("| Sağlayıcı hatası | ").append(providerErrors()).append(" |\n");
        sb.append("| Oranı | ").append(String.format("%%%.1f", 100.0 * providerErrors() / total()))
                .append(" |\n");

        sb.append("\n## Gecikme ve maliyet\n\n");
        sb.append("| Ölçü | Değer |\n|---|---:|\n");
        sb.append("| Ortanca gecikme | ").append(medianLatency()).append(" ms |\n");
        sb.append("| Ortalama gecikme | ").append(meanLatency()).append(" ms |\n");
        sb.append("| Toplam token | ").append(totalTokens()).append(" |\n");
        sb.append("| Tahmini maliyet | ").append(String.format("%.4f USD", totalCost())).append(" |\n");

        List<TranslationScorer.CaseScore> wrong =
                scores.stream().filter(s -> !s.isCorrect()).toList();
        sb.append("\n## Yanlış sonuçlar (").append(wrong.size()).append(")\n\n");
        if (wrong.isEmpty()) {
            sb.append("Yok.\n");
        } else {
            sb.append("| Cümle | Kalıp | Sonuç | Niyet | Açıklama |\n|---|---|---|---|---|\n");
            for (TranslationScorer.CaseScore s : wrong) {
                sb.append("| ").append(s.intentId())
                        .append(" | ").append(s.pattern())
                        .append(" | ").append(s.outcome())
                        .append(" | ").append(escape(s.intent()))
                        .append(" | ").append(escape(s.detail()))
                        .append(" |\n");
            }
        }
        return sb.toString();
    }

    private void appendGroup(StringBuilder sb, String header, Map<String, long[]> groups) {
        sb.append("| ").append(header).append(" | Doğru | Toplam | Oran |\n|---|---:|---:|---:|\n");
        groups.forEach((k, v) -> sb.append("| ").append(k).append(" | ").append(v[1])
                .append(" | ").append(v[0]).append(" | ")
                .append(String.format("%%%.1f", 100.0 * v[1] / v[0])).append(" |\n"));
    }

    private void appendCounts(StringBuilder sb, String header, Map<String, Long> counts) {
        sb.append("| ").append(header).append(" | Cümle | Oran |\n|---|---:|---:|\n");
        counts.forEach((k, v) -> sb.append("| ").append(k).append(" | ").append(v).append(" | ")
                .append(String.format("%%%.1f", 100.0 * v / total())).append(" |\n"));
    }

    /** CSV başlığı. Ayraç noktalı virgüldür (Türkçe Excel varsayılanı). */
    public static final String CSV_HEADER =
            "cumle_id;vaka_id;kalip;niyet;sonuc;aciklama;deneme;gecikme_ms;token;tahmini_maliyet_usd";

    /**
     * Cümle başına bir satırlık CSV (SRS FR-46). Excel'in Türkçe karakterleri doğru açması için UTF-8 BOM ile
     * başlar. Hücre "=", "+", "-", "@" ile başlıyorsa önüne tek tırnak konur: modelin ürettiği bir metin
     * elektronik tabloda formül olarak çalışmasın.
     */
    public String csv() {
        StringBuilder sb = new StringBuilder("\uFEFF").append(CSV_HEADER).append("\r\n");
        for (TranslationScorer.CaseScore s : scores) {
            sb.append(String.join(";", cell(s.intentId()), cell(s.caseId()), cell(s.pattern()), cell(s.intent()),
                    cell(s.outcome().name()), cell(s.detail()), String.valueOf(s.attempts()),
                    String.valueOf(s.result().totalDurationMillis()), String.valueOf(s.result().totalTokens()),
                    String.format(java.util.Locale.ROOT, "%.6f", s.result().totalCost()))).append("\r\n");
        }
        return sb.toString();
    }

    static String cell(String value) {
        String v = value == null ? "" : value;
        if (!v.isEmpty() && "=+-@\t\r".indexOf(v.charAt(0)) >= 0) {
            v = "'" + v;
        }
        if (v.contains(";") || v.contains("\"") || v.contains("\n") || v.contains("\r")) {
            v = "\"" + v.replace("\"", "\"\"") + "\"";
        }
        return v;
    }

    private static String escape(String value) {
        return value.replace("|", "\\|").replace("\n", " ");
    }

    public Map<String, Object> json() {
        Map<String, Object> root = new LinkedHashMap<>();
        root.put("saglayici", provider);
        root.put("model", model);
        root.put("istem_surumu", PromptTemplate.VERSION);
        root.put("zaman", Instant.now().toString());
        root.put("cumle_sayisi", total());
        root.put("dogru", correct());
        root.put("dogruluk_yuzde", accuracy());
        root.put("saglayici_hatasi", providerErrors());
        root.put("ortanca_gecikme_ms", medianLatency());
        root.put("toplam_token", totalTokens());
        root.put("tahmini_maliyet_usd", totalCost());

        List<Object> items = new ArrayList<>();
        for (TranslationScorer.CaseScore s : scores) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("cumle_id", s.intentId());
            item.put("vaka_id", s.caseId());
            item.put("kalip", s.pattern());
            item.put("niyet", s.intent());
            item.put("sonuc", s.outcome().name());
            item.put("aciklama", s.detail());
            item.put("ceviri", s.result().toJson());
            items.add(item);
        }
        root.put("sonuclar", items);
        return root;
    }
}
