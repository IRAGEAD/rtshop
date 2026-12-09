#!/usr/bin/env python3
"""12-09 16:44 · 16:40 소리 시안 둘째 판 — 「ㄱ 제트의 느낌으로 더 발전시켜 주고 … 점화될 때의 소리를 더 실감나게」 · 「맞았을 때의 소리도 더 타격감 있게」.

제트를 다듬은 셋 (모두 새로 합성 — 녹음 · 남의 소리 없음):
  ㄱ-1 굵은 로켓 : 낮고 무거운 굉음 + 거센 타닥임 · 점화 「쿠웅—콰아아」 · 맞을 때 「쾅!」 (깊은 울림)
  ㄱ-2 날카로운 제트 : 밝은 분사음 + 빠를수록 올라가는 「위이잉」 · 점화 「치익—쉬아악!」 · 맞을 때 「딱—퍽!」 (날카로운 터짐)
  ㄱ-3 찢는 미사일 : 공기를 찢는 「부르르르」 떨림 + 굉음 · 점화 「펑—쉬이익」 · 맞을 때 「퍼억!」 (부서지는 소리)
공통으로 더한 것: 점화 = 점화기 불똥 → 「훅」 압력 → 불안정하게 떨다 자리 잡는 분사 → 바깥 울림 / 맞을 때 = 날카로운 터짐 + 몸을 치는 「퍽」 + 깊은 「쿵」 + 부스러기 + 짧은 울림,
빠를수록 세게 / 곁을 지날 때 = 휘익 + 찢는 떨림 + 낮은 「훅」 바람.

python3 tools/gen_rocket_sound_mock2.py → docs/design/a4/sound/rocket2_<1|2|3>_*.mp3
각 파일 = ① 쏜 사람 → ② 점화하는 곳 곁 (5칸) → ③ 곁 4칸을 가장 빠를 때 지남 → ④ 맞는 쪽.
"""
import os
import sys

import numpy as np

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import gen_rocket_sound_mock as R  # noqa: E402
from gen_rocket_sound_mock import SR, N, F, FF, shaped, bp, lp, peak, pink, slow, norm, env, noise, sweep  # noqa: E402

OUT = R.OUT


def rng(seed):
    return np.random.default_rng(seed)


def sat(x, drive):
    return np.tanh(x * drive) / np.tanh(drive)


def reverb(x, rt60=1.0, wet=0.28, seed=7, early=((0.017, .5), (0.031, .35), (0.052, .3), (0.083, .22), (0.121, .28))):
    """바깥 울림: 이른 되울림 몇 + 잦아드는 잔향 (길이 rt60)."""
    n = int(SR * (rt60 + 0.2))
    r = rng(seed)
    t = np.arange(n) / SR
    tail = r.normal(size=n) * np.exp(-6.9 * t / rt60) * np.minimum(1, t / 0.02)
    spec = np.fft.rfft(tail)
    fr = np.maximum(np.fft.rfftfreq(n, 1 / SR), 1e-3)
    spec *= 1 / np.sqrt(1 + (fr / 4500) ** 2) / np.sqrt(1 + (120 / fr) ** 2)
    ir = np.fft.irfft(spec, n)
    ir /= np.sqrt(np.sum(ir ** 2)) + 1e-12
    ir *= 0.6
    for d, a in early:
        i = int(d * SR)
        if i < n:
            ir[i] += a * 0.35
    m = len(x) + n
    y = np.fft.irfft(np.fft.rfft(x, m) * np.fft.rfft(ir, m), m)
    out = np.concatenate([x, np.zeros(n)]) * (1 - wet * 0.5) + y * wet
    return out


def nwave_crackle(per_s, seed, amp_pow=2.2, decay_ms=0.9, band=(500, 12000), bursty=0.6):
    """로켓 분사 특유의 「타닥타닥」: 가파르게 솟고 천천히 돌아오는 작은 충격파들 (주기 고리)."""
    r = rng(seed)
    dens = 1 + bursty * slow(9, seed + 1)
    n = int(per_s * R.LOOP_S)
    pos = r.integers(0, N, n * 2)
    keep = r.uniform(0, 1.6, n * 2) < dens[pos]
    pos = pos[keep][:n]
    x = np.zeros(N)
    np.add.at(x, pos, r.pareto(amp_pow, len(pos)) + 0.2)
    kl = int(SR * decay_ms / 1000 * 8)
    tt = np.arange(kl) / SR
    k = np.zeros(N)
    k[:kl] = np.exp(-tt / (decay_ms / 1000)) - 0.55 * np.exp(-tt / (decay_ms / 1000 * 3.0))
    y = np.fft.irfft(np.fft.rfft(x) * np.fft.rfft(k) * R.bp(*band, k=1), N)
    return y / (np.percentile(np.abs(y), 99.7) + 1e-12)


V = {
    1: dict(name='굵은로켓', rumble=1.15, roar=(150, 1100), roar_w=0.95, hiss=(1400, 6500), hiss_w=0.35, crack=(320, 520), crack_w=0.42,
            whine=0, tear=0, buffet=0.32, pitch=(0.80, 0.42)),
    2: dict(name='날카로운제트', rumble=0.70, roar=(300, 2200), roar_w=0.70, hiss=(2200, 11000), hiss_w=0.70, crack=(260, 420), crack_w=0.26,
            whine=(2350.0, 3), tear=0, buffet=0.18, pitch=(0.84, 0.50)),
    3: dict(name='찢는미사일', rumble=0.90, roar=(200, 1700), roar_w=0.85, hiss=(1800, 9000), hiss_w=0.50, crack=(280, 460), crack_w=0.32,
            whine=0, tear=(74.0, 88.0), buffet=0.24, pitch=(0.82, 0.46)),
}


def jet_loops(v):
    p = V[v]
    t = np.arange(N) / SR
    rumble = shaped(lp(130, 2) * pink(), 101 + v) * (1 + p['buffet'] * slow(5, 111 + v))
    turb = 1 + 0.22 * slow(16, 121 + v)
    roar_lo = shaped(bp(p['roar'][0], p['roar'][1]) * pink(), 131 + v) * turb
    roar_hi = shaped(bp(p['roar'][0] * 1.5, p['roar'][1] * 1.7) * pink(), 141 + v) * (1 + 0.16 * slow(22, 151 + v))
    hiss_lo = shaped(bp(p['hiss'][0], p['hiss'][1] * 0.8), 161 + v)
    hiss_hi = shaped(bp(p['hiss'][0] * 1.3, p['hiss'][1] * 1.2), 171 + v)
    cr_lo = nwave_crackle(p['crack'][0], 181 + v)
    cr_hi = nwave_crackle(p['crack'][1], 191 + v, decay_ms=0.7)
    low = p['rumble'] * rumble + p['roar_w'] * roar_lo + p['hiss_w'] * 0.7 * hiss_lo + p['crack_w'] * cr_lo
    high = p['rumble'] * 0.7 * rumble + p['roar_w'] * 0.8 * roar_hi + p['hiss_w'] * 1.25 * hiss_hi + p['crack_w'] * 1.15 * cr_hi
    if p['whine']:
        f0, _ = p['whine']
        w = R.tone(f0, 5.0, 14.0, 22.0, 201) + 0.35 * R.tone(f0 * 2, 5.0, 28.0, 44.0, 201) + 0.12 * R.tone(f0 * 3, 5.0, 42.0)
        low = low + 0.10 * w
        high = high + 0.30 * w
    if p['tear']:
        a, b = p['tear']
        am_lo = 1 + 0.55 * (0.5 + 0.5 * np.sin(2 * np.pi * a * t + 2.0 * slow(11, 211))) * (0.7 + 0.3 * slow(6, 212))
        am_hi = 1 + 0.75 * (0.5 + 0.5 * np.sin(2 * np.pi * b * t + 2.0 * slow(13, 213))) * (0.7 + 0.3 * slow(7, 214))
        mid = shaped(bp(500, 3500) * pink(), 215)
        low = low + 0.45 * mid * am_lo - 0.45 * mid
        high = high + 0.75 * mid * am_hi - 0.6 * mid
    return norm(sat(low, 1.4), 0.8), norm(sat(high, 1.4), 0.8)


def ignite2(v):
    """점화: 점화기 불똥 → 「훅」 압력 → 떨다 자리 잡는 분사 → 바깥 울림."""
    n = int(SR * 1.1)
    t = np.arange(n) / SR
    r = rng(300 + v)
    # 1) 점화기 불똥 (0 ~ 70ms)
    sp = np.zeros(n)
    k = int(0.07 * SR)
    idx = r.integers(0, k, 90)
    np.add.at(sp, idx, r.pareto(2.0, 90) * r.choice([-1, 1], 90))
    sp = np.convolve(sp, np.exp(-np.arange(60) / 9.0), 'same')
    sp = noise(n, 1500, 12000, 301 + v) * 0 + sp
    sp *= np.where(t < 0.08, 1, np.exp(-(t - 0.08) / 0.02))
    # 2) 「훅」 압력 (50ms 부터)
    t0 = 0.05
    tw = np.maximum(t - t0, 0)
    on = (t >= t0).astype(float)
    f_whump = {1: (95, 38), 2: (130, 60), 3: (120, 48)}[v]
    ph = 2 * np.pi * np.cumsum(f_whump[1] + (f_whump[0] - f_whump[1]) * np.exp(-tw / 0.06)) / SR
    whump = np.sin(ph) * on * np.minimum(1, tw / 0.002) * np.exp(-tw / {1: 0.20, 2: 0.12, 3: 0.15}[v])
    pressure = noise(n, 40, 900, 302 + v) * on * np.minimum(1, tw / 0.0015) * np.exp(-tw / 0.09)
    # 3) 분사: 0.12초에 걸쳐 솟고, 처음엔 불안정하게 떪 (20~40Hz), 차츰 자리 잡음
    rise = np.clip(tw / 0.12, 0, 1) ** 1.5
    flutter_rate = 24 + 10 * slow(5, 303 + v)[:1] if False else 28.0
    jitter = np.cumsum(r.normal(0, 0.8, n)) / SR
    flutter = 1 + (0.75 * np.exp(-tw / 0.18)) * np.sin(2 * np.pi * flutter_rate * t + 6 * jitter)
    lo, hi = {1: (90, 2600), 2: (300, 9000), 3: (200, 5000)}[v]
    thrust = noise(n, lo, hi, 304 + v) * rise * flutter * np.exp(-np.maximum(t - 0.35, 0) / 0.30) * on
    # 「치익—」 밝게 솟는 소리
    fws = noise(n, 900, 11000, 305 + v)
    hiswoosh = fws * on * np.clip(tw / 0.04, 0, 1) * np.exp(-tw / {1: 0.14, 2: 0.22, 3: 0.16}[v])
    parts = 0.55 * sp + {1: 1.15, 2: 0.75, 3: 0.95}[v] * whump + {1: 0.9, 2: 0.6, 3: 1.0}[v] * pressure \
        + 0.85 * thrust + {1: 0.35, 2: 0.65, 3: 0.45}[v] * hiswoosh
    if v == 2:   # 터빈이 도는 듯한 「위이잉」 (0.1초 → 0.45초 사이 800 → 2350Hz)
        f = 800 + 1550 * np.clip((t - 0.1) / 0.35, 0, 1) ** 0.6
        parts += 0.22 * np.sin(2 * np.pi * np.cumsum(f) / SR) * np.clip((t - 0.1) / 0.1, 0, 1) * np.exp(-np.maximum(t - 0.5, 0) / 0.2)
    if v == 3:   # 「펑」 날카로운 터짐 + 찢는 떨림이 시작
        pop = noise(n, 300, 8000, 306) * on * np.minimum(1, tw / 0.0005) * np.exp(-tw / 0.012)
        rip = noise(n, 400, 4000, 307) * on * rise * (0.5 + 0.5 * np.sin(2 * np.pi * 80 * t)) * np.exp(-np.maximum(t - 0.3, 0) / 0.25)
        parts += 0.9 * pop + 0.45 * rip
    x = sat(parts * 1.2, 2.2)
    x = reverb(x, rt60={1: 1.3, 2: 1.0, 3: 1.1}[v], wet=0.32, seed=310 + v)
    return norm(x, 0.97)


def hit2(v, speed_norm):
    """맞을 때: 날카로운 터짐 + 「퍽」 + 깊은 「쿵」 + 부스러기 + 짧은 울림 (빠를수록 세게)."""
    n = int(SR * 0.6)
    t = np.arange(n) / SR
    r = rng(400 + v)
    click = noise(n, 1500, 14000, 401 + v) * np.exp(-t / 0.0018)
    smack = noise(n, 250, 3200, 402 + v) * np.minimum(1, t / 0.0006) * np.exp(-t / {1: 0.030, 2: 0.022, 3: 0.034}[v])
    f0, f1 = {1: (115, 38), 2: (150, 52), 3: (130, 45)}[v]
    thump = np.sin(2 * np.pi * np.cumsum(f1 + (f0 - f1) * np.exp(-t / 0.045)) / SR) * np.minimum(1, t / 0.001) \
        * np.exp(-t / {1: 0.20, 2: 0.13, 3: 0.16}[v])
    body = noise(n, 60, 700, 403 + v) * np.minimum(1, t / 0.001) * np.exp(-t / 0.055)
    deb = np.zeros(n)
    for _ in range(7):
        i = int(r.uniform(0.02, 0.16) * SR)
        m = min(n - i, int(0.006 * SR))
        deb[i:i + m] += r.uniform(.15, .5) * noise(m, 2000, 9000, int(r.integers(1, 1 << 30))) * np.exp(-np.arange(m) / (SR * 0.0015))
    x = {1: 0.8, 2: 1.15, 3: 0.9}[v] * click + {1: 1.0, 2: 1.1, 3: 1.25}[v] * smack + {1: 1.35, 2: 0.95, 3: 1.1}[v] * thump \
        + {1: 0.7, 2: 0.45, 3: 0.85}[v] * body + 0.45 * deb
    if v == 3:   # 부서지는 결: 짧은 쇳소리 울림
        x += 0.18 * np.sin(2 * np.pi * 1180 * t) * np.exp(-t / 0.05) + 0.12 * np.sin(2 * np.pi * 1730 * t) * np.exp(-t / 0.04)
    drive = 1.8 + 1.6 * speed_norm
    x = sat(x * (0.8 + 0.4 * speed_norm), drive)
    x = reverb(x, rt60=0.65, wet=0.22, seed=410 + v, early=((0.011, .4), (0.024, .3), (0.047, .25)))
    return norm(x, 0.55 + 0.42 * speed_norm)


def whoosh2(v):
    """곁을 지날 때: 높은 데서 뚝 떨어지는 휘익 + 찢는 떨림 + 낮은 「훅」 바람."""
    base = R.whoosh()
    n = len(base)
    t = np.arange(n) / SR
    e = np.where(t < 0.18, (t / 0.18) ** 2, np.exp(-(t - 0.18) / 0.14))
    rip = noise(n, 300, 3000, 501 + v) * (0.5 + 0.5 * np.sin(2 * np.pi * (60 + 30 * (v == 3)) * t)) * e
    whump = np.sin(2 * np.pi * np.cumsum(40 + 50 * np.exp(-np.maximum(t - 0.17, 0) / 0.05)) / SR) * np.exp(-np.abs(t - 0.19) / 0.06)
    x = base + {1: 0.35, 2: 0.25, 3: 0.6}[v] * rip + {1: 0.7, 2: 0.4, 3: 0.55}[v] * whump
    return norm(sat(x, 1.6), 0.95)


def bow_soft():
    return R.bow() * 0.6


def play2(sc, v, target_x=None, bow_sound=False):
    P, Vv, ph = R.flight(target_x)
    tt = np.arange(len(P)) / R.TPS
    low, high = jet_loops(v)
    fuse = R.fuse_loop()
    t_ign = R.IGN / R.TPS
    ended = ph[-1] == 'hit'
    t_end_burn = (R.IGN + R.BURN) / R.TPS
    t_last = (len(P) - 1) / R.TPS
    t_stop = min(t_end_burn, t_last)
    if bow_sound:
        sc.one_shot(bow_soft(), 0.0, sc.lis + [0.3, 0, 0], 1.0)
    sc.tracked_loop(fuse, tt, P, Vv, 0.02, t_ign + 0.03, R.VOL_FUSE, lambda s: np.ones_like(s), lambda s: np.full_like(s, 0.6), 5,
                    fade_in=0.02, fade_out=0.05)
    sc.one_shot(ignite2(v), t_ign, P[R.IGN], R.VOL_IGNITE)
    a, b = V[v]['pitch']
    pf = lambda s: a + b * s
    lf_low = lambda s: (0.70 + 0.30 * s) * np.cos(s * np.pi / 2)
    lf_high = lambda s: (0.70 + 0.30 * s) * np.sin(s * np.pi / 2)
    fo = 0.008 if ended else 0.25
    sc.tracked_loop(low, tt, P, Vv, t_ign + 0.04, t_stop, R.VOL_FLIGHT, pf, lf_low, 6, fade_in=0.16, fade_out=fo)
    sc.tracked_loop(high, tt, P, Vv, t_ign + 0.04, t_stop, R.VOL_FLIGHT, pf, lf_high, 7, fade_in=0.16, fade_out=fo)
    if not ended and t_end_burn < sc.t1:
        sc.one_shot(R.fizzle(), t_end_burn, P[min(R.IGN + R.BURN, len(P) - 1)], R.VOL_FLIGHT)
    d = np.linalg.norm(P - sc.lis, axis=1)
    k = int(np.argmin(d))
    if 0 < k < len(P) - 1 and d[k] < R.PASS_DIST and ph[k] == 'burn':
        sc.one_shot(whoosh2(v), k / R.TPS - 0.18, None, R.VOL_PASS, track=(tt, P))
    if ended:
        sc.one_shot(hit2(v, R.speed_norm(Vv[-1])), t_last, P[-1], R.VOL_HIT)


def render2(v):
    parts = []
    s1 = R.Scene(-0.15, 1.5, [-0.5, 1.5, 0.0], [1, 0, 0])
    play2(s1, v, bow_sound=True)
    parts.append(s1.out)
    P, _, _ = R.flight()
    xi = P[R.IGN][0]
    s2 = R.Scene(0.12, 1.75, [xi, 1.5, 5.0], [0, 0, -1])
    play2(s2, v)
    parts.append(s2.out)
    X2 = 210.0
    kc = int(np.argmin(np.abs(P[:, 0] - X2)))
    tc = kc / R.TPS
    s3 = R.Scene(tc - 0.95, tc + 0.95, [X2, 1.5, 4.0], [0, 0, -1])
    play2(s3, v)
    parts.append(s3.out)
    X3 = 190.0
    P3, _, _ = R.flight(X3)
    th = (len(P3) - 1) / R.TPS
    s4 = R.Scene(th - 0.95, th + 1.3, [X3 + 0.3, 1.5, 0.0], [-1, 0, 0])
    play2(s4, v, target_x=X3)
    parts.append(s4.out)
    fade = int(SR * 0.02)
    for q in parts:   # 잘린 끝이 「틱」 하지 않게
        q[:fade] *= np.linspace(0, 1, fade)[:, None]
        q[-fade:] *= np.linspace(1, 0, fade)[:, None]
    gap = np.zeros((int(SR * 0.6), 2))
    x = np.concatenate([parts[0], gap, parts[1], gap, parts[2], gap, parts[3]])
    x = np.tanh(x * 1.05) / np.tanh(1.05)
    return x * (0.89 / (np.max(np.abs(x)) + 1e-12))


def main():
    os.makedirs(OUT, exist_ok=True)
    for v in (1, 2, 3):
        x = render2(v)
        R.write_mp3(x, os.path.join(OUT, 'rocket2_%d_%s.mp3' % (v, V[v]['name'])))
        print('ok', v, '%.1fs' % (len(x) / SR))
        if '--check' in sys.argv:
            m = np.abs(x).mean(axis=1)
            blk = int(SR * 0.1)
            print(' ', ' '.join('%d' % min(9, 9 * m[i:i + blk].mean() / (m.max() * 0.4 + 1e-9)) for i in range(0, len(m) - blk, blk)))


if __name__ == '__main__':
    main()
