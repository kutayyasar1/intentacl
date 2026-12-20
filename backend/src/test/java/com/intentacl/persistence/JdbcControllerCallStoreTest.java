package com.intentacl.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.intentacl.adapter.ControllerCall;
import com.intentacl.adapter.ControllerCallLog;
import com.intentacl.workflow.ChangeSet;
import com.intentacl.workflow.ChangeSetStatus;
import java.time.Instant;
import java.util.List;
import javax.sql.DataSource;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.simple.JdbcClient;

/** Denetleyici çağrılarının {@code uygulama_kaydi} tablosunda saklanması (FR-41). */
class JdbcControllerCallStoreTest {

    final DataSource db = TestDatabases.fresh();
    final JdbcControllerCallStore store = new JdbcControllerCallStore(db);

    static ControllerCall call(String method, boolean success, String body) {
        return new ControllerCall("ryu-rest-firewall", "0000000000000001", method, "/firewall/rules/0000000000000001",
                "{\"nw_src\":\"10.0.3.0/24\"}", success ? 200 : 0, body, success, success ? "" : "bağlantı reddedildi",
                12, Instant.parse("2026-12-20T10:00:00.123456789Z"));
    }

    @Test
    void writesAreStoredWithTheirChangeSetAndCannotChange() {
        ChangeSet saved = new JdbcChangeSetRepository(db).save(JdbcChangeSetRepositoryTest.sample(
                ChangeSetStatus.APPLYING, null, List.of()));
        store.record(call("GET", true, "[]")); // başarılı okuma saklanmaz
        store.record(call("PUT", true, "ok"));
        try (ControllerCallLog.Scope ignored = ControllerCallLog.changeSet(saved.id())) {
            store.record(call("POST", true, "x".repeat(5000)));
            store.record(call("GET", false, ""));
        }

        assertThat(store.find(null, null, 10)).hasSize(3);
        assertThat(store.find(saved.id(), null, 10)).hasSize(2).first().satisfies(s -> {
            assertThat(s.changeSetId()).isEqualTo(saved.id());
            assertThat(s.call().method()).isEqualTo("GET");
            assertThat(s.call().success()).isFalse();
            assertThat(s.call().detail()).isEqualTo("bağlantı reddedildi");
            assertThat(s.call().at()).isEqualTo(Instant.parse("2026-12-20T10:00:00.123456789Z"));
        });
        ControllerCall post = store.find(saved.id(), null, 10).get(1).call();
        assertThat(post.responseBody()).endsWith("(5000 karakter)");
        assertThat(post.requestBody()).contains("10.0.3.0/24");
        assertThat(store.find(null, null, 10).get(2).changeSetId()).isNull();
        assertThat(store.find(null, store.find(null, null, 10).get(1).id(), 10)).hasSize(1);

        JdbcClient jdbc = JdbcClient.create(db);
        assertThatThrownBy(() -> jdbc.sql("UPDATE uygulama_kaydi SET yol = 'x'").update()).hasMessageContaining("değiştirilemez");
        assertThatThrownBy(() -> jdbc.sql("DELETE FROM uygulama_kaydi").update()).hasMessageContaining("silinemez");
        try (ControllerCallLog.Scope ignored = ControllerCallLog.changeSet(999)) {
            assertThatThrownBy(() -> store.record(call("POST", true, ""))).hasMessageContaining("FOREIGN KEY");
        }
    }
}
