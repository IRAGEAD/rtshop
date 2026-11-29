# M-22 리더보드 블록 — 「아 · 불씨의 비석」을 세밀하게 (사용자 11-29 10:39 "아 - 불씨의 비석을 바탕으로 디자인을 더 세밀하게 발전시켜줘")
# python3 tools/gen_leaderboard_mock6.py <출력.png>
# 큰 그림(낮) · 밤 · 종목이 바뀌는 연출 세 장면 · 가까이 본 곳 셋 · 만드는 데 쓸 설명. 게임 화면처럼 그린 시안일 뿐 실제 텍스처가 아니다.
import math
import os
import random
import sys

from PIL import Image, ImageDraw, ImageFilter

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from gen_leaderboard_mock3 import FB, FS, GOLD, GOLD_D, GOLD_HI, ROWS, font, ground, sky, tex  # noqa: E402
from gen_leaderboard_mock4 import darken, haze, lighten, tint  # noqa: E402

OUT = sys.argv[1] if len(sys.argv) > 1 else 'leaderboard_ember_stone.png'
BW, BH = 1000, 820           # 기본 크기 (k = 1)
OBS, OBS_SIDE, OBS_TOP = (24, 19, 32), (13, 10, 18), (46, 38, 58)          # 흑요석: 앞 · 옆 · 위
BAS, BAS_TOP, BAS_SIDE = (70, 66, 74), (98, 94, 102), (48, 45, 52)          # 현무암 받침
DEPTH = (22, -12)            # 두께 (오른쪽 위로)
CATS = ['총 수익', '몬스터 처치', '보스 처치']


class Ctx:
    def __init__(self, k, night):
        self.k, self.night = k, night
        self.W, self.H = int(BW * k), int(BH * k)
        self.GY = self.H - 2 * self.r(48)
        self.cx = self.W // 2

    def r(self, v):
        return int(round(v * self.k))


def town(d, c, seed=7):
    """베스탈리아 거리 (mock4 와 같은 모양, 크기만 k 배)."""
    r, GY = c.r, c.GY
    rnd = random.Random(seed)
    stone, stone_d, slate = (156, 156, 160), (132, 132, 138), (84, 88, 102)
    wins = []
    kx = r(110)
    d.rectangle([kx - r(70), GY - r(260), kx + r(70), GY], fill=stone)
    for k in range(-70, 70, 26):
        d.rectangle([kx + r(k), GY - r(276), kx + r(k + 13), GY - r(260)], fill=stone)
    for tx, th in ((kx - r(78), r(316)), (kx + r(88), r(350))):
        d.rectangle([tx - r(24), GY - th, tx + r(24), GY], fill=stone_d)
        d.polygon([(tx - r(33), GY - th), (tx, GY - th - r(72)), (tx + r(33), GY - th)], fill=slate)
        wins.append((tx - r(4), GY - th + r(34), tx + r(4), GY - th + r(52)))
    x = r(210)
    while x < c.W + r(40):
        w, h, rh = r(rnd.randint(84, 128)), r(rnd.randint(94, 148)), r(rnd.randint(48, 70))
        wall, beam = (234, 228, 212), (98, 70, 48)
        roof = rnd.choice([(178, 84, 60), (162, 72, 52), (190, 98, 66)])
        d.rectangle([x, GY - h, x + w, GY], fill=wall, outline=beam, width=r(4))
        d.line([(x, GY - h // 2), (x + w, GY - h // 2)], fill=beam, width=r(4))
        d.line([(x + w // 2, GY - h), (x + w // 2, GY)], fill=beam, width=r(3))
        d.polygon([(x - r(10), GY - h + r(2)), (x + w // 2, GY - h - rh), (x + w + r(10), GY - h + r(2))], fill=roof)
        for wx in (x + w // 4, x + 3 * w // 4):
            for wy in (GY - h + r(16), GY - h // 2 + r(14)):
                d.rectangle([wx - r(9), wy, wx + r(9), wy + r(20)], fill=(86, 102, 120), outline=beam, width=r(2))
                wins.append((wx - r(7), wy + r(2), wx + r(7), wy + r(18)))
        x += w + r(rnd.randint(8, 24))
    return wins


def inset(c, x0, x1, top, bot, ch, i):
    """모서리를 깎은 판의 안쪽 테 (i 만큼 들어온 선)."""
    t = i * 0.414
    return [(x0 + i, bot - i), (x0 + i, top + ch + t), (x0 + ch + t, top + i), (x1 - ch - t, top + i), (x1 - i, top + ch + t), (x1 - i, bot - i)]


def crack(rnd, start, ang, length, step, jitter, branch=0.25, depth=0):
    """갈라진 틈: (점들, [가지...])."""
    pts = [start]
    x, y = start
    out = []
    n = max(2, int(length / step))
    for _ in range(n):
        ang += rnd.uniform(-jitter, jitter)
        x += math.cos(ang) * step
        y += math.sin(ang) * step
        pts.append((x, y))
        if depth < 1 and rnd.random() < branch:
            out += crack(rnd, (x, y), ang + rnd.choice([-1, 1]) * rnd.uniform(0.5, 1.0), length * 0.4, step, jitter, 0, depth + 1)
    return [pts] + out


def burn_text(d, ed, xy, text, f, anchor, night, first, k):
    """타오르는 글씨: 돌에는 새긴 홈, 빛나는 층에는 주황 테 + 밝은 속."""
    x, y = xy
    o = max(1, int(round(k)))
    d.text((x + o, y + o), text, font=f, fill=(6, 4, 8), anchor=anchor)
    d.text((x, y), text, font=f, fill=(40, 20, 16), anchor=anchor)
    a = 255 if night else 225
    rim = (255, 176, 64) if first else (236, 104, 34)
    core = (255, 246, 214) if first else (255, 200, 128)
    ed.text((x, y), text, font=f, fill=(*rim, a), anchor=anchor, stroke_width=o, stroke_fill=(*rim, int(a * 0.8)))
    ed.text((x, y), text, font=f, fill=(*core, a), anchor=anchor)


def gold_text(d, xy, text, f, anchor, k):
    """금박 새김: 그림자 · 금 · 윗빛."""
    x, y = xy
    o = max(1, int(round(k)))
    d.text((x + o, y + o), text, font=f, fill=(40, 26, 8), anchor=anchor)
    d.text((x - o * 0.5, y - o * 0.5), text, font=f, fill=GOLD_HI, anchor=anchor)
    d.text((x, y), text, font=f, fill=GOLD, anchor=anchor)


def gold_rule(img, c, xa, xb, y, w):
    """끝으로 갈수록 흐려지는 금선 + 가운데 마름모."""
    lay = Image.new('RGBA', img.size, (0, 0, 0, 0))
    ld = ImageDraw.Draw(lay)
    n = 40
    for i in range(n):
        t0, t1 = i / n, (i + 1) / n
        mid = abs((t0 + t1) / 2 - 0.5) * 2
        a = int(255 * (1 - mid ** 2))
        ld.line([(xa + (xb - xa) * t0, y), (xa + (xb - xa) * t1, y)], fill=(*GOLD_D, a), width=w)
    img.alpha_composite(lay)
    d = ImageDraw.Draw(img)
    d.regular_polygon(((xa + xb) / 2, y, c.r(5)), 4, rotation=45, fill=GOLD, outline=GOLD_D)


def gem_medal(d, ed, x, y, rad, i, night, c):
    """불씨 보석 메달: 금테 + 보석 (1등은 불씨, 2등 은빛, 3등 구릿빛). 4 · 5등은 금 고리 안 숫자."""
    r = c.r
    if i >= 3:
        d.ellipse([x - rad, y - rad, x + rad, y + rad], outline=GOLD_D, width=r(2))
        gold_text(d, (x, y), str(i + 1), font(FS, int(rad * 1.25)), 'mm', c.k)
        return
    d.ellipse([x - rad, y - rad, x + rad, y + rad], fill=GOLD, outline=(110, 74, 20), width=r(2))
    for kk in range(8):   # 톱니 테
        a = kk * math.pi / 4
        d.regular_polygon((x + (rad - r(1)) * math.cos(a), y + (rad - r(1)) * math.sin(a), r(3)), 4, rotation=45, fill=GOLD_HI)
    g = rad - r(6)
    col = [(255, 132, 36), (206, 218, 232), (204, 118, 64)][i]
    d.ellipse([x - g, y - g, x + g, y + g], fill=darken(col, 0.25), outline=(90, 60, 20), width=r(1))
    if i == 0:
        ed.ellipse([x - g, y - g, x + g, y + g], fill=(255, 140, 40, 255 if night else 220))
        ed.ellipse([x - g * 0.55, y - g * 0.55, x + g * 0.55, y + g * 0.55], fill=(255, 226, 150, 255))
    else:
        d.ellipse([x - g * 0.7, y - g * 0.7, x + g * 0.3, y + g * 0.3], fill=col)
    d.ellipse([x - g * 0.55, y - g * 0.65, x - g * 0.15, y - g * 0.25], fill=(255, 255, 255))
    f = font(FB, int(g * 1.15))
    (ed if i == 0 else d).text((x, y + r(1)), str(i + 1), font=f, fill=(70, 30, 8, 255) if i == 0 else (52, 40, 30), anchor='mm')


def monolith(ob, em, lt, c, cat, phase=None, seed_shift=0):
    r, k, night, cx, GY = c.r, c.k, c.night, c.cx, c.GY
    d, ed, ld = ImageDraw.Draw(ob), ImageDraw.Draw(em), ImageDraw.Draw(lt)
    dx, dy = r(DEPTH[0]), r(DEPTH[1])

    def box3(x0, y0, x1, y1, front, top, side, seed, var=8):
        d.polygon([(x0, y0), (x1, y0), (x1 + dx, y0 + dy), (x0 + dx, y0 + dy)], fill=top)
        d.polygon([(x1, y0), (x1 + dx, y0 + dy), (x1 + dx, y1 + dy), (x1, y1)], fill=side)
        tex(d, (x0, y0, x1, y1), front, var, r(4), seed)

    # 받침 두 단: 현무암 + 금띠
    box3(cx - r(300), GY - r(34), cx + r(300), GY, BAS, BAS_TOP, BAS_SIDE, 61)
    gold_bar(d, (cx - r(300), GY - r(37), cx + r(300), GY - r(31)))
    box3(cx - r(262), GY - r(72), cx + r(262), GY - r(37), BAS, BAS_TOP, BAS_SIDE, 62)
    gold_bar(d, (cx - r(262), GY - r(75), cx + r(262), GY - r(69)))
    # 비석: 윗모서리를 깎은 흑요석 (꼭대기 장식 없음)
    x0, x1, top, bot, ch = cx - r(236), cx + r(236), r(116), GY - r(75), r(46)
    front = [(x0, bot), (x0, top + ch), (x0 + ch, top), (x1 - ch, top), (x1, top + ch), (x1, bot)]
    d.polygon([(x1, top + ch), (x1 + dx, top + ch + dy), (x1 + dx, bot + dy), (x1, bot)], fill=OBS_SIDE)
    d.polygon([(x1 - ch, top), (x1 - ch + dx, top + dy), (x1 + dx, top + ch + dy), (x1, top + ch)], fill=darken(OBS_TOP, 0.2))
    d.polygon([(x0 + ch, top), (x0 + ch + dx, top + dy), (x1 - ch + dx, top + dy), (x1 - ch, top)], fill=OBS_TOP)
    d.polygon([(x0, top + ch), (x0 + dx, top + ch + dy), (x0 + ch + dx, top + dy), (x0 + ch, top)], fill=lighten(OBS_TOP, 0.08))
    face = Image.new('RGB', ob.size)
    tex(ImageDraw.Draw(face), (0, 0, c.W - 1, c.H - 1), OBS, 5, r(3), 63)
    fd = ImageDraw.Draw(face)
    rnd = random.Random(64)
    for _ in range(int(160 * k)):        # 보랏빛 결
        px, py = rnd.randint(x0, x1), rnd.randint(top, bot)
        s = r(rnd.choice([2, 3, 4, 6]))
        fd.ellipse([px - s, py - s * 0.6, px + s, py + s * 0.6], fill=rnd.choice([(44, 28, 64), (38, 24, 56), (52, 34, 74)]))
    m = Image.new('L', ob.size, 0)
    ImageDraw.Draw(m).polygon(front, fill=255)
    ob.paste(face, (0, 0), m)
    sh = Image.new('RGBA', ob.size, (0, 0, 0, 0))   # 흑요석 광택 두 줄
    sd = ImageDraw.Draw(sh)
    for off, wdt, a in ((r(40), r(70), 20), (r(140), r(26), 14)):
        sd.polygon([(x0 + off, top), (x0 + off + wdt, top), (x0 + off + wdt - r(220), bot), (x0 + off - r(220), bot)], fill=(255, 255, 255, a))
    sh = sh.filter(ImageFilter.GaussianBlur(r(6)))
    sh.putalpha(Image.composite(sh.getchannel('A'), Image.new('L', ob.size, 0), m))
    ob.alpha_composite(sh)
    d = ImageDraw.Draw(ob)
    d.line(front + [front[0]], fill=(60, 50, 74), width=r(2))
    # 금 상감 테: 굵은 테(빛 · 그림자) + 가는 안쪽 테
    outer = inset(c, x0, x1, top, bot, ch, r(18))
    d.line(outer + [outer[0]], fill=(110, 74, 20), width=r(6))
    d.line(outer + [outer[0]], fill=GOLD, width=r(4))
    d.line([(px - r(1), py - r(1)) for px, py in outer[:4]], fill=GOLD_HI, width=r(1))
    inner = inset(c, x0, x1, top, bot, ch, r(30))
    d.line(inner + [inner[0]], fill=GOLD_D, width=r(2))
    for px, py in outer[1:5]:     # 모서리 금 못
        d.ellipse([px - r(4), py - r(4), px + r(4), py + r(4)], fill=GOLD_HI, outline=(110, 74, 20))
    for sx in (-1, 1):            # 아래 모서리: 금 소용돌이 + 불씨 보석
        bx, by = (x0 + r(18)) if sx < 0 else (x1 - r(18)), bot - r(18)
        ex, ey = bx - sx * r(30), by - r(30)
        d.arc([bx - sx * r(52) - r(22), by - r(52), bx - sx * r(52) + r(22), by - r(8)], 90 if sx < 0 else 0, 180 if sx < 0 else 90, fill=GOLD, width=r(3))
        d.ellipse([ex - r(9), ey - r(9), ex + r(9), ey + r(9)], fill=GOLD, outline=(110, 74, 20), width=r(1))
        ed.ellipse([ex - r(5), ey - r(5), ex + r(5), ey + r(5)], fill=(255, 140, 40, 255 if night else 230))
        ed.ellipse([ex - r(2), ey - r(3), ex + r(1), ey], fill=(255, 236, 190, 255))
    # 불꽃 문장 (얼굴 안에 새긴 것) + 제목 + 금선
    fx, fy = cx, top + r(52)
    fl = [(fx + r(11) * math.cos(t * math.pi / 12), fy + r(11) * math.sin(t * math.pi / 12)) for t in range(13)]
    fl += [(fx - r(10), fy - r(8)), (fx - r(6), fy - r(17)), (fx - r(2), fy - r(25)), (fx, fy - r(31)), (fx + r(2), fy - r(25)), (fx + r(6), fy - r(17)), (fx + r(10), fy - r(8))]
    d.line(fl + [fl[0]], fill=GOLD, width=r(2))
    ed.ellipse([fx - r(4), fy - r(3), fx + r(4), fy + r(5)], fill=(255, 150, 50, 240))
    for sx in (-1, 1):
        gold_rule(ob, c, cx + sx * r(28), cx + sx * r(130), fy - r(4), r(2))
    d = ImageDraw.Draw(ob)
    gold_text(d, (cx, top + r(104)), '이번 주 · ' + cat, font(FS, r(31)), 'mm', k)
    if night:
        ed.text((cx, top + r(104)), '이번 주 · ' + cat, font=font(FS, r(31)), fill=(255, 214, 130, 200), anchor='mm')
    gold_rule(ob, c, cx - r(170), cx + r(170), top + r(136), r(2))
    d = ImageDraw.Draw(ob)
    # 순위: 불씨 보석 메달 · 타오르는 이름 · 금 사이줄
    rows = ROWS[cat]
    ry0, step = top + r(184), r(62)
    lay = Image.new('RGBA', ob.size, (0, 0, 0, 0))     # 바뀌는 중이면 글씨를 흐리게
    eml = Image.new('RGBA', ob.size, (0, 0, 0, 0))
    lyd, emd = ImageDraw.Draw(lay), ImageDraw.Draw(eml)
    for i, (n, v) in enumerate(rows):
        y = ry0 + i * step
        gem_medal(lyd, emd, x0 + r(78), y, r(21 if i == 0 else 17), i, night, c)
        burn_text(lyd, emd, (x0 + r(114), y), n, font(FS, r(34 if i == 0 else 27)), 'lm', night, i == 0, k)
        burn_text(lyd, emd, (x1 - r(72), y), v, font(FS, r(28 if i == 0 else 24)), 'rm', night, i == 0, k)
    if phase == 'out':
        lay.putalpha(lay.getchannel('A').point(lambda a: int(a * 0.35)))
        eml.putalpha(eml.getchannel('A').point(lambda a: int(a * 0.3)))
    elif phase == 'in':
        eml = Image.alpha_composite(eml, eml.filter(ImageFilter.GaussianBlur(r(3))))
    ob.alpha_composite(lay)
    em.alpha_composite(eml)
    d, ed = ImageDraw.Draw(ob), ImageDraw.Draw(em)
    for i in range(len(rows) - 1):
        gold_rule(ob, c, x0 + r(60), x1 - r(60), ry0 + i * step + r(31), r(1))
    d = ImageDraw.Draw(ob)
    # 아래 새김 + 종목 표시 (불씨 점 셋)
    iy = bot - r(66)
    for sx in (-1, 1):
        gold_rule(ob, c, cx + sx * r(118), cx + sx * r(190), iy, r(1))
    d = ImageDraw.Draw(ob)
    gold_text(d, (cx, iy), '불이 기억하는 이름들', font(FS, r(19)), 'mm', k)
    if night:
        ImageDraw.Draw(em).text((cx, iy), '불이 기억하는 이름들', font=font(FS, r(19)), fill=(255, 200, 120, 150), anchor='mm')
    cur = CATS.index(cat) if cat in CATS else 0
    for j in range(3):
        px, py = cx + (j - 1) * r(22), bot - r(38)
        d.ellipse([px - r(5), py - r(5), px + r(5), py + r(5)], fill=(40, 30, 30), outline=GOLD_D, width=r(1))
        if j == cur:
            ed.ellipse([px - r(4), py - r(4), px + r(4), py + r(4)], fill=(255, 150, 50, 255))
    # 갈라진 틈의 불씨: 바깥 가장자리 · 옆면 · 받침 (글씨 칸에는 닿지 않게 짧게)
    rnd = random.Random(70 + seed_shift)
    paths = []
    for yy in (top + r(120), top + r(250), top + r(330), top + r(420), bot - r(40)):
        paths += crack(rnd, (x0 + r(2), yy + r(rnd.randint(-20, 20))), rnd.uniform(-0.3, 0.3), r(24), r(6), 0.5)
        paths += crack(rnd, (x1 - r(2), yy + r(rnd.randint(-20, 20))), math.pi + rnd.uniform(-0.3, 0.3), r(24), r(6), 0.5)
    for xx in (x0 + r(60), x0 + r(170), x1 - r(150), x1 - r(40)):
        paths += crack(rnd, (xx, bot), -math.pi / 2 + rnd.uniform(-0.4, 0.4), r(28), r(7), 0.5)
    for yy in (top + r(160), top + r(300), bot - r(120)):     # 옆면
        paths += crack(rnd, (x1 + dx * 0.2, yy), -0.5 + rnd.uniform(-0.2, 0.2), r(26), r(6), 0.4, 0.1)
    for xx in range(cx - r(250), cx + r(251), r(125)):       # 받침
        paths += crack(rnd, (xx + r(rnd.randint(-20, 20)), GY), -math.pi / 2 + rnd.uniform(-0.5, 0.5), r(24), r(6), 0.5, 0.15)
    a = 255 if night else 215
    cm = Image.new('L', ob.size, 0)          # 틈은 돌 안에만
    cmd = ImageDraw.Draw(cm)
    cmd.polygon(front, fill=255)
    cmd.polygon([(x1, top + ch), (x1 + dx, top + ch + dy), (x1 + dx, bot + dy), (x1, bot)], fill=255)
    cmd.rectangle([cx - r(300), GY - r(31), cx + r(300), GY], fill=255)
    cmd.rectangle([cx - r(262), GY - r(69), cx + r(262), GY - r(37)], fill=255)
    gl = Image.new('RGBA', ob.size, (0, 0, 0, 0))
    el = Image.new('RGBA', ob.size, (0, 0, 0, 0))
    gld, eld = ImageDraw.Draw(gl), ImageDraw.Draw(el)
    for p in paths:
        gld.line(p, fill=(8, 6, 8, 255), width=r(4))
    for p in paths:
        eld.line(p, fill=(232, 84, 24, a), width=r(2))
        eld.line(p, fill=(255, 214, 120, a), width=max(1, r(1)))
    for lay_ in (gl, el):
        lay_.putalpha(Image.composite(lay_.getchannel('A'), Image.new('L', ob.size, 0), cm))
    ob.alpha_composite(gl)
    em.alpha_composite(el)
    d, ed = ImageDraw.Draw(ob), ImageDraw.Draw(em)
    # 불티: 틈과 위에서 피어오름 (꼬리 달린 것도)
    rnd = random.Random(80 + seed_shift)
    n = 60 if night else 34
    if phase == 'out':
        n += 90
    for i in range(n):
        if phase == 'out' and i >= n - 90:
            px, py = rnd.uniform(x0 + r(60), x1 - r(60)), rnd.uniform(ry0 - r(30), ry0 + 4 * step + r(20))
        else:
            px, py = rnd.uniform(x0 - r(60), x1 + r(80)), rnd.uniform(r(30), bot)
        s = r(rnd.choice([1.2, 1.6, 2.2, 2.8]))
        col = rnd.choice([(255, 150, 60), (255, 214, 120), (255, 110, 40)])
        ed.ellipse([px - s, py - s, px + s, py + s], fill=(*col, 235))
        if rnd.random() < 0.35:
            ed.line([(px, py + s), (px + r(rnd.uniform(-2, 2)), py + s + r(rnd.uniform(6, 14)))], fill=(*col, 120), width=max(1, int(s)))
    if night:
        ld.ellipse([cx - r(360), GY - r(70), cx + r(360), GY + r(80)], fill=(255, 120, 40, 96))
        ld.ellipse([cx - r(300), top + r(80), cx + r(300), bot], fill=(255, 140, 60, 40))


def gold_bar(d, box):
    x0, y0, x1, y1 = box
    d.rectangle(box, fill=GOLD)
    d.line([(x0, y0), (x1, y0)], fill=GOLD_HI, width=2)
    d.line([(x0, y1), (x1, y1)], fill=GOLD_D, width=2)


def render(night, cat, k=1.0, phase=None):
    c = Ctx(k, night)
    im = sky(c.W, c.H, night).convert('RGBA')
    tl = Image.new('RGBA', (c.W, c.H), (0, 0, 0, 0))
    wins = town(ImageDraw.Draw(tl), c)
    tl = haze(tl, (196, 218, 238), 0.45)
    if night:
        tl = tint(tl)
    im.alpha_composite(tl)
    if night:
        wl = Image.new('RGBA', (c.W, c.H), (0, 0, 0, 0))
        wd = ImageDraw.Draw(wl)
        rnd = random.Random(17)
        for b in wins:
            if rnd.random() < 0.72:
                wd.rectangle(b, fill=(255, 196, 112, 230))
        im.alpha_composite(wl.filter(ImageFilter.GaussianBlur(c.r(5))))
        im.alpha_composite(wl)
    ob = Image.new('RGBA', (c.W, c.H), (0, 0, 0, 0))
    ground(ImageDraw.Draw(ob), c.W, c.H, False, s=c.r(48))
    em = Image.new('RGBA', (c.W, c.H), (0, 0, 0, 0))
    lt = Image.new('RGBA', (c.W, c.H), (0, 0, 0, 0))
    monolith(ob, em, lt, c, cat, phase)
    if night:
        ob = tint(ob)
    im.alpha_composite(ob)
    if night:
        im.alpha_composite(lt.filter(ImageFilter.GaussianBlur(c.r(40))))
    g = em.filter(ImageFilter.GaussianBlur(c.r(10 if night else 5)))
    im.alpha_composite(g)
    if night:
        im.alpha_composite(g)
    im.alpha_composite(em)
    return im.convert('RGB'), c


if __name__ == '__main__':
    BG, LINE, TXT, HEAD = (30, 26, 22), (214, 170, 84), (235, 225, 205), (255, 220, 130)
    big, c1 = render(False, '총 수익', 1.0)
    night, _ = render(True, '몬스터 처치', 1.0)
    hi, c2 = render(False, '총 수익', 2.0)
    frames = [render(False, '총 수익', 1.0)[0], render(False, '총 수익', 1.0, 'out')[0], render(False, '몬스터 처치', 1.0, 'in')[0]]
    pad, top = 26, 100
    SW = pad * 3 + BW + 830
    SH = top + BH + 70 + 250 + 60 + 150
    cv = Image.new('RGB', (SW, SH), BG)
    cd = ImageDraw.Draw(cv)
    cd.text((SW // 2, 40), '아 · 불씨의 비석 — 세밀하게 다듬은 시안', font=font(FB, 36), fill=HEAD, anchor='mm')
    cd.text((pad + BW // 2, 82), '낮 · 「이번 주 · 총 수익」', font=font(FB, 22), fill=HEAD, anchor='mm')
    cv.paste(big, (pad, top))
    cd.rectangle([pad - 2, top - 2, pad + BW + 1, top + BH + 1], outline=LINE, width=2)
    # 오른쪽: 밤
    x2 = pad * 2 + BW
    NW, NH = 830, int(830 * BH / BW)
    cd.text((x2 + NW // 2, 82), '밤 · 틈과 이름이 불씨처럼 빛남', font=font(FB, 22), fill=HEAD, anchor='mm')
    cv.paste(night.resize((NW, NH), Image.LANCZOS), (x2, top))
    cd.rectangle([x2 - 2, top - 2, x2 + NW + 1, top + NH + 1], outline=LINE, width=2)
    # 오른쪽 아래: 가까이 본 곳 (2배 그림에서 자름) — 위에 1등 줄, 아래에 모서리 · 틈
    cx2, top2 = c2.cx, c2.r(116)
    x0b, x1b, bot2 = cx2 - c2.r(236), cx2 + c2.r(236), c2.GY - c2.r(75)
    r2 = c2.r
    cy0 = top + NH + 46
    cd.text((x2 + NW // 2, cy0 - 20), '가까이 본 곳', font=font(FB, 20), fill=HEAD, anchor='mm')
    wide = hi.crop((x0b + r2(44), top2 + r2(158), x1b - r2(44), top2 + r2(214)))
    wide = wide.resize((NW, int(wide.height * NW / wide.width)), Image.LANCZOS)
    cv.paste(wide, (x2, cy0))
    cd.rectangle([x2 - 2, cy0 - 2, x2 + NW + 1, cy0 + wide.height + 1], outline=LINE, width=2)
    cd.text((x2 + NW // 2, cy0 + wide.height + 18), '1등: 불씨 보석 메달 · 금빛 흰 불로 타오르는 이름과 기록', font=font(FB, 15), fill=TXT, anchor='mm')
    cy1 = cy0 + wide.height + 40
    sw = (NW - 16) // 2
    for i, (box, cap) in enumerate((
            ((x0b - r2(16), bot2 - r2(72), x0b + r2(184), bot2 + r2(36)), '모서리: 금 상감 두 겹 · 금 소용돌이 · 불씨 보석'),
            ((x1b - r2(116), bot2 - r2(118), x1b + r2(84), bot2 - r2(10)), '틈의 불씨: 앞면 가장자리 · 옆면 · 불씨 보석'))):
        im3 = hi.crop(box)
        im3 = im3.resize((sw, int(im3.height * sw / im3.width)), Image.LANCZOS)
        xx = x2 + i * (sw + 16)
        cv.paste(im3, (xx, cy1))
        cd.rectangle([xx - 2, cy1 - 2, xx + sw + 1, cy1 + im3.height + 1], outline=LINE, width=2)
        cd.text((xx + sw // 2, cy1 + im3.height + 18), cap, font=font(FB, 15), fill=TXT, anchor='mm')
    # 아래 왼쪽: 종목이 바뀌는 연출 (10초마다)
    fy = top + BH + 70
    cd.text((pad + BW // 2, fy - 24), '10초마다 종목이 바뀔 때: 이름이 불티로 흩어졌다가 → 새 종목의 이름이 타오르며 떠오름', font=font(FB, 20), fill=HEAD, anchor='mm')
    fw = (BW - 2 * 20) // 3
    labels = ['① 지금 종목 (총 수익)', '② 이름이 불티로 흩어짐', '③ 새 종목 (몬스터 처치)이 타오름']
    for i, fr in enumerate(frames):
        cropbox = (c1.cx - c1.r(236), c1.r(116) + c1.r(70), c1.cx + c1.r(236), c1.r(116) + c1.r(470))
        f2 = fr.crop(cropbox)
        f2 = f2.resize((fw, int(f2.height * fw / f2.width)), Image.LANCZOS)
        xx = pad + i * (fw + 20)
        cv.paste(f2, (xx, fy))
        cd.rectangle([xx - 2, fy - 2, xx + fw + 1, fy + f2.height + 1], outline=LINE, width=2)
        cd.text((xx + fw // 2, fy + f2.height + 18), labels[i], font=font(FB, 16), fill=TXT, anchor='mm')
        if i < 2:
            cd.text((xx + fw + 10, fy + f2.height // 2), '›', font=font(FB, 30), fill=HEAD, anchor='mm')
    # 맨 아래: 만드는 데 쓸 설명
    ny = SH - 132
    notes = [
        '크기: 가로 2칸 · 높이 3칸 (받침 포함), 두께 1칸 — 마을 광장 · 성 앞에 세움. 블록 하나를 놓으면 나머지 칸이 함께 생김',
        '재질: 보랏빛 결이 도는 흑요석 판 · 금 상감 테(모서리 금 못 · 아래 금 소용돌이와 불씨 보석) · 현무암 두 단 받침과 금띠 · 꼭대기 장식 없음',
        '글씨: 제목은 금박 새김, 이름과 기록은 돌 안에서 타오르듯 (1등은 금빛 흰 불, 2 · 3등은 은 · 구리 보석 메달), 아래에 「불이 기억하는 이름들」',
        '움직임: 틈의 불씨가 4초마다 숨 쉬듯 밝아졌다 어두워지고 불티가 위로 날림 · 밤에는 둘레를 은은하게 비춤 (빛 10) · 10초마다 종목 바뀜',
    ]
    for i, t in enumerate(notes):
        cd.text((pad, ny + i * 30), t, font=font(FB, 17), fill=TXT if i else HEAD, anchor='lm')
    cv.save(OUT)
    print(OUT, cv.size)
