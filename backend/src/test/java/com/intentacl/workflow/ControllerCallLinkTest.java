package com.intentacl.workflow;

import static org.assertj.core.api.Assertions.assertThat;

import com.intentacl.adapter.ControllerAdapter;
import com.intentacl.adapter.ControllerCall;
import com.intentacl.adapter.ControllerCallStore;
import com.intentacl.adapter.ControllerRule;
import com.intentacl.adapter.InMemoryControllerCallStore;
import com.intentacl.conflict.ConflictDetector;
import com.intentacl.llm.LlmProperties;
import com.intentacl.llm.LlmProvider;
import com.intentacl.rule.AclRule;
import com.intentacl.translation.TranslationService;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Onay sırasındaki denetleyici çağrıları uygulama kaydında kümeye bağlanır (FR-41). */
class ControllerCallLinkTest {

    final InMemoryControllerCallStore store = new InMemoryControllerCallStore();

    /** Sahte denetleyici; her işlemi gerçek bağdaştırıcı gibi çağrı kaydına yazar. */
    final class RecordingController implements ControllerAdapter {
        final FakeController delegate = new FakeController(IntentWorkflowServiceTest.SW1);

        void log(String method, String path, boolean success) {
            store.record(new ControllerCall("sahte", "all", method, path, "", success ? 200 : 500, "", success, "",
                    1, Instant.now()));
        }

        @Override
        public String name() {
            return delegate.name();
        }

        @Override
        public ControllerRule prepare() {
            log("PUT", "/firewall/module/enable/all", true);
            return delegate.prepare();
        }

        @Override
        public List<ControllerRule> listRules() {
            log("GET", "/firewall/rules/all", true);
            return delegate.listRules();
        }

        @Override
        public List<ControllerRule> addRule(AclRule rule) {
            log("POST", "/firewall/rules/all", true);
            return delegate.addRule(rule);
        }

        @Override
        public List<ControllerRule> addRule(AclRule rule, String switchId) {
            log("POST", "/firewall/rules/" + switchId, true);
            return delegate.addRule(rule, switchId);
        }

        @Override
        public void deleteRule(ControllerRule rule) {
            log("DELETE", "/firewall/rules/" + rule.switchId(), true);
            delegate.deleteRule(rule);
        }
    }

    @Test
    void approvalCallsCarryTheChangeSetNumberAndOtherCallsDoNot() {
        LlmProvider.Scripted llm = LlmProvider.scripted();
        RecordingController controller = new RecordingController();
        IntentWorkflowService service = new IntentWorkflowService(new TranslationService(llm, LlmProperties.DEFAULTS),
                controller, ConflictDetector.withDefaults(), IntentWorkflowServiceTest.CONTEXT,
                new InMemoryChangeSetRepository(), Clock.systemUTC());
        llm.enqueue(IntentWorkflowServiceTest.ir(IntentWorkflowServiceTest.rule(1000, "ret", "guest_net", "web_server",
                "icmp", "any")));
        ChangeSet cs = service.submit("deneme", "ayse");
        controller.log("GET", "/firewall/rules/all", false); // küme dışı başarısız okuma

        ChangeSet applied = service.approve(cs.id(), "uzman", null);
        assertThat(applied.status()).isEqualTo(ChangeSetStatus.APPLIED);
        assertThat(store.find(cs.id(), null, 10)).extracting(s -> s.call().method())
                .containsExactly("POST", "PUT"); // en yeni önce; okumalar saklanmaz
        assertThat(store.find(null, null, 10)).filteredOn(s -> s.changeSetId() == null)
                .extracting(s -> s.call().method()).containsExactly("GET");
        assertThat(com.intentacl.adapter.ControllerCallLog.currentChangeSet()).isNull();
        assertThat(store.find(null, null, 10)).allMatch(s -> ControllerCallStore.worthStoring(s.call()));
    }
}
