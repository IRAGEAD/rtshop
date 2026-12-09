package com.rtshop.arrow;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * 4.4.0 지뢰 화살이 묻은 지뢰 (사용자 12-09 16:08 「맞은 위치에 밟으면 바로 터지는 지뢰 · 눈에 잘 띄지 않게 · 블럭은 파괴되지 않게」 →
 * 답: 그림 가 납작 원반 · 보이기 ㄱ 「거의 안 보임」 · 세기 「강하게」).
 * 바닥에 붙은 납작한 엔티티 (블록을 바꾸지 않음): 묻고 1초 뒤 작동 → 몹 (적 · 나나 파티원을 노리는 몹) 이나 PvP 가 되는 남이 밟으면 곧바로 「딸깍 → 쾅」:
 * 밟은 것 14 + 둘레 2.5칸 7 (보스는 절반) · 블록 그대로 · 나 · 파티원 · 우리 펫 · 주민 · 동물은 무사. 한 사람 4개까지 (다섯째를 묻으면 가장 오래된 것이 사라짐) · 3분.
 * 보이기: 누구에게나 풀 · 흙 위의 납작하고 어두운 판 (1/16칸) 으로만 보이고, 묻은 사람과 파티원에게만 붉은 점이 깜빡 (화면 쪽 MineRenderer).
 */
public class ArrowMine extends Entity {
    private static final EntityDataAccessor<Optional<UUID>> OWNER = SynchedEntityData.defineId(ArrowMine.class, EntityDataSerializers.OPTIONAL_UUID);
    private int age;
    /** 묻은 게임 시간 (사람마다 가장 오래된 것부터 사라짐). */
    private long placedAt;
    private boolean registered;

    public ArrowMine(EntityType<? extends ArrowMine> type, Level level) {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
    }

    public ArrowMine(ServerLevel level, Vec3 at, Entity owner) {
        this(EffectArrows.ARROW_MINE.get(), level);
        setPos(at.x, at.y, at.z);
        placedAt = level.getGameTime();
        if (owner != null) entityData.set(OWNER, Optional.of(owner.getUUID()));
    }

    @Override
    protected void defineSynchedData() {
        entityData.define(OWNER, Optional.empty());
    }

    public UUID owner() {
        return entityData.get(OWNER).orElse(null);
    }

    public int age() {
        return age;
    }

    public boolean armed() {
        return age >= ArrowKind.MINE_ARM;
    }

    @Override
    public void tick() {
        super.tick();
        age++;
        if (level().isClientSide) return;
        ServerLevel sl = (ServerLevel) level();
        if (!registered) {
            registered = true;
            Registry.add(this);
        }
        if (Registry.doomed(this) || age > ArrowKind.MINE_LIFE) {
            fade(sl);
            return;
        }
        // 바닥이 사라졌으면 (부서짐 · 물이 덮음 …) 조용히 사라짐
        BlockPos floor = BlockPos.containing(getX(), getY() - 0.05, getZ());
        if (age % 10 == 0 && !sl.getBlockState(floor).isFaceSturdy(sl, floor, Direction.UP)) {
            fade(sl);
            return;
        }
        if (!armed()) return;
        LivingEntity step = null;
        for (LivingEntity e : sl.getEntitiesOfClass(LivingEntity.class, new AABB(getX() - 0.45, getY() - 0.1, getZ() - 0.45, getX() + 0.45, getY() + 0.6, getZ() + 0.45))) {
            if (target(sl, e)) {
                step = e;
                break;
            }
        }
        if (step != null) blow(sl, step);
    }

    /** 터뜨리는 것: 적 (Enemy) · 나나 파티원을 노리는 몹 · PvP 로 칠 수 있는 남 — 나 · 파티원 · 우리 펫 · 주민 · 동물 · 갑옷 거치대는 아님. */
    public boolean target(ServerLevel sl, LivingEntity e) {
        if (!e.isAlive() || e.isSpectator()) return false;
        Entity owner = ownerEntity(sl);
        if (EffectArrow.spared(sl, e, owner)) return false;
        if (e instanceof Player pl) {
            if (pl.isCreative() || owner == null || pl.getUUID().equals(owner())) return false;
            return owner instanceof ServerPlayer op && pl instanceof ServerPlayer vp && com.rtshop.pvp.Pvp.denyReason(op, vp) == null;
        }
        if (e instanceof Enemy) return true;
        if (e instanceof Mob m && m.getTarget() != null) {
            LivingEntity t = m.getTarget();
            UUID me = owner();
            if (me == null) return false;
            return t.getUUID().equals(me) || (t instanceof Player && com.rtshop.party.Party.together(sl.getServer(), me, t.getUUID()));
        }
        return false;
    }

    private Entity ownerEntity(ServerLevel sl) {
        UUID id = owner();
        if (id == null) return null;
        Entity e = sl.getServer().getPlayerList().getPlayer(id);
        return e != null ? e : sl.getEntity(id);
    }

    /** 「딸깍 → 쾅」: 밟은 것 14, 둘레 2.5칸 안의 (터뜨릴 수 있는) 것 7 — 보스는 절반. 블록은 그대로. */
    void blow(ServerLevel sl, LivingEntity step) {
        Entity owner = ownerEntity(sl);
        DamageSource src = sl.damageSources().explosion(this, owner);
        Vec3 at = position();
        sl.playSound(null, at.x, at.y, at.z, SoundEvents.STONE_PRESSURE_PLATE_CLICK_ON, SoundSource.PLAYERS, 1.0F, 1.4F);
        sl.playSound(null, at.x, at.y, at.z, SoundEvents.GENERIC_EXPLODE, SoundSource.PLAYERS, ArrowKind.BLAST_SOUND_VOLUME, 1.25F);
        sl.sendParticles(ParticleTypes.EXPLOSION, at.x, at.y + 0.3, at.z, 2, 0.4, 0.2, 0.4, 0);
        sl.sendParticles(ParticleTypes.LARGE_SMOKE, at.x, at.y + 0.2, at.z, 10, 0.6, 0.2, 0.6, 0.03);
        hurt(step, ArrowKind.MINE_DAMAGE, src, at);
        double r = ArrowKind.MINE_RADIUS;
        for (LivingEntity e : sl.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(r, 1.5, r))) {
            if (e == step || e.distanceToSqr(at) > r * r + 1.0 || !target(sl, e)) continue;
            hurt(e, ArrowKind.MINE_SPLASH, src, at);
        }
        blownForTest++;
        discard();
    }

    private static void hurt(LivingEntity e, float dmg, DamageSource src, Vec3 at) {
        if (ArrowEvents.boss(e)) dmg *= (float) ArrowKind.MINE_BOSS_MUL;
        e.invulnerableTime = 0;
        if (e.hurt(src, dmg) && !ArrowEvents.boss(e)) {
            Vec3 d = e.position().subtract(at);
            double len = Math.max(0.3, d.horizontalDistance());
            double resist = Math.max(0, 1 - e.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.KNOCKBACK_RESISTANCE));
            e.push(d.x / len * 0.4 * resist, 0.3 * resist, d.z / len * 0.4 * resist);
            e.hurtMarked = true;
        }
    }

    private void fade(ServerLevel sl) {
        sl.sendParticles(ParticleTypes.SMOKE, getX(), getY() + 0.05, getZ(), 3, 0.1, 0.02, 0.1, 0.01);
        discard();
    }

    @Override
    public void remove(RemovalReason reason) {
        super.remove(reason);
        if (!level().isClientSide && reason.shouldDestroy()) Registry.remove(this);
    }

    @Override
    public boolean isPickable() {
        return false;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double d) {
        return d < 48 * 48;
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        age = tag.getInt("rtshop_age");
        placedAt = tag.getLong("rtshop_placed");
        if (tag.hasUUID("rtshop_owner")) entityData.set(OWNER, Optional.of(tag.getUUID("rtshop_owner")));
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putInt("rtshop_age", age);
        tag.putLong("rtshop_placed", placedAt);
        UUID o = owner();
        if (o != null) tag.putUUID("rtshop_owner", o);
    }

    public static volatile int blownForTest;

    public void setPlacedAtForTest(long t) {
        placedAt = t;
    }

    public void setAgeForTest(int a) {
        age = a;
    }

    // ------------------------------------------------------------------ 한 사람 4개까지

    /** 사람마다 묻은 지뢰 (묻은 때 차례) — 넷이 넘으면 가장 오래된 것부터 「사라질 것」 으로 적어 두고, 그 지뢰가 다음 틱에 스스로 사라짐. */
    static final class Registry {
        private static final Map<UUID, Map<UUID, Long>> BY_OWNER = new HashMap<>();
        private static final Set<UUID> DOOMED = new HashSet<>();

        static synchronized void add(ArrowMine m) {
            UUID o = m.owner();
            if (o == null) return;
            Map<UUID, Long> mine = BY_OWNER.computeIfAbsent(o, k -> new HashMap<>());
            mine.put(m.getUUID(), m.placedAt);
            if (mine.size() > ArrowKind.MINE_MAX) {
                List<Map.Entry<UUID, Long>> list = new ArrayList<>(mine.entrySet());
                list.sort(Map.Entry.comparingByValue());
                for (int i = 0; i < list.size() - ArrowKind.MINE_MAX; i++) {
                    DOOMED.add(list.get(i).getKey());
                    mine.remove(list.get(i).getKey());
                }
            }
        }

        static synchronized boolean doomed(ArrowMine m) {
            return DOOMED.remove(m.getUUID());
        }

        static synchronized void remove(ArrowMine m) {
            UUID o = m.owner();
            if (o == null) return;
            Map<UUID, Long> mine = BY_OWNER.get(o);
            if (mine != null) {
                mine.remove(m.getUUID());
                if (mine.isEmpty()) BY_OWNER.remove(o);
            }
        }

        /** 시험용: 이 사람이 묻어 둔 지뢰 수. */
        static synchronized int count(UUID owner) {
            Map<UUID, Long> mine = BY_OWNER.get(owner);
            return mine == null ? 0 : mine.size();
        }
    }

    public static int countForTest(UUID owner) {
        return Registry.count(owner);
    }
}
