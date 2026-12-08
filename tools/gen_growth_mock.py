#!/usr/bin/env python3
"""4단계 성장 (docs/plan_growth_1208.md) — 스킬 트리 화면 시안 셋 (고를 것 C).
python3 tools/gen_growth_mock.py [나가는 폴더]  →  g1_1_tree.png · g1_2_columns.png · g1_3_stars.png
보기는 검사(전투)의 나무: 갈래 「날」 · 「흐름」 · 「막기」, 각 다섯 칸 + 끝 칸. 찍은 칸 · 찍을 수 있는 칸 · 잠긴 칸을 함께 보인다.
"""
import math, os, sys
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from gen_party_mock import C, S, sheet, world, GOLD, GOLD_HI, GOLD_LO, CREAM, DIM, INK, RED, GREEN  # noqa: E402
from PIL import Image, ImageDraw  # noqa: E402

OUT = sys.argv[1] if len(sys.argv) > 1 else 'docs/design/g1'
W, H = 640, 400

BRANCHES = [
    ('날', (236, 120, 96), ['치명 피해 +6%', '치명 확률 +3%', '치명 피해 +8%', '약점 찌르기', '치명 확률 +4%']),
    ('흐름', (110, 190, 236), ['공격 속도 +4%', '이동 속도 +3%', '연속 베기', '공격 속도 +5%', '숨 고르기']),
    ('막기', (150, 214, 120), ['받는 피해 -3%', '패링 반격 +10%', '받는 피해 -4%', '흘려 내기', '패링 반격 +15%']),
]
CAP = ('검성의 일격', '치명타가 같은 적에게 세 번 들어가면 넷째는 피해 ×2')
# 찍은 칸 수 (갈래마다) — 0 이상 5 이하. 찍을 수 있는 칸 = 그다음 칸
TAKEN = [3, 1, 2]
POINTS = 2


def state(b, i):
    if i < TAKEN[b]:
        return 'on'
    if i == TAKEN[b]:
        return 'can'
    return 'off'


def node(c, x, y, r, st, col, shape='circle'):
    if st == 'on':
        fill, ring, a = tuple(col) + (255,), GOLD_HI + (255,), 255
    elif st == 'can':
        fill, ring, a = (60, 46, 30, 255), tuple(col) + (255,), 255
    else:
        fill, ring, a = (36, 28, 22, 255), (90, 76, 58, 255), 150
    if shape == 'diamond':
        c.diamond(x, y, r * 1.15, fill, outline=ring, width=.9)
    else:
        c.d.ellipse([S(x - r), S(y - r), S(x + r), S(y + r)], fill=fill, outline=ring, width=S(.9))
    if st == 'can':
        c.d.ellipse([S(x - r - 2.2), S(y - r - 2.2), S(x + r + 2.2), S(y + r + 2.2)], outline=tuple(col) + (110,), width=S(.6))


def line(c, x0, y0, x1, y1, on, col):
    c.d.line([S(x0), S(y0), S(x1), S(y1)], fill=(tuple(col) + (230,)) if on else (90, 76, 58, 160), width=S(1.4 if on else .8))


def header(c, x0, y0, x1, title='검사 · 스킬 트리'):
    c.text(x0, y0, title, 9.5, GOLD_HI, serif=True)
    c.text(x1, y0 + 1.5, '남은 스킬 포인트  %d' % POINTS, 7.2, CREAM, anchor='ra', bold=True)
    c.text(x1, y0 + 11.5, '경험치 1,240 / 다음 1점 300', 5.6, DIM, anchor='ra')


def info(c, x0, y0, x1, y1, name, eff, cost, st):
    c.panel(x0, y0, x1, y1, a=236, r=2)
    c.text(x0 + 7, y0 + 6, name, 8, GOLD_HI, bold=True)
    c.text(x0 + 7, y0 + 18, eff, 6.2, CREAM)
    c.text(x0 + 7, y0 + 28, '필요: 앞 칸 · 스킬 포인트 %d' % cost, 5.6, DIM)
    kind = 'p' if st == 'can' else 'off'
    bx = x1 - 56
    c.rect(bx, y1 - 17, x1 - 7, y1 - 6, fill=((112, 80, 34) if kind == 'p' else (44, 36, 30)) + (255,), r=1.2)
    c.rect(bx, y1 - 17, x1 - 7, y1 - 6, outline=(GOLD if kind == 'p' else GOLD_LO) + (255,), width=.5, r=1.2)
    c.text((bx + x1 - 7) / 2, y1 - 11.8, '찍기' if kind == 'p' else '잠김', 6.2, CREAM if kind == 'p' else DIM, anchor='mm', bold=kind == 'p')


def frame(title, sub):
    c = sheet(W, H, title, sub)
    bg = world(600 * 2, 330 * 2, seed=11, dusk=True)
    c.im.paste(bg.resize((S(612), S(340))), (S(14), S(48)))
    c.d = ImageDraw.Draw(c.im, 'RGBA')
    c.rect(14, 48, 626, 388, fill=(10, 8, 6, 150))
    return c


# ---------------------------------------------------------------- 가 · 나무 그림
def img_tree():
    c = frame('스킬 트리 화면 · 시안 가 — 나무 그림', '아래 뿌리(직업)에서 세 갈래가 위로 자라고, 맨 위에서 끝 칸으로 모임 · 칸을 누르면 오른쪽에 설명 · 찍기 (휠로 확대)')
    c.panel(26, 58, 614, 378, a=210, r=2)
    header(c, 36, 64, 604)
    cx = [110, 220, 330]
    base_y, top_y = 350, 130
    # 뿌리
    c.d.ellipse([S(220 - 13), S(base_y - 4), S(220 + 13), S(base_y + 22)], fill=(70, 52, 30, 255), outline=GOLD + (255,), width=S(.9))
    c.text(220, base_y + 9, '검사', 6.4, GOLD_HI, anchor='mm', bold=True)
    for b, (nm, col, names) in enumerate(BRANCHES):
        x = cx[b]
        ys = [base_y - 36 - i * 40 for i in range(5)]
        line(c, 220, base_y - 4, x, ys[0], TAKEN[b] > 0, col)
        for i in range(4):
            line(c, x, ys[i], x, ys[i + 1], TAKEN[b] > i + 1, col)
        line(c, x, ys[4], 220, top_y - 18, TAKEN[b] >= 5, col)
        c.text(x, ys[0] + 13, nm, 7, col, anchor='mm', bold=True)
        for i in range(5):
            node(c, x, ys[i], 7.2, state(b, i), col)
            c.text(x + 11, ys[i] - 3.5, names[i], 5.0, CREAM if state(b, i) != 'off' else DIM)
    node(c, 220, top_y - 26, 9, 'off', GOLD_HI, 'diamond')
    c.text(220, top_y - 44, CAP[0], 6.6, DIM, anchor='mm', bold=True)
    c.text(220, top_y - 8, '세 갈래를 모두 다 찍으면', 5.0, DIM, anchor='mm')
    # 고른 칸 표시 + 설명
    sx, sy = cx[0], base_y - 36 - 3 * 40
    c.d.ellipse([S(sx - 11), S(sy - 11), S(sx + 11), S(sy + 11)], outline=GOLD_HI + (255,), width=S(1))
    info(c, 418, 96, 604, 170, '약점 찌르기', '등 뒤 · 넘어진 적에게 치명 확률 +15%', 2, 'can')
    c.text(424, 184, '갈래마다 다섯 칸 · 아래부터 차례로', 5.8, DIM)
    c.text(424, 194, '찍은 칸 = 갈래 색으로 칠함', 5.8, DIM)
    c.text(424, 204, '찍을 수 있는 칸 = 테두리가 빛남', 5.8, DIM)
    c.text(424, 214, '다시 고르기: 직업 안내인 (돈)', 5.8, DIM)
    c.text(424, 300, '좋은 점: 갈래 · 차례가 한눈에, 「자란다」는 느낌', 6.0, CREAM)
    c.text(424, 312, '아쉬운 점: 설명 글은 고른 칸 하나만', 6.0, CREAM)
    return c.im.convert('RGB')


# ---------------------------------------------------------------- 나 · 세 갈래 목록
def img_columns():
    c = frame('스킬 트리 화면 · 시안 나 — 세 갈래 목록', '갈래마다 세로 목록 (칸마다 이름 · 효과 · 값을 늘 보임) · 맨 아래 끝 칸 · 찍기는 칸을 눌러서')
    c.panel(26, 58, 614, 378, a=220, r=2)
    header(c, 36, 64, 604)
    for b, (nm, col, names) in enumerate(BRANCHES):
        x0 = 36 + b * 192
        c.rect(x0, 86, x0 + 184, 98, fill=tuple(int(v * .45) for v in col) + (255,), r=1.5)
        c.text(x0 + 92, 92, '「%s」  %d / 5' % (nm, TAKEN[b]), 6.6, CREAM, anchor='mm', bold=True)
        for i in range(5):
            y = 102 + i * 42
            st = state(b, i)
            fill = (58, 44, 28, 240) if st == 'on' else (40, 31, 23, 240) if st == 'can' else (26, 21, 17, 220)
            c.rect(x0, y, x0 + 184, y + 38, fill=fill, r=1.5)
            c.rect(x0, y, x0 + 184, y + 38, outline=(tuple(col) + (255,)) if st != 'off' else (70, 58, 44, 255), width=.6 if st != 'can' else 1.0, r=1.5)
            node(c, x0 + 12, y + 19, 6, st, col)
            c.text(x0 + 24, y + 7, names[i], 6.6, CREAM if st != 'off' else DIM, bold=True)
            c.text(x0 + 24, y + 19, '다음 칸이 열림' if i < 4 else '끝 칸으로 가는 길', 5.2, DIM)
            tag = '찍음' if st == 'on' else '1점 · 찍기' if st == 'can' else '잠김'
            c.text(x0 + 178, y + 7, tag, 5.6, GOLD_HI if st == 'can' else (GREEN if st == 'on' else DIM), anchor='ra', bold=st == 'can')
    c.rect(36, 314, 604, 370, fill=(30, 24, 18, 240), r=1.5)
    c.rect(36, 314, 604, 370, outline=GOLD_LO + (255,), width=.6, r=1.5)
    node(c, 52, 342, 8, 'off', GOLD_HI, 'diamond')
    c.text(66, 328, '끝 칸 · ' + CAP[0], 7.6, DIM, bold=True)
    c.text(66, 342, CAP[1], 6.0, DIM)
    c.text(66, 354, '세 갈래를 모두 다 찍으면 열림', 5.4, DIM)
    c.text(598, 342, '좋은 점: 모든 칸의 효과를 늘 읽을 수 있음 · 아쉬운 점: 「나무」 느낌은 적음', 5.6, CREAM, anchor='rm')
    return c.im.convert('RGB')


# ---------------------------------------------------------------- 다 · 별자리 둥근 판
def img_stars():
    c = frame('스킬 트리 화면 · 시안 다 — 별자리 둥근 판', '가운데 직업 문장에서 세 갈래가 별자리처럼 뻗고, 바깥 끝에서 끝 칸(큰 별)으로 이어짐 · 찍으면 별이 켜짐 · 칸을 누르면 아래에 설명')
    c.panel(26, 58, 614, 378, a=200, r=2)
    header(c, 36, 64, 604)
    cx, cy = 230, 228
    # 바깥 고리
    c.d.ellipse([S(cx - 128), S(cy - 128), S(cx + 128), S(cy + 128)], outline=GOLD_LO + (160,), width=S(.6))
    c.d.ellipse([S(cx - 20), S(cy - 20), S(cx + 20), S(cy + 20)], fill=(64, 46, 26, 255), outline=GOLD + (255,), width=S(1))
    c.text(cx, cy, '검사', 7, GOLD_HI, anchor='mm', bold=True)
    for b, (nm, col, names) in enumerate(BRANCHES):
        ang = math.radians(-90 + b * 120)
        prev = (cx + math.cos(ang) * 20, cy + math.sin(ang) * 20)
        for i in range(5):
            rr = 36 + i * 20
            wob = math.radians((8 if i % 2 else -8))
            x, y = cx + math.cos(ang + wob) * rr, cy + math.sin(ang + wob) * rr
            line(c, prev[0], prev[1], x, y, TAKEN[b] > i, col)
            st = state(b, i)
            if st == 'on':
                c.star(x, y, 6.5, col)
            else:
                node(c, x, y, 4.6, st, col)
            prev = (x, y)
        lx, ly = cx + math.cos(ang) * 140, cy + math.sin(ang) * 140
        c.text(lx, ly, nm, 7.4, col, anchor='mm', bold=True)
    c.text(424, 260, '끝 칸: 세 갈래 끝의 별을 이은 고리가', 5.6, DIM)
    c.text(424, 270, '다 켜지면 (바깥 고리가 금빛으로)', 5.6, DIM)
    info(c, 418, 120, 604, 194, '연속 베기', '세 번째 연속 공격의 피해 +20%', 1, 'can')
    c.text(424, 214, '좋은 점: 가장 「마법 같은」 모습', 6.0, CREAM)
    c.text(424, 226, '아쉬운 점: 칸이 많아지면 글이 겹침', 6.0, CREAM)
    c.text(424, 238, '(갈래 이름 · 고른 칸의 설명만 글)', 6.0, DIM)
    return c.im.convert('RGB')


def main():
    os.makedirs(OUT, exist_ok=True)
    img_tree().save(os.path.join(OUT, 'g1_1_tree.png'))
    img_columns().save(os.path.join(OUT, 'g1_2_columns.png'))
    img_stars().save(os.path.join(OUT, 'g1_3_stars.png'))
    print('ok')


if __name__ == '__main__':
    main()
