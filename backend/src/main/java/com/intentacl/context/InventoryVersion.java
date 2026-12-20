package com.intentacl.context;

import java.time.Instant;
import java.util.List;
import java.util.Objects;

/**
 * Envanterin kaydedilmiş bir sürümü (UI-08).
 *
 * @param id      sürüm numarası; kaydedilmemişse 0
 * @param at      kaydedildiği an (UTC)
 * @param actor   değiştiren yönetici
 * @param summary değişikliğin özeti (eklenen, silinen, değişen adlar)
 * @param objects sürümdeki bütün nesneler
 */
public record InventoryVersion(long id, Instant at, String actor, String summary, List<InventoryObject> objects) {

    public InventoryVersion {
        Objects.requireNonNull(at, "at");
        Objects.requireNonNull(actor, "actor");
        Objects.requireNonNull(summary, "summary");
        objects = List.copyOf(objects);
    }

    public InventoryVersion withId(long newId) {
        return new InventoryVersion(newId, at, actor, summary, objects);
    }
}
