#!/usr/bin/env python3
"""3.94.6 RV-3: 구조물의 "시작 직소"가 실제 조각 안에 있는지 (No starting jigsaw … found in start pool 오류의 까닭).

쓰기: python3 .github/scripts/inspect_3946.py <packcache> <out.txt>
- 모든 jar 의 data/*/worldgen/structure/*.json 가운데 start_jigsaw_name 이 있는 것(바닐라 jigsaw) 과 fdbosses 의 세 경기장(코드에 이름이 박혀 있음)을 본다.
- start_pool 의 조각(nbt)마다 직소 블록의 name · target · pool 을 적고, 시작 이름이 든 조각이 있는지 말한다.
"""
import glob, gzip, io, json, os, struct, sys, zipfile

src, out = sys.argv[1], sys.argv[2]
lines = []


def P(*a):
    lines.append(' '.join(str(x) for x in a))


class R:
    def __init__(self, b):
        self.b = b
        self.i = 0

    def take(self, n):
        v = self.b[self.i:self.i + n]
        self.i += n
        return v

    def num(self, fmt, n):
        return struct.unpack('>' + fmt, self.take(n))[0]

    def string(self):
        return self.take(self.num('H', 2)).decode('utf-8', 'replace')

    def payload(self, t):
        if t == 1: return self.num('b', 1)
        if t == 2: return self.num('h', 2)
        if t == 3: return self.num('i', 4)
        if t == 4: return self.num('q', 8)
        if t == 5: return self.num('f', 4)
        if t == 6: return self.num('d', 8)
        if t == 7: return self.take(self.num('i', 4))
        if t == 8: return self.string()
        if t == 9:
            et = self.num('b', 1)
            n = self.num('i', 4)
            return [self.payload(et) for _ in range(n)]
        if t == 10:
            d = {}
            while True:
                tt = self.num('b', 1)
                if tt == 0: return d
                k = self.string()
                d[k] = self.payload(tt)
        if t == 11: return [self.num('i', 4) for _ in range(self.num('i', 4))]
        if t == 12: return [self.num('q', 8) for _ in range(self.num('i', 4))]
        raise ValueError('tag %d' % t)


def nbt(raw):
    try:
        raw = gzip.decompress(raw)
    except OSError:
        pass
    r = R(raw)
    t = r.num('b', 1)
    r.string()
    return r.payload(t)


def jigsaws(z, path):
    try:
        d = nbt(z.read(path))
    except Exception as e:
        return None, 'cannot read (%s)' % e
    pal = d.get('palette') or (d.get('palettes') or [[]])[0]
    js = []
    for b in d.get('blocks', []):
        st = pal[b['state']] if b['state'] < len(pal) else {}
        if st.get('Name') == 'minecraft:jigsaw':
            n = b.get('nbt', {})
            js.append((n.get('name', '?'), n.get('target', '?'), n.get('pool', '?'), tuple(b.get('pos', []))))
    return js, 'size %s, %d blocks' % (d.get('size'), len(d.get('blocks', [])))


HARD = {'fdbosses:malkuth_arena': 'fdbosses:malkuth_arena_part_1'}
for jar in sorted(glob.glob(os.path.join(src, '*.jar'))):
    try:
        z = zipfile.ZipFile(jar)
    except Exception:
        continue
    names = set(z.namelist())
    for n in sorted(names):
        parts = n.split('/')
        if len(parts) < 5 or parts[0] != 'data' or parts[2] != 'worldgen' or parts[3] != 'structure' or not n.endswith('.json'):
            continue
        try:
            j = json.loads(z.read(n).decode('utf-8', 'replace'))
        except Exception:
            continue
        sid = parts[1] + ':' + '/'.join(parts[4:])[:-5]
        start = j.get('start_jigsaw_name') or HARD.get(sid)
        pool = j.get('start_pool')
        if not start or not isinstance(pool, str):
            if parts[1] != 'fdbosses':
                continue
        P('=' * 90)
        P('STRUCTURE', sid, '(' + os.path.basename(jar) + ')', 'type', j.get('type'), 'start_jigsaw_name', start, 'start_pool', pool)
        P(json.dumps(j, ensure_ascii=False)[:900])
        if not isinstance(pool, str):
            continue
        pns, pp = pool.split(':', 1) if ':' in pool else ('minecraft', pool)
        pfile = 'data/%s/worldgen/template_pool/%s.json' % (pns, pp)
        if pfile not in names:
            P('  !! start pool file not in this jar:', pfile)
            continue
        pj = json.loads(z.read(pfile).decode('utf-8', 'replace'))
        P('  POOL', pool, json.dumps(pj, ensure_ascii=False)[:700])
        found = False
        for el in pj.get('elements', []):
            e = el.get('element', {})
            locs = [e.get('location')] if e.get('location') else [x.get('location') for x in e.get('elements', []) if isinstance(x, dict)]
            for loc in locs:
                if not loc:
                    P('    element without a location:', json.dumps(e)[:200])
                    continue
                lns, lp = loc.split(':', 1) if ':' in loc else ('minecraft', loc)
                f = 'data/%s/structures/%s.nbt' % (lns, lp)
                if f not in names:
                    P('    !! piece file not in this jar:', f)
                    continue
                js, info = jigsaws(z, f)
                P('    PIECE', loc, info)
                for name, target, tpool, pos in js or []:
                    P('       jigsaw name=%s target=%s pool=%s at %s' % (name, target, tpool, pos))
                    if start and name == start:
                        found = True
        if start:
            P('  ==>', 'OK: the start jigsaw is in a start piece' if found else '!! NO start piece has a jigsaw named ' + start)
        # 같은 이름 공간의 다른 조각에 그 이름이 있는가
        if start and not found:
            for f in sorted(names):
                if f.startswith('data/%s/structures/' % parts[1]) and f.endswith('.nbt'):
                    js, info = jigsaws(z, f)
                    hit = [x for x in (js or []) if x[0] == start or x[1] == start]
                    if hit:
                        P('     (found in', f, ':', hit[:4], ')')
with open(out, 'w', encoding='utf-8') as o:
    o.write('\n'.join(lines) + '\n')
print('\n'.join(lines[:60]))
