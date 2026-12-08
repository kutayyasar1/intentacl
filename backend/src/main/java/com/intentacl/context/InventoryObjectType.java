package com.intentacl.context;

/**
 * Ağ envanteri nesnesinin türü (SRS FR-06, Çizelge 2.23: host / alt ağ / hizmet).
 */
public enum InventoryObjectType {
    /** Tek bir IPv4 adresi (ör. 10.0.1.10). */
    HOST("host"),
    /** IPv4 alt ağı (ör. 10.0.3.0/24). */
    SUBNET("alt_ag"),
    /** Protokol ve port (ör. tcp/443, udp/53, tcp/8000-8080). */
    SERVICE("hizmet");

    private final String value;

    InventoryObjectType(String value) {
        this.value = value;
    }

    /** Veritabanında ve JSON'da kullanılan değer. */
    public String value() {
        return value;
    }

    public boolean isAddress() {
        return this != SERVICE;
    }

    public static InventoryObjectType fromValue(String value) {
        for (InventoryObjectType t : values()) {
            if (t.value.equalsIgnoreCase(value)) {
                return t;
            }
        }
        throw new IllegalArgumentException("Geçersiz envanter türü: " + value + " (host, alt_ag veya hizmet olmalı)");
    }
}
