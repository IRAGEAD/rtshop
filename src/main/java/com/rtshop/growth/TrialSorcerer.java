package com.rtshop.growth;

import com.google.gson.JsonObject;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Evoker;
import net.minecraft.world.entity.monster.Vex;
import net.minecraft.world.entity.projectile.ShulkerBullet;
import net.minecraft.world.item.DyeableLeatherItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.UUID;

/**
 * 4.3.0 소서러 (마법사) 시련 「별의 현자 — 보호막 깨기」 (사용자 12-09 낮 O 「가」 · U 「보통」 · W 「시련이 주는 주문」):
 * 현자는 보호막 (40 · 2차 80)을 두르고 있어 시련 주문 (마법 화살 · 불꽃 화살 · 얼음 창 — 시련의 지팡이 셋)으로만 깎인다. 다른 공격은 막힌다.
 * 시련 마나는 30 에서 시작 (최대 100, 초당 0.5 차오름) — 모자라면 현자가 부르는 별빛 정령을 시련 주문으로 잡아 +10 (마나 순환).
 * 보호막이 깨지면 3초 비틀거리며 2배로 맞고, 다시 보호막을 두른다. 현자는 4초마다 별빛 구슬 (3 · 2차 5, 쫓아옴 — 맞혀 터뜨릴 수 있음).
 * 보호막 깨기 3번 + 쓰러뜨리기. 체력 160 / 320.
 */
public final class TrialSorcerer implements TrialKind {
    public static final float[] HP = {160F, 320F}, SHIELD = {40F, 80F}, ORB = {3F, 5F};
    public static final float START_MANA = 30F, SPIRIT_MANA = 10F, MANA_MAX = 100F, REGEN = 0.025F;
    public static final int DAZE = 60, CAST_GAP = 80, SPIRIT_GAP = 100, SPIRITS = 4;
    public static final String ADD_TAG = "rtshop_trial_add";

    @Override
    public void build(ServerLevel level, BlockPos c) {
        TrialArena.build(level, c, false);
    }

    @Override
    public Mob create(ServerLevel level, BlockPos c, int stage) {
        Evoker e = EntityType.EVOKER.create(level);
        if (e == null) return null;
        return TrialArena.prep(e, c, HP[stage >= 2 ? 1 : 0]);
    }

    @Override
    public void begin(TrialRoom.Session s, ServerPlayer p) {
        int k = s.stage >= 2 ? 1 : 0;
        s.shield = s.shieldMax = SHIELD[k];
        s.mana = START_MANA;
    }

    @Override
    public void gear(ServerPlayer p, int stage) {
        boolean two = stage >= 2;
        TrialArena.give(p, 0, new ItemStack(com.rtshop.item.ModItems.TRIAL_WAND_ARCANE.get()));
        TrialArena.give(p, 1, new ItemStack(com.rtshop.item.ModItems.TRIAL_WAND_FIRE.get()));
        TrialArena.give(p, 2, new ItemStack(com.rtshop.item.ModItems.TRIAL_WAND_ICE.get()));
        p.getInventory().selected = 0;
        if (two) TrialArena.armor(p, Items.CHAINMAIL_BOOTS, Items.CHAINMAIL_LEGGINGS, Items.CHAINMAIL_CHESTPLATE, Items.CHAINMAIL_HELMET);
        else {
            TrialArena.armor(p, Items.LEATHER_BOOTS, Items.LEATHER_LEGGINGS, Items.LEATHER_CHESTPLATE, Items.LEATHER_HELMET);
            for (ItemStack a : p.getInventory().armor) if (a.getItem() instanceof DyeableLeatherItem d) d.setColor(a, 0x5B3A8C);   // 보랏빛 로브
        }
    }

    @Override
    public void tick(MinecraftServer server, TrialRoom.Session s, ServerPlayer p, Mob m, ServerLevel level, long now) {
        int k = s.stage >= 2 ? 1 : 0;
        BlockPos c = TrialRoom.centerOf(server, s);
        s.mana = Math.min(MANA_MAX, s.mana + REGEN);
        s.adds.removeIf(id -> {
            Entity e = level.getEntity(id);
            return e == null || !e.isAlive();
        });
        TrialArena.face(m, p.getX(), p.getZ());
        if (s.phase == TrialRoom.DAZED) {
            if (now >= s.phaseEnd) {
                s.phase = TrialRoom.IDLE;
                s.shield = s.shieldMax;   // 다시 보호막
                level.playSound(null, m.blockPosition(), SoundEvents.BEACON_ACTIVATE, SoundSource.HOSTILE, 0.8F, 1.4F);
                TrialRoom.hudNow(p, s, level);
            } else if (now % 4 == 0) TrialArena.dust(level, m, ParticleTypes.CRIT, 4, 2.2);
        } else if (s.shield > 0 && now % 5 == 0) {
            for (int i = 0; i < 8; i++) {
                double a = (now * 0.2 + i * Math.PI / 4), r = 1.3;
                level.sendParticles(ParticleTypes.END_ROD, m.getX() + Math.cos(a) * r, m.getY() + 1.0 + Math.sin(a * 1.7) * 0.8, m.getZ() + Math.sin(a) * r, 1, 0, 0, 0, 0);
            }
        }
        // 별빛 구슬
        if (now >= s.nextAct && s.phase != TrialRoom.DAZED) {
            ShulkerBullet b = new ShulkerBullet(level, m, p, Direction.Axis.Y);
            level.addFreshEntity(b);
            level.playSound(null, m.blockPosition(), SoundEvents.EVOKER_CAST_SPELL, SoundSource.HOSTILE, 1.0F, 1.2F);
            s.nextAct = now + CAST_GAP + TrialRoom.RNG.nextInt(20);
        }
        // 별빛 정령
        if (now >= s.nextAdd && s.adds.size() < SPIRITS) {
            Vex v = EntityType.VEX.create(level);
            if (v != null) {
                double a = TrialRoom.RNG.nextDouble() * Math.PI * 2, r = 3 + TrialRoom.RNG.nextDouble() * 5;
                v.moveTo(c.getX() + 0.5 + Math.cos(a) * r, c.getY() + 2.5, c.getZ() + 0.5 + Math.sin(a) * r, 0F, 0F);
                v.getAttribute(Attributes.MAX_HEALTH).setBaseValue(4.0);
                v.setHealth(4F);
                if (v.getAttribute(Attributes.ATTACK_DAMAGE) != null) v.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(1.0);
                v.setOwner(m);
                v.setTarget(p);
                v.setLimitedLife(20 * 60);
                v.addTag(ADD_TAG);
                v.setPersistenceRequired();
                level.addFreshEntity(v);
                s.adds.add(v.getUUID());
                level.sendParticles(ParticleTypes.END_ROD, v.getX(), v.getY(), v.getZ(), 10, 0.3, 0.3, 0.3, 0.02);
            }
            s.nextAdd = now + SPIRIT_GAP;
        }
    }

    /** 보호막이 있는 동안 시련 주문이 아니면 막는다. */
    @Override
    public boolean masterAttacked(MinecraftServer server, TrialRoom.Session s, ServerPlayer p, Mob m, DamageSource src, long now) {
        if (s.phase == TrialRoom.DAZED || s.shield <= 0) return false;
        if (TrialWandItem.spellOf(src) != null && src.getEntity() == p) return false;
        m.level().playSound(null, m.blockPosition(), SoundEvents.AMETHYST_BLOCK_HIT, SoundSource.HOSTILE, 1.0F, 0.7F);
        return true;
    }

    /** 시련 주문은 보호막을 먼저 깎는다 — 다 깎이면 비틀거림. */
    @Override
    public float masterHurt(MinecraftServer server, TrialRoom.Session s, ServerPlayer p, Mob m, DamageSource src, float amount, long now) {
        if (s.phase == TrialRoom.DAZED) return amount * TrialRoom.STAGGER_MUL;
        if (s.shield <= 0) return amount;
        s.shield -= amount;
        if (s.shield <= 0) {
            s.shield = 0;
            s.parries = Math.min(TrialRoom.NEED_PARRIES, s.parries + 1);
            s.phase = TrialRoom.DAZED;
            s.phaseEnd = now + DAZE;
            ServerLevel level = (ServerLevel) m.level();
            level.playSound(null, m.blockPosition(), SoundEvents.GLASS_BREAK, SoundSource.HOSTILE, 1.2F, 0.7F);
            TrialArena.flash(level, m);
            com.rtshop.notice.Notice.send(p, Component.translatable("rtshop.trial.shield_broke", s.parries, TrialRoom.NEED_PARRIES).withStyle(ChatFormatting.AQUA), true);
        }
        if (p.connection != null) TrialRoom.hudNow(p, s, (ServerLevel) m.level());
        return 0F;
    }

    @Override
    public float playerHurt(TrialRoom.Session s, ServerPlayer p, DamageSource src, float amount) {
        if (src.getDirectEntity() instanceof ShulkerBullet) return ORB[s.stage >= 2 ? 1 : 0];
        return amount;
    }

    /** 정령을 시련 주문으로 잡으면 마나 +10. */
    @Override
    public void addDied(TrialRoom.Session s, ServerPlayer p, LivingEntity e, DamageSource src) {
        s.adds.remove(e.getUUID());
        if (TrialWandItem.spellOf(src) == null || src.getEntity() != p) return;
        s.mana = Math.min(MANA_MAX, s.mana + SPIRIT_MANA);
        p.level().playSound(null, p.blockPosition(), SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.6F, 1.5F);
        manaForTest++;
    }

    public static int manaForTest;

    @Override
    public void hud(TrialRoom.Session s, JsonObject o) {
        o.addProperty("label", "rtshop.trial.hud.shields");
        o.addProperty("bar", s.shieldMax <= 0 ? 0 : s.shield / s.shieldMax);
        o.addProperty("barKey", "rtshop.trial.hud.shield");
        o.addProperty("mana", s.mana / MANA_MAX);
        o.addProperty("manaNow", Math.round(s.mana));
    }

    @Override
    public void cleanup(ServerLevel level, TrialRoom.Session s) {
        for (UUID id : s.adds) {
            Entity e = level.getEntity(id);
            if (e != null) e.discard();
        }
        s.adds.clear();
        BlockPos c = TrialRoom.centerOf(level.getServer(), s);
        for (Entity e : level.getEntitiesOfClass(Entity.class, new net.minecraft.world.phys.AABB(c).inflate(TrialArena.A + 4, 12, TrialArena.A + 4),
                x -> x.getTags().contains(ADD_TAG) || x instanceof ShulkerBullet)) e.discard();
    }
}
