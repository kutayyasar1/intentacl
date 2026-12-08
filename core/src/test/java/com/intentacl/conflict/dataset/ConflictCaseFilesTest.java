package com.intentacl.conflict.dataset;

import com.intentacl.conflict.ConflictType;
import com.intentacl.conflict.Severity;
import com.intentacl.testutil.JsonWriter;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Test vakası dosyası okuyucusunun katılığı: yazım hataları sessizce yanlış teste dönüşmemeli.
 */
class ConflictCaseFilesTest {

    private static final String RULE_A = """
            {"id": "a1", "oncelik": 2000, "eylem": "ret", "kaynak": "10.0.3.0/24", "hedef": "any", "protokol": "any", "hedef_port": "any"}""";
    private static final String RULE_C = """
            {"id": "c1", "oncelik": 1500, "eylem": "ret", "kaynak": "10.0.3.0/25", "hedef": "any", "protokol": "any", "hedef_port": "any"}""";
    private static final String EXPECTED = """
            {"tur": "REDUNDANCY", "ciddiyet": "WARNING", "aday": "c1", "diger": "a1"}""";

    private static String file(String caseBody) {
        return """
                {"bicim_surumu": 1, "vakalar": [ { "ad": "v1", %s } ]}""".formatted(caseBody);
    }

    private static String validCase() {
        return "\"aktif_kurallar\": [" + RULE_A + "], \"aday_kurallar\": [" + RULE_C + "], \"beklenen\": [" + EXPECTED + "]";
    }

    private static String error(String json) {
        return assertThrows(IllegalArgumentException.class, () -> ConflictCaseFiles.parse("deneme.json", json))
                .getMessage();
    }

    @Test
    void validFileIsParsed() {
        List<ConflictCase> cases = ConflictCaseFiles.parse("deneme.json", file(validCase()));
        assertEquals(1, cases.size());
        ConflictCase c = cases.get(0);
        assertEquals("deneme.json / v1", c.id());
        assertEquals(List.of(new ExpectedConflict(ConflictType.REDUNDANCY, Severity.WARNING, "c1", "a1")), c.expected());
        assertEquals(1, c.context().activeRules().size());
    }

    @Test
    void writtenCaseCanBeReadBack() {
        ConflictCase original = ConflictCaseFiles.parse("deneme.json", file(validCase())).get(0);
        String json = "{\"bicim_surumu\": 1, \"vakalar\": [" + JsonWriter.write(ConflictCaseFiles.toJson(original)) + "]}";
        ConflictCase copy = ConflictCaseFiles.parse("deneme.json", json).get(0);
        assertEquals(original, copy);
    }

    @Test
    void unknownFieldIsRejected() {
        String msg = error(file(validCase().replace("\"beklenen\"", "\"beklenen_tur\": 1, \"beklenen\"")));
        assertTrue(msg.contains("bilinmeyen alan \"beklenen_tur\""), msg);
        assertTrue(msg.contains("deneme.json / v1"), msg);
    }

    @Test
    void wrongFormatVersionIsRejected() {
        assertTrue(error(file(validCase()).replace("\"bicim_surumu\": 1", "\"bicim_surumu\": 2"))
                .contains("bicim_surumu"));
    }

    @Test
    void missingExpectedListIsRejected() {
        String body = "\"aktif_kurallar\": [" + RULE_A + "], \"aday_kurallar\": [" + RULE_C + "]";
        assertTrue(error(file(body)).contains("zorunlu alan eksik: beklenen"));
    }

    @Test
    void unknownConflictTypeIsRejected() {
        assertTrue(error(file(validCase().replace("REDUNDANCY", "GEREKSIZLIK"))).contains("geçersiz değer"));
    }

    @Test
    void duplicateRuleIdIsRejected() {
        assertTrue(error(file(validCase().replace("\"c1\", \"oncelik\"", "\"a1\", \"oncelik\"")))
                .contains("birden fazla"));
    }

    @Test
    void expectedConflictMustReferToExistingIds() {
        assertTrue(error(file(validCase().replace("\"diger\": \"a1\"", "\"diger\": \"a9\"")))
                .contains("olmayan bir kimliğe"));
    }

    @Test
    void invalidRuleValueIsReportedWithLocation() {
        String msg = error(file(validCase().replace("10.0.3.0/25", "10.0.3.5/25")));
        assertTrue(msg.contains("aday_kurallar[0]"), msg);
        assertTrue(msg.contains("hizalı değil"), msg);
    }

    @Test
    void caseWithoutCandidatesIsRejected() {
        String body = "\"aktif_kurallar\": [" + RULE_A + "], \"aday_kurallar\": [], \"beklenen\": []";
        assertTrue(error(file(body)).contains("en az bir aday kural"));
    }
}
