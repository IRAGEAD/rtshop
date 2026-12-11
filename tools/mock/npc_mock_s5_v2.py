"""니코 · 레아 새 모습 시안 (12-11 저녁 「니코와 레아의 모습은 새로 추천해줘」, 고르기용).
python3 tools/mock/npc_mock_s5_v2.py [나가는 폴더]  →  npc_looks_s5_nico_lea_2.png (시안) · npc_looks_s5_nico_lea_2_pair.png (추천 둘 · 다른 사람들 곁에)
인물 함수는 npc_mock.py 의 nico2_a~d · lea2_a~d (게임 모습도 거기서 뽑음). 고르신 것을 nico() · lea() 로 돌린다.
"""
import importlib.util, os, sys
from PIL import Image, ImageDraw

here = os.path.dirname(os.path.abspath(__file__))
spec = importlib.util.spec_from_file_location('npc_mock', os.path.join(here, 'npc_mock.py'))
m = importlib.util.module_from_spec(spec); spec.loader.exec_module(m)


def back(g):
    """뒷모습: 칸을 y 축으로 반 바퀴 돌린다 (그리는 쪽은 늘 앞 · 오른쪽 · 위 면만 그리므로)."""
    o = m.Fig(); o.v = {(-x - 1, y, -z - 1): c for (x, y, z), c in g.v.items()}; return o


def sheet(path, title, sub, rows, cw=320, ch=400, tag_h=118, foot=None, inset=True):
    """rows: [(줄 이름, [(이름, 설명, 인물, 추천?), …]), …] — 칸마다 앞모습 + 오른쪽 위에 작은 뒷모습."""
    cols = max(len(r[1]) for r in rows); W = cols * cw; top = 150; lab = 46
    H = top + len(rows) * (lab + ch + tag_h) + (64 if foot else 20)
    im = Image.new('RGB', (W, H), m.BG); d = ImageDraw.Draw(im)
    d.rectangle([0, 0, W, 104], fill=(92, 64, 42)); d.text((30, 20), title, font=m.font(40, True), fill=(250, 240, 214)); d.text((32, 112), sub, font=m.font(22), fill=m.SUB)
    y0 = top
    for label, cells in rows:
        d.text((24, y0 + 6), label, font=m.font(26, True), fill=m.INK); y0 += lab
        for i, (name, note, fig, rec) in enumerate(cells):
            x = i * cw
            d.rounded_rectangle([x + 8, y0 + 6, x + cw - 8, y0 + ch + tag_h - 8], 14, fill=(252, 244, 222) if rec else (248, 241, 224),
                                outline=(196, 126, 60) if rec else m.LINE, width=4 if rec else 2)
            r = m.render(fig, cw, ch, S=7.6); im.paste(r, (x, y0 + 10), r)
            if inset:
                b = m.render(back(fig), 300, 380, S=7.6).resize((112, 142), Image.LANCZOS); im.paste(b, (x + cw - 120, y0 + 14), b)
                d.text((x + cw - 64, y0 + 160), '뒤', font=m.font(15), fill=m.SUB, anchor='ma')
            d.text((x + cw / 2, y0 + ch + 4), name, font=m.font(25, True), fill=(150, 80, 30) if rec else m.INK, anchor='ma')
            for j, ln in enumerate(m.wrap(d, note, m.font(18), cw - 40)[:3]): d.text((x + cw / 2, y0 + ch + 40 + j * 24), ln, font=m.font(18), fill=m.SUB, anchor='ma')
        y0 += ch + tag_h
    if foot:
        for j, ln in enumerate(foot.split('\n')): d.text((30, H - 56 + j * 26), ln, font=m.font(19), fill=m.SUB)
    im.save(path); print(path, im.size)


def main(out):
    os.makedirs(out, exist_ok=True)
    sheet(os.path.join(out, 'npc_looks_s5_nico_lea_2.png'), '니코 · 레아 새 모습 시안',
          '다섯 장에 걸쳐 드러난 이야기를 겉모습에 하나씩 숨겼습니다 — 하나씩 골라 주세요 (테두리 = 추천)', [
              ('친구 니코 — 잘 웃고 많이 먹고, 소금 곶 고아원에서 주인공과 함께 자람', [
                  ('지금 · 부둣가 아이', '줄무늬 셔츠 · 붉은 목수건,\n빵이 삐죽 나온 봇짐', m.nico_a(), False),
                  ('1 · 소금 곶의 외출복', '청록 세일러 깃 · 겨자색 목수건,\n가슴에 원장님이 단 이름표 · 빵', m.nico2_a(), True),
                  ('2 · 조사대 막내', '모래색 조사대 상의 · 붉은 완장,\n소매의 분필 셈 줄 · 셈 매듭 끈', m.nico2_b(), False),
                  ('3 · 덧댄 더플코트', '품이 큰 겨자색 코트 · 덧댄 천,\n주머니의 편지 다발 · 바가지 머리', m.nico2_c(), False),
                  ('4 · 누빈 조끼', '산딸기빛 누빔 조끼 · 두건 웃옷,\n끈으로 이은 벙어리장갑', m.nico2_d(), False)]),
              ('라이벌 레아 — 말이 짧고 늘 한 걸음 앞, 옛 수도회 전령 기사의 손녀', [
                  ('지금 · 단정한 수석', '남색 외투 · 높이 묶은 머리,\n가는 검 · 흰 장갑', m.lea_a(), False),
                  ('1 · 전령 기사의 외투', '할아버지 외투를 줄인 상의,\n문장을 떼어 낸 자리 · 봉한 편지통', m.lea2_a(), True),
                  ('2 · 유적 조사원', '조사 조끼의 붓 · 도기 조각 주머니,\n무릎 덧댐 · 연필을 꽂은 머리', m.lea2_b(), False),
                  ('3 · 수석의 예복', '까만 예복 · 금빛 견장 끈,\n천으로 감춘 문장 · 붉은 기사단 명부', m.lea2_c(), False),
                  ('4 · 먼저 와 있는 사람', '두건 쓴 어깨 망토 · 날개 걸쇠,\n3장 부두 맨 뒷줄에 서 있던 그 차림', m.lea2_d(), False)])],
          foot='모두 지금 NPC 와 같은 「사람 몸 + 입체 장식」 방식, 이사벨처럼 큰 눈. 새 시안은 모두 걸을 때 다리가 움직입니다 (지금 레아는 긴 외투라 다리가 멈춘 채 걷습니다).\n'
               '칸마다 오른쪽 위 작은 그림은 뒷모습 — 고르신 모습이 마을 · 동행 장면 · 대화 창에 그대로 나옵니다.')
    # 추천 둘: 앞 · 뒤 크게 + 다른 주요 인물 곁에
    K = dict(S=7.6)
    W, top = 6 * 260, 150
    im = Image.new('RGB', (W, top + 470 + 46 + 420 + 60), m.BG); d = ImageDraw.Draw(im)
    d.rectangle([0, 0, W, 104], fill=(92, 64, 42)); d.text((30, 20), '추천 둘 — 니코 1 · 레아 1', font=m.font(40, True), fill=(250, 240, 214))
    d.text((32, 112), '앞 · 뒤 크게, 그리고 이야기의 다른 사람들 곁에 세운 모습', font=m.font(22), fill=m.SUB)
    n, l = m.nico2_a(), m.lea2_a()
    big = [('니코 1 앞', n, False), ('니코 1 뒤', n, True), ('레아 1 앞', l, False), ('레아 1 뒤', l, True)]
    for i, (name, fig, bk) in enumerate(big):
        x = i * (W // 4); r = m.render(back(fig) if bk else fig, W // 4, 430, S=9.6, foot=40); im.paste(r, (x, top), r)
        d.text((x + W // 8, top + 432), name, font=m.font(24, True), fill=m.INK, anchor='ma')
    notes = ['가슴의 이름표 = 1장에서 지워졌다 다시 적힌 이름', '세일러 깃은 등까지 네모로 (흰 줄 둘)', '떼어 낸 문장 자리 (3장의 뒤집어 둔 돌판처럼)', '봉한 편지통 = 종장 폭풍의 눈에서 여는 편지']
    y1 = top + 470
    for i, t in enumerate(notes): d.text((i * (W // 4) + W // 8, y1 - 6), t, font=m.font(17), fill=m.SUB, anchor='ma')
    y1 += 46
    d.text((24, y1), '마을에서 나란히', font=m.font(24, True), fill=m.INK)
    line = [('니코 1', n), ('레아 1', l), ('기록관 이사벨', m.isabel()), ('탐험대장 로란', m.roran()), ('어부 오스카', m.oscar()), ('장로 에르윈', m.erwin())]
    for i, (name, fig) in enumerate(line):
        r = m.render(fig, 260, 360, **K); im.paste(r, (i * 260, y1 + 30), r)
        d.text((i * 260 + 130, y1 + 392), name, font=m.font(22, True), fill=(150, 80, 30) if i < 2 else m.INK, anchor='ma')
    p = os.path.join(out, 'npc_looks_s5_nico_lea_2_pair.png'); im.save(p); print(p, im.size)


if __name__ == '__main__':
    main(sys.argv[1] if len(sys.argv) > 1 else '/tmp/npc_looks_s5')
