package com.intentacl.adapter;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Denetleyiciye yapılan tek bir REST çağrısının kaydı.
 *
 * <p>Her alan, SRS Çizelge 2.23'teki {@code uygulama_kaydi} varlığına birebir karşılık gelir
 * (denetleyici, istek, yanıt, başarılı mı, zaman); kalıcılık katmanı (YB-17) eklendiğinde bu
 * kayıt doğrudan tabloya yazılabilir. O zamana kadar {@link ControllerCallLog} ile günlüğe
 * basılır (SRS FR-40).
 *
 * @param controller     denetleyicinin adı (ör. "ryu-rest-firewall")
 * @param switchId       isteğin gönderildiği anahtar ("all" olabilir)
 * @param method         HTTP yöntemi
 * @param path           istek yolu (ör. "/firewall/rules/all")
 * @param requestBody    istek gövdesi; gövdesiz isteklerde boş metin
 * @param httpStatus     HTTP durum kodu; yanıt alınamadıysa 0
 * @param responseBody   yanıt gövdesi (ham metin)
 * @param success        işlem başarılı mı. Ryu başarısız işlemde de HTTP 200 dönebildiği için
 *                       bu alan yanıttaki {@code result} alanına da bakar (6.4)
 * @param detail         denetleyicinin açıklaması ({@code details} alanı) ya da hata iletisi
 * @param durationMillis çağrının süresi
 * @param at             çağrının zamanı (UTC, DB-03)
 */
public record ControllerCall(
        String controller,
        String switchId,
        String method,
        String path,
        String requestBody,
        int httpStatus,
        String responseBody,
        boolean success,
        String detail,
        long durationMillis,
        Instant at) {

    /** Günlükte ve raporda yanıt gövdesinin en fazla bu kadarı gösterilir. */
    public static final int MAX_BODY_IN_LOG = 500;

    public ControllerCall {
        Objects.requireNonNull(controller, "controller");
        Objects.requireNonNull(switchId, "switchId");
        Objects.requireNonNull(method, "method");
        Objects.requireNonNull(path, "path");
        Objects.requireNonNull(requestBody, "requestBody");
        Objects.requireNonNull(responseBody, "responseBody");
        Objects.requireNonNull(detail, "detail");
        Objects.requireNonNull(at, "at");
    }

    /**
     * Bağdaştırıcının yanıtı inceledikten sonra başarısız saydığı çağrı (ör. HTTP 200 ama yanıtta
     * {@code rule_id} yok). Kayda gerçek sonuç yazılsın diye kullanılır.
     */
    public ControllerCall failedBecause(String reason) {
        String why = truncate(reason == null ? "" : reason);
        return new ControllerCall(controller, switchId, method, path, requestBody, httpStatus, responseBody, false,
                detail.isBlank() || why.contains(detail) ? why : detail + "; " + why, durationMillis, at);
    }

    /** Tek satırlık günlük iletisi. */
    public String describe() {
        return method + " " + path + " → " + (httpStatus == 0 ? "yanıt yok" : httpStatus)
                + " " + (success ? "başarılı" : "BAŞARISIZ")
                + " (" + durationMillis + " ms)"
                + (detail.isBlank() ? "" : ": " + detail);
    }

    /** Raporlara ve ileride {@code uygulama_kaydi} satırına yazılacak biçim. */
    public Map<String, Object> toJson() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("denetleyici", controller);
        m.put("anahtar", switchId);
        m.put("yontem", method);
        m.put("yol", path);
        m.put("istek", requestBody);
        m.put("http_durum", httpStatus);
        m.put("yanit", truncate(responseBody));
        m.put("basarili_mi", success);
        m.put("aciklama", detail);
        m.put("sure_ms", durationMillis);
        m.put("zaman", at.toString());
        return m;
    }

    static String truncate(String body) {
        if (body.length() <= MAX_BODY_IN_LOG) {
            return body;
        }
        return body.substring(0, MAX_BODY_IN_LOG) + "… (" + body.length() + " karakter)";
    }
}
