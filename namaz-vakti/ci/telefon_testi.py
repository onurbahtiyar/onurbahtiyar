#!/usr/bin/env python3
"""Uygulamayı gerçek bir Android'de (emülatör) baştan sona dener.

Kullanım: telefon_testi.py surum1.apk surum2.apk

Kurar, şehir seçer; telefon kilitli ve uykudayken sabah alarmının, aramanın ve bildirimin
geldiğini, yeniden başlatmadan sonra alarmların geri kurulduğunu ve uygulamanın kendini
güncellediğini denetler. Ekran görüntüleri ekranlar/ klasörüne yazılır.
"""
import hashlib
import json
import pathlib
import re
import shutil
import subprocess
import sys
import threading
import time
import xml.etree.ElementTree as ET
from datetime import datetime, timedelta, timezone
from functools import partial
from http.server import SimpleHTTPRequestHandler, ThreadingHTTPServer

PKG = "com.onurbahtiyar.namazvakti"
SHOTS = pathlib.Path("ekranlar")


def adb(*args, check=True, timeout=120):
    r = subprocess.run(["adb", *args], capture_output=True, timeout=timeout)
    out = r.stdout.decode(errors="replace")
    if check and r.returncode:
        raise RuntimeError(f"adb {args}: {out} {r.stderr.decode(errors='replace')}")
    return out


def sh(cmd, check=False):
    return adb("shell", cmd, check=check)


def until(what, probe, seconds=40):
    end = time.time() + seconds
    while True:
        value = probe()
        if value:
            print(f"  ✓ {what}", flush=True)
            return value
        if time.time() > end:
            shot("HATA")
            explain()
            raise SystemExit(f"  ✗ {what} ({seconds} sn beklendi)")
        time.sleep(1)


def shot(name):
    SHOTS.mkdir(exist_ok=True)
    png = subprocess.run(["adb", "exec-out", "screencap", "-p"], capture_output=True).stdout
    (SHOTS / f"{name}.png").write_bytes(png)


def screen():
    sh("rm -f /sdcard/ui.xml; uiautomator dump /sdcard/ui.xml")
    try:
        return list(ET.fromstring(sh("cat /sdcard/ui.xml")).iter("node"))
    except ET.ParseError:
        return []


def find(*texts):
    """Yazısı verilenlerden birine tam eşit olan ilk öğenin ortası."""
    wanted = {t.lower() for t in texts}
    for node in screen():
        if node.get("text", "").lower() in wanted:
            x1, y1, x2, y2 = map(int, re.findall(r"\d+", node.get("bounds")))
            return (x1 + x2) // 2, (y1 + y2) // 2
    return None


def explain():
    """Başarısızlıkta nedeni günlükten anlaşılsın."""
    print("--- ekrandaki yazılar:", [n.get("text") for n in screen() if n.get("text")])
    print("--- odak:", sh("dumpsys window | grep -E 'mCurrentFocus|mFocusedApp'"))
    print("--- alarmlar:", sh(f"dumpsys alarm | grep {PKG} | head -20"))
    print("--- sesler:", sh("dumpsys audio | grep -E 'usage=' | head -20"))
    print("--- günlük:", sh("logcat -d | grep -E 'NamazVakti|AndroidRuntime' | tail -40"), flush=True)


def tap(*texts, scroll=False, seconds=40):
    def probe():
        at = find(*texts)
        if not at and scroll:
            w, h = map(int, re.findall(r"(\d+)x(\d+)", sh("wm size"))[-1])
            sh(f"input swipe {w // 2} {h * 7 // 10} {w // 2} {h * 4 // 10} 400")
        return at

    x, y = until(f"ekranda “{texts[0]}” var", probe, seconds)
    sh(f"input tap {x} {y}")


def alarms():
    """Kurulu alarm sayısı; aynı alarm dökümde birden çok yerde geçebilir."""
    return len(set(re.findall(rf"Alarm\{{(\S+) .*{re.escape(PKG)}\}}", sh("dumpsys alarm"))))


def focused(name):
    return name in sh("dumpsys window | grep -E 'mCurrentFocus|mFocusedApp'")


def playing(usage):
    return bool(re.search(rf"state:started.*{usage}|{usage}.*state:started", sh("dumpsys audio")))


def version():
    return int(re.search(r"versionCode=(\d+)", sh(f"dumpsys package {PKG}")).group(1))


def set_clock():
    """Saati Türkiye'de 10:00 yap: yıl boyunca yakınında vakit yoktur, gerçek uyarılar araya girmez."""
    adb("root", check=False)
    time.sleep(3)
    adb("wait-for-device")
    ten = datetime.now(timezone(timedelta(hours=3))).replace(hour=10, minute=0, second=0, microsecond=0)
    sh(f"settings put global auto_time 0; date -u @{int(ten.timestamp())}")
    until("saat 10:00", lambda: abs(int(sh("date +%s")) - ten.timestamp()) < 60)


def open_settings():
    sh("input keyevent KEYCODE_WAKEUP; wm dismiss-keyguard")
    sh(f"am start -W -n {PKG}/.MainActivity")
    tap("AYARLAR", scroll=True)


def sleep_phone():
    """Ekranı kapat ve derin uykuya zorla; alarm buna rağmen çalmalı."""
    sh("input keyevent KEYCODE_SLEEP")
    sh("dumpsys battery unplug; dumpsys deviceidle force-idle")


def wake_phone():
    sh("dumpsys deviceidle unforce; dumpsys battery reset")


def serve(apk):
    root = pathlib.Path("sunucu")
    root.mkdir(exist_ok=True)
    shutil.copy(apk, root / "namaz-vakti-2.apk")
    sha = hashlib.sha256(pathlib.Path(apk).read_bytes()).hexdigest()
    (root / "version.json").write_text(json.dumps({"versionCode": 2, "apk": "namaz-vakti-2.apk", "sha256": sha}))
    server = ThreadingHTTPServer(("0.0.0.0", 8099), partial(SimpleHTTPRequestHandler, directory=str(root)))
    threading.Thread(target=server.serve_forever, daemon=True).start()


def main(v1, v2):
    sdk = int(sh("getprop ro.build.version.sdk"))
    print(f"Android SDK {sdk}", flush=True)
    set_clock()

    print("Kurulum", flush=True)
    sh(f"pm uninstall {PKG}")
    adb("install", v1)
    if sdk >= 33:
        sh(f"pm grant {PKG} android.permission.POST_NOTIFICATIONS", check=True)
    sh(f"appops set {PKG} REQUEST_INSTALL_PACKAGES allow", check=True)
    sh(f"dumpsys deviceidle whitelist +{PKG}")
    sh(f"am start -W -n {PKG}/.MainActivity")
    tap("Adana")
    tap("Merkez", "TAMAM")
    until("üç uyarı da kuruldu", lambda: alarms() == 3)
    time.sleep(5)
    shot("ayarlar")
    print("  konum:", next((n.get("text") for n in screen() if "Adana" in n.get("text", "")), "?"), flush=True)
    tap("ANA EKRAN")
    until("ana ekranda sıradaki namaz var", lambda: find("SIRADAKİ NAMAZ"))
    time.sleep(3)
    shot("ana")
    if any("Eksik izin" in n.get("text", "") for n in screen()):
        raise SystemExit("  ✗ izinler verildiği hâlde uyarı görünüyor")

    print("Sabah alarmı (telefon kilitli ve uykuda, telefonun alarm sesi seçilmemiş)", flush=True)
    sh("settings delete system alarm_alert")
    open_settings()
    tap("Sabah alarmını dene", scroll=True)
    sleep_phone()
    until("alarm sesi çalıyor", lambda: playing("USAGE_ALARM"))
    until("alarm ekranı açıldı", lambda: focused("RingActivity"))
    until("ekran aydınlandı", lambda: "mWakefulness=Awake" in sh("dumpsys power"))
    shot("alarm")
    sh("input keyevent KEYCODE_BACK")
    time.sleep(1)
    until("geri tuşu alarmı kapatmıyor", lambda: focused("RingActivity") and playing("USAGE_ALARM"))
    tap("KAPAT")
    until("KAPAT alarmı susturdu", lambda: not playing("USAGE_ALARM") and not focused("RingActivity"))
    wake_phone()

    print("Yarım saat kala arama (telefon kilitli ve uykuda)", flush=True)
    open_settings()
    tap("Aramayı dene", scroll=True)
    sleep_phone()
    until("zil çalıyor", lambda: playing("USAGE_NOTIFICATION_RINGTONE"))
    until("arama ekranı açıldı", lambda: focused("RingActivity"))
    shot("arama")
    tap("AÇ")
    until("açınca zil sustu", lambda: not playing("USAGE_NOTIFICATION_RINGTONE"))
    time.sleep(3)
    shot("arama-acik")
    print("  konuşma:", "duyuluyor" if playing("USAGE_ALARM") else "bu emülatörde Türkçe ses yok", flush=True)
    if focused("RingActivity"):
        tap("KAPAT")
    until("arama kapandı", lambda: not focused("RingActivity"))
    wake_phone()

    print("Vakit bildirimi", flush=True)
    open_settings()
    tap("Bildirimi dene", scroll=True)
    sleep_phone()
    until("bildirim geldi", lambda: "namazı vakti girdi" in sh("dumpsys notification --noredact"))
    wake_phone()

    print("Telefon yeniden başlıyor", flush=True)
    # "adb reboot" Android'i düzgün kapatmadığından az önce verilen izinler diske yazılmayabilir.
    adb("shell", "svc power reboot", check=False)
    time.sleep(10)
    adb("wait-for-device", timeout=300)
    until("telefon açıldı", lambda: sh("getprop sys.boot_completed").strip() == "1", 300)
    until("uygulama açılmadan alarmlar geri kuruldu", lambda: alarms() == 3, 120)
    set_clock()

    print("Otomatik güncelleme (uygulama kapalıyken)", flush=True)
    serve(v2)
    assert version() == 1
    until("günlük denetim kurulu", lambda: PKG in sh(f"dumpsys jobscheduler {PKG}"))
    # Android, açılıştan sonraki ilk 30 saniyede sessiz kuruluma izin vermez.
    until("telefon bir dakikadır açık", lambda: float(sh("cat /proc/uptime").split()[0]) > 60, 90)
    print("  kurulum izni:", sh(f"appops get {PKG} REQUEST_INSTALL_PACKAGES").strip(), flush=True)
    sh(f"cmd jobscheduler run -f {PKG} 1")
    if sdk >= 31:
        until("yeni sürüm kimseye sormadan kuruldu", lambda: version() == 2, 90)
    else:
        until("“Yeni sürüm hazır” bildirimi geldi", lambda: "Yeni sürüm hazır" in sh("dumpsys notification --noredact"), 90)
        open_settings()
        tap("Şimdi denetle", scroll=True)
        tap("Update", "Install", "Güncelle", "Yükle", seconds=60)
        until("onaylayınca yeni sürüm kuruldu", lambda: version() == 2, 90)
    until("güncellemeden sonra alarmlar duruyor", lambda: alarms() == 3)
    print("Hepsi tamam.", flush=True)


if __name__ == "__main__":
    try:
        main(sys.argv[1], sys.argv[2])
    finally:
        SHOTS.mkdir(exist_ok=True)
        (SHOTS / "logcat.txt").write_text(adb("logcat", "-d", check=False))
