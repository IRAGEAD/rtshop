#!/usr/bin/env python3
"""RT Shop 의 Forge 이벤트 처리기와 패킷 처리를 안전망(com.rtshop.util.Safe)으로 감싼다 (3.94.6 SG-1).

쓰기: python3 tools/add_safe.py [--check]
- @SubscribeEvent 가 붙은 처리기 `public [static] void 이름(이벤트 e) {` 바로 밑에 try/catch 껍데기를 넣고, 원래 몸통은 `이름$safe` 로 내려보낸다.
  껍데기는 예외를 Safe.report("클래스.이름", t) 에 넘기고 삼킨다 → 서버가 꺼지거나 접속이 끊기지 않는다.
- 패킷의 `enqueueWork(일)` 은 `enqueueWork(Safe.task("클래스", 일))` 로 → 조용히 사라지던 예외가 적힌다.
- 아이템 · 블록 · NPC 의 쓰기 동작(use · useOn · finishUsingItem · mobInteract)도 같은 식으로 감싼다 (실패하면 "아무 일도 없었다"를 돌려줌).
- 이미 감싼 곳은 건너뛴다 (여러 번 돌려도 같다). 새 처리기를 더한 뒤에 한 번 돌리면 된다.
- 감싸지 않는 것: 모드 버스(Bus.MOD — 등록 · 설정은 켜질 때 크게 실패해야 한다), 시험 코드(test/ · Client*Test*), Safe 자신.
- --check: 고치지 않고, 감싸지 않은 처리기가 있으면 목록을 찍고 1 로 끝난다 (모양이 달라 스스로 감싸지 못한 것도 여기에 나온다).
"""
import glob
import os
import re
import sys

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'src', 'main', 'java', 'com', 'rtshop')
CHECK = '--check' in sys.argv
SKIP_FILES = re.compile(r'(^|/)test/|/util/Safe\.java$|/client/Client(SelfTest\d*|PerfTest|DhTest|ShaderTest)\.java$')
ANNO = re.compile(r'^\s*@(?:net\.minecraftforge\.eventbus\.api\.)?SubscribeEvent\b')
SIG = re.compile(r'^(\s*)public (static )?void (\w+)\((final )?([\w.<>?, ]+?) (\w+)\) \{\s*$')
BUS = re.compile(r'EventBusSubscriber\s*\(([^)]*)\)')


def wrap_handlers(path, lines, report):
    cls = os.path.basename(path)[:-5]
    out = []
    mod_bus = False
    i = 0
    changed = 0
    while i < len(lines):
        line = lines[i]
        m = BUS.search(line)
        if m:
            mod_bus = 'Bus.MOD' in m.group(1)
        out.append(line)
        if ANNO.match(line) and not mod_bus:
            # 서명 줄까지 (다른 주석 · 애너테이션 줄을 지나)
            j = i + 1
            while j < len(lines) and (lines[j].strip().startswith('@') or lines[j].strip().startswith('//') or not lines[j].strip()):
                out.append(lines[j])
                j += 1
            if j >= len(lines):
                break
            s = SIG.match(lines[j])
            if not s:
                report.append('%s:%d 모양이 달라 감싸지 못함: %s' % (path, j + 1, lines[j].strip()[:120]))
                i = j
                continue
            ind, static, name, final, typ, var = s.group(1), s.group(2) or '', s.group(3), s.group(4) or '', s.group(5), s.group(6)
            out.append(lines[j])
            if j + 1 < len(lines) and 'try {' in lines[j + 1] and j + 2 < len(lines) and (name + '$safe(') in lines[j + 2]:
                i = j + 1
                continue
            if name.endswith('$safe'):
                i = j + 1
                continue
            changed += 1
            out.append('%s    try {\n' % ind)
            out.append('%s        %s$safe(%s);\n' % (ind, name, var))
            out.append('%s    } catch (Throwable rtshop$t) {\n' % ind)
            out.append('%s        com.rtshop.util.Safe.report("%s.%s", rtshop$t);\n' % (ind, cls, name))
            out.append('%s    }\n' % ind)
            out.append('%s}\n' % ind)
            out.append('\n')
            out.append('%sprivate %svoid %s$safe(%s%s %s) {\n' % (ind, static, name, final, typ, var))
            i = j + 1
            continue
        i += 1
    return out, changed


# 아이템 · 블록 · NPC 의 "쓰기" 동작: 게임이 직접 부르므로 이벤트가 아니다. 예외가 나면 적고 "아무 일도 없었다"를 돌려준다.
#   (서명 정규식, 실패했을 때 돌려줄 식 — {rt} 돌려주는 형(꺾쇠 뺀 것), {0} {1} … 인자 이름)
ACTIONS = [
    (re.compile(r'^(\s*)(public|protected) ([\w.]*InteractionResultHolder<ItemStack>) (use)\(Level (\w+), Player (\w+), InteractionHand (\w+)\) \{\s*$'),
     '{rt}.pass({1}.getItemInHand({2}))'),
    (re.compile(r'^(\s*)(public|protected) ([\w.]*InteractionResult) (useOn)\(UseOnContext (\w+)\) \{\s*$'), '{rt}.PASS'),
    (re.compile(r'^(\s*)(public|protected) (ItemStack) (finishUsingItem)\(ItemStack (\w+), Level (\w+), LivingEntity (\w+)\) \{\s*$'), '{0}'),
    (re.compile(r'^(\s*)(public|protected) ([\w.]*InteractionResult) (use)\(BlockState (\w+), Level (\w+), BlockPos (\w+), Player (\w+), InteractionHand (\w+), BlockHitResult (\w+)\) \{\s*$'),
     '{rt}.PASS'),
    (re.compile(r'^(\s*)(public|protected) ([\w.]*InteractionResult) (mobInteract)\(Player (\w+), InteractionHand (\w+)\) \{\s*$'), '{rt}.PASS'),
]
PARAMS = re.compile(r'\((.*)\) \{\s*$')


def wrap_actions(path, lines, report):
    cls = os.path.basename(path)[:-5]
    out = []
    changed = 0
    for i, line in enumerate(lines):
        out.append(line)
        for rx, fallback in ACTIONS:
            m = rx.match(line)
            if not m:
                continue
            if i + 2 < len(lines) and 'try {' in lines[i + 1] and (m.group(4) + '$safe(') in lines[i + 2]:
                break
            ind, rt, name = m.group(1), m.group(3), m.group(4)
            names = list(m.groups()[4:])
            params = PARAMS.search(line).group(1)
            changed += 1
            out.append('%s    try {\n' % ind)
            out.append('%s        return %s$safe(%s);\n' % (ind, name, ', '.join(names)))
            out.append('%s    } catch (Throwable rtshop$t) {\n' % ind)
            out.append('%s        com.rtshop.util.Safe.report("%s.%s", rtshop$t);\n' % (ind, cls, name))
            out.append('%s        return %s;\n' % (ind, fallback.format(*names, rt=rt.split('<')[0])))
            out.append('%s    }\n' % ind)
            out.append('%s}\n' % ind)
            out.append('\n')
            out.append('%sprivate %s %s$safe(%s) {\n' % (ind, rt, name, params))
            break
    return out, changed


def match_paren(s, start):
    """s[start] 가 '(' 일 때 짝이 되는 ')' 의 자리. 문자열 · 글자 · 주석은 건너뛴다."""
    depth = 0
    i = start
    n = len(s)
    while i < n:
        c = s[i]
        if c == '"':
            if s.startswith('"""', i):
                i = s.index('"""', i + 3) + 3
                continue
            i += 1
            while i < n and s[i] != '"':
                i += 2 if s[i] == '\\' else 1
        elif c == "'":
            i += 1
            while i < n and s[i] != "'":
                i += 2 if s[i] == '\\' else 1
        elif s.startswith('//', i):
            i = s.index('\n', i)
            continue
        elif s.startswith('/*', i):
            i = s.index('*/', i) + 2
            continue
        elif c == '(':
            depth += 1
        elif c == ')':
            depth -= 1
            if depth == 0:
                return i
        i += 1
    return -1


def wrap_tasks(path, text, report):
    if 'NetworkEvent' not in text:
        return text, 0
    cls = os.path.basename(path)[:-5]
    changed = 0
    pos = 0
    key = 'enqueueWork('
    while True:
        k = text.find(key, pos)
        if k < 0:
            break
        a = k + len(key)
        if text.startswith('com.rtshop.util.Safe.task(', a):
            pos = a
            continue
        end = match_paren(text, a - 1)
        if end < 0:
            report.append('%s enqueueWork 의 괄호 짝을 찾지 못함' % path)
            break
        arg = text[a:end]
        text = text[:a] + 'com.rtshop.util.Safe.task("%s", %s)' % (cls, arg) + text[end:]
        changed += 1
        pos = a
    return text, changed


def main():
    report = []
    total_h = total_t = 0
    files = sorted(glob.glob(os.path.join(ROOT, '**', '*.java'), recursive=True))
    for path in files:
        rel = os.path.relpath(path, ROOT).replace('\\', '/')
        if SKIP_FILES.search('/' + rel):
            continue
        with open(path, encoding='utf-8') as f:
            lines = f.readlines()
        new, h = wrap_handlers(rel, lines, report)
        new, ac = wrap_actions(rel, new, report)
        h += ac
        text, t = wrap_tasks(rel, ''.join(new), report)
        if h or t:
            total_h += h
            total_t += t
            if CHECK:
                report.append('%s: 감싸지 않은 처리기 %d · 패킷 일 %d' % (rel, h, t))
            else:
                with open(path, 'w', encoding='utf-8') as f:
                    f.write(text)
    print('처리기 %d개 · 패킷 일 %d개%s' % (total_h, total_t, ' 가 아직 감싸이지 않음' if CHECK else ' 를 감쌈'))
    for r in report:
        print('  ' + r)
    if CHECK and (total_h or total_t or report):
        sys.exit(1)
    if not CHECK and report:
        sys.exit(2)


if __name__ == '__main__':
    main()
