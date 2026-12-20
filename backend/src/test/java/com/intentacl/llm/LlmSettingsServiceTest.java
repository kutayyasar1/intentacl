package com.intentacl.llm;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Model ayarlarının arayüzden değiştirilmesi (UI-10, FR-08). */
class LlmSettingsServiceTest {

    static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-20T10:00:00Z"), ZoneOffset.UTC);

    final InMemoryLlmSettingsRepository repository = new InMemoryLlmSettingsRepository();
    final List<String> applied = new ArrayList<>();

    LlmSettingsService service() {
        return new LlmSettingsService(LlmProperties.DEFAULTS, repository,
                p -> LlmProvider.scripted().withModel(p.model()), (provider, p) -> applied.add(provider.model()), CLOCK);
    }

    @Test
    void startsFromTheFileAndAppliesEverySavedVersion() {
        LlmSettingsService s = service();
        assertThat(s.state().version().id()).isZero();
        assertThat(s.state().version().actor()).isEqualTo("dosya");
        assertThat(s.state().properties()).isEqualTo(LlmProperties.DEFAULTS);
        assertThat(applied).isEmpty(); // dosyadaki ayar zaten çeviri hizmetinde

        LlmSettingsService.Change change = s.update(" llama3.1:8b ", 0.2, 1, 90, 0, "yonetici");
        assertThat(change.summary()).startsWith("model: qwen2.5:7b-instruct → llama3.1:8b");
        LlmSettingsService.State saved = change.state();
        assertThat(saved.version().id()).isEqualTo(1);
        assertThat(saved.properties().model()).isEqualTo("llama3.1:8b");
        assertThat(saved.properties().temperature()).isEqualTo(0.2);
        assertThat(saved.properties().maxRetries()).isEqualTo(1);
        assertThat(saved.properties().timeout()).isEqualTo(Duration.ofSeconds(90));
        assertThat(saved.properties().provider()).isEqualTo(LlmProperties.OLLAMA);
        assertThat(saved.provider().model()).isEqualTo("llama3.1:8b");
        assertThat(applied).containsExactly("llama3.1:8b");

        // Yeniden açılışta son sürüm uygulanır
        applied.clear();
        LlmSettingsService reopened = service();
        assertThat(reopened.state().version().id()).isEqualTo(1);
        assertThat(applied).containsExactly("llama3.1:8b");
    }

    @Test
    void invalidStaleOrEmptyChangesAreRejected() {
        LlmSettingsService s = service();
        assertThatThrownBy(() -> s.update("qwen2.5:7b-instruct", 0, 2, 60, 0, "yonetici"))
                .isInstanceOf(LlmSettingsException.Invalid.class).hasMessage("Kaydedilecek değişiklik yok.");
        assertThatThrownBy(() -> s.update("kötü model", 0, 2, 60, 0, "yonetici"))
                .isInstanceOf(LlmSettingsException.Invalid.class).hasMessageContaining("Geçersiz model adı");
        assertThatThrownBy(() -> s.update(null, 0, 2, 60, 0, "yonetici")).isInstanceOf(LlmSettingsException.Invalid.class);
        assertThatThrownBy(() -> s.update("m", 2.5, 2, 60, 0, "yonetici"))
                .isInstanceOf(LlmSettingsException.Invalid.class).hasMessageContaining("temperature 0 ile 2")
                .hasMessageNotContaining("intentacl.llm.");
        assertThatThrownBy(() -> s.update("m", Double.NaN, 2, 60, 0, "yonetici"))
                .isInstanceOf(LlmSettingsException.Invalid.class).hasMessageContaining("sayı");
        assertThatThrownBy(() -> s.update("m", 0, 9, 60, 0, "yonetici")).isInstanceOf(LlmSettingsException.Invalid.class);
        assertThatThrownBy(() -> s.update("m", 0, 2, 0, 0, "yonetici")).hasMessageContaining("Zaman aşımı");
        assertThatThrownBy(() -> s.update("m", 0, 2, 601, 0, "yonetici")).hasMessageContaining("Zaman aşımı");
        s.update("m", 0, 2, 60, 0, "yonetici");
        assertThatThrownBy(() -> s.update("n", 0, 2, 60, 0, "yonetici"))
                .isInstanceOf(LlmSettingsException.Conflict.class).hasMessageContaining("#0").hasMessageContaining("#1");
        // Aynı veritabanını kullanan başka bir uygulama araya girdiyse
        assertThatThrownBy(() -> repository.append(new LlmSettingsVersion(0, CLOCK.instant(), "x", "ollama", "y", 0, 0, 1), 0))
                .isInstanceOf(LlmSettingsException.Conflict.class);
        assertThatThrownBy(() -> repository.append(repository.latest().orElseThrow(), 1))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(applied).containsExactly("m");
    }

    @Test
    void aVersionSavedByAnotherInstanceIsAppliedBeforeRejectingAStaleChange() {
        LlmSettingsService s = service();
        repository.append(new LlmSettingsVersion(0, CLOCK.instant(), "baska", "ollama", "llama3.1:8b", 0, 2, 60), 0);
        assertThatThrownBy(() -> s.update("m", 0, 2, 60, 0, "yonetici")).isInstanceOf(LlmSettingsException.Conflict.class);
        assertThat(s.state().version().id()).isEqualTo(1);
        assertThat(s.state().properties().model()).isEqualTo("llama3.1:8b");
        assertThat(applied).containsExactly("llama3.1:8b");
        assertThat(s.update("m", 0, 2, 60, 1, "yonetici").state().version().id()).isEqualTo(2);
    }

    @Test
    void aVersionSavedForAnotherProviderIsNotApplied() {
        repository.append(new LlmSettingsVersion(0, CLOCK.instant(), "y", "openai", "gpt-4o-mini", 0, 2, 60), 0);
        LlmSettingsService s = service();
        assertThat(s.state().properties()).isEqualTo(LlmProperties.DEFAULTS);
        assertThat(s.state().version().id()).isEqualTo(1);
        assertThat(s.state().version().actor()).isEqualTo("dosya (sağlayıcı değişti)");
        assertThat(applied).isEmpty();
        // Sonraki kayıt bunun üzerine yapılır ve şimdiki sağlayıcıyla saklanır
        LlmSettingsService.State saved = s.update("llama3.1:8b", 0, 2, 60, 1, "yonetici").state();
        assertThat(saved.version().provider()).isEqualTo("ollama");
        assertThat(repository.latest().orElseThrow().provider()).isEqualTo("ollama");
        // Başka bir uygulama yine OpenAI için kaydettiyse güncelleme sırasında dosyaya dönülür
        repository.append(new LlmSettingsVersion(0, CLOCK.instant(), "y", "openai", "gpt-4o", 0, 2, 60), 2);
        assertThatThrownBy(() -> s.update("x", 0, 2, 60, 2, "yonetici")).isInstanceOf(LlmSettingsException.Conflict.class);
        assertThat(s.state().properties()).isEqualTo(LlmProperties.DEFAULTS);
        assertThat(applied).containsExactly("llama3.1:8b", "qwen2.5:7b-instruct");
    }

    @Test
    void aProviderThatCannotBeBuiltRejectsTheChange() {
        LlmSettingsService s = new LlmSettingsService(LlmProperties.DEFAULTS, repository, p -> {
            if (p.model().equals("bozuk")) {
                throw new IllegalStateException("API anahtarı bulunamadı");
            }
            return LlmProvider.scripted();
        }, (provider, p) -> applied.add(p.model()), CLOCK);
        assertThatThrownBy(() -> s.update("bozuk", 0, 2, 60, 0, "yonetici"))
                .isInstanceOf(LlmSettingsException.Invalid.class).hasMessage("API anahtarı bulunamadı");
        assertThat(repository.latest()).isEmpty();
        assertThat(applied).isEmpty();
    }

    @Test
    void summaryNamesEveryChangedField() {
        LlmProperties a = LlmProperties.DEFAULTS;
        LlmProperties b = a.withTuning("m", 0.5, 1, Duration.ofSeconds(30));
        assertThat(LlmSettingsService.summary(a, b)).isEqualTo(
                "model: qwen2.5:7b-instruct → m; sıcaklık: 0.0 → 0.5; yeniden deneme: 2 → 1; zaman aşımı: 60 sn → 30 sn");
        assertThat(LlmSettingsService.summary(a, a)).isEmpty();
        assertThat(LlmSettingsService.seconds(Duration.ofMillis(10))).isEqualTo(1);
    }
}
