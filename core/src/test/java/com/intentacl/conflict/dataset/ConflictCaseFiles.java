package com.intentacl.conflict.dataset;

import com.intentacl.conflict.ConflictContext;
import com.intentacl.conflict.ConflictType;
import com.intentacl.conflict.ProtectedFlow;
import com.intentacl.conflict.Severity;
import com.intentacl.rule.AclRule;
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
 * Çakışma test vakası dosyalarını ({@code datasets/cakisma/*.json}) okur ve yazar.
 * Biçim {@code datasets/cakisma/README.md} dosyasında anlatılmıştır.
 *
 * <p>Okuma katıdır: bilinmeyen alan, eksik zorunlu alan, yinelenen kimlik veya yinelenen vaka adı
 * hata verir. Böylece dosyadaki bir yazım hatası sessizce yanlış bir teste dönüşmez.
 */
public final class ConflictCaseFiles {

    /** Desteklenen dosya biçimi sürümü. */
    public static final int FORMAT_VERSION = 1;

    static final String DATA_DIR_PROPERTY = "cakisma.veri.dizini";
    static final String REPORT_DIR_PROPERTY = "cakisma.rapor.dizini";

    private static final Set<String> FILE_KEYS = Set.of("bicim_surumu", "aciklama", "uretici", "vakalar");
    private static final Set<String> CASE_KEYS = Set.of("ad", "aciklama", "aktif_kurallar", "aday_kurallar",
            "korunan_akislar", "beklenen");
    private static final Set<String> RULE_KEYS = Set.of("id", "oncelik", "eylem", "kaynak", "hedef", "protokol",
            "hedef_port");
    private static final Set<String> FLOW_KEYS = Set.of("id", "ad", "kaynak", "hedef", "protokol", "hedef_port");
    private static final Set<String> EXPECTED_KEYS = Set.of("tur", "ciddiyet", "aday", "diger");

    private ConflictCaseFiles() {
    }

    // ------------------------------------------------------------------ klasörler

    /**
     * Test vakası klasörü. Maven, {@value #DATA_DIR_PROPERTY} sistem özelliğiyle verir; IDE'den
     * çalıştırıldığında çalışma klasöründen yukarı doğru {@code datasets/cakisma} aranır.
     */
    public static Path dataDirectory() {
        String configured = System.getProperty(DATA_DIR_PROPERTY);
        if (configured != null && !configured.isBlank()) {
            return Path.of(configured).toAbsolutePath().normalize();
        }
        for (Path p = Path.of("").toAbsolutePath(); p != null; p = p.getParent()) {
            Path candidate = p.resolve("datasets").resolve("cakisma");
            if (Files.isDirectory(candidate)) {
                return candidate;
            }
        }
        throw new IllegalStateException("datasets/cakisma klasörü bulunamadı; -D" + DATA_DIR_PROPERTY
                + "=<yol> ile belirtin");
    }

    /** Test raporunun yazılacağı klasör (varsayılan: çalışma klasöründe target/cakisma-raporu). */
    public static Path reportDirectory() {
        String configured = System.getProperty(REPORT_DIR_PROPERTY);
        return (configured != null && !configured.isBlank())
                ? Path.of(configured)
                : Path.of("target", "cakisma-raporu");
    }

    // ------------------------------------------------------------------ okuma

    /** Klasördeki bütün {@code .json} dosyalarını ada göre sıralı okur. */
    public static List<ConflictCase> loadDirectory(Path dir) {
        List<ConflictCase> all = new ArrayList<>();
        for (Path file : jsonFiles(dir)) {
            all.addAll(loadFile(file));
        }
        return all;
    }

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

    public static List<ConflictCase> loadFile(Path file) {
        String fileName = file.getFileName().toString();
        try {
            return parse(fileName, Files.readString(file, StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Dosya içeriğini ayrıştırır. Hata iletileri dosya ve vaka adını içerir. */
    @SuppressWarnings("unchecked")
    public static List<ConflictCase> parse(String fileName, String json) {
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
        List<Object> rawCases = asList(require(file, "vakalar", fileName), fileName + " vakalar");
        List<ConflictCase> cases = new ArrayList<>();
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

    private static ConflictCase parseCase(String fileName, String name, Map<String, Object> raw, String where) {
        checkKeys(raw, CASE_KEYS, where);
        String description = raw.containsKey("aciklama") ? asString(raw.get("aciklama"), where + ".aciklama") : "";
        Set<String> ids = new HashSet<>();
        List<AclRule> active = parseRules(raw.getOrDefault("aktif_kurallar", List.of()), where + ".aktif_kurallar", ids);
        List<AclRule> candidates = parseRules(require(raw, "aday_kurallar", where), where + ".aday_kurallar", ids);
        if (candidates.isEmpty()) {
            throw new IllegalArgumentException(where + ": en az bir aday kural olmalı");
        }
        List<ProtectedFlow> flows = new ArrayList<>();
        List<Object> rawFlows = asList(raw.getOrDefault("korunan_akislar", List.of()), where + ".korunan_akislar");
        for (int i = 0; i < rawFlows.size(); i++) {
            String w = where + ".korunan_akislar[" + i + "]";
            Map<String, Object> f = asObject(rawFlows.get(i), w);
            checkKeys(f, FLOW_KEYS, w);
            try {
                ProtectedFlow flow = ProtectedFlow.of(str(f, "id", w), str(f, "ad", w), str(f, "kaynak", w),
                        str(f, "hedef", w), str(f, "protokol", w), str(f, "hedef_port", w));
                addId(ids, flow.id(), w);
                flows.add(flow);
            } catch (IllegalArgumentException e) {
                throw new IllegalArgumentException(w + ": " + e.getMessage(), e);
            }
        }
        List<ExpectedConflict> expected = new ArrayList<>();
        List<Object> rawExpected = asList(require(raw, "beklenen", where), where + ".beklenen");
        for (int i = 0; i < rawExpected.size(); i++) {
            String w = where + ".beklenen[" + i + "]";
            Map<String, Object> e = asObject(rawExpected.get(i), w);
            checkKeys(e, EXPECTED_KEYS, w);
            ExpectedConflict ec = new ExpectedConflict(
                    enumValue(ConflictType.class, str(e, "tur", w), w + ".tur"),
                    enumValue(Severity.class, str(e, "ciddiyet", w), w + ".ciddiyet"),
                    str(e, "aday", w), str(e, "diger", w));
            if (!ids.contains(ec.candidateId()) || !ids.contains(ec.otherId())) {
                throw new IllegalArgumentException(w + ": vakada olmayan bir kimliğe başvuruyor: " + ec);
            }
            expected.add(ec);
        }
        return new ConflictCase(fileName, name, description, new ConflictContext(active, candidates, flows), expected);
    }

    private static List<AclRule> parseRules(Object value, String where, Set<String> ids) {
        List<AclRule> rules = new ArrayList<>();
        List<Object> raw = asList(value, where);
        for (int i = 0; i < raw.size(); i++) {
            String w = where + "[" + i + "]";
            Map<String, Object> r = asObject(raw.get(i), w);
            checkKeys(r, RULE_KEYS, w);
            Object priority = require(r, "oncelik", w);
            if (!(priority instanceof Integer p)) {
                throw new IllegalArgumentException(w + ".oncelik tamsayı olmalı: " + priority);
            }
            try {
                AclRule rule = AclRule.of(str(r, "id", w), p, str(r, "eylem", w), str(r, "kaynak", w),
                        str(r, "hedef", w), str(r, "protokol", w), str(r, "hedef_port", w));
                addId(ids, rule.id(), w);
                rules.add(rule);
            } catch (IllegalArgumentException e) {
                throw new IllegalArgumentException(w + ": " + e.getMessage(), e);
            }
        }
        return rules;
    }

    private static void addId(Set<String> ids, String id, String where) {
        if (!ids.add(id)) {
            throw new IllegalArgumentException(where + ": kimlik \"" + id + "\" vakada birden fazla kez kullanılmış");
        }
    }

    // ------------------------------------------------------------------ yazma

    public static Map<String, Object> toJson(AclRule r) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", r.id());
        m.put("oncelik", r.priority());
        m.put("eylem", r.action().irValue());
        m.put("kaynak", r.source().toString());
        m.put("hedef", r.destination().toString());
        m.put("protokol", r.protocol().irValue());
        m.put("hedef_port", r.destinationPort().toString());
        return m;
    }

    public static Map<String, Object> toJson(ProtectedFlow f) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", f.id());
        m.put("ad", f.name());
        m.put("kaynak", f.source().toString());
        m.put("hedef", f.destination().toString());
        m.put("protokol", f.protocol().irValue());
        m.put("hedef_port", f.destinationPort().toString());
        return m;
    }

    public static Map<String, Object> toJson(ConflictCase c) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("ad", c.name());
        if (!c.description().isEmpty()) {
            m.put("aciklama", c.description());
        }
        m.put("aktif_kurallar", c.context().activeRules().stream().map(ConflictCaseFiles::toJson).toList());
        m.put("aday_kurallar", c.context().candidateRules().stream().map(ConflictCaseFiles::toJson).toList());
        if (!c.context().protectedFlows().isEmpty()) {
            m.put("korunan_akislar", c.context().protectedFlows().stream().map(ConflictCaseFiles::toJson).toList());
        }
        m.put("beklenen", c.expected().stream().map(ExpectedConflict::toJson).toList());
        return m;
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
                    + List.of(type.getEnumConstants()) + ")", e);
        }
    }
}
