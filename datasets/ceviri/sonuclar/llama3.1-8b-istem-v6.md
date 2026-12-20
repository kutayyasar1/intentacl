# Çeviri deneyi raporu

Bu dosya deney ekranı ya da `TranslationExperimentTest` tarafından üretilmiştir; elle düzenlenmez.

| Alan | Değer |
|---|---|
| Sağlayıcı | ollama |
| Model | llama3.1:8b |
| İstem şablonu | v6 |
| Niyet cümlesi | 200 |
| Zaman | 2026-12-20T19:12:20.197628800Z |
| Toplam süre | 1365 sn |

## Genel sonuç

**Doğruluk: %85,0** (170 / 200)

| Sonuç | Sayı | Oran |
|---|---:|---:|
| CEVIRILEMEDI | 3 | %1,5 |
| DOGRU | 170 | %85,0 |
| YANLIS_DURUM | 7 | %3,5 |
| YANLIS_KURAL | 20 | %10,0 |

## Kalıba göre doğruluk

| Kalıp | Doğru | Toplam | Oran |
|---|---:|---:|---:|
| belirsiz_niyet | 13 | 16 | %81,3 |
| bilinmeyen_ad | 14 | 16 | %87,5 |
| herkese_hizmet_engelleme | 15 | 16 | %93,8 |
| hizmet_engelleme | 28 | 30 | %93,3 |
| icmp_engelleme | 16 | 16 | %100,0 |
| iki_yonlu_engelleme | 9 | 12 | %75,0 |
| silme | 14 | 24 | %58,3 |
| tam_engelleme | 29 | 30 | %96,7 |
| tek_hizmete_izin | 32 | 40 | %80,0 |

## Deneme sayısı dağılımı

SRS FR-10: şema hatasında en fazla iki yeniden deneme.

| Deneme | Cümle | Oran |
|---|---:|---:|
| 1 | 158 | %79,0 |
| 2 | 35 | %17,5 |
| 3 | 7 | %3,5 |

## Sağlayıcı hataları

Modelin hiç yanıt veremediği cümleler (zaman aşımı, tekrar sınırı, bozuk yanıt). Niyeti yanlış anlamaktan ayrı bir bulgudur.

| Ölçü | Değer |
|---|---:|
| Sağlayıcı hatası | 0 |
| Oranı | %0,0 |

## Gecikme ve maliyet

| Ölçü | Değer |
|---|---:|
| Ortanca gecikme | 4014 ms |
| Ortalama gecikme | 6824 ms |
| Toplam token | 443669 |
| Tahmini maliyet | 0,0000 USD |

## Yanlış sonuçlar (30)

| Cümle | Kalıp | Sonuç | Niyet | Açıklama |
|---|---|---|---|---|
| T1-009#1 | tam_engelleme | YANLIS_DURUM | The admin network should be cut off from the file server. | kural beklenirken belirsiz döndü: Ağ envanterinde 'admin_net' adında bir nesne bulunamadı. Hangi host, alt ağ veya hizmeti kastettiniz? |
| T2-005#1 | tek_hizmete_izin | YANLIS_KURAL | mgmt_net should only use SSH on the mail server. | kurallar farklı: beklenen [ALLOW 10.0.9.0/24->10.0.1.30/32 TCP/22, DENY 10.0.9.0/24->10.0.1.30/32 ANY/any], gelen [ALLOW 10.0.9.0/24->10.0.1.30/32 TCP/22] |
| T2-008#1 | tek_hizmete_izin | YANLIS_KURAL | mgmt_net should only reach the mail server over HTTPS. | kurallar farklı: beklenen [ALLOW 10.0.9.0/24->10.0.1.30/32 TCP/443, DENY 10.0.9.0/24->10.0.1.30/32 ANY/any], gelen [ALLOW 10.0.9.0/24->10.0.1.30/32 TCP/443] |
| T2-011#1 | tek_hizmete_izin | YANLIS_KURAL | mgmt_net should only reach the website server over HTTPS. | kurallar farklı: beklenen [ALLOW 10.0.9.0/24->10.0.1.10/32 TCP/443, DENY 10.0.9.0/24->10.0.1.10/32 ANY/any], gelen [ALLOW 10.0.9.0/24->10.0.1.10/32 TCP/443] |
| T2-013#1 | tek_hizmete_izin | YANLIS_KURAL | Guests should only use remote desktop on the file server. | kurallar farklı: beklenen [ALLOW 10.0.3.0/24->10.0.1.20/32 TCP/3389, DENY 10.0.3.0/24->10.0.1.20/32 ANY/any], gelen [DENY 10.0.3.0/24->10.0.1.20/32 TCP/3389] |
| T2-013#2 | tek_hizmete_izin | YANLIS_KURAL | Please permit guest_net to reach file_server only via RDP and deny everything else. | kurallar farklı: beklenen [ALLOW 10.0.3.0/24->10.0.1.20/32 TCP/3389, DENY 10.0.3.0/24->10.0.1.20/32 ANY/any], gelen [ALLOW 10.0.3.0/24->10.0.1.20/32 TCP/3389] |
| T2-014#1 | tek_hizmete_izin | CEVIRILEMEDI | Admins should only reach accounting with remote desktop. | Niyet 3 denemede kurala çevrilemedi. Son hata (VALIDATION_ERROR): Silinmesi istenen kural ağdaki aktif kurallar arasında yok. Silme isteğinde aktif kurallar listesindeki kuralı aynen yaz; listede uyan kural yoksa durum "belirsiz" olmalı |
| T2-015#1 | tek_hizmete_izin | YANLIS_DURUM | The lab should only send mail through SMTP, nothing else on that server. | kural beklenirken belirsiz döndü: Ağ envanterinde 'smtp_server' adında bir nesne bulunamadı. Hangi host, alt ağ veya hizmeti kastettiniz? |
| T2-018#1 | tek_hizmete_izin | CEVIRILEMEDI | Guests should only get remote desktop on the database server. | Niyet 3 denemede kurala çevrilemedi. Son hata (VALIDATION_ERROR): "any" protokolünde port belirtilemez; hedef_port "any" olmalı |
| T3-008#1 | hizmet_engelleme | YANLIS_KURAL | No remote desktop from the lab to accounting. | kurallar farklı: beklenen [DENY 10.0.5.0/24->10.0.2.10/32 TCP/3389], gelen [DENY 10.0.5.0/24->10.0.2.10/32 ANY/any] |
| T3-010#1 | hizmet_engelleme | YANLIS_KURAL | The lab shouldn't reach the website over HTTPS. | kurallar farklı: beklenen [DENY 10.0.5.0/24->10.0.1.10/32 TCP/443], gelen [ALLOW 10.0.5.0/24->10.0.1.10/32 TCP/443, DENY 10.0.5.0/24->10.0.1.10/32 ANY/any] |
| T4-001#1 | iki_yonlu_engelleme | YANLIS_KURAL | Keep the lab and the office network completely separate from each other. | kurallar farklı: beklenen [DENY 10.0.4.0/24->10.0.5.0/24 ANY/any, DENY 10.0.5.0/24->10.0.4.0/24 ANY/any], gelen [ALLOW 10.0.5.0/24->10.0.5.0/24 ANY/any, DENY 10.0.4.0/24->10.0.5.0/24 ANY/any, DENY 10.0.5.0/24->10.0.4.0/24 ANY/any] |
| T4-003#1 | iki_yonlu_engelleme | YANLIS_DURUM | Isolate the admin network and the office network from one another. | kural beklenirken belirsiz döndü: Hangi ağın diğerinin erişimi kısıtlanacak? (admin network veya office network) |
| T4-006#1 | iki_yonlu_engelleme | YANLIS_KURAL | Keep the lab and the IT management network apart in both directions. | kurallar farklı: beklenen [DENY 10.0.5.0/24->10.0.9.0/24 ANY/any, DENY 10.0.9.0/24->10.0.5.0/24 ANY/any], gelen [DENY 10.0.5.0/24->10.0.9.0/24 ANY/any] |
| T5-007#2 | herkese_hizmet_engelleme | YANLIS_KURAL | Please deny RDP access to the internal file sharing server from all sources. | kurallar farklı: beklenen [DENY any->10.0.1.20/32 TCP/3389], gelen [DENY any->10.0.1.20/32 ANY/any] |
| S1-001#2 | silme | YANLIS_KURAL | Please remove the rule that blocks SSH access from lab_net to db_server; that restriction is no longer needed. | kurallar farklı: beklenen [SIL[aktif 2] DENY 10.0.5.0/24->10.0.2.20/32 TCP/22], gelen [SIL[aktif 2] DENY 10.0.5.0/24->10.0.2.20/32 TCP/22, SIL[aktif 3] DENY 10.0.3.0/24->10.0.2.10/32 TCP/3389] |
| S1-002#1 | silme | YANLIS_KURAL | Please lift the block that stops guests from reaching the website server. | kurallar farklı: beklenen [SIL[aktif 3] DENY 10.0.3.0/24->10.0.1.10/32 ANY/any], gelen [DENY 10.0.3.0/24->10.0.1.10/32 ANY/any, DENY 10.0.3.0/24->10.0.1.20/32 ANY/any, DENY 10.0.3.0/24->10.0.2.10/32 TCP/443] |
| S1-003#1 | silme | YANLIS_KURAL | Guests should be able to ping the mail server again. | kurallar farklı: beklenen [SIL[aktif 2] DENY 10.0.3.0/24->10.0.1.30/32 ICMP/any], gelen [ALLOW 10.0.3.0/24->10.0.1.30/32 ICMP/any, DENY 10.0.3.0/24->10.0.1.30/32 ANY/any] |
| S1-005#1 | silme | YANLIS_KURAL | The lab should be able to use plain HTTP on the website again. | kurallar farklı: beklenen [SIL[aktif 3] DENY 10.0.5.0/24->10.0.1.10/32 TCP/80], gelen [ALLOW 10.0.5.0/24->10.0.1.10/32 TCP/80, SIL[aktif 3] DENY 10.0.5.0/24->10.0.1.10/32 TCP/80] |
| S1-006#1 | silme | YANLIS_KURAL | Drop the HTTP block between the office network and the website server. | kurallar farklı: beklenen [SIL[aktif 1] DENY 10.0.4.0/24->10.0.1.10/32 TCP/80], gelen [ALLOW 10.0.4.0/24->10.0.1.10/32 TCP/80, SIL[aktif 1] DENY 10.0.4.0/24->10.0.1.10/32 TCP/80] |
| S1-006#2 | silme | YANLIS_KURAL | Please delete the restriction that denies HTTP traffic from staff_net to web_server. | kurallar farklı: beklenen [SIL[aktif 1] DENY 10.0.4.0/24->10.0.1.10/32 TCP/80], gelen [SIL[aktif 3] DENY 10.0.3.0/24->10.0.2.10/32 ICMP/any] |
| S1-007#1 | silme | YANLIS_KURAL | The lab should be able to ping accounting again. | kurallar farklı: beklenen [SIL[aktif 2] DENY 10.0.5.0/24->10.0.2.10/32 ICMP/any], gelen [ALLOW 10.0.5.0/24->10.0.2.10/32 ICMP/any, SIL[aktif 2] DENY 10.0.5.0/24->10.0.2.10/32 ICMP/any] |
| S1-008#1 | silme | YANLIS_KURAL | Let guests ping the website server again. | kurallar farklı: beklenen [SIL[aktif 3] DENY 10.0.3.0/24->10.0.1.10/32 ICMP/any], gelen [ALLOW 10.0.3.0/24->10.0.1.10/32 ICMP/any, SIL[aktif 3] DENY 10.0.3.0/24->10.0.1.10/32 ICMP/any] |
| S1-010#1 | silme | YANLIS_KURAL | Guests should be able to ping the database server again. | kurallar farklı: beklenen [SIL[aktif 2] DENY 10.0.3.0/24->10.0.2.20/32 ICMP/any], gelen [ALLOW 10.0.3.0/24->10.0.2.20/32 ICMP/any, DENY 10.0.3.0/24->10.0.2.20/32 ANY/any] |
| S1-012#1 | silme | YANLIS_KURAL | Admins need HTTPS on the web server back. | kurallar farklı: beklenen [SIL[aktif 3] DENY 10.0.9.0/24->10.0.1.10/32 TCP/443], gelen [ALLOW 10.0.3.0/24->10.0.1.10/32 TCP/443, DENY 10.0.5.0/24->10.0.1.20/32 ANY/any, DENY 10.0.9.0/24->10.0.1.20/32 ICMP/any] |
| B1-004#1 | belirsiz_niyet | YANLIS_DURUM | Please restrict access to the file server. | belirsiz beklenirken 1 kural üretildi |
| B1-004#2 | belirsiz_niyet | YANLIS_DURUM | Access to the internal file sharing server should be more limited than it is now. | belirsiz beklenirken 2 kural üretildi |
| B1-008#2 | belirsiz_niyet | CEVIRILEMEDI | The rule set for staff_net has grown messy over time and should be tidied up. | Niyet 3 denemede kurala çevrilemedi. Son hata (VALIDATION_ERROR): 'smtp' bir hizmet adı; bu alanda host veya alt ağ adı kullanılmalı (hizmetler hedef_port alanına yazılır); 'mysql' bir hizmet adı; bu alanda host veya alt ağ adı kullanılmalı (hizmetler hedef_port alanına yazılır); 'dns' bir hizmet adı; bu alanda host veya alt ağ adı kullanılmalı (hizmetler hedef_port alanına yazılır); 'http' bir hizmet adı; bu alanda host veya alt ağ adı kullanılmalı (hizmetler hedef_port alanına yazılır); 'https' bir hizmet adı; bu alanda host veya alt ağ adı kullanılmalı (hizmetler hedef_port alanına yazılır); 'ssh' bir hizmet adı; bu alanda host veya alt ağ adı kullanılmalı (hizmetler hedef_port alanına yazılır); 'rdp' bir hizmet adı; bu alanda host veya alt ağ adı kullanılmalı (hizmetler hedef_port alanına yazılır) |
| B2-004#1 | bilinmeyen_ad | YANLIS_DURUM | Block cameras from reaching the website server. | belirsiz beklenirken 1 kural üretildi |
| B2-008#1 | bilinmeyen_ad | YANLIS_DURUM | Block cameras from the accounting server. | belirsiz beklenirken 1 kural üretildi |
