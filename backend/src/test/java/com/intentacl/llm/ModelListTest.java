package com.intentacl.llm;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.intentacl.llm.LlmStubServer.StubResponse;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** Sağlayıcıdaki modellerin listelenmesi (UI-10). */
class ModelListTest {

    @Test
    void ollamaListsInstalledModelsSorted() {
        try (LlmStubServer stub = LlmStubServer.start()) {
            stub.enqueue(StubResponse.json(Map.of("models", List.of(Map.of("name", "qwen2.5:7b-instruct"),
                    Map.of("name", "llama3.1:8b"), Map.of("size", 1), Map.of("name", " ")))));
            assertThat(new OllamaProvider(stub.ollamaProperties()).availableModels())
                    .containsExactly("llama3.1:8b", "qwen2.5:7b-instruct");
            assertThat(stub.lastRequest().method()).isEqualTo("GET");
            assertThat(stub.lastRequest().path()).isEqualTo("/api/tags");
        }
    }

    @Test
    void openAiListsModelsWithTheKey() {
        try (LlmStubServer stub = LlmStubServer.start()) {
            stub.enqueue(StubResponse.json(Map.of("data", List.of(Map.of("id", "gpt-4o-mini")))));
            assertThat(new OpenAiCompatibleProvider(stub.openaiProperties(), "sk-deneme").availableModels())
                    .containsExactly("gpt-4o-mini");
            assertThat(stub.lastRequest().path()).isEqualTo("/v1/models");
            assertThat(stub.lastRequest().authorization()).isEqualTo("Bearer sk-deneme");
        }
    }

    @Test
    void errorsAreReported() {
        try (LlmStubServer stub = LlmStubServer.start()) {
            stub.enqueue(StubResponse.raw(500, "x"), StubResponse.raw(200, "bozuk"), StubResponse.raw(200, "[1]"),
                    StubResponse.json(Map.of("models", "liste değil")));
            OllamaProvider p = new OllamaProvider(stub.ollamaProperties());
            assertThatThrownBy(p::availableModels).isInstanceOf(LlmException.class).hasMessageContaining("HTTP 500");
            assertThatThrownBy(p::availableModels).hasMessageContaining("JSON olarak okunamadı");
            assertThatThrownBy(p::availableModels).hasMessageContaining("JSON nesnesi değil");
            assertThat(p.availableModels()).isEmpty();
        }
        OllamaProvider closed = new OllamaProvider(LlmProperties.DEFAULTS.withBaseUrl("http://127.0.0.1:1"));
        assertThatThrownBy(closed::availableModels).isInstanceOf(LlmException.class).hasMessageContaining("ulaşılamıyor");
        assertThatThrownBy(() -> LlmProvider.scripted().availableModels()).hasMessageContaining("model listesi vermiyor");
    }
}
