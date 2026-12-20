package com.intentacl.config;

import com.intentacl.llm.InMemoryLlmSettingsRepository;
import com.intentacl.llm.LlmProperties;
import com.intentacl.llm.LlmProvider;
import com.intentacl.llm.LlmSettingsRepository;
import com.intentacl.llm.LlmSettingsService;
import com.intentacl.llm.OllamaProvider;
import com.intentacl.translation.TranslationService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * LLM katmanının yapılandırmadan kurulması. SRS FR-08: yeni bir model tanımlamak kod değişikliği
 * gerektirmemelidir; bu test modelin yalnızca bir ayar satırıyla değiştiğini gösterir.
 */
class LlmConfigTest {

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withUserConfiguration(LlmConfig.class)
            .withPropertyValues("intentacl.store=memory"); // ayar sürümleri bellekte (veritabanı yok)

    @Test
    @DisplayName("Ayar verilmezse varsayılanlar kullanılır: yerel Ollama, sıcaklık 0")
    void defaultsAreUsedWhenNothingIsConfigured() {
        runner.run(context -> {
            LlmProperties properties = context.getBean(LlmProperties.class);
            assertThat(properties.provider()).isEqualTo(LlmProperties.OLLAMA);
            assertThat(properties.temperature()).isZero();
            assertThat(properties.maxRetries()).isEqualTo(2);
            assertThat(context.getBean(LlmProvider.class)).isInstanceOf(OllamaProvider.class);
            assertThat(context.getBean(TranslationService.class)).isNotNull();
            assertThat(context.getBean(LlmSettingsService.class).state().version().id()).isZero();
            assertThat(context.getBean(LlmSettingsRepository.class)).isInstanceOf(InMemoryLlmSettingsRepository.class);
        });
        runner.withPropertyValues("intentacl.store=postgres").run(context -> assertThat(context).hasFailed());
    }

    @Test
    @DisplayName("Model, adres ve yeniden deneme sayısı ayarlardan okunur (FR-08)")
    void propertiesOverrideDefaults() {
        runner.withPropertyValues(
                "intentacl.llm.model=llama3.1:8b",
                "intentacl.llm.base-url=http://127.0.0.1:11999",
                "intentacl.llm.max-retries=1",
                "intentacl.llm.timeout=20s",
                "intentacl.llm.cost-per1k-tokens=0.15").run(context -> {
            LlmProperties properties = context.getBean(LlmProperties.class);
            assertThat(properties.model()).isEqualTo("llama3.1:8b");
            assertThat(properties.baseUrl()).isEqualTo("http://127.0.0.1:11999");
            assertThat(properties.maxRetries()).isEqualTo(1);
            assertThat(properties.maxAttempts()).isEqualTo(2);
            assertThat(properties.timeout()).isEqualTo(Duration.ofSeconds(20));
            assertThat(properties.estimatedCost(1000)).isEqualTo(0.15);
            assertThat(context.getBean(LlmProvider.class).model()).isEqualTo("llama3.1:8b");
        });
    }

    @Test
    @DisplayName("Geçersiz sağlayıcı adı açılışı durdurur")
    void invalidProviderFailsStartup() {
        runner.withPropertyValues("intentacl.llm.provider=gemini")
                .run(context -> assertThat(context).hasFailed());
    }

    @Test
    @DisplayName("openai seçilip anahtar ortam değişkeni yoksa açılış durur")
    void openAiWithoutKeyFailsStartup() {
        runner.withPropertyValues(
                "intentacl.llm.provider=openai",
                "intentacl.llm.api-key-env=INTENTACL_OLMAYAN_ANAHTAR_DEGISKENI").run(context -> {
            assertThat(context).hasFailed();
            assertThat(context.getStartupFailure())
                    .hasMessageContaining("INTENTACL_OLMAYAN_ANAHTAR_DEGISKENI");
        });
    }
}
