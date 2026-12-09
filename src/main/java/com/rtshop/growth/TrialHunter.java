package com.rtshop.growth;

import com.google.gson.JsonObject;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Skeleton;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.DyeableLeatherItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;

/**
 * 4.3.0 헌터 (궁수) 시련 「바람의 사냥꾼 — 드러나는 과녁」 (사용자 12-09 낮 N 「가」 · T 「보통」):
 * 사냥꾼이 마당 둘레(반지름 10)를 달리며 방패로 모든 공격을 막다가, 5~7초마다 멈춰 활을 당긴다 (1.5초 · 2차 1.0초 — 가슴의 과녁이 빛남).
 * 그 틈에 끝까지 당긴 화살 (치명 화살)을 맞히면 「맞히기」 — 2초 비틀거리며 2배로 맞고 쏘지 못한다. 못 맞히면 사냥꾼의 화살 (4 · 2차 6).
 * 맞히기 3번 + 쓰러뜨리기. 체력 160 / 320.
 */
public final class TrialHunter implements TrialKind {
    public static final float[] HP = {160F, 320F}, SHOT = {4F, 6F};
    public static final int[] WIND = {30, 20};
    public static final int DAZE = 40, IDLE_MIN = 100, IDLE_MAX = 140;
    public static final double R = 10.0, SPEED = 0.022;
    public static final String SHOT_TAG = "rtshop_trial_shot";

    @Override
    public void build(ServerLevel level, BlockPos c) {
        TrialArena.build(level, c, false);
    }

    @Override
    public Mob create(ServerLevel level, BlockPos c, int stage) {
        Skeleton sk = EntityType.SKELETON.create(level);
        if (sk == null) return null;
        TrialArena.hold(sk, TrialArena.plain(Items.BOW), TrialArena.plain(Items.SHIELD));
        ItemStack hood = TrialArena.plain(Items.LEATHER_HELMET);
        ((DyeableLeatherItem) Items.LEATHER_HELMET).setColor(hood, 0x3F6B2E);
        sk.setItemSlot(EquipmentSlot.HEAD, hood);
        sk.setDropChance(EquipmentSlot.HEAD, 0F);
        return TrialArena.prep(sk, c, HP[stage >= 2 ? 1 : 0]);
    }

    @Override
    public void begin(TrialRoom.Session s, ServerPlayer p) {
        s.angle = Math.PI / 2;   // 남쪽 (+z) 에서 시작
        s.dir = 1;
    }

    @Override
    public void gear(ServerPlayer p, int stage) {
        boolean two = stage >= 2;
        ItemStack bow = new ItemStack(Items.BOW);
        bow.enchant(Enchantments.POWER_ARROWS, two ? 4 : 2);
        TrialArena.give(p, 0, bow);
        TrialArena.give(p, 8, new ItemStack(Items.ARROW, 64));
        p.getInventory().selected = 0;
        if (two) TrialArena.armor(p, Items.CHAINMAIL_BOOTS, Items.CHAINMAIL_LEGGINGS, Items.CHAINMAIL_CHESTPLATE, Items.CHAINMAIL_HELMET);
        else TrialArena.armor(p, Items.LEATHER_BOOTS, Items.LEATHER_LEGGINGS, Items.LEATHER_CHESTPLATE, Items.LEATHER_HELMET);
    }

    @Override
    public void tick(MinecraftServer server, TrialRoom.Session s, ServerPlayer p, Mob m, ServerLevel level, long now) {
        int k = s.stage >= 2 ? 1 : 0;
        BlockPos c = TrialRoom.centerOf(server, s);
        if (s.phase == TrialRoom.DAZED) {
            if (now >= s.phaseEnd) toIdle(s, m, now);
            else if (now % 4 == 0) TrialArena.dust(level, m, ParticleTypes.CRIT, 4, 2.0);
            return;
        }
        if (s.phase == TrialRoom.IDLE) {
            s.angle += SPEED * s.dir;
            double x = c.getX() + 0.5 + Math.cos(s.angle) * R, z = c.getZ() + 0.5 + Math.sin(s.angle) * R;
            m.setPos(x, c.getY() + 1, z);
            TrialArena.face(m, p.getX(), p.getZ());
            if (now >= s.phaseEnd) {
                s.phase = TrialRoom.WIND;
                s.phaseEnd = now + WIND[k];
                m.setAggressive(true);
                m.startUsingItem(InteractionHand.MAIN_HAND);
                level.playSound(null, m.blockPosition(), SoundEvents.BELL_BLOCK, SoundSource.HOSTILE, 1.0F, 1.8F);
                TrialRoom.hudNow(p, s, level);
            }
            return;
        }
        if (s.phase == TrialRoom.WIND) {
            TrialArena.face(m, p.getX(), p.getZ());
            if (now % 2 == 0) level.sendParticles(ParticleTypes.END_ROD, m.getX(), m.getY() + 1.3, m.getZ(), 2, 0.12, 0.12, 0.12, 0.0);
            if (now >= s.phaseEnd) {
                shoot(s, p, m, level);
                toIdle(s, m, now);
            }
        }
    }

    private static void toIdle(TrialRoom.Session s, Mob m, long now) {
        s.phase = TrialRoom.IDLE;
        s.phaseEnd = now + IDLE_MIN + TrialRoom.RNG.nextInt(IDLE_MAX - IDLE_MIN + 1);
        if (TrialRoom.RNG.nextInt(3) == 0) s.dir = -s.dir;
        m.stopUsingItem();
        m.setAggressive(false);
    }

    private static void shoot(TrialRoom.Session s, ServerPlayer p, Mob m, ServerLevel level) {
        Arrow a = new Arrow(level, m);
        double dx = p.getX() - m.getX(), dy = p.getEyeY() - 0.2 - a.getY(), dz = p.getZ() - m.getZ();
        a.shoot(dx, dy + Math.sqrt(dx * dx + dz * dz) * 0.08, dz, 2.2F, 1.0F);
        a.pickup = AbstractArrow.Pickup.DISALLOWED;
        a.getPersistentData().putBoolean(SHOT_TAG, true);
        level.addFreshEntity(a);
        level.playSound(null, m.blockPosition(), SoundEvents.SKELETON_SHOOT, SoundSource.HOSTILE, 1.0F, 1.0F);
    }

    /** 방패: 달리는 동안은 모두 막는다. 활을 당기는 틈에 끝까지 당긴 화살이 맞으면 「맞히기」. */
    @Override
    public boolean masterAttacked(MinecraftServer server, TrialRoom.Session s, ServerPlayer p, Mob m, DamageSource src, long now) {
        if (s.phase == TrialRoom.IDLE) {
            m.level().playSound(null, m.blockPosition(), SoundEvents.SHIELD_BLOCK, SoundSource.HOSTILE, 0.9F, 1.1F);
            return true;
        }
        if (s.phase == TrialRoom.WIND && src.getDirectEntity() instanceof AbstractArrow ar && ar.getOwner() == p && ar.isCritArrow()) {
            s.parries = Math.min(TrialRoom.NEED_PARRIES, s.parries + 1);
            s.phase = TrialRoom.DAZED;
            s.phaseEnd = now + DAZE;
            m.stopUsingItem();
            m.setAggressive(false);
            ServerLevel level = (ServerLevel) m.level();
            level.playSound(null, m.blockPosition(), SoundEvents.ARROW_HIT_PLAYER, SoundSource.HOSTILE, 1.0F, 0.6F);
            TrialArena.flash(level, m);
            com.rtshop.notice.Notice.send(p, Component.translatable("rtshop.trial.hit_mark", s.parries, TrialRoom.NEED_PARRIES).withStyle(ChatFormatting.AQUA), true);
        }
        return false;
    }

    @Override
    public float playerHurt(TrialRoom.Session s, ServerPlayer p, DamageSource src, float amount) {
        if (src.getDirectEntity() != null && src.getDirectEntity().getPersistentData().getBoolean(SHOT_TAG)) return SHOT[s.stage >= 2 ? 1 : 0];
        return amount;
    }

    @Override
    public void hud(TrialRoom.Session s, JsonObject o) {
        int k = s.stage >= 2 ? 1 : 0;
        o.addProperty("label", "rtshop.trial.hud.hits");
        o.addProperty("windup", WIND[k]);
        o.addProperty("window", WIND[k]);
    }
}
