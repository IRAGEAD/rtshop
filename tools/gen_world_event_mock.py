#!/usr/bin/env python3
"""6단계 세계 사건 시안 (고르기용 그림, 12-10 아침) — 기습 습격 · 경매.
python3 tools/gen_world_event_mock.py [나가는 폴더]  →  raid_1_hud.png · raid_2_result.png · auction_1_screen.png · auction_2_notice.png
게임 화면처럼 그린 시안일 뿐 실제 화면이 아니다. 수치는 보기 (고르실 표는 docs/plan_world_1210.md).
"""
import math, os, sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from PIL import Image, ImageDraw  # noqa: E402
from gen_party_mock import C, S, F, world, sheet, caption, button, figure, GOLD, GOLD_HI, GOLD_LO, CREAM, DIM, INK, INK2, RED, GREEN, YEL, MEMBER  # noqa: E402
from gen_commission_mock import icon  # noqa: E402
from gen_dialogue_mock import shade  # noqa: E402

OUT = sys.argv[1] if len(sys.argv) > 1 else 'docs/design/w6'
BLUE = (110, 170, 240); ORANGE = (240, 150, 70); PURPLE = (180, 130, 240)
CAT = [('피해', RED), ('처치', ORANGE), ('지킴', BLUE), ('살림', GREEN)]
# 이름, 피해, 처치, 지킴, 살림 (보기 숫자)
ROWS = [('Aria_K', 1320, 11, 120, 260), ('나 (Haneul)', 980, 9, 410, 40), ('Rowan', 1100, 8, 60, 0), ('도토리묵', 380, 3, 880, 0), ('민트초코', 520, 4, 90, 30), ('Jiwoo', 140, 1, 20, 0)]


def score(r):
    return r[1] + r[2] * 60 + r[3] * 0.8 + r[4] * 1.5


TOT = sum(score(r) for r in ROWS)
SHARE = [score(r) / TOT for r in ROWS]
POOL = 6 * 3000 * 0.85


def shot(c, x, y, w, h, seed, dusk=False, horde=True):
    """게임 화면 조각 (배경 + 멀리 잿빛 무리)."""
    bg = world(w * 2, h * 2, seed=seed, dusk=dusk)
    c.im.paste(bg.resize((S(w), S(h))), (S(x), S(y))); c.d = ImageDraw.Draw(c.im, 'RGBA')
    if horde:
        for i in range(6):
            fx = x + w * (.18 + .13 * i) + (i % 2) * 6; fy = y + h * (.70 + .04 * (i % 3))
            figure(c, fx, fy, .55 + .06 * (i % 3), 2, armor=(92, 96, 104))
    c.rect(x, y, x + w, y + h, outline=GOLD_LO + (255,), width=.5)


def swords(c, cx, cy, r, col=GOLD_HI):
    """엇갈린 두 칼 (⚔ 글자가 글꼴에 없어서 그림으로)."""
    for sg in (1, -1):
        c.d.line([(S(cx - r * sg), S(cy + r)), (S(cx + r * .8 * sg), S(cy - r * .8))], fill=tuple(col) + (255,), width=max(1, S(r * .28)))
        c.d.line([(S(cx - r * .55 * sg - r * .3), S(cy + r * .2)), (S(cx - r * .55 * sg + r * .3), S(cy + r * .75))], fill=tuple(col) + (255,), width=max(1, S(r * .22)))


def clock(c, cx, cy, r, col=DIM):
    c.d.ellipse([S(cx - r), S(cy - r), S(cx + r), S(cy + r)], outline=tuple(col) + (255,), width=max(1, S(r * .25)))
    c.d.line([(S(cx), S(cy)), (S(cx), S(cy - r * .65))], fill=tuple(col) + (255,), width=max(1, S(r * .2)))
    c.d.line([(S(cx), S(cy)), (S(cx + r * .5), S(cy))], fill=tuple(col) + (255,), width=max(1, S(r * .2)))


def lens(c, cx, cy, r, col=DIM):
    c.d.ellipse([S(cx - r), S(cy - r), S(cx + r * .6), S(cy + r * .6)], outline=tuple(col) + (255,), width=max(1, S(r * .28)))
    c.d.line([(S(cx + r * .45), S(cy + r * .45)), (S(cx + r * 1.2), S(cy + r * 1.2))], fill=tuple(col) + (255,), width=max(1, S(r * .35)))


def pct(i):
    return round(SHARE[i] * 100)


ORDER = sorted(range(len(ROWS)), key=lambda i: -SHARE[i])
ME = 1
MY_RANK = ORDER.index(ME) + 1


def ring(c, cx, cy, r, f, col, w=1.4):
    box = [S(cx - r), S(cy - r), S(cx + r), S(cy + r)]
    c.d.ellipse(box, outline=(50, 30, 22, 255), width=S(w))
    if f > 0: c.d.arc(box, -90, -90 + 360 * f, fill=tuple(col) + (255,), width=S(w))


def mat(c, x, y, sz, kind):
    """재료 · 표 · 두루마리 같은 작은 그림."""
    u = sz / 16
    if kind == 'gem':
        c.diamond(x + 8 * u, y + 8 * u, 6.5 * u, (110, 220, 230, 255), (40, 90, 110, 255))
        c.diamond(x + 6.6 * u, y + 6.4 * u, 2 * u, (220, 255, 255, 255))
    elif kind == 'ticket':
        c.rect(x + 1 * u, y + 4 * u, x + 15 * u, y + 12 * u, fill=(230, 196, 90, 255), r=u)
        c.rect(x + 4 * u, y + 4 * u, x + 4.6 * u, y + 12 * u, fill=(150, 110, 40, 255)); c.star(x + 10 * u, y + 8 * u, 2.6 * u, (255, 250, 220))
    elif kind == 'scroll':
        c.rect(x + 3 * u, y + 2 * u, x + 13 * u, y + 14 * u, fill=(236, 220, 180, 255)); c.rect(x + 2 * u, y + 1 * u, x + 14 * u, y + 3 * u, fill=(150, 104, 60, 255))
        c.rect(x + 2 * u, y + 13 * u, x + 14 * u, y + 15 * u, fill=(150, 104, 60, 255))
        for k in range(3): c.rect(x + 5 * u, y + (5 + k * 2.6) * u, x + 11 * u, y + (5.6 + k * 2.6) * u, fill=(120, 90, 60, 255))
    elif kind == 'chest':
        c.rect(x + 1 * u, y + 5 * u, x + 15 * u, y + 14 * u, fill=(150, 100, 50, 255)); c.rect(x + 1 * u, y + 5 * u, x + 15 * u, y + 8 * u, fill=(176, 122, 62, 255))
        c.rect(x + 7 * u, y + 7 * u, x + 9 * u, y + 10 * u, fill=(230, 200, 90, 255)); c.rect(x + 1 * u, y + 13 * u, x + 15 * u, y + 14 * u, fill=(90, 60, 30, 255))
    elif kind == 'star':
        c.d.ellipse([S(x + 2 * u), S(y + 2 * u), S(x + 14 * u), S(y + 14 * u)], fill=(60, 50, 80, 255)); c.star(x + 8 * u, y + 8 * u, 5.4 * u, (236, 230, 255))
    elif kind == 'ingot':
        c.d.polygon([(S(x + 2 * u), S(y + 11 * u)), (S(x + 5 * u), S(y + 6 * u)), (S(x + 15 * u), S(y + 6 * u)), (S(x + 12 * u), S(y + 11 * u))], fill=(70, 60, 64, 255))
        c.d.polygon([(S(x + 5 * u), S(y + 6 * u)), (S(x + 6.6 * u), S(y + 4 * u)), (S(x + 15.6 * u), S(y + 4 * u)), (S(x + 15 * u), S(y + 6 * u))], fill=(110, 98, 104, 255))


def item(c, x, y, sz, it):
    kind, col = it
    if kind in ('gem', 'ticket', 'scroll', 'chest', 'star', 'ingot'): mat(c, x, y, sz, kind)
    else: icon(c, x, y, sz, kind, col)


# ------------------------------------------------------------------ 기습 습격 ① 진행 중 화면 (HUD)

def hud_a(c, x, y, w, h):
    """가 · 위 띠 + 오른쪽 기여 순위"""
    bx0, bx1 = x + w / 2 - 92, x + w / 2 + 92
    c.panel(bx0, y + 5, bx1, y + 33, a=222)
    tw0 = c.tw('잿빛 무리의 기습', 7.6, bold=True); swords(c, x + w / 2 - tw0 / 2 - 6, y + 12, 3.2)
    c.text(x + w / 2 + 2, y + 7.2, '잿빛 무리의 기습', 7.6, GOLD_HI, bold=True, anchor='ma')
    c.text(bx0 + 5, y + 18.2, '동쪽 들판 · 2파 / 3', 5.6, CREAM); c.text(bx1 - 5, y + 18.2, '3:12', 6.4, YEL, bold=True, anchor='ra')
    c.bar(bx0 + 5, y + 26.5, 174, 3.2, .46, col=(200, 64, 52))
    px0 = x + w - 96; py0 = y + 44
    c.panel(px0, py0, px0 + 90, py0 + 78, a=214)
    c.text(px0 + 4, py0 + 2, '기여도', 6.0, GOLD_HI, bold=True); c.text(px0 + 86, py0 + 2.6, '6명', 5.2, DIM, anchor='ra')
    order = sorted(range(len(ROWS)), key=lambda i: -SHARE[i])
    for k, i in enumerate(order[:4]):
        ry = py0 + 12 + k * 13; me = i == 1
        if me: c.rect(px0 + 2, ry - 1, px0 + 88, ry + 11, fill=(96, 70, 34, 200), r=1)
        c.text(px0 + 4, ry, '%d' % (k + 1), 5.6, GOLD_HI if k == 0 else CREAM, bold=True)
        c.text(px0 + 11, ry, ROWS[i][0], 5.4, CREAM, bold=me)
        c.text(px0 + 86, ry, '%d%%' % round(SHARE[i] * 100), 5.4, CREAM, anchor='ra')
        c.bar(px0 + 11, ry + 7.6, 75, 1.6, SHARE[i] / max(SHARE), col=MEMBER[k % len(MEMBER)])
    c.text(px0 + 4, py0 + 66, '…외 2명', 5.0, DIM)


def hud_b(c, x, y, w, h):
    """나 · 왼쪽 카드 (퀘스트 HUD 아래) + 내 기여 갈래"""
    px0, py0 = x + 6, y + 40
    c.panel(px0, py0, px0 + 112, py0 + 72, a=218)
    c.text(px0 + 5, py0 + 2.6, '잿빛 무리의 기습', 6.4, GOLD_HI, bold=True)
    ring(c, px0 + 101, py0 + 9, 6.4, .62, YEL); c.text(px0 + 101, py0 + 6.2, '3:12', 3.8, CREAM, anchor='ma', bold=True)
    for k in range(3):
        c.d.ellipse([S(px0 + 6 + k * 7), S(py0 + 13.5), S(px0 + 10.4 + k * 7), S(py0 + 17.9)], fill=((236, 196, 70) if k < 2 else (70, 60, 52)) + (255,))
    c.text(px0 + 30, py0 + 12, '2파 / 3 · 남은 적 14', 5.4, CREAM)
    c.text(px0 + 5, py0 + 24, '내 기여', 5.6, CREAM, bold=True); c.text(px0 + 107, py0 + 24, '%d위 · %d%%' % (MY_RANK, pct(ME)), 5.6, GOLD_HI, bold=True, anchor='ra')
    me = ROWS[1]; parts = [me[1], me[2] * 60, me[3] * .8, me[4] * 1.5]; tot = sum(parts); xx = px0 + 5
    for (nm, col), v in zip(CAT, parts):
        ww = 102 * v / tot; c.rect(xx, py0 + 33, xx + ww, py0 + 38, fill=col + (255,)); xx += ww
    for k, (nm, col) in enumerate(CAT):
        c.rect(px0 + 5 + k * 26, py0 + 42.5, px0 + 9 + k * 26, py0 + 46.5, fill=col + (255,)); c.text(px0 + 11 + k * 26, py0 + 41, nm, 5.0, CREAM)
    c.rect(px0 + 4, py0 + 52, px0 + 108, py0 + 52.4, fill=GOLD_LO + (255,))
    c.text(px0 + 5, py0 + 55, '지금 끝나면 약 %s G' % format(int(POOL * SHARE[1] // 10 * 10), ','), 5.6, CREAM)
    c.text(px0 + 5, py0 + 63, '1위 %s %d%% · 6명이 함께' % (ROWS[ORDER[0]][0], pct(ORDER[0])), 5.0, DIM)


def hud_c(c, x, y, w, h):
    """다 · 보스 줄형 + 한 줄 순위"""
    bx0, bx1 = x + w / 2 - 100, x + w / 2 + 100
    c.text(x + w / 2, y + 6, '잿빛 무리 — 2파 · 남은 힘 46%   3:12', 6.0, CREAM, bold=True, anchor='ma')
    c.rect(bx0, y + 15, bx1, y + 20, fill=(40, 12, 10, 230)); c.rect(bx0, y + 15, bx0 + 200 * .46, y + 20, fill=(206, 52, 44, 255))
    c.rect(bx0, y + 15, bx0 + 200 * .46, y + 16.4, fill=(250, 120, 100, 255)); c.rect(bx0, y + 15, bx1, y + 20, outline=(20, 8, 6, 255), width=.5)
    c.text(x + w / 2, y + 23, '나 %d%% · %d위        1위 %s %d%%' % (pct(ME), MY_RANK, ROWS[ORDER[0]][0], pct(ORDER[0])), 5.4, YEL, anchor='ma')
    tx0, ty0 = x + w - 124, y + 36
    c.panel(tx0, ty0, tx0 + 118, ty0 + 22, a=226)
    swords(c, tx0 + 7, ty0 + 6.6, 2.6); c.text(tx0 + 12, ty0 + 2, '동쪽 들판에서 기습!', 5.8, GOLD_HI, bold=True); c.text(tx0 + 4, ty0 + 11.6, '240칸 · 북동쪽', 5.2, CREAM)
    button(c, tx0 + 82, ty0 + 6, tx0 + 114, ty0 + 17, '합류', 'p', 5.4)


def img_raid_hud():
    W, H = 690, 300
    c = sheet(W, H, '6단계 ① 기습 습격 — 싸우는 동안의 화면 (세 가지)', '모두 같은 것: 서버 전체에 알림 (마을 · 들판 어느 쪽인지 · 거리 · [합류]) · 끝나면 결과 창 · 기여도 = 피해 · 처치 (대장은 더 큼) · 지킴 (막은 피해 · 지킨 시간) · 살림 (회복)')
    opts = [('가 · 위 띠 + 오른쪽 순위', ['위: 사건 이름 · 몇째 파 · 남은 시간 · 남은 힘', '오른쪽: 기여 순위 넷 (내 줄은 밝게)'], hud_a),
            ('나 · 왼쪽 카드', ['퀘스트 HUD 아래 카드 하나에 모두', '내 기여를 네 갈래 색으로 · 지금 끝나면 받을 몫'], hud_b),
            ('다 · 보스 줄형', ['보스 체력 줄처럼 무리의 남은 힘 · 한 줄 순위', '처음 알림은 오른쪽 위 쪽지 + [합류]'], hud_c)]
    for i, (t, lines, fn) in enumerate(opts):
        x0 = 14 + i * 224; shot(c, x0, 48, 214, 196, seed=11 + i, dusk=True)
        fn(c, x0, 48, 214, 196); caption(c, x0 + 2, 250, t, lines)
    return c.im.convert('RGB')


# ------------------------------------------------------------------ 기습 습격 ② 결과 창

def reward_of(i):
    g = int(POOL * SHARE[i] // 10 * 10)
    return g


def res_a(c, x, y, w, h):
    """가 · 표"""
    c.panel(x + 6, y + 6, x + w - 6, y + h - 6, a=236)
    c.text(x + w / 2, y + 10, '기습을 막았습니다!', 8.6, GOLD_HI, bold=True, anchor='ma', serif=True)
    c.text(x + w / 2, y + 24, '동쪽 들판 · 6분 12초 · 6명', 5.4, DIM, anchor='ma')
    cols = [('', 12), ('이름', 50), ('피해', 26), ('처치', 20), ('지킴', 22), ('살림', 20), ('기여', 22), ('보상', 30)]
    xx = x + 12; hy = y + 34
    for nm, cw in cols: c.text(xx, hy, nm, 5.0, GOLD_HI, bold=True); xx += cw
    order = sorted(range(len(ROWS)), key=lambda i: -SHARE[i])
    for k, i in enumerate(order):
        ry = hy + 9 + k * 11.5; r = ROWS[i]; me = i == 1
        c.rect(x + 10, ry - 1.4, x + w - 10, ry + 9, fill=((96, 70, 34) if me else (INK2 if k % 2 == 0 else (44, 31, 20))) + (255,), r=1)
        vals = ['%d' % (k + 1), r[0], '%d' % r[1], '%d' % r[2], '%d' % r[3], '%d' % r[4], '%d%%' % round(SHARE[i] * 100), format(reward_of(i), ',')]
        xx = x + 12
        for (nm, cw), v in zip(cols, vals):
            c.text(xx, ry, v, 4.9, GOLD_HI if (nm == '보상' or (nm == '' and k < 3)) else CREAM, bold=me or nm == ''); xx += cw
    fy = hy + 9 + 6 * 11.5 + 2
    c.text(x + 12, fy, '판돈 %s G = 6명 × 3,000 × 2장 0.85 · 1 ~ 3위 전리품 상자' % format(int(POOL), ','), 4.8, DIM)
    button(c, x + w / 2 - 22, y + h - 22, x + w / 2 + 22, y + h - 11, '받기', 'p', 5.6)


def res_b(c, x, y, w, h):
    """나 · 시상대"""
    c.panel(x + 6, y + 6, x + w - 6, y + h - 6, a=236)
    c.text(x + w / 2, y + 10, '기습을 막았습니다!', 8.6, GOLD_HI, bold=True, anchor='ma', serif=True)
    order = sorted(range(len(ROWS)), key=lambda i: -SHARE[i])
    spots = [(x + w / 2, 30, 0), (x + w / 2 - 50, 22, 1), (x + w / 2 + 50, 16, 2)]
    for (cx, ph, k) in spots:
        i = order[k]; base = y + 118
        col = [(230, 190, 80), (196, 200, 210), (200, 140, 90)][k]
        c.rect(cx - 20, base - ph, cx + 20, base, fill=tuple(int(v * .62) for v in col) + (255,)); c.rect(cx - 20, base - ph, cx + 20, base - ph + 3, fill=col + (255,))
        c.text(cx, base - ph + 5, '%d' % (k + 1), 9, (255, 250, 230), bold=True, anchor='ma')
        figure(c, cx, base - ph, .9, [0, 3, 1][k])
        c.text(cx, base + 3, ROWS[i][0], 5.4, CREAM, bold=True, anchor='ma')
        c.text(cx, base + 11, '%d%% · %s G' % (round(SHARE[i] * 100), format(reward_of(i), ',')), 5.0, GOLD_HI, anchor='ma')
        mat(c, cx - 5, base + 18, 10, 'chest')
    ly = y + 154
    for k, i in enumerate(order[3:]):
        c.text(x + 20, ly + k * 9, '%d  %s' % (k + 4, ROWS[i][0]), 5.2, CREAM); c.text(x + w - 20, ly + k * 9, '%d%% · %s G' % (round(SHARE[i] * 100), format(reward_of(i), ',')), 5.2, CREAM, anchor='ra')
    button(c, x + w / 2 - 22, y + h - 22, x + w / 2 + 22, y + h - 11, '받기', 'p', 5.6)


def res_c(c, x, y, w, h):
    """다 · 전투 보고서 (내 몫 중심)"""
    c.rect(x + 8, y + 6, x + w - 8, y + h - 6, fill=(232, 214, 172, 255), r=2)
    c.rect(x + 8, y + 6, x + w - 8, y + h - 6, outline=(150, 110, 60, 255), width=.8, r=2)
    ink = (70, 44, 24)
    c.text(x + w / 2, y + 11, '전투 보고서', 9, ink, bold=True, anchor='ma', serif=True, shadow=False)
    c.text(x + w / 2, y + 25, '잿빛 무리의 기습 · 동쪽 들판 · 막아 냄', 5.2, (110, 80, 50), anchor='ma', shadow=False)
    c.text(x + 20, y + 40, '%d위' % MY_RANK, 18, (150, 40, 30), bold=True, serif=True, shadow=False)
    c.text(x + 56, y + 44, '6명 가운데 · 기여 %d%%' % pct(ME), 5.8, ink, shadow=False)
    me = ROWS[1]; vals = [me[1], me[2], me[3], me[4]]; parts = [me[1], me[2] * 60, me[3] * .8, me[4] * 1.5]; mx = max(parts)
    for k, ((nm, col), v, p) in enumerate(zip(CAT, vals, parts)):
        ry = y + 70 + k * 12
        c.text(x + 20, ry, nm, 5.6, ink, bold=True, shadow=False)
        c.rect(x + 42, ry + 1.4, x + 42 + 80 * p / mx, ry + 6.6, fill=col + (255,))
        c.text(x + 126, ry, ('%d' % v) + (' (대장 1)' if nm == '처치' else ''), 5.4, ink, shadow=False)
    c.rect(x + 16, y + 122, x + w - 16, y + 122.5, fill=(150, 110, 60, 255))
    c.text(x + 20, y + 127, '받은 것', 6, ink, bold=True, shadow=False)
    c.text(x + 20, y + 137, '%s G' % format(reward_of(1), ','), 7.4, (150, 100, 20), bold=True, shadow=False)
    mat(c, x + 80, y + 135, 12, 'chest'); c.text(x + 94, y + 138, '습격 전리품 상자 ×1', 5.4, ink, shadow=False)
    c.text(x + 20, y + 152, '전체 순위는 [순위 보기]', 5.0, (110, 80, 50), shadow=False)
    button(c, x + w / 2 - 22, y + h - 22, x + w / 2 + 22, y + h - 11, '받기', 'p', 5.6)


def img_raid_result():
    W, H = 690, 300
    c = sheet(W, H, '6단계 ② 기습 습격 — 끝났을 때의 결과 창 (세 가지)', '보상 = 판돈을 기여 몫대로 나눔 (조금이라도 싸운 사람은 적어도 평균 몫의 10%) · 1 ~ 3위 덤 · 실패하면 (시간 안에 못 막음) 보상 없음 — 수치는 표에서 고르심')
    opts = [('가 · 표', ['모두의 피해 · 처치 · 지킴 · 살림 · 기여 · 보상', '정보가 가장 많음'], res_a),
            ('나 · 시상대', ['1 · 2 · 3위가 단 위에 · 나머지는 아래 줄', '가장 축하하는 느낌'], res_b),
            ('다 · 전투 보고서', ['내 몫 중심 (갈래별 막대 · 받은 것)', '전체 순위는 단추로'], res_c)]
    for i, (t, lines, fn) in enumerate(opts):
        x0 = 14 + i * 224; shot(c, x0, 48, 214, 196, seed=21 + i, dusk=True, horde=False)
        shade(c, x0, 48, x0 + 214, 244, a=120)
        fn(c, x0, 48, 214, 196); caption(c, x0 + 2, 250, t, lines)
    return c.im.convert('RGB')


# ------------------------------------------------------------------ 경매 ① 경매장 화면

LOTS = [  # 이름, 그림, 판 사람, 현재가, 즉시 구매, 남은 시간, 입찰 수
    ('재버워키 +4', ('sword', (150, 210, 230)), 'Rowan', 182000, 240000, '2시간 10분', 6),
    ('강화 보호권', ('scroll', None), '도토리묵', 12600, 0, '24분', 9),
    ('고운 보석 ×8', ('gem', None), 'Jiwoo', 9800, 14000, '5시간', 2),
    ('고급 뽑기권', ('ticket', None), 'Aria_K', 41000, 0, '1분 40초', 14),
    ('이그니튬 주괴 ×2', ('ingot', None), '민트초코', 66000, 90000, '18시간', 3),
    ('네더라이트 투구 +2', ('helm', (90, 80, 86)), 'Haneul', 38000, 0, '3시간', 1),
    ('별의 조각', ('star', None), 'Rowan', 25500, 30000, '40분', 5),
]


def tabs(c, x, y, names, sel):
    xx = x
    for k, n in enumerate(names):
        tw = c.tw(n, 5.4) + 8
        c.rect(xx, y, xx + tw, y + 10, fill=((112, 80, 34) if k == sel else (52, 38, 26)) + (255,), r=1)
        c.text(xx + tw / 2, y + 1.8, n, 5.4, CREAM if k == sel else DIM, anchor='ma', bold=k == sel); xx += tw + 2


def auc_a(c, x, y, w, h):
    """가 · 목록형 + 오른쪽 입찰 판"""
    c.panel(x + 4, y + 4, x + w - 4, y + h - 4, a=238)
    c.text(x + 9, y + 7, '경매장', 7.4, GOLD_HI, bold=True, serif=True)
    tabs(c, x + 44, y + 8, ['모두', '무기', '갑옷', '재료', '내 경매', '낙찰함'], 0)
    lx1 = x + w - 70
    c.text(x + 10, y + 22, '물건', 4.8, GOLD_HI, bold=True); c.text(x + 72, y + 22, '현재가', 4.8, GOLD_HI, bold=True); c.text(lx1 - 6, y + 22, '남은 시간', 4.8, GOLD_HI, bold=True, anchor='ra')
    for k, (nm, it, who, cur, buy, left, n) in enumerate(LOTS):
        ry = y + 30 + k * 18.5; sel = k == 1
        c.rect(x + 8, ry, lx1 - 4, ry + 16.5, fill=((96, 70, 34) if sel else (INK2 if k % 2 == 0 else (44, 31, 20))) + (255,), r=1)
        item(c, x + 10, ry + 1.5, 13, it)
        c.text(x + 26, ry + 1.4, nm, 5.0, CREAM, bold=True); c.text(x + 26, ry + 9, who, 4.4, DIM)
        c.text(x + 72, ry + 1.4, format(cur, ',') + ' G', 5.0, GOLD_HI, bold=True); c.text(x + 72, ry + 9, ('즉시 ' + format(buy, ',')) if buy else '즉시 구매 없음', 4.4, DIM)
        c.text(lx1 - 6, ry + 1.4, left, 4.8, RED if '분' in left and '시간' not in left else CREAM, anchor='ra'); c.text(lx1 - 6, ry + 9, '입찰 %d' % n, 4.4, DIM, anchor='ra')
    px0 = lx1
    c.rect(px0, y + 20, x + w - 8, y + h - 8, fill=(44, 31, 20, 255), r=1.5)
    mat(c, px0 + 21, y + 26, 22, 'scroll')
    c.text((px0 + x + w - 8) / 2, y + 51, '강화 보호권', 5.6, CREAM, bold=True, anchor='ma')
    c.text(px0 + 4, y + 62, '현재가', 4.6, DIM); c.text(x + w - 11, y + 62, '12,600 G', 5.2, GOLD_HI, bold=True, anchor='ra')
    c.text(px0 + 4, y + 71, '내 입찰', 4.6, DIM)
    c.rect(px0 + 4, y + 79, x + w - 11, y + 89, fill=(24, 18, 14, 255), r=1); c.text(x + w - 13, y + 80.6, '13,300', 5.2, CREAM, anchor='ra')
    button(c, px0 + 4, y + 92, px0 + 30, y + 101, '+5%', 'n', 4.8); button(c, px0 + 32, y + 92, x + w - 11, y + 101, '+10%', 'n', 4.8)
    button(c, px0 + 4, y + 105, x + w - 11, y + 117, '입찰', 'p', 5.6)
    c.text(px0 + 4, y + 122, '마감 2분 안에 입찰이', 4.2, DIM); c.text(px0 + 4, y + 129, '들어오면 2분 늘어남', 4.2, DIM)
    c.text(px0 + 4, y + 140, '내 돈 58,200 G', 4.6, CREAM)
    button(c, px0 + 4, y + 160, x + w - 11, y + 171, '+ 내 물건 올리기', 'n', 4.8)


def card(c, x, y, w, h, lot, sel=False):
    nm, it, who, cur, buy, left, n = lot
    c.rect(x, y, x + w, y + h, fill=((96, 70, 34) if sel else (52, 38, 26)) + (255,), r=1.5)
    c.rect(x, y, x + w, y + h, outline=(GOLD_HI if sel else GOLD_LO) + (255,), width=.6 if sel else .4, r=1.5)
    item(c, x + w / 2 - 9, y + 4, 18, it)
    c.text(x + w / 2, y + 24, nm, 4.8, CREAM, bold=True, anchor='ma')
    c.text(x + w / 2, y + 32, format(cur, ',') + ' G', 5.2, GOLD_HI, bold=True, anchor='ma')
    hot = '분' in left and '시간' not in left
    tw1 = c.tw(left, 4.4); clock(c, x + w / 2 - tw1 / 2 - 3.2, y + 43.6, 2.0, RED if hot else DIM)
    c.text(x + w / 2 + 2, y + 41, left, 4.4, RED if hot else DIM, anchor='ma')


def auc_b(c, x, y, w, h):
    """나 · 카드형"""
    c.panel(x + 4, y + 4, x + w - 4, y + h - 4, a=238)
    c.text(x + 9, y + 7, '경매장', 7.4, GOLD_HI, bold=True, serif=True)
    tabs(c, x + 44, y + 8, ['모두', '무기', '갑옷', '재료'], 0)
    c.rect(x + w - 60, y + 8, x + w - 9, y + 18, fill=(24, 18, 14, 255), r=1); lens(c, x + w - 55, y + 12.4, 2.2); c.text(x + w - 50, y + 9.4, '찾기', 4.8, DIM)
    cw, ch = 46, 50
    for k, lot in enumerate(LOTS[:8]):
        cx = x + 10 + (k % 4) * (cw + 3); cy = y + 24 + (k // 4) * (ch + 4)
        card(c, cx, cy, cw, ch, lot, sel=k == 3)
    c.rect(x + 10, y + 132, x + w - 10, y + 132.4, fill=GOLD_LO + (255,))
    c.text(x + 10, y + 137, '내 입찰 3 (1개는 밀림)', 5.0, CREAM); c.text(x + w - 10, y + 137, '낙찰함 1 · 내 경매 2', 5.0, GOLD_HI, anchor='ra')
    c.text(x + 10, y + 148, '카드를 누르면 입찰 창 (+5% · +10% · 직접 · 즉시 구매)', 4.6, DIM)
    button(c, x + 10, y + 160, x + 84, y + 171, '+ 내 물건 올리기', 'n', 4.8); button(c, x + w - 64, y + 160, x + w - 10, y + 171, '낙찰함 열기', 'p', 4.8)


def auc_c(c, x, y, w, h):
    """다 · 경매대형 (서버 경매 · 정해진 때 한 물건씩)"""
    c.rect(x + 4, y + 4, x + w - 4, y + h - 4, fill=(30, 18, 14, 240), r=2)
    for k in range(7):  # 붉은 휘장
        c.rect(x + 6 + k * 29, y + 6, x + 20 + k * 29, y + 40, fill=(120, 30, 30, 200))
    c.text(x + w / 2, y + 8, '토요일 밤 서버 경매 · 3 / 5', 6.0, GOLD_HI, bold=True, anchor='ma')
    figure(c, x + 36, y + 120, 1.6, 4, armor=(60, 40, 90))
    c.rect(x + 22, y + 104, x + 52, y + 122, fill=(110, 74, 40, 255))
    c.text(x + 37, y + 124, '경매인', 4.8, DIM, anchor='ma')
    c.d.ellipse([S(x + 88), S(y + 92), S(x + 140), S(y + 104)], fill=(70, 60, 64, 255))
    c.rect(x + 98, y + 72, x + 130, y + 98, fill=(90, 80, 84, 255))
    mat(c, x + 101, y + 48, 26, 'star')
    c.text(x + 114, y + 106, '별의 조각', 6.0, CREAM, bold=True, anchor='ma')
    c.text(x + 114, y + 115, '현재가 48,000 G', 6.4, GOLD_HI, bold=True, anchor='ma')
    c.text(x + 114, y + 125, '최고 입찰 Rowan', 5.0, CREAM, anchor='ma')
    ring(c, x + 176, y + 66, 13, 18 / 30, RED, w=2.2); c.text(x + 176, y + 61, '0:18', 7.0, (255, 230, 220), bold=True, anchor='ma')
    c.text(x + 176, y + 82, '하나 · 둘 ·', 4.8, DIM, anchor='ma')
    button(c, x + 64, y + 140, x + 100, y + 151, '+1,000', 'n', 5.0); button(c, x + 102, y + 140, x + 138, y + 151, '+5,000', 'p', 5.0); button(c, x + 140, y + 140, x + 168, y + 151, '직접', 'n', 5.0)
    c.text(x + 10, y + 158, '다음: 이그니튬 주괴 ×2 · 고급 뽑기권', 4.8, DIM)
    c.text(x + 10, y + 166, '입찰 기록: Rowan 48,000 · Aria_K 47,000 · 나 45,000', 4.6, DIM)


def img_auction_screen():
    W, H = 690, 300
    c = sheet(W, H, '6단계 ③ 경매장 화면 (세 가지)', '모두 같은 것: 마을의 경매인 NPC 또는 명령으로 엶 · 판 사람 · 현재가 · 즉시 구매가 (넣을 때만) · 남은 시간 · 밀리면 알림 · 낙찰품은 낙찰함으로 — 수수료 · 기간은 표에서 고르심')
    opts = [('가 · 목록형', ['물건 줄 목록 + 오른쪽 입찰 판', '많은 물건을 빨리 훑기 좋음 (플레이어 상점과 비슷한 결)'], auc_a),
            ('나 · 카드형', ['물건마다 카드 (그림 · 값 · 남은 시간)', '보기 좋고 눌러서 입찰'], auc_b),
            ('다 · 경매대형', ['정해진 때 서버가 여는 「서버 경매」 용', '한 물건씩 30초 · 「하나 · 둘 ·」 — 가 · 나와 함께 씀'], auc_c)]
    for i, (t, lines, fn) in enumerate(opts):
        x0 = 14 + i * 224; shot(c, x0, 48, 214, 196, seed=31 + i, horde=False)
        shade(c, x0, 48, x0 + 214, 244, a=110)
        fn(c, x0, 48, 214, 196); caption(c, x0 + 2, 250, t, lines)
    return c.im.convert('RGB')


# ------------------------------------------------------------------ 경매 ② 알림 (공통)

def toast(c, x, y, w, title, line, col, btn=None, it=None):
    c.panel(x, y, x + w, y + 24, a=232)
    c.rect(x + .7, y + .7, x + 2.4, y + 23.3, fill=col + (255,))
    if it: item(c, x + 5, y + 4, 16, it)
    tx = x + (24 if it else 6)
    c.text(tx, y + 2.6, title, 5.8, GOLD_HI, bold=True); c.text(tx, y + 12.6, line, 5.0, CREAM)
    if btn: button(c, x + w - 38, y + 7, x + w - 4, y + 18, btn, 'p', 4.8)


def img_auction_notice():
    W, H = 690, 250
    c = sheet(W, H, '6단계 ④ 경매 알림 (어느 화면을 고르셔도 같음)', '오른쪽 위에 잠깐 뜨는 쪽지 · 왼쪽 아래 채팅에도 한 줄 · 접속하지 않았을 때 생긴 일은 다음 접속 때 모아서')
    shot(c, 14, 48, 662, 150, seed=41, horde=False)
    tx = 468
    toast(c, tx, 54, 200, '더 높은 입찰이 들어왔습니다', '강화 보호권 — 13,300 G (Rowan)', RED, '다시 입찰', ('scroll', None))
    toast(c, tx, 82, 200, '낙찰!', '고급 뽑기권 — 41,500 G · 낙찰함에서 받기', GREEN, '낙찰함', ('ticket', None))
    toast(c, tx, 110, 200, '팔렸습니다', '고운 보석 ×8 — 14,000 G (수수료 5% 뺀 13,300 G)', YEL, None, ('gem', None))
    toast(c, tx, 138, 200, '유찰', '네더라이트 투구 +2 — 입찰이 없어 낙찰함으로 돌아옴', DIM, '낙찰함', ('helm', (90, 80, 86)))
    shade(c, 20, 132, 440, 192, a=120)
    lines = [('[경매] ', GOLD_HI, '오늘 밤 9시 서버 경매 — 별의 조각 · 이그니튬 주괴 ×2 · 고급 뽑기권 외 2개 [미리 보기]'),
             ('[경매] ', GOLD_HI, 'Rowan 님이 재버워키 +4 를 올렸습니다 (182,000 G부터 · 즉시 240,000 G)'),
             ('[경매] ', GOLD_HI, '마감 2분 안의 입찰로 강화 보호권 경매가 2분 늘었습니다'),
             ('[경매] ', GOLD_HI, '접속하지 않은 동안: 낙찰 1 · 팔림 2 (27,300 G) · 밀림 1')]
    for k, (a, col, b) in enumerate(lines):
        c.text(24, 136 + k * 13, a, 5.4, col, bold=True); c.text(24 + c.tw(a, 5.4, bold=True), 136 + k * 13, b, 5.4, CREAM)
    caption(c, 16, 204, '알림 네 가지 + 채팅 줄', ['밀림 (다시 입찰) · 낙찰 (낙찰함) · 팔림 (수수료 뺀 금액) · 유찰 (돌아옴)', '서버 경매는 그날 미리 알리고, 마감 직전 입찰은 2분 늘림 (몰래 마지막 1초 입찰 막기)'])
    return c.im.convert('RGB')


if __name__ == '__main__':
    os.makedirs(OUT, exist_ok=True)
    for name, fn in (('raid_1_hud', img_raid_hud), ('raid_2_result', img_raid_result), ('auction_1_screen', img_auction_screen), ('auction_2_notice', img_auction_notice)):
        im = fn(); p = os.path.join(OUT, name + '.png'); im.save(p, optimize=True); print(p, im.size)
