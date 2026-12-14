package com.intentacl.llm;

/**
 * LLM sağlayıcısına yapılan çağrı başarısız olduğunda atılır.
 *
 * <p>{@link #reachable()} sağlayıcıya hiç ulaşılamadığını (bağlantı kurulamadı, zaman aşımı) mı
 * yoksa ulaşılıp hata yanıtı mı alındığını ayırır. Çeviri hizmeti bu ayrımı kullanıcıya
 * gösterilecek iletiyi seçmek için kullanır: ulaşılamayan yerel bir Ollama için yapılacak şey,
 * kota hatası veren bir bulut sağlayıcısı için yapılacak şeyden farklıdır.
 */
public class LlmException extends RuntimeException {

    private final boolean reachable;
    private final int httpStatus;

    public LlmException(String message, boolean reachable, int httpStatus, Throwable cause) {
        super(message, cause);
        this.reachable = reachable;
        this.httpStatus = httpStatus;
    }

    /** Sağlayıcıya ulaşılamadığında: bağlantı kurulamadı veya zaman aşımına uğradı. */
    public static LlmException unreachable(String message, Throwable cause) {
        return new LlmException(message, false, 0, cause);
    }

    /** Sağlayıcı yanıt verdi ama yanıt kullanılabilir değil. */
    public static LlmException badResponse(String message, int httpStatus) {
        return new LlmException(message, true, httpStatus, null);
    }

    public boolean reachable() {
        return reachable;
    }

    /** HTTP durum kodu; yanıt alınamadıysa 0. */
    public int httpStatus() {
        return httpStatus;
    }
}
