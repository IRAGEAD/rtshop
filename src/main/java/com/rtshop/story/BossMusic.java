package com.rtshop.story;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.rtshop.RtShop;
import com.rtshop.net.ShopNet;
import com.rtshop.net.StoryPacket;
import com.rtshop.party.BossCredit;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.loading.FMLPaths;
import net.minecraftforge.network.PacketDistributor;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 보스·레이드 음악 (config/rtshop/boss_music.json).
 * <ul>
 * <li>보스(party.json 의 보스 목록)와 싸우는 동안 그 보스의 곡이 이어서 흐르고, 싸움이 끝나면(보스가 죽거나 멀어지면) 잦아든다.</li>
 * <li>레이드 구역에서 보스가 깨어나 있는 동안에는 레이드 곡이 흐른다.</li>
 * <li>곡은 이름(track)으로 가리킨다: 소리 rtshop:music.&lt;이름&gt; (assets/rtshop/sounds/music/&lt;이름&gt;.ogg). 그 소리가 없으면 아무것도 틀지 않는다.
 *     음악 파일은 tools/add_music.py 로 넣는다 (mp3·wav·ogg → ogg).</li>
 * <li>tracks: 보스 ID → 곡 이름. "*" 는 따로 정하지 않은 모든 보스의 곡. 값이 "" 이면 그 보스는 음악 없음.</li>
 * </ul>
 * 서버는 어느 곡을 틀지만 알려 주고(StoryPacket.MUSIC), 소리는 클라이언트(BossMusicClient)가 낸다.
 * 3.88 (N-20, 사용자 11-29 15:42): phases — 싸움의 단계마다 다른 곡 (보스의 체력으로 나눔, 한 번 넘어간 단계는 되돌아가지 않음).
 * 1장의 엔더 드래곤: 1단계 The Dragon's Sorrow · 2단계 The Ancient Unleashed · 3단계 A Star Without a Name (곡 dragon_1 · 2 · 3).
 * 용은 멀리 날아다니므로 엔드에서 용이 dragonRange 안에 살아 있는 동안은 때리지 않아도 흐른다.
 * Ender Dragon Plus 의 강화된 용이면 그 모드의 단계(체력이 stageTwoHealth · stageThreeHealth 아래로 떨어질 때 연출과 함께 넘어감)를 그대로 따른다.
 */
@Mod.EventBusSubscriber(modid = RtShop.MODID)
public final class BossMusic {
    private BossMusic() {
    }

    public static final class Config {
        public boolean enabled = true;
        /** 이 거리 안의 보스와 싸우고 있으면 음악이 흐른다. */
        public int range = 48;
        /** 음악이 잦아드는 데 걸리는 시간 (초). */
        public double fadeSeconds = 2.5;
        /** 다른 모드가 트는 보스 음악을 우리 곡이 흐르는 동안 막는다. */
        public boolean muteOtherBossMusic = true;
        public String raid = "raid";
        public final Map<String, String> tracks = new LinkedHashMap<>();
        /** 3.88 (N-20): 보스 ID → 단계마다의 곡 (1단계, 2단계, 3단계 …). 있으면 tracks 대신 쓴다. */
        public final Map<String, List<String>> phases = new LinkedHashMap<>();
        /** 단계가 바뀌는 체력 비율 (높은 것부터): 3분의 2 이하 = 2단계, 3분의 1 이하 = 3단계. */
        public final List<Double> phaseHealth = new java.util.ArrayList<>(List.of(2.0 / 3.0, 1.0 / 3.0));
        /** 엔더 드래곤: 엔드에서 이 거리(칸) 안에 살아 있는 동안 곡이 흐른다 (때리지 않아도, 멀리 날아가도). */
        public int dragonRange = 160;

        public JsonObject toJson() {
            JsonObject o = new JsonObject();
            o.addProperty("_설명", "보스·레이드 음악. tracks: 보스 ID → 곡 이름 ('*' = 따로 정하지 않은 모든 보스, '' = 음악 없음). raid: 레이드 구역에서 보스가 깨어 있는 동안의 곡. "
                    + "곡 이름 x 는 소리 rtshop:music.x (모드 파일 안의 assets/rtshop/sounds/music/x.ogg) 를 가리킨다. 그 소리가 없으면 틀지 않는다. "
                    + "range: 이 거리 안의 보스와 싸우는 동안 흐른다. fadeSeconds: 잦아드는 시간. muteOtherBossMusic: 우리 곡이 흐르는 동안 다른 모드의 보스 음악을 막는다. 고친 뒤 /rtshop reload. "
                    + "미리 듣기: /rtshop music play <곡 이름>, 멈추기: /rtshop music stop. 3.88: 1장의 엔더 드래곤은 phases 의 세 곡 (dragon_1 · dragon_2 · dragon_3).");
            o.addProperty("enabled", enabled);
            o.addProperty("range", range);
            o.addProperty("fadeSeconds", fadeSeconds);
            o.addProperty("muteOtherBossMusic", muteOtherBossMusic);
            o.addProperty("raid", raid);
            JsonObject t = new JsonObject();
            tracks.forEach(t::addProperty);
            o.add("tracks", t);
            o.addProperty("_phases", "phases: 보스 ID → 단계마다의 곡 [1단계, 2단계, 3단계 …] (있으면 tracks 대신). 단계는 체력으로 나눈다: phaseHealth 의 비율 이하로 떨어질 때마다 다음 단계 "
                    + "(한 번 넘어간 단계는 체력이 다시 차도 그대로). dragonRange: 엔드에서 용이 이 거리 안에 살아 있으면 때리지 않아도 곡이 흐른다.");
            JsonObject ph = new JsonObject();
            phases.forEach((k, v) -> {
                com.google.gson.JsonArray a = new com.google.gson.JsonArray();
                v.forEach(a::add);
                ph.add(k, a);
            });
            o.add("phases", ph);
            com.google.gson.JsonArray hp = new com.google.gson.JsonArray();
            phaseHealth.forEach(hp::add);
            o.add("phaseHealth", hp);
            o.addProperty("dragonRange", dragonRange);
            return o;
        }

        /** 이 보스의 이 단계(0 부터)의 곡. 단계 곡이 없으면 tracks 의 곡. */
        public String trackOf(String bossId, int phase) {
            List<String> l = phases.get(bossId);
            if (l != null && !l.isEmpty()) {
                String t = l.get(Math.max(0, Math.min(phase, l.size() - 1)));
                return t == null ? "" : t.trim();
            }
            return trackOf(bossId);
        }

        /** 이 보스의 곡 이름 (없으면 ""). */
        public String trackOf(String bossId) {
            String t = tracks.get(bossId);
            if (t == null) t = tracks.getOrDefault("*", "");
            return t == null ? "" : t.trim();
        }
    }

    private static Config config;

    public static Path path() {
        return FMLPaths.CONFIGDIR.get().resolve("rtshop").resolve("boss_music.json");
    }

    public static Config fresh() {
        Config c = new Config();
        c.tracks.put("*", "boss");
        // 3.88 (N-20): 1장의 엔더 드래곤 — 사용자가 준 세 곡 (1단계 The Dragon's Sorrow · 2단계 The Ancient Unleashed · 3단계 A Star Without a Name)
        c.phases.put("minecraft:ender_dragon", List.of("dragon_1", "dragon_2", "dragon_3"));
        // 보스마다 다른 곡을 쓰려면 여기에 줄을 더한다 (곡 파일이 없으면 '*' 의 곡으로 넘어가지 않고 조용하다)
        return c;
    }

    public static synchronized Config get() {
        if (config == null) config = load();
        return config;
    }

    public static synchronized void reload() {
        config = load();
        SENT.clear();
    }

    public static synchronized void setForTest(Config c) {
        config = c;
        SENT.clear();
    }

    private static Config load() {
        Path p = path();
        Config c = fresh();
        try {
            if (Files.exists(p)) {
                JsonObject o = JsonParser.parseString(Files.readString(p, StandardCharsets.UTF_8)).getAsJsonObject();
                if (o.has("enabled")) c.enabled = o.get("enabled").getAsBoolean();
                if (o.has("range")) c.range = Math.max(8, Math.min(128, o.get("range").getAsInt()));
                if (o.has("fadeSeconds")) c.fadeSeconds = Math.max(0, Math.min(20, o.get("fadeSeconds").getAsDouble()));
                if (o.has("muteOtherBossMusic")) c.muteOtherBossMusic = o.get("muteOtherBossMusic").getAsBoolean();
                if (o.has("raid")) c.raid = o.get("raid").getAsString();
                if (o.has("tracks")) {
                    c.tracks.clear();
                    o.getAsJsonObject("tracks").entrySet().forEach(e -> c.tracks.put(e.getKey(), e.getValue().getAsString()));
                }
                readPhases(c, o);
                if (!o.has("phases")) {
                    // 3.88: 예전 파일에는 단계 곡이 없다 — 기본 단계 곡(용)을 넣어 다시 쓴다 (적어 둔 다른 값은 그대로)
                    Files.writeString(p, new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create().toJson(c.toJson()), StandardCharsets.UTF_8);
                }
            } else {
                Files.createDirectories(p.getParent());
                Files.writeString(p, new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create().toJson(c.toJson()), StandardCharsets.UTF_8);
            }
        } catch (Exception e) {
            RtShop.LOGGER.error("[rtshop] boss_music.json 을 읽지 못했습니다: {}", e.getMessage());
        }
        return c;
    }

    /** 파일의 phases · phaseHealth · dragonRange 를 읽는다 (없는 것은 기본값 그대로). */
    static void readPhases(Config c, JsonObject o) {
        if (o.has("phases") && o.get("phases").isJsonObject()) {
            c.phases.clear();
            for (Map.Entry<String, com.google.gson.JsonElement> e : o.getAsJsonObject("phases").entrySet()) {
                if (!e.getValue().isJsonArray()) continue;
                List<String> l = new java.util.ArrayList<>();
                e.getValue().getAsJsonArray().forEach(x -> l.add(x.getAsString()));
                c.phases.put(e.getKey(), l);
            }
        }
        if (o.has("phaseHealth") && o.get("phaseHealth").isJsonArray()) {
            c.phaseHealth.clear();
            o.getAsJsonArray("phaseHealth").forEach(x -> c.phaseHealth.add(Math.max(0.0, Math.min(1.0, x.getAsDouble()))));
            c.phaseHealth.sort(java.util.Comparator.reverseOrder());
        }
        if (o.has("dragonRange")) c.dragonRange = Math.max(32, Math.min(256, o.get("dragonRange").getAsInt()));
    }

    /** 점검용: 파일 내용(JSON)으로 만든 설정. */
    public static Config fromJsonForTest(JsonObject o) {
        Config c = fresh();
        if (o.has("tracks")) {
            c.tracks.clear();
            o.getAsJsonObject("tracks").entrySet().forEach(e -> c.tracks.put(e.getKey(), e.getValue().getAsString()));
        }
        readPhases(c, o);
        return c;
    }

    // ------------------------------------------------------------------ 3.88: 싸움의 단계

    /** 보스 → 지금까지 닿은 단계 (되돌아가지 않게: 엔드 수정이 용의 체력을 다시 채워도). */
    private static final Map<UUID, Integer> REACHED = new HashMap<>();

    /** 보스의 지금 단계 (0 = 1단계): 체력 비율이 phaseHealth 의 값 이하로 떨어질 때마다 하나씩, 한 번 넘어간 단계는 그대로. */
    public static int phaseOf(LivingEntity boss, List<Double> at) {
        float max = boss.getMaxHealth();
        double frac = max <= 0 ? 1.0 : boss.getHealth() / max;
        int ph = 0;
        for (double t : at) if (frac <= t + 1.0e-6) ph++;
        return reach(boss, ph);
    }

    /** 이 보스의 지금 곡 (단계 곡이 있으면 단계로). Ender Dragon Plus 의 강화된 용은 그 모드가 정한 단계(1 · 2 · 3단계)를 그대로 따른다. */
    static String trackFor(Config c, LivingEntity boss) {
        String id = BossCredit.id(boss);
        if (!c.phases.containsKey(id)) return c.trackOf(id);
        int edp = edpStage(boss);
        return c.trackOf(id, edp >= 0 ? reach(boss, edp) : phaseOf(boss, c.phaseHealth));
    }

    /** 닿은 단계를 기억하고(되돌아가지 않게) 돌려준다. */
    static int reach(LivingEntity boss, int ph) {
        Integer was = REACHED.get(boss.getUUID());
        if (was != null && was > ph) ph = was;
        if (REACHED.size() > 256) REACHED.clear();
        REACHED.put(boss.getUUID(), ph);
        return ph;
    }

    // Ender Dragon Plus (모드팩): 용에 붙인 DragonBrain 의 stageTwoReached · stageThreeReached (ci-inspect req388b.txt)
    private static java.lang.reflect.Method EDP_BRAIN;
    private static java.lang.reflect.Field EDP_TWO, EDP_THREE, EDP_ENHANCED;
    private static boolean edpLooked, edpBroken;

    /**
     * Ender Dragon Plus 가 정한 용의 단계 (0 = 1단계, 1 = 2단계, 2 = 3단계(광폭)). 그 모드가 없거나 강화된 용이 아니면 -1 (체력으로 나눈다), 읽지 못하면 -2.
     * 그 모드는 체력이 stageTwoHealth · stageThreeHealth 아래로 떨어질 때 단계를 넘기고 연출을 보여 준다 — 음악도 그때 바뀐다.
     */
    public static int edpStage(LivingEntity boss) {
        if (edpBroken || !(boss instanceof net.minecraft.world.entity.boss.enderdragon.EnderDragon)) return edpBroken ? -2 : -1;
        try {
            if (!edpLooked) {
                edpLooked = true;
                if (!net.minecraftforge.fml.ModList.get().isLoaded("enderdragonplus")) return -1;
                EDP_BRAIN = boss.getClass().getMethod("edp$getBrain");
            }
            if (EDP_BRAIN == null) return -1;
            Object brain = EDP_BRAIN.invoke(boss);
            if (brain == null) return -1;
            if (EDP_TWO == null) {
                Class<?> bc = brain.getClass();
                EDP_TWO = bc.getDeclaredField("stageTwoReached");
                EDP_THREE = bc.getDeclaredField("stageThreeReached");
                EDP_ENHANCED = bc.getDeclaredField("enhanced");
                EDP_TWO.setAccessible(true);
                EDP_THREE.setAccessible(true);
                EDP_ENHANCED.setAccessible(true);
            }
            if (!EDP_ENHANCED.getBoolean(brain)) return -1;
            return EDP_THREE.getBoolean(brain) ? 2 : EDP_TWO.getBoolean(brain) ? 1 : 0;
        } catch (Throwable t) {
            edpBroken = true;
            RtShop.LOGGER.warn("[rtshop] Ender Dragon Plus 의 용 단계를 읽지 못해 체력으로 나눕니다: {}", t.toString());
            return -2;
        }
    }

    public static void forgetForTest(LivingEntity boss) {
        REACHED.remove(boss.getUUID());
    }

    // ------------------------------------------------------------------ 어느 곡을 틀까

    /** 플레이어 -> 마지막으로 보낸 "곡|보스 엔티티 번호". */
    private static final Map<UUID, String> SENT = new HashMap<>();
    /** 미리 듣기 중인 사람 (다음 명령까지 자동으로 바꾸지 않는다). */
    private static final Map<UUID, String> PREVIEW = new HashMap<>();

    /** 이 보스가 이 사람과 싸우고 있는가: 보스가 이 사람을 노리거나, 이 사람이 보스에게 피해를 입혔다. */
    static boolean fighting(LivingEntity boss, ServerPlayer p) {
        if (boss instanceof Mob m && m.getTarget() == p) return true;
        return BossCredit.dealt(boss, p) > 0;
    }

    /** 지금 이 사람에게 흘러야 하는 곡: {곡 이름, 보스 엔티티 번호(-1 = 없음)}. 없으면 {"", -1}. */
    public static Object[] wanted(ServerPlayer p) {
        Config c = get();
        if (!c.enabled || !p.isAlive()) return new Object[]{"", -1};
        if (com.rtshop.raid.Raid.state() == com.rtshop.raid.Raid.ACTIVE && com.rtshop.raid.Raid.inArena(p) && !c.raid.isBlank()) {
            return new Object[]{c.raid.trim(), -1};
        }
        // 3.88 (N-20): 엔드의 용 — 멀리 날아다니므로 dragonRange 안에 살아 있는 동안 계속 (화면 쪽에서 거리로 끊지 않게 엔티티 번호는 보내지 않는다)
        if (p.level() instanceof net.minecraft.server.level.ServerLevel sl && sl.dimension() == net.minecraft.world.level.Level.END) {
            for (net.minecraft.world.entity.boss.enderdragon.EnderDragon d : sl.getDragons()) {
                if (!d.isAlive() || d.distanceToSqr(p) > (double) c.dragonRange * c.dragonRange) continue;
                String t = trackFor(c, d);
                if (!t.isEmpty()) return new Object[]{t, -1};
            }
        }
        return pick(p, p.level().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(c.range)));
    }

    /** 가까이 있는 것들 가운데 지금 싸우고 있는 보스의 곡을 고른다 (곡이 없는 보스는 건너뛴다). */
    public static Object[] pick(ServerPlayer p, List<? extends LivingEntity> around) {
        Config c = get();
        List<LivingEntity> near = new java.util.ArrayList<>();
        for (LivingEntity e : around) if (e.isAlive() && BossCredit.isBoss(e) && fighting(e, p)) near.add(e);
        LivingEntity best = null;
        double bd = Double.MAX_VALUE;
        for (LivingEntity e : near) {
            if (c.trackOf(BossCredit.id(e)).isEmpty() && !c.phases.containsKey(BossCredit.id(e))) continue;
            double d = e.distanceToSqr(p);
            if (d < bd) {
                bd = d;
                best = e;
            }
        }
        return best == null ? new Object[]{"", -1} : new Object[]{trackFor(c, best), best.getId()};
    }

    private static void send(ServerPlayer p, String track, int entity) {
        if (p instanceof FakePlayer || p.connection == null) return;
        Config c = get();
        JsonObject o = new JsonObject();
        o.addProperty("track", track);
        o.addProperty("entity", entity);
        o.addProperty("fade", c.fadeSeconds);
        o.addProperty("range", c.range);
        o.addProperty("muteOthers", c.muteOtherBossMusic);
        ShopNet.CHANNEL.send(PacketDistributor.PLAYER.with(() -> p), new StoryPacket(StoryPacket.MUSIC, o.toString()));
    }

    /** 1초마다: 흘러야 하는 곡이 바뀌었으면 알린다. 바뀐 것이 있으면 true (점검용). */
    public static boolean update(ServerPlayer p) {
        if (PREVIEW.containsKey(p.getUUID())) return false;
        Object[] w = wanted(p);
        String key = w[0] + "|" + w[1];
        String old = SENT.get(p.getUUID());
        if (key.equals(old) || (old == null && ((String) w[0]).isEmpty())) return false;
        SENT.put(p.getUUID(), key);
        send(p, (String) w[0], (int) w[1]);
        return true;
    }

    public static String sentForTest(ServerPlayer p) {
        return SENT.get(p.getUUID());
    }

    @SubscribeEvent
    public static void onTick(TickEvent.PlayerTickEvent event) {
        try {
            onTick$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("BossMusic.onTick", rtshop$t);
        }
    }

    private static void onTick$safe(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || event.side.isClient()) return;
        if (event.player instanceof ServerPlayer sp && sp.tickCount % 20 == 7) update(sp);
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        try {
            onLogout$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("BossMusic.onLogout", rtshop$t);
        }
    }

    private static void onLogout$safe(PlayerEvent.PlayerLoggedOutEvent event) {
        SENT.remove(event.getEntity().getUUID());
        PREVIEW.remove(event.getEntity().getUUID());
    }

    @SubscribeEvent
    public static void onCommands(RegisterCommandsEvent event) {
        try {
            onCommands$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("BossMusic.onCommands", rtshop$t);
        }
    }

    private static void onCommands$safe(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("rtshop").then(Commands.literal("music").requires(s -> s.hasPermission(2))
                .then(Commands.literal("play").then(Commands.argument("track", StringArgumentType.word()).executes(ctx -> {
                    ServerPlayer p = ctx.getSource().getPlayerOrException();
                    String t = StringArgumentType.getString(ctx, "track");
                    PREVIEW.put(p.getUUID(), t);
                    send(p, t, -1);
                    ctx.getSource().sendSuccess(() -> Component.literal(com.rtshop.story.StoryText.pick(p,
                            "미리 듣기: rtshop:music." + t + " (그 소리 파일이 없으면 아무 소리도 나지 않습니다). 멈추기: /rtshop music stop",
                            "Preview: rtshop:music." + t + " (nothing plays if that sound file is missing). Stop: /rtshop music stop")), false);
                    return 1;
                })))
                .then(Commands.literal("stop").executes(ctx -> {
                    ServerPlayer p = ctx.getSource().getPlayerOrException();
                    PREVIEW.remove(p.getUUID());
                    SENT.remove(p.getUUID());
                    send(p, "", -1);
                    return 1;
                }))
                .then(Commands.literal("reload").executes(ctx -> {
                    reload();
                    ctx.getSource().sendSuccess(() -> Component.literal(com.rtshop.story.StoryText.pick(ctx.getSource(), "boss_music.json 을 다시 읽었습니다: ", "Reloaded boss_music.json: ") + get().tracks), false);
                    return 1;
                }))));
    }
}
