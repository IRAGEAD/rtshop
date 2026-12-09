#!/usr/bin/env python3
"""4.3.0 나머지 직업 시련 시안 (docs/plan_trials_1209.md 의 고를 것 L · M · N · O) — 넷 모두 「공허의 원형 투기장」 (12-09 00:46 말씀대로).
python3 tools/gen_trials_mock.py <폰트 폴더 (Pretendard-Regular/SemiBold.ttf)>
 → docs/design/g7/g7_trials.png (줄마다 한 직업 · 가 · 나 · 다 — 시련관 · 시련 화면 표시 · 해야 할 일)
게임 안 모습이 아니라 「무엇을 하면 이기는 시련인지」를 고르기 위한 그림. 그리는 배율 · 바탕은 gen_promotion_mock 과 같다.
"""
import math, os, random, sys
from PIL import Image, ImageDraw, ImageFont

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
import gen_promotion_mock as G  # noqa: E402
from gen_promotion_mock import S, W, H, P, text, canvas, vgrad, stars  # noqa: E402

FG = (245, 236, 220)
RED = (255, 90, 70)
GOLD = (250, 214, 120)
BLUE = (110, 170, 255)


def arena():
    """공허의 원형 투기장 (시련관 · 손 · 표시 없이)."""
    im, d = canvas()
    vgrad(im, (10, 6, 26), (36, 20, 52), 0, 250 * S)
    vgrad(im, (20, 12, 30), (6, 4, 10), 250 * S, H * S)
    d = ImageDraw.Draw(im, 'RGBA')
    stars(d, 170, 7, 240)
    d.polygon(P(70, 262, 570, 262, 470, 330, 330, 360, 170, 330), fill=(34, 28, 30))
    d.ellipse([60 * S, 196 * S, 580 * S, 300 * S], fill=(92, 86, 88))
    for k, c in ((0.82, (104, 98, 100)), (0.6, (96, 90, 92)), (0.36, (110, 104, 104))):
        rx, ry = 260 * k, 52 * k
        d.ellipse([(320 - rx) * S, (248 - ry) * S, (320 + rx) * S, (248 + ry) * S], outline=(70, 64, 66), width=2 * S, fill=c)
    for ang, hgt in ((200, 70), (235, 96), (305, 96), (340, 66), (160, 50), (20, 54)):
        a = math.radians(ang)
        x, y = 320 + 250 * math.cos(a), 248 + 50 * math.sin(a)
        sc = 0.7 + 0.3 * (y - 198) / 100
        w = 22 * sc
        top = y - hgt * sc
        d.rectangle([(x - w / 2) * S, top * S, (x + w / 2) * S, y * S], fill=(130, 122, 118))
        d.rectangle([(x - w / 2) * S, top * S, (x - w / 2 + 5 * sc) * S, y * S], fill=(150, 142, 138))
        d.polygon(P(x - w / 2, top, x - w / 6, top - 8 * sc, x + w / 5, top - 3 * sc, x + w / 2, top - 10 * sc, x + w / 2, top), fill=(130, 122, 118))
    for x, y in ((178, 214), (462, 214)):
        d.polygon(P(x - 9, y, x + 9, y, x + 5, y + 16, x - 5, y + 16), fill=(60, 50, 44))
        for r, c in ((14, (255, 140, 40, 60)), (9, (255, 170, 60, 160)), (5, (255, 230, 140, 230))):
            d.ellipse([(x - r * 0.7) * S, (y - r * 1.6) * S, (x + r * 0.7) * S, (y + 1) * S], fill=c)
    return im, d


def hud(d, name, frac, counter, counter_col=GOLD, extra=None):
    """위: 시련관 이름 · 체력 줄, 오른쪽: 해야 할 일의 셈. extra = 왼쪽 위의 덧붙임 (시간 · 등불 · 마나 …)."""
    d.rounded_rectangle([180 * S, 14 * S, 460 * S, 46 * S], radius=6 * S, fill=(14, 10, 8, 170))
    text(d, (320, 17), '시련관 · ' + name, 11, FG, True, 'ma')
    d.rounded_rectangle([196 * S, 33 * S, 444 * S, 40 * S], radius=3 * S, fill=(60, 20, 20, 255))
    d.rounded_rectangle([196 * S, 33 * S, (196 + 248 * frac) * S, 40 * S], radius=3 * S, fill=(214, 64, 52, 255))
    tw = 12 + 6.2 * len(counter)
    d.rounded_rectangle([474 * S, 18 * S, (474 + tw) * S, 42 * S], radius=6 * S, fill=(14, 10, 8, 170))
    text(d, (474 + tw / 2, 23), counter, 11, counter_col, True, 'ma')
    if extra:
        lab, val, col, f = extra
        d.rounded_rectangle([20 * S, 18 * S, 166 * S, 42 * S], radius=6 * S, fill=(14, 10, 8, 170))
        text(d, (28, 23), lab, 10, FG, True)
        if f is None:
            text(d, (158, 23), val, 11, col, True, 'ra')
        else:
            d.rounded_rectangle([82 * S, 27 * S, 158 * S, 33 * S], radius=3 * S, fill=(40, 34, 30, 255))
            d.rounded_rectangle([82 * S, 27 * S, (82 + 76 * f) * S, 33 * S], radius=3 * S, fill=col + (255,))


def ring_signal(d, cx, cy, now=True):
    for r, w, a in ((34, 3, 230), (14, 2, 200)):
        d.ellipse([(cx - r) * S, (cy - r) * S, (cx + r) * S, (cy + r) * S], outline=RED + (a,), width=w * S)
    d.ellipse([(cx - 3) * S, (cy - 3) * S, (cx + 3) * S, (cy + 3) * S], fill=(255, 240, 220, 230))
    if now:
        text(d, (cx, cy + 40), '지금!', 12, (255, 120, 96), True, 'ma')


def note(d, x, y, s, col=FG, size=10.5, anchor='la'):
    tw = len(s) * size * 0.92
    x0 = x - (tw / 2 if anchor == 'ma' else 0)
    d.rounded_rectangle([(x0 - 6) * S, (y - 3) * S, (x0 + tw + 6) * S, (y + size + 5) * S], radius=5 * S, fill=(14, 10, 8, 175))
    text(d, (x0, y), s, size, col, True)


def arrow(d, x0, y0, x1, y1, col, w=3):
    d.line([(x0 * S, y0 * S), (x1 * S, y1 * S)], fill=col, width=int(w * S))
    a = math.atan2(y1 - y0, x1 - x0)
    for s_ in (2.6, -2.6):
        d.line([(x1 * S, y1 * S), ((x1 - 10 * math.cos(a + s_ * 0.2)) * S, (y1 - 10 * math.sin(a + s_ * 0.2)) * S)], fill=col, width=int(w * S))


# ---------------------------------------------------------------- 시련관 (실루엣)

def body(d, cx, base, h, col, wide=1.0):
    s = h / 100.0
    d.ellipse([(cx - 8 * s) * S, (base - h) * S, (cx + 8 * s) * S, (base - h + 16 * s) * S], fill=col)
    d.polygon(P(cx - 17 * s * wide, base - h + 18 * s, cx + 17 * s * wide, base - h + 18 * s, cx + 12 * s * wide, base - 46 * s, cx - 12 * s * wide, base - 46 * s), fill=col)
    d.polygon(P(cx - 12 * s * wide, base - 46 * s, cx - 2 * s, base - 46 * s, cx - 5 * s, base, cx - 14 * s * wide, base), fill=col)
    d.polygon(P(cx + 2 * s, base - 46 * s, cx + 12 * s * wide, base - 46 * s, cx + 14 * s * wide, base, cx + 5 * s, base), fill=col)
    return s


def giant(d, cx, base, h, raised=True):
    col = (24, 12, 12)
    s = body(d, cx, base, h, col, 1.45)
    d.ellipse([(cx - 4 * s) * S, (base - h + 6 * s) * S, (cx - 1 * s) * S, (base - h + 9 * s) * S], fill=(255, 80, 60))
    d.ellipse([(cx + 1 * s) * S, (base - h + 6 * s) * S, (cx + 4 * s) * S, (base - h + 9 * s) * S], fill=(255, 80, 60))
    if raised:   # 두 손으로 도끼를 머리 위로
        d.polygon(P(cx - 22 * s, base - h + 20 * s, cx - 8 * s, base - h - 18 * s, cx - 3 * s, base - h - 15 * s, cx - 14 * s, base - h + 24 * s), fill=col)
        d.polygon(P(cx + 22 * s, base - h + 20 * s, cx + 8 * s, base - h - 18 * s, cx + 3 * s, base - h - 15 * s, cx + 14 * s, base - h + 24 * s), fill=col)
        d.line([(cx * S, (base - h - 20 * s) * S), (cx * S, (base - h - 70 * s) * S)], fill=(90, 64, 40), width=int(4 * s * S))
        d.polygon(P(cx, base - h - 64 * s, cx + 30 * s, base - h - 80 * s, cx + 34 * s, base - h - 54 * s, cx, base - h - 50 * s), fill=(170, 60, 50))
        d.polygon(P(cx, base - h - 64 * s, cx - 30 * s, base - h - 80 * s, cx - 34 * s, base - h - 54 * s, cx, base - h - 50 * s), fill=(150, 50, 44))
    else:
        d.polygon(P(cx + 22 * s, base - h + 20 * s, cx + 34 * s, base - 40 * s, cx + 28 * s, base - 38 * s, cx + 14 * s, base - h + 26 * s), fill=col)
        d.line([((cx + 32 * s) * S, (base - 40 * s) * S), ((cx + 58 * s) * S, (base - 2 * s) * S)], fill=(90, 64, 40), width=int(4 * s * S))
        d.polygon(P(cx + 56 * s, base - 8 * s, cx + 76 * s, base - 22 * s, cx + 78 * s, base + 4 * s, cx + 60 * s, base + 6 * s), fill=(170, 60, 50))


def guardian(d, cx, base, h, hammer_up=True):
    col = (22, 22, 30)
    s = body(d, cx, base, h, col, 1.3)
    d.rectangle([(cx - 6 * s) * S, (base - h + 6 * s) * S, (cx + 6 * s) * S, (base - h + 9 * s) * S], fill=(120, 200, 255))   # 투구 틈
    if hammer_up:
        d.polygon(P(cx + 18 * s, base - h + 20 * s, cx + 30 * s, base - h - 10 * s, cx + 35 * s, base - h - 8 * s, cx + 24 * s, base - h + 24 * s), fill=col)
        d.line([((cx + 33 * s) * S, (base - h - 8 * s) * S), ((cx + 33 * s) * S, (base - h - 60 * s) * S)], fill=(110, 100, 92), width=int(4 * s * S))
        d.rounded_rectangle([(cx + 14 * s) * S, (base - h - 80 * s) * S, (cx + 52 * s) * S, (base - h - 56 * s) * S], radius=int(3 * s * S), fill=(150, 150, 160))
    # 왼팔의 큰 방패
    d.rounded_rectangle([(cx - 40 * s) * S, (base - h + 20 * s) * S, (cx - 14 * s) * S, (base - 30 * s) * S], radius=int(5 * s * S), fill=(70, 74, 90))
    d.rounded_rectangle([(cx - 36 * s) * S, (base - h + 24 * s) * S, (cx - 18 * s) * S, (base - 34 * s) * S], radius=int(4 * s * S), outline=(160, 170, 190), width=int(1.5 * s * S))


def hunter(d, cx, base, h, target=False, shield_up=True):
    col = (14, 22, 16)
    s = body(d, cx, base, h, col, 0.9)
    d.polygon(P(cx - 9 * s, base - h + 2 * s, cx + 9 * s, base - h + 2 * s, cx, base - h - 10 * s), fill=col)   # 두건
    # 활 (오른손)
    d.arc([(cx + 10 * s) * S, (base - h + 4 * s) * S, (cx + 40 * s) * S, (base - 40 * s) * S], 270, 90, fill=(140, 100, 60), width=int(3 * s * S))
    d.line([((cx + 25 * s) * S, (base - h + 4 * s) * S), ((cx + 25 * s) * S, (base - 40 * s) * S)], fill=(220, 220, 210, 200), width=max(1, int(1 * s * S)))
    if shield_up:   # 왼팔의 둥근 방패 (가슴을 가림)
        d.ellipse([(cx - 22 * s) * S, (base - h + 16 * s) * S, (cx + 4 * s) * S, (base - h + 46 * s) * S], fill=(80, 90, 70), outline=(170, 180, 150), width=int(1.5 * s * S))
    if target:
        tx, ty = cx, base - h + 30 * s
        for r, c in ((9, (255, 220, 90, 90)), (6, (255, 220, 90, 200)), (3, (255, 255, 230, 255))):
            d.ellipse([(tx - r * s) * S, (ty - r * s) * S, (tx + r * s) * S, (ty + r * s) * S], fill=c)


def sage(d, cx, base, h, bubble=True, cracks=False):
    col = (16, 14, 34)
    s = h / 100.0
    d.ellipse([(cx - 8 * s) * S, (base - h) * S, (cx + 8 * s) * S, (base - h + 16 * s) * S], fill=col)
    d.polygon(P(cx - 14 * s, base - h + 16 * s, cx + 14 * s, base - h + 16 * s, cx + 24 * s, base, cx - 24 * s, base), fill=col)   # 긴 옷
    d.polygon(P(cx - 9 * s, base - h + 1 * s, cx + 9 * s, base - h + 1 * s, cx, base - h - 22 * s), fill=col)   # 뾰족 모자
    d.line([((cx + 22 * s) * S, (base - 2 * s) * S), ((cx + 26 * s) * S, (base - h - 14 * s) * S)], fill=(120, 96, 70), width=int(3 * s * S))
    for r, c in ((7, (140, 200, 255, 90)), (4, (190, 230, 255, 230))):
        d.ellipse([(cx + 26 * s - r * s) * S, (base - h - 14 * s - r * s) * S, (cx + 26 * s + r * s) * S, (base - h - 14 * s + r * s) * S], fill=c)
    if bubble:
        r = h * 0.72
        cy = base - h * 0.5
        d.ellipse([(cx - r) * S, (cy - r) * S, (cx + r) * S, (cy + r) * S], fill=(90, 160, 255, 40), outline=(140, 200, 255, 220), width=2 * S)
        if cracks:
            for a0 in (210, 300, 20):
                a = math.radians(a0)
                x0, y0 = cx + r * math.cos(a), cy + r * math.sin(a)
                pts = [(x0, y0)]
                for k in range(3):
                    a += math.radians(random.Random(a0 + k).uniform(-30, 30))
                    x0, y0 = x0 - 9 * math.cos(a), y0 - 9 * math.sin(a)
                    pts.append((x0, y0))
                d.line([(x * S, y * S) for x, y in pts], fill=(255, 255, 255, 230), width=int(1.4 * S))


def mob(d, x, y, sc=1.0, col=(30, 26, 40), eye=(255, 120, 90)):
    d.ellipse([(x - 5 * sc) * S, (y - 22 * sc) * S, (x + 5 * sc) * S, (y - 12 * sc) * S], fill=col)
    d.polygon(P(x - 7 * sc, y - 12 * sc, x + 7 * sc, y - 12 * sc, x + 6 * sc, y, x - 6 * sc, y), fill=col)
    d.ellipse([(x - 2.5 * sc) * S, (y - 19 * sc) * S, (x - 0.5 * sc) * S, (y - 17 * sc) * S], fill=eye)
    d.ellipse([(x + 0.5 * sc) * S, (y - 19 * sc) * S, (x + 2.5 * sc) * S, (y - 17 * sc) * S], fill=eye)


def spirit(d, x, y, r=6):
    for k, a in ((2.2, 50), (1.5, 120), (1.0, 230)):
        d.ellipse([(x - r * k) * S, (y - r * k) * S, (x + r * k) * S, (y + r * k) * S], fill=(150, 210, 255, a))


# ---------------------------------------------------------------- 손 (1인칭)

def hand_axe(d):
    d.polygon(P(548, 360, 640, 360, 640, 296, 596, 312), fill=(70, 56, 44))
    d.line(P(590, 318, 520, 214), fill=(110, 80, 50), width=5 * S)
    d.polygon(P(516, 206, 548, 190, 556, 232, 528, 236), fill=(190, 196, 206))


def hand_shield(d, raised=False):
    if raised:
        d.rounded_rectangle([170 * S, 230 * S, 330 * S, 380 * S], radius=14 * S, fill=(78, 70, 64))
        d.rounded_rectangle([180 * S, 240 * S, 320 * S, 380 * S], radius=12 * S, outline=(200, 170, 90), width=3 * S)
        d.line(P(250, 244, 250, 370), fill=(200, 170, 90), width=3 * S)
    else:
        d.polygon(P(20, 360, 120, 360, 110, 280, 40, 270), fill=(78, 70, 64))
        d.polygon(P(30, 352, 108, 352, 100, 286, 46, 278), outline=(200, 170, 90), width=2 * S)
    G.hand_sword(d)


def hand_bow(d, focus=0.7):
    d.arc([420 * S, 160 * S, 600 * S, 400 * S], 200, 340, fill=(140, 100, 60), width=6 * S)
    d.line(P(436, 238, 520, 300), fill=(230, 230, 220), width=1 * S)
    d.line(P(584, 238, 520, 300), fill=(230, 230, 220), width=1 * S)
    d.line(P(520, 300, 470, 200), fill=(200, 190, 170), width=2 * S)   # 당긴 화살
    # 가운데 집중 고리
    cx, cy = 320, 186
    d.arc([(cx - 22) * S, (cy - 22) * S, (cx + 22) * S, (cy + 22) * S], -90, -90 + 360 * focus, fill=GOLD + (230,), width=3 * S)
    text(d, (cx, cy + 26), '집중', 10, GOLD, True, 'ma')


def hand_staff(d):
    d.polygon(P(548, 360, 640, 360, 640, 296, 596, 312), fill=(60, 50, 70))
    d.line(P(594, 316, 540, 200), fill=(120, 96, 70), width=5 * S)
    for r, c in ((14, (140, 200, 255, 80)), (8, (190, 230, 255, 230))):
        d.ellipse([(540 - r) * S, (196 - r) * S, (540 + r) * S, (196 + r) * S], fill=c)


# ---------------------------------------------------------------- 칸 열둘

def fighter_a():
    im, d = arena()
    giant(d, 320, 250, 96, raised=True)
    # 내 발밑에 퍼지는 붉은 원 → 밖으로 피함
    d.ellipse([200 * S, 292 * S, 440 * S, 352 * S], fill=(255, 60, 40, 70), outline=(255, 90, 60, 230), width=3 * S)
    arrow(d, 320, 330, 470, 318, (255, 236, 180, 255), 3)
    note(d, 448, 290, '원 밖으로!', (255, 236, 180))
    hand_axe(d)
    hud(d, '분노의 거인', 0.7, '피하기 1 / 3')
    return im


def fighter_b():
    im, d = arena()
    giant(d, 320, 250, 96, raised=False)
    # 갑옷 금 (깨지는 중)
    for x0, y0 in ((306, 196), (330, 204)):
        d.line(P(x0, y0, x0 + 6, y0 + 10, x0 + 1, y0 + 18, x0 + 8, y0 + 26), fill=(255, 220, 120, 240), width=2 * S)
    hand_axe(d)
    hud(d, '분노의 거인', 0.62, '갑옷 깨기 1 / 3')
    # 투지 다섯 칸 (셋 참)
    d.rounded_rectangle([230 * S, 316 * S, 410 * S, 344 * S], radius=6 * S, fill=(14, 10, 8, 175))
    text(d, (244, 322), '투지', 11, FG, True)
    for i in range(5):
        x = 286 + i * 23
        d.rounded_rectangle([x * S, 323 * S, (x + 18) * S, 337 * S], radius=3 * S, fill=(255, 130, 60, 255) if i < 3 else (60, 44, 36, 255))
    note(d, 320, 292, '맞으며 투지 5겹 → 그때 치면 갑옷이 깨짐', (255, 210, 150), 10, 'ma')
    return im


def fighter_c():
    im, d = arena()
    giant(d, 470, 236, 60, raised=False)
    for x, y, sc in ((170, 262, 1.6), (230, 276, 1.9), (390, 280, 2.0), (120, 248, 1.3), (300, 258, 1.5), (520, 270, 1.7), (440, 296, 2.2)):
        mob(d, x, y, sc)
    hand_axe(d)
    hud(d, '분노의 거인', 1.0, '버티기', GOLD, ('남은 시간', '0:42', GOLD, None))
    note(d, 320, 316, '몰려드는 졸개를 60초 버티면 거인이 내려옴', (255, 210, 150), 10, 'ma')
    return im


def guardian_a():
    im, d = arena()
    guardian(d, 320, 250, 92, hammer_up=True)
    ring_signal(d, 320, 186, now=True)
    hand_shield(d, raised=True)
    hud(d, '철의 파수꾼', 0.7, '막기 1 / 3')
    note(d, 470, 300, '방패를 들고 큰 망치를 받기', (255, 210, 150), 10, 'ma')
    return im


def guardian_b():
    im, d = arena()
    # 가운데 기억의 등불 (받침 위)
    d.polygon(P(306, 252, 334, 252, 330, 238, 310, 238), fill=(80, 70, 60))
    for r, c in ((22, (255, 200, 90, 50)), (14, (255, 210, 110, 120)), (8, (255, 240, 180, 240))):
        d.ellipse([(320 - r * 0.7) * S, (226 - r) * S, (320 + r * 0.7) * S, (236 + r * 0.2) * S], fill=c)
    guardian(d, 520, 230, 56, hammer_up=False)
    for x, y, sc in ((150, 254, 1.4), (200, 270, 1.6), (450, 270, 1.5)):
        mob(d, x, y, sc)
    for x0, y0, x1, y1 in ((120, 190, 290, 224), (560, 180, 352, 222), (180, 140, 300, 214)):
        d.line([(x0 * S, y0 * S), (x1 * S, y1 * S)], fill=(230, 220, 200, 200), width=2 * S)
    hand_shield(d, raised=False)
    hud(d, '철의 파수꾼', 1.0, '지키기', GOLD, ('등불', '', (255, 200, 90), 0.72))
    note(d, 320, 300, '등불을 노리는 화살 · 몹을 막으며 75초', (255, 210, 150), 10, 'ma')
    text(d, (320, 50), '남은 시간 0:51', 10, FG, True, 'ma')
    return im


def guardian_c():
    im, d = arena()
    # 마당 가장자리의 빛나는 고리 (밖으로 밀려나면 하나)
    d.ellipse([70 * S, 200 * S, 570 * S, 298 * S], outline=(255, 210, 120, 200), width=3 * S)
    guardian(d, 320, 238, 80, hammer_up=False)
    for k in range(4):   # 돌진 선
        y = 196 + k * 12
        d.line(P(250, y, 286, y), fill=(255, 255, 255, 150), width=2 * S)
        d.line(P(354, y, 390, y), fill=(255, 255, 255, 150), width=2 * S)
    hand_shield(d, raised=True)
    hud(d, '철의 파수꾼', 0.7, '막기 1 / 3 · 밀려남 1 / 3', GOLD)
    note(d, 470, 300, '돌진을 막아 고리 안에 버티기', (255, 210, 150), 10, 'ma')
    return im


def hunter_a():
    im, d = arena()
    # 둘레를 도는 길 (점선)
    for a0 in range(0, 360, 12):
        a = math.radians(a0)
        x, y = 320 + 230 * math.cos(a), 236 + 44 * math.sin(a)
        d.ellipse([(x - 1.6) * S, (y - 1.6) * S, (x + 1.6) * S, (y + 1.6) * S], fill=(255, 255, 255, 120))
    hunter(d, 440, 236, 70, target=False, shield_up=True)
    hunter(d, 200, 226, 62, target=True, shield_up=False)
    note(d, 200, 120, '멈춰 쏠 때만 과녁이 드러남', (255, 230, 150), 10, 'ma')
    hand_bow(d, 0.75)
    hud(d, '바람의 사냥꾼', 0.7, '맞히기 1 / 3')
    return im


def hunter_b():
    im, d = arena()
    hunter(d, 320, 236, 72, target=False, shield_up=False)
    for x, y in ((210, 268), (300, 290), (420, 276), (370, 312), (160, 300), (480, 300)):
        d.ellipse([(x - 30) * S, (y - 8) * S, (x + 30) * S, (y + 8) * S], fill=(255, 60, 40, 60), outline=(255, 90, 60, 220), width=2 * S)
        d.line(P(x + 10, y - 70, x, y - 4), fill=(230, 220, 200, 200), width=2 * S)
    arrow(d, 300, 340, 150, 340, (255, 236, 180, 255), 3)
    hand_bow(d, 0.4)
    hud(d, '바람의 사냥꾼', 0.6, '맞히기 4 / 10')
    note(d, 320, 132, '화살비를 피하며 — 맞으면 집중이 끊김', (255, 210, 150), 10, 'ma')
    return im


def hunter_c():
    im, d = arena()
    # 기둥 위의 과녁 (멀수록 작게)
    for (x, y, r, lit) in ((178, 140, 9, False), (452, 120, 7, True), (250, 108, 5, False), (380, 98, 4, False)):
        d.rectangle([(x - 3) * S, y * S, (x + 3) * S, (y + 90 - r * 4) * S], fill=(120, 112, 108))
        for k, c in ((1.0, (240, 240, 230)), (0.66, (220, 60, 50)), (0.33, (240, 240, 230))):
            d.ellipse([(x - r * 1.6 * k) * S, (y - r * 1.6 * k) * S, (x + r * 1.6 * k) * S, (y + r * 1.6 * k) * S], fill=c)
        if lit:
            d.ellipse([(x - r * 3) * S, (y - r * 3) * S, (x + r * 3) * S, (y + r * 3) * S], outline=(255, 220, 90, 220), width=2 * S)
    hunter(d, 320, 250, 60, target=False, shield_up=True)
    hand_bow(d, 0.9)
    hud(d, '바람의 사냥꾼', 1.0, '과녁 2 / 5', GOLD, ('남은 시간', '0:20', GOLD, None))
    note(d, 320, 300, '점점 멀고 작아지는 과녁 → 마지막에 사냥꾼', (255, 210, 150), 10, 'ma')
    return im


def sorcerer_a():
    im, d = arena()
    sage(d, 320, 250, 84, bubble=True, cracks=True)
    for x, y in ((180, 200), (470, 190), (240, 150), (420, 140)):
        spirit(d, x, y)
    hand_staff(d)
    hud(d, '별의 현자', 0.8, '보호막 1 / 3', GOLD, ('마나', '', BLUE, 0.22))
    note(d, 320, 300, '정령을 주문으로 잡아 마나를 채워 보호막 깨기', (180, 220, 255), 10, 'ma')
    return im


def sorcerer_b():
    im, d = arena()
    sage(d, 320, 250, 84, bubble=False)
    for (x, y, c) in ((280, 176, (255, 120, 90)), (370, 150, (120, 220, 140)), (240, 128, (170, 140, 255))):
        for r, a in ((14, 60), (9, 140), (5, 240)):
            d.ellipse([(x - r) * S, (y - r) * S, (x + r) * S, (y + r) * S], fill=c + (a,))
    ring_signal(d, 280, 176, now=False)
    hand_staff(d)
    hud(d, '별의 현자', 0.7, '맞받기 2 / 5')
    note(d, 320, 300, '날아오는 별빛 구슬을 주문으로 맞혀 터뜨리기', (180, 220, 255), 10, 'ma')
    return im


def sorcerer_c():
    im, d = arena()
    sage(d, 450, 236, 64, bubble=False)
    for x, y in ((180, 200), (250, 170), (320, 210), (380, 160), (140, 160)):
        spirit(d, x, y, 5)
    hand_staff(d)
    hud(d, '별의 현자', 1.0, '버티기', GOLD, ('마나', '', BLUE, 0.48))
    text(d, (93, 48), '▼ 계속 줄어듦', 9, (160, 200, 255), True)
    text(d, (320, 50), '남은 시간 1:12', 10, FG, True, 'ma')
    note(d, 320, 300, '마나가 바닥나지 않게 90초 → 현자를 쓰러뜨리기', (180, 220, 255), 10, 'ma')
    return im


ROWS = [
    ('L · 파이터 (전사) 시련 — 1차 능력 「투지」 (맞을 때마다 피해 +4%, 최대 5겹)', [
        ('가 · 땅울림 피하기', '거인이 도끼를 들면 발밑에 붉은 원 → 밖으로 피하면 도끼가 박혀 3초 비틀', fighter_a),
        ('나 · 맞으며 몰아치기', '연타를 맞아 투지 5겹을 채운 채 치면 갑옷이 깨짐 (투지를 바로 익힘)', fighter_b),
        ('다 · 무리 버티기', '졸개 무리를 60초 버틴 뒤 내려온 거인을 쓰러뜨리기', fighter_c)]),
    ('M · 가디언 (탱커) 시련 — 1차 능력 「굳건한 방패」 (막으면 3초 피해 −15% · 밀려나지 않음)', [
        ('가 · 큰 망치 막기', '블레이드 시련과 같은 틀: 신호 뒤 방패로 막으면 반동으로 비틀', guardian_a),
        ('나 · 등불 지키기', '가운데 「기억의 등불」을 노리는 화살 · 몹을 75초 막아 내기', guardian_b),
        ('다 · 밀려나지 않기', '돌진을 막아 빛나는 고리 안에 버티기 (밖으로 3번이면 짐)', guardian_c)]),
    ('N · 헌터 (궁수) 시련 — 1차 능력 「집중」 (끝까지 당겨 1초 → 반드시 치명 + 20%)', [
        ('가 · 드러나는 과녁', '둘레를 도는 사냥꾼은 방패로 막다가 멈춰 쏠 때만 과녁이 빛남', hunter_a),
        ('나 · 피하며 쏘기', '바닥의 붉은 원 (화살비)을 피하며 맞히기 — 맞으면 집중이 끊김', hunter_b),
        ('다 · 먼 과녁', '기둥 위 과녁 다섯 (점점 멀고 작게) 을 시간 안에 → 마지막 사냥꾼', hunter_c)]),
    ('O · 소서러 (마법사) 시련 — 1차 능력 「마나 순환」 (주문으로 몹을 잡으면 최대 마나 5%)', [
        ('가 · 보호막 깨기', '보호막은 주문으로만 깨짐 · 정령을 잡아 마나를 채우며 3번', sorcerer_a),
        ('나 · 주문 맞받기', '날아오는 별빛 구슬을 주문으로 맞혀 터뜨리기 (놓치면 큰 피해)', sorcerer_b),
        ('다 · 마나 버티기', '마나가 계속 줄어드는 방 — 정령을 잡아 90초 버틴 뒤 현자', sorcerer_c)]),
]


def main():
    root = os.path.join(os.path.dirname(HERE), 'docs', 'design', 'g7')
    os.makedirs(root, exist_ok=True)
    pw, ph = 560, 315   # 칸 크기 (W × H 를 줄임)
    pad, top, row_h = 24, 110, 315 + 108
    cols = 3
    im = Image.new('RGB', (pad + (pw + pad) * cols, top + row_h * len(ROWS) + 10), (30, 23, 17))
    d = ImageDraw.Draw(im)
    tf = ImageFont.truetype(os.path.join(G.FONTS, 'Pretendard-SemiBold.ttf'), 30)
    sf = ImageFont.truetype(os.path.join(G.FONTS, 'Pretendard-Regular.ttf'), 17)
    rf = ImageFont.truetype(os.path.join(G.FONTS, 'Pretendard-SemiBold.ttf'), 20)
    lf = ImageFont.truetype(os.path.join(G.FONTS, 'Pretendard-SemiBold.ttf'), 19)
    nf = ImageFont.truetype(os.path.join(G.FONTS, 'Pretendard-Regular.ttf'), 14)
    d.text((pad, 18), '4.3.0 나머지 직업 시련 시안 (g7 — 고를 것 L · M · N · O)', font=tf, fill=(236, 196, 96))
    d.text((pad, 60), '넷 모두 「공허의 원형 투기장」, 이기면 블레이드처럼 [전직하기]. 줄마다 하나씩 골라 주세요 — 시련관 체력 · 틈 · 시간 같은 수치는 고르신 뒤에 따로 여쭙니다.',
           font=sf, fill=(222, 210, 190))
    for r, (title, panels) in enumerate(ROWS):
        y0 = top + r * row_h
        d.text((pad, y0), title, font=rf, fill=(240, 214, 150))
        for c, (name, note_, fn) in enumerate(panels):
            x = pad + c * (pw + pad)
            p = fn().resize((pw, ph), Image.LANCZOS)
            im.paste(p, (x, y0 + 32))
            d.rectangle([x - 1, y0 + 31, x + pw, y0 + 32 + ph], outline=(90, 72, 52))
            d.text((x, y0 + 32 + ph + 8), name, font=lf, fill=(240, 226, 200))
            d.text((x, y0 + 32 + ph + 34), note_, font=nf, fill=(196, 182, 160))
    out = os.path.join(root, 'g7_trials.png')
    im.save(out)
    print(out, im.size)


if __name__ == '__main__':
    main()
