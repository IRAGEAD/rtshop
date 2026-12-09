#!/usr/bin/env python3
"""12-09 17:13 「추진 화살이 맞았을 때의 소리를 실제처럼 제대로 수정해줘」 → 맞은 것에 따라 다른 소리 (모두 새로 합성).

실제 소리의 짜임을 따름 (짧고 단단한 터짐 + 그 재질이 울리는 소리 + 남는 소리):
  몹 몸  : 화살촉이 뚫는 「틱」 + 살을 치는 「퍽」 (아주 짧음) + 몸이 받는 낮은 「쿵」 + 젖은 듯한 둔한 소리
  나무   : 「텅」 — 나무판이 울리는 몇 가지 높이 + 꽂힌 화살대가 떠는 「부르르릉」 + 나무 부스러기
  돌     : 「딱!」 — 높고 짧은 깨지는 소리 + 화살촉이 「팅」 + 돌 부스러기가 「타다닥」 떨어짐
  쇠     : 「쨍—」 — 쇠판이 길게 우는 어긋난 높이들 (맥놀이) + 낮은 울림
  흙 · 모래 : 「푹」 — 둔하게 파고드는 소리 + 흙 · 모래가 「사르르」 튐
  블록에 꽂히면 아직 타는 추진체가 「치이이—」 하다 「피식」 꺼짐 (몸에 맞으면 화살이 사라지므로 없음).
  멀리서 맞혔을 때 쏜 사람에게만: 짧고 작은 「퍽」 (알림).
빠를수록 세고 낮은 소리가 굵어짐. 날아오는 소리는 고르신 ㄱ-3 찢는 미사일 · 4배 (1.5초에 걸쳐) 그대로.

python3 tools/gen_rocket_sound_mock3.py → docs/design/a4/sound/rocket3_hit.mp3
차례: ① 몹 몸 → ② 나무 → ③ 돌 → ④ 쇠 → ⑤ 흙 · 모래 → ⑥ 멀리서 맞혔을 때 쏜 사람에게 들리는 알림 (세 번: 약 · 중 · 강).
"""
import os
import sys

import numpy as np

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import gen_rocket_sound_mock as R  # noqa: E402
import gen_rocket_sound_mock2 as R2  # noqa: E402
from gen_rocket_sound_mock import SR, norm, noise  # noqa: E402

R.VMAX = 12.0     # 고르신 4배 (1.5초에 걸쳐)
OUT = R.OUT
SHARP = 0         # 17:16 「더 날카롭게」: 1 = 날카롭게, 2 = 더 날카롭게 (터지는 소리를 밝고 짧고 크게, 울림 · 눌림을 줄임)


def snap(n, seed, amp=1.0):
    """아주 짧고 밝은 「딱」 (0.3ms) + 그 뒤 2ms 의 날카로운 갈라짐 — 날카로움의 바탕."""
    return amp * (1.2 * noise(n, 3000, 15000, seed) * dec(n, 0.0006, att=0.00005)
                  + 0.9 * noise(n, 1800, 12000, seed + 1) * dec(n, 0.0025 + 0.001 * SHARP, att=0.0001))


def rng(seed):
    return np.random.default_rng(seed)


def t_(n):
    return np.arange(n) / SR


def dec(n, tau, att=0.0003, start=0.0):
    t = t_(n) - start
    return np.where(t < 0, 0, np.minimum(1, np.maximum(t, 0) / att) * np.exp(-np.maximum(t, 0) / tau))


def modes(n, freqs, decays, amps, seed, start=0.0, jitter=0.03):
    r = rng(seed)
    t = t_(n) - start
    out = np.zeros(n)
    for f, d, a in zip(freqs, decays, amps):
        f = f * (1 + r.uniform(-jitter, jitter))
        out += a * np.sin(2 * np.pi * f * np.maximum(t, 0) + r.uniform(0, 6.28)) * np.where(t < 0, 0, np.exp(-np.maximum(t, 0) / d)) \
            * np.minimum(1, np.maximum(t, 0) / 0.0004)
    return out


def chirp_sine(n, f0, f1, tau_f, tau_a, start=0.0):
    t = np.maximum(t_(n) - start, 0)
    f = f1 + (f0 - f1) * np.exp(-t / tau_f)
    ph = 2 * np.pi * np.cumsum(f) / SR
    return np.sin(ph) * np.where(t_(n) < start, 0, np.minimum(1, t / 0.0005) * np.exp(-t / tau_a))


def debris(n, count, t0, t1, band, seed, amp=0.35, fall=1.0):
    r = rng(seed)
    out = np.zeros(n)
    for _ in range(count):
        tt = r.uniform(t0, t1)
        i = int(tt * SR)
        m = min(n - i, int(0.008 * SR))
        if m <= 0:
            continue
        a = amp * r.uniform(0.3, 1.0) * np.exp(-fall * (tt - t0) / max(1e-3, t1 - t0))
        out[i:i + m] += a * noise(m, band[0], band[1], int(r.integers(1, 1 << 30))) * np.exp(-np.arange(m) / (SR * r.uniform(0.0008, 0.002)))
    return out


def sputter(n, start, length, seed, muffle=False):
    """블록에 꽂힌 추진체가 남은 불을 뿜다 꺼짐 「치이이— 피식」."""
    t = t_(n) - start
    on = (t >= 0) & (t < length)
    env_ = np.where(on, np.minimum(1, np.maximum(t, 0) / 0.03) * (1 - np.clip(t / length, 0, 1)) ** 1.5, 0)
    x = noise(n, 1200 if not muffle else 300, 9000 if not muffle else 2500, seed) * (1 + 0.6 * np.sin(2 * np.pi * 31 * t_(n)))
    tp = t - (length - 0.02)
    pf = noise(n, 1500, 7000, seed + 1) * np.where((tp > 0) & (tp < 0.25), np.minimum(1, np.maximum(tp, 0) / 0.012) * np.exp(-np.maximum(tp, 0) / 0.06), 0)
    return 0.13 * x * env_ + 0.12 * pf


def space(x, wet=0.14, rt=0.45, seed=7):
    return R2.reverb(x, rt60=rt, wet=wet, seed=seed, early=((0.009, .45), (0.023, .3), (0.041, .2)))


def flesh(sn, seed=0):
    n = int(SR * 0.45)
    click = noise(n, 1500, 7000, 600 + seed) * dec(n, 0.0007)
    slap = noise(n, 350, 2600, 601 + seed) * dec(n, 0.013) + 0.35 * noise(n, 300, 2000, 602 + seed) * dec(n, 0.010, start=0.006)
    thump = chirp_sine(n, 140 + 20 * sn, 62, 0.025, 0.055 + 0.02 * sn)
    wet = noise(n, 120, 900, 603 + seed) * dec(n, 0.035, att=0.001) * (1 + 0.5 * rng(604 + seed).normal(size=n).cumsum()[:n] / np.sqrt(np.arange(1, n + 1)) * 0)
    settle = noise(n, 200, 3000, 605 + seed) * dec(n, 0.05, att=0.01, start=0.06) * 0.08
    if SHARP:
        slap = noise(n, 500, 4200, 601 + seed) * dec(n, 0.010 - 0.002 * SHARP) + 0.35 * noise(n, 450, 3500, 602 + seed) * dec(n, 0.008, start=0.005)
        thump = chirp_sine(n, 150 + 20 * sn, 66, 0.02, 0.045 - 0.005 * SHARP + 0.015 * sn)
    x = 0.45 * click + 1.0 * slap + (1.0 + 0.5 * sn) * (1.0, 0.85, 0.75)[SHARP] * thump + 0.55 * wet + settle + snap(n, 612 + seed, (0.0, 1.4, 2.2)[SHARP])
    x = R2.sat(x * (0.9 + 0.3 * sn), (1.6, 1.25, 1.1)[SHARP])
    return norm(space(x, (0.12, 0.09, 0.07)[SHARP], 0.4, 611 + seed), 0.62 + 0.33 * sn)


def wood(sn, seed=0):
    n = int(SR * 1.3)
    hit = noise(n, 1000, 8000, 620 + seed) * dec(n, 0.0012)
    body = modes(n, [196, 412, 735, 1180, 1720, 2480, 3300], [0.09, 0.07, 0.05, 0.04, 0.03, 0.02, 0.015],
                 [1, .8, .6, .45, .3, .2, .12], 621 + seed)
    thunk = chirp_sine(n, 130, 88, 0.02, 0.04)
    # 꽂힌 화살대가 떠는 「부르르릉」: 낮고 거친 떨림 (배음이 많은 소리) + 맥놀이
    t = t_(n)
    st = np.maximum(t - 0.015, 0)
    f = 62 + 6 * np.exp(-st / 0.1)
    ph = 2 * np.pi * np.cumsum(f) / SR
    saw = sum(np.sin(k * ph) / k for k in range(1, 18))
    buzz = R2.sat(saw, 1.5) * np.where(t < 0.015, 0, np.exp(-st / 0.24)) * (1 + 0.45 * np.sin(2 * np.pi * 8.5 * t))
    spec = np.fft.rfft(buzz)
    fr = np.maximum(np.fft.rfftfreq(n, 1 / SR), 1e-3)
    buzz = np.fft.irfft(spec / np.sqrt(1 + (fr / 1300) ** 4), n)
    spl = debris(n, 5, 0.01, 0.07, (2500, 9000), 622 + seed, 0.25)
    if SHARP:
        body = modes(n, [196, 412, 735, 1180, 1720, 2480, 3300, 4600], [0.07, 0.05, 0.04, 0.03, 0.025, 0.018, 0.013, 0.01],
                     [.8, .7, .6, .55, .45, .35, .25, .18], 621 + seed)
    x = 0.8 * hit + 0.9 * body + 0.7 * thunk + 0.32 * buzz / (np.max(np.abs(buzz)) + 1e-9) + spl + sputter(n, 0.18, 0.75, 623 + seed) \
        + snap(n, 625 + seed, (0.0, 1.4, 2.2)[SHARP])
    x = R2.sat(x * (0.85 + 0.3 * sn), (1.4, 1.2, 1.05)[SHARP])
    return norm(space(x, 0.14, 0.5, 624 + seed), 0.62 + 0.33 * sn)


def stone(sn, seed=0):
    n = int(SR * 1.2)
    crack = noise(n, 2000, 10000, 630 + seed) * dec(n, 0.003) + 0.6 * noise(n, 4000, 14000, 631 + seed) * dec(n, 0.0005)
    hi = modes(n, [1900, 3100, 4700, 6600], [0.025, 0.018, 0.012, 0.008], [.6, .5, .35, .25], 632 + seed)
    thud = chirp_sine(n, 190, 120, 0.01, 0.018)
    ting = modes(n, [3400, 5230], [0.06, 0.04], [.18, .1], 633 + seed, start=0.002)
    chips = debris(n, 16, 0.03, 0.28, (1800, 9000), 634 + seed, 0.32, fall=1.6)
    x = 1.0 * crack + 0.8 * hi + 0.45 * thud + (1 + 0.6 * SHARP) * ting + chips + sputter(n, 0.2, 0.7, 635 + seed) + snap(n, 637 + seed, (0.0, 1.3, 2.0)[SHARP])
    x = R2.sat(x * (0.85 + 0.3 * sn), (1.5, 1.25, 1.1)[SHARP])
    return norm(space(x, 0.16, 0.55, 636 + seed), 0.62 + 0.33 * sn)


def metal(sn, seed=0):
    n = int(SR * 1.6)
    strike = noise(n, 1000, 10000, 640 + seed) * dec(n, 0.001)
    f0 = 540
    ratios = [1.0, 2.32, 3.86, 5.56, 7.12]
    clang = modes(n, [f0 * r_ for r_ in ratios], [0.42, 0.28, 0.19, 0.12, 0.08], [1, .7, .5, .35, .25], 641 + seed, jitter=0.0) \
        + modes(n, [f0 * r_ + 1.6 for r_ in ratios], [0.42, 0.28, 0.19, 0.12, 0.08], [.6, .45, .3, .2, .12], 642 + seed, jitter=0.0)
    low = chirp_sine(n, 230, 205, 0.02, 0.12)
    x = 1.0 * strike + 0.38 * clang + 0.4 * low + sputter(n, 0.2, 0.7, 643 + seed) + snap(n, 645 + seed, (0.0, 1.4, 2.1)[SHARP])
    x = R2.sat(x * (0.85 + 0.3 * sn), (1.3, 1.15, 1.05)[SHARP])
    return norm(space(x, 0.16, 0.6, 644 + seed), 0.62 + 0.33 * sn)


def soft(sn, seed=0):
    n = int(SR * 1.1)
    thud = noise(n, 80, 700, 650 + seed) * dec(n, 0.025, att=0.0008) + 0.6 * chirp_sine(n, 95, 58, 0.02, 0.035)
    r = rng(651 + seed)
    grains = np.zeros(n)
    for _ in range(140):
        i = int(r.uniform(0.004, 0.22) * SR)
        m = min(n - i, int(0.003 * SR))
        grains[i:i + m] += r.uniform(.2, 1) * np.exp(-np.arange(m) / (SR * 0.0006))
    spec = np.fft.rfft(grains)
    fr = np.maximum(np.fft.rfftfreq(n, 1 / SR), 1e-3)
    grains = np.fft.irfft(spec / np.sqrt(1 + (2000 / fr) ** 4) / np.sqrt(1 + (fr / 8000) ** 4), n)
    grains = grains / (np.max(np.abs(grains)) + 1e-9) * np.exp(-t_(n) / 0.12)
    tsk = noise(n, 2000, 9000, 654 + seed) * dec(n, 0.0015, att=0.0001)
    x = 1.0 * thud + 0.3 * grains + 0.7 * sputter(n, 0.15, 0.55, 652 + seed, muffle=True) + (0.0, 0.55, 0.9)[SHARP] * tsk + snap(n, 655 + seed, (0.0, 1.0, 1.6)[SHARP])
    x = R2.sat(x * (0.85 + 0.3 * sn), (1.4, 1.2, 1.1)[SHARP])
    return norm(space(x, 0.1, 0.4, 653 + seed), 0.6 + 0.33 * sn)


def confirm(sn):
    """멀리서 맞혔을 때 쏜 사람에게만: 짧고 작은 「퍽」 (몸 소리를 줄여 또렷하게)."""
    x = flesh(sn, 9)[: int(SR * 0.18)]
    x = x * np.linspace(1, 0, len(x)) ** 0.5
    spec = np.fft.rfft(x)
    fr = np.maximum(np.fft.rfftfreq(len(x), 1 / SR), 1e-3)
    x = np.fft.irfft(spec / np.sqrt(1 + ((180, 450, 700)[SHARP] / fr) ** 2), len(x))
    return norm(x, 0.30 + 0.12 * sn)


def scene_for(material):
    X3 = 190.0
    P3, _, _ = R.flight(X3)
    th = (len(P3) - 1) / R.TPS
    sc = R.Scene(th - 0.75, th + 1.0, [X3, 1.5, 3.0], [0, 0, -1])
    tt = np.arange(len(P3)) / R.TPS
    _, Vv, _ = R.flight(X3)
    low, high = R2.jet_loops(3)
    a, b = R2.V[3]['pitch']
    pf = lambda s: a + b * s
    sc.tracked_loop(low, tt, P3, Vv, th - 0.8, th, R.VOL_FLIGHT, pf, lambda s: (0.7 + 0.3 * s) * np.cos(s * np.pi / 2), 6, fade_in=0.05, fade_out=0.006)
    sc.tracked_loop(high, tt, P3, Vv, th - 0.8, th, R.VOL_FLIGHT, pf, lambda s: (0.7 + 0.3 * s) * np.sin(s * np.pi / 2), 7, fade_in=0.05, fade_out=0.006)
    sn = R.speed_norm(Vv[-1])
    x = {'flesh': flesh, 'wood': wood, 'stone': stone, 'metal': metal, 'soft': soft}[material](sn)
    sc.one_shot(x, th, P3[-1], R.VOL_HIT)
    q = sc.out
    f = int(SR * 0.02)
    q[:f] *= np.linspace(0, 1, f)[:, None]
    q[-f:] *= np.linspace(1, 0, f)[:, None]
    return q


def main():
    global SHARP
    os.makedirs(OUT, exist_ok=True)
    for sh, name in ((0, 'rocket3_hit.mp3'), (1, 'rocket4_hit_가_날카롭게.mp3'), (2, 'rocket4_hit_나_더날카롭게.mp3')):
        SHARP = sh
        one(name)


def one(name):
    parts = [scene_for(m) for m in ('flesh', 'wood', 'stone', 'metal', 'soft')]
    conf = []
    for sn in (0.3, 0.65, 1.0):
        c = confirm(sn)
        conf.append(np.stack([c, c], -1))
        conf.append(np.zeros((int(SR * 0.45), 2)))
    gap = np.zeros((int(SR * 0.55), 2))
    seq = []
    for p_ in parts:
        seq += [p_, gap]
    seq += conf
    x = np.concatenate(seq)
    x = np.tanh(x * 1.05) / np.tanh(1.05)
    x = x * (0.89 / (np.max(np.abs(x)) + 1e-12))
    R.write_mp3(x, os.path.join(OUT, name))
    print('ok', name, '%.1fs' % (len(x) / SR))
    if '--check' in sys.argv:
        m = np.abs(x).mean(axis=1)
        blk = int(SR * 0.1)
        print(' '.join('%d' % min(9, 9 * m[i:i + blk].mean() / (m.max() * 0.4 + 1e-9)) for i in range(0, len(m) - blk, blk)))


if __name__ == '__main__':
    main()
