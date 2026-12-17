package com.intentacl.workflow;

import java.util.List;
import java.util.Optional;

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

    Optional<ChangeSet> find(long id);

    /** Bütün kümeler, en yeni önce. */
    List<ChangeSet> findAll();

    /** Verilen durumdaki kümeler, en yeni önce. Diğer kümeler okunmaz. */
    List<ChangeSet> findByStatus(ChangeSetStatus status);

    /** Kümenin durum geçmişi, en eski önce; küme yoksa boş. */
    List<StatusEvent> history(long id);
}
