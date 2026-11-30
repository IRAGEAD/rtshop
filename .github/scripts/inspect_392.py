#!/usr/bin/env python3
"""3.92.0 (사용자 11-30 21:32 L-5 "spmovesets의 가챠 구조물도 나오지 않게") — spmovesets 의 뽑기(가챠) 구조물이 어떻게 세계에 놓이는가.

python3 inspect_392.py <packcache> <out.txt>
1. spmovesets jar 의 data/ 아래 worldgen · structures(nbt) · tags · forge biome_modifier 파일 목록
2. 그 jar 가 덮어쓴 바닐라 마을 구조물(data/minecraft/worldgen/structure/village_*.json) 과 template_pool · processor_list 의 내용
3. 이름에 gacha 가 든 모든 파일 · 블록 이름(lang) · 그 블록을 놓는 nbt (팔레트에 gacha 가 든 구조물 조각)
4. 그 밖의 보스 모드(Bosses'Rise · fdbosses · BOMD)의 structure_set 내용 (간격 확인용)
"""
import gzip, io, json, os, re, sys, zipfile

PACK, OUT = sys.argv[1], sys.argv[2]
out = open(OUT, 'w', encoding='utf-8')


def P(*a):
    print(*a, file=out)
    out.flush()


def jar(word):
    for f in sorted(os.listdir(PACK)):
        if f.endswith('.jar') and word in f.lower():
            return os.path.join(PACK, f)
    return None


J = jar('spmovesets')
P('== jar', J)
if J:
    z = zipfile.ZipFile(J)
    names = z.namelist()
    P('== 1. data/ 아래 (worldgen · structures · tags/worldgen · forge)')
    for n in names:
        if n.startswith('data/') and not n.endswith('/') and ('/worldgen/' in n or '/structures/' in n or '/forge/' in n or '/tags/worldgen/' in n or '/loot_modifiers/' in n):
            P('  ', n, z.getinfo(n).file_size)
    P('== 2. 덮어쓴 바닐라 파일 · template_pool · processor_list · structure_set 내용')
    for n in names:
        if n.endswith('.json') and (n.startswith('data/minecraft/') or '/worldgen/template_pool/' in n or '/worldgen/processor_list/' in n
                                    or '/worldgen/structure_set/' in n or '/forge/biome_modifier/' in n or '/forge/structure_modifier/' in n):
            try:
                t = z.read(n).decode('utf-8', 'replace')
            except Exception as ex:
                t = str(ex)
            P('----', n)
            P(t[:2500])
    P('== 2b. data/spmovesets/worldgen/structure/*.json (앞의 4개 + portal_*)')
    k = 0
    for n in names:
        if n.startswith('data/spmovesets/worldgen/structure/') and n.endswith('.json'):
            if k < 4 or 'portal' in n:
                P('----', n)
                P(z.read(n).decode('utf-8', 'replace')[:1500])
            k += 1
    P('== 3. 이름에 gacha 가 든 파일')
    for n in names:
        if 'gacha' in n.lower() and not n.endswith('/'):
            P('  ', n)
    P('== 3b. lang 의 gacha · block 이름')
    for n in names:
        if n.endswith('lang/en_us.json'):
            try:
                d = json.loads(z.read(n).decode('utf-8', 'replace'))
                for kk, v in d.items():
                    if 'gacha' in kk.lower() or 'gacha' in str(v).lower() or kk.startswith('block.'):
                        P('  ', kk, '=', v)
            except Exception as ex:
                P('  !', ex)
    P('== 3c. 구조물 조각(nbt) 가운데 gacha 블록이 든 것 (압축을 풀어 글자로 찾는다)')
    for n in names:
        if n.endswith('.nbt'):
            try:
                raw = z.read(n)
                try:
                    raw = gzip.decompress(raw)
                except Exception:
                    pass
                ids = sorted(set(m.decode('latin1') for m in re.findall(rb'spmovesets:[a-z0-9_/]+', raw)))
                hit = [i for i in ids if 'gacha' in i]
                P('  ', n, len(raw), 'gacha=' + str(hit), 'ids=' + str(ids[:12]))
            except Exception as ex:
                P('  !', n, ex)
    P('== 3d. 클래스 이름에 Gacha · Structure · Village · Jigsaw · Feature 가 든 것')
    for n in names:
        if n.endswith('.class') and re.search(r'(?i)gacha|structure|village|jigsaw|feature|worldgen', n):
            P('  ', n)

P('== 4. 보스 모드의 structure_set')
for word in ('block_factorys_bosses', 'fdbosses', 'bomd'):
    j = jar(word)
    P('==', word, j)
    if not j:
        continue
    z = zipfile.ZipFile(j)
    for n in z.namelist():
        if '/worldgen/structure_set/' in n and n.endswith('.json'):
            P('----', n)
            P(z.read(n).decode('utf-8', 'replace')[:800])
out.close()
