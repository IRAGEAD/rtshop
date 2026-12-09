#!/usr/bin/env python3
"""12-09 18:4x 「새로 추천, 이상하지 않고 웅장하고 멋있는 느낌이 들도록」 — 최초의 불꽃 (태양) 소리 견본 둘째 판.

python3 tools/gen_first_flame_sound_mock2.py  →  docs/design/ff/sound/ff2_ㄱ_불기둥.mp3 · ff2_ㄴ_웅장한울림.mp3 · ff2_ㄷ_태양폭발.mp3

첫 판의 낯선 소리 (새 울음 · 목으로 부르는 소리 · 어긋난 종 화음) 는 모두 빼고, 실제로 들어 본 듯한 소리만:
  큰 불길이 일어나는 소리 · 깊은 폭음과 길게 구르는 우르릉 · 영화 예고편의 낮은 금관 「브라암」 · 팀파니 · 심벌 · 공기를 가르는 소리.
차례는 첫 판과 같음 (쏜 사람이 듣는 대로, 약 11초):
  0.0 당기기 → 1.3 다 당김 → 1.9 쏨 → 날아감 (멀어지며 낮아짐) → 3.7 맞힘 (25칸쯤 앞, 파문) → 낙인 (세 번) → 6.2 돌아옴 → 8.2 맞을 때의 소리를 가까이서.
"""
import os
import sys

import numpy as np

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import gen_first_flame_sound_mock as M  # noqa: E402
import gen_rocket_sound_mock2 as R2  # noqa: E402
from gen_rocket_sound_mock import SR  # noqa: E402

N, T, noise, env, fade, tv_band, pitch, crackle, Mix, far, flight_path, return_path, mixlen = (
    M.N, M.T, M.noise, M.env, M.fade, M.tv_band, M.pitch, M.crackle, M.Mix, M.far, M.flight_path, M.return_path, M.mixlen)
OUT = M.OUT


def rng(seed):
    return np.random.default_rng(seed)


def tv_lowpass(x, cut, nfft=2048, hop=512, k=3):
    """시간에 따라 열리는 낮은 소리 거르기 (금관이 「브라—」 하고 밝아지는 것)."""
    n = len(x)
    win = np.hanning(nfft)
    pad = np.concatenate([np.zeros(nfft), x, np.zeros(nfft)])
    out = np.zeros_like(pad)
    nm = np.zeros_like(pad)
    f = np.fft.rfftfreq(nfft, 1 / SR)
    for s in range(0, len(pad) - nfft, hop):
        c = cut[min(n - 1, max(0, s + nfft // 2 - nfft))]
        g = 1 / np.sqrt(1 + (f / max(c, 20)) ** (2 * k))
        seg = np.fft.irfft(np.fft.rfft(pad[s:s + nfft] * win) * g, nfft)
        out[s:s + nfft] += seg * win
        nm[s:s + nfft] += win ** 2
    return (out / np.maximum(nm, 1e-6))[nfft:nfft + n]


def saw(n, f, seed, det=0.0, top=7000):
    """배음을 더해 만든 톱니 소리 (끝이 거칠지 않게 높은 배음은 뺌)."""
    t = T(n)
    ph0 = rng(seed).uniform(0, 6.28)
    y = np.zeros(n)
    for h in range(1, 80):
        if f * h > top:
            break
        y += np.sin(2 * np.pi * f * (1 + det) * h * t + ph0 * h) / h
    return y


def brass(n, notes, seed, att=0.12, cut0=300, cut1=2600, cut_t=0.35, rel=0.6, sus=0.85):
    """영화 예고편의 낮은 금관 (「브라암」): 겹친 톱니 소리가 어둡게 시작해 밝게 열림."""
    t = T(n)
    y = np.zeros(n)
    for i, f in enumerate(notes):
        for d in (-0.004, 0.0, 0.0045):
            y += saw(n, f, seed + i * 7 + int(d * 1e4), det=d)
    cut = cut0 + (cut1 - cut0) * (1 - np.exp(-t / cut_t))
    y = tv_lowpass(y, cut)
    e = np.minimum(1, t / att) * np.where(t < t[-1] - rel, sus + (1 - sus) * np.exp(-t / 0.4), sus * np.maximum(0, (t[-1] - t) / rel))
    return R2.sat(y * e / len(notes) * 0.6, 1.8)


def timpani(n, f0, seed):
    t = T(n)
    f = f0 * (1 + 0.06 * np.exp(-t / 0.05))
    ph = 2 * np.pi * np.cumsum(f) / SR
    y = np.sin(ph) * np.exp(-t / 1.1) + 0.5 * np.sin(1.5 * ph + 0.7) * np.exp(-t / 0.6) + 0.3 * np.sin(1.98 * ph + 1.3) * np.exp(-t / 0.4)
    y += noise(n, 60, 2500, seed) * np.exp(-t / 0.03) * 0.8
    return y


def cymbal(n, seed, swell=False, dec=1.8):
    t = T(n)
    x = noise(n, 3500, 16000, seed) + 0.5 * noise(n, 1800, 6000, seed + 1)
    for k, (fc, q) in enumerate(((4200, 8), (6100, 9), (7900, 10), (9800, 9))):
        x += 0.4 * tv_band(noise(n, 200, 16000, seed + 3 + k), np.full(n, fc), q=q)
    if swell:
        e = (t / t[-1]) ** 2.4
    else:
        e = np.minimum(1, t / 0.004) * np.exp(-t / dec)
    return x * e


def fire(n, seed, lo=50, hi=3200, gust=0.35, gust_hz=2.5):
    """큰 불길: 낮게 으르렁 + 쉬익 + 타닥 (천천히 일렁임)."""
    t = T(n)
    r = rng(seed)
    slow = np.convolve(r.normal(size=n // 400 + 8), np.ones(6) / 6, 'same')
    slow = np.interp(np.arange(n), np.linspace(0, n, len(slow)), slow)
    slow = slow / (np.max(np.abs(slow)) + 1e-9)
    body = noise(n, lo, hi, seed) * 1.2 + 0.7 * noise(n, 25, 160, seed + 1) + 0.35 * noise(n, 2500, 9000, seed + 2)
    body *= 1 + gust * slow + 0.15 * np.sin(2 * np.pi * gust_hz * t)
    return body + 0.45 * crackle(n, 220, seed + 3, (900, 9000), 1.2)


def whoosh(n, seed, f0, f1, q=1.3, curve=1.0):
    t = T(n)
    u = t / max(t[-1], 1e-9)
    c = f0 * (f1 / f0) ** (u ** curve)
    return tv_band(noise(n, 60, 14000, seed), c, q=q) * np.sin(np.pi * u) ** 1.2


def explosion(n, seed, size=1.0):
    """큰 폭음: 날카로운 터짐 + 깊게 꺼지는 저음 + 불덩이 + 길게 구르는 우르릉 + 부스러기."""
    t = T(n)
    crack = noise(n, 400, 12000, seed) * np.exp(-t / 0.012) * 1.6
    f = 26 + 64 * np.exp(-t / (0.14 * size))
    sub = np.sin(2 * np.pi * np.cumsum(f) / SR) * np.exp(-t / (0.9 * size)) * 1.6
    ball = noise(n, 60, 4000, seed + 1) * env(n, 0.008, 0.35 * size) * 1.2
    roll = noise(n, 20, 260, seed + 2) * env(n, 0.05, 1.6 * size) * 0.9 * (1 + 0.3 * np.sin(2 * np.pi * 1.7 * t))
    debris = crackle(n, 120, seed + 3, (700, 7000), 2.0) * np.exp(-t / 0.9) * 0.5
    return R2.sat(crack + sub + ball + roll + debris, 1.7)


# ------------------------------------------------------------------ 공통 차례

def sequence(parts, seed):
    """parts: draw · full · shot · flight · impact · brand · back (각 함수) — 같은 차례로 섞는다."""
    m = Mix()
    m.add(fade(parts['draw'](N(1.3)), 0.08, 0.03), 0.0, 1.0)
    m.add(parts['full'](N(1.6)), 1.3, 0.9)
    m.add(parts['shot'](N(1.4)), 1.9, 1.0)
    n3 = N(1.8)
    ratio, g = flight_path(n3)
    body = pitch(parts['flight'](n3), ratio) * g
    m.addst(fade(body, 0.03, 0.25), 2.0, 1.1, np.linspace(0, 0.25, n3))
    hit = parts['impact']()
    m.add(far(hit, 22, rt=2.2, wet=0.5, seed=seed), 3.7, 2.0, 0.25)
    for k in range(3):
        m.add(far(parts['brand'](N(0.55), k), 22, rt=0.9, wet=0.3, seed=seed + 1), 4.45 + k * 0.6, 1.1, 0.25)
    m.add(parts['back'](), 6.2, 1.7, -0.05)
    m.add(R2.reverb(parts['impact'](), rt60=1.6, wet=0.22, seed=seed + 2)[:N(2.7)], 8.2, 1.0)
    return m.out()


def back_common(n, seed, tail):
    t = T(n)
    ratio, g = return_path(n, n / SR)
    w = whoosh(n, seed, 300, 5000, q=1.1, curve=1.6) * (0.2 + 0.8 * (t / t[-1]) ** 2) * 1.6 + fire(n, seed + 1, 300, 6000, 0.2) * 0.25 * (t / t[-1]) ** 2
    w = pitch(w, ratio) * g * 2.4
    out = np.zeros(N(2.2))
    out[:n] += fade(w, 0.05, 0.02)
    out[n - N(0.02):n - N(0.02) + len(tail)] += tail[:N(2.2) - n + N(0.02)]
    return out


# ------------------------------------------------------------------ ㄱ 불기둥: 거의 불길만 (가장 자연스러움)

def v_fire():
    def draw(n):
        t = T(n)
        u = t / t[-1]
        return fire(n, 101, 80, 2200 + 3000 * 0, 0.3) * (0.15 + 0.85 * u ** 1.6) * 0.9 + whoosh(n, 102, 200, 1800, q=1.0, curve=1.5) * u * 0.7

    def full(n):
        t = T(n)
        return fire(n, 103, 100, 5000, 0.2) * env(n, 0.03, 0.35) * 0.8 + noise(n, 30, 140, 104) * env(n, 0.02, 0.3) * 0.6

    def shot(n):
        t = T(n)
        return R2.sat(noise(n, 50, 7000, 105) * env(n, 0.006, 0.22) * 1.5 + np.sin(2 * np.pi * (55 + 40 * np.exp(-t / 0.05)) * t) * env(n, 0.004, 0.25) * 1.3
                      + whoosh(n, 106, 1500, 300, q=0.9) * 0.6, 1.5)

    def flight(n):
        return fire(n, 107, 40, 2600, 0.45, 3.5) * 1.1

    def impact():
        n = N(2.7)
        t = T(n)
        y = explosion(n, 108, 1.1) * 1.1
        y += fire(n, 109, 60, 3500, 0.5) * env(n, 0.05, 0.9) * 0.9          # 솟는 불길
        y += whoosh(n, 110, 250, 4000, q=0.8, curve=0.6) * np.exp(-t / 0.6) * 0.7   # 퍼지는 충격파
        return y

    def brand(n, k):
        t = T(n)
        return fire(n, 111 + k, 600, 9000, 0.3) * env(n, 0.02, 0.18) * 0.8 + crackle(n, 700, 114 + k, (2500, 11000), 0.5) * env(n, 0.005, 0.15) * 0.6

    def back():
        n = N(1.0)
        t = T(N(1.2))
        tail = fire(N(1.2), 117, 200, 5000, 0.2) * env(N(1.2), 0.01, 0.25) * 0.7 + np.sin(2 * np.pi * 90 * t) * env(N(1.2), 0.005, 0.2) * 0.5
        return back_common(n, 118, tail)

    return sequence(dict(draw=draw, full=full, shot=shot, flight=flight, impact=impact, brand=brand, back=back), 120)


# ------------------------------------------------------------------ ㄴ 웅장한 울림: 불길 + 영화 같은 금관 · 팀파니 · 심벌

C2, G2, C3, E3, G3 = 65.41, 98.0, 130.81, 164.81, 196.0


def v_epic():
    def draw(n):
        t = T(n)
        u = t / t[-1]
        b = brass(n, [C2, G2], 201, att=0.9, cut0=180, cut1=900, cut_t=0.9, rel=0.05, sus=1.0) * (0.3 + 0.7 * u)
        return b * 0.9 + whoosh(n, 202, 300, 3500, q=1.1, curve=1.8) * u * 0.5 + cymbal(n, 203, swell=True) * 0.35

    def full(n):
        return brass(n, [C3, G3], 204, att=0.02, cut0=600, cut1=2400, cut_t=0.08, rel=0.6, sus=0.3) * 0.5 + cymbal(n, 205, dec=0.5) * 0.15

    def shot(n):
        t = T(n)
        return timpani(n, C2 * 1.0, 206) * 1.2 + whoosh(n, 207, 1600, 250, q=0.9) * 0.8 + noise(n, 40, 5000, 208) * env(n, 0.005, 0.12) * 0.7

    def flight(n):
        return fire(n, 209, 40, 2400, 0.4, 3.0) * 0.9 + brass(n, [C2, G2], 210, att=0.05, cut0=500, cut1=900, rel=0.3, sus=1.0) * 0.45

    def impact():
        n = N(2.7)
        t = T(n)
        y = explosion(n, 211, 1.0)
        y += brass(n, [C2, G2, C3, E3], 212, att=0.015, cut0=500, cut1=3200, cut_t=0.12, rel=1.2, sus=0.55) * 1.3   # 브라암
        y += timpani(n, C2, 213) * 0.9
        y += cymbal(n, 214, dec=1.8) * 0.45
        return y

    def brand(n, k):
        t = T(n)
        return brass(n, [C2], 215 + k, att=0.02, cut0=300, cut1=900, rel=0.3, sus=0.4) * 0.7 + fire(n, 218 + k, 800, 9000, 0.3) * env(n, 0.01, 0.15) * 0.5

    def back():
        n = N(1.0)
        tail = cymbal(N(1.4), 221, dec=0.7) * 0.25 + brass(N(1.4), [C3, G3], 222, att=0.01, cut0=900, cut1=2400, rel=0.9, sus=0.25) * 0.35
        return back_common(n, 223, tail) + np.concatenate([cymbal(N(1.0), 224, swell=True) * 0.6, np.zeros(N(1.2))])

    return sequence(dict(draw=draw, full=full, shot=shot, flight=flight, impact=impact, brand=brand, back=back), 230)


# ------------------------------------------------------------------ ㄷ 태양 폭발: 깊은 우르릉 · 끓는 불 · 아주 큰 폭음 (가장 무거움)

def v_flare():
    def draw(n):
        t = T(n)
        u = t / t[-1]
        rumble = noise(n, 18, 120, 301) * (0.2 + 0.8 * u ** 1.3) * 1.3
        boil = tv_band(noise(n, 100, 9000, 302), 250 + 2500 * u ** 1.4, q=2.2) * u * 0.8
        return rumble + boil + fire(n, 303, 200, 6000, 0.3) * u ** 2 * 0.4

    def full(n):
        t = T(n)
        return R2.sat(np.sin(2 * np.pi * (48 + 30 * np.exp(-t / 0.06)) * t) * env(n, 0.005, 0.35) * 1.2 + whoosh(n, 304, 300, 2400, q=1.0) * 0.6, 1.4)

    def shot(n):
        t = T(n)
        return R2.sat(noise(n, 300, 12000, 305) * np.exp(-t / 0.01) * 1.4 + np.sin(2 * np.pi * (30 + 60 * np.exp(-t / 0.08)) * t) * env(n, 0.003, 0.45) * 1.6
                      + whoosh(n, 306, 2200, 200, q=0.8) * 0.7, 1.6)

    def flight(n):
        t = T(n)
        return fire(n, 307, 30, 3000, 0.5, 4.0) + noise(n, 20, 90, 308) * 0.6 + tv_band(noise(n, 200, 8000, 309), np.full(n, 1400.0), q=1.6) * 0.25

    def impact():
        n = N(2.7)
        t = T(n)
        y = explosion(n, 310, 1.4) * 1.25
        y += noise(n, 15, 90, 311) * env(n, 0.1, 1.8) * 1.0                                     # 땅울림
        y += whoosh(n, 312, 180, 6000, q=0.7, curve=0.5) * np.exp(-t / 0.7) * 0.8                 # 충격파 고리
        y += fire(n, 313, 80, 5000, 0.6) * env(n, 0.04, 1.1) * 0.6
        return y

    def brand(n, k):
        t = T(n)
        return tv_band(noise(n, 200, 10000, 314 + k), np.full(n, 3200.0), q=1.2) * env(n, 0.01, 0.2) * 0.9 + noise(n, 30, 120, 317 + k) * env(n, 0.01, 0.2) * 0.5

    def back():
        n = N(1.0)
        t = T(N(1.2))
        tail = np.sin(2 * np.pi * (60 + 40 * np.exp(-t / 0.04)) * t) * env(N(1.2), 0.004, 0.3) * 0.7 + fire(N(1.2), 320, 300, 7000, 0.2) * env(N(1.2), 0.01, 0.2) * 0.5
        return back_common(n, 321, tail)

    return sequence(dict(draw=draw, full=full, shot=shot, flight=flight, impact=impact, brand=brand, back=back), 330)


def main():
    os.makedirs(OUT, exist_ok=True)
    for name, fn in (('ㄱ_불기둥', v_fire), ('ㄴ_웅장한울림', v_epic), ('ㄷ_태양폭발', v_flare)):
        M.write_mp3(fn(), os.path.join(OUT, 'ff2_%s.mp3' % name))
        print('ok', name)


if __name__ == '__main__':
    main()
