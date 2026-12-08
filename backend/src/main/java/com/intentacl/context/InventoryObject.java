package com.intentacl.context;

import com.intentacl.rule.IpPrefix;

import java.util.Objects;
import java.util.regex.Pattern;

/**
 * Ağ envanterindeki bir nesne (SRS FR-06, Çizelge 2.23: ag_nesnesi).
 *
 * <p>LLM kuralları IP adresleriyle değil bu adlarla üretir; adlar arka uçta CIDR'e çevrilir
 * (SDD TK-06).
 *
 * @param name        küçük harf, rakam ve alt çizgiden oluşan ad (ör. guest_net)
 * @param type        tür
 * @param value       host için IPv4 adresi, alt ağ için CIDR, hizmet için "tcp/443" biçimi
 * @param description insan tarafından okunabilir açıklama; LLM bağlamına eklenir (ör. "misafir Wi-Fi ağı")
 */
public record InventoryObject(String name, InventoryObjectType type, String value, String description) {

    /** Ad biçimi: harfle başlar, küçük harf, rakam ve alt çizgi, 2–40 karakter. */
    public static final Pattern NAME_PATTERN = Pattern.compile("^[a-z][a-z0-9_]{1,39}$");

    /** Ad olarak kullanılamayan değer; ara temsilde "her şey" anlamına gelir. */
    public static final String RESERVED_ANY = "any";

    public InventoryObject {
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(value, "value");
        description = description == null ? "" : description;
        if (!NAME_PATTERN.matcher(name).matches()) {
            throw new IllegalArgumentException(
                    "Geçersiz ad: '" + name + "' (küçük harfle başlamalı; küçük harf, rakam ve _ içerebilir; 2–40 karakter)");
        }
        if (name.equals(RESERVED_ANY)) {
            throw new IllegalArgumentException("'any' ad olarak kullanılamaz");
        }
        // Değeri türüne göre denetle (hatalıysa istisna fırlatır)
        switch (type) {
            case HOST -> {
                IpPrefix p = IpPrefix.parse(value);
                if (p.length() != 32) {
                    throw new IllegalArgumentException("Host değeri tek bir IPv4 adresi olmalı: " + value);
                }
            }
            case SUBNET -> IpPrefix.parse(value);
            case SERVICE -> ServiceDefinition.parse(value);
        }
    }

    /** Host veya alt ağın adres öneki. */
    public IpPrefix prefix() {
        if (!type.isAddress()) {
            throw new IllegalStateException(name + " bir adres değil, hizmet");
        }
        return IpPrefix.parse(value);
    }

    public ServiceDefinition service() {
        if (type != InventoryObjectType.SERVICE) {
            throw new IllegalStateException(name + " bir hizmet değil");
        }
        return ServiceDefinition.parse(value);
    }
}
