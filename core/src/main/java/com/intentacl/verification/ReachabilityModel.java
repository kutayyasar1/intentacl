package com.intentacl.verification;

import com.intentacl.conflict.MatchSpace;
import com.intentacl.rule.AclRule;
import com.intentacl.rule.Action;
import com.intentacl.rule.IpPrefix;
import com.intentacl.rule.PortRange;

import java.util.List;

/** Tek anahtarda durum tutmayan Ryu güvenlik duvarının gidiş ve dönüş kararları (SDD 5.7). */
public final class ReachabilityModel {

    private ReachabilityModel() {}

    /** Linux'un varsayılan geçici port aralığı ({@code net.ipv4.ip_local_port_range}); Mininet hostları da kullanır. */
    public static final PortRange EPHEMERAL_PORTS = new PortRange(32768, 60999);

    public enum Outcome { REACHABLE, BLOCKED, UNKNOWN }

    /** Eşleşme yoksa veya en yüksek öncelikte eylemler çelişiyorsa ilgili kural null olur. */
    public record Expectation(Outcome outcome, String explanation, AclRule forwardRule, AclRule replyRule) {}

    public static Expectation expect(List<AclRule> rules, Probe probe) {
        IpPrefix source = IpPrefix.parse(probe.sourceIp());
        IpPrefix destination = IpPrefix.parse(probe.destinationIp());
        PortRange port = probe.port() == null ? PortRange.ANY : new PortRange(probe.port(), probe.port());
        Decision forward = decide(rules, MatchSpace.of(source, destination, probe.protocol(), port));
        // Dönüş paketinin hedef portu istemcinin geçici portudur (Linux'ta 32768–60999) ve hangisi olduğu
        // bilinmez: bu aralığı tamamen kapsayan kurallar kesin eşleşir; aralığın yalnızca bir kısmında farklı
        // karar veren daha öncelikli bir kural varsa sonuç o porta bağlıdır.
        MatchSpace replySpace = MatchSpace.of(destination, source, probe.protocol(),
                probe.protocol().hasPorts() ? EPHEMERAL_PORTS : PortRange.ANY);
        Decision reply = portDependent(rules, replySpace, decide(rules, replySpace));

        // Gidiş kesin engelliyse dönüşün ne olduğu önemsizdir
        Outcome outcome;
        if (forward.outcome() == Outcome.BLOCKED) {
            outcome = Outcome.BLOCKED;
        } else if (forward.outcome() == Outcome.UNKNOWN || reply.outcome() == Outcome.UNKNOWN) {
            outcome = Outcome.UNKNOWN;
        } else if (reply.outcome() == Outcome.BLOCKED) {
            outcome = Outcome.BLOCKED;
        } else {
            outcome = Outcome.REACHABLE;
        }
        return new Expectation(outcome, "Gidiş: " + forward.reason() + ". Dönüş: " + reply.reason() + ".",
                forward.rule(), reply.rule());
    }

    private record Decision(Outcome outcome, AclRule rule, String reason) {}

    private static Decision portDependent(List<AclRule> rules, MatchSpace packet, Decision decided) {
        if (decided.outcome() == Outcome.UNKNOWN) {
            return decided;
        }
        int floor = decided.rule() == null ? 0 : decided.rule().priority();
        for (AclRule rule : rules) {
            MatchSpace space = MatchSpace.of(rule);
            Outcome other = rule.action() == Action.ALLOW ? Outcome.REACHABLE : Outcome.BLOCKED;
            // Aynı öncelikte farklı karar veren kesişen kural da belirsizliktir (Ryu'da sıra tanımsız)
            if (rule.priority() >= floor && other != decided.outcome() && space.intersects(packet)
                    && !space.covers(packet)) {
                return new Decision(Outcome.UNKNOWN, null, "sonuç istemcinin geçici portuna bağlı: "
                        + rule.describe() + " yalnızca bazı portlarda farklı karar veriyor");
            }
        }
        return decided;
    }

    private static Decision decide(List<AclRule> rules, MatchSpace packet) {
        AclRule best = null;
        AclRule conflict = null;
        for (AclRule rule : rules) {
            if (!MatchSpace.of(rule).covers(packet)) {
                continue;
            }
            if (best == null || rule.priority() > best.priority()) {
                best = rule;
                conflict = null;
            } else if (rule.priority() == best.priority() && rule.action() != best.action()) {
                conflict = rule;
            }
        }
        if (best == null) {
            return new Decision(Outcome.BLOCKED, null, "eşleşen kural yok, paket düşürülür");
        }
        if (conflict != null) {
            return new Decision(Outcome.UNKNOWN, null,
                    "eşit öncelikli kurallar çelişiyor: " + best.describe() + " ve " + conflict.describe());
        }
        Outcome outcome = best.action() == Action.ALLOW ? Outcome.REACHABLE : Outcome.BLOCKED;
        return new Decision(outcome, best, best.describe());
    }
}
