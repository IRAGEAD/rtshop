#!/usr/bin/env python3
"""4.4.0 새 화살 넷의 그림 (고르신 시안) · 활 · 쇠뇌의 덧그림 · 지뢰 · 산탄 · 꽂힌 화살 띠의 그림.

python3 tools/gen_arrow_tex440.py [바닐라 칸 자리 글 (CI 의 ci-vanilla-tex 가지 pixels.txt)]
  → textures/item/{rocket,mine,ricochet,scatter}_arrow.png      (다-1 몸 + 다-2 불꽃 · 가 납작 원반 · 다 지그재그 화살대 · 나 쇠 꽃봉오리 (다시 그린 것))
  → textures/entity/arrow/{rocket,mine,ricochet,scatter}.png     (날아가는 화살 — ArrowRenderer 배치: 옆면 16x5 (0,0) 머리 = 오른쪽, 뒷면 5x5 (0,5))
  → textures/entity/{arrow_mine,arrow_mine_dot,scatter_pellet,arrow_band}.png
  → textures/item/arrow_overlay/{bow_0,bow_1,bow_2,crossbow}_<종류>.png + models/item/arrow_overlay/…json  (스무 종류 × 넷)
덧그림: 바닐라 활 · 쇠뇌 그림에서 화살이 그려진 칸 (당긴 그림 − 쉬는 그림의 다른 칸 가운데 화살촉 · 화살대) 에만 그 화살의 색을 칠함 — 바닐라 그림 자체는 넣지 않음.
"""
import json
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import gen_arrow_mock as M  # noqa: E402
import gen_arrows4_mock as A4  # noqa: E402
from PIL import Image  # noqa: E402

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
RES = os.path.join(ROOT, 'src/main/resources/assets/rtshop')
ITEM = os.path.join(RES, 'textures/item')
ENT = os.path.join(RES, 'textures/entity')
OVL = os.path.join(ITEM, 'arrow_overlay')
MOD = os.path.join(RES, 'models/item')

KINDS = ['torch', 'gust', 'fire', 'frost', 'douse', 'holy', 'pierce', 'smoke', 'snare', 'venom', 'split', 'mark', 'leech', 'blast', 'volley', 'storm',
         'rocket', 'mine', 'ricochet', 'scatter']
NEW = {'rocket': A4.rocket_final, 'mine': A4.mine_a, 'ricochet': A4.dotan_c, 'scatter': A4.scatter_bud}


def entity_tex(kind):
    """날아가는 화살 (옆면 16x5: 왼쪽 깃 · 오른쪽 머리, 뒷면 5x5)."""
    im = Image.new('RGBA', (32, 32), (0, 0, 0, 0))

    def put(x, y, c):
        im.putpixel((x, y), tuple(c) + (255,) if len(c) == 3 else tuple(c))
    fl, fd = (240, 240, 236), (190, 190, 190)
    wl, wd, nk = M.WOOD_L, M.WOOD_D, M.NOCK
    if kind == 'rocket':
        gl, gd = (104, 110, 122), (56, 60, 70)
        for x in range(2, 12):
            put(x, 2, gl if x % 2 else gd)
        put(10, 2, (214, 54, 46)); put(9, 2, (132, 30, 26))
        for x, y in ((1, 0), (2, 0), (2, 1), (3, 1), (4, 1), (1, 4), (2, 4), (2, 3), (3, 3), (4, 3)):
            put(x, y, (150, 158, 172) if y in (0, 1) else (100, 106, 118))
        put(1, 2, (40, 42, 48)); put(0, 2, (255, 158, 60))
        put(12, 2, (196, 202, 214)); put(13, 2, (220, 226, 236)); put(14, 2, (240, 244, 250)); put(15, 2, (255, 255, 255))
        put(12, 1, (140, 146, 160)); put(12, 3, (86, 92, 104))
        back = (150, 158, 172)
    elif kind == 'mine':
        for x in range(1, 12):
            put(x, 2, wl if x % 2 else wd)
        put(0, 2, nk)
        for x, y in ((1, 0), (2, 0), (2, 1), (3, 1), (4, 1), (1, 4), (2, 4), (2, 3), (3, 3), (4, 3)):
            put(x, y, fl if y in (0, 1) else fd)
        for y in range(0, 5):
            put(12, y, (86, 92, 60)); put(13, y, (122, 128, 86) if y < 2 else (70, 74, 52))
        put(14, 2, (196, 60, 50)); put(14, 1, (86, 92, 60)); put(14, 3, (70, 74, 52))
        back = fl
    elif kind == 'ricochet':
        for x in range(1, 12):
            put(x, 2, wl if x % 2 else wd)
        for x in range(2, 11, 2):
            put(x, 1 if (x // 2) % 2 else 3, (110, 236, 246))
            put(x, 2, (110, 236, 246))
        put(0, 2, nk)
        for x, y in ((1, 0), (2, 0), (2, 1), (3, 1), (4, 1), (1, 4), (2, 4), (2, 3), (3, 3), (4, 3)):
            put(x, y, (150, 232, 240) if y in (0, 1) else (90, 190, 206))
        for x, y, t in ((12, 0, 3), (12, 1, 2), (13, 1, 2), (12, 2, 2), (13, 2, 1), (14, 2, 1), (15, 2, 1), (12, 3, 2), (13, 3, 2), (12, 4, 3)):
            put(x, y, [(232, 236, 242), (170, 176, 188), (100, 106, 120)][t - 1])
        back = (150, 232, 240)
    else:   # scatter: 꽃봉오리 (옆에서 본 둥근 봉오리, 끝이 살짝 벌어짐)
        for x in range(1, 11):
            put(x, 2, wl if x % 2 else wd)
        put(0, 2, nk)
        for x, y in ((1, 0), (2, 0), (2, 1), (3, 1), (4, 1), (1, 4), (2, 4), (2, 3), (3, 3), (4, 3)):
            put(x, y, fl if y in (0, 1) else fd)
        bud = {(11, 1): 1, (11, 2): 0, (11, 3): 2, (12, 0): 1, (12, 1): 0, (12, 2): 0, (12, 3): 2, (12, 4): 2, (13, 0): 1, (13, 1): 3, (13, 2): 0, (13, 3): 3,
               (13, 4): 2, (14, 1): 1, (14, 3): 2, (15, 0): 1, (15, 4): 2}
        cols = [(150, 156, 168), (214, 220, 230), (96, 100, 114), (64, 66, 76)]
        for (x, y), t in bud.items():
            put(x, y, cols[t])
        put(14, 2, (40, 42, 50)); put(15, 2, (214, 218, 228))
        back = fl
    for x, y in ((2, 5), (2, 6), (2, 8), (2, 9), (0, 7), (1, 7), (3, 7), (4, 7)):
        put(x, y, back)
    put(2, 7, nk if kind != 'rocket' else (255, 158, 60))
    return im


# ---------------------------------------------------------------- 바닐라 칸 자리 (CI 가 적은 글)

def load_pixels(path):
    out = {}
    name = None
    rows = []
    for line in open(path):
        line = line.rstrip('\n')
        if line.startswith('==== '):
            if name:
                out[name] = rows
            name = line[5:].split(' ')[0]
            rows = []
        elif name and line.strip():
            rows.append(line.split(' '))
    if name:
        out[name] = rows
    grid = {}
    for n, rows in out.items():
        g = {}
        for y, r in enumerate(rows[:16]):
            for x, c in enumerate(r[:16]):
                if not c.startswith('--'):
                    g[(x, y)] = (int(c[0:2], 16), int(c[2:4], 16), int(c[4:6], 16))
        grid[n] = g
    return grid


def cls(c):
    r, g, b = c
    if abs(r - g) < 14 and abs(g - b) < 14:
        return 'W' if r > 200 else 'g' if r > 110 else 'k'
    return 'b' if r > g > b else '?'


def masks(grid):
    """활 당김 세 단계 · 걸어 둔 쇠뇌에서 화살 칸: head (밝음 W · 가운데 g) · shaft (나무)."""
    res = {}
    base = grid['bow.png']
    for n in range(3):
        g = grid['bow_pulling_%d.png' % n]
        diff = {p: c for p, c in g.items() if base.get(p) != c}
        head = {p: cls(c) for p, c in diff.items() if cls(c) in ('W', 'g') and p[0] + p[1] <= 8}
        tip = min(head, key=lambda p: p[0] + p[1]) if head else (0, 0)
        shaft = [p for p, c in diff.items() if cls(c) == 'b' and abs((p[0] - p[1]) - (tip[0] - tip[1])) <= 2 and p[0] + p[1] > tip[0] + tip[1]]
        res['bow_%d' % n] = (head, sorted(shaft, key=lambda p: p[0] + p[1]))
    g = grid['crossbow_arrow.png']
    sb = grid['crossbow_standby.png']
    head = {p: cls(c) for p, c in g.items() if sb.get(p) != c and cls(c) in ('W', 'g', 'k') and p[0] <= 6 and p[1] <= 6}
    res['crossbow'] = (head, [])
    return res


def palette(kind):
    """그 화살의 머리 색 (밝음 · 가운데 · 어두움) — 아이템 그림의 머리 칸에서."""
    im = NEW[kind]() if kind in NEW else Image.open(os.path.join(ITEM, kind + '_arrow.png')).convert('RGBA')
    wood = {M.WOOD_L, M.WOOD_D, M.NOCK}
    cells = []
    for x in range(9, 16):
        for y in range(0, 7):
            p = im.getpixel((x, y))
            if p[3] > 0 and p[:3] not in wood:
                cells.append(p[:3])
    if not cells:
        return [(226, 226, 230), (172, 172, 178), (104, 104, 112)]
    cells.sort(key=lambda c: 0.3 * c[0] + 0.59 * c[1] + 0.11 * c[2])
    return [cells[-1], cells[len(cells) // 2], cells[0]]


def overlay(kind, head, shaft):
    im = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
    hi, mid, lo = palette(kind)
    if kind == 'mine':
        hi, mid, lo = (122, 128, 86), (196, 60, 50), (70, 74, 52)
    for p, c in head.items():
        im.putpixel(p, (hi if c == 'W' else mid if c == 'g' else lo) + (255,))
    if kind == 'rocket':
        for i, p in enumerate(shaft):
            im.putpixel(p, ((214, 54, 46) if i in (0, 1) else (104, 110, 122) if i % 2 == 0 else (56, 60, 70)) + (255,))
    elif kind == 'ricochet':
        for i, p in enumerate(shaft):
            if i % 3 != 1:
                im.putpixel(p, (110, 236, 246, 255))
    return im


def model_json(tex):
    return json.dumps({'parent': 'minecraft:item/generated', 'textures': {'layer0': tex}}, indent=2) + '\n'


def main():
    os.makedirs(ITEM, exist_ok=True)
    os.makedirs(os.path.join(ENT, 'arrow'), exist_ok=True)
    os.makedirs(OVL, exist_ok=True)
    os.makedirs(os.path.join(MOD, 'arrow_overlay'), exist_ok=True)
    for k, fn in NEW.items():
        fn().save(os.path.join(ITEM, k + '_arrow.png'))
        entity_tex(k).save(os.path.join(ENT, 'arrow', k + '.png'))
        with open(os.path.join(MOD, k + '_arrow.json'), 'w') as f:
            f.write(model_json('rtshop:item/' + k + '_arrow'))
    # 지뢰 판 (16x16: 어두운 국방색 원반 + 테), 붉은 점 (4x4), 산탄 쇠구슬 (8x8), 꽂힌 화살 띠 (4x4 흰색 — 꼭짓점 색으로 칠함)
    plate = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
    for x in range(16):
        for y in range(16):
            d = ((x - 7.5) ** 2 + (y - 7.5) ** 2) ** 0.5
            if d <= 7.6:
                c = (52, 56, 38) if d > 6.4 else (70, 74, 52) if (x + y) % 3 else (64, 68, 46)
                if 2.6 < d < 3.4:
                    c = (58, 62, 42)
                plate.putpixel((x, y), c + (255,))
    plate.save(os.path.join(ENT, 'arrow_mine.png'))
    dot = Image.new('RGBA', (4, 4), (0, 0, 0, 0))
    for p in ((1, 0), (2, 0), (0, 1), (1, 1), (2, 1), (3, 1), (0, 2), (1, 2), (2, 2), (3, 2), (1, 3), (2, 3)):
        dot.putpixel(p, (255, 60, 50, 255))
    dot.putpixel((1, 1), (255, 200, 190, 255))
    dot.save(os.path.join(ENT, 'arrow_mine_dot.png'))
    ball = Image.new('RGBA', (8, 8), (0, 0, 0, 0))
    for x in range(8):
        for y in range(8):
            d = ((x - 3.5) ** 2 + (y - 3.5) ** 2) ** 0.5
            if d <= 3.6:
                lum = 1.0 - 0.18 * (x + y) / 7
                c = tuple(int(v * lum) for v in (196, 200, 210))
                if d > 2.9:
                    c = (92, 96, 108)
                ball.putpixel((x, y), c + (255,))
    ball.putpixel((2, 2), (250, 252, 255, 255)); ball.putpixel((3, 2), (230, 234, 242, 255))
    ball.save(os.path.join(ENT, 'scatter_pellet.png'))
    Image.new('RGBA', (4, 4), (255, 255, 255, 255)).save(os.path.join(ENT, 'arrow_band.png'))
    # 덧그림
    src = sys.argv[1] if len(sys.argv) > 1 else '/tmp/vtex/pixels.txt'
    if os.path.exists(src):
        ms = masks(load_pixels(src))
        for k in KINDS:
            for what, (head, shaft) in ms.items():
                overlay(k, head, shaft).save(os.path.join(OVL, '%s_%s.png' % (what, k)))
                with open(os.path.join(MOD, 'arrow_overlay', '%s_%s.json' % (what, k)), 'w') as f:
                    f.write(model_json('rtshop:item/arrow_overlay/%s_%s' % (what, k)))
        print('overlays', len(KINDS) * len(ms), {w: (len(h), len(s)) for w, (h, s) in ms.items()})
    else:
        print('no vanilla pixels at', src, '— overlays skipped')
    print('ok')


if __name__ == '__main__':
    main()
