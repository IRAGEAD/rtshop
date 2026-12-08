package com.rtshop.arrow;

import net.minecraft.server.MinecraftServer;
import net.minecraft.world.damagesource.CombatRules;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** 4.0.0 효과 화살의 피해 바꾸기: 관통(방어를 절반만 셈) · 표식(받는 피해 × 1.15). */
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

    private static void onHurt$safe(LivingHurtEvent event) {
        LivingEntity e = event.getEntity();
        if (e.level().isClientSide() || event.isCanceled() || event.getAmount() <= 0) return;
        DamageSource src = event.getSource();
        float amount = event.getAmount();
        if (src.getDirectEntity() instanceof EffectArrow ea && ea.kind() == ArrowKind.PIERCE) {
            amount = halfArmor(amount, (float) e.getArmorValue(), (float) e.getAttributeValue(Attributes.ARMOR_TOUGHNESS));
        }
        if (EffectArrows.marked(e)) {
            MinecraftServer server = e.getServer();
            if (server != null && com.rtshop.pvp.Pvp.attackerOf(src, server) != null) amount *= (float) ArrowKind.MARK_MUL;
        }
        if (amount != event.getAmount()) event.setAmount(amount);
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
