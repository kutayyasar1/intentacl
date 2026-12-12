package com.intentacl.adapter;

import java.time.Duration;

/**
 * Ryu bağdaştırıcısının ayarları. {@code application.properties} dosyasında
 * {@code intentacl.ryu.*} anahtarlarıyla değiştirilir.
 *
 * @param baseUrl  rest_firewall adresi (ör. http://localhost:8080)
 * @param switchId isteklerin gönderileceği anahtar; "all" bütün anahtarlar demektir
 * @param timeout  istek zaman aşımı. SRS COM-05: denetleyici için varsayılan 10 saniye
 */
public record RyuProperties(String baseUrl, String switchId, Duration timeout) {

    public static final String DEFAULT_BASE_URL = "http://localhost:8080";
    public static final String ALL_SWITCHES = "all";
    public static final Duration DEFAULT_TIMEOUT = Duration.ofSeconds(10);

    public static final RyuProperties DEFAULTS =
            new RyuProperties(DEFAULT_BASE_URL, ALL_SWITCHES, DEFAULT_TIMEOUT);

    public RyuProperties {
        if (baseUrl == null || baseUrl.isBlank()) {
            throw new IllegalArgumentException("intentacl.ryu.base-url boş olamaz");
        }
        if (switchId == null || switchId.isBlank()) {
            throw new IllegalArgumentException("intentacl.ryu.switch-id boş olamaz");
        }
        if (timeout == null || timeout.isNegative() || timeout.isZero()) {
            throw new IllegalArgumentException("intentacl.ryu.timeout pozitif olmalı: " + timeout);
        }
        baseUrl = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
    }

    public RyuProperties withBaseUrl(String url) {
        return new RyuProperties(url, switchId, timeout);
    }
}
