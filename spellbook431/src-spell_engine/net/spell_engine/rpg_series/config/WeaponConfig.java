/*
 * Decompiled with CFR 0.152.
 */
package net.spell_engine.rpg_series.config;

import java.util.ArrayList;
import java.util.List;
import net.spell_engine.Platform;
import net.spell_engine.rpg_series.config.AttributeModifier;
import net.spell_engine.rpg_series.config.ConditionalAttributes;

public class WeaponConfig {
    public float attack_damage = 0.0f;
    public float attack_speed = 0.0f;
    public ArrayList<AttributeModifier> attributes = new ArrayList();
    public ConditionalAttributes conditional_attributes = null;

    public List<AttributeModifier> selectedAttributes() {
        if (this.conditional_attributes != null && this.conditional_attributes.required_mod() != null && Platform.util().isModLoaded(this.conditional_attributes.required_mod())) {
            return this.conditional_attributes.attributes();
        }
        return this.attributes;
    }

    public WeaponConfig() {
    }

    public WeaponConfig(float attack_damage, float attack_speed) {
        this.attack_damage = attack_damage;
        this.attack_speed = attack_speed;
    }

    public WeaponConfig add(AttributeModifier attribute) {
        this.attributes.add(attribute);
        return this;
    }
}

