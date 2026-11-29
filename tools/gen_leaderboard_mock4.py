# M-22 리더보드 블록 — 베스탈리아풍 새 시안 셋 (사용자 11-29 10:06 "베스탈리아의 분위기와 잘 어울리는 고급진 리더보드 디자인도 새로 제시")
# python3 tools/gen_leaderboard_mock4.py <출력.png>
# 라 연대기 서가대 · 마 화로의 명예벽 · 바 등불의 창. 뒤는 베스탈리아 거리 (흰 회벽 · 참나무 뼈대 · 붉은 기와, 왼쪽 멀리 회색 성).
# 게임 화면처럼 그린 시안일 뿐 실제 텍스처가 아니다.
import math
import os
import random
import sys

from PIL import Image, ImageChops, ImageDraw, ImageEnhance, ImageFilter

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from gen_leaderboard_mock3 import (FB, FS, GOLD, GOLD_D, GOLD_HI, GREY, GREY_VEIN, MEDAL, ROWS,  # noqa: E402
                                   font, gold_bar, ground, medal, sky, tex, veins)

OUT = sys.argv[1] if len(sys.argv) > 1 else 'leaderboard_vestalia.png'
W, H = 800, 640
GY = H - 80
CX = W // 2
NIGHT = (70, 80, 126)
LEAD = (40, 40, 48)


def darken(c, f):
    return tuple(max(0, int(v * (1 - f))) for v in c[:3])


def lighten(c, f):
    return tuple(min(255, int(v + (255 - v) * f)) for v in c[:3])


def tint(layer, col=NIGHT):
    r, g, b, a = layer.split()
    rgb = ImageChops.multiply(Image.merge('RGB', (r, g, b)), Image.new('RGB', layer.size, col))
    return Image.merge('RGBA', (*rgb.split(), a))


def haze(layer, col, t):
    r, g, b, a = layer.split()
    rgb = Image.blend(Image.merge('RGB', (r, g, b)), Image.new('RGB', layer.size, col), t)
    return Image.merge('RGBA', (*rgb.split(), a))


def teardrop(x, y, r):
    pts = [(x + r * math.cos(k * math.pi / 12), y + r * math.sin(k * math.pi / 12)) for k in range(13)]   # 아래 반원
    for fx, fy in ((-0.92, -0.7), (-0.6, -1.5), (-0.22, -2.2)):
        pts.append((x + fx * r, y + fy * r))
    pts.append((x, y - 2.8 * r))
    for fx, fy in ((0.22, -2.2), (0.6, -1.5), (0.92, -0.7)):
        pts.append((x + fx * r, y + fy * r))
    return pts


def flame(d, x, y, r):
    d.polygon(teardrop(x, y, r), fill=(255, 132, 36, 255))
    d.polygon(teardrop(x, y + r * 0.18, r * 0.66), fill=(255, 206, 92, 255))
    d.polygon(teardrop(x, y + r * 0.34, r * 0.36), fill=(255, 248, 220, 255))


def halo(d, x, y, rad, col, a):
    d.ellipse([x - rad, y - rad, x + rad, y + rad], fill=(*col, a))


def tex_poly(img, pts, base, var, seed):
    t = Image.new('RGB', img.size)
    tex(ImageDraw.Draw(t), (0, 0, img.size[0] - 1, img.size[1] - 1), base, var, 4, seed)
    m = Image.new('L', img.size, 0)
    ImageDraw.Draw(m).polygon(pts, fill=255)
    img.paste(t, (0, 0), m)


def bricks(d, box, base, mortar, bh=18, bw=46, seed=0):
    rnd = random.Random(seed)
    x0, y0, x1, y1 = box
    d.rectangle(box, fill=mortar)
    row, y = 0, y0
    while y < y1:
        x = x0 - (bw // 2 if row % 2 else 0)
        while x < x1:
            c = tuple(max(0, min(255, v + rnd.randint(-12, 12))) for v in base)
            a, b = max(x0, x + 2), min(x1, x + bw - 2)
            if b > a:
                d.rectangle([a, y + 2, b, min(y1, y + bh - 2)], fill=c)
                d.line([(a, y + 2), (b, y + 2)], fill=lighten(c, 0.12))
            x += bw
        y += bh
        row += 1


def town(d, seed=7):
    """베스탈리아 거리: 왼쪽 멀리 회색 성(슬레이트 지붕 탑) + 흰 회벽 · 짙은 참나무 뼈대 · 붉은 기와 집. 밤에 켤 창 자리를 돌려준다."""
    rnd = random.Random(seed)
    stone, stone_d, slate = (156, 156, 160), (132, 132, 138), (84, 88, 102)
    wins = []
    kx = 96
    d.rectangle([kx - 64, GY - 236, kx + 64, GY], fill=stone)
    for k in range(-64, 64, 24):
        d.rectangle([kx + k, GY - 250, kx + k + 12, GY - 236], fill=stone)
    for tx, th in ((kx - 70, 286), (kx + 80, 318)):
        d.rectangle([tx - 22, GY - th, tx + 22, GY], fill=stone_d)
        d.polygon([(tx - 30, GY - th), (tx, GY - th - 66), (tx + 30, GY - th)], fill=slate)
        d.rectangle([tx - 4, GY - th + 30, tx + 4, GY - th + 48], fill=(70, 72, 82))
        wins.append((tx - 3, GY - th + 31, tx + 3, GY - th + 47))
    for wy in (GY - 200, GY - 150):
        for wx in (kx - 30, kx, kx + 30):
            d.rectangle([wx - 4, wy, wx + 4, wy + 16], fill=(70, 72, 82))
            wins.append((wx - 3, wy + 1, wx + 3, wy + 15))
    x = 190
    while x < W + 40:
        w, h, rh = rnd.randint(78, 118), rnd.randint(86, 136), rnd.randint(44, 64)
        wall, beam = (234, 228, 212), (98, 70, 48)
        roof = rnd.choice([(178, 84, 60), (162, 72, 52), (190, 98, 66)])
        d.rectangle([x, GY - h, x + w, GY], fill=wall, outline=beam, width=4)
        d.line([(x, GY - h // 2), (x + w, GY - h // 2)], fill=beam, width=4)
        d.line([(x + w // 2, GY - h), (x + w // 2, GY)], fill=beam, width=3)
        d.polygon([(x - 9, GY - h + 2), (x + w // 2, GY - h - rh), (x + w + 9, GY - h + 2)], fill=roof)
        d.line([(x - 9, GY - h + 2), (x + w // 2, GY - h - rh), (x + w + 9, GY - h + 2)], fill=darken(roof, 0.3), width=3)
        for wx in (x + w // 4, x + 3 * w // 4):
            for wy in (GY - h + 14, GY - h // 2 + 12):
                d.rectangle([wx - 8, wy, wx + 8, wy + 18], fill=(86, 102, 120), outline=beam, width=2)
                wins.append((wx - 6, wy + 2, wx + 6, wy + 16))
        x += w + rnd.randint(8, 24)
    return wins


def render(design, night, cat):
    im = sky(W, H, night).convert('RGBA')
    tl = Image.new('RGBA', (W, H), (0, 0, 0, 0))
    wins = town(ImageDraw.Draw(tl))
    tl = haze(tl, (196, 218, 238), 0.36)
    if night:
        tl = tint(tl)
    im.alpha_composite(tl)
    if night:
        wl = Image.new('RGBA', (W, H), (0, 0, 0, 0))
        wd = ImageDraw.Draw(wl)
        rnd = random.Random(17)
        for b in wins:
            if rnd.random() < 0.72:
                wd.rectangle(b, fill=(255, 196, 112, 230))
        im.alpha_composite(wl.filter(ImageFilter.GaussianBlur(5)))
        im.alpha_composite(wl)
    ob = Image.new('RGBA', (W, H), (0, 0, 0, 0))
    ground(ImageDraw.Draw(ob), W, H, False)
    em = Image.new('RGBA', (W, H), (0, 0, 0, 0))     # 빛나는 것 (밤에도 어두워지지 않음)
    lt = Image.new('RGBA', (W, H), (0, 0, 0, 0))     # 밤에 둘레를 비추는 빛 (흐리게 번짐)
    design(ob, em, lt, night, cat)
    if night:
        ob = tint(ob)
    im.alpha_composite(ob)
    if night:
        im.alpha_composite(lt.filter(ImageFilter.GaussianBlur(40)))
    g = em.filter(ImageFilter.GaussianBlur(12 if night else 6))
    im.alpha_composite(g)
    if night:
        im.alpha_composite(g)
    im.alpha_composite(em)
    return im.convert('RGB')


# ---------------------------------------------------------------- 라: 연대기 서가대

def chronicle(ob, em, lt, night, cat):
    d = ImageDraw.Draw(ob)
    ed, ld = ImageDraw.Draw(em), ImageDraw.Draw(lt)
    cx = CX
    OAK, OAK_D, OAK_H = (80, 52, 34), (54, 34, 22), (108, 74, 46)
    # 받침: 회색 대리석 + 금띠
    tex(d, (cx - 182, GY - 30, cx + 182, GY), GREY, 7, 4, 31)
    veins(d, (cx - 182, GY - 30, cx + 182, GY), GREY_VEIN, 8, 32)
    gold_bar(d, (cx - 182, GY - 35, cx + 182, GY - 29))
    # 기둥: 짙은 참나무, 세로 홈 + 금 고리
    d.polygon([(cx - 58, 478), (cx + 58, 478), (cx + 76, GY - 35), (cx - 76, GY - 35)], fill=OAK)
    for k in range(-44, 45, 22):
        d.line([(cx + k, 490), (cx + int(k * 1.28), GY - 46)], fill=OAK_D, width=3)
        d.line([(cx + k + 3, 490), (cx + int(k * 1.28) + 3, GY - 46)], fill=OAK_H, width=1)
    gold_bar(d, (cx - 64, 480, cx + 64, 488))
    gold_bar(d, (cx - 80, GY - 50, cx + 80, GY - 42))
    # 책을 받치는 턱 + 까치발
    for s in (-1, 1):
        d.polygon([(cx + s * 58, 478), (cx + s * 160, 476), (cx + s * 58, 512)], fill=OAK_D)
    d.rectangle([cx - 302, 452, cx + 302, 478], fill=OAK, outline=OAK_D, width=2)
    d.line([(cx - 300, 470), (cx + 300, 470)], fill=OAK_H, width=1)
    gold_bar(d, (cx - 302, 449, cx + 302, 454))
    # 책: 금 모서리 진홍 가죽 + 금박 테두리
    BOOK = (112, 24, 38)
    x0, y0, x1, y1 = cx - 290, 158, cx + 290, 458
    d.rounded_rectangle([x0, y0, x1, y1], 12, fill=BOOK, outline=darken(BOOK, 0.45), width=3)
    d.rounded_rectangle([x0 + 5, y0 + 5, x1 - 5, y1 - 5], 9, outline=GOLD_D, width=2)
    for ox, oy, sx, sy in ((x0, y0, 1, 1), (x1, y0, -1, 1), (x0, y1, 1, -1), (x1, y1, -1, -1)):
        d.polygon([(ox, oy), (ox + sx * 48, oy), (ox, oy + sy * 48)], fill=GOLD, outline=GOLD_D)
        d.line([(ox + sx * 8, oy + sy * 30), (ox + sx * 30, oy + sy * 8)], fill=GOLD_HI, width=2)
    PAGE = (247, 239, 216)

    def page(side, dy=0.0, dx=0.0):
        xa, xb = (cx - 3, x0 + 16) if side < 0 else (cx + 3, x1 - 16)
        n = 24
        top = [(xa + (xb - xa) * k / n + dx, y0 + 13 + 16 * (1 - k / n) ** 2 + dy) for k in range(n + 1)]
        bot = [(xa + (xb - xa) * k / n + dx, y1 - 13 + 7 * (1 - k / n) ** 2 + dy) for k in range(n, -1, -1)]
        return top + bot

    for side in (-1, 1):
        for k in (3, 2, 1):        # 책장 두께 (금박 가장자리)
            d.polygon(page(side, k * 1.5, side * k * 2), fill=darken(PAGE, 0.05 * k), outline=GOLD_D)
        d.polygon(page(side), fill=PAGE)
    sh = Image.new('RGBA', (W, H), (0, 0, 0, 0))
    sd = ImageDraw.Draw(sh)
    for k in range(46):
        a = int(80 * (1 - k / 46) ** 2)
        for s in (-1, 1):
            sd.line([(cx + s * k, y0 + 28), (cx + s * k, y1 - 8)], fill=(96, 62, 30, a))
    ob.alpha_composite(sh)
    d = ImageDraw.Draw(ob)
    d.line([(cx, y0 + 28), (cx, y1 - 6)], fill=(150, 120, 90), width=1)
    # 글: 왼쪽 = 연대기 제목 · 종목 · 1등, 오른쪽 = 2 ~ 5등 (기록관의 잉크)
    INK, VAL = (92, 38, 24), (152, 102, 26)
    rows = ROWS[cat]
    lx = cx - 148
    d.text((lx, 212), '베스탈리아 연대기', font=font(FS, 19), fill=(134, 30, 40), anchor='mm')
    d.line([(lx - 96, 232), (lx + 96, 232)], fill=GOLD_D, width=2)
    d.regular_polygon((lx, 232, 5), 4, rotation=45, fill=GOLD, outline=GOLD_D)
    d.text((lx, 260), '이번 주 · ' + cat, font=font(FS, 21), fill=(72, 52, 32), anchor='mm')
    medal(d, lx, 300, 20, 0)
    texts = [((lx, 362), rows[0][0], font(FS, 32), INK, 'mm'), ((lx, 398), rows[0][1], font(FS, 22), VAL, 'mm')]
    rx0, rx1 = cx + 30, cx + 262
    for i in range(1, 5):
        y = 216 + (i - 1) * 58
        if i < 3:
            medal(d, rx0 + 12, y - 2, 12, i)
        else:
            d.text((rx0 + 12, y), str(i + 1), font=font(FS, 20), fill=(150, 124, 80), anchor='mm')
        texts.append(((rx0 + 34, y), rows[i][0], font(FS, 21), INK, 'lm'))
        texts.append(((rx1, y + 24), rows[i][1], font(FS, 17), VAL, 'rm'))
        if i < 4:
            d.line([(rx0, y + 40), (rx1, y + 40)], fill=(224, 208, 178), width=1)
    for xy, t, f, c, an in texts:
        d.text(xy, t, font=f, fill=c, anchor=an)
        if night:   # 밤: 이름이 불씨처럼 빛남
            ed.text(xy, t, font=f, fill=(255, 176, 92, 235), anchor=an)
    d.text((lx, 432), '적힌 이름은 불이 먹지 못한다', font=font(FS, 13), fill=(152, 124, 90), anchor='mm')
    # 책갈피 끈
    RIB = (176, 28, 44)
    d.polygon([(cx - 8, y1 - 18), (cx + 8, y1 - 18), (cx + 10, y1 + 62), (cx + 1, y1 + 52), (cx - 8, y1 + 64)], fill=RIB, outline=darken(RIB, 0.4))
    d.line([(cx - 3, y1 - 14), (cx - 1, y1 + 56)], fill=lighten(RIB, 0.3), width=2)
    # 세 갈래 금 촛대
    for s in (-1, 1):
        x = cx + s * 342
        d.ellipse([x - 32, GY - 12, x + 32, GY + 8], fill=GOLD_D)
        d.ellipse([x - 26, GY - 24, x + 26, GY - 4], fill=GOLD, outline=GOLD_D, width=2)
        d.rectangle([x - 4, 300, x + 4, GY - 16], fill=GOLD, outline=GOLD_D)
        for ky in (GY - 74, 452):
            d.ellipse([x - 10, ky - 7, x + 10, ky + 7], fill=GOLD, outline=GOLD_D)
        d.arc([x - 40, 300, x + 40, 352], 0, 180, fill=GOLD_D, width=7)
        d.arc([x - 40, 300, x + 40, 352], 0, 180, fill=GOLD, width=4)
        for cx_, cy_, h in ((x - 40, 326, 46), (x + 40, 326, 46), (x, 298, 56)):
            d.ellipse([cx_ - 13, cy_ - 5, cx_ + 13, cy_ + 6], fill=GOLD, outline=GOLD_D)
            d.rectangle([cx_ - 7, cy_ - h, cx_ + 7, cy_ - 2], fill=(242, 234, 214), outline=(206, 196, 176))
            d.line([(cx_ + 3, cy_ - h), (cx_ + 3, cy_ - h + 12)], fill=(250, 246, 236), width=2)
            d.line([(cx_, cy_ - h), (cx_, cy_ - h - 5)], fill=(60, 50, 40), width=2)
            flame(ed, cx_, cy_ - h - 12, 7 if night else 6)
            if night:
                halo(ld, cx_, cy_ - h - 14, 90, (255, 190, 110), 70)
    if night:
        halo(ld, cx, 300, 300, (255, 206, 140), 84)


# ---------------------------------------------------------------- 마: 화로의 명예벽

def hearth(ob, em, lt, night, cat):
    d = ImageDraw.Draw(ob)
    ed, ld = ImageDraw.Draw(em), ImageDraw.Draw(lt)
    cx, top = CX, 92
    # 굴뚝 벽: 마을 성벽과 같은 회색 돌
    bricks(d, (cx - 252, top + 26, cx + 252, GY), (142, 140, 134), (108, 106, 102), seed=41)
    # 처마 띠: 회색 대리석 + 금선 두 줄 (꼭대기 장식 없음)
    tex(d, (cx - 274, top, cx + 274, top + 26), GREY, 6, 4, 42)
    veins(d, (cx - 274, top, cx + 274, top + 26), GREY_VEIN, 6, 43)
    gold_bar(d, (cx - 274, top - 5, cx + 274, top + 1))
    gold_bar(d, (cx - 274, top + 24, cx + 274, top + 30))
    # 양옆 흰 대리석 기둥
    for s in (-1, 1):
        x0 = cx - 290 if s < 0 else cx + 242
        tex(d, (x0, top + 30, x0 + 48, GY), (232, 228, 220), 5, 4, 44 + s)
        for k in range(1, 4):
            d.line([(x0 + k * 12, top + 50), (x0 + k * 12, GY - 22)], fill=(200, 194, 186), width=2)
        gold_bar(d, (x0 - 5, top + 30, x0 + 53, top + 44))
        gold_bar(d, (x0 - 5, GY - 18, x0 + 53, GY))
    # 명판: 짙은 호두나무 + 금테 두 겹
    bx0, by0, bx1, by1 = cx - 204, top + 48, cx + 204, top + 268
    tex(d, (bx0, by0, bx1, by1), (64, 40, 28), 5, 3, 45)
    rnd = random.Random(46)
    for _ in range(26):
        yy = rnd.randrange(by0 + 8, by1 - 8)
        d.line([(bx0 + 8, yy), (bx1 - 8, yy + rnd.randint(-3, 3))], fill=(78, 50, 34), width=1)
    d.rectangle([bx0, by0, bx1, by1], outline=GOLD, width=6)
    d.rectangle([bx0 + 12, by0 + 12, bx1 - 12, by1 - 12], outline=GOLD_D, width=2)
    for ox, oy in ((bx0, by0), (bx1, by0), (bx0, by1), (bx1, by1)):
        d.regular_polygon((ox, oy, 11), 4, rotation=45, fill=GOLD_HI, outline=GOLD_D)
    d.text((cx, by0 + 38), '이번 주 · ' + cat, font=font(FS, 24), fill=GOLD_HI, anchor='mm')
    if night:
        ed.text((cx, by0 + 38), '이번 주 · ' + cat, font=font(FS, 24), fill=(255, 226, 150, 210), anchor='mm')
    d.line([(cx - 120, by0 + 60), (cx + 120, by0 + 60)], fill=GOLD_D, width=2)
    d.regular_polygon((cx, by0 + 60, 5), 4, rotation=45, fill=GOLD, outline=GOLD_D)
    for i, (n, v) in enumerate(ROWS[cat]):
        y = by0 + 86 + i * 26
        if i == 0:
            g = Image.new('RGBA', (W, H), (0, 0, 0, 0))
            ImageDraw.Draw(g).rounded_rectangle([bx0 + 24, y - 13, bx1 - 24, y + 13], 8, fill=(255, 200, 90, 70))
            ob.alpha_composite(g.filter(ImageFilter.GaussianBlur(5)))
            d = ImageDraw.Draw(ob)
        if i < 3:
            medal(d, bx0 + 46, y - 2, 10, i)
        else:
            d.text((bx0 + 46, y), str(i + 1), font=font(FS, 17), fill=(196, 168, 120), anchor='mm')
        f = font(FS, 19 if i == 0 else 17)
        d.text((bx0 + 70, y), n, font=f, fill=(255, 226, 150) if i == 0 else (246, 232, 204), anchor='lm')
        d.text((bx1 - 32, y), v, font=f, fill=GOLD, anchor='rm')
        if night:   # 밤: 금박 글씨가 화롯불을 받아 빛남
            ed.text((bx0 + 70, y), n, font=f, fill=(255, 226, 170, 190), anchor='lm')
            ed.text((bx1 - 32, y), v, font=f, fill=(255, 204, 110, 200), anchor='rm')
    # 벽난로 선반 (흰 대리석 + 금 모서리) + 까치발
    sy = by1 + 10
    tex(d, (cx - 266, sy, cx + 266, sy + 22), (234, 230, 222), 5, 4, 47)
    veins(d, (cx - 266, sy, cx + 266, sy + 22), (200, 196, 190), 4, 48)
    gold_bar(d, (cx - 266, sy + 20, cx + 266, sy + 26))
    for s in (-1, 1):
        x = cx + s * 214
        d.polygon([(x - 16, sy + 26), (x + 16, sy + 26), (x + 9, sy + 62), (x - 9, sy + 62)], fill=(226, 222, 214), outline=(190, 184, 176))
        d.ellipse([x - 9, sy + 50, x + 9, sy + 68], fill=(226, 222, 214), outline=GOLD_D, width=2)
    # 화덕: 붉은 벽돌 아치 + 꺼지지 않는 불
    ay = sy + 58
    BR, MORTAR = (166, 78, 56), (112, 60, 46)
    d.ellipse([cx - 150, ay - 10, cx + 150, ay + 110], fill=BR, outline=darken(BR, 0.3), width=2)
    d.rectangle([cx - 150, ay + 50, cx + 150, GY], fill=BR)
    for k in range(1, 12):
        a = math.pi + k * math.pi / 12
        d.line([(cx + 128 * math.cos(a), ay + 56 + 44 * math.sin(a)), (cx + 150 * math.cos(a), ay + 50 + 60 * math.sin(a))], fill=MORTAR, width=2)
    for yy in range(ay + 64, GY, 16):
        for x0 in (cx - 150, cx + 128):
            d.line([(x0, yy), (x0 + 22, yy)], fill=MORTAR, width=2)
    d.ellipse([cx - 128, ay + 12, cx + 128, ay + 100], fill=(26, 16, 12))
    d.rectangle([cx - 128, ay + 56, cx + 128, GY], fill=(26, 16, 12))
    fy = GY - 14
    d.rounded_rectangle([cx - 86, fy - 12, cx + 86, fy + 2], 6, fill=(74, 46, 28), outline=(40, 24, 14))
    d.polygon([(cx - 70, fy - 30), (cx - 56, fy - 38), (cx + 70, fy - 6), (cx + 56, fy + 2)], fill=(88, 56, 32), outline=(40, 24, 14))
    for fx, r in ((cx - 50, 15), (cx + 46, 16), (cx - 8, 22), (cx + 18, 13), (cx - 30, 11)):
        flame(ed, fx, fy - 18, r)
    for s in (-1, 1):
        x = cx + s * 100
        d.rectangle([x - 4, fy - 40, x + 4, fy + 6], fill=(46, 44, 48))
        d.ellipse([x - 9, fy - 52, x + 9, fy - 34], fill=GOLD, outline=GOLD_D)
    rnd = random.Random(48 + (1 if night else 0))
    for _ in range(18):
        ex, ey = cx + rnd.randint(-90, 90), rnd.randint(ay + 30, fy - 50)
        ed.ellipse([ex - 1.5, ey - 1.5, ex + 1.5, ey + 1.5], fill=(255, 170, 70, 230))
    if night:
        ld.ellipse([cx - 300, GY - 190, cx + 300, GY + 120], fill=(255, 150, 70, 74))   # 화롯불 빛: 화덕 둘레와 바닥만
    # 화덕 바닥: 회색 대리석 판
    tex(d, (cx - 206, GY - 6, cx + 206, GY + 16), GREY, 6, 4, 49)
    gold_bar(d, (cx - 206, GY - 9, cx + 206, GY - 4))
    # 양옆 깃발: 진홍 + 금 테 + 베스탈리아의 불꽃 문장
    CR = (152, 26, 40)
    for s in (-1, 1):
        bx = cx + s * 340
        d.rectangle([bx - 42, 122, bx + 42, 128], fill=GOLD, outline=GOLD_D)
        for ex in (bx - 46, bx + 46):
            d.ellipse([ex - 6, 119, ex + 6, 131], fill=GOLD_HI, outline=GOLD_D)
        d.polygon([(bx - 32, 128), (bx + 32, 128), (bx + 32, 378), (bx, 352), (bx - 32, 378)], fill=CR)
        for k in (-16, 0, 16):
            d.line([(bx + k, 132), (bx + k, 348 if k == 0 else 362)], fill=darken(CR, 0.25), width=3)
        inner = [(bx - 26, 134), (bx + 26, 134), (bx + 26, 366), (bx, 344), (bx - 26, 366), (bx - 26, 134)]
        d.line(inner, fill=GOLD, width=2)
        d.polygon(teardrop(bx, 236, 13), fill=GOLD, outline=GOLD_D)
        d.polygon(teardrop(bx, 240, 6), fill=CR)
        d.chord([bx - 18, 236, bx + 18, 262], 0, 180, fill=GOLD, outline=GOLD_D)


# ---------------------------------------------------------------- 바: 등불의 창

def arch(cx, s, half, R, bottom, n=30):
    """뾰족 아치: 왼쪽 호의 중심은 오른쪽(cx + R - half)에, 오른쪽 호의 중심은 왼쪽에."""
    c = R - half
    ta = math.acos(-c / R)
    pts = [(cx - half, bottom), (cx - half, s)]
    for k in range(1, n + 1):
        t = math.pi - (math.pi - ta) * k / n
        pts.append((cx + c + R * math.cos(t), s - R * math.sin(t)))
    for k in range(1, n + 1):
        t = (math.pi - ta) * (1 - k / n)
        pts.append((cx - c + R * math.cos(t), s - R * math.sin(t)))
    pts.append((cx + half, bottom))
    return pts


def window(ob, em, lt, night, cat):
    d = ImageDraw.Draw(ob)
    ed, ld = ImageDraw.Draw(em), ImageDraw.Draw(lt)
    cx, s, gb = CX, 292, 476
    # 받침: 회색 대리석 + 금띠 + 놋쇠 명판
    tex(d, (cx - 212, gb + 18, cx + 212, GY), GREY, 7, 4, 61)
    veins(d, (cx - 212, gb + 18, cx + 212, GY), GREY_VEIN, 10, 62)
    d.rounded_rectangle([cx - 96, GY - 52, cx + 96, GY - 18], 4, fill=GOLD, outline=GOLD_D, width=2)
    d.text((cx, GY - 35), '베스탈리아의 이름들', font=font(FS, 16), fill=(92, 60, 16), anchor='mm')
    # 창틀: 흰 석회암 뾰족 아치 + 깎은 테 + 금선
    outer = arch(cx, s, 198, 258, gb)
    tex_poly(ob, outer, (232, 228, 218), 5, 63)
    d = ImageDraw.Draw(ob)
    d.line(outer, fill=(196, 190, 180), width=2)
    d.line(arch(cx, s, 184, 244, gb), fill=(204, 198, 188), width=2)
    # 유리 (밤에는 빛나는 층에)
    inner = arch(cx, s, 166, 226, gb)
    gl = Image.new('RGBA', (W, H), (0, 0, 0, 0))
    gd = ImageDraw.Draw(gl)
    rnd = random.Random(63)
    q = 28
    for j, yy in enumerate(range(40, gb + q, q // 2)):
        for xx in range(cx - 210, cx + 230, q):
            ox = xx + (q // 2 if j % 2 else 0)
            b = rnd.choice([(30, 56, 136), (36, 66, 150), (26, 46, 118), (52, 44, 128)])
            c = tuple(max(0, min(255, v + rnd.randint(-10, 10))) for v in b)
            gd.polygon([(ox, yy - q // 2), (ox + q // 2, yy), (ox, yy + q // 2), (ox - q // 2, yy)], fill=c, outline=LEAD)
    fcx, fcy = cx, 186           # 위: 화로의 불꽃
    gd.ellipse([fcx - 76, fcy - 76, fcx + 76, fcy + 76], fill=(22, 30, 78), outline=LEAD, width=3)
    gd.ellipse([fcx - 70, fcy - 70, fcx + 70, fcy + 70], outline=(236, 178, 62), width=10)
    gd.ellipse([fcx - 60, fcy - 60, fcx + 60, fcy + 60], outline=LEAD, width=3)
    for k in range(12):
        a = k * math.pi / 6
        gd.regular_polygon((fcx + 92 * math.cos(a), fcy + 92 * math.sin(a), 9), 4, rotation=45, fill=(240, 196, 80), outline=LEAD)
    for r_, col in ((26, (236, 128, 34)), (17, (255, 200, 80)), (9, (255, 244, 206))):
        gd.polygon(teardrop(fcx, fcy + 22 + (26 - r_) * 0.5, r_), fill=col, outline=LEAD, width=3)
    gd.rectangle([cx - 170, s + 4, cx + 170, s + 38], fill=(158, 22, 40), outline=LEAD, width=3)
    gd.text((cx, s + 21), '이번 주 · ' + cat, font=font(FS, 20), fill=(255, 228, 150), anchor='mm')
    gd.rectangle([cx - 170, s + 42, cx + 170, gb + 4], fill=(242, 232, 204), outline=LEAD, width=3)
    for i, (n, v) in enumerate(ROWS[cat]):
        y = s + 58 + i * 26
        if i < 3:
            gd.ellipse([cx - 146, y - 10, cx - 126, y + 10], fill=MEDAL[i], outline=LEAD, width=2)
            gd.text((cx - 136, y), str(i + 1), font=font(FB, 12), fill=(70, 46, 12), anchor='mm')
        else:
            gd.text((cx - 136, y), str(i + 1), font=font(FS, 16), fill=(120, 96, 64), anchor='mm')
        f = font(FS, 19 if i == 0 else 17)
        gd.text((cx - 114, y), n, font=f, fill=(110, 30, 30) if i == 0 else (62, 42, 30), anchor='lm')
        gd.text((cx + 146, y), v, font=f, fill=(128, 84, 18), anchor='rm')
        if i < 4:
            gd.line([(cx - 160, y + 13), (cx + 160, y + 13)], fill=(120, 110, 100), width=2)
    path = inner + [inner[0]]   # 테두리 띠: 진홍 + 호박색 작은 조각
    gd.line(path, fill=(150, 20, 36), width=16)
    acc = 0.0
    for (ax_, ay_), (bx_, by_) in zip(path, path[1:]):
        seg = math.hypot(bx_ - ax_, by_ - ay_)
        while acc < seg:
            px, py = ax_ + (bx_ - ax_) * acc / seg, ay_ + (by_ - ay_) * acc / seg
            gd.rectangle([px - 3.5, py - 3.5, px + 3.5, py + 3.5], fill=(242, 176, 52), outline=LEAD)
            acc += 22
        acc -= seg
    gd.line(arch(cx, s, 158, 218, gb) + [arch(cx, s, 158, 218, gb)[0]], fill=LEAD, width=2)
    mask = Image.new('L', (W, H), 0)
    ImageDraw.Draw(mask).polygon(inner, fill=255)
    gl.putalpha(ImageChops.multiply(gl.getchannel('A'), mask))
    if night:
        rgb = ImageEnhance.Brightness(gl.convert('RGB')).enhance(1.18)
        em.alpha_composite(Image.merge('RGBA', (*rgb.split(), gl.getchannel('A'))))
        halo(ld, cx, 300, 250, (190, 160, 255), 56)
        ld.ellipse([cx - 280, GY - 6, cx + 280, GY + 64], fill=(240, 170, 90, 90))
    else:
        ob.alpha_composite(gl)
    d = ImageDraw.Draw(ob)
    d.line(inner, fill=GOLD, width=3)
    # 창턱 + 촛불
    tex(d, (cx - 228, gb, cx + 228, gb + 18), (236, 232, 224), 5, 4, 64)
    gold_bar(d, (cx - 228, gb + 15, cx + 228, gb + 20))
    for x, h in ((cx - 210, 16), (cx - 186, 26), (cx + 186, 26), (cx + 210, 16)):
        d.ellipse([x - 10, gb - 5, x + 10, gb + 3], fill=GOLD, outline=GOLD_D)
        d.rectangle([x - 6, gb - h, x + 6, gb - 2], fill=(242, 234, 214), outline=(206, 196, 176))
        flame(ed, x, gb - h - 9, 5)
        if night:
            halo(ld, x, gb - h - 10, 60, (255, 190, 110), 60)


COLS = [
    ('라 · 연대기 서가대', chronicle, ('총 수익', '몬스터 처치'),
     ['기록관이 이름을 적는 「베스탈리아 연대기」 — 적힌 이름은 불이 먹지 못한다',
      '짙은 참나무 서가대 · 금 모서리 진홍 가죽 책 · 세 갈래 금 촛대',
      '밤: 촛불이 켜지고 이름이 불씨처럼 빛남 · 크기 가로 3칸쯤']),
    ('마 · 화로의 명예벽', hearth, ('총 수익', '보스 처치'),
     ['화로의 여신 베스타의 마을 — 꺼지지 않는 화롯불 위의 호두나무 명판',
      '성벽과 같은 회색 돌 · 붉은 벽돌 아치 · 불꽃 문장 깃발 · 흰 대리석 기둥',
      '밤: 화롯불 빛이 벽과 바닥에 번짐 · 크기 가로 3칸 · 높이 3칸쯤']),
    ('바 · 등불의 창', window, ('총 수익', '몬스터 처치'),
     ['수도회 예배당의 스테인드글라스 — 위에는 화로의 불꽃, 아래에는 이름',
      '흰 석회암 뾰족 아치 · 회색 대리석 받침 · 놋쇠 명판 · 창턱의 촛불',
      '밤: 창 전체가 빛나 광장 바닥을 비춤 · 크기 가로 2칸 · 높이 3칸쯤']),
]

if __name__ == '__main__':
    DW, DH, pad, top = 600, 480, 22, 96
    SW = pad * 4 + DW * 3
    SH = top + DH * 2 + 14 + 26 + 3 * 26 + 18
    canvas = Image.new('RGB', (SW, SH), (30, 26, 22))
    cd = ImageDraw.Draw(canvas)
    cd.text((SW // 2, 34), '베스탈리아풍 리더보드 새 시안 (라 · 마 · 바)', font=font(FB, 34), fill=(255, 220, 130), anchor='mm')
    for k, (title, fn, cats, lines) in enumerate(COLS):
        x = pad + k * (DW + pad)
        cd.text((x + DW // 2, 76), title, font=font(FB, 26), fill=(255, 220, 130), anchor='mm')
        day = render(fn, False, cats[0]).resize((DW, DH), Image.LANCZOS)
        nig = render(fn, True, cats[1]).resize((DW, DH), Image.LANCZOS)
        for j, (im2, lab) in enumerate(((day, '낮'), (nig, '밤 · 종목이 바뀐 모습'))):
            y = top + j * (DH + 14)
            canvas.paste(im2, (x, y))
            cd.rectangle([x - 2, y - 2, x + DW + 1, y + DH + 1], outline=(214, 170, 84), width=2)
            tw = cd.textlength(lab, font=font(FB, 16))
            cd.rounded_rectangle([x + 8, y + 8, x + 32 + tw, y + 38], 6, fill=(30, 26, 22))
            cd.text((x + 20, y + 23), lab, font=font(FB, 16), fill=(235, 225, 205), anchor='lm')
        ly = top + 2 * DH + 14 + 26
        for i, line in enumerate(lines):
            cd.text((x + DW // 2, ly + i * 26), line, font=font(FB, 17), fill=(255, 226, 150) if i == 0 else (235, 225, 205), anchor='mm')
    canvas.save(OUT)
    print(OUT, canvas.size)
