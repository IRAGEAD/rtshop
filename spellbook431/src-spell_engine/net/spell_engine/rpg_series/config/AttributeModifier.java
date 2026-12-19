/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  net.minecraft.resources.ResourceLocation
 *  net.minecraft.world.entity.ai.attributes.AttributeModifier$Operation
 *  org.jetbrains.annotations.Nullable
 */
package net.spell_engine.rpg_series.config;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import org.jetbrains.annotations.Nullable;

public class AttributeModifier {
    public static final AttributeModifier EMPTY = new AttributeModifier();
    @Nullable
    public String id;
    public String attribute = "";
    public float value = 0.0f;
    public AttributeModifier.Operation operation = AttributeModifier.Operation.ADDITION;

    public AttributeModifier() {
    }

    public AttributeModifier(ResourceLocation attribute, float value, AttributeModifier.Operation operation) {
        this(attribute.toString(), value, operation);
    }

    public AttributeModifier(String attribute, float value, AttributeModifier.Operation operation) {
        this.attribute = attribute;
        this.value = value;
        this.operation = operation;
    }

    public boolean hasAttribute() {
        return this.attribute != null && !this.attribute.isBlank();
    }

    public static AttributeModifier bonus(ResourceLocation attributeId, float value) {
        return new AttributeModifier(attributeId.toString(), value, AttributeModifier.Operation.ADDITION);
    }

    public static AttributeModifier multiply(ResourceLocation attributeId, float value) {
        return new AttributeModifier(attributeId.toString(), value, AttributeModifier.Operation.MULTIPLY_BASE);
    }

    public static ArrayList<AttributeModifier> bonuses(List<ResourceLocation> attributeIds, float value) {
        ArrayList<AttributeModifier> spellAttributes = new ArrayList<AttributeModifier>();
        for (ResourceLocation attributeId : attributeIds) {
            spellAttributes.add(new AttributeModifier(attributeId.toString(), value, AttributeModifier.Operation.ADDITION));
        }
        return spellAttributes;
    }
}

