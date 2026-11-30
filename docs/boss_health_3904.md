# 보스별 체력 표 (3.90.4, Q-1)

모드팩 전체 시험(run 46331038727)에서 보스를 실제로 세워 잰 값입니다 (혼자 싸울 때 · 그 모드의 기본 설정).
같은 표가 시험 결과의 `diag.txt` 「== bosses」 구역에 매번 찍힙니다 (test/PackDiag).

배율은 `config/rtshop/party.json` 의 `bossHealthMul` 에 적습니다: `"엔티티 ID": 배율` (1 = 그대로, 0.5 = 절반, 2 = 두 배).
최대 체력을 바꾸지 않고 받는 피해를 배율로 나누는 방식이라 체력 막대의 숫자는 그대로입니다. 인원별 보정(둘째 사람부터 한 명마다 +120%)과 곱해집니다. 레이드 보스는 레이드의 배율만 씁니다.

사용자가 표를 보고 정한 값 (11-30 10:4x): **선장 카스 300 → 240 (×0.8)**, **위더 600 → 450 (×0.75)**, 나머지는 그대로 (일루저너 1,000 유지).

| 보스 | ID | 체력 | 방어 | 공격 | 배율 | 적용 뒤 |
|---|---|---|---|---|---|---|
| 선장 카스 (밤의 망령) | bosses_of_mass_destruction:lich | 300 | 0 | 9 | **0.8** | **240** |
| 위더 | minecraft:wither | 600 | 0 | 2 | **0.75** | **450** |
| 소환사 (BOMD 없을 때의 카스) | minecraft:evoker | 24 | 0 | 2 | 1 | 24 |
| 엘더 가디언 | minecraft:elder_guardian | 80 | 0 | 8 | 1 | 80 |
| 엔더 드래곤 | minecraft:ender_dragon | 200 | 0 | 10 | 1 | 200 |
| 워든 | minecraft:warden | 500 | 0 | 30 | 1 | 500 |
| 뒤틀린 워든 | ydtwo:twisted_warden | 500 | 10 | 20 | 1 | 500 |
| 강철의 기사 (호르스) | mowziesmobs:ferrous_wroughtnaut | 40 | 0 | 30 | 1 | 40 |
| 프로스트모 | mowziesmobs:frostmaw | 250 | 0 | 10 | 1 | 250 |
| 태양조 | mowziesmobs:umvuthi | 150 | 0 | 2 | 1 | 150 |
| 조각가 통비 | mowziesmobs:sculptor | 140 | 0 | 10 | 1 | 140 |
| 엘로코사 하울러 | mowziesmobs:elokosa_howler | 20 | 0 | 6 | 1 | 20 |
| 헬바르 (저승의 기사) | block_factorys_bosses:underworld_knight | 250 | 0 | 15 | 1 | 250 |
| 스코르 (예티) | block_factorys_bosses:yeti | 250 | 2 | 18 | 1 | 250 |
| 시로크 (모래벌레) | block_factorys_bosses:sandworm | 150 | 20 | 10 | 1 | 150 |
| 애쉬로드 (지옥의 용) | block_factorys_bosses:infernal_dragon | 250 | 15 | 14 | 1 | 250 |
| 네라키스 (크라켄) | block_factorys_bosses:kraken | 500 | 20 | 10 | 1 | 500 |
| 미로의 어머니 | aquamirae:maze_mother | 100 | 6 | 5 | 1 | 100 |
| 코르넬리아 선장 | aquamirae:captain_cornelia | 200 | 16 | 1 | 1 | 200 |
| 네더라이트 괴수 | cataclysm:netherite_monstrosity | 600 | 12 | 25 | 1 | 600 |
| 엔더 가디언 | cataclysm:ender_guardian | 333 | 20 | 16 | 1 | 333 |
| 하빈저 | cataclysm:the_harbinger | 390 | 12 | 9 | 1 | 390 |
| 리바이어던 | cataclysm:the_leviathan | 400 | 10 | 15 | 1 | 400 |
| 고대의 잔재 | cataclysm:ancient_remnant | 450 | 12 | 25 | 1 | 450 |
| 말레딕투스 | cataclysm:maledictus | 420 | 10 | 13 | 1 | 420 |
| 이그니스 | cataclysm:ignis | 450 | 10 | 14 | 1 | 450 |
| 스킬라 | cataclysm:scylla | 390 | 12 | 18 | 1 | 390 |
| 일루저너 (히든) | illusioner:illusioner | 1000 | 0 | 2 | 1 | 1000 |
| 옵시딜리스 (월드 보스) | bosses_of_mass_destruction:obsidilith | 300 | 14 | 16 | 1 | 300 |
| 지옥의 건틀릿 (월드 보스) | bosses_of_mass_destruction:gauntlet | 250 | 8 | 16 | 1 | 250 |
| 공허의 꽃 (월드 보스) | bosses_of_mass_destruction:void_blossom | 350 | 4 | 12 | 1 | 350 |

- 케세드 · 말쿠트 · 게부라(Qliphoth Awakening)는 직접 때리는 보스가 아니라 배율 대상이 아닙니다 (세워 본 개체의 체력은 10 · 20 · 20 — 뜻 없는 값).
- 위더 600 은 바닐라(300)가 아니라 모드팩의 다른 모드가 올린 값입니다.
- 공격 칸은 그 몹의 「공격력 속성」일 뿐이고, 실제 피해는 기술마다 다릅니다 (카스의 화살 9 · 위더의 해골 등).
- 사용자의 모드팩에서 그 모드의 설정 파일로 체력을 바꿔 두었다면 이 표와 다를 수 있습니다.
