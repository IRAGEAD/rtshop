#!/usr/bin/env python3
"""효과 화살 (메모 46 「효과가 있는 여러 화살 · 사거나 만들기」) — 아이템 그림 시안 세 가지 + 종류 표.
python3 tools/gen_arrow_mock.py [나가는 폴더]  →  a1_0_list.png · a1_1_color.png · a1_2_heads.png · a1_3_glow.png
그림은 실제 16x16 아이템 그림으로 그린다 (고르면 그대로 모드의 그림이 된다: 나가는 폴더/tex/<시안>/<이름>.png).
"""
import os, sys
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from gen_party_mock import C, S, sheet, GOLD, GOLD_HI, GOLD_LO, CREAM, DIM, INK  # noqa: E402
from PIL import Image  # noqa: E402

OUT = sys.argv[1] if len(sys.argv) > 1 else 'docs/design/a1'

# ------------------------------------------------------------------ 종류 (이름, 효과, 만들기, 값, 열리는 장)
KINDS = [
    ('fire', '불꽃 화살', '맞으면 4초 동안 불탐 (물에 들어가면 꺼짐)', '화살 4 + 블레이즈 가루 1 → 4', 12, '1장'),
    ('frost', '서리 화살', '3초 동안 느림 II + 몸이 얼어 떨림 · 불을 끔', '화살 4 + 눈덩이 2 + 얼음 1 → 4', 12, '1장'),
    ('holy', '축복 화살', '언데드(좀비 · 해골 · 위더)에게 피해 +50%', '화살 4 + 금 조각 1 → 4', 20, '2장'),
    ('pierce', '관통 화살', '적을 3마리까지 꿰뚫고 방어를 절반 무시', '화살 4 + 철 조각 2 → 4', 20, '2장'),
    ('blast', '폭발 화살', '맞은 자리에 작은 폭발 (반경 2.5 · 피해 6) · 블록은 그대로', '화살 2 + 화약 2 + 모래 1 → 2', 40, '3장'),
    ('storm', '번개 화살', '맞은 자리에 번개 (피해 8 + 불) · 하늘이 막히면 전기 피해 5', '화살 2 + 피뢰침 1 → 2', 60, '4장'),
]

# 머리 (1 밝음 · 2 가운데 · 3 어두움) · 깃 (위 · 아래) · 꾸밈 (4 · 5)
PAL = {
    'fire':   dict(h=[(255, 226, 120), (246, 146, 44), (190, 62, 30)], f=[(224, 70, 48), (150, 36, 30)], a=[(255, 236, 110), (244, 104, 36)]),
    'frost':  dict(h=[(244, 252, 255), (156, 214, 242), (78, 146, 206)], f=[(236, 248, 255), (150, 200, 232)], a=[(255, 255, 255), (168, 232, 252)]),
    'holy':   dict(h=[(255, 246, 170), (234, 194, 72), (164, 116, 30)], f=[(252, 250, 236), (222, 196, 120)], a=[(255, 255, 228), (250, 214, 96)]),
    'pierce': dict(h=[(238, 242, 246), (170, 180, 192), (98, 108, 122)], f=[(120, 126, 136), (74, 78, 88)], a=[(255, 255, 255), (196, 206, 218)]),
    'blast':  dict(h=[(156, 156, 166), (88, 88, 96), (52, 52, 58)], f=[(64, 60, 60), (178, 44, 40)], a=[(255, 222, 90), (220, 52, 44)]),
    'storm':  dict(h=[(255, 252, 176), (240, 208, 64), (172, 128, 28)], f=[(176, 136, 244), (112, 78, 196)], a=[(255, 255, 170), (140, 232, 255)]),
}
GLOW = {'fire': (255, 118, 36), 'frost': (110, 214, 255), 'holy': (255, 226, 96), 'pierce': (226, 234, 244),
        'blast': (255, 64, 56), 'storm': (184, 128, 255)}
WOOD_L, WOOD_D, NOCK = (176, 130, 76), (110, 78, 40), (88, 62, 32)
IRON = [(226, 226, 230), (172, 172, 178), (104, 104, 112)]
WHITE_F = [(244, 244, 240), (196, 196, 196)]

SHAFT_L = [(11, 4), (10, 5), (9, 6), (8, 7), (7, 8), (6, 9), (5, 10), (4, 11), (3, 12)]
SHAFT_D = [(11, 5), (10, 6), (9, 7), (8, 8), (7, 9), (6, 10)]
VANE_U = [(3, 10), (4, 10), (2, 11), (3, 11), (1, 12), (2, 12)]
VANE_D = [(5, 11), (5, 12), (4, 12), (4, 13), (3, 13), (3, 14)]
NOCKS = [(2, 13), (1, 14)]
# 머리: 끝 (14,1) 의 모서리 세모 (미늘 (10,1) · (14,5)) — 화살대 줄 (x + y = 15) 을 축으로 좌우 같음
HEAD = {(10, 1): 3, (11, 1): 2, (12, 1): 1, (13, 1): 1, (14, 1): 1,
        (11, 2): 3, (12, 2): 2, (13, 2): 1, (14, 2): 1,
        (12, 3): 3, (13, 3): 2, (14, 3): 2,
        (13, 4): 3, (14, 4): 2,
        (14, 5): 3}


def new():
    return Image.new('RGBA', (16, 16), (0, 0, 0, 0))


def put(im, pts, col):
    for x, y in pts:
        if 0 <= x < 16 and 0 <= y < 16:
            im.putpixel((x, y), tuple(col) + (255,) if len(col) == 3 else tuple(col))


def body(im, fl):
    put(im, SHAFT_L, WOOD_L); put(im, SHAFT_D, WOOD_D); put(im, NOCKS, NOCK)
    put(im, VANE_U, fl[0]); put(im, VANE_D, fl[1])


def head(im, pal, cells=None):
    for (x, y), t in (cells or HEAD).items():
        put(im, [(x, y)], pal[t - 1])


# ---------------------------------------------------------------- 시안 가 · 색 머리 + 색 깃 (바닐라 화살의 결)

def tex_color(k):
    im = new(); p = PAL[k]
    body(im, p['f']); head(im, p['h'])
    return im


# ---------------------------------------------------------------- 시안 나 · 머리 모양으로 구분 (깃은 모두 흰색)

def tex_heads(k):
    im = new(); p = PAL[k]; a4, a5 = p['a']
    body(im, WHITE_F)
    if k == 'fire':
        head(im, p['h'])
        put(im, [(11, 0), (15, 3)], a5); put(im, [(13, 0), (15, 1), (9, 2)], a4)
    elif k == 'frost':
        head(im, p['h'])
        put(im, [(15, 0)], a4); put(im, [(12, 0), (15, 3), (9, 1)], a5); put(im, [(8, 5)], a4)
    elif k == 'holy':
        head(im, p['h'])
        put(im, [(15, 0)], a4)
        put(im, [(7, 1), (6, 2), (8, 2), (7, 3)], a5); put(im, [(7, 2)], a4)
    elif k == 'pierce':   # 길고 가는 송곳 머리
        cells = {(15, 0): 1, (14, 1): 1, (13, 2): 2, (12, 3): 2,
                 (13, 1): 2, (12, 2): 3, (14, 2): 2, (13, 3): 3, (11, 3): 3, (12, 4): 3}
        head(im, p['h'], cells)
    elif k == 'blast':    # 둥근 폭탄 머리 + 붉은 띠 + 심지 불꽃
        disk = [(12, 1), (13, 1), (11, 2), (12, 2), (13, 2), (14, 2), (11, 3), (12, 3), (13, 3), (14, 3), (12, 4), (13, 4)]
        put(im, disk, p['h'][2]); put(im, [(13, 2), (12, 1)], p['h'][1]); put(im, [(12, 2)], p['h'][0])
        put(im, [(11, 2), (12, 3), (13, 4)], a5)
        put(im, [(14, 1)], (96, 70, 44)); put(im, [(15, 0)], a4)
    elif k == 'storm':    # 갈지자 번개 머리
        head(im, p['h'])
        put(im, [(15, 0), (11, 0), (15, 4)], a4); put(im, [(9, 1), (10, 0), (15, 3), (16, 0)], a5)
    return im


# ---------------------------------------------------------------- 시안 다 · 쇠 머리 + 빛 테두리

def tex_glow(k):
    im = new(); p = PAL[k]
    body(im, WHITE_F); head(im, IRON)
    glow = GLOW[k]
    solid = {(x, y) for x in range(16) for y in range(16) if im.getpixel((x, y))[3] > 0}
    ring = set()
    for x, y in solid:
        for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            q = (x + dx, y + dy)
            if q not in solid and 0 <= q[0] < 16 and 0 <= q[1] < 16:
                ring.add(q)
    put(im, sorted(ring), tuple(glow) + (200,))
    put(im, [(15, 0)], p['a'][0])
    return im


STYLES = [
    ('a1_1_color', 'color', tex_color, '시안 가 — 색 머리 + 색 깃 (바닐라 화살과 같은 결)',
     '모양은 바닐라 화살 그대로, 머리와 깃의 색으로 구분. 가방 · 핫바에서 가장 덜 튐 (바닐라 · 다른 모드 화살과 잘 섞임)'),
    ('a1_2_heads', 'heads', tex_heads, '시안 나 — 머리 모양으로 구분 (깃은 모두 흰색)',
     '불꽃 · 서리 결정 · 금빛 십자 · 송곳 · 폭탄 · 번개처럼 머리 모양이 저마다 다름. 작게 보아도 어떤 화살인지 바로 알아봄'),
    ('a1_3_glow', 'glow', tex_glow, '시안 다 — 쇠 머리 + 빛 테두리',
     '화살은 모두 같은 쇠 화살, 둘레의 옅은 빛 색으로 구분 (마법이 걸린 화살 느낌). 색이 비슷한 둘(축복 · 번개)은 헷갈릴 수 있음'),
]


def paste_px(c, im, x, y, size):
    big = im.resize((S(size), S(size)), Image.NEAREST)
    layer = Image.new('RGBA', c.im.size, (0, 0, 0, 0)); layer.paste(big, (S(x), S(y)), big)
    c.over(layer)


def mc_slot(c, x, y, sz):
    c.rect(x, y, x + sz, y + sz, fill=(139, 139, 139, 255))
    c.rect(x, y, x + sz, y + sz * .06, fill=(55, 55, 55, 255)); c.rect(x, y, x + sz * .06, y + sz, fill=(55, 55, 55, 255))
    c.rect(x, y + sz * .94, x + sz, y + sz, fill=(255, 255, 255, 255)); c.rect(x + sz * .94, y, x + sz, y + sz, fill=(255, 255, 255, 255))


def img_style(name, key, fn):
    W, H = 640, 300
    title, sub = [(t, s) for n, k, f, t, s in STYLES if n == name][0]
    c = sheet(W, H, '효과 화살 그림 · ' + title, sub)
    texs = {k: fn(k) for k, *_ in KINDS}
    os.makedirs(os.path.join(OUT, 'tex', key), exist_ok=True)
    for k, im in texs.items():
        im.save(os.path.join(OUT, 'tex', key, k + '_arrow.png'))
    # 큰 그림 (16칸 x 6배)
    sz, gap, x0, y0 = 80, 20, 22, 52
    for i, (k, nm, eff, craft, price, ch) in enumerate(KINDS):
        x = x0 + i * (sz + gap)
        c.rect(x - 4, y0 - 4, x + sz + 4, y0 + sz + 4, fill=(32, 24, 18, 255), r=2)
        c.rect(x - 4, y0 - 4, x + sz + 4, y0 + sz + 4, outline=GOLD_LO + (255,), width=.6, r=2)
        paste_px(c, texs[k], x, y0, sz)
        c.text(x + sz / 2, y0 + sz + 9, nm, 7.4, GOLD_HI, bold=True, anchor='ma')
        c.text(x + sz / 2, y0 + sz + 20, '%d G · %s부터' % (price, ch), 5.6, DIM, anchor='ma')
    # 실제 크기: 마인크래프트 핫바 (GUI 크기 2 = 32px, 3 = 48px 에 해당하는 크기)
    hy = 196
    c.text(22, hy, '실제 크기 — 핫바 (화면 크기 2 · 3) 와 바닐라 화살 · 분광 화살 옆에서', 6.6, CREAM)
    van = vanilla_like()
    for row, (sz2, yy) in enumerate(((20, hy + 14), (28, hy + 42))):
        for j in range(9):
            x = 22 + j * (sz2 + 1)
            mc_slot(c, x, yy, sz2)
            src = None
            if j < 6:
                src = texs[KINDS[j][0]]
            elif j == 6:
                src = van[0]
            elif j == 7:
                src = van[1]
            if src is not None:
                paste_px(c, src, x + sz2 * .1, yy + sz2 * .1, sz2 * .8)
                if j < 6:
                    c.text(x + sz2 * .95, yy + sz2 * .62, '16', sz2 * .26, (255, 255, 255), anchor='ra')
    # 쏜 모습 (날아가는 화살은 머리 색의 꼬리 빛을 남김)
    fx, fy = 360, hy + 14
    c.text(fx, hy, '날아갈 때 — 머리 색의 옅은 빛 줄 (모든 시안 같음)', 6.6, CREAM)
    c.rect(fx, fy, fx + 258, fy + 56, fill=(96, 140, 190, 255), r=1.5)
    c.rect(fx, fy + 40, fx + 258, fy + 56, fill=(86, 130, 60, 255))
    for i, (k, *_r) in enumerate(KINDS):
        ax, ay = fx + 26 + i * 40, fy + 8 + (i % 2) * 8
        col = PAL[k]['h'][1]
        for t in range(9):
            d = 9 - t
            c.rect(ax + 2 - d * 2.2, ay + 13 + d * 2.2, ax + 4 - d * 2.2, ay + 15 + d * 2.2, fill=tuple(col) + (30 + t * 22,))
        paste_px(c, texs[k], ax, ay, 18)
    return c


def vanilla_like():
    """비교용 (바닐라 화살 · 분광 화살과 비슷한 색의 우리 그림 — 바닐라 그림을 옮기지 않음)."""
    a = new(); body(a, [(236, 236, 232), (190, 190, 190)]); head(a, [(206, 206, 210), (150, 150, 156), (96, 96, 102)])
    b = new(); body(b, [(250, 236, 140), (214, 186, 70)]); head(b, [(255, 246, 170), (238, 206, 80), (170, 130, 40)])
    return a, b


def img_list():
    W, H = 640, 300
    c = sheet(W, H, '효과 화살 — 종류 · 값 (추천안)', '사거나(장비 상인 「소모품」, 그 장부터) 만들기(조합대, 처음부터). 무한 인챈트로는 줄지 않는 것은 바닐라 화살뿐 — 효과 화살은 쏠 때마다 듦')
    tex = {k: tex_color(k) for k, *_ in KINDS}
    cols = [(22, '화살'), (122, '효과'), (392, '만들기'), (548, '값'), (590, '열림')]
    y = 50
    for x, t in cols:
        c.text(x, y, t, 6.4, GOLD_HI, bold=True)
    c.rect(18, y + 11, W - 18, y + 11.5, fill=GOLD_LO + (255,))
    for i, (k, nm, eff, craft, price, ch) in enumerate(KINDS):
        ry = y + 16 + i * 26
        if i % 2 == 0:
            c.rect(18, ry - 2, W - 18, ry + 22, fill=(34, 26, 19, 255))
        paste_px(c, tex[k], 24, ry, 20)
        c.text(48, ry + 6, nm, 7, CREAM, bold=True)
        c.text(122, ry + 6, eff, 6, CREAM)
        c.text(392, ry + 6, craft, 5.8, DIM)
        c.text(548, ry + 6, '%d G' % price, 6.4, GOLD_HI)
        c.text(590, ry + 6, ch, 6.2, CREAM)
    ny = y + 16 + 6 * 26 + 6
    c.text(22, ny, '바닐라 화살도: 화살 5 G · 분광 화살 50 G (그대로) + 물약 화살 다섯(독 · 느림 · 약화 · 고통 · 치유) 각 25 G 를 장비 상인에서 팔고,', 5.8, DIM)
    c.text(22, ny + 10, '만들기는 바닐라 그대로 (잔류형 물약 + 화살 8). 보스에게는 불꽃 · 서리의 효과가 짧게(절반), 번개는 마을 · 남의 땅에서 번개 없이 피해만.', 5.8, DIM)
    c.text(22, ny + 20, '값은 화살 5 G 기준: 한 판(화살 64발)에 불꽃 768 G · 번개 3,840 G. 상점에 되팔면 산 값의 절반.', 5.8, DIM)
    return c


def main():
    os.makedirs(OUT, exist_ok=True)
    img_list().im.save(os.path.join(OUT, 'a1_0_list.png'))
    for name, key, fn, *_ in STYLES:
        img_style(name, key, fn).im.save(os.path.join(OUT, name + '.png'))
    print('ok', OUT)


if __name__ == '__main__':
    main()
