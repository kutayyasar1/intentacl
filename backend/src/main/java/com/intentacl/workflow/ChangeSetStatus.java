package com.intentacl.workflow;

/**
 * Değişiklik kümesinin durumu (YB-04 durum makinesi).
 *
 * <pre>
 *                 ┌─ NEEDS_CLARIFICATION   (model soru sordu ya da ad envanterde yok)
 *                 ├─ TRANSLATION_FAILED    (yeniden denemelerden sonra da geçerli çıktı yok)
 *  niyet ─ çeviri ┼─ BLOCKED ──────────────────────────────┐ (engelleyici çakışma, SRS FR-22)
 *                 └─ PENDING_APPROVAL ─┬─ reddet ─────────┴→ REJECTED
 *                                      └─ onayla ─┬─ APPLIED
 *                                                 ├─ APPLY_FAILED (değişiklikler geri alındı)
 *                                                 ├─ BLOCKED      (ağ değişti, artık engelleyici çakışma var)
 *                                                 └─ OUTDATED     (silinecek kural ağda artık yok)
 * </pre>
 *
 * Onay anında ağ yeniden okunur ve çakışma denetimi yeniden yapılır: kümenin hazırlanmasıyla onay
 * arasında ağ değişmiş olabilir.
 */
public enum ChangeSetStatus {
    NEEDS_CLARIFICATION(true),
    TRANSLATION_FAILED(true),
    BLOCKED(false),
    PENDING_APPROVAL(false),
    REJECTED(true),
    APPLIED(true),
    APPLY_FAILED(true),
    OUTDATED(true);

    private final boolean terminal;

    ChangeSetStatus(boolean terminal) {
        this.terminal = terminal;
    }

    /** Bu durumdan başka bir duruma geçilemez. */
    public boolean isTerminal() {
        return terminal;
    }

    /** Uzman kararı (onay ya da ret) bekleniyor mu. */
    public boolean canBeApproved() {
        return this == PENDING_APPROVAL;
    }

    public boolean canBeRejected() {
        return this == PENDING_APPROVAL || this == BLOCKED;
    }
}
