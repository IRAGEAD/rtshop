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
    /** 분열을 했는가 · 폭발/번개가 터졌는가 (한 번만). */
    private boolean split, burst;

    public EffectArrow(EntityType<? extends EffectArrow> type, Level level) {
        super(type, level);
    }

    public EffectArrow(Level level, LivingEntity shooter, ArrowKind kind) {
        super(EffectArrows.EFFECT_ARROW.get(), shooter, level);
        setKind(kind);
    }

    public EffectArrow(Level level, double x, double y, double z, ArrowKind kind) {
        super(EffectArrows.EFFECT_ARROW.get(), x, y, z, level);
        setKind(kind);
    }

    private void setKind(ArrowKind k) {
        entityData.set(KIND, (byte) k.ordinal());
        if (k == ArrowKind.FIRE) setSecondsOnFire(100);   // 불붙은 화살 (바닐라: 맞은 것을 5초 동안 태움, 물 · 비에서 꺼짐)
        if (k == ArrowKind.PIERCE) setPierceLevel(ArrowKind.PIERCE_LEVEL);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(KIND, (byte) 0);
    }

    public ArrowKind kind() {
        return ArrowKind.byIndex(entityData.get(KIND));
    }

    @Override
    protected ItemStack getPickupItem() {
        return new ItemStack(EffectArrows.item(kind()));
    }

    // ------------------------------------------------------------------ 날아가는 동안

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) {
            if (!inGround && tickCount % 2 == 0) trail();
            return;
        }
        if (kind() == ArrowKind.SPLIT && !split && !inGround && tickCount >= ArrowKind.SPLIT_AT_TICK && isAlive()) {
            split = true;
            doSplit();
        }
    }

    /** 분열: 곁으로 두 발 (좌우 8도, 피해 절반, 줍지 못함). */
    private void doSplit() {
        Vec3 v = getDeltaMovement();
        if (v.lengthSqr() < 0.01) return;
        for (int s : new int[]{-1, 1}) {
            Arrow a = new Arrow(level(), getX(), getY(), getZ());
            a.setOwner(getOwner());
            a.setDeltaMovement(v.yRot((float) Math.toRadians(ArrowKind.SPLIT_ANGLE * s)));
            a.setBaseDamage(getBaseDamage() * ArrowKind.SPLIT_SIDE_DAMAGE);
            a.setCritArrow(isCritArrow());
            a.pickup = Pickup.CREATIVE_ONLY;
            a.getPersistentData().putBoolean(EffectArrows.SPLIT_CHILD, true);
            level().addFreshEntity(a);
        }
        level().playSound(null, getX(), getY(), getZ(), SoundEvents.ARROW_SHOOT, SoundSource.PLAYERS, 0.5F, 1.6F);
    }

    private void trail() {
        ParticleOptions p = switch (kind()) {
            case TORCH -> ParticleTypes.SMALL_FLAME;
            case FIRE -> ParticleTypes.FLAME;
            case FROST -> ParticleTypes.SNOWFLAKE;
            case HOLY -> ParticleTypes.END_ROD;
            case PIERCE, SPLIT -> ParticleTypes.CRIT;
            case SNARE -> ParticleTypes.ITEM_SLIME;
            case MARK -> new DustParticleOptions(new Vector3f(0.95F, 0.2F, 0.25F), 1.0F);
            case BLAST -> ParticleTypes.SMOKE;
            case STORM -> ParticleTypes.ELECTRIC_SPARK;
        };
        level().addParticle(p, getX(), getY(), getZ(), 0, 0, 0);
    }

    // ------------------------------------------------------------------ 맞힘

    @Override
    protected void onHitEntity(EntityHitResult r) {
        ArrowKind k = kind();
        Entity target = r.getEntity();
        double keep = getBaseDamage();
        if (k == ArrowKind.HOLY && target instanceof LivingEntity le && le.getMobType() == MobType.UNDEAD) {
            setBaseDamage(keep * ArrowKind.HOLY_MUL);
        }
        super.onHitEntity(r);
        setBaseDamage(keep);
        if (!level().isClientSide && (k == ArrowKind.BLAST || k == ArrowKind.STORM)) {
            impact(target.position().add(0, target.getBbHeight() * 0.5, 0), target);
        }
    }

    @Override
    protected void doPostHurtEffects(LivingEntity target) {
        super.doPostHurtEffects(target);
        if (level().isClientSide) return;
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
            default -> {
            }
        }
    }

    @Override
    protected void onHitBlock(BlockHitResult r) {
        super.onHitBlock(r);
        if (level().isClientSide) return;
        ArrowKind k = kind();
        if (k == ArrowKind.BLAST || k == ArrowKind.STORM) {
            impact(r.getLocation(), null);
        } else if (k == ArrowKind.TORCH) {
            placeTorch(r);
        }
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
            sl.playSound(null, at.x, at.y, at.z, SoundEvents.GENERIC_EXPLODE, SoundSource.PLAYERS, 0.7F, 1.4F);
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
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        entityData.set(KIND, tag.getByte("rtshop_kind"));
        split = tag.getBoolean("rtshop_split");
    }
}
