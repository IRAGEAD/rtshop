#!/usr/bin/env python3
"""V-3 (사용자 11-30 18:56 "맨손으로 블럭이 캐지지 않는 오류", 19:02 "채광 모드를 변경해도 캐지지 않아",
증상: 도구로는 캐짐 · 맨손은 팔도 안 휘두름 · 어디서나 · 모두) — 어느 모드가 빈손의 좌클릭(공격 키)을 가로채는가.

python3 inspect_v3.py <packcache> <out.txt>
1. 모든 jar: 공격 키 · 블록 캐기에 끼어드는 클래스 (이벤트 이름 · Minecraft/MultiPlayerGameMode 의 메서드 이름이 상수로 들어 있는 것)
2. 그 가운데 '빈손'(isEmpty · getMainHandItem · EMPTY)과 '취소'(setCanceled · cancel)를 함께 쓰는 메서드의 코드
3. Epic Fight 본체: 공격 키를 다루는 ControlEngine 의 코드, 설정 키(모드 전환 · 자동 전환 · 채굴), 게임 규칙 이름
"""
import os, re, subprocess, sys, tempfile, zipfile

PACK, OUT = sys.argv[1], sys.argv[2]
out = open(OUT, 'w', encoding='utf-8')


def P(*a):
    print(*a, file=out)
    out.flush()


def javap(z, cls):
    with tempfile.TemporaryDirectory() as d:
        z.extract(cls, d)
        r = subprocess.run(['javap', '-p', '-c', '-constants', os.path.join(d, cls)], capture_output=True, text=True, timeout=240)
        return r.stdout.splitlines()


# 공격 키 · 블록 캐기에 끼어드는 흔적 (클래스 파일 안의 문자열 상수)
MARKS = [b'InputEvent$InteractionKeyMappingTriggered', b'InputEvent$MouseButton', b'PlayerInteractEvent$LeftClickBlock', b'PlayerInteractEvent$LeftClickEmpty',
         b'PlayerEvent$BreakSpeed', b'AttackEntityEvent', b'ClickInputEvent',
         b'startAttack', b'continueAttack', b'handleKeybinds', b'startDestroyBlock', b'continueDestroyBlock', b'stopDestroyBlock',
         b'm_202354_', b'm_91386_', b'm_91279_', b'm_105269_', b'm_105283_', b'm_105276_',
         b'method_1536', b'method_1590', b'method_1508', b'method_2910', b'method_2902',
         b'f_92096_', b'keyAttack', b'field_1886']
SKIP_JAR = re.compile(r'(?i)^(fabric-|forgified|connector|kotlin|geckolib|architectury|cloth|embeddium|rubidium|distanthorizons|modernfix|ferritecore|jei-|patchouli|create-|flywheel|ponder|rtshop)')
jars = [os.path.join(PACK, f) for f in sorted(os.listdir(PACK)) if f.endswith('.jar')]

P('== 1. 공격 키 · 블록 캐기에 끼어드는 클래스 (jar → 클래스: 찾은 흔적)')
found = []   # (jar, class, marks)
for j in jars:
    base = os.path.basename(j)
    if SKIP_JAR.search(base):
        continue
    try:
        z = zipfile.ZipFile(j)
    except Exception as ex:
        P('!', base, ex)
        continue
    rows = []
    for n in z.namelist():
        if not n.endswith('.class'):
            continue
        try:
            b = z.read(n)
        except Exception:
            continue
        ms = [m.decode() for m in MARKS if m in b]
        if ms:
            rows.append((n, ms))
    # jar 안의 jar (Jar-in-Jar) 는 이름만
    inner = [n for n in z.namelist() if n.endswith('.jar')]
    if rows:
        P('--', base, '(%d)' % len(rows), ('inner jars: ' + ', '.join(os.path.basename(i) for i in inner[:8])) if inner else '')
        for n, ms in rows[:60]:
            P('   ', n, ':', ', '.join(ms))
            found.append((j, n, ms))

P()
P('== 2. 빈손 + 취소를 함께 쓰는 메서드 (공격 키 · 좌클릭을 다루는 클래스에서)')
INPUT = {'InputEvent$InteractionKeyMappingTriggered', 'InputEvent$MouseButton', 'PlayerInteractEvent$LeftClickBlock', 'PlayerInteractEvent$LeftClickEmpty', 'ClickInputEvent',
         'startAttack', 'continueAttack', 'handleKeybinds', 'startDestroyBlock', 'continueDestroyBlock', 'm_202354_', 'm_91386_', 'm_91279_', 'm_105269_', 'm_105283_',
         'method_1536', 'method_1590', 'method_1508', 'method_2910', 'method_2902', 'f_92096_', 'keyAttack', 'field_1886'}
EMPTY = re.compile(r'isEmpty|m_41619_|method_7960|EMPTY|f_41583_|getMainHandItem|m_21205_|method_6047')
CANCEL = re.compile(r'setCanceled|cancel\b|CallbackInfo|setSwingHand|setDown|m_7249_|consumeClick|m_90859_')
shown = 0
for j, n, ms in found:
    if not (set(ms) & INPUT) or shown > 70:
        continue
    try:
        lines = javap(zipfile.ZipFile(j), n)
    except Exception as ex:
        P('!', n, ex)
        continue
    # 메서드별로 자른다
    blocks, cur = [], None
    for ln in lines:
        if re.match(r'^  \S.*\(.*\).*;?$', ln) or re.match(r'^  \S.*\(.*\)( throws .*)?;$', ln):
            cur = [ln]
            blocks.append(cur)
        elif cur is not None:
            cur.append(ln)
    hit = [b for b in blocks if any(EMPTY.search(x) for x in b) and any(CANCEL.search(x) for x in b)]
    if not hit:
        continue
    shown += 1
    P('--', os.path.basename(j), n)
    for b in hit[:6]:
        P('   ', b[0].strip())
        for x in b[1:]:
            if re.search(r'invoke|getstatic|getfield|ldc|if[a-z_]*\s|instanceof|areturn|ireturn|  return', x):
                P('       ', x.strip()[:200])
        P()

P()
P('== 3. Epic Fight 본체')
ef = [j for j in jars if re.search(r'(?i)^epic-?fight-20', os.path.basename(j))]
for j in ef:
    z = zipfile.ZipFile(j)
    P('--', os.path.basename(j))
    names = z.namelist()
    # 3-1. 설정 키 · 게임 규칙 (문자열 상수)
    for n in names:
        if not n.endswith('.class') or not re.search(r'(?i)config|gamerule|EpicFightOptions|ClientConfig|OptionHandler', n):
            continue
        b = z.read(n)
        strs = set(s.decode('utf-8', 'ignore') for s in re.findall(rb'[\x20-\x7e]{4,80}', b))
        keys = sorted(s for s in strs if re.search(r'(?i)switch|mining|battle_|vanilla|preference|player_?mode|combat_pref|autoswitch|canSwitch|initial|default.*mode|no_?mining', s))
        if keys:
            P('   [문자열]', n)
            for k in keys[:60]:
                P('       ', k)
    # 3-2. 번역 파일의 설정 이름 · 설명
    for n in names:
        if re.search(r'assets/epicfight/lang/(en_us|ko_kr)\.json$', n):
            import json
            try:
                d = json.loads(z.read(n).decode('utf-8'))
            except Exception as ex:
                P('!', n, ex)
                continue
            P('   [번역]', n)
            for k, v in d.items():
                if re.search(r'(?i)switch|mining|battle.?mode|vanilla.?mode|preference|player.?mode|gamerule', k + ' ' + str(v)):
                    P('       ', k, '=', str(v)[:160])
    # 3-3. 공격 키를 다루는 엔진의 코드
    for n in names:
        if n.endswith('.class') and re.search(r'(?i)events/engine/Contro[l]+Engine(\$\w+)?\.class$', n):
            lines = javap(z, n)
            P('   [코드]', n, len(lines))
            keep = False
            for ln in lines:
                if re.match(r'^  \S', ln):
                    keep = bool(re.search(r'(?i)attack|click|mouse|interaction|break|mining|mode|tick|input|key', ln))
                    if keep:
                        P('     ', ln.strip())
                elif keep and re.search(r'invoke|getstatic|getfield|ldc|if[a-z_]*\s|instanceof', ln):
                    P('         ', ln.strip()[:190])
P()
P('== 4. Epic Fight: 전투 선호 아이템(combatPreferredItems) 이 어떻게 채워지는가 · 좌클릭 취소 조건의 전체 코드')
for j in ef:
    z = zipfile.ZipFile(j)
    for n in z.namelist():
        if not n.endswith('.class'):
            continue
        full = re.search(r'config/ClientConfig(\$\w+)?\.class$|gui/screen/config/ItemsPreferenceScreen(\$\w+)?\.class$', n)
        b = z.read(n)
        uses = b'combatPreferredItems' in b or b'miningPreferredItems' in b
        if not (full or uses):
            continue
        try:
            lines = javap(z, n)
        except Exception as ex:
            P('!', n, ex)
            continue
        P('-- [전체]' if full else '-- [쓰는 곳]', n, len(lines))
        keep = bool(full)
        cur = ''
        buf = []
        def flush():
            if buf and (full or any('PreferredItems' in x for x in buf)):
                P('   ', cur)
                for x in buf[:260]:
                    P('       ', x)
        for ln in lines:
            if re.match(r'^  \S', ln):
                flush()
                cur, buf = ln.strip(), []
            elif re.search(r'invoke|getstatic|putstatic|getfield|putfield|ldc|if[a-z_]*\s|instanceof|fcmp|fconst|goto', ln):
                buf.append(ln.strip()[:210])
        flush()
    n = 'yesman/epicfight/client/events/engine/ControlEngine$Events.class'
    if n in z.namelist():
        P('-- [interactionEvent 전체]')
        on = False
        for ln in javap(z, n):
            if re.match(r'^  \S', ln):
                on = 'interactionEvent' in ln
            if on:
                P('   ', ln.rstrip()[:200])
P()
P('== 5. Punchy: 캐기를 다루는 믹스인 (취소하는가)')
for j in jars:
    if 'punchy' not in os.path.basename(j).lower():
        continue
    z = zipfile.ZipFile(j)
    for n in z.namelist():
        if n.endswith('.toml') or n.endswith('mixins.json') or n.endswith('mods.toml'):
            P('-- [파일]', n)
            P(z.read(n).decode('utf-8', 'ignore')[:1500])
    for n in ('punchy/mixin/client/MultiPlayerGameModeMiningMixin.class', 'punchy/config/PunchyTuningConfig.class'):
        if n not in z.namelist():
            continue
        P('-- [코드]', n)
        for ln in javap(z, n):
            if re.match(r'^  \S', ln) or re.search(r'cancel|setReturnValue|ldc|isEmpty|m_41619_|ifeq|ifne', ln):
                P('   ', ln.strip()[:200])
P()
P('== done')
out.close()
