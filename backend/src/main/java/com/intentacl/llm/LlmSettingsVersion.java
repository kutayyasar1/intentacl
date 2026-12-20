package com.intentacl.llm;

import java.time.Instant;
import java.util.Objects;

/**
 * Model ayarlarının arayüzden kaydedilmiş bir sürümü (UI-10).
 *
 * @param id             sürüm numarası; kaydedilmemişse 0
 * @param at             kaydedildiği an (UTC)
 * @param actor          değiştiren yönetici
 * @param provider       kaydın yapıldığı sağlayıcı ({@code ollama} ya da {@code openai})
 * @param model          model adı
 * @param temperature    örnekleme sıcaklığı
 * @param maxRetries     şema hatasında ek deneme sayısı
 * @param timeoutSeconds tek çağrının zaman aşımı (saniye)
 */
public record LlmSettingsVersion(long id, Instant at, String actor, String provider, String model, double temperature, int maxRetries,
                                 int timeoutSeconds) {

    public LlmSettingsVersion {
        Objects.requireNonNull(at, "at");
        Objects.requireNonNull(actor, "actor");
        Objects.requireNonNull(provider, "provider");
        Objects.requireNonNull(model, "model");
    }

    public LlmSettingsVersion withId(long newId) {
        return new LlmSettingsVersion(newId, at, actor, provider, model, temperature, maxRetries, timeoutSeconds);
    }
}
