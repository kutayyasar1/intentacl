package com.intentacl.config;

import com.intentacl.conflict.ConflictContext;
import com.intentacl.conflict.ConflictDetector;
import com.intentacl.conflict.ConflictReport;
import com.intentacl.conflict.ConflictType;
import com.intentacl.conflict.Severity;
import com.intentacl.rule.AclRule;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Backend'in core modülündeki çakışma denetleyicisini bir Spring bileşeni olarak kullanabildiğini
 * ve ciddiyetlerin yapılandırmadan okunduğunu doğrular.
 */
class ConflictDetectorConfigTest {

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withUserConfiguration(ConflictDetectorConfig.class);

    // SRS Çizelge 3.1, satır 4: korelasyon (varsayılan ciddiyet: uyarı)
    private static final ConflictContext CORRELATION = ConflictContext.of(
            List.of(AclRule.of("a1", 2000, "ret", "10.0.3.0/24", "any", "any", "any")),
            List.of(AclRule.of("c1", 2500, "izin", "10.0.0.0/16", "10.0.1.10/32", "tcp", "80")));

    @Test
    void detectorBeanUsesDefaultSeverities() {
        runner.run(context -> {
            ConflictReport report = context.getBean(ConflictDetector.class).detect(CORRELATION);
            assertThat(report.conflicts()).singleElement()
                    .satisfies(c -> {
                        assertThat(c.type()).isEqualTo(ConflictType.CORRELATION);
                        assertThat(c.severity()).isEqualTo(Severity.WARNING);
                    });
        });
    }

    @Test
    void severityCanBeOverriddenFromProperties() {
        runner.withPropertyValues("intentacl.conflict.severity.CORRELATION=blocking").run(context -> {
            ConflictReport report = context.getBean(ConflictDetector.class).detect(CORRELATION);
            assertThat(report.conflicts()).singleElement()
                    .satisfies(c -> assertThat(c.severity()).isEqualTo(Severity.BLOCKING));
            assertThat(report.hasBlocking()).isTrue();
        });
    }

    @Test
    void invalidSeveritySettingFailsAtStartup() {
        runner.withPropertyValues("intentacl.conflict.severity.CORRELATION=cok-onemli").run(context -> {
            assertThat(context).hasFailed();
            assertThat(context.getStartupFailure()).hasStackTraceContaining("geçersiz ciddiyet: \"cok-onemli\"");
        });
    }
}
