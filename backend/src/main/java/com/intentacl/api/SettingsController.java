package com.intentacl.api;

import com.intentacl.adapter.RyuProperties;
import com.intentacl.audit.AuditEventType;
import com.intentacl.audit.AuditTrail;
import com.intentacl.llm.LlmException;
import com.intentacl.llm.LlmProperties;
import com.intentacl.llm.LlmSettingsException;
import com.intentacl.llm.LlmSettingsService;
import com.intentacl.llm.LlmSettingsVersion;
import com.intentacl.translation.PromptTemplate;
import jakarta.servlet.http.HttpServletRequest;
import java.security.Principal;
import java.time.Instant;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Ayarlar (UI-10).
 *
 * <pre>
 * GET /api/settings             geçerli ayarlar: model, denetleyici, görevler ayrılığı (bütün roller)
 * GET /api/settings/llm/models  sağlayıcıdaki modeller (yalnızca Yönetici)
 * PUT /api/settings/llm         model ayarlarını değiştir (yalnızca Yönetici)
 * </pre>
 * Sağlayıcı, adresler ve görevler ayrılığı {@code application.properties} dosyasından gelir ve burada
 * yalnızca gösterilir.
 */
@RestController
@RequestMapping("/api/settings")
public class SettingsController {

    private final LlmSettingsService llm;
    private final RyuProperties ryu;
    private final boolean separationOfDuties;
    private final AuditTrail audit;

    public SettingsController(LlmSettingsService llm, RyuProperties ryu,
                              com.intentacl.workflow.IntentWorkflowService workflow, AuditTrail audit) {
        this.llm = llm;
        this.ryu = ryu;
        this.separationOfDuties = workflow.separationOfDuties();
        this.audit = audit;
    }

    /** Model ayarları. {@code at} ve {@code actor} ayarlar dosyadan geliyorsa boştur. */
    public record LlmView(String provider, String baseUrl, String model, double temperature, int maxRetries,
                          int timeoutSeconds, String promptVersion, long version, Instant at, String actor) {

        static LlmView of(LlmSettingsService.State s) {
            LlmProperties p = s.properties();
            LlmSettingsVersion v = s.version();
            boolean file = v.id() == 0;
            return new LlmView(p.provider(), redact(p.baseUrl()), p.model(), p.temperature(), p.maxRetries(),
                    (int) p.timeout().toSeconds(), PromptTemplate.VERSION, v.id(), file ? null : v.at(),
                    file ? null : v.actor());
        }
    }

    public record RyuView(String baseUrl, String switchId, long timeoutSeconds) {
    }

    public record SettingsView(LlmView llm, RyuView ryu, boolean separationOfDuties) {
    }

    public record LlmUpdateRequest(Long baseVersion, String model, Double temperature, Integer maxRetries,
                                   Integer timeoutSeconds) {
    }

    public record ModelsView(String provider, List<String> models) {
    }

    @GetMapping
    public SettingsView settings() {
        return new SettingsView(LlmView.of(llm.state()),
                new RyuView(redact(ryu.baseUrl()), ryu.switchId(), ryu.timeout().toSeconds()), separationOfDuties);
    }

    @GetMapping("/llm/models")
    public ModelsView models() {
        return new ModelsView(llm.state().properties().provider(), llm.availableModels());
    }

    @PutMapping("/llm")
    public LlmView update(@RequestBody LlmUpdateRequest r, Principal admin, HttpServletRequest http) {
        if (r.baseVersion() == null || r.model() == null || r.temperature() == null || r.maxRetries() == null
                || r.timeoutSeconds() == null) {
            throw new LlmSettingsException.Invalid(
                    "\"baseVersion\", \"model\", \"temperature\", \"maxRetries\" ve \"timeoutSeconds\" alanları gerekli");
        }
        LlmSettingsService.Change change = llm.update(r.model(), r.temperature(), r.maxRetries(),
                r.timeoutSeconds(), r.baseVersion(), admin.getName());
        audit.record(admin.getName(), http.getRemoteAddr(), AuditEventType.AYARLAR_DEGISTI,
                "model ayarları sürüm #" + change.state().version().id(), change.summary());
        return LlmView.of(change.state());
    }

    /**
     * Adresi gösterilebilir yapar: içinde kullanıcı adı/parola ({@code http://kullanici:parola@host}) ya da
     * sorgu dizgesi ({@code ?key=...}) varsa bunlar gizlenir; adres okunamıyorsa hiç gösterilmez.
     */
    static String redact(String url) {
        try {
            java.net.URI u = new java.net.URI(url);
            if (u.getHost() == null) {
                return "(gösterilemiyor)";
            }
            String user = u.getRawUserInfo() == null ? "" : "***@";
            String port = u.getPort() < 0 ? "" : ":" + u.getPort();
            String path = u.getRawPath() == null ? "" : u.getRawPath();
            String query = u.getRawQuery() == null ? "" : "?***";
            return u.getScheme() + "://" + user + u.getHost() + port + path + query;
        } catch (java.net.URISyntaxException e) {
            return "(gösterilemiyor)";
        }
    }

    /** Model listesi alınamadı: sağlayıcıya ulaşılamıyor ya da liste vermiyor. */
    @org.springframework.web.bind.annotation.ExceptionHandler(LlmException.class)
    ProblemDetail providerError(LlmException e) {
        return ApiExceptionHandler.problem(HttpStatus.BAD_GATEWAY, "Model listesi alınamadı", e.getMessage());
    }
}
