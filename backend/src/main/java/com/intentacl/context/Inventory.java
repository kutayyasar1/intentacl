package com.intentacl.context;

import com.intentacl.rule.IpPrefix;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Ağ envanteri (YB-05): adları adreslere ve hizmetlere çevirir (SDD TK-06, AdCozumleyici).
 * Değişmezdir; envanter güncellendiğinde yeni bir örnek oluşturulur.
 */
public final class Inventory {

    private final Map<String, InventoryObject> byName;

    public Inventory(List<InventoryObject> objects) {
        Map<String, InventoryObject> map = new LinkedHashMap<>();
        for (InventoryObject o : objects) {
            if (map.putIfAbsent(o.name(), o) != null) {
                throw new IllegalArgumentException("Envanterde aynı ad iki kez tanımlanmış: " + o.name());
            }
        }
        this.byName = Collections.unmodifiableMap(map);
    }

    public static Inventory empty() {
        return new Inventory(List.of());
    }

    public Optional<InventoryObject> find(String name) {
        return Optional.ofNullable(byName.get(name));
    }

    /** Ada karşılık gelen adres öneki; ad yoksa veya bir hizmetse boş. */
    public Optional<IpPrefix> resolveAddress(String name) {
        return find(name).filter(o -> o.type().isAddress()).map(InventoryObject::prefix);
    }

    /** Ada karşılık gelen hizmet; ad yoksa veya bir adresse boş. */
    public Optional<ServiceDefinition> resolveService(String name) {
        return find(name).filter(o -> o.type() == InventoryObjectType.SERVICE).map(InventoryObject::service);
    }

    /**
     * Verilen öneki tamamen kapsayan en dar host veya alt ağ (SRS FR-18: adresin envanterde
     * tanımlı bir nesneye ait olup olmadığı).
     */
    public Optional<InventoryObject> ownerOf(IpPrefix prefix) {
        return byName.values().stream()
                .filter(o -> o.type().isAddress())
                .filter(o -> o.prefix().contains(prefix))
                .max(Comparator.comparingInt((InventoryObject o) -> o.prefix().length())
                        .thenComparing(InventoryObject::name, Comparator.reverseOrder()));
    }

    public List<InventoryObject> objects() {
        return List.copyOf(byName.values());
    }

    /** Belirli türdeki nesnelerin adları, alfabetik sırayla. */
    public List<String> namesOf(InventoryObjectType type) {
        List<String> names = new ArrayList<>();
        for (InventoryObject o : byName.values()) {
            if (o.type() == type) {
                names.add(o.name());
            }
        }
        Collections.sort(names);
        return names;
    }

    public int size() {
        return byName.size();
    }
}
