package com.intentacl.validation;

import java.util.Objects;

/**
 * Tek bir doğrulama bulgusu.
 *
 * @param severity ciddiyet
 * @param code     bulgu türü
 * @param path     ilgili alanın yolu (ör. "kurallar[0].hedef_port"); kök için "$"
 * @param value    soruna yol açan değer (ör. bilinmeyen ad); yoksa boş metin
 * @param message  okunabilir açıklama; LLM'e geri bildirim ve arayüzde gösterim için
 */
public record ValidationIssue(IssueSeverity severity, IssueCode code, String path, String value, String message) {

    public ValidationIssue {
        Objects.requireNonNull(severity);
        Objects.requireNonNull(code);
        Objects.requireNonNull(path);
        value = value == null ? "" : value;
        Objects.requireNonNull(message);
    }

    static ValidationIssue error(IssueCode code, String path, String value, String message) {
        return new ValidationIssue(IssueSeverity.ERROR, code, path, value, message);
    }

    static ValidationIssue warning(IssueCode code, String path, String value, String message) {
        return new ValidationIssue(IssueSeverity.WARNING, code, path, value, message);
    }

    public boolean isError() {
        return severity == IssueSeverity.ERROR;
    }

    @Override
    public String toString() {
        return severity + " " + code + " " + path + ": " + message;
    }
}
