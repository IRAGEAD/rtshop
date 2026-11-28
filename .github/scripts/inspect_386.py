#!/usr/bin/env python3
"""3.86 (카지노 칩 · 환전소 M-50 · M-57): 카지노 모드(roulettecasino · casinodeco · minevegas)의 칩 · 동전 아이템, 조합법, 게임이 칩을 어떻게 받는지 글로 적는다.

python3 inspect_386.py <packcache> <out.txt>
"""
import json
import os
import re
import subprocess
import sys
import tempfile
import zipfile

PACK, OUT = sys.argv[1], sys.argv[2]
jars = sorted(os.path.join(PACK, f) for f in os.listdir(PACK) if f.endswith('.jar'))
out = open(OUT, 'w', encoding='utf-8')


def w(*a):
    print(*a, file=out)
    out.flush()


def javap(j, cls, opts=('-p',), grep=None, head=200):
    with tempfile.TemporaryDirectory() as d:
        z = zipfile.ZipFile(j)
        try:
            z.extract(cls, d)
        except Exception as e:
            w(f'#### {cls}: extract failed {e}')
            return
        r = subprocess.run(['javap', *opts, os.path.join(d, cls)], capture_output=True, text=True, timeout=120)
        lines = r.stdout.splitlines()
        w(f'#### {cls} ({len(lines)} lines)')
        n = 0
        for ln in lines:
            if grep is None or re.search(grep, ln):
                w('   ' + ln[:300])
                n += 1
                if n >= head:
                    w('   ...')
                    break


WORDS = ('casino', 'roulette', 'vegas', 'poker', 'blackjack', 'slot')
for j in jars:
    b = os.path.basename(j).lower()
    if not any(x in b for x in WORDS):
        continue
    w('=' * 100)
    w('jar', os.path.basename(j))
    z = zipfile.ZipFile(j)
    ns = z.namelist()
    mods = [n for n in ns if n.endswith('mods.toml')]
    for m in mods:
        txt = z.read(m).decode('utf-8', 'replace')
        w('-- mods.toml modId:', re.findall(r'modId\s*=\s*"([^"]+)"', txt), 'version:', re.findall(r'version\s*=\s*"([^"]+)"', txt)[:2])
    namespaces = sorted({n.split('/')[1] for n in ns if n.startswith('assets/') and n.count('/') > 2})
    w('-- asset namespaces:', namespaces)
    for nsp in namespaces:
        items = sorted(n.split('/')[-1][:-5] for n in ns if n.startswith(f'assets/{nsp}/models/item/') and n.endswith('.json'))
        w(f'-- item models ({nsp}, {len(items)}):', ', '.join(items)[:4000])
        for lang in ('ko_kr', 'en_us'):
            p = f'assets/{nsp}/lang/{lang}.json'
            if p in ns:
                try:
                    d = json.loads(z.read(p).decode('utf-8', 'replace'))
                except Exception as e:
                    w(f'   lang {lang} unreadable {e}')
                    continue
                hit = {k: v for k, v in d.items() if re.search(r'chip|coin|token|money|cash|exchange|bet|wallet|credit|칩|코인|토큰|환전', k + ' ' + str(v), re.I)}
                w(f'   lang {lang}: {len(d)} keys; chip/coin/exchange keys ({len(hit)}):')
                for k, v in list(hit.items())[:80]:
                    w('     ', k, '=', str(v)[:160])
    recipes = [n for n in ns if '/recipes/' in n and n.endswith('.json')]
    w(f'-- recipes ({len(recipes)}):')
    for r in recipes[:120]:
        txt = z.read(r).decode('utf-8', 'replace')
        if re.search(r'chip|coin|token', r + txt, re.I):
            w('   ', r, re.sub(r'\s+', ' ', txt)[:400])
    tags = [n for n in ns if '/tags/' in n and n.endswith('.json')]
    for t in tags[:60]:
        w('   tag', t, re.sub(r'\s+', ' ', z.read(t).decode('utf-8', 'replace'))[:300])
    classes = [n for n in ns if n.endswith('.class')]
    w(f'-- classes ({len(classes)}); names with chip/coin/money/bet/token/exchange/balance:')
    hits = [c for c in classes if re.search(r'chip|coin|money|bet|token|exchange|balance|wallet|cash|credit', c, re.I)]
    for c in hits[:80]:
        w('   ', c)
    for c in hits[:25]:
        if '$' in c:
            continue
        javap(j, c, ('-p',), grep=r'public|static|class|interface|Item|chip|Chip|coin|Coin', head=60)
    # 칩을 받는 곳: 문자열에 chip 이 나오는 클래스
    w('-- classes whose constant pool mentions chip/coin (first 40):')
    seen = 0
    for c in classes:
        try:
            data = z.read(c)
        except Exception:
            continue
        if re.search(rb'chip|Chip|coin|Coin', data):
            w('   ', c)
            seen += 1
            if seen >= 40:
                break
out.close()
