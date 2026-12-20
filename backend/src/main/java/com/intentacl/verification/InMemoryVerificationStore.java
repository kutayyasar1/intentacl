package com.intentacl.verification;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Bellekte doğrulama kaydı ({@code intentacl.store=memory}; testler). */
public final class InMemoryVerificationStore implements VerificationStore {

    private final Map<Long, List<List<VerificationResult>>> runs = new HashMap<>();

    @Override
    public synchronized List<VerificationResult> append(long changeSetId, List<VerificationResult> results) {
        if (results.isEmpty()) {
            return List.of(); // veritabanı deposu gibi: boş koşu numara almaz, önceki sonucu gizlemez
        }
        List<List<VerificationResult>> all = runs.computeIfAbsent(changeSetId, k -> new ArrayList<>());
        int run = all.size() + 1;
        List<VerificationResult> numbered = results.stream().map(r -> r.withRun(run)).toList();
        all.add(numbered);
        return numbered;
    }

    @Override
    public synchronized List<VerificationResult> latest(long changeSetId) {
        List<List<VerificationResult>> all = runs.get(changeSetId);
        return all == null || all.isEmpty() ? List.of() : all.get(all.size() - 1);
    }
}
