package com.intentacl.workflow;

import com.intentacl.rule.AclRule;
import com.intentacl.rule.Action;
import com.intentacl.rule.IpPrefix;
import com.intentacl.rule.PortRange;
import com.intentacl.rule.Protocol;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Onay ekranındaki etki özeti: küme onaylanırsa ağda ne değişeceği, sade cümlelerle. Ayrıca niyet
 * metninde geçen bir hizmetin (ör. "ping", "SSH") kümedeki hiçbir kurala yansımadığı durumlar için
 * uyarı verir. Bu uyarı bir sezgidir, kesin bir denetim değildir: modelin yanlış kuralı seçtiği
 * (ör. "ping engelini kaldır" denirken TCP kuralını silmesi) hataların uzmanın gözünden kaçmamasına
 * yardım eder. Kesin denetimler çakışma denetleyicisindedir.
 *
 * @param headline değişikliklerin sayısal özeti (ör. "1 yeni engel, 1 kural silme.")
 * @param lines    her değişiklik için bir cümle, kümedeki sırayla
 * @param warnings niyetle kurallar arasındaki olası uyumsuzluklar; yoksa boş
 */
public record ImpactSummary(String headline, List<String> lines, List<String> warnings) {

    public ImpactSummary {
        lines = List.copyOf(lines);
        warnings = List.copyOf(warnings);
    }

    /** Niyette aranan hizmet: metindeki kalıp ve kuralın ona dokunup dokunmadığı. */
    private record Mention(String word, Pattern pattern, Protocol protocol, int port, String what) {
        boolean touchedBy(AclRule r) {
            if (r.protocol() == Protocol.ANY) {
                return true;
            }
            if (r.protocol() != protocol) {
                return false;
            }
            return port == 0 || r.destinationPort().contains(new PortRange(port, port));
        }
    }

    private static Mention mention(String word, String regex, Protocol protocol, int port, String what) {
        return new Mention(word, Pattern.compile(regex, Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE), protocol,
                port, what);
    }

    private static final List<Mention> MENTIONS = List.of(
            mention("ping", "\\b(ping|icmp)", Protocol.ICMP, 0, "ICMP (ping)"),
            mention("SSH", "\\bssh\\b", Protocol.TCP, 22, "SSH (tcp/22)"),
            mention("HTTPS", "\\bhttps\\b", Protocol.TCP, 443, "HTTPS (tcp/443)"),
            mention("HTTP", "\\bhttp\\b(?!s)", Protocol.TCP, 80, "HTTP (tcp/80)"),
            mention("RDP", "\\b(rdp|remote desktop|uzak masaüstü)", Protocol.TCP, 3389, "RDP (tcp/3389)"),
            mention("SMTP", "\\bsmtp\\b", Protocol.TCP, 25, "SMTP (tcp/25)"),
            mention("MySQL", "\\bmysql\\b", Protocol.TCP, 3306, "MySQL (tcp/3306)"),
            mention("DNS", "\\bdns\\b", Protocol.UDP, 53, "DNS (udp/53)"));

    public static ImpactSummary of(String intent, List<PlannedChange> changes) {
        List<String> lines = new ArrayList<>();
        int denies = 0;
        int allows = 0;
        int deletes = 0;
        for (PlannedChange c : changes) {
            lines.add(sentence(c));
            if (c.isDelete()) {
                deletes++;
            } else if (c.rule().action() == Action.DENY) {
                denies++;
            } else {
                allows++;
            }
        }
        return new ImpactSummary(headline(denies, allows, deletes), lines, warnings(intent, changes));
    }

    private static String headline(int denies, int allows, int deletes) {
        if (denies + allows + deletes == 0) {
            return "Ağda hiçbir şey değişmez.";
        }
        List<String> parts = new ArrayList<>();
        if (denies > 0) {
            parts.add(denies + " yeni engel");
        }
        if (allows > 0) {
            parts.add(allows + " yeni izin");
        }
        if (deletes > 0) {
            parts.add(deletes + " kural silme");
        }
        return String.join(", ", parts) + ".";
    }

    static String sentence(PlannedChange c) {
        AclRule r = c.rule();
        String flow = endpoint(c.sourceName(), r.source(), "her kaynak") + " → "
                + endpoint(c.destinationName(), r.destination(), "her hedef") + ", " + traffic(r, c.portName());
        if (c.isDelete()) {
            return r.action() == Action.DENY
                    ? "Engel kaldırılır: " + flow + ". Bu trafiğe artık altındaki kurallar (yoksa varsayılan izin) "
                            + "uygulanır."
                    : "İzin kaldırılır: " + flow + ". Bu trafiğe artık altındaki kurallar uygulanır.";
        }
        return (r.action() == Action.DENY ? "Engellenir: " : "İzin verilir: ") + flow + " (öncelik " + r.priority()
                + ").";
    }

    private static String endpoint(String name, IpPrefix prefix, String any) {
        if (prefix.isAny()) {
            return any;
        }
        String value = prefix.toString();
        return name == null || name.isBlank() || name.equals(value) ? value : name + " (" + value + ")";
    }

    static String traffic(AclRule r, String portName) {
        return switch (r.protocol()) {
            case ANY -> "bütün trafik";
            case ICMP -> "ICMP (ping)";
            case TCP, UDP -> {
                String proto = r.protocol().irValue();
                PortRange port = r.destinationPort();
                if (port.isAny()) {
                    yield "bütün " + proto.toUpperCase(Locale.ROOT);
                }
                String value = proto + "/" + port;
                boolean named = portName != null && !portName.isBlank() && !portName.equals(port.toString())
                        && !portName.equalsIgnoreCase("any");
                yield named ? portName.toUpperCase(Locale.ROOT) + " (" + value + ")" : value;
            }
        };
    }

    private static List<String> warnings(String intent, List<PlannedChange> changes) {
        List<String> warnings = new ArrayList<>();
        if (intent == null || changes.isEmpty()) {
            return warnings;
        }
        for (Mention m : MENTIONS) {
            if (m.pattern().matcher(intent).find() && changes.stream().noneMatch(c -> m.touchedBy(c.rule()))) {
                warnings.add("Niyette “" + m.word() + "” geçiyor ama kümedeki hiçbir kural " + m.what()
                        + " trafiğine dokunmuyor. Kuralların niyete uyduğunu denetleyin.");
            }
        }
        return warnings;
    }
}
