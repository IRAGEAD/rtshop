/*
 * Decompiled with CFR 0.152.
 */
package net.spell_engine.rpg_series.config;

import java.util.List;
import net.spell_engine.rpg_series.config.AttributeModifier;

public record ConditionalAttributes(String required_mod, List<AttributeModifier> attributes) {
}

