#!/usr/bin/env python3
"""M-36 파티 화면 · 윤곽 · 핑 시안 (고르기용 그림).
python3 tools/gen_party_mock.py [나가는 폴더]  →  party_1_hud.png · party_2_screen.png · party_3_outline_ping.png
"""
import math, sys, os
import numpy as np
from PIL import Image, ImageDraw, ImageFont, ImageFilter, ImageChops

K = 3
OUT = sys.argv[1] if len(sys.argv) > 1 else 'docs/design/m36'
SANS = '/usr/share/fonts/opentype/noto/NotoSansCJK-%s.ttc'
SERIF = '/usr/share/fonts/opentype/noto/NotoSerifCJK-Bold.ttc'
_fc = {}


def F(sz, bold=False, serif=False):
    k = (sz, bold, serif)
    if k not in _fc:
        _fc[k] = ImageFont.truetype(SERIF if serif else SANS % ('Bold' if bold else 'Regular'), int(round(sz * K)), index=1)
    return _fc[k]


def S(v):
    return int(round(v * K))


GOLD = (214, 172, 84); GOLD_HI = (246, 220, 150); GOLD_LO = (120, 88, 36)
CREAM = (242, 230, 200); DIM = (168, 152, 124); INK = (34, 23, 15); INK2 = (52, 37, 24)
RED = (226, 74, 58); GREEN = (96, 206, 112); YEL = (236, 196, 70)
MEMBER = [(255, 196, 84), (110, 200, 255), (150, 232, 130), (240, 130, 190), (190, 150, 255), (255, 150, 90)]
FACES = [((224, 172, 132), (74, 46, 26)), ((240, 196, 160), (210, 170, 70)), ((180, 126, 90), (30, 26, 28)), ((236, 190, 150), (150, 60, 40)), ((214, 160, 120), (230, 230, 236))]


class C:
    def __init__(s, w, h, bg=None):
        s.w, s.h = w, h
        s.im = (bg.resize((S(w), S(h))) if bg is not None else Image.new('RGB', (S(w), S(h)), (20, 16, 14))).convert('RGBA')
        s.d = ImageDraw.Draw(s.im, 'RGBA')

    def over(s, layer):
        s.im = Image.alpha_composite(s.im, layer); s.d = ImageDraw.Draw(s.im, 'RGBA')

    def rect(s, x0, y0, x1, y1, fill=None, outline=None, width=1, r=0):
        box = [S(x0), S(y0), S(x1) - 1, S(y1) - 1]
        if r: s.d.rounded_rectangle(box, radius=S(r), fill=fill, outline=outline, width=S(width) if outline else 0)
        else: s.d.rectangle(box, fill=fill, outline=outline, width=S(width) if outline else 0)

    def text(s, x, y, t, sz=7, col=CREAM, bold=False, serif=False, anchor='la', shadow=True, a=255):
        f = F(sz, bold, serif)
        if shadow: s.d.text((S(x) + max(1, S(.5)), S(y) + max(1, S(.5))), t, font=f, fill=(0, 0, 0, int(a * .7)), anchor=anchor)
        s.d.text((S(x), S(y)), t, font=f, fill=tuple(col[:3]) + (a,), anchor=anchor)

    def tw(s, t, sz=7, bold=False, serif=False):
        return F(sz, bold, serif).getlength(t) / K

    def panel(s, x0, y0, x1, y1, a=224, trim=True, r=0):
        """퀘스트 HUD 와 같은 결: 짙은 갈색 판 + 가는 금 테 (재봉 자국 · 모서리 장식 없음)"""
        s.rect(x0, y0, x1, y1, fill=INK + (a,), r=r)
        if trim:
            s.rect(x0, y0, x1, y1, outline=GOLD + (255,), width=.7, r=r)
            s.rect(x0 + 1.4, y0 + 1.4, x1 - 1.4, y1 - 1.4, outline=GOLD_LO + (150,), width=.34, r=max(0, r - 1))

    def bar(s, x, y, w, h, f, col=None, back=(60, 20, 16)):
        s.rect(x, y, x + w, y + h, fill=back + (255,))
        if col is None: col = GREEN if f > .5 else (YEL if f > .25 else RED)
        if f > 0:
            s.rect(x, y, x + max(1, w * f), y + h, fill=col + (255,))
            s.rect(x, y, x + max(1, w * f), y + max(.34, h * .3), fill=tuple(min(255, int(c * 1.25 + 20)) for c in col) + (255,))

    def face(s, x, y, size, idx, dim=False, ring=None):
        skin, hair = FACES[idx % len(FACES)]
        if dim: skin, hair = tuple(int(sum(skin) / 3 * .7) for _ in range(3)), tuple(int(sum(hair) / 3 * .7) for _ in range(3))
        u = size / 8
        px = lambda cx, cy, w, h, c: s.rect(x + cx * u, y + cy * u, x + (cx + w) * u, y + (cy + h) * u, fill=tuple(c) + (255,))
        px(0, 0, 8, 8, skin); px(0, 0, 8, 2, hair); px(0, 2, 1, 2 + idx % 2, hair); px(7, 2, 1, 2 + idx % 2, hair)
        eye = (250, 250, 250) if not dim else (150, 150, 150); iris = (60, 80, 160) if not dim else (70, 70, 70)
        px(1, 4, 2, 1, eye); px(5, 4, 2, 1, eye); px(2, 4, 1, 1, iris); px(5, 4, 1, 1, iris)
        px(3, 6, 2, 1, tuple(int(c * .7) for c in skin))
        if ring is not None: s.rect(x - .8, y - .8, x + size + .8, y + size + .8, outline=tuple(ring) + (255,), width=.8)

    def star(s, cx, cy, r, col=GOLD_HI):
        pts = []
        for i in range(10):
            a = -math.pi / 2 + i * math.pi / 5; rr = r if i % 2 == 0 else r * .45
            pts.append((S(cx + math.cos(a) * rr), S(cy + math.sin(a) * rr)))
        s.d.polygon(pts, fill=tuple(col) + (255,))

    def diamond(s, cx, cy, r, fill, outline=None, width=.6):
        pts = [(S(cx), S(cy - r)), (S(cx + r * .78), S(cy)), (S(cx), S(cy + r)), (S(cx - r * .78), S(cy))]
        s.d.polygon(pts, fill=fill)
        if outline: s.d.line(pts + [pts[0]], fill=outline, width=max(1, S(width)))

    def arrow(s, cx, cy, ang, r, col):
        a = math.radians(ang)
        p = lambda da, rr: (S(cx + math.cos(a + da) * rr), S(cy + math.sin(a + da) * rr))
        s.d.polygon([p(0, r), p(2.5, r * .8), p(math.pi, r * .25), p(-2.5, r * .8)], fill=tuple(col) + (255,))


def world(w, h, seed=3, dusk=False, wall=None):
    """그럴듯한 게임 화면 배경 (흐린 하늘 · 먼 산 · 풀밭)"""
    rng = np.random.default_rng(seed); W, H = w * 2, h * 2
    yy, xx = np.mgrid[0:H, 0:W].astype(np.float32)
    top = np.array((84, 132, 196) if not dusk else (46, 52, 96), np.float32); bot = np.array((176, 208, 232) if not dusk else (214, 130, 92), np.float32)
    t = np.clip(yy / (H * .62), 0, 1)[..., None]; arr = top * (1 - t) + bot * t
    for (base, amp, col, sd) in ((.50, .07, (92, 124, 132), 1), (.57, .05, (62, 98, 84), 2)):
        r2 = np.random.default_rng(seed + sd); xs = np.arange(W)
        ridge = base * H + sum(np.sin(xs / W * math.pi * f + r2.random() * 6) * amp * H / (i + 1) for i, f in enumerate((2, 5, 11)))
        m = (yy > ridge[None, :])[..., None]; arr = np.where(m, np.array(col, np.float32) * (1 if not dusk else .62), arr)
    g0 = np.array((104, 150, 70) if not dusk else (58, 84, 52), np.float32); g1 = np.array((70, 112, 48) if not dusk else (38, 56, 38), np.float32)
    hz = H * .64; gm = (yy > hz)[..., None]; gt = np.clip((yy - hz) / (H - hz), 0, 1)[..., None]
    cell = 6 + gt[..., 0] * 22; chk = ((np.floor(xx / cell) + np.floor((yy - hz) / (cell * .5))) % 2)[..., None]
    arr = np.where(gm, (g0 * (1 - gt) + g1 * gt) * (1 + (chk - .5) * .10), arr)
    arr += rng.normal(0, 2.0, (H, W, 1))
    im = Image.fromarray(np.clip(arr, 0, 255).astype(np.uint8)).resize((w, h), Image.BILINEAR)
    return im


def figure(c, x, y, s, idx, armor=None, pose=0):
    """네모 인물 (발끝 기준 x, y · 키 = 32*s). 윤곽용 마스크도 돌려준다."""
    skin, hair = FACES[idx % len(FACES)]; body = armor or [(60, 110, 170), (150, 60, 50), (70, 130, 80), (110, 80, 150), (170, 140, 70)][idx % 5]
    legs = tuple(int(v * .55) for v in body); m = Image.new('L', c.im.size, 0); md = ImageDraw.Draw(m)
    def bx(x0, y0, x1, y1, col):
        box = [S(x + x0 * s), S(y - y1 * s), S(x + x1 * s) - 1, S(y - y0 * s) - 1]
        c.d.rectangle(box, fill=tuple(col) + (255,)); md.rectangle(box, fill=255)
    bx(-4, 0, 0, 12, legs); bx(0, 0, 4, 12, tuple(int(v * .85) for v in legs))
    bx(-4, 12, 4, 24, body); bx(-8, 12 + pose, -4, 24, tuple(int(v * .8) for v in body)); bx(4, 12, 8, 24 - pose, tuple(int(v * .8) for v in body))
    bx(-4, 24, 4, 32, skin); bx(-4, 30, 4, 32, hair)
    bx(-2.2, 27, -1, 28, (40, 50, 110)); bx(1, 27, 2.2, 28, (40, 50, 110))
    return m


def outline(c, mask, col, width=1.0, glow=True, a=255):
    big = mask.filter(ImageFilter.MaxFilter(2 * S(width) + 1)); edge = ImageChops.subtract(big, mask)
    if glow:
        g = big.filter(ImageFilter.GaussianBlur(S(1.6))).point(lambda q: int(q * .5))
        c.over(Image.merge('RGBA', [Image.new('L', mask.size, v) for v in col] + [ImageChops.subtract(g, mask)]))
    c.over(Image.merge('RGBA', [Image.new('L', mask.size, v) for v in col] + [edge.point(lambda q: int(q * a / 255))]))


def caption(c, x, y, title, lines, w=None):
    c.text(x, y, title, 10, GOLD_HI, bold=True)
    for i, l in enumerate(lines): c.text(x, y + 14 + i * 9.5, l, 6.6, CREAM)


MEM = [  # 이름, 직업, 체력, 최대, 상태, 거리, 방향
    ('Aria_K', '마법사 · 요리사', 14, 20, 'leader', 12, -40),
    ('도토리묵', '탱커 · 광부', 26, 28, 'ok', 48, 60),
    ('Rowan', '궁수 · 어부', 4, 20, 'low', 7, 170),
    ('민트초코', '검사 · 농부', 0, 20, 'down', 23, -120),
    ('Haneul', '전사', 20, 20, 'off', 0, 0),
]


def hud_a(c, x, y):
    """가 · 명패형"""
    c.text(x + 1, y - 10, '파티 5 / 12', 6.4, GOLD_HI, bold=True)
    for i, (n, job, hp, mx, st, dist, ang) in enumerate(MEM):
        ry = y + i * 25; off = st == 'off'; col = MEMBER[i]
        c.panel(x, ry, x + 104, ry + 22, a=214)
        c.rect(x + .7, ry + .7, x + 2.6, ry + 21.3, fill=(col if not off else (90, 84, 76)) + (255,))
        c.face(x + 5.5, ry + 3, 16, i, dim=off or st == 'down', ring=GOLD_LO)
        if st == 'leader': c.star(x + 6.2, ry + 3.8, 3.4)
        c.text(x + 25, ry + 1.8, n, 6.6, CREAM if not off else DIM, bold=True)
        if off: c.text(x + 25, ry + 12, '접속 안 함', 5.4, DIM)
        elif st == 'down': c.text(x + 25, ry + 12, '쓰러짐', 5.6, RED, bold=True); c.text(x + 101, ry + 12, '%d칸' % dist, 5.4, DIM, anchor='ra')
        else:
            c.bar(x + 25, ry + 13.2, 52, 3.6, hp / mx); c.text(x + 79.5, ry + 10.6, '%d' % hp, 5.6, CREAM if hp / mx > .25 else RED, bold=True)
        if not off and st != 'down':
            c.arrow(x + 97, ry + 6.2, ang, 3.2, col); c.text(x + 101, ry + 12, '%d칸' % dist, 5.0, DIM, anchor='ra')


def hud_b(c, x, y):
    """나 · 띠형"""
    n_on = len(MEM); h = 12 + n_on * 13.5
    c.panel(x, y - 12, x + 84, y - 12 + h, a=206)
    c.text(x + 4, y - 10.4, '파티', 6.2, GOLD_HI, bold=True); c.text(x + 80, y - 10.2, '5 / 12', 5.6, DIM, anchor='ra')
    c.rect(x + 3, y - 1.2, x + 81, y - .8, fill=GOLD_LO + (200,))
    for i, (n, job, hp, mx, st, dist, ang) in enumerate(MEM):
        ry = y + 1 + i * 13.5; off = st == 'off'; col = MEMBER[i]
        c.diamond(x + 6, ry + 4, 2.6, (col if not off else (90, 84, 76)) + (255,))
        if st == 'leader': c.star(x + 78, ry + 3.6, 2.8)
        c.text(x + 11, ry - .6, n, 6.0, CREAM if not off else DIM, bold=st == 'leader')
        if off: c.rect(x + 11, ry + 8.6, x + 80, ry + 10.2, fill=(60, 54, 48, 255))
        elif st == 'down': c.rect(x + 11, ry + 8.6, x + 80, ry + 10.2, fill=(60, 20, 16, 255)); c.text(x + 80 - (0 if st != 'leader' else 8), ry - .2, '쓰러짐', 5.2, RED, anchor='ra')
        else: c.bar(x + 11, ry + 8.6, 69, 1.8, hp / mx)


def ring(c, cx, cy, r, f, col, w=1.6):
    box = [S(cx - r), S(cy - r), S(cx + r), S(cy + r)]
    c.d.ellipse(box, outline=(50, 22, 18, 255), width=S(w))
    if f > 0: c.d.arc(box, -90, -90 + 360 * f, fill=tuple(col) + (255,), width=S(w))


def hud_c(c, x, y):
    """다 · 원형 문장형"""
    for i, (n, job, hp, mx, st, dist, ang) in enumerate(MEM):
        cy = y + 8 + i * 27; cx = x + 12; off = st == 'off'; col = MEMBER[i]; f = hp / mx
        c.d.ellipse([S(cx - 11), S(cy - 11), S(cx + 11), S(cy + 11)], fill=INK + (235,))
        m = Image.new('L', c.im.size, 0); ImageDraw.Draw(m).ellipse([S(cx - 8), S(cy - 8), S(cx + 8), S(cy + 8)], fill=255)
        tmp = C(c.w, c.h); tmp.im = Image.new('RGBA', c.im.size, (0, 0, 0, 0)); tmp.d = ImageDraw.Draw(tmp.im, 'RGBA'); tmp.face(cx - 8, cy - 8, 16, i, dim=off or st == 'down')
        tmp.im.putalpha(ImageChops.multiply(tmp.im.getchannel('A'), m)); c.over(tmp.im)
        ring(c, cx, cy, 10.2, 0 if off else f, GREEN if f > .5 else (YEL if f > .25 else RED))
        c.d.ellipse([S(cx - 11.6), S(cy - 11.6), S(cx + 11.6), S(cy + 11.6)], outline=(GOLD if not off else (96, 88, 76)) + (255,), width=max(1, S(.6)))
        c.diamond(cx + 8.6, cy + 8.2, 3.0, (col if not off else (90, 84, 76)) + (255,), outline=INK + (255,))
        if st == 'leader': c.star(cx - 8.4, cy - 8.4, 3.6)
        c.text(x + 27, cy - 8.4, n, 6.4, CREAM if not off else DIM, bold=True)
        if off: c.text(x + 27, cy + .6, '접속 안 함', 5.2, DIM)
        elif st == 'down': c.text(x + 27, cy + .6, '쓰러짐 · %d칸' % dist, 5.4, RED, bold=True)
        else: c.text(x + 27, cy + .6, '♥ %d   %d칸' % (hp, dist), 5.4, CREAM if f > .25 else RED)


def sheet(w, h, title, sub):
    c = C(w, h); c.rect(0, 0, w, h, fill=(24, 18, 14, 255))
    c.text(14, 9, title, 13, GOLD_HI, serif=True); c.text(14, 28, sub, 6.8, DIM)
    c.rect(14, 40, w - 14, 40.5, fill=GOLD_LO + (255,))
    return c


def img_hud():
    W, H = 640, 300; c = sheet(W, H, 'M-36 ① 파티 HUD (화면 왼쪽의 파티원 목록)', '세 가지 모두: 재봉 자국 · 모서리 장식 없이 짙은 갈색 판 + 가는 금 테 · 파티원마다 고유 색(윤곽 · 핑과 같은 색) · HUD 편집 화면에서 자리 옮기기')
    names = [('가 · 명패형', ['얼굴 · 이름 · 체력 숫자 · 방향과 거리', '정보가 가장 많음 (한 사람 22px)'], hud_a), ('나 · 띠형', ['이름 + 가는 체력 줄만', '화면을 가장 덜 가림 (한 사람 13px)'], hud_b), ('다 · 원형 문장형', ['둥근 초상 둘레가 체력 고리', '판 없이 떠 있어 가장 가벼워 보임'], hud_c)]
    for i, (t, lines, fn) in enumerate(names):
        x0 = 14 + i * 206; bg = world(196 * 2, 196 * 2, seed=4 + i, dusk=i == 1)
        c.im.paste(bg.resize((S(196), S(196))), (S(x0), S(48))); c.d = ImageDraw.Draw(c.im, 'RGBA')
        c.rect(x0, 48, x0 + 196, 244, outline=GOLD_LO + (255,), width=.5)
        fn(c, x0 + 6, 48 + (30 if fn is not hud_c else 22))
        caption(c, x0 + 2, 250, t, lines)
    return c.im.convert('RGB')


def button(c, x0, y0, x1, y1, t, kind='n', sz=6.2):
    fill = {'n': (64, 46, 30), 'p': (112, 80, 34), 'd': (96, 36, 30), 'off': (44, 36, 30)}[kind]
    c.rect(x0, y0, x1, y1, fill=fill + (255,), r=1.2); c.rect(x0, y0, x1, y1, outline=(GOLD if kind != 'off' else GOLD_LO) + (255,), width=.5, r=1.2)
    c.text((x0 + x1) / 2, (y0 + y1) / 2 - .4, t, sz, CREAM if kind != 'off' else DIM, anchor='mm', bold=kind == 'p')


def toggle(c, x, y, on, label):
    c.rect(x, y, x + 13, y + 7, fill=((88, 150, 84) if on else (70, 60, 52)) + (255,), r=3.5)
    c.d.ellipse([S(x + (7 if on else 1)), S(y + 1), S(x + (12 if on else 6)), S(y + 6)], fill=CREAM + (255,))
    c.text(x + 16, y - 1.2, label, 6.0, CREAM)


def member_rows(c, x0, y0, w, compact=False):
    for i, (n, job, hp, mx, st, dist, ang) in enumerate(MEM):
        ry = y0 + i * 24; off = st == 'off'; col = MEMBER[i]
        c.rect(x0, ry, x0 + w, ry + 21.5, fill=(INK2 if i % 2 == 0 else (44, 31, 20)) + (255,), r=1.2)
        c.rect(x0, ry, x0 + 2, ry + 21.5, fill=(col if not off else (90, 84, 76)) + (255,))
        c.face(x0 + 6, ry + 2.8, 16, i, dim=off, ring=GOLD_LO)
        if st == 'leader': c.star(x0 + 6.6, ry + 3.4, 3.4)
        c.text(x0 + 27, ry + 1.4, n, 6.8, CREAM if not off else DIM, bold=True)
        c.text(x0 + 27, ry + 11.4, job if not off else '접속 안 함', 5.4, DIM)
        if not off:
            bx = x0 + (92 if not compact else 84)
            if st == 'down': c.text(bx, ry + 1.6, '쓰러짐', 6, RED, bold=True)
            elif compact: c.bar(bx, ry + 4.4, 38, 4, hp / mx); c.text(bx + 41, ry + 2.2, '%d' % hp, 5.4, CREAM)
            else: c.bar(bx, ry + 4.4, 44, 4, hp / mx); c.text(bx + 47, ry + 2.2, '%d / %d' % (hp, mx), 5.4, CREAM)
            c.text(bx, ry + 11.4, ['성 · 12칸', '동쪽 광산 · 48칸', '성 · 7칸', '성 · 23칸'][i], 5.4, DIM)
        if not compact and i > 0:
            button(c, x0 + w - 62, ry + 5, x0 + w - 34, ry + 16, '파티장', 'n', 5.4); button(c, x0 + w - 31, ry + 5, x0 + w - 3, ry + 16, '내보내기', 'd', 5.4)
        if compact and i > 0: button(c, x0 + w - 16, ry + 5.4, x0 + w - 3, ry + 16, '⋯', 'n', 7)


def screen_a(c, x, y):
    """가 · 한 장 명부"""
    w, h = 268, 200; c.panel(x, y, x + w, y + h, a=246, r=2)
    c.text(x + w / 2, y + 6, '파티', 11, GOLD_HI, serif=True, anchor='ma'); c.text(x + w - 8, y + 9, '5 / 12', 6.4, DIM, anchor='ra')
    c.rect(x + 8, y + 23, x + w - 8, y + 23.5, fill=GOLD_LO + (255,))
    member_rows(c, x + 8, y + 28, w - 16)
    c.rect(x + 8, y + 150, x + w - 8, y + 150.5, fill=GOLD_LO + (255,))
    toggle(c, x + 10, y + 156, True, '파티원 윤곽'); toggle(c, x + 82, y + 156, True, '핑 받기'); toggle(c, x + 140, y + 156, True, '파티 HUD'); toggle(c, x + 204, y + 156, False, '아군 공격')
    button(c, x + 8, y + 174, x + 88, y + 191, '+ 초대하기', 'p', 7); button(c, x + 92, y + 174, x + 156, y + 191, '파티 대화', 'n', 6.6); button(c, x + w - 72, y + 174, x + w - 8, y + 191, '파티 나가기', 'd', 6.6)


def screen_b(c, x, y):
    """나 · 두 장 (명부 + 초대)"""
    w, h = 172, 200; c.panel(x, y, x + w, y + h, a=246, r=2)
    c.text(x + 8, y + 5, '파티', 11, GOLD_HI, serif=True); c.text(x + w - 8, y + 9, '5 / 12', 6.4, DIM, anchor='ra')
    c.rect(x + 8, y + 23, x + w - 8, y + 23.5, fill=GOLD_LO + (255,))
    member_rows(c, x + 8, y + 28, w - 16, compact=True)
    toggle(c, x + 10, y + 156, True, '윤곽'); toggle(c, x + 58, y + 156, True, '핑'); toggle(c, x + 100, y + 156, True, 'HUD')
    button(c, x + 8, y + 174, x + 80, y + 191, '파티 대화', 'n', 6.6); button(c, x + w - 72, y + 174, x + w - 8, y + 191, '파티 나가기', 'd', 6.6)
    x2 = x + w + 4; w2 = 118; c.panel(x2, y, x2 + w2, y + h, a=246, r=2)
    c.text(x2 + 8, y + 5, '초대', 11, GOLD_HI, serif=True)
    c.rect(x2 + 8, y + 23, x2 + w2 - 8, y + 23.5, fill=GOLD_LO + (255,))
    c.rect(x2 + 8, y + 28, x2 + w2 - 8, y + 40, fill=(22, 15, 10, 255), r=1.2); c.rect(x2 + 8, y + 28, x2 + w2 - 8, y + 40, outline=GOLD_LO + (255,), width=.4, r=1.2)
    c.text(x2 + 12, y + 29.4, '이름 찾기…', 6, DIM)
    for i, (n, near) in enumerate((('Sora_', '가까이 4칸'), ('김철수', '가까이 9칸'), ('Vesta', '베스탈리아'), ('루나', '지옥'), ('Kai', '초대 보냄 · 42초'))):
        ry = y + 45 + i * 20
        c.rect(x2 + 8, ry, x2 + w2 - 8, ry + 17.5, fill=(INK2 if i % 2 == 0 else (44, 31, 20)) + (255,), r=1.2)
        c.face(x2 + 11, ry + 2.8, 12, i + 2, ring=GOLD_LO); c.text(x2 + 27, ry + .6, n, 6.2, CREAM, bold=True); c.text(x2 + 27, ry + 9, near, 5, DIM)
        button(c, x2 + w2 - 34, ry + 3.6, x2 + w2 - 11, ry + 14, '초대' if i < 4 else '취소', 'p' if i < 4 else 'off', 5.6)
    c.text(x2 + 8, y + 150, '받은 초대', 6.2, GOLD_HI, bold=True)
    c.rect(x2 + 8, y + 161, x2 + w2 - 8, y + 191, fill=INK2 + (255,), r=1.2)
    c.text(x2 + 12, y + 162.6, 'Dev 의 파티 (3명)', 5.8, CREAM); button(c, x2 + 12, y + 174, x2 + 50, y + 187, '수락', 'p', 6); button(c, x2 + 54, y + 174, x2 + 92, y + 187, '거절', 'n', 6)


def img_screen():
    W, H = 640, 318; c = sheet(W, H, 'M-36 ② 파티 화면 (키 하나로 여는 창 — 지금은 /party 명령뿐)', '명령어 없이 초대 · 수락 · 파티장 넘기기 · 내보내기 · 나가기. 직업 · 체력 · 있는 곳을 한눈에. 설정 줄에서 윤곽 · 핑 · HUD 켜고 끄기')
    bg = world(640, 240, seed=9, dusk=True).filter(ImageFilter.GaussianBlur(3)).point(lambda q: int(q * .45))
    c.im.paste(bg.resize((S(612), S(214))), (S(14), S(48))); c.d = ImageDraw.Draw(c.im, 'RGBA')
    screen_a(c, 22, 55); screen_b(c, 322, 55)
    caption(c, 22, 268, '가 · 한 장 명부', ['창 하나에 모두. 줄마다 [파티장] [내보내기] 단추', '초대는 [+ 초대하기] 를 누르면 접속자 목록이 뜸'])
    caption(c, 322, 268, '나 · 두 장 (명부 + 초대)', ['왼쪽 명부 · 오른쪽에 접속자 목록과 받은 초대가 늘 보임', '파티원 줄의 ⋯ 를 누르면 파티장 넘기기 · 내보내기'])
    return c.im.convert('RGB')


def pin(c, x, y, col, kind, label, dist, big=1.0):
    r = 6.5 * big
    glow = Image.new('RGBA', c.im.size, (0, 0, 0, 0)); gd = ImageDraw.Draw(glow); gd.ellipse([S(x - r * 1.9), S(y - r * 1.9), S(x + r * 1.9), S(y + r * 1.9)], fill=tuple(col) + (90,))
    c.over(glow.filter(ImageFilter.GaussianBlur(S(3))))
    c.d.line([(S(x), S(y + r)), (S(x), S(y + r + 9 * big))], fill=tuple(col) + (200,), width=max(1, S(.7)))
    c.diamond(x, y, r, INK + (240,), outline=tuple(col) + (255,), width=.9)
    if kind == 'go': c.arrow(x, y + .4, 90, r * .55, col)
    elif kind == 'danger': c.text(x, y - .6, '!', 8 * big, col, bold=True, anchor='mm', shadow=False)
    elif kind == 'help': c.text(x, y - .4, '+', 8.5 * big, col, bold=True, anchor='mm', shadow=False)
    elif kind == 'loot': c.diamond(x, y, r * .42, tuple(col) + (255,))
    else: c.d.ellipse([S(x - r * .28), S(y - r * .28), S(x + r * .28), S(y + r * .28)], fill=tuple(col) + (255,))
    if label: c.text(x, y - r - 9.5, label, 5.8, CREAM, bold=True, anchor='ma'); c.text(x, y + r + 10 * big, '%d칸' % dist, 5.2, tuple(col), anchor='ma')


def scene(c, x0, y0, w, h, per_member, wallhack=True, seed=5):
    bg = world(w * 2, h * 2, seed=seed)
    c.im.paste(bg.resize((S(w), S(h))), (S(x0), S(y0))); c.d = ImageDraw.Draw(c.im, 'RGBA')
    gy = y0 + h * .86
    # 돌벽
    wx0, wx1, wy0 = x0 + w * .50, x0 + w * .86, gy - 62
    party_col = (120, 220, 255)
    spots = [(x0 + w * .16, gy + 2, 1.5, 0, True), (x0 + w * .36, gy - 6, 1.15, 1, True), (x0 + w * .64, gy - 10, .95, 2, False), (x0 + w * .93, gy - 12, .8, 3, True)]
    masks = []
    for (fx, fy, s, i, vis) in spots:
        if not vis: masks.append((figure(c, fx, fy, s, i), i, False))
    for bx in range(int(wx0), int(wx1), 12):
        for by in range(int(wy0), int(gy) + 2, 8):
            sh = 150 + ((bx * 7 + by * 13) % 5) * 7
            c.rect(bx + (6 if (by // 8) % 2 else 0) - 6, by, bx + (6 if (by // 8) % 2 else 0) + 6, by + 8, fill=(sh - 30, sh - 28, sh - 22, 255), outline=(84, 84, 90, 255), width=.3)
    for (fx, fy, s, i, vis) in spots:
        if vis: masks.append((figure(c, fx, fy, s, i, pose=2 if i == 0 else 0), i, True))
    # 파티원이 아닌 사람 (윤곽 없음)
    figure(c, x0 + w * .27, gy - 14, .7, 4, armor=(120, 120, 120))
    for (m, i, vis) in masks:
        col = MEMBER[i + 1] if per_member else party_col
        if vis: outline(c, m, col, .8)
        elif wallhack:
            outline(c, m, col, .8, glow=False, a=235)
            fill = Image.merge('RGBA', [Image.new('L', m.size, v) for v in col] + [m.point(lambda q: int(q * .22))]); c.over(fill)
    for (fx, fy, s, i, vis) in spots:
        n = MEM[i + 1][0] if i + 1 < len(MEM) else 'Sora_'
        c.text(fx, fy - 32 * s - 9, n, 5.6, (MEMBER[i + 1] if per_member else CREAM), bold=True, anchor='ma')
    c.rect(x0, y0, x0 + w, y0 + h, outline=GOLD_LO + (255,), width=.5)


def wheel(c, cx, cy, R=34):
    for i, (t, col, kind) in enumerate((('여기로', MEMBER[1], 'go'), ('위험', RED, 'danger'), ('도와줘', GREEN, 'help'), ('전리품', GOLD_HI, 'loot'))):
        a0 = -135 + i * 90; sel = i == 1
        box = [S(cx - R), S(cy - R), S(cx + R), S(cy + R)]
        c.d.pieslice(box, a0 + 2, a0 + 88, fill=((70, 50, 30, 245) if sel else INK + (230,)), outline=(GOLD_HI if sel else GOLD_LO) + (255,), width=max(1, S(.6)))
    c.d.ellipse([S(cx - 11), S(cy - 11), S(cx + 11), S(cy + 11)], fill=(24, 18, 14, 255), outline=GOLD + (255,), width=max(1, S(.6)))
    for i, (t, col, kind) in enumerate((('여기로', MEMBER[1], 'go'), ('위험', RED, 'danger'), ('도와줘', GREEN, 'help'), ('전리품', GOLD_HI, 'loot'))):
        a = math.radians(-90 + i * 90); px, py = cx + math.cos(a) * R * .64, cy + math.sin(a) * R * .64
        pin(c, px, py - 3, col, kind, None, 0, big=.62); c.text(px, py + 5.5, t, 5.6, CREAM, bold=i == 1, anchor='ma')


def img_outline():
    W, H = 640, 438; c = sheet(W, H, 'M-36 ③ 파티원 윤곽 · ④ 핑', '윤곽 = 파티원에게만 보이는 테두리 (다른 사람 · 몹에게는 보이지 않음). 핑 = 바라보는 곳을 파티원에게 알리는 표시')
    c.text(14, 46, '③ 윤곽', 9, GOLD_HI, bold=True)
    scene(c, 14, 60, 200, 118, per_member=False, wallhack=True, seed=5); scene(c, 220, 60, 200, 118, per_member=True, wallhack=True, seed=6); scene(c, 426, 60, 200, 118, per_member=True, wallhack=False, seed=7)
    caption(c, 16, 182, '가 · 한 색 (하늘빛)', ['모든 파티원이 같은 색, 벽 너머도 보임', '단순하고 눈에 잘 띔'])
    caption(c, 222, 182, '나 · 사람마다 고유 색', ['HUD · 핑과 같은 색이라 누가 누군지 바로 앎', '벽 너머도 보임 (옅게 채워짐)'])
    caption(c, 428, 182, '다 · 고유 색, 보일 때만', ['벽 뒤에서는 이름표만 (위치가 덜 드러남)', '화면이 가장 차분함'])
    c.rect(14, 222, W - 14, 222.5, fill=GOLD_LO + (255,))
    c.text(14, 228, '④ 핑', 9, GOLD_HI, bold=True)
    # 가: 한 가지 핑
    bg = world(400, 236, seed=11); c.im.paste(bg.resize((S(200), S(118))), (S(14), S(242))); c.d = ImageDraw.Draw(c.im, 'RGBA'); c.rect(14, 242, 214, 360, outline=GOLD_LO + (255,), width=.5)
    pin(c, 120, 300, MEMBER[1], 'dot', '도토리묵', 34)
    pin(c, 60, 318, MEMBER[2], 'dot', 'Rowan', 12, big=1.25)
    c.text(114, 248, '도토리묵 님이 핑을 찍었습니다', 5.6, CREAM, anchor='ma')
    # 나: 네 가지 핑 + 바퀴
    bg = world(400, 236, seed=12); c.im.paste(bg.resize((S(200), S(118))), (S(220), S(242))); c.d = ImageDraw.Draw(c.im, 'RGBA'); c.rect(220, 242, 420, 360, outline=GOLD_LO + (255,), width=.5)
    pin(c, 252, 312, MEMBER[1], 'go', '도토리묵', 34); pin(c, 300, 292, RED, 'danger', 'Rowan', 58, big=.9); pin(c, 395, 308, GOLD_HI, 'loot', 'Aria_K', 21)
    wheel(c, 345, 316, 32)
    # 다: 대상 핑 (몹 · 블록)
    bg = world(400, 236, seed=13, dusk=True); c.im.paste(bg.resize((S(200), S(118))), (S(426), S(242))); c.d = ImageDraw.Draw(c.im, 'RGBA'); c.rect(426, 242, 626, 360, outline=GOLD_LO + (255,), width=.5)
    m = figure(c, 500, 346, 1.25, 2, armor=(70, 96, 60)); outline(c, m, RED, .9)
    pin(c, 500, 276, RED, 'danger', 'Rowan · 좀비', 9, big=.85)
    c.rect(566, 322, 590, 346, fill=(132, 96, 52, 255), outline=(60, 40, 20, 255), width=.6); c.rect(566, 331, 590, 334, fill=(60, 40, 20, 255)); c.rect(576, 329, 580, 336, fill=(200, 200, 204, 255))
    c.rect(564.5, 320.5, 591.5, 347.5, outline=GOLD_HI + (255,), width=.9)
    pin(c, 578, 300, GOLD_HI, 'loot', 'Aria_K · 상자', 15, big=.85)
    caption(c, 16, 364, '가 · 한 가지 핑', ['키(기본: 마우스 휠 누르기)를 누르면 바라보는 곳에 표시', '찍은 사람의 색 · 이름 · 거리, 8초 뒤 사라짐'])
    caption(c, 222, 364, '나 · 네 가지 핑 (바퀴)', ['짧게 누르면 「여기로」, 꾹 누르면 바퀴에서 고름', '여기로 · 위험 · 도와줘 · 전리품 (색 · 무늬 · 소리가 다름)'])
    caption(c, 428, 364, '다 · 나 + 대상 핑', ['몹을 보고 찍으면 그 몹에 윤곽 + 따라다니는 표시', '상자 · 광석 같은 블록은 테두리가 빛남'])
    c.text(14, 412, '공통: 핑은 파티원에게만 보이고, 화면 밖이면 화면 가장자리에 방향 화살표 · 지도 모드(M)에도 잠깐 표시 · 도배 막기(3초에 2번) · 설정에서 끄기', 6.2, DIM)
    return c.im.convert('RGB')


if __name__ == '__main__':
    os.makedirs(OUT, exist_ok=True)
    for name, fn in (('party_1_hud', img_hud), ('party_2_screen', img_screen), ('party_3_outline_ping', img_outline)):
        im = fn(); im.save(os.path.join(OUT, name + '.png')); print(name, im.size)
