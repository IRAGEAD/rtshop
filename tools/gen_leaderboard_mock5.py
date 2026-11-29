# M-22 리더보드 블록 — 불과 관련지은 새 시안 셋 (사용자 11-29 10:30 "리더보드 디자인을 불과 관련지어서 새로 추천해줘")
# python3 tools/gen_leaderboard_mock5.py <출력.png>
# 사 영원의 화로대 · 아 불씨의 비석 · 자 불꽃의 문. 뒤는 베스탈리아 거리 (gen_leaderboard_mock4 와 같은 장면).
# 게임 화면처럼 그린 시안일 뿐 실제 텍스처가 아니다.
import math
import os
import random
import sys

from PIL import Image, ImageDraw, ImageFilter

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from gen_leaderboard_mock3 import FB, FS, GOLD, GOLD_D, GOLD_HI, MEDAL, ROWS, font, gold_bar, medal, tex  # noqa: E402
from gen_leaderboard_mock4 import CX, GY, H, W, arch, bricks, flame, halo, render, teardrop, tex_poly  # noqa: E402

OUT = sys.argv[1] if len(sys.argv) > 1 else 'leaderboard_fire.png'
BS, BS_D, BS_H = (52, 46, 56), (34, 30, 38), (80, 72, 86)      # 윤낸 흑암
EMBER, EMBER_HI = (255, 150, 60), (255, 214, 120)
FIRE = ((226, 62, 18), (255, 122, 28), (255, 190, 64), (255, 238, 180))


def fire(ed, x0, x1, base, h, seed, n=None):
    """밑변 x0~x1 에서 솟는 불: 겉(붉은 주황) → 속(노랑 · 흰빛) 네 겹, 가운데가 높다."""
    rnd = random.Random(seed)
    w = x1 - x0
    n = n or max(3, int(w / 26))
    shapes = []
    for k in range(n):
        t = (k + 0.5) / n
        shapes.append((x0 + w * t + rnd.uniform(-5, 5), h * (0.42 + 0.58 * math.sin(math.pi * t)) * rnd.uniform(0.82, 1.08)))
    for li, col in enumerate(FIRE):
        sc = 1 - li * 0.24
        for x, hh in shapes:
            r = hh * sc / 3.8
            ed.polygon(teardrop(x, base - r, r), fill=(*col, 255))


def embers(ed, box, n, seed, night):
    rnd = random.Random(seed)
    x0, y0, x1, y1 = box
    for _ in range(n):
        x, y = rnd.uniform(x0, x1), rnd.uniform(y0, y1)
        s = rnd.choice([1.2, 1.6, 2.2])
        ed.ellipse([x - s, y - s, x + s, y + s], fill=(*rnd.choice([EMBER, EMBER_HI, (255, 110, 40)]), 230 if night else 200))


def rows_block(d, ed, cat, x0, x1, y, step, night, name_col, val_col, glow, size0=20, size=18, medal_r=11):
    """1 ~ 5등 줄. glow 면 글씨가 빛나는 층에도 (녹은 금 · 불씨 글씨)."""
    for i, (n, v) in enumerate(ROWS[cat]):
        yy = y + i * step
        if i < 3:
            medal(d, x0 + 14, yy - 2, medal_r, i)
        else:
            d.text((x0 + 14, yy), str(i + 1), font=font(FS, size - 1), fill=(196, 160, 110), anchor='mm')
        f = font(FS, size0 if i == 0 else size)
        nc = name_col[0] if i == 0 else name_col[1]
        d.text((x0 + 38, yy), n, font=f, fill=nc, anchor='lm')
        d.text((x1, yy), v, font=f, fill=val_col, anchor='rm')
        if glow:
            a = 230 if night else 150
            ed.text((x0 + 38, yy), n, font=f, fill=(*(EMBER_HI if i == 0 else (255, 196, 140)), a), anchor='lm')
            ed.text((x1, yy), v, font=f, fill=(*EMBER_HI, a), anchor='rm')


# ---------------------------------------------------------------- 사: 영원의 화로대

def brazier(ob, em, lt, night, cat):
    d = ImageDraw.Draw(ob)
    ed, ld = ImageDraw.Draw(em), ImageDraw.Draw(lt)
    cx = CX
    # 계단 받침 두 단: 윤낸 흑암 + 금띠
    tex(d, (cx - 252, GY - 24, cx + 252, GY), BS, 6, 4, 71)
    gold_bar(d, (cx - 252, GY - 28, cx + 252, GY - 23))
    tex(d, (cx - 226, GY - 52, cx + 226, GY - 28), BS_H, 6, 4, 72)
    gold_bar(d, (cx - 226, GY - 56, cx + 226, GY - 51))
    # 몸체 + 처마
    bx0, by0, bx1, by1 = cx - 196, 262, cx + 196, GY - 56
    tex(d, (bx0, by0, bx1, by1), BS, 6, 4, 73)
    for x in (bx0 + 10, bx1 - 10):
        d.line([(x, by0 + 6), (x, by1 - 4)], fill=BS_H, width=2)
    tex(d, (bx0 - 20, by0 - 22, bx1 + 20, by0), BS_H, 5, 4, 74)
    gold_bar(d, (bx0 - 20, by0 - 26, bx1 + 20, by0 - 20))
    gold_bar(d, (bx0 - 20, by0 - 4, bx1 + 20, by0 + 2))
    # 흑요석 명판 + 금테, 녹은 금 글씨
    px0, py0, px1, py1 = bx0 + 24, by0 + 20, bx1 - 24, by1 - 16
    tex(d, (px0, py0, px1, py1), (24, 18, 32), 5, 3, 75)
    d.rectangle([px0, py0, px1, py1], outline=GOLD, width=4)
    d.rectangle([px0 + 8, py0 + 8, px1 - 8, py1 - 8], outline=GOLD_D, width=1)
    for ox, oy in ((px0, py0), (px1, py0), (px0, py1), (px1, py1)):
        d.regular_polygon((ox, oy, 8), 4, rotation=45, fill=GOLD_HI, outline=GOLD_D)
    t = '이번 주 · ' + cat
    d.text((cx, py0 + 28), t, font=font(FS, 22), fill=GOLD_HI, anchor='mm')
    ed.text((cx, py0 + 28), t, font=font(FS, 22), fill=(255, 214, 130, 200 if night else 110), anchor='mm')
    d.line([(cx - 110, py0 + 48), (cx + 110, py0 + 48)], fill=GOLD_D, width=2)
    d.regular_polygon((cx, py0 + 48, 5), 4, rotation=45, fill=GOLD, outline=GOLD_D)
    rows_block(d, ed, cat, px0 + 18, px1 - 22, py0 + 74, 27, night, ((255, 226, 150), (240, 226, 200)), GOLD, True)
    # 화로: 금테 청동 그릇 + 발톱 받침 + 숯
    ry = by0 - 58
    d.polygon([(cx - 176, ry), (cx + 176, ry), (cx + 132, by0 - 26), (cx - 132, by0 - 26)], fill=(138, 88, 36), outline=(90, 56, 22))
    for k in range(-150, 151, 30):
        d.line([(cx + k, ry + 6), (cx + int(k * 0.75), by0 - 30)], fill=(160, 106, 46), width=2)
    gold_bar(d, (cx - 180, ry - 8, cx + 180, ry + 2))
    gold_bar(d, (cx - 140, by0 - 34, cx + 140, by0 - 28))
    for s in (-1, 1):
        x = cx + s * 112
        d.polygon([(x - 12, by0 - 28), (x + 12, by0 - 28), (x + 16, by0 - 20), (x - 16, by0 - 20)], fill=GOLD, outline=GOLD_D)
    rnd = random.Random(76)
    for k in range(18):
        x = cx - 160 + k * 19 + rnd.randint(-4, 4)
        d.ellipse([x - 11, ry - 16, x + 11, ry + 2], fill=(46, 26, 20))
        ed.ellipse([x - 5, ry - 10, x + 3, ry - 3], fill=(255, 120, 40, 220))
    fire(ed, cx - 158, cx + 158, ry - 4, 160, 77)
    embers(ed, (cx - 200, 30, cx + 200, ry - 60), 26, 78, night)
    # 양옆 금 화로대 (작은 불)
    for s in (-1, 1):
        x = cx + s * 316
        d.ellipse([x - 26, GY - 10, x + 26, GY + 6], fill=GOLD_D)
        d.rectangle([x - 4, 330, x + 4, GY - 6], fill=GOLD, outline=GOLD_D)
        d.ellipse([x - 9, 420, x + 9, 434], fill=GOLD, outline=GOLD_D)
        d.polygon([(x - 30, 318), (x + 30, 318), (x + 18, 336), (x - 18, 336)], fill=(138, 88, 36), outline=GOLD_D)
        gold_bar(d, (x - 32, 312, x + 32, 319))
        fire(ed, x - 24, x + 24, 314, 64, 79 + s, n=3)
        if night:
            halo(ld, x, 280, 110, (255, 160, 70), 90)
    if night:
        halo(ld, cx, ry - 110, 230, (255, 140, 50), 100)
        ld.ellipse([cx - 320, GY - 30, cx + 320, GY + 70], fill=(255, 150, 70, 70))


# ---------------------------------------------------------------- 아: 불씨의 비석

def monolith(ob, em, lt, night, cat):
    d = ImageDraw.Draw(ob)
    ed, ld = ImageDraw.Draw(em), ImageDraw.Draw(lt)
    cx = CX
    # 받침: 거친 현무암 + 금띠, 틈에 불씨
    tex(d, (cx - 236, GY - 32, cx + 236, GY), (72, 68, 74), 9, 4, 81)
    gold_bar(d, (cx - 236, GY - 36, cx + 236, GY - 31))
    # 비석: 윗모서리를 깎은 흑요석 판 (꼭대기 장식 없음)
    mx0, mx1, mt, mb = cx - 198, cx + 198, 104, GY - 36
    pts = [(mx0, mb), (mx0, mt + 34), (mx0 + 34, mt), (mx1 - 34, mt), (mx1, mt + 34), (mx1, mb)]
    tex_poly(ob, pts, (30, 26, 36), 6, 82)
    d = ImageDraw.Draw(ob)
    # 흑요석 광택 (비스듬한 빛줄기)
    sh = Image.new('RGBA', (W, H), (0, 0, 0, 0))
    ImageDraw.Draw(sh).polygon([(mx0 + 40, mt + 6), (mx0 + 96, mt + 6), (mx0 + 10, mb - 10), (mx0 - 46, mb - 10)], fill=(255, 255, 255, 18))
    m = Image.new('L', (W, H), 0)
    ImageDraw.Draw(m).polygon(pts, fill=255)
    sh.putalpha(Image.composite(sh.getchannel('A'), Image.new('L', (W, H), 0), m))
    ob.alpha_composite(sh)
    d = ImageDraw.Draw(ob)
    # 금 상감 테 (두 줄)
    for inset, col, wd in ((16, GOLD, 3), (24, GOLD_D, 1)):
        q = [(mx0 + inset, mb - inset + 4), (mx0 + inset, mt + 34 + inset // 2), (mx0 + 34 + inset // 2, mt + inset), (mx1 - 34 - inset // 2, mt + inset),
             (mx1 - inset, mt + 34 + inset // 2), (mx1 - inset, mb - inset + 4)]
        d.line(q + [q[0]], fill=col, width=wd)
    # 갈라진 틈의 불씨 (가장자리에서 안쪽으로)
    rnd = random.Random(83)
    for k in range(12):
        side = -1 if k % 2 == 0 else 1
        x = mx0 + 2 if side < 0 else mx1 - 2
        y = rnd.randint(mt + 50, mb - 16)
        c = [(x, y)]
        for _ in range(rnd.randint(3, 5)):
            x += -side * rnd.randint(3, 8)
            y += rnd.randint(-14, 14)
            c.append((x, y))
        d.line(c, fill=(18, 12, 14), width=4)
        ed.line(c, fill=(255, 120, 40, 255 if night else 200), width=2)
    for k in range(8):
        x = rnd.randint(cx - 220, cx + 220)
        c = [(x, GY - 2)]
        for _ in range(3):
            x += rnd.randint(-10, 10)
            c.append((x, c[-1][1] - rnd.randint(5, 9)))
        d.line(c, fill=(20, 14, 16), width=4)
        ed.line(c, fill=(255, 130, 50, 255 if night else 190), width=2)
    # 글: 금으로 새긴 제목, 안에서 타오르듯 빛나는 이름
    t = '이번 주 · ' + cat
    d.text((cx, mt + 62), t, font=font(FS, 23), fill=GOLD_HI, anchor='mm')
    if night:
        ed.text((cx, mt + 62), t, font=font(FS, 23), fill=(255, 214, 130, 210), anchor='mm')
    d.line([(cx - 120, mt + 84), (cx + 120, mt + 84)], fill=GOLD_D, width=2)
    d.regular_polygon((cx, mt + 84, 5), 4, rotation=45, fill=GOLD, outline=GOLD_D)
    rows_block(d, ed, cat, mx0 + 44, mx1 - 46, mt + 122, 40, night, ((150, 70, 26), (128, 62, 30)), (150, 90, 30), True, size0=24, size=20, medal_r=13)
    d.text((cx, mb - 44), '불이 기억하는 이름들', font=font(FS, 15), fill=(196, 160, 96), anchor='mm')
    ed.text((cx, mb - 44), '불이 기억하는 이름들', font=font(FS, 15), fill=(255, 190, 110, 150 if night else 70), anchor='mm')
    embers(ed, (cx - 260, 60, cx + 260, mb), 34 if night else 20, 84, night)
    if night:
        ld.ellipse([cx - 300, GY - 60, cx + 300, GY + 60], fill=(255, 120, 40, 90))
        halo(ld, cx, 330, 260, (255, 140, 60), 50)


# ---------------------------------------------------------------- 자: 불꽃의 문

def flame_gate(ob, em, lt, night, cat):
    d = ImageDraw.Draw(ob)
    ed, ld = ImageDraw.Draw(em), ImageDraw.Draw(lt)
    cx, s, bot = CX, 300, GY - 34
    # 받침 (흑암 + 금띠)
    tex(d, (cx - 268, bot, cx + 268, GY), BS, 6, 4, 91)
    gold_bar(d, (cx - 268, bot - 4, cx + 268, bot + 1))
    # 아치 틀: 흑암 벽돌
    outer = arch(cx, s, 236, 296, bot)
    inner = arch(cx, s, 184, 244, bot)
    t = Image.new('RGB', (W, H))
    bricks(ImageDraw.Draw(t), (0, 0, W, H), (64, 56, 68), (30, 26, 34), bh=20, bw=40, seed=92)
    m = Image.new('L', (W, H), 0)
    ImageDraw.Draw(m).polygon(outer, fill=255)
    ob.paste(t, (0, 0), m)
    d = ImageDraw.Draw(ob)
    d.line(outer, fill=GOLD_D, width=3)
    # 불의 장막 (안쪽): 위는 짙은 붉음 → 아래는 노랑, 밑에서 솟는 불길
    fl = Image.new('RGBA', (W, H), (0, 0, 0, 0))
    fd = ImageDraw.Draw(fl)
    top = int(s - math.sqrt(244 ** 2 - 60 ** 2))
    for y in range(top, bot + 1):
        k = (y - top) / max(1, bot - top)
        c = (int(120 + 135 * k), int(22 + 150 * k ** 1.6), int(12 + 50 * k ** 2))
        fd.line([(cx - 190, y), (cx + 190, y)], fill=(*c, 255))
    fire(fd, cx - 184, cx + 184, bot + 6, 300, 93, n=14)
    mk = Image.new('L', (W, H), 0)
    ImageDraw.Draw(mk).polygon(inner, fill=255)
    fl.putalpha(Image.composite(fl.getchannel('A'), Image.new('L', (W, H), 0), mk))
    em.alpha_composite(fl)
    ed = ImageDraw.Draw(em)
    # 불 앞에 떠 있는 흑요석 명판 (빛나는 층 위에 그려 불에 가리지 않게)
    px0, py0, px1, py1 = cx - 152, 214, cx + 152, 462
    ed.rounded_rectangle([px0, py0, px1, py1], 10, fill=(18, 12, 22, 236), outline=GOLD + (255,), width=4)
    ed.rounded_rectangle([px0 + 9, py0 + 9, px1 - 9, py1 - 9], 7, outline=GOLD_D + (255,), width=1)
    tt = '이번 주 · ' + cat
    ed.text((cx, py0 + 34), tt, font=font(FS, 22), fill=GOLD_HI + (255,), anchor='mm')
    ed.line([(cx - 104, py0 + 56), (cx + 104, py0 + 56)], fill=GOLD_D + (255,), width=2)
    for i, (n, v) in enumerate(ROWS[cat]):
        yy = py0 + 88 + i * 34
        if i < 3:
            medal(ed, px0 + 32, yy - 2, 12, i)
        else:
            ed.text((px0 + 32, yy), str(i + 1), font=font(FS, 18), fill=(196, 160, 110, 255), anchor='mm')
        f = font(FS, 21 if i == 0 else 18)
        ed.text((px0 + 56, yy), n, font=f, fill=(255, 226, 150, 255) if i == 0 else (244, 232, 214, 255), anchor='lm')
        ed.text((px1 - 24, yy), v, font=f, fill=GOLD + (255,), anchor='rm')
    # 금 안쪽 테 (불 위에)
    ed.line(inner, fill=GOLD + (255,), width=4)
    # 양옆 횃불 (금 받침)
    for sd in (-1, 1):
        x = cx + sd * 296
        d.rectangle([x - 5, 250, x + 5, bot], fill=BS_H, outline=BS_D)
        d.polygon([(x - 20, 236), (x + 20, 236), (x + 12, 256), (x - 12, 256)], fill=GOLD, outline=GOLD_D)
        fire(ed, x - 16, x + 16, 238, 60, 95 + sd, n=3)
        if night:
            halo(ld, x, 200, 110, (255, 160, 70), 90)
    embers(ed, (cx - 230, 30, cx + 230, s), 24, 96, night)
    if night:
        halo(ld, cx, 330, 320, (255, 120, 40), 110)
        ld.ellipse([cx - 340, GY - 50, cx + 340, GY + 80], fill=(255, 130, 50, 100))


COLS = [
    ('사 · 영원의 화로대', brazier, ('총 수익', '몬스터 처치'),
     ['꺼지지 않는 화로 — 화로의 여신 베스타의 마을',
      '윤낸 흑암 기둥 · 금띠 · 흑요석 명판에 녹은 금 글씨 · 양옆 금 화로대',
      '밤: 큰 불이 광장을 밝힘 · 크기 가로 3칸 · 높이 4칸쯤 (불 포함)']),
    ('아 · 불씨의 비석', monolith, ('총 수익', '보스 처치'),
     ['불 = 기억 — 「불이 기억하는 이름들」',
      '흑요석 비석 · 금 상감 테 · 갈라진 틈의 불씨 · 이름이 안에서 타오르듯 빛남',
      '밤: 틈과 글씨가 불씨처럼 빛나고 불티가 날림 · 크기 가로 2칸 · 높이 3칸쯤']),
    ('자 · 불꽃의 문', flame_gate, ('총 수익', '몬스터 처치'),
     ['타오르는 불의 장막 앞에 떠 있는 흑요석 명판',
      '흑암 벽돌 뾰족 아치 · 금 테 · 양옆 횃불',
      '밤: 문 전체가 타올라 둘레를 붉게 물들임 · 크기 가로 3칸 · 높이 4칸쯤']),
]

if __name__ == '__main__':
    DW, DH, pad, top = 600, 480, 22, 96
    SW = pad * 4 + DW * 3
    SH = top + DH * 2 + 14 + 26 + 3 * 26 + 18
    canvas = Image.new('RGB', (SW, SH), (30, 26, 22))
    cd = ImageDraw.Draw(canvas)
    cd.text((SW // 2, 34), '불과 관련지은 리더보드 새 시안 (사 · 아 · 자)', font=font(FB, 34), fill=(255, 220, 130), anchor='mm')
    for k, (title, fn, cats, lines) in enumerate(COLS):
        x = pad + k * (DW + pad)
        cd.text((x + DW // 2, 76), title, font=font(FB, 26), fill=(255, 220, 130), anchor='mm')
        day = render(fn, False, cats[0]).resize((DW, DH), Image.LANCZOS)
        nig = render(fn, True, cats[1]).resize((DW, DH), Image.LANCZOS)
        for j, (im2, lab) in enumerate(((day, '낮'), (nig, '밤 · 종목이 바뀐 모습'))):
            y = top + j * (DH + 14)
            canvas.paste(im2, (x, y))
            cd.rectangle([x - 2, y - 2, x + DW + 1, y + DH + 1], outline=(214, 170, 84), width=2)
            tw = cd.textlength(lab, font=font(FB, 16))
            cd.rounded_rectangle([x + 8, y + 8, x + 32 + tw, y + 38], 6, fill=(30, 26, 22))
            cd.text((x + 20, y + 23), lab, font=font(FB, 16), fill=(235, 225, 205), anchor='lm')
        ly = top + 2 * DH + 14 + 26
        for i, line in enumerate(lines):
            cd.text((x + DW // 2, ly + i * 26), line, font=font(FB, 17), fill=(255, 226, 150) if i == 0 else (235, 225, 205), anchor='mm')
    canvas.save(OUT)
    print(OUT, canvas.size)
