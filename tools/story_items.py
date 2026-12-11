# 이야기 물건의 16x16 픽셀 그림을 그린다: python3 tools/story_items.py
import os
from PIL import Image, ImageDraw

OUT = os.path.join(os.path.dirname(__file__), '..', 'src', 'main', 'resources', 'assets', 'rtshop', 'textures', 'item')
MODELS = os.path.join(os.path.dirname(__file__), '..', 'src', 'main', 'resources', 'assets', 'rtshop', 'models', 'item')

O = (40, 24, 12, 255)  # 외곽선


def img():
    return Image.new('RGBA', (16, 16), (0, 0, 0, 0))


def save(name, im):
    im.save(os.path.join(OUT, name + '.png'))
    with open(os.path.join(MODELS, name + '.json'), 'w') as f:
        f.write('{\n  "parent": "minecraft:item/generated",\n  "textures": {\n    "layer0": "rtshop:item/%s"\n  }\n}\n' % name)


def journal():
    im = img(); d = ImageDraw.Draw(im)
    d.rectangle([3, 2, 12, 13], fill=(96, 52, 28, 255), outline=O)
    d.rectangle([4, 3, 4, 12], fill=(70, 36, 18, 255))
    d.rectangle([6, 4, 11, 4], fill=(214, 170, 90, 255))
    d.rectangle([6, 6, 10, 6], fill=(200, 160, 84, 255))
    d.rectangle([12, 2, 13, 13], fill=(236, 222, 190, 255))
    d.line([(9, 9), (9, 13)], fill=(170, 30, 30, 255))  # 책갈피
    return im


def coin():
    im = img(); d = ImageDraw.Draw(im)
    d.ellipse([3, 3, 12, 12], fill=(150, 150, 156, 255), outline=(60, 60, 66, 255))
    d.ellipse([5, 5, 10, 10], outline=(110, 110, 118, 255))
    d.point([(6, 6), (7, 5)], fill=(220, 220, 228, 255))
    d.line([(7, 7), (8, 8)], fill=(80, 80, 88, 255))
    return im


def old_map():
    im = img(); d = ImageDraw.Draw(im)
    d.polygon([(2, 3), (13, 2), (14, 12), (3, 13)], fill=(222, 200, 150, 255), outline=O)
    d.line([(4, 10), (7, 7), (9, 9), (12, 5)], fill=(150, 40, 30, 255))
    for p in [(5, 5), (11, 10), (8, 4)]:
        d.point(p, fill=(60, 90, 50, 255))
    d.point((12, 5), fill=(200, 30, 20, 255)); d.point((12, 4), fill=(200, 30, 20, 255))
    return im


def tag():
    im = img(); d = ImageDraw.Draw(im)
    d.rectangle([4, 5, 11, 11], fill=(150, 150, 140, 255), outline=(50, 50, 46, 255))
    d.line([(7, 2), (6, 5)], fill=(90, 90, 84, 255)); d.line([(8, 2), (9, 5)], fill=(90, 90, 84, 255))
    d.line([(6, 7), (9, 7)], fill=(70, 70, 64, 255)); d.line([(6, 9), (8, 9)], fill=(70, 70, 64, 255))
    d.point((5, 6), fill=(200, 200, 190, 255))
    return im


def mask():
    im = img(); d = ImageDraw.Draw(im)
    d.ellipse([2, 2, 13, 14], fill=(210, 150, 60, 255), outline=O)
    d.rectangle([4, 6, 6, 7], fill=(30, 20, 10, 255)); d.rectangle([9, 6, 11, 7], fill=(30, 20, 10, 255))
    d.line([(5, 11), (10, 11)], fill=(150, 60, 30, 255))
    d.line([(8, 2), (6, 8), (9, 14)], fill=(60, 30, 10, 255))  # 금
    for x in range(3, 13, 3):
        d.point((x, 3), fill=(250, 220, 120, 255))
    return im


def name_tag():
    im = img(); d = ImageDraw.Draw(im)
    d.rectangle([3, 4, 12, 11], fill=(170, 210, 230, 255), outline=(40, 70, 90, 255))
    d.line([(5, 6), (10, 6)], fill=(60, 90, 110, 255)); d.line([(5, 8), (9, 8)], fill=(60, 90, 110, 255))
    d.point((12, 3), fill=(220, 240, 255, 255)); d.point((3, 12), fill=(220, 240, 255, 255))
    return im


def frozen_log():
    im = journal()
    d = ImageDraw.Draw(im)
    for p in [(3, 2), (4, 2), (12, 13), (13, 12), (3, 13), (13, 2)]:
        d.point(p, fill=(200, 235, 255, 255))
    d.line([(3, 7), (5, 7)], fill=(180, 225, 250, 255))
    return im


def compass():
    im = img(); d = ImageDraw.Draw(im)
    d.ellipse([2, 2, 13, 13], fill=(120, 80, 40, 255), outline=O)
    d.ellipse([4, 4, 11, 11], fill=(236, 222, 190, 255))
    d.polygon([(7, 4), (9, 8), (7, 8)], fill=(200, 30, 30, 255))
    d.polygon([(7, 8), (9, 8), (8, 11)], fill=(80, 80, 90, 255))
    d.point((8, 2), fill=(230, 190, 90, 255))
    return im


def ash():
    im = img(); d = ImageDraw.Draw(im)
    d.ellipse([3, 8, 12, 13], fill=(110, 110, 112, 255), outline=(50, 50, 52, 255))
    for p in [(6, 6), (8, 4), (10, 6), (7, 3), (9, 2)]:
        d.point(p, fill=(150, 150, 155, 200))
    d.point((7, 10), fill=(220, 90, 30, 255))
    return im


def memory():
    im = img(); d = ImageDraw.Draw(im)
    d.polygon([(8, 1), (13, 7), (8, 14), (3, 7)], fill=(120, 110, 140, 255), outline=(40, 30, 60, 255))
    d.polygon([(8, 3), (11, 7), (8, 11), (5, 7)], fill=(190, 180, 220, 255))
    d.point((7, 5), fill=(255, 255, 255, 255))
    return im


def last_page():
    im = img(); d = ImageDraw.Draw(im)
    d.polygon([(3, 2), (12, 2), (13, 13), (4, 14)], fill=(248, 238, 210, 255), outline=(150, 110, 40, 255))
    d.line([(5, 5), (10, 5)], fill=(210, 160, 60, 255))
    d.line([(5, 7), (11, 7)], fill=(170, 140, 100, 255))
    d.line([(5, 9), (9, 9)], fill=(170, 140, 100, 255))
    d.point((10, 11), fill=(255, 120, 40, 255)); d.point((11, 11), fill=(255, 200, 80, 255))
    return im


def weapon_manual():
    im = img(); d = ImageDraw.Draw(im)
    # 가죽 표지의 얇은 책 + 표지에 칼 한 자루
    d.rectangle([3, 2, 12, 13], fill=(96, 58, 34, 255), outline=(44, 24, 12, 255))
    d.line([(3, 2), (3, 13)], fill=(60, 34, 18, 255))
    d.line([(13, 3), (13, 13)], fill=(230, 220, 190, 255))
    d.line([(4, 14), (13, 14)], fill=(200, 188, 156, 255))
    d.line([(10, 4), (6, 10)], fill=(214, 220, 230, 255))
    d.point((10, 4), fill=(255, 255, 255, 255))
    d.line([(5, 9), (7, 11)], fill=(214, 170, 70, 255))
    d.point((5, 11), fill=(150, 100, 40, 255))
    d.point((11, 12), fill=(214, 170, 70, 255))
    return im


def wooden_token():
    """4.5.0: 목에 건 나무 패 — 끈 · 둥근 나무 패 · 낚싯바늘과 물결이 엇갈린 새김."""
    im = img(); d = ImageDraw.Draw(im)
    d.line([(4, 1), (8, 5)], fill=(196, 176, 134, 255)); d.line([(12, 1), (8, 5)], fill=(196, 176, 134, 255))    # 끈
    d.ellipse([3, 4, 13, 14], fill=(160, 112, 66, 255), outline=(70, 44, 22, 255))
    d.ellipse([5, 6, 11, 12], outline=(132, 90, 50, 255))
    d.line([(10, 7), (10, 10)], fill=(66, 40, 20, 255)); d.point([(9, 11), (8, 11), (7, 10)], fill=(66, 40, 20, 255))   # 낚싯바늘
    d.point([(5, 9), (6, 8), (7, 9), (8, 8), (9, 9), (10, 8)], fill=(90, 120, 150, 255))                            # 물결
    d.point((6, 5), fill=(206, 160, 104, 255))
    return im


def matron_letter():
    """4.5.0: 원장의 편지 — 접힌 편지 · 붉은 봉랍 · 묶은 끈."""
    im = img(); d = ImageDraw.Draw(im)
    d.rectangle([2, 4, 13, 12], fill=(236, 226, 200, 255), outline=(120, 100, 70, 255))
    d.line([(2, 4), (7, 8), (13, 4)], fill=(190, 172, 140, 255))
    d.ellipse([6, 7, 9, 10], fill=(170, 40, 40, 255), outline=(110, 20, 20, 255))
    d.line([(2, 10), (13, 10)], fill=(150, 60, 50, 255))
    d.rectangle([3, 2, 12, 3], fill=(220, 210, 184, 255), outline=(140, 120, 90, 255))   # 뒤에 겹친 한 장
    return im


def nameless_list():
    """4.8.0: 이름 없는 명단의 끝 장 — 그을린 가장자리 · 이름 자리마다 탄 구멍 · 맨 끝 줄 여백의 낚싯바늘과 물결."""
    im = img(); d = ImageDraw.Draw(im)
    d.polygon([(2, 2), (13, 1), (14, 12), (11, 14), (3, 14)], fill=(232, 220, 190, 255), outline=(110, 84, 50, 255))   # 찢긴 종이
    d.line([(11, 14), (14, 12)], fill=(60, 40, 24, 255)); d.point([(12, 13), (13, 12), (13, 11)], fill=(90, 60, 34, 255))  # 그을린 귀퉁이
    for y in (4, 7, 10):
        d.line([(4, y), (11, y)], fill=(176, 160, 128, 255))                       # 줄
        d.rectangle([5, y - 1, 8, y], fill=(70, 50, 34, 255))                       # 탄 이름 자리
        d.point((10, y - 1), fill=(120, 100, 80, 255))                              # 여백의 집안 표시
    d.point([(10, 12), (10, 11)], fill=(60, 40, 24, 255)); d.point((9, 12), fill=(60, 40, 24, 255))   # 맨 끝 줄: 낚싯바늘
    d.point([(4, 12), (5, 11), (6, 12), (7, 11)], fill=(90, 120, 150, 255))                         # 물결
    return im


def mothers_letter():
    """4.9.0: 봉한 편지 — 스무 해 묵어 누렇게 바랜 접힌 편지 · 반쯤 떼어 낸 잿빛 봉랍 (기사의 날개 봉인) · 모서리의 낚싯바늘과 물결."""
    im = img(); d = ImageDraw.Draw(im)
    d.rectangle([1, 5, 14, 13], fill=(214, 196, 150, 255), outline=(112, 90, 56, 255))      # 바랜 종이
    d.line([(1, 5), (7, 9), (14, 5)], fill=(176, 154, 110, 255))                              # 접힌 금
    d.line([(2, 12), (13, 12)], fill=(196, 176, 130, 255))
    d.ellipse([6, 8, 10, 12], fill=(120, 126, 118, 255), outline=(70, 74, 68, 255))           # 잿빛 봉랍
    d.line([(7, 9), (9, 11)], fill=(64, 66, 60, 255))                                         # 떼어 낸 금
    d.point([(8, 9), (9, 9)], fill=(160, 166, 156, 255))                                      # 날개 봉인 자국
    d.point([(3, 7), (3, 8)], fill=(70, 50, 30, 255)); d.point((2, 8), fill=(70, 50, 30, 255))   # 낚싯바늘
    d.point([(11, 7), (12, 6), (13, 7)], fill=(90, 120, 150, 255))                            # 물결
    d.line([(4, 3), (11, 3)], fill=(150, 130, 96, 255)); d.line([(4, 3), (4, 5)], fill=(150, 130, 96, 255))   # 묶었던 끈 자국
    return im


def ambush_chest():
    """4.5.0: 습격 전리품 상자 — 나무 상자 · 잿빛 쇠띠 · 금빛 자물쇠 · 붉은 천 (잿빛 무리의 깃발 조각)."""
    im = img(); d = ImageDraw.Draw(im)
    d.rectangle([1, 6, 14, 14], fill=(120, 78, 40, 255), outline=O)                  # 몸통
    d.rectangle([1, 3, 14, 6], fill=(146, 96, 50, 255), outline=O)                   # 뚜껑
    d.line([(2, 4), (13, 4)], fill=(170, 116, 64, 255))
    d.line([(4, 3), (4, 14)], fill=(96, 98, 104, 255)); d.line([(11, 3), (11, 14)], fill=(96, 98, 104, 255))   # 잿빛 쇠띠
    d.line([(2, 10), (13, 10)], fill=(98, 62, 30, 255))
    d.rectangle([6, 6, 9, 9], fill=(232, 184, 74, 255), outline=(120, 84, 20, 255))  # 자물쇠
    d.point((7, 8), fill=(60, 40, 10, 255))
    d.polygon([(12, 7), (15, 7), (15, 12), (13, 11)], fill=(160, 36, 30, 255))      # 붉은 천 조각
    return im


if __name__ == '__main__':
    for n, f in [('mother_journal', journal), ('grey_coin', coin), ('old_expedition_map', old_map), ('expedition_tag', tag),
                 ('broken_sun_mask', mask), ('crew_name_tag', name_tag), ('frozen_logbook', frozen_log), ('survey_compass', compass),
                 ('grey_ash', ash), ('memory_shard', memory), ('chronicle_last_page', last_page), ('weapon_manual', weapon_manual),
                 ('wooden_token', wooden_token), ('matron_letter', matron_letter), ('ambush_chest', ambush_chest),
                 ('nameless_list', nameless_list), ('mothers_letter', mothers_letter)]:
        save(n, f())
    print('ok')
