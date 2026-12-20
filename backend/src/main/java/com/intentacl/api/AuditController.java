package com.intentacl.api;

import com.intentacl.audit.AuditEvent;
import com.intentacl.audit.AuditEventType;
import com.intentacl.audit.AuditQuery;
import com.intentacl.audit.AuditTrail;
import com.intentacl.workflow.WorkflowException;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Denetim kaydı (YB-15, UI-09); yalnızca Yönetici ({@code SecurityConfig}).
 *
 * <pre>
 * GET /api/audit[?type=...&amp;actor=...&amp;before=...&amp;limit=...]   kayıtlar, en yeni önce
 * GET /api/audit/types                                        olay türleri ve Türkçe adları
 * </pre>
 * Sayfalama: yanıttaki {@code next} bir sonraki (daha eski) sayfanın {@code before} değeridir;
 * {@code null} ise daha eski kayıt yoktur.
 */
@RestController
@RequestMapping("/api/audit")
public class AuditController {

    static final int DEFAULT_LIMIT = 100;
    static final int MAX_LIMIT = 500;

    private final AuditTrail audit;

    public AuditController(AuditTrail audit) {
        this.audit = audit;
    }

    /** Bir kayıt satırı. */
    public record AuditEventView(long id, Instant at, String actor, String address, String type, String typeLabel,
                                 String target, String detail) {
        static AuditEventView of(AuditEvent e) {
            return new AuditEventView(e.id(), e.at(), e.actor(), e.address(), e.type().name(), e.type().label(),
                    e.target(), e.detail());
        }
    }

    /** Bir sayfa kayıt; {@code next} daha eski kayıtların {@code before} değeri. */
    public record AuditPage(List<AuditEventView> events, Long next) {
    }

    /** Olay türü ve Türkçe adı. */
    public record TypeView(String name, String label) {
    }

    @GetMapping
    public AuditPage list(@RequestParam(required = false) String type, @RequestParam(required = false) String actor,
                          @RequestParam(required = false) Long before, @RequestParam(required = false) Integer limit) {
        int n = limit == null ? DEFAULT_LIMIT : limit;
        if (n < 1 || n > MAX_LIMIT) {
            throw new WorkflowException.InvalidInput("limit 1 ile " + MAX_LIMIT + " arasında olmalı");
        }
        String who = actor == null || actor.isBlank() ? null : actor.strip();
        // Bir fazlası okunur: daha eski kayıt olup olmadığı böyle anlaşılır
        List<AuditEvent> found = audit.find(new AuditQuery(parseType(type), who, before, n + 1));
        boolean more = found.size() > n;
        List<AuditEvent> page = more ? found.subList(0, n) : found;
        Long next = more ? page.get(page.size() - 1).id() : null;
        return new AuditPage(page.stream().map(AuditEventView::of).toList(), next);
    }

    @GetMapping("/types")
    public List<TypeView> types() {
        return Arrays.stream(AuditEventType.values()).map(t -> new TypeView(t.name(), t.label())).toList();
    }

    private static AuditEventType parseType(String text) {
        if (text == null || text.isBlank()) {
            return null;
        }
        try {
            return AuditEventType.valueOf(text.strip().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new WorkflowException.InvalidInput("Geçersiz olay türü: \"" + text + "\". Geçerli değerler: "
                    + Arrays.toString(AuditEventType.values()));
        }
    }
}
