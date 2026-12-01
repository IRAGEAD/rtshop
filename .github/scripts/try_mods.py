#!/usr/bin/env python3
"""3.93.0 (사용자 12-01 MC-1 "모드 3개 … 를 추가했을 때 문제가 없는지 확인") — 모드팩 목록(pack_files.json)에 아직 없는 모드를 이름으로 찾아 받아, 모드팩 전체 시험에 함께 넣는다.

python3 try_mods.py <pack_extra.json> <packcache> <out 폴더>
  <out>/server/*.jar   전용 서버에도 넣을 것 (side both)
  <out>/client/*.jar   클라이언트에 넣을 것 (both + client)
  <out>/held/*.jar     받았지만 넣지 않은 것 (Forge 용이 아님 · 꼭 필요한 모드가 모드팩에 없음)
  <out>/report.txt     모드마다: 어디서 받았는지 · 파일 · 모드 ID · 필요한 모드 · 어느 쪽에 넣었는지 · Mixin 이 건드리는 클래스 · 눈여겨볼 낱말

pack_extra.json: [{"name", "curseforge": [slug…], "modrinth": [slug…], "side": "both|client"}]
CurseForge(cfwidget) 에서 Forge 1.20.1 용 최신 파일을 먼저 찾고, 없으면 Modrinth.
"""
import io, json, os, re, sys, urllib.parse, urllib.request, zipfile

SPEC, CACHE, OUT = sys.argv[1], sys.argv[2], sys.argv[3]
UA = {'User-Agent': 'rtshop-ci (github.com/IRAGEAD/rtshop)'}
for d in ('server', 'client', 'held'):
    os.makedirs(os.path.join(OUT, d), exist_ok=True)
rep = open(os.path.join(OUT, 'report.txt'), 'w', encoding='utf-8')


def P(*a):
    print(*a, file=rep)
    rep.flush()
    print(*a)


def get(url, timeout=90):
    return urllib.request.urlopen(urllib.request.Request(url, headers=UA), timeout=timeout).read()


def from_curseforge(slug):
    d = json.loads(get('https://api.cfwidget.com/minecraft/mc-mods/' + slug))
    files = [f for f in d.get('files', []) if '1.20.1' in f.get('versions', []) and any(str(v).lower() == 'forge' for v in f.get('versions', []))]
    files.sort(key=lambda f: f.get('uploaded_at', ''), reverse=True)
    allv = sorted({str(v) for f in d.get('files', []) for v in f.get('versions', [])})
    if not files:
        raise RuntimeError('CurseForge %s (project %s "%s"): no Forge 1.20.1 file. versions seen: %s' % (slug, d.get('id'), d.get('title'), ', '.join(allv)[:400]))
    f = files[0]
    data = get('https://www.curseforge.com/api/v1/mods/%s/files/%s/download' % (d['id'], f['id']), 300)
    name = f.get('name') or (slug + '.jar')
    if not name.endswith('.jar'):
        name += '.jar'
    return name, data, 'CurseForge %s project %s "%s" file %s (%s) uploaded %s' % (slug, d['id'], d.get('title'), f['id'], f.get('display') or name, f.get('uploaded_at')), [d['id'], f['id']]


def from_modrinth(slug):
    q = urllib.parse.urlencode({'loaders': '["forge"]', 'game_versions': '["1.20.1"]'})
    vs = json.loads(get('https://api.modrinth.com/v2/project/%s/version?%s' % (slug, q)))
    if not vs:
        raise RuntimeError('Modrinth %s: no Forge 1.20.1 version' % slug)
    v = vs[0]
    f = next((x for x in v['files'] if x.get('primary')), v['files'][0])
    deps = []
    for dp in v.get('dependencies', []):
        nm = dp.get('project_id')
        try:
            nm = json.loads(get('https://api.modrinth.com/v2/project/%s' % dp['project_id']))['title']
        except Exception:
            pass
        deps.append('%s(%s)' % (nm, dp.get('dependency_type')))
    return f['filename'], get(f['url'], 300), 'Modrinth %s version %s "%s" published %s deps [%s]' % (slug, v.get('version_number'), v.get('name'), v.get('date_published'), ', '.join(deps)), None


def tomls(zf, prefix=''):
    """(mods.toml 글, 어느 jar 안인지) — 안에 넣은 jar(META-INF/jarjar)도."""
    out = []
    names = zf.namelist()
    if 'META-INF/mods.toml' in names:
        out.append((zf.read('META-INF/mods.toml').decode('utf-8', 'replace'), prefix))
    for n in names:
        if n.startswith('META-INF/jarjar/') and n.endswith('.jar'):
            try:
                out += tomls(zipfile.ZipFile(io.BytesIO(zf.read(n))), prefix + n.split('/')[-1] + '!')
            except Exception:
                pass
    return out


def mod_ids(toml):
    ids = []
    for block in re.split(r'\n\s*\[\[', '\n' + toml):
        if block.strip().startswith('mods]]'):
            m = re.search(r'modId\s*=\s*"([^"]+)"', block)
            if m:
                ids.append(m.group(1))
    return ids


def deps_of(toml):
    out = []
    for block in re.split(r'\n\s*\[\[', '\n' + toml):
        if block.strip().startswith('dependencies.'):
            g = lambda k: (re.search(k + r'\s*=\s*"?([^"\n#]+)"?', block) or [None, ''])[1].strip()
            out.append({'modId': g('modId'), 'mandatory': g('mandatory').lower() != 'false', 'range': g('versionRange'), 'side': g('side') or 'BOTH'})
    return out


# 모드팩에 이미 있는 모드 ID
have = {'minecraft', 'forge', 'java'}
for f in sorted(os.listdir(CACHE)):
    if f.lower().endswith('.jar'):
        try:
            for t, _ in tomls(zipfile.ZipFile(os.path.join(CACHE, f))):
                have |= set(mod_ids(t))
        except Exception:
            pass
P('mods already in the pack (ids):', len(have))

NEEDLES = ['kaleidoscope', 'cinematic', 'adorablehamsterpets', 'RightClickBlock', 'EntityInteract', 'PlayerInteractEvent', 'AttackEntityEvent', 'EntityJoinLevelEvent', 'LivingDropsEvent',
           'SimpleChannel', 'NetworkRegistry', 'ServerPlayer', 'startRiding', 'm_20329_', 'm_7998_', 'TamableAnimal', 'm_6162_', 'isBaby', 'Villager', 'ItemCraftedEvent', 'BlockEvent',
           'InputEvent', 'ScreenEvent', 'RenderLevelStageEvent', 'BlockEntityRenderer', 'BlockRenderDispatcher', 'ChestBlock', 'DoorBlock', 'LeverBlock']
placed = []
for spec in json.load(open(SPEC)):
    P('')
    P('==== ' + spec['name'])
    got, errors = None, []
    for kind, fn in (('curseforge', from_curseforge), ('modrinth', from_modrinth)):
        for slug in spec.get(kind, []):
            try:
                got = fn(slug)
                break
            except Exception as ex:
                errors.append('%s/%s: %s' % (kind, slug, str(ex)[:300]))
        if got:
            break
    for e in errors:
        P('  tried', e)
    if not got:
        P('  RESULT not found for Forge 1.20.1')
        continue
    name, data, src, pair = got
    name = name.replace(' ', '_')
    P('  source:', src)
    if pair:
        P('  pack_files entry:', json.dumps(pair))
    P('  file:', name, len(data), 'bytes')
    try:
        zf = zipfile.ZipFile(io.BytesIO(data))
    except Exception as ex:
        P('  RESULT not a jar:', ex)
        continue
    names = zf.namelist()
    ts = tomls(zf)
    fabric = 'fabric.mod.json' in names
    if not ts:
        open(os.path.join(OUT, 'held', name), 'wb').write(data)
        P('  RESULT held: no META-INF/mods.toml (%s) — this file does not load on Forge' % ('Fabric mod' if fabric else 'not a Forge mod'))
        continue
    ids, missing = [], []
    for t, where in ts:
        ids += mod_ids(t)
    client_only = any(re.search(r'clientSideOnly\s*=\s*true', t) for t, _ in ts)
    P('  mod ids:', ', '.join(ids), '| clientSideOnly' if client_only else '')
    for t, where in ts:
        if where:
            continue
        m = re.search(r'displayTest\s*=\s*"([^"]+)"', t)
        if m:
            P('  displayTest:', m.group(1))
        for dp in deps_of(t):
            ok = dp['modId'] in have or dp['modId'] in ids
            P('  needs: %-28s %-9s range %-22s side %-7s %s' % (dp['modId'], 'required' if dp['mandatory'] else 'optional', dp['range'], dp['side'], 'in pack' if ok else 'NOT IN PACK'))
            if dp['mandatory'] and not ok:
                missing.append(dp['modId'])
    # Mixin 이 건드리는 클래스
    for n in names:
        if n.endswith('.json') and 'mixin' in n.lower() and '/' not in n:
            try:
                mj = json.loads(zf.read(n).decode('utf-8', 'replace'))
                P('  mixin config %s package %s' % (n, mj.get('package')))
                for part in ('mixins', 'client', 'server'):
                    for c in mj.get(part, []) or []:
                        path = (mj.get('package', '').replace('.', '/') + '/' + c.replace('.', '/') + '.class')
                        targets = []
                        if path in names:
                            raw = zf.read(path)
                            targets = sorted(set(m.decode('latin1') for m in re.findall(rb'L((?:net/minecraft|com/github|com/|dev/|io/|org/)[A-Za-z0-9_/$]{6,90});', raw)))[:8]
                        P('    [%s] %s -> %s' % (part, c, ', '.join(targets)))
            except Exception as ex:
                P('  mixin config', n, 'unreadable', ex)
    # 눈여겨볼 낱말이 든 클래스
    P('  classes:', sum(1 for n in names if n.endswith('.class')))
    for n in names:
        if not n.endswith('.class'):
            continue
        raw = zf.read(n)
        hit = [k for k in NEEDLES if k.encode() in raw]
        if hit and ('$' not in n or len(hit) > 2):
            P('    %s : %s' % (n, ' '.join(hit)))
    for n in names:
        if n.startswith('data/') and not n.endswith('/'):
            P('    data file', n)
    side = 'client' if client_only else spec.get('side', 'both')
    if missing:
        open(os.path.join(OUT, 'held', name), 'wb').write(data)
        P('  RESULT held: needs %s, which the pack list does not have — add that mod too' % ', '.join(missing))
        continue
    open(os.path.join(OUT, 'client', name), 'wb').write(data)
    if side == 'both':
        open(os.path.join(OUT, 'server', name), 'wb').write(data)
    have |= set(ids)
    placed.append(name)
    P('  RESULT placed on', 'server + client' if side == 'both' else 'client only')
P('')
P('placed:', ', '.join(placed) if placed else '(none)')
