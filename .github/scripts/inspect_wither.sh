#!/bin/bash
# 3.94.21 (WN-1, 사용자 12-06 20:16 "1장의 첫 보스인 위더를 너프시켜줘"): Wither: Reincarnated 가 위더를 어떻게 바꾸는지 —
# 설정 칸(체력 · 속도 · 해골 피해 · 레이저 · 돌진 …), 피해를 주는 곳의 피해 종류(DamageSource), 무적 · 화살 면역 · 회복.
# 모드의 소스를 통째로 올리지 않는다: 설정 정의와, 피해 · 회복 · 무적에 닿는 줄만 뽑는다.
set +e
OUT=/tmp/inspect/wither.txt
mkdir -p /tmp/inspect /tmp/wr/x /tmp/wr/src
J="$(ls packcache/*.jar | grep -i 'witherreincarnated' | head -1)"
{
  echo "== jar: $J"
  [ -z "$J" ] && { echo "not found"; ls packcache | grep -i wither; exit 0; }
  (cd /tmp/wr/x && unzip -q -o "$GITHUB_WORKSPACE/$J")
  echo "== mods.toml"; head -c 1200 /tmp/wr/x/META-INF/mods.toml; echo
  echo "== mixin configs"; for F in /tmp/wr/x/*.mixins.json /tmp/wr/x/*mixin*.json; do [ -f "$F" ] && { echo "--- $F"; head -c 2500 "$F"; echo; }; done
  echo "== classes"; (cd /tmp/wr/x && find . -name '*.class' | sed 's#^\./##' | sort | head -n 400)
  echo "== data files"; (cd /tmp/wr/x && find data -type f 2>/dev/null | sort | head -n 200)
  [ -f /tmp/cfr.jar ] || curl -fsSL -o /tmp/cfr.jar https://repo1.maven.org/maven2/org/benf/cfr/0.152/cfr-0.152.jar
  java -jar /tmp/cfr.jar "$GITHUB_WORKSPACE/$J" --outputdir /tmp/wr/src --silent true > /tmp/wr/cfr.log 2>&1 || echo "cfr failed"
  echo "== config classes (settings: key · default · comment)"
  for F in $(grep -rlE 'ForgeConfigSpec|ModConfigSpec' /tmp/wr/src --include=*.java | head -n 6); do
    echo "######## ${F#/tmp/wr/src/}"; grep -nE 'comment\(|define|push\(|pop\(|translation\(' "$F" | cut -c1-400 | head -n 400
  done
  echo "== where the config values are read"
  grep -rnE 'Config\.[A-Za-z_]+\.get\(\)|CONFIG\.[A-Za-z_]+\.get\(\)' /tmp/wr/src --include=*.java | sed 's#^/tmp/wr/src/##' | cut -c1-300 | head -n 300
  echo "== damage · heal · invulnerability lines (no client classes)"
  grep -rnE '\.hurt\(|\.heal\(|setHealth\(|isInvulnerableTo|InvulnerableTicks|isPowered|DamageTypeTags|damageSources\(\)|new DamageSource|DamageTypes\.|\.explode\(|MAX_HEALTH|Attributes\.ARMOR|getMaxHealth\(\)|getHealth\(\) *[<>]|hurtTime|invulnerableTime|setTarget\(|getPhase|setPhase|PHASE|flyHeight|getY\(\) *[+-]' \
      /tmp/wr/src --include=*.java | grep -viE '/client/|Renderer|Model|Layer|Particle' | sed 's#^/tmp/wr/src/##' | cut -c1-320 | head -n 900
  echo "== wither entity mixin: method names"
  for F in $(grep -rlE '@Mixin' /tmp/wr/src --include=*.java | grep -viE '/client/' | head -n 40); do
    echo "######## ${F#/tmp/wr/src/}"; grep -nE '@Mixin|@Inject|@Redirect|@ModifyVariable|@ModifyConstant|@ModifyArg|@Overwrite|@WrapOperation|@ModifyReturnValue|method *=|(private|public|protected) .*\(' "$F" | cut -c1-260 | head -n 120
  done
} > "$OUT" 2>&1
wc -c "$OUT"

# BR-2 (사용자 12-06 20:25 "이후의 다른 보스들도 … 검토해줘"): 보스를 통째로 바꾸는 다른 모드의 설정 칸과 피해 · 회복 · 무적 줄 (같은 방식, 소스는 올리지 않음)
digest() {  # $1 = jar 이름 무늬, $2 = 결과 파일
  local J; J="$(ls packcache/*.jar | grep -iE "$1" | head -1)"
  local S=/tmp/wr/src-$2
  {
    echo "== jar: $J"
    [ -z "$J" ] && { echo "not found"; return 0; }
    rm -rf /tmp/wr/y && mkdir -p /tmp/wr/y "$S" && (cd /tmp/wr/y && unzip -q -o "$GITHUB_WORKSPACE/$J")
    echo "== mods.toml"; head -c 900 /tmp/wr/y/META-INF/mods.toml; echo
    echo "== classes"; (cd /tmp/wr/y && find . -name '*.class' | sed 's#^\./##' | sort | head -n 250)
    echo "== data files"; (cd /tmp/wr/y && find data -type f 2>/dev/null | sort | head -n 120)
    echo "== bundled config files"; (cd /tmp/wr/y && find . -maxdepth 3 -name '*.toml' -o -maxdepth 3 -name '*.json5' | head -n 10)
    java -jar /tmp/cfr.jar "$GITHUB_WORKSPACE/$J" --outputdir "$S" --silent true > /tmp/wr/cfr-$2.log 2>&1 || echo "cfr failed"
    echo "== config classes (settings: key · default · comment)"
    for F in $(grep -rlE 'ForgeConfigSpec|ModConfigSpec' "$S" --include=*.java | head -n 6); do
      echo "######## ${F#$S/}"; grep -nE 'comment\(|define|push\(|pop\(' "$F" | cut -c1-400 | head -n 300
    done
    echo "== attributes"
    grep -rnE 'Attributes\.[A-Za-z_0-9]+, *[-0-9.]+|m_22268_\(' "$S" --include=*.java | sed "s#^$S/##" | cut -c1-400 | head -n 80
    echo "== damage · heal · invulnerability lines (no client classes)"
    grep -rnE '\.hurt\(|\.m_6469_\(|\.heal\(|\.m_5634_\(|setHealth\(|m_21153_\(|isInvulnerableTo|m_6673_|InvulnerableTicks|DamageTypeTags|new DamageSource|\.explode\(|m_254849_|getMaxHealth\(\)|m_21233_\(\)|invulnerableTime|f_19802_' \
        "$S" --include=*.java | grep -viE '/client/|Renderer|Model|Layer|Particle' | sed "s#^$S/##" | cut -c1-300 | head -n 400
  } > "/tmp/inspect/$2.txt" 2>&1
  wc -c "/tmp/inspect/$2.txt"
}
digest 'enderdragonplus|ender.?dragon.?plus' boss-enderdragonplus
digest 'reincarnated.?x.?epic|reincarnated_x' boss-reincarnated-ef
digest 'ydtwo|deep.?dark.?two|twisted' boss-ydtwo
ls packcache | grep -iE 'dragon|reincarnat|ydtwo|warden|wither' > /tmp/inspect/boss-jars.txt

# 위더의 hurt · 회복 · 갑옷(화살 면역) 판정만 작업 로그로 (가지에는 올리지 않음)
W=/tmp/wr/src/com/alexander/witherreincarnated/mixin/WitherBossMixin.java
echo "##WR hurt"; sed -n '178,206p' "$W" | cut -c1-260
echo "##WR aiStep"; sed -n '240,300p' "$W" | grep -nE 'heal|m_5634_|m_21153_|m_21223_|m_21233_|phase|Phase|0\.[0-9]+f|m_31502_|m_31510_|m_20334_|m_20256_|getY|m_20186_' | cut -c1-260 | head -n 60
echo "##WR serverAiStep"; sed -n '298,380p' "$W" | grep -nE 'heal|m_5634_|m_21153_|m_21223_|m_21233_|0\.[0-9]+f|m_31502_|m_31510_|% *[0-9]+|f_19797_|m_5448_|m_6710_' | cut -c1-260 | head -n 60
echo "##WR isPowered"; sed -n '474,490p' "$W" | cut -c1-260
echo "##WR skull heal/damage"; sed -n '88,104p' /tmp/wr/src/com/alexander/witherreincarnated/mixin/WitherSkullMixin.java | cut -c1-330
echo "##WR charge"; sed -n '100,122p' /tmp/wr/src/com/alexander/witherreincarnated/ai/goals/wither/WitherChargeGoal.java | cut -c1-260
echo "##WR phase1 target"; sed -n '30,40p' /tmp/wr/src/com/alexander/witherreincarnated/ai/goals/wither/WitherTargetNearestPlayerGoal.java | cut -c1-330
echo "##WR goals"; ls /tmp/wr/src/com/alexander/witherreincarnated/ai/goals/wither/ 2>/dev/null
echo "##WR fly"; grep -nE 'm_20186_|getY|height|Height|m_20334_' /tmp/wr/src/com/alexander/witherreincarnated/ai/goals/wither/*.java | cut -c1-240 | head -n 50
echo "##EF compat"; for F in $(find /tmp/wr/src-boss-reincarnated-ef -name '*.java' | head -n 30); do echo "--- ${F#/tmp/wr/src-boss-reincarnated-ef/}"; grep -nE 'Attributes|impact|IMPACT|STUN|stun|ARMOR_NEGATION|MAX_STRIKES|damage|Damage' "$F" | cut -c1-220 | head -n 25; done

# BR-2 (2): 엔더 드래곤 기술 표 · 위더의 Epic Fight 패치 · 뒤틀린 워든 · 대격변 설정 기본값 · 그 밖의 보스 모드
{
  S=/tmp/wr/src-boss-enderdragonplus
  echo "== skills (key, name, cooldown, damage multiplier, weight)"; grep -nE 'new (EdpConfig\.)?Skill\(' "$S/com/enderdragonplus/EdpConfig.java" | cut -c1-260
  echo "== max health / stage"; sed -n '100,126p' "$S/com/enderdragonplus/EnderDragonPlus.java" | cut -c1-240
  echo "== damage calls"; grep -rnE 'damage\(|hurtPlayers|this\.attack\(\)|\.damage\.get\(\)|Multiplier\.get\(\)|MULTIPLIER\.get\(\)' "$S/com/enderdragonplus/dragon" | sed "s#^$S/##" | cut -c1-260 | head -n 120
  echo "== brain: stage · shield · invulnerable"; grep -nE 'stage|Stage|shield|Shield|invulnerab|m_6469_|m_21153_|m_5634_|canUse|weight' "$S/com/enderdragonplus/dragon/DragonBrain.java" | cut -c1-240 | head -n 120
  echo "== dragon mixin"; grep -nE '@Inject|@ModifyArg|@Redirect|method *=|m_6469_|hurt|m_21153_|cap' "$S/com/enderdragonplus/mixin/EnderDragonMixin.java" | cut -c1-240 | head -n 60
} > /tmp/inspect/boss-enderdragonplus-skills.txt 2>&1
{
  echo "== epicfight mob patch for the wither"; (cd /tmp/wr && rm -rf z && mkdir z && cd z && unzip -q -o "$GITHUB_WORKSPACE/$(ls "$GITHUB_WORKSPACE"/packcache/*.jar | xargs -n1 basename | grep -i 'reincarnated_x' | head -1 | sed 's#^#packcache/#')" 'data/*' 2>/dev/null; head -c 9000 data/minecraft/epicfight_mobpatch/wither.json)
} > /tmp/inspect/boss-wither-efpatch.txt 2>&1
YD=""
for J in packcache/*.jar; do if unzip -p "$J" META-INF/mods.toml 2>/dev/null | grep -q 'modId *= *"ydtwo"'; then YD="$(basename "$J")"; fi; done
echo "ydtwo jar: $YD" >> /tmp/inspect/boss-jars.txt
[ -n "$YD" ] && digest "$(printf '%s' "$YD" | sed 's/[][().+*?^$|\\]/./g')" boss-ydtwo
{
  CJ="$(ls packcache/*.jar | grep -i 'L_Enders_Cataclysm' | head -1)"; echo "== $CJ"
  java -jar /tmp/cfr.jar "$GITHUB_WORKSPACE/$CJ" --outputdir /tmp/wr/src-cata --silent true --jarfilter 'com\.github\.L_Ender\.cataclysm\.config\..*' > /tmp/wr/cfr-cata.log 2>&1 || echo "cfr failed"
  for F in $(find /tmp/wr/src-cata -name '*.java' | sort); do
    echo "######## ${F#/tmp/wr/src-cata/}"; grep -nE 'define|comment\(|push\(|= *[-0-9.]+[dDfF]?;|= (true|false);' "$F" | grep -iE 'cap|health|damage|heal|range|immune|block|projectile|cooldown|push\(|Multiplier' | cut -c1-260 | head -n 400
  done
} > /tmp/inspect/boss-cataclysm-config.txt 2>&1
digest 'block_factorys_bosses' boss-bossesrise
digest 'aquamirae' boss-aquamirae
digest 'bosses.?of.?mass|bomd' boss-bomd
ls -la /tmp/inspect | grep boss-

# BR-3 (사용자 12-06 21:36 "1장 이후의 모든 보스들도 한번 검토해줘."): 2 · 3 · 4장 보스 모드
digest 'mowziesmobs' boss-mowzie
digest 'fdbosses' boss-fdbosses
digest 'illusioner' boss-illusioner
{
  F=/tmp/wr/src-cata/com/github/L_Ender/cataclysm/config/CMCommonConfig.java
  echo "== CMCommonConfig: sections and defaults"; grep -nE 'static class |public static (double|int|boolean|float) [A-Za-z_]+ *= ' "$F" | cut -c1-200 | head -n 700
} > /tmp/inspect/boss-cataclysm-defaults.txt 2>&1
{
  S=/tmp/wr/src-boss-bomd
  echo "== BOMD config classes"; for F in $(grep -rlE 'class [A-Za-z]*Config' "$S" --include=*.java | head -n 20); do echo "######## ${F#$S/}"; grep -nE '(double|int|float|boolean|long) [A-Za-z_]+ *= *[-0-9.a-z]+' "$F" | cut -c1-200 | head -n 60; done
} > /tmp/inspect/boss-bomd-config.txt 2>&1
# 뒤틀린 워든: 받는 피해(투사체) · 주는 피해 처리기 — 작업 로그로만
T=/tmp/wr/src-boss-ydtwo/com/yd2
echo "##TW hurt"; sed -n '2700,2750p' "$T/entity/boss/TwistedWardenEntity.java" | cut -c1-240
echo "##TW damage cap events"; sed -n '28,75p' "$T/event/TwistedWardenDamageCapEvents.java" | cut -c1-260
echo "##TW combat util"; sed -n '58,100p' "$T/entity/util/TwistedWardenCombatUtil.java" | cut -c1-240
echo "##TW events list"; ls "$T/event/" 2>/dev/null | head -n 60
echo "##TW end"
# 뒤틀린 워든의 「피해 예산」(일정 시간에 받는 피해의 한도) — 작업 로그로만
TWE="$T/entity/boss/TwistedWardenEntity.java"
echo "##TW budget"
grep -nE 'DamageBudget|reserveFinalIncomingDamage|bypassesCustomDamageLimit|damageBudget|DAMAGE_BUDGET|BUDGET|budget|damageWindow|DAMAGE_WINDOW|DAMAGE_LIMIT|damageLimit' "$TWE" | cut -c1-240 | head -n 60
for M in 'float getRemainingDamageBudget' 'float reserveFinalIncomingDamage' 'boolean bypassesCustomDamageLimit' 'boolean shouldBlockRearProjectile' 'boolean isVomitProjectileSwallowWindow'; do
  N=$(grep -nE "$M" "$TWE" | head -1 | cut -d: -f1); [ -n "$N" ] && { echo "--- $M @ $N"; sed -n "${N},$((N+28))p" "$TWE" | cut -c1-240; }
done
echo "##TW budget end"
