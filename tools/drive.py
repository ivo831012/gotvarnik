#!/usr/bin/env python3
"""Кара приложението в емулатора и прави снимки на екраните (за проверка)."""
import os, re, subprocess, sys, time

OUT = sys.argv[1] if len(sys.argv) > 1 else "screens"
os.makedirs(OUT, exist_ok=True)
PKG = "bg.anastasov.gotvarnik"

def sh(*a, check=False):
    r = subprocess.run(["adb", "shell", *a], capture_output=True, text=True)
    return r.stdout

def shot(name):
    time.sleep(1.2)
    with open(f"{OUT}/{name}.png", "wb") as f:
        f.write(subprocess.run(["adb", "exec-out", "screencap", "-p"], capture_output=True).stdout)
    print("снимка", name, flush=True)

def tap_text(txt, nth=0):
    for _ in range(4):
        sh("uiautomator", "dump", "/sdcard/u.xml")
        xml = sh("cat", "/sdcard/u.xml")
        hits = []
        for m in re.finditer(r'<node [^>]*>', xml):
            n = m.group(0)
            t = re.search(r'text="([^"]*)"', n).group(1)
            d = re.search(r'content-desc="([^"]*)"', n).group(1)
            if txt in t or txt in d:
                b = re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', n)
                if b:
                    x1, y1, x2, y2 = map(int, b.groups())
                    hits.append(((x1 + x2) // 2, (y1 + y2) // 2))
        if len(hits) > nth:
            x, y = hits[nth]
            sh("input", "tap", str(x), str(y))
            time.sleep(1.5)
            return True
        time.sleep(1.5)
    print("НЕ НАМЕРИХ:", txt, flush=True)
    return False

def share_text(path):
    subprocess.run(["adb", "push", path, "/data/local/tmp/r.txt"], capture_output=True)
    subprocess.run(["adb", "shell", 'am start -a android.intent.action.SEND -t text/plain -n %s/.MainActivity --es android.intent.extra.TEXT "$(cat /data/local/tmp/r.txt)"' % PKG])
    time.sleep(4)

BANICA = os.path.join(os.path.dirname(os.path.abspath(__file__)), "banica.txt")
KARFIOL = os.path.join(os.path.dirname(os.path.abspath(__file__)), "karfiol.txt")

def bounds_of(txt):
    sh("uiautomator", "dump", "/sdcard/u.xml")
    xml = sh("cat", "/sdcard/u.xml")
    for m in re.finditer(r'<node [^>]*>', xml):
        n = m.group(0)
        t = re.search(r'text="([^"]*)"', n).group(1)
        if txt == t:
            b = re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', n)
            return tuple(map(int, b.groups()))
    return None

def tap_xy(x, y):
    sh("input", "tap", str(x), str(y)); time.sleep(1.5)

def back():
    sh("input", "keyevent", "4"); time.sleep(1.2)

def long_press_text(txt):
    b = bounds_of(txt)
    if not b:
        print("НЕ НАМЕРИХ:", txt, flush=True); return False
    x, y = (b[0] + b[2]) // 2, (b[1] + b[3]) // 2
    sh("input", "swipe", str(x), str(y), str(x), str(y), "900"); time.sleep(1.5)
    return True

def pick_image(path):
    """Снимката в галерията, после „Добави“ → „Рецепта от снимка“ → избор в системния прозорец."""
    subprocess.run(["adb", "push", path, "/sdcard/Pictures/recepta.jpg"], capture_output=True)
    sh("am", "broadcast", "-a", "android.intent.action.MEDIA_SCANNER_SCAN_FILE", "-d", "file:///sdcard/Pictures/recepta.jpg")
    time.sleep(3)
    tap_text("Добави"); tap_text("Рецепта от сним"); time.sleep(4)
    shot("picker")
    for _ in range(4):
        sh("uiautomator", "dump", "/sdcard/u.xml")
        xml = sh("cat", "/sdcard/u.xml")
        for m in re.finditer(r'<node [^>]*>', xml):
            n = m.group(0)
            t = re.search(r'text="([^"]*)"', n).group(1); d = re.search(r'content-desc="([^"]*)"', n).group(1)
            if "recepta" in t or "recepta" in d or re.search(r"Photo taken|Photo|Снимка", d):
                b = re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', n)
                x1, y1, x2, y2 = map(int, b.groups())
                tap_xy((x1 + x2) // 2, (y1 + y2) // 2); time.sleep(2)
                shot("picker2")
                for lbl in ("Add", "Done", "Select"):
                    if tap_text(lbl): break
                time.sleep(30); return
        time.sleep(2)
    print("НЕ НАМЕРИХ СНИМКАТА В ИЗБОРА", flush=True)

def drawer(label, prefix=None):
    """Към началния екран → иконката горе → пункт от страничното меню."""
    for _ in range(3):
        if bounds_of("Какво да сготвя?"): break
        back()
    b = bounds_of("Готварник")
    if b: tap_xy(max(b[0] - 60, 40), (b[1] + b[3]) // 2 + 10)
    if prefix: shot(prefix + "drawer")
    tap_text(label)

def run(prefix, full=True):
    sh("pm", "clear", PKG)
    sh("pm", "grant", PKG, "android.permission.POST_NOTIFICATIONS")
    sh("pm", "grant", PKG, "android.permission.RECORD_AUDIO")
    sh("am", "start", "-n", f"{PKG}/.MainActivity"); time.sleep(6)
    shot(f"{prefix}01-onboarding")
    share_text(BANICA); shot(f"{prefix}02-recepta")
    tap_text("Купи")
    tap_text("Готвя")
    b = bounds_of("Стъпка 1 от 5")
    if b: tap_xy(1000, (b[1] + b[3]) // 2)
    shot(f"{prefix}03-gotvya-glas")
    for k in range(8):
        if not tap_text("Следваща стъпка"): break
    tap_text("Готово")
    b = bounds_of("Как стана?")
    if b: tap_xy((b[0] + b[2]) // 2 + 60, b[3] + 70)
    back()
    share_text(KARFIOL); back(); time.sleep(1)
    back(); time.sleep(1)
    if full:
        pick_image(PHOTO); shot(f"{prefix}04-ot-snimka")
        tap_text("Запази"); time.sleep(1); shot(f"{prefix}04b-zapazena")
        back(); time.sleep(1)
    if full:
        drawer("Добави рецепта"); tap_text("Напиши рецепта"); time.sleep(1)
        tap_text("напр. Мусака на баба"); sh("input", "text", "Test"); time.sleep(0.5)
        tap_text("продукт"); sh("input", "text", "Brashno"); tap_text("количество"); sh("input", "text", "200g")
        sh("input", "keyevent", "111"); time.sleep(0.5); shot(f"{prefix}04c-napishi")
        tap_text("Отказ"); time.sleep(1)
    shot(f"{prefix}05-nachalo")
    sh("input", "swipe", "500", "1900", "500", "1100", "400"); shot(f"{prefix}05b-skrol")
    long_press_text("Печен карфиол с яйце и подправки"); shot(f"{prefix}06-zadrazh")
    tap_text("Изтрий"); time.sleep(0.3); shot(f"{prefix}07-otmeni")
    tap_text("Отмени"); time.sleep(1); shot(f"{prefix}07b-varnata")
    long_press_text("Печен карфиол с яйце и подправки"); tap_text("Категории"); time.sleep(2); tap_text("Основни"); time.sleep(1); shot(f"{prefix}07c-kategorii")
    tap_text("Готово"); time.sleep(1); shot(f"{prefix}07d-filtri")
    tap_text("Какво да сготвя?"); tap_text("Яйца"); tap_text("Сирене"); tap_text("Сирене"); tap_text("Кисело мляко")
    shot(f"{prefix}08-izticha")
    back()
    drawer("Меню за седмицата", prefix); tap_text("Гости"); tap_text("Баница"); tap_text("Печен карфиол"); shot(f"{prefix}09-gosti")
    back()
    drawer("Пазаруване"); tap_text("Пазарувам"); shot(f"{prefix}10-pazaruvam")
    drawer("Настройки"); tap_text("История на готвенето"); shot(f"{prefix}11-istoria")
    back()
    if full:
        sh("input", "swipe", "500", "1800", "500", "600"); shot(f"{prefix}12-nastroiki")
        back(); time.sleep(1)
        share_text(WEB); time.sleep(6); shot(f"{prefix}13-ot-link")
        tap_text("Запази"); time.sleep(1)
        sh("input", "swipe", "500", "1700", "500", "900"); shot(f"{prefix}13b-hranitelni")
        back()

PHOTO = os.path.join(os.path.dirname(os.path.abspath(__file__)), "recepta.jpg")
WEB = os.path.join(os.path.dirname(os.path.abspath(__file__)), "link.txt")

run("svetla-")
sh("cmd", "uimode", "night", "yes"); time.sleep(2)
run("tamna-", full=False)
print("ГОТОВО", flush=True)
