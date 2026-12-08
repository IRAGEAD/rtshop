#!/usr/bin/env python3
"""4.1.1 스킬 트리 화면 — 배치는 4.1.0 그대로, 글자 · 아이콘 · 원 · 선을 매끈하게 (사용자 12-08 19:12). 글꼴 시안 셋.
python3 tools/gen_skill_font_mock.py <글꼴 폴더> [나가는 폴더]  →  g3_1_pretendard.png · g3_2_nanum.png · g3_3_serif.png
1920×1080 화면 · GUI 크기 4 (화면 시험과 같은 크기). SkillTreeScreen 의 자리 계산을 그대로 옮겨 그린다 (가죽 틀 · 양피지는 모드의 그림 그대로).
글꼴 폴더: Pretendard-Regular.ttf · Pretendard-SemiBold.ttf · nanum-gothic-{korean,latin}-{400,700}-normal.woff (없으면 그 시안을 건너뜀).
"""
import math, os, sys
from PIL import Image, ImageDraw, ImageFont
from fontTools.ttLib import TTFont, TTCollection
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import skill_icons  # noqa: E402

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..')
TEX = os.path.join(ROOT, 'src', 'main', 'resources', 'assets', 'rtshop', 'textures', 'gui', 'medieval')
FONTS = sys.argv[1] if len(sys.argv) > 1 else '/tmp/fonts/pick'
OUT = sys.argv[2] if len(sys.argv) > 2 else os.path.join(ROOT, 'docs', 'design', 'g3')
K = 8                       # 그림 칸 하나 = GUI 1 칸의 8배 → 마지막에 ½ 로 줄여 GUI 크기 4
GW, GH = 480, 270
W, H = 470, 262
FX, FY = (GW - W) // 2, (GH - H) // 2


def rgba(c):
    if isinstance(c, tuple):
        return c if len(c) == 4 else c + (255,)
    a = (c >> 24) & 255
    return ((c >> 16) & 255, (c >> 8) & 255, c & 255, a if a else 255)


C_SHADOW, C_GOLD, C_GOLD_DARK = 0xFF140B05, 0xFFE8B84A, 0xFFA87A22
C_PARCH, C_PARCH_DARK, C_PARCH_SHADE, C_PARCH_HI = 0xFFEADBB5, 0xFFD9C592, 0xFFBFA472, 0xFFF6EBCB
C_INK, C_INK_SOFT, C_CREAM, C_RED, C_GREEN = 0xFF3A2814, 0xFF7A6240, 0xFFE9DCBC, 0xFFA02C1E, 0xFF2F6B24


class Font:
    """글자마다 가진 글꼴을 고른다 (한글 · 라틴이 다른 파일인 글꼴)."""

    def __init__(self, files):
        self.files = files      # [(경로, 번호)]
        self.cmaps = []
        for path, idx in files:
            f = TTCollection(path).fonts[idx] if path.endswith('.ttc') else TTFont(path)
            self.cmaps.append(set(f.getBestCmap().keys()))
        self.cache = {}

    def at(self, i, px):
        k = (i, px)
        if k not in self.cache:
            path, idx = self.files[i]
            self.cache[k] = ImageFont.truetype(path, px, index=idx)
        return self.cache[k]

    def runs(self, text):
        out = []
        for ch in text:
            i = next((n for n, cm in enumerate(self.cmaps) if ord(ch) in cm), 0)
            if out and out[-1][0] == i:
                out[-1][1] += ch
            else:
                out.append([i, ch])
        return out


class Screen:
    def __init__(self, font, bold):
        self.im = Image.new('RGBA', (GW * K, GH * K), (12, 10, 8, 255))
        self.d = ImageDraw.Draw(self.im, 'RGBA')
        self.font, self.bold = font, bold
        self.tex = {n: Image.open(os.path.join(TEX, n + '.png')).convert('RGBA') for n in ('leather', 'parchment', 'button')}

    # ---- 바탕
    def fill(self, x0, y0, x1, y1, c):
        self.d.rectangle([x0 * K, y0 * K, x1 * K - 1, y1 * K - 1], fill=rgba(c))

    def grad(self, x0, y0, x1, y1, c0, c1):
        a, b = rgba(c0), rgba(c1)
        n = int((y1 - y0) * K)
        for i in range(n):
            t = i / max(1, n - 1)
            col = tuple(int(a[k] + (b[k] - a[k]) * t) for k in range(4))
            self.d.line([x0 * K, y0 * K + i, x1 * K - 1, y0 * K + i], fill=col)

    def tile(self, name, x, y, w, h, tint=(1, 1, 1)):
        t = self.tex[name]
        piece = Image.new('RGBA', (w, h))
        for ty in range(0, h, 128):
            for tx in range(0, w, 128):
                piece.paste(t, (tx, ty))
        if tint != (1, 1, 1):
            r, g, b, a = piece.split()
            r = r.point(lambda v: int(v * tint[0]))
            g = g.point(lambda v: int(v * tint[1]))
            b = b.point(lambda v: int(v * tint[2]))
            piece = Image.merge('RGBA', (r, g, b, a))
        self.im.alpha_composite(piece.resize((w * K, h * K), Image.NEAREST), (int(x * K), int(y * K)))
        self.d = ImageDraw.Draw(self.im, 'RGBA')

    def wood(self, x, y, w, h):
        self.fill(x - 3, y - 2, x + w + 3, y + h + 4, 0x66000000)
        self.fill(x - 2, y - 2, x + w + 2, y + h + 2, C_SHADOW)
        self.tile('leather', x, y, w, h)
        self.fill(x, y, x + w, y + 1, 0x50FFD9A0)
        self.fill(x, y, x + 1, y + h, 0x40FFD9A0)
        self.fill(x, y + h - 1, x + w, y + h, 0x80000000)
        self.fill(x + w - 1, y, x + w, y + h, 0x70000000)
        k = 5
        self.fill(x + k, y + k, x + w - k, y + k + 1, 0x70000000)
        self.fill(x + k, y + h - k - 1, x + w - k, y + h - k, 0x30FFD9A0)
        self.fill(x + k, y + k, x + k + 1, y + h - k, 0x70000000)
        self.fill(x + w - k - 1, y + k, x + w - k, y + h - k, 0x30FFD9A0)

    def band(self, x0, y0, x1, y1):
        self.tile('leather', x0, y0, x1 - x0, y1 - y0, (.62, .58, .55))
        self.fill(x0, y0, x1, y0 + 1, 0x90000000)
        self.fill(x0, y1 - 1, x1, y1, 0x40FFD9A0)

    def bevel(self, x, y, w, h, fill, hi, lo):
        self.fill(x, y, x + w, y + h, lo)
        self.fill(x, y, x + w - 1, y + h - 1, hi)
        if fill in (C_PARCH, C_PARCH_DARK, C_PARCH_HI):
            c = .9 if fill == C_PARCH_DARK else 1.0 if fill == C_PARCH_HI else .97
            self.tile('parchment', x + 1, y + 1, w - 2, h - 2, (c, c * (.98 if fill == C_PARCH_DARK else 1), c * (.94 if fill == C_PARCH_DARK else 1)))
            if fill == C_PARCH_HI:
                self.fill(x + 1, y + 1, x + w - 1, y + h - 1, 0x22FFFFFF)
            if w >= 40 and h >= 30:
                self.grad(x + 1, y + 1, x + w - 1, y + 5, 0x24724A1C, 0x00724A1C)
                self.grad(x + 1, y + h - 5, x + w - 1, y + h - 1, 0x00724A1C, 0x24724A1C)
                for k in range(4):
                    a = (0x24 * (4 - k) // 4) << 24 | 0x724A1C
                    self.fill(x + 1 + k, y + 1, x + 2 + k, y + h - 1, a)
                    self.fill(x + w - 2 - k, y + 1, x + w - 1 - k, y + h - 1, a)
            return
        self.fill(x + 1, y + 1, x + w - 1, y + h - 1, fill)

    def button(self, x, y, w, h, label, enabled=True):
        v = 0 if enabled else 32
        c = min(4, w // 2, h // 2)
        t = self.tex['button']
        piece = Image.new('RGBA', (w, h))
        mid_w, mid_h = 64 - 2 * c, 16 - 2 * c
        for row in range(3):
            if row == 0:
                ty, th, tv = 0, c, v
            elif row == 2:
                ty, th, tv = h - c, c, v + 16 - c
            else:
                ty, th, tv = c, h - 2 * c, v + c
            for yy in range(0, th, mid_h):
                hh = min(mid_h, th - yy) if row == 1 else th
                piece.paste(t.crop((0, tv, c, tv + hh)), (0, ty + yy))
                piece.paste(t.crop((64 - c, tv, 64, tv + hh)), (w - c, ty + yy))
                for xx in range(c, w - c, mid_w):
                    ww = min(mid_w, w - c - xx)
                    piece.paste(t.crop((c, tv, c + ww, tv + hh)), (xx, ty + yy))
                if row != 1:
                    break
        self.im.alpha_composite(piece.resize((w * K, h * K), Image.NEAREST), (x * K, y * K))
        self.d = ImageDraw.Draw(self.im, 'RGBA')
        self.text(label, x + w / 2, y + h / 2, 0xFFE2D3B2 if enabled else 0xFFB8A888, 8.0, anchor='mm')

    # ---- 매끈한 글자 (GUI 칸 단위 · em 크기)
    def _font(self, bold):
        return self.bold if bold else self.font

    def width(self, s, em=8.0, bold=False):
        f = self._font(bold)
        return sum(f.at(i, int(em * K)).getlength(t) for i, t in f.runs(s)) / K

    def text(self, s, x, y, col, em=8.0, bold=False, anchor='l', shadow=False):
        """y = 글자 상자의 위 (MC drawString 과 같은 기준). anchor 'l' · 'r' · 'm'(가운데) · 'mm'(가운데 · 세로 가운데)."""
        f = self._font(bold)
        px = int(em * K)
        w = self.width(s, em, bold)
        x0 = x if anchor == 'l' else x - w if anchor == 'r' else x - w / 2
        base = (y + em * .86) if anchor != 'mm' else (y + em * .36)
        for dx, dy, c in ([(0.35, 0.35, (0, 0, 0, 150))] if shadow else []) + [(0, 0, rgba(col))]:
            cx = x0
            for i, t in f.runs(s):
                ft = f.at(i, px)
                self.d.text(((cx + dx) * K, (base + dy) * K), t, font=ft, fill=c, anchor='ls')
                cx += ft.getlength(t) / K

    def wrap(self, s, width, em=8.0):
        out, cur = [], ''
        for word in s.split(' '):
            nxt = (cur + ' ' + word) if cur else word
            if self.width(nxt, em) <= width or not cur:
                cur = nxt
            else:
                out.append(cur)
                cur = word
        if cur:
            out.append(cur)
        return out

    # ---- 매끈한 모양
    def disc(self, cx, cy, r, col):
        self.d.ellipse([(cx - r) * K, (cy - r) * K, (cx + r) * K, (cy + r) * K], fill=rgba(col))

    def ring(self, cx, cy, r, w, col):
        self.d.ellipse([(cx - r) * K, (cy - r) * K, (cx + r) * K, (cy + r) * K], outline=rgba(col), width=max(1, int(w * K)))

    def line(self, x0, y0, x1, y1, w, col):
        self.d.line([x0 * K, y0 * K, x1 * K, y1 * K], fill=rgba(col), width=max(1, int(w * K)))

    def diamond(self, cx, cy, r, col):
        self.d.polygon([(cx * K, (cy - r) * K), ((cx + r) * K, cy * K), (cx * K, (cy + r) * K), ((cx - r) * K, cy * K)], fill=rgba(col))

    def icon(self, job, x, y, size, col):
        im = skill_icons.render(job, int(size * K), rgba(col)[:3])
        self.im.alpha_composite(im, (int(x * K), int(y * K)))
        self.d = ImageDraw.Draw(self.im, 'RGBA')

    def done(self):
        return self.im.resize((GW * K // 2, GH * K // 2), Image.LANCZOS).convert('RGB')


BR = [('날', 0xEC7860, ['치명 피해 +4%', '치명 피해 +4%', '치명 피해 +6%', '치명 피해 +6%', '치명 피해 +8%']),
      ('흐름', 0x6EBEEC, ['공격 속도 +3%', '이동 속도 +2%', '공격 속도 +4%', '이동 속도 +3%', '공격 속도 +5%']),
      ('막기', 0x96D678, ['받는 피해 -2%', '밀림 저항 +5%', '받는 피해 -3%', '최대 체력 +2', '받는 피해 -4%'])]
TAKEN = [2, 1, 1]
JOBS = ['swordsman', 'warrior', 'tank', 'archer', 'mage', 'farmer', 'fisher', 'miner', 'cook']


def argb(rgb, a=255):
    return (a << 24) | (rgb & 0xFFFFFF)


def dim(rgb, f):
    return (int(((rgb >> 16) & 255) * f) << 16) | (int(((rgb >> 8) & 255) * f) << 8) | int((rgb & 255) * f)


def draw(font, bold, title, note):
    s = Screen(font, bold)
    s.grad(0, 0, GW, GH, 0xC0101010, 0xD0101010)
    s.wood(FX, FY, W, H)
    s.band(FX + 5, FY + 4, FX + W - 5, FY + 23)
    s.fill(FX + 5, FY + 22, FX + W - 5, FY + 23, C_GOLD_DARK)
    s.text('검사 · 스킬 트리', FX + 10, FY + 7.5, C_GOLD, 9.5, bold=True, shadow=True)
    bw = 54
    bx = FX + W - 10 - bw
    s.button(bx, FY + 6, bw, 14, '1점 사기')
    s.text('스킬 포인트 2', bx - 6, FY + 5, C_GOLD, 8.5, bold=True, anchor='r', shadow=True)
    s.text('마크 경험치 2,000 · 다음 1점 300', bx - 6, FY + 15, C_CREAM, 6.2, anchor='r')
    # 직업 칸
    y = FY + 27
    for i, job in enumerate(JOBS):
        x = FX + 8 + i * 24 + (6 if i >= 5 else 0)
        s.bevel(x, y, 22, 20, C_PARCH if i == 0 else C_PARCH_SHADE, C_PARCH_HI, C_SHADOW)
        s.icon(job, x + 3, y + 2, 16, 0xFF3A2814 if i == 0 else 0xFF5A4630)
        if job in ('swordsman', 'farmer'):
            s.fill(x + 3, y + 17, x + 19, y + 19, 0xFF3FA34D)
    x = FX + 8 + 8 * 24 + 6 + 22 + 8
    s.text('지금 직업', x, y + 1.5, C_CREAM, 7.0)
    s.text('찍은 칸 4 / 16 · 쓴 점수 4 / 32', x, y + 10.5, C_PARCH_SHADE, 7.0)
    # 나무 판
    tx, ty, tw, th = FX + 6, FY + 50, W - 18 - 159, H - 50 - 7
    s.fill(tx, ty, tx + tw, ty + th, 0xFF1E1610)
    s.fill(tx, ty, tx + tw, ty + 1, 0xFF0C0804)
    s.fill(tx, ty, tx + 1, ty + th, 0xFF0C0804)
    s.fill(tx, ty + th - 1, tx + tw, ty + th, 0xFF5A4630)
    s.fill(tx + tw - 1, ty, tx + tw, ty + th, 0xFF5A4630)
    gap = max(40, (tw - 36 - 78) // 2)
    col = lambda b: tx + 36 + b * gap
    root_y = ty + th - 16
    top, bottom = ty + 26, root_y - 30
    row = lambda t: top if t >= 5 else bottom - (bottom - top - 26) * t // 4
    R = 7
    # 선 (곧게, 부드럽게)
    for b, (nm, c, labels) in enumerate(BR):
        on0 = TAKEN[b] > 0
        s.line(col(1), root_y - 10, col(b), row(0) + R, 2, argb(c) if on0 else 0xFF4A3C2E)
        for t in range(1, 5):
            s.line(col(b), row(t) + R, col(b), row(t - 1) - R, 2, argb(c) if TAKEN[b] > t else 0xFF4A3C2E)
        s.line(col(b), row(4) - R, col(1), row(5) + R, 1.2, 0xFF4A3C2E)
    s.disc(col(1), root_y, 11, 0xFF3A2A18)
    s.ring(col(1), root_y, 11, 1, C_GOLD)
    s.icon('swordsman', col(1) - 7, root_y - 7, 14, C_GOLD)
    for b, (nm, c, labels) in enumerate(BR):
        w = s.width(nm, 8.0, True)
        ly = row(0) + R + 3
        s.fill(col(b) - w / 2 - 3, ly - 1, col(b) + w / 2 + 3, ly + 9, 0xFF1E1610)
        s.text(nm, col(b), ly - .5, argb(c), 8.0, bold=True, anchor='m')
        for t in range(5):
            cx, cy = col(b), row(t)
            st = 0 if t < TAKEN[b] else 1 if t == TAKEN[b] else 2
            if (b, t) == (0, 2):
                s.ring(cx, cy, R + 3, 1, 0xFFF6EBCB)
            if st == 0:
                s.disc(cx, cy, R, argb(c))
                s.ring(cx, cy, R, 1, 0xFFF0D898)
            else:
                s.disc(cx, cy, R, 0xFF2A2018)
                s.ring(cx, cy, R, 1, argb(c) if st == 1 else 0xFF5A4A3A)
                if st == 1:
                    s.ring(cx, cy, R + 2, .8, argb(c, 120))
            tc = 0xFFEFE2C2 if st == 0 else 0xFFD8C8A4 if st == 1 else 0xFF8A7A62
            s.text(labels[t], cx + R + 3, cy - 3.6, tc, 6.4)
    s.diamond(col(1), row(5), 11, 0xFF6A5A48)
    s.diamond(col(1), row(5), 9, 0xFF2A2018)
    s.text('검성의 일격', col(1), row(5) - R - 14, 0xFFB8A070, 7.2, bold=True, anchor='m')
    legend = '아래부터 차례로 · 빛나는 테 = 지금 찍을 수 있음'
    room = col(1) - 16 - tx - 6
    while s.width(legend, 5.6) > room and len(legend) > 2:
        legend = legend[:-2] + '…'
    s.text(legend, tx + 5, ty + th - 10, 0xFF8A7A62, 5.6)
    # 설명 판
    ix, iw = tx + tw + 6, 159
    s.bevel(ix, ty, iw, th, C_PARCH, C_PARCH_HI, C_PARCH_SHADE)
    y = ty + 6
    s.text('날 3', ix + 7, y, argb(dim(0xEC7860, .55)), 8.0, bold=True)
    y += 12
    for ln in s.wrap('▲ 검으로 낸 치명타의 피해 +6%', iw - 14, 8.0):
        s.text(ln, ix + 7, y, C_GREEN, 8.0)
        y += 10
    y += 3
    for r in ('• 스킬 포인트 2점', '• 필요: 같은 갈래의 아래 칸'):
        s.text(r, ix + 7, y, C_INK_SOFT, 7.6)
        y += 10
    s.button(ix + iw - 66, y + 4, 60, 16, '찍기')
    for k, ln in enumerate(s.wrap('되돌리기: 직업 안내인 앞에서 (10,000 G, 찍은 점수는 돌려받음)', iw - 14, 7.4)):
        s.text(ln, ix + 7, ty + th - 27 + k * 10, C_INK_SOFT, 7.4)
    im = s.done()
    # 시안 이름 띠
    sheet = Image.new('RGB', (im.width, im.height + 120), (24, 18, 14))
    sheet.paste(im, (0, 120))
    d = ImageDraw.Draw(sheet)
    head = ImageFont.truetype('/usr/share/fonts/opentype/noto/NotoSerifCJK-Bold.ttc', 44, index=1)
    sub = ImageFont.truetype('/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc', 26, index=1)
    d.text((30, 22), title, font=head, fill=(246, 220, 150))
    d.text((30, 78), note, font=sub, fill=(190, 172, 140))
    return sheet


def main():
    os.makedirs(OUT, exist_ok=True)
    fp = lambda n: os.path.join(FONTS, n)
    serif = '/usr/share/fonts/opentype/noto/NotoSerifCJK-%s.ttc'
    opts = [
        ('g3_1_pretendard.png', [(fp('Pretendard-Regular.ttf'), 0)], [(fp('Pretendard-SemiBold.ttf'), 0)],
         '시안 가 · 프리텐다드 (고딕, 추천)', '배치는 4.1.0 그대로 · 글자 · 원 · 선 · 직업 아이콘을 매끈하게 — 반듯하고 또렷한 요즘 화면 글꼴 (1920×1080 · GUI 크기 4)'),
        ('g3_2_nanum.png', [(fp('nanum-gothic-korean-400-normal.woff'), 0), (fp('nanum-gothic-latin-400-normal.woff'), 0), (fp('Pretendard-Regular.ttf'), 0)],
         [(fp('nanum-gothic-korean-700-normal.woff'), 0), (fp('nanum-gothic-latin-700-normal.woff'), 0), (fp('Pretendard-SemiBold.ttf'), 0)],
         '시안 나 · 나눔고딕 (고딕)', '배치는 4.1.0 그대로 · 같은 매끈한 원 · 선 · 아이콘 — 조금 둥글고 부드러운 익숙한 글꼴'),
        ('g3_3_serif.png', [(serif % 'Regular', 1)], [(serif % 'SemiBold', 1)],
         '시안 다 · 본명조 (바탕 · 명조)', '배치는 4.1.0 그대로 · 같은 매끈한 원 · 선 · 아이콘 — 붓끝이 있는 책 글꼴 (옛 이야기 · 판타지 느낌, 작은 글씨는 조금 가늘게 보임)'),
    ]
    for name, reg, bold, title, note in opts:
        if not all(os.path.exists(p) for p, _ in reg + bold):
            print('skip', name)
            continue
        draw(Font(reg), Font(bold), title, note).save(os.path.join(OUT, name))
        print('ok', name)


if __name__ == '__main__':
    main()
