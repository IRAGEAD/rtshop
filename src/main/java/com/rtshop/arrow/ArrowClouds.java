package com.rtshop.arrow;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * 4.0.0 (15:25 「화살 종류도 더」): 꽂힌 자리에 남는 효과 — 독구름 · 연막 (몇 초 동안 둘레에), 화살비 (0.5초 뒤 위에서 여섯 발).
 * 서버에서만, 세계를 다시 켜면 사라진다 (몇 초짜리라 저장하지 않음).
 */
@Mod.EventBusSubscriber(modid = com.rtshop.RtShop.MODID)
public final class ArrowClouds {
    private ArrowClouds() {
    }

    private static final class Cloud {
        ResourceKey<Level> dim;
        Vec3 at;
        ArrowKind kind;
        UUID owner;
        /** 쏜 것 (몇 초짜리라 그대로 쥐고 있음 — 가짜 플레이어처럼 세계 목록에 없는 쏜 사람도 무사하게). */
        Entity ownerRef;
        double baseDamage;
        int age;
    }

    private static final List<Cloud> CLOUDS = new ArrayList<>();
    /** 화살비가 떨군 화살 표시 (줍지 못함 · 시험에서 셈). */
    public static final String VOLLEY_CHILD = "rtshop_volley_child";

    static void add(ServerLevel level, Vec3 at, ArrowKind kind, Entity owner, double baseDamage) {
        Cloud c = new Cloud();
        c.dim = level.dimension();
        c.at = at;
        c.kind = kind;
        c.owner = owner == null ? null : owner.getUUID();
        c.ownerRef = owner;
        c.baseDamage = baseDamage;
        synchronized (CLOUDS) {
            CLOUDS.add(c);
        }
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        try {
            onServerTick$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("ArrowClouds.onServerTick", rtshop$t);
        }
    }

    private static void onServerTick$safe(TickEvent.ServerTickEvent event) {
        if (event.phase == TickEvent.Phase.END && event.getServer() != null) tick(event.getServer());
    }

    /** 시험용: n 틱을 돌린다. */
    public static void tickForTest(MinecraftServer server, int n) {
        for (int i = 0; i < n; i++) tick(server);
    }

    /** 시험용: 남은 구름을 모두 지운다 (시험이 끝난 뒤 실제 세계에 남지 않게). */
    public static void clearForTest() {
        synchronized (CLOUDS) {
            CLOUDS.clear();
        }
    }

    public static int activeForTest() {
        synchronized (CLOUDS) {
            return CLOUDS.size();
        }
    }

    static void tick(MinecraftServer server) {
        List<Cloud> now;
        synchronized (CLOUDS) {
            if (CLOUDS.isEmpty()) return;
            now = new ArrayList<>(CLOUDS);
        }
        List<Cloud> done = new ArrayList<>();
        for (Cloud c : now) {
            ServerLevel level = server.getLevel(c.dim);
            if (level == null) {
                done.add(c);
                continue;
            }
            c.age++;
            Entity owner = c.ownerRef != null && !c.ownerRef.isRemoved() ? c.ownerRef : c.owner == null ? null : level.getEntity(c.owner);
            if (owner == null && c.owner != null) owner = server.getPlayerList().getPlayer(c.owner);
            switch (c.kind) {
                case VENOM -> {
                    if (c.age % 4 == 1) {
                        level.sendParticles(new DustParticleOptions(new Vector3f(0.55F, 0.3F, 0.8F), 1.6F), c.at.x, c.at.y + 0.4, c.at.z, 10,
                                ArrowKind.VENOM_RADIUS * 0.5, 0.3, ArrowKind.VENOM_RADIUS * 0.5, 0.01);
                    }
                    if (c.age % 10 == 1) {
                        for (LivingEntity e : around(level, c.at, ArrowKind.VENOM_RADIUS)) {
                            if (EffectArrow.spared(level, e, owner)) continue;
                            e.addEffect(new MobEffectInstance(MobEffects.POISON, 60, 0), owner);
                        }
                    }
                    if (c.age >= ArrowKind.VENOM_TICKS) done.add(c);
                }
                case SMOKE -> {
                    if (c.age % 2 == 1) {
                        level.sendParticles(ParticleTypes.LARGE_SMOKE, c.at.x, c.at.y + 0.6, c.at.z, 8, ArrowKind.SMOKE_RADIUS * 0.45, 0.5, ArrowKind.SMOKE_RADIUS * 0.45, 0.005);
                    }
                    if (c.age % 10 == 1) {
                        for (LivingEntity e : around(level, c.at, ArrowKind.SMOKE_RADIUS)) {
                            if (EffectArrow.spared(level, e, owner)) continue;
                            e.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 40, 0), owner);
                            if (e instanceof Mob m && !EffectArrows.tough(m) && m.getTarget() != null) m.setTarget(null);   // 연기 속에서 쫓던 것을 놓침
                        }
                    }
                    if (c.age >= ArrowKind.SMOKE_TICKS) done.add(c);
                }
                case VOLLEY -> {
                    if (c.age >= ArrowKind.VOLLEY_DELAY) {
                        rain(level, c, owner);
                        done.add(c);
                    }
                }
                default -> done.add(c);
            }
        }
        synchronized (CLOUDS) {
            CLOUDS.removeAll(done);
        }
    }

    private static List<LivingEntity> around(ServerLevel level, Vec3 at, double r) {
        List<LivingEntity> out = new ArrayList<>();
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(r, 2.0, r))) {
            if (e.isAlive() && e.position().distanceToSqr(at.x, e.getY(), at.z) <= r * r && Math.abs(e.getY() - at.y) < 3.0) out.add(e);
        }
        return out;
    }

    /** 화살비: 꽂힌 자리 위(10칸, 천장이 있으면 그 아래)에서 여섯 발이 반경 2.2 안으로 떨어짐. */
    private static void rain(ServerLevel level, Cloud c, Entity owner) {
        java.util.Random rng = new java.util.Random(c.at.hashCode() ^ c.age);
        for (int i = 0; i < ArrowKind.VOLLEY_COUNT; i++) {
            double a = Math.PI * 2 * (i + rng.nextDouble() * 0.6) / ArrowKind.VOLLEY_COUNT, r = ArrowKind.VOLLEY_RADIUS * (0.35 + 0.65 * rng.nextDouble());
            double x = c.at.x + Math.cos(a) * r, z = c.at.z + Math.sin(a) * r;
            double top = c.at.y + ArrowKind.VOLLEY_HEIGHT;
            for (int y = (int) Math.floor(c.at.y) + 1; y <= (int) Math.floor(c.at.y + ArrowKind.VOLLEY_HEIGHT); y++) {
                if (!level.getBlockState(BlockPos.containing(x, y, z)).getCollisionShape(level, BlockPos.containing(x, y, z)).isEmpty()) {
                    top = Math.max(c.at.y + 0.5, y - 1.2);   // 천장 바로 밑 (맞은 자리보다 낮아지지는 않게)
                    break;
                }
            }
            Arrow ar = new Arrow(level, x, top, z);
            ar.setOwner(owner);
            ar.setDeltaMovement((rng.nextDouble() - 0.5) * 0.08, -1.7, (rng.nextDouble() - 0.5) * 0.08);
            ar.setBaseDamage(c.baseDamage * ArrowKind.VOLLEY_DAMAGE);
            ar.pickup = AbstractArrow.Pickup.CREATIVE_ONLY;
            ar.getPersistentData().putBoolean(VOLLEY_CHILD, true);
            level.addFreshEntity(ar);
        }
        level.playSound(null, c.at.x, c.at.y + 4, c.at.z, net.minecraft.sounds.SoundEvents.ARROW_SHOOT, net.minecraft.sounds.SoundSource.PLAYERS, 1.0F, 0.6F);
    }
}
