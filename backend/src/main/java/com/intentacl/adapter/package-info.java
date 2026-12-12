/**
 * YB-12 – Denetleyici Bağdaştırıcıları (SRS SW-01, SW-02; SDD AR-02).
 *
 * <p>{@link com.intentacl.adapter.ControllerAdapter} kural ekleme, silme ve listeleme işlemlerini
 * denetleyiciden bağımsız biçimde tanımlar; {@link com.intentacl.adapter.RyuFirewallAdapter} bunu
 * Ryu {@code rest_firewall} için gerçekleştirir. Ara temsil ile Ryu alanları arasındaki dönüşüm
 * {@link com.intentacl.adapter.RyuRuleMapper} içindedir (SDD Çizelge 4.5).
 *
 * <p>Her REST çağrısı {@link com.intentacl.adapter.ControllerCall} olarak kaydedilir ve
 * {@link com.intentacl.adapter.ControllerCallLog} üzerinden günlüğe basılır (SRS FR-40). Uç
 * noktaların ve yanıtların elle doğrulanmış davranışı docs/ryu-deneme-notlari.md içindedir;
 * {@code datasets/bagdastirici/} altındaki test vakaları aynı davranışı otomatik sınar.
 *
 * <p>İkinci denetleyici (ONOS, SRS SW-02) için destek, bu paketteki arayüzü gerçekleştiren yeni
 * bir sınıf eklenerek sağlanır; çekirdek koda dokunulmaz (SRS NFR-MNT-02).
 */
package com.intentacl.adapter;
