/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  net.minecraft.core.Holder
 *  net.minecraft.resources.ResourceLocation
 *  net.minecraft.sounds.SoundEvent
 *  net.minecraft.world.entity.ai.attributes.AttributeModifier$Operation
 *  net.minecraft.world.item.crafting.Ingredient
 */
package net.spell_engine.rpg_series.item;

import java.util.List;
import java.util.function.Supplier;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.item.crafting.Ingredient;
import net.spell_engine.rpg_series.config.AttributeModifier;
import net.spell_engine.rpg_series.item.Equipment;
import net.spell_engine.rpg_series.item.Shield;

public class Shields {
    private static final String GENERIC_ARMOR_TOUGHNESS = "minecraft:generic.armor_toughness";
    private static final String GENERIC_MAX_HEALTH = "generic.max_health";

    public static Shield.Entry create(String namespace, String name, Equipment.Tier tier, Supplier<Ingredient> repairIngredient, List<AttributeModifier> attributes, Holder<SoundEvent> equipSound) {
        ResourceLocation id = new ResourceLocation(namespace, name);
        Shield.Entry entry = new Shield.Entry(id, tier, attributes, repairIngredient, equipSound);
        entry.lootProperties = tier == Equipment.Tier.GOLDEN ? Equipment.LootProperties.of("golden_weapon") : Equipment.LootProperties.of(tier.getNumber());
        return entry;
    }

    public static Shield.Entry createStandard(String namespace, String name, Equipment.Tier tier, Supplier<Ingredient> repairIngredient, Holder<SoundEvent> equipSound) {
        return Shields.create(namespace, name, tier, repairIngredient, Shields.standardAttributes(tier), equipSound);
    }

    public static List<AttributeModifier> standardAttributes(Equipment.Tier tier) {
        return switch (tier) {
            default -> throw new IncompatibleClassChangeError();
            case Equipment.Tier.WOODEN, Equipment.Tier.TIER_0, Equipment.Tier.GOLDEN -> List.of();
            case Equipment.Tier.TIER_1, Equipment.Tier.TIER_2 -> List.of(new AttributeModifier(GENERIC_ARMOR_TOUGHNESS, 1.0f, AttributeModifier.Operation.ADDITION), new AttributeModifier(GENERIC_MAX_HEALTH, 2.0f, AttributeModifier.Operation.ADDITION));
            case Equipment.Tier.TIER_3 -> List.of(new AttributeModifier(GENERIC_ARMOR_TOUGHNESS, 1.0f, AttributeModifier.Operation.ADDITION), new AttributeModifier(GENERIC_MAX_HEALTH, 4.0f, AttributeModifier.Operation.ADDITION));
            case Equipment.Tier.TIER_4, Equipment.Tier.TIER_5 -> List.of(new AttributeModifier(GENERIC_ARMOR_TOUGHNESS, 1.0f, AttributeModifier.Operation.ADDITION), new AttributeModifier(GENERIC_MAX_HEALTH, 6.0f, AttributeModifier.Operation.ADDITION));
        };
    }

    public static AttributeModifier toughness(float value) {
        return new AttributeModifier(GENERIC_ARMOR_TOUGHNESS, value, AttributeModifier.Operation.ADDITION);
    }

    public static AttributeModifier health(float value) {
        return new AttributeModifier(GENERIC_MAX_HEALTH, value, AttributeModifier.Operation.ADDITION);
    }
}

