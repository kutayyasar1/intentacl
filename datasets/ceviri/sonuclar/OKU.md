# Çeviri deneyi sonuçları

Bu klasör, `TranslationExperimentTest` ile **gerçekten ölçülmüş** koşuların raporlarını tutar.
Dosyalar elle düzenlenmez; koşudan sonra `backend/target/ceviri-raporu/` altından kopyalanır.

Adlandırma: `<model>-istem-<sürüm>.md` ve aynı adın `.json` karşılığı. JSON dosyası her denemenin
ham kaydını içerir (SRS FR-13: sağlayıcı, model, istem sürümü, ham çıktı, gecikme, token, maliyet).

| Dosya | Model | İstem | Doğruluk | Tarih |
|---|---|---|---:|---|
| `qwen2.5-7b-instruct-istem-v1` | qwen2.5:7b-instruct (yerel Ollama 0.40.22) | v1 | **%65,5** (131/200) | 14.12.2026 |

Koşu ortamı: RTX 3070 Laptop (8 GB VRAM), sıcaklık 0, en fazla iki yeniden deneme.
Ortanca gecikme 2570 ms, sağlayıcı hatası 7/200 (%3,5).
