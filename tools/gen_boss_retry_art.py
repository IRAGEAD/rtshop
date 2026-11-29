#!/usr/bin/env python3
"""보스 재도전권 아이콘 (3.90): 성 이동권의 표 모양에 검붉은 테 · 뿔 달린 해골 문장 · 불씨빛 밑줄.
python3 tools/gen_boss_retry_art.py  →  textures/item/boss_retry_ticket.png"""
import os
from PIL import Image

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
D = os.path.join(ROOT, 'src/main/resources/assets/rtshop/textures/item')
src = Image.open(os.path.join(D, 'castle_pass.png')).convert('RGBA')
out = Image.new('RGBA', src.size, (0, 0, 0, 0))
PAPER, PAPER_D = (236, 224, 204, 255), (214, 198, 172, 255)
EDGE, EDGE_D = (96, 28, 32, 255), (58, 16, 22, 255)
for y in range(16):
    for x in range(16):
        r, g, b, a = src.getpixel((x, y))
        if a == 0:
            continue
        lum = (r + g + b) / 3
        if r > 200 and g > 190:                    # 종이
            out.putpixel((x, y), PAPER if lum > 215 else PAPER_D)
        elif r > 150 and g < 90:                   # 성 문장 자리 → 종이로 비움
            out.putpixel((x, y), PAPER)
        elif r > 150 and g > 110 and b < 110:      # 금 밑줄 → 불씨빛
            out.putpixel((x, y), (232, 104, 34, 255) if lum > 140 else (176, 64, 22, 255))
        else:                                      # 갈색 테
            out.putpixel((x, y), EDGE if lum > 80 else EDGE_D)
for y in range(2, 10):          # 문장 자리(성 그림이 있던 곳)는 모두 종이로
    for x in range(3, 13):
        if out.getpixel((x, y))[3]:
            out.putpixel((x, y), PAPER)
SKULL = ["X......X",
         "XX.XX.XX",
         ".XXXXXX.",
         ".XeXXeX.",
         ".XXXXXX.",
         "..X..X.."]
INK, EMBER = (44, 34, 44, 255), (255, 140, 40, 255)
for j, row in enumerate(SKULL):
    for i, ch in enumerate(row):
        if ch != '.':
            out.putpixel((4 + i, 3 + j), EMBER if ch == 'e' else INK)
out.save(os.path.join(D, 'boss_retry_ticket.png'))
print('boss_retry_ticket.png')
