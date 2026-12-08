package com.intentacl.conflict.dataset;

import com.intentacl.conflict.ConflictType;
import com.intentacl.conflict.SyntheticCaseGenerator;
import com.intentacl.testutil.JsonWriter;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Sentetik test vakası dosyalarını ({@code datasets/cakisma/sentetik-*.json}) üretir.
 *
 * <p>Vakalar {@link SyntheticCaseGenerator} ile sabit bir tohumdan üretilir; aynı tohum her zaman
 * aynı dosyaları verir. Beklenen tür, kuralların nasıl kurulduğundan gelir (ör. gölgeleme için aday,
 * mevcut kuralın alt kümesi olarak türetilir); çakışma denetleyicisi kullanılmaz. Üretilen dosyalar
 * ayrıca {@link SemanticOracle} ile doğrulanır.
 *
 * <p>Normal test çalıştırmasında devre dışıdır. Dosyaları yeniden üretmek için proje kökünde:
 * {@code .\mvnw.cmd -pl core test -Dtest=SyntheticDatasetExporter -Dcakisma.uret=true}
 */
class SyntheticDatasetExporter {

    static final long SEED = 2026;
    static final int CASES_PER_TYPE = 25;

    @Test
    @EnabledIfSystemProperty(named = "cakisma.uret", matches = "true")
    void exportSyntheticCases() throws IOException {
        Path dir = ConflictCaseFiles.dataDirectory();
        List<SyntheticCaseGenerator.Case> generated = new SyntheticCaseGenerator(SEED).generate(CASES_PER_TYPE);

        Map<String, List<ConflictCase>> byFile = new LinkedHashMap<>();
        for (SyntheticCaseGenerator.Case g : generated) {
            String file = fileName(g.expected());
            List<ExpectedConflict> expected = new ArrayList<>();
            if (g.expected() != null) {
                String other = g.expected() == ConflictType.PROTECTED_FLOW_VIOLATION
                        ? g.protectedFlows().get(0).id()
                        : g.active().get(0).id();
                expected.add(ExpectedConflict.withDefaultSeverity(g.expected(), g.candidate().id(), other));
            }
            byFile.computeIfAbsent(file, k -> new ArrayList<>())
                    .add(new ConflictCase(file, g.name(), "", g.context(), expected));
        }

        for (Map.Entry<String, List<ConflictCase>> e : byFile.entrySet()) {
            Map<String, Object> root = new LinkedHashMap<>();
            root.put("bicim_surumu", ConflictCaseFiles.FORMAT_VERSION);
            root.put("aciklama", "Sentetik vakalar (SRS NFR-REL-02). Beklenen sonuç, kuralların kurgusundan gelir.");
            root.put("uretici", "SyntheticDatasetExporter, tohum " + SEED
                    + ". Elle düzenlemeyin; yeniden üretmek için: .\\mvnw.cmd -pl core test "
                    + "-Dtest=SyntheticDatasetExporter -Dcakisma.uret=true");
            root.put("vakalar", e.getValue().stream().map(ConflictCaseFiles::toJson).toList());
            Path out = dir.resolve(e.getKey());
            Files.writeString(out, JsonWriter.write(root), StandardCharsets.UTF_8);
            System.out.println(out + ": " + e.getValue().size() + " vaka");
        }
    }

    private static String fileName(ConflictType type) {
        if (type == null) {
            return "sentetik-cakismasiz.json";
        }
        return "sentetik-" + switch (type) {
            case DIRECT_CONTRADICTION -> "dogrudan-celiski";
            case SHADOWING -> "golgeleme";
            case PROTECTED_FLOW_VIOLATION -> "korunan-akis-ihlali";
            case REDUNDANCY -> "gereksizlik";
            case CORRELATION -> "korelasyon";
            case GENERALIZATION -> "genelleme";
        } + ".json";
    }
}
