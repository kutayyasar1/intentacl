package com.intentacl.validation;

import com.intentacl.conflict.ConflictType;
import com.intentacl.conflict.RulePairClassifier;
import com.intentacl.rule.AclRule;
import com.intentacl.conflict.MatchSpace;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Bir çevirinin kendi ekleme kuralları birbiriyle çelişiyor mu (SRS FR-10 kapsamında anlam denetimi)?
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
     */
    public record Problem(String message, String fix) {
    }

    /** Ekleme kuralları arasındaki gölgeleme ve doğrudan çelişkiler; sıra numaraları yanıttaki sıradır (1'den). */
    public static List<String> problems(List<CandidateRule> rules) {
        return find(rules).stream().map(Problem::message).toList();
    }

    /** {@link #problems} ile aynı, düzeltme önerileriyle birlikte. */
    public static List<Problem> find(List<CandidateRule> rules) {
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
                            raise(lowIndex, high)));
                } else if (type.get() == ConflictType.DIRECT_CONTRADICTION) {
                    MatchSpace ma = MatchSpace.of(a.rule());
                    MatchSpace mb = MatchSpace.of(b.rule());
                    // Biri ötekini kapsıyorsa dar olan istisnadır, öne alınır; kapsamıyorsa sırayı istek belirler
                    String fix = ma.covers(mb) ? raise(j, a.rule()) : mb.covers(ma) ? raise(i, b.rule()) : "";
                    problems.add(new Problem((i + 1) + ". kural (" + label(a.rule()) + ") ile " + (j + 1)
                            + ". kural (" + label(b.rule()) + ") aynı öncelikte ve eylemleri farklı; hangisinin"
                            + " uygulanacağı belirsiz.", fix));
                }
            }
        }
        return List.copyOf(problems);
    }

    /** Modele yeniden deneme isteminde gönderilecek açıklama: neden ve somut düzeltme. */
    public static String feedbackForLlm(List<Problem> problems) {
        StringBuilder text = new StringBuilder("Önceki yanıtındaki kurallar birbiriyle çelişiyor:");
        problems.forEach(p -> text.append("\n- ").append(p.message()));
        List<String> fixes = problems.stream().map(Problem::fix).filter(f -> !f.isEmpty()).distinct().toList();
        text.append("\nBÜYÜK öncelik sayısı önce değerlendirilir; istisna olan dar kuralın sayısı BÜYÜK olmalıdır.");
        if (fixes.isEmpty()) {
            text.append("\nKurallara farklı öncelikler verip yanıtı yeniden ver.");
        } else {
            text.append("\nYapman gereken düzeltme:");
            fixes.forEach(f -> text.append("\n- ").append(f));
            text.append("\nBaşka hiçbir alanı değiştirme ve hiçbir kuralı çıkarma; kuralların hepsi gerekli."
                    + " Önceki yanıtı bu düzeltmeyle aynen yeniden ver.");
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
