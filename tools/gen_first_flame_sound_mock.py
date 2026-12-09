#!/usr/bin/env python3
"""12-09 18:04 「최초의 불꽃 화살도 이펙트나 효과음 면 등에서 추진 화살보다 화려하고 멋있게」 — 소리 견본 셋 (모두 새로 합성).

python3 tools/gen_first_flame_sound_mock.py  →  docs/design/ff/sound/ff_ㄱ_불사조.mp3 · ff_ㄴ_태양.mp3 · ff_ㄷ_태초.mp3

한 파일의 차례 (쏜 사람이 듣는 대로, 약 11초):
  0.0 당기기 (점점 차오름) → 1.3 다 당김 → 1.9 쏨 → 날아감 (멀어지며 낮아짐) → 3.7 맞힘 (25칸쯤 앞, 파문) → 낙인 (지글 세 번)
  → 6.2 돌아옴 (다가와 손에) → 8.2 맞을 때의 소리를 가까이서 한 번 더.
로켓 추진 화살 (점화 「퍽」 · 찢는 미사일 소리 · 맞을 때 「딱」) 보다 크고 길고 겹이 많게 — 낮은 울림 · 높은 울림 · 남는 소리를 함께.
"""
import os
import subprocess
import sys

import numpy as np

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import gen_rocket_sound_mock2 as R2  # noqa: E402
from gen_rocket_sound_mock import SR  # noqa: E402

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OUT = os.path.join(ROOT, 'docs/design/ff/sound')
LEN = 11.0


def T(n):
    return np.arange(n) / SR


def N(sec):
    return int(round(sec * SR))


def rng(seed):
    return np.random.default_rng(seed)


def noise(n, lo, hi, seed):
    x = rng(seed).normal(size=n)
    spec = np.fft.rfft(x)
    f = np.maximum(np.fft.rfftfreq(n, 1 / SR), 1e-3)
    spec *= 1 / np.sqrt(1 + (lo / f) ** 4) / np.sqrt(1 + (f / hi) ** 4)
    y = np.fft.irfft(spec, n)
    return y / (np.std(y) * 3 + 1e-12)


def mixlen(*xs):
    """길이가 다른 소리들을 앞을 맞춰 더한다."""
    n = max(len(x) for x in xs)
    y = np.zeros(n)
    for x in xs:
        y[:len(x)] += x
    return y


def env(n, a, d, sus=0.0, hold=0.0):
    t = T(n)
    e = np.minimum(1, t / max(a, 1e-4))
    return e * np.where(t < a + hold, 1.0, sus + (1 - sus) * np.exp(-np.maximum(0, t - a - hold) / max(d, 1e-4)))


def fade(x, a=0.01, b=0.05):
    n = len(x)
    e = np.ones(n)
    na, nb = min(n, N(a)), min(n, N(b))
    if na:
        e[:na] = np.linspace(0, 1, na)
    if nb:
        e[-nb:] *= np.linspace(1, 0, nb)
    return x * e


def tv_band(x, centers, q=1.2, nfft=2048, hop=512):
    """시간에 따라 가운데 높이가 움직이는 띠 거르기 (STFT 로). centers: 샘플마다의 Hz."""
    n = len(x)
    win = np.hanning(nfft)
    pad = np.concatenate([np.zeros(nfft), x, np.zeros(nfft)])
    out = np.zeros_like(pad)
    norm = np.zeros_like(pad)
    f = np.fft.rfftfreq(nfft, 1 / SR)
    for s in range(0, len(pad) - nfft, hop):
        c = centers[min(n - 1, max(0, s + nfft // 2 - nfft))]
        g = 1 / (1 + (q * (np.maximum(f, 1) / c - c / np.maximum(f, 1))) ** 2)
        seg = np.fft.irfft(np.fft.rfft(pad[s:s + nfft] * win) * g, nfft)
        out[s:s + nfft] += seg * win
        norm[s:s + nfft] += win ** 2
    y = out / np.maximum(norm, 1e-6)
    return y[nfft:nfft + n]


def pitch(x, ratio):
    """샘플마다의 빠르기 비율로 읽어 높낮이를 바꾼다 (도플러)."""
    pos = np.cumsum(ratio)
    pos = pos - pos[0]
    pos = np.clip(pos, 0, len(x) - 1)
    return np.interp(pos, np.arange(len(x)), x)


def partials(n, fs, decays, amps, seed=0, att=0.002, detune=0.0):
    t = T(n)
    r = rng(seed)
    y = np.zeros(n)
    for f, d, a in zip(fs, decays, amps):
        f2 = f * (1 + r.uniform(-detune, detune))
        y += a * np.sin(2 * np.pi * f2 * t + r.uniform(0, 6.28)) * np.exp(-t / d)
    return y * np.minimum(1, t / att)


def bell(n, f0, seed=0, decay=1.6, bright=1.0):
    ratios = [1.0, 2.0, 2.76, 3.0, 4.07, 5.43, 6.8]
    amps = [1.0, 0.55, 0.6 * bright, 0.25, 0.35 * bright, 0.22 * bright, 0.12 * bright]
    decs = [decay, decay * 0.7, decay * 0.55, decay * 0.5, decay * 0.35, decay * 0.25, decay * 0.18]
    return partials(n, [f0 * r for r in ratios], decs, amps, seed, detune=0.002)


def gong(n, f0, seed=0, decay=3.0):
    ratios = [1.0, 1.52, 2.01, 2.48, 3.12, 3.8, 4.6, 5.9]
    amps = [1.0, 0.7, 0.55, 0.5, 0.35, 0.3, 0.2, 0.12]
    y = partials(n, [f0 * r for r in ratios], [decay * k for k in (1, .9, .8, .7, .55, .45, .35, .25)], amps, seed, att=0.006, detune=0.004)
    t = T(n)
    return y * (1 + 0.25 * np.sin(2 * np.pi * 3.1 * t))   # 맥놀이


def crackle(n, per_s, seed, band=(1500, 9000), dec_ms=0.8):
    r = rng(seed)
    x = np.zeros(n)
    k = int(per_s * n / SR)
    np.add.at(x, r.integers(0, n, k), r.exponential(1.0, k) ** 1.6 * r.choice([-1, 1], k))
    kl = int(SR * dec_ms / 1000 * 6)
    ker = r.normal(size=kl) * np.exp(-np.arange(kl) / (SR * dec_ms / 1000))
    y = np.convolve(x, ker)[:n]
    spec = np.fft.rfft(y)
    f = np.maximum(np.fft.rfftfreq(n, 1 / SR), 1e-3)
    spec *= 1 / np.sqrt(1 + (band[0] / f) ** 4) / np.sqrt(1 + (f / band[1]) ** 4)
    y = np.fft.irfft(spec, n)
    return y / (np.max(np.abs(y)) + 1e-12)


def roar(n, seed, lo=60, hi=2200, am=0.25, am_hz=9.0):
    t = T(n)
    base = noise(n, lo, hi, seed) * 1.4 + 0.5 * noise(n, 30, 180, seed + 1)
    wob = 1 + am * np.sin(2 * np.pi * am_hz * t + rng(seed).uniform(0, 6)) * (0.6 + 0.4 * np.sin(2 * np.pi * 1.3 * t))
    return base * wob + 0.25 * crackle(n, 300, seed + 2)


def boom(n, seed, f0=70, f1=32, dur=0.9):
    t = T(n)
    f = f1 + (f0 - f1) * np.exp(-t / 0.18)
    sub = np.sin(2 * np.pi * np.cumsum(f) / SR) * np.exp(-t / dur)
    hit = noise(n, 80, 6000, seed) * np.exp(-t / 0.06) * 1.4 + noise(n, 40, 900, seed + 1) * np.exp(-t / 0.4) * 0.9
    return R2.sat(sub * 1.6 + hit, 2.2)


def cry(n, seed, f0=2200, f1=3300, f2=1500, vib=7.0):
    """새의 외침 같은 높은 소리 (오르다 내려옴, 떨림)."""
    t = T(n)
    u = t / max(t[-1], 1e-6)
    f = np.where(u < 0.3, f0 + (f1 - f0) * np.clip(u / 0.3, 0, 1) ** 0.7, f1 + (f2 - f1) * np.clip((u - 0.3) / 0.7, 0, 1) ** 1.3)
    f = f * (1 + 0.025 * np.sin(2 * np.pi * vib * t))
    ph = 2 * np.pi * np.cumsum(f) / SR
    y = np.sin(ph) + 0.45 * np.sin(2 * ph + 0.4) + 0.2 * np.sin(3 * ph + 1.1)
    y += 0.25 * noise(n, 1500, 7000, seed) * (0.5 + 0.5 * np.sin(ph * 0.5))
    return y * np.sin(np.pi * np.clip(u, 0, 1)) ** 0.6


def pad(n, freqs, seed, att=0.4, rel=0.4, det=0.004, bright=0.6):
    """노래하듯 이어지는 화음 (여러 겹의 조금씩 어긋난 소리 · 배음)."""
    t = T(n)
    r = rng(seed)
    y = np.zeros(n)
    for f in freqs:
        for k in range(3):
            fd = f * (1 + r.uniform(-det, det))
            ph = 2 * np.pi * fd * t + r.uniform(0, 6.28)
            y += (np.sin(ph) + bright * 0.5 * np.sin(2 * ph) + bright * 0.25 * np.sin(3 * ph) + bright * 0.12 * np.sin(4 * ph)) / 3
    e = np.minimum(1, t / att) * np.minimum(1, (t[-1] - t) / rel)
    return y * e / len(freqs)


def sparkles(n, per_s, seed, lo=3000, hi=7000, dec=0.08):
    r = rng(seed)
    y = np.zeros(n)
    k = max(1, int(per_s * n / SR))
    for _ in range(k):
        s = r.integers(0, max(1, n - N(0.3)))
        m = N(0.3)
        f = r.uniform(lo, hi)
        tt = T(m)
        y[s:s + m] += np.sin(2 * np.pi * f * tt) * np.exp(-tt / dec) * r.uniform(0.3, 1.0)
    return y


def drone(n, f0, seed, formants=(700, 1150, 2400), whistle=1650):
    """목으로 부르는 듯한 낮은 소리 + 위에 뜨는 휘파람 같은 배음."""
    t = T(n)
    ph = 2 * np.pi * f0 * t
    y = np.zeros(n)
    for h in range(1, 40):
        f = f0 * h
        if f > 6000:
            break
        g = sum(1 / (1 + ((f - fm) / (fm * 0.12)) ** 2) for fm in formants) * 0.8 + 0.15 / h
        g += 2.2 / (1 + ((f - whistle) / 60) ** 2)
        y += g * np.sin(h * ph + rng(seed + h).uniform(0, 6.28))
    return y / 6


# ------------------------------------------------------------------ 섞기

class Mix:
    def __init__(s, sec=LEN):
        s.L = np.zeros(N(sec))
        s.R = np.zeros(N(sec))

    def add(s, x, at, gain=1.0, pan=0.0):
        i = N(at)
        x = x[:max(0, len(s.L) - i)]
        gl = gain * np.sqrt(0.5 * (1 - pan))
        gr = gain * np.sqrt(0.5 * (1 + pan))
        s.L[i:i + len(x)] += x * gl
        s.R[i:i + len(x)] += x * gr

    def addst(s, x, at, gain, pan_curve):
        i = N(at)
        x = x[:max(0, len(s.L) - i)]
        p = pan_curve[:len(x)]
        s.L[i:i + len(x)] += x * gain * np.sqrt(0.5 * (1 - p))
        s.R[i:i + len(x)] += x * gain * np.sqrt(0.5 * (1 + p))

    def out(s):
        st = np.stack([s.L, s.R], 1)
        st = st / (np.max(np.abs(st)) + 1e-9) * 0.92
        return st


def far(x, dist, rt=1.4, wet=0.5, seed=5):
    """멀리서 난 소리: 작아지고 높은 소리가 줄고 울림이 섞임."""
    n = len(x)
    spec = np.fft.rfft(x)
    f = np.maximum(np.fft.rfftfreq(n, 1 / SR), 1)
    cut = max(1500, 12000 - dist * 260)
    spec *= 1 / np.sqrt(1 + (f / cut) ** 2)
    y = np.fft.irfft(spec, n)
    y = R2.reverb(y, rt60=rt, wet=wet, seed=seed)
    return y / max(1.0, dist / 6.0)


def flight_path(n, speed_bps=60.0, start=2.0):
    """쏜 사람에게서 멀어지는 빠르기 → (높낮이 비율, 크기)."""
    t = T(n)
    d = start + speed_bps * t
    v = speed_bps / 20.0          # 칸/틱
    c = 343.0 / 20.0
    ratio = np.full(n, 1.0 / (1 + v / c))
    gain = 1 / np.maximum(1.0, d / 4.0) ** 0.9
    return ratio, gain


def return_path(n, dur):
    t = T(n)
    u = t / dur
    d = 25 * (1 - u) + 0.8
    v = 25 / dur / 20.0
    c = 343.0 / 20.0
    ratio = np.full(n, 1 + v / c)
    gain = 1 / np.maximum(1.0, d / 3.0) ** 0.9
    return ratio, gain


# ------------------------------------------------------------------ ㄱ 불사조

def phoenix():
    m = Mix()
    # 당기기: 불이 차오르는 소리 (지글 + 아래에서 위로 오르는 숨결) · 다 당기면 짧은 새 울음 + 맑은 종
    n = N(1.3)
    t = T(n)
    rise = tv_band(noise(n, 100, 8000, 11), 300 + 1500 * (t / t[-1]) ** 1.5, q=1.5) * (0.3 + 0.7 * t / t[-1])
    m.add(fade(rise * 1.2 + 0.5 * crackle(n, 120, 12) * (t / t[-1]), 0.05, 0.05), 0.0, 1.8)
    m.add(fade(cry(N(0.45), 13, 2000, 2900, 2400)), 1.3, 0.35, 0.15)
    m.add(bell(N(1.5), 1320, 14, decay=0.8) * 0.5, 1.3, 0.25)
    # 쏨: 「푸확」 날갯짓 + 외침
    n2 = N(0.6)
    t2 = T(n2)
    flap = noise(n2, 120, 4000, 15) * np.exp(-t2 / 0.12) * 1.2 + np.sin(2 * np.pi * 70 * t2) * np.exp(-t2 / 0.15)
    m.add(fade(R2.sat(flap, 1.6)), 1.9, 1.0)
    m.add(fade(cry(N(0.6), 16, 2400, 3600, 2000)), 1.92, 0.55, 0.1)
    # 날아감: 불의 으르렁 + 날개 떨림 (6 Hz) + 높은 울음이 멀어지며 낮아짐
    n3 = N(1.8)
    t3 = T(n3)
    ratio, g = flight_path(n3)
    body = roar(n3, 17, am=0.35, am_hz=6.0) * 0.8 + 0.35 * cry(n3, 18, 2600, 2700, 2300, vib=5.0)
    body = pitch(body, ratio) * g
    m.addst(fade(body, 0.02, 0.2), 2.0, 1.0, np.linspace(0.0, 0.25, n3))
    # 맞힘 (25칸쯤 앞): 터짐 + 날개가 펼쳐지는 바람 + 불새의 외침 · 파문 「우웅」
    hit = impact_phoenix()
    m.add(far(hit, 22, rt=1.6, wet=0.45, seed=19), 3.7, 1.5, 0.25)
    # 낙인: 지글 세 번
    for k in range(3):
        nb = N(0.45)
        sz = crackle(nb, 900, 20 + k, (2500, 11000), 0.5) * env(nb, 0.01, 0.15) + noise(nb, 3000, 11000, 30 + k) * env(nb, 0.005, 0.12) * 0.5
        m.add(far(sz, 22, rt=0.8, wet=0.3, seed=21), 4.4 + k * 0.6, 0.6, 0.25)
    # 돌아옴: 다가오는 바람 (높아짐) + 짧은 울음 + 손에 닿는 종
    m.add(return_sound('phoenix'), 6.2, 1.0, -0.05)
    # 가까이서 한 번 더
    m.add(R2.reverb(impact_phoenix(), rt60=1.2, wet=0.25, seed=23)[:N(2.6)], 8.2, 1.0)
    return m.out()


def impact_phoenix():
    n = N(2.4)
    t = T(n)
    y = boom(n, 31, 75, 30, 0.8) * 1.2
    y += tv_band(noise(n, 80, 9000, 32), 400 + 3000 * (1 - np.exp(-t / 0.5)), q=1.0) * np.exp(-t / 0.5) * 1.1   # 펼쳐지는 날개
    y += 0.9 * crackle(n, 500, 33, (1200, 10000), 1.0) * np.exp(-t / 0.7)
    sc = np.zeros(n)
    c = cry(N(1.0), 34, 3200, 3900, 1300, vib=9.0)
    sc[N(0.05):N(0.05) + len(c)] = c
    y += sc * 0.7
    ripple = np.sin(2 * np.pi * (55 + 25 * np.exp(-t / 0.2)) * t) * env(n, 0.06, 0.4) * 0.8
    y += np.concatenate([np.zeros(N(0.18)), ripple[:n - N(0.18)]])
    return y


def return_sound(kind):
    n = N(1.0)
    t = T(n)
    ratio, g = return_path(n, 1.0)
    if kind == 'phoenix':
        w = tv_band(noise(n, 200, 9000, 41), 500 + 2500 * (t / t[-1]) ** 2, q=1.4) * (0.2 + 0.8 * (t / t[-1]) ** 2)
        w = pitch(w + 0.25 * cry(n, 42, 2300, 2500, 2900), ratio) * g * 2.5
        arrive = mixlen(bell(N(1.4), 1760, 43, decay=0.9) * 0.6, cry(N(0.3), 44, 2600, 3400, 3000) * 0.3)
    elif kind == 'sun':
        w = sparkles(n, 40, 45, 2500, 6000, 0.06) * (0.3 + 0.7 * t / t[-1]) + tv_band(noise(n, 300, 9000, 46), 800 + 3000 * t / t[-1], q=2.0) * 0.5
        w = pitch(w, ratio) * g * 2.5
        arrive = sum(bell(N(1.6), f, 47 + i, decay=1.0) * 0.3 for i, f in enumerate((1046.5, 1318.5, 1568.0)))
    else:
        rev = gong(n, 160, 48, decay=0.6)[::-1] * (t / t[-1]) ** 2
        w = pitch(rev + tv_band(noise(n, 200, 6000, 49), 400 + 1500 * t / t[-1], q=2.5) * 0.4, ratio) * g * 2.5
        arrive = partials(N(1.4), [2350, 2390, 3120, 4700], [0.9, 0.9, 0.6, 0.4], [1, 0.8, 0.5, 0.3], 50) * 0.5
    out = np.zeros(N(2.2))
    out[:n] += fade(w, 0.05, 0.02)
    out[n - N(0.02):n - N(0.02) + len(arrive)] += arrive[:N(2.2) - n + N(0.02)]
    return out


# ------------------------------------------------------------------ ㄴ 태양

def sun():
    m = Mix()
    n = N(1.3)
    t = T(n)
    ch = pad(n, [110, 164.8, 220, 329.6], 51, att=0.5, rel=0.05, bright=0.8)
    ch = pitch(ch, 1 + 0.18 * (t / t[-1]))   # 차오르며 조금 높아짐
    m.add(fade(ch * 1.3 + sparkles(n, 25, 52) * 0.25 * (t / t[-1]), 0.1, 0.03), 0.0, 0.9)
    m.add(sum(bell(N(2.0), f, 53 + i, decay=1.2, bright=1.2) for i, f in enumerate((880, 1108.7, 1318.5))) * 0.35, 1.3, 0.5)
    # 쏨: 천둥 같은 「쾅」 + 지글
    n2 = N(1.0)
    t2 = T(n2)
    m.add(fade(boom(n2, 54, 90, 40, 0.5) * 0.9 + noise(n2, 2000, 12000, 55) * np.exp(-t2 / 0.25) * 0.4), 1.9, 1.0)
    # 날아감: 거센 불 + 밝은 화음이 멀어지며
    n3 = N(1.8)
    ratio, g = flight_path(n3)
    body = roar(n3, 56, lo=80, hi=4000, am=0.15, am_hz=13.0) * 0.8 + pad(n3, [440, 659.3, 880], 57, att=0.05, rel=0.3, bright=1.0) * 1.2
    m.addst(fade(pitch(body, ratio) * g, 0.02, 0.2), 2.0, 1.0, np.linspace(0, 0.25, n3))
    hit = impact_sun()
    m.add(far(hit, 22, rt=2.2, wet=0.5, seed=58), 3.7, 1.5, 0.25)
    for k in range(3):
        nb = N(0.5)
        tb = T(nb)
        hm = np.sin(2 * np.pi * 220 * tb) * env(nb, 0.03, 0.2) * 0.6 + crackle(nb, 600, 60 + k, (2000, 10000), 0.6) * env(nb, 0.01, 0.15) * 0.5
        m.add(far(hm, 22, rt=0.9, wet=0.3, seed=61), 4.4 + k * 0.6, 0.6, 0.25)
    m.add(return_sound('sun'), 6.2, 1.0, -0.05)
    m.add(R2.reverb(impact_sun(), rt60=1.6, wet=0.25, seed=62)[:N(2.6)], 8.2, 1.0)
    return m.out()


def impact_sun():
    n = N(2.6)
    t = T(n)
    y = boom(n, 63, 60, 26, 1.2) * 1.4
    y += noise(n, 30, 400, 64) * env(n, 0.02, 0.9) * 0.9                                     # 길게 남는 우르릉
    y += sum(bell(n, f, 65 + i, decay=1.6, bright=1.3) for i, f in enumerate((523.3, 659.3, 784.0, 1046.5))) * 0.45
    y += tv_band(noise(n, 100, 9000, 66), 300 + 4000 * (1 - np.exp(-t / 0.35)), q=0.8) * np.exp(-t / 0.45) * 0.9   # 충격파
    y += sparkles(n, 30, 67, 2500, 7000, 0.12) * np.exp(-t / 1.0) * 0.5
    return y


# ------------------------------------------------------------------ ㄷ 태초의 문양

def rune():
    m = Mix()
    n = N(1.3)
    t = T(n)
    dr = drone(n, 98, 71) * (0.25 + 0.75 * t / t[-1])
    m.add(fade(dr * 1.2 + crackle(n, 150, 72, (900, 7000), 1.0) * 0.35 * (t / t[-1]), 0.1, 0.03), 0.0, 0.9)
    m.add(partials(N(1.8), [2350, 2385, 3120, 4700, 6200], [1.2, 1.2, 0.8, 0.5, 0.3], [1, 0.9, 0.5, 0.3, 0.15], 73) * 0.45, 1.3, 1.3)
    # 쏨: 낮은 징 「둥」 + 바람
    n2 = N(1.6)
    t2 = T(n2)
    m.add(fade(gong(n2, 82, 74, decay=1.2) * 1.0 + noise(n2, 150, 3000, 75) * np.exp(-t2 / 0.1) * 0.6), 1.9, 1.0)
    # 날아감: 휘몰아치는 불 + 속삭이듯 떨리는 소리
    n3 = N(1.8)
    t3 = T(n3)
    ratio, g = flight_path(n3)
    wh = sum(tv_band(noise(n3, 200, 6000, 76 + k), np.full(n3, fm), q=6) for k, fm in enumerate((700, 1150, 2500))) * (1 + 0.5 * np.sin(2 * np.pi * 4.5 * t3))
    body = roar(n3, 79, lo=50, hi=1800, am=0.3, am_hz=7.0) * 0.9 + wh * 0.5 + drone(n3, 130, 80) * 0.25
    m.addst(fade(pitch(body, ratio) * g, 0.02, 0.2), 2.0, 1.0, np.linspace(0, 0.25, n3))
    hit = impact_rune()
    m.add(far(hit, 22, rt=2.4, wet=0.5, seed=81), 3.7, 2.4, 0.25)
    for k in range(3):
        nb = N(0.5)
        tb = T(nb)
        p = drone(nb, 73, 82 + k) * env(nb, 0.03, 0.2) * 0.8 + crackle(nb, 700, 85 + k, (2000, 10000), 0.6) * env(nb, 0.01, 0.15) * 0.5
        m.add(far(p, 22, rt=0.9, wet=0.3, seed=88), 4.4 + k * 0.6, 1.3, 0.25)
    m.add(return_sound('rune'), 6.2, 1.0, -0.05)
    m.add(R2.reverb(impact_rune(), rt60=1.8, wet=0.25, seed=89)[:N(2.6)], 8.2, 1.0)
    return m.out()


def impact_rune():
    n = N(2.6)
    t = T(n)
    y = gong(n, 70, 91, decay=1.8) * 1.3 + boom(n, 92, 65, 30, 0.7) * 0.9
    y += tv_band(noise(n, 60, 9000, 93), 200 + 3500 * (t / t[-1]) ** 0.6, q=1.0) * env(n, 0.05, 1.0) * 0.9   # 솟는 불기둥
    y += partials(n, [2350, 2385, 3120, 4700], [1.4, 1.4, 1.0, 0.6], [1, 0.9, 0.5, 0.3], 94) * 0.35            # 문양이 울림
    y += crackle(n, 400, 95, (1000, 9000), 1.0) * np.exp(-t / 0.9) * 0.6
    return y


def write_mp3(st, path):
    import wave
    tmp = path[:-4] + '.wav'
    pcm = (np.clip(st, -1, 1) * 32767).astype('<i2')
    with wave.open(tmp, 'wb') as w:
        w.setnchannels(2)
        w.setsampwidth(2)
        w.setframerate(SR)
        w.writeframes(pcm.tobytes())
    subprocess.run(['ffmpeg', '-y', '-loglevel', 'error', '-i', tmp, '-codec:a', 'libmp3lame', '-b:a', '192k', path], check=True)
    os.remove(tmp)


def main():
    os.makedirs(OUT, exist_ok=True)
    for name, fn in (('ㄱ_불사조', phoenix), ('ㄴ_태양', sun), ('ㄷ_태초', rune)):
        write_mp3(fn(), os.path.join(OUT, 'ff_%s.mp3' % name))
        print('ok', name)


if __name__ == '__main__':
    main()
