package com.intentacl.translation;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Tek bir çeviri denemesinin kaydı.
 *
 * <p>SRS FR-13: "Sistem her çeviri denemesi için sağlayıcıyı, modeli, istem şablonu sürümünü, ham
 * çıktıyı, gecikmeyi, token sayılarını ve tahmini maliyeti kaydetmelidir." Bu kaydın alanları o
 * gereksinimle birebir eşleşir; kalıcılık katmanı (YB-17) geldiğinde
 * {@code ceviri_denemesi} tablosuna doğrudan yazılabilir.
 *
 * @param number           kaçıncı deneme (1'den başlar)
 * @param provider         sağlayıcı adı
 * @param model            model adı
 * @param promptVersion    istem şablonu sürümü
 * @param rawOutput        modelin ham çıktısı; sağlayıcı hata verdiyse boş metin
 * @param durationMillis   çağrının süresi
 * @param promptTokens     istem token sayısı; bilinmiyorsa 0
 * @param completionTokens yanıt token sayısı; bilinmiyorsa 0
 * @param estimatedCost    tahmini maliyet (USD); yerel modelde 0
 * @param status           denemenin sonucu
 * @param errors           doğrulama hataları ya da sağlayıcı hata iletisi; başarılıysa boş
 * @param at               denemenin zamanı (UTC, DB-03)
 */
public record TranslationAttempt(
        int number,
        String provider,
        String model,
        String promptVersion,
        String rawOutput,
        long durationMillis,
        int promptTokens,
        int completionTokens,
        double estimatedCost,
        Status status,
        List<String> errors,
        Instant at) {

    /** Bir denemenin nasıl sonuçlandığı. */
    public enum Status {
        /** Çıktı şemadan geçti, kurallar üretildi. */
        OK,
        /** Model niyeti belirsiz buldu ya da envanterde olmayan ad kullandı (SRS FR-11). */
        AMBIGUOUS,
        /** Çıktıda JSON nesnesi bulunamadı veya ayrıştırılamadı. */
        PARSE_ERROR,
        /** Çıktı JSON'du ama şema veya anlam doğrulamasından geçmedi. */
        VALIDATION_ERROR,
        /** Sağlayıcıya ulaşılamadı veya hata yanıtı döndü. */
        PROVIDER_ERROR
    }

    public TranslationAttempt {
        Objects.requireNonNull(provider, "provider");
        Objects.requireNonNull(model, "model");
        Objects.requireNonNull(promptVersion, "promptVersion");
        Objects.requireNonNull(rawOutput, "rawOutput");
        Objects.requireNonNull(status, "status");
        Objects.requireNonNull(at, "at");
        errors = List.copyOf(errors);
        if (number < 1) {
            throw new IllegalArgumentException("deneme numarası 1'den küçük olamaz: " + number);
        }
    }

    public int totalTokens() {
        return promptTokens + completionTokens;
    }

    /** Bu denemeden sonra yeniden denemenin anlamı var mı. */
    public boolean isRetryable() {
        return status == Status.PARSE_ERROR || status == Status.VALIDATION_ERROR;
    }

    public String describe() {
        return "deneme " + number + " [" + provider + "/" + model + "] " + status
                + " (" + durationMillis + " ms, " + totalTokens() + " token)"
                + (errors.isEmpty() ? "" : ": " + String.join("; ", errors));
    }

    /** Raporlara ve ileride {@code ceviri_denemesi} satırına yazılacak biçim (SRS FR-13). */
    public Map<String, Object> toJson() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("deneme", number);
        m.put("saglayici", provider);
        m.put("model", model);
        m.put("istem_surumu", promptVersion);
        m.put("durum", status.name());
        m.put("sure_ms", durationMillis);
        m.put("istem_token", promptTokens);
        m.put("yanit_token", completionTokens);
        m.put("tahmini_maliyet", estimatedCost);
        m.put("hatalar", errors);
        m.put("ham_cikti", rawOutput);
        m.put("zaman", at.toString());
        return m;
    }
}
