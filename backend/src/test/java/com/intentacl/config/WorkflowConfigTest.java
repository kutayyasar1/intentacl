package com.intentacl.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.intentacl.context.NetworkContext;
import com.intentacl.persistence.JdbcChangeSetRepository;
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
        NetworkContext c = config.networkContext(new MockEnvironment());
        assertThat(c.inventory().size()).isPositive();
        assertThat(c.protectedFlows()).isNotEmpty();
    }

    @Test
    void blankFlowsFileMeansNoProtectedFlows() {
        NetworkContext c = config.networkContext(new MockEnvironment()
                .withProperty(WorkflowConfig.PREFIX + ".protected-flows-file", " "));
        assertThat(c.protectedFlows()).isEmpty();
    }

    @Test
    void missingInventoryStopsStartup() {
        assertThatThrownBy(() -> config.networkContext(new MockEnvironment()
                .withProperty(WorkflowConfig.PREFIX + ".inventory-file", "yok.json")))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("yok.json");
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
    }
}
