package com.rtshop.story;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.rtshop.RtShop;
import com.rtshop.party.Party;
import com.rtshop.quest.QuestDef;
import com.rtshop.quest.QuestManager;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.loading.FMLPaths;
import net.minecraftforge.registries.ForgeRegistries;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * 결계: 이야기를 따라오지 않은 사람은 아직 그 보스와 싸울 수 없다.
 *
 * <ul>
 * <li>보스를 부르는 블록(제단, 묘비, 봉인의 문…)을 누르면 막히고 이유가 나온다.</li>
 * <li>결계가 걸린 보스 근처에 가면 밀려나고, 서로 피해를 줄 수 없다.</li>
 * <li>결계는 그 표식(flag)을 주는 퀘스트가 실제로 있을 때만 켜진다. 이야기 퀘스트를 지운 서버에서는 저절로 꺼진다.</li>
 * <li>표식을 가진 파티원이 가까이 있으면 함께 들어갈 수 있다 (partyCarry).</li>
 * </ul>
 * config/rtshop/seals.json
 */
@Mod.EventBusSubscriber(modid = RtShop.MODID)
public final class StorySeals {
    private StorySeals() {
    }

    public static final class Seal {
        public String id = "";
        /** 이 표식이 있어야 결계를 지나간다. */
        public String flag = "";
        /** 막혔을 때 보여 줄 말. */
        public String message = "";
        public final List<String> bosses = new ArrayList<>();
        public final List<String> blocks = new ArrayList<>();
        /** 이 구조물(ID 또는 #태그) 안으로는 표식이 없으면 들어갈 수 없다 (구조물 전체 범위). */
        public final List<String> structures = new ArrayList<>();
        public int radius = 20;
        /** 파일에 structures 칸이 있었는가 (없으면 새 기본값을 넣는다) */
        transient boolean hadStructures = true;
        /** true 면 표식을 주는 퀘스트가 없어도 늘 켜져 있다. */
        public boolean always;
        /**
         * 3.92.1 (R-1, 사용자 12-01 "진행에 묶기"): 표식 대신 퀘스트로 여는 결계 — 이 보스를 잡으라는(KILL) 또는 이 차원으로 가라는(DIMENSION) 퀘스트를
         * 받았거나 끝낸 사람이 지나간다. 1장의 바닐라 보스(위더 · 워든)와 엔드에 쓴다. 바닐라 차원에서만 따진다 (나선 비경 · 레이드의 같은 몹은 건드리지 않는다).
         */
        public boolean byQuest;
        /** true 면 지나갈 수 있는 사람이 곁(64칸)에 없을 때 이 보스는 세계에 나타나지 못한다 (위더 소환 · 워든의 등장). */
        public boolean noSummon;
        /** 이 차원(예: minecraft:the_end)으로는 지나갈 수 있는 사람만 건너간다. */
        public String dimension = "";
        /** 3.92.2: byQuest 결계를 여는 걸음을 직접 적는다 (목표에서 찾은 것에 더해 — 모드팩에서는 그 장소로 보내는 목표가 없는 바다 신전처럼). */
        public final List<String> openBy = new ArrayList<>();

        JsonObject toJson() {
            JsonObject o = new JsonObject();
            o.addProperty("flag", flag);
            o.addProperty("message", message);
            JsonArray b = new JsonArray();
            bosses.forEach(b::add);
            o.add("bosses", b);
            JsonArray k = new JsonArray();
            blocks.forEach(k::add);
            o.add("blocks", k);
            if (!structures.isEmpty()) {
                JsonArray st = new JsonArray();
                structures.forEach(st::add);
                o.add("structures", st);
            }
            o.addProperty("radius", radius);
            if (always) o.addProperty("always", true);
            if (byQuest) o.addProperty("byQuest", true);
            if (noSummon) o.addProperty("noSummon", true);
            if (!dimension.isEmpty()) o.addProperty("dimension", dimension);
            if (!openBy.isEmpty()) {
                JsonArray ob = new JsonArray();
                openBy.forEach(ob::add);
                o.add("openBy", ob);
            }
            return o;
        }

        static Seal parse(String id, JsonObject o) {
            Seal s = new Seal();
            s.id = id;
            if (o.has("flag")) s.flag = o.get("flag").getAsString();
            if (o.has("message")) s.message = o.get("message").getAsString();
            if (o.has("bosses")) for (JsonElement e : o.getAsJsonArray("bosses")) s.bosses.add(e.getAsString());
            if (o.has("blocks")) for (JsonElement e : o.getAsJsonArray("blocks")) s.blocks.add(e.getAsString());
            if (o.has("structures")) for (JsonElement e : o.getAsJsonArray("structures")) s.structures.add(e.getAsString());
            s.hadStructures = o.has("structures");
            if (o.has("radius")) s.radius = Math.max(4, o.get("radius").getAsInt());
            if (o.has("always")) s.always = o.get("always").getAsBoolean();
            if (o.has("byQuest")) s.byQuest = o.get("byQuest").getAsBoolean();
            if (o.has("noSummon")) s.noSummon = o.get("noSummon").getAsBoolean();
            if (o.has("dimension")) s.dimension = o.get("dimension").getAsString().trim();
            if (o.has("openBy")) for (JsonElement e : o.getAsJsonArray("openBy")) s.openBy.add(e.getAsString());
            return s;
        }
    }

    public boolean enabled = true;
    /** 이야기 퀘스트 보상으로만 얻는 물건: 조합법을 막는다 (봉인을 가리키는 대격변의 눈들). 그 물건을 주는 퀘스트가 있을 때만. */
    public final List<String> rewardOnly = new ArrayList<>(List.of(
            "cataclysm:monstrous_eye", "cataclysm:desert_eye", "cataclysm:mech_eye", "cataclysm:abyss_eye",
            "cataclysm:void_eye", "cataclysm:cursed_eye", "cataclysm:flame_eye", "cataclysm:storm_eye"));
    public boolean partyCarry = true;
    public int carryRadius = 48;
    public final Map<String, Seal> seals = new LinkedHashMap<>();
    /** 몹 ID / 블록 ID -> 결계 */
    private final Map<String, Seal> byBoss = new HashMap<>();
    private final Map<String, Seal> byBlock = new HashMap<>();

    private static StorySeals current;
    /** 점검용: true 면 퀘스트가 없어도 모든 결계를 켠다. */
    public static boolean forceActiveForTest;
    /** 점검용: 접속자 목록에 없는 가짜 플레이어도 파티원으로 찾는다. */
    public static final Map<UUID, ServerPlayer> TEST_PLAYERS = new HashMap<>();

    public static synchronized StorySeals get() {
        if (current == null) current = load();
        return current;
    }

    public static synchronized void reload() {
        current = load();
    }

    private static Seal seal(String flag, String message, int radius, String[] bosses, String... blocks) {
        Seal s = new Seal();
        s.flag = flag;
        s.message = message;
        s.radius = radius;
        s.bosses.addAll(List.of(bosses));
        s.blocks.addAll(List.of(blocks));
        return s;
    }

    private static String[] b(String... ids) {
        return ids;
    }

    private static final String BR = "block_factorys_bosses:", FD = "fdbosses:";
    /** 3.92.0: {이름, 표식, 막혔을 때의 말, 보스(쉼표로), 구조물} — 세피라 보스는 눈을 바치는 소환 자리(…_boss_spawner)도 함께 막는다. */
    public static final String[][] SEALS_392 = {
            {"helvar", "seal_helvar", "투기장의 문이 열리지 않는다. 문을 지키는 이의 이름을 아직 모른다.", BR + "underworld_knight", BR + "underworld_arena"},
            {"sirok", "seal_sirok", "모래가 발밑에서 흘러내려 굴이 닫힌다. 이 길이 어디로 이어졌는지 아직 모른다.", BR + "sandworm", BR + "sandworm_nest"},
            {"skor", "seal_skor", "눈보라가 은신처를 감춘다. 누가 이 추위를 지키는지 아직 모른다.", BR + "yeti", BR + "yeti_hideout"},
            {"ashlord", "seal_ashlord", "탑의 불길이 계단을 막는다. 아직 오를 때가 아니다.", BR + "infernal_dragon", BR + "dragon_tower"},
            {"nerakyss", "seal_nerakyss", "얼음 밑의 그림자가 배를 밀어낸다. 선장이 그린 것을 아직 보지 못했다.", BR + "kraken", BR + "kraken_ship"},
            {"chesed", "seal_chesed", "암맥이 웅웅거리며 길을 닫는다. 이 돌이 무엇을 받지 못했는지 아직 모른다.", FD + "chesed," + FD + "chesed_boss_spawner", FD + "chesed_arena"},
            {"malkuth", "seal_malkuth", "가라앉은 성채의 문이 꿈쩍도 하지 않는다. 왕을 깨울 때가 아직 아니다.", FD + "malkuth," + FD + "malkuth_boss_spawner", FD + "malkuth_arena"},
            {"geburah", "seal_geburah", "저울의 섬이 당신을 달아 보지 않는다. 법정에 설 차례가 아직 아니다.", FD + "geburah," + FD + "geburah_boss_spawner", FD + "geburah_arena"}};

    /** 3.92.2 (G-1): {이름, 구조물, 막혔을 때의 말, 여는 걸음} — 사용자가 고른 큰 던전 (지옥 요새는 지옥 차원과 함께 열린다: 지옥의 첫 걸음 1_14 가 블레이즈 막대를 요구한다). */
    public static final String[][] PLACES_3922 = {
            {"ancient_city", "minecraft:ancient_city", "어둠이 발을 붙든다. 깊은 도시가 아직 당신을 들이지 않는다.", "story_1_31"},
            {"stronghold", "minecraft:stronghold", "돌문이 닫혀 있다. 이 서가에 들어설 때가 아직 아니다.", "story_1_36"},
            // 바다 신전: 모드팩에서는 그리로 보내는 목표가 없다(세피라 모드가 없을 때의 대체 장소일 뿐) — 2장의 「가라앉은 성채」 걸음(2_24j)으로 연다
            {"monument", "minecraft:monument", "물길이 당신을 밀어낸다. 가라앉은 신전에 들어설 때가 아직 아니다.", "story_2_24j"}};

    public static Map<String, Seal> defaults() {
        Map<String, Seal> m = new LinkedHashMap<>();
        // 2장: 모우지의 몹
        Seal s_wroughtnaut = seal("seal_wroughtnaut", "녹슨 문 앞에 보이지 않는 벽이 있다. 수도회의 기록관이 먼저 할 이야기가 있다고 했다.", 20,
                b("mowziesmobs:ferrous_wroughtnaut"));
        s_wroughtnaut.structures.add("mowziesmobs:wrought_chamber");
        m.put("wroughtnaut", s_wroughtnaut);
        Seal s_frostmaw = seal("seal_frostmaw", "눈보라가 길을 막는다. 거인이 품은 것이 무엇인지 아직 모른다.", 28, b("mowziesmobs:frostmaw"));
        s_frostmaw.structures.add("mowziesmobs:frostmaw_spawn");
        m.put("frostmaw", s_frostmaw);
        Seal s_umvuthi = seal("seal_umvuthi", "태양 가면의 부족이 이방인을 들이지 않는다. 탐험대장의 소개장이 필요하다.", 24, b("mowziesmobs:umvuthi"));
        s_umvuthi.structures.add("mowziesmobs:umvuthana_grove");
        m.put("umvuthi", s_umvuthi);
        Seal s_sculptor = seal("seal_sculptor", "산꼭대기의 바람이 등을 떠민다. 아직 오를 때가 아니다.", 24, b("mowziesmobs:sculptor"));
        s_sculptor.structures.add("mowziesmobs:monastery");
        m.put("sculptor", s_sculptor);
        // 3장: 아쿠아미라이
        Seal s_cornelia = seal("seal_cornelia", "얼음 위의 유령선이 안개 속으로 물러난다. 선장의 이름을 아직 모른다.", 28, b("aquamirae:captain_cornelia"));
        s_cornelia.structures.add("aquamirae:ship");
        m.put("cornelia", s_cornelia);
        m.put("maze_mother", seal("seal_maze_mother", "물 밑의 미로가 닫혀 있다.", 24, b("aquamirae:maze_mother")));
        // 4장: 대격변 — 일곱 봉인
        Seal s_netherite_monstrosity = seal("seal_monstrosity", "대장간의 불이 꺼져 있다. 봉인의 순서를 지켜야 한다.", 28,
                b("cataclysm:netherite_monstrosity"));
        s_netherite_monstrosity.structures.add("cataclysm:soul_black_smith");
        m.put("netherite_monstrosity", s_netherite_monstrosity);
        Seal s_ender_guardian = seal("seal_ender_guardian", "공허의 제단이 응답하지 않는다. 봉인의 순서를 지켜야 한다.", 28,
                b("cataclysm:ender_guardian"), "cataclysm:altar_of_void");
        s_ender_guardian.structures.add("cataclysm:ruined_citadel");
        m.put("ender_guardian", s_ender_guardian);
        Seal s_harbinger = seal("seal_harbinger", "기계의 심장이 잠들어 있다. 봉인의 순서를 지켜야 한다.", 28, b("cataclysm:the_harbinger"));
        s_harbinger.structures.add("cataclysm:ancient_factory");
        m.put("harbinger", s_harbinger);
        Seal s_leviathan = seal("seal_leviathan", "심연의 제단이 차갑다. 봉인의 순서를 지켜야 한다.", 32,
                b("cataclysm:the_leviathan"), "cataclysm:altar_of_abyss");
        s_leviathan.structures.add("cataclysm:sunken_city");
        m.put("leviathan", s_leviathan);
        Seal s_ancient_remnant = seal("seal_remnant", "봉인의 문이 꿈쩍도 하지 않는다. 봉인의 순서를 지켜야 한다.", 28,
                b("cataclysm:ancient_remnant"), "cataclysm:door_of_seal", "cataclysm:door_of_seal_part");
        s_ancient_remnant.structures.add("cataclysm:cursed_pyramid");
        m.put("ancient_remnant", s_ancient_remnant);
        Seal s_maledictus = seal("seal_maledictus", "저주받은 묘비가 침묵한다. 봉인의 순서를 지켜야 한다.", 28,
                b("cataclysm:maledictus"), "cataclysm:cursed_tombstone");
        s_maledictus.structures.add("cataclysm:frosted_prison");
        m.put("maledictus", s_maledictus);
        Seal s_ignis = seal("seal_ignis", "불의 제단이 당신을 밀어낸다. 여섯 눈이 감기기 전에는 이 문이 열리지 않는다.", 32,
                b("cataclysm:ignis"), "cataclysm:altar_of_fire");
        s_ignis.structures.add("cataclysm:burning_arena");
        m.put("ignis", s_ignis);
        // 3.92.0 (B-1): 2 · 3장의 Bosses'Rise 다섯 보스와 세피라 세 보스 — 그 자리를 처음 찾아가는 걸음을 끝내면 표식을 얻는다
        for (String[] r : SEALS_392) {
            Seal s = seal(r[1], r[2], 20, r[3].split(","));
            s.structures.add(r[4]);
            m.put(r[0], s);
        }
        // 3.92.1 (R-1, 사용자 12-01 "진행에 묶기"): 1장의 바닐라 보스 — 표식이 아니라 그 걸음(퀘스트)을 받았는가로 연다
        Seal wither = seal("", "영혼 모래가 잠잠하다. 검은 별을 부를 때가 아직 아니다.", 24, b("minecraft:wither"));
        wither.byQuest = true;
        wither.noSummon = true;
        m.put("wither", wither);
        Seal warden = seal("", "깊은 곳이 조용하다. 아직 아무도 그 이름을 부르지 않았다.", 24, b("minecraft:warden", "ydtwo:twisted_warden"));
        warden.byQuest = true;
        warden.noSummon = true;
        m.put("warden", warden);
        Seal end = seal("", "포탈이 당신을 받아들이지 않는다. 아직 저편으로 건널 때가 아니다.", 20, b());
        end.byQuest = true;
        end.dimension = "minecraft:the_end";
        m.put("end", end);
        // 3.92.2 (G-1, 사용자 12-01 10:04 "네더, 엔드, 고대 도시 등은 관련 퀘스트를 받아야만 진입"): 지옥 차원과 큰 던전 — 그리로 보내는 걸음을 받아야 들어간다
        Seal nether = seal("", "포탈이 차갑다. 아직 불의 바다로 내려갈 때가 아니다.", 20, b());
        nether.byQuest = true;
        nether.dimension = "minecraft:the_nether";
        nether.openBy.add("story_1_14");
        m.put("nether", nether);
        for (String[] r : PLACES_3922) {
            Seal ps = seal("", r[2], 20, b());
            ps.byQuest = true;
            ps.structures.add(r[1]);
            ps.openBy.add(r[3]);
            m.put(r[0], ps);
        }
        // 숨은 보스
        Seal s_scylla = seal("seal_scylla", "폭풍이 당신을 알아보지 못한다. 지워진 이름을 먼저 찾아야 한다.", 32, b("cataclysm:scylla"));
        s_scylla.structures.add("cataclysm:acropolis");
        m.put("scylla", s_scylla);
        Seal ill = seal("seal_illusioner", "저택이 보랏빛 안개에 싸여 있다. 거울이 당신의 얼굴을 비추지 않는다. 연대기의 빈 쪽을 먼저 찾아야 한다.", 24, b("illusioner:illusioner"));
        ill.structures.add("minecraft:mansion");
        m.put("illusioner", ill);
        return m;
    }

    private static Path file() {
        return FMLPaths.CONFIGDIR.get().resolve("rtshop").resolve("seals.json");
    }

    private static StorySeals load() {
        StorySeals c = new StorySeals();
        Path f = file();
        boolean write = false;
        try {
            if (Files.exists(f)) {
                JsonObject o = JsonParser.parseString(Files.readString(f, StandardCharsets.UTF_8)).getAsJsonObject();
                if (o.has("enabled")) c.enabled = o.get("enabled").getAsBoolean();
                if (o.has("partyCarry")) c.partyCarry = o.get("partyCarry").getAsBoolean();
                if (o.has("rewardOnly")) {
                    c.rewardOnly.clear();
                    for (JsonElement e : o.getAsJsonArray("rewardOnly")) c.rewardOnly.add(e.getAsString());
                } else {
                    write = true;
                }
                if (o.has("carryRadius")) c.carryRadius = Math.max(8, o.get("carryRadius").getAsInt());
                if (o.has("seals")) {
                    for (Map.Entry<String, JsonElement> e : o.getAsJsonObject("seals").entrySet()) {
                        if (e.getValue().isJsonObject()) c.seals.put(e.getKey(), Seal.parse(e.getKey(), e.getValue().getAsJsonObject()));
                    }
                }
            } else {
                write = true;
            }
            for (Map.Entry<String, Seal> e : defaults().entrySet()) {
                if (!c.seals.containsKey(e.getKey())) {
                    e.getValue().id = e.getKey();
                    c.seals.put(e.getKey(), e.getValue());
                    write = true;
                } else if (!c.seals.get(e.getKey()).hadStructures && !e.getValue().structures.isEmpty()) {
                    // 예전 파일: 구조물 결계(예: 환술사의 저택)를 새로 넣는다
                    Seal old = c.seals.get(e.getKey());
                    old.structures.addAll(e.getValue().structures);
                    old.hadStructures = true;
                    write = true;
                }
            }
            if (write) {
                Files.createDirectories(f.getParent());
                Files.writeString(f, new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create().toJson(c.toJson()), StandardCharsets.UTF_8);
            }
        } catch (Exception ex) {
            RtShop.LOGGER.warn("[rtshop] seals.json 을 읽지 못했습니다: {}", ex.toString());
            if (c.seals.isEmpty()) {
                defaults().forEach((k, v) -> {
                    v.id = k;
                    c.seals.put(k, v);
                });
            }
        }
        for (Seal s : c.seals.values()) {
            for (String id : s.bosses) c.byBoss.put(id, s);
            for (String id : s.blocks) c.byBlock.put(id, s);
        }
        return c;
    }

    JsonObject toJson() {
        JsonObject o = new JsonObject();
        o.addProperty("_help", "결계: flag 표식이 없는 사람은 bosses 의 보스에게 다가가거나 blocks 의 블록(보스 소환)을 쓸 수 없다. "
                + "그 표식을 주는 퀘스트가 있을 때만 켜진다 (always: true 면 늘). rewardOnly: 퀘스트 보상으로만 얻게 조합법을 막을 물건 (그 물건을 주는 퀘스트가 있을 때만). partyCarry: 표식을 가진 파티원이 carryRadius 안에 있으면 함께 지나간다. 저장한 뒤 /rtshop reload");
        o.addProperty("enabled", enabled);
        JsonArray ro = new JsonArray();
        rewardOnly.forEach(ro::add);
        o.add("rewardOnly", ro);
        o.addProperty("partyCarry", partyCarry);
        o.addProperty("carryRadius", carryRadius);
        JsonObject s = new JsonObject();
        for (Map.Entry<String, Seal> e : seals.entrySet()) s.add(e.getKey(), e.getValue().toJson());
        o.add("seals", s);
        return o;
    }

    // ------------------------------------------------------------------ 판단

    /** 이 표식을 주는 퀘스트가 있는가 (없으면 결계는 꺼져 있다). */
    public static boolean grantedByAnyQuest(String flag) {
        for (QuestDef q : QuestManager.loaded().quests.values()) {
            if (q.rewardFlags.contains(flag)) return true;
            for (QuestDef.Choice ch : q.choices) {
                if (ch.flags.contains(flag)) return true;
            }
        }
        return false;
    }

    /** 이 물건의 조합법을 막는가: rewardOnly 에 있고, 그 물건을 보상으로 주는 퀘스트가 있을 때 (스킬라의 폭풍의 눈처럼 아직 퀘스트가 없으면 막지 않는다). */
    public static boolean recipeLocked(String itemId) {
        StorySeals c = get();
        if (!c.enabled || !c.rewardOnly.contains(itemId)) return false;
        if (ScyllaClues.grantsItem(itemId)) return true; // 스킬라 단서를 다 모으면 주는 폭풍의 눈
        for (QuestDef q : QuestManager.loaded().quests.values()) {
            for (QuestDef.ItemReward r : q.rewardItems) if (r.item.equals(itemId)) return true;
        }
        return false;
    }

    public static boolean active(Seal s) {
        if (s.byQuest) return get().enabled && (forceActiveForTest || !questsOf(s).isEmpty());
        return get().enabled && !s.flag.isEmpty() && (s.always || forceActiveForTest || grantedByAnyQuest(s.flag) || ScyllaClues.grantsFlag(s.flag));
    }

    private static final Map<Seal, List<String>> QUESTS_OF = new java.util.concurrent.ConcurrentHashMap<>();
    private static volatile Object questsOfFor;

    /** byQuest 결계를 여는 퀘스트: 그 보스를 잡으라는(KILL) · 그 차원으로 가라는(DIMENSION) · 그 구조물로 가라는(STRUCTURE, @자리) 걸음. 퀘스트를 다시 읽으면 다시 센다. */
    public static List<String> questsOf(Seal s) {
        Object now = QuestManager.loaded();
        if (questsOfFor != now) {
            QUESTS_OF.clear();
            questsOfFor = now;
        }
        return QUESTS_OF.computeIfAbsent(s, k -> {
            List<String> out = new ArrayList<>();
            for (String id : k.openBy) if (QuestManager.loaded().quests.containsKey(id)) out.add(id);
            for (com.rtshop.quest.QuestDef q : QuestManager.loaded().quests.values()) {
                if (out.contains(q.id)) continue;
                for (com.rtshop.quest.QuestDef.Objective ob : q.objectives) {
                    if (ob.type == com.rtshop.quest.QuestDef.Type.KILL && k.bosses.contains(ob.target)
                            || ob.type == com.rtshop.quest.QuestDef.Type.DIMENSION && !k.dimension.isEmpty() && k.dimension.equals(ob.target)
                            || ob.type == com.rtshop.quest.QuestDef.Type.STRUCTURE && k.structures.contains(ob.target)
                            || !ob.at.isEmpty() && k.structures.contains(ob.at)) {   // 3.92.2: 그 구조물로 가라는 · 그 자리에서 할 일이 있는 걸음
                        out.add(q.id);
                        break;
                    }
                }
            }
            return out;
        });
    }

    /** 이 사람이 byQuest 결계를 여는 걸음을 받았거나 끝냈는가. */
    public static boolean walked(ServerPlayer p, Seal s) {
        for (String id : questsOf(s)) if (QuestManager.isActive(p, id) || QuestManager.isCompleted(p, id)) return true;
        return false;
    }

    private static boolean has(ServerPlayer p, Seal s) {
        return s.byQuest ? walked(p, s) : QuestManager.hasFlag(p, s.flag);
    }

    private static boolean vanillaWorld(net.minecraft.world.level.Level level) {
        return "minecraft".equals(level.dimension().location().getNamespace());
    }

    /** 이 사람이 결계를 지나갈 수 있는가. */
    public static boolean passes(ServerPlayer p, Seal s) {
        if (!active(s) || p.isCreative() || p.isSpectator() || p instanceof FakePlayer && !forceActiveForTest) return true;
        if (com.rtshop.raid.Raid.inArena(p)) return true; // 주간 레이드는 레이드 조건으로 따로 막는다
        if (s.byQuest && !vanillaWorld(p.level())) return true;   // 나선 비경 · 다른 모드의 차원에 나오는 같은 몹은 이야기와 상관없다
        if (has(p, s)) return true;
        StorySeals c = get();
        if (c.partyCarry) {
            Party.Group g = Party.of(p.server, p.getUUID());
            if (g != null) {
                List<ServerPlayer> members = new ArrayList<>(Party.online(p.server, g));
                for (UUID u : g.members) if (TEST_PLAYERS.containsKey(u)) members.add(TEST_PLAYERS.get(u));
                for (ServerPlayer m : members) {
                    if (m != p && m.level() == p.level() && m.distanceTo(p) <= c.carryRadius && has(m, s)) return true;
                }
            }
        }
        return false;
    }

    /** 결계가 걸린(=이야기) 보스가 결계 반경 안에 살아 있는가 (사망 때 Gold 손실을 막는다). */
    public static boolean nearStoryBoss(ServerPlayer p) {
        StorySeals c = get();
        if (!c.enabled || c.byBoss.isEmpty()) return false;
        for (LivingEntity e : p.level().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(48),
                e -> e.isAlive() && c.byBoss.containsKey(BossIntros.id(e)))) {
            Seal s = c.byBoss.get(BossIntros.id(e));
            if (e.distanceTo(p) <= Math.max(32, s.radius + 16)) return true;
        }
        return false;
    }

    /** 점검용: 결계 하나를 잠깐 넣는다 / 뺀다. */
    public static void putForTest(Seal s) {
        StorySeals c = get();
        c.seals.put(s.id, s);
        for (String id : s.bosses) c.byBoss.put(id, s);
        for (String id : s.blocks) c.byBlock.put(id, s);
    }

    public static void removeForTest(String id) {
        StorySeals c = get();
        Seal s = c.seals.remove(id);
        if (s == null) return;
        c.byBoss.values().removeIf(x -> x == s);
        c.byBlock.values().removeIf(x -> x == s);
    }

    public static Seal ofBoss(LivingEntity e) {
        return get().byBoss.get(BossIntros.id(e));
    }

    public static Seal ofBlock(String blockId) {
        return get().byBlock.get(blockId);
    }

    private static final Map<UUID, Long> LAST_MSG = new HashMap<>();

    private static void tell(ServerPlayer p, Seal s) {
        long now = p.server.getTickCount();
        Long last = LAST_MSG.get(p.getUUID());
        if (last != null && now - last < 60) return;
        LAST_MSG.put(p.getUUID(), now);
        com.rtshop.notice.Notice.send(p, Component.literal("✦ " + StoryText.t(p, s.message)).withStyle(ChatFormatting.LIGHT_PURPLE), true);
        p.level().playSound(null, p.blockPosition(), SoundEvents.RESPAWN_ANCHOR_DEPLETE.get(), SoundSource.PLAYERS, 0.6F, 1.4F);
    }

    /** 결계 밖으로 민다. */
    public static void pushAway(ServerPlayer p, Vec3 from, Seal s) {
        Vec3 d = p.position().subtract(from);
        d = new Vec3(d.x, 0, d.z);
        if (d.lengthSqr() < 1e-4) d = new Vec3(1, 0, 0);
        d = d.normalize().scale(1.4);
        p.setDeltaMovement(d.x, 0.45, d.z);
        p.hurtMarked = true;
        if (p.connection != null) p.connection.send(new ClientboundSetEntityMotionPacket(p));
        tell(p, s);
    }

    // ------------------------------------------------------------------ 이벤트

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onUseBlock(PlayerInteractEvent.RightClickBlock event) {
        try {
            onUseBlock$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("StorySeals.onUseBlock", rtshop$t);
        }
    }

    private static void onUseBlock$safe(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer p)) return;
        String id = String.valueOf(ForgeRegistries.BLOCKS.getKey(event.getLevel().getBlockState(event.getPos()).getBlock()));
        Seal s = ofBlock(id);
        if (s == null || passes(p, s)) return;
        event.setCanceled(true);
        tell(p, s);
    }

    /** 3.92.0: 결계가 걸린 것(보스 · 눈을 바치는 소환 자리)을 표식 없이 누르거나 때릴 수 없다 (살아 있는 몹이 아닌 소환 자리는 onAttack 이 보지 못한다). */
    public static Seal ofEntity(net.minecraft.world.entity.Entity e) {
        if (e == null) return null;
        net.minecraft.resources.ResourceLocation id = ForgeRegistries.ENTITY_TYPES.getKey(e.getType());
        return id == null ? null : get().byBoss.get(id.toString());
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onUseEntity(PlayerInteractEvent.EntityInteract event) {
        try {
            onUseEntity$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("StorySeals.onUseEntity", rtshop$t);
        }
    }

    private static void onUseEntity$safe(PlayerInteractEvent.EntityInteract event) {
        if (!(event.getEntity() instanceof ServerPlayer p)) return;
        Seal s = ofEntity(event.getTarget());
        if (s == null || passes(p, s)) return;
        event.setCanceled(true);
        event.setCancellationResult(net.minecraft.world.InteractionResult.FAIL);
        tell(p, s);
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onUseEntityAt(PlayerInteractEvent.EntityInteractSpecific event) {
        try {
            onUseEntityAt$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("StorySeals.onUseEntityAt", rtshop$t);
        }
    }

    private static void onUseEntityAt$safe(PlayerInteractEvent.EntityInteractSpecific event) {
        if (!(event.getEntity() instanceof ServerPlayer p)) return;
        Seal s = ofEntity(event.getTarget());
        if (s == null || passes(p, s)) return;
        event.setCanceled(true);
        event.setCancellationResult(net.minecraft.world.InteractionResult.FAIL);
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onHitEntity(net.minecraftforge.event.entity.player.AttackEntityEvent event) {
        try {
            onHitEntity$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("StorySeals.onHitEntity", rtshop$t);
        }
    }

    private static void onHitEntity$safe(net.minecraftforge.event.entity.player.AttackEntityEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || event.getTarget() instanceof LivingEntity) return;   // 살아 있는 몹은 onAttack 이 본다
        Seal s = ofEntity(event.getTarget());
        if (s == null || passes(p, s) || com.rtshop.raid.Raid.inArena(event.getTarget())) return;
        event.setCanceled(true);
        tell(p, s);
    }

    /** 점검용: noSummon 으로 막은 수 · 차원 문에서 돌려보낸 수. */
    public static int summonBlockedForTest, gateBlockedForTest;

    /**
     * 3.92.1 (R-1): noSummon 결계의 보스(위더 · 워든)는 지나갈 수 있는 사람이 곁에 없으면 세계에 나타나지 못한다.
     * 곁(64칸)에 사람이 아예 없으면 건드리지 않는다 (사람이 부른 것이 아니다). RT Shop 이 세운 것(rtshop 태그) · 주간 레이드 · 바닐라 차원 밖은 그대로.
     */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onSummon(net.minecraftforge.event.entity.EntityJoinLevelEvent event) {
        try {
            onSummon$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("StorySeals.onSummon", rtshop$t);
        }
    }

    private static void onSummon$safe(net.minecraftforge.event.entity.EntityJoinLevelEvent event) {
        try {
            if (event.loadedFromDisk() || !(event.getLevel() instanceof ServerLevel level) || !(event.getEntity() instanceof LivingEntity e)) return;
            Seal s = ofEntity(e);
            if (s == null || !s.noSummon || !active(s) || !vanillaWorld(level) || com.rtshop.raid.Raid.inArena(e)) return;
            for (String t : e.getTags()) if (t.startsWith("rtshop")) return;
            List<ServerPlayer> near = level.getPlayers(p -> !p.isSpectator() && p.distanceToSqr(e) < 64 * 64);
            if (near.isEmpty()) return;
            for (ServerPlayer p : near) if (passes(p, s)) return;
            event.setCanceled(true);
            summonBlockedForTest++;
            for (ServerPlayer p : near) tell(p, s);
        } catch (Throwable ignored) {
        }
    }

    /** 3.92.1 (R-1): dimension 결계 — 그 차원으로는 지나갈 수 있는 사람만 건너간다 (엔드: 그리로 가라는 걸음을 받기 전에는 포탈이 받아 주지 않는다). */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onTravel(net.minecraftforge.event.entity.EntityTravelToDimensionEvent event) {
        try {
            onTravel$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("StorySeals.onTravel", rtshop$t);
        }
    }

    private static void onTravel$safe(net.minecraftforge.event.entity.EntityTravelToDimensionEvent event) {
        try {
            if (!(event.getEntity() instanceof ServerPlayer p)) return;
            String to = event.getDimension().location().toString();
            for (Seal s : get().seals.values()) {
                if (s.dimension.isEmpty() || !s.dimension.equals(to) || passes(p, s)) continue;
                event.setCanceled(true);
                gateBlockedForTest++;
                tell(p, s);
                return;
            }
        } catch (Throwable ignored) {
        }
    }

    /** 결계가 걸린 보스와 아직 그럴 자격이 없는 사람은 서로 다치지 않는다. */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onAttack(LivingAttackEvent event) {
        try {
            onAttack$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("StorySeals.onAttack", rtshop$t);
        }
    }

    private static void onAttack$safe(LivingAttackEvent event) {
        LivingEntity victim = event.getEntity();
        MinecraftServer server = victim.getServer();
        if (server == null) return;
        if (victim instanceof ServerPlayer p && event.getSource().getEntity() instanceof LivingEntity boss) {
            Seal s = ofBoss(boss);
            if (s != null && !passes(p, s)) {
                event.setCanceled(true);
                if (ledTo(p, s)) tell(p, s);   // 3.92.0: 퀘스트가 그 자리로 보낸 사람은 밀어내지 않는다 (서로 다치지 않는 것은 그대로)
                else pushAway(p, boss.position(), s);
            }
            return;
        }
        Seal s = ofBoss(victim);
        if (s == null || com.rtshop.raid.Raid.inArena(victim)) return;
        ServerPlayer attacker = com.rtshop.pvp.Pvp.attackerOf(event.getSource(), server);
        if (attacker != null && !passes(attacker, s)) {
            event.setCanceled(true);
            tell(attacker, s);
        }
    }

    @SubscribeEvent
    public static void onTick(TickEvent.ServerTickEvent event) {
        try {
            onTick$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("StorySeals.onTick", rtshop$t);
        }
    }

    private static void onTick$safe(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        MinecraftServer server = event.getServer();
        if (server.getTickCount() % 10 != 3) return;
        StorySeals c = get();
        if (!c.enabled) return;
        if (server.getTickCount() % 20 == 3) structureTick(server, c);
        if (c.byBoss.isEmpty()) return;
        Set<String> live = new HashSet<>();
        for (Seal s : c.seals.values()) if (!s.bosses.isEmpty() && active(s)) live.addAll(s.bosses);
        if (live.isEmpty()) return;
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (p.isCreative() || p.isSpectator()) continue;
            ServerLevel level = p.serverLevel();
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(40),
                    e -> e.isAlive() && live.contains(BossIntros.id(e)))) {
                Seal s = c.byBoss.get(BossIntros.id(e));
                if (s != null && e.distanceTo(p) < s.radius && !passes(p, s) && !ledTo(p, s)) {
                    pushAway(p, e.position(), s);
                    break;
                }
            }
        }
    }

    /**
     * 3.92.0: 지금 퀘스트가 이 결계의 구조물로 보냈는가 (그 자리를 처음 찾아가 살펴보는 걸음). 그런 사람은 구조물에서도 보스 곁에서도 밀어내지 않는다 —
     * 보스가 그 자리에 서 있는 건축물(Bosses'Rise 등)에서 살펴볼 것에 다가가지 못하면 걸음을 끝낼 수 없다. 보스와 서로 다치지 않는 것은 그대로다.
     */
    public static boolean ledTo(ServerPlayer p, Seal s) {
        for (String st : s.structures) if (QuestManager.questLeadsTo(p, st)) return true;
        return false;
    }

    /** 이 사람이 지금 들어가면 안 되는 결계 구조물 안에 서 있으면 그 결계 (지나갈 수 있거나, 퀘스트가 그 자리로 보냈으면 null). */
    public static Seal blockedHere(ServerPlayer p) {
        if (p.isCreative() || p.isSpectator()) return null;
        try {
            if (p.serverLevel().getChunk(p.blockPosition()).getAllReferences().isEmpty()) return null;   // 이 청크에 걸친 구조물이 없다 (대부분의 자리)
        } catch (Throwable ignored) {
        }
        for (Seal s : get().seals.values()) {
            if (s.structures.isEmpty() || !active(s) || passes(p, s)) continue;
            if (structureBox(p, s) == null || ledTo(p, s)) continue;
            return s;
        }
        return null;
    }

    private static final Map<UUID, double[]> LAST_OUT = new java.util.concurrent.ConcurrentHashMap<>();
    private static final Map<UUID, String> LAST_OUT_DIM = new java.util.concurrent.ConcurrentHashMap<>();
    private static final Map<UUID, Integer> INSIDE = new java.util.concurrent.ConcurrentHashMap<>();
    /** 점검용: 밖으로 돌려보낸 수. */
    public static int sentBackForTest;

    /** 결계 밖의 땅에 서 있던 마지막 자리를 적어 둔다 (돌려보낼 곳). */
    public static void noteOutside(ServerPlayer p) {
        if (!p.onGround()) return;
        LAST_OUT.put(p.getUUID(), new double[]{p.getX(), p.getY(), p.getZ()});
        LAST_OUT_DIM.put(p.getUUID(), p.level().dimension().location().toString());
        INSIDE.remove(p.getUUID());
    }

    /**
     * 들어가면 안 되는 결계 구조물 안에 있는 사람을 내보낸다 (1초에 한 번). 먼저 가운데에서 바깥쪽으로 민다.
     * 3.92.2 (G-1): 미는 것으로 안 나가는 곳(땅속의 고대 도시 · 요새 · 물속의 신전 — 벽에 막힌다)에서는 세 번째(3초)부터 결계 밖에 서 있던 마지막 자리로 돌려보낸다.
     * 돌려보냈으면 true.
     */
    public static boolean eject(ServerPlayer p, net.minecraft.world.level.levelgen.structure.BoundingBox box, Seal s) {
        net.minecraft.core.BlockPos ctr = box.getCenter();
        pushAway(p, new Vec3(ctr.getX() + 0.5, p.getY(), ctr.getZ() + 0.5), s);
        int n = INSIDE.merge(p.getUUID(), 1, Integer::sum);
        double[] at = LAST_OUT.get(p.getUUID());
        if (n < 3 || at == null || !p.level().dimension().location().toString().equals(LAST_OUT_DIM.get(p.getUUID()))) return false;
        if (box.inflatedBy(2).isInside(net.minecraft.core.BlockPos.containing(at[0], at[1], at[2]))) return false;
        p.stopRiding();
        p.teleportTo(at[0], at[1], at[2]);
        if (p.distanceToSqr(at[0], at[1], at[2]) > 4) p.setPos(at[0], at[1], at[2]);   // 접속이 없는 시험용 플레이어
        p.setDeltaMovement(Vec3.ZERO);
        p.fallDistance = 0;
        INSIDE.remove(p.getUUID());
        sentBackForTest++;
        return true;
    }

    /** 표식 없이 결계 구조물 안에 들어온 사람을 밖으로 내보낸다. */
    private static void structureTick(MinecraftServer server, StorySeals c) {
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (p.isCreative() || p.isSpectator()) continue;
            Seal s = blockedHere(p);
            if (s == null) {
                noteOutside(p);
                continue;
            }
            net.minecraft.world.level.levelgen.structure.BoundingBox box = structureBox(p, s);
            if (box != null) eject(p, box, s);
        }
    }

    /** 3.92.2 (G-1): 들어가면 안 되는 결계 구조물 안에서는 블록을 쓰지도(상자 열기) 부수지도 못한다 — 밀려나는 사이에 털어 가지 못하게. */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onUseInside(PlayerInteractEvent.RightClickBlock event) {
        try {
            onUseInside$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("StorySeals.onUseInside", rtshop$t);
        }
    }

    private static void onUseInside$safe(PlayerInteractEvent.RightClickBlock event) {
        try {
            if (!(event.getEntity() instanceof ServerPlayer p) || p instanceof FakePlayer && !forceActiveForTest) return;
            Seal s = blockedHere(p);
            if (s == null) return;
            event.setCanceled(true);
            tell(p, s);
        } catch (Throwable ignored) {
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onBreakInside(net.minecraftforge.event.level.BlockEvent.BreakEvent event) {
        try {
            onBreakInside$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("StorySeals.onBreakInside", rtshop$t);
        }
    }

    private static void onBreakInside$safe(net.minecraftforge.event.level.BlockEvent.BreakEvent event) {
        try {
            if (!(event.getPlayer() instanceof ServerPlayer p) || p instanceof FakePlayer && !forceActiveForTest) return;
            Seal s = blockedHere(p);
            if (s == null) return;
            event.setCanceled(true);
            tell(p, s);
        } catch (Throwable ignored) {
        }
    }

    /** 이 사람이 서 있는 결계 구조물의 범위 (없으면 null). */
    public static net.minecraft.world.level.levelgen.structure.BoundingBox structureBox(ServerPlayer p, Seal s) {
        ServerLevel level = p.serverLevel();
        var reg = level.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.STRUCTURE);
        net.minecraft.core.BlockPos pos = p.blockPosition();
        for (String id : s.structures) {
            try {
                if (id.startsWith("#")) {
                    var tag = net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.STRUCTURE, new net.minecraft.resources.ResourceLocation(id.substring(1)));
                    var start = level.structureManager().getStructureWithPieceAt(pos, tag);
                    if (start.isValid()) return start.getBoundingBox();
                    continue;
                }
                var st = reg.get(new net.minecraft.resources.ResourceLocation(id));
                if (st == null) continue;
                var start = level.structureManager().getStructureAt(pos, st);
                if (start.isValid() && start.getBoundingBox().inflatedBy(2).isInside(pos)) return start.getBoundingBox();
            } catch (Exception ignored) {
            }
        }
        return null;
    }
}
