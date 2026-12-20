package com.intentacl.adapter;

import com.intentacl.rule.AclRule;
import com.intentacl.rule.PortRange;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * YB-12 – Ryu {@code rest_firewall} bağdaştırıcısı (SDD TK-04, AR-02).
 *
 * <p>Uç noktalar ve yanıt biçimleri docs/ryu-deneme-notlari.md 6. bölümünde elle doğrulanmıştır;
 * bu sınıf oradaki davranışı gerçekleştirir:
 * <ul>
 *   <li>Başarısız bir işlemde de HTTP 200 dönebildiği için yanıttaki {@code result} alanı
 *       denetlenir (6.4).</li>
 *   <li>Geçersiz istekte gövde JSON değil düz metin gelir; bu durumda metin hata iletisi olarak
 *       kullanılır (6.4).</li>
 *   <li>Kural numarası tahmin edilmez, {@code details} metnindeki {@code rule_id=N} değerinden
 *       okunur (6.5/2).</li>
 *   <li>{@code DELETE} isteğinde {@code rule_id} hiçbir zaman "all" olmaz; bu, varsayılan politika
 *       kuralını da silip ağdaki bütün trafiği keser (6.5/6).</li>
 *   <li>Silme isteği kuralın kendi anahtarına gönderilir; kural numarası sayacı anahtar başınadır
 *       (6.5/5).</li>
 * </ul>
 *
 * <p>Her çağrı {@link ControllerCallLog}'a yazılır (SRS FR-40). Sınıf durumsuzdur ve aynı anda
 * birden fazla iş parçacığından kullanılabilir.
 */
public class RyuFirewallAdapter implements ControllerAdapter {

    /** Bağdaştırıcının adı; denetim kaydındaki {@code denetleyici} alanına yazılır. */
    public static final String NAME = "ryu-rest-firewall";

    private static final Logger LOG = LoggerFactory.getLogger(RyuFirewallAdapter.class);

    private static final String RULES_PATH = "/firewall/rules/";
    private static final String ENABLE_PATH = "/firewall/module/enable/";
    private static final Pattern RULE_ID_PATTERN = Pattern.compile("rule_?[iI][dD]\\s*=\\s*(\\d+)");

    private final RyuProperties properties;
    private final ControllerCallLog callLog;
    private final HttpClient http;
    private final ObjectMapper json = JsonMapper.builder().build();

    public RyuFirewallAdapter(RyuProperties properties, ControllerCallLog callLog) {
        this.properties = Objects.requireNonNull(properties, "properties");
        this.callLog = Objects.requireNonNull(callLog, "callLog");
        this.http = HttpClient.newBuilder().connectTimeout(properties.timeout()).build();
    }

    /** Varsayılan ayarlarla ve günlüğe basan çağrı kaydıyla bağdaştırıcı. */
    public static RyuFirewallAdapter withDefaults() {
        return new RyuFirewallAdapter(RyuProperties.DEFAULTS, ControllerCallLog.slf4j());
    }

    @Override
    public String name() {
        return NAME;
    }

    public RyuProperties properties() {
        return properties;
    }

    // ------------------------------------------------------------------ işlemler

    @Override
    public ControllerRule prepare() {
        enableModule();
        Optional<ControllerRule> existing = listRules().stream()
                .filter(r -> r.rule().isDefaultPolicy())
                .findFirst();
        if (existing.isPresent()) {
            LOG.info("Varsayılan politika kuralı zaten var: {}", existing.get().describe());
            return existing.get();
        }
        List<ControllerRule> added = addRule(RyuRuleMapper.DEFAULT_POLICY);
        LOG.info("Varsayılan politika kuralı eklendi: {}", added.get(0).describe());
        return added.get(0);
    }

    /**
     * Güvenlik duvarı modülünü etkinleştirir (docs/ryu-deneme-notlari.md 3.3).
     *
     * <p>Ryu 4.34, zaten açık bir modülü etkinleştirmeye çalışınca da {@code success} ve
     * {@code "firewall running."} döner (10.12.2026'da sanal makinede ölçüldü), yani çağrı
     * kendiliğinden yinelenebilir. Buna güvenmemek için, başarısızlık bildiren ama iletisinde
     * "already" geçen yanıtlar da hata sayılmaz; {@link #prepare()} her koşulda birden çok kez
     * çağrılabilir olmalıdır (SDD Çizelge 4.2: Ryu yeniden başladığında bağdaştırıcı modülü
     * yeniden etkinleştirir).
     *
     * <p>Denetleyiciye hiç anahtar bağlı değilse Ryu boş liste döner. Bu, "başarılı" değildir:
     * ağda yapılacak bir şey yok demektir, bu yüzden açıkça hata verilir.
     */
    public void enableModule() {
        Response response = send("PUT", ENABLE_PATH + properties.switchId(), null, properties.switchId());
        recorded(response, r -> {
            checkEnabled(r);
            return null;
        });
    }

    private void checkEnabled(Response response) {
        if (response.body() == null) {
            throw new ControllerException("Güvenlik duvarı modülü etkinleştirilemedi – "
                    + response.call().detail(), response.call());
        }
        List<Map<String, Object>> entries = asObjectList(response.body(), response);
        if (entries.isEmpty()) {
            throw new ControllerException("Denetleyiciye bağlı anahtar yok (" + properties.baseUrl()
                    + "). Mininet topolojisi çalışıyor ve anahtar bu denetleyiciye bağlı olmalı"
                    + " (docs/ryu-deneme-notlari.md 5).", response.call());
        }
        List<String> failures = new ArrayList<>();
        for (Map<String, Object> entry : entries) {
            String entrySwitch = text(entry.get("switch_id"));
            for (Map<String, Object> result : commandResults(entry.get("command_result"), response)) {
                if (isSuccess(result)) {
                    continue;
                }
                String details = text(result.get("details"));
                if (alreadyEnabled(details)) {
                    LOG.info("Güvenlik duvarı modülü {} anahtarında zaten açık: {}", entrySwitch, details);
                    continue;
                }
                failures.add(entrySwitch + ": " + details);
            }
        }
        if (!failures.isEmpty()) {
            throw new ControllerException("Güvenlik duvarı modülü etkinleştirilemedi – "
                    + String.join("; ", failures), response.call());
        }
    }

    /**
     * Etkinleştirme hatası "zaten açık" anlamına mı geliyor? Ryu 4.34 bu yanıtı hiç vermiyor
     * (yukarıya bakın); denetim, iletisi sürümden sürüme değişebilen diğer gerçekleştirimler
     * ("already enabled", "already running") için duruyor.
     */
    static boolean alreadyEnabled(String details) {
        return details != null && details.toLowerCase(Locale.ROOT).contains("already");
    }

    @Override
    public List<ControllerRule> listRules() {
        Response response = send("GET", RULES_PATH + properties.switchId(), null, properties.switchId());
        return recorded(response, this::readRules);
    }

    private List<ControllerRule> readRules(Response response) {
        requireSuccess(response, "Kurallar listelenemedi");
        List<ControllerRule> rules = new ArrayList<>();
        for (Map<String, Object> entry : asObjectList(response.body(), response)) {
            String switchId = text(entry.get("switch_id"));
            if (switchId == null) {
                throw new ControllerException("Yanıtta switch_id yok", response.call());
            }
            for (Map<String, Object> aclList : asObjectList(entry.get("access_control_list"), response)) {
                for (Map<String, Object> raw : asObjectList(aclList.get("rules"), response)) {
                    try {
                        rules.add(RyuRuleMapper.fromListEntry(switchId, raw));
                    } catch (IllegalArgumentException e) {
                        throw new ControllerException(
                                "Denetleyiciden okunan kural anlaşılamadı: " + e.getMessage(), response.call(),
                                true, e);
                    }
                }
            }
        }
        return List.copyOf(rules);
    }

    @Override
    public List<ControllerRule> addRule(AclRule rule) {
        return addRule(rule, properties.switchId());
    }

    @Override
    public List<ControllerRule> addRule(AclRule rule, String switchId) {
        Objects.requireNonNull(rule, "rule");
        Objects.requireNonNull(switchId, "switchId");
        List<Map<String, Object>> bodies = RyuRuleMapper.toRequests(rule);
        List<ControllerRule> added = new ArrayList<>();
        for (Map<String, Object> body : bodies) {
            try {
                added.addAll(postRule(rule, body, switchId));
            } catch (ControllerException e) {
                // Aynı ara temsil kuralından bu isteğe kadar eklenenler yarım kalmasın
                // (SRS FR-33); geri alıp hatayı yukarı veriyoruz.
                rollback(added, rule);
                throw e;
            }
        }
        return List.copyOf(added);
    }

    private List<ControllerRule> postRule(AclRule rule, Map<String, Object> body, String switchId) {
        Response response = send("POST", RULES_PATH + switchId, body, switchId);
        if (response.body() == null) {
            // HTTP 200 dışı yanıt ya da okunamayan gövde: hiçbir anahtara kural eklenmedi.
            callLog.record(response.call());
            throw new ControllerException("Kural eklenemedi: " + rule.describe() + " – "
                    + response.call().detail(), response.call());
        }
        List<ControllerRule> added = new ArrayList<>();
        List<String> failures = new ArrayList<>();
        try {
            readPostResult(rule, body, response, added, failures);
        } catch (ControllerException e) {
            callLog.record(response.call().failedBecause(e.getMessage()));
            throw e;
        }
        if (!failures.isEmpty()) {
            // Önce bu çağrının gerçek sonucu, sonra geri alma çağrıları kaydedilir (sıra korunur)
            callLog.record(response.call().failedBecause(String.join("; ", failures)));
            rollback(added, rule);
            throw new ControllerException("Kural eklenemedi: " + rule.describe() + " – "
                    + String.join("; ", failures), response.call());
        }
        callLog.record(response.call());
        return added;
    }

    private void readPostResult(AclRule rule, Map<String, Object> body, Response response,
                                List<ControllerRule> added, List<String> failures) {
        // Yanıtı anahtar anahtar okuyoruz: "all" ile gönderilen kural anahtarlara sırayla
        // eklenir ve bir anahtarda hata çıkarsa Ryu öncekileri geri almaz (6.4). Bu yüzden
        // başarılı olanları toplayıp hata hâlinde kendimiz siliyoruz.
        for (Map<String, Object> entry : asObjectList(response.body(), response)) {
            String entrySwitch = text(entry.get("switch_id"));
            for (Map<String, Object> result : commandResults(entry.get("command_result"), response)) {
                String details = text(result.get("details"));
                if (!isSuccess(result)) {
                    failures.add((entrySwitch == null ? "?" : entrySwitch) + ": " + details);
                    continue;
                }
                Integer ruleId = parseRuleId(details);
                if (entrySwitch == null || ruleId == null) {
                    failures.add("switch_id veya rule_id okunamadı: " + details);
                    continue;
                }
                added.add(new ControllerRule(entrySwitch, ruleId,
                        new AclRule(Integer.toString(ruleId), rule.priority(), rule.action(), rule.source(),
                                rule.destination(), rule.protocol(), portOf(body))));
            }
        }
        if (added.isEmpty() && failures.isEmpty()) {
            failures.add("yanıtta hiç sonuç yok");
        }
    }

    @Override
    public void deleteRule(ControllerRule rule) {
        Objects.requireNonNull(rule, "rule");
        Map<String, Object> body = new LinkedHashMap<>();
        body.put(RyuRuleMapper.RULE_ID, Integer.toString(rule.ruleId()));
        Response response = send("DELETE", RULES_PATH + rule.switchId(), body, rule.switchId());
        recorded(response, r -> {
            checkDeleted(rule, r);
            return null;
        });
    }

    private void checkDeleted(ControllerRule rule, Response response) {
        if (response.body() == null) {
            throw new ControllerException("Kural silinemedi: " + rule.describe() + " – "
                    + response.call().detail(), response.call());
        }
        List<String> failures = new ArrayList<>();
        boolean deleted = false;
        for (Map<String, Object> entry : asObjectList(response.body(), response)) {
            for (Map<String, Object> result : commandResults(entry.get("command_result"), response)) {
                if (isSuccess(result)) {
                    deleted = true;
                } else {
                    failures.add(text(result.get("details")));
                }
            }
        }
        // Olmayan bir kuralı silmek HTTP 200 döner ama result "failure"dır (6.4); bu yüzden
        // durum kodu değil result alanı belirleyicidir.
        if (!deleted || !failures.isEmpty()) {
            throw new ControllerException("Kural silinemedi: " + rule.describe()
                    + (failures.isEmpty() ? "" : " – " + String.join("; ", failures)), response.call());
        }
    }

    private void rollback(List<ControllerRule> added, AclRule rule) {
        if (added.isEmpty()) {
            return;
        }
        LOG.warn("{} kuralının {} parçası eklenmişti, geri alınıyor", rule.describe(), added.size());
        for (int i = added.size() - 1; i >= 0; i--) {
            try {
                deleteRule(added.get(i));
            } catch (ControllerException e) {
                LOG.error("Geri alma başarısız: {} ({})", added.get(i).describe(), e.getMessage());
            }
        }
        added.clear();
    }

    /**
     * İstek gövdesindeki {@code tp_dst} değerinden kuralın tek portunu çıkarır. Port aralığı
     * içeren bir ara temsil kuralı port başına bir denetleyici kuralına bölündüğü için, eklenen
     * her kuralın portu kendi gövdesinden okunur.
     */
    private static PortRange portOf(Map<String, Object> body) {
        Object tp = body.get(RyuRuleMapper.TP_DST);
        if (tp == null) {
            return PortRange.ANY;
        }
        int port = Integer.parseInt(tp.toString());
        return new PortRange(port, port);
    }

    // ------------------------------------------------------------------ HTTP

    private Response send(String method, String path, Map<String, Object> body, String switchId) {
        String requestBody = body == null ? "" : json.writeValueAsString(body);
        URI uri = URI.create(properties.baseUrl() + path);
        HttpRequest.BodyPublisher publisher = requestBody.isEmpty()
                ? HttpRequest.BodyPublishers.noBody()
                : HttpRequest.BodyPublishers.ofString(requestBody);
        HttpRequest request = HttpRequest.newBuilder(uri)
                .timeout(properties.timeout())
                .header("Content-Type", "application/json")
                .method(method, publisher)
                .build();
        long start = System.nanoTime();
        try {
            HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
            long millis = (System.nanoTime() - start) / 1_000_000;
            return finish(method, path, requestBody, switchId, response.statusCode(), response.body(), millis);
        } catch (IOException e) {
            long millis = (System.nanoTime() - start) / 1_000_000;
            throw unreachable(method, path, requestBody, switchId, millis, e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            long millis = (System.nanoTime() - start) / 1_000_000;
            throw unreachable(method, path, requestBody, switchId, millis, e);
        }
    }

    /**
     * Çağrıyı, bağdaştırıcının yanıt üzerindeki kendi denetimi bittikten sonra gerçek sonucuyla bir kez
     * kaydeder (FR-40, FR-41): denetim başarısızsa çağrı HTTP 200 olsa da başarısız yazılır.
     */
    private <T> T recorded(Response response, java.util.function.Function<Response, T> check) {
        T value;
        try {
            value = check.apply(response);
        } catch (ControllerException e) {
            // Çağrı zaten başarısızsa (HTTP hatası, result "failure") nedeni kendi açıklamasındadır
            callLog.record(response.call().success() ? response.call().failedBecause(e.getMessage()) : response.call());
            throw e;
        }
        callLog.record(response.call());
        return value;
    }

    /**
     * Yanıtı değerlendirir; kaydı çağıran yapar ({@link #recorded}). HTTP 200 olsa bile yanıttaki bütün
     * {@code result} alanları "success" değilse çağrı başarısız sayılır (6.4).
     */
    private Response finish(String method, String path, String requestBody, String switchId, int status,
                            String rawBody, long millis) {
        String responseBody = rawBody == null ? "" : rawBody;
        Object parsed = null;
        String detail = "";
        boolean success = status == 200;
        if (!success) {
            // Geçersiz istekte gövde düz metindir; iletisi doğrudan kullanılır (6.4).
            detail = responseBody.isBlank() ? "HTTP " + status : ControllerCall.truncate(responseBody.strip());
        } else {
            try {
                parsed = json.readValue(responseBody, Object.class);
            } catch (JacksonException e) {
                success = false;
                detail = "Yanıt JSON olarak okunamadı: " + e.getMessage();
            }
            if (parsed != null) {
                List<String> details = new ArrayList<>();
                success = collectResults(parsed, details);
                detail = String.join("; ", details);
            }
        }
        ControllerCall call = new ControllerCall(NAME, switchId, method, path, requestBody, status,
                responseBody, success, detail, millis, Instant.now());
        return new Response(call, parsed);
    }

    private ControllerException unreachable(String method, String path, String requestBody, String switchId,
                                            long millis, Exception cause) {
        String detail = cause instanceof java.net.http.HttpTimeoutException
                ? "Denetleyici " + properties.timeout().toSeconds() + " saniyede yanıt vermedi (SRS COM-05)"
                : "Denetleyiciye ulaşılamıyor: " + cause.getMessage();
        ControllerCall call = new ControllerCall(NAME, switchId, method, path, requestBody, 0, "",
                false, detail, millis, Instant.now());
        callLog.record(call);
        return new ControllerException(detail, call, false, cause);
    }

    /** Yanıttaki bütün {@code result} alanlarını gezer; hepsi "success" ise {@code true}. */
    private boolean collectResults(Object parsed, List<String> details) {
        boolean[] ok = {true};
        boolean[] seen = {false};
        walkResults(parsed, details, ok, seen);
        return !seen[0] || ok[0];
    }

    @SuppressWarnings("unchecked")
    private void walkResults(Object node, List<String> details, boolean[] ok, boolean[] seen) {
        if (node instanceof List<?> list) {
            list.forEach(item -> walkResults(item, details, ok, seen));
            return;
        }
        if (!(node instanceof Map<?, ?> map)) {
            return;
        }
        Map<String, Object> m = (Map<String, Object>) map;
        if (m.containsKey("result")) {
            seen[0] = true;
            if (!isSuccess(m)) {
                ok[0] = false;
            }
            String d = text(m.get("details"));
            if (d != null && !d.isBlank()) {
                details.add(d);
            }
        }
        m.values().forEach(v -> walkResults(v, details, ok, seen));
    }

    private void requireSuccess(Response response, String message) {
        if (!response.call().success()) {
            throw new ControllerException(message + " – " + response.call().detail(), response.call());
        }
    }

    // ------------------------------------------------------------------ yanıt okuma

    /**
     * {@code command_result} alanı etkinleştirmede nesne, kural ekleme/silmede listedir
     * (docs/ryu-deneme-notlari.md 6.2); ikisi de aynı biçimde okunur.
     */
    private List<Map<String, Object>> commandResults(Object value, Response response) {
        if (value == null) {
            return List.of();
        }
        if (value instanceof Map<?, ?>) {
            return asObjectList(List.of(value), response);
        }
        return asObjectList(value, response);
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> asObjectList(Object value, Response response) {
        if (value == null) {
            return List.of();
        }
        if (!(value instanceof List<?> list)) {
            throw new ControllerException("Yanıtta liste bekleniyordu: " + value, response.call());
        }
        List<Map<String, Object>> out = new ArrayList<>(list.size());
        for (Object item : list) {
            if (!(item instanceof Map<?, ?> m)) {
                throw new ControllerException("Yanıtta nesne bekleniyordu: " + item, response.call());
            }
            out.add((Map<String, Object>) m);
        }
        return out;
    }

    static boolean isSuccess(Map<String, Object> result) {
        return "success".equalsIgnoreCase(text(result.get("result")));
    }

    /** {@code "Rule added. : rule_id=3"} → 3. Bulunamazsa {@code null}. */
    static Integer parseRuleId(String details) {
        if (details == null) {
            return null;
        }
        Matcher m = RULE_ID_PATTERN.matcher(details);
        return m.find() ? Integer.valueOf(m.group(1)) : null;
    }

    private static String text(Object value) {
        return value == null ? null : value.toString();
    }

    /** Bir çağrının kaydı ve ayrıştırılmış yanıt gövdesi. */
    private record Response(ControllerCall call, Object body) {
    }
}
