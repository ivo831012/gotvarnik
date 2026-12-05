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

def run(prefix):
    sh("pm", "clear", PKG)
    sh("pm", "grant", PKG, "android.permission.POST_NOTIFICATIONS")
    sh("am", "start", "-n", f"{PKG}/.MainActivity"); time.sleep(6)
    shot(f"{prefix}01-onboarding")
    tap_text("Папка в Google Drive"); tap_text("Напред"); shot(f"{prefix}02-papka")
    back()
    share_text(BANICA); shot(f"{prefix}03-recepta")
    tap_text("Приготвяне"); shot(f"{prefix}04-stapki")
    sh("input", "swipe", "500", "600", "500", "1500"); time.sleep(1)
    tap_text("Пазаруване"); shot(f"{prefix}05-v-spisaka")
    tap_text("Готвя"); shot(f"{prefix}06-gotvya")
    for k in range(8):
        if tap_text("Таймер"):
            shot(f"{prefix}07-taimer"); break
        if not tap_text("Следваща стъпка"):
            break
    for k in range(8):
        if not tap_text("Следваща стъпка"): break
    tap_text("Готово")
    b = bounds_of("Как стана?")
    if b: tap_xy((b[0] + b[2]) // 2 + 60, b[3] + 70)
    shot(f"{prefix}08-krai")
    back()
    share_text(KARFIOL); shot(f"{prefix}09-karfiol"); tap_text("Пазаруване")
    back(); back(); time.sleep(1); shot(f"{prefix}10-nachalo")
    sh("input", "swipe", "500", "1500", "500", "900"); shot(f"{prefix}11-nachalo-filtri")
    sh("input", "swipe", "500", "900", "500", "1500")
    tap_text("Какво да сготвя?"); tap_text("Яйца"); tap_text("Сирене"); tap_text("Кори за баница"); shot(f"{prefix}12-kakvo")
    back()
    tap_text("Меню"); b = bounds_of("Днес")
    if b: tap_xy(990, (b[1] + b[3]) // 2 + 20); tap_text("Баница"); 
    shot(f"{prefix}13-menu")
    tap_text("Пазаруване"); tap_text("Добави продукт"); sh("input", "text", "Hlyab"); sh("input", "keyevent", "66"); time.sleep(1)
    back()
    tap_text("Яйца"); shot(f"{prefix}14-pazaruvane")
    tap_text("Настройки"); shot(f"{prefix}15-nastroiki")
    sh("input", "swipe", "500", "1800", "500", "500"); sh("input", "swipe", "500", "1800", "500", "500")
    tap_text("Провери за нова версия"); time.sleep(4); shot(f"{prefix}16-obnovyavane")
    tap_text("Рецепти"); time.sleep(1)

run("svetla-")
sh("cmd", "uimode", "night", "yes"); time.sleep(2)
run("tamna-")
print("ГОТОВО", flush=True)
