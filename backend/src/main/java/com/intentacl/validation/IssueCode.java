package com.intentacl.validation;

/**
 * Doğrulama bulgusunun türü. Aşamalar SDD 5.4'e göredir: şema, değer, tutarlılık.
 */
public enum IssueCode {
    // 1. aşama: şemaya uygunluk (SRS FR-15)
    /** Zorunlu alan eksik, fazladan alan var, tür yanlış veya izin verilmeyen değer. */
    SCHEMA,

    // 2. aşama: değer denetimleri (SRS FR-16)
    /** Geçersiz CIDR, port, öncelik vb. */
    INVALID_VALUE,
    /** Envanterde bulunmayan ad (SRS FR-05; SDD Çizelge 4.2: netleştirme sorulur). */
    UNKNOWN_NAME,

    // 3. aşama: tutarlılık denetimleri (SRS FR-17)
    /** Alanlar arası tutarsızlık (ör. ICMP'de port, hizmetin protokolüyle çelişen protokol). */
    INCONSISTENT,
    /** Aynı kural birden fazla kez üretilmiş. */
    DUPLICATE_RULE,
    /** Aynı yanıttaki aynı eylemli iki kuraldan biri diğerini kapsıyor; biri gereksiz (fazladan kural). */
    REDUNDANT_RULE,
    /** Denetleyicinin desteklemediği bir değer (ör. Ryu için çok geniş port aralığı). */
    CONTROLLER_LIMIT,
    /** Silinmesi istenen kural ağdaki aktif kurallar arasında yok (SRS FR-14). */
    DELETE_TARGET_MISSING,
    /** Silme isteğine içerikçe uyan birden fazla aktif kural var ve öncelik hiçbirini seçmiyor. */
    DELETE_TARGET_AMBIGUOUS,

    // Uyarılar
    /** Adres envanterde tanımlı bir nesneye ait değil (SRS FR-18). */
    NOT_IN_INVENTORY,
    /** Kaynak ve hedefin ikisi de "any": kural bütün trafiği etkiler. */
    BROAD_RULE,
    /** Port aralığı denetleyicide birden fazla kurala bölünecek (Ryu tek port destekler). */
    PORT_RANGE_EXPANSION
}
