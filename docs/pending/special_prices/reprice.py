# 4.9.6 특수 능력 모드 아이템 값 제안 (사용자 12-12 20:33)
import json
NOW = {}
for l in open('/tmp/bs.txt', encoding='utf-8'):
    if l.startswith('#') or '|' not in l: continue
    p = [x.strip() for x in l.split('|')]
    NOW[p[0].split(' ')[0]] = (p[1], p[4])
R = []  # (id, proposed, tier, reason)
def a(i, v, t, why): R.append((i, v, t, why))
# --- Weapons of Miracles (고유 무기 · 저마다의 고유 스킬과 동작)
a('wom:solar', 380000, 'S', '네더라이트 주괴 5 + 영원한 불의 비전(블레이즈 2.5%) · 불붙이고 터뜨리는 고유 스킬 + 화염 구체 주문 (지금 값은 재료값보다 낮음)')
a('wom:napoleon', 380000, 'S', '네더라이트 주괴 5 + 영원한 불의 비전 + 보루의 큰 원통 · 6발 장전 · 막기를 뚫는 과충전 총검')
a('wom:antitheus', 400000, 'S', '악마의 인장 + 네더의 별(위더 뒤) · 악마 변신 · 시듦 받은 적을 처형하며 회복')
a('wom:nova', 220000, 'A', '사울로몽크 처치 보상 · 두 자루 한 쌍 · 고유 스킬 섬광 난도질 (지금 3,250)')
a('wom:blackstar', 260000, 'A', '사울로몽크 처치 보상 · 피해 9 (최고 등급) · 고유 스킬')
a('wom:ruine', 180000, 'A', '요새 상자 · 대상 둘레로 순간이동 · 엔더의 손으로 붙잡고 느리게 하는 고유 스킬')
a('wom:tormented_mind', 160000, 'B', '전초기지 · 저택 상자 · 피해 9 · 분노를 모으는 고유 스킬')
a('wom:moonless', 150000, 'B', '사막 피라미드 상자 · 표식 뒤 쌓인 피해를 터뜨리는 고유 스킬')
a('wom:agony', 130000, 'B', '던전 상자 · 맞힐수록 쌓이는 3배 낙하 공격')
a('wom:evil_tachi', 130000, 'B', '영혼 모래 골짜기의 사악한 해골이 드물게 · 피해 8 · 돌진 스킬 (지금 9,750)')
a('wom:herrscher', 120000, 'B', '바다 유적 상자 · 춤추는 칼날 · 게제츠와 함께 들면 방패 공격이 섞인 다른 동작')
a('wom:gesetz', 110000, 'B', '헤르셔의 짝 방패 · 막을수록 쌓이는 충전 · 피해 저항 · 회전 공격 · 자동 반격')
a('wom:hollow_longsword', 60000, 'C', '할로우 처치 보상 · 피해 7 · 고유 스킬 없음 (장검 동작)')
a('wom:netherite_staff', 50000, 'C', '재료값 22,150 보다 낮게 팔리던 것 · 모든 지팡이의 회오리 8연타 스킬')
a('wom:diamond_staff', 12000, 'C', '회오리 8연타 스킬 · 다이아 등급')
a('wom:iron_staff', 2000, 'C', '회오리 8연타 스킬 · 철 등급')
a('wom:golden_staff', 2000, 'C', '회오리 8연타 스킬 · 금 등급')
# --- 내리는 것 (계산식이 공격 속도를 너무 크게 봐서 터무니없이 높던 것)
a('wom:jabberwocky', 120000, '↓', '라이칸스 발톱 · 털 + 철로 만드는 발톱 장갑 · 빠른 연타 (지금 457,750 — 공격 속도 3.75 를 계산식이 너무 크게 봄)')
a('wom:iron_greataxe', 15000, '↓', '철 대도끼가 89,000 (다이아 대검 42,500 보다 비쌈) → 철 등급으로')
a('wom:diamond_greataxe', 60000, '↓', '다이아 대도끼 147,750 → 다이아 등급으로 (네더라이트 대도끼는 그대로)')
# --- Iron's Spells 'n Spellbooks
a('irons_spellbooks:misery', 120000, 'A', '위더 해골 8단계가 깃든 고유 무기')
a('irons_spellbooks:amethyst_rapier', 150000, 'A', '메아리 치기 5단계가 깃든 고유 무기')
a('irons_spellbooks:boreal_blade', 110000, 'B', '동상 3단계가 깃든 고유 무기')
a('irons_spellbooks:staff_of_the_nines', 80000, 'B', '주문력이 높은 고유 지팡이')
a('irons_spellbooks:hither_thither_wand', 60000, 'B', '차원문 주문이 깃든 지팡이 (두 곳 사이를 오감)')
a('irons_spellbooks:magehunter', 60000, 'B', '고유 무기 (지금 13,000)')
a('irons_spellbooks:lightning_rod', 40000, 'C', '고유 지팡이 (지금 8,650)')
a('irons_spellbooks:ice_staff', 30000, 'C', '얼음 주문력 지팡이')
a('irons_spellbooks:netherite_mage_helmet', 50000, 'C', '재료값(약 21,500)과 같은 값에 팔리던 마법사 네더라이트 갑옷 → 재료값의 2배 이상')
a('irons_spellbooks:netherite_mage_boots', 50000, 'C', '〃')
a('irons_spellbooks:netherite_mage_chestplate', 60000, 'C', '〃')
a('irons_spellbooks:netherite_mage_leggings', 55000, 'C', '〃')
# --- Arsenal (RPG 시리즈 5단계 전설 무기 — 만들 수 없고 상자에서만, 모두 패시브 주문)
for t, v in [('staff_damage', 120000), ('staff_heal', 120000), ('shield', 120000), ('spear', 150000), ('dagger', 150000), ('hammer', 170000), ('sickle', 170000),
             ('claymore', 180000), ('double_axe', 190000), ('mace', 190000), ('longsword', 190000), ('glaive', 190000), ('longbow', 200000), ('heavy_crossbow', 200000)]:
    for i in NOW:
        if i.startswith('arsenal:unique_' + t + '_') or i == 'arsenal:unique_' + t + '_sw':
            a(i, v, 'A', 'RPG 시리즈 5단계 전설 무기 (만들 수 없음 · 상자에서만) · 패시브 주문이 붙음')
# --- Mining Master (보석 효과)
for g in ['fire_ruby_sword', 'ice_sapphire_sword', 'lucky_citrine_sword', 'power_pyrite_sword', 'spirit_garnet_sword']:
    a('miningmaster:' + g, 45000, 'C', '보석 효과(불 · 얼음 · 행운 · 힘 · 영혼)가 붙은 검')
a('miningmaster:ultima_sword', 120000, 'B', '보석 효과를 모두 가진 검')
for g in ['haste_peridot_axe', 'kinetic_opal_axe', 'power_pyrite_axe']:
    a('miningmaster:' + g, 45000, 'C', '재료값(13,000 ~ 20,500)보다 훨씬 낮은 1,850 에 팔리던 보석 도끼')
a('miningmaster:ultima_axe', 60000, 'C', '재료값 20,250 보다 낮게 팔리던 것')
a('miningmaster:paragon_helmet', 36000, 'C', '재료값보다 낮게 팔리던 최상급 보석 갑옷 → 재료값의 2배')
a('miningmaster:paragon_chestplate', 54000, 'C', '〃')
a('miningmaster:paragon_leggings', 52000, 'C', '〃')
a('miningmaster:paragon_boots', 51000, 'C', '〃')
# --- Epic Fight 애드온
a('epicfightx:eternal_night_scythe', 150000, 'B', '고유 동작 · 스킬이 있는 낫')
a('epicfightx:great_tachi', 60000, 'C', '고유 동작이 있는 대태도 (지금 1,950)')
a('epicfightx:yoto', 60000, 'C', '고유 동작이 있는 요도 (지금 1,950)')
rows = []
for i, v, t, why in R:
    now, cost = NOW.get(i, ('-', '-'))
    rows.append({'id': i, 'now': now, 'new': v, 'tier': t, 'why': why, 'cost': cost})
json.dump(rows, open('/home/claude/work/reprice.json', 'w', encoding='utf-8'), ensure_ascii=False, indent=1)
up = [r for r in rows if r['tier'] != '↓']
down = [r for r in rows if r['tier'] == '↓']
def n(x):
    try: return f"{int(x):,}"
    except: return x
L = ['# 특수 능력 모드 아이템 값 제안 (RT Shop 4.9.6, 장비 상인)', '',
     '기준: 지금 장비 값 — 철 검 600 · 다이아 검 4,000 · 다이아 대검 42,500 · 네더라이트 검 111,000 · 네더라이트 대검 180,650.',
     '등급 — S: 위더 · 네더라이트 5개 급 끝판 (38 ~ 40만) · A: 보스 보상 · 전설 (15 ~ 28만) · B: 구조물 상자 고유 무기 (11 ~ 16만) · C: 작은 능력 · 재료값 바로잡기.',
     '재료값보다 싸게 팔리던 것은 모두 재료값의 2배 이상으로 (사는 쪽이 만드는 쪽보다 싸서 재료를 모을 까닭이 없어지지 않게).', '',
     '## 올리는 것', '', '| 아이템 | 지금 | 제안 | 등급 | 까닭 |', '|---|---:|---:|:-:|---|']
for r in up: L.append(f"| `{r['id']}` | {n(r['now'])} | **{n(r['new'])}** | {r['tier']} | {r['why']} |")
L += ['', '## 내리는 것 (계산식이 공격 속도를 너무 크게 봐서 터무니없이 높던 것)', '', '| 아이템 | 지금 | 제안 | 까닭 |', '|---|---:|---:|---|']
for r in down: L.append(f"| `{r['id']}` | {n(r['now'])} | **{n(r['new'])}** | {r['why']} |")
L += ['', '## 그 밖에', '', '- `invincible:custom_combo_demo` · `invincible:custom_skill_demo` · `invincible:debug` (Epic Fight Invincible 의 개발용 시험 아이템) — 215 G 에 팔리고 있음 → **상점에서 뺌**.',
      '- 그대로 두는 것: 사츠진 · 오르비트 · 악마 팔찌 · 네더라이트 대도끼, 아티팩트 갑옷 (최대 체력 +), Iron\'s 의 헬레이저 · 트와일라잇 게일 · 스펠브레이커 · 플람베르주, 학파별 마법사 갑옷, RPG 시리즈 직업 장비.']
open('/home/claude/out/특수능력_아이템_값_제안.md', 'w', encoding='utf-8').write('\n'.join(L) + '\n')
print(len(up), 'up', len(down), 'down')
