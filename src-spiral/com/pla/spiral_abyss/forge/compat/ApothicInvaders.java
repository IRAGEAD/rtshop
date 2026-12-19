/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  dev.shadowsoffire.apotheosis.Apotheosis
 *  dev.shadowsoffire.apotheosis.adventure.AdventureConfig
 *  dev.shadowsoffire.apotheosis.adventure.boss.ApothBoss
 *  dev.shadowsoffire.apotheosis.adventure.boss.BossRegistry
 *  dev.shadowsoffire.apotheosis.adventure.boss.BossStats
 *  dev.shadowsoffire.apotheosis.adventure.compat.GameStagesCompat
 *  dev.shadowsoffire.apotheosis.adventure.compat.GameStagesCompat$IStaged
 *  dev.shadowsoffire.apotheosis.adventure.loot.LootCategory
 *  dev.shadowsoffire.apotheosis.adventure.loot.LootRarity
 *  dev.shadowsoffire.apotheosis.adventure.loot.RarityRegistry
 *  dev.shadowsoffire.apotheosis.util.NameHelper
 *  dev.shadowsoffire.placebo.json.ChancedEffectInstance
 *  dev.shadowsoffire.placebo.json.RandomAttributeModifier
 *  net.minecraft.nbt.CompoundTag
 *  net.minecraft.network.chat.Component
 *  net.minecraft.resources.ResourceLocation
 *  net.minecraft.server.level.ServerPlayer
 *  net.minecraft.util.RandomSource
 *  net.minecraft.world.effect.MobEffectInstance
 *  net.minecraft.world.effect.MobEffects
 *  net.minecraft.world.entity.EntityType
 *  net.minecraft.world.entity.EquipmentSlot
 *  net.minecraft.world.entity.LivingEntity
 *  net.minecraft.world.entity.Mob
 *  net.minecraft.world.entity.ai.attributes.Attributes
 *  net.minecraft.world.entity.monster.Creeper
 *  net.minecraft.world.entity.player.Player
 *  net.minecraft.world.item.ItemStack
 */
package com.pla.spiral_abyss.forge.compat;

import com.pla.spiral_abyss.config.AbyssConfig;
import com.pla.spiral_abyss.config.ApotheosisConfig;
import com.pla.spiral_abyss.encounter.data.MobCatalog;
import com.pla.spiral_abyss.encounter.data.MobCategory;
import com.pla.spiral_abyss.forge.mixin.ApothBossStatsAccessor;
import com.pla.spiral_abyss.world.AbyssDimension;
import dev.shadowsoffire.apotheosis.Apotheosis;
import dev.shadowsoffire.apotheosis.adventure.AdventureConfig;
import dev.shadowsoffire.apotheosis.adventure.boss.ApothBoss;
import dev.shadowsoffire.apotheosis.adventure.boss.BossRegistry;
import dev.shadowsoffire.apotheosis.adventure.boss.BossStats;
import dev.shadowsoffire.apotheosis.adventure.compat.GameStagesCompat;
import dev.shadowsoffire.apotheosis.adventure.loot.LootCategory;
import dev.shadowsoffire.apotheosis.adventure.loot.LootRarity;
import dev.shadowsoffire.apotheosis.adventure.loot.RarityRegistry;
import dev.shadowsoffire.apotheosis.util.NameHelper;
import dev.shadowsoffire.placebo.json.ChancedEffectInstance;
import dev.shadowsoffire.placebo.json.RandomAttributeModifier;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

public final class ApothicInvaders {
    private ApothicInvaders() {
    }

    public static void apply(Mob mob, ServerPlayer target, MobCategory category, int floor) {
        BossStats stats;
        ApotheosisConfig.Tier tier;
        CompoundTag data = mob.getPersistentData();
        if (!Apotheosis.enableAdventure || !mob.m_9236_().m_46472_().equals(AbyssDimension.LEVEL) || !data.m_128403_("spiral_abyss_run") || data.m_128471_("apoth.boss") || data.m_128441_("apoth.miniboss")) {
            return;
        }
        RandomSource random = mob.m_217043_();
        ResourceLocation mobId = EntityType.m_20613_((EntityType)mob.m_6095_());
        if (category == null) {
            category = MobCatalog.categoryForExplicitMob(mobId);
        }
        if ((tier = AbyssConfig.APOTHEOSIS.roll(random, mobId, category, floor)) == null) {
            return;
        }
        ResourceLocation rarityId = new ResourceLocation("apotheosis", tier.key);
        LootRarity rarity = (LootRarity)RarityRegistry.INSTANCE.getValue(rarityId);
        if (rarity == null) {
            return;
        }
        ApothBoss template = (ApothBoss)BossRegistry.INSTANCE.getRandomItem(random, target.m_36336_(), new Predicate[]{boss -> boss.getEntity() == mob.m_6095_() && ApothicInvaders.stats(boss, rarity) != null, GameStagesCompat.IStaged.matches((Player)target)});
        if (template == null) {
            String fallback = switch (tier) {
                default -> throw new IncompatibleClassChangeError();
                case ApotheosisConfig.Tier.UNCOMMON, ApotheosisConfig.Tier.RARE -> "overworld/zombie";
                case ApotheosisConfig.Tier.EPIC -> "the_nether/wither_skeleton";
                case ApotheosisConfig.Tier.MYTHIC -> "the_end/enderman";
            };
            template = (ApothBoss)BossRegistry.INSTANCE.getValue(new ResourceLocation("apotheosis", fallback));
            if (template == null || template.getWeight() <= 0 || !GameStagesCompat.hasStage((Player)target, (Set)template.getStages())) {
                return;
            }
        }
        if ((stats = ApothicInvaders.stats(template, rarity)) == null) {
            return;
        }
        for (RandomAttributeModifier modifier : stats.modifiers()) {
            if (modifier.attribute() == Attributes.f_22276_ && data.m_128471_("SkipRaisingHealth") || mob.m_21051_(modifier.attribute()) == null) continue;
            modifier.apply(random, (LivingEntity)mob);
        }
        for (ChancedEffectInstance effect : stats.effects()) {
            if (!(random.m_188501_() < effect.chance())) continue;
            mob.m_7292_(effect.create(random, mob instanceof Creeper ? 6000 : Integer.MAX_VALUE));
        }
        String name = NameHelper.setEntityName((RandomSource)random, (Mob)mob);
        mob.m_6593_((Component)mob.m_7770_().m_6881_().m_130938_(style -> style.m_131148_(rarity.getColor())));
        List<EquipmentSlot> slots = Arrays.stream(EquipmentSlot.values()).filter(slot -> !mob.m_6844_(slot).m_41619_() && !LootCategory.forItem((ItemStack)mob.m_6844_(slot)).isNone()).toList();
        if (!slots.isEmpty()) {
            EquipmentSlot slot2 = slots.get(random.m_188503_(slots.size()));
            mob.m_8061_(slot2, ApothBoss.modifyBossItem((ItemStack)mob.m_6844_(slot2).m_41777_(), (RandomSource)random, (String)name, (float)target.m_36336_(), (LootRarity)rarity, (BossStats)stats));
        }
        data.m_128379_("apoth.boss", true);
        data.m_128359_("apoth.rarity", rarityId.toString());
        if (AdventureConfig.bossGlowOnSpawn) {
            mob.m_7292_(new MobEffectInstance(MobEffects.f_19619_, 3600));
        }
    }

    private static BossStats stats(ApothBoss boss, LootRarity rarity) {
        if (!rarity.isAtLeast(boss.getMinRarity()) || !rarity.isAtMost(boss.getMaxRarity())) {
            return null;
        }
        return ((ApothBossStatsAccessor)boss).spiralAbyss$stats().get(rarity);
    }
}

