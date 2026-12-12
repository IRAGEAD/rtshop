/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  net.minecraft.core.Holder
 *  net.minecraft.resources.ResourceLocation
 *  net.minecraft.world.entity.ai.attributes.Attribute
 *  net.minecraft.world.entity.ai.attributes.AttributeModifier
 */
package net.spell_engine.rpg_series.config;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.spell_engine.api.item.ItemAttributeModifiers;
import net.spell_engine.rpg_series.config.AttributeModifier;
import net.spell_engine.utils.AttributeModifierUtil;

public class ConfigUtil {
    public static ItemAttributeModifiers.Builder attributesComponent(ResourceLocation modifierId, List<AttributeModifier> attributesConfig) {
        ItemAttributeModifiers.Builder builder = ItemAttributeModifiers.builder();
        List<Entry> modifiers = ConfigUtil.modifiersFrom(modifierId, attributesConfig);
        for (Entry modifier : modifiers) {
            builder.add(modifier.attribute(), modifier.modifier(), ItemAttributeModifiers.Slot.ANY);
        }
        return builder;
    }

    public static List<Entry> modifiersFrom(ResourceLocation modifierId, List<AttributeModifier> attributesConfig) {
        ArrayList<Entry> modifiers = new ArrayList<Entry>();
        for (AttributeModifier modifier : attributesConfig) {
            Optional<Object> attribute;
            if (!modifier.hasAttribute()) continue;
            ResourceLocation attributeId = ResourceLocation.m_135820_((String)modifier.attribute);
            Optional<Object> optional = attribute = attributeId != null ? AttributeModifierUtil.attributeEntry(attributeId) : Optional.empty();
            if (attribute.isPresent()) {
                ResourceLocation id = modifier.id != null && !modifier.id.isEmpty() ? new ResourceLocation(modifier.id) : modifierId;
                modifiers.add(new Entry((Holder<Attribute>)((Holder)attribute.get()), AttributeModifierUtil.modifier(id, modifier.value, modifier.operation)));
                continue;
            }
            System.err.println("Failed to resolve EntityAttribute with id: `" + modifier.attribute + "` requested by: " + String.valueOf(modifierId));
        }
        return modifiers;
    }

    public record Entry(Holder<Attribute> attribute, net.minecraft.world.entity.ai.attributes.AttributeModifier modifier) {
    }
}

