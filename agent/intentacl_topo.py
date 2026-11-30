#!/usr/bin/env python3
"""
IntentACL - ilk deneme topolojisi (SRS 3.3 kabul senaryosu icin)

Tek bir OVS anahtari (s1), OpenFlow 1.3, uzak denetleyici (Ryu, 127.0.0.1:6653).

Hostlar ve "ag envanteri":
    guest1  10.0.3.15   misafir agi (10.0.3.0/24)
    guest2  10.0.3.16   misafir agi (10.0.3.0/24)
    web     10.0.1.10   web sunucusu (80 ve 443 portlarinda HTTP dinler)
    acct    10.0.2.10   muhasebe sunucusu
    mgmt    10.0.9.10   yonetim agi (10.0.9.0/24)

Not: Prototipte yonlendirici yok. Butun hostlara /16 maske verildi; boylece hepsi
ayni L2 agindaymis gibi birbirine dogrudan ulasir. ACL kurallari yine /24 ve /32
onekleriyle yazilir ve dogru eslesir.

Calistirma:
    sudo python3 intentacl_topo.py
"""

from mininet.net import Mininet
from mininet.node import RemoteController, OVSSwitch
from mininet.cli import CLI
from mininet.log import setLogLevel, info

HOSTS = {
    "guest1": "10.0.3.15/16",
    "guest2": "10.0.3.16/16",
    "web":    "10.0.1.10/16",
    "acct":   "10.0.2.10/16",
    "mgmt":   "10.0.9.10/16",
}


def main():
    net = Mininet(controller=None, switch=OVSSwitch, autoSetMacs=True)

    net.addController("c0", controller=RemoteController,
                      ip="127.0.0.1", port=6653)
    s1 = net.addSwitch("s1", protocols="OpenFlow13")

    for name, ip in HOSTS.items():
        host = net.addHost(name, ip=ip)
        net.addLink(host, s1)

    net.start()

    # Web sunucusunda 80 ve 443'te basit HTTP sunuculari (443'te TLS yok,
    # sadece port erisimini test etmek icin).
    web = net.get("web")
    web.cmd("python3 -m http.server 80 --bind 10.0.1.10 > /tmp/web80.log 2>&1 &")
    web.cmd("python3 -m http.server 443 --bind 10.0.1.10 > /tmp/web443.log 2>&1 &")

    info("\n*** Hazir. Ornek testler:\n")
    info("    guest1 ping -c 2 10.0.1.10\n")
    info("    guest1 curl -s -m 3 -o /dev/null -w '%{http_code}\\n' http://10.0.1.10:443\n")
    info("    guest1 curl -s -m 3 -o /dev/null -w '%{http_code}\\n' http://10.0.1.10:80\n\n")

    CLI(net)

    web.cmd("pkill -f 'http.server' ")
    net.stop()


if __name__ == "__main__":
    setLogLevel("info")
    main()
