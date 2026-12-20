package com.intentacl.workflow;

import static org.assertj.core.api.Assertions.assertThat;

import com.intentacl.rule.AclRule;
import com.intentacl.rule.Action;
import com.intentacl.rule.IpPrefix;
import com.intentacl.rule.PortRange;
import com.intentacl.rule.Protocol;
import com.intentacl.validation.RuleOperation;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Onay ekranındaki etki özeti ve niyet–kural uyumsuzluğu uyarıları. */
class ImpactSummaryTest {

    static final IpPrefix GUEST = IpPrefix.parse("10.0.3.0/24");
    static final IpPrefix WEB = IpPrefix.parse("10.0.1.10/32");

    static PlannedChange add(Action action, Protocol protocol, PortRange port, String portName) {
        return new PlannedChange(RuleOperation.ADD, new AclRule("c1", 1000, action, GUEST, WEB, protocol, port),
                "guest_net", "web_server", portName, "-", List.of());
    }

    static PlannedChange delete(Action action, Protocol protocol, PortRange port) {
        return new PlannedChange(RuleOperation.DELETE, new AclRule("c1", 1000, action, GUEST, WEB, protocol, port),
                "guest_net", "web_server", "any", "-", List.of("0000000000000001/4"));
    }

    @Test
    void eachChangeIsDescribedInPlainWords() {
        ImpactSummary s = ImpactSummary.of("Guests must not be able to ping the web server.", List.of(
                add(Action.DENY, Protocol.ICMP, PortRange.ANY, "any"),
                add(Action.ALLOW, Protocol.TCP, new PortRange(80, 80), "http"),
                delete(Action.DENY, Protocol.TCP, PortRange.ANY),
                delete(Action.ALLOW, Protocol.UDP, new PortRange(53, 53))));

        assertThat(s.headline()).isEqualTo("1 yeni engel, 1 yeni izin, 2 kural silme.");
        assertThat(s.lines()).containsExactly(
                "Engellenir: guest_net (10.0.3.0/24) → web_server (10.0.1.10/32), ICMP (ping) (öncelik 1000).",
                "İzin verilir: guest_net (10.0.3.0/24) → web_server (10.0.1.10/32), HTTP (tcp/80) (öncelik 1000).",
                "Engel kaldırılır: guest_net (10.0.3.0/24) → web_server (10.0.1.10/32), bütün TCP. Bu trafiğe artık "
                        + "altındaki kurallar (yoksa varsayılan izin) uygulanır.",
                "İzin kaldırılır: guest_net (10.0.3.0/24) → web_server (10.0.1.10/32), udp/53. Bu trafiğe artık "
                        + "altındaki kurallar uygulanır.");
        assertThat(s.warnings()).isEmpty();
    }

    @Test
    void trafficAndEndpointsAreNamedSensibly() {
        AclRule anyRule = new AclRule("c1", 1000, Action.DENY, IpPrefix.ANY, IpPrefix.ANY, Protocol.ANY, PortRange.ANY);
        assertThat(ImpactSummary.sentence(new PlannedChange(RuleOperation.ADD, anyRule, "any", "any", "any", "-",
                List.of()))).isEqualTo("Engellenir: her kaynak → her hedef, bütün trafik (öncelik 1000).");
        AclRule literal = new AclRule("c1", 900, Action.DENY, GUEST, WEB, Protocol.TCP, new PortRange(8000, 8080));
        assertThat(ImpactSummary.sentence(new PlannedChange(RuleOperation.ADD, literal, "10.0.3.0/24", null, "8000-8080",
                "-", List.of()))).isEqualTo("Engellenir: 10.0.3.0/24 → 10.0.1.10/32, tcp/8000-8080 (öncelik 900).");
        assertThat(ImpactSummary.traffic(literal, null)).isEqualTo("tcp/8000-8080");
        assertThat(ImpactSummary.traffic(new AclRule("c1", 900, Action.DENY, GUEST, WEB, Protocol.UDP, PortRange.ANY),
                "any")).isEqualTo("bütün UDP");
    }

    @Test
    void anEmptySetChangesNothing() {
        ImpactSummary s = ImpactSummary.of("Block the server.", List.of());
        assertThat(s.headline()).isEqualTo("Ağda hiçbir şey değişmez.");
        assertThat(s.lines()).isEmpty();
        assertThat(s.warnings()).isEmpty();
    }

    @Test
    void warnsWhenTheIntentNamesAServiceNoRuleTouches() {
        // Canlı denemede görüldü: "ping engelini kaldır" niyetinde model TCP kuralını seçti
        ImpactSummary s = ImpactSummary.of("Remove the rule that blocks ping from guest_net to web_server.",
                List.of(delete(Action.DENY, Protocol.TCP, PortRange.ANY)));
        assertThat(s.warnings()).containsExactly("Niyette “ping” geçiyor ama kümedeki hiçbir kural ICMP (ping) "
                + "trafiğine dokunmuyor. Kuralların niyete uyduğunu denetleyin.");
    }

    @Test
    void ruleThatCoversTheServiceSilencesTheWarning() {
        assertThat(ImpactSummary.of("No SSH or HTTPS for guests", List.of(
                add(Action.DENY, Protocol.TCP, PortRange.ANY, "any"))).warnings()).isEmpty();
        assertThat(ImpactSummary.of("Block ICMP and DNS", List.of(
                add(Action.DENY, Protocol.ANY, PortRange.ANY, "any"))).warnings()).isEmpty();
        assertThat(ImpactSummary.of("Block http", List.of(
                add(Action.DENY, Protocol.TCP, new PortRange(443, 443), "https"))).warnings())
                .containsExactly("Niyette “HTTP” geçiyor ama kümedeki hiçbir kural HTTP (tcp/80) trafiğine "
                        + "dokunmuyor. Kuralların niyete uyduğunu denetleyin.");
        // "https" yalnızca HTTPS'i anar, HTTP'yi değil
        assertThat(ImpactSummary.of("Block https", List.of(
                add(Action.DENY, Protocol.TCP, new PortRange(443, 443), "https"))).warnings()).isEmpty();
    }

    @Test
    void everyServiceKeywordIsRecognised() {
        PlannedChange icmpOnly = add(Action.DENY, Protocol.ICMP, PortRange.ANY, "any");
        assertThat(ImpactSummary.of("Uzak masaüstü, SMTP, MySQL ve DNS kapansın; ssh de", List.of(icmpOnly)).warnings())
                .hasSize(5);
        assertThat(ImpactSummary.of(null, List.of(icmpOnly)).warnings()).isEmpty();
    }
}
