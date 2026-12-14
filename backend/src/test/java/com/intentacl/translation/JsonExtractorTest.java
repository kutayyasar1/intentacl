package com.intentacl.translation;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Ham LLM çıktısından JSON ayıklama. Modeller şemaya uyan JSON'u sıkça fazladan metinle sarar;
 * bu fazlalık yüzünden yeniden deneme harcanmamalıdır (SRS FR-10).
 */
class JsonExtractorTest {

    @Test
    @DisplayName("Yalın JSON olduğu gibi döner")
    void plainJsonIsReturned() {
        assertThat(JsonExtractor.extract("{\"durum\":\"tamam\"}")).contains("{\"durum\":\"tamam\"}");
        assertThat(JsonExtractor.extract("  {\"a\":1}  ")).contains("{\"a\":1}");
    }

    @Test
    @DisplayName("Markdown kod çiti kaldırılır")
    void markdownFencesAreStripped() {
        assertThat(JsonExtractor.extract("```json\n{\"durum\":\"tamam\"}\n```"))
                .contains("{\"durum\":\"tamam\"}");
        assertThat(JsonExtractor.extract("```\n{\"a\":1}\n```")).contains("{\"a\":1}");
        assertThat(JsonExtractor.extract("```json\n{\"a\":1}")).contains("{\"a\":1}");
    }

    @Test
    @DisplayName("Önündeki ve ardındaki açıklama metni atılır")
    void surroundingProseIsIgnored() {
        assertThat(JsonExtractor.extract("İşte kurallar:\n{\"a\":1}\nUmarım yardımcı olur."))
                .contains("{\"a\":1}");
    }

    @Test
    @DisplayName("İç içe nesneler ve diziler dengeli biçimde ayıklanır")
    void nestedStructuresAreBalanced() {
        String json = "{\"kurallar\":[{\"oncelik\":1000,\"ic\":{\"a\":1}}]}";
        assertThat(JsonExtractor.extract("cevap: " + json + " son")).contains(json);
    }

    @Test
    @DisplayName("Dize içindeki süslü parantez ve kaçış karakteri sayılmaz")
    void bracesInsideStringsAreNotCounted() {
        String json = "{\"gerekce\":\"a { b } c\"}";
        assertThat(JsonExtractor.extract(json)).contains(json);

        String escaped = "{\"gerekce\":\"tırnak \\\" ve parantez {\"}";
        assertThat(JsonExtractor.extract(escaped)).contains(escaped);
    }

    @Test
    @DisplayName("Parantez bulunmazsa ya da kapanmazsa boş döner")
    void unbalancedOrMissingJsonYieldsEmpty() {
        assertThat(JsonExtractor.extract("hiç JSON yok")).isEmpty();
        assertThat(JsonExtractor.extract("{\"a\":1")).isEmpty();
        assertThat(JsonExtractor.extract("")).isEmpty();
        assertThat(JsonExtractor.extract(null)).isEqualTo(Optional.empty());
    }

    @Test
    @DisplayName("Çit kaldırma yardımcı yöntemi tek satırlık girdiyi bozmaz")
    void stripFencesHandlesSingleLine() {
        assertThat(JsonExtractor.stripFences("```{\"a\":1}```")).isEqualTo("```{\"a\":1}```");
        assertThat(JsonExtractor.stripFences("{\"a\":1}")).isEqualTo("{\"a\":1}");
    }
}
