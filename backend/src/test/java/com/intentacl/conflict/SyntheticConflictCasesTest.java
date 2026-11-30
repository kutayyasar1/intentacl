package com.intentacl.conflict;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * SRS NFR-REL-02: çakışma denetleyicisi, her çakışma türünden en az 20 vaka içeren sentetik
 * test kümesinde vakaların tamamını doğru sınıflandırmalıdır.
 */
class SyntheticConflictCasesTest {

    private static final int CASES_PER_TYPE = 25;

    private final ConflictDetector detector = ConflictDetector.withDefaults();

    @Test
    void allSyntheticCasesAreClassifiedCorrectly() {
        List<String> failures = new ArrayList<>();
        Map<ConflictType, Integer> countPerType = new EnumMap<>(ConflictType.class);
        int noConflictCases = 0;

        for (long seed = 1; seed <= 4; seed++) {
            for (SyntheticCaseGenerator.Case c : new SyntheticCaseGenerator(seed).generate(CASES_PER_TYPE)) {
                ConflictReport report = detector.detect(c.context());
                if (c.expected() == null) {
                    noConflictCases++;
                    if (!report.isEmpty()) {
                        failures.add(seed + "/" + c.name() + ": çakışma beklenmiyordu, bulunan " + report.conflicts()
                                + "\n    aday: " + c.candidate().describe() + "\n    aktif: " + c.active());
                    }
                    continue;
                }
                countPerType.merge(c.expected(), 1, Integer::sum);
                boolean ok = report.conflicts().size() == 1 && report.conflicts().get(0).type() == c.expected();
                if (!ok) {
                    failures.add(seed + "/" + c.name() + ": beklenen " + c.expected() + ", bulunan " + report.conflicts()
                            + "\n    aday: " + c.candidate().describe() + "\n    aktif: "
                            + c.active().stream().map(r -> r.describe()).toList()
                            + "\n    korunan: " + c.protectedFlows());
                }
            }
        }

        for (ConflictType type : ConflictType.values()) {
            assertTrue(countPerType.getOrDefault(type, 0) >= 20,
                    type + " için en az 20 vaka gerekli, üretilen: " + countPerType.getOrDefault(type, 0));
        }
        assertTrue(noConflictCases >= 20);
        assertEquals(List.of(), failures, failures.size() + " vaka yanlış sınıflandırıldı:\n" + String.join("\n", failures));
    }
}
