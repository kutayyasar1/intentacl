package com.intentacl.config;

import com.intentacl.llm.LlmProperties;
import com.intentacl.llm.LlmProvider;
import com.intentacl.translation.TranslationService;
import com.intentacl.validation.IrValidator;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;

import java.time.Duration;

/**
 * LLM sağlayıcı katmanını (YB-06) ve çeviri hizmetini (YB-07) Spring bileşeni olarak sunar.
 *
 * <p>Ayarlar {@code application.properties} dosyasından okunur:
 * <pre>
 * intentacl.llm.provider=ollama
 * intentacl.llm.base-url=http://localhost:11434
 * intentacl.llm.model=qwen2.5:7b-instruct
 * intentacl.llm.temperature=0
 * intentacl.llm.max-retries=2
 * </pre>
 * Verilmeyen değerler {@link LlmProperties#DEFAULTS} içindeki varsayılanları alır. Geçersiz bir
 * değer yazılırsa uygulama açılışta durur.
 *
 * <p>Sağlayıcı nesnesi kurulurken ağa çıkılmaz; Ollama çalışmıyorsa uygulama yine açılır ve hata
 * ilk çeviri denemesinde {@code PROVIDER_ERROR} olarak görünür. Yalnızca {@code openai} seçilip
 * API anahtarı ortam değişkeni tanımlanmamışsa açılış durur, çünkü bu bir yapılandırma hatasıdır.
 */
@Configuration(proxyBeanMethods = false)
public class LlmConfig {

    static final String PREFIX = "intentacl.llm";

    /**
     * Ayarları tek tek okur. Record'lar değiştirilemez olduğu için
     * {@code Bindable.ofInstance(record)} ile bağlama çalışmaz; ayrıntı için
     * {@link RyuAdapterConfig#ryuProperties}.
     */
    @Bean
    public LlmProperties llmProperties(Environment environment) {
        Binder binder = Binder.get(environment);
        LlmProperties d = LlmProperties.DEFAULTS;
        try {
            return new LlmProperties(
                    binder.bind(PREFIX + ".provider", String.class).orElse(d.provider()),
                    binder.bind(PREFIX + ".base-url", String.class).orElse(d.baseUrl()),
                    binder.bind(PREFIX + ".model", String.class).orElse(d.model()),
                    binder.bind(PREFIX + ".temperature", Double.class).orElse(d.temperature()),
                    binder.bind(PREFIX + ".timeout", Duration.class).orElse(d.timeout()),
                    binder.bind(PREFIX + ".max-retries", Integer.class).orElse(d.maxRetries()),
                    binder.bind(PREFIX + ".api-key-env", String.class).orElse(d.apiKeyEnv()),
                    binder.bind(PREFIX + ".cost-per1k-tokens", Double.class)
                            .orElse(d.costPer1kTokens()));
        } catch (RuntimeException e) {
            throw new IllegalStateException(PREFIX + " ayarları okunamadı: " + e.getMessage(), e);
        }
    }

    @Bean
    public LlmProvider llmProvider(LlmProperties properties) {
        return LlmProvider.of(properties);
    }

    @Bean
    public IrValidator irValidator() {
        return new IrValidator();
    }

    @Bean
    public TranslationService translationService(LlmProvider provider, IrValidator validator,
                                                 LlmProperties properties) {
        return new TranslationService(provider, validator, properties);
    }
}
