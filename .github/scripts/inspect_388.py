#!/usr/bin/env python3
"""3.88 물약 개편 (N-13 ~ N-16): Kaleidoscope Cookery 의 육수 냄비(stockpot)가 한 번 끓이면 몇 그릇을 내주는가, 그릇(carrier)을 어떻게 쓰는가.

python3 inspect_388.py <packcache> <out.txt>

- 이름에 Stockpot 이 들어가는 클래스의 필드 · 메서드 (javap -p)
- 그 가운데 결과를 꺼내 주는 메서드의 바이트코드 (takeout · result · carrier · count · shrink · add 가 보이는 곳)
"""
import os, re, subprocess, sys, tempfile, zipfile

PACK, OUT = sys.argv[1], sys.argv[2]
out = open(OUT, 'w', encoding='utf-8')


def P(*a):
    print(*a, file=out)


def jar_of(*keys):
    for f in sorted(os.listdir(PACK)):
        lf = f.lower()
        if f.endswith('.jar') and all(k in lf for k in keys):
            return os.path.join(PACK, f)
    return None


def javap(z, cls, code):
    with tempfile.TemporaryDirectory() as d:
        z.extract(cls, d)
        r = subprocess.run(['javap', '-p'] + (['-c'] if code else []) + [os.path.join(d, cls)], capture_output=True, text=True, timeout=120)
        return r.stdout.splitlines()


j = jar_of('kaleidoscopecookery')
P('== jar', j)
if j:
    z = zipfile.ZipFile(j)
    names = [n for n in z.namelist() if n.endswith('.class') and 'tockpot' in n]
    P('== classes with Stockpot in the name:', len(names))
    for n in names:
        P('  ', n)
    WANT = re.compile(r'(?i)takeout|take_out|getresult|result|carrier|count|serv|bowl|finish', re.I)
    for n in names:
        if '$' in n and not n.endswith('Serializer.class'):
            continue
        try:
            sig = javap(z, n, False)
        except Exception as ex:
            P('!', n, ex)
            continue
        P('-------- ' + n)
        for ln in sig:
            P('   ' + ln)
        if 'BlockEntity' in n or 'Block.class' in n:
            try:
                code = javap(z, n, True)
            except Exception as ex:
                P('!', n, ex)
                continue
            meth, buf, hit = None, [], False
            for ln in code:
                st = ln.strip()
                if re.match(r'^(public|private|protected|static|final|synchronized|\w).*\(.*\).*;$', st) and not st.startswith(('0:', '1:')) and ln.startswith('  ') and not ln.startswith('    '):
                    if meth and hit:
                        P('  ## ' + meth)
                        for b in buf[:160]:
                            P('      ' + b)
                    meth, buf, hit = st, [], bool(WANT.search(st))
                    continue
                buf.append(st)
                if WANT.search(st):
                    hit = True
            if meth and hit:
                P('  ## ' + meth)
                for b in buf[:160]:
                    P('      ' + b)
    # 조리법 파일 하나 (육수 냄비): 결과 수(count)를 쓰는 조리법이 있는가
    P('== stockpot recipes with a result count')
    for n in z.namelist():
        if n.startswith('data/kaleidoscope_cookery/recipes/stockpot/') and n.endswith('.json'):
            t = z.read(n).decode('utf-8', 'replace')
            if '"count"' in t:
                P('  ', n, re.sub(r'\s+', ' ', t)[:400])
out.close()
