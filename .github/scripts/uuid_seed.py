#!/usr/bin/env python3
"""3.94.0 (UM-1) 모드팩 시험: 진짜 전용 서버를 한 번 더 켜서 UUID 옮기기가 서버가 켜지는 길에서 실제로 도는지 본다.

python3 uuid_seed.py seed <server 폴더>    정품 UUID 의 기록(playerdata · advancements · stats · data 파일 · whitelist · ops)을 심는다
python3 uuid_seed.py check <server 폴더>   서버를 켰다 끈 뒤: 오프라인 UUID 로 옮겨졌는지 본다 (실패하면 종료 코드 1)
"""
import gzip, hashlib, json, os, struct, sys, uuid

NAME = 'UuidTester'
ON = uuid.UUID('6a5b4c3d-2e1f-4a0b-9c8d-7e6f5a4b3c2d')


def offline(name):
    b = bytearray(hashlib.md5(('OfflinePlayer:' + name).encode()).digest())
    b[6] = b[6] & 0x0f | 0x30
    b[8] = b[8] & 0x3f | 0x80
    return uuid.UUID(bytes=bytes(b))


OFF = offline(NAME)


def name(s):
    b = s.encode()
    return struct.pack('>H', len(b)) + b


def t_int(k, v):
    return b'\x03' + name(k) + struct.pack('>i', v)


def t_uuid(k, u):
    return b'\x0b' + name(k) + struct.pack('>i', 4) + u.bytes


def t_str(k, v):
    return b'\x08' + name(k) + name(v)


def compound(k, body):
    return b'\x0a' + name(k) + body + b'\x00'


def main():
    mode, server = sys.argv[1], sys.argv[2]
    world = os.path.join(server, 'world')
    if mode == 'seed':
        for d in ('playerdata', 'advancements', 'stats', 'data'):
            os.makedirs(os.path.join(world, d), exist_ok=True)
        with gzip.open(os.path.join(world, 'playerdata', f'{ON}.dat'), 'wb') as f:
            f.write(compound('', t_int('XpLevel', 7) + t_uuid('UUID', ON) + t_int('DataVersion', 3465)))
        open(os.path.join(world, 'advancements', f'{ON}.json'), 'w').write('{"DataVersion":3465}')
        open(os.path.join(world, 'stats', f'{ON}.json'), 'w').write('{"stats":{},"DataVersion":3465}')
        with gzip.open(os.path.join(world, 'data', 'rtshop_uuidtest.dat'), 'wb') as f:
            f.write(compound('', compound('data', t_uuid('id', ON) + t_str('owner', str(ON)) + compound('byKey', t_int(str(ON), 5)))))
        json.dump([{'uuid': str(ON), 'name': NAME}], open(os.path.join(server, 'whitelist.json'), 'w'))
        json.dump([{'uuid': str(ON), 'name': NAME, 'level': 4, 'bypassesPlayerLimit': False}], open(os.path.join(server, 'ops.json'), 'w'))
        print('seeded', ON, '->', OFF)
        return
    ok = True

    def check(what, cond):
        nonlocal ok
        print(('PASS  ' if cond else 'FAIL  ') + what)
        ok = ok and bool(cond)

    pd = os.path.join(world, 'playerdata')
    check('playerdata moved to the offline UUID', os.path.exists(os.path.join(pd, f'{OFF}.dat')) and not os.path.exists(os.path.join(pd, f'{ON}.dat')))
    try:
        raw = gzip.open(os.path.join(pd, f'{OFF}.dat'), 'rb').read()
    except Exception as e:
        raw = b''
    check('the player file holds the offline UUID inside', OFF.bytes in raw and ON.bytes not in raw)
    check('advancements and stats moved', os.path.exists(os.path.join(world, 'advancements', f'{OFF}.json')) and os.path.exists(os.path.join(world, 'stats', f'{OFF}.json')))
    try:
        raw = gzip.open(os.path.join(world, 'data', 'rtshop_uuidtest.dat'), 'rb').read()
    except Exception as e:
        raw = b''
    check('the data file holds the offline UUID (ints, text, key)', raw.count(OFF.bytes) == 1 and raw.count(str(OFF).encode()) == 2 and ON.bytes not in raw and str(ON).encode() not in raw)
    wl = open(os.path.join(server, 'whitelist.json')).read() if os.path.exists(os.path.join(server, 'whitelist.json')) else ''
    ops = open(os.path.join(server, 'ops.json')).read() if os.path.exists(os.path.join(server, 'ops.json')) else ''
    check('whitelist.json and ops.json name the offline UUID', str(OFF) in wl and str(ON) not in wl and str(OFF) in ops and '4' in ops)
    bdir = os.path.join(world, 'rtshop_uuid_backup')
    found = any(f == f'{ON}.dat' for _, _, fs in os.walk(bdir) for f in fs) if os.path.isdir(bdir) else False
    check('the files as they were are kept in rtshop_uuid_backup', found)
    cfg = os.path.join(server, 'config', 'rtshop', 'uuid_migrate.json')
    txt = open(cfg, encoding='utf-8').read() if os.path.exists(cfg) else ''
    check('uuid_migrate.json remembers the pair', str(ON) in txt and str(OFF) in txt and '"offline"' in txt)
    log = open(os.path.join(server, 'uuid.log'), encoding='utf-8', errors='replace').read() if os.path.exists(os.path.join(server, 'uuid.log')) else ''
    check('the server started after moving the records', 'UUID 옮기기 끝' in log and 'Done (' in log)
    sys.exit(0 if ok else 1)


main()
