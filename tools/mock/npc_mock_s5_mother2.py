"""창 앞의 사람 새 시안 (12-12 아침 「창 밖의 사람 모습은 새로 추천해줘」, 고르기용).
python3 tools/mock/npc_mock_s5_mother2.py [나가는 폴더] → npc_looks_s5_mother_2.png
인물 함수는 npc_mock.py 의 mother2_a~d (게임 모습도 거기서 뽑음). 고르신 것을 window_mother() 로 돌린다.
위 줄: 낮의 앞모습 (오른쪽 위 작은 그림은 뒷모습) / 아래 줄: 밤에 마을에서 12칸쯤 떨어져 서 있을 때.
"""
import importlib.util, os, sys
from PIL import Image, ImageDraw, ImageEnhance

here = os.path.dirname(os.path.abspath(__file__))
spec = importlib.util.spec_from_file_location('npc_mock', os.path.join(here, 'npc_mock.py'))
m = importlib.util.module_from_spec(spec); spec.loader.exec_module(m)
spec2 = importlib.util.spec_from_file_location('v2', os.path.join(here, 'npc_mock_s5_v2.py'))
v2 = importlib.util.module_from_spec(spec2); spec2.loader.exec_module(v2)


def night(fig, w, h):
    """밤의 먼발치: 작게 그리고 어둡고 푸르게, 짙은 밤하늘 위에."""
    r = m.render(fig, 300, 380, S=7.6).resize((int(300 * .55), int(380 * .55)), Image.LANCZOS)
    px = r.load()
    for y in range(r.size[1]):
        for x in range(r.size[0]):
            cr, cg, cb, ca = px[x, y]
            if ca: px[x, y] = (int(cr * .34 + 6), int(cg * .38 + 10), int(cb * .48 + 22), ca)
    bg = Image.new('RGBA', (w, h), (18, 22, 38, 255)); d = ImageDraw.Draw(bg)
    d.rectangle([0, h - 46, w, h], fill=(26, 30, 34)); d.rectangle([12, 18, 56, 74], fill=(214, 168, 80)); d.rectangle([32, 18, 36, 74], fill=(60, 44, 30)); d.rectangle([12, 44, 56, 48], fill=(60, 44, 30))   # 숙소 창 (불빛)
    for sx, sy in ((90, 20), (150, 34), (230, 16), (270, 52), (200, 60)): d.point((sx, sy), fill=(200, 210, 230))
    bg.paste(r, ((w - r.size[0]) // 2 + 30, h - 46 - r.size[1] + 18), r)
    return bg


def main(out):
    os.makedirs(out, exist_ok=True)
    cells = [('지금 · 곶의 어부 아낙 (나)', '바랜 쪽빛 긴 옷 · 머릿수건,\n앞치마 · 풀어 내린 머리', m.mother_b(), False),
             ('1 · 숄과 등불', '손뜨개 숄 · 흰 가닥 섞인 긴 머리,\n맨발 · 손에 낮게 든 작은 등불', m.mother2_a(), True),
             ('2 · 비옷 두건', '깊이 쓴 기름 비옷 두건,\n그늘진 얼굴 · 가슴에 모은 두 손', m.mother2_b(), False),
             ('3 · 안개처럼 바랜', '잿빛 물빛으로만 바랜 모습,\n눈을 덮은 머리 · 해진 치맛단', m.mother2_c(), False),
             ('4 · 그 시절 그대로', '살아 있던 스무 해 전 모습,\n머릿수건 · 앞치마 · 옅은 웃음', m.mother2_d(), False)]
    p = os.path.join(out, 'npc_looks_s5_mother_2.png')
    v2.sheet(p, '창 앞의 사람 새 모습 시안', '내리깐 눈 · 빛 없는 눈동자 · 소리 없이 흥얼거리는 입 — 하나 골라 주세요 (테두리 = 추천)',
             [('곶 끝 집의 어머니 — 1장부터 밤마다 창밖에 서서 그 가락을 흘리던 사람', cells)],
             foot='고르신 모습은 종장의 밤길 동행에, 그리고 마을 창밖에 서는 모습 (지금은 좀비 머리에 가죽 옷) 에도 똑같이 입힙니다.\n'
                  '긴 치마라 걸을 때 다리가 움직이지 않습니다 — 밤에만 나타나 미끄러지듯 걷는 사람이라 일부러 둡니다. 4 는 시들지 않은 모습이라 창밖의 오싹함은 덜합니다.')
    im = Image.open(p).convert('RGB'); W = im.size[0]; cw = W // 5; nh = 250
    full = Image.new('RGB', (W, im.size[1] + nh + 60), m.BG); full.paste(im, (0, 0)); d = ImageDraw.Draw(full)
    d.text((24, im.size[1] + 8), '밤에 마을에서 — 숙소 창밖 12칸쯤 떨어져 서 있을 때', font=m.font(24, True), fill=m.INK)
    for i, (name, note, fig, rec) in enumerate(cells):
        n = night(fig, cw - 16, nh); full.paste(n, (i * cw + 8, im.size[1] + 48), n)
    full.save(p); print(p, full.size)


if __name__ == '__main__':
    main(sys.argv[1] if len(sys.argv) > 1 else '/tmp/npc_looks_s5')
