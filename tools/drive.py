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

def share_text(text):
    subprocess.run(["adb", "shell", "am", "start", "-a", "android.intent.action.SEND", "-t", "text/plain",
                    "-n", f"{PKG}/.MainActivity", "--es", "android.intent.extra.TEXT", text.replace(" ", "\\ ").replace("\n", "\\n")
                    .replace("(", "\\(").replace(")", "\\)").replace("'", "\\'").replace('"', '\\"').replace("&", "\\&").replace(";", "\;")])
    time.sleep(4)

BANICA = open(os.path.join(os.path.dirname(__file__), "banica.txt"), encoding="utf-8").read()
KARFIOL = open(os.path.join(os.path.dirname(__file__), "karfiol.txt"), encoding="utf-8").read()

def run(prefix):
    sh("pm", "clear", PKG)
    sh("am", "start", "-n", f"{PKG}/.MainActivity"); time.sleep(6)
    shot(f"{prefix}01-onboarding")
    tap_text("Папка в Google Drive"); tap_text("Напред"); shot(f"{prefix}02-papka")
    sh("input", "keyevent", "4"); time.sleep(1)
    share_text(BANICA); shot(f"{prefix}03-recepta")
    tap_text("Приготвяне"); shot(f"{prefix}04-stapki")
    tap_text("За пазаруване"); shot(f"{prefix}05-v-spisaka")
    tap_text("Готвя"); shot(f"{prefix}06-gotvya")
    tap_text("Следваща стъпка"); shot(f"{prefix}07-gotvya2")
    sh("input", "keyevent", "4"); time.sleep(1)
    tap_text("Назад", 0) if False else None
    share_text(KARFIOL); tap_text("За пазаруване")
    sh("input", "keyevent", "4"); time.sleep(1.5); shot(f"{prefix}08-nachalo")
    tap_text("Пазаруване"); shot(f"{prefix}09-pazaruvane")
    tap_text("Яйца"); tap_text("Сирене"); shot(f"{prefix}10-otmetki")
    tap_text("Настройки"); shot(f"{prefix}11-nastroiki")
    tap_text("Рецепти"); time.sleep(1); tap_text("Баница"); tap_text("Сподели", 0) or None
    sh("input", "keyevent", "4"); time.sleep(1)

run("svetla-")
sh("cmd", "uimode", "night", "yes"); time.sleep(2)
run("tamna-")
print("ГОТОВО", flush=True)
