# M-22 리더보드 블록 — 나-2 대리석 기념비를 더 고급스럽게 (사용자 11-29 10:00): python3 tools/gen_leaderboard_mock3.py <출력.png>
# 11-29 10:03 왕관 제거 → 10:06 꼭대기 장식 자체를 없애고, 받침대의 초록 대리석을 회색 대리석으로.
# 게임 화면처럼 그린 시안일 뿐 실제 텍스처가 아니다. 큰 그림(낮) + 밤(등불이 켜진 모습) + 종목이 바뀌는 모습 셋.
import math, random, sys
from PIL import Image, ImageDraw, ImageFilter, ImageFont

OUT = sys.argv[1] if len(sys.argv) > 1 else 'leaderboard_marble.png'
FB = '/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc'
FS = '/usr/share/fonts/opentype/noto/NotoSerifCJK-Bold.ttc'


def font(path, size):
    return ImageFont.truetype(path, size, index=1)


GOLD = (236, 192, 84)
GOLD_HI = (255, 236, 160)
GOLD_D = (160, 112, 36)
MEDAL = [(255, 205, 64), (214, 222, 230), (214, 140, 82)]


def sky(W, H, night):
    im = Image.new('RGB', (W, H))
    d = ImageDraw.Draw(im)
    for y in range(H):
        t = y / H
        if night:
            c = (int(14 + 20 * t), int(18 + 26 * t), int(46 + 40 * t))
        else:
            c = (int(118 + 70 * t), int(170 + 46 * t), int(236 - 6 * t))
        d.line([(0, y), (W, y)], fill=c)
    if night:
        rnd = random.Random(5)
        for _ in range(90):
            x, y = rnd.randrange(W), rnd.randrange(int(H * 0.55))
            b = rnd.randint(150, 255)
            d.point((x, y), fill=(b, b, b))
    return im


def ground(d, W, H, night, s=40):
    rnd = random.Random(3)
    top = H - 2 * s
    for x in range(0, W, s):
        for y in range(top, H, s):
            # 마을 광장: 매끈한 돌 블록 바닥
            base = (150, 150, 146) if not night else (70, 72, 80)
            d.rectangle([x, y, x + s - 1, y + s - 1], fill=base)
            for _ in range(20):
                px, py = x + rnd.randrange(0, s, 4), y + rnd.randrange(0, s, 4)
                c = tuple(max(0, min(255, v + rnd.randint(-14, 14))) for v in base)
                d.rectangle([px, py, px + 3, py + 3], fill=c)
            d.rectangle([x, y, x + s - 1, y + s - 1], outline=tuple(max(0, v - 30) for v in base))
    return top


def tex(d, box, base, var=10, step=4, seed=0):
    rnd = random.Random(seed)
    x0, y0, x1, y1 = box
    d.rectangle(box, fill=base)
    for y in range(y0, y1, step):
        for x in range(x0, x1, step):
            if rnd.random() < 0.5:
                c = tuple(max(0, min(255, v + rnd.randint(-var, var))) for v in base)
                d.rectangle([x, y, min(x1, x + step - 1), min(y1, y + step - 1)], fill=c)


def veins(d, box, col, n, seed):
    rnd = random.Random(seed)
    x0, y0, x1, y1 = box
    for _ in range(n):
        sx, sy = rnd.randrange(x0, x1), rnd.randrange(y0, y1)
        pts = [(sx, sy)]
        for _ in range(rnd.randint(4, 8)):
            sx += rnd.randint(-16, 16)
            sy += rnd.randint(4, 16)
            pts.append((max(x0 + 2, min(x1 - 2, sx)), max(y0 + 2, min(y1 - 2, sy))))
        d.line(pts, fill=col, width=rnd.choice([1, 2]))


def gold_bar(d, box, vertical=False):
    x0, y0, x1, y1 = box
    d.rectangle(box, fill=GOLD)
    if vertical:
        d.line([(x0, y0), (x0, y1)], fill=GOLD_HI, width=2)
        d.line([(x1, y0), (x1, y1)], fill=GOLD_D, width=2)
    else:
        d.line([(x0, y0), (x1, y0)], fill=GOLD_HI, width=2)
        d.line([(x0, y1), (x1, y1)], fill=GOLD_D, width=2)


def medal(d, cx, cy, r, i):
    c = MEDAL[i]
    # 리본
    d.polygon([(cx - r * 0.7, cy + r * 0.4), (cx - r * 1.0, cy + r * 1.7), (cx - r * 0.35, cy + r * 1.35), (cx, cy + r * 0.6)], fill=(178, 40, 48))
    d.polygon([(cx + r * 0.7, cy + r * 0.4), (cx + r * 1.0, cy + r * 1.7), (cx + r * 0.35, cy + r * 1.35), (cx, cy + r * 0.6)], fill=(150, 30, 40))
    d.ellipse([cx - r, cy - r, cx + r, cy + r], fill=c, outline=tuple(v // 2 for v in c), width=2)
    d.ellipse([cx - r + 4, cy - r + 4, cx + r - 4, cy + r - 4], outline=tuple(min(255, v + 30) for v in c), width=1)
    d.text((cx, cy - 1), str(i + 1), font=font(FB, int(r * 1.15)), fill=(70, 46, 12), anchor='mm')


def laurel(d, cx, cy, rad, side, leaves=9):
    for k in range(leaves):
        a = math.radians(200 - k * 15) if side < 0 else math.radians(-20 + k * 15)
        lx, ly = cx + rad * math.cos(a), cy - rad * math.sin(a) * 0.6
        ang = a + (math.pi / 2 if side < 0 else -math.pi / 2)
        dx, dy = 9 * math.cos(ang), -9 * math.sin(ang) * 0.6
        d.polygon([(lx - dx, ly - dy), (lx + 3, ly - 4), (lx + dx, ly + dy), (lx - 3, ly + 4)], fill=GOLD, outline=GOLD_D)


def crown(d, cx, cy, s):
    pts = [(cx - 2.2 * s, cy + s), (cx - 2.2 * s, cy - 0.6 * s), (cx - 1.1 * s, cy + 0.2 * s), (cx, cy - 1.4 * s), (cx + 1.1 * s, cy + 0.2 * s),
           (cx + 2.2 * s, cy - 0.6 * s), (cx + 2.2 * s, cy + s)]
    d.polygon(pts, fill=GOLD, outline=GOLD_D)
    d.rectangle([cx - 2.2 * s, cy + 0.7 * s, cx + 2.2 * s, cy + 1.2 * s], fill=GOLD_D)
    for gx, col in ((cx - 1.1 * s, (80, 160, 255)), (cx, (230, 50, 70)), (cx + 1.1 * s, (80, 200, 120))):
        d.ellipse([gx - 0.28 * s, cy + 0.35 * s, gx + 0.28 * s, cy + 0.9 * s], fill=col, outline=(40, 30, 10))
    for tx in (cx - 2.2 * s, cx, cx + 2.2 * s):
        ty = cy - 1.4 * s if tx == cx else cy - 0.6 * s
        d.ellipse([tx - 0.25 * s, ty - 0.25 * s, tx + 0.25 * s, ty + 0.25 * s], fill=GOLD_HI, outline=GOLD_D)


ROWS = {
    '총 수익': [('Steve', '1,284,500 G'), ('Alex', '1,107,320 G'), ('하늘빛', '962,040 G'), ('Kai_07', '815,900 G'), ('모리', '640,210 G')],
    '몬스터 처치': [('Kai_07', '3,412'), ('Steve', '2,980'), ('모리', '2,451'), ('Alex', '1,977'), ('하늘빛', '1,530')],
    '보스 처치': [('하늘빛', '41'), ('Alex', '38'), ('Steve', '29'), ('모리', '17'), ('Kai_07', '12')],
}


GREY = (104, 106, 112)       # 받침 회색 대리석 (흰 대리석과 어울리는 푸른 기 도는 회색)
GREY_VEIN = (178, 180, 188)


def monument(W, H, night=False, cat='총 수익', scale=1.0, roof=True):
    im = sky(W, H, night)
    d = ImageDraw.Draw(im)
    gy = ground(d, W, H, night)
    cx = W // 2
    S = scale
    # 계단 받침: 회색 대리석 + 금띠 (사용자 11-29 10:06 — 초록 → 회색)
    def r(v):
        return int(v * S)
    pw = r(330)
    tex(d, (cx - pw, gy - r(26), cx + pw, gy), GREY, 7, 4, 1)
    veins(d, (cx - pw, gy - r(26), cx + pw, gy), GREY_VEIN, 12, 2)
    gold_bar(d, (cx - pw, gy - r(30), cx + pw, gy - r(25)))
    pw2 = r(300)
    tex(d, (cx - pw2, gy - r(56), cx + pw2, gy - r(30)), (232, 228, 220), 6, 4, 3)
    veins(d, (cx - pw2, gy - r(56), cx + pw2, gy - r(30)), (190, 186, 182), 8, 4)
    gold_bar(d, (cx - pw2, gy - r(60), cx + pw2, gy - r(55)))
    # 몸체 (흰 대리석 판)
    bw, top, bot = r(250), r(150), gy - r(60)
    body = (cx - bw, top, cx + bw, bot)
    tex(d, body, (240, 237, 232), 5, 4, 5)
    veins(d, body, (196, 192, 190), 16, 6)
    veins(d, body, (214, 206, 196), 10, 7)
    # 윤이 나는 빛줄기
    shine = Image.new('RGBA', im.size, (0, 0, 0, 0))
    sd = ImageDraw.Draw(shine)
    sd.polygon([(cx - bw + r(60), top), (cx - bw + r(110), top), (cx - bw + r(10), bot), (cx - bw - r(40), bot)], fill=(255, 255, 255, 40))
    im.paste(Image.alpha_composite(im.convert('RGBA'), shine).convert('RGB'))
    d = ImageDraw.Draw(im)
    # 양옆 기둥 (대리석 + 금 기둥머리 · 받침)
    for side in (-1, 1):
        x0 = cx + side * bw - (r(34) if side > 0 else 0)
        x0 = cx - bw - r(6) if side < 0 else cx + bw - r(28)
        col = (x0, top + r(8), x0 + r(34), bot)
        tex(d, col, (226, 222, 214), 5, 4, 8 + side)
        for k in range(1, 4):
            fx = x0 + k * r(34) // 4
            d.line([(fx, top + r(30)), (fx, bot - r(22))], fill=(196, 190, 182), width=2)
        gold_bar(d, (x0 - r(6), top - r(4), x0 + r(40), top + r(14)))
        gold_bar(d, (x0 - r(6), bot - r(16), x0 + r(40), bot))
    # 금테 (두 겹) + 모서리 장식
    d.rectangle([cx - bw + r(40), top + r(26), cx + bw - r(40), bot - r(20)], outline=GOLD, width=r(5))
    d.rectangle([cx - bw + r(52), top + r(38), cx + bw - r(52), bot - r(32)], outline=GOLD_D, width=2)
    for (ox, oy) in ((cx - bw + r(40), top + r(26)), (cx + bw - r(40), top + r(26)), (cx - bw + r(40), bot - r(20)), (cx + bw - r(40), bot - r(20))):
        d.regular_polygon((ox, oy, r(10)), 4, rotation=45, fill=GOLD_HI, outline=GOLD_D)
    if roof:
        # 지붕 (박공): 대리석 삼각 + 금 처마. 꼭대기 장식은 없음 (사용자 11-29 10:06)
        rf = [(cx - bw - r(22), top), (cx, top - r(70)), (cx + bw + r(22), top)]
        d.polygon(rf, fill=(236, 232, 226))
        veins(d, (cx - r(120), top - r(60), cx + r(120), top - r(4)), (200, 196, 190), 5, 9)
        d.line([rf[0], rf[1], rf[2]], fill=GOLD, width=r(7))
        gold_bar(d, (cx - bw - r(22), top - r(4), cx + bw + r(22), top + r(6)))
    else:
        # 지붕 없이: 회색 대리석 처마 띠 + 금띠 두 줄
        tex(d, (cx - bw - r(22), top - r(30), cx + bw + r(22), top + r(4)), GREY, 6, 4, 11)
        veins(d, (cx - bw - r(22), top - r(30), cx + bw + r(22), top + r(4)), GREY_VEIN, 8, 12)
        gold_bar(d, (cx - bw - r(22), top - r(34), cx + bw + r(22), top - r(28)))
        gold_bar(d, (cx - bw - r(22), top - r(2), cx + bw + r(22), top + r(6)))
    # 제목 리본 (붉은 벨벳)
    rw = r(170)
    ry = top + r(58)
    d.polygon([(cx - rw - r(26), ry - r(12)), (cx - rw, ry - r(12)), (cx - rw, ry + r(22)), (cx - rw - r(26), ry + r(22)), (cx - rw - r(14), ry + r(5))], fill=(128, 22, 34))
    d.polygon([(cx + rw + r(26), ry - r(12)), (cx + rw, ry - r(12)), (cx + rw, ry + r(22)), (cx + rw + r(26), ry + r(22)), (cx + rw + r(14), ry + r(5))], fill=(128, 22, 34))
    d.rectangle([cx - rw, ry - r(18), cx + rw, ry + r(16)], fill=(170, 30, 44), outline=GOLD, width=2)
    d.text((cx, ry - r(1)), '이번 주 · ' + cat, font=font(FS, r(22)), fill=GOLD_HI, anchor='mm')
    # 순위
    rows = ROWS[cat]
    fy = ry + r(52)
    for i, (n, v) in enumerate(rows):
        y = fy + i * r(36) + (r(4) if i else 0)
        if i == 0:
            g = Image.new('RGBA', im.size, (0, 0, 0, 0))
            gd = ImageDraw.Draw(g)
            gd.rounded_rectangle([cx - bw + r(66), y - r(17), cx + bw - r(66), y + r(17)], r(8), fill=(255, 214, 110, 90))
            g = g.filter(ImageFilter.GaussianBlur(r(6)))
            im = Image.alpha_composite(im.convert('RGBA'), g).convert('RGB')
            d = ImageDraw.Draw(im)
        if i < 3:
            medal(d, cx - bw + r(92), y - r(2), r(13 if i == 0 else 11), i)
        else:
            d.text((cx - bw + r(92), y), str(i + 1), font=font(FS, r(18)), fill=(150, 124, 80), anchor='mm')
        fn = font(FS, r(21 if i == 0 else 18))
        d.text((cx - bw + r(120), y), n, font=fn, fill=(70, 54, 38) if i else (110, 70, 10), anchor='lm')
        d.text((cx + bw - r(78), y), v, font=fn, fill=GOLD_D if i else (150, 96, 10), anchor='rm')
        if i < len(rows) - 1:
            d.line([(cx - bw + r(110), y + r(18)), (cx + bw - r(80), y + r(18))], fill=(222, 210, 186), width=1)
    # 아래: 종목 바뀜 표시 (작은 금 점 셋)
    for k in range(3):
        on = ['총 수익', '몬스터 처치', '보스 처치'].index(cat) == k
        x = cx - r(18) + k * r(18)
        d.ellipse([x - r(4), bot - r(46), x + r(4), bot - r(38)], fill=GOLD if on else (210, 200, 180), outline=GOLD_D)
    # 양옆 등불 (밤에는 빛)
    for side in (-1, 1):
        lx = cx + side * (bw + r(70))
        d.rectangle([lx - r(4), gy - r(110), lx + r(4), gy], fill=(60, 50, 40))
        d.rectangle([lx - r(14), gy - r(138), lx + r(14), gy - r(110)], fill=(70, 56, 40), outline=GOLD_D, width=2)
        lamp = (255, 214, 130) if night else (250, 236, 200)
        d.rectangle([lx - r(9), gy - r(133), lx + r(9), gy - r(115)], fill=lamp)
        d.polygon([(lx - r(18), gy - r(138)), (lx, gy - r(152)), (lx + r(18), gy - r(138))], fill=GOLD, outline=GOLD_D)
    if night:
        glow = Image.new('RGBA', im.size, (0, 0, 0, 0))
        gd = ImageDraw.Draw(glow)
        for side in (-1, 1):
            lx = cx + side * (bw + r(70))
            gd.ellipse([lx - r(70), gy - r(190), lx + r(70), gy - r(60)], fill=(255, 200, 110, 70))
        gd.rectangle([cx - bw, top, cx + bw, bot], fill=(255, 220, 150, 22))
        glow = glow.filter(ImageFilter.GaussianBlur(r(18)))
        im = Image.alpha_composite(im.convert('RGBA'), glow).convert('RGB')
    # 반짝임
    sp = ImageDraw.Draw(im)
    rnd = random.Random(21 + (1 if night else 0))
    for _ in range(14):
        x, y = rnd.randrange(cx - bw + r(40), cx + bw - r(40)), rnd.randrange(top + r(20), bot - r(10))
        s = rnd.choice([2, 3, 4])
        sp.line([(x - s, y), (x + s, y)], fill=GOLD_HI, width=1)
        sp.line([(x, y - s), (x, y + s)], fill=GOLD_HI, width=1)
    return im


if __name__ == '__main__':
    big = monument(980, 760, False, '총 수익', 1.25)
    SW, SH = 470, 364   # 오른쪽 작은 그림: 같은 크기로 그린 뒤 줄인다 (비율이 같게)
    night = monument(980, 760, True, '몬스터 처치', 1.25).resize((SW, SH), Image.LANCZOS)
    flat = monument(980, 760, False, '보스 처치', 1.25, roof=False).resize((SW, SH), Image.LANCZOS)
    pad = 26
    canvas = Image.new('RGB', (pad * 3 + 980 + SW, 90 + 760 + 70), (30, 26, 22))
    cd = ImageDraw.Draw(canvas)
    canvas.paste(big, (pad, 90))
    cd.rectangle([pad - 2, 88, pad + 980 + 1, 90 + 760 + 1], outline=(214, 170, 84), width=2)
    cd.text((pad + 490, 46), '나-2 대리석 기념비 · 고급형 (꼭대기 장식 없음 · 회색 받침)', font=font(FB, 32), fill=(255, 220, 130), anchor='mm')
    x2 = pad * 2 + 980
    cd.text((x2 + SW // 2, 46), '밤 · 지붕 없는 모양', font=font(FB, 26), fill=(255, 220, 130), anchor='mm')
    for k, (im2, cap) in enumerate(((night, '밤: 등불이 켜지고 판이 은은히 빛남 (10초마다 종목이 바뀜)'), (flat, '세모 지붕까지 없앤 모양 (고르실 수 있음)'))):
        y2 = 90 + k * (SH + 32)
        canvas.paste(im2, (x2, y2))
        cd.rectangle([x2 - 2, y2 - 2, x2 + SW + 1, y2 + SH + 1], outline=(214, 170, 84), width=2)
        cd.rectangle([x2, y2 + SH - 30, x2 + SW, y2 + SH], fill=(30, 26, 22))
        cd.text((x2 + SW // 2, y2 + SH - 15), cap, font=font(FB, 16), fill=(235, 225, 205), anchor='mm')
    cd.text((pad + 490, 90 + 760 + 34), '흰 대리석 판 · 회색 대리석과 금띠 계단 받침 · 금 기둥 · 장식 없는 세모 지붕 · 붉은 벨벳 리본 제목 · 1 ~ 5등 (1등은 금빛)',
            font=font(FB, 18), fill=(235, 225, 205), anchor='mm')
    canvas.save(OUT)
    print(OUT, canvas.size)
