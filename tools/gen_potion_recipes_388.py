#!/usr/bin/env python3
"""3.88 (사용자 11-29 12:27 · 12:30, N-13 ~ N-16): 요리사의 물약 여덟 가지의 조리법.

python3 tools/gen_potion_recipes_388.py
- data/rtshop/recipes/cook_potion_<이름>_stockpot.json: Kaleidoscope Cookery 의 육수 냄비 (물 + 재료 → 유리병으로 뜸). 그 모드가 있을 때만.
- data/rtshop/recipes/cook_potion_<이름>.json: 그 모드가 없을 때만 쓰는 조합대 조리법 (요리사만, rtshop:job_shapeless).
재료비를 올려 값을 수 배로 (식품 상인 매입가 = 재료비 + 육수 냄비 수고비 60 G, × 1.05).
"""
import json, os

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OUT = os.path.join(ROOT, 'src/main/resources/data/rtshop/recipes')
KC = {"type": "forge:mod_loaded", "modid": "kaleidoscope_cookery"}
NO_KC = {"type": "forge:not", "value": KC}

# 이름: (끓이는 시간 초, 거품 색 (끓는 중, 다 됨), 재료 [(아이템, 개수)])
POTIONS = {
    "health": (30, (0xF06A78, 0xD8364A), [("minecraft:glistering_melon_slice", 1), ("minecraft:apple", 1), ("minecraft:sweet_berries", 2), ("minecraft:honey_bottle", 1)]),
    "health_lasting": (60, (0xF06A78, 0xB01E36), [("minecraft:glistering_melon_slice", 3), ("minecraft:golden_carrot", 2), ("minecraft:rabbit_foot", 1), ("minecraft:honey_bottle", 1)]),
    "mana": (30, (0x7DA4F5, 0x3A6ADE), [("minecraft:lapis_lazuli", 3), ("minecraft:gold_ingot", 1), ("minecraft:glowstone_dust", 2), ("minecraft:nether_wart", 1)]),
    "mana_lasting": (60, (0x7DA4F5, 0x1E3A9C), [("minecraft:diamond", 1), ("minecraft:lapis_lazuli", 4), ("minecraft:glowstone_dust", 2), ("minecraft:nether_wart", 1)]),
    "might": (30, (0xF5B062, 0xEC8828), [("minecraft:blaze_rod", 2), ("minecraft:cooked_beef", 2), ("minecraft:cocoa_beans", 2), ("minecraft:nether_wart", 2)]),
    "might_lasting": (60, (0xF5B062, 0xB05214), [("minecraft:blaze_rod", 4), ("minecraft:gold_ingot", 1), ("minecraft:rabbit_foot", 1), ("minecraft:cooked_beef", 2)]),
    "swift": (30, (0x8EEAD2, 0x3FC8A8), [("minecraft:rabbit_foot", 1), ("minecraft:sugar", 2), ("minecraft:feather", 2), ("minecraft:glowstone_dust", 2), ("minecraft:honey_bottle", 1)]),
    "swift_lasting": (60, (0x8EEAD2, 0x1E8C74), [("minecraft:rabbit_foot", 3), ("minecraft:gold_ingot", 1), ("minecraft:sugar", 2), ("minecraft:feather", 2)]),
}


def flat(ings):
    out = []
    for item, n in ings:
        out += [{"item": item}] * n
    return out


for name, (sec, (cooking, finished), ings) in POTIONS.items():
    result = {"item": "rtshop:cook_potion_" + name}
    pot = {
        "type": "kaleidoscope_cookery:stockpot",
        "conditions": [KC],
        "carrier": {"item": "minecraft:glass_bottle"},
        "cooking_bubble_color": cooking,
        "cooking_texture": "kaleidoscope_cookery:stockpot/default_cooking",
        "finished_bubble_color": finished,
        "finished_texture": "kaleidoscope_cookery:stockpot/default_finished",
        "ingredients": flat(ings),
        "result": result,
        "soup_base": "minecraft:water",
        "time": sec * 20,
    }
    table = {
        "type": "rtshop:job_shapeless",
        "conditions": [NO_KC],
        "job": "cook",
        "category": "misc",
        "ingredients": [{"item": "minecraft:glass_bottle"}] + flat(ings),
        "result": result,
    }
    assert len(table["ingredients"]) <= 9, name
    for fn, data in ((f"cook_potion_{name}_stockpot.json", pot), (f"cook_potion_{name}.json", table)):
        with open(os.path.join(OUT, fn), "w", encoding="utf-8") as f:
            json.dump(data, f, ensure_ascii=False, indent=2)
            f.write("\n")
print("ok", len(POTIONS) * 2, "files")
