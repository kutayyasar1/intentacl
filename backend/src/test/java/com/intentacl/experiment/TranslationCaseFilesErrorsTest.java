package com.intentacl.experiment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Bozuk test kümesi dosyaları anlaşılır bir hatayla reddedilir. */
class TranslationCaseFilesErrorsTest {

    static final String INTENTS = "[{\"id\":\"A1\",\"niyetler\":[\"Misafir ağı yazıcıya erişemesin\"]}]";
    static final String CASE = "{\"id\":\"A1\",\"kalip\":\"k\",\"niyet_turu\":\"ekleme\","
            + "\"beklenen\":{\"durum\":\"belirsiz\"}%s}";

    @TempDir
    Path dir;

    Path dataset(String inventory, String intents, String expected) throws IOException {
        if (inventory != null) {
            Files.writeString(dir.resolve("envanter.json"), inventory);
        }
        Path ceviri = Files.createDirectories(dir.resolve("ceviri"));
        if (intents != null) {
            Path produced = Files.createDirectories(ceviri.resolve("uretilen"));
            if (!intents.isEmpty()) {
                Files.writeString(produced.resolve("parti-1.json"), intents);
            }
        }
        if (expected != null) {
            Files.writeString(ceviri.resolve("beklenen-v1.json"), expected);
        }
        return dir;
    }

    static String cases(String... items) {
        return "{\"vakalar\":[" + String.join(",", items) + "]}";
    }

    void loadFails(String intents, String expected, String message) throws IOException {
        Path d = dataset(null, intents, expected);
        assertThatThrownBy(() -> TranslationCaseFiles.load(d)).isInstanceOf(IllegalStateException.class)
                .hasMessageContaining(message);
    }

    @Test
    void aValidMinimalDatasetLoads() throws IOException {
        Path d = dataset("{\"nesneler\":[{\"ad\":\"yazici\",\"tur\":\"host\",\"deger\":\"10.0.4.50\"}]}", INTENTS,
                cases(CASE.formatted(",\"aktif_kurallar\":[{\"id\":1}]")));
        assertThat(TranslationCaseFiles.load(d)).singleElement().satisfies(c -> {
            assertThat(c.intents()).containsExactly("Misafir ağı yazıcıya erişemesin");
            assertThat(c.activeRules()).hasSize(1);
        });
        assertThat(TranslationCaseFiles.inventory(d).objects()).singleElement()
                .satisfies(o -> assertThat(o.description()).isEmpty());
    }

    @Test
    void brokenInventoryIsRejected() throws IOException {
        dataset("[]", null, null);
        assertThatThrownBy(() -> TranslationCaseFiles.inventory(dir)).hasMessageContaining("JSON nesnesi değil");
        Files.writeString(dir.resolve("envanter.json"), "{}");
        assertThatThrownBy(() -> TranslationCaseFiles.inventory(dir)).hasMessageContaining("'nesneler' dizisi yok");
        Files.writeString(dir.resolve("envanter.json"), "{\"nesneler\":[1]}");
        assertThatThrownBy(() -> TranslationCaseFiles.inventory(dir)).hasMessageContaining("JSON nesnesi değil");
        Files.writeString(dir.resolve("envanter.json"), "{bozuk");
        assertThatThrownBy(() -> TranslationCaseFiles.inventory(dir)).hasMessageContaining("JSON okunamadı");
        Files.delete(dir.resolve("envanter.json"));
        assertThatThrownBy(() -> TranslationCaseFiles.inventory(dir)).isInstanceOf(UncheckedIOException.class)
                .hasMessageContaining("Okunamadı");
    }

    @Test
    void brokenIntentFilesAreRejected() throws IOException {
        loadFails(null, null, "Üretilmiş cümle klasörü yok");
        loadFails("", null, "Üretilmiş cümle dosyası yok");
        loadFails("{}", null, "JSON dizisi değil");
        loadFails("[1]", null, "vaka bir JSON nesnesi değil");
        loadFails("[{\"id\":\"A1\"}]", null, "'niyetler' dizisi yok veya boş");
        loadFails("[{\"id\":\"A1\",\"niyetler\":[]}]", null, "'niyetler' dizisi yok veya boş");
        loadFails("[{\"id\":\"A1\",\"niyetler\":[\" \"]}]", null, "boş niyet cümlesi");
        loadFails("[{\"niyetler\":[\"x\"]}]", null, "Zorunlu metin alanı eksik: id");
        loadFails("[{\"id\":\"A1\",\"niyetler\":[\"x\"]},{\"id\":\"A1\",\"niyetler\":[\"y\"]}]", null,
                "Birden fazla partide");
    }

    @Test
    void brokenExpectedOutputsAreRejected() throws IOException {
        loadFails(INTENTS, "{}", "'vakalar' dizisi yok");
        loadFails(INTENTS, cases("1"), "vaka bir JSON nesnesi değil");
        loadFails(INTENTS, cases(CASE.formatted(",\"fazla\":1")), "tanınmayan alan: fazla");
        loadFails(INTENTS, cases(CASE.formatted(""), CASE.formatted("")), "yinelenen vaka kimliği");
        loadFails(INTENTS, cases(CASE.formatted("").replace("A1", "B2")), "'B2' vakası için üretilmiş niyet cümlesi yok");
        loadFails(INTENTS, cases("{\"id\":\"A1\",\"kalip\":\"k\",\"niyet_turu\":\"e\"}"), "'beklenen' nesnesi yok");
        loadFails(INTENTS, cases(CASE.formatted(",\"aktif_kurallar\":{}")), "aktif_kurallar bir dizi değil");
        loadFails(INTENTS, cases(CASE.formatted(",\"aktif_kurallar\":[1]")), "aktif kural bir JSON nesnesi değil");
        loadFails(INTENTS, cases(CASE.formatted("").replace("\"kalip\":\"k\"", "\"kalip\":\"\"")),
                "Zorunlu metin alanı eksik: kalip");
        loadFails(INTENTS + "", cases(), "Beklenen çıktısı olmayan vaka kimlikleri: [A1]");
    }
}
