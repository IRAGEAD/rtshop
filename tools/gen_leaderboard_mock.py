# M-22 리더보드 블록 — 모양 고르기용 그림 (사용자에게 보여 주는 시안): python3 tools/gen_leaderboard_mock.py <출력.png>
# 가 게시판형 · 나 비석형 · 다 홀로그램형. 게임 화면처럼 보이게 그린 시안일 뿐 실제 텍스처가 아니다.
import random, sys
from PIL import Image, ImageDraw, ImageFilter, ImageFont

OUT = sys.argv[1] if len(sys.argv) > 1 else 'leaderboard_options.png'
FB = '/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc'
FS = '/usr/share/fonts/opentype/noto/NotoSerifCJK-Bold.ttc'
def font(path, size): return ImageFont.truetype(path, size, index=1)

W, H = 520, 440
random.seed(7)
ROWS = [('Steve', '1,284'), ('Alex', '1,107'), ('하늘빛', '962'), ('Kai_07', '815'), ('모리', '640')]
MEDAL = [(255, 205, 64), (205, 214, 222), (214, 140, 82)]

def scene():
    im = Image.new('RGB', (W, H))
    d = ImageDraw.Draw(im)
    for y in range(H):   # 하늘
        t = y / H
        d.line([(0, y), (W, y)], fill=(int(120 + 60 * t), int(170 + 40 * t), int(235 - 10 * t)))
    # 땅: 잔디 블록 줄
    s = 40
    for x in range(0, W, s):
        for y in range(H - 2 * s, H, s):
            top = y == H - 2 * s
            base = (96, 160, 60) if top else (122, 88, 56)
            d.rectangle([x, y, x + s - 1, y + s - 1], fill=base)
            for _ in range(28):
                px, py = x + random.randrange(0, s, 4), y + random.randrange(0, s, 4)
                c = tuple(max(0, min(255, v + random.randint(-22, 22))) for v in base)
                d.rectangle([px, py, px + 3, py + 3], fill=c)
            if top:
                d.rectangle([x, y + s - 10, x + s - 1, y + s - 1], fill=(122, 88, 56))
    return im

def pixel_tex(d, box, base, var=18, step=4):
    x0, y0, x1, y1 = box
    d.rectangle(box, fill=base)
    for y in range(y0, y1, step):
        for x in range(x0, x1, step):
            if random.random() < 0.55:
                c = tuple(max(0, min(255, v + random.randint(-var, var))) for v in base)
                d.rectangle([x, y, min(x1, x + step - 1), min(y1, y + step - 1)], fill=c)

def medal(d, cx, cy, r, i):
    c = MEDAL[i]
    d.ellipse([cx - r, cy - r, cx + r, cy + r], fill=c, outline=tuple(v // 2 for v in c), width=2)
    f = font(FB, int(r * 1.3))
    d.text((cx, cy - 1), str(i + 1), font=f, fill=(60, 40, 10), anchor='mm')

def option_a():
    im = scene()
    d = ImageDraw.Draw(im)
    # 뒤의 돌벽돌
    pixel_tex(d, (20, 20, W - 20, H - 80), (128, 128, 128), 14)
    for y in range(20, H - 80, 40):
        d.line([(20, y), (W - 20, y)], fill=(92, 92, 92), width=2)
        off = 0 if (y // 40) % 2 else 40
        for x in range(20 + off, W - 20, 80):
            d.line([(x, y), (x, y + 40)], fill=(92, 92, 92), width=2)
    # 나무 판 (3 × 2 블록)
    bx0, by0, bx1, by1 = 70, 50, W - 70, 330
    pixel_tex(d, (bx0, by0, bx1, by1), (150, 104, 58), 16)
    for y in range(by0, by1, 28):
        d.line([(bx0, y), (bx1, y)], fill=(112, 74, 38), width=2)
    d.rectangle([bx0, by0, bx1, by1], outline=(84, 52, 24), width=6)
    # 양피지
    px0, py0, px1, py1 = bx0 + 26, by0 + 22, bx1 - 26, by1 - 22
    d.rectangle([px0 + 4, py0 + 4, px1 + 4, py1 + 4], fill=(70, 46, 22))
    pixel_tex(d, (px0, py0, px1, py1), (240, 226, 188), 8, 6)
    d.ellipse([px0 + (px1 - px0) // 2 - 7, py0 - 6, px0 + (px1 - px0) // 2 + 7, py0 + 8], fill=(178, 40, 34))
    ft, fr = font(FS, 22), font(FB, 19)
    d.text(((px0 + px1) // 2, py0 + 26), '이번 주 · 몬스터 처치', font=ft, fill=(84, 52, 24), anchor='mm')
    d.line([(px0 + 30, py0 + 44), (px1 - 30, py0 + 44)], fill=(150, 120, 80), width=2)
    for i, (n, v) in enumerate(ROWS):
        y = py0 + 68 + i * 34
        if i < 3: medal(d, px0 + 30, y, 12, i)
        else: d.text((px0 + 30, y), str(i + 1), font=fr, fill=(110, 84, 50), anchor='mm')
        d.text((px0 + 54, y), n, font=fr, fill=(60, 40, 20), anchor='lm')
        d.text((px1 - 24, y), v, font=fr, fill=(60, 40, 20), anchor='rm')
    return im

def glow(im, box_draw, radius=10):
    layer = Image.new('RGBA', im.size, (0, 0, 0, 0))
    box_draw(ImageDraw.Draw(layer))
    blur = layer.filter(ImageFilter.GaussianBlur(radius))
    out = im.convert('RGBA')
    out.alpha_composite(blur)
    out.alpha_composite(layer)
    return out.convert('RGB')

def option_b():
    im = scene()
    d = ImageDraw.Draw(im)
    # 비석: 검은 돌 2 × 3 블록
    sx0, sy0, sx1, sy1 = 150, 70, W - 150, H - 80
    pixel_tex(d, (sx0 - 20, sy1 - 30, sx1 + 20, sy1), (70, 66, 74), 10)          # 받침
    pixel_tex(d, (sx0, sy0 + 40, sx1, sy1 - 30), (40, 36, 46), 10)
    d.polygon([(sx0, sy0 + 40), ((sx0 + sx1) // 2, sy0), (sx1, sy0 + 40)], fill=(46, 42, 52))
    d.rectangle([sx0, sy0 + 40, sx1, sy1 - 30], outline=(24, 20, 28), width=4)
    def lines(g):
        f1, f2 = font(FS, 22), font(FS, 20)
        g.text(((sx0 + sx1) // 2, sy0 + 70), '보스 처치', font=f1, fill=(255, 214, 120, 255), anchor='mm')
        g.text(((sx0 + sx1) // 2, sy0 + 96), '— 이번 주 —', font=font(FS, 15), fill=(230, 190, 110, 255), anchor='mm')
        for i, (n, v) in enumerate(ROWS[:3]):
            y = sy0 + 140 + i * 50
            g.text(((sx0 + sx1) // 2, y), n, font=f2, fill=(255, 226, 150, 255), anchor='mm')
            g.text(((sx0 + sx1) // 2, y + 22), v, font=font(FS, 14), fill=(220, 180, 110, 255), anchor='mm')
        # 왕관
        cx, cy = (sx0 + sx1) // 2, sy0 + 38
        g.polygon([(cx - 18, cy + 8), (cx - 18, cy - 6), (cx - 9, cy + 2), (cx, cy - 12), (cx + 9, cy + 2), (cx + 18, cy - 6), (cx + 18, cy + 8)],
                  fill=(255, 205, 64, 255))
    return glow(im, lines, 6)

def option_c():
    im = scene()
    d = ImageDraw.Draw(im)
    # 받침대 (금장 1블록)
    cx = W // 2
    pixel_tex(d, (cx - 44, H - 160, cx + 44, H - 80), (200, 160, 70), 16)
    d.rectangle([cx - 44, H - 160, cx + 44, H - 80], outline=(120, 90, 30), width=4)
    d.rectangle([cx - 52, H - 168, cx + 52, H - 156], fill=(230, 196, 96), outline=(120, 90, 30), width=2)
    def gem(g):
        g.polygon([(cx, H - 214), (cx + 16, H - 194), (cx, H - 172), (cx - 16, H - 194)], fill=(120, 220, 255, 255))
    im = glow(im, gem, 12)
    d = ImageDraw.Draw(im, 'RGBA')
    f1, f2 = font(FB, 20), font(FB, 18)
    lines = [('★ 이번 주 · 총 수익 ★', (255, 220, 110))] + [(f'{i + 1}. {n}  {v} G', (255, 255, 255) if i else (255, 236, 160)) for i, (n, v) in enumerate(ROWS)]
    y = 40
    for t, c in lines:
        f = f1 if t.startswith('★') else f2
        w = d.textlength(t, font=f)
        d.rectangle([cx - w / 2 - 6, y - 14, cx + w / 2 + 6, y + 14], fill=(0, 0, 0, 96))
        d.text((cx + 2, y + 2), t, font=f, fill=(40, 40, 40), anchor='mm')
        d.text((cx, y), t, font=f, fill=c, anchor='mm')
        y += 32
    return im

panels = [('가  게시판형', '벽에 거는 나무 판 (3 × 2칸), 양피지에 순위 5등까지', option_a()),
          ('나  비석형', '검은 돌 비석 (2 × 3칸), 금빛 글씨로 1 ~ 3등', option_b()),
          ('다  홀로그램형', '금장 받침대 1칸, 위에 떠 있는 글씨로 5등까지', option_c())]
pad = 24
canvas = Image.new('RGB', (pad + len(panels) * (W + pad), H + 170), (30, 26, 22))
cd = ImageDraw.Draw(canvas)
for i, (title, sub, p) in enumerate(panels):
    x = pad + i * (W + pad)
    canvas.paste(p, (x, 70))
    cd.rectangle([x - 2, 68, x + W + 1, 70 + H + 1], outline=(200, 160, 80), width=2)
    cd.text((x + W // 2, 36), title, font=font(FB, 30), fill=(255, 220, 130), anchor='mm')
    cd.text((x + W // 2, 70 + H + 30), sub, font=font(FB, 18), fill=(235, 225, 205), anchor='mm')
cd.text((canvas.width // 2, H + 150), '셋 다 10초마다 종목이 바뀝니다 (몬스터 처치 · 보스 처치 · 총 수익 …) · 운영자가 종목을 하나로 고정할 수도 있습니다',
        font=font(FB, 16), fill=(190, 180, 160), anchor='mm')
canvas.save(OUT)
print(OUT, canvas.size)
