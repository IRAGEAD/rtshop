package com.rtshop.land;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** 월드 저장 데이터(world/data/rtshop_land.dat): 토지, 권한, 보관함 PIN. */
public final class LandData extends SavedData {
    private static final String NAME = "rtshop_land";

    // 권한 비트
    public static final int BREAK = 1;
    public static final int PLACE = 2;
    public static final int CONTAINER = 4;
    public static final int USE = 8;
    public static final int ENTITY = 16;
    public static final int ALL = 31;

    /**
     * 토지 한 구역(좌표는 양 끝 포함). 보통은 직육면체이고, 구획(plot)은 mask 로 가로·세로 모양을 칸 단위로 정한다.
     * mask 가 있으면 (x0..x1, z0..z1) 안에서 mask 에 표시된 기둥만 구역이다 (높이는 y0..y1 그대로).
     */
    public static final class Claim {
        public int landId;
        public String dim;
        public int x0, y0, z0, x1, y1, z1;
        public String type;
        /** 칸 모양 (null = 직육면체 전체). 비트 번호 = (z - z0) * 너비 + (x - x0). */
        public BitSet mask;

        public int width() {
            return x1 - x0 + 1;
        }

        /** (x, z) 기둥이 이 구역의 가로·세로 모양 안에 있는가 (높이는 보지 않음). */
        public boolean hasColumn(int x, int z) {
            if (x < x0 || x > x1 || z < z0 || z > z1) {
                return false;
            }
            return mask == null || mask.get((z - z0) * width() + (x - x0));
        }

        public boolean contains(int x, int y, int z) {
            return y >= y0 && y <= y1 && hasColumn(x, z);
        }

        public boolean intersects(int ax0, int ay0, int az0, int ax1, int ay1, int az1) {
            if (!(ax0 <= x1 && ax1 >= x0 && ay0 <= y1 && ay1 >= y0 && az0 <= z1 && az1 >= z0)) {
                return false;
            }
            if (mask == null) {
                return true;
            }
            int bx0 = Math.max(ax0, x0), bx1 = Math.min(ax1, x1), bz0 = Math.max(az0, z0), bz1 = Math.min(az1, z1);
            int w = width();
            for (int z = bz0; z <= bz1; z++) {
                int row = (z - z0) * w;
                int i = mask.nextSetBit(row + (bx0 - x0));
                if (i >= 0 && i <= row + (bx1 - x0)) {
                    return true;
                }
            }
            return false;
        }

        /** 가로·세로 칸 수 (바닥 넓이). */
        public int area() {
            return mask == null ? width() * (z1 - z0 + 1) : mask.cardinality();
        }

        /** 면이 맞닿아 있는가 (모서리·꼭짓점만 닿는 것은 제외). 칸 모양 구역은 합치지 않는다. */
        public boolean touches(Claim o) {
            if (!dim.equals(o.dim) || mask != null || o.mask != null) {
                return false;
            }
            boolean ox = x0 <= o.x1 && x1 >= o.x0;
            boolean oy = y0 <= o.y1 && y1 >= o.y0;
            boolean oz = z0 <= o.z1 && z1 >= o.z0;
            boolean ax = x1 + 1 == o.x0 || o.x1 + 1 == x0;
            boolean ay = y1 + 1 == o.y0 || o.y1 + 1 == y0;
            boolean az = z1 + 1 == o.z0 || o.z1 + 1 == z0;
            return (ax && oy && oz) || (ay && ox && oz) || (az && ox && oy);
        }
    }

    public static final class Member {
        public UUID id;
        public String name;
        public int perms;
    }

    /** 아직 주인이 없는(판매 중인) 구획 토지의 소유자 값. */
    public static final UUID NO_OWNER = new UUID(0L, 0L);

    /** 토지(맞닿은 구역들의 묶음). 권한 설정은 토지 단위. */
    public static final class Land {
        public int id;
        public UUID owner;
        /** OP 가 칸 단위로 정해 둔 구획(농경지 등)인가. 구획은 문서로 넓히거나 다른 토지와 합칠 수 없다. */
        public boolean plot;
        /** 구획 판매 가격 (G). */
        public long price;
        /** 지금 주인이 구매할 때 낸 금액 (반환 시 환불 기준). */
        public long paid;
        /** 구획 묶음 이름. 비어 있지 않으면 일반 판매가 아니라 그 묶음 규칙으로 나눠 준다 (예: "starter" = 초보 농부 무료 농지). */
        public String group = "";
        /** 성 안 토지 번호 (1부터, 0 = 성 안 토지 아님). */
        public int castleNo = 0;
        /** 성 안 토지의 건물 묶음 번호 (-1 = 빈 땅). 같은 묶음의 건물은 처음 팔릴 때 함께 철거된다. */
        public int castleGroup = -1;
        /** 성 안 토지의 지면 높이. */
        public int castleGround = 0;
        /** 성 안 토지를 이미 평지로 만들었는가. */
        public boolean cleared;
        /** 상점 토지인가 (3.79, W-4): 플레이어 상점 진열대는 이 토지 안에만 새로 놓는다. 한 사람이 가질 수 있는 수에 제한이 없고, 주마다 자릿세를 낸다. */
        public boolean shopLot;
        /** 상점 토지의 밀린 자릿세 (G). 0 보다 크면 그 토지의 진열대는 문을 닫는다. */
        public long rentOwed;
        /** 상점 토지의 자릿세를 마지막으로 셈한 주 (Weekly.id, 0 = 아직). */
        public long rentWeek;

        public boolean castle() {
            return castleNo > 0;
        }

        public boolean forSale() {
            return plot && NO_OWNER.equals(owner);
        }
        public String ownerName = "";
        public String name = "";
        public int defaultPerms = 0;
        public final Map<UUID, Member> members = new LinkedHashMap<>();
        public final List<Claim> claims = new ArrayList<>();
    }

    public static final class Pin {
        public String salt;
        public String hash;
    }

    private final Map<Integer, Land> lands = new LinkedHashMap<>();
    private final Map<String, Map<Long, List<Claim>>> index = new HashMap<>();
    private final Map<String, Pin> pins = new HashMap<>();
    private final Set<UUID> firstDeed = new HashSet<>();
    /** 초보 농지를 이미 받은 플레이어. */
    private final Set<UUID> starterGiven = new HashSet<>();
    private int nextId = 1;
    /** 성 안 토지를 설치한 판 (0 = 아직 안 함, -1 = 운영자가 걷어 냄 · 예전에 맞지 않았음, -2 = 성을 못 찾음 — 켤 때마다 다시 봄). */
    public int castleInstalled = 0;
    /** 기본 상점 토지(장터)를 설치한 판 (0 = 아직 안 함, -1 = 운영자가 걷어 냄). */
    public int shopLotsInstalled = 0;
    /**
     * 3.84 (사용자 11-29 "선택한 블록을 op가 없는 플레이어들도 상호작용할 수 있게 하기(파괴, 설치 금지, 기능만 이용 가능하게)"):
     * 운영자가 고른 블록 자리 — 차원 ID → BlockPos.asLong. 이 자리의 블록은 남의 토지 · 성 영역에서도 누구나 쓸 수 있다 (부수기 · 놓기는 그대로 막힘).
     */
    private final Map<String, Set<Long>> usable = new HashMap<>();

    public boolean usable(String dim, BlockPos pos) {
        Set<Long> s = usable.get(dim);
        return s != null && s.contains(pos.asLong());
    }

    /** 고른 자리를 켜거나 끈다. 켜졌으면 true. */
    public boolean toggleUsable(String dim, BlockPos pos) {
        Set<Long> s = usable.computeIfAbsent(dim, k -> new HashSet<>());
        boolean on = !s.remove(pos.asLong());
        if (on) s.add(pos.asLong());
        if (s.isEmpty()) usable.remove(dim);
        setDirty();
        return on;
    }

    public void setUsable(String dim, BlockPos pos, boolean on) {
        if (usable(dim, pos) != on) toggleUsable(dim, pos);
    }

    /** 고른 자리 모두 (차원 → 자리). */
    public Map<String, Set<Long>> usableAll() {
        return java.util.Collections.unmodifiableMap(usable);
    }

    public int clearUsable() {
        int n = 0;
        for (Set<Long> s : usable.values()) n += s.size();
        usable.clear();
        setDirty();
        return n;
    }

    public static LandData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(LandData::load, LandData::new, NAME);
    }

    // ------------------------------------------------------------------ 조회

    private static long chunkKey(int cx, int cz) {
        return ((long) cx & 0xFFFFFFFFL) | (((long) cz & 0xFFFFFFFFL) << 32);
    }

    public Claim claimAt(String dim, int x, int y, int z) {
        Map<Long, List<Claim>> m = index.get(dim);
        if (m == null) {
            return null;
        }
        List<Claim> list = m.get(chunkKey(x >> 4, z >> 4));
        if (list == null) {
            return null;
        }
        for (Claim c : list) {
            if (c.contains(x, y, z)) {
                return c;
            }
        }
        return null;
    }

    public Claim claimAt(String dim, BlockPos pos) {
        return claimAt(dim, pos.getX(), pos.getY(), pos.getZ());
    }

    public Land land(int id) {
        return lands.get(id);
    }

    public Land landAt(String dim, BlockPos pos) {
        Claim c = claimAt(dim, pos);
        return c == null ? null : lands.get(c.landId);
    }

    public Iterable<Land> lands() {
        return lands.values();
    }

    public List<Land> landsOf(UUID owner) {
        List<Land> out = new ArrayList<>();
        for (Land l : lands.values()) {
            if (l.owner.equals(owner)) {
                out.add(l);
            }
        }
        return out;
    }

    public int claimCount(UUID owner) {
        int n = 0;
        for (Land l : lands.values()) {
            if (l.owner.equals(owner)) {
                n += l.claims.size();
            }
        }
        return n;
    }

    /** 주어진 상자와 겹치거나(grow=0) 일정 거리 안에 있는 구역들. */
    public List<Claim> claimsNear(String dim, int x0, int y0, int z0, int x1, int y1, int z1, int grow) {
        List<Claim> out = new ArrayList<>();
        Map<Long, List<Claim>> m = index.get(dim);
        if (m == null) {
            return out;
        }
        int ax0 = x0 - grow, ay0 = y0 - grow, az0 = z0 - grow, ax1 = x1 + grow, ay1 = y1 + grow, az1 = z1 + grow;
        for (int cx = ax0 >> 4; cx <= ax1 >> 4; cx++) {
            for (int cz = az0 >> 4; cz <= az1 >> 4; cz++) {
                List<Claim> list = m.get(chunkKey(cx, cz));
                if (list == null) {
                    continue;
                }
                for (Claim c : list) {
                    if (c.intersects(ax0, ay0, az0, ax1, ay1, az1) && !out.contains(c)) {
                        out.add(c);
                    }
                }
            }
        }
        return out;
    }

    // ------------------------------------------------------------------ 변경

    private void indexClaim(Claim c) {
        Map<Long, List<Claim>> m = index.computeIfAbsent(c.dim, k -> new HashMap<>());
        for (int cx = c.x0 >> 4; cx <= c.x1 >> 4; cx++) {
            for (int cz = c.z0 >> 4; cz <= c.z1 >> 4; cz++) {
                m.computeIfAbsent(chunkKey(cx, cz), k -> new ArrayList<>()).add(c);
            }
        }
    }

    private void unindexClaim(Claim c) {
        Map<Long, List<Claim>> m = index.get(c.dim);
        if (m == null) {
            return;
        }
        for (int cx = c.x0 >> 4; cx <= c.x1 >> 4; cx++) {
            for (int cz = c.z0 >> 4; cz <= c.z1 >> 4; cz++) {
                List<Claim> list = m.get(chunkKey(cx, cz));
                if (list != null) {
                    list.remove(c);
                }
            }
        }
    }

    public Land createLand(UUID owner, String ownerName) {
        Land l = new Land();
        l.id = nextId++;
        l.owner = owner;
        l.ownerName = ownerName;
        l.name = "#" + l.id;
        lands.put(l.id, l);
        setDirty();
        return l;
    }

    /** 주인 없는 구획 토지를 만든다 (OP 가 등록, 플레이어가 구매). */
    public Land createPlot(String name, long price) {
        Land l = createLand(NO_OWNER, "");
        l.plot = true;
        l.price = Math.max(0, price);
        if (name != null && !name.isBlank()) {
            l.name = name.length() > 24 ? name.substring(0, 24) : name;
        }
        return l;
    }

    /** 구역 모양을 바꾼다 (색인을 다시 만든다). */
    public void replaceClaim(Claim old, Claim fresh) {
        Land land = lands.get(old.landId);
        unindexClaim(old);
        if (land != null) {
            int i = land.claims.indexOf(old);
            fresh.landId = land.id;
            if (i >= 0) {
                land.claims.set(i, fresh);
            } else {
                land.claims.add(fresh);
            }
        }
        indexClaim(fresh);
        setDirty();
    }

    public void addClaim(Land land, Claim c) {
        c.landId = land.id;
        land.claims.add(c);
        indexClaim(c);
        setDirty();
    }

    /** b 의 구역을 모두 a 로 옮기고 b 를 없앤다. */
    public void merge(Land a, Land b) {
        if (a == b) {
            return;
        }
        for (Claim c : b.claims) {
            c.landId = a.id;
            a.claims.add(c);
        }
        b.claims.clear();
        lands.remove(b.id);
        setDirty();
    }

    /**
     * 3.89 (사용자 11-29 16:04, N-25): 플레이어 데이터 초기화 — 구획(성 안 · 상점 · 초보 농지 · 일반)은 주인 없는 판매 상태로 되돌리고,
     * 플레이어가 문서로 만든 땅은 없앤다 (블록은 그대로). 보관함 PIN · 첫 문서 · 초보 농지를 받은 기록도 지운다. {되돌린 구획, 없앤 땅}.
     */
    public int[] wipePlayers() {
        int plots = 0, removed = 0;
        for (Land l : new ArrayList<>(lands.values())) {
            if (l.plot) {
                if (!NO_OWNER.equals(l.owner) || !l.members.isEmpty() || l.paid != 0 || l.rentOwed != 0) plots++;
                l.owner = NO_OWNER;
                l.ownerName = "";
                l.paid = 0;
                l.defaultPerms = 0;
                l.members.clear();
                l.rentOwed = 0;
                l.rentWeek = 0;
            } else if (!NO_OWNER.equals(l.owner)) {
                removeLand(l);
                removed++;
            }
        }
        pins.clear();
        firstDeed.clear();
        starterGiven.clear();
        setDirty();
        return new int[]{plots, removed};
    }

    public void removeLand(Land land) {
        clearPins(land);
        for (Claim c : land.claims) {
            unindexClaim(c);
        }
        lands.remove(land.id);
        setDirty();
    }

    /** 토지 안의 보관함 PIN 을 모두 지운다. */
    public void clearPins(Land land) {
        for (Claim c : land.claims) {
            pins.keySet().removeIf(k -> {
                String[] p = k.split("\\|");
                if (p.length != 2 || !p[0].equals(c.dim)) {
                    return false;
                }
                String[] xyz = p[1].split(",");
                try {
                    return c.contains(Integer.parseInt(xyz[0]), Integer.parseInt(xyz[1]), Integer.parseInt(xyz[2]));
                } catch (RuntimeException ex) {
                    return false;
                }
            });
        }
        setDirty();
    }

    /** 칸 모양 구역의 바닥 칸을 모두 돈다 (x, z). */
    public static void forEachColumn(Claim c, java.util.function.BiConsumer<Integer, Integer> f) {
        int w = c.width();
        if (c.mask == null) {
            for (int z = c.z0; z <= c.z1; z++) {
                for (int x = c.x0; x <= c.x1; x++) {
                    f.accept(x, z);
                }
            }
            return;
        }
        for (int i = c.mask.nextSetBit(0); i >= 0; i = c.mask.nextSetBit(i + 1)) {
            f.accept(c.x0 + i % w, c.z0 + i / w);
        }
    }

    public void touch() {
        setDirty();
    }

    // ------------------------------------------------------------------ PIN / 첫 토지

    public static String pinKey(String dim, BlockPos pos) {
        return dim + "|" + pos.getX() + "," + pos.getY() + "," + pos.getZ();
    }

    public Pin pin(String dim, BlockPos pos) {
        return pins.get(pinKey(dim, pos));
    }

    public void setPin(String dim, BlockPos pos, Pin pin) {
        if (pin == null) {
            pins.remove(pinKey(dim, pos));
        } else {
            pins.put(pinKey(dim, pos), pin);
        }
        setDirty();
    }

    public boolean firstDeedUsed(UUID id) {
        return firstDeed.contains(id);
    }

    public void markFirstDeed(UUID id) {
        if (firstDeed.add(id)) {
            setDirty();
        }
    }

    public boolean starterGiven(UUID id) {
        return starterGiven.contains(id);
    }

    public void setStarterGiven(UUID id, boolean given) {
        if (given ? starterGiven.add(id) : starterGiven.remove(id)) {
            setDirty();
        }
    }

    public void clearFirstDeed(UUID id) {
        if (firstDeed.remove(id)) {
            setDirty();
        }
    }

    // ------------------------------------------------------------------ 저장

    public static LandData load(CompoundTag tag) {
        LandData d = new LandData();
        d.nextId = Math.max(1, tag.getInt("nextId"));
        ListTag ll = tag.getList("lands", Tag.TAG_COMPOUND);
        for (int i = 0; i < ll.size(); i++) {
            CompoundTag lt = ll.getCompound(i);
            Land l = new Land();
            l.id = lt.getInt("id");
            l.owner = lt.getUUID("owner");
            l.ownerName = lt.getString("ownerName");
            l.name = lt.getString("name");
            l.defaultPerms = lt.getInt("defaultPerms");
            l.plot = lt.getBoolean("plot");
            l.price = lt.getLong("price");
            l.paid = lt.getLong("paid");
            l.group = lt.getString("group");
            l.castleNo = lt.getInt("castleNo");
            l.castleGroup = lt.contains("castleGroup") ? lt.getInt("castleGroup") : -1;
            l.castleGround = lt.getInt("castleGround");
            l.cleared = lt.getBoolean("cleared");
            l.shopLot = lt.getBoolean("shopLot");
            l.rentOwed = lt.getLong("rentOwed");
            l.rentWeek = lt.getLong("rentWeek");
            ListTag ml = lt.getList("members", Tag.TAG_COMPOUND);
            for (int j = 0; j < ml.size(); j++) {
                CompoundTag mt = ml.getCompound(j);
                Member m = new Member();
                m.id = mt.getUUID("id");
                m.name = mt.getString("name");
                m.perms = mt.getInt("perms");
                l.members.put(m.id, m);
            }
            ListTag cl = lt.getList("claims", Tag.TAG_COMPOUND);
            for (int j = 0; j < cl.size(); j++) {
                CompoundTag ct = cl.getCompound(j);
                Claim c = new Claim();
                c.landId = l.id;
                c.dim = ct.getString("dim");
                int[] b = ct.getIntArray("box");
                if (b.length != 6) {
                    continue;
                }
                c.x0 = b[0];
                c.y0 = b[1];
                c.z0 = b[2];
                c.x1 = b[3];
                c.y1 = b[4];
                c.z1 = b[5];
                c.type = ct.getString("type");
                if (ct.contains("mask", Tag.TAG_LONG_ARRAY)) {
                    c.mask = BitSet.valueOf(ct.getLongArray("mask"));
                    if (c.mask.isEmpty()) {
                        continue;
                    }
                }
                l.claims.add(c);
                d.indexClaim(c);
            }
            d.lands.put(l.id, l);
            d.nextId = Math.max(d.nextId, l.id + 1);
        }
        ListTag pl = tag.getList("pins", Tag.TAG_COMPOUND);
        for (int i = 0; i < pl.size(); i++) {
            CompoundTag pt = pl.getCompound(i);
            Pin p = new Pin();
            p.salt = pt.getString("salt");
            p.hash = pt.getString("hash");
            d.pins.put(pt.getString("key"), p);
        }
        ListTag fl = tag.getList("firstDeed", Tag.TAG_COMPOUND);
        for (int i = 0; i < fl.size(); i++) {
            d.firstDeed.add(fl.getCompound(i).getUUID("id"));
        }
        ListTag sl = tag.getList("starterGiven", Tag.TAG_COMPOUND);
        for (int i = 0; i < sl.size(); i++) {
            d.starterGiven.add(sl.getCompound(i).getUUID("id"));
        }
        d.castleInstalled = tag.getInt("castleInstalled");
        d.shopLotsInstalled = tag.getInt("shopLotsInstalled");
        CompoundTag ut = tag.getCompound("usable");
        for (String dim : ut.getAllKeys()) {
            Set<Long> set = new HashSet<>();
            for (long v : ut.getLongArray(dim)) set.add(v);
            if (!set.isEmpty()) d.usable.put(dim, set);
        }
        return d;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        tag.putInt("nextId", nextId);
        ListTag ll = new ListTag();
        for (Land l : lands.values()) {
            CompoundTag lt = new CompoundTag();
            lt.putInt("id", l.id);
            lt.putUUID("owner", l.owner);
            lt.putString("ownerName", l.ownerName);
            lt.putString("name", l.name);
            lt.putInt("defaultPerms", l.defaultPerms);
            if (l.plot) {
                lt.putBoolean("plot", true);
                lt.putLong("price", l.price);
                lt.putLong("paid", l.paid);
                lt.putString("group", l.group == null ? "" : l.group);
                if (l.castleNo > 0) {
                    lt.putInt("castleNo", l.castleNo);
                    lt.putInt("castleGroup", l.castleGroup);
                    lt.putInt("castleGround", l.castleGround);
                    lt.putBoolean("cleared", l.cleared);
                }
                if (l.shopLot) {
                    lt.putBoolean("shopLot", true);
                    lt.putLong("rentOwed", l.rentOwed);
                    lt.putLong("rentWeek", l.rentWeek);
                }
            }
            ListTag ml = new ListTag();
            for (Member m : l.members.values()) {
                CompoundTag mt = new CompoundTag();
                mt.putUUID("id", m.id);
                mt.putString("name", m.name);
                mt.putInt("perms", m.perms);
                ml.add(mt);
            }
            lt.put("members", ml);
            ListTag cl = new ListTag();
            for (Claim c : l.claims) {
                CompoundTag ct = new CompoundTag();
                ct.putString("dim", c.dim);
                ct.putIntArray("box", new int[]{c.x0, c.y0, c.z0, c.x1, c.y1, c.z1});
                ct.putString("type", c.type == null ? "normal" : c.type);
                if (c.mask != null) {
                    ct.putLongArray("mask", c.mask.toLongArray());
                }
                cl.add(ct);
            }
            lt.put("claims", cl);
            ll.add(lt);
        }
        tag.put("lands", ll);
        ListTag pl = new ListTag();
        for (Map.Entry<String, Pin> e : pins.entrySet()) {
            CompoundTag pt = new CompoundTag();
            pt.putString("key", e.getKey());
            pt.putString("salt", e.getValue().salt);
            pt.putString("hash", e.getValue().hash);
            pl.add(pt);
        }
        tag.put("pins", pl);
        ListTag fl = new ListTag();
        for (UUID id : firstDeed) {
            CompoundTag ft = new CompoundTag();
            ft.putUUID("id", id);
            fl.add(ft);
        }
        tag.put("firstDeed", fl);
        ListTag sl = new ListTag();
        for (UUID id : starterGiven) {
            CompoundTag st = new CompoundTag();
            st.putUUID("id", id);
            sl.add(st);
        }
        tag.put("starterGiven", sl);
        tag.putInt("castleInstalled", castleInstalled);
        tag.putInt("shopLotsInstalled", shopLotsInstalled);
        CompoundTag ut = new CompoundTag();
        for (Map.Entry<String, Set<Long>> e : usable.entrySet()) {
            long[] arr = e.getValue().stream().mapToLong(Long::longValue).toArray();
            ut.putLongArray(e.getKey(), arr);
        }
        tag.put("usable", ut);
        return tag;
    }
}
