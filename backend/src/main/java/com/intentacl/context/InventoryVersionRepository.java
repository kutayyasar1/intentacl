package com.intentacl.context;

import java.util.Optional;

/** Envanter sürümlerinin deposu. Yalnızca eklenebilir. */
public interface InventoryVersionRepository {

    /** En son sürüm; hiç sürüm yoksa (envanter dosyadan geliyorsa) boş. */
    Optional<InventoryVersion> latest();

    /**
     * Sürümü ekler ve numarasını vererek döndürür; sürümün numarası 0 olmalıdır.
     *
     * @param expectedLatest son sürümün numarası (hiç sürüm yoksa 0); değilse ekleme yapılmaz. Denetim ve
     *                       ekleme tek adımdır: aynı veritabanını kullanan iki uygulama birbirinin üzerine yazamaz.
     * @throws InventoryException.Conflict son sürüm {@code expectedLatest} değilse
     */
    InventoryVersion append(InventoryVersion version, long expectedLatest);
}
