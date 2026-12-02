package com.rtshop.story;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.rtshop.RtShop;
import com.rtshop.quest.QuestDef;
import com.rtshop.quest.QuestManager;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.Commands;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.loading.FMLPaths;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicLong;

/**
 * 단계적으로 풀리는 이야기 건축물: 서버에서 누군가 그 건축물로 가라는 퀘스트를 처음 받기 전까지는 새 지형에 생기지 않는다.
 * (가장 앞선 사람의 진행도를 따른다.) 이미 생긴 건축물은 그대로 두고, 들어가는 것은 결계(StorySeals)가 막는다.
 * config/rtshop/staged_structures.json · 월드 데이터 rtshop_staged
 * 주의: 막혀 있는 동안 처음 만들어진 지형에는 나중에도 생기지 않는다 (미리 생성한 월드라면 끄거나 /rtshop staged unlock all).
 */
@Mod.EventBusSubscriber(modid = RtShop.MODID)
public final class StagedStructures {
    private StagedStructures() {
    }

    public boolean enabled = true;
    /** 건축물 ID -> 그 건축물을 풀어 주는 표식 (빈 값 = 그 건축물로 가는 퀘스트를 받으면) */
    public final Map<String, String> structures = new LinkedHashMap<>();

    private static StagedStructures current;
    /** 지금 생성이 막힌 건축물 (지형 생성 스레드에서 읽는다) */
    private static volatile Set<String> locked = Collections.emptySet();
    /** 점검용: 지형 생성이 건축물마다 물어본 횟수 / 막은 횟수 */
    public static final AtomicLong ASKED = new AtomicLong(), BLOCKED = new AtomicLong();

    public static StagedStructures defaults() {
        StagedStructures s = new StagedStructures();
        for (String id : List.of("mowziesmobs:wrought_chamber", "mowziesmobs:frostmaw_spawn", "mowziesmobs:monastery", "mowziesmobs:umvuthana_grove",
                "aquamirae:ship", "cataclysm:soul_black_smith", "cataclysm:cursed_pyramid", "cataclysm:ancient_factory", "cataclysm:sunken_city",
                "cataclysm:amethyst_nest", "cataclysm:ruined_citadel", "cataclysm:frosted_prison", "cataclysm:burning_arena", "minecraft:mansion")) {
            s.structures.put(id, "");
        }
        s.structures.put("cataclysm:acropolis", "seal_scylla");
        for (String id : ADDED_392) s.structures.put(id, "");
        return s;
    }

    /** 설정 파일의 판. 2 (3.92.0, B-1): Bosses'Rise 의 다섯 곳 · 세피라 세 보스의 자리도 단계적으로. */
    public static final int VERSION = 2;
    /** 3.92.0 (B-1): 이야기의 보스 자리인데 목록에 없던 건축물 — 옛 파일에도 한 번 넣는다. */
    public static final List<String> ADDED_392 = List.of(
            "block_factorys_bosses:underworld_arena", "block_factorys_bosses:sandworm_nest", "block_factorys_bosses:yeti_hideout",
            "block_factorys_bosses:dragon_tower", "block_factorys_bosses:kraken_ship",
            "fdbosses:chesed_arena", "fdbosses:malkuth_arena", "fdbosses:geburah_arena");

    /** 옛 판의 목록을 지금 판으로 (바뀌었으면 true). 운영자가 적은 줄은 그대로 둔다. */
    static boolean upgrade(StagedStructures s, int version) {
        boolean changed = false;
        if (version < 2) {
            for (String id : ADDED_392) if (s.structures.putIfAbsent(id, "") == null) changed = true;
            changed = true;
        }
        return changed;
    }

    /** 점검용: 옛 판(목록 · 판 번호)의 파일을 올린 결과. */
    public static Set<String> upgradedForTest(java.util.Collection<String> old, int version) {
        StagedStructures s = new StagedStructures();
        for (String id : old) s.structures.put(id, "");
        upgrade(s, version);
        return s.structures.keySet();
    }

    public static synchronized StagedStructures get() {
        if (current == null) current = load();
        return current;
    }

    public static synchronized void reload() {
        current = load();
    }

    private static Path file() {
        return FMLPaths.CONFIGDIR.get().resolve("rtshop").resolve("staged_structures.json");
    }

    private static StagedStructures load() {
        Path f = file();
        try {
            if (Files.exists(f)) {
                JsonObject o = JsonParser.parseString(Files.readString(f, StandardCharsets.UTF_8)).getAsJsonObject();
                StagedStructures s = new StagedStructures();
                if (o.has("enabled")) s.enabled = o.get("enabled").getAsBoolean();
                if (o.has("structures")) {
                    for (Map.Entry<String, JsonElement> e : o.getAsJsonObject("structures").entrySet()) s.structures.put(e.getKey(), e.getValue().getAsString());
                }
                if (upgrade(s, o.has("version") ? o.get("version").getAsInt() : 1)) write(f, s);
                return s;
            }
            StagedStructures d = defaults();
            write(f, d);
            return d;
        } catch (Exception ex) {
            RtShop.LOGGER.warn("[rtshop] staged_structures.json 을 읽지 못했습니다: {}", ex.toString());
            return defaults();
        }
    }

    private static void write(Path f, StagedStructures d) throws java.io.IOException {
        Files.createDirectories(f.getParent());
        JsonObject o = new JsonObject();
        o.addProperty("_help", "이야기 건축물을 단계적으로 생성한다: 누군가 그 건축물로 가는 퀘스트를 받으면(또는 적힌 표식을 얻으면) 그때부터 새 지형에 생긴다. "
                + "막혀 있는 동안 처음 만들어진 지형에는 나중에도 생기지 않는다 — Chunky 등으로 월드를 미리 생성하면 그 땅에는 이야기 건축물이 없다 "
                + "(퀘스트의 장소는 그 바깥의 새 땅에 생긴다). 그래도 미리 생성한 땅에 넣고 싶으면 enabled 를 false 로 하거나 /rtshop staged unlock all "
                + "(그러면 처음부터 모든 보스 건축물이 생기고, 들어가는 것만 결계가 막는다).");
        o.addProperty("version", VERSION);
        o.addProperty("enabled", d.enabled);
        JsonObject st = new JsonObject();
        d.structures.forEach(st::addProperty);
        o.add("structures", st);
        Files.writeString(f, new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create().toJson(o), StandardCharsets.UTF_8);
    }

    // ------------------------------------------------------------------ 월드 데이터: 풀린 건축물

    public static final class Data extends SavedData {
        final Set<String> unlocked = new LinkedHashSet<>();

        static Data load(CompoundTag t) {
            Data d = new Data();
            ListTag l = t.getList("unlocked", Tag.TAG_STRING);
            for (int i = 0; i < l.size(); i++) d.unlocked.add(l.getString(i));
            return d;
        }

        @Override
        public CompoundTag save(CompoundTag t) {
            ListTag l = new ListTag();
            for (String s : unlocked) l.add(StringTag.valueOf(s));
            t.put("unlocked", l);
            return t;
        }
    }

    public static Data data(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(Data::load, Data::new, "rtshop_staged");
    }

    /** 이야기 퀘스트가 있고 켜져 있을 때만 막는다. */
    static boolean active() {
        return get().enabled && QuestManager.loaded().quests.containsKey("story_1_01");
    }

    public static void recompute(MinecraftServer server) {
        if (server == null || !active()) {
            locked = Collections.emptySet();
            return;
        }
        Set<String> un = data(server).unlocked;
        Set<String> l = new LinkedHashSet<>();
        for (String id : get().structures.keySet()) if (!un.contains(id)) l.add(id);
        locked = Collections.unmodifiableSet(l);
    }

    /** 지형 생성이 묻는다 (아무 스레드). */
    public static boolean blocks(String structureId) {
        ASKED.incrementAndGet();
        if (com.rtshop.rules.WorldRules.neverStructure(structureId) || locked.contains(structureId)) {
            BLOCKED.incrementAndGet();
            return true;
        }
        return false;
    }

    public static boolean isLocked(String structureId) {
        return locked.contains(structureId);
    }

    public static boolean unlock(MinecraftServer server, String id, ServerPlayer by) {
        Data d = data(server);
        if (!d.unlocked.add(id)) return false;
        d.setDirty();
        recompute(server);
        RtShop.LOGGER.info("[rtshop] 이야기 건축물 생성이 풀렸습니다: {}{}", id, by == null ? "" : " (" + by.getGameProfile().getName() + ")");
        if (by != null) com.rtshop.notice.Notice.send(by, Component.translatable("rtshop.staged.unlocked").withStyle(ChatFormatting.GOLD), false);
        return true;
    }

    /** 이 사람의 진행도로 풀 수 있는 건축물을 푼다: 진행 중이거나 끝낸 퀘스트의 STRUCTURE 목표, 또는 표식. */
    public static void scan(ServerPlayer p) {
        if (!active()) return;
        StagedStructures c = get();
        for (Map.Entry<String, String> e : c.structures.entrySet()) {
            if (!isLocked(e.getKey())) continue;
            boolean open = !e.getValue().isEmpty() ? QuestManager.hasFlag(p, e.getValue()) : leadsOrLed(p, e.getKey());
            if (open) unlock(p.server, e.getKey(), p);
        }
    }

    private static boolean leadsOrLed(ServerPlayer p, String structure) {
        if (QuestManager.questLeadsTo(p, structure)) return true;
        for (QuestDef q : QuestManager.loaded().quests.values()) {
            if (!QuestManager.isCompleted(p, q.id)) continue;
            for (QuestDef.Objective ob : q.objectives) if (ob.type == QuestDef.Type.STRUCTURE && ob.target.equals(structure)) return true;
        }
        return false;
    }

    // ------------------------------------------------------------------ 이벤트

    /** 점검용: 서버가 켜지는 동안(스폰 지역이 만들어질 때) 미리 잠근 수 · 그동안 지형 생성이 물어본 횟수 / 막은 횟수. */
    public static volatile int preLocked = -1;
    public static volatile long askedWhileStarting = -1, blockedWhileStarting = -1;
    private static long asked0, blocked0;

    /**
     * 3.92.0 (B-1 · B-3): 월드를 읽기 전에 목록의 건축물을 모두 잠근다. 새 월드는 서버가 다 켜지기 전에 스폰 둘레의 지형부터 만드는데,
     * 그때는 잠금이 아직 계산되지 않아(퀘스트 · 월드 데이터를 읽기 전) 스폰 둘레에 보스 건축물이 그대로 생겼다.
     * 서버가 다 켜지면(onStarted) 월드 데이터의 풀린 목록으로 다시 계산한다 — 이미 만들어진 월드의 스폰 지역은 새로 만들어지지 않으므로 영향이 없다.
     */
    @SubscribeEvent(priority = net.minecraftforge.eventbus.api.EventPriority.HIGHEST)
    public static void onAboutToStart(net.minecraftforge.event.server.ServerAboutToStartEvent event) {
        try {
            onAboutToStart$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("StagedStructures.onAboutToStart", rtshop$t);
        }
    }

    private static void onAboutToStart$safe(net.minecraftforge.event.server.ServerAboutToStartEvent event) {
        reload();
        StagedStructures c = get();
        locked = c.enabled ? Collections.unmodifiableSet(new LinkedHashSet<>(c.structures.keySet())) : Collections.emptySet();
        preLocked = locked.size();
        asked0 = ASKED.get();
        blocked0 = BLOCKED.get();
    }

    @SubscribeEvent(priority = net.minecraftforge.eventbus.api.EventPriority.HIGHEST)
    public static void onStarted(ServerStartedEvent event) {
        try {
            onStarted$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("StagedStructures.onStarted", rtshop$t);
        }
    }

    private static void onStarted$safe(ServerStartedEvent event) {
        askedWhileStarting = ASKED.get() - asked0;
        blockedWhileStarting = BLOCKED.get() - blocked0;
        recompute(event.getServer());
        RtShop.LOGGER.info("[rtshop] 이야기 건축물 단계별 생성: {} (목록 {}곳 · 지금 잠긴 곳 {} · 켜지는 동안 미리 잠근 곳 {} · 그동안 막은 횟수 {}/{})",
                active() ? "켜짐" : "꺼짐", get().structures.size(), locked.size(), preLocked, blockedWhileStarting, askedWhileStarting);
    }

    /** 서버가 꺼지면 잠금을 푼다 (싱글 플레이에서 다른 월드를 열 때 앞 월드의 잠금이 남지 않게 — 다음 월드는 onAboutToStart 가 다시 잠근다). */
    @SubscribeEvent
    public static void onStopped(net.minecraftforge.event.server.ServerStoppedEvent event) {
        try {
            onStopped$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("StagedStructures.onStopped", rtshop$t);
        }
    }

    private static void onStopped$safe(net.minecraftforge.event.server.ServerStoppedEvent event) {
        locked = Collections.emptySet();
    }

    /** 퀘스트를 다시 읽었을 때 (이야기 퀘스트가 생기거나 없어졌을 수 있다). */
    public static void questsReloaded() {
        MinecraftServer server = net.minecraftforge.server.ServerLifecycleHooks.getCurrentServer();
        try {
            if (server != null && server.isRunning() && server.overworld() != null && server.getTickCount() > 0) recompute(server);
        } catch (Throwable ignored) {
        }
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        try {
            onLogin$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("StagedStructures.onLogin", rtshop$t);
        }
    }

    private static void onLogin$safe(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer p) scan(p);
    }

    @SubscribeEvent
    public static void onTick(TickEvent.ServerTickEvent event) {
        try {
            onTick$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("StagedStructures.onTick", rtshop$t);
        }
    }

    private static void onTick$safe(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || event.getServer().getTickCount() % 100 != 17) return;
        if (locked.isEmpty()) return;
        for (ServerPlayer p : event.getServer().getPlayerList().getPlayers()) scan(p);
    }

    @SubscribeEvent
    public static void onCommands(RegisterCommandsEvent event) {
        try {
            onCommands$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("StagedStructures.onCommands", rtshop$t);
        }
    }

    private static void onCommands$safe(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("rtshop").then(Commands.literal("staged").requires(s -> s.hasPermission(2))
                .executes(ctx -> {
                    MinecraftServer server = ctx.getSource().getServer();
                    recompute(server);
                    Set<String> un = data(server).unlocked;
                    ctx.getSource().sendSuccess(() -> Component.translatable("rtshop.staged.title", active() ? "ON" : "OFF").withStyle(ChatFormatting.GOLD), false);
                    for (String id : get().structures.keySet()) {
                        boolean open = un.contains(id) || !active();
                        ctx.getSource().sendSuccess(() -> Component.literal((open ? " ✔ " : " ✖ ") + id).withStyle(open ? ChatFormatting.GREEN : ChatFormatting.GRAY), false);
                    }
                    // 3.92.1 (R-1): 잠금 · 결계가 조용히 꺼져 있거나 진행과 상관없이 풀린 곳이 있으면 여기서도 알린다
                    boolean en = ctx.getSource().getEntity() instanceof ServerPlayer sp && StoryText.en(sp);
                    for (String[] w : StoryLockCheck.problems(server)) ctx.getSource().sendSuccess(() -> Component.literal("⚠ " + w[en ? 1 : 0]).withStyle(ChatFormatting.YELLOW), false);
                    return 1;
                })
                .then(Commands.literal("relock").executes(ctx -> {
                    int n = relock(ctx.getSource().getServer());
                    ctx.getSource().sendSuccess(() -> Component.translatable("rtshop.staged.relocked", n), true);
                    return n;
                }))
                .then(Commands.literal("unlock").then(Commands.argument("structure", com.mojang.brigadier.arguments.StringArgumentType.greedyString())
                        .suggests((ctx, b) -> net.minecraft.commands.SharedSuggestionProvider.suggest(
                                java.util.stream.Stream.concat(java.util.stream.Stream.of("all"), get().structures.keySet().stream()), b))
                        .executes(ctx -> {
                            String id = com.mojang.brigadier.arguments.StringArgumentType.getString(ctx, "structure").trim();
                            MinecraftServer server = ctx.getSource().getServer();
                            List<String> ids = id.equals("all") ? new ArrayList<>(get().structures.keySet()) : List.of(id);
                            int n = 0;
                            for (String s : ids) if (unlock(server, s, null)) n++;
                            int fn = n;
                            ctx.getSource().sendSuccess(() -> Component.translatable("rtshop.staged.unlocked_n", fn).withStyle(ChatFormatting.GREEN), true);
                            return n;
                        })))
                .then(Commands.literal("lock").then(Commands.argument("structure", com.mojang.brigadier.arguments.StringArgumentType.greedyString())
                        .suggests((ctx, b) -> net.minecraft.commands.SharedSuggestionProvider.suggest(data(ctx.getSource().getServer()).unlocked, b))
                        .executes(ctx -> {
                            String id = com.mojang.brigadier.arguments.StringArgumentType.getString(ctx, "structure").trim();
                            MinecraftServer server = ctx.getSource().getServer();
                            boolean r = data(server).unlocked.remove(id);
                            data(server).setDirty();
                            recompute(server);
                            ctx.getSource().sendSuccess(() -> Component.literal((r ? "✖ " : "- ") + id), true);
                            return r ? 1 : 0;
                        })))));
    }

    // ------------------------------------------------------------------ 3.92.1 (R-1): 진행과 상관없이 풀린 곳

    /** 이 월드의 누군가가 이 건축물을 정말 풀 만큼 진행했는가 (표식을 가졌거나, 그 자리로 가는 퀘스트를 받았거나 끝냈다). */
    private static boolean earned(MinecraftServer server, String id, String flag) {
        List<QuestDef> leading = new ArrayList<>();
        if (flag.isEmpty()) {
            for (QuestDef q : QuestManager.loaded().quests.values()) {
                for (QuestDef.Objective ob : q.objectives) {
                    if (ob.type == QuestDef.Type.STRUCTURE && ob.target.equals(id)) {
                        leading.add(q);
                        break;
                    }
                }
            }
        }
        for (com.rtshop.quest.QuestData.Progress pr : com.rtshop.quest.QuestData.get(server).all()) {
            if (!flag.isEmpty()) {
                if (pr.flags.contains(flag)) return true;
                continue;
            }
            for (QuestDef q : leading) if (pr.completed.contains(q.id) || pr.active.containsKey(q.id)) return true;
        }
        return false;
    }

    /**
     * 풀려 있는데 이 월드의 누구도 거기까지 진행하지 않은 건축물 — `/rtshop staged unlock all` 을 썼거나 진행 기록만 지운 월드.
     * 이런 곳은 처음부터 새 땅에 생기므로("보스가 진행과 상관없이 나온다") 운영자에게 알리고, `/rtshop staged relock` 으로 다시 잠근다.
     */
    public static List<String> unearned(MinecraftServer server) {
        List<String> out = new ArrayList<>();
        if (server == null || !active()) return out;
        Set<String> un = data(server).unlocked;
        for (Map.Entry<String, String> e : get().structures.entrySet()) {
            if (un.contains(e.getKey()) && !earned(server, e.getKey(), e.getValue())) out.add(e.getKey());
        }
        return out;
    }

    /** 진행과 상관없이 풀린 곳을 다시 잠근다. 다시 잠근 수. */
    public static int relock(MinecraftServer server) {
        List<String> ids = unearned(server);
        if (ids.isEmpty()) return 0;
        data(server).unlocked.removeAll(ids);
        data(server).setDirty();
        recompute(server);
        return ids.size();
    }

    /** 점검용 */
    public static void resetForTest(MinecraftServer server) {
        data(server).unlocked.clear();
        recompute(server);
    }
}
