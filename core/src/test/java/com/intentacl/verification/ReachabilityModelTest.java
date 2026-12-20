package com.intentacl.verification;

import com.intentacl.rule.AclRule;
import com.intentacl.rule.Protocol;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.intentacl.verification.ReachabilityModel.Outcome.BLOCKED;
import static com.intentacl.verification.ReachabilityModel.Outcome.REACHABLE;
import static com.intentacl.verification.ReachabilityModel.Outcome.UNKNOWN;
import static com.intentacl.verification.ReachabilityModel.expect;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

class ReachabilityModelTest {

    private static final String GUEST = "10.0.3.15";
    private static final String WEB = "10.0.1.10";
    private static final Probe SSH = new Probe(GUEST, WEB, Protocol.TCP, 22);
    private static final Probe HTTPS = new Probe(GUEST, WEB, Protocol.TCP, 443);
    private static final Probe PING = new Probe(GUEST, WEB, Protocol.ICMP, null);
    private static final AclRule DEFAULT = AclRule.of("varsayılan", 1, "izin", "any", "any", "any", "any");
    private static final AclRule DENY = AclRule.of("ret", 100, "ret", "10.0.3.0/24", WEB, "any", "any");

    private static AclRule allowSsh(int priority) {
        return AclRule.of("ssh", priority, "izin", GUEST, WEB, "tcp", "22");
    }

    @Test
    @DisplayName("Varsayılan izin kuralı her iki yönde de geçerlidir")
    void defaultPolicy() {
        var result = expect(List.of(DEFAULT), HTTPS);
        assertThat(result.outcome()).isEqualTo(REACHABLE);
        assertThat(result.forwardRule()).isEqualTo(DEFAULT);
        assertThat(result.replyRule()).isEqualTo(DEFAULT);
    }

    @Test
    @DisplayName("Tüm trafiği reddeden kural varsayılan izni geçersiz kılar")
    void denyAll() {
        var denyAll = AclRule.of("tümü", 10, "ret", "any", "any", "any", "any");
        var result = expect(List.of(denyAll, DEFAULT), SSH);
        assertThat(result.outcome()).isEqualTo(BLOCKED);
        assertThat(result.forwardRule()).isEqualTo(denyAll);
        assertThat(result.replyRule()).isEqualTo(denyAll);
    }

    @Test
    @DisplayName("Yüksek öncelikli SSH istisnası HTTPS trafiğine izin vermez")
    void sshException() {
        var ssh = allowSsh(110);
        var rules = List.of(DENY, DEFAULT, ssh);
        var result = expect(rules, SSH);
        assertThat(result.outcome()).isEqualTo(REACHABLE);
        assertThat(result.explanation()).contains(ssh.describe(), DEFAULT.describe());
        assertThat(expect(rules, HTTPS).outcome()).isEqualTo(BLOCKED);
        assertThat(expect(List.of(allowSsh(90), DENY, DEFAULT), SSH).outcome()).isEqualTo(BLOCKED);
    }

    @Test
    @DisplayName("Dönüşteki genel ret kuralı yanıtı engeller, belirli port kuralı etkilemez")
    void replyPort() {
        var denyReply = AclRule.of("dönüş", 20, "ret", WEB, GUEST, "tcp", "any");
        var result = expect(List.of(DEFAULT, denyReply), SSH);
        assertThat(result.outcome()).isEqualTo(BLOCKED);
        assertThat(result.replyRule()).isEqualTo(denyReply);
        assertThat(result.explanation()).contains(DEFAULT.describe(), denyReply.describe());
        var deny22 = AclRule.of("dönüş22", 20, "ret", WEB, GUEST, "tcp", "22");
        assertThat(expect(List.of(DEFAULT, deny22), SSH).outcome()).isEqualTo(REACHABLE);
    }

    @Test
    @DisplayName("UDP port aralığı gidişte sınırları kapsar, dönüşte geçici portu kapsamaz")
    void udpRange() {
        var denyRange = AclRule.of("aralık", 10, "ret", "any", "any", "udp", "20-22");
        var rules = List.of(DEFAULT, denyRange);
        var result = expect(rules, new Probe(GUEST, WEB, Protocol.UDP, 22));
        assertThat(result.outcome()).isEqualTo(BLOCKED);
        assertThat(result.replyRule()).isEqualTo(DEFAULT);
        assertThat(expect(rules, new Probe(GUEST, WEB, Protocol.UDP, 23)).outcome()).isEqualTo(REACHABLE);
        assertThat(expect(rules, SSH).outcome()).isEqualTo(REACHABLE);
    }

    @Test
    @DisplayName("Genel protokol ICMP ile eşleşir, ICMP izni yalnızca ICMP trafiğini geçirir")
    void icmp() {
        assertThat(expect(List.of(DEFAULT, DENY), PING).outcome()).isEqualTo(BLOCKED);
        var allow = AclRule.of("ping", 101, "izin", GUEST, WEB, "icmp", "any");
        var rules = List.of(DEFAULT, DENY, allow);
        assertThat(expect(rules, PING).outcome()).isEqualTo(REACHABLE);
        assertThat(expect(rules, SSH).outcome()).isEqualTo(BLOCKED);
    }

    @Test
    @DisplayName("Eşleşen kural yoksa paket düşürülür")
    void missingRule() {
        var result = expect(List.of(), PING);
        assertThat(result.outcome()).isEqualTo(BLOCKED);
        assertThat(result.forwardRule()).isNull();
        assertThat(result.replyRule()).isNull();
        assertThat(expect(List.of(allowSsh(10)), SSH).outcome()).isEqualTo(BLOCKED);
    }

    @Test
    @DisplayName("Yalnızca en yüksek öncelikteki farklı eylemler belirsizlik yaratır")
    void conflictingActions() {
        var allow = allowSsh(100);
        var result = expect(List.of(DEFAULT, DENY, allow), SSH);
        assertThat(result.outcome()).isEqualTo(UNKNOWN);
        assertThat(result.forwardRule()).isNull();
        assertThat(result.explanation()).contains(DENY.describe(), allow.describe());
        assertThat(expect(List.of(DEFAULT, DENY, allow, allowSsh(101)), SSH).outcome()).isEqualTo(REACHABLE);
        assertThat(expect(List.of(DEFAULT, allow, allow), SSH).outcome()).isEqualTo(REACHABLE);
        var reverse = new Probe(WEB, GUEST, Protocol.ICMP, null);
        var permit = AclRule.of("izin", 100, "izin", GUEST, WEB, "icmp", "any");
        assertThat(expect(List.of(DEFAULT, DENY, permit), reverse).outcome()).isEqualTo(UNKNOWN);
    }

    @Test
    @DisplayName("Geçersiz adres, protokol ve portlar reddedilir")
    void invalidProbe() {
        for (String ip : List.of("any", "10.0.3.0/24", WEB + "/32", "10.0.0.256", "::1", "")) {
            assertThatIllegalArgumentException().isThrownBy(() -> new Probe(ip, WEB, Protocol.ICMP, null));
            assertThatIllegalArgumentException().isThrownBy(() -> new Probe(GUEST, ip, Protocol.ICMP, null));
        }
        assertThatIllegalArgumentException().isThrownBy(() -> new Probe(GUEST, WEB, null, null));
        assertThatIllegalArgumentException().isThrownBy(() -> new Probe(GUEST, WEB, Protocol.ANY, null));
        assertThatIllegalArgumentException().isThrownBy(() -> new Probe(GUEST, WEB, Protocol.ICMP, 1));
        assertThatIllegalArgumentException().isThrownBy(() -> new Probe(GUEST, WEB, Protocol.TCP, null));
        assertThatIllegalArgumentException().isThrownBy(() -> new Probe(GUEST, WEB, Protocol.UDP, 0));
        assertThatIllegalArgumentException().isThrownBy(() -> new Probe(GUEST, WEB, Protocol.TCP, 65536));
        assertThat(new Probe(GUEST, WEB, Protocol.UDP, 1).port()).isEqualTo(1);
        assertThat(new Probe(GUEST, WEB, Protocol.TCP, 65535).port()).isEqualTo(65535);
    }

    @Test
    @DisplayName("Dönüş yönünde yalnızca bazı portları kapatan öncelikli kural sonucu belirsiz yapar")
    void portSpecificReplyRuleMakesTheOutcomeUnknown() {
        AclRule replyDeny = AclRule.of("dönüş", 500, "ret", WEB, GUEST, "tcp", "40000-50000");
        var result = expect(List.of(DEFAULT, allowSsh(1100), replyDeny), SSH);
        assertThat(result.outcome()).isEqualTo(UNKNOWN);
        assertThat(result.explanation()).contains("geçici portuna bağlı");
        // Aynı kararı veren porta özel kural sonucu değiştirmez; düşük öncelikli olan da
        AclRule replyAllow = AclRule.of("dönüş", 500, "izin", WEB, GUEST, "tcp", "40000-50000");
        assertThat(expect(List.of(DEFAULT, replyAllow), SSH).outcome()).isEqualTo(REACHABLE);
        AclRule lowDeny = AclRule.of("dönüş", 1, "ret", WEB, GUEST, "tcp", "40000-50000");
        assertThat(expect(List.of(AclRule.of("v", 2, "izin", "any", "any", "any", "any"), lowDeny), SSH).outcome())
                .isEqualTo(REACHABLE);
        // Hiç kural eşleşmiyorsa düşer; porta özel izin sonucu belirsiz yapar
        assertThat(expect(List.of(allowSsh(1100), replyAllow), SSH).outcome()).isEqualTo(UNKNOWN);
        // Geçici port aralığının tamamını kapsayan kural kesin karar verir
        AclRule replyAll = AclRule.of("dönüş", 500, "ret", WEB, GUEST, "tcp", "1024-65535");
        assertThat(expect(List.of(DEFAULT, allowSsh(1100), replyAll), SSH).outcome()).isEqualTo(BLOCKED);
    }

    @Test
    @DisplayName("Gidiş kesin engelliyse dönüşün belirsizliği önemsizdir; eşit öncelikte kesişen kural belirsizdir")
    void blockedForwardWinsAndEqualPriorityOverlapIsUnknown() {
        AclRule replyDeny = AclRule.of("dönüş", 500, "ret", WEB, GUEST, "tcp", "40000-50000");
        AclRule forwardDeny = AclRule.of("ret", 2000, "ret", GUEST, WEB, "tcp", "22");
        assertThat(expect(List.of(DEFAULT, forwardDeny, replyDeny), SSH).outcome()).isEqualTo(BLOCKED);
        AclRule replyAllowAll = AclRule.of("izin", 500, "izin", WEB, GUEST, "tcp", "any");
        assertThat(expect(List.of(DEFAULT, allowSsh(1100), replyAllowAll, replyDeny), SSH).outcome())
                .isEqualTo(UNKNOWN);
    }
}
