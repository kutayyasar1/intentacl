package com.intentacl.llm;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * LLM'den dönen ham yanıt. Model adı, token sayıları ve gecikme SRS FR-13 gereği her çeviri
 * denemesiyle birlikte kaydedilir.
 *
 * <p>Token sayıları sağlayıcı bildirmediğinde {@code 0} olur; bu, "ölçülemedi" demektir.
 *
 * @param text             modelin ürettiği metin (ham, ayrıştırılmamış)
 * @param model            yanıtı üreten modelin adı
 * @param promptTokens     istem token sayısı; bilinmiyorsa 0
 * @param completionTokens yanıt token sayısı; bilinmiyorsa 0
 * @param durationMillis   çağrının süresi
 * @param at               çağrının zamanı (UTC, DB-03)
 */
public record LlmResponse(String text, String model, int promptTokens, int completionTokens,
                          long durationMillis, Instant at) {

    /** Günlükte ham yanıtın en fazla bu kadarı gösterilir. */
    public static final int MAX_TEXT_IN_LOG = 500;

    public LlmResponse {
        Objects.requireNonNull(text, "text");
        Objects.requireNonNull(model, "model");
        Objects.requireNonNull(at, "at");
        if (promptTokens < 0 || completionTokens < 0) {
            throw new IllegalArgumentException("token sayısı negatif olamaz");
        }
        if (durationMillis < 0) {
            throw new IllegalArgumentException("süre negatif olamaz");
        }
    }

    public int totalTokens() {
        return promptTokens + completionTokens;
    }

    /** Token sayısı sağlayıcıdan geldi mi. */
    public boolean hasTokenCounts() {
        return promptTokens > 0 || completionTokens > 0;
    }

    public String describe() {
        return model + " → " + text.length() + " karakter, " + totalTokens() + " token ("
                + durationMillis + " ms)";
    }

    /** Raporlara ve ileride {@code ceviri_denemesi} satırına yazılacak biçim (SRS FR-13). */
    public Map<String, Object> toJson() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("model", model);
        m.put("istem_token", promptTokens);
        m.put("yanit_token", completionTokens);
        m.put("sure_ms", durationMillis);
        m.put("zaman", at.toString());
        m.put("ham_yanit", truncate(text));
        return m;
    }

    static String truncate(String value) {
        if (value.length() <= MAX_TEXT_IN_LOG) {
            return value;
        }
        return value.substring(0, MAX_TEXT_IN_LOG) + "… (" + value.length() + " karakter)";
    }
}
