package com.intentacl.experiment;

import com.intentacl.context.Inventory;
import com.intentacl.context.InventoryObject;
import com.intentacl.context.InventoryObjectType;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

/**
 * Çeviri test kümesi dosyalarını okur: ağ envanteri, beklenen çıktılar ve üretilmiş niyet
 * cümleleri.
 *
 * <pre>
 * datasets/envanter.json               ağ envanteri (adlar ve adresler)
 * datasets/ceviri/beklenen-v1.json     vaka başına beklenen ara temsil
 * datasets/ceviri/uretilen/parti-*.json  vaka başına niyet cümleleri
 * </pre>
 *
 * <p>Okuma katıdır: eksik ya da fazladan vaka kimliği, cümlesiz vaka veya tanınmayan alan hata
 * verir. Böylece dosyadaki bir yazım hatası sessizce yanlış bir ölçüme dönüşmez
 * ({@link com.intentacl.adapter.dataset.AdapterCaseFiles} ile aynı yaklaşım).
 */
public final class TranslationCaseFiles {

    static final String DATA_DIR_PROPERTY = "ceviri.veri.dizini";
    static final String REPORT_DIR_PROPERTY = "ceviri.rapor.dizini";

    private static final Set<String> CASE_KEYS =
            Set.of("id", "kalip", "niyet_turu", "beklenen", "aktif_kurallar", "uretim_ipucu");

    private TranslationCaseFiles() {
    }

    // ------------------------------------------------------------------ klasörler

    /**
     * {@code datasets} klasörü. Maven {@value #DATA_DIR_PROPERTY} sistem özelliğiyle verir;
     * IDE'den çalıştırıldığında çalışma klasöründen yukarı doğru aranır.
     */
    public static Path dataDirectory() {
        String configured = System.getProperty(DATA_DIR_PROPERTY);
        if (configured != null && !configured.isBlank()) {
            return Path.of(configured).toAbsolutePath().normalize();
        }
        for (Path p = Path.of("").toAbsolutePath(); p != null; p = p.getParent()) {
            Path candidate = p.resolve("datasets");
            if (Files.isDirectory(candidate.resolve("ceviri"))) {
                return candidate;
            }
        }
        throw new IllegalStateException("datasets klasörü bulunamadı; -D" + DATA_DIR_PROPERTY
                + "=<yol> ile belirtin");
    }

    /** Deney raporunun yazılacağı klasör. */
    public static Path reportDirectory() {
        String configured = System.getProperty(REPORT_DIR_PROPERTY);
        return (configured != null && !configured.isBlank())
                ? Path.of(configured)
                : Path.of("target", "ceviri-raporu");
    }

    // ------------------------------------------------------------------ envanter

    /** {@code datasets/envanter.json} dosyasındaki ağ envanteri. */
    public static Inventory inventory() {
        return inventory(dataDirectory());
    }

    /** Verilen {@code datasets} klasöründeki ağ envanteri. */
    public static Inventory inventory(Path dataDirectory) {
        Map<?, ?> root = readObject(dataDirectory.resolve("envanter.json"));
        if (!(root.get("nesneler") instanceof List<?> items)) {
            throw new IllegalStateException("envanter.json içinde 'nesneler' dizisi yok");
        }
        List<InventoryObject> objects = new ArrayList<>();
        for (Object item : items) {
            if (!(item instanceof Map<?, ?> m)) {
                throw new IllegalStateException("envanter.json: nesne bir JSON nesnesi değil: " + item);
            }
            objects.add(new InventoryObject(
                    text(m, "ad"),
                    InventoryObjectType.fromValue(text(m, "tur")),
                    text(m, "deger"),
                    m.get("aciklama") == null ? "" : String.valueOf(m.get("aciklama"))));
        }
        return new Inventory(objects);
    }

    // ------------------------------------------------------------------ vakalar

    /** Beklenen çıktılarla üretilmiş cümleleri birleştirip bütün vakaları döndürür. */
    public static List<TranslationCase> load() {
        return load(dataDirectory());
    }

    /** Verilen {@code datasets} klasöründeki bütün vakalar. */
    public static List<TranslationCase> load(Path dataDirectory) {
        Path ceviri = dataDirectory.resolve("ceviri");
        Map<String, List<String>> intents = loadIntents(ceviri.resolve("uretilen"));

        Map<?, ?> root = readObject(ceviri.resolve("beklenen-v1.json"));
        if (!(root.get("vakalar") instanceof List<?> items)) {
            throw new IllegalStateException("beklenen-v1.json içinde 'vakalar' dizisi yok");
        }

        List<TranslationCase> cases = new ArrayList<>();
        Set<String> seen = new LinkedHashSet<>();
        for (Object item : items) {
            if (!(item instanceof Map<?, ?> m)) {
                throw new IllegalStateException("beklenen-v1.json: vaka bir JSON nesnesi değil");
            }
            for (Object key : m.keySet()) {
                if (!CASE_KEYS.contains(String.valueOf(key))) {
                    throw new IllegalStateException("beklenen-v1.json: tanınmayan alan: " + key);
                }
            }
            String id = text(m, "id");
            if (!seen.add(id)) {
                throw new IllegalStateException("beklenen-v1.json: yinelenen vaka kimliği: " + id);
            }
            List<String> caseIntents = intents.remove(id);
            if (caseIntents == null || caseIntents.isEmpty()) {
                throw new IllegalStateException("'" + id
                        + "' vakası için üretilmiş niyet cümlesi yok (datasets/ceviri/uretilen)");
            }
            if (!(m.get("beklenen") instanceof Map<?, ?> expected)) {
                throw new IllegalStateException("'" + id + "' vakasında 'beklenen' nesnesi yok");
            }
            cases.add(new TranslationCase(id, text(m, "kalip"), text(m, "niyet_turu"), caseIntents,
                    copyOf(expected), activeRules(m.get("aktif_kurallar"), id)));
        }
        if (!intents.isEmpty()) {
            throw new IllegalStateException(
                    "Beklenen çıktısı olmayan vaka kimlikleri: " + intents.keySet());
        }
        return List.copyOf(cases);
    }

    /** {@code uretilen} klasöründeki bütün partilerden kimlik → cümleler eşlemesi. */
    static Map<String, List<String>> loadIntents(Path dir) {
        if (!Files.isDirectory(dir)) {
            throw new IllegalStateException("Üretilmiş cümle klasörü yok: " + dir);
        }
        Map<String, List<String>> result = new LinkedHashMap<>();
        for (Path file : jsonFiles(dir)) {
            Object parsed = parse(file);
            if (!(parsed instanceof List<?> items)) {
                throw new IllegalStateException(file.getFileName() + ": dosya bir JSON dizisi değil");
            }
            for (Object item : items) {
                if (!(item instanceof Map<?, ?> m)) {
                    throw new IllegalStateException(file.getFileName() + ": vaka bir JSON nesnesi değil");
                }
                String id = text(m, "id");
                if (!(m.get("niyetler") instanceof List<?> list) || list.isEmpty()) {
                    throw new IllegalStateException(
                            file.getFileName() + ": '" + id + "' için 'niyetler' dizisi yok veya boş");
                }
                List<String> intents = new ArrayList<>();
                for (Object intent : list) {
                    String value = String.valueOf(intent).strip();
                    if (value.isEmpty()) {
                        throw new IllegalStateException(
                                file.getFileName() + ": '" + id + "' içinde boş niyet cümlesi var");
                    }
                    intents.add(value);
                }
                if (result.put(id, List.copyOf(intents)) != null) {
                    throw new IllegalStateException("Birden fazla partide geçen vaka kimliği: " + id);
                }
            }
        }
        return result;
    }

    static List<Path> jsonFiles(Path dir) {
        try (Stream<Path> s = Files.list(dir)) {
            List<Path> files = s.filter(p -> p.getFileName().toString().endsWith(".json")).sorted().toList();
            if (files.isEmpty()) {
                throw new IllegalStateException("Üretilmiş cümle dosyası yok: " + dir
                        + " (datasets/tools/niyet-uretim-istemi.md dosyasına bakın)");
            }
            return files;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    // ------------------------------------------------------------------ yardımcılar

    @SuppressWarnings("unchecked")
    private static List<Map<String, Object>> activeRules(Object value, String id) {
        if (value == null) {
            return List.of();
        }
        if (!(value instanceof List<?> list)) {
            throw new IllegalStateException("'" + id + "': aktif_kurallar bir dizi değil");
        }
        List<Map<String, Object>> rules = new ArrayList<>();
        for (Object item : list) {
            if (!(item instanceof Map<?, ?> m)) {
                throw new IllegalStateException("'" + id + "': aktif kural bir JSON nesnesi değil");
            }
            rules.add(copyOf(m));
        }
        return rules;
    }

    private static Map<String, Object> copyOf(Map<?, ?> map) {
        Map<String, Object> copy = new LinkedHashMap<>();
        map.forEach((k, v) -> copy.put(String.valueOf(k), v));
        return copy;
    }

    private static String text(Map<?, ?> map, String key) {
        Object value = map.get(key);
        if (!(value instanceof String s) || s.isBlank()) {
            throw new IllegalStateException("Zorunlu metin alanı eksik: " + key);
        }
        return s;
    }

    private static Map<?, ?> readObject(Path file) {
        Object parsed = parse(file);
        if (!(parsed instanceof Map<?, ?> map)) {
            throw new IllegalStateException(file + ": dosya bir JSON nesnesi değil");
        }
        return map;
    }

    private static final ObjectMapper JSON = JsonMapper.builder().build();

    private static Object parse(Path file) {
        try {
            return JSON.readValue(read(file), Object.class);
        } catch (JacksonException e) {
            throw new IllegalStateException(file.getFileName() + ": JSON okunamadı: " + e.getOriginalMessage(), e);
        }
    }

    private static String read(Path file) {
        try {
            return Files.readString(file);
        } catch (IOException e) {
            throw new UncheckedIOException("Okunamadı: " + file, e);
        }
    }
}
