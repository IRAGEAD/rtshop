/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  net.minecraft.world.item.Tiers
 *  org.jetbrains.annotations.Nullable
 */
package net.spell_engine.rpg_series.item;

import net.minecraft.world.item.Tiers;
import org.jetbrains.annotations.Nullable;

public class Equipment {

    public record LootProperties(int tier, @Nullable String theme) {
        public static final LootProperties EMPTY = new LootProperties(-1, null);

        public static LootProperties of(int tier) {
            return new LootProperties(tier, null);
        }

        public static LootProperties of(int tier, String theme) {
            return new LootProperties(tier, theme);
        }

        public static LootProperties of(String theme) {
            return new LootProperties(-1, theme);
        }
    }

    public static enum Tier {
        WOODEN(Tiers.WOOD, "Wooden"),
        TIER_0(Tiers.STONE, "T0"),
        TIER_1(Tiers.IRON, "T1"),
        TIER_2(Tiers.DIAMOND, "T2"),
        TIER_3(Tiers.NETHERITE, "T3"),
        TIER_4(Tiers.NETHERITE, "T4"),
        TIER_5(Tiers.NETHERITE, "T5"),
        GOLDEN(Tiers.GOLD, "Golden");

        private final Tiers vanillaMaterial;
        private final String displayName;

        private Tier(Tiers material, String displayName) {
            this.vanillaMaterial = material;
            this.displayName = displayName;
        }

        public Tiers getVanillaMaterial() {
            return this.vanillaMaterial;
        }

        public String getDisplayName() {
            return this.displayName;
        }

        public int getNumber() {
            return switch (this.ordinal()) {
                default -> throw new IncompatibleClassChangeError();
                case 0, 1, 7 -> 0;
                case 2 -> 1;
                case 3 -> 2;
                case 4 -> 3;
                case 5 -> 4;
                case 6 -> 5;
            };
        }
    }

    public static enum WeaponType {
        DAMAGE_STAFF,
        DAMAGE_WAND,
        HEALING_STAFF,
        HEALING_WAND,
        SHORT_BOW,
        LONG_BOW,
        RAPID_CROSSBOW,
        HEAVY_CROSSBOW,
        SWORD,
        CLAYMORE,
        MACE,
        HAMMER,
        SPEAR,
        DAGGER,
        SICKLE,
        DOUBLE_AXE,
        GLAIVE,
        SPELL_BLADE,
        SPELL_SCYTHE,
        SHIELD;

    }
}

