#!/usr/bin/env python3
"""12-09 18:41 「1인칭 당김은 새로 만들어줘」 — 최초의 불꽃 (태양 시안) 을 1인칭으로 당길 때의 모습, 고르기용 넷 (반쯤 · 다 당김).

python3 tools/gen_first_flame_mock2.py  →  docs/design/ff/ff_5_draw2.png
조준점 앞 (가운데) 은 어느 것이든 비운다 (18:05 「너무 앞을 가림」).
"""
import math
import os
import sys

import numpy as np

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import gen_first_flame_mock as G  # noqa: E402
from gen_party_mock import S, GOLD_HI, CREAM, DIM  # noqa: E402

PAL = G.PALETTE['sun']


def fp_scene(w, h, seed=9):
    """해 질 녘 들판 + 1인칭으로 끝까지 당긴 활 (오른손): 팔 · 휜 활대 · 당긴 줄 · 조준점 쪽을 가리키는 화살."""
    bg = G.bg_scene(w, h, seed=seed, dusk=True, dim=0.72)
    H, W = bg.shape[:2]
    yy, xx = np.mgrid[0:H, 0:W].astype(np.float32)

    def poly(pts, col):
        from matplotlib.path import Path
        p = Path([(S(x), S(y)) for x, y in pts])
        m = p.contains_points(np.stack([xx.ravel(), yy.ravel()], 1)).reshape(H, W)
        bg[m] = np.array(col, np.float32) / 255.0

    def thick(pts, wd, col):
        for (x0, y0), (x1, y1) in zip(pts, pts[1:]):
            dx, dy = x1 - x0, y1 - y0
            L = math.hypot(dx, dy) or 1
            nx, ny = -dy / L * wd / 2, dx / L * wd / 2
            poly([(x0 + nx, y0 + ny), (x1 + nx, y1 + ny), (x1 - nx, y1 - ny), (x0 - nx, y0 - ny)], col)

    grip = (w * 0.80, h * 0.70)
    # 활대 (위 끝 → 손잡이 → 아래 끝), 왼쪽으로 휨
    limb = []
    for i in range(25):
        t = i / 24
        y = h * 0.16 + t * (h * 1.12 - h * 0.16)
        x = w * 0.80 - math.sin(t * math.pi) * w * 0.07 + (t - 0.5) * w * 0.05
        limb.append((x, y))
    thick(limb, 4.2, (92, 60, 30))
    thick(limb, 2.6, (128, 86, 44))
    # 당긴 줄: 위 끝 → 깃 (손 쪽 뒤) → 아래 끝
    nock = (w * 0.90, h * 0.80)
    thick([limb[0], nock, limb[-1]], 0.7, (214, 210, 200))
    # 화살대 · 촉 (조준점 쪽으로, 가운데에는 닿지 않음)
    tip = (w * 0.615, h * 0.585)
    thick([nock, tip], 1.6, (214, 188, 140))
    dx, dy = tip[0] - nock[0], tip[1] - nock[1]
    L = math.hypot(dx, dy)
    ux, uy = dx / L, dy / L
    poly([(tip[0] + ux * 6, tip[1] + uy * 6), (tip[0] - uy * 2.6, tip[1] + ux * 2.6), (tip[0] + uy * 2.6, tip[1] - ux * 2.6)], (168, 176, 188))
    # 깃
    poly([(nock[0], nock[1]), (nock[0] - ux * 9 - uy * 3, nock[1] - uy * 9 + ux * 3), (nock[0] - ux * 12, nock[1] - uy * 12)], (236, 236, 236))
    # 팔 (화면 오른쪽 아래에서)
    poly([(w * 0.86, h * 1.02), (w * 1.0, h * 1.02), (w * 0.97, h * 0.74), (w * 0.86, h * 0.70)], (214, 160, 120))
    poly([(w * 0.86, h * 0.70), (w * 0.97, h * 0.74), (w * 0.955, h * 0.79), (w * 0.865, h * 0.755)], (190, 138, 100))
    return bg, grip, tip, nock


def edge_glow(bg, w, h, power, bottom_only=True):
    H, W = bg.shape[:2]
    yy, xx = np.mgrid[0:H, 0:W].astype(np.float32)
    yn = yy / H
    hgt = 0.16 + 0.14 * power
    g = np.clip((yn - (1 - hgt)) / hgt, 0, 1) ** 1.8
    if not bottom_only:
        xn = np.abs(xx / W - 0.5) * 2
        g = np.maximum(g, np.clip((xn - 0.82) / 0.18, 0, 1) ** 2 * 0.6)
    glow = g[..., None] * np.array((1.0, 0.72, 0.28), np.float32) * (0.35 + 0.55 * power)
    return 1 - (1 - bg) * np.exp(-glow)


def opt_orb(fx, bg, w, h, grip, tip, nock, p, rng):
    """가 · 활에 맺히는 작은 해: 손잡이 앞에 작은 해가 맺혀 당길수록 커짐 · 활대에 아지랑이 불티 · 다 당기면 작은 빛 고리."""
    ox, oy = grip[0] - 7, grip[1] - 4
    r = 2.5 + 4.5 * p
    fx.dot(ox, oy, (255, 226, 150), r * 1.6, 0.9)
    fx.dot(ox, oy, (255, 252, 236), r * 0.5, 2.2)
    for k in range(10):
        a = k * math.pi / 5 + 0.3
        fx.line(ox + math.cos(a) * r * 0.9, oy + math.sin(a) * r * 0.9, ox + math.cos(a) * r * 1.9, oy + math.sin(a) * r * 1.9, (255, 214, 130), 0.35, 0.8)
    for i in range(int(20 + 40 * p)):
        t = rng.random()
        y = h * 0.16 + t * (h * 1.12 - h * 0.16)
        x = w * 0.80 - math.sin(t * math.pi) * w * 0.07 + (t - 0.5) * w * 0.05
        fx.dot(x + rng.normal(0, 1.5), y - rng.random() * 5, G.grad(PAL, 0.3 + rng.random() * 0.5), 0.45, 0.8)
    if p >= 1:
        fx.ellipse(ox, oy, r * 2.6, r * 2.6, (255, 230, 160), 0.4, 1.6, step=0.3)
        for i in range(14):
            fx.dot(ox + rng.normal(0, 3), oy + 4 + rng.random() * 18, G.grad(PAL, 0.2 + rng.random() * 0.5), 0.35, 1.4)
    return bg


def opt_rise(fx, bg, w, h, grip, tip, nock, p, rng):
    """나 · 아래에서 떠오르는 햇살: 화면 아래 가장자리가 해 뜨듯 금빛으로 차오르고 양쪽으로 빛살 · 다 당기면 아래 가장자리에 금빛 선 + 오르는 불티."""
    bg = edge_glow(bg, w, h, p)
    for side in (-1, 1):
        for k in range(4):
            a = math.radians(-90 + side * (38 + k * 11))
            x0, y0 = w / 2 + side * w * 0.18, h * 1.02
            L = h * (0.22 + 0.12 * p)
            fx.line(x0, y0, x0 + math.cos(a) * L, y0 + math.sin(a) * L, (255, 214, 130), 1.4, 0.35 + 0.35 * p)
    if p >= 1:
        fx.line(w * 0.06, h * 0.985, w * 0.94, h * 0.985, (255, 236, 170), 0.6, 2.2)
        for i in range(40):
            x = w * (0.05 + 0.9 * rng.random())
            if abs(x - w / 2) < w * 0.12:
                continue
            fx.dot(x, h * (0.80 + 0.18 * rng.random()), G.grad(PAL, 0.2 + rng.random() * 0.5), 0.4, 1.2)
    return bg


def opt_corona(fx, bg, w, h, grip, tip, nock, p, rng):
    """다 · 조준점 둘레의 해 고리: 가는 고리가 당긴 만큼 그려지고 (반쯤 = 반 바퀴), 다 당기면 고리가 닫히며 짧은 빛살 — 가운데는 비움."""
    cx, cy = w / 2, h / 2
    R = h * 0.14
    a1 = -math.pi / 2 + 2 * math.pi * min(1.0, p)
    fx.ellipse(cx, cy, R, R, (255, 226, 150), 0.5, 4.0, a0=-math.pi / 2, a1=a1, step=0.25)
    if p >= 1:
        fx.ellipse(cx, cy, R, R, (255, 236, 180), 1.4, 1.6, step=0.4)
        for k in range(12):
            a = k * math.pi / 6
            fx.line(cx + math.cos(a) * R * 1.12, cy + math.sin(a) * R * 1.12, cx + math.cos(a) * R * 1.4, cy + math.sin(a) * R * 1.4, (255, 214, 130), 0.4, 2.0)
    else:
        ex, ey = cx + math.cos(a1) * R, cy + math.sin(a1) * R
        fx.dot(ex, ey, (255, 246, 210), 0.9, 2.0)
    return bg


def opt_tip(fx, bg, w, h, grip, tip, nock, p, rng):
    """라 · 빛나는 화살촉: 화살촉이 흰 금빛으로 달아오르고 불티가 아래로 흘러내림 · 다 당기면 작은 네 갈래 빛."""
    tx, ty = tip
    fx.dot(tx, ty, (255, 220, 140), 2.0 + 3.0 * p, 0.8)
    fx.dot(tx, ty, (255, 252, 236), 0.8 + 0.6 * p, 2.0)
    for i in range(int(10 + 25 * p)):
        fx.dot(tx + rng.normal(0, 1.5), ty + 2 + rng.random() * 26 * (0.5 + p), G.grad(PAL, 0.2 + rng.random() * 0.6), 0.35, 1.1)
    if p >= 1:
        for a, L in ((0, 12), (math.pi / 2, 9), (math.pi, 12), (-math.pi / 2, 9)):
            fx.line(tx, ty, tx + math.cos(a) * L, ty + math.sin(a) * L, (255, 240, 200), 0.35, 1.3)
    return bg


OPTS = [
    ('가 · 활에 맺히는 작은 해', opt_orb, '손잡이 앞에 작은 해가 맺혀 당길수록 커지고, 활대를 따라 아지랑이 불티', '다 당기면 작은 해 둘레에 빛 고리가 한 번 「번쩍」 · 불티가 떨어짐'),
    ('나 · 아래에서 떠오르는 햇살', opt_rise, '화면 아래 가장자리가 해 뜨듯 금빛으로 차오르고, 양쪽으로 빛살', '다 당기면 아래 가장자리에 금빛 선이 서고 불티가 오름 (가운데 아래는 비움)'),
    ('다 · 조준점 둘레의 해 고리', opt_corona, '조준점 둘레에 가는 고리가 당긴 만큼 그려짐 (반쯤 = 반 바퀴)', '다 당기면 고리가 닫히며 짧은 빛살 열둘 — 고리 안은 비움'),
    ('라 · 빛나는 화살촉', opt_tip, '화살촉이 흰 금빛으로 달아오르고 불티가 아래로 흘러내림', '다 당기면 화살촉에 작은 네 갈래 빛 (화살촉 크기만큼만)'),
]


def main():
    W, Hh = 640, 860
    c = G.sheet(W, Hh, '최초의 불꽃 · 1인칭 당김 (태양) — 새 시안 넷',
                '18:41 「1인칭 당김은 새로 만들어줘」 · 왼쪽 = 반쯤 당김, 오른쪽 = 다 당김 · 어느 것이든 조준점 앞은 비움 · 3인칭 · 남이 보는 모습은 태양 시안대로')
    pw, ph = 300, 168
    rng = np.random.default_rng(5)
    for row, (title, fn, l1, l2) in enumerate(OPTS):
        y = 50 + row * 202
        for col, p in enumerate((0.5, 1.0)):
            x = 14 + col * 312
            bg, grip, tip, nock = fp_scene(pw, ph)
            fx = G.FX(pw, ph)
            bg = fn(fx, bg, pw, ph, grip, tip, nock, p, rng)
            arr = fx.render(bg)
            G.paste(c, arr, x, y)
            G.crosshair(c, x + pw / 2, y + ph / 2)
            G.frame(c, x, y, pw, ph)
            c.text(x + 6, y + 5, '%s · %s' % (title, '반쯤 당김' if p < 1 else '다 당김'), 6.8, GOLD_HI, bold=True)
        c.text(20, y + ph + 3.5, l1, 6.2, CREAM)
        c.text(20, y + ph + 13, l2, 6.2, DIM)
    os.makedirs(G.OUT, exist_ok=True)
    c.im.convert('RGB').save(os.path.join(G.OUT, 'ff_5_draw2.png'))
    print('ok')


if __name__ == '__main__':
    main()
