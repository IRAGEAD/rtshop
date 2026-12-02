"""3.94.8 (EC-1) 경제 점검 준비: 모드 jar 에서
 1) 주어진 낱말이 들어간 조합법 JSON (재료 쪽이든 결과 쪽이든) 을 모두 적고,
 2) 이름에 주어진 낱말이 들어간 모드 jar 의 구성(mods.toml · 설정 · 언어 · 클래스 목록)을 적는다.
쓰는 법: inspect_3948.py <jar 폴더> <출력 파일> <조합법 낱말,...> <모드 낱말,...>
"""
import json, os, sys, zipfile, glob, subprocess, tempfile

jars_dir, out_path = sys.argv[1], sys.argv[2]
words = [w for w in sys.argv[3].split(",") if w]
mods = [m for m in sys.argv[4].split(",") if m] if len(sys.argv) > 4 else []
out = []
for jar in sorted(glob.glob(os.path.join(jars_dir, "*.jar"))):
    try:
        z = zipfile.ZipFile(jar)
    except Exception:
        continue
    base = os.path.basename(jar)
    for n in z.namelist():
        if not n.startswith("data/") or "/recipes/" not in n or not n.endswith(".json"):
            continue
        try:
            txt = z.read(n).decode("utf-8", "replace")
        except Exception:
            continue
        hit = [w for w in words if w in txt]
        if hit:
            out.append("######## recipe %s | %s | %s\n%s" % (base, n, ",".join(hit), txt[:2500]))
    low = base.lower()
    if any(m in low for m in mods):
        out.append("######## MOD %s" % base)
        names = z.namelist()
        try:
            out.append(z.read("META-INF/mods.toml").decode("utf-8", "replace")[:3000])
        except Exception:
            pass
        out.append("---- files (no png/ogg)")
        out.extend([n for n in names if not n.endswith((".png", ".ogg"))][:400])
        for n in names:
            if n.endswith((".json", ".toml", ".cfg", ".properties", ".mcmeta")) and ("lang/en_us" in n or "lang/ko_kr" in n or "config" in n.lower() or "default" in n.lower() or "/data/" in ("/" + n) and "recipes" not in n):
                try:
                    out.append("---- %s\n%s" % (n, z.read(n).decode("utf-8", "replace")[:6000]))
                except Exception:
                    pass
        tmp = tempfile.mkdtemp()
        classes = [n for n in names if n.endswith(".class")]
        for c in classes:
            try:
                z.extract(c, tmp)
            except Exception:
                pass
        for c in classes[:120]:
            try:
                sig = subprocess.run(["javap", "-p", os.path.join(tmp, c)], capture_output=True, text=True, timeout=30).stdout
                out.append("---- sig %s\n%s" % (c, sig[:4000]))
            except Exception as e:
                out.append("---- sig %s failed %s" % (c, e))
        for c in classes:
            if "$" in c:
                continue
            try:
                code = subprocess.run(["javap", "-p", "-c", "-constants", os.path.join(tmp, c)], capture_output=True, text=True, timeout=30).stdout
                keep = [l for l in code.splitlines() if ("ldc" in l or "Method" in l or "Field" in l or l.strip().startswith(("public", "private", "protected", "static")))]
                out.append("---- code %s\n%s" % (c, "\n".join(keep[:600])))
            except Exception as e:
                out.append("---- code %s failed %s" % (c, e))
open(out_path, "w").write("\n".join(out) if out else "nothing found")
print("lines", len(out))
