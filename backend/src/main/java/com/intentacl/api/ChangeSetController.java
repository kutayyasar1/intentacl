package com.intentacl.api;

import com.intentacl.api.ApiRequests.DecisionRequest;
import com.intentacl.api.ApiRequests.IntentRequest;
import com.intentacl.api.ApiViews.ChangeSetView;
import com.intentacl.api.ApiViews.StatusEventView;
import com.intentacl.workflow.ChangeSetStatus;
import com.intentacl.workflow.IntentWorkflowService;
import com.intentacl.workflow.WorkflowException;
import java.net.URI;
import java.security.Principal;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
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
 * POST /api/change-sets/{id}/approve     onayla ve ağa uygula
 * POST /api/change-sets/{id}/reject      gerekçeyle reddet
 * POST /api/change-sets/{id}/revise      gerekçeyle düzeltme iste: niyet yeniden çevrilir, yeni küme (201)
 * </pre>
 * Niyeti giren ve karar veren, oturum açmış kullanıcıdır. Rol denetimi {@code SecurityConfig}'tedir:
 * niyeti Talep Eden, kararları Ağ Uzmanı verir.
 */
@RestController
@RequestMapping("/api")
public class ChangeSetController {

    private final IntentWorkflowService workflow;

    public ChangeSetController(IntentWorkflowService workflow) {
        this.workflow = workflow;
    }

    @PostMapping("/intents")
    public ResponseEntity<ChangeSetView> submit(@RequestBody IntentRequest request, Principal user) {
        ChangeSetView view = ChangeSetView.of(workflow.submit(request.text(), user.getName()));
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
                                 Principal user) {
        return ChangeSetView.of(workflow.approve(id, user.getName(), request == null ? null : request.note()));
    }

    @PostMapping("/change-sets/{id}/reject")
    public ChangeSetView reject(@PathVariable long id, @RequestBody DecisionRequest request, Principal user) {
        return ChangeSetView.of(workflow.reject(id, user.getName(), request.note()));
    }

    @PostMapping("/change-sets/{id}/revise")
    public ResponseEntity<ChangeSetView> revise(@PathVariable long id, @RequestBody DecisionRequest request,
                                                Principal user) {
        ChangeSetView view = ChangeSetView.of(workflow.revise(id, user.getName(), request.note()));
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
