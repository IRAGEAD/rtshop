package com.rtshop.party;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.rtshop.RtShop;
import net.minecraftforge.fml.loading.FMLPaths;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** config/rtshop/party.json : 파티 인원, 보스 처치 인정 기준, 보스 목록. */
public final class PartyConfig {
    public int maxMembers = 12;
    /** 보스 최대 체력의 몇 % 이상을 직접 입혀야 처치로 인정하는가. */
    public double bossCreditPercent = 10.0;
    /** 일반 몹 처치 목표를 함께 채우는 파티원 거리 (블록). */
    public int shareRadius = 64;
    /** 파티원끼리 PvP 피해를 막는다. */
    public boolean noFriendlyFire = true;
    /**
     * 3.90 (사용자 11-29 18:03 「나」): 함께 싸우는 사람 수에 따른 보스 보정 — 둘째 사람부터 한 명마다 체력 +50% · 공격력 +5% (혼자는 그대로).
     * 세계의 보스는 처음 맞을 때 때린 사람의 파티원 가운데 bossScaleRadius 칸 안에 있는 사람을 센다.
     */
    public boolean bossScale = true;
    public double bossHealthPerMember = 0.50, bossDamagePerMember = 0.05;
    public int bossScaleRadius = 64;
    /** 3.90 (M-36): 파티원 윤곽 · 핑. pingSeconds = 핑이 보이는 시간, pingRange = 핑을 찍을 수 있는 거리(칸), pingBurst / pingWindowSeconds = 도배 막기 (3초에 2번). */
    public boolean outlines = true, pings = true;
    public int pingSeconds = 8, pingRange = 128, pingBurst = 2, pingWindowSeconds = 3;
    public final Set<String> bosses = new LinkedHashSet<>();

    public static final List<String> DEFAULT_BOSSES = List.of(
            "minecraft:wither", "minecraft:ender_dragon", "minecraft:elder_guardian", "minecraft:warden",
            "mowziesmobs:ferrous_wroughtnaut", "mowziesmobs:frostmaw", "mowziesmobs:umvuthi", "mowziesmobs:sculptor",
            "aquamirae:captain_cornelia", "aquamirae:maze_mother",
            "cataclysm:ignis", "cataclysm:netherite_monstrosity", "cataclysm:ender_guardian", "cataclysm:the_harbinger",
            "cataclysm:the_leviathan", "cataclysm:ancient_remnant", "cataclysm:maledictus", "cataclysm:scylla",
            "illusioner:illusioner",
            "block_factorys_bosses:underworld_knight", "block_factorys_bosses:yeti", "block_factorys_bosses:kraken",
            "block_factorys_bosses:sandworm", "block_factorys_bosses:infernal_dragon", "bosses_of_mass_destruction:lich");
    /** 3.33 에서 더한 보스 (Bosses'Rise): 예전 설정 파일에도 한 번 넣어 준다. */
    private static final List<String> ADDED_333 = List.of("block_factorys_bosses:underworld_knight", "block_factorys_bosses:yeti",
            "block_factorys_bosses:kraken", "block_factorys_bosses:sandworm", "block_factorys_bosses:infernal_dragon");
    /** 3.90 에서 더한 보스 (Bosses of Mass Destruction 의 Night Lich = 선장 카스): 예전 설정 파일에도 한 번 넣어 준다. */
    public static final List<String> ADDED_390 = List.of("bosses_of_mass_destruction:lich");

    /** 직접 때릴 수 없는 보스(Qliphoth Awakening): 피해량 대신 "그 자리에서 함께 싸운 사람"을 처치로 친다. */
    public static final List<String> DEFAULT_ARENA_BOSSES = List.of("fdbosses:chesed", "fdbosses:malkuth", "fdbosses:geburah");
    public final java.util.Set<String> arenaBosses = new java.util.LinkedHashSet<>();
    public int arenaRadius = 64;

    private static PartyConfig current;

    public static synchronized PartyConfig get() {
        if (current == null) current = load();
        return current;
    }

    public static synchronized void reload() {
        current = null;
    }

    public static synchronized void setForTest(PartyConfig c) {
        current = c;
    }

    private static Path file() {
        return FMLPaths.CONFIGDIR.get().resolve("rtshop").resolve("party.json");
    }

    public static PartyConfig fresh() {
        PartyConfig c = new PartyConfig();
        c.bosses.addAll(DEFAULT_BOSSES);
        c.arenaBosses.addAll(DEFAULT_ARENA_BOSSES);
        return c;
    }

    private static PartyConfig load() {
        PartyConfig c = fresh();
        Path f = file();
        try {
            if (Files.exists(f)) {
                JsonObject o = JsonParser.parseString(Files.readString(f, StandardCharsets.UTF_8)).getAsJsonObject();
                if (o.has("maxMembers")) c.maxMembers = Math.max(2, Math.min(64, o.get("maxMembers").getAsInt()));
                if (o.has("bossCreditPercent")) c.bossCreditPercent = Math.max(0, Math.min(100, o.get("bossCreditPercent").getAsDouble()));
                // 3.23.0 테스트판의 기본값 5% 는 새 기본값 10% 로 올린다
                if (c.bossCreditPercent == 5.0 && !o.has("version")) {
                    c.bossCreditPercent = 10.0;
                    o.addProperty("version", 2);
                    o.addProperty("bossCreditPercent", 10.0);
                    Files.writeString(f, new GsonBuilder().setPrettyPrinting().create().toJson(o), StandardCharsets.UTF_8);
                }
                if (o.has("shareRadius")) c.shareRadius = Math.max(0, o.get("shareRadius").getAsInt());
                if (o.has("noFriendlyFire")) c.noFriendlyFire = o.get("noFriendlyFire").getAsBoolean();
                if (o.has("bosses")) {
                    c.bosses.clear();
                    for (JsonElement e : o.getAsJsonArray("bosses")) c.bosses.add(e.getAsString());
                }
                if (o.has("arenaBosses")) {
                    c.arenaBosses.clear();
                    for (JsonElement e : o.getAsJsonArray("arenaBosses")) c.arenaBosses.add(e.getAsString());
                }
                if (o.has("arenaRadius")) c.arenaRadius = Math.max(8, o.get("arenaRadius").getAsInt());
                if (o.has("bossScale")) c.bossScale = o.get("bossScale").getAsBoolean();
                if (o.has("bossHealthPerMember")) c.bossHealthPerMember = Math.max(0, Math.min(10, o.get("bossHealthPerMember").getAsDouble()));
                if (o.has("bossDamagePerMember")) c.bossDamagePerMember = Math.max(0, Math.min(10, o.get("bossDamagePerMember").getAsDouble()));
                if (o.has("bossScaleRadius")) c.bossScaleRadius = Math.max(8, Math.min(256, o.get("bossScaleRadius").getAsInt()));
                if (o.has("outlines")) c.outlines = o.get("outlines").getAsBoolean();
                if (o.has("pings")) c.pings = o.get("pings").getAsBoolean();
                if (o.has("pingSeconds")) c.pingSeconds = Math.max(2, Math.min(60, o.get("pingSeconds").getAsInt()));
                if (o.has("pingRange")) c.pingRange = Math.max(8, Math.min(512, o.get("pingRange").getAsInt()));
                if (o.has("pingBurst")) c.pingBurst = Math.max(1, Math.min(20, o.get("pingBurst").getAsInt()));
                if (o.has("pingWindowSeconds")) c.pingWindowSeconds = Math.max(1, Math.min(60, o.get("pingWindowSeconds").getAsInt()));
                if (o.has("bosses") && (!o.has("bossesAdded") || o.get("bossesAdded").getAsInt() < 390)) {
                    // 3.90: 새 보스(선장 카스)와 새 설정 칸을 예전 파일에도 적는다 (3.33 의 보스가 아직 없던 파일이면 그것도)
                    if (!o.has("bossesAdded")) c.bosses.addAll(ADDED_333);
                    c.bosses.addAll(ADDED_390);
                    Files.writeString(f, new GsonBuilder().setPrettyPrinting().create().toJson(c.toJson()), StandardCharsets.UTF_8);
                }
                if (!o.has("arenaBosses")) { // 3.41: 새 항목을 예전 설정 파일에도 적어 준다
                    Files.writeString(f, new GsonBuilder().setPrettyPrinting().create().toJson(c.toJson()), StandardCharsets.UTF_8);
                }
            } else {
                Files.createDirectories(f.getParent());
                Files.writeString(f, new GsonBuilder().setPrettyPrinting().create().toJson(c.toJson()), StandardCharsets.UTF_8);
            }
        } catch (Exception ex) {
            RtShop.LOGGER.warn("[rtshop] party.json 을 읽지 못했습니다: {}", ex.toString());
        }
        return c;
    }

    public JsonObject toJson() {
        JsonObject o = new JsonObject();
        o.addProperty("_help", "파티: maxMembers 최대 인원, bossCreditPercent 보스 처치로 인정받는 최소 피해(보스 최대 체력의 %), shareRadius 일반 몹 처치를 함께 채우는 파티원 거리, bosses 보스로 다루는 몹 ID, arenaBosses 직접 때릴 수 없어 피해량 대신 arenaRadius 칸 안에서 함께 싸운 사람을 처치로 치는 보스. "
                + "bossScale (3.90): 함께 싸우는 사람이 둘 이상이면 둘째 사람부터 한 명마다 보스 체력 +bossHealthPerMember(0.5 = 50%) · 공격력 +bossDamagePerMember(0.05 = 5%), "
                + "세계의 보스는 처음 맞을 때 bossScaleRadius 칸 안의 파티원을 셈. outlines · pings: 파티원 윤곽 · 핑 (pingSeconds 보이는 시간, pingRange 거리, pingWindowSeconds 초에 pingBurst 번까지). 저장한 뒤 /rtshop reload");
        o.addProperty("version", 2);
        o.addProperty("maxMembers", maxMembers);
        o.addProperty("bossCreditPercent", bossCreditPercent);
        o.addProperty("shareRadius", shareRadius);
        o.addProperty("noFriendlyFire", noFriendlyFire);
        JsonArray b = new JsonArray();
        for (String s : bosses) b.add(s);
        o.add("bosses", b);
        o.addProperty("bossesAdded", 390);
        o.addProperty("bossScale", bossScale);
        o.addProperty("bossHealthPerMember", bossHealthPerMember);
        o.addProperty("bossDamagePerMember", bossDamagePerMember);
        o.addProperty("bossScaleRadius", bossScaleRadius);
        o.addProperty("outlines", outlines);
        o.addProperty("pings", pings);
        o.addProperty("pingSeconds", pingSeconds);
        o.addProperty("pingRange", pingRange);
        o.addProperty("pingBurst", pingBurst);
        o.addProperty("pingWindowSeconds", pingWindowSeconds);
        JsonArray ab = new JsonArray();
        for (String s : arenaBosses) ab.add(s);
        o.add("arenaBosses", ab);
        o.addProperty("arenaRadius", arenaRadius);
        return o;
    }
}
