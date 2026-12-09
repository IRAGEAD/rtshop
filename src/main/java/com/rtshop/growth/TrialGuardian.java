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
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Vindicator;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ShieldItem;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.phys.Vec3;

/**
 * 4.3.0 가디언 (탱커) 시련 「철의 파수꾼 — 밀려나지 않기」 (사용자 12-09 낮 M 「다」 · S 「보통」):
 * 파수꾼이 몸을 낮추고 (예고 1초 · 2차 0.8초) 돌진한다. 방패를 들어 그쪽을 막으면 「막기」 — 파수꾼이 3초 비틀거리며 2배로 맞는다.
 * 못 막으면 피해 6 · 2차 9 에 크게 밀려나고, 빛나는 고리 (반지름 9) 밖으로 밀려나면 하나 — 2번까지 (3번째에 짐). 막기 3번 + 쓰러뜨리기. 체력 200 / 400.
 */
public final class TrialGuardian implements TrialKind {
    public static final float[] HP = {200F, 400F}, CHARGE = {6F, 9F};
    public static final int[] WIND = {20, 16};
    public static final int DAZE = 60, IDLE_MIN = 50, IDLE_MAX = 80, CHARGE_TICKS = 16, PUSHES_LOSE = 3, CHECK_AFTER = 15;
    public static final double CHARGE_SPEED = 0.9, PUSH = 1.6, KEEP = 6.0;
    public static final int CHARGING = 3;   // 돌진 중 (IDLE · WIND · DAZED 다음)

    @Override
    public void build(ServerLevel level, BlockPos c) {
        TrialArena.build(level, c, true);
    }

    @Override
    public Mob create(ServerLevel level, BlockPos c, int stage) {
        Vindicator v = EntityType.VINDICATOR.create(level);
        if (v == null) return null;
        TrialArena.hold(v, TrialArena.plain(Items.IRON_AXE), TrialArena.plain(Items.SHIELD));
        return TrialArena.prep(v, c, HP[stage >= 2 ? 1 : 0]);
    }

    @Override
    public void gear(ServerPlayer p, int stage) {
        boolean two = stage >= 2;
        ItemStack sword = new ItemStack(two ? Items.DIAMOND_SWORD : Items.IRON_SWORD);
        sword.enchant(Enchantments.SHARPNESS, two ? 2 : 1);
        TrialArena.give(p, 0, sword);
        p.getInventory().selected = 0;
        ItemStack shield = new ItemStack(Items.SHIELD);
        TrialRoom.mark(shield);
        p.getInventory().offhand.set(0, shield);
        if (two) TrialArena.armor(p, Items.DIAMOND_BOOTS, Items.DIAMOND_LEGGINGS, Items.DIAMOND_CHESTPLATE, Items.DIAMOND_HELMET);
        else TrialArena.armor(p, Items.IRON_BOOTS, Items.IRON_LEGGINGS, Items.IRON_CHESTPLATE, Items.IRON_HELMET);
    }

    /** 방패를 들고 그쪽을 보고 있나 (드는 순간부터 — 바닐라의 5틱 기다림 없이). */
    static boolean blocking(ServerPlayer p, double fromX, double fromZ) {
        if (!p.isUsingItem() || !(p.getUseItem().getItem() instanceof ShieldItem)) return false;
        Vec3 look = p.getViewVector(1.0F);
        double dx = fromX - p.getX(), dz = fromZ - p.getZ(), d = Math.sqrt(dx * dx + dz * dz);
        if (d < 1e-3) return true;
        double lx = look.x, lz = look.z, ld = Math.sqrt(lx * lx + lz * lz);
        return ld < 1e-3 || (lx * dx + lz * dz) / (ld * d) > 0.3;
    }

    @Override
    public void tick(MinecraftServer server, TrialRoom.Session s, ServerPlayer p, Mob m, ServerLevel level, long now) {
        int k = s.stage >= 2 ? 1 : 0;
        BlockPos c = TrialRoom.centerOf(server, s);
        // 밀려난 뒤: 고리 밖이면 하나 (세 번째면 짐)
        if (s.pushCheck && now >= s.pushAt) {
            s.pushCheck = false;
            if (TrialArena.fromCenter(p, c) > TrialArena.RING + 0.5) {
                s.misses++;
                level.playSound(null, p.blockPosition(), SoundEvents.BELL_RESONATE, SoundSource.PLAYERS, 0.7F, 0.8F);
                if (s.misses >= PUSHES_LOSE) {
                    TrialRoom.finish(server, s, false, "rtshop.trial.pushed_out");
                    return;
                }
                com.rtshop.notice.Notice.send(p, Component.translatable("rtshop.trial.pushed", s.misses, PUSHES_LOSE - 1).withStyle(ChatFormatting.RED), true);
            }
        }
        if (s.phase == TrialRoom.DAZED) {
            if (now >= s.phaseEnd) {
                s.phase = TrialRoom.IDLE;
                s.phaseEnd = now + IDLE_MIN + TrialRoom.RNG.nextInt(IDLE_MAX - IDLE_MIN + 1);
            } else if (now % 4 == 0) TrialArena.dust(level, m, ParticleTypes.CRIT, 4, 2.2);
            return;
        }
        if (s.phase == TrialRoom.IDLE) {
            TrialArena.face(m, p.getX(), p.getZ());
            if (m.distanceTo(p) > KEEP) TrialArena.step(m, c, p.getX(), p.getZ(), 0.06);
            if (now >= s.phaseEnd) {
                s.phase = TrialRoom.WIND;
                s.phaseEnd = now + WIND[k];
                level.playSound(null, m.blockPosition(), SoundEvents.RAVAGER_ROAR, SoundSource.HOSTILE, 0.6F, 1.3F);
                level.playSound(null, m.blockPosition(), SoundEvents.BELL_BLOCK, SoundSource.HOSTILE, 1.0F, 1.2F);
                TrialRoom.hudNow(p, s, level);
            }
            return;
        }
        if (s.phase == TrialRoom.WIND) {
            TrialArena.face(m, p.getX(), p.getZ());
            if (now % 2 == 0) TrialArena.dust(level, m, ParticleTypes.ANGRY_VILLAGER, 1, 2.3);
            if (now >= s.phaseEnd) {
                double dx = p.getX() - m.getX(), dz = p.getZ() - m.getZ(), d = Math.max(1e-3, Math.sqrt(dx * dx + dz * dz));
                s.tx = dx / d;
                s.tz = dz / d;
                s.phase = CHARGING;
                s.phaseEnd = now + CHARGE_TICKS;
                level.playSound(null, m.blockPosition(), SoundEvents.RAVAGER_STEP, SoundSource.HOSTILE, 1.0F, 0.8F);
            }
            return;
        }
        if (s.phase == CHARGING) {
            double nx = m.getX() + s.tx * CHARGE_SPEED, nz = m.getZ() + s.tz * CHARGE_SPEED;
            TrialArena.step(m, c, nx, nz, CHARGE_SPEED);
            level.sendParticles(ParticleTypes.CLOUD, m.getX(), m.getY() + 0.2, m.getZ(), 2, 0.2, 0.05, 0.2, 0.01);
            if (m.distanceTo(p) < 1.8) {
                impact(server, s, p, m, level, now);
            } else if (now >= s.phaseEnd || TrialArena.fromCenter(m, c) > TrialArena.A - 1.3) {
                s.phase = TrialRoom.IDLE;
                s.phaseEnd = now + IDLE_MIN + TrialRoom.RNG.nextInt(IDLE_MAX - IDLE_MIN + 1);
            }
        }
    }

    /** 부딪힘: 막았으면 「막기」 (비틀거림), 못 막았으면 피해 + 크게 밀려남. */
    static void impact(MinecraftServer server, TrialRoom.Session s, ServerPlayer p, Mob m, ServerLevel level, long now) {
        int k = s.stage >= 2 ? 1 : 0;
        if (blocking(p, m.getX(), m.getZ())) {
            s.parries = Math.min(TrialRoom.NEED_PARRIES, s.parries + 1);
            s.phase = TrialRoom.DAZED;
            s.phaseEnd = now + DAZE;
            level.playSound(null, p.blockPosition(), SoundEvents.SHIELD_BLOCK, SoundSource.PLAYERS, 1.0F, 0.8F);
            level.playSound(null, m.blockPosition(), SoundEvents.ANVIL_LAND, SoundSource.HOSTILE, 0.7F, 1.6F);
            TrialArena.flash(level, m);
            com.rtshop.notice.Notice.send(p, Component.translatable("rtshop.trial.blocked", s.parries, TrialRoom.NEED_PARRIES).withStyle(ChatFormatting.AQUA), true);
            blocksForTest++;
        } else {
            TrialRoom.masterHit(p, m, CHARGE[k], 0);
            p.setDeltaMovement(s.tx * PUSH, 0.35, s.tz * PUSH);
            p.hurtMarked = true;
            s.pushCheck = true;
            s.pushAt = now + CHECK_AFTER;
            s.phase = TrialRoom.IDLE;
            s.phaseEnd = now + IDLE_MIN + TrialRoom.RNG.nextInt(IDLE_MAX - IDLE_MIN + 1);
            pushesForTest++;
        }
        TrialRoom.hudNow(p, s, level);
    }

    public static int blocksForTest, pushesForTest;

    /** 점검용: 돌진이 지금 그 사람에게 부딪힌다 (막았나는 지금 든 방패 · 보는 쪽으로). */
    public static void impactForTest(MinecraftServer server, TrialRoom.Session s, ServerPlayer p) {
        if (TrialRoom.master(server, s) instanceof Mob m) impact(server, s, p, m, TrialRoom.level(server), TrialRoom.nowForTest());
    }

    public static boolean blockingForTest(ServerPlayer p, double fromX, double fromZ) {
        return blocking(p, fromX, fromZ);
    }

    @Override
    public void hud(TrialRoom.Session s, JsonObject o) {
        o.addProperty("label", "rtshop.trial.hud.blocks");
        o.addProperty("misses", s.misses);
        o.addProperty("missesMax", PUSHES_LOSE - 1);
        o.addProperty("missesKey", "rtshop.trial.hud.pushed");
        int k = s.stage >= 2 ? 1 : 0;
        o.addProperty("windup", WIND[k]);
        o.addProperty("window", WIND[k]);
        o.addProperty("ringKey", "rtshop.trial.hud.guard");
    }
}
