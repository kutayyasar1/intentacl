package com.intentacl.auth;

/**
 * Kullanıcı rolleri (SRS Çizelge 1.1). Bir kullanıcının birden çok rolü olabilir (SRS FR-49).
 *
 * <ul>
 *   <li>{@link #TALEP_EDEN}: niyet girer.</li>
 *   <li>{@link #AG_UZMANI}: değişiklik kümelerini onaylar, reddeder, düzeltme ister (SRS NFR-SEC-02:
 *       onayı yalnızca bu rol verir).</li>
 *   <li>{@link #YONETICI}: kullanıcıları yönetir, yedek alır.</li>
 * </ul>
 * Oturum açmış her kullanıcı kümeleri, geçmişlerini ve ağı görebilir.
 */
public enum Role {
    TALEP_EDEN("Talep Eden"),
    AG_UZMANI("Ağ Uzmanı"),
    YONETICI("Yönetici");

    private final String label;

    Role(String label) {
        this.label = label;
    }

    /** Arayüzde gösterilen ad. */
    public String label() {
        return label;
    }

    /** Spring Security yetki adı ({@code ROLE_} önekiyle). */
    public String authority() {
        return "ROLE_" + name();
    }
}
