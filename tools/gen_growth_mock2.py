#!/usr/bin/env python3
"""4.1.1 스킬 트리 화면을 더 깔끔하게 (사용자 12-08 19:07 「스킬 트리의 ui를 더 깔끔하게 해줘.」) — 시안 셋.
python3 tools/gen_growth_mock2.py [나가는 폴더]  →  g2_1_clean.png · g2_2_horizontal.png · g2_3_summary.png
4.1.0 화면 (어두운 나무판 + 양피지 설명판 + 가죽 틀, 칸마다 작은 글씨, 비스듬한 선)을 정리한다:
판 하나(짙은 갈색 + 가는 금 테) · 곧은 선 · 칸 안에는 숫자만 · 이름과 설명은 고른 칸 하나만.
보기는 4.1.0 의 검사 나무 그대로 (날 1 · 2, 흐름 1, 막기 1 을 찍고 남은 2점, 날 3 을 고른 모습).
"""
import os, sys
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from gen_party_mock import C, S, world, GOLD, GOLD_HI, GOLD_LO, CREAM, DIM, INK, GREEN  # noqa: E402
from PIL import ImageDraw  # noqa: E402

OUT = sys.argv[1] if len(sys.argv) > 1 else 'docs/design/g2'
W, H = 640, 436

BR = [
    ('날', (236, 120, 96), '치명 피해', ['+4%', '+4%', '+6%', '+6%', '+8%']),
    ('흐름', (110, 190, 236), '공격 · 이동 속도', ['+3%', '+2%', '+4%', '+3%', '+5%']),
    ('막기', (150, 214, 120), '받는 피해 · 체력', ['-2%', '+5%', '-3%', '+2', '-4%']),
]
TAKEN = [2, 1, 1]
COST = [1, 1, 2, 2, 3]
SEL = (0, 2)
JOBS = ['검사', '전사', '탱커', '궁수', '마법사', '농부', '어부', '광부', '요리사']
LINE_OFF = (86, 72, 56)


def st(b, i):
    if i < TAKEN[b]:
        return 'on'
    return 'can' if i == TAKEN[b] else 'off'


def sheet(title, sub):
    c = C(W, H)
    c.rect(0, 0, W, H, fill=(24, 18, 14, 255))
    c.text(14, 9, title, 13, GOLD_HI, serif=True)
    c.text(14, 28, sub, 6.6, DIM)
    c.rect(14, 40, W - 14, 40.5, fill=GOLD_LO + (255,))
    bg = world(612 * 2, 338 * 2, seed=11, dusk=True)
    c.im.paste(bg.resize((S(612), S(338))), (S(14), S(48)))
    c.d = ImageDraw.Draw(c.im, 'RGBA')
    c.rect(14, 48, 626, 386, fill=(8, 6, 4, 150))
    c.panel(26, 58, 614, 376, a=240, r=2)
    return c


def caption(c, good, bad):
    c.text(14, 394, good, 6.4, CREAM)
    c.text(14, 408, bad, 6.0, DIM)


def chip(c, x, y, t, col, fill=(30, 24, 19), sz=5.6, bold=True, anchor='l'):
    w = c.tw(t, sz, bold) + 9
    x0 = x if anchor == 'l' else x - w / 2 if anchor == 'm' else x - w
    c.rect(x0, y, x0 + w, y + 10.5, fill=fill + (255,), r=2.2)
    c.rect(x0, y, x0 + w, y + 10.5, outline=tuple(col) + (255,), width=.55, r=2.2)
    c.text(x0 + w / 2, y + 5.1, t, sz, col, anchor='mm', bold=bold, shadow=False)
    return x0 + w


def button(c, x0, y0, x1, y1, t, kind='n', sz=6.4):
    fill = {'n': (58, 44, 30), 'p': (150, 108, 40), 'off': (40, 33, 27)}[kind]
    c.rect(x0, y0, x1, y1, fill=fill + (255,), r=2)
    if kind == 'p':
        c.rect(x0, y0, x1, y0 + (y1 - y0) * .45, fill=(176, 132, 58, 255), r=2)
    c.rect(x0, y0, x1, y1, outline=(GOLD_HI if kind == 'p' else GOLD_LO) + (255,), width=.55, r=2)
    c.text((x0 + x1) / 2, (y0 + y1) / 2 - .3, t, sz, (40, 26, 12) if kind == 'p' else CREAM, anchor='mm', bold=True, shadow=kind != 'p')


def topbar(c, title='검사 · 스킬 트리', left=38):
    c.text(left, 65, title, 9.5, GOLD_HI, serif=True)
    chip(c, 604, 65, '스킬 포인트  2', GOLD_HI, fill=(70, 52, 26), sz=6.2, anchor='r')
    # 사기 단추는 포인트 딱지 왼쪽
    bx1 = 604 - c.tw('스킬 포인트  2', 6.2, True) - 9 - 5
    button(c, bx1 - 70, 65, bx1, 75.5, '1점 사기 · 경험치 300', 'n', sz=5.4)


def vline(c, x, y0, y1, on, col, w_on=1.5, w_off=.8):
    c.d.line([S(x), S(y0), S(x), S(y1)], fill=(tuple(col) + (255,)) if on else LINE_OFF + (255,), width=S(w_on if on else w_off))


def hline(c, x0, x1, y, on, col, w_on=1.5, w_off=.8):
    c.d.line([S(x0), S(y), S(x1), S(y)], fill=(tuple(col) + (255,)) if on else LINE_OFF + (255,), width=S(w_on if on else w_off))


def node(c, x, y, r, s, col, val, sel=False):
    if sel:
        c.d.ellipse([S(x - r - 3.4), S(y - r - 3.4), S(x + r + 3.4), S(y + r + 3.4)], outline=GOLD_HI + (255,), width=S(.8))
    if s == 'on':
        c.d.ellipse([S(x - r), S(y - r), S(x + r), S(y + r)], fill=tuple(col) + (255,), outline=tuple(min(255, int(v * 1.2 + 30)) for v in col) + (255,), width=S(.7))
        tc = (36, 22, 12)
    elif s == 'can':
        c.d.ellipse([S(x - r - 2.2), S(y - r - 2.2), S(x + r + 2.2), S(y + r + 2.2)], outline=tuple(col) + (90,), width=S(1.2))
        c.d.ellipse([S(x - r), S(y - r), S(x + r), S(y + r)], fill=(44, 34, 25, 255), outline=tuple(col) + (255,), width=S(1.1))
        tc = col
    else:
        c.d.ellipse([S(x - r), S(y - r), S(x + r), S(y + r)], fill=(30, 24, 19, 255), outline=(78, 66, 52, 255), width=S(.7))
        tc = (120, 106, 86)
    c.text(x, y - .2, val, 5.3, tc, anchor='mm', bold=True, shadow=s != 'on')


def diamond(c, x, y, r, s='off'):
    fill = (40, 31, 23, 255) if s != 'on' else GOLD + (255,)
    c.diamond(x, y, r, fill, outline=(GOLD if s != 'off' else (120, 100, 70)) + (255,), width=.8)
    c.diamond(x, y, r * .55, (60, 46, 30, 255) if s != 'on' else GOLD_HI + (255,))


def jobs_tiles(c, x, y, sel='검사', cur=('검사', '농부')):
    for i, j in enumerate(JOBS):
        if i == 5:
            x += 7
        w = c.tw(j, 5.6, True) + 10
        on = j == sel
        c.rect(x, y, x + w, y + 12, fill=((96, 72, 34) if on else (38, 30, 23)) + (255,), r=2)
        c.rect(x, y, x + w, y + 12, outline=(GOLD if on else (78, 64, 46)) + (255,), width=.55, r=2)
        c.text(x + w / 2, y + 5.9, j, 5.6, GOLD_HI if on else CREAM, anchor='mm', bold=on, shadow=False)
        if j in cur:
            c.d.ellipse([S(x + w - 4.2), S(y + 1.6), S(x + w - 1.6), S(y + 4.2)], fill=GREEN + (255,))
        x += w + 3
    return x


def info_card(c, x0, y0, x1, y1, small=False):
    c.rect(x0, y0, x1, y1, fill=(36, 28, 21, 255), r=2)
    c.rect(x0, y0, x1, y1, outline=(78, 64, 46, 255), width=.5, r=2)
    x = x0 + 9
    c.text(x, y0 + 8, '날 · 셋째 칸', 5.6, DIM)
    c.text(x, y0 + 18, '치명 피해 +6%', 9.5, CREAM, bold=True)
    c.text(x, y0 + 35, '검으로 낸 치명타의 피해가 6% 늘어납니다.', 6.0, DIM)
    nx = chip(c, x, y0 + 50, '◆ 2점', GOLD_HI, fill=(60, 45, 24))
    chip(c, nx + 4, y0 + 50, '아래 칸 ✓', GREEN, fill=(28, 44, 26))
    return y0 + 66


# ---------------------------------------------------------------- 가 · 정돈된 나무
def img_clean():
    c = sheet('스킬 트리 화면 · 깔끔하게 — 시안 가 · 정돈된 나무', '4.1.0 의 나무 모양 그대로, 판을 하나로 · 선을 곧게 · 칸 안에는 숫자만 (칸 이름과 설명은 고른 칸 하나만, 마우스를 올리면 말풍선)')
    topbar(c)
    jobs_tiles(c, 38, 88)
    c.text(604, 90.5, '찍은 칸 4 / 16 · 쓴 점수 4 / 32', 5.6, DIM, anchor='ra')
    c.rect(36, 108, 604, 108.45, fill=GOLD_LO + (220,))
    cols, ys, R = [112, 214, 316], [306, 270, 234, 198, 162], 10
    root_y, bar_y, cap_y = 352, 330, 140
    # 뿌리 · 아래 가로대
    vline(c, 214, bar_y, root_y - 12, True, GOLD)
    hline(c, cols[0], cols[2], bar_y, True, GOLD_LO)
    for b, (nm, col, what, vals) in enumerate(BR):
        x = cols[b]
        vline(c, x, bar_y, ys[0] + R, TAKEN[b] > 0, col)
        for i in range(4):
            vline(c, x, ys[i] - R, ys[i + 1] + R, TAKEN[b] > i + 1, col)
        vline(c, x, ys[4] - R, cap_y, TAKEN[b] >= 5, col)
    hline(c, cols[0], cols[2], cap_y, False, GOLD)
    for b, (nm, col, what, vals) in enumerate(BR):
        for i in range(5):
            node(c, cols[b], ys[i], R, st(b, i), col, vals[i], sel=(b, i) == SEL)
        chip(c, cols[b], bar_y - 5.2, nm, col, anchor='m')
    c.d.ellipse([S(214 - 12), S(root_y - 12), S(214 + 12), S(root_y + 12)], fill=(70, 52, 30, 255), outline=GOLD + (255,), width=S(.9))
    c.text(214, root_y, '검사', 6.2, GOLD_HI, anchor='mm', bold=True)
    diamond(c, 214, cap_y, 13)
    c.text(214, cap_y - 19, '검성의 일격', 6.4, DIM, anchor='mm', bold=True)
    # 오른쪽 카드
    c.rect(408, 116, 604, 368, fill=(30, 24, 18, 255), r=2)
    c.rect(408, 116, 604, 368, outline=(70, 58, 42, 255), width=.5, r=2)
    y = info_card(c, 408, 116, 604, 368)
    button(c, 417, y + 6, 595, y + 24, '찍기', 'p', sz=7.4)
    c.rect(417, 336, 595, 336.4, fill=(70, 58, 42, 255))
    c.text(417, 344, '되돌리기 — 직업 안내인 앞에서 10,000 G', 5.4, DIM)
    c.text(417, 354, '찍은 점수는 모두 돌려받습니다', 5.4, DIM)
    caption(c, '깔끔해진 곳: 판 하나 · 곧은 선 · 칸 글씨 없음 (숫자만) · 갈래 이름은 줄기 위 딱지 · 설명은 오른쪽 카드에 크게 · [찍기] 는 설명 바로 밑',
            '아쉬운 점: 칸의 이름(무엇이 오르는지)은 눌러 보거나 마우스를 올려야 보임 — 가장 4.1.0 과 비슷한 모습')
    return c.im.convert('RGB')


# ---------------------------------------------------------------- 나 · 가로 나무
def img_horizontal():
    c = sheet('스킬 트리 화면 · 깔끔하게 — 시안 나 · 가로 나무', '왼쪽 뿌리(직업)에서 갈래 셋이 가로로 뻗어 오른쪽 끝 칸으로 · 칸 값은 위에 한 번만 · 갈래가 무엇을 올리는지는 줄 앞에 · 고른 칸의 설명은 아래 띠')
    topbar(c)
    x = 38
    c.text(x, 90.5, '전투', 5.4, DIM)
    x += 16
    for i, j in enumerate(JOBS):
        if i == 5:
            x += 6
            c.text(x, 90.5, '생활', 5.4, DIM)
            x += 16
        w = c.tw(j, 5.6, j == '검사') + 12
        on = j == '검사'
        c.rect(x, 88, x + w, 100, fill=((150, 108, 40) if on else (34, 27, 21)) + (255,), r=6)
        c.rect(x, 88, x + w, 100, outline=(GOLD_HI if on else (78, 64, 46)) + (255,), width=.5, r=6)
        c.text(x + w / 2, 93.9, j, 5.6, (40, 26, 12) if on else CREAM, anchor='mm', bold=on, shadow=False)
        if j in ('검사', '농부'):
            c.d.ellipse([S(x + w - 5), S(89.6), S(x + w - 2.4), S(92.2)], fill=GREEN + (255,))
        x += w + 3
    c.text(604, 90.5, '찍은 칸 4 / 16 · 쓴 점수 4 / 32', 5.6, DIM, anchor='ra')
    c.rect(36, 106, 604, 106.45, fill=GOLD_LO + (220,))
    xs, rows, R = [180, 252, 324, 396, 468], [148, 206, 264], 10.5
    # 칸 값 (한 번만)
    for i, x in enumerate(xs):
        c.text(x, 117, '%d점' % COST[i], 5.4, DIM, anchor='mm')
    c.text(552, 117, '5점', 5.4, DIM, anchor='mm')
    # 뿌리
    root = (60, 206)
    hline(c, root[0] + 14, 96, root[1], True, GOLD)
    vline(c, 96, rows[0], rows[2], True, GOLD_LO)
    for b, (nm, col, what, vals) in enumerate(BR):
        y = rows[b]
        hline(c, 96, xs[0] - R, y, TAKEN[b] > 0, col)
        for i in range(4):
            hline(c, xs[i] + R, xs[i + 1] - R, y, TAKEN[b] > i + 1, col)
        hline(c, xs[4] + R, 508, y, TAKEN[b] >= 5, col)
        c.text(104, y - 10, nm, 6.6, col, bold=True)
        c.text(104, y + 4, what, 5.0, DIM)
        for i in range(5):
            node(c, xs[i], y, R, st(b, i), col, vals[i], sel=(b, i) == SEL)
    vline(c, 508, rows[0], rows[2], False, GOLD)
    hline(c, 508, 538, rows[1], False, GOLD)
    diamond(c, 552, rows[1], 15)
    c.text(552, rows[1] + 24, '검성의 일격', 6.2, DIM, anchor='mm', bold=True)
    c.text(552, rows[1] + 34, '치명 피해 +15%', 5.0, DIM, anchor='mm')
    c.text(552, rows[1] + 42, '공격 속도 +5%', 5.0, DIM, anchor='mm')
    c.d.ellipse([S(root[0] - 14), S(root[1] - 14), S(root[0] + 14), S(root[1] + 14)], fill=(70, 52, 30, 255), outline=GOLD + (255,), width=S(.9))
    c.text(root[0], root[1], '검사', 6.4, GOLD_HI, anchor='mm', bold=True)
    # 아래 띠
    c.rect(36, 298, 604, 368, fill=(36, 28, 21, 255), r=2)
    c.rect(36, 298, 604, 368, outline=(78, 64, 46, 255), width=.5, r=2)
    c.text(46, 306, '날 · 셋째 칸', 5.6, DIM)
    c.text(46, 316, '치명 피해 +6%', 9.5, CREAM, bold=True)
    c.text(46, 333, '검으로 낸 치명타의 피해가 6% 늘어납니다.', 6.0, DIM)
    nx = chip(c, 46, 347, '◆ 2점', GOLD_HI, fill=(60, 45, 24))
    chip(c, nx + 4, 347, '아래 칸 ✓', GREEN, fill=(28, 44, 26))
    button(c, 496, 312, 594, 334, '찍기', 'p', sz=7.6)
    c.text(594, 348, '되돌리기: 직업 안내인 앞 10,000 G', 5.2, DIM, anchor='ra')
    caption(c, '깔끔해진 곳: 칸 값 · 갈래가 올리는 것을 한 번씩만 적음 · 넓은 화면을 가로로 다 씀 · 설명이 아래 띠에 한 줄로 · 직업은 이름 단추 (전투 / 생활)',
            '아쉬운 점: 위로 「자라는」 나무 느낌은 줄고, 가로로 읽는 표에 가까움 · 생활 직업의 레벨 문(Lv 5 · 10 …)은 칸 값 아래 한 줄 더')
    return c.im.convert('RGB')


# ---------------------------------------------------------------- 다 · 나무 + 요약판
def img_summary():
    c = sheet('스킬 트리 화면 · 깔끔하게 — 시안 다 · 나무 + 요약판', '왼쪽은 숫자만 든 나무 · 오른쪽 위는 「이 나무로 지금 얼마나 올랐나」 · 아래는 고른 칸 · 직업은 전투 / 생활 두 묶음으로 나눠 그 묶음의 것만')
    topbar(c)
    # 전투 / 생활 나눔 + 그 묶음의 직업만
    c.rect(36, 86, 120, 99, fill=(30, 24, 19, 255), r=2)
    c.rect(36, 86, 78, 99, fill=(96, 72, 34, 255), r=2)
    c.rect(36, 86, 120, 99, outline=(78, 64, 46, 255), width=.5, r=2)
    c.text(57, 92.4, '전투', 5.8, GOLD_HI, anchor='mm', bold=True, shadow=False)
    c.text(99, 92.4, '생활', 5.8, DIM, anchor='mm', shadow=False)
    x = 128
    for j in JOBS[:5]:
        on = j == '검사'
        w = c.tw(j, 5.6, on) + 10
        c.text(x + w / 2, 92.4, j, 5.6, GOLD_HI if on else CREAM, anchor='mm', bold=on, shadow=False)
        if on:
            c.rect(x + 2, 99.2, x + w - 2, 100.4, fill=GOLD + (255,))
            c.d.ellipse([S(x + w - 3.4), S(88.4), S(x + w - .8), S(91)], fill=GREEN + (255,))
        x += w + 2
    c.rect(36, 106, 604, 106.45, fill=GOLD_LO + (220,))
    cols, ys, R = [100, 190, 280], [306, 270, 234, 198, 162], 10
    root_y, bar_y, cap_y = 352, 330, 140
    vline(c, 190, bar_y, root_y - 12, True, GOLD)
    hline(c, cols[0], cols[2], bar_y, True, GOLD_LO)
    for b, (nm, col, what, vals) in enumerate(BR):
        x = cols[b]
        vline(c, x, bar_y, ys[0] + R, TAKEN[b] > 0, col)
        for i in range(4):
            vline(c, x, ys[i] - R, ys[i + 1] + R, TAKEN[b] > i + 1, col)
        vline(c, x, ys[4] - R, cap_y, TAKEN[b] >= 5, col)
    hline(c, cols[0], cols[2], cap_y, False, GOLD)
    for b, (nm, col, what, vals) in enumerate(BR):
        for i in range(5):
            node(c, cols[b], ys[i], R, st(b, i), col, vals[i], sel=(b, i) == SEL)
        chip(c, cols[b], bar_y - 5.2, nm, col, anchor='m')
    c.d.ellipse([S(190 - 12), S(root_y - 12), S(190 + 12), S(root_y + 12)], fill=(70, 52, 30, 255), outline=GOLD + (255,), width=S(.9))
    c.text(190, root_y, '검사', 6.2, GOLD_HI, anchor='mm', bold=True)
    diamond(c, 190, cap_y, 13)
    c.text(190, cap_y - 19, '검성의 일격', 6.4, DIM, anchor='mm', bold=True)
    # 오른쪽 위: 요약
    c.rect(372, 114, 604, 226, fill=(36, 28, 21, 255), r=2)
    c.rect(372, 114, 604, 226, outline=(78, 64, 46, 255), width=.5, r=2)
    c.text(381, 121, '이 나무로 오른 수치', 6.8, GOLD_HI, bold=True)
    lines = [((236, 120, 96), '치명 피해', '+8%'), ((110, 190, 236), '공격 속도', '+3%'), ((150, 214, 120), '받는 피해', '-2%')]
    for k, (col, name, v) in enumerate(lines):
        yy = 138 + k * 13
        c.d.ellipse([S(383), S(yy + 1.6), S(387.4), S(yy + 6)], fill=tuple(col) + (255,))
        c.text(392, yy, name, 6.2, CREAM)
        c.text(594, yy, v, 6.4, col, anchor='ra', bold=True)
    c.text(381, 184, '쓴 점수 4 / 32', 5.6, DIM)
    c.bar(381, 195, 213, 4, 4 / 32, col=GOLD, back=(50, 40, 30))
    c.text(381, 205, '다 찍으면 이 직업의 힘이 약 2배', 5.4, DIM)
    # 오른쪽 아래: 고른 칸
    c.rect(372, 232, 604, 368, fill=(36, 28, 21, 255), r=2)
    c.rect(372, 232, 604, 368, outline=(78, 64, 46, 255), width=.5, r=2)
    y = info_card(c, 372, 232, 604, 368)
    button(c, 381, y + 6, 595, y + 24, '찍기', 'p', sz=7.4)
    c.text(381, 350, '되돌리기 — 직업 안내인 앞에서 10,000 G', 5.4, DIM)
    caption(c, '깔끔해진 곳: 나무는 숫자만 · 「지금 이 나무로 얼마나 올랐나」를 한눈에 (생활 직업은 여기에 레벨 · 경험치 막대도) · 위에는 그 묶음의 직업 다섯(넷)만',
            '아쉬운 점: 오른쪽이 두 판이라 나무가 조금 작아짐 · 다른 묶음의 직업은 [전투] / [생활] 을 한 번 더 눌러야 보임')
    return c.im.convert('RGB')


def main():
    os.makedirs(OUT, exist_ok=True)
    img_clean().save(os.path.join(OUT, 'g2_1_clean.png'))
    img_horizontal().save(os.path.join(OUT, 'g2_2_horizontal.png'))
    img_summary().save(os.path.join(OUT, 'g2_3_summary.png'))
    print('ok')


if __name__ == '__main__':
    main()
