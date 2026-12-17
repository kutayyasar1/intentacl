package com.intentacl.workflow;

import java.time.Instant;
import java.util.Objects;

/**
 * Bir değişiklik kümesinin durum geçmişindeki tek bir satır (denetim izi). Depo, küme ilk kez
 * kaydedildiğinde ve durumu her değiştiğinde bir satır ekler; satırlar değiştirilmez ve silinmez.
 *
 * @param actor geçişe yol açan kişi: niyeti giren ya da karar veren; sistemin kendi geçişlerinde
 *              (ör. açılışta yarıda kalan kümenin kapatılması) {@link #SYSTEM}
 */
public record StatusEvent(ChangeSetStatus status, String detail, String actor, Instant at) {

    public static final String SYSTEM = "sistem";

    public StatusEvent {
        Objects.requireNonNull(status, "status");
        Objects.requireNonNull(detail, "detail");
        Objects.requireNonNull(actor, "actor");
        Objects.requireNonNull(at, "at");
    }

    /** Kümenin şu anki durumunu anlatan satır. */
    public static StatusEvent of(ChangeSet cs) {
        String actor;
        if (cs.status() == ChangeSetStatus.APPLY_FAILED && cs.detail().startsWith(IntentWorkflowService.INTERRUPTED_DETAIL)) {
            actor = SYSTEM;
        } else if (cs.decision() != null) {
            actor = cs.decision().actor();
        } else {
            actor = cs.submittedBy();
        }
        return new StatusEvent(cs.status(), cs.detail(), actor, cs.updatedAt());
    }
}
