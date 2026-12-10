package com.rtshop.world;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.rtshop.RtShop;
import com.rtshop.economy.Economy;
import com.rtshop.economy.EconomyData;
import com.rtshop.net.ShopNet;
import com.rtshop.net.StoryPacket;
import com.rtshop.notice.Notice;
import com.rtshop.rules.MobRules;
import com.rtshop.rules.TownSpawn;
import com.rtshop.story.StoryGates;
import com.rtshop.story.StoryText;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntArrayTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.raid.Raider;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.EntityLeaveLevelEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.living.ShieldBlockEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.PacketDistributor;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * 4.5.0 (6단계 세계 사건 · 의견 35 「기습 습격 이벤트 · 기여도 보상」, 사용자 12-10 13:21 「추천대로 하되, 기습 습격의 발생 수치는 랜덤으로」 ·
 * 13:24 「기습 습격의 빈도를 더 줄여줘」 — docs/plan_world_1210.md · docs/worklist.md).
 * <ul>
 * <li>언제: 다음 습격까지 90 ~ 210분 사이 무작위 (서버에 사람이 있는 시간만 셈, ambush.json). 그때마다 마을 습격 / 들판 기습 반반.</li>
 * <li>마을 습격: 종이 울리고 (45초) 마을 문 쪽으로 몰려옴. 마을에 아무도 없으면 열지 않음 (들판 기습으로). [합류] = 마을로 바로.</li>
 * <li>들판 기습: 마을 밖에 있는 사람 하나의 곁 (14 ~ 22칸) 을 둘러쌈. [합류] = 방향 · 거리만 (멀리서 공짜로 날아오지 않게).
 *     보스와 싸우는 중 · 기억의 문 · 시련 · 레이드 · 오버월드 밖에서는 그 사람 곁에 생기지 않음. 「내 곁 들판 기습 받지 않기」 (/rtshop ambush optout).</li>
 * <li>세 파: ① 약탈자 4 + 사람 수 × 2 ② 변명자 · 약탈자 ③ 잿빛 무리 대장 + 호위. 첫 파부터 6분 안에 대장을 쓰러뜨리면 막음, 못 막으면 보상 없음 (그 밖의 벌 없음).
 *     앞 파가 ¼ 이하로 줄거나 100초가 지나면 다음 파.</li>
 * <li>대장 체력 = 그 장 보스의 약 ⅓ (1장 80 · 2장 160 · 3장 170 · 4장 230 · 종장 260, 한 사람 기준 · 한 명마다 +60%). 장 = 가까이 있는 사람들의 가운데 값.
 *     최대 체력은 250 까지만 올리고 나머지는 받는 피해를 나눔 (보스로 세지 않게 — mob_rules 의 bossHealth 300).</li>
 * <li>기여도 = 피해 + 처치 × 60 (대장 600) + 지킴 (방패로 막은 피해 · 몸으로 받은 피해의 절반 · 마을 습격에서 종 곁 1초마다 2) + 살림 (남을 회복한 양 × 1.5).
 *     판돈 3,000 G × 함께 싸운 사람 수 × 장 배율 (0.7 · 0.85 · 1 · 1.2 · 1.4) 을 기여 몫대로, 조금이라도 싸운 사람은 평균 몫의 10% 이상.
 *     1 ~ 3위 습격 전리품 상자 (1위 2개). 접속하지 않은 사람의 몫은 예금으로, 상자는 다음 접속 때.</li>
 * <li>화면: 위의 보스 줄 (「다 · 보스 줄형」 — 무리의 남은 힘 · 파 · 남은 시간 · 내 몫 · 1위), 처음 알림은 그 아래 쪽지 + [합류],
 *     끝나면 시상대 (「나」, client/AmbushResultScreen).</li>
 * </ul>
 */
@Mod.EventBusSubscriber(modid = RtShop.MODID)
public final class Ambush {
    private Ambush() {
    }

    public static final String TAG = "rtshop_ambush", CAPTAIN = "rtshop_ambush_captain";
    static final String ID = "rtshop_ambush_id", DIV = "rtshop_ambush_div", DMG = "rtshop_ambush_dmg";
    /** 플레이어의 지워지지 않는 자료: 내 곁 들판 기습 받지 않기. */
    public static final String OPT_OUT = "rtshop_ambush_optout";
    /** 대장의 최대 체력 상한 (보스로 세지 않게 — mob_rules 의 bossHealth 300 아래). 그 위는 받는 피해를 나눔. */
    public static final double CAPTAIN_MAX = 250;
    static final int CARD_TICKS = 20 * 20;
    static final RandomSource RNG = RandomSource.create();

    public enum Kind {TOWN, FIELD}

    public enum Phase {WARN, WAVE, WON, FAILED}

    /** 한 사람의 기여. */
    public static final class Contrib {
        public String name = "";
        public double damage, guard, heal, bell;
        public int kills;
        public boolean captain;

        public double score(AmbushConfig c) {
            return damage + kills * c.killPoints + (captain ? c.captainKillPoints : 0) + guard + bell + heal * c.healWeight;
        }
    }

    public static final class Horde {
        public final long id;
        public final Kind kind;
        public final ServerLevel level;
        public final double cx, cy, cz;
        /** 들판 기습: 둘러싼 사람. */
        public final UUID target;
        public final String targetName;
        /** 들판 기습의 자리 (마을에서 본 방향 0 ~ 7, rtshop.dir.N). 마을 습격은 −1. */
        public final int placeDir;
        public Phase phase = Phase.WARN;
        public int wave;
        public long born, warnUntil, waveAt, firstWaveAt;
        public int chapter = 1, people = 1;
        /** 습격 몹 (불러오지 않은 청크에 있는 것도 — 죽거나 지워질 때 뺀다). */
        public final List<UUID> mobs = new ArrayList<>();
        public int waveSpawned;
        /** 파마다 무리의 힘 (체력 합, 대장은 나누는 몫까지). */
        public final double[] planned = new double[3];
        public UUID captain;
        public boolean captainDown;
        /** 대장 쪽이 오는 방향 (마을 습격의 「문」). */
        public double gateAngle;
        public final Map<UUID, Contrib> contrib = new LinkedHashMap<>();
        public final Set<UUID> joined = new HashSet<>(), teleported = new HashSet<>();
        public long emptySince = -1;
        /** 마지막으로 돈 때 (틱). */
        public long lastTick;
        public String endReason = "";
        public final List<JsonObject> results = new ArrayList<>();

        Horde(long id, Kind kind, ServerLevel level, double x, double y, double z, UUID target, String targetName, int placeDir) {
            this.id = id;
            this.kind = kind;
            this.level = level;
            this.cx = x;
            this.cy = y;
            this.cz = z;
            this.target = target;
            this.targetName = targetName;
            this.placeDir = placeDir;
        }
    }

    static Horde cur;
    /** 점검용: 마지막으로 끝난 습격. */
    public static volatile Horde lastForTest;
    /** 점검용: 가짜 플레이어도 사람으로 · 저절로 열리지 않게. */
    public static final Set<UUID> testPlayers = new HashSet<>();
    public static volatile boolean pausedForTest;
    public static volatile int startedForTest, wavesForTest, finishedForTest, healHookedForTest;
    static long lastOtherRaid = Long.MIN_VALUE / 2;

    public static Horde current() {
        return cur;
    }

    // ------------------------------------------------------------------ 저장 (다음 습격까지 · 받지 못한 상자)

    public static final class Data extends SavedData {
        public long left = -1;
        /** 접속하지 않은 동안 받은 상자: 사람 → 장 목록. */
        public final Map<UUID, List<Integer>> chests = new HashMap<>();

        public static Data get(MinecraftServer server) {
            return server.overworld().getDataStorage().computeIfAbsent(Data::load, Data::new, "rtshop_ambush");
        }

        static Data load(CompoundTag t) {
            Data d = new Data();
            d.left = t.getLong("left");
            if (!t.contains("left")) d.left = -1;
            ListTag l = t.getList("chests", Tag.TAG_COMPOUND);
            for (int i = 0; i < l.size(); i++) {
                CompoundTag c = l.getCompound(i);
                if (!c.hasUUID("id")) continue;
                List<Integer> ch = new ArrayList<>();
                for (int v : c.getIntArray("ch")) ch.add(v);
                if (!ch.isEmpty()) d.chests.put(c.getUUID("id"), ch);
            }
            return d;
        }

        @Override
        public CompoundTag save(CompoundTag t) {
            t.putLong("left", left);
            ListTag l = new ListTag();
            for (Map.Entry<UUID, List<Integer>> e : chests.entrySet()) {
                CompoundTag c = new CompoundTag();
                c.putUUID("id", e.getKey());
                c.put("ch", new IntArrayTag(e.getValue().stream().mapToInt(Integer::intValue).toArray()));
                l.add(c);
            }
            t.put("chests", l);
            return t;
        }
    }

    /** 다음 습격까지 (틱): min ~ max 분 사이 무작위. */
    public static long rollDelay(AmbushConfig c, RandomSource r) {
        double m = c.minMinutes + r.nextDouble() * Math.max(0, c.maxMinutes - c.minMinutes);
        return Math.max(20, Math.round(m * 60 * 20));
    }

    // ------------------------------------------------------------------ 장 · 사람

    /** 이 사람이 지금 있는 장 (1 ~ 4, 종장 5). */
    public static int chapterOf(ServerPlayer p) {
        if (StoryGates.chapterDone(p, 4)) return 5;
        if (StoryGates.chapterDone(p, 3)) return 4;
        if (StoryGates.chapterDone(p, 2)) return 3;
        if (StoryGates.chapterDone(p, 1)) return 2;
        return 1;
    }

    /** 가운데 값 (둘이면 낮은 쪽 — 앞선 사람 하나 때문에 다른 사람이 못 버티지 않게). 없으면 1. */
    public static int median(List<Integer> chapters) {
        if (chapters.isEmpty()) return 1;
        List<Integer> s = new ArrayList<>(chapters);
        s.sort(Integer::compare);
        return s.get((s.size() - 1) / 2);
    }

    public static double captainHp(AmbushConfig c, int chapter, int people) {
        return AmbushConfig.at(c.captainHp, chapter) * (1 + c.captainHpPerExtra * Math.max(0, people - 1));
    }

    static List<ServerPlayer> online(MinecraftServer server) {
        List<ServerPlayer> out = new ArrayList<>();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) if (!(p instanceof FakePlayer)) out.add(p);
        if (!testPlayers.isEmpty()) {
            for (ServerLevel l : server.getAllLevels()) {
                for (ServerPlayer p : l.players()) if (testPlayers.contains(p.getUUID()) && !out.contains(p)) out.add(p);
            }
            for (UUID id : testPlayers) {
                ServerPlayer p = FAKES.get(id);
                if (p != null && !out.contains(p)) out.add(p);
            }
        }
        return out;
    }

    /** 점검용 가짜 플레이어 (세계의 플레이어 목록에 없음). */
    static final Map<UUID, ServerPlayer> FAKES = new HashMap<>();

    public static void addTestPlayer(ServerPlayer p) {
        testPlayers.add(p.getUUID());
        FAKES.put(p.getUUID(), p);
    }

    public static void clearTestPlayers() {
        testPlayers.clear();
        FAKES.clear();
    }

    /**
     * 이 사람이 습격에 함께할 수 있는가. field = 들판 기습이 이 사람 곁에 생겨도 되는가 (오버월드 · 마을 밖 · 받지 않기 꺼 둠).
     * 보스와 싸우는 중 (48칸 안의 보스) · 기억의 문 · 시련 · 레이드 구역 · 바닐라 약탈자 습격 안에서는 빠진다.
     */
    public static boolean eligible(ServerPlayer p, boolean field) {
        if (p == null || !p.isAlive() || p.isSpectator() || (p.isCreative() && !testPlayers.contains(p.getUUID()))) return false;
        if (p instanceof FakePlayer && !testPlayers.contains(p.getUUID())) return false;
        ServerLevel l = p.serverLevel();
        if (com.rtshop.story.VoidGuard.guarded(l) || l.dimension() == com.rtshop.story.StoryArena.DIM) return false;
        try {
            if (com.rtshop.raid.Raid.inArena(p) || com.rtshop.growth.TrialRoom.of(p) != null) return false;
        } catch (Throwable ignored) {
        }
        if (field) {
            if (l.dimension() != Level.OVERWORLD || nearTown(p, AmbushConfig.get().townRadius * 1.5) || optedOut(p)) return false;
            if (l.getRaidAt(p.blockPosition()) != null) return false;
        }
        return l.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(48), e -> e.isAlive() && !e.getTags().contains(TAG) && MobRules.boss(e)).isEmpty();
    }

    /** 마을 기준 자리에서 r 칸 안인가 (같은 세계). 마을 자리가 없으면 false. */
    public static boolean nearTown(ServerPlayer p, double r) {
        TownSpawn.Arrival t = TownSpawn.townPoint(p.server);
        if (t == null || t.level() != p.serverLevel()) return false;
        double dx = p.getX() - t.x(), dz = p.getZ() - t.z();
        return dx * dx + dz * dz <= r * r;
    }

    public static boolean optedOut(ServerPlayer p) {
        return pers(p).getBoolean(OPT_OUT);
    }

    public static void setOptOut(ServerPlayer p, boolean on) {
        pers(p).putBoolean(OPT_OUT, on);
    }

    private static CompoundTag pers(ServerPlayer p) {
        CompoundTag root = p.getPersistentData();
        if (!root.contains(Player.PERSISTED_NBT_TAG)) root.put(Player.PERSISTED_NBT_TAG, new CompoundTag());
        return root.getCompound(Player.PERSISTED_NBT_TAG);
    }

    static List<ServerPlayer> near(MinecraftServer server, Horde ev, double r) {
        List<ServerPlayer> out = new ArrayList<>();
        for (ServerPlayer p : online(server)) {
            if (p.level() != ev.level || !p.isAlive() || p.isSpectator()) continue;
            double dx = p.getX() - ev.cx, dz = p.getZ() - ev.cz;
            if (dx * dx + dz * dz <= r * r && Math.abs(p.getY() - ev.cy) < 64) out.add(p);
        }
        return out;
    }

    /** 8방위 (rtshop.dir.N: 0 남 · 1 남서 · 2 서 · 3 북서 · 4 북 · 5 북동 · 6 동 · 7 남동) — from 에서 to 쪽. */
    public static int dir(double fromX, double fromZ, double toX, double toZ) {
        double dx = toX - fromX, dz = toZ - fromZ;
        return Math.floorMod((int) Math.round(Math.toDegrees(Math.atan2(-dx, dz)) / 45.0), 8);
    }

    // ------------------------------------------------------------------ 시간 흐름

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        try {
            onServerTick$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("Ambush.onServerTick", rtshop$t);
        }
    }

    private static void onServerTick$safe(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || event.getServer() == null) return;
        MinecraftServer server = event.getServer();
        long now = server.getTickCount();
        Horde ev = cur;
        if (ev != null) {
            tick(server, ev, now);
            return;
        }
        if (now % 20 != 0 || pausedForTest) return;
        if (now % 1200 == 0) watchOtherRaids(server, now);
        AmbushConfig c = AmbushConfig.get();
        if (!c.enabled || online(server).size() < c.minPlayers) return;
        Data d = Data.get(server);
        if (d.left < 0) {
            d.left = rollDelay(c, RNG);
            d.setDirty();
        }
        d.left -= 20;
        if (d.left % 1200 == 0) d.setDirty();
        if (d.left > 0) return;
        d.left = rollDelay(c, RNG);
        d.setDirty();
        if (now - lastOtherRaid < c.otherRaidMinutes * 1200L) {
            d.left = Math.min(d.left, 10 * 1200L);   // 다른 습격 바로 뒤 — 10분 뒤에 다시
            return;
        }
        Kind k = RNG.nextDouble() < c.townChance ? Kind.TOWN : Kind.FIELD;
        if (start(server, k, null) == null && start(server, k == Kind.TOWN ? Kind.FIELD : Kind.TOWN, null) == null) {
            d.left = Math.min(d.left, 10 * 1200L);   // 열 수 있는 자리가 없었음 — 10분 뒤에 다시
        }
    }

    /** 바닐라 약탈자 습격이 사람 곁에 있었는가 (1분마다): 있었으면 otherRaidMinutes 동안 기습을 미룬다. */
    static void watchOtherRaids(MinecraftServer server, long now) {
        for (ServerPlayer p : online(server)) {
            if (p.serverLevel().getRaidAt(p.blockPosition()) != null) {
                lastOtherRaid = now;
                return;
            }
        }
    }

    /** 습격을 연다. kind 의 자리가 없으면 null. forced = 들판 기습을 이 사람 곁에 (명령 · 점검). */
    public static Horde start(MinecraftServer server, Kind kind, ServerPlayer forced) {
        if (cur != null) return null;
        AmbushConfig c = AmbushConfig.get();
        Horde ev;
        long id = System.nanoTime() ^ RNG.nextLong();
        if (kind == Kind.TOWN) {
            TownSpawn.Arrival t = TownSpawn.townPoint(server);
            if (t == null) return null;
            boolean someone = false;
            for (ServerPlayer p : online(server)) if (eligible(p, false) && nearTown(p, c.townRadius)) someone = true;
            if (!someone && forced == null) return null;
            ev = new Horde(id, kind, t.level(), t.x(), t.y(), t.z(), null, "", -1);
            ev.gateAngle = RNG.nextDouble() * Math.PI * 2;
        } else {
            ServerPlayer p = forced;
            if (p == null) {
                List<ServerPlayer> cand = new ArrayList<>();
                for (ServerPlayer q : online(server)) if (eligible(q, true)) cand.add(q);
                if (cand.isEmpty()) return null;
                p = cand.get(RNG.nextInt(cand.size()));
            }
            TownSpawn.Arrival t = TownSpawn.townPoint(server);
            BlockPos spawn = p.serverLevel().getSharedSpawnPos();
            int place = t != null && t.level() == p.serverLevel() ? dir(t.x(), t.z(), p.getX(), p.getZ()) : dir(spawn.getX(), spawn.getZ(), p.getX(), p.getZ());
            ev = new Horde(id, kind, p.serverLevel(), p.getX(), p.getY(), p.getZ(), p.getUUID(), p.getGameProfile().getName(), place);
        }
        ev.born = server.getTickCount();
        ev.warnUntil = ev.born + 20L * (kind == Kind.TOWN ? c.townWarnSeconds : c.fieldWarnSeconds);
        cur = ev;
        startedForTest++;
        announce(server, ev);
        RtShop.LOGGER.info("[rtshop] 기습 습격: {} ({}, {}, {}) {}", kind, (int) ev.cx, (int) ev.cy, (int) ev.cz, ev.targetName);
        return ev;
    }

    static void tick(MinecraftServer server, Horde ev, long now) {
        AmbushConfig c = AmbushConfig.get();
        ev.lastTick = now;
        if (ev.phase == Phase.WARN) {
            if (ev.kind == Kind.TOWN && (now - ev.born) % 100 == 0) ev.level.playSound(null, ev.cx, ev.cy, ev.cz, SoundEvents.BELL_BLOCK, SoundSource.BLOCKS, 3F, 1F);
            if (now >= ev.warnUntil) {
                List<ServerPlayer> here = near(server, ev, ev.kind == Kind.TOWN ? Math.max(48, c.townRadius) : 64);
                here.removeIf(p -> !eligible(p, false));
                if (here.isEmpty()) {
                    cancel(server, ev);
                    return;
                }
                List<Integer> ch = new ArrayList<>();
                for (ServerPlayer p : here) ch.add(chapterOf(p));
                ev.chapter = median(ch);
                ev.people = Math.max(1, Math.min(12, here.size()));
                plan(ev, c);
                ev.firstWaveAt = now;
                ev.phase = Phase.WAVE;
                spawnWave(server, ev, 1, now);
            }
            if (now % 10 == 0) hud(server, ev, now);
            return;
        }
        if (ev.phase != Phase.WAVE) {
            cur = null;
            return;
        }
        if (ev.captainDown) {
            finish(server, ev, true);
            return;
        }
        if (now % 20 == 0) {
            prune(ev);
            steer(server, ev);
            bell(server, ev, c);
            if (ev.wave < 3 && (aliveInWave(ev) <= ev.waveSpawned / 4 || now - ev.waveAt > 100 * 20L)) spawnWave(server, ev, ev.wave + 1, now);
            if (now - ev.firstWaveAt > c.timeLimitSeconds * 20L) {
                ev.endReason = "time";
                finish(server, ev, false);
                return;
            }
            if (near(server, ev, 128).isEmpty()) {
                if (ev.emptySince < 0) ev.emptySince = now;
                else if (now - ev.emptySince > 60 * 20L) {
                    ev.endReason = "gone";
                    finish(server, ev, false);
                    return;
                }
            } else ev.emptySince = -1;
        }
        if (now % 10 == 0) hud(server, ev, now);
    }

    /** 점검용: 시간을 건너뛰어 한 번 돈다 (now = 그 시각의 틱). */
    public static void tickForTest(MinecraftServer server, long now) {
        Horde ev = cur;
        if (ev != null) tick(server, ev, now);
    }

    // ------------------------------------------------------------------ 파

    static int[] counts(int wave, int n) {
        // {약탈자, 변명자}
        return switch (wave) {
            case 1 -> new int[]{Math.min(28, 4 + 2 * n), 0};
            case 2 -> new int[]{Math.min(14, 2 + n), Math.min(14, 2 + n)};
            default -> new int[]{Math.min(10, 1 + (n + 1) / 2), Math.min(10, 1 + n / 2)};
        };
    }

    static void plan(Horde ev, AmbushConfig c) {
        double hp = 24 * AmbushConfig.at(c.mobHealthMul, ev.chapter);
        for (int w = 1; w <= 3; w++) {
            int[] k = counts(w, ev.people);
            ev.planned[w - 1] = (k[0] + k[1]) * hp + (w == 3 ? captainHp(c, ev.chapter, ev.people) : 0);
        }
    }

    public static double total(Horde ev) {
        return ev.planned[0] + ev.planned[1] + ev.planned[2];
    }

    /** 무리의 남은 힘 (살아 있는 몹의 체력 × 나누는 몫 + 아직 오지 않은 파). */
    public static double remaining(Horde ev) {
        double r = 0;
        for (UUID id : ev.mobs) {
            Entity e = ev.level.getEntity(id);
            if (e instanceof LivingEntity l && l.isAlive()) r += l.getHealth() * div(l);
            else if (e == null) r += 24;   // 불러오지 않은 청크에 있는 것
        }
        for (int w = ev.wave + 1; w <= 3; w++) r += ev.planned[w - 1];
        return r;
    }

    static double div(Entity e) {
        double d = e.getPersistentData().getDouble(DIV);
        return d > 1 ? d : 1;
    }

    static void spawnWave(MinecraftServer server, Horde ev, int wave, long now) {
        AmbushConfig c = AmbushConfig.get();
        List<ServerPlayer> here = near(server, ev, 64);
        int n = Math.max(ev.people, Math.min(12, here.size()));
        int[] k = counts(wave, n);
        double hpMul = AmbushConfig.at(c.mobHealthMul, ev.chapter), dmgMul = AmbushConfig.at(c.mobDamageMul, ev.chapter);
        ev.wave = wave;
        ev.waveAt = now;
        ev.waveSpawned = 0;
        double strength = 0;
        // 마을 습격은 「문」 한쪽 (±40°) 에서, 들판 기습은 둘레 모두에서
        double a0 = ev.kind == Kind.TOWN ? ev.gateAngle + (wave - 1) * 0.6 : 0, spread = ev.kind == Kind.TOWN ? Math.toRadians(40) : Math.PI;
        double rMin = ev.kind == Kind.TOWN ? 20 : 14, rMax = ev.kind == Kind.TOWN ? 34 : 22;
        for (int i = 0; i < k[0] + k[1]; i++) {
            EntityType<? extends Mob> type = i < k[0] ? EntityType.PILLAGER : EntityType.VINDICATOR;
            Mob m = mob(ev, type, spot(ev, a0, spread, rMin, rMax), wave, hpMul, dmgMul);
            if (m != null) strength += m.getMaxHealth();
        }
        if (wave == 3) {
            Mob cap = mob(ev, EntityType.VINDICATOR, spot(ev, a0, spread * 0.5, rMin, rMax), 3, 1, dmgMul);
            if (cap != null) {
                double target = captainHp(c, ev.chapter, n);
                double max = Math.min(target, CAPTAIN_MAX);
                AttributeInstance mh = cap.getAttribute(Attributes.MAX_HEALTH);
                if (mh != null) mh.setBaseValue(max);
                cap.setHealth((float) max);
                cap.getPersistentData().putDouble(DIV, target / max);
                cap.addTag(CAPTAIN);
                cap.setCustomName(Component.translatable("rtshop.ambush.captain").withStyle(ChatFormatting.GOLD));
                cap.setCustomNameVisible(true);
                cap.setItemSlot(EquipmentSlot.HEAD, net.minecraft.world.entity.raid.Raid.getLeaderBannerInstance());   // 습격 대장의 깃발 (순찰 대장이 아니라 나쁜 징조는 없음)
                cap.setDropChance(EquipmentSlot.HEAD, 0F);
                cap.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_AXE));
                cap.addEffect(new MobEffectInstance(MobEffects.GLOWING, 20 * 60 * 10, 0, false, false));
                ev.captain = cap.getUUID();
                strength += target;
            }
        }
        ev.planned[wave - 1] = strength;
        wavesForTest++;
        float pitch = wave == 3 ? 0.7F : 1.0F;
        ev.level.playSound(null, ev.cx, ev.cy, ev.cz, SoundEvents.RAID_HORN.value(), SoundSource.HOSTILE, 4F, pitch);
        for (ServerPlayer p : near(server, ev, 128)) {
            Notice.send(p, Component.translatable(wave == 3 ? "rtshop.ambush.wave3" : "rtshop.ambush.wave", wave).withStyle(wave == 3 ? ChatFormatting.RED : ChatFormatting.GOLD));
        }
    }

    /** 무리가 설 자리: 가운데에서 rMin ~ rMax 칸, 각도 a0 ± spread, 발밑이 단단하고 머리 위가 빈 곳. 못 찾으면 가운데 가까이. */
    static BlockPos spot(Horde ev, double a0, double spread, double rMin, double rMax) {
        ServerLevel level = ev.level;
        for (int tries = 0; tries < 30; tries++) {
            double a = a0 + (RNG.nextDouble() * 2 - 1) * spread, d = rMin + RNG.nextDouble() * (rMax - rMin);
            int x = Mth.floor(ev.cx + Math.cos(a) * d), z = Mth.floor(ev.cz + Math.sin(a) * d);
            if (!level.hasChunkAt(new BlockPos(x, (int) ev.cy, z))) continue;
            int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            if (Math.abs(y - ev.cy) > 16) continue;
            BlockPos at = new BlockPos(x, y, z);
            if (level.getBlockState(at.below()).getCollisionShape(level, at.below()).isEmpty() || !level.getFluidState(at.below()).isEmpty()) continue;
            if (!level.getBlockState(at).getCollisionShape(level, at).isEmpty() || !level.getBlockState(at.above()).getCollisionShape(level, at.above()).isEmpty()) continue;
            return at;
        }
        int x = Mth.floor(ev.cx + Math.cos(a0) * rMin * 0.5), z = Mth.floor(ev.cz + Math.sin(a0) * rMin * 0.5);
        return new BlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), z);
    }

    static Mob mob(Horde ev, EntityType<? extends Mob> type, BlockPos at, int wave, double hpMul, double dmgMul) {
        ServerLevel level = ev.level;
        Mob m = type.create(level);
        if (m == null) return null;
        m.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, RNG.nextFloat() * 360F, 0F);
        try {
            m.finalizeSpawn(level, level.getCurrentDifficultyAt(at), MobSpawnType.EVENT, null, null);   // 쇠뇌 · 도끼
        } catch (Throwable ignored) {
        }
        m.setPersistenceRequired();
        if (m instanceof Raider r) {
            r.setCanJoinRaid(false);
            r.setPatrolLeader(false);
        }
        m.addTag(TAG);
        m.getPersistentData().putLong(ID, ev.id);
        m.getPersistentData().putInt("rtshop_ambush_wave", wave);
        m.getPersistentData().putBoolean(MobRules.SPAWN_OK, true);
        if (dmgMul != 1) m.getPersistentData().putDouble(DMG, dmgMul);
        AttributeInstance fr = m.getAttribute(Attributes.FOLLOW_RANGE);
        if (fr != null) fr.setBaseValue(Math.max(fr.getBaseValue(), 48));
        if (hpMul != 1) {
            AttributeInstance mh = m.getAttribute(Attributes.MAX_HEALTH);
            if (mh != null) mh.setBaseValue(mh.getBaseValue() * hpMul);
            m.setHealth(m.getMaxHealth());
        }
        if (!level.addFreshEntity(m)) return null;
        level.sendParticles(ParticleTypes.LARGE_SMOKE, m.getX(), m.getY() + 1, m.getZ(), 8, 0.3, 0.5, 0.3, 0.02);
        ev.mobs.add(m.getUUID());
        ev.waveSpawned++;
        return m;
    }

    /** 지금 파에서 아직 남은 몹 (불러오지 않은 청크에 있는 것도 셈). */
    public static int aliveInWave(Horde ev) {
        int n = 0;
        for (UUID id : ev.mobs) {
            Entity e = ev.level.getEntity(id);
            if (e == null || e.isAlive() && e.getPersistentData().getInt("rtshop_ambush_wave") == ev.wave) n++;
        }
        return n;
    }

    /** 죽었거나 지워진 몹을 뺀다 (불러오지 않은 청크에 있는 것은 남김). */
    static void prune(Horde ev) {
        ev.mobs.removeIf(id -> {
            Entity e = ev.level.getEntity(id);
            return e != null && (!e.isAlive() || e.isRemoved());
        });
    }

    /** 무리를 이끈다: 가까운 사람 (40칸) 을 노리게, 없으면 가운데 (들판 = 둘러싼 사람) 쪽으로. 너무 멀리 간 것은 되돌림. */
    static void steer(MinecraftServer server, Horde ev) {
        List<ServerPlayer> people = near(server, ev, 96);
        people.removeIf(p -> !eligible(p, false));
        for (UUID id : ev.mobs) {
            if (!(ev.level.getEntity(id) instanceof Mob m) || !m.isAlive()) continue;
            double dx = m.getX() - ev.cx, dz = m.getZ() - ev.cz;
            if (dx * dx + dz * dz > 80 * 80) {
                BlockPos back = spot(ev, RNG.nextDouble() * Math.PI * 2, Math.PI, 16, 24);
                m.teleportTo(back.getX() + 0.5, back.getY(), back.getZ() + 0.5);
                m.getNavigation().stop();
            }
            LivingEntity t = m.getTarget();
            if (t instanceof Player && t.isAlive() && t.distanceToSqr(m) < 40 * 40) continue;
            ServerPlayer best = null;
            double bd = 40 * 40;
            for (ServerPlayer p : people) {
                double d = p.distanceToSqr(m);
                if (d < bd) {
                    bd = d;
                    best = p;
                }
            }
            if (best != null) m.setTarget(best);
            else m.getNavigation().moveTo(ev.cx, ev.cy, ev.cz, 1.0);
        }
    }

    /** 마을 습격: 종 곁에 머문 사람에게 1초마다 「지킴」 (무리가 32칸 안에 있을 때만). */
    static void bell(MinecraftServer server, Horde ev, AmbushConfig c) {
        if (ev.kind != Kind.TOWN || c.bellPerSecond <= 0) return;
        boolean pressing = false;
        for (UUID id : ev.mobs) {
            Entity e = ev.level.getEntity(id);
            if (e != null && e.isAlive() && e.distanceToSqr(ev.cx, ev.cy, ev.cz) < 32 * 32) pressing = true;
        }
        if (!pressing) return;
        for (ServerPlayer p : near(server, ev, c.bellRadius)) if (eligible(p, false)) contrib(ev, p).bell += c.bellPerSecond;
    }

    static Contrib contrib(Horde ev, ServerPlayer p) {
        Contrib k = ev.contrib.computeIfAbsent(p.getUUID(), x -> new Contrib());
        k.name = p.getGameProfile().getName();
        return k;
    }

    /** 점검용: 기여를 더한다. */
    public static Contrib contribForTest(ServerPlayer p) {
        return cur == null ? null : contrib(cur, p);
    }

    // ------------------------------------------------------------------ 끝

    /** 끝난 자리의 사람 (기여 순). */
    public record Row(UUID id, String name, double score) {
    }

    public static List<Row> ranking(Horde ev) {
        AmbushConfig c = AmbushConfig.get();
        List<Row> rows = new ArrayList<>();
        for (Map.Entry<UUID, Contrib> e : ev.contrib.entrySet()) {
            double s = e.getValue().score(c);
            if (s > 0) rows.add(new Row(e.getKey(), e.getValue().name, s));
        }
        rows.sort(Comparator.comparingDouble(Row::score).reversed());
        return rows;
    }

    /** 판돈 = poolPerPlayer × 사람 수 × 장 배율. */
    public static long pool(AmbushConfig c, int people, int chapter) {
        return Math.round(c.poolPerPlayer * Math.max(0, people) * AmbushConfig.at(c.chapterMul, chapter));
    }

    /**
     * 판돈을 기여 몫대로 나눈다. 조금이라도 싸운 사람 (점수 > 0) 은 적어도 평균 몫 × minShare — 그 몫을 먼저 떼고 나머지를 다시 나눔.
     * 반올림으로 남는 Gold 는 1위에게. 합은 늘 판돈과 같다.
     */
    public static long[] split(long pool, double[] scores, double minShare) {
        int n = scores.length;
        long[] out = new long[n];
        if (n == 0 || pool <= 0) return out;
        double floor = minShare * pool / n;
        boolean[] fixed = new boolean[n];
        double[] share = new double[n];
        for (int iter = 0; iter <= n; iter++) {
            double rest = pool, sum = 0;
            int free = 0;
            for (int i = 0; i < n; i++) {
                if (fixed[i]) rest -= floor;
                else {
                    sum += scores[i];
                    free++;
                }
            }
            boolean changed = false;
            for (int i = 0; i < n; i++) {
                if (fixed[i]) continue;
                share[i] = sum > 0 ? rest * scores[i] / sum : rest / Math.max(1, free);
                if (share[i] < floor - 1e-9) {
                    fixed[i] = true;
                    changed = true;
                }
            }
            if (!changed) break;
        }
        long given = 0;
        int top = 0;
        for (int i = 0; i < n; i++) {
            out[i] = (long) Math.floor(fixed[i] ? floor : share[i]);
            given += out[i];
            if (scores[i] > scores[top]) top = i;
        }
        out[top] += pool - given;
        return out;
    }

    static void finish(MinecraftServer server, Horde ev, boolean won) {
        if (cur == ev) cur = null;
        ev.phase = won ? Phase.WON : Phase.FAILED;
        finishedForTest++;
        lastForTest = ev;
        for (UUID id : new ArrayList<>(ev.mobs)) {
            Entity e = ev.level.getEntity(id);
            if (e != null && e.isAlive()) {
                ev.level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, e.getX(), e.getY() + 1, e.getZ(), 6, 0.3, 0.5, 0.3, 0.01);
                e.discard();
            }
        }
        ev.mobs.clear();
        AmbushConfig c = AmbushConfig.get();
        List<Row> rows = ranking(ev);
        long pool = won ? pool(c, rows.size(), ev.chapter) : 0;
        double[] scores = new double[rows.size()];
        double sum = 0;
        for (int i = 0; i < rows.size(); i++) {
            scores[i] = rows.get(i).score();
            sum += scores[i];
        }
        long[] gold = won ? split(pool, scores, c.minShareOfAverage) : new long[rows.size()];
        JsonArray table = new JsonArray();
        Data data = Data.get(server);
        for (int i = 0; i < rows.size(); i++) {
            Row r = rows.get(i);
            int chests = won && i < c.chests.length ? c.chests[i] : 0;
            ServerPlayer p = server.getPlayerList().getPlayer(r.id());
            if (p == null) p = FAKES.get(r.id());
            if (gold[i] > 0) {
                if (p != null) {
                    Economy.addWallet(p, gold[i]);
                    com.rtshop.stats.IncomeStats.add(p, "ambush", gold[i]);
                    com.rtshop.rank.Ranks.earned(p, gold[i]);
                } else {
                    EconomyData ed = EconomyData.get(server);
                    ed.setBank(r.id(), ed.bank(r.id()) + gold[i]);
                }
            }
            if (chests > 0) {
                if (p != null) giveChests(p, ev.chapter, chests);
                else {
                    List<Integer> l = data.chests.computeIfAbsent(r.id(), x -> new ArrayList<>());
                    for (int j = 0; j < chests; j++) l.add(ev.chapter);
                    data.setDirty();
                }
            }
            JsonObject o = new JsonObject();
            o.addProperty("name", r.name());
            o.addProperty("id", r.id().toString());
            o.addProperty("pct", sum > 0 ? r.score() / sum : 0);
            o.addProperty("gold", gold[i]);
            o.addProperty("chests", chests);
            table.add(o);
        }
        JsonObject res = new JsonObject();
        res.addProperty("won", won);
        res.addProperty("kind", ev.kind == Kind.TOWN ? "town" : "field");
        res.addProperty("chapter", ev.chapter);
        res.addProperty("pool", pool);
        res.addProperty("secs", ev.firstWaveAt > 0 ? Math.max(0, (ev.lastTick - ev.firstWaveAt) / 20) : 0);
        res.addProperty("why", ev.endReason);
        res.add("rows", table);
        ev.results.add(res);
        Set<ServerPlayer> told = new HashSet<>(near(server, ev, 128));
        for (Row r : rows) {
            ServerPlayer p = server.getPlayerList().getPlayer(r.id());
            if (p != null) told.add(p);
        }
        for (ServerPlayer p : told) send(p, StoryPacket.AMBUSH_RESULT, res);
        off(server);
        // 모두에게 한 줄
        MutableComponent msg;
        if (won && !rows.isEmpty()) {
            msg = Component.translatable("rtshop.ambush.won", rows.get(0).name(), Math.round(100 * rows.get(0).score() / Math.max(1e-9, sum)), String.format("%,d", pool));
        } else {
            msg = Component.translatable(won ? "rtshop.ambush.won_none" : "time".equals(ev.endReason) ? "rtshop.ambush.failed_time"
                    : "stop".equals(ev.endReason) ? "rtshop.ambush.failed_stop" : "rtshop.ambush.failed_gone");
        }
        for (ServerPlayer p : online(server)) {
            MutableComponent line = Component.literal("[").append(Component.translatable("rtshop.ambush.tag")).append("] ")
                    .withStyle(ChatFormatting.DARK_RED).append(msg.copy().withStyle(won ? ChatFormatting.GOLD : ChatFormatting.GRAY));
            // 4.5.1: 결과 창 (시상대) 을 받은 사람에게는 채팅으로만 — 화면 위 알림이 창 제목을 가리지 않게
            if (told.contains(p)) p.sendSystemMessage(line);
            else Notice.send(p, line);
        }
        RtShop.LOGGER.info("[rtshop] 기습 습격 끝: {} {} · 판돈 {} · {}명", won ? "막음" : "실패", ev.endReason, pool, rows.size());
    }

    /** 사람이 모이지 않아 (마을에 아무도 없음 · 둘러싼 사람이 떠남) 열지 않고 접는다. 보상 · 벌 없음. */
    static void cancel(MinecraftServer server, Horde ev) {
        if (cur == ev) cur = null;
        ev.phase = Phase.FAILED;
        ev.endReason = "cancel";
        lastForTest = ev;
        off(server);
        for (ServerPlayer p : online(server)) {
            Notice.send(p, Component.literal("[").append(Component.translatable("rtshop.ambush.tag")).append("] ").withStyle(ChatFormatting.DARK_RED)
                    .append(Component.translatable(ev.kind == Kind.TOWN ? "rtshop.ambush.cancel_town" : "rtshop.ambush.cancel_field").withStyle(ChatFormatting.GRAY)));
        }
    }

    /** OP 명령 · 점검: 지금 습격을 그만둔다 (보상 없음). */
    public static boolean stop(MinecraftServer server) {
        Horde ev = cur;
        if (ev == null) return false;
        ev.endReason = "stop";
        finish(server, ev, false);
        return true;
    }

    static void giveChests(ServerPlayer p, int chapter, int n) {
        ItemStack st = AmbushChestItem.stack(chapter, n);
        if (!p.getInventory().add(st) && !st.isEmpty()) p.drop(st, false);
    }

    // ------------------------------------------------------------------ 알림 · 화면

    static void announce(MinecraftServer server, Horde ev) {
        AmbushConfig c = AmbushConfig.get();
        MutableComponent join = Component.literal("[").append(Component.translatable("rtshop.ambush.join")).append("]").withStyle(Style.EMPTY.withColor(ChatFormatting.GREEN)
                .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/rtshop ambush join"))
                .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Component.translatable(ev.kind == Kind.TOWN ? "rtshop.ambush.join_town_tip" : "rtshop.ambush.join_field_tip"))));
        for (ServerPlayer p : online(server)) {
            MutableComponent line = Component.literal("[").append(Component.translatable("rtshop.ambush.tag")).append("] ").withStyle(ChatFormatting.DARK_RED);
            if (ev.kind == Kind.TOWN) {
                line.append(Component.translatable("rtshop.ambush.town_start", c.townWarnSeconds).withStyle(ChatFormatting.GOLD));
            } else if (p.getUUID().equals(ev.target)) {
                line.append(Component.translatable("rtshop.ambush.field_you").withStyle(ChatFormatting.RED));
            } else {
                line.append(Component.translatable("rtshop.ambush.field_start", Component.translatable("rtshop.dir." + ev.placeDir), ev.targetName).withStyle(ChatFormatting.GOLD));
            }
            if (!p.getUUID().equals(ev.target)) line.append(" ").append(join);
            else line.append(" ").append(Component.literal("[").append(Component.translatable("rtshop.ambush.optout_link")).append("]")
                    .withStyle(Style.EMPTY.withColor(ChatFormatting.GRAY).withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/rtshop ambush optout on"))));
            Notice.send(p, line);
            p.playNotifySound(ev.kind == Kind.TOWN ? SoundEvents.BELL_BLOCK : SoundEvents.RAID_HORN.value(), SoundSource.HOSTILE, 0.6F, 1F);
        }
    }

    /** 화면 위의 줄 · 쪽지 (0.5초마다). 습격과 상관없이 멀리 있는 사람에게는 쪽지만 (처음 20초 · [합류] 를 누른 들판 기습). */
    static void hud(MinecraftServer server, Horde ev, long now) {
        AmbushConfig c = AmbushConfig.get();
        List<Row> rows = ranking(ev);
        double sum = 0;
        for (Row r : rows) sum += r.score();
        double total = total(ev), left = ev.phase == Phase.WARN ? 1 : total > 0 ? Math.max(0, Math.min(1, remaining(ev) / total)) : 1;
        long secs = ev.phase == Phase.WARN ? Math.max(0, (ev.warnUntil - now) / 20) : Math.max(0, c.timeLimitSeconds - (now - ev.firstWaveAt) / 20);
        for (ServerPlayer p : online(server)) {
            boolean here = p.level() == ev.level && p.distanceToSqr(ev.cx, p.getY(), ev.cz) < 96 * 96;
            boolean bar = here || ev.contrib.containsKey(p.getUUID());
            boolean card = now - ev.born < CARD_TICKS || ev.joined.contains(p.getUUID()) && !here;
            JsonObject o = new JsonObject();
            o.addProperty("on", bar || card);
            if (bar || card) {
                o.addProperty("bar", bar);
                o.addProperty("card", card);
                o.addProperty("kind", ev.kind == Kind.TOWN ? "town" : "field");
                o.addProperty("phase", ev.phase == Phase.WARN ? "warn" : "wave");
                o.addProperty("wave", ev.wave);
                o.addProperty("left", left);
                o.addProperty("secs", secs);
                o.addProperty("dim", ev.level.dimension().location().toString());
                o.addProperty("x", ev.cx);
                o.addProperty("z", ev.cz);
                o.addProperty("place", ev.placeDir);
                o.addProperty("target", ev.targetName);
                o.addProperty("you", p.getUUID().equals(ev.target));
                o.addProperty("joined", ev.joined.contains(p.getUUID()));
                int rank = 0;
                for (int i = 0; i < rows.size(); i++) if (rows.get(i).id().equals(p.getUUID())) rank = i + 1;
                o.addProperty("rank", rank);
                o.addProperty("me", rank > 0 && sum > 0 ? rows.get(rank - 1).score() / sum : 0);
                if (!rows.isEmpty()) {
                    o.addProperty("top", rows.get(0).name());
                    o.addProperty("topPct", sum > 0 ? rows.get(0).score() / sum : 0);
                }
                o.addProperty("people", rows.size());
            }
            send(p, StoryPacket.AMBUSH, o);
        }
    }

    static void off(MinecraftServer server) {
        JsonObject o = new JsonObject();
        o.addProperty("on", false);
        for (ServerPlayer p : online(server)) send(p, StoryPacket.AMBUSH, o);
    }

    /** 점검용: 마지막으로 보낸 것. */
    public static volatile String lastSentForTest = "";
    public static volatile int sentForTest;

    static void send(ServerPlayer p, int kind, JsonObject o) {
        String s = StoryText.json(p, o).toString();
        if (kind == StoryPacket.AMBUSH_RESULT || o.has("bar") && o.get("bar").getAsBoolean()) lastSentForTest = s;
        sentForTest++;
        if (p instanceof FakePlayer || p.connection == null) return;
        ShopNet.CHANNEL.send(PacketDistributor.PLAYER.with(() -> p), new StoryPacket(kind, s));
    }

    // ------------------------------------------------------------------ [합류] · 받지 않기

    /** [합류]: 마을 습격이면 마을로 바로, 들판 기습이면 방향 · 거리를 화면 위에 계속 띄움. */
    public static Component join(ServerPlayer p) {
        Horde ev = cur;
        if (ev == null) return Component.translatable("rtshop.ambush.none");
        if (ev.kind == Kind.TOWN) {
            if (nearTown(p, AmbushConfig.get().townRadius)) return Component.translatable("rtshop.ambush.already_town");
            if (!eligible(p, false)) return Component.translatable("rtshop.ambush.busy");
            if (!ev.teleported.add(p.getUUID())) return Component.translatable("rtshop.ambush.once");
            if (!TownSpawn.send(p)) return Component.translatable("rtshop.ambush.no_town");
            return Component.translatable("rtshop.ambush.joined_town");
        }
        ev.joined.add(p.getUUID());
        int d = (int) Math.round(Math.sqrt(p.distanceToSqr(ev.cx, p.getY(), ev.cz)));
        if (p.level() != ev.level) return Component.translatable("rtshop.ambush.joined_field_dim");
        return Component.translatable("rtshop.ambush.joined_field", d, Component.translatable("rtshop.dir." + dir(p.getX(), p.getZ(), ev.cx, ev.cz)));
    }

    // ------------------------------------------------------------------ 몹 · 사람의 일

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onHurt(LivingHurtEvent event) {
        try {
            onHurt$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("Ambush.onHurt", rtshop$t);
        }
    }

    private static void onHurt$safe(LivingHurtEvent event) {
        LivingEntity v = event.getEntity();
        if (v.level().isClientSide()) return;
        if (v.getTags().contains(TAG)) {
            double d = div(v);
            if (d > 1) event.setAmount((float) (event.getAmount() / d));   // 대장: 최대 체력 위의 몫은 받는 피해를 나눠서
            return;
        }
        Entity src = event.getSource().getEntity();
        if (src != null && src.getTags().contains(TAG)) {
            double m = src.getPersistentData().getDouble(DMG);
            if (m > 0 && m != 1) event.setAmount((float) (event.getAmount() * m));
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDamage(LivingDamageEvent event) {
        try {
            onDamage$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("Ambush.onDamage", rtshop$t);
        }
    }

    private static void onDamage$safe(LivingDamageEvent event) {
        Horde ev = cur;
        LivingEntity v = event.getEntity();
        if (ev == null || v.level().isClientSide() || event.isCanceled() || event.getAmount() <= 0) return;
        MinecraftServer server = v.getServer();
        if (server == null) return;
        if (v.getTags().contains(TAG)) {
            if (v.getPersistentData().getLong(ID) != ev.id) return;
            ServerPlayer p = com.rtshop.pvp.Pvp.attackerOf(event.getSource(), server);
            if (p == null) return;
            float dealt = Math.min(event.getAmount(), Math.max(0, v.getHealth()));
            contrib(ev, p).damage += dealt * div(v);
        } else if (v instanceof ServerPlayer p) {
            Entity src = event.getSource().getEntity();
            if (src != null && src.getTags().contains(TAG) && src.getPersistentData().getLong(ID) == ev.id) {
                contrib(ev, p).guard += event.getAmount() * AmbushConfig.get().tankWeight;   // 몸으로 받아 낸 몫
            }
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onShield(ShieldBlockEvent event) {
        try {
            onShield$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("Ambush.onShield", rtshop$t);
        }
    }

    private static void onShield$safe(ShieldBlockEvent event) {
        Horde ev = cur;
        if (ev == null || event.isCanceled() || !(event.getEntity() instanceof ServerPlayer p)) return;
        Entity src = event.getDamageSource().getEntity();
        if (src != null && src.getTags().contains(TAG) && src.getPersistentData().getLong(ID) == ev.id) contrib(ev, p).guard += event.getBlockedDamage();
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDeath(LivingDeathEvent event) {
        try {
            onDeath$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("Ambush.onDeath", rtshop$t);
        }
    }

    private static void onDeath$safe(LivingDeathEvent event) {
        LivingEntity v = event.getEntity();
        Horde ev = cur;
        if (ev == null || v.level().isClientSide() || event.isCanceled() || !v.getTags().contains(TAG) || v.getPersistentData().getLong(ID) != ev.id) return;
        ev.mobs.remove(v.getUUID());
        MinecraftServer server = v.getServer();
        ServerPlayer p = server == null ? null : com.rtshop.pvp.Pvp.attackerOf(event.getSource(), server);
        boolean captain = v.getTags().contains(CAPTAIN);
        if (p != null) {
            Contrib k = contrib(ev, p);
            if (captain) k.captain = true;
            else k.kills++;
        }
        if (captain) ev.captainDown = true;   // 다음 틱에 끝 (몹을 치우는 일을 죽는 도중에 하지 않게)
    }

    @SubscribeEvent
    public static void onLeave(EntityLeaveLevelEvent event) {
        try {
            onLeave$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("Ambush.onLeave", rtshop$t);
        }
    }

    private static void onLeave$safe(EntityLeaveLevelEvent event) {
        Horde ev = cur;
        Entity e = event.getEntity();
        if (ev == null || event.getLevel().isClientSide() || !e.getTags().contains(TAG)) return;
        Entity.RemovalReason why = e.getRemovalReason();
        if (why != null && why.shouldDestroy()) {
            ev.mobs.remove(e.getUUID());
            if (e.getTags().contains(CAPTAIN) && e.getUUID().equals(ev.captain) && why == Entity.RemovalReason.KILLED) ev.captainDown = true;
        }
    }

    /** 끝난 습격의 몹이 저장돼 있다가 다시 들어오면 (서버를 다시 켬 · 청크를 다시 불러옴) 넣지 않는다. */
    @SubscribeEvent
    public static void onJoin(EntityJoinLevelEvent event) {
        try {
            onJoin$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("Ambush.onJoin", rtshop$t);
        }
    }

    private static void onJoin$safe(EntityJoinLevelEvent event) {
        Entity e = event.getEntity();
        if (event.getLevel().isClientSide() || !event.loadedFromDisk() || !e.getTags().contains(TAG)) return;
        Horde ev = cur;
        if (ev == null || e.getPersistentData().getLong(ID) != ev.id) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        try {
            onLogin$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("Ambush.onLogin", rtshop$t);
        }
    }

    private static void onLogin$safe(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p)) return;
        Data d = Data.get(p.server);
        List<Integer> l = d.chests.remove(p.getUUID());
        if (l == null || l.isEmpty()) return;
        d.setDirty();
        Map<Integer, Integer> by = new LinkedHashMap<>();
        for (int ch : l) by.merge(ch, 1, Integer::sum);
        for (Map.Entry<Integer, Integer> e : by.entrySet()) giveChests(p, e.getKey(), e.getValue());
        Notice.send(p, Component.translatable("rtshop.ambush.chests_later", l.size()).withStyle(ChatFormatting.GOLD));
    }

    // ------------------------------------------------------------------ 살림 (Iron's Spells 의 회복 주문)

    private static boolean healHooked;

    @SuppressWarnings({"unchecked", "rawtypes"})
    public static synchronized void hookHeal() {
        if (healHooked) return;
        try {
            Class cls = Class.forName("io.redspace.ironsspellbooks.api.events.SpellHealEvent");
            Method target = cls.getMethod("getTargetEntity"), amount = cls.getMethod("getHealAmount"), caster = cls.getMethod("getEntity");
            MinecraftForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, cls, (java.util.function.Consumer) e -> {
                try {
                    if (((net.minecraftforge.eventbus.api.Event) e).isCanceled()) return;
                    if (caster.invoke(e) instanceof ServerPlayer p && target.invoke(e) instanceof ServerPlayer t && p != t) {
                        healed(p, t, ((Number) amount.invoke(e)).doubleValue());
                    }
                } catch (Throwable ignored) {
                }
            });
            healHooked = true;
            healHookedForTest = 1;
        } catch (Throwable t) {
            // Iron's Spells 없음 — 회복은 세지 않는다
        }
    }

    /** 남을 회복한 양 (습격 자리 가까이에서만). */
    public static void healed(ServerPlayer healer, ServerPlayer target, double amount) {
        Horde ev = cur;
        if (ev == null || amount <= 0 || ev.phase != Phase.WAVE || healer.level() != ev.level || target.distanceToSqr(ev.cx, target.getY(), ev.cz) > 96 * 96) return;
        contrib(ev, healer).heal += Math.min(amount, Math.max(0, target.getMaxHealth() - target.getHealth()) + amount);
    }

    @SubscribeEvent
    public static void onStarting(net.minecraftforge.event.server.ServerStartingEvent event) {
        try {
            onStarting$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("Ambush.onStarting", rtshop$t);
        }
    }

    private static void onStarting$safe(net.minecraftforge.event.server.ServerStartingEvent event) {
        hookHeal();
        cur = null;
    }

    // ------------------------------------------------------------------ 명령

    @SubscribeEvent
    public static void onCommands(RegisterCommandsEvent event) {
        try {
            onCommands$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("Ambush.onCommands", rtshop$t);
        }
    }

    private static void onCommands$safe(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("rtshop").then(Commands.literal("ambush")
                .then(Commands.literal("join").executes(ctx -> {
                    ServerPlayer p = ctx.getSource().getPlayerOrException();
                    Notice.send(p, join(p).copy().withStyle(ChatFormatting.YELLOW));
                    return 1;
                }))
                .then(Commands.literal("optout").executes(ctx -> {
                    ServerPlayer p = ctx.getSource().getPlayerOrException();
                    setOptOut(p, !optedOut(p));
                    Notice.send(p, Component.translatable(optedOut(p) ? "rtshop.ambush.optout_on" : "rtshop.ambush.optout_off").withStyle(ChatFormatting.YELLOW));
                    return 1;
                }).then(Commands.argument("on", StringArgumentType.word()).executes(ctx -> {
                    ServerPlayer p = ctx.getSource().getPlayerOrException();
                    setOptOut(p, !"off".equals(StringArgumentType.getString(ctx, "on")));
                    Notice.send(p, Component.translatable(optedOut(p) ? "rtshop.ambush.optout_on" : "rtshop.ambush.optout_off").withStyle(ChatFormatting.YELLOW));
                    return 1;
                })))
                .then(Commands.literal("status").requires(s -> s.hasPermission(2)).executes(ctx -> {
                    MinecraftServer server = ctx.getSource().getServer();
                    Horde ev = cur;
                    long left = Data.get(server).left;
                    ctx.getSource().sendSuccess(() -> Component.literal(ev == null
                            ? "기습 습격: 없음 · 다음까지 약 " + Math.max(0, left / 1200) + "분 (사람이 있는 시간)"
                            : "기습 습격: " + ev.kind + " " + ev.phase + " " + ev.wave + "파 · 몹 " + ev.mobs.size() + " · 기여 " + ev.contrib.size() + "명 · " + ev.chapter + "장"), false);
                    return 1;
                }))
                .then(Commands.literal("stop").requires(s -> s.hasPermission(2)).executes(ctx -> stop(ctx.getSource().getServer()) ? 1 : 0))
                .then(Commands.literal("start").requires(s -> s.hasPermission(2))
                        .executes(ctx -> started(ctx.getSource(), start(ctx.getSource().getServer(), RNG.nextDouble() < AmbushConfig.get().townChance ? Kind.TOWN : Kind.FIELD, null)))
                        .then(Commands.literal("town").executes(ctx -> started(ctx.getSource(), start(ctx.getSource().getServer(), Kind.TOWN, ctx.getSource().getPlayer()))))
                        .then(Commands.literal("field").executes(ctx -> started(ctx.getSource(), start(ctx.getSource().getServer(), Kind.FIELD, ctx.getSource().getPlayerOrException())))
                                .then(Commands.argument("player", EntityArgument.player()).executes(ctx ->
                                        started(ctx.getSource(), start(ctx.getSource().getServer(), Kind.FIELD, EntityArgument.getPlayer(ctx, "player")))))))));
    }

    private static int started(net.minecraft.commands.CommandSourceStack src, Horde ev) {
        src.sendSuccess(() -> Component.literal(ev == null ? "기습 습격을 열지 못했습니다 (이미 있거나 자리가 없음)" : "기습 습격을 열었습니다: " + ev.kind), true);
        return ev == null ? 0 : 1;
    }
}
