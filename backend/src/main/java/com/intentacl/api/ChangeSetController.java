package com.intentacl.api;

import com.intentacl.adapter.ControllerException;
import com.intentacl.api.ApiRequests.DecisionRequest;
import com.intentacl.api.ApiRequests.IntentRequest;
import com.intentacl.api.ApiRequests.RemovalRequest;
import com.intentacl.api.ApiViews.ChangeSetView;
import com.intentacl.api.ApiViews.StatusEventView;
import com.intentacl.audit.AuditEventType;
import com.intentacl.audit.AuditTrail;
import com.intentacl.verification.VerificationService;
import com.intentacl.workflow.ChangeSetStatus;
import com.intentacl.workflow.IntentWorkflowService;
import com.intentacl.workflow.WorkflowException;
import jakarta.servlet.http.HttpServletRequest;
import java.net.URI;
import java.security.Principal;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Niyet girişi ve değişiklik kümeleri (YB-02).
 *
 * <pre>
 * POST /api/intents                      niyeti çevir, değişiklik kümesi üret (201)
 * GET  /api/change-sets[?status=...]     kümeler, en yeni önce
 * GET  /api/change-sets/{id}             tek küme
 * GET  /api/change-sets/{id}/history     durum geçmişi (denetim izi), en eski önce
 * POST /api/change-sets/{id}/approve     onayla ve ağa uygula; uygulandıysa ağda doğrula (YB-13)
 * POST /api/change-sets/{id}/revert      uygulanmış kümenin tersini yapan yeni küme (SRS FR-39)
 * POST /api/change-sets/removal           ağdaki bir kuralı kaldıran LLM'siz küme ({"controllerId","reason"})
 * POST /api/change-sets/{id}/reject      gerekçeyle reddet
 * POST /api/change-sets/{id}/revise      gerekçeyle düzeltme iste: niyet yeniden çevrilir, yeni küme (201)
 * </pre>
 * Niyeti giren ve karar veren, oturum açmış kullanıcıdır. Rol denetimi {@code SecurityConfig}'tedir:
 * niyeti Talep Eden, kararları Ağ Uzmanı verir.
 */
@RestController
@RequestMapping("/api")
public class ChangeSetController {

    private static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger(ChangeSetController.class);

    private final IntentWorkflowService workflow;
    private final AuditTrail audit;

    private final VerificationService verification;

    /** Testler için: denetim kaydı tutulmaz, ağ doğrulaması kapalıdır. */
    ChangeSetController(IntentWorkflowService workflow) {
        this(workflow, AuditTrail.discarding(), new VerificationService(workflow, null,
                new com.intentacl.verification.InMemoryVerificationStore(), java.time.Clock.systemUTC()));
    }

    @Autowired
    public ChangeSetController(IntentWorkflowService workflow, AuditTrail audit, VerificationService verification) {
        this.workflow = workflow;
        this.audit = audit;
        this.verification = verification;
    }

    @PostMapping("/intents")
    public ResponseEntity<ChangeSetView> submit(@RequestBody IntentRequest request, Principal user,
                                                HttpServletRequest http) {
        ChangeSetView view = ChangeSetView.of(workflow.submit(request.text(), user.getName()));
        audit.record(user.getName(), http.getRemoteAddr(), AuditEventType.NIYET_GIRILDI, "küme #" + view.id(),
                "sonuç: " + view.status());
        return ResponseEntity.created(URI.create("/api/change-sets/" + view.id())).body(view);
    }

    @GetMapping("/change-sets")
    public List<ChangeSetView> list(@RequestParam(required = false) String status) {
        return workflow.list(parseStatus(status)).stream().map(ChangeSetView::of).toList();
    }

    @GetMapping("/change-sets/{id}")
    public ChangeSetView get(@PathVariable long id) {
        return ChangeSetView.of(workflow.get(id));
    }

    @GetMapping("/change-sets/{id}/history")
    public List<StatusEventView> history(@PathVariable long id) {
        return workflow.history(id).stream().map(StatusEventView::of).toList();
    }

    @PostMapping("/change-sets/{id}/approve")
    public ChangeSetView approve(@PathVariable long id, @RequestBody(required = false) DecisionRequest request,
                                 Principal user, HttpServletRequest http) {
        String note = request == null ? null : request.note();
        ChangeSetView view;
        try {
            view = ChangeSetView.of(workflow.approve(id, user.getName(), note));
        } catch (WorkflowException | ControllerException e) {
            throw e; // onay yapılmadı, ağa hiçbir şey yazılmadı
        } catch (RuntimeException e) {
            // Ör. küme ağa uygulandı ama sonucu kaydedilemedi: onay gerçekten verildi, kayda geçmeli
            audit.record(user.getName(), http.getRemoteAddr(), AuditEventType.KUME_ONAYLANDI, "küme #" + id,
                    "sonuç bilinmiyor: onay sırasında beklenmeyen hata (" + e.getClass().getSimpleName()
                            + "); küme ağa uygulanmış olabilir");
            throw e;
        }
        audit.record(user.getName(), http.getRemoteAddr(), AuditEventType.KUME_ONAYLANDI, "küme #" + id,
                "sonuç: " + view.status());
        if (ChangeSetStatus.APPLIED.name().equals(view.status()) && verification.enabled()) {
            verifyAfterApply(id, user.getName(), http.getRemoteAddr());
        }
        return view;
    }

    /**
     * Uygulanan küme hemen doğrulanır (SRS FR-37). Doğrulama yapılamazsa onay geri alınmaz: küme ağa uygulanmıştır;
     * hata günlüğe ve denetim kaydına yazılır, uzman küme ekranından yeniden doğrulayabilir.
     */
    private void verifyAfterApply(long id, String user, String address) {
        try {
            audit.record(user, address, AuditEventType.DOGRULAMA_YAPILDI, "küme #" + id,
                    VerificationController.VerificationView.summary(verification.verify(id)));
        } catch (RuntimeException e) {
            LOG.warn("Küme #{} uygulandı ama doğrulanamadı: {}", id, e.getMessage());
            audit.record(user, address, AuditEventType.DOGRULAMA_YAPILDI, "küme #" + id,
                    "doğrulama yapılamadı: " + e.getMessage());
        }
    }

    @PostMapping("/change-sets/{id}/revert")
    public ResponseEntity<ChangeSetView> revert(@PathVariable long id, Principal user, HttpServletRequest http) {
        ChangeSetView view = ChangeSetView.of(workflow.revert(id, user.getName()));
        audit.record(user.getName(), http.getRemoteAddr(), AuditEventType.GERI_ALMA_ISTENDI,
                "küme #" + id + " → #" + view.id(), "ters küme: " + view.status());
        return ResponseEntity.created(URI.create("/api/change-sets/" + view.id())).body(view);
    }

    @PostMapping("/change-sets/removal")
    public ResponseEntity<ChangeSetView> requestRemoval(@RequestBody RemovalRequest request, Principal user,
                                                        HttpServletRequest http) {
        ChangeSetView view = ChangeSetView.of(workflow.requestRemoval(request == null ? null : request.controllerId(),
                user.getName(), request == null ? null : request.reason()));
        audit.record(user.getName(), http.getRemoteAddr(), AuditEventType.KALDIRMA_ISTENDI, "küme #" + view.id(),
                "kural " + request.controllerId() + "; sonuç: " + view.status());
        return ResponseEntity.created(URI.create("/api/change-sets/" + view.id())).body(view);
    }

    @PostMapping("/change-sets/{id}/reject")
    public ChangeSetView reject(@PathVariable long id, @RequestBody DecisionRequest request, Principal user,
                                HttpServletRequest http) {
        ChangeSetView view = ChangeSetView.of(workflow.reject(id, user.getName(), request.note()));
        audit.record(user.getName(), http.getRemoteAddr(), AuditEventType.KUME_REDDEDILDI, "küme #" + id,
                "sonuç: " + view.status());
        return view;
    }

    @PostMapping("/change-sets/{id}/revise")
    public ResponseEntity<ChangeSetView> revise(@PathVariable long id, @RequestBody DecisionRequest request,
                                                Principal user, HttpServletRequest http) {
        ChangeSetView view = ChangeSetView.of(workflow.revise(id, user.getName(), request.note()));
        audit.record(user.getName(), http.getRemoteAddr(), AuditEventType.DUZELTME_ISTENDI,
                "küme #" + id + " → #" + view.id(), "yeni küme: " + view.status());
        return ResponseEntity.created(URI.create("/api/change-sets/" + view.id())).body(view);
    }

    private static ChangeSetStatus parseStatus(String text) {
        if (text == null || text.isBlank()) {
            return null;
        }
        try {
            return ChangeSetStatus.valueOf(text.strip().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new WorkflowException.InvalidInput("Geçersiz durum: \"" + text + "\". Geçerli değerler: "
                    + Arrays.toString(ChangeSetStatus.values()));
        }
    }
}
