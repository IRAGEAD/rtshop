#!/usr/bin/env python3
"""EC-4 장비 의뢰 (3.98.0) — 대장장이 브람의 의뢰 묶음 · 의뢰 사슬 퀘스트를 만든다.
python3 tools/gen_commissions.py
  → src/main/resources/rtshop_defaults/commissions.json          (묶음: 장비 · 갈래 · 내력 · 다시 의뢰 재료)
  → src/main/resources/rtshop_defaults/quests/commissions.json   (의뢰 사슬: 보스 처치 + 재료 납품 퀘스트, 주는 사람 shop_blacksmith)
고른 것 (사용자 12-07 22:08 「추천대로」, docs/plan_gear_1207.md): A 나 — 묶음마다 의뢰 사슬, 하나 끝낼 때마다 묶음에서 장비 하나를 고름,
사슬이 끝나면 「다시 의뢰」(재료 + 수수료) / B 수수료 = 고른 장비 상점 값의 20% (고를 때 냄) / C 재료 = 그 장 보스 재료 1 + 생활 직업 1~2시간 어치.
브람의 말투: 하게체, 짧고 무뚝뚝 (~네, ~게, ~일세).
"""
import json, os

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
RES = os.path.join(ROOT, 'src', 'main', 'resources', 'rtshop_defaults')
NPC = 'shop_blacksmith'
RARE = 'miningmaster:divine_beryl,miningmaster:air_malachite'   # 희귀 보석 (강화 표의 #gem_rare)


def T(ko, en):
    return {'ko': ko, 'en': en}


# ---------------------------------------------------------------- 묶음

BUNDLES = [
    {
        'id': 'ch4', 'chapter': 4,
        'title': T('이름 없는 아들의 대장간', "The Nameless Son's Forge"),
        'opens': ['story_4_01'],
        'groups': [
            {'name': T('무기', 'Weapons'), 'items': ['irons_spellbooks:twilight_gale', 'irons_spellbooks:hellrazor', 'wom:blackstar', 'wom:moonless',
                                                    'wom:tormented_mind', 'wom:netherite_greataxe']},
            {'name': T('네더라이트 갑옷', 'Netherite armour'), 'items': ['wom:netherite_mask', 'wom:netherite_manicle', 'wom:netherite_belt', 'wom:netherite_chains']},
            {'name': T('에메랄드 갑옷', 'Emerald armour'), 'items': ['wom:emerald_earrings', 'wom:emerald_chakra', 'wom:emerald_tasset', 'wom:emerald_anklebracelet']},
        ],
        'lore': {
            'irons_spellbooks:twilight_gale': T('코르넬리아의 배가 가라앉던 밤, 바다에서 건진 바람을 식혀 두드렸지. 휘두르면 바람이 먼저 가네.',
                                                "I cooled and hammered a wind pulled from the sea the night Cornelia's ship went down. Swing it and the wind goes first."),
            'irons_spellbooks:hellrazor': T('불을 품은 칼일세. 날이 붉어지면 쉬게 하게. 칼도 숨은 쉬어야 하네.',
                                            'A blade that holds fire. When the edge turns red, let it rest. Even a blade has to breathe.'),
            'wom:blackstar': T('검은 별이 떨어진 자리에서 캔 쇠라고 들었네. 무겁지만 거짓말은 안 하는 칼이지.',
                               'They say its iron was dug where the black star fell. Heavy, but an honest blade.'),
            'wom:moonless': T('달이 없는 밤에 벼린 칼일세. 빛을 받지 않으니 적이 날을 못 보지.',
                              'Forged on a moonless night. It catches no light, so the enemy never sees the edge.'),
            'wom:tormented_mind': T('이걸 만든 이는 잠을 못 잤다더군. 칼이 그 사람 대신 울지.',
                                    'Whoever made this could not sleep, they say. The blade cries in their place.'),
            'wom:netherite_greataxe': T('도끼는 정직하네. 휘두른 만큼만 벤다. 네더라이트라 덜 무디지.',
                                        'An axe is honest. It cuts as much as you swing. Netherite keeps it from dulling.'),
            'wom:netherite_mask': T('얼굴을 가리면 겁도 가려지네. 그게 가면의 일일세.', 'Hide the face and you hide the fear too. That is what a mask is for.'),
            'wom:netherite_manicle': T('팔목을 묶는 쇠지만 묶이는 건 상대 칼일세.', 'Iron that binds the wrists — but it is the enemy blade that ends up bound.'),
            'wom:netherite_belt': T('허리가 버티면 몸이 버티네. 내가 아는 가장 쓸모 있는 갑옷일세.',
                                    'If the waist holds, the body holds. The most useful armour I know.'),
            'wom:netherite_chains': T('사슬은 끊기라고 있는 게 아닐세. 발을 땅에 묶어 두라고 있지.',
                                      'Chains are not there to be broken. They keep your feet on the ground.'),
            'wom:emerald_earrings': T('에메랄드는 소리를 듣네. 귀에 달면 뒤에서 오는 것도 들리지.',
                                      'Emeralds listen. Wear them at the ear and you hear what comes from behind.'),
            'wom:emerald_chakra': T('가슴에 둥근 걸 대면 마음이 둥글어진다고들 하지. 나는 모르겠네. 화살은 막더군.',
                                    'They say a round thing on the chest rounds the heart. I would not know. It stops arrows.'),
            'wom:emerald_tasset': T('다리를 지키는 비늘일세. 무릎을 꿇어도 무너지지 않게.', 'Scales for the legs. So you do not fall even when you kneel.'),
            'wom:emerald_anklebracelet': T('발목의 쇠가 가벼우면 발이 빨라지네. 도망칠 때도, 쫓을 때도.',
                                           'Light iron at the ankle makes the feet quick. For running away, and for giving chase.'),
        },
        'again': [{'item': ','.join(['cataclysm:monstrous_horn', 'cataclysm:ancient_metal_block', 'cataclysm:witherite_block', 'cataclysm:gauntlet_of_guard',
                                     'cataclysm:cursium_ingot', 'cataclysm:tidal_claws']), 'count': 1, 'mod': 'cataclysm',
                   'name': T('4장 보스 재료 아무거나', 'any Chapter 4 boss material')},
                  {'item': 'minecraft:netherite_ingot', 'count': 2},
                  {'item': RARE, 'count': 1, 'mod': 'miningmaster', 'name': T('희귀 보석', 'rare gem')}],
    },
    {
        'id': 'ch5', 'chapter': 5,
        'title': T('불꽃의 왕좌', 'The Throne of Flame'),
        'opens': ['story_5_01'],
        'groups': [
            {'name': T('맨 위의 장비', 'The finest gear'), 'items': ['wom:jabberwocky', 'wom:antitheus', 'wom:orbit', 'wom:satsujin', 'wom:demon_bracelet']},
        ],
        'lore': {
            'wom:jabberwocky': T('이름을 부르면 대답하는 칼이라더군. 나는 아직 못 들어 봤네. 자네는 들을지도 모르지.',
                                 'A blade that answers when you call its name, they say. I have not heard it yet. You might.'),
            'wom:antitheus': T('신에게 맞서려고 만든 칼일세. 신이 없는 세상에서는 사람을 지키는 데 쓰게.',
                               'Made to stand against a god. In a world without gods, use it to guard people.'),
            'wom:orbit': T('지팡이 끝의 구슬이 제 길을 도네. 주문도 그 길을 따라 돌지.', 'The orb at the tip runs its own course. Spells follow it round.'),
            'wom:satsujin': T('먼 나라의 칼일세. 한 번 뽑으면 거두기 전에 끝을 보라는 칼이지.',
                              'A blade from a far land. Draw it once and it asks you to see things through before you sheathe it.'),
            'wom:demon_bracelet': T('주먹으로 싸우는 이들의 팔찌일세. 악마라는 이름은 적이 붙였지.',
                                    'A bracelet for those who fight with their fists. The enemy gave it the name demon.'),
        },
        'again': [{'item': 'cataclysm:ignitium_ingot,cataclysm:essence_of_the_storm,cataclysm:lacrima', 'count': 1, 'mod': 'cataclysm',
                   'name': T('종장 보스 재료 아무거나', 'any Finale boss material')},
                  {'item': 'minecraft:netherite_ingot', 'count': 3},
                  {'item': RARE, 'count': 2, 'mod': 'miningmaster', 'name': T('희귀 보석', 'rare gem')}],
    },
]

# ---------------------------------------------------------------- 의뢰 사슬 (퀘스트)
# (퀘스트 id, 묶음, 제목, 보스, 보스 이름, 보스 재료, 재료 이름, 모드 없을 때 대신 잡을 몹, 주괴 수, 보석 수, 앞 퀘스트(없으면 묶음의 opens), 고를 수 있음(사슬 밖), intro, progress, done)
ORDERS = [
    ('commission_ch4_1', 'ch4', '괴수의 뿔', 'cataclysm:netherite_monstrosity', '네더라이트 괴수', 'cataclysm:monstrous_horn', '괴물의 뿔', ('minecraft:wither_skeleton', 8), 2, 1, None, False,
     '네더라이트 괴수의 뿔을 가져오게. 그 뿔은 용암을 품고도 식지 않네. 녹여서 쇠에 섞으면 묵직해지지. 네더라이트 주괴 둘, 희귀 보석 하나도. '
     '가져오면 진열대에서 하나 고르게. 값은 그 장비 값의 오분의 일만 받겠네.',
     '네더라이트 괴수를 쓰러뜨리고 뿔과 재료를 브람에게 가져가게.',
     '(브람이 뿔을 손등으로 두드린다.) …속이 찼군. 좋네. 진열대로 오게. 하나 고르게.'),
    ('commission_ch4_2', 'ch4', '고대 금속', 'cataclysm:ancient_remnant', '고대 잔해', 'cataclysm:ancient_metal_block', '고대 금속 덩어리', ('minecraft:husk', 10), 2, 1, 'commission_ch4_1', False,
     '사막의 문지기가 지키던 쇠가 있네. 고대 금속이라 부르지. 천 년을 모래 속에 있어도 녹이 안 슬었어. 한 덩이 가져오게. 주괴 둘, 보석 하나도.',
     '고대 잔해를 쓰러뜨리고 고대 금속 덩어리와 재료를 브람에게 가져가게.',
     '천 년 묵은 쇠라. …두드려 보니 소리가 다르군. 진열대에서 하나 고르게.'),
    ('commission_ch4_3', 'ch4', '위더라이트', 'cataclysm:the_harbinger', '하빈저', 'cataclysm:witherite_block', '위더라이트 덩어리', ('minecraft:blaze', 8), 2, 1, 'commission_ch4_2', False,
     '하빈저의 가슴에서 나온 쇠는 식지 않네. 식지 않는 쇠는 두드릴 시간이 길다는 뜻이지. 위더라이트 한 덩이면 되네. 주괴 둘, 보석 하나도.',
     '하빈저를 쓰러뜨리고 위더라이트 덩어리와 재료를 브람에게 가져가게.',
     '…아직도 뜨겁군. 이걸로 날을 세우면 한 철은 가겠어. 하나 고르게.'),
    ('commission_ch4_4', 'ch4', '수호의 건틀릿', 'cataclysm:ender_guardian', '엔더 가디언', 'cataclysm:gauntlet_of_guard', '수호의 건틀릿', ('minecraft:enderman', 8), 2, 1, 'commission_ch4_3', False,
     '엔더 가디언이 끼던 건틀릿을 가져오게. 아무것도 들여보내지 않으려고 만든 쇠일세. 녹여서 갑옷 안쪽에 대면 좋지. 주괴 둘, 보석 하나도.',
     '엔더 가디언을 쓰러뜨리고 수호의 건틀릿과 재료를 브람에게 가져가게.',
     '(브람이 건틀릿을 한참 들여다본다.) 이걸 녹이자니 아깝군. …그래도 약속은 약속일세. 하나 고르게.'),
    ('commission_ch4_5', 'ch4', '저주 주괴', 'cataclysm:maledictus', '말레딕투스', 'cataclysm:cursium_ingot', '저주 주괴', ('minecraft:stray', 10), 2, 1, 'commission_ch4_4', False,
     '마지막일세. 말레딕투스의 저주 주괴. 차가운 쇠라 맨손으로 쥐지 말게. 다루는 법은 내가 아네. 주괴 둘, 보석 하나도.',
     '말레딕투스를 쓰러뜨리고 저주 주괴와 재료를 브람에게 가져가게.',
     '…다 모았군. 이 묶음의 의뢰는 여기까지일세. 남은 것도 원하면 재료와 수수료만 들고 오게. 「다시 의뢰」라고 하면 되네.'),
    ('commission_ch5_1', 'ch5', '이그니티움', 'cataclysm:ignis', '이그니스', 'cataclysm:ignitium_ingot', '이그니티움 주괴', ('minecraft:wither', 1), 3, 2, None, False,
     '이그니스의 쇠, 이그니티움. 그 불은 꺼지지 않네. 나도 이건 처음 다뤄 보네. 한 덩이에 주괴 셋, 보석 둘. 가져오면 맨 위의 것 하나를 두드려 주겠네.',
     '이그니스를 쓰러뜨리고 이그니티움 주괴와 재료를 브람에게 가져가게.',
     '…손이 떨리는군. 대장장이로 마흔 해를 살았어도. 하나 고르게. 남은 것은 재료와 수수료만 들고 오면 되네.'),
    ('commission_ch5_2', 'ch5', '폭풍의 정수', 'cataclysm:scylla', '스킬라', 'cataclysm:essence_of_the_storm', '폭풍의 정수', None, 3, 2, 'commission_ch5_1', True,
     '폭풍의 여제를 만났다고? …그렇다면 그 정수를 가져오게. 바다를 뒤집는 힘을 쇠에 가둘 수 있는지 나도 보고 싶네.',
     '스킬라를 쓰러뜨리고 폭풍의 정수와 재료를 브람에게 가져가게.',
     '(브람이 정수를 모루 위에 올려놓자 쇠가 잠깐 운다.) …들었나. 하나 더 고르게.'),
]
HIDDEN_SCYLLA = 'hidden_scylla_5'
# 3.98.0: 의뢰는 이야기에서 그 보스의 결계를 푸는 퀘스트(표식 seal_…)를 끝낸 뒤에 받는다 (결계 안의 보스를 먼저 잡으라고 하지 않게 — Test3921 「sealed boss」).
#   이야기의 그 보스 퀘스트와 함께 받으면 한 번 잡아 둘 다 채운다.
SEAL_AFTER = {'commission_ch4_1': 'story_4_04', 'commission_ch4_2': 'story_4_08', 'commission_ch4_3': 'story_4_13',
              'commission_ch4_4': 'story_4_22', 'commission_ch4_5': 'story_4_25', 'commission_ch5_1': 'story_5_03'}


def quest(o, index, total):
    qid, bid, title, boss, boss_name, mat, mat_name, alt, ingots, gems, prev, optional, intro, progress, done = o
    b = next(x for x in BUNDLES if x['id'] == bid)
    chain = '장비 의뢰 · %s (%d/%d)' % (b['title']['ko'], index, total)
    req = [prev] if prev else []
    req.append(SEAL_AFTER[qid] if qid in SEAL_AFTER else HIDDEN_SCYLLA)
    q = {'id': qid, 'chain': chain, 'order': 9000 + b['chapter'] * 10 + index, 'title': title, 'giver': NPC,
         'requires': req, 'intro': intro, 'progress': progress, 'done': done, 'objectives': []}
    q['objectives'].append({'type': 'KILL', 'target': boss, 'count': 1, 'text': boss_name, 'mod': 'cataclysm'})
    if alt:
        q['objectives'].append({'type': 'KILL', 'target': alt[0], 'count': alt[1], 'text': {'minecraft:wither_skeleton': '위더 스켈레톤', 'minecraft:husk': '허스크',
                                                                                          'minecraft:blaze': '블레이즈', 'minecraft:enderman': '엔더맨',
                                                                                          'minecraft:stray': '스트레이', 'minecraft:wither': '위더'}[alt[0]], 'mod': '!cataclysm'})
    q['objectives'].append({'type': 'DELIVER', 'target': mat, 'count': 1, 'text': mat_name, 'mod': 'cataclysm'})
    q['objectives'].append({'type': 'DELIVER', 'target': 'minecraft:netherite_ingot', 'count': ingots, 'text': '네더라이트 주괴'})
    q['objectives'].append({'type': 'DELIVER', 'target': RARE, 'count': gems, 'text': '희귀 보석', 'mod': 'miningmaster'})
    return q


def main():
    orders_by = {}
    for o in ORDERS:
        orders_by.setdefault(o[1], []).append(o)
    bundles = []
    for b in BUNDLES:
        x = dict(b)
        x['orders'] = [{'quest': o[0], 'optional': o[11]} for o in orders_by[b['id']]]
        bundles.append(x)
    cfg = {'_help': '대장장이 브람의 장비 의뢰 (3.98.0). bundles: 묶음마다 장비(groups) · 내력(lore) · 의뢰 사슬(orders = quests/commissions.json 의 퀘스트, optional 은 사슬이 끝나는 데 필요 없음) · '
                    '다시 의뢰 재료(again — item 은 「가,나」 = 그 가운데 아무거나). opens: 이 퀘스트를 받았거나 끝냈으면 묶음이 보임. feePct: 고른 장비 상점 값의 몫(수수료). 고친 뒤 /rtshop reload.',
           'version': 1, 'feePct': 20, 'bundles': bundles}
    with open(os.path.join(RES, 'commissions.json'), 'w', encoding='utf-8') as f:
        json.dump(cfg, f, ensure_ascii=False, indent=1)
    quests = []
    for bid, os_ in orders_by.items():
        for i, o in enumerate(os_):
            quests.append(quest(o, i + 1, len(os_)))
    qf = {'_help': '대장장이 브람의 장비 의뢰 사슬 (3.98.0, tools/gen_commissions.py 로 만듦). 끝내면 그 묶음에서 장비 하나를 고를 권리를 얻는다 (config/rtshop/commissions.json).',
          'version': 1, 'npcs': [], 'quests': quests}
    with open(os.path.join(RES, 'quests', 'commissions.json'), 'w', encoding='utf-8') as f:
        json.dump(qf, f, ensure_ascii=False, indent=1)
    print(len(bundles), 'bundles,', sum(len(g['items']) for b in bundles for g in b['groups']), 'items,', len(quests), 'order quests')


if __name__ == '__main__':
    main()
