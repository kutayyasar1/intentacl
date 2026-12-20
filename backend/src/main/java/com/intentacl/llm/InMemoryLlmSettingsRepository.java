package com.intentacl.llm;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Bellekteki model ayarı sürümleri ({@code intentacl.store=memory}). */
public final class InMemoryLlmSettingsRepository implements LlmSettingsRepository {

    private final List<LlmSettingsVersion> versions = new ArrayList<>();

    @Override
    public synchronized Optional<LlmSettingsVersion> latest() {
        return versions.isEmpty() ? Optional.empty() : Optional.of(versions.get(versions.size() - 1));
    }

    @Override
    public synchronized LlmSettingsVersion append(LlmSettingsVersion version, long expectedLatest) {
        if (version.id() != 0) {
            throw new IllegalArgumentException("Kaydedilmiş sürüm yeniden eklenemez: #" + version.id());
        }
        if (expectedLatest != versions.size()) {
            throw new LlmSettingsException.Conflict("Ayarlar başka bir yerden değiştirildi (beklenen sürüm #"
                    + expectedLatest + ", son sürüm #" + versions.size() + ")");
        }
        LlmSettingsVersion saved = version.withId(versions.size() + 1L);
        versions.add(saved);
        return saved;
    }
}
