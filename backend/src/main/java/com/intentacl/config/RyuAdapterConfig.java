package com.intentacl.config;

import com.intentacl.adapter.ControllerAdapter;
import com.intentacl.adapter.ControllerCallLog;
import com.intentacl.adapter.ControllerCallStore;
import org.springframework.beans.factory.ObjectProvider;
import com.intentacl.adapter.RyuFirewallAdapter;
import com.intentacl.adapter.RyuProperties;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.core.env.Environment;

import java.time.Duration;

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

    /**
     * Denetleyici çağrılarının kaydı: günlüğe basılır (FR-40) ve kalıcı kayıt varsa {@code uygulama_kaydi}
     * tablosuna da yazılır (FR-41). Kalıcı kayıt da bir {@link ControllerCallLog} olduğu için bu birincildir.
     */
    @Bean
    @Primary
    public ControllerCallLog controllerCallLog(ObjectProvider<ControllerCallStore> store) {
        ControllerCallStore persistent = store.getIfAvailable();
        return persistent == null ? ControllerCallLog.slf4j()
                : ControllerCallLog.all(ControllerCallLog.slf4j(), persistent);
    }

    /**
     * Ayarları tek tek okur. Record'lar değiştirilemez olduğu için
     * {@code Bindable.ofInstance(record)} ile bağlama çalışmaz: Spring o durumda JavaBeanBinder'ı
     * dener, record'un final alanlarına yazamaz ve ayarlar sessizce yok sayılır. Bu yüzden her
     * anahtar ayrı ayrı okunup varsayılanıyla birleştirilir.
     */
    @Bean
    public RyuProperties ryuProperties(Environment environment) {
        Binder binder = Binder.get(environment);
        try {
            return new RyuProperties(
                    binder.bind(PREFIX + ".base-url", String.class)
                            .orElse(RyuProperties.DEFAULT_BASE_URL),
                    binder.bind(PREFIX + ".switch-id", String.class)
                            .orElse(RyuProperties.ALL_SWITCHES),
                    binder.bind(PREFIX + ".timeout", Duration.class)
                            .orElse(RyuProperties.DEFAULT_TIMEOUT));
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
