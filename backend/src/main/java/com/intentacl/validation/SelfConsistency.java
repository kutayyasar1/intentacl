package com.intentacl.validation;

import com.intentacl.conflict.ConflictType;
import com.intentacl.conflict.RulePairClassifier;
import com.intentacl.rule.AclRule;
import com.intentacl.rule.Action;
import com.intentacl.conflict.MatchSpace;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Bir çevirinin kendi ekleme kuralları birbiriyle çelişiyor ya da hiçbir şey değiştirmiyor mu (SRS FR-10
 * kapsamında anlam denetimi)?
 *
 * <p><b>Etkisiz izin</b> (istem v7, somut düzeltmesi v8): bir izin kuralıyla kesişen hiçbir ret kuralı yoksa, ne aynı yanıtta
 * ne ağda, kural hiçbir trafiği değiştirmez; ağın varsayılanı izindir. En sık görüldüğü yer yine "X, Y'ye
 * yalnızca S ile erişsin" isteğidir: model izni yazıp "geri kalanı engelle" kuralını unutur. Ağdaki bir
 * ret kuralını delen izin kuralı (bilinçli istisna) etkilidir ve işaretlenmez.
 *
 * <p>Aynı yanıttaki iki kural arasında <b>gölgeleme</b> (büyük öncelikli kural, farklı eylemli küçük
 * öncelikli kuralı tamamen kapsıyor) ya da <b>doğrudan çelişki</b> (aynı öncelik, kesişen alan, farklı
 * eylem) varsa, kurallardan biri hiçbir zaman uygulanmaz ya da hangisinin uygulanacağı belirsizdir.
 * Kullanıcı ne istemiş olursa olsun bu bir çeviri hatasıdır: kimse hiç çalışmayacak bir kural istemez.
 * Bu yüzden denetim, test kümesine bakılarak yazılmış bir kural değil, iki kuralın anlamından çıkan
 * bir sonuçtur. En sık görüldüğü yer "X, Y'ye yalnızca S ile erişsin" isteğidir: model izin ve ret
 * kurallarını doğru yazıp öncelikleri ters verir, izin hiç çalışmaz.
 *
 * <p>Böyle bir yanıt, deneme hakkı varsa nedeniyle ve <b>somut bir düzeltmeyle</b> ("1. kuralın
 * önceliğini 1110 yap") modele geri gönderilir. Yalnızca nedeni anlatan ilk sürüm (istem v5) ölçüldü ve
 * işe yaramadı: qwen2.5:7b üç denemede de aynı yanıtı verdi (datasets/ceviri/sonuclar/OKU.md). Kurallar
 * kendiliğinden düzeltilmez: dar kuralı öne almak bir izni etkinleştirebilir, yani erişim açabilir; bu
 * karar modelin yeni yanıtına ve sonunda uzmana bırakılır. Hak kalmadıysa
 * kurallar olduğu gibi döner; çatışma denetleyicisi aynı durumu engelleyici çatışma olarak gösterir
 * (YB-03), yani kural ağa gitmez.
 */
public final class SelfConsistency {

    private SelfConsistency() {
    }

    /**
     * Bulunan bir sorun.
     *
     * @param message modele ve uzmana gösterilen açıklama
     * @param fix     somut düzeltme ("1. kuralın önceliğini 1110 yap"); verilemiyorsa boş
     * @param kind    sorunun türü
     */
    public record Problem(String message, String fix, Kind kind) {
    }

    /** Sorun türü. */
    public enum Kind {
        /** Öncelik sırası: gölgeleme ya da aynı öncelikte çelişki. */
        ORDER,
        /** Hiçbir trafiği değiştirmeyen izin kuralı. */
        NO_EFFECT
    }

    /** Ağda kural yokken {@link #find(List, List)}; sıra numaraları yanıttaki sıradır (1'den). */
    public static List<String> problems(List<CandidateRule> rules) {
        return find(rules, List.of()).stream().map(Problem::message).toList();
    }

    /**
     * Ekleme kuralları arasındaki gölgeleme ve doğrudan çelişkiler ile etkisiz izin kuralları.
     *
     * @param rules  çevirinin kuralları
     * @param active yanıttaki silmelerden sonra ağda kalacak aktif kurallar
     */
    public static List<Problem> find(List<CandidateRule> rules, List<AclRule> active) {
        List<Problem> problems = new ArrayList<>();
        for (int i = 0; i < rules.size(); i++) {
            for (int j = i + 1; j < rules.size(); j++) {
                CandidateRule a = rules.get(i);
                CandidateRule b = rules.get(j);
                if (a.isDelete() || b.isDelete()) {
                    continue;
                }
                Optional<ConflictType> type = RulePairClassifier.classify(a.rule(), b.rule(), List.of());
                if (type.isEmpty()) {
                    continue;
                }
                if (type.get() == ConflictType.SHADOWING) {
                    boolean aHigh = a.rule().priority() > b.rule().priority();
                    int highIndex = aHigh ? i : j;
                    int lowIndex = aHigh ? j : i;
                    AclRule high = rules.get(highIndex).rule();
                    problems.add(new Problem(shadowing(highIndex, high, lowIndex, rules.get(lowIndex).rule()),
                            raise(lowIndex, high), Kind.ORDER));
                } else if (type.get() == ConflictType.DIRECT_CONTRADICTION) {
                    MatchSpace ma = MatchSpace.of(a.rule());
                    MatchSpace mb = MatchSpace.of(b.rule());
                    // Biri ötekini kapsıyorsa dar olan istisnadır, öne alınır; kapsamıyorsa sırayı istek belirler
                    String fix = ma.covers(mb) ? raise(j, a.rule()) : mb.covers(ma) ? raise(i, b.rule()) : "";
                    problems.add(new Problem((i + 1) + ". kural (" + label(a.rule()) + ") ile " + (j + 1)
                            + ". kural (" + label(b.rule()) + ") aynı öncelikte ve eylemleri farklı; hangisinin"
                            + " uygulanacağı belirsiz.", fix, Kind.ORDER));
                }
            }
        }
        for (int i = 0; i < rules.size(); i++) {
            CandidateRule c = rules.get(i);
            if (!c.isDelete() && c.rule().action() == Action.ALLOW && !c.rule().isDefaultPolicy()
                    && !touchesADeny(c.rule(), rules, active)) {
                problems.add(new Problem((i + 1) + ". kural (" + label(c.rule()) + ") hiçbir trafiği değiştirmiyor:"
                        + " onunla kesişen bir ret kuralı ne bu yanıtta ne ağda var ve ağda varsayılan olarak her"
                        + " trafik zaten serbest.", denyRest(i, c), Kind.NO_EFFECT));
            }
        }
        return List.copyOf(problems);
    }

    /**
     * Etkisiz izin için somut düzeltme (istem v8): eklenecek ret kuralı hazır JSON olarak verilir. v7 yalnızca
     * "aynı kaynak ve hedef için bir ret kuralı da yaz" diyordu; qwen2.5:7b üç denemede de aynı izin kuralını
     * döndürdü (sıra sorununda v5 → v6 geçişinde görülenin aynısı). Kural kendiliğinden eklenmez: istek
     * sınırlama içermiyorsa engelleme erişim keser; karar modelin yeni yanıtına ve sonunda uzmana kalır.
     */
    private static String denyRest(int index, CandidateRule allow) {
        int priority = allow.rule().priority();
        int deny = Math.max(AclRule.MIN_PRIORITY, priority - 10);
        String raise = deny < priority ? "" : " ve " + (index + 1) + ". kuralın \"oncelik\" değerini " + (deny + 10)
                + " yap";
        return "İstek erişimi bir hizmetle SINIRLIYORSA (\"yalnızca\", \"sadece\", \"başka hiçbir şey\", \"geri"
                + " kalanı engellensin\" gibi), " + (index + 1) + ". kuralı aynen bırak, kurallar listesine şu ret"
                + " kuralını EKLE" + raise + ": {\"oncelik\":" + deny + ",\"eylem\":\"ret\",\"kaynak\":\""
                + allow.sourceName() + "\",\"hedef\":\"" + allow.destinationName() + "\",\"protokol\":\"any\","
                + "\"hedef_port\":\"any\",\"gerekce\":\"izin verilen hizmet dışındaki erişim engellenir\"}."
                + " İstek bir sınırlama içermiyorsa ve istenen erişim zaten açıksa durum \"belirsiz\" döndür ve"
                + " erişimin zaten açık olduğunu söyleyip ne istendiğini sor.";
    }

    /** İzin kuralıyla kesişen bir ret kuralı var mı (yanıttaki eklemeler ya da ağda kalacak kurallar)? */
    private static boolean touchesADeny(AclRule allow, List<CandidateRule> rules, List<AclRule> active) {
        MatchSpace space = MatchSpace.of(allow);
        for (CandidateRule other : rules) {
            if (!other.isDelete() && other.rule().action() == Action.DENY
                    && MatchSpace.of(other.rule()).intersects(space)) {
                return true;
            }
        }
        for (AclRule rule : active) {
            if (rule.action() == Action.DENY && MatchSpace.of(rule).intersects(space)) {
                return true;
            }
        }
        return false;
    }

    /** Modele yeniden deneme isteminde gönderilecek açıklama: neden ve somut düzeltme. */
    public static String feedbackForLlm(List<Problem> problems) {
        List<Problem> order = problems.stream().filter(p -> p.kind() == Kind.ORDER).toList();
        List<Problem> noEffect = problems.stream().filter(p -> p.kind() == Kind.NO_EFFECT).toList();
        StringBuilder text = new StringBuilder();
        if (!order.isEmpty()) {
            text.append("Önceki yanıtındaki kurallar birbiriyle çelişiyor:");
            order.forEach(p -> text.append("\n- ").append(p.message()));
            List<String> fixes = order.stream().map(Problem::fix).filter(f -> !f.isEmpty()).distinct().toList();
            text.append("\nBÜYÜK öncelik sayısı önce değerlendirilir; istisna olan dar kuralın sayısı BÜYÜK olmalıdır.");
            if (fixes.isEmpty()) {
                text.append("\nKurallara farklı öncelikler verip yanıtı yeniden ver.");
            } else {
                text.append("\nYapman gereken düzeltme:");
                fixes.forEach(f -> text.append("\n- ").append(f));
                text.append("\nBaşka hiçbir alanı değiştirme ve hiçbir kuralı çıkarma; kuralların hepsi gerekli."
                        + " Önceki yanıtı bu düzeltmeyle aynen yeniden ver.");
            }
        }
        if (!noEffect.isEmpty()) {
            if (!text.isEmpty()) {
                text.append("\n\n");
            }
            text.append("Önceki yanıtında etkisiz kural var:");
            noEffect.forEach(p -> text.append("\n- ").append(p.message()));
            text.append("\nYapman gereken düzeltme:");
            noEffect.forEach(p -> text.append("\n- ").append(p.fix()));
        }
        return text.toString();
    }

    /** Dar kuralı, onu kapsayan kuralın üstüne taşıyan düzeltme. */
    private static String raise(int lowIndex, AclRule high) {
        int target = Math.min(high.priority() + 100, AclRule.MAX_PRIORITY);
        return (lowIndex + 1) + ". kuralın \"oncelik\" değerini " + target + " yap.";
    }

    private static String shadowing(int highIndex, AclRule high, int lowIndex, AclRule low) {
        return (highIndex + 1) + ". kural (" + label(high) + ") " + (lowIndex + 1) + ". kuralı (" + label(low)
                + ") tamamen kapsıyor ve önceliği daha büyük; bu yüzden " + (lowIndex + 1)
                + ". kural hiçbir zaman uygulanmaz.";
    }

    private static String label(AclRule rule) {
        return rule.action().irValue() + ", öncelik " + rule.priority();
    }
}
