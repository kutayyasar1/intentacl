package com.intentacl.config;

import com.intentacl.adapter.ControllerAdapter;
import com.intentacl.adapter.ControllerCall;
import com.intentacl.adapter.ControllerCallLog;
import com.intentacl.adapter.ControllerCallStore;
import com.intentacl.adapter.InMemoryControllerCallStore;
import com.intentacl.adapter.RyuProperties;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Ryu bağdaştırıcısının yapılandırmadan kurulması.
 *
 * <p>Gerileme sınaması: ayarlar bir dönem sessizce yok sayılıyordu. Bağlama
 * {@code Bindable.ofInstance(record)} ile yapıldığında Spring, değiştirilemez record'un final
 * alanlarına yazamadığı için hiçbir ayarı uygulamıyor, {@code orElse} de varsayılanı geri
 * veriyordu; {@code intentacl.ryu.base-url} varsayılanla aynı olduğu için hata gözden kaçmıştı.
 * Bu test ayarların gerçekten uygulandığını doğrular.
 */
class RyuAdapterConfigTest {

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withUserConfiguration(RyuAdapterConfig.class);

    @Test
    @DisplayName("Kalıcı çağrı kaydı varsa çağrılar hem günlüğe hem kayda yazılır (FR-41)")
    void callsGoToThePersistentStoreWhenThereIsOne() {
        runner.withBean(ControllerCallStore.class, InMemoryControllerCallStore::new).run(context -> {
            ControllerCallStore store = context.getBean(ControllerCallStore.class);
            context.getBean(ControllerCallLog.class).record(new ControllerCall("ryu", "all", "POST", "/firewall/rules/all",
                    "", 200, "", true, "", 1, java.time.Instant.now()));
            assertThat(store.find(null, null, 5)).hasSize(1);
        });
    }

    @Test
    @DisplayName("Ayar verilmezse SRS COM-05 varsayılanları kullanılır")
    void defaultsAreUsedWhenNothingIsConfigured() {
        runner.run(context -> {
            RyuProperties properties = context.getBean(RyuProperties.class);
            assertThat(properties.baseUrl()).isEqualTo(RyuProperties.DEFAULT_BASE_URL);
            assertThat(properties.switchId()).isEqualTo(RyuProperties.ALL_SWITCHES);
            assertThat(properties.timeout()).isEqualTo(Duration.ofSeconds(10));
            assertThat(context.getBean(ControllerAdapter.class)).isNotNull();
            assertThat(context.getBean(ControllerCallLog.class)).isNotNull();
        });
    }

    @Test
    @DisplayName("Adres, anahtar ve zaman aşımı ayarlardan gerçekten okunur")
    void propertiesAreActuallyBound() {
        runner.withPropertyValues(
                "intentacl.ryu.base-url=http://127.0.0.1:9999",
                "intentacl.ryu.switch-id=0000000000000001",
                "intentacl.ryu.timeout=3s").run(context -> {
            RyuProperties properties = context.getBean(RyuProperties.class);
            assertThat(properties.baseUrl()).isEqualTo("http://127.0.0.1:9999");
            assertThat(properties.switchId()).isEqualTo("0000000000000001");
            assertThat(properties.timeout()).isEqualTo(Duration.ofSeconds(3));
        });
    }

    @Test
    @DisplayName("Sondaki eğik çizgi atılır")
    void trailingSlashIsRemoved() {
        runner.withPropertyValues("intentacl.ryu.base-url=http://ryu.local:8080/").run(context ->
                assertThat(context.getBean(RyuProperties.class).baseUrl())
                        .isEqualTo("http://ryu.local:8080"));
    }

    @Test
    @DisplayName("Geçersiz zaman aşımı açılışı durdurur")
    void invalidTimeoutFailsStartup() {
        runner.withPropertyValues("intentacl.ryu.timeout=0s")
                .run(context -> assertThat(context).hasFailed());
    }
}
