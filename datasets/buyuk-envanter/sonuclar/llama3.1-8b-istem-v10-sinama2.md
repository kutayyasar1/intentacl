# Çeviri deneyi raporu

Bu dosya deney ekranı ya da `TranslationExperimentTest` tarafından üretilmiştir; elle düzenlenmez.

| Alan | Değer |
|---|---|
| Sağlayıcı | ollama |
| Model | llama3.1:8b |
| İstem şablonu | v10 |
| Niyet cümlesi | 120 |
| Zaman | 2026-12-21T03:59:50.863108300Z |
| Toplam süre | 554 sn |

## Genel sonuç

**Doğruluk: %72,5** (87 / 120)

| Sonuç | Sayı | Oran |
|---|---:|---:|
| CEVIRILEMEDI | 1 | %0,8 |
| DOGRU | 87 | %72,5 |
| YANLIS_DURUM | 9 | %7,5 |
| YANLIS_KURAL | 23 | %19,2 |

## Kalıba göre doğruluk

| Kalıp | Doğru | Toplam | Oran |
|---|---:|---:|---:|
| belirsiz_niyet | 11 | 18 | %61,1 |
| bilinmeyen_ad | 9 | 9 | %100,0 |
| herkese_hizmet_engelleme | 6 | 9 | %66,7 |
| hizmet_engelleme | 14 | 18 | %77,8 |
| icmp_engelleme | 5 | 9 | %55,6 |
| iki_yonlu_engelleme | 3 | 9 | %33,3 |
| silme | 15 | 15 | %100,0 |
| tam_engelleme | 8 | 9 | %88,9 |
| tek_hizmete_izin | 16 | 24 | %66,7 |

## Deneme sayısı dağılımı

SRS FR-10: şema hatasında en fazla iki yeniden deneme.

| Deneme | Cümle | Oran |
|---|---:|---:|
| 1 | 70 | %58,3 |
| 2 | 36 | %30,0 |
| 3 | 14 | %11,7 |

## Sağlayıcı hataları

Modelin hiç yanıt veremediği cümleler (zaman aşımı, tekrar sınırı, bozuk yanıt). Niyeti yanlış anlamaktan ayrı bir bulgudur.

| Ölçü | Değer |
|---|---:|
| Sağlayıcı hatası | 0 |
| Oranı | %0,0 |

## Gecikme ve maliyet

| Ölçü | Değer |
|---|---:|
| Ortanca gecikme | 3119 ms |
| Ortalama gecikme | 4618 ms |
| Toplam token | 493030 |
| Tahmini maliyet | 0,0000 USD |

## Yanlış sonuçlar (33)

| Cümle | Kalıp | Sonuç | Niyet | Açıklama |
|---|---|---|---|---|
| H2-T1-03#3 | tam_engelleme | YANLIS_KURAL | Ana veritabanı sunucusundan misafir Wi-Fi ağına gelen tüm paketleri düşürelim. | kurallar farklı: beklenen [DENY 10.0.2.20/32->10.0.3.0/24 ANY/any], gelen [DENY any->10.0.3.0/24 ANY/any] |
| H2-T3-03#1 | hizmet_engelleme | YANLIS_KURAL | No plain HTTP from staff_net to the file server, please. | kurallar farklı: beklenen [DENY 10.0.4.0/24->10.0.1.20/32 TCP/80], gelen [DENY 10.0.4.0/24->10.0.1.20/32 ANY/any] |
| H2-T3-04#3 | hizmet_engelleme | YANLIS_KURAL | Şirketin herkese açık web sunucusundan e-posta sunucusunun 25 numaralı TCP portuna gelen bağlantıları reddedin. | kurallar farklı: beklenen [DENY 10.0.1.10/32->10.0.1.30/32 TCP/25], gelen [DENY any->10.0.1.30/32 TCP/25] |
| H2-T3-05#1 | hizmet_engelleme | YANLIS_KURAL | Block remote desktop access from guest_net to mgmt_net. | kurallar farklı: beklenen [DENY 10.0.3.0/24->10.0.9.0/24 TCP/3389], gelen [DENY 10.0.3.0/24->10.0.9.0/24 ANY/any] |
| H2-T3-05#3 | hizmet_engelleme | YANLIS_KURAL | BT yönetim ağındaki her cihazın 3389 numaralı TCP portuna misafir Wi-Fi ağından gelen bağlantıları engelleyin. | kurallar farklı: beklenen [DENY 10.0.3.0/24->10.0.9.0/24 TCP/3389], gelen [DENY 10.0.3.0/24->any TCP/3389] |
| H2-T5-01#2 | herkese_hizmet_engelleme | YANLIS_KURAL | Disable remote desktop access to the main database server from all sources. | kurallar farklı: beklenen [DENY any->10.0.2.20/32 TCP/3389], gelen [DENY any->10.0.2.20/32 ANY/any] |
| H2-T5-01#3 | herkese_hizmet_engelleme | YANLIS_KURAL | Ana veritabanı sunucusuna uzak masaüstü erişimini kaynağı ne olursa olsun engelleyin. | kurallar farklı: beklenen [DENY any->10.0.2.20/32 TCP/3389], gelen [DENY any->10.0.2.20/32 ANY/any] |
| H2-T5-03#1 | herkese_hizmet_engelleme | YANLIS_KURAL | Block MySQL to the whole DMZ for everyone. | kurallar farklı: beklenen [DENY any->10.0.1.0/24 TCP/3306], gelen [DENY any->10.0.1.0/24 ANY/any] |
| H2-T6-01#3 | icmp_engelleme | YANLIS_DURUM | Misafir Wi-Fi ağından sunucu alt ağındaki herhangi bir cihaza gönderilen tüm ICMP paketlerini düşürün. | kural beklenirken belirsiz döndü: Hangi sunucuya ICMP paketlerini düşürmek istiyorsunuz? |
| H2-T6-02#1 | icmp_engelleme | YANLIS_KURAL | Keep all ICMP from db_server off web_server. | kurallar farklı: beklenen [DENY 10.0.2.20/32->10.0.1.10/32 ICMP/any], gelen [DENY any->10.0.1.10/32 ICMP/any] |
| H2-T6-02#3 | icmp_engelleme | YANLIS_KURAL | Şirketin herkese açık web sunucusu, ana veritabanı sunucusunun gönderdiği tüm ICMP trafiğini reddetsin. | kurallar farklı: beklenen [DENY 10.0.2.20/32->10.0.1.10/32 ICMP/any], gelen [DENY any->10.0.1.10/32 ANY/any, DENY any->10.0.2.20/32 ICMP/any] |
| H2-T6-03#3 | icmp_engelleme | YANLIS_DURUM | Kurum içi dosya paylaşım sunucusuna BT yönetim ağından gelen tüm ICMP trafiğini engeller misiniz? | kural beklenirken belirsiz döndü: Kurum içi dosya paylaşım sunucusu hangisi? |
| H2-T4-01#1 | iki_yonlu_engelleme | YANLIS_KURAL | Cut off all traffic both ways between guest_net and accounting. | kurallar farklı: beklenen [DENY 10.0.2.10/32->10.0.3.0/24 ANY/any, DENY 10.0.3.0/24->10.0.2.10/32 ANY/any], gelen [DENY 10.0.3.0/24->10.0.2.10/32 ANY/any] |
| H2-T4-01#2 | iki_yonlu_engelleme | YANLIS_KURAL | The accounting server must neither send traffic to the visitor Wi-Fi network nor receive any traffic from it. | kurallar farklı: beklenen [DENY 10.0.2.10/32->10.0.3.0/24 ANY/any, DENY 10.0.3.0/24->10.0.2.10/32 ANY/any], gelen [DENY 10.0.2.10/32->10.0.3.0/24 ANY/any] |
| H2-T4-02#1 | iki_yonlu_engelleme | YANLIS_KURAL | Can we completely isolate db_server and staff_net from each other? | kurallar farklı: beklenen [DENY 10.0.2.20/32->10.0.4.0/24 ANY/any, DENY 10.0.4.0/24->10.0.2.20/32 ANY/any], gelen [ALLOW 10.0.4.0/24->10.0.2.20/32 ANY/any, DENY any->10.0.2.20/32 ANY/any] |
| H2-T4-02#2 | iki_yonlu_engelleme | YANLIS_KURAL | Block every protocol in both directions between the employee office network and the main database server. | kurallar farklı: beklenen [DENY 10.0.2.20/32->10.0.4.0/24 ANY/any, DENY 10.0.4.0/24->10.0.2.20/32 ANY/any], gelen [DENY 10.0.4.0/24->10.0.2.20/32 ANY/any] |
| H2-T4-02#3 | iki_yonlu_engelleme | CEVIRILEMEDI | Personelin ofis ağıyla ana veritabanı sunucusu arasındaki trafiği tüm protokoller için iki yönde de engelleyelim. | Niyet 3 denemede kurala çevrilemedi. Son hata (VALIDATION_ERROR): kurallar[0] ile aynı eylemde (ret) ve biri diğerinin bütün trafiğini kapsıyor; ikisinden biri gereksiz. Yalnızca isteğin (varsa uzman gerekçesinin) istediği kuralı bırak, istenmeyen kuralı çıkar |
| H2-T4-03#1 | iki_yonlu_engelleme | YANLIS_KURAL | Don't let mail_server and file_server talk to each other at all. | kurallar farklı: beklenen [DENY 10.0.1.20/32->10.0.1.30/32 ANY/any, DENY 10.0.1.30/32->10.0.1.20/32 ANY/any], gelen [DENY 10.0.1.30/32->10.0.1.20/32 ANY/any] |
| H2-T2-01#2 | tek_hizmete_izin | YANLIS_KURAL | For traffic from the accounting server to the main database server, allow connections to TCP destination port 3306 and deny everything else. | kurallar farklı: beklenen [ALLOW 10.0.2.10/32->10.0.2.20/32 TCP/3306, DENY 10.0.2.10/32->10.0.2.20/32 ANY/any], gelen [ALLOW 10.0.2.10/32->10.0.2.20/32 TCP/3306] |
| H2-T2-02#2 | tek_hizmete_izin | YANLIS_KURAL | The main database server may access the company email server solely through its SMTP service. | kurallar farklı: beklenen [ALLOW 10.0.2.20/32->10.0.1.30/32 TCP/25, DENY 10.0.2.20/32->10.0.1.30/32 ANY/any], gelen [ALLOW 10.0.2.20/32->10.0.1.30/32 TCP/25] |
| H2-T2-03#1 | tek_hizmete_izin | YANLIS_KURAL | Give staff_net RDP access to lab_net and nothing more on that network. | kurallar farklı: beklenen [ALLOW 10.0.4.0/24->10.0.5.0/24 TCP/3389, DENY 10.0.4.0/24->10.0.5.0/24 ANY/any], gelen [DENY 10.0.4.0/24->10.0.5.0/24 ANY/any] |
| H2-T2-03#2 | tek_hizmete_izin | YANLIS_KURAL | Limit access from the office network to the student computer lab network to remote desktop connections only. | kurallar farklı: beklenen [ALLOW 10.0.4.0/24->10.0.5.0/24 TCP/3389, DENY 10.0.4.0/24->10.0.5.0/24 ANY/any], gelen [DENY 10.0.4.0/24->10.0.5.0/24 TCP/3389] |
| H2-T2-05#1 | tek_hizmete_izin | YANLIS_KURAL | Keep it SSH only from mgmt_net into staff_net. | kurallar farklı: beklenen [ALLOW 10.0.9.0/24->10.0.4.0/24 TCP/22, DENY 10.0.9.0/24->10.0.4.0/24 ANY/any], gelen [ALLOW 10.0.9.0/24->10.0.4.0/24 TCP/22] |
| H2-T2-05#2 | tek_hizmete_izin | YANLIS_KURAL | Hosts on the employee office network should accept connections to TCP port 22 from the IT management network and reject everything else from that network. | kurallar farklı: beklenen [ALLOW 10.0.9.0/24->10.0.4.0/24 TCP/22, DENY 10.0.9.0/24->10.0.4.0/24 ANY/any], gelen [ALLOW 10.0.4.0/24->10.0.9.0/24 TCP/22, DENY 10.0.4.0/24->10.0.9.0/24 ANY/any] |
| H2-T2-05#3 | tek_hizmete_izin | YANLIS_KURAL | Personelin ofis ağındaki cihazlar BT yönetim ağından 22 numaralı TCP portlarına gelen bağlantıları kabul etsin, o ağdan gelen diğer tüm trafiği reddetsin. | kurallar farklı: beklenen [ALLOW 10.0.9.0/24->10.0.4.0/24 TCP/22, DENY 10.0.9.0/24->10.0.4.0/24 ANY/any], gelen [ALLOW 10.0.4.0/24->10.0.9.0/24 TCP/22, DENY 10.0.4.0/24->10.0.9.0/24 ANY/any] |
| H2-T2-07#1 | tek_hizmete_izin | YANLIS_KURAL | Let file_server reach web_server over plain HTTP only. | kurallar farklı: beklenen [ALLOW 10.0.1.20/32->10.0.1.10/32 TCP/80, DENY 10.0.1.20/32->10.0.1.10/32 ANY/any], gelen [ALLOW 10.0.1.20/32->10.0.1.10/32 TCP/80] |
| H2-B1-04#1 | belirsiz_niyet | YANLIS_DURUM | Shut off the risky services on web_server for staff_net. | belirsiz beklenirken 1 kural üretildi |
| H2-B1-04#2 | belirsiz_niyet | YANLIS_DURUM | Prevent the office network from accessing services on web_server that pose a security risk. | belirsiz beklenirken 1 kural üretildi |
| H2-B1-04#3 | belirsiz_niyet | YANLIS_DURUM | Ofis ağından web_server üzerindeki güvenlik riski taşıyan hizmetlere erişimi engelleyin. | belirsiz beklenirken 1 kural üretildi |
| H2-B1-05#2 | belirsiz_niyet | YANLIS_DURUM | Please update the access policy for SSH connections from staff_net to the internal file sharing server. | belirsiz beklenirken 2 kural üretildi |
| H2-B1-05#3 | belirsiz_niyet | YANLIS_DURUM | staff_net ağından kurum içi dosya paylaşım sunucusuna yapılan SSH bağlantıları için erişim politikasını günceller misiniz? | belirsiz beklenirken 1 kural üretildi |
| H2-B1-06#1 | belirsiz_niyet | YANLIS_DURUM | Block a few of the PCs on lab_net from using RDP on db_server. | belirsiz beklenirken 1 kural üretildi |
| H2-B1-06#3 | belirsiz_niyet | YANLIS_DURUM | Öğrenci laboratuvarı ağındaki bilgisayarların bir kısmının db_server sunucusuna uzak masaüstüyle bağlanmasını engelleyin. | belirsiz beklenirken 1 kural üretildi |
