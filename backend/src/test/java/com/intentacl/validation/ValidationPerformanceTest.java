package com.intentacl.validation;

import com.intentacl.context.Inventory;
import com.intentacl.experiment.TranslationCaseFiles;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * SRS NFR-PER-02: şema ve anlam doğrulaması bir değişiklik kümesi için 200 ms'den kısa sürmelidir.
 *
 * <p>Gerçek envanterle (datasets/envanter.json), 10 kurallık bir yanıt ve 500 aktif kuralla: aktif
 * kurallar silme eşleştirmesi ve gereksizlik denetimi için taranır, yani en pahalı yol ölçülür. Bir
 * kural silme isteğidir. Isınmadan sonra 50 ölçümün en kötüsü eşikle karşılaştırılır.
 */
class ValidationPerformanceTest {

    private static final long LIMIT_MS = 200;
    private static final String[] NAMES = {"guest_net", "staff_net", "lab_net", "mgmt_net", "server_net", "web_server",
            "file_server", "mail_server", "accounting", "db_server", "controller"};
    private static final String[][] SERVICES = {{"tcp", "http"}, {"tcp", "https"}, {"tcp", "ssh"}, {"tcp", "rdp"},
            {"tcp", "smtp"}, {"tcp", "mysql"}, {"udp", "dns"}, {"icmp", "any"}, {"any", "any"}};

    private static Map<String, Object> rule(Random rnd, int priority, String action) {
        String[] service = SERVICES[rnd.nextInt(SERVICES.length)];
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("oncelik", priority);
        m.put("eylem", action);
        m.put("kaynak", NAMES[rnd.nextInt(5)]);
        m.put("hedef", NAMES[5 + rnd.nextInt(NAMES.length - 5)]);
        m.put("protokol", service[0]);
        m.put("hedef_port", service[1]);
        m.put("gerekce", "başarım ölçümü");
        return m;
    }

    @Test
    @DisplayName("NFR-PER-02: 10 kurallık yanıt, 500 aktif kuralla 200 ms'nin altında doğrulanır")
    void tenRulesAgainstFiveHundredActiveWithinTwoHundredMs() {
        Inventory inventory = TranslationCaseFiles.inventory();
        Random rnd = new Random(20261221);
        List<Map<String, Object>> active = new ArrayList<>();
        for (int i = 0; i < 500; i++) {
            active.add(rule(rnd, 2 + i * 7, rnd.nextBoolean() ? "ret" : "izin"));
        }
        // Eklenecek 9 kural: her biri farklı bir kaynak–hedef çiftine, belirli bir hizmete (birbirini kapsamaz).
        List<Map<String, Object>> rules = new ArrayList<>();
        for (int i = 0; i < 9; i++) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("oncelik", 5000 + i * 100);
            m.put("eylem", "ret");
            m.put("kaynak", NAMES[i % 5]);
            m.put("hedef", NAMES[5 + i % 6]);
            m.put("protokol", SERVICES[i % 7][0]);
            m.put("hedef_port", SERVICES[i % 7][1]);
            m.put("gerekce", "başarım ölçümü");
            rules.add(m);
        }
        Map<String, Object> delete = new LinkedHashMap<>(active.get(123));
        delete.put("islem", "sil");
        rules.add(delete);
        Map<String, Object> response = new LinkedHashMap<>();
        response.put("durum", "tamam");
        response.put("kurallar", rules);
        IrValidator validator = new IrValidator();

        for (int i = 0; i < 20; i++) {
            validator.validate(response, inventory, active);
        }
        long[] us = new long[50];
        ValidationResult last = null;
        for (int i = 0; i < us.length; i++) {
            long start = System.nanoTime();
            last = validator.validate(response, inventory, active);
            us[i] = (System.nanoTime() - start) / 1_000;
        }
        Arrays.sort(us);
        System.out.printf("NFR-PER-02: 10 kural, 500 aktif kural; sonuç %s; ortanca %.2f ms, en kötü %.2f ms (eşik %d ms)%n",
                last.outcome(), us[us.length / 2] / 1000.0, us[us.length - 1] / 1000.0, LIMIT_MS);
        assertTrue(last.isValid(), "ölçülen yanıt geçerli olmalı: " + last.errors());
        assertTrue(last.rules().size() == 10, "10 kuralın hepsi doğrulanmalı");
        assertTrue(us[us.length - 1] / 1000 < LIMIT_MS, "en kötü süre " + us[us.length - 1] / 1000 + " ms");
    }
}
