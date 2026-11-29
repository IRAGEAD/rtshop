#!/usr/bin/env python3
"""3.88 (N-20, 사용자 11-29 15:42 "1장의 엔더 드래곤 보스전 … 1페이즈 · 2페이즈 · 3페이즈"): Ender Dragon Plus 가 용의 싸움을 어떻게 단계로 나누는가.

python3 inspect_388b.py <packcache> <out.txt>
- 클래스 목록 (전부)
- 이름에 Phase · Stage · Dragon · Config · Skill 이 들어가는 클래스의 필드 · 메서드
- 그 안의 문자열 (설정 키 · 번역 키) 과 체력 비교에 쓰일 만한 실수 상수 (ldc / fconst)
- 바닐라 용의 단계(EnderDragonPhase)를 쓰는 곳
"""
import os, re, subprocess, sys, tempfile, zipfile

PACK, OUT = sys.argv[1], sys.argv[2]
out = open(OUT, 'w', encoding='utf-8')


def P(*a):
    print(*a, file=out)


def jar_of(*keys):
    for f in sorted(os.listdir(PACK)):
        lf = f.lower()
        if f.endswith('.jar') and all(k in lf for k in keys):
            return os.path.join(PACK, f)
    return None


def javap(z, cls, code):
    with tempfile.TemporaryDirectory() as d:
        z.extract(cls, d)
        r = subprocess.run(['javap', '-p'] + (['-c', '-constants'] if code else []) + [os.path.join(d, cls)], capture_output=True, text=True, timeout=120)
        return r.stdout.splitlines()


j = jar_of('enderdragonplus')
P('== jar', j)
if j:
    z = zipfile.ZipFile(j)
    names = [n for n in z.namelist() if n.endswith('.class')]
    P('== classes', len(names))
    for n in names:
        P('  ', n)
    P('== non-class files')
    for n in z.namelist():
        if not n.endswith('.class'):
            P('  ', n)
    WANT = re.compile(r'(?i)phase|stage|dragon|config|skill|health|boss|form|rage|enrage')
    for n in names:
        if not WANT.search(n.split('/')[-1]):
            continue
        try:
            sig = javap(z, n, False)
            code = javap(z, n, True)
        except Exception as ex:
            P('!', n, ex)
            continue
        P('-------- ' + n)
        for ln in sig:
            P('   ' + ln)
        strs = sorted(set(re.findall(r'// String (.+)$', '\n'.join(code), re.M)))
        if strs:
            P('   strings:', ' | '.join(s[:80] for s in strs[:120]))
        floats = sorted(set(re.findall(r'ldc[^/]*// float ([\d.Ee-]+)', '\n'.join(code))))
        doubles = sorted(set(re.findall(r'ldc2_w[^/]*// double ([\d.Ee-]+)', '\n'.join(code))))
        if floats or doubles:
            P('   floats:', floats[:60], 'doubles:', doubles[:60])
        hp = [ln.strip() for ln in code if re.search(r'getHealth|getMaxHealth|m_21223_|m_21233_|EnderDragonPhase|m_31157_|PhaseManager|m_31158_|setPhase|getCurrentPhase', ln)]
        if hp:
            P('   health/phase calls:', len(hp))
            for ln in hp[:40]:
                P('      ' + ln)
    for n in z.namelist():
        if n.endswith('.json') or n.endswith('.toml'):
            t = z.read(n).decode('utf-8', 'replace')
            P('== ' + n)
            P(t[:3000])
out.close()
