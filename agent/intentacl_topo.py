#!/usr/bin/env python3
r"""
IntentACL - ilk deneme topolojisi (SRS 3.3 kabul senaryosu için)

Tek bir OVS anahtarı (s1), OpenFlow 1.3, uzak denetleyici (Ryu, 127.0.0.1:6653).

Hostlar ve "ağ envanteri":
    guest1  10.0.3.15   misafir ağı (10.0.3.0/24)
    guest2  10.0.3.16   misafir ağı (10.0.3.0/24)
    web     10.0.1.10   web sunucusu (80 ve 443 portlarında HTTP dinler)
    acct    10.0.2.10   muhasebe sunucusu
    mgmt    10.0.9.10   yönetim ağı (10.0.9.0/24)

Prototipte yönlendirici yok. Bütün hostlara /16 maske verildiği için hepsi
aynı L2 ağındaymış gibi birbirine doğrudan ulaşır. ACL kuralları yine /24 ve /32
önekleriyle yazılır ve doğru eşleşir.

Çalıştırma:
    sudo python3 intentacl_topo.py [--port 8000] [--no-cli]
    Ajan varsayılan olarak 0.0.0.0:8000 adresini dinler. Adres --bind ile değiştirilebilir.
    --no-cli ile etkileşimli kabuk açılmaz. Durdurmak için Ctrl+C kullanın.

VirtualBox port yönlendirmesi (VM çalışırken Windows PowerShell'de):
    & "C:\Program Files\Oracle\VirtualBox\VBoxManage.exe" controlvm intentacl-vm natpf1 "dogrulama-ajani,tcp,127.0.0.1,8000,,8000"
"""

import argparse
import threading

from mininet.net import Mininet
from mininet.node import RemoteController, OVSSwitch
from mininet.cli import CLI
from mininet.log import setLogLevel, info

from dogrulama_ajani import MininetRunner, VerificationServer

HOSTS = {
    "guest1": "10.0.3.15/16",
    "guest2": "10.0.3.16/16",
    "web":    "10.0.1.10/16",
    "acct":   "10.0.2.10/16",
    "mgmt":   "10.0.9.10/16",
}


def main():
    parser = argparse.ArgumentParser(description="IntentACL deneme topolojisi ve doğrulama ajanı")
    parser.add_argument("--bind", default="0.0.0.0", help="Ajanın dinleyeceği adres")
    parser.add_argument("--port", type=int, default=8000, help="Ajanın HTTP portu")
    parser.add_argument("--no-cli", action="store_true", help="Mininet kabuğunu başlatma")
    args = parser.parse_args()

    net = Mininet(controller=None, switch=OVSSwitch, autoSetMacs=True)

    net.addController("c0", controller=RemoteController,
                      ip="127.0.0.1", port=6653)
    s1 = net.addSwitch("s1", protocols="OpenFlow13")

    for name, ip in HOSTS.items():
        host = net.addHost(name, ip=ip)
        net.addLink(host, s1)

    net.start()
    web_servers = []
    try:
        # 443'te de yalnızca port erişimi sınanır, TLS kullanılmaz.
        web = net.get("web")
        for port in (80, 443):
            with open(f"/tmp/web{port}.log", "w") as log:
                web_servers.append(web.popen(
                    ["python3", "-m", "http.server", str(port), "--bind", "10.0.1.10"],
                    stdout=log, stderr=log))

        with VerificationServer((args.bind, args.port), HOSTS, MininetRunner(net)) as server:
            thread = threading.Thread(target=server.serve_forever, daemon=True)
            thread.start()
            try:
                info(f"\n*** Doğrulama ajanı hazır: {args.bind}:{server.server_port}\n")
                if args.no_cli:
                    thread.join()
                else:
                    info("    guest1 ping -c 2 10.0.1.10\n")
                    info("    guest1 curl -s -m 3 -o /dev/null -w '%{http_code}\\n' http://10.0.1.10:443\n")
                    info("    guest1 curl -s -m 3 -o /dev/null -w '%{http_code}\\n' http://10.0.1.10:80\n\n")
                    CLI(net)
            except KeyboardInterrupt:
                info("\n*** Doğrulama ajanı durduruluyor\n")
            finally:
                server.shutdown()
                thread.join()
    finally:
        for process in web_servers:
            process.terminate()
            process.wait()
        net.stop()


if __name__ == "__main__":
    setLogLevel("info")
    main()
