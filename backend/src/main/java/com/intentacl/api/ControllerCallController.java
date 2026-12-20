package com.intentacl.api;

import com.intentacl.adapter.ControllerCallStore;
import com.intentacl.workflow.IntentWorkflowService;
import java.time.Instant;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Denetleyici çağrı kaydı (SRS FR-41, {@code uygulama_kaydi}).
 *
 * <pre>
 * GET /api/change-sets/{id}/controller-calls[?before=&amp;limit=]   bir kümenin onayında yapılan çağrılar
 * GET /api/controller-calls[?before=&amp;limit=]                    bütün çağrılar
 * </pre>
 * İkisi de en yeni önce, sayfalı ({@code next} bir sonraki sayfanın {@code before} değeri) ve yalnızca Ağ Uzmanı
 * ile Yönetici içindir: yanıtlarda denetleyicinin ham hata iletileri bulunabilir.
 * <pre>
 * </pre>
 */
@RestController
public class ControllerCallController {

    static final int DEFAULT_LIMIT = 100;
    static final int MAX_LIMIT = 500;
    /** Yanıtta gösterilen gövde uzunluğu; tamamı veritabanında. */
    static final int MAX_BODY_IN_VIEW = 1000;

    private final ControllerCallStore store;
    private final IntentWorkflowService workflow;

    public ControllerCallController(ControllerCallStore store, IntentWorkflowService workflow) {
        this.store = store;
        this.workflow = workflow;
    }

    public record CallView(long id, Long changeSetId, Instant at, String controller, String switchId, String method,
                           String path, int httpStatus, boolean success, String detail, long durationMillis,
                           String request, String response) {

        static CallView of(ControllerCallStore.StoredCall s) {
            var c = s.call();
            return new CallView(s.id(), s.changeSetId(), c.at(), c.controller(), c.switchId(), c.method(), c.path(),
                    c.httpStatus(), c.success(), c.detail(), c.durationMillis(), cut(c.requestBody()),
                    cut(c.responseBody()));
        }

        private static String cut(String body) {
            return body.length() <= MAX_BODY_IN_VIEW ? body : body.substring(0, MAX_BODY_IN_VIEW) + "…";
        }
    }

    public record CallPage(List<CallView> calls, Long next) {
    }

    @GetMapping("/api/change-sets/{id}/controller-calls")
    public CallPage forChangeSet(@PathVariable long id, @RequestParam(required = false) Long before,
                                 @RequestParam(defaultValue = "" + MAX_LIMIT) int limit) {
        workflow.get(id); // yoksa 404
        return page(id, before, limit);
    }

    @GetMapping("/api/controller-calls")
    public CallPage recent(@RequestParam(required = false) Long before,
                           @RequestParam(defaultValue = "" + DEFAULT_LIMIT) int limit) {
        return page(null, before, limit);
    }

    /** Bir fazlası okunur: sonraki sayfa yalnızca gerçekten varsa bildirilir. */
    private CallPage page(Long changeSetId, Long before, int limit) {
        int n = Math.max(1, Math.min(limit, MAX_LIMIT));
        List<CallView> calls = store.find(changeSetId, before, n + 1).stream().map(CallView::of).toList();
        if (calls.size() <= n) {
            return new CallPage(calls, null);
        }
        List<CallView> shown = calls.subList(0, n);
        return new CallPage(List.copyOf(shown), shown.get(n - 1).id());
    }
}
