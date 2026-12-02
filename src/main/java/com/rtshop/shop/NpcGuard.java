package com.rtshop.shop;

import com.rtshop.RtShop;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.event.entity.EntityStruckByLightningEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingConversionEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.living.LivingKnockBackEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * RT Shop 의 NPC(상인·은행원·직업·퀘스트·출석·뽑기)는 다치거나 죽지 않는다.
 * 크리에이티브 공격, 다른 모드의 특수 피해, 번개(마녀 변신), 좀비화도 막는다.
 * OP 가 치우려고 쓰는 /kill 과 월드 밖 추락만은 통과시킨다.
 */
@Mod.EventBusSubscriber(modid = RtShop.MODID)
public final class NpcGuard {
    private NpcGuard() {
    }

    public static boolean isNpc(Entity e) {
        if (e == null) {
            return false;
        }
        for (String t : e.getTags()) {
            if (t.startsWith("rtshop_shop_") || t.startsWith("rtshop_quest_") || t.equals("rtshop_bank")
                    || t.equals("rtshop_job") || t.equals("rtshop_attendance") || t.equals("rtshop_gacha")
                    || t.equals(com.rtshop.pshop.Employees.TAG) || t.equals(com.rtshop.raid.Raid.GUIDE_TAG)) {
                return true;
            }
        }
        return false;
    }

    /** NPC 는 보트·광산 수레 같은 탈것에 타지 않는다 (밀려서 실려 가는 일이 없게). 동행 NPC 도 같다. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onMount(net.minecraftforge.event.entity.EntityMountEvent e) {
        try {
            onMount$safe(e);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("NpcGuard.onMount", rtshop$t);
        }
    }

    private static void onMount$safe(net.minecraftforge.event.entity.EntityMountEvent e) {
        if (e.isMounting() && !e.getLevel().isClientSide() && (isNpc(e.getEntityMounting()) || e.getEntityMounting() instanceof com.rtshop.story.CompanionEntity)) {
            e.setCanceled(true);
        }
    }

    /** 이미 탈것에 실려 있는 NPC 는 내려놓는다 (이 규칙이 생기기 전에 탄 경우). */
    @SubscribeEvent
    public static void onNpcTick(LivingEvent.LivingTickEvent e) {
        try {
            onNpcTick$safe(e);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("NpcGuard.onNpcTick", rtshop$t);
        }
    }

    private static void onNpcTick$safe(LivingEvent.LivingTickEvent e) {
        LivingEntity v = e.getEntity();
        if (!v.level().isClientSide() && v.tickCount % 40 == 17 && v.isPassenger() && isNpc(v)) {
            v.stopRiding();
        }
    }

    private static boolean allowed(DamageSource src) {
        return src != null && (src.is(DamageTypes.GENERIC_KILL) || src.is(DamageTypes.FELL_OUT_OF_WORLD));
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onAttack(LivingAttackEvent e) {
        try {
            onAttack$safe(e);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("NpcGuard.onAttack", rtshop$t);
        }
    }

    private static void onAttack$safe(LivingAttackEvent e) {
        if (isNpc(e.getEntity()) && !allowed(e.getSource())) {
            e.setCanceled(true);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onHurt(LivingHurtEvent e) {
        try {
            onHurt$safe(e);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("NpcGuard.onHurt", rtshop$t);
        }
    }

    private static void onHurt$safe(LivingHurtEvent e) {
        if (isNpc(e.getEntity()) && !allowed(e.getSource())) {
            e.setAmount(0);
            e.setCanceled(true);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onDamage(LivingDamageEvent e) {
        try {
            onDamage$safe(e);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("NpcGuard.onDamage", rtshop$t);
        }
    }

    private static void onDamage$safe(LivingDamageEvent e) {
        if (isNpc(e.getEntity()) && !allowed(e.getSource())) {
            e.setAmount(0);
            e.setCanceled(true);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onDeath(LivingDeathEvent e) {
        try {
            onDeath$safe(e);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("NpcGuard.onDeath", rtshop$t);
        }
    }

    private static void onDeath$safe(LivingDeathEvent e) {
        LivingEntity v = e.getEntity();
        if (isNpc(v) && !allowed(e.getSource())) {
            e.setCanceled(true);
            v.setHealth(v.getMaxHealth());
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onKnockBack(LivingKnockBackEvent e) {
        try {
            onKnockBack$safe(e);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("NpcGuard.onKnockBack", rtshop$t);
        }
    }

    private static void onKnockBack$safe(LivingKnockBackEvent e) {
        if (isNpc(e.getEntity())) {
            e.setCanceled(true);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onLightning(EntityStruckByLightningEvent e) {
        try {
            onLightning$safe(e);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("NpcGuard.onLightning", rtshop$t);
        }
    }

    private static void onLightning$safe(EntityStruckByLightningEvent e) {
        if (isNpc(e.getEntity())) {
            e.setCanceled(true);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onConvert(LivingConversionEvent.Pre e) {
        try {
            onConvert$safe(e);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("NpcGuard.onConvert", rtshop$t);
        }
    }

    private static void onConvert$safe(LivingConversionEvent.Pre e) {
        if (isNpc(e.getEntity())) {
            e.setCanceled(true);
        }
    }

    /**
     * 주민 우클릭 (클라이언트 쪽): 클라이언트는 우클릭할 때 거래 목록을 직접 만들어 보는데, 모드팩의 다른 모드가 주민 거래를
     * 고치는 코드(Mixin)가 깨져 있으면 이때 게임이 튕긴다 (어부 주민 = 수산물 상인에서 발생). 클라이언트의 이 동작은
     * "아기 주민이 고개를 젓는" 정도의 겉모습뿐이므로 막는다. 상호작용 패킷은 이미 서버로 갔으므로 거래창·상점 창은 서버가 연다.
     */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onClientInteract(net.minecraftforge.event.entity.player.PlayerInteractEvent.EntityInteract e) {
        try {
            onClientInteract$safe(e);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("NpcGuard.onClientInteract", rtshop$t);
        }
    }

    private static void onClientInteract$safe(net.minecraftforge.event.entity.player.PlayerInteractEvent.EntityInteract e) {
        if (e.getLevel().isClientSide() && e.getTarget() instanceof net.minecraft.world.entity.npc.AbstractVillager) {
            e.setCanceled(true);
            e.setCancellationResult(net.minecraft.world.InteractionResult.SUCCESS);
        }
    }

    /** 서버 쪽: 일반 주민의 거래 목록을 만들다 다른 모드 오류가 나면 서버가 멈추지 않도록, 그 상호작용만 막고 알린다. */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onServerVillagerInteract(net.minecraftforge.event.entity.player.PlayerInteractEvent.EntityInteract e) {
        try {
            onServerVillagerInteract$safe(e);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("NpcGuard.onServerVillagerInteract", rtshop$t);
        }
    }

    private static void onServerVillagerInteract$safe(net.minecraftforge.event.entity.player.PlayerInteractEvent.EntityInteract e) {
        if (e.getLevel().isClientSide() || !(e.getTarget() instanceof net.minecraft.world.entity.npc.AbstractVillager v) || isNpc(v)) {
            return;
        }
        try {
            v.getOffers();
        } catch (Throwable t) {
            e.setCanceled(true);
            e.setCancellationResult(net.minecraft.world.InteractionResult.FAIL);
            RtShop.LOGGER.error("[rtshop] 주민 {} 의 거래 목록을 만들다 다른 모드에서 오류가 났습니다 (서버를 지키려고 상호작용을 막았습니다)", v, t);
            com.rtshop.notice.Notice.send(e.getEntity(), net.minecraft.network.chat.Component.translatable("rtshop.msg.villager_broken")
                    .withStyle(net.minecraft.ChatFormatting.RED), true);
        }
    }

    /** 피해 이벤트를 거치지 않고 체력을 직접 깎는 모드가 있어도 매 초 체력을 되돌린다. */
    @SubscribeEvent
    public static void onTick(LivingEvent.LivingTickEvent e) {
        try {
            onTick$safe(e);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("NpcGuard.onTick", rtshop$t);
        }
    }

    private static void onTick$safe(LivingEvent.LivingTickEvent e) {
        LivingEntity v = e.getEntity();
        if (v.level().isClientSide() || v.tickCount % 20 != 0 || !isNpc(v)) {
            return;
        }
        if (v.getHealth() < v.getMaxHealth() && v.isAlive()) {
            v.setHealth(v.getMaxHealth());
        }
        if (v.isOnFire()) {
            v.clearFire();
        }
        if (!v.getActiveEffects().isEmpty()) {
            v.removeAllEffects();
        }
        if (!v.isInvulnerable()) {
            v.setInvulnerable(true);
        }
        if (v.tickCount % 100 == 0) {
            NpcNames.refresh(v);
        }
    }
}
