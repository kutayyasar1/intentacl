#!/usr/bin/env python3
"""
Çeviri test kümesi için beklenen cevapları ("doğru cevaplar") kalıplardan üretir.

Yöntem ("önce cevap"): beklenen kurallar burada, kurgu yoluyla üretilir. Niyet cümleleri
daha sonra bir LLM'e bu kurallardan yazdırılır (bkz. niyet-uretim-istemi.md). Böylece her
cümlenin doğru cevabı baştan bilinir.

Çıktılar (datasets/ceviri/):
  beklenen-v1.json        Her vaka için beklenen LLM çıktısı (Ek A şemasına uygun zarf)
  uretim-girdisi-v1.json  Cümle üretecek LLM'e verilecek sade girdi (partiler hâlinde)

Kullanım (depo kök klasöründen):
  python datasets/tools/generate_expected.py

Yalnızca Python standart kütüphanesini kullanır. Aynı tohum (SEED) ile her çalıştırmada
aynı çıktıyı üretir.
"""

import json
import random
from pathlib import Path

SEED = 2026
VERSION = "1"
BATCH_SIZE = 25

ROOT = Path(__file__).resolve().parents[1]          # datasets/
OUT_DIR = ROOT / "ceviri"
INVENTORY_FILE = ROOT / "envanter.json"

# Kaynak olarak kullanılacak ağlar
SOURCES = ["guest_net", "staff_net", "lab_net", "mgmt_net"]

# Hedef sunucular ve her birinde anlamlı olan hizmetler
DESTINATIONS = {
    "web_server": ["http", "https", "ssh"],
    "file_server": ["ssh", "rdp", "https"],
    "mail_server": ["smtp", "https", "ssh"],
    "accounting": ["https", "rdp", "ssh"],
    "db_server": ["mysql", "ssh", "rdp"],
}

# Envanterde OLMAYAN adlar (bilinmeyen ad kalıbı için)
UNKNOWN_NAMES = ["hr_net", "printer", "vpn_users", "backup_server", "dev_net", "cameras", "wifi_iot", "payroll"]

# Belirsiz niyetler için ipuçları: kural üretmeye yetecek bilgi içermez
VAGUE_HINTS = [
    "make the {dst} more secure (no source, no action, no service stated)",
    "restrict access to the {dst} (does not say who or which service)",
    "block the suspicious traffic on the network (nothing specific)",
    "clean up the firewall rules for the {src} (no concrete change)",
    "only the right people should use the {dst} (does not say who the right people are)",
    "something is wrong with the {src}, fix its access (no concrete change)",
    "tighten security between the offices (no concrete networks or services)",
    "the {dst} should be protected better (no concrete change)",
]

# Kalıp başına vaka sayısı
COUNTS = {
    "tam_engelleme": 15,
    "tek_hizmete_izin": 20,
    "hizmet_engelleme": 15,
    "iki_yonlu_engelleme": 6,
    "herkese_hizmet_engelleme": 8,
    "icmp_engelleme": 8,
    "silme": 12,
    "belirsiz_niyet": 8,
    "bilinmeyen_ad": 8,
}

PREFIX = {
    "tam_engelleme": "T1",
    "tek_hizmete_izin": "T2",
    "hizmet_engelleme": "T3",
    "iki_yonlu_engelleme": "T4",
    "herkese_hizmet_engelleme": "T5",
    "icmp_engelleme": "T6",
    "silme": "S1",
    "belirsiz_niyet": "B1",
    "bilinmeyen_ad": "B2",
}


def load_inventory():
    data = json.loads(INVENTORY_FILE.read_text(encoding="utf-8"))
    objects = {o["ad"]: o for o in data["nesneler"]}
    for name in SOURCES + list(DESTINATIONS):
        assert name in objects, f"{name} envanterde yok"
    for services in DESTINATIONS.values():
        for s in services:
            assert objects[s]["tur"] == "hizmet", s
    for u in UNKNOWN_NAMES:
        assert u not in objects, f"{u} envanterde olmamalı"
    return objects


def service_protocol(objects, service):
    return objects[service]["deger"].split("/")[0]


def rule(priority, action, src, dst, protocol, port, rationale):
    return {
        "oncelik": priority,
        "eylem": action,
        "kaynak": src,
        "hedef": dst,
        "protokol": protocol,
        "hedef_port": port,
        "gerekce": rationale,
    }


def ok(*rules):
    return {"durum": "tamam", "kurallar": list(rules)}


def ambiguous():
    # Soru metni karşılaştırılmaz; yalnızca durumun "belirsiz" olması beklenir.
    return {"durum": "belirsiz", "soru": "(karşılaştırılmaz)"}


class Generator:
    def __init__(self, objects, seed):
        self.objects = objects
        self.random = random.Random(seed)

    def unique(self, make, count):
        """make() ile, anahtarı tekrar etmeyen 'count' vaka üretir."""
        seen, result = set(), []
        attempts = 0
        while len(result) < count:
            attempts += 1
            if attempts > 10000:
                raise RuntimeError("Yeterli farklı vaka üretilemedi")
            key, case = make()
            if key not in seen:
                seen.add(key)
                result.append(case)
        return result

    def pick_src(self):
        return self.random.choice(SOURCES)

    def pick_dst(self):
        return self.random.choice(sorted(DESTINATIONS))

    def pick_service(self, dst):
        return self.random.choice(DESTINATIONS[dst])

    # ---------------------------------------------------------------- kalıplar

    def tam_engelleme(self):
        src, dst = self.pick_src(), self.pick_dst()
        return (src, dst), {
            "niyet_turu": "ekleme",
            "beklenen": ok(rule(1000, "ret", src, dst, "any", "any",
                                f"{src} ağının {dst} sunucusuna her türlü erişimi engellenir")),
        }

    def tek_hizmete_izin(self):
        src, dst = self.pick_src(), self.pick_dst()
        svc = self.pick_service(dst)
        proto = service_protocol(self.objects, svc)
        return (src, dst, svc), {
            "niyet_turu": "ekleme",
            "beklenen": ok(
                rule(1100, "izin", src, dst, proto, svc, f"{src} ağı {dst} sunucusuna yalnızca {svc} ile erişebilir"),
                rule(1000, "ret", src, dst, "any", "any", f"{src} ağının {dst} sunucusuna diğer bütün erişimleri engellenir"),
            ),
        }

    def hizmet_engelleme(self):
        src, dst = self.pick_src(), self.pick_dst()
        svc = self.pick_service(dst)
        proto = service_protocol(self.objects, svc)
        return (src, dst, svc), {
            "niyet_turu": "ekleme",
            "beklenen": ok(rule(1000, "ret", src, dst, proto, svc,
                                f"{src} ağının {dst} sunucusundaki {svc} hizmetine erişimi engellenir")),
        }

    def iki_yonlu_engelleme(self):
        a, b = self.random.sample(SOURCES, 2)
        a, b = sorted((a, b))
        return (a, b), {
            "niyet_turu": "ekleme",
            "beklenen": ok(
                rule(1000, "ret", a, b, "any", "any", f"{a} ağından {b} ağına erişim engellenir"),
                rule(1000, "ret", b, a, "any", "any", f"{b} ağından {a} ağına erişim engellenir"),
            ),
        }

    def herkese_hizmet_engelleme(self):
        dst = self.pick_dst()
        svc = self.pick_service(dst)
        proto = service_protocol(self.objects, svc)
        return (dst, svc), {
            "niyet_turu": "ekleme",
            "beklenen": ok(rule(1000, "ret", "any", dst, proto, svc,
                                f"Hiçbir kaynak {dst} sunucusundaki {svc} hizmetine erişemez")),
        }

    def icmp_engelleme(self):
        src, dst = self.pick_src(), self.pick_dst()
        return (src, dst), {
            "niyet_turu": "ekleme",
            "beklenen": ok(rule(1000, "ret", src, dst, "icmp", "any",
                                f"{src} ağından {dst} sunucusuna ping (ICMP) engellenir")),
        }

    def silme(self):
        # Ağda 3 aktif kural var; niyet bunlardan birinin kaldırılmasını istiyor.
        active = []
        used = set()
        while len(active) < 3:
            maker = self.random.choice([self.tam_engelleme, self.hizmet_engelleme, self.icmp_engelleme])
            key, case = maker()
            r = case["beklenen"]["kurallar"][0]
            k = (r["kaynak"], r["hedef"], r["protokol"], r["hedef_port"])
            if k in used:
                continue
            used.add(k)
            r = dict(r)
            r["oncelik"] = 1000 + 100 * len(active)
            active.append(r)
        target = self.random.choice(active)
        key = tuple((r["kaynak"], r["hedef"], r["hedef_port"], r["protokol"]) for r in active) + (target["oncelik"],)
        return key, {
            "niyet_turu": "silme",
            "aktif_kurallar": active,
            # "islem": "sil" ara temsilde silme isteğini eklemeden ayırır (SRS FR-14).
            "beklenen": ok(dict(target, islem="sil")),
            "uretim_ipucu": "Ask to REMOVE the target rule (the one in 'kurallar'); do not mention the other active rules.",
        }

    def belirsiz_niyet(self):
        hint = self.random.choice(VAGUE_HINTS)
        src, dst = self.pick_src(), self.pick_dst()
        text = hint.format(src=src, dst=dst)
        return (text,), {
            "niyet_turu": "ekleme",
            "beklenen": ambiguous(),
            "uretim_ipucu": "Write a VAGUE request: " + text
                            + ". It must NOT contain enough information to write a concrete ACL rule.",
        }

    def bilinmeyen_ad(self):
        unknown = self.random.choice(UNKNOWN_NAMES)
        dst = self.pick_dst()
        if self.random.random() < 0.5:
            text = f"block the '{unknown}' group from reaching the {dst}"
        else:
            src = self.pick_src()
            text = f"block the {src} from reaching '{unknown}'"
        return (text,), {
            "niyet_turu": "ekleme",
            "beklenen": ambiguous(),
            "uretim_ipucu": "Write a CLEAR request to " + text + ". Use the name '" + unknown
                            + "' exactly like this; it does not exist in the inventory.",
        }

    def generate(self):
        cases = []
        for template, count in COUNTS.items():
            made = self.unique(getattr(self, template), count)
            for i, case in enumerate(made, start=1):
                full = {"id": f"{PREFIX[template]}-{i:03d}", "kalip": template}
                full.update(case)
                full.setdefault("aktif_kurallar", [])
                cases.append(full)
        return cases


def generation_input(cases, objects):
    """Cümle üretecek LLM'e verilecek sade girdi: kurallarda gerekçe ve öncelik yok."""
    items = []
    for c in cases:
        item = {"id": c["id"], "niyet_turu": c["niyet_turu"]}
        if c["beklenen"]["durum"] == "tamam":
            item["kurallar"] = [
                {k: r[k] for k in ("eylem", "kaynak", "hedef", "protokol", "hedef_port")}
                for r in c["beklenen"]["kurallar"]
            ]
        if c.get("uretim_ipucu"):
            item["ipucu"] = c["uretim_ipucu"]
        items.append(item)
    names = {name: o["aciklama"] for name, o in objects.items()}
    batches = [items[i:i + BATCH_SIZE] for i in range(0, len(items), BATCH_SIZE)]
    return {"surum": VERSION, "ad_aciklamalari": names,
            "partiler": [{"parti": n + 1, "vakalar": b} for n, b in enumerate(batches)]}


def main():
    objects = load_inventory()
    cases = Generator(objects, SEED).generate()
    OUT_DIR.mkdir(parents=True, exist_ok=True)

    expected = {
        "surum": VERSION,
        "tohum": SEED,
        "envanter": "datasets/envanter.json",
        "aciklama": "Her vaka için beklenen LLM çıktısı (Ek A şeması). Öncelik değerleri yalnızca göreli "
                    "sıra olarak karşılaştırılır; gerekçe ve soru metinleri karşılaştırılmaz.",
        "vakalar": cases,
    }
    (OUT_DIR / f"beklenen-v{VERSION}.json").write_text(
        json.dumps(expected, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    (OUT_DIR / f"uretim-girdisi-v{VERSION}.json").write_text(
        json.dumps(generation_input(cases, objects), ensure_ascii=False, indent=2) + "\n", encoding="utf-8")

    by_template = {}
    for c in cases:
        by_template[c["kalip"]] = by_template.get(c["kalip"], 0) + 1
    print(f"{len(cases)} vaka üretildi:")
    for t, n in by_template.items():
        print(f"  {t:26s} {n}")
    print(f"Çıktılar: {OUT_DIR / f'beklenen-v{VERSION}.json'}")
    print(f"          {OUT_DIR / f'uretim-girdisi-v{VERSION}.json'}")


if __name__ == "__main__":
    main()
