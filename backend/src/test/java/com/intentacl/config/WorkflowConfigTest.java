package com.intentacl.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.intentacl.context.InMemoryInventoryVersionRepository;
import com.intentacl.context.NetworkContext;
import com.intentacl.persistence.JdbcChangeSetRepository;
import com.intentacl.persistence.JdbcInventoryVersionRepository;
import com.intentacl.persistence.TestDatabases;
import com.intentacl.workflow.InMemoryChangeSetRepository;
import org.springframework.beans.factory.support.DefaultListableBeanFactory;
import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

/** Ağ bağlamı ayarları (YB-05, YB-18). */
class WorkflowConfigTest {

    final WorkflowConfig config = new WorkflowConfig();

    @Test
    void defaultsReadTheRepositoryFiles() {
        NetworkContext c = config.inventoryService(new MockEnvironment(), new InMemoryInventoryVersionRepository()).get();
        assertThat(c.inventory().size()).isPositive();
        assertThat(c.protectedFlows()).isNotEmpty();
    }

    @Test
    void blankFlowsFileMeansNoProtectedFlows() {
        NetworkContext c = config.inventoryService(new MockEnvironment()
                .withProperty(WorkflowConfig.PREFIX + ".protected-flows-file", " "),
                new InMemoryInventoryVersionRepository()).get();
        assertThat(c.protectedFlows()).isEmpty();
    }

    @Test
    void missingInventoryStopsStartup() {
        assertThatThrownBy(() -> config.inventoryService(new MockEnvironment()
                .withProperty(WorkflowConfig.PREFIX + ".inventory-file", "yok.json"),
                new InMemoryInventoryVersionRepository()))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("yok.json");
    }

    @Test
    void sqliteDirectoryIsCreatedOnlyForSqliteFiles(@org.junit.jupiter.api.io.TempDir java.nio.file.Path dir) {
        java.nio.file.Path db = dir.resolve("a/b/intentacl.db");
        WorkflowConfig.createSqliteDirectory("jdbc:sqlite:" + db + "?foreign_keys=true");
        assertThat(db.getParent()).isDirectory();

        WorkflowConfig.createSqliteDirectory("jdbc:sqlite::memory:");
        WorkflowConfig.createSqliteDirectory("jdbc:sqlite:file:x.db?mode=memory");
        java.nio.file.Path uri = dir.resolve("c/intentacl.db");
        WorkflowConfig.createSqliteDirectory("jdbc:sqlite:file:" + uri.toString().replace('\\', '/') + "?foreign_keys=true");
        assertThat(uri.getParent()).isDirectory();
        java.nio.file.Path uri2 = dir.resolve("d/intentacl.db");
        WorkflowConfig.createSqliteDirectory("jdbc:sqlite:file:///" + uri2.toString().replace('\\', '/'));
        assertThat(uri2.getParent()).isDirectory();
        WorkflowConfig.createSqliteDirectory("jdbc:postgresql://localhost/intentacl");
        java.nio.file.Path underFile = dir.resolve("duz.txt");
        try {
            java.nio.file.Files.writeString(underFile, "x");
        } catch (java.io.IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
        assertThatThrownBy(() -> WorkflowConfig.createSqliteDirectory("jdbc:sqlite:" + underFile.resolve("x.db")))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("klasörü");
    }

    @Test
    void storeIsTheDatabaseByDefaultAndCanBeMemory() {
        DefaultListableBeanFactory beans = new DefaultListableBeanFactory();
        beans.registerSingleton("dataSource", TestDatabases.fresh());
        var dataSource = beans.getBeanProvider(javax.sql.DataSource.class);

        assertThat(config.changeSetRepository(new MockEnvironment(), dataSource))
                .isInstanceOf(JdbcChangeSetRepository.class);
        assertThat(config.changeSetRepository(new MockEnvironment().withProperty(WorkflowConfig.STORE, " memory "),
                dataSource)).isInstanceOf(InMemoryChangeSetRepository.class);
        assertThatThrownBy(() -> config.changeSetRepository(
                new MockEnvironment().withProperty(WorkflowConfig.STORE, "postgres"), dataSource))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("postgres");
        assertThat(config.inventoryVersionRepository(new MockEnvironment(), dataSource))
                .isInstanceOf(JdbcInventoryVersionRepository.class);
        assertThat(config.inventoryVersionRepository(new MockEnvironment().withProperty(WorkflowConfig.STORE, "memory"),
                dataSource)).isInstanceOf(InMemoryInventoryVersionRepository.class);
        assertThatThrownBy(() -> config.inventoryVersionRepository(
                new MockEnvironment().withProperty(WorkflowConfig.STORE, "x"), dataSource))
                .isInstanceOf(IllegalStateException.class);
    }
}
