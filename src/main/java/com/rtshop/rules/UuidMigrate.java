package com.rtshop.rules;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.authlib.GameProfile;
import com.rtshop.RtShop;
import com.rtshop.story.StoryText;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.UuidArgument;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntArrayTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.LongArrayTag;
import net.minecraft.nbt.LongTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.dedicated.DedicatedServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.storage.RegionFile;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerAboutToStartEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.loading.FMLPaths;

import java.io.ByteArrayInputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.stream.Stream;

/**
 * 3.94.0 (사용자 12-01 19:12 UM-1): 정품 UUID ↔ 오프라인 UUID 사이에서 플레이어 기록을 옮긴다.
 * <p>
 * server.properties 의 online-mode 를 바꾸면 같은 이름이라도 UUID 가 달라져(정품 = Mojang 의 4판, 오프라인 = "OfflinePlayer:이름" 의 3판)
 * 가방 · 발전 과제 · RT Shop 의 Gold/퀘스트/직업/토지 · 화이트리스트 · OP 가 모두 "다른 사람"의 것이 된다.
 * 전용 서버가 켜질 때(월드를 읽기 전, ServerAboutToStart) **지금의 모드에 맞는 UUID 쪽으로** 한 번에 옮긴다 — 어느 방향이든, 몇 번이든.
 * <ul>
 * <li>짝(이름 · 정품 UUID · 오프라인 UUID): whitelist.json · ops.json · usercache.json 의 4판 UUID 에서 찾고 config/rtshop/uuid_migrate.json 에 적어 둔다
 *     (그 파일들의 UUID 를 바꾸고 나면 정품 UUID 를 다시 알 길이 없으므로). 빠진 사람은 /rtshop uuid add &lt;이름&gt; &lt;정품 UUID&gt;.</li>
 * <li>옮길 사람: 반대쪽 UUID 의 playerdata 가 있는 짝. 처음에는 정품 → 오프라인만(정품 쪽이 진짜 기록), 한 번 옮긴 뒤로는 양쪽 다 있으면 새로 고쳐진 쪽이 이긴다.</li>
 * <li>옮기는 것: 월드 폴더의 파일 이름(playerdata · advancements · stats · 그 밖에 이름에 UUID 가 든 파일), NBT 파일 안의 UUID(정수 넷 · 글자 · 열쇠 · Most/Least),
 *     글 파일(json · snbt), 서버 폴더의 whitelist/ops/banned-players, config/rtshop 의 json, 청크(region · entities) 안의 주인 UUID, 이름 → UUID 캐시.</li>
 * <li>고치기 전의 파일은 &lt;월드&gt;/rtshop_uuid_backup/&lt;시각&gt;/ 에 그대로 복사해 둔다.</li>
 * </ul>
 */
@Mod.EventBusSubscriber(modid = RtShop.MODID)
public final class UuidMigrate {
    private UuidMigrate() {
    }

    public static final String BACKUP = "rtshop_uuid_backup";
    static final String[] LISTS = {"whitelist.json", "ops.json", "banned-players.json"};
    private static final List<String[]> NOTES = new CopyOnWriteArrayList<>();

    public static UUID offline(String name) {
        return UUID.nameUUIDFromBytes(("OfflinePlayer:" + name).getBytes(StandardCharsets.UTF_8));
    }

    // ------------------------------------------------------------------ 짝과 설정 (config/rtshop/uuid_migrate.json)

    public static final class Pair {
        public String name = "";
        public UUID online, offline;
        /** 마지막으로 옮긴 쪽: "" (아직) · "online" · "offline". */
        public String last = "";
    }

    public static final class State {
        public boolean enabled = true, scanChunks = true;
        /** 열쇠 = 정품 UUID. */
        public final Map<UUID, Pair> pairs = new LinkedHashMap<>();
        public final List<String> log = new ArrayList<>();
    }

    static Path cfgPath() {
        return FMLPaths.CONFIGDIR.get().resolve("rtshop").resolve("uuid_migrate.json");
    }

    public static State load(Path file) {
        State s = new State();
        try {
            if (!Files.exists(file)) return s;
            JsonObject o = JsonParser.parseString(Files.readString(file, StandardCharsets.UTF_8)).getAsJsonObject();
            if (o.has("enabled")) s.enabled = o.get("enabled").getAsBoolean();
            if (o.has("scanChunks")) s.scanChunks = o.get("scanChunks").getAsBoolean();
            if (o.has("pairs") && o.get("pairs").isJsonArray()) {
                for (JsonElement e : o.getAsJsonArray("pairs")) {
                    try {
                        JsonObject p = e.getAsJsonObject();
                        Pair pr = new Pair();
                        pr.name = p.get("name").getAsString();
                        pr.online = UUID.fromString(p.get("online").getAsString());
                        pr.offline = p.has("offline") ? UUID.fromString(p.get("offline").getAsString()) : offline(pr.name);
                        pr.last = p.has("last") ? p.get("last").getAsString() : "";
                        s.pairs.put(pr.online, pr);
                    } catch (Exception ignored) {
                    }
                }
            }
            if (o.has("log") && o.get("log").isJsonArray()) for (JsonElement e : o.getAsJsonArray("log")) s.log.add(e.getAsString());
        } catch (Exception e) {
            RtShop.LOGGER.warn("[rtshop] uuid_migrate.json 을 읽지 못했습니다: {}", e.toString());
        }
        return s;
    }

    public static void save(Path file, State s) {
        try {
            JsonObject o = new JsonObject();
            JsonArray help = new JsonArray();
            help.add("3.94: server.properties 의 online-mode 를 바꿨을 때 플레이어 기록을 새 UUID 로 옮깁니다 (서버가 켜질 때 저절로, 어느 방향이든). 고치기 전의 파일은 <월드>/rtshop_uuid_backup/<시각>/ 에 남습니다.");
            help.add("pairs: 이름 · 정품 UUID(online) · 오프라인 UUID(offline) · 마지막으로 옮긴 쪽(last). 화이트리스트 · OP · 이름 캐시에서 저절로 찾습니다. 빠진 사람은 게임에서 /rtshop uuid add <이름> <정품 UUID> (다음에 켤 때 옮김).");
            help.add("enabled: false 면 아무것도 옮기지 않습니다. scanChunks: false 면 청크 안의 주인 UUID(펫 · 진열대)는 건드리지 않습니다 (큰 월드에서 켜지는 시간을 줄일 때).");
            o.add("_help", help);
            o.addProperty("enabled", s.enabled);
            o.addProperty("scanChunks", s.scanChunks);
            JsonArray ps = new JsonArray();
            for (Pair p : s.pairs.values()) {
                JsonObject j = new JsonObject();
                j.addProperty("name", p.name);
                j.addProperty("online", p.online.toString());
                j.addProperty("offline", p.offline.toString());
                j.addProperty("last", p.last);
                ps.add(j);
            }
            o.add("pairs", ps);
            JsonArray lg = new JsonArray();
            for (String l : s.log) lg.add(l);
            o.add("log", lg);
            Files.createDirectories(file.getParent());
            Files.writeString(file, new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create().toJson(o), StandardCharsets.UTF_8);
        } catch (Exception e) {
            RtShop.LOGGER.warn("[rtshop] uuid_migrate.json 을 쓰지 못했습니다: {}", e.toString());
        }
    }

    /** 서버 폴더의 whitelist · ops · usercache 에서 정품(4판) UUID 와 이름의 짝을 찾아 더한다. 더한 수. */
    public static int discover(State s, Path serverRoot) {
        int added = 0;
        for (String f : new String[]{"ops.json", "whitelist.json", "usercache.json"}) {
            try {
                Path p = serverRoot.resolve(f);
                if (!Files.exists(p)) continue;
                JsonElement root = JsonParser.parseString(Files.readString(p, StandardCharsets.UTF_8));
                if (!root.isJsonArray()) continue;
                for (JsonElement e : root.getAsJsonArray()) {
                    try {
                        JsonObject o = e.getAsJsonObject();
                        if (!o.has("uuid") || !o.has("name")) continue;
                        UUID id = UUID.fromString(o.get("uuid").getAsString());
                        String name = o.get("name").getAsString();
                        if (id.version() != 4 || name.isBlank() || s.pairs.containsKey(id)) continue;
                        Pair pr = new Pair();
                        pr.name = name;
                        pr.online = id;
                        pr.offline = offline(name);
                        s.pairs.put(id, pr);
                        added++;
                    } catch (Exception ignored) {
                    }
                }
            } catch (Exception ex) {
                RtShop.LOGGER.warn("[rtshop] UUID 옮기기: {} 을(를) 읽지 못했습니다: {}", f, ex.toString());
            }
        }
        return added;
    }

    /** 지금의 모드에서 옮겨야 하는 것: 반대쪽 UUID → 지금 쓰는 UUID. */
    public static Map<UUID, UUID> plan(State s, boolean onlineMode, Path world, List<String> why) {
        Map<UUID, UUID> map = new LinkedHashMap<>();
        Path pd = world.resolve("playerdata");
        for (Pair p : s.pairs.values()) {
            UUID want = onlineMode ? p.online : p.offline, other = onlineMode ? p.offline : p.online;
            if (want.equals(other)) continue;
            Path fo = pd.resolve(other + ".dat"), fw = pd.resolve(want + ".dat");
            if (!Files.exists(fo)) continue;
            if (p.last.isEmpty() && onlineMode) continue;   // 한 번도 옮긴 적 없는 짝: 정품 쪽이 진짜 기록이다 (오프라인 쪽에 잠깐 생긴 것으로 덮지 않는다)
            if (Files.exists(fw) && !p.last.isEmpty()) {
                try {
                    if (Files.getLastModifiedTime(fo).compareTo(Files.getLastModifiedTime(fw)) <= 0) {
                        why.add(p.name + ": 양쪽 UUID 에 기록이 있고 지금 쪽이 더 새것이라 옮기지 않았습니다");
                        continue;
                    }
                } catch (IOException ignored) {
                }
            }
            map.put(other, want);
        }
        return map;
    }

    // ------------------------------------------------------------------ NBT 안의 UUID 바꾸기

    static int[] ints(UUID u) {
        long m = u.getMostSignificantBits(), l = u.getLeastSignificantBits();
        return new int[]{(int) (m >> 32), (int) m, (int) (l >> 32), (int) l};
    }

    static String bare(UUID u) {
        return u.toString().replace("-", "");
    }

    static String text(String s, Map<UUID, UUID> map) {
        String out = s;
        for (Map.Entry<UUID, UUID> e : map.entrySet()) {
            String a = e.getKey().toString();
            if (out.contains(a)) out = out.replace(a, e.getValue().toString());
            String b = bare(e.getKey());
            if (out.contains(b)) out = out.replace(b, bare(e.getValue()));
        }
        return out;
    }

    private static Tag one(Tag t, Map<UUID, UUID> map, int[] n) {
        if (t instanceof CompoundTag c) {
            compound(c, map, n);
            return t;
        }
        if (t instanceof ListTag list) {
            for (int i = 0; i < list.size(); i++) {
                Tag was = list.get(i), now = one(was, map, n);
                if (now != was) list.set(i, now);
            }
            return t;
        }
        if (t instanceof IntArrayTag ia) {
            int[] v = ia.getAsIntArray();
            if (v.length == 4) {
                UUID to = map.get(new UUID(((long) v[0] << 32) | (v[1] & 0xFFFFFFFFL), ((long) v[2] << 32) | (v[3] & 0xFFFFFFFFL)));
                if (to != null) {
                    n[0]++;
                    return new IntArrayTag(ints(to));
                }
            }
            return t;
        }
        if (t instanceof LongArrayTag la) {
            long[] v = la.getAsLongArray();
            if (v.length == 2) {
                UUID to = map.get(new UUID(v[0], v[1]));
                if (to != null) {
                    n[0]++;
                    return new LongArrayTag(new long[]{to.getMostSignificantBits(), to.getLeastSignificantBits()});
                }
            }
            return t;
        }
        if (t instanceof StringTag st) {
            String was = st.getAsString();
            if (was.length() < 32) return t;
            String now = text(was, map);
            if (!now.equals(was)) {
                n[0]++;
                return StringTag.valueOf(now);
            }
        }
        return t;
    }

    private static void compound(CompoundTag c, Map<UUID, UUID> map, int[] n) {
        for (String key : new ArrayList<>(c.getAllKeys())) {
            Tag was = c.get(key);
            if (was == null) continue;
            Tag now = one(was, map, n);
            if (now != was) c.put(key, now);
            // 옛 방식: <이름>Most · <이름>Least 두 개의 긴 정수
            if (key.endsWith("Most") && now instanceof LongTag m) {
                String lk = key.substring(0, key.length() - 4) + "Least";
                if (c.get(lk) instanceof LongTag l) {
                    UUID to = map.get(new UUID(m.getAsLong(), l.getAsLong()));
                    if (to != null) {
                        c.put(key, LongTag.valueOf(to.getMostSignificantBits()));
                        c.put(lk, LongTag.valueOf(to.getLeastSignificantBits()));
                        n[0]++;
                    }
                }
            }
        }
        // 열쇠가 UUID 인 표 (사람마다의 기록): 옮기는 쪽이 이긴다
        for (String key : new ArrayList<>(c.getAllKeys())) {
            if (key.length() < 32) continue;
            String nk = text(key, map);
            if (nk.equals(key)) continue;
            Tag v = c.get(key);
            c.remove(key);
            if (v != null) c.put(nk, v);
            n[0]++;
        }
    }

    /** 이 NBT 안의 옛 UUID 를 모두 새 UUID 로. 바꾼 곳의 수. */
    public static int rewrite(CompoundTag tag, Map<UUID, UUID> map) {
        int[] n = {0};
        compound(tag, map, n);
        return n[0];
    }

    // ------------------------------------------------------------------ 파일

    public static final class Report {
        public int renamed, nbtFiles, textFiles, chunks, regionFiles, replaced;
        public final List<String> skipped = new ArrayList<>();

        @Override
        public String toString() {
            return "파일 이름 " + renamed + " · NBT 파일 " + nbtFiles + " · 글 파일 " + textFiles + " · 청크 " + chunks + " (지역 파일 " + regionFiles + ") · 바꾼 곳 " + replaced;
        }
    }

    private static void backup(Path file, Path base, Path backup) throws IOException {
        Path rel;
        try {
            rel = base.toAbsolutePath().normalize().relativize(file.toAbsolutePath().normalize());
        } catch (Exception e) {
            rel = file.getFileName();
        }
        Path to = backup.resolve(rel.toString());
        if (Files.exists(to)) return;   // 처음 것(고치기 전)만 남긴다
        Files.createDirectories(to.getParent());
        Files.copy(file, to, StandardCopyOption.COPY_ATTRIBUTES);
    }

    private static void nbtFile(Path file, Path base, Path backup, Map<UUID, UUID> map, Report r) {
        try {
            if (Files.size(file) > 96L * 1024 * 1024) return;
            CompoundTag tag;
            boolean gz = true;
            try {
                tag = NbtIo.readCompressed(file.toFile());
            } catch (Exception notGz) {
                gz = false;
                tag = NbtIo.read(file.toFile());
            }
            if (tag == null) return;
            int n = rewrite(tag, map);
            if (n == 0) return;
            backup(file, base, backup);
            Path tmp = file.resolveSibling(file.getFileName() + ".rtshop_tmp");
            if (gz) NbtIo.writeCompressed(tag, tmp.toFile());
            else NbtIo.write(tag, tmp.toFile());
            Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING);
            r.nbtFiles++;
            r.replaced += n;
        } catch (Throwable t) {
            r.skipped.add(file.getFileName() + " (" + t.getClass().getSimpleName() + ")");
        }
    }

    private static void textFile(Path file, Path base, Path backup, Map<UUID, UUID> map, Report r) {
        try {
            if (Files.size(file) > 32L * 1024 * 1024) return;
            String was = Files.readString(file, StandardCharsets.UTF_8), now = text(was, map);
            if (now.equals(was)) return;
            backup(file, base, backup);
            Files.writeString(file, now, StandardCharsets.UTF_8);
            r.textFiles++;
            r.replaced++;
        } catch (Throwable t) {
            r.skipped.add(file.getFileName() + " (" + t.getClass().getSimpleName() + ")");
        }
    }

    private static boolean hit(byte[] raw, boolean[] first, byte[][] pats) {
        for (int i = 0; i < raw.length; i++) {
            if (!first[raw[i] & 0xFF]) continue;
            outer:
            for (byte[] p : pats) {
                if (raw[i] != p[0] || i + p.length > raw.length) continue;
                for (int k = 1; k < p.length; k++) if (raw[i + k] != p[k]) continue outer;
                return true;
            }
        }
        return false;
    }

    /** 지역 파일(region · entities) 하나: 옛 UUID 가 든 청크만 풀어서 고쳐 쓴다. */
    static void regionFile(Path mca, Path base, Path backup, Map<UUID, UUID> map, Report r) {
        List<byte[]> ps = new ArrayList<>();
        for (UUID u : map.keySet()) {
            byte[] m = new byte[8];
            long v = u.getMostSignificantBits();
            for (int i = 7; i >= 0; i--) {
                m[i] = (byte) v;
                v >>= 8;
            }
            ps.add(m);
            ps.add(u.toString().getBytes(StandardCharsets.US_ASCII));
        }
        byte[][] pats = ps.toArray(new byte[0][]);
        boolean[] first = new boolean[256];
        for (byte[] p : pats) first[p[0] & 0xFF] = true;
        boolean saved = false;
        try (RegionFile rf = new RegionFile(mca, mca.getParent(), false)) {
            for (int z = 0; z < 32; z++) {
                for (int x = 0; x < 32; x++) {
                    ChunkPos pos = new ChunkPos(x, z);
                    try {
                        if (!rf.hasChunk(pos)) continue;
                        byte[] raw;
                        try (DataInputStream in = rf.getChunkDataInputStream(pos)) {
                            if (in == null) continue;
                            raw = in.readAllBytes();
                        }
                        if (!hit(raw, first, pats)) continue;
                        CompoundTag tag = NbtIo.read(new DataInputStream(new ByteArrayInputStream(raw)));
                        int n = rewrite(tag, map);
                        if (n == 0) continue;
                        if (!saved) {
                            backup(mca, base, backup);
                            saved = true;
                            r.regionFiles++;
                        }
                        try (DataOutputStream out = rf.getChunkDataOutputStream(pos)) {
                            NbtIo.write(tag, out);
                        }
                        r.chunks++;
                        r.replaced += n;
                    } catch (Throwable t) {
                        r.skipped.add(mca.getFileName() + " [" + x + "," + z + "] (" + t.getClass().getSimpleName() + ")");
                    }
                }
            }
        } catch (Throwable t) {
            r.skipped.add(mca.getFileName() + " (" + t.getClass().getSimpleName() + ")");
        }
    }

    private static boolean skipDir(String name) {
        return name.equals("region") || name.equals("entities") || name.equals("poi") || name.equals(BACKUP) || name.equals(PlayerWipe.BACKUP) || name.equals("datapacks");
    }

    /**
     * 옛 UUID → 새 UUID 로 모두 옮긴다. world = 월드 폴더, serverRoot = 서버 폴더(whitelist 등, null 이면 건너뜀), config = config/rtshop (null 이면 건너뜀).
     */
    public static Report migrate(Path world, Path serverRoot, Path config, Map<UUID, UUID> map, Path backup, boolean scanChunks) {
        Report r = new Report();
        if (map.isEmpty()) return r;
        List<Path> files = new ArrayList<>(), regions = new ArrayList<>();
        try (Stream<Path> st = Files.walk(world, 8)) {
            st.forEach(p -> {
                Path rel = world.relativize(p);
                boolean chunkDir = false;
                for (Path part : rel) {
                    String nm = part.toString();
                    if (nm.equals("region") || nm.equals("entities")) chunkDir = true;
                    else if (skipDir(nm)) return;
                }
                if (!Files.isRegularFile(p)) return;
                if (chunkDir) {
                    if (p.getFileName().toString().endsWith(".mca")) regions.add(p);
                } else files.add(p);
            });
        } catch (IOException e) {
            r.skipped.add("월드 폴더 (" + e + ")");
        }
        for (Path f : files) {
            Path file = f;
            String name = f.getFileName().toString();
            try {
                String to = text(name, map);
                if (!to.equals(name)) {
                    Path dest = f.resolveSibling(to);
                    backup(f, world, backup);
                    if (Files.exists(dest)) backup(dest, world, backup);   // 새 UUID 쪽에 잠깐 생긴 것: 백업에 남기고 덮는다
                    Files.move(f, dest, StandardCopyOption.REPLACE_EXISTING);
                    file = dest;
                    name = to;
                    r.renamed++;
                }
            } catch (Throwable t) {
                r.skipped.add(name + " (" + t.getClass().getSimpleName() + ")");
                continue;
            }
            String low = name.toLowerCase(Locale.ROOT);
            if (low.endsWith(".dat") || low.endsWith(".dat_old") || low.endsWith(".nbt")) nbtFile(file, world, backup, map, r);
            else if (low.endsWith(".json") || low.endsWith(".snbt") || low.endsWith(".txt")) textFile(file, world, backup, map, r);
        }
        if (serverRoot != null) {
            for (String f : LISTS) {
                Path p = serverRoot.resolve(f);
                if (Files.isRegularFile(p)) textFile(p, serverRoot, backup.resolve("_server"), map, r);
            }
        }
        if (config != null && Files.isDirectory(config)) {
            try (Stream<Path> st = Files.walk(config, 4)) {
                st.filter(p -> Files.isRegularFile(p) && p.getFileName().toString().endsWith(".json") && !p.getFileName().toString().equals("uuid_migrate.json"))
                        .forEach(p -> textFile(p, config, backup.resolve("_config"), map, r));
            } catch (IOException e) {
                r.skipped.add("config (" + e + ")");
            }
        }
        if (scanChunks) {
            int i = 0;
            for (Path mca : regions) {
                regionFile(mca, world, backup, map, r);
                if (++i % 25 == 0) RtShop.LOGGER.info("[rtshop] UUID 옮기기: 청크 파일 {}/{} …", i, regions.size());
            }
        }
        return r;
    }

    // ------------------------------------------------------------------ 서버가 켜질 때

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onAboutToStart(ServerAboutToStartEvent event) {
        try {
            onAboutToStart$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("UuidMigrate.onAboutToStart", rtshop$t);
        }
    }

    private static void onAboutToStart$safe(ServerAboutToStartEvent event) {
        NOTES.clear();
        if (!(event.getServer() instanceof DedicatedServer ds)) return;   // 싱글 · LAN 은 계정이 바뀌지 않는다
        if (Boolean.getBoolean("rtshop.selftest") || Boolean.getBoolean("rtshop.clienttest")) return;
        try {
            run(ds, ds.getProperties().onlineMode, ds.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize(), Path.of("").toAbsolutePath().normalize(), cfgPath());
        } catch (Throwable t) {
            RtShop.LOGGER.error("[rtshop] UUID 옮기기를 하지 못했습니다 (기록은 건드리지 않았거나 백업에 있습니다)", t);
        }
    }

    public static Report run(MinecraftServer server, boolean onlineMode, Path world, Path serverRoot, Path cfg) {
        State s = load(cfg);
        if (!s.enabled) return new Report();
        int found = discover(s, serverRoot);
        List<String> why = new ArrayList<>();
        Map<UUID, UUID> map = plan(s, onlineMode, world, why);
        for (String w : why) RtShop.LOGGER.warn("[rtshop] UUID 옮기기: {}", w);
        // 오프라인 모드인데 짝을 모르는 정품 UUID 의 기록
        if (!onlineMode) {
            List<String> unknown = orphans(s, world);
            if (!unknown.isEmpty()) {
                String ids = String.join(", ", unknown.subList(0, Math.min(6, unknown.size())));
                note("이름을 모르는 정품 UUID 의 기록이 " + unknown.size() + "개 있습니다 (" + ids + "). 그 사람의 닉네임으로 /rtshop uuid add <이름> <UUID> 를 치고 서버를 다시 켜면 옮겨집니다.",
                        unknown.size() + " player record(s) with an online UUID have no known name (" + ids + "). Use /rtshop uuid add <name> <UUID> and restart to move them.");
            }
        }
        String stamp = new SimpleDateFormat("yyyyMMdd-HHmmss").format(new Date());
        Path backup = world.resolve(BACKUP).resolve(stamp);
        // 화이트리스트 · OP · 차단 목록은 기록이 없는 사람(아직 한 번도 안 들어온 사람)까지 지금의 모드에 맞는 UUID 로 — 안 그러면 그 사람은 들어오지 못한다
        Report lists = new Report();
        Map<UUID, UUID> all = new LinkedHashMap<>();
        for (Pair p : s.pairs.values()) {
            UUID want = onlineMode ? p.online : p.offline, other = onlineMode ? p.offline : p.online;
            if (!want.equals(other)) all.put(other, want);
        }
        for (String f : LISTS) {
            Path p = serverRoot.resolve(f);
            if (Files.isRegularFile(p)) textFile(p, serverRoot, backup.resolve("_server"), all, lists);
        }
        if (lists.textFiles > 0) RtShop.LOGGER.info("[rtshop] UUID 옮기기: 화이트리스트 · OP 목록 {}개를 {} UUID 로 맞췄습니다.", lists.textFiles, onlineMode ? "정품" : "오프라인");
        if (map.isEmpty()) {
            if (found > 0 || lists.textFiles > 0) save(cfg, s);
            return lists;
        }
        RtShop.LOGGER.info("[rtshop] UUID 옮기기: online-mode={} → {}명의 기록을 {} UUID 로 옮깁니다. 백업: {}", onlineMode, map.size(), onlineMode ? "정품" : "오프라인", backup);
        save(cfg, s);   // 짝부터 적어 둔다 (도중에 멈춰도 정품 UUID 를 잃지 않게)
        Report r = migrate(world, serverRoot, cfg.getParent(), map, backup, s.scanChunks);
        List<String> names = new ArrayList<>();
        for (Pair p : s.pairs.values()) {
            UUID want = onlineMode ? p.online : p.offline, other = onlineMode ? p.offline : p.online;
            if (!map.containsKey(other)) continue;
            p.last = onlineMode ? "online" : "offline";
            names.add(p.name);
            try {
                if (server != null && server.getProfileCache() != null) server.getProfileCache().add(new GameProfile(want, p.name));   // 이름으로 찾을 때(op · whitelist add) 새 UUID 가 나오게
            } catch (Throwable ignored) {
            }
        }
        s.log.add(stamp + " online-mode=" + onlineMode + " " + names + " — " + r);
        while (s.log.size() > 30) s.log.remove(0);
        save(cfg, s);
        RtShop.LOGGER.info("[rtshop] UUID 옮기기 끝: {} — {}", names, r);
        for (String sk : r.skipped) RtShop.LOGGER.warn("[rtshop] UUID 옮기기: 건너뜀 {}", sk);
        note("플레이어 기록을 " + (onlineMode ? "정품" : "오프라인") + " UUID 로 옮겼습니다: " + String.join(", ", names) + " (" + r + "). 고치기 전의 파일: 월드 폴더의 " + BACKUP + "/" + stamp
                        + (r.skipped.isEmpty() ? "" : " — 건너뛴 파일 " + r.skipped.size() + "개는 서버 로그에 있습니다"),
                "Player records were moved to " + (onlineMode ? "online" : "offline") + " UUIDs: " + String.join(", ", names) + ". The files as they were: " + BACKUP + "/" + stamp + " in the world folder"
                        + (r.skipped.isEmpty() ? "" : " — " + r.skipped.size() + " skipped file(s) are listed in the server log"));
        return r;
    }

    // ------------------------------------------------------------------ 오프라인 모드로 도는 동안: 이름으로 더한 화이트리스트 · OP

    /**
     * 오프라인 모드에서도 `whitelist add 이름` · `op 이름` 은 그 이름이 정품 계정이면 Mojang 의 정품 UUID 를 적는다 — 그런데 접속은 오프라인 UUID 로 하므로 그 사람은 거절된다.
     * 목록 파일의 정품(4판) UUID 를 그 이름의 오프라인 UUID 로 바꾼다 (짝은 적어 둔다). 바꿨으면 true.
     */
    public static boolean offlineList(Path file, State s) {
        try {
            if (!Files.isRegularFile(file)) return false;
            JsonElement root = JsonParser.parseString(Files.readString(file, StandardCharsets.UTF_8));
            if (!root.isJsonArray()) return false;
            boolean changed = false;
            for (JsonElement e : root.getAsJsonArray()) {
                if (!e.isJsonObject()) continue;
                JsonObject o = e.getAsJsonObject();
                if (!o.has("uuid") || !o.has("name")) continue;
                UUID id;
                try {
                    id = UUID.fromString(o.get("uuid").getAsString());
                } catch (Exception bad) {
                    continue;
                }
                String name = o.get("name").getAsString();
                if (id.version() != 4 || name.isBlank()) continue;
                if (!s.pairs.containsKey(id)) {
                    Pair pr = new Pair();
                    pr.name = name;
                    pr.online = id;
                    pr.offline = offline(name);
                    s.pairs.put(id, pr);
                }
                o.addProperty("uuid", s.pairs.get(id).offline.toString());
                changed = true;
            }
            if (changed) Files.writeString(file, new GsonBuilder().setPrettyPrinting().create().toJson(root), StandardCharsets.UTF_8);
            return changed;
        } catch (Throwable t) {
            return false;
        }
    }

    private static int tick;
    private static long wlSeen = -1, opSeen = -1;

    @SubscribeEvent
    public static void onTick(net.minecraftforge.event.TickEvent.ServerTickEvent event) {
        try {
            onTick$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("UuidMigrate.onTick", rtshop$t);
        }
    }

    private static void onTick$safe(net.minecraftforge.event.TickEvent.ServerTickEvent event) {
        if (event.phase != net.minecraftforge.event.TickEvent.Phase.END || ++tick % 100 != 0) return;
        MinecraftServer server = event.getServer();
        if (!(server instanceof DedicatedServer) || server.usesAuthentication()) return;
        if (Boolean.getBoolean("rtshop.selftest") || Boolean.getBoolean("rtshop.clienttest")) return;
        try {
            Path root = Path.of("").toAbsolutePath().normalize(), wl = root.resolve("whitelist.json"), op = root.resolve("ops.json");
            long w = Files.exists(wl) ? Files.getLastModifiedTime(wl).toMillis() : 0, o = Files.exists(op) ? Files.getLastModifiedTime(op).toMillis() : 0;
            if (w == wlSeen && o == opSeen) return;
            State s = load(cfgPath());
            if (s.enabled) {
                int before = s.pairs.size();
                if (w != wlSeen && offlineList(wl, s)) {
                    server.getPlayerList().reloadWhiteList();
                    RtShop.LOGGER.info("[rtshop] UUID 옮기기: 화이트리스트에 정품 UUID 로 적힌 이름을 오프라인 UUID 로 맞췄습니다 (online-mode=false).");
                }
                if (o != opSeen && offlineList(op, s)) {
                    server.getPlayerList().getOps().load();
                    RtShop.LOGGER.info("[rtshop] UUID 옮기기: OP 목록에 정품 UUID 로 적힌 이름을 오프라인 UUID 로 맞췄습니다 (online-mode=false).");
                }
                if (s.pairs.size() != before) save(cfgPath(), s);
            }
            wlSeen = Files.exists(wl) ? Files.getLastModifiedTime(wl).toMillis() : 0;
            opSeen = Files.exists(op) ? Files.getLastModifiedTime(op).toMillis() : 0;
        } catch (Throwable t) {
            RtShop.LOGGER.debug("[rtshop] uuid lists", t);
        }
    }

    /** 짝을 모르는 정품(4판) UUID 의 playerdata. */
    static List<String> orphans(State s, Path world) {
        List<String> out = new ArrayList<>();
        try (Stream<Path> st = Files.list(world.resolve("playerdata"))) {
            st.forEach(p -> {
                String n = p.getFileName().toString();
                if (!n.endsWith(".dat")) return;
                try {
                    UUID id = UUID.fromString(n.substring(0, n.length() - 4));
                    if (id.version() == 4 && !s.pairs.containsKey(id)) out.add(id.toString());
                } catch (Exception ignored) {
                }
            });
        } catch (IOException ignored) {
        }
        return out;
    }

    private static void note(String ko, String en) {
        NOTES.add(new String[]{ko, en});
        RtShop.LOGGER.warn("[rtshop] UUID 옮기기: {}", ko);
    }

    public static List<String[]> notes() {
        return NOTES;
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        try {
            onLogin$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("UuidMigrate.onLogin", rtshop$t);
        }
    }

    private static void onLogin$safe(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || NOTES.isEmpty() || !com.rtshop.util.Perm.op(p)) return;
        for (String[] n : NOTES) p.sendSystemMessage(Component.literal("[RT Shop] " + n[StoryText.en(p) ? 1 : 0]).withStyle(ChatFormatting.YELLOW));
    }

    @SubscribeEvent
    public static void onCommands(RegisterCommandsEvent event) {
        try {
            onCommands$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("UuidMigrate.onCommands", rtshop$t);
        }
    }

    private static void onCommands$safe(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("rtshop").then(Commands.literal("uuid").requires(s -> s.hasPermission(2))
                .executes(ctx -> {
                    State s = load(cfgPath());
                    boolean online = ctx.getSource().getServer().usesAuthentication();
                    StringBuilder sb = new StringBuilder(StoryText.pick(ctx.getSource(), "UUID 옮기기 — 지금 online-mode=" + online + ", 아는 짝 " + s.pairs.size() + "명",
                            "UUID migration — online-mode=" + online + ", known players " + s.pairs.size()));
                    for (Pair p : s.pairs.values())
                        sb.append("\n  ").append(p.name).append(" : ").append(p.online).append(" ↔ ").append(p.offline).append(p.last.isEmpty() ? "" : " [" + p.last + "]");
                    if (!s.log.isEmpty()) sb.append("\n").append(s.log.get(s.log.size() - 1));
                    final String msg = sb.toString();
                    ctx.getSource().sendSuccess(() -> Component.literal(msg), false);
                    return 1;
                })
                .then(Commands.literal("add").then(Commands.argument("name", com.mojang.brigadier.arguments.StringArgumentType.word()).then(Commands.argument("online_uuid", UuidArgument.uuid()).executes(ctx -> {
                    String name = com.mojang.brigadier.arguments.StringArgumentType.getString(ctx, "name");
                    UUID id = UuidArgument.getUuid(ctx, "online_uuid");
                    State s = load(cfgPath());
                    Pair pr = new Pair();
                    pr.name = name;
                    pr.online = id;
                    pr.offline = offline(name);
                    s.pairs.put(id, pr);
                    save(cfgPath(), s);
                    ctx.getSource().sendSuccess(() -> Component.literal(StoryText.pick(ctx.getSource(),
                            name + " 의 짝을 적었습니다 (" + id + " ↔ " + pr.offline + "). 다음에 서버를 켤 때 옮깁니다.",
                            "Recorded " + name + " (" + id + " <-> " + pr.offline + "). The records move at the next server start.")).withStyle(ChatFormatting.GREEN), true);
                    return 1;
                }))))));
    }
}
