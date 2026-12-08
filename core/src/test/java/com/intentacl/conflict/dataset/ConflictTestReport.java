package com.intentacl.conflict.dataset;

import com.intentacl.conflict.ConflictType;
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
 * Test vakası çalıştırmalarının raporu. Üç çıktı üretir:
 * <ul>
 *   <li>{@code rapor.md}: insan tarafından okunacak özet, tür bazında sayılar ve her vakanın sonucu</li>
 *   <li>{@code rapor.json}: aynı bilgilerin makinece okunabilir hâli</li>
 *   <li>{@link #summary()}: konsola yazılan kısa özet</li>
 * </ul>
 */
public final class ConflictTestReport {

    /** NFR-REL-02: her çakışma türünden en az bu kadar vaka gerekir. */
    public static final int MIN_CASES_PER_TYPE = 20;

    /** Hiç çakışma beklenmeyen vakaların tablodaki adı. */
    static final String NO_CONFLICT = "CAKISMA_YOK";

    private final List<CaseResult> results = new ArrayList<>();

    public synchronized void add(CaseResult r) {
        results.add(r);
    }

    public synchronized List<CaseResult> results() {
        return results.stream().sorted(Comparator.comparing(r -> r.testCase().id())).toList();
    }

    public long passedCount() {
        return results().stream().filter(CaseResult::passed).count();
    }

    /** Satır: tür (veya {@value #NO_CONFLICT}); değer: [vaka sayısı, geçen vaka sayısı]. */
    public Map<String, long[]> countsPerType() {
        Map<String, long[]> counts = new LinkedHashMap<>();
        for (ConflictType t : ConflictType.values()) {
            counts.put(t.name(), new long[2]);
        }
        counts.put(NO_CONFLICT, new long[2]);
        for (CaseResult r : results()) {
            List<String> types = r.testCase().expected().isEmpty()
                    ? List.of(NO_CONFLICT)
                    : r.testCase().expected().stream().map(e -> e.type().name()).distinct().toList();
            for (String t : types) {
                long[] c = counts.get(t);
                c[0]++;
                if (r.passed()) {
                    c[1]++;
                }
            }
        }
        return counts;
    }

    /** Vaka sayısı {@value #MIN_CASES_PER_TYPE}'den az olan türler. */
    public List<String> typesBelowMinimum() {
        return countsPerType().entrySet().stream()
                .filter(e -> e.getValue()[0] < MIN_CASES_PER_TYPE)
                .map(e -> e.getKey() + " (" + e.getValue()[0] + " vaka)")
                .toList();
    }

    // ------------------------------------------------------------------ çıktılar

    public String summary() {
        StringBuilder sb = new StringBuilder();
        List<CaseResult> all = results();
        sb.append("\n=== Çakışma denetleyicisi test vakaları ===\n");
        sb.append(String.format("Toplam: %d vaka, geçen: %d, kalan: %d%n", all.size(), passedCount(),
                all.size() - passedCount()));
        sb.append(String.format("%-26s %6s %6s%n", "Tür", "Vaka", "Geçen"));
        countsPerType().forEach((t, c) -> sb.append(String.format("%-26s %6d %6d%n", t, c[0], c[1])));
        for (CaseResult r : all) {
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
        List<CaseResult> all = results();
        StringBuilder sb = new StringBuilder();
        sb.append("# Çakışma denetleyicisi test raporu\n\n");
        sb.append("- Tarih: ").append(OffsetDateTime.now().format(DateTimeFormatter.ISO_OFFSET_DATE_TIME)).append('\n');
        sb.append("- Toplam vaka: ").append(all.size()).append('\n');
        sb.append("- Geçen: ").append(passedCount()).append('\n');
        sb.append("- Kalan: ").append(all.size() - passedCount()).append('\n');
        sb.append("- Toplam denetim süresi: ")
                .append(String.format("%.2f ms", all.stream().mapToLong(CaseResult::durationMicros).sum() / 1000.0))
                .append("\n\n");
        sb.append("Her vaka üç yönden denetlenir: denetleyici beklenen sonucu buldu mu, dosyadaki beklenen sonuç ")
                .append("bağımsız doğrulayıcıyla aynı mı, sonuç deterministik mi.\n\n");

        sb.append("## Tür bazında (SRS NFR-REL-02: tür başına en az ").append(MIN_CASES_PER_TYPE)
                .append(" vaka, tamamı doğru)\n\n");
        sb.append("| Tür | Vaka | Geçen | Oran | En az ").append(MIN_CASES_PER_TYPE).append(" vaka |\n");
        sb.append("|---|---:|---:|---:|:---:|\n");
        countsPerType().forEach((t, c) -> sb.append("| ").append(t).append(" | ").append(c[0]).append(" | ")
                .append(c[1]).append(" | ").append(c[0] == 0 ? "-" : String.format("%%%.1f", 100.0 * c[1] / c[0]))
                .append(" | ").append(c[0] >= MIN_CASES_PER_TYPE ? "✔" : "✘").append(" |\n"));
        sb.append("\nBirden fazla türde çakışma içeren bir vaka her türün satırında sayılır.\n\n");

        sb.append("## Dosya bazında\n\n| Dosya | Vaka | Geçen |\n|---|---:|---:|\n");
        Map<String, long[]> perFile = new TreeMap<>();
        for (CaseResult r : all) {
            long[] c = perFile.computeIfAbsent(r.testCase().file(), k -> new long[2]);
            c[0]++;
            if (r.passed()) {
                c[1]++;
            }
        }
        perFile.forEach((f, c) -> sb.append("| ").append(f).append(" | ").append(c[0]).append(" | ").append(c[1])
                .append(" |\n"));

        List<CaseResult> failed = all.stream().filter(r -> !r.passed()).toList();
        sb.append("\n## Kalan vakalar\n\n");
        if (failed.isEmpty()) {
            sb.append("Yok.\n");
        } else {
            for (CaseResult r : failed) {
                sb.append("```\n").append(r.describe()).append("```\n\n");
            }
        }

        sb.append("\n## Bütün vakalar\n\n");
        sb.append("| Vaka | Beklenen | Bulunan | Doğrulayıcı | Deterministik | Süre (µs) | Sonuç |\n");
        sb.append("|---|---|---|:---:|:---:|---:|:---:|\n");
        for (CaseResult r : all) {
            sb.append("| ").append(r.testCase().id())
                    .append(" | ").append(shortList(r.testCase().expected()))
                    .append(" | ").append(shortList(r.actual().stream().map(ExpectedConflict::of).toList()))
                    .append(" | ").append(r.oracleAgrees() ? "✔" : "✘")
                    .append(" | ").append(r.deterministic() ? "✔" : "✘")
                    .append(" | ").append(r.durationMicros())
                    .append(" | ").append(r.passed() ? "GEÇTİ" : "**KALDI**").append(" |\n");
        }
        return sb.toString();
    }

    private static String shortList(List<ExpectedConflict> list) {
        if (list.isEmpty()) {
            return "—";
        }
        return String.join("<br>", list.stream().sorted()
                .map(e -> e.type() + " " + e.candidateId() + "↔" + e.otherId()).toList());
    }

    Map<String, Object> json() {
        List<CaseResult> all = results();
        Map<String, Object> root = new LinkedHashMap<>();
        root.put("tarih", OffsetDateTime.now().format(DateTimeFormatter.ISO_OFFSET_DATE_TIME));
        root.put("toplam", all.size());
        root.put("gecen", passedCount());
        root.put("kalan", all.size() - passedCount());

        Map<String, Object> types = new LinkedHashMap<>();
        countsPerType().forEach((t, c) -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("vaka", c[0]);
            m.put("gecen", c[1]);
            types.put(t, m);
        });
        root.put("tur_bazinda", types);

        List<Object> cases = new ArrayList<>();
        for (CaseResult r : all) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("dosya", r.testCase().file());
            m.put("ad", r.testCase().name());
            m.put("sonuc", r.passed() ? "GECTI" : "KALDI");
            m.put("beklenen", r.testCase().expected().stream().sorted().map(ExpectedConflict::toJson).toList());
            m.put("bulunan", r.actual().stream().map(c -> {
                Map<String, Object> e = ExpectedConflict.of(c).toJson();
                e.put("kesisim", c.intersection());
                e.put("aciklama", c.description());
                return (Object) e;
            }).toList());
            m.put("dogrulayici_uyumlu", r.oracleAgrees());
            m.put("deterministik", r.deterministic());
            m.put("sure_mikrosaniye", r.durationMicros());
            m.put("sorunlar", r.problems());
            cases.add(m);
        }
        root.put("vakalar", cases);
        return root;
    }
}
