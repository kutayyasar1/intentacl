package com.intentacl.experiment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.intentacl.llm.LlmException;
import com.intentacl.llm.LlmProperties;
import com.intentacl.llm.LlmProvider;
import com.intentacl.llm.LlmRequest;
import com.intentacl.llm.LlmResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Çeviri deneyinin arayüzden çalıştırılması (UI-11). Gerçek test kümesi, sahte model. */
public class ExperimentServiceTest {

    static final String AMBIGUOUS = "{\"durum\":\"belirsiz\",\"soru\":\"Hangi ağ?\"}";

    @TempDir
    Path reports;

    ExperimentService service;

    /** Her çağrıda aynı yanıtı veren; istenirse bir kapıda bekleyen sahte model. */
    static final class FakeModel implements LlmProvider {
        final String model;
        final String reply;
        final CountDownLatch gate;
        final AtomicInteger calls = new AtomicInteger();

        FakeModel(String model, String reply, CountDownLatch gate) {
            this.model = model;
            this.reply = reply;
            this.gate = gate;
        }

        @Override
        public String name() {
            return "sahte";
        }

        @Override
        public String model() {
            return model;
        }

        @Override
        public LlmResponse complete(LlmRequest request) {
            calls.incrementAndGet();
            if (gate != null) {
                try {
                    gate.await(5, TimeUnit.SECONDS);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }
            if (reply == null) {
                throw LlmException.unreachable("sahte sağlayıcıya ulaşılamıyor", null);
            }
            return new LlmResponse(reply, model, 10, 5, 3, Instant.now());
        }
    }

    ExperimentService service(Function<LlmProperties, LlmProvider> providers) {
        service = new ExperimentService(TranslationCaseFiles.dataDirectory(), reports, () -> LlmProperties.DEFAULTS,
                providers, Clock.systemUTC());
        return service;
    }

    @AfterEach
    void close() {
        if (service != null) {
            service.close();
        }
    }

    /** Belirsiz yanıt veren, {@code gate} açılana dek bekleyen sahte model (başka testler için). */
    public static LlmProvider fake(String model, CountDownLatch gate) {
        return new FakeModel(model, AMBIGUOUS, gate);
    }

    public static ExperimentService.Run await(ExperimentService s, long id) throws InterruptedException {
        for (int i = 0; i < 500 && s.run(id).status() == ExperimentService.Status.CALISIYOR; i++) {
            Thread.sleep(10);
        }
        return s.run(id);
    }

    @Test
    void aRunScoresEverySentenceAndWritesTheReport() throws Exception {
        ExperimentService s = service(p -> new FakeModel(p.model(), AMBIGUOUS, null));
        ExperimentService.Dataset dataset = s.dataset();
        assertThat(dataset.cases()).isEqualTo(100);
        assertThat(dataset.intents()).isEqualTo(200);

        ExperimentService.Run run = s.start(" llama3.1:8b ", 4, "yonetici");
        assertThat(run.model()).isEqualTo("llama3.1:8b");
        assertThat(run.provider()).isEqualTo(LlmProperties.OLLAMA);
        assertThat(run.caseCount()).isEqualTo(4);
        assertThat(run.total()).isEqualTo(8);
        ExperimentService.Run done = await(s, run.id());
        assertThat(done.status()).isEqualTo(ExperimentService.Status.TAMAMLANDI);
        assertThat(done.finishedAt()).isPresent();
        TranslationReport report = done.report();
        assertThat(report.total()).isEqualTo(8);
        // Belirsiz yanıt yalnızca belirsiz beklenen vakalarda doğrudur
        assertThat(report.correct()).isLessThan(8);
        assertThat(report.outcomes()).containsKey("YANLIS_DURUM");
        assertThat(report.byPattern()).isNotEmpty();

        Path folder = reports.resolve(done.reportFolder().orElseThrow());
        assertThat(done.reportFolder().orElseThrow()).startsWith("deney-1-").endsWith("-llama3.1_8b");
        assertThat(folder.resolve("ceviri-raporu.md")).exists();
        assertThat(folder.resolve("ceviri-sonuclari.json")).exists();
        List<String> csv = Files.readAllLines(folder.resolve("ceviri-sonuclari.csv"));
        assertThat(csv).hasSize(9);
        assertThat(csv.get(0)).isEqualTo("\uFEFF" + TranslationReport.CSV_HEADER);
        assertThat(s.runs()).extracting(ExperimentService.Run::id).containsExactly(1L);
        assertThat(s.cancel(1)).isFalse();
    }

    @Test
    void onlyOneRunAtATimeAndARunCanBeStopped() throws Exception {
        CountDownLatch gate = new CountDownLatch(1);
        FakeModel[] made = new FakeModel[1];
        ExperimentService s = service(p -> made[0] = new FakeModel(p.model(), AMBIGUOUS, gate));
        ExperimentService.Run run = s.start(null, null, "yonetici");
        assertThat(run.model()).isEqualTo("qwen2.5:7b-instruct");
        assertThat(run.total()).isEqualTo(200);
        assertThatThrownBy(() -> s.start(null, 1, "yonetici")).isInstanceOf(ExperimentException.Busy.class);
        // İlk cümle modelde beklerken durdur: yükte durdurma isteği ilk cümleden önce gelebiliyordu
        for (int i = 0; i < 500 && (made[0] == null || made[0].calls.get() == 0); i++) {
            Thread.sleep(10);
        }
        assertThat(s.cancel(run.id())).isTrue();
        assertThat(s.cancel(run.id())).as("ikinci istek yeni bir durdurma değildir").isFalse();
        assertThat(run.cancelRequested()).isTrue();
        gate.countDown();
        ExperimentService.Run stopped = await(s, run.id());
        assertThat(stopped.status()).isEqualTo(ExperimentService.Status.DURDURULDU);
        assertThat(stopped.report().total()).isEqualTo(1);
        assertThat(made[0].calls.get()).isLessThanOrEqualTo(3); // o anki cümlenin denemeleri
        assertThat(stopped.reportFolder()).isPresent();
        // Durdurulduktan sonra yenisi başlatılabilir
        assertThat(s.start(null, 1, "yonetici").id()).isEqualTo(2);
    }

    @Test
    void aReportThatCannotBeWrittenIsReportedAndResultsStayInMemory() throws Exception {
        Path notADirectory = Files.writeString(reports.resolve("dosya"), "x");
        service = new ExperimentService(TranslationCaseFiles.dataDirectory(), notADirectory,
                () -> LlmProperties.DEFAULTS, p -> new FakeModel(p.model(), AMBIGUOUS, null), Clock.systemUTC());
        ExperimentService.Run run = await(service, service.start("m", 1, "y").id());
        assertThat(run.status()).isEqualTo(ExperimentService.Status.TAMAMLANDI);
        assertThat(run.reportFolder()).isEmpty();
        assertThat(run.reportError()).get().asString().contains("CSV").doesNotContain(notADirectory.toString());
        assertThat(run.snapshot().report().total()).isEqualTo(2);
        assertThat(run.snapshot().status()).isEqualTo(ExperimentService.Status.TAMAMLANDI);
    }

    @Test
    void closingStopsARunningExperimentAndKeepsItsResults() throws Exception {
        CountDownLatch gate = new CountDownLatch(1);
        ExperimentService s = service(p -> new FakeModel(p.model(), AMBIGUOUS, gate));
        ExperimentService.Run run = s.start("m", 3, "y");
        Thread opener = new Thread(() -> {
            try {
                Thread.sleep(100);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            gate.countDown();
        });
        opener.start();
        s.close(java.time.Duration.ofSeconds(5)); // durdurma, kapı açılmadan istenir
        opener.join();
        assertThat(run.status()).isEqualTo(ExperimentService.Status.DURDURULDU);
        assertThat(run.reportFolder()).isPresent();
        // Süre dolarsa iş parçacığı kesilir
        CountDownLatch never = new CountDownLatch(1);
        ExperimentService slow = service(p -> new FakeModel(p.model(), AMBIGUOUS, never));
        ExperimentService.Run stuck = slow.start("m", 1, "y");
        slow.close(java.time.Duration.ofMillis(50));
        assertThat(await(slow, stuck.id()).status()).isNotEqualTo(ExperimentService.Status.CALISIYOR);
    }

    @Test
    void providerErrorsAreCountedAndNotFatal() throws Exception {
        ExperimentService s = service(p -> new FakeModel(p.model(), null, null));
        ExperimentService.Run run = await(s, s.start("m", 1, "yonetici").id());
        assertThat(run.status()).isEqualTo(ExperimentService.Status.TAMAMLANDI);
        assertThat(run.report().providerErrors()).isEqualTo(2);
        assertThat(run.report().outcomes()).containsEntry("CEVIRILEMEDI", 2L);
    }

    @Test
    void anUnexpectedFailureEndsTheRunWithAnError() throws Exception {
        ExperimentService s = service(p -> new LlmProvider() {
            @Override
            public String name() {
                return "bozuk";
            }

            @Override
            public String model() {
                return p.model();
            }

            @Override
            public LlmResponse complete(LlmRequest request) {
                throw new IllegalStateException("beklenmeyen");
            }
        });
        ExperimentService.Run run = await(s, s.start("m", 1, "yonetici").id());
        assertThat(run.status()).isEqualTo(ExperimentService.Status.HATA);
        assertThat(run.error()).contains("IllegalStateException: beklenmeyen");
        assertThat(run.reportFolder()).isEmpty();
    }

    @Test
    void invalidRequestsAreRejected() {
        ExperimentService s = service(p -> {
            if (p.model().equals("anahtarsiz")) {
                throw new IllegalStateException("API anahtarı yok");
            }
            return new FakeModel(p.model(), AMBIGUOUS, null);
        });
        assertThatThrownBy(() -> s.start("kötü model", 1, "y")).isInstanceOf(ExperimentException.Invalid.class)
                .hasMessageContaining("Geçersiz model adı");
        assertThatThrownBy(() -> s.start("m", 0, "y")).hasMessageContaining("1 ile 100");
        assertThatThrownBy(() -> s.start("m", 101, "y")).hasMessageContaining("1 ile 100");
        assertThatThrownBy(() -> s.start("anahtarsiz", 1, "y")).isInstanceOf(ExperimentException.Invalid.class)
                .hasMessage("API anahtarı yok");
        assertThatThrownBy(() -> s.run(9)).isInstanceOf(ExperimentException.NotFound.class);
        assertThatThrownBy(() -> s.cancel(9)).isInstanceOf(ExperimentException.NotFound.class);

        ExperimentService missing = new ExperimentService(reports, reports, () -> LlmProperties.DEFAULTS,
                p -> new FakeModel(p.model(), AMBIGUOUS, null), Clock.systemUTC());
        assertThatThrownBy(missing::dataset).isInstanceOf(ExperimentException.Unavailable.class)
                .hasMessageStartingWith("Test kümesi okunamadı").hasMessageNotContaining(reports.toString());
        assertThatThrownBy(() -> missing.start("m", 1, "y")).isInstanceOf(ExperimentException.Unavailable.class);
        missing.close();
    }

    @Test
    void oldRunsFallOffTheList() throws Exception {
        ExperimentService s = service(p -> new FakeModel(p.model(), AMBIGUOUS, null));
        for (int i = 0; i < ExperimentService.MAX_RUNS + 2; i++) {
            await(s, s.start("m", 1, "y").id());
        }
        assertThat(s.runs()).hasSize(ExperimentService.MAX_RUNS);
        assertThat(s.runs().get(0).id()).isEqualTo(ExperimentService.MAX_RUNS + 2L);
        assertThatThrownBy(() -> s.run(1)).isInstanceOf(ExperimentException.NotFound.class);
    }

    @Test
    void sampleTakesAnEvenSpreadAndCsvCellsAreSafe() {
        List<TranslationCase> all = TranslationCaseFiles.load();
        assertThat(ExperimentService.sample(all, 100)).isSameAs(all);
        long patterns = all.stream().map(TranslationCase::pattern).distinct().count();
        for (int limit : new int[] {9, 10, 60, 99}) {
            List<TranslationCase> subset = ExperimentService.sample(all, limit);
            assertThat(subset).hasSize(limit).doesNotHaveDuplicates();
            assertThat(subset.stream().map(TranslationCase::pattern).distinct().count())
                    .as("%d vakada bütün kalıplar", limit).isEqualTo(patterns);
            assertThat(all).containsSubsequence(subset);
        }
        assertThat(TranslationReport.cell("=HYPERLINK(1)")).isEqualTo("'=HYPERLINK(1)");
        assertThat(TranslationReport.cell("-1")).isEqualTo("'-1");
        assertThat(TranslationReport.cell("a;b \"c\"")).isEqualTo("\"a;b \"\"c\"\"\"");
        assertThat(TranslationReport.cell("satır\nsonu")).isEqualTo("\"satır\nsonu\"");
        assertThat(TranslationReport.cell(null)).isEmpty();
        assertThat(TranslationReport.cell("düz")).isEqualTo("düz");
    }
}
