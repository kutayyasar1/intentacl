package com.intentacl.workflow;

import com.intentacl.conflict.ConflictReport;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Bir niyetten üretilen değişiklik kümesi (SDD TK-08). Değişmezdir; her durum geçişi yeni bir örnek
 * üretir ve depoya yeniden yazılır.
 *
 * @param id          depo tarafından verilen sıra numarası
 * @param intent      kullanıcının yazdığı niyet cümlesi
 * @param submittedBy niyeti giren kişi
 * @param changes     uygulanacak değişiklikler; çeviri başarısızsa boş
 * @param conflicts   son çakışma denetiminin raporu; çeviri başarısızsa boş
 * @param decision    uzman kararı; karar verilmemişse {@code null}
 * @param applyLog    ağa uygulama ve geri alma adımlarının kaydı
 * @param detail      durumun insan tarafından okunabilir açıklaması
 * @param revisionOf  uzman düzeltme istediği için bu küme başka bir kümeden yeniden üretildiyse o kümenin
 *                    numarası (SRS FR-30); değilse {@code null}
 * @param revisedAs   uzman bu küme için düzeltme istediyse yeniden üretilen kümenin numarası; değilse
 *                    {@code null}
 * @param revertOf    bu küme uygulanmış bir kümeyi geri almak için üretildiyse o kümenin numarası (SRS FR-39);
 *                    değilse {@code null}. Onayda silinecek kuralların hâlâ o kümenin olduğu yeniden denetlenir
 */
public record ChangeSet(long id, String intent, String submittedBy, Instant createdAt, Instant updatedAt,
                        ChangeSetStatus status, String detail, TranslationSummary translation,
                        List<PlannedChange> changes, ConflictReport conflicts, Decision decision,
                        List<String> applyLog, Long revisionOf, Long revisedAs, Long revertOf) {

    public ChangeSet {
        Objects.requireNonNull(intent, "intent");
        Objects.requireNonNull(submittedBy, "submittedBy");
        Objects.requireNonNull(createdAt, "createdAt");
        Objects.requireNonNull(updatedAt, "updatedAt");
        Objects.requireNonNull(status, "status");
        Objects.requireNonNull(detail, "detail");
        Objects.requireNonNull(translation, "translation");
        Objects.requireNonNull(conflicts, "conflicts");
        changes = List.copyOf(changes);
        applyLog = List.copyOf(applyLog);
    }

    /** Düzeltmeyle bağı olmayan küme. */
    public ChangeSet(long id, String intent, String submittedBy, Instant createdAt, Instant updatedAt,
                     ChangeSetStatus status, String detail, TranslationSummary translation,
                     List<PlannedChange> changes, ConflictReport conflicts, Decision decision,
                     List<String> applyLog) {
        this(id, intent, submittedBy, createdAt, updatedAt, status, detail, translation, changes, conflicts,
                decision, applyLog, null, null, null);
    }

    /** Geri alma kümesi olmayan küme. */
    public ChangeSet(long id, String intent, String submittedBy, Instant createdAt, Instant updatedAt,
                     ChangeSetStatus status, String detail, TranslationSummary translation,
                     List<PlannedChange> changes, ConflictReport conflicts, Decision decision,
                     List<String> applyLog, Long revisionOf, Long revisedAs) {
        this(id, intent, submittedBy, createdAt, updatedAt, status, detail, translation, changes, conflicts,
                decision, applyLog, revisionOf, revisedAs, null);
    }

    /** Depo, yeni kümeye kimlik verirken kullanır. */
    public ChangeSet withId(long newId) {
        return new ChangeSet(newId, intent, submittedBy, createdAt, updatedAt, status, detail, translation,
                changes, conflicts, decision, applyLog, revisionOf, revisedAs, revertOf);
    }

    ChangeSet transition(ChangeSetStatus next, String newDetail, Instant at) {
        if (status.isTerminal()) {
            throw new IllegalStateException("Değişiklik kümesi #" + id + " " + status + " durumunda; değiştirilemez");
        }
        return new ChangeSet(id, intent, submittedBy, createdAt, at, next, newDetail, translation, changes,
                conflicts, decision, applyLog, revisionOf, revisedAs, revertOf);
    }

    ChangeSet withConflicts(ConflictReport report) {
        return new ChangeSet(id, intent, submittedBy, createdAt, updatedAt, status, detail, translation, changes,
                report, decision, applyLog, revisionOf, revisedAs, revertOf);
    }

    ChangeSet withDecision(Decision newDecision) {
        return new ChangeSet(id, intent, submittedBy, createdAt, updatedAt, status, detail, translation, changes,
                conflicts, newDecision, applyLog, revisionOf, revisedAs, revertOf);
    }

    /** Henüz kaydedilmemiş kümenin açıklamasını değiştirir (durum değişmez). */
    ChangeSet withDetail(String newDetail) {
        return new ChangeSet(id, intent, submittedBy, createdAt, updatedAt, status, newDetail, translation, changes,
                conflicts, decision, applyLog, revisionOf, revisedAs, revertOf);
    }

    ChangeSet withRevision(Long of, Long as) {
        return new ChangeSet(id, intent, submittedBy, createdAt, updatedAt, status, detail, translation, changes,
                conflicts, decision, applyLog, of, as, revertOf);
    }

    ChangeSet withApplyLog(List<String> lines) {
        List<String> all = new ArrayList<>(applyLog);
        all.addAll(lines);
        return new ChangeSet(id, intent, submittedBy, createdAt, updatedAt, status, detail, translation, changes,
                conflicts, decision, all, revisionOf, revisedAs, revertOf);
    }

    /** Ağ durumu ekranından istenen, LLM'e gitmeden oluşturulan kaldırma kümesinin niyet metni öneki. */
    public static final String REMOVAL_PREFIX = "Ağdaki kuralı kaldır: ";

    /**
     * Ağ durumu ekranından istenen kaldırma kümesi mi? Bunlarda çevrilmiş bir niyet yoktur (deneme listesi boş);
     * düzeltme istenemez, gerekirse reddedilip yeniden istenir.
     */
    public boolean isRemoval() {
        return revertOf == null && translation.attempts().isEmpty() && intent.startsWith(REMOVAL_PREFIX);
    }
}
