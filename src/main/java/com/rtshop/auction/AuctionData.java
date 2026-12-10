package com.rtshop.auction;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** 4.5.0 경매의 월드 자료 (rtshop_auction): 올린 물건 · 낙찰함 · 접속하지 않은 동안 생긴 일 · 서버 경매를 연 주. */
public final class AuctionData extends SavedData {
    public long nextId = 1;
    public final Map<Long, Lot> lots = new LinkedHashMap<>();
    public final Map<UUID, List<Box>> boxes = new HashMap<>();
    /** 접속하지 않은 동안 생긴 일: 사람 → {낙찰, 팔림, 팔린 돈, 밀림, 유찰}. */
    public final Map<UUID, long[]> away = new HashMap<>();
    /** 서버 경매를 연 주 (시간대의 그 주 월요일 날짜 번호) · 이번 주에 미리 알린 횟수. */
    public long serverWeek = -1, announcedWeek = -1;
    public int announced;

    public static final class Lot {
        public long id;
        public UUID seller;
        public String sellerName = "";
        public ItemStack stack = ItemStack.EMPTY;
        public long start, buyout, price;
        public UUID bidder;
        public String bidderName = "";
        public int bids;
        public long listedAt, ends, extended, fee;

        CompoundTag save() {
            CompoundTag t = new CompoundTag();
            t.putLong("id", id);
            if (seller != null) t.putUUID("seller", seller);
            t.putString("sellerName", sellerName);
            t.put("stack", stack.save(new CompoundTag()));
            t.putLong("start", start);
            t.putLong("buyout", buyout);
            t.putLong("price", price);
            if (bidder != null) t.putUUID("bidder", bidder);
            t.putString("bidderName", bidderName);
            t.putInt("bids", bids);
            t.putLong("listedAt", listedAt);
            t.putLong("ends", ends);
            t.putLong("extended", extended);
            t.putLong("fee", fee);
            return t;
        }

        static Lot load(CompoundTag t) {
            Lot l = new Lot();
            l.id = t.getLong("id");
            l.seller = t.hasUUID("seller") ? t.getUUID("seller") : null;
            l.sellerName = t.getString("sellerName");
            l.stack = ItemStack.of(t.getCompound("stack"));
            l.start = t.getLong("start");
            l.buyout = t.getLong("buyout");
            l.price = t.getLong("price");
            l.bidder = t.hasUUID("bidder") ? t.getUUID("bidder") : null;
            l.bidderName = t.getString("bidderName");
            l.bids = t.getInt("bids");
            l.listedAt = t.getLong("listedAt");
            l.ends = t.getLong("ends");
            l.extended = t.getLong("extended");
            l.fee = t.getLong("fee");
            return l;
        }
    }

    /** 낙찰함의 한 칸: 물건 (stack) 이나 Gold (gold). kind = won 낙찰 · sold 팔린 돈 · expired 유찰 · cancel 거둠 · server 서버 경매 낙찰. ref = 무엇의 일인지 (보이기용). */
    public static final class Box {
        public String kind = "";
        public ItemStack stack = ItemStack.EMPTY, ref = ItemStack.EMPTY;
        public long gold, price, at;

        CompoundTag save() {
            CompoundTag t = new CompoundTag();
            t.putString("kind", kind);
            if (!stack.isEmpty()) t.put("stack", stack.save(new CompoundTag()));
            if (!ref.isEmpty()) t.put("ref", ref.save(new CompoundTag()));
            t.putLong("gold", gold);
            t.putLong("price", price);
            t.putLong("at", at);
            return t;
        }

        static Box load(CompoundTag t) {
            Box b = new Box();
            b.kind = t.getString("kind");
            if (t.contains("stack")) b.stack = ItemStack.of(t.getCompound("stack"));
            if (t.contains("ref")) b.ref = ItemStack.of(t.getCompound("ref"));
            b.gold = t.getLong("gold");
            b.price = t.getLong("price");
            b.at = t.getLong("at");
            return b;
        }
    }

    public static AuctionData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(AuctionData::load, AuctionData::new, "rtshop_auction");
    }

    public List<Box> box(UUID id) {
        return boxes.computeIfAbsent(id, k -> new ArrayList<>());
    }

    public long[] away(UUID id) {
        return away.computeIfAbsent(id, k -> new long[5]);
    }

    static AuctionData load(CompoundTag t) {
        AuctionData d = new AuctionData();
        d.nextId = Math.max(1, t.getLong("nextId"));
        ListTag lots = t.getList("lots", Tag.TAG_COMPOUND);
        for (int i = 0; i < lots.size(); i++) {
            Lot l = Lot.load(lots.getCompound(i));
            if (!l.stack.isEmpty()) d.lots.put(l.id, l);
        }
        ListTag boxes = t.getList("boxes", Tag.TAG_COMPOUND);
        for (int i = 0; i < boxes.size(); i++) {
            CompoundTag c = boxes.getCompound(i);
            if (!c.hasUUID("id")) continue;
            List<Box> l = new ArrayList<>();
            ListTag items = c.getList("items", Tag.TAG_COMPOUND);
            for (int j = 0; j < items.size(); j++) l.add(Box.load(items.getCompound(j)));
            if (!l.isEmpty()) d.boxes.put(c.getUUID("id"), l);
        }
        ListTag away = t.getList("away", Tag.TAG_COMPOUND);
        for (int i = 0; i < away.size(); i++) {
            CompoundTag c = away.getCompound(i);
            if (!c.hasUUID("id")) continue;
            long[] v = c.getLongArray("v");
            if (v.length == 5) d.away.put(c.getUUID("id"), v);
        }
        d.serverWeek = t.contains("serverWeek") ? t.getLong("serverWeek") : -1;
        d.announcedWeek = t.contains("announcedWeek") ? t.getLong("announcedWeek") : -1;
        d.announced = t.getInt("announced");
        return d;
    }

    @Override
    public CompoundTag save(CompoundTag t) {
        t.putLong("nextId", nextId);
        ListTag lots = new ListTag();
        for (Lot l : this.lots.values()) lots.add(l.save());
        t.put("lots", lots);
        ListTag boxes = new ListTag();
        for (Map.Entry<UUID, List<Box>> e : this.boxes.entrySet()) {
            if (e.getValue().isEmpty()) continue;
            CompoundTag c = new CompoundTag();
            c.putUUID("id", e.getKey());
            ListTag items = new ListTag();
            for (Box b : e.getValue()) items.add(b.save());
            c.put("items", items);
            boxes.add(c);
        }
        t.put("boxes", boxes);
        ListTag away = new ListTag();
        for (Map.Entry<UUID, long[]> e : this.away.entrySet()) {
            CompoundTag c = new CompoundTag();
            c.putUUID("id", e.getKey());
            c.putLongArray("v", e.getValue());
            away.add(c);
        }
        t.put("away", away);
        t.putLong("serverWeek", serverWeek);
        t.putLong("announcedWeek", announcedWeek);
        t.putInt("announced", announced);
        return t;
    }

    /** 점검용: 저장했다가 다시 읽은 것. */
    public static AuctionData roundTripForTest(AuctionData d) {
        return load(d.save(new CompoundTag()));
    }
}
