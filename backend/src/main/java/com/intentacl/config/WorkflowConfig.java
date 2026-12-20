package com.intentacl.config;

import com.intentacl.adapter.ControllerAdapter;
import com.intentacl.adapter.ControllerCallStore;
import com.intentacl.adapter.InMemoryControllerCallStore;
import com.intentacl.audit.AuditLog;
import com.intentacl.audit.AuditTrail;
import com.intentacl.audit.InMemoryAuditLog;
import com.intentacl.auth.InMemoryUserRepository;
import com.intentacl.auth.UserRepository;
import com.intentacl.conflict.ConflictDetector;
import com.intentacl.context.InMemoryInventoryVersionRepository;
import com.intentacl.context.InventoryService;
import com.intentacl.context.InventoryVersionRepository;
import com.intentacl.persistence.JdbcAuditLog;
import com.intentacl.persistence.JdbcControllerCallStore;
import com.intentacl.persistence.JdbcChangeSetRepository;
import com.intentacl.persistence.JdbcInventoryVersionRepository;
import com.intentacl.persistence.JdbcUserRepository;
import com.intentacl.translation.TranslationService;
import com.intentacl.workflow.ChangeSetRepository;
import com.intentacl.workflow.InMemoryChangeSetRepository;
import com.intentacl.workflow.IntentWorkflowService;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import javax.sql.DataSource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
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
 * {@code backend/}). Korunan akış dosyası boş bırakılırsa korunan akış yoktur.
 * Açılışta, uygulama kapanırken ağa yazılmakta olan kümeler kapatılır
 * ({@link IntentWorkflowService#recoverInterrupted()}). Dosya okunamazsa
 * uygulama açılışta durur: envanter olmadan hiçbir niyet çevrilemez.
 */
@Configuration(proxyBeanMethods = false)
public class WorkflowConfig {

    private static final Logger LOG = LoggerFactory.getLogger(WorkflowConfig.class);

    static final String PREFIX = "intentacl.context";
    static final String STORE = "intentacl.store";
    static final String SEPARATION_OF_DUTIES = "intentacl.auth.separation-of-duties";
    static final String DEFAULT_INVENTORY = "../datasets/envanter.json";
    static final String DEFAULT_FLOWS = "../datasets/korunan-akislar.json";

    /**
     * Geçerli ağ bağlamı (YB-05): envanter dosyası, ya da arayüzden kaydedilmiş son envanter sürümü (UI-08),
     * ve korunan akışlar.
     */
    @Bean
    public InventoryService inventoryService(Environment environment, InventoryVersionRepository versions) {
        Binder binder = Binder.get(environment);
        String inventory = binder.bind(PREFIX + ".inventory-file", String.class).orElse(DEFAULT_INVENTORY);
        String flows = binder.bind(PREFIX + ".protected-flows-file", String.class).orElse(DEFAULT_FLOWS);
        return new InventoryService(Path.of(inventory), flows.isBlank() ? null : Path.of(flows), versions,
                Clock.systemUTC());
    }

    /** Envanter sürümlerinin deposu; {@code intentacl.store} ayarına göre veritabanı ya da bellek. */
    @Bean
    public InventoryVersionRepository inventoryVersionRepository(Environment environment,
                                                                 ObjectProvider<DataSource> dataSource) {
        Binder binder = Binder.get(environment);
        String store = binder.bind(STORE, String.class).orElse("jdbc").strip();
        return switch (store) {
            case "jdbc" -> {
                binder.bind("spring.datasource.url", String.class).ifBound(WorkflowConfig::createSqliteDirectory);
                yield new JdbcInventoryVersionRepository(dataSource.getObject());
            }
            case "memory" -> new InMemoryInventoryVersionRepository();
            default -> throw new IllegalStateException(STORE + " ayarı \"jdbc\" ya da \"memory\" olmalı: \"" + store + "\"");
        };
    }

    /**
     * Değişiklik kümelerinin deposu (YB-17). {@code intentacl.store=jdbc} (varsayılan) kümeleri
     * {@code spring.datasource.url} ile verilen veritabanında saklar; {@code memory} bellekte tutar ve
     * uygulama kapanınca kaybeder.
     */
    @Bean
    public ChangeSetRepository changeSetRepository(Environment environment, ObjectProvider<DataSource> dataSource) {
        Binder binder = Binder.get(environment);
        String store = binder.bind(STORE, String.class).orElse("jdbc").strip();
        return switch (store) {
            case "jdbc" -> {
                binder.bind("spring.datasource.url", String.class).ifBound(WorkflowConfig::createSqliteDirectory);
                yield new JdbcChangeSetRepository(dataSource.getObject());
            }
            case "memory" -> new InMemoryChangeSetRepository();
            default -> throw new IllegalStateException(STORE + " ayarı \"jdbc\" ya da \"memory\" olmalı: \"" + store + "\"");
        };
    }

    /** Kullanıcıların deposu (YB-03); {@code intentacl.store} ayarına göre veritabanı ya da bellek. */
    @Bean
    public UserRepository userRepository(Environment environment, ObjectProvider<DataSource> dataSource) {
        Binder binder = Binder.get(environment);
        String store = binder.bind(STORE, String.class).orElse("jdbc").strip();
        return switch (store) {
            case "jdbc" -> {
                binder.bind("spring.datasource.url", String.class).ifBound(WorkflowConfig::createSqliteDirectory);
                yield new JdbcUserRepository(dataSource.getObject());
            }
            case "memory" -> new InMemoryUserRepository();
            default -> throw new IllegalStateException(STORE + " ayarı \"jdbc\" ya da \"memory\" olmalı: \"" + store + "\"");
        };
    }

    /** Denetleyici çağrılarının kalıcı kaydı (FR-41); {@code intentacl.store} ayarına göre veritabanı ya da bellek. */
    @Bean
    public ControllerCallStore controllerCallStore(Environment environment, ObjectProvider<DataSource> dataSource) {
        Binder binder = Binder.get(environment);
        String store = binder.bind(STORE, String.class).orElse("jdbc").strip();
        return switch (store) {
            case "jdbc" -> {
                binder.bind("spring.datasource.url", String.class).ifBound(WorkflowConfig::createSqliteDirectory);
                yield new JdbcControllerCallStore(dataSource.getObject());
            }
            case "memory" -> new InMemoryControllerCallStore();
            default -> throw new IllegalStateException(STORE + " ayarı \"jdbc\" ya da \"memory\" olmalı: \"" + store + "\"");
        };
    }

    /** Denetim kaydının deposu (YB-15); {@code intentacl.store} ayarına göre veritabanı ya da bellek. */
    @Bean
    public AuditLog auditLog(Environment environment, ObjectProvider<DataSource> dataSource) {
        Binder binder = Binder.get(environment);
        String store = binder.bind(STORE, String.class).orElse("jdbc").strip();
        return switch (store) {
            case "jdbc" -> {
                binder.bind("spring.datasource.url", String.class).ifBound(WorkflowConfig::createSqliteDirectory);
                yield new JdbcAuditLog(dataSource.getObject());
            }
            case "memory" -> new InMemoryAuditLog();
            default -> throw new IllegalStateException(STORE + " ayarı \"jdbc\" ya da \"memory\" olmalı: \"" + store + "\"");
        };
    }

    @Bean
    public AuditTrail auditTrail(AuditLog auditLog) {
        return new AuditTrail(auditLog, Clock.systemUTC());
    }

    /** SQLite veritabanı dosyasını oluşturur ama klasörünü oluşturmaz; ilk açılışta klasör yoksa oluşturulur. */
    static void createSqliteDirectory(String url) {
        if (!url.startsWith("jdbc:sqlite:")) {
            return;
        }
        String file = url.substring("jdbc:sqlite:".length());
        int query = file.indexOf('?');
        String options = query < 0 ? "" : file.substring(query);
        file = query < 0 ? file : file.substring(0, query);
        if (file.startsWith("file:")) {
            file = file.substring("file:".length());
            if (file.startsWith("//")) {
                file = file.substring(2);
            }
            if (file.matches("/[A-Za-z]:.*")) {
                file = file.substring(1);
            }
        }
        if (file.isBlank() || file.startsWith(":memory:") || options.contains("mode=memory")) {
            return;
        }
        Path parent = Path.of(file).toAbsolutePath().getParent();
        try {
            Files.createDirectories(parent);
        } catch (IOException e) {
            throw new IllegalStateException("Veritabanı klasörü oluşturulamadı: " + parent, e);
        }
    }

    @Bean
    public IntentWorkflowService intentWorkflowService(TranslationService translationService,
                                                       ControllerAdapter controllerAdapter,
                                                       ConflictDetector conflictDetector,
                                                       InventoryService inventoryService,
                                                       ChangeSetRepository changeSetRepository,
                                                       Environment environment) {
        boolean separationOfDuties = Binder.get(environment).bind(SEPARATION_OF_DUTIES, Boolean.class).orElse(true);
        IntentWorkflowService service = new IntentWorkflowService(translationService, controllerAdapter,
                conflictDetector, inventoryService, changeSetRepository, Clock.systemUTC(), separationOfDuties);
        int interrupted = service.recoverInterrupted();
        if (interrupted > 0) {
            LOG.warn("{} değişiklik kümesi ağa uygulanırken uygulama kapanmıştı; APPLY_FAILED yapıldı, ağ elle "
                    + "denetlenmeli", interrupted);
        }
        return service;
    }
}
