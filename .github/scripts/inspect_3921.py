#!/usr/bin/env python3
"""3.92.1 (사용자 12-01 06:34 M-1 "adorable hamster 모드의 모든 생물들의 야생 스폰을 막고") — 햄스터 모드가 생물을 세계에 넣는 길을 전부 찾는다.

python3 inspect_3921.py <packcache> <out.txt>
1. 이름에 spawn · world · gen · feature · event 가 든 클래스
2. 클래스마다: 직접 부르는 것 — Mob.finalizeSpawn(m_6518_) · ForgeEventFactory.onFinalizeSpawn · addFreshEntity(m_7967_ / m_47205_) · EntityType.create(m_20615_) · EntityType.spawn(m_20592_ / m_262496_)
3. data/ 의 biome_modifier · worldgen · structures · tags/entity_types, 설정 기본값에 spawn 이 든 줄
"""
import os, re, sys, zipfile

PACK, OUT = sys.argv[1], sys.argv[2]
out = open(OUT, 'w', encoding='utf-8')


def P(*a):
    print(*a, file=out)
    out.flush()


NEEDLES = {b'm_6518_': 'Mob.finalizeSpawn', b'onFinalizeSpawn': 'ForgeEventFactory.onFinalizeSpawn', b'm_7967_': 'addFreshEntity', b'm_47205_': 'addFreshEntityWithPassengers',
           b'm_20615_': 'EntityType.create', b'm_20592_': 'EntityType.spawn', b'm_262496_': 'EntityType.spawn(2)', b'm_262451_': 'EntityType.create(2)',
           b'SpawnPlacements': 'SpawnPlacements', b'MobSpawnSettings': 'MobSpawnSettings', b'SpawnerData': 'SpawnerData', b'EntityJoinLevelEvent': 'EntityJoinLevelEvent',
           b'LivingSpawnEvent': 'LivingSpawnEvent', b'MobSpawnEvent': 'MobSpawnEvent', b'ChunkEvent': 'ChunkEvent', b'm_8795_': 'ServerLevel.players?', b'CHUNK_GENERATION': 'CHUNK_GENERATION',
           b'NATURAL': 'NATURAL', b'TamableAnimal': 'TamableAnimal', b'm_21824_': 'isTame', b'ShoulderRidingEntity': 'ShoulderRidingEntity'}

for f in sorted(os.listdir(PACK)):
    if not f.endswith('.jar') or 'hamster' not in f.lower():
        continue
    P('== jar', f)
    z = zipfile.ZipFile(os.path.join(PACK, f))
    names = z.namelist()
    P('== 1. 클래스 이름')
    for n in names:
        if n.endswith('.class') and re.search(r'(?i)spawn|world|gen|feature|event|biome|entity/', n):
            P('  ', n)
    P('== 2. 클래스가 부르는 것')
    for n in names:
        if not n.endswith('.class'):
            continue
        raw = z.read(n)
        hit = [v for k, v in NEEDLES.items() if k in raw]
        if any(h in hit for h in ('Mob.finalizeSpawn', 'ForgeEventFactory.onFinalizeSpawn', 'addFreshEntity', 'addFreshEntityWithPassengers', 'EntityType.spawn', 'EntityType.spawn(2)',
                                  'SpawnPlacements', 'MobSpawnSettings', 'SpawnerData', 'EntityJoinLevelEvent', 'MobSpawnEvent', 'CHUNK_GENERATION')):
            P('  ', n, hit)
    P('== 2b. HamsterEntity 의 윗 클래스 (상수 풀의 클래스 이름)')
    for n in names:
        if n.endswith('.class') and re.search(r'(?i)entity/hamster', n) and '$' not in n:
            raw = z.read(n)
            cls = sorted(set(m.decode('latin1') for m in re.findall(rb'net/minecraft/world/entity/[A-Za-z/_$]+', raw)))
            P('  ', n, cls[:60])
    P('== 3. data/')
    for n in names:
        if n.startswith('data/') and not n.endswith('/') and ('biome_modifier' in n or '/worldgen/' in n or '/structures/' in n or 'entity_types' in n or 'loot_modifiers' in n):
            P('  ', n)
            if n.endswith('.json') and ('biome_modifier' in n or 'entity_types' in n):
                P('      ', z.read(n).decode('utf-8', 'replace')[:600].replace('\n', ' '))
    P('== 3b. lang · 설정 글에서 spawn 이 든 줄')
    for n in names:
        if n.endswith('lang/en_us.json'):
            for line in z.read(n).decode('utf-8', 'replace').splitlines():
                if re.search(r'(?i)spawn', line):
                    P('  ', line.strip()[:260])
out.close()
