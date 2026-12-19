/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  net.fabric_extras.ranged_weapon.api.RangedConfig
 *  net.minecraft.Util
 *  net.minecraft.core.Registry
 *  net.minecraft.core.registries.BuiltInRegistries
 *  net.minecraft.resources.ResourceKey
 *  net.minecraft.resources.ResourceLocation
 *  net.minecraft.world.item.CreativeModeTab
 *  net.minecraft.world.item.Item
 *  net.minecraft.world.item.Item$Properties
 *  net.minecraft.world.item.Rarity
 *  net.minecraft.world.item.Tiers
 *  net.minecraft.world.item.crafting.Ingredient
 *  net.minecraft.world.level.ItemLike
 *  org.jetbrains.annotations.Nullable
 */
package net.spell_engine.rpg_series.item;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import net.fabric_extras.ranged_weapon.api.RangedConfig;
import net.minecraft.Util;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.Tiers;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.ItemLike;
import net.spell_engine.PlatformEvents;
import net.spell_engine.api.item.SpellItemData;
import net.spell_engine.api.spell.container.SpellChoice;
import net.spell_engine.api.spell.container.SpellContainer;
import net.spell_engine.rpg_series.item.Equipment;
import org.jetbrains.annotations.Nullable;

public class RangedWeapon {
    public static void register(Map<String, RangedConfig> rangedConfig, List<Entry> entries, ResourceKey<CreativeModeTab> itemGroupKey) {
        RangedWeapon.itemsToRegister(rangedConfig, entries, itemGroupKey).forEach((id, item) -> Registry.m_122965_((Registry)BuiltInRegistries.f_257033_, (ResourceLocation)id, (Object)item));
    }

    public static Map<ResourceLocation, Item> itemsToRegister(Map<String, RangedConfig> rangedConfig, List<Entry> entries, ResourceKey<CreativeModeTab> itemGroupKey) {
        LinkedHashMap<ResourceLocation, Item> items = new LinkedHashMap<ResourceLocation, Item>();
        for (Entry entry : entries) {
            RangedConfig config = rangedConfig.get(entry.id.toString());
            if (config == null) {
                config = entry.defaults;
                rangedConfig.put(entry.id.toString(), config);
            }
            Item.Properties settings = new Item.Properties();
            if (entry.tier.getNumber() >= Equipment.Tier.TIER_3.getNumber()) {
                settings.m_41486_();
            }
            if (entry.rarity != Rarity.COMMON) {
                settings.m_41497_(entry.rarity);
            }
            Item item = entry.create(settings, config);
            if (entry.spellChoice != null || entry.spellContainer != null) {
                SpellItemData.defaults(item).spellChoice(entry.spellChoice).spellContainer(entry.spellContainer);
            }
            items.put(entry.id, item);
        }
        PlatformEvents.onItemGroupModify(itemGroupKey, (content, context) -> {
            for (Entry entry : entries) {
                content.m_246326_((ItemLike)entry.registeredItem);
            }
        });
        return items;
    }

    public static final class Entry {
        private final ResourceLocation id;
        private final RangedFactory factory;
        private final RangedConfig defaults;
        private final Supplier<Ingredient> repairIngredientSupplier;
        private Equipment.Tier tier;
        private String translatedName = "";
        public Rarity rarity = Rarity.COMMON;
        @Nullable
        private Item registeredItem;
        public String weaponAttributesPreset = "";
        @Nullable
        public SpellChoice spellChoice;
        @Nullable
        public SpellContainer spellContainer;
        public Equipment.WeaponType category = Equipment.WeaponType.LONG_BOW;
        public Equipment.LootProperties lootProperties = Equipment.LootProperties.EMPTY;

        public Entry(ResourceLocation id, Equipment.Tier tier, RangedFactory factory, RangedConfig defaults, Supplier<Ingredient> repairIngredientSupplier, Equipment.WeaponType category) {
            this.id = id;
            this.tier = tier;
            this.lootProperties = Equipment.LootProperties.of(tier.getNumber());
            this.factory = factory;
            this.defaults = defaults;
            this.repairIngredientSupplier = repairIngredientSupplier;
            this.category = category;
        }

        @Nullable
        public Item item() {
            return this.registeredItem;
        }

        public ResourceLocation id() {
            return this.id;
        }

        public RangedFactory factory() {
            return this.factory;
        }

        public RangedConfig defaults() {
            return this.defaults;
        }

        public Supplier<Ingredient> repairIngredientSupplier() {
            return this.repairIngredientSupplier;
        }

        public int durability() {
            switch (this.tier) {
                case WOODEN: 
                case GOLDEN: {
                    return 384;
                }
                case TIER_0: 
                case TIER_1: {
                    return 465;
                }
                case TIER_2: {
                    return Tiers.DIAMOND.m_6609_();
                }
                case TIER_3: {
                    return Tiers.NETHERITE.m_6609_();
                }
                case TIER_4: 
                case TIER_5: {
                    return Tiers.NETHERITE.m_6609_() * 2;
                }
            }
            return 250;
        }

        public Item create(Item.Properties settings, RangedConfig config) {
            this.registeredItem = this.factory.create(settings.m_41503_(this.durability()), config, this.repairIngredientSupplier);
            return this.registeredItem;
        }

        public Entry translatedName(String translatedName) {
            this.translatedName = translatedName;
            return this;
        }

        public String translatedName() {
            return this.translatedName;
        }

        public String translationKey() {
            return Util.m_137492_((String)"item", (ResourceLocation)this.id());
        }

        public Entry spellChoice(SpellChoice choice) {
            this.spellChoice = choice;
            return this;
        }

        public Entry spellContainer(SpellContainer container) {
            this.spellContainer = container;
            return this;
        }

        public Entry withSpellChoices(String pool) {
            this.spellContainer = this.spellContainer.withBindingPool(new ResourceLocation(pool));
            this.spellChoice = SpellChoice.of(pool);
            return this;
        }

        public Entry lootTheme(String theme) {
            this.lootProperties = Equipment.LootProperties.of(this.lootProperties.tier(), theme);
            return this;
        }

        public Entry loot(int tier, String theme) {
            this.lootProperties = Equipment.LootProperties.of(tier, theme);
            return this;
        }
    }

    public static interface RangedFactory {
        public Item create(Item.Properties var1, RangedConfig var2, Supplier<Ingredient> var3);
    }
}

