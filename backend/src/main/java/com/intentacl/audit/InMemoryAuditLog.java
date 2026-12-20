package com.intentacl.audit;

import java.util.ArrayList;
import java.util.List;

/** Bellekte tutulan denetim kaydı ({@code intentacl.store=memory}); uygulama kapanınca kaybolur. */
public final class InMemoryAuditLog implements AuditLog {

    private final List<AuditEvent> events = new ArrayList<>();

    @Override
    public synchronized AuditEvent append(AuditEvent event) {
        if (event.id() != 0) {
            throw new IllegalArgumentException("Kaydedilmiş olay yeniden eklenemez: #" + event.id());
        }
        AuditEvent saved = event.withId(events.size() + 1L);
        events.add(saved);
        return saved;
    }

    @Override
    public synchronized List<AuditEvent> find(AuditQuery query) {
        List<AuditEvent> result = new ArrayList<>();
        for (int i = events.size() - 1; i >= 0 && result.size() < query.limit(); i--) {
            if (query.matches(events.get(i))) {
                result.add(events.get(i));
            }
        }
        return result;
    }
}
