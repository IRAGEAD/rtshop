#!/usr/bin/env python3
"""12-09 07:40 「추가된 모든 화살의 모습을 보여줘」 — 효과 화살 열여섯 + 최초의 불꽃: 가방 그림 · 날아가는 모습 · 여는 장 · 값 · 효과 한 장.
python3 tools/gen_arrow_sheet.py [화면 시험 사진 폴더]  →  docs/design/arrows_1209.png
  (사진 폴더에 400_effect_arrows.png · 400_arrow_wheel.png 가 있으면 아래에 게임 안 모습을 붙임 — ci-screenshots 가지)
그림은 실제 게임 파일 그대로 (textures/item/<종류>_arrow.png 16×16 · textures/entity/arrow/<종류>.png 옆면 16×5) 를 8배로 키움.
"""
import json
import os
import sys

from PIL import Image, ImageDraw, ImageFont

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
RES = os.path.join(ROOT, 'src/main/resources')
ITEM = os.path.join(RES, 'assets/rtshop/textures/item')
ENT = os.path.join(RES, 'assets/rtshop/textures/entity/arrow')
OUT = os.path.join(ROOT, 'docs/design/arrows_1209.png')
SHOTS = sys.argv[1] if len(sys.argv) > 1 else None

SANS = '/usr/share/fonts/opentype/noto/NotoSansCJK-%s.ttc'
_f = {}


def F(sz, bold=False):
    k = (sz, bold)
    if k not in _f:
        _f[k] = ImageFont.truetype(SANS % ('Bold' if bold else 'Regular'), sz, index=1)
    return _f[k]


BG = (24, 18, 14)
PANEL = (40, 30, 22)
GOLD = (214, 172, 84)
GOLD_HI = (246, 220, 150)
GOLD_LO = (120, 88, 36)
CREAM = (242, 230, 200)
DIM = (176, 160, 132)

# ArrowKind 차례 (여는 장)
KINDS = [('torch', 1), ('gust', 1), ('fire', 1), ('frost', 1),
         ('douse', 2), ('holy', 2), ('pierce', 2), ('smoke', 2), ('snare', 2), ('venom', 2),
         ('split', 3), ('mark', 3), ('leech', 3), ('blast', 3),
         ('volley', 4), ('storm', 4)]
COLORS = {'torch': 0xFFE08A, 'gust': 0xDCF4FF, 'fire': 0xF0682A, 'frost': 0x9CD6F2, 'douse': 0x3C8CF0, 'holy': 0xEAC248, 'pierce': 0xC0C8D2,
          'smoke': 0x6E6E72, 'snare': 0x84CE60, 'venom': 0x8C50C8, 'split': 0x46AA9C, 'mark': 0xDE3440, 'leech': 0xA01E32, 'blast': 0x585860,
          'volley': 0xD2B48C, 'storm': 0xF0D040, 'first_flame': 0xFFB040}

ko = json.load(open(os.path.join(RES, 'assets/rtshop/lang/ko_kr.json'), encoding='utf-8'))
shop = json.load(open(os.path.join(RES, 'rtshop_defaults/blacksmith_arrows.json'), encoding='utf-8'))
PRICE = {it['item'].split(':')[1].replace('_arrow', ''): it['price'] for it in shop['items'] if it['item'].startswith('rtshop:')}
POTIONS = [(it['nbt'].split('"')[1].split(':')[1], it['price']) for it in shop['items'] if it['item'] == 'minecraft:tipped_arrow']


def rgb(c):
    return (c >> 16) & 255, (c >> 8) & 255, c & 255


def wrap(d, text, font, width):
    lines, cur = [], ''
    for ch in text:
        if d.textlength(cur + ch, font=font) > width and cur:
            # 낱말 가운데서 끊지 않게: 마지막 띄어쓰기에서
            cut = cur.rfind(' ')
            if cut > len(cur) * 0.5:
                lines.append(cur[:cut])
                cur = cur[cut + 1:] + ch
            else:
                lines.append(cur)
                cur = ch
        else:
            cur += ch
    if cur:
        lines.append(cur)
    return lines


def px(img, box, scale):
    part = img.crop(box)
    return part.resize((part.width * scale, part.height * scale), Image.NEAREST)


CW, CH, COLS, PAD = 468, 198, 4, 18


def cell(im, d, x, y, kid, chapter):
    item_file = os.path.join(ITEM, kid + '_arrow.png')
    ent_file = os.path.join(ENT, kid + '.png')
    col = rgb(COLORS.get(kid, 0xD6AC54))
    d.rounded_rectangle([x, y, x + CW - 10, y + CH - 10], radius=8, fill=PANEL, outline=GOLD_LO, width=2)
    d.rectangle([x + 3, y + 8, x + 7, y + CH - 18], fill=col)
    # 가방 그림 (16×16 × 8)
    sx, sy = x + 16, y + 12
    d.rectangle([sx, sy, sx + 140, sy + 140], fill=(30, 22, 16), outline=GOLD, width=2)
    it = Image.open(item_file).convert('RGBA')
    it = it.crop((0, 0, 16, 16))   # 최초의 불꽃은 움직이는 그림 (16×96) — 첫 장
    big = it.resize((128, 128), Image.NEAREST)
    im.alpha_composite(big, (sx + 6, sy + 6))
    # 글
    tx = sx + 156
    name = ko.get('item.rtshop.%s_arrow' % kid, kid)
    d.text((tx, y + 10), name, font=F(24, True), fill=GOLD_HI)
    if kid == 'first_flame':
        meta = '숨은 이야기 · 팔지 않음 (한 사람에 한 발)'
        tip = ko.get('item.rtshop.first_flame_arrow.tip1', '') + ' · ' + ko.get('item.rtshop.first_flame_arrow.tip4', '').split(' · ')[0]
    else:
        meta = '%d장부터 · %d G' % (chapter, PRICE.get(kid, 0))
        tip = ko.get('item.rtshop.%s_arrow.tip' % kid, '')
    d.text((tx, y + 42), meta, font=F(16, True), fill=col if sum(col) > 200 else CREAM)
    ty = y + 66
    for line in wrap(d, tip, F(14), CW - (tx - x) - 22)[:4]:
        d.text((tx, ty), line, font=F(14), fill=DIM)
        ty += 19
    # 날아가는 모습 (옆면 16×5 · 뒷면 5×5, × 6)
    e = Image.open(ent_file).convert('RGBA')
    side = px(e, (0, 0, 16, 5), 6)
    back = px(e, (0, 5, 5, 10), 6)
    fy = y + CH - 10 - 44
    d.text((tx, fy + 6), '날아가는 모습', font=F(12), fill=GOLD_LO)
    d.rectangle([tx + 86, fy, tx + 86 + 96 + 12, fy + 30 + 12], fill=(118, 164, 222))
    im.alpha_composite(side, (tx + 92, fy + 6))
    d.rectangle([tx + 86 + 120, fy, tx + 86 + 120 + 42, fy + 42], fill=(118, 164, 222))
    im.alpha_composite(back, (tx + 86 + 126, fy + 6))


def main():
    allk = KINDS + [('first_flame', 0)]
    rows = (len(allk) + COLS - 1) // COLS
    shots = []
    if SHOTS:
        for f, box, cap in [('400_effect_arrows.png', (360, 230, 760, 500), '날아가는 효과 화살 (불꽃 · 서리 · 축복 — 맞은 자리 효과)'),
                            ('400_arrow_wheel.png', (400, 130, 880, 590), '화살 바퀴 (Z 를 누르고 있으면 · 고른 화살로 쏨)'),
                            ('400_first_flame_impact.png', (240, 60, 1040, 560), '최초의 불꽃이 맞은 자리')]:
            p = os.path.join(SHOTS, f)
            if os.path.exists(p):
                shots.append((Image.open(p).convert('RGBA').crop(box), cap))
    shot_h = 0
    if shots:
        shot_h = 330 + 60
    W = PAD * 2 + COLS * CW
    H = 96 + rows * CH + 110 + shot_h
    im = Image.new('RGBA', (W, H), BG + (255,))
    d = ImageDraw.Draw(im, 'RGBA')
    d.text((PAD, 14), '지금까지 더한 화살 모두 (4.1.2 기준)', font=F(30, True), fill=GOLD_HI)
    d.text((PAD, 56), '효과 화살 열여섯 (장비 상인 「소모품」 · 조합대에서도 만듦) + 최초의 불꽃.  왼쪽 = 가방 그림 (실제 16×16 을 8배), 아래 = 날아가는 화살의 옆면 · 뒷면 (실제 그림을 6배).',
           font=F(15), fill=DIM)
    d.rectangle([PAD, 84, W - PAD, 86], fill=GOLD_LO)
    for i, (kid, ch) in enumerate(allk):
        cell(im, d, PAD + (i % COLS) * CW, 96 + (i // COLS) * CH, kid, ch)
    # 물약 화살 · 분광 화살 (바닐라 그림 그대로)
    y = 96 + rows * CH + 6
    d.rounded_rectangle([PAD, y, W - PAD, y + 92], radius=8, fill=PANEL, outline=GOLD_LO, width=2)
    d.text((PAD + 16, y + 10), '물약 화살 다섯 — 바닐라 물약 화살 그림 그대로 (깃 · 촉에 물약 색)', font=F(18, True), fill=GOLD_HI)
    names = {'poison': ('독', 0x4E9331), 'slowness': ('느림', 0x5A6C81), 'weakness': ('나약함', 0x484D48), 'healing': ('치유 (2장부터)', 0xF82423),
             'harming': ('고통 (2장부터)', 0x430A09)}
    x = PAD + 16
    for pid, price in POTIONS:
        nm, c = names.get(pid, (pid, 0x888888))
        d.ellipse([x, y + 48, x + 22, y + 70], fill=rgb(c), outline=CREAM, width=1)
        d.text((x + 30, y + 48), '%s · %d G' % (nm, price), font=F(16), fill=CREAM)
        x += 60 + d.textlength('%s · %d G' % (nm, price), font=F(16))
    d.text((x + 20, y + 50), '· 분광 화살도 바닐라 그대로 (장비 상인이 팖)', font=F(15), fill=DIM)
    if shots:
        y += 110
        d.text((PAD, y), '게임 안 모습 (화면 시험 사진 · 4.1.1)', font=F(20, True), fill=GOLD_HI)
        x = PAD
        for img, cap in shots:
            sc = 300 / img.height
            s = img.resize((int(img.width * sc), 300), Image.LANCZOS)
            im.alpha_composite(s, (x, y + 34))
            d.rectangle([x, y + 34, x + s.width, y + 334], outline=GOLD_LO, width=2)
            d.text((x + 6, y + 340), cap, font=F(14), fill=DIM)
            x += s.width + 24
    os.makedirs(os.path.dirname(OUT), exist_ok=True)
    im.convert('RGB').save(OUT)
    print(OUT, im.size)


if __name__ == '__main__':
    main()
