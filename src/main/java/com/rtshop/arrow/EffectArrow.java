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
    /** 분열 화살이 위아래로 퍼지는가 (바퀴에서 「분열 · 세로」를 고르고 쏜 것). */
    private boolean vertical;
    /** 날아간 틱 수 (세계가 올리는 tickCount 대신 — 분열이 갈라지는 때). */
    private int flight;
    /** 4.1.2 분열: 쏠 때 잰 조준점까지의 거리 (없으면 −1 — 예전처럼 1틱에 갈라짐) · 갈라질 거리 · 쏜 자리. */
    private double aimDist = -1, splitAt = -1;
    private Vec3 from;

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
        if (!inGround) flight++;
        if (kind() == ArrowKind.SPLIT && !split && !inGround && isAlive()
                && (splitAt < 0 || from == null ? flight >= ArrowKind.SPLIT_AT_TICK : position().distanceTo(from) >= splitAt)) {
            split = true;
            doSplit();
        }
    }

    /**
     * 분열: 곁으로 두 발 (가로 = 좌우, 세로 = 위아래, 피해 SPLIT_SIDE_DAMAGE, 줍지 못함). 조준점이 있으면 남은 거리로 각도를 재어 그 자리에서 SPLIT_WIDTH 칸씩 벌어지게
     * (멀면 약 8도, 가까우면 넓게 — 최대 SPLIT_MAX_ANGLE), 없으면 8도.
     */
    private void doSplit() {
        Vec3 v = getDeltaMovement();
        if (v.lengthSqr() < 0.01) return;
        float ang = splitAngle(aimDist < 0 || from == null ? -1 : aimDist - position().distanceTo(from));
        for (int s : new int[]{-1, 1}) {
            Arrow a = new Arrow(level(), getX(), getY(), getZ());
            a.setOwner(getOwner());
            a.setDeltaMovement(vertical ? pitched(v, ang * s) : v.yRot((float) Math.toRadians(ang * s)));
            a.setBaseDamage(getBaseDamage() * ArrowKind.SPLIT_SIDE_DAMAGE);
            a.setCritArrow(isCritArrow());
            a.pickup = Pickup.CREATIVE_ONLY;
            a.getPersistentData().putBoolean(EffectArrows.SPLIT_CHILD, true);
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
        if (k == ArrowKind.DOUSE && target instanceof LivingEntity le && fireMob(le)) {
            setBaseDamage(keep * ArrowKind.DOUSE_MUL);
        }
        float before = target instanceof LivingEntity le ? le.getHealth() + le.getAbsorptionAmount() : 0;
        super.onHitEntity(r);
        setBaseDamage(keep);
        if (level().isClientSide) return;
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
            linger(target.position().add(0, 0.1, 0));
        } else if (k == ArrowKind.DOUSE) {
            douse(mid);
        }
    }

    /** 불에 강한 몹 (물 화살이 더 셈): 불 면역 · 물에 약한 것(블레이즈 · 엔더맨 · 스트라이더 …). */
    static boolean fireMob(LivingEntity e) {
        return e.fireImmune() || e.isSensitiveToWater();
    }

    /** 독구름 · 연막 · 화살비: 꽂힌 자리에 남는 효과를 맡기고 화살은 사라진다 (한 번만). */
    private void linger(Vec3 at) {
        if (burst || !(level() instanceof ServerLevel sl)) return;
        burst = true;
        ArrowClouds.add(sl, at, kind(), getOwner(), getBaseDamage());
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
        super.onHitBlock(r);
        if (level().isClientSide) return;
        ArrowKind k = kind();
        if (k == ArrowKind.BLAST || k == ArrowKind.STORM) {
            impact(r.getLocation(), null);
        } else if (k == ArrowKind.VENOM || k == ArrowKind.SMOKE || k == ArrowKind.VOLLEY) {
            linger(r.getLocation());
        } else if (k == ArrowKind.DOUSE) {
            douse(r.getLocation());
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
        tag.putBoolean("rtshop_vertical", vertical);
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
        if (tag.contains("rtshop_split_at")) {
            aimDist = tag.getDouble("rtshop_aim");
            splitAt = tag.getDouble("rtshop_split_at");
            from = new Vec3(tag.getDouble("rtshop_from_x"), tag.getDouble("rtshop_from_y"), tag.getDouble("rtshop_from_z"));
        }
    }
}
