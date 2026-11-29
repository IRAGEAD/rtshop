#!/usr/bin/env python3
"""3.90.1 (P-14, 사용자 11-30 01:41 "crimson moon 과 같이 % 나 스택 등을 쌓아 특수 스킬을 사용할 수 있는 무기 … 무기를 내려놓거나 다른 아이템을 들었다가 그 무기를 들어도 유지"):
그 무기가 어느 모드의 것이고, 게이지(%) · 스택을 어디에 담아 두는가.

python3 inspect_3901.py <packcache> <out.txt>
1. 모든 jar 의 번역 파일에서 "crimson moon" (과 비슷한 이름)을 찾는다 → 모드 · 아이템 ID
2. 그 모드의 기술(Skill) 클래스: 필드 · 메서드, 문자열 상수, SkillDataKey · NBT · Capability 를 쓰는 곳
3. Epic Fight 본체: 무기를 바꿀 때 특수기 칸(SkillContainer)을 어떻게 비우는가 (setSkill · SkillDataManager)
"""
import json, os, re, subprocess, sys, tempfile, zipfile

PACK, OUT = sys.argv[1], sys.argv[2]
out = open(OUT, 'w', encoding='utf-8')


def P(*a):
    print(*a, file=out)


def javap(z, cls, code):
    with tempfile.TemporaryDirectory() as d:
        z.extract(cls, d)
        r = subprocess.run(['javap', '-p'] + (['-c', '-constants'] if code else []) + [os.path.join(d, cls)], capture_output=True, text=True, timeout=180)
        return r.stdout.splitlines()


NAME = re.compile(r'(?i)crimson.{0,3}moon|진홍의 달')
jars = [os.path.join(PACK, f) for f in sorted(os.listdir(PACK)) if f.endswith('.jar')]
hits = {}   # jar -> [(lang file, key, value)]
P('== 1. 번역 파일에서 찾은 이름')
for j in jars:
    try:
        z = zipfile.ZipFile(j)
    except Exception as ex:
        P('!', j, ex)
        continue
    for n in z.namelist():
        if not re.search(r'assets/[^/]+/lang/(en_us|ko_kr)\.json$', n):
            continue
        try:
            d = json.loads(z.read(n).decode('utf-8', 'replace'), strict=False)
        except Exception:
            continue
        for k, v in d.items():
            if isinstance(v, str) and (NAME.search(v) or NAME.search(k)):
                hits.setdefault(j, []).append((n, k, v))
                P('  ', os.path.basename(j), '|', n, '|', k, '=', v[:300])
if not hits:
    P('   (없음)')

P()
P('== 1b. 이름에 moon 이 들어가는 아이템 (참고)')
for j in jars:
    try:
        z = zipfile.ZipFile(j)
    except Exception:
        continue
    for n in z.namelist():
        if not re.search(r'assets/[^/]+/lang/en_us\.json$', n):
            continue
        try:
            d = json.loads(z.read(n).decode('utf-8', 'replace'), strict=False)
        except Exception:
            continue
        for k, v in d.items():
            if isinstance(v, str) and k.startswith('item.') and re.search(r'(?i)moon', k + ' ' + v):
                P('  ', os.path.basename(j), '|', k, '=', v[:120])

STORE = re.compile(r'SkillDataKey|SkillDataManager|getDataManager|setDataSync|setData\b|getDataValue|CompoundTag|getOrCreateTag|getPersistentData|Capability|setStack|setResource|setConsumption|getStack|getResource|setMaxDuration|activate|deactivate')


def dump_mod(j, words):
    z = zipfile.ZipFile(j)
    names = [n for n in z.namelist() if n.endswith('.class')]
    P()
    P('==== ', os.path.basename(j), ' classes', len(names))
    skillish = [n for n in names if re.search(r'(?i)skill|gauge|charge|stack|capab|datakey', n)]
    P('-- 기술 · 게이지와 얽힌 이름의 클래스', len(skillish))
    for n in skillish:
        P('   ', n)
    picked = [n for n in names if any(w in n.lower().replace('_', '') for w in words)]
    P('-- 이름이 맞는 클래스', len(picked))
    for n in picked[:40]:
        P('-------- ' + n)
        try:
            for ln in javap(z, n, False)[:120]:
                P('   ' + ln)
            code = javap(z, n, True)
        except Exception as ex:
            P('!', ex)
            continue
        strs = sorted(set(re.findall(r'// String (.+)$', '\n'.join(code), re.M)))
        P('   strings:', strs[:80])
        P('   -- 저장과 얽힌 줄')
        cur = ''
        shown = 0
        for ln in code:
            if re.match(r'^  \S.*\(.*\).*;$', ln) or re.match(r'^  (public|private|protected|static).*;$', ln):
                cur = ln.strip()
            if STORE.search(ln) and ('invoke' in ln or 'field' in ln):
                P('      [' + cur[:90] + '] ' + ln.strip()[:230])
                shown += 1
                if shown > 160:
                    break
    # 문자열 상수로 그 이름을 쓰는 다른 클래스
    P('-- 문자열 상수에 그 이름이 나오는 클래스')
    cnt = 0
    for n in names:
        try:
            raw = z.read(n)
        except Exception:
            continue
        if any(w.encode() in raw.lower() for w in words):
            P('   ', n)
            cnt += 1
            if cnt > 80:
                break


words = set()
for j, hs in hits.items():
    for (_, k, v) in hs:
        m = re.match(r'(item|skill|block)\.([^.]+)\.([a-z0-9_]+)', k)
        if m:
            words.add(m.group(3).replace('_', '').lower())
words |= {'crimsonmoon', 'crescentmoon'}
P()
P('== 2. 찾은 낱말:', sorted(words))
seen = set()
for j in list(hits.keys()) + [x for x in jars if re.search(r'(?i)nightfall|efn', os.path.basename(x))]:
    if j in seen:
        continue
    seen.add(j)
    try:
        dump_mod(j, sorted(words))
    except Exception as ex:
        P('!', j, ex)

P()
P('== 3. Epic Fight 본체: 특수기 칸')
ef = [x for x in jars if re.search(r'(?i)^epicfight-|epicfight-forge|epic.?fight-\d', os.path.basename(x))]
P('   jars:', [os.path.basename(x) for x in ef])
for j in ef[:1]:
    z = zipfile.ZipFile(j)
    for cls, pat, n_after in [
        ('yesman/epicfight/skill/SkillContainer.class', r'setSkill|public .*(Stack|Resource|DataManager|activate|deactivate|setReplaceCooldown)', 60),
        ('yesman/epicfight/skill/SkillDataManager.class', None, 0),
        ('yesman/epicfight/skill/SkillDataKey.class', None, 0),
        ('yesman/epicfight/skill/Skill.class', None, 0),
        ('yesman/epicfight/world/capabilities/skill/CapabilitySkill.class', None, 0),
    ]:
        if cls not in z.namelist():
            P('   (없음)', cls)
            continue
        P('-------- ' + cls)
        for ln in javap(z, cls, False)[:160]:
            P('   ' + ln)
        if pat:
            code = javap(z, cls, True)
            for i, ln in enumerate(code):
                if re.search(r'setSkill\(', ln) and ln.startswith('  ') and ln.rstrip().endswith(';') and 'invoke' not in ln:
                    P('   ---- code of', ln.strip())
                    for l2 in code[i + 1:i + 1 + 140]:
                        if l2.strip() == '':
                            break
                        P('      ' + l2.strip()[:200])
    P('-------- changeWeaponInnateSkill 의 코드')
    try:
        code = javap(z, 'yesman/epicfight/world/capabilities/item/CapabilityItem.class', True)
        on = False
        cnt = 0
        for ln in code:
            if 'changeWeaponInnateSkill' in ln and ln.startswith('  ') and 'invoke' not in ln:
                on = True
            if on:
                if 'invoke' in ln or 'getstatic' in ln or 'if' in ln or 'return' in ln or ln.strip().endswith(';'):
                    P('      ' + ln.strip()[:210])
                cnt += 1
                if ln.strip() == '' or cnt > 400:
                    break
    except Exception as ex:
        P('!', ex)
    # 무기를 바꿀 때 특수기를 바꾸는 곳
    P('-------- 특수기 칸을 바꾸는 곳 (WEAPON_INNATE · setSkill 을 부르는 클래스)')
    for n in z.namelist():
        if not n.endswith('.class'):
            continue
        raw = z.read(n)
        if b'WEAPON_INNATE' in raw and b'setSkill' in raw:
            P('   ', n)
            try:
                code = javap(z, n, True)
            except Exception:
                continue
            cur = ''
            for ln in code:
                if re.match(r'^  \S.*\(.*\).*;$', ln):
                    cur = ln.strip()
                if 'setSkill' in ln and 'invoke' in ln:
                    P('      [' + cur[:110] + '] ' + ln.strip()[:200])

P()
P('== 4. 모든 모드의 SkillDataKey 선언 (게이지 · 스택을 담는 칸의 종류)')
for j in jars:
    try:
        z = zipfile.ZipFile(j)
    except Exception:
        continue
    for n in z.namelist():
        if not n.endswith('.class') or '$' in n:
            continue
        try:
            raw = z.read(n)
        except Exception:
            continue
        if b'createSkillDataKey' not in raw and not re.search(r'(?i)skilldatakeys', n):
            continue
        P('-------- ', os.path.basename(j), '|', n)
        try:
            for ln in javap(z, n, False):
                if 'SkillDataKey' in ln or 'RegistryObject' in ln:
                    P('   ' + ln.strip()[:240])
            code = javap(z, n, True)
            # 등록 이름 (register("name", ...)) 과 기본값
            for ln in code:
                if re.search(r'// String |createSkillDataKey|PacketBufferCodec\.', ln) and ('ldc' in ln or 'invoke' in ln or 'getstatic' in ln):
                    P('      ' + ln.strip()[:200])
        except Exception as ex:
            P('!', ex)
out.close()
