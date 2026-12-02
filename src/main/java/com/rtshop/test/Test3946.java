package com.rtshop.test;

import com.rtshop.rules.DataGuard;
import com.rtshop.util.Safe;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.fml.loading.FMLPaths;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.List;

import static com.rtshop.test.SelfTest.check;

/**
 * 3.94.6 자체 점검 (사용자 12-02 14:04 "모드팩의 그 어느 부분에서도 오류가 나오지 않도록 전체적인 검토"):
 * SG-1 안전망 — RT Shop 의 이벤트 처리기 · 패킷 처리에서 난 예외는 게임을 멈추지 않고 적힌다.
 * 그리고 이 점검 전체(1200여 개)가 도는 동안 안전망이 막은 오류가 하나도 없어야 한다 (안전망이 오류를 숨기지 않게).
 */
final class Test3946 {
    private Test3946() {
    }

    static void run(MinecraftServer server, ServerLevel level, FakePlayer a) {
        SelfTest.section("3.94.6 (12-02: the safety net — a handler that throws is written down and the game goes on; nothing threw during this whole test)");
        Test389.step("nothing threw so far", Test3946::clean);
        Test389.step("the safety net", Test3946::net);
        Test389.step("record files are guarded", Test3946::records);
        Test389.step("broken settings files are reported", Test3946::configs);
        Test389.step("story structures can be built", () -> structures(server, level));
    }

    private static void clean() {
        List<String> ls = Safe.lines();
        check("3.94.6 SG-1 no RT Shop event handler or packet task threw during the whole self-test (the safety net caught nothing)", Safe.total() == 0, ls);
    }

    private static void net() {
        int before = Safe.total();
        Safe.report("selftest.example", new IllegalStateException("made up by the self-test"));
        Safe.report("selftest.example", new IllegalStateException("made up by the self-test"));
        boolean[] ran = {false};
        Runnable r = Safe.task("selftest.task", () -> {
            ran[0] = true;
            throw new NullPointerException("made up by the self-test");
        });
        boolean threw = false;
        try {
            r.run();
        } catch (Throwable t) {
            threw = true;
        }
        Integer ex = Safe.counts().get("selftest.example"), tk = Safe.counts().get("selftest.task");
        String file = "";
        try {
            Path f = FMLPaths.GAMEDIR.get().resolve(Safe.FILE);
            if (Files.exists(f)) file = Files.readString(f, StandardCharsets.UTF_8);
        } catch (Throwable ignored) {
        }
        boolean written = file.contains("selftest.example") && file.contains("IllegalStateException") && file.contains("selftest.task");
        boolean listed = Safe.lines().stream().anyMatch(l -> l.startsWith("selftest.example ×2"));
        check("3.94.6 SG-1 the safety net: a reported error is counted per place (2 and 1), a wrapped task that throws does not throw outward, "
                        + "the first one is written to " + Safe.FILE + " with its stack, and /rtshop errors lists it",
                Safe.total() == before + 3 && ex != null && ex == 2 && tk != null && tk == 1 && ran[0] && !threw && written && listed,
                (Safe.total() - before) + " " + ex + " " + tk + " " + ran[0] + " " + threw + " " + written + " " + listed);
        boolean cmd = false;
        try {
            var d = net.minecraftforge.server.ServerLifecycleHooks.getCurrentServer().getCommands().getDispatcher();
            var root = d.getRoot().getChild("rtshop");
            cmd = root != null && root.getChild("errors") != null;
        } catch (Throwable ignored) {
        }
        check("3.94.6 SG-1 the /rtshop errors command exists", cmd);
        Safe.clearForTest();
        check("3.94.6 SG-1 the made-up errors are cleared again", Safe.total() == 0 && Safe.lines().isEmpty());
    }

    private static void write(Path f, String value) throws Exception {
        CompoundTag t = new CompoundTag();
        CompoundTag d = new CompoundTag();
        d.putString("v", value);
        t.put("data", d);
        NbtIo.writeCompressed(t, f.toFile());
    }

    private static String read(Path f) {
        try {
            return NbtIo.readCompressed(f.toFile()).getCompound("data").getString("v");
        } catch (Throwable t) {
            return "?";
        }
    }

    private static void records() throws Exception {
        Path dir = Files.createTempDirectory("rtshop-dataguard");
        Path data = dir.resolve("data"), b = data.resolve(DataGuard.BACKUP);
        Files.createDirectories(data);
        LocalDateTime day1 = LocalDateTime.of(2026, 12, 2, 10, 0), day2 = LocalDateTime.of(2026, 12, 3, 10, 0);
        Path eco = data.resolve("rtshop_economy.dat"), land = data.resolve("rtshop_land.dat"), other = data.resolve("raids.dat");
        write(eco, "first");
        write(other, "vanilla");
        // 1. 읽히는 파일은 백업으로 (다른 모드 · 바닐라의 파일은 건드리지 않는다)
        List<String[]> n1 = DataGuard.sweep(data, true, day1);
        boolean made = "first".equals(read(b.resolve("rtshop_economy.1.dat"))) && "first".equals(read(b.resolve("rtshop_economy.day-20261202.dat")))
                && !Files.exists(b.resolve("raids.1.dat"));
        // 2. 바뀌지 않았으면 다시 돌리지 않는다
        DataGuard.sweep(data, false, day1);
        boolean still = !Files.exists(b.resolve("rtshop_economy.2.dat"));
        // 3. 바뀌면 한 칸씩 밀린다 (세 개까지), 다음 날의 첫 사본은 따로
        write(eco, "second-longer");
        DataGuard.sweep(data, false, day1);
        write(eco, "third-even-longer");
        DataGuard.sweep(data, false, day2);
        write(eco, "fourth-and-the-longest-one");
        DataGuard.sweep(data, false, day2);
        boolean rolled = "fourth-and-the-longest-one".equals(read(b.resolve("rtshop_economy.1.dat"))) && "third-even-longer".equals(read(b.resolve("rtshop_economy.2.dat")))
                && "second-longer".equals(read(b.resolve("rtshop_economy.3.dat"))) && !Files.exists(b.resolve("rtshop_economy.4.dat"))
                && "third-even-longer".equals(read(b.resolve("rtshop_economy.day-20261203.dat"))) && "first".equals(read(b.resolve("rtshop_economy.day-20261202.dat")));
        check("3.94.6 DG-2 a readable rtshop_*.dat is copied to data/rtshop_backup (other files are left alone), an unchanged file is not copied again, "
                + "changes roll through three copies and each day's first copy is kept", n1.isEmpty() && made && still && rolled, n1.size() + " " + made + " " + still + " " + rolled);
        // 4. 켜져 있는 동안 잘린 파일은 건드리지 않는다 (백업에도 넣지 않는다)
        Files.write(eco, new byte[]{31, -117, 8, 0, 0});
        List<String[]> n2 = DataGuard.sweep(data, false, day2);
        boolean left = n2.isEmpty() && Files.size(eco) == 5 && "fourth-and-the-longest-one".equals(read(b.resolve("rtshop_economy.1.dat")));
        // 5. 서버가 켜질 때: 잘린 파일은 치우고 가장 새 백업을 되돌린다. 백업이 없는 깨진 파일은 치우기만 한다
        Files.write(land, new byte[0]);
        List<String[]> n3 = DataGuard.sweep(data, true, day2);
        boolean restored = "fourth-and-the-longest-one".equals(read(eco)) && !Files.exists(land) && n3.size() == 2;
        int broken = 0;
        try (var ds = Files.newDirectoryStream(b, "*.broken-*.dat")) {
            for (Path x : ds) broken++;
        }
        boolean told = n3.size() == 2 && n3.get(0)[0].contains("rtshop_economy.dat") && n3.get(0)[0].contains("되돌렸습니다") && n3.get(0)[1].contains("restored")
                && n3.get(1)[0].contains("rtshop_land.dat") && n3.get(1)[0].contains("백업이 없습니다");
        check("3.94.6 DG-2 a cut-off record file is left alone while the server runs; at the next start it is moved aside and the newest readable backup is put back "
                + "(the operator is told), and a damaged file without a backup is only moved aside", left && restored && broken == 2 && told,
                left + " " + restored + " " + broken + " " + told + " " + (n3.isEmpty() ? "" : n3.get(0)[0]));
        // 6. 가장 새 백업도 깨졌으면 그다음 것으로
        Files.write(b.resolve("rtshop_economy.1.dat"), new byte[]{1, 2, 3});
        Files.write(eco, new byte[]{9});
        DataGuard.sweep(data, true, day2);
        boolean second = "third-even-longer".equals(read(eco));
        // 7. 제자리 파일이 없는 이름의 백업은 옛것으로 치운다 (지운 기록이 되살아나지 않게)
        Files.delete(eco);
        DataGuard.sweep(data, true, day2.plusMinutes(1));
        boolean stale = !Files.exists(b.resolve("rtshop_economy.2.dat")) && !Files.exists(eco);
        int old = 0;
        try (var ds = Files.newDirectoryStream(b, "old-*")) {
            for (Path x : ds) old++;
        }
        check("3.94.6 DG-2 when the newest backup is damaged too the next one is used, and backups of a record that was removed on purpose (a wipe) are put away, never restored",
                second && stale && old == 1, second + " " + stale + " " + old);
    }

    private static void configs() throws Exception {
        Path cfg = Files.createTempDirectory("rtshop-cfgcheck");
        Files.createDirectories(cfg.resolve("quests"));
        Files.createDirectories(cfg.resolve("export"));
        Files.writeString(cfg.resolve("good.json"), "{\"a\": [1, 2]}", StandardCharsets.UTF_8);
        Files.writeString(cfg.resolve("bad.json"), "{\"a\": [1, 2}", StandardCharsets.UTF_8);
        Files.writeString(cfg.resolve("empty.json"), "", StandardCharsets.UTF_8);
        Files.writeString(cfg.resolve("quests").resolve("story.json"), "{\"quests\": [", StandardCharsets.UTF_8);
        Files.writeString(cfg.resolve("export").resolve("x.json"), "{", StandardCharsets.UTF_8);
        Files.writeString(cfg.resolve("notes.txt"), "{", StandardCharsets.UTF_8);
        List<String> bad = DataGuard.brokenConfigs(cfg);
        check("3.94.6 DG-2 settings files with broken JSON are found (bad, empty, in a sub-folder) — good ones, exports and other files are not",
                bad.equals(List.of("bad.json", "empty.json", "quests/story.json")), bad);
        List<String> real = DataGuard.brokenConfigs(FMLPaths.CONFIGDIR.get().resolve("rtshop"));
        check("3.94.6 DG-2 every settings file RT Shop wrote on this server is valid JSON", real.isEmpty(), real);
    }

    /**
     * RV-3: 모드팩 시험의 로그에 "No starting jigsaw fdbosses:malkuth_arena_part_1 found in start pool fdbosses:malkuth_arena" 가 한 번 찍혔다.
     * 이야기가 찾아가게 하는 건축물(단계별 생성 23곳)이 이 모드팩에서 실제로 지어지는지 — /place structure 와 같은 길로 조각을 짜 본다 (블록은 놓지 않는다).
     */
    private static void structures(MinecraftServer server, ServerLevel level) {
        var reg = server.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.STRUCTURE);
        var gen = level.getChunkSource().getGenerator();
        java.util.List<String> built = new java.util.ArrayList<>(), not = new java.util.ArrayList<>(), threw = new java.util.ArrayList<>();
        for (String id : new java.util.TreeSet<>(com.rtshop.story.StagedStructures.defaults().structures.keySet())) {
            net.minecraft.resources.ResourceLocation rl = net.minecraft.resources.ResourceLocation.tryParse(id);
            net.minecraft.world.level.levelgen.structure.Structure s = rl == null ? null : reg.get(rl);
            if (s == null) continue;   // 그 모드가 없다
            boolean ok = false;
            int pieces = 0;
            try {
                for (int i = 0; i < 4 && !ok; i++) {
                    net.minecraft.world.level.ChunkPos cp = new net.minecraft.world.level.ChunkPos(700 + i * 53, -900 - i * 31);
                    net.minecraft.world.level.levelgen.structure.StructureStart st = s.generate(server.registryAccess(), gen, gen.getBiomeSource(),
                            level.getChunkSource().randomState(), level.getStructureManager(), level.getSeed() + i, cp, 0, level, b -> true);
                    ok = st != null && st.isValid();
                    if (ok) pieces = st.getPieces().size();
                }
            } catch (Throwable t) {
                threw.add(id + ": " + t);
                continue;
            }
            if (ok) built.add(id + "(" + pieces + ")");
            else not.add(id);
        }
        SelfTest.info("story structures built in this world (pieces): " + built);
        SelfTest.info("story structures NOT built in this world (flat test terrain can be the reason): " + not);
        check("3.94.6 RV-3 assembling each staged story structure the way /place structure does throws nothing", threw.isEmpty(), threw);
        // 시작 풀 고치기: 풀에서 그 조각 하나만 남긴 새 풀과, 그 풀을 가리키는 건축물 설정
        com.google.gson.JsonObject st = com.google.gson.JsonParser.parseString("{\"type\":\"x:arena\",\"biomes\":\"#minecraft:is_deep_ocean\",\"start_pool\":\"x:arena\",\"step\":\"top_layer_modification\"}").getAsJsonObject();
        com.google.gson.JsonObject pool = com.google.gson.JsonParser.parseString("{\"fallback\":\"minecraft:empty\",\"elements\":["
                + "{\"weight\":150,\"element\":{\"projection\":\"rigid\",\"element_type\":\"minecraft:single_pool_element\",\"location\":\"x:arena/part_1\",\"processors\":\"minecraft:empty\"}},"
                + "{\"weight\":150,\"element\":{\"projection\":\"rigid\",\"element_type\":\"minecraft:single_pool_element\",\"location\":\"x:arena/part_2\",\"processors\":\"minecraft:empty\"}}]}").getAsJsonObject();
        com.google.gson.JsonObject[] fx = com.rtshop.story.StructureRarity.startFix(st, pool, "x:arena/part_1", "rtshop:start/x_arena");
        boolean fixed = fx != null && "rtshop:start/x_arena".equals(fx[0].get("start_pool").getAsString()) && "x:arena".equals(fx[0].get("type").getAsString())
                && fx[0].has("biomes") && "x:arena".equals(st.get("start_pool").getAsString())
                && fx[1].getAsJsonArray("elements").size() == 1 && "minecraft:empty".equals(fx[1].get("fallback").getAsString())
                && "x:arena/part_1".equals(fx[1].getAsJsonArray("elements").get(0).getAsJsonObject().getAsJsonObject("element").get("location").getAsString());
        boolean none = com.rtshop.story.StructureRarity.startFix(st, pool, "x:arena/part_9", "rtshop:start/x_arena") == null
                && com.rtshop.story.StructureRarity.startFix(fx == null ? st : fx[0], fx == null ? pool : fx[1], "x:arena/part_1", "rtshop:start/x_arena") == null
                && com.rtshop.story.StructureRarity.startFix(new com.google.gson.JsonObject(), pool, "x:arena/part_1", "rtshop:start/x_arena") == null;
        check("3.94.6 RV-3 a structure whose start pool holds every piece gets a start pool with only the piece that carries the start jigsaw "
                + "(the rest of the structure file is kept); a pool without that piece, a pool that is already one piece and a structure without a start pool are left alone", fixed && none, fixed + " " + none);
        net.minecraft.world.level.levelgen.structure.Structure mk = reg.get(new net.minecraft.resources.ResourceLocation("fdbosses", "malkuth_arena"));
        if (mk != null) {
            // 고치기 전에는 시작 조각을 16개 가운데서 뽑아 네 번에 세 번꼴로 지어지지 않았다 ("No starting jigsaw …") — 이제는 매번 지어져야 한다
            int valid = 0, tries = 12;
            for (int i = 0; i < tries; i++) {
                try {
                    net.minecraft.world.level.levelgen.structure.StructureStart ss = mk.generate(server.registryAccess(), gen, gen.getBiomeSource(),
                            level.getChunkSource().randomState(), level.getStructureManager(), level.getSeed() * 31 + i * 7919L,
                            new net.minecraft.world.level.ChunkPos(-1200 + i * 41, 1500 + i * 29), 0, level, b -> true);
                    if (ss != null && ss.isValid()) valid++;
                } catch (Throwable ignored) {
                }
            }
            check("3.94.6 RV-3 full pack: the sunken citadel (fdbosses:malkuth_arena) is assembled every time (12 of 12 places) — its start pool is now the one piece that has the start jigsaw",
                    valid == tries && com.rtshop.story.StructureRarity.LAST.containsKey("fdbosses:malkuth_arena (start)"), valid + "/" + tries + " " + com.rtshop.story.StructureRarity.LAST.get("fdbosses:malkuth_arena (start)"));
        }
    }
}
