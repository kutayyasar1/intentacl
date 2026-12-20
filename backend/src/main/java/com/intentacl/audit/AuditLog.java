package com.intentacl.audit;

import java.util.List;

/** Denetim kaydının deposu. Yalnızca eklenebilir: kayıt değiştirilemez ve silinemez. */
public interface AuditLog {

    /** Olayı ekler ve numarasını vererek döndürür; olayın numarası 0 olmalıdır. */
    AuditEvent append(AuditEvent event);

    /** Sorguya uyan kayıtlar, en yeni önce. */
    List<AuditEvent> find(AuditQuery query);
}
