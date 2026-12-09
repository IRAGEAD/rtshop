package com.rtshop.arrow;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * 4.4.0 산탄 화살의 한 알 (사용자 12-09 16:08 「높은 저지력 · 다수의 적을 제압 · 분열 화살과 차이」 → 답 「강하게」 · 그림 나 쇠 꽃봉오리).
 * 작은 쇠구슬로 날아감 (화면 쪽 PelletRenderer). 18칸 밖에서 힘이 빠져 사라짐 · 블록에 닿으면 튀며 사라짐 (꽂히지 않고 줍지 못함).
 * 맞은 몹은 크게 밀리고 느림 II 1초 (한 번 쏜 여덟 알에서 몹마다 한 번 — 여러 알이 맞아도 한 번만 밀림), 보스는 밀리지 않음.
 * 피해는 화살의 30% · 몹이 맞은 뒤의 무적을 무시하고 보스에게는 절반 (ArrowEvents.multi — 분열 곁 화살 · 화살비와 같은 규칙).
 */
public class ScatterPellet extends AbstractArrow {
    public static final String PELLET = "rtshop_pellet";
    private Vec3 start;
    private UUID volley;

    public ScatterPellet(EntityType<? extends ScatterPellet> type, Level level) {
        super(type, level);
    }

    public ScatterPellet(Level level, Entity from, Entity owner, Vec3 velocity, double damage, UUID volley) {
        super(EffectArrows.SCATTER_PELLET.get(), from.getX(), from.getY(), from.getZ(), level);
        if (owner != null) setOwner(owner);
        setDeltaMovement(velocity);
        double h = velocity.horizontalDistance();
        setYRot((float) (Math.atan2(velocity.x, velocity.z) * (180F / Math.PI)));
        setXRot((float) (Math.atan2(velocity.y, h) * (180F / Math.PI)));
        yRotO = getYRot();
        xRotO = getXRot();
        setBaseDamage(damage);
        pickup = Pickup.DISALLOWED;
        getPersistentData().putBoolean(PELLET, true);
        start = position();
        this.volley = volley;
        setSoundEvent(SoundEvents.ARROW_HIT);
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) {
            if (!inGround && tickCount % 2 == 0) level().addParticle(ParticleTypes.SMOKE, getX(), getY(), getZ(), 0, 0, 0);
            return;
        }
        if (inGround || tickCount > 60 || (start != null && position().distanceToSqr(start) > ArrowKind.SCATTER_RANGE * ArrowKind.SCATTER_RANGE)) {
            discard();
        }
    }

    @Override
    protected void onHitBlock(BlockHitResult r) {
        if (level() instanceof ServerLevel sl) {
            Vec3 at = r.getLocation();
            sl.sendParticles(ParticleTypes.CRIT, at.x, at.y, at.z, 3, 0.05, 0.05, 0.05, 0.15);
            if (random.nextInt(3) == 0) sl.playSound(null, at.x, at.y, at.z, SoundEvents.ARROW_HIT, SoundSource.PLAYERS, 0.35F, 1.8F + random.nextFloat() * 0.2F);
        }
        discard();
    }

    @Override
    protected void onHitEntity(EntityHitResult r) {
        setSilent(true);   // 여덟 알이 저마다 「툭」 하지 않게 — 아래에서 작게 한 번
        super.onHitEntity(r);
        setSilent(false);
        if (level().isClientSide || !(r.getEntity() instanceof LivingEntity le)) return;
        level().playSound(null, le.getX(), le.getY() + le.getBbHeight() * 0.5, le.getZ(), SoundEvents.ARROW_HIT, SoundSource.PLAYERS, 0.45F, 1.7F + random.nextFloat() * 0.3F);
        if (volley == null || !once(volley, le.getId())) return;
        if (!le.isAlive() || ArrowEvents.boss(le)) return;
        boolean player = le instanceof Player;
        le.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, ArrowKind.SCATTER_SLOW_TICKS, player ? 0 : ArrowKind.SCATTER_SLOW_AMP), getEffectSource());
        Vec3 d = getDeltaMovement().multiply(1, 0, 1);
        if (d.lengthSqr() > 1e-6) {
            d = d.normalize().scale(ArrowKind.SCATTER_PUSH);
            double resist = Math.max(0, 1 - le.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE));
            le.push(d.x * resist, ArrowKind.SCATTER_LIFT * resist, d.z * resist);
            le.hurtMarked = true;
        }
        pushedForTest++;
    }

    @Override
    protected ItemStack getPickupItem() {
        return ItemStack.EMPTY;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        discard();   // 몇 틱짜리 — 다시 불러온 알은 없앰
    }

    // ------------------------------------------------------------------ 한 번 쏜 여덟 알에서 몹마다 한 번만 밀고 느리게

    private static final Map<UUID, Set<Integer>> HIT = new HashMap<>();
    private static final Map<UUID, Long> BORN = new HashMap<>();

    private static synchronized boolean once(UUID volley, int id) {
        long now = System.currentTimeMillis();
        for (Iterator<Map.Entry<UUID, Long>> it = BORN.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<UUID, Long> e = it.next();
            if (now - e.getValue() > 5000) {
                HIT.remove(e.getKey());
                it.remove();
            }
        }
        BORN.putIfAbsent(volley, now);
        return HIT.computeIfAbsent(volley, k -> new HashSet<>()).add(id);
    }

    public static volatile int pushedForTest;
}
