package com.intentacl.workflow;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.intentacl.adapter.ControllerException;
import com.intentacl.adapter.ControllerRule;
import com.intentacl.conflict.ConflictDetector;
import com.intentacl.conflict.ConflictType;
import com.intentacl.conflict.ProtectedFlow;
import com.intentacl.context.NetworkContext;
import com.intentacl.llm.LlmProperties;
import com.intentacl.llm.LlmProvider;
import com.intentacl.rule.AclRule;
import com.intentacl.translation.TranslationService;
import com.intentacl.validation.RuleOperation;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * İş akışı yöneticisi (YB-04): durum geçişleri, onay anında yeniden denetim, uygulama sırası ve
 * hata hâlinde geri alma. LLM ve denetleyici sahtedir; çakışma denetleyicisi gerçektir.
 */
class IntentWorkflowServiceTest {

    static final String SW1 = "0000000000000001";
    static final String SW2 = "0000000000000002";
    static final ProtectedFlow MGMT_SSH = ProtectedFlow.of("k1", "Yönetimden web sunucusuna SSH",
            "10.0.9.0/24", "10.0.1.10/32", "tcp", "22");
    static final NetworkContext CONTEXT = new NetworkContext(
            NetworkContext.load(Path.of("../datasets/envanter.json"), null).inventory(), List.of(MGMT_SSH));

    // Ağda doğrudan duran kurallar (adresler datasets/envanter.json'dakilerdir)
    static final AclRule GUEST_WEB_ICMP = AclRule.of("x", 1000, "ret", "10.0.3.0/24", "10.0.1.10/32", "icmp", "any");
    static final AclRule MGMT_WEB_SSH = AclRule.of("x", 2000, "izin", "10.0.9.0/24", "10.0.1.10/32", "tcp", "22");
    static final AclRule ANY_WEB_DENY = AclRule.of("x", 1000, "ret", "any", "10.0.1.10/32", "any", "any");

    FakeController controller = new FakeController(SW1);
    LlmProvider.Scripted llm = LlmProvider.scripted();
    ChangeSetRepository repository = repository();
    IntentWorkflowService service = service();

    /** Alt sınıf ({@code persistence.WorkflowOnDatabaseTest}) bütün senaryoları veritabanıyla yineler. */
    ChangeSetRepository repository() {
        return new InMemoryChangeSetRepository();
    }

    IntentWorkflowService service() {
        return new IntentWorkflowService(new TranslationService(llm, LlmProperties.DEFAULTS), controller,
                ConflictDetector.withDefaults(), CONTEXT, repository,
                Clock.fixed(Instant.parse("2026-12-17T10:00:00Z"), ZoneOffset.UTC));
    }

    static String ir(String... rules) {
        return "{\"durum\":\"tamam\",\"kurallar\":[" + String.join(",", rules) + "]}";
    }

    static String rule(int priority, String action, String src, String dst, String proto, String port) {
        return rule(priority, action, src, dst, proto, port, null);
    }

    static String rule(int priority, String action, String src, String dst, String proto, String port, String op) {
        return String.format("{\"oncelik\":%d,\"eylem\":\"%s\",\"kaynak\":\"%s\",\"hedef\":\"%s\",\"protokol\":\"%s\","
                        + "\"hedef_port\":\"%s\",\"gerekce\":\"deneme\"%s}", priority, action, src, dst, proto, port,
                op == null ? "" : ",\"islem\":\"" + op + "\"");
    }

    ChangeSet submit(String... replies) {
        llm.enqueue(replies);
        return service.submit("deneme niyeti", "uzman");
    }

    // ------------------------------------------------------------------ ağdaki kuralların kaynağı

    @Test
    void ruleOriginsFollowAddsAndDeletesInTheOrderTheyWereApplied() {
        String key = com.intentacl.adapter.RyuRuleMapper.contentKey(GUEST_WEB_ICMP);
        controller.seed(MGMT_WEB_SSH); // IntentACL dışından konmuş kural
        ChangeSet rejected = submit(ir(rule(1000, "ret", "guest_net", "web_server", "icmp", "any")));
        service.reject(rejected.id(), "uzman", "gerek yok");
        assertThat(service.ruleOrigins()).isEmpty();

        ChangeSet added = service.approve(submit(ir(rule(1000, "ret", "guest_net", "web_server", "icmp", "any"))).id(),
                "uzman", null);
        assertThat(added.status()).isEqualTo(ChangeSetStatus.APPLIED);
        assertThat(service.ruleOrigins()).containsOnlyKeys(key);
        assertThat(service.ruleOrigins().get(key).id()).isEqualTo(added.id());
        assertThat(service.ruleOrigins()).doesNotContainKey(com.intentacl.adapter.RyuRuleMapper.contentKey(MGMT_WEB_SSH));

        ChangeSet deleted = service.approve(
                submit(ir(rule(1000, "ret", "guest_net", "web_server", "icmp", "any", "sil"))).id(), "uzman", null);
        assertThat(deleted.status()).isEqualTo(ChangeSetStatus.APPLIED);
        assertThat(service.ruleOrigins()).isEmpty();

        ChangeSet again = service.approve(submit(ir(rule(1000, "ret", "guest_net", "web_server", "icmp", "any"))).id(),
                "uzman", null);
        assertThat(service.ruleOrigins().get(key).id()).isEqualTo(again.id());
    }

    // ------------------------------------------------------------------ düzeltme isteği ve görevler ayrılığı

    @Test
    void reviseRetranslatesWithTheExpertsReasonAndLinksBothChangeSets() {
        ChangeSet first = submit(ir(rule(1000, "ret", "guest_net", "db_server", "any", "any")));
        llm.enqueue(ir(rule(1000, "ret", "guest_net", "db_server", "tcp", "https")));

        ChangeSet second = service.revise(first.id(), "denetci", "yalnızca HTTPS engellensin");

        assertThat(second.id()).isEqualTo(first.id() + 1);
        assertThat(second.revisionOf()).isEqualTo(first.id());
        assertThat(second.submittedBy()).isEqualTo(first.submittedBy());
        assertThat(second.intent()).isEqualTo(first.intent());
        assertThat(second.status()).isEqualTo(ChangeSetStatus.PENDING_APPROVAL);
        assertThat(second.detail()).startsWith("denetci düzeltme istedi (#" + first.id() + ": yalnızca HTTPS engellensin)");
        assertThat(second.changes()).singleElement().satisfies(c -> assertThat(c.portName()).isEqualTo("https"));
        String prompt = llm.received().get(llm.received().size() - 1).user();
        assertThat(prompt).contains("UZMAN DÜZELTME İSTEĞİ", "yalnızca HTTPS engellensin", "\"islem\":\"ekle\"",
                "\"kaynak\":\"guest_net\"", "deneme niyeti", "Önceki öneri onaylanmadı, onu temel alma",
                "gerekçe geçerlidir");
        assertThat(llm.received().get(0).user()).doesNotContain("UZMAN DÜZELTME");

        ChangeSet old = service.get(first.id());
        assertThat(old.status()).isEqualTo(ChangeSetStatus.REVISED);
        assertThat(old.revisedAs()).isEqualTo(second.id());
        assertThat(old.decision().approved()).isFalse();
        assertThat(old.decision().note()).isEqualTo("yalnızca HTTPS engellensin");
        assertThat(old.detail()).contains("#" + second.id());
        assertThat(service.history(first.id())).extracting(StatusEvent::status, StatusEvent::actor).containsExactly(
                org.assertj.core.groups.Tuple.tuple(ChangeSetStatus.PENDING_APPROVAL, "uzman"),
                org.assertj.core.groups.Tuple.tuple(ChangeSetStatus.REVISED, "denetci"));
        assertThatThrownBy(() -> service.approve(first.id(), "uzman", null))
                .isInstanceOf(WorkflowException.InvalidTransition.class);
        assertThat(controller.calls).isEmpty();
        assertThat(service.approve(second.id(), "uzman", null).status()).isEqualTo(ChangeSetStatus.APPLIED);
    }

    @Test
    void blockedChangeSetCanBeRevisedAndAFailedRetranslationIsKept() {
        ChangeSet blocked = submit(ir(rule(1000, "ret", "any", "web_server", "tcp", "ssh")));
        llm.enqueue("bozuk", "bozuk", "bozuk");

        ChangeSet retried = service.revise(blocked.id(), "uzman", "yönetim ağını hariç tut");

        assertThat(retried.status()).isEqualTo(ChangeSetStatus.TRANSLATION_FAILED);
        assertThat(retried.revisionOf()).isEqualTo(blocked.id());
        // Her yeniden denemede uzman notu durur, şema hatasının özeti ardına eklenir
        assertThat(llm.received().subList(1, 4)).allSatisfy(r -> assertThat(r.user()).contains("yönetim ağını hariç tut"));
        assertThat(llm.received().get(2).user()).contains("JSON");
        assertThat(service.get(blocked.id()).status()).isEqualTo(ChangeSetStatus.REVISED);
    }

    @Test
    void reviseIsOnlyForUndecidedChangeSetsAndNeedsAReason() {
        ChangeSet unclear = submit("{\"durum\":\"belirsiz\",\"soru\":\"Hangi ağ?\"}");
        ChangeSet pending = submit(ir(rule(1000, "ret", "guest_net", "db_server", "any", "any")));
        int calls = llm.callCount();

        assertThatThrownBy(() -> service.revise(unclear.id(), "uzman", "neden"))
                .isInstanceOf(WorkflowException.InvalidTransition.class).hasMessageContaining("NEEDS_CLARIFICATION");
        assertThatThrownBy(() -> service.revise(pending.id(), "uzman", " "))
                .isInstanceOf(WorkflowException.InvalidInput.class).hasMessageContaining("gerekçe");
        assertThatThrownBy(() -> service.revise(pending.id(), "uzman", "x".repeat(1001)))
                .isInstanceOf(WorkflowException.InvalidInput.class).hasMessageContaining("1000");
        assertThatThrownBy(() -> service.revise(99, "uzman", "neden")).isInstanceOf(WorkflowException.NotFound.class);
        assertThat(llm.callCount()).isEqualTo(calls);
        assertThat(service.get(pending.id()).status()).isEqualTo(ChangeSetStatus.PENDING_APPROVAL);
    }

    @Test
    void reviseThatLosesARaceToAnotherDecisionSavesNothing() {
        ChangeSet pending = submit(ir(rule(1000, "ret", "guest_net", "db_server", "any", "any")));
        llm.enqueue(ir(rule(1000, "ret", "guest_net", "db_server", "tcp", "https")));
        LlmProvider racing = new LlmProvider() {
            public String name() {
                return llm.name();
            }

            public String model() {
                return llm.model();
            }

            public com.intentacl.llm.LlmResponse complete(com.intentacl.llm.LlmRequest request) {
                // Model düşünürken başka bir uzman kümeyi reddeder
                service.reject(pending.id(), "baska", "gerek yok");
                return llm.complete(request);
            }
        };
        IntentWorkflowService slow = new IntentWorkflowService(new TranslationService(racing, LlmProperties.DEFAULTS),
                controller, ConflictDetector.withDefaults(), CONTEXT, repository, Clock.systemUTC());

        assertThatThrownBy(() -> slow.revise(pending.id(), "uzman", "yalnızca HTTPS"))
                .isInstanceOf(WorkflowException.InvalidTransition.class).hasMessageContaining("REJECTED");
        assertThat(service.list(null)).extracting(ChangeSet::id).containsExactly(pending.id());
        assertThat(service.get(pending.id()).revisedAs()).isNull();
    }

    @Test
    void reviseIsDroppedWhenTheChangeSetChangedWhileTranslating() {
        ChangeSet pending = submit(ir(rule(1000, "ret", "guest_net", "db_server", "any", "any")));
        llm.enqueue(ir(rule(1000, "ret", "guest_net", "db_server", "tcp", "https")));
        LlmProvider racing = new LlmProvider() {
            public String name() {
                return llm.name();
            }

            public String model() {
                return llm.model();
            }

            public com.intentacl.llm.LlmResponse complete(com.intentacl.llm.LlmRequest request) {
                // Model düşünürken başka bir uzmanın onayında ağ yeniden okunur ve küme engellenir;
                // BLOCKED da düzeltilebilir bir durumdur ama uzman eski hâline bakıyordu
                repository.save(service.get(pending.id()).transition(ChangeSetStatus.BLOCKED, "ağ değişti",
                        Instant.parse("2026-12-17T10:05:00Z")));
                return llm.complete(request);
            }
        };
        IntentWorkflowService slow = new IntentWorkflowService(new TranslationService(racing, LlmProperties.DEFAULTS),
                controller, ConflictDetector.withDefaults(), CONTEXT, repository, Clock.systemUTC());

        assertThatThrownBy(() -> slow.revise(pending.id(), "uzman", "yalnızca HTTPS"))
                .isInstanceOf(WorkflowException.InvalidTransition.class).hasMessageContaining("değişti");
        assertThat(service.list(null)).extracting(ChangeSet::id).containsExactly(pending.id());
        assertThat(service.get(pending.id()).status()).isEqualTo(ChangeSetStatus.BLOCKED);
    }

    @Test
    void revisionIsWrittenAllOrNothing() {
        ChangeSet pending = submit(ir(rule(1000, "ret", "guest_net", "db_server", "any", "any")));
        List<StatusEvent> before = service.history(pending.id());
        ChangeSet replacement = new ChangeSet(0, "x", "ayse", Instant.EPOCH, Instant.EPOCH,
                ChangeSetStatus.PENDING_APPROVAL, "x", pending.translation(), List.of(), pending.conflicts(), null,
                List.of(), pending.id(), null);

        assertThatThrownBy(() -> repository.saveRevision(replacement, newId -> {
            throw new IllegalStateException("eski küme kapatılamadı");
        })).hasMessageContaining("kapatılamadı");
        assertThat(repository.findAll()).extracting(ChangeSet::id).containsExactly(pending.id());
        assertThat(repository.history(pending.id())).isEqualTo(before);
        assertThat(repository.history(pending.id() + 1)).isEmpty();
        // Sonraki ekleme aynı kimliği alır: başarısız işlem kimlik harcamaz
        assertThat(repository.save(replacement).id()).isEqualTo(pending.id() + 1);
    }

    @Test
    void separationOfDutiesStopsApprovingOnesOwnIntent() {
        IntentWorkflowService strict = new IntentWorkflowService(new TranslationService(llm, LlmProperties.DEFAULTS),
                controller, ConflictDetector.withDefaults(), CONTEXT, repository, Clock.systemUTC(), true);
        assertThat(strict.separationOfDuties()).isTrue();
        assertThat(service.separationOfDuties()).isFalse();
        llm.enqueue(ir(rule(1000, "ret", "guest_net", "db_server", "any", "any")));
        ChangeSet cs = strict.submit("deneme niyeti", "ayse");

        assertThatThrownBy(() -> strict.approve(cs.id(), "ayse", null))
                .isInstanceOf(WorkflowException.NotAllowed.class).hasMessageContaining("Görevler ayrılığı");
        assertThat(strict.get(cs.id()).status()).isEqualTo(ChangeSetStatus.PENDING_APPROVAL);
        assertThat(controller.calls).isEmpty();
        assertThat(strict.approve(cs.id(), "uzman", null).status()).isEqualTo(ChangeSetStatus.APPLIED);
    }

    // ------------------------------------------------------------------ niyet girişi

    @Test
    void addIntentWaitsForApprovalThenIsApplied() {
        ChangeSet cs = submit(ir(rule(1000, "ret", "guest_net", "db_server", "any", "any")));

        assertThat(cs.id()).isEqualTo(1);
        assertThat(cs.status()).isEqualTo(ChangeSetStatus.PENDING_APPROVAL);
        assertThat(cs.detail()).contains("Çakışma yok");
        assertThat(cs.changes()).singleElement().satisfies(c -> {
            assertThat(c.operation()).isEqualTo(RuleOperation.ADD);
            assertThat(c.sourceName()).isEqualTo("guest_net");
            assertThat(c.rule().destination().toString()).isEqualTo("10.0.2.20/32");
        });
        assertThat(cs.translation().attempts()).hasSize(1);
        assertThat(controller.calls).isEmpty();

        ChangeSet done = service.approve(cs.id(), "uzman", "uygun");

        assertThat(done.status()).isEqualTo(ChangeSetStatus.APPLIED);
        assertThat(done.decision().approved()).isTrue();
        assertThat(done.decision().note()).isEqualTo("uygun");
        assertThat(done.applyLog()).singleElement().asString().startsWith("eklendi:").contains(SW1 + "/2");
        assertThat(controller.userRules()).hasSize(1);
        assertThat(controller.prepareCount).isEqualTo(1);
        assertThat(service.get(cs.id())).isEqualTo(done);
    }

    @Test
    void ambiguousIntentNeedsClarificationAndCannotBeApproved() {
        ChangeSet cs = submit("{\"durum\":\"belirsiz\",\"soru\":\"Hangi sunucuyu kastettiniz?\"}");

        assertThat(cs.status()).isEqualTo(ChangeSetStatus.NEEDS_CLARIFICATION);
        assertThat(cs.translation().question()).isEqualTo("Hangi sunucuyu kastettiniz?");
        assertThat(cs.detail()).contains("Hangi sunucuyu kastettiniz?");
        assertThat(cs.changes()).isEmpty();
        assertThatThrownBy(() -> service.approve(cs.id(), "uzman", null))
                .isInstanceOf(WorkflowException.InvalidTransition.class).hasMessageContaining("NEEDS_CLARIFICATION");
        assertThatThrownBy(() -> service.reject(cs.id(), "uzman", "gerek yok"))
                .isInstanceOf(WorkflowException.InvalidTransition.class);
    }

    @Test
    void translationFailureIsRecordedWithEveryAttempt() {
        ChangeSet cs = submit("bozuk", "bozuk", "bozuk");

        assertThat(cs.status()).isEqualTo(ChangeSetStatus.TRANSLATION_FAILED);
        assertThat(cs.translation().attempts()).hasSize(3);
        assertThat(cs.translation().failure()).isEqualTo(cs.detail()).contains("3 denemede");
        assertThat(cs.translation().totalTokens()).isPositive();
        assertThat(cs.translation().totalCost()).isZero();
        assertThat(cs.translation().totalDurationMillis()).isNotNegative();
    }

    @Test
    void blockingConflictCannotBeApprovedButCanBeRejected() {
        ChangeSet cs = submit(ir(rule(1000, "ret", "any", "web_server", "tcp", "ssh")));

        assertThat(cs.status()).isEqualTo(ChangeSetStatus.BLOCKED);
        assertThat(cs.conflicts().hasBlocking()).isTrue();
        assertThat(cs.conflicts().ofType(ConflictType.PROTECTED_FLOW_VIOLATION)).isNotEmpty();
        assertThat(cs.detail()).contains("FR-22");
        assertThatThrownBy(() -> service.approve(cs.id(), "uzman", null))
                .isInstanceOf(WorkflowException.InvalidTransition.class);

        ChangeSet rejected = service.reject(cs.id(), "uzman", "yönetim erişimini keser");

        assertThat(rejected.status()).isEqualTo(ChangeSetStatus.REJECTED);
        assertThat(rejected.decision().approved()).isFalse();
        assertThat(rejected.detail()).contains("yönetim erişimini keser");
        assertThat(controller.calls).isEmpty();
        assertThatThrownBy(() -> service.reject(cs.id(), "uzman", "yine"))
                .isInstanceOf(WorkflowException.InvalidTransition.class);
    }

    @Test
    void warningsDoNotBlock() {
        controller.seed(GUEST_WEB_ICMP);
        ChangeSet cs = submit(ir(rule(1000, "ret", "guest_net", "web_server", "icmp", "any")));

        assertThat(cs.status()).isEqualTo(ChangeSetStatus.PENDING_APPROVAL);
        assertThat(cs.conflicts().isEmpty()).isFalse();
        assertThat(cs.detail()).contains("engelleyici olmayan");
    }

    // ------------------------------------------------------------------ silme

    @Test
    void deleteTargetsEveryCopyAcrossSwitches() {
        controller = new FakeController(SW1, SW2);
        service = service();
        List<ControllerRule> copies = controller.seed(GUEST_WEB_ICMP);

        ChangeSet cs = submit(ir(rule(1000, "ret", "guest_net", "web_server", "icmp", "any", "sil")));

        assertThat(cs.status()).isEqualTo(ChangeSetStatus.PENDING_APPROVAL);
        assertThat(cs.changes()).singleElement().satisfies(c -> {
            assertThat(c.isDelete()).isTrue();
            assertThat(c.controllerRuleIds()).containsExactly(copies.get(0).controllerId(), copies.get(1).controllerId());
        });

        ChangeSet done = service.approve(cs.id(), "uzman", null);

        assertThat(done.status()).isEqualTo(ChangeSetStatus.APPLIED);
        assertThat(controller.userRules()).isEmpty();
        assertThat(controller.calls).containsExactly("DELETE " + copies.get(0).controllerId(),
                "DELETE " + copies.get(1).controllerId());
    }

    // ------------------------------------------------------------------ ağ ekranından kaldırma (LLM'siz)

    @Test
    void removalFromTheNetworkScreenNeedsNoLlmAndDeletesEveryCopy() {
        controller = new FakeController(SW1, SW2);
        service = service();
        List<ControllerRule> copies = controller.seed(GUEST_WEB_ICMP);

        ChangeSet cs = service.requestRemoval(copies.get(1).controllerId(), "uzman", "arıza tespiti için ping gerekli");

        assertThat(llm.received()).isEmpty();
        assertThat(cs.status()).isEqualTo(ChangeSetStatus.PENDING_APPROVAL);
        assertThat(cs.isRemoval()).isTrue();
        assertThat(cs.intent()).isEqualTo("Ağdaki kuralı kaldır: guest_net → web_server icmp/any (ret, öncelik 1000)");
        assertThatThrownBy(() -> service.revise(cs.id(), "uzman", "başka kural"))
                .isInstanceOf(WorkflowException.InvalidTransition.class).hasMessageContaining("ağ durumu ekranından");
        assertThat(cs.detail()).contains("LLM kullanılmadı").contains("arıza tespiti için ping gerekli");
        assertThat(cs.changes()).singleElement().satisfies(c -> {
            assertThat(c.isDelete()).isTrue();
            assertThat(c.sourceName()).isEqualTo("guest_net");
            assertThat(c.rationale()).isEqualTo("arıza tespiti için ping gerekli");
            assertThat(c.controllerRuleIds()).containsExactly(copies.get(0).controllerId(), copies.get(1).controllerId());
        });

        ChangeSet done = service.approve(cs.id(), "uzman", null);
        assertThat(done.status()).isEqualTo(ChangeSetStatus.APPLIED);
        assertThat(controller.userRules()).isEmpty();
    }

    @Test
    void removalThatExposesAProtectedFlowIsBlockedLikeAnyOtherChange() {
        controller.seed(MGMT_WEB_SSH);
        controller.seed(ANY_WEB_DENY);
        String allow = controller.userRules().stream().filter(r -> r.rule().priority() == 2000).findFirst()
                .orElseThrow().controllerId();

        ChangeSet cs = service.requestRemoval(allow, "uzman", "gereksiz izin");

        assertThat(cs.status()).isEqualTo(ChangeSetStatus.BLOCKED);
    }

    @Test
    void removalOfAnUnknownRuleOrWithoutReasonIsRejected() {
        controller.seed(GUEST_WEB_ICMP);
        assertThatThrownBy(() -> service.requestRemoval(SW1 + "/999", "uzman", "x"))
                .isInstanceOf(WorkflowException.InvalidInput.class).hasMessageContaining("varsayılan politika");
        String id = controller.userRules().get(0).controllerId();
        assertThatThrownBy(() -> service.requestRemoval(id, "uzman", " "))
                .isInstanceOf(WorkflowException.InvalidInput.class);
        assertThatThrownBy(() -> service.requestRemoval(id, "uzman", "x".repeat(301)))
                .isInstanceOf(WorkflowException.InvalidInput.class).hasMessageContaining("300");
        assertThat(repository.findAll()).isEmpty();
    }

    @Test
    void deletingAnAllowThatExposesADenyIsBlocked() {
        controller.seed(MGMT_WEB_SSH);
        controller.seed(ANY_WEB_DENY);

        ChangeSet cs = submit(ir(rule(2000, "izin", "mgmt_net", "web_server", "tcp", "ssh", "sil")));

        assertThat(cs.status()).isEqualTo(ChangeSetStatus.BLOCKED);
        assertThat(cs.conflicts().conflicts()).anySatisfy(c -> assertThat(c.description()).contains("silinirse"));
    }

    @Test
    void approvalFailsAsOutdatedWhenTheDeleteTargetIsGone() {
        List<ControllerRule> copies = controller.seed(GUEST_WEB_ICMP);
        ChangeSet cs = submit(ir(rule(1000, "ret", "guest_net", "web_server", "icmp", "any", "sil")));
        controller.remove(copies.get(0));

        ChangeSet done = service.approve(cs.id(), "uzman", null);

        assertThat(done.status()).isEqualTo(ChangeSetStatus.OUTDATED);
        assertThat(done.detail()).contains("ağda artık yok");
        assertThat(controller.calls).isEmpty();
        // Hazırlık ağı okumadan önce yapılır; ağa kural yazmaz.
        assertThat(controller.prepareCount).isEqualTo(1);
    }

    @Test
    void approvalReChecksConflictsAgainstTheCurrentNetwork() {
        // Hazırlanırken daha yüksek öncelikli ikinci bir izin, korunan akışı açık tutuyordu; silme güvenliydi.
        controller.seed(MGMT_WEB_SSH);
        controller.seed(ANY_WEB_DENY);
        List<ControllerRule> higher = controller.seed(AclRule.of("x", 3000, "izin", "10.0.9.0/24", "10.0.1.10/32",
                "tcp", "22"));
        ChangeSet cs = submit(ir(rule(2000, "izin", "mgmt_net", "web_server", "tcp", "ssh", "sil")));
        assertThat(cs.status()).as(cs.conflicts().toString()).isEqualTo(ChangeSetStatus.PENDING_APPROVAL);
        // Onaydan önce biri o izni ağdan kaldırdı.
        controller.remove(higher.get(0));

        ChangeSet done = service.approve(cs.id(), "uzman", null);

        assertThat(done.status()).isEqualTo(ChangeSetStatus.BLOCKED);
        assertThat(done.detail()).contains("yeniden okundu");
        assertThat(done.conflicts().hasBlocking()).isTrue();
        assertThat(controller.calls).isEmpty();
    }

    // ------------------------------------------------------------------ uygulama sırası ve geri alma

    @Test
    void applyOrderNeverOpensAGapForProtectedTraffic() {
        List<ControllerRule> deny = controller.seed(GUEST_WEB_ICMP);
        List<ControllerRule> allow = controller.seed(AclRule.of("x", 3000, "izin", "10.0.9.0/24", "10.0.1.20/32",
                "tcp", "22"));
        ChangeSet cs = submit(ir(
                rule(3000, "izin", "mgmt_net", "file_server", "tcp", "ssh", "sil"),
                rule(900, "ret", "staff_net", "file_server", "any", "any"),
                rule(950, "izin", "staff_net", "file_server", "tcp", "https"),
                rule(1000, "ret", "guest_net", "web_server", "icmp", "any", "sil")));
        assertThat(cs.status()).isEqualTo(ChangeSetStatus.PENDING_APPROVAL);

        ChangeSet done = service.approve(cs.id(), "uzman", null);

        assertThat(done.status()).isEqualTo(ChangeSetStatus.APPLIED);
        assertThat(done.detail()).startsWith("4 ");
        assertThat(controller.calls).containsExactly(
                "DELETE " + deny.get(0).controllerId(),
                "ADD izin 10.0.4.0/24 10.0.1.20/32",
                "ADD ret 10.0.4.0/24 10.0.1.20/32",
                "DELETE " + allow.get(0).controllerId());
    }

    @Test
    void failureRollsBackEverythingDoneSoFar() {
        controller.seed(GUEST_WEB_ICMP);
        ChangeSet cs = submit(ir(
                rule(1000, "ret", "guest_net", "web_server", "icmp", "any", "sil"),
                rule(1000, "ret", "guest_net", "db_server", "any", "any"),
                rule(1001, "ret", "lab_net", "db_server", "any", "any")));
        controller.failAdd = r -> r.source().toString().equals("10.0.5.0/24");

        ChangeSet done = service.approve(cs.id(), "uzman", null);

        assertThat(done.status()).isEqualTo(ChangeSetStatus.APPLY_FAILED);
        assertThat(done.detail()).contains("geri alındı").doesNotContain("UYARI");
        assertThat(done.applyLog()).anySatisfy(l -> assertThat(l).startsWith("HATA:"));
        assertThat(done.applyLog()).filteredOn(l -> l.startsWith("geri alındı")).hasSize(2);
        // Ağ, kümeden önceki içeriğine döndü: yalnızca yeniden eklenen ICMP ret kuralı.
        assertThat(controller.userRules()).singleElement()
                .satisfies(r -> assertThat(r.rule().protocol().irValue()).isEqualTo("icmp"));
    }

    @Test
    void rollbackFailureIsReported() {
        ChangeSet cs = submit(ir(
                rule(1000, "ret", "guest_net", "db_server", "any", "any"),
                rule(1001, "ret", "lab_net", "db_server", "any", "any")));
        controller.failAdd = r -> r.source().toString().equals("10.0.5.0/24");
        controller.failDelete = r -> true;

        ChangeSet done = service.approve(cs.id(), "uzman", null);

        assertThat(done.status()).isEqualTo(ChangeSetStatus.APPLY_FAILED);
        assertThat(done.detail()).contains("UYARI").contains("elle denetlenmeli");
        assertThat(done.applyLog()).anySatisfy(l -> assertThat(l).startsWith("GERİ ALINAMADI"));
    }

    @Test
    void failureWhileDeletingRestoresTheGroup() {
        controller = new FakeController(SW1, SW2);
        service = service();
        List<ControllerRule> copies = controller.seed(GUEST_WEB_ICMP);
        ChangeSet cs = submit(ir(rule(1000, "ret", "guest_net", "web_server", "icmp", "any", "sil")));
        controller.failDelete = r -> r.controllerId().equals(copies.get(1).controllerId());

        ChangeSet done = service.approve(cs.id(), "uzman", null);

        assertThat(done.status()).isEqualTo(ChangeSetStatus.APPLY_FAILED);
        assertThat(done.applyLog()).anySatisfy(l -> assertThat(l).startsWith("geri alındı: silinen"));
    }

    // ------------------------------------------------------------------ Codex incelemesi (17.12.2026)

    @Test
    void rollbackRestoresADeletedRuleOnlyOnItsOwnSwitch() {
        controller = new FakeController(SW1, SW2);
        service = service();
        ControllerRule onlyOnSw1 = controller.seedOn(SW1, GUEST_WEB_ICMP);
        ChangeSet cs = submit(ir(
                rule(1000, "ret", "guest_net", "web_server", "icmp", "any", "sil"),
                rule(1000, "ret", "lab_net", "db_server", "any", "any")));
        controller.failAdd = r -> r.source().toString().equals("10.0.5.0/24");

        ChangeSet done = service.approve(cs.id(), "uzman", null);

        assertThat(done.status()).isEqualTo(ChangeSetStatus.APPLY_FAILED);
        assertThat(done.detail()).contains("doğrulandı");
        assertThat(controller.calls).containsExactly("DELETE " + onlyOnSw1.controllerId(),
                "ADD " + SW1 + " ret 10.0.3.0/24 10.0.1.10/32");
        assertThat(controller.userRules()).singleElement().satisfies(r -> assertThat(r.switchId()).isEqualTo(SW1));
    }

    @Test
    void rollbackStopsAtTheFirstFailedStepSoProtectionIsNotRemoved() {
        // 200'lük SSH izni 300'lüğüyle değiştiriliyor; altta geniş bir ret var.
        controller.seed(AclRule.of("x", 200, "izin", "10.0.9.0/24", "10.0.1.10/32", "tcp", "22"));
        controller.seed(AclRule.of("x", 100, "ret", "any", "10.0.1.10/32", "any", "any"));
        List<ControllerRule> other = controller.seed(AclRule.of("x", 250, "izin", "10.0.4.0/24", "10.0.1.20/32", "any", "any"));
        ChangeSet cs = submit(ir(
                rule(300, "izin", "mgmt_net", "web_server", "tcp", "ssh"),
                rule(200, "izin", "mgmt_net", "web_server", "tcp", "ssh", "sil"),
                rule(250, "izin", "staff_net", "file_server", "any", "any", "sil")));
        assertThat(cs.status()).as(cs.conflicts().toString()).isEqualTo(ChangeSetStatus.PENDING_APPROVAL);
        // 200'lük izin silindikten sonra ikinci silme başarısız; eski izni geri koymak da başarısız.
        controller.failDelete = r -> r.controllerId().equals(other.get(0).controllerId());
        controller.failAdd = r -> r.priority() == 200;

        ChangeSet done = service.approve(cs.id(), "uzman", null);

        assertThat(done.status()).isEqualTo(ChangeSetStatus.APPLY_FAILED);
        assertThat(done.detail()).contains("UYARI").contains("denenmedi");
        // Yeni izin (300) ağda kaldı: SSH hâlâ açık.
        assertThat(controller.userRules()).anySatisfy(r -> assertThat(r.rule().priority()).isEqualTo(300));
        assertThat(done.applyLog()).anySatisfy(l -> assertThat(l).startsWith("geri alma durduruldu"));
    }

    @Test
    void identicalRuleAlreadyInTheNetworkIsNotAddedAgain() {
        List<ControllerRule> existing = controller.seed(AclRule.of("x", 1000, "ret", "10.0.3.0/24", "10.0.2.20/32",
                "any", "any"));
        ChangeSet cs = submit(ir(
                rule(1000, "ret", "guest_net", "db_server", "any", "any"),
                rule(1000, "ret", "lab_net", "db_server", "any", "any")));
        controller.failAdd = r -> r.source().toString().equals("10.0.5.0/24");

        ChangeSet done = service.approve(cs.id(), "uzman", null);

        assertThat(done.applyLog()).anySatisfy(l -> assertThat(l).startsWith("zaten ağda"));
        assertThat(controller.userRules()).containsExactlyElementsOf(existing);
        assertThat(done.detail()).contains("doğrulandı");
    }

    @Test
    void deleteBecomesOutdatedWhenTheRuleAppearsOnAnotherSwitch() {
        controller = new FakeController(SW1, SW2);
        service = service();
        controller.seedOn(SW1, GUEST_WEB_ICMP);
        ChangeSet cs = submit(ir(rule(1000, "ret", "guest_net", "web_server", "icmp", "any", "sil")));
        controller.seedOn(SW2, GUEST_WEB_ICMP);

        ChangeSet done = service.approve(cs.id(), "uzman", null);

        assertThat(done.status()).isEqualTo(ChangeSetStatus.OUTDATED);
        assertThat(done.detail()).contains("başka anahtarlarda");
        assertThat(controller.calls).isEmpty();
    }

    @Test
    void protectedFlowViolationBlocksEvenWhenItsSeverityIsLowered() {
        service = new IntentWorkflowService(new TranslationService(llm, LlmProperties.DEFAULTS), controller,
                ConflictDetector.withDefaults(java.util.Map.of(ConflictType.PROTECTED_FLOW_VIOLATION,
                        com.intentacl.conflict.Severity.WARNING)),
                CONTEXT, repository, Clock.systemUTC());

        ChangeSet cs = submit(ir(rule(1000, "ret", "any", "web_server", "tcp", "ssh")));

        assertThat(cs.conflicts().hasBlocking()).isFalse();
        assertThat(cs.status()).isEqualTo(ChangeSetStatus.BLOCKED);
        assertThat(IntentWorkflowService.blocks(cs.conflicts())).isTrue();
    }

    @Test
    void prepareFailureKeepsTheApprovalRetryable() {
        ChangeSet cs = submit(ir(rule(1000, "ret", "guest_net", "db_server", "any", "any")));
        controller.failPrepare = true;

        assertThatThrownBy(() -> service.approve(cs.id(), "uzman", null)).isInstanceOf(ControllerException.class);
        assertThat(service.get(cs.id()).status()).isEqualTo(ChangeSetStatus.PENDING_APPROVAL);

        controller.failPrepare = false;
        assertThat(service.approve(cs.id(), "uzman", null).status()).isEqualTo(ChangeSetStatus.APPLIED);
    }

    @Test
    void rollbackIsVerifiedAgainstTheNetwork() {
        // POST kabul edildi ama yanıt gelmedi: geri alma adımı yok, kural ağda kaldı.
        ChangeSet cs = submit(ir(rule(1000, "ret", "guest_net", "db_server", "any", "any")));
        controller.addThenFail = r -> true;

        ChangeSet done = service.approve(cs.id(), "uzman", null);

        assertThat(done.status()).isEqualTo(ChangeSetStatus.APPLY_FAILED);
        assertThat(done.detail()).contains("UYARI").contains("fazla");
        assertThat(done.applyLog()).anySatisfy(l -> assertThat(l).startsWith("doğrulama:").contains("farklı"));
    }

    // ------------------------------------------------------------------ denetleyiciye ulaşılamıyor

    @Test
    void unreachableControllerStopsSubmissionWithoutStoringAnything() {
        controller.unreachable = true;
        llm.enqueue(ir(rule(1000, "ret", "guest_net", "db_server", "any", "any")));

        assertThatThrownBy(() -> service.submit("deneme", "uzman")).isInstanceOf(ControllerException.class);
        assertThat(repository.findAll()).isEmpty();
        assertThat(llm.received()).isEmpty();
    }

    @Test
    void unreachableControllerLeavesTheChangeSetPending() {
        ChangeSet cs = submit(ir(rule(1000, "ret", "guest_net", "db_server", "any", "any")));
        controller.unreachable = true;

        assertThatThrownBy(() -> service.approve(cs.id(), "uzman", null)).isInstanceOf(ControllerException.class);
        assertThat(service.get(cs.id()).status()).isEqualTo(ChangeSetStatus.PENDING_APPROVAL);
        assertThat(service.get(cs.id()).decision()).isNull();
    }

    // ------------------------------------------------------------------ girdi denetimi ve sorgular

    @Test
    void inputIsValidated() {
        assertThatThrownBy(() -> service.submit("  ", "uzman")).isInstanceOf(WorkflowException.InvalidInput.class)
                .hasMessageContaining("Niyet metni");
        assertThatThrownBy(() -> service.submit(null, "uzman")).isInstanceOf(WorkflowException.InvalidInput.class);
        assertThatThrownBy(() -> service.submit("x".repeat(IntentWorkflowService.MAX_INTENT_LENGTH + 1), "uzman"))
                .isInstanceOf(WorkflowException.InvalidInput.class).hasMessageContaining("en fazla");
        assertThatThrownBy(() -> service.submit("deneme", "")).isInstanceOf(WorkflowException.InvalidInput.class);
        ChangeSet cs = submit(ir(rule(1000, "ret", "guest_net", "db_server", "any", "any")));
        assertThatThrownBy(() -> service.approve(cs.id(), " ", null)).isInstanceOf(WorkflowException.InvalidInput.class);
        assertThatThrownBy(() -> service.reject(cs.id(), "uzman", ""))
                .isInstanceOf(WorkflowException.InvalidInput.class).hasMessageContaining("gerekçe");
        assertThatThrownBy(() -> service.get(99)).isInstanceOf(WorkflowException.NotFound.class)
                .hasMessageContaining("#99");
        assertThatThrownBy(() -> service.approve(99, "uzman", null)).isInstanceOf(WorkflowException.NotFound.class);
    }

    @Test
    void listIsNewestFirstAndFilterable() {
        submit(ir(rule(1000, "ret", "guest_net", "db_server", "any", "any")));
        submit("{\"durum\":\"belirsiz\",\"soru\":\"?\"}");

        assertThat(service.list(null)).extracting(ChangeSet::id).containsExactly(2L, 1L);
        assertThat(service.list(ChangeSetStatus.PENDING_APPROVAL)).extracting(ChangeSet::id).containsExactly(1L);
        assertThat(service.list(ChangeSetStatus.APPLIED)).isEmpty();
    }

    // ------------------------------------------------------------------ durum geçmişi ve kesinti

    @Test
    void historyRecordsEveryStatusChangeWithItsActor() {
        ChangeSet cs = submit(ir(rule(1000, "ret", "guest_net", "db_server", "any", "any")));
        service.approve(cs.id(), "onaylayan", null);

        assertThat(service.history(cs.id()))
                .extracting(StatusEvent::status, StatusEvent::actor)
                .containsExactly(
                        org.assertj.core.groups.Tuple.tuple(ChangeSetStatus.PENDING_APPROVAL, "uzman"),
                        org.assertj.core.groups.Tuple.tuple(ChangeSetStatus.APPLYING, "onaylayan"),
                        org.assertj.core.groups.Tuple.tuple(ChangeSetStatus.APPLIED, "onaylayan"));
        assertThatThrownBy(() -> service.history(99)).isInstanceOf(WorkflowException.NotFound.class);
    }

    @Test
    void eachApplyStepIsSavedWhileApplying() {
        java.util.List<List<String>> seen = new java.util.ArrayList<>();
        controller.onAdd = r -> seen.add(repository.find(1).orElseThrow().applyLog());
        ChangeSet cs = submit(ir(rule(1000, "ret", "guest_net", "db_server", "any", "any"),
                rule(1001, "ret", "guest_net", "mail_server", "any", "any")));

        service.approve(cs.id(), "uzman", null);

        // İkinci kural eklenirken birincinin satırı zaten kaydedilmiş olmalı
        assertThat(seen).hasSize(2);
        assertThat(seen.get(0)).isEmpty();
        assertThat(seen.get(1)).singleElement().asString().startsWith("eklendi:");
        assertThat(repository.find(1).orElseThrow().status()).isEqualTo(ChangeSetStatus.APPLIED);
    }

    @Test
    void changeSetInterruptedWhileApplyingIsClosedOnStartup() {
        ChangeSet cs = submit(ir(rule(1000, "ret", "guest_net", "db_server", "any", "any")));
        // Uygulama ağa yazarken kapanmış gibi: küme APPLYING durumunda ve bir adım kaydedilmiş
        repository.save(cs.transition(ChangeSetStatus.APPLYING, "uygulanıyor", cs.updatedAt())
                .withApplyLog(List.of("eklendi: ...")));

        IntentWorkflowService restarted = service();
        assertThat(restarted.recoverInterrupted()).isEqualTo(1);

        ChangeSet closed = restarted.get(cs.id());
        assertThat(closed.status()).isEqualTo(ChangeSetStatus.APPLY_FAILED);
        assertThat(closed.detail()).startsWith(IntentWorkflowService.INTERRUPTED_DETAIL).contains("elle denetlenmeli");
        assertThat(closed.applyLog()).containsExactly("eklendi: ...", "KESİNTİ: IntentACL bu küme uygulanırken kapandı");
        assertThat(restarted.history(cs.id())).last().satisfies(e -> {
            assertThat(e.status()).isEqualTo(ChangeSetStatus.APPLY_FAILED);
            assertThat(e.actor()).isEqualTo(StatusEvent.SYSTEM);
        });
        assertThat(controller.calls).isEmpty();
        assertThat(restarted.recoverInterrupted()).isZero();
    }

    @Test
    void failingToSaveAnApplyStepDoesNotStopTheApply() {
        ChangeSetRepository inner = repository;
        ChangeSetRepository flaky = new ChangeSetRepository() {
            @Override
            public ChangeSet save(ChangeSet cs) {
                if (cs.status() == ChangeSetStatus.APPLYING && !cs.applyLog().isEmpty()) {
                    throw new IllegalStateException("disk dolu");
                }
                return inner.save(cs);
            }

            @Override
            public ChangeSet saveRevision(ChangeSet replacement, java.util.function.LongFunction<ChangeSet> closeOld) {
                return inner.saveRevision(replacement, closeOld);
            }

            @Override
            public java.util.Optional<ChangeSet> find(long id) {
                return inner.find(id);
            }

            @Override
            public List<ChangeSet> findAll() {
                return inner.findAll();
            }

            @Override
            public List<ChangeSet> findByStatus(ChangeSetStatus status) {
                return inner.findByStatus(status);
            }

            @Override
            public List<StatusEvent> history(long id) {
                return inner.history(id);
            }
        };
        IntentWorkflowService s = new IntentWorkflowService(new TranslationService(llm, LlmProperties.DEFAULTS),
                controller, ConflictDetector.withDefaults(), CONTEXT, flaky, Clock.systemUTC());
        llm.enqueue(ir(rule(1000, "ret", "guest_net", "db_server", "any", "any")));
        ChangeSet cs = s.submit("deneme", "uzman");

        assertThat(s.approve(cs.id(), "uzman", null).status()).isEqualTo(ChangeSetStatus.APPLIED);
        assertThat(controller.userRules()).hasSize(1);
    }

    @Test
    void appliedChangeSetWhoseResultCannotBeSavedIsClosedOnStartup() {
        ChangeSetRepository inner = repository;
        ChangeSetRepository failingAtTheEnd = new ChangeSetRepository() {
            @Override
            public ChangeSet save(ChangeSet cs) {
                if (cs.status() == ChangeSetStatus.APPLIED) {
                    throw new IllegalStateException("veritabanı kapandı");
                }
                return inner.save(cs);
            }

            @Override
            public ChangeSet saveRevision(ChangeSet replacement, java.util.function.LongFunction<ChangeSet> closeOld) {
                return inner.saveRevision(replacement, closeOld);
            }

            @Override
            public java.util.Optional<ChangeSet> find(long id) {
                return inner.find(id);
            }

            @Override
            public List<ChangeSet> findAll() {
                return inner.findAll();
            }

            @Override
            public List<ChangeSet> findByStatus(ChangeSetStatus status) {
                return inner.findByStatus(status);
            }

            @Override
            public List<StatusEvent> history(long id) {
                return inner.history(id);
            }
        };
        IntentWorkflowService s = new IntentWorkflowService(new TranslationService(llm, LlmProperties.DEFAULTS),
                controller, ConflictDetector.withDefaults(), CONTEXT, failingAtTheEnd, Clock.systemUTC());
        llm.enqueue(ir(rule(1000, "ret", "guest_net", "db_server", "any", "any")));
        ChangeSet cs = s.submit("deneme", "uzman");

        assertThatThrownBy(() -> s.approve(cs.id(), "uzman", null)).hasMessageContaining("veritabanı kapandı");
        assertThat(controller.userRules()).hasSize(1);
        ChangeSet stuck = repository.find(cs.id()).orElseThrow();
        assertThat(stuck.status()).isEqualTo(ChangeSetStatus.APPLYING);
        assertThat(stuck.applyLog()).singleElement().asString().startsWith("eklendi:");

        assertThat(service().recoverInterrupted()).isEqualTo(1);
        assertThat(repository.find(cs.id()).orElseThrow().status()).isEqualTo(ChangeSetStatus.APPLY_FAILED);
    }

    @Test
    void namesAreLimited() {
        String tooLong = "x".repeat(IntentWorkflowService.MAX_NAME_LENGTH + 1);
        assertThatThrownBy(() -> service.submit("deneme", tooLong)).isInstanceOf(WorkflowException.InvalidInput.class)
                .hasMessageContaining("en fazla " + IntentWorkflowService.MAX_NAME_LENGTH);
        ChangeSet cs = submit(ir(rule(1000, "ret", "guest_net", "db_server", "any", "any")));
        assertThatThrownBy(() -> service.approve(cs.id(), tooLong, null)).isInstanceOf(WorkflowException.InvalidInput.class);
        assertThatThrownBy(() -> service.reject(cs.id(), tooLong, "neden")).isInstanceOf(WorkflowException.InvalidInput.class);
        assertThat(service.get(cs.id()).status()).isEqualTo(ChangeSetStatus.PENDING_APPROVAL);
        // Veritabanı NUL'da keser: "\0abc" uzunluk denetimini geçip kaydı bozardı
        assertThatThrownBy(() -> service.submit("deneme", "\0uzman")).isInstanceOf(WorkflowException.InvalidInput.class)
                .hasMessageContaining("NUL");
        assertThatThrownBy(() -> service.submit("guest\0 web", "uzman")).isInstanceOf(WorkflowException.InvalidInput.class);
    }

    @Test
    void networkViewHidesTheDefaultPolicy() {
        controller.seed(GUEST_WEB_ICMP);
        assertThat(service.network().rules()).hasSize(1);
        assertThat(service.context()).isSameAs(CONTEXT);
    }
}
