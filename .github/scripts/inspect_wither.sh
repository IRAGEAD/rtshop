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
