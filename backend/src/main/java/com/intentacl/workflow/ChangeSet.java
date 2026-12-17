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
 */
public record ChangeSet(long id, String intent, String submittedBy, Instant createdAt, Instant updatedAt,
                        ChangeSetStatus status, String detail, TranslationSummary translation,
                        List<PlannedChange> changes, ConflictReport conflicts, Decision decision,
                        List<String> applyLog) {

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

    /** Depo, yeni kümeye kimlik verirken kullanır. */
    public ChangeSet withId(long newId) {
        return new ChangeSet(newId, intent, submittedBy, createdAt, updatedAt, status, detail, translation,
                changes, conflicts, decision, applyLog);
    }

    ChangeSet transition(ChangeSetStatus next, String newDetail, Instant at) {
        if (status.isTerminal()) {
            throw new IllegalStateException("Değişiklik kümesi #" + id + " " + status + " durumunda; değiştirilemez");
        }
        return new ChangeSet(id, intent, submittedBy, createdAt, at, next, newDetail, translation, changes,
                conflicts, decision, applyLog);
    }

    ChangeSet withConflicts(ConflictReport report) {
        return new ChangeSet(id, intent, submittedBy, createdAt, updatedAt, status, detail, translation, changes,
                report, decision, applyLog);
    }

    ChangeSet withDecision(Decision newDecision) {
        return new ChangeSet(id, intent, submittedBy, createdAt, updatedAt, status, detail, translation, changes,
                conflicts, newDecision, applyLog);
    }

    ChangeSet withApplyLog(List<String> lines) {
        List<String> all = new ArrayList<>(applyLog);
        all.addAll(lines);
        return new ChangeSet(id, intent, submittedBy, createdAt, updatedAt, status, detail, translation, changes,
                conflicts, decision, all);
    }
}
