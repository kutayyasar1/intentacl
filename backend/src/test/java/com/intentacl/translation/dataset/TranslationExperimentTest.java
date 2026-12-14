package com.intentacl.translation.dataset;

import com.intentacl.context.Inventory;
import com.intentacl.llm.LlmProperties;
import com.intentacl.llm.LlmProvider;
import com.intentacl.translation.TranslationResult;
import com.intentacl.translation.TranslationService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Çeviri doğruluğu deneyi: 100 vakanın 200 niyet cümlesi gerçek bir LLM'e verilir ve sonuç
 * {@code beklenen-v1.json} ile karşılaştırılır.
 *
 * <p>Gerçek bir model gerektirdiği için varsayılan derlemede çalışmaz. Çalıştırmak için modelin
 * adı verilir; yerel Ollama'nın açık olması gerekir:
 *
 * <pre>
 * ollama serve
 * ollama pull qwen2.5:7b-instruct
 * ./mvnw -pl backend -am test -Dtest=TranslationExperimentTest -Dintentacl.deney.model=qwen2.5:7b-instruct
 * </pre>
 *
 * <p>Başka bir adres ya da sağlayıcı için {@code -Dintentacl.deney.adres} ve
 * {@code -Dintentacl.deney.saglayici} verilir. Rapor
 * {@code backend/target/ceviri-raporu/} altına yazılır.
 *
 * <p>Deney bir <em>ölçüm</em>dür, bir geçme/kalma sınaması değildir: doğruluk düşük çıksa da test
 * başarısız olmaz, çünkü ölçülen şey modelin başarımıdır, kodun doğruluğu değil. Kodun doğruluğu
 * {@link TranslationScorerTest} ve birim testleriyle güvence altındadır. Test yalnızca deneyin
 * gerçekten yürüdüğünü denetler: bütün cümleler işlenmiş olmalı ve en az bir çeviri tamamlanmalıdır.
 */
@EnabledIfSystemProperty(named = TranslationExperimentTest.MODEL_PROPERTY, matches = ".+")
class TranslationExperimentTest {

    static final String MODEL_PROPERTY = "intentacl.deney.model";
    static final String URL_PROPERTY = "intentacl.deney.adres";
    static final String PROVIDER_PROPERTY = "intentacl.deney.saglayici";
    /** Kaç vakayla yetinileceği; deneyi kurarken bütün kümeyi beklememek için. */
    static final String LIMIT_PROPERTY = "intentacl.deney.sinir";

    @Test
    @DisplayName("200 niyet cümlesi çevrilir ve beklenen çıktıyla karşılaştırılır")
    void runExperiment() {
        String model = System.getProperty(MODEL_PROPERTY);
        String provider = System.getProperty(PROVIDER_PROPERTY, LlmProperties.OLLAMA);
        String baseUrl = System.getProperty(URL_PROPERTY,
                LlmProperties.OLLAMA.equals(provider)
                        ? LlmProperties.DEFAULT_OLLAMA_URL
                        : LlmProperties.DEFAULT_OPENAI_URL);

        LlmProperties properties = new LlmProperties(provider, baseUrl, model,
                LlmProperties.DEFAULT_TEMPERATURE, Duration.ofMinutes(5),
                LlmProperties.DEFAULT_MAX_RETRIES, LlmProperties.DEFAULT_API_KEY_ENV, 0.0);

        Inventory inventory = TranslationCaseFiles.inventory();
        List<TranslationCase> cases = TranslationCaseFiles.load();
        int limit = Integer.getInteger(LIMIT_PROPERTY, cases.size());
        if (limit < cases.size()) {
            // Kümenin başından kesmek kalıpları dengesiz bırakır (vakalar kalıba göre sıralıdır),
            // bu yüzden her kalıptan eşit pay almak için adım adım seçilir.
            int step = Math.max(1, cases.size() / limit);
            List<TranslationCase> subset = new ArrayList<>();
            for (int i = 0; i < cases.size() && subset.size() < limit; i += step) {
                subset.add(cases.get(i));
            }
            cases = subset;
        }
        TranslationService service = new TranslationService(LlmProvider.of(properties), properties);

        int totalIntents = cases.stream().mapToInt(c -> c.intents().size()).sum();
        System.out.printf("Çeviri deneyi: %s / %s, %d vaka, %d cümle%s%n",
                provider, model, cases.size(), totalIntents,
                limit < 100 ? "  (SINIRLI KOŞU — rapora yazılmaz)" : "");

        List<TranslationScorer.CaseScore> scores = new ArrayList<>();
        long start = System.nanoTime();
        int done = 0;
        for (TranslationCase testCase : cases) {
            for (int i = 0; i < testCase.intents().size(); i++) {
                TranslationResult result =
                        service.translate(testCase.intents().get(i), inventory, testCase.activeRules());
                TranslationScorer.CaseScore score =
                        TranslationScorer.score(testCase, i, result, inventory);
                scores.add(score);
                done++;
                if (done % 20 == 0 || done == totalIntents) {
                    long correct = scores.stream().filter(TranslationScorer.CaseScore::isCorrect).count();
                    System.out.printf("  %3d/%d  doğru: %d (%%%.1f)%n",
                            done, totalIntents, correct, 100.0 * correct / done);
                }
            }
        }
        long wallClock = (System.nanoTime() - start) / 1_000_000;

        TranslationReport report = new TranslationReport(provider, model, scores, wallClock);
        Path directory = TranslationCaseFiles.reportDirectory();
        report.writeTo(directory);

        System.out.printf("%nDoğruluk: %%%.1f (%d / %d), ortanca gecikme %d ms%n",
                report.accuracy(), report.correct(), report.total(), report.medianLatency());
        System.out.println("Rapor: " + directory.toAbsolutePath());

        assertThat(scores).as("bütün niyet cümleleri işlenmeli").hasSize(totalIntents);
        assertThat(report.correct()).as("en az bir cümle doğru çevrilmeli").isPositive();
        // Sağlayıcı hatası modelin kendi arızasıdır (ör. "token repeat limit reached") ve rapora
        // yazılacak bir bulgudur; ölçümü düşürmez. Ancak hepsi hata alıyorsa sorun modelde değil
        // bağlantıdadır ve o zaman ortada bir ölçüm yoktur.
        assertThat(report.providerErrors())
                .as("sağlayıcı hataları çoğunluğa çıktıysa ölçüm değil bağlantı sorunu vardır; "
                        + "Ollama çalışıyor mu ve model adı doğru mu?")
                .isLessThan(totalIntents / 2);
    }
}
