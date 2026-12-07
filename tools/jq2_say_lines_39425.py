#!/usr/bin/env python3
"""3.94.25 JQ-2 (사용자 12-07 14:29 "키, 클릭이 없는 나머지 도움말은 자연스러운 대사 형식으로"):
직업 선행 퀘스트의 "[모드] …" 도움말 가운데 키 · 클릭이 없는 줄(어디서 사는지 · 무엇으로 만드는지)을 스승이 하는 말 "[모드:say] …" 로 바꾼다.

python3 tools/jq2_say_lines_39425.py     (한 번만 돌리는 도구 — 이미 바꾼 파일에는 바꿀 줄이 없어 그대로 둔다)
- job_quests.json 의 intro · progress 를 고친다: 말 → 모드가 있을 때만 하는 말([모드:say]) → 조작 도움말([모드], 키 · 클릭) 순서.
- 영어는 en_us.json 의 옛 번역에서 같은 줄을 바꿔 tools/story_lang/en2/p<번호>.py 로 적는다 (extract2 → build 까지 돌린다).
"""
import json, os, subprocess, sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
PATH = os.path.join(ROOT, 'src/main/resources/rtshop_defaults/quests/job_quests.json')
EN_US = os.path.join(ROOT, 'src/main/resources/rtshop_defaults/story_lang/en_us.json')
SL = os.path.join(ROOT, 'tools/story_lang')

# 옛 도움말 줄 → (새 대사 줄, 옛 영어 줄, 새 영어 줄)
LINES = [
    ("[epicfight] 철 태도도 직접 한 자루 만들어 납품하면 그 뒤로 장비 상인이 판다. 장검·대검·창처럼 무기마다 쓰는 기술이 다르니 이것저것 쥐어 봐라.",
     "[epicfight:say] 철 태도도 마찬가지다. 직접 한 자루 만들어 넘기면 그 뒤로는 장비 상인이 판다. 장검이든 대검이든 창이든 무기마다 쓰는 기술이 다르니, 이것저것 쥐어 보고 네 손에 맞는 것을 찾아라.",
     "[epicfight:say] The iron tachi is the same. Craft one yourself and hand it over, and from then on the Equipment Merchant sells it. Longsword, greatsword or spear, each weapon uses different skills, so try them all and find the one that fits your hand."),
    ("[rogues] 철 양날 도끼는 납품 없이 장비 상인에게서 바로 살 수 있다. 전사에게 딱 맞는 묵직한 무기지!",
     "[rogues:say] 참, 철 양날 도끼는 납품하지 않아도 장비 상인이 바로 내준다! 전사에게 딱 맞는 묵직한 놈이지!",
     "[rogues:say] Oh, and the iron double axe: the Equipment Merchant hands that one over right away, no delivery needed! A hefty brute that suits a warrior perfectly!"),
    ("[paladins] 철 카이트 방패는 납품 없이 장비 상인이 바로 판다. 성기사들이 쓰는 묵직한 방패다.",
     "[paladins:say] 철 카이트 방패라면 납품하지 않아도 장비 상인이 바로 내준다. 성기사들이 쓰는 묵직한 방패지.",
     "[paladins:say] An iron kite shield, though, the Equipment Merchant sells right away, no delivery needed. It's the heavy shield the paladins carry."),
    ("[archers] 복합 장궁은 납품 없이 장비 상인이 바로 팔아. 시위를 끝까지 당기는 데 시간이 걸리지만 그만큼 멀리, 세게 날아가.",
     "[archers:say] 복합 장궁은 납품하지 않아도 장비 상인이 바로 팔아. 시위를 끝까지 당기려면 시간이 좀 걸리지만, 그만큼 멀리, 세게 날아가.",
     "[archers:say] The composite longbow the Equipment Merchant sells right away, no delivery needed. It takes a while to draw all the way, but it flies that much farther and harder."),
    ("[archers] 궁수 후드도 하나 줄게. 나머지 궁수 옷은 장비 상인에게서 맞춰 입어 봐.",
     "[archers:say] 끝내면 궁수 후드도 하나 줄게. 나머지 궁수 옷은 장비 상인에게서 맞춰 입어 봐.",
     "[archers:say] When you're done, I'll give you an archer's hood, too. Get the rest of the archer's outfit from the Equipment Merchant and try it on."),
    ("[irons_spellbooks] 두루마리는 손에 들고 쓰면 마나 없이 주문이 한 번 나가고 사라진단다. 아껴 두었다가 주문서에 새기면 몇 번이고 쓸 수 있지.",
     "[irons_spellbooks:say] 두루마리는 손에 들고 쓰면 마나 없이도 주문이 한 번 나가고 사라진단다. 하지만 아껴 두었다가 주문서에 새기면 몇 번이고 쓸 수 있지.",
     "[irons_spellbooks:say] A scroll, used from the hand, casts its spell once without any mana and then vanishes, dear. But save it and inscribe it into a spell book, and you can use it again and again."),
    ("[irons_spellbooks] 각인 테이블은 책 1권, 나무 반 블록 3개, 나무 울타리 2개로 만든단다. 주문서와 두루마리를 올려 두루마리의 주문을 주문서에 새기렴.",
     "[irons_spellbooks:say] 각인 테이블은 책 한 권에 나무 반 블록 셋, 나무 울타리 둘이면 만들 수 있단다. 그 위에 주문서와 두루마리를 올리면 두루마리의 주문을 주문서에 새길 수 있지.",
     "[irons_spellbooks:say] An inscription table takes one book, three wooden slabs and two wooden fences, dear. Lay a spell book and a scroll on it, and you can inscribe the scroll's spell into the book."),
    ("[irons_spellbooks] 마법사가 아니면 아직 주문 위력이 약하단다. 마법사가 되면 제 힘이 나지.",
     "[irons_spellbooks:say] 마법사가 아니면 아직은 주문의 위력이 약하단다. 마법사가 되면 제 힘이 나니 걱정 말렴.",
     "[irons_spellbooks:say] Until you're a mage, your spells will still be weak, dear. Once you become one they come into their full power, so don't you worry."),
    ("[wizards] 초심자 완드는 직접 하나 만들어 장비 상인에게 납품하면 그 뒤로 살 수 있단다. 주문 부여대에서 주문서를 만들고 주문을 채운 뒤, 완드나 지팡이를 들고 쓰렴.",
     "[wizards:say] 초심자 완드는 직접 하나 만들어 장비 상인에게 납품하면 그 뒤로 살 수 있단다. 주문 부여대에서 주문서를 만들어 주문을 채우고, 완드나 지팡이를 든 채 쓰면 된단다.",
     "[wizards:say] As for the novice wand, craft one yourself and deliver it to the Equipment Merchant, and from then on you can buy it, dear. Make a spell book at the spell binding table and fill it with spells, then cast them with a wand or staff in hand."),
    ("[kaleidoscope_cookery] 밭 옆에 허수아비를 세우면 주변 농지를 지켜 줘요. 밀짚모자, 짚 묶음, 호박, 막대기로 만들 수 있어요. 밀짚모자는 장비 상인이 팔아요.",
     "[kaleidoscope_cookery:say] 참, 밭 옆에 허수아비를 세워 두면 주변 농지를 지켜 줘요. 밀짚모자랑 짚 묶음, 호박, 막대기가 있으면 만들 수 있어요. 밀짚모자는 장비 상인이 팔아요.",
     "[kaleidoscope_cookery:say] Oh, and if you stand a scarecrow beside your field, it guards the farmland around it. You can make one with a straw hat, a straw bale, a pumpkin and sticks. The Equipment Merchant sells straw hats."),
    ("[starcatcher] 철 낚싯바늘은 철 주괴 3개와 철 조각 1개, 낚시찌는 나무판자 4개·막대기 2개·양털 1개로 만드오.",
     "[starcatcher:say] 철 낚싯바늘은 철 주괴 셋에 철 조각 하나, 낚시찌는 나무판자 넷에 막대기 둘, 양털 하나면 만들 수 있소.",
     "[starcatcher:say] An iron hook takes three iron ingots and one iron nugget; a bobber takes four planks, two sticks and one wool."),
    ("[starcatcher] 마지막으로 희귀한 물고기도 한 마리 낚아 보시오. 낚싯바늘·낚시찌·미끼를 바꿔 끼우면 까다로운 물고기도 훨씬 수월하오.",
     "[starcatcher:say] 그리고 마지막으로 희귀한 물고기도 한 마리 낚아 보시오. 낚싯바늘이며 낚시찌, 미끼를 바꿔 끼우면 까다로운 물고기도 한결 수월하오.",
     "[starcatcher:say] And lastly, catch one rare fish too. Swap in different hooks, bobbers and bait, and even the tricky fish come much easier."),
    ("[kaleidoscope_cookery] 조약돌 8개와 모닥불로 난로를, 철 주괴 7개로 프라이팬을 만들어 난로 위에 올리세요. 난로는 부싯돌과 부시로 불을 붙여요.",
     "[kaleidoscope_cookery:say] 볶음 요리에는 난로와 프라이팬이 있어야 해요. 난로는 조약돌 여덟 개와 모닥불로, 프라이팬은 철 주괴 일곱 개로 만들어요. 팬을 난로 위에 올리고 부싯돌과 부시로 불을 붙이면 준비 끝이에요.",
     "[kaleidoscope_cookery:say] Stir-fried dishes need a stove and a frying pan. The stove is made from eight cobblestone and a campfire, the pan from seven iron ingots. Set the pan on the stove, light it with flint and steel, and you're ready."),
    ("[kaleidoscope_cookery] 팬에 기름을 두르고 재료를 넣은 뒤 뒤집개(제가 팔아요)로 몇 번 볶아 그릇에 담으면 요리가 돼요. 기름은 중식도로 돼지를 잡으면 얻을 수 있어요.",
     "[kaleidoscope_cookery:say] 팬에 기름을 두르고 재료를 넣은 다음, 뒤집개로 몇 번 볶아 그릇에 담으면 요리가 돼요. 뒤집개는 제가 팔아요. 기름은 중식도로 돼지를 잡으면 얻을 수 있고요.",
     "[kaleidoscope_cookery:say] Oil the pan, put in the ingredients, stir them a few times with a spatula and serve into a bowl, and you have a dish. I sell the spatulas. As for oil, you get it by butchering pigs with a cleaver."),
    ("[farmersdelight] 조리용 냄비를 불 위(난로나 모닥불)에 올리고 재료를 넣으면 요리가 끓어요.",
     "[farmersdelight:say] 조리용 냄비는 난로나 모닥불 위에 올려 두고 재료를 넣으면 알아서 끓어요.",
     "[farmersdelight:say] A cooking pot just needs to sit over a stove or a campfire; add the ingredients and it boils on its own."),
    ("[farmersdelight] 도마(막대기 2개·나무판자 4개)에 재료를 올리고 식칼로 손질하면 썬 재료가 나와요.",
     "[farmersdelight:say] 도마는 막대기 두 개와 나무판자 네 장으로 만들어요. 그 위에 재료를 올리고 식칼로 손질하면 썬 재료가 나와요.",
     "[farmersdelight:say] A cutting board is made from two sticks and four planks. Put ingredients on it and work them with a knife, and you'll get cut ingredients."),
    ("[handson_delight] 도마 위에 그어진 선을 따라 칼을 든 채 직접 썰어야 해요.",
     "[handson_delight:say] 칼질은 도마 위에 그어진 선을 따라 직접 해야 해요.",
     "[handson_delight:say] The cutting you have to do yourself, along the lines drawn on the cutting board."),
    ("[kaleidoscope_cookery] 냄비는 벽돌 2개와 철 주괴 5개로 만들고, 뚜껑은 저한테서 사요. 불 위에 올리고 물을 부은 뒤 재료를 넣고 뚜껑을 덮으면 끓기 시작해요. 뼈만 넣어도 사골국이 돼요. 물약은 다 끓으면 유리병으로 떠요.",
     "[kaleidoscope_cookery:say] 냄비는 벽돌 두 개와 철 주괴 다섯 개로 만들고, 뚜껑은 저한테서 사면 돼요. 불 위에 올려 물을 붓고, 재료를 넣은 다음 뚜껑을 덮으면 끓기 시작해요. 사골국은 뼈만 넣어도 되고, 물약은 다 끓으면 유리병으로 뜨면 돼요.",
     "[kaleidoscope_cookery:say] A pot is made from two bricks and five iron ingots, and the lid you can buy from me. Set it over a fire, pour in water, add the ingredients and put on the lid, and it starts to boil. Bones alone are enough for a bone broth, and a tonic you scoop up with a glass bottle once it's done."),
]
KO = {a: b for a, b, _ in LINES}
EN_NEW = {b: c for _, b, c in LINES}
# 앞 판에서 번역이 빠진 채 남은 글 (extract2 가 이번에 함께 붙인다): 3.94.19 안내서 「장신구와 펫」의 찾기 낱말
STRAY = {"장신구 펫 뽑기 반지 목걸이 소환권 보관 넣어 두기": "trinket pet gacha ring necklace summon ticket store keep put away"}


def order(lines):
    """말 → [모드:say] → [모드] 순서로 (갈래 안의 순서는 그대로)."""
    plain = [l for l in lines if not l.startswith('[')]
    say = [l for l in lines if l.startswith('[') and ':say]' in l.split(' ', 1)[0]]
    tip = [l for l in lines if l.startswith('[') and ':say]' not in l.split(' ', 1)[0]]
    return plain + say + tip


def main():
    d = json.load(open(PATH, encoding='utf-8'))
    en = json.load(open(EN_US, encoding='utf-8'))
    used, new_en, quests = set(), {}, set()
    for q in d['quests']:
        for f in ('intro', 'progress'):
            old = q.get(f, '')
            ko_lines = old.split('\n')
            if not any(l in KO for l in ko_lines):
                continue
            old_en = en.get(old)
            if old_en is None or len(old_en.split('\n')) != len(ko_lines):
                sys.exit('옛 영어 번역이 없거나 줄 수가 다릅니다: %s %s' % (q['id'], f))
            en_lines = old_en.split('\n')
            pairs = []
            for k, e in zip(ko_lines, en_lines):
                if k in KO:
                    used.add(k)
                    pairs.append((KO[k], EN_NEW[KO[k]]))
                else:
                    pairs.append((k, e))
            ko_new = order([k for k, _ in pairs])
            back = dict(pairs)
            q[f] = '\n'.join(ko_new)
            new_en[q[f]] = '\n'.join(back[k] for k in ko_new)
            quests.add(q['id'])
    if not used:
        print('바꿀 줄이 없습니다 (이미 바꾼 파일).')
        return
    left = [a for a in KO if a not in used]
    if left:
        sys.exit('파일에서 찾지 못한 줄: %s' % left)
    d['_help'] = d['_help'].replace(
        '이야기 속 "[모드ID] ..." 줄은 그 모드가 있을 때만 보이는 도움말이고,',
        '이야기 속 "[모드ID] ..." 줄은 그 모드가 있을 때만 보이는 도움말이고, "[모드ID:say] ..." 줄은 그 모드가 있을 때만 NPC 가 하는 말이며(도움말 머리 없이 대사로 나옵니다),')
    assert ':say]' in d['_help']
    json.dump(d, open(PATH, 'w', encoding='utf-8'), ensure_ascii=False, indent=2)
    open(PATH, 'a', encoding='utf-8').write('\n')
    # 번역: extract2 가 새 글을 source2 끝에 붙인다 → 그 순서대로 en2/p<시작>.py
    src2 = os.path.join(SL, 'source2.json')
    before = len(json.load(open(src2, encoding='utf-8')))
    subprocess.check_call([sys.executable, os.path.join(SL, 'extract2.py')])
    after = json.load(open(src2, encoding='utf-8'))
    added = after[before:]
    new_en.update({k: v for k, v in STRAY.items() if k in added})
    miss = [s for s in added if s not in new_en]
    if miss or len(added) != len(new_en):
        sys.exit('새로 붙은 글이 바꾼 글과 다릅니다: %d개 붙음, 바꾼 글 %d개, 모르는 글 %s' % (len(added), len(new_en), miss[:3]))
    out = os.path.join(SL, 'en2', 'p%d.py' % before)
    with open(out, 'w', encoding='utf-8') as f:
        f.write('START = %d\nEN = [\n' % before)
        f.write('    # %d-%d 3.94.25 JQ-2 「키 · 클릭이 없는 도움말은 자연스러운 대사로」: 직업 선행 퀘스트 — [모드:say] 줄 (그 모드가 있을 때만 스승이 하는 말)\n' % (before, len(after) - 1))
        for s in added:
            f.write('    %s,\n' % json.dumps(new_en[s], ensure_ascii=False))
        f.write(']\n')
    subprocess.check_call([sys.executable, os.path.join(SL, 'build.py')])
    print('퀘스트 %d개 · 글 %d개 · 줄 %d개를 바꿨습니다 → %s' % (len(quests), len(new_en), len(used), os.path.relpath(out, ROOT)))


if __name__ == '__main__':
    main()
