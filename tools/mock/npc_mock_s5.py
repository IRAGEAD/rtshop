"""5단계 (서장 · 1장 다시 쓰기) 새 인물 모습 시안 — 같은 배로 온 친구 니코 · 라이벌 레아 (12-10 오후, 고르기용).
python3 tools/mock/npc_mock_s5.py [나가는 폴더]  →  npc_looks_s5_nico_lea.png
만드는 방식은 지금 NPC 와 같은 「시안 C (사람 몸 + 입체 장식)」. 고르신 것을 npc_mock.py 의 nico() · lea() 로 옮겨 gen_npc_looks.py 로 뽑는다.
"""
import importlib.util, os, sys

here = os.path.dirname(os.path.abspath(__file__))
spec = importlib.util.spec_from_file_location('npc_mock', os.path.join(here, 'npc_mock.py'))
m = importlib.util.module_from_spec(spec); spec.loader.exec_module(m)
nico_a, nico_b, nico_c, lea_a, lea_b, lea_c = m.nico_a, m.nico_b, m.nico_c, m.lea_a, m.lea_b, m.lea_c   # 인물 함수는 npc_mock.py 에 (게임 모습도 거기서 뽑음)
def main(out):
    os.makedirs(out, exist_ok=True); K = {}
    m.sheet(os.path.join(out, 'npc_looks_s5_nico_lea.png'), '5단계 새 인물 모습 시안 — 같은 배로 온 두 사람',
            '윗줄 친구 니코 (잘 웃고 많이 먹는 소꿉친구) · 아랫줄 라이벌 레아 (늘 한 걸음 앞선 수석) — 하나씩 골라 주세요', [
                ('니코 가 · 부둣가 아이', '남색 줄무늬 셔츠 · 걷은 바지,\n붉은 목수건 · 빵이 삐죽 나온 봇짐', nico_a(), K),
                ('니코 나 · 대충 입은 제복', '열어 둔 올리브 외투 (한쪽 소매 걷음),\n거꾸로 든 지도 · 헝클어진 금발', nico_b(), K),
                ('니코 다 · 뜨개 스웨터', '크림색 스웨터 · 노란 목도리,\n겨자색 털모자 · 편지 다발', nico_c(), K),
                ('레아 가 · 단정한 수석', '은빛 단의 남색 외투 · 높이 묶은 머리,\n허리의 가는 검 · 바랜 기사 문장', lea_a(), K),
                ('레아 나 · 은빛 흉갑', '가벼운 흉갑 · 바랜 붉은 망토,\n잿빛 단발 · 허리의 붓과 조각 주머니', lea_b(), K),
                ('레아 다 · 회색 여행 망토', '내린 두건 · 붉은빛 땋은 머리,\n등의 측량 막대 · 목에 건 반지', lea_c(), K)],
            foot='모두 지금 NPC 와 같은 「사람 몸 + 입체 장식」 방식 — 고르신 모습이 마을과 동행 장면에 그대로 나옵니다.')


if __name__ == '__main__':
    main(sys.argv[1] if len(sys.argv) > 1 else '/tmp/npc_looks_s5')
