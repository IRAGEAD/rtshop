#!/usr/bin/env python3
"""4.9.5 시안 (사용자 12-12 14:22 「이미 1장을 진행한 사람들이 나중에 니코나 힐데 등이 나올 때 혼동하지 않도록 요약이나 설명 등으로 변경된 스토리를 알려 주면」):
바뀐 이야기를 알려 주는 방식 세 가지 — 가 「지난 이야기」 책 · 나 「다시 쓴 연대기」 화면 (추천) · 다 이사벨이 들려주는 정리 (대화 장면).
python3 tools/mock/recap_mock.py → docs/design/recap/recap_options.png
"""
import os
import sys

from PIL import Image, ImageDraw, ImageFilter

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import npc_mock as m  # noqa: E402

OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', '..', 'docs', 'design', 'recap')
W, H = 1280, 720
CREAM, PAPER, BROWN, GOLD, DARK = (246, 236, 212), (250, 243, 226), (92, 64, 42), (196, 150, 70), (34, 26, 20)


def world():
    """게임 화면 뒤 (흐린 마을 저녁)."""
    im = Image.new('RGB', (W, H), (120, 150, 190))
    d = ImageDraw.Draw(im)
    for y in range(H):
        t = y / H
        d.line([(0, y), (W, y)], fill=(int(150 - 60 * t), int(170 - 70 * t), int(205 - 90 * t)))
    for i, (x, w, h) in enumerate([(40, 220, 260), (300, 180, 320), (520, 260, 240), (820, 200, 300), (1060, 220, 270)]):
        d.rectangle([x, H - h, x + w, H], fill=(70 + i * 6, 58 + i * 4, 52))
        d.polygon([(x - 10, H - h), (x + w / 2, H - h - 70), (x + w + 10, H - h)], fill=(96, 52, 40))
        for wx in range(x + 24, x + w - 20, 56):
            d.rectangle([wx, H - h + 50, wx + 22, H - h + 84], fill=(240, 196, 110))
    d.rectangle([0, H - 60, W, H], fill=(60, 70, 52))
    return im.filter(ImageFilter.GaussianBlur(6))


def portrait(fig, w, h):
    r = m.render(fig, 300, 380, S=7.6)
    return r.resize((w, h), Image.LANCZOS)


def paste_center(im, r, cx, top):
    im.paste(r, (int(cx - r.width / 2), int(top)), r)


def text_block(d, x, y, text, f, w, fill, gap=8):
    for ln in m.wrap(d, text, f, w):
        d.text((x, y), ln, font=f, fill=fill)
        y += f.size + gap
    return y


NICO_NOTE = "바다 건너 소금 곶 고아원에서 너와 함께 자란 친구. 잘 웃고 많이 먹고, 지도를 거꾸로 본다. 네가 조사대에 지원하자 따라서 지원했다."
HILDE_NOTE = "같은 배를 타고 온 조사대 수석. 말이 짧고 늘 한 걸음 앞서 있다. 몰락한 기사 집안 — 할아버지가 옛 수도회 기사였다는 것만 말한다."
CH1 = ("폭풍의 눈이 배를 한 바퀴 돌던 날, 너는 니코 · 힐데와 같은 배로 베스탈리아에 왔다. 힐데는 유적과 피라미드에 늘 먼저 가 있었고, "
       "요새에 혼자 들어갔다가 검은 해골에게 베여 갇혔을 때 네가 해독제를 들고 데리고 나왔다. 위더를 잠재운 뒤 마을 사람들이 니코를 잊어 갔고, "
       "너는 이사벨과 함께 니코의 기억을 골라 재의 잉크로 그 이름을 다시 적었다.")


def option_a():
    """가 · 「지난 이야기」 책: 접속하면 한 번 가방에 들어오는 읽을거리 (펼친 두 쪽)."""
    im = world()
    d = ImageDraw.Draw(im, 'RGBA')
    d.rectangle([0, 0, W, H], fill=(0, 0, 0, 120))
    bx, by, bw, bh = 150, 70, 980, 580
    d.rounded_rectangle([bx - 14, by - 14, bx + bw + 14, by + bh + 14], 16, fill=(110, 70, 40))
    d.rectangle([bx, by, bx + bw // 2 - 4, by + bh], fill=PAPER)
    d.rectangle([bx + bw // 2 + 4, by, bx + bw, by + bh], fill=PAPER)
    d.line([(bx + bw // 2, by), (bx + bw // 2, by + bh)], fill=(150, 110, 70), width=6)
    # 왼쪽 쪽: 장 요약
    lx = bx + 40
    d.text((lx, by + 34), "지난 이야기", font=m.font(30, True), fill=BROWN)
    d.text((lx, by + 76), "서장 · 1장 「잿불의 서약」", font=m.font(20, True), fill=(150, 90, 40))
    text_block(d, lx, by + 120, CH1, m.font(18), bw // 2 - 80, m.INK, gap=9)
    d.text((lx, by + bh - 44), "‹ 앞 쪽", font=m.font(16), fill=m.SUB)
    # 오른쪽 쪽: 인물
    rx = bx + bw // 2 + 40
    d.text((rx, by + 34), "같은 배로 온 두 사람", font=m.font(24, True), fill=BROWN)
    for i, (fig, name, note) in enumerate([(m.nico(), "니코 — 친구", NICO_NOTE), (m.lea(), "힐데 — 라이벌", HILDE_NOTE)]):
        y = by + 90 + i * 232
        p = portrait(fig, 130, 165)
        d.rounded_rectangle([rx - 6, y - 6, rx + 136, y + 170], 10, fill=(238, 226, 200))
        im.paste(p, (rx, y), p)
        d.text((rx + 156, y + 4), name, font=m.font(21, True), fill=m.INK)
        text_block(d, rx + 156, y + 40, note, m.font(16), bw // 2 - 220, m.SUB, gap=7)
    d.text((bx + bw - 120, by + bh - 44), "다음 쪽 ›", font=m.font(16), fill=m.SUB)
    d.text((W / 2, H - 34), "접속하면 한 번 「지난 이야기」 책이 가방에 들어옴 · 언제든 다시 읽기", font=m.font(17), fill=(240, 230, 210), anchor='ma')
    return im


def option_b():
    """나 · 「다시 쓴 연대기」 화면: 접속하면 한 번 뜨는 창 — 지나온 장만 열림, 만난 사람의 얼굴 카드 (추천)."""
    im = world()
    d = ImageDraw.Draw(im, 'RGBA')
    d.rectangle([0, 0, W, H], fill=(0, 0, 0, 110))
    px, py, pw, ph = 70, 50, 1140, 620
    d.rounded_rectangle([px, py, px + pw, py + ph], 14, fill=CREAM, outline=(176, 132, 74), width=3)
    d.rectangle([px, py, px + pw, py + 70], fill=BROWN)
    d.text((px + 30, py + 16), "다시 쓴 연대기 — 이야기가 새로 쓰였습니다", font=m.font(28, True), fill=(250, 240, 214))
    d.text((px + pw - 30, py + 24), "닫기", font=m.font(20, True), fill=(250, 240, 214), anchor='ra')
    # 왼쪽: 장 목록
    lx = px + 24
    chs = [("서장 · 1장", "다시 씀 · 지나옴", True, True), ("2장", "다시 씀 · 지나옴", True, False), ("3장", "다시 씀 · 진행 중", True, False),
           ("4장", "아직 (가려 둠)", False, False), ("종장", "아직 (가려 둠)", False, False)]
    for i, (name, note, open_, sel) in enumerate(chs):
        y = py + 96 + i * 76
        d.rounded_rectangle([lx, y, lx + 220, y + 64], 10, fill=(232, 210, 168) if sel else ((242, 232, 210) if open_ else (226, 220, 206)),
                            outline=(196, 126, 60) if sel else m.LINE, width=3 if sel else 1)
        d.text((lx + 16, y + 8), name, font=m.font(21, True), fill=m.INK if open_ else (150, 140, 128))
        d.text((lx + 16, y + 38), note, font=m.font(15), fill=m.SUB if open_ else (160, 150, 138))
    # 가운데: 요약
    cx0 = px + 270
    d.text((cx0, py + 96), "서장 · 1장 「잿불의 서약」 — 바뀐 이야기", font=m.font(23, True), fill=BROWN)
    yy = text_block(d, cx0, py + 140, CH1, m.font(18), 470, m.INK, gap=10)
    d.rounded_rectangle([cx0, yy + 14, cx0 + 470, yy + 98], 10, fill=(240, 228, 204))
    text_block(d, cx0 + 16, yy + 24, "이전 판으로 진행한 기록은 그대로 이어집니다. 앞으로 니코 · 힐데가 대화와 동행에 나옵니다.", m.font(16), 440, m.SUB, gap=6)
    # 오른쪽: 얼굴 카드
    rx = px + 790
    d.text((rx, py + 96), "만난 사람", font=m.font(21, True), fill=BROWN)
    for i, (fig, name, sub, where, line) in enumerate([(m.nico(), "니코", "친구 · 소금 곶 고아원", "식당 앞", "함께 자란 친구. 잘 웃고 많이 먹고, 지도를 거꾸로 본다."),
                                                        (m.lea(), "힐데", "라이벌 · 조사대 수석", "부두 훈련장", "같은 배의 수석. 늘 한 걸음 앞서 있다. 몰락한 기사 집안.")]):
        y = py + 136 + i * 236
        d.rounded_rectangle([rx, y, rx + 326, y + 222], 12, fill=(250, 243, 226), outline=m.LINE, width=2)
        p = portrait(fig, 138, 175)
        im.paste(p, (rx + 8, y + 22), p)
        d.text((rx + 158, y + 22), name, font=m.font(26, True), fill=m.INK)
        d.text((rx + 158, y + 62), sub, font=m.font(16), fill=m.SUB)
        d.text((rx + 158, y + 92), "마을: " + where, font=m.font(16), fill=m.SUB)
        text_block(d, rx + 158, y + 124, line, m.font(15), 160, m.INK, gap=5)
    d.text((px + pw / 2, py + ph - 34), "지나온 장만 열림 (스포일러 없음) · 다시 보기: 안내서 → 「다시 쓴 연대기」", font=m.font(17), fill=m.SUB, anchor='ma')
    return im


def option_c():
    """다 · 이사벨이 들려주는 정리: 접속 알림 → 이사벨에게 말을 걸면 기록을 다시 정리해 들려주는 대화 장면 (만화 칸)."""
    im = world()
    d = ImageDraw.Draw(im, 'RGBA')
    top = int(H * 0.085)
    d.rectangle([0, 0, W, top], fill=(0, 0, 0, 242))
    band_y = int(H * 0.60)
    # 만화 칸 셋 (이사벨 · 니코 · 힐데), 말하는 칸이 크고 금빛 테
    cells = [(m.isabel(), "이사벨", False), (m.nico(), "니코", True), (m.lea(), "힐데", False)]
    cw = 300
    x0 = (W - cw * 3 - 40) // 2
    for i, (fig, name, speaking) in enumerate(cells):
        x = x0 + i * (cw + 20)
        y1, y2 = top + 16, band_y - 16
        d.rectangle([x, y1, x + cw, y2], fill=(52, 44, 40, 230) if speaking else (40, 34, 30, 230), outline=GOLD if speaking else (90, 80, 70), width=4 if speaking else 2)
        p = portrait(fig, 210 if speaking else 180, 266 if speaking else 228)
        if not speaking:
            p = Image.blend(p, Image.new('RGBA', p.size, (0, 0, 0, 0)), 0.0)
            dark = Image.new('RGBA', p.size, (0, 0, 0, 120))
            p = Image.alpha_composite(p, Image.composite(dark, Image.new('RGBA', p.size, (0, 0, 0, 0)), p.split()[3]))
        im.paste(p, (int(x + cw / 2 - p.width / 2), int(y2 - p.height + 6)), p)
        d.text((x + 12, y1 + 8), name, font=m.font(18, True), fill=(240, 220, 170) if speaking else (170, 160, 150))
    d.rectangle([0, band_y, W, H], fill=(8, 6, 6, 236))
    d.text((W / 2, band_y + 26), "니코", font=m.font(24, True), fill=(232, 196, 120), anchor='ma')
    text_block(d, 250, band_y + 74, "「나야, 니코! 소금 곶에서 같이 자랐잖아. 네가 조사대 간다길래 나도 따라왔지. …설마 그 배에서 내가 멀미한 것까지 기억나?」",
               m.font(21), W - 500, (240, 236, 228), gap=10)
    d.text((W - 60, H - 40), "클릭 · 스페이스: 다음", font=m.font(15), fill=(170, 160, 150), anchor='ra')
    d.text((60, H - 40), "2 / 9", font=m.font(15), fill=(170, 160, 150))
    d.rectangle([W - 540, 8, W - 20, top - 8], fill=(0, 0, 0, 0))
    d.text((W - 30, 14), "접속 알림 → 기록고의 이사벨에게 말을 걸면 시작", font=m.font(16), fill=(240, 230, 210), anchor='ra')
    return im


def sheet():
    os.makedirs(OUT, exist_ok=True)
    opts = [("가 · 「지난 이야기」 책", "접속하면 한 번 가방에 들어오는 읽을거리. 장마다 바뀐 줄거리 + 같은 배로 온 사람들의 얼굴과 소개. 아무 때나 다시 읽음.", option_a(), False),
            ("나 · 「다시 쓴 연대기」 화면 (추천)", "접속하면 한 번 뜨는 창. 지나온 장만 열려 스포일러가 없고, 장마다 바뀐 줄거리 + 만난 사람의 얼굴 카드. 안내서에서 다시 열기.", option_b(), True),
            ("다 · 이사벨이 들려주는 정리 (대화 장면)", "접속 알림 뒤 이사벨에게 말을 걸면, 기록을 다시 정리해 니코 · 힐데가 직접 자기를 소개하는 짧은 대화 (만화 칸). 이야기 속에서 자연스럽지만 한 번 지나면 대화 내역으로만.", option_c(), False)]
    sw, sh = 1120, 630
    top, cap = 150, 120
    SW = sw + 80
    SH = top + len(opts) * (sh + cap + 40) + 70
    im = Image.new('RGB', (SW, SH), m.BG)
    d = ImageDraw.Draw(im)
    d.rectangle([0, 0, SW, 104], fill=BROWN)
    d.text((30, 20), "바뀐 이야기 알려 주기 — 방식 시안", font=m.font(40, True), fill=(250, 240, 214))
    d.text((32, 112), "이야기를 다시 쓰기 (4.5.0 ~ 4.9.0) 전에 진행한 캐릭터에게 한 번 · 지나온 장만 · 니코 · 힐데 등 새로 생긴 인물 소개", font=m.font(22), fill=m.SUB)
    y = top
    for name, note, shot, rec in opts:
        d.rounded_rectangle([24, y, SW - 24, y + sh + cap + 16], 16, fill=(252, 244, 222) if rec else (248, 241, 224), outline=(196, 126, 60) if rec else m.LINE, width=5 if rec else 2)
        im.paste(shot.resize((sw, sh), Image.LANCZOS), (40, y + 16))
        d.text((44, y + sh + 28), name, font=m.font(28, True), fill=(150, 80, 30) if rec else m.INK)
        text_block(d, 44, y + sh + 70, note, m.font(19), SW - 100, m.SUB, gap=6)
        y += sh + cap + 40
    path = os.path.join(OUT, 'recap_options.png')
    im.save(path)
    print(path, im.size)


if __name__ == '__main__':
    sheet()
