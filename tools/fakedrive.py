#!/usr/bin/env python3
"""Фалшив Google Drive за проверката: папка със 160 измислени рецепти (Google Docs със снимки 0,3–3,6 MB).
   fakedrive.py [порт]   ·   /_delete?n=20 – „изтрива“ последните 20 документа."""
import base64, io, random, re, sys, threading
from http.server import ThreadingHTTPServer, BaseHTTPRequestHandler
from PIL import Image, ImageDraw

N = 160
random.seed(7)
DISHES = ["Мусака", "Баница", "Таратор", "Кюфтета", "Палачинки", "Боб чорба", "Шопска салата", "Сарми", "Гювеч", "Тиквеник",
          "Кекс", "Пълнени чушки", "Кавърма", "Леща", "Мекици", "Яхния", "Торта", "Пица", "Киш", "Супа топчета"]
CATS = ["Основни", "Тестени", "Супи", "Салати", "Десерти", "Закуски"]
alive = N

def photo(w, h, seed, q):
    """Шарена снимка с шум – компресира се зле, затова е голяма като истинска."""
    rnd = random.Random(seed)
    im = Image.new("RGB", (w, h), (rnd.randint(80, 220), rnd.randint(60, 180), rnd.randint(40, 140)))
    d = ImageDraw.Draw(im)
    for _ in range(60):
        x, y = rnd.randint(0, w), rnd.randint(0, h); r = rnd.randint(w // 30, w // 6)
        d.ellipse([x - r, y - r, x + r, y + r], fill=(rnd.randint(0, 255), rnd.randint(0, 255), rnd.randint(0, 255)))
    noise = Image.effect_noise((w, h), 60).convert("RGB")
    im = Image.blend(im, noise, 0.35)
    b = io.BytesIO(); im.save(b, "JPEG", quality=q); return b.getvalue()

print("правя снимките…", flush=True)
IMGS = [photo(2400, 1800, 1, 85), photo(1800, 1350, 2, 82), photo(1200, 900, 3, 80), photo(900, 675, 4, 80)]
B64 = [base64.b64encode(x).decode() for x in IMGS]
print("снимки:", [len(x) // 1024 for x in IMGS], "KB", flush=True)

def title(i): return f"Тест {i:03d} {DISHES[i % len(DISHES)]}"
def did(i): return f"fakeDoc{i:03d}xxxxxxxxxx"

def images_of(i):
    if i % 10 == 0: return []                 # стари рецепти без снимки
    if i % 7 == 0: return [0, 1, 2]           # ~3,6 MB
    if i % 3 == 0: return [1]
    if i % 2 == 0: return [2, 3]
    return [3]                                # ~0,3 MB

def doc_html(i):
    t = title(i); im = images_of(i)
    img = lambda k: f'<p><span style="overflow:hidden"><img alt="" src="data:image/jpeg;base64,{B64[k]}" style="width:600px"></span></p>'
    ings = [f"{random.Random(i*31+k).randint(1, 9)*50} г продукт {k + 1}" for k in range(6 + i % 5)]
    steps = [f"Стъпка {k + 1}: правим нещо с продуктите за {t.lower()} и чакаме {5 + k} мин." for k in range(4 + i % 4)]
    out = [f'<html><head><meta content="text/html; charset=UTF-8" http-equiv="content-type"><style>.c1{{color:#000}} li{{margin:0}}</style></head><body class="c1">',
           f'<h1 class="c2"><span>{t}</span></h1>']
    if im: out.append(img(im[0]))
    out.append(f'<ul><li><span class="c3">Порции:</span><span> {2 + i % 5}</span></li><li><span class="c3">Време за подготовка:</span><span> {15 + i % 40} мин</span></li>'
               f'<li><span class="c3">Калории:</span><span> {200 + i * 3} kcal</span></li></ul>')
    out.append('<h2><span>Необходими продукти</span></h2><ul>' + "".join(f"<li><span>{x}</span></li>" for x in ings) + "</ul>")
    out.append('<h2><span>Начин на приготвяне</span></h2><ol>' + "".join(f"<li><span>{x}</span></li>" for x in steps) + "</ol>")
    out.append('<h2><span>Бележки</span></h2><p><span>Сервира се топло.</span></p>')
    if len(im) > 1:
        out.append('<h1><span>Снимки</span></h1>' + "".join(img(k) for k in im[1:]))
    out.append(f'<p><span>Източник: тест</span></p><p><span>Категории: {CATS[i % len(CATS)]}</span></p></body></html>')
    return "".join(out).encode()

def folder_html():
    rows = []
    for i in range(1, alive + 1):
        rows.append(f'<div class="flip-entry" id="entry-{did(i)}" tabindex="0" role="link"><div class="flip-entry-info">'
                    f'<a href="https://docs.google.com/document/d/{did(i)}/edit?usp=drivesdk" target="_blank">'
                    f'<div class="flip-entry-list-icon"></div><div class="flip-entry-title">{title(i)}</div>'
                    f'<div class="flip-entry-last-modified"><div>{1 + i % 28} ное.</div></div></a></div></div>')
    return (f'<html><head><title>Рецепти – Google Drive</title></head><body><div class="flip-entries">{"".join(rows)}</div></body></html>').encode()

THUMBS = {}
def thumb(i):
    if i not in THUMBS:
        THUMBS[i] = photo(400, 300, 100 + i, 70)
    return THUMBS[i]

class H(BaseHTTPRequestHandler):
    protocol_version = "HTTP/1.1"
    def log_message(self, *a): pass
    def send(self, code, ctype, body):
        self.send_response(code); self.send_header("Content-Type", ctype); self.send_header("Content-Length", str(len(body))); self.end_headers()
        self.wfile.write(body)
    def do_GET(self):
        global alive
        p = self.path
        try:
            if p.startswith("/_delete"):
                n = int(re.search(r"n=(\d+)", p).group(1)); alive = max(0, alive - n)
                return self.send(200, "text/plain", f"alive={alive}".encode())
            if p.startswith("/embeddedfolderview"):
                return self.send(200, "text/html; charset=utf-8", folder_html())
            m = re.match(r"/document/d/fakeDoc(\d+)x+/export\?format=(\w+)", p)
            if m:
                i = int(m.group(1))
                if i > alive: return self.send(404, "text/html", b"gone")
                if i == 13: return self.send(500, "text/html", b"boom")   # грешка – да се види „Опитай пак“
                if m.group(2) == "html": return self.send(200, "text/html; charset=utf-8", doc_html(i))
                return self.send(200, "text/plain; charset=utf-8", re.sub(rb"<[^>]+>", b"\n", re.sub(rb'<img[^>]*>', b"", doc_html(i))))
            m = re.match(r"/thumbnail\?id=fakeDoc(\d+)", p)
            if m:
                i = int(m.group(1))
                if not images_of(i): return self.send(404, "text/html", b"no")
                return self.send(200, "image/jpeg", thumb(i))
            self.send(404, "text/plain", b"?")
        except (BrokenPipeError, ConnectionResetError):
            pass

port = int(sys.argv[1]) if len(sys.argv) > 1 else 8000
sizes = sorted(len(doc_html(i)) for i in range(1, N + 1))
print(f"документи: {N}, размер {sizes[0] // 1024} KB – {sizes[-1] // 1024} KB, общо {sum(sizes) // 1024 // 1024} MB", flush=True)
print(f"слушам на :{port}", flush=True)
ThreadingHTTPServer(("0.0.0.0", port), H).serve_forever()
