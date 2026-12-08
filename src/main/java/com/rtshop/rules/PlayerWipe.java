package com.rtshop.rules;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.rtshop.RtShop;
import io.netty.buffer.Unpooled;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundCustomPayloadPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerAboutToStartEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.loading.FMLPaths;

import java.io.IOException;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Stream;

/**
 * 3.89 (사용자 11-29 15:52 · 16:04, N-22 · N-25): 같은 월드(지형 · 건물 · NPC · 구획 설정)는 그대로 두고 플레이어 데이터만 지우는 OP 명령.
 * <ul>
 *   <li>/rtshop wipeplayers — 무엇을 지우고 무엇을 남기는지 보여 주고 확인 번호를 준다 (아직 아무것도 지우지 않는다).</li>
 *   <li>/rtshop wipeplayers confirm &lt;번호&gt; — 다음에 서버를 켤 때 지우도록 표시한다 (2분 안에).</li>
 *   <li>/rtshop wipeplayers cancel — 그 표시를 지운다 · /rtshop wipeplayers status — 표시와 지난 초기화.</li>
 * </ul>
 * 서버가 켜질 때 (월드를 읽기 전, ServerAboutToStart) 표시가 있으면 지울 파일을 &lt;월드&gt;/rtshop_wipe_backup/&lt;시각&gt;/ 으로 <b>옮기고</b>
 * (지우지 않으므로 되돌릴 수 있다), 서버가 다 켜지면 토지를 정리한다 (구획은 판매 상태로, 문서로 만든 땅은 없앰).
 * Diorama 지도: 멀티 서버는 새 월드 이름(Xaero 와 같은 레벨 ID)을 보내 새 지도로 시작하게 하고, 싱글 · LAN 주인은 그 저장의 지도 번호 파일을 옮긴다.
 * 플레이어 상점 진열대는 처음 읽힐 때 주인 · 물건을 비운다 (generation 비교).
 */
@Mod.EventBusSubscriber(modid = RtShop.MODID)
public final class PlayerWipe {
    private PlayerWipe() {
    }

    /** 표시 파일 (월드 폴더). */
    public static final String MARKER = "rtshop_wipe_pending.json";
    /** 지울 때마다 하나씩 오르는 차례 · Diorama 에 보내는 지도 번호 (월드 폴더). */
    public static final String WORLD_FILE = "rtshop_world.json";
    public static final String BACKUP = "rtshop_wipe_backup";
    public static final String REPORT = "rtshop_wipe_report.txt";

    /** 사람마다의 기록만 든 RT Shop 의 월드 데이터 (통째로 옮긴다). 구획 · NPC 자리 · 작물 표시는 월드의 것이라 남긴다. */
    public static final List<String> RT_FILES = List.of(
            "rtshop_attendance", "rtshop_economy", "rtshop_gacha", "rtshop_jobs", "rtshop_party", "rtshop_petitions", "rtshop_quests",
            "rtshop_raid", "rtshop_ranks", "rtshop_restaurant", "rtshop_income", "rtshop_stocks", "rtshop_codex", "rtshop_abyss_weekly",
            "rtshop_shop_unlocks", "rtshop_staged", "rtshop_pshop_staff", "rtshop_growth");
    /** 바닐라 · 모드가 플레이어에 붙여 둔 모든 것 (가방 · 엔더 상자 · 위치 · 경험치 · 효과 · Curios · 마법 · 기술 …) 과 발전과제 · 통계. */
    public static final List<String> PLAYER_DIRS = List.of("playerdata", "advancements", "stats");
    /** Diorama: 싱글 · LAN 주인의 지도 번호 (옮기면 새 지도), 서버에 공유한 그림. 운영자 웨이포인트(diorama-web-markers.json)는 남긴다. */
    public static final List<String> DIORAMA_FILES = List.of("diorama-world-id.txt", "diorama-drawings.json");
    public static final List<String> DEFAULT_EXTRA = List.of("ftbquests", "ftbteams", "data/spiral_abyss_players.dat", "data/puffish_skills.dat",
            "data/roulettecasino/derby_credits.dat", "data/tournaments.dat");

    // ------------------------------------------------------------------ 설정 (config/rtshop/player_wipe.json)

    public static final class Config {
        /**
         * 더 옮길 것 (월드 폴더 기준, 파일 또는 폴더): 모드팩의 다른 모드가 월드 폴더에 사람마다 남기는 기록 (3.89 CI 의 모드팩 세계 폴더 목록에서 고름) —
         * FTB Quests 진행 · FTB Teams 팀, Spiral Abyss 의 사람별 기록, Pufferfish's Skills 의 기술, 카지노(MineVegas)의 더비 크레딧 · 대회.
         */
        public final List<String> extraPaths = new ArrayList<>(DEFAULT_EXTRA);
        /** Diorama 에 새 지도 이름을 보낼까. */
        public boolean dioramaNewMap = true;
    }

    private static Config config;

    public static synchronized Config config() {
        if (config == null) config = loadConfig();
        return config;
    }

    private static Config loadConfig() {
        Config c = new Config();
        Path p = FMLPaths.CONFIGDIR.get().resolve("rtshop").resolve("player_wipe.json");
        try {
            if (Files.exists(p)) {
                JsonObject o = JsonParser.parseString(Files.readString(p, StandardCharsets.UTF_8)).getAsJsonObject();
                if (o.has("extraPaths") && o.get("extraPaths").isJsonArray()) {
                    c.extraPaths.clear();
                    for (JsonElement e : o.getAsJsonArray("extraPaths")) c.extraPaths.add(e.getAsString().trim());
                }
                if (o.has("dioramaNewMap")) c.dioramaNewMap = o.get("dioramaNewMap").getAsBoolean();
            } else {
                JsonObject o = new JsonObject();
                JsonArray help = new JsonArray();
                help.add("3.89 (N-25): /rtshop wipeplayers 로 플레이어 데이터를 지울 때 함께 옮길 것. 지운 파일은 <월드>/rtshop_wipe_backup/<시각>/ 에 옮겨 둡니다.");
                help.add("extraPaths: 월드 폴더 기준의 파일이나 폴더 (예: \"data/어떤모드_players.dat\"). 기본: FTB Quests 진행(ftbquests) · FTB Teams(ftbteams) · Spiral Abyss 기록 · Pufferfish's Skills · 카지노 더비 크레딧 · 대회. "
                        + "이것 말고도 늘 옮기는 것: playerdata · advancements · stats 의 파일, RT Shop 의 사람별 기록, Diorama 의 지도 번호 · 공유 그림.");
                help.add("dioramaNewMap: true 면 지운 뒤 접속하는 사람에게 새 지도 이름을 보내 Diorama 지도 · 웨이포인트가 새로 시작합니다 (예전 지도는 각자의 컴퓨터에 남음).");
                o.add("_help", help);
                o.addProperty("version", 1);
                JsonArray ex = new JsonArray();
                for (String e : c.extraPaths) ex.add(e);
                o.add("extraPaths", ex);
                o.addProperty("dioramaNewMap", true);
                Files.createDirectories(p.getParent());
                Files.writeString(p, new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create().toJson(o), StandardCharsets.UTF_8);
            }
        } catch (Exception e) {
            RtShop.LOGGER.warn("[rtshop] player_wipe.json 을 읽지 못해 기본값을 씁니다: {}", e.toString());
        }
        return c;
    }

    // ------------------------------------------------------------------ 월드의 차례 · 지도 번호

    private static volatile int generation;
    private static volatile int mapId;
    private static volatile boolean landPending;

    /** 지금까지 플레이어 데이터를 지운 차례 (0 = 한 번도). 진열대 같은 블록이 자기 차례와 비교한다. */
    public static int generation() {
        return generation;
    }

    /** Diorama 에 보내는 지도 번호 (0 = 보내지 않음). */
    public static int mapId() {
        return mapId;
    }

    private static Path root(MinecraftServer server) {
        return server.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize();
    }

    private static void readWorldFile(Path root) {
        generation = 0;
        mapId = 0;
        Path f = root.resolve(WORLD_FILE);
        try {
            if (Files.exists(f)) {
                JsonObject o = JsonParser.parseString(Files.readString(f, StandardCharsets.UTF_8)).getAsJsonObject();
                generation = o.has("wipeGeneration") ? o.get("wipeGeneration").getAsInt() : 0;
                mapId = o.has("mapId") ? o.get("mapId").getAsInt() : 0;
            }
        } catch (Exception e) {
            RtShop.LOGGER.warn("[rtshop] {} 을 읽지 못했습니다: {}", WORLD_FILE, e.toString());
        }
    }

    private static void writeWorldFile(Path root) throws IOException {
        JsonObject o = new JsonObject();
        o.addProperty("_help", "RT Shop: 플레이어 데이터를 지운 차례(wipeGeneration)와 Diorama 에 보내는 지도 번호(mapId). 고치지 마세요.");
        o.addProperty("wipeGeneration", generation);
        o.addProperty("mapId", mapId);
        Files.writeString(root.resolve(WORLD_FILE), new GsonBuilder().setPrettyPrinting().create().toJson(o), StandardCharsets.UTF_8);
    }

    // ------------------------------------------------------------------ 서버가 켜질 때

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onAboutToStart(ServerAboutToStartEvent event) {
        try {
            onAboutToStart$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("PlayerWipe.onAboutToStart", rtshop$t);
        }
    }

    private static void onAboutToStart$safe(ServerAboutToStartEvent event) {
        MinecraftServer server = event.getServer();
        try {
            Path root = root(server);
            readWorldFile(root);
            landPending = false;
            Path marker = root.resolve(MARKER);
            if (!Files.exists(marker)) return;
            String stamp = new SimpleDateFormat("yyyyMMdd-HHmmss").format(new Date());
            Path backup = root.resolve(BACKUP).resolve(stamp);
            Files.createDirectories(backup);
            List<String> moved = moveFiles(root, backup, config().extraPaths);
            boolean host = clearLoadedPlayerTag(server);
            generation++;
            int id;
            do {
                id = new java.util.Random().nextInt();
            } while (id == 0 || id == mapId);
            mapId = id;
            writeWorldFile(root);
            Files.move(marker, backup.resolve(MARKER), StandardCopyOption.REPLACE_EXISTING);
            landPending = true;
            List<String> lines = new ArrayList<>();
            lines.add("RT Shop 플레이어 데이터 초기화 — " + stamp + " (차례 " + generation + ")");
            lines.add("옮긴 것 (" + moved.size() + "): 되돌리려면 서버를 끄고 이 폴더의 것을 월드 폴더의 같은 자리로 옮기세요 → " + backup);
            for (String m : moved) lines.add("  " + m);
            if (host) lines.add("싱글 · LAN 주인의 플레이어 데이터(level.dat 의 Player)도 비웠습니다.");
            lines.add("토지: 서버가 다 켜진 뒤 구획은 판매 상태로, 문서로 만든 땅은 없앱니다 (아래).");
            Files.write(root.resolve(REPORT), lines, StandardCharsets.UTF_8);
            RtShop.LOGGER.warn("[rtshop] 플레이어 데이터를 지웠습니다: {}개를 {} 로 옮김 (차례 {})", moved.size(), backup, generation);
        } catch (Throwable t) {
            RtShop.LOGGER.error("[rtshop] 플레이어 데이터 초기화에 실패했습니다 (표시 파일은 그대로 둡니다)", t);
        }
    }

    @SubscribeEvent
    public static void onStarted(ServerStartedEvent event) {
        try {
            onStarted$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("PlayerWipe.onStarted", rtshop$t);
        }
    }

    private static void onStarted$safe(ServerStartedEvent event) {
        if (!landPending) return;
        landPending = false;
        MinecraftServer server = event.getServer();
        try {
            int[] n = com.rtshop.land.LandData.get(server).wipePlayers();
            String line = "토지: 구획 " + n[0] + "곳을 판매 상태로 되돌리고, 문서로 만든 땅 " + n[1] + "곳을 없앴습니다.";
            Files.write(root(server).resolve(REPORT), List.of(line), StandardCharsets.UTF_8, java.nio.file.StandardOpenOption.APPEND);
            RtShop.LOGGER.warn("[rtshop] 플레이어 데이터 초기화: {}", line);
        } catch (Throwable t) {
            RtShop.LOGGER.error("[rtshop] 플레이어 데이터 초기화의 토지 정리에 실패했습니다", t);
        }
    }

    /**
     * 지울 것을 backup 으로 옮긴다 (폴더는 남기고 그 안의 파일만 — 게임이 그 폴더에 바로 쓰므로). 옮긴 것의 목록 (월드 기준 경로).
     * 점검에서도 부른다 (임시 폴더).
     */
    public static List<String> moveFiles(Path root, Path backup, List<String> extra) throws IOException {
        List<String> moved = new ArrayList<>();
        for (String dir : PLAYER_DIRS) {
            Path d = root.resolve(dir);
            if (!Files.isDirectory(d)) continue;
            try (Stream<Path> s = Files.list(d)) {
                for (Path f : s.toList()) {
                    if (!Files.isRegularFile(f)) continue;
                    move(root, backup, f, moved);
                }
            }
        }
        for (String n : RT_FILES) {
            for (String ext : new String[]{".dat", ".dat_old"}) {
                Path f = root.resolve("data").resolve(n + ext);
                if (Files.isRegularFile(f)) move(root, backup, f, moved);
            }
        }
        for (String n : DIORAMA_FILES) {
            Path f = root.resolve(n);
            if (Files.isRegularFile(f)) move(root, backup, f, moved);
        }
        for (String e : extra) {
            if (e == null || e.isBlank() || e.contains("..")) continue;
            Path f = root.resolve(e).normalize();
            if (!f.startsWith(root) || f.equals(root) || !Files.exists(f)) continue;
            move(root, backup, f, moved);
        }
        return moved;
    }

    private static void move(Path root, Path backup, Path f, List<String> moved) throws IOException {
        Path rel = root.relativize(f);
        Path to = backup.resolve(rel);
        Files.createDirectories(to.getParent());
        Files.move(f, to, StandardCopyOption.REPLACE_EXISTING);
        moved.add(rel.toString().replace('\\', '/'));
    }

    /**
     * 싱글 · LAN 주인의 플레이어 데이터는 level.dat 의 Player 에 있고, 서버가 켜질 때 이미 읽혀 있다 → 그 칸을 비운다 (리플렉션: 이름 대신 같은 값을 든 칸).
     * 비웠으면 true (데디케이티드 서버는 보통 없음).
     */
    public static boolean clearLoadedPlayerTag(MinecraftServer server) {
        try {
            Object wd = server.getWorldData();
            CompoundTag tag = server.getWorldData().getLoadedPlayerTag();
            if (wd == null || tag == null) return false;
            for (Class<?> c = wd.getClass(); c != null && c != Object.class; c = c.getSuperclass()) {
                for (Field f : c.getDeclaredFields()) {
                    if (f.getType() != CompoundTag.class || java.lang.reflect.Modifier.isStatic(f.getModifiers())) continue;
                    f.setAccessible(true);
                    if (f.get(wd) == tag) {
                        f.set(wd, null);
                        return server.getWorldData().getLoadedPlayerTag() == null;
                    }
                }
            }
        } catch (Throwable t) {
            RtShop.LOGGER.warn("[rtshop] level.dat 의 주인 플레이어 데이터를 비우지 못했습니다: {}", t.toString());
        }
        return false;
    }

    // ------------------------------------------------------------------ Diorama: 새 지도 이름

    public static final ResourceLocation[] MAP_CHANNELS = {new ResourceLocation("xaeroworldmap", "main"), new ResourceLocation("xaerominimap", "main")};

    /** Xaero 의 지도 모드와 같은 레벨 ID 글: 첫 바이트 0 (레벨 ID), 그 뒤 int (큰 쪽부터). Diorama 는 이것으로 월드의 지도 폴더를 고른다. */
    public static byte[] levelIdPayload(int id) {
        return new byte[]{0, (byte) (id >>> 24), (byte) (id >>> 16), (byte) (id >>> 8), (byte) id};
    }

    public static void sendMapId(ServerPlayer p) {
        int id = mapId;
        if (id == 0 || !config().dioramaNewMap || p.connection == null) return;
        for (ResourceLocation ch : MAP_CHANNELS) {
            FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.wrappedBuffer(levelIdPayload(id)));
            p.connection.send(new ClientboundCustomPayloadPacket(ch, buf));
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        try {
            onLogin$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("PlayerWipe.onLogin", rtshop$t);
        }
    }

    private static void onLogin$safe(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) sendMapId(sp);
    }

    @SubscribeEvent
    public static void onChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        try {
            onChangedDimension$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("PlayerWipe.onChangedDimension", rtshop$t);
        }
    }

    private static void onChangedDimension$safe(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) sendMapId(sp);
    }

    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        try {
            onRespawn$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("PlayerWipe.onRespawn", rtshop$t);
        }
    }

    private static void onRespawn$safe(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) sendMapId(sp);
    }

    // ------------------------------------------------------------------ 명령

    private record Ask(String code, long until) {
    }

    private static final Map<String, Ask> ASKS = new ConcurrentHashMap<>();

    private static String who(CommandSourceStack src) {
        return src.getEntity() == null ? "console" : src.getEntity().getUUID().toString();
    }

    /** 확인 번호를 새로 낸다 (2분). */
    public static String ask(CommandSourceStack src) {
        String code = String.format("%04d", new java.util.Random().nextInt(10000));
        ASKS.put(who(src), new Ask(code, System.currentTimeMillis() + 120_000L));
        return code;
    }

    /** 확인 번호가 맞으면 표시 파일을 쓴다. */
    public static boolean confirm(CommandSourceStack src, String code) throws IOException {
        Ask a = ASKS.get(who(src));
        if (a == null || System.currentTimeMillis() > a.until() || !a.code().equals(code.trim())) return false;
        ASKS.remove(who(src));
        JsonObject o = new JsonObject();
        o.addProperty("_help", "RT Shop: 다음에 서버를 켤 때 플레이어 데이터를 지웁니다. 그만두려면 이 파일을 지우거나 /rtshop wipeplayers cancel");
        o.addProperty("by", src.getTextName());
        o.addProperty("at", new SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(new Date()));
        Files.writeString(root(src.getServer()).resolve(MARKER), new GsonBuilder().setPrettyPrinting().create().toJson(o), StandardCharsets.UTF_8);
        return true;
    }

    public static boolean pending(MinecraftServer server) {
        return Files.exists(root(server).resolve(MARKER));
    }

    public static boolean cancel(MinecraftServer server) throws IOException {
        return Files.deleteIfExists(root(server).resolve(MARKER));
    }

    private static Component t(CommandSourceStack src, String ko, String en) {
        return Component.literal(com.rtshop.story.StoryText.pick(src, ko, en));
    }

    @SubscribeEvent
    public static void onCommands(RegisterCommandsEvent event) {
        try {
            onCommands$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("PlayerWipe.onCommands", rtshop$t);
        }
    }

    private static void onCommands$safe(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("rtshop").then(Commands.literal("wipeplayers").requires(s -> s.hasPermission(2))
                .executes(ctx -> {
                    CommandSourceStack src = ctx.getSource();
                    String code = ask(src);
                    for (String[] l : SUMMARY) src.sendSuccess(() -> t(src, l[0], l[1]), false);
                    src.sendSuccess(() -> t(src, "확인하려면 2분 안에: /rtshop wipeplayers confirm " + code + "  (그 뒤 서버를 다시 켤 때 지웁니다)",
                            "To confirm, within 2 minutes: /rtshop wipeplayers confirm " + code + "  (it happens the next time the server starts)").copy().withStyle(ChatFormatting.GOLD), false);
                    return 1;
                })
                .then(Commands.literal("confirm").then(Commands.argument("code", StringArgumentType.word()).executes(ctx -> {
                    CommandSourceStack src = ctx.getSource();
                    boolean ok;
                    try {
                        ok = confirm(src, StringArgumentType.getString(ctx, "code"));
                    } catch (IOException e) {
                        src.sendFailure(Component.literal(e.toString()));
                        return 0;
                    }
                    if (!ok) {
                        src.sendFailure(t(src, "확인 번호가 맞지 않거나 시간이 지났습니다. /rtshop wipeplayers 로 다시 받으세요.",
                                "Wrong or expired code. Get a new one with /rtshop wipeplayers."));
                        return 0;
                    }
                    RtShop.LOGGER.warn("[rtshop] {} 이(가) 다음 서버 시작 때 플레이어 데이터를 지우도록 했습니다", src.getTextName());
                    src.sendSuccess(() -> t(src, "다음에 서버를 켤 때 플레이어 데이터를 지웁니다. 지금 끄려면 /stop (싱글 · LAN 은 월드를 나갔다가 다시 열기). 그만두기: /rtshop wipeplayers cancel",
                            "Player data will be wiped the next time the server starts. Stop it now with /stop (singleplayer/LAN: leave and reopen the world). Undo: /rtshop wipeplayers cancel")
                            .copy().withStyle(ChatFormatting.RED), true);
                    return 1;
                })))
                .then(Commands.literal("cancel").executes(ctx -> {
                    CommandSourceStack src = ctx.getSource();
                    boolean was;
                    try {
                        was = cancel(src.getServer());
                    } catch (IOException e) {
                        src.sendFailure(Component.literal(e.toString()));
                        return 0;
                    }
                    src.sendSuccess(() -> t(src, was ? "플레이어 데이터 초기화를 그만두었습니다." : "기다리는 초기화가 없습니다.",
                            was ? "The player data wipe is cancelled." : "No wipe is waiting."), true);
                    return 1;
                }))
                .then(Commands.literal("status").executes(ctx -> {
                    CommandSourceStack src = ctx.getSource();
                    boolean p = pending(src.getServer());
                    src.sendSuccess(() -> t(src, (p ? "다음 서버 시작 때 플레이어 데이터를 지웁니다. " : "기다리는 초기화가 없습니다. ")
                                    + "지금까지 지운 차례: " + generation + (generation > 0 ? " (결과: 월드 폴더의 " + REPORT + ")" : ""),
                            (p ? "Player data will be wiped at the next start. " : "No wipe is waiting. ") + "Wipes so far: " + generation
                                    + (generation > 0 ? " (report: " + REPORT + " in the world folder)" : "")), false);
                    return 1;
                }))));
    }

    /** /rtshop wipeplayers 의 설명 (한국어, 영어). */
    static final String[][] SUMMARY = {
            {"§c§l플레이어 데이터 초기화§r — 같은 월드에서 플레이어 쪽만 지웁니다 (다음 서버 시작 때)", "§c§lPlayer data wipe§r — clears only the players' side of this world (at the next start)"},
            {"§e지움:§r 모든 플레이어의 가방 · 엔더 상자 · 위치 · 경험치 · 효과 · 발전과제 · 통계, 다른 모드가 플레이어에 붙여 둔 것 (장신구 칸 · 마법 · 기술 등), "
                    + "FTB 퀘스트 진행 · 팀, Pufferfish 기술, Spiral Abyss 기록, 카지노 크레딧 · 대회",
                    "§eWiped:§r every player's inventory, ender chest, position, XP, effects, advancements and stats, what other mods keep on players (accessory slots, magic, skills…), "
                            + "FTB Quests progress and teams, Pufferfish skills, Spiral Abyss records, casino credits and tournaments"},
            {"§e지움 (RT):§r 지갑 · 은행 · 수표 · 출석 · 퀘스트 · 이야기 진행 · 대화 기록 · 직업 · 칭호 · 뽑기 · 레이드 · 심연 · 도감 · 수입 기록 · 파티 · 신고 · 식당 메뉴 · 조합 증서와 시세 · 직원 · 이야기 건축물 · 장비 상인 납품",
                    "§eWiped (RT):§r wallet, bank, checks, attendance, quests, story progress, talks heard, jobs, titles, gacha, raids, abyss, codex, income, parties, reports, restaurant menu, stock certificates and prices, staff, story structures, merchant deliveries"},
            {"§e토지:§r 구획(성 안 · 상점 · 초보 농지)은 판매 상태로, 문서로 만든 땅은 없앰 · 보관함 PIN · 진열대의 물건도 비움",
                    "§eLand:§r plots (castle, shop, starter) go back on sale, deed land is removed, storage PINs and stand goods are cleared"},
            {"§eDiorama 지도:§r 다시 접속하면 새 지도 · 웨이포인트로 시작 (예전 지도는 각자의 컴퓨터에 남음)",
                    "§eDiorama map:§r starts as a new map with no waypoints on the next join (old maps stay on each computer)"},
            {"§a남김:§r 지형 · 건물 · 상자 속 물건 · NPC · 구획과 상점 설정 · 설정 파일 — 옮긴 파일은 월드 폴더의 " + BACKUP + " 에 있어 되돌릴 수 있습니다",
                    "§aKept:§r terrain, buildings, chest contents, NPCs, plot and shop setup, config files — moved files go to " + BACKUP + " in the world folder, so it can be undone"},
    };
}
