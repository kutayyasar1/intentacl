package com.intentacl.context;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Bellekteki envanter sürümleri ({@code intentacl.store=memory}); uygulama kapanınca kaybolur. */
public final class InMemoryInventoryVersionRepository implements InventoryVersionRepository {

    private final List<InventoryVersion> versions = new ArrayList<>();

    @Override
    public synchronized Optional<InventoryVersion> latest() {
        return versions.isEmpty() ? Optional.empty() : Optional.of(versions.get(versions.size() - 1));
    }

    @Override
    public synchronized InventoryVersion append(InventoryVersion version, long expectedLatest) {
        if (version.id() != 0) {
            throw new IllegalArgumentException("Kaydedilmiş sürüm yeniden eklenemez: #" + version.id());
        }
        if (expectedLatest != versions.size()) {
            throw new InventoryException.Conflict("Envanter başka bir yerden değiştirildi (beklenen sürüm #"
                    + expectedLatest + ", son sürüm #" + versions.size() + ")");
        }
        InventoryVersion saved = version.withId(versions.size() + 1L);
        versions.add(saved);
        return saved;
    }
}
