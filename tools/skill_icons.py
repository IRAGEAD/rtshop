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


def shield(p):
    pts = [(16, 13), (48, 13), (48, 30)]
    for i in range(1, 13):
        t = i / 12
        pts.append((48 - 16 * t, 30 + 24 * math.sin(t * math.pi / 2)))
    for i in range(1, 13):
        t = i / 12
        pts.append((32 - 16 * math.sin(t * math.pi / 2), 54 - 24 * t))
    p.line(pts, closed=True)
    p.line([(32, 21), (32, 45)], w=3.0)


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
