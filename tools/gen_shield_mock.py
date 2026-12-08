#!/usr/bin/env python3
"""4.1.1 탱커 방패 아이콘 시안 g4 (사용자 12-08 20:39 「탱커의 방패 모양도 제대로 수정해줘.」 → 답 「다 · 반쪽 채움」, skill_icons.shield).
python3 tools/gen_shield_mock.py <스킬 트리 화면 사진 410_skill_tree.png> <폰트 폴더 (Pretendard-Regular/SemiBold.ttf)>
 → docs/design/g4/g4_shield.png
줄마다: 크게 본 모양 · 게임 안 크기(1280×720, GUI 3배)의 직업 칸 줄 · 나무 뿌리 동그라미. 게임과 같게 64×64 흰 그림을 선형 보간으로 줄여 색을 입혀 얹는다.
"""
import math, os, sys
import numpy as np
from PIL import Image, ImageDraw, ImageFont

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
from skill_icons import Pen, heater as _heater



def heater(d=0.0, steps=28):
    return _heater(d, steps)


def _old_shield(p):
    """g4 를 그릴 때의 「지금」 방패 (4.1.1 시험판) — 시안을 다시 그릴 수 있게 그대로 둠."""
    pts = [(16, 13), (48, 13), (48, 30)]
    for i in range(1, 13):
        t = i / 12
        pts.append((48 - 16 * t, 30 + 24 * math.sin(t * math.pi / 2)))
    for i in range(1, 13):
        t = i / 12
        pts.append((32 - 16 * math.sin(t * math.pi / 2), 54 - 24 * t))
    p.line(pts, closed=True)
    p.line([(32, 21), (32, 45)], w=3.0)


def v_now(p):
    _old_shield(p)


def v_a(p):   # 가: 히터 방패 + 안쪽 테
    p.line(heater(), closed=True)
    p.line(heater(7.4), closed=True, w=2.6)


def v_b(p):   # 나: 히터 방패 + 십자
    p.line(heater(), closed=True)
    p.line([(32, 11.5), (32, 54.5)], w=3.4)
    p.line([(14.5, 27.5), (49.5, 27.5)], w=3.4)


def v_c(p):   # 다: 히터 방패 + 반쪽 채움
    p.line(heater(), closed=True)
    inner = heater(5.8)
    half = [(32.0, inner[0][1])] + [(x, y) for x, y in inner if x >= 32.0 - 1e-6]
    u = p.u
    p.d.polygon([(x * u, y * u) for x, y in half], fill=p.c)


def v_d(p):   # 라: 둥근 방패
    p.ring(32, 32, 25.5)
    p.ring(32, 32, 8.2, w=3.2)
    p.dot(32, 32, 2.6)
    for k in range(4):
        a = math.radians(45 + 90 * k)
        p.dot(32 + 17 * math.cos(a), 32 + 17 * math.sin(a), 2.3)


VARIANTS = [('지금 (4.1.1 시험판)', '위가 좁고 옆이 곧은 줄 — 주머니 · 표지판처럼 보임', v_now),
            ('가 · 히터 방패 + 안쪽 테', '옆이 바깥으로 부푼 호 · 아래 끝 뾰족, 안에 나란한 테', v_a),
            ('나 · 히터 방패 + 십자', '기사 방패 — 작게 봐도 가장 또렷 (추천)', v_b),
            ('다 · 히터 방패 + 반쪽 채움', '오른쪽 반을 칠함 — 무늬가 굵어 멀리서도 보임', v_c),
            ('라 · 둥근 방패', '테 · 가운데 돌기 · 징 넷 — 바이킹 방패', v_d)]


def icon64(fn):
    p = Pen(64, (255, 255, 255))
    fn(p)
    return p.done()


def gl_draw(dst, tex, x, y, size, rgb):
    """게임처럼: 64×64 그림을 size 화면 픽셀에 선형 보간(밉맵 없음)으로 그리고 색을 곱해 알파 섞기."""
    t = np.asarray(tex).astype(np.float64) / 255.0
    n = t.shape[0]
    idx = (np.arange(size) + 0.5) * n / size - 0.5
    i0 = np.clip(np.floor(idx).astype(int), 0, n - 1)
    i1 = np.clip(i0 + 1, 0, n - 1)
    f = idx - np.floor(idx)
    def lerp_rows(a):
        return a[i0] * (1 - f)[:, None, None] + a[i1] * f[:, None, None]
    rows = lerp_rows(t)                                   # (size, n, 4)
    cols = rows[:, i0] * (1 - f)[None, :, None] + rows[:, i1] * f[None, :, None]
    a = cols[..., 3:4]
    src = cols[..., :3] * (np.array(rgb) / 255.0)
    d = np.asarray(dst).astype(np.float64) / 255.0
    box = d[y:y + size, x:x + size, :3]
    d[y:y + size, x:x + size, :3] = src * a + box * (1 - a)
    return Image.fromarray((np.clip(d, 0, 1) * 255 + .5).astype(np.uint8))


def main():
    shot = Image.open(sys.argv[1]).convert('RGB')
    fonts = sys.argv[2]
    F = lambda s, b=False: ImageFont.truetype(os.path.join(fonts, 'Pretendard-SemiBold.ttf' if b else 'Pretendard-Regular.ttf'), s)
    TAB_BG, TAB_ICON = (191, 164, 114), (0x5A, 0x46, 0x30)
    ROOT_BG, GOLD = (58, 42, 24), (230, 182, 73)
    TAB_BOX, ROOT_C = (189, 99), (353.5, 638.5)
    ROW = (36, 90, 700, 152)

    W, top, rowh = 1180, 112, 170
    out = Image.new('RGB', (W, top + rowh * len(VARIANTS) + 20), (30, 23, 17))
    dr = ImageDraw.Draw(out)
    dr.text((30, 22), '탱커 방패 아이콘 시안 (g4)', font=F(30, True), fill=(236, 196, 96))
    dr.text((30, 66), '왼쪽: 크게 본 모양 · 가운데: 게임 안 크기 그대로(1280×720, GUI 3배)의 직업 칸 줄 · 오른쪽: 탱커 나무의 뿌리 동그라미',
            font=F(17), fill=(222, 210, 190))
    for k, (name, note, fn) in enumerate(VARIANTS):
        y = top + k * rowh
        if k:
            dr.line([(30, y - 8), (W - 30, y - 8)], fill=(70, 56, 42), width=1)
        dr.rounded_rectangle([30, y + 4, 30 + 140, y + 4 + 140], radius=14, fill=TAB_BG)
        big = Pen(124, TAB_ICON)
        fn(big)
        bi = big.done()
        out.paste(bi, (38, y + 12), bi)
        tex = icon64(fn)
        g = shot.copy()
        ImageDraw.Draw(g).rectangle([TAB_BOX[0], TAB_BOX[1], TAB_BOX[0] + 47, TAB_BOX[1] + 47], fill=TAB_BG)
        g = gl_draw(g, tex, TAB_BOX[0], TAB_BOX[1], 48, TAB_ICON)
        cx, cy = ROOT_C
        ImageDraw.Draw(g).ellipse([cx - 29.5, cy - 29.5, cx + 29.5, cy + 29.5], fill=ROOT_BG)
        g = gl_draw(g, tex, int(round(cx - 22.5)), int(round(cy - 22.5)), 45, GOLD)
        tabs = g.crop(ROW)
        dr.text((196, y + 2), name, font=F(21, True), fill=(240, 226, 200))
        dr.text((196, y + 32), note, font=F(16), fill=(196, 182, 160))
        out.paste(tabs, (196, y + 62))
        root = g.crop((int(cx) - 37, int(cy) - 34, int(cx) + 38, int(cy) + 38))
        out.paste(root, (W - 30 - 75 - 20, y + 34))
        dr = ImageDraw.Draw(out)
        # 탱커 칸 표시
        bx = 196 + (TAB_BOX[0] - 9 - ROW[0])
        dr.rectangle([bx - 2, y + 62 + (93 - ROW[1]) - 3, bx + 67, y + 62 + (151 - ROW[1])], outline=(236, 196, 96), width=2)
    os.makedirs(os.path.join(HERE, '..', 'docs', 'design', 'g4'), exist_ok=True)
    path = os.path.join(HERE, '..', 'docs', 'design', 'g4', 'g4_shield.png')
    out.save(path)
    print(path, out.size)


if __name__ == '__main__':
    main()
