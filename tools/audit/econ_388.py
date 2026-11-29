#!/usr/bin/env python3
"""3.88 경제 A · B · C · D 와 물약 값 확인: python3 tools/audit/econ_388.py <3.87 export> <3.88 export> [rtshop-config]

식품 상인(food.txt)의 요리 매입가를 3.87 과 비교한다: 내려간 수 · 크게 내린 요리, 굽기 상한, 조합대 음식, 요리사의 물약 여덟 가지.
"""
import os, sys

OLD, NEW = sys.argv[1], sys.argv[2]


def rows(ex, name):
    out = {}
    p = os.path.join(ex, name + '.txt')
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
            cost = float(c[4]) if len(c) > 4 and c[4] not in ('-', '') else None
        except ValueError:
            continue
        out.setdefault(key, (buy, sell, c[3] if len(c) > 3 else '', cost, c[5] if len(c) > 5 else ''))
    return out


o, n = rows(OLD, 'food'), rows(NEW, 'food')
dishes = [k for k in n if 'dish' in n[k][2] and k in o and o[k][1] and n[k][1]]
down = [(k, o[k][1], n[k][1]) for k in dishes if n[k][1] < o[k][1] - 0.01]
up = [(k, o[k][1], n[k][1]) for k in dishes if n[k][1] > o[k][1] + 0.01]
print(f'== 요리 {len(dishes)}종: 내려감 {len(down)} · 올라감 {len(up)} · 그대로 {len(dishes) - len(down) - len(up)}')
s_old = sum(o[k][1] for k in dishes)
s_new = sum(n[k][1] for k in dishes)
print(f'   매입가 합계 {s_old:,.0f} → {s_new:,.0f} G ({(s_new / s_old - 1) * 100:+.1f}%)')
down.sort(key=lambda x: x[1] - x[2], reverse=True)
print('== 가장 크게 내린 요리 20')
for k, a, b in down[:20]:
    print(f'   {k}: {a:.1f} → {b:.1f} (원가 {n[k][3]}) [{n[k][4]}]')
if up:
    print('== 올라간 요리')
    for k, a, b in sorted(up, key=lambda x: x[2] - x[1], reverse=True)[:20]:
        print(f'   {k}: {a:.1f} → {b:.1f} (원가 {n[k][3]}) [{n[k][4]}]')
print('== 살펴볼 것')
for k in ['minecraft:golden_carrot', 'minecraft:bread', 'minecraft:cake', 'minecraft:pumpkin_pie', 'minecraft:cookie',
          'kaleidoscope_cookery:cooked_lamb_chops', 'kaleidoscope_cookery:cooked_cow_offal', 'kaleidoscope_cookery:cooked_cut_small_meats',
          'kaleidoscope_cookery:cooked_meatball', 'kaleidoscope_cookery:beef_meatball_soup', 'kaleidoscope_cookery:braised_beef_rice_bowl',
          'farmersdelight:roasted_mutton_chops', 'farmersdelight:fish_stew', 'farmersdelight:pasta_with_meatballs']:
    a, b = o.get(k), n.get(k)
    print(f'   {k}: {a[1] if a else "-"} → {b[1] if b else "-"} (원가 {b[3] if b else "-"}) [{b[4] if b else ""}]')
print('== 요리사의 물약 (식품 상인 매입가 · 식당 판매가)')
r = rows(NEW, 'restaurant')
for name in ['health', 'health_lasting', 'mana', 'mana_lasting', 'might', 'might_lasting', 'swift', 'swift_lasting']:
    k = 'rtshop:cook_potion_' + name
    a, b, rr = o.get(k), n.get(k), r.get(k)
    print(f'   {name}: 3.87 {a[1] if a else "-"} → {b[1] if b else "-"} G (원가 {b[3] if b else "-"}, 식당에서 사면 {rr[0] if rr else "-"} G) [{b[4] if b else ""}]')
