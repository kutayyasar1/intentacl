package com.intentacl.llm;

import java.util.Optional;

/** Model ayarı sürümlerinin deposu. Yalnızca eklenebilir. */
public interface LlmSettingsRepository {

    /** En son sürüm; hiç sürüm yoksa (ayarlar dosyadan geliyorsa) boş. */
    Optional<LlmSettingsVersion> latest();

    /**
     * Sürümü ekler; son sürüm {@code expectedLatest} değilse (hiç yoksa 0) eklemez. Denetim ve ekleme tek adımdır.
     *
     * @throws LlmSettingsException.Conflict son sürüm beklenen değilse
     */
    LlmSettingsVersion append(LlmSettingsVersion version, long expectedLatest);
}
