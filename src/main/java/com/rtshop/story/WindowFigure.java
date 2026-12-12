package com.rtshop.story;

import com.rtshop.RtShop;
import com.rtshop.quest.QuestManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeableLeatherItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * 4.5.0 (5단계 이야기 · 숨은 사연 「가 · 지워진 마을의 아이」): 창 앞의 시든 사람.
 * 1장 「나는 모른다」 (story_1_06) 를 끝낸 사람이 밤에 마을 안에 있으면, 가끔 (하룻밤에 한 번까지) 12 ~ 16칸 떨어진 곳에 시든 사람의 모습 하나가 서서 이쪽을 본다.
 * 해치지 않는다. 다가가면 (6칸) 그 가락 (가사 없는) 이 아주 작게 들리고 연기처럼 흩어진다. 90초가 지나거나 날이 밝아도 사라진다.
 * 몸은 투명한 갑옷 거치대에 좀비 머리와 바랜 가죽 옷 — 마을의 철 골렘 · 몹이 노리지 않게. 뒤의 장 (종장) 에서 이름을 찾아 줄 사람 (docs/story_s5_plan.md 5절).
 * 4.9.3: 화면에는 그 위에 종장의 그 사람 모습 (npc_looks window_mother — NpcLooks.lookFor) 을 입힌다. 모습을 끈 화면에는 예전처럼 좀비 머리 · 가죽 옷.
 */
@Mod.EventBusSubscriber(modid = RtShop.MODID)
public final class WindowFigure {
    private WindowFigure() {
    }

    public static final String TAG = "rtshop_window_figure";
    /** 4.9.3: 창밖의 사람이 입는 모습의 인물 (npc_looks 열쇠 quest_window_mother — 종장의 밤길 동행과 같은 사람). */
    public static final String PERSON = "window_mother";
    private static final String NIGHT = "rtshop_window_night";
    /** 다 끝난 뒤 (뒤의 장에서 이름을 찾아 주면) 더는 오지 않게 하는 표식. */
    public static final String REST_FLAG = "window_rest";
    private static final int LIFE_TICKS = 90 * 20;
    /** 가락: 하프 음 높이 (가사 없는 짧은 가락 — 니코 말로는 「원장님도 모르는 노래」). */
    private static final float[] TUNE = Tunes.WINDOW;   // 4.6.0: 2장 심연의 기억 장면도 같은 가락을 쓴다 (Tunes)

    private record Live(UUID entity, ServerLevel level, long born, int[] tune) {
    }

    private static final Map<UUID, Live> LIVE = new HashMap<>();
    /** 점검용. */
    public static volatile int shownForTest, vanishedForTest, hummedForTest;

    @SubscribeEvent
    public static void onTick(TickEvent.PlayerTickEvent event) {
        try {
            onTick$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("WindowFigure.onTick", rtshop$t);
        }
    }

    private static void onTick$safe(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || event.side.isClient() || !(event.player instanceof ServerPlayer p)) return;
        Live live = LIVE.get(p.getUUID());
        if (live != null) {
            follow(p, live);
            return;
        }
        if (p.tickCount % 100 != 37 || p instanceof net.minecraftforge.common.util.FakePlayer) return;
        if (!eligible(p)) return;
        if (p.getRandom().nextInt(24) != 0) return;   // 5초마다 1/24 — 밤 마을에 있으면 평균 2분 안팎
        show(p);
    }

    /** 나타날 수 있는가: 1장 「나는 모른다」 를 끝냈고, 아직 쉬게 하지 않았고, 밤 · 지상 · 마을 안이며, 오늘 밤 아직 오지 않았다. */
    static boolean eligible(ServerPlayer p) {
        if (!QuestManager.isCompleted(p, "story_1_06") || QuestManager.hasFlag(p, REST_FLAG)) return false;
        ServerLevel level = p.serverLevel();
        if (level.dimension() != Level.OVERWORLD || !nightTime(level) || p.isSleeping()) return false;
        if (VoidGuard.guarded(level) || !com.rtshop.rules.TownSpawn.inTown(p)) return false;
        return pers(p).getLong(NIGHT) != night(level);
    }

    /** 해 질 녘 (13000) 부터 동틀 녘 (23000) 까지 — 날씨와 상관없이 시각으로만 (하늘 밝기는 틱마다 늦게 바뀐다). */
    static boolean nightTime(ServerLevel level) {
        long t = Math.floorMod(level.getDayTime(), 24000L);
        return t >= 13000 && t < 23000;
    }

    private static long night(ServerLevel level) {
        return (level.getDayTime() + 12000) / 24000;   // 해 질 녘 (13000) 부터 다음 날 아침까지를 한 밤으로
    }

    private static CompoundTag pers(ServerPlayer p) {
        CompoundTag root = p.getPersistentData();
        if (!root.contains(Player.PERSISTED_NBT_TAG)) root.put(Player.PERSISTED_NBT_TAG, new CompoundTag());
        return root.getCompound(Player.PERSISTED_NBT_TAG);
    }

    /** 12 ~ 16칸 떨어진 땅 위 (발과 머리 자리가 비고, 물이 아닌 곳) 에 세운다. 자리를 못 찾으면 이번엔 쉰다. */
    public static boolean show(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        for (int tries = 0; tries < 12; tries++) {
            double a = p.getRandom().nextDouble() * Math.PI * 2, d = 12 + p.getRandom().nextDouble() * 4;
            int x = Mth.floor(p.getX() + Math.cos(a) * d), z = Mth.floor(p.getZ() + Math.sin(a) * d);
            int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            BlockPos at = new BlockPos(x, y, z);
            if (Math.abs(y - p.getY()) > 6 || !level.getBlockState(at).isAir() || !level.getBlockState(at.above()).isAir()
                    || !level.getBlockState(at.below()).isSolidRender(level, at.below()) || !level.getFluidState(at.below()).isEmpty()) continue;
            ArmorStand s = EntityType.ARMOR_STAND.create(level);
            if (s == null) return false;
            double fx = x + 0.5, fz = z + 0.5;
            float yaw = (float) (Mth.atan2(p.getZ() - fz, p.getX() - fx) * Mth.RAD_TO_DEG) - 90F;
            s.moveTo(fx, y, fz, yaw, 0F);
            s.setYHeadRot(yaw);
            s.setYBodyRot(yaw);
            s.setInvisible(true);
            s.setNoBasePlate(true);
            s.setInvulnerable(true);
            s.setSilent(true);
            s.setNoGravity(true);
            s.addTag(TAG);
            s.getPersistentData().putUUID("rtshop_owner", p.getUUID());
            s.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.ZOMBIE_HEAD));
            s.setItemSlot(EquipmentSlot.CHEST, dyed(Items.LEATHER_CHESTPLATE, 0x5E6250));
            s.setItemSlot(EquipmentSlot.LEGS, dyed(Items.LEATHER_LEGGINGS, 0x4A4640));
            s.setItemSlot(EquipmentSlot.FEET, dyed(Items.LEATHER_BOOTS, 0x3C3228));
            level.addFreshEntity(s);
            com.rtshop.npc.NpcLooks.pushNow(p, s);   // 4.9.3: 첫 순간부터 그 사람 모습으로 (모습을 끈 화면에는 좀비 머리 · 가죽 옷)
            level.sendParticles(ParticleTypes.ASH, fx, y + 1, fz, 12, 0.3, 0.6, 0.3, 0.01);
            LIVE.put(p.getUUID(), new Live(s.getUUID(), level, level.getGameTime(), new int[]{-1, 0}));
            pers(p).putLong(NIGHT, night(level));
            shownForTest++;
            return true;
        }
        return false;
    }

    private static ItemStack dyed(net.minecraft.world.item.Item item, int rgb) {
        ItemStack st = new ItemStack(item);
        if (item instanceof DyeableLeatherItem d) d.setColor(st, rgb);
        return st;
    }

    /** 서 있는 동안: 주인 쪽을 보고, 다가오면 가락을 흘리고 흩어진다. 시간이 다 되거나 날이 밝거나 주인이 떠나면 조용히 사라진다. */
    private static void follow(ServerPlayer p, Live live) {
        Entity e = live.level().getEntity(live.entity());
        if (e == null || !e.isAlive()) {
            LIVE.remove(p.getUUID());
            return;
        }
        long age = live.level().getGameTime() - live.born();
        int[] tune = live.tune();
        if (tune[0] >= 0) {   // 가락을 흘리는 중 (6틱마다 한 음, tune[1] = 흘린 틱) — 다 흘리면 흩어짐
            if (tune[0] < TUNE.length && tune[1]++ % 6 == 0) {
                live.level().playSound(null, e.getX(), e.getY() + 1.5, e.getZ(), SoundEvents.NOTE_BLOCK_HARP.value(), SoundSource.AMBIENT, 0.35F, TUNE[tune[0]]);
                tune[0]++;
            }
            if (tune[0] >= TUNE.length) vanish(p, live, e);
            return;
        }
        boolean gone = p.level() != live.level() || age > LIFE_TICKS || !nightTime(live.level());
        if (gone) {
            vanish(p, live, e);
            return;
        }
        if (age % 10 == 0) {
            float yaw = (float) (Mth.atan2(p.getZ() - e.getZ(), p.getX() - e.getX()) * Mth.RAD_TO_DEG) - 90F;
            e.setYRot(yaw);
            e.setYHeadRot(yaw);
            if (e instanceof ArmorStand s) s.setYBodyRot(yaw);
        }
        if (p.distanceToSqr(e) <= 6 * 6) {
            tune[0] = 0;
            tune[1] = 0;
            hummedForTest++;
            com.rtshop.notice.Notice.send(p, Component.literal(StoryText.pick(p, "(…입이 달싹인다. 소리가 조금 샌다. 말이 아니라 가락이다. 가사 없는 그 가락.)",
                    "(…its lips move. A little sound escapes — not words, a tune. That tune, the one without words.)")));
        }
    }

    private static void vanish(ServerPlayer p, Live live, Entity e) {
        live.level().sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, e.getX(), e.getY() + 1.2, e.getZ(), 8, 0.25, 0.5, 0.25, 0.01);
        live.level().sendParticles(ParticleTypes.ASH, e.getX(), e.getY() + 1, e.getZ(), 20, 0.3, 0.7, 0.3, 0.02);
        e.discard();
        LIVE.remove(p.getUUID());
        vanishedForTest++;
    }

    /** 서버가 꺼졌다 켜지는 등으로 남은 모습은 치운다 (지금 서 있는 것만 산다). */
    @SubscribeEvent
    public static void onJoin(EntityJoinLevelEvent event) {
        try {
            onJoin$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("WindowFigure.onJoin", rtshop$t);
        }
    }

    private static void onJoin$safe(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide() || !event.getEntity().getTags().contains(TAG) || !event.loadedFromDisk()) return;
        event.setCanceled(true);
    }

    // ------------------------------------------------------------------ 점검용

    public static boolean eligibleForTest(ServerPlayer p) {
        return eligible(p);
    }

    public static Entity liveForTest(ServerPlayer p) {
        Live live = LIVE.get(p.getUUID());
        return live == null ? null : live.level().getEntity(live.entity());
    }

    /** 점검용: 나타난 지 ticks 만큼 지난 것으로 (90초가 지나 사라지는지 보려고). */
    public static void ageForTest(ServerPlayer p, long ticks) {
        Live live = LIVE.get(p.getUUID());
        if (live != null) LIVE.put(p.getUUID(), new Live(live.entity(), live.level(), live.born() - ticks, live.tune()));
    }

    /** 점검용: 한 틱을 흉내 낸다 (가짜 플레이어는 틱이 돌지 않음). */
    public static void tickForTest(ServerPlayer p) {
        Live live = LIVE.get(p.getUUID());
        if (live != null) follow(p, live);
    }

    public static void clearForTest(ServerPlayer p) {
        Live live = LIVE.remove(p.getUUID());
        if (live != null) {
            Entity e = live.level().getEntity(live.entity());
            if (e != null) e.discard();
        }
        pers(p).remove(NIGHT);
    }
}
