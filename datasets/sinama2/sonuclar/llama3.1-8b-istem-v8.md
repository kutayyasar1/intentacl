# Çeviri deneyi raporu

Bu dosya deney ekranı ya da `TranslationExperimentTest` tarafından üretilmiştir; elle düzenlenmez.

| Alan | Değer |
|---|---|
| Sağlayıcı | ollama |
| Model | llama3.1:8b |
| İstem şablonu | v8 |
| Niyet cümlesi | 120 |
| Zaman | 2026-12-21T01:43:31.769638100Z |
| Toplam süre | 1112 sn |

## Genel sonuç

**Doğruluk: %72,5** (87 / 120)

| Sonuç | Sayı | Oran |
|---|---:|---:|
| CEVIRILEMEDI | 3 | %2,5 |
| DOGRU | 87 | %72,5 |
| YANLIS_DURUM | 11 | %9,2 |
| YANLIS_KURAL | 19 | %15,8 |

## Kalıba göre doğruluk

| Kalıp | Doğru | Toplam | Oran |
|---|---:|---:|---:|
| belirsiz_niyet | 9 | 18 | %50,0 |
| bilinmeyen_ad | 9 | 9 | %100,0 |
| herkese_hizmet_engelleme | 5 | 9 | %55,6 |
| hizmet_engelleme | 16 | 18 | %88,9 |
| icmp_engelleme | 7 | 9 | %77,8 |
| iki_yonlu_engelleme | 6 | 9 | %66,7 |
| silme | 6 | 15 | %40,0 |
| tam_engelleme | 8 | 9 | %88,9 |
| tek_hizmete_izin | 21 | 24 | %87,5 |

## Deneme sayısı dağılımı

SRS FR-10: şema hatasında en fazla iki yeniden deneme.

| Deneme | Cümle | Oran |
|---|---:|---:|
| 1 | 77 | %64,2 |
| 2 | 34 | %28,3 |
| 3 | 9 | %7,5 |

## Sağlayıcı hataları

Modelin hiç yanıt veremediği cümleler (zaman aşımı, tekrar sınırı, bozuk yanıt). Niyeti yanlış anlamaktan ayrı bir bulgudur.

| Ölçü | Değer |
|---|---:|
| Sağlayıcı hatası | 0 |
| Oranı | %0,0 |

## Gecikme ve maliyet

| Ölçü | Değer |
|---|---:|
| Ortanca gecikme | 5654 ms |
| Ortalama gecikme | 9272 ms |
| Toplam token | 310862 |
| Tahmini maliyet | 0,0000 USD |

## Yanlış sonuçlar (33)

| Cümle | Kalıp | Sonuç | Niyet | Açıklama |
|---|---|---|---|---|
| H2-T1-03#3 | tam_engelleme | YANLIS_KURAL | Ana veritabanı sunucusundan misafir Wi-Fi ağına gelen tüm paketleri düşürelim. | kurallar farklı: beklenen [DENY 10.0.2.20/32->10.0.3.0/24 ANY/any], gelen [DENY 10.0.3.0/24->10.0.2.20/32 ANY/any] |
| H2-T3-04#3 | hizmet_engelleme | YANLIS_KURAL | Şirketin herkese açık web sunucusundan e-posta sunucusunun 25 numaralı TCP portuna gelen bağlantıları reddedin. | kurallar farklı: beklenen [DENY 10.0.1.10/32->10.0.1.30/32 TCP/25], gelen [DENY any->10.0.1.30/32 TCP/25] |
| H2-T3-05#1 | hizmet_engelleme | YANLIS_KURAL | Block remote desktop access from guest_net to mgmt_net. | kurallar farklı: beklenen [DENY 10.0.3.0/24->10.0.9.0/24 TCP/3389], gelen [DENY 10.0.3.0/24->10.0.9.0/24 ANY/any] |
| H2-T5-01#1 | herkese_hizmet_engelleme | YANLIS_KURAL | Nobody should be able to use RDP to get into db_server. | kurallar farklı: beklenen [DENY any->10.0.2.20/32 TCP/3389], gelen [DENY any->10.0.2.20/32 ANY/any] |
| H2-T5-01#2 | herkese_hizmet_engelleme | YANLIS_KURAL | Disable remote desktop access to the main database server from all sources. | kurallar farklı: beklenen [DENY any->10.0.2.20/32 TCP/3389], gelen [DENY any->10.0.2.20/32 ANY/any] |
| H2-T5-01#3 | herkese_hizmet_engelleme | YANLIS_KURAL | Ana veritabanı sunucusuna uzak masaüstü erişimini kaynağı ne olursa olsun engelleyin. | kurallar farklı: beklenen [DENY any->10.0.2.20/32 TCP/3389], gelen [DENY any->10.0.2.20/32 ANY/any] |
| H2-T5-03#1 | herkese_hizmet_engelleme | YANLIS_KURAL | Block MySQL to the whole DMZ for everyone. | kurallar farklı: beklenen [DENY any->10.0.1.0/24 TCP/3306], gelen [DENY any->10.0.1.0/24 ANY/any] |
| H2-T6-02#1 | icmp_engelleme | YANLIS_KURAL | Keep all ICMP from db_server off web_server. | kurallar farklı: beklenen [DENY 10.0.2.20/32->10.0.1.10/32 ICMP/any], gelen [ALLOW 10.0.2.20/32->10.0.1.10/32 ANY/any, DENY 10.0.2.20/32->10.0.1.10/32 ICMP/any] |
| H2-T6-02#3 | icmp_engelleme | YANLIS_KURAL | Şirketin herkese açık web sunucusu, ana veritabanı sunucusunun gönderdiği tüm ICMP trafiğini reddetsin. | kurallar farklı: beklenen [DENY 10.0.2.20/32->10.0.1.10/32 ICMP/any], gelen [DENY 10.0.2.20/32->any ICMP/any, DENY any->10.0.1.10/32 ICMP/any] |
| H2-T4-01#1 | iki_yonlu_engelleme | YANLIS_KURAL | Cut off all traffic both ways between guest_net and accounting. | kurallar farklı: beklenen [DENY 10.0.2.10/32->10.0.3.0/24 ANY/any, DENY 10.0.3.0/24->10.0.2.10/32 ANY/any], gelen [DENY 10.0.3.0/24->10.0.2.10/32 ANY/any] |
| H2-T4-02#1 | iki_yonlu_engelleme | YANLIS_KURAL | Can we completely isolate db_server and staff_net from each other? | kurallar farklı: beklenen [DENY 10.0.2.20/32->10.0.4.0/24 ANY/any, DENY 10.0.4.0/24->10.0.2.20/32 ANY/any], gelen [ALLOW 10.0.2.20/32->10.0.4.0/24 ANY/any, DENY 10.0.2.20/32->10.0.4.0/24 ANY/any] |
| H2-T4-02#2 | iki_yonlu_engelleme | YANLIS_KURAL | Block every protocol in both directions between the employee office network and the main database server. | kurallar farklı: beklenen [DENY 10.0.2.20/32->10.0.4.0/24 ANY/any, DENY 10.0.4.0/24->10.0.2.20/32 ANY/any], gelen [DENY 10.0.4.0/24->10.0.2.20/32 ANY/any] |
| H2-T2-03#2 | tek_hizmete_izin | YANLIS_KURAL | Limit access from the office network to the student computer lab network to remote desktop connections only. | kurallar farklı: beklenen [ALLOW 10.0.4.0/24->10.0.5.0/24 TCP/3389, DENY 10.0.4.0/24->10.0.5.0/24 ANY/any], gelen [DENY 10.0.4.0/24->10.0.5.0/24 TCP/3389] |
| H2-T2-05#2 | tek_hizmete_izin | YANLIS_KURAL | Hosts on the employee office network should accept connections to TCP port 22 from the IT management network and reject everything else from that network. | kurallar farklı: beklenen [ALLOW 10.0.9.0/24->10.0.4.0/24 TCP/22, DENY 10.0.9.0/24->10.0.4.0/24 ANY/any], gelen [ALLOW 10.0.4.0/24->10.0.9.0/24 TCP/22, DENY 10.0.4.0/24->10.0.9.0/24 ANY/any] |
| H2-T2-05#3 | tek_hizmete_izin | YANLIS_KURAL | Personelin ofis ağındaki cihazlar BT yönetim ağından 22 numaralı TCP portlarına gelen bağlantıları kabul etsin, o ağdan gelen diğer tüm trafiği reddetsin. | kurallar farklı: beklenen [ALLOW 10.0.9.0/24->10.0.4.0/24 TCP/22, DENY 10.0.9.0/24->10.0.4.0/24 ANY/any], gelen [ALLOW 10.0.4.0/24->10.0.9.0/24 TCP/22, DENY 10.0.4.0/24->10.0.9.0/24 ANY/any] |
| H2-S1-01#1 | silme | CEVIRILEMEDI | Drop the rule that lets accounting use HTTPS on file_server. | Niyet 3 denemede kurala çevrilemedi. Son hata (VALIDATION_ERROR): Silinmesi istenen kural ağdaki aktif kurallar arasında yok. Silme isteğinde aktif kurallar listesindeki kuralı aynen yaz; listede uyan kural yoksa durum "belirsiz" olmalı |
| H2-S1-01#2 | silme | YANLIS_KURAL | The temporary permission for the accounting server to connect to TCP port 443 on the internal file sharing server has expired, so please delete that rule. | kurallar farklı: beklenen [SIL[aktif 2] ALLOW 10.0.2.10/32->10.0.1.20/32 TCP/443], gelen [SIL[aktif 3] DENY 10.0.2.10/32->10.0.1.20/32 TCP/22] |
| H2-S1-01#3 | silme | YANLIS_DURUM | Muhasebe sunucusunun kurum içi dosya paylaşım sunucusundaki 443 numaralı TCP portuna bağlanmasına izin veren geçici kuralın süresi doldu, o kuralı silelim. | kural beklenirken belirsiz döndü: Kurum içi dosya paylaşım sunucusu hangi adla envanterde kayıtlı? |
| H2-S1-02#1 | silme | CEVIRILEMEDI | Can you remove the rule allowing SSH from mgmt_net to accounting? | Niyet 3 denemede kurala çevrilemedi. Son hata (VALIDATION_ERROR): Silinmesi istenen kural ağdaki aktif kurallar arasında yok. Silme isteğinde aktif kurallar listesindeki kuralı aynen yaz; listede uyan kural yoksa durum "belirsiz" olmalı |
| H2-S1-02#2 | silme | CEVIRILEMEDI | Withdraw the access rule that permits the IT management network to connect to TCP port 22 on the accounting server. | Niyet 3 denemede kurala çevrilemedi. Son hata (VALIDATION_ERROR): Silinmesi istenen kural ağdaki aktif kurallar arasında yok. Silme isteğinde aktif kurallar listesindeki kuralı aynen yaz; listede uyan kural yoksa durum "belirsiz" olmalı |
| H2-S1-02#3 | silme | YANLIS_DURUM | BT yönetim ağından muhasebe sunucusunun 22 numaralı TCP portuna bağlanılmasına izin veren kuralı kaldırın. | kural beklenirken belirsiz döndü: Aktif kurallar listesinde BT yönetim ağından muhasebe sunucusunun 22 numaralı TCP portuna bağlanılmasına izin veren kuralı bulduk mu? |
| H2-S1-04#1 | silme | YANLIS_KURAL | Get rid of the rule blocking all traffic from mail_server to db_server. | kurallar farklı: beklenen [SIL[aktif 1] DENY 10.0.1.30/32->10.0.2.20/32 ANY/any], gelen [SIL[aktif 1] DENY 10.0.1.30/32->10.0.2.20/32 ANY/any, SIL[aktif 2] DENY 10.0.2.20/32->10.0.1.30/32 ANY/any] |
| H2-S1-04#2 | silme | YANLIS_KURAL | The blanket restriction on traffic sent by the company email server to the main database server is obsolete and should be removed. | kurallar farklı: beklenen [SIL[aktif 1] DENY 10.0.1.30/32->10.0.2.20/32 ANY/any], gelen [SIL[aktif 1] DENY 10.0.1.30/32->10.0.2.20/32 ANY/any, SIL[aktif 2] DENY 10.0.2.20/32->10.0.1.30/32 ANY/any] |
| H2-S1-05#2 | silme | YANLIS_KURAL | For diagnostics, remove the rule that discards all ICMP traffic originating on the visitor Wi-Fi and destined for the SDN controller. | kurallar farklı: beklenen [SIL[aktif 2] DENY 10.0.3.0/24->10.0.0.254/32 ICMP/any], gelen [SIL[aktif 2] DENY 10.0.3.0/24->10.0.0.254/32 ICMP/any, SIL[aktif 3] DENY 10.0.3.0/24->10.0.1.10/32 ICMP/any] |
| H2-B1-01#3 | belirsiz_niyet | YANLIS_DURUM | 4821 numaralı destek kaydında kaynak olarak belirtilen ağdan db_server üzerindeki MySQL hizmetine erişimi engelleyin. | belirsiz beklenirken 1 kural üretildi |
| H2-B1-02#1 | belirsiz_niyet | YANLIS_DURUM | Stop guest_net from reaching the server Ece emailed me about. | belirsiz beklenirken 1 kural üretildi |
| H2-B1-04#2 | belirsiz_niyet | YANLIS_DURUM | Prevent the office network from accessing services on web_server that pose a security risk. | belirsiz beklenirken 1 kural üretildi |
| H2-B1-04#3 | belirsiz_niyet | YANLIS_DURUM | Ofis ağından web_server üzerindeki güvenlik riski taşıyan hizmetlere erişimi engelleyin. | belirsiz beklenirken 1 kural üretildi |
| H2-B1-05#2 | belirsiz_niyet | YANLIS_DURUM | Please update the access policy for SSH connections from staff_net to the internal file sharing server. | belirsiz beklenirken 2 kural üretildi |
| H2-B1-05#3 | belirsiz_niyet | YANLIS_DURUM | staff_net ağından kurum içi dosya paylaşım sunucusuna yapılan SSH bağlantıları için erişim politikasını günceller misiniz? | belirsiz beklenirken 2 kural üretildi |
| H2-B1-06#1 | belirsiz_niyet | YANLIS_DURUM | Block a few of the PCs on lab_net from using RDP on db_server. | belirsiz beklenirken 1 kural üretildi |
| H2-B1-06#2 | belirsiz_niyet | YANLIS_DURUM | Please deny remote desktop access to db_server for a subset of the computers on the student lab network. | belirsiz beklenirken 1 kural üretildi |
| H2-B1-06#3 | belirsiz_niyet | YANLIS_DURUM | Öğrenci laboratuvarı ağındaki bilgisayarların bir kısmının db_server sunucusuna uzak masaüstüyle bağlanmasını engelleyin. | belirsiz beklenirken 1 kural üretildi |
