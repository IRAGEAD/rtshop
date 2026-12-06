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
