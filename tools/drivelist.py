#!/usr/bin/env python3
"""Списък на споделена папка в Drive (както го чете приложението). Печата само бройки.
   drivelist.py <id на папката> <изход.tsv> [base]"""
import html, re, sys, time, urllib.request

def get(url):
    req = urllib.request.Request(url, headers={"User-Agent": "Mozilla/5.0 (Linux; Android) Gotvarnik"})
    with urllib.request.urlopen(req, timeout=30) as r:
        return r.status, r.headers.get("Content-Type", ""), r.read()

def listing(fid, base):
    _, _, b = get(f"{base}/embeddedfolderview?id={fid}")
    h = b.decode("utf-8", "replace")
    out = []
    for ch in h.split('class="flip-entry"')[1:]:
        m = re.search(r'id="entry-([\w-]+)"', ch)
        if not m: continue
        href = (re.search(r'href="([^"]+)"', ch) or [None, ""])[1]
        kind = "folder" if "/folders/" in href else "doc" if "/document/" in href else "file"
        out.append((m.group(1), kind))
    return out, len(h)

fid, dst = sys.argv[1], sys.argv[2]
base = sys.argv[3] if len(sys.argv) > 3 else "https://drive.google.com"
t0 = time.time()
items, size = listing(fid, base)
print(f"списък: {len(items)} записа, HTML {size // 1024} KB, {time.time() - t0:.1f} s")
sub = [i for i, k in items if k == "folder"]
all_ = [x for x in items if x[1] != "folder"]
for s in sub[:10]:
    all_ += [x for x in listing(s, base)[0] if x[1] != "folder"]
print(f"документи: {sum(1 for _, k in all_ if k == 'doc')}, файлове: {sum(1 for _, k in all_ if k == 'file')}, подпапки: {len(sub)}")
with open(dst, "w") as f:
    f.write("".join(f"{i}\t{k}\n" for i, k in all_))
# малките снимки за списъка
okn = 0; types = set()
for i, k in all_[:8]:
    try:
        st, ct, b = get(f"{base}/thumbnail?id={i}&sz=w400")
        if ct.startswith("image/"): okn += 1
        types.add(f"{st} {ct.split(';')[0]} {len(b) // 1024}KB")
    except Exception as e:
        types.add(type(e).__name__ + " " + str(getattr(e, "code", "")))
print(f"малки снимки: {okn} от {min(8, len(all_))} са снимки; {sorted(types)}")
