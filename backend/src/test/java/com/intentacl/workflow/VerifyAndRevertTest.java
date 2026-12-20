package com.intentacl.workflow;

import static com.intentacl.workflow.IntentWorkflowServiceTest.CONTEXT;
import static com.intentacl.workflow.IntentWorkflowServiceTest.SW1;
import static com.intentacl.workflow.IntentWorkflowServiceTest.ir;
import static com.intentacl.workflow.IntentWorkflowServiceTest.rule;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.intentacl.conflict.ConflictDetector;
import com.intentacl.llm.LlmProperties;
import com.intentacl.llm.LlmProvider;
import com.intentacl.rule.AclRule;
import com.intentacl.rule.Protocol;
import com.intentacl.translation.TranslationService;
import com.intentacl.validation.RuleOperation;
import com.intentacl.verification.AgentClient;
import com.intentacl.verification.InMemoryVerificationStore;
import com.intentacl.verification.VerificationException;
import com.intentacl.verification.VerificationResult;
import com.intentacl.verification.VerificationResult.Verdict;
import com.intentacl.verification.VerificationService;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Ağ doğrulaması (YB-13; SRS FR-37, FR-38) ve uygulanmış kümenin geri alınması (SRS FR-39). */
class VerifyAndRevertTest {

    final FakeController controller = new FakeController(SW1);
    final LlmProvider.Scripted llm = LlmProvider.scripted();
    final IntentWorkflowService workflow = new IntentWorkflowService(new TranslationService(llm, LlmProperties.DEFAULTS),
            controller, ConflictDetector.withDefaults(), CONTEXT, new InMemoryChangeSetRepository(),
            Clock.fixed(Instant.parse("2026-12-20T10:00:00Z"), ZoneOffset.UTC));
    final FakeAgent agent = new FakeAgent();
    final VerificationService verification = new VerificationService(workflow, agent, new InMemoryVerificationStore(),
            Clock.fixed(Instant.parse("2026-12-20T10:05:00Z"), ZoneOffset.UTC));

    /** Sahte ajan: erişilebilen denemeler kümede; bilinmeyenler erişilemez. */
    static final class FakeAgent implements AgentClient {
        final Set<String> reachable = new HashSet<>();
        final List<String> probes = new ArrayList<>();
        final List<AgentHost> extraHosts = new ArrayList<>();
        boolean down;
        boolean probeFails;

        @Override
        public List<AgentHost> hosts() {
            if (down) {
                throw new VerificationException.AgentUnavailable("ajan kapalı", null);
            }
            List<AgentHost> hosts = new ArrayList<>(extraHosts);
            hosts.addAll(List.of(new AgentHost("guest1", "10.0.3.15"), new AgentHost("web", "10.0.1.10"),
                    new AgentHost("mgmt", "10.0.9.10")));
            return hosts;
        }

        @Override
        public ProbeResult probe(String sourceHost, String destinationIp, Protocol protocol, Integer port) {
            String key = sourceHost + ">" + destinationIp + ":" + protocol.irValue() + (port == null ? "" : "/" + port);
            probes.add(key);
            if (probeFails) {
                throw new VerificationException.AgentUnavailable("deneme yapılamadı", null);
            }
            return new ProbeResult(reachable.contains(key), "sahte", 5);
        }
    }

    ChangeSet applied(String... rules) {
        llm.enqueue(ir(rules));
        ChangeSet cs = workflow.submit("deneme", "talep");
        assertThat(cs.status()).isEqualTo(ChangeSetStatus.PENDING_APPROVAL);
        ChangeSet done = workflow.approve(cs.id(), "uzman", null);
        assertThat(done.status()).isEqualTo(ChangeSetStatus.APPLIED);
        return done;
    }

    @Test
    @DisplayName("Tek hizmete izin: SSH erişilebilir, ping engelli beklenir; gözlem uyarsa uyumlu, uymazsa uyumsuz")
    void observedTrafficIsComparedWithTheRules() {
        ChangeSet cs = applied(rule(1100, "izin", "guest_net", "web_server", "tcp", "ssh"),
                rule(1000, "ret", "guest_net", "web_server", "any", "any"));
        agent.reachable.add("guest1>10.0.1.10:tcp/22");

        List<VerificationResult> first = verification.verify(cs.id());
        assertThat(agent.probes).containsExactly("guest1>10.0.1.10:tcp/22", "guest1>10.0.1.10:icmp");
        assertThat(first).extracting(VerificationResult::expected).containsExactly(
                VerificationResult.Expected.ERISIM_VAR, VerificationResult.Expected.ERISIM_YOK);
        assertThat(first).extracting(VerificationResult::verdict).containsExactly(Verdict.UYUMLU, Verdict.UYUMLU);
        assertThat(first).allMatch(r -> r.run() == 1 && r.operation().equals("ekle"));
        assertThat(VerificationService.failed(first)).isFalse();

        agent.reachable.add("guest1>10.0.1.10:icmp"); // kural ağda çalışmıyor
        List<VerificationResult> second = verification.verify(cs.id());
        assertThat(second).extracting(VerificationResult::verdict).containsExactly(Verdict.UYUMLU, Verdict.UYUMSUZ);
        assertThat(second.get(1).detail()).contains("Ajan: erişim var");
        assertThat(VerificationService.failed(second)).isTrue();
        assertThat(verification.latest(cs.id())).allMatch(r -> r.run() == 2);
    }

    @Test
    @DisplayName("Portu any olan TCP kuralı 80'de denenir; topolojide host yoksa deneme atlanır")
    void defaultPortsAndMissingHosts() {
        ChangeSet cs = applied(rule(1000, "ret", "guest_net", "web_server", "tcp", "any"),
                rule(1000, "ret", "staff_net", "web_server", "icmp", "any"),
                rule(1000, "ret", "guest_net", "db_server", "icmp", "any"));
        List<VerificationResult> results = verification.verify(cs.id());
        assertThat(agent.probes).containsExactly("guest1>10.0.1.10:tcp/80");
        assertThat(results.get(0).verdict()).isEqualTo(Verdict.UYUMLU);
        assertThat(results.get(1).verdict()).isEqualTo(Verdict.ATLANDI);
        assertThat(results.get(1).detail()).contains("kaynak önekinde");
        assertThat(results.get(2).verdict()).isEqualTo(Verdict.ATLANDI);
        assertThat(results.get(2).detail()).contains("hedef önekinde");
        assertThat(VerificationService.failed(results)).isFalse();
    }

    @Test
    @DisplayName("Deneme yapılamazsa HATA; ajan hiç yanıt vermezse doğrulama kaydedilmez")
    void agentFailures() {
        ChangeSet cs = applied(rule(1000, "ret", "guest_net", "web_server", "icmp", "any"));
        agent.probeFails = true;
        List<VerificationResult> results = verification.verify(cs.id());
        assertThat(results).singleElement().extracting(VerificationResult::verdict).isEqualTo(Verdict.HATA);
        assertThat(VerificationService.failed(results)).isTrue();

        agent.down = true;
        assertThatThrownBy(() -> verification.verify(cs.id())).isInstanceOf(VerificationException.AgentUnavailable.class);
        assertThat(verification.latest(cs.id())).allMatch(r -> r.run() == 1);
    }

    @Test
    @DisplayName("Ajan ayarlanmamışsa ya da küme uygulanmamışsa doğrulama yapılmaz")
    void disabledAndNotApplied() {
        VerificationService off = new VerificationService(workflow, null, new InMemoryVerificationStore(), Clock.systemUTC());
        assertThat(off.enabled()).isFalse();
        assertThatThrownBy(() -> off.verify(1)).isInstanceOf(VerificationException.Disabled.class);

        llm.enqueue(ir(rule(1000, "ret", "guest_net", "web_server", "icmp", "any")));
        ChangeSet pending = workflow.submit("deneme", "talep");
        assertThatThrownBy(() -> verification.verify(pending.id()))
                .isInstanceOf(VerificationException.NotApplicable.class).hasMessageContaining("PENDING_APPROVAL");
        assertThat(verification.latest(pending.id())).isEmpty();
    }

    @Test
    @DisplayName("Geri alma: eklenenleri silen, silineni geri ekleyen yeni küme; onaylanınca ağ eski hâline döner")
    void revertUndoesAnAppliedChangeSet() {
        AclRule existing = AclRule.of("x", 1000, "ret", "10.0.9.0/24", "10.0.2.20/32", "icmp", "any");
        controller.seed(existing);
        List<String> before = contents();
        ChangeSet cs = applied(rule(1100, "izin", "guest_net", "web_server", "tcp", "ssh"),
                rule(1000, "ret", "guest_net", "web_server", "any", "any"),
                rule(1000, "ret", "mgmt_net", "db_server", "icmp", "any", "sil"));

        ChangeSet inverse = workflow.revert(cs.id(), "uzman2");
        assertThat(inverse.status()).isEqualTo(ChangeSetStatus.PENDING_APPROVAL);
        assertThat(inverse.intent()).isEqualTo("#" + cs.id() + " kümesini geri al");
        assertThat(inverse.submittedBy()).isEqualTo("uzman2");
        assertThat(inverse.changes()).extracting(PlannedChange::operation).containsExactly(RuleOperation.DELETE,
                RuleOperation.DELETE, RuleOperation.ADD);
        assertThat(inverse.translation().attempts()).isEmpty();

        assertThat(workflow.approve(inverse.id(), "uzman", null).status()).isEqualTo(ChangeSetStatus.APPLIED);
        assertThat(contents()).containsExactlyInAnyOrderElementsOf(before);
        assertThatThrownBy(() -> workflow.revert(cs.id(), "uzman2"))
                .isInstanceOf(WorkflowException.InvalidTransition.class).hasMessageContaining("geri alınacak bir şey");
    }

    @Test
    @DisplayName("Geri alma başka kaynaktan gelen kurala dokunmaz; yalnızca uygulanmış küme geri alınır")
    void revertLeavesForeignRules() {
        AclRule foreign = AclRule.of("x", 1000, "ret", "10.0.3.0/24", "10.0.1.10/32", "icmp", "any");
        controller.seed(foreign);
        ChangeSet cs = applied(rule(1000, "ret", "guest_net", "web_server", "icmp", "any"),
                rule(1000, "ret", "guest_net", "web_server", "tcp", "https"));
        assertThat(cs.applyLog()).anyMatch(l -> l.startsWith("zaten ağda"));
        ChangeSet inverse = workflow.revert(cs.id(), "uzman");
        assertThat(inverse.changes()).singleElement().extracting(c -> c.rule().protocol()).isEqualTo(Protocol.TCP);
        assertThat(inverse.detail()).contains("IntentACL dışından").contains("silinmedi");

        assertThatThrownBy(() -> workflow.revert(inverse.id(), "uzman"))
                .isInstanceOf(WorkflowException.InvalidTransition.class).hasMessageContaining("PENDING_APPROVAL");
    }

    @Test
    @DisplayName("UDP kuralı 53'te, protokolü any olan kural ping ile denenir; silme de doğrulanır")
    void udpAnyAndDeletes() {
        agent.extraHosts.add(new AgentClient.AgentHost("bozuk", "adres-degil"));
        ChangeSet cs = applied(rule(1000, "ret", "guest_net", "web_server", "udp", "any"),
                rule(1000, "ret", "mgmt_net", "web_server", "udp", "dns"));
        List<VerificationResult> results = verification.verify(cs.id());
        assertThat(agent.probes).containsExactly("guest1>10.0.1.10:udp/53", "mgmt>10.0.1.10:udp/53");
        assertThat(results).extracting(VerificationResult::verdict).containsOnly(Verdict.UYUMLU);

        ChangeSet inverse = workflow.revert(cs.id(), "uzman");
        workflow.approve(inverse.id(), "uzman", null);
        agent.reachable.add("guest1>10.0.1.10:udp/53");
        agent.reachable.add("mgmt>10.0.1.10:udp/53");
        List<VerificationResult> afterRevert = verification.verify(inverse.id());
        assertThat(afterRevert).extracting(VerificationResult::operation).containsOnly("sil");
        assertThat(afterRevert).extracting(VerificationResult::expected).containsOnly(VerificationResult.Expected.ERISIM_VAR);
        assertThat(afterRevert).extracting(VerificationResult::verdict).containsOnly(Verdict.UYUMLU);
    }

    @Test
    @DisplayName("Anahtarlar aynı trafik için farklı karar veriyorsa beklenti belirsizdir; deneme atlanır")
    void switchesThatDisagreeMakeTheExpectationUnknown() {
        FakeController two = new FakeController(SW1, IntentWorkflowServiceTest.SW2);
        two.seed(AclRule.of("x", 1000, "ret", "10.0.3.0/24", "10.0.1.10/32", "any", "any"));
        // Yalnızca SW2'de dönüş yönü kapalı: SW1'de bağlantı kurulur, SW2'de kurulamaz
        two.seedOn(IntentWorkflowServiceTest.SW2, AclRule.of("y", 500, "ret", "10.0.1.10/32", "10.0.3.0/24", "any", "any"));
        LlmProvider.Scripted script = LlmProvider.scripted();
        IntentWorkflowService wf = new IntentWorkflowService(new TranslationService(script, LlmProperties.DEFAULTS),
                two, ConflictDetector.withDefaults(), CONTEXT, new InMemoryChangeSetRepository(), Clock.systemUTC());
        script.enqueue(ir(rule(1100, "izin", "guest_net", "web_server", "tcp", "https")));
        ChangeSet cs = wf.approve(wf.submit("deneme", "talep").id(), "uzman", null);
        assertThat(cs.status()).isEqualTo(ChangeSetStatus.APPLIED);
        VerificationService v = new VerificationService(wf, agent, new InMemoryVerificationStore(), Clock.systemUTC());
        VerificationResult r = v.verify(cs.id()).get(0);
        assertThat(r.expected()).isEqualTo(VerificationResult.Expected.BELIRSIZ);
        assertThat(r.verdict()).isEqualTo(Verdict.ATLANDI);
        assertThat(r.observed()).isFalse();
        assertThat(r.detail()).contains("Anahtarlardaki kurallar");
    }

    @Test
    @DisplayName("Geri alma onaylanırken kural arada başka kümeye geçtiyse küme uygulanmaz")
    void revertIsCheckedAgainAtApproval() {
        ChangeSet a = applied(rule(1000, "ret", "guest_net", "web_server", "icmp", "any"));
        ChangeSet inverse = workflow.revert(a.id(), "uzman");
        applied(rule(1000, "ret", "guest_net", "web_server", "icmp", "any", "sil"));
        ChangeSet c = applied(rule(1000, "ret", "guest_net", "web_server", "icmp", "any"));
        ChangeSet result = workflow.approve(inverse.id(), "uzman", null);
        assertThat(result.status()).isEqualTo(ChangeSetStatus.OUTDATED);
        assertThat(result.detail()).contains("artık #" + a.id() + " kümesinin değil (#" + c.id() + ")");
        assertThat(inverse.revertOf()).isEqualTo(a.id());
        assertThat(controller.userRules()).hasSize(1);
    }

    @Test
    @DisplayName("Ryu kuralları kaybedip başka küme aynısını yeniden kurduysa kural o kümenindir")
    void reinstalledRuleBelongsToTheReinstaller() {
        ChangeSet a = applied(rule(1000, "ret", "guest_net", "web_server", "icmp", "any"));
        controller.userRules().forEach(controller::remove); // denetleyici yeniden başladı
        ChangeSet c = applied(rule(1000, "ret", "guest_net", "web_server", "icmp", "any"));
        assertThatThrownBy(() -> workflow.revert(a.id(), "uzman"))
                .isInstanceOf(WorkflowException.InvalidTransition.class).hasMessageContaining("#" + c.id());
        assertThat(workflow.revert(c.id(), "uzman").changes()).hasSize(1);
    }

    @Test
    @DisplayName("Port aralığı ağda port başına durur; geri alma hepsini siler, doğrulama hepsini arar")
    void portRangesAreRevertedPerPort() {
        ChangeSet cs = applied(rule(1000, "ret", "guest_net", "web_server", "tcp", "8000-8002"));
        assertThat(controller.userRules()).hasSize(3);
        assertThat(verification.verify(cs.id())).singleElement().satisfies(r -> {
            assertThat(r.port()).isEqualTo(8000);
            assertThat(r.verdict()).isEqualTo(Verdict.UYUMLU);
        });
        ChangeSet inverse = workflow.revert(cs.id(), "uzman");
        assertThat(inverse.changes()).hasSize(3).allMatch(PlannedChange::isDelete);
        workflow.approve(inverse.id(), "uzman", null);
        assertThat(controller.userRules()).isEmpty();
    }

    @Test
    @DisplayName("Yalnızca bazı anahtarlarda duran silinmiş kural her yere geri eklenmez")
    void partialSwitchRulesAreNotRestoredEverywhere() {
        FakeController two = new FakeController(SW1, IntentWorkflowServiceTest.SW2);
        two.seedOn(SW1, AclRule.of("x", 1000, "ret", "10.0.3.0/24", "10.0.1.10/32", "icmp", "any"));
        LlmProvider.Scripted script = LlmProvider.scripted();
        IntentWorkflowService wf = new IntentWorkflowService(new TranslationService(script, LlmProperties.DEFAULTS),
                two, ConflictDetector.withDefaults(), CONTEXT, new InMemoryChangeSetRepository(), Clock.systemUTC());
        script.enqueue(ir(rule(1000, "ret", "guest_net", "web_server", "icmp", "any", "sil"),
                rule(1000, "ret", "guest_net", "web_server", "tcp", "https")));
        ChangeSet cs = wf.approve(wf.submit("deneme", "talep").id(), "uzman", null);
        assertThat(cs.status()).isEqualTo(ChangeSetStatus.APPLIED);
        ChangeSet inverse = wf.revert(cs.id(), "uzman");
        assertThat(inverse.changes()).singleElement().matches(PlannedChange::isDelete);
        assertThat(inverse.detail()).contains("yalnızca " + SW1 + " anahtarındaydı, elle geri eklenmeli");
    }

    @Test
    @DisplayName("Ağda olmayan eklenmiş kural ve ağda duran silinmiş kural uyumsuzdur; deneme yapılmaz")
    void rulesMissingFromTheNetworkAreMismatches() {
        ChangeSet cs = applied(rule(1000, "ret", "guest_net", "web_server", "icmp", "any"));
        controller.userRules().forEach(controller::remove);
        VerificationResult missing = verification.verify(cs.id()).get(0);
        assertThat(missing.verdict()).isEqualTo(Verdict.UYUMSUZ);
        assertThat(missing.detail()).contains("ağda yok");
        assertThat(agent.probes).isEmpty();

        ChangeSet c = applied(rule(1000, "ret", "guest_net", "web_server", "icmp", "any"));
        ChangeSet delete = applied(rule(1000, "ret", "guest_net", "web_server", "icmp", "any", "sil"));
        controller.seed(c.changes().get(0).rule());
        VerificationResult stillThere = verification.verify(delete.id()).get(0);
        assertThat(stillThere.verdict()).isEqualTo(Verdict.UYUMSUZ);
        assertThat(stillThere.detail()).contains("hâlâ duruyor");
    }

    @Test
    @DisplayName("Kaynak ve hedef birlikte aranır: tek hosta giden kural için başka kaynak seçilir")
    void sourceAndDestinationArePickedTogether() {
        ChangeSet cs = applied(rule(1000, "ret", "any", "10.0.3.15", "icmp", "any"));
        verification.verify(cs.id());
        assertThat(agent.probes).containsExactly("web>10.0.3.15:icmp");
    }

    @Test
    @DisplayName("Süre dolunca kalan denemeler yapılmaz ve hata olarak işaretlenir")
    void verificationStopsAtTheDeadline() {
        ChangeSet cs = applied(rule(1000, "ret", "guest_net", "web_server", "icmp", "any"),
                rule(1000, "ret", "guest_net", "web_server", "tcp", "https"));
        Clock ticking = new Clock() {
            Instant now = Instant.parse("2026-12-20T10:00:00Z");

            @Override
            public ZoneOffset getZone() {
                return ZoneOffset.UTC;
            }

            @Override
            public Clock withZone(java.time.ZoneId zone) {
                return this;
            }

            @Override
            public Instant instant() {
                now = now.plusSeconds(40);
                return now;
            }
        };
        VerificationService slow = new VerificationService(workflow, agent, new InMemoryVerificationStore(), ticking,
                java.time.Duration.ofSeconds(60));
        List<VerificationResult> results = slow.verify(cs.id());
        assertThat(results).extracting(VerificationResult::verdict).containsExactly(Verdict.UYUMLU, Verdict.HATA);
        assertThat(results.get(1).detail()).contains("süresi (60 sn) doldu");
        assertThat(agent.probes).hasSize(1);
    }

    @Test
    @DisplayName("Aralığın ağda zaten duran portu eklenmez ve geri almada silinmez")
    void rangeOverAnExistingPortKeepsThatPort() {
        ChangeSet a = applied(rule(1000, "ret", "guest_net", "web_server", "tcp", "8001"));
        ChangeSet b = applied(rule(1000, "ret", "guest_net", "web_server", "tcp", "8000-8002"));
        assertThat(b.applyLog()).anyMatch(l -> l.startsWith("zaten ağda") && l.endsWith("tcp 8001"));
        assertThat(controller.userRules()).hasSize(3);
        ChangeSet inverse = workflow.revert(b.id(), "uzman");
        assertThat(inverse.changes()).hasSize(2).extracting(c -> c.rule().destinationPort().from())
                .containsExactlyInAnyOrder(8000, 8002);
        workflow.approve(inverse.id(), "uzman", null);
        assertThat(controller.userRules()).singleElement()
                .satisfies(r -> assertThat(r.rule().destinationPort().from()).isEqualTo(8001));
        assertThat(workflow.ruleOrigins().values()).extracting(ChangeSet::id).containsOnly(a.id());
    }

    @Test
    @DisplayName("Aynı kümedeki örtüşen aralıklar ortak portu bir kez ekler, geri almada bir kez siler")
    void overlappingRangesInOneChangeSet() {
        ChangeSet cs = applied(rule(1000, "ret", "guest_net", "web_server", "tcp", "8000-8002"),
                rule(1000, "ret", "guest_net", "web_server", "tcp", "8002-8004"));
        assertThat(controller.userRules()).hasSize(5);
        ChangeSet inverse = workflow.revert(cs.id(), "uzman");
        assertThat(inverse.changes()).hasSize(5);
        assertThat(workflow.approve(inverse.id(), "uzman", null).status()).isEqualTo(ChangeSetStatus.APPLIED);
        assertThat(controller.userRules()).isEmpty();
    }

    @Test
    @DisplayName("Geri alma kümesi düzeltilemez; onay beklerken yeni anahtar bağlanırsa geri ekleme yapılmaz")
    void revertSetsCannotBeRevisedAndSwitchesAreRechecked() {
        AclRule old = AclRule.of("x", 1000, "ret", "10.0.3.0/24", "10.0.1.10/32", "icmp", "any");
        controller.seed(old);
        ChangeSet cs = applied(rule(1000, "ret", "guest_net", "web_server", "icmp", "any", "sil"));
        ChangeSet inverse = workflow.revert(cs.id(), "uzman");
        assertThatThrownBy(() -> workflow.revise(inverse.id(), "uzman", "başka türlü olsun"))
                .isInstanceOf(WorkflowException.InvalidTransition.class).hasMessageContaining("geri alma kümesidir");
        controller.seedOn(IntentWorkflowServiceTest.SW2, AclRule.of("y", 900, "ret", "10.0.4.0/24", "10.0.1.10/32",
                "icmp", "any")); // yeni anahtar
        ChangeSet result = workflow.approve(inverse.id(), "uzman", null);
        assertThat(result.status()).isEqualTo(ChangeSetStatus.OUTDATED);
        assertThat(result.detail()).contains("ağda şimdi başka anahtar da var");
    }

    private List<String> contents() {
        return controller.listRules().stream().map(r -> r.rule().priority() + " " + r.rule().action() + " "
                + r.rule().source() + ">" + r.rule().destination() + " " + r.rule().protocol() + " "
                + r.rule().destinationPort()).toList();
    }
}
