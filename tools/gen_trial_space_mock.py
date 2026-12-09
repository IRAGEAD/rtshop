#!/usr/bin/env python3
"""12-09 17:04 「검사를 제외한 시련 넷도 직업과 잘 어울리는 테마의 시련 공간을 만들어줘」 — 직업마다 시안 셋 (위에서 본 블록 지도 + 옆에서 본 모습).

싸우는 마당 (반지름 12 · 둥근 바닥 · 가디언의 반지름 9 고리 · 헌터가 도는 반지름 10) 은 그대로 — 꾸밈은 마당 밖 (반지름 12.5 ~ 16) · 바닥 무늬 · 하늘 (빛 · 알갱이) 만.
마당 안에 기둥 · 나무 같은 가림막을 두지 않음 (늘 지킬 규칙: 시련의 어려움이 바뀌지 않게).
python3 tools/gen_trial_space_mock.py → docs/design/t5/t5_1_fighter.png · t5_2_guardian.png · t5_3_hunter.png · t5_4_sorcerer.png
"""
import math
import os
import random
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from gen_party_mock import C, S, sheet, GOLD_HI, CREAM, DIM  # noqa: E402

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OUT = os.path.join(ROOT, 'docs/design/t5')
R = 16          # 지도에 그리는 반지름 (블록)
A = 12          # 싸우는 마당

B = dict(
    smooth=(160, 160, 160), bricks=(122, 121, 122), andesite=(132, 134, 133), deepslate=(58, 58, 62), blackstone=(42, 36, 41),
    bbricks=(54, 46, 54), basalt=(78, 76, 84), shroom=(240, 146, 70), lava=(214, 98, 20), anvil=(70, 70, 74), furnace=(96, 96, 100),
    iron=(218, 218, 218), chain=(60, 64, 76), sand=(219, 207, 163), sandstone=(212, 198, 150), cutsand=(196, 180, 128), redterra=(150, 64, 48),
    stand1=(200, 186, 140), stand2=(170, 156, 112), stand3=(142, 128, 90), banner=(170, 40, 36), gate=(84, 66, 46), bars=(110, 110, 110),
    stone=(125, 125, 125), cobble=(118, 118, 118), mossy=(104, 120, 86), snow=(240, 244, 250), rock=(98, 98, 102), grass=(95, 159, 53),
    path=(148, 121, 65), coarse=(119, 85, 59), podzol=(91, 63, 24), log=(102, 80, 48), leaves=(58, 112, 42), spruce=(38, 78, 50),
    fern=(80, 130, 60), flower_r=(200, 50, 50), flower_y=(236, 210, 60), menhir=(140, 140, 146), oak=(162, 130, 78), spruce_p=(114, 84, 48),
    hay=(186, 152, 40), target=(226, 226, 220), target_r=(200, 60, 50), fence=(130, 100, 60), tent=(220, 214, 196),
    pdeep=(46, 46, 52), constel=(200, 230, 255), glass_b=(110, 150, 220), copper=(84, 160, 130), amethyst=(140, 100, 200),
    dark_oak=(70, 46, 24), carpet=(150, 34, 32), shelf=(110, 86, 52), shelf_b=(60, 90, 150), ench=(120, 40, 40), candle=(250, 230, 160),
    endst=(219, 222, 158), purpur=(169, 125, 169), void=(8, 8, 18), star=(240, 240, 255), sealamp=(178, 214, 206), glow=(250, 214, 96),
    planks=(150, 116, 66), water=(58, 104, 210), cloud=(228, 236, 246), blue_ban=(40, 70, 150),
)


def ang(dx, dz):
    return math.degrees(math.atan2(dz, dx)) % 360


def near_ang(dx, dz, targets, tol=7.0):
    a = ang(dx, dz)
    return any(min(abs(a - t), 360 - abs(a - t)) < tol for t in targets)


# ------------------------------------------------------------------ 테마 (블록 지도 함수: dx, dz, r → 색 또는 None)

def fighter_forge(dx, dz, r):
    if r <= A + 0.5:
        if r < 2.5:
            return B['iron'] if (dx + dz) % 2 == 0 else B['anvil']
        a = ang(dx, dz)
        if (min(a % 45, 45 - a % 45) < 2.2 and r > 3.5) or 6.6 < r < 7.4:
            return B['shroom']
        return B['bbricks'] if (dx // 2 + dz // 2) % 2 == 0 else B['blackstone']
    if r <= A + 1.5:
        return B['basalt']
    if near_ang(dx, dz, [20, 80, 140, 200, 260, 320], 6) and r < A + 3.5:
        return B['furnace']
    if near_ang(dx, dz, [50, 170, 290], 5) and r < A + 3.5:
        return B['anvil']
    if r > A + 3 and r < R:
        return B['lava'] if (dx * 7 + dz * 3) % 5 else B['basalt']
    return None


def fighter_colosseum(dx, dz, r):
    if r <= A + 0.5:
        if r < 2.2:
            return B['redterra']
        if 5.5 < r < 6.3 or 9.5 < r < 10.3:
            return B['cutsand']
        return B['sand'] if (dx * 3 + dz * 5) % 7 else B['sandstone']
    if near_ang(dx, dz, [270], 6) and r < R:
        return B['gate'] if r < A + 2 else B['bars']
    if r <= A + 1.5:
        return B['bricks']
    step = int(r - A - 1.5)
    if r < R:
        if near_ang(dx, dz, [0, 45, 90, 135, 180, 225, 315], 3) and step == 0:
            return B['banner']
        return [B['stand1'], B['stand2'], B['stand3'], B['stand3']][min(step, 3)]
    return None


def fighter_peak(dx, dz, r):
    rnd = random.Random(dx * 1000 + dz)
    if r <= A + 0.5:
        v = rnd.random()
        if v < 0.15:
            return B['mossy']
        if v < 0.3:
            return B['cobble']
        return B['andesite'] if (dx + dz) % 3 else B['stone']
    if r < A + 1.5 + rnd.random() * 2.5:
        return B['rock']
    if r < R:
        return B['snow'] if rnd.random() < 0.7 else B['rock']
    return None


def guardian_gate(dx, dz, r):
    if r <= A + 0.5:
        if 8.5 <= r < 9.5:
            return B['glow']
        if abs(dx) <= 1 or abs(dz) <= 1:
            return B['cobble']
        return B['bricks'] if (dx + dz) % 2 else B['stone']
    if near_ang(dx, dz, [270], 7) and r < R:
        return B['bars'] if r < A + 2.5 else B['gate']
    if r <= A + 3.5:
        if near_ang(dx, dz, [45, 135, 225, 315], 9):
            return B['bricks']
        merlon = int(ang(dx, dz) / 6) % 2 == 0
        return B['stone'] if merlon and r > A + 2.5 else B['bricks']
    if near_ang(dx, dz, [0, 90, 180], 4) and r < A + 4.5:
        return B['blue_ban']
    return None


def guardian_tower(dx, dz, r):
    if r <= A + 0.5:
        if 8.5 <= r < 9.5:
            return B['sealamp']
        a = ang(dx, dz)
        if r < 7 and min((a % 45), 45 - (a % 45)) < (7 - r) * 1.3:
            return B['iron'] if int(a // 45) % 2 == 0 else B['deepslate']
        return B['andesite'] if (dx + dz) % 2 else B['smooth']
    if r <= A + 1.8:
        merlon = int(ang(dx, dz) / 5) % 2 == 0
        return B['bricks'] if merlon else B['stone']
    if r < R:
        return B['cloud'] if (dx * 5 + dz * 3) % 4 else (210, 222, 240)
    return None


def guardian_moat(dx, dz, r):
    if r <= A + 0.5:
        if 8.5 <= r < 9.5:
            return B['glow'] if int(ang(dx, dz) / 10) % 3 == 0 else B['chain']
        ring = int(r) % 3
        return [B['planks'], B['spruce_p'], B['oak']][ring]
    if near_ang(dx, dz, [270], 6) and r < R:
        return B['spruce_p']
    if r <= A + 1.5:
        return B['stone'] if int(ang(dx, dz) / 15) % 2 == 0 else B['cobble']
    if r < R:
        return B['water']
    return None


def hunter_clearing(dx, dz, r):
    rnd = random.Random(dx * 977 + dz * 13)
    if r <= A + 0.5:
        if 9.5 <= r < 10.6:
            return B['path']
        v = rnd.random()
        if v < 0.08:
            return B['podzol']
        if v < 0.14:
            return B['coarse']
        return B['grass']
    if r < A + 2:
        return B['fern'] if rnd.random() < 0.5 else B['grass']
    if r < R:
        trunk = rnd.random() < 0.12
        return B['log'] if trunk else (B['leaves'] if rnd.random() < 0.6 else B['spruce'])
    return None


def hunter_hill(dx, dz, r):
    rnd = random.Random(dx * 31 + dz * 977)
    if r <= A + 0.5:
        if 9.5 <= r < 10.6:
            return B['coarse']
        v = rnd.random()
        if v < 0.04:
            return B['flower_r']
        if v < 0.08:
            return B['flower_y']
        return B['grass']
    if near_ang(dx, dz, [10, 70, 130, 190, 250, 310], 5) and r < A + 3:
        return B['menhir']
    if r < R:
        shade = int(30 * (r - A) / (R - A))
        return (95 - shade // 2, 159 - shade, 53)
    return None


def hunter_range(dx, dz, r):
    if r <= A + 0.5:
        if 9.5 <= r < 10.6:
            return B['spruce_p']
        return B['oak'] if (dx // 3 + dz) % 2 else (150, 120, 70)
    if near_ang(dx, dz, [0, 45, 90, 135, 180, 225, 315], 3) and r < A + 2.5:
        return B['target'] if int(r) % 2 else B['target_r']
    if near_ang(dx, dz, [22, 112, 202, 292], 6) and r < A + 3:
        return B['hay']
    if r < A + 1.5:
        return B['fence']
    if r < R:
        return B['grass']
    return None


def sorc_observatory(dx, dz, r):
    stars = {(3, -5), (6, -2), (8, 3), (2, 6), (-4, 5), (-7, 1), (-5, -6), (0, -9), (9, -6), (-9, -4)}
    lines = set()
    pts = [(3, -5), (6, -2), (8, 3), (2, 6), (-4, 5), (-7, 1), (-5, -6), (3, -5)]
    for (x1, z1), (x2, z2) in zip(pts, pts[1:]):
        for i in range(21):
            t = i / 20
            lines.add((round(x1 + (x2 - x1) * t), round(z1 + (z2 - z1) * t)))
    if r <= A + 0.5:
        if (dx, dz) in stars:
            return B['constel']
        if (dx, dz) in lines:
            return B['glass_b']
        return B['pdeep'] if (dx + dz) % 2 else B['deepslate']
    if near_ang(dx, dz, [30, 90, 150, 210, 330], 5) and r < A + 2.5:
        return B['copper'] if r < A + 1.7 else B['amethyst']
    if near_ang(dx, dz, [270], 5) and r < A + 2:
        return B['gate']
    if r < A + 1.5:
        return B['deepslate']
    if r < R:
        return B['star'] if random.Random(dx * 7 + dz * 101).random() < 0.06 else B['void']
    return None


def sorc_library(dx, dz, r):
    if r <= A + 0.5:
        if 5.6 < r < 6.6:
            return B['carpet']
        if r < 1.5:
            return B['ench']
        return B['dark_oak'] if (dx // 2 + dz) % 2 else (82, 54, 28)
    if near_ang(dx, dz, [270], 6) and r < A + 3:
        return B['gate']
    if near_ang(dx, dz, [45, 135, 225, 315], 5) and r < A + 2:
        return B['ench']
    if r < A + 3.5:
        return B['shelf'] if int(ang(dx, dz) / 4) % 3 else B['shelf_b']
    return None


def sorc_island(dx, dz, r):
    rnd = random.Random(dx * 313 + dz * 7)
    if r <= A + 0.5:
        if (abs(dx) == abs(dz) and r < 8) or 7.6 < r < 8.4:
            return B['purpur']
        return B['endst']
    edge = A + 1 + 2.2 * math.sin(math.radians(ang(dx, dz)) * 5) + rnd.random()
    if r < edge:
        if near_ang(dx, dz, [15, 85, 165, 235, 300], 6):
            return B['amethyst']
        return B['endst']
    if r < R:
        return B['star'] if rnd.random() < 0.05 else B['void']
    return None


# ------------------------------------------------------------------ 옆에서 본 모습 (간단한 실루엣)

def strip(c, x, y, w, h, sky, ground, items):
    for i in range(int(h)):
        t = i / max(1, h - 1)
        col = tuple(int(sky[0][k] + (sky[1][k] - sky[0][k]) * t) for k in range(3))
        c.rect(x, y + i, x + w, y + i + 1.05, fill=col + (255,))
    c.rect(x, y + h - 12, x + w, y + h, fill=ground + (255,))
    for it in items:
        kind = it[0]
        if kind == 'box':
            _, x0, x1, top, col = it
            c.rect(x + x0 * w, y + h - 12 - top, x + x1 * w, y + h - 12, fill=col + (255,))
        elif kind == 'tree':
            _, xc, ht = it
            px = x + xc * w
            c.rect(px - 1.5, y + h - 12 - ht, px + 1.5, y + h - 12, fill=B['log'] + (255,))
            c.rect(px - 7, y + h - 12 - ht - 10, px + 7, y + h - 12 - ht + 6, fill=B['leaves'] + (255,))
        elif kind == 'dot':
            _, xc, yc, col = it
            c.rect(x + xc * w - .8, y + yc * h - .8, x + xc * w + .8, y + yc * h + .8, fill=col + (255,))
        elif kind == 'glow':
            _, x0, x1, col = it
            c.rect(x + x0 * w, y + h - 13.2, x + x1 * w, y + h - 12, fill=col + (255,))


def merlons(x0, x1, top, col, n=10):
    out = [('box', x0, x1, top, col)]
    step = (x1 - x0) / n
    for i in range(n):
        if i % 2 == 0:
            out.append(('box', x0 + i * step, x0 + (i + 1) * step, top + 4, col))
    return out


THEMES = {
    'fighter': ('① 파이터 시련 「분노의 거인」 — 공간 시안 셋', '거인 (철 골렘 모습) 과 맞붙어 싸움 · 싸우는 마당 (반지름 12) 은 그대로', [
        ('가', '거인의 대장간 (추천)', fighter_forge, '검은 돌 바닥에 빛살처럼 뻗은 주황빛 이음매 (빛나는 버섯불)\n둘레에 용광로 · 모루 · 매달린 사슬, 밖은 용암 웅덩이\n— 쇠로 된 거인과 어울리는 뜨거운 곳',
         ((30, 18, 16), (90, 40, 24)), B['blackstone'],
         [('box', 0.02, 0.12, 14, B['furnace']), ('box', 0.2, 0.26, 6, B['anvil']), ('box', 0.74, 0.8, 6, B['anvil']), ('box', 0.88, 0.98, 14, B['furnace']),
          ('glow', 0.3, 0.7, B['shroom']), ('dot', 0.15, 0.2, (255, 160, 60)), ('dot', 0.6, 0.15, (255, 140, 40)), ('dot', 0.85, 0.25, (255, 170, 80))]),
        ('나', '모래 투기장', fighter_colosseum, '모래 바닥 · 가운데 붉은 표식, 둘레는 층층이 오르는 관중석\n붉은 깃발 여덟 · 북쪽에 쇠창살 문\n— 맞붙어 싸우는 검투 느낌',
         ((120, 170, 230), (200, 220, 245)), B['sand'],
         [('box', 0.0, 0.14, 22, B['stand3']), ('box', 0.0, 0.1, 30, B['stand2']), ('box', 0.86, 1.0, 22, B['stand3']), ('box', 0.9, 1.0, 30, B['stand2']),
          ('box', 0.15, 0.17, 18, B['banner']), ('box', 0.83, 0.85, 18, B['banner'])]),
        ('다', '산꼭대기 결투장', fighter_peak, '바람 부는 산꼭대기의 돌 마당 (이끼 · 조약돌)\n둘레에 바위 · 눈, 밖은 구름 바다\n— 거인과 하늘 아래 맞섬',
         ((150, 190, 235), (235, 242, 250)), B['andesite'],
         [('box', 0.0, 0.12, 12, B['rock']), ('box', 0.05, 0.09, 18, B['snow']), ('box', 0.85, 1.0, 16, B['rock']), ('box', 0.9, 0.95, 22, B['snow'])]),
    ]),
    'guardian': ('② 가디언 시련 「철의 파수꾼」 — 공간 시안 셋', '돌진을 막고 빛나는 고리 (반지름 9) 밖으로 밀려나지 않기 · 고리는 어느 시안이든 또렷하게', [
        ('가', '성문 앞 마당 (추천)', guardian_gate, '돌벽돌 마당 · 십자 길, 고리는 금빛 등불 줄\n둘레는 성가퀴가 있는 성벽 · 네 모퉁이 탑 · 푸른 방패 깃발\n북쪽에 내린 쇠창살 성문 — 「지키는 자」 그대로',
         ((110, 150, 210), (190, 210, 235)), B['bricks'],
         merlons(0.0, 0.18, 26, B['bricks'], 6) + merlons(0.82, 1.0, 26, B['bricks'], 6) + [('glow', 0.25, 0.75, B['glow']), ('box', 0.2, 0.22, 20, B['blue_ban'])]),
        ('나', '성벽 위 망루', guardian_tower, '둥근 탑 꼭대기 · 가운데 나침 무늬, 고리는 바다 랜턴\n둘레는 낮은 성가퀴, 그 밖은 구름 아래로 아찔하게\n— 밀려나면 떨어질 듯한 긴장 (실제로는 보이지 않는 벽)',
         ((90, 140, 220), (220, 232, 248)), B['andesite'],
         merlons(0.0, 0.12, 8, B['bricks'], 4) + merlons(0.88, 1.0, 8, B['bricks'], 4) + [('glow', 0.25, 0.75, B['sealamp'])]),
        ('다', '해자 위 원판', guardian_moat, '나무 원판 (나이테 무늬) · 고리는 사슬과 등불\n둘레는 돌 기둥, 그 밖은 물 (해자) · 북쪽 도개교\n— 물가를 지키는 문지기',
         ((120, 160, 215), (200, 220, 240)), B['planks'],
         [('box', 0.0, 0.1, 4, B['water']), ('box', 0.9, 1.0, 4, B['water']), ('box', 0.12, 0.14, 12, B['stone']), ('box', 0.86, 0.88, 12, B['stone']), ('glow', 0.25, 0.75, B['glow'])]),
    ]),
    'hunter': ('③ 헌터 시련 「바람의 사냥꾼」 — 공간 시안 셋', '사냥꾼이 반지름 10 을 돌며 막다가 멈춰 활을 당김 · 마당 안은 트여 있게 (나무 · 풀숲은 마당 밖)', [
        ('가', '숲속 빈터 (추천)', hunter_clearing, '풀밭 · 사냥꾼이 도는 반지름 10 에 흙길\n둘레는 키 큰 참나무 · 가문비 숲, 고사리 · 버섯\n반딧불이 알갱이 — 사냥꾼의 숲',
         ((60, 110, 70), (150, 190, 150)), B['grass'],
         [('tree', 0.05, 26), ('tree', 0.14, 32), ('tree', 0.86, 30), ('tree', 0.95, 24), ('glow', 0.25, 0.75, B['path']),
          ('dot', 0.3, 0.4, (230, 255, 140)), ('dot', 0.55, 0.3, (230, 255, 140)), ('dot', 0.7, 0.45, (230, 255, 140))]),
        ('나', '바람 부는 언덕', hunter_hill, '꽃이 핀 풀밭 · 도는 길은 거친 흙\n둘레에 선돌 여섯, 그 밖은 내리막 초원\n바람 알갱이가 흐름 — 「바람의」 사냥꾼',
         ((240, 170, 120), (250, 220, 170)), B['grass'],
         [('box', 0.06, 0.09, 20, B['menhir']), ('box', 0.2, 0.23, 14, B['menhir']), ('box', 0.78, 0.81, 16, B['menhir']), ('box', 0.92, 0.95, 22, B['menhir']),
          ('glow', 0.25, 0.75, B['coarse'])]),
        ('다', '사냥꾼의 과녁장', hunter_range, '나무 마루 · 도는 길은 가문비 판자\n둘레에 과녁 일곱 · 건초 더미 · 울타리\n— 활 솜씨를 겨루는 곳',
         ((120, 170, 230), (200, 220, 245)), B['oak'],
         [('box', 0.04, 0.08, 12, B['target']), ('box', 0.05, 0.07, 10, B['target_r']), ('box', 0.92, 0.96, 12, B['target']), ('box', 0.93, 0.95, 10, B['target_r']),
          ('box', 0.18, 0.24, 6, B['hay']), ('box', 0.76, 0.82, 6, B['hay'])]),
    ]),
    'sorcerer': ('④ 소서러 시련 「별의 현자」 — 공간 시안 셋', '별빛 구슬 · 별빛 정령과 싸우는 시련 · 마당은 트이게, 별 느낌은 바닥 무늬 · 둘레 · 하늘 알갱이로', [
        ('가', '별 관측탑 (추천)', sorc_observatory, '짙은 돌 바닥에 빛나는 별자리 무늬 (별 = 빛 블록)\n둘레에 구리 기둥과 자수정 · 큰 망원경\n하늘에 별 알갱이 — 별을 읽는 현자의 탑',
         ((10, 12, 30), (40, 40, 80)), B['deepslate'],
         [('box', 0.05, 0.08, 22, B['copper']), ('box', 0.04, 0.09, 26, B['amethyst']), ('box', 0.92, 0.95, 22, B['copper']), ('box', 0.91, 0.96, 26, B['amethyst']),
          ('box', 0.8, 0.86, 14, (190, 120, 80)), ('dot', 0.2, 0.2, B['star']), ('dot', 0.4, 0.12, B['star']), ('dot', 0.62, 0.25, B['star']), ('dot', 0.75, 0.1, B['star']),
          ('glow', 0.3, 0.7, B['constel'])]),
        ('나', '마법 도서관', sorc_library, '짙은 참나무 마루 · 붉은 융단 고리 · 가운데 마법부여대\n둘레는 3단 책장 · 네 귀퉁이 마법부여대 · 떠 있는 촛불\n— 별의 책을 지키는 현자',
         ((40, 26, 20), (80, 56, 36)), B['dark_oak'],
         [('box', 0.0, 0.16, 30, B['shelf']), ('box', 0.84, 1.0, 30, B['shelf']), ('dot', 0.3, 0.3, B['candle']), ('dot', 0.5, 0.2, B['candle']), ('dot', 0.7, 0.32, B['candle']),
          ('glow', 0.3, 0.7, B['carpet'])]),
        ('다', '별자리 섬', sorc_island, '허공에 뜬 엔드 돌 섬 · 보랏빛 무늬\n가장자리에 자수정 수정 기둥 다섯, 밖은 별이 뜬 허공\n— 별 사이에 떠 있는 현자의 섬',
         ((6, 6, 16), (24, 20, 50)), B['endst'],
         [('box', 0.03, 0.07, 18, B['amethyst']), ('box', 0.93, 0.97, 22, B['amethyst']), ('dot', 0.25, 0.3, B['star']), ('dot', 0.5, 0.15, B['star']),
          ('dot', 0.8, 0.28, B['star']), ('glow', 0.3, 0.7, B['purpur'])]),
    ]),
}


def draw_map(c, x, y, size, fn, ring=None, track=None):
    cell = size / (2 * R + 1)
    c.rect(x, y, x + size, y + size, fill=(20, 18, 16, 255))
    for dx in range(-R, R + 1):
        for dz in range(-R, R + 1):
            r = math.sqrt(dx * dx + dz * dz)
            if r > R:
                continue
            col = fn(dx, dz, r)
            if col is None:
                continue
            px, pz = x + (dx + R) * cell, y + (dz + R) * cell
            c.rect(px, pz, px + cell + .05, pz + cell + .05, fill=tuple(col) + (255,))
    cx, cz = x + (R + .5) * cell, y + (R + .5) * cell
    c.d.ellipse([S(cx - (A + .5) * cell), S(cz - (A + .5) * cell), S(cx + (A + .5) * cell), S(cz + (A + .5) * cell)], outline=(255, 255, 255, 110), width=S(.5))
    c.rect(cx - 1.2, y + (R - A + .5) * cell - 1.2, cx + 1.2, y + (R - A + .5) * cell + 1.2, fill=(255, 255, 255, 230))
    c.text(cx + 3, y + (R - A + .5) * cell - 4, '문', 5.0, (255, 255, 255))
    c.rect(cx - 1.2, cz + 8 * cell - 1.2, cx + 1.2, cz + 8 * cell + 1.2, fill=(120, 230, 255, 255))
    c.text(cx + 3, cz + 8 * cell - 3, '나', 5.0, (120, 230, 255))


def page(key, idx):
    title, sub, rows = THEMES[key]
    W, H = 640, 380
    c = sheet(W, H, title, sub)
    for i, (k, name, fn, desc, sky, ground, items) in enumerate(rows):
        x = 14 + i * 206
        c.panel(x, 46, x + 200, 360, a=236, r=2)
        c.text(x + 8, 53, '시안 ' + k, 7.2, GOLD_HI, bold=True)
        c.text(x + 44, 53.4, name, 7.0, CREAM, bold=True)
        draw_map(c, x + 10, 68, 180, fn)
        strip(c, x + 10, 254, 180, 54, sky, ground, items)
        for j, line in enumerate(desc.split('\n')):
            c.text(x + 10, 314 + j * 11, line, 5.7, DIM if j else CREAM)
    c.text(14, 366, '위: 위에서 본 블록 지도 (흰 동그라미 = 싸우는 마당 반지름 12, 흰 점 = 문, 파란 점 = 들어서는 자리) · 아래: 옆에서 본 모습 (대강)', 5.6, DIM)
    c.im.save(os.path.join(OUT, 't5_%d_%s.png' % (idx, key)))


def main():
    os.makedirs(OUT, exist_ok=True)
    for i, key in enumerate(('fighter', 'guardian', 'hunter', 'sorcerer')):
        page(key, i + 1)
    print('ok', OUT)


if __name__ == '__main__':
    main()
