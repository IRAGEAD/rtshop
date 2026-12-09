#!/usr/bin/env python3
"""4.4.1 최초의 불꽃 소리 (사용자 12-09 18:4x 답 「ㄷ · 태양 폭발」 — 깊은 우르릉 · 끓는 불 · 아주 큰 폭음, 낯선 합성음 없이).

python3 tools/gen_first_flame_sounds.py [--json]  →  src/main/resources/assets/rtshop/sounds/first_flame/*.ogg (홑소리 — 게임이 거리 · 방향을 맞춤)
--json 이면 sounds.json 에 first_flame.* 를 넣는다 (자막 rtshop.subtitle.first_flame_*).

  first_flame.draw    당기기 시작 (1.1초): 땅속 같은 우르릉이 차오르고 불이 끓어오름 — 쏜 사람에게만 (화면 쪽)
  first_flame.full    다 당김 (0.8초): 낮은 「훔」 하는 불꽃 — 쏜 사람에게만
  first_flame.shot    쏨 (1.2초, 둘): 「쩍」 갈라지는 소리 + 깊은 「쿵」 + 바람 — 48칸
  first_flame.flight  날아감 (2초 고리): 거센 불 + 아주 낮은 울림 + 끓는 소리 — 화면 쪽이 화살을 따라 틀어 줌 (64칸, 멀어지면 낮아짐)
  first_flame.impact  맞힘 (2.7초, 셋): 아주 큰 폭음 + 땅울림 + 퍼지는 충격파 + 솟는 불 — 96칸
  first_flame.brand   낙인 (0.55초, 셋): 끓는 불꽃 「치익」 + 낮은 울림 — 1초마다, 24칸
  first_flame.return  돌아옴 (1.0초): 빨려 드는 바람이 손에 「쿵」 — 주인 자리, 16칸
"""
import json
import os
import subprocess
import sys
import wave

import numpy as np

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import gen_first_flame_sound_mock as M  # noqa: E402
import gen_first_flame_sound_mock2 as M2  # noqa: E402
import gen_rocket_sound_mock as R  # noqa: E402
import gen_rocket_sound_mock2 as R2  # noqa: E402
from gen_rocket_sound_mock import SR  # noqa: E402

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OUT = os.path.join(ROOT, 'src/main/resources/assets/rtshop/sounds/first_flame')
N, T, noise, env, fade, tv_band = M.N, M.T, M.noise, M.env, M.fade, M.tv_band


def norm(x, peak=0.9):
    return x * (peak / (np.max(np.abs(x)) + 1e-12))


def tail(x, ms=15):
    n = int(SR * ms / 1000)
    y = x.copy()
    y[-n:] *= np.linspace(1, 0, n)
    y[:N(0.002)] *= np.linspace(0, 1, N(0.002))
    return y


def write_ogg(x, name):
    os.makedirs(OUT, exist_ok=True)
    tmp = os.path.join('/tmp', 'ff_' + name + '.wav')
    pcm = (np.clip(x, -1, 1) * 32767).astype('<i2')
    with wave.open(tmp, 'wb') as w:
        w.setnchannels(1)
        w.setsampwidth(2)
        w.setframerate(SR)
        w.writeframes(pcm.tobytes())
    subprocess.run(['ffmpeg', '-y', '-loglevel', 'error', '-i', tmp, '-c:a', 'libvorbis', '-q:a', '5', os.path.join(OUT, name + '.ogg')], check=True)
    os.remove(tmp)


# ------------------------------------------------------------------ 한 번 나는 소리 (견본 ㄷ 의 것을 따로 떼어 냄)

def draw():
    n = N(1.1)
    t = T(n)
    u = t / t[-1]
    rumble = noise(n, 18, 120, 301) * (0.2 + 0.8 * u ** 1.3) * 1.3
    boil = tv_band(noise(n, 100, 9000, 302), 250 + 2500 * u ** 1.4, q=2.2) * u * 0.8
    y = rumble + boil + M2.fire(n, 303, 200, 6000, 0.3) * u ** 2 * 0.4
    return norm(fade(y, 0.08, 0.05), 0.85)


def full():
    n = N(0.8)
    t = T(n)
    y = R2.sat(np.sin(2 * np.pi * (48 + 30 * np.exp(-t / 0.06)) * t) * env(n, 0.005, 0.35) * 1.2 + M2.whoosh(n, 304, 300, 2400, q=1.0) * 0.6, 1.4)
    return norm(tail(y), 0.8)


def shot(seed):
    n = N(1.2)
    t = T(n)
    y = R2.sat(noise(n, 300, 12000, 305 + seed) * np.exp(-t / 0.01) * 1.4 + np.sin(2 * np.pi * (30 + 60 * np.exp(-t / 0.08)) * t) * env(n, 0.003, 0.45) * 1.6
               + M2.whoosh(n, 306 + seed, 2200, 200, q=0.8) * 0.7, 1.6)
    return norm(tail(y), 0.9)


def impact(seed):
    n = N(2.7)
    t = T(n)
    y = M2.explosion(n, 310 + seed * 10, 1.4) * 1.25
    y += noise(n, 15, 90, 311 + seed * 10) * env(n, 0.1, 1.8) * 1.0
    y += M2.whoosh(n, 312 + seed * 10, 180, 6000, q=0.7, curve=0.5) * np.exp(-t / 0.7) * 0.8
    y += M2.fire(n, 313 + seed * 10, 80, 5000, 0.6) * env(n, 0.04, 1.1) * 0.6
    return norm(tail(R2.reverb(y, rt60=1.1, wet=0.18, seed=314 + seed)[:n], 40), 0.95)


def brand(seed):
    n = N(0.55)
    y = tv_band(noise(n, 200, 10000, 314 + seed), np.full(n, 3200.0), q=1.2) * env(n, 0.01, 0.2) * 0.9 + noise(n, 30, 120, 317 + seed) * env(n, 0.01, 0.2) * 0.5
    y += M.crackle(n, 500, 330 + seed, (1500, 9000), 0.7) * env(n, 0.005, 0.18) * 0.35
    return norm(tail(y), 0.75)


def ret():
    """돌아옴: 0.45초 동안 빨려 드는 바람 → 손에 닿는 「쿵」 + 짧은 불."""
    n = N(1.0)
    t = T(n)
    k = N(0.45)
    w = np.zeros(n)
    tt = T(k)
    w[:k] = M2.whoosh(k, 321, 300, 5000, q=1.1, curve=1.6) * (0.2 + 0.8 * (tt / tt[-1]) ** 2) * 1.4
    m = n - k
    tm = T(m)
    w[k:] += np.sin(2 * np.pi * (60 + 40 * np.exp(-tm / 0.04)) * tm) * env(m, 0.004, 0.25) * 0.8
    w[k:] += M2.fire(m, 320, 300, 7000, 0.2) * env(m, 0.01, 0.18) * 0.45
    return norm(tail(fade(w, 0.03, 0.02)), 0.8)


# ------------------------------------------------------------------ 날아가는 소리 (2초 고리 — 처음과 끝이 저절로 이어짐)

def flight_loop():
    Nl = R.N
    t = np.arange(Nl) / SR
    fire = R.shaped(R.bp(40, 2600) * R.pink(), 401) * 1.2 + 0.7 * R.shaped(R.lp(160, 2), 402) + 0.35 * R.shaped(R.bp(2500, 9000), 403)
    gust = 1 + 0.45 * R.slow(3, 404) + 0.15 * np.sin(2 * np.pi * 4.0 * t)          # 4 Hz × 2초 = 8 주기 (이어짐)
    body = fire * gust + 0.45 * R.crackle(220, 405, (900, 9000), 1.2)
    rumble = R.shaped(R.bp(20, 90, 3), 406) * 0.6
    hiss = R.shaped(R.peak(1400, 1.6) * R.bp(200, 8000), 407) * 0.25
    return norm(body + rumble + hiss, 0.8)


def main():
    files = {}
    write_ogg(draw(), 'draw')
    write_ogg(full(), 'full')
    for i in (1, 2):
        write_ogg(shot(i), 'shot_%d' % i)
    for i in (1, 2, 3):
        write_ogg(impact(i), 'impact_%d' % i)
        write_ogg(brand(i), 'brand_%d' % i)
    write_ogg(ret(), 'return')
    write_ogg(flight_loop(), 'flight')
    files['first_flame.draw'] = ['draw']
    files['first_flame.full'] = ['full']
    files['first_flame.shot'] = ['shot_1', 'shot_2']
    files['first_flame.flight'] = ['flight']
    files['first_flame.impact'] = ['impact_1', 'impact_2', 'impact_3']
    files['first_flame.brand'] = ['brand_1', 'brand_2', 'brand_3']
    files['first_flame.return'] = ['return']
    print('ok', len(files), 'events', sum(len(v) for v in files.values()), 'files')
    if '--json' in sys.argv:
        p = os.path.join(ROOT, 'src/main/resources/assets/rtshop/sounds.json')
        data = json.load(open(p, encoding='utf-8'))
        for ev, names in files.items():
            data[ev] = {'subtitle': 'rtshop.subtitle.' + ev.replace('.', '_'), 'sounds': [{'name': 'rtshop:first_flame/' + nm} for nm in names]}
        with open(p, 'w', encoding='utf-8') as f:
            json.dump(data, f, ensure_ascii=False, indent=2)
        print('sounds.json', len(data))


if __name__ == '__main__':
    main()
