package com.intentacl.workflow;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.intentacl.conflict.ConflictDetector;
import com.intentacl.context.InMemoryInventoryVersionRepository;
import com.intentacl.context.InventoryException;
import com.intentacl.context.InventoryObject;
import com.intentacl.context.InventoryObjectType;
import com.intentacl.context.InventoryService;
import com.intentacl.llm.LlmProperties;
import com.intentacl.llm.LlmProvider;
import com.intentacl.rule.AclRule;
import com.intentacl.translation.TranslationService;
import java.nio.file.Path;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Envanter değişikliği ağdaki kurallarla denetlenir ve onaylarla aynı kilit altında yapılır (UI-08). */
class InventoryGuardTest {

    final FakeController network = new FakeController("s1", "s2");
    final InventoryService inventory = new InventoryService(Path.of("../datasets/envanter.json"),
            Path.of("../datasets/korunan-akislar.json"), new InMemoryInventoryVersionRepository(), Clock.systemUTC());
    final IntentWorkflowService workflow = new IntentWorkflowService(
            new TranslationService(LlmProvider.scripted(), LlmProperties.DEFAULTS), network,
            ConflictDetector.withDefaults(), inventory, new InMemoryChangeSetRepository(), Clock.systemUTC(), false);

    List<InventoryObject> moveDbServerTo(String ip) {
        List<InventoryObject> objects = new ArrayList<>(inventory.get().inventory().objects());
        objects.replaceAll(o -> o.name().equals("db_server")
                ? new InventoryObject("db_server", InventoryObjectType.HOST, ip, o.description()) : o);
        return objects;
    }

    InventoryService.State save(List<InventoryObject> objects) {
        return workflow.exclusively(() -> inventory.update(objects, inventory.state().version().id(), "yonetici",
                workflow::checkProtectedFlows));
    }

    @Test
    void anAddressCannotMoveUnderAnExistingDenyRuleThatCutsAProtectedFlow() {
        // Ağda zaten duran kural: yönetim ağından 10.0.2.99'a SSH yasak
        network.seed(AclRule.of("dis1", 900, "ret", "10.0.9.0/24", "10.0.2.99/32", "tcp", "22"));

        assertThatThrownBy(() -> save(moveDbServerTo("10.0.2.99")))
                .isInstanceOf(InventoryException.Invalid.class)
                .hasMessageContaining("öncelik 900, 10.0.9.0/24 → 10.0.2.99/32")
                .hasMessageContaining("“Yönetim ağından veritabanına SSH” korunan akışını keser");
        assertThat(inventory.state().version().id()).isZero();

        // Başka bir adrese taşımak serbest; bağlam hemen yeni envantere geçer
        assertThat(save(moveDbServerTo("10.0.2.30")).version().id()).isEqualTo(1);
        assertThat(workflow.context().inventory().find("db_server").orElseThrow().value()).isEqualTo("10.0.2.30");
    }

    @Test
    void anUnreadableNetworkStopsTheChange() {
        network.unreachable = true;
        assertThatThrownBy(() -> save(moveDbServerTo("10.0.2.30")))
                .isInstanceOf(InventoryException.Invalid.class).hasMessageContaining("denetlenemedi");
    }

    @Test
    void withoutProtectedFlowsTheNetworkIsNotRead() {
        InventoryService bare = InventoryService.fromFiles(Path.of("../datasets/envanter.json"), null);
        network.unreachable = true;
        workflow.checkProtectedFlows(bare.get()); // fırlatmaz
        assertThat(workflow.exclusively(() -> "tamam")).isEqualTo("tamam");
    }
}
