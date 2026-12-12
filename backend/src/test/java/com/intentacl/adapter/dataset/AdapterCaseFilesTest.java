package com.intentacl.adapter.dataset;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Test vakası yükleyicisinin katı olduğunu doğrular: dosyadaki bir yazım hatası, vaka
 * çalıştırılmadan ve anlaşılır bir iletiyle hata vermelidir.
 */
class AdapterCaseFilesTest {

    private static String file(String cases) {
        return "{\"bicim_surumu\": 1, \"vakalar\": [" + cases + "]}";
    }

    private static final String VALID_CASE = """
            {"ad": "v1", "islem": "listele",
             "yanitlar": [{"http": 200, "govde": []}],
             "beklenen_istekler": [{"yontem": "GET", "yol": "/firewall/rules/all"}],
             "beklenen_sonuc": "basarili"}
            """;

    @Test
    @DisplayName("Geçerli vaka okunur")
    void validCaseIsParsed() {
        List<AdapterCase> cases = AdapterCaseFiles.parse("t.json", file(VALID_CASE));
        assertEquals(1, cases.size());
        AdapterCase c = cases.get(0);
        assertEquals("v1", c.name());
        assertEquals(AdapterCase.Operation.LISTELE, c.operation());
        assertEquals("t.json / v1", c.id());
        assertFalse(c.expectError());
        assertEquals(List.of(), c.expectedRules());
        assertEquals("GET /firewall/rules/all", c.expectedRequests().get(0).describe());
    }

    @Test
    @DisplayName("Bilinmeyen alan hata verir")
    void unknownFieldIsRejected() {
        String json = file(VALID_CASE.replace("\"islem\": \"listele\"", "\"islem\": \"listele\", \"islemm\": \"x\""));
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> AdapterCaseFiles.parse("t.json", json));
        assertTrue(e.getMessage().contains("bilinmeyen alan \"islemm\""), e.getMessage());
    }

    @Test
    @DisplayName("Eksik zorunlu alan hata verir")
    void missingFieldIsRejected() {
        String json = file(VALID_CASE.replace("\"beklenen_sonuc\": \"basarili\"", "\"beklenen_kurallar\": []"));
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> AdapterCaseFiles.parse("t.json", json));
        assertTrue(e.getMessage().contains("beklenen_sonuc"), e.getMessage());
    }

    @Test
    @DisplayName("Aynı dosyada yinelenen vaka adı hata verir")
    void duplicateCaseNameIsRejected() {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> AdapterCaseFiles.parse("t.json", file(VALID_CASE + "," + VALID_CASE)));
        assertTrue(e.getMessage().contains("birden fazla kez"), e.getMessage());
    }

    @Test
    @DisplayName("İşleme uymayan alan hata verir")
    void fieldForWrongOperationIsRejected() {
        String withRule = VALID_CASE.replace("\"islem\": \"listele\"",
                "\"islem\": \"listele\", \"kural\": {\"oncelik\": 100, \"eylem\": \"izin\", \"kaynak\": \"any\","
                        + " \"hedef\": \"any\", \"protokol\": \"any\", \"hedef_port\": \"any\"}");
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> AdapterCaseFiles.parse("t.json", file(withRule)));
        assertTrue(e.getMessage().contains("yalnızca \"ekle\""), e.getMessage());
    }

    @Test
    @DisplayName("Geçersiz işlem adı geçerli seçenekleri sayar")
    void invalidOperationListsChoices() {
        String json = file(VALID_CASE.replace("\"listele\"", "\"listeleme\""));
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> AdapterCaseFiles.parse("t.json", json));
        assertTrue(e.getMessage().contains("listele"), e.getMessage());
    }

    @Test
    @DisplayName("Gövde ve gövde_metin birlikte ya da hiç verilemez")
    void exactlyOneBodyFormIsRequired() {
        String both = VALID_CASE.replace("{\"http\": 200, \"govde\": []}",
                "{\"http\": 200, \"govde\": [], \"govde_metin\": \"x\"}");
        assertThrows(IllegalArgumentException.class, () -> AdapterCaseFiles.parse("t.json", file(both)));
        String neither = VALID_CASE.replace("{\"http\": 200, \"govde\": []}", "{\"http\": 200}");
        assertThrows(IllegalArgumentException.class, () -> AdapterCaseFiles.parse("t.json", file(neither)));
    }

    @Test
    @DisplayName("beklenen_hata yalnızca hata beklenen vakada kullanılır")
    void expectedErrorRequiresErrorOutcome() {
        String json = file(VALID_CASE.replace("\"beklenen_sonuc\": \"basarili\"",
                "\"beklenen_sonuc\": \"basarili\", \"beklenen_hata\": \"x\""));
        assertThrows(IllegalArgumentException.class, () -> AdapterCaseFiles.parse("t.json", json));
        String missing = file(VALID_CASE.replace("\"beklenen_sonuc\": \"basarili\"",
                "\"beklenen_sonuc\": \"hata\""));
        assertThrows(IllegalArgumentException.class, () -> AdapterCaseFiles.parse("t.json", missing));
    }

    @Test
    @DisplayName("Yanlış biçim sürümü ve bozuk JSON hata verir")
    void formatVersionAndJsonAreChecked() {
        assertThrows(IllegalArgumentException.class,
                () -> AdapterCaseFiles.parse("t.json", "{\"bicim_surumu\": 2, \"vakalar\": []}"));
        assertThrows(IllegalArgumentException.class, () -> AdapterCaseFiles.parse("t.json", "{bozuk"));
    }

    @Test
    @DisplayName("Klasördeki bütün dosyalar okunur ve her işlemin vakası vardır")
    void realDatasetLoads() {
        Path dir = AdapterCaseFiles.dataDirectory();
        assertTrue(Files.isDirectory(dir), dir.toString());
        List<AdapterCase> all = AdapterCaseFiles.loadDirectory(dir);
        assertTrue(all.size() >= 25, "vaka sayısı: " + all.size());
        for (AdapterCase.Operation op : AdapterCase.Operation.values()) {
            assertTrue(all.stream().anyMatch(c -> c.operation() == op), "vakası yok: " + op);
        }
        assertTrue(AdapterCaseFiles.reportDirectory().toString().contains("bagdastirici-raporu"));
    }

    @Test
    @DisplayName("JSON dosyası olmayan klasör hata verir")
    void emptyDirectoryIsRejected() throws Exception {
        Path empty = Files.createTempDirectory("bagdastirici-bos");
        try {
            assertThrows(IllegalStateException.class, () -> AdapterCaseFiles.jsonFiles(empty));
        } finally {
            Files.deleteIfExists(empty);
        }
    }
}
