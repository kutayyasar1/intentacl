/**
 * YB-03 – Kimlik Doğrulama ve Yetkilendirme.
 *
 * <p>Kullanıcılar, roller ({@link com.intentacl.auth.Role}: Talep Eden, Ağ Uzmanı, Yönetici) ve kullanıcı
 * yönetiminin kuralları ({@link com.intentacl.auth.UserService}). Oturum ve uç nokta yetkileri
 * {@code com.intentacl.config.SecurityConfig}'tedir; görevler ayrılığı iş akışındadır
 * ({@code IntentWorkflowService}).
 */
package com.intentacl.auth;
