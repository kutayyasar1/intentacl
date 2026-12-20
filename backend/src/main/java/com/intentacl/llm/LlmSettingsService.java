package com.intentacl.llm;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Model ayarlarının arayüzden değiştirilmesi (UI-10, SRS FR-08: yeni bir model kod değişikliği olmadan
 * tanımlanır, artık yeniden başlatmadan da).
 *
 * <p>Değiştirilebilen: model, sıcaklık, yeniden deneme sayısı, zaman aşımı. Sağlayıcı ve adres
 * {@code application.properties} dosyasından gelir ve burada değişmez: OpenAI uyumlu sağlayıcıda API
 * anahtarı o adrese gönderilir, adresi arayüzden değiştirmek anahtarı başka bir sunucuya yollatabilirdi.
 *
 * <p>Her kayıt yeni bir sürümdür; açılışta son sürüm uygulanır. Yeni ayar hemen sonraki çevirilerde
 * kullanılır; süren bir çeviri eski ayarla biter.
 */
public final class LlmSettingsService {

    /** Model adında izin verilen karakterler (Ollama: {@code qwen2.5:7b-instruct}, {@code library/x:latest}). */
    public static final Pattern MODEL_PATTERN = Pattern.compile("^[A-Za-z0-9][A-Za-z0-9._:/+-]{0,99}$");
    public static final int MAX_TIMEOUT_SECONDS = 600;

    private static final Logger LOG = LoggerFactory.getLogger(LlmSettingsService.class);

    private final LlmProperties fileProperties;
    private final LlmSettingsRepository repository;
    private final Function<LlmProperties, LlmProvider> providers;
    private final BiConsumer<LlmProvider, LlmProperties> apply;
    private final Clock clock;
    private volatile State state;

    /** Geçerli ayarlar ve onları üreten sürüm (dosyadan geliyorsa numarası 0). */
    public record State(LlmProperties properties, LlmSettingsVersion version, LlmProvider provider) {
    }

    /** Kaydedilen değişiklik: yeni durum ve kilit içinde hesaplanmış "önce → sonra" özeti. */
    public record Change(State state, String summary) {
    }

    /**
     * @param providers ayarlardan sağlayıcı kurar (ör. {@link LlmProvider#of})
     * @param apply     yeni sağlayıcıyı ve ayarları çeviri hizmetine verir
     */
    public LlmSettingsService(LlmProperties fileProperties, LlmSettingsRepository repository,
                              Function<LlmProperties, LlmProvider> providers,
                              BiConsumer<LlmProvider, LlmProperties> apply, Clock clock) {
        this.fileProperties = Objects.requireNonNull(fileProperties, "fileProperties");
        this.repository = Objects.requireNonNull(repository, "repository");
        this.providers = Objects.requireNonNull(providers, "providers");
        this.apply = Objects.requireNonNull(apply, "apply");
        this.clock = Objects.requireNonNull(clock, "clock");
        this.state = load(repository.latest().orElse(null), true);
    }

    /**
     * Kayıtlı sürümden geçerli durumu kurar. Kayıt başka bir sağlayıcı için yapılmışsa (dosyadaki sağlayıcı
     * sonradan değiştirildiyse) uygulanmaz: Ollama modeli OpenAI'a gönderilmesin. O durumda dosyadaki ayarlar
     * geçerlidir ama sürüm numarası korunur, böylece sonraki kayıt bunun üzerine yapılabilir.
     */
    private State load(LlmSettingsVersion saved, boolean startup) {
        if (saved == null) {
            return new State(fileProperties, fileVersion(0, Instant.EPOCH, "dosya"), providers.apply(fileProperties));
        }
        if (!saved.provider().equals(fileProperties.provider())) {
            LOG.warn("Model ayarları sürüm #{} {} sağlayıcısı için kaydedilmiş, şimdiki sağlayıcı {}; dosyadaki ayarlar "
                    + "kullanılıyor", saved.id(), saved.provider(), fileProperties.provider());
            LlmProvider provider = providers.apply(fileProperties);
            if (!startup) {
                apply.accept(provider, fileProperties);
            }
            return new State(fileProperties, fileVersion(saved.id(), saved.at(), "dosya (sağlayıcı değişti)"), provider);
        }
        LlmProperties effective = tuned(saved);
        LlmProvider provider = providers.apply(effective);
        apply.accept(provider, effective);
        LOG.info("Model ayarları veritabanından okundu: sürüm #{} ({}, {} tarafından)", saved.id(), saved.model(),
                saved.actor());
        return new State(effective, saved, provider);
    }

    private LlmSettingsVersion fileVersion(long id, Instant at, String actor) {
        return new LlmSettingsVersion(id, at, actor, fileProperties.provider(), fileProperties.model(),
                fileProperties.temperature(), fileProperties.maxRetries(), seconds(fileProperties.timeout()));
    }

    public State state() {
        return state;
    }

    /** Geçerli sağlayıcıdaki modeller. */
    public List<String> availableModels() {
        return state.provider().availableModels();
    }

    /**
     * Ayarları değiştirir.
     *
     * @throws LlmSettingsException.Invalid  değer geçersizse ya da değişiklik yoksa
     * @throws LlmSettingsException.Conflict {@code baseVersion} geçerli sürüm değilse
     */
    public synchronized Change update(String model, double temperature, int maxRetries, int timeoutSeconds,
                                     long baseVersion, String actor) {
        State current = state;
        // Aynı veritabanını kullanan başka bir uygulama yeni bir sürüm kaydettiyse önce onu uygula
        LlmSettingsVersion latest = repository.latest().orElse(null);
        if (latest != null && latest.id() != current.version().id()) {
            current = load(latest, false);
            state = current;
        }
        if (baseVersion != current.version().id()) {
            throw new LlmSettingsException.Conflict("Ayarlar siz düzenlerken değişti (sizin sürümünüz #" + baseVersion
                    + ", geçerli sürüm #" + current.version().id() + "). Sayfayı yenileyip yeniden deneyin.");
        }
        String m = model == null ? "" : model.strip();
        if (!MODEL_PATTERN.matcher(m).matches()) {
            throw new LlmSettingsException.Invalid("Geçersiz model adı: harf ya da rakamla başlamalı; harf, rakam ve "
                    + ". _ : / + - içerebilir; en fazla 100 karakter");
        }
        if (Double.isNaN(temperature)) {
            throw new LlmSettingsException.Invalid("Sıcaklık bir sayı olmalı");
        }
        if (timeoutSeconds < 1 || timeoutSeconds > MAX_TIMEOUT_SECONDS) {
            throw new LlmSettingsException.Invalid("Zaman aşımı 1 ile " + MAX_TIMEOUT_SECONDS + " saniye arasında olmalı");
        }
        LlmSettingsVersion candidate = new LlmSettingsVersion(0, clock.instant(), actor, fileProperties.provider(), m,
                temperature, maxRetries, timeoutSeconds);
        LlmProperties next;
        try {
            next = tuned(candidate);
        } catch (IllegalArgumentException e) {
            throw new LlmSettingsException.Invalid(e.getMessage().replace("intentacl.llm.", ""));
        }
        String summary = summary(current.properties(), next);
        if (summary.isEmpty()) {
            throw new LlmSettingsException.Invalid("Kaydedilecek değişiklik yok.");
        }
        LlmProvider provider;
        try {
            provider = providers.apply(next);
        } catch (IllegalStateException e) {
            throw new LlmSettingsException.Invalid(e.getMessage());
        }
        LlmSettingsVersion saved = repository.append(candidate, baseVersion);
        apply.accept(provider, next);
        state = new State(next, saved, provider);
        LOG.info("Model ayarları değişti: sürüm #{} ({}): {}", saved.id(), actor, summary);
        return new Change(state, summary);
    }

    /** "model: a → b; sıcaklık: 0.0 → 0.2" biçiminde; fark yoksa boş. */
    public static String summary(LlmProperties before, LlmProperties after) {
        List<String> parts = new ArrayList<>();
        if (!before.model().equals(after.model())) {
            parts.add("model: " + before.model() + " → " + after.model());
        }
        if (before.temperature() != after.temperature()) {
            parts.add("sıcaklık: " + before.temperature() + " → " + after.temperature());
        }
        if (before.maxRetries() != after.maxRetries()) {
            parts.add("yeniden deneme: " + before.maxRetries() + " → " + after.maxRetries());
        }
        if (!before.timeout().equals(after.timeout())) {
            parts.add("zaman aşımı: " + seconds(before.timeout()) + " sn → " + seconds(after.timeout()) + " sn");
        }
        return String.join("; ", parts);
    }

    private LlmProperties tuned(LlmSettingsVersion v) {
        return fileProperties.withTuning(v.model(), v.temperature(), v.maxRetries(), Duration.ofSeconds(v.timeoutSeconds()));
    }

    static int seconds(Duration d) {
        return (int) Math.max(1, Math.min(Integer.MAX_VALUE, d.toSeconds()));
    }
}
