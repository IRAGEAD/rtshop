#!/usr/bin/env python3
"""EC-4 장비 의뢰 — 「의뢰를 끝낼 때마다 묶음에서 하나 고르기」 화면 시안 세 가지 (고르기용 그림, docs/plan_gear_1207.md 2-3 「나」).
python3 tools/gen_commission_mock.py [나가는 폴더]  →  c1_1_shelf.png · c1_2_cards.png · c1_3_book.png
"""
import math, os, sys
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from gen_party_mock import C, S, F, world, sheet, caption, button, GOLD, GOLD_HI, GOLD_LO, CREAM, DIM, INK, INK2, RED, GREEN, YEL  # noqa: E402
from PIL import Image, ImageDraw, ImageFilter  # noqa: E402

OUT = sys.argv[1] if len(sys.argv) > 1 else 'docs/design/c1'
BLUE = (159, 208, 255)
PURPLE = (196, 150, 255)
ORANGE = (255, 170, 80)

# 4장 묶음 (plan_gear_1207 2-2): 이름, 갈래, 그림, 빛깔, 공격/방어, 상점 값(만 G), 표시
#   표시: '' · 'seen' (빌려 써 본 장비 ★) · 'got' (이미 고름) · 'rec' (내 직업 추천)
ITEMS = [
    ('황혼의 돌풍', '검 · 아이언 스펠북', 'sword', (120, 190, 255), '공격 13 · 속도 1.4', 26.8, 'rec'),
    ('헬레이저', '검 · 아이언 스펠북', 'sword', (255, 110, 70), '공격 13 · 속도 1.4', 26.8, 'seen'),
    ('블랙스타', '검 · WoM', 'sword', (90, 80, 130), '공격 9 · 속도 1.3', 10.6, ''),
    ('문리스', '검 · WoM', 'sword', (200, 210, 230), '공격 7 · 속도 1.7', 9.3, ''),
    ('고통받는 정신', '검 · WoM', 'sword', (170, 60, 90), '공격 9 · 속도 1.3', 10.6, 'got'),
    ('네더라이트 대도끼', '도끼 · WoM', 'axe', (110, 90, 90), '공격 12 · 속도 1.05', 25.0, ''),
    ('네더라이트 가면', '머리 · WoM', 'helm', (100, 84, 84), '방어 2 · 강도 1.5', 33.7, ''),
    ('네더라이트 수갑', '몸 · WoM', 'chest', (100, 84, 84), '방어 4 · 체력 +10', 30.5, ''),
    ('네더라이트 허리띠', '다리 · WoM', 'legs', (100, 84, 84), '방어 3 · 강도 1.5', 30.5, ''),
    ('네더라이트 사슬', '발 · WoM', 'boots', (100, 84, 84), '방어 1 · 강도 1.5', 30.8, ''),
    ('에메랄드 귀걸이', '머리 · WoM', 'helm', (70, 200, 120), '방어 2 · 강도 1.25', 26.1, ''),
    ('에메랄드 차크라', '몸 · WoM', 'chest', (70, 200, 120), '방어 4 · 체력 +8', 27.5, ''),
    ('에메랄드 태셋', '다리 · WoM', 'legs', (70, 200, 120), '방어 3 · 강도 1.25', 27.2, ''),
    ('에메랄드 발찌', '발 · WoM', 'boots', (70, 200, 120), '방어 1 · 강도 1.25', 23.4, ''),
]
CHAIN = [('괴수의 뿔', 'done'), ('고대 금속', 'done'), ('위더라이트', 'now'), ('수호의 건틀릿', 'todo'), ('저주 주괴', 'todo')]


def icon(c, x, y, sz, kind, col, dim=False):
    """간단한 16칸 픽셀 그림 (무기 · 갑옷 갈래만 알아보게)."""
    u = sz / 16
    if dim: col = tuple(int(sum(col) / 3 * .55) for _ in range(3))
    dark = tuple(int(v * .55) for v in col); hi = tuple(min(255, int(v * 1.3 + 30)) for v in col)
    handle = (110, 76, 44) if not dim else (70, 64, 58)
    px = lambda cx, cy, w=1, h=1, cc=col: c.rect(x + cx * u, y + cy * u, x + (cx + w) * u, y + (cy + h) * u, fill=tuple(cc) + (255,))
    if kind == 'sword':
        for i in range(10): px(5 + i, 10 - i, 1, 1, hi if i % 3 == 0 else col); px(6 + i, 10 - i, 1, 1, dark)
        px(3, 10, 4, 1, (200, 170, 80) if not dim else (90, 86, 80)); px(4, 9, 1, 3, (200, 170, 80) if not dim else (90, 86, 80))
        px(2, 12, 2, 2, handle); px(1, 14, 2, 1, handle)
    elif kind == 'axe':
        for i in range(12): px(3 + i, 14 - i, 1, 1, handle)
        px(9, 1, 5, 7, col); px(8, 2, 1, 5, dark); px(13, 0, 2, 9, hi); px(10, 3, 3, 3, dark)
    elif kind == 'helm':
        px(3, 4, 10, 6, col); px(4, 3, 8, 1, hi); px(3, 10, 3, 3, dark); px(10, 10, 3, 3, dark); px(5, 7, 6, 1, (20, 16, 14))
    elif kind == 'chest':
        px(2, 3, 4, 3, dark); px(10, 3, 4, 3, dark); px(4, 3, 8, 11, col); px(6, 3, 4, 2, (20, 16, 14)); px(5, 7, 6, 1, hi)
    elif kind == 'legs':
        px(4, 2, 8, 3, col); px(4, 5, 3, 10, col); px(9, 5, 3, 10, col); px(4, 2, 8, 1, hi); px(6, 5, 1, 10, dark)
    elif kind == 'boots':
        px(3, 6, 3, 6, col); px(10, 6, 3, 6, col); px(2, 12, 5, 2, dark); px(9, 12, 5, 2, dark)
    elif kind == 'staff':
        for i in range(12): px(3 + i * .8, 14 - i, 1, 1, handle)
        c.d.ellipse([S(x + 9.6 * u), S(y + .6 * u), S(x + 14.4 * u), S(y + 5.4 * u)], fill=tuple(col) + (255,))
    elif kind == 'bow':
        c.d.arc([S(x + 2 * u), S(y + 1 * u), S(x + 14 * u), S(y + 15 * u)], 300, 60, fill=tuple(handle) + (255,), width=max(1, S(u * 1.4)))


def slot(c, x, y, sz, it, sel=False):
    name, kind_txt, kind, col, stat, price, mark = it
    got = mark == 'got'
    c.rect(x, y, x + sz, y + sz, fill=((58, 42, 26) if not sel else (96, 70, 34)) + (255,), r=1)
    c.rect(x, y, x + sz, y + sz, outline=(GOLD_HI if sel else GOLD_LO) + (255,), width=.9 if sel else .5, r=1)
    icon(c, x + sz * .14, y + sz * .14, sz * .72, kind, col, dim=got)
    if mark == 'seen': c.star(x + 3.6, y + 3.6, 3.0, GOLD_HI)
    if mark == 'rec': c.rect(x + sz - 9, y + .6, x + sz - .6, y + 5.4, fill=(70, 140, 80, 255), r=.8); c.text(x + sz - 4.8, y + .7, '추천', 3.6, CREAM, anchor='ma', shadow=False)
    if got: c.text(x + sz - 2, y + sz - 7, '✓', 6, GREEN, bold=True, anchor='ra')


def chain_bar(c, x, y, w, small=False):
    n = len(CHAIN); step = w / n
    for i, (t, st) in enumerate(CHAIN):
        cx = x + step * i + step / 2
        if i < n - 1: c.rect(cx, y + 4.6, cx + step, y + 5.4, fill=(GOLD if st == 'done' else (90, 74, 56)) + (255,))
        col = GREEN if st == 'done' else (GOLD_HI if st == 'now' else (110, 96, 80))
        c.d.ellipse([S(cx - 5), S(y), S(cx + 5), S(y + 10)], fill=INK + (255,), outline=col + (255,), width=max(1, S(.8)))
        c.text(cx, y + .6, '✓' if st == 'done' else str(i + 1), 6 if st == 'done' else 5.6, col, bold=True, anchor='ma', shadow=False)
        if not small or st == 'now': c.text(cx, y + 12.5, t, 5.0 if small else 5.4, CREAM if st != 'todo' else DIM, anchor='ma', bold=st == 'now')


def forge_bg(c, x, y, w, h, seed=31, blur=2.5, k=.42):
    """흐린 저녁 장면 + 오른쪽 아래 화덕 불빛 (틀 안에만)."""
    bg = world(int(w * 2), int(h * 2), seed=seed, dusk=True).filter(ImageFilter.GaussianBlur(blur)).point(lambda q: int(q * k))
    bg = bg.resize((S(w), S(h))).convert('RGBA')
    glow = Image.new('RGBA', bg.size, (0, 0, 0, 0)); gd = ImageDraw.Draw(glow)
    gd.ellipse([S(w * .74), S(h * .55), S(w * 1.06), S(h * 1.25)], fill=(255, 120, 40, 80))
    bg = Image.alpha_composite(bg, glow.filter(ImageFilter.GaussianBlur(S(12))))
    c.im.paste(bg.convert('RGB'), (S(x), S(y))); c.d = ImageDraw.Draw(c.im, 'RGBA')
    c.rect(x, y, x + w, y + h, outline=GOLD_LO + (255,), width=.5)


def stat_row(c, x, y, label, mine, new, unit='', w=120):
    c.text(x, y, label, 5.8, DIM)
    c.text(x + 34, y, '%s%s' % (new, unit), 6.2, CREAM, bold=True)
    d = new - mine
    if d:
        c.text(x + 58, y + .2, ('▲ %g' if d > 0 else '▼ %g') % abs(d), 5.6, GREEN if d > 0 else RED, bold=True)
    c.text(x + 84, y + .2, '지금 %g' % mine, 5.2, DIM)


# ---------------------------------------------------------------- 가 · 진열대 (목록 + 자세히)

def img_shelf():
    W, H = 640, 372
    c = sheet(W, H, 'EC-4 장비 의뢰 · 시안 가 — 진열대 (목록 + 자세히)',
              '의뢰 하나를 끝내면 대장장이 브람이 묶음의 장비를 진열대에 늘어놓고 하나를 고르게 함 (plan_gear_1207 2-3 「나」). 4장 묶음 · 의뢰 3번째를 끝낸 때')
    x, y, w, h = 14, 48, 612, 250
    forge_bg(c, x, y, w, h)
    px, py, pw, ph = x + 18, y + 10, w - 36, h - 20
    c.panel(px, py, px + pw, py + ph, a=244, r=2)
    c.text(px + 10, py + 6, '대장장이 브람 · 장비 의뢰', 10, GOLD_HI, serif=True)
    c.text(px + 10, py + 20, '4장 묶음 「이름 없는 아들의 대장간」 — 의뢰 3 「위더라이트」 를 끝냈습니다. 묶음에서 하나를 고르세요.', 5.8, CREAM)
    chain_bar(c, px + pw - 236, py + 6, 228)
    c.rect(px + 8, py + 34, px + pw - 8, py + 34.5, fill=GOLD_LO + (255,))
    # 왼쪽: 진열대 (갈래별 줄)
    groups = (('무기', ITEMS[0:6]), ('네더라이트 갑옷', ITEMS[6:10]), ('에메랄드 갑옷', ITEMS[10:14]))
    sz, gx, gy = 25, px + 12, py + 42
    for gi, (gname, its) in enumerate(groups):
        ry = gy + gi * 44
        c.text(gx, ry, gname, 6.0, GOLD_HI, bold=True)
        c.rect(gx, ry + 36, gx + 6 * (sz + 4) - 4, ry + 38, fill=(92, 64, 38, 255))   # 선반
        for i, it in enumerate(its):
            slot(c, gx + i * (sz + 4), ry + 9, sz, it, sel=it[0] == '황혼의 돌풍')
    c.text(gx, gy + 134, '★ 빌려 써 본 장비 (대여 장비로 써 본 것)', 5.2, DIM)
    c.text(gx, gy + 143, '추천 = 내 전투 직업(검사)에 맞는 것 · ✓ 이미 고른 것 (다시 의뢰로만)', 5.2, DIM)
    # 오른쪽: 고른 장비 자세히
    dx, dy, dw = px + 202, py + 40, pw - 210
    c.rect(dx, dy, dx + dw, dy + 158, fill=(30, 21, 14, 255), r=1.5); c.rect(dx, dy, dx + dw, dy + 158, outline=GOLD_LO + (255,), width=.5, r=1.5)
    c.rect(dx + 8, dy + 8, dx + 64, dy + 64, fill=(58, 42, 26, 255), r=1.5)
    icon(c, dx + 12, dy + 12, 48, 'sword', (120, 190, 255))
    c.text(dx + 72, dy + 8, '황혼의 돌풍', 10, (159, 208, 255), bold=True)
    c.text(dx + 72, dy + 23, '검 · 아이언 스펠북 · 두 손 · 바람 주문을 품은 칼', 5.8, DIM)
    c.rect(dx + 72, dy + 33, dx + 112, dy + 41, fill=(70, 140, 80, 255), r=1); c.text(dx + 92, dy + 33.6, '검사 추천', 5, CREAM, anchor='ma', shadow=False)
    c.text(dx + 118, dy + 33.6, '상점 값 26.8만 G → 의뢰 수수료 5.36만 G (20%)', 5.4, GOLD_HI)
    stat_row(c, dx + 72, dy + 48, '공격력', 9, 13)
    stat_row(c, dx + 72, dy + 58, '공격 속도', 1.6, 1.4)
    c.text(dx + 8, dy + 74, '내력 (브람)', 6.0, GOLD_HI, bold=True)
    for i, l in enumerate(('「코르넬리아의 배가 가라앉던 밤, 바다에서 건진 바람을 식혀 두드렸지.',
                           '  칼이 가벼워 보여도 휘두르면 바람이 먼저 간다. 무게는 그 뒤에 온다.」')):
        c.text(dx + 8, dy + 85 + i * 9, l, 5.8, CREAM)
    c.text(dx + 8, dy + 108, '받을 수 있는 것: 이번 의뢰에서 1개 · 사슬이 끝나면 「다시 의뢰」(재료 + 수수료 20%)로 나머지', 5.4, DIM)
    button(c, dx + 8, dy + 124, dx + 120, dy + 146, '이것으로 · 53,600 G', 'p', 7.0)
    button(c, dx + 126, dy + 124, dx + 210, dy + 146, '견주어 보기', 'n', 6.6)
    button(c, dx + 216, dy + 124, dx + dw - 8, dy + 146, '나중에 고르기', 'n', 6.6)
    caption(c, 16, H - 66, '가 · 진열대 (목록 + 자세히)', [
        '· 묶음의 장비 전부를 갈래별 선반에 한눈에 · 하나를 누르면 오른쪽에 능력치(지금 내 장비와 견줌 ▲▼) · 브람이 말하는 그 장비의 내력',
        '· 장점: 열 개 넘는 묶음도 한 화면 · 견주기 쉬움 / 단점: 화면이 촘촘함 (작은 칸 25px)',
        '· 「나중에 고르기」: 고를 권리를 남겨 두고 닫음 (대장장이에게 다시 말을 걸면 이어서)'])
    return c.im.convert('RGB')


# ---------------------------------------------------------------- 나 · 카드 넘기기

def card(c, x, y, w, h, it, big=False, a=1.0):
    name, kind_txt, kind, col, stat, price, mark = it
    k = 1 if big else .78
    c.rect(x, y, x + w, y + h, fill=((40, 28, 18) if a >= 1 else (30, 22, 15)) + (int(255 * a),), r=2.5)
    c.rect(x, y, x + w, y + h, outline=(GOLD_HI if big else GOLD_LO) + (255,), width=1.0 if big else .5, r=2.5)
    if big:
        glow = Image.new('RGBA', c.im.size, (0, 0, 0, 0)); gd = ImageDraw.Draw(glow)
        gd.ellipse([S(x + w * .15), S(y + 10), S(x + w * .85), S(y + h * .55)], fill=tuple(col) + (70,))
        c.over(glow.filter(ImageFilter.GaussianBlur(S(9))))
    isz = w * .56
    icon(c, x + (w - isz) / 2, y + 12 * k, isz, kind, col, dim=mark == 'got' or a < 1)
    if mark == 'seen': c.star(x + 8, y + 8, 4.2 * k)
    c.text(x + w / 2, y + 16 * k + isz, name, 8.6 * k, CREAM if a >= 1 else DIM, bold=True, anchor='ma')
    c.text(x + w / 2, y + 28 * k + isz, kind_txt, 5.4 * k, DIM, anchor='ma')
    c.text(x + w / 2, y + 37 * k + isz, stat, 6.0 * k, GOLD_HI if a >= 1 else DIM, anchor='ma')
    if big:
        c.text(x + w / 2, y + 49 + isz, '지금 내 무기보다  공격 ▲4', 5.8, GREEN, anchor='ma', bold=True)
        c.text(x + w / 2, y + 59 + isz, '수수료 5.36만 G (상점 값의 20%)', 5.4, DIM, anchor='ma')
    if mark == 'rec':
        c.rect(x + w / 2 - 18, y + h - 12, x + w / 2 + 18, y + h - 4, fill=(70, 140, 80, 255), r=1)
        c.text(x + w / 2, y + h - 11.4, '검사 추천', 5, CREAM, anchor='ma', shadow=False)


def img_cards():
    W, H = 640, 372
    c = sheet(W, H, 'EC-4 장비 의뢰 · 시안 나 — 카드 넘기기',
              '대장간 앞 장면이 어두워지고 묶음의 장비가 카드로 한 장씩 떠오름. ◀ ▶ (또는 휠)로 넘기고 가운데 카드를 고름. 위의 갈래 단추로 추리기')
    x, y, w, h = 14, 48, 612, 250
    forge_bg(c, x, y, w, h, seed=33, blur=3.5, k=.36)
    for i, t in enumerate(('전부 14', '무기 6', '갑옷 8', '내 직업 추천 2', '★ 빌려 써 본 1')):
        tx = x + 150 + i * 64
        button(c, tx, y + 8, tx + 60, y + 20, t, 'p' if i == 0 else 'n', 5.8)
    chain_bar(c, x + 12, y + 8, 120, small=True)
    order = [ITEMS[3], ITEMS[1], ITEMS[0], ITEMS[5], ITEMS[7]]
    cx = x + w / 2
    for i, it in enumerate(order):
        off = i - 2
        if off == 0: continue
        cw, ch = 92, 150
        card(c, cx + off * 108 - cw / 2 + (8 if off < 0 else -8), y + 48, cw, ch, it, a=.55 if abs(off) == 2 else .8)
    card(c, cx - 62, y + 30, 124, 192, order[2], big=True)
    c.text(x + 30, y + 118, '◀', 18, GOLD_HI, anchor='mm'); c.text(x + w - 30, y + 118, '▶', 18, GOLD_HI, anchor='mm')
    for i in range(14):
        c.d.ellipse([S(cx - 52 + i * 8 - 2), S(y + 229), S(cx - 52 + i * 8 + 2), S(y + 233)], fill=(GOLD_HI if i == 0 else (96, 80, 60)) + (255,))
    button(c, cx - 56, y + 237, cx + 56, y + 249, '이 장비로 · 53,600 G', 'p', 6.2)
    c.text(x + w - 10, y + 238, '나중에 고르기 (Esc)', 5.6, DIM, anchor='ra')
    caption(c, 16, H - 66, '나 · 카드 넘기기', [
        '· 장비 한 장씩 크게 — 가운데 카드에 능력치와 「지금 내 무기보다 ▲」 한 줄. 양옆 카드는 흐리게 · 갈래 단추로 묶음을 추림',
        '· 장점: 뽑기 · 보상 받는 맛이 가장 큼, 글자가 큼 / 단점: 열네 장을 다 보려면 넘겨야 함 · 한 번에 견주기 어려움',
        '· 고르면 카드가 대장장이 손으로 날아가고 「두드리는」 짧은 장면 뒤 가방으로'])
    return c.im.convert('RGB')


# ---------------------------------------------------------------- 다 · 의뢰서 책

def img_book():
    W, H = 640, 372
    c = sheet(W, H, 'EC-4 장비 의뢰 · 시안 다 — 의뢰서 책',
              '퀘스트 수첩처럼 펼친 책: 왼쪽 면은 이 묶음의 의뢰 사슬과 지금 의뢰의 이야기 · 목표, 오른쪽 면은 받을 수 있는 장비 목록 (한 줄에 하나)')
    x, y, w, h = 14, 48, 612, 250
    forge_bg(c, x, y, w, h, seed=35, blur=4, k=.3)
    bx, by, bw, bh = x + 36, y + 10, w - 72, h - 20
    paper, paper2, ink = (226, 206, 164), (214, 192, 148), (58, 40, 24)
    c.rect(bx - 4, by - 3, bx + bw + 4, by + bh + 3, fill=(92, 52, 30, 255), r=3)
    c.rect(bx, by, bx + bw / 2, by + bh, fill=paper + (255,), r=1.5); c.rect(bx + bw / 2, by, bx + bw, by + bh, fill=paper2 + (255,), r=1.5)
    c.rect(bx + bw / 2 - 1, by, bx + bw / 2 + 1, by + bh, fill=(160, 130, 90, 255))
    lx = bx + 12
    c.text(lx, by + 8, '4장 묶음 · 이름 없는 아들의 대장간', 9, ink, serif=True, shadow=False)
    c.text(lx, by + 22, '대장장이 브람의 의뢰 다섯', 5.8, (110, 84, 56), shadow=False)
    for i, (t, st) in enumerate(CHAIN):
        ry = by + 36 + i * 14
        mark = '✓' if st == 'done' else ('▶' if st == 'now' else '○')
        col = (60, 120, 60) if st == 'done' else ((150, 70, 30) if st == 'now' else (130, 110, 80))
        c.text(lx, ry, '%s  의뢰 %d · %s' % (mark, i + 1, t), 6.4, col, bold=st == 'now', shadow=False)
        c.text(lx + 150, ry + .4, '장비 하나 받음' if st == 'done' else ('지금 — 고르기' if st == 'now' else ''), 5.4, col, shadow=False)
    c.rect(lx, by + 108, bx + bw / 2 - 12, by + 108.5, fill=(150, 120, 80, 255))
    c.text(lx, by + 113, '의뢰 3 · 위더라이트', 7, ink, bold=True, shadow=False)
    for i, l in enumerate(('「하빈저의 가슴에서 나온 쇠는 식지 않는다. 식지 않는 쇠는', ' 두드릴 수 있는 시간이 길다는 뜻이지. 두 덩이면 충분해.」')):
        c.text(lx, by + 125 + i * 9, l, 5.8, (80, 58, 36), shadow=False)
    for i, (t, done) in enumerate((('하빈저 처치 (파티도 인정)', True), ('위더라이트 2 · 네더라이트 주괴 4 · 희귀 보석 2', True), ('장비를 고르고 수수료 (그 장비 상점 값의 20%)', False))):
        c.text(lx, by + 148 + i * 10, ('✓ ' if done else '○ ') + t, 5.8, (60, 110, 60), shadow=False)
    c.text(lx, by + 184, '사슬이 끝나면: 「다시 의뢰」 — 재료 + 수수료로 남은 장비를 하나씩', 5.4, (110, 84, 56), shadow=False)
    rx = bx + bw / 2 + 12
    c.text(rx, by + 8, '받을 장비를 하나 고르세요', 8, ink, serif=True, shadow=False)
    c.text(rx, by + 21, '★ 빌려 써 본 장비 · ✓ 이미 받음 · 녹색 = 내 직업(검사) 추천', 5.2, (110, 84, 56), shadow=False)
    for i, it in enumerate(ITEMS[:12]):
        name, kind_txt, kind, col, stat, price, mark = it
        ry = by + 32 + i * 12.6
        sel = name == '황혼의 돌풍'
        if sel: c.rect(rx - 4, ry - 1.4, bx + bw - 8, ry + 10.6, fill=(240, 196, 110, 255), r=1)
        icon(c, rx, ry - .4, 10, kind, col, dim=mark == 'got')
        tc = (60, 110, 60) if mark == 'rec' else ((140, 120, 96) if mark == 'got' else ink)
        c.text(rx + 14, ry, ('★ ' if mark == 'seen' else '') + name + (' ✓' if mark == 'got' else ''), 6.0, tc, bold=sel, shadow=False)
        c.text(rx + 104, ry + .4, kind_txt.split(' · ')[0], 5.2, (120, 96, 66), shadow=False)
        c.text(rx + 128, ry + .4, stat, 5.2, (90, 66, 40), shadow=False)
        c.text(bx + bw - 12, ry + .4, '수수료 %.1f만' % (price * .2), 5.0, (130, 104, 70), anchor='ra', shadow=False)
    c.text(rx, by + 186, '… 2개 더 (아래로 굴리기)', 5.2, (130, 104, 70), shadow=False)
    c.d.ellipse([S(bx + bw - 64), S(by + bh - 40), S(bx + bw - 14), S(by + bh - 4)], fill=(150, 40, 34, 255))
    c.text(bx + bw - 39, by + bh - 28, '받기', 8, (250, 230, 200), bold=True, anchor='ma', shadow=False)
    caption(c, 16, H - 66, '다 · 의뢰서 책', [
        '· 퀘스트 수첩 · 안내서와 같은 책 모양 — 왼쪽 면은 의뢰 사슬(어디까지 왔는지)과 지금 의뢰의 이야기 · 목표, 오른쪽 면은 장비 목록',
        '· 장점: 사슬 · 이야기 · 보상이 한 장에, 글이 많아도 읽기 쉬움 / 단점: 장비 그림이 작음 (마우스를 올리면 바닐라 툴팁)',
        '· 줄을 고르고 붉은 밀랍 도장 「받기」를 누르면 받음'])
    return c.im.convert('RGB')


if __name__ == '__main__':
    os.makedirs(OUT, exist_ok=True)
    for name, fn in (('c1_1_shelf', img_shelf), ('c1_2_cards', img_cards), ('c1_3_book', img_book)):
        im = fn(); im.save(os.path.join(OUT, name + '.png')); print(name, im.size)
