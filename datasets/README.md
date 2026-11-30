# Test kümeleri

## 1. Çeviri test kümesi (SRS FR-42 – FR-46)

Planlanan yöntem ("önce cevap"):

1. Sabit bir ağ envanteri belirlenir (`guest_net`, `web_server`, `accounting` vb.).
2. Niyet kalıpları tanımlanır (tam engelleme, tek hizmete izin, tek hizmeti engelleme, silme, belirsiz niyet, envanterde olmayan ad).
3. Kalıplar envanterle doldurularak **beklenen kurallar** bir betikle üretilir.
4. Her beklenen kural kümesi için bir LLM'e 2–3 farklı **niyet cümlesi** yazdırılır.
5. Her cümle elle kontrol edilir; kuralı tam anlatmayanlar atılır.

Hedef: 100–150 niyet, ilk dil İngilizce. İsteme konan örnek niyet–kural çiftleri bu kümeden ayrı tutulur. Cümleleri üreten model raporda belirtilir.

## 2. Çakışma test kümesi (SRS FR-47, NFR-REL-02)

Kodla, kurgu yoluyla üretilir; LLM kullanılmaz. Üretici: `backend/src/test/java/com/intentacl/conflict/SyntheticCaseGenerator.java`.
