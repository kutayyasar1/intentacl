package com.intentacl.api;

import com.intentacl.adapter.ControllerRule;
import com.intentacl.adapter.RyuRuleMapper;
import com.intentacl.api.ApiViews.InventoryObjectView;
import com.intentacl.api.ApiViews.NetworkRuleView;
import com.intentacl.api.ApiViews.ProtectedFlowView;
import com.intentacl.context.Inventory;
import com.intentacl.workflow.ChangeSet;
import com.intentacl.workflow.IntentWorkflowService;
import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Ağın durumu ve bağlamı (YB-02).
 *
 * <pre>
 * GET /api/network/rules            denetleyicide duran kurallar (varsayılan politika hariç) ve her birini
 *                                   koyan değişiklik kümesi (IntentACL dışından konduysa yok)
 * GET /api/network/inventory        envanter (sürümüyle birlikte: {@link InventoryController})
 * GET /api/network/protected-flows  korunan akışlar
 * </pre>
 */
@RestController
@RequestMapping("/api/network")
public class NetworkController {

    private final IntentWorkflowService workflow;

    public NetworkController(IntentWorkflowService workflow) {
        this.workflow = workflow;
    }

    @GetMapping("/rules")
    public List<NetworkRuleView> rules() {
        Inventory inventory = workflow.context().inventory();
        List<ControllerRule> rules = workflow.network().rules();
        Map<String, ChangeSet> origins = workflow.ruleOrigins();
        return rules.stream().map(r -> NetworkRuleView.of(r, inventory,
                origins.get(RyuRuleMapper.contentKey(r.rule())))).toList();
    }

    @GetMapping("/inventory")
    public List<InventoryObjectView> inventory() {
        return workflow.context().inventory().objects().stream().map(InventoryObjectView::of).toList();
    }

    @GetMapping("/protected-flows")
    public List<ProtectedFlowView> protectedFlows() {
        return workflow.context().protectedFlows().stream().map(ProtectedFlowView::of).toList();
    }
}
