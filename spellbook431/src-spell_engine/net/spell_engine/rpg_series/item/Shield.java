/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  net.minecraft.Util
 *  net.minecraft.core.Holder
 *  net.minecraft.core.Registry
 *  net.minecraft.core.registries.BuiltInRegistries
 *  net.minecraft.resources.ResourceKey
 *  net.minecraft.resources.ResourceLocation
 *  net.minecraft.sounds.SoundEvent
 *  net.minecraft.util.Tuple
 *  net.minecraft.world.entity.ai.attributes.Attribute
 *  net.minecraft.world.entity.ai.attributes.AttributeModifier
 *  net.minecraft.world.item.CreativeModeTab
 *  net.minecraft.world.item.Item
 *  net.minecraft.world.item.Item$Properties
 *  net.minecraft.world.item.Rarity
 *  net.minecraft.world.item.crafting.Ingredient
 *  net.minecraft.world.level.ItemLike
 *  org.jetbrains.annotations.Nullable
 */
package net.spell_engine.rpg_series.item;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.Util;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.Tuple;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.ItemLike;
import net.spell_engine.PlatformEvents;
import net.spell_engine.api.item.ItemAttributeModifiers;
import net.spell_engine.api.item.SpellItemData;
import net.spell_engine.api.spell.container.SpellChoice;
import net.spell_engine.api.spell.container.SpellContainer;
import net.spell_engine.rpg_series.config.AttributeModifier;
import net.spell_engine.rpg_series.config.ShieldConfig;
import net.spell_engine.rpg_series.item.Equipment;
import net.spell_engine.rpg_series.item.Weapon;
import org.jetbrains.annotations.Nullable;

public class Shield {
    public static void register(Map<String, ShieldConfig> configs, List<Entry> entries, ResourceKey<CreativeModeTab> itemGroupKey, ShieldFactory factory) {
        Shield.itemsToRegister(configs, entries, itemGroupKey, factory).forEach((id, item) -> Registry.m_122965_((Registry)BuiltInRegistries.f_257033_, (ResourceLocation)id, (Object)item));
    }

    public static Map<ResourceLocation, Item> itemsToRegister(Map<String, ShieldConfig> configs, List<Entry> entries, ResourceKey<CreativeModeTab> itemGroupKey, ShieldFactory factory) {
        LinkedHashMap<ResourceLocation, Item> items = new LinkedHashMap<ResourceLocation, Item>();
        ArrayList<Item> shields = new ArrayList<Item>();
        for (Entry entry : entries) {
            ShieldConfig config = configs.get(entry.id.toString());
            if (config == null) {
                config = new ShieldConfig();
                config.durability = entry.durability();
                config.attributes = entry.defaults;
                configs.put(entry.id.toString(), config);
            }
            Item.Properties settings = new Item.Properties();
            if (entry.tier().getNumber() >= Equipment.Tier.TIER_3.getNumber()) {
                settings.m_41486_();
            }
            if (entry.rarity != Rarity.COMMON) {
                settings.m_41497_(entry.rarity);
            }
            Item shield = entry.create(settings, config.attributes, factory);
            if (entry.spellChoice != null || entry.spellContainer != null) {
                SpellItemData.defaults(shield).spellChoice(entry.spellChoice).spellContainer(entry.spellContainer);
            }
            items.put(entry.id, shield);
            entry.registeredItem = shield;
            shields.add(shield);
        }
        PlatformEvents.onItemGroupModify(itemGroupKey, (content, context) -> {
            for (Item shield : shields) {
                content.m_246326_((ItemLike)shield);
            }
        });
        return items;
    }

    public static interface ShieldFactory {
        public Item create(@Nullable SoundEvent var1, Supplier<Ingredient> var2, List<Tuple<Attribute, net.minecraft.world.entity.ai.attributes.AttributeModifier>> var3, Item.Properties var4);
    }

    public static final class Entry {
        private final ResourceLocation id;
        private final Equipment.Tier tier;
        private final List<AttributeModifier> defaults;
        private final Supplier<Ingredient> repairIngredientSupplier;
        private final Holder<SoundEvent> equipSound;
        private String translatedName = "";
        public Rarity rarity = Rarity.COMMON;
        @Nullable
        private Item registeredItem;
        @Nullable
        public SpellChoice spellChoice;
        @Nullable
        public SpellContainer spellContainer;
        public Equipment.WeaponType category = Equipment.WeaponType.LONG_BOW;
        public Equipment.LootProperties lootProperties = Equipment.LootProperties.EMPTY;

        public Entry(ResourceLocation id, Equipment.Tier tier, List<AttributeModifier> defaults, Supplier<Ingredient> repairIngredientSupplier, Holder<SoundEvent> equipSound) {
            this.id = id;
            this.tier = tier;
            this.lootProperties = Equipment.LootProperties.of(tier.getNumber());
            this.defaults = defaults;
            this.repairIngredientSupplier = repairIngredientSupplier;
            this.equipSound = equipSound;
        }

        @Nullable
        public Item item() {
            return this.registeredItem;
        }

        public ResourceLocation id() {
            return this.id;
        }

        public Equipment.Tier tier() {
            return this.tier;
        }

        public List<AttributeModifier> defaults() {
            return this.defaults;
        }

        public Supplier<Ingredient> repairIngredientSupplier() {
            return this.repairIngredientSupplier;
        }

        public Holder<SoundEvent> equipSound() {
            return this.equipSound;
        }

        public int durability() {
            return switch (this.tier) {
                default -> throw new IncompatibleClassChangeError();
                case Equipment.Tier.WOODEN, Equipment.Tier.GOLDEN -> 168;
                case Equipment.Tier.TIER_0 -> 168;
                case Equipment.Tier.TIER_1 -> 336;
                case Equipment.Tier.TIER_2 -> 672;
                case Equipment.Tier.TIER_3 -> 1344;
                case Equipment.Tier.TIER_4 -> 2688;
                case Equipment.Tier.TIER_5 -> 4032;
            };
        }

        public Item create(Item.Properties settings, List<AttributeModifier> attributes, ShieldFactory factory) {
            ArrayList<Tuple<Attribute, net.minecraft.world.entity.ai.attributes.AttributeModifier>> shieldAttributes = new ArrayList<Tuple<Attribute, net.minecraft.world.entity.ai.attributes.AttributeModifier>>();
            for (ItemAttributeModifiers.Entry modifier : Weapon.attributesFrom(attributes).modifiers()) {
                Attribute attribute = modifier.attributeValue();
                if (attribute == null) continue;
                shieldAttributes.add((Tuple<Attribute, net.minecraft.world.entity.ai.attributes.AttributeModifier>)new Tuple((Object)attribute, (Object)modifier.modifier()));
            }
            this.registeredItem = factory.create(this.equipSound != null ? (SoundEvent)this.equipSound.m_203334_() : null, this.repairIngredientSupplier, shieldAttributes, settings.m_41503_(this.durability()));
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

        public Entry rarity(Rarity rarity) {
            this.rarity = rarity;
            return this;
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
}

