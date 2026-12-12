package com.intentacl.adapter.dataset;

import com.intentacl.adapter.ControllerCall;
import com.intentacl.adapter.ControllerCallLog;
import com.intentacl.adapter.ControllerException;
import com.intentacl.adapter.ControllerRule;
import com.intentacl.adapter.RyuFirewallAdapter;
import com.intentacl.adapter.RyuStubServer;
import com.intentacl.adapter.RyuStubServer.ReceivedRequest;
import com.intentacl.adapter.dataset.AdapterCase.ExpectedRequest;
import com.intentacl.testutil.TestJson;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Bir bağdaştırıcı test vakasını çalıştırır: sahte Ryu sunucusunu vakadaki hazır yanıtlarla
 * ayağa kaldırır, bağdaştırıcının işlemini çağırır ve beş şeyi denetler:
 *
 * <ol>
 *   <li>Gönderilen istekler beklenenle birebir aynı mı (yöntem, yol, gövde ve gövdedeki
 *       <em>alan sırası</em>; aynı kural her zaman aynı gövdeyi üretmelidir, SRS NFR-REL-01).</li>
 *   <li>İşlemin döndürdüğü denetleyici kuralları beklenenle aynı mı.</li>
 *   <li>Beklenen sonuç (başarılı / hata) ve hata iletisi tutuyor mu.</li>
 *   <li>Her HTTP isteği için bir çağrı kaydı tutulmuş mu (SRS FR-40).</li>
 *   <li>Vakadaki hazır yanıtların tamamı kullanılmış mı (fazla yanıt, eksik istek demektir).</li>
 * </ol>
 */
public final class AdapterCaseRunner {

    public AdapterCaseResult run(AdapterCase testCase) {
        try (RyuStubServer stub = RyuStubServer.start()) {
            stub.enqueue(testCase.responses());
            ControllerCallLog.Recording log = ControllerCallLog.recording();
            RyuFirewallAdapter adapter = new RyuFirewallAdapter(stub.properties(), log);

            List<ControllerRule> rules = List.of();
            ControllerException error = null;
            long start = System.nanoTime();
            try {
                rules = execute(adapter, testCase);
            } catch (ControllerException e) {
                error = e;
            }
            long micros = (System.nanoTime() - start) / 1_000;

            List<ReceivedRequest> requests = stub.received();
            List<ControllerCall> calls = log.calls();
            List<String> problems = check(testCase, requests, rules, calls, error, stub.pendingResponses());
            return new AdapterCaseResult(testCase, requests, rules, calls,
                    error == null ? null : error.getMessage(), error == null || error.reachable(),
                    problems, micros);
        }
    }

    private static List<ControllerRule> execute(RyuFirewallAdapter adapter, AdapterCase testCase) {
        return switch (testCase.operation()) {
            case ETKINLESTIR -> {
                adapter.enableModule();
                yield List.of();
            }
            case HAZIRLA -> List.of(adapter.prepare());
            case LISTELE -> adapter.listRules();
            case EKLE -> adapter.addRule(testCase.rule());
            case SIL -> {
                adapter.deleteRule(testCase.controllerRule());
                yield List.of();
            }
        };
    }

    // ------------------------------------------------------------------ denetimler

    private static List<String> check(AdapterCase testCase, List<ReceivedRequest> requests,
                                      List<ControllerRule> rules, List<ControllerCall> calls,
                                      ControllerException error, int pendingResponses) {
        List<String> problems = new ArrayList<>();
        checkRequests(testCase.expectedRequests(), requests, problems);
        checkOutcome(testCase, rules, error, problems);
        if (calls.size() != requests.size()) {
            problems.add("her HTTP isteği için bir çağrı kaydı olmalı (SRS FR-40): " + requests.size()
                    + " istek, " + calls.size() + " kayıt");
        }
        if (pendingResponses > 0) {
            problems.add(pendingResponses + " hazır yanıt kullanılmadı; beklenenden az istek gönderildi");
        }
        return List.copyOf(problems);
    }

    private static void checkRequests(List<ExpectedRequest> expected, List<ReceivedRequest> actual,
                                      List<String> problems) {
        if (expected.size() != actual.size()) {
            problems.add("istek sayısı: beklenen " + expected.size() + ", gönderilen " + actual.size());
        }
        for (int i = 0; i < Math.min(expected.size(), actual.size()); i++) {
            ExpectedRequest e = expected.get(i);
            ReceivedRequest a = actual.get(i);
            if (!e.method().equals(a.method()) || !e.path().equals(a.path())) {
                problems.add("istek[" + i + "]: beklenen " + e.method() + " " + e.path()
                        + ", gönderilen " + a.method() + " " + a.path());
            }
            checkBody(i, e.body(), a.body(), problems);
        }
    }

    private static void checkBody(int index, Map<String, Object> expected, String actualText,
                                  List<String> problems) {
        if (expected == null) {
            if (!actualText.isBlank()) {
                problems.add("istek[" + index + "]: gövdesiz istek bekleniyordu, gönderilen: " + actualText);
            }
            return;
        }
        Object parsed;
        try {
            parsed = TestJson.parse(actualText);
        } catch (IllegalArgumentException ex) {
            problems.add("istek[" + index + "]: gövde JSON değil: " + actualText);
            return;
        }
        if (!(parsed instanceof Map<?, ?> actual)) {
            problems.add("istek[" + index + "]: gövdede nesne bekleniyordu: " + actualText);
            return;
        }
        if (!expected.equals(actual)) {
            problems.add("istek[" + index + "] gövdesi: beklenen " + expected + ", gönderilen " + actual);
            return;
        }
        // Alan sırası da sabit olmalı: aynı kural her çalıştırmada aynı gövdeyi üretir (NFR-REL-01).
        List<?> expectedKeys = List.copyOf(expected.keySet());
        List<?> actualKeys = List.copyOf(actual.keySet());
        if (!expectedKeys.equals(actualKeys)) {
            problems.add("istek[" + index + "] gövdesinde alan sırası: beklenen " + expectedKeys
                    + ", gönderilen " + actualKeys);
        }
    }

    private static void checkOutcome(AdapterCase testCase, List<ControllerRule> rules,
                                     ControllerException error, List<String> problems) {
        if (testCase.expectError()) {
            if (error == null) {
                problems.add("hata bekleniyordu, işlem başarıyla tamamlandı");
            } else if (!error.getMessage().contains(testCase.expectedError())) {
                problems.add("hata iletisinde \"" + testCase.expectedError() + "\" geçmeli, gelen: "
                        + error.getMessage());
            }
            if (testCase.expectedReachable() != null && error != null
                    && error.reachable() != testCase.expectedReachable()) {
                problems.add("beklenen_ulasilabilir " + testCase.expectedReachable() + ", bulunan "
                        + error.reachable());
            }
            return;
        }
        if (error != null) {
            problems.add("işlem hata verdi: " + error.getMessage());
            return;
        }
        if (!testCase.expectedRules().equals(rules)) {
            problems.add("dönen kurallar: beklenen " + describe(testCase.expectedRules())
                    + ", bulunan " + describe(rules));
        }
    }

    private static String describe(List<ControllerRule> rules) {
        return rules.isEmpty() ? "—" : rules.stream().map(ControllerRule::describe).toList().toString();
    }
}
