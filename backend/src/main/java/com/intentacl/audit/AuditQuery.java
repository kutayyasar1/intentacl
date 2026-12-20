package com.intentacl.audit;

/**
 * Denetim kaydı sorgusu. Sonuç en yeni önce sıralanır.
 *
 * @param type     yalnızca bu tür; {@code null} ise hepsi
 * @param actor    yalnızca bu kullanıcının işlemleri (tam eşleşme); {@code null} ise hepsi
 * @param beforeId yalnızca bu numaradan küçük kayıtlar (sayfalama); {@code null} ise en yeniden başlar
 * @param limit    en fazla kaç kayıt (1–{@value #MAX_LIMIT})
 */
public record AuditQuery(AuditEventType type, String actor, Long beforeId, int limit) {

    public static final int MAX_LIMIT = 1000;

    public AuditQuery {
        if (limit < 1 || limit > MAX_LIMIT) {
            throw new IllegalArgumentException("limit 1 ile " + MAX_LIMIT + " arasında olmalı: " + limit);
        }
    }

    boolean matches(AuditEvent e) {
        return (type == null || e.type() == type) && (actor == null || e.actor().equals(actor))
                && (beforeId == null || e.id() < beforeId);
    }
}
