/*
 * Decompiled with CFR 0.152.
 */
package net.spell_engine.rpg_series.config;

import java.util.LinkedHashMap;
import java.util.List;
import net.spell_engine.rpg_series.loot.LootConfig;
import net.spell_engine.rpg_series.tags.RPGSeriesItemTags;

public class LootDefaults {
    public static final LootConfig itemLootConfig;
    public static final LootConfig scrollLootConfig;
    public static final LootConfig miscLootConfig;

    private static String armors(int tier) {
        return "#" + RPGSeriesItemTags.LootTiers.id(tier, RPGSeriesItemTags.LootCategory.ARMORS).toString();
    }

    private static String weapons(int tier) {
        return "#" + RPGSeriesItemTags.LootTiers.id(tier, RPGSeriesItemTags.LootCategory.WEAPONS).toString();
    }

    private static String referenceWeapons(int tier) {
        return RPGSeriesItemTags.LootReference.tagString(tier, RPGSeriesItemTags.LootCategory.WEAPONS);
    }

    private static String referenceArmors(int tier) {
        return RPGSeriesItemTags.LootReference.tagString(tier, RPGSeriesItemTags.LootCategory.ARMORS);
    }

    private static String referenceTreasures(int tier) {
        return RPGSeriesItemTags.LootReference.treasuresTagString(tier);
    }

    private static String relics(int tier) {
        return "#" + RPGSeriesItemTags.LootTiers.id(tier, RPGSeriesItemTags.LootCategory.RELICS).toString();
    }

    private static String accessories(int tier) {
        return "#" + RPGSeriesItemTags.LootTiers.id(tier, RPGSeriesItemTags.LootCategory.ACCESSORIES).toString();
    }

    private static LootConfig.Pool addWithArsenalSpellBinding(LootConfig.Pool pool, String lootTag, int max) {
        String arsenal_heal_spells = "#arsenal:heal";
        String arsenal_melee_spells = "#arsenal:melee";
        String arsenal_ranged_spells = "#arsenal:ranged";
        String arsenal_shield_spells = "#arsenal:shield";
        String arsenal_spell_spells = "#arsenal:spell";
        return pool.add(lootTag).filter(RPGSeriesItemTags.Archetype.tagString(RPGSeriesItemTags.RoleArchetype.MELEE_DAMAGE)).bind(arsenal_melee_spells, 0, max).add(lootTag).filter(RPGSeriesItemTags.Archetype.tagString(RPGSeriesItemTags.RoleArchetype.RANGED_DAMAGE)).bind(arsenal_ranged_spells, 0, max).add(lootTag).filter(RPGSeriesItemTags.Archetype.tagString(RPGSeriesItemTags.RoleArchetype.MAGIC_DAMAGE)).bind(arsenal_spell_spells, 0, max).add(lootTag).filter(RPGSeriesItemTags.Archetype.tagString(RPGSeriesItemTags.RoleArchetype.DEFENSE)).bind(arsenal_shield_spells, 0, max).add(lootTag).filter(RPGSeriesItemTags.Archetype.tagString(RPGSeriesItemTags.RoleArchetype.HEALING)).bind(arsenal_heal_spells, 0, max);
    }

    static {
        LootConfig.Fallback fallback;
        String GOLDEN = "#" + RPGSeriesItemTags.LootThemes.id(RPGSeriesItemTags.LootTheme.GOLDEN_WEAPON).toString();
        String AETHER = "#" + RPGSeriesItemTags.LootThemes.id(RPGSeriesItemTags.LootTheme.AETHER).toString();
        String DRAGON = "#" + RPGSeriesItemTags.LootThemes.id(RPGSeriesItemTags.LootTheme.DRAGON).toString();
        String W0 = LootDefaults.weapons(0);
        String W1 = LootDefaults.weapons(1);
        String W2 = LootDefaults.weapons(2);
        String W3 = LootDefaults.weapons(3);
        String W4 = LootDefaults.weapons(4);
        String W5 = LootDefaults.weapons(5);
        String A1 = LootDefaults.armors(1);
        String A2 = LootDefaults.armors(2);
        String A3 = LootDefaults.armors(3);
        String A4 = LootDefaults.armors(4);
        String A5 = LootDefaults.armors(5);
        String X0 = LootDefaults.accessories(0);
        String X1 = LootDefaults.accessories(1);
        String X2 = LootDefaults.accessories(2);
        String X3 = LootDefaults.accessories(3);
        String X4 = LootDefaults.accessories(4);
        String R1 = LootDefaults.relics(1);
        String R2 = LootDefaults.relics(2);
        String R3 = LootDefaults.relics(3);
        String R4 = LootDefaults.relics(4);
        itemLootConfig = new LootConfig();
        LootDefaults.itemLootConfig.behavior = new LootConfig.Behavior();
        LinkedHashMap<String, LootConfig.Pool> items = LootDefaults.itemLootConfig.injectors;
        LinkedHashMap<String, LootConfig.Pool> items_regex = LootDefaults.itemLootConfig.regex_injectors;
        scrollLootConfig = new LootConfig();
        miscLootConfig = new LootConfig();
        LootDefaults.miscLootConfig.fallback = new LootConfig.Fallback();
        LootDefaults.miscLootConfig.fallback.skip_tables_with_rpg_loot = false;
        LinkedHashMap<String, LootConfig.Pool> scrolls = LootDefaults.scrollLootConfig.injectors;
        LinkedHashMap<String, LootConfig.Pool> scrolls_regex = LootDefaults.scrollLootConfig.regex_injectors;
        String GOLDEN_WEAPONS = RPGSeriesItemTags.LootReference.tagString("golden_weapons");
        LootDefaults.itemLootConfig.fallback = fallback = new LootConfig.Fallback();
        fallback.add(new LootConfig.Fallback.Entry(GOLDEN_WEAPONS).with(pool -> pool.add(GOLDEN)));
        fallback.add(new LootConfig.Fallback.Entry(LootDefaults.referenceWeapons(0)).with(pool -> pool.add(W0)));
        fallback.add(new LootConfig.Fallback.Entry(LootDefaults.referenceWeapons(1)).with(pool -> pool.add(W1)));
        fallback.add(new LootConfig.Fallback.Entry(LootDefaults.referenceWeapons(2)).with(pool -> pool.add(W2)));
        fallback.add(new LootConfig.Fallback.Entry(LootDefaults.referenceWeapons(3)).with(pool -> pool.add(W3)));
        fallback.add(new LootConfig.Fallback.Entry(LootDefaults.referenceArmors(0)).with(pool -> pool.add(A1)));
        fallback.add(new LootConfig.Fallback.Entry(LootDefaults.referenceArmors(1)).with(pool -> pool.add(A1)));
        fallback.add(new LootConfig.Fallback.Entry(LootDefaults.referenceArmors(2)).with(pool -> pool.add(A2)));
        fallback.add(new LootConfig.Fallback.Entry(LootDefaults.referenceArmors(3)).with(pool -> pool.add(A3)));
        fallback.add(new LootConfig.Fallback.Entry(LootDefaults.referenceTreasures(1)).rolls(0.5).with(pool -> pool.add(X1)));
        fallback.add(new LootConfig.Fallback.Entry(LootDefaults.referenceTreasures(2)).rolls(0.5).with(pool -> pool.add(X2)));
        fallback.add(new LootConfig.Fallback.Entry(LootDefaults.referenceTreasures(3)).rolls(0.5).with(pool -> pool.add(X3)));
        for (int tier = 0; tier <= 3; ++tier) {
            String accessory = LootDefaults.accessories(tier);
            fallback.add(new LootConfig.Fallback.Entry(LootDefaults.referenceWeapons(tier)).rolls(0.25).with(pool -> pool.add(accessory)));
            fallback.add(new LootConfig.Fallback.Entry(LootDefaults.referenceArmors(tier)).rolls(0.25).with(pool -> pool.add(accessory)));
        }
        fallback.add(new LootConfig.Fallback.Entry(LootDefaults.referenceTreasures(2)).rolls(0.25).with(pool -> pool.add(R2)));
        fallback.add(new LootConfig.Fallback.Entry(LootDefaults.referenceTreasures(3)).rolls(0.25).with(pool -> pool.add(R3)));
        LootConfig.Fallback scroll_fallback = new LootConfig.Fallback();
        scroll_fallback.max_rolls = 0.35f;
        LootDefaults.scrollLootConfig.fallback = scroll_fallback;
        for (int tier = 1; tier <= 3; ++tier) {
            int min = tier;
            int max = Math.min(tier + 1, 4);
            scroll_fallback.add(new LootConfig.Fallback.Entry(LootDefaults.referenceWeapons(tier)).rolls(0.25).with(pool -> pool.scroll(min, max)));
            scroll_fallback.add(new LootConfig.Fallback.Entry(LootDefaults.referenceArmors(tier)).rolls(0.25).with(pool -> pool.scroll(min, max)));
        }
        String arsenal_heal_spells = "#arsenal:heal";
        String arsenal_melee_spells = "#arsenal:melee";
        String arsenal_ranged_spells = "#arsenal:ranged";
        String arsenal_shield_spells = "#arsenal:shield";
        String arsenal_spell_spells = "#arsenal:spell";
        items.put("minecraft:chests/ruined_portal", new LootConfig.Pool().rolls(2.0).add(GOLDEN).add(GOLDEN).enchant());
        List.of("minecraft:chests/abandoned_mineshaft", "minecraft:chests/igloo_chest", "minecraft:chests/shipwreck_supply", "minecraft:chests/spawn_bonus_chest").forEach(id -> items.put((String)id, new LootConfig.Pool().rolls(0.5).add(W0).add(X0)));
        List.of("minecraft:chests/bastion_bridge", "minecraft:chests/simple_dungeon", "minecraft:chests/stronghold_corridor", "minecraft:chests/stronghold_crossing", "minecraft:chests/buried_treasure").forEach(id -> {
            items.put((String)id, new LootConfig.Pool().rolls(0.5).add(W1).add(X2));
            scrolls.put((String)id, new LootConfig.Pool().rolls(0.2).scroll(2, 3));
        });
        List.of("minecraft:chests/shipwreck_treasure").forEach(id -> items.put((String)id, new LootConfig.Pool().rolls(0.5).add(A1)));
        List.of("minecraft:chests/desert_pyramid", "minecraft:chests/underwater_ruin_small", "minecraft:chests/jungle_temple", "minecraft:chests/pillager_outpost", "minecraft:chests/woodland_mansion").forEach(id -> {
            items.put((String)id, new LootConfig.Pool().rolls(1.0).add(W1, true).weight(4).add(A1, true).weight(4).add(X1, true).weight(4).add(R1));
            scrolls.put((String)id, new LootConfig.Pool().rolls(0.5).scroll(1, 2));
        });
        List.of("minecraft:chests/nether_bridge", "minecraft:chests/underwater_ruin_big").forEach(id -> {
            items.put((String)id, new LootConfig.Pool().rolls(0.75).add(W2).add(X2));
            scrolls.put((String)id, new LootConfig.Pool().rolls(0.2).scroll(2, 3));
        });
        List.of("minecraft:chests/bastion_other").forEach(id -> items.put((String)id, new LootConfig.Pool().rolls(0.4).add(W1, true).add(X3)));
        items.put("minecraft:chests/bastion_treasure", new LootConfig.Pool().rolls(2.0).add(A2).enchant().add(W3).enchant().add(X3).add(R2));
        scrolls.put("minecraft:chests/bastion_treasure", new LootConfig.Pool().rolls(0.5).scroll(3, 4));
        List.of("minecraft:chests/ancient_city").forEach(id -> items.put((String)id, new LootConfig.Pool().rolls(0.8).add(A2, true).add(X2, false)));
        List.of("minecraft:chests/stronghold_library").forEach(id -> {
            items.put((String)id, new LootConfig.Pool().rolls(0.8).add(A2, true).add(X2, false));
            scrolls.put((String)id, new LootConfig.Pool().rolls(0.5).scroll(3, 4));
        });
        List.of("minecraft:chests/end_city_treasure").forEach(id -> items.put((String)id, new LootConfig.Pool().rolls(1.0).bonus_rolls(0.0).add(W4, true).weight(2).add(A4, true).weight(2).add(X4).modify(pool -> LootDefaults.addWithArsenalSpellBinding(pool, W5, 1)).add(A5).weight(2)));
        List.of("minecraft:chests/trial_chambers/corridor", "minecraft:chests/trial_chambers/entrance").forEach(id -> items.put((String)id, new LootConfig.Pool().rolls(0.5).add(W0)));
        List.of("minecraft:chests/trial_chambers/reward_ominous_common", "minecraft:chests/trial_chambers/reward_common").forEach(id -> {
            items.put((String)id, new LootConfig.Pool().rolls(0.5).add(W1).weight(2).add(A1).weight(2).add(R1));
            scrolls.put((String)id, new LootConfig.Pool().rolls(0.25).scroll(2, 3));
        });
        List.of("minecraft:chests/trial_chambers/reward_ominous_rare", "minecraft:chests/trial_chambers/reward_rare").forEach(id -> {
            items.put((String)id, new LootConfig.Pool().rolls(1.0).add(W2, true).weight(2).add(A2, true).weight(2).add(X2).weight(2).add(R2));
            scrolls.put((String)id, new LootConfig.Pool().rolls(0.25).scroll(3, 4));
        });
        List.of("minecraft:chests/trial_chambers/reward_ominous_unique", "minecraft:chests/trial_chambers/reward_unique").forEach(id -> items.put((String)id, new LootConfig.Pool().rolls(1.0).add(W3, true).weight(2).add(X4).weight(2).add(R3)));
        items.put("minecraft:entities/evoker", new LootConfig.Pool().rolls(0.25).add(R1));
        items.put("minecraft:entities/illusioner", new LootConfig.Pool().rolls(0.25).add(R1));
        items.put("minecraft:entities/ender_dragon", new LootConfig.Pool().rolls(4.0).add(W4).enchant().add(W5).add(A5).weight(3).add(R3).filter(DRAGON));
        items.put("minecraft:entities/wither", new LootConfig.Pool().skip_conditions().rolls(2.0).add(W3).enchant().weight(4).add(A3).enchant().weight(4).add(X3).add(R3).add(W5).add(A5));
        items.put("minecraft:entities/warden", new LootConfig.Pool().rolls(2.0).add(W2, true).weight(2).add(A2, true).add(X4).weight(2).add(R2).weight(2).add(W5).add(A5));
        items.put("minecells:entities/conjunctivius", new LootConfig.Pool().rolls(2.0).add(A3).add(A4).add(W5).add(A5));
        items.put("minecells:entities/concierge", new LootConfig.Pool().rolls(2.0).add(W4).add(W5).modify(pool -> LootDefaults.addWithArsenalSpellBinding(pool, W5, 1)).add(A5));
        items.put("minecells:chests/common/general_treasure", new LootConfig.Pool().rolls(1.0).add(A3, true).add(A4, true).add(W3, true).add(W4, true).add(X4).weight(2).add(R3));
        items.put("bosses_of_mass_destruction:entities/lich", new LootConfig.Pool().rolls(2.0).add(W2, true).weight(4).add(A2, true).weight(6).add(X2).weight(2).add(R2).add(W5).add(A5));
        items.put("bosses_of_mass_destruction:entities/void_blossom", new LootConfig.Pool().rolls(2.0).add(W2, true).weight(6).add(A2, true).weight(3).add(X2).weight(2).add(R2).add(W5).add(A5));
        items.put("bosses_of_mass_destruction:chests/gauntlet", new LootConfig.Pool().rolls(2.0).add(W3, true).weight(5).add(A3, true).weight(5).add(W5).add(A5).add(X3).weight(2).add(R3));
        items.put("bosses_of_mass_destruction:chests/obsidilith", new LootConfig.Pool().rolls(2.0).add(W4, true).weight(4).add(A4, true).weight(4).add(X4).weight(2).add(R4).modify(pool -> LootDefaults.addWithArsenalSpellBinding(pool, W5, 1)).add(A5));
        items.put("friendsandfoes:entities/wildfire", new LootConfig.Pool().rolls(2.0).add(A3, true).weight(6).add(X3).weight(2).add(R2).add(W5).add(A5));
        items.put("formidulus:entities/deer_god", new LootConfig.Pool().rolls(2.0).add(W3, true).add(A3, true).add(R3).add(W5).add(A5));
        items.put("rpg-minibosses:entities/archmage_fire", new LootConfig.Pool().rolls(1.0).add(W2).enchant().add(A2).enchant().add(X2).add(R2));
        items.put("rpg-minibosses:entities/juggernaut", new LootConfig.Pool().rolls(1.0).add(W2).enchant().add(A2).enchant().add(X2).add(R2));
        items.put("rpg-minibosses:entities/magus", new LootConfig.Pool().rolls(3.0).add(W2).enchant().add(A2).enchant().add(X2).add(R2));
        items.put("rpg-minibosses:entities/mercenary", new LootConfig.Pool().rolls(1.0).add(W2).enchant().add(A2).enchant().add(X2).add(R2));
        items.put("rpg-minibosses:entities/templar", new LootConfig.Pool().rolls(1.0).add(W2).enchant().add(A2).enchant().add(X2).add(R2));
        items.put("rpg-minibosses:entities/trickster", new LootConfig.Pool().rolls(1.0).add(W2).enchant().add(A2).enchant().add(X2).add(R2));
        items.put("aether:chests/dungeon/silver/silver_dungeon_reward", new LootConfig.Pool().rolls(1.0).add(AETHER).weight(4).add(R2));
        items.put("aether:chests/dungeon/gold/gold_dungeon_reward", new LootConfig.Pool().rolls(2.0).add(AETHER, true).weight(5).add(R3));
        items.put("aether_villages:chests/olympic_citadel/olympic_citadel_treasure", new LootConfig.Pool().rolls(0.5).add(AETHER));
        items.put("eternal_starlight:bosses/boss_common", new LootConfig.Pool().rolls(2.0).add(X4).weight(2).add(R4).modify(pool -> LootDefaults.addWithArsenalSpellBinding(pool, W5, 1)).add(A5));
        items.put("nova_structures:chests/undead_crypts_grave", new LootConfig.Pool().rolls(0.2).add(W1).add(A1).add(X2));
        items.put("nova_structures:chests/ancient_city", new LootConfig.Pool().rolls(0.5).add(A2, true).add(W2, true).add(X2));
        items.put("nova_structures:chests/desert_ruins/desert_ruin_lesser_treasure", new LootConfig.Pool().rolls(0.5).add(A1, true).add(W1, true).add(X2));
        scrolls.put("nova_structures:chests/desert_ruins/desert_ruin_lesser_treasure", new LootConfig.Pool().rolls(0.25).scroll(1, 2));
        items.put("nova_structures:chests/desert_ruins/desert_ruin_main_temple", new LootConfig.Pool().rolls(1.0).add(A1).add(W1));
        items.put("nova_structures:chests/end_castle/greater_loot", new LootConfig.Pool().rolls(1.0).add(W4, true).add(A4, true).add(X3, true));
        items.put("nova_structures:chests/end_castle/lesser_loot", new LootConfig.Pool().rolls(0.5).add(A3, true).add(X4));
        items.put("nova_structures:chests/end_castle/treasure_lighthouse", new LootConfig.Pool().rolls(0.5).add(W4, true).add(A4, true).add(X4));
        items.put("nova_structures:chests/end_castle/vault_brigattine", new LootConfig.Pool().rolls(0.5).add(W4, true).add(A3, true).add(A4, true).add(R3).add(X4));
        items.put("nova_structures:chests/end_castle/vault_galleon", new LootConfig.Pool().rolls(0.5).add(W4, true).add(A3, true).add(A4, true).add(X4).add(R4));
        items.put("nova_structures:chests/end_castle/vault_slope", new LootConfig.Pool().rolls(0.5).add(W4, true).add(A3, true).add(A4, true).add(X4));
        items.put("nova_structures:chests/nether_keep/skeleton_tower_chest", new LootConfig.Pool().rolls(0.5).add(W2, true).add(A2));
        items.put("nova_structures:chests/nether_keep/vault_keep", new LootConfig.Pool().rolls(0.5).add(W3, true).weight(4).add(A2).weight(4).add(R2));
        scrolls.put("nova_structures:chests/nether_keep/vault_keep", new LootConfig.Pool().rolls(0.25).scroll(3, 4));
        items.put("nova_structures:chests/nether_port/nether_port_chest", new LootConfig.Pool().rolls(1.0).add(W2).enchant().add(A2).add(W3).add(A3).add(X2));
        items.put("nova_structures:chests/trident_trial_monument/ttm_boss_vault_trident", new LootConfig.Pool().rolls(0.5).add(A2).enchant().weight(4).add(W2).enchant().weight(4).add(X2).enchant().weight(2).add(R2));
        scrolls.put("nova_structures:chests/trident_trial_monument/ttm_common_vault", new LootConfig.Pool().rolls(0.25).scroll(2, 3));
        items.put("nova_structures:chests/badland_miner_outpost_towers", new LootConfig.Pool().rolls(0.5).add(A1).enchant().add(W1).enchant().add(X1));
        scrolls.put("nova_structures:chests/badland_miner_outpost_towers", new LootConfig.Pool().rolls(0.25).scroll(1, 2));
        items.put("nova_structures:chests/badland_miner_outpost", new LootConfig.Pool().rolls(0.5).add(A1).enchant().add(W1).enchant().add(X1));
        items.put("nova_structures:chests/illager_hideout_lesser_tresure", new LootConfig.Pool().rolls(0.5).add(A1).add(W1).add(X1));
        scrolls.put("nova_structures:chests/illager_hideout_library", new LootConfig.Pool().rolls(0.25).scroll(1, 3));
        items.put("nova_structures:chests/illager_hideout_tresure", new LootConfig.Pool().rolls(1.0).add(A2).weight(2).add(W2).add(X2).add(R1));
        scrolls.put("nova_structures:chests/illager_hideout_tresure", new LootConfig.Pool().rolls(0.5).scroll(1, 2));
        items.put("nova_structures:chests/illager_outpost_weaponry", new LootConfig.Pool().rolls(1.0).add(W1).weight(2).add(X1));
        items.put("nova_structures:chests/pillager_outpost_treasure", new LootConfig.Pool().rolls(1.0).add(A1).add(W1).add(X1));
        items.put("minecraft:chests/stronghold/library", new LootConfig.Pool().rolls(1.0).add(A2, true).add(X2, false));
        scrolls.put("minecraft:chests/stronghold/library", new LootConfig.Pool().rolls(0.25).scroll(3, 4));
        scrolls.put("minecraft:chests/stronghold/library_bookshelf", new LootConfig.Pool().rolls(0.2).scroll(3, 4));
        items.put("minecraft:chests/stronghold/generic", new LootConfig.Pool().rolls(0.5).add(W1).enchant().add(W2).add(A2).add(X1));
        items.put("minecraft:chests/stronghold/sewer", new LootConfig.Pool().rolls(1.0).add(W2).enchant().add(X2).add(R2));
        items.put("nova_structures:chests/lone_citadel/c_vault_boss", new LootConfig.Pool().rolls(1.0).add(W2).weight(2).add(X2).weight(2).add(R2));
        items.put("nova_structures:chests/lone_citadel/c_vault", new LootConfig.Pool().rolls(1.0).add(A2).weight(2).add(X2));
        scrolls.put("nova_structures:chests/lone_citadel/c_vault", new LootConfig.Pool().rolls(0.25).scroll(2, 4));
        items.put("nova_structures:chests/lone_citadel/c_library", new LootConfig.Pool().rolls(1.0).add(A2));
        scrolls.put("nova_structures:chests/lone_citadel/c_library", new LootConfig.Pool().rolls(0.25).scroll(3, 4));
        items.put("nova_structures:chests/lone_citadel/c_forge_chest", new LootConfig.Pool().rolls(1.0).add(A2).add(A1));
        items.put("nova_structures:chests/bunker_altar", new LootConfig.Pool().rolls(1.0).add(W1).add(A1));
        scrolls.put("nova_structures:chests/bunker_altar", new LootConfig.Pool().rolls(0.25).scroll(1));
        items.put("nova_structures:chests/conduit_ruin/conduit_ruin_big", new LootConfig.Pool().rolls(0.5).add(W2).add(A2));
        items.put("nova_structures:chests/creeping_crypt/crypt_grave", new LootConfig.Pool().rolls(0.25).add(A1).add(W1));
        items.put("nova_structures:chests/creeping_crypt/crypt_hallway", new LootConfig.Pool().rolls(0.25).add(W1));
        items.put("nova_structures:chests/creeping_crypt/vault_creeping", new LootConfig.Pool().rolls(1.0).add(A1).enchant().weight(2).add(W1).enchant().weight(2).add(X1).add(R1));
        scrolls.put("nova_structures:chests/creeping_crypt/vault_creeping", new LootConfig.Pool().rolls(0.25).scroll(1, 3));
        items.put("nova_structures:chests/toxic_lair/toxic_vault", new LootConfig.Pool().rolls(0.5).add(A2).enchant().add(W2).enchant().add(X2));
        items.put("nova_structures:chests/toxic_lair/toxic_ominous_vault", new LootConfig.Pool().rolls(1.0).add(A2).enchant().add(W2).enchant().add(X2).add(R2));
        scrolls.put("nova_structures:chests/toxic_lair/toxic_ominous_vault", new LootConfig.Pool().rolls(0.5).scroll(2, 4));
        items.put("nova_structures:chests/toxic_lair/toxic_boss_vault", new LootConfig.Pool().rolls(1.0).add(A2, true).weight(3).add(W2, true).weight(3).add(R2));
        List.of("nova_structures:chests/piglin_donjon/vault_piglin_donjon", "nova_structures:chests/hamlet/hamlet_tresure", "nova_structures:chests/piglin_outstation/outstation_treasure", "nova_structures:chests/piglin_outstation/vault_piglin_outstation").forEach(id -> items.put((String)id, new LootConfig.Pool().rolls(1.0).add(A3).enchant().weight(3).add(W3).enchant().weight(3).add(X3).add(R3)));
        List.of("nova_structures:combat_treasure_1", "nova_structures:combat_treasure_2").forEach(id -> items.put((String)id, new LootConfig.Pool().rolls(1.0).add(A1).weight(3).add(W1).weight(3)));
        List.of("nova_structures:combat_treasure_3").forEach(id -> items.put((String)id, new LootConfig.Pool().rolls(1.0).add(A1).enchant().weight(3).add(W1).enchant().weight(3).add(R1)));
        List.of("nova_structures:combat_treasure_4").forEach(id -> items.put((String)id, new LootConfig.Pool().rolls(1.0).add(A2).weight(3).add(W2).weight(3)));
        List.of("nova_structures:combat_treasure_5").forEach(id -> items.put((String)id, new LootConfig.Pool().rolls(1.0).add(A2).enchant().weight(3).add(W2).enchant().weight(3).add(X2).add(R2)));
        List.of("nova_structures:shrine_lesser_treasure").forEach(id -> items.put((String)id, new LootConfig.Pool().rolls(1.0).add(A1).enchant().weight(3).add(W1).enchant().weight(3).add(R1).add(X2)));
        List.of("nova_structures:shrine_lesser_ominous").forEach(id -> items.put((String)id, new LootConfig.Pool().rolls(1.0).add(A2).enchant().weight(3).add(W2).enchant().weight(3).add(X2).add(R2)));
        List.of("nova_structures:vault_shrine_ominous").forEach(id -> items.put((String)id, new LootConfig.Pool().rolls(1.0).add(A3).enchant().weight(4).add(W3).enchant().weight(4).add(A4).enchant().add(W4).enchant().add(X4)));
        scrolls.put("nova_structures:chests/witch_villa/library", new LootConfig.Pool().rolls(0.5).scroll(2, 3));
        items.put("adventuredungeons:chests/coldlair/coldlair_chest_default1", new LootConfig.Pool().rolls(0.5).add(A1).enchant().add(W1).enchant());
        scrolls.put("adventuredungeons:chests/coldlair/coldlair_chest_library_default1", new LootConfig.Pool().rolls(0.25).scroll(2, 3));
        items.put("adventuredungeons:chests/coldlair/coldlair_chest_rare1", new LootConfig.Pool().rolls(0.5).add(A2).enchant().weight(3).add(W2).enchant().weight(3).add(X2).weight(2).add(R2));
        items.put("adventuredungeons:chests/murkydungeon/murky_gravel_rare", new LootConfig.Pool().rolls(0.5).add(A2).weight(4).add(W2).weight(4).add(X2));
        scrolls.put("adventuredungeons:chests/murkydungeon/murky_chest_loot", new LootConfig.Pool().rolls(0.3).scroll(2, 3));
        items.put("adventuredungeons:chests/murkydungeon/murky_chest_tomb", new LootConfig.Pool().rolls(0.5).add(A1).enchant().weight(2).add(W1).enchant().weight(2).add(X2));
        items.put("adventuredungeons:chests/murkydungeon/murky_chest_reward", new LootConfig.Pool().rolls(1.0).add(A2).enchant().weight(2).add(W2).enchant().weight(2).add(R2));
        items.put("adventuredungeons:chests/bygone_chest_default1", new LootConfig.Pool().rolls(0.5).add(A1).enchant().add(W1).enchant());
        items.put("adventuredungeons:chests/bygone_chest_default2", new LootConfig.Pool().rolls(0.5).add(A1).enchant().add(W1).enchant());
        items.put("graveyard:chests/great_crypt_loot", new LootConfig.Pool().rolls(1.0).add(A2, true).add(W2, true).add(X2));
        items.put("graveyard:chests/crypt_loot", new LootConfig.Pool().rolls(0.2).add(W1, true));
        items.put("graveyard:chests/small_loot", new LootConfig.Pool().rolls(1.0).add(W1).add(A1));
        items.put("graveyard:chests/medium_loot", new LootConfig.Pool().rolls(1.0).add(W1, true).add(A1, true));
        scrolls.put("graveyard:chests/medium_loot", new LootConfig.Pool().rolls(0.25).scroll(2, 3));
        items.put("graveyard:chests/large_loot", new LootConfig.Pool().rolls(1.0).add(A2, true).add(W2, true).add(X2));
        items.put("mebahelcreaturesdraugr:chests/draugr_crypt_common", new LootConfig.Pool().rolls(0.25).add(A1).add(W1).add(X1));
        items.put("mebahelcreaturesdraugr:chests/draugr_crypt_rare", new LootConfig.Pool().rolls(0.5).add(A1).add(W1).add(X2));
        items.put("mebahelcreaturesdraugr:chests/draugr_crypt_epic", new LootConfig.Pool().rolls(2.0).add(A2).add(W2).add(X2));
        items.put("mebahelcreaturesdraugr:entities/draugr_overlord", new LootConfig.Pool().rolls(1.0).add(W2).add(R1));
        scrolls.put("mebahelcreaturesdraugr:chests/draugr_crypt_ice_lodge", new LootConfig.Pool().rolls(0.5).scroll(2, 3));
        items.put("illagerinvasion:chests/illager_fort_tower", new LootConfig.Pool().rolls(0.5).add(W1).add(W1, true));
        scrolls.put("illagerinvasion:chests/illager_fort_tower", new LootConfig.Pool().rolls(0.5).scroll(1, 2));
        items.put("illagerinvasion:chests/illusioner_tower_stairs", new LootConfig.Pool().rolls(0.5).add(W1).add(W1, true));
        scrolls.put("illagerinvasion:chests/illusioner_tower_stairs", new LootConfig.Pool().rolls(0.5).scroll(1, 2));
        scrolls.put("illagerinvasion:chests/sorcerer_hut", new LootConfig.Pool().rolls(0.5).scroll(1, 2));
        items.put("illagerinvasion:chests/labirynth", new LootConfig.Pool().rolls(0.3).add(W1).add(W1, true).add(A1, true));
        scrolls.put("illagerinvasion:chests/labirynth", new LootConfig.Pool().rolls(0.5).scroll(1, 2));
        items.put("takesapillage:chests/bastille/church", new LootConfig.Pool().rolls(1.0).add(A1, true).add(X1));
        scrolls.put("takesapillage:chests/bastille/church", new LootConfig.Pool().rolls(0.5).scroll(2, 3));
        items.put("betterdungeons:skeleton_dungeon/chests/common", new LootConfig.Pool().rolls(0.5).add(W1, true));
        scrolls.put("betterdungeons:skeleton_dungeon/chests/common", new LootConfig.Pool().rolls(0.2).scroll(1, 2));
        items.put("betterdungeons:zombie_dungeon/chests/common", new LootConfig.Pool().rolls(0.5).add(W0).add(W1).add(W2).add(A1).add(X1));
        items.put("betterdungeons:zombie_dungeon/chests/special", new LootConfig.Pool().rolls(0.5).add(W0).add(W1).add(W2).add(A1).add(X1));
        scrolls.put("betterdungeons:zombie_dungeon/chests/special", new LootConfig.Pool().rolls(0.1).scroll(1, 2));
        items.put("betterdungeons:zombie_dungeon/chests/tombstone", new LootConfig.Pool().rolls(0.5).add(W2, true).add(X2));
        items.put("betterdungeons:small_nether_dungeon/chests/common", new LootConfig.Pool().rolls(0.5).add(GOLDEN).add(W1, true).add(A1, true).add(X1));
        scrolls.put("betterdungeons:small_nether_dungeon/chests/common", new LootConfig.Pool().rolls(0.2).scroll(2, 3));
        scrolls.put("betterdeserttemples:chests/library", new LootConfig.Pool().rolls(0.6).scroll(1, 2));
        items.put("betterdeserttemples:chests/pharaoh_hidden", new LootConfig.Pool().add(GOLDEN, true).weight(2).add(X2));
        items.put("betterdeserttemples:chests/tomb_pharaoh", new LootConfig.Pool().add(GOLDEN, false).add(W1, true).weight(2).add(X2));
        items.put("betterdeserttemples:chests/wardrobe", new LootConfig.Pool().rolls(0.5).add(A1, true));
        items.put("betterfortresses:chests/keep", new LootConfig.Pool().rolls(0.25).add(W0).add(GOLDEN).add(X1));
        items.put("betterstrongholds:chests/armoury", new LootConfig.Pool().rolls(3.0).add(W0).add(W1).add(W1, true).add(W2).add(W2, true).add(A1).add(A1, true).add(A2).add(A2, true));
        items.put("betterstrongholds:chests/cmd_yung", new LootConfig.Pool().add(W2, true));
        items.put("betterstrongholds:chests/grand_library", new LootConfig.Pool().rolls(0.5).add(A2, true));
        scrolls.put("betterstrongholds:chests/grand_library", new LootConfig.Pool().rolls(1.0).scroll(3, 4));
        scrolls.put("betterstrongholds:chests/library_md", new LootConfig.Pool().rolls(0.5).scroll(2, 3));
        items.put("betterstrongholds:chests/crypt", new LootConfig.Pool().add(W1).add(X1));
        items.put("philipsruins:chest/lost_soul_city_loot", new LootConfig.Pool().rolls(0.5).add(A2).add(A2, true).add(X2));
        items.put("philipsruins:chest/desert_pyramid_loot", new LootConfig.Pool().add(A1).add(A1, true).add(X1));
        items.put("philipsruins:chest/badlands_dungeon_loot_high", new LootConfig.Pool().add(W1).add(A1).add(X2));
        items.put("philipsruins:chest/level_three_ruins_loot", new LootConfig.Pool().add(W1, true).add(W2).add(A1).add(X1));
        items.put("philipsruins:chest/ocean_ruins_loot", new LootConfig.Pool().add(W1, true).add(W2).add(X1));
        items.put("philipsruins:chest/ocean_ruin_fortress", new LootConfig.Pool().add(W1, true).add(A1, true).add(X1));
        items.put("philipsruins:chest/nether_lava_ruins_loot", new LootConfig.Pool().rolls(0.5).add(A3, true).add(X3));
        items.put("philipsruins:chest/badlands_dungeon_loot_low", new LootConfig.Pool().rolls(0.5).add(A1).add(X1));
        items.put("philipsruins:chest/end_ruins_loot", new LootConfig.Pool().add(W2, true).add(A2, true).add(X3).add(X4));
        items.put("philipsruins:chest/level_one_ruins_loot", new LootConfig.Pool().add(W0).add(A1).add(X1));
        items.put("philipsruins:chest/bone_dungeon_loot", new LootConfig.Pool().rolls(0.5).add(W0).add(W1, false).add(A1).add(A1, true).add(X1).add(X2));
        items.put("philipsruins:chest/ruin_loot", new LootConfig.Pool().rolls(0.5).add(W1).add(A1).add(X1));
        items.put("philipsruins:chest/ancient_ruins_loot", new LootConfig.Pool().rolls(0.5).add(A2).add(X2));
        items.put("awesomedungeonnether:chests/awesome_dungeon", new LootConfig.Pool().add(W1).add(X1));
        items.put("awesomedungeonocean:chests/awesome_dungeon", new LootConfig.Pool().add(W1).add(X1));
        items.put("awesomedungeonend:chests/awesome_dungeon", new LootConfig.Pool().add(W3, true).add(A2, true).add(X2));
        items.put("awesomedungeon:chests/awesome_dungeon", new LootConfig.Pool().add(W1).add(X1));
        items.put("structory:outcast/bandit/desert_copper", new LootConfig.Pool().rolls(0.5).add(W1, true));
        items.put("structory:outcast/generic/bandit", new LootConfig.Pool().rolls(0.5).add(W1, true));
        items.put("structory:outcast/mine/loot", new LootConfig.Pool().add(W1, true).add(X1));
        items.put("structory:outcast/settlement", new LootConfig.Pool().rolls(0.5).add(W1, true).add(X1));
        items.put("structory:outcast/generic/miner", new LootConfig.Pool().rolls(0.5).add(W1, true).add(X1));
        items.put("structory:outcast/bandit/desert", new LootConfig.Pool().add(W1));
        items.put("structory:outcast/farm_ruin", new LootConfig.Pool().rolls(0.5).add(W0, true).add(W1, true));
        items.put("structory:outcast/ruin/ruin", new LootConfig.Pool().rolls(0.5).add(W1, true));
        items.put("kaisyn:village/exclusives/village_piglin_house", new LootConfig.Pool().rolls(0.5).add(GOLDEN).add(W1, true).add(X1));
        items.put("kaisyn:outpost/common/armory", new LootConfig.Pool().add(W1, true).add(W1).add(A1));
        items.put("kaisyn:village/exclusives/village_piglin_barrel", new LootConfig.Pool().rolls(0.2).add(GOLDEN));
        items.put("terralith:mage/treasure", new LootConfig.Pool().add(A1, true).add(W1, true).add(X1));
        scrolls.put("terralith:mage/treasure", new LootConfig.Pool().scroll(1, 2));
        items.put("terralith:underground/chest", new LootConfig.Pool().rolls(0.5).add(A1, true).add(X1));
        items.put("terralith:spire/common", new LootConfig.Pool().add(GOLDEN).add(W1, true).add(X1));
        items.put("terralith:underground/chest", new LootConfig.Pool().add(GOLDEN));
        items.put("terralith:spire/junk", new LootConfig.Pool().rolls(0.5).add(W0).add(X1));
        items.put("terralith:ruin/glacial/main_cs", new LootConfig.Pool().rolls(0.5).add(W0));
        items.put("terralith:spire/treasure", new LootConfig.Pool().rolls(0.5).bonus_rolls(0.0).add(W2, true).add(A2, true).add(X2));
        scrolls.put("terralith:spire/treasure", new LootConfig.Pool().rolls(0.25).scroll(2, 3));
        items.put("terralith:desert_outpost", new LootConfig.Pool().add(W1));
        scrolls.put("terralith:desert_outpost", new LootConfig.Pool().rolls(0.5).scroll(1));
        items.put("terralith:ruin/glacial/junk", new LootConfig.Pool().rolls(0.5).add(W0).add(X1));
        items.put("betternether:chests/wither_tower_bonus", new LootConfig.Pool().add(W4).add(A4).add(A3).add(X3));
        items.put("betternether:chests/city_surprise", new LootConfig.Pool().rolls(0.5).add(W4).add(A4).add(X3));
        items.put("betterend:chests/shadow_forest", new LootConfig.Pool().rolls(0.5).add(W3).add(X3));
        items.put("betterend:chests/umbrella_jungle", new LootConfig.Pool().rolls(0.5).add(W3));
        items.put("betterend:chests/foggy_mushroomland", new LootConfig.Pool().rolls(0.5).add(W3));
        items.put("betterend:chests/biome", new LootConfig.Pool().rolls(0.5).add(W3));
        items.put("medievalend:end_castle", new LootConfig.Pool().rolls(0.5).add(W4).enchant().add(A4).add(A3).enchant().add(X4));
        items.put("medievalend:medievalend:ship_chests_under_the_stairs", new LootConfig.Pool().rolls(0.5).add(W4).enchant().add(A4));
        items.put("medievalend:end_pyramid_chests", new LootConfig.Pool().rolls(0.3).add(W4).enchant().add(A4));
        items.put("hellish_trials:chests/nether_trial/nether_trial_treasure", new LootConfig.Pool().rolls(0.5).add(A2).enchant().add(W2).enchant().add(X2));
        items.put("hellish_trials:chests/nether_trial/nether_trial_vault_normal", new LootConfig.Pool().rolls(2.0).add(A2).enchant().add(W3).enchant().add(X3));
        items.put("hellish_trials:chests/nether_trial/nether_trial_vault_ominous", new LootConfig.Pool().rolls(2.0).add(W4).enchant().add(X4).add(R3));
        items_regex.put("^dungeons_arise:chests.*barrels$", new LootConfig.Pool().rolls(0.1).add(W1, true).add(A1, true).add(X1));
        items_regex.put("^dungeons_arise:chests.*normal$", new LootConfig.Pool().rolls(0.35).add(W1, true).add(A1, true).add(X1));
        items.put("dungeons_arise:chests/bathhouse/bathhouse_normal", new LootConfig.Pool().rolls(0.4).add(W1, true).add(A1, true).add(X1));
        scrolls.put("dungeons_arise:chests/bathhouse/bathhouse_normal", new LootConfig.Pool().rolls(0.5).scroll(1, 2));
        items.put("dungeons_arise:chests/thornborn_towers/thornborn_towers_top_treasure", new LootConfig.Pool().add(W1).add(A1, true).add(X1));
        items.put("dungeons_arise_seven_seas:chests/victory_frigate/victory_frigate_treasure", new LootConfig.Pool().add(A2, true).add(X2));
        items.put("dungeons_arise:chests/infested_temple/infested_temple_vault_normal", new LootConfig.Pool().rolls(0.25).add(W2).weight(2).add(A2).add(W1).weight(2).add(A1).weight(2).add(X2).weight(2));
        items.put("dungeons_arise:chests/infested_temple/infested_temple_vault_ominous", new LootConfig.Pool().rolls(0.5).add(W2).enchant().add(A2).enchant());
        scrolls.put("dungeons_arise:chests/infested_temple/infested_temple_vault_ominous", new LootConfig.Pool().rolls(0.25).scroll(3, 4));
        items.put("dungeons_arise:chests/infested_temple/infested_temple_vault_treasure", new LootConfig.Pool().add(W2).enchant().add(A2).enchant());
        items.put("dungeons_arise:chests/infested_temple/infested_temple_top_treasure", new LootConfig.Pool().add(W2, true).add(A2, true).add(X2));
        scrolls.put("dungeons_arise:chests/infested_temple/infested_temple_top_treasure", new LootConfig.Pool().rolls(0.25).scroll(2, 3));
        items.put("dungeons_arise:chests/kisegi_sanctuary/kisegi_sanctuary_treasure", new LootConfig.Pool().add(W2).weight(2).add(A2).add(X2).add(X3));
        items.put("dungeons_arise:chests/kisegi_sanctuary/kisegi_sanctuary_vault_normal_treasure", new LootConfig.Pool().add(W2).enchant().add(A2).enchant());
        items.put("dungeons_arise:chests/kisegi_sanctuary/kisegi_sanctuary_vault_ominous", new LootConfig.Pool().add(W2).enchant().weight(2).add(A2).enchant().weight(2).add(X3));
        scrolls.put("dungeons_arise:chests/kisegi_sanctuary/kisegi_sanctuary_vault_ominous", new LootConfig.Pool().rolls(0.25).scroll(3, 4));
        items.put("dungeons_arise:chests/kisegi_sanctuary/kisegi_sanctuary_vault_ominous_treasure", new LootConfig.Pool().add(W2).enchant().weight(2).add(A2).enchant().weight(2).add(A3).add(W3).add(X3));
        scrolls.put("dungeons_arise:chests/kisegi_sanctuary/kisegi_sanctuary_vault_ominous_treasure", new LootConfig.Pool().rolls(0.5).scroll(3, 4));
        items.put("dungeons_arise:chests/illager_windmill/illager_windmill_treasure", new LootConfig.Pool().add(W1, true).add(A1, true).add(X1));
        items.put("dungeons_arise:chests/bandit_towers/bandit_towers_treasure", new LootConfig.Pool().add(W1, true).add(A1, true).add(A2).add(X2));
        scrolls.put("dungeons_arise:chests/bandit_towers/bandit_towers_treasure", new LootConfig.Pool().rolls(0.25).scroll(1, 3));
        items.put("dungeons_arise:chests/ceryneian_hind/ceryneian_hind_treasure", new LootConfig.Pool().add(W2, true).add(A2).add(X2));
        items.put("dungeons_arise:chests/small_blimp/small_blimp_treasure", new LootConfig.Pool().add(A1, true).add(W1, true).add(X1));
        items.put("dungeons_arise:chests/heavenly_conqueror/heavenly_conqueror_treasure", new LootConfig.Pool().add(A2, true).add(W2, true).add(X2));
        scrolls.put("dungeons_arise:chests/heavenly_conqueror/heavenly_conqueror_treasure", new LootConfig.Pool().rolls(0.25).scroll(2, 3));
        items.put("dungeons_arise:chests/aviary/aviary_treasure", new LootConfig.Pool().rolls(0.5).add(W4).add(W3).add(A4).add(A3).add(X3).add(X4));
        items.put("dungeons_arise:chests/illager_corsair/illager_corsair_treasure", new LootConfig.Pool().add(W1, true).add(A1, true).add(X1));
        items.put("dungeons_arise:chests/typhon/typhon_treasure", new LootConfig.Pool().add(W1, true).add(A1, true).add(X1));
        items.put("dungeons_arise_seven_seas:chests/corsair_corvette/corsair_corvette_treasure", new LootConfig.Pool().add(W1, true).add(A1, true).add(X1));
        scrolls.put("dungeons_arise_seven_seas:chests/corsair_corvette/corsair_corvette_treasure", new LootConfig.Pool().rolls(0.25).scroll(2, 3));
        items.put("dungeons_arise_seven_seas:chests/small_yacht/small_yacht_treasure", new LootConfig.Pool().add(W1, true).add(A1, true).add(X1));
        items.put("dungeons_arise:chests/mushroom_house/mushroom_house_treasure", new LootConfig.Pool().add(W0).add(W1).add(W1, true).add(A1).add(A1, true));
        scrolls.put("dungeons_arise:chests/mushroom_house/mushroom_house_treasure", new LootConfig.Pool().rolls(0.5).scroll(1, 2));
        items.put("dungeons_arise:chests/jungle_tree_house/jungle_tree_house_treasure", new LootConfig.Pool().add(W1, true).add(A1).add(X1));
        scrolls.put("dungeons_arise:chests/jungle_tree_house/jungle_tree_house_treasure", new LootConfig.Pool().rolls(0.2).scroll(1, 2));
        items.put("dungeons_arise:chests/illager_galley/illager_galley_treasure", new LootConfig.Pool().add(W1, true).add(A1, true).add(X1));
        items.put("dungeons_arise:chests/undead_pirate_ship/undead_pirate_ship_treasure", new LootConfig.Pool().add(W1, true).add(A1, true).add(X1));
        items.put("dungeons_arise:chests/heavenly_challenger/heavenly_challenger_treasure", new LootConfig.Pool().add(GOLDEN).add(W2, true).add(W3).add(A2, true).add(A3, true).add(X2).add(X3));
        items.put("dungeons_arise:chests/heavenly_rider/heavenly_rider_treasure", new LootConfig.Pool().add(GOLDEN).add(A2, true).add(X2));
        items.put("dungeons_arise:chests/illager_fort/illager_fort_treasure", new LootConfig.Pool().add(W2).add(A2, true).add(X2));
        scrolls.put("dungeons_arise:chests/illager_fort/illager_fort_treasure", new LootConfig.Pool().rolls(0.5).scroll(2, 4));
        items.put("dungeons_arise:chests/keep_kayra/keep_kayra_treasure", new LootConfig.Pool().add(W2).add(W2, true).add(A2, true).add(A3).add(X2).add(X3));
        scrolls.put("dungeons_arise:chests/keep_kayra/keep_kayra_treasure", new LootConfig.Pool().rolls(0.3).scroll(3, 4));
        items.put("dungeons_arise_seven_seas:chests/pirate_junk/pirate_junk_treasure", new LootConfig.Pool().rolls(0.5).add(A1, true).add(A2).add(X2));
        items.put("dungeons_arise:chests/mushroom_mines/mushroom_mines_treasure", new LootConfig.Pool().add(A1, true).add(A2, true).add(X2));
        items.put("dungeons_arise:chests/mines_treasure_medium", new LootConfig.Pool().add(W1, true).add(A1, true).add(A2, true).add(X2));
        items.put("dungeons_arise:chests/keep_kayra/keep_kayra_library_treasure", new LootConfig.Pool().add(W2, true).add(A2, true).add(A3).add(X2).add(X3));
        scrolls.put("dungeons_arise:chests/keep_kayra/keep_kayra_library_treasure", new LootConfig.Pool().rolls(1.0).scroll(1, 4));
        items.put("dungeons_arise:chests/mining_system/mining_system_treasure", new LootConfig.Pool().add(A1, true).add(A2, true).add(X2));
        items.put("dungeons_arise:chests/foundry/foundry_treasure", new LootConfig.Pool().add(A2).add(X2));
        items.put("dungeons_arise:chests/keep_kayra/keep_kayra_garden_treasure", new LootConfig.Pool().add(W2, true).add(A2, true).add(A3).add(X2).add(X3));
        items.put("dungeons_arise:chests/plague_asylum/plague_asylum_treasure", new LootConfig.Pool().add(A2, true).add(X2));
        scrolls.put("dungeons_arise:chests/plague_asylum/plague_asylum_treasure", new LootConfig.Pool().rolls(0.2).scroll(1, 3));
        items.put("dungeons_arise_seven_seas:chests/unicorn_galleon/unicorn_galleon_treasure", new LootConfig.Pool().add(A1, true).add(A2, true).add(X2));
        items.put("dungeons_arise:chests/shiraz_palace/shiraz_palace_library", new LootConfig.Pool().rolls(0.5).add(A1).add(A2).add(X2));
        scrolls.put("dungeons_arise:chests/shiraz_palace/shiraz_palace_library", new LootConfig.Pool().rolls(0.5).scroll(1, 4));
        items.put("dungeons_arise:chests/shiraz_palace/shiraz_palace_elite", new LootConfig.Pool().rolls(2.0).add(W2, true).add(A2, true).add(A3).add(X2).add(X3));
        items.put("dungeons_arise:chests/shiraz_palace/shiraz_palace_treasure", new LootConfig.Pool().rolls(2.0).add(W3, true).weight(4).add(A3, true).weight(4).add(X4).weight(4).add(R3));
        scrolls.put("rpgstructures:chests/mage/guild_tier_1", new LootConfig.Pool().rolls(0.8).scroll(1, 1));
        scrolls.put("rpgstructures:chests/mage/guild_tier_2", new LootConfig.Pool().rolls(0.8).scroll(2, 2));
        scrolls.put("rpgstructures:chests/mage/guild_tier_3", new LootConfig.Pool().rolls(1.0).scroll(3, 3));
        scrolls.put("rpgstructures:chests/mage/guild_tier_4", new LootConfig.Pool().rolls(1.0).scroll(4, 4));
        items.put("rpgstructures:chests/mage/guild_barrels", new LootConfig.Pool().rolls(0.25).add(X1).add(X2).add(X3));
        items.put("block_factorys_bosses:chests/dragon_trial", new LootConfig.Pool().rolls(2.0).add(A3).enchant().add(A4).add(A5));
        items.put("block_factorys_bosses:chests/undead_arena_rare", new LootConfig.Pool().rolls(1.0).add(A2).enchant().add(W2).enchant());
        items.put("fdbosses:entities/chesed", new LootConfig.Pool().rolls(1.0).add(W3).enchant().add(W4).enchant().add(W5).enchant().add(A5).enchant());
        items.put("fdbosses:entities/malkuth", new LootConfig.Pool().rolls(1.0).add(A3).enchant().add(A4).enchant().add(W5).enchant().add(A5).enchant());
        items.put("cataclysm:entities/ender_golem", new LootConfig.Pool().rolls(1.0).add(W4).enchant().add(A4).enchant().add(X4));
        items.put("cataclysm:entities/ender_guardian", new LootConfig.Pool().rolls(2.0).add(W4, true).weight(4).add(A4, true).weight(4).add(X4).weight(2).add(R4).modify(pool -> LootDefaults.addWithArsenalSpellBinding(pool, W5, 1)).add(A5));
        items.put("cataclysm:entities/netherite_monstrosity", new LootConfig.Pool().rolls(2.0).add(W3, true).weight(5).add(A3, true).weight(5).add(W5).add(A5).add(X3).weight(2).add(R3));
        items.put("cataclysm:entities/ignited_revenant", new LootConfig.Pool().rolls(2.0).add(A3, true).weight(6).add(X3).weight(2).add(R2).add(A4).add(W5).add(A5));
        items.put("cataclysm:entities/ignis", new LootConfig.Pool().rolls(2.0).add(W3).add(W4, true).weight(4).add(X4).modify(pool -> LootDefaults.addWithArsenalSpellBinding(pool, W5, 1)).add(A5));
        items.put("cataclysm:entities/the_harbinger", new LootConfig.Pool().rolls(2.0).add(W4, true).add(A4, true).add(X4).weight(2).add(R4).weight(2).add(W5).add(A5));
        items.put("mowziesmobs:entities/foliaath", new LootConfig.Pool().rolls(0.5).add(W2, true).add(A2, true));
        items.put("mowziesmobs:entities/ferrous_wroughtnaut", new LootConfig.Pool().rolls(2.0).add(W2, true).weight(6).add(A2, true).weight(3).add(X2).weight(2).add(R2).add(W5).add(A5));
        items.put("mowziesmobs:entities/frostmaw", new LootConfig.Pool().rolls(2.0).add(W2, true).weight(4).add(A2, true).weight(3).add(R2).add(W5).add(A5));
        items.put("mowziesmobs:entities/grottol", new LootConfig.Pool().rolls(2.0).add(W2, true).add(W1, true).add(A1, true).add(X2).weight(8));
        items.put("mowziesmobs:entities/sculptor", new LootConfig.Pool().rolls(2.0).add(W2, true).add(A2, true));
        items.put("twilightforest:entities/naga", new LootConfig.Pool().rolls(2.0).add(W2, true).weight(4).add(A2, true).weight(3).add(X2).weight(2).add(R2).add(W5).add(A5));
        items.put("twilightforest:entities/lich", new LootConfig.Pool().rolls(2.0).add(W2, true).weight(4).add(A2, true).weight(3).add(X2).weight(2).add(R2).add(W5).add(A5));
        items.put("twilightforest:entities/minotaur", new LootConfig.Pool().rolls(0.5).add(W2, true).add(A2, true));
        items.put("twilightforest:entities/minoshroom", new LootConfig.Pool().rolls(1.0).add(W2, true).add(A2, true).add(W3, true).add(A3, true).add(X3));
        items.put("twilightforest:entities/hydra", new LootConfig.Pool().rolls(2.0).add(W3, true).weight(4).add(A3, true).weight(3).add(W4, true).add(X3).add(R3).add(W5).add(A5));
        items.put("twilightforest:entities/ur_ghast", new LootConfig.Pool().rolls(2.0).add(W3, true).weight(4).add(A3, true).weight(3).add(X3).weight(2).add(R3).add(W5).add(A5));
        items.put("twilightforest:entities/alpha_yeti", new LootConfig.Pool().rolls(2.0).add(W4, true).add(A3, true).add(X4).weight(2).add(R3).add(W5).add(A5));
        items.put("twilightforest:entities/snow_queen", new LootConfig.Pool().rolls(2.0).add(W4, true).add(A3, true).add(X3).weight(2).add(X4).weight(2).add(R4).add(W5).add(A5));
    }
}

