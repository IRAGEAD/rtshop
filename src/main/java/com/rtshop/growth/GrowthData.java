package com.rtshop.growth;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * 4.1.0 성장 저장 데이터 (world/data/rtshop_growth.dat): 플레이어마다 남은 스킬 포인트 · 경험치로 산 수 · 직업마다 레벨과 경험치 · 직업마다 찍은 칸.
 * 직업을 바꿔도 그 직업의 레벨 · 찍은 칸은 남는다 (돌아오면 이어서).
 */
public final class GrowthData extends SavedData {
    private static final String NAME = "rtshop_growth";

    public static final class Entry {
        public int points;
        /** 마크 경험치로 산 스킬 포인트 수 (다음 1점의 값이 이만큼 오름). */
        public int bought;
        /** 직업 → {레벨, 그 레벨에서 쌓인 경험치}. 없으면 Lv 1 · 0. */
        public final Map<String, int[]> levels = new LinkedHashMap<>();
        /** 직업 → 찍은 칸 ID. */
        public final Map<String, Set<String>> taken = new LinkedHashMap<>();

        public int level(String job) {
            int[] v = levels.get(job);
            return v == null ? 1 : Math.max(1, v[0]);
        }

        public int xp(String job) {
            int[] v = levels.get(job);
            return v == null ? 0 : Math.max(0, v[1]);
        }

        public int[] lv(String job) {
            return levels.computeIfAbsent(job, k -> new int[]{1, 0});
        }

        public Set<String> taken(String job) {
            return taken.computeIfAbsent(job, k -> new LinkedHashSet<>());
        }

        public boolean has(String job, String node) {
            Set<String> s = taken.get(job);
            return s != null && s.contains(node);
        }
    }

    private final Map<UUID, Entry> players = new LinkedHashMap<>();
    /** 사람이 놓은 광석 블록 자리 ("차원|x|y|z"): 다시 캐도 광부 경험치가 없다 (고대 잔해처럼 캐면 그대로 나오는 광석을 놓고 캐기 되풀이 막기). 오래된 것부터 지움. */
    private final LinkedHashSet<String> placed = new LinkedHashSet<>();
    public static final int PLACED_CAP = 20000;

    public static GrowthData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(GrowthData::load, GrowthData::new, NAME);
    }

    public Entry of(UUID id) {
        return players.computeIfAbsent(id, k -> new Entry());
    }

    /** 있으면 그 사람의 것, 없으면 null (만들지 않는다 — Jobs.stat 처럼 자주 부르는 곳). */
    public Entry peek(UUID id) {
        return players.get(id);
    }

    public void remove(UUID id) {
        if (players.remove(id) != null) setDirty();
    }

    public void markPlaced(String key) {
        placed.remove(key);
        placed.add(key);
        while (placed.size() > PLACED_CAP) {
            String first = placed.iterator().next();
            placed.remove(first);
        }
        setDirty();
    }

    /** 놓은 자리였으면 지우고 true. */
    public boolean takePlaced(String key) {
        if (!placed.remove(key)) return false;
        setDirty();
        return true;
    }

    public int placedCount() {
        return placed.size();
    }

    public static GrowthData load(CompoundTag tag) {
        GrowthData d = new GrowthData();
        CompoundTag ps = tag.getCompound("players");
        for (String k : ps.getAllKeys()) {
            UUID id;
            try {
                id = UUID.fromString(k);
            } catch (IllegalArgumentException e) {
                continue;
            }
            CompoundTag t = ps.getCompound(k);
            Entry e = new Entry();
            e.points = t.getInt("points");
            e.bought = t.getInt("bought");
            CompoundTag lv = t.getCompound("levels");
            for (String job : lv.getAllKeys()) {
                int[] v = lv.getIntArray(job);
                if (v.length >= 2) e.levels.put(job, new int[]{Math.max(1, v[0]), Math.max(0, v[1])});
            }
            CompoundTag tk = t.getCompound("taken");
            for (String job : tk.getAllKeys()) {
                Set<String> s = new LinkedHashSet<>();
                for (Tag n : tk.getList(job, Tag.TAG_STRING)) s.add(n.getAsString());
                e.taken.put(job, s);
            }
            d.players.put(id, e);
        }
        for (Tag n : tag.getList("placed", Tag.TAG_STRING)) d.placed.add(n.getAsString());
        return d;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        CompoundTag ps = new CompoundTag();
        for (Map.Entry<UUID, Entry> en : players.entrySet()) {
            Entry e = en.getValue();
            CompoundTag t = new CompoundTag();
            t.putInt("points", e.points);
            t.putInt("bought", e.bought);
            CompoundTag lv = new CompoundTag();
            for (Map.Entry<String, int[]> l : e.levels.entrySet()) lv.putIntArray(l.getKey(), l.getValue());
            t.put("levels", lv);
            CompoundTag tk = new CompoundTag();
            for (Map.Entry<String, Set<String>> s : e.taken.entrySet()) {
                ListTag list = new ListTag();
                for (String n : s.getValue()) list.add(StringTag.valueOf(n));
                tk.put(s.getKey(), list);
            }
            t.put("taken", tk);
            ps.put(en.getKey().toString(), t);
        }
        tag.put("players", ps);
        ListTag pl = new ListTag();
        for (String k : placed) pl.add(StringTag.valueOf(k));
        tag.put("placed", pl);
        return tag;
    }

    /** 점검용: 저장했다가 다시 읽은 것 (NBT 를 거쳐). */
    public GrowthData roundTripForTest() {
        return load(save(new CompoundTag()));
    }
}
