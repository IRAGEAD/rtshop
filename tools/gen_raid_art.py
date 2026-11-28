# 레이드 입장 화면의 보스가 없는 그림 (소환 제단과 눈): python3 tools/gen_raid_art.py
#   → src/main/resources/assets/rtshop/textures/gui/raid_altar.png (512 × 448, raid_lord.png 와 같은 크기 · 같은 결)
#   3.86 (사용자 11-29 M-31 "가이드북의 레이드 안내에서 이그니스 사진을 다른 예시로 변경(스토리 관련 없는 예시 사진)").
import math, os, random
from PIL import Image, ImageDraw, ImageFilter

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..')
OUT = os.path.join(ROOT, 'src', 'main', 'resources', 'assets', 'rtshop', 'textures', 'gui', 'raid_altar.png')
W, H = 512, 448
S = 2                      # 두 배로 그려 줄인다 (선이 매끈하게)
random.seed(386)


def sc(*v):
    return [x * S for x in v]


def radial(size, center, r0, r1, c0, c1):
    """center 에서 r0 까지 c0, r1 에서 c1 로 바뀌는 둥근 빛."""
    w, h = size
    im = Image.new('RGBA', size)
    px = im.load()
    cx, cy = center
    for y in range(h):
        for x in range(w):
            d = math.hypot(x - cx, (y - cy) * 1.1)
            t = 0 if d <= r0 else 1 if d >= r1 else (d - r0) / (r1 - r0)
            px[x, y] = tuple(int(c0[i] + (c1[i] - c0[i]) * t) for i in range(4))
    return im


def glow_layer(draw_fn, size, blur):
    layer = Image.new('RGBA', size, (0, 0, 0, 0))
    draw_fn(ImageDraw.Draw(layer))
    return Image.alpha_composite(layer.filter(ImageFilter.GaussianBlur(blur)), layer)


big = (W * S, H * S)
base = radial((W, H), (W / 2, H * 0.40), 30, 330, (92, 34, 18, 255), (14, 5, 6, 255)).resize(big, Image.BICUBIC)
img = base

GOLD = (255, 196, 92, 255)
GOLD_HI = (255, 236, 170, 255)
EMBER = (255, 120, 40, 255)
STONE = (38, 22, 22, 255)
STONE_HI = (70, 40, 34, 255)

# 빛줄기: 눈에서 퍼지는 부채꼴
cx, cy = W / 2, H * 0.33
rays = Image.new('RGBA', big, (0, 0, 0, 0))
rd = ImageDraw.Draw(rays)
for k in range(18):
    a = -math.pi / 2 + (k - 8.5) * 0.17
    l = 380
    p1 = (cx + math.cos(a - 0.035) * l, cy + math.sin(a - 0.035) * l)
    p2 = (cx + math.cos(a + 0.035) * l, cy + math.sin(a + 0.035) * l)
    rd.polygon([tuple(sc(cx, cy)), tuple(sc(*p1)), tuple(sc(*p2))], fill=(255, 170, 80, 26 if k % 2 else 40))
img = Image.alpha_composite(img, rays.filter(ImageFilter.GaussianBlur(6 * S)))


# 뒤의 큰 고리 (룬 고리)
def ring(d):
    r = 150
    d.ellipse(sc(cx - r, cy - r, cx + r, cy + r), outline=GOLD, width=3 * S)
    r2 = 132
    d.ellipse(sc(cx - r2, cy - r2, cx + r2, cy + r2), outline=(255, 170, 80, 180), width=1 * S)
    for k in range(36):
        a = k * math.pi * 2 / 36
        r_in, r_out = (134, 148) if k % 3 else (126, 148)
        d.line(sc(cx + math.cos(a) * r_in, cy + math.sin(a) * r_in, cx + math.cos(a) * r_out, cy + math.sin(a) * r_out),
               fill=(255, 190, 100, 210), width=2 * S)


img = Image.alpha_composite(img, glow_layer(ring, big, 5 * S))

# 제단: 세 단의 돌 받침 + 가운데 기둥
alt = Image.new('RGBA', big, (0, 0, 0, 0))
ad = ImageDraw.Draw(alt)
steps = [(150, 362, 362, 448), (178, 330, 334, 362), (206, 300, 306, 330)]
for x0, y0, x1, y1 in steps:
    ad.rectangle(sc(x0, y0, x1, y1), fill=STONE, outline=(20, 10, 10, 255), width=2 * S)
    ad.line(sc(x0 + 2, y0 + 1, x1 - 2, y0 + 1), fill=STONE_HI, width=2 * S)
ad.polygon([tuple(sc(222, 300)), tuple(sc(232, 232)), tuple(sc(280, 232)), tuple(sc(290, 300))], fill=STONE, outline=(20, 10, 10, 255))
ad.rectangle(sc(218, 222, 294, 234), fill=STONE_HI, outline=(20, 10, 10, 255), width=2 * S)
img = Image.alpha_composite(img, alt)


# 제단의 빛나는 룬 줄
def runes(d):
    for x0, y0, x1, y1 in steps:
        d.line(sc(x0 + 6, y0 + 5, x1 - 6, y0 + 5), fill=(255, 150, 60, 200), width=1 * S)
    for k in range(5):
        x = 234 + k * 11
        d.line(sc(x, 246, x, 252 + (k % 2) * 8), fill=GOLD, width=2 * S)
        d.line(sc(x - 3, 262, x + 3, 268), fill=GOLD, width=2 * S)
    d.line(sc(226, 300, 286, 300), fill=GOLD_HI, width=2 * S)


img = Image.alpha_composite(img, glow_layer(runes, big, 4 * S))


# 떠 있는 눈 (소환의 눈)
def eye(d):
    ex, ey, ew, eh = cx, cy, 70, 30
    pts_top = [(ex - ew + 2 * ew * t / 40, ey - eh * math.sin(math.pi * t / 40)) for t in range(41)]
    pts_bot = [(ex + ew - 2 * ew * t / 40, ey + eh * math.sin(math.pi * t / 40)) for t in range(41)]
    d.polygon([tuple(sc(*p)) for p in pts_top + pts_bot], fill=(40, 12, 8, 255), outline=GOLD_HI)
    d.line([tuple(sc(*p)) for p in pts_top], fill=GOLD_HI, width=3 * S)
    d.line([tuple(sc(*p)) for p in pts_bot], fill=GOLD_HI, width=3 * S)
    d.ellipse(sc(ex - 24, ey - 24, ex + 24, ey + 24), fill=(255, 120, 30, 255))
    d.ellipse(sc(ex - 15, ey - 15, ex + 15, ey + 15), fill=(255, 214, 120, 255))
    d.ellipse(sc(ex - 5, ey - 13, ex + 5, ey + 13), fill=(30, 8, 4, 255))
    for k in range(8):   # 눈 둘레의 작은 날개
        a = math.pi + k * math.pi / 7
        d.line(sc(ex + math.cos(a) * 84, ey + math.sin(a) * 40, ex + math.cos(a) * 104, ey + math.sin(a) * 52), fill=GOLD, width=2 * S)
        a2 = k * math.pi / 7
        d.line(sc(ex + math.cos(a2) * 84, ey + math.sin(a2) * 40, ex + math.cos(a2) * 98, ey + math.sin(a2) * 48), fill=GOLD, width=2 * S)


img = Image.alpha_composite(img, glow_layer(eye, big, 8 * S))

# 아래의 불길
fire = Image.new('RGBA', big, (0, 0, 0, 0))
fd = ImageDraw.Draw(fire)
for layer, (col, hmax) in enumerate([((200, 60, 20, 230), 120), ((255, 130, 30, 230), 90), ((255, 220, 120, 240), 52)]):
    x = -20
    while x < W + 20:
        w = random.randint(18, 34)
        h = random.randint(int(hmax * 0.45), hmax)
        tip = x + w / 2 + random.randint(-6, 6)
        fd.polygon([tuple(sc(x, H)), tuple(sc(tip, H - h)), tuple(sc(x + w, H))], fill=col)
        x += w * 0.7
img = Image.alpha_composite(img, fire.filter(ImageFilter.GaussianBlur(1.5 * S)))

# 불티
emb = Image.new('RGBA', big, (0, 0, 0, 0))
ed = ImageDraw.Draw(emb)
for _ in range(140):
    x, y = random.uniform(10, W - 10), random.uniform(20, H - 30)
    r = random.choice([1, 1, 1.5, 2, 2.5])
    a = random.randint(110, 255)
    ed.ellipse(sc(x - r, y - r, x + r, y + r), fill=(255, random.randint(150, 220), 90, a))
img = Image.alpha_composite(img, glow_layer(lambda d: d.bitmap((0, 0), emb.split()[3], fill=None), big, 1) if False else Image.alpha_composite(emb.filter(ImageFilter.GaussianBlur(1.2 * S)), emb))

img = img.resize((W, H), Image.LANCZOS)

# 가장자리를 부드럽게 (raid_lord 처럼 둥근 액자 안으로 스며든다)
mask = Image.new('L', (W, H), 0)
md = ImageDraw.Draw(mask)
md.rounded_rectangle((14, 10, W - 14, H + 40), radius=60, fill=255)
mask = mask.filter(ImageFilter.GaussianBlur(14))
img.putalpha(Image.composite(img.split()[3], Image.new('L', (W, H), 0), mask))
os.makedirs(os.path.dirname(OUT), exist_ok=True)
img.save(OUT, optimize=True)
print(OUT, os.path.getsize(OUT) // 1024, 'KB')
