#!/usr/bin/env python3
"""생활 직업 시간당 수익 추정 (3.87 최종 점검, 사용자 11-29 11:26): python3 tools/audit/income_387.py <export 폴더> <rtshop-config 폴더>

가격은 모드팩 전체 CI 가 내보낸 가격표(export/*.txt)와 설정(rtshop-config)에서 읽는다. 작업 속도는 docs/balance_review.md 11-1 과 같은 가정.
서버의 실제 기록이 아니라 추정이다 — 실제 값은 서버를 1~2주 돌린 뒤 /rtshop export 의 income.txt (직업별 수입 기록)로 본다.
"""
import json, os, sys

EX, CFG = sys.argv[1], sys.argv[2]


def rows(name):
    out = {}
    p = os.path.join(EX, name + '.txt')
    if not os.path.exists(p):
        return out
    for line in open(p, encoding='utf-8'):
        if line.startswith('#') or '|' not in line:
            continue
        c = [x.strip() for x in line.split('|')]
        key = c[0].split(' {')[0]
        try:
            buy = float(c[1]) if c[1] not in ('-', '') else None
            sell = float(c[2]) if c[2] not in ('-', '') else None
        except ValueError:
            continue
        out.setdefault(key, (buy, sell, c[3] if len(c) > 3 else ''))
        if '{rtshop_seed' in c[0] or 'rtshop.seed.named' in c[0]:
            out[key + '#seed'] = (buy, sell, c[3])
    return out


jobs = json.load(open(os.path.join(CFG, 'jobs.json'), encoding='utf-8'))['jobs']
J = {j: (jobs[j] if isinstance(jobs, dict) else next(x for x in jobs if x.get('id') == j)).get('params', {}) for j in ('farmer', 'fisher', 'miner', 'cook')}
farming = json.load(open(os.path.join(CFG, 'farming.json'), encoding='utf-8'))
pricing = json.load(open(os.path.join(CFG, 'pricing.json'), encoding='utf-8'))
restaurant = json.load(open(os.path.join(CFG, 'restaurant.json'), encoding='utf-8'))
R = []


def out(*a):
    R.append(' '.join(str(x) for x in a))


def man(v):
    return f'{v / 10000:.1f}만'


# ---------------------------------------------------------------- 농부
farmer = rows('farmer')
ch, mu = farming['starChances'], farming['starMultipliers']
ch = [c / sum(ch) for c in ch]
avg = sum(c * m for c, m in zip(ch, mu))
up = J['farmer'].get('starUp', 0)
ch2 = [ch[0] * (1 - up), ch[0] * up + ch[1] * (1 - up), ch[1] * up + ch[2]]
avg2 = sum(c * m for c, m in zip(ch2, mu))
extra = J['farmer'].get('extraHarvest', 0)
CROPS = [('minecraft:wheat', 'minecraft:wheat_seeds', 1.0, '밀'), ('minecraft:beetroot', 'minecraft:beetroot_seeds', 1.0, '비트'),
         ('minecraft:carrot', 'minecraft:carrot#seed', 2.71, '당근'), ('minecraft:potato', 'minecraft:potato#seed', 2.71, '감자'),
         ('farmersdelight:cabbage', 'farmersdelight:cabbage_seeds', 1.0, '양배추'), ('farmersdelight:tomato', 'farmersdelight:tomato_seeds', 1.5, '토마토'),
         ('farmersdelight:onion', 'farmersdelight:onion#seed', 2.0, '양파')]
out('== 농부: 별 등급 평균 배율', round(avg, 3), '→ 농부', round(avg2, 3), f'(별 한 단계 위 {up:.0%}), 한 개 더 {extra:.0%}')
per = []
for crop, seed, n, name in CROPS:
    c = farmer.get(crop)
    s = farmer.get(seed)
    if not c or not s or c[1] is None or s[0] is None:
        out('  ', name, '값 없음', crop, seed)
        continue
    base = n * c[1] * avg - s[0]
    job = n * (1 + extra) * c[1] * avg2 - s[0]
    guess = crop in ('farmersdelight:tomato', 'farmersdelight:onion')
    if not guess:
        per.append((name, base, job))
    out(f'   {name}: 한 번 거두면 {n}개{" (추정, 평균에서 뺌)" if guess else ""} × 기본 {c[1]:.0f} G, 씨앗 {s[0]:.0f} G → 남는 값 {base:.1f} G (농부 {job:.1f} G)')
fb = sum(x[1] for x in per) / len(per)
fj = sum(x[2] for x in per) / len(per)
FARM = (600, 900, 1200)
out(f'   평균 한 번 {fb:.1f} G / 농부 {fj:.1f} G, 시간당 거두는 수 {FARM}: 직업 없이 {man(fb * FARM[0])}~{man(fb * FARM[2])}, 농부 {man(fj * FARM[0])}~{man(fj * FARM[2])} (보통 {man(fj * FARM[1])})')

# ---------------------------------------------------------------- 어부
fisher = rows('fisher')
fishmul = pricing.get('fishBaseMultiplier', 1.7)
tiers = {}
for k, (b, s, cat) in fisher.items():
    if 'fish' in cat and s and k.startswith('starcatcher:'):
        tiers.setdefault(round(s), 0)
        tiers[round(s)] += 1
levels = sorted(tiers)
MIX = {'흔함': 0.55, '조금 드묾': 0.30, '드묾': 0.11, '아주 드묾': 0.035, '전설': 0.005}
avgfish = sum(w * v for w, v in zip(MIX.values(), levels)) if len(levels) >= 5 else 0
fs = J['fisher'].get('fishSell', 0)
xf = J['fisher'].get('extraFish', 0)
one = avgfish * fishmul
onej = one * (1 + fs) * (1 + xf)
FISH = (120, 150, 180)
out(f'== 어부: Starcatcher 물고기 등급별 기본 매입가 {levels} (× 물고기 배율 {fishmul}, 무게 ±{pricing.get("fishWeightBonus", 0.25):.0%})')
out(f'   잡히는 비율 가정 {list(MIX.values())} → 한 마리 평균 {one:.0f} G (어부 판매 +{fs:.0%} · 한 마리 더 {xf:.0%} → {onej:.0f} G)')
out(f'   시간당 {FISH} 마리: 직업 없이 {man(one * FISH[0])}~{man(one * FISH[2])}, 어부 {man(onej * FISH[0])}~{man(onej * FISH[2])} (보통 {man(onej * FISH[1])})')

# ---------------------------------------------------------------- 광부
bs = rows('blacksmith')
ORE = {'minecraft:coal_ore': '석탄', 'minecraft:copper_ore': '구리', 'minecraft:iron_ore': '철', 'minecraft:redstone_ore': '레드스톤', 'minecraft:lapis_ore': '청금석',
       'minecraft:gold_ore': '금', 'minecraft:diamond_ore': '다이아몬드', 'minecraft:emerald_ore': '에메랄드'}
HOUR = {'낮음': {'minecraft:coal_ore': 30, 'minecraft:copper_ore': 20, 'minecraft:iron_ore': 20, 'minecraft:redstone_ore': 8, 'minecraft:lapis_ore': 4, 'minecraft:gold_ore': 4, 'minecraft:diamond_ore': 3},
        '보통': {'minecraft:coal_ore': 45, 'minecraft:copper_ore': 30, 'minecraft:iron_ore': 30, 'minecraft:redstone_ore': 12, 'minecraft:lapis_ore': 6, 'minecraft:gold_ore': 6, 'minecraft:diamond_ore': 4, 'minecraft:emerald_ore': 1},
        '높음': {'minecraft:coal_ore': 60, 'minecraft:copper_ore': 40, 'minecraft:iron_ore': 40, 'minecraft:redstone_ore': 16, 'minecraft:lapis_ore': 8, 'minecraft:gold_ore': 8, 'minecraft:diamond_ore': 6, 'minecraft:emerald_ore': 1}}
os_, ms = J['miner'].get('oreSell', 0), J['miner'].get('mineSpeed', 0)
out('== 광부: 실크 터치 광석 매입가', {ORE[k]: bs.get(k, (0, 0))[1] for k in ORE}, f'· 광부 판매 +{os_:.0%} · 캐는 속도 +{ms:.0%}')
mine = {}
for lv, m in HOUR.items():
    v = sum(n * (bs.get(k, (0, 0, ''))[1] or 0) for k, n in m.items())
    mine[lv] = (v, v * (1 + os_) * (1 + ms))
    out(f'   {lv} ({sum(m.values())}개): 직업 없이 {man(v)}, 광부 {man(mine[lv][1])}')

# ---------------------------------------------------------------- 요리사
food = rows('food')
rest = rows('restaurant')
bonus = restaurant.get('bonus', 0.05)
ds = J['cook'].get('dishSell', 0)
out(f'== 요리사: 식당 주인 +{bonus:.0%}, 요리사 손요리 판매 +{ds:.0%}. 굽기로 끝나는 음식 (3.87): 빵 {food.get("minecraft:bread", (0, 0))[1]} G')
# 재료가 싼 냄비 · 술통 요리 (진단의 '사서 만들어 팔면 남는 몫')
loops = []
dp = os.path.join(EX, 'diag.txt')
if os.path.exists(dp):
    on = False
    for line in open(dp, encoding='utf-8'):
        if line.startswith('== money loops: buy every material'):
            on = True
            continue
        if on and line.startswith('== '):
            break
        if on and '| sell ' in line:
            c = [x.strip() for x in line.split('|')]
            try:
                sell = float(c[1].split()[1])
                cost = float(c[2].split()[1])
            except (IndexError, ValueError):
                continue
            kind = c[5].split('[')[-1].split(']')[0] if '[' in c[5] else ''
            loops.append((c[0], sell, cost, kind))
pots = [x for x in loops if 'pot' in x[3] or 'steamer' in x[3]]
if pots:
    pots.sort(key=lambda x: x[1] - x[2], reverse=True)
    top = pots[:10]
    m = sum(x[1] - x[2] for x in top) / len(top)
    mj = sum(x[1] * (1 + ds) * (1 + bonus) - x[2] for x in top) / len(top)
    out(f'   재료가 싼 냄비 요리 상위 10: 한 솥 남는 값 평균 {m:.0f} G (요리사가 식당에 팔면 {mj:.0f} G) — 예: ' + ', '.join(f'{x[0].split(":")[1]} {x[1]:.0f}/{x[2]:.0f}' for x in top[:4]))
    COOK = (200, 280, 360)
    out(f'   시간당 {COOK} 솥: 직업 없이 {man(m * COOK[0])}~{man(m * COOK[2])}, 요리사 {man(mj * COOK[0])}~{man(mj * COOK[2])} (보통 {man(mj * COOK[1])})')
print('\n'.join(R))
