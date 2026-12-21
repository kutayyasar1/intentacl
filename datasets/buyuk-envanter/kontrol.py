"""Büyük envanteri ve çeviri kümelerindeki ad çakışmalarını çevrimdışı denetler."""

from collections import Counter
from ipaddress import IPv4Address, IPv4Network, ip_interface
import json
from pathlib import Path
import re
import runpy


HERE = Path(__file__).resolve().parent
DATA = HERE.parent
PLAN = IPv4Network("10.0.0.0/16")
SUBNETS = {
    "segment_06": "10.0.6.0/24",
    "finance_net": "10.0.7.0/24",
    "segment_08": "10.0.8.0/24",
    "bms_net": "10.0.10.0/24",
    "dc_net": "10.0.20.0/24",
}

# Özgün adların cümlelerdeki kısa karşılıklarını da koru.
RESERVED = (
    "web", "website", "database", "db_server", "office", "employee", "staff",
    "visitor", "guest", "wifi", "accounting", "lab", "student", "mail",
    "file_server", "file sharing", "dmz", "server_net", "server subnet",
    "web server", "database server", "office network", "file host",
    "management", "mgmt", "admin", "controller", "sdn", "http", "ssh",
    "rdp", "smtp", "mysql", "dns", "remote desktop", "remote shell",
    "misafir", "ofis", "personel", "öğrenci", "muhasebe", "veritabanı",
    "dosya sunucusu", "posta", "yönetim", "denetleyici", "sunucu ağı",
)

# B2, H-B2 ve H2-B2. Tekil kökler çoğulları ve Türkçe ekleri de yakalar.
UNKNOWN = (
    "dev_net", "vpn_users", "hr_net", "cameras", "printer",
    "hr_server", "warehouse_net", "backup_server",
    "kiosk_net", "archive_server", "security camera", "main entrance",
    "development", "developer", "vpn", "human resources", "camera", "cctv",
    "warehouse", "backup", "kiosk", "archive", "contractor",
    "insan kaynakları", "yazılım", "kamera", "ana giriş", "yazıcı",
    "depo ağ", "yedek", "arşiv", "taşeron", "yüklenici",
    "payroll", "wifi_iot",  # İlk kümenin üreticisindeki diğer adaylar.
)

# Mininet adları yalnızca adresleri doğrulamak için kullanılır.
HOSTS = {
    "proxy_host": "proxy", "resolver_host": "dns", "dc_node_10": "backup",
    "monitor_host": "monitor", "directory_host": "ldap", "git_host": "git", "ci_host": "ci",
    "segment_06_pc_1": "hr1", "segment_06_pc_2": "hr2",
    "finance_pc_1": "fin1", "finance_pc_2": "fin2",
    "segment_08_pc_1": "dev1", "segment_08_pc_2": "dev2",
    "bms_unit_1": "bms1", "bms_unit_2": "bms2",
}


def check(condition, message):
    if not condition:
        raise ValueError(message)


def compact(text):
    return re.sub(r"[\W_]+", "", text.casefold()).replace("ı", "i")


def check_keywords(obj):
    for field in ("ad", "aciklama"):
        text = obj[field]
        flat = compact(text)
        for term in RESERVED + UNKNOWN:
            check(compact(term) not in flat, f"{obj['ad']} / {field}: {term}")
        # Kısa kısaltmaları sözcük olarak ara.
        check(not re.search(r"(?<![a-z])(hr|dev)(?![a-z])", text, re.I),
              f"Çakışan kısaltma: {text}")


def check_inventory():
    source = (DATA / "envanter.json").read_bytes()
    target = (HERE / "envanter.json").read_bytes()
    original = json.loads(source)["nesneler"]
    objects = json.loads(target)["nesneler"]
    check(len(original) == 18 and objects[:18] == original, "Özgün 18 nesne değişmiş")
    # Tek satırlık özgün JSON kayıtlarını satır sonu ve ayırıcı virgül hariç karşılaştır.
    for row in source.splitlines():
        if row.lstrip().startswith(b'{"ad"'):
            check(row.strip().rstrip(b",") in target, f"Özgün kayıt değişmiş: {row!r}")
    check(55 <= len(objects) <= 60, "Nesne sayısı 55–60 aralığında olmalı")

    names, values = set(), set()
    for obj in objects:
        check(obj.keys() == original[0].keys(), f"Geçersiz alanlar: {obj}")
        name, kind, value = obj["ad"], obj["tur"], obj["deger"]
        check(re.fullmatch(r"[a-z][a-z0-9_]{1,39}", name) and name != "any"
              and "__" not in name and not name.endswith("_"),
              f"Geçersiz ad: {name}")
        check(name not in names, f"Yinelenen ad: {name}")
        names.add(name)
        check(obj["aciklama"].strip(), f"Boş açıklama: {name}")
        if kind == "hizmet":
            match = re.fullmatch(r"(tcp|udp)/([1-9][0-9]{0,4})", value)
            check(match and int(match[2]) <= 65535, f"Geçersiz hizmet: {value}")
        else:
            check(kind in ("alt_ag", "host"), f"Geçersiz tür: {kind}")
            if kind == "host":
                prefix = IPv4Network(IPv4Address(value))
            else:
                prefix = IPv4Network(value, strict=True)
                check(str(prefix) == value and prefix.prefixlen < 32, f"Geçersiz CIDR: {value}")
            check(prefix.subnet_of(PLAN), f"Plan dışında: {value}")
        check(value not in values, f"Yinelenen adres veya hizmet: {value}")
        values.add(value)

    added = objects[18:]
    for obj in added:
        check_keywords(obj)
    topology = runpy.run_path(str(DATA.parent / "agent/buyuk_topoloji_verisi.py"))["HOSTS"]
    addresses = {name: str(ip_interface(topology[node][0]).ip) for name, node in HOSTS.items()}
    for kind, mapping in (("host", addresses), ("alt_ag", SUBNETS)):
        actual = {o["ad"]: o["deger"] for o in added if o["tur"] == kind}
        check(actual == mapping, f"Topoloji farkı: {actual.items() ^ mapping.items()}")
    return added


def check_sentences(added):
    names = {o["ad"] for o in added}
    counts = Counter()
    for folder in (DATA, DATA / "sinama", DATA / "sinama2"):
        root = folder / "ceviri"
        cases = json.loads((root / "beklenen-v1.json").read_bytes())["vakalar"]
        batches = {}
        for path in sorted((root / "uretilen").glob("*.json")):
            for item in json.loads(path.read_bytes()):
                check(item["id"] not in batches, f"Yinelenen vaka: {item['id']}")
                batches[item["id"]] = item["niyetler"]
        check(set(batches) == {c["id"] for c in cases}, f"Eşleşmeyen vakalar: {root}")
        for case in cases:
            expected = case["beklenen"]
            counts["vaka"] += 1
            counts["belirsiz"] += expected["durum"] == "belirsiz"
            counts["bilinmeyen_ad"] += case["kalip"] == "bilinmeyen_ad"
            for rule in case["aktif_kurallar"] + expected.get("kurallar", []):
                refs = {rule["kaynak"], rule["hedef"], rule["hedef_port"]}
                check(not names & refs, f"{case['id']} kuralında yeni ad: {names & refs}")
            for sentence in batches[case["id"]]:
                counts["cümle"] += 1
                hits = names.intersection(re.findall(r"\w+", sentence.casefold()))
                check(not hits, f"{case['id']} cümlesinde yeni ad: {hits}")
    return counts


if __name__ == "__main__":
    added = check_inventory()
    counts = check_sentences(added)
    print(f"OK: 18 özgün + {len(added)} yeni = {18 + len(added)} nesne")
    print("Yeni:", dict(Counter(o["tur"] for o in added)))
    print("İncelenen:", dict(counts))
