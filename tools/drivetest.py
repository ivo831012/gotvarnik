#!/usr/bin/env python3
"""Проверка с фалшивия Drive (fakedrive.py на :8000): 160 документа със снимки.
   Свързва папката, превърта, отваря 40 рецепти, следи за срив и памет, изтрива 20 в „Drive“ и обновява."""
import os, re, subprocess, sys, time, urllib.request

OUT = sys.argv[1] if len(sys.argv) > 1 else "screens"
os.makedirs(OUT, exist_ok=True)
PKG = "bg.anastasov.gotvarnik"
BASE = "http://10.0.2.2:8000"
LINK = "https://drive.google.com/drive/folders/fakeFolder1234567890"
BANICA = os.path.join(os.path.dirname(os.path.abspath(__file__)), "banica.txt")
problems = []

def sh(*a):
    return subprocess.run(["adb", "shell", *a], capture_output=True, text=True).stdout

def shot(name):
    time.sleep(1.0)
    with open(f"{OUT}/{name}.png", "wb") as f:
        f.write(subprocess.run(["adb", "exec-out", "screencap", "-p"], capture_output=True).stdout)
    print("снимка", name, flush=True)

def nodes(_again=True):
    sh("uiautomator", "dump", "/sdcard/u.xml")
    xml = sh("cat", "/sdcard/u.xml")
    out = []
    for m in re.finditer(r'<node [^>]*>', xml):
        n = m.group(0)
        t = re.search(r'text="([^"]*)"', n); b = re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', n)
        if t and b and t.group(1): out.append((t.group(1), tuple(map(int, b.groups()))))
    # прозорецът „... isn't responding“ на емулатора (не е от приложението) – махаме го
    if _again and any("isn't responding" in t for t, _ in out):
        print("(емулатор: системен прозорец „isn't responding“ – натискам Wait)", flush=True)
        for t, b in out:
            if t == "Wait": tap_b(b)
        time.sleep(2)
        return nodes(False)
    return out

def find(txt, exact=False):
    for t, b in nodes():
        if (t == txt) if exact else (txt in t): return b
    return None

def tap_b(b):
    sh("input", "tap", str((b[0] + b[2]) // 2), str((b[1] + b[3]) // 2)); time.sleep(1.2)

def tap_text(txt):
    for _ in range(3):
        b = find(txt)
        if b: tap_b(b); return True
        time.sleep(1.5)
    print("НЕ НАМЕРИХ:", txt, flush=True); return False

def back(): sh("input", "keyevent", "4"); time.sleep(1.0)
def alive(): return sh("pidof", PKG).strip() != ""
def scroll(dy=900): sh("input", "swipe", "540", "1900", "540", str(1900 - dy), "500"); time.sleep(1.5)

def wait_for(pred, sec):
    t0 = time.time()
    while time.time() - t0 < sec:
        r = pred()
        if r: return r
        time.sleep(1)
    return None

def launch():
    sh("am", "start", "-n", f"{PKG}/.MainActivity", "--es", "drive_base", BASE); time.sleep(5)

def share(text):
    subprocess.run(["adb", "shell", f'am start -a android.intent.action.SEND -t text/plain -n {PKG}/.MainActivity --es android.intent.extra.TEXT "{text}"'])

def mem():
    m = re.search(r"TOTAL PSS:\s*(\d+)", sh("dumpsys", "meminfo", PKG)) or re.search(r"TOTAL\s+(\d+)", sh("dumpsys", "meminfo", PKG))
    return int(m.group(1)) // 1024 if m else -1

def fake(path):
    return urllib.request.urlopen("http://127.0.0.1:8000" + path, timeout=10).read().decode()

def check(what):
    if not alive():
        problems.append("СРИВ след: " + what); print("!!! приложението не работи след:", what, flush=True)
        launch()

time.sleep(20); sh("input", "keyevent", "3"); time.sleep(5); nodes()
sh("pm", "clear", PKG)
sh("pm", "grant", PKG, "android.permission.POST_NOTIFICATIONS")
subprocess.run(["adb", "logcat", "-c"])
launch(); shot("d01-nachalo")

# моя рецепта (локална)
subprocess.run(["adb", "push", BANICA, "/data/local/tmp/r.txt"], capture_output=True)
subprocess.run(["adb", "shell", f'am start -a android.intent.action.SEND -t text/plain -n {PKG}/.MainActivity --es android.intent.extra.TEXT "$(cat /data/local/tmp/r.txt)"'])
time.sleep(4); back(); time.sleep(1)

# свързване на папката – само списъкът
t0 = time.time()
share(LINK)
ok = wait_for(lambda: find("Тест 00"), 60)
print(f"СПИСЪК: {'да' if ok else 'НЕ'} за {time.time() - t0:.1f} s", flush=True)
if not ok: problems.append("списъкът не се появи")
time.sleep(4); shot("d02-spisak")
hdr = [t for t, _ in nodes() if t.startswith("Рецепти · ")]
print("заглавие:", hdr, flush=True)
check("свързване")

# превъртане надолу по целия списък (малките снимки се теглят, докато се показват)
for k in range(12):
    scroll(1200)
    if k in (1, 6): shot(f"d03-skrol{k}")
check("превъртане")
print("памет след превъртане:", mem(), "MB", flush=True)
for k in range(14): scroll(-1400)
time.sleep(2)

# отваряне на рецепти една по една
opened, loaded, failed = set(), 0, 0
t_open = []
rounds = 0
while len(opened) < 45 and rounds < 140:
    rounds += 1
    vis = [(t, b) for t, b in nodes() if re.fullmatch(r"Тест \d{3} .+", t) and t not in opened and b[1] > 300 and b[3] < 2250]
    if not vis:
        scroll(700); continue
    t, b = vis[0]
    opened.add(t)
    s0 = time.time(); tap_b(b)
    st = wait_for(lambda: "ok" if find("Продукти ·") and not find("Зареждам рецептата") else ("err" if find("Опитай пак") else None), 30)
    t_open.append(time.time() - s0)
    if st == "ok": loaded += 1
    else: failed += 1; print("не се зареди:", t, st, flush=True)
    n = len(opened)
    if n in (1, 7, 40) or st != "ok":
        shot(f"d04-recepta-{n:02d}")
        if n == 7:
            scroll(1100)
            shot(f"d04-recepta-{n:02d}-snimki"); scroll(-1100)
    check("отваряне на " + t)
    back(); time.sleep(0.5)
print(f"ОТВОРЕНИ: {len(opened)}, заредени {loaded}, неуспешни {failed}; време средно {sum(t_open) / max(1, len(t_open)):.1f} s, най-бавно {max(t_open or [0]):.1f} s", flush=True)
print("памет след отварянето:", mem(), "MB", flush=True)

# пак отворена рецепта – от кеша, без мрежа
shot("d05-spisak-sled")

# „Изтриваме“ 20 документа в Drive и рестартираме: списъкът трябва да ги махне
print(fake("/_delete?n=20"), flush=True)
sh("am", "force-stop", PKG); time.sleep(1)
launch()
gone = wait_for(lambda: [t for t, _ in nodes() if t.startswith("Рецепти · ")], 30)
print("след изтриване в Drive:", gone, flush=True)
time.sleep(3); shot("d06-sled-iztrivane")
check("рестарт")

# грешката (документ 13 връща 500) – „Опитай пак“
for k in range(3):
    b = find("Тест 013")
    if b: break
    scroll(600)
if b:
    tap_b(b); time.sleep(4); shot("d07-greshka"); back()

crash = subprocess.run(["adb", "logcat", "-d", "-b", "crash"], capture_output=True, text=True).stdout
fatal = [l for l in crash.splitlines() if "FATAL" in l or "OutOfMemory" in l]
print("СРИВОВЕ в logcat:", len(fatal), flush=True)
for l in fatal[:10]: print("  ", l, flush=True)
print("ПРОБЛЕМИ:", problems or "няма", flush=True)
print("ГОТОВО", flush=True)
