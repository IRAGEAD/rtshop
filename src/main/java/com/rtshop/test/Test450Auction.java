package com.rtshop.test;

import com.google.gson.JsonObject;
import com.mojang.authlib.GameProfile;
import com.rtshop.auction.Auction;
import com.rtshop.auction.AuctionConfig;
import com.rtshop.auction.AuctionData;
import com.rtshop.auction.ServerAuction;
import com.rtshop.economy.Economy;
import com.rtshop.economy.EconomyData;
import com.rtshop.item.ModItems;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.event.entity.player.PlayerEvent;

import java.nio.charset.StandardCharsets;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.UUID;

/**
 * 4.5.0 자체 점검 — 경매 (6단계, 사용자 12-10 13:21 「추천대로」: 목록형 · 보통 · 서버 경매는 경매대형). 수수료 · 다음 입찰 · 올릴 수 없는 것 · 갈래,
 * 세 사람이 올리고 · 입찰하고 · 밀리고 (돈은 곧바로) · 마감 직전 입찰로 늘고 (많아야 10분) · 즉시 구매 · 낙찰함 · 유찰 · 거두기 · 한꺼번에 5개,
 * 접속하지 않은 사람 (예금으로 · 다음 접속 때 모아서), 저장, 서버 경매 (주 1회 토요일 밤 9시 · 30초 · 마지막 10초의 입찰은 10초로 · 낸 돈은 사라짐), 은행원의 [경매장].
 * 화면 (목록 · 경매대 · 쪽지) 은 ClientSelfTest2.
 */
final class Test450Auction {
    private Test450Auction() {
    }

    static void run(MinecraftServer server, ServerLevel level) {
        SelfTest.section("4.5.0 (12-10: the auction house — list view, normal fees, the weekly server auction)");
        AuctionConfig keep = AuctionConfig.get();
        long nowKeep = Auction.testNow;
        FakePlayer s = fresh(level, "t450_auc_seller"), a = fresh(level, "t450_auc_a"), b = fresh(level, "t450_auc_b");
        FakePlayer away = fresh(level, "t450_auc_away");
        try {
            AuctionConfig.setForTest(AuctionConfig.fresh());
            for (FakePlayer f : List.of(s, a, b)) Auction.FAKES.put(f.getUUID(), f);
            numbers();
            flow(server, s, a, b, away);
            serverAuction(server, a, b);
            spoilers(server, s, a);
            JsonObject talk = com.rtshop.story.Dialogue.buildForTest(a, "bank");
            SelfTest.check("4.5.0 the banker offers [Auction house] (also /rtshop auction)", talk != null && talk.has("auction") && talk.get("auction").getAsBoolean(), talk);
        } finally {
            ServerAuction.stopForTest(server);
            AuctionData d = AuctionData.get(server);
            for (FakePlayer f : List.of(s, a, b, away)) {
                d.lots.values().removeIf(l -> f.getUUID().equals(l.seller));
                d.boxes.remove(f.getUUID());
                d.away.remove(f.getUUID());
                f.getInventory().clearContent();
                Auction.FAKES.remove(f.getUUID());
            }
            d.setDirty();
            Auction.testNow = nowKeep;
            AuctionConfig.setForTest(keep);
        }
    }

    private static FakePlayer fresh(ServerLevel level, String name) {
        UUID id = UUID.nameUUIDFromBytes(("rtshop:" + name).getBytes(StandardCharsets.UTF_8));
        FakePlayer p = FakePlayerFactory.get(level, new GameProfile(id, name));
        p.getInventory().clearContent();
        return p;
    }

    private static void numbers() {
        AuctionConfig c = AuctionConfig.fresh(), back = AuctionConfig.roundTripForTest(c);
        boolean defaults = c.listingFeePct == 1 && c.minListingFee == 50 && c.saleFeePct == 5 && c.maxListings == 5 && c.durations.length == 3 && c.durations[0] == 1
                && c.durations[1] == 6 && c.durations[2] == 24 && c.buyoutMinMul == 1.2 && c.raisePct == 5 && c.minRaise == 10 && c.snipeSeconds == 120
                && c.maxExtendSeconds == 600 && c.serverAuction && c.serverDay == 6 && c.serverHour == 21 && c.serverMinute == 0 && "Asia/Seoul".equals(c.zone)
                && c.serverLots == 5 && c.serverLotSeconds == 30 && c.serverResetSeconds == 10 && back.maxListings == 5 && back.pool.size() == c.pool.size()
                && back.durations[2] == 24;
        boolean math = c.listingFee(1200) == 50 && c.listingFee(100_000) == 1000 && c.payout(14_000) == 13_300 && c.nextBid(1000, 0, 0) == 1000
                && c.nextBid(1000, 12_600, 1) == 13_230 && c.nextBid(100, 100, 1) == 110;
        SelfTest.check("4.5.0 auction settings (auction.json, 'normal'): listing fee 1% of the start (at least 50 G, not refunded), 5% of the sale, 5 lots at once, "
                + "1 · 6 · 24 hours, buyout at least 1.2× the start, the next bid at least +5% (at least 10 G), last-2-minute bids add 2 minutes (10 at most), "
                + "server auction Saturdays 21:00 (Asia/Seoul) with 5 lots of 30 s", defaults && math, c.listingFee(1200) + " " + c.payout(14000) + " " + c.nextBid(1000, 12600, 1));

        ItemStack token = new ItemStack(ModItems.WOODEN_TOKEN.get()), check = new ItemStack(ModItems.GOLD_CHECK.get()), sword = new ItemStack(Items.DIAMOND_SWORD);
        ItemStack loan = new ItemStack(Items.IRON_SWORD);
        loan.getOrCreateTag().put(com.rtshop.quest.LoanGear.TAG, new CompoundTag());
        ItemStack flame = new ItemStack(com.rtshop.arrow.EffectArrows.FIRST_FLAME.get());
        ItemStack full = new ItemStack(Items.SHULKER_BOX), empty = new ItemStack(Items.SHULKER_BOX);
        ListTag items = new ListTag();
        CompoundTag one = new ItemStack(Items.DIRT).save(new CompoundTag());
        one.putByte("Slot", (byte) 0);
        items.add(one);
        CompoundTag bet = new CompoundTag();
        bet.put("Items", items);
        full.getOrCreateTag().put("BlockEntityTag", bet);
        boolean refused = Auction.refusal(token) != null && Auction.refusal(check) != null && Auction.refusal(loan) != null && Auction.refusal(flame) != null
                && Auction.refusal(full) != null && Auction.refusal(new ItemStack(ModItems.OATH_SCROLL.get())) != null;
        boolean allowed = Auction.refusal(sword) == null && Auction.refusal(empty) == null && Auction.refusal(new ItemStack(Items.DIAMOND, 8)) == null
                && Auction.refusal(new ItemStack(ModItems.TICKET_HIGH.get())) == null;
        boolean cats = "weapon".equals(Auction.category(sword)) && "weapon".equals(Auction.category(new ItemStack(Items.BOW))) && "armor".equals(Auction.category(new ItemStack(Items.IRON_CHESTPLATE)))
                && "armor".equals(Auction.category(new ItemStack(Items.SHIELD))) && "material".equals(Auction.category(new ItemStack(Items.DIAMOND)));
        SelfTest.check("4.5.0 what cannot be auctioned (story · quest items, loaned gear, the First Flame, Gold checks, boxes with something inside) "
                + "and the list's kinds (weapons · armor · materials)", refused && allowed && cats, refused + "/" + allowed + "/" + cats);
    }

    private static long wallet(FakePlayer p) {
        return Economy.wallet(p);
    }

    private static int count(FakePlayer p, net.minecraft.world.item.Item item) {
        int n = 0;
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) if (p.getInventory().getItem(i).is(item)) n += p.getInventory().getItem(i).getCount();
        return n;
    }

    private static void flow(MinecraftServer server, FakePlayer s, FakePlayer a, FakePlayer b, FakePlayer away) {
        AuctionData d = AuctionData.get(server);
        long t0 = 1_900_000_000_000L;
        Auction.testNow = t0;
        Economy.setWallet(s, 10_000);
        Economy.setWallet(a, 10_000);
        Economy.setWallet(b, 10_000);
        s.getInventory().clearContent();
        s.getInventory().items.set(0, new ItemStack(Items.DIAMOND_SWORD));
        for (int i = 1; i <= 5; i++) s.getInventory().items.set(i, new ItemStack(Items.DIAMOND, i));
        Component p1 = Auction.post(s, 0, 1000, 2000, 6);
        AuctionData.Lot sword = null;
        for (AuctionData.Lot l : d.lots.values()) if (s.getUUID().equals(l.seller) && l.stack.is(Items.DIAMOND_SWORD)) sword = l;
        boolean posted = p1 == null && sword != null && wallet(s) == 10_000 - 50 && s.getInventory().items.get(0).isEmpty() && sword.ends == t0 + 6 * 3_600_000L
                && sword.buyout == 2000 && Auction.count(d, s.getUUID()) == 1;
        Component badBuy = Auction.post(s, 1, 1000, 1100, 6), badHours = Auction.post(s, 1, 1000, 0, 3);
        for (int i = 1; i <= 4; i++) Auction.post(s, i, 100, 0, 1);
        Component sixth = Auction.post(s, 5, 100, 0, 1);
        SelfTest.check("4.5.0 listing takes the whole stack out of the bag into the auction house and charges the fee (50 G here); a buyout under 1.2× or "
                        + "an unoffered duration is refused, and a sixth lot at once is refused",
                posted && badBuy != null && badHours != null && Auction.count(d, s.getUUID()) == 5 && sixth != null && s.getInventory().items.get(5).getCount() == 5,
                posted + " · " + Auction.count(d, s.getUUID()) + " lots · sixth " + (sixth == null ? "ok?" : sixth.getString()));
        if (sword == null) return;

        // 입찰 · 밀림 (돈은 곧바로 돌아옴)
        Component low = Auction.bid(a, sword.id, 900), own = Auction.bid(s, sword.id, 5000);
        Component okA = Auction.bid(a, sword.id, 1000), again = Auction.bid(a, sword.id, 1200);
        Component lowB = Auction.bid(b, sword.id, 1040), okB = Auction.bid(b, sword.id, 1050);
        boolean bids = low != null && own != null && okA == null && again != null && lowB != null && okB == null && wallet(a) == 10_000 && wallet(b) == 10_000 - 1050
                && sword.price == 1050 && b.getUUID().equals(sword.bidder) && sword.bids == 2;
        SelfTest.check("4.5.0 bidding: at least the start, then at least +5% (10 G at least); no bidding on your own lot or over your own top bid; "
                + "when outbid the Gold comes straight back", bids, wallet(a) + " / " + wallet(b) + " · price " + sword.price + " · bids " + sword.bids);

        // 마감 2분 안의 입찰: 2분 늘림, 모두 합쳐 많아야 10분
        Auction.testNow = sword.ends - 60_000;
        long before = sword.ends;
        Auction.bid(a, sword.id, 1110);
        long added = sword.ends - before;
        for (int i = 0; i < 6; i++) {
            Auction.testNow = sword.ends - 30_000;
            FakePlayer who = i % 2 == 0 ? b : a;
            Auction.bid(who, sword.id, AuctionConfig.get().nextBid(sword.start, sword.price, sword.bids));
        }
        SelfTest.check("4.5.0 a bid in the last 2 minutes adds 2 minutes (no sniping), 10 minutes at most in all", added == 120_000 && sword.extended == 600_000,
                "first +" + added / 1000 + " s · total " + sword.extended / 1000 + " s");

        // 즉시 구매: 앞 사람은 돌려받고, 산 사람의 낙찰함에 물건, 판 사람의 낙찰함에 5% 뺀 돈
        long aBefore = wallet(a), bBefore = wallet(b), topPrice = sword.price;
        boolean aTop = a.getUUID().equals(sword.bidder);
        FakePlayer buyer = aTop ? b : a, other = aTop ? a : b;
        long buyerBefore = wallet(buyer), otherBefore = wallet(other);
        Component bought = Auction.buy(buyer, sword.id);
        List<AuctionData.Box> bbox = d.boxes.get(buyer.getUUID()), sbox = d.boxes.get(s.getUUID());
        boolean settled = bought == null && !d.lots.containsKey(sword.id) && wallet(buyer) == buyerBefore - 2000 && wallet(other) == otherBefore + topPrice
                && bbox != null && bbox.stream().anyMatch(x -> "won".equals(x.kind) && x.stack.is(Items.DIAMOND_SWORD))
                && sbox != null && sbox.stream().anyMatch(x -> "sold".equals(x.kind) && x.gold == 1900);
        int gotItem = Auction.claim(buyer, -1), gotGold;
        long sBefore = wallet(s);
        gotGold = Auction.claim(s, -1);
        SelfTest.check("4.5.0 buy now: the top bidder is refunded, the item waits in the buyer's claim box and the seller's box holds the price minus 5% (2,000 → 1,900); "
                        + "claiming hands them over", settled && gotItem == 1 && count(buyer, Items.DIAMOND_SWORD) == 1 && gotGold == 1 && wallet(s) == sBefore + 1900,
                settled + " · " + aBefore + "/" + bBefore + " · claim " + gotItem + "/" + gotGold);

        // 유찰: 입찰이 없으면 판 사람의 낙찰함으로
        Auction.testNow = t0 + 2 * 3_600_000L;
        int ended = Auction.expire(server);
        long back = d.boxes.getOrDefault(s.getUUID(), List.of()).stream().filter(x -> "expired".equals(x.kind)).count();
        Auction.claim(s, -1);
        SelfTest.check("4.5.0 lots with no bids end unsold and come back to the seller's claim box (also those that ended while the server was off)",
                ended == 4 && back == 4 && count(s, Items.DIAMOND) == 1 + 2 + 3 + 4 + 5 && Auction.count(d, s.getUUID()) == 0, ended + " ended · " + back + " back");

        // 거두기: 입찰이 없을 때만 (수수료는 돌려주지 않음)
        s.getInventory().clearContent();
        s.getInventory().items.set(0, new ItemStack(Items.EMERALD, 3));
        long w0 = wallet(s);
        Auction.post(s, 0, 500, 0, 1);
        AuctionData.Lot em = null;
        for (AuctionData.Lot l : d.lots.values()) if (s.getUUID().equals(l.seller)) em = l;
        Component cancelled = em == null ? Component.literal("none") : Auction.cancel(s, em.id);
        boolean cancel = cancelled == null && count(s, Items.EMERALD) == 3 && wallet(s) == w0 - 50 && Auction.count(d, s.getUUID()) == 0;
        s.getInventory().items.set(1, new ItemStack(Items.GOLD_INGOT));
        Auction.post(s, 1, 500, 0, 1);
        AuctionData.Lot gi = null;
        for (AuctionData.Lot l : d.lots.values()) if (s.getUUID().equals(l.seller)) gi = l;
        if (gi != null) Auction.bid(a, gi.id, 500);
        Component noCancel = gi == null ? null : Auction.cancel(s, gi.id);
        SelfTest.check("4.5.0 a lot can be withdrawn only while it has no bids (the fee is not refunded)", cancel && noCancel != null,
                cancel + " · " + (noCancel == null ? "-" : noCancel.getString()));

        // 접속하지 않은 사람: 밀린 돈은 예금으로, 생긴 일은 다음 접속 때 모아서
        if (gi != null) {
            gi.bidder = away.getUUID();
            gi.bidderName = "t450_auc_away";
            long bank0 = EconomyData.get(server).bank(away.getUUID());
            Auction.bid(b, gi.id, AuctionConfig.get().nextBid(gi.start, gi.price, gi.bids));
            long refunded = EconomyData.get(server).bank(away.getUUID()) - bank0;
            long[] aw = d.away.get(away.getUUID());
            boolean counted = aw != null && aw[3] == 1;
            Auction.onLogin(new PlayerEvent.PlayerLoggedInEvent(away));
            SelfTest.check("4.5.0 someone outbid while away gets the Gold back in the bank, and what happened is summed up at the next login",
                    refunded == 500 && counted && !d.away.containsKey(away.getUUID()), "bank +" + refunded + " · counted " + counted);
        }

        // 저장
        AuctionData r = AuctionData.roundTripForTest(d);
        boolean saved = r.lots.size() == d.lots.size() && r.nextId == d.nextId;
        if (gi != null) {
            AuctionData.Lot rl = r.lots.get(gi.id);
            saved &= rl != null && rl.stack.is(Items.GOLD_INGOT) && rl.price == gi.price && b.getUUID().equals(rl.bidder) && rl.ends == gi.ends;
        }
        SelfTest.check("4.5.0 lots, claim boxes and away notes survive saving", saved, r.lots.size() + " lots");
        JsonObject v = Auction.view(a, "all", 0);
        SelfTest.check("4.5.0 the auction window gets each lot's item, seller, price, buyout, bids, end time, next bid and kind, plus the claim box and wallet",
                v.has("lots") && v.getAsJsonArray("lots").size() >= 1 && v.getAsJsonArray("lots").get(0).getAsJsonObject().has("next") && v.has("box") && v.has("wallet")
                        && v.getAsJsonObject("cfg").get("max").getAsInt() == 5, v.getAsJsonArray("lots").size() + " lots");
    }

    /** 4.5.2 (사용자 12-10 20:51 「가 · 가려 보이기」): 보스 재료는 그 보스를 싸워 봤거나 잡은 적이 없는 사람에게 「???」. */
    private static void spoilers(MinecraftServer server, FakePlayer s, FakePlayer a) {
        String dragon = "block_factorys_bosses:infernal_dragon";
        boolean logic = com.rtshop.auction.AuctionSpoil.hiddenId("block_factorys_bosses:dragon_bone", x -> false)
                && !com.rtshop.auction.AuctionSpoil.hiddenId("block_factorys_bosses:dragon_bone", x -> x.equals(dragon))
                && com.rtshop.auction.AuctionSpoil.hiddenId("fdbosses:lightning_core", x -> x.equals(dragon))
                && !com.rtshop.auction.AuctionSpoil.hiddenId("cataclysm:essence_of_the_storm", x -> x.equals("cataclysm:scylla"))
                && !com.rtshop.auction.AuctionSpoil.hiddenId("minecraft:nether_star", x -> false)
                && !com.rtshop.auction.AuctionSpoil.hiddenId("minecraft:diamond", x -> false)
                && !com.rtshop.auction.AuctionSpoil.hiddenId("rtshop:gacha_ticket_high", x -> false);
        StringBuilder detail = new StringBuilder("rules ").append(logic);
        boolean live = true;
        net.minecraft.world.item.Item bone = net.minecraftforge.registries.ForgeRegistries.ITEMS.getValue(new net.minecraft.resources.ResourceLocation("block_factorys_bosses:dragon_bone"));
        if (bone != null && bone != Items.AIR) {
            com.rtshop.story.Codex.Rec ra = com.rtshop.story.Codex.rec(a);
            boolean hadMet = ra.met.remove(dragon);
            Integer hadKill = ra.kills.remove(dragon);
            AuctionData d = AuctionData.get(server);
            AuctionData.Lot l = new AuctionData.Lot();
            l.id = d.nextId++;
            l.seller = s.getUUID();
            l.sellerName = s.getGameProfile().getName();
            l.stack = new ItemStack(bone, 2);
            l.start = 100;
            l.listedAt = Auction.now();
            l.ends = l.listedAt + 3_600_000L;
            d.lots.put(l.id, l);
            AuctionConfig keep = AuctionConfig.get();
            try {
                boolean raid = com.rtshop.raid.Raid.bossKills(a, dragon) > 0;
                String seen = lotItem(Auction.view(a, "all", 0), l.id), own = lotItem(Auction.view(s, "all", 0), l.id);
                Component name = com.rtshop.auction.AuctionSpoil.name(a, l.stack, l.seller);
                AuctionConfig off = AuctionConfig.fresh();
                off.hideUnknownBossItems = false;
                AuctionConfig.setForTest(off);
                String plain = lotItem(Auction.view(a, "all", 0), l.id);
                AuctionConfig.setForTest(keep);
                ra.met.add(dragon);
                String known = lotItem(Auction.view(a, "all", 0), l.id);
                live = raid || (seen.contains(com.rtshop.auction.AuctionSpoil.TAG) && seen.contains("minecraft:paper") && !seen.contains("dragon_bone") && seen.contains("Count:2b")
                        && name.getString().startsWith("???") && own.contains("dragon_bone") && !own.contains(com.rtshop.auction.AuctionSpoil.TAG)
                        && plain.contains("dragon_bone") && known.contains("dragon_bone") && !known.contains(com.rtshop.auction.AuctionSpoil.TAG));
                detail.append(" · unknown ").append(seen.length() > 90 ? seen.substring(0, 90) : seen).append(" · seller ").append(own.contains("dragon_bone"))
                        .append(" · setting off ").append(plain.contains("dragon_bone")).append(" · after meeting ").append(known.contains("dragon_bone"))
                        .append(raid ? " (this fake player has raid kills — skipped)" : "");
            } finally {
                AuctionConfig.setForTest(keep);
                d.lots.remove(l.id);
                ra.met.remove(dragon);
                if (hadMet) ra.met.add(dragon);
                if (hadKill != null) ra.kills.put(dragon, hadKill);
                d.setDirty();
            }
        } else {
            detail.append(" (no Bosses'Rise here — a live lot is checked in the modpack)");
        }
        SelfTest.check("4.5.2 boss materials in the auction house show as '??? An unknown boss's material' (a question-mark paper, count kept) to those who have not "
                        + "fought or beaten that boss; the seller always sees the real item, meeting the boss reveals it, vanilla items (nether star) are never hidden, "
                        + "and auction.json's hideUnknownBossItems turns it off",
                logic && live, detail);
    }

    private static String lotItem(JsonObject view, long id) {
        for (com.google.gson.JsonElement e : view.getAsJsonArray("lots")) {
            JsonObject x = e.getAsJsonObject();
            if (x.get("id").getAsLong() == id) return x.get("item").getAsString();
        }
        return "";
    }

    private static void serverAuction(MinecraftServer server, FakePlayer a, FakePlayer b) {
        ZonedDateTime wed = ZonedDateTime.of(2026, 12, 9, 15, 0, 0, 0, ZoneId.of("Asia/Seoul"));
        ZonedDateTime at = ServerAuction.when(wed);
        boolean schedule = at.getDayOfWeek() == java.time.DayOfWeek.SATURDAY && at.getHour() == 21 && at.getMinute() == 0 && at.toLocalDate().equals(java.time.LocalDate.of(2026, 12, 12));
        long t0 = 1_900_000_100_000L;
        Auction.testNow = t0;
        Economy.setWallet(a, 1_000_000);
        Economy.setWallet(b, 1_000_000);
        ServerAuction.stopForTest(server);
        boolean started = ServerAuction.startNow(server) && ServerAuction.running() && ServerAuction.lotIndexForTest() == 0;
        long min = ServerAuction.min();
        Component ra = ServerAuction.bid(a, min);
        long next = ServerAuction.min();
        Component rb = ServerAuction.bid(b, next + 4000);
        // 4.10.11 (사용자 12-19 21:02 「서버 경매 창을 중간에 닫을 수 있게 해줘.」): 창을 닫으면 보는 사람에서 빠지고 (상태를 더 보내지 않음), 다시 보기 · 새 입찰로 돌아온다
        boolean both = ServerAuction.watchingForTest(a.getUUID()) && ServerAuction.watchingForTest(b.getUUID());
        ServerAuction.unwatch(a);
        boolean left = !ServerAuction.watchingForTest(a.getUUID()) && ServerAuction.watchingForTest(b.getUUID());
        ServerAuction.watch(a);
        boolean back = ServerAuction.watchingForTest(a.getUUID());
        ServerAuction.unwatch(a);
        SelfTest.check("4.10.11 closing the server auction window takes the player off the watch list (no more updates reopen it); [Watch again] puts them back, and the auction and their bid go on",
                both && left && back && !ServerAuction.watchingForTest(a.getUUID()) && ServerAuction.running(),
                "both " + both + " · left " + left + " · back " + back + " · running " + ServerAuction.running());
        boolean bidding = ra == null && rb == null && wallet(a) == 1_000_000 && wallet(b) == 1_000_000 - next - 4000 && next > min;
        Auction.testNow = ServerAuction.endsAtForTest() - 4000;
        ServerAuction.bid(a, ServerAuction.min());
        long reset = ServerAuction.endsAtForTest() - Auction.testNow;
        // 시간이 다 되면 낙찰 → 낙찰함 (낸 돈은 사라짐) → 다음 물건
        long aPaid = 1_000_000 - wallet(a);
        int sold0 = ServerAuction.soldForTest;
        Auction.testNow = ServerAuction.endsAtForTest() + 1;
        ServerAuction.stepForTest(server);
        List<AuctionData.Box> box = AuctionData.get(server).boxes.get(a.getUUID());
        boolean won = ServerAuction.soldForTest == sold0 + 1 && ServerAuction.lotIndexForTest() == 1 && box != null && box.stream().anyMatch(x -> "server".equals(x.kind))
                && wallet(a) == 1_000_000 - aPaid && wallet(b) == 1_000_000;
        SelfTest.check("4.5.0 the weekly server auction (Saturday 21:00): lots one at a time, bids at least +5% (losers refunded at once), a bid in the last 10 s "
                        + "resets the clock to 10 s, and when time is up the winner's claim box gets the item while the Gold paid simply vanishes",
                schedule && started && bidding && reset == 10_000 && won, "schedule " + schedule + " · started " + started + " · bidding " + bidding + " · reset " + reset
                        + " · won " + won + " · " + ServerAuction.lastStateForTest.length() + " chars state");
        ServerAuction.stopForTest(server);
    }
}
