package com.intentacl.config;

import com.intentacl.adapter.ControllerAdapter;
import com.intentacl.conflict.ConflictDetector;
import com.intentacl.context.NetworkContext;
import com.intentacl.translation.TranslationService;
import com.intentacl.workflow.ChangeSetRepository;
import com.intentacl.workflow.InMemoryChangeSetRepository;
import com.intentacl.workflow.IntentWorkflowService;
import java.nio.file.Path;
import java.time.Clock;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;

/**
 * Ağ bağlamını (YB-05) ve iş akışı yöneticisini (YB-04) Spring bileşeni olarak sunar.
 *
 * <pre>
 * intentacl.context.inventory-file=../datasets/envanter.json
 * intentacl.context.protected-flows-file=../datasets/korunan-akislar.json
 * </pre>
 * Yollar uygulamanın çalıştığı klasöre göredir ({@code mvnw -pl backend spring-boot:run} ile
 * {@code backend/}). Korunan akış dosyası boş bırakılırsa korunan akış yoktur. Dosya okunamazsa
 * uygulama açılışta durur: envanter olmadan hiçbir niyet çevrilemez.
 */
@Configuration(proxyBeanMethods = false)
public class WorkflowConfig {

    static final String PREFIX = "intentacl.context";
    static final String DEFAULT_INVENTORY = "../datasets/envanter.json";
    static final String DEFAULT_FLOWS = "../datasets/korunan-akislar.json";

    @Bean
    public NetworkContext networkContext(Environment environment) {
        Binder binder = Binder.get(environment);
        String inventory = binder.bind(PREFIX + ".inventory-file", String.class).orElse(DEFAULT_INVENTORY);
        String flows = binder.bind(PREFIX + ".protected-flows-file", String.class).orElse(DEFAULT_FLOWS);
        return NetworkContext.load(Path.of(inventory), flows.isBlank() ? null : Path.of(flows));
    }

    @Bean
    public ChangeSetRepository changeSetRepository() {
        return new InMemoryChangeSetRepository();
    }

    @Bean
    public IntentWorkflowService intentWorkflowService(TranslationService translationService,
                                                       ControllerAdapter controllerAdapter,
                                                       ConflictDetector conflictDetector,
                                                       NetworkContext networkContext,
                                                       ChangeSetRepository changeSetRepository) {
        return new IntentWorkflowService(translationService, controllerAdapter, conflictDetector, networkContext,
                changeSetRepository, Clock.systemUTC());
    }
}
