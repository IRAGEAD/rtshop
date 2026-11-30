#!/usr/bin/env python3
"""3.90.5 (R-1): 이야기 · 퀘스트 자료의 정적 점검. 쓰는 법: python3 tools/audit_story.py
퀘스트의 이어짐(선행 · 순서 · 장 번호), 주는 사람 · 대화 상대가 있는 NPC 인가, 표식을 주는 곳이 있는가, 목표 · 보상의 모양, 옛 이름이 남은 글을 본다.
문제를 찾으면 줄마다 적고 끝에 개수를 찍는다 (0 이면 깨끗)."""
import json, re, sys, collections, os
R = os.path.join(os.path.dirname(__file__), '..', 'src/main/resources/rtshop_defaults')
story = json.load(open(R + '/quests/story.json', encoding='utf-8'))
npcs_extra = json.load(open(R + '/quests/npcs.json', encoding='utf-8'))
jobq = json.load(open(R + '/quests/job_quests.json', encoding='utf-8'))
tut = json.load(open(R + '/quests/tutorial.json', encoding='utf-8'))
dlg = json.load(open(R + '/dialogue.json', encoding='utf-8'))
issues = []
def bad(kind, qid, msg): issues.append((kind, qid, msg))

def quests_of(d): return d['quests'] if isinstance(d, dict) and 'quests' in d else d
qs = quests_of(story)
allq = {}
for src, d in (('story', story), ('job', jobq), ('tutorial', tut)):
    for q in quests_of(d):
        if q['id'] in allq: bad('dup-id', q['id'], src)
        allq[q['id']] = q
npc_ids = set()
for d in (story, npcs_extra, jobq, tut):
    if isinstance(d, dict):
        for n in d.get('npcs', []): npc_ids.add('quest_' + n['id'])
SHOPS = {'farmer','fisher','blacksmith','food','general','land','magic','bank','gacha','gacha_shop','attendance','restaurant','casino','job'}
SHOPS |= {'shop_' + x for x in SHOPS}
# 코드가 주는 표식 (자료에는 주는 곳이 없다): 스킬라 단서를 다 모으면 seal_scylla, 히든 직업 장면 hj_*, 심연의 층 abyss_floor_N, 이야기 완료 story_done
CODE_FLAGS = ('seal_', 'hj_', 'abyss_floor_', 'story_done', 'tutorial')
byid = {q['id']: q for q in qs}
# ---- 표식을 주는 곳
flag_src = collections.defaultdict(list)
for q in allq.values():
    for f in (q.get('reward') or {}).get('flags', []): flag_src[f].append(q['id'])
    for c in q.get('choices', []):
        for f in c.get('flags', []): flag_src[f].append(q['id'] + ':choice')
# ---- 퀘스트마다
chains = collections.defaultdict(list)
for q in qs:
    qid = q['id']
    for k in ('title', 'intro', 'progress', 'done'):
        if not str(q.get(k, '')).strip(): bad('empty-text', qid, k)
    g = q.get('giver', '')
    if g not in npc_ids and g not in SHOPS: bad('giver', qid, g)
    t = q.get('turnIn')
    if t and t not in npc_ids and t not in SHOPS: bad('turnIn', qid, t)
    for r in q.get('requires', []):
        if r not in allq: bad('requires-missing', qid, r)
        elif r in byid and byid[r]['order'] >= q['order']: bad('requires-order', qid, f"{r} order {byid[r]['order']} >= {q['order']}")
    if not q.get('requires') and not q.get('requiresFlags') and qid != 'story_0_01': bad('no-requires', qid, q['chain'])
    for f in q.get('requiresFlags', []) + q.get('blockedByFlags', []):
        if f not in flag_src and not f.startswith(CODE_FLAGS): bad('flag-no-source', qid, f)
    m = re.match(r'^(.*) \((\d+)/(\d+)\)$', q['chain'])
    if m: chains[m.group(1)].append((q['order'], int(m.group(2)), int(m.group(3)), qid))
    if not q['objectives']: bad('no-objectives', qid, '')
    seen_t = set()
    for i, ob in enumerate(q['objectives']):
        ty = ob.get('type'); tg = ob.get('target', '')
        if not ob.get('text') and ty != 'PAY': bad('objective-no-text', qid, f"{i} {ty}")
        if ty in ('KILL', 'DELIVER') and ob.get('count', 1) < 1: bad('count', qid, f"{ty} {tg}")
        if ty == 'TALK' and tg not in npc_ids and tg not in SHOPS: bad('talk-target', qid, tg)
        if ty == 'FLAG' and tg not in flag_src and not tg.startswith(CODE_FLAGS): bad('flag-objective-no-source', qid, tg)
        if ty == 'INSPECT':
            key = tg.split('@')[0]
            if not ob.get('lines'): bad('inspect-no-lines', qid, tg)
            if key in seen_t: bad('inspect-dup', qid, key)
            seen_t.add(key)
        if 'after' in ob:
            a = ob['after']
            targets = [o.get('target', '').split('@')[0] for o in q['objectives']] + [o.get('target', '') for o in q['objectives']]   # 차례는 목록의 앞뒤와 상관없이 이름으로 건다
            if isinstance(a, int):
                if a >= i: bad('after-order', qid, f"{i} after {a}")
            elif a not in targets: bad('after-missing', qid, f"{tg} after {a}")
        if ty in ('KILL', 'DELIVER', 'STRUCTURE') and ':' not in tg and not tg.startswith('#'): bad('target-shape', qid, f"{ty} {tg}")
    rw = q.get('reward') or {}
    if rw.get('gold', 0) <= 0 and not rw.get('items') and not rw.get('flags') and not qid.startswith(('hidden_jobs', 'hidden_forger', 'hidden_inspector')): bad('no-reward', qid, json.dumps(rw))   # 히든 직업의 길은 직업 자체가 보상
    c = q.get('companion')
    if c and 'quest_' + c.get('npc', '') not in npc_ids: bad('companion-npc', qid, c.get('npc'))
    if c:
        spots = (c.get('lines') or {}).get('spot') or {}
        keys = {o.get('target', '').split('@')[0] for o in q['objectives']}
        for s in spots:
            if s not in keys: bad('companion-spot', qid, s)
for name, lst in chains.items():
    lst.sort()
    ns = {n for _, _, n, _ in lst}
    if len(ns) != 1: bad('chain-total', name, str(ns))
    ks = sorted({k for _, k, _, _ in lst})   # 같은 번호가 둘이면 갈라진 길 (blockedByFlags 로 하나만 걷는다)
    if ks != list(range(1, len(ks) + 1)): bad('chain-seq', name, f"{ks[:6]}… len {len(ks)}")
    if ns and list(ns)[0] != len(ks): bad('chain-count', name, f"says {list(ns)[0]} has {len(ks)}")
# ---- 닿을 수 있는가 (requires 는 모두 끝내야 한다고 보고, 선택지 표식은 어느 하나만)
done = set(); changed = True
tut_ids = {q['id'] for q in quests_of(tut)} | {q['id'] for q in quests_of(jobq)}
flags = {'tutorial_done'}
while changed:
    changed = False
    for q in qs:
        if q['id'] in done: continue
        if all(r in done or r in tut_ids for r in q.get('requires', [])) and all(f in flags or f.startswith(CODE_FLAGS) for f in q.get('requiresFlags', [])):
            done.add(q['id']); changed = True
            for f in (q.get('reward') or {}).get('flags', []): flags.add(f)
            for c in q.get('choices', []):
                for f in c.get('flags', []): flags.add(f)
for q in qs:
    if q['id'] not in done: bad('unreachable', q['id'], f"requires {q.get('requires')} flags {q.get('requiresFlags')}")
# ---- 글: 옛 이름 · 옛 규칙
OLD = [('골디아', None), ('엠버헤이븐', None), ('황혼불', None), ('황혼의 불(?!꽃)', None), ('저녁의 불(?!꽃)', None), ('네더(?!라이트)', '지옥'), ('엔더맨의 눈', None)]
def walk(o, path, out):
    if isinstance(o, str): out.append((path, o))
    elif isinstance(o, list):
        for i, x in enumerate(o): walk(x, path, out)
    elif isinstance(o, dict):
        for k, v in o.items():
            if k in ('target', 'item', 'mod', 'sound', 'at', 'id', 'giver', 'turnIn', 'npc', 'type', 'shape', 'theme', 'color', 'kind', 'use', 'requires', 'flags', 'requiresFlags', 'blockedByFlags'): continue
            walk(v, path + '.' + k, out)
texts = []
for q in qs: walk(q, q['id'], texts)
walk(dlg, 'dialogue', texts)
for src, d in (('job', jobq), ('tutorial', tut)):
    for q in quests_of(d): walk(q, q['id'], texts)
for path, s in texts:
    for pat, _ in OLD:
        m = re.search(pat, s)
        if m: bad('old-term', path, f"{m.group(0)} … {s[max(0, m.start() - 25):m.end() + 25]!r}")
for kind in sorted({k for k, _, _ in issues}):
    rows = [(q, m) for k, q, m in issues if k == kind]
    print(f"== {kind} ({len(rows)})")
    for q, m in rows[:40]: print('  ', q, '|', m)
print('TOTAL', len(issues), '| quests', len(qs), '| npcs', len(npc_ids), '| flags with a source', len(flag_src))
