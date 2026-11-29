#!/usr/bin/env python3
"""3.87 (M-23 · M-65): 요리사의 물약 그림 (16×16) 여섯 장과 효과 아이콘 (18×18) 세 장. 3.88 (N-16): 신속의 물약 두 장 · 신속 아이콘.

python3 tools/gen_cook_potions.py
즉시형은 작은 둥근 병, 지속형은 목이 긴 큰 병에 금빛 띠. 색: 체력 = 빨강, 마나 = 파랑, 힘 = 주황.
"""
import os
from PIL import Image

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
ITEM = os.path.join(ROOT, 'src/main/resources/assets/rtshop/textures/item')
EFF = os.path.join(ROOT, 'src/main/resources/assets/rtshop/textures/mob_effect')
os.makedirs(ITEM, exist_ok=True)
os.makedirs(EFF, exist_ok=True)

OUT = (46, 38, 52, 255)          # 병 테두리
GLASS = (206, 226, 236, 255)     # 유리
GLASS_HI = (250, 252, 255, 255)  # 반짝임
CORK = (139, 94, 52, 255)
CORK_D = (98, 64, 34, 255)
GOLD = (236, 190, 72, 255)
GOLD_D = (178, 128, 40, 255)

COLORS = {
    'health': ((214, 48, 62, 255), (156, 24, 40, 255), (246, 120, 120, 255)),
    'mana': ((58, 106, 222, 255), (30, 58, 156, 255), (130, 176, 255, 255)),
    'might': ((236, 136, 40, 255), (176, 82, 20, 255), (255, 196, 110, 255)),
    'swift': ((63, 200, 168, 255), (30, 140, 116, 255), (150, 240, 216, 255)),   # 3.88: 신속 (청록)
}

# 작은 둥근 병 (즉시형): . 빈칸, o 테두리, g 유리, c 마개, C 마개 그늘, L 물약, D 물약 그늘, H 물약 밝은 곳, w 반짝임
SMALL = [
    "................",
    "......oooo......",
    "......oCco......",
    "......oCco......",
    ".....oooooo.....",
    "......oggo......",
    "......oggo......",
    "....oooggooo....",
    "...ogLLLLLLgo...",
    "..ogLHHLLLLLgo..",
    "..oLHwLLLLLLLo..",
    "..oLHLLLLLLLDo..",
    "..oLLLLLLLLDDo..",
    "...oLLLLLLDDo...",
    "....ooLLLDDoo...",
    "......oooo......",
]
# 큰 병 (지속형): Y 금빛 띠, y 띠 그늘
BIG = [
    ".....oooooo.....",
    ".....oCCCco.....",
    ".....oCCCco.....",
    "....oooooooo....",
    ".....oYYYYo.....",
    ".....oyyyyo.....",
    "....ooggggoo....",
    "...ogLLLLLLgo...",
    "..ogLHHLLLLLgo..",
    ".ogLHwLLLLLLLgo.",
    ".oLLHLLLLLLLLDo.",
    ".oLLLLLLLLLLDDo.",
    ".oLLLLLLLLLLDDo.",
    "..oLLLLLLLLDDo..",
    "...ooLLLLLDDoo..",
    ".....oooooo.....",
]


def paint(rows, liquid, size=16):
    L, D, H = liquid
    pal = {'o': OUT, 'g': GLASS, 'c': CORK, 'C': CORK_D, 'L': L, 'D': D, 'H': H, 'w': GLASS_HI, 'Y': GOLD, 'y': GOLD_D}
    im = Image.new('RGBA', (size, size), (0, 0, 0, 0))
    for y, row in enumerate(rows):
        for x, ch in enumerate(row):
            if ch in pal:
                im.putpixel((x, y), pal[ch])
    return im


for kind, liquid in COLORS.items():
    paint(SMALL, liquid).save(os.path.join(ITEM, f'cook_potion_{kind}.png'))
    paint(BIG, liquid).save(os.path.join(ITEM, f'cook_potion_{kind}_lasting.png'))

# 효과 아이콘 (18×18)
HEART = [
    "..................",
    "..................",
    "...oooo....oooo...",
    "..oRRRRo..oRRRRo..",
    ".oRHHRRRooRRRRRRo.",
    ".oRHRRRRRRRRRRRRo.",
    ".oRRRRRRRRRRRRRRo.",
    ".oRRRRRRRRRRRRRDo.",
    "..oRRRRRRRRRRRDo..",
    "...oRRRRRRRRRDo...",
    "....oRRRRRRRDo....",
    ".....oRRRRRDo.....",
    "......oRRRDo......",
    ".......oRDo.......",
    "........oo........",
    "..................",
    "..................",
    "..................",
]
DROP = [
    "..................",
    "........oo........",
    ".......oBBo.......",
    ".......oBBo.......",
    "......oBBBBo......",
    "......oBBBBo......",
    ".....oBHBBBBo.....",
    ".....oBHBBBBo.....",
    "....oBHBBBBBBo....",
    "....oBHBBBBBBo....",
    "...oBBHBBBBBBDo...",
    "...oBBBBBBBBBDo...",
    "...oBBBBBBBBDDo...",
    "....oBBBBBBDDo....",
    ".....ooBBDDoo.....",
    ".......oooo.......",
    "..................",
    "..................",
]
FIST = [
    "..................",
    "..................",
    ".....oooooooo.....",
    "....oOOoOOoOOo....",
    "...oOHOoOOoOOoo...",
    "...oOHOoOOoOOoOo..",
    "...oOOOoOOoOOoOo..",
    "...oOOOOOOOOOOOo..",
    "..ooOOOOOOOOOOOo..",
    ".oOOoOOOOOOOOODo..",
    ".oOOOoOOOOOOODo...",
    "..oOOOOOOOOODo....",
    "...oOOOOOOODo.....",
    "....oOOOOODo......",
    ".....oOOOODo......",
    ".....oooooo.......",
    "..................",
    "..................",
]


def icon(rows, main, dark, hi):
    pal = {'o': OUT, 'R': main, 'B': main, 'O': main, 'D': dark, 'H': hi}
    im = Image.new('RGBA', (18, 18), (0, 0, 0, 0))
    for y, row in enumerate(rows):
        for x, ch in enumerate(row):
            if ch in pal:
                im.putpixel((x, y), pal[ch])
    return im


# 3.88: 신속 — 깃털
FEATHER = [
    "..................",
    "...........ooo....",
    ".........ooOOOo...",
    "........oOOHOOo...",
    ".......oOOHOOOo...",
    "......oOOHOOODo...",
    ".....oOOHOOODo....",
    "....oOOHOOODo.....",
    "....oOHOOODo......",
    "...oOHOOODo.......",
    "...oHOOODo........",
    "..oOOODDo.........",
    "..oOODoo..........",
    ".oDDoo............",
    ".oo...............",
    "o.................",
    "..................",
    "..................",
]
icon(HEART, *COLORS['health']).save(os.path.join(EFF, 'cook_mending.png'))
icon(FEATHER, *COLORS['swift']).save(os.path.join(EFF, 'cook_swiftness.png'))
icon(DROP, *COLORS['mana']).save(os.path.join(EFF, 'cook_mana_flow.png'))
icon(FIST, *COLORS['might']).save(os.path.join(EFF, 'cook_might.png'))
print('ok')
