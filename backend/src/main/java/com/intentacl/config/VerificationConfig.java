package com.intentacl.config;

import com.intentacl.persistence.JdbcVerificationStore;
import com.intentacl.verification.HttpAgentClient;
import com.intentacl.verification.InMemoryVerificationStore;
import com.intentacl.verification.VerificationService;
import com.intentacl.verification.VerificationStore;
import com.intentacl.workflow.IntentWorkflowService;
import java.time.Clock;
import java.time.Duration;
import javax.sql.DataSource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;

/**
 * Ağ doğrulaması (YB-13). {@code intentacl.verification.agent-url} boşsa doğrulama kapalıdır; kümeler yine
 * uygulanır, yalnızca doğrulanmaz. Ajan Mininet'in çalıştığı sanal makinededir (YB-14, {@code agent/}).
 */
@Configuration
public class VerificationConfig {

    private static final Logger LOG = LoggerFactory.getLogger(VerificationConfig.class);

    static final String AGENT_URL = "intentacl.verification.agent-url";
    static final String TIMEOUT = "intentacl.verification.timeout";
    static final Duration DEFAULT_TIMEOUT = Duration.ofSeconds(15);

    @Bean
    public VerificationStore verificationStore(Environment environment, ObjectProvider<DataSource> dataSource) {
        Binder binder = Binder.get(environment);
        String store = binder.bind(WorkflowConfig.STORE, String.class).orElse("jdbc").strip();
        return switch (store) {
            case "jdbc" -> new JdbcVerificationStore(dataSource.getObject());
            case "memory" -> new InMemoryVerificationStore();
            default -> throw new IllegalStateException(WorkflowConfig.STORE + " ayarı \"jdbc\" ya da \"memory\" olmalı: \""
                    + store + "\"");
        };
    }

    @Bean
    public VerificationService verificationService(IntentWorkflowService workflow, VerificationStore store,
                                                   Environment environment) {
        Binder binder = Binder.get(environment);
        String url = binder.bind(AGENT_URL, String.class).orElse("").strip();
        Duration timeout = binder.bind(TIMEOUT, Duration.class).orElse(DEFAULT_TIMEOUT);
        HttpAgentClient agent = null;
        if (url.isEmpty()) {
            LOG.info("Ağ doğrulaması kapalı ({} boş)", AGENT_URL);
        } else {
            agent = new HttpAgentClient(url, timeout);
            LOG.info("Ağ doğrulaması açık: ajan {}", agent.baseUrl());
        }
        // Yanıt vermeyen ajan, onaydan sonraki doğrulamayı (ve onay yanıtını) dakikalarca bekletmesin
        Duration max = timeout.multipliedBy(4).compareTo(VerificationService.DEFAULT_MAX_DURATION) > 0
                ? timeout.multipliedBy(4) : VerificationService.DEFAULT_MAX_DURATION;
        return new VerificationService(workflow, agent, store, Clock.systemUTC(), max);
    }
}
