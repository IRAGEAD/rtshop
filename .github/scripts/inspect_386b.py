#!/usr/bin/env python3
"""3.86 (카지노 칩): MineVegas Casino 의 베팅 판정 · 지급(CasinoExchange) 바이트코드 (javap -c).

python3 inspect_386b.py <packcache> <out.txt>
"""
import os, re, subprocess, sys, tempfile, zipfile

PACK, OUT = sys.argv[1], sys.argv[2]
out = open(OUT, 'w', encoding='utf-8')
jar = next((os.path.join(PACK, f) for f in sorted(os.listdir(PACK)) if 'minevegas' in f.lower() or 'roulettecasino' in f.lower()), None)
print('jar', jar, file=out)
if jar:
    z = zipfile.ZipFile(jar)
    want = [n for n in z.namelist() if re.search(r'fr/minevegas/casino/(CasinoBets|CasinoExchange|CasinoExchange\$Rule|CasinoBetRules\$Snapshot|CasinoBetRules)\.class$', n)]
    for cls in sorted(want):
        with tempfile.TemporaryDirectory() as d:
            z.extract(cls, d)
            r = subprocess.run(['javap', '-c', '-p', os.path.join(d, cls)], capture_output=True, text=True, timeout=120)
            lines = r.stdout.splitlines()
            print(f'#### {cls} ({len(lines)} lines)', file=out)
            for ln in lines[:1400]:
                print('   ' + ln[:220], file=out)
    # 설정 파일 · 기본 지급 규칙
    for n in z.namelist():
        if re.search(r'(exchange|payout|bets)[^/]*\.json$', n, re.I) and not n.startswith('assets/'):
            print('---', n, file=out)
            print(z.read(n).decode('utf-8', 'replace')[:3000], file=out)
out.close()
