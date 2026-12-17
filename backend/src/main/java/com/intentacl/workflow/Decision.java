package com.intentacl.workflow;

import java.time.Instant;
import java.util.Objects;

/**
 * Uzmanın kararı: onay, ret ya da düzeltme isteği. Karar veren, oturum açmış kullanıcıdır (YB-03).
 *
 * @param note onayda isteğe bağlı not, retde zorunlu gerekçe
 */
public record Decision(boolean approved, String actor, String note, Instant at) {

    public Decision {
        Objects.requireNonNull(actor, "actor");
        Objects.requireNonNull(at, "at");
        note = note == null ? "" : note;
    }
}
