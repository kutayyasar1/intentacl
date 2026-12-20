package com.intentacl.translation;

import com.intentacl.context.Inventory;
import com.intentacl.llm.LlmException;
import com.intentacl.llm.LlmProperties;
import com.intentacl.llm.LlmProvider;
import com.intentacl.llm.LlmRequest;
import com.intentacl.llm.LlmResponse;
import com.intentacl.validation.IrValidator;
import com.intentacl.validation.SelfConsistency;
import com.intentacl.validation.ValidationIssue;
import com.intentacl.validation.ValidationResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Çeviri hizmeti (YB-07): bir niyet metnini doğrulanmış aday kurallara çevirir.
 *
 * <p>Akış (SDD 5.3):
 * <ol>
 *   <li>İstem kurulur ({@link PromptTemplate}): envanter adları, aktif kurallar, niyet.</li>
 *   <li>LLM sağlayıcısı çağrılır (YB-06).</li>
 *   <li>Ham çıktıdan JSON ayıklanır ({@link JsonExtractor}).</li>
 *   <li>Çıktı şema ve anlam doğrulamasından geçirilir (YB-08).</li>
 *   <li>Doğrulama başarısızsa hata özeti isteme eklenip <b>en fazla iki kez</b> yeniden denenir
 *       (SRS FR-10). Model niyeti belirsiz bulduysa ya da envanterde olmayan bir ad kullandıysa
 *       yeniden denenmez; kullanıcıya soru sorulur (SRS FR-11, SDD Çizelge 4.2).</li>
 * </ol>
 *
 * <p>Her deneme {@link TranslationAttempt} olarak kaydedilir (SRS FR-13). Hizmet ağa hiçbir şey
 * yazmaz: ürettiği kurallar çakışma denetimine ve uzman onayına gider (SRS FR-22).
 */
public class TranslationService {

    private static final Logger LOG = LoggerFactory.getLogger(TranslationService.class);

    /** JSON ayıklanamadığında modele gönderilen hata özeti (SRS FR-10). */
    static final String PARSE_FEEDBACK =
            "Önceki yanıtında geçerli bir JSON nesnesi bulunamadı. Yalnızca tek bir JSON nesnesi "
                    + "döndür; açıklama, giriş cümlesi ya da markdown kod çiti ekleme.";

    private final IrValidator validator;
    /** Sağlayıcı ve ayarları; ayarlar ekranından değiştirilebilir (UI-10). Her çeviri başında bir kez okunur. */
    private volatile Engine engine;

    /** Birlikte değişen sağlayıcı ve ayarlar. */
    public record Engine(LlmProvider provider, LlmProperties properties) {
        public Engine {
            Objects.requireNonNull(provider, "provider");
            Objects.requireNonNull(properties, "properties");
        }
    }
    private final ObjectMapper json = JsonMapper.builder().build();

    public TranslationService(LlmProvider provider, IrValidator validator, LlmProperties properties) {
        this.validator = Objects.requireNonNull(validator, "validator");
        this.engine = new Engine(provider, properties);
    }

    /** Varsayılan doğrulayıcıyla kurar. */
    public TranslationService(LlmProvider provider, LlmProperties properties) {
        this(provider, new IrValidator(), properties);
    }

    /**
     * Niyeti aday kurallara çevirir.
     *
     * @param intent      kullanıcının niyet metni
     * @param inventory   ağ envanteri
     * @param activeRules ağdaki aktif kurallar (ara temsil biçiminde); silme niyetlerinde
     *                    kaldırılacak kuralın bulunabilmesi için gerekir (SRS FR-14)
     */
    public TranslationResult translate(String intent, Inventory inventory,
                                       List<Map<String, Object>> activeRules) {
        return translate(intent, inventory, activeRules, "");
    }

    /**
     * Uzmanın düzeltme isteğiyle yeniden çeviri (SRS FR-30). {@code expertFeedback} her denemenin
     * istemine eklenir; şema hatasıyla yeniden denenirse hatanın özeti de ardına eklenir. Boşsa
     * {@link #translate(String, Inventory, List)} ile aynıdır (istem değişmez).
     *
     * @param expertFeedback önceki öneriyi ve uzmanın gerekçesini anlatan metin
     */
    public TranslationResult translate(String intent, Inventory inventory,
                                       List<Map<String, Object>> activeRules, String expertFeedback) {
        Objects.requireNonNull(intent, "intent");
        Objects.requireNonNull(inventory, "inventory");
        if (intent.isBlank()) {
            throw new IllegalArgumentException("niyet metni boş olamaz");
        }
        String expert = expertFeedback == null ? "" : expertFeedback.strip();

        List<TranslationAttempt> attempts = new ArrayList<>();
        String feedback = "";
        Engine eng = engine; // çeviri sürerken model değiştirilse de bu çeviri tek modelle biter

        for (int number = 1; number <= eng.properties().maxAttempts(); number++) {
            String combined = expert.isEmpty() ? feedback
                    : feedback.isEmpty() ? expert : expert + "\n\n" + feedback;
            LlmRequest request = PromptTemplate.request(intent, inventory, activeRules, combined);

            LlmResponse response;
            try {
                response = eng.provider().complete(request);
            } catch (LlmException e) {
                // Sağlayıcı hatası yeniden denenmez: FR-10 yalnızca şema hatasında yeniden deneme
                // ister, ulaşılamayan bir sağlayıcı ya da kota hatası aynı istemle düzelmez.
                attempts.add(attempt(eng, number, "", 0, 0, 0,
                        TranslationAttempt.Status.PROVIDER_ERROR, List.of(e.getMessage())));
                LOG.warn("Çeviri sağlayıcı hatasıyla durdu: {}", e.getMessage());
                return new TranslationResult(TranslationResult.Outcome.FAILED, List.of(), null, attempts);
            }

            Optional<String> extracted = JsonExtractor.extract(response.text());
            if (extracted.isEmpty()) {
                attempts.add(fromResponse(eng, number, response, TranslationAttempt.Status.PARSE_ERROR,
                        List.of("Yanıtta dengeli bir JSON nesnesi bulunamadı")));
                feedback = PARSE_FEEDBACK;
                continue;
            }

            Object parsed;
            try {
                parsed = json.readValue(extracted.get(), Object.class);
            } catch (JacksonException e) {
                attempts.add(fromResponse(eng, number, response, TranslationAttempt.Status.PARSE_ERROR,
                        List.of("JSON ayrıştırılamadı: " + e.getMessage())));
                feedback = PARSE_FEEDBACK;
                continue;
            }

            ValidationResult validation = validator.validate(parsed, inventory, activeRules);
            switch (validation.outcome()) {
                case VALID -> {
                    // Kendi kuralları birbirini gölgeleyen çeviri, hak varsa nedeniyle yeniden istenir
                    List<SelfConsistency.Problem> found = SelfConsistency.find(validation.rules(),
                            validator.remainingActive(validation, inventory, activeRules));
                    List<String> clashes = found.stream().map(SelfConsistency.Problem::message).toList();
                    if (!clashes.isEmpty() && number < eng.properties().maxAttempts()) {
                        attempts.add(fromResponse(eng, number, response, TranslationAttempt.Status.VALIDATION_ERROR,
                                clashes));
                        feedback = SelfConsistency.feedbackForLlm(found);
                        continue;
                    }
                    attempts.add(fromResponse(eng, number, response, TranslationAttempt.Status.OK, clashes));
                    LOG.debug("Niyet {} denemede çevrildi, {} kural", number, validation.rules().size());
                    return new TranslationResult(TranslationResult.Outcome.TRANSLATED,
                            validation.rules(), null, attempts);
                }
                case AMBIGUOUS -> {
                    attempts.add(fromResponse(eng, number, response, TranslationAttempt.Status.AMBIGUOUS, List.of()));
                    return new TranslationResult(TranslationResult.Outcome.AMBIGUOUS,
                            List.of(), validation.question(), attempts);
                }
                case INVALID -> {
                    // Envanterde olmayan ad yeniden denemeyle düzelmez; kullanıcıya sorulur
                    // (SDD Çizelge 4.2).
                    Optional<String> question = validation.unknownNameQuestion();
                    if (question.isPresent()) {
                        attempts.add(fromResponse(eng, number, response, TranslationAttempt.Status.AMBIGUOUS,
                                messages(validation)));
                        return new TranslationResult(TranslationResult.Outcome.AMBIGUOUS,
                                List.of(), question.get(), attempts);
                    }
                    attempts.add(fromResponse(eng, number, response, TranslationAttempt.Status.VALIDATION_ERROR,
                            messages(validation)));
                    feedback = validation.feedbackForLlm();
                }
            }
        }

        LOG.warn("Niyet {} denemede çevrilemedi", attempts.size());
        return new TranslationResult(TranslationResult.Outcome.FAILED, List.of(), null, attempts);
    }

    /** Aktif kural verilmeden çeviri; ekleme niyetleri için kısayol. */
    public TranslationResult translate(String intent, Inventory inventory) {
        return translate(intent, inventory, List.of());
    }

    public LlmProvider provider() {
        return engine.provider();
    }

    public LlmProperties properties() {
        return engine.properties();
    }

    /** Sağlayıcıyı ve ayarları değiştirir; süren çeviriler eskisiyle biter (UI-10). */
    public void reconfigure(LlmProvider provider, LlmProperties properties) {
        this.engine = new Engine(provider, properties);
    }

    private static List<String> messages(ValidationResult validation) {
        return validation.errors().stream().map(ValidationIssue::message).toList();
    }

    private TranslationAttempt fromResponse(Engine eng, int number, LlmResponse response,
                                            TranslationAttempt.Status status, List<String> errors) {
        return attempt(eng, number, response.text(), response.durationMillis(), response.promptTokens(),
                response.completionTokens(), status, errors);
    }

    private TranslationAttempt attempt(Engine eng, int number, String raw, long millis, int promptTokens,
                                       int completionTokens, TranslationAttempt.Status status,
                                       List<String> errors) {
        return new TranslationAttempt(number, eng.provider().name(), eng.provider().model(), PromptTemplate.VERSION,
                raw, millis, promptTokens, completionTokens,
                eng.properties().estimatedCost(promptTokens + completionTokens), status, errors, Instant.now());
    }
}
