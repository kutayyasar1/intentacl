package com.intentacl.conflict.dataset;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.DynamicContainer;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;

import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.fail;

/**
 * {@code datasets/cakisma/*.json} dosyalarındaki bütün test vakalarını çakışma denetleyicisinde
 * çalıştırır. Her dosya bir grup, her vaka ayrı bir test olarak görünür.
 *
 * <p>Çalıştırma sonunda rapor {@code core/target/cakisma-raporu/rapor.md} ve {@code rapor.json}
 * dosyalarına yazılır ve özet konsola basılır.
 *
 * <p>Yalnızca bu testleri çalıştırmak için proje kökünde:
 * {@code .\mvnw.cmd -pl core test -Dtest=ConflictDatasetTest}
 */
class ConflictDatasetTest {

    private static final ConflictTestReport REPORT = new ConflictTestReport();
    private static final ConflictCaseRunner RUNNER = ConflictCaseRunner.withDefaults();

    @TestFactory
    Stream<DynamicContainer> datasetCases() {
        Path dir = ConflictCaseFiles.dataDirectory();
        return ConflictCaseFiles.jsonFiles(dir).stream().map(file -> {
            List<ConflictCase> cases = ConflictCaseFiles.loadFile(file);
            return DynamicContainer.dynamicContainer(file.getFileName().toString(), file.toUri(),
                    cases.stream().map(c -> DynamicTest.dynamicTest(c.name(), () -> {
                        CaseResult r = RUNNER.run(c);
                        REPORT.add(r);
                        if (!r.passed()) {
                            fail("\n" + r.describe());
                        }
                    })));
        });
    }

    /** SRS NFR-REL-02: her çakışma türünden en az 20 vaka (ve en az 20 çakışmasız vaka) bulunmalı. */
    @Test
    void datasetHasAtLeastTwentyCasesPerConflictType() {
        ConflictTestReport counts = new ConflictTestReport();
        ConflictCaseFiles.loadDirectory(ConflictCaseFiles.dataDirectory())
                .forEach(c -> counts.add(new CaseResult(c, List.of(), List.of(), List.of(), List.of(), null, null, 0)));
        assertEquals(List.of(), counts.typesBelowMinimum(),
                "Tür başına en az " + ConflictTestReport.MIN_CASES_PER_TYPE + " vaka gerekli");
    }

    @AfterAll
    static void writeReport() {
        if (REPORT.results().isEmpty()) {
            return;
        }
        Path dir = ConflictCaseFiles.reportDirectory();
        REPORT.writeTo(dir);
        System.out.println(REPORT.summary());
        System.out.println("Rapor: " + dir.toAbsolutePath().resolve("rapor.md"));
    }
}
