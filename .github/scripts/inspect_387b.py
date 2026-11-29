#!/usr/bin/env python3
"""3.87 최종 점검: Starcatcher 낚시가 Forge 의 ItemFishedEvent 를 부르는가 (어부 퀘스트 FISH 목표 · 어부 패시브 · 젖은 항해일지가 그 이벤트를 듣는다).

python3 inspect_387b.py <packcache> <out.txt>

- ItemFishedEvent · ForgeEventFactory.onItemFished 를 이름으로 가진 클래스
- 이름에 Bobber · Hook · Fishing · Catch · Minigame · Reward 가 들어가는 클래스와, 그 안에서 물건을 사람에게 주는 곳
  (Inventory.add · ItemEntity 만들기 · giveItemToPlayer · ForgeEventFactory · 통계 · 발전 과제)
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


def javap(z, cls):
    with tempfile.TemporaryDirectory() as d:
        z.extract(cls, d)
        r = subprocess.run(['javap', '-p', '-c', os.path.join(d, cls)], capture_output=True, text=True, timeout=120)
        return r.stdout.splitlines()


GIVE = re.compile(r'ItemFishedEvent|onItemFished|ForgeEventFactory|giveItemToPlayer|m_36054_|m_36356_|ItemEntity\."<init>"|ItemEntity|m_7967_|FISH_CAUGHT|m_19998_|CriteriaTriggers|f_10567_|FishingHook|m_37158_')

j = jar_of('starcatcher')
P('== jar', j)
if j:
    z = zipfile.ZipFile(j)
    classes = [n for n in z.namelist() if n.endswith('.class')]
    P('classes', len(classes))
    P('== classes naming ItemFishedEvent / onItemFished')
    for n in classes:
        b = z.read(n)
        if b'ItemFishedEvent' in b or b'onItemFished' in b:
            P('  ', n)
    P('== the classes that name ItemFishedEvent, in full (fire or listen?)')
    for n in classes:
        b = z.read(n)
        if b'ItemFishedEvent' in b or b'onItemFished' in b or n.endswith('FishingBobEntity.class'):
            try:
                lines = javap(z, n)
            except Exception as ex:
                P('  !', n, ex)
                continue
            P('-- ' + n)
            meth = None
            for ln in lines:
                st = ln.strip()
                if (st.endswith(');') or st.endswith('{')) and '(' in st and not st[:1].isdigit():
                    meth = st
                if re.search(r'ItemFishedEvent|onItemFished|SubscribeEvent|post\(|EVENT_BUS|m_36054_|m_19983_|m_7967_|giveItem|addItem|FishCaught|fishCaught|award|m_36246_', st):
                    P('   [' + (meth or '?')[:150] + ']', st[:200])
    P('== tags: minecraft:fishes and starcatcher fish tags')
    for t in ('data/minecraft/tags/items/fishes.json', 'data/starcatcher/tags/items/common_fishes.json', 'data/starcatcher/tags/items/rare_fishes.json'):
        try:
            P('-- ' + t, z.read(t).decode('utf-8')[:600])
        except KeyError:
            P('-- ' + t, '(none)')
    P('== fishing-looking classes')
    pick = [n for n in classes if re.search(r'(?i)bobber|hook|fishing|catch|minigame|reward|loot', n)]
    for n in pick[:80]:
        P('  ', n)
    P('== where they give items / fire events')
    for n in pick[:60]:
        try:
            lines = javap(z, n)
        except Exception as ex:
            P('  !', n, ex)
            continue
        meth = None
        hits = []
        for ln in lines:
            s = ln.strip()
            if (s.endswith(');') or s.endswith('{')) and '(' in s and not s[:1].isdigit():
                meth = s
            if GIVE.search(s):
                hits.append((meth, s))
        if hits:
            P('--', n)
            last = None
            for m, s in hits[:40]:
                if m != last:
                    P('   method:', m)
                    last = m
                P('      ', s[:200])
out.close()
