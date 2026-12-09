#!/bin/bash
mkdir -p /tmp/inspect2
curl -fsSL -o /tmp/cfr.jar https://repo1.maven.org/maven2/org/benf/cfr/0.152/cfr-0.152.jar || true
# 해독제 아이템 찾기 + Spell Engine(RPG Series) 주문 비용 구조 조사 (Iron's Spells 마나로 통일하려고)
{
  for J in packcache/*.jar; do
    for L in $(unzip -l "$J" 2>/dev/null | awk '{print $4}' | grep -E "assets/[^/]+/lang/(en_us|ko_kr)\.json$"); do
      unzip -p "$J" "$L" 2>/dev/null | grep -iE "antidote|해독|cure poison" | head -n 8 | sed "s|^|$(basename "$J") $L: |"
    done
  done
} > /tmp/inspect2/antidote.txt 2>&1 || true
{
  SEJ="$(ls packcache/*.jar | grep -i "spell_engine" | head -1)"; echo "jar: $SEJ"
  unzip -l "$SEJ" | awk '{print $4}' | grep -E "\.class$" | grep -viE "mixin/client|client/gui" | head -n 400
  echo "==== mods.toml"; unzip -p "$SEJ" META-INF/mods.toml | head -n 60
  WZJ="$(ls packcache/*.jar | grep -i "wizards-forge" | head -1)"
  echo "==== wizards spells"; unzip -l "$WZJ" | awk '{print $4}' | grep -E "spell|weapon_attributes" | head -n 60
  for f in $(unzip -l "$WZJ" | awk '{print $4}' | grep -E "data/wizards/spells?/.*json$" | head -n 3); do echo "---- $f"; unzip -p "$WZJ" "$f" | head -c 2500; echo; done
  for f in $(unzip -l "$WZJ" | awk '{print $4}' | grep -E "spell_assignments?/.*json$|weapon.*json$" | head -n 3); do echo "---- $f"; unzip -p "$WZJ" "$f" | head -c 800; echo; done
} > /tmp/inspect2/spellengine.txt 2>&1 || true
(SEJ="$PWD/$(ls packcache/*.jar | grep -i "spell_engine" | head -1)"; mkdir -p /tmp/se && cd /tmp/se && unzip -o -q "$SEJ" && \
  java -jar /tmp/cfr.jar "$SEJ" --outputdir /tmp/inspect2/spellengine-src --silent true --jarfilter ".*(SpellHelper|SpellCast|SpellContainer|Spell\$|Spell$|AmmoUtil|SpellCooldown|SpellCasterEntity|SpellCastSyncHelper|ServerNetwork|Packets|SpellEvents|api.event.Event|StagedEvent|SpellExecution|cost.Ammo|SpellRegistry|HudMessages|HudRenderHelper).*" > /tmp/inspect2/spellengine-cfr.log 2>&1) || echo "se cfr failed"
# 3.41: Qliphoth Awakening 조사 (2·3장 마무리 보스에 쓰려고) + Spiral Abyss 층 입장 흐름 (층 모드를 이야기 때만 열려고)
QJ="$(ls packcache/*.jar | grep -i "fdbosses" | head -1)"
{
    echo "######## qliphoth jar: $QJ"
  if [ -n "$QJ" ]; then
    unzip -p "$QJ" META-INF/mods.toml | head -n 60
    echo "==== files (data/assets, no textures/sounds/models/animations)"; unzip -l "$QJ" | awk '{print $4}' | grep -E "^(data|assets)/" | grep -vE "\.(png|ogg|mcmeta)$|/models/|/animations/|/geo/|/particles/|/blockstates/" | head -n 900
    echo "==== classes"; unzip -l "$QJ" | awk '{print $4}' | grep -E "\.class$" | grep -v '\$' | head -n 700
    for L in $(unzip -l "$QJ" | awk '{print $4}' | grep -E "assets/[^/]+/lang/en_us\.json$"); do echo "==== $L"; unzip -p "$QJ" "$L" | head -c 60000; echo; done
    for L in $(unzip -l "$QJ" | awk '{print $4}' | grep -E "data/.*/(worldgen/structure|worldgen/structure_set|dimension|dimension_type|advancements|loot_tables/entities|tags/worldgen|tags/entity_types)/.*\.json$" | head -n 120); do echo "---- $L"; unzip -p "$QJ" "$L" | head -c 1600; echo; done
  fi
} > /tmp/inspect2/qliphoth.txt 2>&1 || true
if [ -n "$QJ" ]; then java -jar /tmp/cfr.jar "$PWD/$QJ" --outputdir /tmp/inspect2/src-qliphoth --silent true > /dev/null 2>&1 || echo "qliphoth cfr failed"; fi
SAJ="$(ls packcache/*.jar | grep -iE "spiral.?abyss" | head -1)"
if [ -n "$SAJ" ]; then java -jar /tmp/cfr.jar "$PWD/$SAJ" --outputdir /tmp/inspect2/src-spiral --silent true > /dev/null 2>&1 || echo "spiral cfr failed"
  { for L in $(unzip -l "$SAJ" | awk '{print $4}' | grep -E "^data/.*\.json$" | grep -vE "/tags/entity_types/|/challenge/"); do echo "---- $L"; unzip -p "$SAJ" "$L" | head -c 6000; echo; done; } > /tmp/inspect2/spiral-json.txt 2>&1 || true
fi
# Create 전용 건축물·전리품 찾기: 건축물 조각(nbt) 안의 create: 블록 수, create: 아이템이 든 전리품표
{
  for J in packcache/*.jar; do
    for N in $(unzip -l "$J" 2>/dev/null | awk '{print $4}' | grep -E "^data/[^/]+/structures/.*\.nbt$"); do
      C=$(unzip -p "$J" "$N" | gunzip -c 2>/dev/null | grep -a -o "create:[a-z_]*" | sort -u | wc -l)
      [ "$C" -gt 0 ] && echo "S $C $(basename "$J") $N"
    done
    for N in $(unzip -l "$J" 2>/dev/null | awk '{print $4}' | grep -E "^data/[^/]+/loot_tables/.*\.json$"); do
      C=$(unzip -p "$J" "$N" | grep -o '"create:[a-z_]*"' | sort -u | tr '\n' ' ')
      [ -n "$C" ] && echo "L $(basename "$J") $N $C"
    done
  done
} > /tmp/inspect2/create-uses.txt 2>&1 || true
# 3.48: Epic Fight 무기 정보 (무기 설명서를 만들려고): 무기 능력·특수기·조작 키
EFJ="$(ls packcache/*.jar | grep -iE "/epic-fight-[0-9]" | head -1)"
if [ -n "$EFJ" ]; then
  java -jar /tmp/cfr.jar "$PWD/$EFJ" --outputdir /tmp/inspect2/src-epicfight --silent true --jarfilter "yesman\.epicfight\.(world\.capabilities\.EpicFightCapabilities|world\.capabilities\.item\.(CapabilityItem|WeaponCapability|WeaponCategory|Style|RangedWeaponCapability|TagBasedSeparativeCapability|WeaponTypeReloadListener).*|skill\.(Skill|SkillSlots|SkillSlot|SkillCategories|SkillCategory|SkillContainer|CapabilitySkill)|skill\.weaponinnate\.WeaponInnateSkill|client\.input\.EpicFightKeyMappings|api\.data\.reloader\.ItemCapabilityReloadListener|world\.capabilities\.entitypatch\.player\.PlayerPatch|gameasset\.EpicFightSkills)" > /tmp/inspect2/epicfight-cfr.log 2>&1 || echo "ef cfr failed"
  {
    echo "######## $EFJ"
    for L in $(unzip -l "$EFJ" | awk '{print $4}' | grep -E "assets/epicfight/lang/(en_us|ko_kr)\.json$"); do echo "==== $L"; unzip -p "$EFJ" "$L" | grep -E '"(skill\.|key\.|gui\.epicfight\.skill|item\.epicfight|attribute\.|weapon_category|style)' | head -n 400; done
    echo "==== weapon capability data (all jars)"
    for J in packcache/*.jar; do
      N=$(unzip -l "$J" 2>/dev/null | awk '{print $4}' | grep -cE "^data/[^/]+/capabilities/weapons/.*\.json$")
      [ "$N" -gt 0 ] && echo "W $N $(basename "$J")"
    done
    for J in packcache/*.jar; do
      for F in $(unzip -l "$J" 2>/dev/null | awk '{print $4}' | grep -E "^data/[^/]+/capabilities/weapons/.*\.json$" | head -n 4); do echo "---- $(basename "$J") $F"; unzip -p "$J" "$F" | head -c 1800; echo; done
    done
    echo "==== weapon type data"
    for J in packcache/*.jar; do
      for F in $(unzip -l "$J" 2>/dev/null | awk '{print $4}' | grep -E "^data/[^/]+/capabilities/weapons/types/.*\.json$" | head -n 3); do echo "---- $(basename "$J") $F"; unzip -p "$J" "$F" | head -c 3000; echo; done
    done
  } > /tmp/inspect2/epicfight.txt 2>&1 || true
  # 3.49: Epic Fight 의 게임 규칙 (죽어도 배운 기술을 지키는 규칙의 이름을 확인)
  {
    echo "==== gamerule lang"; for L in $(unzip -l "$EFJ" | awk '{print $4}' | grep -E "assets/epicfight/lang/(en_us|ko_kr)\.json$"); do unzip -p "$EFJ" "$L" | grep -i "gamerule" | head -n 60; done
    mkdir -p /tmp/efgr && (cd /tmp/efgr && unzip -q -o "$GITHUB_WORKSPACE/$EFJ" 'yesman/epicfight/world/gamerule/*' 2>/dev/null)
    for c in $(find /tmp/efgr -name "*.class" | head -n 12); do echo "==== $c"; javap -p -constants "$c" | head -n 60; done
    echo "==== where skills are kept or dropped on death"; mkdir -p /tmp/efsk && (cd /tmp/efsk && unzip -q -o "$GITHUB_WORKSPACE/$EFJ" 'yesman/epicfight/skill/CapabilitySkill*.class' 'yesman/epicfight/events/PlayerEvents*.class' 'yesman/epicfight/events/EntityEvents*.class' 2>/dev/null)
    for c in $(find /tmp/efsk -name "*.class" | head -n 8); do echo "==== $c"; javap -p -c -constants "$c" | grep -n -i "KEEP_SKILL\|keepSkill\|Clone\|copyFrom\|getRuleValue\|EpicFightGameRules" | head -n 40; done
  } > /tmp/inspect2/epicfight-gamerules.txt 2>&1 || true
fi
# 4.3.1: RPG 시리즈 주문서가 어떻게 등록되는지 (그 모드들의 아이템 가운데 이름에 book 이 든 것이 하나도 없었다 — 모드팩 서버 시험 12-09)
mkdir -p /tmp/inspect/spellbook431
{
  for J in $(ls packcache/*.jar | grep -iE "/(spell_engine|wizards|paladins|rogues|archers)[-_]"); do
    echo "######## $J"
    unzip -l "$J" | awk '{print $4}' | grep -iE "book|binding|tome" | head -n 120
    for L in $(unzip -l "$J" | awk '{print $4}' | grep -E "assets/[^/]+/lang/en_us\.json$"); do
      echo "==== $L (book / binding lines)"; unzip -p "$J" "$L" | grep -iE "book|binding|tome" | head -n 60
    done
    for f in $(unzip -l "$J" | awk '{print $4}' | grep -E "^data/.*\.json$" | grep -iE "book|binding" | head -n 30); do
      echo "---- $f"; unzip -p "$J" "$f" | head -c 1500; echo
    done
    for f in $(unzip -l "$J" | awk '{print $4}' | grep -E "^data/.*\.json$" | head -n 400); do
      if unzip -p "$J" "$f" | grep -qi "spell_book"; then echo "---- (mentions spell_book) $f"; unzip -p "$J" "$f" | head -c 1200; echo; fi
    done
  done
} > /tmp/inspect/spellbook431/list.txt 2>&1 || true
SEJ="$(ls packcache/*.jar | grep -i "spell_engine" | head -1)"
if [ -n "$SEJ" ]; then
  java -jar /tmp/cfr.jar "$PWD/$SEJ" --outputdir /tmp/inspect/spellbook431/src-spell_engine --silent true --jarfilter ".*([Bb]ook|[Bb]inding|ItemRegistry|Items|RPGSeries|rpg_series).*" > /tmp/inspect/spellbook431/cfr.log 2>&1 || echo "se book cfr failed"
fi
WZJ="$(ls packcache/*.jar | grep -i "wizards-forge" | head -1)"
if [ -n "$WZJ" ]; then
  java -jar /tmp/cfr.jar "$PWD/$WZJ" --outputdir /tmp/inspect/spellbook431/src-wizards --silent true --jarfilter ".*([Bb]ook|[Ii]tems|Group|WizardsMod|Registr).*" >> /tmp/inspect/spellbook431/cfr.log 2>&1 || echo "wz cfr failed"
fi
