/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  com.google.common.collect.Multimap
 *  net.minecraft.core.Holder
 *  net.minecraft.core.Registry
 *  net.minecraft.core.registries.BuiltInRegistries
 *  net.minecraft.resources.ResourceKey
 *  net.minecraft.resources.ResourceLocation
 *  net.minecraft.sounds.SoundEvent
 *  net.minecraft.util.LazyLoadedValue
 *  net.minecraft.world.entity.EquipmentSlot
 *  net.minecraft.world.entity.ai.attributes.Attribute
 *  net.minecraft.world.entity.ai.attributes.AttributeModifier
 *  net.minecraft.world.entity.ai.attributes.AttributeModifier$Operation
 *  net.minecraft.world.entity.ai.attributes.Attributes
 *  net.minecraft.world.item.ArmorItem
 *  net.minecraft.world.item.ArmorItem$Type
 *  net.minecraft.world.item.ArmorMaterial
 *  net.minecraft.world.item.CreativeModeTab
 *  net.minecraft.world.item.Item
 *  net.minecraft.world.item.Item$Properties
 *  net.minecraft.world.item.crafting.Ingredient
 *  net.minecraft.world.level.ItemLike
 *  org.jetbrains.annotations.Nullable
 */
package net.spell_engine.rpg_series.item;

import com.google.common.collect.Multimap;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.LazyLoadedValue;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.ItemLike;
import net.spell_engine.Platform;
import net.spell_engine.PlatformEvents;
import net.spell_engine.api.item.ItemAttributeModifiers;
import net.spell_engine.rpg_series.config.ArmorSetConfig;
import net.spell_engine.rpg_series.config.AttributeModifier;
import net.spell_engine.rpg_series.item.ConfigurableAttributes;
import net.spell_engine.rpg_series.item.Equipment;
import net.spell_engine.utils.AttributeModifierUtil;
import org.jetbrains.annotations.Nullable;

public class Armor {
    public static CustomMaterial material(ResourceLocation id, Map<ArmorItem.Type, Integer> protection, int enchantability, Holder<SoundEvent> equipSound, Supplier<Ingredient> repairIngredient, float toughness, float knockbackResistance) {
        return new CustomMaterial(id, protection, enchantability, () -> (SoundEvent)equipSound.m_203334_(), repairIngredient, toughness, knockbackResistance, 1);
    }

    public static CustomMaterial material(ResourceLocation id, Map<ArmorItem.Type, Integer> protection, int enchantability, SoundEvent equipSound, Supplier<Ingredient> repairIngredient, float toughness, float knockbackResistance) {
        return new CustomMaterial(id, protection, enchantability, () -> equipSound, repairIngredient, toughness, knockbackResistance, 1);
    }

    public static void register(Map<String, ArmorSetConfig> configs, List<Entry> entries, ResourceKey<CreativeModeTab> itemGroupKey) {
        Armor.itemsToRegister(configs, entries, itemGroupKey).forEach((id, item) -> Registry.m_122965_((Registry)BuiltInRegistries.f_257033_, (ResourceLocation)id, (Object)item));
    }

    public static Map<ResourceLocation, Item> itemsToRegister(Map<String, ArmorSetConfig> configs, List<Entry> entries, ResourceKey<CreativeModeTab> itemGroupKey) {
        LinkedHashMap<ResourceLocation, Item> items = new LinkedHashMap<ResourceLocation, Item>();
        for (Entry entry : entries) {
            ArmorSetConfig config = configs.get(entry.name());
            if (config == null) {
                config = entry.defaults();
                configs.put(entry.name(), config);
            }
            for (Object piece : entry.armorSet().pieces()) {
                ArmorItem armorPiece = (ArmorItem)piece;
                AttributeModifierUtil.setItemModifiers((Item)armorPiece, Armor.attributesFrom(config, armorPiece.m_266204_()));
            }
            items.putAll(entry.armorSet().itemsToRegister(itemGroupKey));
        }
        return items;
    }

    public static UUID slotModifierId(ArmorItem.Type slot) {
        return switch (slot) {
            default -> throw new IncompatibleClassChangeError();
            case ArmorItem.Type.BOOTS -> UUID.fromString("845DB27C-C624-495F-8C9F-6020A9A58B6B");
            case ArmorItem.Type.LEGGINGS -> UUID.fromString("D8499B04-0E66-4726-AB29-64469D734E0D");
            case ArmorItem.Type.CHESTPLATE -> UUID.fromString("9F3D476D-C118-4544-8365-64846904B48E");
            case ArmorItem.Type.HELMET -> UUID.fromString("2AD3F246-FEE1-4E67-B886-69FD380BB150");
        };
    }

    private static ItemAttributeModifiers attributesFrom(ArmorSetConfig config, ArmorItem.Type slot) {
        ArmorSetConfig.Piece piece = null;
        UUID modifierId = Armor.slotModifierId(slot);
        String modifierName = "Armor modifier";
        switch (slot) {
            case BOOTS: {
                piece = config.feet;
                break;
            }
            case LEGGINGS: {
                piece = config.legs;
                break;
            }
            case CHESTPLATE: {
                piece = config.chest;
                break;
            }
            case HELMET: {
                piece = config.head;
            }
        }
        ItemAttributeModifiers.Builder builder = ItemAttributeModifiers.builder();
        ItemAttributeModifiers.Slot attributeModifierSlot = ItemAttributeModifiers.Slot.forEquipmentSlot(slot.m_266308_());
        if (config.armor_toughness != 0.0f) {
            builder.add(Attributes.f_22285_, new net.minecraft.world.entity.ai.attributes.AttributeModifier(modifierId, modifierName, (double)config.armor_toughness, AttributeModifier.Operation.ADDITION), attributeModifierSlot);
        }
        if (config.knockback_resistance != 0.0f) {
            builder.add(Attributes.f_22278_, new net.minecraft.world.entity.ai.attributes.AttributeModifier(modifierId, modifierName, (double)config.knockback_resistance, AttributeModifier.Operation.ADDITION), attributeModifierSlot);
        }
        if (piece.armor != 0) {
            builder.add(Attributes.f_22284_, new net.minecraft.world.entity.ai.attributes.AttributeModifier(modifierId, modifierName, (double)piece.armor, AttributeModifier.Operation.ADDITION), attributeModifierSlot);
        }
        for (AttributeModifier attribute : piece.selectedAttributes()) {
            try {
                ResourceLocation attributeId = new ResourceLocation(attribute.attribute);
                Holder<Attribute> entityAttribute = AttributeModifierUtil.attributeEntry(attributeId).orElseThrow(() -> new IllegalArgumentException("Unknown attribute: " + String.valueOf(attributeId)));
                builder.add(entityAttribute, new net.minecraft.world.entity.ai.attributes.AttributeModifier(modifierId, modifierName, (double)attribute.value, attribute.operation), attributeModifierSlot);
            }
            catch (Exception e) {
                System.err.println("Failed to add item attribute modifier: " + e.getMessage());
            }
        }
        return builder.build();
    }

    public static class CustomMaterial
    implements ArmorMaterial {
        private static final EnumMap<ArmorItem.Type, Integer> BASE_DURABILITY = new EnumMap<ArmorItem.Type, Integer>(Map.of(ArmorItem.Type.BOOTS, 13, ArmorItem.Type.LEGGINGS, 15, ArmorItem.Type.CHESTPLATE, 16, ArmorItem.Type.HELMET, 11));
        public final ResourceLocation id;
        private final int durabilityMultiplier;
        private final int enchantability;
        private final Supplier<SoundEvent> equipSound;
        private final LazyLoadedValue<Ingredient> repairIngredient;
        private final EnumMap<ArmorItem.Type, Integer> protection;
        private final float toughness;
        private final float knockbackResistance;

        public CustomMaterial(ResourceLocation id, Map<ArmorItem.Type, Integer> protection, int enchantability, Supplier<SoundEvent> equipSound, Supplier<Ingredient> repairIngredient, float toughness, float knockbackResistance, int durabilityMultiplier) {
            this.id = id;
            this.protection = new EnumMap(ArmorItem.Type.class);
            for (ArmorItem.Type type : ArmorItem.Type.values()) {
                this.protection.put(type, protection.getOrDefault(type, 0));
            }
            this.enchantability = enchantability;
            this.equipSound = equipSound;
            this.repairIngredient = new LazyLoadedValue(repairIngredient);
            this.toughness = toughness;
            this.knockbackResistance = knockbackResistance;
            this.durabilityMultiplier = durabilityMultiplier;
        }

        public int m_266425_(ArmorItem.Type type) {
            return BASE_DURABILITY.get(type) * this.durabilityMultiplier;
        }

        public int m_7366_(ArmorItem.Type type) {
            return this.protection.get(type);
        }

        public int m_6646_() {
            return this.enchantability;
        }

        public SoundEvent m_7344_() {
            return this.equipSound.get();
        }

        public Ingredient m_6230_() {
            return (Ingredient)this.repairIngredient.m_13971_();
        }

        public String m_6082_() {
            return Platform.Forge ? this.id.toString() : this.id.m_135815_();
        }

        public float m_6651_() {
            return this.toughness;
        }

        public float m_6649_() {
            return this.knockbackResistance;
        }
    }

    public record Entry(ArmorMaterial material, Set armorSet, ArmorSetConfig defaults, Equipment.LootProperties lootProperties) {
        public static Entry create(ArmorMaterial material, ResourceLocation id, int durability, Set.ItemFactory factory, ArmorSetConfig defaults) {
            return Entry.create(material, id, durability, factory, defaults, Equipment.LootProperties.EMPTY);
        }

        public static Entry create(ArmorMaterial material, ResourceLocation id, int durability, Set.ItemFactory factory, ArmorSetConfig defaults, Equipment.LootProperties lootProperties) {
            return Entry.create(material, id, durability, factory, defaults, lootProperties, null);
        }

        public static Entry create(ArmorMaterial material, ResourceLocation id, int durability, Set.ItemFactory factory, ArmorSetConfig defaults, Equipment.LootProperties lootProperties, @Nullable ItemSettingsTweaker settingsTweaker) {
            int tier;
            Item.Properties helmetSettings = new Item.Properties().m_41503_(Entry.maxDamage(ArmorItem.Type.HELMET, durability));
            Item.Properties chestplateSettings = new Item.Properties().m_41503_(Entry.maxDamage(ArmorItem.Type.CHESTPLATE, durability));
            Item.Properties leggingsSettings = new Item.Properties().m_41503_(Entry.maxDamage(ArmorItem.Type.LEGGINGS, durability));
            Item.Properties bootsSettings = new Item.Properties().m_41503_(Entry.maxDamage(ArmorItem.Type.BOOTS, durability));
            if (settingsTweaker != null) {
                settingsTweaker.helmet.accept(helmetSettings);
                settingsTweaker.chestplate.accept(chestplateSettings);
                settingsTweaker.leggings.accept(leggingsSettings);
                settingsTweaker.boots.accept(bootsSettings);
            }
            if ((tier = lootProperties.tier()) >= 3) {
                helmetSettings.m_41486_();
                chestplateSettings.m_41486_();
                leggingsSettings.m_41486_();
                bootsSettings.m_41486_();
            }
            Set set = new Set(id.m_135827_(), id.m_135815_(), factory.create(material, ArmorItem.Type.HELMET, helmetSettings), factory.create(material, ArmorItem.Type.CHESTPLATE, chestplateSettings), factory.create(material, ArmorItem.Type.LEGGINGS, leggingsSettings), factory.create(material, ArmorItem.Type.BOOTS, bootsSettings));
            return new Entry(material, set, defaults, lootProperties);
        }

        public static int maxDamage(ArmorItem.Type type, int durabilityMultiplier) {
            return CustomMaterial.BASE_DURABILITY.get(type) * durabilityMultiplier;
        }

        public Entry translatedName(String headName, String chestName, String legsName, String feetName) {
            this.armorSet.translate(headName, chestName, legsName, feetName);
            return this;
        }

        public String name() {
            return this.armorSet.name;
        }

        public <T extends ArmorItem> Entry bundle(Function<ArmorMaterial, Set<T>> factory) {
            Set<T> armorSet = factory.apply(this.material);
            return new Entry(this.material, armorSet, this.defaults, this.lootProperties);
        }

        public <T extends ArmorItem> Entry put(ArrayList<Entry> list) {
            list.add(this);
            return this;
        }
    }

    public static class Set<A extends ArmorItem> {
        public final String namespace;
        public final String name;
        public final A head;
        public final A chest;
        public final A legs;
        public final A feet;
        public String headTranslation;
        public String chestTranslation;
        public String legsTranslation;
        public String feetTranslation = "";

        public Set(String namespace, String name, A head, A chest, A legs, A feet) {
            this.namespace = namespace;
            this.name = name;
            this.head = head;
            this.chest = chest;
            this.legs = legs;
            this.feet = feet;
        }

        public List<A> pieces() {
            return Stream.of(this.head, this.chest, this.legs, this.feet).filter(Objects::nonNull).collect(Collectors.toList());
        }

        public ResourceLocation idOf(ArmorItem piece) {
            String name = this.name + "_" + piece.m_40402_().m_20751_();
            return new ResourceLocation(this.namespace, name);
        }

        public List<String> idStrings() {
            return this.pieces().stream().map(piece -> this.idOf((ArmorItem)piece).toString()).toList();
        }

        public List<ResourceLocation> pieceIds() {
            return this.pieces().stream().map(this::idOf).toList();
        }

        public Set<A> translate(String headName, String chestName, String legsName, String feetName) {
            this.headTranslation = headName;
            this.chestTranslation = chestName;
            this.legsTranslation = legsName;
            this.feetTranslation = feetName;
            return this;
        }

        public void register(ResourceKey<CreativeModeTab> itemGroupKey) {
            this.itemsToRegister(itemGroupKey).forEach((id, item) -> Registry.m_122965_((Registry)BuiltInRegistries.f_257033_, (ResourceLocation)id, (Object)item));
        }

        public Map<ResourceLocation, Item> itemsToRegister(ResourceKey<CreativeModeTab> itemGroupKey) {
            LinkedHashMap<ResourceLocation, Item> items = new LinkedHashMap<ResourceLocation, Item>();
            for (ArmorItem piece : this.pieces()) {
                items.put(this.idOf(piece), (Item)piece);
            }
            PlatformEvents.onItemGroupModify(itemGroupKey, (content, context) -> {
                for (ArmorItem piece : this.pieces()) {
                    content.m_246326_((ItemLike)piece);
                }
            });
            return items;
        }

        public static interface ItemFactory<T extends ArmorItem> {
            public T create(ArmorMaterial var1, ArmorItem.Type var2, Item.Properties var3);
        }
    }

    public record ItemSettingsTweaker(Consumer<Item.Properties> helmet, Consumer<Item.Properties> chestplate, Consumer<Item.Properties> leggings, Consumer<Item.Properties> boots) {
        public static ItemSettingsTweaker standard(Consumer<Item.Properties> consumer) {
            return new ItemSettingsTweaker(consumer, consumer, consumer, consumer);
        }
    }

    public static class CustomItem
    extends ArmorItem
    implements ConfigurableAttributes {
        private ItemAttributeModifiers attributeModifiers = ItemAttributeModifiers.DEFAULT;
        public final ArmorMaterial customMaterial;

        public CustomItem(ArmorMaterial material, ArmorItem.Type slot, Item.Properties settings) {
            super(material, slot, settings);
            this.customMaterial = material;
        }

        @Override
        public void setAttributes(ItemAttributeModifiers attributeModifiers) {
            this.attributeModifiers = attributeModifiers;
        }

        public ItemAttributeModifiers getConfiguredAttributeModifiers() {
            return this.attributeModifiers;
        }

        public Multimap<Attribute, net.minecraft.world.entity.ai.attributes.AttributeModifier> m_7167_(EquipmentSlot slot) {
            if (slot == this.m_40402_()) {
                return this.attributeModifiers.forSlot(slot);
            }
            return super.m_7167_(slot);
        }

        public ResourceLocation getFirstLayerId() {
            ArmorMaterial armorMaterial = this.customMaterial;
            if (armorMaterial instanceof CustomMaterial) {
                CustomMaterial custom = (CustomMaterial)armorMaterial;
                return custom.id;
            }
            return ResourceLocation.m_135820_((String)this.customMaterial.m_6082_()) != null ? new ResourceLocation(this.customMaterial.m_6082_()) : new ResourceLocation("minecraft", this.customMaterial.m_6082_());
        }
    }
}

