# IntentACL

**Yazılım Tanımlı Ağların Niyet Tabanlı Yaklaşımla Yönetimi** — Gazi Üniversitesi Bilgisayar Mühendisliği, BM495 Bitirme Projesi (2026–2027 Güz)

Doğal dilde ifade edilen erişim niyetlerini ACL kurallarına çeviren, kuralları mevcut kurallarla deterministik olarak çakışma açısından denetleyen, ağ uzmanının onayına sunan ve onaylanan kuralları Ryu SDN denetleyicisi üzerinden ağa uygulayan web tabanlı sistem.

- **Hazırlayanlar:** İsa Emir YÜKSEL, Kutay YAŞAR
- **Danışman:** Doç. Dr. Mehmet DEMİRCİ

## Depo yapısı

| Klasör | İçerik |
|---|---|
| `backend/` | Spring Boot arka uç (Java 21 hedefli). SDD'deki yazılım birimleri `com.intentacl.*` paketlerinde. |
| `frontend/` | React + TypeScript web istemcisi (YB-01). Henüz oluşturulmadı. |
| `agent/` | Mininet test topolojisi ve doğrulama ajanı (YB-14). |
| `datasets/` | Çeviri ve çakışma test kümeleri (SRS FR-42, FR-47). |
| `docs/` | SRS, SDD ve deneme notları. |

## Durum

| Birim | Durum |
|---|---|
| Ortak kural modeli (`com.intentacl.rule`) | Tamamlandı, testli |
| YB-09 Çakışma Denetleyicisi (`com.intentacl.conflict`) | Tamamlandı, testli |
| YB-08 Şema ve Anlam Doğrulayıcı (`com.intentacl.validation`) | Tamamlandı, testli; şema: `backend/src/main/resources/schema/ara-temsil-v1.schema.json` (SDD Ek A) |
| YB-05 Ağ envanteri ve ad çözümleme (`com.intentacl.context`) | Tamamlandı, testli; LLM bağlamı henüz yok |
| Çeviri test kümesi (`datasets/`) | 100 vakanın beklenen cevapları hazır; niyet cümleleri üretilecek |
| Ryu + Mininet ortamı | Elle doğrulandı (bkz. `docs/ryu-deneme-notlari.md`) |
| Diğer birimler | Paketler oluşturuldu, gerçekleştirilmedi |

## Arka ucu çalıştırma

Gereken: JDK 21 veya üstü (geliştirmede JDK 26 kullanılıyor; kod Java 21 seviyesinde derleniyor).

```bash
cd backend
./mvnw test             # Windows: .\mvnw.cmd test
./mvnw spring-boot:run  # Windows: .\mvnw.cmd spring-boot:run
```

## Ağ ortamı (Ryu + Mininet)

Ubuntu 22.04 sanal makinesinde çalışır. Kurulum, çalıştırma sırası ve rest_firewall API davranışı: `docs/ryu-deneme-notlari.md`.

```bash
# Terminal 1
source ~/ryu-env/bin/activate
ryu-manager ryu.app.rest_firewall

# Terminal 2
sudo python3 agent/intentacl_topo.py
```

## Çakışma denetleyicisi: SDD 5.5'e göre farklar

1. **Varsayılan politika kuralı (öncelik 1) denetime katılmaz.** Ryu'da öncelik 0 kullanılamadığı için varsayılan "izin ver" kuralı öncelik 1 ile eklenir; IntentACL kuralları 2–65533 aralığındadır.
2. **Gereksizlik iyileştirmesi.** Düşük öncelikli bir kural, aynı eylemli yüksek öncelikli kuralı kapsıyorsa, yüksek öncelikli kural ancak aradaki önceliklerde onunla kesişen ve farklı eylemli başka bir kural yoksa gereksiz sayılır.
3. **Doğrudan çelişki**, SDD'deki algoritmaya uygun olarak aynı öncelikte kesişen (yalnızca birebir aynı olan değil) farklı eylemli kuralları kapsar. SRS Çizelge 2.9'daki tanım buna göre güncellenmelidir.
4. **"any" protokolü** TCP, UDP, ICMP ve diğer IP protokollerini kapsar; "tcp + udp + icmp" kuralları birlikte "any" kuralını kapsamış sayılmaz.
5. **Bilinen sınır:** Bir kuralın birden fazla kuralın birleşimiyle gölgelenmesi tespit edilmez (yalnızca kural çiftleri incelenir).

Testler: SRS Çizelge 3.1'deki 5 örnek, SRS 3.1 örneği, korunan akış, belirlenimcilik, performans (NFR-PER-01) ve her türden 100 sentetik vaka (NFR-REL-02).
