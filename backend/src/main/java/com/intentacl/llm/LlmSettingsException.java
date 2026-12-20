package com.intentacl.llm;

/** Model ayarı değişikliğinin reddedilme nedenleri (UI-10). */
public abstract class LlmSettingsException extends RuntimeException {

    protected LlmSettingsException(String message) {
        super(message);
    }

    /** Geçersiz değer ya da değişiklik yok. */
    public static final class Invalid extends LlmSettingsException {
        public Invalid(String message) {
            super(message);
        }
    }

    /** Değişiklik eski bir sürümün üzerine yapılmak istendi. */
    public static final class Conflict extends LlmSettingsException {
        public Conflict(String message) {
            super(message);
        }
    }
}
