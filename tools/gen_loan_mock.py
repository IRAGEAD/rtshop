#!/usr/bin/env python3
"""대여 장비 고르기 (12-08 요청 「여러 장비 가운데 하나를 골라 빌리기」) — 고르는 화면 시안 세 가지.
python3 tools/gen_loan_mock.py [나가는 폴더]  →  l1_1_shelf.png · l1_2_jobs.png · l1_3_talk.png
"""
import os, sys
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from gen_party_mock import S, sheet, caption, button, GOLD, GOLD_HI, GOLD_LO, CREAM, DIM, INK, GREEN, RED  # noqa: E402
from gen_commission_mock import icon, forge_bg, stat_row  # noqa: E402

OUT = sys.argv[1] if len(sys.argv) > 1 else 'docs/design/l1'
# 1장 「검은 별」(위더) 퀘스트의 대여 후보 (LoanGear 표의 직업마다 앞 두 후보)
JOBS = [
    ('검사', [('아스널 장검', 'sword', (220, 200, 150), '공격 10 · 속도 1.6', 'rec'), ('보리얼 블레이드', 'sword', (150, 210, 255), '공격 9 · 속도 1.6 · 얼음 주문', '')]),
    ('전사', [('아스널 양날 도끼', 'axe', (200, 170, 120), '공격 12 · 속도 0.9', ''), ('루비 양날 도끼', 'axe', (230, 70, 80), '공격 11 · 속도 0.9', '')]),
    ('탱커', [('아스널 방패', 'helm', (190, 170, 130), '막기 · 방어 +2', ''), ('루비 카이트 방패', 'helm', (230, 70, 80), '막기 · 방어 +1', '')]),
    ('궁수', [('루비 중쇠뇌', 'bow', (230, 70, 80), '원거리 · 한 발이 셈', ''), ('루비 연발 쇠뇌', 'bow', (230, 90, 100), '원거리 · 빨리 쏨', '')]),
    ('마법사', [('파이리움 지팡이', 'staff', (255, 140, 60), '주문력 +15% · 불', ''), ('루비 불 지팡이', 'staff', (230, 70, 80), '불 주문력 +', '')]),
]


def slot(c, x, y, sz, it, sel=False):
    name, kind, col, stat, mark = it
    c.rect(x, y, x + sz, y + sz, fill=((58, 42, 26) if not sel else (96, 70, 34)) + (255,), r=1)
    c.rect(x, y, x + sz, y + sz, outline=(GOLD_HI if sel else GOLD_LO) + (255,), width=.9 if sel else .5, r=1)
    icon(c, x + sz * .14, y + sz * .14, sz * .72, kind, col)
    if mark == 'rec':
        c.rect(x + sz - 9, y + .6, x + sz - .6, y + 5.4, fill=(70, 140, 80, 255), r=.8)
        c.text(x + sz - 4.8, y + .7, '추천', 3.6, CREAM, anchor='ma', shadow=False)


def head(c, px, py, pw):
    c.text(px + 10, py + 6, '대여 장비 고르기', 10, GOLD_HI, serif=True)
    c.text(px + 10, py + 20, '1장 「검은 별」 — 위더를 쓰러뜨릴 동안 빌려줄 장비를 하나 고르세요.  내 전투 직업: 검사', 5.8, CREAM)


def rules(c, x, y):
    c.text(x, y, '· 보스 구역(기억의 문 · 위더 48칸 안)에서만 제 힘, 밖에서는 철 장비 정도', 5.4, DIM)
    c.text(x, y + 9, '· 퀘스트를 끝내거나 그만두면 돌려줍니다. 버리기 · 팔기 · 강화 · 인챈트는 안 됨', 5.4, DIM)


# ---------------------------------------------------------------- 가 · 대여 진열대

def img_shelf():
    W, H = 640, 372
    c = sheet(W, H, '대여 장비 고르기 · 시안 가 — 대여 진열대 (장비 의뢰와 같은 모양)',
              '보스 퀘스트를 받으면 열림. 장비 의뢰의 진열대처럼 왼쪽 선반(직업별 줄)에서 고르고 오른쪽에서 견줌. 받은 뒤 바꾸기는 브람에게서 (고른 답에 따라)')
    x, y, w, h = 14, 48, 612, 250
    forge_bg(c, x, y, w, h, seed=41)
    px, py, pw, ph = x + 18, y + 10, w - 36, h - 20
    c.panel(px, py, px + pw, py + ph, a=244, r=2)
    head(c, px, py, pw)
    c.rect(px + 8, py + 34, px + pw - 8, py + 34.5, fill=GOLD_LO + (255,))
    sz, gx, gy = 25, px + 12, py + 42
    for gi, (job, its) in enumerate(JOBS):
        ry = gy + gi * 30
        c.text(gx, ry + 9, job, 6.2, GOLD_HI if job == '검사' else CREAM, bold=job == '검사')
        for i, it in enumerate(its):
            slot(c, gx + 36 + i * (sz + 4), ry, sz, it, sel=it[0] == '아스널 장검')
    dx, dy, dw = px + 116, py + 40, pw - 124
    c.rect(dx, dy, dx + dw, dy + 158, fill=(30, 21, 14, 255), r=1.5); c.rect(dx, dy, dx + dw, dy + 158, outline=GOLD_LO + (255,), width=.5, r=1.5)
    c.rect(dx + 8, dy + 8, dx + 64, dy + 64, fill=(58, 42, 26, 255), r=1.5)
    icon(c, dx + 12, dy + 12, 48, 'sword', (220, 200, 150))
    c.text(dx + 72, dy + 8, '아스널 장검', 10, (230, 214, 170), bold=True)
    c.text(dx + 72, dy + 23, '검 · 아스널 · 2장 장비 묶음 「무쇠와 루비」의 장비', 5.8, DIM)
    c.rect(dx + 72, dy + 33, dx + 112, dy + 41, fill=(70, 140, 80, 255), r=1); c.text(dx + 92, dy + 33.6, '검사 추천', 5, CREAM, anchor='ma', shadow=False)
    stat_row(c, dx + 72, dy + 48, '공격력', 7, 10)
    stat_row(c, dx + 72, dy + 58, '공격 속도', 1.6, 1.6)
    rules(c, dx + 8, dy + 76)
    c.text(dx + 8, dy + 98, '마음에 들면: 장비 상인에게서 사거나 브람의 장비 의뢰(2장 묶음)로', 5.4, GOLD_HI)
    button(c, dx + 8, dy + 124, dx + 150, dy + 146, '이것으로 빌리기', 'p', 7.0)
    button(c, dx + 156, dy + 124, dx + dw - 8, dy + 146, '추천으로 (닫으면 이것)', 'n', 6.2)
    caption(c, 16, H - 66, '가 · 대여 진열대', [
        '· 장비 의뢰의 진열대와 같은 짜임 — 직업마다 한 줄, 내 직업 줄이 위 · 금빛. 누르면 오른쪽에 능력치(지금 장비와 ▲▼)와 대여 규칙',
        '· 장점: 열 개를 한눈에, 의뢰 화면과 손에 익은 모양이 같음 / 단점: 칸이 작음 (마우스를 올리면 툴팁)',
        '· 그냥 닫으면 지금처럼 내 직업 추천 장비를 빌려줌'])
    return c.im.convert('RGB')


# ---------------------------------------------------------------- 나 · 직업 다섯 칸

def img_jobs():
    W, H = 640, 372
    c = sheet(W, H, '대여 장비 고르기 · 시안 나 — 직업 다섯 칸',
              '직업마다 세로 칸 하나, 칸마다 장비 카드 두 장. 내 직업 칸이 앞으로 나와 있고 다른 직업 장비도 고를 수 있음')
    x, y, w, h = 14, 48, 612, 250
    forge_bg(c, x, y, w, h, seed=43, blur=3.2, k=.36)
    head(c, x + 14, y + 4, w)
    cw = 112
    for i, (job, its) in enumerate(JOBS):
        cx = x + 14 + i * (cw + 4)
        mine = job == '검사'
        top = y + 38 - (4 if mine else 0)
        c.rect(cx, top, cx + cw, y + 206, fill=((52, 38, 22) if mine else (34, 25, 16)) + (240,), r=2)
        c.rect(cx, top, cx + cw, y + 206, outline=(GOLD_HI if mine else GOLD_LO) + (255,), width=1.0 if mine else .5, r=2)
        c.text(cx + cw / 2, top + 5, job + ('  · 내 직업' if mine else ''), 7.0, GOLD_HI if mine else CREAM, bold=True, anchor='ma')
        for k, it in enumerate(its):
            name, kind, col, stat, mark = it
            ky = top + 18 + k * 74
            sel = name == '아스널 장검'
            c.rect(cx + 6, ky, cx + cw - 6, ky + 70, fill=((96, 70, 34) if sel else (44, 32, 20)) + (255,), r=1.5)
            c.rect(cx + 6, ky, cx + cw - 6, ky + 70, outline=(GOLD_HI if sel else GOLD_LO) + (255,), width=.9 if sel else .4, r=1.5)
            icon(c, cx + cw / 2 - 16, ky + 5, 32, kind, col)
            c.text(cx + cw / 2, ky + 40, name, 6.4, CREAM, bold=True, anchor='ma')
            c.text(cx + cw / 2, ky + 50, stat, 5.0, GOLD_HI, anchor='ma')
            if mark == 'rec':
                c.rect(cx + cw / 2 - 16, ky + 59, cx + cw / 2 + 16, ky + 66, fill=(70, 140, 80, 255), r=1)
                c.text(cx + cw / 2, ky + 59.4, '추천', 4.8, CREAM, anchor='ma', shadow=False)
    rules(c, x + 16, y + 214)
    button(c, x + w - 170, y + 218, x + w - 14, y + 240, '아스널 장검 빌리기', 'p', 7.0)
    caption(c, 16, H - 66, '나 · 직업 다섯 칸', [
        '· 직업마다 세로 칸 — 내 직업 칸이 금테로 앞에. 카드가 커서 그림 · 이름 · 한 줄 능력치가 잘 보임',
        '· 장점: 「어느 직업 장비인지」가 바로 보임, 다른 직업 장비를 시험해 보기 쉬움 / 단점: 직업마다 후보가 셋 이상이면 칸이 길어짐',
        '· 지금 장비와 견주는 ▲▼ 는 카드에 마우스를 올리면 툴팁으로'])
    return c.im.convert('RGB')


# ---------------------------------------------------------------- 다 · 퀘스트 받는 대화 안에서

def img_talk():
    W, H = 640, 372
    c = sheet(W, H, '대여 장비 고르기 · 시안 다 — 퀘스트를 받는 대화 안에서',
              '퀘스트를 받는 대화 상자(지금의 대화 창) 아래에 선택지로 장비를 늘어놓음. 새 창 없이 말 한마디로 고름')
    x, y, w, h = 14, 48, 612, 250
    forge_bg(c, x, y, w, h, seed=45, blur=4.0, k=.40)
    bx, by, bw, bh = x + 40, y + 96, w - 80, 146
    c.rect(bx, by, bx + bw, by + bh, fill=(24, 17, 11, 236), r=2)
    c.rect(bx, by, bx + bw, by + bh, outline=GOLD_LO + (255,), width=.6, r=2)
    c.text(bx + 10, by + 6, '탐험대장 로란', 8, GOLD_HI, bold=True)
    c.text(bx + 10, by + 20, '「위더를 맞으러 간다면 맨손으론 안 된다. 무기고에서 하나 골라 가라. 일이 끝나면 돌려놓고.」', 6.2, CREAM)
    opts = [('아스널 장검', 'sword', (220, 200, 150), '검 · 공격 10', '검사 추천'),
            ('보리얼 블레이드', 'sword', (150, 210, 255), '검 · 공격 9 · 얼음', ''),
            ('아스널 양날 도끼', 'axe', (200, 170, 120), '도끼 · 공격 12', ''),
            ('아스널 방패', 'helm', (190, 170, 130), '방패 · 방어 +2', ''),
            ('루비 중쇠뇌', 'bow', (230, 70, 80), '쇠뇌 · 원거리', ''),
            ('파이리움 지팡이', 'staff', (255, 140, 60), '지팡이 · 주문력 +15%', '')]
    for i, (name, kind, col, stat, tag) in enumerate(opts):
        col_x = bx + 12 + (i % 2) * (bw / 2 - 6)
        ry = by + 36 + (i // 2) * 20
        sel = i == 0
        c.rect(col_x - 4, ry - 2, col_x + bw / 2 - 20, ry + 15, fill=((96, 70, 34) if sel else (40, 29, 18)) + (255,), r=1)
        icon(c, col_x, ry, 13, kind, col)
        c.text(col_x + 18, ry + 2, ('▶ ' if sel else '') + name, 6.6, CREAM, bold=sel)
        c.text(col_x + 100, ry + 2.6, stat, 5.4, GOLD_HI)
        if tag:
            c.rect(col_x + 180, ry + 1, col_x + 214, ry + 10, fill=(70, 140, 80, 255), r=1)
            c.text(col_x + 197, ry + 1.6, tag, 4.8, CREAM, anchor='ma', shadow=False)
    c.text(bx + 12, by + 98, '… 다른 후보 4개 (◀ ▶)', 5.6, DIM)
    rules(c, bx + 12, by + 112)
    button(c, bx + bw - 120, by + bh - 24, bx + bw - 12, by + bh - 8, '이것으로 · 받기', 'p', 6.6)
    caption(c, 16, H - 66, '다 · 퀘스트를 받는 대화 안에서', [
        '· 새 창 없이 퀘스트를 주는 사람의 말과 함께 — 「무기고에서 하나 골라 가게」. 선택지 한 줄에 그림 · 이름 · 한 줄 능력치',
        '· 장점: 흐름이 끊기지 않음, 이야기 속 장면 같음 / 단점: 한 번에 여섯 줄 — 후보가 많으면 넘겨야 함, 자세한 견주기는 툴팁으로',
        '· 받은 뒤 바꾸기는 그 사람에게 다시 말을 걸어서 (고른 답에 따라)'])
    return c.im.convert('RGB')


if __name__ == '__main__':
    os.makedirs(OUT, exist_ok=True)
    for name, fn in (('l1_1_shelf', img_shelf), ('l1_2_jobs', img_jobs), ('l1_3_talk', img_talk)):
        im = fn(); im.save(os.path.join(OUT, name + '.png')); print(name, im.size)
