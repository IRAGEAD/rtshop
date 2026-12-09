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
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;

/**
 * 4.3.0 파이터 (전사) 시련 「분노의 거인 — 맞으며 몰아치기」 (사용자 12-09 낮 L 「나」 · R 「보통」):
 * 거인(철 골렘 모습)이 다가와 연타를 날린다 (한 번 3 · 2차 4). 맞을 때마다 시련 투지 1겹 (6초, 최대 5겹) — 5겹을 채운 채 거인을 치면 갑옷이 깨진다
 * (3초 비틀거림 · 2배로 맞음 · 체력 +6). 갑옷 깨기 3번 + 쓰러뜨리기. 체력 200 / 400.
 */
public final class TrialFighter implements TrialKind {
    public static final float[] HP = {200F, 400F}, HIT = {3F, 4F};
    public static final int STACKS = 5, STACK_TICKS = 120, DAZE = 60, SWING_GAP = 16;
    public static final float HEAL = 6F;
    public static final double REACH = 2.8, SPEED = 0.12;

    @Override
    public void build(ServerLevel level, BlockPos c) {
        TrialArena.build(level, c, false);
    }

    @Override
    public Mob create(ServerLevel level, BlockPos c, int stage) {
        IronGolem g = EntityType.IRON_GOLEM.create(level);
        if (g == null) return null;
        g.setPlayerCreated(false);
        return TrialArena.prep(g, c, HP[stage >= 2 ? 1 : 0]);
    }

    @Override
    public void gear(ServerPlayer p, int stage) {
        boolean two = stage >= 2;
        ItemStack axe = new ItemStack(two ? Items.DIAMOND_AXE : Items.IRON_AXE);
        axe.enchant(Enchantments.SHARPNESS, two ? 3 : 2);
        TrialArena.give(p, 0, axe);
        p.getInventory().selected = 0;
        if (two) TrialArena.armor(p, Items.DIAMOND_BOOTS, Items.DIAMOND_LEGGINGS, Items.DIAMOND_CHESTPLATE, Items.DIAMOND_HELMET);
        else TrialArena.armor(p, Items.IRON_BOOTS, Items.IRON_LEGGINGS, Items.IRON_CHESTPLATE, Items.IRON_HELMET);
    }

    @Override
    public void tick(MinecraftServer server, TrialRoom.Session s, ServerPlayer p, Mob m, ServerLevel level, long now) {
        int k = s.stage >= 2 ? 1 : 0;
        if (s.stacks > 0 && now > s.stackUntil) s.stacks = 0;
        if (s.phase == TrialRoom.DAZED) {
            if (now >= s.phaseEnd) s.phase = TrialRoom.IDLE;
            else {
                if (now % 4 == 0) TrialArena.dust(level, m, ParticleTypes.CRIT, 4, 2.6);
                return;
            }
        }
        TrialArena.face(m, p.getX(), p.getZ());
        double d = m.distanceTo(p);
        if (d > REACH - 0.4) TrialArena.step(m, TrialRoom.centerOf(server, s), p.getX(), p.getZ(), SPEED);
        if (d <= REACH && now >= s.nextAct) {
            level.broadcastEntityEvent(m, (byte) 4);   // 팔을 휘두르는 모습
            TrialRoom.masterHit(p, m, HIT[k], 0.3);
            s.nextAct = now + SWING_GAP + TrialRoom.RNG.nextInt(8);
        }
    }

    /** 투지 5겹으로 친 한 번 = 갑옷 깨기. */
    @Override
    public boolean masterAttacked(MinecraftServer server, TrialRoom.Session s, ServerPlayer p, Mob m, DamageSource src, long now) {
        if (src.getDirectEntity() != p || s.stacks < STACKS || s.phase == TrialRoom.DAZED) return false;
        s.parries = Math.min(TrialRoom.NEED_PARRIES, s.parries + 1);
        s.stacks = 0;
        s.phase = TrialRoom.DAZED;
        s.phaseEnd = now + DAZE;
        p.heal(HEAL);
        m.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, DAZE, 4, false, false));
        ServerLevel level = (ServerLevel) m.level();
        level.playSound(null, m.blockPosition(), SoundEvents.ZOMBIE_BREAK_WOODEN_DOOR, SoundSource.HOSTILE, 1.0F, 0.8F);
        level.playSound(null, m.blockPosition(), SoundEvents.ANVIL_LAND, SoundSource.HOSTILE, 0.6F, 1.4F);
        TrialArena.flash(level, m);
        level.sendParticles(ParticleTypes.EXPLOSION, m.getX(), m.getY() + 1.4, m.getZ(), 1, 0, 0, 0, 0);
        com.rtshop.notice.Notice.send(p, Component.translatable("rtshop.trial.broke", s.parries, TrialRoom.NEED_PARRIES).withStyle(ChatFormatting.AQUA), true);
        return false;
    }

    /** 거인에게 맞으면 투지 1겹. */
    @Override
    public void playerDamaged(TrialRoom.Session s, ServerPlayer p, DamageSource src, float amount, long now) {
        if (amount <= 0 || src.getEntity() == null || !src.getEntity().getUUID().equals(s.master)) return;
        s.stacks = Math.min(STACKS, s.stacks + 1);
        s.stackUntil = now + STACK_TICKS;
        if (s.stacks == STACKS) {
            p.level().playSound(null, p.blockPosition(), SoundEvents.RAVAGER_ROAR, SoundSource.PLAYERS, 0.5F, 1.4F);
            com.rtshop.notice.Notice.send(p, Component.translatable("rtshop.trial.fury_full").withStyle(ChatFormatting.GOLD), true);
        }
    }

    @Override
    public void hud(TrialRoom.Session s, JsonObject o) {
        o.addProperty("label", "rtshop.trial.hud.breaks");
        o.addProperty("pips", s.stacks);
        o.addProperty("pipsMax", STACKS);
        o.addProperty("pipsKey", "rtshop.trial.hud.fury");
    }
}
