package com.intentacl.verification;

/** Doğrulama yapılamadı. */
public class VerificationException extends RuntimeException {

    public VerificationException(String message) {
        super(message);
    }

    public VerificationException(String message, Throwable cause) {
        super(message, cause);
    }

    /** Doğrulama ajanı ayarlanmamış ({@code intentacl.verification.agent-url} boş). */
    public static final class Disabled extends VerificationException {
        public Disabled() {
            super("Doğrulama ajanı ayarlanmamış (intentacl.verification.agent-url); ağ doğrulaması kapalı");
        }
    }

    /** Ajana ulaşılamadı ya da anlaşılmayan yanıt verdi. */
    public static final class AgentUnavailable extends VerificationException {
        public AgentUnavailable(String message, Throwable cause) {
            super(message, cause);
        }
    }

    /** Küme doğrulanabilecek durumda değil (yalnızca uygulanmış kümeler doğrulanır). */
    public static final class NotApplicable extends VerificationException {
        public NotApplicable(String message) {
            super(message);
        }
    }
}
