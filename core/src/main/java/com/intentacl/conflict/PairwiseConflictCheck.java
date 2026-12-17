package com.intentacl.conflict;

import com.intentacl.rule.AclRule;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Kural çiftleri üzerindeki çakışmalar: doğrudan çelişki, gölgeleme, gereksizlik, korelasyon,
 * genelleme. Her aday kural, aktif kurallarla ve aynı değişiklik kümesindeki diğer adaylarla
 * karşılaştırılır (SRS FR-20). Varsayılan politika kuralı (öncelik 1) denetime katılmaz.
 *
 * <p>Aday-mevcut çiftinde "aday" yeni kural, "diğer" ağdaki kuraldır. İki aday çakıştığında,
 * sonucun aday listesinin sırasına bağlı olmaması için kimliği alfabetik olarak önce gelen aday
 * "aday", diğeri "diğer" olarak raporlanır.
 */
public class PairwiseConflictCheck implements ConflictCheck {

    @Override
    public List<Conflict> check(ConflictContext context) {
        List<AclRule> all = context.resultingRules();
        List<AclRule> candidates = context.candidateRules().stream().filter(r -> !r.isDefaultPolicy()).toList();
        // Silinecek kurallar ağda kalmayacağı için adaylarla karşılaştırılmaz.
        List<AclRule> active = context.remainingActiveRules().stream().filter(r -> !r.isDefaultPolicy()).toList();
        Set<String> candidateIds = candidates.stream().map(AclRule::id).collect(Collectors.toSet());

        List<Conflict> result = new ArrayList<>();
        for (int i = 0; i < candidates.size(); i++) {
            AclRule candidate = candidates.get(i);
            for (AclRule other : active) {
                compare(candidate, other, all, candidateIds).ifPresent(result::add);
            }
            for (int j = i + 1; j < candidates.size(); j++) {
                AclRule other = candidates.get(j);
                // İki aday karşılaştırılırken roller listedeki sıraya bağlı olmasın (NFR-REL-01):
                // kimliği alfabetik olarak önce gelen "aday", diğeri "diğer" olarak raporlanır.
                boolean candidateFirst = candidate.id().compareTo(other.id()) <= 0;
                compare(candidateFirst ? candidate : other, candidateFirst ? other : candidate, all, candidateIds)
                        .ifPresent(result::add);
            }
        }
        return result;
    }

    private Optional<Conflict> compare(AclRule candidate, AclRule other, List<AclRule> all, Set<String> candidateIds) {
        return RulePairClassifier.classify(candidate, other, all).map(type -> {
            MatchSpace intersection = MatchSpace.of(candidate).intersection(MatchSpace.of(other));
            return new Conflict(type, type.defaultSeverity(), candidate.id(), other.id(),
                    intersection.describe(), describe(type, candidate, other, candidateIds));
        });
    }

    private static String label(AclRule rule, Set<String> candidateIds) {
        return (candidateIds.contains(rule.id()) ? "aday kural #" : "mevcut kural #") + rule.id();
    }

    static String describe(ConflictType type, AclRule candidate, AclRule other, Set<String> candidateIds) {
        String c = label(candidate, candidateIds);
        String o = label(other, candidateIds);
        AclRule high = candidate.priority() >= other.priority() ? candidate : other;
        AclRule low = high == candidate ? other : candidate;
        String h = label(high, candidateIds);
        String l = label(low, candidateIds);
        return switch (type) {
            case DIRECT_CONTRADICTION -> capitalize(c) + " ile " + o + " aynı öncelikte (" + candidate.priority()
                    + ") ve kesişen trafik için farklı eylem belirtiyor; hangisinin uygulanacağı belirsiz.";
            case SHADOWING -> capitalize(l) + ", daha yüksek öncelikli " + h
                    + " tarafından tamamen kapsanıyor ve eylemleri farklı; " + l + " hiçbir zaman uygulanmaz.";
            case REDUNDANCY -> {
                AclRule redundant = RulePairClassifier.redundantRuleOf(candidate, other);
                AclRule keeper = redundant == candidate ? other : candidate;
                yield capitalize(label(redundant, candidateIds)) + ", aynı eylemli " + label(keeper, candidateIds)
                        + " nedeniyle etkisiz; kaldırılması ağın davranışını değiştirmez.";
            }
            case CORRELATION -> capitalize(c) + " ile " + o
                    + " kısmen kesişiyor ve eylemleri farklı; kesişimdeki trafiğe daha yüksek öncelikli "
                    + h + " (" + high.action().irValue() + ") uygulanır.";
            case GENERALIZATION -> "Yüksek öncelikli " + h + ", düşük öncelikli " + l
                    + " için bir istisna tanımlıyor; bu çoğunlukla bilinçli bir tercihtir.";
            case PROTECTED_FLOW_VIOLATION -> throw new IllegalStateException("Kural çifti için geçersiz tür");
        };
    }

    private static String capitalize(String s) {
        return s.isEmpty() ? s : Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }
}
