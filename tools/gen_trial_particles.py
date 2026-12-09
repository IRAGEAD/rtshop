#!/usr/bin/env python3
"""4.4.2 시련 공간의 하늘 알갱이 그림 (반딧불이 · 불티 = 부드러운 빛 점, 별빛 = 네 갈래 반짝임) 과 particles/*.json.
python3 tools/gen_trial_particles.py → assets/rtshop/textures/particle/glow_dot.png · twinkle.png, assets/rtshop/particles/firefly.json · ember.json · twinkle.json
"""
import json
import math
import os

from PIL import Image

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
TEX = os.path.join(ROOT, 'src/main/resources/assets/rtshop/textures/particle')
PAR = os.path.join(ROOT, 'src/main/resources/assets/rtshop/particles')
N = 16


def dot():
    im = Image.new('RGBA', (N, N), (0, 0, 0, 0))
    c = (N - 1) / 2
    for y in range(N):
        for x in range(N):
            d = math.hypot(x - c, y - c) / (N / 2)
            core = max(0.0, 1 - d / 0.35)
            halo = max(0.0, 1 - d) ** 2.2
            a = min(1.0, core + halo * 0.85)
            im.putpixel((x, y), (255, 255, 255, int(a * 255)))
    return im


def star():
    im = Image.new('RGBA', (N, N), (0, 0, 0, 0))
    c = (N - 1) / 2
    for y in range(N):
        for x in range(N):
            dx, dy = abs(x - c), abs(y - c)
            d = math.hypot(dx, dy) / (N / 2)
            # 네 갈래 (가로 · 세로로 가늘게 뻗은 빛) + 가운데 빛
            arm = max(max(0.0, 1 - dx / 0.9) * max(0.0, 1 - dy / (N / 2)), max(0.0, 1 - dy / 0.9) * max(0.0, 1 - dx / (N / 2)))
            core = max(0.0, 1 - d / 0.3)
            halo = max(0.0, 1 - d / 0.6) ** 2 * 0.5
            a = min(1.0, arm * 1.1 + core + halo)
            im.putpixel((x, y), (255, 255, 255, int(a * 255)))
    return im


def main():
    os.makedirs(TEX, exist_ok=True)
    os.makedirs(PAR, exist_ok=True)
    dot().save(os.path.join(TEX, 'glow_dot.png'))
    star().save(os.path.join(TEX, 'twinkle.png'))
    for name, tex in (('firefly', 'glow_dot'), ('ember', 'glow_dot'), ('twinkle', 'twinkle')):
        with open(os.path.join(PAR, name + '.json'), 'w') as f:
            json.dump({'textures': ['rtshop:' + tex]}, f, indent=2)
            f.write('\n')
    print('ok')


if __name__ == '__main__':
    main()
