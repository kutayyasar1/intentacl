package com.intentacl.adapter.dataset;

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
 * {@code datasets/bagdastirici/*.json} dosyalarındaki bütün test vakalarını Ryu bağdaştırıcısında
 * çalıştırır. Her dosya bir grup, her vaka ayrı bir test olarak görünür; yeni vaka eklemek için
 * Java yazmak gerekmez, JSON'a bir kayıt eklemek yeter.
 *
 * <p>Testler gerçek HTTP üzerinden, Ryu'nun kaydedilmiş yanıtlarını dönen sahte bir sunucuya
 * karşı çalışır; sanal makine açık olmak zorunda değildir. Rapor
 * {@code backend/target/bagdastirici-raporu/rapor.md} ve {@code rapor.json} dosyalarına yazılır.
 *
 * <p>Yalnızca bu testleri çalıştırmak için proje kökünde:
 * {@code .\mvnw.cmd -pl backend -am test -Dtest=AdapterDatasetTest}
 */
class AdapterDatasetTest {

    private static final AdapterTestReport REPORT = new AdapterTestReport();
    private static final AdapterCaseRunner RUNNER = new AdapterCaseRunner();

    @TestFactory
    Stream<DynamicContainer> adapterCases() {
        Path dir = AdapterCaseFiles.dataDirectory();
        return AdapterCaseFiles.jsonFiles(dir).stream().map(file -> {
            List<AdapterCase> cases = AdapterCaseFiles.loadFile(file);
            return DynamicContainer.dynamicContainer(file.getFileName().toString(), file.toUri(),
                    cases.stream().map(c -> DynamicTest.dynamicTest(c.name(), () -> {
                        AdapterCaseResult r = RUNNER.run(c);
                        REPORT.add(r);
                        if (!r.passed()) {
                            fail("\n" + r.describe());
                        }
                    })));
        });
    }

    /** Her bağdaştırıcı işleminin en az bir test vakası olmalı. */
    @Test
    void everyOperationHasAtLeastOneCase() {
        AdapterTestReport counts = new AdapterTestReport();
        AdapterCaseFiles.loadDirectory(AdapterCaseFiles.dataDirectory())
                .forEach(c -> counts.add(new AdapterCaseResult(c, List.of(), List.of(), List.of(), null, true,
                        List.of(), 0)));
        assertEquals(List.of(), counts.operationsWithoutCases(), "Vakası olmayan işlem kalmamalı");
    }

    @AfterAll
    static void writeReport() {
        if (REPORT.results().isEmpty()) {
            return;
        }
        Path dir = AdapterCaseFiles.reportDirectory();
        REPORT.writeTo(dir);
        System.out.println(REPORT.summary());
        System.out.println("Rapor: " + dir.toAbsolutePath().resolve("rapor.md"));
    }
}
