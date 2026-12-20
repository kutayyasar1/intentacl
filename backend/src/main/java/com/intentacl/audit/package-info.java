/**
 * YB-15 – Denetim Kaydı (SRS FR-41, NFR-SEC-05).
 *
 * <p>Yalnızca eklenebilir işlem kayıtları: oturum açma ve kapatma (başarısız denemeler dahil),
 * kullanıcı ve rol değişiklikleri, parola işlemleri, yedekler, niyet girişi ve uzman kararları,
 * yetkisiz istekler. {@link com.intentacl.audit.AuditTrail} kaydı yazar,
 * {@link com.intentacl.audit.AuditLog} saklar (bellekte ya da veritabanında).
 *
 * <p>Değişiklik kümelerinin kendi durum geçmişi ayrıca tutulur (YB-17); denetim kaydı, kümelerle
 * ilgili kararları da içerdiği için "kim ne yaptı" sorusunu tek yerden yanıtlar.
 */
package com.intentacl.audit;
