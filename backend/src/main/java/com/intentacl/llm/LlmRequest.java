package com.intentacl.llm;

import java.util.Objects;

/**
 * LLM'e gönderilen tek bir istem. Sistem iletisi davranışı, kullanıcı iletisi ise niyeti ve
 * bağlamı taşır (SDD 5.3).
 *
 * @param system sistem iletisi; boş olamaz
 * @param user   kullanıcı iletisi; boş olamaz
 */
public record LlmRequest(String system, String user) {

    public LlmRequest {
        Objects.requireNonNull(system, "system");
        Objects.requireNonNull(user, "user");
        if (system.isBlank()) {
            throw new IllegalArgumentException("sistem iletisi boş olamaz");
        }
        if (user.isBlank()) {
            throw new IllegalArgumentException("kullanıcı iletisi boş olamaz");
        }
    }

    /** İstemin toplam karakter sayısı; günlük ve raporlarda kullanılır. */
    public int length() {
        return system.length() + user.length();
    }
}
