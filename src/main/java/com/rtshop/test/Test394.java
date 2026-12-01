package com.rtshop.test;

import com.rtshop.rules.UuidMigrate;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.LongArrayTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.storage.RegionFile;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.UUID;
import java.util.stream.Stream;

import static com.rtshop.test.SelfTest.check;

/**
 * 3.94.0 자체 점검 (사용자 12-01 19:12 UM-1): online-mode 를 바꾸면 플레이어 기록이 새 UUID 로 따라오는가 — 임시 폴더에 작은 월드를 만들어
 * 정품 → 오프라인 → 다시 정품으로 옮겨 본다 (파일 이름 · NBT 안의 UUID 다섯 꼴 · 화이트리스트/OP · 청크 안의 주인 · 백업 · 되풀이해도 그대로).
 */
final class Test394 {
    private Test394() {
    }

    static void run() {
        SelfTest.section("3.94.0 (12-01: UM-1 player records follow the UUID when online-mode changes)");
        Test389.step("player records follow the UUID when online-mode changes", Test394::migrate);
    }

    private static CompoundTag chunk(Path mca, int x, int z) throws Exception {
        try (RegionFile rf = new RegionFile(mca, mca.getParent(), false); DataInputStream in = rf.getChunkDataInputStream(new ChunkPos(x, z))) {
            return in == null ? null : NbtIo.read(in);
        }
    }

    private static void migrate() throws Exception {
        String name = "IM_HUMAN_";
        UUID on = UUID.fromString("0b6f2f5a-3c1d-4e8b-9a47-2d1f6c7e8a90"), off = UuidMigrate.offline(name), other = UUID.fromString("5d0c1c1e-77aa-4c55-b2f0-0a1b2c3d4e5f");
        UUID on2 = UUID.fromString("9e8d7c6b-5a49-4382-8171-605f4e3d2c1b"), off2 = UuidMigrate.offline("Stray");
        boolean known = off.toString().equals("1a9cd21c-ded3-3ead-88e4-610cd8778582") && off.version() == 3 && on.version() == 4;
        Path tmp = Files.createTempDirectory("rtshop_uuid");
        try {
            Path world = tmp.resolve("world"), root = tmp.resolve("server"), cfg = tmp.resolve("config").resolve("rtshop").resolve("uuid_migrate.json");
            for (String d : new String[]{"playerdata", "advancements", "stats", "data", "entities"}) Files.createDirectories(world.resolve(d));
            Files.createDirectories(root);
            Files.createDirectories(cfg.getParent());
            CompoundTag pl = new CompoundTag();
            pl.putUUID("UUID", on);
            pl.putInt("XpLevel", 7);
            NbtIo.writeCompressed(pl, world.resolve("playerdata").resolve(on + ".dat").toFile());
            Files.writeString(world.resolve("advancements").resolve(on + ".json"), "{\"x\":1}", StandardCharsets.UTF_8);
            Files.writeString(world.resolve("stats").resolve(on + ".json"), "{\"y\":2}", StandardCharsets.UTF_8);
            CompoundTag data = new CompoundTag(), e = new CompoundTag(), byKey = new CompoundTag(), d = new CompoundTag();
            e.putUUID("id", on);
            e.putLong("gold", 1234);
            ListTag players = new ListTag();
            players.add(e);
            data.put("players", players);
            byKey.putInt(on.toString(), 5);
            byKey.putInt(other.toString(), 6);
            data.put("byKey", byKey);
            data.putString("owner", on.toString());
            data.putLong("OwnerMost", on.getMostSignificantBits());
            data.putLong("OwnerLeast", on.getLeastSignificantBits());
            data.put("pair", new LongArrayTag(new long[]{on.getMostSignificantBits(), on.getLeastSignificantBits()}));
            data.putUUID("other", other);
            d.put("data", data);
            Path dat = world.resolve("data").resolve("rtshop_test.dat");
            NbtIo.writeCompressed(d, dat.toFile());
            UUID on3 = UUID.fromString("3c2b1a09-8f7e-4d6c-a5b4-c3d2e1f00112");   // 화이트리스트에는 있지만 아직 한 번도 안 들어온 사람
            Files.writeString(root.resolve("whitelist.json"), "[{\"uuid\":\"" + on + "\",\"name\":\"" + name + "\"},{\"uuid\":\"" + on3 + "\",\"name\":\"NoData\"}]", StandardCharsets.UTF_8);
            Files.writeString(root.resolve("ops.json"), "[{\"uuid\":\"" + on + "\",\"name\":\"" + name + "\",\"level\":4,\"bypassesPlayerLimit\":false}]", StandardCharsets.UTF_8);
            Path mca = world.resolve("entities").resolve("r.0.0.mca");
            try (RegionFile rf = new RegionFile(mca, mca.getParent(), false)) {
                CompoundTag ch = new CompoundTag(), pet = new CompoundTag(), ch2 = new CompoundTag();
                pet.putUUID("Owner", on);
                ListTag ents = new ListTag();
                ents.add(pet);
                ch.put("Entities", ents);
                try (DataOutputStream out = rf.getChunkDataOutputStream(new ChunkPos(3, 5))) {
                    NbtIo.write(ch, out);
                }
                ch2.putUUID("Owner", other);
                try (DataOutputStream out = rf.getChunkDataOutputStream(new ChunkPos(1, 1))) {
                    NbtIo.write(ch2, out);
                }
            }
            // 1. 오프라인 모드로 켠다: 정품 → 오프라인
            UuidMigrate.Report r1 = UuidMigrate.run(null, false, world, root, cfg);
            Path pOn = world.resolve("playerdata").resolve(on + ".dat"), pOff = world.resolve("playerdata").resolve(off + ".dat");
            boolean files = Files.exists(pOff) && !Files.exists(pOn) && Files.exists(world.resolve("advancements").resolve(off + ".json")) && Files.exists(world.resolve("stats").resolve(off + ".json"));
            CompoundTag pl1 = Files.exists(pOff) ? NbtIo.readCompressed(pOff.toFile()) : new CompoundTag();
            boolean player = pl1.hasUUID("UUID") && pl1.getUUID("UUID").equals(off) && pl1.getInt("XpLevel") == 7;
            CompoundTag d1 = NbtIo.readCompressed(dat.toFile()).getCompound("data");
            CompoundTag k1 = d1.getCompound("byKey");
            long[] la = d1.getLongArray("pair");
            boolean nbt = d1.getList("players", 10).getCompound(0).getUUID("id").equals(off) && d1.getList("players", 10).getCompound(0).getLong("gold") == 1234
                    && k1.getInt(off.toString()) == 5 && !k1.contains(on.toString()) && k1.getInt(other.toString()) == 6
                    && d1.getString("owner").equals(off.toString()) && d1.getLong("OwnerMost") == off.getMostSignificantBits() && d1.getLong("OwnerLeast") == off.getLeastSignificantBits()
                    && la.length == 2 && la[0] == off.getMostSignificantBits() && la[1] == off.getLeastSignificantBits() && d1.getUUID("other").equals(other);
            String wl = Files.readString(root.resolve("whitelist.json")), ops = Files.readString(root.resolve("ops.json"));
            boolean lists = wl.contains(off.toString()) && !wl.contains(on.toString()) && ops.contains(off.toString()) && ops.contains("\"level\":4")
                    && wl.contains(UuidMigrate.offline("NoData").toString()) && !wl.contains(on3.toString());
            // 오프라인 모드에서 이름으로 더한 사람(정품 UUID 가 적힘)도 오프라인 UUID 로 맞춘다
            UUID on4 = UUID.fromString("77665544-3322-4110-9fee-ddccbbaa0099");
            Path late = root.resolve("late.json");
            Files.writeString(late, "[{\"uuid\":\"" + on4 + "\",\"name\":\"Late\"},{\"uuid\":\"" + off + "\",\"name\":\"" + name + "\"}]", StandardCharsets.UTF_8);
            UuidMigrate.State ls = new UuidMigrate.State();
            boolean lateFix = UuidMigrate.offlineList(late, ls) && Files.readString(late).contains(UuidMigrate.offline("Late").toString()) && !Files.readString(late).contains(on4.toString())
                    && Files.readString(late).contains(off.toString()) && ls.pairs.containsKey(on4) && !UuidMigrate.offlineList(late, ls);
            lists = lists && lateFix;
            CompoundTag c35 = chunk(mca, 3, 5), c11 = chunk(mca, 1, 1);
            boolean chunks = c35 != null && c35.getList("Entities", 10).getCompound(0).getUUID("Owner").equals(off) && c11 != null && c11.getUUID("Owner").equals(other) && r1.chunks == 1;
            boolean backup;
            try (Stream<Path> st = Files.walk(world.resolve(UuidMigrate.BACKUP))) {
                backup = st.anyMatch(p -> p.getFileName().toString().equals(on + ".dat") && p.getParent().getFileName().toString().equals("playerdata"));
            }
            UuidMigrate.State s1 = UuidMigrate.load(cfg);
            boolean pairs = s1.pairs.containsKey(on) && s1.pairs.get(on).offline.equals(off) && s1.pairs.get(on).last.equals("offline");
            check("3.94 UM-1 with online-mode off, a player's records move from the online UUID to the offline one: player file, advancements, stats, every UUID form inside data files, whitelist and ops, owners inside chunks — with the files as they were kept in a backup",
                    known && files && player && nbt && lists && chunks && backup && pairs,
                    "known " + known + " files " + files + " player " + player + " nbt " + nbt + " lists " + lists + " chunks " + chunks + " backup " + backup + " pairs " + pairs + " | " + r1 + " skipped " + r1.skipped);
            // 2. 한 번 더 켜도 그대로
            UuidMigrate.Report r2 = UuidMigrate.run(null, false, world, root, cfg);
            boolean again = r2.renamed == 0 && r2.replaced == 0 && Files.exists(pOff);
            // 3. 오프라인에서 더 진행한 뒤 online-mode 를 다시 켠다: 오프라인 → 정품 (진행은 그대로)
            pl1.putInt("XpLevel", 9);
            NbtIo.writeCompressed(pl1, pOff.toFile());
            UuidMigrate.Report r3 = UuidMigrate.run(null, true, world, root, cfg);
            CompoundTag pl3 = Files.exists(pOn) ? NbtIo.readCompressed(pOn.toFile()) : new CompoundTag();
            CompoundTag d3 = NbtIo.readCompressed(dat.toFile()).getCompound("data");
            CompoundTag c3 = chunk(mca, 3, 5);
            boolean back = Files.exists(pOn) && !Files.exists(pOff) && pl3.getInt("XpLevel") == 9 && pl3.getUUID("UUID").equals(on)
                    && d3.getList("players", 10).getCompound(0).getUUID("id").equals(on) && d3.getCompound("byKey").getInt(on.toString()) == 5
                    && Files.readString(root.resolve("whitelist.json")).contains(on.toString()) && c3 != null && c3.getList("Entities", 10).getCompound(0).getUUID("Owner").equals(on)
                    && UuidMigrate.load(cfg).pairs.get(on).last.equals("online");
            // 4. 한 번도 옮긴 적 없는 사람: 정품 모드에서는 오프라인 쪽에 잠깐 생긴 기록으로 진짜 기록을 덮지 않는다
            Files.writeString(root.resolve("whitelist.json"), "[{\"uuid\":\"" + on + "\",\"name\":\"" + name + "\"},{\"uuid\":\"" + on2 + "\",\"name\":\"Stray\"}]", StandardCharsets.UTF_8);
            CompoundTag real = new CompoundTag(), stray = new CompoundTag();
            real.putInt("XpLevel", 30);
            stray.putInt("XpLevel", 0);
            NbtIo.writeCompressed(real, world.resolve("playerdata").resolve(on2 + ".dat").toFile());
            NbtIo.writeCompressed(stray, world.resolve("playerdata").resolve(off2 + ".dat").toFile());
            UuidMigrate.Report r4 = UuidMigrate.run(null, true, world, root, cfg);
            boolean safe = r4.renamed == 0 && NbtIo.readCompressed(world.resolve("playerdata").resolve(on2 + ".dat").toFile()).getInt("XpLevel") == 30;
            // 그 사람도 오프라인 모드로 가면 정품 쪽이 이긴다 (잠깐 생긴 것은 백업으로)
            UuidMigrate.run(null, false, world, root, cfg);
            boolean wins = NbtIo.readCompressed(world.resolve("playerdata").resolve(off2 + ".dat").toFile()).getInt("XpLevel") == 30 && !Files.exists(world.resolve("playerdata").resolve(on2 + ".dat"));
            check("3.94 UM-1 starting again changes nothing; turning online-mode back on carries the records (with the progress made meanwhile) back to the online UUID; a stray offline profile never overwrites real records",
                    again && back && safe && wins, "again " + again + " back " + back + " safe " + safe + " wins " + wins + " | " + r3 + " skipped " + r3.skipped);
        } finally {
            UuidMigrate.notes().clear();
            try (Stream<Path> st = Files.walk(tmp)) {
                st.sorted(Comparator.reverseOrder()).forEach(p -> p.toFile().delete());
            } catch (Exception ignored) {
            }
        }
    }
}
