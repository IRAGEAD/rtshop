/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  net.fabric_extras.structure_pool.api.StructurePoolAPI
 *  net.fabric_extras.structure_pool.api.StructurePoolConfig
 *  net.minecraft.core.Registry
 *  net.minecraft.core.registries.BuiltInRegistries
 *  net.minecraft.network.chat.Component
 *  net.minecraft.world.item.CreativeModeTab
 *  net.minecraft.world.item.CreativeModeTab$Builder
 *  net.minecraft.world.item.CreativeModeTab$Row
 *  net.minecraft.world.item.ItemStack
 *  net.minecraft.world.level.ItemLike
 *  net.spell_engine.Platform
 *  net.spell_engine.rpg_series.config.ConfigFile$Effects
 *  net.spell_engine.rpg_series.config.ConfigFile$Equipment
 *  net.tiny_config.ConfigManager
 */
package net.wizards;

import net.fabric_extras.structure_pool.api.StructurePoolAPI;
import net.fabric_extras.structure_pool.api.StructurePoolConfig;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;
import net.spell_engine.Platform;
import net.spell_engine.rpg_series.config.ConfigFile;
import net.tiny_config.ConfigManager;
import net.wizards.config.Default;
import net.wizards.config.TweaksConfig;
import net.wizards.content.WizardsSounds;
import net.wizards.effect.WizardsEffects;
import net.wizards.entity.WizardEntities;
import net.wizards.item.Group;
import net.wizards.item.WizardArmors;
import net.wizards.item.WizardBooks;
import net.wizards.item.WizardWeapons;
import net.wizards.villager.WizardVillagers;

public class WizardsMod {
    public static final String ID = "wizards";
    public static ConfigManager<ConfigFile.Equipment> equipmentConfig = new ConfigManager("equipment_v2", (Object)Default.itemConfig).builder().setDirectory("wizards").sanitize(true).build();
    public static ConfigManager<ConfigFile.Effects> effectsConfig = new ConfigManager("effects", (Object)new ConfigFile.Effects()).builder().setDirectory("wizards").sanitize(true).build();
    public static ConfigManager<StructurePoolConfig> villageConfig = new ConfigManager("villages", (Object)Default.villageConfig).builder().setDirectory("wizards").sanitize(true).build();
    public static ConfigManager<TweaksConfig> tweaksConfig = new ConfigManager("tweaks", (Object)new TweaksConfig()).builder().setDirectory("wizards").sanitize(true).build();

    public static void init() {
        equipmentConfig.refresh();
        effectsConfig.refresh();
        tweaksConfig.refresh();
        villageConfig.refresh();
        if (!Platform.util().isModLoaded("lithostitched")) {
            StructurePoolAPI.injectAll((StructurePoolConfig)((StructurePoolConfig)WizardsMod.villageConfig.value));
        }
        if (Platform.util().isDevelopmentEnvironment()) {
            ((TweaksConfig)WizardsMod.tweaksConfig.value).ignore_items_required_mods = true;
        }
    }

    public static void registerEntities() {
        WizardEntities.register();
    }

    public static void registerSounds() {
        WizardsSounds.register();
    }

    public static CreativeModeTab itemGroupToRegister() {
        if (Group.WIZARDS == null) {
            Group.WIZARDS = new CreativeModeTab.Builder(CreativeModeTab.Row.TOP, 0).m_257737_(() -> new ItemStack((ItemLike)WizardArmors.wizardRobeSet.head)).m_257941_((Component)Component.m_237115_((String)"itemGroup.wizards.general")).m_257652_();
        }
        return Group.WIZARDS;
    }

    public static void registerItems() {
        Registry.m_194579_((Registry)BuiltInRegistries.f_279662_, Group.KEY, (Object)WizardsMod.itemGroupToRegister());
        WizardBooks.register();
        WizardWeapons.register(((ConfigFile.Equipment)WizardsMod.equipmentConfig.value).weapons);
        WizardArmors.register(((ConfigFile.Equipment)WizardsMod.equipmentConfig.value).armor_sets);
        equipmentConfig.save();
    }

    public static void registerEffects() {
        WizardsEffects.register((ConfigFile.Effects)WizardsMod.effectsConfig.value);
        effectsConfig.save();
    }

    public static void registerVillagers() {
        WizardVillagers.register();
    }
}

