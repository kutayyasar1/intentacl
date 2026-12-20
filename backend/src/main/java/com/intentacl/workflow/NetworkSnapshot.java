package com.intentacl.workflow;

import com.intentacl.adapter.ControllerRule;
import com.intentacl.adapter.RyuRuleMapper;
import com.intentacl.context.Inventory;
import com.intentacl.context.InventoryObject;
import com.intentacl.context.InventoryObjectType;
import com.intentacl.rule.AclRule;
import com.intentacl.rule.IpPrefix;
import com.intentacl.rule.PortRange;
import com.intentacl.rule.Protocol;
import com.intentacl.validation.IrValidator;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

/**
 * Denetleyiciden bir anda okunan kurallar (varsayılan politika hariç).
 *
 * <p>Ryu kuralları anahtar başınadır: "all" ile eklenen bir kural her anahtarda ayrı bir kimlikle
 * durur. Model için ve silme hedefi için bu kopyalar içeriğe göre tek bir {@link RuleGroup} altında
 * toplanır; çakışma denetimi ise her anahtar için ayrı yapılır ({@link #rulesBySwitch()}).
 */
public final class NetworkSnapshot {

    /**
     * Aynı içerikli kuralların ağdaki kopyaları.
     *
     * @param rule    temsilci kural; kimliği ilk kopyanın denetleyici kimliğidir
     * @param members her anahtardaki kopya
     */
    public record RuleGroup(AclRule rule, List<ControllerRule> members) {

        public RuleGroup {
            members = List.copyOf(members);
        }

        public List<String> controllerIds() {
            return members.stream().map(ControllerRule::controllerId).toList();
        }
    }

    private final List<ControllerRule> rules;
    private final List<RuleGroup> groups;

    private NetworkSnapshot(List<ControllerRule> rules) {
        this.rules = List.copyOf(rules);
        Map<String, List<ControllerRule>> byContent = new LinkedHashMap<>();
        for (ControllerRule r : this.rules) {
            byContent.computeIfAbsent(RyuRuleMapper.contentKey(r.rule()), k -> new ArrayList<>()).add(r);
        }
        this.groups = byContent.values().stream()
                .map(members -> new RuleGroup(withId(members.get(0)), members))
                .toList();
    }

    /** Denetleyicinin listesinden; varsayılan politika kuralı ayıklanır. */
    public static NetworkSnapshot of(List<ControllerRule> controllerRules) {
        return new NetworkSnapshot(controllerRules.stream().filter(r -> !r.rule().isDefaultPolicy()).toList());
    }

    public List<ControllerRule> rules() {
        return rules;
    }

    /** İçeriğe göre tekilleştirilmiş kurallar; modele verilen aktif kural listesiyle aynı sıradadır. */
    public List<RuleGroup> groups() {
        return groups;
    }

    public Optional<RuleGroup> groupOf(AclRule rule) {
        String key = RyuRuleMapper.contentKey(rule);
        return groups.stream().filter(g -> RyuRuleMapper.contentKey(g.rule()).equals(key)).findFirst();
    }

    /**
     * Anahtar başına kurallar; kimlikleri denetleyici kimlikleridir. Ağda hiç kural yoksa tek bir boş
     * anahtar döner, böylece çakışma denetimi yine bir kez yapılır.
     */
    public Map<String, List<AclRule>> rulesBySwitch() {
        return bySwitch(rules);
    }

    /**
     * Anahtar başına <b>bütün</b> kurallar, varsayılan politika dahil. Paketin ağda ne olacağını hesaplamak
     * için (ağ doğrulaması, YB-13): çakışma denetiminin görmediği varsayılan izin kuralı da trafiği taşır.
     */
    public static Map<String, List<AclRule>> allRulesBySwitch(List<ControllerRule> controllerRules) {
        return bySwitch(controllerRules);
    }

    private static Map<String, List<AclRule>> bySwitch(List<ControllerRule> rules) {
        Map<String, List<AclRule>> result = new TreeMap<>();
        for (ControllerRule r : rules) {
            result.computeIfAbsent(r.switchId(), k -> new ArrayList<>()).add(withId(r));
        }
        if (result.isEmpty()) {
            result.put("", List.of());
        }
        return result;
    }

    /**
     * Modele verilecek aktif kural listesi (SRS FR-14). Adresler ve portlar envanterdeki bir nesneyle
     * birebir aynıysa o nesnenin adıyla yazılır; değilse olduğu gibi kalır.
     */
    public List<Map<String, Object>> toIr(Inventory inventory) {
        return groups.stream().map(g -> toIr(g.rule(), inventory)).toList();
    }

    static Map<String, Object> toIr(AclRule rule, Inventory inventory) {
        Map<String, Object> ir = new LinkedHashMap<>();
        ir.put("oncelik", rule.priority());
        ir.put("eylem", rule.action().irValue());
        ir.put("kaynak", nameOf(rule.source(), inventory));
        ir.put("hedef", nameOf(rule.destination(), inventory));
        ir.put("protokol", rule.protocol().irValue());
        ir.put("hedef_port", portNameOf(rule.protocol(), rule.destinationPort(), inventory));
        ir.put(IrValidator.RATIONALE, "-");
        return ir;
    }

    /**
     * Adres, envanterdeki bir nesnenin adresiyle birebir aynıysa o nesnenin adı; değilse adresin
     * kendisi. İçeren nesnenin adı kullanılmaz: 10.0.3.7/32 kuralını "guest_net" diye göstermek, modelin
     * alt ağ için istenen bir silmeyi o host kuralına uygulamasına yol açabilir.
     */
    public static String nameOf(IpPrefix prefix, Inventory inventory) {
        if (prefix.isAny()) {
            return "any";
        }
        return inventory.objects().stream()
                .filter(o -> o.type().isAddress() && prefix.equals(o.prefix()))
                .map(InventoryObject::name)
                .findFirst()
                .orElseGet(prefix::toString);
    }

    /** Port, envanterdeki bir hizmetle (protokolü ve aralığı) birebir aynıysa o hizmetin adı. */
    public static String portNameOf(Protocol protocol, PortRange port, Inventory inventory) {
        if (!protocol.hasPorts() || port.isAny()) {
            return "any";
        }
        return inventory.objects().stream()
                .filter(o -> o.type() == InventoryObjectType.SERVICE
                        && o.service().protocol() == protocol && o.service().ports().equals(port))
                .map(InventoryObject::name)
                .findFirst()
                .orElseGet(port::toString);
    }

    private static AclRule withId(ControllerRule r) {
        AclRule a = r.rule();
        return new AclRule(r.controllerId(), a.priority(), a.action(), a.source(), a.destination(), a.protocol(),
                a.destinationPort());
    }
}
