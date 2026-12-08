#!/usr/bin/env python3
"""4.2.0 전직 · 직업 시련 시안 (docs/plan_promotion_1208.md 의 고를 것 H · J).
python3 tools/gen_promotion_mock.py <폰트 폴더 (Pretendard-Regular/SemiBold.ttf)>
 → docs/design/g5/g5_trial_rooms.png (시련 방 셋 — 가 공허의 원형 투기장 · 나 옛 수련장 · 다 거울의 방, 시련 화면 표시 함께)
 → docs/design/g6/g6_promotion_screens.png (전직 화면 셋 — 가 두 장의 카드 · 나 갈림길 · 다 직업 화면 안의 전직 탭)
그림은 2배로 그려 줄인다. 게임 안 모습이 아니라 「어떤 느낌 · 배치인지」를 고르기 위한 그림.
"""
import math, os, random, sys
from PIL import Image, ImageDraw, ImageFilter, ImageFont

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
from skill_icons import Pen, sword, shield, heater

S = 2                      # 그리는 배율
W, H = 640, 360            # 칸 하나 (게임 화면 16:9)
FONTS = sys.argv[1] if len(sys.argv) > 1 else '/tmp/fonts/pick'


def F(size, bold=False):
    return ImageFont.truetype(os.path.join(FONTS, 'Pretendard-SemiBold.ttf' if bold else 'Pretendard-Regular.ttf'), int(size * S))


def canvas(bg=(0, 0, 0)):
    im = Image.new('RGB', (W * S, H * S), bg)
    return im, ImageDraw.Draw(im, 'RGBA')


def vgrad(im, top, bottom, y0=0, y1=None):
    d = ImageDraw.Draw(im)
    y1 = H * S if y1 is None else y1
    for y in range(y0, y1):
        t = (y - y0) / max(1, y1 - y0)
        d.line([(0, y), (W * S, y)], fill=tuple(int(a + (b - a) * t) for a, b in zip(top, bottom)))


def P(*xy):
    return [(x * S, y * S) for x, y in zip(xy[0::2], xy[1::2])]


def text(d, xy, s, size, fill, bold=False, anchor='la'):
    d.text((xy[0] * S, xy[1] * S), s, font=F(size, bold), fill=fill, anchor=anchor)


def icon(im, fn, x, y, size, col):
    p = Pen(int(size * S), col)
    fn(p)
    ic = p.done()
    im.paste(ic, (int(x * S), int(y * S)), ic)


def stars(d, n, seed, y_max):
    rnd = random.Random(seed)
    for _ in range(n):
        x, y, r = rnd.uniform(0, W), rnd.uniform(0, y_max), rnd.choice([0.5, 0.6, 0.8, 1.1])
        a = rnd.randint(90, 230)
        d.ellipse([(x - r) * S, (y - r) * S, (x + r) * S, (y + r) * S], fill=(230, 225, 255, a))


def master(d, cx, base, h, body, edge, glow=None):
    """시련관 그림자 (사람 모양 실루엣 + 붉게 빛나는 칼)."""
    s = h / 100.0
    hx = cx
    d.ellipse([(hx - 7 * s) * S, (base - h) * S, (hx + 7 * s) * S, (base - h + 14 * s) * S], fill=body)
    d.polygon(P(hx - 15 * s, base - h + 16 * s, hx + 15 * s, base - h + 16 * s, hx + 11 * s, base - 46 * s, hx - 11 * s, base - 46 * s), fill=body)
    d.polygon(P(hx - 11 * s, base - 46 * s, hx - 2 * s, base - 46 * s, hx - 5 * s, base, hx - 13 * s, base), fill=body)
    d.polygon(P(hx + 2 * s, base - 46 * s, hx + 11 * s, base - 46 * s, hx + 13 * s, base, hx + 5 * s, base), fill=body)
    d.polygon(P(hx - 15 * s, base - h + 18 * s, hx - 22 * s, base - 52 * s, hx - 17 * s, base - 50 * s, hx - 10 * s, base - h + 24 * s), fill=body)   # 왼팔
    d.polygon(P(hx + 15 * s, base - h + 18 * s, hx + 30 * s, base - h + 34 * s, hx + 27 * s, base - h + 38 * s, hx + 11 * s, base - h + 26 * s), fill=body)
    # 칼 (오른손에서 위로 비스듬히)
    x0, y0 = hx + 29 * s, base - h + 36 * s
    x1, y1 = hx + 58 * s, base - h - 8 * s
    if glow:
        for w, a in ((9, 40), (6, 80), (4, 140)):
            d.line([(x0 * S, y0 * S), (x1 * S, y1 * S)], fill=glow[:3] + (a,), width=int(w * s * S))
    d.line([(x0 * S, y0 * S), (x1 * S, y1 * S)], fill=edge, width=max(2, int(2.2 * s * S)))
    d.line([((x0 - 5 * s) * S, (y0 + 4 * s) * S), ((x0 + 5 * s) * S, (y0 - 4 * s) * S)], fill=body, width=int(3 * s * S))


def hand_sword(d, glint=(220, 225, 235)):
    """1인칭 오른쪽 아래의 검 (내 손)."""
    d.polygon(P(548, 360, 640, 360, 640, 296, 596, 312), fill=(70, 56, 44))                     # 손 · 소매
    d.polygon(P(560, 318, 606, 300, 612, 312, 568, 330), fill=(120, 96, 52))                     # 코등이
    d.polygon(P(574, 312, 600, 302, 520, 196, 508, 202), fill=glint)                             # 날
    d.line(P(587, 307, 514, 199), fill=(160, 168, 182), width=1 * S)


def trial_hud(im, d, light=False):
    """시련 화면 표시: 위 시련관 체력 줄 · 튕겨내기 횟수, 가운데 신호 고리."""
    fg = (245, 236, 220)
    d.rounded_rectangle([180 * S, 14 * S, 460 * S, 46 * S], radius=6 * S, fill=(14, 10, 8, 170))
    text(d, (320, 17), '시련관 · 검의 그림자', 11, fg, True, 'ma')
    d.rounded_rectangle([196 * S, 33 * S, 444 * S, 40 * S], radius=3 * S, fill=(60, 20, 20, 255))
    d.rounded_rectangle([196 * S, 33 * S, 352 * S, 40 * S], radius=3 * S, fill=(214, 64, 52, 255))
    d.rounded_rectangle([474 * S, 18 * S, 572 * S, 42 * S], radius=6 * S, fill=(14, 10, 8, 170))
    text(d, (523, 23), '튕겨내기 1 / 3', 11, (250, 214, 120), True, 'ma')
    # 신호 고리 (좁혀지는 고리 + 안쪽 과녁)
    cx, cy = 320, 186
    for r, w, a in ((34, 3, 230), (14, 2, 200)):
        d.ellipse([(cx - r) * S, (cy - r) * S, (cx + r) * S, (cy + r) * S], outline=(255, 90, 70, a), width=w * S)
    d.ellipse([(cx - 3) * S, (cy - 3) * S, (cx + 3) * S, (cy + 3) * S], fill=(255, 240, 220, 230))
    text(d, (cx, cy + 40), '지금!', 12, (255, 120, 96), True, 'ma')


def room_void():
    im, d = canvas()
    vgrad(im, (10, 6, 26), (36, 20, 52), 0, 250 * S)
    vgrad(im, (20, 12, 30), (6, 4, 10), 250 * S, H * S)
    d = ImageDraw.Draw(im, 'RGBA')
    stars(d, 170, 7, 240)
    # 떠 있는 둥근 돌 마당 (아래로 깎인 바위)
    d.polygon(P(70, 262, 570, 262, 470, 330, 330, 360, 170, 330), fill=(34, 28, 30))
    d.ellipse([60 * S, 196 * S, 580 * S, 300 * S], fill=(92, 86, 88))
    for k, c in ((0.82, (104, 98, 100)), (0.6, (96, 90, 92)), (0.36, (110, 104, 104))):
        rx, ry = 260 * k, 52 * k
        d.ellipse([(320 - rx) * S, (248 - ry) * S, (320 + rx) * S, (248 + ry) * S], outline=(70, 64, 66), width=2 * S, fill=c)
    # 기둥 (부서진 것) · 불화로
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
    master(d, 320, 252, 92, (16, 10, 18), (255, 120, 110), glow=(255, 60, 50))
    hand_sword(d)
    trial_hud(im, d)
    return im


def room_dojo():
    im, d = canvas((46, 30, 20))
    d = ImageDraw.Draw(im, 'RGBA')
    # 뒤 벽 (종이 문 격자)
    d.rectangle([0, 40 * S, W * S, 196 * S], fill=(212, 190, 150))
    for x in range(40, 640, 70):
        d.rectangle([x * S, 40 * S, (x + 60) * S, 196 * S], fill=(232, 214, 176))
        for gx in range(1, 4):
            d.line([((x + gx * 15) * S, 40 * S), ((x + gx * 15) * S, 196 * S)], fill=(150, 110, 70), width=S)
        for gy in range(1, 6):
            d.line([(x * S, (40 + gy * 26) * S), ((x + 60) * S, (40 + gy * 26) * S)], fill=(150, 110, 70), width=S)
    d.rectangle([0, 0, W * S, 44 * S], fill=(70, 44, 26))
    d.rectangle([0, 190 * S, W * S, 200 * S], fill=(80, 50, 30))
    # 마루 (원근)
    d.polygon(P(0, 200, 640, 200, 640, 360, 0, 360), fill=(150, 100, 58))
    for i in range(-14, 15):
        x0 = 320 + i * 26
        x1 = 320 + i * 120
        d.line([(x0 * S, 200 * S), (x1 * S, 360 * S)], fill=(118, 76, 42), width=S)
    for y in (214, 236, 268, 312):
        d.line([(0, y * S), (W * S, y * S)], fill=(130, 86, 48, 120), width=S)
    # 기둥
    for x, w in ((60, 26), (580, 26), (200, 16), (440, 16)):
        d.rectangle([(x - w / 2) * S, 0, (x + w / 2) * S, (200 + (w - 16) * 4) * S], fill=(92, 52, 28))
        d.rectangle([(x - w / 2) * S, 0, (x - w / 2 + 4) * S, (200 + (w - 16) * 4) * S], fill=(116, 68, 38))
    # 깃발 (가운데 뒤 — 직업 그림)
    d.rectangle([282 * S, 56 * S, 358 * S, 150 * S], fill=(140, 34, 30))
    d.polygon(P(282, 150, 358, 150, 320, 166), fill=(140, 34, 30))
    icon(im, sword, 292, 70, 56, (240, 214, 150))
    d = ImageDraw.Draw(im, 'RGBA')
    # 등불
    for x in (130, 510):
        d.line([(x * S, 44 * S), (x * S, 70 * S)], fill=(40, 26, 16), width=S)
        d.ellipse([(x - 13) * S, 70 * S, (x + 13) * S, 104 * S], fill=(232, 120, 60))
        d.ellipse([(x - 30) * S, 58 * S, (x + 30) * S, 116 * S], fill=(255, 180, 90, 50))
    master(d, 320, 262, 104, (24, 16, 12), (255, 120, 110), glow=(255, 60, 50))
    hand_sword(d)
    trial_hud(im, d)
    return im


def room_mirror():
    im, d = canvas((4, 4, 8))
    vgrad(im, (6, 6, 12), (16, 18, 30), 0, 200 * S)
    d = ImageDraw.Draw(im, 'RGBA')
    # 검은 유리 바닥 + 흰 빛줄 (원근 격자)
    d.polygon(P(0, 200, 640, 200, 640, 360, 0, 360), fill=(8, 8, 14))
    for i in range(-12, 13):
        x0, x1 = 320 + i * 22, 320 + i * 110
        a = max(40, 200 - abs(i) * 12)
        d.line([(x0 * S, 200 * S), (x1 * S, 360 * S)], fill=(200, 220, 255, a), width=S)
    y = 200.0
    step = 6.0
    while y < 360:
        a = int(60 + (y - 200) * 0.9)
        d.line([(0, y * S), (W * S, y * S)], fill=(200, 220, 255, min(a, 200)), width=S)
        y += step
        step *= 1.32
    d.line([(0, 200 * S), (W * S, 200 * S)], fill=(220, 235, 255, 230), width=2 * S)
    # 빛 기둥 둘
    for x in (110, 530):
        for w, a in ((40, 20), (20, 45), (6, 160)):
            d.rectangle([(x - w / 2) * S, 0, (x + w / 2) * S, 200 * S], fill=(190, 215, 255, a))
    # 시련관 = 나를 비춘 그림자 (푸른 테) + 바닥에 비친 모습
    ghost = Image.new('RGBA', im.size, (0, 0, 0, 0))
    g = ImageDraw.Draw(ghost, 'RGBA')
    master(g, 320, 262, 100, (30, 40, 70, 255), (180, 220, 255), glow=(120, 180, 255))
    edge = ghost.filter(ImageFilter.GaussianBlur(3 * S))
    im.paste(Image.new('RGB', im.size, (150, 200, 255)), (0, 0), edge.split()[3].point(lambda v: min(255, v * 2) if v < 200 else 0))
    im.paste(ghost, (0, 0), ghost)
    refl = ghost.transpose(Image.FLIP_TOP_BOTTOM)
    shift = Image.new('RGBA', im.size, (0, 0, 0, 0))
    shift.paste(refl, (0, -(H * S - 262 * S * 2)))
    a = shift.split()[3].point(lambda v: v * 0.28)
    im.paste(shift, (0, 0), a)
    d = ImageDraw.Draw(im, 'RGBA')
    hand_sword(d)
    trial_hud(im, d)
    return im


def sheet(panels, title, sub, out):
    pad, top = 26, 96
    cols = len(panels)
    sw = W // 2 * 2
    im = Image.new('RGB', ((pad + (W + pad) * cols) * S // 2 * 2 // 2 if False else (pad + (W + pad) * cols), top + H + 64), (30, 23, 17))
    d = ImageDraw.Draw(im)
    tf = ImageFont.truetype(os.path.join(FONTS, 'Pretendard-SemiBold.ttf'), 30)
    sf = ImageFont.truetype(os.path.join(FONTS, 'Pretendard-Regular.ttf'), 17)
    lf = ImageFont.truetype(os.path.join(FONTS, 'Pretendard-SemiBold.ttf'), 21)
    nf = ImageFont.truetype(os.path.join(FONTS, 'Pretendard-Regular.ttf'), 15)
    d.text((pad, 20), title, font=tf, fill=(236, 196, 96))
    d.text((pad, 62), sub, font=sf, fill=(222, 210, 190))
    for i, (name, note, p) in enumerate(panels):
        x = pad + i * (W + pad)
        small = p.resize((W, H), Image.LANCZOS)
        im.paste(small, (x, top))
        d.rectangle([x - 1, top - 1, x + W, top + H], outline=(90, 72, 52))
        d.text((x, top + H + 12), name, font=lf, fill=(240, 226, 200))
        d.text((x, top + H + 40), note, font=nf, fill=(196, 182, 160))
    os.makedirs(os.path.dirname(out), exist_ok=True)
    im.save(out)
    print(out, im.size)


# ---------------------------------------------------------------- 전직 화면 (g6)

PARCH, PARCH_D, INK, GOLD, LEATHER = (226, 206, 160), (196, 172, 124), (58, 40, 20), (230, 182, 73), (74, 46, 26)


def game_bg():
    im, d = canvas()
    vgrad(im, (96, 128, 160), (150, 170, 140), 0, 200 * S)
    vgrad(im, (70, 110, 50), (50, 80, 36), 200 * S, H * S)
    d = ImageDraw.Draw(im, 'RGBA')
    d.rectangle([0, 0, W * S, H * S], fill=(0, 0, 0, 120))
    return im, d


def wrap(s, n):
    out, line = [], ''
    for w in s.split(' '):
        if len(line) + len(w) + 1 > n and line:
            out.append(line)
            line = w
        else:
            line = (line + ' ' + w).strip()
    if line:
        out.append(line)
    return out


def crossed(p):
    """쌍검 (검 둘을 엇갈려)."""
    sword(p)
    im2 = Pen(p.size, p.c)
    sword(im2)
    flip = im2.im.transpose(Image.FLIP_LEFT_RIGHT)
    p.im.alpha_composite(flip)


def saint(p):
    """검 + 위의 별 (검성)."""
    sword(p)
    u = p.u
    star = [(50, 2), (52.4, 8.2), (58.5, 10.5), (52.4, 12.8), (50, 19), (47.6, 12.8), (41.5, 10.5), (47.6, 8.2)]
    p.d.polygon([(x * u, y * u) for x, y in star], fill=p.c)


BR = [('검성', '한 방 · 치명', '치명타가 크게 세지고, 치명타가 나면 잠깐 다음 공격도 치명.', saint, (214, 96, 80)),
      ('쌍검객', '빠르기 · 연속', '같은 몹을 연달아 맞힐 때마다 공격 속도가 쌓여 오름.', crossed, (96, 150, 220))]


def promo_cards():
    im, d = game_bg()
    text(d, (320, 18), '2차 전직 — 갈래를 고르세요', 17, (246, 226, 180), True, 'ma')
    text(d, (320, 42), '검객 · 4장을 마침 · 고른 갈래의 의뢰와 시련이 열립니다 (나중에 바꿀 수 없음)', 10, (220, 210, 190), False, 'ma')
    for i, (name, tag, desc, fn, col) in enumerate(BR):
        x = 90 + i * 250
        d.rounded_rectangle([x * S, 66 * S, (x + 210) * S, 330 * S], radius=10 * S, fill=PARCH, outline=(120, 90, 50), width=2 * S)
        d.rounded_rectangle([(x + 6) * S, 72 * S, (x + 204) * S, 324 * S], radius=8 * S, outline=col + (200,), width=2 * S)
        d.ellipse([(x + 65) * S, 86 * S, (x + 145) * S, 166 * S], fill=(46, 32, 20), outline=GOLD, width=2 * S)
        icon(im, fn, x + 77, 98, 56, GOLD)
        d = ImageDraw.Draw(im, 'RGBA')
        text(d, (x + 105, 176), name, 20, INK, True, 'ma')
        text(d, (x + 105, 204), tag, 11, col, True, 'ma')
        for k, line in enumerate(wrap(desc, 18)):
            text(d, (x + 105, 228 + k * 17), line, 11, (70, 52, 30), False, 'ma')
        d.rounded_rectangle([(x + 45) * S, 290 * S, (x + 165) * S, 316 * S], radius=5 * S, fill=(96, 62, 32), outline=(60, 36, 18), width=S)
        text(d, (x + 105, 295), '이 길로', 12, (246, 230, 200), True, 'ma')
    return im


def promo_fork():
    im, d = game_bg()
    d.rounded_rectangle([10 * S, 8 * S, 630 * S, 352 * S], radius=6 * S, fill=LEATHER, outline=(40, 24, 12), width=2 * S)
    text(d, (24, 16), '검객 · 전직의 길', 14, GOLD, True)
    d.rectangle([20 * S, 40 * S, 380 * S, 344 * S], fill=(30, 24, 18))
    d.rectangle([390 * S, 40 * S, 620 * S, 344 * S], fill=PARCH)
    # 뿌리 (검사 → 검객) 와 갈림길
    cx = 200
    pts = [(cx, 320), (cx, 270)]
    d.line([(cx * S, 320 * S), (cx * S, 230 * S)], fill=(200, 170, 110), width=3 * S)
    for i, (name, tag, desc, fn, col) in enumerate(BR):
        tx = 110 if i == 0 else 290
        d.line([(cx * S, 230 * S), (tx * S, 130 * S)], fill=col, width=3 * S)
        d.ellipse([(tx - 30) * S, 70 * S, (tx + 30) * S, 130 * S], fill=(46, 32, 20), outline=col, width=3 * S)
        icon(im, fn, tx - 21, 79, 42, col)
        d = ImageDraw.Draw(im, 'RGBA')
        text(d, (tx, 138), name, 15, (246, 230, 200), True, 'ma')
        text(d, (tx, 160), tag, 10, col, True, 'ma')
    for k, (y, name) in enumerate(((300, '검사'), (226, '검객'))):
        d.ellipse([(cx - 16) * S, (y - 16) * S, (cx + 16) * S, (y + 16) * S], fill=(46, 32, 20), outline=GOLD, width=2 * S)
        icon(im, sword, cx - 11, y - 11, 22, GOLD)
        d = ImageDraw.Draw(im, 'RGBA')
        text(d, (cx + 24, y - 8), name + (' (1차 · 지금)' if k else ' (처음)'), 11, (230, 214, 180), True)
    text(d, (30, 326), '갈래 하나를 눌러 오른쪽에서 보고 [이 길로]', 9, (150, 136, 110))
    name, tag, desc, fn, col = BR[0]
    text(d, (404, 54), name, 16, INK, True)
    text(d, (404, 80), '▲ ' + tag, 11, col, True)
    for k, line in enumerate(wrap(desc, 17)):
        text(d, (404, 104 + k * 17), line, 11, (70, 52, 30))
    for k, line in enumerate(['• 의뢰: 치명타로 몹 30', '• 시련 재료: 4장 보스 재료 1', '• 2차 시련: 검의 그림자 II']):
        text(d, (404, 170 + k * 18), line, 11, (70, 52, 30))
    d.rounded_rectangle([450 * S, 300 * S, 590 * S, 328 * S], radius=5 * S, fill=(96, 62, 32), outline=(60, 36, 18), width=S)
    text(d, (520, 306), '이 길로', 12, (246, 230, 200), True, 'ma')
    return im


def promo_tab():
    im, d = game_bg()
    d.rounded_rectangle([40 * S, 14 * S, 600 * S, 346 * S], radius=6 * S, fill=PARCH, outline=(90, 62, 30), width=2 * S)
    text(d, (56, 22), '직업', 15, INK, True)
    for i, (t, on) in enumerate((('전투', False), ('생활', False), ('전직', True))):
        x = 120 + i * 70
        d.rounded_rectangle([x * S, 20 * S, (x + 62) * S, 42 * S], radius=4 * S, fill=(150, 112, 64) if on else PARCH_D, outline=(90, 62, 30), width=S)
        text(d, (x + 31, 25), t, 11, (250, 240, 220) if on else INK, True, 'ma')
    d.line([(52 * S, 48 * S), (588 * S, 48 * S)], fill=(150, 120, 80), width=S)
    rows = [('검사', '처음 직업', '✓', (90, 130, 70)), ('검객 · 1차 전직', '2장을 마침 · 시련 「검의 그림자」 이김', '✓', (90, 130, 70)),
            ('2차 전직 — 검성', '한 방 · 치명 (갈래 가)', '○', (190, 90, 70)), ('2차 전직 — 쌍검객', '빠르기 · 연속 (갈래 나)', '○', (80, 120, 190))]
    for i, (a, b, mark, col) in enumerate(rows):
        y = 60 + i * 52
        sel = i == 2
        d.rounded_rectangle([56 * S, y * S, 330 * S, (y + 44) * S], radius=5 * S, fill=(240, 224, 186) if sel else (214, 192, 146), outline=col if sel else (160, 130, 90), width=(2 if sel else 1) * S)
        text(d, (70, y + 6), a, 12, INK, True)
        text(d, (70, y + 25), b, 10, (96, 74, 46))
        text(d, (312, y + 12), mark, 14, col, True, 'ma')
    name, tag, desc, fn, col = BR[0]
    d.rectangle([344 * S, 60 * S, 588 * S, 330 * S], fill=(236, 220, 180), outline=(160, 130, 90), width=S)
    d.ellipse([360 * S, 72 * S, 412 * S, 124 * S], fill=(46, 32, 20), outline=GOLD, width=2 * S)
    icon(im, fn, 368, 80, 36, GOLD)
    d = ImageDraw.Draw(im, 'RGBA')
    text(d, (424, 80), name, 16, INK, True)
    text(d, (424, 104), tag, 10, col, True)
    for k, line in enumerate(wrap(desc, 19)):
        text(d, (360, 140 + k * 17), line, 11, (70, 52, 30))
    for k, line in enumerate(['• 의뢰: 치명타로 몹 30', '• 시련 재료: 4장 보스 재료 1', '• 2차 시련: 검의 그림자 II']):
        text(d, (360, 196 + k * 18), line, 11, (70, 52, 30))
    d.rounded_rectangle([396 * S, 292 * S, 536 * S, 320 * S], radius=5 * S, fill=(96, 62, 32), outline=(60, 36, 18), width=S)
    text(d, (466, 298), '이 길로', 12, (246, 230, 200), True, 'ma')
    return im


def main():
    root = os.path.join(HERE, '..', 'docs', 'design')
    sheet([('가 · 공허의 원형 투기장', '공허에 떠 있는 둥근 돌 마당 · 부서진 기둥 · 불화로 · 별빛 (이야기의 기억의 문과 같은 결)', room_void()),
           ('나 · 옛 수련장', '나무 마루 · 종이 문 · 등불 · 뒤 벽에 직업 깃발 (무협 도장)', room_dojo()),
           ('다 · 거울의 방', '검은 유리 바닥 · 흰 빛줄 · 시련관 = 나를 비춘 그림자', room_mirror())],
          '직업 시련 방 시안 (g5 — 고를 것 H)',
          '세 그림 모두 같은 시련 화면 표시: 위 = 시련관 체력 · 튕겨내기 횟수, 가운데 = 큰 공격 신호 (좁혀지는 고리가 닿을 때 치면 튕겨내기)',
          os.path.join(root, 'g5', 'g5_trial_rooms.png'))
    sheet([('가 · 두 장의 카드', '가운데 큰 카드 둘 — 아이콘 · 이름 · 능력 · [이 길로]', promo_cards()),
           ('나 · 갈림길', '스킬 트리처럼 지금 이름에서 줄기가 둘로 — 오른쪽에 설명', promo_fork()),
           ('다 · 직업 화면 안의 전직 탭', '직업 화면에 「전직」 탭 — 단계 목록 · 설명 · 단추', promo_tab())],
          '전직 화면 시안 (g6 — 고를 것 J)',
          '2차 전직 앞에서 갈래를 고르는 화면 (검객 → 검성 / 쌍검객 예). 전직이 될 때의 축하 화면도 같은 결로 만듭니다.',
          os.path.join(root, 'g6', 'g6_promotion_screens.png'))


if __name__ == '__main__':
    main()
