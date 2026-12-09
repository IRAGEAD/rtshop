#!/usr/bin/env python3
"""12-09 16:08 새 화살 넷 (로켓 추진 · 지뢰 · 튕기는 · 산탄) — 고르기용 그림 시안 (화살마다 세 가지) + 어떻게 움직이는지 + 모습이 제대로 보이게 할 곳.
python3 tools/gen_arrows4_mock.py  →  docs/design/a4/a4_1_rocket.png · a4_2_mine.png · a4_3_bounce.png · a4_4_scatter.png · a4_5_display.png
그림은 실제 16×16 아이템 그림으로 그린다 (고르면 그대로 모드의 그림이 된다: docs/design/a4/tex/<화살>_<시안>.png).
"""
import math
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import gen_arrow_mock as M  # noqa: E402
from gen_party_mock import C, S, sheet, GOLD, GOLD_HI, GOLD_LO, CREAM, DIM  # noqa: E402
from PIL import Image  # noqa: E402

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OUT = os.path.join(ROOT, 'docs/design/a4')
TEX = os.path.join(OUT, 'tex')
put = M.put
WHITE_F = M.WHITE_F
STEEL = [(232, 236, 242), (168, 176, 188), (92, 100, 114)]
DARK = [(120, 124, 132), (70, 72, 80), (38, 40, 46)]


def shaft(im, light=M.WOOD_L, dark=M.WOOD_D, nock=M.NOCK):
    put(im, M.SHAFT_L, light); put(im, M.SHAFT_D, dark); put(im, M.NOCKS, nock)


# ------------------------------------------------------------------ 로켓 추진 화살

def rocket_a():   # 가 · 추진통: 쇠 머리 + 붉은 추진통 (화살대 가운데) + 쇠 날개 + 꼬리의 분사구
    im = M.new(); shaft(im)
    M.head(im, STEEL)
    tube = [(10, 4), (9, 5), (8, 6), (7, 7), (11, 4), (10, 5), (9, 6), (8, 7), (9, 4), (8, 5), (7, 6), (6, 7)]
    put(im, tube, (176, 40, 34)); put(im, [(9, 4), (8, 5), (7, 6), (6, 7)], (226, 82, 60)); put(im, [(11, 4), (10, 5)], (110, 24, 22))
    put(im, [(10, 3), (6, 8), (5, 8)], (196, 196, 204))   # 앞뒤 고리
    put(im, M.VANE_U, (186, 190, 198)); put(im, M.VANE_D, (120, 124, 134))
    put(im, [(1, 14)], (255, 168, 60)); put(im, [(0, 15)], (255, 226, 120)); put(im, [(2, 13)], (90, 90, 96))
    return im


def rocket_b():   # 나 · 불꽃놀이 꼴: 붉은 · 흰 줄 종이 통 + 뾰족한 붉은 머리 + 꼬리 심지 불똥
    im = M.new(); shaft(im)
    cone = {(12, 1): 2, (13, 1): 1, (14, 1): 1, (12, 2): 2, (13, 2): 1, (14, 2): 1, (13, 3): 2, (14, 3): 2, (15, 0): 1, (11, 2): 3, (12, 3): 3, (13, 4): 3}
    M.head(im, [(255, 240, 236), (222, 56, 48), (150, 30, 28)], cone)
    stripes = [(11, 3), (10, 4), (9, 5), (8, 6), (7, 7), (11, 4), (10, 5), (9, 6), (8, 7), (10, 3), (9, 4), (8, 5), (7, 6)]
    for i, (x, y) in enumerate(stripes):
        put(im, [(x, y)], (226, 52, 44) if (x + y) % 2 == 0 else (246, 240, 232))
    put(im, M.VANE_U, (226, 52, 44)); put(im, M.VANE_D, (170, 36, 32))
    put(im, [(1, 14), (0, 15)], (255, 214, 96)); put(im, [(2, 13)], (120, 84, 44))
    return im


def rocket_c():   # 다 · 쇠 날개 다트: 검은 쇠 몸 · 긴 바늘 머리 · 쇠 날개 · 푸른 분사 불
    im = M.new()
    put(im, M.SHAFT_L, (96, 100, 112)); put(im, M.SHAFT_D, (54, 56, 64)); put(im, M.NOCKS, (40, 42, 48))
    needle = {(15, 0): 1, (14, 1): 1, (13, 2): 1, (13, 1): 2, (14, 2): 2, (12, 2): 3, (13, 3): 3, (12, 3): 2, (11, 3): 3, (12, 4): 3}
    M.head(im, STEEL, needle)
    put(im, M.VANE_U, (70, 74, 84)); put(im, M.VANE_D, (44, 46, 54)); put(im, [(3, 10), (5, 12)], (150, 156, 170))
    put(im, [(1, 14)], (140, 220, 255)); put(im, [(0, 15)], (230, 250, 255)); put(im, [(8, 7), (9, 6)], (110, 200, 255))
    return im


# ------------------------------------------------------------------ 지뢰 화살

def mine_a():     # 가 · 납작 원반: 국방색 원반 머리 + 가운데 누름 단추
    im = M.new(); M.body(im, WHITE_F)
    disc = [(12, 1), (13, 1), (14, 1), (11, 2), (12, 2), (13, 2), (14, 2), (15, 2), (11, 3), (12, 3), (13, 3), (14, 3), (12, 4), (13, 4), (14, 0), (15, 1)]
    put(im, disc, (86, 92, 60)); put(im, [(12, 1), (13, 1), (11, 2)], (122, 128, 86)); put(im, [(14, 3), (13, 4), (15, 2)], (52, 56, 36))
    put(im, [(13, 2)], (60, 60, 60)); put(im, [(12, 2)], (196, 60, 50))
    return im


def mine_b():     # 나 · 가시 기뢰: 둥근 쇠공 머리 + 가시 넷
    im = M.new(); M.body(im, WHITE_F)
    ball = [(12, 1), (13, 1), (11, 2), (12, 2), (13, 2), (14, 2), (11, 3), (12, 3), (13, 3), (14, 3), (12, 4), (13, 4)]
    put(im, ball, (60, 62, 70)); put(im, [(12, 1), (11, 2), (12, 2)], (110, 114, 124)); put(im, [(14, 3), (13, 4)], (34, 36, 40))
    put(im, [(12, 0), (15, 3), (10, 2), (13, 5), (15, 0)], (150, 156, 166)); put(im, [(13, 2)], (220, 64, 52))
    return im


def mine_c():     # 다 · 흙빛 덮개: 흙 · 돌 빛 얼룩 머리 (눈에 잘 안 띄는 결)
    im = M.new(); M.body(im, WHITE_F)
    M.head(im, [(150, 128, 96), (112, 92, 66), (78, 62, 44)])
    put(im, [(13, 1), (12, 3), (14, 4)], (96, 104, 74)); put(im, [(12, 2), (14, 2)], (128, 128, 120)); put(im, [(13, 2)], (70, 70, 70))
    return im


# ------------------------------------------------------------------ 튕기는 화살

def bounce_a():   # 가 · 푸른 빛 고리: 청록 빛 머리 + 머리 뒤 빛 고리 (소바의 정찰 화살 느낌)
    im = M.new(); M.body(im, [(220, 240, 246), (150, 196, 212)])
    M.head(im, [(214, 255, 250), (64, 214, 214), (24, 120, 140)])
    put(im, [(10, 3), (11, 4), (9, 4), (10, 5)], (120, 250, 240)); put(im, [(15, 0)], (240, 255, 255)); put(im, [(8, 2), (15, 6)], (90, 230, 220))
    return im


def bounce_b():   # 나 · 고무 공 머리: 둥근 주황 공 + 흰 빛점
    im = M.new(); M.body(im, WHITE_F)
    ball = [(12, 1), (13, 1), (14, 1), (11, 2), (12, 2), (13, 2), (14, 2), (12, 3), (13, 3), (14, 3), (13, 0), (15, 2)]
    put(im, ball, (236, 120, 40)); put(im, [(13, 0), (12, 1), (11, 2)], (255, 170, 80)); put(im, [(14, 3), (15, 2)], (176, 70, 24))
    put(im, [(13, 1)], (255, 244, 220)); put(im, [(11, 3), (12, 4)], (120, 84, 44))
    return im


def bounce_c():   # 다 · 각진 거울 머리: 은빛 각진 머리 + 반사 빛줄
    im = M.new(); M.body(im, WHITE_F)
    angular = {(12, 1): 1, (13, 1): 1, (14, 1): 1, (15, 0): 1, (11, 2): 2, (12, 2): 1, (13, 2): 2, (14, 2): 2, (11, 3): 3, (12, 3): 2, (13, 3): 3, (12, 4): 3, (14, 0): 2, (15, 1): 2}
    M.head(im, [(250, 252, 255), (180, 190, 206), (100, 110, 130)], angular)
    put(im, [(13, 1), (14, 0)], (255, 255, 255)); put(im, [(9, 1), (8, 2), (15, 5)], (200, 220, 255))
    return im


# ------------------------------------------------------------------ 산탄 화살

def scatter_a():  # 가 · 쇠구슬 묶음 머리
    im = M.new(); M.body(im, WHITE_F)
    balls = [(12, 1), (14, 1), (11, 3), (13, 3), (15, 2), (13, 1), (12, 2), (14, 3)]
    put(im, balls, (150, 154, 164)); put(im, [(12, 1), (14, 1), (11, 3), (15, 2)], (214, 218, 226)); put(im, [(13, 2)], (70, 72, 80))
    put(im, [(12, 4), (10, 3)], (110, 112, 120))
    return im


def scatter_b():  # 나 · 탄피 통: 붉은 통 + 놋쇠 바닥 (산탄총 탄 꼴)
    im = M.new(); M.body(im, WHITE_F)
    shell = [(12, 1), (13, 1), (11, 2), (12, 2), (13, 2), (14, 2), (12, 3), (13, 3), (14, 1), (15, 0), (14, 3), (13, 4)]
    put(im, shell, (196, 44, 40)); put(im, [(14, 1), (15, 0), (13, 1)], (238, 88, 72))
    put(im, [(11, 3), (12, 4), (11, 4), (10, 4)], (214, 170, 72)); put(im, [(15, 1), (14, 0)], (120, 120, 128))
    return im


def scatter_c():  # 다 · 부챗살 머리: 끝이 다섯 갈래로 벌어진 작은 촉
    im = M.new(); M.body(im, WHITE_F)
    put(im, [(12, 3), (13, 2)], (150, 154, 164))
    tips = [(15, 0), (14, 0), (15, 1), (12, 0), (15, 3), (13, 1), (14, 2)]
    put(im, tips, (214, 218, 226)); put(im, [(11, 0), (15, 4), (10, 1), (15, 5)], (150, 154, 164))
    put(im, [(13, 1), (14, 2)], (110, 112, 120))
    return im


ARROWS = {
    'rocket': ('로켓 추진 화살', [('가', '추진통', '쇠 머리 + 붉은 추진통 + 쇠 날개, 꼬리에 분사구', rocket_a),
                                  ('나', '불꽃놀이 꼴', '붉은 · 흰 줄 종이 통 + 뾰족한 붉은 머리', rocket_b),
                                  ('다', '쇠 날개 다트', '검은 쇠 몸 · 긴 바늘 머리 · 푸른 분사 불', rocket_c)]),
    'mine': ('지뢰 화살', [('가', '납작 원반', '국방색 원반 머리 + 붉은 누름 단추', mine_a),
                           ('나', '가시 기뢰', '둥근 쇠공 머리에 가시 넷', mine_b),
                           ('다', '흙빛 덮개', '흙 · 돌 빛 얼룩 (눈에 잘 안 띄는 결)', mine_c)]),
    'bounce': ('튕기는 화살', [('가', '푸른 빛 고리', '청록 빛 머리 + 빛 고리 (정찰 화살 느낌)', bounce_a),
                               ('나', '고무 공 머리', '둥근 주황 공 머리', bounce_b),
                               ('다', '각진 거울 머리', '은빛 각진 머리 + 반사 빛줄', bounce_c)]),
    'scatter': ('산탄 화살', [('가', '쇠구슬 묶음', '작은 쇠구슬 여럿을 묶은 머리', scatter_a),
                              ('나', '탄피 통', '붉은 통 + 놋쇠 바닥 (산탄총 탄 꼴)', scatter_b),
                              ('다', '부챗살 머리', '다섯 갈래로 벌어진 작은 촉', scatter_c)]),
}


# ------------------------------------------------------------------ 그리기 도움

def sky(c, x0, y0, x1, y1, top=(126, 170, 232), bot=(196, 222, 250)):
    h = y1 - y0
    for i in range(int(h)):
        t = i / max(1, h - 1)
        col = tuple(int(top[k] + (bot[k] - top[k]) * t) for k in range(3))
        c.rect(x0, y0 + i, x1, y0 + i + 1.05, fill=col + (255,))


def ground(c, x0, y0, x1, y1, col=(98, 152, 64), dirt=(122, 86, 56)):
    c.rect(x0, y0, x1, y1, fill=dirt + (255,))
    c.rect(x0, y0, x1, y0 + 3, fill=col + (255,))
    for i in range(int(x0), int(x1), 6):
        c.rect(i, y0, i + 3, y0 + 1.4, fill=tuple(min(255, v + 24) for v in col) + (255,))


def side_arrow(c, x, y, length, head_col, body_col=(176, 130, 76), fl=(240, 240, 236), scale=1.0):
    """옆에서 본 날아가는 화살 (오른쪽이 머리)."""
    u = 1.6 * scale
    c.rect(x, y - u * .5, x + length, y + u * .5, fill=body_col + (255,))
    c.rect(x - u * .2, y - u * 2, x + u * 3, y - u * .5, fill=fl + (255,)); c.rect(x - u * .2, y + u * .5, x + u * 3, y + u * 2, fill=fl + (230,))
    c.rect(x + length, y - u * 1.3, x + length + u * 2.2, y + u * 1.3, fill=head_col + (255,))
    c.rect(x + length + u * 2.2, y - u * .6, x + length + u * 3.2, y + u * .6, fill=head_col + (255,))


def card(c, x, y, w, h, letter, title, desc, tex, glow):
    c.panel(x, y, x + w, y + h, a=236, r=2)
    c.text(x + 8, y + 7, '시안 ' + letter, 7.2, GOLD_HI, bold=True)
    c.text(x + 44, y + 7.4, title, 7.0, CREAM, bold=True)
    M.mc_slot(c, x + 8, y + 22, 46); M.paste_px(c, tex, x + 11, y + 25, 40)
    M.mc_slot(c, x + 60, y + 34, 22); M.paste_px(c, tex, x + 62, y + 36, 18)
    c.text(x + 86, y + 38, '가방 · 핫바 크기', 5.6, DIM)
    # 날아가는 모습 (하늘)
    sky(c, x + 8, y + 74, x + w - 8, y + 100)
    side_arrow(c, x + 18, y + 87, 52, glow)
    c.text(x + 8, y + 104, desc, 5.9, DIM)


# ------------------------------------------------------------------ 시안 장

def img_rocket():
    W, H = 640, 612
    c = sheet(W, H, '① 로켓 추진 화살 — 그림 시안 셋 · 어떻게 날아가나',
              '장거리용 · 순수 물리 타격 (폭발 없음) · 끝까지 당겨 쏘아야 점화 · 점화 뒤 일직선으로 가속 — 빠를수록 피해 · 관통이 늘어남')
    for i, (letter, title, desc, fn) in enumerate(ARROWS['rocket'][1]):
        tex = fn(); tex.save(os.path.join(TEX, 'rocket_%s.png' % 'abc'[i]))
        card(c, 14 + i * 206, 48, 200, 116, letter, title, desc, tex, [(150, 156, 166), (222, 56, 48), (70, 74, 84)][i])
    # 비행 그림: 쏨 → 0.5초 뒤 점화 → 가속 (점점 길어지는 불꽃 · 연기)
    y0 = 176
    c.panel(14, y0, W - 14, y0 + 150, a=236, r=2)
    c.text(24, y0 + 8, '날아가는 길 (추천 「보통」 기준)', 7.6, GOLD_HI, bold=True)
    sky(c, 24, y0 + 24, W - 24, y0 + 106)
    ground(c, 24, y0 + 106, W - 24, y0 + 116)
    # 활 · 사람
    c.rect(32, y0 + 80, 38, y0 + 104, fill=(70, 50, 30, 255)); c.rect(30, y0 + 72, 40, y0 + 80, fill=(224, 172, 132, 255))
    # 점화 전: 살짝 떨어지는 궤적
    pts = []
    for i in range(18):
        t = i / 17
        pts.append((44 + t * 100, y0 + 82 + 8 * t * t))
    for (x1, y1), (x2, y2) in zip(pts, pts[1:]):
        c.d.line([(S(x1), S(y1)), (S(x2), S(y2))], fill=(255, 255, 255, 160), width=S(.8))
    ix, iy = pts[-1]
    c.text(ix - 30, iy + 6, '0.5초 · 점화 (불꽃 · 「쉭!」)', 6.0, (255, 214, 120))
    # 점화: 불꽃 별
    for a in range(8):
        r = 6
        c.d.line([(S(ix), S(iy)), (S(ix + math.cos(a * math.pi / 4) * r), S(iy + math.sin(a * math.pi / 4) * r))], fill=(255, 196, 80, 230), width=S(.9))
    # 가속: 일직선, 연기 꼬리가 점점 길어짐
    x = ix
    for k in range(5):
        seg = 40 + k * 26
        c.rect(x, iy - .6, x + seg, iy + .6, fill=(255, 255, 255, 120))
        for j in range(int(seg / 6)):
            px = x + j * 6
            c.rect(px, iy - 1.4 - j % 2, px + 3, iy + 1.4 + j % 2, fill=(214, 214, 214, 80 + k * 20))
        x += seg
        side_arrow(c, x - 18, iy, 14, (176, 40, 34), scale=.8)
        c.rect(x - 22, iy - 1.2, x - 18, iy + 1.2, fill=(255, 150, 40, 255))
        c.text(x - 34, iy - 14 - (k % 2) * 6, ['×1.0', '×1.3', '×1.6', '×1.8', '×2.0'][k], 6.0, CREAM, bold=True)
    c.text(24, y0 + 120, '점화 뒤 1.5초 동안 빨라져 끝까지 당긴 보통 화살의 2배 빠르기 · 3초 동안 일직선 (그 뒤 보통처럼 떨어짐) · 사거리 약 4배', 6.2, CREAM)
    c.text(24, y0 + 132, '빠르기에 따라: 피해 ×2 까지 (바닐라 화살 셈 그대로) · ×1.5 빠르기부터 1마리 꿰뚫음, ×2 에서 3마리 · 방어 25% 무시 — 보스에게는 피해 ×0.75', 6.2, CREAM)
    # 소리 (12-09 16:21 「속도감 — 특히 날아갈 때」) · 당기기
    y1 = y0 + 158
    c.panel(14, y1, W - 14, y1 + 268, a=236, r=2)
    c.text(24, y1 + 8, '효과음 — 소리 시안 셋 (함께 보낸 소리 파일로 들어 보기 · 모두 새로 만든 소리)', 7.4, GOLD_HI, bold=True)
    opts = [('ㄱ', '제트 「쉬이이—」', '거친 분사 굉음 + 타닥이는 불똥 (로켓 모터 느낌)', 'rocket_a_제트.mp3'),
            ('ㄴ', '휘슬 「삐유우웅」', '우는 소리가 빠르기에 따라 올라감 (불꽃놀이 로켓 느낌)', 'rocket_b_휘슬.mp3'),
            ('ㄷ', '바람 가르기 「슈우욱」', '엔진 소리 없이 공기를 찢는 소리 + 깃 떨림', 'rocket_c_바람.mp3')]
    for i, (k, t, d, fn) in enumerate(opts):
        y = y1 + 24 + i * 22
        c.text(28, y, k, 7.0, GOLD_HI, bold=True); c.text(42, y, t, 6.6, CREAM, bold=True)
        c.text(150, y + .4, d, 6.0, CREAM); c.text(150, y + 10, fn + '  = ① 쏜 사람 → ② 곁 4칸을 지날 때 → ③ 맞는 쪽', 5.4, DIM)
    rows = [('쏠 때', '활 소리 (바닐라) + 심지 「치지직」 — 화살을 따라감'),
            ('점화', '「푸슉!」 + 낮은 「쿵」 (96칸 밖까지 들림)'),
            ('날아갈 때', '소리가 화살을 따라 움직임 · 빠를수록 높고 크고 밝게'),
            ('', '(느린 소리 → 빠른 소리로 섞임) · 다가오면 높게, 멀어지면'),
            ('', '낮게 (도플러) — 「휘이이—우웅」'),
            ('곁을 지날 때', '8칸 안을 지나가면 「휘익—」 바람 찢는 소리를 더함'),
            ('맞을 때', '「퍽!」 묵직하게 — 빠를수록 크게'),
            ('다 타면', '「피식」 하고 꺼짐 (그 뒤 보통 화살처럼 떨어짐)')]
    for i, (a_, b_) in enumerate(rows):
        y = y1 + 96 + i * 12
        if a_:
            c.text(28, y, a_, 6.2, (255, 214, 120), bold=True)
        c.text(84, y, b_, 6.1, CREAM)
    # 곁을 지날 때의 음 높이 · 크기 (시안 ㄱ, 틱마다)
    import json as _j
    cur = _j.load(open(os.path.join(OUT, 'sound/passby_curve.json')))['a']
    gx0, gy0, gw, gh = 352, y1 + 98, 262, 82
    c.rect(gx0, gy0, gx0 + gw, gy0 + gh, fill=(28, 24, 20, 255))
    c.text(gx0, gy0 - 12, '② 곁 4칸을 지날 때 (시안 ㄱ): 음 높이 · 크기', 6.2, GOLD_HI, bold=True)
    near = [r for r in cur if r['dist'] < 100]
    t0, t1 = near[0]['t'], near[-1]['t']
    def X(t): return gx0 + 6 + (t - t0) / max(1e-6, t1 - t0) * (gw - 12)
    def Yp(p): return gy0 + gh - 6 - (p - 0.5) / 1.5 * (gh - 12)
    def Yl(l): return gy0 + gh - 6 - l * (gh - 12)
    for key, fy, col in (('pitch', Yp, (255, 190, 90, 255)), ('level', Yl, (120, 220, 255, 255))):
        pts = [(S(X(r['t'])), S(fy(r[key]))) for r in near]
        for q1, q2 in zip(pts, pts[1:]):
            c.d.line([q1, q2], fill=col, width=S(1.0))
    tc = min(near, key=lambda r: r['dist'])['t']
    c.d.line([(S(X(tc)), S(gy0 + 3)), (S(X(tc)), S(gy0 + gh - 3))], fill=(255, 255, 255, 90), width=S(.5))
    c.text(X(tc) + 3, gy0 + 3, '바로 곁', 5.4, DIM)
    c.text(gx0, gy0 + gh + 4, '음 높이 (주황) · 크기 (파랑) — 다가올 때 높게 → 곁을 지나는 순간 뚝 떨어짐 (한 옥타브쯤)', 5.4, CREAM)
    c.text(24, y1 + 200, '끝까지 당기기: 활을 끝까지 (1초) 당겨 쏜 것만 점화 — 덜 당기면 점화하지 않고 보통 화살처럼 날아감 (쇠뇌는 언제나 끝까지)', 6.4, (255, 190, 170))
    c.text(24, y1 + 214, '날아가는 동안 꼬리에 불꽃 · 연기 알갱이, 맞은 자리에 불똥 — 블록은 부서지지 않음 · 불을 놓지 않음', 6.4, DIM)
    c.text(24, y1 + 232, '소리 파일의 활 소리만 견주기용으로 비슷하게 만든 것 (게임에서는 바닐라 활 소리). 고르신 소리는 같은 방법으로 게임에 넣을 소리 파일로 만듦.', 5.8, DIM)
    c.text(24, y1 + 246, '마인크래프트 소리 장치의 한계: 음 높이는 0.5 ~ 2배, 매 틱(0.05초) 바뀜 — 파일은 그 한계대로 만든 것.', 5.8, DIM)
    c.im.save(os.path.join(OUT, 'a4_1_rocket.png'))


def img_mine():
    W, H = 640, 446
    c = sheet(W, H, '② 지뢰 화살 — 그림 시안 셋 · 지뢰가 보이는 모습',
              '맞은 자리에 지뢰를 묻음 · 몹(과 PvP 구역의 남)이 밟으면 바로 터짐 · 블록은 부서지지 않음 · 나와 파티원 · 우리 펫은 밟아도 안 터짐')
    for i, (letter, title, desc, fn) in enumerate(ARROWS['mine'][1]):
        tex = fn(); tex.save(os.path.join(TEX, 'mine_%s.png' % 'abc'[i]))
        card(c, 14 + i * 206, 48, 200, 116, letter, title, desc, tex, [(86, 92, 60), (60, 62, 70), (112, 92, 66)][i])
    y0 = 176
    c.panel(14, y0, W - 14, y0 + 158, a=236, r=2)
    c.text(24, y0 + 8, '땅에 묻힌 지뢰가 보이는 정도 (고를 것 — 아래 세 가지)', 7.6, GOLD_HI, bold=True)
    looks = [('ㄱ', '거의 안 보임 (추천)', '풀 · 흙 위에 납작한 어두운 판 하나 (1/16 칸 높이)\n남은 몰라봄 · 나와 파티원에게만 붉은 점이 깜빡'),
             ('ㄴ', '감쪽같이 숨김', '그 블록과 같은 색 판 — 나와 파티원에게만\n흰 테두리가 보임 (남은 전혀 모름)'),
             ('ㄷ', '작은 쇠 원반', '쇠 원반 + 붉은 불이 깜빡 — 누구나 보면 알 수 있음\n(몹은 보든 말든 밟음)')]
    for i, (k, t, d) in enumerate(looks):
        x = 24 + i * 202
        sky(c, x, y0 + 26, x + 190, y0 + 92)
        # 블록 셋 (풀)
        for b in range(3):
            bx = x + 10 + b * 57
            c.rect(bx, y0 + 46, bx + 57, y0 + 92, fill=(122, 86, 56, 255))
            c.rect(bx, y0 + 46, bx + 57, y0 + 58, fill=(98, 152, 64, 255))
            c.rect(bx + 56.4, y0 + 46, bx + 57, y0 + 92, fill=(84, 60, 40, 255))
            for j in range(0, 56, 7):
                c.rect(bx + j, y0 + 46, bx + j + 3, y0 + 48, fill=(124, 182, 84, 255))
        mx = x + 88
        if i == 0:
            c.rect(mx - 8, y0 + 44.2, mx + 8, y0 + 46, fill=(70, 74, 52, 255)); c.rect(mx - 1, y0 + 43.4, mx + 1, y0 + 44.2, fill=(200, 50, 44, 255))
        elif i == 1:
            c.rect(mx - 8, y0 + 44.4, mx + 8, y0 + 46, fill=(104, 160, 70, 255)); c.rect(mx - 8.6, y0 + 43.8, mx + 8.6, y0 + 46.4, outline=(255, 255, 255, 200), width=.4)
        else:
            c.rect(mx - 6, y0 + 43, mx + 6, y0 + 46, fill=(150, 154, 164, 255)); c.rect(mx - 6, y0 + 43, mx + 6, y0 + 44, fill=(200, 204, 214, 255))
            c.rect(mx - 1, y0 + 41.6, mx + 1, y0 + 43, fill=(240, 60, 50, 255))
        c.text(x, y0 + 98, k + ' · ' + t, 7.0, GOLD_HI if i == 0 else CREAM, bold=True)
        for j, line in enumerate(d.split('\n')):
            c.text(x, y0 + 112 + j * 11, line, 5.9, DIM)
    y1 = y0 + 166
    c.panel(14, y1, W - 14, y1 + 96, a=236, r=2)
    c.text(24, y1 + 8, '어떻게 움직이나 (추천 「보통」)', 7.6, GOLD_HI, bold=True)
    lines = ['· 바닥에 맞으면 그 자리에, 벽 · 천장에 맞으면 그 아래 바닥 (4칸 안) 에 묻힘 · 몹에 바로 맞으면 보통 화살처럼 피해만',
             '· 묻고 1초 뒤부터 작동 · 밟으면 곧바로 「딸깍 → 쾅」: 밟은 몹 피해 10 + 반경 2 칸의 다른 몹 피해 5 (보스는 절반) · 블록은 그대로',
             '· 한 사람에 3개까지 (넷째를 묻으면 가장 오래된 것이 사라짐) · 2분이 지나면 저절로 사라짐 · 주울 수 없음',
             '· 소리: 묻을 때 작은 「철컥」, 작동할 때 아주 작은 「삑」 (나에게만), 밟을 때 「딸깍」 + 폭발음 (블록 부서짐 없는 쾅)']
    for i, l in enumerate(lines):
        c.text(24, y1 + 24 + i * 15, l, 6.2, CREAM)
    c.im.save(os.path.join(OUT, 'a4_2_mine.png'))


def img_bounce():
    W, H = 640, 380
    c = sheet(W, H, '③ 튕기는 화살 — 그림 시안 셋 · 어떻게 튕기나',
              '벽 · 바닥 · 천장에 닿으면 들어온 각도대로 튕겨 나감 (소바의 정찰 화살처럼) · 튕긴 뒤에도 맞으면 보통 화살처럼 피해')
    for i, (letter, title, desc, fn) in enumerate(ARROWS['bounce'][1]):
        tex = fn(); tex.save(os.path.join(TEX, 'bounce_%s.png' % 'abc'[i]))
        card(c, 14 + i * 206, 48, 200, 116, letter, title, desc, tex, [(64, 214, 214), (236, 120, 40), (180, 190, 206)][i])
    y0 = 176
    c.panel(14, y0, W - 14, y0 + 190, a=236, r=2)
    c.text(24, y0 + 8, '튕기는 길 (추천 「보통」: 두 번 튕김)', 7.6, GOLD_HI, bold=True)
    # 방 그림: 벽 · 천장 · 바닥
    rx0, ry0, rx1, ry1 = 30, y0 + 26, 360, y0 + 176
    c.rect(rx0, ry0, rx1, ry1, fill=(60, 66, 80, 255))
    c.rect(rx0, ry1 - 12, rx1, ry1, fill=(110, 110, 116, 255)); c.rect(rx0, ry0, rx1, ry0 + 10, fill=(110, 110, 116, 255)); c.rect(rx1 - 12, ry0, rx1, ry1, fill=(110, 110, 116, 255))
    path = [(44, ry1 - 40), (rx1 - 12, ry0 + 60), (230, ry0 + 10), (150, ry1 - 12)]
    cols = [(255, 255, 255, 220), (120, 250, 240, 230), (120, 250, 240, 160)]
    for i, ((x1, y1), (x2, y2)) in enumerate(zip(path, path[1:])):
        c.d.line([(S(x1), S(y1)), (S(x2), S(y2))], fill=cols[i], width=S(1.1))
        if i > 0:
            c.text(x1 - 8, y1 + (6 if i == 2 else -14), '튕김 %d' % i, 6.2, (120, 250, 240), bold=True)
            for a in range(6):
                c.d.line([(S(x1), S(y1)), (S(x1 + math.cos(a) * 4), S(y1 + math.sin(a) * 4))], fill=(255, 255, 210, 220), width=S(.6))
    c.rect(150 - 6, ry1 - 16, 150 + 6, ry1 - 12, fill=(64, 214, 214, 255))
    c.text(36, ry1 - 54, '쏨', 6.4, CREAM, bold=True)
    c.text(118, ry1 - 26, '꽂힘', 6.4, CREAM, bold=True)
    lines = ['· 블록에 닿으면 그 면에 비친 각도로 튕김 (벽 · 바닥 · 천장 모두)',
             '· 튕길 때마다 빠르기 85% 로 (피해도 빠르기만큼) — 몹에 맞으면 거기서 끝',
             '· 두 번 튕긴 뒤에는 보통 화살처럼 꽂힘 (주울 수 있음)',
             '· 바닐라 중력 그대로 (튕긴 뒤에도 떨어짐)',
             '· 소리: 튕길 때 맑은 「띵」 (종 · 모루 높게) + 불똥',
             '· 모퉁이 뒤 · 엄폐물 뒤의 몹을 맞힐 때 씀',
             '· 바퀴에서 튕김 횟수를 바꾸지는 않음 (언제나 같음)']
    for i, l in enumerate(lines):
        c.text(372, y0 + 30 + i * 18, l, 6.2, CREAM)
    c.im.save(os.path.join(OUT, 'a4_3_bounce.png'))


def img_scatter():
    W, H = 640, 420
    c = sheet(W, H, '④ 산탄 화살 — 그림 시안 셋 · 분열 화살과 다른 점',
              '쏘자마자 작은 산탄 여러 발이 넓게 퍼짐 · 가까울수록 강하고 멀면 약함 · 맞으면 밀려나고 느려짐 (높은 저지력) — 여럿을 막을 때')
    for i, (letter, title, desc, fn) in enumerate(ARROWS['scatter'][1]):
        tex = fn(); tex.save(os.path.join(TEX, 'scatter_%s.png' % 'abc'[i]))
        card(c, 14 + i * 206, 48, 200, 116, letter, title, desc, tex, [(150, 154, 164), (196, 44, 40), (214, 218, 226)][i])
    y0 = 176
    c.panel(14, y0, W - 14, y0 + 226, a=236, r=2)
    c.text(24, y0 + 8, '분열 화살 (지금) 과 산탄 화살 (새로) — 위에서 본 그림', 7.6, GOLD_HI, bold=True)
    for k in range(2):
        x0 = 30 + k * 300
        c.rect(x0, y0 + 24, x0 + 286, y0 + 150, fill=(70, 110, 54, 255))
        c.rect(x0 + 4, y0 + 82, x0 + 12, y0 + 92, fill=(224, 172, 132, 255))
        if k == 0:
            c.text(x0, y0 + 156, '분열: 세 발 · 멀리 조준한 곳에서 ±1.5칸', 6.6, CREAM, bold=True)
            for dy in (-1, 0, 1):
                c.d.line([(S(x0 + 12), S(y0 + 87)), (S(x0 + 110), S(y0 + 87)), (S(x0 + 270), S(y0 + 87 + dy * 16))], fill=(70, 170, 156, 255), width=S(1.0))
            c.text(x0 + 96, y0 + 70, '갈라짐 (조준점 10.7칸 앞)', 5.6, (170, 240, 226))
            for dy in (-1, 0, 1):
                c.rect(x0 + 262, y0 + 83 + dy * 16, x0 + 272, y0 + 93 + dy * 16, fill=(120, 30, 30, 255))
            lines = ['멀리 있는 한 무리 · 큰 몹에 셋 다 (곁 두 발 35%)', '밀어내지 않음 · 멀수록 좋음']
        else:
            c.text(x0, y0 + 156, '산탄: 여섯 발 · 쏘자마자 12° 로 퍼짐 · 15칸까지', 6.6, CREAM, bold=True)
            for j in range(6):
                a = math.radians(-12 + j * 4.8)
                ex, ey = x0 + 12 + math.cos(a) * 150, y0 + 87 + math.sin(a) * 150
                c.d.line([(S(x0 + 12), S(y0 + 87)), (S(ex), S(ey))], fill=(214, 218, 226, 200), width=S(.7))
                c.rect(ex - 1.5, ey - 1.5, ex + 1.5, ey + 1.5, fill=(214, 218, 226, 255))
            for dy in (-22, -6, 10, 26):
                c.rect(x0 + 92, y0 + 83 + dy, x0 + 102, y0 + 93 + dy, fill=(120, 30, 30, 255))
                c.d.line([(S(x0 + 104), S(y0 + 88 + dy)), (S(x0 + 116), S(y0 + 88 + dy))], fill=(255, 220, 120, 255), width=S(.8))
            c.text(x0 + 130, y0 + 40, '맞으면 밀려남 + 1초 느림', 6.0, (255, 220, 120))
            c.text(x0 + 168, y0 + 132, '15칸 밖에서는 힘이 빠져 사라짐', 5.8, DIM)
            lines = ['가까운 여럿에게 · 한 발 피해 30% (가까우면 6발 다 맞아 180%)', '밀어내고 느리게 해 달려드는 무리를 막음 (보스는 밀리지 않고 피해 절반)']
        for i, l in enumerate(lines):
            c.text(x0, y0 + 170 + i * 12, l, 6.0, DIM)
    c.text(24, y0 + 206, '· 산탄은 몹이 맞은 뒤의 무적 (0.5초) 을 무시 (분열 곁 화살 · 화살비와 같은 규칙) · 주울 수 없음 · 소리: 묵직한 「퍽」 (산탄총 느낌, 바닐라 소리를 겹침)', 6.0, CREAM)
    c.im.save(os.path.join(OUT, 'a4_4_scatter.png'))


TEXDIR = os.path.join(ROOT, 'src/main/resources/assets/rtshop/textures/item')


def kind_cols(tex):
    """아이템 그림에서 머리 (밝음 · 가운데 · 어두움) · 깃 (위 · 아래) 색을 뽑음."""
    g = lambda x, y: tex.getpixel((x, y))[:3]
    return dict(h=[g(13, 1), g(11, 1), g(10, 1)], f=[g(3, 10), g(5, 11)])


VANILLA = dict(h=[(226, 226, 230), (172, 172, 178), (104, 104, 112)], f=[(244, 244, 240), (196, 196, 196)])


def kind_tex(k):
    return Image.open(os.path.join(TEXDIR, k + '_arrow.png')).convert('RGBA')


def line16(im, a, b, col, steps=40):
    for i in range(steps + 1):
        t = i / steps
        x, y = a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t
        put(im, [(int(round(x)), int(round(y)))], col)


UX, UY = 0.7071, -0.7071   # 화살 쪽 (오른쪽 위)
VX, VY = 0.7071, 0.7071    # 활대 쪽


def at(o, u=0.0, v=0.0):
    return (o[0] + UX * u + VX * v, o[1] + UY * u + VY * v)


def arrow16(im, nock, tip, cols):
    line16(im, nock, at(tip, -1.2), M.WOOD_L)
    put(im, [(int(round(tip[0])), int(round(tip[1])))], cols['h'][0])
    for d, c in ((0.9, cols['h'][1]), (-0.9, cols['h'][2])):
        q = at(tip, -1.0, d); put(im, [(int(round(q[0])), int(round(q[1])))], c)
    q = at(tip, -0.9); put(im, [(int(round(q[0])), int(round(q[1])))], cols['h'][1])
    for d, c in ((0.9, cols['f'][0]), (-0.9, cols['f'][1])):
        for w in (0.6, 1.6):
            q = at(nock, w, d); put(im, [(int(round(q[0])), int(round(q[1])))], c)


def bow16(pull, cols):
    im = M.new(); G = (10.2, 5.8)
    bend = 2.4 + 0.7 * pull
    tips = [at(G, -bend, 7.4), at(G, -bend, -7.4)]
    nock = at(G, -(4.2 + 1.5 * pull))
    for t in tips:
        line16(im, t, nock, (226, 226, 220))
    prev = None
    for i in range(-20, 21):
        t = i / 20
        p = at(G, -bend * t * t, 7.4 * t)
        put(im, [(int(round(p[0])), int(round(p[1])))], (120, 84, 44) if abs(t) > .25 else (84, 56, 30))
    put(im, [(int(round(at(G, .4)[0])), int(round(at(G, .4)[1])))], (150, 108, 60))
    arrow16(im, nock, at(G, 3.2 - 0.9 * pull), cols)
    return im


def crossbow16(cols):
    im = M.new(); G = (10.6, 5.4)
    line16(im, at(G, -11.5), at(G, -1), (92, 64, 36)); line16(im, at(G, -11.5, .8), at(G, -6, .8), (70, 48, 26))
    nock = at(G, -3.4)
    tips = [at(G, -1.6, 6.6), at(G, -1.6, -6.6)]
    for t in tips:
        line16(im, t, nock, (226, 226, 220))
    for i in range(-16, 17):
        t = i / 16
        p = at(G, -1.6 * t * t, 6.6 * t)
        put(im, [(int(round(p[0])), int(round(p[1])))], (150, 154, 164) if abs(t) > .2 else (96, 100, 110))
    arrow16(im, nock, at(G, 3.4), cols)
    return im


def stuck16(cols_list, band=None):
    """사람 (상자꼴) 등에 꽂힌 화살 — 머리는 몸에 묻히고 화살대 · 깃만 보임. band = 깃 앞의 화살 색 띠."""
    im = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
    put(im, [(x, y) for x in range(6, 10) for y in range(1, 5)], (196, 150, 116))
    put(im, [(x, y) for x in range(5, 11) for y in range(5, 11)], (70, 110, 150))
    put(im, [(x, y) for x in range(3, 5) for y in range(5, 10)], (196, 150, 116)); put(im, [(x, y) for x in range(11, 13) for y in range(5, 10)], (196, 150, 116))
    put(im, [(x, y) for x in range(5, 11) for y in range(11, 16)], (60, 60, 96))
    spots = [((7, 7), (3, 4)), ((9, 9), (13, 7)), ((6, 3), (2, 1))]
    for (base, end), cols in zip(spots, cols_list):
        line16(im, base, end, M.WOOD_L)
        put(im, [end], cols['f'][0]); put(im, [(end[0] + (1 if end[0] > base[0] else -1), end[1])], cols['f'][1])
        if band:
            mid = (int(round(base[0] + (end[0] - base[0]) * .62)), int(round(base[1] + (end[1] - base[1]) * .62)))
            put(im, [mid], cols['h'][1])
    return im


def img_display():
    W, H = 640, 520
    c = sheet(W, H, '⑤ 화살의 모습이 쓸 때도 제대로 보이게 — 고칠 곳 (그림은 뜻을 보이는 대강의 꼴)',
              '지금은 가방 · 날아가는 화살 · 블록에 꽂힌 화살만 제 그림이고, 활을 당길 때 · 쇠뇌에 걸었을 때 · 분열 곁 화살 · 화살비 · 몸에 꽂힌 화살은 바닐라 화살로 보임')
    fire = kind_cols(kind_tex('fire')); frost = kind_cols(kind_tex('frost')); split = kind_cols(kind_tex('split'))
    holy = kind_cols(kind_tex('holy')); venom = kind_cols(kind_tex('venom'))
    # 1. 활을 당길 때
    c.panel(14, 48, 318, 236, a=236, r=2)
    c.text(24, 56, '활을 당길 때 (바닐라 활)', 7.6, GOLD_HI, bold=True)
    for r, (lab, cols) in enumerate((('지금', VANILLA), ('불꽃 화살', fire), ('서리 화살', frost))):
        y = 74 + r * 54
        c.text(24, y + 18, lab, 6.4, (255, 170, 150) if r == 0 else CREAM, bold=True)
        for p in range(3):
            x = 84 + p * 76
            M.mc_slot(c, x, y, 46); M.paste_px(c, bow16(p, cols), x + 3, y + 3, 40)
    c.text(24, 226, '당기는 세 단계 모두 화살 머리 · 깃이 그 화살의 그림대로 (손에 든 활 · 남이 든 활 모두)', 5.8, DIM)
    # 2. 쇠뇌
    c.panel(322, 48, W - 14, 236, a=236, r=2)
    c.text(332, 56, '쇠뇌에 걸었을 때 (바닐라 쇠뇌)', 7.6, GOLD_HI, bold=True)
    for i, (lab, cols) in enumerate((('지금 (어떤 화살이든)', VANILLA), ('축복 화살', holy), ('독구름 화살', venom))):
        x = 336 + i * 96
        M.mc_slot(c, x, 76, 64); M.paste_px(c, crossbow16(cols), x + 4, 80, 56)
        c.text(x, 146, lab, 6.2, (255, 170, 150) if i == 0 else CREAM, bold=True)
    c.text(332, 166, '걸어 둔 쇠뇌는 그 화살 그림 (쇠뇌는 걸린 화살을 기억하므로', 6.0, CREAM)
    c.text(332, 178, '남이 든 쇠뇌도 똑같이 보임)', 6.0, CREAM)
    c.text(332, 198, '바퀴로 고른 화살이 바뀌어도, 이미 걸린 화살 그림은 그대로', 5.8, DIM)
    c.text(332, 210, '(쏘면 걸린 그 화살이 나감)', 5.8, DIM)
    # 3. 날아갈 때
    y0 = 244
    c.panel(14, y0, W - 14, y0 + 140, a=236, r=2)
    c.text(24, y0 + 8, '날아갈 때', 7.6, GOLD_HI, bold=True)
    for k, lab in enumerate(('지금', '바뀐 뒤')):
        x = 24 + k * 304
        sky(c, x, y0 + 24, x + 292, y0 + 82)
        c.text(x + 4, y0 + 26, lab + ' — 분열 화살', 6.2, (255, 170, 150) if k == 0 else CREAM, bold=True)
        for j, dy in enumerate((-14, 0, 14)):
            hc = split['h'][1] if (j == 1 or k == 1) else (172, 172, 178)
            fl = split['f'][0] if (j == 1 or k == 1) else (244, 244, 240)
            side_arrow(c, x + 150 + abs(dy) * 2, y0 + 56 + dy, 70, hc, fl=fl)
        c.text(x + 4, y0 + 70, '곁 두 발' + (' = 바닐라 화살' if k == 0 else ' = 분열 화살 그림'), 5.8, DIM)
    # 새 넷의 날아가는 효과
    c.text(24, y0 + 90, '새 화살의 날아가는 효과', 6.6, GOLD_HI, bold=True)
    fx = [('로켓', '점화 뒤 꼬리에 불꽃 · 연기 줄, 빠를수록 길게'), ('지뢰', '보통 화살 (머리만 다름)'),
          ('튕기는', '튕길 때 불똥 + 옅은 빛 꼬리'), ('산탄', '작은 쇠구슬 여섯 알 + 짧은 꼬리 (화살 꼴 아님)')]
    for i, (a, b) in enumerate(fx):
        c.text(24 + (i % 2) * 304, y0 + 104 + (i // 2) * 14, a, 6.2, CREAM, bold=True)
        c.text(64 + (i % 2) * 304, y0 + 104 + (i // 2) * 14, b, 6.0, DIM)
    # 4. 맞았을 때
    y1 = y0 + 148
    c.panel(14, y1, W - 14, y1 + 112, a=236, r=2)
    c.text(24, y1 + 8, '맞았을 때 — 몸에 꽂힌 화살', 7.6, GOLD_HI, bold=True)
    for i, (lab, cl, band) in enumerate((('지금', [VANILLA] * 3, False), ('바뀐 뒤', [fire, frost, split], True))):
        x = 24 + i * 112
        M.mc_slot(c, x, y1 + 24, 64); M.paste_px(c, stuck16(cl, band), x + 4, y1 + 28, 56)
        c.text(x, y1 + 94, lab, 6.2, (255, 170, 150) if i == 0 else CREAM, bold=True)
    lines = ['· 사람 몸에 꽂힌 화살 = 맞은 화살의 그림 — 머리가 몸에 묻혀 깃 쪽만 보이므로 깃 앞에 그 화살 색 띠',
             '· 몹에 맞은 화살은 바닐라처럼 사라짐 (맞은 자리 알갱이만) — 몹 몸에 남게 할지는 고를 것',
             '· 블록에 꽂힌 화살 = 지금도 제 그림 (그대로)',
             '· 아처스 장궁 · 모드 쇠뇌는 그 모드의 모습 (당길 때 그림은 그 모드 것)']
    for i, l in enumerate(lines):
        c.text(250, y1 + 30 + i * 16, l, 6.0, CREAM)
    c.im.save(os.path.join(OUT, 'a4_5_display.png'))


# ================================================================== 둘째 판 (12-09 16:40 답: 로켓 = 다를 다듬기 · 튕기는 화살 = 새 그림 + 새 이름 · 산탄 = 새 그림)

CENTER = [(x, 15 - x) for x in range(4, 12)]      # 화살대 가운데 줄 (x + y = 15)
DARKS = [(x, 16 - x) for x in range(5, 13)]       # 그 아래 줄 (x + y = 16)


def body2(im, lo, hi, light, dark, sheen=None, sheen_cells=((9, 5), (8, 6), (7, 7))):
    put(im, [(x, y) for x, y in CENTER if lo <= x <= hi], light)
    put(im, [(x, y) for x, y in DARKS if lo + 1 <= x <= hi + 1], dark)
    if sheen:
        put(im, list(sheen_cells), sheen)


def fins2(im, up, up_edge, dn, dn_edge):
    put(im, M.VANE_U, up); put(im, [(3, 10), (2, 11), (1, 12)], up_edge)
    put(im, M.VANE_D, dn); put(im, [(5, 12), (4, 13), (3, 14)], dn_edge)


def flame2(im, core, mid, glow):
    put(im, [(1, 14)], core); put(im, [(0, 15)], mid)
    put(im, [(1, 13), (2, 14), (0, 14), (1, 15)], glow)


def needle(im, hi, l, m, d, tip=(15, 0)):
    put(im, [tip], hi); put(im, [(14, 1), (13, 2)], l); put(im, [(12, 3)], m)
    put(im, [(13, 1), (12, 2)], hi); put(im, [(14, 2), (13, 3)], d)


def rocket2_1():   # 다-1 흑철 미사일
    im = M.new()
    body2(im, 4, 10, (104, 110, 122), (56, 60, 70), (156, 162, 176))
    needle(im, (246, 248, 252), (196, 202, 214), (140, 146, 160), (86, 92, 104))
    put(im, [(11, 4)], (214, 54, 46)); put(im, [(12, 4)], (132, 30, 26))
    fins2(im, (76, 82, 94), (150, 158, 172), (46, 50, 58), (100, 106, 118))
    put(im, [(3, 12)], (40, 42, 48)); put(im, [(2, 13)], (28, 30, 34))
    flame2(im, (240, 252, 255), (150, 226, 255), (70, 160, 255, 170))
    return im


def rocket2_2():   # 다-2 청강 창
    im = M.new()
    body2(im, 4, 9, (96, 110, 136), (52, 62, 84), (150, 168, 200))
    put(im, [(15, 0)], (246, 252, 255)); put(im, [(14, 1)], (214, 232, 250)); put(im, [(13, 2)], (168, 198, 232)); put(im, [(12, 3)], (128, 160, 204))
    put(im, [(11, 4)], (100, 130, 178)); put(im, [(13, 1), (12, 2), (11, 3)], (236, 246, 255)); put(im, [(14, 2), (13, 3), (12, 4)], (70, 96, 142))
    put(im, [(10, 5)], (250, 210, 104)); put(im, [(11, 5)], (172, 126, 40))
    put(im, [(6, 9)], (250, 210, 104)); put(im, [(7, 9)], (172, 126, 40))
    fins2(im, (96, 122, 168), (172, 198, 232), (58, 74, 108), (112, 138, 184))
    put(im, [(3, 12)], (44, 48, 60)); put(im, [(2, 13)], (30, 32, 40))
    flame2(im, (255, 238, 176), (255, 158, 60), (110, 160, 255, 170))
    return im


def rocket2_3():   # 다-3 흑금 다트 (검은 유광 + 금빛 테)
    im = M.new()
    body2(im, 4, 10, (44, 44, 52), (22, 22, 26), (128, 128, 142))
    needle(im, (255, 255, 255), (214, 218, 228), (160, 164, 176), (96, 100, 112))
    put(im, [(11, 4)], (250, 212, 104)); put(im, [(12, 4)], (170, 126, 44))
    put(im, [(7, 8)], (250, 212, 104)); put(im, [(8, 8)], (170, 126, 44))
    fins2(im, (36, 36, 42), (236, 196, 92), (20, 20, 24), (176, 134, 52))
    put(im, [(3, 12)], (176, 134, 52)); put(im, [(2, 13)], (70, 56, 30))
    flame2(im, (224, 255, 255), (110, 232, 255), (40, 180, 255, 170))
    return im


def wood_body(im, fl=WHITE_F):
    M.body(im, fl)


def reflect_a():   # 가 · 프리즘 머리 (빛을 꺾는 결정)
    im = M.new(); wood_body(im)
    put(im, [(2, 11), (4, 12)], (168, 132, 255))
    cells = {}
    for x in range(10, 16):
        for y in range(0, 6):
            if abs(x - 13) + abs(y - 2) <= 2:
                cells[(x, y)] = 1
    for (x, y) in cells:
        if x + y <= 14:
            col = (214, 246, 255) if x - y >= 11 else (150, 214, 250)
        elif x + y == 15:
            col = (186, 160, 255)
        else:
            col = (110, 86, 200) if x - y >= 11 else (84, 66, 170)
        put(im, [(x, y)], col)
    put(im, [(15, 0)], (255, 255, 255)); put(im, [(13, 1)], (255, 255, 255)); put(im, [(14, 2)], (230, 214, 255))
    put(im, [(11, 4)], (120, 100, 210)); put(im, [(9, 1), (15, 5)], (200, 230, 255, 200))
    return im


def reflect_b():   # 나 · 납작 끌 머리 + 지그재그 깃
    im = M.new()
    put(im, M.SHAFT_L, M.WOOD_L); put(im, M.SHAFT_D, M.WOOD_D); put(im, M.NOCKS, M.NOCK)
    zig = [(3, 10), (2, 11), (1, 12), (5, 11), (4, 12), (3, 13)]
    put(im, M.VANE_U + M.VANE_D, (36, 36, 40)); put(im, zig, (244, 204, 46))
    put(im, [(12, 1), (13, 2), (14, 3)], (246, 248, 252)); put(im, [(11, 1), (15, 4)], (200, 206, 218))
    put(im, [(11, 2), (12, 3), (13, 4)], (150, 160, 180)); put(im, [(11, 3), (12, 4)], (96, 104, 122)); put(im, [(13, 1), (14, 2)], (226, 232, 242))
    put(im, [(10, 2), (14, 5)], (120, 128, 146))
    return im


def reflect_c():   # 다 · 용수철 머리
    im = M.new(); wood_body(im)
    put(im, [(13, 1), (14, 1), (14, 2), (13, 2), (15, 1), (14, 0)], (196, 202, 214)); put(im, [(14, 0), (13, 1)], (246, 248, 252)); put(im, [(15, 1), (14, 2)], (120, 126, 140))
    coil = [(x, y) for x in range(8, 14) for y in range(1, 9) if 14 <= x + y <= 16 and 3 <= x - y <= 10]
    for x, y in coil:
        k = (x - y) % 3
        put(im, [(x, y)], [(246, 176, 100), (196, 112, 52), (120, 62, 28)][k])
    return im


def scatter2_a():   # 가 · 나팔 머리 (놋쇠 나팔 입 + 안에 쇠구슬)
    im = M.new(); wood_body(im)
    def sec(a, w):   # 축 위의 점 (a, 15 - a) 에서 축에 수직으로 ±w 칸
        return [(a + t, 15 - a + t) for t in range(-w, w + 1)]
    put(im, sec(10, 0) + sec(11, 0), (150, 108, 40))
    put(im, sec(12, 1), (196, 150, 64))
    put(im, sec(13, 2), (226, 180, 86))
    put(im, [(10, 0), (11, 1), (15, 5)], (255, 226, 132))
    put(im, sec(14, 2), (255, 230, 140))
    put(im, [(14, 1), (15, 2), (13, 0)], (52, 36, 20)); put(im, [(15, 1), (14, 0)], (200, 204, 214)); put(im, [(15, 0)], (90, 64, 30))
    put(im, [(12, 2), (12, 4), (14, 3)], (170, 126, 50))
    return im


def scatter2_b():   # 나 · 쇠 꽃봉오리 (꽃잎 넷이 감싼 끝이 살짝 벌어짐)
    im = M.new(); wood_body(im)
    bud = [(12, 1), (13, 1), (11, 2), (12, 2), (13, 2), (14, 2), (11, 3), (12, 3), (13, 3), (12, 4), (14, 1)]
    put(im, bud, (150, 156, 168))
    put(im, [(12, 1), (11, 2), (11, 3)], (206, 212, 222)); put(im, [(14, 2), (13, 3), (12, 4)], (92, 96, 108))
    put(im, [(12, 2), (13, 3)], (70, 74, 84)); put(im, [(13, 2)], (60, 62, 70))
    put(im, [(14, 0), (15, 1)], (176, 182, 194)); put(im, [(15, 0)], (226, 230, 238))
    return im


def scatter2_c():   # 다 · 벌집 머리 (꿀빛 육각 구멍 — 구멍마다 한 발씩 나가는 느낌)
    im = M.new(); wood_body(im)
    blk = [(13, 0), (14, 0), (15, 0), (12, 1), (13, 1), (14, 1), (15, 1), (11, 2), (12, 2), (13, 2), (14, 2), (15, 2),
           (11, 3), (12, 3), (13, 3), (14, 3), (12, 4), (13, 4)]
    put(im, blk, (232, 172, 44))
    put(im, [(13, 0), (12, 1), (11, 2)], (255, 214, 110)); put(im, [(15, 2), (14, 3), (13, 4)], (176, 118, 22))
    put(im, [(14, 1), (12, 2), (13, 3), (15, 1)], (84, 54, 12)); put(im, [(14, 0), (11, 3)], (120, 80, 16))
    put(im, [(14, 1)], (190, 194, 204))
    put(im, [(11, 4), (10, 5)], (150, 108, 40))
    return im


def scatter2_needles():   # (쓰지 않음) 쇠바늘 다발
    im = M.new(); wood_body(im)
    needles = [((11, 4), (15, 0)), ((11, 3), (14, 0)), ((12, 4), (15, 1)), ((10, 3), (12, 1)), ((12, 5), (14, 3))]
    for a, b in needles:
        M_line = [(a[0] + i, a[1] - i) for i in range(b[0] - a[0] + 1)]
        put(im, M_line, (186, 192, 204))
    put(im, [(15, 0), (14, 0), (15, 1), (12, 1), (14, 3)], (246, 248, 252))
    put(im, [(10, 4), (11, 5), (10, 5)], (200, 50, 44)); put(im, [(11, 4)], (150, 34, 30))
    return im


def card2(c, x, y, w, h, letter, title, desc, tex, flight):
    c.panel(x, y, x + w, y + h, a=236, r=2)
    c.text(x + 8, y + 7, letter, 7.2, GOLD_HI, bold=True)
    c.text(x + 40, y + 7.4, title, 7.0, CREAM, bold=True)
    M.mc_slot(c, x + 8, y + 22, 70); M.paste_px(c, tex, x + 11, y + 25, 64)
    M.mc_slot(c, x + 86, y + 22, 22); M.paste_px(c, tex, x + 88, y + 24, 18)
    c.text(x + 112, y + 26, '가방 크기', 5.6, DIM)
    M.mc_slot(c, x + 86, y + 52, 40); M.paste_px(c, tex, x + 89, y + 55, 34)
    c.text(x + 130, y + 64, '손에 들 때', 5.6, DIM)
    sky(c, x + 8, y + 100, x + w - 8, y + 128)
    flight(c, x + 8, y + 114, w - 16)
    for i, line in enumerate(desc.split('\n')):
        c.text(x + 8, y + 132 + i * 10, line, 5.8, DIM)


def fly_rocket(colors):
    body, head, flame = colors
    def f(c, x, y, w):
        for j in range(26):
            px = x + 10 + j * 2.4
            a = int(40 + j * 6)
            c.rect(px, y - 1.2 - (j % 3) * .3, px + 2.6, y + 1.2 + (j % 3) * .3, fill=(210, 210, 214, a))
        c.rect(x + 72, y - 2.2, x + 80, y + 2.2, fill=flame[1] + (230,)); c.rect(x + 76, y - 1.3, x + 82, y + 1.3, fill=flame[0] + (255,))
        c.rect(x + 82, y - 1.4, x + 140, y + 1.4, fill=body + (255,))
        c.rect(x + 82, y - 3.4, x + 92, y - 1.4, fill=tuple(max(0, v - 14) for v in body) + (255,)); c.rect(x + 82, y + 1.4, x + 92, y + 3.4, fill=tuple(max(0, v - 24) for v in body) + (255,))
        c.rect(x + 140, y - 1.0, x + 150, y + 1.0, fill=head + (255,)); c.rect(x + 150, y - .5, x + 156, y + .5, fill=(255, 255, 255, 255))
        c.text(x + 4, y - 13, '날아갈 때 (점화 뒤)', 5.2, (40, 50, 70), shadow=False)
    return f


def fly_plain(head_col, glow=None, trail=None):
    def f(c, x, y, w):
        if trail:
            for j in range(16):
                c.rect(x + 20 + j * 4, y - .6, x + 23 + j * 4, y + .6, fill=trail + (40 + j * 10,))
        side_arrow(c, x + 84, y, 56, head_col)
        if glow:
            c.rect(x + 84 + 56 + 2, y - 3, x + 84 + 56 + 7, y + 3, fill=glow + (90,))
    return f


def fly_pellets(kind):
    def f(c, x, y, w):
        for j in range(8):
            yy = y + (j - 3.5) * 3.2
            xx = x + 120 + abs(j - 3.5) * 4
            c.rect(xx - 16, yy - .3, xx - 2, yy + .3, fill=(255, 255, 255, 120))
            if kind == 'needle':
                c.rect(xx - 4, yy - .5, xx + 4, yy + .5, fill=(214, 218, 228, 255)); c.rect(xx + 4, yy - .3, xx + 6, yy + .3, fill=(255, 255, 255, 255))
            else:
                c.rect(xx - 1.6, yy - 1.6, xx + 1.6, yy + 1.6, fill=(170, 174, 184, 255)); c.rect(xx - 1.2, yy - 1.2, xx, yy, fill=(236, 238, 244, 255))
        c.text(x + 4, y - 13, '쏜 뒤: 산탄 여덟 발 (' + ('작은 바늘' if kind == 'needle' else '쇠구슬') + ')', 5.2, (40, 50, 70), shadow=False)
    return f


def img_rocket2():
    W, H = 640, 300
    c = sheet(W, H, '⑥ 로켓 추진 화살 — 시안 다를 다듬은 셋 (다-1 · 다-2 · 다-3)',
                 '다의 결 (어두운 쇠 몸 · 긴 바늘 머리 · 쇠 날개 · 꼬리 분사 불) 을 살리고, 몸의 띠 · 날개 테 · 분사 불 색으로 셋을 나눔')
    rows = [('다-1', '흑철 미사일', '총신빛 몸 + 머리 뒤 붉은 경고 띠, 은빛 바늘 머리\n날개 끝에 쇠 테 · 푸른 흰 분사 불', rocket2_1(),
             fly_rocket(((104, 110, 122), (220, 226, 236), ((240, 252, 255), (150, 226, 255))))),
            ('다-2', '청강 창', '푸른 강철 몸 · 길쭉한 창날 머리 + 놋쇠 고리 둘\n푸른 날개 · 주황 불 둘레에 푸른 불', rocket2_2(),
             fly_rocket(((96, 110, 136), (200, 222, 246), ((255, 238, 176), (255, 158, 60))))),
            ('다-3', '흑금 다트', '검은 유광 몸 + 금빛 테 · 은빛 바늘 머리\n검은 날개에 금빛 테 · 하늘빛 분사 불 (값비싼 결)', rocket2_3(),
             fly_rocket(((44, 44, 52), (236, 238, 244), ((224, 255, 255), (110, 232, 255)))))]
    for i, (k, t, d, tex, fl) in enumerate(rows):
        tex.save(os.path.join(TEX, 'rocket2_%d.png' % (i + 1)))
        card2(c, 14 + i * 206, 48, 200, 160, k, t, d, tex, fl)
    c.text(14, 222, '세 시안 모두: 점화하면 꼬리에서 분사 불 + 연기 줄 (빠를수록 길게) · 블록에 꽂힌 뒤 남은 불이 「치익」 하고 꺼짐', 6.2, CREAM)
    c.text(14, 236, '처음 그림 (다) → 다듬은 점: 머리를 더 길고 밝게 (빠른 화살로 보이게), 날개 끝 테로 모양이 또렷, 꼬리 분사구 + 불빛 두 겹', 6.2, CREAM)
    M.mc_slot(c, 14, 252, 40); M.paste_px(c, rocket_c(), 17, 255, 34)
    c.text(60, 266, '← 처음의 다 (견주기)', 6.0, DIM)
    c.im.save(os.path.join(OUT, 'a4_6_rocket2.png'))


def img_reflect():
    W, H = 640, 330
    c = sheet(W, H, '⑦ 튕기는 화살 — 새 이름 후보 · 새 그림 셋',
                 '벽 · 바닥 · 천장에 닿으면 각도가 바뀌어 날아감 (두 번, 튕길 때마다 85%) — 이름은 다른 화살처럼 「○○ 화살」')
    names = [('반사 화살 (추천)', '빛이 거울에 비치듯 꺾여 나감 — 짧고 바로 알아들음 (다른 화살 이름과 결이 같음)'),
             ('도탄 화살', '총알이 벽에 맞고 튀는 「도탄(跳彈)」 — 뜻이 꼭 맞지만 덜 익숙한 낱말'),
             ('메아리 화살', '부딪혀 되돌아오는 메아리 — 이야기 결이 있는 이름'),
             ('물수제비 화살', '물 위를 통통 튀는 돌 — 귀엽고 놀이 같은 이름')]
    c.panel(14, 46, W - 14, 112, a=236, r=2)
    c.text(24, 54, '이름 후보', 7.4, GOLD_HI, bold=True)
    for i, (n, d) in enumerate(names):
        c.text(28 + (i % 2) * 304, 70 + (i // 2) * 18, n, 6.6, CREAM, bold=True)
        c.text(28 + (i % 2) * 304, 79 + (i // 2) * 18, d, 5.4, DIM)
    rows = [('가', '프리즘 머리', '빛을 꺾는 결정 머리 (하늘빛 · 보랏빛 면)\n깃에 보랏빛 줄 — 「반사」 와 잘 맞음', reflect_a(), fly_plain((186, 160, 255), glow=(200, 180, 255), trail=(200, 190, 255))),
            ('나', '넓적 쇠 머리', '망치처럼 넓적하고 단단한 쇠 머리 (안 꽂히고 튐)\n노랑 · 검정 지그재그 깃', reflect_b(), fly_plain((226, 232, 242), trail=(244, 204, 46))),
            ('다', '용수철 머리', '둥근 쇠 머리 뒤에 구리 용수철\n튀어 오르는 느낌', reflect_c(), fly_plain((196, 202, 214), trail=(236, 156, 84)))]
    for i, (k, t, d, tex, fl) in enumerate(rows):
        tex.save(os.path.join(TEX, 'reflect_%s.png' % 'abc'[i]))
        card2(c, 14 + i * 206, 120, 200, 160, '시안 ' + k, t, d, tex, fl)
    c.text(14, 292, '튕길 때: 맑은 「띵」 + 불똥, 튕긴 자리에 짧은 빛 줄 (어디서 꺾였는지 보이게) · 날아가는 동안 옅은 꼬리', 6.2, CREAM)
    c.text(14, 306, '앞의 시안 (푸른 빛 고리 · 고무 공 · 각진 거울) 과 겹치지 않게 새로 그림', 5.8, DIM)
    c.im.save(os.path.join(OUT, 'a4_7_reflect.png'))


def img_scatter2():
    W, H = 640, 290
    c = sheet(W, H, '⑧ 산탄 화살 — 새 그림 셋',
                 '고르신 「강하게」: 쏘자마자 여덟 발이 12° 로 퍼짐 · 한 발 30% (가까우면 240%) · 센 밀침 + 느림 II 1초 · 18칸까지')
    rows = [('가', '나팔 머리', '놋쇠 나팔처럼 벌어진 입 (옛 나팔총)\n안에 쇠구슬이 보임 — 날아갈 때 쇠구슬', scatter2_a(), fly_pellets('ball')),
            ('나', '쇠 꽃봉오리', '쇠 꽃잎 넷이 감싼 봉오리, 끝이 살짝 벌어짐\n쏘면 꽃잎이 열리며 쇠구슬이 퍼지는 느낌', scatter2_b(), fly_pellets('ball')),
            ('다', '벌집 머리', '꿀빛 육각 구멍이 난 머리 (구멍마다 한 발씩)\n날아갈 때 쇠구슬 — 맞은 자리에 꿀빛 불똥', scatter2_c(), fly_pellets('ball'))]
    for i, (k, t, d, tex, fl) in enumerate(rows):
        tex.save(os.path.join(TEX, 'scatter2_%s.png' % 'abc'[i]))
        card2(c, 14 + i * 206, 48, 200, 160, '시안 ' + k, t, d, tex, fl)
    c.text(14, 222, '쏠 때 「퍽」 하는 묵직한 소리 + 활 앞에 작은 연기 · 맞으면 쇳소리 「틱틱틱」 (여러 발이 한꺼번에)', 6.2, CREAM)
    c.text(14, 236, '앞의 시안 (쇠구슬 묶음 · 탄피 통 · 부챗살) 과 겹치지 않게 새로 그림', 5.8, DIM)
    c.im.save(os.path.join(OUT, 'a4_8_scatter2.png'))


# ================================================================== 셋째 판 (12-09 16:58 답: 로켓 = 다-1 + 다-2 불꽃 · 도탄 화살 새 그림 · 산탄 꽃봉오리 다시)

def st(s_, t_):
    """화살 축 자리 (s = x - y: 머리 쪽으로 늚, t = x + y - 15: 0 이 축, 음수가 왼쪽 위) → 칸 (x, y)."""
    return ((s_ + t_ + 15) // 2, (t_ - s_ + 15) // 2)


def rocket_final():   # 다-1 몸 + 다-2 불꽃 (주황 불 둘레에 푸른 불)
    im = rocket2_1()
    flame2(im, (255, 238, 176), (255, 158, 60), (110, 160, 255, 170))
    return im


def bud_cells():
    """축을 사이에 두고 좌우가 똑같은 꽃봉오리 (s 5 ~ 13). 짝 · 홀 칸 규칙: s 가 홀수면 t 는 짝수."""
    W = {5: 0, 6: 1, 7: 2, 8: 3, 9: 2, 10: 3, 11: 2, 12: 1, 13: 2}
    cells = {}
    for s_, w in W.items():
        for t_ in range(-w, w + 1):
            if (s_ + t_) % 2 == 1:
                cells[(s_, t_)] = True
    return cells


def scatter_bud():   # 나 · 쇠 꽃봉오리 (다시 그림: 축 대칭, 꽃잎 셋이 보이고 끝이 살짝 벌어져 쇠구슬 하나)
    im = M.new()
    put(im, [p for p in M.SHAFT_L if p[0] <= 9], M.WOOD_L); put(im, [p for p in M.SHAFT_D if p[0] <= 9], M.WOOD_D)
    put(im, M.NOCKS, M.NOCK); put(im, M.VANE_U, WHITE_F[0]); put(im, M.VANE_D, WHITE_F[1])
    shade = {-3: (222, 228, 238), -2: (200, 206, 218), -1: (170, 176, 190), 0: (146, 152, 166), 1: (120, 126, 140), 2: (96, 100, 114), 3: (76, 80, 92)}
    for (s_, t_) in bud_cells():
        put(im, [st(s_, t_)], shade[t_])
    seam = [(7, -2), (8, -1), (10, -1), (12, -1), (7, 2), (8, 1), (10, 1), (12, 1)]
    put(im, [st(a, b) for a, b in seam if (a, b) in bud_cells()], (64, 66, 76))
    put(im, [st(13, -2)], (236, 240, 248)); put(im, [st(13, 2)], (110, 114, 128))     # 벌어진 꽃잎 끝
    put(im, [st(13, 0)], (40, 42, 50)); put(im, [st(14, -1)], (214, 218, 228)); put(im, [st(14, 1)], (150, 154, 166))   # 틈 + 쇠구슬
    put(im, [st(5, 0)], (96, 100, 112))   # 꽃받침 (화살대와 잇는 곳)
    return im


def dotan_a():   # 가 · 탄두 머리 (구리 탄두 + 놋쇠 띠, 짙은 쇠빛 깃)
    im = M.new()
    put(im, [p for p in M.SHAFT_L if p[0] <= 9], M.WOOD_L); put(im, [p for p in M.SHAFT_D if p[0] <= 9], M.WOOD_D)
    put(im, M.NOCKS, M.NOCK); put(im, M.VANE_U, (112, 118, 130)); put(im, M.VANE_D, (70, 74, 84))
    W = {6: 1, 7: 2, 8: 1, 9: 2, 10: 1, 11: 2, 12: 1, 13: 0}
    cop = {-2: (240, 170, 110), -1: (214, 134, 74), 0: (186, 108, 56), 1: (150, 84, 42), 2: (112, 60, 30)}
    for s_, w in W.items():
        for t_ in range(-w, w + 1):
            if (s_ + t_) % 2 == 1:
                put(im, [st(s_, t_)], cop[t_])
    put(im, [st(12, -1), st(11, -2)], (255, 214, 170))           # 빛 받는 줄
    put(im, [st(6, -1), st(6, 1), st(7, 0)], (226, 186, 92))     # 놋쇠 띠
    put(im, [st(13, 0)], (255, 226, 196))
    return im


def dotan_b():   # 나 · 불똥 촉 (단단한 검은 쇠 촉 + 튀는 불똥, 그을린 띠)
    im = M.new(); M.body(im, [(244, 244, 240), (196, 196, 196)])
    put(im, [(1, 12), (3, 14)], (255, 150, 60))
    M.head(im, [(150, 156, 170), (92, 96, 108), (52, 54, 62)])
    put(im, [(14, 1)], (255, 250, 230)); put(im, [(13, 1)], (255, 200, 110))
    put(im, [(10, 0), (15, 4), (12, 0), (15, 2)], (255, 190, 80)); put(im, [(9, 1), (15, 6)], (255, 140, 40, 200))
    put(im, [(10, 5), (9, 6)], (70, 50, 36)); put(im, [(10, 6)], (50, 36, 26))
    return im


def dotan_c():   # 다 · 지그재그 화살대 (쇠 머리 + 튕기는 길을 그린 하늘빛 지그재그)
    im = M.new()
    put(im, M.SHAFT_L, M.WOOD_L); put(im, M.SHAFT_D, M.WOOD_D); put(im, M.NOCKS, M.NOCK)
    put(im, M.VANE_U, (150, 232, 240)); put(im, M.VANE_D, (90, 190, 206))
    M.head(im, [(232, 236, 242), (170, 176, 188), (100, 106, 120)])
    zig = [st(9, -1), st(8, 0) if False else st(7, 0), st(6, 1), st(5, 0), st(4, -1), st(3, 0), st(2, 1), st(1, 0)]
    put(im, zig, (110, 236, 246)); put(im, [st(9, -1), st(4, -1)], (220, 255, 255))
    return im


def fly_trail(head_col, trail, sparks=False):
    def f(c, x, y, w):
        for j in range(16):
            c.rect(x + 20 + j * 4, y - .6, x + 23 + j * 4, y + .6, fill=trail + (40 + j * 10,))
        side_arrow(c, x + 84, y, 56, head_col)
        if sparks:
            for dx, dy in ((150, -6), (156, 4), (146, 7), (160, -2)):
                c.rect(x + dx, y + dy, x + dx + 1.6, y + dy + 1.6, fill=(255, 200, 90, 230))
    return f


def img_round3():
    W, H = 640, 470
    c = sheet(W, H, '⑨ 셋째 판 — 로켓 (다-1 + 다-2 불꽃) · 산탄 꽃봉오리 (다시 그림) · 도탄 화살 새 그림 셋',
                 '로켓 · 산탄은 말씀하신 대로 고친 것 (확인용), 도탄 화살은 이름 「도탄(跳彈) — 벽에 맞고 튀는 총알」 에 맞춰 새로 그림')
    tex_r = rocket_final(); tex_r.save(os.path.join(TEX, 'rocket_final.png'))
    tex_b = scatter_bud(); tex_b.save(os.path.join(TEX, 'scatter_bud.png'))
    card2(c, 14, 48, 300, 160, '로켓', '다-1 몸 + 다-2 불꽃',
          '총신빛 몸 · 붉은 경고 띠 · 은빛 바늘 머리 (다-1)\n분사 불 = 주황 불 둘레에 푸른 불 (다-2)', tex_r,
          fly_rocket(((104, 110, 122), (220, 226, 236), ((255, 238, 176), (255, 158, 60)))))
    card2(c, 326, 48, 300, 160, '산탄', '쇠 꽃봉오리 (다시 그림)',
          '화살대를 축으로 좌우가 똑같은 봉오리 · 꽃잎 셋이 보임\n끝이 살짝 벌어져 쇠구슬 하나가 보임', tex_b, fly_pellets('ball'))
    rows = [('가', '탄두 머리 (추천)', '구리 탄두 + 놋쇠 띠 · 짙은 쇠빛 깃\n「도탄」 = 총알이 튀는 것 — 이름과 바로 이어짐', dotan_a(), fly_trail((214, 134, 74), (240, 190, 140), True)),
            ('나', '불똥 촉', '단단한 검은 쇠 촉에서 불똥이 튐\n그을린 띠 · 깃 끝이 주황', dotan_b(), fly_trail((150, 156, 170), (255, 170, 80), True)),
            ('다', '지그재그 화살대', '쇠 머리 + 화살대에 튕기는 길을 그린\n하늘빛 지그재그 · 하늘빛 깃', dotan_c(), fly_trail((232, 236, 242), (120, 236, 246)))]
    for i, (k, t, d, tex, fl) in enumerate(rows):
        tex.save(os.path.join(TEX, 'dotan_%s.png' % 'abc'[i]))
        card2(c, 14 + i * 206, 226, 200, 160, '도탄 ' + k, t, d, tex, fl)
    c.text(14, 400, '도탄 화살이 튕길 때: 「땅!」 하는 쇳소리 + 불똥, 튕긴 자리에 짧은 빛 줄 · 두 번 튕긴 뒤에는 보통 화살처럼 꽂힘', 6.2, CREAM)
    M.mc_slot(c, 14, 414, 40); M.paste_px(c, scatter2_b(), 17, 417, 34)
    c.text(60, 428, '← 앞의 꽃봉오리 (일그러졌던 것) — 새 그림은 위 「산탄」', 6.0, DIM)
    c.im.save(os.path.join(OUT, 'a4_9_round3.png'))


def main():
    os.makedirs(TEX, exist_ok=True)
    img_rocket(); img_mine(); img_bounce(); img_scatter(); img_display()
    img_rocket2(); img_reflect(); img_scatter2(); img_round3()
    print('ok', OUT)


if __name__ == '__main__':
    main()
