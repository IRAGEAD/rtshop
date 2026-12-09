#!/usr/bin/env python3
"""4.4.0 새 화살의 소리 파일 (게임에 들어가는 것) — 고르신 시안 그대로 같은 방법으로 합성 (녹음 · 남의 소리 없음).

로켓 추진 화살 (ㄱ-3 「찢는 미사일」, 맞을 때 「나 · 더 날카롭게」):
  fuse (심지 고리) · flight_low / flight_high (날아가는 소리 고리 두 겹 — 화면 쪽이 빠르기로 섞음) · ignite (점화) · passby (곁을 지날 때)
  hit_<몸|나무|돌|쇠|흙>_<1|2|3> (세기 셋 × 조금씩 다른 것 둘) · sputter (꽂힌 채 남은 불이 꺼짐) · fizzle (다 탐) · confirm_<1|2|3> (멀리서 맞힌 알림)
도탄 화살: ricochet (「땅!」 쇳소리 + 휘는 소리) · 산탄 화살: scatter_shot (「퍽」)
python3 tools/gen_rocket_sounds.py → src/main/resources/assets/rtshop/sounds/arrow/*.ogg + sounds.json 에 넣을 줄을 찍음 (--json 이면 sounds.json 을 고침)
"""
import json
import os
import subprocess
import sys
import wave

import numpy as np

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import gen_rocket_sound_mock as R  # noqa: E402
import gen_rocket_sound_mock2 as R2  # noqa: E402
import gen_rocket_sound_mock3 as R3  # noqa: E402

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OUT = os.path.join(ROOT, 'src/main/resources/assets/rtshop/sounds/arrow')
SR = R.SR
V = 3   # ㄱ-3


def write_ogg(x, name):
    os.makedirs(OUT, exist_ok=True)
    tmp = os.path.join('/tmp', name + '.wav')
    pcm = (np.clip(x, -1, 1) * 32767).astype('<i2')
    with wave.open(tmp, 'wb') as w:
        w.setnchannels(1)
        w.setsampwidth(2)
        w.setframerate(SR)
        w.writeframes(pcm.tobytes())
    subprocess.run(['ffmpeg', '-y', '-loglevel', 'error', '-i', tmp, '-c:a', 'libvorbis', '-q:a', '5', os.path.join(OUT, name + '.ogg')], check=True)
    os.remove(tmp)


def tail_fade(x, ms=12):
    n = int(SR * ms / 1000)
    x = x.copy()
    x[-n:] *= np.linspace(1, 0, n)
    return x


def ricochet(seed):
    """도탄 「땅!」: 쇠가 튀는 날카로운 터짐 + 짧은 쇳소리 울림 + 휘며 멀어지는 「피융」."""
    n = int(SR * 0.7)
    t = np.arange(n) / SR
    rng = np.random.default_rng(seed)
    crack = R.noise(n, 2500, 14000, 700 + seed) * np.exp(-t / 0.0015)
    ring = sum(a * np.sin(2 * np.pi * f * t + rng.uniform(0, 6)) * np.exp(-t / d)
               for f, a, d in ((2850, 0.5, 0.09), (4620, 0.35, 0.06), (6900, 0.2, 0.04), (1730, 0.25, 0.12)))
    f = 3600 * np.exp(-t / 0.18) + 900
    whine = np.sin(2 * np.pi * np.cumsum(f) / SR) * np.clip((t - 0.01) / 0.02, 0, 1) * np.exp(-np.maximum(t - 0.03, 0) / 0.12) * 0.35
    x = 1.0 * crack + ring + whine
    x = R2.reverb(R2.sat(x, 1.3), rt60=0.5, wet=0.15, seed=710 + seed)
    return tail_fade(R.norm(x, 0.85))


def scatter_shot(seed):
    """산탄 「퍽」: 낮게 터지는 압력 + 작은 쇠구슬이 흩어지는 쉭 소리 + 활시위."""
    n = int(SR * 0.6)
    t = np.arange(n) / SR
    thump = R3.chirp_sine(n, 120, 55, 0.02, 0.07)
    burst = R.noise(n, 200, 3000, 720 + seed) * np.exp(-t / 0.025)
    hiss = R.noise(n, 2500, 11000, 721 + seed) * np.clip(t / 0.01, 0, 1) * np.exp(-t / 0.09) * 0.4
    x = 1.1 * thump + 0.9 * burst + hiss + R3.snap(n, 722 + seed, 0.8)
    x = R2.reverb(R2.sat(x, 1.8), rt60=0.5, wet=0.15, seed=730 + seed)
    return tail_fade(R.norm(x, 0.85))


def main():
    R3.SHARP = 2
    files = {}
    low, high = R2.jet_loops(V)
    write_ogg(R.norm(low, 0.8), 'rocket_flight_low')
    write_ogg(R.norm(high, 0.8), 'rocket_flight_high')
    write_ogg(R.fuse_loop(), 'rocket_fuse')
    write_ogg(tail_fade(R2.ignite2(V)), 'rocket_ignite')
    write_ogg(tail_fade(R2.whoosh2(V)), 'rocket_passby')
    files.update({'arrow.rocket.flight_low': ['rocket_flight_low'], 'arrow.rocket.flight_high': ['rocket_flight_high'], 'arrow.rocket.fuse': ['rocket_fuse'],
                  'arrow.rocket.ignite': ['rocket_ignite'], 'arrow.rocket.passby': ['rocket_passby']})
    # 맞을 때: 남은 불 「치이이— 피식」 은 따로 (꽂혀서 꺼질 때만)
    keep = R3.sputter
    R3.sputter = lambda n, *a, **k: np.zeros(n)
    sns = {1: 0.15, 2: 0.5, 3: 1.0}
    for mi, m in enumerate(('flesh', 'wood', 'stone', 'metal', 'soft')):
        fn = getattr(R3, m)
        for lv, sn in sns.items():
            names = []
            for var in (0, 1):
                x = fn(sn, seed=var * 50 + lv)
                write_ogg(tail_fade(x), 'rocket_hit_%s_%d%s' % (m, lv, 'ab'[var]))
                names.append('rocket_hit_%s_%d%s' % (m, lv, 'ab'[var]))
            files['arrow.rocket.hit_%s_%d' % (m, lv)] = names
    R3.sputter = keep
    n = int(SR * 0.95)
    write_ogg(tail_fade(R.norm(R3.sputter(n, 0.0, 0.75, 801), 0.7)), 'rocket_sputter')
    write_ogg(tail_fade(R.fizzle()), 'rocket_fizzle')
    files['arrow.rocket.sputter'] = ['rocket_sputter']
    files['arrow.rocket.fizzle'] = ['rocket_fizzle']
    for lv, sn in sns.items():
        write_ogg(tail_fade(R.norm(R3.confirm(sn), 0.8)), 'rocket_confirm_%d' % lv)
        files['arrow.rocket.confirm_%d' % lv] = ['rocket_confirm_%d' % lv]
    write_ogg(ricochet(1), 'ricochet_a')
    write_ogg(ricochet(2), 'ricochet_b')
    files['arrow.ricochet.bounce'] = ['ricochet_a', 'ricochet_b']
    write_ogg(scatter_shot(1), 'scatter_shot')
    files['arrow.scatter.shot'] = ['scatter_shot']
    print('ok', len(files), 'events', sum(len(v) for v in files.values()), 'files')
    if '--json' in sys.argv:
        p = os.path.join(ROOT, 'src/main/resources/assets/rtshop/sounds.json')
        data = json.load(open(p, encoding='utf-8'))
        for ev, names in files.items():
            sub = 'rtshop.subtitle.' + ev.replace('.', '_')
            data[ev] = {'subtitle': sub, 'sounds': [{'name': 'rtshop:arrow/' + nm} for nm in names]}
        with open(p, 'w', encoding='utf-8') as f:
            json.dump(data, f, ensure_ascii=False, indent=2)
            f.write('\n')
        print('sounds.json', len(data))


if __name__ == '__main__':
    main()
