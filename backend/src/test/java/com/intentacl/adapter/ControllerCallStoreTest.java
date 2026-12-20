package com.intentacl.adapter;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Denetleyici çağrı kaydının ortak davranışı (FR-41). */
class ControllerCallStoreTest {

    static ControllerCall call(String method, boolean success) {
        return new ControllerCall("ryu-rest-firewall", "all", method, "/firewall/rules/all", "{}",
                success ? 200 : 500, "[]", success, success ? "" : "hata", 3, Instant.parse("2026-12-20T10:00:00Z"));
    }

    @Test
    void onlyWritesAndFailuresAreStored() {
        assertThat(ControllerCallStore.worthStoring(call("GET", true))).isFalse();
        assertThat(ControllerCallStore.worthStoring(call("GET", false))).isTrue();
        assertThat(ControllerCallStore.worthStoring(call("POST", true))).isTrue();
        assertThat(ControllerCallStore.worthStoring(call("delete", true))).isTrue();
        assertThat(ControllerCallStore.clip("kısa")).isEqualTo("kısa");
        assertThat(ControllerCallStore.clip("x".repeat(5000))).hasSize(ControllerCallStore.MAX_STORED_BODY + 17)
                .endsWith("(5000 karakter)");
    }

    @Test
    void callsAreLinkedToTheChangeSetInScopeAndTheScopeRestores() {
        InMemoryControllerCallStore store = new InMemoryControllerCallStore();
        store.record(call("POST", true));
        try (ControllerCallLog.Scope outer = ControllerCallLog.changeSet(7)) {
            store.record(call("DELETE", true));
            try (ControllerCallLog.Scope inner = ControllerCallLog.changeSet(8)) {
                store.record(call("POST", true));
            }
            assertThat(ControllerCallLog.currentChangeSet()).isEqualTo(7L);
            store.record(call("GET", true)); // saklanmaz
            store.record(call("GET", false));
        }
        assertThat(ControllerCallLog.currentChangeSet()).isNull();

        assertThat(store.find(null, null, 10)).extracting(ControllerCallStore.StoredCall::id).containsExactly(4L, 3L, 2L, 1L);
        assertThat(store.find(7L, null, 10)).extracting(ControllerCallStore.StoredCall::id).containsExactly(4L, 2L);
        assertThat(store.find(8L, null, 10)).singleElement().satisfies(c -> assertThat(c.changeSetId()).isEqualTo(8L));
        assertThat(store.find(null, 3L, 1)).extracting(ControllerCallStore.StoredCall::id).containsExactly(2L);
        assertThat(store.find(null, null, 10).get(3).changeSetId()).isNull();
    }

    @Test
    void oneFailingLogDoesNotStopTheOthers() {
        List<ControllerCall> seen = new ArrayList<>();
        ControllerCallLog broken = c -> {
            throw new IllegalStateException("disk dolu");
        };
        ControllerCallLog all = ControllerCallLog.all(broken, seen::add);
        all.record(call("POST", true));
        assertThat(seen).hasSize(1);
    }
}
