package com.intentacl.audit;

import java.time.Instant;
import java.util.Objects;

/**
 * Denetim kaydındaki bir satır.
 *
 * @param id      kayıt numarası; kaydedilmemiş olayda 0
 * @param at      olayın anı (UTC)
 * @param actor   işlemi yapan kullanıcı; başarısız oturum açmada denenen ad, sistemin kendisi için
 *                {@value AuditTrail#SYSTEM}
 * @param address isteğin geldiği adres; bilinmiyorsa boş
 * @param type    olay türü
 * @param target  işlemin nesnesi (ör. "kullanıcı ayse", "küme #3"); yoksa boş
 * @param detail  ayrıntı; yoksa boş
 */
public record AuditEvent(long id, Instant at, String actor, String address, AuditEventType type, String target,
                         String detail) {

    public AuditEvent {
        Objects.requireNonNull(at, "at");
        Objects.requireNonNull(actor, "actor");
        Objects.requireNonNull(address, "address");
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(target, "target");
        Objects.requireNonNull(detail, "detail");
        if (actor.isEmpty()) {
            throw new IllegalArgumentException("İşlemi yapan boş olamaz");
        }
    }

    AuditEvent withId(long newId) {
        return new AuditEvent(newId, at, actor, address, type, target, detail);
    }
}
