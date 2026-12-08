#!/usr/bin/env python3
"""화살 바꿔 쏘기 (12-08 15:07 요청 「화살을 바꿔가면서 쏠 수 있는 시스템」) — 바꾸는 키 · 화면 표시 시안 세 가지.
python3 tools/gen_quiver_mock.py [나가는 폴더]  →  q1_1_cross.png · q1_2_wheel.png · q1_3_strip.png
"""
import math, os, sys
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from gen_party_mock import C, S, world, GOLD, GOLD_HI, GOLD_LO, CREAM, DIM, INK  # noqa: E402
import gen_arrow_mock as M  # noqa: E402
import gen_arrow_tex as T  # noqa: E402
from PIL import Image  # noqa: E402

OUT = sys.argv[1] if len(sys.argv) > 1 else 'docs/design/q1'
W, H = 640, 360


def tex(kind):
    if kind == 'arrow':
        return M.vanilla_like()[0]
    if kind == 'spectral':
        return M.vanilla_like()[1]
    if kind == 'poison':
        im = M.new(); M.body(im, [(236, 236, 232), (190, 190, 190)]); M.head(im, [(170, 240, 120), (96, 180, 60), (50, 110, 40)])
        return im
    return T.tex_item(kind)


# 가방에 든 화살 (차례 = 바꾸는 차례): 종류, 이름, 개수
BAG = [('arrow', '화살', 64), ('fire', '불꽃 화살', 32), ('frost', '서리 화살', 24), ('pierce', '관통 화살', 16),
       ('blast', '폭발 화살', 8), ('split', '분열 화살', 12), ('poison', '독 화살', 6)]
SEL = 1


def bow_sprite():
    """활 (오른쪽 위 → 왼쪽 아래로 놓인 활, 오른쪽 아래로 휜 활대 + 시위)."""
    im = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
    for i in range(12):
        im.putpixel((13 - i, 2 + i), (210, 210, 210, 255))   # 시위
    for k in range(40):
        t = k / 39.0
        x = 13 - 11 * t + 2.6 * math.sin(math.pi * t); y = 2 + 11 * t + 2.6 * math.sin(math.pi * t)
        xi, yi = int(round(x)), int(round(y))
        if 0 <= xi < 16 and 0 <= yi < 16:
            im.putpixel((xi, yi), (128, 86, 44, 255))
            if 0 <= xi + 1 < 16:
                im.putpixel((xi + 1, yi), (96, 64, 32, 255))
    return im


def scene(c, x, y, w, h, seed=8):
    bg = world(w, h, seed=seed)
    layer = Image.new('RGBA', c.im.size, (0, 0, 0, 0))
    layer.paste(bg.resize((S(w), S(h))).convert('RGBA'), (S(x), S(y)))
    c.over(layer)
    # 멀리 있는 몹 둘
    for mx, my, s in ((x + w * .62, y + h * .58, .9), (x + w * .72, y + h * .6, .8)):
        c.rect(mx - 5 * s, my - 22 * s, mx + 5 * s, my, fill=(70, 120, 60, 255))
        c.rect(mx - 6 * s, my - 30 * s, mx + 6 * s, my - 22 * s, fill=(80, 140, 70, 255))
    # 조준점
    cx, cy = x + w / 2, y + h / 2
    c.rect(cx - 5, cy - .6, cx + 5, cy + .6, fill=(255, 255, 255, 255)); c.rect(cx - .6, cy - 5, cx + .6, cy + 5, fill=(255, 255, 255, 255))
    # 손에 든 활 (오른쪽 아래)
    M.paste_px(c, bow_sprite(), x + w - 112, y + h - 108, 96)
    return cx, cy


def hotbar(c, x, y, sel=0, sz=19):
    items = [('bow', None), ('arrow', 'arrow'), (None, None), (None, None), (None, None), (None, None), (None, None), (None, None), (None, None)]
    for j in range(9):
        bx = x + j * (sz + 1)
        M.mc_slot(c, bx, y, sz)
        if j == sel:
            c.rect(bx - 1.5, y - 1.5, bx + sz + 1.5, y + sz + 1.5, outline=(255, 255, 255, 255), width=1.0)
    M.paste_px(c, bow_sprite(), x + 2, y + 2, sz - 4)
    M.paste_px(c, tex('arrow'), x + sz + 1 + 2, y + 2, sz - 4)
    c.text(x + 2 * (sz + 1) - 3, y + sz - 8, '64', 5.2, (255, 255, 255), anchor='ra')


def glass(c, x0, y0, x1, y1, fill, r=0, outline=None, width=.5):
    """반투명 칸 (C.rect 는 섞지 않고 덮어쓰므로 따로 그린 층을 겹친다)."""
    from PIL import ImageDraw
    layer = Image.new('RGBA', c.im.size, (0, 0, 0, 0))
    d = ImageDraw.Draw(layer)
    box = [S(x0), S(y0), S(x1) - 1, S(y1) - 1]
    if r:
        d.rounded_rectangle(box, radius=S(r), fill=fill)
    else:
        d.rectangle(box, fill=fill)
    c.over(layer)
    if outline is not None:
        c.rect(x0, y0, x1, y1, outline=outline, width=width, r=r)


def label(c, x, y, t, sz=6.4, col=CREAM, anchor='ma'):
    w = c.tw(t, sz)
    x0 = x - w / 2 if anchor == 'ma' else x
    glass(c, x0 - 3, y - 1.5, x0 + w + 3, y + sz + 2.5, (10, 8, 6, 170), r=1.5)
    c.text(x0, y, t, sz, col, anchor='la')


def sheet(title, sub):
    c = C(W, H)
    c.rect(0, 0, W, H, fill=(24, 18, 14, 255))
    c.text(14, 9, title, 13, GOLD_HI, serif=True)
    c.text(14, 28, sub, 6.6, DIM)
    c.rect(14, 40, W - 14, 40.5, fill=GOLD_LO + (255,))
    return c


def notes(c, lines, y=None):
    y = y or H - 52
    for i, l in enumerate(lines):
        c.text(18, y + i * 10, l, 6.2, CREAM if i == 0 else DIM)


# ---------------------------------------------------------------- 가 · 조준점 아래 작은 표시

def img_cross():
    c = sheet('화살 바꿔 쏘기 · 시안 가 — 조준점 아래 작은 표시 + 키로 넘기기',
              '활 · 쇠뇌를 들면 조준점 아래에 지금 쏠 화살이 보임. Z = 다음 화살, Shift + Z = 앞 화살 (조작 설정에서 바꿈)')
    x, y, w, h = 14, 46, 400, 250
    cx, cy = scene(c, x, y, w, h)
    # 조준점 아래: 앞 · 지금 · 다음
    for off, k, a in ((-22, BAG[SEL - 1][0], 110), (0, BAG[SEL][0], 255), (22, BAG[SEL + 1][0], 110)):
        im = tex(k)
        if a < 255:
            im = im.copy(); px = im.load()
            for i in range(16):
                for j in range(16):
                    r, g, b, al = px[i, j]; px[i, j] = (r, g, b, int(al * a / 255))
        size = 18 if off == 0 else 12
        M.paste_px(c, im, cx + off - size / 2, cy + 14 + (0 if off == 0 else 3), size)
    c.text(cx + 9, cy + 26, '32', 5.4, (255, 255, 255), anchor='la')
    label(c, cx, cy + 36, '불꽃 화살  ·  32', 6.2, (255, 214, 150))
    hotbar(c, x + w / 2 - 90, y + h - 24)
    # 오른쪽: 설명
    px0 = x + w + 12
    c.text(px0, y + 4, '바꾸는 법', 8.4, GOLD_HI, bold=True)
    for i, t in enumerate(['Z: 다음 화살 (가방에 있는 종류만 차례로)', 'Shift + Z: 앞 화살', '바꾸면 이름과 개수가 1.5초 보임',
                           '흐린 두 칸 = 앞 · 다음 화살', '활 · 쇠뇌를 들 때만 보임']):
        c.text(px0, y + 20 + i * 11, '· ' + t, 6.0, CREAM)
    c.text(px0, y + 82, '좋은 점', 8.0, GOLD_HI, bold=True)
    for i, t in enumerate(['화면을 거의 가리지 않음', '싸우는 중에도 손이 덜 감 (키 하나)']):
        c.text(px0, y + 96 + i * 11, '· ' + t, 6.0, CREAM)
    c.text(px0, y + 126, '아쉬운 점', 8.0, GOLD_HI, bold=True)
    for i, t in enumerate(['종류가 많으면 여러 번 눌러야 함']):
        c.text(px0, y + 140 + i * 11, '· ' + t, 6.0, CREAM)
    notes(c, ['세 시안 모두 같음: 고른 화살이 가방 어디에 있든 활 · 쇠뇌가 그것부터 쏨 · 다 쓰면 가방의 다음 화살로 · 고른 것은 접속을 끊어도 기억',
              '왼손에 든 화살보다도 고른 화살이 먼저 · 고른 화살이 없으면 바닐라처럼 (왼손 → 가방 앞 칸부터)'])
    return c


# ---------------------------------------------------------------- 나 · 화살 바퀴

def img_wheel():
    c = sheet('화살 바꿔 쏘기 · 시안 나 — 화살 바퀴 (Z 를 누르고 있는 동안)',
              'Z 를 누르고 있으면 조준점 둘레에 가방의 화살 종류가 바퀴로 펼쳐짐 → 마우스로 가리키고 떼면 바뀜. 평소에는 가처럼 조준점 아래 작은 표시')
    x, y, w, h = 14, 46, 400, 250
    cx, cy = scene(c, x, y, w, h, seed=12)
    glass(c, x, y, x + w, y + h, (0, 0, 0, 70))
    R, n = 72, len(BAG)
    hov = 2
    for i, (k, nm, cnt) in enumerate(BAG):
        ang = -math.pi / 2 + i * 2 * math.pi / n
        ix, iy = cx + R * math.cos(ang), cy + R * math.sin(ang)
        on = i == hov
        glass(c, ix - 15, iy - 15, ix + 15, iy + 15, ((90, 66, 30, 235) if on else (20, 16, 12, 200)), r=4,
              outline=(GOLD_HI if on else GOLD_LO) + (255,), width=1.0 if on else .5)
        M.paste_px(c, tex(k), ix - 11, iy - 12, 22)
        c.text(ix + 13, iy + 6, str(cnt), 5.0, (255, 255, 255), anchor='ra')
        if i == SEL:
            c.text(ix, iy - 23, '지금', 4.8, (140, 220, 140), anchor='ma')
    # 가운데: 가리킨 화살
    glass(c, cx - 34, cy - 12, cx + 34, cy + 12, (16, 12, 9, 220), r=6)
    c.text(cx, cy - 8.5, BAG[hov][1], 6.6, GOLD_HI, bold=True, anchor='ma')
    c.text(cx, cy + 1.5, '%d발 · 떼면 바뀜' % BAG[hov][2], 5.0, CREAM, anchor='ma')
    # 마우스 방향 선
    ang = -math.pi / 2 + hov * 2 * math.pi / n
    for t in range(6):
        r0 = 16 + t * 6
        glass(c, cx + r0 * math.cos(ang) - .8, cy + r0 * math.sin(ang) - .8, cx + r0 * math.cos(ang) + .8, cy + r0 * math.sin(ang) + .8, (255, 255, 255, 120 + t * 20))
    hotbar(c, x + w / 2 - 90, y + h - 24)
    px0 = x + w + 12
    c.text(px0, y + 4, '바꾸는 법', 8.4, GOLD_HI, bold=True)
    for i, t in enumerate(['Z 를 누르고 있기: 바퀴가 열림', '마우스로 가리키고 Z 를 떼면 바뀜', 'Z 를 짧게 톡: 다음 화살 (가와 같음)',
                           '바퀴가 열린 동안 시점은 멈춤', '활 · 쇠뇌를 들 때만']):
        c.text(px0, y + 20 + i * 11, '· ' + t, 6.0, CREAM)
    c.text(px0, y + 82, '좋은 점', 8.0, GOLD_HI, bold=True)
    for i, t in enumerate(['종류가 많아도 한 번에 고름', '가진 화살과 개수를 한눈에']):
        c.text(px0, y + 96 + i * 11, '· ' + t, 6.0, CREAM)
    c.text(px0, y + 126, '아쉬운 점', 8.0, GOLD_HI, bold=True)
    for i, t in enumerate(['고르는 동안 조준을 놓침', '셰이더 · 다른 모드의 바퀴(주문 바퀴 등)와', '  모양이 비슷해 헷갈릴 수 있음']):
        c.text(px0, y + 140 + i * 11, '· ' + t, 6.0, CREAM)
    notes(c, ['세 시안 모두 같음: 고른 화살이 가방 어디에 있든 활 · 쇠뇌가 그것부터 쏨 · 다 쓰면 가방의 다음 화살로 · 고른 것은 접속을 끊어도 기억',
              '왼손에 든 화살보다도 고른 화살이 먼저 · 고른 화살이 없으면 바닐라처럼 (왼손 → 가방 앞 칸부터)'])
    return c


# ---------------------------------------------------------------- 다 · 핫바 옆 화살통 줄

def img_strip():
    c = sheet('화살 바꿔 쏘기 · 시안 다 — 핫바 옆 화살통 줄',
              '활 · 쇠뇌를 들면 핫바 오른쪽에 가방의 화살 종류가 한 줄로 (고른 것에 금빛 테). Z = 다음, Shift + Z = 앞, 웅크린 채 휠로도 넘김')
    x, y, w, h = 14, 46, 400, 250
    cx, cy = scene(c, x, y, w, h, seed=21)
    hx, hy = x + w / 2 - 120, y + h - 24
    hotbar(c, hx, hy)
    # 화살통 줄 (핫바 오른쪽)
    sx = hx + 9 * 20 + 8
    sz = 16
    glass(c, sx - 3, hy - 3, sx + 6 * (sz + 2) + 1, hy + sz + 9, (20, 16, 12, 190), r=2)
    for i, (k, nm, cnt) in enumerate(BAG[:6]):
        bx = sx + i * (sz + 2)
        on = i == SEL
        c.rect(bx, hy, bx + sz, hy + sz, fill=((96, 70, 34, 255) if on else (52, 40, 28, 255)), r=1)
        c.rect(bx, hy, bx + sz, hy + sz, outline=(GOLD_HI if on else GOLD_LO) + (255,), width=1.0 if on else .4, r=1)
        M.paste_px(c, tex(k), bx + 1.5, hy + 1.5, sz - 3)
        c.text(bx + sz - .5, hy + sz - 6.5, str(cnt), 4.4, (255, 255, 255), anchor='ra')
    c.text(sx + SEL * (sz + 2) + sz / 2, hy + sz + 1.5, '▲', 4.6, GOLD_HI, anchor='ma')
    c.text(sx + 6 * (sz + 2) + 4, hy + 4, '+1', 5.0, DIM)
    label(c, sx + SEL * (sz + 2) + sz / 2, hy - 13, '불꽃 화살', 5.8, (255, 214, 150))
    px0 = x + w + 12
    c.text(px0, y + 4, '바꾸는 법', 8.4, GOLD_HI, bold=True)
    for i, t in enumerate(['Z: 다음 · Shift + Z: 앞', '웅크린 채 마우스 휠: 넘김 (핫바는 그대로)', '줄에는 가방의 화살 종류가 차례로 (6칸,', '  더 있으면 +n)', '활 · 쇠뇌를 들 때만']):
        c.text(px0, y + 20 + i * 11, '· ' + t, 6.0, CREAM)
    c.text(px0, y + 82, '좋은 점', 8.0, GOLD_HI, bold=True)
    for i, t in enumerate(['가진 화살이 늘 보임', '조준점 둘레가 깨끗함']):
        c.text(px0, y + 96 + i * 11, '· ' + t, 6.0, CREAM)
    c.text(px0, y + 126, '아쉬운 점', 8.0, GOLD_HI, bold=True)
    for i, t in enumerate(['눈을 화면 아래로 내려야 확인', '왼손 칸 · 다른 모드의 핫바 옆 표시와', '  자리가 겹칠 수 있음 (자리 옮기기 가능)']):
        c.text(px0, y + 140 + i * 11, '· ' + t, 6.0, CREAM)
    notes(c, ['세 시안 모두 같음: 고른 화살이 가방 어디에 있든 활 · 쇠뇌가 그것부터 쏨 · 다 쓰면 가방의 다음 화살로 · 고른 것은 접속을 끊어도 기억',
              '왼손에 든 화살보다도 고른 화살이 먼저 · 고른 화살이 없으면 바닐라처럼 (왼손 → 가방 앞 칸부터)'])
    return c


def main():
    os.makedirs(OUT, exist_ok=True)
    img_cross().im.save(os.path.join(OUT, 'q1_1_cross.png'))
    img_wheel().im.save(os.path.join(OUT, 'q1_2_wheel.png'))
    img_strip().im.save(os.path.join(OUT, 'q1_3_strip.png'))
    print('ok', OUT)


if __name__ == '__main__':
    main()


# ================================================================ q2: 지금 쏠 화살 표시 (12-08 15:23 「조준점 아래 표시를 거슬리지 않는 다른 디자인 · 위치 설정」)

def hud_scene(c, title, sub, seed):
    x, y, w, h = 14, 46, 400, 250
    cx, cy = scene(c, x, y, w, h, seed=seed)
    hx, hy = x + w / 2 - 90, y + h - 24
    hotbar(c, hx, hy)
    return x, y, w, h, hx, hy


def side_notes(c, x, y, rows):
    yy = y
    for head, lines in rows:
        c.text(x, yy, head, 8.0, GOLD_HI, bold=True)
        yy += 14
        for t in lines:
            c.text(x, yy, '· ' + t, 6.0, CREAM)
            yy += 11
        yy += 6


COMMON2 = ['세 시안 모두: /rtshop hud (HUD 편집)에서 끌어 옮기고 크기 · 보임을 바꿈 · 활 · 쇠뇌를 들 때만 보임 · 바꾸면 이름이 1.5초',
           '조준점 둘레에는 아무것도 그리지 않음 (바퀴는 Z 를 누르고 있을 때만)']


def img_hud_slot():
    c = sheet('지금 쏠 화살 표시 · 시안 가 — 핫바 옆 화살통 칸', '핫바 오른쪽 끝에 칸 하나: 지금 쏠 화살과 남은 수 (마인크래프트 칸 모양). 처음 자리 = 핫바 오른쪽, HUD 편집에서 옮김')
    x, y, w, h, hx, hy = hud_scene(c, '', '', 31)
    sx = hx + 9 * 20 + 6
    M.mc_slot(c, sx, hy, 19)
    c.rect(sx - 1.5, hy - 1.5, sx + 20.5, hy + 20.5, outline=GOLD_HI + (255,), width=.7)
    M.paste_px(c, tex('fire'), sx + 2, hy + 2, 15)
    c.text(sx + 18, hy + 11, '32', 5.2, (255, 255, 255), anchor='ra')
    label(c, sx + 10, hy - 13, '불꽃 화살', 5.6, (255, 214, 150))
    side_notes(c, x + w + 12, y + 4, [('보이는 것', ['칸 하나 (지금 쏠 화살 · 남은 수)', '분열 화살은 칸 귀퉁이에 ↔ / ↕', '고른 화살이 없으면 실제로 나갈 화살을', '  흐리게']),
                                     ('좋은 점', ['핫바와 같은 모양이라 눈에 익음', '시선을 크게 옮기지 않음']),
                                     ('아쉬운 점', ['핫바 옆에 다른 모드 표시가 있으면', '  겹칠 수 있음 → 옮기면 됨'])])
    notes(c, COMMON2)
    return c


def img_hud_icon():
    c = sheet('지금 쏠 화살 표시 · 시안 나 — 테 없는 작은 아이콘', '칸 없이 화살 그림과 숫자만, 70% 투명. 처음 자리 = 핫바 오른쪽 (칸 없이). 바꾸는 순간만 또렷하게')
    x, y, w, h, hx, hy = hud_scene(c, '', '', 37)
    ix, iy = hx + 9 * 20 + 8, hy + 1
    im = tex('fire').copy(); px = im.load()
    for i in range(16):
        for j in range(16):
            r, g, b, al = px[i, j]; px[i, j] = (r, g, b, int(al * .72))
    M.paste_px(c, im, ix, iy, 16)
    c.text(ix + 17, iy + 6, '32', 5.6, (255, 255, 255), a=190)
    c.text(ix + 8, iy - 9, '불꽃 화살', 5.2, (255, 214, 150), anchor='ma', a=200)
    side_notes(c, x + w + 12, y + 4, [('보이는 것', ['화살 그림 + 남은 수만 (테 · 바탕 없음)', '평소 70% 투명, 바꾸면 1.5초 또렷']),
                                     ('좋은 점', ['가장 덜 가림']),
                                     ('아쉬운 점', ['밝은 하늘 · 눈 위에서는 잘 안 보일 수', '  있음 (그림자 글씨)'])])
    notes(c, COMMON2)
    return c


def img_hud_draw():
    c = sheet('지금 쏠 화살 표시 · 시안 다 — 당기는 동안만', '평소에는 숨고, 활을 당기거나 화살을 바꿀 때만 손 쪽(활 그림 옆)에 나타났다가 1초 뒤 사라짐. 자리는 HUD 편집에서')
    x, y, w, h, hx, hy = hud_scene(c, '', '', 35)
    ix, iy = x + w - 150, y + h - 92
    glass(c, ix - 4, iy - 4, ix + 44, iy + 22, (16, 12, 9, 150), r=4)
    M.paste_px(c, tex('fire'), ix, iy, 18)
    c.text(ix + 20, iy + 3, '불꽃', 5.6, (255, 214, 150))
    c.text(ix + 20, iy + 11, '32발', 5.0, CREAM)
    c.text(ix + 20, iy - 14, '당기는 중', 4.8, DIM)
    side_notes(c, x + w + 12, y + 4, [('보이는 것', ['평소에는 아무것도 없음', '활을 당기는 동안 · 바꾼 뒤 1초: 화살 · 수', '처음 자리 = 손에 든 활 옆']),
                                     ('좋은 점', ['평소 화면이 가장 깨끗함']),
                                     ('아쉬운 점', ['쏘기 전에 무엇이 나갈지 미리 보려면', '  활을 당겨 봐야 함'])])
    notes(c, COMMON2)
    return c


def main2():
    out = OUT if len(sys.argv) > 1 else 'docs/design/q2'
    os.makedirs(out, exist_ok=True)
    img_hud_slot().im.save(os.path.join(out, 'q2_1_slot.png'))
    img_hud_icon().im.save(os.path.join(out, 'q2_2_icon.png'))
    img_hud_draw().im.save(os.path.join(out, 'q2_3_draw.png'))
    print('ok', out)


# ================================================================ q3: 나를 바탕으로 다듬은 표시 (12-08 15:41 「단점을 보완하고 더 발전 · 핫바 우측은 피하기」)

def halo_icon(c, kind, x, y, size=16, alpha=1.0, count='32', count_col=(255, 255, 255), mark=None, ring=None, faint=False):
    """뒤판(은은한 둥근 그림자) + 그림 + 테두리 글씨 숫자 + 작은 표시."""
    from PIL import ImageDraw, ImageFilter
    layer = Image.new('RGBA', c.im.size, (0, 0, 0, 0))
    d = ImageDraw.Draw(layer)
    cx, cy, r = x + size / 2, y + size / 2, size * 0.78
    d.ellipse([S(cx - r), S(cy - r), S(cx + r), S(cy + r)], fill=(0, 0, 0, int(120 * alpha)))
    layer = layer.filter(ImageFilter.GaussianBlur(S(2.2)))
    c.over(layer)
    im = tex(kind).copy()
    if alpha < 1.0 or faint:
        px = im.load()
        for i in range(16):
            for j in range(16):
                rr, gg, bb, al = px[i, j]
                px[i, j] = (rr, gg, bb, int(al * (alpha if not faint else 0.45)))
    M.paste_px(c, im, x, y, size)
    if ring is not None:
        # 불꽃 화살 대기: 시계 방향으로 차는 금빛 테
        from PIL import ImageDraw as D2
        lay = Image.new('RGBA', c.im.size, (0, 0, 0, 0)); dd = D2.Draw(lay)
        box = [S(cx - r + 1), S(cy - r + 1), S(cx + r - 1), S(cy + r - 1)]
        dd.arc(box, -90, -90 + 360 * ring, fill=(255, 214, 110, 255), width=S(1.1))
        dd.arc(box, -90 + 360 * ring, 270, fill=(255, 255, 255, 60), width=S(1.1))
        c.over(lay)
    if count:
        for ox, oy in ((-.5, 0), (.5, 0), (0, -.5), (0, .5)):
            c.text(x + size + 1 + ox, y + size - 7 + oy, count, 5.4, (0, 0, 0), shadow=False)
        c.text(x + size + 1, y + size - 7, count, 5.4, count_col, shadow=False)
    if mark:
        for ox, oy in ((-.4, 0), (.4, 0), (0, -.4), (0, .4)):
            c.text(x - 1 + ox, y - 3 + oy, mark, 5.0, (0, 0, 0), shadow=False)
        c.text(x - 1, y - 3, mark, 5.0, (255, 230, 160), shadow=False)


def img_icon_plus():
    c = sheet('지금 쏠 화살 표시 · 시안 나 다듬음 — 뒤판 · 테두리 글씨 · 상태 표시 · 핫바 왼쪽 바깥',
              '나(테 없는 작은 아이콘)를 바탕으로: 밝은 하늘 · 눈 위에서도 보이게 은은한 둥근 뒤판과 테두리 글씨, 처음 자리는 왼손 칸보다 더 왼쪽 (핫바 오른쪽은 비움)')
    x, y, w, h = 14, 46, 360, 250
    bg = world(w, h, seed=41)
    # 밝은 눈밭 느낌: 아래쪽을 밝게
    layer = Image.new('RGBA', c.im.size, (0, 0, 0, 0))
    layer.paste(bg.resize((S(w), S(h))).convert('RGBA'), (S(x), S(y)))
    c.over(layer)
    glass(c, x, y + h * .62, x + w, y + h, (236, 240, 244, 200))
    cx, cy = x + w / 2, y + h / 2
    c.rect(cx - 5, cy - .6, cx + 5, cy + .6, fill=(255, 255, 255, 255)); c.rect(cx - .6, cy - 5, cx + .6, cy + 5, fill=(255, 255, 255, 255))
    hx, hy = x + w / 2 - 90, y + h - 24
    hotbar(c, hx, hy)
    # 왼손 칸 (빈 칸)
    M.mc_slot(c, hx - 26, hy, 19)
    # 표시: 왼손 칸보다 왼쪽
    ix, iy = hx - 26 - 30, hy + 1
    halo_icon(c, 'fire', ix, iy, 17, 1.0, '32')
    label(c, ix + 8, iy - 13, '불꽃 화살', 5.4, (255, 214, 150))
    c.text(ix - 6, iy + 21, '처음 자리', 4.6, (60, 50, 40), shadow=False)
    # 오른쪽: 상태 여섯
    px0, py0 = x + w + 14, y + 2
    c.text(px0, py0, '상태', 8.4, GOLD_HI, bold=True)
    cells = [('평소 (70%)', dict(kind='fire', alpha=.7, count='32')),
             ('바꾸는 순간 (앞 · 다음이 흐리게 1초)', dict(kind='frost', alpha=1.0, count='24')),
             ('당기는 동안 (또렷 + 촉이 빛남)', dict(kind='fire', alpha=1.0, count='32', mark='●')),
             ('적을 때 (8발 아래 주황 · 0 이면 빨강)', dict(kind='pierce', alpha=1.0, count='5', count_col=(255, 170, 70))),
             ('분열 · 세로 (↕) / 가로 (↔)', dict(kind='split', alpha=1.0, count='12', mark='↕')),
             ('최초의 불꽃: 대기 중 금빛 테가 참', dict(kind='holy', alpha=1.0, count='', ring=.62))]
    for i, (t, kw) in enumerate(cells):
        cy2 = py0 + 18 + i * 34
        c.rect(px0 - 2, cy2 - 3, px0 + 228, cy2 + 27, fill=(70, 96, 120, 255), r=2)
        k = kw.pop('kind')
        if i == 1:
            halo_icon(c, 'fire', px0 + 2, cy2 + 5, 12, 1.0, '', faint=True)
            halo_icon(c, 'pierce', px0 + 34, cy2 + 5, 12, 1.0, '', faint=True)
            halo_icon(c, k, px0 + 15, cy2 + 2, 17, **kw)
        else:
            halo_icon(c, k, px0 + 8, cy2 + 2, 17, **kw)
        c.text(px0 + 58, cy2 + 8, t, 5.8, CREAM)
    notes(c, ['/rtshop hud 에서: 끌어 옮기기 · 크기 · 평소 진하기(40 / 70 / 100%) · 숨기기 · 처음 자리로. 활 · 쇠뇌를 들 때만 보임',
              '조준점 둘레에는 Z 를 누르고 있을 때의 바퀴만'])
    return c


def main3():
    out = 'docs/design/q3'
    os.makedirs(out, exist_ok=True)
    img_icon_plus().im.save(os.path.join(out, 'q3_1_icon_plus.png'))
    print('ok', out)
