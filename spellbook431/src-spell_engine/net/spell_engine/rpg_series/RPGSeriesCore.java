/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  net.minecraft.world.item.enchantment.Enchantment
 *  net.minecraft.world.item.enchantment.Enchantments
 *  net.minecraft.world.level.storage.loot.LootPool
 *  net.spell_power.api.enchantment.EnchantmentRestriction
 *  net.tiny_config.ConfigManager
 */
package net.spell_engine.rpg_series;

import java.util.List;
import java.util.Set;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.storage.loot.LootPool;
import net.spell_engine.PlatformEvents;
import net.spell_engine.api.item.weapon.StaffItem;
import net.spell_engine.rpg_series.config.LootDefaults;
import net.spell_engine.rpg_series.loot.LootConfig;
import net.spell_engine.rpg_series.loot.LootHelper;
import net.spell_power.api.enchantment.EnchantmentRestriction;
import net.tiny_config.ConfigManager;

public class RPGSeriesCore {
    public static final String NAMESPACE = "rpg_series";
    public static ConfigManager<LootConfig> lootEquipmentConfig = new ConfigManager("loot_equipment_v2", (Object)LootDefaults.itemLootConfig).builder().setDirectory("rpg_series").sanitize(true).constrain(config -> LootConfig.constrainValues(config, LootDefaults.itemLootConfig)).build();
    public static ConfigManager<LootConfig> lootScrollsConfig = new ConfigManager("loot_scrolls_v2", (Object)LootDefaults.scrollLootConfig).builder().setDirectory("rpg_series").sanitize(true).constrain(config -> LootConfig.constrainValues(config, LootDefaults.scrollLootConfig)).build();
    public static ConfigManager<LootConfig> lootMiscConfig = new ConfigManager("loot_misc", (Object)LootDefaults.miscLootConfig).builder().setDirectory("rpg_series").sanitize(true).constrain(config -> LootConfig.constrainValues(config, LootDefaults.miscLootConfig)).build();

    private static List<ConfigManager<LootConfig>> lootConfigs() {
        return List.of(lootEquipmentConfig, lootScrollsConfig, lootMiscConfig);
    }

    public static void init() {
        lootEquipmentConfig.refresh();
        lootScrollsConfig.refresh();
        lootMiscConfig.refresh();
        LootHelper.TAG_CACHE.refresh();
        PlatformEvents.onLootTableModify(context -> {
            List<LootPool> existingPools = context.existingPools();
            LootHelper.configure(context.tableId(), existingPools, context::addPool, (LootConfig)RPGSeriesCore.lootEquipmentConfig.value, "equipment");
            LootHelper.configure(context.tableId(), existingPools, context::addPool, (LootConfig)RPGSeriesCore.lootScrollsConfig.value, "scrolls");
            LootHelper.configure(context.tableId(), existingPools, context::addPool, (LootConfig)RPGSeriesCore.lootMiscConfig.value, "misc");
        });
        PlatformEvents.onServerStarted(server -> {
            RPGSeriesCore.lootConfigs().forEach(config -> LootHelper.updateTagCache((LootConfig)config.value));
            LootHelper.saveFallbackReport();
        });
        PlatformEvents.onDataPackReloadComplete(() -> {
            RPGSeriesCore.lootConfigs().forEach(config -> LootHelper.updateTagCache((LootConfig)config.value));
            LootHelper.saveFallbackReport();
        });
        Set<Enchantment> staffEnchantments = Set.of(Enchantments.f_44980_, Enchantments.f_44981_, Enchantments.f_44982_);
        for (Enchantment enchantment : staffEnchantments) {
            EnchantmentRestriction.permit((Enchantment)enchantment, stack -> stack.m_41720_() instanceof StaffItem);
        }
    }
}

