#!/usr/bin/env python3
"""3.87 (사용자 11-29 M-27 · M-49 · M-44): 직업 선행 퀘스트 다시 짜기 — 납품 · 처치만 되풀이하지 않고 그 직업을 해 보게.

python3 tools/rewrite_job_quests_387.py
rtshop_defaults/quests/job_quests.json 을 고쳐 쓴다 (ID · 순서 · 주는 사람 · 선행 · 골드 · 표식은 그대로).
**주의 (3.93.1)**: job_quests.json 에는 이 도구 뒤에 직접 고친 글이 있다 (3.89 의 「납품한 뒤부터 판다」 — 2단계 다섯 퀘스트). 이 도구를 그대로 돌리면 그 글이 옛것으로 돌아간다.
돌린 뒤에는 git diff 로 바뀐 퀘스트를 보고, 고치려던 것이 아닌 퀘스트는 되돌린다 (worklist 12-01 JQ-1 에 한 방법이 있다).
새 목표 종류: CRAFT 만들기 · BUY 사기 · SELL 팔기 · HARVEST 거두기 · MINE 캐기 · FISH 낚기 · CAST 주문 · ENDURE 버티기, KILL 의 with(무기).
"""
import json, os

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
PATH = os.path.join(ROOT, 'src/main/resources/rtshop_defaults/quests/job_quests.json')


# 최종 점검 (3.87): Starcatcher 는 자기 물고기를 #minecraft:fishes 에도 넣고(starcaught_fishable_fish), 잡을 때 ItemFishedEvent 를 부른다 → 이 태그 하나로 충분
FISHES = '#minecraft:fishes'

def o(type_, target, count=1, **kw):
    d = {"type": type_, "target": target, "count": count}
    d.update(kw)
    return d


def both(intro, tips=()):
    """intro 와 progress 에 같은 [모드] 도움말 줄을 붙인다."""
    return intro + ''.join('\n' + t for t in tips)


Q = {}

# ---------------------------------------------------------------- 검사 (검술 교관 레온)
# 3.93.1 (사용자 12-01 JQ-1 「나. 말과 조작을 나눔」): 스승의 대사(intro)에는 키 · 클릭 · 창 이야기를 넣지 않는다. 조작은 말투 없는 짧은 "[모드] …" 도움말 줄로 따로 적는다.
EF_SWITCH = "[epicfight] 전투 모드 ↔ 채광 모드: {key:key.epicfight.switch_mode} 키. 전투 모드에서 공격을 이어 누르면 연속 베기가 나갑니다. 블록을 캘 때는 채광 모드로 돌아갑니다."
Q['job_swordsman_2'] = dict(
    title="검을 쥐는 법",
    intro="검사는 자기 검을 스스로 마련할 줄 알아야 한다. 장비 상인에게 가서 검 한 자루를 사 와라. 값이 싸다고 무딘 날을 고르지는 마라.",
    tips=["[epicfight] 철 태도는 장비 상인이 판다. 장검·대검·창처럼 무기마다 쓰는 기술이 다르니 이것저것 쥐어 봐라."],
    progress="장비 상인에게서 검 한 자루를 사 와라.",
    done="좋은 검이군. 이제 그 날에 손을 익힐 차례다.",
    objectives=[o("BUY", "weapon:sword", 1, at="blacksmith", text="검 한 자루")])
Q['job_swordsman_3'] = dict(
    title="기초 수련",
    intro="검은 휘두른 만큼 손에 붙는다. 그 검으로 몬스터 8마리를 베어라. 다른 무기로 잡은 것은 세지 않는다. 싸울 때는 먼저 자세부터 잡아라. 자세가 잡히면 베기가 끊기지 않고 이어진다.",
    tips=[EF_SWITCH],
    progress="검으로 몬스터 8마리를 처치해라.",
    done="기본기가 몸에 붙기 시작했군.",
    objectives=[o("KILL", "*", 8, **{"with": "sword"})])
Q['job_swordsman_4'] = dict(
    title="구르기",
    intro="스켈레톤은 멀리서 화살을 쏜다. 화살이 날아오면 몸을 굴려 피하고, 파고들어 검으로 4마리를 베어라. 구르는 데도 기력이 드니 아껴 써라. 끝내면 구르기를 익히는 책을 주마.",
    tips=["[epicfight] 구르기: {key:key.epicfight.dodge} 키 (기력을 씁니다)"],
    progress="검으로 스켈레톤 4마리를 처치해라.",
    done="화살 사이를 파고드는 법을 알았군. 이 책으로 구르기를 익혀라.",
    objectives=[o("KILL", "minecraft:skeleton", 4, **{"with": "sword"})])
Q['job_swordsman_5'] = dict(
    title="검 손질",
    intro="검사는 검을 아낄 줄 알아야 한다. 숫돌을 하나 직접 만들어라. 돌 반 블록 하나, 막대기 둘, 나무판자 둘이면 된다. 날을 세우는 법은 내가 보여 주마. 기술도 날과 같다. 책으로 익힌 기술은 네 손에 맞게 골라 써라.",
    tips=["[epicfight] 기술 편집 창: {key:key.epicfight.skill_gui} 키. 스킬북은 손에 들고 사용하면 배우고, 배운 기술은 이 창에서 끼웁니다."],
    progress="숫돌 하나를 만들어라 (돌 반 블록 1 · 막대기 2 · 나무판자 2).",
    done="숫돌이 손에 맞는군. 날이 서야 검이 산다.",
    objectives=[o("CRAFT", "minecraft:grindstone", 1)])
Q['job_swordsman_6'] = dict(
    title="빠르게, 정확하게",
    intro="크리퍼는 망설이면 터진다. 검으로 크리퍼 3마리와 거미 4마리를 처치해라. 빠른 판단이 검사의 무기다. 무기마다 그 무기만의 기술이 있다. 몇 번 베어 기세가 오르면 아끼지 말고 써라.",
    tips=["[epicfight] 무기 고유 기술: {key:key.epicfight.weapon_innate_skill} 키 (적을 공격해 기술 게이지를 채운 뒤)"],
    progress="검으로 크리퍼 3마리와 거미 4마리를 처치해라.",
    done="손이 생각보다 먼저 나가는군. 좋다.",
    objectives=[o("KILL", "minecraft:creeper", 3, **{"with": "sword"}), o("KILL", "minecraft:spider", 4, **{"with": "sword"})])
Q['job_swordsman_7'] = dict(
    title="검사의 증표",
    intro="마지막이다. 버려진 광산을 찾아 들어가, 어둠 속의 몬스터 6마리를 검으로 베어라. 여럿이 덤벼도 한 놈에게서 눈을 떼지 마라. 한 놈씩 끝내는 거다. 그러면 너를 검사로 인정하마.",
    tips=["[epicfight] 대상 고정: {key:key.epicfight.lock_on} 키 (눈앞의 적 하나에게 시선을 고정합니다)"],
    progress="버려진 광산에 들어가고, 검으로 몬스터 6마리를 처치해라.",
    done="좋다. 오늘부터 너는 검사다. 직업 안내인에게 가서 검사를 골라라.",
    objectives=[o("STRUCTURE", "minecraft:mineshaft", 1, text="버려진 광산"), o("KILL", "*", 6, **{"with": "sword"})])

# ---------------------------------------------------------------- 전사 (전사 대장 브론)
Q['job_warrior_2'] = dict(
    title="전사의 도끼",
    intro="전사에게는 묵직한 도끼가 어울리지! 장비 상인에게 가서 도끼 한 자루를 사 와라. 들어 보고 무거울수록 좋은 거다!",
    tips=["[rogues] 철 양날 도끼는 장비 상인에게서 살 수 있다. 전사에게 딱 맞는 묵직한 무기지!"],
    progress="장비 상인에게서 도끼 한 자루를 사 와라.",
    done="오, 제법 묵직하군! 이제 휘둘러 볼 차례다.",
    objectives=[o("BUY", "weapon:axe", 1, at="blacksmith", text="도끼 한 자루")])
Q['job_warrior_3'] = dict(
    title="힘 자랑",
    intro="도끼는 힘으로 휘두르는 거다! 그 도끼로 좀비 8마리를 쓰러뜨려 와라. 다른 무기로 잡으면 안 쳐준다! 자세를 잡고 쉬지 말고 몰아쳐라. 무거운 무기일수록 한 방이 묵직하다!",
    tips=["[epicfight] 전투 모드 ↔ 채광 모드: {key:key.epicfight.switch_mode} 키. 전투 모드에서 공격을 이어 누르면 연속 공격이 나갑니다."],
    progress="도끼로 좀비 8마리를 처치하라.",
    done="땀 좀 흘렸겠군! 좋아.",
    objectives=[o("KILL", "minecraft:zombie", 8, **{"with": "axe"})])
Q['job_warrior_4'] = dict(
    title="정면 돌파",
    intro="전사는 피하지 않는다. 도끼로 크리퍼 2마리와 스켈레톤 3마리를 쓰러뜨려 와라. 크리퍼는 터지기 전에 끝내는 게 요령이다! 피하지 않는다고 맞고만 있으란 말은 아니다. 무기로 받아 내라! 막는 데도 기력이 드니 무작정 버티지는 마라! 끝내면 막는 법을 적은 책을 주지.",
    tips=["[epicfight] 막기: {key:key.epicfight.guard} 키를 누르고 있기 (기력을 씁니다)"],
    progress="도끼로 크리퍼 2마리와 스켈레톤 3마리를 처치하라.",
    done="몸 성히 왔군! 역시 내 눈이 틀리지 않았어. 이 책으로 가드를 익혀라!",
    objectives=[o("KILL", "minecraft:creeper", 2, **{"with": "axe"}), o("KILL", "minecraft:skeleton", 3, **{"with": "axe"})])
Q['job_warrior_5'] = dict(
    title="갑옷 준비",
    intro="맞아도 버티려면 갑옷이 있어야지. 철 흉갑과 철 투구를 네 손으로 만들어 입어라! 철은 캐든 사든 마음대로다.",
    tips=[],
    progress="철 흉갑과 철 투구를 하나씩 만들어라.",
    done="좋아, 제법 전사 꼴이 나는군!",
    objectives=[o("CRAFT", "minecraft:iron_chestplate", 1), o("CRAFT", "minecraft:iron_helmet", 1)])
Q['job_warrior_6'] = dict(
    title="난전",
    intro="전장은 늘 어지럽지. 도끼 하나로 몬스터 10마리를 상대해 봐라! 둘러싸이면 몸을 굴려 빠져나온 뒤 다시 몰아쳐라! 끝내면 빠져나오는 법을 적은 책도 주지.",
    tips=["[epicfight] 구르기: {key:key.epicfight.dodge} 키 (기력을 씁니다)"],
    progress="도끼로 몬스터 10마리를 처치하라.",
    done="하하! 이제 진짜 전사 같구나! 이 책으로 구르기도 익혀 둬라.",
    objectives=[o("KILL", "*", 10, **{"with": "axe"})])
Q['job_warrior_7'] = dict(
    title="전사의 증명",
    intro="마지막이다! 약탈자 전초기지를 찾아가, 그놈들 3명을 도끼로 쓰러뜨려라. 그걸 해내면 너는 어엿한 전사다!",
    tips=[],
    progress="약탈자 전초기지를 찾아가고, 도끼로 약탈자 3명을 처치하라.",
    done="좋아, 이제 너는 전사다! 직업 안내인에게 가서 전사를 골라라!",
    objectives=[o("STRUCTURE", "minecraft:pillager_outpost", 1, text="약탈자 전초기지"), o("KILL", "minecraft:pillager", 3, **{"with": "axe"})])

# ---------------------------------------------------------------- 탱커 (방패 수호자 가렌)
Q['job_tank_2'] = dict(
    title="방패를 들다",
    intro="수호자의 시작은 방패다. 장비 상인에게서 방패 하나를 사 와라.",
    tips=["[paladins] 철 카이트 방패는 장비 상인이 판다. 성기사들이 쓰는 묵직한 방패다."],
    progress="장비 상인에게서 방패 하나를 사 와라.",
    done="튼튼하군.",
    objectives=[o("BUY", "weapon:shield", 1, at="blacksmith", text="방패 하나")])
Q['job_tank_3'] = dict(
    title="무거운 갑옷",
    intro="탱커는 가벼운 차림으로는 버틸 수 없다. 철 흉갑을 직접 만들어라.",
    tips=[],
    progress="철 흉갑 하나를 만들어라.",
    done="좋다. 무게는 곧 너의 힘이 된다.",
    objectives=[o("CRAFT", "minecraft:iron_chestplate", 1)])
Q['job_tank_4'] = dict(
    title="버티기",
    intro="방패를 들고 몬스터 앞에 서라. 막아 내든 몸으로 받아 내든, 네 목숨 하나만큼의 매를 버텨 내라. 막을 때마다 기력이 줄어드니 틈을 보아 반격해라. 끝내면 막는 법을 적은 책을 주마.",
    tips=["[epicfight] 방패 막기: 전투 모드에서 {key:key.epicfight.guard} 키 (막을 때마다 기력이 줄어듭니다)"],
    progress="방패를 든 채 몬스터의 공격을 버텨라 (피해 20 = 하트 10칸).",
    done="물러서지 않았군. 이 책으로 가드를 익혀라.",
    objectives=[o("ENDURE", "*", 20)])
Q['job_tank_5'] = dict(
    title="완전 무장",
    intro="다리와 발도 지켜야 한다. 철 레깅스와 철 부츠를 만들어라. 그리고 방패를 든 채 좀비 4마리를 쓰러뜨려 보아라.",
    tips=[],
    progress="철 레깅스와 철 부츠를 만들고, 방패를 든 채 좀비 4마리를 처치해라.",
    done="이제 온몸이 강철이군.",
    objectives=[o("CRAFT", "minecraft:iron_leggings", 1), o("CRAFT", "minecraft:iron_boots", 1), o("KILL", "minecraft:zombie", 4, **{"with": "shield"})])
Q['job_tank_6'] = dict(
    title="화살비 속에서",
    intro="스켈레톤의 화살을 방패로 받아 내라. 하트 열다섯 칸만큼 버티고, 방패를 든 채 스켈레톤 4마리를 쓰러뜨려라.",
    tips=[],
    progress="방패를 든 채 피해 30을 버티고, 스켈레톤 4마리를 처치해라.",
    done="화살이 두렵지 않게 됐을 거다.",
    objectives=[o("ENDURE", "*", 30), o("KILL", "minecraft:skeleton", 4, **{"with": "shield"})])
Q['job_tank_7'] = dict(
    title="수호자의 맹세",
    intro="마지막 시험이다. 마을 하나를 찾아가 그곳을 지켜라. 방패를 든 채 좀비 5마리를 쓰러뜨리면 너를 수호자로 인정하마.",
    tips=[],
    progress="마을을 찾아가고, 방패를 든 채 좀비 5마리를 처치해라.",
    done="끝까지 버텼군. 이제 너는 탱커다. 직업 안내인에게 가서 탱커를 고르도록 해라.",
    objectives=[o("STRUCTURE", "#minecraft:village", 1, text="마을"), o("KILL", "minecraft:zombie", 5, **{"with": "shield"})])

# ---------------------------------------------------------------- 궁수 (사냥꾼 리아)
Q['job_archer_2'] = dict(
    title="활과 화살",
    intro="궁수에게 활은 몸의 일부야. 장비 상인에게서 활 하나와 화살 16개를 사 와.",
    tips=["[archers] 복합 장궁은 장비 상인이 팔아. 시위를 끝까지 당기는 데 시간이 걸리지만 그만큼 멀리, 세게 날아가."],
    progress="장비 상인에게서 활 하나와 화살 16개를 사 와.",
    done="좋아, 시위가 팽팽하네.",
    objectives=[o("BUY", "weapon:bow,crossbow", 1, at="blacksmith", text="활 하나"), o("BUY", "minecraft:arrow", 16, at="blacksmith")])
Q['job_archer_3'] = dict(
    title="화살 만들기",
    intro="좋은 궁수는 화살도 스스로 만들지. 부싯돌, 막대기, 깃털로 화살 16개를 만들어 봐. 깃털은 닭에게서, 부싯돌은 자갈을 캐면 가끔 나와.",
    tips=[],
    progress="화살 16개를 만들어.",
    done="깃이 반듯하네. 잘 날아가겠어.",
    objectives=[o("CRAFT", "minecraft:arrow", 16)])
Q['job_archer_4'] = dict(
    title="첫 사냥",
    intro="이제 실전이야. 활로 몬스터 6마리를 맞혀 잡아 봐. 다가오기 전에 쏘는 게 요령이야.",
    tips=[],
    progress="활로 몬스터 6마리를 처치해 와.",
    done="제법인데?",
    objectives=[o("KILL", "*", 6, **{"with": "bow,crossbow"})])
Q['job_archer_5'] = dict(
    title="새 시위",
    intro="시위가 닳았을 거야. 거미 4마리를 활로 잡아 실을 얻고, 그 실로 활을 하나 직접 만들어 봐.",
    tips=[],
    progress="활로 거미 4마리를 처치하고, 활 하나를 만들어.",
    done="네 손으로 메운 시위라 더 잘 맞을 거야.",
    objectives=[o("KILL", "minecraft:spider", 4, **{"with": "bow,crossbow"}), o("CRAFT", "minecraft:bow", 1)])
Q['job_archer_6'] = dict(
    title="거리를 두고",
    intro="궁수는 다가오기 전에 끝내는 거야. 크리퍼 3마리를 활로 처치해 봐. 절대 가까이 오게 하지 마.",
    tips=[],
    progress="활로 크리퍼 3마리를 처치해 와.",
    done="깔끔해. 감이 좋아.",
    objectives=[o("KILL", "minecraft:creeper", 3, **{"with": "bow,crossbow"})])
Q['job_archer_7'] = dict(
    title="명사수",
    intro="마지막이야. 석궁을 하나 만들고, 활이든 석궁이든 쏘아서 스켈레톤 5마리를 처치해 와. 그러면 너도 궁수야.",
    tips=["[archers] 궁수 후드도 하나 줄게. 나머지 궁수 옷은 장비 상인에게서 맞춰 입어 봐."],
    progress="석궁 하나를 만들고, 활이나 석궁으로 스켈레톤 5마리를 처치해 와.",
    done="이제 너도 궁수야! 직업 안내인에게 가서 궁수를 골라. 화살은 선물이야.",
    objectives=[o("CRAFT", "minecraft:crossbow", 1), o("KILL", "minecraft:skeleton", 5, **{"with": "bow,crossbow"})])

# ---------------------------------------------------------------- 마법사 (대마법사 엘리스)
Q['job_mage_2'] = dict(
    title="마력의 매개",
    intro="마법은 매개가 있어야 다룰 수 있단다. 내 상점에서 가장 흔한 잉크를 한 병 사 보고, 땅속에서 청금석 광석을 3개 캐 오렴.",
    tips=["[irons_spellbooks] 두루마리는 손에 들고 쓰면 마나 없이 주문이 한 번 나가고 사라진단다. 아껴 두었다가 주문서에 새기면 몇 번이고 쓸 수 있지."],
    progress="엘리스의 상점에서 잉크를 사고, 청금석 광석 3개를 캐렴.",
    done="잉크 냄새가 좋지? 마력이 깃든 돌도 잘 찾아냈구나.",
    objectives=[o("BUY", "irons_spellbooks:common_ink", 1, at="magic", mod="irons_spellbooks"), o("MINE", "#forge:ores/lapis", 3, text="청금석 광석")])
Q['job_mage_3'] = dict(
    title="마력의 흐름",
    intro="레드스톤은 마력을 흘려보내는 길이란다. 레드스톤 광석 4개를 캐 보렴. 깊은 곳일수록 많단다.",
    tips=[],
    progress="레드스톤 광석 4개를 캐렴.",
    done="손끝이 찌릿하지? 그게 마력이란다.",
    objectives=[o("MINE", "#forge:ores/redstone", 4, text="레드스톤 광석")])
Q['job_mage_4'] = dict(
    title="첫 주문서",
    intro="이제 주문을 새길 자리가 필요하단다. 각인 테이블을 하나 만들어 오렴. 끝내면 가장 쉬운 주문서와 불꽃 화살 두루마리를 주마.",
    tips=["[irons_spellbooks] 각인 테이블은 책 1권, 나무 반 블록 3개, 나무 울타리 2개로 만든단다. 주문서와 두루마리를 올려 두루마리의 주문을 주문서에 새기렴."],
    progress="각인 테이블을 만들렴.",
    done="잘 만들었구나. 이 주문서와 두루마리를 받으렴.",
    objectives=[o("CRAFT", "irons_spellbooks:inscription_table", 1, mod="irons_spellbooks"), o("CRAFT", "minecraft:bookshelf", 1, mod="!irons_spellbooks")])
Q['job_mage_5'] = dict(
    title="첫 시전",
    intro="받은 두루마리를 주문서에 새기고, 주문을 다섯 번 써 보렴. 주문서는 늘 몸에 지니고, 쓸 주문을 먼저 고른 다음 풀어 놓는 거란다. 처음엔 손이 떨려도 괜찮단다.",
    tips=["[irons_spellbooks] 주문서는 장신구의 주문서 칸에 끼웁니다. 주문 고르기: {key:key.irons_spellbooks.spell_wheel} 키 · 시전: {key:key.irons_spellbooks.spellbook_cast} 키",
          "[irons_spellbooks] 마법사가 아니면 아직 주문 위력이 약하단다. 마법사가 되면 제 힘이 나지."],
    progress="주문을 다섯 번 쓰렴.",
    done="마력이 손끝에서 흘러나가는 게 느껴졌지?",
    objectives=[o("CAST", "*", 5, mod="irons_spellbooks"), o("KILL", "minecraft:creeper", 3, mod="!irons_spellbooks")])
Q['job_mage_6'] = dict(
    title="마법의 힘",
    intro="이번엔 주문으로 몬스터 5마리를 쓰러뜨려 보렴. 칼이나 활로 잡은 것은 세지 않는단다.",
    tips=["[wizards] 초심자 완드는 장비 상인이 판단다. 주문 부여대에서 주문서를 만들고 주문을 채운 뒤, 완드나 지팡이를 들고 쓰렴."],
    progress="주문으로 몬스터 5마리를 처치하렴.",
    done="훌륭하구나. 마법은 이렇게 쓰는 거란다.",
    objectives=[o("KILL", "*", 5, **{"with": "magic", "mod": "irons_spellbooks"}), o("KILL", "minecraft:enderman", 2, mod="!irons_spellbooks")])
Q['job_mage_7'] = dict(
    title="마법사의 서재",
    intro="마지막으로 마법 부여대를 만들고, 주문을 열 번 더 써 보렴. 그대만의 서재를 여는 첫걸음이 될 거란다.",
    tips=[],
    progress="마법 부여대를 만들고, 주문을 열 번 쓰렴.",
    done="이제 그대도 마법사란다. 직업 안내인에게 가서 마법사를 고르렴.",
    objectives=[o("CRAFT", "minecraft:enchanting_table", 1), o("CAST", "*", 10, mod="irons_spellbooks")])

# ---------------------------------------------------------------- 농부 (농작물 상인)
KC_SCARECROW = "[kaleidoscope_cookery] 밭 옆에 허수아비를 세우면 주변 농지를 지켜 줘요. 밀짚모자, 짚 묶음, 호박, 막대기로 만들 수 있어요. 밀짚모자는 장비 상인이 팔아요."
Q['job_farmer_2'] = dict(
    title="첫 밭",
    intro="씨앗은 저한테서 사서 심어야 자라요. 밀 씨앗을 사서 심고, 다 자란 밀을 8번 거둬 보세요! 다 자란 밀은 손으로 거두면 그 자리에 바로 다시 심겨요.",
    tips=["[rtshop] 수확: 다 자란 작물을 오른쪽 클릭 (거두고 바로 다시 심습니다)"],
    progress="저에게서 밀 씨앗을 사고, 다 자란 밀을 8번 거두세요.",
    done="잘 여물었네요! 농사에 소질이 있어요.",
    objectives=[o("BUY", "minecraft:wheat_seeds", 4, at="farmer"), o("HARVEST", "minecraft:wheat", 8, text="다 자란 밀")])
Q['job_farmer_3'] = dict(
    title="뿌리 작물",
    intro="이번엔 땅속에서 자라는 작물이에요. 당근과 감자를 길러서 8번씩 거둬 보세요.",
    tips=[],
    progress="다 자란 당근과 감자를 8번씩 거두세요.",
    done="좋아요, 밭이 제법 넓어졌겠는걸요?",
    objectives=[o("HARVEST", "minecraft:carrots", 8, text="다 자란 당근"), o("HARVEST", "minecraft:potatoes", 8, text="다 자란 감자")])
Q['job_farmer_4'] = dict(
    title="장터에 내다 팔기",
    intro="농부는 거둔 것을 팔아야 살림이 돼요. 키운 작물을 저한테 32개 팔아 보세요. 별이 붙은 좋은 작물은 더 비싸게 쳐 드려요.",
    tips=[],
    progress="농작물 상인에게 작물 32개를 파세요.",
    done="장사 수완도 있네요!",
    objectives=[o("SELL", "*", 32, at="farmer", text="농작물")])
Q['job_farmer_5'] = dict(
    title="덩굴 작물",
    intro="호박과 수박은 줄기 옆에 열려요. 호박과 수박을 3개씩 거둬 보세요. 줄기는 그대로 두면 또 열려요.",
    tips=[],
    progress="호박과 수박을 3개씩 거두세요.",
    done="탐스럽게 열렸네요!",
    objectives=[o("HARVEST", "minecraft:pumpkin", 3, text="호박"), o("HARVEST", "minecraft:melon", 3, text="수박")])
Q['job_farmer_6'] = dict(
    title="농장 살림",
    intro="농부는 작물만 키우는 게 아니에요. 퇴비통을 하나 만들고, 아무 작물이나 다 자란 것을 24번 거둬 보세요. 남는 작물은 퇴비통에 넣으면 뼛가루가 돼요.",
    tips=[KC_SCARECROW],
    progress="퇴비통을 만들고, 다 자란 작물을 24번 거두세요.",
    done="농장이 제법 살림살이가 됐네요!",
    objectives=[o("CRAFT", "minecraft:composter", 1), o("HARVEST", "*", 24)])
Q['job_farmer_7'] = dict(
    title="수확제",
    intro="마지막이에요! 마을 수확제에 쓸 건초 더미 4개를 만들고, 작물을 32개 더 팔아 주세요. 그러면 어엿한 농부예요.",
    tips=[],
    progress="건초 더미 4개를 만들고, 농작물 상인에게 작물 32개를 파세요.",
    done="풍성하네요! 이제 어엿한 농부예요. 직업 안내인에게 가서 농부를 고르세요.",
    objectives=[o("CRAFT", "minecraft:hay_block", 4), o("SELL", "*", 32, at="farmer", text="농작물")])

# ---------------------------------------------------------------- 어부 (수산물 상인)
SC_GAME = "[starcatcher] 스타캐쳐 낚싯대: 찌가 물리면 원판이 뜹니다. 돌아가는 바늘이 초록 칸에 겹칠 때 {key:key.starcatcher.minigame_hit} 키를 눌러 줄을 감습니다."
Q['job_fisher_2'] = dict(
    title="첫 낚시",
    intro="낚시는 기다림이오. 아무 물고기나 5마리 낚아 보시오. 낚싯대는 저한테서 사도 되오. 보통 낚싯대로는 흔한 물고기만 낚이오. 좋은 낚싯대를 쥐면 물고기와 줄다리기를 하게 되는데, 줄이 팽팽해지는 때를 놓치지 말고 감으시오.",
    tips=[SC_GAME],
    progress="물고기 5마리를 낚으시오.",
    done="오, 손맛을 봤구려.",
    objectives=[o("FISH", FISHES, 5, text="물고기")])
Q['job_fisher_3'] = dict(
    title="물때를 읽다",
    intro="물고기는 시간과 장소에 따라 달라지오. 이번엔 10마리를 낚아 보시오. 끝내면 낚시 안내서를 주겠소. 물고기마다 잡히는 곳·시간·날씨를 적어 둔 책이오.",
    tips=["[starcatcher] 낚시 안내서: 손에 들고 사용하거나 {key:key.starcatcher.open_guide} 키로 엽니다."],
    progress="물고기 10마리를 낚으시오.",
    done="꾸준하구려. 그게 어부의 덕목이오.",
    objectives=[o("FISH", FISHES, 10, text="물고기")])
Q['job_fisher_4'] = dict(
    title="낚시 도구",
    intro="어부는 도구를 아껴야 하오. 낚싯바늘과 낚시찌를 직접 만들어 보시오. 만들면 스타캐쳐의 낚싯대로 만들어 주겠소.",
    tips=["[starcatcher] 철 낚싯바늘은 철 주괴 3개와 철 조각 1개, 낚시찌는 나무판자 4개·막대기 2개·양털 1개로 만드오."],
    progress="낚싯바늘과 낚시찌를 하나씩 만드시오.",
    done="이제 줄이 끊어져도 걱정 없겠소.",
    objectives=[o("CRAFT", "starcatcher:hook", 1, mod="starcatcher"), o("CRAFT", "starcatcher:bobber", 1, mod="starcatcher"),
                o("CRAFT", "minecraft:fishing_rod", 1, mod="!starcatcher")])
Q['job_fisher_5'] = dict(
    title="만선",
    intro="배가 가득 찰 만큼 낚아 오시오. 물고기 15마리를 낚고, 그 가운데 10마리를 저한테 파시오. 큰 놈일수록 값을 더 쳐주오.",
    tips=[],
    progress="물고기 15마리를 낚고, 수산물 상인에게 물고기 10마리를 파시오.",
    done="만선이구려!",
    objectives=[o("FISH", FISHES, 15, text="물고기"), o("SELL", FISHES, 10, at="fisher", text="물고기")])
Q['job_fisher_6'] = dict(
    title="바다의 풀",
    intro="바다에는 물고기만 있는 게 아니오. 켈프를 따서 화로에 말려, 말린 켈프 16개를 만들어 보시오. 오래 바다에 나갈 때 든든하오.",
    tips=[],
    progress="화로나 훈연기로 말린 켈프 16개를 만드시오.",
    done="짭짤하니 좋구려.",
    objectives=[o("CRAFT", "minecraft:dried_kelp", 16)])
Q['job_fisher_7'] = dict(
    title="월척",
    intro="마지막이오. 물고기 20마리를 더 낚아 보시오. 그러면 어엿한 어부요.",
    tips=["[starcatcher] 마지막으로 희귀한 물고기도 한 마리 낚아 보시오. 낚싯바늘·낚시찌·미끼를 바꿔 끼우면 까다로운 물고기도 훨씬 수월하오."],
    progress="물고기 20마리를 낚으시오.",
    done="대단하구려! 이제 어엿한 어부요. 직업 안내인에게 가서 어부를 고르시오.",
    objectives=[o("FISH", FISHES, 20, text="물고기"), o("FISH", "#starcatcher:rare_fishes", 1, mod="starcatcher", text="희귀한 물고기")])

# ---------------------------------------------------------------- 광부 (장비 상인)
Q['job_miner_2'] = dict(
    title="곡괭이질",
    intro="광부의 시작은 석탄과 철이지. 석탄 광석 8개와 철 광석 4개를 캐 보게. 싸울 때의 자세로는 곡괭이질이 안 된다네. 힘을 빼고 캐는 자세로 바꾸게.",
    tips=["[epicfight] 채광 모드로 바꾸기: {key:key.epicfight.switch_mode} 키 (전투 모드에서는 블록이 잘 캐지지 않습니다)"],
    progress="석탄 광석 8개와 철 광석 4개를 캐게.",
    done="좋아, 손에 물집 좀 잡혔겠군.",
    objectives=[o("MINE", "#forge:ores/coal", 8, text="석탄 광석"), o("MINE", "#forge:ores/iron", 4, text="철 광석")])
Q['job_miner_3'] = dict(
    title="구리와 레드스톤",
    intro="이번엔 구리 광석 6개와 레드스톤 광석 3개를 캐 보게.",
    tips=[],
    progress="구리 광석 6개와 레드스톤 광석 3개를 캐게.",
    done="다양하게 캐는구먼.",
    objectives=[o("MINE", "#forge:ores/copper", 6, text="구리 광석"), o("MINE", "#forge:ores/redstone", 3, text="레드스톤 광석")])
Q['job_miner_4'] = dict(
    title="광부의 장사",
    intro="캐낸 것은 팔아야 돈이 되지. 원석 8개를 나한테 팔아 보게. 철이든 구리든 금이든 좋네.",
    tips=[],
    progress="장비 상인에게 원석 8개를 팔게.",
    done="좋은 물건이군. 앞으로도 많이 가져오게.",
    objectives=[o("SELL", "#forge:raw_materials", 8, at="blacksmith", text="원석")])
Q['job_miner_5'] = dict(
    title="깊은 곳으로",
    intro="더 깊이 내려가 보게. 심층암 32개를 파 내려가 금 광석 3개를 캐 오게. 용암 조심하고.",
    tips=[],
    progress="심층암 32개를 캐고, 금 광석 3개를 캐게.",
    done="제법 깊이 들어갔군.",
    objectives=[o("MINE", "minecraft:deepslate", 32, text="심층암"), o("MINE", "#forge:ores/gold", 3, text="금 광석")])
Q['job_miner_6'] = dict(
    title="단단한 돌",
    intro="흑요석은 다이아몬드 곡괭이로만 캘 수 있지. 다이아몬드 광석 하나를 찾아 캐고, 흑요석 2개를 캐 오게.",
    tips=[],
    progress="다이아몬드 광석 1개와 흑요석 2개를 캐게.",
    done="이제 웬만한 돌은 무섭지 않겠군.",
    objectives=[o("MINE", "#forge:ores/diamond", 1, text="다이아몬드 광석"), o("MINE", "minecraft:obsidian", 2)])
Q['job_miner_7'] = dict(
    title="빛나는 돌",
    intro="마지막일세. 다이아몬드 광석 2개를 더 캐고, 자수정 무리 2개를 캐 오게. 자수정은 땅속의 둥근 정동 안에서 자라지.",
    tips=[],
    progress="다이아몬드 광석 2개와 자수정 무리 2개를 캐게.",
    done="빛나는 돌이라! 이제 자네는 광부일세. 직업 안내인에게 가서 광부를 고르게.",
    objectives=[o("MINE", "#forge:ores/diamond", 2, text="다이아몬드 광석"), o("MINE", "minecraft:amethyst_cluster", 2)])

# ---------------------------------------------------------------- 요리사 (식품 상인) — M-44: 요리 모드로 요리하고 식당 주인에게 팔기
TOWN_KITCHEN = "아직 조리 도구가 없으면 마을 식당에 가 보세요. 식당 주인이 있는 곳의 작업대 · 화로 · 훈연기 · 난로 · 냄비는 누구나 쓸 수 있어요."
KC_WOK = ["[kaleidoscope_cookery] 조약돌 8개와 모닥불로 난로를, 철 주괴 7개로 프라이팬을 만들어 난로 위에 올리세요. 난로는 부싯돌과 부시로 불을 붙여요.",
          "[kaleidoscope_cookery] 팬에 기름을 두르고 재료를 넣은 뒤 뒤집개(제가 팔아요)로 몇 번 볶아 그릇에 담으면 요리가 돼요. 기름은 중식도로 돼지를 잡으면 얻을 수 있어요."]
Q['job_cook_2'] = dict(
    title="빵 굽기",
    intro="요리의 기본은 빵이죠. 밀로 빵 4개를 직접 만들어 보세요. 밀은 농작물 상인에게서 사도 돼요.\n" + TOWN_KITCHEN,
    tips=[],
    progress="빵 4개를 만드세요. 마을 식당(식당 주인이 있는 곳)의 조리 도구는 누구나 쓸 수 있어요.",
    done="고소한 냄새가 나네요.",
    objectives=[o("CRAFT", "minecraft:bread", 4)])
Q['job_cook_3'] = dict(
    title="고기 굽기",
    intro="고기는 잘 익혀야 해요. 화로나 훈연기로 스테이크 4개를 구워 보세요. 모닥불에 구운 것은 세지 않아요. 끝내면 중식도를 하나 드릴게요.",
    tips=KC_WOK,
    progress="화로나 훈연기로 스테이크 4개를 구우세요.",
    done="육즙이 살아 있네요. 이 중식도로 돼지를 잡으면 기름도 얻을 수 있어요.",
    objectives=[o("CRAFT", "minecraft:cooked_beef", 4)])
Q['job_cook_4'] = dict(
    title="팬 요리",
    intro="이번엔 팬에 볶는 요리예요. 감자 4개와 설탕 2개로 맛탕을 하나 만들어 보세요. 다 볶이면 그릇에 옮겨 담으면 돼요.",
    tips=KC_WOK + ["[kaleidoscope_cookery] 담기: 그릇을 든 채 팬을 오른쪽 클릭", "[farmersdelight] 조리용 냄비를 불 위(난로나 모닥불)에 올리고 재료를 넣으면 요리가 끓어요."],
    progress="맛탕 하나를 만드세요.",
    done="달콤하게 잘 볶였네요!",
    objectives=[o("CRAFT", "kaleidoscope_cookery:candied_potato", 1, mod="kaleidoscope_cookery"),
                o("CRAFT", "minecraft:mushroom_stew", 2, mod="!kaleidoscope_cookery")])
Q['job_cook_5'] = dict(
    title="첫 손님",
    intro="요리는 누군가 먹어 줘야 완성이에요. 만든 요리 2개를 식당 주인에게 팔아 보세요. 아직 요리사가 아니어도 이번만은 받아 줄 거예요. 처음 판 요리는 식당 메뉴에 올라가서 누구나 사 먹을 수 있게 돼요. 끝내면 식칼도 하나 드릴게요.",
    tips=["[farmersdelight] 도마(막대기 2개·나무판자 4개)에 재료를 올리고 식칼로 손질하면 썬 재료가 나와요.",
          "[handson_delight] 도마 위에 그어진 선을 따라 칼을 든 채 직접 썰어야 해요."],
    progress="식당 주인에게 요리 2개를 파세요.",
    done="손님들 반응이 좋대요! 식당 메뉴에 당신 요리가 올라갔어요.",
    objectives=[o("SELL", "*", 2, at="restaurant", text="요리")])
Q['job_cook_6'] = dict(
    title="냄비와 물약",
    intro="냄비에 오래 끓이는 요리도 해 봐야죠. 사골국을 한 그릇 끓이고, 요리사만 만드는 회복 물약도 하나 끓여 보세요. 반짝이는 수박 조각, 사과, 달콤한 열매 2개, 꿀병이 들어가요.",   # 3.88 (N-13)
    tips=["[kaleidoscope_cookery] 냄비는 벽돌 2개와 철 주괴 5개로 만들고, 뚜껑은 저한테서 사요. 불 위에 올리고 물을 부은 뒤 재료를 넣고 뚜껑을 덮으면 끓기 시작해요. 뼈만 넣어도 사골국이 돼요. 물약은 다 끓으면 유리병으로 떠요."],
    progress="사골국 한 그릇과 회복 물약 하나를 만드세요.",
    done="향긋하네요. 물약은 요리사가 되면 언제든 끓일 수 있어요.",
    objectives=[o("CRAFT", "kaleidoscope_cookery:pork_bone_soup", 1, mod="kaleidoscope_cookery"),
                o("CRAFT", "minecraft:beetroot_soup", 1, mod="!kaleidoscope_cookery"),
                o("CRAFT", "rtshop:cook_potion_health", 1)])
Q['job_cook_7'] = dict(
    title="잔칫상",
    intro="마지막은 잔칫상이에요. 케이크 하나와 황금 당근 2개를 만들고, 요리 3개를 식당 주인에게 팔아 주세요. 손님들이 기다리고 있어요.",
    tips=[],
    progress="케이크 하나와 황금 당근 2개를 만들고, 식당 주인에게 요리 3개를 파세요.",
    done="훌륭한 솜씨예요! 이제 어엿한 요리사예요. 직업 안내인에게 가서 요리사를 고르세요.",
    objectives=[o("CRAFT", "minecraft:cake", 1), o("CRAFT", "minecraft:golden_carrot", 2), o("SELL", "*", 3, at="restaurant", text="요리")])

# 보상 아이템 바꾸기 (나머지는 그대로)
REWARD_ITEMS = {
    # 마법사 4단계: 주문서 + 불꽃 화살 두루마리 (QuestManager 가 진짜 두루마리로 바꾼다)
    'job_mage_4': [{"item": "irons_spellbooks:copper_spell_book", "count": 1, "mod": "irons_spellbooks"},
                   {"item": "irons_spellbooks:scroll", "nbt": "{spell:\"irons_spellbooks:firebolt\"}", "count": 1, "mod": "irons_spellbooks"}],
}


def main():
    d = json.load(open(PATH, encoding='utf-8'))
    seen = set()
    for q in d['quests']:
        new = Q.get(q['id'])
        if not new:
            continue
        seen.add(q['id'])
        tips = new.get('tips', [])
        q['title'] = new['title']
        q['intro'] = both(new['intro'], tips)
        q['progress'] = both(new['progress'], tips)
        q['done'] = new['done']
        q['objectives'] = new['objectives']
        q.pop('prepended', None)
        if q['id'] in REWARD_ITEMS:
            q.setdefault('reward', {})['items'] = REWARD_ITEMS[q['id']]
    missing = set(Q) - seen
    assert not missing, missing
    json.dump(d, open(PATH, 'w', encoding='utf-8'), ensure_ascii=False, indent=2)
    open(PATH, 'a', encoding='utf-8').write('\n')
    print('rewrote', len(seen), 'quests')


if __name__ == '__main__':
    main()
