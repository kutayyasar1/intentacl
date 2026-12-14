package com.intentacl.translation.dataset;

import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Çeviri test kümesindeki tek bir vaka: beklenen çıktı ({@code beklenen-v1.json}) ile o vaka için
 * üretilmiş niyet cümleleri ({@code uretilen/parti-*.json}) birleştirilmiş hâli.
 *
 * @param id          vaka kimliği (ör. T1-001)
 * @param pattern     vaka kalıbı (ör. tam_engelleme, belirsiz_niyet)
 * @param intentType  niyet türü: ekleme veya silme
 * @param intents     bu vaka için yazılmış niyet cümleleri (ikişer tane)
 * @param expected    beklenen ara temsil (durum, kurallar veya soru)
 * @param activeRules vakanın başlangıcında ağda bulunan kurallar; silme vakalarında dolu
 */
public record TranslationCase(String id, String pattern, String intentType, List<String> intents,
                              Map<String, Object> expected, List<Map<String, Object>> activeRules) {

    public static final String STATUS_OK = "tamam";
    public static final String STATUS_AMBIGUOUS = "belirsiz";

    public static final String TYPE_ADD = "ekleme";
    public static final String TYPE_DELETE = "silme";

    public TranslationCase {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(pattern, "pattern");
        Objects.requireNonNull(intentType, "intentType");
        intents = List.copyOf(intents);
        expected = Map.copyOf(expected);
        activeRules = List.copyOf(activeRules);
    }

    /** Beklenen durum: {@value #STATUS_OK} veya {@value #STATUS_AMBIGUOUS}. */
    public String expectedStatus() {
        return String.valueOf(expected.get("durum"));
    }

    public boolean expectsAmbiguous() {
        return STATUS_AMBIGUOUS.equals(expectedStatus());
    }

    public boolean isDeletion() {
        return TYPE_DELETE.equals(intentType);
    }

    /** Beklenen kurallar; belirsiz vakalarda boş. */
    @SuppressWarnings("unchecked")
    public List<Map<String, Object>> expectedRules() {
        Object rules = expected.get("kurallar");
        return rules instanceof List<?> list ? (List<Map<String, Object>>) list : List.of();
    }

    /** Vakanın {@code n}. niyet cümlesi için kimlik, ör. {@code T1-001#2}. */
    public String intentId(int index) {
        return id + "#" + (index + 1);
    }
}
