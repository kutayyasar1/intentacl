package com.intentacl.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import com.intentacl.persistence.JdbcVerificationStore;
import com.intentacl.verification.InMemoryVerificationStore;
import com.intentacl.verification.VerificationService;
import com.intentacl.verification.VerificationStore;
import com.intentacl.workflow.IntentWorkflowService;
import javax.sql.DataSource;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

/** Ağ doğrulamasının yapılandırmadan kurulması (YB-13). */
class VerificationConfigTest {

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withUserConfiguration(VerificationConfig.class)
            .withBean(IntentWorkflowService.class, () -> mock(IntentWorkflowService.class))
            .withBean(DataSource.class, com.intentacl.persistence.TestDatabases::fresh);

    @Test
    @DisplayName("Ajan adresi verilmezse doğrulama kapalıdır; kayıt veritabanındadır")
    void offByDefault() {
        runner.run(context -> {
            assertThat(context.getBean(VerificationService.class).enabled()).isFalse();
            assertThat(context.getBean(VerificationStore.class)).isInstanceOf(JdbcVerificationStore.class);
        });
    }

    @Test
    @DisplayName("Ajan adresi verilince doğrulama açılır; bellek kaydı seçilebilir")
    void onWithAnAgentUrl() {
        runner.withPropertyValues("intentacl.verification.agent-url= http://127.0.0.1:8000/ ",
                "intentacl.verification.timeout=3s", "intentacl.store=memory").run(context -> {
                    assertThat(context.getBean(VerificationService.class).enabled()).isTrue();
                    assertThat(context.getBean(VerificationStore.class)).isInstanceOf(InMemoryVerificationStore.class);
                });
    }

    @Test
    @DisplayName("Geçersiz kayıt türü ve ajan adresi açılışı durdurur")
    void invalidSettingsFail() {
        runner.withPropertyValues("intentacl.store=dosya").run(context -> assertThat(context).hasFailed());
        runner.withPropertyValues("intentacl.verification.agent-url=ftp://ajan").run(context ->
                assertThat(context).hasFailed());
    }
}
