package com.intentacl.workflow;

/**
 * Değişiklik kümesinin durumu (YB-04 durum makinesi).
 *
 * <pre>
 *                 ┌─ NEEDS_CLARIFICATION   (model soru sordu ya da ad envanterde yok)
 *                 ├─ TRANSLATION_FAILED    (yeniden denemelerden sonra da geçerli çıktı yok)
 *  niyet ─ çeviri ┼─ BLOCKED ──────────────────────────────┐ (engelleyici çakışma, SRS FR-22)
 *                 └─ PENDING_APPROVAL ─┬─ reddet ─────────┴→ REJECTED
 *                                      ├─ düzeltme iste ──┴→ REVISED  (gerekçeyle yeniden çevrildi; yeni küme)
 *                                      └─ onayla ─┬─ APPLYING ─┬─ APPLIED
 *                                                 │            └─ APPLY_FAILED (değişiklikler geri alındı
 *                                                 │                             ya da uygulama yarıda kesildi)
 *                                                 ├─ BLOCKED      (ağ değişti, artık engelleyici çakışma var)
 *                                                 └─ OUTDATED     (silinecek kural ağda artık yok)
 * </pre>
 *
 * {@link #APPLYING} ağa yazmaya başlamadan önce kaydedilir. Uygulama bu durumdayken kapanırsa açılışta
 * küme {@link #APPLY_FAILED} yapılır ve ağın elle denetlenmesi istenir: hangi adımların yapıldığı
 * bilinemez.
 *
 * Onay anında ağ yeniden okunur ve çakışma denetimi yeniden yapılır: kümenin hazırlanmasıyla onay
 * arasında ağ değişmiş olabilir.
 */
public enum ChangeSetStatus {
    NEEDS_CLARIFICATION(true),
    TRANSLATION_FAILED(true),
    BLOCKED(false),
    PENDING_APPROVAL(false),
    APPLYING(false),
    REJECTED(true),
    /** Uzman gerekçe yazıp düzeltme istedi; niyet yeniden çevrildi ve yeni bir küme üretildi (SRS FR-30). */
    REVISED(true),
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

    /** Uzman düzeltme isteyebilir mi: reddedilebilen her küme için. */
    public boolean canBeRevised() {
        return canBeRejected();
    }
}
