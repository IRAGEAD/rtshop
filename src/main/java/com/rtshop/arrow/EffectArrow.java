package com.rtshop.arrow;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobType;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.WallTorchBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.UUID;

/**
 * 4.0.0 효과 화살 (사용자 12-08 「효과가 있는 여러 화살 · 바닐라 화살과 별개의 능력」): 한 엔티티 종류에 효과 종류(KIND)를 실어 보낸다.
 * 효과는 서버에서만: 맞힌 뒤(doPostHurtEffects) · 블록에 꽂힐 때(onHitBlock) · 날아가는 동안(분열). 피해를 바꾸는 둘(관통의 방어 절반 · 표식)은 ArrowEvents.
 */
public class EffectArrow extends AbstractArrow {
    private static final EntityDataAccessor<Byte> KIND = SynchedEntityData.defineId(EffectArrow.class, EntityDataSerializers.BYTE);
    /** 4.4.0 로켓 추진: 0 = 점화 안 함 (덜 당김 · 디스펜서 · 곁 화살), 1 = 점화 기다림, 2 = 타는 중, 3 = 다 탐. 화면 쪽 소리 · 불꽃이 봄. */
    private static final EntityDataAccessor<Byte> ROCKET = SynchedEntityData.defineId(EffectArrow.class, EntityDataSerializers.BYTE);
    /** 4.4.0 로켓 추진: 쏜 빠르기 (칸/틱) — 화면 쪽이 지금 빠르기와 견줘 「얼마나 빨라졌나」 를 셈. */
    private static final EntityDataAccessor<Float> ROCKET_V0 = SynchedEntityData.defineId(EffectArrow.class, EntityDataSerializers.FLOAT);
    /** 4.5.2 도탄: 남은 튕김 수를 화면 쪽에도 (화면 쪽 화살도 같은 자리에서 튕겨 벽에 박혀 보이지 않게). */
    private static final EntityDataAccessor<Byte> BOUNCES = SynchedEntityData.defineId(EffectArrow.class, EntityDataSerializers.BYTE);
    public static final byte ROCKET_NONE = 0, ROCKET_ARMED = 1, ROCKET_BURNING = 2, ROCKET_SPENT = 3;
    /** 분열을 했는가 · 폭발/번개가 터졌는가 (한 번만). */
    private boolean split, burst;
    /** 분열 화살이 위아래로 퍼지는가 (바퀴에서 「분열 · 세로」를 고르고 쏜 것). */
    private boolean vertical;
    /** 날아간 틱 수 (세계가 올리는 tickCount 대신 — 분열이 갈라지는 때). */
    private int flight;
    /** 4.1.2 분열: 쏠 때 잰 조준점까지의 거리 (없으면 −1 — 예전처럼 1틱에 갈라짐) · 갈라질 거리 · 쏜 자리. */
    private double aimDist = -1, splitAt = -1;
    private Vec3 from;
    /** 4.4.0 (사용자 12-09 16:08 「여러 화살들의 모습이 … 날아갈 때 제대로」): 분열 곁 화살 · 화살비 한 발 = 부모 화살의 그림으로 날아가되 효과는 없음. */
    private boolean child;
    /** 4.4.0 도탄: 남은 튕김. */
    private int bounces;
    /** 4.4.0 로켓 추진: 쏜 뒤의 틱 · 쏜 방향 · 쏜 빠르기 · 점화할 때의 빠르기. */
    private int rocketTick;
    private Vec3 rocketDir;
    private double rocketV0, rocketIgnite;

    public EffectArrow(EntityType<? extends EffectArrow> type, Level level) {
        super(type, level);
    }

    public EffectArrow(Level level, LivingEntity shooter, ArrowKind kind) {
        super(EffectArrows.EFFECT_ARROW.get(), shooter, level);
        setKind(kind);
    }

    /** 분열 화살: 위아래로 퍼질지 (쏠 때 쏜 사람이 바퀴에서 고른 쪽). */
    public void setVertical(boolean v) {
        vertical = v;
    }

    public boolean vertical() {
        return vertical;
    }

    /**
     * 4.1.2 (사용자 12-09 「조준한 곳에 맞춰 자동」): 쏜 사람의 눈에서 바라보는 쪽으로 SPLIT_AIM_RANGE 칸까지 블록 · 몹을 재어 조준점까지의 거리를 정한다.
     * 그 자리에서 곁 두 발이 SPLIT_WIDTH 칸씩 벌어지도록 갈라질 거리 = max(SPLIT_MIN, 거리 − SPLIT_WIDTH / tan(SPLIT_ANGLE)). 조준점이 없으면 예전처럼 (1틱).
     */
    public void aim(LivingEntity shooter) {
        Vec3 eye = shooter.getEyePosition(), look = shooter.getViewVector(1.0F);
        Vec3 end = eye.add(look.scale(ArrowKind.SPLIT_AIM_RANGE));
        double best = -1;
        BlockHitResult bh = level().clip(new net.minecraft.world.level.ClipContext(eye, end, net.minecraft.world.level.ClipContext.Block.COLLIDER,
                net.minecraft.world.level.ClipContext.Fluid.NONE, shooter));
        if (bh.getType() == net.minecraft.world.phys.HitResult.Type.BLOCK) {
            best = bh.getLocation().distanceTo(eye);
            end = bh.getLocation();
        }
        EntityHitResult eh = net.minecraft.world.entity.projectile.ProjectileUtil.getEntityHitResult(level(), shooter, eye, end,
                shooter.getBoundingBox().expandTowards(look.scale(ArrowKind.SPLIT_AIM_RANGE)).inflate(1.0),
                e -> e instanceof LivingEntity && e.isAlive() && !e.isSpectator() && e.isPickable() && e != shooter);
        if (eh != null) best = eh.getLocation().distanceTo(eye);
        aimAt(best);
    }

    /** 조준점까지의 거리로 갈라질 거리를 정한다 (시험에서도 씀). 거리 ≤ 0 이면 조준점 없음. */
    public void aimAt(double dist) {
        from = position();
        aimDist = dist > 0 ? dist : -1;
        splitAt = aimDist < 0 ? -1 : Math.max(ArrowKind.SPLIT_MIN, aimDist - ArrowKind.SPLIT_WIDTH / Math.tan(Math.toRadians(ArrowKind.SPLIT_ANGLE)));
    }

    public double splitAtForTest() {
        return splitAt;
    }

    public EffectArrow(Level level, double x, double y, double z, ArrowKind kind) {
        super(EffectArrows.EFFECT_ARROW.get(), x, y, z, level);
        setKind(kind);
    }

    private void setKind(ArrowKind k) {
        entityData.set(KIND, (byte) k.ordinal());
        if (k == ArrowKind.FIRE) setSecondsOnFire(100);   // 불붙은 화살 (바닐라: 맞은 것을 5초 동안 태움, 물 · 비에서 꺼짐)
        if (k == ArrowKind.PIERCE) setPierceLevel(ArrowKind.PIERCE_LEVEL);
        if (k == ArrowKind.RICOCHET) setBounces(ArrowKind.RICOCHET_BOUNCES);
    }

    /** 4.4.0: 분열 곁 화살 · 화살비 한 발 (그 화살의 그림, 효과 없음 · 줍지 못함). */
    public static EffectArrow child(Level level, double x, double y, double z, ArrowKind kind, String tag) {
        EffectArrow a = new EffectArrow(level, x, y, z, kind);
        a.child = true;
        a.split = true;
        a.burst = true;
        a.setBounces(0);
        a.setSecondsOnFire(0);
        a.clearFire();
        a.setPierceLevel((byte) 0);
        a.pickup = Pickup.CREATIVE_ONLY;
        a.getPersistentData().putBoolean(tag, true);
        return a;
    }

    public boolean isChild() {
        return child;
    }

    /** 바닐라는 주인이 정해질 때 줍기를 다시 정한다 (생존 모드의 사람이면 주울 수 있게) — 곁 화살 · 화살비 한 발은 그래도 줍지 못함. */
    @Override
    public void setOwner(Entity owner) {
        super.setOwner(owner);
        if (child) pickup = Pickup.CREATIVE_ONLY;
    }

    /** 꽂혀 있는가 (화면 쪽에서도 바닐라가 셈). */
    public boolean stuck() {
        return inGround;
    }

    public byte rocketState() {
        return entityData.get(ROCKET);
    }

    public float rocketV0() {
        return entityData.get(ROCKET_V0);
    }

    /** 로켓의 지금 빠르기 0 (점화할 때) ~ 1 (가장 빠를 때) — 소리 높이 · 피해 · 꿰뚫음이 따름. */
    public static double rocketNorm(double speed, double v0) {
        if (v0 <= 0.01) return 0;
        double max = Math.min(ArrowKind.ROCKET_MAX_SPEED, v0 * ArrowKind.ROCKET_MAX_MUL), low = v0 * 0.9;
        return Math.max(0, Math.min(1, (speed - low) / Math.max(0.01, max - low)));
    }

    public double rocketNormNow() {
        return rocketNorm(getDeltaMovement().length(), rocketV0());
    }

    /** 4.4.0 로켓의 힘 0 ~ 1 (피해 ×1 ~ ×2 · 꿰뚫음 · 방어 무시): 빠르기가 ROCKET_FULL_AT 만큼 오르면 1 (약 1초 · 78칸). 소리 높이는 빠르기(rocketNorm)를 따름. */
    public static double rocketPower(double speed, double v0) {
        return Math.min(1.0, rocketNorm(speed, v0) / ArrowKind.ROCKET_FULL_AT);
    }

    public double rocketPowerNow() {
        return rocketPower(getDeltaMovement().length(), rocketV0());
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(KIND, (byte) 0);
        entityData.define(ROCKET, ROCKET_NONE);
        entityData.define(ROCKET_V0, 0F);
        entityData.define(BOUNCES, (byte) 0);
    }

    /** 4.5.2: 남은 튕김 수 (서버 = 이 칸 · 보내는 값 둘 다). */
    private void setBounces(int n) {
        bounces = n;
        entityData.set(BOUNCES, (byte) Math.max(0, Math.min(127, n)));
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (BOUNCES.equals(key) && level().isClientSide) localBounces = entityData.get(BOUNCES);   // 서버가 센 것이 맞음
    }

    public ArrowKind kind() {
        return ArrowKind.byIndex(entityData.get(KIND));
    }

    @Override
    protected ItemStack getPickupItem() {
        return child ? ItemStack.EMPTY : new ItemStack(EffectArrows.item(kind()));
    }

    // ------------------------------------------------------------------ 날아가는 동안

    @Override
    public void tick() {
        if (pendingBounce != null) {   // 4.5.2 도탄: 튕긴 다음 틱부터 튕긴 쪽으로 (바닐라가 막힘 · 맞음을 살피며 움직임)
            setDeltaMovement(pendingBounce);
            pendingBounce = null;
            hasImpulse = true;
        }
        if (!level().isClientSide && kind() == ArrowKind.ROCKET && !child) rocketBefore();
        if (isRemoved()) return;
        super.tick();
        if (!level().isClientSide && pendingBounce != null) hasImpulse = false;   // 4.5.2: 튕긴 틱의 잠깐 멈춘 빠르기는 보내지 않음 (다음 틱에 튕긴 빠르기를 보냄)
        if (level().isClientSide) {
            if (kind() == ArrowKind.ROCKET) {
                // 4.4.2: 로켓의 화면 쪽 (소리 · 꼬리) 은 client/ProjectileWatch 가 화면 틱마다 돌봄 (이 화살의 틱을 건너뛰는 모드가 있어도)
            } else if (!inGround && tickCount % 2 == 0) {
                trail();
            }
            return;
        }
        if (!inGround) flight++;
        if (child) return;
        if (kind() == ArrowKind.SPLIT && !split && !inGround && isAlive()
                && (splitAt < 0 || from == null ? flight >= ArrowKind.SPLIT_AT_TICK : position().distanceTo(from) >= splitAt)) {
            split = true;
            doSplit();
        }
        // 4.4.0 산탄: 쏘자마자 (첫 틱에) 여덟 알로 퍼짐
        if (kind() == ArrowKind.SCATTER && !burst && isAlive()) {
            burst = true;
            scatter();
        }
    }

    // ------------------------------------------------------------------ 4.4.0 로켓 추진

    /**
     * 바닐라가 움직이기 전에 이번 틱의 빠르기를 정한다 (서버). 끝까지 당겨 쏜 것 (치명 화살) 만: 쏜 순간부터 중력 없이 쏜 방향 그대로, 0.5초 뒤 점화 →
     * 1.5초에 걸쳐 쏜 빠르기의 4배까지 (천천히 붙다 빨라짐) → 점화 뒤 3초에 다 타서 보통 화살 (중력 · 공기). 날아가는 동안은 매 틱 자리 · 빠르기를 보내
     * 화면 쪽이 화살을 놓치지 않게 (hasImpulse). 다음 자리가 서버가 움직이게 두는 곳 밖이면 「피식」 꺼져 사라짐 (공중에 멈춰 있지 않게).
     */
    private void rocketBefore() {
        if (inGround) return;
        byte st = entityData.get(ROCKET);
        if (rocketTick == 0 && st == ROCKET_NONE) {
            Vec3 v = getDeltaMovement();
            double sp = v.length();
            if (isCritArrow() && sp > 0.5) {
                rocketDir = v.normalize();
                rocketV0 = sp;
                entityData.set(ROCKET_V0, (float) sp);
                entityData.set(ROCKET, ROCKET_ARMED);
                setNoGravity(true);
                st = ROCKET_ARMED;
            }
        }
        rocketTick++;
        if (st == ROCKET_NONE || st == ROCKET_SPENT || rocketDir == null) return;
        if (st == ROCKET_ARMED) {
            if (rocketTick > ArrowKind.ROCKET_IGNITE) {
                ignite();
                st = ROCKET_BURNING;
            } else {
                setDeltaMovement(rocketDir.scale(getDeltaMovement().length()));
            }
        }
        if (st == ROCKET_BURNING) {
            int t = rocketTick - ArrowKind.ROCKET_IGNITE;
            if (t > ArrowKind.ROCKET_BURN) {
                burnOut(false);
                return;
            }
            double max = Math.min(ArrowKind.ROCKET_MAX_SPEED, rocketV0 * ArrowKind.ROCKET_MAX_MUL);
            double u = Math.min(1.0, t / (double) ArrowKind.ROCKET_RAMP);
            double speed = rocketIgnite + (max - rocketIgnite) * (1 - (1 - u) * (1 - u));
            setDeltaMovement(rocketDir.scale(speed));
            double pw = rocketPower(speed, rocketV0);
            byte pierce = (byte) (pw >= ArrowKind.ROCKET_PIERCE_2 ? 2 : pw >= ArrowKind.ROCKET_PIERCE_1 ? 1 : 0);
            if (getPierceLevel() < pierce) setPierceLevel(pierce);
        }
        if (level() instanceof ServerLevel sl && !sl.isPositionEntityTicking(BlockPos.containing(position().add(getDeltaMovement())))) {
            fizzle(sl);
            return;
        }
        hasImpulse = true;
    }

    private void ignite() {
        entityData.set(ROCKET, ROCKET_BURNING);
        rocketIgnite = Math.max(0.5, getDeltaMovement().length());
        level().playSound(null, getX(), getY(), getZ(), ArrowSounds.ROCKET_IGNITE.get(), SoundSource.PLAYERS, (float) (ArrowKind.ROCKET_HEAR / 16.0), 1.0F);
        if (level() instanceof ServerLevel sl) {
            sl.sendParticles(ParticleTypes.FLASH, getX(), getY(), getZ(), 1, 0, 0, 0, 0);
            sl.sendParticles(ParticleTypes.LARGE_SMOKE, getX(), getY(), getZ(), 6, 0.15, 0.15, 0.15, 0.02);
            sl.sendParticles(ParticleTypes.FLAME, getX(), getY(), getZ(), 10, 0.1, 0.1, 0.1, 0.06);
        }
        ignitedForTest++;
    }

    /** 다 탐: 그 뒤 보통 화살처럼 (중력 · 공기). 꽂혀서 꺼질 때는 남은 불을 뿜다 꺼지는 소리. */
    private void burnOut(boolean stuckNow) {
        entityData.set(ROCKET, ROCKET_SPENT);
        setNoGravity(false);
        if (stuckNow) {
            level().playSound(null, getX(), getY(), getZ(), ArrowSounds.ROCKET_SPUTTER.get(), SoundSource.PLAYERS, (float) (ArrowKind.ROCKET_HIT_HEAR / 16.0), 1.0F);
        } else {
            level().playSound(null, getX(), getY(), getZ(), ArrowSounds.ROCKET_FIZZLE.get(), SoundSource.PLAYERS, (float) (ArrowKind.ROCKET_HIT_HEAR / 16.0), 1.0F);
        }
    }

    /** 서버가 움직이게 두지 않는 곳에 닿음: 「피식」 꺼져 사라짐. */
    private void fizzle(ServerLevel sl) {
        sl.playSound(null, getX(), getY(), getZ(), ArrowSounds.ROCKET_FIZZLE.get(), SoundSource.PLAYERS, (float) (ArrowKind.ROCKET_HIT_HEAR / 16.0), 1.0F);
        sl.sendParticles(ParticleTypes.SMOKE, getX(), getY(), getZ(), 8, 0.1, 0.1, 0.1, 0.02);
        fizzledForTest++;
        discard();
    }

    /** 로켓이 맞힌 것의 재질 (소리): 0 몸 · 1 나무 · 2 돌 · 3 쇠 · 4 흙 · 모래. */
    public static int material(Entity e) {
        if (e instanceof net.minecraft.world.entity.animal.IronGolem || e instanceof net.minecraft.world.entity.monster.Shulker) return 3;
        if (e instanceof net.minecraft.world.entity.monster.Slime) return 4;
        return 0;
    }

    public static int material(Level level, BlockPos pos, Entity by) {
        BlockState st = level.getBlockState(pos);
        String s = st.getSoundType(level, pos, by).getBreakSound().getLocation().getPath();
        if (s.contains("wood") || s.contains("bamboo") || s.contains("ladder") || s.contains("scaffold") || s.contains("barrel") || s.contains("chiseled_bookshelf")) return 1;
        if (s.contains("metal") || s.contains("anvil") || s.contains("copper") || s.contains("netherite") || s.contains("chain") || s.contains("lantern")
                || s.contains("iron") || s.contains("lodestone")) return 3;
        if (s.contains("grass") || s.contains("gravel") || s.contains("sand") || s.contains("snow") || s.contains("wool") || s.contains("dirt") || s.contains("mud")
                || s.contains("moss") || s.contains("soul_s") || s.contains("slime") || s.contains("honey") || s.contains("crop") || s.contains("nylium")
                || s.contains("fungus") || s.contains("roots") || s.contains("azalea") || s.contains("leaves") || s.contains("vine") || s.contains("wart")
                || s.contains("sponge")) return 4;
        return 2;
    }

    /** 로켓의 맞는 소리 (재질 · 빠르기) — 48칸, 멀리서 맞힌 쏜 사람에게는 작은 알림. */
    private void rocketHitSound(Vec3 at, int material, double sn, boolean entityHit) {
        level().playSound(null, at.x, at.y, at.z, ArrowSounds.hit(material, sn), SoundSource.PLAYERS, (float) (ArrowKind.ROCKET_HIT_HEAR / 16.0), 1.0F);
        if (entityHit && getOwner() instanceof ServerPlayer sp && sp.position().distanceTo(at) > ArrowKind.ROCKET_CONFIRM_FAR) {
            sp.playNotifySound(ArrowSounds.confirm(sn), SoundSource.PLAYERS, 0.7F, 1.0F);
            confirmedForTest++;
        }
        lastRocketHitForTest = ArrowSounds.MATERIALS[material] + "_" + ArrowSounds.level(sn);
    }

    /** 시험용: 점화 · 꺼짐 · 알림 수와 마지막 맞는 소리 (재질_세기). */
    public static volatile int ignitedForTest, fizzledForTest, confirmedForTest;
    public static volatile String lastRocketHitForTest = "";

    // ------------------------------------------------------------------ 4.4.0 산탄

    /** 여덟 알을 12° 안으로 (가운데 한 알 + 둘레 일곱, 조금씩 흩어지게) · 한 알 피해 30% · 쏜 자리에 작은 연기 「퍽」. 화살은 사라짐. */
    private void scatter() {
        Vec3 v = getDeltaMovement();
        double sp = v.length();
        if (sp < 0.2 || !(level() instanceof ServerLevel sl)) {
            discard();
            return;
        }
        Vec3 dir = v.normalize();
        Vec3 up = Math.abs(dir.y) > 0.95 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0);
        Vec3 a = dir.cross(up).normalize(), b = dir.cross(a).normalize();
        double half = Math.toRadians(ArrowKind.SCATTER_CONE / 2.0);
        UUID volley = UUID.randomUUID();
        for (int i = 0; i < ArrowKind.SCATTER_PELLETS; i++) {
            double ang = i == 0 ? 0 : half * Math.sqrt(0.3 + 0.7 * random.nextDouble());
            double rot = i == 0 ? 0 : Math.PI * 2 * (i - 1 + random.nextDouble() * 0.5) / (ArrowKind.SCATTER_PELLETS - 1);
            Vec3 d = dir.scale(Math.cos(ang)).add(a.scale(Math.sin(ang) * Math.cos(rot))).add(b.scale(Math.sin(ang) * Math.sin(rot))).normalize();
            ScatterPellet p = new ScatterPellet(sl, this, getOwner(), d.scale(sp), getBaseDamage() * ArrowKind.SCATTER_DAMAGE, volley);
            sl.addFreshEntity(p);
        }
        sl.playSound(null, getX(), getY(), getZ(), ArrowSounds.SCATTER_SHOT.get(), SoundSource.PLAYERS, 1.5F, 1.0F);
        sl.sendParticles(ParticleTypes.SMOKE, getX(), getY(), getZ(), 6, 0.1, 0.1, 0.1, 0.03);
        sl.sendParticles(ParticleTypes.CRIT, getX(), getY(), getZ(), 6, 0.1, 0.1, 0.1, 0.3);
        scatteredForTest++;
        discard();
    }

    public static volatile int scatteredForTest;

    /**
     * 분열: 곁으로 두 발 (가로 = 좌우, 세로 = 위아래, 피해 SPLIT_SIDE_DAMAGE, 줍지 못함). 조준점이 있으면 남은 거리로 각도를 재어 그 자리에서 SPLIT_WIDTH 칸씩 벌어지게
     * (멀면 약 8도, 가까우면 넓게 — 최대 SPLIT_MAX_ANGLE), 없으면 8도.
     */
    private void doSplit() {
        Vec3 v = getDeltaMovement();
        if (v.lengthSqr() < 0.01) return;
        float ang = splitAngle(aimDist < 0 || from == null ? -1 : aimDist - position().distanceTo(from));
        for (int s : new int[]{-1, 1}) {
            // 4.4.0: 곁 화살도 분열 화살의 그림으로 날아감 (효과 없음 · 줍지 못함)
            EffectArrow a = child(level(), getX(), getY(), getZ(), ArrowKind.SPLIT, EffectArrows.SPLIT_CHILD);
            a.setOwner(getOwner());
            a.setDeltaMovement(vertical ? pitched(v, ang * s) : v.yRot((float) Math.toRadians(ang * s)));
            a.setBaseDamage(getBaseDamage() * ArrowKind.SPLIT_SIDE_DAMAGE);
            a.setCritArrow(isCritArrow());
            level().addFreshEntity(a);
        }
        level().playSound(null, getX(), getY(), getZ(), SoundEvents.ARROW_SHOOT, SoundSource.PLAYERS, 0.5F, 1.6F);
    }

    /** 남은 거리(조준점까지)에서 곁 화살이 SPLIT_WIDTH 칸 벌어지는 각도 (남은 거리가 없으면 −1 → 8도). */
    public static float splitAngle(double left) {
        if (left < 0) return ArrowKind.SPLIT_ANGLE;
        if (left < 0.5) return ArrowKind.SPLIT_MAX_ANGLE;
        return (float) Math.min(ArrowKind.SPLIT_MAX_ANGLE, Math.toDegrees(Math.atan(ArrowKind.SPLIT_WIDTH / left)));
    }

    /** v 를 날아가는 방향의 옆 축(수평)으로 deg 도 돌린다 = 위아래로 꺾음 (거의 수직이면 x 축으로). */
    static Vec3 pitched(Vec3 v, float deg) {
        Vec3 axis = new Vec3(-v.z, 0, v.x);
        if (axis.lengthSqr() < 1e-6) axis = new Vec3(1, 0, 0);
        axis = axis.normalize();
        double a = Math.toRadians(deg), cos = Math.cos(a), sin = Math.sin(a);
        // 로드리게스 회전: v cos + (k × v) sin + k (k · v)(1 − cos)
        Vec3 cross = axis.cross(v);
        return v.scale(cos).add(cross.scale(sin)).add(axis.scale(axis.dot(v) * (1 - cos)));
    }

    private void trail() {
        ParticleOptions p = switch (kind()) {
            case TORCH -> ParticleTypes.SMALL_FLAME;
            case GUST -> ParticleTypes.CLOUD;
            case DOUSE -> ParticleTypes.FALLING_WATER;
            case SMOKE -> ParticleTypes.SMOKE;
            case VENOM -> new DustParticleOptions(new Vector3f(0.55F, 0.3F, 0.8F), 1.0F);
            case LEECH -> new DustParticleOptions(new Vector3f(0.7F, 0.08F, 0.15F), 1.0F);
            case VOLLEY -> ParticleTypes.CRIT;
            case FIRE -> ParticleTypes.FLAME;
            case FROST -> ParticleTypes.SNOWFLAKE;
            case HOLY -> ParticleTypes.END_ROD;
            case PIERCE, SPLIT -> ParticleTypes.CRIT;
            case SNARE -> ParticleTypes.ITEM_SLIME;
            case MARK -> new DustParticleOptions(new Vector3f(0.95F, 0.2F, 0.25F), 1.0F);
            case BLAST -> ParticleTypes.SMOKE;
            case STORM -> ParticleTypes.ELECTRIC_SPARK;
            case ROCKET, SCATTER -> ParticleTypes.SMOKE;
            case MINE -> new DustParticleOptions(new Vector3f(0.45F, 0.48F, 0.3F), 0.8F);
            case RICOCHET -> new DustParticleOptions(new Vector3f(0.45F, 0.92F, 0.96F), 0.9F);
        };
        level().addParticle(p, getX(), getY(), getZ(), 0, 0, 0);
    }

    // ------------------------------------------------------------------ 맞힘

    @Override
    protected void onHitEntity(EntityHitResult r) {
        ArrowKind k = kind();
        Entity target = r.getEntity();
        double keep = getBaseDamage();
        if (child) {
            super.onHitEntity(r);
            if (!level().isClientSide && target instanceof Player pl && getPierceLevel() <= 0) StuckArrows.hit(pl, k);
            return;
        }
        if (k == ArrowKind.HOLY && target instanceof LivingEntity le && le.getMobType() == MobType.UNDEAD) {
            setBaseDamage(keep * ArrowKind.HOLY_MUL);
        }
        if (k == ArrowKind.DOUSE && target instanceof LivingEntity le && fireMob(le)) {
            setBaseDamage(keep * ArrowKind.DOUSE_MUL);
        }
        // 4.4.0 로켓 추진: 피해 = 끝까지 당긴 보통 화살 × (1 ~ 2, 힘을 따라) — 바닐라는 「빠르기(float) × 기본 피해」 의 올림이라 지금 빠르기로 나눠 맞춤
        // (아주 조금 덜어 소수점 오차로 1 이 더 올라가지 않게)
        boolean rocket = k == ArrowKind.ROCKET && entityData.get(ROCKET) != ROCKET_NONE && rocketV0 > 0.01;
        double sn = 0;
        if (rocket) {
            double speed = Math.max(0.01, (float) getDeltaMovement().length());
            sn = rocketPower(speed, rocketV0);
            setBaseDamage(keep * rocketV0 * (1 + sn * (ArrowKind.ROCKET_DAMAGE_MAX - 1)) / speed - 1e-6);
            setSilent(true);   // 바닐라의 「툭」 대신 로켓의 맞는 소리
        }
        float before = target instanceof LivingEntity le ? le.getHealth() + le.getAbsorptionAmount() : 0;
        super.onHitEntity(r);
        setBaseDamage(keep);
        if (rocket) setSilent(false);
        if (level().isClientSide) return;
        if (rocket) {
            Vec3 at = target.position().add(0, target.getBbHeight() * 0.6, 0);
            rocketHitSound(at, material(target), sn, true);
            if (level() instanceof ServerLevel sl) sl.sendParticles(ParticleTypes.CRIT, at.x, at.y, at.z, 10, 0.2, 0.2, 0.2, 0.4);
            // 막혀서 튕겨 나왔으면 (방패 · 무적) 더 타지 않음 — 다시 앞으로 밀려 같은 것을 거듭 치지 않게
            if (!isRemoved() && rocketDir != null && getDeltaMovement().dot(rocketDir) <= 0 && entityData.get(ROCKET) != ROCKET_SPENT) {
                burnOut(false);
            }
        }
        if (k == ArrowKind.LEECH && target instanceof LivingEntity le && getOwner() instanceof LivingEntity shooter && shooter.isAlive()) {
            float dealt = Math.max(0, before - (le.isAlive() ? le.getHealth() + le.getAbsorptionAmount() : 0));
            float heal = Math.min(ArrowKind.LEECH_MAX, dealt * (float) ArrowKind.LEECH_SHARE * (le instanceof Player ? 0.5F : 1.0F));
            if (heal > 0) {
                shooter.heal(heal);
                burstFx(new DustParticleOptions(new Vector3f(0.7F, 0.08F, 0.15F), 1.2F), shooter, 6);
            }
        }
        Vec3 mid = target.position().add(0, target.getBbHeight() * 0.5, 0);
        if (k == ArrowKind.BLAST || k == ArrowKind.STORM) {
            impact(mid, target);
        } else if (k == ArrowKind.VENOM || k == ArrowKind.SMOKE || k == ArrowKind.VOLLEY) {
            lingerOn = target;   // 4.5.2 화살비: 맞힌 몹을 따라 그 몹 위에도 떨어짐
            linger(target.position().add(0, 0.1, 0));
        } else if (k == ArrowKind.DOUSE) {
            douse(mid);
        }
        // 4.4.0: 사람 몸에 꽂힌 화살의 그림 (StuckArrows 가 맞힌 종류를 기억)
        if (target instanceof Player pl && getPierceLevel() <= 0) StuckArrows.hit(pl, k);
    }

    /** 불에 강한 몹 (물 화살이 더 셈): 불 면역 · 물에 약한 것(블레이즈 · 엔더맨 · 스트라이더 …). */
    static boolean fireMob(LivingEntity e) {
        return e.fireImmune() || e.isSensitiveToWater();
    }

    /** 독구름 · 연막 · 화살비: 꽂힌 자리에 남는 효과를 맡기고 화살은 사라진다 (한 번만). */
    /** 4.5.2: 맞힌 몹 (화살비가 그 몹을 따라 떨어짐) — 블록에 꽂혔으면 null. */
    private Entity lingerOn;

    private void linger(Vec3 at) {
        if (burst || !(level() instanceof ServerLevel sl)) return;
        burst = true;
        ArrowClouds.add(sl, at, kind(), getOwner(), getBaseDamage(), lingerOn);
        if (kind() == ArrowKind.SMOKE) sl.playSound(null, at.x, at.y, at.z, SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 0.8F, 0.7F);
        if (kind() == ArrowKind.VENOM) sl.playSound(null, at.x, at.y, at.z, SoundEvents.SLIME_SQUISH, SoundSource.PLAYERS, 0.8F, 0.6F);
        lastImpactForTest = at;
        discard();
    }

    /** 물: 둘레의 불(블록 · 불붙은 것)을 끔. 블록은 불 블록만 지운다 (땅 권한과 상관없이 — 불을 끄는 일뿐). */
    private void douse(Vec3 at) {
        if (!(level() instanceof ServerLevel sl)) return;
        sl.sendParticles(ParticleTypes.SPLASH, at.x, at.y, at.z, 24, 0.6, 0.4, 0.6, 0.1);
        sl.playSound(null, at.x, at.y, at.z, SoundEvents.GENERIC_SPLASH, SoundSource.PLAYERS, 0.6F, 1.3F);
        for (LivingEntity e : sl.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(ArrowKind.DOUSE_RADIUS))) e.clearFire();
        BlockPos c = BlockPos.containing(at);
        for (BlockPos q : BlockPos.betweenClosed(c.offset(-1, -1, -1), c.offset(1, 1, 1))) {
            if (sl.getBlockState(q).is(net.minecraft.tags.BlockTags.FIRE)) sl.removeBlock(q, false);
        }
    }

    @Override
    protected void doPostHurtEffects(LivingEntity target) {
        super.doPostHurtEffects(target);
        if (level().isClientSide || child) return;
        boolean tough = EffectArrows.tough(target);
        switch (kind()) {
            case FROST -> {
                target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, tough ? ArrowKind.FROST_TICKS / 2 : ArrowKind.FROST_TICKS,
                        tough ? 0 : ArrowKind.FROST_AMP), getEffectSource());
                if (target.canFreeze()) target.setTicksFrozen(Math.max(target.getTicksFrozen(), target.getTicksRequiredToFreeze() + 40));
                target.clearFire();
                burstFx(ParticleTypes.SNOWFLAKE, target, 12);
            }
            case SNARE -> {
                target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, tough ? ArrowKind.SNARE_BOSS_TICKS : ArrowKind.SNARE_TICKS,
                        tough ? ArrowKind.SNARE_BOSS_AMP : ArrowKind.SNARE_AMP), getEffectSource());
                burstFx(ParticleTypes.ITEM_SLIME, target, 10);
            }
            case MARK -> {
                target.addEffect(new MobEffectInstance(MobEffects.GLOWING, ArrowKind.MARK_TICKS, 0), getEffectSource());
                EffectArrows.mark(target, ArrowKind.MARK_TICKS);
                burstFx(new DustParticleOptions(new Vector3f(0.95F, 0.2F, 0.25F), 1.4F), target, 12);
            }
            case HOLY -> {
                if (target.getMobType() == MobType.UNDEAD) burstFx(ParticleTypes.END_ROD, target, 8);
            }
            case GUST -> {
                Vec3 d = getDeltaMovement().multiply(1, 0, 1);
                if (d.lengthSqr() > 1e-6) {
                    d = d.normalize().scale(tough ? ArrowKind.GUST_PUSH_TOUGH : ArrowKind.GUST_PUSH);
                    double resist = Math.max(0, 1 - target.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.KNOCKBACK_RESISTANCE));
                    target.push(d.x * resist, (tough ? 0.1 : ArrowKind.GUST_LIFT) * resist, d.z * resist);
                    target.hurtMarked = true;
                }
                burstFx(ParticleTypes.CLOUD, target, 10);
            }
            case DOUSE -> target.clearFire();
            default -> {
            }
        }
    }

    @Override
    protected void onHitBlock(BlockHitResult r) {
        ArrowKind k = kind();
        if (!child && k == ArrowKind.RICOCHET && bouncesLeft() > 0 && getDeltaMovement().length() > ArrowKind.RICOCHET_MIN_SPEED) {
            ricochet(r);   // 4.5.2: 화면 쪽도 같은 자리에서 튕김 (전에는 화면 쪽만 벽에 박혀 멈춘 것처럼 보였음)
            return;
        }
        byte rocket = k == ArrowKind.ROCKET ? entityData.get(ROCKET) : ROCKET_NONE;
        double sn = rocket != ROCKET_NONE ? rocketPower(getDeltaMovement().length(), rocketV0) : 0;
        if (rocket != ROCKET_NONE) setSilent(true);
        super.onHitBlock(r);
        if (rocket != ROCKET_NONE) setSilent(false);
        if (level().isClientSide || child) return;
        if (rocket != ROCKET_NONE) {
            rocketHitSound(r.getLocation(), material(level(), r.getBlockPos(), this), sn, false);
            if (level() instanceof ServerLevel sl) sl.sendParticles(ParticleTypes.CRIT, r.getLocation().x, r.getLocation().y, r.getLocation().z, 8, 0.1, 0.1, 0.1, 0.3);
            if (rocket == ROCKET_BURNING || rocket == ROCKET_ARMED) burnOut(rocket == ROCKET_BURNING);
            setNoGravity(false);
        }
        if (k == ArrowKind.BLAST || k == ArrowKind.STORM) {
            impact(r.getLocation(), null);
        } else if (k == ArrowKind.VENOM || k == ArrowKind.SMOKE || k == ArrowKind.VOLLEY) {
            linger(r.getLocation());
        } else if (k == ArrowKind.DOUSE) {
            douse(r.getLocation());
        } else if (k == ArrowKind.TORCH) {
            placeTorch(r);
        } else if (k == ArrowKind.MINE) {
            placeMine(r);
        }
    }

    // ------------------------------------------------------------------ 4.4.0 도탄

    /**
     * 벽 · 바닥 · 천장에 닿으면 그 면에 비친 쪽으로 튕김 (빠르기 85%) — 맞은 자리에서 다시 날아감. 남은 튕김이 없으면 보통 화살처럼 꽂힘.
     * 「땅!」 + 불똥, 튕긴 자리에 짧은 빛 줄 (어디서 꺾였는지 보이게).
     */
    private void ricochet(BlockHitResult r) {
        Vec3 v = getDeltaMovement();
        net.minecraft.core.Vec3i n = r.getDirection().getNormal();
        Vec3 nn = new Vec3(n.getX(), n.getY(), n.getZ());
        Vec3 out = v.subtract(nn.scale(2 * v.dot(nn))).scale(ArrowKind.RICOCHET_KEEP);
        Vec3 at = r.getLocation().add(nn.scale(0.06));
        setPos(at.x, at.y, at.z);
        // 4.5.2: 이번 틱의 남은 움직임은 바닐라가 막힘 · 맞음을 살피지 않고 한 틱을 통째로 옮겨서, 튕긴 바로 앞의 몹을 지나치거나 구석에서 벽 속으로 들어갔음 →
        // 이번 틱은 튕긴 자리에 (방향만 그쪽으로) 두고, 다음 틱에 튕긴 빠르기로 (tick 의 pendingBounce).
        pendingBounce = out;
        setDeltaMovement(out.lengthSqr() > 1e-8 ? out.normalize().scale(1.0E-3) : out);
        bounced = true;
        if (level().isClientSide) {
            localBounces = bouncesLeft() - 1;
            return;
        }
        setBounces(bounces - 1);
        hasImpulse = true;
        if (level() instanceof ServerLevel sl) {
            sl.playSound(null, at.x, at.y, at.z, ArrowSounds.RICOCHET.get(), SoundSource.PLAYERS, 1.2F, 0.95F + random.nextFloat() * 0.1F);
            sl.sendParticles(ParticleTypes.CRIT, at.x, at.y, at.z, 10, 0.05, 0.05, 0.05, 0.35);
            sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 4, 0.05, 0.05, 0.05, 0.1);
            Vec3 d = out.normalize();
            for (int i = 1; i <= 6; i++) {
                sl.sendParticles(new DustParticleOptions(new Vector3f(0.45F, 0.92F, 0.96F), 0.8F), at.x + d.x * i * 0.25, at.y + d.y * i * 0.25, at.z + d.z * i * 0.25,
                        1, 0, 0, 0, 0);
            }
        }
        bouncedForTest++;
    }

    public static volatile int bouncedForTest;

    public int bouncesLeft() {
        if (level().isClientSide) return localBounces >= 0 ? localBounces : entityData.get(BOUNCES);
        return bounces;
    }

    /** 점검용 (4.5.2): 다음 틱에 실을 튕긴 빠르기 (없으면 null) · 맞힐 수 있는가. */
    public Vec3 pendingBounceForTest() {
        return pendingBounce;
    }

    public boolean canHitForTest(Entity e) {
        return canHitEntity(e);
    }

    /** 4.5.2: 튕긴 다음 틱에 실을 빠르기 · 화면 쪽이 센 남은 튕김 (-1 = 서버가 보낸 값) · 한 번이라도 튕겼는가. */
    private Vec3 pendingBounce;
    private int localBounces = -1;
    private boolean bounced;

    /** 4.5.2: 튕긴 도탄 화살은 쏜 사람 · 파티원 · 그들의 펫을 맞히지 않음 (되돌아와 나를 맞히는 일 없이). */
    @Override
    protected boolean canHitEntity(Entity e) {
        if (bounced && !child && kind() == ArrowKind.RICOCHET) {
            if (e == getOwner()) return false;
            if (level() instanceof ServerLevel sl && e instanceof LivingEntity le && spared(sl, le, getOwner())) return false;
        }
        return super.canHitEntity(e);
    }

    // ------------------------------------------------------------------ 4.4.0 지뢰

    /**
     * 맞은 자리에 지뢰를 묻는다: 바닥 (윗면) 이면 그 자리, 벽 · 천장이면 그 아래 4칸 안의 바닥. 바닥이 없으면 묻지 못하고 화살만 사라짐.
     * 블록은 건드리지 않음 (지뢰는 엔티티). 「철컥」.
     */
    private void placeMine(BlockHitResult r) {
        if (!(level() instanceof ServerLevel sl)) return;
        Vec3 spot = mineSpot(sl, r);
        if (spot != null) {
            ArrowMine m = new ArrowMine(sl, spot, getOwner());
            sl.addFreshEntity(m);
            sl.playSound(null, spot.x, spot.y, spot.z, SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.PLAYERS, 0.5F, 1.6F);
            sl.sendParticles(ParticleTypes.POOF, spot.x, spot.y + 0.05, spot.z, 4, 0.15, 0.02, 0.15, 0.01);
        }
        discard();
    }

    /** 지뢰를 묻을 자리 (바닥 위 한가운데가 아닌, 맞은 자리 그대로의 x · z), 없으면 null. */
    public static Vec3 mineSpot(ServerLevel sl, BlockHitResult r) {
        Vec3 hit = r.getLocation();
        if (r.getDirection() == Direction.UP) {
            BlockPos below = r.getBlockPos();
            if (sl.getBlockState(below).isFaceSturdy(sl, below, Direction.UP) && sl.getBlockState(below.above()).getCollisionShape(sl, below.above()).isEmpty()) {
                return new Vec3(hit.x, below.getY() + 1.0, hit.z);
            }
            return null;
        }
        net.minecraft.core.Vec3i n = r.getDirection().getNormal();
        Vec3 from = hit.add(n.getX() * 0.3, n.getY() * 0.3, n.getZ() * 0.3);
        BlockPos start = BlockPos.containing(from);
        for (int dy = 0; dy <= ArrowKind.MINE_FLOOR_SEARCH; dy++) {
            BlockPos air = start.below(dy), floor = air.below();
            if (!sl.getBlockState(air).getCollisionShape(sl, air).isEmpty()) return null;
            if (sl.getBlockState(floor).isFaceSturdy(sl, floor, Direction.UP)) return new Vec3(from.x, floor.getY() + 1.0, from.z);
        }
        return null;
    }

    private void burstFx(ParticleOptions p, Entity at, int n) {
        if (level() instanceof ServerLevel sl) {
            sl.sendParticles(p, at.getX(), at.getY() + at.getBbHeight() * 0.6, at.getZ(), n, at.getBbWidth() * 0.4, at.getBbHeight() * 0.3, at.getBbWidth() * 0.4, 0.02);
        }
    }

    /** 조명: 꽂힌 면에 횃불 (바닥 · 옆면, 천장은 안 됨). 땅 권한은 쏜 사람의 것으로 본다 (마을 · 남의 땅에서는 안 섬). 서면 화살은 사라진다. */
    private void placeTorch(BlockHitResult r) {
        if (!(level() instanceof ServerLevel sl) || !(getOwner() instanceof ServerPlayer sp)) return;
        Direction face = r.getDirection();
        if (face == Direction.DOWN) return;
        BlockPos at = r.getBlockPos().relative(face);
        BlockState torch = face == Direction.UP ? Blocks.TORCH.defaultBlockState() : Blocks.WALL_TORCH.defaultBlockState().setValue(WallTorchBlock.FACING, face);
        if (!sl.getBlockState(at).isAir() || !torch.canSurvive(sl, at)) return;
        net.minecraftforge.common.util.BlockSnapshot snap = net.minecraftforge.common.util.BlockSnapshot.create(sl.dimension(), sl, at);
        sl.setBlock(at, torch, 11);
        if (net.minecraftforge.event.ForgeEventFactory.onBlockPlace(sp, snap, face)) {
            snap.restore(true, false);
            return;
        }
        sl.playSound(null, at, SoundEvents.WOOD_PLACE, SoundSource.BLOCKS, 0.8F, 1.0F);
        discard();
    }

    /** 폭발 · 번개: 맞은 자리 둘레에 피해 (나 · 파티원 · 우리 펫 · 갑옷 거치대는 무사, 블록은 그대로). 한 번만, 그 뒤 화살은 사라진다. */
    private void impact(Vec3 at, Entity direct) {
        if (burst || !(level() instanceof ServerLevel sl)) return;
        burst = true;
        Entity owner = getOwner();
        if (kind() == ArrowKind.BLAST) {
            sl.sendParticles(ParticleTypes.EXPLOSION, at.x, at.y, at.z, 2, 0.4, 0.3, 0.4, 0);
            // 4.4.0 (사용자 12-09 17:29 「폭발 화살 효과음의 거리도 늘려줘」): 16칸 → 64칸 (TNT 와 같은 넓이 — 소리 크기 4)
            sl.playSound(null, at.x, at.y, at.z, SoundEvents.GENERIC_EXPLODE, SoundSource.PLAYERS, ArrowKind.BLAST_SOUND_VOLUME, 1.4F);
            DamageSource src = damageSources().explosion(this, owner);
            hurtAround(sl, at, ArrowKind.BLAST_RADIUS, ArrowKind.BLAST_DAMAGE, src, direct, 0, true);
        } else {
            boolean sky = sl.canSeeSky(BlockPos.containing(at).above());
            if (sky) {
                LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(sl);
                if (bolt != null) {
                    bolt.moveTo(at.x, at.y, at.z);
                    bolt.setVisualOnly(true);   // 불 · 크리퍼 변신 · 주민 변신 없이 보이기만 (피해는 아래에서)
                    sl.addFreshEntity(bolt);
                }
            } else {
                sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 24, 0.6, 0.6, 0.6, 0.15);
                sl.playSound(null, at.x, at.y, at.z, SoundEvents.TRIDENT_HIT, SoundSource.PLAYERS, 0.8F, 1.6F);
            }
            DamageSource src = new DamageSource(sl.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(DamageTypes.LIGHTNING_BOLT), this, owner);
            hurtAround(sl, at, sky ? ArrowKind.STORM_RADIUS : ArrowKind.STORM_RADIUS_COVERED, sky ? ArrowKind.STORM_DAMAGE : ArrowKind.STORM_DAMAGE_COVERED,
                    src, direct, sky ? ArrowKind.STORM_FIRE_SECONDS : 0, false);
        }
        lastImpactForTest = at;
        discard();
    }

    private void hurtAround(ServerLevel sl, Vec3 at, double radius, float damage, DamageSource src, Entity direct, int fireSeconds, boolean push) {
        Entity owner = getOwner();
        for (LivingEntity e : sl.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(radius))) {
            if (!e.isAlive() || e.distanceToSqr(at) > radius * radius + 1.0 || spared(sl, e, owner)) continue;
            if (e == direct) e.invulnerableTime = 0;   // 화살에 막 맞은 것도 폭발 · 번개 피해를 받는다 (같은 한 발의 두 몫)
            if (e.hurt(src, damage)) {
                if (fireSeconds > 0) e.setSecondsOnFire(fireSeconds);
                if (push) {
                    Vec3 d = e.position().subtract(at);
                    double len = Math.max(0.3, d.horizontalDistance());
                    e.push(d.x / len * 0.35, 0.18, d.z / len * 0.35);
                    e.hurtMarked = true;
                }
            }
        }
    }

    /** 다치지 않는 것: 쏜 사람 · 같은 파티 · 그들의 펫(주인이 있는 것) · 갑옷 거치대. */
    static boolean spared(ServerLevel sl, LivingEntity e, Entity owner) {
        if (e instanceof ArmorStand) return true;
        if (owner == null) return false;
        if (e == owner) return true;
        UUID me = owner.getUUID();
        if (e instanceof Player pl && owner instanceof Player && com.rtshop.party.Party.together(sl.getServer(), me, pl.getUUID())) return true;
        if (e instanceof OwnableEntity oe && oe.getOwnerUUID() != null) {
            UUID o = oe.getOwnerUUID();
            return o.equals(me) || (owner instanceof Player && com.rtshop.party.Party.together(sl.getServer(), me, o));
        }
        return false;
    }

    /** 시험용: 마지막으로 터진 자리. */
    public static volatile Vec3 lastImpactForTest;

    // ------------------------------------------------------------------ 저장

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putByte("rtshop_kind", entityData.get(KIND));
        tag.putBoolean("rtshop_split", split);
        tag.putBoolean("rtshop_vertical", vertical);
        tag.putBoolean("rtshop_child", child);
        tag.putInt("rtshop_bounces", bounces);
        tag.putBoolean("rtshop_bounced", bounced);
        tag.putByte("rtshop_rocket", entityData.get(ROCKET));
        tag.putInt("rtshop_rocket_tick", rocketTick);
        tag.putDouble("rtshop_rocket_v0", rocketV0);
        tag.putDouble("rtshop_rocket_ign", rocketIgnite);
        if (rocketDir != null) {
            tag.putDouble("rtshop_rocket_dx", rocketDir.x);
            tag.putDouble("rtshop_rocket_dy", rocketDir.y);
            tag.putDouble("rtshop_rocket_dz", rocketDir.z);
        }
        if (splitAt >= 0 && from != null) {
            tag.putDouble("rtshop_aim", aimDist);
            tag.putDouble("rtshop_split_at", splitAt);
            tag.putDouble("rtshop_from_x", from.x);
            tag.putDouble("rtshop_from_y", from.y);
            tag.putDouble("rtshop_from_z", from.z);
        }
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        entityData.set(KIND, tag.getByte("rtshop_kind"));
        split = tag.getBoolean("rtshop_split");
        vertical = tag.getBoolean("rtshop_vertical");
        child = tag.getBoolean("rtshop_child");
        setBounces(tag.getInt("rtshop_bounces"));
        bounced = tag.getBoolean("rtshop_bounced");
        // 다시 불러온 로켓은 더 타지 않음 (다 탄 것으로 — 세계를 다시 켰을 때 공중에서 갑자기 날아가지 않게)
        byte rs = tag.getByte("rtshop_rocket");
        entityData.set(ROCKET, rs == ROCKET_NONE ? ROCKET_NONE : ROCKET_SPENT);
        if (rs != ROCKET_NONE) setNoGravity(false);
        rocketTick = tag.getInt("rtshop_rocket_tick");
        rocketV0 = tag.getDouble("rtshop_rocket_v0");
        entityData.set(ROCKET_V0, (float) rocketV0);
        rocketIgnite = tag.getDouble("rtshop_rocket_ign");
        if (tag.contains("rtshop_rocket_dx")) rocketDir = new Vec3(tag.getDouble("rtshop_rocket_dx"), tag.getDouble("rtshop_rocket_dy"), tag.getDouble("rtshop_rocket_dz"));
        if (tag.contains("rtshop_split_at")) {
            aimDist = tag.getDouble("rtshop_aim");
            splitAt = tag.getDouble("rtshop_split_at");
            from = new Vec3(tag.getDouble("rtshop_from_x"), tag.getDouble("rtshop_from_y"), tag.getDouble("rtshop_from_z"));
        }
    }
}
