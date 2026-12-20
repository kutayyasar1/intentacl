package com.intentacl.api;

import com.intentacl.api.ApiViews.InventoryObjectView;
import com.intentacl.audit.AuditEventType;
import com.intentacl.audit.AuditTrail;
import com.intentacl.context.InventoryException;
import com.intentacl.context.InventoryObject;
import com.intentacl.context.InventoryObjectType;
import com.intentacl.context.InventoryService;
import com.intentacl.context.InventoryVersion;
import com.intentacl.workflow.IntentWorkflowService;
import jakarta.servlet.http.HttpServletRequest;
import java.security.Principal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Envanterin görüntülenmesi ve düzenlenmesi (YB-05, UI-08).
 *
 * <pre>
 * GET /api/network/inventory/state  geçerli envanter ve sürümü (bütün roller)
 * PUT /api/network/inventory        envanteri değiştir: {"baseVersion": n, "objects": [...]} (yalnızca Yönetici)
 * </pre>
 * Değişiklik yeni bir sürüm olarak eklenir; {@code baseVersion} geçerli sürüm değilse 409 döner (başka bir
 * yönetici araya girmiştir). Korunan akışların kullandığı bir ad silinemez (400).
 */
@RestController
@RequestMapping("/api/network/inventory")
public class InventoryController {

    /** Değerin ve açıklamanın en fazla uzunluğu; açıklamalar modele verilen bağlama girer. */
    static final int MAX_VALUE = 64;
    static final int MAX_DESCRIPTION = 200;

    private final InventoryService inventory;
    private final IntentWorkflowService workflow;
    private final AuditTrail audit;

    public InventoryController(InventoryService inventory, IntentWorkflowService workflow, AuditTrail audit) {
        this.inventory = inventory;
        this.workflow = workflow;
        this.audit = audit;
    }

    /** Envanterin bir sürümü. {@code at} ve {@code actor} sürüm dosyadan geliyorsa boştur. */
    public record InventoryStateView(long version, Instant at, String actor, String summary,
                                     List<InventoryObjectView> objects) {

        static InventoryStateView of(InventoryService.State s) {
            InventoryVersion v = s.version();
            boolean file = v.id() == 0;
            return new InventoryStateView(v.id(), file ? null : v.at(), file ? null : v.actor(), v.summary(),
                    s.context().inventory().objects().stream().map(InventoryObjectView::of).toList());
        }
    }

    public record InventoryUpdateRequest(Long baseVersion, List<InventoryObjectView> objects) {
    }

    @GetMapping("/state")
    public InventoryStateView state() {
        return InventoryStateView.of(inventory.state());
    }

    @PutMapping
    public InventoryStateView update(@RequestBody InventoryUpdateRequest request, Principal admin,
                                     HttpServletRequest http) {
        if (request.baseVersion() == null || request.objects() == null) {
            throw new InventoryException.Invalid("\"baseVersion\" ve \"objects\" alanları gerekli");
        }
        List<InventoryObject> objects = objects(request.objects());
        // Onaylarla aynı kilit: bir onay sürerken korunan akışlar değişmez; ağdaki kurallar da denetlenir
        InventoryService.State saved = workflow.exclusively(() -> inventory.update(objects, request.baseVersion(),
                admin.getName(), workflow::checkProtectedFlows));
        audit.record(admin.getName(), http.getRemoteAddr(), AuditEventType.ENVANTER_DEGISTI,
                "envanter sürümü #" + saved.version().id(), saved.version().summary());
        return InventoryStateView.of(saved);
    }

    /** Satırları nesnelere çevirir; hatalı satırın sırasını ve adını söyler. */
    static List<InventoryObject> objects(List<InventoryObjectView> rows) {
        List<InventoryObject> out = new ArrayList<>();
        for (int i = 0; i < rows.size(); i++) {
            InventoryObjectView r = rows.get(i);
            String where = (i + 1) + ". satır";
            if (r == null) {
                throw new InventoryException.Invalid(where + " boş");
            }
            String name = r.name() == null ? "" : r.name().strip();
            if (!name.isEmpty()) {
                where += " (" + name + ")";
            }
            String value = r.value() == null ? "" : r.value().strip();
            String description = r.description() == null ? "" : r.description().strip();
            if (value.length() > MAX_VALUE || description.length() > MAX_DESCRIPTION) {
                throw new InventoryException.Invalid(where + ": değer en fazla " + MAX_VALUE + ", açıklama en fazla "
                        + MAX_DESCRIPTION + " karakter olabilir");
            }
            if (description.chars().anyMatch(Character::isISOControl)) {
                throw new InventoryException.Invalid(where + ": açıklama tek satır olmalı (satır sonu ya da denetim "
                        + "karakteri içeremez)");
            }
            try {
                out.add(new InventoryObject(name, InventoryObjectType.fromValue(r.type() == null ? "" : r.type().strip()),
                        value, description));
            } catch (IllegalArgumentException e) {
                throw new InventoryException.Invalid(where + ": " + e.getMessage());
            }
        }
        return out;
    }
}
