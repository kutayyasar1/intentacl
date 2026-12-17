package com.intentacl.workflow;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.intentacl.adapter.ControllerRule;
import com.intentacl.context.Inventory;
import com.intentacl.context.NetworkContext;
import com.intentacl.rule.AclRule;
import com.intentacl.validation.RuleOperation;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** Ağ görüntüsü: anahtar kopyalarının gruplanması ve modele verilen aktif kural listesi. */
class NetworkSnapshotTest {

    static final Inventory INVENTORY = NetworkContext.load(Path.of("../datasets/envanter.json"), null).inventory();
    static final AclRule HOST_RULE = AclRule.of("x", 1000, "ret", "10.0.3.7/32", "10.0.1.10/32", "tcp", "443");
    static final AclRule SUBNET_RULE = AclRule.of("x", 900, "izin", "10.0.3.0/24", "any", "tcp", "8080-8090");

    @Test
    void groupsCopiesAndSplitsBySwitch() {
        FakeController c = new FakeController("s1", "s2");
        c.seed(HOST_RULE);
        c.seed(SUBNET_RULE);
        NetworkSnapshot snap = NetworkSnapshot.of(c.listRules());

        assertThat(snap.rules()).hasSize(4);
        assertThat(snap.groups()).hasSize(2);
        assertThat(snap.groups().get(0).controllerIds()).containsExactly("s1/2", "s2/3");
        assertThat(snap.groups().get(0).rule().id()).isEqualTo("s1/2");
        assertThat(snap.groupOf(SUBNET_RULE)).map(g -> g.rule().priority()).contains(900);
        assertThat(snap.groupOf(AclRule.of("y", 5, "ret", "any", "any", "any", "any"))).isEmpty();
        Map<String, List<AclRule>> bySwitch = snap.rulesBySwitch();
        assertThat(bySwitch).containsOnlyKeys("s1", "s2");
        assertThat(bySwitch.get("s2")).extracting(AclRule::id).containsExactly("s2/3", "s2/5");
    }

    @Test
    void emptyNetworkStillHasOneSwitchToCheck() {
        NetworkSnapshot snap = NetworkSnapshot.of(new FakeController("s1").listRules());
        assertThat(snap.rules()).isEmpty();
        assertThat(snap.rulesBySwitch()).containsOnlyKeys("");
        assertThat(snap.toIr(INVENTORY)).isEmpty();
    }

    @Test
    void irUsesInventoryNamesOnlyForExactMatches() {
        FakeController c = new FakeController("s1", "s2");
        c.seed(HOST_RULE);
        c.seed(SUBNET_RULE);
        List<Map<String, Object>> ir = NetworkSnapshot.of(c.listRules()).toIr(INVENTORY);

        assertThat(ir).hasSize(2);
        // 10.0.3.7/32 guest_net içinde ama guest_net değil: adres olduğu gibi kalır.
        assertThat(ir.get(0)).containsEntry("kaynak", "10.0.3.7/32").containsEntry("hedef", "web_server")
                .containsEntry("hedef_port", "https").containsEntry("oncelik", 1000).containsEntry("gerekce", "-");
        assertThat(ir.get(1)).containsEntry("kaynak", "guest_net").containsEntry("hedef", "any")
                .containsEntry("hedef_port", "8080-8090").containsEntry("eylem", "izin");
        assertThat(NetworkSnapshot.portNameOf(com.intentacl.rule.Protocol.UDP,
                com.intentacl.rule.PortRange.parse("22"), INVENTORY)).isEqualTo("22");
        assertThat(NetworkSnapshot.portNameOf(com.intentacl.rule.Protocol.ICMP,
                com.intentacl.rule.PortRange.ANY, INVENTORY)).isEqualTo("any");
    }

    @Test
    void plannedChangeInvariants() {
        assertThatThrownBy(() -> new PlannedChange(RuleOperation.DELETE, HOST_RULE, "a", "b", "c", "d", List.of()))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new PlannedChange(RuleOperation.ADD, HOST_RULE, "a", "b", "c", "d", List.of("s1/2")))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(ChangeSetStatus.BLOCKED.isTerminal()).isFalse();
        assertThat(ChangeSetStatus.APPLIED.isTerminal()).isTrue();
    }

    @Test
    void repositoryRejectsUnknownIdsAndTerminalSetsCannotChange() {
        InMemoryChangeSetRepository repo = new InMemoryChangeSetRepository();
        ChangeSet cs = new ChangeSet(7, "n", "u", java.time.Instant.EPOCH, java.time.Instant.EPOCH,
                ChangeSetStatus.APPLIED, "d", new TranslationSummary(
                        com.intentacl.translation.TranslationResult.Outcome.TRANSLATED, null, null, List.of()),
                List.of(), new com.intentacl.conflict.ConflictReport(List.of()), null, List.of());
        assertThatThrownBy(() -> repo.save(cs)).hasMessageContaining("#7");
        assertThatThrownBy(() -> cs.transition(ChangeSetStatus.REJECTED, "x", java.time.Instant.EPOCH))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("APPLIED");
        assertThat(repo.find(7)).isEmpty();
    }
}
