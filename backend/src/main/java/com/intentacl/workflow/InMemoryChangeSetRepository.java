package com.intentacl.workflow;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.LongFunction;

/** Bellekte tutulan depo; uygulama kapanınca kayıtlar kaybolur. Testler ve deneme için. */
public final class InMemoryChangeSetRepository implements ChangeSetRepository {

    private final Map<Long, ChangeSet> byId = new HashMap<>();
    private final Map<Long, List<StatusEvent>> events = new HashMap<>();
    private long sequence;

    @Override
    public synchronized ChangeSet save(ChangeSet changeSet) {
        ChangeSet previous = null;
        ChangeSet stored = changeSet;
        if (changeSet.id() == 0) {
            stored = changeSet.withId(++sequence);
        } else {
            previous = byId.get(changeSet.id());
            if (previous == null) {
                throw new IllegalArgumentException("Değişiklik kümesi #" + changeSet.id() + " yok");
            }
        }
        byId.put(stored.id(), stored);
        if (previous == null || previous.status() != stored.status()) {
            events.computeIfAbsent(stored.id(), k -> new ArrayList<>()).add(StatusEvent.of(stored));
        }
        return stored;
    }

    @Override
    public synchronized ChangeSet saveRevision(ChangeSet replacement, LongFunction<ChangeSet> closeOld) {
        long before = sequence;
        Map<Long, ChangeSet> savedById = new HashMap<>(byId);
        Map<Long, List<StatusEvent>> savedEvents = new HashMap<>();
        events.forEach((k, v) -> savedEvents.put(k, new ArrayList<>(v)));
        try {
            ChangeSet stored = save(replacement);
            save(closeOld.apply(stored.id()));
            return stored;
        } catch (RuntimeException e) {
            // Veritabanındaki gibi: biri yazılamazsa hiçbiri yazılmaz
            sequence = before;
            byId.clear();
            byId.putAll(savedById);
            events.clear();
            events.putAll(savedEvents);
            throw e;
        }
    }

    @Override
    public synchronized Optional<ChangeSet> find(long id) {
        return Optional.ofNullable(byId.get(id));
    }

    @Override
    public synchronized List<ChangeSet> findAll() {
        return byId.values().stream().sorted(Comparator.comparingLong(ChangeSet::id).reversed()).toList();
    }

    @Override
    public synchronized List<ChangeSet> findByStatus(ChangeSetStatus status) {
        return findAll().stream().filter(cs -> cs.status() == status).toList();
    }

    @Override
    public synchronized List<StatusEvent> history(long id) {
        return List.copyOf(events.getOrDefault(id, List.of()));
    }
}
