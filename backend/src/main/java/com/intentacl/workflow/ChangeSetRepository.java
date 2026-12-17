package com.intentacl.workflow;

import java.util.List;
import java.util.Optional;
import java.util.function.LongFunction;

/**
 * Değişiklik kümelerinin saklandığı yer. Uygulamada veritabanında
 * ({@link com.intentacl.persistence.JdbcChangeSetRepository}, YB-17); testlerde ve
 * {@code intentacl.store=memory} ayarıyla bellekte ({@link InMemoryChangeSetRepository}).
 */
public interface ChangeSetRepository {

    /**
     * Kimliği 0 olan kümeye yeni bir kimlik verip saklar; diğerlerini günceller. Küme ilk kez
     * saklandığında ya da durumu değiştiğinde durum geçmişine bir satır eklenir.
     *
     * @throws IllegalArgumentException kimliği 0 olmayan küme depoda yoksa
     */
    ChangeSet save(ChangeSet changeSet);

    /**
     * Düzeltme isteği (SRS FR-30): yeni kümeyi ekler ve eski kümeyi yeni kümenin kimliğiyle kapatır; ikisi
     * tek işlemde yazılır, biri yazılamazsa hiçbiri yazılmaz.
     *
     * @param replacement kimliği 0 olan yeni küme
     * @param closeOld    yeni kümenin kimliğinden eski kümenin kapanmış hâlini üretir
     * @return kimlik verilmiş yeni küme
     */
    ChangeSet saveRevision(ChangeSet replacement, LongFunction<ChangeSet> closeOld);

    Optional<ChangeSet> find(long id);

    /** Bütün kümeler, en yeni önce. */
    List<ChangeSet> findAll();

    /** Verilen durumdaki kümeler, en yeni önce. Diğer kümeler okunmaz. */
    List<ChangeSet> findByStatus(ChangeSetStatus status);

    /** Kümenin durum geçmişi, en eski önce; küme yoksa boş. */
    List<StatusEvent> history(long id);
}
