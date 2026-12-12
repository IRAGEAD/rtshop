package com.rtshop.quest;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.rtshop.RtShop;
import com.rtshop.economy.Economy;
import com.rtshop.economy.EconomyConfig;
import com.rtshop.net.QuestActionPacket;
import com.rtshop.net.QuestOpenPacket;
import com.rtshop.net.ShopNet;
import com.rtshop.shop.ShopData;
import com.rtshop.shop.ShopServer;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.VillagerData;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.entity.npc.VillagerType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.loading.FMLPaths;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.registries.ForgeRegistries;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;

/**
 * 퀘스트 엔진: 정의 읽기, 수락/진행/완료/보상, NPC 대화, 표식(flag).
 * 직업 시스템과 숨겨진 퀘스트는 표식(flag)으로 이 엔진에 연결한다.
 */
@Mod.EventBusSubscriber(modid = RtShop.MODID)
public final class QuestManager {
    private QuestManager() {
    }

    /** 엔티티 태그: rtshop_quest_<NPC ID> = 퀘스트 NPC */
    public static final String QUEST_TAG_PREFIX = "rtshop_quest_";
    /**
     * 모드에 들어 있는 기본 퀘스트 파일. 한 번 설치한 파일은 다시는 덮어쓰지 않는다 (지워도 다시 깔지 않는다).
     * 새 기본 퀘스트는 항상 새 파일 이름으로 추가한다.
     */
    private static final String[] DEFAULT_FILES = {"npcs.json", "tutorial.json", "job_quests.json", "story.json", "commissions.json",   // 3.98.0: 장비 의뢰 사슬
            "promotions.json"};   // 4.2.0: 전직 의뢰
    /**
     * 예전 버전의 기본 파일 내용(SHA-256). 설치된 파일이 이것과 '완전히 같으면' 아무도 고치지 않은 것이므로 새 기본 파일로 바꾼다.
     * 한 글자라도 고쳤으면 그대로 둔다.
     */
    private static final Map<String, Set<String>> OLD_DEFAULTS = Map.of(
            "job_quests.json", Set.of(
                    "9a51ce61d48d98107461017071f42f94276d31641b0a88349b1b88387dc8b540", // 3.6.0
                    "1e9b133e53648071971c057461ddfa6cf659694ae328164b0b68ed2f22655c52"), // 3.6.1
            // 스토리 1판 (3.20 ~ 3.27). 고치지 않았다면 2판으로 바꾼다 (진행은 migrateStory 가 옮긴다)
            "story.json", Set.of(
                    "0dd45697fc0f561ba7c05695829b407681e44109f918e91a5cb592dd74f61cbd",
                    "28a39e558504c9821ceda9d4f0ef29492bb8312a1c4dba3163befb4afc8ebd5a",
                    "783b2a39cddfd5931f88581e133775b74bb67b30480f3b4b8f0f5a70612dd2f0",
                    "f3f736fe44395acdef7d7b11fbc4153c7010385699f506da743489afb9ff2093"));

    /** 편집 화면에서 새로 만든 퀘스트·NPC 가 들어가는 파일. */
    public static final String CUSTOM_FILE = "my_quests.json";
    private static final String INSTALLED_LIST = ".installed_defaults";
    /** 동시에 진행할 수 있는 퀘스트 수. */
    public static final int MAX_ACTIVE = 10;

    public static final class NpcDef {
        public String id;
        public String name;
        public String profession = "librarian";
        public String greeting = "";
    }

    public static final class Loaded {
        public final Map<String, QuestDef> quests = new LinkedHashMap<>();
        public final Map<String, NpcDef> npcs = new LinkedHashMap<>();
        public final List<String> problems = new ArrayList<>();
        /** 퀘스트 ID -> 정의된 파일 이름 */
        public final Map<String, String> questFile = new HashMap<>();
        /** NPC ID -> 정의된 파일 이름 */
        public final Map<String, String> npcFile = new HashMap<>();
        /** 문제 때문에 빠진 퀘스트 ID -> 이유 */
        public final Map<String, String> dropped = new LinkedHashMap<>();
    }

    private record Session(String npcKey, int entityId) {
    }

    private static volatile Loaded loaded = new Loaded();
    private static final Map<UUID, Session> SESSIONS = new HashMap<>();

    public static Loaded loaded() {
        return loaded;
    }

    public static Path dir() {
        return FMLPaths.CONFIGDIR.get().resolve("rtshop").resolve("quests");
    }

    // ------------------------------------------------------------------ 불러오기

    public static synchronized Loaded reload() {
        SESSIONS.clear();
        HUD_SENT.clear();
        Loaded l = new Loaded();
        try {
            installDefaults();
        } catch (IOException e) {
            RtShop.LOGGER.error("[rtshop] 기본 퀘스트 파일을 설치하지 못했습니다", e);
            l.problems.add("기본 퀘스트 파일 설치 실패: " + e);
        }
        com.rtshop.util.ConfigNames.dir(dir()); // 직접 고친 퀘스트 파일에 남은 옛 마을 이름
        List<QuestDef> all = new ArrayList<>();
        Map<QuestDef, String> fileOf = new HashMap<>();
        try (Stream<Path> files = Files.list(dir())) {
            List<Path> list = files.filter(f -> f.getFileName().toString().endsWith(".json")).sorted().toList();
            for (Path f : list) {
                readFile(f, l, all, fileOf);
            }
        } catch (IOException e) {
            RtShop.LOGGER.error("[rtshop] 퀘스트 폴더를 읽지 못했습니다", e);
            l.problems.add("퀘스트 폴더 읽기 실패: " + e);
        }
        all.sort(Comparator.comparingInt((QuestDef q) -> q.order).thenComparing(q -> q.id));
        for (QuestDef q : all) {
            if (l.quests.containsKey(q.id)) {
                l.problems.add("퀘스트 ID 가 겹칩니다: " + q.id + " (뒤의 것은 무시)");
                continue;
            }
            // 3.83: 따로 서지 않는 인물(quest_oscar · quest_bram)을 가리키는 퀘스트(운영자가 만든 것 등)는 그 인물을 맡는 상점 NPC 로
            if (standIn(q.giver) != null) q.giver = standIn(q.giver);
            if (standIn(q.turnIn) != null) q.turnIn = standIn(q.turnIn);
            for (QuestDef.Objective ob : q.objectives) {
                if (ob.type == QuestDef.Type.TALK && standIn(ob.target) != null) ob.target = standIn(ob.target);
            }
            l.quests.put(q.id, q);
            l.questFile.put(q.id, fileOf.get(q));
        }
        validate(l);
        for (String p : l.problems) {
            RtShop.LOGGER.warn("[rtshop] 퀘스트: {}", p);
        }
        RtShop.LOGGER.info("[rtshop] 퀘스트 {}개, 퀘스트 NPC {}명을 불러왔습니다.", l.quests.size(), l.npcs.size());
        loaded = l;
        com.rtshop.story.StagedStructures.questsReloaded();   // 3.92.0: 이야기 퀘스트가 생기거나 없어졌으면 잠금도 다시
        return l;
    }

    private static void readFile(Path f, Loaded l, List<QuestDef> out, Map<QuestDef, String> files) {
        String name = f.getFileName().toString();
        JsonObject root;
        try {
            root = JsonParser.parseString(Files.readString(f, StandardCharsets.UTF_8)).getAsJsonObject();
        } catch (Exception e) {
            l.problems.add(name + ": 읽을 수 없습니다 (" + e.getMessage() + ")");
            return;
        }
        if (root.has("npcs") && root.get("npcs").isJsonArray()) {
            for (JsonElement e : root.getAsJsonArray("npcs")) {
                try {
                    JsonObject o = e.getAsJsonObject();
                    NpcDef n = new NpcDef();
                    n.id = o.get("id").getAsString().trim();
                    if (!n.id.matches("[a-z0-9_.-]+")) {
                        throw new IllegalArgumentException("NPC id 형식이 틀렸습니다: " + n.id);
                    }
                    n.name = o.has("name") ? o.get("name").getAsString() : n.id;
                    if (o.has("profession")) {
                        n.profession = o.get("profession").getAsString();
                    }
                    if (o.has("greeting")) {
                        n.greeting = o.get("greeting").getAsString();
                    }
                    l.npcs.put(n.id, n);
                    l.npcFile.put(n.id, name);
                } catch (Exception ex) {
                    l.problems.add(name + ": NPC 정의가 잘못되었습니다 (" + ex.getMessage() + ")");
                }
            }
        }
        if (root.has("quests") && root.get("quests").isJsonArray()) {
            for (JsonElement e : root.getAsJsonArray("quests")) {
                try {
                    QuestDef q = QuestDef.parse(e.getAsJsonObject());
                    if (!QuestDef.modOk(q.mod)) {
                        continue; // 그 모드가 없으면 퀘스트째 뺀다 (예: 환술사 숨은 이야기)
                    }
                    applyModConditions(q);
                    out.add(q);
                    files.put(q, name);
                } catch (Exception ex) {
                    l.problems.add(name + ": 퀘스트 정의가 잘못되었습니다 (" + ex.getMessage() + ")");
                }
            }
        }
    }

    /** 모드 조건(mod)이 맞지 않는 목표와 보상 아이템을 뺀다 (예: Epic Fight 가 없으면 Epic Fight 무기 목표 대신 철검 목표만 남는다). */
    public static void applyModConditions(QuestDef q) {
        q.objectives.removeIf(ob -> !QuestDef.modOk(ob.mod));
        q.rewardItems.removeIf(ir -> !QuestDef.modOk(ir.mod));
    }

    /** 참조 오류(없는 선행 퀘스트, 순환)를 찾아 문제 목록에 넣고, 못 쓰는 퀘스트는 뺀다. */
    private static void validate(Loaded l) {
        Set<String> bad = new HashSet<>();
        for (QuestDef q : l.quests.values()) {
            for (String r : q.requires) {
                if (!l.quests.containsKey(r)) {
                    l.problems.add("퀘스트 '" + q.id + "' 의 선행 퀘스트 '" + r + "' 가 없습니다 (이 퀘스트는 쓰지 않습니다)");
                    l.dropped.put(q.id, "선행 퀘스트 '" + r + "' 가 없습니다");
                    bad.add(q.id);
                }
            }
            if (q.requires.contains(q.id)) {
                l.problems.add("퀘스트 '" + q.id + "' 가 자기 자신을 선행 조건으로 가집니다");
                l.dropped.put(q.id, "자기 자신을 선행 퀘스트로 넣었습니다");
                bad.add(q.id);
            }
            if (!q.choices.isEmpty() && q.choices.size() > 6) {
                l.problems.add("퀘스트 '" + q.id + "' 의 선택지가 너무 많습니다 (최대 6개)");
                l.dropped.put(q.id, "선택지는 6개까지입니다");
                bad.add(q.id);
            }
            for (QuestDef.ItemReward ir : q.rewardItems) {
                if (ForgeRegistries.ITEMS.getValue(new ResourceLocation(ir.item)) == null
                        || ForgeRegistries.ITEMS.getValue(new ResourceLocation(ir.item)) == net.minecraft.world.item.Items.AIR) {
                    l.problems.add("퀘스트 '" + q.id + "' 의 보상 아이템 '" + ir.item + "' 이 이 모드팩에 없습니다 (이 보상은 건너뜁니다)");
                }
            }
        }
        for (QuestDef q : l.quests.values()) {
            if (!bad.contains(q.id) && cyclic(l, q.id, new HashSet<>())) {
                l.problems.add("퀘스트 '" + q.id + "' 의 선행 조건이 순환합니다 (이 퀘스트는 쓰지 않습니다)");
                l.dropped.put(q.id, "선행 퀘스트가 돌고 돌아 자기 자신으로 이어집니다");
                bad.add(q.id);
            }
        }
        for (String id : bad) {
            l.quests.remove(id);
        }
    }

    private static boolean cyclic(Loaded l, String id, Set<String> path) {
        if (!path.add(id)) {
            return true;
        }
        QuestDef q = l.quests.get(id);
        if (q != null) {
            for (String r : q.requires) {
                if (cyclic(l, r, path)) {
                    return true;
                }
            }
        }
        path.remove(id);
        return false;
    }

    /**
     * 아직 설치한 적 없는 기본 파일만 깐다. 이미 있는 파일은 절대 건드리지 않는다
     * (편집 화면이나 메모장으로 고친 내용이 업데이트 때 사라지지 않게).
     */
    private static void installDefaults() throws IOException {
        Path d = dir();
        Files.createDirectories(d);
        Path list = d.resolve(INSTALLED_LIST);
        Set<String> installed = new java.util.LinkedHashSet<>();
        if (Files.exists(list)) {
            for (String line : Files.readAllLines(list, StandardCharsets.UTF_8)) {
                if (!line.isBlank()) {
                    installed.add(line.trim());
                }
            }
        }
        boolean changed = false;
        for (String name : DEFAULT_FILES) {
            if (installed.contains(name)) {
                continue;
            }
            Path f = d.resolve(name);
            if (!Files.exists(f)) {
                try (InputStream in = QuestManager.class.getResourceAsStream("/rtshop_defaults/quests/" + name)) {
                    if (in == null) {
                        throw new IOException("기본 퀘스트 파일이 모드 안에 없습니다: " + name);
                    }
                    Files.write(f, in.readAllBytes());
                }
                RtShop.LOGGER.info("[rtshop] 기본 퀘스트 파일 {} 을 설치했습니다.", name);
            }
            installed.add(name);
            changed = true;
        }
        if (changed) {
            Files.write(list, installed, StandardCharsets.UTF_8);
        }
        refreshDefaults(d, null);
        for (Map.Entry<String, Set<String>> e : OLD_DEFAULTS.entrySet()) {
            Path f = d.resolve(e.getKey());
            if (!Files.exists(f) || !e.getValue().contains(sha256(Files.readAllBytes(f)))) {
                continue;
            }
            Path backup = FMLPaths.CONFIGDIR.get().resolve("rtshop").resolve("backup")
                    .resolve("quests_" + System.currentTimeMillis()).resolve(e.getKey());
            Files.createDirectories(backup.getParent());
            Files.copy(f, backup, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            try (InputStream in = QuestManager.class.getResourceAsStream("/rtshop_defaults/quests/" + e.getKey())) {
                if (in != null) {
                    Files.write(f, in.readAllBytes());
                    RtShop.LOGGER.info("[rtshop] 고치지 않은 예전 기본 퀘스트 파일 {} 을 새 버전으로 바꿨습니다 (이전 파일: {}).", e.getKey(), backup);
                }
            }
        }
        Files.deleteIfExists(d.resolve(".defaults_version")); // 3.1.0 의 옛 표시 파일
    }

    /** 새 판을 받은 기본 파일 / 직접 고쳐서 새 판을 받지 못한 기본 파일 (운영자에게 알린다). */
    public static final List<String> UPDATED_DEFAULTS = new java.util.concurrent.CopyOnWriteArrayList<>(), STALE_DEFAULTS = new java.util.concurrent.CopyOnWriteArrayList<>();
    private static final String HASH_LIST = ".bundled_hashes";

    /**
     * 기본 파일을 새 판으로: 깔아 둔 뒤로 손대지 않은 파일(깔 때의 지문과 같음)은 모드가 올라가면 새 판으로 바꾼다. 이전 파일은 backup 에 둔다.
     * 손댄 파일은 그대로 두고 STALE_DEFAULTS 에 적는다. force 에 이름을 주면 손댄 파일도 바꾼다 (/rtshop defaults update).
     * 지문 기록이 없던 예전 설치: 한 번은 모두 새 판으로 맞춘다 (그동안 새 판을 못 받고 있었으므로). 그 뒤로는 손댄 파일을 건드리지 않는다.
     */
    public static synchronized int refreshDefaults(Path d, String force) throws IOException {
        Path hf = d.resolve(HASH_LIST);
        Map<String, String> rec = new java.util.LinkedHashMap<>();
        if (Files.exists(hf)) {
            for (String line : Files.readAllLines(hf, StandardCharsets.UTF_8)) {
                int i = line.indexOf('=');
                if (i > 0) rec.put(line.substring(0, i).trim(), line.substring(i + 1).trim());
            }
        }
        boolean changed = false;
        int n = 0;
        UPDATED_DEFAULTS.clear();
        STALE_DEFAULTS.clear();
        for (String name : DEFAULT_FILES) {
            Path f = d.resolve(name);
            if (!Files.exists(f)) continue;
            byte[] bundled;
            try (InputStream in = QuestManager.class.getResourceAsStream("/rtshop_defaults/quests/" + name)) {
                if (in == null) continue;
                bundled = in.readAllBytes();
            }
            String bh = sha256(bundled), cur = sha256(Files.readAllBytes(f)), r = rec.get(name);
            if (cur.equals(bh)) {
                if (!bh.equals(r)) {
                    rec.put(name, bh);
                    changed = true;
                }
                continue;
            }
            boolean untouched = r == null || cur.equals(r); // 지문 기록이 없던 예전 설치는 한 번 새 판으로 맞춘다 (이전 파일은 backup 에 남는다)
            if (untouched || name.equals(force) || "all".equals(force)) {
                Path backup = FMLPaths.CONFIGDIR.get().resolve("rtshop").resolve("backup").resolve("quests_" + System.currentTimeMillis()).resolve(name);
                Files.createDirectories(backup.getParent());
                Files.copy(f, backup, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                Files.write(f, bundled);
                rec.put(name, bh);
                changed = true;
                n++;
                UPDATED_DEFAULTS.add(name);
                RtShop.LOGGER.info("[rtshop] 기본 퀘스트 파일 {} 을 새 판으로 바꿨습니다 (이전 파일: {}).", name, backup);
            } else {
                STALE_DEFAULTS.add(name);
                RtShop.LOGGER.warn("[rtshop] 기본 퀘스트 파일 {} 은 직접 고친 파일이라 새 판으로 바꾸지 않았습니다. 새 판을 받으려면 /rtshop defaults update {}", name, name);
            }
        }
        if (changed) {
            List<String> out = new ArrayList<>();
            rec.forEach((k, v) -> out.add(k + "=" + v));
            Files.write(hf, out, StandardCharsets.UTF_8);
        }
        return n;
    }

    public static String sha256(byte[] data) {
        try {
            byte[] h = java.security.MessageDigest.getInstance("SHA-256").digest(data);
            StringBuilder sb = new StringBuilder();
            for (byte b : h) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (Exception e) {
            return "";
        }
    }

    // ------------------------------------------------------------------ NPC

    /** 엔티티의 태그에서 NPC 키를 만든다: bank / shop_<id> / quest_<id>. NPC 가 아니면 null. */
    public static String npcKey(Entity e) {
        // 3.96.0: 이동 상인(호출권으로 부른 임시 상인)은 이야기 · 퀘스트가 없는 상점 — 대화 상자 없이 바로 상점이 열린다
        if (e.getTags().contains(com.rtshop.shop.TravelMerchant.TAG)) return null;
        for (String tag : e.getTags()) {
            if (tag.equals(ShopServer.BANK_TAG)) {
                return "bank";
            }
            if (tag.startsWith(ShopServer.SHOP_TAG_PREFIX)) {
                return "shop_" + tag.substring(ShopServer.SHOP_TAG_PREFIX.length());
            }
            if (tag.startsWith(QUEST_TAG_PREFIX)) {
                return "quest_" + tag.substring(QUEST_TAG_PREFIX.length());
            }
            if (tag.equals(com.rtshop.job.Jobs.NPC_TAG)) {
                return "job";
            }
            if (tag.equals(com.rtshop.attendance.Attendance.NPC_TAG)) {
                return "attendance";
            }
            if (tag.equals(com.rtshop.gacha.Gacha.NPC_TAG)) {
                return "gacha";
            }
        }
        return null;
    }

    public static boolean isQuestNpc(Entity e) {
        for (String tag : e.getTags()) {
            if (tag.startsWith(QUEST_TAG_PREFIX)) {
                return true;
            }
        }
        return false;
    }

    /** NPC 키에 대응하는 화면 표시 이름. */
    public static String npcName(String key) {
        if (key.equals("bank")) {
            return EconomyConfig.get().bankNpcName;
        }
        if (key.equals("job")) {
            return com.rtshop.job.JobConfig.get().npcName;
        }
        if (key.equals("attendance")) {
            return com.rtshop.attendance.AttendanceConfig.get().npcName;
        }
        if (key.equals("gacha")) {
            return com.rtshop.gacha.GachaConfig.get().npcName;
        }
        if (key.startsWith("shop_")) {
            ShopData d = ShopServer.shops().get(key.substring(5));
            return d == null ? key : d.npcName;
        }
        if (key.startsWith("quest_")) {
            NpcDef n = loaded.npcs.get(key.substring(6));
            return n == null ? key : n.name;
        }
        return key;
    }

    // ------------------------------------------------------------------ 3.83 상점 NPC 가 맡는 인물

    /**
     * 3.83 (사용자 11-28 22:19 "상인이 두명인 문제는 가 방법을 통해 수정"): 이야기 인물 가운데 마을에서는 상점 NPC 가 바로 그 사람인 경우.
     * 오스카(수산물 상인) · 브람(장비 상인)의 퀘스트 · 대화는 처음부터 상점 NPC(shop_fisher · shop_blacksmith)가 맡았고, 이야기 NPC 정의(oscar · bram)는
     * 동행으로 따라나설 때의 이름 · 모습에만 쓴다. 그런데 소환 목록에 함께 올라 따로 세울 수 있어서, 마을에 같은 사람이 둘 서게 됐다.
     * → 따로 세우지 않는다 (소환 · 자리 배치 · 목록에서 빠짐), 이미 서 있던 것은 불러올 때 치운다.
     */
    public static final Map<String, String> STANDS_IN = Map.of("oscar", "shop_fisher", "bram", "shop_blacksmith");

    /** 이 NPC 열쇠(quest_<id>)의 인물을 마을에서 맡는 상점 NPC 열쇠 (따로 서는 NPC 면 null). */
    public static String standIn(String key) {
        if (key == null || !key.startsWith("quest_")) return null;
        return STANDS_IN.get(key.substring(6));
    }

    /** 점검용: 불러올 때 치운 따로 선 이야기 NPC 수. */
    public static volatile int standInRemovedForTest;

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onStandInJoin(net.minecraftforge.event.entity.EntityJoinLevelEvent event) {
        try {
            onStandInJoin$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("QuestManager.onStandInJoin", rtshop$t);
        }
    }

    private static void onStandInJoin$safe(net.minecraftforge.event.entity.EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide() || !(event.getEntity() instanceof Villager v)) return;
        for (String tag : v.getTags()) {
            if (!tag.startsWith(QUEST_TAG_PREFIX)) continue;
            String shop = STANDS_IN.get(tag.substring(QUEST_TAG_PREFIX.length()));
            if (shop == null) continue;
            event.setCanceled(true);
            standInRemovedForTest++;
            try {
                if (event.getLevel().getServer() != null) NpcLayout.forget(event.getLevel().getServer(), v.getUUID());
            } catch (Throwable ignored) {
            }
            RtShop.LOGGER.info("[rtshop] 따로 서 있던 이야기 NPC '{}' 를 치웠습니다 — 마을에서는 상점 NPC '{}' 가 그 사람입니다 (3.83)",
                    v.getCustomName() == null ? tag : v.getCustomName().getString(), npcName(shop));
            return;
        }
    }

    /** 퀘스트 NPC 를 소환한다. 알 수 없는 NPC 면 null. 마을에서 상점 NPC 가 맡는 인물(STANDS_IN)도 null. */
    public static Villager spawnNpc(ServerLevel level, Vec3 pos, float yaw, String npcId) {
        NpcDef n = loaded.npcs.get(npcId);
        if (n == null || STANDS_IN.containsKey(npcId)) {
            return null;
        }
        Villager v = EntityType.VILLAGER.create(level);
        if (v == null) {
            return null;
        }
        v.moveTo(pos.x, pos.y, pos.z, yaw, 0.0F);
        v.setYHeadRot(yaw);   // 3.61: 몸과 머리도 그쪽을 보게 (moveTo 는 yRot 만 바꿔, 화면에서는 늘 남쪽을 보고 섰다)
        v.setYBodyRot(yaw);
        v.setNoAi(true);
        v.setInvulnerable(true);
        v.setSilent(true);
        v.setPersistenceRequired();
        v.addTag(QUEST_TAG_PREFIX + n.id);
        v.setCustomName(Component.literal(n.name));
        v.setCustomNameVisible(true);
        VillagerProfession prof = ShopServer.profession(n.profession);
        v.setVillagerData(new VillagerData(VillagerType.PLAINS, prof, 5));
        level.addFreshEntity(v);
        return v;
    }

    // ------------------------------------------------------------------ 상태 조회

    /** 이 사람의 진행 (3.76.0: 숨은 시험을 되돌리려고 밖에서도). */
    public static QuestData.Progress progressOf(ServerPlayer p) {
        return prog(p);
    }

    private static QuestData.Progress prog(ServerPlayer p) {
        return QuestData.get(p.server).of(p.getUUID());
    }

    public static boolean hasFlag(ServerPlayer p, String flag) {
        return prog(p).flags.contains(flag);
    }

    /** 진행 중인 퀘스트들. */
    public static List<QuestDef> activeQuests(ServerPlayer p) {
        List<QuestDef> out = new ArrayList<>();
        for (String id : prog(p).active.keySet()) {
            QuestDef q = loaded.quests.get(id);
            if (q != null) out.add(q);
        }
        return out;
    }

    public static int[] progressOf(ServerPlayer p, String questId) {
        return prog(p).active.get(questId);
    }

    /** 지금 열려 있는 퀘스트 창의 NPC (엔티티 번호, 없으면 -1). */
    public static int sessionEntity(ServerPlayer p) {
        Session s = SESSIONS.get(p.getUUID());
        return s == null || s.npcKey() == null ? -1 : s.entityId();
    }

    public static int viewsCount(ServerPlayer p, String npcKey) {
        QuestData.Progress pr = prog(p);
        int n = 0;
        for (QuestView v : viewsFor(p, npcKey)) {
            QuestDef q = loaded.quests.get(v.id());
            if (q != null && !pr.active.containsKey(q.id) && jobQuestSettled(p, q)) continue; // 이미 정한 칸의 직업 선행 퀘스트는 세지 않는다
            n++;
        }
        return n;
    }

    /** 시험용: 퀘스트 하나를 끝낸 것으로(또는 안 끝낸 것으로) 적는다. 보상·장면은 없다. 전에 끝나 있었으면 true. */
    public static boolean setCompletedForTest(ServerPlayer p, String questId, boolean done) {
        QuestData.Progress pr = prog(p);
        boolean was = pr.completed.contains(questId);
        if (done) pr.completed.add(questId); else pr.completed.remove(questId);
        return was;
    }

    public static boolean isCompleted(ServerPlayer p, String questId) {
        return prog(p).completed.contains(questId);
    }

    public static boolean isActive(ServerPlayer p, String questId) {
        return prog(p).active.containsKey(questId);
    }

    /** 진행 중인 퀘스트가 이 구조물(ID 또는 #태그)로 가라고 하는가 (STRUCTURE 목표, 또는 그 자리에서 할 일이 있는 목표). 결계 구조물에 들어갈 수 있게 한다. */
    public static boolean questLeadsTo(ServerPlayer p, String structure) {
        for (String id : prog(p).active.keySet()) {
            QuestDef q = loaded.quests.get(id);
            if (q == null) continue;
            for (QuestDef.Objective ob : q.objectives) {
                if (ob.type == QuestDef.Type.STRUCTURE && ob.target.equals(structure)) return true;
                // 3.92.1 (R-1): 그 자리에서 할 일(살펴보기 등, 목표의 @자리)이 있는 걸음도 그 자리로 보낸 것이다 — 4장의 걸음들(4_02a · 4_03 …)은 구조물 목표 없이
                // 결계가 걸린 건축물 안을 살펴보라고 하는데, 표식은 그 뒤 걸음에서야 받아 결계에 밀려나 끝낼 수 없었다.
                if (!ob.at.isEmpty() && ob.at.equals(structure)) return true;
            }
        }
        return false;
    }

    public static void setFlag(ServerPlayer p, String flag, boolean on) {
        QuestData.Progress pr = prog(p);
        if (on ? pr.flags.add(flag) : pr.flags.remove(flag)) {
            QuestData.get(p.server).dirty();
        }
    }

    /**
     * 스토리 2판으로 옮기기: 예전 스토리에서 끝낸 장은 새 스토리에서도 끝낸 것으로 친다 (장 중간이면 그 장의 처음부터).
     * 한 번만 한다 (story_v3 표식).
     */
    public static boolean migrateStory(ServerPlayer p) {
        QuestData.Progress pr = prog(p);
        if (pr.flags.contains("story_v3")) return false;
        // 장을 끝낸 표식이 있으면 3판의 그 장 퀘스트를 모두 끝낸 것으로 하고, 그 퀘스트들이 주는 표식(결계 등)도 준다
        String[][] rules = {
                {"order_apprentice", "story_0_"}, {"story_ch1_done", "story_0_", "story_1_"}, {"story_ch2_done", "story_2_"},
                {"story_ch3_done", "story_3_"}, {"story_ch4_done", "story_4_"}, {"story_done", "story_4_", "story_5_"}};
        int n = 0;
        for (String[] r : rules) {
            if (!pr.flags.contains(r[0])) continue;
            for (QuestDef q : loaded.quests.values()) {
                for (int i = 1; i < r.length; i++) {
                    if (q.id.startsWith(r[i]) && !pr.completed.contains(q.id) && !S9_OPEN.contains(q.id)) {   // 4.9.0: 곶의 막은 열어 둔다
                        pr.completed.add(q.id);
                        pr.active.remove(q.id);
                        pr.flags.addAll(q.rewardFlags);
                        n++;
                    }
                }
            }
        }
        // 예전 스토리 퀘스트(새 정의에 없는 것)와, 장 안에서 진행 중이던 예전 퀘스트는 진행 중 목록에서 뺀다 (장의 처음부터 다시)
        pr.active.keySet().removeIf(id -> id.startsWith("story_"));
        if (pr.flags.contains("story_done")) pr.flags.add("story_ch4_done");
        pr.flags.add("story_v3");
        QuestData.get(p.server).dirty();
        return n > 0;
    }

    /**
     * 스토리 4판(대개편)으로 옮기기: 서장·1장이 새로 쓰였다. 1장을 끝낸 사람은 새 서장·1장도 끝낸 것으로,
     * 1장 도중이던 사람은 1장의 처음부터 (서장을 끝냈으면 서장은 끝낸 것으로). 한 번만 한다 (story_v4 표식).
     */
    public static boolean migrateStory4(ServerPlayer p) {
        QuestData.Progress pr = prog(p);
        if (pr.flags.contains("story_v4")) return false;
        boolean ch0 = pr.flags.contains("order_apprentice"), ch1 = pr.flags.contains("story_ch1_done");
        int n = 0;
        if (!ch1) { // 1장 도중: 예전 번호로 끝낸 1장 퀘스트와 그 표식을 걷어 낸다
            for (String id : new ArrayList<>(pr.completed)) {
                if (id.startsWith("story_1_") && pr.completed.remove(id)) n++;
            }
            pr.active.keySet().removeIf(id -> id.startsWith("story_1_") || id.startsWith("story_0_"));
            for (String f : List.of("ch1_three_ends", "clue_grey_coin", "clue_gloved_hand", "ch1_saved_records", "ch1_saved_apprentice",
                    "ch1_told_all", "ch1_folded")) pr.flags.remove(f);
        }
        for (QuestDef q : loaded.quests.values()) {
            boolean mark = (ch0 && q.id.startsWith("story_0_")) || (ch1 && q.id.startsWith("story_1_"));
            if (mark && !pr.completed.contains(q.id)) {
                pr.completed.add(q.id);
                pr.active.remove(q.id);
                pr.flags.addAll(q.rewardFlags);
                n++;
            }
        }
        pr.flags.add("story_v4");
        QuestData.get(p.server).dirty();
        return n > 0;
    }

    /** 2장이 새로 쓰였다 (3.34): 2장 도중이던 사람은 2장의 처음부터, 끝낸 사람은 끝낸 것으로. 한 번만 (story_v5 표식). */
    public static boolean migrateStory5(ServerPlayer p) {
        QuestData.Progress pr = prog(p);
        if (pr.flags.contains("story_v5")) return false;
        boolean ch2 = pr.flags.contains("story_ch2_done");
        int n = 0;
        if (!ch2) {
            for (String id : new ArrayList<>(pr.completed)) {
                if (id.startsWith("story_2_") && pr.completed.remove(id)) n++;
            }
            pr.active.keySet().removeIf(id -> id.startsWith("story_2_"));
            for (String f : List.of("seal_wroughtnaut", "seal_frostmaw", "seal_sculptor", "seal_umvuthi", "order_member", "clue_eighth_seal", "frost_stolen",
                    "frost_fought", "ch2_told_truth", "ch2_kept_secret")) pr.flags.remove(f);
        } else {
            for (QuestDef q : loaded.quests.values()) {
                if (q.id.startsWith("story_2_") && !pr.completed.contains(q.id)) {
                    pr.completed.add(q.id);
                    pr.active.remove(q.id);
                    pr.flags.addAll(q.rewardFlags);
                    n++;
                }
            }
        }
        pr.flags.add("story_v5");
        QuestData.get(p.server).dirty();
        return n > 0;
    }

    /** 3장이 새로 쓰였다 (3.37): 3장 도중이던 사람은 3장의 처음부터, 끝낸 사람은 끝낸 것으로. 한 번만 (story_v6 표식). */
    public static boolean migrateStory6(ServerPlayer p) {
        QuestData.Progress pr = prog(p);
        if (pr.flags.contains("story_v6")) return false;
        boolean ch3 = pr.flags.contains("story_ch3_done");
        int n = 0;
        if (!ch3) {
            for (String id : new ArrayList<>(pr.completed)) {
                if (id.startsWith("story_3_") && pr.completed.remove(id)) n++;
            }
            pr.active.keySet().removeIf(id -> id.startsWith("story_3_"));
            for (String f : List.of("clue_grey_cloak", "seal_maze_mother", "ch3_found_elric", "seal_cornelia", "clue_hidden_page", "ch3_released",
                    "ch3_kept_lantern", "clue_two_cloaks", "clue_mirror_maker")) pr.flags.remove(f);
        } else {
            for (QuestDef q : loaded.quests.values()) {
                if (q.id.startsWith("story_3_") && !pr.completed.contains(q.id)) {
                    pr.completed.add(q.id);
                    pr.active.remove(q.id);
                    for (String f : q.rewardFlags) {
                        if (!f.startsWith("ch3_")) pr.flags.add(f); // 선택 표식은 본인이 고른 것만 남긴다
                    }
                    n++;
                }
            }
            if (!pr.flags.contains("ch3_released") && !pr.flags.contains("ch3_kept_lantern")) pr.flags.add("ch3_kept_lantern");
            pr.flags.add("ch3_found_elric");
        }
        pr.flags.add("story_v6");
        QuestData.get(p.server).dirty();
        return n > 0;
    }

    /** 3장이 다시 짜였다 (3.42: 코넬리아가 장의 끝, 가라앉은 성채가 더해짐): 3장 도중이던 사람은 3장의 처음부터, 끝낸 사람은 끝낸 것으로. 한 번만 (story_v9 표식). */
    public static boolean migrateStory9(ServerPlayer p) {
        QuestData.Progress pr = prog(p);
        if (pr.flags.contains("story_v9")) return false;
        boolean ch3 = pr.flags.contains("story_ch3_done");
        int n = 0;
        if (!ch3) {
            for (String id : new ArrayList<>(pr.completed)) {
                if (id.startsWith("story_3_") && pr.completed.remove(id)) n++;
            }
            pr.active.keySet().removeIf(id -> id.startsWith("story_3_"));
            for (String f : List.of("clue_grey_cloak", "seal_maze_mother", "ch3_found_elric", "seal_cornelia", "clue_hidden_page", "ch3_released",
                    "ch3_kept_lantern", "clue_two_cloaks", "clue_mirror_maker", "ch3_oscar_boat", "ch3_morning_star", "ch3_gift_withdrawn")) pr.flags.remove(f);
        } else {
            for (QuestDef q : loaded.quests.values()) {
                if (q.id.startsWith("story_3_") && !pr.completed.contains(q.id)) {
                    pr.completed.add(q.id);
                    pr.active.remove(q.id);
                    for (String f : q.rewardFlags) {
                        if (!f.startsWith("ch3_")) pr.flags.add(f); // 선택 표식은 본인이 고른 것만 남긴다
                    }
                    n++;
                }
            }
            if (!pr.flags.contains("ch3_released") && !pr.flags.contains("ch3_kept_lantern")) pr.flags.add("ch3_kept_lantern");
            pr.flags.add("ch3_found_elric");
        }
        pr.flags.add("story_v9");
        QuestData.get(p.server).dirty();
        return n > 0;
    }

    /** 4장에 걸음이 끼워졌다 (3.44: 봉인마다 빌드업, 저울의 섬): 이미 지나온 자리에 끼워진 걸음은 끝낸 것으로 친다. 한 번만 (story_v10 표식). */
    public static boolean migrateStory10(ServerPlayer p) {
        QuestData.Progress pr = prog(p);
        if (pr.flags.contains("story_v10")) return false;
        List<QuestDef> ch = new ArrayList<>();
        for (QuestDef q : loaded.quests.values()) if (q.id.startsWith("story_4_")) ch.add(q);
        ch.sort(java.util.Comparator.comparingInt(q -> q.order));
        int last = pr.flags.contains("story_ch4_done") ? ch.size() : -1;
        for (int i = 0; i < ch.size() && last < ch.size(); i++) {
            String id = ch.get(i).id;
            if (pr.completed.contains(id) || pr.active.containsKey(id)) last = i;
        }
        int n = 0;
        for (int i = 0; i < last && i < ch.size(); i++) {
            QuestDef q = ch.get(i);
            if (pr.completed.contains(q.id) || pr.active.containsKey(q.id)) continue;
            pr.completed.add(q.id);
            pr.flags.addAll(q.rewardFlags);
            n++;
        }
        pr.flags.add("story_v10");
        QuestData.get(p.server).dirty();
        return n > 0;
    }

    /** 3.91.0 (S-1) 에서 목표가 통째로 바뀐 걸음: 하던 진행은 새 목표와 맞지 않는다. */
    static final List<String> S1_REWRITTEN = List.of("story_3_23", "story_3_24", "story_3_25", "story_3_26", "story_3_27", "story_3_28", "story_4_23a");
    static final List<String> S1_KING = List.of("story_2_24g", "story_2_24h", "story_2_24i", "story_2_24j", "story_2_24k", "story_2_24l", "story_2_24m");
    static final List<String> S1_SCALE = List.of("story_3_33a", "story_3_33b", "story_3_33c");

    /**
     * 3.91.0 (S-1): 말쿠트가 2장의 끝으로, 게부라가 3장의 끝으로 옮겨졌다. 한 번만 (story_v11 표식).
     * - 옛 3장에서 왕과 이미 겨룬 사람(story_3_28 완료): 2장 끝에 끼워진 가라앉은 성채 걸음은 끝낸 것으로.
     * - 아직 겨루지 않은 사람: 3장의 성채 걸음(3_23 ~ 3_28)은 '왕을 재운 뒤'의 이야기로 바뀌었으니 처음으로 되돌린다 (2장 끝의 걸음을 먼저 걷게 된다 — 3_23 의 선행).
     * - 3장에서 「내리는 법」에 이르렀거나 장을 끝낸 사람: 저울의 섬 세 걸음은 끝낸 것으로.
     * - 목표가 통째로 바뀐 걸음을 하던 중이면 내려놓는다 (다시 받으면 된다).
     */
    public static boolean migrateStory11(ServerPlayer p) {
        QuestData.Progress pr = prog(p);
        if (pr.flags.contains("story_v11")) return false;
        int n = 0;
        boolean fought = pr.completed.contains("story_3_28");
        for (String id : S1_REWRITTEN) if (pr.active.remove(id) != null) n++;
        if (fought) {
            n += s1Pass(pr, S1_KING);
        } else {
            for (String id : S1_REWRITTEN) if (id.startsWith("story_3_") && pr.completed.remove(id)) n++;
        }
        boolean past3 = pr.flags.contains("story_ch3_done");
        for (String id : List.of("story_3_34", "story_3_35", "story_3_36", "story_3_37", "story_3_38", "story_3_39")) {
            if (pr.completed.contains(id) || pr.active.containsKey(id)) past3 = true;
        }
        if (past3) n += s1Pass(pr, S1_SCALE);
        pr.flags.add("story_v11");
        QuestData.get(p.server).dirty();
        return n > 0;
    }

    /**
     * 3.92.0 (B-1): Bosses'Rise 의 다섯 보스 · 케세드 · 말쿠트 · 게부라에도 결계가 생겼다 (seal_helvar …). 그 자리를 처음 찾아가는 걸음을
     * 이미 끝낸 사람은 표식이 없어 자기가 지나온 자리에서 막히므로, 끝낸 퀘스트가 주는 결계 표식(seal_*)을 한 번 채워 준다 (story_v12 표식).
     */
    public static boolean migrateStory12(ServerPlayer p) {
        QuestData.Progress pr = prog(p);
        if (pr.flags.contains("story_v12")) return false;
        int n = 0;
        for (String id : pr.completed) {
            QuestDef q = loaded.quests.get(id);
            if (q == null) continue;
            for (String f : q.rewardFlags) if (f.startsWith("seal_") && pr.flags.add(f)) n++;
        }
        pr.flags.add("story_v12");
        QuestData.get(p.server).dirty();
        return n > 0;
    }

    /** 4.5.0 (5단계 이야기): 다른 퀘스트에 합쳐져 없어진 서장 · 1장 퀘스트 (식당 · 회색 금화 · 찢긴 지도 · 등불 · 세 이름 · 메아리 · 모자란 하나). */
    public static final List<String> S5_MERGED = List.of("story_1_05", "story_1_09", "story_1_12", "story_1_15", "story_1_22", "story_1_32", "story_1_38");
    /** 4.5.0: 목표의 앞자리가 바뀐 퀘스트 (하던 진행은 맞지 않으므로 처음부터). 나머지는 목표가 뒤에 붙기만 해서 하던 진행을 그대로 둔다. */
    static final List<String> S5_REWRITTEN = List.of("story_1_03", "story_1_17");

    /**
     * 4.5.0 (5단계: 서장 · 1장을 주인공 중심으로 다시 씀). 한 번만 (story_v13 표식).
     * - 합쳐져 없어진 퀘스트를 하던 중이면 내려놓는다 (앞 퀘스트는 이미 끝냈으니 다음 퀘스트를 받으면 된다).
     * - 하던 서장 · 1장 퀘스트의 진행 칸 수를 새 목표 수에 맞춘다 (뒤에 붙은 목표는 0 부터). 앞자리가 바뀐 퀘스트는 처음부터.
     * - 새로 끼운 「이름을 적어 주세요」(story_1_23a) 를 이미 지나온 사람은 끝낸 것으로.
     * - 서장을 끝낸 사람에게 나무 패를, 1장 「마지막에 남는 사람」을 끝낸 사람에게 원장의 편지를 (가방에 없으면) 건넨다.
     */
    public static boolean migrateStory13(ServerPlayer p) {
        QuestData.Progress pr = prog(p);
        if (pr.flags.contains("story_v13")) return false;
        int n = 0;
        for (String id : S5_MERGED) if (pr.active.remove(id) != null) n++;
        for (Map.Entry<String, int[]> e : pr.active.entrySet()) {
            QuestDef q = loaded.quests.get(e.getKey());
            if (q == null || !(q.id.startsWith("story_0_") || q.id.startsWith("story_1_"))) continue;
            int[] old = e.getValue();
            if (S5_REWRITTEN.contains(q.id)) {
                e.setValue(new int[q.objectives.size()]);
                n++;
            } else if (old.length != q.objectives.size()) {
                e.setValue(java.util.Arrays.copyOf(old, q.objectives.size()));
                n++;
            }
        }
        QuestDef nico = loaded.quests.get("story_1_23a");
        if (nico != null && !pr.completed.contains(nico.id) && !pr.active.containsKey(nico.id)) {
            boolean past = pr.flags.contains("story_ch1_done");
            for (QuestDef q : loaded.quests.values()) {
                if (past) break;
                if (q.id.startsWith("story_1_") && q.order > nico.order && !q.id.equals("story_1_35") && (pr.completed.contains(q.id) || pr.active.containsKey(q.id))) past = true;
            }
            if (past) {
                pr.completed.add(nico.id);
                pr.flags.addAll(nico.rewardFlags);
                n++;
            }
        }
        if (pr.completed.contains("story_0_01")) n += giveOnce(p, "rtshop:wooden_token");
        if (pr.completed.contains("story_1_04")) n += giveOnce(p, "rtshop:matron_letter");
        pr.flags.add("story_v13");
        QuestData.get(p.server).dirty();
        return n > 0;
    }

    /** 4.6.0 (5단계 이야기 · 2장): 다른 퀘스트에 합쳐져 없어진 2장 퀘스트 14개 (docs/story_s5_ch2_plan.md). */
    public static final List<String> S6_MERGED = List.of("story_2_04", "story_2_06h1", "story_2_06h2", "story_2_06h3", "story_2_09s1", "story_2_12k1", "story_2_12k2",
            "story_2_17", "story_2_18d1", "story_2_18d2", "story_2_24a", "story_2_24d", "story_2_24h", "story_2_24l");
    /** 4.6.0: 목표가 바뀐 2장 퀘스트의 옛 목표 (종류|대상|모드 — 그때의 story.json). 하던 진행은 같은 목표끼리 옮기고, 새 목표는 0 부터. */
    public static final Map<String, List<String>> S6_OLD = Map.ofEntries(
            Map.entry("story_2_03", List.of("STRUCTURE|mowziesmobs:wrought_chamber|mowziesmobs", "INSPECT|c2_door@mowziesmobs:wrought_chamber|mowziesmobs", "INSPECT|c2_bren@mowziesmobs:wrought_chamber|mowziesmobs", "KILL|minecraft:skeleton|!mowziesmobs")),
            Map.entry("story_2_06a", List.of("STRUCTURE|block_factorys_bosses:underworld_arena|block_factorys_bosses", "INSPECT|c2_petition@block_factorys_bosses:underworld_arena|block_factorys_bosses", "KILL|block_factorys_bosses:soul_knight_wither_skeleton|block_factorys_bosses", "KILL|minecraft:wither_skeleton|!block_factorys_bosses")),
            Map.entry("story_2_06b", List.of("KILL|block_factorys_bosses:underworld_knight|block_factorys_bosses", "KILL|minecraft:wither_skeleton|!block_factorys_bosses")),
            Map.entry("story_2_08", List.of("STRUCTURE|minecraft:jungle_pyramid|", "INSPECT|c2_kael1@minecraft:jungle_pyramid|", "INSPECT|c2_kael2@minecraft:jungle_pyramid|", "INSPECT|c2_kael3@minecraft:jungle_pyramid|", "KILL|mowziesmobs:foliaath|mowziesmobs")),
            Map.entry("story_2_09a", List.of("STRUCTURE|block_factorys_bosses:sandworm_nest|block_factorys_bosses", "INSPECT|c2_canal@block_factorys_bosses:sandworm_nest|block_factorys_bosses", "STRUCTURE|minecraft:desert_pyramid|!block_factorys_bosses", "KILL|minecraft:husk|!block_factorys_bosses")),
            Map.entry("story_2_11", List.of("STRUCTURE|mowziesmobs:frostmaw_spawn|mowziesmobs", "STRUCTURE|minecraft:igloo|!mowziesmobs", "INSPECT|c2_kids@mowziesmobs:frostmaw_spawn|mowziesmobs")),
            Map.entry("story_2_12", List.of("STRUCTURE|block_factorys_bosses:yeti_hideout|block_factorys_bosses", "INSPECT|c2_rows@block_factorys_bosses:yeti_hideout|block_factorys_bosses", "KILL|block_factorys_bosses:frozen_skeleton|block_factorys_bosses", "KILL|minecraft:stray|!block_factorys_bosses")),
            Map.entry("story_2_14", List.of("DELIVER|minecraft:campfire|", "DELIVER|minecraft:cooked_beef|")),
            Map.entry("story_2_16", List.of("STRUCTURE|mowziesmobs:monastery|mowziesmobs", "STRUCTURE|minecraft:pillager_outpost|!mowziesmobs", "INSPECT|c2_stones@mowziesmobs:monastery|mowziesmobs")),
            Map.entry("story_2_18a", List.of("STRUCTURE|block_factorys_bosses:dragon_tower|block_factorys_bosses", "INSPECT|c2_banner@block_factorys_bosses:dragon_tower|block_factorys_bosses", "INSPECT|c2_saddle@block_factorys_bosses:dragon_tower|block_factorys_bosses", "KILL|block_factorys_bosses:dragon_guard_sword|block_factorys_bosses", "KILL|minecraft:blaze|!block_factorys_bosses")),
            Map.entry("story_2_18b", List.of("KILL|block_factorys_bosses:infernal_dragon|block_factorys_bosses", "KILL|minecraft:ravager|!block_factorys_bosses")),
            Map.entry("story_2_24", List.of("INSPECT|c2_letter@mowziesmobs:umvuthana_grove|mowziesmobs", "INSPECT|c2_letter_f@minecraft:village_savanna|!mowziesmobs")),
            Map.entry("story_2_24c", List.of("STRUCTURE|fdbosses:chesed_arena|fdbosses", "INSPECT|c2_scorch@fdbosses:chesed_arena|fdbosses", "INSPECT|c2_helms@fdbosses:chesed_arena|fdbosses", "INSPECT|c2_vein@fdbosses:chesed_arena|fdbosses", "STRUCTURE|minecraft:ancient_city|!fdbosses", "INSPECT|c2_vein_f@minecraft:ancient_city|!fdbosses")),
            Map.entry("story_2_24g", List.of("TALK|quest_order_archivist|")),
            Map.entry("story_2_24k", List.of("TALK|quest_order_captain|")),
            Map.entry("story_2_25", List.of("DELIVER|rtshop:expedition_tag|")));
    /** 4.6.0: 앞에 있던 퀘스트를 합친 것 — 그 앞 퀘스트를 이미 끝낸 사람이 이 퀘스트를 하던 중이면, 거기서 온 목표는 끝낸 것으로 (대화 · 흔적 · 처치). */
    static final Map<String, String> S6_FROM = Map.of("story_2_06a", "story_2_06h1", "story_2_06b", "story_2_06h2", "story_2_09a", "story_2_09s1");
    static final Map<String, List<String>> S6_FROM_KEYS = Map.of(
            "story_2_06h1", List.of("DELIVER|minecraft:gold_ingot|", "DELIVER|minecraft:blaze_rod|", "TALK|shop_blacksmith|"),
            "story_2_06h2", List.of("INSPECT|c2_roster@block_factorys_bosses:underworld_arena|block_factorys_bosses", "INSPECT|c2_stands@block_factorys_bosses:underworld_arena|block_factorys_bosses", "KILL|minecraft:blaze|!block_factorys_bosses"),
            "story_2_09s1", List.of("STRUCTURE|minecraft:village_desert|", "INSPECT|c2_well@minecraft:village_desert|"));

    /**
     * 4.6.0 (5단계: 2장을 주인공 중심으로 다시 씀 — 53 → 39 퀘스트). 한 번만 (story_v14 표식).
     * - 합쳐져 없어진 퀘스트를 하던 중이면 내려놓는다 (앞 퀘스트는 이미 끝냈으니 다음 퀘스트를 받으면 된다).
     * - 하던 2장 퀘스트의 진행 칸은 같은 목표끼리 옮긴다 (S6_OLD — 옛 목표 가운데 이 서버의 모드로 살아 있던 것의 차례가 옛 진행 칸의 차례). 새 목표는 0 부터.
     * - 앞 퀘스트를 합친 퀘스트 (2_06a ← 2_06h1 · 2_06b ← 2_06h2 · 2_09a ← 2_09s1) 를 하던 사람은 그 앞 퀘스트에서 온 목표를 끝낸 것으로,
     *   2_06h1 에서 이미 브람에게 낸 금 4 · 블레이즈 막대 2 는 합친 2_06a 가 다시 받으므로 돌려준다.
     * - 끝낸 2장은 그대로 (새 선택 — 애쉬로드 뒤 · 말쿠트의 청 — 은 「고르지 않음」 으로 남는다).
     */
    public static boolean migrateStory14(ServerPlayer p) {
        QuestData.Progress pr = prog(p);
        if (pr.flags.contains("story_v14")) return false;
        int n = 0;
        for (String id : S6_MERGED) if (pr.active.remove(id) != null) n++;
        for (Map.Entry<String, int[]> e : pr.active.entrySet()) {
            QuestDef q = loaded.quests.get(e.getKey());
            if (q == null || !q.id.startsWith("story_2_")) continue;
            int[] old = e.getValue();
            List<String> was = S6_OLD.get(q.id);
            if (was == null) {
                if (old.length != q.objectives.size()) {
                    e.setValue(java.util.Arrays.copyOf(old, q.objectives.size()));
                    n++;
                }
                continue;
            }
            List<String> oldKeys = new ArrayList<>();
            for (String k : was) {
                String[] parts = k.split("\\|", -1);
                if (parts.length >= 3 && QuestDef.modOk(parts[2])) oldKeys.add(objectiveKey(parts[0], parts[1]));   // 4.8.0: 조사 목표는 id 만
            }
            String from = S6_FROM.get(q.id);
            java.util.Set<String> carried = new java.util.HashSet<>();
            if (from != null && pr.completed.contains(from)) {
                for (String k : S6_FROM_KEYS.get(from)) {
                    String[] parts = k.split("\\|", -1);
                    carried.add(objectiveKey(parts[0], parts[1]));
                }
            }
            int[] fresh = new int[q.objectives.size()];
            for (int j = 0; j < q.objectives.size(); j++) {
                QuestDef.Objective ob = q.objectives.get(j);
                String key = objectiveKey(ob.type.name(), ob.target);
                int i = oldKeys.indexOf(key);
                if (i >= 0 && i < old.length) fresh[j] = old[i];
                if (carried.contains(key) && ob.type != QuestDef.Type.DELIVER) fresh[j] = Math.max(fresh[j], ob.count);
            }
            e.setValue(fresh);
            n++;
        }
        if (pr.completed.contains("story_2_06h1") && pr.active.containsKey("story_2_06a")) {
            n += giveStack(p, "minecraft:gold_ingot", 4);
            n += giveStack(p, "minecraft:blaze_rod", 2);
        }
        pr.flags.add("story_v14");
        QuestData.get(p.server).dirty();
        return n > 0;
    }

    /** 4.7.0 (5단계 이야기 · 3장): 다른 퀘스트에 합쳐져 없어진 3장 퀘스트 12개 (docs/story_s5_ch3_plan.md). */
    public static final List<String> S7_MERGED = List.of("story_3_02", "story_3_05", "story_3_09", "story_3_16", "story_3_18", "story_3_24", "story_3_26", "story_3_27",
            "story_3_31", "story_3_33b", "story_3_34", "story_3_37");
    /** 4.7.0: 목표가 바뀐 3장 퀘스트의 옛 목표 (종류|대상|모드 — 그때의 story.json). 하던 진행은 같은 목표끼리 옮기고, 새 목표는 0 부터. */
    public static final Map<String, List<String>> S7_OLD = Map.ofEntries(
            Map.entry("story_3_01", List.of("TALK|shop_fisher|")),
            Map.entry("story_3_04", List.of("TALK|shop_blacksmith|", "TALK|shop_restaurant|", "TALK|quest_guide|")),
            Map.entry("story_3_08", List.of("STRUCTURE|aquamirae:shelter|aquamirae", "INSPECT|c3_wall1@aquamirae:shelter|aquamirae", "INSPECT|c3_wall2@aquamirae:shelter|aquamirae", "INSPECT|c3_wall3@aquamirae:shelter|aquamirae", "KILL|aquamirae:tortured_soul|aquamirae", "STRUCTURE|minecraft:igloo|!aquamirae", "KILL|minecraft:stray|!aquamirae")),
            Map.entry("story_3_11", List.of("KILL|aquamirae:tortured_soul|aquamirae", "KILL|minecraft:drowned|!aquamirae")),
            Map.entry("story_3_15", List.of("TALK|shop_fisher|")),
            Map.entry("story_3_17", List.of("STRUCTURE|block_factorys_bosses:kraken_ship|block_factorys_bosses", "INSPECT|c3_deck@block_factorys_bosses:kraken_ship|block_factorys_bosses", "KILL|block_factorys_bosses:pirate_rook|block_factorys_bosses", "KILL|minecraft:pillager|!block_factorys_bosses")),
            Map.entry("story_3_23", List.of("TALK|shop_fisher|", "TALK|attendance|")),
            Map.entry("story_3_25", List.of("STRUCTURE|fdbosses:malkuth_arena|fdbosses", "INSPECT|c3_anchor@fdbosses:malkuth_arena|fdbosses", "INSPECT|c3_petitions@fdbosses:malkuth_arena|fdbosses", "INSPECT|c3_braziers@fdbosses:malkuth_arena|fdbosses", "STRUCTURE|minecraft:monument|!fdbosses", "INSPECT|c3_petitions_f@minecraft:monument|!fdbosses")),
            Map.entry("story_3_29", List.of("INSPECT|c3_thaw|")),
            Map.entry("story_3_30", List.of("STRUCTURE|aquamirae:ship|aquamirae", "INSPECT|c3_code@aquamirae:ship|aquamirae", "INSPECT|c3_roster@aquamirae:ship|aquamirae", "STRUCTURE|#minecraft:shipwreck|!aquamirae", "INSPECT|c3_code_f@#minecraft:shipwreck|!aquamirae")),
            Map.entry("story_3_33a", List.of("STRUCTURE|fdbosses:geburah_arena|fdbosses", "INSPECT|c3_court1@fdbosses:geburah_arena|fdbosses", "INSPECT|c3_court2@fdbosses:geburah_arena|fdbosses", "INSPECT|c3_court3@fdbosses:geburah_arena|fdbosses", "KILL|minecraft:shulker|!fdbosses")),
            Map.entry("story_3_36", List.of("STRUCTURE|aquamirae:ship|aquamirae", "INSPECT|c3_orb@aquamirae:ship|aquamirae", "INSPECT|c3_blueprint@aquamirae:ship|aquamirae", "INSPECT|c3_order@aquamirae:ship|aquamirae", "DELIVER|minecraft:amethyst_shard|!aquamirae")),
            Map.entry("story_3_39", List.of("INSPECT|c3_docklamp|")));

    /**
     * 4.7.0 (5단계: 3장을 주인공 중심으로 다시 씀 — 42 → 30 퀘스트). 한 번만 (story_v15 표식).
     * - 합쳐져 없어진 퀘스트를 하던 중이면 내려놓는다 (모두 뒤의 걸음을 앞 퀘스트에 합쳤으니, 앞 퀘스트는 이미 끝냈고 다음 퀘스트를 받으면 된다).
     * - 하던 3장 퀘스트의 진행 칸은 같은 목표끼리 옮긴다 (S7_OLD). 새 목표는 0 부터.
     * - 합쳐진 뒤 퀘스트가 주던 길잡이 · 표식은 앞 퀘스트를 이미 끝낸 사람에게 건넨다: 말쿠트의 눈 (3_24 → 3_23) · 게부라의 눈 (3_27 → 3_25) ·
     *   「거울을 만든 손」 표식 (3_37 → 3_36). 없으면 섬 · 성채로 가는 길을 잃는다.
     * - 끝낸 3장은 그대로 (식탁에서 한 말 — 3_30 의 새 선택 — 은 「고르지 않음」 으로 남는다).
     */
    public static boolean migrateStory15(ServerPlayer p) {
        QuestData.Progress pr = prog(p);
        if (pr.flags.contains("story_v15")) return false;
        int n = 0;
        for (String id : S7_MERGED) if (pr.active.remove(id) != null) n++;
        for (Map.Entry<String, int[]> e : pr.active.entrySet()) {
            QuestDef q = loaded.quests.get(e.getKey());
            if (q == null || !q.id.startsWith("story_3_")) continue;
            int[] old = e.getValue();
            List<String> was = S7_OLD.get(q.id);
            if (was == null) {
                if (old.length != q.objectives.size()) {
                    e.setValue(java.util.Arrays.copyOf(old, q.objectives.size()));
                    n++;
                }
                continue;
            }
            e.setValue(remapProgress(q, old, was));   // 4.8.0: 조사 목표 (id@구조물) 도 맞춘다 — 전에는 @ 뒤까지 비교해서 본 흔적이 다시 나왔다
            n++;
        }
        if (pr.completed.contains("story_3_23") && !pr.completed.contains("story_3_24") && !pr.completed.contains("story_3_25")) n += giveOnce(p, "fdbosses:eye_of_malkuth");
        if (pr.completed.contains("story_3_25") && !pr.completed.contains("story_3_27") && !pr.completed.contains("story_3_33a")) n += giveOnce(p, "fdbosses:eye_of_geburah");
        if (pr.completed.contains("story_3_36") && !pr.completed.contains("story_3_37") && pr.flags.add("clue_mirror_maker")) n++;
        pr.flags.add("story_v15");
        QuestData.get(p.server).dirty();
        return n > 0;
    }

    /** 4.8.0 (5단계 이야기 · 4장): 다른 퀘스트에 합쳐져 없어진 4장 퀘스트 15개 (docs/story_s5_ch4_plan.md) → 합쳐 들어간 퀘스트. */
    public static final Map<String, String> S8_MERGED = Map.ofEntries(
            Map.entry("story_4_01a", "story_4_01"), Map.entry("story_4_01b", "story_4_01"), Map.entry("story_4_02a", "story_4_02"),
            Map.entry("story_4_04a", "story_4_04"), Map.entry("story_4_06a", "story_4_06"), Map.entry("story_4_07a", "story_4_07"),
            Map.entry("story_4_10b", "story_4_10a"), Map.entry("story_4_12a", "story_4_12"), Map.entry("story_4_13a", "story_4_13"),
            Map.entry("story_4_17a", "story_4_17"), Map.entry("story_4_18a", "story_4_18"), Map.entry("story_4_21a", "story_4_21"),
            Map.entry("story_4_24a", "story_4_24"), Map.entry("story_4_25a", "story_4_25"), Map.entry("story_4_27a", "story_4_28"));
    /** 4.8.0: 목표가 바뀐 4장 퀘스트의 옛 목표 (종류|대상|모드 — 그때의 story.json). 하던 진행은 같은 목표끼리 옮기고, 새 목표는 0 부터. */
    public static final Map<String, List<String>> S8_OLD = Map.ofEntries(
            Map.entry("story_4_01", List.of("TALK|quest_order_elder|")),
            Map.entry("story_4_02", List.of("STRUCTURE|cataclysm:soul_black_smith|cataclysm", "INSPECT|c4_bar@cataclysm:soul_black_smith|cataclysm", "KILL|cataclysm:ignited_revenant|cataclysm", "DIMENSION|minecraft:the_nether|", "KILL|minecraft:wither_skeleton|!cataclysm")),
            Map.entry("story_4_04", List.of("STRUCTURE|cataclysm:soul_black_smith|cataclysm", "INSPECT|c4_order@cataclysm:soul_black_smith|cataclysm", "KILL|cataclysm:ignited_berserker|cataclysm", "KILL|minecraft:blaze|!cataclysm")),
            Map.entry("story_4_06", List.of("INSPECT|c4_portraits|")),
            Map.entry("story_4_07", List.of("STRUCTURE|cataclysm:cursed_pyramid|cataclysm", "INSPECT|c4_basin@cataclysm:cursed_pyramid|cataclysm", "KILL|cataclysm:koboleton|cataclysm", "STRUCTURE|minecraft:desert_pyramid|!cataclysm", "KILL|minecraft:husk|!cataclysm", "INSPECT|c4_yoke@cataclysm:cursed_pyramid|cataclysm")),
            Map.entry("story_4_09", List.of("KILL|cataclysm:kobolediator|cataclysm", "KILL|minecraft:husk|!cataclysm")),
            Map.entry("story_4_10a", List.of("INSPECT|c4_king@cataclysm:cursed_pyramid|cataclysm", "INSPECT|c4_fount@cataclysm:cursed_pyramid|cataclysm", "DELIVER|minecraft:water_bucket|!cataclysm")),
            Map.entry("story_4_12", List.of("STRUCTURE|cataclysm:ancient_factory|cataclysm", "INSPECT|c4_clock@cataclysm:ancient_factory|cataclysm", "KILL|cataclysm:the_watcher|cataclysm", "STRUCTURE|minecraft:ancient_city|!cataclysm", "KILL|minecraft:iron_golem|!cataclysm")),
            Map.entry("story_4_13", List.of("DELIVER|minecraft:clock|", "DELIVER|minecraft:redstone|", "INSPECT|c4_stake@cataclysm:ancient_factory|cataclysm", "KILL|cataclysm:the_prowler|cataclysm", "KILL|minecraft:iron_golem|!cataclysm")),
            Map.entry("story_4_14a", List.of("TALK|quest_order_archivist|")),
            Map.entry("story_4_15", List.of("TALK|quest_order_captain|")),
            Map.entry("story_4_17", List.of("STRUCTURE|cataclysm:sunken_city|cataclysm", "INSPECT|c4_hymn@cataclysm:sunken_city|cataclysm", "KILL|cataclysm:deepling|cataclysm", "STRUCTURE|minecraft:monument|!cataclysm", "KILL|minecraft:guardian|!cataclysm")),
            Map.entry("story_4_18", List.of("KILL|cataclysm:deepling_brute|cataclysm", "KILL|cataclysm:deepling_warlock|cataclysm", "KILL|minecraft:elder_guardian|!cataclysm")),
            Map.entry("story_4_21", List.of("DIMENSION|minecraft:the_end|", "STRUCTURE|cataclysm:ruined_citadel|cataclysm", "INSPECT|c4_seven@cataclysm:ruined_citadel|cataclysm", "KILL|cataclysm:endermaptera|cataclysm", "KILL|minecraft:enderman|!cataclysm")),
            Map.entry("story_4_23a", List.of("STRUCTURE|fdbosses:geburah_arena|fdbosses", "INSPECT|c4_court2@fdbosses:geburah_arena|fdbosses", "INSPECT|c4_court3@fdbosses:geburah_arena|fdbosses", "KILL|minecraft:shulker|!fdbosses")),
            Map.entry("story_4_24", List.of("STRUCTURE|cataclysm:frosted_prison|cataclysm", "INSPECT|c4_cell@cataclysm:frosted_prison|cataclysm", "KILL|cataclysm:draugr|cataclysm", "KILL|cataclysm:elite_draugr|cataclysm", "STRUCTURE|minecraft:igloo|!cataclysm", "KILL|minecraft:stray|!cataclysm")),
            Map.entry("story_4_25", List.of("KILL|cataclysm:royal_draugr|cataclysm", "KILL|cataclysm:aptrgangr|cataclysm", "KILL|minecraft:stray|!cataclysm")),
            Map.entry("story_4_28", List.of("TALK|quest_order_elder|")));

    /** 4.8.0: 합쳐져 없어진 퀘스트 ID 는 합쳐 들어간 퀘스트 ID 로 (설정에 남은 옛 ID — 조합 소식 등). 없어지지 않은 ID 는 그대로. */
    public static String mergedInto(String id) {
        if (id == null) return null;
        String m = S8_MERGED.getOrDefault(id, id);
        return S9_MERGED.getOrDefault(m, m);   // 4.9.0: 종장에서 합쳐진 셋
    }

    /** 목표 열쇠 「종류|대상」 — 조사 목표의 대상은 「id@구조물」 에서 id 만 (QuestDef 가 읽을 때 @ 뒤를 떼어 at 에 넣는다). */
    static String objectiveKey(String type, String target) {
        String t = target == null ? "" : target.trim();
        if ("INSPECT".equals(type) && t.indexOf('@') > 0) t = t.substring(0, t.indexOf('@')).trim();
        return type + "|" + t;
    }

    /** 하던 진행 칸을 같은 목표끼리 옮긴다 (old = 그때의 목표 「종류|대상|모드」). 새 목표는 0 부터. */
    static int[] remapProgress(QuestDef q, int[] old, List<String> was) {
        List<String> oldKeys = new ArrayList<>();
        for (String k : was) {
            String[] parts = k.split("\\|", -1);
            if (parts.length >= 3 && QuestDef.modOk(parts[2])) oldKeys.add(objectiveKey(parts[0], parts[1]));
        }
        int[] fresh = new int[q.objectives.size()];
        for (int j = 0; j < q.objectives.size(); j++) {
            QuestDef.Objective ob = q.objectives.get(j);
            int i = oldKeys.indexOf(objectiveKey(ob.type.name(), ob.target));
            if (i >= 0 && i < old.length) fresh[j] = old[i];
        }
        return fresh;
    }

    /**
     * 4.8.0 (5단계: 4장을 주인공 중심으로 다시 씀 — 51 → 36 퀘스트). 한 번만 (story_v16 표식).
     * - 합쳐져 없어진 퀘스트를 하던 중이면 내려놓는다 (뒤의 걸음을 앞 퀘스트에 합쳤으니 앞 퀘스트는 이미 끝냈고 다음 퀘스트를 받으면 된다).
     *   4_27a 만은 뒤 퀘스트 (4_28 장갑 아래) 의 앞머리가 되었다: 4_27a 를 끝내고 4_28 을 하던 사람은 앞머리의 두 대화 (로란 · 이사벨) 를 끝낸 것으로.
     * - 하던 4장 퀘스트의 진행 칸은 같은 목표끼리 옮긴다 (S8_OLD — 4.7.0 과 달리 조사 목표도 맞춘다). 새 목표 (구출 · 호위 · 레아의 돌판 · 항아리) 는 0 부터.
     *   4_15 는 ID 는 그대로 두고 내용이 바뀌었다 (로란의 이야기 → 「주인 없는 항아리」). 로란의 이야기는 4_14a 의 끝 장면이 되었다.
     * - 합쳐진 뒤 퀘스트가 주던 표식은 앞 퀘스트를 이미 끝낸 사람에게: clue_211th (4_13a → 4_13) · clue_asked_scale (4_21a → 4_21).
     * - 이미 지나온 새 장면의 표식과 물건: 4_15 를 끝냈으면 ch4_jar_mark (+ ch4_jar_missed — 항아리 이야기는 이사벨이 들려준다),
     *   4_23a 를 끝냈으면 clue_cape_tablet, 4_23d 를 끝냈으면 ch4_nameless_list 와 「이름 없는 명단의 끝 장」.
     * - 끝낸 4장은 그대로 (저울의 섬에서 레아에게 한 말 — 4_23a 의 새 선택 — 은 「고르지 않음」 으로 남는다).
     */
    public static boolean migrateStory16(ServerPlayer p) {
        QuestData.Progress pr = prog(p);
        if (pr.flags.contains("story_v16")) return false;
        int n = 0;
        boolean counted = pr.completed.contains("story_4_27a");
        for (String id : S8_MERGED.keySet()) if (pr.active.remove(id) != null) n++;
        for (Map.Entry<String, int[]> e : pr.active.entrySet()) {
            QuestDef q = loaded.quests.get(e.getKey());
            if (q == null || !q.id.startsWith("story_4_")) continue;
            int[] old = e.getValue();
            List<String> was = S8_OLD.get(q.id);
            if (was == null) {
                if (old.length != q.objectives.size()) {
                    e.setValue(java.util.Arrays.copyOf(old, q.objectives.size()));
                    n++;
                }
                continue;
            }
            int[] fresh = remapProgress(q, old, was);
            if (q.id.equals("story_4_28") && counted) {
                for (int j = 0; j < q.objectives.size(); j++) {
                    QuestDef.Objective ob = q.objectives.get(j);
                    if (ob.type == QuestDef.Type.TALK && !ob.target.equals("quest_order_elder")) fresh[j] = Math.max(fresh[j], ob.count);
                }
            }
            e.setValue(fresh);
            n++;
        }
        if (pr.completed.contains("story_4_13") && !pr.completed.contains("story_4_13a") && pr.flags.add("clue_211th")) n++;
        if (pr.completed.contains("story_4_21") && !pr.completed.contains("story_4_21a") && pr.flags.add("clue_asked_scale")) n++;
        if (pr.completed.contains("story_4_15")) {
            if (pr.flags.add("ch4_jar_mark")) n++;
            pr.flags.add("ch4_jar_missed");
        }
        if (pr.completed.contains("story_4_23a") && pr.flags.add("clue_cape_tablet")) n++;
        if (pr.completed.contains("story_4_23d")) {
            if (pr.flags.add("ch4_nameless_list")) n++;
            n += giveOnce(p, "rtshop:nameless_list");
        }
        pr.flags.add("story_v16");
        QuestData.get(p.server).dirty();
        return n > 0;
    }

    /** 4.9.0 (5단계 이야기 · 종장): 다른 퀘스트에 합쳐져 없어진 종장 퀘스트 셋 (docs/story_s5_ch5_plan.md) → 합쳐 들어간 퀘스트. */
    public static final Map<String, String> S9_MERGED = Map.of(
            "story_5_05", "story_5_04", "story_5_07", "story_5_06", "story_5_09", "story_5_10");
    /** 4.9.0: 목표가 바뀐 종장 퀘스트의 옛 목표 (종류|대상|모드 — 4.8.0 의 story.json). */
    public static final Map<String, List<String>> S9_OLD = Map.ofEntries(
            Map.entry("story_5_04", List.of("DIMENSION|minecraft:the_nether|", "INSPECT|c5_dot1@dim:minecraft:the_nether|", "INSPECT|c5_dot2@minecraft:fortress|",
                    "KILL|cataclysm:ignited_revenant|cataclysm", "KILL|minecraft:wither_skeleton|!cataclysm")),
            Map.entry("story_5_06", List.of("STRUCTURE|cataclysm:burning_arena|cataclysm", "STRUCTURE|minecraft:fortress|!cataclysm", "DELIVER|rtshop:frost_heart|")),
            Map.entry("story_5_10", List.of("TALK|quest_order_elder|")));
    /**
     * 4.9.0: 종장 6막 「돌아온 곶」 — 종장을 이미 끝낸 사람에게도 끝낸 것으로 치지 않고 열어 두는 퀘스트 (창 앞의 어머니가 쉬려면 지나야 한다).
     * 예전 판의 종장을 끝낸 사람을 옮기는 일 (migrateStory · migrateStory8) 도 이 넷은 건너뛴다.
     */
    public static final java.util.Set<String> S9_OPEN = java.util.Set.of("story_5_11a", "story_5_11b", "story_5_11c", "story_5_11d");

    /**
     * 4.9.0 (5단계: 종장을 주인공 중심으로 다시 씀 — 12 → 14 퀘스트). 한 번만 (story_v17 표식).
     * - 합쳐져 없어진 퀘스트 (5_05 → 5_04 · 5_07 → 5_06 · 5_09 → 5_10) 를 하던 중이면 내려놓는다. 앞 퀘스트를 끝냈으니 다음 퀘스트를 받으면 된다.
     *   5_09 (아르덴의 말) 만은 뒤 퀘스트 (5_10 셋째 줄) 의 앞머리가 되었다: 5_09 를 끝내고 5_10 을 하던 사람은 앞머리의 대화 (이사벨) 를 끝낸 것으로.
     * - 하던 종장 퀘스트의 진행 칸은 같은 목표끼리 옮긴다 (S9_OLD). 새 목표 (방벽 밑의 재 · 결계에 대는 결정 · 광전사) 는 0 부터.
     * - 새 구출 (5_08a 불 밖으로) 은 이그니스 (5_08) 를 이미 끝낸 사람에게 끝낸 것으로.
     * - 곶의 막 넷 (S9_OPEN) 은 종장을 끝낸 사람에게도 열어 둔다 (끝낸 것으로 치지 않음).
     */
    public static boolean migrateStory17(ServerPlayer p) {
        QuestData.Progress pr = prog(p);
        if (pr.flags.contains("story_v17")) return false;
        int n = 0;
        boolean read509 = pr.completed.contains("story_5_09");
        for (String id : S9_MERGED.keySet()) if (pr.active.remove(id) != null) n++;
        for (Map.Entry<String, int[]> e : pr.active.entrySet()) {
            QuestDef q = loaded.quests.get(e.getKey());
            if (q == null || !q.id.startsWith("story_5_")) continue;
            int[] old = e.getValue();
            List<String> was = S9_OLD.get(q.id);
            if (was == null) {
                if (old.length != q.objectives.size()) {
                    e.setValue(java.util.Arrays.copyOf(old, q.objectives.size()));
                    n++;
                }
                continue;
            }
            int[] fresh = remapProgress(q, old, was);
            if (q.id.equals("story_5_10") && read509) {
                for (int j = 0; j < q.objectives.size(); j++) {
                    QuestDef.Objective ob = q.objectives.get(j);
                    if (ob.type == QuestDef.Type.TALK && ob.target.equals("quest_order_archivist")) fresh[j] = Math.max(fresh[j], ob.count);
                }
            }
            e.setValue(fresh);
            n++;
        }
        if (pr.completed.contains("story_5_08") && loaded.quests.containsKey("story_5_08a") && pr.completed.add("story_5_08a")) {
            pr.active.remove("story_5_08a");
            n++;
        }
        pr.flags.add("story_v17");
        QuestData.get(p.server).dirty();
        return n > 0;
    }

    /** 이 아이템을 count 개 건넨다 (가방이 차면 발밑에). 건넸으면 1. */
    private static int giveStack(ServerPlayer p, String itemId, int count) {
        net.minecraft.world.item.Item item = net.minecraftforge.registries.ForgeRegistries.ITEMS.getValue(new ResourceLocation(itemId));
        if (item == null || item == net.minecraft.world.item.Items.AIR || count <= 0) return 0;
        net.minecraft.world.item.ItemStack st = new net.minecraft.world.item.ItemStack(item, count);
        if (!p.getInventory().add(st)) p.drop(st, false);
        return 1;
    }

    /** 가방에 없으면 하나 건넨다 (가방이 차면 발밑에). 건넸으면 1. */
    private static int giveOnce(ServerPlayer p, String itemId) {
        net.minecraft.world.item.Item item = net.minecraftforge.registries.ForgeRegistries.ITEMS.getValue(new ResourceLocation(itemId));
        if (item == null || item == net.minecraft.world.item.Items.AIR) return 0;
        if (p.getInventory().contains(new net.minecraft.world.item.ItemStack(item))) return 0;
        net.minecraft.world.item.ItemStack st = new net.minecraft.world.item.ItemStack(item);
        if (!p.getInventory().add(st)) p.drop(st, false);
        return 1;
    }

    private static int s1Pass(QuestData.Progress pr, List<String> ids) {
        int n = 0;
        for (String id : ids) {
            QuestDef q = loaded.quests.get(id);
            if (q == null || pr.completed.contains(id)) continue;
            pr.active.remove(id);
            pr.completed.add(id);
            pr.flags.addAll(q.rewardFlags);
            n++;
        }
        return n;
    }

    /** 4장이 새로 쓰였다 (3.38): 4장 도중이던 사람은 4장의 처음부터, 끝낸 사람은 끝낸 것으로. 한 번만 (story_v7 표식). */
    public static boolean migrateStory7(ServerPlayer p) {
        QuestData.Progress pr = prog(p);
        if (pr.flags.contains("story_v7")) return false;
        boolean ch4 = pr.flags.contains("story_ch4_done");
        int n = 0;
        if (!ch4) {
            for (String id : new ArrayList<>(pr.completed)) {
                if (id.startsWith("story_4_") && pr.completed.remove(id)) n++;
            }
            pr.active.keySet().removeIf(id -> id.startsWith("story_4_"));
            for (String f : List.of("seal_monstrosity", "seal_remnant", "seal_harbinger", "seal_leviathan", "seal_ender_guardian", "seal_maledictus",
                    "clue_eighth_king", "clue_altar_note", "erwin_betrayal", "ch4_feigned", "ch4_refused", "ch4_mal_afraid", "ch4_mal_brave")) pr.flags.remove(f);
        } else {
            for (QuestDef q : loaded.quests.values()) {
                if (q.id.startsWith("story_4_") && !pr.completed.contains(q.id)) {
                    pr.completed.add(q.id);
                    pr.active.remove(q.id);
                    pr.flags.addAll(q.rewardFlags);
                    n++;
                }
            }
            if (!pr.flags.contains("ch4_feigned") && !pr.flags.contains("ch4_refused")) pr.flags.add("ch4_refused");
            if (!pr.flags.contains("ch4_mal_afraid") && !pr.flags.contains("ch4_mal_brave")) pr.flags.add("ch4_mal_afraid");
        }
        pr.flags.add("story_v7");
        QuestData.get(p.server).dirty();
        return n > 0;
    }

    /** 종장이 새로 쓰였다 (3.39): 종장 도중이던 사람은 종장의 처음부터, 끝낸 사람은 끝낸 것으로. 한 번만 (story_v8 표식). */
    public static boolean migrateStory8(ServerPlayer p) {
        QuestData.Progress pr = prog(p);
        if (pr.flags.contains("story_v8")) return false;
        boolean fin = pr.flags.contains("story_done");
        int n = 0;
        if (!fin) {
            for (String id : new ArrayList<>(pr.completed)) {
                if (id.startsWith("story_5_") && pr.completed.remove(id)) n++;
            }
            pr.active.keySet().removeIf(id -> id.startsWith("story_5_"));
            for (String f : List.of("seal_ignis", "ignis_raid_story", "third_line_found", "fin_forgave", "fin_erased", "clue_gate_design", "clue_orel_chose")) pr.flags.remove(f);
        } else {
            for (QuestDef q : loaded.quests.values()) {
                if (q.id.startsWith("story_5_") && !pr.completed.contains(q.id) && !S9_OPEN.contains(q.id)) {   // 4.9.0: 곶의 막은 열어 둔다
                    pr.completed.add(q.id);
                    pr.active.remove(q.id);
                    pr.flags.addAll(q.rewardFlags);
                    n++;
                }
            }
            if (!pr.flags.contains("fin_forgave") && !pr.flags.contains("fin_erased")) pr.flags.add("fin_forgave");
            // 숨은 이야기(거울 속의 연대기)는 단계가 늘었다: 끝낸 사람도 새 단계(원본 읽기, 여덟 글자, 이름)는 직접 한다
        }
        // 예전 판에서 환술사를 이미 잠재운 사람(진짜 쪽을 가짐)은 새 판의 대면 단계까지 끝낸 것으로 한다
        if (pr.flags.contains("clue_true_page")) {
            for (String id : List.of("hidden_illusioner_2", "hidden_illusioner_3")) {
                if (loaded.quests.containsKey(id) && pr.completed.add(id)) pr.active.remove(id);
            }
        }
        pr.flags.add("story_v8");
        QuestData.get(p.server).dirty();
        return n > 0;
    }

    @SubscribeEvent
    public static void onLoginStale(net.minecraftforge.event.entity.player.PlayerEvent.PlayerLoggedInEvent event) {
        try {
            onLoginStale$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("QuestManager.onLoginStale", rtshop$t);
        }
    }

    private static void onLoginStale$safe(net.minecraftforge.event.entity.player.PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || !com.rtshop.util.Perm.op(p)) return;
        List<String> stale = new ArrayList<>(STALE_DEFAULTS);
        if (com.rtshop.story.Dialogue.stale) stale.add("dialogue.json");
        if (!UPDATED_DEFAULTS.isEmpty()) {
            p.sendSystemMessage(Component.literal(com.rtshop.story.StoryText.en(p)
                    ? "[RT Shop] Default quest files were replaced with this version's: " + String.join(", ", UPDATED_DEFAULTS) + " (the old files are in config/rtshop/backup)"
                    : "[RT Shop] 기본 퀘스트 파일을 새 판으로 바꿨습니다: " + String.join(", ", UPDATED_DEFAULTS)
                    + " (이전 파일은 config/rtshop/backup 에 있습니다)").withStyle(net.minecraft.ChatFormatting.GRAY));
        }
        if (stale.isEmpty()) return;
        p.sendSystemMessage(Component.literal(com.rtshop.story.StoryText.en(p)
                ? "[RT Shop] Default files that were edited by hand and so did not get this version's: " + String.join(", ", stale)
                + "  →  /rtshop defaults update all (your edits are kept in config/rtshop/backup)"
                : "[RT Shop] 직접 고친 파일이라 새 판이 적용되지 않은 기본 파일: " + String.join(", ", stale)
                + "  →  /rtshop defaults update all (고친 내용은 config/rtshop/backup 에 보관)").withStyle(net.minecraft.ChatFormatting.YELLOW));
    }

    @SubscribeEvent
    public static void onDefaultsCommand(net.minecraftforge.event.RegisterCommandsEvent event) {
        try {
            onDefaultsCommand$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("QuestManager.onDefaultsCommand", rtshop$t);
        }
    }

    private static void onDefaultsCommand$safe(net.minecraftforge.event.RegisterCommandsEvent event) {
        event.getDispatcher().register(net.minecraft.commands.Commands.literal("rtshop").then(net.minecraft.commands.Commands.literal("defaults").requires(s -> s.hasPermission(2))
                .executes(ctx -> {
                    List<String> stale = new ArrayList<>(STALE_DEFAULTS);
                    if (com.rtshop.story.Dialogue.stale) stale.add("dialogue.json");
                    ctx.getSource().sendSuccess(() -> Component.literal(stale.isEmpty()
                            ? com.rtshop.story.StoryText.pick(ctx.getSource(), "기본 퀘스트·대화 파일이 모두 이 판의 것입니다.", "Every default quest and dialogue file is this version's.")
                            : com.rtshop.story.StoryText.pick(ctx.getSource(), "직접 고쳐서 새 판을 받지 못한 파일: ", "Files edited by hand that did not get this version's: ")
                            + String.join(", ", stale) + "  (/rtshop defaults update all)"), false);
                    return 1;
                })
                .then(net.minecraft.commands.Commands.literal("update").then(net.minecraft.commands.Commands.argument("file", com.mojang.brigadier.arguments.StringArgumentType.word())
                        .suggests((ctx, b) -> net.minecraft.commands.SharedSuggestionProvider.suggest(List.of("all", "story.json", "npcs.json", "tutorial.json", "job_quests.json", "dialogue.json"), b))
                        .executes(ctx -> {
                            String name = com.mojang.brigadier.arguments.StringArgumentType.getString(ctx, "file");
                            int n = 0;
                            try {
                                if (!name.equals("dialogue.json")) n += refreshDefaults(dir(), name);
                                if (name.equals("dialogue.json") || name.equals("all")) n += com.rtshop.story.Dialogue.forceDefault() ? 1 : 0;
                            } catch (Exception e) {
                                ctx.getSource().sendFailure(Component.literal(com.rtshop.story.StoryText.pick(ctx.getSource(), "바꾸지 못했습니다: ", "Could not replace them: ") + e));
                                return 0;
                            }
                            reload();
                            int fn = n;
                            ctx.getSource().sendSuccess(() -> Component.literal(com.rtshop.story.StoryText.pick(ctx.getSource(),
                                    "기본 파일 " + fn + "개를 새 판으로 바꿨습니다. 이전 파일은 config/rtshop/backup 에 있습니다.",
                                    "Replaced " + fn + " default file(s) with this version's. The old files are in config/rtshop/backup.")), true);
                            return n;
                        })))));
    }

    /**
     * 3.63: 판이 바뀌며 목표가 늘어난 퀘스트를 하던 중인 사람의 진행 배열을 새 길이에 맞춘다 (늘어난 목표는 0 에서 시작).
     * 전에는 배열이 짧아 새 목표의 진행이 적히지 않았고, 포기 후 다시 받아야 했다. 맞춘 퀘스트 수를 돌려준다.
     */
    public static int fitProgress(ServerPlayer p) {
        QuestData.Progress pr = prog(p);
        int n = 0;
        for (Map.Entry<String, int[]> e : new ArrayList<>(pr.active.entrySet())) {
            QuestDef q = loaded.quests.get(e.getKey());
            if (q == null || e.getValue() == null || e.getValue().length >= q.objectives.size()) continue;
            int[] old = e.getValue();
            int[] fit = new int[q.objectives.size()];
            // 3.85: 앞에 끼워 넣은 목표가 있는 퀘스트의 옛 진행은 그만큼 뒤로 민다 (옛 목표의 진행이 새 목표로 옮겨 붙지 않게)
            int shift = q.prepended > 0 && old.length + q.prepended <= fit.length ? q.prepended : 0;
            System.arraycopy(old, 0, fit, shift, Math.min(old.length, fit.length - shift));
            pr.active.put(e.getKey(), fit);
            n++;
        }
        if (n > 0) QuestData.get(p.server).dirty();
        return n;
    }

    /** 점검용: 진행 중인 퀘스트의 진행 배열을 옛 판처럼 짧게 만든다. */
    public static void shortenForTest(ServerPlayer p, String questId, int len) {
        int[] pg = prog(p).active.get(questId);
        if (pg != null && len < pg.length) prog(p).active.put(questId, java.util.Arrays.copyOf(pg, len));
    }

    @SubscribeEvent
    public static void onLoginMigrate(net.minecraftforge.event.entity.player.PlayerEvent.PlayerLoggedInEvent event) {
        try {
            onLoginMigrate$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("QuestManager.onLoginMigrate", rtshop$t);
        }
    }

    private static void onLoginMigrate$safe(net.minecraftforge.event.entity.player.PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer lp) {
            fitProgress(lp);
            try {
                grantLateRewards(lp);   // 3.86 (M-21): 전에 끝낸 직업 퀘스트의 스킬북
            } catch (Throwable t) {
                RtShop.LOGGER.warn("[rtshop] 늦게 생긴 퀘스트 보상을 주지 못했습니다", t);
            }
        }
        if (event.getEntity() instanceof ServerPlayer p && loaded.quests.containsKey("story_1_01")) {
            migrateStory(p);
            migrateStory4(p);
            migrateStory5(p);
            migrateStory6(p);
            migrateStory7(p);
            migrateStory8(p);
            migrateStory9(p);
            migrateStory10(p);
            migrateStory11(p);
            migrateStory12(p);
            migrateStory13(p);
            migrateStory14(p);
            migrateStory15(p);
            migrateStory16(p);
            migrateStory17(p);
        }
    }

    /** 받을 수 있는 조건(선행 퀘스트·표식)을 만족하는가. 이미 완료했거나 진행 중이면 false. */
    public static boolean isAvailable(ServerPlayer p, QuestDef q) {
        QuestData.Progress pr = prog(p);
        if (pr.completed.contains(q.id) || pr.active.containsKey(q.id)) {
            return false;
        }
        for (String r : q.requires) {
            if (!pr.completed.contains(r)) {
                return false;
            }
        }
        for (String f : q.requiresFlags) {
            // 4.2.0: "job:<직업>" 은 저장된 표식이 아니라 지금 전투 · 생활 직업 (전직 의뢰는 그 직업일 때만)
            if (f.startsWith("job:") ? !jobNow(p, f.substring(4)) : !pr.flags.contains(f)) {
                return false;
            }
        }
        for (String f : q.blockedByFlags) {
            if (f.startsWith("job:") ? jobNow(p, f.substring(4)) : pr.flags.contains(f)) {
                return false;
            }
        }
        return true;
    }

    /** 4.2.0: 지금 그 직업인가 (전투 · 생활 어느 칸이든). */
    public static boolean jobNow(ServerPlayer p, String job) {
        com.rtshop.job.JobData.Entry e = com.rtshop.job.Jobs.entry(p);
        return job.equals(e.combat) || job.equals(e.life);
    }

    // ------------------------------------------------------------------ 목표 계산

    private static boolean itemMatches(ItemStack s, String target) {
        if (s.isEmpty()) {
            return false;
        }
        // 3.87: "가,나,다" = 그 가운데 하나
        if (target.indexOf(',') > 0 && !target.startsWith("weapon:")) {
            for (String part : target.split(",")) {
                if (!part.isBlank() && itemMatches(s, part.trim())) return true;
            }
            return false;
        }
        // 3.87: "weapon:sword,axe" = 직업 설정의 무기 분류가 그 종류인 아무 무기, "weapon:shield" = 방패
        if (target.startsWith("weapon:")) {
            String type;
            try {
                type = com.rtshop.job.JobConfig.get().baseWeaponType(s);
            } catch (Throwable t) {
                type = "";
            }
            for (String w : target.substring("weapon:".length()).split(",")) {
                String k = w.trim();
                if (k.equals("shield") ? s.canPerformAction(net.minecraftforge.common.ToolActions.SHIELD_BLOCK) : k.equals(type)) return true;
            }
            return false;
        }
        if (target.startsWith("#")) {
            return s.is(TagKey.create(Registries.ITEM, new ResourceLocation(target.substring(1))));
        }
        ResourceLocation key = ForgeRegistries.ITEMS.getKey(s.getItem());
        return key != null && key.toString().equals(target);
    }

    public static int countItems(ServerPlayer p, String target) {
        long n = 0;
        for (ItemStack s : p.getInventory().items) {
            if (itemMatches(s, target) && !LoanGear.is(s)) {   // 3.97.0: 대여 장비는 납품하지 않는다
                n += s.getCount();
            }
        }
        for (ItemStack s : p.getInventory().offhand) {
            if (itemMatches(s, target) && !LoanGear.is(s)) {
                n += s.getCount();
            }
        }
        return (int) Math.min(Integer.MAX_VALUE, n);
    }

    public static void takeItems(ServerPlayer p, String target, int amount) {
        int left = amount;
        for (ItemStack s : p.getInventory().items) {
            if (left <= 0) {
                return;
            }
            if (itemMatches(s, target) && !LoanGear.is(s)) {
                int t = Math.min(left, s.getCount());
                s.shrink(t);
                left -= t;
            }
        }
        for (ItemStack s : p.getInventory().offhand) {
            if (left <= 0) {
                return;
            }
            if (itemMatches(s, target) && !LoanGear.is(s)) {
                int t = Math.min(left, s.getCount());
                s.shrink(t);
                left -= t;
            }
        }
    }

    /** 목표 i 의 현재 수치 (납품·지불은 지금 가진 양, 나머지는 저장된 진행도). */
    private static int current(ServerPlayer p, QuestDef.Objective ob, int stored) {
        return switch (ob.type) {
            case DELIVER -> Math.min(ob.count, countItems(p, ob.target));
            case PAY -> (int) Math.min(ob.count, Economy.wallet(p));
            default -> Math.min(ob.count, stored);
        };
    }

    private static boolean allDone(ServerPlayer p, QuestDef q, int[] progress) {
        for (int i = 0; i < q.objectives.size(); i++) {
            QuestDef.Objective ob = q.objectives.get(i);
            int stored = progress != null && i < progress.length ? progress[i] : 0;
            if (current(p, ob, stored) < ob.count) {
                return false;
            }
        }
        return true;
    }

    /** 지금 진행 중인 퀘스트가 부르는 나선의 심연 층 가운데 가장 높은 층 (없으면 0). 표식 목표 abyss_floor_N 을 아직 못 채운 것만. */
    public static int storyAbyssFloor(ServerPlayer p) {
        int best = 0;
        QuestData.Progress pr = prog(p);
        for (Map.Entry<String, int[]> e : pr.active.entrySet()) {
            QuestDef q = loaded.quests.get(e.getKey());
            if (q == null) continue;
            for (QuestDef.Objective ob : q.objectives) {
                if (ob.type == QuestDef.Type.FLAG && ob.target.startsWith("abyss_floor_") && !pr.flags.contains(ob.target)) {
                    try {
                        best = Math.max(best, Integer.parseInt(ob.target.substring("abyss_floor_".length())));
                    } catch (NumberFormatException ignored) {
                    }
                }
            }
        }
        return best;
    }

    /** 진행 중인 퀘스트의 목표를 다 채웠는가 (보고만 남았는가). */
    public static boolean objectivesDone(ServerPlayer p, String questId) {
        QuestDef q = loaded.quests.get(questId);
        int[] pg = prog(p).active.get(questId);
        return q != null && pg != null && allDone(p, q, pg);
    }

    // ------------------------------------------------------------------ 화면용 정보

    /** 3.87: 상점 ID → 화면에 쓸 상인 이름 (그 사람 언어로). 없는 상점이면 ID 그대로. */
    static String shopWho(ServerPlayer p, String shopId) {
        com.rtshop.shop.ShopData d = com.rtshop.shop.ShopServer.shops().get(shopId);
        if (d == null) return shopId;
        String who = d.npcName == null || d.npcName.isEmpty() ? d.title : d.npcName;
        return com.rtshop.story.StoryText.t(p, who);
    }

    private static QuestView view(ServerPlayer p, QuestDef q, int state, int[] progress) {
        List<QuestView.ObjView> objs = new ArrayList<>();
        for (int i = 0; i < q.objectives.size(); i++) {
            QuestDef.Objective ob = q.objectives.get(i);
            int stored = progress != null && i < progress.length ? progress[i] : 0;
            int cur = state == QuestView.AVAILABLE ? 0 : state == QuestView.DONE ? ob.count : current(p, ob, stored);
            String text = ob.text;
            String target = ob.target;
            if (text.isEmpty() && ob.type == QuestDef.Type.TALK) {
                text = npcName(ob.target);
            } else if (text.isEmpty() && ob.type == QuestDef.Type.VISIT) {
                text = ob.x + ", " + ob.y + ", " + ob.z;
            }
            // 3.87: 무기 조건 · 상점은 target 뒤에 "@" 로 붙여 보낸다 (화면이 "몬스터 처치 (검)", "빵 팔기 (식당 주인)" 처럼 쓴다)
            if (ob.type == QuestDef.Type.KILL && !ob.with.isEmpty()) {
                target = target + "@" + ob.with;
            } else if ((ob.type == QuestDef.Type.BUY || ob.type == QuestDef.Type.SELL) && !ob.at.isEmpty()) {
                target = target + "@" + shopWho(p, ob.at);
            }
            objs.add(new QuestView.ObjView(ob.type.ordinal(), target, com.rtshop.story.StoryText.t(p, text), cur, ob.count));
        }
        List<QuestView.RewardItem> items = new ArrayList<>();
        for (QuestDef.ItemReward ir : q.rewardItems) {
            items.add(new QuestView.RewardItem(ir.spec(), ir.count));
        }
        List<String> choices = new ArrayList<>();
        for (QuestDef.Choice c : q.choices) {
            choices.add(com.rtshop.story.StoryText.t(p, c.text));
        }
        String text = switch (state) {
            case QuestView.AVAILABLE -> q.intro;
            case QuestView.READY, QuestView.DONE -> q.done.isEmpty() ? q.progress : q.done;
            default -> q.progress.isEmpty() ? q.intro : q.progress;
        };
        String who = state == QuestView.AVAILABLE ? q.giver : q.turnInNpc();
        // 기억의 문: 아직 못 잡은 이야기 보스가 목표면 [보스전 입장]
        String arena = "";
        if (state == QuestView.ACTIVE) {
            for (int i = 0; i < q.objectives.size(); i++) {
                QuestDef.Objective ob = q.objectives.get(i);
                if (ob.type == QuestDef.Type.KILL && objs.get(i).cur() < ob.count && com.rtshop.story.StoryArena.supports(ob.target)) {
                    arena = ob.target;
                    break;
                }
            }
        }
        // 3.95.0 (FB-1): 건너뛸 때의 요약(메모 28) · 보스 공략 메모(메모 25)
        String summary = q.summary == null || q.summary.isEmpty() ? "" : com.rtshop.story.StoryText.t(p, q.summary);
        String note = state == QuestView.DONE ? "" : com.rtshop.story.BossNotes.forQuest(p, q);
        if (state != QuestView.DONE) {
            String loan = LoanGear.note(p, q, state != QuestView.AVAILABLE);   // 3.97.0: 대여 장비 안내
            if (!loan.isEmpty()) note = note.isEmpty() ? loan : note + " " + loan;
        }
        return new QuestView(q.id, com.rtshop.story.StoryText.t(p, q.title), com.rtshop.story.StoryText.t(p, q.chain), state,
                com.rtshop.story.StoryText.t(p, text), objs, q.rewardGold, items, choices,
                who == null || who.isEmpty() ? "" : com.rtshop.story.StoryText.t(p, npcName(who)), arena, summary, note);
    }

    /** 한 NPC 앞에서 보일 퀘스트 목록. */
    public static List<QuestView> viewsFor(ServerPlayer p, String npcKey) {
        QuestData.Progress pr = prog(p);
        List<QuestView> out = new ArrayList<>();
        for (QuestDef q : loaded.quests.values()) {
            int[] pg = pr.active.get(q.id);
            if (pg != null) {
                if (!q.giver.equals(npcKey) && !q.turnInNpc().equals(npcKey)) {
                    continue;
                }
                boolean ready = allDone(p, q, pg) && q.turnInNpc().equals(npcKey);
                out.add(view(p, q, ready ? QuestView.READY : QuestView.ACTIVE, pg));
            } else if (q.giver.equals(npcKey) && isAvailable(p, q) && !jobQuestSettled(p, q)) {
                // 3.85 (사용자 11-29 M-41 "직업 선행 퀘스트를 선택하면 다른 직업의 선행 퀘스트는 표시되지 않도록", M-6): 받을 수 없는 다른 직업의 선행 퀘스트는 목록에 보이지 않는다
                out.add(view(p, q, QuestView.AVAILABLE, null));
            }
        }
        sortViews(out);
        return out;
    }

    /**
     * 3.85 (사용자 11-29 M-14 · M-40 "퀘스트 우선순위에 따라 다음 퀘스트와 진행중인 퀘스트 표시"): 메인 이야기 → 처음 안내 → 직업 선행 → 그 밖 → 숨은 이야기,
     * 같은 갈래 안에서는 이야기의 차례(order) 순.
     */
    public static int priorityClass(QuestDef q) {
        if (q == null) return 9;
        if (q.id.startsWith("story_")) return 0;
        if (q.id.startsWith("tutorial")) return 1;
        if (q.id.startsWith("job_")) return 2;
        if (q.id.startsWith("hidden")) return 4;
        return 3;
    }

    public static final java.util.Comparator<QuestDef> PRIORITY = java.util.Comparator.comparingInt(QuestManager::priorityClass).thenComparingInt(q -> q.order);

    /** 같은 상태(진행 중 · 받을 수 있음 …)끼리 우선순위대로 (상태의 순서는 그대로). */
    private static void sortViews(List<QuestView> views) {
        java.util.List<QuestView> copy = new ArrayList<>(views);
        copy.sort(java.util.Comparator.comparingInt((QuestView v) -> stateRank(v.state())).thenComparing(v -> loaded.quests.get(v.id()), java.util.Comparator.nullsLast(PRIORITY)));
        views.clear();
        views.addAll(copy);
    }

    private static int stateRank(int state) {
        return state == QuestView.READY ? 0 : state == QuestView.ACTIVE ? 1 : state == QuestView.AVAILABLE ? 2 : 3;
    }

    /** 클라이언트에서 번역할 글: \u0001키\u0002인자\u0002인자... (전용 서버에는 모드 번역이 없다). */
    public static String tr(String key, String... args) {
        StringBuilder b = new StringBuilder("\u0001").append(key);
        for (String a : args) b.append('\u0002').append(a);
        return b.toString();
    }

    /** 이 NPC 가 주거나 받는 퀘스트가 하나라도 정의돼 있는가. */
    public static boolean hasQuests(String npcKey) {
        for (QuestDef q : loaded.quests.values()) {
            if (q.giver.equals(npcKey) || q.turnInNpc().equals(npcKey)) {
                return true;
            }
        }
        return false;
    }

    /** 지금 받을 퀘스트가 없을 때: 이 NPC 의 다음 퀘스트를 열려면 무엇을 먼저 해야 하는지. 없으면 "". */
    public static String lockedHint(ServerPlayer p, String npcKey) {
        QuestData.Progress pr = prog(p);
        for (QuestDef q : loaded.quests.values()) {
            if (!q.giver.equals(npcKey) || pr.completed.contains(q.id) || pr.active.containsKey(q.id)) {
                continue;
            }
            boolean otherJob = false;   // 4.2.0: 다른 직업의 전직 의뢰 ("job:<직업>")는 귀띔하지 않는다 (그 사람은 받을 일이 없음)
            for (String f : q.requiresFlags) if (f.startsWith("job:") && !jobNow(p, f.substring(4))) otherJob = true;
            if (otherJob) continue;
            for (String r : q.requires) {
                if (pr.completed.contains(r)) {
                    continue;
                }
                QuestDef need = loaded.quests.get(r);
                if (need == null) {
                    continue;
                }
                // 사슬의 맨 앞(아직 끝내지 않은 가장 이른 퀘스트)까지 거슬러 올라간다
                for (int guard = 0; guard < 32; guard++) {
                    QuestDef prev = null;
                    for (String r2 : need.requires) {
                        QuestDef d = loaded.quests.get(r2);
                        if (d != null && !pr.completed.contains(r2)) {
                            prev = d;
                            break;
                        }
                    }
                    if (prev == null) {
                        break;
                    }
                    need = prev;
                }
                String who = need.giver.isEmpty() ? "" : npcName(need.giver);
                return tr(pr.active.containsKey(need.id) ? "rtshop.quest.locked_active" : "rtshop.quest.locked_hint",
                        com.rtshop.story.StoryText.t(p, q.title), com.rtshop.story.StoryText.t(p, need.title), com.rtshop.story.StoryText.t(p, who));
            }
            if (!q.requiresFlags.isEmpty()) {
                return tr("rtshop.quest.locked_flag", com.rtshop.story.StoryText.t(p, q.title));
            }
        }
        return "";
    }

    /** 수첩: 진행 중 → 지금 받을 수 있는 것 → 끝낸 것. 내용은 어디서나 볼 수 있고, 받기·완료·포기는 그 NPC 앞에서만. */
    public static List<QuestView> journalViews(ServerPlayer p) {
        QuestData.Progress pr = prog(p);
        List<QuestView> out = new ArrayList<>();
        // 3.85 (M-14 · M-40): 진행 중인 것과 받을 수 있는 것은 우선순위대로 (메인 이야기 먼저)
        List<QuestDef> sorted = new ArrayList<>(loaded.quests.values());
        sorted.sort(PRIORITY);
        for (QuestDef q : sorted) {
            int[] pg = pr.active.get(q.id);
            if (pg != null) {
                out.add(view(p, q, allDone(p, q, pg) ? QuestView.READY : QuestView.ACTIVE, pg));
            }
        }
        for (QuestDef q : sorted) {
            // 3.85 (M-41 · M-6): 받을 수 없는 다른 직업의 선행 퀘스트는 수첩의 '받을 수 있음'에도 보이지 않는다
            // 4.2.0: 2차 전직 의뢰 (giver promo) 는 전직 카드에서만 받으므로 수첩의 '받을 수 있음'에 넣지 않는다
            if (!pr.active.containsKey(q.id) && !q.giver.isEmpty() && !"promo".equals(q.giver) && isAvailable(p, q) && !jobQuestSettled(p, q)) {
                out.add(view(p, q, QuestView.AVAILABLE, null));
            }
        }
        List<QuestView> done = new ArrayList<>();
        for (QuestDef q : loaded.quests.values()) {
            if (pr.completed.contains(q.id) && !pr.active.containsKey(q.id)) {
                done.add(view(p, q, QuestView.DONE, null));
            }
        }
        java.util.Collections.reverse(done); // 최근에 가까운 것부터
        out.addAll(done);
        return out;
    }

    private static void send(ServerPlayer p, String npcKey, String title, String greeting, List<QuestView> views, boolean journal) {
        Session s = SESSIONS.get(p.getUUID());
        boolean remote = !journal && s != null && s.entityId() == REMOTE && npcKey != null && npcKey.equals(s.npcKey());
        List<String[]> next = remoteOn() ? nextTalks(p, npcKey) : List.of();
        // 3.96.0 (FB-1 2단계): 대화 카메라 · 초상 · 만화 칸 — 그 NPC 의 엔티티 · 모습, 글에 나오는 사람의 모습
        int entity = !journal && s != null && npcKey != null && npcKey.equals(s.npcKey()) ? s.entityId() : -1;
        String look = journal || npcKey == null ? "" : com.rtshop.npc.NpcLooks.lookForKey(p, npcKey);
        List<String[]> looks = List.of();
        if (!journal) {
            List<String> texts = new ArrayList<>();
            for (QuestView v : views) if (v.state() != QuestView.DONE) texts.add(v.text());
            looks = com.rtshop.npc.NpcLooks.speakerLooks(p, texts);
        }
        ShopNet.CHANNEL.send(PacketDistributor.PLAYER.with(() -> p),
                new QuestOpenPacket(npcKey == null ? "" : npcKey, com.rtshop.story.StoryText.t(p, title), com.rtshop.story.StoryText.t(p, greeting), journal, views,
                        remote, next, entity, look, looks));
    }

    private static void refresh(ServerPlayer p) {
        Session s = SESSIONS.get(p.getUUID());
        if (s != null && s.npcKey() != null) {
            sendDialog(p, s.npcKey());
        } else {
            send(p, null, com.rtshop.story.StoryText.pick(p, "퀘스트 수첩", "Quest Journal"), "", journalViews(p), true);
        }
    }

    private static void sendDialog(ServerPlayer p, String npcKey) {
        String greeting = "";
        if (npcKey.startsWith("quest_")) {
            NpcDef n = loaded.npcs.get(npcKey.substring(6));
            if (n != null) {
                greeting = n.greeting;
            }
        }
        Session ss = SESSIONS.get(p.getUUID());
        boolean remote = ss != null && ss.entityId() == REMOTE && npcKey.equals(ss.npcKey());
        List<QuestView> views = remote ? remoteViews(p, npcKey) : viewsFor(p, npcKey);
        if (remote) greeting = "";   // 멀리서는 인사 없이 바로 이야기로
        if (views.isEmpty() && !remote) {
            String hint = lockedHint(p, npcKey);
            if (!hint.isEmpty()) {
                greeting = greeting.isEmpty() ? hint : greeting + "\n\n" + hint;
            }
        }
        send(p, npcKey, npcName(npcKey), greeting, views, false);
    }

    // ------------------------------------------------------------------ 대화 / 수첩 열기

    /** NPC 와 대화: TALK 목표를 채우고 퀘스트 창을 연다. */
    public static void openDialog(ServerPlayer p, String npcKey, int entityId) {
        SESSIONS.put(p.getUUID(), new Session(npcKey, entityId));
        onTalk(p, npcKey);
        sendDialog(p, npcKey);
    }

    /** 채팅의 [퀘스트 보기] 를 눌렀을 때: 가까이 있는 NPC 의 퀘스트 창을 연다. */
    public static boolean openFromLink(ServerPlayer p, int entityId) {
        Entity e = p.level().getEntity(entityId);
        double r = EconomyConfig.get().npcRange + 2;
        String key = e == null ? null : npcKey(e);
        if (key == null || !e.isAlive() || e.distanceToSqr(p) > r * r) {
            com.rtshop.notice.Notice.send(p, Component.translatable("rtshop.quest.too_far"));
            return false;
        }
        openDialog(p, key, entityId);
        return true;
    }

    public static void openJournal(ServerPlayer p) {
        SESSIONS.put(p.getUUID(), new Session(null, -1));
        send(p, null, com.rtshop.story.StoryText.pick(p, "퀘스트 수첩", "Quest Journal"), "", journalViews(p), true);
    }

    private static boolean sessionOk(ServerPlayer p, Session s) {
        if (s == null || s.npcKey() == null) {
            return false;
        }
        if (s.entityId() < 0) {
            return true; // 관리자 명령어로 연 경우
        }
        Entity e = p.level().getEntity(s.entityId());
        double r = EconomyConfig.get().npcRange;
        return e != null && e.isAlive() && e.distanceToSqr(p) <= r * r;
    }

    // ------------------------------------------------------------------ 행동

    /** 화면에서 온 요청 (수락 / 완료 / 포기). */
    public static void handleAction(ServerPlayer p, int action, String questId, int choice) {
        Session s = SESSIONS.get(p.getUUID());
        switch (action) {
            case QuestActionPacket.ACCEPT -> {
                if (!sessionOk(p, s)) {
                    com.rtshop.notice.Notice.send(p, Component.translatable("rtshop.quest.too_far"));
                    return;
                }
                // 3.95.0 (FB-1): 멀리서는 앞 퀘스트에 이어지는 다음 의뢰만 (처음 의뢰는 찾아가서)
                if (s.entityId() == REMOTE && !chainNext(p, loaded.quests.get(questId))) {
                    com.rtshop.notice.Notice.send(p, Component.translatable("rtshop.quest.remote_first"));
                    return;
                }
                if (accept(p, questId, s.npcKey()) && afterAccept(p, questId, s)) {
                    return;   // 대화 장면이 열렸다 (다 본 뒤에 퀘스트 창이 다시 열린다)
                }
            }
            case QuestActionPacket.TURN_IN -> {
                if (!sessionOk(p, s)) {
                    com.rtshop.notice.Notice.send(p, Component.translatable("rtshop.quest.too_far"));
                    return;
                }
                turnIn(p, questId, s.npcKey(), choice);
            }
            case QuestActionPacket.ABANDON -> abandon(p, questId);
            default -> {
            }
        }
        refresh(p);
    }

    /** 퀘스트 수락. 실패하면 이유를 알리고 false. */
    public static boolean accept(ServerPlayer p, String questId, String npcKey) {
        QuestDef q = loaded.quests.get(questId);
        if (q == null || (npcKey != null && !q.giver.equals(npcKey))) {
            com.rtshop.notice.Notice.send(p, Component.translatable("rtshop.quest.unknown"));
            return false;
        }
        if (!isAvailable(p, q)) {
            com.rtshop.notice.Notice.send(p, Component.translatable("rtshop.quest.not_available"));
            return false;
        }
        QuestData.Progress pr = prog(p);
        if (pr.active.size() >= MAX_ACTIVE) {
            com.rtshop.notice.Notice.send(p, Component.translatable("rtshop.quest.too_many", MAX_ACTIVE));
            return false;
        }
        // 직업 선행 퀘스트는 전투·생활 직업마다 한 직업씩만 진행한다
        String jobId = jobOf(q.id);
        if (jobId != null) {
            // 이미 그 칸(전투/생활)에 직업이 있으면 다른 직업의 선행 퀘스트는 할 수 없다
            String has = hasOtherJob(p, jobId);
            if (has != null) {
                com.rtshop.job.JobConfig.JobDef hd = com.rtshop.job.JobConfig.get().jobs.get(has);
                com.rtshop.notice.Notice.send(p, Component.translatable("rtshop.quest.job_has", hd == null ? has : hd.name));
                return false;
            }
            String busy = busyJob(pr, jobId);
            if (busy != null) {
                com.rtshop.job.JobConfig.JobDef bd = com.rtshop.job.JobConfig.get().jobs.get(busy);
                com.rtshop.notice.Notice.send(p, Component.translatable("rtshop.quest.job_busy", bd == null ? busy : bd.name));
                return false;
            }
            pr.flags.remove(JOB_PAUSED + jobId);
        }
        pr.active.put(q.id, new int[q.objectives.size()]);
        QuestData.get(p.server).dirty();
        com.rtshop.story.Dialogue.hear(p, q.intro);   // 3.75.0 (W-25): 퀘스트 글에서 들은 이야기
        com.rtshop.notice.Notice.send(p, Component.translatable("rtshop.quest.accepted", com.rtshop.story.StoryText.t(p, q.title)));
        // 3.88 (사용자 11-29 15:50, N-21): 초보 농지는 농부 선행 퀘스트를 시작할 때 바로 준다 (농부가 될 때까지 기다리지 않음)
        if (jobId != null) com.rtshop.land.StarterPlots.check(p);
        com.rtshop.story.StagedStructures.scan(p); // 이 퀘스트가 가리키는 이야기 건축물이 새 지형에 생기기 시작한다
        scene(p, q.sceneAccept);
        // 이미 조건을 채운 상태(방문 위치에 서 있음 등)를 바로 반영
        checkVisits(p);
        try {
            LoanGear.questStarted(p, q);   // 3.97.0 (EC-4): 장마다 큰 보스 퀘스트는 한 단계 위의 장비를 빌려준다
        } catch (Throwable t) {
            RtShop.LOGGER.warn("[rtshop] 대여 장비를 주지 못했습니다: {}", t.toString());
        }
        return true;
    }

    public static boolean abandon(ServerPlayer p, String questId) {
        QuestData.Progress pr = prog(p);
        if (pr.active.remove(questId) == null) {
            return false;
        }
        QuestDef q = loaded.quests.get(questId);
        com.rtshop.notice.Notice.send(p, Component.translatable("rtshop.quest.abandoned", q == null ? questId : com.rtshop.story.StoryText.t(p, q.title)));
        try {
            com.rtshop.story.Spots.forgetQuest(p, q);
        } catch (Throwable ignored) {
        }
        try {
            LoanGear.questEnded(p, questId, false);   // 3.97.0: 빌린 장비를 돌려받는다
        } catch (Throwable t) {
            RtShop.LOGGER.warn("[rtshop] 대여 장비를 거두지 못했습니다: {}", t.toString());
        }
        String jobId = jobOf(questId);
        if (jobId != null) {
            // 이 직업의 선행 퀘스트를 그만둔다: 다른 직업의 선행 퀘스트를 받을 수 있다 (다시 받으면 이어서 진행)
            pr.flags.add(JOB_PAUSED + jobId);
            com.rtshop.notice.Notice.send(p, Component.translatable("rtshop.quest.job_paused"));
        }
        QuestData.get(p.server).dirty();
        return true;
    }

    // ------------------------------------------------------------------ 직업 선행 퀘스트: 전투·생활 직업마다 하나씩

    private static final String JOB_PAUSED = "_job_paused_";
    private static final java.util.regex.Pattern JOB_QUEST = java.util.regex.Pattern.compile("^job_([a-z0-9_]+?)_(\\d+)$");

    /** 직업 선행 퀘스트면 그 직업 ID, 아니면 null. */
    public static String jobOf(String questId) {
        java.util.regex.Matcher m = JOB_QUEST.matcher(questId == null ? "" : questId);
        if (!m.matches()) return null;
        String id = m.group(1);
        return com.rtshop.job.JobConfig.get().jobs.containsKey(id) ? id : null;
    }

    /** 이 직업의 선행 퀘스트를 진행 중인가 (받아 둔 단계가 있거나, 몇 단계를 깼고 그만두지 않았으며 아직 직업을 열지 않음). */
    public static boolean jobInProgress(QuestData.Progress pr, String jobId) {
        com.rtshop.job.JobConfig.JobDef d = com.rtshop.job.JobConfig.get().jobs.get(jobId);
        if (d == null || (!d.unlockFlag.isEmpty() && pr.flags.contains(d.unlockFlag))) return false;
        for (String a : pr.active.keySet()) if (jobId.equals(jobOf(a))) return true;
        if (pr.flags.contains(JOB_PAUSED + jobId)) return false;
        for (String c : pr.completed) if (jobId.equals(jobOf(c))) return true;
        return false;
    }

    /**
     * 3.88 (N-21): 이 직업의 길에 들어섰는가 — 선행 퀘스트를 받아 두었거나, 몇 단계를 깼거나, 잠시 그만둬 두었거나(다시 받으면 이어짐),
     * 끝까지 깨서 직업을 열었거나(아직 고르기 전), 그 직업을 내려놓았다(돌아오면 무료). 초보 농지를 선행 퀘스트를 시작할 때 주고,
     * 다른 생활 직업을 고르기 전까지는 두려고.
     */
    public static boolean jobChainTouched(ServerPlayer p, String jobId) {
        if (jobId == null || jobId.isEmpty()) return false;
        com.rtshop.job.JobConfig.JobDef d = com.rtshop.job.JobConfig.get().jobs.get(jobId);
        if (d == null) return false;
        QuestData.Progress pr = prog(p);
        for (String a : pr.active.keySet()) if (jobId.equals(jobOf(a))) return true;
        for (String c : pr.completed) if (jobId.equals(jobOf(c))) return true;
        if (pr.flags.contains(JOB_PAUSED + jobId)) return true;
        if (!d.unlockFlag.isEmpty() && pr.flags.contains(d.unlockFlag)) return true;
        return jobId.equals(com.rtshop.job.Jobs.entry(p).last(d.slot));
    }

    /** jobId 의 선행 퀘스트를 받으려 할 때, 같은 칸(전투/생활)에서 이미 진행 중인 다른 직업 (없으면 null). */
    /** 그 직업과 같은 칸에 이미 다른 직업이 있으면 그 직업 ID. */
    public static String hasOtherJob(ServerPlayer p, String jobId) {
        com.rtshop.job.JobConfig.JobDef me = com.rtshop.job.JobConfig.get().jobs.get(jobId);
        if (me == null) return null;
        String cur = com.rtshop.job.Jobs.entry(p).get(me.slot);
        return cur == null || cur.isEmpty() || cur.equals(jobId) ? null : cur;
    }

    public static String busyJob(QuestData.Progress pr, String jobId) {
        com.rtshop.job.JobConfig cfg = com.rtshop.job.JobConfig.get();
        com.rtshop.job.JobConfig.JobDef me = cfg.jobs.get(jobId);
        if (me == null) return null;
        for (com.rtshop.job.JobConfig.JobDef d : cfg.jobs.values()) {
            if (d.id.equals(jobId) || !d.slot.equals(me.slot)) continue;
            if (jobInProgress(pr, d.id)) return d.id;
        }
        return null;
    }

    /** 퀘스트 완료. npcKey 가 null 이면 NPC 확인을 건너뛴다 (명령어/점검용). */
    public static boolean turnIn(ServerPlayer p, String questId, String npcKey, int choice) {
        QuestDef q = loaded.quests.get(questId);
        QuestData.Progress pr = prog(p);
        int[] pg = pr.active.get(questId);
        if (q == null || pg == null) {
            com.rtshop.notice.Notice.send(p, Component.translatable("rtshop.quest.unknown"));
            return false;
        }
        if (npcKey != null && !q.turnInNpc().equals(npcKey)) {
            com.rtshop.notice.Notice.send(p, Component.translatable("rtshop.quest.wrong_npc", npcName(q.turnInNpc())));
            return false;
        }
        if (!allDone(p, q, pg)) {
            com.rtshop.notice.Notice.send(p, Component.translatable("rtshop.quest.not_done"));
            return false;
        }
        if (!q.choices.isEmpty() && (choice < 0 || choice >= q.choices.size())) {
            com.rtshop.notice.Notice.send(p, Component.translatable("rtshop.quest.need_choice"));
            return false;
        }
        // 납품·지불을 가져간다
        for (QuestDef.Objective ob : q.objectives) {
            if (ob.type == QuestDef.Type.DELIVER) {
                takeItems(p, ob.target, ob.count);
            } else if (ob.type == QuestDef.Type.PAY) {
                Economy.addWallet(p, -ob.count);
                com.rtshop.rank.Ranks.spent(p, ob.count);
            }
        }
        pr.active.remove(q.id);
        pr.completed.add(q.id);
        pr.flags.addAll(q.rewardFlags);
        com.rtshop.story.Dialogue.hear(p, q.done);   // 3.75.0 (W-25): 마치며 들은 이야기
        try {
            com.rtshop.stock.Stocks.onQuestDone(p, q.id);   // 이야기 소식 → 조합 시세 (3.72)
        } catch (Throwable t) {
            RtShop.LOGGER.warn("[rtshop] 조합 소식 실패: {}", t.toString());
        }
        if (choice >= 0 && choice < q.choices.size()) {
            pr.flags.addAll(q.choices.get(choice).flags);
        }
        QuestData.get(p.server).dirty();
        giveRewards(p, q);
        com.rtshop.notice.Notice.send(p, Component.translatable("rtshop.quest.completed", com.rtshop.story.StoryText.t(p, q.title)));
        try {
            LoanGear.questEnded(p, q.id, true);   // 3.97.0: 빌린 장비를 돌려받는다 (「장비 의뢰로 얻을 수 있다」)
        } catch (Throwable t) {
            RtShop.LOGGER.warn("[rtshop] 대여 장비를 거두지 못했습니다: {}", t.toString());
        }
        try {
            com.rtshop.shop.Commissions.orderDone(p, q.id);   // 3.98.0: 장비 의뢰를 끝냄 → 묶음에서 하나를 고를 권리
        } catch (Throwable t) {
            RtShop.LOGGER.warn("[rtshop] 장비 의뢰 기록 실패: {}", t.toString());
        }
        try {
            com.rtshop.growth.Promotion.questDone(p, q);   // 4.2.0: 전직 의뢰를 끝냄 → 스킬 포인트 · 능력치 · 축하 화면
        } catch (Throwable t) {
            RtShop.LOGGER.warn("[rtshop] 전직 처리 실패: {}", t.toString());
        }
        scene(p, q.sceneDone);
        if (q.sceneDream != null) queueDream(p, q.sceneDream);
        try {
            com.rtshop.story.HiddenJobs.afterTurnIn(p, q, choice);   // 3.76.0: 히든 직업의 숨은 길 (선택의 낌새 · 시험)
        } catch (Throwable t) {
            RtShop.LOGGER.warn("[rtshop] 숨은 길 처리 실패: {}", t.toString());
        }
        nextHint(p, q, npcKey);
        if (!q.rewardFlags.isEmpty()) {
            com.rtshop.story.StoryGates.sync(p);
            com.rtshop.story.ScyllaClues.checkComplete(p); // 퀘스트가 스킬라 단서를 줄 수도 있다
        }
        return true;
    }

    /** 완료한 퀘스트 다음에 이어지는 퀘스트를 누가 주는지 알려 준다 (준 NPC 의 말로). */
    static void nextHint(ServerPlayer p, QuestDef done, String fromNpc) {
        String speaker = fromNpc == null ? null : com.rtshop.story.StoryText.t(p, npcName(fromNpc));
        java.util.Set<String> told = new java.util.HashSet<>();
        for (QuestDef n : loaded.quests.values()) {
            if (!n.requires.contains(done.id) || !isAvailable(p, n) || !told.add(n.giver)) continue;
            Component msg = n.giver.equals(fromNpc)
                    ? Component.translatable("rtshop.quest.next_same", com.rtshop.story.StoryText.t(p, n.title))
                    : Component.translatable("rtshop.quest.next_npc", com.rtshop.story.StoryText.t(p, npcName(n.giver)), com.rtshop.story.StoryText.t(p, n.title));
            com.rtshop.notice.Notice.send(p, speaker == null ? msg.copy().withStyle(net.minecraft.ChatFormatting.GOLD)
                    : Component.literal("[" + speaker + "] ").withStyle(net.minecraft.ChatFormatting.YELLOW).append(msg.copy().withStyle(net.minecraft.ChatFormatting.GOLD)));
        }
    }

    /**
     * 4.7.0: 그 사람에게 보낼 장면 — "byFlag": {"표식": {바꿀 칸들}} 이 있으면 그 사람이 가진 첫 표식의 칸으로 덮어쓴다 (고른 것에 따라 달라지는 한마디).
     * 표식이 하나도 없으면 원래 장면 그대로. "byFlag" 자체는 보내지 않는다.
     */
    public static com.google.gson.JsonObject sceneFor(ServerPlayer p, com.google.gson.JsonObject o) {
        return sceneFor(p, o, 0);
    }

    /**
     * 4.9.1: 이어지는 장면 ("then") 도 저마다 byFlag 로 갈린다 — 한 장면 묶음 안에서 서로 다른 선택 (예: 부두의 오스카는 3장 식탁의 말, 이어지는 장로는 천 년 묵은 재의 한 줄) 을
     * 따로 돌려줄 수 있게. 위에서 갈린 결과가 새 "then" 을 가져오면 그것도 그 사람에 맞춰 다시 가른다. 너무 깊은 사슬 (8 단 넘음) 은 그대로 둔다.
     */
    private static com.google.gson.JsonObject sceneFor(ServerPlayer p, com.google.gson.JsonObject o, int depth) {
        com.google.gson.JsonObject c = o.deepCopy();
        if (c.has("byFlag") && c.get("byFlag").isJsonObject()) {
            com.google.gson.JsonObject by = c.getAsJsonObject("byFlag");
            c.remove("byFlag");
            for (Map.Entry<String, com.google.gson.JsonElement> e : by.entrySet()) {
                if (!hasFlag(p, e.getKey()) || !e.getValue().isJsonObject()) continue;
                for (Map.Entry<String, com.google.gson.JsonElement> f : e.getValue().getAsJsonObject().entrySet()) c.add(f.getKey(), f.getValue().deepCopy());
                break;
            }
        }
        if (depth < 8 && c.has("then") && c.get("then").isJsonObject()) c.add("then", sceneFor(p, c.getAsJsonObject("then"), depth + 1));
        return c;
    }

    /** 이야기 연출을 보낸다. "party": true 면 가까운 파티원에게도. */
    public static void scene(ServerPlayer p, com.google.gson.JsonObject o) {
        if (o == null) return;
        if (o.has("onSleep") && o.get("onSleep").getAsBoolean()) {
            queueDream(p, o); // 꿈 장면: 다음에 침대에서 잠들 때 보여 준다
            return;
        }
        com.google.gson.JsonObject c = sceneFor(p, o);
        if (!c.has("closeScreen")) c.addProperty("closeScreen", true);
        com.rtshop.story.BossIntros.send(p, c);
        if (o.has("party") && o.get("party").getAsBoolean()) {
            com.rtshop.party.Party.Group g = com.rtshop.party.Party.of(p.server, p.getUUID());
            for (ServerPlayer m : com.rtshop.party.Party.online(p.server, g)) {
                if (m != p && m.level() == p.level() && m.distanceTo(p) < 64) com.rtshop.story.BossIntros.send(m, c);
            }
        }
    }

    private static void giveRewards(ServerPlayer p, QuestDef q) {
        com.rtshop.rank.Ranks.add(p, com.rtshop.rank.Ranks.QUESTS, 1);
        if (q.rewardGold > 0) {
            long gold = com.rtshop.rank.Ranks.plus(p, "quest_gold", q.rewardGold);   // 칭호 효과
            Economy.addWallet(p, gold);
            com.rtshop.rank.Ranks.earned(p, gold);
            com.rtshop.stats.IncomeStats.add(p, "quest", gold);
            com.rtshop.notice.Notice.send(p, Component.translatable("rtshop.quest.reward_gold", String.format("%,d", gold)));
        }
        for (int i = 0; i < q.rewardItems.size(); i++) {
            QuestDef.ItemReward ir = q.rewardItems.get(i);
            if (giveReward(p, ir) && ir.late) setFlag(p, lateFlag(q, i), true);   // 3.86: 늦게 생긴 보상은 이미 받은 것으로
        }
    }

    /** 보상 아이템 하나를 준다 (NBT 포함, 가방이 차면 발밑에). 없는 아이템이면 false. */
    static boolean giveReward(ServerPlayer p, QuestDef.ItemReward ir) {
        ItemStack one = QuestDef.stackOf(ir.spec(), 1);
        if (one.isEmpty()) {
            return false;
        }
        // 3.87: Iron's Spells 두루마리 {spell:"주문ID"} → 그 주문의 진짜 두루마리 (MagicShop.scrollOf)
        ResourceLocation oneId = ForgeRegistries.ITEMS.getKey(one.getItem());
        if (oneId != null && com.rtshop.shop.MagicShop.SCROLL_ITEM.equals(oneId.toString()) && one.hasTag() && one.getTag().contains("spell", net.minecraft.nbt.Tag.TAG_STRING)) {
            ItemStack real = com.rtshop.shop.MagicShop.scrollOf(one.getTag().getString("spell"));
            if (!real.isEmpty()) one = real;
        }
        int left = ir.count;
        int max = Math.max(1, one.getMaxStackSize());
        while (left > 0) {
            int n = Math.min(left, max);
            ItemStack s = one.copy();
            s.setCount(n);
            if (!p.getInventory().add(s)) {
                p.drop(s, false);
            }
            left -= n;
        }
        com.rtshop.notice.Notice.send(p, Component.translatable("rtshop.quest.reward_item", one.getHoverName(), ir.count));
        return true;
    }

    public static String lateFlag(QuestDef q, int index) {
        return "late:" + q.id + ":" + index;
    }

    /**
     * 3.86 (사용자 11-29 M-21 "전투 직업 npc들이 구르기, 가드와 같은 스킬북 기능을 알려줄 때 그 스킬북을 지급하도록"): 보상에 late 가 붙은 아이템은
     * 그 보상이 생기기 전에 퀘스트를 끝낸 사람에게도 접속할 때 한 번 준다. 준 수를 돌려준다.
     */
    public static int grantLateRewards(ServerPlayer p) {
        QuestData.Progress pr = prog(p);
        int n = 0;
        for (String id : new ArrayList<>(pr.completed)) {
            QuestDef q = loaded.quests.get(id);
            if (q == null) continue;
            for (int i = 0; i < q.rewardItems.size(); i++) {
                QuestDef.ItemReward ir = q.rewardItems.get(i);
                if (!ir.late || pr.flags.contains(lateFlag(q, i))) continue;
                if (giveReward(p, ir)) {
                    pr.flags.add(lateFlag(q, i));
                    n++;
                }
            }
        }
        if (n > 0) QuestData.get(p.server).dirty();
        return n;
    }

    // ------------------------------------------------------------------ 진행 추적

    /** 3.95.0: 지금 이야기하는 NPC — 그 사람에게 보고할 퀘스트는 대화 창이 곧 보여 주므로 「어디서나 보고」 단추를 보내지 않는다. */
    private static String nowTalking = null;

    /** 4.2.0: 다른 곳(전직 능력)에서 목표 진행을 올렸다 — 저장하고 알림 · 화면 줄을 새로 보낸다. */
    public static void touched(ServerPlayer p, QuestDef q, int[] pg) {
        QuestData.get(p.server).dirty();
        notifyProgress(p, q, pg);
    }

    private static void notifyProgress(ServerPlayer p, QuestDef q, int[] pg) {
        if (allDone(p, q, pg)) {
            // 3.95.0: 받는 사람과 이야기하는 중이면 알리지 않는다 — 곧 열리는 대화 창이 [보고]를 보여 준다
            if (nowTalking != null && nowTalking.equals(q.turnInNpc())) return;
            if (remoteOn()) {
                // 3.95.0 (FB-1, 「보고 · 다음 의뢰만 어디서나」): 돌아가지 않아도 된다 — 조용해지면 그 자리에서 대화가 열리고, 채팅의 단추로 바로 열 수도 있다
                com.rtshop.notice.Notice.send(p, Component.translatable("rtshop.quest.objectives_done_remote", com.rtshop.story.StoryText.t(p, q.title),
                        com.rtshop.story.StoryText.t(p, npcName(q.turnInNpc()))));
                p.sendSystemMessage(Component.translatable("rtshop.quest.report_now").withStyle(s -> s.withColor(net.minecraft.ChatFormatting.GREEN)
                        .withClickEvent(new net.minecraft.network.chat.ClickEvent(net.minecraft.network.chat.ClickEvent.Action.RUN_COMMAND, "/rtshop quest remote report " + q.id))
                        .withHoverEvent(new net.minecraft.network.chat.HoverEvent(net.minecraft.network.chat.HoverEvent.Action.SHOW_TEXT,
                                Component.literal(com.rtshop.story.StoryText.t(p, q.title))))));
                return;
            }
            com.rtshop.notice.Notice.send(p, Component.translatable("rtshop.quest.objectives_done", com.rtshop.story.StoryText.t(p, q.title),
                    npcName(q.turnInNpc())));
        } else {
            com.rtshop.notice.Notice.send(p, Component.translatable("rtshop.quest.progress", com.rtshop.story.StoryText.t(p, q.title)), true);
        }
    }

    // ------------------------------------------------------------------ 3.95.0 (FB-1) 어디서나 보고 · 다음 의뢰

    /** 멀리서 연 대화의 엔티티 번호 (관리자 명령어로 연 것은 -1). */
    public static final int REMOTE = -2;

    public static boolean remoteOn() {
        com.rtshop.story.StorySystems.ensure();
        return !"off".equals(com.rtshop.story.StorySystems.remoteTalk);
    }

    /** 이 사람이 지금 멀리서 이 NPC 와 이야기하는 중인가. */
    public static boolean remoteSession(ServerPlayer p, String npcKey) {
        Session s = SESSIONS.get(p.getUUID());
        return s != null && s.entityId() == REMOTE && s.npcKey() != null && s.npcKey().equals(npcKey);
    }

    /** 멀리서 받을 수 있는 새 의뢰: 앞 퀘스트를 끝내야 열리는 것 (이야기 · 직업의 다음 단계). 처음 의뢰는 찾아가서 받는다. */
    public static boolean chainNext(ServerPlayer p, QuestDef q) {
        return q != null && !q.requires.isEmpty() && !prog(p).active.containsKey(q.id) && isAvailable(p, q) && !jobQuestSettled(p, q);
    }

    /** 이 퀘스트에 준 사람(또는 받는 사람) 본인과의 대화 목표가 남았는가. */
    private static boolean ownTalkLeft(QuestDef q, int[] pg, String npcKey) {
        if (!q.giver.equals(npcKey) && !q.turnInNpc().equals(npcKey)) return false;
        for (int i = 0; i < q.objectives.size() && i < pg.length; i++) {
            QuestDef.Objective ob = q.objectives.get(i);
            if (ob.type == QuestDef.Type.TALK && ob.target.equals(npcKey) && pg[i] < ob.count && talkReady(q, pg, i)) return true;
        }
        return false;
    }

    /** 멀리서 이야기할 까닭: 그에게 보고할 퀘스트 · 그가 주는 다음 의뢰 · 그와의 대화가 남은 그의 퀘스트. */
    public static boolean remoteReason(ServerPlayer p, String npcKey) {
        if (npcKey == null || npcKey.isEmpty()) return false;
        QuestData.Progress pr = prog(p);
        for (QuestDef q : loaded.quests.values()) {
            int[] pg = pr.active.get(q.id);
            if (pg != null) {
                if (q.turnInNpc().equals(npcKey) && allDone(p, q, pg)) return true;
                if (ownTalkLeft(q, pg, npcKey)) return true;
            } else if (q.giver.equals(npcKey) && chainNext(p, q)) {
                return true;
            }
        }
        return false;
    }

    /** 멀리서 연 대화의 목록: 보고할 것 · 진행 중 · 앞 퀘스트에 이어지는 새 의뢰 (처음 의뢰는 뺀다). */
    public static List<QuestView> remoteViews(ServerPlayer p, String npcKey) {
        List<QuestView> out = new ArrayList<>();
        for (QuestView v : viewsFor(p, npcKey)) {
            if (v.state() == QuestView.AVAILABLE && !chainNext(p, loaded.quests.get(v.id()))) continue;
            out.add(v);
        }
        return out;
    }

    /** 멀리서도 이어 들을 수 있는 다른 사람들 {NPC 키, 이름} (이야기가 먼저, 많아야 4명). */
    public static List<String[]> nextTalks(ServerPlayer p, String exceptNpc) {
        java.util.LinkedHashMap<String, QuestDef> best = new java.util.LinkedHashMap<>();
        QuestData.Progress pr = prog(p);
        List<QuestDef> all = new ArrayList<>(loaded.quests.values());
        all.sort(PRIORITY);
        for (QuestDef q : all) {
            int[] pg = pr.active.get(q.id);
            String who = null;
            if (pg != null) {
                if (allDone(p, q, pg)) who = q.turnInNpc();
                else if (ownTalkLeft(q, pg, q.giver)) who = q.giver;
            } else if (chainNext(p, q)) {
                who = q.giver;
            }
            if (who == null || who.isEmpty() || who.equals(exceptNpc) || best.containsKey(who)) continue;
            best.put(who, q);
            if (best.size() >= 4) break;
        }
        List<String[]> out = new ArrayList<>();
        for (String k : best.keySet()) out.add(new String[]{k, com.rtshop.story.StoryText.t(p, npcName(k))});
        return out;
    }

    /** 멀리서 이 NPC 와 이야기를 연다 (보고 · 다음 의뢰). 대화 장면이 남았으면 그 장면부터. */
    public static boolean openRemote(ServerPlayer p, String npcKey) {
        if (!remoteOn()) {
            com.rtshop.notice.Notice.send(p, Component.translatable("rtshop.quest.too_far"));
            return false;
        }
        if (p.isSpectator() || !p.isAlive() || !loaded.quests.values().stream().anyMatch(q -> q.giver.equals(npcKey) || q.turnInNpc().equals(npcKey))) return false;
        if (!remoteReason(p, npcKey)) {
            com.rtshop.notice.Notice.send(p, Component.translatable("rtshop.quest.remote_none", com.rtshop.story.StoryText.t(p, npcName(npcKey))));
            return false;
        }
        SESSIONS.put(p.getUUID(), new Session(npcKey, REMOTE));
        onTalkOwn(p, npcKey, false);
        com.google.gson.JsonArray scene = com.rtshop.story.Dialogue.pendingSceneOwn(p, npcKey);
        if (scene != null) {
            com.rtshop.story.Dialogue.openRemoteScene(p, npcKey, scene);
            return true;
        }
        sendDialog(p, npcKey);
        return true;
    }

    /** 이 퀘스트를 멀리서 보고한다 (받는 사람과의 대화를 연다). */
    public static boolean reportRemote(ServerPlayer p, String questId) {
        QuestDef q = loaded.quests.get(questId);
        if (q == null || !prog(p).active.containsKey(questId)) return false;
        return openRemote(p, q.turnInNpc());
    }

    /**
     * 받은 뒤: 이 퀘스트의 준 사람(지금 이야기하는 사람)과의 대화 목표를 바로 채운다 — 말을 다시 걸 필요 없이.
     * 그 목표에 대화 장면이 있으면 그 장면을 열고 true (장면을 다 보면 퀘스트 창이 다시 열린다).
     */
    static boolean afterAccept(ServerPlayer p, String questId, Session s) {
        QuestDef q = loaded.quests.get(questId);
        int[] pg = prog(p).active.get(questId);
        if (q == null || pg == null || s == null || s.npcKey() == null) return false;
        String npc = s.npcKey();
        boolean touched = false, scene = false;
        for (int i = 0; i < q.objectives.size() && i < pg.length; i++) {
            QuestDef.Objective ob = q.objectives.get(i);
            if (ob.type != QuestDef.Type.TALK || !ob.target.equals(npc) || pg[i] >= ob.count || !talkReady(q, pg, i)) continue;
            if (ob.lines == null || ob.lines.size() == 0) {
                pg[i] = ob.count;
                touched = true;
            } else {
                scene = true;
            }
        }
        if (touched) {
            QuestData.get(p.server).dirty();
            String before = nowTalking;
            nowTalking = npc;
            try {
                notifyProgress(p, q, pg);
            } finally {
                nowTalking = before;
            }
        }
        if (scene) {
            if (s.entityId() == REMOTE) {
                com.google.gson.JsonArray lines = com.rtshop.story.Dialogue.pendingSceneOwn(p, npc);
                if (lines != null) {
                    com.rtshop.story.Dialogue.openRemoteScene(p, npc, lines);
                    return true;
                }
            } else if (s.entityId() >= 0) {
                com.rtshop.story.Dialogue.open(p, npc, s.entityId());
                return true;
            }
        }
        return false;
    }

    /**
     * 4.7.0: 이 대화 목표를 지금 할 수 있는가. 끝 장면 ("last") 이면 앞의 목표를 다 끝낸 뒤에야 — 내는 물건 (DELIVER) 은 가방에서 바로 세므로 기다리지 않는다.
     * 끝 장면이 아닌 대화는 언제나 (예전 그대로).
     */
    public static boolean talkReady(QuestDef q, int[] pg, int i) {
        if (q == null || pg == null || i < 0 || i >= q.objectives.size()) return false;
        if (!q.objectives.get(i).last) return true;
        for (int j = 0; j < i && j < pg.length; j++) {
            QuestDef.Objective o = q.objectives.get(j);
            if (o.type != QuestDef.Type.DELIVER && pg[j] < o.count) return false;
        }
        return true;
    }

    /** 멀리서의 대화: 그 사람이 주거나 받는 퀘스트에서, 그 사람과의 대화 목표만 채운다 (다른 사람과의 대화는 찾아가서). */
    public static void onTalkOwn(ServerPlayer p, String npcKey, boolean sceneDone) {
        String before = nowTalking;
        nowTalking = npcKey;
        try {
            onTalkOwn0(p, npcKey, sceneDone);
        } finally {
            nowTalking = before;
        }
    }

    private static void onTalkOwn0(ServerPlayer p, String npcKey, boolean sceneDone) {
        QuestData.Progress pr = prog(p);
        boolean changed = false;
        for (Map.Entry<String, int[]> e : new ArrayList<>(pr.active.entrySet())) {
            QuestDef q = loaded.quests.get(e.getKey());
            if (q == null || (!q.giver.equals(npcKey) && !q.turnInNpc().equals(npcKey))) continue;
            int[] pg = e.getValue();
            boolean touched = false;
            for (int i = 0; i < q.objectives.size() && i < pg.length; i++) {
                QuestDef.Objective ob = q.objectives.get(i);
                if (ob.type == QuestDef.Type.TALK && ob.target.equals(npcKey) && pg[i] < ob.count && talkReady(q, pg, i)
                        && (sceneDone || ob.lines == null || ob.lines.size() == 0)) {
                    pg[i] = ob.count;
                    touched = true;
                }
            }
            if (touched) {
                changed = true;
                notifyProgress(p, q, pg);
            }
        }
        if (changed) QuestData.get(p.server).dirty();
    }

    /** 대화 목표 진행. */
    public static void onTalk(ServerPlayer p, String npcKey) {
        onTalk(p, npcKey, false);
    }

    /** sceneDone: 대화 장면(lines)이 있는 TALK 목표도 채운다 (장면을 다 본 뒤). */
    public static void onTalk(ServerPlayer p, String npcKey, boolean sceneDone) {
        String before = nowTalking;
        nowTalking = npcKey;
        try {
            onTalk0(p, npcKey, sceneDone);
        } finally {
            nowTalking = before;
        }
    }

    private static void onTalk0(ServerPlayer p, String npcKey, boolean sceneDone) {
        QuestData.Progress pr = prog(p);
        boolean changed = false;
        for (Map.Entry<String, int[]> e : new ArrayList<>(pr.active.entrySet())) {
            QuestDef q = loaded.quests.get(e.getKey());
            if (q == null) {
                continue;
            }
            int[] pg = e.getValue();
            boolean touched = false;
            for (int i = 0; i < q.objectives.size() && i < pg.length; i++) {
                QuestDef.Objective ob = q.objectives.get(i);
                if (ob.type == QuestDef.Type.TALK && ob.target.equals(npcKey) && pg[i] < ob.count && talkReady(q, pg, i)
                        && (sceneDone || ob.lines == null || ob.lines.size() == 0)) {
                    pg[i] = ob.count;
                    touched = true;
                }
            }
            if (touched) {
                changed = true;
                notifyProgress(p, q, pg);
            }
        }
        if (changed) {
            QuestData.get(p.server).dirty();
        }
    }

    /**
     * 3.87 (M-27 · M-49): 쌓아 가는 목표(만들기 · 사기 · 팔기 · 거두기 · 캐기 · 낚기 · 주문 · 버티기)를 amount 만큼 채운다.
     * @return 하나라도 채웠으면 true
     */
    public static boolean bump(ServerPlayer p, QuestDef.Type type, java.util.function.Predicate<QuestDef.Objective> match, int amount) {
        if (p == null || amount <= 0) return false;
        QuestData.Progress pr = prog(p);
        if (pr.active.isEmpty()) return false;
        boolean changed = false;
        for (Map.Entry<String, int[]> e : new ArrayList<>(pr.active.entrySet())) {
            QuestDef q = loaded.quests.get(e.getKey());
            if (q == null) continue;
            int[] pg = e.getValue();
            boolean touched = false;
            for (int i = 0; i < q.objectives.size() && i < pg.length; i++) {
                QuestDef.Objective ob = q.objectives.get(i);
                if (ob.type != type || pg[i] >= ob.count) continue;
                boolean ok;
                try {
                    ok = match.test(ob);
                } catch (Throwable t) {
                    ok = false; // 잘못 적은 태그 등
                }
                if (!ok) continue;
                pg[i] = (int) Math.min(ob.count, (long) pg[i] + amount);
                touched = true;
            }
            if (touched) {
                changed = true;
                notifyProgress(p, q, pg);
            }
        }
        if (changed) QuestData.get(p.server).dirty();
        return changed;
    }

    /** 3.87: 진행 중인 퀘스트에 이 종류의 못 채운 목표가 있는가 (요리 기구 살피기처럼 값비싼 일을 할지 정할 때). */
    public static boolean wants(ServerPlayer p, QuestDef.Type type) {
        QuestData.Progress pr = prog(p);
        for (Map.Entry<String, int[]> e : pr.active.entrySet()) {
            QuestDef q = loaded.quests.get(e.getKey());
            if (q == null) continue;
            int[] pg = e.getValue();
            for (int i = 0; i < q.objectives.size() && i < pg.length; i++) {
                if (q.objectives.get(i).type == type && pg[i] < q.objectives.get(i).count) return true;
            }
        }
        return false;
    }

    /**
     * 3.87 (M-44): 이 상점에 이 물건을 팔아야 하는 못 채운 목표의 남은 수 (가장 큰 것). 없으면 0.
     * 식당 주인은 요리사에게서만 사지만, 요리사 선행 퀘스트의 '식당 주인에게 팔기'는 이만큼 받아 준다.
     */
    public static int sellRoom(ServerPlayer p, String shopId, ItemStack stack) {
        int room = 0;
        QuestData.Progress pr = prog(p);
        for (Map.Entry<String, int[]> e : pr.active.entrySet()) {
            QuestDef q = loaded.quests.get(e.getKey());
            if (q == null) continue;
            int[] pg = e.getValue();
            for (int i = 0; i < q.objectives.size() && i < pg.length; i++) {
                QuestDef.Objective ob = q.objectives.get(i);
                if (ob.type != QuestDef.Type.SELL || pg[i] >= ob.count || !shopId.equals(ob.at)) continue;
                try {
                    if (itemTarget(stack, ob.target)) room = Math.max(room, ob.count - pg[i]);
                } catch (Throwable ignored) {
                }
            }
        }
        return room;
    }

    /** 3.87: 이것을 만들라는 못 채운 목표가 있는가 (요리사의 물약처럼 직업 조합법을 선행 퀘스트에서 한 번 열어 줄 때). */
    public static boolean wantsMade(ServerPlayer p, ItemStack stack) {
        QuestData.Progress pr = prog(p);
        for (Map.Entry<String, int[]> e : pr.active.entrySet()) {
            QuestDef q = loaded.quests.get(e.getKey());
            if (q == null) continue;
            int[] pg = e.getValue();
            for (int i = 0; i < q.objectives.size() && i < pg.length; i++) {
                QuestDef.Objective ob = q.objectives.get(i);
                if (ob.type != QuestDef.Type.CRAFT || pg[i] >= ob.count || "*".equals(ob.target)) continue;
                try {
                    if (itemMatches(stack, ob.target)) return true;
                } catch (Throwable ignored) {
                }
            }
        }
        return false;
    }

    /** 3.87: 이 상점에 팔아야 하는 못 채운 목표가 있는가 (식당의 판매 탭을 요리사가 아니어도 열어 줄 때). */
    public static boolean sellsAt(ServerPlayer p, String shopId) {
        QuestData.Progress pr = prog(p);
        for (Map.Entry<String, int[]> e : pr.active.entrySet()) {
            QuestDef q = loaded.quests.get(e.getKey());
            if (q == null) continue;
            int[] pg = e.getValue();
            for (int i = 0; i < q.objectives.size() && i < pg.length; i++) {
                QuestDef.Objective ob = q.objectives.get(i);
                if (ob.type == QuestDef.Type.SELL && pg[i] < ob.count && shopId.equals(ob.at)) return true;
            }
        }
        return false;
    }

    /** 아이템이 목표의 target(아이템 ID · #태그 · "*")에 맞는가. */
    public static boolean itemTarget(ItemStack s, String target) {
        return !s.isEmpty() && ("*".equals(target) || itemMatches(s, target));
    }

    /** 처치 목표 진행 (무기 조건이 있는 목표는 세지 않는다 — 누가 어떻게 잡았는지 모를 때). */
    public static void onKill(ServerPlayer p, LivingEntity victim) {
        onKill(p, victim, null);
    }

    /**
     * 3.87 (M-27 · M-49): 처치 목표 진행. src: 이 사람이 직접 잡았을 때의 피해 (무기 조건 with 를 볼 때). null 이면 파티 · 동행 · 보스 몫으로 센 것이라
     * 무기 조건이 있는 목표는 채우지 않는다.
     */
    public static void onKill(ServerPlayer p, LivingEntity victim, net.minecraft.world.damagesource.DamageSource src) {
        com.rtshop.story.Hunts.onKill(p, victim); // 토벌 의뢰·몹 도감 (처치 인정은 퀘스트와 같다)
        com.rtshop.rank.Ranks.onKill(p, victim);  // 기록·칭호 (같은 기준)
        com.rtshop.story.Codex.onKill(p, victim); // 도감 (같은 기준)
        QuestData.Progress pr = prog(p);
        if (pr.active.isEmpty()) {
            return;
        }
        ResourceLocation vid = ForgeRegistries.ENTITY_TYPES.getKey(victim.getType());
        String id = vid == null ? "" : vid.toString();
        boolean monster = victim.getType().getCategory() == MobCategory.MONSTER;
        boolean changed = false;
        for (Map.Entry<String, int[]> e : new ArrayList<>(pr.active.entrySet())) {
            QuestDef q = loaded.quests.get(e.getKey());
            if (q == null) {
                continue;
            }
            int[] pg = e.getValue();
            boolean touched = false;
            for (int i = 0; i < q.objectives.size() && i < pg.length; i++) {
                QuestDef.Objective ob = q.objectives.get(i);
                if (ob.type != QuestDef.Type.KILL || pg[i] >= ob.count) {
                    continue;
                }
                if (!ob.with.isEmpty() && (src == null || !QuestActs.withOk(p, src, ob.with, victim))) {
                    continue;
                }
                if (ob.target.equals(id) || (ob.target.equals("*") && monster)) {
                    pg[i]++;
                    touched = true;
                }
            }
            if (touched) {
                changed = true;
                notifyProgress(p, q, pg);
            }
        }
        if (changed) {
            QuestData.get(p.server).dirty();
        }
    }

    /** 구조물·발전과제·차원 목표를 지금 이뤘는가. */
    public static boolean reached(ServerPlayer p, QuestDef.Objective ob, String dim) {
        try {
            switch (ob.type) {
                case DIMENSION:
                    return ob.target.equals(dim);
                case FLAG:
                    return hasFlag(p, ob.target);
                case ADVANCEMENT: {
                    net.minecraft.advancements.Advancement adv = p.server.getAdvancements().getAdvancement(new ResourceLocation(ob.target));
                    return adv != null && p.getAdvancements().getOrStartProgress(adv).isDone();
                }
                case STRUCTURE: {
                    net.minecraft.server.level.ServerLevel level = p.serverLevel();
                    net.minecraft.core.BlockPos pos = p.blockPosition();
                    net.minecraft.world.level.StructureManager sm = level.structureManager();
                    net.minecraft.core.Registry<net.minecraft.world.level.levelgen.structure.Structure> reg =
                            level.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.STRUCTURE);
                    if (ob.target.startsWith("#")) {
                        net.minecraft.tags.TagKey<net.minecraft.world.level.levelgen.structure.Structure> tag =
                                net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.STRUCTURE, new ResourceLocation(ob.target.substring(1)));
                        if (sm.getStructureWithPieceAt(pos, tag).isValid()) return true;
                        for (net.minecraft.world.level.levelgen.structure.Structure s : sm.getAllStructuresAt(pos).keySet()) {
                            if (reg.wrapAsHolder(s).is(tag) && (near(sm, pos, s) || column(level, pos, s, reg))) return true;
                        }
                        return false;
                    }
                    if (ob.target.endsWith(":*")) {
                        String ns = ob.target.substring(0, ob.target.length() - 2);
                        for (net.minecraft.world.level.levelgen.structure.Structure s : sm.getAllStructuresAt(pos).keySet()) {
                            ResourceLocation key = reg.getKey(s);
                            if (key != null && key.getNamespace().equals(ns) && (sm.getStructureWithPieceAt(pos, s).isValid() || near(sm, pos, s) || column(level, pos, s, reg))) return true;
                        }
                        return false;
                    }
                    net.minecraft.world.level.levelgen.structure.Structure s = reg.get(new ResourceLocation(ob.target));
                    return s != null && (sm.getStructureWithPieceAt(pos, s).isValid() || near(sm, pos, s) || column(level, pos, s, reg));
                }
                default:
                    return false;
            }
        } catch (Exception ex) {
            return false;
        }
    }

    /** 지금 이 구조물(ID, #태그, "모드:*") 안이나 곁에 있는가. */
    public static boolean atStructure(ServerPlayer p, String target) {
        if (target == null || target.isBlank()) return true;
        if (target.trim().equals("town")) return com.rtshop.rules.TownSpawn.inTown(p);   // 4.5.0: 마을 안 (식당 구석의 니코 같은 흔적)
        if (target.startsWith("dim:")) return p.level().dimension().location().toString().equals(target.substring(4).trim()); // 그 차원에 들어서면
        if (target.startsWith("biome:")) {   // 3.63: 그 생물 군계 안에 있으면 (구조물이 없는 곳의 흔적: 어두운 숲 등)
            // 4.9.0: 쉼표로 여럿 = 그 가운데 하나 (종장의 곶: 돌 해안, 멀면 바닷가)
            net.minecraft.core.Holder<net.minecraft.world.level.biome.Biome> here = p.level().getBiome(p.blockPosition());
            for (String b : target.substring(6).split(",")) {
                ResourceLocation biome = ResourceLocation.tryParse(b.trim());
                if (biome != null && !b.isBlank() && here.is(biome)) return true;
            }
            return false;
        }
        QuestDef.Objective ob = new QuestDef.Objective();
        ob.type = QuestDef.Type.STRUCTURE;
        ob.target = target.trim();
        return reached(p, ob, p.level().dimension().location().toString());
    }

    /** 아직 살펴보지 않은 조사 목표들: {퀘스트, 목표}. */
    public static List<Object[]> pendingInspects(ServerPlayer p) {
        List<Object[]> out = new ArrayList<>();
        QuestData.Progress pr = prog(p);
        for (Map.Entry<String, int[]> e : pr.active.entrySet()) {
            QuestDef q = loaded.quests.get(e.getKey());
            if (q == null) continue;
            int[] pg = e.getValue();
            for (int i = 0; i < q.objectives.size() && i < pg.length; i++) {
                QuestDef.Objective ob = q.objectives.get(i);
                if (ob.type == QuestDef.Type.INSPECT && pg[i] < ob.count) out.add(new Object[]{q, ob});
            }
        }
        return out;
    }

    /** 흔적을 살펴봤다: 그 조사 목표를 채운다. */
    public static boolean completeInspect(ServerPlayer p, String spotId) {
        QuestData.Progress pr = prog(p);
        boolean any = false;
        for (Map.Entry<String, int[]> e : new ArrayList<>(pr.active.entrySet())) {
            QuestDef q = loaded.quests.get(e.getKey());
            if (q == null) continue;
            int[] pg = e.getValue();
            boolean touched = false;
            for (int i = 0; i < q.objectives.size() && i < pg.length; i++) {
                QuestDef.Objective ob = q.objectives.get(i);
                if (ob.type == QuestDef.Type.INSPECT && ob.target.equals(spotId) && pg[i] < ob.count) {
                    pg[i] = ob.count;
                    touched = true;
                }
            }
            if (touched) {
                any = true;
                notifyProgress(p, q, pg);
            }
        }
        if (any) QuestData.get(p.server).dirty();
        return any;
    }

    /**
     * 3.94.7 (IG-1, 사용자 12-03 02:49 "1장 초반의 이글루 퀘스트가 진행되지 않는 문제" → 고른 답 "이글루에 가도 도착이 안 됨"):
     * 바닐라 이글루는 조각을 높이 90 의 임시 자리에 둔 채로 지형에 짓는다 (IglooPieces 가 블록을 놓는 동안만 땅 높이로 옮겼다가 되돌린다).
     * 그래서 이글루의 범위 상자는 실제 이글루보다 수십 칸 위의 공중에 있고 (지하실이 있으면 아래로 길게 늘어진다), 이글루 안에 서도 상자 안이 아니었다.
     * 이런 건축물은 높이를 보지 않고 가로 · 세로 범위(+8칸)만 본다.
     */
    static final java.util.Set<String> COLUMN = java.util.Set.of("minecraft:igloo");

    static boolean column(net.minecraft.server.level.ServerLevel level, net.minecraft.core.BlockPos pos,
                          net.minecraft.world.level.levelgen.structure.Structure s,
                          net.minecraft.core.Registry<net.minecraft.world.level.levelgen.structure.Structure> reg) {
        ResourceLocation key = reg.getKey(s);
        if (key == null || !COLUMN.contains(key.toString())) return false;
        it.unimi.dsi.fastutil.longs.LongSet refs = level.structureManager().getAllStructuresAt(pos).get(s);
        if (refs == null || refs.isEmpty()) return false;
        it.unimi.dsi.fastutil.longs.LongIterator it = refs.iterator();
        while (it.hasNext()) {
            net.minecraft.world.level.ChunkPos cp = new net.minecraft.world.level.ChunkPos(it.nextLong());
            net.minecraft.world.level.chunk.ChunkAccess c = level.getChunk(cp.x, cp.z, net.minecraft.world.level.chunk.ChunkStatus.STRUCTURE_STARTS);
            net.minecraft.world.level.levelgen.structure.StructureStart st = c == null ? null : c.getStartForStructure(s);
            if (st == null || !st.isValid()) continue;
            net.minecraft.world.level.levelgen.structure.BoundingBox b = st.getBoundingBox();
            if (pos.getX() >= b.minX() - 8 && pos.getX() <= b.maxX() + 8 && pos.getZ() >= b.minZ() - 8 && pos.getZ() <= b.maxZ() + 8) return true;
        }
        return false;
    }

    /** 구조물 곁 (작은 구조물은 조각 안에 딱 서기 어렵다: 전체 범위를 8칸 넓혀 본다). */
    private static boolean near(net.minecraft.world.level.StructureManager sm, net.minecraft.core.BlockPos pos,
                                net.minecraft.world.level.levelgen.structure.Structure s) {
        net.minecraft.world.level.levelgen.structure.StructureStart st = sm.getStructureAt(pos, s);
        return st.isValid() && st.getBoundingBox().inflatedBy(8).isInside(pos);
    }

    /** 방문 목표 진행 (지금 위치 기준). */
    public static void checkVisits(ServerPlayer p) {
        QuestData.Progress pr = prog(p);
        if (pr.active.isEmpty()) {
            return;
        }
        String dim = p.level().dimension().location().toString();
        boolean changed = false;
        for (Map.Entry<String, int[]> e : new ArrayList<>(pr.active.entrySet())) {
            QuestDef q = loaded.quests.get(e.getKey());
            if (q == null) {
                continue;
            }
            int[] pg = e.getValue();
            boolean touched = false;
            for (int i = 0; i < q.objectives.size() && i < pg.length; i++) {
                QuestDef.Objective ob = q.objectives.get(i);
                if (ob.type == QuestDef.Type.ESCORT) {   // 4.5.0 호위: 동행이 쓰러지지 않고 곁에 있는 채로 목적지에 닿았나
                    if (pg[i] < ob.count && com.rtshop.story.Companions.escortArrived(p, q, ob)) {
                        pg[i] = ob.count;
                        touched = true;
                    }
                    continue;
                }
                if (pg[i] < ob.count && ob.type != QuestDef.Type.VISIT && reached(p, ob, dim)) {
                    pg[i] = ob.count;
                    touched = true;
                    if (ob.type == QuestDef.Type.STRUCTURE) rememberFound(p, q.id, i);   // 3.94.2 (CP-1): 나침반이 퀘스트가 끝날 때까지 다시 가리키게
                    continue;
                }
                if (ob.type != QuestDef.Type.VISIT || pg[i] >= ob.count || !ob.target.equals(dim)) {
                    continue;
                }
                double dx = p.getX() - (ob.x + 0.5);
                double dy = p.getY() - ob.y;
                double dz = p.getZ() - (ob.z + 0.5);
                if (dx * dx + dy * dy + dz * dz <= (double) ob.radius * ob.radius) {
                    pg[i] = ob.count;
                    touched = true;
                }
            }
            if (touched) {
                changed = true;
                notifyProgress(p, q, pg);
            }
        }
        if (changed) {
            QuestData.get(p.server).dirty();
        }
    }

    // ------------------------------------------------------------------ 관리

    /** 플레이어의 퀘스트 기록을 모두 지운다 (표식 포함). */
    public static void reset(ServerPlayer p) {
        QuestData.get(p.server).clear(p.getUUID());
    }

    /** 조건·목표와 상관없이 퀘스트를 완료 처리한다 (관리자용). 보상은 주지 않는다. */
    public static boolean forceComplete(ServerPlayer p, String questId) {
        QuestDef q = loaded.quests.get(questId);
        if (q == null) {
            return false;
        }
        QuestData.Progress pr = prog(p);
        pr.active.remove(q.id);
        pr.completed.add(q.id);
        pr.flags.addAll(q.rewardFlags);
        QuestData.get(p.server).dirty();
        return true;
    }

    /**
     * 3.92.0 (Q-1, 사용자 11-30 21:46 "퀘스트 클리어 명령어를 사용하면 그 전 단계의 퀘스트까지 … 클리어한 판정이 되는거지?"):
     * 이 퀘스트와 그 앞 단계(requires 로 이어진 선행 퀘스트 전부)를 끝낸 것으로 한다. 끝낸 걸음이 주는 표식(결계 등)도 준다. 보상은 주지 않는다.
     * 선택지로 얻는 표식은 고르지 않은 채로 둔다. 새로 끝낸 퀘스트 수 (모르는 퀘스트면 -1).
     */
    public static int forceCompleteChain(ServerPlayer p, String questId) {
        if (!loaded.quests.containsKey(questId)) return -1;
        QuestData.Progress pr = prog(p);
        java.util.ArrayDeque<String> todo = new java.util.ArrayDeque<>(List.of(questId));
        Set<String> seen = new HashSet<>();
        int n = 0;
        while (!todo.isEmpty()) {
            String id = todo.poll();
            QuestDef q = loaded.quests.get(id);
            if (q == null || !seen.add(id)) continue;
            pr.active.remove(id);
            if (pr.completed.add(id)) n++;
            pr.flags.addAll(q.rewardFlags);
            todo.addAll(q.requires);
        }
        QuestData.get(p.server).dirty();
        try {
            com.rtshop.story.StagedStructures.scan(p);
        } catch (Throwable ignored) {
        }
        return n;
    }

    // ------------------------------------------------------------------ 이벤트

    @SubscribeEvent(priority = EventPriority.HIGHEST, receiveCanceled = true)
    public static void onEntityInteract(PlayerInteractEvent.EntityInteract event) {
        try {
            onEntityInteract$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("QuestManager.onEntityInteract", rtshop$t);
        }
    }

    private static void onEntityInteract$safe(PlayerInteractEvent.EntityInteract event) {
        if (event.getLevel().isClientSide()) {
            return;
        }
        Entity target = event.getTarget();
        String key = npcKey(target);
        if (key == null) {
            return;
        }
        // 대화 상자가 먼저 열리는 NPC: 퀘스트 창은 대화의 [퀘스트] 로만 연다 (같이 열리면 대화 상자를 덮어 버렸다)
        if (event.getEntity() instanceof ServerPlayer claimer && com.rtshop.story.Dialogue.claims(claimer, key)) {
            return;
        }
        boolean questNpc = isQuestNpc(target);
        // 퀘스트 전용 NPC: 바로 퀘스트 창. 상인·은행원·직업 안내인 등: 원래 화면을 열고, 받을 퀘스트가 있으면 그 화면에 [퀘스트] 단추가 뜬다.
        if (questNpc) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.SUCCESS);
        }
        if (event.getHand() != InteractionHand.MAIN_HAND || !(event.getEntity() instanceof ServerPlayer sp)) {
            return;
        }
        if (questNpc) {
            openDialog(sp, key, target.getId());
        } else {
            onTalk(sp, key);
            int n = viewsFor(sp, key).size();
            com.rtshop.net.ShopNet.CHANNEL.send(net.minecraftforge.network.PacketDistributor.PLAYER.with(() -> sp),
                    new com.rtshop.net.NpcQuestPacket(target.getId(), n, hasQuests(key)));
        }
    }

    /** 옛 자리(죽으면 사라지고 하나만 담기던): 남아 있으면 새 자리로 옮긴다. */
    public static final String SLEEP_SCENE = "rtshop_sleep_scene";
    /** 아직 꾸지 않은 꿈들 (오래된 것부터). 죽어도 남는 자리에 둔다. */
    public static final String DREAMS = "rtshop_dreams";
    private static final int DREAMS_MAX = 12;

    /** 3.94.2 (CP-1): 찾아간 장소(구조물 목표를 이룬 자리) — "퀘스트ID#목표번호" → {dim, x, y, z}. 죽어도 남는 자리에 둔다. */
    public static final String FOUND_PLACES = "rtshop_found_places";

    /** 지금 선 자리를 이 구조물 목표의 장소로 적어 둔다. 이미 끝났거나 그만둔 퀘스트의 것은 이때 치운다. */
    public static void rememberFound(ServerPlayer p, String questId, int index) {
        try {
            net.minecraft.nbt.CompoundTag root = persisted(p);
            net.minecraft.nbt.CompoundTag all = root.getCompound(FOUND_PLACES);
            Set<String> active = prog(p).active.keySet();
            for (String k : new ArrayList<>(all.getAllKeys())) {
                int cut = k.lastIndexOf('#');
                if (cut <= 0 || !active.contains(k.substring(0, cut))) all.remove(k);
            }
            net.minecraft.nbt.CompoundTag t = new net.minecraft.nbt.CompoundTag();
            t.putString("dim", p.level().dimension().location().toString());
            t.putInt("x", p.blockPosition().getX());
            t.putInt("y", p.blockPosition().getY());
            t.putInt("z", p.blockPosition().getZ());
            all.put(questId + "#" + index, t);
            root.put(FOUND_PLACES, all);
        } catch (Throwable ignored) {
        }
    }

    /** 이 구조물 목표를 이룬 자리 {dim, x, y, z} — 적어 둔 것이 없으면(3.94.2 앞에 다녀온 곳) null. */
    public static net.minecraft.nbt.CompoundTag foundPlace(ServerPlayer p, String questId, int index) {
        try {
            net.minecraft.nbt.CompoundTag all = persisted(p).getCompound(FOUND_PLACES);
            String k = questId + "#" + index;
            return all.contains(k) ? all.getCompound(k) : null;
        } catch (Throwable t) {
            return null;
        }
    }

    private static net.minecraft.nbt.CompoundTag persisted(ServerPlayer p) {
        net.minecraft.nbt.CompoundTag root = p.getPersistentData();
        if (!root.contains(net.minecraft.world.entity.player.Player.PERSISTED_NBT_TAG)) {
            root.put(net.minecraft.world.entity.player.Player.PERSISTED_NBT_TAG, new net.minecraft.nbt.CompoundTag());
        }
        return root.getCompound(net.minecraft.world.entity.player.Player.PERSISTED_NBT_TAG);
    }

    /** 꿈을 쌓아 둔다: 잠들 때마다 오래된 것부터 하나씩 꾼다. 같은 꿈은 두 번 쌓지 않는다. */
    public static void queueDream(ServerPlayer p, com.google.gson.JsonObject o) {
        if (o == null) return;
        net.minecraft.nbt.CompoundTag pers = persisted(p);
        net.minecraft.nbt.ListTag l = pers.getList(DREAMS, net.minecraft.nbt.Tag.TAG_STRING);
        String s = o.toString();
        for (int i = 0; i < l.size(); i++) if (l.getString(i).equals(s)) return;
        while (l.size() >= DREAMS_MAX) l.remove(0);
        l.add(net.minecraft.nbt.StringTag.valueOf(s));
        pers.put(DREAMS, l);
    }

    /** 쌓인 꿈의 수 (점검·명령용). */
    public static int dreamsWaiting(ServerPlayer p) {
        moveOldDream(p);
        return persisted(p).getList(DREAMS, net.minecraft.nbt.Tag.TAG_STRING).size();
    }

    private static void moveOldDream(ServerPlayer p) {
        if (!p.getPersistentData().contains(SLEEP_SCENE)) return;
        try {
            queueDream(p, com.google.gson.JsonParser.parseString(p.getPersistentData().getString(SLEEP_SCENE)).getAsJsonObject());
        } catch (Exception ignored) {
        }
        p.getPersistentData().remove(SLEEP_SCENE);
    }

    /** 가장 오래된 꿈 하나를 꺼내 보여 준다. 없으면 false. */
    public static boolean showDream(ServerPlayer p) {
        moveOldDream(p);
        net.minecraft.nbt.CompoundTag pers = persisted(p);
        net.minecraft.nbt.ListTag l = pers.getList(DREAMS, net.minecraft.nbt.Tag.TAG_STRING);
        if (l.isEmpty()) return false;
        String s = l.getString(0);
        l.remove(0);
        pers.put(DREAMS, l);
        try {
            com.google.gson.JsonObject o = com.google.gson.JsonParser.parseString(s).getAsJsonObject();
            o.remove("onSleep");
            o.addProperty("closeScreen", false); // 잠자는 화면은 닫지 않는다 (닫으면 깨어난다)
            com.rtshop.story.BossIntros.send(p, o);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    /** 침대에서 잠이 들면(잠든 지 1.5초) 쌓아 둔 꿈을 하나 꾼다. 하룻밤에 하나. */
    @SubscribeEvent
    public static void onSleepTick(net.minecraftforge.event.TickEvent.PlayerTickEvent event) {
        try {
            onSleepTick$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("QuestManager.onSleepTick", rtshop$t);
        }
    }

    private static void onSleepTick$safe(net.minecraftforge.event.TickEvent.PlayerTickEvent event) {
        if (event.phase != net.minecraftforge.event.TickEvent.Phase.END || !(event.player instanceof ServerPlayer p)) return;
        if (!p.isSleeping() || p.getSleepTimer() != 30) return;
        showDream(p);
    }

    @SubscribeEvent
    public static void onKillEvent(LivingDeathEvent event) {
        try {
            onKillEvent$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("QuestManager.onKillEvent", rtshop$t);
        }
    }

    private static void onKillEvent$safe(LivingDeathEvent event) {
        if (event.getEntity().level().isClientSide()) {
            return;
        }
        LivingEntity victim = event.getEntity();
        if (victim.getTags().contains(com.rtshop.growth.TrialRoom.MASTER_TAG)) return;   // 4.2.0: 시련관은 처치로 치지 않는다 (의뢰 · 토벌 · 기록 · 도감)
        if (victim.getTags().contains(com.rtshop.growth.TrialRoom.ADD_TAG)) return;      // 4.3.0: 시련이 부른 별빛 정령도
        net.minecraft.server.MinecraftServer server = victim.getServer();
        if (server == null || victim instanceof ServerPlayer) {
            if (event.getSource().getEntity() instanceof ServerPlayer sp && victim != sp) onKill(sp, victim, event.getSource());
            return;
        }
        if (com.rtshop.party.BossCredit.isBoss(victim)) {
            // 보스: 최대 체력의 일정 비율(기본 10%) 이상을 직접 입힌 사람만 처치로 인정
            for (ServerPlayer p : com.rtshop.party.BossCredit.qualified(victim, server)) {
                onKill(p, victim);
                // 이야기 보스 한 마리가 시도 한 번 (3.90.5: 야생의 월드 보스는 이야기 보스가 아니다 — 3.90.4 에서 보스 목록에 들면서 함께 굴려지던 것)
                if (!com.rtshop.compat.BomdRules.worldBoss(victim)) com.rtshop.story.ScyllaClues.roll(p, "boss", "", 1, null);
            }
            return;
        }
        ServerPlayer killer = com.rtshop.pvp.Pvp.attackerOf(event.getSource(), server);
        // 동행이 잡은 것은 함께 다니는 플레이어(앞장선 사람과 일행 모두)의 몫으로 센다
        java.util.Set<ServerPlayer> walkers = java.util.Set.of();
        if (killer == null && event.getSource().getEntity() instanceof com.rtshop.story.CompanionEntity c) {
            killer = c.owner();
            walkers = c.group().keySet();
        }
        if (killer == null) return;
        onKill(killer, victim, walkers.isEmpty() ? event.getSource() : null);
        for (ServerPlayer w : walkers) if (w != killer) onKill(w, victim);
        // 일반 몹: 가까이 있는 파티원도 처치 목표를 함께 채운다
        int r = com.rtshop.party.PartyConfig.get().shareRadius;
        com.rtshop.party.Party.Group g = r > 0 ? com.rtshop.party.Party.of(server, killer.getUUID()) : null;
        if (g != null) {
            for (ServerPlayer m : com.rtshop.party.Party.online(server, g)) {
                if (m != killer && m.level() == victim.level() && m.distanceToSqr(victim) <= (double) r * r) onKill(m, victim);
            }
        }
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        try {
            onPlayerTick$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("QuestManager.onPlayerTick", rtshop$t);
        }
    }

    private static void onPlayerTick$safe(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || event.side.isClient()) {
            return;
        }
        if (event.player instanceof ServerPlayer sp && sp.tickCount % 20 == 0) {
            checkVisits(sp);
        }
        if (event.player instanceof ServerPlayer sp && sp.tickCount % 10 == 5) {
            syncHud(sp);
        }
    }

    // ------------------------------------------------------------------ 퀘스트 HUD

    /** 플레이어마다 마지막으로 보낸 HUD 내용의 요약 (바뀌었을 때만 다시 보낸다). */
    private static final Map<UUID, String> HUD_SENT = new java.util.concurrent.ConcurrentHashMap<>();

    /** 진행 중인 퀘스트를 받은 순서대로 (HUD 용). */
    public static List<com.rtshop.net.QuestHudPacket.Entry> hudEntries(ServerPlayer p) {
        QuestData.Progress pr = prog(p);
        List<com.rtshop.net.QuestHudPacket.Entry> out = new ArrayList<>();
        // 3.85 (사용자 11-29 M-14 · M-40): 진행 중인 퀘스트는 받은 순서가 아니라 우선순위대로 (메인 이야기 → 처음 안내 → 직업 선행 → 그 밖)
        List<Map.Entry<String, int[]>> act = new ArrayList<>(pr.active.entrySet());
        act.sort(java.util.Comparator.comparing((Map.Entry<String, int[]> en) -> loaded.quests.get(en.getKey()), java.util.Comparator.nullsLast(PRIORITY)));
        for (Map.Entry<String, int[]> e : act) {
            QuestDef q = loaded.quests.get(e.getKey());
            if (q == null) {
                continue;
            }
            boolean ready = allDone(p, q, e.getValue());
            QuestView v = view(p, q, ready ? QuestView.READY : QuestView.ACTIVE, e.getValue());
            // 지금 찾아갈 NPC: 끝낼 수 있으면 돌아갈 사람, 아니면 아직 말을 걸지 않은 사람
            String goTo = ready ? q.turnInNpc() : "";
            if (!ready) {
                for (int i = 0; i < q.objectives.size(); i++) {
                    QuestDef.Objective ob = q.objectives.get(i);
                    if (ob.type == QuestDef.Type.TALK && (i >= e.getValue().length || e.getValue()[i] < Math.max(1, ob.count)) && talkReady(q, e.getValue(), i)) {
                        goTo = ob.target;
                        break;
                    }
                }
            }
            String whereNow = NpcPlaces.where(p.server, goTo);
            // 3.85 (사용자 11-29 M-5 "퀘스트 위치가 맵에 뜨도록"): 말을 걸 사람이 없고 찾아갈 곳(VISIT)이 남아 있으면 그 자리
            if (!ready && goTo.isEmpty()) {
                for (int i = 0; i < q.objectives.size(); i++) {
                    QuestDef.Objective ob = q.objectives.get(i);
                    if (ob.type != QuestDef.Type.VISIT || (i < e.getValue().length && e.getValue()[i] >= Math.max(1, ob.count))) continue;
                    if (ob.x == 0 && ob.y == 0 && ob.z == 0) continue;
                    whereNow = (ob.target == null || ob.target.isEmpty() ? "minecraft:overworld" : ob.target) + ";" + ob.x + ";" + ob.y + ";" + ob.z;
                    break;
                }
            }
            // 말을 걸 사람이 없고 살펴볼 흔적이 이미 나타나 있으면 그 흔적의 자리를 알려 준다 (멀리 와 버린 사람이 되찾아가게)
            if (!ready && goTo.isEmpty()) {
                for (int i = 0; i < q.objectives.size() && i < e.getValue().length; i++) {
                    QuestDef.Objective ob = q.objectives.get(i);
                    if (ob.type != QuestDef.Type.INSPECT || e.getValue()[i] >= ob.count) continue;
                    net.minecraft.core.BlockPos trace = com.rtshop.story.Spots.placed(p, ob.target);
                    if (trace != null) {
                        whereNow = p.level().dimension().location() + ";" + trace.getX() + ";" + trace.getY() + ";" + trace.getZ();
                        break;
                    }
                }
            }
            // 3.95.0 (FB-1, 메모 40 "퀘스트 위치 · 목표를 꼭 알려 주기"): 자리를 모르는 다음 걸음은 찾는 법을 알린다
            if (!ready && goTo.isEmpty() && whereNow.isEmpty()) whereNow = hudHint(q, e.getValue());
            out.add(new com.rtshop.net.QuestHudPacket.Entry(q.id, v.title(), ready, com.rtshop.story.StoryText.t(p, npcName(q.turnInNpc())), v.objectives(),
                    whereNow));
        }
        // 오늘 출석을 아직 받지 않았으면 알려 준다 (받으면 사라진다)
        try {
            if (com.rtshop.attendance.Attendance.dueToday(p)) {
                out.add(new com.rtshop.net.QuestHudPacket.Entry(ATTEND_ID, "", false, com.rtshop.attendance.AttendanceConfig.get().npcName, List.of(),
                        NpcPlaces.where(p.server, "attendance")));
            }
        } catch (Throwable ignored) {
        }
        // 3.75.0 (사용자 W-7): 받지 않은 현상금이 있으면 게시판지기에게 돌아가라고 알린다
        try {
            long[] owed = com.rtshop.story.Hunts.unclaimed(p);
            if (owed[0] > 0) {
                String g = String.format("%,d", owed[1]);
                out.add(new com.rtshop.net.QuestHudPacket.Entry(BOUNTY_ID,
                        com.rtshop.story.StoryText.pick(p, "현상금 보상 받기 (" + owed[0] + "건 · " + g + " G)", "Collect your bounty (" + owed[0] + " · " + g + " G)"), true,
                        com.rtshop.story.StoryText.t(p, npcName(com.rtshop.story.Hunts.NPC_BOARD)), List.of(), NpcPlaces.where(p.server, com.rtshop.story.Hunts.NPC_BOARD)));
            }
        } catch (Throwable ignored) {
        }
        // 받을 수 있는 퀘스트가 있으면 다음에 찾아갈 NPC 를 알려 준다 (메인 스토리 먼저, 숨은 이야기는 알리지 않는다)
        QuestDef next = null;
        int more = 0;
        for (QuestDef q : loaded.quests.values()) {
            if (q.giver.isEmpty() || q.id.startsWith("hidden") || !QuestDef.modOk(q.mod) || !isAvailable(p, q) || jobQuestHiddenInHud(p, q)) continue;
            if (next == null || nextRank(q) < nextRank(next)) {
                if (next != null) more++;
                next = q;
            } else {
                more++;
            }
        }
        if (next != null) {
            out.add(new com.rtshop.net.QuestHudPacket.Entry(NEXT_ID + more, com.rtshop.story.StoryText.t(p, next.title), false,
                    com.rtshop.story.StoryText.t(p, npcName(next.giver)), List.of(), NpcPlaces.where(p.server, next.giver)));
        }
        return out;
    }

    /** 3.95.0 (FB-1, 메모 40): HUD 의 찾는 법 — 자리 대신 보내는 값 (화면이 글로 바꾼다). */
    public static final String HINT_ARENA = "hint:arena", HINT_COMPASS = "hint:compass";

    /**
     * 자리를 모르는 다음 걸음의 찾는 법: 기억의 문으로 싸우는 이야기 보스 → [보스전 입장], 찾아갈 건축물 → 조사대 나침반.
     * 남은 목표의 차례대로 처음 것 하나. 없으면 "".
     */
    static String hudHint(QuestDef q, int[] pg) {
        for (int i = 0; i < q.objectives.size() && i < pg.length; i++) {
            QuestDef.Objective ob = q.objectives.get(i);
            if (pg[i] >= Math.max(1, ob.count) || !QuestDef.modOk(ob.mod)) continue;
            if (ob.type == QuestDef.Type.KILL && com.rtshop.story.StoryArena.supports(ob.target)) return HINT_ARENA;
            if (ob.type == QuestDef.Type.STRUCTURE) return HINT_COMPASS;
        }
        return "";
    }

    /** 그 퀘스트의 HUD 가 가리키는 자리 ("차원;x;y;z", 없으면 ""). 점검용. */
    public static String hudWhere(ServerPlayer p, String questId) {
        for (com.rtshop.net.QuestHudPacket.Entry row : hudEntries(p)) {
            if (row.id().equals(questId)) return row.where();
        }
        return "";
    }

    /** HUD 의 "다음 퀘스트" 줄 ID (뒤에 그 밖의 받을 수 있는 퀘스트 수). */
    public static final String NEXT_ID = "_next:";
    /** HUD 의 "오늘 출석" 줄 ID. */
    public static final String ATTEND_ID = "_attend";
    /** HUD 의 "현상금 보상 받기" 줄 ID (3.75.0). */
    public static final String BOUNTY_ID = "_bounty";

    /** 직업 선행 퀘스트의 직업 칸(전투·생활). 직업 선행 퀘스트가 아니면 null. */
    public static String jobSlotOf(QuestDef q) {
        if (!q.id.startsWith("job_")) return null;
        int us = q.id.lastIndexOf('_');
        if (us <= 4) return null;
        com.rtshop.job.JobConfig.JobDef d = com.rtshop.job.JobConfig.get().job(q.id.substring(4, us));
        return d == null ? null : d.slot;
    }

    /**
     * 셈에서 빼는 직업 선행 퀘스트인가: 그 칸(전투 / 생활)의 직업을 이미 가졌거나, 그 칸의 다른 선행 퀘스트를 이미 하고 있으면
     * "받을 수 있는 퀘스트" 수에 넣지 않는다. (받는 것 자체는 막지 않는다. 전투와 생활은 따로 본다.)
     */
    public static boolean jobQuestSettled(ServerPlayer p, QuestDef q) {
        String slot = jobSlotOf(q);
        if (slot == null) return false;
        com.rtshop.job.JobData.Entry e = com.rtshop.job.Jobs.entry(p);
        String have = com.rtshop.job.JobConfig.COMBAT.equals(slot) ? e.combat : e.life;
        if (have != null && !have.isEmpty()) return true;
        for (String id : prog(p).active.keySet()) {
            QuestDef a = loaded.quests.get(id);
            if (a != null && !a.id.equals(q.id) && slot.equals(jobSlotOf(a))) return true;
        }
        return false;
    }

    /** 직업 선행 퀘스트를 HUD 에 알리기 시작하는 이야기 퀘스트 (탐험대장 로란의 「조사대원의 밑천」). */
    public static final String JOB_HINT_AFTER = "story_0_02";

    /**
     * HUD 의 "다음 퀘스트" · "받을 수 있는 퀘스트 N개 더" 에서 뺄 직업 선행 퀘스트 (3.74.0, 사용자 W-1 · W-24):
     * 「조사대원의 밑천」을 마치기 전, 직업이 하나라도 있거나(전투든 생활이든), 어느 직업이든 선행 퀘스트를 하고 있으면 다른 직업의 선행 퀘스트는 알리지 않는다.
     * (받는 것 자체는 막지 않는다 — 직업 안내인에게서 그대로 받을 수 있다.)
     */
    public static boolean jobQuestHiddenInHud(ServerPlayer p, QuestDef q) {
        if (jobSlotOf(q) == null) return false;
        QuestData.Progress pr = prog(p);
        if (loaded.quests.containsKey(JOB_HINT_AFTER) && !pr.completed.contains(JOB_HINT_AFTER)) return true;
        com.rtshop.job.JobData.Entry e = com.rtshop.job.Jobs.entry(p);
        if ((e.combat != null && !e.combat.isEmpty()) || (e.life != null && !e.life.isEmpty())) return true;
        for (String id : pr.active.keySet()) {
            QuestDef a = loaded.quests.get(id);
            if (a != null && !a.id.equals(q.id) && jobSlotOf(a) != null) return true;
        }
        return false;
    }

    private static long nextRank(QuestDef q) {
        return (q.id.startsWith("story_") ? 0L : 1L << 40) + q.order;
    }

    public static void syncHud(ServerPlayer p) {
        List<com.rtshop.net.QuestHudPacket.Entry> list = hudEntries(p);
        StringBuilder sig = new StringBuilder();
        for (com.rtshop.net.QuestHudPacket.Entry e : list) {
            sig.append(e.id()).append(e.ready() ? '!' : ':').append(e.title()).append('|').append(e.turnIn());
            sig.append('@').append(e.where());
            for (QuestView.ObjView o : e.objectives()) {
                sig.append(',').append(o.cur()).append('/').append(o.need()).append(o.text());
            }
            sig.append(';');
        }
        boolean remote = remoteOn();
        sig.append(remote ? "R" : "-");
        String now = sig.toString();
        if (now.equals(HUD_SENT.get(p.getUUID()))) {
            return;
        }
        HUD_SENT.put(p.getUUID(), now);
        ShopNet.CHANNEL.send(PacketDistributor.PLAYER.with(() -> p), new com.rtshop.net.QuestHudPacket(list, remote));
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        try {
            onLogout$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("QuestManager.onLogout", rtshop$t);
        }
    }

    private static void onLogout$safe(PlayerEvent.PlayerLoggedOutEvent event) {
        SESSIONS.remove(event.getEntity().getUUID());
        HUD_SENT.remove(event.getEntity().getUUID());
    }

    public static void closeSession(ServerPlayer p) {
        SESSIONS.remove(p.getUUID());
    }
}
