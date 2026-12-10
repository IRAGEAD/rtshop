package com.rtshop.auction;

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
import java.util.ArrayList;
import java.util.List;

/**
 * config/rtshop/auction.json : 경매 (4.5.0, 6단계 — 사용자 12-10 13:21 「추천대로」: 화면 「가 · 목록형」, 수치 「나 · 보통」, 서버 경매는 「다 · 경매대형」 화면).
 * 등록 수수료 시작가의 1% (적어도 50 G, 유찰돼도 돌려주지 않음) · 팔린 값의 5% · 한 사람이 한꺼번에 5개 · 기간 1 · 6 · 24시간 · 즉시 구매가는 시작가의 1.2배 이상,
 * 입찰은 현재가의 5% 이상 (적어도 10 G), 마감 2분 안의 입찰은 2분 늘림 (많아야 10분). 서버 경매: 주 1회 토요일 밤 9시 (Asia/Seoul) 5개, 한 물건 30초.
 */
public final class AuctionConfig {
    public boolean enabled = true;
    /** 등록 수수료: 시작가의 몫 · 적어도. */
    public double listingFeePct = 1, minListingFee = 50;
    /** 팔린 값의 수수료 (판 사람이 냄). */
    public double saleFeePct = 5;
    /** 한 사람이 한꺼번에 올릴 수 있는 수. */
    public int maxListings = 5;
    /** 올릴 때 고르는 기간 (시간). */
    public int[] durations = {1, 6, 24};
    /** 즉시 구매가는 시작가의 이 배 이상. */
    public double buyoutMinMul = 1.2;
    /** 다음 입찰은 현재가의 이 % 이상 올려야 (적어도 minRaise G). */
    public double raisePct = 5;
    public long minRaise = 10;
    /** 마감 이 시간 (초) 안에 입찰이 오면 그만큼 늘림, 모두 합쳐 많아야 maxExtendSeconds. */
    public int snipeSeconds = 120, maxExtendSeconds = 600;
    /** 시작가의 한계. */
    public long minStart = 10, maxStart = 1_000_000_000L;
    /** 새로 올린 물건을 모두에게 알리는 시작가 (이 이상). 0 = 모두. */
    public long announceFrom = 0;
    /**
     * 4.5.2 (사용자 12-10 20:51 「가 · 가려 보이기」): 보스 재료 (습격 상자와 같은 장별 표의 모드 물건) 는 그 보스를 싸워 봤거나 잡은 적이 없는 사람에게
     * 「??? 알 수 없는 보스의 재료」 로 보인다 (경매장 · 서버 경매 · 알림 모두). false = 모두에게 진짜로.
     */
    public boolean hideUnknownBossItems = true;
    // ---- 서버 경매 (주 1회)
    public boolean serverAuction = true;
    /** 요일 (1 월 ~ 7 일, 6 = 토요일) · 시 · 분, 시간대. */
    public int serverDay = 6, serverHour = 21, serverMinute = 0;
    public String zone = "Asia/Seoul";
    /** 한 번에 내놓는 수 · 한 물건의 시간 (초) · 마지막 이 초 안에 입찰이 오면 이만큼으로 되돌림. */
    public int serverLots = 5, serverLotSeconds = 30, serverResetSeconds = 10;
    /** 서버 경매에 나올 수 있는 것 (이 게임에 있는 것 가운데 serverLots 개를 무작위로). start = 시작가 (상점 값의 절반쯤). */
    public final List<Pool> pool = new ArrayList<>();

    public static final class Pool {
        public String item = "";
        public int count = 1;
        public long start = 1000;

        Pool(String item, int count, long start) {
            this.item = item;
            this.count = count;
            this.start = start;
        }
    }

    public static List<Pool> defaultPool() {
        List<Pool> l = new ArrayList<>();
        l.add(new Pool("minecraft:nether_star", 1, 10000));                 // 별의 조각 (네더의 별)
        l.add(new Pool("cataclysm:ignitium_ingot", 2, 15000));              // 이그니튬 주괴 ×2
        l.add(new Pool("rtshop:gacha_ticket_high", 1, 10000));               // 고급 뽑기권 (상점 20,000)
        l.add(new Pool("rtshop:gacha_ticket_pet_high", 1, 7500));            // 상점 15,000
        l.add(new Pool("rtshop:gacha_ticket_accessory_high", 1, 7500));      // 상점 15,000
        l.add(new Pool("rtshop:enhance_guard_full", 1, 12500));              // 강화 보호권 (상점 25,000)
        l.add(new Pool("rtshop:enhance_guard_damage", 1, 7500));             // 상점 15,000
        l.add(new Pool("minecraft:netherite_ingot", 2, 13200));              // 상점 13,200 × 2 의 절반
        l.add(new Pool("block_factorys_bosses:dragon_bone", 1, 8000));       // 2장 보스 재료
        l.add(new Pool("fdbosses:lightning_core", 1, 9000));                 // 3장 보스 재료
        l.add(new Pool("cataclysm:witherite_block", 1, 11000));              // 4장 보스 재료
        l.add(new Pool("cataclysm:essence_of_the_storm", 1, 14000));         // 종장 보스 재료
        return l;
    }

    private static AuctionConfig cur;

    public static Path path() {
        return FMLPaths.CONFIGDIR.get().resolve("rtshop").resolve("auction.json");
    }

    public static synchronized AuctionConfig get() {
        if (cur == null) cur = load();
        return cur;
    }

    public static synchronized void reload() {
        cur = load();
    }

    public static synchronized void setForTest(AuctionConfig c) {
        cur = c;
    }

    public static AuctionConfig fresh() {
        AuctionConfig c = new AuctionConfig();
        c.pool.addAll(defaultPool());
        return c;
    }

    /** 등록 수수료. */
    public long listingFee(long start) {
        return Math.max((long) Math.ceil(minListingFee), (long) Math.ceil(start * listingFeePct / 100.0));
    }

    /** 팔린 값에서 판 사람이 받는 몫 (수수료를 뺀 것). */
    public long payout(long price) {
        return price - (long) Math.ceil(price * saleFeePct / 100.0);
    }

    /** 다음 입찰의 최소 금액 (입찰이 없으면 시작가). */
    public long nextBid(long start, long price, int bids) {
        if (bids <= 0 || price <= 0) return start;
        return price + Math.max(minRaise, (long) Math.ceil(price * raisePct / 100.0));
    }

    private static AuctionConfig load() {
        AuctionConfig c = fresh();
        Path p = path();
        try {
            if (Files.exists(p)) c.read(JsonParser.parseString(Files.readString(p, StandardCharsets.UTF_8)).getAsJsonObject());
            Files.createDirectories(p.getParent());
            Files.writeString(p, new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create().toJson(c.write()), StandardCharsets.UTF_8);
        } catch (Exception e) {
            RtShop.LOGGER.warn("[rtshop] auction.json 을 읽지 못해 기본값을 씁니다: {}", e.toString());
        }
        return c;
    }

    private static double num(JsonObject o, String k, double d) {
        try {
            return o.has(k) ? o.get(k).getAsDouble() : d;
        } catch (Exception e) {
            return d;
        }
    }

    void read(JsonObject o) {
        if (o.has("enabled")) enabled = o.get("enabled").getAsBoolean();
        listingFeePct = Math.max(0, num(o, "listingFeePct", listingFeePct));
        minListingFee = Math.max(0, num(o, "minListingFee", minListingFee));
        saleFeePct = Math.max(0, Math.min(100, num(o, "saleFeePct", saleFeePct)));
        maxListings = (int) Math.max(1, num(o, "maxListings", maxListings));
        if (o.has("durations") && o.get("durations").isJsonArray() && o.getAsJsonArray("durations").size() > 0) {
            JsonArray a = o.getAsJsonArray("durations");
            int[] d = new int[a.size()];
            for (int i = 0; i < a.size(); i++) d[i] = Math.max(1, Math.min(24 * 7, a.get(i).getAsInt()));
            durations = d;
        }
        buyoutMinMul = Math.max(1, num(o, "buyoutMinMul", buyoutMinMul));
        raisePct = Math.max(0, num(o, "raisePct", raisePct));
        minRaise = (long) Math.max(1, num(o, "minRaise", minRaise));
        snipeSeconds = (int) Math.max(0, num(o, "snipeSeconds", snipeSeconds));
        maxExtendSeconds = (int) Math.max(0, num(o, "maxExtendSeconds", maxExtendSeconds));
        minStart = (long) Math.max(1, num(o, "minStart", minStart));
        maxStart = (long) Math.max(minStart, num(o, "maxStart", maxStart));
        announceFrom = (long) Math.max(0, num(o, "announceFrom", announceFrom));
        if (o.has("hideUnknownBossItems")) hideUnknownBossItems = o.get("hideUnknownBossItems").getAsBoolean();
        if (o.has("serverAuction")) serverAuction = o.get("serverAuction").getAsBoolean();
        serverDay = (int) Math.max(1, Math.min(7, num(o, "serverDay", serverDay)));
        serverHour = (int) Math.max(0, Math.min(23, num(o, "serverHour", serverHour)));
        serverMinute = (int) Math.max(0, Math.min(59, num(o, "serverMinute", serverMinute)));
        if (o.has("zone")) zone = o.get("zone").getAsString();
        serverLots = (int) Math.max(1, Math.min(20, num(o, "serverLots", serverLots)));
        serverLotSeconds = (int) Math.max(10, num(o, "serverLotSeconds", serverLotSeconds));
        serverResetSeconds = (int) Math.max(3, Math.min(serverLotSeconds, num(o, "serverResetSeconds", serverResetSeconds)));
        if (o.has("pool") && o.get("pool").isJsonArray()) {
            pool.clear();
            for (JsonElement e : o.getAsJsonArray("pool")) {
                if (!e.isJsonObject()) continue;
                JsonObject x = e.getAsJsonObject();
                if (!x.has("item")) continue;
                pool.add(new Pool(x.get("item").getAsString(), (int) Math.max(1, num(x, "count", 1)), (long) Math.max(1, num(x, "start", 1000))));
            }
        }
    }

    JsonObject write() {
        JsonObject o = new JsonObject();
        o.addProperty("_help", "경매 (4.5.0). 은행원에게 말을 걸어 [경매장] 또는 /rtshop auction. listingFeePct · minListingFee = 등록 수수료 (시작가의 %, 적어도 G — 유찰돼도 돌려주지 않음), "
                + "saleFeePct = 팔린 값의 수수료 (판 사람이 냄), maxListings = 한 사람이 한꺼번에 올리는 수, durations = 고르는 기간 (시간), buyoutMinMul = 즉시 구매가의 하한 (시작가의 배), "
                + "raisePct · minRaise = 다음 입찰을 올려야 하는 폭, snipeSeconds · maxExtendSeconds = 마감 직전 입찰의 늘림 (몰래 마지막 1초 입찰 막기). "
                + "hideUnknownBossItems = 보스 재료를 그 보스를 싸워 봤거나 잡은 적이 없는 사람에게 「??? 알 수 없는 보스의 재료」 로 보이기 (스포 방지, 올린 사람 본인은 늘 진짜로). "
                + "serverAuction = 주 1회 서버 경매 (serverDay 1 월 ~ 7 일 · serverHour · serverMinute · zone), serverLots 개 · 한 물건 serverLotSeconds 초 "
                + "(마지막 serverResetSeconds 초 안의 입찰은 그 초로 되돌림), pool = 나올 수 있는 것 (이 게임에 없는 아이템은 건너뜀, start = 시작가). 서버 경매에 낸 돈은 사라진다.");
        o.addProperty("enabled", enabled);
        o.addProperty("listingFeePct", listingFeePct);
        o.addProperty("minListingFee", minListingFee);
        o.addProperty("saleFeePct", saleFeePct);
        o.addProperty("maxListings", maxListings);
        JsonArray d = new JsonArray();
        for (int v : durations) d.add(v);
        o.add("durations", d);
        o.addProperty("buyoutMinMul", buyoutMinMul);
        o.addProperty("raisePct", raisePct);
        o.addProperty("minRaise", minRaise);
        o.addProperty("snipeSeconds", snipeSeconds);
        o.addProperty("maxExtendSeconds", maxExtendSeconds);
        o.addProperty("minStart", minStart);
        o.addProperty("maxStart", maxStart);
        o.addProperty("announceFrom", announceFrom);
        o.addProperty("hideUnknownBossItems", hideUnknownBossItems);
        o.addProperty("serverAuction", serverAuction);
        o.addProperty("serverDay", serverDay);
        o.addProperty("serverHour", serverHour);
        o.addProperty("serverMinute", serverMinute);
        o.addProperty("zone", zone);
        o.addProperty("serverLots", serverLots);
        o.addProperty("serverLotSeconds", serverLotSeconds);
        o.addProperty("serverResetSeconds", serverResetSeconds);
        JsonArray pl = new JsonArray();
        for (Pool x : pool) {
            JsonObject e = new JsonObject();
            e.addProperty("item", x.item);
            e.addProperty("count", x.count);
            e.addProperty("start", x.start);
            pl.add(e);
        }
        o.add("pool", pl);
        return o;
    }

    public static AuctionConfig roundTripForTest(AuctionConfig c) {
        AuctionConfig back = new AuctionConfig();
        back.read(JsonParser.parseString(c.write().toString()).getAsJsonObject());
        return back;
    }
}
