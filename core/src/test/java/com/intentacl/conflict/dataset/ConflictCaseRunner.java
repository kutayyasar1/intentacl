package com.intentacl.conflict.dataset;

import com.intentacl.conflict.ConflictContext;
import com.intentacl.conflict.ConflictDetector;
import com.intentacl.conflict.ConflictReport;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Test motoru: bir test vakasını çakışma denetleyicisinde çalıştırır ve sonucu üç yönden denetler.
 * <ol>
 *   <li><b>Doğruluk:</b> bulunan çakışmalar beklenenlerle birebir aynı mı (tür, ciddiyet, iki kimlik)?
 *       Eksik de fazla da hata sayılır.</li>
 *   <li><b>Test verisinin doğruluğu:</b> dosyadaki beklenen sonuç, denetleyiciden bağımsız
 *       {@link SemanticOracle} ile aynı mı?</li>
 *   <li><b>Deterministiklik</b> (SRS NFR-REL-01): aynı girdi tekrar çalıştırıldığında ve aktif kuralların,
 *       aday kuralların ve korunan akışların sırası ters çevrildiğinde sonuç değişmiyor mu?</li>
 * </ol>
 */
public final class ConflictCaseRunner {

    private final ConflictDetector detector;

    public ConflictCaseRunner(ConflictDetector detector) {
        this.detector = detector;
    }

    public static ConflictCaseRunner withDefaults() {
        return new ConflictCaseRunner(ConflictDetector.withDefaults());
    }

    public CaseResult run(ConflictCase testCase) {
        List<ExpectedConflict> oracle = SemanticOracle.expectedFor(testCase.context());
        ConflictReport report;
        long start = System.nanoTime();
        try {
            report = detector.detect(testCase.context());
        } catch (RuntimeException e) {
            return new CaseResult(testCase, List.of(), testCase.expected(), List.of(), oracle, null, e,
                    (System.nanoTime() - start) / 1_000);
        }
        long micros = (System.nanoTime() - start) / 1_000;

        List<ExpectedConflict> actual = report.conflicts().stream().map(ExpectedConflict::of).toList();
        return new CaseResult(testCase, report.conflicts(),
                difference(testCase.expected(), actual),
                difference(actual, testCase.expected()),
                oracle, checkDeterminism(testCase.context(), report), null, micros);
    }

    private String checkDeterminism(ConflictContext context, ConflictReport first) {
        ConflictReport again = detector.detect(context);
        if (!again.equals(first)) {
            return "aynı girdiyle ikinci çalıştırma farklı sonuç verdi: " + again.conflicts();
        }
        ConflictContext reordered = new ConflictContext(reversed(context.activeRules()),
                reversed(context.candidateRules()), reversed(context.protectedFlows()));
        ConflictReport other = detector.detect(reordered);
        if (!other.equals(first)) {
            return "kuralların sırası ters çevrilince sonuç değişti: " + other.conflicts();
        }
        return null;
    }

    private static <T> List<T> reversed(List<T> list) {
        List<T> copy = new ArrayList<>(list);
        Collections.reverse(copy);
        return copy;
    }

    /** Çoklu küme farkı: {@code a}'da olup {@code b}'de (aynı sayıda) olmayanlar. */
    static List<ExpectedConflict> difference(List<ExpectedConflict> a, List<ExpectedConflict> b) {
        Map<ExpectedConflict, Integer> remaining = new HashMap<>();
        b.forEach(x -> remaining.merge(x, 1, Integer::sum));
        List<ExpectedConflict> result = new ArrayList<>();
        for (ExpectedConflict x : a.stream().sorted().toList()) {
            int n = remaining.getOrDefault(x, 0);
            if (n > 0) {
                remaining.put(x, n - 1);
            } else {
                result.add(x);
            }
        }
        return result;
    }
}
