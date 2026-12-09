#!/usr/bin/env python3
"""12-09 18:04 「최초의 불꽃 화살도 이펙트나 효과음 면 등에서 추진 화살보다 화려하고 멋있게 해줘」 · 18:05 「장전할 때의 이펙트는 1인칭에서 너무 앞을 가림」
— 고르기용 그림 시안 (세 가지 모습 · 1인칭 당김).

python3 tools/gen_first_flame_mock.py  →  docs/design/ff/ff_1_draw.png · ff_2_phoenix.png · ff_3_sun.png · ff_4_rune.png
(소리 견본은 tools/gen_first_flame_sound_mock.py)

그림은 게임 화면처럼 해 질 녘 들판에 빛이 더해지는 모습 (빛은 더할수록 밝아짐 — 실제 게임의 입자 · 빛 그림과 같은 결).
"""
import math
import os
import sys

import numpy as np
from PIL import Image
from scipy.ndimage import gaussian_filter

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from gen_party_mock import C, S, K, world, GOLD_HI, GOLD, CREAM, DIM, INK  # noqa: E402

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OUT = os.path.join(ROOT, 'docs/design/ff')


def sheet(w, h, title, sub):
    c = C(w, h)
    c.rect(0, 0, w, h, fill=(24, 18, 14, 255))
    c.text(14, 9, title, 13, GOLD_HI, serif=True)
    c.text(14, 28, sub, 6.6, DIM)
    c.rect(14, 40, w - 14, 40.5, fill=(120, 88, 36, 255))
    return c


# ------------------------------------------------------------------ 빛 그리기 (점을 찍어 흐리게 → 더하기)

class FX:
    def __init__(s, w, h):
        s.w, s.h = w, h
        s.W, s.H = S(w), S(h)
        s.layers = {}

    def _l(s, sig):
        if sig not in s.layers:
            s.layers[sig] = np.zeros((s.H, s.W, 3), np.float32)
        return s.layers[sig]

    def dot(s, x, y, col, size=1.0, a=1.0):
        """x, y, size 는 판의 단위 (×K 픽셀). size = 빛 번짐 반지름."""
        sig = max(0.35, round(size * 2) / 2)
        X, Y = int(round(x * K)), int(round(y * K))
        if 0 <= X < s.W and 0 <= Y < s.H:
            l = s._l(sig)
            l[Y, X] += np.array(col, np.float32) / 255.0 * a * (sig * K) ** 2 * 2.2

    def line(s, x0, y0, x1, y1, col, size=0.6, a=1.0, step=0.35):
        n = max(2, int(math.hypot(x1 - x0, y1 - y0) / step))
        for i in range(n + 1):
            t = i / n
            s.dot(x0 + (x1 - x0) * t, y0 + (y1 - y0) * t, col, size, a / max(1.0, n * step / (size * 2.0)))

    def ellipse(s, cx, cy, rx, ry, col, size=0.6, a=1.0, a0=0.0, a1=2 * math.pi, step=0.6):
        n = max(8, int(abs(a1 - a0) * max(rx, ry) / step))
        for i in range(n):
            t = a0 + (a1 - a0) * i / n
            s.dot(cx + math.cos(t) * rx, cy + math.sin(t) * ry, col, size, a / max(1.0, n * step / (size * 2.0)) * 1.0)

    def render(s, bg):
        """bg: (H, W, 3) 0..1 — 빛을 더한 그림 (스크린 합성)."""
        fx = np.zeros_like(bg)
        for sig, l in s.layers.items():
            fx += gaussian_filter(l, sigma=(sig * K, sig * K, 0))
        return 1 - (1 - bg) * np.exp(-fx * 1.15)


def bg_scene(w, h, seed=3, dusk=True, dim=0.72):
    im = world(S(w), S(h), seed=seed, dusk=dusk)
    a = np.asarray(im.convert('RGB'), np.float32) / 255.0
    return a * dim


def paste(c, arr, x, y):
    im = Image.fromarray((np.clip(arr, 0, 1) * 255).astype(np.uint8)).convert('RGBA')
    c.im.paste(im, (S(x), S(y)))
    c.d = __import__('PIL.ImageDraw', fromlist=['ImageDraw']).Draw(c.im, 'RGBA')


def frame(c, x, y, w, h):
    c.rect(x, y, x + w, y + h, outline=GOLD + (255,), width=.6)


# 덩어리 (마인크래프트 몹 · 사람) — 판 단위 좌표, 그림자 없는 네모들
def blocky(arr, x, y, s, kind, w, h):
    """arr 위에 바로 칠한다 (빛보다 먼저). x, y = 발 가운데, s = 한 칸의 크기."""
    H, W = arr.shape[:2]

    def box(x0, y0, x1, y1, col):
        X0, X1 = int(S(x + x0 * s)), int(S(x + x1 * s))
        Y0, Y1 = int(S(y - y1 * s)), int(S(y - y0 * s))
        X0, X1, Y0, Y1 = max(0, X0), min(W, X1), max(0, Y0), min(H, Y1)
        if X1 > X0 and Y1 > Y0:
            arr[Y0:Y1, X0:X1] = np.array(col, np.float32) / 255.0

    if kind == 'boss':      # 큰 몹 (이그니스 비슷한 갑옷 거인)
        box(-0.55, 0, -0.08, 1.3, (52, 46, 44)); box(0.08, 0, 0.55, 1.3, (44, 38, 36))
        box(-0.75, 1.3, 0.75, 2.6, (88, 70, 56)); box(-1.15, 1.35, -0.75, 2.55, (70, 56, 46)); box(0.75, 1.35, 1.15, 2.55, (70, 56, 46))
        box(-0.5, 2.6, 0.5, 3.4, (120, 96, 78)); box(-0.32, 2.9, -0.12, 3.05, (255, 140, 60)); box(0.12, 2.9, 0.32, 3.05, (255, 140, 60))
    elif kind == 'mob':     # 좀비
        box(-0.25, 0, 0.0, 0.75, (52, 60, 120)); box(0.0, 0, 0.25, 0.75, (46, 52, 104))
        box(-0.25, 0.75, 0.25, 1.5, (40, 130, 140)); box(-0.25, 1.5, 0.25, 2.0, (88, 140, 76))
        box(0.25, 1.2, 0.75, 1.45, (88, 140, 76)); box(-0.1, 1.75, 0.0, 1.85, (20, 30, 20))
    elif kind == 'player':
        box(-0.25, 0, 0.0, 0.75, (60, 60, 90)); box(0.0, 0, 0.25, 0.75, (52, 52, 80))
        box(-0.25, 0.75, 0.25, 1.5, (150, 60, 50)); box(-0.25, 1.5, 0.25, 2.0, (224, 172, 132)); box(-0.25, 1.9, 0.25, 2.0, (74, 46, 26))
        box(0.25, 1.15, 0.9, 1.35, (224, 172, 132)); box(0.82, 0.9, 0.92, 1.7, (120, 84, 48))   # 활을 든 팔


def arrow_sprite(fx, x, y, ang, s, core=(255, 244, 210)):
    """날아가는 최초의 불꽃 화살대 (흰 금빛 몸)."""
    dx, dy = math.cos(ang), math.sin(ang)
    fx.line(x - dx * s * 1.6, y - dy * s * 1.6, x, y, (255, 214, 140), 0.45, 1.3)
    fx.dot(x, y, core, 0.9, 2.2)
    fx.dot(x, y, (255, 255, 255), 0.45, 2.4)


# ------------------------------------------------------------------ 가 · 불사조

PALETTE = {
    'phoenix': [(255, 250, 230), (255, 214, 120), (255, 140, 40), (230, 60, 24), (120, 20, 10)],
    'sun': [(255, 255, 250), (255, 240, 190), (255, 208, 96), (255, 160, 40), (200, 90, 20)],
    'rune': [(255, 246, 220), (255, 200, 110), (240, 110, 40), (170, 40, 30), (70, 16, 14)],
}


def grad(pal, t):
    t = max(0.0, min(0.999, t)) * (len(pal) - 1)
    i = int(t); f = t - i
    a, b = pal[i], pal[min(i + 1, len(pal) - 1)]
    return tuple(a[k] + (b[k] - a[k]) * f for k in range(3))


def flight_phoenix(fx, x, y, rng):
    pal = PALETTE['phoenix']
    for side in (-1, 1):   # 불 날개 둘: 화살에서 뒤로 휘며 퍼짐
        for i in range(140):
            t = i / 140
            px = x - 4 - t * 70
            py = y + side * (math.sin(t * math.pi * 0.9) * 22 * (1 - t * 0.35)) + rng.normal(0, 1.2 + t * 2.5)
            fx.dot(px, py, grad(pal, t * 0.9 + 0.05), 0.8 + t * 2.4, 0.55 * (1 - t) + 0.08)
    for i in range(200):   # 몸통 꼬리 (흰 금 → 붉게)
        t = i / 200
        fx.dot(x - t * 90 + rng.normal(0, 0.6), y + rng.normal(0, 0.8 + t * 3), grad(pal, t), 0.6 + t * 2.2, 0.7 * (1 - t) + 0.05)
    for i in range(60):    # 불티
        t = rng.random()
        fx.dot(x - t * 110 + rng.normal(0, 3), y + rng.normal(0, 10 * t + 2), grad(pal, 0.3 + t * 0.5), 0.35, 1.5)
    arrow_sprite(fx, x, y, 0, 6)
    fx.dot(x, y, (255, 200, 120), 6, 0.5)


def impact_phoenix(fx, x, gy, rng):
    pal = PALETTE['phoenix']
    for side in (-1, 1):   # 위로 펼쳐지는 불 날개
        for i in range(260):
            t = i / 260
            ang = math.radians(100 - side * 0) if side < 0 else math.radians(80)
            r = t * 60
            px = x + side * (math.sin(t * math.pi * 0.8) * 52)
            py = gy - 18 - t * 52 + math.sin(t * 6) * 2 + rng.normal(0, 1.5)
            fx.dot(px, py, grad(pal, 0.1 + t * 0.8), 1.0 + t * 3.0, 0.6 * (1 - t * 0.7))
        for f in range(7):   # 깃털 끝
            t = 0.55 + f * 0.06
            px = x + side * (math.sin(t * math.pi * 0.8) * 52) + side * f * 3
            py = gy - 18 - t * 52
            fx.line(px, py, px + side * 10, py + 8 + f * 2, grad(pal, 0.4 + f * 0.06), 0.8, 1.2)
    for i in range(120):   # 가운데 불기둥 (짧게)
        t = i / 120
        fx.dot(x + rng.normal(0, 2 + t * 2), gy - t * 46, grad(pal, t * 0.8), 1.2 + t * 1.5, 0.8)
    fx.dot(x, gy - 18, (255, 250, 230), 10, 0.9)
    ring_ground(fx, x, gy, 48, pal, rng)
    for i in range(90):
        a = rng.random() * math.pi * 2; r = rng.random() * 60
        fx.dot(x + math.cos(a) * r, gy - 10 - abs(math.sin(a)) * r * 0.8, grad(pal, 0.2 + rng.random() * 0.6), 0.35, 1.6)


def ring_ground(fx, x, gy, r, pal, rng, rings=(1.0, 0.62), a=0.9):
    for k, f in enumerate(rings):   # 땅 위의 파문 고리 (3칸) — 원근으로 납작하게
        fx.ellipse(x, gy, r * f, r * f * 0.24, grad(pal, 0.15 + k * 0.25), 0.9 - k * 0.2, a * (1 - k * 0.3) * 3)
        fx.ellipse(x, gy, r * f, r * f * 0.24, grad(pal, 0.5), 2.6, a * 0.8)


def brand_phoenix(fx, x, y, rng):
    pal = PALETTE['phoenix']
    for side in (-1, 1):   # 가슴에 불 깃털 무늬 (깃대 + 양쪽 깃)
        for i in range(60):
            t = i / 60
            fx.dot(x + side * math.sin(t * math.pi) * 11, y + 8 - t * 34, grad(pal, 0.15 + t * 0.45), 0.9, 2.4)
    fx.line(x, y + 10, x, y - 28, (255, 240, 200), 0.8, 2.6)
    for i in range(140):   # 몸을 타고 오르는 불꽃
        u = rng.random()
        fx.dot(x + rng.normal(0, 16), y + 30 - u * 70, grad(pal, 0.1 + u * 0.8), 0.8 + rng.random() * 1.4, 0.55)


def return_phoenix(fx, x0, y0, x1, y1, rng):
    pal = PALETTE['phoenix']
    for i in range(160):   # 휘는 길 (위로 둥글게)
        t = i / 160
        px = x0 + (x1 - x0) * t
        py = y0 + (y1 - y0) * t - math.sin(t * math.pi) * 40
        fx.dot(px + rng.normal(0, 0.5), py + rng.normal(0, 0.5), grad(pal, 0.25 + (1 - t) * 0.6), 0.5 + (1 - t) * 0.9, 0.5 * t + 0.05)
    t = 0.86
    hx = x0 + (x1 - x0) * t; hy = y0 + (y1 - y0) * t - math.sin(t * math.pi) * 40
    for side in (-1, 1):   # 작은 불새
        for i in range(30):
            u = i / 30
            fx.dot(hx + 3 + u * 8, hy + side * math.sin(u * math.pi * 0.9) * 8, grad(pal, 0.1 + u * 0.6), 0.6 + u, 0.9 * (1 - u))
    fx.dot(hx, hy, (255, 250, 230), 1.6, 2.4)


# ------------------------------------------------------------------ 나 · 태양

def flight_sun(fx, x, y, rng):
    pal = PALETTE['sun']
    fx.dot(x, y, (255, 230, 160), 9, 0.8)   # 둥근 빛 (코로나)
    fx.dot(x, y, (255, 250, 230), 3, 1.6)
    for k in range(12):   # 짧은 빛살
        a = k * math.pi / 6 + 0.2
        fx.line(x + math.cos(a) * 4, y + math.sin(a) * 4, x + math.cos(a) * 13, y + math.sin(a) * 13, (255, 236, 170), 0.45, 0.7)
    for i in range(240):  # 나선으로 감기는 불티 두 줄
        t = i / 240
        for ph in (0, math.pi):
            px = x - t * 95
            py = y + math.sin(t * 26 + ph) * (5 + t * 7)
            fx.dot(px, py, grad(pal, 0.1 + t * 0.8), 0.45 + t * 0.5, 0.9 * (1 - t) + 0.1)
    for i in range(160):  # 빛 꼬리
        t = i / 160
        fx.dot(x - t * 120, y + rng.normal(0, 0.4 + t * 1.5), grad(pal, t * 0.9), 0.8 + t * 1.6, 0.6 * (1 - t))
    arrow_sprite(fx, x, y, 0, 6)


def impact_sun(fx, x, gy, rng):
    pal = PALETTE['sun']
    cy = gy - 24
    fx.dot(x, cy, (255, 250, 235), 22, 0.9)   # 작은 해
    fx.dot(x, cy, (255, 255, 255), 7, 2.0)
    for k in range(24):   # 빛살
        a = k * math.pi / 12 + rng.normal(0, 0.05)
        L = 30 + rng.random() * 34
        fx.line(x + math.cos(a) * 9, cy + math.sin(a) * 9, x + math.cos(a) * L, cy + math.sin(a) * L, grad(pal, 0.2 + rng.random() * 0.3), 0.6, 1.3)
    ring_ground(fx, x, gy, 52, pal, rng, rings=(1.0, 0.72, 0.42))   # 충격파 고리 셋
    fx.ellipse(x, cy, 40, 40, (255, 220, 140), 1.2, 1.4)            # 퍼지는 빛 고리
    for i in range(110):
        a = rng.random() * math.pi * 2; r = 20 + rng.random() * 50
        fx.dot(x + math.cos(a) * r, cy + math.sin(a) * r * 0.9, grad(pal, 0.2 + rng.random() * 0.6), 0.35, 1.8)


def brand_sun(fx, x, y, rng):
    pal = PALETTE['sun']
    hy = y - 66   # 머리 위의 작은 해 + 내리쬐는 빛
    fx.dot(x, hy, (255, 236, 170), 12, 1.0)
    fx.dot(x, hy, (255, 255, 240), 4, 2.4)
    for k in range(12):
        a = k * math.pi / 6
        fx.line(x + math.cos(a) * 6, hy + math.sin(a) * 6, x + math.cos(a) * 17, hy + math.sin(a) * 17, (255, 220, 140), 0.5, 1.4)
    for i in range(7):   # 내리쬐는 빛줄기
        fx.line(x - 9 + i * 3, hy + 10, x - 22 + i * 7.3, y + 40, (255, 214, 130), 1.2, 0.55)
    for i in range(70):
        fx.dot(x + rng.normal(0, 14), y + 30 - rng.random() * 60, grad(pal, 0.3 + rng.random() * 0.6), 0.6, 0.9)


def return_sun(fx, x0, y0, x1, y1, rng):
    pal = PALETTE['sun']
    for i in range(220):   # 금빛 혜성 (곧게 · 긴 꼬리)
        t = i / 220
        px = x0 + (x1 - x0) * t
        py = y0 + (y1 - y0) * t - math.sin(t * math.pi) * 14
        fx.dot(px, py + rng.normal(0, 0.3 + (1 - t) * 1.2), grad(pal, (1 - t) * 0.9), 0.4 + (1 - t) * 1.4, 0.15 + 0.6 * t ** 2)
    t = 0.9
    fx.dot(x0 + (x1 - x0) * t, y0 + (y1 - y0) * t - math.sin(t * math.pi) * 14, (255, 250, 230), 2.8, 2.0)


# ------------------------------------------------------------------ 다 · 태초의 문양

def glyph(fx, cx, cy, r, col, a=1.0, seed=0):
    """작은 문양 (원 + 꺾인 선 셋)."""
    g = np.random.default_rng(seed)
    w = max(0.35, r * 0.05)
    k_ = max(1.0, r / 4.0)
    fx.ellipse(cx, cy, r, r, col, w, a * 1.2 * k_, step=0.4)
    for k in range(3):
        a0 = g.random() * math.pi * 2
        fx.line(cx + math.cos(a0) * r * 0.8, cy + math.sin(a0) * r * 0.8, cx + math.cos(a0 + 2.2) * r * 0.3, cy + math.sin(a0 + 2.2) * r * 0.3, col, w, a * k_)


def flight_rune(fx, x, y, rng):
    pal = PALETTE['rune']
    for i in range(220):   # 짙은 불꼬리 + 재
        t = i / 220
        fx.dot(x - t * 100 + rng.normal(0, 0.7), y + rng.normal(0, 1 + t * 4) - t * 6, grad(pal, t), 0.7 + t * 2.2, 0.7 * (1 - t) + 0.05)
    for i in range(50):
        t = rng.random()
        fx.dot(x - t * 120, y - t * 16 + rng.normal(0, 5), (160, 150, 140), 0.4, 0.5)   # 재
    for k in range(3):     # 둘레를 도는 문양 셋
        a = k * 2.1 + 0.5
        glyph(fx, x - 6 + math.cos(a) * 14, y + math.sin(a) * 14, 5.0, (255, 210, 120), 2.6, seed=k + 3)
    arrow_sprite(fx, x, y, 0, 6)


def impact_rune(fx, x, gy, rng):
    pal = PALETTE['rune']
    for k, f in enumerate((1.0, 0.8)):   # 땅의 문양 원 (3칸)
        fx.ellipse(x, gy, 54 * f, 54 * f * 0.24, (255, 190, 100), 0.8, 6.0)
    for k in range(12):    # 원 둘레의 문양
        a = k * math.pi / 6
        px, py = x + math.cos(a) * 54 * 0.9, gy + math.sin(a) * 54 * 0.9 * 0.24
        glyph(fx, px, py, 3.6, (255, 200, 120), 2.6, seed=k + 10)
    for k in range(6):     # 별꼴 선
        a0, a1 = k * math.pi / 3, k * math.pi / 3 + math.pi * 2 / 3
        fx.line(x + math.cos(a0) * 43, gy + math.sin(a0) * 43 * 0.24, x + math.cos(a1) * 43, gy + math.sin(a1) * 43 * 0.24, (255, 170, 90), 0.4, 1.0)
    for i in range(260):   # 불기둥
        t = i / 260
        fx.dot(x + rng.normal(0, 3 + t * 4), gy - t * 84, grad(pal, t * 0.95), 1.4 + t * 2.4, 0.75 * (1 - t * 0.6))
    fx.dot(x, gy - 8, (255, 246, 220), 9, 1.0)
    for i in range(80):
        fx.dot(x + rng.normal(0, 14), gy - rng.random() * 90, grad(pal, 0.2 + rng.random() * 0.5), 0.35, 1.5)


def brand_rune(fx, x, y, rng):
    glyph(fx, x, y + 4, 16, (255, 210, 120), 3.4, seed=31)
    glyph(fx, x, y + 4, 8, (255, 240, 200), 2.8, seed=32)
    fx.ellipse(x, y + 4, 21, 21, (255, 170, 90), 0.5, 2.0, step=0.4)
    pal = PALETTE['rune']
    for i in range(90):
        fx.dot(x + rng.normal(0, 14), y + 30 - rng.random() * 64, grad(pal, 0.2 + rng.random() * 0.7), 0.7, 0.6)


def return_rune(fx, x0, y0, x1, y1, rng):
    for i in range(240):   # 가는 금실
        t = i / 240
        px = x0 + (x1 - x0) * t
        py = y0 + (y1 - y0) * t - math.sin(t * math.pi) * 24
        fx.dot(px, py, (255, 214, 130), 0.3, 0.9)
    t = 0.8
    hx = x0 + (x1 - x0) * t; hy = y0 + (y1 - y0) * t - math.sin(t * math.pi) * 24
    glyph(fx, hx, hy, 3.5, (255, 220, 140), 1.6, seed=41)
    fx.dot(hx, hy, (255, 246, 220), 1.4, 2.0)


# ------------------------------------------------------------------ 로켓 (견주기)

def flight_rocket(fx, x, y, rng):
    for i in range(180):
        t = i / 180
        fx.dot(x - 4 - t * 80, y + rng.normal(0, 0.6 + t * 3), (255, 180 - t * 120, 60 - t * 50), 0.6 + t * 2, 0.5 * (1 - t) + 0.05)
    for i in range(30):
        t = rng.random()
        fx.dot(x - 10 - t * 100, y + rng.normal(0, 4 + t * 6), (110, 110, 110), 1.5, 0.2)
    fx.dot(x - 3, y, (120, 190, 255), 1.2, 1.3)
    fx.dot(x - 3, y, (255, 220, 160), 0.7, 1.6)


# ------------------------------------------------------------------ 한 시안의 판 넷

CONCEPTS = {
    'phoenix': ('가 · 불사조', flight_phoenix, impact_phoenix, brand_phoenix, return_phoenix,
                ['날아갈 때: 화살 양옆으로 불 날개가 펼쳐지고 붉은 꼬리 · 불티', '맞을 때: 위로 펼쳐지는 불 날개 + 짧은 불기둥 + 땅의 파문 고리 (3칸)',
                 '낙인: 맞은 것의 가슴에 불 깃털 무늬, 둘레에 작은 불꽃', '돌아올 때: 작은 불새가 둥글게 날아 주인 손으로']),
    'sun': ('나 · 태양', flight_sun, impact_sun, brand_sun, return_sun,
            ['날아갈 때: 둥근 빛 (작은 해) + 나선으로 감기는 금빛 불티 · 빛 꼬리', '맞을 때: 작은 해가 터지며 빛살 + 땅에 충격파 고리 셋이 퍼짐 (3칸)',
             '낙인: 맞은 것의 머리 위에 작은 해가 떠서 빛을 내리쬠', '돌아올 때: 긴 꼬리의 금빛 혜성처럼 곧게']),
    'rune': ('다 · 태초의 문양', flight_rune, impact_rune, brand_rune, return_rune,
             ['날아갈 때: 짙은 불꼬리 · 재, 둘레를 문양 셋이 돌며 따라감', '맞을 때: 땅에 문양 원 (3칸 = 파문의 넓이) 이 새겨지고 높은 불기둥',
              '낙인: 맞은 것의 몸에 빛나는 문양이 5초 동안', '돌아올 때: 가는 금실을 따라 문양 하나가 주인에게']),
}


def concept_sheet(key, idx):
    name, fl, im, br, ret, lines = CONCEPTS[key]
    W, H = 640, 470
    c = sheet(W, H, '최초의 불꽃 · 시안 %s' % name, '그림 시안 — 실제 게임에서는 입자 · 빛으로 같은 모양을 만든다 (빛은 화면에 더해져 밤에 더 밝다). 위력 · 범위는 그대로.')
    rng = np.random.default_rng(7 + idx)
    pw, ph = 300, 168
    spots = [(14, 50), (326, 50), (14, 262), (326, 262)]
    titles = ['① 날아갈 때 (아래: 로켓 추진 화살)', '② 맞을 때 (낙인 · 파문)', '③ 낙인 (5초)', '④ 돌아올 때']
    for p, (x, y) in enumerate(spots):
        bg = bg_scene(pw, ph, seed=5 + p, dusk=True, dim=0.62)
        fx = FX(pw, ph)
        gy = ph * 0.80
        if p == 0:
            fl(fx, 220, 60, rng)
            flight_rocket(fx, 220, 128, rng)
        elif p == 1:
            blocky(bg, 150, gy, 22, 'boss', pw, ph)
            blocky(bg, 214, gy + 2, 14, 'mob', pw, ph)
            blocky(bg, 92, gy + 3, 14, 'mob', pw, ph)
            im(fx, 150, gy, rng)
        elif p == 2:
            blocky(bg, 150, gy, 30, 'boss', pw, ph)
            br(fx, 150, gy - 52, rng)
        else:
            blocky(bg, 60, gy, 22, 'player', pw, ph)
            blocky(bg, 250, gy, 18, 'boss', pw, ph)
            ret(fx, 245, gy - 40, 74, gy - 32, rng)
        arr = fx.render(bg)
        paste(c, arr, x, y)
        frame(c, x, y, pw, ph)
        c.text(x + 6, y + 5, titles[p], 7, GOLD_HI, bold=True)
        c.text(x + 6, y + ph + 3.5, lines[p], 6.2, CREAM)
    return c


# ------------------------------------------------------------------ 1인칭 당김 (지금 · 4.4.0 고침 · 세 시안)

def fp_bow(arr, w, h, power=1.0):
    """1인칭에서 당긴 활 (화면 오른쪽 아래) — 판 단위."""
    H, W = arr.shape[:2]
    cx, cy = w * 0.70, h * 0.80
    for i in range(80):    # 활대 (휜 줄)
        t = i / 79
        a = math.radians(-60 + 120 * t)
        x = cx + math.cos(a) * 26 - 14
        y = cy + math.sin(a) * 34
        X, Y = int(S(x)), int(S(y))
        if 0 <= X < W - 6 and 0 <= Y < H - 6:
            arr[Y:Y + 6, X:X + 6] = np.array((112, 76, 40)) / 255.0
    for i in range(60):    # 화살대 (조준점 쪽으로)
        t = i / 59
        x = cx - 2 - t * (cx - w * 0.52) * 0.55
        y = cy - t * (cy - h * 0.5) * 0.55
        X, Y = int(S(x)), int(S(y))
        if 0 <= X < W - 4 and 0 <= Y < H - 4:
            arr[Y:Y + 4, X:X + 4] = np.array((214, 190, 150)) / 255.0
    X0, Y0 = int(S(cx + 6)), int(S(cy - 4))
    arr[Y0:Y0 + S(30), X0:X0 + S(22)] = np.array((224, 172, 132)) / 255.0   # 손


def crosshair(c, x, y):
    c.rect(x - 0.4, y - 4, x + 0.4, y + 4, fill=(255, 255, 255, 230))
    c.rect(x - 4, y - 0.4, x + 4, y + 0.4, fill=(255, 255, 255, 230))


def draw_sheet():
    W, H = 640, 470
    c = sheet(W, H, '최초의 불꽃 · 1인칭으로 당길 때', '18:05 「1인칭 시점에서 너무 앞을 가림」 → 위: 지금과 4.4.0 의 고침 (활 쪽 가장자리로 · 작고 적게) / 아래: 세 시안의 당김 모습 (어느 것도 조준점 앞은 비워 둠)')
    pw, ph = 300, 168
    rng = np.random.default_rng(3)
    panels = [((14, 50), 'now', '지금 (4.0.0): 눈앞 0.75칸에 큰 불티 · 불꽃 · 빛 막대', '조준점 가까이에 크게 모여 앞을 가림'),
              ((326, 50), 'fix', '4.4.0 고침: 활 쪽 화면 가장자리에 작게', '조준점 둘레는 비움 · 3인칭과 남이 보는 모습은 그대로'),
              ((14, 262), 'phoenix', '가 · 불사조: 활대를 따라 불 깃털이 피어오름', '다 당기면 활 끝에 작은 불새 날개가 「확」 펼쳐짐'),
              ((326, 262), 'sun', '나 · 태양: 화면 가장자리가 금빛으로 차오름', '다 당기면 조준점 둘레에 가는 해 고리 (가운데는 비움)')]
    for (x, y), kind, t1, t2 in panels:
        bg = bg_scene(pw, ph, seed=9, dusk=True, dim=0.7)
        fp_bow(bg, pw, ph)
        fx = FX(pw, ph)
        cx, cy = pw / 2, ph / 2
        if kind == 'now':
            tip = (cx + 30, cy + 16)
            for i in range(60):
                fx.dot(tip[0] + rng.normal(0, 14), tip[1] + rng.normal(0, 11), (255, 214, 102), 2.6, 0.6)
            for i in range(8):
                fx.dot(tip[0] + rng.normal(0, 6), tip[1] + rng.normal(0, 6), (255, 140, 40), 2.0, 0.9)
            for i in range(5):
                fx.line(tip[0] + rng.normal(0, 8), tip[1] + rng.normal(0, 8), tip[0] + rng.normal(0, 8) - 14, tip[1] + rng.normal(0, 4) - 8, (255, 250, 230), 1.2, 1.6)
        elif kind == 'fix':
            tip = (pw * 0.775, ph * 0.80)
            for i in range(14):
                fx.dot(tip[0] + rng.normal(0, 3.5), tip[1] + rng.normal(0, 3), (255, 214, 102), 0.7, 1.1)
        elif kind == 'phoenix':
            bx, by = pw * 0.70 - 14, ph * 0.80
            for i in range(90):
                t = rng.random()
                a = math.radians(-60 + 120 * t)
                x0 = bx + math.cos(a) * 26; y0 = by + math.sin(a) * 34
                fx.dot(x0 + rng.normal(0, 1.5), y0 - rng.random() * 8, grad(PALETTE['phoenix'], 0.1 + rng.random() * 0.6), 0.6, 0.9)
            for side in (-1, 1):
                for i in range(40):
                    u = i / 40
                    fx.dot(bx + 22 + u * 18, by - 30 + side * math.sin(u * math.pi * 0.9) * 10 - u * 6, grad(PALETTE['phoenix'], 0.1 + u * 0.6), 0.6 + u, 0.8 * (1 - u))
        elif kind == 'sun':
            glow = np.zeros((S(ph), S(pw), 3), np.float32)
            yy, xx = np.mgrid[0:S(ph), 0:S(pw)].astype(np.float32)
            dxn = np.abs(xx / S(pw) - 0.5) * 2; dyn = np.abs(yy / S(ph) - 0.5) * 2
            edge = np.clip((np.maximum(dxn, dyn) - 0.72) / 0.28, 0, 1) ** 1.6
            glow += edge[..., None] * np.array((1.0, 0.75, 0.3)) * 0.55
            bg = 1 - (1 - bg) * np.exp(-glow)
            fx.ellipse(cx, cy, 13, 13, (255, 226, 150), 0.35, 0.9, step=0.3)
            for k in range(8):
                a = k * math.pi / 4
                fx.line(cx + math.cos(a) * 15, cy + math.sin(a) * 15, cx + math.cos(a) * 18, cy + math.sin(a) * 18, (255, 220, 140), 0.3, 0.8)
        arr = fx.render(bg)
        paste(c, arr, x, y)
        crosshair(c, x + pw / 2, y + ph / 2)
        frame(c, x, y, pw, ph)
        c.text(x + 6, y + ph + 3.5, t1, 6.6, GOLD_HI, bold=True)
        c.text(x + 6, y + ph + 13, t2, 6.0, CREAM)
    c.text(14, H - 14, '다 · 태초의 문양: 활 손잡이 둘레에 작은 문양 고리가 돌고, 다 당기면 문양이 한 번 빛남 (화면 오른쪽 아래만).', 6.4, DIM)
    return c


def main():
    os.makedirs(OUT, exist_ok=True)
    draw_sheet().im.convert('RGB').save(os.path.join(OUT, 'ff_1_draw.png'))
    for i, key in enumerate(('phoenix', 'sun', 'rune')):
        concept_sheet(key, i).im.convert('RGB').save(os.path.join(OUT, 'ff_%d_%s.png' % (i + 2, key)))
    print('ok', OUT)


if __name__ == '__main__':
    main()
