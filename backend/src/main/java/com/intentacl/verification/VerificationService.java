package com.intentacl.verification;

import com.intentacl.rule.AclRule;
import com.intentacl.rule.IpPrefix;
import com.intentacl.rule.Protocol;
import com.intentacl.verification.AgentClient.AgentHost;
import com.intentacl.verification.AgentClient.ProbeResult;
import com.intentacl.verification.ReachabilityModel.Expectation;
import com.intentacl.verification.ReachabilityModel.Outcome;
import com.intentacl.workflow.ChangeSet;
import com.intentacl.workflow.ChangeSetStatus;
import com.intentacl.workflow.IntentWorkflowService;
import com.intentacl.workflow.PlannedChange;
import com.intentacl.adapter.RyuRuleMapper;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.HashSet;
import java.util.Set;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Predicate;

/**
 * Doğrulama istemcisi (YB-13; SRS FR-37, FR-38, FR-39). Uygulanmış bir kümenin her değişikliği için kaynak ve
 * hedef öneklerinde birer host seçer, doğrulama ajanından (YB-14) test trafiği ister ve gözlemi aktif kurallardan
 * hesaplanan beklentiyle karşılaştırır (SDD 5.7). Sonuç kümeye eklenir; uyumsuz sonuç uzmana gösterilir ve
 * kümeyi geri alma önerilir ({@link IntentWorkflowService#revert}).
 *
 * <p>Beklenti yalnızca doğrulanan kuraldan değil, ağdaki <b>bütün</b> kurallardan hesaplanır: daha yüksek
 * öncelikli bir kural doğrulanan kuralı geçersiz kılıyorsa ağın gerçek davranışı odur. Denetleyici durumsuz
 * olduğu için yanıt paketinin de geçmesi gerekir ({@link ReachabilityModel}).
 *
 * <p>Denemenin hangi trafikle yapılacağı: ICMP kuralı ping; TCP/UDP kuralı kuralın portuna bağlantı (port "any"
 * ise TCP 80, UDP 53); protokolü "any" olan kural ping ile denenir.
 */
public final class VerificationService {

    /** Portu "any" olan TCP kuralının denendiği port. */
    public static final int DEFAULT_TCP_PORT = 80;
    /** Portu "any" olan UDP kuralının denendiği port. */
    public static final int DEFAULT_UDP_PORT = 53;

    private final IntentWorkflowService workflow;
    private final AgentClient agent;
    private final VerificationStore store;
    private final Clock clock;
    private final Duration maxDuration;

    /** Bir doğrulamanın en uzun süresi; aşılırsa kalan denemeler yapılmaz. */
    public static final Duration DEFAULT_MAX_DURATION = Duration.ofSeconds(60);

    /**
     * @param agent doğrulama ajanı; {@code null} ise doğrulama kapalıdır
     */
    public VerificationService(IntentWorkflowService workflow, AgentClient agent, VerificationStore store,
                               Clock clock) {
        this(workflow, agent, store, clock, DEFAULT_MAX_DURATION);
    }

    /**
     * @param maxDuration bir doğrulamanın en uzun süresi: onaydan hemen sonra yapılan doğrulama onay yanıtını
     *                    bekletir; yanıt vermeyen bir ajan onayı dakikalarca bekletmemelidir
     */
    public VerificationService(IntentWorkflowService workflow, AgentClient agent, VerificationStore store,
                               Clock clock, Duration maxDuration) {
        this.workflow = Objects.requireNonNull(workflow, "workflow");
        this.agent = agent;
        this.store = Objects.requireNonNull(store, "store");
        this.clock = Objects.requireNonNull(clock, "clock");
        this.maxDuration = Objects.requireNonNull(maxDuration, "maxDuration");
    }

    /** Doğrulama ajanı ayarlanmış mı. */
    public boolean enabled() {
        return agent != null;
    }

    /** Kümenin son doğrulaması; hiç doğrulanmadıysa boş. */
    public List<VerificationResult> latest(long changeSetId) {
        workflow.get(changeSetId); // yoksa 404
        return store.latest(changeSetId);
    }

    /**
     * Uygulanmış kümeyi ağda doğrular ve sonucu kaydeder.
     *
     * @throws VerificationException.Disabled         ajan ayarlanmamışsa
     * @throws VerificationException.NotApplicable    küme uygulanmış değilse
     * @throws VerificationException.AgentUnavailable ajanın host listesi alınamazsa (hiçbir şey kaydedilmez)
     */
    public List<VerificationResult> verify(long changeSetId) {
        if (agent == null) {
            throw new VerificationException.Disabled();
        }
        // Onaylarla aynı kilit: denemeler sürerken ağ değişmez, koşular sırayla numaralanır
        return workflow.exclusively(() -> {
            ChangeSet cs = workflow.get(changeSetId);
            if (cs.status() != ChangeSetStatus.APPLIED) {
                throw new VerificationException.NotApplicable("Değişiklik kümesi #" + changeSetId + " "
                        + cs.status() + " durumunda; yalnızca ağa uygulanmış (APPLIED) bir küme doğrulanabilir");
            }
            List<AgentHost> hosts = agent.hosts();
            Map<String, List<AclRule>> bySwitch = workflow.allRulesBySwitch();
            Set<String> inNetwork = new HashSet<>();
            bySwitch.values().forEach(rules -> rules.forEach(r -> inNetwork.add(RyuRuleMapper.contentKey(r))));
            Instant deadline = clock.instant().plus(maxDuration);
            List<VerificationResult> results = new ArrayList<>();
            for (PlannedChange change : cs.changes()) {
                if (clock.instant().isAfter(deadline)) {
                    results.add(new VerificationResult(0, clock.instant(), change.rule().describe(),
                            change.operation().irValue(), "", "", "", null, VerificationResult.Expected.BELIRSIZ, null,
                            VerificationResult.Verdict.HATA, "Doğrulama süresi (" + maxDuration.toSeconds()
                            + " sn) doldu; deneme yapılmadı."));
                } else {
                    results.add(check(change, hosts, bySwitch, inNetwork));
                }
            }
            return store.append(changeSetId, results);
        });
    }

    /** Sonuçlarda uyumsuz ya da hatalı bir deneme var mı (uzman uyarılır, geri alma önerilir). */
    public static boolean failed(List<VerificationResult> results) {
        return results.stream().anyMatch(r -> r.verdict() == VerificationResult.Verdict.UYUMSUZ
                || r.verdict() == VerificationResult.Verdict.HATA);
    }

    private VerificationResult check(PlannedChange change, List<AgentHost> hosts, Map<String, List<AclRule>> bySwitch,
                                     Set<String> inNetwork) {
        AclRule rule = change.rule();
        String operation = change.operation().irValue();
        String label = rule.describe();
        // Önce kuralın kendisi: denetleyici "eklendi" dediği hâlde kural ağda yoksa trafik varsayılan politikaya
        // düşer ve deneme yanlışlıkla uyumlu çıkabilir (FR-38)
        long present = RyuRuleMapper.expand(rule).stream().filter(p -> inNetwork.contains(RyuRuleMapper.contentKey(p)))
                .count();
        if (!change.isDelete() && present < RyuRuleMapper.expand(rule).size()) {
            return mismatch(label, operation, "Eklenen kural ağda yok (denetleyici kuralı kaybetmiş ya da kural sonradan "
                    + "silinmiş olabilir).");
        }
        if (change.isDelete() && present > 0) {
            return mismatch(label, operation, "Silinen kural ağda hâlâ duruyor.");
        }
        List<AgentHost> sources = hosts.stream().filter(h -> contains(rule.source(), h.ip())).toList();
        if (sources.isEmpty()) {
            return skipped(label, operation, "Topolojide kaynak önekinde (" + rule.source() + ") host yok; deneme "
                    + "yapılamadı");
        }
        Optional<AgentHost> source = Optional.empty();
        Optional<AgentHost> destination = Optional.empty();
        for (AgentHost candidate : sources) {
            destination = pick(hosts, h -> !h.name().equals(candidate.name()) && !h.ip().equals(candidate.ip())
                    && contains(rule.destination(), h.ip()));
            if (destination.isPresent()) {
                source = Optional.of(candidate);
                break;
            }
        }
        if (source.isEmpty()) {
            return skipped(label, operation, "Topolojide hedef önekinde (" + rule.destination() + ") kaynaktan farklı "
                    + "host yok; deneme yapılamadı");
        }
        Protocol protocol = switch (rule.protocol()) {
            case TCP, UDP, ICMP -> rule.protocol();
            case ANY -> Protocol.ICMP;
        };
        Integer port = switch (protocol) {
            case TCP -> rule.destinationPort().isAny() ? DEFAULT_TCP_PORT : rule.destinationPort().from();
            case UDP -> rule.destinationPort().isAny() ? DEFAULT_UDP_PORT : rule.destinationPort().from();
            default -> null;
        };
        String sourceHost = source.get().name();
        String destinationIp = destination.get().ip();
        Probe probe = new Probe(source.get().ip(), destinationIp, protocol, port);
        Expectation expectation = expect(bySwitch, probe);
        VerificationResult.Expected expected = switch (expectation.outcome()) {
            case REACHABLE -> VerificationResult.Expected.ERISIM_VAR;
            case BLOCKED -> VerificationResult.Expected.ERISIM_YOK;
            case UNKNOWN -> VerificationResult.Expected.BELIRSIZ;
        };
        String protocolName = protocol.irValue();
        ProbeResult observed;
        try {
            observed = agent.probe(sourceHost, destinationIp, protocol, port);
        } catch (VerificationException.AgentUnavailable e) {
            return new VerificationResult(0, clock.instant(), label, operation, sourceHost, destinationIp, protocolName,
                    port, expected, null, VerificationResult.Verdict.HATA, "Ajan denemeyi yapamadı: " + e.getMessage());
        }
        String detail = expectation.explanation() + " Ajan: " + (observed.reachable() ? "erişim var" : "erişim yok")
                + (observed.detail().isBlank() ? "" : " (" + observed.detail() + ")") + ".";
        VerificationResult.Verdict verdict;
        if (expected == VerificationResult.Expected.BELIRSIZ) {
            verdict = VerificationResult.Verdict.ATLANDI;
        } else {
            boolean wanted = expected == VerificationResult.Expected.ERISIM_VAR;
            verdict = observed.reachable() == wanted ? VerificationResult.Verdict.UYUMLU
                    : VerificationResult.Verdict.UYUMSUZ;
        }
        return new VerificationResult(0, clock.instant(), label, operation, sourceHost, destinationIp, protocolName, port,
                expected, observed.reachable(), verdict, detail);
    }

    /**
     * Her anahtar için beklenti; anahtarlar farklı sonuç veriyorsa belirsiz. Ağda kural yoksa
     * {@link com.intentacl.workflow.NetworkSnapshot#allRulesBySwitch} tek bir boş anahtar döndürür.
     */
    static Expectation expect(Map<String, List<AclRule>> bySwitch, Probe probe) {
        Expectation first = null;
        for (Map.Entry<String, List<AclRule>> e : bySwitch.entrySet()) {
            Expectation x = ReachabilityModel.expect(e.getValue(), probe);
            if (first == null) {
                first = x;
            } else if (x.outcome() != first.outcome()) {
                return new Expectation(Outcome.UNKNOWN, "Anahtarlardaki kurallar bu trafik için farklı sonuç veriyor; "
                        + "paketin hangi anahtardan geçeceği bilinmeden beklenti hesaplanamaz.", null, null);
            }
        }
        return first;
    }

    private VerificationResult mismatch(String label, String operation, String why) {
        return new VerificationResult(0, clock.instant(), label, operation, "", "", "", null,
                VerificationResult.Expected.BELIRSIZ, null, VerificationResult.Verdict.UYUMSUZ, why);
    }

    private VerificationResult skipped(String label, String operation, String why) {
        return new VerificationResult(0, clock.instant(), label, operation, "", "", "", null,
                VerificationResult.Expected.BELIRSIZ, null, VerificationResult.Verdict.ATLANDI, why);
    }

    private static Optional<AgentHost> pick(List<AgentHost> hosts, Predicate<AgentHost> matches) {
        return hosts.stream().filter(matches).findFirst();
    }

    /** Host adresi maskesiz bir IPv4 adresi ve önekin içinde mi; bozuk adresli host hiç seçilmez. */
    private static boolean contains(IpPrefix prefix, String ip) {
        try {
            IpPrefix host = IpPrefix.parse(ip);
            return host.toString().equals(ip + "/32") && prefix.contains(host);
        } catch (IllegalArgumentException e) {
            return false;
        }
    }
}
