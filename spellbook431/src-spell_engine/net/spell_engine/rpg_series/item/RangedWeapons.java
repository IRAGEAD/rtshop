/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  net.fabric_extras.ranged_weapon.api.CustomBow
 *  net.fabric_extras.ranged_weapon.api.CustomCrossbow
 *  net.fabric_extras.ranged_weapon.api.RangedConfig
 *  net.minecraft.resources.ResourceLocation
 *  net.minecraft.world.item.crafting.Ingredient
 */
package net.spell_engine.rpg_series.item;

import java.util.EnumMap;
import java.util.Map;
import java.util.function.Supplier;
import net.fabric_extras.ranged_weapon.api.CustomBow;
import net.fabric_extras.ranged_weapon.api.CustomCrossbow;
import net.fabric_extras.ranged_weapon.api.RangedConfig;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.crafting.Ingredient;
import net.spell_engine.rpg_series.item.Equipment;
import net.spell_engine.rpg_series.item.RangedWeapon;

public class RangedWeapons {
    private static final Map<Equipment.WeaponType, DamageMap> DAMAGE_MAPS = new EnumMap<Equipment.WeaponType, DamageMap>(Equipment.WeaponType.class);
    private static final Map<Equipment.WeaponType, String> WEAPON_ATTRIBUTES = new EnumMap<Equipment.WeaponType, String>(Equipment.WeaponType.class);
    private static final float PULL_TIME_SHORT_BOW = -0.2f;
    private static final float PULL_TIME_LONG_BOW = 0.5f;
    private static final float PULL_TIME_RAPID_CROSSBOW = 0.0f;
    private static final float PULL_TIME_HEAVY_CROSSBOW = 0.75f;
    private static final float VELOCITY_SHORT_BOW = 0.0f;
    private static final float VELOCITY_LONG_BOW = 0.75f;
    private static final float VELOCITY_RAPID_CROSSBOW = 0.0f;
    private static final float VELOCITY_HEAVY_CROSSBOW = 0.5f;
    public static final RangedWeapon.RangedFactory BOW_FACTORY;
    public static final RangedWeapon.RangedFactory CROSSBOW_FACTORY;

    public static RangedWeapon.Entry create(String namespace, String name, Equipment.WeaponType weaponType, Equipment.Tier tier, Supplier<Ingredient> repairIngredient, float pullTime, float velocity, RangedWeapon.RangedFactory factory) {
        DamageMap damageMap = DAMAGE_MAPS.get((Object)weaponType);
        if (damageMap == null) {
            throw new IllegalArgumentException("No damage map configured for weapon type: " + String.valueOf((Object)weaponType));
        }
        Float damage = damageMap.get(tier);
        if (damage == null) {
            throw new IllegalArgumentException("Tier " + String.valueOf((Object)tier) + " not available for weapon type: " + String.valueOf((Object)weaponType));
        }
        RangedConfig config = RangedWeapons.rangedConfig(weaponType, damage.floatValue(), pullTime, velocity);
        ResourceLocation id = new ResourceLocation(namespace, name);
        RangedWeapon.Entry entry = new RangedWeapon.Entry(id, tier, factory, config, repairIngredient, weaponType);
        entry.weaponAttributesPreset = WEAPON_ATTRIBUTES.getOrDefault((Object)weaponType, "");
        return entry;
    }

    public static RangedConfig rangedConfig(Equipment.WeaponType weaponType, float damage, float pullTimeOffsetSeconds, float velocityBonus) {
        return new RangedConfig(damage, pullTimeOffsetSeconds, velocityBonus);
    }

    public static RangedWeapon.Entry shortBow(String namespace, String name, Equipment.Tier tier, Supplier<Ingredient> repairIngredient) {
        return RangedWeapons.create(namespace, name, Equipment.WeaponType.SHORT_BOW, tier, repairIngredient, -0.2f, 0.0f, BOW_FACTORY);
    }

    public static RangedWeapon.Entry longBow(String namespace, String name, Equipment.Tier tier, Supplier<Ingredient> repairIngredient) {
        return RangedWeapons.create(namespace, name, Equipment.WeaponType.LONG_BOW, tier, repairIngredient, 0.5f, 0.75f, BOW_FACTORY);
    }

    public static RangedWeapon.Entry rapidCrossbow(String namespace, String name, Equipment.Tier tier, Supplier<Ingredient> repairIngredient) {
        return RangedWeapons.create(namespace, name, Equipment.WeaponType.RAPID_CROSSBOW, tier, repairIngredient, 0.0f, 0.0f, CROSSBOW_FACTORY);
    }

    public static RangedWeapon.Entry heavyCrossbow(String namespace, String name, Equipment.Tier tier, Supplier<Ingredient> repairIngredient) {
        return RangedWeapons.create(namespace, name, Equipment.WeaponType.HEAVY_CROSSBOW, tier, repairIngredient, 0.75f, 0.5f, CROSSBOW_FACTORY);
    }

    static {
        DAMAGE_MAPS.put(Equipment.WeaponType.SHORT_BOW, DamageMap.builder().wooden(6.0f).t0(7.0f).t1(7.5f).t2(8.0f).t3(9.0f).t4(10.0f).t5(10.0f).golden(6.5f).build());
        DAMAGE_MAPS.put(Equipment.WeaponType.LONG_BOW, DamageMap.builder().wooden(6.0f).t0(7.0f).t1(8.0f).t2(10.0f).t3(12.0f).t4(13.5f).t5(13.5f).golden(7.0f).build());
        DAMAGE_MAPS.put(Equipment.WeaponType.RAPID_CROSSBOW, DamageMap.builder().t1(7.5f).t2(8.5f).t3(9.5f).t4(10.5f).t5(10.5f).golden(6.0f).build());
        DAMAGE_MAPS.put(Equipment.WeaponType.HEAVY_CROSSBOW, DamageMap.builder().t1(11.0f).t2(13.0f).t3(15.0f).t4(17.0f).t5(17.0f).golden(9.0f).build());
        WEAPON_ATTRIBUTES.put(Equipment.WeaponType.LONG_BOW, "bow_two_handed_heavy");
        WEAPON_ATTRIBUTES.put(Equipment.WeaponType.HEAVY_CROSSBOW, "crossbow_two_handed_heavy");
        BOW_FACTORY = (settings, config, repairIngredient) -> new CustomBow(settings, config, repairIngredient);
        CROSSBOW_FACTORY = (settings, config, repairIngredient) -> new CustomCrossbow(settings, config, repairIngredient);
    }

    private static class DamageMap {
        private final Map<Equipment.Tier, Float> values = new EnumMap<Equipment.Tier, Float>(Equipment.Tier.class);

        private DamageMap() {
        }

        static Builder builder() {
            return new Builder();
        }

        Float get(Equipment.Tier tier) {
            return this.values.get((Object)tier);
        }

        static class Builder {
            private final Map<Equipment.Tier, Float> values = new EnumMap<Equipment.Tier, Float>(Equipment.Tier.class);

            Builder() {
            }

            Builder wooden(float damage) {
                this.values.put(Equipment.Tier.WOODEN, Float.valueOf(damage));
                return this;
            }

            Builder t0(float damage) {
                this.values.put(Equipment.Tier.TIER_0, Float.valueOf(damage));
                return this;
            }

            Builder t1(float damage) {
                this.values.put(Equipment.Tier.TIER_1, Float.valueOf(damage));
                return this;
            }

            Builder t2(float damage) {
                this.values.put(Equipment.Tier.TIER_2, Float.valueOf(damage));
                return this;
            }

            Builder t3(float damage) {
                this.values.put(Equipment.Tier.TIER_3, Float.valueOf(damage));
                return this;
            }

            Builder t4(float damage) {
                this.values.put(Equipment.Tier.TIER_4, Float.valueOf(damage));
                return this;
            }

            Builder t5(float damage) {
                this.values.put(Equipment.Tier.TIER_5, Float.valueOf(damage));
                return this;
            }

            Builder golden(float damage) {
                this.values.put(Equipment.Tier.GOLDEN, Float.valueOf(damage));
                return this;
            }

            DamageMap build() {
                DamageMap map = new DamageMap();
                map.values.putAll(this.values);
                return map;
            }
        }
    }
}

