#!/usr/bin/env python3
"""
Test kümesindeki cümleleri tek tek gösterip elle kontrol etmeyi kolaylaştırır.

Her cümle için beklenen kurallar okunur biçimde gösterilir; siz şu kararlardan birini verirsiniz:
  u  uygun          cümle kuralları tam ve doğru anlatıyor
  r  uygun değil    cümle eksik, fazla veya yanlış bir şey söylüyor (kısa bir not istenir)
  g  geç            sonra bakılacak
  q  çık            kararlar kaydedilir

Her karardan sonra dosya kaydedilir; istediğiniz an çıkıp sonra devam edebilirsiniz.

Kullanım (depo kök klasöründen):
  python datasets/tools/review.py            # bekleyen bütün cümleler
  python datasets/tools/review.py 15         # en fazla 15 cümle
"""

import json
import sys
from pathlib import Path

FILE = Path(__file__).resolve().parents[1] / "ceviri" / "ceviri-test-v1.json"

ACTIONS = {"izin": "ALLOW", "ret": "BLOCK"}


def describe(rule):
    port = "" if rule["hedef_port"] == "any" else f" {rule['hedef_port']}"
    proto = "" if rule["protokol"] == "any" else f" {rule['protokol']}"
    return (f"[{rule['oncelik']}] {ACTIONS[rule['eylem']]:5s} {rule['kaynak']} -> {rule['hedef']}"
            f"{proto}{port}" + ("  (bütün trafik)" if rule["protokol"] == "any" else ""))


def save(data):
    FILE.write_text(json.dumps(data, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")


def main():
    if not FILE.exists():
        sys.exit("HATA: Önce build_testset.py çalıştırılmalı.")
    limit = int(sys.argv[1]) if len(sys.argv) > 1 else None
    data = json.loads(FILE.read_text(encoding="utf-8"))
    pending = [r for r in data["satirlar"] if r["kontrol"] == "bekliyor"]
    if limit:
        pending = pending[:limit]
    print(f"{len(pending)} cümle kontrol edilecek. (u: uygun, r: uygun değil, g: geç, q: çık)\n")

    done = 0
    for row in pending:
        print("=" * 72)
        print(f"{row['id']}   kalıp: {row['kalip']}   tür: {row['niyet_turu']}")
        print(f"\n  NİYET:  {row['niyet']}\n")
        expected = row["beklenen"]
        if expected["durum"] == "belirsiz":
            print("  BEKLENEN: sistem kural üretmemeli, netleştirme sorusu sormalı (belirsiz)")
        else:
            if row["niyet_turu"] == "silme":
                print("  AKTİF KURALLAR:")
                for r in row["aktif_kurallar"]:
                    print("    " + describe(r))
                print("  BEKLENEN: şu kural SİLİNMELİ:")
            else:
                print("  BEKLENEN KURALLAR:")
            for r in expected["kurallar"]:
                print("    " + describe(r))
        print()
        while True:
            answer = input("  Karar [u/r/g/q]: ").strip().lower()
            if answer in ("u", "r", "g", "q"):
                break
        if answer == "q":
            break
        if answer == "g":
            continue
        if answer == "u":
            row["kontrol"] = "uygun"
            row["not"] = ""
        else:
            row["kontrol"] = "uygun_degil"
            row["not"] = input("  Kısa not (neden?): ").strip()
        save(data)
        done += 1

    counts = {}
    for r in data["satirlar"]:
        counts[r["kontrol"]] = counts.get(r["kontrol"], 0) + 1
    print(f"\n{done} karar kaydedildi. Durum: " + ", ".join(f"{k}={v}" for k, v in sorted(counts.items())))


if __name__ == "__main__":
    main()
