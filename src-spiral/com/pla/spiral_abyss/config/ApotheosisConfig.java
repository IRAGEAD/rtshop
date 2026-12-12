/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  net.minecraft.resources.ResourceLocation
 *  net.minecraft.util.RandomSource
 *  net.minecraftforge.common.ForgeConfigSpec$BooleanValue
 *  net.minecraftforge.common.ForgeConfigSpec$Builder
 *  net.minecraftforge.common.ForgeConfigSpec$ConfigValue
 */
package com.pla.spiral_abyss.config;

import com.pla.spiral_abyss.encounter.data.MobCategory;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraftforge.common.ForgeConfigSpec;

public final class ApotheosisConfig {
    private final ForgeConfigSpec.BooleanValue enabled;
    private final ForgeConfigSpec.ConfigValue<List<? extends String>> tiers;
    private final ForgeConfigSpec.ConfigValue<List<? extends String>> categories;
    private final ForgeConfigSpec.ConfigValue<List<? extends String>> bossMobs;
    private final ForgeConfigSpec.ConfigValue<List<? extends String>> blacklist;
    private final EnumMap<Tier, ForgeConfigSpec.ConfigValue<List<? extends Number>>> chances = new EnumMap(Tier.class);

    ApotheosisConfig(ForgeConfigSpec.Builder builder) {
        builder.push("compatible").push("apotheosis");
        this.enabled = builder.comment("Roll Apothic invaders on newly spawned normal-floor wave mobs.").define("enabled", true);
        List<String> tierKeys = Arrays.stream(Tier.values()).map(t -> t.key).toList();
        this.tiers = builder.defineListAllowEmpty(List.of("tiers"), () -> tierKeys, tierKeys::contains);
        List<String> categoryKeys = Arrays.stream(MobCategory.values()).map(MobCategory::key).toList();
        this.categories = builder.comment("Eligible Abyss pool types. Fodder caps at uncommon, common at rare, champion at epic.").defineListAllowEmpty(List.of("mob_types"), () -> categoryKeys, categoryKeys::contains);
        this.bossMobs = builder.comment("Eligible entity IDs in the boss pool. * allows all, an empty list allows none.").defineListAllowEmpty(List.of("boss_mobs"), () -> List.of("*"), v -> "*".equals(v) || ApotheosisConfig.entityId(v));
        this.blacklist = builder.comment("Entity IDs excluded from Abyss invader rolls in every pool.").defineListAllowEmpty(List.of("mob_blacklist"), List::of, ApotheosisConfig::entityId);
        builder.comment(new String[]{"Percent chances for floors 1 through 6, in order. One roll per mob. Locked tiers are ignored.", "When eligible percentages total more than 100, they are proportional weights with no ordinary outcome."}).push("chance");
        for (Tier tier : Tier.values()) {
            this.chances.put(tier, (ForgeConfigSpec.ConfigValue<List<? extends Number>>)builder.define(tier.key, () -> tier.defaults, ApotheosisConfig::sixPercentages));
        }
        builder.pop(3);
    }

    private static boolean entityId(Object value) {
        String id;
        return value instanceof String && ResourceLocation.m_135820_((String)(id = (String)value)) != null && id.equals(ResourceLocation.m_135820_((String)id).toString());
    }

    private static boolean sixPercentages(Object value) {
        List list;
        return value instanceof List && (list = (List)value).size() == 6 && list.stream().allMatch(entry -> {
            Number n;
            return entry instanceof Number && (n = (Number)entry).doubleValue() >= 0.0 && n.doubleValue() <= 100.0;
        });
    }

    public Tier roll(RandomSource random, ResourceLocation id, MobCategory category, int floor) {
        if (!((Boolean)this.enabled.get()).booleanValue() || floor < 1 || floor > 6 || category == null || !((List)this.categories.get()).contains(category.key()) || ((List)this.blacklist.get()).contains(id.toString())) {
            return null;
        }
        if (category == MobCategory.BOSS && !((List)this.bossMobs.get()).contains("*") && !((List)this.bossMobs.get()).contains(id.toString())) {
            return null;
        }
        Tier cap = switch (category) {
            default -> throw new IncompatibleClassChangeError();
            case MobCategory.FODDER_MOB -> Tier.UNCOMMON;
            case MobCategory.COMMON_MOB -> Tier.RARE;
            case MobCategory.CHAMPION_MOB -> Tier.EPIC;
            case MobCategory.MINI_BOSS, MobCategory.BOSS -> Tier.MYTHIC;
        };
        double[] weights = new double[Tier.values().length];
        double total = 0.0;
        for (Tier tier : Tier.values()) {
            double weight;
            if (tier.firstFloor > floor || tier.ordinal() > cap.ordinal() || !((List)this.tiers.get()).contains(tier.key)) continue;
            weights[tier.ordinal()] = weight = ((Number)((List)this.chances.get((Object)tier).get()).get(floor - 1)).doubleValue();
            total += weight;
        }
        if (total == 0.0) {
            return null;
        }
        double roll = random.m_188500_() * Math.max(total, 100.0);
        for (Tier tier : Tier.values()) {
            if (!((roll -= weights[tier.ordinal()]) < 0.0)) continue;
            return tier;
        }
        return null;
    }

    public static enum Tier {
        UNCOMMON(1, List.of(Integer.valueOf(3), Integer.valueOf(4), Integer.valueOf(4), Integer.valueOf(5), Integer.valueOf(5), Integer.valueOf(6))),
        RARE(2, List.of(Integer.valueOf(0), Integer.valueOf(1), Integer.valueOf(2), Integer.valueOf(2), Integer.valueOf(3), Integer.valueOf(4))),
        EPIC(4, List.of(Integer.valueOf(0), Integer.valueOf(0), Integer.valueOf(0), Integer.valueOf(1), Double.valueOf(1.5), Double.valueOf(2.5))),
        MYTHIC(6, List.of(Integer.valueOf(0), Integer.valueOf(0), Integer.valueOf(0), Integer.valueOf(0), Integer.valueOf(0), Integer.valueOf(1)));

        final int firstFloor;
        final List<? extends Number> defaults;
        public final String key = this.name().toLowerCase(Locale.ROOT);

        private Tier(int firstFloor, List<? extends Number> defaults) {
            this.firstFloor = firstFloor;
            this.defaults = defaults;
        }
    }
}

