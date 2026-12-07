"""3.96.0 새 표 두 장 (16x16):
- merchant_call_ticket: 이동 상인 호출권 — 귀환권(return_ticket)의 두루마리 모양을 호박빛으로, 그림은 돈주머니.
- gacha_ticket_grand: 종합 뽑기권 — 뽑기권(gacha_ticket_high)의 표 모양을 백금빛으로, 그림은 세 빛깔(무기 빨강 · 펫 초록 · 장신구 보라)의 보석.
"""
import os
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
TEX = os.path.join(HERE, '..', 'src', 'main', 'resources', 'assets', 'rtshop', 'textures', 'item')


def recolor(im, mapping):
    out = im.copy()
    for y in range(out.height):
        for x in range(out.width):
            p = out.getpixel((x, y))
            if p[3] and p in mapping:
                out.putpixel((x, y), mapping[p])
    return out


# --- 이동 상인 호출권
ret = Image.open(os.path.join(TEX, 'return_ticket.png')).convert('RGBA')
FRAME, PAPER, EMB_D, EMB_L, BOT, BOT_S = (120, 92, 54, 255), (226, 214, 180, 255), (70, 110, 96, 255), (52, 150, 128, 255), (98, 70, 32, 255), (204, 192, 158, 255)
PAPER2 = (238, 210, 156, 255)
im = recolor(ret, {PAPER: PAPER2, BOT_S: (214, 182, 124, 255), EMB_L: (196, 120, 40, 255), EMB_D: (150, 90, 30, 255), FRAME: (126, 84, 40, 255)})
# 집 그림 지우기 (가운데 위)
for y in range(3, 8):
    for x in range(4, 11):
        if im.getpixel((x, y))[3]:
            im.putpixel((x, y), PAPER2)
BAG, TIE, COIN, SH = (150, 95, 45, 255), (90, 55, 25, 255), (250, 205, 70, 255), (118, 72, 32, 255)
bag = ["..T..",
       ".BBB.",
       "BBCBB",
       "BCCCS",
       ".BSS."]
for dy, row in enumerate(bag):
    for dx, ch in enumerate(row):
        col = {'T': TIE, 'B': BAG, 'C': COIN, 'S': SH}.get(ch)
        if col:
            im.putpixel((5 + dx, 3 + dy), col)
im.save(os.path.join(TEX, 'merchant_call_ticket.png'))
print('wrote merchant_call_ticket')

# --- 종합 뽑기권
hi = Image.open(os.path.join(TEX, 'gacha_ticket_high.png')).convert('RGBA')
A, B, C, D = (50, 30, 15, 255), (240, 200, 70, 255), (205, 45, 45, 255), (190, 145, 30, 255)
PL = (222, 232, 244, 255)
im = recolor(hi, {A: (38, 46, 70, 255), B: PL, D: (140, 168, 205, 255), C: PL})
R, G, P, W = (215, 55, 55, 255), (50, 170, 80, 255), (140, 80, 230, 255), (235, 180, 40, 255)
gem = ["..W..",
       ".RGP.",
       "RRGPP",
       ".RGP.",
       "..W.."]
for dy, row in enumerate(gem):
    for dx, ch in enumerate(row):
        col = {'R': R, 'G': G, 'P': P, 'W': W}.get(ch)
        if col:
            im.putpixel((3 + dx, 5 + dy), col)
im.save(os.path.join(TEX, 'gacha_ticket_grand.png'))
print('wrote gacha_ticket_grand')
