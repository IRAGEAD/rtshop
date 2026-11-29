#!/usr/bin/env python3
"""M-22 리더보드 「아 · 불씨의 비석」의 게임 텍스처 (시안 tools/gen_leaderboard_mock6.py 를 정면 그림으로 옮긴 것).

python3 tools/gen_leaderboard_art.py          # src/main/resources/assets/rtshop/textures/block/leaderboard/*.png · item/leaderboard.png
python3 tools/gen_leaderboard_art.py <폴더>   # 미리 보기 (preview.png 도 함께)

비석 앞면 한 장(face.png)에 흑요석 · 금 상감 · 불꽃 문장 · 순위 메달 · 금 사이줄을 굽고, 글씨(제목 · 이름 · 기록 · 아래 새김)와 종목 점은
게임이 그린다 (client/LeaderboardRenderer 의 자리 값이 아래 상수와 같아야 한다). *_glow.png 는 더하기 섞기로 겹치는 빛 (틈의 불씨 · 보석).
"""
import math
import os
import random
import sys

from PIL import Image, ImageChops, ImageDraw, ImageFilter, ImageFont

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.dirname(HERE)
PREVIEW = len(sys.argv) > 1
OUT = sys.argv[1] if PREVIEW else os.path.join(ROOT, 'src/main/resources/assets/rtshop/textures/block/leaderboard')
ITEM = os.path.join(OUT, 'item_leaderboard.png') if PREVIEW else os.path.join(ROOT, 'src/main/resources/assets/rtshop/textures/item/leaderboard.png')
FS = '/usr/share/fonts/opentype/noto/NotoSerifCJK-Bold.ttc'
FB = '/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc'

# ---- 자리 값 (1배 픽셀, LeaderboardRenderer 와 같아야 한다) ----
FW, FH = 408, 640            # 앞면 (비석 1.58 × 2.475 블록)
CH = 41                      # 윗모서리 깎음
EMBLEM_Y, TITLE_Y, RULE_Y = 56, 110, 142
ROW0, ROW_STEP = 196, 68
MEDAL_X, NAME_X, VALUE_X = 66, 96, 350
MOTTO_Y, DOTS_Y = 552, 588
K = 2                        # 2배로 그려 줄임

GOLD, GOLD_HI, GOLD_D, GOLD_SH = (236, 192, 84), (255, 236, 160), (160, 112, 36), (110, 74, 20)
OBS = (24, 19, 32)
BAS = (70, 66, 74)


def r(v):
    return int(round(v * K))


def font(path, size):
    return ImageFont.truetype(path, size, index=1)


def darken(c, f):
    return tuple(int(v * (1 - f)) for v in c)


def noise(d, box, base, var, step, seed):
    rnd = random.Random(seed)
    x0, y0, x1, y1 = box
    d.rectangle(box, fill=base)
    for y in range(y0, y1 + 1, step):
        for x in range(x0, x1 + 1, step):
            if rnd.random() < 0.5:
                c = tuple(max(0, min(255, v + rnd.randint(-var, var))) for v in base)
                d.rectangle([x, y, min(x1, x + step - 1), min(y1, y + step - 1)], fill=c)


def hexagon(w, h, ch, i=0.0):
    t = i * 0.414
    return [(i, h - i), (i, ch + t), (ch + t, i), (w - ch - t, i), (w - i, ch + t), (w - i, h - i)]


def gold_rule(img, xa, xb, y, w, diamond=True):
    lay = Image.new('RGBA', img.size, (0, 0, 0, 0))
    ld = ImageDraw.Draw(lay)
    n = 40
    for i in range(n):
        t0, t1 = i / n, (i + 1) / n
        mid = abs((t0 + t1) / 2 - 0.5) * 2
        ld.line([(xa + (xb - xa) * t0, y), (xa + (xb - xa) * t1, y)], fill=(*GOLD_D, int(255 * (1 - mid ** 2))), width=w)
    img.alpha_composite(lay)
    if diamond:
        ImageDraw.Draw(img).regular_polygon(((xa + xb) / 2, y, r(4)), 4, rotation=45, fill=GOLD, outline=GOLD_D)


def gold_text(d, xy, text, f, anchor='mm'):
    x, y = xy
    d.text((x + K, y + K), text, font=f, fill=(40, 26, 8), anchor=anchor)
    d.text((x - K * 0.5, y - K * 0.5), text, font=f, fill=GOLD_HI, anchor=anchor)
    d.text((x, y), text, font=f, fill=GOLD, anchor=anchor)


def crack(rnd, start, ang, length, step, jitter, branch=0.25, depth=0):
    pts = [start]
    x, y = start
    out = []
    for _ in range(max(2, int(length / step))):
        ang += rnd.uniform(-jitter, jitter)
        x += math.cos(ang) * step
        y += math.sin(ang) * step
        pts.append((x, y))
        if depth < 1 and rnd.random() < branch:
            out += crack(rnd, (x, y), ang + rnd.choice([-1, 1]) * rnd.uniform(0.5, 1.0), length * 0.4, step, jitter, 0, depth + 1)
    return [pts] + out


def obsidian(w, h, seed):
    im = Image.new('RGBA', (w, h), (0, 0, 0, 255))
    d = ImageDraw.Draw(im)
    noise(d, (0, 0, w - 1, h - 1), OBS, 5, r(1.5), seed)
    rnd = random.Random(seed + 1)
    for _ in range(int(w * h / (r(1) * r(1) * 700))):        # 보랏빛 결
        px, py = rnd.randint(0, w), rnd.randint(0, h)
        s = r(rnd.choice([1.5, 2, 3, 4.5]))
        d.ellipse([px - s, py - s * 0.6, px + s, py + s * 0.6], fill=rnd.choice([(44, 28, 64), (38, 24, 56), (52, 34, 74)]))
    return im


def sheen(im, mask):
    w, h = im.size
    sh = Image.new('RGBA', im.size, (0, 0, 0, 0))
    sd = ImageDraw.Draw(sh)
    for off, wdt, a in ((r(40), r(64), 22), (r(132), r(24), 15)):
        sd.polygon([(off + r(190), 0), (off + r(190) + wdt, 0), (off + wdt - r(60), h), (off - r(60), h)], fill=(255, 255, 255, a))
    sh = sh.filter(ImageFilter.GaussianBlur(r(5)))
    sh.putalpha(ImageChops.multiply(sh.getchannel('A'), mask))
    im.alpha_composite(sh)


def glow_finish(g):
    """더하기 섞기용: 번진 빛을 더하고 검은 바탕 위에 굳힌다."""
    soft = g.filter(ImageFilter.GaussianBlur(r(3)))
    out = Image.new('RGB', g.size, (0, 0, 0))
    out.paste(soft, (0, 0), soft.getchannel('A').point(lambda a: int(a * 0.55)))
    out.paste(g, (0, 0), g)
    return out


def cracks_draw(im, gl, paths, mask):
    lay = Image.new('RGBA', im.size, (0, 0, 0, 0))
    el = Image.new('RGBA', im.size, (0, 0, 0, 0))
    ld, ed = ImageDraw.Draw(lay), ImageDraw.Draw(el)
    for p in paths:
        ld.line(p, fill=(8, 6, 8, 255), width=r(3))
    for p in paths:
        ld.line(p, fill=(120, 44, 14, 255), width=max(1, r(1)))     # 빛이 꺼져도 틈 안이 붉게 남는다
        ed.line(p, fill=(232, 84, 24, 255), width=r(2))
        ed.line(p, fill=(255, 214, 120, 255), width=max(1, r(0.8)))
    for lay_ in (lay, el):
        lay_.putalpha(ImageChops.multiply(lay_.getchannel('A'), mask))
    im.alpha_composite(lay)
    gl.alpha_composite(el)


def medal(d, gd, x, y, rad, i):
    if i >= 3:
        d.ellipse([x - rad, y - rad, x + rad, y + rad], outline=GOLD_D, width=r(1.6))
        gold_text(d, (x, y - r(0.5)), str(i + 1), font(FS, int(rad * 1.25)))
        return
    d.ellipse([x - rad, y - rad, x + rad, y + rad], fill=GOLD, outline=GOLD_SH, width=r(1.4))
    for kk in range(8):
        a = kk * math.pi / 4
        d.regular_polygon((x + (rad - r(1)) * math.cos(a), y + (rad - r(1)) * math.sin(a), r(2.6)), 4, rotation=45, fill=GOLD_HI)
    g = rad - r(5)
    col = [(255, 132, 36), (206, 218, 232), (204, 118, 64)][i]
    d.ellipse([x - g, y - g, x + g, y + g], fill=darken(col, 0.25) if i else (214, 104, 30), outline=(90, 60, 20), width=max(1, r(0.8)))
    if i == 0:
        gd.ellipse([x - g, y - g, x + g, y + g], fill=(255, 140, 40, 235))
        gd.ellipse([x - g * 0.55, y - g * 0.55, x + g * 0.55, y + g * 0.55], fill=(255, 226, 150, 255))
        d.ellipse([x - g * 0.6, y - g * 0.6, x + g * 0.6, y + g * 0.6], fill=(255, 190, 96))
    else:
        d.ellipse([x - g * 0.7, y - g * 0.7, x + g * 0.3, y + g * 0.3], fill=col)
    d.ellipse([x - g * 0.55, y - g * 0.65, x - g * 0.15, y - g * 0.25], fill=(255, 255, 255))
    f = font(FB, int(g * 1.15))
    d.text((x, y + r(0.5)), str(i + 1), font=f, fill=(70, 30, 8) if i == 0 else (52, 40, 30), anchor='mm')
    if i == 0:
        gd.text((x, y + r(0.5)), str(i + 1), font=f, fill=(70, 30, 8, 255), anchor='mm')


def flame_emblem(d, gd, fx, fy, s=1.0):
    q = lambda v: r(v * s)
    fl = [(fx + q(10) * math.cos(t * math.pi / 12), fy + q(10) * math.sin(t * math.pi / 12)) for t in range(13)]
    fl += [(fx - q(9), fy - q(7)), (fx - q(5.5), fy - q(15)), (fx - q(2), fy - q(22)), (fx, fy - q(27)), (fx + q(2), fy - q(22)), (fx + q(5.5), fy - q(15)), (fx + q(9), fy - q(7))]
    d.line(fl + [fl[0]], fill=GOLD_SH, width=q(2.6))
    d.line(fl + [fl[0]], fill=GOLD, width=q(1.6))
    d.ellipse([fx - q(3.5), fy - q(2.5), fx + q(3.5), fy + q(4.5)], fill=(190, 92, 30))
    gd.ellipse([fx - q(3.5), fy - q(2.5), fx + q(3.5), fy + q(4.5)], fill=(255, 150, 50, 240))
    gd.ellipse([fx - q(1.5), fy - q(0.5), fx + q(1.5), fy + q(2.5)], fill=(255, 230, 170, 255))


def slab(front):
    w, h, ch = r(FW), r(FH), r(CH)
    im = obsidian(w, h, 63 if front else 91)
    gl = Image.new('RGBA', (w, h), (0, 0, 0, 0))
    hexa = hexagon(w - 1, h - 1, ch)
    mask = Image.new('L', (w, h), 0)
    ImageDraw.Draw(mask).polygon(hexa, fill=255)
    sheen(im, mask)
    d, gd = ImageDraw.Draw(im), ImageDraw.Draw(gl)
    d.line(hexa + [hexa[0]], fill=(60, 50, 74), width=r(2))
    # 금 상감 두 겹 + 모서리 금 못
    outer = hexagon(w - 1, h - 1, ch, r(15))
    d.line(outer + [outer[0]], fill=GOLD_SH, width=r(5))
    d.line(outer + [outer[0]], fill=GOLD, width=r(3.2))
    d.line([(px - r(0.8), py - r(0.8)) for px, py in outer[:4]], fill=GOLD_HI, width=max(1, r(0.8)))
    if front:
        inner = hexagon(w - 1, h - 1, ch, r(25))
        d.line(inner + [inner[0]], fill=GOLD_D, width=r(1.4))
    for px, py in outer[1:5]:
        d.ellipse([px - r(3.4), py - r(3.4), px + r(3.4), py + r(3.4)], fill=GOLD_HI, outline=GOLD_SH)
    cx = w // 2
    if front:
        for sx in (-1, 1):            # 아래 모서리: 금 소용돌이 + 불씨 보석
            bx, by = (r(15) if sx < 0 else w - 1 - r(15)), h - 1 - r(15)
            ex, ey = bx - sx * r(26), by - r(26)
            d.arc([bx - sx * r(45) - r(19), by - r(45), bx - sx * r(45) + r(19), by - r(7)], 90 if sx < 0 else 0, 180 if sx < 0 else 90, fill=GOLD, width=r(2.4))
            d.ellipse([ex - r(8), ey - r(8), ex + r(8), ey + r(8)], fill=GOLD, outline=GOLD_SH, width=max(1, r(0.8)))
            d.ellipse([ex - r(4.5), ey - r(4.5), ex + r(4.5), ey + r(4.5)], fill=(200, 96, 30))
            gd.ellipse([ex - r(4.5), ey - r(4.5), ex + r(4.5), ey + r(4.5)], fill=(255, 140, 40, 240))
            gd.ellipse([ex - r(2), ey - r(2.6), ex + r(1), ey], fill=(255, 236, 190, 255))
        flame_emblem(d, gd, cx, r(EMBLEM_Y))
        for sx in (-1, 1):
            gold_rule(im, cx + sx * r(24), cx + sx * r(112), r(EMBLEM_Y) - r(3), r(1.6))
        gold_rule(im, r(58), w - r(58), r(RULE_Y), r(1.6))
        for i in range(4):
            gold_rule(im, r(52), w - r(52), r(ROW0 + ROW_STEP * i + ROW_STEP / 2), max(1, r(0.8)))
        d, gd = ImageDraw.Draw(im), ImageDraw.Draw(gl)
        for i in range(5):
            medal(d, gd, r(MEDAL_X), r(ROW0 + ROW_STEP * i), r(18 if i == 0 else 14.5), i)
    else:
        flame_emblem(d, gd, cx, r(FH * 0.47), 4.2)
        gold_rule(im, r(70), w - r(70), r(FH * 0.60), r(1.6))
        d, gd = ImageDraw.Draw(im), ImageDraw.Draw(gl)
    # 갈라진 틈의 불씨: 가장자리에서 짧게 (글씨 칸에는 닿지 않게)
    rnd = random.Random(70 if front else 170)
    paths = []
    for yy in (112, 236, 322, 418, 500, 596):
        paths += crack(rnd, (r(1), r(yy + rnd.randint(-18, 18))), rnd.uniform(-0.3, 0.3), r(20), r(5), 0.5)
        paths += crack(rnd, (w - r(1), r(yy + rnd.randint(-18, 18))), math.pi + rnd.uniform(-0.3, 0.3), r(20), r(5), 0.5)
    for xx in (52, 150, 262, 368):
        paths += crack(rnd, (r(xx), h), -math.pi / 2 + rnd.uniform(-0.4, 0.4), r(24), r(6), 0.5)
    cracks_draw(im, gl, paths, mask)
    im.putalpha(mask)
    gl.putalpha(ImageChops.multiply(gl.getchannel('A'), mask))
    return im.resize((FW, FH), Image.LANCZOS), glow_finish(gl).resize((FW, FH), Image.LANCZOS)


def tile(base, var, seed, grain=None):
    im = Image.new('RGB', (128, 128))
    d = ImageDraw.Draw(im)
    noise(d, (0, 0, 127, 127), base, var, 4, seed)
    if grain:
        rnd = random.Random(seed + 5)
        for _ in range(26):
            px, py, s = rnd.randint(0, 127), rnd.randint(0, 127), rnd.choice([3, 4, 6])
            d.ellipse([px - s, py - s * 0.6, px + s, py + s * 0.6], fill=rnd.choice(grain))
    return im.resize((64, 64), Image.LANCZOS)


def base_art():
    """받침 두 단의 앞면 틈 (위 절반 = 윗단 1.74칸, 아래 절반 = 아랫단 2칸). 검은 바탕의 빛 그림과, 같은 자리의 어두운 홈."""
    w, h = r(512), r(128)
    dark = Image.new('RGBA', (w, h), (0, 0, 0, 0))
    gl = Image.new('RGBA', (w, h), (0, 0, 0, 0))
    full = Image.new('L', (w, h), 255)
    rnd = random.Random(88)
    paths = []
    for half in (0, 1):
        for xx in range(40, 512, 92):
            paths += crack(rnd, (r(xx + rnd.randint(-18, 18)), r(64 * half + 64)), -math.pi / 2 + rnd.uniform(-0.5, 0.5), r(40), r(7), 0.5, 0.15)
    cracks_draw(dark, gl, paths, full)
    return dark.resize((512, 128), Image.LANCZOS), glow_finish(gl).resize((512, 128), Image.LANCZOS)


def spark():
    s = 64
    im = Image.new('RGB', (s, s), (0, 0, 0))
    px = im.load()
    for y in range(s):
        for x in range(s):
            dd = math.hypot(x - s / 2 + 0.5, y - s / 2 + 0.5) / (s / 2)
            v = max(0.0, 1 - dd)
            core, halo = v ** 4, v ** 1.6 * 0.55
            px[x, y] = (min(255, int(255 * core + 255 * halo)), min(255, int(236 * core + 140 * halo)), min(255, int(190 * core + 40 * halo)))
    return im.resize((16, 16), Image.LANCZOS)


def dot():
    s = 64
    im = Image.new('RGBA', (s, s), (0, 0, 0, 0))
    d = ImageDraw.Draw(im)
    d.ellipse([6, 6, s - 7, s - 7], fill=(40, 30, 30, 255), outline=(*GOLD_D, 255), width=7)
    return im.resize((16, 16), Image.LANCZOS)


def gold_tile():
    im = Image.new('RGB', (16, 16))
    for y in range(16):
        t = y / 15
        c = tuple(int(GOLD_HI[i] * (1 - t * 2) + GOLD[i] * t * 2) if t < 0.5 else int(GOLD[i] * (2 - t * 2) + GOLD_D[i] * (t * 2 - 1)) for i in range(3))
        for x in range(16):
            im.putpixel((x, y), c)
    return im


def item_icon(face, glow):
    s = 256
    im = Image.new('RGBA', (s, s), (0, 0, 0, 0))
    d = ImageDraw.Draw(im)
    d.rectangle([20, 218, 235, 247], fill=(60, 56, 64), outline=(30, 28, 34), width=3)
    d.rectangle([20, 214, 235, 220], fill=GOLD)
    d.rectangle([38, 190, 217, 214], fill=(74, 70, 78), outline=(30, 28, 34), width=3)
    d.rectangle([38, 186, 217, 192], fill=GOLD)
    f = face.resize((118, 185), Image.LANCZOS)
    g = glow.resize((118, 185), Image.LANCZOS).convert('RGB')
    f2 = Image.new('RGBA', f.size)
    f2.paste(ImageChops.add(f.convert('RGB'), g), (0, 0))
    f2.putalpha(f.getchannel('A'))
    big = f2.resize((154, 180), Image.LANCZOS)
    im.alpha_composite(big, (51, 8))
    return im.resize((32, 32), Image.LANCZOS)


def preview(face, glow, base_dark, base_glow):
    """게임이 얹을 글씨까지 넣어 본 그림 (자리 확인용)."""
    im = Image.new('RGB', (FW * 2 + 60, FH + 40), (70, 110, 150))
    for n, lit in enumerate((0.6, 1.0)):
        f = Image.new('RGB', (FW, FH), (70, 110, 150))
        f.paste(face, (0, 0), face)
        f = ImageChops.add(f, glow.point(lambda v, lit=lit: int(v * lit)))
        d = ImageDraw.Draw(f)
        gold_text(d, (FW / 2, TITLE_Y), '이번 주 · 총 수익', font(FS, 27))
        rows = [('Steve', '1,284,500 G'), ('Alex', '1,107,320 G'), ('하늘빛', '962,040 G'), ('Kai_07', '815,900 G'), ('모리', '640,210 G')]
        for i, (nm, v) in enumerate(rows):
            y = ROW0 + ROW_STEP * i
            first = i == 0
            rim, core = ((255, 176, 64), (255, 246, 214)) if first else ((236, 104, 34), (255, 200, 128))
            for t, x, anc, sz in ((nm, NAME_X, 'lm', 30 if first else 24), (v, VALUE_X, 'rm', 24 if first else 21)):
                ff = font(FS, sz)
                d.text((x + 1, y + 1), t, font=ff, fill=(6, 4, 8), anchor=anc)
                d.text((x, y), t, font=ff, fill=core, anchor=anc, stroke_width=1, stroke_fill=rim)
        gold_text(d, (FW / 2, MOTTO_Y), '불이 기억하는 이름들', font(FS, 17))
        for j in range(3):
            d.ellipse([FW / 2 + (j - 1) * 19 - 4, DOTS_Y - 4, FW / 2 + (j - 1) * 19 + 4, DOTS_Y + 4], fill=(255, 150, 50) if j == 0 else (40, 30, 30), outline=GOLD_D)
        im.paste(f, (20 + n * (FW + 20), 20))
    return im


def keyed(im, floor=0.14):
    """셰이더용 빛 그림 (3.90.1): 검은 바탕을 투명하게 — 밝기가 투명도가 되고, 빛깔은 그만큼 밝혀 둔다 (섞은 결과가 더하기 섞기와 비슷하게).

    셰이더(Photon 등)는 RenderType.eyes 를 "스스로 빛나는 불투명 단계"로 그려서, 검은 바탕이 그대로 칠해져 앞면의 금 상감 · 문장 · 메달을 덮었다
    (사용자 11-29 23:58 스크린샷). 그래서 셰이더가 켜져 있으면 이 그림을 반투명 단계(RenderType.text)로 그린다. 셰이더는 투명도 0.1 아래를 버리므로 floor 아래는 아예 비운다.
    """
    im = im.convert('RGBA')
    px = im.load()
    for y in range(im.height):
        for x in range(im.width):
            r, g, b, _ = px[x, y]
            m = max(r, g, b)
            a = m / 255.0
            if a < floor:
                px[x, y] = (0, 0, 0, 0)
            else:
                px[x, y] = (min(255, round(r / a)), min(255, round(g / a)), min(255, round(b / a)), m)
    return im


if __name__ == '__main__':
    os.makedirs(OUT, exist_ok=True)
    os.makedirs(os.path.dirname(ITEM), exist_ok=True)
    face, glow = slab(True)
    back, back_glow = slab(False)
    bd, bg = base_art()
    face.save(os.path.join(OUT, 'face.png'))
    glow.save(os.path.join(OUT, 'face_glow.png'))
    back.save(os.path.join(OUT, 'back.png'))
    back_glow.save(os.path.join(OUT, 'back_glow.png'))
    bd.save(os.path.join(OUT, 'base_cracks.png'))
    bg.save(os.path.join(OUT, 'base_glow.png'))
    tile(OBS, 5, 11, [(44, 28, 64), (38, 24, 56), (52, 34, 74)]).save(os.path.join(OUT, 'obsidian.png'))
    tile(BAS, 8, 12).save(os.path.join(OUT, 'basalt.png'))
    gold_tile().save(os.path.join(OUT, 'gold.png'))
    spark().save(os.path.join(OUT, 'spark.png'))
    keyed(glow).save(os.path.join(OUT, 'face_glow_sh.png'))
    keyed(back_glow).save(os.path.join(OUT, 'back_glow_sh.png'))
    keyed(bg).save(os.path.join(OUT, 'base_glow_sh.png'))
    keyed(spark()).save(os.path.join(OUT, 'spark_sh.png'))
    dot().save(os.path.join(OUT, 'dot.png'))
    item_icon(face, glow).save(ITEM)
    if PREVIEW:
        preview(face, glow, bd, bg).save(os.path.join(OUT, 'preview.png'))
    print('leaderboard art →', OUT)
