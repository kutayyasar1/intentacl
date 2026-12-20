package com.intentacl.llm;

import java.time.Duration;
import java.util.Locale;

/**
 * LLM sağlayıcı katmanının (YB-06) ayarları. {@code application.properties} dosyasında
 * {@code intentacl.llm.*} anahtarlarıyla değiştirilir.
 *
 * <p>SRS FR-08 yeni bir modelin kod değişikliği olmadan tanımlanabilmesini ister: sağlayıcı,
 * adres ve model adı burada birer ayardır, dolayısıyla model değiştirmek tek satırlık bir
 * yapılandırma değişikliğidir. SDD Çizelge 3.1 iki sağlayıcı öngörür: yerel {@code ollama} ve
 * {@code openai} uyumlu API.
 *
 * <p>API anahtarı kasıtlı olarak burada tutulmaz; yalnızca anahtarı taşıyan ortam değişkeninin
 * <em>adı</em> saklanır. Böylece anahtar yapılandırma dosyasına ve sürüm denetimine girmez.
 *
 * @param provider    sağlayıcı adı: {@value #OLLAMA} veya {@value #OPENAI}
 * @param baseUrl     sağlayıcının adresi
 * @param model       kullanılacak model adı (ör. {@code qwen2.5:7b-instruct})
 * @param temperature örnekleme sıcaklığı. SRS FR-09: tekrarlanabilirlik için varsayılan 0
 * @param timeout     tek bir çağrının zaman aşımı
 * @param maxRetries  şema doğrulaması başarısızsa yapılacak ek deneme sayısı.
 *                    SRS FR-10: en fazla iki
 * @param apiKeyEnv   API anahtarını taşıyan ortam değişkeninin adı
 * @param costPer1kTokens 1000 token başına birim fiyat (USD). SRS FR-13 her çeviri denemesinin
 *                        tahmini maliyetinin kaydedilmesini ister; yerel modelde 0'dır
 */
public record LlmProperties(String provider, String baseUrl, String model, double temperature,
                            Duration timeout, int maxRetries, String apiKeyEnv,
                            double costPer1kTokens) {

    public static final String OLLAMA = "ollama";
    public static final String OPENAI = "openai";

    public static final String DEFAULT_OLLAMA_URL = "http://localhost:11434";
    public static final String DEFAULT_OPENAI_URL = "https://api.openai.com";

    /** SRS FR-09: sıcaklık varsayılan olarak 0. */
    public static final double DEFAULT_TEMPERATURE = 0.0;

    /** SRS FR-10: şema hatasında en fazla iki yeniden deneme. */
    public static final int DEFAULT_MAX_RETRIES = 2;

    public static final Duration DEFAULT_TIMEOUT = Duration.ofSeconds(60);
    public static final String DEFAULT_API_KEY_ENV = "INTENTACL_LLM_API_KEY";

    /** Yerel Ollama ile çalışan varsayılanlar. */
    public static final LlmProperties DEFAULTS = new LlmProperties(
            OLLAMA, DEFAULT_OLLAMA_URL, "qwen2.5:7b-instruct", DEFAULT_TEMPERATURE,
            DEFAULT_TIMEOUT, DEFAULT_MAX_RETRIES, DEFAULT_API_KEY_ENV, 0.0);

    public LlmProperties {
        if (provider == null || provider.isBlank()) {
            throw new IllegalArgumentException("intentacl.llm.provider boş olamaz");
        }
        provider = provider.strip().toLowerCase(Locale.ROOT);
        if (!provider.equals(OLLAMA) && !provider.equals(OPENAI)) {
            throw new IllegalArgumentException(
                    "intentacl.llm.provider yalnızca '" + OLLAMA + "' veya '" + OPENAI
                            + "' olabilir: " + provider);
        }
        if (baseUrl == null || baseUrl.isBlank()) {
            throw new IllegalArgumentException("intentacl.llm.base-url boş olamaz");
        }
        baseUrl = baseUrl.strip();
        baseUrl = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
        if (model == null || model.isBlank()) {
            throw new IllegalArgumentException("intentacl.llm.model boş olamaz");
        }
        model = model.strip();
        if (temperature < 0.0 || temperature > 2.0) {
            throw new IllegalArgumentException(
                    "intentacl.llm.temperature 0 ile 2 arasında olmalı: " + temperature);
        }
        if (timeout == null || timeout.isNegative() || timeout.isZero()) {
            throw new IllegalArgumentException("intentacl.llm.timeout pozitif olmalı: " + timeout);
        }
        if (maxRetries < 0 || maxRetries > 5) {
            throw new IllegalArgumentException(
                    "intentacl.llm.max-retries 0 ile 5 arasında olmalı: " + maxRetries);
        }
        if (apiKeyEnv == null || apiKeyEnv.isBlank()) {
            throw new IllegalArgumentException("intentacl.llm.api-key-env boş olamaz");
        }
        apiKeyEnv = apiKeyEnv.strip();
        if (costPer1kTokens < 0.0) {
            throw new IllegalArgumentException(
                    "intentacl.llm.cost-per1k-tokens negatif olamaz: " + costPer1kTokens);
        }
    }

    /** Verilen token sayısı için tahmini maliyet (USD). SRS FR-13. */
    public double estimatedCost(int totalTokens) {
        return totalTokens / 1000.0 * costPer1kTokens;
    }

    /** Toplam çeviri denemesi sayısı: ilk deneme ve yeniden denemeler (SRS FR-10). */
    public int maxAttempts() {
        return maxRetries + 1;
    }

    public boolean isOllama() {
        return OLLAMA.equals(provider);
    }

    public LlmProperties withBaseUrl(String url) {
        return new LlmProperties(provider, url, model, temperature, timeout, maxRetries, apiKeyEnv,
                costPer1kTokens);
    }

    /** Arayüzden değiştirilebilen alanlar (UI-10): model, sıcaklık, yeniden deneme, zaman aşımı. */
    public LlmProperties withTuning(String newModel, double newTemperature, int newMaxRetries, Duration newTimeout) {
        return new LlmProperties(provider, baseUrl, newModel, newTemperature, newTimeout, newMaxRetries, apiKeyEnv,
                costPer1kTokens);
    }

    public LlmProperties withModel(String newModel) {
        return new LlmProperties(provider, baseUrl, newModel, temperature, timeout, maxRetries, apiKeyEnv,
                costPer1kTokens);
    }

    public LlmProperties withProvider(String newProvider) {
        return new LlmProperties(newProvider, baseUrl, model, temperature, timeout, maxRetries, apiKeyEnv,
                costPer1kTokens);
    }
}
