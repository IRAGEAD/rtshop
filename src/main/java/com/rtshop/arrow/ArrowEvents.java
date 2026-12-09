package com.rtshop.arrow;

import net.minecraft.server.MinecraftServer;
import net.minecraft.world.damagesource.CombatRules;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * 4.0.0 효과 화살의 피해 바꾸기: 관통(방어를 절반만 셈) · 표식(받는 피해 × 1.15).
 * 4.1.2 (사용자 12-09 「몇몇 공격만 무시」 → 「분열 곁 화살 + 화살비 여섯 발」 · 「보스는 무시하되 피해 절반」): 이 두 가지는 몹이 맞은 뒤의 무적(0.5초)을 무시하고
 * (onAttack — 맞기 직전에 무적 시간을 0 으로), 보스에게는 피해 × MULTI_BOSS_MUL (onHurt). 플레이어는 그대로 무적 · 그대로 피해.
 */
@Mod.EventBusSubscriber(modid = com.rtshop.RtShop.MODID)
public final class ArrowEvents {
    private ArrowEvents() {
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onHurt(LivingHurtEvent event) {
        try {
            onHurt$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("ArrowEvents.onHurt", rtshop$t);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onAttack(LivingAttackEvent event) {
        try {
            onAttack$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("ArrowEvents.onAttack", rtshop$t);
        }
    }

    private static void onAttack$safe(LivingAttackEvent event) {
        LivingEntity e = event.getEntity();
        if (e.level().isClientSide() || event.isCanceled() || e instanceof Player) return;
        if (e.invulnerableTime > 0 && multi(event.getSource())) e.invulnerableTime = 0;
    }

    /** 분열 화살의 곁 화살 · 화살비의 한 발인가 (4.1.2 — 무적 무시 · 보스 절반). */
    public static boolean multi(DamageSource src) {
        Entity d = src.getDirectEntity();
        return d instanceof AbstractArrow a && (a.getPersistentData().getBoolean(EffectArrows.SPLIT_CHILD)
                || a.getPersistentData().getBoolean(ArrowClouds.VOLLEY_CHILD) || a.getPersistentData().getBoolean(ScatterPellet.PELLET));
    }

    /** 보스 (파티 설정의 보스 · 투기장 보스 · 보스 태그). 플레이어는 아님. */
    public static boolean boss(LivingEntity e) {
        return !(e instanceof Player) && (com.rtshop.party.BossCredit.isBoss(e) || e.getType().is(net.minecraftforge.common.Tags.EntityTypes.BOSSES));
    }

    private static void onHurt$safe(LivingHurtEvent event) {
        LivingEntity e = event.getEntity();
        if (e.level().isClientSide() || event.isCanceled() || event.getAmount() <= 0) return;
        DamageSource src = event.getSource();
        float amount = event.getAmount();
        if (src.getDirectEntity() instanceof EffectArrow ea && ea.kind() == ArrowKind.PIERCE) {
            amount = halfArmor(amount, (float) e.getArmorValue(), (float) e.getAttributeValue(Attributes.ARMOR_TOUGHNESS));
        }
        // 4.4.0 로켓 추진: 힘이 오를수록 방어를 덜 셈 (가장 셀 때 35% 무시 — 사용자 12-09 18:21 답) · 보스에게는 × 0.75
        if (src.getDirectEntity() instanceof EffectArrow ea && ea.kind() == ArrowKind.ROCKET && ea.rocketState() != EffectArrow.ROCKET_NONE && !ea.isChild()) {
            double ignore = ArrowKind.ROCKET_ARMOR_IGNORE * ea.rocketPowerNow();
            if (ignore > 0) amount = armorScaled(amount, (float) e.getArmorValue(), (float) e.getAttributeValue(Attributes.ARMOR_TOUGHNESS), (float) (1 - ignore));
            if (boss(e)) amount *= (float) ArrowKind.ROCKET_BOSS_MUL;
        }
        if (EffectArrows.marked(e)) {
            MinecraftServer server = e.getServer();
            if (server != null && com.rtshop.pvp.Pvp.attackerOf(src, server) != null) amount *= (float) ArrowKind.MARK_MUL;
        }
        if (multi(src) && boss(e)) amount *= (float) ArrowKind.MULTI_BOSS_MUL;   // 4.1.2: 보스에게는 곁 화살 · 화살비 피해 절반
        if (amount != event.getAmount()) event.setAmount(amount);
    }

    /** 방어 · 방어 강도를 keep 배만 셀 때와 같은 결과가 되도록 방어 앞의 피해를 늘린다 (4.4.0 로켓 — 방어가 없으면 그대로). */
    public static float armorScaled(float amount, float armor, float toughness, float keep) {
        if (armor <= 0 || amount <= 0) return amount;
        float full = CombatRules.getDamageAfterAbsorb(amount, armor, toughness);
        float part = CombatRules.getDamageAfterAbsorb(amount, armor * keep, toughness * keep);
        if (full <= 0.001F) return amount;
        return amount * part / full;
    }

    /** 방어 · 방어 강도를 절반만 셀 때와 같은 결과가 되도록 방어 앞의 피해를 늘린다 (방어가 없으면 그대로). */
    public static float halfArmor(float amount, float armor, float toughness) {
        if (armor <= 0 || amount <= 0) return amount;
        float full = CombatRules.getDamageAfterAbsorb(amount, armor, toughness);
        float half = CombatRules.getDamageAfterAbsorb(amount, armor / 2.0F, toughness / 2.0F);
        if (full <= 0.001F) return amount;
        return amount * half / full;
    }
}
