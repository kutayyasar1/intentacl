package com.intentacl.llm;

import java.time.Instant;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.List;
import java.util.Objects;

/**
 * Bir LLM sağlayıcısının ortak arayüzü (YB-06).
 *
 * <p>SDD Çizelge 3.1: "LLM erişimi, ortak bir arayüz arkasında Ollama ve OpenAI uyumlu API için
 * iki sağlayıcıyla yapılacaktır. Böylece yerel ve bulut modeller aynı akışta karşılaştırılabilir."
 * Çeviri hizmeti (YB-07) yalnızca bu arayüzü tanır; sağlayıcı değiştirmek için çeviri kodunda
 * değişiklik gerekmez (SRS FR-08, NFR-MNT-02).
 */
public interface LlmProvider {

    /** Sağlayıcının adı; günlüklerde ve çeviri denemesi kaydında görünür (SRS FR-13). */
    String name();

    /** Çağrıların gönderildiği model adı. */
    String model();

    /**
     * İstemi modele gönderir ve ham yanıtı döndürür.
     *
     * @throws LlmException sağlayıcıya ulaşılamazsa veya yanıt kullanılabilir değilse
     */
    LlmResponse complete(LlmRequest request);

    /**
     * Sağlayıcıda kullanılabilen modellerin adları (ayarlar ekranında model seçmek için, UI-10).
     *
     * @throws LlmException sağlayıcıya ulaşılamazsa ya da liste desteklenmiyorsa
     */
    default List<String> availableModels() {
        throw LlmException.badResponse(name() + " sağlayıcısı model listesi vermiyor", 0);
    }

    /**
     * Verilen ayarlara uygun sağlayıcıyı kurar.
     *
     * @throws IllegalStateException {@code openai} seçilmiş ama API anahtarı ortam değişkeni boşsa
     */
    static LlmProvider of(LlmProperties properties) {
        Objects.requireNonNull(properties, "properties");
        if (properties.isOllama()) {
            return new OllamaProvider(properties);
        }
        String key = System.getenv(properties.apiKeyEnv());
        if (key == null || key.isBlank()) {
            throw new IllegalStateException(
                    "API anahtarı bulunamadı: " + properties.apiKeyEnv() + " ortam değişkeni tanımlı değil. "
                            + "Yerel model için intentacl.llm.provider=" + LlmProperties.OLLAMA + " yapın.");
        }
        return new OpenAiCompatibleProvider(properties, key);
    }

    /** Testler ve deneme araçları için: sıradaki hazır yanıtları döndürür. */
    static Scripted scripted(String... replies) {
        return new Scripted(List.of(replies));
    }

    static Scripted scripted(List<String> replies) {
        return new Scripted(replies);
    }

    /**
     * Ağa çıkmayan sağlayıcı: kendisine verilen yanıtları sırayla döndürür ve aldığı istemleri
     * kaydeder. Çeviri hizmetinin yeniden deneme davranışını sınamak için kullanılır.
     *
     * <p>Yanıt yerine {@link LlmException} attırmak için listeye {@link #FAIL_UNREACHABLE} veya
     * {@link #FAIL_BAD_RESPONSE} değerini koyun.
     */
    final class Scripted implements LlmProvider {

        /** Bu değer sıraya konduğunda sağlayıcı "ulaşılamıyor" hatası atar. */
        public static final String FAIL_UNREACHABLE = "\u0000ulasilamiyor";

        /** Bu değer sıraya konduğunda sağlayıcı "geçersiz yanıt" hatası atar. */
        public static final String FAIL_BAD_RESPONSE = "\u0000gecersiz";

        private final Deque<String> replies = new ArrayDeque<>();
        private final List<LlmRequest> received = Collections.synchronizedList(new ArrayList<>());
        private String model = "sahte-model";

        private Scripted(List<String> replies) {
            this.replies.addAll(replies);
        }

        public Scripted withModel(String name) {
            this.model = Objects.requireNonNull(name, "name");
            return this;
        }

        /** Sıraya yeni yanıtlar ekler. */
        public Scripted enqueue(String... items) {
            replies.addAll(List.of(items));
            return this;
        }

        @Override
        public String name() {
            return "sahte";
        }

        @Override
        public String model() {
            return model;
        }

        @Override
        public LlmResponse complete(LlmRequest request) {
            received.add(Objects.requireNonNull(request, "request"));
            String reply = replies.poll();
            if (reply == null) {
                throw LlmException.badResponse(
                        "Sahte sağlayıcıda bu çağrı için hazır yanıt yok (çağrı " + received.size() + ")", 0);
            }
            if (FAIL_UNREACHABLE.equals(reply)) {
                throw LlmException.unreachable("Sahte sağlayıcı: ulaşılamıyor", null);
            }
            if (FAIL_BAD_RESPONSE.equals(reply)) {
                throw LlmException.badResponse("Sahte sağlayıcı: geçersiz yanıt", 500);
            }
            return new LlmResponse(reply, model, request.length() / 4, reply.length() / 4, 1, Instant.now());
        }

        /** Alınan istemler, alındıkları sırayla. */
        public List<LlmRequest> received() {
            synchronized (received) {
                return List.copyOf(received);
            }
        }

        /** Yapılan çağrı sayısı. */
        public int callCount() {
            return received().size();
        }

        /** Kullanılmadan kalan hazır yanıt sayısı. */
        public int pendingReplies() {
            return replies.size();
        }
    }
}
