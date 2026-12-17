package com.intentacl.workflow;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/** Bellekte tutulan depo; uygulama kapanınca kayıtlar kaybolur (YB-17 gelene kadar). */
public final class InMemoryChangeSetRepository implements ChangeSetRepository {

    private final Map<Long, ChangeSet> byId = new ConcurrentHashMap<>();
    private final AtomicLong sequence = new AtomicLong();

    @Override
    public ChangeSet save(ChangeSet changeSet) {
        ChangeSet stored = changeSet.id() == 0 ? changeSet.withId(sequence.incrementAndGet()) : changeSet;
        if (changeSet.id() != 0 && !byId.containsKey(changeSet.id())) {
            throw new IllegalArgumentException("Değişiklik kümesi #" + changeSet.id() + " yok");
        }
        byId.put(stored.id(), stored);
        return stored;
    }

    @Override
    public Optional<ChangeSet> find(long id) {
        return Optional.ofNullable(byId.get(id));
    }

    @Override
    public List<ChangeSet> findAll() {
        return byId.values().stream().sorted(Comparator.comparingLong(ChangeSet::id).reversed()).toList();
    }
}
