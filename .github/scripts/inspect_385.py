#!/usr/bin/env python3
"""3.85 (엘리스의 마법 상점 · 주문서): Iron's Spells 의 주문 목록 · 희귀도 · 두루마리 만드는 법 · 주문을 쓰는 몹을 글로 적는다.

python3 inspect_385.py <packcache> <out.txt>
"""
import os
import re
import subprocess
import sys
import tempfile
import zipfile

PACK, OUT = sys.argv[1], sys.argv[2]
jars = sorted(os.path.join(PACK, f) for f in os.listdir(PACK) if f.endswith('.jar'))
out = open(OUT, 'w', encoding='utf-8')


def w(*a):
    print(*a, file=out)
    out.flush()


def jar_of(*words):
    for j in jars:
        b = os.path.basename(j).lower()
        if all(x.lower() in b for x in words):
            return j
    return None


def javap(j, cls, opts=('-p',), grep=None, head=300):
    with tempfile.TemporaryDirectory() as d:
        z = zipfile.ZipFile(j)
        try:
            z.extract(cls, d)
        except Exception as e:
            w(f'#### {cls}: extract failed {e}')
            return
        r = subprocess.run(['javap', *opts, os.path.join(d, cls)], capture_output=True, text=True, timeout=120)
        lines = r.stdout.splitlines()
        w(f'#### {cls} ({len(lines)} lines)')
        n = 0
        for ln in lines:
            if grep is None or re.search(grep, ln):
                w('   ' + ln[:300])
                n += 1
                if n >= head:
                    w('   ...')
                    break


j = jar_of('irons_spellbooks')
w('jar', j)
if j:
    z = zipfile.ZipFile(j)
    ns = z.namelist()
    want = [n for n in ns if re.search(r'io/redspace/ironsspellbooks/api/(registry/SpellRegistry|spells/(AbstractSpell|ISpellContainer|SpellRarity|SpellData|ISpell)|util/Utils)\.class$', n)]
    want += [n for n in ns if re.search(r'io/redspace/ironsspellbooks/(capabilities/magic/SpellContainer|item/Scroll|item/SpellBook|item/InkItem|entity/mobs/abstract_spell_casting_mob/AbstractSpellCastingMob|loot/RandomizeSpellFunction|api/item/IScroll)\.class$', n)]
    for c in sorted(set(want)):
        javap(j, c, ('-p',), grep=r'public|static|enum|class|interface', head=120)
    # 주문 이름 (spell id) 목록: 언어 파일의 spell.irons_spellbooks.*
    for n in ns:
        if n.endswith('assets/irons_spellbooks/lang/en_us.json'):
            t = z.read(n).decode('utf8', 'replace')
            ids = sorted(set(re.findall(r'"spell\.irons_spellbooks\.([a-z_]+)"', t)))
            w('spell ids from lang (%d): %s' % (len(ids), ', '.join(ids)))
    # 두루마리 · 잉크 · 마법서 아이템 이름
    items = sorted(set(re.findall(r'assets/irons_spellbooks/models/item/([a-z_]*(?:scroll|ink|spell_book)[a-z_]*)\.json', '\n'.join(ns))))
    w('scroll/ink/book item models:', ', '.join(items))
    # 주문을 쓰는 몹 (AbstractSpellCastingMob 을 물려받은 것)
    casters = []
    for n in ns:
        if n.endswith('.class') and '/entity/' in n:
            try:
                b = z.read(n)
                if b'AbstractSpellCastingMob' in b and b'extends' not in b:
                    casters.append(n)
            except Exception:
                pass
    w('classes mentioning AbstractSpellCastingMob (%d): %s' % (len(casters), ', '.join(c.split('/')[-1] for c in casters[:80])))
    # 기본 데이터: 주문 설정 (spell config 기본값)
    for n in ns:
        if re.search(r'data/irons_spellbooks/loot_(tables|modifiers)/.*(scroll|ink)', n):
            w('loot', n, z.read(n).decode('utf8', 'replace')[:300].replace('\n', ' '))
out.close()
