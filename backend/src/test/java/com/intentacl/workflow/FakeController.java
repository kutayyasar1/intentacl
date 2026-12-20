package com.intentacl.workflow;

import com.intentacl.adapter.ControllerAdapter;
import com.intentacl.adapter.ControllerException;
import com.intentacl.adapter.ControllerRule;
import com.intentacl.rule.AclRule;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/** Bellekte çalışan sahte denetleyici: her anahtarda ayrı kopya, hata enjeksiyonu, çağrı kaydı. */
public final class FakeController implements ControllerAdapter {

    static final AclRule DEFAULT_POLICY = AclRule.of("varsayilan", 1, "izin", "any", "any", "any", "any");

    private final List<String> switches;
    private final List<ControllerRule> rules = new ArrayList<>();
    final List<String> calls = new ArrayList<>();
    private int nextId = 2;
    boolean unreachable;
    int prepareCount;
    Predicate<AclRule> failAdd = r -> false;
    Predicate<ControllerRule> failDelete = r -> false;
    /** Kural eklenir ama yanıt gelmemiş gibi hata fırlatılır (POST kabul edildi, yanıt zaman aşımı). */
    Predicate<AclRule> addThenFail = r -> false;
    boolean failPrepare;
    /** Her ekleme isteğinde, kural eklenmeden önce çağrılır. */
    java.util.function.Consumer<AclRule> onAdd = r -> { };

    public FakeController(String... switches) {
        this.switches = List.of(switches);
        for (String sw : this.switches) {
            rules.add(new ControllerRule(sw, 1, DEFAULT_POLICY));
        }
    }

    /** Ağa doğrudan kural koyar (çağrı kaydına girmez). */
    List<ControllerRule> seed(AclRule rule) {
        List<ControllerRule> created = new ArrayList<>();
        for (String sw : switches) {
            ControllerRule cr = new ControllerRule(sw, nextId++, rule);
            rules.add(cr);
            created.add(cr);
        }
        return created;
    }

    /** Ağa yalnızca bir anahtarda doğrudan kural koyar. */
    ControllerRule seedOn(String sw, AclRule rule) {
        ControllerRule cr = new ControllerRule(sw, nextId++, rule);
        rules.add(cr);
        return cr;
    }

    /** Ağdan doğrudan kural siler (çağrı kaydına girmez). */
    void remove(ControllerRule rule) {
        rules.removeIf(r -> r.controllerId().equals(rule.controllerId()));
    }

    /** Varsayılan politika dışındaki kurallar. */
    List<ControllerRule> userRules() {
        return rules.stream().filter(r -> !r.rule().isDefaultPolicy()).toList();
    }

    @Override
    public String name() {
        return "sahte";
    }

    @Override
    public ControllerRule prepare() {
        if (failPrepare) {
            throw new ControllerException("Bağlantı zaman aşımı", null, false, null);
        }
        prepareCount++;
        return rules.get(0);
    }

    @Override
    public List<ControllerRule> listRules() {
        if (unreachable) {
            throw new ControllerException("Bağlantı reddedildi", null, false, null);
        }
        return List.copyOf(rules);
    }

    @Override
    public List<ControllerRule> addRule(AclRule rule) {
        onAdd.accept(rule);
        if (failAdd.test(rule)) {
            throw new ControllerException("Kural eklenemedi: " + rule.describe(), null);
        }
        calls.add("ADD " + rule.action().irValue() + " " + rule.source() + " " + rule.destination());
        // Ryu gibi: port aralığı port başına ayrı kural olarak kurulur
        List<ControllerRule> created = new ArrayList<>();
        for (AclRule part : com.intentacl.adapter.RyuRuleMapper.expand(rule)) {
            created.addAll(seed(part));
        }
        if (addThenFail.test(rule)) {
            throw new ControllerException("Yanıt zaman aşımı", null, false, null);
        }
        return created;
    }

    @Override
    public List<ControllerRule> addRule(AclRule rule, String sw) {
        if (failAdd.test(rule)) {
            throw new ControllerException("Kural eklenemedi: " + rule.describe(), null);
        }
        calls.add("ADD " + sw + " " + rule.action().irValue() + " " + rule.source() + " " + rule.destination());
        return List.of(seedOn(sw, rule));
    }

    @Override
    public void deleteRule(ControllerRule rule) {
        if (failDelete.test(rule)) {
            throw new ControllerException("Kural silinemedi: " + rule.controllerId(), null);
        }
        calls.add("DELETE " + rule.controllerId());
        remove(rule);
    }
}
