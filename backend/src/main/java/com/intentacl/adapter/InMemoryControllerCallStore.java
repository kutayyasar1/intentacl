package com.intentacl.adapter;

import java.util.ArrayList;
import java.util.List;

/** Bellekteki denetleyici çağrı kaydı ({@code intentacl.store=memory}). */
public final class InMemoryControllerCallStore implements ControllerCallStore {

    private final List<StoredCall> calls = new ArrayList<>();

    @Override
    public synchronized void record(ControllerCall call) {
        if (ControllerCallStore.worthStoring(call)) {
            calls.add(new StoredCall(calls.size() + 1L, ControllerCallLog.currentChangeSet(), call));
        }
    }

    @Override
    public synchronized List<StoredCall> find(Long changeSetId, Long beforeId, int limit) {
        List<StoredCall> result = new ArrayList<>();
        for (int i = calls.size() - 1; i >= 0 && result.size() < limit; i--) {
            StoredCall c = calls.get(i);
            if ((changeSetId == null || changeSetId.equals(c.changeSetId()))
                    && (beforeId == null || c.id() < beforeId)) {
                result.add(c);
            }
        }
        return result;
    }
}
