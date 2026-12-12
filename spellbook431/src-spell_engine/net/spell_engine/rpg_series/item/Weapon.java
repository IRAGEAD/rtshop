/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  net.minecraft.core.Holder
 *  net.minecraft.core.Registry
 *  net.minecraft.core.registries.BuiltInRegistries
 *  net.minecraft.resources.ResourceKey
 *  net.minecraft.resources.ResourceLocation
 *  net.minecraft.util.LazyLoadedValue
 *  net.minecraft.world.entity.ai.attributes.Attribute
 *  net.minecraft.world.entity.ai.attributes.AttributeModifier
 *  net.minecraft.world.entity.ai.attributes.AttributeModifier$Operation
 *  net.minecraft.world.entity.ai.attributes.Attributes
 *  net.minecraft.world.item.CreativeModeTab
 *  net.minecraft.world.item.Item
 *  net.minecraft.world.item.Item$Properties
 *  net.minecraft.world.item.Rarity
 *  net.minecraft.world.item.Tier
 *  net.minecraft.world.item.Tiers
 *  net.minecraft.world.item.crafting.Ingredient
 *  net.minecraft.world.level.ItemLike
 *  org.jetbrains.annotations.Nullable
 */
package net.spell_engine.rpg_series.item;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.LazyLoadedValue;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.Tiers;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.ItemLike;
import net.spell_engine.Platform;
import net.spell_engine.PlatformEvents;
import net.spell_engine.api.item.ItemAttributeModifiers;
import net.spell_engine.api.item.SpellItemData;
import net.spell_engine.api.spell.container.SpellChoice;
import net.spell_engine.api.spell.container.SpellContainer;
import net.spell_engine.rpg_series.config.AttributeModifier;
import net.spell_engine.rpg_series.config.WeaponConfig;
import net.spell_engine.rpg_series.item.Equipment;
import net.spell_engine.utils.AttributeModifierUtil;
import org.jetbrains.annotations.Nullable;

public class Weapon {
    public static final ResourceLocation equipmentBonusId = new ResourceLocation("equipment_bonus");
    private static final ResourceLocation attackDamageId = new ResourceLocation("generic.attack_damage");
    private static final ResourceLocation projectileDamageId = new ResourceLocation("projectile_damage", "generic");

    public static void register(Map<String, WeaponConfig> configs, List<Entry> entries, ResourceKey<CreativeModeTab> itemGroupKey) {
        Weapon.itemsToRegister(configs, entries, itemGroupKey).forEach((id, item) -> Registry.m_122965_((Registry)BuiltInRegistries.f_257033_, (ResourceLocation)id, (Object)item));
    }

    public static Map<ResourceLocation, Item> itemsToRegister(Map<String, WeaponConfig> configs, List<Entry> entries, ResourceKey<CreativeModeTab> itemGroupKey) {
        LinkedHashMap<ResourceLocation, Item> items = new LinkedHashMap<ResourceLocation, Item>();
        for (Entry entry : entries) {
            int tier;
            WeaponConfig config = configs.get(entry.name);
            if (config == null) {
                config = entry.defaults;
                configs.put(entry.name(), config);
            }
            if (!entry.isRequiredModInstalled()) continue;
            Item.Properties settings = new Item.Properties();
            if (entry.rarity != Rarity.COMMON) {
                settings = settings.m_41497_(entry.rarity);
            }
            if ((tier = entry.lootProperties().tier()) >= 3) {
                settings.m_41486_();
            }
            Item item = entry.create(entry.material, settings);
            AttributeModifierUtil.setItemModifiers(item, Weapon.attributesFrom(config));
            if (entry.spellChoice != null || entry.spellContainer != null) {
                SpellItemData.defaults(item).spellChoice(entry.spellChoice).spellContainer(entry.spellContainer);
            }
            items.put(entry.id(), item);
        }
        PlatformEvents.onItemGroupModify(itemGroupKey, (content, context) -> {
            for (Entry entry : entries) {
                content.m_246326_((ItemLike)entry.item());
            }
        });
        return items;
    }

    public static ItemAttributeModifiers attributesFrom(WeaponConfig config) {
        ItemAttributeModifiers.Builder builder = ItemAttributeModifiers.builder();
        builder.add(Attributes.f_22281_, new net.minecraft.world.entity.ai.attributes.AttributeModifier(ItemAccessor.ATTACK_DAMAGE_MODIFIER_ID(), "Weapon modifier", (double)config.attack_damage, AttributeModifier.Operation.ADDITION), ItemAttributeModifiers.Slot.MAINHAND);
        builder.add(Attributes.f_22283_, new net.minecraft.world.entity.ai.attributes.AttributeModifier(ItemAccessor.ATTACK_SPEED_MODIFIER_ID(), "Weapon modifier", (double)config.attack_speed, AttributeModifier.Operation.ADDITION), ItemAttributeModifiers.Slot.MAINHAND);
        builder.addAll(Weapon.attributesFrom(config.selectedAttributes()));
        return builder.build();
    }

    public static ItemAttributeModifiers attributesFrom(List<AttributeModifier> attributes) {
        ItemAttributeModifiers.Builder builder = ItemAttributeModifiers.builder();
        for (AttributeModifier attribute : attributes) {
            try {
                ResourceLocation attributeId = new ResourceLocation(attribute.attribute);
                Holder<Attribute> entityAttribute = AttributeModifierUtil.attributeEntry(attributeId).orElseThrow(() -> new IllegalArgumentException("Unknown attribute: " + String.valueOf(attributeId)));
                builder.add(entityAttribute, Weapon.modifierFor(attributeId, attribute.value, attribute.operation), ItemAttributeModifiers.Slot.MAINHAND);
            }
            catch (Exception e) {
                System.err.println("Failed to add item attribute modifier: " + e.getMessage());
            }
        }
        return builder.build();
    }

    private static net.minecraft.world.entity.ai.attributes.AttributeModifier modifierFor(ResourceLocation attributeId, double value, AttributeModifier.Operation operation) {
        if (attributeId.equals((Object)projectileDamageId) && operation == AttributeModifier.Operation.ADDITION) {
            return new net.minecraft.world.entity.ai.attributes.AttributeModifier(ItemAccessor.ATTACK_DAMAGE_MODIFIER_ID(), "Weapon modifier", value, operation);
        }
        return AttributeModifierUtil.modifier(equipmentBonusId, value, operation);
    }

    public static UUID baseAttackDamageModifierId() {
        return ItemAccessor.ATTACK_DAMAGE_MODIFIER_ID();
    }

    public static UUID baseAttackSpeedModifierId() {
        return ItemAccessor.ATTACK_SPEED_MODIFIER_ID();
    }

    public static final class Entry {
        private final String namespace;
        private final String name;
        private final CustomMaterial material;
        private final Factory factory;
        @Nullable
        private Item registeredItem;
        private final WeaponConfig defaults;
        @Nullable
        private String requiredMod;
        public Rarity rarity = Rarity.COMMON;
        private String translatedName = "";
        public String weaponAttributesPreset = "";
        @Nullable
        public SpellChoice spellChoice;
        @Nullable
        public SpellContainer spellContainer;
        public Equipment.WeaponType category = Equipment.WeaponType.SWORD;
        public Equipment.LootProperties lootProperties = Equipment.LootProperties.EMPTY;

        public Entry(String namespace, String name, CustomMaterial material, Factory factory, WeaponConfig defaults, Equipment.WeaponType category) {
            this.namespace = namespace;
            this.name = name;
            this.material = material;
            this.factory = factory;
            this.defaults = defaults;
            this.category = category;
        }

        public ResourceLocation id() {
            return new ResourceLocation(this.namespace, this.name);
        }

        public Entry attribute(AttributeModifier attribute) {
            this.defaults.add(attribute);
            return this;
        }

        public Entry requires(String modName) {
            this.requiredMod = modName;
            return this;
        }

        public boolean isRequiredModInstalled() {
            if (this.requiredMod == null || this.requiredMod.isEmpty()) {
                return true;
            }
            return Platform.util().isModLoaded(this.requiredMod);
        }

        public String name() {
            return this.name;
        }

        public CustomMaterial material() {
            return this.material;
        }

        public Item create(Tier material, Item.Properties settings) {
            Item item;
            this.registeredItem = item = this.factory.create(material, settings);
            return item;
        }

        @Nullable
        public Item item() {
            return this.registeredItem;
        }

        public WeaponConfig defaults() {
            return this.defaults;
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

        public Entry withAdditionalSpell(String spellId) {
            SpellContainer container = this.spellContainer;
            if (container != null) {
                this.spellContainer = container.withAdditionalSpell(List.of(spellId));
            }
            return this;
        }

        public Entry translatedName(String name) {
            this.translatedName = name;
            return this;
        }

        public String translatedName() {
            return this.translatedName;
        }

        public Equipment.WeaponType category() {
            return this.category;
        }

        public Entry loot(Equipment.LootProperties properties) {
            this.lootProperties = properties;
            return this;
        }

        public Entry lootTheme(String theme) {
            this.lootProperties = Equipment.LootProperties.of(this.lootProperties.tier(), theme);
            return this;
        }

        public Equipment.LootProperties lootProperties() {
            return this.lootProperties;
        }
    }

    public static class CustomMaterial
    implements Tier {
        private int miningLevel = 0;
        private int durability = 0;
        private float miningSpeed = 0.0f;
        private int enchantability = 0;
        private LazyLoadedValue<Ingredient> ingredient = null;

        public static CustomMaterial matching(Tiers vanillaMaterial, Supplier<Ingredient> repairIngredient) {
            CustomMaterial material = new CustomMaterial();
            material.durability = vanillaMaterial.m_6609_();
            material.miningSpeed = vanillaMaterial.m_6624_();
            material.enchantability = vanillaMaterial.m_6601_();
            material.ingredient = new LazyLoadedValue(repairIngredient);
            material.miningLevel = vanillaMaterial.m_6604_();
            return material;
        }

        public int m_6609_() {
            return this.durability;
        }

        public float m_6624_() {
            return this.miningSpeed;
        }

        public float m_6631_() {
            return 0.0f;
        }

        public int m_6604_() {
            return this.miningLevel;
        }

        public int m_6601_() {
            return this.enchantability;
        }

        public Ingredient m_6282_() {
            return (Ingredient)this.ingredient.m_13971_();
        }
    }

    private static abstract class ItemAccessor
    extends Item {
        public ItemAccessor(Item.Properties settings) {
            super(settings);
        }

        public static UUID ATTACK_DAMAGE_MODIFIER_ID() {
            return f_41374_;
        }

        public static UUID ATTACK_SPEED_MODIFIER_ID() {
            return f_41375_;
        }
    }

    public static interface Factory {
        public Item create(Tier var1, Item.Properties var2);
    }
}

