package com.rtshop.arrow;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobType;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * 4.0.0 날아가는 최초의 불꽃: 떨어지지 않고 곧게 날며 흰 금빛 꼬리(불티 · 재)를 남긴다. 맞으면 피해 ×3 (언데드 ×1.5 더) · 낙인 · 파문 · 불기둥과 종소리,
 * 그리고 불티가 되어 주인에게 돌아간다. 블록에 꽂히거나 3초가 지나도 돌아간다. 줍지 못함 (돌아가니까).
 */
public class FirstFlameArrow extends AbstractArrow {
    private String flameId = "";
    /** 4.4.0: 이번에 친 그대로의 피해 (FirstFlame.onAttack 이 적음 — 낙인 · 파문의 바탕). */
    public float rawHit;
    private boolean done;
    private int flight;
    private static final DustParticleOptions GOLD = new DustParticleOptions(new Vector3f(1.0F, 0.84F, 0.4F), 1.3F);
    private static final DustParticleOptions WHITE = new DustParticleOptions(new Vector3f(1.0F, 0.97F, 0.88F), 0.9F);
    /** 4.4.1: 나선의 금빛 불티 · 나선의 반지름 (칸). */
    private static final DustParticleOptions GOLD_S = new DustParticleOptions(new Vector3f(1.0F, 0.8F, 0.32F), 0.75F);
    public static final double HELIX = 0.3;
    /** 점검용: 마지막으로 돌아간 자리 · 맞힌 피해. */
    public static volatile Vec3 lastHomeForTest;

    public FirstFlameArrow(EntityType<? extends FirstFlameArrow> type, Level level) {
        super(type, level);
        pickup = Pickup.DISALLOWED;
    }

    public FirstFlameArrow(Level level, LivingEntity shooter, String id) {
        super(EffectArrows.FIRST_FLAME_ARROW.get(), shooter, level);
        flameId = id == null ? "" : id;
        pickup = Pickup.DISALLOWED;
        setNoGravity(true);
    }

    public String flameId() {
        return flameId;
    }

    @Override
    protected ItemStack getPickupItem() {
        return ItemStack.EMPTY;
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) {
            if (!inGround) trail();
            return;
        }
        flight++;
        if (!done && (inGround || flight >= FirstFlame.RETURN_AFTER)) home();
    }

    /**
     * 4.4.1 (사용자 12-09 18:4x 답 그림 「나 · 태양」): 작은 해 (FirstFlameRenderer) 둘레를 금빛 불티 두 줄이 나선으로 감고, 흰 빛 꼬리가 남는다.
     * 날아가는 소리는 화면 쪽 FirstFlameClient 가 화살을 따라 튼다.
     */
    private void trail() {
        Vec3 v = getDeltaMovement();
        Vec3 now = position(), prev = new Vec3(xo, yo, zo);
        if (prev.distanceToSqr(now) > 100) prev = now.subtract(v);
        Vec3 dir = v.lengthSqr() > 1e-6 ? v.normalize() : new Vec3(0, 0, 1);
        Vec3 up = Math.abs(dir.y) > 0.95 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0);
        Vec3 a = dir.cross(up).normalize(), b = dir.cross(a).normalize();
        for (int i = 0; i < 4; i++) {
            double f = i / 4.0;
            Vec3 at = prev.add(now.subtract(prev).scale(f));
            double ang = (tickCount + f) * 0.9;
            for (int s = 0; s < 2; s++) {
                double an = ang + s * Math.PI;
                Vec3 o = a.scale(Math.cos(an) * HELIX).add(b.scale(Math.sin(an) * HELIX));
                level().addParticle(GOLD_S, at.x + o.x, at.y + o.y, at.z + o.z, 0, 0, 0);
            }
            level().addParticle(WHITE, at.x, at.y, at.z, 0, 0, 0);
            if (i == 0) level().addParticle(GOLD, at.x, at.y, at.z, 0, 0, 0);
        }
        if (tickCount % 2 == 0) level().addParticle(ParticleTypes.END_ROD, getX(), getY(), getZ(), -v.x * 0.02, -v.y * 0.02, -v.z * 0.02);
        if (tickCount % 3 == 0) level().addParticle(ParticleTypes.FLAME, getX(), getY(), getZ(), 0, 0.01, 0);
        net.minecraftforge.fml.DistExecutor.unsafeRunWhenOn(net.minecraftforge.api.distmarker.Dist.CLIENT, () -> () -> com.rtshop.client.FirstFlameClient.tick(this));
    }

    @Override
    protected void onHitEntity(EntityHitResult r) {
        Entity target = r.getEntity();
        double keep = getBaseDamage();
        double mul = FirstFlame.DAMAGE_MUL;
        if (target instanceof LivingEntity le && le.getMobType() == MobType.UNDEAD) mul *= FirstFlame.UNDEAD_MUL;
        float before = target instanceof LivingEntity le0 ? le0.getHealth() + le0.getAbsorptionAmount() : 0F;
        rawHit = 0F;
        setBaseDamage(keep * mul);
        double speed = getDeltaMovement().length();
        super.onHitEntity(r);
        setBaseDamage(keep);
        float hit = rawHit > 0F ? rawHit : (float) Math.ceil(speed * keep * mul);
        if (level().isClientSide || !(level() instanceof ServerLevel sl)) return;
        boolean landed = target instanceof LivingEntity le1 ? !le1.isAlive() || le1.getHealth() + le1.getAbsorptionAmount() < before : isRemoved();
        Vec3 at = target.position().add(0, target.getBbHeight() * 0.5, 0);
        if (landed) {
            if (target instanceof LivingEntity le && le.isAlive() && !EffectArrow.spared(sl, le, getOwner())) FirstFlame.brand(le, getOwner(), this, FirstFlame.brandPerSecond(hit));
            FirstFlame.ripple(sl, target.position(), this, getOwner(), target, FirstFlame.rippleDamage(hit));
            FirstFlame.impactFx(sl, target.position());
        }
        // 막혀서 튕겨 나왔으면 (방패 · 엔더맨) 그대로 날다가 돌아간다 — 다만 바닐라가 멈춘 화살을 지웠으면 지금 돌아간다
        if (landed || isRemoved()) homeFrom(at);
    }

    @Override
    protected void onHitBlock(BlockHitResult r) {
        super.onHitBlock(r);
        if (level().isClientSide || done || !(level() instanceof ServerLevel sl)) return;
        Vec3 at = r.getLocation();
        FirstFlame.ripple(sl, at, this, getOwner(), null, FirstFlame.RIPPLE_DAMAGE);
        FirstFlame.impactFx(sl, at);
        homeFrom(at);
    }

    private void home() {
        homeFrom(position());
    }

    /** 불티가 되어 주인에게 (지금 번호가 아니면 그냥 사라짐). */
    private void homeFrom(Vec3 at) {
        if (done) return;
        done = true;
        lastHomeForTest = at;
        if (level() instanceof ServerLevel sl) FirstFlame.comeBack(sl, at, getOwner(), flameId);
        discard();
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putString("rtshop_ff_id", flameId);
        tag.putInt("rtshop_ff_flight", flight);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        flameId = tag.getString("rtshop_ff_id");
        flight = Math.max(tag.getInt("rtshop_ff_flight"), FirstFlame.RETURN_AFTER);   // 다시 불러온 것은 곧 돌아간다 (옛 번호면 사라짐)
        pickup = Pickup.DISALLOWED;
    }
}
