#!/usr/bin/env python3
"""4.0.0 효과 화살 — 고른 시안 「나 · 머리 모양으로 구분」의 실제 그림 (아이템 16x16 · 날아가는 화살 32x32) 과 종류 · 값 표.
python3 tools/gen_arrow_tex.py
  → src/main/resources/assets/rtshop/textures/item/<종류>_arrow.png
  → src/main/resources/assets/rtshop/textures/entity/arrow/<종류>.png  (ArrowRenderer 배치: 옆면 16x5 (0,0) 머리 = 오른쪽, 뒷면 5x5 (0,5))
  → docs/design/a1/a1_4_final.png  (열 가지 · 값 · 만들기 · 열리는 장)
"""
import os, sys
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import gen_arrow_mock as M  # noqa: E402
from gen_party_mock import sheet, GOLD_HI, GOLD_LO, CREAM, DIM  # noqa: E402
from PIL import Image  # noqa: E402

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
ITEM = os.path.join(ROOT, 'src/main/resources/assets/rtshop/textures/item')
ENT = os.path.join(ROOT, 'src/main/resources/assets/rtshop/textures/entity/arrow')
DOC = os.path.join(ROOT, 'docs/design/a1')

# 종류 (Java ArrowKind 와 같은 차례): id, 이름, 효과, 만들기, 값, 열리는 장
KINDS = [
    ('torch', '조명 화살', '꽂힌 자리에 횃불이 섬 (들판 · 내 땅)', '화살 4 + 횃불 4 → 4', 10, 1),
    ('gust', '바람 화살', '세게 밀쳐 냄 · 살짝 띄움 (보스 · 플레이어는 약하게)', '화살 4 + 깃털 4 → 4', 12, 1),
    ('fire', '불꽃 화살', '맞으면 5초 동안 불탐', '화살 4 + 블레이즈 가루 1 → 4', 12, 1),
    ('frost', '서리 화살', '3초 느림 II · 얼어 떨림 · 불을 끔 (보스는 절반)', '화살 4 + 눈덩이 2 + 얼음 1 → 4', 12, 1),
    ('douse', '물 화살', '불에 강한 몹에게 피해 +50% · 둘레의 불을 끔', '화살 4 + 물 양동이 1 → 4', 18, 2),
    ('holy', '축복 화살', '언데드(좀비 · 해골 · 위더 …)에게 피해 +50%', '화살 4 + 금 조각 1 → 4', 18, 2),
    ('pierce', '관통 화살', '3마리까지 꿰뚫고 방어를 절반 무시', '화살 4 + 철 조각 2 → 4', 20, 2),
    ('smoke', '연막 화살', '반경 3 연기 5초: 실명 · 몹이 쫓던 대상을 놓침', '화살 4 + 화약 1 + 먹물 주머니 1 → 4', 20, 2),
    ('snare', '속박 화살', '2초 동안 묶음 (보스 · 플레이어는 1초 느림 II)', '화살 4 + 실 4 + 슬라임 볼 1 → 4', 25, 2),
    ('venom', '독구름 화살', '반경 2.5 독구름 4초 (나와 파티원은 무사)', '화살 4 + 거미 눈 2 + 슬라임 볼 1 → 4', 25, 2),
    ('split', '분열 화살', '1틱 뒤 세 갈래 (가로 · 세로는 바퀴에서, 곁 두 발 피해 절반)', '화살 3 + 부싯돌 1 + 깃털 1 → 1', 30, 3),
    ('mark', '표식 화살', '8초 동안 빛나고 받는 피해 +15% (플레이어 · 펫)', '화살 4 + 발광 먹물 1 + 레드스톤 1 → 4', 30, 3),
    ('leech', '흡혈 화살', '준 피해의 20% 회복 (한 발에 최대 3)', '화살 4 + 거미 눈 2 + 레드스톤 1 → 4', 35, 3),
    ('blast', '폭발 화살', '반경 2.5 폭발 피해 6 · 블록 그대로 · 나와 파티원은 무사', '화살 2 + 화약 2 + 모래 1 → 2', 40, 3),
    ('volley', '화살비', '0.5초 뒤 위에서 여섯 발이 쏟아짐 (한 발 피해 절반)', '화살 8 + 깃털 1 → 2', 50, 4),
    ('storm', '번개 화살', '하늘이 보이면 번개 피해 8 + 불 (반경 2) · 막히면 전기 피해 5', '화살 2 + 피뢰침 1 → 2', 60, 4),
]
EXTRA_PAL = {
    'torch': dict(h=[(255, 252, 220), (255, 214, 96), (214, 128, 40)], f=[(244, 244, 240), (196, 196, 196)], a=[(255, 255, 240), (255, 236, 150)]),
    'snare': dict(h=[(214, 250, 170), (132, 206, 96), (70, 140, 60)], f=[(244, 244, 240), (196, 196, 196)], a=[(255, 255, 255), (226, 232, 236)]),
    'split': dict(h=[(170, 240, 226), (70, 170, 156), (36, 100, 96)], f=[(244, 244, 240), (196, 196, 196)], a=[(214, 255, 246), (120, 210, 196)]),
    'mark': dict(h=[(255, 160, 160), (222, 52, 64), (134, 20, 36)], f=[(244, 244, 240), (196, 196, 196)], a=[(255, 255, 255), (255, 110, 120)]),
    'gust': dict(h=[(250, 254, 255), (214, 236, 246), (150, 186, 206)], f=[(244, 244, 240), (196, 196, 196)], a=[(255, 255, 255), (200, 232, 248)]),
    'douse': dict(h=[(170, 220, 255), (60, 140, 240), (24, 70, 170)], f=[(244, 244, 240), (196, 196, 196)], a=[(220, 244, 255), (120, 190, 255)]),
    'smoke': dict(h=[(170, 170, 176), (110, 110, 116), (64, 64, 70)], f=[(244, 244, 240), (196, 196, 196)], a=[(210, 210, 214), (150, 150, 156)]),
    'venom': dict(h=[(210, 160, 250), (140, 80, 200), (80, 40, 120)], f=[(244, 244, 240), (196, 196, 196)], a=[(170, 240, 110), (120, 200, 80)]),
    'leech': dict(h=[(240, 110, 120), (160, 30, 50), (90, 14, 26)], f=[(244, 244, 240), (196, 196, 196)], a=[(255, 70, 80), (200, 40, 56)]),
    'volley': dict(h=[(240, 226, 200), (210, 180, 140), (140, 110, 80)], f=[(244, 244, 240), (196, 196, 196)], a=[(255, 250, 230), (196, 196, 204)]),
}
PAL = dict(M.PAL)
PAL.update(EXTRA_PAL)


def tex_item(k):
    """시안 나: 머리 모양 · 꾸밈으로 구분, 깃은 흰색."""
    if k in M.PAL:
        return M.tex_heads(k)
    im = M.new(); p = PAL[k]; a4, a5 = p['a']
    M.body(im, M.WHITE_F)
    if k == 'torch':     # 가는 불꽃 머리 (횃불 끝): 갈색 자루 끝 · 주황 · 노랑 · 흰 심지
        M.put(im, [(12, 3)], (120, 84, 44)); M.put(im, [(13, 2)], p['h'][2]); M.put(im, [(14, 1)], p['h'][1]); M.put(im, [(15, 0)], p['h'][0])
        M.put(im, [(13, 1), (14, 2)], p['h'][1]); M.put(im, [(12, 1), (14, 3), (12, 2), (13, 3)], p['h'][2])
        M.put(im, [(11, 0), (15, 3), (10, 1)], a5)
    elif k == 'snare':   # 슬라임 머리 + 실 가닥
        M.head(im, p['h'])
        M.put(im, [(11, 0), (13, 0), (15, 1), (15, 3)], a4); M.put(im, [(12, 0), (15, 2)], a5)
        M.put(im, [(9, 2), (8, 3)], a4)
    elif k == 'split':   # 가운데가 갈라진 두 갈래 끝 + 작은 셋째 끝
        cells = dict(M.HEAD)
        for c in ((13, 2), (12, 3), (14, 1)):
            cells.pop(c, None)
        M.head(im, p['h'], cells)
        M.put(im, [(14, 1)], (0, 0, 0, 0)); M.put(im, [(15, 0)], a4); M.put(im, [(9, 0), (15, 6)], a5)
    elif k == 'mark':    # 붉은 머리 + 흰 과녁 점 + 붉은 표시
        M.head(im, p['h'])
        M.put(im, [(13, 2)], a4); M.put(im, [(15, 0), (11, 0), (15, 4)], a5)
    elif k == 'gust':    # 흰 머리 + 바람 줄 (뒤로 흐르는 흰 선 셋)
        M.head(im, p['h'])
        M.put(im, [(9, 0), (10, 0), (8, 1)], a5); M.put(im, [(15, 6), (15, 7), (14, 8)], a5); M.put(im, [(7, 4), (6, 5)], a4)
    elif k == 'douse':   # 파란 물방울 머리 (둥근 끝) + 떨어지는 방울
        cells = {(12, 1): 2, (13, 1): 1, (11, 2): 2, (12, 2): 1, (13, 2): 1, (14, 2): 2, (12, 3): 3, (13, 3): 2, (14, 3): 2, (13, 4): 3, (14, 1): 1, (15, 0): 1}
        M.head(im, p['h'], cells)
        M.put(im, [(15, 5), (10, 5)], a5); M.put(im, [(13, 2)], a4)
    elif k == 'smoke':   # 잿빛 머리 + 연기 뭉치
        M.head(im, p['h'])
        M.put(im, [(11, 0), (12, 0), (15, 2), (15, 3)], a5); M.put(im, [(10, 0), (15, 1), (9, 1)], a4)
    elif k == 'venom':   # 보라 머리 + 초록 독 방울
        M.head(im, p['h'])
        M.put(im, [(15, 0), (12, 0)], a4); M.put(im, [(15, 4), (9, 2), (15, 6)], a5)
    elif k == 'leech':   # 검붉은 머리 + 송곳니 두 점 + 핏방울
        M.head(im, p['h'])
        M.put(im, [(12, 3), (14, 5)], (250, 250, 250)); M.put(im, [(15, 0)], a4); M.put(im, [(11, 0), (15, 6)], a5)
    elif k == 'volley':  # 작은 머리 셋 (화살비)
        M.put(im, [(14, 1), (15, 0)], p['h'][0]); M.put(im, [(13, 1), (14, 2)], p['h'][1]); M.put(im, [(12, 1), (13, 2), (14, 3)], p['h'][2])
        M.put(im, [(11, 4), (12, 3)], p['h'][1])   # 화살대 위 둘째 머리
        M.put(im, [(10, 3), (9, 4)], p['h'][2])
        M.put(im, [(8, 6), (7, 7)], p['h'][1])     # 셋째 머리
        M.put(im, [(7, 5)], p['h'][2])
    return im


def tex_entity(k):
    """날아가는 화살 (ArrowRenderer): 옆면 16x5 — 왼쪽이 깃(뒤), 오른쪽이 머리(앞) · 뒷면 5x5."""
    p = PAL[k]; h1, h2, h3 = p['h']; a4 = p['a'][0]
    wl, wd, nk = M.WOOD_L, M.WOOD_D, M.NOCK
    fl, fd = (240, 240, 236), (190, 190, 190)
    im = Image.new('RGBA', (32, 32), (0, 0, 0, 0))

    def put(x, y, c):
        im.putpixel((x, y), tuple(c) + (255,) if len(c) == 3 else tuple(c))
    # 옆면 (가운데 줄 y = 2)
    for x in range(1, 12):
        put(x, 2, wl if x % 2 else wd)
    put(0, 2, nk)
    for x, y in ((1, 0), (2, 0), (2, 1), (3, 1), (4, 1), (1, 4), (2, 4), (2, 3), (3, 3), (4, 3)):
        put(x, y, fl if y in (0, 1) else fd)
    if k == 'blast':
        for x, y in ((11, 1), (12, 1), (11, 3), (12, 3), (11, 2), (12, 2), (13, 2), (13, 1), (13, 3)):
            put(x, y, h3)
        put(12, 2, h1); put(11, 2, p['a'][1]); put(14, 2, (96, 70, 44)); put(15, 2, a4)
    elif k == 'pierce':
        for x in range(11, 16):
            put(x, 2, h1 if x >= 14 else h2)
        put(11, 1, h3); put(11, 3, h3); put(12, 1, h2); put(12, 3, h2)
    elif k == 'torch':
        put(11, 2, (120, 84, 44)); put(12, 2, h3); put(13, 2, h2); put(14, 2, h1); put(15, 2, a4)
        put(12, 1, h3); put(13, 1, h2); put(12, 3, h3); put(13, 3, h2)
    else:
        for x, y, t in ((12, 0, 3), (12, 1, 2), (13, 1, 2), (12, 2, 2), (13, 2, 1), (14, 2, 1), (15, 2, 1), (12, 3, 2), (13, 3, 2), (12, 4, 3)):
            put(x, y, (h1, h2, h3)[t - 1])
        put(15, 2, a4)
    # 뒷면 (깃을 뒤에서 본 모양): 가운데 오늬 + 십자 깃
    for x, y in ((2, 5), (2, 6), (2, 8), (2, 9), (0, 7), (1, 7), (3, 7), (4, 7)):
        put(x, y, fl)
    put(2, 7, nk)
    return im


# ---------------------------------------------------------------- 4.0.0 최초의 불꽃을 담은 화살 (숨은 이야기, 한 사람에 한 발)
FF_SHAFT = [(238, 224, 186), (200, 170, 116)]
FF_GOLD = (250, 206, 96)
FF_HEAD = [(255, 255, 244), (255, 226, 140), (242, 164, 62)]
# 머리 둘레에서 날름거리는 불 혀 (칸마다 프레임별 밝기 0 없음 · 1 흰 · 2 금 · 3 주황)
FF_TONGUES = {
    (15, 0): [1, 2, 1, 1, 2, 1], (14, 0): [2, 0, 3, 2, 0, 3], (13, 0): [0, 3, 2, 0, 3, 0], (12, 0): [3, 0, 0, 3, 0, 0],
    (15, 1): [2, 1, 2, 3, 1, 2], (15, 2): [0, 2, 3, 0, 2, 3], (15, 3): [3, 0, 0, 0, 3, 0], (11, 0): [0, 0, 3, 0, 0, 3],
    (10, 0): [0, 3, 0, 0, 0, 0], (15, 4): [0, 0, 3, 0, 0, 0], (16, 0): [0, 0, 0, 0, 0, 0],
}


def tex_first_flame_frames(n=6):
    """아이템 그림: 16 x (16 x n) — 위에서 아래로 n 프레임 (tex .mcmeta 로 움직임). 흰 금빛 자루 · 금 띠 · 흰 깃의 금 끝 · 불꽃 머리 · 날름거리는 불 혀."""
    sheet_im = Image.new('RGBA', (16, 16 * n), (0, 0, 0, 0))
    for f in range(n):
        im = M.new()
        M.put(im, M.SHAFT_L, FF_SHAFT[0]); M.put(im, M.SHAFT_D, FF_SHAFT[1]); M.put(im, M.NOCKS, (214, 150, 60))
        M.put(im, [(8, 7), (5, 10)], FF_GOLD)
        M.put(im, M.VANE_U, (255, 250, 236)); M.put(im, M.VANE_D, (232, 216, 172))
        M.put(im, [(1, 12), (3, 14)], FF_GOLD)
        M.head(im, FF_HEAD)
        # 머리 가운데가 숨 쉬듯 밝아짐
        core = [(13, 2), (14, 2), (13, 1)]
        M.put(im, core, (255, 255, 255) if f % 3 != 2 else (255, 242, 190))
        for (x, y), seq in FF_TONGUES.items():
            t = seq[f % len(seq)]
            if t:
                M.put(im, [(x, y)], {1: (255, 252, 230), 2: (255, 214, 110), 3: (240, 140, 50)}[t])
        sheet_im.paste(im, (0, 16 * f))
    return sheet_im


def tex_first_flame_entity():
    """날아가는 화살 (32x32, ArrowRenderer 배치): 흰 금빛 자루 · 금 깃 · 흰 심지의 불꽃 머리."""
    im = Image.new('RGBA', (32, 32), (0, 0, 0, 0))

    def put(x, y, c):
        im.putpixel((x, y), tuple(c) + (255,))
    for x in range(1, 12):
        put(x, 2, FF_SHAFT[0] if x % 2 else FF_SHAFT[1])
    put(6, 2, FF_GOLD); put(0, 2, (214, 150, 60))
    for x, y in ((1, 0), (2, 0), (2, 1), (3, 1), (4, 1), (1, 4), (2, 4), (2, 3), (3, 3), (4, 3)):
        put(x, y, (255, 250, 236) if y in (0, 1) else (232, 216, 172))
    put(1, 0, FF_GOLD); put(1, 4, FF_GOLD)
    h1, h2, h3 = FF_HEAD
    for x, y, t in ((12, 0, 3), (12, 1, 2), (13, 1, 2), (12, 2, 2), (13, 2, 1), (14, 2, 1), (15, 2, 1), (12, 3, 2), (13, 3, 2), (12, 4, 3), (11, 1, 3), (11, 3, 3)):
        put(x, y, (h1, h2, h3)[t - 1])
    put(15, 2, (255, 255, 255)); put(14, 1, h2); put(14, 3, h2)
    for x, y in ((2, 5), (2, 6), (2, 8), (2, 9), (0, 7), (1, 7), (3, 7), (4, 7)):
        put(x, y, (255, 250, 236))
    put(2, 7, FF_GOLD)
    return im


def img_final():
    W, H = 640, 526
    c = sheet(W, H, '효과 화살 — 열여섯 가지 (4.0.0 에 넣는 값)', '시안 나 (머리 모양) · 장비 상인 「소모품」에서 그 장부터 팔고, 조합대에서는 처음부터 만듦 · 상점에 되팔지 않음 · 무한 인챈트로 줄지 않는 것은 바닐라 화살뿐')
    cols = [(22, '화살'), (122, '효과'), (392, '만들기'), (548, '값'), (590, '열림')]
    y = 50
    for x, t in cols:
        c.text(x, y, t, 6.4, GOLD_HI, bold=True)
    c.rect(18, y + 11, W - 18, y + 11.5, fill=GOLD_LO + (255,))
    for i, (k, nm, eff, craft, price, ch) in enumerate(KINDS):
        ry = y + 15 + i * 24
        if i % 2 == 0:
            c.rect(18, ry - 2, W - 18, ry + 20, fill=(34, 26, 19, 255))
        M.paste_px(c, tex_item(k), 24, ry, 18)
        c.text(48, ry + 5, nm, 6.8, CREAM, bold=True)
        c.text(122, ry + 5, eff, 5.8, CREAM)
        c.text(392, ry + 5, craft, 5.6, DIM)
        c.text(548, ry + 5, '%d G' % price, 6.4, GOLD_HI)
        c.text(590, ry + 5, '%d장' % ch, 6.2, CREAM)
    ny = y + 15 + len(KINDS) * 24 + 4
    c.text(22, ny, '바닐라 화살: 화살 5 G (그대로) · 분광 화살 50 → 15 G (빛나기만 하는 화살을 효과에 맞춰) · 물약 화살 독 12 · 느림 10 · 약화 12 G (처음부터), 치유 18 · 고통 30 G (2장부터).', 5.6, DIM)
    c.text(22, ny + 10, '값을 정한 기준: 화살 한 발의 피해 약 9 (중반 활) 에 효과가 더하는 피해 · 묶는 힘을 견줌 — 조명 · 불꽃 · 서리 10~12, 축복 · 관통 · 속박 18~25, 분열 · 표식 · 폭발 30~40, 번개 60.', 5.6, DIM)
    c.text(22, ny + 20, '만들면 사는 값의 약 1/3~2/3 (재료 값 기준). 넣지 않은 것: 유도 화살(조준이 필요 없어짐) · 순간이동 화살(보스 결계를 넘음). 최초의 불꽃 화살은 따로 (숨은 이야기).', 5.6, DIM)
    return c


def main():
    os.makedirs(ITEM, exist_ok=True)
    os.makedirs(ENT, exist_ok=True)
    for k, *_ in KINDS:
        tex_item(k).save(os.path.join(ITEM, k + '_arrow.png'))
        tex_entity(k).save(os.path.join(ENT, k + '.png'))
    img_final().im.save(os.path.join(DOC, 'a1_4_final.png'))
    tex_first_flame_frames().save(os.path.join(ITEM, 'first_flame_arrow.png'))
    with open(os.path.join(ITEM, 'first_flame_arrow.png.mcmeta'), 'w') as f:
        f.write('{\n  "animation": {\n    "frametime": 3,\n    "interpolate": true\n  }\n}\n')
    tex_first_flame_entity().save(os.path.join(ENT, 'first_flame.png'))
    print('ok', len(KINDS))


if __name__ == '__main__':
    main()
