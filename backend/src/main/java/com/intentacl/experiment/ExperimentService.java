package com.intentacl.experiment;

import com.intentacl.context.Inventory;
import com.intentacl.llm.LlmProperties;
import com.intentacl.llm.LlmProvider;
import com.intentacl.llm.LlmSettingsService;
import com.intentacl.translation.TranslationResult;
import com.intentacl.translation.TranslationService;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Function;
import java.util.function.Supplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Çeviri deneyinin arayüzden çalıştırılması (UI-11, SRS FR-42…47).
 *
 * <p>Test kümesindeki ({@code datasets/ceviri}) niyet cümleleri seçilen modele verilir, her sonuç
 * beklenen çıktıyla puanlanır. Deney arka planda çalışır; ilerleme sorgulanabilir ve deney durdurulabilir.
 * Aynı anda yalnızca bir deney çalışır. Biten deneyin raporu (Markdown, JSON, CSV) rapor klasörüne yazılır.
 *
 * <p>Deney çalışırken canlı çeviriler de aynı LLM sunucusunu kullanır ve yavaşlar; deney ağa hiçbir kural
 * yazmaz, çeviri kayıtlarına da girmez.
 */
public final class ExperimentService implements AutoCloseable {

    /** Bellekte tutulan en çok deney sayısı; eskiler listeden düşer (raporları klasörde kalır). */
    public static final int MAX_RUNS = 20;

    private static final Logger LOG = LoggerFactory.getLogger(ExperimentService.class);

    private final Path dataDirectory;
    private final Path reportDirectory;
    private final Supplier<LlmProperties> settings;
    private final Function<LlmProperties, LlmProvider> providers;
    private final Clock clock;
    private final ExecutorService executor;
    private final AtomicLong ids = new AtomicLong();
    private final Deque<Run> runs = new ArrayDeque<>();

    public enum Status {
        CALISIYOR, TAMAMLANDI, DURDURULDU, HATA
    }

    /** Bir deney. Sonuçlar deney sürerken eklenir; okuyan anlık bir kopya alır. */
    public static final class Run {
        private final long id;
        private final String provider;
        private final String model;
        private final String actor;
        private final Instant startedAt;
        private final int caseCount;
        private final int total;
        private final List<TranslationScorer.CaseScore> scores = Collections.synchronizedList(new ArrayList<>());
        private volatile Status status = Status.CALISIYOR;
        private final java.util.concurrent.atomic.AtomicBoolean cancelRequested =
                new java.util.concurrent.atomic.AtomicBoolean();
        private volatile Instant finishedAt;
        private volatile String error;
        private volatile String reportFolder;
        private volatile String reportError;

        Run(long id, String provider, String model, String actor, Instant startedAt, int caseCount, int total) {
            this.id = id;
            this.provider = provider;
            this.model = model;
            this.actor = actor;
            this.startedAt = startedAt;
            this.caseCount = caseCount;
            this.total = total;
        }

        public long id() {
            return id;
        }

        public String provider() {
            return provider;
        }

        public String model() {
            return model;
        }

        public String actor() {
            return actor;
        }

        public Instant startedAt() {
            return startedAt;
        }

        public int caseCount() {
            return caseCount;
        }

        public int total() {
            return total;
        }

        public Status status() {
            return status;
        }

        public Optional<Instant> finishedAt() {
            return Optional.ofNullable(finishedAt);
        }

        public Optional<String> error() {
            return Optional.ofNullable(error);
        }

        /** Raporun yazıldığı klasörün adı (yol değil); rapor yazılmadıysa boş. */
        public Optional<String> reportFolder() {
            return Optional.ofNullable(reportFolder);
        }

        /** Rapor yazılamadıysa nedeni; sonuçlar yalnızca bellekte (CSV indirilebilir). */
        public Optional<String> reportError() {
            return Optional.ofNullable(reportError);
        }

        public boolean cancelRequested() {
            return cancelRequested.get();
        }

        /**
         * Durum ve sonuçlar birlikte. Önce durum okunur: deney bitti görünüyorsa bütün sonuçları eklenmiştir
         * (durum en son yazılır), böylece bitmiş bir deney eksik sonuçla gösterilmez.
         */
        public Snapshot snapshot() {
            Status s = status;
            return new Snapshot(s, report());
        }

        /** Şu ana kadarki sonuçlardan rapor. */
        public TranslationReport report() {
            List<TranslationScorer.CaseScore> copy;
            synchronized (scores) {
                copy = List.copyOf(scores);
            }
            long end = (finishedAt != null ? finishedAt : Instant.now()).toEpochMilli();
            return new TranslationReport(provider, model, copy, end - startedAt.toEpochMilli());
        }
    }

    /** Test kümesinin büyüklüğü. */
    public record Dataset(int cases, int intents) {
    }

    /** Bir deneyin tutarlı anlık görüntüsü. */
    public record Snapshot(Status status, TranslationReport report) {
    }

    /**
     * @param dataDirectory   {@code datasets} klasörü ({@code envanter.json} ve {@code ceviri/})
     * @param reportDirectory deney raporlarının yazılacağı klasör
     * @param settings        geçerli model ayarları (sağlayıcı, adres, zaman aşımı buradan alınır)
     * @param providers       ayarlardan sağlayıcı kurar
     */
    public ExperimentService(Path dataDirectory, Path reportDirectory, Supplier<LlmProperties> settings,
                             Function<LlmProperties, LlmProvider> providers, Clock clock) {
        this.dataDirectory = Objects.requireNonNull(dataDirectory, "dataDirectory");
        this.reportDirectory = Objects.requireNonNull(reportDirectory, "reportDirectory");
        this.settings = Objects.requireNonNull(settings, "settings");
        this.providers = Objects.requireNonNull(providers, "providers");
        this.clock = Objects.requireNonNull(clock, "clock");
        this.executor = Executors.newSingleThreadExecutor(r -> {
            Thread t = new Thread(r, "ceviri-deneyi");
            t.setDaemon(true);
            return t;
        });
    }

    /** Test kümesinin büyüklüğü; küme okunamazsa nedeni. */
    public Dataset dataset() {
        List<TranslationCase> cases = loadCases();
        return new Dataset(cases.size(), cases.stream().mapToInt(c -> c.intents().size()).sum());
    }

    /**
     * Yeni bir deney başlatır.
     *
     * @param model    modelin adı; boşsa geçerli model
     * @param limit    kaç vakayla çalışılacağı (1…vaka sayısı); boşsa bütün küme
     * @throws ExperimentException.Busy    başka bir deney çalışıyorsa
     * @throws ExperimentException.Invalid model adı ya da sınır geçersizse
     */
    public synchronized Run start(String model, Integer limit, String actor) {
        if (runs.stream().anyMatch(r -> r.status() == Status.CALISIYOR)) {
            throw new ExperimentException.Busy("Bir deney zaten çalışıyor; bitmesini bekleyin ya da durdurun.");
        }
        LlmProperties current = settings.get();
        String m = model == null || model.isBlank() ? current.model() : model.strip();
        if (!LlmSettingsService.MODEL_PATTERN.matcher(m).matches()) {
            throw new ExperimentException.Invalid("Geçersiz model adı: " + m.substring(0, Math.min(m.length(), 100)));
        }
        List<TranslationCase> all = loadCases();
        int n = limit == null ? all.size() : limit;
        if (n < 1 || n > all.size()) {
            throw new ExperimentException.Invalid("Vaka sayısı 1 ile " + all.size() + " arasında olmalı");
        }
        Inventory inventory;
        try {
            inventory = TranslationCaseFiles.inventory(dataDirectory);
        } catch (RuntimeException e) {
            throw unavailable(e);
        }
        List<TranslationCase> cases = sample(all, n);
        LlmProperties properties = current.withTuning(m, current.temperature(), current.maxRetries(), current.timeout());
        LlmProvider provider;
        try {
            provider = providers.apply(properties);
        } catch (IllegalStateException e) {
            throw new ExperimentException.Invalid(e.getMessage());
        }
        int total = cases.stream().mapToInt(c -> c.intents().size()).sum();
        Run run = new Run(ids.incrementAndGet(), properties.provider(), m, actor, clock.instant(), cases.size(), total);
        runs.addFirst(run);
        while (runs.size() > MAX_RUNS) {
            runs.removeLast();
        }
        TranslationService service = new TranslationService(provider, properties);
        executor.execute(() -> execute(run, service, cases, inventory));
        LOG.info("Çeviri deneyi #{} başladı: {} / {}, {} vaka, {} cümle ({} tarafından)", run.id(), run.provider(), m,
                cases.size(), total, actor);
        return run;
    }

    /**
     * Çalışan deneyi durdurur; o an çevrilen cümle bitince durur. Son cümle sürerken istenirse deney
     * yine tamamlanmış sayılır.
     *
     * @return durdurma bu çağrıyla istendiyse {@code true}; deney bitmişse ya da zaten istenmişse {@code false}
     */
    public boolean cancel(long id) {
        Run run = run(id);
        return run.status() == Status.CALISIYOR && run.cancelRequested.compareAndSet(false, true);
    }

    public synchronized List<Run> runs() {
        return List.copyOf(runs);
    }

    public synchronized Run run(long id) {
        return runs.stream().filter(r -> r.id() == id).findFirst()
                .orElseThrow(() -> new ExperimentException.NotFound("Deney #" + id + " yok (yalnızca son "
                        + MAX_RUNS + " deney tutulur; yeniden başlatmada liste boşalır)"));
    }

    /**
     * Uygulama kapanırken çalışan deneyi durdurur ve raporunun yazılmasını en çok {@code wait} kadar bekler;
     * süre dolarsa iş parçacığı kesilir.
     */
    public void close(java.time.Duration wait) {
        runs().forEach(r -> r.cancelRequested.set(true));
        executor.shutdown();
        try {
            if (!executor.awaitTermination(wait.toMillis(), java.util.concurrent.TimeUnit.MILLISECONDS)) {
                LOG.warn("Çeviri deneyi {} sn içinde durmadı; kesiliyor", wait.toSeconds());
                executor.shutdownNow();
            }
        } catch (InterruptedException e) {
            executor.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }

    @Override
    public void close() {
        // Çalışan bir çeviri en çok LLM zaman aşımı kadar sürer; o kadar beklemek kapanışı geciktirir
        close(java.time.Duration.ofSeconds(15));
    }

    private void execute(Run run, TranslationService service, List<TranslationCase> cases, Inventory inventory) {
        try {
            for (TranslationCase testCase : cases) {
                for (int i = 0; i < testCase.intents().size(); i++) {
                    if (run.cancelRequested.get() || Thread.currentThread().isInterrupted()) {
                        finish(run, Status.DURDURULDU, null);
                        return;
                    }
                    TranslationResult result =
                            service.translate(testCase.intents().get(i), inventory, testCase.activeRules());
                    run.scores.add(TranslationScorer.score(testCase, i, result, inventory));
                }
            }
            finish(run, Status.TAMAMLANDI, null);
        } catch (RuntimeException e) {
            LOG.error("Çeviri deneyi #{} hatayla bitti", run.id(), e);
            finish(run, Status.HATA, e.getClass().getSimpleName() + ": " + e.getMessage());
        }
    }

    private void finish(Run run, Status status, String error) {
        run.finishedAt = clock.instant();
        run.error = error;
        if (!run.scores.isEmpty()) {
            String folder = "deney-" + run.id() + "-"
                    + run.startedAt().truncatedTo(java.time.temporal.ChronoUnit.SECONDS).toString().replaceAll("[^0-9TZ]", "")
                    + "-"
                    + run.model().replaceAll("[^A-Za-z0-9._-]", "_");
            try {
                run.report().writeTo(reportDirectory.resolve(folder));
                run.reportFolder = folder;
            } catch (RuntimeException e) {
                LOG.warn("Deney #{} raporu yazılamadı", run.id(), e);
                run.reportError = "Rapor dosyaları yazılamadı (ayrıntı sunucu günlüğünde). Sonuçlar yalnızca bellekte: "
                        + "uygulama yeniden başlamadan CSV dosyasını indirin.";
            }
        }
        run.status = status; // en son: rapor hazır olmadan "bitti" görünmesin
        TranslationReport report = run.report();
        LOG.info("Çeviri deneyi #{} {}: {}/{} cümle, doğruluk %{}", run.id(), status, report.total(), run.total(),
                String.format(java.util.Locale.ROOT, "%.1f", report.accuracy()));
    }

    private List<TranslationCase> loadCases() {
        try {
            return TranslationCaseFiles.load(dataDirectory);
        } catch (RuntimeException e) {
            throw unavailable(e);
        }
    }

    /** Ayrıntı (dosya yolları) yalnızca sunucu günlüğüne yazılır. */
    private static ExperimentException.Unavailable unavailable(RuntimeException e) {
        LOG.warn("Çeviri test kümesi okunamadı", e);
        return new ExperimentException.Unavailable("Test kümesi okunamadı (datasets/envanter.json ve datasets/ceviri). "
                + "Ayrıntı sunucu günlüğünde; intentacl.experiment.data-dir ayarını denetleyin.");
    }

    /**
     * Kümeden {@code limit} vaka seçer: kalıplar sırayla dolaşılır ve her birinden sıradaki vaka alınır,
     * böylece küçük bir koşuda da bütün kalıplar (silme, belirsiz niyet...) temsil edilir. Seçim belirlenimcidir
     * ve kümedeki sırayı korur.
     */
    public static List<TranslationCase> sample(List<TranslationCase> cases, int limit) {
        if (limit >= cases.size()) {
            return cases;
        }
        java.util.Map<String, Deque<TranslationCase>> byPattern = new java.util.LinkedHashMap<>();
        for (TranslationCase c : cases) {
            byPattern.computeIfAbsent(c.pattern(), k -> new ArrayDeque<>()).add(c);
        }
        java.util.Set<TranslationCase> chosen = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());
        while (chosen.size() < limit) {
            for (Deque<TranslationCase> group : byPattern.values()) {
                if (!group.isEmpty() && chosen.size() < limit) {
                    chosen.add(group.poll());
                }
            }
        }
        return cases.stream().filter(chosen::contains).toList();
    }
}
