package com.rtshop.story;

import com.rtshop.RtShop;
import com.rtshop.item.ModItems;
import com.rtshop.party.BossCredit;
import com.rtshop.rules.MobRules;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * 3.90 보스 재도전권 (사용자 11-29 17:45 "스토리 보스들에게 도전하다가 사망했을 경우 그 보스 구역으로 이동할 수 있는 보스 재도전권" → 18:03 15,000 G · 제안대로).
 * 이야기 보스와 싸우다 쓰러지면 그 자리를 적어 두고 (죽어도 남는 기록), retryMinutes(10분) 안에 표를 쓰면 그 보스 구역으로 돌아간다.
 * <ul>
 * <li>기억의 문 보스: 그 보스전이 아직 이어지면(파티가 싸우는 중) 다시 합류한다. 이미 끝났으면 바로 새 보스전을 연다 —
 *     이때는 퀘스트 창의 [보스전 입장]으로도 그냥 열 수 있으므로 표를 쓰지 않는다 (story_arenas.json retryFreeWhenOver).</li>
 * <li>세계의 보스 (엔더 드래곤 · 스킬라 등, 그 보스를 잡는 퀘스트를 하는 중이거나 파티의 보스 목록에 있는 것): 쓰러진 자리 곁의 안전한 곳으로 간다.</li>
 * </ul>
 */
@Mod.EventBusSubscriber(modid = RtShop.MODID)
public final class BossRetry {
    private BossRetry() {
    }

    public static final String NBT = "rtshop_boss_retry";
    /** use() 의 결과. */
    public static final int FAILED = 0, USED = 1, FREE = 2;
    /** 점검용: 시각을 이만큼(ms) 앞당겨 본다. */
    public static volatile long clockSkewForTest;

    private static long now() {
        return System.currentTimeMillis() + clockSkewForTest;
    }

    private static CompoundTag keep(Player p) {
        CompoundTag root = p.getPersistentData();
        CompoundTag k = root.getCompound(Player.PERSISTED_NBT_TAG);
        root.put(Player.PERSISTED_NBT_TAG, k);
        return k;
    }

    public static CompoundTag recordOf(ServerPlayer p) {
        return keep(p).getCompound(NBT);
    }

    public static void clear(ServerPlayer p) {
        keep(p).remove(NBT);
    }

    /** 이 사람이 도전하던 이야기 보스 (죽인 것이 보스면 그것, 아니면 40칸 안에서 가장 가까운 것). */
    public static LivingEntity bossNear(ServerPlayer p, DamageSource src) {
        Entity a = src == null ? null : src.getEntity();
        if (a instanceof LivingEntity l && storyBoss(p, l)) return l;
        LivingEntity best = null;
        double bd = Double.MAX_VALUE;
        for (LivingEntity l : p.level().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(40), x -> storyBoss(p, x))) {
            double d = l.distanceToSqr(p);
            if (d < bd) {
                bd = d;
                best = l;
            }
        }
        return best;
    }

    /**
     * 3.90.5 (R-1): 이 사람은 지금 이야기 보스전에서 쓰러지는가 — Gold 손실 · 부활 후유증을 면하는 기준.
     * 안내서는 "이야기의 보스와 싸우다 쓰러지면 / 기억의 문 안에서 쓰러져도 Gold 를 잃지 않는다"고 하는데, 예전에는 결계(seals.json)가 있는 보스 15종 곁에서만 그랬다
     * (선장 카스 · 위더 · 워든 · 엔더 드래곤 · 엘더 가디언 · Bosses'Rise 의 다섯 · 기억의 문 안의 다른 죽음은 Gold 를 잃었다).
     * 이제: ① 기억의 문 보스전의 일원이거나 ② 결계 보스 곁이거나 ③ 재도전권이 "이야기 보스와 싸우다 쓰러짐"으로 적는 경우(보스 목록의 보스 · 퀘스트가 잡으라는 보스가 40칸 안).
     * 야생의 월드 보스는 이야기 보스가 아니라 그대로 잃는다.
     */
    public static boolean inStoryFight(ServerPlayer p, DamageSource src) {
        try {
            if (StoryArena.sessionOfMember(p) != null) return true;
            if (StorySeals.nearStoryBoss(p)) return true;
            LivingEntity boss = bossNear(p, src);
            return boss != null && !com.rtshop.compat.BomdRules.worldBoss(boss);
        } catch (Throwable t) {
            RtShop.LOGGER.debug("[rtshop] story fight check", t);
            return false;
        }
    }

    /** 살아 있는 이야기 보스인가: 파티의 보스 목록에 있거나, 이 사람이 잡아야 하는 퀘스트 보스 (레이드 보스 · 플레이어는 아님). */
    public static boolean storyBoss(ServerPlayer p, LivingEntity l) {
        if (l instanceof Player || !l.isAlive() || l.getTags().contains(com.rtshop.raid.Raid.BOSS_TAG)) return false;
        if (BossCredit.isBoss(l)) return true;
        return MobRules.boss(l) && StoryArena.questWants(p, BossCredit.id(l));
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDeath(LivingDeathEvent event) {
        try {
            onDeath$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("BossRetry.onDeath", rtshop$t);
        }
    }

    private static void onDeath$safe(LivingDeathEvent event) {
        if (event.isCanceled() || !(event.getEntity() instanceof ServerPlayer p) || p.level().isClientSide()) return;
        try {
            record(p, event.getSource());
        } catch (Throwable t) {
            RtShop.LOGGER.debug("[rtshop] boss retry record", t);
        }
    }

    /** 쓰러진 자리를 적는다 (이야기 보스와 싸우던 중일 때만). 적었으면 true. */
    public static boolean record(ServerPlayer p, DamageSource src) {
        CompoundTag t = new CompoundTag();
        StoryArena.Session s = StoryArena.sessionOfMember(p);
        if (s != null) {
            t.putString("boss", s.boss);
            t.putBoolean("arena", true);
            t.putInt("slot", s.slot);
        } else {
            LivingEntity boss = bossNear(p, src);
            if (boss == null) return false;
            t.putString("boss", BossCredit.id(boss));
            t.putBoolean("arena", false);
            t.putString("dim", p.level().dimension().location().toString());
            t.putDouble("x", p.getX());
            t.putDouble("y", p.getY());
            t.putDouble("z", p.getZ());
            t.putDouble("bx", boss.getX());
            t.putDouble("by", boss.getY());
            t.putDouble("bz", boss.getZ());
        }
        t.putLong("at", now());
        keep(p).put(NBT, t);
        if (p.getInventory().contains(new net.minecraft.world.item.ItemStack(ModItems.BOSS_RETRY.get()))) {
            com.rtshop.notice.Notice.send(p, Component.translatable("rtshop.retry.hint", Hunts.name(t.getString("boss")), StoryArena.retryMinutes).withStyle(ChatFormatting.GOLD), false);
        }
        return true;
    }

    /** 남은 시간(초). 기록이 없거나 지났으면 0. */
    public static long secondsLeft(ServerPlayer p) {
        CompoundTag t = recordOf(p);
        if (t.isEmpty()) return 0;
        long left = t.getLong("at") + StoryArena.retryMinutes * 60_000L - now();
        return Math.max(0, left / 1000L);
    }

    private static void say(ServerPlayer p, String key, ChatFormatting color, Object... args) {
        com.rtshop.notice.Notice.send(p, Component.translatable(key, args).withStyle(color), false);
    }

    /** 표를 쓴다. USED = 표를 쓰고 돌아감 · FREE = 표를 쓰지 않고 돌아감 · FAILED = 못 감 (까닭은 알림으로). */
    public static int use(ServerPlayer p) {
        CompoundTag t = recordOf(p);
        if (t.isEmpty() || secondsLeft(p) <= 0) {
            say(p, "rtshop.retry.none", ChatFormatting.RED, StoryArena.retryMinutes);
            return FAILED;
        }
        if (StoryArena.sessionOfMember(p) != null) {
            say(p, "rtshop.retry.inside", ChatFormatting.RED);
            return FAILED;
        }
        if (!p.isAlive()) return FAILED;
        String boss = t.getString("boss");
        if (t.getBoolean("arena")) {
            StoryArena.Session s = StoryArena.session(t.getInt("slot"));
            if (s != null && s.boss.equals(boss) && StoryArena.rejoin(p, s)) {
                clear(p);
                say(p, "rtshop.retry.rejoined", ChatFormatting.GOLD, Hunts.name(boss));
                return USED;
            }
            if (!StoryArena.questWants(p, boss)) {
                say(p, "rtshop.retry.over", ChatFormatting.RED, Hunts.name(boss));
                return FAILED;
            }
            if (!StoryArena.enter(p, boss, false)) return FAILED;   // 까닭은 enter 가 알린다
            clear(p);
            if (StoryArena.retryFreeWhenOver) {
                say(p, "rtshop.retry.reopened_free", ChatFormatting.GOLD, Hunts.name(boss));
                return FREE;
            }
            say(p, "rtshop.retry.reopened", ChatFormatting.GOLD, Hunts.name(boss));
            return USED;
        }
        ResourceLocation dim = ResourceLocation.tryParse(t.getString("dim"));
        ServerLevel level = dim == null ? null : p.server.getLevel(ResourceKey.create(Registries.DIMENSION, dim));
        if (level == null) {
            say(p, "rtshop.retry.unsafe", ChatFormatting.RED);
            return FAILED;
        }
        Vec3 spot = safeSpot(level, t.getDouble("x"), t.getDouble("y"), t.getDouble("z"));
        if (spot == null) spot = safeSpot(level, t.getDouble("bx"), t.getDouble("by"), t.getDouble("bz"));
        if (spot == null) {
            say(p, "rtshop.retry.unsafe", ChatFormatting.RED);
            return FAILED;
        }
        if (p.isPassenger()) p.stopRiding();
        p.clearFire();
        p.fallDistance = 0;
        if (p instanceof net.minecraftforge.common.util.FakePlayer) p.setPos(spot.x, spot.y, spot.z);
        else p.teleportTo(level, spot.x, spot.y, spot.z, p.getYRot(), 0F);
        p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 100, 4, false, false, true));
        clear(p);
        say(p, "rtshop.retry.returned", ChatFormatting.GOLD, Hunts.name(boss));
        return USED;
    }

    private static boolean standable(ServerLevel level, BlockPos feet) {
        if (feet.getY() <= level.getMinBuildHeight() + 1 || feet.getY() >= level.getMaxBuildHeight() - 2) return false;
        BlockState below = level.getBlockState(feet.below()), at = level.getBlockState(feet), head = level.getBlockState(feet.above());
        if (below.getCollisionShape(level, feet.below()).isEmpty() || !below.getFluidState().isEmpty()) return false;
        if (below.is(net.minecraft.world.level.block.Blocks.MAGMA_BLOCK) || below.is(net.minecraft.world.level.block.Blocks.CACTUS)
                || below.is(net.minecraft.tags.BlockTags.CAMPFIRES) || below.is(net.minecraft.tags.BlockTags.FIRE)) return false;
        return at.getCollisionShape(level, feet).isEmpty() && head.getCollisionShape(level, feet.above()).isEmpty()
                && at.getFluidState().isEmpty() && head.getFluidState().isEmpty() && !at.is(net.minecraft.tags.BlockTags.FIRE);
    }

    /** 그 자리 곁에서 설 수 있는 곳: 먼저 같은 높이 둘레(±8칸), 없으면 넓게(24칸) 땅 윗면. 없으면 null. */
    public static Vec3 safeSpot(ServerLevel level, double x, double y, double z) {
        BlockPos c = BlockPos.containing(x, y, z);
        level.getChunk(c.getX() >> 4, c.getZ() >> 4);
        for (int r = 0; r <= 10; r++) {
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != r) continue;
                    for (int k = 0; k <= 16; k++) {
                        int dy = (k & 1) == 0 ? k / 2 : -(k + 1) / 2;
                        BlockPos f = c.offset(dx, dy, dz);
                        if (standable(level, f)) return new Vec3(f.getX() + 0.5, f.getY(), f.getZ() + 0.5);
                    }
                }
            }
        }
        for (int r = 0; r <= 24; r += 2) {
            for (int dx = -r; dx <= r; dx += 2) {
                for (int dz = -r; dz <= r; dz += 2) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != r) continue;
                    BlockPos top = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, c.offset(dx, 0, dz));
                    if (standable(level, top)) return new Vec3(top.getX() + 0.5, top.getY(), top.getZ() + 0.5);
                }
            }
        }
        return null;
    }
}
