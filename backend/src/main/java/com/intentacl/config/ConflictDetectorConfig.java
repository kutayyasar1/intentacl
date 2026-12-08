package com.intentacl.config;

import com.intentacl.conflict.ConflictDetector;
import com.intentacl.conflict.ConflictType;
import com.intentacl.conflict.Severity;
import org.springframework.boot.context.properties.bind.Bindable;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;

import java.util.Arrays;
import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;

/**
 * Çakışma denetleyicisini (core modülü, YB-09) Spring bileşeni olarak sunar.
 *
 * <p>Ciddiyetler varsayılan olarak SRS Çizelge 2.9'daki değerlerdir. SDD 5.5'e göre yapılandırma
 * dosyasından değiştirilebilir:
 * <pre>
 * intentacl.conflict.severity.CORRELATION=BLOCKING
 * </pre>
 * Anahtar {@link ConflictType}, değer {@link Severity} adıdır (büyük/küçük harf fark etmez).
 */
@Configuration(proxyBeanMethods = false)
public class ConflictDetectorConfig {

    static final String SEVERITY_PREFIX = "intentacl.conflict.severity";

    @Bean
    public ConflictDetector conflictDetector(Environment environment) {
        Map<String, String> raw = Binder.get(environment)
                .bind(SEVERITY_PREFIX, Bindable.mapOf(String.class, String.class))
                .orElse(Map.of());
        return ConflictDetector.withDefaults(parseSeverityOverrides(raw));
    }

    static Map<ConflictType, Severity> parseSeverityOverrides(Map<String, String> raw) {
        Map<ConflictType, Severity> result = new EnumMap<>(ConflictType.class);
        raw.forEach((key, value) -> result.put(
                parseEnum(ConflictType.class, key, "çakışma türü"),
                parseEnum(Severity.class, value, "ciddiyet")));
        return result;
    }

    private static <E extends Enum<E>> E parseEnum(Class<E> type, String text, String what) {
        String normalized = text.trim().replace('-', '_').toUpperCase(Locale.ROOT);
        try {
            return Enum.valueOf(type, normalized);
        } catch (IllegalArgumentException e) {
            throw new IllegalStateException(SEVERITY_PREFIX + " ayarında geçersiz " + what + ": \"" + text
                    + "\". Geçerli değerler: " + Arrays.toString(type.getEnumConstants()), e);
        }
    }
}
