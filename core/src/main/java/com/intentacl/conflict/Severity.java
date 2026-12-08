package com.intentacl.conflict;

/**
 * Çakışma ciddiyeti (SRS Çizelge 2.9). Sıralama önemlidir: en düşükten en yükseğe.
 */
public enum Severity {
    /** Bilgi: çoğunlukla bilinçli bir istisna; onayı etkilemez. */
    INFO,
    /** Uyarı: onayı engellemez, ancak uzman onaylarken açıklama yazmak zorundadır (FR-23). */
    WARNING,
    /** Engelleyici: değişiklik kümesi onay kuyruğuna gönderilmez (FR-22). */
    BLOCKING
}
