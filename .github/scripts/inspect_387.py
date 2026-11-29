#!/usr/bin/env python3
"""3.87 (요리사 포션 · 요리사 음식 표시 · 요리사 퀘스트): 요리 모드가 완성된 음식을 사람에게 어떻게 건네는지.

python3 inspect_387.py <packcache> <out.txt>

- Kaleidoscope Cookery: 조리 기구 블록 클래스와 그 안에서 아이템을 사람에게 주는 곳(Inventory.add · giveItemToPlayer · 제작 이벤트),
  조리법 폴더별 수와 재료가 적은 조리법 몇 개, 블록 · 아이템 이름(ko_kr / en_us)
- Farmer's Delight: 조리 냄비 결과 칸이 제작 이벤트(firePlayerCraftingEvent)를 부르는지, 냄비에서 음식을 꺼내 주는 메서드
- Iron's Spells: 마나 관련 효과 (MobEffectRegistry)
"""
import json, os, re, subprocess, sys, tempfile, zipfile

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


def javap(z, cls, code=True):
    with tempfile.TemporaryDirectory() as d:
        z.extract(cls, d)
        args = ['javap', '-p'] + (['-c'] if code else []) + [os.path.join(d, cls)]
        r = subprocess.run(args, capture_output=True, text=True, timeout=120)
        return r.stdout.splitlines()


GIVE = re.compile(r'giveItemToPlayer|m_36054_|m_36356_|firePlayerCraftingEvent|firePlayerSmeltedEvent|m_19998_|m_36176_|popResource|m_49840_')


def who_gives(z, classes, limit=4000):
    """클래스마다 아이템을 건네는 호출이 있는 메서드 이름."""
    for cls in classes:
        try:
            lines = javap(z, cls)
        except Exception as e:
            P('  !', cls, e)
            continue
        method = None
        hits = []
        for ln in lines[:limit]:
            s = ln.strip()
            if s and not s[0].isdigit() and '(' in s and s.endswith(';'):
                method = s
            m = GIVE.search(s)
            if m and method:
                hits.append((method, s))
        if hits:
            P('##', cls)
            seen = set()
            for mth, s in hits:
                key = (mth, s.split('//')[-1].strip())
                if key in seen:
                    continue
                seen.add(key)
                P('   ', mth[:160])
                P('       ', s[:200])


# ---------------------------------------------------------------- Kaleidoscope Cookery
kc = jar_of('kaleidoscope')
P('KC jar', kc)
if kc:
    z = zipfile.ZipFile(kc)
    names = z.namelist()
    ns = sorted({n.split('/')[1] for n in names if n.startswith('data/') and n.count('/') > 2})
    P('data namespaces', ns)
    rec = [n for n in names if re.match(r'data/[^/]+/recipes?/.*\.json$', n)]
    from collections import Counter
    c = Counter('/'.join(n.split('/')[2:-1]) for n in rec)
    P('recipe folders', dict(sorted(c.items())))
    types = Counter()
    small = []
    for n in rec:
        try:
            j = json.loads(z.read(n))
        except Exception:
            continue
        t = j.get('type', '')
        types[t] += 1
        ings = j.get('ingredients') or j.get('ingredient') or []
        if isinstance(ings, list) and 1 <= len(ings) <= 3 and ('pot' in t or 'stockpot' in t or 'steamer' in t or 'frying' in t or 'board' in t):
            small.append((n, json.dumps(j, ensure_ascii=False)[:500]))
    P('recipe types', dict(types.most_common()))
    P('---- small cooking recipes (<= 3 ingredients)')
    for n, s in small[:60]:
        P(n)
        P('   ', s)
    # 이름
    for lang in ('ko_kr', 'en_us'):
        ln = [n for n in names if n.endswith('lang/%s.json' % lang)]
        for n in ln:
            try:
                j = json.loads(z.read(n))
            except Exception:
                continue
            P('---- lang', n, len(j))
            for k, v in j.items():
                if k.startswith('block.') or k.startswith('item.'):
                    P('   ', k, '=', v)
    blocks = sorted(n for n in names if n.endswith('.class') and re.search(r'/block/[^$]*\.class$', n))
    P('---- block classes', len(blocks))
    for b in blocks:
        P('   ', b)
    P('---- who gives items (block / blockentity / item / util / event)')
    cand = [n for n in names if n.endswith('.class') and re.search(r'/(block|blockentity|block/entity|item|util|event|handler)/', n)]
    who_gives(z, cand)

# ---------------------------------------------------------------- Farmer's Delight
fd = jar_of('farmersdelight') or jar_of('farmers', 'delight')
P()
P('FD jar', fd)
if fd:
    z = zipfile.ZipFile(fd)
    names = z.namelist()
    for cls in names:
        if re.search(r'(CookingPotResultSlot|CookingPotMenu)\.class$', cls):
            lines = javap(z, cls)
            P('####', cls, len(lines))
            for ln in lines[:500]:
                P('   ', ln[:200])
    cand = [n for n in names if n.endswith('.class') and re.search(r'/(block|blockentity|block/entity|item|utility|common/block)/', n)]
    who_gives(z, cand)

# ---------------------------------------------------------------- Iron's Spells
ir = jar_of('irons_spellbooks') or jar_of('irons')
P()
P('Irons jar', ir)
if ir:
    z = zipfile.ZipFile(ir)
    for cls in z.namelist():
        if re.search(r'registries/MobEffectRegistry\.class$', cls):
            for ln in javap(z, cls, code=False)[:200]:
                P('   ', ln[:200])
    for n in z.namelist():
        if n.endswith('lang/en_us.json'):
            j = json.loads(z.read(n))
            for k, v in j.items():
                if 'mana' in k.lower() and (k.startswith('effect.') or k.startswith('item.')):
                    P('   ', k, '=', v)
out.close()
