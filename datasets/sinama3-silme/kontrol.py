"""Üçüncü sınama kümesini model çalıştırmadan denetler. --incele ile dökümü yazdırır."""

import argparse
from collections import Counter
from ipaddress import ip_network
from itertools import combinations
import json
from pathlib import Path
import sys


ROOT = Path(__file__).resolve().parent
EXPECTED = Path("ceviri/beklenen-v1.json")
BATCH = Path("ceviri/uretilen/parti-01.json")
COUNTS = {"silme_tek": 10, "silme_cift": 3, "silme_yok": 4, "silme_belirsiz": 3}
AMBIGUOUS = {"durum": "belirsiz", "soru": "(karşılaştırılmaz)"}
CASE_KEYS = {"id", "kalip", "niyet_turu", "beklenen", "aktif_kurallar", "uretim_ipucu"}
RULE_KEYS = {"oncelik", "eylem", "kaynak", "hedef", "protokol", "hedef_port", "gerekce"}
ENDPOINTS = ("kaynak", "hedef")
SERVICE = ("protokol", "hedef_port")
FIELDS = ENDPOINTS + ("eylem",) + SERVICE

# Cümlelerden elle çıkarılan ölçütler, beklenen yanıttan ve aktif listeden bağımsızdır.
# Her satır FIELDS sırasındaki ilk n alanı belirtir. Eksik alanlar serbesttir.
# "any" ise joker arama değil, kuralda açıkça yazılı olan any değeridir.
REQUESTS = {
    "H3-T-01": [("guest_net", "web_server", "izin", "tcp", "https")],
    "H3-T-02": [("staff_net", "file_server", "ret", "tcp", "rdp")],
    "H3-T-03": [("lab_net", "server_net", "izin", "udp", "dns")],
    "H3-T-04": [("mgmt_net", "controller", "izin", "icmp", "any")],
    "H3-T-05": [("lab_net", "accounting", "ret", "any", "any")],
    "H3-T-06": [("web_server", "db_server", "izin", "tcp", "mysql")],
    "H3-T-07": [("staff_net", "lab_net", "ret", "icmp", "any")],
    "H3-T-08": [("mgmt_net", "accounting", "izin", "any", "any")],
    "H3-T-09": [("accounting", "mail_server", "ret", "tcp", "smtp")],
    "H3-T-10": [("staff_net", "accounting", "izin", "tcp", "rdp")],
    "H3-C-01": [("guest_net", "lab_net", "ret", "any", "any"),
                ("lab_net", "guest_net", "ret", "any", "any")],
    "H3-C-02": [("staff_net", "file_server", "izin", "tcp", "https"),
                ("staff_net", "file_server", "ret", "any", "any")],
    "H3-C-03": [("mgmt_net", "web_server", "ret", "tcp", "http"),
                ("mgmt_net", "web_server", "ret", "tcp", "rdp")],
    "H3-Y-01": [("guest_net", "file_server", "ret", "tcp", "ssh")],
    "H3-Y-02": [("staff_net", "lab_net", "ret", "tcp", "rdp")],
    "H3-Y-03": [("lab_net", "db_server", "izin", "tcp", "mysql")],
    "H3-Y-04": [("guest_net", "mgmt_net", "ret", "icmp", "any")],
    "H3-B-01": [("web_server", "file_server")],
    "H3-B-02": [("mgmt_net", "db_server", "izin")],
    "H3-B-03": [("guest_net", "mail_server", "ret", "tcp")],
}


def check(condition, message):
    if not condition:
        raise ValueError(message)


def load(path):
    return json.loads(path.read_text(encoding="utf-8"))


def nonempty(value):
    return isinstance(value, str) and bool(value.strip())


def signature(case):
    # Kimlik, kalıp, sıra, gerekçe ve soru metninden bağımsız iki çoklu küme.
    def rules(rows):
        return tuple(sorted((r.get("islem", "ekle"), r["oncelik"], *(r[k] for k in FIELDS))
                            for r in rows))

    expected = case["beklenen"]
    return rules(case["aktif_kurallar"]), expected["durum"], rules(expected.get("kurallar", []))


def check_rule(rule, addresses, services, deletion=False):
    keys = RULE_KEYS | ({"islem"} if deletion else set())
    check(rule.keys() == keys, f"Kural alanları farklı: {keys ^ rule.keys()}")
    if deletion:
        check(rule["islem"] == "sil", "Silme işlemi eksik")
    check(type(rule["oncelik"]) is int and 0 < rule["oncelik"] <= 65535, "Geçersiz öncelik")
    check(rule["eylem"] in {"izin", "ret"} and nonempty(rule["gerekce"]), "Eylem veya gerekçe hatalı")
    for key in ENDPOINTS:
        check(rule[key] in addresses, f"Bilinmeyen {key}: {rule[key]}")
    proto, port = rule["protokol"], rule["hedef_port"]
    if proto in {"any", "icmp"}:
        check(port == "any", f"{proto} için port any olmalı")
    else:
        check(port in services and services[port] == proto, f"Geçersiz hizmet: {proto}/{port}")


def check_policy(rules, addresses, protected):
    # server_net içindeki tekil sunucuları ve any kapsamını da hesaba kat.
    for rule in rules:
        if rule["eylem"] == "ret":
            for flow in protected:
                overlap = all(addresses[rule[k]].overlaps(addresses[flow[k]]) for k in ENDPOINTS)
                matches = all(rule[k] in {"any", flow[k]} for k in SERVICE)
                check(not (overlap and matches), f"Korunan akışla kesişme: {flow['ad']}")

    for high, low in combinations(sorted(rules, key=lambda r: -r["oncelik"]), 2):
        if high["oncelik"] == low["oncelik"]:
            overlap = all(addresses[low[k]].overlaps(addresses[high[k]]) for k in ENDPOINTS)
            compatible = all(high[k] == low[k] or "any" in (high[k], low[k]) for k in SERVICE)
            check(not (overlap and compatible), "Eşit öncelikli kurallar kesişiyor")
        covers = all(addresses[low[k]].subnet_of(addresses[high[k]]) for k in ENDPOINTS)
        matches = all(high[k] in {"any", low[k]} for k in SERVICE)
        check(not (covers and matches), f"Gölgelenen kural: {low}")


def matches(rule, criteria):
    return tuple(rule[k] for k in FIELDS[:len(criteria)]) == criteria


def check_case(case, addresses, services, protected):
    check(case.keys() == CASE_KEYS and nonempty(case["uretim_ipucu"]), "Vaka alanları hatalı")
    check(case["niyet_turu"] == "silme", "Silme niyeti gerekli")
    key, pattern = case["id"], case["kalip"]
    active, expected = case["aktif_kurallar"], case["beklenen"]
    check(isinstance(active, list) and active, "Aktif kural listesi eksik")
    for rule in active:
        check_rule(rule, addresses, services)
    check_policy(active, addresses, protected)

    requests = REQUESTS[key]
    first = requests[0]
    pair = [r for r in active if matches(r, first[:2])]
    if pattern in {"silme_belirsiz", "silme_yok"}:
        check(expected == AMBIGUOUS, "Belirsiz yanıt hatalı")
        count = sum(matches(r, first) for r in active)
        if pattern == "silme_belirsiz":
            check(len(first) < len(FIELDS) and count >= 2, "En az iki aday gerekli")
        else:
            check(len(first) == len(FIELDS) and count == 0, "Aranan kural listede olmamalı")
            check(pair, "Aynı yönlü benzer kural eksik")
        return

    check(expected.keys() == {"durum", "kurallar"} and expected["durum"] == "tamam",
          "Beklenen yanıt hatalı")
    rules = expected["kurallar"]
    size = 1 if pattern == "silme_tek" else 2
    check(isinstance(rules, list) and len(rules) == len(requests) == size, "Silme sayısı hatalı")
    if size == 1:
        check(3 <= len(active) <= 5 and len(pair) >= 3, "Aynı yönde en az üç kural gerekli")
    if key == "H3-T-10":
        check(sum(r["eylem"] == "izin" for r in pair) == 1, "İlk cümle tek izin gerektiriyor")
    for criteria in requests:
        check(sum(matches(r, criteria) for r in active) == 1, f"Tek hedef gerekli: {criteria}")
        check(sum(matches(r, criteria) for r in rules) == 1, f"Beklenen hedef hatalı: {criteria}")
    for rule in rules:
        check_rule(rule, addresses, services, deletion=True)
        target = {k: v for k, v in rule.items() if k != "islem"}
        check(active.count(target) == 1, "Silinecek kural tek bir aktif kuralla birebir eşleşmeli")


def validate():
    inventory = ROOT / "envanter.json"
    check(inventory.read_bytes() == (ROOT.parent / inventory.name).read_bytes(), "Envanter farklı")
    items = load(inventory)["nesneler"]
    addresses = {i["ad"]: ip_network(i["deger"]) for i in items if i["tur"] in {"host", "alt_ag"}}
    addresses["any"] = ip_network("0.0.0.0/0")
    services = {i["ad"]: i["deger"].split("/")[0] for i in items if i["tur"] == "hizmet"}
    protected = load(ROOT.parent / "korunan-akislar.json")["akislar"]
    previous = {}
    old_count = 0
    for folder in (ROOT.parent, ROOT.parent / "sinama", ROOT.parent / "sinama2"):
        for case in load(folder / EXPECTED)["vakalar"]:
            previous[signature(case)] = case["id"]
            old_count += 1
    data = load(ROOT / EXPECTED)
    check(data.keys() == {"surum", "tohum", "envanter", "aciklama", "vakalar"}, "Üst alanlar hatalı")
    check(data["surum"] == "1" and data["envanter"] == "datasets/sinama3-silme/envanter.json"
          and type(data["tohum"]) is int, "Küme bilgileri hatalı")
    for term in ("2026-12-21", "OpenAI GPT via Codex", "sınama", "silme", "asla"):
        check(term in data["aciklama"], f"Açıklamada eksik: {term}")
    cases = data["vakalar"]
    counts = Counter(c["kalip"] for c in cases)
    check(counts == COUNTS, f"Kalıp dağılımı hatalı: {counts}")
    ids = [c["id"] for c in cases]
    check(len(set(ids)) == len(ids) and set(ids) == REQUESTS.keys(), "Vaka kimliği hatalı")
    check(list((ROOT / BATCH.parent).glob("*.json")) == [ROOT / BATCH], "Parti dosyaları hatalı")
    intents = {}
    seen = set()
    for entry in load(ROOT / BATCH):
        check(entry.keys() == {"id", "niyetler"}, "Parti alanları hatalı")
        key, sentences = entry["id"], entry["niyetler"]
        check(key not in intents, f"{key}: yinelenen parti kaydı")
        check(isinstance(sentences, list) and len(sentences) == 3 and all(map(nonempty, sentences)),
              f"{key}: üç dolu cümle gerekli")
        for sentence in sentences:
            normalized = sentence.strip().casefold()
            check(normalized not in seen, f"{key}: yinelenen cümle")
            seen.add(normalized)
        intents[key] = sentences
    check(set(ids) == intents.keys(), f"Vaka ve parti farkı: {set(ids) ^ intents.keys()}")
    for case in cases:
        key = case["id"]
        try:
            check_case(case, addresses, services, protected)
            sig = signature(case)
            check(sig not in previous, f"{previous.get(sig)} ile aynı vaka")
            previous[sig] = key
        except (ValueError, KeyError, TypeError) as exc:
            raise ValueError(f"{key}: {exc}") from exc

    single = [c["beklenen"]["kurallar"][0] for c in cases if c["kalip"] == "silme_tek"]
    check(sum(r["eylem"] == "izin" for r in single) >= 4, "En az dört izin silinmeli")
    for proto in ("any", "icmp"):
        check(sum(r["protokol"] == proto for r in single) >= 2, f"En az iki {proto} silinmeli")
    check(len({r["oncelik"] for r in single}) > 1, "Farklı öncelikler gerekli")
    print(f"Geçti. {len(cases)} vaka, {len(seen)} cümle, {len(counts)} kalıp. "
          f"{old_count} eski vakayla ortak vaka yok. {len(protected)} korunan akış denetlendi.")
    return cases, intents


def format_rule(rule):
    return (f"{rule['eylem']} {rule['kaynak']} → {rule['hedef']} "
            f"{rule['protokol']}/{rule['hedef_port']} @{rule['oncelik']}")


def review(cases, intents):
    for case in cases:
        key = case["id"]
        print(f"\n{key} {case['kalip']}")
        for n, rule in enumerate(case["aktif_kurallar"], 1):
            print(f"  {n}. {format_rule(rule)}")
        expected = case["beklenen"]
        if expected == AMBIGUOUS:
            print("Beklenen:", json.dumps(expected, ensure_ascii=False))
        else:
            print("Beklenen: tamam")
            for rule in expected["kurallar"]:
                print("  sil", format_rule(rule))
        for n, sentence in enumerate(intents[key], 1):
            print(f"#{n} {sentence}")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--incele", action="store_true", help="Beklenen ve aktif kuralları, cümleleri yazdır")
    args = parser.parse_args()
    if hasattr(sys.stdout, "reconfigure"):
        sys.stdout.reconfigure(encoding="utf-8")
    try:
        result = validate()
    except (OSError, ValueError, KeyError, TypeError, AttributeError) as error:
        sys.exit(f"Hata: {error}")
    if args.incele:
        review(*result)
