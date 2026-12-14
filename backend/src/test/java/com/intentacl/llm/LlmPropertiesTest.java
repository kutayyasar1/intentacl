package com.intentacl.llm;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Sağlayıcı ayarlarının doğrulanması ve SRS'te sayı verilen varsayılanlar.
 */
class LlmPropertiesTest {

    @Test
    @DisplayName("Varsayılanlar: yerel Ollama, sıcaklık 0 (FR-09), iki yeniden deneme (FR-10)")
    void defaultsMatchRequirements() {
        LlmProperties p = LlmProperties.DEFAULTS;
        assertThat(p.provider()).isEqualTo(LlmProperties.OLLAMA);
        assertThat(p.isOllama()).isTrue();
        assertThat(p.baseUrl()).isEqualTo("http://localhost:11434");
        assertThat(p.temperature()).isZero();
        assertThat(p.maxRetries()).isEqualTo(2);
        assertThat(p.maxAttempts()).isEqualTo(3);
        assertThat(p.costPer1kTokens()).isZero();
        assertThat(p.apiKeyEnv()).isEqualTo("INTENTACL_LLM_API_KEY");
    }

    @Test
    @DisplayName("Sağlayıcı adı küçük harfe çevrilir ve sondaki eğik çizgi atılır")
    void providerIsNormalised() {
        LlmProperties p = new LlmProperties("  OLLAMA  ", "http://localhost:11434/", " model ", 0.0,
                Duration.ofSeconds(5), 1, " ANAHTAR ", 0.0);
        assertThat(p.provider()).isEqualTo("ollama");
        assertThat(p.baseUrl()).isEqualTo("http://localhost:11434");
        assertThat(p.model()).isEqualTo("model");
        assertThat(p.apiKeyEnv()).isEqualTo("ANAHTAR");
    }

    @Test
    @DisplayName("Tanınmayan sağlayıcı reddedilir")
    void unknownProviderIsRejected() {
        assertThatThrownBy(() -> LlmProperties.DEFAULTS.withProvider("gemini"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("ollama")
                .hasMessageContaining("openai");
    }

    @Test
    @DisplayName("Boş ve geçersiz değerler reddedilir")
    void invalidValuesAreRejected() {
        assertThatThrownBy(() -> LlmProperties.DEFAULTS.withProvider(" "))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("provider");
        assertThatThrownBy(() -> LlmProperties.DEFAULTS.withProvider(null))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("provider");
        assertThatThrownBy(() -> LlmProperties.DEFAULTS.withBaseUrl(""))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("base-url");
        assertThatThrownBy(() -> LlmProperties.DEFAULTS.withBaseUrl(null))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("base-url");
        assertThatThrownBy(() -> LlmProperties.DEFAULTS.withModel("  "))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("model");
        assertThatThrownBy(() -> LlmProperties.DEFAULTS.withModel(null))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("model");
    }

    @Test
    @DisplayName("Sıcaklık, zaman aşımı, yeniden deneme ve fiyat aralık denetimi")
    void numericBoundsAreChecked() {
        assertThatThrownBy(() -> props(-0.1, Duration.ofSeconds(1), 1, 0.0))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("temperature");
        assertThatThrownBy(() -> props(2.1, Duration.ofSeconds(1), 1, 0.0))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("temperature");
        assertThatThrownBy(() -> props(0.0, Duration.ZERO, 1, 0.0))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("timeout");
        assertThatThrownBy(() -> props(0.0, Duration.ofSeconds(-1), 1, 0.0))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("timeout");
        assertThatThrownBy(() -> props(0.0, null, 1, 0.0))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("timeout");
        assertThatThrownBy(() -> props(0.0, Duration.ofSeconds(1), -1, 0.0))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("max-retries");
        assertThatThrownBy(() -> props(0.0, Duration.ofSeconds(1), 6, 0.0))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("max-retries");
        assertThatThrownBy(() -> props(0.0, Duration.ofSeconds(1), 1, -0.5))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("cost");
        assertThatThrownBy(() -> new LlmProperties("ollama", "http://x", "m", 0.0,
                Duration.ofSeconds(1), 1, " ", 0.0))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("api-key-env");
    }

    @Test
    @DisplayName("Tahmini maliyet token sayısıyla orantılıdır (FR-13)")
    void estimatedCostScalesWithTokens() {
        LlmProperties paid = props(0.0, Duration.ofSeconds(1), 2, 0.5);
        assertThat(paid.estimatedCost(0)).isZero();
        assertThat(paid.estimatedCost(1000)).isEqualTo(0.5);
        assertThat(paid.estimatedCost(2500)).isEqualTo(1.25);
        assertThat(LlmProperties.DEFAULTS.estimatedCost(10_000)).isZero();
    }

    @Test
    @DisplayName("withModel ve withBaseUrl diğer alanları korur (FR-08: kod değişmeden model değişir)")
    void withMethodsKeepOtherFields() {
        LlmProperties base = props(0.0, Duration.ofSeconds(30), 2, 0.25);
        LlmProperties changed = base.withModel("llama3.1:8b");
        assertThat(changed.model()).isEqualTo("llama3.1:8b");
        assertThat(changed.costPer1kTokens()).isEqualTo(0.25);
        assertThat(changed.timeout()).isEqualTo(Duration.ofSeconds(30));
        assertThat(base.withBaseUrl("http://other").costPer1kTokens()).isEqualTo(0.25);
        assertThat(base.withProvider("openai").costPer1kTokens()).isEqualTo(0.25);
        assertThat(base.withProvider("openai").isOllama()).isFalse();
    }

    private static LlmProperties props(double temperature, Duration timeout, int retries, double cost) {
        return new LlmProperties("ollama", "http://localhost:11434", "model", temperature,
                timeout, retries, "ANAHTAR", cost);
    }
}
