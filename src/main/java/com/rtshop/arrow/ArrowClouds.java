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
        /** 4.4.0 화살비: 한 발마다 떨어지는 때 (age) — 한 발씩 다른 때에. */
        int[] drops;
        long seed;
        /** 4.5.2 화살비: 맞힌 몹 (맞은 곳에 떨어지는 몇 발이 그 몹을 따라감) · 바람 방향 (화살비마다 하나, 라디안). */
        Entity on;
        double wind;
    }

    private static final List<Cloud> CLOUDS = new ArrayList<>();
    /** 화살비가 떨군 화살 표시 (줍지 못함 · 시험에서 셈). */
    public static final String VOLLEY_CHILD = "rtshop_volley_child";

    static void add(ServerLevel level, Vec3 at, ArrowKind kind, Entity owner, double baseDamage) {
        add(level, at, kind, owner, baseDamage, null);
    }

    static void add(ServerLevel level, Vec3 at, ArrowKind kind, Entity owner, double baseDamage, Entity on) {
        Cloud c = new Cloud();
        c.on = on instanceof LivingEntity ? on : null;
        c.dim = level.dimension();
        c.at = at;
        c.kind = kind;
        c.owner = owner == null ? null : owner.getUUID();
        c.ownerRef = owner;
        c.baseDamage = baseDamage;
        if (kind == ArrowKind.VOLLEY) {
            c.seed = level.getRandom().nextLong();
            java.util.Random r = new java.util.Random(c.seed);
            c.wind = r.nextDouble() * Math.PI * 2;
            c.drops = new int[ArrowKind.VOLLEY_COUNT];
            for (int i = 0; i < c.drops.length; i++) {
                // 처음 한 발은 바로 (0.1초 뒤), 나머지는 1.5초 안에 흩어지게 — 앞쪽이 조금 더 빽빽 (빗발이 쏟아지다 잦아듦)
                c.drops[i] = ArrowKind.VOLLEY_DELAY + (i == 0 ? 0 : (int) Math.round(ArrowKind.VOLLEY_WINDOW * Math.pow(r.nextDouble(), 1.2)));
            }
        }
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
                    for (int i = 0; i < c.drops.length; i++) {
                        if (c.drops[i] == c.age) rain(level, c, owner, i);
                    }
                    if (c.age >= ArrowKind.VOLLEY_DELAY + ArrowKind.VOLLEY_WINDOW) done.add(c);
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

    /**
     * 화살비의 한 발 (4.4.0 · 4.5.2): 앞의 몇 발 (VOLLEY_FOCUS) 은 맞은 곳 둘레 (VOLLEY_FOCUS_RADIUS — 몹을 맞혔으면 그 몹의 지금 자리) 로,
     * 나머지는 반경 VOLLEY_RADIUS 안의 고르게 흩어진 자리 (넓이로 고르게 — 반지름은 √) 로, 10 ~ 13칸 위에서 떨어짐.
     * 4.5.2 (사용자 12-10 17:41 「완전 수직보다는 좀 랜덤하게」): 화살비마다 바람 방향 하나, 한 발마다 8 ~ 22° 비스듬히 (방향 ±25°) —
     * 떨어질 자리가 그대로 되도록 바람 위쪽에서 출발. 가는 길이 막히면 (천장 · 벽) 곧게, 천장 밑에서.
     * 화살비 그림의 화살 (EffectArrow.child — 효과 없음 · 줍지 못함), 한 발 피해 VOLLEY_DAMAGE (무적 무시 · 보스 절반은 ArrowEvents).
     */
    private static void rain(ServerLevel level, Cloud c, Entity owner, int i) {
        java.util.Random rng = new java.util.Random(c.seed * 31 + i * 7919L);
        double cx = c.at.x, cz = c.at.z, baseY = c.at.y;
        boolean focus = i < ArrowKind.VOLLEY_FOCUS;
        if (focus && c.on != null && c.on.isAlive() && c.on.level() == level && c.on.distanceToSqr(c.at) < 16 * 16) {
            cx = c.on.getX();
            cz = c.on.getZ();
            baseY = c.on.getY() + 0.1;
        }
        double a = Math.PI * 2 * rng.nextDouble();
        double r = (focus ? ArrowKind.VOLLEY_FOCUS_RADIUS : ArrowKind.VOLLEY_RADIUS) * Math.sqrt(rng.nextDouble());
        double x = cx + Math.cos(a) * r, z = cz + Math.sin(a) * r;
        double high = ArrowKind.VOLLEY_HEIGHT + ArrowKind.VOLLEY_HEIGHT_JITTER * rng.nextDouble();
        double vy = -1.7 - rng.nextDouble() * 0.2;
        double tilt = Math.toRadians(ArrowKind.VOLLEY_TILT_MIN + (ArrowKind.VOLLEY_TILT_MAX - ArrowKind.VOLLEY_TILT_MIN) * rng.nextDouble());
        double dir = c.wind + Math.toRadians((rng.nextDouble() * 2 - 1) * ArrowKind.VOLLEY_WIND_SPREAD);
        double vh = Math.abs(vy) * Math.tan(tilt);
        // 떨어지는 동안 옆으로 가는 거리 (화살의 틱: 움직이고 → 0.99 → 중력 0.05)
        double drift = 0, fall = 0, sy = vy, sh = vh;
        for (int t = 0; t < 40 && fall < high; t++) {
            fall -= sy;
            drift += sh;
            sh *= 0.99;
            sy = sy * 0.99 - 0.05;
        }
        double sx = x - Math.cos(dir) * drift, sz = z - Math.sin(dir) * drift, top = baseY + high;
        boolean slanted = clearPath(level, sx, top, sz, x, baseY + 0.5, z);
        if (!slanted) {
            sx = x;
            sz = z;
            vh = 0;
            for (int y = (int) Math.floor(baseY) + 1; y <= (int) Math.floor(baseY + high); y++) {
                if (!level.getBlockState(BlockPos.containing(x, y, z)).getCollisionShape(level, BlockPos.containing(x, y, z)).isEmpty()) {
                    top = Math.max(baseY + 0.5, y - 1.2);   // 천장 바로 밑 (맞은 자리보다 낮아지지는 않게)
                    break;
                }
            }
        }
        EffectArrow ar = EffectArrow.child(level, sx, top, sz, ArrowKind.VOLLEY, VOLLEY_CHILD);
        ar.setOwner(owner);
        ar.setDeltaMovement(Math.cos(dir) * vh + (rng.nextDouble() - 0.5) * 0.04, vy, Math.sin(dir) * vh + (rng.nextDouble() - 0.5) * 0.04);
        ar.setBaseDamage(c.baseDamage * ArrowKind.VOLLEY_DAMAGE);
        level.addFreshEntity(ar);
        if (i % 3 == 0) {
            level.playSound(null, sx, top, sz, net.minecraft.sounds.SoundEvents.ARROW_SHOOT, net.minecraft.sounds.SoundSource.PLAYERS, 0.6F, 0.55F + rng.nextFloat() * 0.25F);
        }
        rainedForTest++;
        if (AIMS_FOR_TEST.size() < 256) AIMS_FOR_TEST.add(new double[]{x, z, focus ? 1 : 0, slanted ? Math.toDegrees(tilt) : 0, cx, cz});
    }

    /** 출발 자리에서 떨어질 자리까지 막힌 블록이 없는가 (0.5칸마다). */
    private static boolean clearPath(ServerLevel level, double x0, double y0, double z0, double x1, double y1, double z1) {
        double dx = x1 - x0, dy = y1 - y0, dz = z1 - z0;
        int n = Math.max(1, (int) Math.ceil(Math.sqrt(dx * dx + dy * dy + dz * dz) / 0.5));
        for (int k = 0; k <= n; k++) {
            double t = k / (double) n;
            BlockPos bp = BlockPos.containing(x0 + dx * t, y0 + dy * t, z0 + dz * t);
            if (!level.isLoaded(bp)) return false;
            if (!level.getBlockState(bp).getCollisionShape(level, bp).isEmpty()) return false;
        }
        return true;
    }

    /** 시험용 (4.5.2): 떨군 자리 {x, z, 맞은 곳이면 1, 기운 각 (곧으면 0), 맞은 곳 x, z}. */
    public static final List<double[]> AIMS_FOR_TEST = new ArrayList<>();

    /** 시험용: 떨어진 화살비 수. */
    public static volatile int rainedForTest;
}
