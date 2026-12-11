"""5단계 종장 새 동행 모습 시안 — 창 앞의 사람 (곶 끝 집의 아라) (12-11 오후, 고르기용).
python3 tools/mock/npc_mock_s5_mother.py [나가는 폴더]  →  npc_looks_s5_mother.png
만드는 방식은 지금 NPC 와 같은 「시안 C (사람 몸 + 입체 장식)」. 고르신 것을 npc_mock.py 의 window_mother() 로 옮겨 gen_npc_looks.py 로 뽑는다.
"""
import importlib.util, os, sys

here = os.path.dirname(os.path.abspath(__file__))
spec = importlib.util.spec_from_file_location('npc_mock', os.path.join(here, 'npc_mock.py'))
m = importlib.util.module_from_spec(spec); spec.loader.exec_module(m)


def main(out):
    os.makedirs(out, exist_ok=True); K = {}
    m.sheet(os.path.join(out, 'npc_looks_s5_mother.png'), '종장 새 동행 모습 시안 — 창 앞의 사람',
            '곶의 밤, 곶 끝 집까지 함께 걷는 시든 사람 (곶 끝 집의 아라) — 하나 골라 주세요', [
                ('가 · 창 앞의 그 모습', '1장부터 창 앞에 서던 모습 그대로,\n푸르스름한 시든 얼굴 · 바랜 웃옷', m.mother_a(), K),
                ('나 · 곶의 어부 아낙 (추천)', '바랜 쪽빛 긴 옷 · 머릿수건,\n낚싯바늘과 물결을 수놓은 앞치마', m.mother_b(), K),
                ('다 · 바랜 그림자', '나와 같은 차림을 잿빛 · 물빛으로만,\n이름이 없는 사람처럼', m.mother_c(), K)],
            foot='동행으로만 나옵니다 (곶의 밤 한 번). 마을 창 앞에 서는 모습은 지금 그대로 — 이름을 찾은 뒤에는 더 오지 않습니다.')


if __name__ == '__main__':
    main(sys.argv[1] if len(sys.argv) > 1 else '/tmp/npc_looks_s5')
