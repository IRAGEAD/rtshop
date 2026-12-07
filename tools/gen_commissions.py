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
        'id': 'ch1', 'chapter': 1,
        'title': T('첫 네더라이트', 'The First Netherite'),
        'opens': ['story_1_01'],
        'groups': [
            {'name': T('무기', 'Weapons'), 'items': ['epicfight:netherite_longsword', 'epicfight:netherite_tachi', 'epicfight:netherite_greatsword', 'epicfight:netherite_dagger',
                                                    'epicfight:netherite_spear', 'minecraft:netherite_axe', 'paladins:netherite_great_hammer', 'rogues:netherite_double_axe']},
            {'name': T('원거리 · 지팡이', 'Ranged · Staves'), 'items': ['archers:netherite_longbow', 'archers:netherite_heavy_crossbow', 'wizards:staff_netherite_arcane',
                                                                  'wizards:staff_netherite_fire', 'wizards:staff_netherite_frost']},
            {'name': T('갑옷 · 방패', 'Armour · Shield'), 'items': ['minecraft:netherite_helmet', 'minecraft:netherite_chestplate', 'minecraft:netherite_leggings',
                                                                'minecraft:netherite_boots', 'paladins:netherite_kite_shield']},
        ],
        'lore': {
            'epicfight:netherite_longsword': T('긴 칼은 거리를 벌어 주네. 겁 많은 사람에게 맞는 칼이지. 나쁜 뜻은 아닐세.', 'A long blade buys you distance. A sword for the cautious. I mean no insult.'),
            'epicfight:netherite_tachi': T('먼 나라에서 온 모양일세. 휘는 날은 베는 날이지, 찌르는 날이 아니네.', 'A shape from a far land. A curved edge is for cutting, not for thrusting.'),
            'epicfight:netherite_greatsword': T('이걸 휘두르려면 허리부터 단련하게. 칼이 사람을 휘두르는 수가 있네.', 'Train your back before you swing this. Sometimes the sword swings the man.'),
            'epicfight:netherite_dagger': T('짧은 날은 가까이 가야 쓸모가 있네. 가까이 갈 용기가 있는 사람의 칼일세.', 'A short blade is only good up close. It belongs to someone brave enough to get close.'),
            'epicfight:netherite_spear': T('창은 혼자 싸우는 무기가 아닐세. 옆 사람을 믿어야 쓸 수 있지.', 'A spear is not a weapon for fighting alone. You have to trust whoever stands beside you.'),
            'minecraft:netherite_axe': T('나무를 베던 도끼와 사람을 지키는 도끼는 날이 같네. 쓰는 마음이 다를 뿐이지.', 'The axe that fells trees and the axe that guards people share an edge. Only the heart differs.'),
            'paladins:netherite_great_hammer': T('망치는 내 쪽 물건일세. 무겁지만 정직하지. 내리친 만큼 돌아오네.', 'A hammer is my kind of thing. Heavy, but honest. What you strike comes back to you.'),
            'rogues:netherite_double_axe': T('양날 도끼는 물러설 데가 없다는 뜻일세. 앞으로도 뒤로도 날이니까.', "A double axe means there's no stepping back. Edge in front, edge behind."),
            'archers:netherite_longbow': T('활대는 내 일이 아니지만 끝의 쇠는 내가 댔네. 시위를 놓을 때 숨을 참게.', "The stave isn't my trade, but the iron at the tips is mine. Hold your breath when you loose."),
            'archers:netherite_heavy_crossbow': T('쇠뇌는 힘이 모자란 사람도 세게 쏘게 해 주네. 그래서 무섭지.', "A crossbow lets even the weak shoot hard. That's what makes it frightening."),
            'wizards:staff_netherite_arcane': T('지팡이에 쇠를 두르는 건 나도 처음엔 반대했네. 엘리스가 고집을 부려서 말일세.', 'I was against putting iron on a staff at first. Ellis insisted.'),
            'wizards:staff_netherite_fire': T('불 지팡이일세. 내 화로보다 뜨겁다니 좀 섭섭하군.', 'A fire staff. Hotter than my forge, they say. I take that a little personally.'),
            'wizards:staff_netherite_frost': T('서리 지팡이는 손이 시리네. 장갑을 끼고 쥐게.', 'A frost staff chills the hand. Wear gloves when you hold it.'),
            'minecraft:netherite_helmet': T('머리를 지키면 판단을 지키는 걸세. 투구를 아끼지 말게.', "Guard the head and you guard your judgement. Don't skimp on a helmet."),
            'minecraft:netherite_chestplate': T('가슴판은 두 번 두드렸네. 한 번은 쇠를 위해, 한 번은 입을 사람을 위해.', 'I hammered the breastplate twice. Once for the iron, once for whoever wears it.'),
            'minecraft:netherite_leggings': T('다리가 무거우면 도망을 못 가지. 그래서 이건 가볍게 만들었네.', "Heavy legs can't run. So I made these light."),
            'minecraft:netherite_boots': T('신발이 좋아야 오래 서 있네. 싸움은 결국 오래 서 있는 쪽이 이기지.', 'Good boots keep you standing longer. In the end, whoever stands longest wins.'),
            'paladins:netherite_kite_shield': T('방패는 뒤에 선 사람을 위해 드는 걸세. 그걸 잊지 말게.', "You raise a shield for the ones standing behind you. Don't forget that."),
        },
        'again': [{'item': 'minecraft:nether_star,minecraft:netherite_upgrade_smithing_template,irons_spellbooks:dragonskin,minecraft:sculk_catalyst', 'count': 1,
                   'name': T('1장 보스 재료 아무거나', 'any Chapter 1 boss material')},
                  {'item': 'minecraft:diamond', 'count': 8}],
    },
    {
        'id': 'ch2', 'chapter': 2,
        'title': T('무쇠와 루비', 'Wrought Iron and Ruby'),
        'opens': ['story_2_01'],
        'groups': [
            {'name': T('아스널 유니크', 'Arsenal uniques'), 'items': ['arsenal:unique_longsword_sw', 'arsenal:unique_claymore_1', 'arsenal:unique_double_axe_1',
                                                                 'arsenal:unique_hammer_1', 'arsenal:unique_glaive_1', 'arsenal:unique_sickle_1', 'arsenal:unique_shield_1']},
            {'name': T('루비 장비', 'Ruby gear'), 'items': ['rogues:ruby_double_axe', 'paladins:ruby_mace', 'paladins:ruby_claymore', 'archers:ruby_heavy_crossbow',
                                                        'archers:ruby_rapid_crossbow', 'rogues:ruby_glaive']},
            {'name': T('마법검 · 지팡이', 'Spellblades · Staff'), 'items': ['irons_spellbooks:misery', 'irons_spellbooks:boreal_blade', 'irons_spellbooks:pyrium_staff',
                                                                     'irons_spellbooks:keeper_flamberge']},
        ],
        'lore': {
            'arsenal:unique_longsword_sw': T('이름 있는 칼일세. 이름이 있는 물건은 함부로 버리지 않게 되지.', "A named blade. Things with names don't get thrown away lightly."),
            'arsenal:unique_claymore_1': T('두 손으로 쥐는 큰 칼일세. 한 손은 칼을, 한 손은 마음을 붙잡게.', 'A great sword for two hands. One holds the blade, the other holds your nerve.'),
            'arsenal:unique_double_axe_1': T('이 도끼는 숲이 아니라 성문을 베려고 만든 걸세.', "This axe wasn't made for forests. It was made for castle gates."),
            'arsenal:unique_hammer_1': T('망치 머리에 무쇠 거인의 쇠를 조금 섞었네. 그놈만큼 고집이 세지.', "I mixed a little of the Wroughtnaut's iron into the head. It's every bit as stubborn."),
            'arsenal:unique_glaive_1': T('긴 자루 끝의 날은 멀리서 말을 거는 법일세.', 'A blade at the end of a long pole is a way of speaking from a distance.'),
            'arsenal:unique_sickle_1': T('낫은 원래 거두는 물건이네. 무엇을 거둘지는 자네가 정하게.', 'A sickle is for reaping. What you reap is your choice.'),
            'arsenal:unique_shield_1': T('이 방패에는 흠이 셋 있네. 앞 주인이 막아 낸 것들이지. 지우지 않았네.', 'There are three dents in this shield — what the last owner blocked. I left them.'),
            'rogues:ruby_double_axe': T('루비는 피 색이라 싫다는 사람도 있지. 나는 불 색이라 좋네.', 'Some dislike rubies for being the colour of blood. I like them for being the colour of fire.'),
            'paladins:ruby_mace': T('철퇴는 갑옷 위로 때리는 무기일세. 갑옷을 소용없게 만들지.', 'A mace strikes over armour — and makes armour pointless.'),
            'paladins:ruby_claymore': T('루비를 박은 큰 칼일세. 빛을 받으면 칼이 먼저 화를 내지.', 'A great sword set with rubies. Catch the light and the blade gets angry first.'),
            'archers:ruby_heavy_crossbow': T('루비 쇠뇌일세. 시위를 감는 데 시간이 걸리니 한 발을 아끼게.', "A ruby crossbow. It's slow to wind, so make every bolt count."),
            'archers:ruby_rapid_crossbow': T('빨리 쏘는 쇠뇌는 빨리 비네. 화살 주머니를 넉넉히 차게.', 'A quick crossbow empties quickly. Carry a full quiver.'),
            'rogues:ruby_glaive': T('루비 언월도일세. 휘두르는 원이 넓으니 동료와 거리를 두게.', 'A ruby glaive. Its swing is wide — keep your friends at a distance.'),
            'irons_spellbooks:misery': T('이름이 고약하지? 만든 이가 그리 지었다더군. 칼은 이름보다 잘 드니 걱정 말게.', 'Nasty name, isn\'t it? Its maker chose it. The blade cuts better than it sounds.'),
            'irons_spellbooks:boreal_blade': T('북쪽 바람을 담은 칼이라네. 엘리스가 날에 주문을 새겼지. 쇠는 내가 했고.', 'A blade holding the north wind. Ellis carved spells into the edge. The iron was mine.'),
            'irons_spellbooks:pyrium_staff': T('파이리움은 녹는 점이 아주 높네. 내 화로가 사흘을 울었지.', 'Pyrium melts very high. My forge wailed for three days.'),
            'irons_spellbooks:keeper_flamberge': T('물결 날은 상처를 넓히네. 잔인하지만, 싸움을 빨리 끝내 주기도 하지.', 'A wavy edge widens wounds. Cruel — but it ends fights faster.'),
        },
        'again': [{'item': 'block_factorys_bosses:knight_sword,block_factorys_bosses:sandworm_gauntlet,mowziesmobs:ice_crystal,block_factorys_bosses:ice_gauntlet,block_factorys_bosses:dragon_bone',
                   'count': 1, 'mod': 'block_factorys_bosses', 'name': T('2장 보스 재료 아무거나', 'any Chapter 2 boss material')},
                  {'item': 'minecraft:diamond', 'count': 4},
                  {'item': 'minecraft:netherite_ingot', 'count': 1}],
    },
    {
        'id': 'ch3', 'chapter': 3,
        'title': T('얼어붙은 바다의 쇠', 'Iron of the Frozen Sea'),
        'opens': ['story_3_01'],
        'groups': [
            {'name': T('다이아몬드 장비', 'Diamond gear'), 'items': ['wom:diamond_crown', 'wom:diamond_armbracelet', 'wom:diamond_legtopseal', 'wom:diamond_legbottomseal',
                                                                'wom:diamond_greataxe']},
            {'name': T('원거리 유니크', 'Ranged uniques'), 'items': ['miningmaster:air_malachite_bow', 'arsenal:unique_longbow_1', 'arsenal:unique_heavy_crossbow_1']},
            {'name': T('마법검', 'Spellblades'), 'items': ['irons_spellbooks:spellbreaker', 'irons_spellbooks:legionnaire_flamberge', 'irons_spellbooks:amethyst_rapier']},
        ],
        'lore': {
            'wom:diamond_crown': T('다이아 관일세. 쓰면 고개를 숙이기 어렵지. 그게 좋은 일인지는 모르겠네.', "A diamond crown. Hard to bow your head in it. Whether that's good, I can't say."),
            'wom:diamond_armbracelet': T('팔찌라고 얕보지 말게. 화살 하나쯤은 튕겨 내네.', "Don't look down on it for being a bracelet. It will turn an arrow."),
            'wom:diamond_legtopseal': T('다리에 두르는 봉인일세. 무엇을 봉하는지는 입은 사람만 알지.', 'A seal for the legs. What it seals, only the wearer knows.'),
            'wom:diamond_legbottomseal': T('발목의 봉인은 가벼워야 하네. 다이아로 깎아 무게를 덜었지.', 'An ankle seal has to be light. I cut it from diamond to shed the weight.'),
            'wom:diamond_greataxe': T('다이아 날은 갈 일이 거의 없네. 대신 한 번 이가 빠지면 나한테 오게.', 'A diamond edge barely needs sharpening. But if it ever chips, bring it to me.'),
            'miningmaster:air_malachite_bow': T('공기 공작석은 바람을 붙잡아 두는 돌일세. 화살이 그 바람을 타고 가지.', 'Air malachite holds the wind still. The arrow rides it.'),
            'arsenal:unique_longbow_1': T('이름 있는 장궁일세. 시위가 우는 소리를 들어 보게. 다른 활과 다르네.', "A named longbow. Listen to the string sing. It's not like other bows."),
            'arsenal:unique_heavy_crossbow_1': T('배 위에서 쓰던 쇠뇌라더군. 소금물에 절어도 녹이 슬지 않게 손봤네.', "They say it was used aboard ship. I fixed it so salt water won't rust it."),
            'irons_spellbooks:spellbreaker': T('주문을 깨는 칼일세. 엘리스는 이걸 무서워하더군. 그래서 믿을 만하지.', "A blade that breaks spells. Ellis is afraid of it. That's why I trust it."),
            'irons_spellbooks:legionnaire_flamberge': T('군단병의 물결 칼일세. 줄을 맞춰 싸우던 이들의 칼이지. 혼자여도 줄을 생각하게.', 'A legionnaire\'s flamberge, a blade for those who fought in line. Even alone, think of the line.'),
            'irons_spellbooks:amethyst_rapier': T('자수정 세검은 찌르는 칼일세. 크게 휘두르지 말고 한 점만 보게.', "An amethyst rapier is for thrusting. Don't swing wide. Look at one point."),
        },
        'again': [{'item': 'aquamirae:abyssal_amethyst,fdbosses:lightning_core,block_factorys_bosses:kraken_tooth,fdbosses:fire_and_ice_core,aquamirae:frozen_key,fdbosses:justice_core',
                   'count': 1, 'mod': 'aquamirae', 'name': T('3장 보스 재료 아무거나', 'any Chapter 3 boss material')},
                  {'item': 'minecraft:netherite_ingot', 'count': 2}],
    },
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
              'commission_ch4_4': 'story_4_22', 'commission_ch4_5': 'story_4_25', 'commission_ch5_1': 'story_5_03',
              # 3.99.0: 1장 보스는 결계가 없다 — 이야기에서 그 보스 퀘스트 바로 앞 걸음 뒤에 (그 퀘스트와 함께 받을 수 있게)
              'commission_ch1_1': 'story_1_20', 'commission_ch1_2': 'story_1_33', 'commission_ch1_3': 'story_1_38',
              'commission_ch2_1': 'story_2_06a', 'commission_ch2_2': 'story_2_09a', 'commission_ch2_3': 'story_2_11',
              'commission_ch2_4': 'story_2_12', 'commission_ch2_5': 'story_2_18a',
              'commission_ch3_1': 'story_3_07', 'commission_ch3_2': 'story_2_24c', 'commission_ch3_3': 'story_3_17',
              'commission_ch3_4': 'story_2_24j', 'commission_ch3_5': 'story_3_30', 'commission_ch3_6': 'story_3_33a'}
DIAMOND, NETHERITE = 'minecraft:diamond', 'minecraft:netherite_ingot'
ALT_NAME = {'minecraft:wither_skeleton': '위더 스켈레톤', 'minecraft:husk': '허스크', 'minecraft:blaze': '블레이즈', 'minecraft:enderman': '엔더맨',
            'minecraft:stray': '스트레이', 'minecraft:wither': '위더', 'minecraft:polar_bear': '북극곰', 'minecraft:ravager': '파괴수',
            'minecraft:elder_guardian': '엘더 가디언', 'minecraft:warden': '워든', 'minecraft:shulker': '셜커'}


def O(qid, title, boss, boss_name, boss_mod, alt, mats, needs, intro, progress, done, optional=False):
    """의뢰 하나. alt = (모드가 없을 때 대신 잡을 몹, 수) · mats = [(보스 재료, 수, 이름, 모드)] · needs = [(일반 재료, 수, 이름, 모드)]."""
    return {'id': qid, 'bid': qid.split('_')[1], 'title': title, 'boss': boss, 'boss_name': boss_name, 'boss_mod': boss_mod, 'alt': alt,
            'mats': mats, 'needs': needs, 'intro': intro, 'progress': progress, 'done': done, 'optional': optional}


D4 = [(DIAMOND, 4, '다이아몬드', ''), (NETHERITE, 1, '네더라이트 주괴', '')]
N2 = [(NETHERITE, 2, '네더라이트 주괴', '')]
ORDERS_123 = [
    O('commission_ch1_1', '검은 별의 심장', 'minecraft:wither', '위더', '', None, [('minecraft:nether_star', 1, '네더의 별', '')], [(DIAMOND, 6, '다이아몬드', '')],
      '위더를 부르러 간다지? 그놈이 떨어뜨리는 별, 네더의 별을 하나 가져오게. 쇠에 별을 녹이면 날이 쉬이 죽지 않네. 다이아몬드 여섯도. '
      '가져오면 진열대에서 하나 고르게. 값은 그 장비 값의 오분의 일만 받겠네.',
      '위더를 쓰러뜨리고 네더의 별과 다이아몬드를 브람에게 가져가게.',
      '(브람이 별을 불빛에 비춰 본다.) …아직 따뜻하군. 진열대로 오게. 하나 고르게.'),
    O('commission_ch1_2', '이름을 부르는 것의 형판', 'ydtwo:twisted_warden', '뒤틀린 워든', 'ydtwo', ('minecraft:warden', 1),
      [('minecraft:netherite_upgrade_smithing_template', 1, '네더라이트 강화 형판', 'ydtwo'), ('minecraft:sculk_catalyst', 1, '스컬크 촉매', '!ydtwo')], [(DIAMOND, 6, '다이아몬드', '')],
      '깊은 어둠 밑에서 이름을 부르는 놈이 있다더군. 그놈 몸에서 네더라이트 강화 형판이 나온다네. 형판 하나, 다이아몬드 여섯. 형판이 있어야 다이아 날에 네더라이트를 입히지.',
      '이름을 부르는 것을 쓰러뜨리고 형판과 다이아몬드를 브람에게 가져가게.',
      '형판이군. 이걸로 쇠 위에 쇠를 입힐 수 있네. 하나 고르게.'),
    O('commission_ch1_3', '용의 가죽', 'minecraft:ender_dragon', '엔더 드래곤', '', None, [('irons_spellbooks:dragonskin', 1, '용의 가죽', 'irons_spellbooks')], [(DIAMOND, 6, '다이아몬드', '')],
      '끝의 섬의 용 말일세. 그 가죽은 불도 독도 먹지 않는다네. 한 장만 벗겨 오게. 다이아몬드 여섯도. 이게 이 묶음의 마지막 의뢰일세.',
      '엔더 드래곤을 쓰러뜨리고 용의 가죽과 다이아몬드를 브람에게 가져가게.',
      '…용 가죽을 만져 보는 날이 오다니. 이 묶음의 의뢰는 여기까지일세. 남은 것도 원하면 재료와 수수료만 들고 오게. 「다시 의뢰」라고 하면 되네.'),
    O('commission_ch2_1', '헬바르의 검', 'block_factorys_bosses:underworld_knight', '헬바르', 'block_factorys_bosses', ('minecraft:wither_skeleton', 10),
      [('block_factorys_bosses:knight_sword', 1, '헬바르의 검', 'block_factorys_bosses')], D4,
      '저승의 기사 헬바르의 검을 가져오게. 천 년 동안 같은 자리를 지킨 칼일세. 녹여서 새 날로 살려 주고 싶네. 다이아몬드 넷, 네더라이트 주괴 하나도.',
      '헬바르를 쓰러뜨리고 헬바르의 검과 재료를 브람에게 가져가게.',
      '(브람이 이 빠진 날을 손끝으로 훑는다.) …주인을 잘 지켰군. 이제 쉬게 해 주지. 하나 고르게.'),
    O('commission_ch2_2', '모래 속의 건틀릿', 'block_factorys_bosses:sandworm', '시로크', 'block_factorys_bosses', ('minecraft:husk', 10),
      [('block_factorys_bosses:sandworm_gauntlet', 1, '시로크의 건틀릿', 'block_factorys_bosses')], D4,
      '사막 밑의 시로크 말일세. 그놈 몸에 박힌 건틀릿을 가져오게. 모래가 천 년을 갈아 낸 쇠라 결이 곱지. 다이아몬드 넷, 주괴 하나.',
      '시로크를 쓰러뜨리고 시로크의 건틀릿과 재료를 브람에게 가져가게.',
      '모래 냄새가 나는군. 좋은 쇠일세. 하나 고르게.'),
    O('commission_ch2_3', '얼음 결정', 'mowziesmobs:frostmaw', '프로스트모', 'mowziesmobs', ('minecraft:stray', 10),
      [('mowziesmobs:ice_crystal', 1, '얼음 결정', 'mowziesmobs')], D4,
      '얼음을 품은 거인, 프로스트모. 그놈이 품고 있는 얼음 결정을 가져오게. 담금질 물에 넣으면 날이 휘지 않네. 다이아몬드 넷, 주괴 하나.',
      '프로스트모를 쓰러뜨리고 얼음 결정과 재료를 브람에게 가져가게.',
      '(결정을 물통에 넣자 물이 하얗게 언다.) …좋아. 하나 고르게.'),
    O('commission_ch2_4', '장의사의 손', 'block_factorys_bosses:yeti', '스코르', 'block_factorys_bosses', ('minecraft:polar_bear', 2),
      [('block_factorys_bosses:ice_gauntlet', 1, '스코르의 건틀릿', 'block_factorys_bosses')], D4,
      '설원의 장의사 스코르의 건틀릿일세. 죽은 이들을 묻던 손이지. 그 손으로 무기를 쥐면 함부로 휘두르지 않게 되네. 다이아몬드 넷, 주괴 하나.',
      '스코르를 쓰러뜨리고 스코르의 건틀릿과 재료를 브람에게 가져가게.',
      '무거운 손이군. 하나 고르게.'),
    O('commission_ch2_5', '용의 뼈', 'block_factorys_bosses:infernal_dragon', '애쉬로드', 'block_factorys_bosses', ('minecraft:ravager', 1),
      [('block_factorys_bosses:dragon_bone', 1, '용의 뼈', 'block_factorys_bosses')], D4,
      '재가 될 때까지 싸운다는 용, 애쉬로드. 그 뼈를 하나 가져오게. 불 속에서 자란 뼈는 쇠보다 질기네. 다이아몬드 넷, 주괴 하나. 이 묶음의 마지막일세.',
      '애쉬로드를 쓰러뜨리고 용의 뼈와 재료를 브람에게 가져가게.',
      '…아직 열기가 남았군. 이 묶음의 의뢰는 여기까지일세. 남은 것도 원하면 재료와 수수료만 들고 오게. 「다시 의뢰」라고 하면 되네.'),
    O('commission_ch3_1', '빛을 먹는 돌', 'aquamirae:maze_mother', '미로의 어머니', 'aquamirae', ('minecraft:elder_guardian', 1),
      [('aquamirae:abyssal_amethyst', 1, '심연 자수정', 'aquamirae')], N2,
      '얼음 밑 미로의 어머니 말일세. 그 몸에서 심연 자수정이 나온다네. 빛을 먹는 돌이지. 손잡이에 박으면 손이 미끄러지지 않네. 네더라이트 주괴 둘도.',
      '미로의 어머니를 쓰러뜨리고 심연 자수정과 네더라이트 주괴를 브람에게 가져가게.',
      '(브람이 자수정을 등불에 대자 빛이 사라진다.) …정말 먹는군. 하나 고르게.'),
    O('commission_ch3_2', '번개 핵', 'fdbosses:chesed', '케세드', 'fdbosses', ('minecraft:warden', 1),
      [('fdbosses:lightning_core', 1, '번개 핵', 'fdbosses')], N2,
      '이름을 받지 못한 돌, 케세드. 그 속의 번개 핵을 가져오게. 망치에 넣으면 치는 소리가 달라진다네. 주괴 둘도.',
      '케세드를 쓰러뜨리고 번개 핵과 네더라이트 주괴를 브람에게 가져가게.',
      '손이 저리는군. 살아 있는 핵일세. 하나 고르게.'),
    O('commission_ch3_3', '배를 뚫던 이빨', 'block_factorys_bosses:kraken', '크라켄', 'block_factorys_bosses', ('minecraft:elder_guardian', 1),
      [('block_factorys_bosses:kraken_tooth', 1, '크라켄의 이빨', 'block_factorys_bosses')], N2,
      '배를 품는 것, 그 크라켄의 이빨일세. 배 밑창을 뚫던 이빨이니 화살촉으로 그만이지. 주괴 둘.',
      '크라켄을 쓰러뜨리고 크라켄의 이빨과 네더라이트 주괴를 브람에게 가져가게.',
      '이빨 하나가 내 팔뚝만 하군. 하나 고르게.'),
    O('commission_ch3_4', '불과 얼음의 핵', 'fdbosses:malkuth', '말쿠트', 'fdbosses', ('minecraft:elder_guardian', 2),
      [('fdbosses:fire_and_ice_core', 1, '불과 얼음의 핵', 'fdbosses')], N2,
      '베푸는 왕 말쿠트의 핵. 불과 얼음이 한데 들어 있다네. 그걸 쇠에 담을 수 있는지 보고 싶네. 주괴 둘.',
      '말쿠트를 쓰러뜨리고 불과 얼음의 핵과 네더라이트 주괴를 브람에게 가져가게.',
      '한쪽은 뜨겁고 한쪽은 차군. …하나 고르게.'),
    O('commission_ch3_5', '얼어붙은 열쇠', 'aquamirae:captain_cornelia', '코르넬리아', 'aquamirae', ('minecraft:elder_guardian', 1),
      [('aquamirae:frozen_key', 1, '얼어붙은 열쇠', 'aquamirae')], N2,
      '얼어붙은 바다의 선장 코르넬리아. 그 선장이 쥐고 있던 열쇠를 가져오게. 무엇을 잠갔던 열쇠인지는 묻지 않겠네. 주괴 둘.',
      '코르넬리아를 쓰러뜨리고 얼어붙은 열쇠와 네더라이트 주괴를 브람에게 가져가게.',
      '(브람이 열쇠를 한참 쥐고 있다가 내려놓는다.) …이건 녹이지 않고 걸어 두겠네. 대신 다른 쇠로 하나 고르게.'),
    O('commission_ch3_6', '저울의 핵', 'fdbosses:geburah', '게부라', 'fdbosses', ('minecraft:shulker', 8),
      [('fdbosses:justice_core', 1, '정의의 핵', 'fdbosses')], N2,
      '기울지 않는 저울, 게부라. 그 저울의 핵을 가져오게. 저울로 무게를 단 쇠는 정직하지. 주괴 둘. 이 묶음의 마지막일세.',
      '게부라를 쓰러뜨리고 정의의 핵과 네더라이트 주괴를 브람에게 가져가게.',
      '…다 모았군. 이 묶음의 의뢰는 여기까지일세. 남은 것도 원하면 재료와 수수료만 들고 오게. 「다시 의뢰」라고 하면 되네.'),
]


def from_old(o):
    """3.98.0 의 4장 · 종장 의뢰(튜플)를 일반 꼴로 — 나오는 퀘스트는 3.98.0 과 같다."""
    qid, bid, title, boss, boss_name, mat, mat_name, alt, ingots, gems, prev, optional, intro, progress, done = o
    return O(qid, title, boss, boss_name, 'cataclysm', alt, [(mat, 1, mat_name, 'cataclysm')],
             [(NETHERITE, ingots, '네더라이트 주괴', ''), (RARE, gems, '희귀 보석', 'miningmaster')], intro, progress, done, optional)


def quest(o, index, total, prev):
    b = next(x for x in BUNDLES if x['id'] == o['bid'])
    chain = '장비 의뢰 · %s (%d/%d)' % (b['title']['ko'], index, total)
    req = [prev] if prev else []
    req.append(SEAL_AFTER[o['id']] if o['id'] in SEAL_AFTER else HIDDEN_SCYLLA)
    q = {'id': o['id'], 'chain': chain, 'order': 9000 + b['chapter'] * 10 + index, 'title': o['title'], 'giver': NPC,
         'requires': req, 'intro': o['intro'], 'progress': o['progress'], 'done': o['done'], 'objectives': []}

    def ob(kind, target, count, text, mod):
        x = {'type': kind, 'target': target, 'count': count, 'text': text}
        if mod:
            x['mod'] = mod
        q['objectives'].append(x)

    ob('KILL', o['boss'], 1, o['boss_name'], o['boss_mod'])
    if o['alt']:
        ob('KILL', o['alt'][0], o['alt'][1], ALT_NAME[o['alt'][0]], '!' + o['boss_mod'])
    for item, n, name, mod in o['mats'] + o['needs']:
        ob('DELIVER', item, n, name, mod)
    return q


def main():
    orders_by = {}
    for o in ORDERS_123 + [from_old(t) for t in ORDERS]:
        orders_by.setdefault(o['bid'], []).append(o)
    bundles = []
    for b in BUNDLES:
        x = dict(b)
        x['orders'] = [{'quest': o['id'], 'optional': o['optional']} for o in orders_by[b['id']]]
        bundles.append(x)
    cfg = {'_help': '대장장이 브람의 장비 의뢰 (3.98.0). bundles: 묶음마다 장비(groups) · 내력(lore) · 의뢰 사슬(orders = quests/commissions.json 의 퀘스트, optional 은 사슬이 끝나는 데 필요 없음) · '
                    '다시 의뢰 재료(again — item 은 「가,나」 = 그 가운데 아무거나). opens: 이 퀘스트를 받았거나 끝냈으면 묶음이 보임. feePct: 고른 장비 상점 값의 몫(수수료). 고친 뒤 /rtshop reload.',
           'version': 2, 'feePct': 20, 'bundles': bundles}   # 3.99.0: 판 2 — 1~3장 묶음 (운영자가 더한 묶음은 그대로, 같은 id 는 새 판으로)
    with open(os.path.join(RES, 'commissions.json'), 'w', encoding='utf-8') as f:
        json.dump(cfg, f, ensure_ascii=False, indent=1)
    quests = []
    for b in BUNDLES:
        os_ = orders_by[b['id']]
        for i, o in enumerate(os_):
            quests.append(quest(o, i + 1, len(os_), os_[i - 1]['id'] if i > 0 else None))
    qf = {'_help': '대장장이 브람의 장비 의뢰 사슬 (3.98.0, tools/gen_commissions.py 로 만듦). 끝내면 그 묶음에서 장비 하나를 고를 권리를 얻는다 (config/rtshop/commissions.json).',
          'version': 1, 'npcs': [], 'quests': quests}
    with open(os.path.join(RES, 'quests', 'commissions.json'), 'w', encoding='utf-8') as f:
        json.dump(qf, f, ensure_ascii=False, indent=1)
    print(len(bundles), 'bundles,', sum(len(g['items']) for b in bundles for g in b['groups']), 'items,', len(quests), 'order quests')


if __name__ == '__main__':
    main()
