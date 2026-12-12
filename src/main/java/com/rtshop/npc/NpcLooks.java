package com.rtshop.npc;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.rtshop.RtShop;
import com.rtshop.net.ShopNet;
import com.rtshop.net.StoryPacket;
import com.rtshop.quest.QuestManager;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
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
 * NPC 외형 (3.61, 시안 C): RT Shop NPC 를 주민 모습 대신 인물마다 다른 사람 모습으로 그린다.
 * <ul>
 * <li>엔티티는 그대로 주민이다 (상호작용·자리·저장은 그대로). 모습만 화면 쪽(client/NpcLookClient)에서 바꿔 그린다.</li>
 * <li>NPC 의 열쇠(엔티티 태그)는 화면 쪽에 전해지지 않으므로, 서버가 1초마다 가까운 NPC 의 "엔티티 번호 → 모습 이름"을 그 사람에게 알려 준다.</li>
 * <li>모습 파일: assets/rtshop/npc_looks/&lt;이름&gt;.bin (tools/gen_npc_looks.py 가 tools/mock/npc_mock.py 의 인물에서 뽑는다).</li>
 * <li>어느 NPC 가 어느 모습인지는 config/rtshop/npc_looks.json 의 looks ("NPC 열쇠": "모습 이름", "" = 주민 그대로). 열쇠 끝의 * 는 앞머리 맞춤.
 *     고친 뒤 /rtshop npclooks reload. enabled 를 false 로 하면 모두 주민 모습.</li>
 * </ul>
 */
@Mod.EventBusSubscriber(modid = RtShop.MODID)
public final class NpcLooks {
    private NpcLooks() {
    }

    /** 만들어 둔 모습 전부 (모습 파일의 이름). */
    public static final List<String> ALL = List.of("erwin", "isabel", "roran", "felix", "bram", "oscar", "haru", "morris", "lucky",
            "m_farmer", "m_food", "m_fish", "m_gear", "m_general", "m_land", "m_bank", "m_ticket", "m_raid",
            "leon", "bron", "garen", "lia", "elis", "garret", "theo", "adel", "raid_guide", "albert", "lorenzo", "eli", "erwin_bare",
            "nico", "lea",   // 4.5.0 (5단계 이야기): 같은 배로 온 친구 니코 · 라이벌 레아
            "window_mother");   // 4.9.0 (종장): 곶의 밤에 함께 걷는 창 앞의 사람 (곶 끝 집의 아라 — 동행으로만)
    /** 3.77: 이야기에 따라 바뀌는 모습 (본래 모습 → {표식, 바뀐 모습}) — 배신 뒤 장갑을 벗은 장로 (맨손, 손등에 식은 획). */
    private static final Map<String, String[]> STORY_VARIANTS = Map.of("erwin", new String[]{"erwin_betrayal", "erwin_bare"});
    public static final String RAID_GUIDE_KEY = "raid_guide";
    private static final double RANGE = 72.0;
    private static final int VERSION = 2;

    public boolean enabled = true;
    public final Map<String, String> looks = new LinkedHashMap<>();

    private static NpcLooks current;
    /** 사람마다 이미 알려 준 "엔티티 번호 → 모습". */
    private static final Map<UUID, Map<Integer, String>> SENT = new HashMap<>();

    /** 4.9.0: 기본 모습 표 (설정 파일에 줄이 없는 이야기 인물의 모습을 찾을 때). */
    private static final Map<String, String> DEFAULT_KEYS = defaults().looks;

    public static NpcLooks defaults() {
        NpcLooks n = new NpcLooks();
        String[][] d = {
                {"quest_order_elder", "erwin"}, {"quest_order_archivist", "isabel"}, {"quest_order_captain", "roran"}, {"quest_felix", "felix"},
                {"quest_bram", "bram"}, {"quest_oscar", "oscar"}, {"quest_guide", "morris"}, {"quest_bounty", "garret"}, {"quest_ranks", "theo"},
                {"quest_titles", "adel"}, {"quest_sword_master", "leon"}, {"quest_war_chief", "bron"}, {"quest_shield_keeper", "garen"},
                {"quest_hunter", "lia"}, {"quest_archmage", "elis"}, {"quest_nico", "nico"}, {"quest_lea", "lea"}, {"quest_window_mother", "window_mother"},
                {"attendance", "haru"}, {"gacha", "lucky"}, {"bank", "m_bank"}, {"job", "albert"}, {RAID_GUIDE_KEY, "raid_guide"},
                {"shop_farmer", "m_farmer"}, {"shop_food", "m_food"}, {"shop_restaurant", "lorenzo"}, {"shop_fisher", "oscar"},
                {"shop_blacksmith*", "bram"}, {"shop_general*", "m_general"}, {"shop_land", "m_land"}, {"shop_castle_plots", "m_land"},
                {"shop_raid", "m_raid"}, {"shop_gacha_shop*", "m_ticket"}, {"shop_attendance_shop", "eli"}};
        for (String[] e : d) n.looks.put(e[0], e[1]);
        return n;
    }

    public static synchronized NpcLooks get() {
        if (current == null) current = load();
        return current;
    }

    public static synchronized void reload() {
        current = load();
        SENT.clear();
    }

    private static Path file() {
        return FMLPaths.CONFIGDIR.get().resolve("rtshop").resolve("npc_looks.json");
    }

    private static NpcLooks load() {
        Path f = file();
        try {
            if (Files.exists(f)) {
                JsonObject o = JsonParser.parseString(Files.readString(f, StandardCharsets.UTF_8)).getAsJsonObject();
                NpcLooks n = new NpcLooks();
                if (o.has("enabled")) n.enabled = o.get("enabled").getAsBoolean();
                if (o.has("looks")) {
                    for (Map.Entry<String, JsonElement> e : o.getAsJsonObject("looks").entrySet()) n.looks.put(e.getKey(), e.getValue().getAsString());
                }
                // 2판(3.62): 전용 모습이 생긴 세 사람. 1판의 기본값 그대로일 때만 바꾼다 (운영자가 고친 줄은 그대로).
                if (!o.has("version") || o.get("version").getAsInt() < 2) {
                    n.looks.replace("job", "m_gear", "albert");
                    n.looks.replace("shop_restaurant", "m_food", "lorenzo");
                    n.looks.replace("shop_attendance_shop", "haru", "eli");
                    o.addProperty("version", VERSION);
                    JsonObject l2 = new JsonObject();
                    n.looks.forEach(l2::addProperty);
                    o.add("looks", l2);
                    Files.writeString(f, new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create().toJson(o), StandardCharsets.UTF_8);
                }
                return n;
            }
            NpcLooks d = defaults();
            if (Boolean.getBoolean("rtshop.selftest") || Boolean.getBoolean("rtshop.clienttest")) return d;
            Files.createDirectories(f.getParent());
            JsonObject o = new JsonObject();
            o.addProperty("_help", "NPC 외형: RT Shop NPC 를 주민 대신 인물별 사람 모습으로 그린다. looks 는 \"NPC 열쇠\": \"모습 이름\" (\"\" = 주민 그대로, 열쇠 끝의 * = 앞머리 맞춤). "
                    + "열쇠: quest_<NPC ID> · shop_<상점 ID> · bank · job · attendance · gacha · raid_guide. 모습: " + String.join(", ", ALL)
                    + ". 고친 뒤 /rtshop npclooks reload. enabled 를 false 로 하면 모두 예전의 주민 모습. 플레이어는 저마다 client.json 의 npcLooks 로 끌 수 있다.");
            o.addProperty("version", VERSION);
            o.addProperty("enabled", d.enabled);
            JsonObject l = new JsonObject();
            d.looks.forEach(l::addProperty);
            o.add("looks", l);
            Files.writeString(f, new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create().toJson(o), StandardCharsets.UTF_8);
            return d;
        } catch (Exception ex) {
            RtShop.LOGGER.warn("[rtshop] npc_looks.json 을 읽지 못했습니다: {}", ex.toString());
            return defaults();
        }
    }

    /** 이 NPC 열쇠의 모습 이름. 없거나 꺼져 있으면 "". 딱 맞는 열쇠가 먼저, 그다음 * 로 끝나는 것 가운데 가장 긴 것. */
    public static String lookOf(String key) {
        NpcLooks n = get();
        if (key == null || !n.enabled) return "";
        String exact = n.looks.get(key);
        if (exact != null) return ALL.contains(exact) ? exact : "";
        // 4.9.0: 설정 파일이 만들어진 뒤에 생긴 이야기 인물 (니코 · 레아 · 창 앞의 사람) 은 파일에 줄이 없다 — 줄이 아예 없으면 기본 모습으로
        //   (운영자가 주민 모습으로 바꾸려면 "" 로 적는다 — 그 줄은 위에서 그대로 따른다)
        String dflt = DEFAULT_KEYS.get(key);
        if (dflt != null && key.startsWith("quest_")) return ALL.contains(dflt) ? dflt : "";
        String best = "";
        int len = -1;
        for (Map.Entry<String, String> e : n.looks.entrySet()) {
            String k = e.getKey();
            if (!k.endsWith("*")) continue;
            String head = k.substring(0, k.length() - 1);
            if (key.startsWith(head) && head.length() > len) {
                len = head.length();
                best = e.getValue();
            }
        }
        return ALL.contains(best) ? best : "";
    }

    /** 3.96.0 (FB-1 2단계): 이 NPC 열쇠의 모습 — 이 사람에게 (이야기에 따라 바뀐 모습 포함). 없으면 "". */
    public static String lookForKey(ServerPlayer p, String key) {
        String look = lookOf(key);
        String[] v = STORY_VARIANTS.get(look);
        if (v != null && p != null && QuestManager.hasFlag(p, v[0])) return v[1];
        return look;
    }

    /** 대화 창이 「말하는 사람」으로 읽는 이름 (화면의 split 과 같은 셈 — ": " 앞 20자 안, 낱말 셋 이하, 문장 부호 없음). 없으면 null. */
    public static String speakerOf(String s) {
        if (s == null) return null;
        String t = s.trim();
        if (t.startsWith("▷") || t.startsWith("[")) return null;
        int c = t.indexOf(": ");
        if (c <= 0 || c > 20) return null;
        String head = t.substring(0, c);
        if (head.split(" ").length > 3 || head.matches(".*[.?!,\"'…].*")) return null;
        return head;
    }

    /**
     * 3.96.0 (FB-1 2단계): 대화 글에 나오는 말하는 사람(이 사람의 언어로 된 이름) → 모습 {이름, 모습}. 많아야 12.
     * 화면이 초상 · 만화 칸에 그 사람의 모습을 그린다 (모습이 없는 사람은 이름만).
     */
    public static List<String[]> speakerLooks(ServerPlayer p, java.util.Collection<String> lines) {
        java.util.LinkedHashSet<String> names = new java.util.LinkedHashSet<>();
        for (String l : lines) {
            if (l == null) continue;
            for (String one : l.split("\n")) {
                String n = speakerOf(one);
                if (n != null) names.add(n);
            }
        }
        if (names.isEmpty()) return List.of();
        Map<String, String> idx = nameIndex(p);
        List<String[]> out = new java.util.ArrayList<>();
        for (String n : names) {
            String look = idx.get(n);
            if (look != null && !look.isEmpty()) out.add(new String[]{n, look});
            if (out.size() >= 12) break;
        }
        return out;
    }

    /** 이 사람의 언어로 된 NPC 이름 → 모습 (모습이 있는 NPC 만, 한국어 이름도 함께). */
    static Map<String, String> nameIndex(ServerPlayer p) {
        Map<String, String> out = new LinkedHashMap<>();
        NpcLooks n = get();
        if (!n.enabled) return out;
        java.util.LinkedHashSet<String> keys = new java.util.LinkedHashSet<>();
        for (String k : n.looks.keySet()) if (!k.endsWith("*")) keys.add(k);
        for (String id : QuestManager.loaded().npcs.keySet()) keys.add("quest_" + id);
        Map<String, String> alias = new LinkedHashMap<>();
        for (String k : keys) {
            String look = lookForKey(p, k);
            if (look.isEmpty()) continue;
            String name = QuestManager.npcName(k);
            if (name == null || name.isEmpty() || name.equals(k)) continue;
            String shown = com.rtshop.story.StoryText.t(p, name);
            out.putIfAbsent(shown, look);
            out.putIfAbsent(name, look);
            for (String a : aliases(shown)) alias.putIfAbsent(a, look);
            for (String a : aliases(name)) alias.putIfAbsent(a, look);
        }
        for (Map.Entry<String, String> e : alias.entrySet()) out.putIfAbsent(e.getKey(), e.getValue());   // 온 이름이 먼저
        return out;
    }

    /**
     * 4.5.0: 대사 앞의 짧은 이름도 그 사람으로 — "조사대원 니코" 는 "니코: …", "수도회 장로 에르윈" 은 "장로 에르윈: …",
     * "Elder Erwin of the Order" 는 "Elder Erwin: …" (마지막 낱말 · 마지막 두 낱말 · 처음 두 낱말).
     */
    static List<String> aliases(String name) {
        String[] w = name.trim().split(" ");
        List<String> out = new java.util.ArrayList<>();
        if (w.length < 2) return out;
        out.add(w[w.length - 1]);
        if (w.length >= 3) {
            out.add(w[w.length - 2] + " " + w[w.length - 1]);
            out.add(w[0] + " " + w[1]);
        }
        out.removeIf(a -> a.length() < 2 || a.equals(name));
        return out;
    }

    /** 3.83: 이야기 인물(동행)의 모습을 찾는 열쇠 — 마을에서 상점 NPC 가 맡는 인물(오스카 · 브람)은 그 상점 NPC 의 모습을 따른다. */
    public static String personKey(String npcId) {
        String shop = com.rtshop.quest.QuestManager.STANDS_IN.get(npcId);
        return shop != null ? shop : "quest_" + npcId;
    }

    /** 3.77.0: 이야기 속에서 자리를 비운 NPC 에게 보내는 모습 — 화면은 그 NPC 를 그리지 않는다 (그 사람에게만). */
    public static final String ABSENT = "_absent";

    /** 이 사람에게 이 엔티티를 어떤 모습으로 보일지: 자리를 비웠으면 ABSENT (동행은 그 자리에 있는 그 사람이므로 제외). */
    public static String lookFor(ServerPlayer p, Entity e) {
        if (e instanceof com.rtshop.story.CompanionEntity c) return lookOf(personKey(c.npcId()));
        // 4.9.3: 마을 창밖에 서는 시든 사람 (WindowFigure — 투명한 갑옷 거치대) 도 종장의 그 사람 모습으로 (모습을 끈 화면에는 예전처럼 좀비 머리 · 가죽 옷)
        if (e.getTags().contains(com.rtshop.story.WindowFigure.TAG)) return lookOf(personKey(com.rtshop.story.WindowFigure.PERSON));
        String key = keyOf(e);
        if (key != null && com.rtshop.story.Dialogue.hiddenFor(p, key)) return ABSENT;
        String look = lookOf(key);
        String[] v = STORY_VARIANTS.get(look);
        if (v != null && QuestManager.hasFlag(p, v[0])) return v[1];
        return look;
    }

    /** 4.9.3: 막 나타난 엔티티의 모습을 1초 동기화를 기다리지 않고 곧장 보낸다 (창밖의 사람이 첫 순간에 좀비 머리로 보이지 않게). */
    public static void pushNow(ServerPlayer p, Entity e) {
        if (p == null || e == null || p instanceof FakePlayer || p.connection == null || !get().enabled) return;
        String look = lookFor(p, e);
        if (look == null || look.isEmpty()) return;
        SENT.computeIfAbsent(p.getUUID(), u -> new HashMap<>()).put(e.getId(), look);
        JsonObject add = new JsonObject();
        add.addProperty(Integer.toString(e.getId()), look);
        JsonObject o = new JsonObject();
        o.add("looks", add);
        ShopNet.CHANNEL.send(PacketDistributor.PLAYER.with(() -> p), new StoryPacket(StoryPacket.NPC_LOOKS, o.toString()));
    }

    /** 엔티티의 NPC 열쇠 (레이드 안내인 포함). NPC 가 아니면 null. */
    public static String keyOf(Entity e) {
        if (e.getTags().isEmpty()) return null;
        String k = QuestManager.npcKey(e);
        if (k == null && e.getTags().contains(com.rtshop.raid.Raid.GUIDE_TAG)) return RAID_GUIDE_KEY;
        return k;
    }

    /** 모습 파일이 jar 안에 있는가 (점검용). 네모 수를 돌려준다, 없으면 -1. */
    public static int quadsOf(String look) {
        try (java.io.InputStream in = NpcLooks.class.getResourceAsStream("/assets/rtshop/npc_looks/" + look + ".bin")) {
            if (in == null) return -1;
            byte[] h = in.readNBytes(9);
            if (h.length < 9 || h[0] != 'R' || h[1] != 'T' || h[2] != 'N' || h[3] != 'L') return -1;
            return ((h[5] & 0xFF) << 24) | ((h[6] & 0xFF) << 16) | ((h[7] & 0xFF) << 8) | (h[8] & 0xFF);
        } catch (Exception ex) {
            return -1;
        }
    }

    @SubscribeEvent
    public static void onTick(TickEvent.ServerTickEvent event) {
        try {
            onTick$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("NpcLooks.onTick", rtshop$t);
        }
    }

    private static void onTick$safe(TickEvent.ServerTickEvent event) {
        MinecraftServer server = event.getServer();
        if (event.phase != TickEvent.Phase.END || server == null || server.getTickCount() % 20 != 7) return;
        try {
            if (!get().enabled) return;
            for (ServerPlayer p : server.getPlayerList().getPlayers()) {
                if (p instanceof FakePlayer || p.connection == null) continue;
                Map<Integer, String> sent = SENT.computeIfAbsent(p.getUUID(), u -> new HashMap<>());
                if (sent.size() > 4000) sent.clear();
                JsonObject add = null;
                for (Entity e : p.level().getEntities(p, p.getBoundingBox().inflate(RANGE), x -> !x.getTags().isEmpty() || x instanceof com.rtshop.story.CompanionEntity)) {
                    // 3.71: 동행 NPC 도 그 이야기 인물의 모습으로 (열쇠 quest_<NPC ID>)
                    String look = lookFor(p, e);
                    String before = sent.get(e.getId());
                    if (look.equals(before) || (look.isEmpty() && !ABSENT.equals(before))) continue;
                    sent.put(e.getId(), look);
                    if (add == null) add = new JsonObject();
                    add.addProperty(Integer.toString(e.getId()), look);
                }
                if (add != null) {
                    JsonObject o = new JsonObject();
                    o.add("looks", add);
                    ServerPlayer to = p;
                    ShopNet.CHANNEL.send(PacketDistributor.PLAYER.with(() -> to), new StoryPacket(StoryPacket.NPC_LOOKS, o.toString()));
                }
            }
        } catch (Throwable t) {
            RtShop.LOGGER.debug("[rtshop] npc looks", t);
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        try {
            onLogout$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("NpcLooks.onLogout", rtshop$t);
        }
    }

    private static void onLogout$safe(PlayerEvent.PlayerLoggedOutEvent event) {
        SENT.remove(event.getEntity().getUUID());
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        try {
            onLogin$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("NpcLooks.onLogin", rtshop$t);
        }
    }

    private static void onLogin$safe(PlayerEvent.PlayerLoggedInEvent event) {
        SENT.remove(event.getEntity().getUUID());
        // 다시 들어온 화면은 앞서 받은 것을 잊었다: 처음부터 다시 알린다 (reset 표시와 함께)
        if (event.getEntity() instanceof ServerPlayer p && !(p instanceof FakePlayer) && p.connection != null) {
            JsonObject o = new JsonObject();
            o.addProperty("reset", true);
            ShopNet.CHANNEL.send(PacketDistributor.PLAYER.with(() -> p), new StoryPacket(StoryPacket.NPC_LOOKS, o.toString()));
        }
    }

    @SubscribeEvent
    public static void onCommands(RegisterCommandsEvent event) {
        try {
            onCommands$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("NpcLooks.onCommands", rtshop$t);
        }
    }

    private static void onCommands$safe(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("rtshop").then(Commands.literal("npclooks").requires(s -> s.hasPermission(2))
                .then(Commands.literal("reload").executes(ctx -> {
                    reload();
                    for (ServerPlayer p : ctx.getSource().getServer().getPlayerList().getPlayers()) {
                        JsonObject o = new JsonObject();
                        o.addProperty("reset", true);
                        ShopNet.CHANNEL.send(PacketDistributor.PLAYER.with(() -> p), new StoryPacket(StoryPacket.NPC_LOOKS, o.toString()));
                    }
                    ctx.getSource().sendSuccess(() -> Component.literal(com.rtshop.story.StoryText.pick(ctx.getSource(),
                            "NPC 외형 설정을 다시 읽었습니다 (config/rtshop/npc_looks.json).", "Reloaded the NPC looks (config/rtshop/npc_looks.json).")), false);
                    return 1;
                }))));
    }
}
