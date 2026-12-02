#!/usr/bin/env python3
"""모드팩 전체 로그의 "진짜 오류" 를 모은다 (3.94.6 RV-3: 모드팩 어디에서도 오류가 나지 않게).

쓰기: python3 .github/scripts/log_review.py <로그> [<로그> ...] > review.txt
log_summary.py 가 줄 수를 센다면, 이쪽은 예외 묶음(메시지 + 스택)을 통째로 본다:
 1. 스택에 com.rtshop 이 든 예외 (우리 코드가 던졌거나 우리 코드 안에서 터진 것)
 2. RT Shop 이 스스로 남긴 경고 · 오류 줄
 3. 게임이 멈추거나 기능이 죽는 종류의 예외 (틱 · 패킷 · 이벤트 · 엔티티 · 블록 엔티티 · 명령 · 데이터 읽기)
 4. 그 밖의 예외 묶음 전부 (같은 모양끼리 묶어 수를 셈)
"""
import collections
import re
import sys

head = re.compile(r'^\[(\d\d:\d\d:\d\d)\] \[([^/\]]+)/(\w+)\](?: \[([^\]]+)\])?: (.*)$')
num = re.compile(r'\d+')
hexid = re.compile(r'@[0-9a-f]{5,}|\$\$Lambda\$\d+/0x[0-9a-f]+')
SERIOUS = re.compile(
    r'Exception in server tick loop|Encountered an unexpected exception|Exception ticking|Ticking (entity|block entity|player|world)'
    r'|Failed to handle packet|Error executing task|Exception caught during firing event|Failed to (save|load) (chunk|player|level)'
    r'|Couldn\'t (load|save)|Could not (load|save)|Failed to (create|process) (mod|event)|Exception (occurred|thrown) (in|while)|Error (sending|handling) packet'
    r'|Unreported exception|Reported exception|Crash report|ConcurrentModification|StackOverflow|OutOfMemory|NoClassDefFound|NoSuchMethod|NoSuchField'
    r'|ClassCast|NullPointer|IndexOutOfBounds|Watchdog|A single server tick took|Failed to start the minecraft server|Loading errors encountered'
    r'|Missing or unsupported mandatory dependencies|Disconnect|lost connection: Internal', re.I)
NOISE = re.compile(
    r"Found an empty itemStack in|Datapack animation reading failed|could not find (uniform|sampler)|Incorrect key .* was corrected"
    r"|was not realized|Bedrock particle|does not specify \"minVersion\"|Unknown geometry json version", re.I)


def blocks(path):
    cur = None
    try:
        f = open(path, encoding='utf-8', errors='replace')
    except OSError as e:
        print('!! cannot read %s: %s' % (path, e))
        return
    with f:
        for n, raw in enumerate(f, 1):
            line = raw.rstrip('\n')
            m = head.match(line)
            if m:
                if cur:
                    yield cur
                t, thread, level, logger, msg = m.groups()
                cur = {'n': n, 't': t, 'thread': thread, 'level': level, 'logger': logger or '', 'msg': msg, 'tail': []}
            elif cur is not None and line.strip():
                if len(cur['tail']) < 400:
                    cur['tail'].append(line)
        if cur:
            yield cur


def shape(b):
    cause = ''
    for l in b['tail']:
        s = l.strip()
        if not s.startswith('at ') and not s.startswith('...'):
            cause = s
            break
    return num.sub('N', hexid.sub('@X', '%s | %s' % (b['msg'][:170], cause[:170])))


def show(b, limit):
    out = ['  [%s] line %d [%s/%s] %s' % (b['t'], b['n'], b['thread'], b['level'], b['msg'][:500])]
    kept = 0
    for l in b['tail']:
        s = l.strip()
        mine = 'com.rtshop' in s
        if s.startswith('at ') and not mine and kept >= limit:
            continue
        out.append('      ' + s[:260])
        if s.startswith('at '):
            kept += 1
        if len(out) > 60:
            break
    return '\n'.join(out)


for path in sys.argv[1:]:
    print('=' * 100)
    print('LOG %s' % path)
    all_b = list(blocks(path))
    lv = collections.Counter(b['level'] for b in all_b)
    print('entries: %d  %s' % (len(all_b), dict(lv)))

    ours = [b for b in all_b if any('com.rtshop' in l for l in b['tail'])]
    ours_id = set(id(b) for b in ours)
    print('\n## 1. exceptions with com.rtshop in the stack: %d' % len(ours))
    seen = collections.Counter()
    firsts = {}
    for b in ours:
        s = shape(b)
        seen[s] += 1
        firsts.setdefault(s, b)
    for s, c in seen.most_common(60):
        print(' x%d' % c)
        print(show(firsts[s], 6))

    said = [b for b in all_b if b['level'] in ('WARN', 'ERROR', 'FATAL')
            and re.search(r'rtshop|RT Shop', b['msg'] + ' ' + b['logger'], re.I) and 'rtshop-clienttest' not in b['msg']]
    print('\n## 2. warnings / errors RT Shop wrote itself: %d' % len(said))
    seen = collections.Counter(num.sub('N', b['msg'][:200]) for b in said)
    for s, c in seen.most_common(80):
        print(' x%-4d %s' % (c, s))

    bad = [b for b in all_b if b['level'] in ('WARN', 'ERROR', 'FATAL') and id(b) not in ours_id
           and (SERIOUS.search(b['msg']) or any(SERIOUS.search(l) for l in b['tail'][:3]))]
    bad_id = set(id(b) for b in bad)
    print('\n## 3. serious kinds (tick / packet / event / save / class errors) from any mod: %d' % len(bad))
    seen = collections.Counter()
    firsts = {}
    for b in bad:
        s = shape(b)
        seen[s] += 1
        firsts.setdefault(s, b)
    for s, c in seen.most_common(80):
        print(' x%d' % c)
        print(show(firsts[s], 5))

    rest = [b for b in all_b if b['level'] in ('ERROR', 'FATAL') and id(b) not in ours_id and id(b) not in bad_id and not NOISE.search(b['msg'])]
    print('\n## 4. every other ERROR (grouped): %d' % len(rest))
    seen = collections.Counter()
    firsts = {}
    for b in rest:
        s = shape(b)
        seen[s] += 1
        firsts.setdefault(s, b)
    for s, c in seen.most_common(120):
        print(' x%d' % c)
        print(show(firsts[s], 2))

    warn_tr = [b for b in all_b if b['level'] == 'WARN' and b['tail'] and id(b) not in ours_id and id(b) not in bad_id and not NOISE.search(b['msg'])]
    print('\n## 5. WARN entries that carry a stack trace (grouped): %d' % len(warn_tr))
    seen = collections.Counter()
    firsts = {}
    for b in warn_tr:
        s = shape(b)
        seen[s] += 1
        firsts.setdefault(s, b)
    for s, c in seen.most_common(60):
        print(' x%d' % c)
        print(show(firsts[s], 2))

    noisy = collections.Counter()
    for b in all_b:
        if b['level'] in ('WARN', 'ERROR') and NOISE.search(b['msg']):
            noisy[NOISE.search(b['msg']).group(0)[:40]] += 1
    print('\n## 6. known noise, counted only: %s' % dict(noisy))
