package com.rtshop.story;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.rtshop.RtShop;
import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.PathPackResources;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraftforge.event.AddPackFindersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.loading.FMLPaths;
import net.minecraftforge.forgespi.language.IModFileInfo;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

/**
 * 보스 구조물을 드물게: 보스 모드의 구조물 배치(structure_set)의 간격을 늘린 데이터팩을 만들어 가장 위에 얹는다.
 * 원래 값은 그 모드 jar 에서 읽어 비율만 곱하므로 모드가 바뀌어도 맞는다. 새로 만들어지는 땅에만 적용된다.
 * config/rtshop/structures.json — 모드별 배율, 구조물 세트별 배율(덮어쓰기), 0 이나 1 은 그대로.
 * 3.80 (사용자 11-28 14:05 "야생에서 spmovesets의 보스 구조물과 같은 구조물들이 나오지 않도록"): off 에 적은 모드(또는 모드:세트)의 구조물은 배치 확률(frequency)을 0 으로 —
 * 새로 만들어지는 땅에 아예 생기지 않는다 (이미 만들어진 땅의 구조물은 남는다). 기본 off = ["spmovesets"].
 * 3.90 (사용자 11-29 17:45 "카스와 나머지 3마리와 관련된 모든 것들은 자연에서 생성되지 않도록"): 기본 off 에 Bosses of Mass Destruction
 * (리치의 탑 · 옵시딜리스 제단 · 건틀릿 경기장 · 공허의 꽃 동굴). 옛 파일에도 한 번 넣는다 (offVersion).
 */
@Mod.EventBusSubscriber(modid = RtShop.MODID, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class StructureRarity {
    private StructureRarity() {
    }

    public static final String PACK_ID = "rtshop_story_structures";

    public boolean enabled = true;
    /** 모드 ID -> 간격 배율 */
    public final Map<String, Double> mods = new LinkedHashMap<>();
    /** 구조물 세트 ID(모드:이름) -> 간격 배율 (mods 보다 우선) */
    public final Map<String, Double> sets = new LinkedHashMap<>();
    /** 3.80: 아예 생기지 않게 할 구조물 — "모드" (그 모드의 모든 구조물 세트) 또는 "모드:세트". */
    public final java.util.Set<String> off = new java.util.LinkedHashSet<>();
    /**
     * 3.94.6 (RV-3): 시작 조각을 잘못 고르는 건축물을 고친다 (START_FIX). false 면 그 모드가 만든 그대로.
     */
    public boolean fixStartPieces = true;
    /** structures.json 에 off 칸이 없던 옛 파일: 기본값을 넣어 다시 쓴다. */
    transient boolean migrated;
    /** off 의 기본값을 덧붙인 판 (2 = 3.90: Bosses of Mass Destruction, 3 = 3.90.2: 그중 리치의 탑만 끄고 나머지 셋은 드물게). */
    public static final int OFF_VERSION = 4;
    /** 3.92.1 (R-1, 사용자 12-01 "생기지 않게 끄기"): Iron's Spells 의 건축물 9곳(Dead King 의 지하 묘지 · 성채 · 얼음 거미 굴 · 마법사 탑 …) — 이야기 밖의 보스가 있는 곳. */
    public static final String IRONS = "irons_spellbooks";
    public static final String BOMD = "bosses_of_mass_destruction";
    public static final String BOMD_LICH_TOWER = BOMD + ":lich_tower";
    public static final List<String> BOMD_WORLD_BOSS_SETS = List.of(BOMD + ":obsidilith_arena", BOMD + ":gauntlet_arena", BOMD + ":void_blossom");
    public static final double BOMD_WORLD_BOSS_SPACING = 5.0;
    /** 마지막으로 만든 결과: 세트 ID -> "원래 간격 → 새 간격" */
    public static final Map<String, String> LAST = new LinkedHashMap<>();

    static StructureRarity defaults() {
        StructureRarity c = new StructureRarity();
        c.mods.put("cataclysm", 1.8);
        c.mods.put("mowziesmobs", 1.6);
        c.mods.put("aquamirae", 1.4);
        // 보스가 없는 작은 구조물은 그대로
        c.sets.put("cataclysm:amethyst_nest", 1.0);
        c.sets.put("cataclysm:abandoned_structures", 1.0);
        c.sets.put("aquamirae:surface", 1.0);
        c.sets.put("aquamirae:outpost", 1.0);
        c.off.add("spmovesets");
        // 3.90.2 (P-18): 리치의 탑만 끄고, 나머지 셋(월드 보스의 건축물)은 간격 5배 = 원래의 약 1/25 (사용자 답 「나」)
        c.off.add(BOMD_LICH_TOWER);
        for (String set : BOMD_WORLD_BOSS_SETS) c.sets.put(set, BOMD_WORLD_BOSS_SPACING);
        c.off.add(IRONS);
        return c;
    }

    static Path file() {
        return FMLPaths.CONFIGDIR.get().resolve("rtshop").resolve("structures.json");
    }

    static Path packDir() {
        return FMLPaths.CONFIGDIR.get().resolve("rtshop").resolve("generated").resolve(PACK_ID);
    }

    public static StructureRarity load() {
        StructureRarity d = defaults();
        Path f = file();
        try {
            if (Files.exists(f)) {
                JsonObject o = JsonParser.parseString(Files.readString(f, StandardCharsets.UTF_8)).getAsJsonObject();
                StructureRarity c = new StructureRarity();
                if (o.has("enabled")) c.enabled = o.get("enabled").getAsBoolean();
                if (o.has("fixStartPieces")) c.fixStartPieces = o.get("fixStartPieces").getAsBoolean();
                if (o.has("mods")) for (Map.Entry<String, JsonElement> e : o.getAsJsonObject("mods").entrySet()) c.mods.put(e.getKey(), e.getValue().getAsDouble());
                if (o.has("sets")) for (Map.Entry<String, JsonElement> e : o.getAsJsonObject("sets").entrySet()) c.sets.put(e.getKey(), e.getValue().getAsDouble());
                if (o.has("off") && o.get("off").isJsonArray()) {
                    for (JsonElement e : o.getAsJsonArray("off")) {
                        String id = e.getAsString().trim();
                        if (!id.isEmpty()) c.off.add(id);
                    }
                } else {
                    c.off.addAll(d.off);   // 3.80 전의 파일: 기본(spmovesets 끔)을 넣고 파일에도 적는다
                    c.migrated = true;
                }
                int offVersion = o.has("offVersion") ? o.get("offVersion").getAsInt() : 1;
                if (upgrade(c, offVersion)) c.migrated = true;
                if (c.migrated) write(f, c);
                return c;
            }
            write(f, d);
        } catch (Exception ex) {
            RtShop.LOGGER.warn("[rtshop] structures.json 을 읽지 못했습니다: {}", ex.toString());
        }
        return d;
    }

    /** 옛 판의 파일을 지금 판으로 (바뀌었으면 true). 운영자가 적은 다른 줄은 그대로 둔다. */
    static boolean upgrade(StructureRarity c, int offVersion) {
        boolean changed = false;
        if (offVersion < 2) {   // 3.90: 옛 파일의 off 에 Bosses of Mass Destruction 을 한 번 넣는다
            c.off.add(BOMD);
            changed = true;
        }
        if (offVersion < 3) {   // 3.90.2 (P-18): 모드째 끄던 것을 리치의 탑만으로 — 나머지 셋은 간격 5배 (운영자가 그 줄을 지웠으면 그대로 둔다)
            if (c.off.remove(BOMD)) {
                c.off.add(BOMD_LICH_TOWER);
                for (String set : BOMD_WORLD_BOSS_SETS) c.sets.putIfAbsent(set, BOMD_WORLD_BOSS_SPACING);
            }
            changed = true;
        }
        if (offVersion < 4) {   // 3.92.1 (R-1): Iron's Spells 의 건축물(이야기 밖의 보스)을 끈다
            c.off.add(IRONS);
            changed = true;
        }
        return changed;
    }

    /** 점검용: 옛 판(off 목록 · 판 번호)의 파일을 올린 결과. */
    public static StructureRarity upgradedForTest(java.util.Collection<String> off, int offVersion) {
        StructureRarity c = new StructureRarity();
        c.off.addAll(off);
        upgrade(c, offVersion);
        return c;
    }

    private static void write(Path f, StructureRarity c) throws java.io.IOException {
        Files.createDirectories(f.getParent());
        JsonObject o = new JsonObject();
        o.addProperty("_help", "보스 구조물을 드물게: mods 는 모드별 구조물 간격 배율(1.8 이면 1.8배 멀리), sets 는 구조물 세트별 배율(우선). "
                + "1 은 그대로. off (3.80): 아예 생기지 않게 할 구조물 — \"모드\" 또는 \"모드:세트\" (기본 spmovesets · bosses_of_mass_destruction:lich_tower — 3.90.2 부터 그 모드의 나머지 셋은 sets 의 5배로 드물게). 새로 만들어지는 땅에만 적용되며 서버를 다시 켜야 바뀐다.");
        o.addProperty("enabled", c.enabled);
        o.addProperty("fixStartPieces", c.fixStartPieces);
        JsonObject m = new JsonObject();
        c.mods.forEach(m::addProperty);
        o.add("mods", m);
        JsonObject s = new JsonObject();
        c.sets.forEach(s::addProperty);
        o.add("sets", s);
        com.google.gson.JsonArray a = new com.google.gson.JsonArray();
        c.off.forEach(a::add);
        o.add("off", a);
        o.addProperty("offVersion", OFF_VERSION);
        Files.writeString(f, new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create().toJson(o), StandardCharsets.UTF_8);
    }

    /** 3.80: 이 구조물 세트를 끄는가 (모드째 또는 세트 하나). */
    boolean isOff(String mod, String id) {
        return off.contains(mod) || off.contains(id);
    }

    /** 3.80: 배치 확률을 0 으로 — 그 배치는 아무 청크에도 구조물을 놓지 않는다 (간격 · 분리 · 소금은 그대로). 원래 JSON 이 아니면 null. */
    public static JsonObject disable(JsonObject set) {
        if (!set.has("placement") || !set.get("placement").isJsonObject()) return null;
        JsonObject out = set.deepCopy();
        out.getAsJsonObject("placement").addProperty("frequency", 0.0);
        return out;
    }

    private static final java.util.Set<String> JIGSAW_KEYS = java.util.Set.of("type", "biomes", "step", "spawn_overrides", "terrain_adaptation", "start_pool",
            "start_jigsaw_name", "size", "start_height", "project_start_to_heightmap", "max_distance_from_center", "use_expansion_hack");

    /**
     * 3.92.0 (L-5, 사용자 11-30 21:32 "spmovesets의 가챠 구조물도 나오지 않게"): 끈 모드가 바닐라 구조물(마을 다섯)을 제 종류로 덮어쓴 것을 바닐라의 조각 맞춤(jigsaw) 구조물로 되돌린다.
     * spmovesets 는 data/minecraft/worldgen/structure/village_*.json 의 type 을 spmovesets:village 로 바꾸고 "santuario" 를 적어, 마을마다 뽑기 제단(spmovesets:gacha)이 든 성소를 붙인다.
     * 그 파일에서 type 을 minecraft:jigsaw 로, 바닐라가 모르는 칸을 빼면 바닐라 마을 그대로다. 그 모드의 종류가 아니거나 start_pool 이 없으면 null.
     */
    public static JsonObject vanillaJigsaw(JsonObject structure, String mod) {
        if (!structure.has("type") || !structure.has("start_pool") || !structure.get("type").getAsString().startsWith(mod + ":")) return null;
        JsonObject out = new JsonObject();
        for (Map.Entry<String, JsonElement> e : structure.entrySet()) if (JIGSAW_KEYS.contains(e.getKey())) out.add(e.getKey(), e.getValue());
        out.addProperty("type", "minecraft:jigsaw");
        return out;
    }

    /** 간격을 곱한다. 간격은 분리보다 커야 하므로 분리도 같이 늘린다. 원래 JSON 이 아니면 null. */
    public static JsonObject scale(JsonObject set, double k) {
        if (!set.has("placement") || !set.get("placement").isJsonObject()) return null;
        JsonObject pl = set.getAsJsonObject("placement");
        if (!pl.has("spacing") || !pl.has("separation")) return null;
        int sp = pl.get("spacing").getAsInt();
        int se = pl.get("separation").getAsInt();
        int nsp = Math.min(4096, Math.max(sp, (int) Math.round(sp * k)));
        int nse = Math.min(nsp - 1, Math.max(se, (int) Math.round(se * k)));
        JsonObject out = set.deepCopy();
        JsonObject np = out.getAsJsonObject("placement");
        np.addProperty("spacing", nsp);
        np.addProperty("separation", Math.max(0, nse));
        return out;
    }

    /** 모드 jar 를 읽어 config/rtshop/generated 아래에 데이터팩을 만든다. 만든 세트 수. */
    public static int build(StructureRarity c) {
        LAST.clear();
        Path root = packDir();
        try {
            if (Files.exists(root)) {
                try (Stream<Path> w = Files.walk(root)) {
                    List<Path> all = new ArrayList<>(w.toList());
                    all.sort((x, y) -> y.getNameCount() - x.getNameCount());
                    for (Path p : all) Files.deleteIfExists(p);
                }
            }
            Files.createDirectories(root);
            Files.writeString(root.resolve("pack.mcmeta"),
                    "{\"pack\":{\"pack_format\":15,\"description\":\"RT Shop: 보스 구조물을 드물게 · 끈 구조물\"}}", StandardCharsets.UTF_8);
            int n = noWildPets(root);   // 3.92.1 (M-1): 구조물 설정과 상관없이
            n += lootRulesLast(root);
            if (c.fixStartPieces) n += fixStarts(root);
            if (!c.enabled) return n;
            java.util.Set<String> mods = new java.util.LinkedHashSet<>(c.mods.keySet());
            for (String o : c.off) mods.add(o.contains(":") ? o.substring(0, o.indexOf(':')) : o);
            for (String s : c.sets.keySet()) if (s.contains(":")) mods.add(s.substring(0, s.indexOf(':')));   // 3.90.2: sets 에만 적힌 모드도
            for (String mod : mods) {
                IModFileInfo info = ModList.get().getModFileById(mod);
                if (info == null) continue;
                if (c.off.contains(mod)) {   // 3.92.0 (L-5): 끈 모드가 덮어쓴 바닐라 구조물(마을의 뽑기 성소)을 바닐라로 되돌린다
                    Path over = info.getFile().findResource("data", "minecraft", "worldgen", "structure");
                    if (over != null && Files.isDirectory(over)) {
                        List<Path> ofs;
                        try (Stream<Path> w = Files.list(over)) {
                            ofs = w.filter(p -> p.getFileName().toString().endsWith(".json")).toList();
                        }
                        for (Path p : ofs) {
                            JsonObject back = vanillaJigsaw(JsonParser.parseString(Files.readString(p, StandardCharsets.UTF_8)).getAsJsonObject(), mod);
                            if (back == null) continue;
                            String name = p.getFileName().toString();
                            Path dest = root.resolve("data").resolve("minecraft").resolve("worldgen").resolve("structure").resolve(name);
                            Files.createDirectories(dest.getParent());
                            Files.writeString(dest, back.toString(), StandardCharsets.UTF_8);
                            LAST.put("minecraft:" + name.replace(".json", "") + " (" + mod + ")", "vanilla");
                            n++;
                        }
                    }
                }
                Path dir = info.getFile().findResource("data", mod, "worldgen", "structure_set");
                if (dir == null || !Files.isDirectory(dir)) continue;
                List<Path> files;
                try (Stream<Path> w = Files.list(dir)) {
                    files = w.filter(p -> p.getFileName().toString().endsWith(".json")).toList();
                }
                for (Path p : files) {
                    String name = p.getFileName().toString().replace(".json", "");
                    String id = mod + ":" + name;
                    JsonObject out;
                    JsonObject set;
                    if (c.isOff(mod, id)) {
                        set = JsonParser.parseString(Files.readString(p, StandardCharsets.UTF_8)).getAsJsonObject();
                        out = disable(set);
                        if (out == null) continue;
                        Path dest = root.resolve("data").resolve(mod).resolve("worldgen").resolve("structure_set").resolve(name + ".json");
                        Files.createDirectories(dest.getParent());
                        Files.writeString(dest, out.toString(), StandardCharsets.UTF_8);
                        LAST.put(id, "off");
                        n++;
                        continue;
                    }
                    Double kk = c.sets.getOrDefault(id, c.mods.get(mod));
                    if (kk == null) continue;
                    double k = kk;
                    if (k <= 0 || Math.abs(k - 1) < 1e-3) continue;
                    set = JsonParser.parseString(Files.readString(p, StandardCharsets.UTF_8)).getAsJsonObject();
                    out = scale(set, k);
                    if (out == null) continue;
                    Path dest = root.resolve("data").resolve(mod).resolve("worldgen").resolve("structure_set").resolve(name + ".json");
                    Files.createDirectories(dest.getParent());
                    Files.writeString(dest, out.toString(), StandardCharsets.UTF_8);
                    LAST.put(id, set.getAsJsonObject("placement").get("spacing").getAsInt() + " → " + out.getAsJsonObject("placement").get("spacing").getAsInt());
                    n++;
                }
            }
            if (n > 0) RtShop.LOGGER.info("[rtshop] 보스 구조물 간격 조정 · 끈 구조물: {}", LAST);
            return n;
        } catch (Exception ex) {
            RtShop.LOGGER.warn("[rtshop] 구조물 데이터팩을 만들지 못했습니다: {}", ex.toString());
            return 0;
        }
    }

    /**
     * 3.94.6 (RV-3, 사용자 12-02 "모드팩의 그 어느 부분에서도 오류가 나오지 않도록"): 시작 조각을 잘못 고르는 건축물.
     * {건축물 ID, 시작 직소가 든 조각}. Bosses'Rise(fdbosses 3.2)의 「가라앉은 성채」(malkuth_arena)는 코드가 시작 직소로
     * fdbosses:malkuth_arena_part_1 을 요구하는데, 시작 풀(fdbosses:malkuth_arena)에는 성채의 조각 16개가 모두 들어 있어 그 가운데 아무 조각이나 뽑는다.
     * part_1 이 아닌 조각이 뽑히면 "No starting jigsaw … found in start pool" 오류만 남기고 그 자리에는 성채가 생기지 않는다 (모드팩 시험의 로그에서 확인).
     * 이야기의 2장 · 3장이 이 성채를 찾아가므로, 시작 풀을 "part_1 하나"로 바꾼 건축물 설정을 데이터팩에 얹는다. 이어 붙는 조각은 원래 풀을 그대로 쓴다.
     */
    public static final String[][] START_FIX = {{"fdbosses:malkuth_arena", "fdbosses:malkuth_arena/malkuth_arena_part_1"}};

    /**
     * 건축물 JSON 과 그 시작 풀 JSON 에서, 시작 풀을 piece 하나만 든 새 풀(newPool)로 바꾼 {건축물 JSON, 새 풀 JSON} 을 만든다.
     * start_pool 이 없거나, 풀에 그 조각이 없거나, 풀에 그 조각뿐이면(고칠 것이 없음) null.
     */
    public static JsonObject[] startFix(JsonObject structure, JsonObject pool, String piece, String newPool) {
        try {
            if (!structure.has("start_pool") || !structure.get("start_pool").isJsonPrimitive()) return null;
            if (!pool.has("elements") || !pool.get("elements").isJsonArray()) return null;
            JsonObject hit = null;
            int count = 0;
            for (JsonElement e : pool.getAsJsonArray("elements")) {
                if (!e.isJsonObject() || !e.getAsJsonObject().has("element") || !e.getAsJsonObject().get("element").isJsonObject()) continue;
                count++;
                JsonObject el = e.getAsJsonObject().getAsJsonObject("element");
                if (el.has("location") && el.get("location").isJsonPrimitive() && piece.equals(el.get("location").getAsString())) hit = el;
            }
            if (hit == null || count <= 1) return null;
            JsonObject st = structure.deepCopy();
            st.addProperty("start_pool", newPool);
            JsonObject np = new JsonObject();
            np.addProperty("fallback", "minecraft:empty");
            com.google.gson.JsonArray els = new com.google.gson.JsonArray();
            JsonObject one = new JsonObject();
            one.addProperty("weight", 1);
            one.add("element", hit.deepCopy());
            els.add(one);
            np.add("elements", els);
            return new JsonObject[]{st, np};
        } catch (Throwable t) {
            return null;
        }
    }

    /** START_FIX 의 건축물을 고친 파일을 데이터팩에 쓴다. 쓴 건축물 수. */
    static int fixStarts(Path root) {
        int n = 0;
        for (String[] f : START_FIX) {
            try {
                int c = f[0].indexOf(':');
                String mod = f[0].substring(0, c), name = f[0].substring(c + 1);
                IModFileInfo info = ModList.get().getModFileById(mod);
                if (info == null) continue;
                Path sp = info.getFile().findResource("data", mod, "worldgen", "structure", name + ".json");
                if (sp == null || !Files.exists(sp)) continue;
                JsonObject st = JsonParser.parseString(Files.readString(sp, StandardCharsets.UTF_8)).getAsJsonObject();
                if (!st.has("start_pool") || !st.get("start_pool").isJsonPrimitive()) continue;
                String pool = st.get("start_pool").getAsString();
                int pc = pool.indexOf(':');
                if (pc <= 0) continue;
                Path pp = info.getFile().findResource("data", pool.substring(0, pc), "worldgen", "template_pool", pool.substring(pc + 1) + ".json");
                if (pp == null || !Files.exists(pp)) continue;
                JsonObject pj = JsonParser.parseString(Files.readString(pp, StandardCharsets.UTF_8)).getAsJsonObject();
                String newName = "start/" + mod + "_" + name.replace('/', '_');
                JsonObject[] out = startFix(st, pj, f[1], RtShop.MODID + ":" + newName);
                if (out == null) continue;
                Path sd = root.resolve("data").resolve(mod).resolve("worldgen").resolve("structure").resolve(name + ".json");
                Path pd = root.resolve("data").resolve(RtShop.MODID).resolve("worldgen").resolve("template_pool").resolve(newName + ".json");
                Files.createDirectories(sd.getParent());
                Files.createDirectories(pd.getParent());
                Files.writeString(pd, out[1].toString(), StandardCharsets.UTF_8);
                Files.writeString(sd, out[0].toString(), StandardCharsets.UTF_8);
                LAST.put(f[0] + " (start)", f[1]);
                n++;
            } catch (Throwable t) {
                RtShop.LOGGER.warn("[rtshop] 건축물 {} 의 시작 조각을 고치지 못했습니다: {}", f[0], t.toString());
            }
        }
        return n;
    }

    /**
     * 3.92.1 (D-1 의 목록이 드러낸 구멍): RT Shop 의 전리품 규칙(rtshop:loot_rules)을 **맨 마지막**에 돌게 한다.
     * 전리품 수정자는 global_loot_modifiers.json 에 적힌 순서대로 도는데, 우리 것이 Artifacts · Iron's Spells · TaCZ … 의 "상자에 물건을 더하는" 수정자보다 먼저 돌아
     * 그들이 뒤에 넣은 물건(유물 · 반지 · 총 · 금지한 모드의 물건)은 걸러지지 않았다 — 금지 목록(lootBan)도, 야생 상자 규칙도.
     * Forge 는 뒤에 읽는 팩이 같은 항목을 다시 적으면 그 항목을 목록의 끝으로 옮기므로, 가장 위에 얹는 이 데이터팩에 한 번 더 적는다. 쓴 파일 수.
     */
    static int lootRulesLast(Path root) {
        try {
            Path dest = root.resolve("data").resolve("forge").resolve("loot_modifiers").resolve("global_loot_modifiers.json");
            Files.createDirectories(dest.getParent());
            Files.writeString(dest, "{\"replace\":false,\"entries\":[\"rtshop:loot_rules\"]}", StandardCharsets.UTF_8);
            return 1;
        } catch (Throwable t) {
            RtShop.LOGGER.warn("[rtshop] 전리품 규칙을 마지막에 돌게 하는 데이터팩을 만들지 못했습니다: {}", t.toString());
            return 0;
        }
    }

    /** 점검용: 바이옴의 스폰 목록에서 뺀 생물. */
    public static final java.util.Set<String> NO_WILD = new java.util.concurrent.ConcurrentSkipListSet<>();

    /**
     * 3.92.1 (M-1, 사용자 12-01 "adorable hamster 모드의 모든 생물들의 야생 스폰을 막고"): 저절로 생기면 안 되는 생물(mob_rules.json 의 noNaturalSpawn ·
     * 펫 뽑기 목록)을 **바이옴의 스폰 목록에서 아예 뺀다** (forge:remove_spawns). 3.84 부터 스폰 순간에 취소해 왔지만(MobRules.onSpawn),
     * 그 길은 모드가 다른 방법으로 넣거나 지형이 처음 만들어질 때의 무리 스폰에서 새어 나갈 수 있다 — 목록에 없으면 어느 길로도 고르지 않는다.
     * 등록된 생물만 적는다(없는 ID 는 데이터팩을 깨뜨린다). 쓴 파일 수 (0 또는 1).
     */
    static int noWildPets(Path root) {
        NO_WILD.clear();
        try {
            com.rtshop.rules.MobRules.Config mr = com.rtshop.rules.MobRules.get();
            java.util.Set<String> want = new java.util.TreeSet<>();
            for (net.minecraft.resources.ResourceLocation id : net.minecraftforge.registries.ForgeRegistries.ENTITY_TYPES.getKeys()) {
                if (mr.noNaturalSpawn.contains(id.toString()) || mr.noNaturalSpawn.contains(id.getNamespace() + ":*")) want.add(id.toString());
            }
            if (mr.petPoolNoNaturalSpawn) {
                java.util.Set<String> pool = new java.util.LinkedHashSet<>();
                Path gf = FMLPaths.CONFIGDIR.get().resolve("rtshop").resolve("gacha.json");
                if (Files.exists(gf)) {   // 펫 뽑기 목록은 서버가 켜질 때 채워진다 — 여기서는 파일에 적힌 것만 읽는다
                    JsonObject g = JsonParser.parseString(Files.readString(gf, StandardCharsets.UTF_8)).getAsJsonObject();
                    if (g.has("pools") && g.getAsJsonObject("pools").has("pet")) {
                        for (JsonElement e : g.getAsJsonObject("pools").getAsJsonArray("pet")) {
                            if (e.isJsonObject() && e.getAsJsonObject().has("entity")) pool.add(e.getAsJsonObject().get("entity").getAsString().trim());
                        }
                    }
                }
                if (pool.isEmpty()) pool.addAll(List.of("minecraft:wolf", "minecraft:cat", "minecraft:parrot", "quark:shiba", "quark:foxhound"));   // 첫 실행: 늘 드는 것들
                for (String id : pool) {
                    net.minecraft.resources.ResourceLocation rl = net.minecraft.resources.ResourceLocation.tryParse(id);
                    if (rl != null && net.minecraftforge.registries.ForgeRegistries.ENTITY_TYPES.containsKey(rl)) want.add(rl.toString());
                }
            }
            if (want.isEmpty()) return 0;
            JsonObject o = new JsonObject();
            o.addProperty("type", "forge:remove_spawns");
            JsonObject any = new JsonObject();
            any.addProperty("type", "forge:any");
            o.add("biomes", any);
            com.google.gson.JsonArray ids = new com.google.gson.JsonArray();
            for (String id : want) ids.add(id);
            o.add("entity_types", ids);
            Path dest = root.resolve("data").resolve(RtShop.MODID).resolve("forge").resolve("biome_modifier").resolve("no_wild_pets.json");
            Files.createDirectories(dest.getParent());
            Files.writeString(dest, o.toString(), StandardCharsets.UTF_8);
            NO_WILD.addAll(want);
            RtShop.LOGGER.info("[rtshop] 저절로 생기지 않는 생물 {}종을 바이옴의 스폰 목록에서 뺍니다.", want.size());
            return 1;
        } catch (Throwable t) {
            RtShop.LOGGER.warn("[rtshop] 야생 스폰 제거 데이터팩을 만들지 못했습니다: {}", t.toString());
            return 0;
        }
    }

    @SubscribeEvent
    public static void onPacks(AddPackFindersEvent event) {
        if (event.getPackType() != PackType.SERVER_DATA) return;
        int n = build(load());
        if (n <= 0) return;
        Path root = packDir();
        Pack pack = Pack.readMetaAndCreate(PACK_ID, Component.literal("RT Shop 보스 구조물"), true,
                id -> new PathPackResources(id, root, true), PackType.SERVER_DATA, Pack.Position.TOP, PackSource.BUILT_IN);
        if (pack != null) event.addRepositorySource(consumer -> consumer.accept(pack));
    }
}
