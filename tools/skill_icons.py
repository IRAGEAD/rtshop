#!/usr/bin/env python3
"""4.1.1 스킬 트리의 직업 선 아이콘 (사용자 12-08 19:12 「글자나 아이콘을 픽셀 모양이 아닌 깔끔한 선으로」).
python3 tools/skill_icons.py  →  src/main/resources/assets/rtshop/textures/gui/skills/<직업>.png (64×64, 흰 선 — 게임에서 색을 입힘, 부드럽게 줄여 그림)
64 칸 격자에 굵기 4.4 의 둥근 선으로 그리고, 8배로 크게 그린 뒤 줄여 가장자리를 매끈하게 한다. 시안(gen_skill_font_mock.py)도 이것을 쓴다.
"""
import math, os
from PIL import Image, ImageDraw

STROKE = 4.4


class Pen:
    def __init__(self, size, col, ss=8):
        self.n = size * ss
        self.u = self.n / 64.0
        self.im = Image.new('RGBA', (self.n, self.n), (0, 0, 0, 0))
        self.d = ImageDraw.Draw(self.im)
        self.c = tuple(col[:3]) + (255,)
        self.size = size

    def _w(self, w):
        return max(1, int(round((w or STROKE) * self.u)))

    def dot(self, x, y, r):
        u = self.u
        self.d.ellipse([(x - r) * u, (y - r) * u, (x + r) * u, (y + r) * u], fill=self.c)

    def line(self, pts, w=None, closed=False):
        if closed:
            pts = list(pts) + [pts[0]]
        u = self.u
        ww = self._w(w)
        self.d.line([(x * u, y * u) for x, y in pts], fill=self.c, width=ww, joint='curve')
        r = (w or STROKE) / 2
        ends = pts if closed else [pts[0], pts[-1]]
        for x, y in ends:
            self.dot(x, y, r)
        for x, y in pts[1:-1]:
            self.dot(x, y, r * .98)

    def arc(self, cx, cy, r, a0, a1, w=None, steps=48):
        pts = [(cx + r * math.cos(math.radians(a0 + (a1 - a0) * i / steps)), cy + r * math.sin(math.radians(a0 + (a1 - a0) * i / steps))) for i in range(steps + 1)]
        self.line(pts, w)
        return pts[0], pts[-1]

    def ring(self, cx, cy, r, w=None):
        u = self.u
        self.d.ellipse([(cx - r) * u, (cy - r) * u, (cx + r) * u, (cy + r) * u], outline=self.c, width=self._w(w))

    def done(self):
        return self.im.resize((self.size, self.size), Image.LANCZOS)


def sword(p):
    d, n = (0.7071, -0.7071), (0.7071, 0.7071)
    base, tip, hw = (26, 38), (53, 11), 3.3
    near = (tip[0] - d[0] * 5, tip[1] - d[1] * 5)
    p.line([(base[0] + n[0] * hw, base[1] + n[1] * hw), (near[0] + n[0] * hw, near[1] + n[1] * hw), tip,
            (near[0] - n[0] * hw, near[1] - n[1] * hw), (base[0] - n[0] * hw, base[1] - n[1] * hw)], w=3.2, closed=True)   # 날
    p.line([(17, 33), (31, 47)])              # 코등이
    p.line([(23, 41), (15, 49)])              # 손잡이
    p.dot(12.5, 51.5, 3.4)                    # 자루 끝


def _rot(pts, deg, c=(32, 32)):
    a = math.radians(deg)
    return [(c[0] + (x - c[0]) * math.cos(a) - (y - c[1]) * math.sin(a), c[1] + (x - c[0]) * math.sin(a) + (y - c[1]) * math.cos(a)) for x, y in pts]


AXE_TILT = 40


def axe(p):
    t = AXE_TILT
    p.line(_rot([(26, 9), (26, 62)], t))      # 자루 (기울임)
    edge = []
    for i in range(17):                       # 날 끝 (바깥으로 부푼 곡선 — 위아래로 벌어짐)
        k = i / 16
        edge.append((44 + 9 * math.sin(math.pi * k), 4 + 34 * k))
    p.line(_rot([(27, 13)] + edge + [(27, 27)], t), w=3.8)
    p.line(_rot([(25, 15), (18, 17), (18, 24), (25, 25)], t), w=3.2)   # 뒤쪽 머리


# 히터 방패: 윗변은 곧고, 옆은 조금 곧게 내려오다 바깥으로 부푼 호(중심이 반대쪽 바깥에 있는 큰 원)로 아래 끝에서 뾰족하게 만난다.
SHIELD = (12.5, 51.5, 9.5, 57.5, 7.0)   # 왼쪽 · 오른쪽 · 위 · 아래 끝 · 옆이 곧게 내려오는 길이


def heater(d=0.0, steps=28):
    """방패 테두리 점들 (d > 0 이면 d 만큼 안쪽으로 나란히 — 호는 중심이 같고 반지름만 d 작아 정확히 나란하다).
    순서: 왼쪽 위 → 왼쪽 옆 → 아래 끝 → 오른쪽 옆 → 오른쪽 위."""
    x0, x1, top, bottom, straight = SHIELD
    mid = (x0 + x1) / 2
    y0 = top + straight
    H = bottom - y0
    c = (x0 * x0 - mid * mid - H * H) / (2 * (x0 - mid))     # 왼쪽 호의 중심 x
    R = c - x0 - d
    yb = y0 + math.sqrt(max(R * R - (c - mid) ** 2, 0))       # 안쪽 호 둘이 만나는 아래 끝
    tb = math.atan2(yb - y0, mid - c)
    left = [(c + R * math.cos(math.pi - (math.pi - tb) * i / steps), y0 + R * math.sin(math.pi - (math.pi - tb) * i / steps)) for i in range(steps + 1)]
    right = [(2 * mid - x, y) for x, y in reversed(left)]
    return [(x0 + d, top + d)] + left + right[1:] + [(x1 - d, top + d)]


def shield(p):
    # 12-08 20:39 사용자 「탱커의 방패 모양도 제대로」 → 시안 g4 「다 · 히터 방패 + 반쪽 채움」
    # (전에는 위가 좁고 옆이 곧은 줄이라 주머니 · 표지판처럼 보였다)
    p.line(heater(), closed=True)
    inner = heater(5.8)
    half = [(32.0, inner[0][1])] + [(x, y) for x, y in inner if x >= 32.0 - 1e-6]   # 안쪽 테두리의 오른쪽 반
    u = p.u
    p.d.polygon([(x * u, y * u) for x, y in half], fill=p.c)


def bow(p):
    # 12-08 사용자 「궁수의 아이콘처럼 이상한 부분」: 화살이 시위 쪽을 향해 거꾸로였다 → 시위를 당긴 활, 화살은 활 등(배) 쪽으로
    a, b = p.arc(20, 32, 28, -62, 62)         # 활대 (오른쪽으로 부풂)
    p.line([a, (14, 32), b], w=2.2)          # 당긴 시위
    p.line([(14, 32), (58, 32)], w=3.2)       # 화살대
    p.line([(51.5, 26.5), (58.5, 32), (51.5, 37.5)], w=3.2)   # 촉
    p.line([(8.5, 27.5), (13, 32), (8.5, 36.5)], w=2.6)       # 깃


def book(p):
    p.line([(9, 22), (31, 26), (31, 54), (9, 50)], closed=True, w=3.8)
    p.line([(55, 22), (33, 26), (33, 54), (55, 50)], closed=True, w=3.8)
    p.line([(14, 33), (26, 35)], w=2.4)
    p.line([(14, 40), (26, 42)], w=2.4)
    p.line([(50, 33), (38, 35)], w=2.4)
    u = p.u   # 반짝임 (네 갈래 별)
    star = [(32, 1.5), (34.3, 7.2), (40, 9.5), (34.3, 11.8), (32, 17.5), (29.7, 11.8), (24, 9.5), (29.7, 7.2)]
    p.d.polygon([(x * u, y * u) for x, y in star], fill=p.c)


def wheat(p):
    p.line([(32, 58), (32, 12)], w=3.6)
    for y in (17, 27, 37):
        p.line([(32, y + 6), (23, y), (22, y - 6)], w=3.2)
        p.line([(32, y + 6), (41, y), (42, y - 6)], w=3.2)
    p.line([(32, 12), (32, 5)], w=3.2)
    p.line([(32, 47), (24, 42)], w=2.6)


def fish(p):
    pts = []
    for i in range(41):
        a = math.radians(i * 9)
        pts.append((27 + 17 * math.cos(a), 32 + 11 * math.sin(a)))
    p.line(pts, closed=True, w=4.0)
    p.line([(43, 32), (56, 21), (56, 43)], closed=True, w=4.0)
    p.dot(19, 29, 2.6)


def pickaxe(p):
    p.line([(13, 53), (40, 26)])              # 자루
    p.arc(21.6, 44.4, 27, -99, 9)             # 머리 (자루 끝을 가로지르는 초승달, 끝은 둥글게)


def pot(p):
    p.line([(12, 29), (52, 29)])              # 테두리
    body = [(15, 29)]
    for i in range(1, 17):
        t = i / 16
        a = math.pi * t
        body.append((32 - 17 * math.cos(a), 31 + 21 * math.sin(a) * .95))
    body.append((49, 29))
    p.line(body)
    p.line([(8, 32), (13, 32)], w=3.6)
    p.line([(51, 32), (56, 32)], w=3.6)
    for x in (22, 32, 42):                    # 김 — 셋 다 같은 쪽으로 한 번 굽이 (여러 번 꺾으면 작게 볼 때 「$」 처럼 보였다)
        pts = [(x + 2.2 * math.sin(i / 12 * math.pi * 2), 24 - i * 1.15) for i in range(13)]
        p.line(pts, w=2.8)


ICONS = {'swordsman': sword, 'warrior': axe, 'tank': shield, 'archer': bow, 'mage': book,
         'farmer': wheat, 'fisher': fish, 'miner': pickaxe, 'cook': pot}


def render(job, size=64, col=(255, 255, 255)):
    p = Pen(size, col)
    ICONS[job](p)
    return p.done()


def main():
    out = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'src', 'main', 'resources', 'assets', 'rtshop', 'textures', 'gui', 'skills')
    os.makedirs(out, exist_ok=True)
    for job in ICONS:
        render(job).save(os.path.join(out, job + '.png'))
    print('icons:', len(ICONS))


if __name__ == '__main__':
    main()
