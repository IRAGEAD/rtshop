#!/usr/bin/env python3
"""3.88 (N-17): 부활 회복약 그림 (16×16) 과 부활 후유증 효과 아이콘 (18×18).

python3 tools/gen_revival_art.py
회복약: 목이 긴 병에 연한 금빛 물약, 병 위로 작은 반짝임 둘. 후유증: 금이 간 잿빛 보라 하트.
"""
import os
from PIL import Image

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
ITEM = os.path.join(ROOT, 'src/main/resources/assets/rtshop/textures/item')
EFF = os.path.join(ROOT, 'src/main/resources/assets/rtshop/textures/mob_effect')

OUT = (46, 38, 52, 255)
GLASS = (206, 226, 236, 255)
GLASS_HI = (250, 252, 255, 255)
CORK = (139, 94, 52, 255)
CORK_D = (98, 64, 34, 255)
L = (255, 226, 132, 255)     # 연한 금빛 물약
D = (214, 160, 64, 255)
H = (255, 248, 210, 255)
S = (255, 255, 236, 255)     # 반짝임
S2 = (255, 214, 120, 255)

BOTTLE = [
    "..s..........s..",
    ".sSs..oooo..sSs.",
    "..s...oCco...s..",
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

HEART = [
    "..................",
    "..................",
    "...oooo....oooo...",
    "..oPPPPo..oPPPPo..",
    ".oPHHPPPooPPkPPPo.",
    ".oPHPPPPPPPkPPPPo.",
    ".oPPPPPPPPkkPPPPo.",
    ".oPPPPPPPkPPPPPDo.",
    "..oPPPPPPkkPPPDo..",
    "...oPPPPPPkPPDo...",
    "....oPPPPkPPDo....",
    ".....oPPPkPDo.....",
    "......oPPkDo......",
    ".......oPDo.......",
    "........oo........",
    "..................",
    "..................",
    "..................",
]


def paint(rows, pal, w, h):
    im = Image.new('RGBA', (w, h), (0, 0, 0, 0))
    for y, row in enumerate(rows):
        for x, ch in enumerate(row):
            if ch in pal:
                im.putpixel((x, y), pal[ch])
    return im


paint(BOTTLE, {'o': OUT, 'g': GLASS, 'c': CORK, 'C': CORK_D, 'L': L, 'D': D, 'H': H, 'w': GLASS_HI, 's': S2, 'S': S}, 16, 16) \
    .save(os.path.join(ITEM, 'revival_remedy.png'))
paint(HEART, {'o': OUT, 'P': (124, 100, 138, 255), 'D': (82, 64, 96, 255), 'H': (176, 156, 190, 255), 'k': (34, 26, 40, 255)}, 18, 18) \
    .save(os.path.join(EFF, 'revival_sickness.png'))
print('ok')
