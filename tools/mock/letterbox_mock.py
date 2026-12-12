#!/usr/bin/env python3
"""4.9.5 시안 (사용자 12-12 14:50 「상호작용 시 화면 위아래에 나오는 검은 띠를 투명도를 조절하든가 해서 자연스럽게 해줘」):
대화 카메라 연출의 위 띠 · 아래 자막 띠 — 가 지금 · 나 반투명 + 부드러운 끝 (추천) · 다 위 띠 없이 아래만 그라데이션 · 라 얇은 반투명 띠.
바탕은 CI 의 Photon 대화 카메라 사진 (방 안), NPC 는 니코의 모습.
python3 tools/mock/letterbox_mock.py <158_photon_talkcam.png> → docs/design/letterbox/letterbox_options.png
"""
import os
import sys

from PIL import Image, ImageDraw, ImageFilter

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import npc_mock as m  # noqa: E402

OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', '..', 'docs', 'design', 'letterbox')
W, H = 1280, 720
NAME, LINE = "니코", "기억나? 소금 곶에서 처음 배를 탔을 때, 너 멀미해서 돛대만 붙잡고 있었잖아."


def base(shot):
    im = Image.open(shot).convert('RGB')
    w = im.crop((300, 62, 1000, 433))
    w = w.resize((int(w.width * H / w.height), H), Image.NEAREST)
    x0 = (w.width - W) // 2
    b = w.crop((x0, 0, x0 + W, H)).convert('RGBA')
    fig = m.render(m.nico(), 300, 380, S=7.6)
    fig = fig.resize((int(fig.width * 2.6), int(fig.height * 2.6)), Image.LANCZOS)
    b.alpha_composite(fig, (W // 2 - fig.width // 2 + 40, -150))
    return b


def ui_text(d, band_top, shadow=False):
    f_name, f_line, f_small = m.font(26, True), m.font(25), m.font(17)
    def txt(xy, s, f, fill, anchor='la'):
        if shadow:
            d.text((xy[0] + 2, xy[1] + 2), s, font=f, fill=(0, 0, 0, 170), anchor=anchor)
        d.text(xy, s, font=f, fill=fill, anchor=anchor)
    txt((W / 2, band_top + 18), NAME, f_name, (232, 200, 120, 255), 'ma')
    txt((W / 2, band_top + 78), LINE, f_line, (246, 240, 230, 255), 'ma')
    for i, lab in enumerate(["◌ 연출: 자동", "♪ 넘길 때만", "[H] 대화 내역"]):
        x = W - 380 + i * 122
        d.rectangle([x, band_top + 16, x + 112, band_top + 44], fill=(40, 30, 20, 200))
        d.line([(x, band_top + 16), (x + 112, band_top + 16)], fill=(199, 162, 90, 255), width=2)
        d.text((x + 56, band_top + 21), lab, font=m.font(14), fill=(232, 220, 196, 255), anchor='ma')
    txt((60, H - 40), "1 / 1", f_small, (180, 170, 160, 255))
    txt((W - 60, H - 40), "클릭 · 스페이스: 다음 · H: 대화 내역", f_small, (190, 180, 168, 255), 'ra')


def grad(img, box, a0, a1, color=(0, 0, 0)):
    x0, y0, x1, y1 = box
    layer = Image.new('RGBA', img.size, (0, 0, 0, 0))
    d = ImageDraw.Draw(layer)
    for y in range(y0, y1):
        t = (y - y0) / max(1, (y1 - y0 - 1))
        d.line([(x0, y), (x1, y)], fill=color + (int(a0 + (a1 - a0) * t),))
    img.alpha_composite(layer)


def flat(img, box, a):
    layer = Image.new('RGBA', img.size, (0, 0, 0, 0))
    ImageDraw.Draw(layer).rectangle(box, fill=(0, 0, 0, a))
    img.alpha_composite(layer)


def now(shot):
    """가 · 지금: 위 띠 95% 검정, 아래 자막 띠 95% 검정 + 화면 아래 절반 어둡게."""
    im = base(shot)
    grad(im, (0, H // 2, W, H), 0, 160)
    top = int(H * 0.085)
    flat(im, (0, 0, W, top), 242)
    band = int(H * 0.60)
    flat(im, (0, band, W, H), 242)
    ui_text(ImageDraw.Draw(im), band)
    return im


def soft(shot):
    """나 · 반투명 + 부드러운 끝 (추천): 위는 55% 에서 아래로 사라지는 띠, 아래는 위가 투명하고 글자 쪽이 75% 인 그라데이션. 글자에 옅은 그림자."""
    im = base(shot)
    top = int(H * 0.085)
    grad(im, (0, 0, W, top), 150, 120)
    grad(im, (0, top, W, top + 26), 120, 0)
    band = int(H * 0.60)
    grad(im, (0, band - 70, W, band + 10), 0, 140)
    grad(im, (0, band + 10, W, H), 140, 196)
    ui_text(ImageDraw.Draw(im), band, shadow=True)
    return im


def bottom_only(shot):
    """다 · 위 띠 없이: 아래 글자 뒤만 부드러운 그라데이션 (최대 65%)."""
    im = base(shot)
    band = int(H * 0.60)
    grad(im, (0, band - 110, W, band + 30), 0, 120)
    grad(im, (0, band + 30, W, H), 120, 166)
    ui_text(ImageDraw.Draw(im), band, shadow=True)
    return im


def thin(shot):
    """라 · 얇은 반투명 띠: 위 띠를 반으로 · 60%, 아래 띠 60% (끝은 곧게)."""
    im = base(shot)
    top = int(H * 0.045)
    flat(im, (0, 0, W, top), 150)
    band = int(H * 0.62)
    flat(im, (0, band, W, H), 156)
    ui_text(ImageDraw.Draw(im), band, shadow=True)
    return im


def sheet(shot):
    os.makedirs(OUT, exist_ok=True)
    opts = [("가 · 지금 (비교)", "위 띠 · 아래 띠 모두 거의 불투명한 검정 (95%) — 화면의 40% 가 가려짐.", now(shot), False),
            ("나 · 반투명 + 부드러운 끝 (추천)", "위 띠는 반투명 (약 55%) 이고 아래로 사라짐, 아래 띠는 위쪽이 투명하고 글자 쪽만 어둡게 (최대 약 75%). 글자에 옅은 그림자 — 세계가 비쳐 보이면서 글은 또렷.", soft(shot), True),
            ("다 · 위 띠 없이 아래만", "위 띠를 없애고, 아래 글자 뒤에만 부드러운 그라데이션 (최대 약 65%). 가장 가볍지만 영화 같은 느낌은 줄어듦.", bottom_only(shot), False),
            ("라 · 얇은 반투명 띠", "띠의 모양은 그대로 두고 위 띠를 반으로 · 둘 다 약 60% 반투명. 끝은 지금처럼 곧음.", thin(shot), False)]
    sw, sh = 1120, 630
    top, cap = 150, 120
    SW = sw + 80
    SH = top + len(opts) * (sh + cap + 40) + 40
    im = Image.new('RGB', (SW, SH), m.BG)
    d = ImageDraw.Draw(im)
    d.rectangle([0, 0, SW, 104], fill=(92, 64, 42))
    d.text((30, 20), "대화 연출의 검은 띠 — 시안", font=m.font(40, True), fill=(250, 240, 214))
    d.text((32, 112), "곁의 NPC 와 이야기할 때 (대화 카메라) 의 위 띠 · 아래 자막 띠 — 바탕은 Photon 셰이더의 실제 화면", font=m.font(22), fill=m.SUB)
    y = top
    for name, note, shot_im, rec in opts:
        d.rounded_rectangle([24, y, SW - 24, y + sh + cap + 16], 16, fill=(252, 244, 222) if rec else (248, 241, 224), outline=(196, 126, 60) if rec else m.LINE, width=5 if rec else 2)
        im.paste(shot_im.convert('RGB').resize((sw, sh), Image.LANCZOS), (40, y + 16))
        d.text((44, y + sh + 28), name, font=m.font(28, True), fill=(150, 80, 30) if rec else m.INK)
        yy = y + sh + 70
        for ln in m.wrap(d, note, m.font(19), SW - 100):
            d.text((44, yy), ln, font=m.font(19), fill=m.SUB)
            yy += 25
        y += sh + cap + 40
    path = os.path.join(OUT, 'letterbox_options.png')
    im.save(path)
    print(path, im.size)


if __name__ == '__main__':
    sheet(sys.argv[1] if len(sys.argv) > 1 else '/home/claude/shots/158_photon_talkcam.png')
