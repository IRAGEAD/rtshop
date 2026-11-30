#!/usr/bin/env python3
"""이야기 진행 감사 (3.92.1, 사용자 12-01 R-1) — 퀘스트 사슬에 막다른 길 · 순서가 뒤집힌 잠금이 없는지 본다. 문제가 있으면 1 로 끝난다.

python3 tools/audit_story.py
1. 선행 퀘스트(requires)가 모두 있고 돌고 도는 사슬이 없다
2. 본편(story_*)은 한 줄로 이어진다: 표식 조건(requiresFlags · blockedByFlags)이 없고, 첫 걸음 말고는 모두 선행이 있다
3. requiresFlags 의 표식은 어딘가(퀘스트 보상 · 선택지 · 알려진 시스템 표식)에서 얻을 수 있다
(결계 · 단계별 생성의 순서는 게임 안 자체 점검이 진짜 설정으로 본다 — test/Test3921)
"""
import glob, json, os, re, sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
Q = {}
ORDER = []
for f in sorted(glob.glob(os.path.join(ROOT, 'src/main/resources/rtshop_defaults/quests/*.json'))):
    d = json.load(open(f, encoding='utf-8'))
    for q in d.get('quests', []):
        Q[q['id']] = q
        ORDER.append(q['id'])
bad = []

# 1
for q in Q.values():
    for r in q.get('requires', []):
        if r not in Q:
            bad.append('%s: 없는 선행 %s' % (q['id'], r))
ANC = {}


def anc(i, stack=()):
    if i in ANC:
        return ANC[i]
    if i in stack:
        bad.append('도는 사슬: ' + ' → '.join(stack + (i,)))
        return set()
    s = set()
    for r in Q[i].get('requires', []):
        if r in Q:
            s.add(r)
            s |= anc(r, stack + (i,))
    ANC[i] = s
    return s


sys.setrecursionlimit(10000)
for i in Q:
    anc(i)

# 2
story = [i for i in ORDER if i.startswith('story_')]
roots = [i for i in story if not Q[i].get('requires')]
if len(roots) != 1:
    bad.append('본편의 첫 걸음이 하나가 아니다: %s' % roots)
for i in story:
    if Q[i].get('requiresFlags') or Q[i].get('blockedByFlags') or Q[i].get('mod'):
        bad.append('%s: 본편에 표식/모드 조건이 있다 (그 조건이 없는 사람은 막힌다)' % i)
last = [i for i in story if not any(i in Q[j].get('requires', []) for j in story)]
# 본편의 줄기 = 마지막 걸음의 조상. 줄기 밖의 걸음은 곁가지(예: 1장 뒤의 「비치는 것」)여야 하고, 곁가지는 다른 걸음의 선행이 아니어야 한다
for i in last[:-1]:
    if any(i in Q[j].get('requires', []) for j in Q if j.startswith('story_')):
        bad.append('%s: 줄기에서 끊긴 걸음이 다른 걸음을 막고 있다' % i)
spine_end = last[-1] if last else None
if spine_end and len(ANC[spine_end]) + 1 + (len(last) - 1) != len(story):
    bad.append('본편에 줄기와 이어지지 않은 걸음이 있다: 줄기 %d + 곁가지 %d != %d' % (len(ANC[spine_end]) + 1, len(last) - 1, len(story)))

# 3
granted = {}
for q in Q.values():
    for fl in q.get('reward', {}).get('flags', []) or []:
        granted.setdefault(fl, []).append(q['id'])
    for c in q.get('choices', []) or []:
        for fl in c.get('flags', []) or []:
            granted.setdefault(fl, []).append(q['id'])
SYSTEM = re.compile(r'^(story_ch\d_done|story_done|hj_.*|seal_scylla|clue_true_page|clue_hidden_page|clue_purple_ink)$')
for q in Q.values():
    for fl in q.get('requiresFlags', []) or []:
        if fl not in granted and not SYSTEM.match(fl):
            bad.append('%s: 어디서도 얻을 수 없는 표식 %s' % (q['id'], fl))

# 결계 · 단계별 생성의 순서는 게임 안 자체 점검(test/Test392 · Test3921)이 진짜 설정으로 본다.
side = [i for i in story if i not in ANC[last[-1]] and i != last[-1]] if last else []
print('퀘스트 %d개 (본편 %d, 그 가운데 곁가지 %s)' % (len(Q), len(story), side))
for b in bad:
    print('문제:', b)
print('문제 없음' if not bad else '문제 %d건' % len(bad))
sys.exit(1 if bad else 0)
