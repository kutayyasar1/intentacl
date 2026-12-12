package com.intentacl.adapter.dataset;

import com.intentacl.adapter.ControllerRule;
import com.intentacl.adapter.RyuStubServer.StubResponse;
import com.intentacl.adapter.dataset.AdapterCase.ExpectedRequest;
import com.intentacl.adapter.dataset.AdapterCase.Operation;
import com.intentacl.rule.AclRule;
import com.intentacl.testutil.JsonWriter;
import com.intentacl.testutil.TestJson;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

/**
 * Bağdaştırıcı test vakası dosyalarını ({@code datasets/bagdastirici/*.json}) okur.
 * Biçim {@code datasets/bagdastirici/README.md} dosyasında anlatılmıştır.
 *
 * <p>Okuma katıdır: bilinmeyen alan, eksik zorunlu alan, yinelenen vaka adı ya da işleme
 * uymayan alan hata verir. Böylece dosyadaki bir yazım hatası sessizce yanlış bir teste
 * dönüşmez — çakışma test vakalarında ({@code ConflictCaseFiles}) uygulanan yaklaşımın aynısı.
 */
public final class AdapterCaseFiles {

    /** Desteklenen dosya biçimi sürümü. */
    public static final int FORMAT_VERSION = 1;

    static final String DATA_DIR_PROPERTY = "bagdastirici.veri.dizini";
    static final String REPORT_DIR_PROPERTY = "bagdastirici.rapor.dizini";

    private static final Set<String> FILE_KEYS = Set.of("bicim_surumu", "aciklama", "kaynak", "vakalar");
    private static final Set<String> CASE_KEYS = Set.of("ad", "aciklama", "islem", "kural", "denetleyici_kurali",
            "yanitlar", "beklenen_istekler", "beklenen_kurallar", "beklenen_sonuc", "beklenen_hata",
            "beklenen_ulasilabilir");
    private static final Set<String> RULE_KEYS = Set.of("id", "oncelik", "eylem", "kaynak", "hedef", "protokol",
            "hedef_port");
    private static final Set<String> CONTROLLER_RULE_KEYS = Set.of("anahtar", "kural_no", "id", "oncelik", "eylem",
            "kaynak", "hedef", "protokol", "hedef_port");
    private static final Set<String> RESPONSE_KEYS = Set.of("http", "govde", "govde_metin", "icerik_turu");
    private static final Set<String> REQUEST_KEYS = Set.of("yontem", "yol", "govde");

    private static final String RESULT_OK = "basarili";
    private static final String RESULT_ERROR = "hata";

    private AdapterCaseFiles() {
    }

    // ------------------------------------------------------------------ klasörler

    /**
     * Test vakası klasörü. Maven {@value #DATA_DIR_PROPERTY} sistem özelliğiyle verir; IDE'den
     * çalıştırıldığında çalışma klasöründen yukarı doğru {@code datasets/bagdastirici} aranır.
     */
    public static Path dataDirectory() {
        String configured = System.getProperty(DATA_DIR_PROPERTY);
        if (configured != null && !configured.isBlank()) {
            return Path.of(configured).toAbsolutePath().normalize();
        }
        for (Path p = Path.of("").toAbsolutePath(); p != null; p = p.getParent()) {
            Path candidate = p.resolve("datasets").resolve("bagdastirici");
            if (Files.isDirectory(candidate)) {
                return candidate;
            }
        }
        throw new IllegalStateException("datasets/bagdastirici klasörü bulunamadı; -D" + DATA_DIR_PROPERTY
                + "=<yol> ile belirtin");
    }

    /** Test raporunun yazılacağı klasör. */
    public static Path reportDirectory() {
        String configured = System.getProperty(REPORT_DIR_PROPERTY);
        return (configured != null && !configured.isBlank())
                ? Path.of(configured)
                : Path.of("target", "bagdastirici-raporu");
    }

    // ------------------------------------------------------------------ okuma

    public static List<Path> jsonFiles(Path dir) {
        try (Stream<Path> s = Files.list(dir)) {
            List<Path> files = s.filter(p -> p.getFileName().toString().endsWith(".json")).sorted().toList();
            if (files.isEmpty()) {
                throw new IllegalStateException("Test vakası dosyası yok: " + dir);
            }
            return files;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public static List<AdapterCase> loadDirectory(Path dir) {
        List<AdapterCase> all = new ArrayList<>();
        for (Path file : jsonFiles(dir)) {
            all.addAll(loadFile(file));
        }
        return all;
    }

    public static List<AdapterCase> loadFile(Path file) {
        String fileName = file.getFileName().toString();
        try {
            return parse(fileName, Files.readString(file, StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public static List<AdapterCase> parse(String fileName, String json) {
        Object root;
        try {
            root = TestJson.parse(json);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException(fileName + ": geçersiz JSON: " + e.getMessage(), e);
        }
        Map<String, Object> file = asObject(root, fileName);
        checkKeys(file, FILE_KEYS, fileName);
        Object version = file.get("bicim_surumu");
        if (!(version instanceof Integer v) || v != FORMAT_VERSION) {
            throw new IllegalArgumentException(fileName + ": bicim_surumu " + FORMAT_VERSION + " olmalı, bulunan: "
                    + version);
        }
        List<Object> rawCases = asList(require(file, "vakalar", fileName), fileName + ".vakalar");
        List<AdapterCase> cases = new ArrayList<>();
        Set<String> names = new HashSet<>();
        for (int i = 0; i < rawCases.size(); i++) {
            String where = fileName + " vaka[" + i + "]";
            Map<String, Object> raw = asObject(rawCases.get(i), where);
            String name = asString(require(raw, "ad", where), where + ".ad");
            where = fileName + " / " + name;
            if (!names.add(name)) {
                throw new IllegalArgumentException(where + ": vaka adı dosyada birden fazla kez kullanılmış");
            }
            cases.add(parseCase(fileName, name, raw, where));
        }
        return cases;
    }

    private static AdapterCase parseCase(String fileName, String name, Map<String, Object> raw, String where) {
        checkKeys(raw, CASE_KEYS, where);
        String description = raw.containsKey("aciklama") ? asString(raw.get("aciklama"), where + ".aciklama") : "";
        Operation operation = enumValue(Operation.class, str(raw, "islem", where).toUpperCase(java.util.Locale.ROOT),
                where + ".islem");

        AclRule rule = null;
        if (operation == Operation.EKLE) {
            rule = parseRule(require(raw, "kural", where), where + ".kural", "c1");
        } else if (raw.containsKey("kural")) {
            throw new IllegalArgumentException(where + ": \"kural\" alanı yalnızca \"ekle\" işleminde kullanılır");
        }

        ControllerRule controllerRule = null;
        if (operation == Operation.SIL) {
            controllerRule = parseControllerRule(require(raw, "denetleyici_kurali", where),
                    where + ".denetleyici_kurali");
        } else if (raw.containsKey("denetleyici_kurali")) {
            throw new IllegalArgumentException(
                    where + ": \"denetleyici_kurali\" alanı yalnızca \"sil\" işleminde kullanılır");
        }

        List<StubResponse> responses = parseResponses(require(raw, "yanitlar", where), where + ".yanitlar");
        List<ExpectedRequest> expectedRequests = parseRequests(require(raw, "beklenen_istekler", where),
                where + ".beklenen_istekler");

        List<ControllerRule> expectedRules = new ArrayList<>();
        List<Object> rawRules = asList(raw.getOrDefault("beklenen_kurallar", List.of()),
                where + ".beklenen_kurallar");
        for (int i = 0; i < rawRules.size(); i++) {
            expectedRules.add(parseControllerRule(rawRules.get(i), where + ".beklenen_kurallar[" + i + "]"));
        }

        String result = str(raw, "beklenen_sonuc", where);
        boolean expectError = switch (result) {
            case RESULT_OK -> false;
            case RESULT_ERROR -> true;
            default -> throw new IllegalArgumentException(where + ".beklenen_sonuc \"" + RESULT_OK + "\" veya \""
                    + RESULT_ERROR + "\" olmalı, bulunan: " + result);
        };
        String expectedError = null;
        if (expectError) {
            expectedError = str(raw, "beklenen_hata", where);
            if (expectedError.isBlank()) {
                throw new IllegalArgumentException(where + ".beklenen_hata boş olamaz");
            }
        } else if (raw.containsKey("beklenen_hata")) {
            throw new IllegalArgumentException(
                    where + ": \"beklenen_hata\" yalnızca beklenen_sonuc=\"" + RESULT_ERROR + "\" ile kullanılır");
        }
        Boolean expectedReachable = null;
        if (raw.containsKey("beklenen_ulasilabilir")) {
            Object value = raw.get("beklenen_ulasilabilir");
            if (!(value instanceof Boolean b)) {
                throw new IllegalArgumentException(where + ".beklenen_ulasilabilir mantıksal olmalı: " + value);
            }
            expectedReachable = b;
        }

        return new AdapterCase(fileName, name, description, operation, rule, controllerRule, responses,
                expectedRequests, List.copyOf(expectedRules), expectError, expectedError, expectedReachable);
    }

    private static AclRule parseRule(Object value, String where, String defaultId) {
        Map<String, Object> r = asObject(value, where);
        checkKeys(r, RULE_KEYS, where);
        Object priority = require(r, "oncelik", where);
        if (!(priority instanceof Integer p)) {
            throw new IllegalArgumentException(where + ".oncelik tamsayı olmalı: " + priority);
        }
        String id = r.containsKey("id") ? asString(r.get("id"), where + ".id") : defaultId;
        try {
            return AclRule.of(id, p, str(r, "eylem", where), str(r, "kaynak", where), str(r, "hedef", where),
                    str(r, "protokol", where), str(r, "hedef_port", where));
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException(where + ": " + e.getMessage(), e);
        }
    }

    private static ControllerRule parseControllerRule(Object value, String where) {
        Map<String, Object> r = asObject(value, where);
        checkKeys(r, CONTROLLER_RULE_KEYS, where);
        Object ruleNo = require(r, "kural_no", where);
        if (!(ruleNo instanceof Integer no)) {
            throw new IllegalArgumentException(where + ".kural_no tamsayı olmalı: " + ruleNo);
        }
        Map<String, Object> ruleFields = new LinkedHashMap<>(r);
        ruleFields.remove("anahtar");
        ruleFields.remove("kural_no");
        AclRule rule = parseRule(ruleFields, where, Integer.toString(no));
        return new ControllerRule(str(r, "anahtar", where), no, rule);
    }

    private static List<StubResponse> parseResponses(Object value, String where) {
        List<StubResponse> responses = new ArrayList<>();
        List<Object> raw = asList(value, where);
        for (int i = 0; i < raw.size(); i++) {
            String w = where + "[" + i + "]";
            Map<String, Object> r = asObject(raw.get(i), w);
            checkKeys(r, RESPONSE_KEYS, w);
            Object status = require(r, "http", w);
            if (!(status instanceof Integer code)) {
                throw new IllegalArgumentException(w + ".http tamsayı olmalı: " + status);
            }
            boolean hasJson = r.containsKey("govde");
            boolean hasText = r.containsKey("govde_metin");
            if (hasJson == hasText) {
                throw new IllegalArgumentException(w + ": \"govde\" (JSON) veya \"govde_metin\" (düz metin) "
                        + "alanlarından tam olarak biri verilmeli");
            }
            String body = hasJson ? JsonWriter.write(r.get("govde")) : asString(r.get("govde_metin"), w + ".govde_metin");
            String contentType = r.containsKey("icerik_turu")
                    ? asString(r.get("icerik_turu"), w + ".icerik_turu")
                    : (hasJson ? "application/json" : "text/plain");
            responses.add(new StubResponse(code, body, contentType));
        }
        return List.copyOf(responses);
    }

    private static List<ExpectedRequest> parseRequests(Object value, String where) {
        List<ExpectedRequest> requests = new ArrayList<>();
        List<Object> raw = asList(value, where);
        for (int i = 0; i < raw.size(); i++) {
            String w = where + "[" + i + "]";
            Map<String, Object> r = asObject(raw.get(i), w);
            checkKeys(r, REQUEST_KEYS, w);
            Map<String, Object> body = r.containsKey("govde") ? asObject(r.get("govde"), w + ".govde") : null;
            requests.add(new ExpectedRequest(str(r, "yontem", w), str(r, "yol", w), body));
        }
        return List.copyOf(requests);
    }

    // ------------------------------------------------------------------ yardımcılar

    @SuppressWarnings("unchecked")
    private static Map<String, Object> asObject(Object v, String where) {
        if (v instanceof Map<?, ?> m) {
            return (Map<String, Object>) m;
        }
        throw new IllegalArgumentException(where + ": nesne ({...}) bekleniyordu");
    }

    @SuppressWarnings("unchecked")
    private static List<Object> asList(Object v, String where) {
        if (v instanceof List<?> l) {
            return (List<Object>) l;
        }
        throw new IllegalArgumentException(where + ": liste ([...]) bekleniyordu");
    }

    private static String asString(Object v, String where) {
        if (v instanceof String s) {
            return s;
        }
        throw new IllegalArgumentException(where + ": metin bekleniyordu, bulunan: " + v);
    }

    private static Object require(Map<String, Object> m, String key, String where) {
        if (!m.containsKey(key)) {
            throw new IllegalArgumentException(where + ": zorunlu alan eksik: " + key);
        }
        return m.get(key);
    }

    private static String str(Map<String, Object> m, String key, String where) {
        return asString(require(m, key, where), where + "." + key);
    }

    private static void checkKeys(Map<String, Object> m, Set<String> allowed, String where) {
        for (String key : m.keySet()) {
            if (!allowed.contains(key)) {
                throw new IllegalArgumentException(where + ": bilinmeyen alan \"" + key + "\" (geçerli alanlar: "
                        + allowed.stream().sorted().toList() + ")");
            }
        }
    }

    private static <E extends Enum<E>> E enumValue(Class<E> type, String text, String where) {
        try {
            return Enum.valueOf(type, text);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException(where + ": geçersiz değer \"" + text + "\" (geçerli değerler: "
                    + Stream.of(type.getEnumConstants()).map(c -> c.name().toLowerCase(java.util.Locale.ROOT))
                            .toList() + ")", e);
        }
    }
}
