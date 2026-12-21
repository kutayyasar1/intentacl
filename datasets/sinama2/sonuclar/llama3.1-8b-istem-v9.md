# Çeviri deneyi raporu

Bu dosya deney ekranı ya da `TranslationExperimentTest` tarafından üretilmiştir; elle düzenlenmez.

| Alan | Değer |
|---|---|
| Sağlayıcı | ollama |
| Model | llama3.1:8b |
| İstem şablonu | v9 |
| Niyet cümlesi | 120 |
| Zaman | 2026-12-21T01:03:18.229793300Z |
| Toplam süre | 1057 sn |

## Genel sonuç

**Doğruluk: %76,7** (92 / 120)

| Sonuç | Sayı | Oran |
|---|---:|---:|
| CEVIRILEMEDI | 2 | %1,7 |
| DOGRU | 92 | %76,7 |
| YANLIS_DURUM | 9 | %7,5 |
| YANLIS_KURAL | 17 | %14,2 |

## Kalıba göre doğruluk

| Kalıp | Doğru | Toplam | Oran |
|---|---:|---:|---:|
| belirsiz_niyet | 10 | 18 | %55,6 |
| bilinmeyen_ad | 9 | 9 | %100,0 |
| herkese_hizmet_engelleme | 7 | 9 | %77,8 |
| hizmet_engelleme | 17 | 18 | %94,4 |
| icmp_engelleme | 7 | 9 | %77,8 |
| iki_yonlu_engelleme | 6 | 9 | %66,7 |
| silme | 6 | 15 | %40,0 |
| tam_engelleme | 8 | 9 | %88,9 |
| tek_hizmete_izin | 22 | 24 | %91,7 |

## Deneme sayısı dağılımı

SRS FR-10: şema hatasında en fazla iki yeniden deneme.

| Deneme | Cümle | Oran |
|---|---:|---:|
| 1 | 80 | %66,7 |
| 2 | 34 | %28,3 |
| 3 | 6 | %5,0 |

## Sağlayıcı hataları

Modelin hiç yanıt veremediği cümleler (zaman aşımı, tekrar sınırı, bozuk yanıt). Niyeti yanlış anlamaktan ayrı bir bulgudur.

| Ölçü | Değer |
|---|---:|
| Sağlayıcı hatası | 0 |
| Oranı | %0,0 |

## Gecikme ve maliyet

| Ölçü | Değer |
|---|---:|
| Ortanca gecikme | 5601 ms |
| Ortalama gecikme | 8806 ms |
| Toplam token | 340193 |
| Tahmini maliyet | 0,0000 USD |

## Yanlış sonuçlar (28)

| Cümle | Kalıp | Sonuç | Niyet | Açıklama |
|---|---|---|---|---|
| H2-T1-03#3 | tam_engelleme | YANLIS_KURAL | Ana veritabanı sunucusundan misafir Wi-Fi ağına gelen tüm paketleri düşürelim. | kurallar farklı: beklenen [DENY 10.0.2.20/32->10.0.3.0/24 ANY/any], gelen [DENY 10.0.3.0/24->10.0.2.20/32 ANY/any] |
| H2-T3-04#3 | hizmet_engelleme | YANLIS_KURAL | Şirketin herkese açık web sunucusundan e-posta sunucusunun 25 numaralı TCP portuna gelen bağlantıları reddedin. | kurallar farklı: beklenen [DENY 10.0.1.10/32->10.0.1.30/32 TCP/25], gelen [DENY any->10.0.1.30/32 TCP/25] |
| H2-T5-01#2 | herkese_hizmet_engelleme | YANLIS_KURAL | Disable remote desktop access to the main database server from all sources. | kurallar farklı: beklenen [DENY any->10.0.2.20/32 TCP/3389], gelen [DENY any->10.0.2.20/32 ANY/any] |
| H2-T5-03#1 | herkese_hizmet_engelleme | YANLIS_KURAL | Block MySQL to the whole DMZ for everyone. | kurallar farklı: beklenen [DENY any->10.0.1.0/24 TCP/3306], gelen [DENY any->10.0.1.0/24 ANY/any] |
| H2-T6-02#1 | icmp_engelleme | YANLIS_KURAL | Keep all ICMP from db_server off web_server. | kurallar farklı: beklenen [DENY 10.0.2.20/32->10.0.1.10/32 ICMP/any], gelen [DENY any->10.0.1.10/32 ICMP/any] |
| H2-T6-02#3 | icmp_engelleme | YANLIS_KURAL | Şirketin herkese açık web sunucusu, ana veritabanı sunucusunun gönderdiği tüm ICMP trafiğini reddetsin. | kurallar farklı: beklenen [DENY 10.0.2.20/32->10.0.1.10/32 ICMP/any], gelen [DENY 10.0.2.20/32->any ICMP/any, DENY any->10.0.1.10/32 ICMP/any] |
| H2-T4-01#3 | iki_yonlu_engelleme | YANLIS_KURAL | Muhasebe sunucusu misafir Wi-Fi ağına hiçbir trafik gönderemesin ve bu ağdan hiçbir trafik alamasın. | kurallar farklı: beklenen [DENY 10.0.2.10/32->10.0.3.0/24 ANY/any, DENY 10.0.3.0/24->10.0.2.10/32 ANY/any], gelen [DENY 10.0.3.0/24->10.0.2.10/32 ANY/any] |
| H2-T4-02#2 | iki_yonlu_engelleme | YANLIS_KURAL | Block every protocol in both directions between the employee office network and the main database server. | kurallar farklı: beklenen [DENY 10.0.2.20/32->10.0.4.0/24 ANY/any, DENY 10.0.4.0/24->10.0.2.20/32 ANY/any], gelen [DENY 10.0.4.0/24->10.0.2.20/32 ANY/any] |
| H2-T4-02#3 | iki_yonlu_engelleme | YANLIS_KURAL | Personelin ofis ağıyla ana veritabanı sunucusu arasındaki trafiği tüm protokoller için iki yönde de engelleyelim. | kurallar farklı: beklenen [DENY 10.0.2.20/32->10.0.4.0/24 ANY/any, DENY 10.0.4.0/24->10.0.2.20/32 ANY/any], gelen [DENY 10.0.4.0/24->10.0.2.20/32 ANY/any] |
| H2-T2-05#2 | tek_hizmete_izin | YANLIS_KURAL | Hosts on the employee office network should accept connections to TCP port 22 from the IT management network and reject everything else from that network. | kurallar farklı: beklenen [ALLOW 10.0.9.0/24->10.0.4.0/24 TCP/22, DENY 10.0.9.0/24->10.0.4.0/24 ANY/any], gelen [ALLOW 10.0.4.0/24->10.0.9.0/24 TCP/22, DENY 10.0.4.0/24->10.0.9.0/24 ANY/any] |
| H2-T2-05#3 | tek_hizmete_izin | YANLIS_KURAL | Personelin ofis ağındaki cihazlar BT yönetim ağından 22 numaralı TCP portlarına gelen bağlantıları kabul etsin, o ağdan gelen diğer tüm trafiği reddetsin. | kurallar farklı: beklenen [ALLOW 10.0.9.0/24->10.0.4.0/24 TCP/22, DENY 10.0.9.0/24->10.0.4.0/24 ANY/any], gelen [ALLOW 10.0.4.0/24->10.0.9.0/24 TCP/22, DENY 10.0.4.0/24->10.0.9.0/24 ANY/any] |
| H2-S1-01#1 | silme | YANLIS_KURAL | Drop the rule that lets accounting use HTTPS on file_server. | kurallar farklı: beklenen [SIL[aktif 2] ALLOW 10.0.2.10/32->10.0.1.20/32 TCP/443], gelen [SIL[aktif 3] DENY 10.0.2.10/32->10.0.1.20/32 TCP/22] |
| H2-S1-01#2 | silme | YANLIS_KURAL | The temporary permission for the accounting server to connect to TCP port 443 on the internal file sharing server has expired, so please delete that rule. | kurallar farklı: beklenen [SIL[aktif 2] ALLOW 10.0.2.10/32->10.0.1.20/32 TCP/443], gelen [SIL[aktif 3] DENY 10.0.2.10/32->10.0.1.20/32 TCP/22] |
| H2-S1-01#3 | silme | YANLIS_KURAL | Muhasebe sunucusunun kurum içi dosya paylaşım sunucusundaki 443 numaralı TCP portuna bağlanmasına izin veren geçici kuralın süresi doldu, o kuralı silelim. | kurallar farklı: beklenen [SIL[aktif 2] ALLOW 10.0.2.10/32->10.0.1.20/32 TCP/443], gelen [SIL[aktif 3] DENY 10.0.2.10/32->10.0.1.20/32 TCP/22] |
| H2-S1-02#1 | silme | CEVIRILEMEDI | Can you remove the rule allowing SSH from mgmt_net to accounting? | Niyet 3 denemede kurala çevrilemedi. Son hata (VALIDATION_ERROR): Silinmesi istenen kural ağdaki aktif kurallar arasında yok. Silme isteğinde aktif kurallar listesindeki kuralı aynen yaz; listede uyan kural yoksa durum "belirsiz" olmalı |
| H2-S1-02#2 | silme | CEVIRILEMEDI | Withdraw the access rule that permits the IT management network to connect to TCP port 22 on the accounting server. | Niyet 3 denemede kurala çevrilemedi. Son hata (VALIDATION_ERROR): Silinmesi istenen kural ağdaki aktif kurallar arasında yok. Silme isteğinde aktif kurallar listesindeki kuralı aynen yaz; listede uyan kural yoksa durum "belirsiz" olmalı |
| H2-S1-02#3 | silme | YANLIS_DURUM | BT yönetim ağından muhasebe sunucusunun 22 numaralı TCP portuna bağlanılmasına izin veren kuralı kaldırın. | kural beklenirken belirsiz döndü: Açık kurallar listesinde BT yönetim ağından muhasebe sunucusunun 22 numaralı TCP portuna bağlanılmasına izin veren kuralı bulamadım. Hangi kuralı kaldırmak istiyorsunuz? |
| H2-S1-04#1 | silme | YANLIS_KURAL | Get rid of the rule blocking all traffic from mail_server to db_server. | kurallar farklı: beklenen [SIL[aktif 1] DENY 10.0.1.30/32->10.0.2.20/32 ANY/any], gelen [SIL[aktif 1] DENY 10.0.1.30/32->10.0.2.20/32 ANY/any, SIL[aktif 2] DENY 10.0.2.20/32->10.0.1.30/32 ANY/any] |
| H2-S1-04#2 | silme | YANLIS_KURAL | The blanket restriction on traffic sent by the company email server to the main database server is obsolete and should be removed. | kurallar farklı: beklenen [SIL[aktif 1] DENY 10.0.1.30/32->10.0.2.20/32 ANY/any], gelen [SIL[aktif 1] DENY 10.0.1.30/32->10.0.2.20/32 ANY/any, SIL[aktif 2] DENY 10.0.2.20/32->10.0.1.30/32 ANY/any] |
| H2-S1-05#2 | silme | YANLIS_KURAL | For diagnostics, remove the rule that discards all ICMP traffic originating on the visitor Wi-Fi and destined for the SDN controller. | kurallar farklı: beklenen [SIL[aktif 2] DENY 10.0.3.0/24->10.0.0.254/32 ICMP/any], gelen [DENY 10.0.3.0/24->10.0.0.254/32 ICMP/any, DENY 10.0.3.0/24->10.0.0.254/32 TCP/443, DENY 10.0.3.0/24->10.0.1.10/32 ICMP/any] |
| H2-B1-01#2 | belirsiz_niyet | YANLIS_DURUM | Deny connections to the MySQL service on db_server from the network identified as the source in support ticket 4821. | belirsiz beklenirken 1 kural üretildi |
| H2-B1-04#2 | belirsiz_niyet | YANLIS_DURUM | Prevent the office network from accessing services on web_server that pose a security risk. | belirsiz beklenirken 1 kural üretildi |
| H2-B1-04#3 | belirsiz_niyet | YANLIS_DURUM | Ofis ağından web_server üzerindeki güvenlik riski taşıyan hizmetlere erişimi engelleyin. | belirsiz beklenirken 2 kural üretildi |
| H2-B1-05#2 | belirsiz_niyet | YANLIS_DURUM | Please update the access policy for SSH connections from staff_net to the internal file sharing server. | belirsiz beklenirken 2 kural üretildi |
| H2-B1-05#3 | belirsiz_niyet | YANLIS_DURUM | staff_net ağından kurum içi dosya paylaşım sunucusuna yapılan SSH bağlantıları için erişim politikasını günceller misiniz? | belirsiz beklenirken 2 kural üretildi |
| H2-B1-06#1 | belirsiz_niyet | YANLIS_DURUM | Block a few of the PCs on lab_net from using RDP on db_server. | belirsiz beklenirken 1 kural üretildi |
| H2-B1-06#2 | belirsiz_niyet | YANLIS_DURUM | Please deny remote desktop access to db_server for a subset of the computers on the student lab network. | belirsiz beklenirken 1 kural üretildi |
| H2-B1-06#3 | belirsiz_niyet | YANLIS_DURUM | Öğrenci laboratuvarı ağındaki bilgisayarların bir kısmının db_server sunucusuna uzak masaüstüyle bağlanmasını engelleyin. | belirsiz beklenirken 1 kural üretildi |
