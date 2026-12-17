package com.intentacl.workflow;

import java.util.List;
import java.util.Optional;

/**
 * Değişiklik kümelerinin saklandığı yer. Şimdilik bellekte ({@link InMemoryChangeSetRepository});
 * kalıcılık birimi (YB-17) bu arayüzün veritabanı karşılığını yazacak.
 */
public interface ChangeSetRepository {

    /** Kimliği 0 olan kümeye yeni bir kimlik verip saklar; diğerlerini günceller. */
    ChangeSet save(ChangeSet changeSet);

    Optional<ChangeSet> find(long id);

    /** Bütün kümeler, en yeni önce. */
    List<ChangeSet> findAll();
}
