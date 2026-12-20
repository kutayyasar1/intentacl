package com.intentacl.api;

import com.intentacl.audit.AuditEventType;
import com.intentacl.audit.AuditTrail;
import com.intentacl.experiment.ExperimentException;
import com.intentacl.experiment.ExperimentService;
import com.intentacl.experiment.TranslationReport;
import com.intentacl.experiment.TranslationScorer;
import jakarta.servlet.http.HttpServletRequest;
import java.nio.charset.StandardCharsets;
import java.security.Principal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Çeviri deneyleri (UI-11, SRS FR-42…47). Yalnızca Yönetici.
 *
 * <pre>
 * GET  /api/experiments              test kümesi ve son deneyler
 * POST /api/experiments              yeni deney {model?, limit?}
 * GET  /api/experiments/{id}         ilerleme ve sonuçlar
 * POST /api/experiments/{id}/cancel  durdur
 * GET  /api/experiments/{id}/csv     cümle başına sonuçlar (CSV)
 * </pre>
 */
@RestController
@RequestMapping("/api/experiments")
public class ExperimentController {

    /** Ayrıntıda gösterilen en çok yanlış sonuç sayısı; hepsi CSV'de. */
    static final int MAX_WRONG = 100;

    private final ExperimentService experiments;
    private final AuditTrail audit;

    public ExperimentController(ExperimentService experiments, AuditTrail audit) {
        this.experiments = experiments;
        this.audit = audit;
    }

    public record StartRequest(String model, Integer limit) {
    }

    public record PatternView(String pattern, long correct, long total) {
    }

    public record WrongView(String intentId, String pattern, String outcome, String intent, String detail) {
    }

    /** Bir deney. Ayrıntı alanları ({@code patterns}, {@code outcomes}, {@code wrong}) listede boştur. */
    public record RunView(long id, String provider, String model, String actor, Instant startedAt,
                          Instant finishedAt, String status, String error, boolean cancelRequested, int cases,
                          int total, int done, long correct, double accuracy, long providerErrors,
                          long medianLatencyMs, int totalTokens, String reportFolder, String reportError,
                          List<PatternView> patterns,
                          Map<String, Long> outcomes, List<WrongView> wrong) {

        static RunView of(ExperimentService.Run r, boolean details) {
            ExperimentService.Snapshot snapshot = r.snapshot();
            TranslationReport report = snapshot.report();
            List<PatternView> patterns = new ArrayList<>();
            List<WrongView> wrong = new ArrayList<>();
            if (details) {
                report.byPattern().forEach((k, v) -> patterns.add(new PatternView(k, v[1], v[0])));
                for (TranslationScorer.CaseScore s : report.scores()) {
                    if (!s.isCorrect() && wrong.size() < MAX_WRONG) {
                        wrong.add(new WrongView(s.intentId(), s.pattern(), s.outcome().name(), s.intent(), s.detail()));
                    }
                }
            }
            return new RunView(r.id(), r.provider(), r.model(), r.actor(), r.startedAt(), r.finishedAt().orElse(null),
                    snapshot.status().name(), r.error().orElse(null), r.cancelRequested(), r.caseCount(), r.total(),
                    report.total(), report.correct(), report.accuracy(), report.providerErrors(),
                    report.medianLatency(), report.totalTokens(), r.reportFolder().orElse(null),
                    r.reportError().orElse(null),
                    details ? patterns : null, details ? report.outcomes() : null, details ? wrong : null);
        }
    }

    public record OverviewView(ExperimentService.Dataset dataset, String datasetError, List<RunView> runs) {
    }

    @GetMapping
    public OverviewView overview() {
        ExperimentService.Dataset dataset = null;
        String error = null;
        try {
            dataset = experiments.dataset();
        } catch (ExperimentException.Unavailable e) {
            error = e.getMessage();
        }
        return new OverviewView(dataset, error, experiments.runs().stream().map(r -> RunView.of(r, false)).toList());
    }

    @PostMapping
    @ResponseStatus(HttpStatus.ACCEPTED)
    public RunView start(@RequestBody StartRequest request, Principal admin, HttpServletRequest http) {
        ExperimentService.Run run = experiments.start(request.model(), request.limit(), admin.getName());
        // Deney numaraları yeniden başlatmada baştan sayılır; başlama anı kaydı tekil yapar
        audit.record(admin.getName(), http.getRemoteAddr(), AuditEventType.DENEY_BASLATILDI, "deney #" + run.id(),
                run.provider() + " / " + run.model() + ", " + run.caseCount() + " vaka, " + run.total() + " cümle; "
                        + "başladı " + run.startedAt());
        return RunView.of(run, true);
    }

    @GetMapping("/{id}")
    public RunView run(@PathVariable long id) {
        return RunView.of(experiments.run(id), true);
    }

    @PostMapping("/{id}/cancel")
    public RunView cancel(@PathVariable long id, Principal admin, HttpServletRequest http) {
        if (experiments.cancel(id)) {
            audit.record(admin.getName(), http.getRemoteAddr(), AuditEventType.DENEY_DURDURULDU, "deney #" + id,
                    "başladı " + experiments.run(id).startedAt());
        }
        return RunView.of(experiments.run(id), true);
    }

    @GetMapping("/{id}/csv")
    public ResponseEntity<byte[]> csv(@PathVariable long id) {
        ExperimentService.Run run = experiments.run(id);
        String name = "ceviri-deneyi-" + id + "-" + run.model().replaceAll("[^A-Za-z0-9._-]", "_") + ".csv";
        return ResponseEntity.ok()
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(name).build().toString())
                .body(run.report().csv().getBytes(StandardCharsets.UTF_8));
    }
}
