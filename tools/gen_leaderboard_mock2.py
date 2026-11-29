# M-22 리더보드 블록 — 비석형 변형 시안 (사용자 11-29 09:51 "비석 형태에서 조금 다른 디자인으로 더 추천해줘"): python3 tools/gen_leaderboard_mock2.py <출력.png>
# 나(원래 비석) · 나-1 오벨리스크 · 나-2 대리석 기념비 · 나-3 룬석 비석. 게임 화면처럼 그린 시안일 뿐 실제 텍스처가 아니다.
import math, os, random, sys
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from PIL import Image, ImageDraw, ImageFilter
import gen_leaderboard_mock as base   # scene · pixel_tex · medal · glow · font · ROWS (모듈을 불러오면 그 시안 그림도 한 번 만들어진다)

OUT = sys.argv[1] if len(sys.argv) > 1 else 'leaderboard_options2.png'
W, H = base.W, base.H
FB, FS, font, ROWS = base.FB, base.FS, base.font, base.ROWS


def obelisk():
    random.seed(11)
    im = base.scene()
    d = ImageDraw.Draw(im)
    cx = W // 2
    # 받침 (2단)
    base.pixel_tex(d, (cx - 90, H - 112, cx + 90, H - 80), (58, 52, 64), 10)
    base.pixel_tex(d, (cx - 70, H - 136, cx + 70, H - 112), (48, 42, 56), 10)
    # 몸통: 위로 갈수록 좁아지는 흑요석
    top, bot = 70, H - 136
    for y in range(top, bot):
        t = (y - top) / (bot - top)
        hw = int(40 + 18 * t)
        d.line([(cx - hw, y), (cx + hw, y)], fill=(28, 22, 38))
    for _ in range(260):   # 흑요석 보라 반짝임
        y = random.randrange(top, bot)
        t = (y - top) / (bot - top)
        hw = int(40 + 18 * t) - 4
        x = random.randrange(cx - hw, cx + hw)
        d.rectangle([x, y, x + 3, y + 3], fill=random.choice([(60, 40, 88), (44, 30, 66), (80, 56, 120)]))
    d.polygon([(cx - 40, top), (cx, top - 46), (cx + 40, top)], fill=(236, 190, 72))   # 금빛 머리
    d.polygon([(cx, top - 46), (cx + 40, top), (cx + 8, top)], fill=(196, 146, 44))
    d.line([(cx - 40, top), (cx + 40, top)], fill=(140, 100, 30), width=3)

    def lines(g):
        g.text((cx, top + 26), '보스 처치', font=font(FS, 18), fill=(255, 214, 120, 255), anchor='mm')
        g.text((cx, top + 46), '이번 주', font=font(FS, 12), fill=(220, 180, 110, 255), anchor='mm')
        for i, (n, v) in enumerate(ROWS[:3]):
            y = top + 84 + i * 52
            g.text((cx, y), n, font=font(FS, 16), fill=(255, 230, 160, 255), anchor='mm')
            g.text((cx, y + 18), v, font=font(FS, 12), fill=(210, 170, 100, 255), anchor='mm')
    im = base.glow(im, lines, 5)
    d = ImageDraw.Draw(im)
    for i in range(3):
        base.medal(d, cx - 54 - (i * 2), top + 84 + i * 52, 9, i)
    return im


def marble():
    random.seed(12)
    im = base.scene()
    d = ImageDraw.Draw(im)
    x0, x1 = 110, W - 110
    # 계단 받침
    base.pixel_tex(d, (x0 - 30, H - 104, x1 + 30, H - 80), (196, 192, 184), 10)
    base.pixel_tex(d, (x0 - 14, H - 126, x1 + 14, H - 104), (214, 210, 202), 10)
    # 대리석 판
    y0, y1 = 104, H - 126
    base.pixel_tex(d, (x0, y0, x1, y1), (236, 232, 226), 8, 6)
    for _ in range(9):   # 대리석 결
        sx, sy = random.randrange(x0, x1), random.randrange(y0, y1)
        pts = [(sx, sy)]
        for _ in range(6):
            sx += random.randint(-14, 14)
            sy += random.randint(6, 18)
            pts.append((max(x0, min(x1, sx)), max(y0, min(y1, sy))))
        d.line(pts, fill=(196, 190, 184), width=2)
    d.rectangle([x0, y0, x1, y1], outline=(200, 160, 60), width=5)
    d.rectangle([x0 + 9, y0 + 9, x1 - 9, y1 - 9], outline=(222, 186, 92), width=2)
    # 위의 월계관 + 왕관 장식
    cx = W // 2
    for k in range(7):
        a = math.radians(200 + k * 20)
        for side in (-1, 1):
            lx = cx + side * (34 + 26 * math.cos(a)) if side > 0 else cx - (34 + 26 * math.cos(a))
            ly = y0 - 8 + 26 * math.sin(a) * -0.5
            d.ellipse([lx - 7, ly - 4, lx + 7, ly + 4], fill=(96, 150, 64), outline=(60, 100, 40))
    d.polygon([(cx - 20, y0 - 4), (cx - 20, y0 - 20), (cx - 10, y0 - 10), (cx, y0 - 28), (cx + 10, y0 - 10), (cx + 20, y0 - 20), (cx + 20, y0 - 4)],
              fill=(255, 205, 64), outline=(150, 110, 30))
    ft, fr = font(FS, 20), font(FB, 17)
    d.text((cx, y0 + 30), '이번 주 · 총 수익', font=ft, fill=(120, 90, 40), anchor='mm')
    d.line([(x0 + 40, y0 + 48), (x1 - 40, y0 + 48)], fill=(210, 176, 96), width=2)
    for i, (n, v) in enumerate(ROWS):
        y = y0 + 72 + i * 30
        if i < 3:
            base.medal(d, x0 + 34, y, 11, i)
        else:
            d.text((x0 + 34, y), str(i + 1), font=fr, fill=(140, 120, 90), anchor='mm')
        d.text((x0 + 56, y), n, font=fr, fill=(70, 60, 50), anchor='lm')
        d.text((x1 - 22, y), v + ' G', font=fr, fill=(150, 112, 40), anchor='rm')
    return im


def runestone():
    random.seed(13)
    im = base.scene()
    d = ImageDraw.Draw(im)
    x0, x1 = 140, W - 140
    y0, y1 = 96, H - 92
    cx = W // 2
    base.pixel_tex(d, (x0 - 24, y1 - 14, x1 + 24, H - 80), (94, 96, 88), 12)   # 받침
    # 둥근 머리의 돌판
    d.rectangle([x0, y0 + 40, x1, y1 - 14], fill=(112, 116, 108))
    d.pieslice([x0, y0, x1, y0 + 80], 180, 360, fill=(112, 116, 108))
    for _ in range(420):
        x, y = random.randrange(x0, x1), random.randrange(y0 + 20, y1 - 14)
        if y < y0 + 40 and (x - cx) ** 2 / ((x1 - x0) / 2) ** 2 + (y - y0 - 40) ** 2 / 40 ** 2 > 1:
            continue
        c = random.choice([(98, 102, 94), (126, 130, 120), (88, 92, 84)])
        d.rectangle([x, y, x + 3, y + 3], fill=c)
    for _ in range(26):   # 이끼
        x, y = random.randrange(x0, x1), random.randrange(y1 - 60, y1 - 14)
        d.rectangle([x, y, x + 5, y + 4], fill=random.choice([(78, 120, 56), (92, 138, 64)]))

    def runes(g):
        col = (110, 230, 255, 255)
        # 가장자리 룬 띠
        for k in range(14):
            y = y0 + 52 + k * 17
            if y > y1 - 30:
                break
            for x in (x0 + 12, x1 - 12):
                g.line([(x - 4, y - 5), (x + 4, y + 5)], fill=col, width=2)
                g.line([(x - 4, y + 5), (x, y)], fill=col, width=2)
        g.arc([x0 + 10, y0 + 8, x1 - 10, y0 + 76], 190, 350, fill=col, width=2)
        g.text((cx, y0 + 48), '몬스터 처치', font=font(FS, 19), fill=(170, 240, 255, 255), anchor='mm')
        g.text((cx, y0 + 68), '— 이번 주 —', font=font(FS, 12), fill=(140, 210, 240, 255), anchor='mm')
        for i, (n, v) in enumerate(ROWS[:3]):
            y = y0 + 104 + i * 44
            g.text((cx + 10, y), n, font=font(FS, 17), fill=(255, 228, 150, 255), anchor='mm')
            g.text((cx + 10, y + 18), v, font=font(FS, 12), fill=(150, 220, 240, 255), anchor='mm')
        for i, (n, v) in enumerate(ROWS[3:5]):
            g.text((cx, y0 + 236 + i * 20), f'{i + 4}. {n} {v}', font=font(FS, 12), fill=(150, 210, 230, 255), anchor='mm')
    im = base.glow(im, runes, 6)
    d = ImageDraw.Draw(im)
    for i in range(3):
        base.medal(d, cx - 52, y0 + 104 + i * 44, 10, i)
    return im


panels = [('나  비석형 (원래)', '검은 돌 비석 2 × 3칸, 금빛 글씨 1 ~ 3등', base.option_b()),
          ('나-1  오벨리스크', '흑요석 탑 1 × 3칸, 금빛 꼭대기, 1 ~ 3등', obelisk()),
          ('나-2  대리석 기념비  ★추천', '흰 대리석 2 × 2칸, 금테 · 월계관, 1 ~ 5등', marble()),
          ('나-3  룬석 비석', '이끼 낀 고대 돌 2 × 3칸, 하늘색 룬 빛, 1 ~ 5등', runestone())]
pad = 24
canvas = Image.new('RGB', (pad + len(panels) * (W + pad), H + 170), (30, 26, 22))
cd = ImageDraw.Draw(canvas)
for i, (title, sub, p) in enumerate(panels):
    x = pad + i * (W + pad)
    canvas.paste(p, (x, 70))
    cd.rectangle([x - 2, 68, x + W + 1, 70 + H + 1], outline=(200, 160, 80), width=2)
    cd.text((x + W // 2, 36), title, font=font(FB, 28), fill=(255, 220, 130), anchor='mm')
    cd.text((x + W // 2, 70 + H + 30), sub, font=font(FB, 18), fill=(235, 225, 205), anchor='mm')
cd.text((canvas.width // 2, H + 150), '모두 10초마다 종목이 바뀝니다 (몬스터 처치 · 보스 처치 · 총 수익 …) · 운영자가 종목을 하나로 고정할 수도 있습니다',
        font=font(FB, 16), fill=(190, 180, 160), anchor='mm')
canvas.save(OUT)
print(OUT, canvas.size)
