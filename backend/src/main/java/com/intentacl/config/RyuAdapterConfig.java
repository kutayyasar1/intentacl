package com.intentacl.config;

import com.intentacl.adapter.ControllerAdapter;
import com.intentacl.adapter.ControllerCallLog;
import com.intentacl.adapter.RyuFirewallAdapter;
import com.intentacl.adapter.RyuProperties;
import org.springframework.boot.context.properties.bind.Bindable;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;

/**
 * Ryu bağdaştırıcısını (YB-12) Spring bileşeni olarak sunar.
 *
 * <p>Ayarlar {@code application.properties} dosyasından okunur:
 * <pre>
 * intentacl.ryu.base-url=http://localhost:8080
 * intentacl.ryu.switch-id=all
 * intentacl.ryu.timeout=10s
 * </pre>
 * Verilmeyen değerler {@link RyuProperties#DEFAULTS} içindeki varsayılanları alır.
 * Geçersiz bir değer yazılırsa uygulama açılışta durur.
 */
@Configuration(proxyBeanMethods = false)
public class RyuAdapterConfig {

    static final String PREFIX = "intentacl.ryu";

    /** Denetleyici çağrılarının kaydı. Denetim kaydı birimi (YB-15) gelince burası değişecek. */
    @Bean
    public ControllerCallLog controllerCallLog() {
        return ControllerCallLog.slf4j();
    }

    @Bean
    public RyuProperties ryuProperties(Environment environment) {
        try {
            return Binder.get(environment)
                    .bind(PREFIX, Bindable.ofInstance(RyuProperties.DEFAULTS))
                    .orElse(RyuProperties.DEFAULTS);
        } catch (RuntimeException e) {
            throw new IllegalStateException(
                    PREFIX + " ayarları okunamadı: " + e.getMessage(), e);
        }
    }

    @Bean
    public ControllerAdapter controllerAdapter(RyuProperties properties, ControllerCallLog callLog) {
        return new RyuFirewallAdapter(properties, callLog);
    }
}
