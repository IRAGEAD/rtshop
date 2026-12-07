#!/usr/bin/env python3
"""FB-1 2단계 (연출) 대화 화면 시안 세 가지 (고르기용 그림, 메모 7 · 18 · 20 · 32 · 34).
python3 tools/gen_dialogue_mock.py [나가는 폴더]  →  d2_1_portrait.png · d2_2_panels.png · d2_3_camera.png
"""
import os, sys
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from gen_party_mock import C, S, F, world, sheet, GOLD, GOLD_HI, GOLD_LO, CREAM, DIM, INK, INK2, RED, GREEN  # noqa: E402
from PIL import Image, ImageDraw, ImageFilter  # noqa: E402

OUT = sys.argv[1] if len(sys.argv) > 1 else 'docs/design/d2'
BLUE = (159, 208, 255)

# 사람: 이름, 피부, 머리, 옷, 옷 무늬, 특징
PEOPLE = {
    'roran': ('탐험대장 로란', (214, 160, 120), (92, 54, 30), (150, 62, 44), (96, 38, 28), 'beard'),
    'isabel': ('기록관 이사벨', (240, 200, 166), (196, 150, 70), (62, 92, 150), (40, 60, 104), 'glasses'),
    'erwin': ('수도회 장로 에르윈', (226, 182, 146), (232, 232, 236), (120, 108, 96), (84, 74, 64), 'hood'),
    'me': ('나', (236, 190, 150), (60, 40, 30), (70, 120, 80), (44, 80, 54), ''),
}


def bust(c, x, y, u, who, dim=0.0, turn=0):
    """앞모습 상반신 (네모 인물). x, y = 머리 왼쪽 위, u = 한 칸(픽셀) 크기. dim 0~1 = 어둡게. turn = 고개를 살짝 (-1 왼쪽 · 1 오른쪽)."""
    name, skin, hair, coat, trim, mark = PEOPLE[who]
    f = lambda col: tuple(int(v * (1 - .55 * dim) + 18 * dim) for v in col)
    px = lambda cx, cy, w, h, col: c.rect(x + cx * u, y + cy * u, x + (cx + w) * u, y + (cy + h) * u, fill=f(col) + (255,))
    # 몸 · 팔 (머리 아래 8칸 너비 몸통, 양옆 4칸 팔)
    px(-4, 8, 4, 10, tuple(int(v * .82) for v in coat)); px(8, 8, 4, 10, tuple(int(v * .82) for v in coat))
    px(0, 8, 8, 12, coat); px(3, 8, 2, 12, trim); px(0, 12, 8, 1, trim)
    px(-4, 17, 4, 1, skin); px(8, 17, 4, 1, skin)
    # 머리
    ox = turn * .5
    px(0 + ox, 0, 8, 8, skin); px(0 + ox, 0, 8, 2, hair); px(0 + ox, 2, 1, 2, hair); px(7 + ox, 2, 1, 2, hair)
    eye, iris = (250, 250, 250), (60, 80, 160)
    px(1 + ox, 4, 2, 1, eye); px(5 + ox, 4, 2, 1, eye); px(2 + ox + (turn > 0) * .5, 4, 1, 1, iris); px(5 + ox + (turn > 0) * .5, 4, 1, 1, iris)
    px(3 + ox, 6, 2, 1, tuple(int(v * .7) for v in skin))
    if mark == 'beard':
        px(1 + ox, 6, 6, 2, hair); px(3 + ox, 6, 2, 1, tuple(int(v * .6) for v in skin))
    elif mark == 'glasses':
        px(1 + ox, 3.6, 2.4, .5, (40, 34, 30)); px(4.6 + ox, 3.6, 2.4, .5, (40, 34, 30)); px(3.4 + ox, 3.9, 1.2, .3, (40, 34, 30))
    elif mark == 'hood':
        px(-0.6 + ox, -0.6, 9.2, 2.2, trim); px(-0.6 + ox, 1, 1.2, 6, trim); px(7.4 + ox, 1, 1.2, 6, trim)


def dialog_box(c, x0, y0, x1, y1, name, text, remote=False, page='1 / 4', name_col=(232, 200, 120), extra=None):
    """3.95.0 의 대화 상자 결 그대로 (이름표 · ♪ · 건너뛰기)."""
    c.panel(x0, y0, x1, y1, a=246)
    tag = name + (' · 멀리서' if remote else '')
    w = c.tw(tag, 6.4, bold=True) + 8
    c.rect(x0 + 6, y0 - 7, x0 + 6 + w, y0 + 2, fill=GOLD + (255,))
    c.rect(x0 + 6.5, y0 - 6.5, x0 + 5.5 + w, y0 + 1.5, fill=name_col + (255,))
    c.text(x0 + 10, y0 - 6.2, tag, 6.4, (27, 20, 12), bold=True, shadow=False)
    for i, t in enumerate(text.split('\n')):
        c.text(x0 + 9, y0 + 7 + i * 10, t, 7.2, CREAM)
    c.text(x0 + 8, y1 - 8, page, 4.8, DIM)
    c.text(x1 - 12, y1 - 8, '클릭 · 스페이스: 다음', 4.8, DIM, anchor='ra')
    c.text(x1 - 6, y1 - 9.5, '▼', 5.6, GOLD)
    sx = x1 - 6
    for lab in ('♪ 넘길 때만', '» 건너뛰기 (Tab)'):
        bw = c.tw(lab, 4.6) + 5
        shade(c, sx - bw, y0 - 6.5, sx, y0 - 0.5, (27, 20, 12), 214)
        c.text(sx - bw + 2.5, y0 - 6.0, lab, 4.6, CREAM, shadow=False)
        sx -= bw + 3
    if extra: extra(c)


def screen(c, x, y, w, h, seed=3, dusk=False):
    bg = world(int(w * 2), int(h * 2), seed=seed, dusk=dusk)
    c.im.paste(bg.resize((S(w), S(h))), (S(x), S(y))); c.d = ImageDraw.Draw(c.im, 'RGBA')
    # 마을 느낌: 집 몇 채
    for i, (hx, hw, hh, col) in enumerate(((.08, .16, .18, (150, 112, 74)), (.70, .2, .22, (126, 96, 66)), (.42, .1, .12, (160, 130, 90)))):
        bx0 = x + w * hx; by1 = y + h * .66; c.rect(bx0, by1 - h * hh, bx0 + w * hw, by1, fill=col + (255,))
        c.d.polygon([(S(bx0 - 3), S(by1 - h * hh)), (S(bx0 + w * hw / 2), S(by1 - h * hh - 12)), (S(bx0 + w * hw + 3), S(by1 - h * hh))], fill=(110, 58, 40, 255))
        c.rect(bx0 + w * hw * .4, by1 - h * hh * .45, bx0 + w * hw * .6, by1, fill=(70, 46, 28, 255))
    c.rect(x, y, x + w, y + h, outline=GOLD_LO + (255,), width=.5)


def shade(c, x0, y0, x1, y1, col=(0, 0, 0), a=110):
    """반투명 칠 (RGBA 그림에 바로 그리면 알파가 섞이지 않으므로 층을 따로 만들어 겹친다)."""
    layer = Image.new('RGBA', c.im.size, (0, 0, 0, 0))
    ImageDraw.Draw(layer).rectangle([S(x0), S(y0), S(x1) - 1, S(y1) - 1], fill=tuple(col) + (a,))
    c.over(layer)


def dim_world(c, x, y, w, h, a=110):
    shade(c, x, y + h * .45, x + w, y + h, a=a)


def img_portrait():
    W, H = 640, 372
    c = sheet(W, H, 'FB-1 2단계 · 시안 가 — 초상 대화', '말하는 사람의 앞모습(그 NPC 의 실제 모습)이 대화 상자 위에 서고, 듣는 사람은 어둡게. 모든 대화(멀리서 보고 · 장면 · 퀘스트 이야기)에 똑같이')
    x, y, w, h = 14, 48, 404, 228
    screen(c, x, y, w, h, seed=21)
    dim_world(c, x, y, w, h)
    bust(c, x + 30, y + 92, 4.2, 'roran', turn=1)
    bust(c, x + w - 80, y + 100, 3.8, 'isabel', dim=.75, turn=-1)
    dialog_box(c, x + 10, y + h - 64, x + w - 10, y + h - 8, '탐험대장 로란', '종이 울리면, 잿빛 무리가 온다.', page='2 / 5')
    # 오른쪽: 둘이 번갈아 말할 때 · 멀리서
    x2, w2, h2 = 428, 198, 110
    screen(c, x2, y, w2, h2, seed=22)
    dim_world(c, x2, y, w2, h2)
    bust(c, x2 + 12, y + 40, 2.0, 'roran', dim=.75)
    bust(c, x2 + w2 - 38, y + 36, 2.2, 'isabel', turn=-1)
    dialog_box(c, x2 + 5, y + h2 - 30, x2 + w2 - 5, y + h2 - 4, '기록관 이사벨', '셋째 줄은 지워져 있어요.', page='3 / 5', name_col=(232, 200, 120))
    c.text(x2 + 2, y + h2 + 4, '말하는 사람이 바뀌면 밝기가 바뀜 (말하는 쪽이 조금 커짐)', 5.4, DIM)
    y3 = y + h2 + 16
    screen(c, x2, y3, w2, h2, seed=23, dusk=True)
    dim_world(c, x2, y3, w2, h2)
    bust(c, x2 + 14, y3 + 40, 2.2, 'erwin', turn=1)
    dialog_box(c, x2 + 5, y3 + h2 - 30, x2 + w2 - 5, y3 + h2 - 4, '수도회 장로 에르윈', '먼 길이었군. 보고를 듣겠네.', remote=True, page='1 / 3')
    c.text(x2 + 2, y3 + h2 + 4, '멀리서 보고할 때도 같은 모습 (이름표에 「· 멀리서」)', 5.4, DIM)
    c.text(14, H - 64, '가 · 초상 대화', 10, GOLD_HI, bold=True)
    for i, l in enumerate(('· 대화 상자 위에 말하는 사람의 앞모습 (스킨 · 옷 · 들고 있는 것 그대로, 게임이 직접 그림 — 그림 파일 없이 모든 NPC 에 됨)',
                           '· 둘이 말하면 왼쪽 · 오른쪽, 듣는 쪽은 어둡게. 말할 때 고개 · 손이 조금 움직임 (표정 그림은 그림 파일이 있어야 해서 이번에는 몸짓만)',
                           '· 장점: 가장 가볍고 어디서나 같음 (멀리서 보고 · 수첩 · 장면) / 단점: 화면 아래 절반을 가림')):
        c.text(16, H - 50 + i * 10, l, 6.2, CREAM)
    return c.im.convert('RGB')


def panel_frame(c, x0, y0, x1, y1, seed, who, active, dusk=False, turn=0):
    w, h = x1 - x0, y1 - y0
    bg = world(int(w * 2), int(h * 2), seed=seed, dusk=dusk)
    c.im.paste(bg.resize((S(w), S(h))), (S(x0), S(y0))); c.d = ImageDraw.Draw(c.im, 'RGBA')
    shade(c, x0, y0 + h * .5, x1, y1, a=70)
    u = h / 24
    bust(c, x0 + w / 2 - 4 * u, y0 + h * .16, u, who, dim=0 if active else .7, turn=turn)
    if not active: shade(c, x0, y0, x1, y1, a=90)
    c.rect(x0, y0, x1, y1, outline=(GOLD_HI if active else GOLD_LO) + (255,), width=1.4 if active else .6)
    name = PEOPLE[who][0]
    c.text(x0 + 4, y1 - 10, name, 5.6, GOLD_HI if active else DIM, bold=active)


def img_panels():
    W, H = 640, 372
    c = sheet(W, H, 'FB-1 2단계 · 시안 나 — 만화 칸', '둘 · 셋이 함께 말하는 장면은 화면 위가 칸으로 나뉘고, 말하는 칸이 커지며 밝아짐 (메모 34 「대장 셋이 이야기하는 장면」)')
    x, y, w, h = 14, 48, 404, 228
    screen(c, x, y, w, h, seed=31)
    shade(c, x, y, x + w, y + h, (10, 8, 6), 150)
    # 세 칸: 가운데가 말하는 중 (조금 크다)
    panel_frame(c, x + 8, y + 12, x + 128, y + 140, 41, 'isabel', False, turn=1)
    panel_frame(c, x + 134, y + 6, x + 270, y + 146, 42, 'roran', True, dusk=True)
    panel_frame(c, x + 276, y + 12, x + 396, y + 140, 43, 'erwin', False, turn=-1)
    dialog_box(c, x + 10, y + h - 64, x + w - 10, y + h - 8, '탐험대장 로란', '둘 다 들었지? 이번엔 셋이 함께 간다.', page='4 / 9')
    x2, w2, h2 = 428, 198, 110
    screen(c, x2, y, w2, h2, seed=32)
    shade(c, x2, y, x2 + w2, y + h2, (10, 8, 6), 150)
    panel_frame(c, x2 + 5, y + 6, x2 + 98, y + 76, 44, 'roran', False, turn=1)
    panel_frame(c, x2 + 101, y + 4, x2 + 193, y + 78, 45, 'me', True, turn=-1)
    dialog_box(c, x2 + 5, y + h2 - 28, x2 + w2 - 5, y + h2 - 4, '나', '…알겠어요. 제가 앞장설게요.', page='5 / 9', name_col=(159, 208, 255))
    c.text(x2 + 2, y + h2 + 4, '둘이면 두 칸 (내 대답 칸에는 내 모습)', 5.4, DIM)
    y3 = y + h2 + 16
    screen(c, x2, y3, w2, h2, seed=33, dusk=True)
    shade(c, x2, y3, x2 + w2, y3 + h2, (10, 8, 6), 150)
    panel_frame(c, x2 + 5, y3 + 5, x2 + 193, y3 + 78, 46, 'erwin', True, dusk=True)
    c.text(x2 + 99, y3 + 40, '', 5, CREAM)
    dialog_box(c, x2 + 5, y3 + h2 - 28, x2 + w2 - 5, y3 + h2 - 4, '수도회 장로 에르윈', '불은 기억이다.', page='1 / 2')
    c.text(x2 + 2, y3 + h2 + 4, '혼자 말하면 한 칸 (넓게)', 5.4, DIM)
    c.text(14, H - 64, '나 · 만화 칸', 10, GOLD_HI, bold=True)
    for i, l in enumerate(('· 이야기의 큰 장면 (여럿이 말하는 장면)을 만화처럼: 한 사람 한 칸, 말하는 칸이 커지고 금빛 테 · 나머지는 어둡게',
                           '· 칸 뒤의 풍경은 그 사람이 있는 곳 (마을 · 숲 · 밤). 장면이 바뀌면 칸이 미끄러지며 바뀜',
                           '· 장점: 「여럿이 함께 있는 장면」이 살아남 / 단점: 화면을 가장 많이 가림 · 짧은 일상 대화에는 무거움 → 큰 장면에만 쓰는 것을 추천')):
        c.text(16, H - 50 + i * 10, l, 6.2, CREAM)
    return c.im.convert('RGB')


def figure_back(c, x, y, s, who):
    """내 뒷모습 (어깨 너머 장면용)."""
    name, skin, hair, coat, trim, mark = PEOPLE[who]
    bx = lambda x0, y0, x1, y1, col: c.rect(x + x0 * s, y - y1 * s, x + x1 * s, y - y0 * s, fill=tuple(col) + (255,))
    bx(-4, 12, 4, 24, coat); bx(-8, 12, -4, 24, tuple(int(v * .8) for v in coat)); bx(4, 12, 8, 24, tuple(int(v * .8) for v in coat))
    bx(-4, 24, 4, 32, hair)


def figure_front(c, x, y, s, who, turn=0):
    name, skin, hair, coat, trim, mark = PEOPLE[who]
    bx = lambda x0, y0, x1, y1, col: c.rect(x + x0 * s, y - y1 * s, x + x1 * s, y - y0 * s, fill=tuple(col) + (255,))
    legs = tuple(int(v * .55) for v in coat)
    bx(-4, 0, 0, 12, legs); bx(0, 0, 4, 12, tuple(int(v * .85) for v in legs))
    bx(-4, 12, 4, 24, coat); bx(-1, 12, 1, 24, trim); bx(-8, 12, -4, 24, tuple(int(v * .8) for v in coat)); bx(4, 14, 8, 24, tuple(int(v * .8) for v in coat))
    bx(-4, 24, 4, 32, skin); bx(-4, 30, 4, 32, hair)
    bx(-2.6, 27, -1.2, 28, (250, 250, 250)); bx(1.2, 27, 2.6, 28, (250, 250, 250)); bx(-2.0, 27, -1.4, 28, (60, 80, 160)); bx(1.6, 27, 2.2, 28, (60, 80, 160))
    if mark == 'beard': bx(-3, 24, 3, 26, hair)


def sub_scene(c, x, y, w, h, draw):
    """장면을 따로 그려 틀 안에만 붙인다 (인물이 틀 밖으로 삐져나오지 않게)."""
    sc = C(w, h)
    draw(sc, w, h)
    c.im.paste(sc.im.convert('RGB'), (S(x), S(y))); c.d = ImageDraw.Draw(c.im, 'RGBA')
    c.rect(x, y, x + w, y + h, outline=GOLD_LO + (255,), width=.5)


def img_camera():
    W, H = 640, 372
    c = sheet(W, H, 'FB-1 2단계 · 시안 다 — 대화 카메라', '곁의 NPC 와 이야기할 때 카메라가 그 사람을 비추는 영화 장면 (보스 등장 카메라와 같은 기술). 위아래 검은 띠 + 자막')
    x, y, w, h = 14, 48, 404, 228

    def main(sc, w, h):
        bg = world(int(w * 2), int(h * 2), seed=51)
        sc.im.paste(bg.resize((S(w), S(h))), (0, 0)); sc.d = ImageDraw.Draw(sc.im, 'RGBA')
        sc.rect(w * .05, h * .34, w * .05 + 80, h * .7, fill=(150, 112, 74, 255))
        sc.d.polygon([(S(w * .05 - 4), S(h * .34)), (S(w * .05 + 40), S(h * .34 - 16)), (S(w * .05 + 84), S(h * .34))], fill=(110, 58, 40, 255))
        figure_front(sc, 150, 34 + 32 * 6.4, 6.4, 'roran')
        figure_back(sc, 330, 128 + 32 * 7.5, 7.5, 'me')
        sc.rect(0, 0, w, h * .12, fill=(0, 0, 0, 255)); sc.rect(0, h * .78, w, h, fill=(0, 0, 0, 255))
        sc.text(w / 2, h * .82, '탐험대장 로란', 6.2, (232, 200, 120), bold=True, anchor='ma')
        sc.text(w / 2, h * .82 + 11, '종이 울리면, 잿빛 무리가 온다. 그때는 망설이지 마라.', 7.2, CREAM, anchor='ma')
        sc.text(w - 8, 5, '♪ 넘길 때만   » 건너뛰기 (Tab)', 4.8, DIM, anchor='ra')
        sc.text(8, h - 9, '2 / 5', 4.8, DIM)
    sub_scene(c, x, y, w, h, main)

    x2, w2, h2 = 428, 198, 110

    def answer(sc, w, h):
        bg = world(int(w * 2), int(h * 2), seed=52)
        sc.im.paste(bg.resize((S(w), S(h))), (0, 0)); sc.d = ImageDraw.Draw(sc.im, 'RGBA')
        figure_front(sc, 66, 16 + 32 * 3.0, 3.0, 'isabel')
        figure_back(sc, 160, 52 + 32 * 3.4, 3.4, 'me')
        sc.rect(0, 0, w, h * .12, fill=(0, 0, 0, 255)); sc.rect(0, h * .7, w, h, fill=(0, 0, 0, 255))
        sc.text(8, h * .72, '▷ 셋째 줄은 왜 지워졌나요?', 5.6, (255, 227, 163))
        sc.text(8, h * .72 + 9, '▷ 장로님께 가져갈게요.', 5.6, CREAM)
    sub_scene(c, x2, y, w2, h2, answer)
    c.text(x2 + 2, y + h2 + 4, '대답을 고를 때는 아래 띠에 선택지 (카메라는 그대로)', 5.4, DIM)
    y3 = y + h2 + 16
    screen(c, x2, y3, w2, h2, seed=53, dusk=True)
    dim_world(c, x2, y3, w2, h2)
    bust(c, x2 + 14, y3 + 40, 2.2, 'erwin', turn=1)
    dialog_box(c, x2 + 5, y3 + h2 - 30, x2 + w2 - 5, y3 + h2 - 4, '수도회 장로 에르윈', '먼 길이었군. 보고를 듣겠네.', remote=True, page='1 / 3')
    c.text(x2 + 2, y3 + h2 + 4, '곁에 없을 때(멀리서 보고 · 수첩)는 「가 · 초상」으로', 5.4, DIM)
    c.text(14, H - 64, '다 · 대화 카메라', 10, GOLD_HI, bold=True)
    for i, l in enumerate(('· 곁의 NPC 와 이야기하면 카메라가 3인칭으로 옮겨 그 사람을 비춤 (어깨 너머 · 정면), 말하는 사람이 바뀌면 카메라도 그쪽으로',
                           '· 위아래 검은 띠 + 아래 띠에 자막 · 대답. 대화가 끝나면 원래 시점으로 (대화 중에는 움직이지 않음, 맞으면 바로 끝남)',
                           '· 장점: 가장 영화 같음 / 단점: NPC 가 곁에 있을 때만 됨 → 멀리서 보고할 때는 가(초상)를 함께 씀 · 셰이더 · 1인칭 모드와 부딪힐 수 있어 끄기 설정')):
        c.text(16, H - 50 + i * 10, l, 6.2, CREAM)
    return c.im.convert('RGB')


if __name__ == '__main__':
    os.makedirs(OUT, exist_ok=True)
    for name, fn in (('d2_1_portrait', img_portrait), ('d2_2_panels', img_panels), ('d2_3_camera', img_camera)):
        im = fn(); im.save(os.path.join(OUT, name + '.png')); print(name, im.size)
