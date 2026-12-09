#!/usr/bin/env python3
"""12-09 16:21 「추진 화살의 효과음은 속도감을 잘 표현하는 효과음 — 특히 날아갈 때」 → 로켓 추진 화살 소리 시안 셋.

소리는 모두 이 스크립트가 숫자로 합성한다 (녹음 · 남의 소리 · 바닐라 소리 파일을 쓰지 않음 — 고르면 같은 방법으로 게임에 넣을 .ogg 를 만든다).
시안마다 「날아가는 소리」의 결이 다르다:  ㄱ 제트 「쉬이이—」 · ㄴ 휘슬 「삐유우웅」 · ㄷ 바람 가르기 「슈우욱」.

게임 안에서 들리는 그대로 흉내 낸다 (마인크래프트의 소리 장치가 할 수 있는 것만):
  · 날아가는 소리는 화살을 따라 움직이는 고리 소리 두 겹 (느릴 때 · 빠를 때). 빠를수록 「빠를 때」 쪽으로 섞이고 음 높이 · 크기가 오름.
  · 듣는 사람에게 다가오면 높게 · 멀어지면 낮게 (도플러 — 음 높이를 매 틱 바꿈, 마인크래프트의 한계 0.5 ~ 2.0 배).
  · 거리에 따라 곧게 작아짐 (마인크래프트 방식: 소리 크기 v 면 16·v 칸까지 들림). 좌우는 바라보는 방향으로.
  · 곁 8칸 안을 지나가면 「휘익」 바람 찢는 소리를 더함 · 점화 「푸슉!」 · 맞을 때 「퍽!」 (빠를수록 크게) · 다 타면 「피식」.

python3 tools/gen_rocket_sound_mock.py  →  docs/design/a4/sound/rocket_<a|b|c>_*.mp3  (+ 그래프 값 docs/design/a4/sound/passby_curve.json)
각 파일 = ① 쏜 사람이 듣는 소리 → (쉼) → ② 곁 4칸을 지나갈 때 → (쉼) → ③ 맞는 쪽 (정면에서 날아와 맞음).
"""
import json
import os
import subprocess
import sys

import numpy as np

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OUT = os.path.join(ROOT, 'docs/design/a4/sound')
SR = 44100
TPS = 20
LOOP_S = 2.0
N = int(SR * LOOP_S)
F = np.fft.rfftfreq(N, 1 / SR)
FF = np.maximum(F, 1e-3)
C_SOUND = 343.0 / TPS          # 1칸 = 1m 로 보고 소리 빠르기 (칸 / 틱)

# 로켓 (추천 「보통」): 끝까지 당겨 3칸/틱 → 0.5초 (10틱) 에 점화 → 1.5초 동안 6칸/틱 까지 → 점화 뒤 3초에 다 탐
IGN, RAMP, BURN, V0, VMAX = 10, 30, 60, 3.0, 6.0
# 소리 크기 (마인크래프트 volume: 16·v 칸까지 들림)
VOL_FUSE, VOL_FLIGHT, VOL_IGNITE, VOL_PASS, VOL_HIT = 1.5, 6.0, 6.0, 2.0, 3.0
PASS_DIST = 8.0


# ---------------------------------------------------------------- 고리 소리 만들기 (FFT 로 모양낸 잡음 = 끝과 처음이 저절로 이어짐)

def rng(seed):
    return np.random.default_rng(seed)


def shaped(shape, seed):
    r = rng(seed)
    spec = (r.normal(size=F.size) + 1j * r.normal(size=F.size)) * shape
    spec[0] = 0
    x = np.fft.irfft(spec, N)
    return x / (np.std(x) * 3.2 + 1e-12)


def bp(lo, hi, k=2):
    return 1 / np.sqrt(1 + (lo / FF) ** (2 * k)) / np.sqrt(1 + (FF / hi) ** (2 * k))


def lp(fc, k=2):
    return 1 / np.sqrt(1 + (FF / fc) ** (2 * k))


def peak(fc, q):
    return 1 / np.sqrt(1 + (q * (FF / fc - fc / FF)) ** 2)


def pink(lo=30.0):
    return 1 / np.sqrt(np.maximum(FF, lo) / 1000.0)


def slow(rate, seed):
    """느리게 출렁이는 값 (-1 ~ 1 쯤), 고리로 이어짐."""
    x = shaped(lp(rate, 3), seed)
    return x / (np.max(np.abs(x)) + 1e-12)


def crackle(per_s, seed, band=(900, 9000), decay_ms=1.2):
    r = rng(seed)
    n = int(per_s * LOOP_S)
    x = np.zeros(N)
    np.add.at(x, r.integers(0, N, n), r.exponential(1.0, n) ** 1.5 * r.choice([-1, 1], n))
    kl = int(SR * decay_ms / 1000 * 6)
    k = np.zeros(N)
    k[:kl] = r.normal(size=kl) * np.exp(-np.arange(kl) / (SR * decay_ms / 1000))
    y = np.fft.irfft(np.fft.rfft(x) * np.fft.rfft(k) * bp(*band), N)
    return y / (np.max(np.abs(y)) + 1e-12)


def tone(f0, vib_hz=0.0, vib_dev=0.0, wander=0.0, seed=0):
    """주기가 고리 길이에 맞는 소리 (f0 · vib_hz × 2초 = 정수)."""
    t = np.arange(N) / SR
    ph = 2 * np.pi * f0 * t
    if vib_hz:
        ph += (vib_dev / vib_hz) * np.sin(2 * np.pi * vib_hz * t)
    if wander:
        w = slow(4, seed)
        w -= w.mean()
        ph += 2 * np.pi * wander * np.cumsum(w) / SR
    return np.sin(ph)


def norm(x, peak_=0.9):
    return x * (peak_ / (np.max(np.abs(x)) + 1e-12))


def loops(kind):
    """(느릴 때, 빠를 때) 고리 소리 두 겹."""
    t = np.arange(N) / SR
    rumble = shaped(lp(150, 2) * pink(), 11)
    if kind == 'a':      # ㄱ 제트: 거친 분사 굉음 + 쉬익 + 고체 연료가 타닥이는 소리
        am1 = 1 + 0.20 * slow(14, 21)
        low = (0.85 * rumble + 0.75 * shaped(bp(220, 1300) * pink(), 12) + 0.30 * shaped(bp(1300, 5200), 13)) * am1 \
            + 0.22 * crackle(260, 14)
        am2 = 1 + 0.14 * slow(18, 22)
        high = (0.45 * rumble + 0.55 * shaped(bp(450, 2200) * pink(), 15) + 0.80 * shaped(bp(1900, 9500), 16)
                + 0.30 * shaped(peak(3400, 7) * bp(800, 9000), 17)) * am2 + 0.20 * crackle(380, 18)
    elif kind == 'b':    # ㄴ 휘슬: 불꽃놀이처럼 「삐—」 우는 소리 (빠르기에 따라 음이 오름) + 쉬익
        am = 1 + 0.10 * slow(10, 31)
        whistle = 0.55 * tone(1000.0, 7.0, 16.0, 9.0, 32) + 0.16 * tone(2000.0, 7.0, 32.0, 18.0, 32) + 0.05 * tone(3000.0, 7.0, 48.0)
        low = whistle * am + 0.30 * shaped(bp(1800, 7000), 33) * am + 0.35 * rumble + 0.08 * crackle(150, 34)
        high = (0.45 * whistle + 0.65 * shaped(bp(2600, 10500), 35) + 0.30 * shaped(peak(4200, 5) * bp(1000, 10000), 36)) * am \
            + 0.25 * rumble
    else:                # ㄷ 바람 가르기: 공기를 찢는 「슈우욱」 + 깃이 떠는 떨림
        fl1 = 1 + 0.34 * np.sin(2 * np.pi * 28.0 * t) * (0.6 + 0.4 * slow(6, 41))
        low = 0.95 * shaped(peak(650, 2.2) * bp(150, 4200), 42) * fl1 + 0.30 * rumble + 0.15 * shaped(bp(3000, 9000), 43)
        fl2 = 1 + 0.26 * np.sin(2 * np.pi * 40.0 * t) * (0.6 + 0.4 * slow(7, 44))
        high = 0.90 * shaped(peak(1750, 1.8) * bp(400, 9500), 45) * fl2 + 0.45 * shaped(bp(4200, 13000), 46) + 0.18 * rumble
    return norm(low, 0.8), norm(high, 0.8)


def fuse_loop():
    """심지가 타는 「치지직」 (점화 전, 작게)."""
    return norm(0.8 * crackle(520, 51, (1800, 9500), 0.8) + 0.35 * shaped(bp(2500, 9000), 52) * (1 + 0.5 * slow(9, 53)), 0.6)


# ---------------------------------------------------------------- 한 번 나는 소리

def env(n, a, d, sus=0.0):
    t = np.arange(n) / SR
    e = np.minimum(1, t / max(a, 1e-4)) * (sus + (1 - sus) * np.exp(-np.maximum(0, t - a) / d))
    return e


def noise(n, lo, hi, seed):
    r = rng(seed)
    x = r.normal(size=n)
    spec = np.fft.rfft(x)
    fr = np.maximum(np.fft.rfftfreq(n, 1 / SR), 1e-3)
    spec *= 1 / np.sqrt(1 + (lo / fr) ** 4) / np.sqrt(1 + (fr / hi) ** 4)
    y = np.fft.irfft(spec, n)
    return y / (np.std(y) * 3 + 1e-12)


def sweep(n, f0, f1, curve=1.0):
    t = np.linspace(0, 1, n)
    fr = f0 + (f1 - f0) * t ** curve
    return np.sin(2 * np.pi * np.cumsum(fr) / SR)


def ignite():
    n = int(SR * 0.9)
    burst = noise(n, 250, 7000, 61) * env(n, 0.004, 0.11)
    thump = sweep(n, 150, 55, 0.6) * env(n, 0.002, 0.13)
    chirp = sweep(n, 500, 2400, 0.7) * env(n, 0.03, 0.16) * 0.3
    hiss = noise(n, 1500, 9000, 62) * env(n, 0.05, 0.35) * 0.35
    return norm(1.0 * burst + 0.9 * thump + chirp + hiss, 0.95)


def whoosh():
    """곁을 지날 때: 높은 데서 낮게 떨어지는 바람 찢는 소리 (짧은 조각을 겹쳐 그 사이 걸러진 높이를 바꿈)."""
    n = int(SR * 0.7)
    out = np.zeros(n)
    hop, win = 512, 2048
    w = np.hanning(win)
    src = rng(71).normal(size=n + win)
    for s in range(0, n - win, hop):
        k = s / (n - win)
        fc = 3600 * (1 - k) + 420 * k
        seg = np.fft.rfft(src[s:s + win] * w)
        fr = np.maximum(np.fft.rfftfreq(win, 1 / SR), 1e-3)
        seg *= 1 / np.sqrt(1 + (2.0 * (fr / fc - fc / fr)) ** 2)
        out[s:s + win] += np.fft.irfft(seg, win) * w
    t = np.arange(n) / SR
    e = np.where(t < 0.18, (t / 0.18) ** 2, np.exp(-(t - 0.18) / 0.16))
    return norm(out * e, 0.95)


def hit(speed_norm):
    n = int(SR * 0.7)
    thud = sweep(n, 110, 42, 0.5) * env(n, 0.002, 0.16)
    crack = noise(n, 900, 7000, 81) * env(n, 0.001, 0.022)
    crunch = noise(n, 120, 1500, 82) * env(n, 0.003, 0.07)
    sizzle = noise(n, 2500, 9500, 83) * env(n, 0.05, 0.25) * 0.18
    x = 1.0 * thud + 0.75 * crack + 0.6 * crunch + sizzle
    return norm(x, 0.6 + 0.35 * speed_norm)


def fizzle():
    n = int(SR * 0.5)
    return norm(noise(n, 1500, 8000, 91) * env(n, 0.01, 0.12) * (1 + 0.6 * np.sin(2 * np.pi * 23 * np.arange(n) / SR)), 0.5)


def bow():
    """견주기용 활 소리 (바닐라 활 소리 대신 비슷하게 만든 것 — 게임에서는 바닐라 활 소리)."""
    n = int(SR * 0.45)
    p = 420
    buf = rng(95).uniform(-1, 1, p)
    out = np.zeros(n)
    for i in range(n):
        out[i] = buf[i % p]
        buf[i % p] = 0.5 * (buf[i % p] + buf[(i + 1) % p]) * 0.996
    return norm(out * env(n, 0.002, 0.12) + 0.5 * noise(n, 300, 3000, 96) * env(n, 0.001, 0.03), 0.55)


# ---------------------------------------------------------------- 날아가는 길 (매 틱)

def flight(target_x=None, ticks=200):
    pos = np.array([0.0, 1.5, 0.0])
    v = np.array([V0, 0.0, 0.0])
    P, Vv, ph = [], [], []
    s_ign = None
    for k in range(ticks):
        P.append(pos.copy()); Vv.append(v.copy())
        if k < IGN:
            ph.append('fuse')
        elif k < IGN + BURN:
            ph.append('burn')
        else:
            ph.append('coast')
        nxt = pos + v
        if target_x is not None and nxt[0] >= target_x:
            P.append(np.array([target_x, pos[1], pos[2]])); Vv.append(v.copy()); ph.append('hit')
            break
        pos = nxt
        if k < IGN:
            v = v * 0.99
        elif k < IGN + RAMP:
            if s_ign is None:
                s_ign = np.linalg.norm(v)
            u = (k - IGN + 1) / RAMP
            s = s_ign + (VMAX - s_ign) * (1 - (1 - u) ** 2)
            v = v / np.linalg.norm(v) * s
        elif k < IGN + BURN:
            v = v / np.linalg.norm(v) * VMAX
        else:
            v = v * 0.99 - np.array([0, 0.05, 0])
    return np.array(P), np.array(Vv), ph


def speed_norm(v):
    return float(np.clip((np.linalg.norm(v) - 2.7) / (VMAX - 2.7), 0, 1))


# ---------------------------------------------------------------- 게임 안처럼 들려주기

class Scene:
    def __init__(self, t0, t1, lis, facing):
        self.t0, self.t1 = t0, t1
        self.n = int((t1 - t0) * SR)
        self.out = np.zeros((self.n, 2))
        self.lis = np.array(lis, float)
        f = np.array(facing, float)
        self.right = np.cross(f, [0, 1, 0])
        self.right /= np.linalg.norm(self.right)
        self.ts = t0 + np.arange(self.n) / SR

    def gains(self, pos, vol):
        rel = pos - self.lis
        d = np.linalg.norm(rel, axis=-1)
        g = np.clip(1 - d / (16 * max(vol, 1.0)), 0, 1) * min(vol, 1.0)
        pan = np.clip(np.sum(rel * self.right, axis=-1) / np.maximum(d, 1e-6), -1, 1)
        a = (pan + 1) * np.pi / 4
        return g * np.cos(a), g * np.sin(a)

    def one_shot(self, x, t_start, pos, vol, track=None):
        """한 번 나는 소리. track = (틱 시각, 위치들) 이면 화살을 따라 움직임."""
        i0 = int(round((t_start - self.t0) * SR))
        n = len(x)
        ts = t_start + np.arange(n) / SR
        if track is None:
            gl, gr = self.gains(np.asarray(pos, float)[None, :], vol)
            gl, gr = np.full(n, gl[0]), np.full(n, gr[0])
        else:
            tt, pp = track
            p = np.stack([np.interp(ts, tt, pp[:, j]) for j in range(3)], -1)
            gl, gr = self.gains(p, vol)
        for ch, g in ((0, gl), (1, gr)):
            a, b = max(0, i0), min(self.n, i0 + n)
            if b > a:
                self.out[a:b, ch] += x[a - i0:b - i0] * g[a - i0:b - i0]

    def tracked_loop(self, loop, tt, pp, vv, t_from, t_to, vol, pitch_fn, level_fn, seed, fade_in=0.03, fade_out=0.03):
        """화살을 따라 움직이는 고리 소리: 음 높이 = pitch_fn(빠르기) × 도플러, 크기 = level_fn(빠르기) × 거리."""
        a = max(0, int((t_from - self.t0) * SR))
        b = min(self.n, int((t_to - self.t0) * SR))
        if b <= a:
            return np.zeros(0)
        ts = self.ts[a:b]
        tick = np.clip(np.interp(ts, tt, np.arange(len(tt))), 0, len(tt) - 1)
        p = np.stack([np.interp(ts, tt, pp[:, j]) for j in range(3)], -1)
        v = np.stack([np.interp(ts, tt, vv[:, j]) for j in range(3)], -1)
        rel = self.lis - p
        d = np.maximum(np.linalg.norm(rel, axis=-1), 1e-3)
        vr = np.sum(v * rel, axis=-1) / d               # 다가오는 빠르기 (칸 / 틱)
        dop = C_SOUND / np.maximum(C_SOUND - vr, 1e-3)
        sn = np.clip((np.linalg.norm(v, axis=-1) - 2.7) / (VMAX - 2.7), 0, 1)
        # 마인크래프트처럼 음 높이 · 크기는 매 틱 한 번 바뀜
        step = np.floor(tick)
        _, first = np.unique(step, return_index=True)
        idx = np.searchsorted(first, np.arange(len(step)), side='right') - 1
        pitch = np.clip(pitch_fn(sn) * dop, 0.5, 2.0)[first][idx]
        level = level_fn(sn)[first][idx]
        pos0 = rng(seed).integers(0, len(loop))
        ph = pos0 + np.cumsum(pitch)
        i = np.floor(ph).astype(np.int64)
        fr = ph - i
        x = loop[i % len(loop)] * (1 - fr) + loop[(i + 1) % len(loop)] * fr
        x = x * level
        nf_in, nf_out = int(fade_in * SR), int(fade_out * SR)
        e = np.ones(len(x))
        if nf_in:
            e[:min(nf_in, len(x))] = np.linspace(0, 1, min(nf_in, len(x)))
        if nf_out:
            e[-min(nf_out, len(x)):] *= np.linspace(1, 0, min(nf_out, len(x)))
        gl, gr = self.gains(p, vol)
        self.out[a:b, 0] += x * e * gl
        self.out[a:b, 1] += x * e * gr
        return pitch


def play_rocket(sc, kind, target_x=None, bow_sound=False):
    P, V, ph = flight(target_x)
    tt = np.arange(len(P)) / TPS
    low, high = loops(kind)
    fuse = fuse_loop()
    t_ign = IGN / TPS
    ended = 'hit' if ph[-1] == 'hit' else None
    t_end_burn = (IGN + BURN) / TPS
    t_last = (len(P) - 1) / TPS
    t_stop = min(t_end_burn, t_last)
    if bow_sound:
        sc.one_shot(bow(), 0.0, sc.lis + [0.3, 0, 0], 1.0)
    # 쏠 때 ~ 점화: 심지 소리가 화살을 따라감
    sc.tracked_loop(fuse, tt, P, V, 0.02, t_ign + 0.02, VOL_FUSE, lambda s: np.ones_like(s), lambda s: np.full_like(s, 0.55), 5,
                    fade_in=0.02, fade_out=0.04)
    sc.one_shot(ignite(), t_ign, P[IGN], VOL_IGNITE)
    if kind == 'b':
        pf = lambda s: 0.78 + 0.62 * s
    else:
        pf = lambda s: 0.84 + 0.46 * s
    lf_low = lambda s: (0.72 + 0.28 * s) * np.cos(s * np.pi / 2)
    lf_high = lambda s: (0.72 + 0.28 * s) * np.sin(s * np.pi / 2)
    fo = 0.012 if ended else 0.25
    pitch = sc.tracked_loop(low, tt, P, V, t_ign, t_stop, VOL_FLIGHT, pf, lf_low, 6, fade_in=0.06, fade_out=fo)
    sc.tracked_loop(high, tt, P, V, t_ign, t_stop, VOL_FLIGHT, pf, lf_high, 7, fade_in=0.06, fade_out=fo)
    if not ended and t_end_burn < sc.t1:
        sc.one_shot(fizzle(), t_end_burn, P[min(IGN + BURN, len(P) - 1)], VOL_FLIGHT)
    # 곁을 지날 때
    rel = P - sc.lis
    d = np.linalg.norm(rel, axis=1)
    k = int(np.argmin(d))
    if 0 < k < len(P) - 1 and d[k] < PASS_DIST and ph[k] == 'burn':
        sc.one_shot(whoosh(), k / TPS - 0.18, None, VOL_PASS, track=(tt, P))
    if ended:
        sc.one_shot(hit(speed_norm(V[-1])), t_last, P[-1], VOL_HIT)
    return P, V, tt


def render(kind):
    parts = []
    # ① 쏜 사람 (화살 바로 뒤, 날아가는 쪽을 봄)
    s1 = Scene(-0.15, 1.55, [-0.5, 1.5, 0.0], [1, 0, 0])
    play_rocket(s1, kind, bow_sound=True)
    parts.append(s1.out)
    # ② 곁 4칸을 지나갈 때 (길을 바라봄, 왼쪽에서 와서 오른쪽으로)
    P, _, _ = flight()
    X2 = 210.0
    kc = int(np.argmin(np.abs(P[:, 0] - X2)))
    tc = kc / TPS
    s2 = Scene(tc - 0.95, tc + 0.95, [X2, 1.5, 4.0], [0, 0, -1])
    play_rocket(s2, kind)
    parts.append(s2.out)
    # ③ 맞는 쪽 (정면에서 날아와 맞음)
    X3 = 190.0
    P3, _, _ = flight(X3)
    th = (len(P3) - 1) / TPS
    s3 = Scene(th - 0.95, th + 0.85, [X3 + 0.3, 1.5, 0.0], [-1, 0, 0])
    play_rocket(s3, kind, target_x=X3)
    parts.append(s3.out)
    gap = np.zeros((int(SR * 0.7), 2))
    x = np.concatenate([parts[0], gap, parts[1], gap, parts[2]])
    x = np.tanh(x * 1.1) / np.tanh(1.1)
    return x * (0.89 / (np.max(np.abs(x)) + 1e-12)), (s2, kc, X2)


def write_mp3(x, path):
    import wave
    tmp = path[:-4] + '.wav'
    pcm = (np.clip(x, -1, 1) * 32767).astype('<i2')
    with wave.open(tmp, 'wb') as w:
        w.setnchannels(2); w.setsampwidth(2); w.setframerate(SR)
        w.writeframes(pcm.tobytes())
    subprocess.run(['ffmpeg', '-y', '-loglevel', 'error', '-i', tmp, '-codec:a', 'libmp3lame', '-b:a', '192k', path], check=True)
    os.remove(tmp)


def passby_curve(kind='a'):
    """그림에 넣을 곡선: 곁 4칸을 지날 때의 음 높이 · 크기 (틱마다)."""
    P, V, _ = flight()
    lis = np.array([210.0, 1.5, 4.0])
    rows = []
    pf = (lambda s: 0.78 + 0.62 * s) if kind == 'b' else (lambda s: 0.84 + 0.46 * s)
    for k in range(IGN, IGN + BURN):
        rel = lis - P[k]
        d = float(np.linalg.norm(rel))
        vr = float(np.dot(V[k], rel) / max(d, 1e-3))
        sn = speed_norm(V[k])
        pitch = float(np.clip(pf(sn) * C_SOUND / (C_SOUND - vr), 0.5, 2.0))
        g = max(0.0, 1 - d / (16 * VOL_FLIGHT)) * (0.72 + 0.28 * sn)
        rows.append(dict(t=k / TPS, pitch=pitch, level=g, dist=d, speed=float(np.linalg.norm(V[k]))))
    return rows


def main():
    os.makedirs(OUT, exist_ok=True)
    names = {'a': '제트', 'b': '휘슬', 'c': '바람'}
    for kind in 'abc':
        x, _ = render(kind)
        write_mp3(x, os.path.join(OUT, 'rocket_%s_%s.mp3' % (kind, names[kind])))
        print('ok', kind, '%.1fs' % (len(x) / SR))
    with open(os.path.join(OUT, 'passby_curve.json'), 'w') as f:
        json.dump({k: passby_curve(k) for k in 'ab'}, f, ensure_ascii=False)
    # 흐름 확인용 (소리 크기를 잘게 나눠 숫자로)
    if '--check' in sys.argv:
        for kind in 'abc':
            x, _ = render(kind)
            m = np.abs(x).mean(axis=1)
            blk = int(SR * 0.1)
            print(kind, ' '.join('%d' % (9 * m[i:i + blk].mean() / (m.max() * 0.5 + 1e-9)) for i in range(0, len(m) - blk, blk)))


if __name__ == '__main__':
    main()
