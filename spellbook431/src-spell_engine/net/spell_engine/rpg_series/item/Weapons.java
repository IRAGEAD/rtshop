/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  net.minecraft.resources.ResourceLocation
 *  net.minecraft.world.item.crafting.Ingredient
 *  net.spell_power.api.SpellSchools
 */
package net.spell_engine.rpg_series.item;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.crafting.Ingredient;
import net.spell_engine.api.item.weapon.SpellSwordItem;
import net.spell_engine.api.item.weapon.SpellWeaponItem;
import net.spell_engine.api.item.weapon.StaffItem;
import net.spell_engine.api.spell.container.SpellContainer;
import net.spell_engine.api.spell.container.SpellContainers;
import net.spell_engine.rpg_series.config.AttributeModifier;
import net.spell_engine.rpg_series.config.WeaponConfig;
import net.spell_engine.rpg_series.datagen.WeaponSkills;
import net.spell_engine.rpg_series.item.Equipment;
import net.spell_engine.rpg_series.item.Weapon;
import net.spell_power.api.SpellSchools;

public class Weapons {
    private static final Map<Equipment.WeaponType, DamageMap> DAMAGE_MAPS = new EnumMap<Equipment.WeaponType, DamageMap>(Equipment.WeaponType.class);
    private static final Map<Equipment.WeaponType, Float> ATTACK_SPEEDS = new EnumMap<Equipment.WeaponType, Float>(Equipment.WeaponType.class);
    private static final Map<Equipment.WeaponType, SpellPowerMap> SPELL_POWER_MAPS = new EnumMap<Equipment.WeaponType, SpellPowerMap>(Equipment.WeaponType.class);
    private static final Map<Equipment.WeaponType, String> WEAPON_ATTRIBUTES = new EnumMap<Equipment.WeaponType, String>(Equipment.WeaponType.class);
    public static final SpellContainer SWORD_CONTAINER;
    public static final SpellContainer CLAYMORE_CONTAINER;
    public static final SpellContainer MACE_CONTAINER;
    public static final SpellContainer HAMMER_CONTAINER;
    public static final SpellContainer AXE_CONTAINER;
    public static final SpellContainer DOUBLE_AXE_CONTAINER;
    public static final SpellContainer SPEAR_CONTAINER;
    public static final SpellContainer DAGGER_CONTAINER;
    public static final SpellContainer SICKLE_CONTAINER;
    public static final SpellContainer GLAIVE_CONTAINER;

    public static Weapon.Entry create(String namespace, String name, Equipment.WeaponType weaponType, Equipment.Tier tier, Supplier<Ingredient> repairIngredient) {
        DamageMap damageMap = DAMAGE_MAPS.get((Object)weaponType);
        if (damageMap == null) {
            throw new IllegalArgumentException("No damage map configured for weapon type: " + String.valueOf((Object)weaponType));
        }
        Float damage = damageMap.get(tier);
        if (damage == null) {
            throw new IllegalArgumentException("Tier " + String.valueOf((Object)tier) + " not available for weapon type: " + String.valueOf((Object)weaponType));
        }
        Float attackSpeed = ATTACK_SPEEDS.get((Object)weaponType);
        if (attackSpeed == null) {
            throw new IllegalArgumentException("No attack speed configured for weapon type: " + String.valueOf((Object)weaponType));
        }
        Weapon.CustomMaterial material = Weapon.CustomMaterial.matching(tier.getVanillaMaterial(), repairIngredient);
        WeaponConfig config = new WeaponConfig(damage.floatValue(), attackSpeed.floatValue());
        Weapon.Factory factory = Weapons.getFactory(weaponType);
        Weapon.Entry entry = new Weapon.Entry(namespace, name, material, factory, config, weaponType);
        entry.weaponAttributesPreset = WEAPON_ATTRIBUTES.getOrDefault((Object)weaponType, "");
        if (tier == Equipment.Tier.GOLDEN) {
            entry.loot(Equipment.LootProperties.of("golden_weapon"));
        } else {
            entry.loot(Equipment.LootProperties.of(tier.getNumber()));
        }
        return entry;
    }

    public static Weapon.Entry sword(String namespace, String name, Equipment.Tier tier, Supplier<Ingredient> repairIngredient) {
        return Weapons.create(namespace, name, Equipment.WeaponType.SWORD, tier, repairIngredient);
    }

    public static Weapon.Entry swordWithSkill(String namespace, String name, Equipment.Tier tier, Supplier<Ingredient> repairIngredient) {
        Weapon.Entry entry = Weapons.sword(namespace, name, tier, repairIngredient);
        return entry.spellContainer(SWORD_CONTAINER);
    }

    public static Weapon.Entry claymore(String namespace, String name, Equipment.Tier tier, Supplier<Ingredient> repairIngredient) {
        return Weapons.create(namespace, name, Equipment.WeaponType.CLAYMORE, tier, repairIngredient);
    }

    public static Weapon.Entry claymoreWithSkill(String namespace, String name, Equipment.Tier tier, Supplier<Ingredient> repairIngredient) {
        Weapon.Entry entry = Weapons.claymore(namespace, name, tier, repairIngredient);
        return entry.spellContainer(CLAYMORE_CONTAINER);
    }

    public static Weapon.Entry mace(String namespace, String name, Equipment.Tier tier, Supplier<Ingredient> repairIngredient) {
        return Weapons.create(namespace, name, Equipment.WeaponType.MACE, tier, repairIngredient);
    }

    public static Weapon.Entry maceWithSkill(String namespace, String name, Equipment.Tier tier, Supplier<Ingredient> repairIngredient) {
        Weapon.Entry entry = Weapons.mace(namespace, name, tier, repairIngredient);
        return entry.spellContainer(MACE_CONTAINER);
    }

    public static Weapon.Entry hammer(String namespace, String name, Equipment.Tier tier, Supplier<Ingredient> repairIngredient) {
        return Weapons.create(namespace, name, Equipment.WeaponType.HAMMER, tier, repairIngredient);
    }

    public static Weapon.Entry hammerWithSkill(String namespace, String name, Equipment.Tier tier, Supplier<Ingredient> repairIngredient) {
        Weapon.Entry entry = Weapons.hammer(namespace, name, tier, repairIngredient);
        return entry.spellContainer(HAMMER_CONTAINER);
    }

    public static Weapon.Entry doubleAxe(String namespace, String name, Equipment.Tier tier, Supplier<Ingredient> repairIngredient) {
        return Weapons.create(namespace, name, Equipment.WeaponType.DOUBLE_AXE, tier, repairIngredient);
    }

    public static Weapon.Entry doubleAxeWithSkill(String namespace, String name, Equipment.Tier tier, Supplier<Ingredient> repairIngredient) {
        Weapon.Entry entry = Weapons.doubleAxe(namespace, name, tier, repairIngredient);
        return entry.spellContainer(DOUBLE_AXE_CONTAINER);
    }

    public static Weapon.Entry spear(String namespace, String name, Equipment.Tier tier, Supplier<Ingredient> repairIngredient) {
        return Weapons.create(namespace, name, Equipment.WeaponType.SPEAR, tier, repairIngredient);
    }

    public static Weapon.Entry spearWithSkill(String namespace, String name, Equipment.Tier tier, Supplier<Ingredient> repairIngredient) {
        Weapon.Entry entry = Weapons.spear(namespace, name, tier, repairIngredient);
        return entry.spellContainer(SPEAR_CONTAINER);
    }

    public static Weapon.Entry dagger(String namespace, String name, Equipment.Tier tier, Supplier<Ingredient> repairIngredient) {
        return Weapons.create(namespace, name, Equipment.WeaponType.DAGGER, tier, repairIngredient);
    }

    public static Weapon.Entry daggerWithSkill(String namespace, String name, Equipment.Tier tier, Supplier<Ingredient> repairIngredient) {
        Weapon.Entry entry = Weapons.dagger(namespace, name, tier, repairIngredient);
        return entry.spellContainer(DAGGER_CONTAINER);
    }

    public static Weapon.Entry sickle(String namespace, String name, Equipment.Tier tier, Supplier<Ingredient> repairIngredient) {
        return Weapons.create(namespace, name, Equipment.WeaponType.SICKLE, tier, repairIngredient);
    }

    public static Weapon.Entry sickleWithSkill(String namespace, String name, Equipment.Tier tier, Supplier<Ingredient> repairIngredient) {
        Weapon.Entry entry = Weapons.sickle(namespace, name, tier, repairIngredient);
        return entry.spellContainer(SICKLE_CONTAINER);
    }

    public static Weapon.Entry glaive(String namespace, String name, Equipment.Tier tier, Supplier<Ingredient> repairIngredient) {
        return Weapons.create(namespace, name, Equipment.WeaponType.GLAIVE, tier, repairIngredient);
    }

    public static Weapon.Entry glaiveWithSkill(String namespace, String name, Equipment.Tier tier, Supplier<Ingredient> repairIngredient) {
        Weapon.Entry entry = Weapons.glaive(namespace, name, tier, repairIngredient);
        return entry.spellContainer(GLAIVE_CONTAINER);
    }

    public static Weapon.Entry damageWand(String namespace, String name, Equipment.Tier tier, Supplier<Ingredient> repairIngredient, List<ResourceLocation> spellSchools) {
        Weapon.Entry entry = Weapons.create(namespace, name, Equipment.WeaponType.DAMAGE_WAND, tier, repairIngredient);
        Weapons.applySpellPower(entry, Equipment.WeaponType.DAMAGE_WAND, tier, spellSchools);
        return entry;
    }

    public static Weapon.Entry damageStaff(String namespace, String name, Equipment.Tier tier, Supplier<Ingredient> repairIngredient, List<ResourceLocation> spellSchools) {
        Weapon.Entry entry = Weapons.create(namespace, name, Equipment.WeaponType.DAMAGE_STAFF, tier, repairIngredient);
        Weapons.applySpellPower(entry, Equipment.WeaponType.DAMAGE_STAFF, tier, spellSchools);
        return entry;
    }

    public static Weapon.Entry healingWand(String namespace, String name, Equipment.Tier tier, Supplier<Ingredient> repairIngredient) {
        Weapon.Entry entry = Weapons.create(namespace, name, Equipment.WeaponType.HEALING_WAND, tier, repairIngredient);
        Weapons.applySpellPower(entry, Equipment.WeaponType.HEALING_WAND, tier, List.of(SpellSchools.HEALING.id));
        return entry;
    }

    public static Weapon.Entry healingStaff(String namespace, String name, Equipment.Tier tier, Supplier<Ingredient> repairIngredient) {
        Weapon.Entry entry = Weapons.create(namespace, name, Equipment.WeaponType.HEALING_STAFF, tier, repairIngredient);
        Weapons.applySpellPower(entry, Equipment.WeaponType.HEALING_STAFF, tier, List.of(SpellSchools.HEALING.id));
        return entry;
    }

    public static Weapon.Entry healingStaff(String namespace, String name, Equipment.Tier tier, Supplier<Ingredient> repairIngredient, List<ResourceLocation> spellSchools) {
        Weapon.Entry entry = Weapons.create(namespace, name, Equipment.WeaponType.HEALING_STAFF, tier, repairIngredient);
        Weapons.applySpellPower(entry, Equipment.WeaponType.HEALING_STAFF, tier, spellSchools);
        return entry;
    }

    public static Weapon.Factory getFactory(Equipment.WeaponType weaponType) {
        return switch (weaponType) {
            default -> throw new IncompatibleClassChangeError();
            case Equipment.WeaponType.DAMAGE_STAFF, Equipment.WeaponType.HEALING_STAFF, Equipment.WeaponType.DAMAGE_WAND, Equipment.WeaponType.HEALING_WAND -> StaffItem::new;
            case Equipment.WeaponType.CLAYMORE, Equipment.WeaponType.DAGGER, Equipment.WeaponType.SICKLE, Equipment.WeaponType.DOUBLE_AXE, Equipment.WeaponType.GLAIVE, Equipment.WeaponType.SWORD, Equipment.WeaponType.SPELL_BLADE, Equipment.WeaponType.SPELL_SCYTHE -> SpellSwordItem::new;
            case Equipment.WeaponType.HAMMER, Equipment.WeaponType.MACE, Equipment.WeaponType.SPEAR -> SpellWeaponItem::new;
            case Equipment.WeaponType.SHIELD, Equipment.WeaponType.SHORT_BOW, Equipment.WeaponType.LONG_BOW, Equipment.WeaponType.RAPID_CROSSBOW, Equipment.WeaponType.HEAVY_CROSSBOW -> throw new IllegalArgumentException("Type not supported for weapon creation");
        };
    }

    private static void applySpellPower(Weapon.Entry entry, Equipment.WeaponType weaponType, Equipment.Tier tier, List<ResourceLocation> spellAttributes) {
        SpellPowerMap spellPowerMap = SPELL_POWER_MAPS.get((Object)weaponType);
        if (spellPowerMap == null) {
            return;
        }
        Float spellPower = spellPowerMap.get(tier);
        if (spellPower == null) {
            return;
        }
        for (ResourceLocation attributeId : spellAttributes) {
            entry.attribute(AttributeModifier.bonus(attributeId, spellPower.floatValue()));
        }
    }

    static {
        DAMAGE_MAPS.put(Equipment.WeaponType.CLAYMORE, DamageMap.builder().wooden(5.3f).t0(6.8f).t1(8.3f).t2(9.9f).t3(11.5f).t4(13.0f).t5(13.0f).golden(5.2f).build());
        DAMAGE_MAPS.put(Equipment.WeaponType.HAMMER, DamageMap.builder().wooden(6.6f).t0(8.5f).t1(10.3f).t2(12.2f).t3(14.1f).t4(16.0f).t5(16.0f).golden(6.6f).build());
        DAMAGE_MAPS.put(Equipment.WeaponType.MACE, DamageMap.builder().wooden(4.4f).t0(5.7f).t1(7.0f).t2(8.3f).t3(9.6f).t4(11.0f).t5(11.0f).golden(4.3f).build());
        DAMAGE_MAPS.put(Equipment.WeaponType.SPEAR, DamageMap.builder().wooden(3.0f).t0(4.0f).t1(5.0f).t2(6.0f).t3(7.0f).t4(8.0f).t5(8.0f).golden(3.0f).build());
        DAMAGE_MAPS.put(Equipment.WeaponType.DAGGER, DamageMap.builder().wooden(2.0f).t0(2.6f).t1(3.3f).t2(4.0f).t3(4.7f).t4(5.5f).t5(5.5f).golden(1.8f).build());
        DAMAGE_MAPS.put(Equipment.WeaponType.SICKLE, DamageMap.builder().wooden(2.4f).t0(3.2f).t1(4.1f).t2(5.0f).t3(5.9f).t4(6.8f).t5(6.8f).golden(2.4f).build());
        DAMAGE_MAPS.put(Equipment.WeaponType.DOUBLE_AXE, DamageMap.builder().wooden(4.4f).t0(5.6f).t1(7.0f).t2(8.3f).t3(9.6f).t4(11.0f).t5(11.0f).golden(4.3f).build());
        DAMAGE_MAPS.put(Equipment.WeaponType.GLAIVE, DamageMap.builder().wooden(3.5f).t0(4.6f).t1(5.8f).t2(7.0f).t3(8.1f).t4(9.3f).t5(9.3f).golden(3.5f).build());
        DAMAGE_MAPS.put(Equipment.WeaponType.SWORD, DamageMap.builder().wooden(3.0f).t0(4.0f).t1(5.0f).t2(6.0f).t3(7.0f).t4(8.0f).t5(8.0f).golden(3.0f).build());
        DAMAGE_MAPS.put(Equipment.WeaponType.DAMAGE_WAND, DamageMap.builder().wooden(2.0f).t0(2.0f).t1(2.0f).t2(2.0f).t3(2.0f).t4(2.0f).t5(2.0f).golden(2.0f).build());
        DAMAGE_MAPS.put(Equipment.WeaponType.HEALING_WAND, DamageMap.builder().wooden(2.0f).t0(2.0f).t1(2.0f).t2(2.0f).t3(2.0f).t4(2.0f).t5(2.0f).golden(2.0f).build());
        DAMAGE_MAPS.put(Equipment.WeaponType.DAMAGE_STAFF, DamageMap.builder().wooden(4.0f).t0(4.0f).t1(4.0f).t2(4.0f).t3(4.0f).t4(4.0f).t5(4.0f).golden(4.0f).build());
        DAMAGE_MAPS.put(Equipment.WeaponType.HEALING_STAFF, DamageMap.builder().wooden(4.0f).t0(4.0f).t1(4.0f).t2(4.0f).t3(4.0f).t4(4.0f).t5(4.0f).golden(4.0f).build());
        ATTACK_SPEEDS.put(Equipment.WeaponType.DAGGER, Float.valueOf(-1.6f));
        ATTACK_SPEEDS.put(Equipment.WeaponType.SICKLE, Float.valueOf(-2.0f));
        ATTACK_SPEEDS.put(Equipment.WeaponType.DAMAGE_WAND, Float.valueOf(-2.4f));
        ATTACK_SPEEDS.put(Equipment.WeaponType.HEALING_WAND, Float.valueOf(-2.4f));
        ATTACK_SPEEDS.put(Equipment.WeaponType.SWORD, Float.valueOf(-2.4f));
        ATTACK_SPEEDS.put(Equipment.WeaponType.SPEAR, Float.valueOf(-2.6f));
        ATTACK_SPEEDS.put(Equipment.WeaponType.GLAIVE, Float.valueOf(-2.6f));
        ATTACK_SPEEDS.put(Equipment.WeaponType.MACE, Float.valueOf(-2.8f));
        ATTACK_SPEEDS.put(Equipment.WeaponType.DOUBLE_AXE, Float.valueOf(-2.8f));
        ATTACK_SPEEDS.put(Equipment.WeaponType.CLAYMORE, Float.valueOf(-3.0f));
        ATTACK_SPEEDS.put(Equipment.WeaponType.DAMAGE_STAFF, Float.valueOf(-3.0f));
        ATTACK_SPEEDS.put(Equipment.WeaponType.HEALING_STAFF, Float.valueOf(-3.0f));
        ATTACK_SPEEDS.put(Equipment.WeaponType.HAMMER, Float.valueOf(-3.2f));
        WEAPON_ATTRIBUTES.put(Equipment.WeaponType.DAGGER, "dagger");
        WEAPON_ATTRIBUTES.put(Equipment.WeaponType.SICKLE, "sickle");
        WEAPON_ATTRIBUTES.put(Equipment.WeaponType.DAMAGE_WAND, "wand");
        WEAPON_ATTRIBUTES.put(Equipment.WeaponType.HEALING_WAND, "wand");
        WEAPON_ATTRIBUTES.put(Equipment.WeaponType.SWORD, "sword");
        WEAPON_ATTRIBUTES.put(Equipment.WeaponType.SPEAR, "spear");
        WEAPON_ATTRIBUTES.put(Equipment.WeaponType.GLAIVE, "glaive");
        WEAPON_ATTRIBUTES.put(Equipment.WeaponType.MACE, "mace");
        WEAPON_ATTRIBUTES.put(Equipment.WeaponType.DOUBLE_AXE, "double_axe");
        WEAPON_ATTRIBUTES.put(Equipment.WeaponType.CLAYMORE, "claymore");
        WEAPON_ATTRIBUTES.put(Equipment.WeaponType.DAMAGE_STAFF, "staff");
        WEAPON_ATTRIBUTES.put(Equipment.WeaponType.HEALING_STAFF, "staff");
        WEAPON_ATTRIBUTES.put(Equipment.WeaponType.HAMMER, "hammer");
        SpellPowerMap wandPower = SpellPowerMap.builder().wooden(2.5f).t0(3.0f).t1(4.0f).t2(5.0f).t3(5.5f).t4(8.0f).t5(8.0f).golden(3.0f).build();
        SPELL_POWER_MAPS.put(Equipment.WeaponType.DAMAGE_WAND, wandPower);
        SPELL_POWER_MAPS.put(Equipment.WeaponType.HEALING_WAND, wandPower);
        SpellPowerMap staffPower = SpellPowerMap.builder().wooden(4.0f).t0(4.5f).t1(5.0f).t2(6.0f).t3(7.0f).t4(8.0f).t5(8.0f).golden(5.0f).build();
        SPELL_POWER_MAPS.put(Equipment.WeaponType.DAMAGE_STAFF, staffPower);
        SPELL_POWER_MAPS.put(Equipment.WeaponType.HEALING_STAFF, staffPower);
        SWORD_CONTAINER = SpellContainers.forMeleeWeapon().withSpellId(WeaponSkills.SWIFT_STRIKES.id());
        CLAYMORE_CONTAINER = SpellContainers.forMeleeWeapon().withSpellId(WeaponSkills.FLURRY.id());
        MACE_CONTAINER = SpellContainers.forMeleeWeapon().withSpellId(WeaponSkills.SMASH.id());
        HAMMER_CONTAINER = SpellContainers.forMeleeWeapon().withSpellId(WeaponSkills.GROUND_SLAM.id());
        AXE_CONTAINER = SpellContainers.forMeleeWeapon().withSpellId(WeaponSkills.CLEAVE.id());
        DOUBLE_AXE_CONTAINER = SpellContainers.forMeleeWeapon().withSpellId(WeaponSkills.WHIRLWIND.id());
        SPEAR_CONTAINER = SpellContainers.forMeleeWeapon().withSpellId(WeaponSkills.IMPALE.id());
        DAGGER_CONTAINER = SpellContainers.forMeleeWeapon().withSpellId(WeaponSkills.FAN_OF_KNIVES.id());
        SICKLE_CONTAINER = SpellContainers.forMeleeWeapon().withSpellId(WeaponSkills.SWIPE.id());
        GLAIVE_CONTAINER = SpellContainers.forMeleeWeapon().withSpellId(WeaponSkills.THRUST.id());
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

    private static class SpellPowerMap {
        private final Map<Equipment.Tier, Float> values = new EnumMap<Equipment.Tier, Float>(Equipment.Tier.class);

        private SpellPowerMap() {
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

            Builder wooden(float power) {
                this.values.put(Equipment.Tier.WOODEN, Float.valueOf(power));
                return this;
            }

            Builder t0(float power) {
                this.values.put(Equipment.Tier.TIER_0, Float.valueOf(power));
                return this;
            }

            Builder t1(float power) {
                this.values.put(Equipment.Tier.TIER_1, Float.valueOf(power));
                return this;
            }

            Builder t2(float power) {
                this.values.put(Equipment.Tier.TIER_2, Float.valueOf(power));
                return this;
            }

            Builder t3(float power) {
                this.values.put(Equipment.Tier.TIER_3, Float.valueOf(power));
                return this;
            }

            Builder t4(float power) {
                this.values.put(Equipment.Tier.TIER_4, Float.valueOf(power));
                return this;
            }

            Builder t5(float power) {
                this.values.put(Equipment.Tier.TIER_5, Float.valueOf(power));
                return this;
            }

            Builder golden(float power) {
                this.values.put(Equipment.Tier.GOLDEN, Float.valueOf(power));
                return this;
            }

            SpellPowerMap build() {
                SpellPowerMap map = new SpellPowerMap();
                map.values.putAll(this.values);
                return map;
            }
        }
    }
}

