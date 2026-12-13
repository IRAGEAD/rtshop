package com.rtshop.test;

import com.google.gson.JsonObject;
import com.mojang.authlib.GameProfile;
import com.rtshop.economy.Economy;
import com.rtshop.gacha.Gacha;
import com.rtshop.gacha.GachaConfig;
import com.rtshop.item.ModItems;
import com.rtshop.magic.Enchant2;
import com.rtshop.magic.MagicConfig;
import com.rtshop.magic.MagicGacha;
import com.rtshop.magic.MagicRegistry;
import com.rtshop.net.QuestOpenPacket;
import com.rtshop.npc.NpcLooks;
import com.rtshop.rank.Ranks;
import com.rtshop.shop.ShopData;
import com.rtshop.shop.ShopServer;
import com.rtshop.shop.TravelMerchant;
import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.common.util.FakePlayerFactory;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 3.96.0 자체 점검 (사용자 12-07 FB-1 2단계 「가 · 나 · 다를 함께」, 「그대로는 권하지 않는 것들 중 원격 상점, 보상 크기, 그림은 네 추천대로 · 인챈트 2칸은 지정한 사람만」):
 * <ul>
 * <li>연출: 대화 창에 NPC 의 모습 · 엔티티 번호 · 글에 나오는 사람의 모습을 실어 보낸다 (화면 쪽 초상 · 만화 칸 · 대화 카메라는 ClientCamTest · ClientSelfTest2)</li>
 * <li>이동 상인 호출권: 마을 값 +30% 의 사기만 하는 상점, 부르기 · 한 사람 한 상인 · 시간이 다 되면 떠남</li>
 * <li>주간 순위: 1 · 2 · 3위 50,000 · 25,000 · 10,000 G, 1위는 종합 뽑기권 — 종합 뽑기권은 희귀 이상, 펫 · 장신구에는 야마토가 없음</li>
 * <li>인챈트 두 칸 (지정한 사람만): 고정한 칸은 그대로, 같은 인챈트 · 함께 붙을 수 없는 인챈트는 두 칸에 나오지 않음</li>
 * </ul>
 */
final class Test396 {
    private Test396() {
    }

    static void run(MinecraftServer server, ServerLevel level, FakePlayer a) {
        SelfTest.section("3.96.0 (12-07: dialogue staging data, traveling merchant call, weekly ranking rewards with the grand gacha ticket, two enchant slots for chosen players)");
        Test389.step("3.96.0 staging data", () -> staging(level));
        Test389.step("3.96.0 traveling merchant", () -> traveler(server, level));
        Test389.step("3.96.0 grand gacha ticket", () -> grand(level));
        Test389.step("3.96.0 ranking rewards", () -> ranks(server, level));
        Test389.step("3.96.0 two enchant slots", () -> enchant2(level));
    }

    private static FakePlayer fresh(ServerLevel level, String name) {
        UUID id = UUID.nameUUIDFromBytes(("rtshop:" + name).getBytes(StandardCharsets.UTF_8));
        FakePlayer p = FakePlayerFactory.get(level, new GameProfile(id, name));
        p.getInventory().clearContent();
        return p;
    }

    // ------------------------------------------------------------------ 연출에 쓰는 것

    private static void staging(ServerLevel level) {
        List<String[]> looks = List.of(new String[]{"탐험대장 로란", "roran"}, new String[]{"기록관 이사벨", "isabel"});
        QuestOpenPacket msg = new QuestOpenPacket("quest_guide", "로란", "", false, List.of(), false, List.of(), 1234, "roran", looks);
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        QuestOpenPacket.encode(msg, buf);
        QuestOpenPacket back = QuestOpenPacket.decode(buf);
        SelfTest.check("3.96.0 FB-1 the quest talk carries the NPC's entity, its look and the looks of the people speaking in the text (portraits · panels · talk camera)",
                back.entity == 1234 && "roran".equals(back.look) && back.looks.size() == 2 && "기록관 이사벨".equals(back.looks.get(1)[0]) && "isabel".equals(back.looks.get(1)[1]),
                back.entity + " " + back.look + " " + back.looks.size());
        SelfTest.check("3.96.0 FB-1 the speaker of a line is read the same way the dialogue box reads it (\"이름: 말\", not a reply or a hint)",
                "탐험대장 로란".equals(NpcLooks.speakerOf("탐험대장 로란: 종이 울리면 온다.")) && NpcLooks.speakerOf("▷ 알겠어요") == null
                        && NpcLooks.speakerOf("[epicfight] 구르기: 키") == null && NpcLooks.speakerOf("그냥 말하는 줄입니다.") == null,
                NpcLooks.speakerOf("탐험대장 로란: 종이 울리면 온다."));
    }

    // ------------------------------------------------------------------ 이동 상인

    private static void traveler(MinecraftServer server, ServerLevel level) {
        ShopData d = ShopServer.shops().get(TravelMerchant.ID);
        boolean shop = d != null && !d.entries.isEmpty();
        boolean buyOnly = shop && !d.sellLockNote.isEmpty();
        long arrowTown = -1;
        int arrowHere = -1;
        if (shop) {
            for (ShopData.Entry e : d.entries) {
                buyOnly &= e.buyable && !e.sellable;
                if (e.stack.is(Items.ARROW)) arrowHere = e.price;
            }
            for (ShopData s : ShopServer.shops().values()) {
                if (s.id.equals(TravelMerchant.ID)) continue;
                for (ShopData.Entry e : s.entries) if (e.buyable && e.stack.is(Items.ARROW) && !e.stack.hasTag()) arrowTown = arrowTown < 0 ? e.price : Math.min(arrowTown, e.price);
            }
        }
        int pct = TravelMerchant.config().markupPct;
        SelfTest.check("3.96.0 FB-1 memo 11 the traveling merchant's shop sells only food · arrows · potions · supplies, buying only, at the cheapest town price + " + pct + "%",
                shop && buyOnly && arrowTown > 0 && arrowHere == (int) Math.ceil(arrowTown * (100 + pct) / 100.0 - 1.0e-9),
                (d == null ? "no shop" : d.entries.size() + " items, cats " + d.categories.size()) + " · arrow town " + arrowTown + " → here " + arrowHere);
        FakePlayer p = fresh(level, "t396_traveler");
        p.moveTo(level.getSharedSpawnPos().getX() + 0.5, level.getSharedSpawnPos().getY() + 1, level.getSharedSpawnPos().getZ() + 0.5);
        boolean town = com.rtshop.rules.TownSpawn.inTown(p);
        if (town) {
            net.minecraft.network.chat.Component no = TravelMerchant.refusal(p);
            SelfTest.check("3.96.0 FB-1 the call ticket is refused inside the town (the town's merchants are there)",
                    no != null && no.getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents tc && tc.getKey().equals("rtshop.traveler.in_town"), no);
        }
        TravelMerchant.ignoreTownForTest = true;
        try {
            TravelMerchant.dismissForTest(p);
            Entity m = TravelMerchant.call(p);
            boolean tagged = m != null && m.getTags().contains(TravelMerchant.TAG) && m.getTags().contains(ShopServer.SHOP_TAG_PREFIX + TravelMerchant.ID) && m.isInvulnerable();
            net.minecraft.network.chat.Component again = TravelMerchant.refusal(p);
            SelfTest.check("3.96.0 FB-1 using the call ticket outside town brings a merchant beside you (a shop NPC that sells only), one at a time",
                    tagged && again != null && again.getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents tc2 && tc2.getKey().equals("rtshop.traveler.already"),
                    m + " · again " + again);
            // 사 보기: 화살 하나, 파는 것은 막힘
            boolean bought = false, noSell = false;
            if (m != null && shop) {
                Economy.setWallet(p, 100_000L);
                ShopServer.openShop(p, TravelMerchant.ID, m.getId());
                int idx = -1;
                for (int i = 0; i < d.entries.size(); i++) if (d.entries.get(i).stack.is(Items.ARROW)) idx = i;
                if (idx >= 0) {
                    ShopServer.handleTransaction(p, TravelMerchant.ID, d.version, idx, false, 1, 0L);
                    bought = Economy.wallet(p) == 100_000L - arrowHere && p.getInventory().countItem(Items.ARROW) == 1;
                    long w = Economy.wallet(p);
                    ShopServer.handleTransaction(p, TravelMerchant.ID, d.version, idx, true, 1, 0L);
                    noSell = Economy.wallet(p) == w && p.getInventory().countItem(Items.ARROW) == 1;
                }
                ShopServer.closeSession(p);
            }
            SelfTest.check("3.96.0 FB-1 buying from the traveling merchant works (arrow at the marked-up price) and selling to it does nothing",
                    bought && noSell, "bought=" + bought + " noSell=" + noSell + " wallet=" + Economy.wallet(p));
            TravelMerchant.shortenForTest(p, 0);
            TravelMerchant.sweepForTest(server);
            boolean gone = m != null && (m.isRemoved() || !m.isAlive()) && TravelMerchant.merchantOf(p) == null;
            SelfTest.check("3.96.0 FB-1 when its time is up the traveling merchant leaves (and can be called again)", gone && TravelMerchant.refusal(p) == null,
                    "removed=" + (m == null ? "?" : m.isRemoved()) + " refusal=" + TravelMerchant.refusal(p));
        } finally {
            TravelMerchant.dismissForTest(p);
            TravelMerchant.ignoreTownForTest = false;
        }
    }

    // ------------------------------------------------------------------ 종합 뽑기권

    private static void grand(ServerLevel level) {
        GachaConfig c = GachaConfig.get();
        int rare = GachaConfig.gradeIndex("rare"), yamato = GachaConfig.yamato();
        double[] pet = Gacha.grandChances(c, "pet");
        double sum = 0, below = 0;
        for (int i = 0; i < pet.length; i++) {
            sum += pet[i];
            if (i < rare) below += pet[i];
        }
        boolean petNoYamato = yamato < 0 || pet[yamato] == 0;
        // 4.10.1 (사용자 12-14 「종합 뽑기권의 확률을 낮춰줘」 — 강하게): 70 · 25 · 4.5 · 0.5 → 90 · 9 · 0.95 · 0.05
        SelfTest.check("3.96.0 FB-1 memo 13 the grand ticket is Rare or higher (4.10.1: Rare 90 · Epic 9 · Legendary 0.95 · Yamato 0.05, Yamato only for weapons)",
                Math.abs(sum - 1) < 1e-6 && below == 0 && petNoYamato && c.grand.getOrDefault("rare", 0.0) == 90.0 && c.grand.getOrDefault("yamato", 0.0) == 0.05,
                "pet sum " + sum + " below rare " + below + " yamato " + (yamato < 0 ? "-" : pet[yamato]) + " · " + c.grand);
        RandomSource rng = RandomSource.create(396L);
        List<String> all = Gacha.grandCategories(c, null);   // 뽑을 것이 있는 종류만 (모드가 없는 세계는 장신구가 비어 있다)
        Map<String, Integer> cats = new HashMap<>();
        int low = 0, n = 0;
        for (int i = 0; i < 1500; i++) {
            Object[] got = Gacha.pullGrand(c, all, rng);
            if (got == null) continue;
            n++;
            cats.merge((String) got[0], 1, Integer::sum);
            if (GachaConfig.gradeIndex(((GachaConfig.Entry) got[1]).grade) < rare) low++;
        }
        boolean spread = true;
        for (String cat : all) spread &= cats.getOrDefault(cat, 0) > n / (all.size() * 2);
        SelfTest.check("3.96.0 FB-1 grand pulls never give below Rare and come evenly from the kinds that have prizes (weapons · pets · accessories, 1,500 pulls)",
                !all.isEmpty() && n == 1500 && low == 0 && spread, "kinds " + all + " n=" + n + " low=" + low + " " + cats);
        FakePlayer p = fresh(level, "t396_grand");
        boolean lockBefore = Gacha.lockFakeForTest;
        Gacha.lockFakeForTest = true;
        try {
            boolean noWeapon = !Gacha.grandCategories(c, p).contains("weapon") || com.rtshop.story.StoryGates.chapter1Done(p);
            SelfTest.check("3.96.0 FB-1 before the end of Chapter 1 the grand ticket gives no weapon (pets and accessories only)", noWeapon, Gacha.grandCategories(c, p));
        } finally {
            Gacha.lockFakeForTest = lockBefore;
        }
        Gacha.quietGrandForTest = true;
        try {
            int before = p.getInventory().items.stream().mapToInt(ItemStack::getCount).sum();
            GachaConfig.Entry e = Gacha.useGrand(p);
            int after = p.getInventory().items.stream().mapToInt(ItemStack::getCount).sum();
            SelfTest.check("3.96.0 FB-1 using a grand ticket gives the pulled item at once (no need to stand by the lucky merchant)",
                    e != null && GachaConfig.gradeIndex(e.grade) >= rare && after > before, e == null ? "null" : e.key() + " " + e.grade);
        } finally {
            Gacha.quietGrandForTest = false;
        }
    }

    // ------------------------------------------------------------------ 주간 순위 보상

    private static void ranks(MinecraftServer server, ServerLevel level) {
        Ranks.Config c = Ranks.get();
        SelfTest.check("3.96.0 FB-1 memo 13 weekly ranking rewards are 50,000 · 25,000 · 10,000 G and first place also gets a grand ticket (changed once over saved values)",
                java.util.Arrays.equals(Ranks.REWARDS, new long[]{50000, 25000, 10000}) && c.rewardsVersion == Ranks.REWARDS_VERSION && c.firstTickets == 1,
                java.util.Arrays.toString(c.rewards) + " v" + c.rewardsVersion + " tickets " + c.firstTickets);
        FakePlayer w = fresh(level, "t396_rank_a");
        UUID loser = new UUID(3960L, 2L);
        Ranks.Rec ra = Ranks.rec(w);
        ra.name = "t396_rank_a";
        ra.week.put(Ranks.KILLS, 900_000_000L);
        Ranks.Rec rb = new Ranks.Rec();
        rb.name = "t396_rank_b";
        rb.week.put(Ranks.KILLS, 899_999_999L);
        Ranks.data(server).recs.put(loser, rb);
        long goldBefore = ra.pendingGold;
        int ticketsBefore = ra.pendingTickets;
        try {
            Ranks.settle(server);
            long[] rw = c.categoryRewards.getOrDefault(Ranks.KILLS, c.rewards);
            boolean got = ra.pendingTickets == ticketsBefore + c.firstTickets && ra.pendingGold >= goldBefore + rw[0];
            Economy.setWallet(w, 0);
            long g = Ranks.claim(w);
            int tickets = w.getInventory().countItem(ModItems.GACHA_TICKET_GRAND.get());
            SelfTest.check("3.96.0 FB-1 the weekly first place keeps a grand ticket with its Gold for the ranking clerk, and claiming gives both",
                    got && g > 0 && tickets == c.firstTickets && Ranks.lastTicketsForTest == c.firstTickets && ra.pendingTickets == 0 && Economy.wallet(w) == g,
                    "got=" + got + " gold=" + g + " tickets=" + tickets);
        } finally {
            Ranks.data(server).recs.remove(loser);
            Ranks.data(server).recs.remove(w.getUUID());
        }
    }

    // ------------------------------------------------------------------ 인챈트 두 칸

    private static void enchant2(ServerLevel level) {
        FakePlayer p = fresh(level, "t396_enchant2");
        MagicConfig c = MagicConfig.get();
        Enchant2.revoke(p.getUUID());
        boolean offBefore = !Enchant2.has(p);
        Enchant2.grant(p.getUUID(), "t396_enchant2", 3);
        boolean on = Enchant2.has(p);
        SelfTest.check("3.96.0 FB-1 memo 14 only a player an operator names gets two enchant slots (for some days or until removed)", offBefore && on, offBefore + " " + on);
        try {
            for (int k = 0; k < 4; k++) p.getInventory().add(new ItemStack(MagicRegistry.SCROLL.get(), 64));
            ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
            // 두 칸이 차도록 (실패 칸이 나오면 주문서만 쓰임)
            for (int i = 0; i < 30 && EnchantmentHelper.getEnchantments(sword).size() < 2; i++) MagicGacha.reroll(p, sword, false, null);
            Map<Enchantment, Integer> two = EnchantmentHelper.getEnchantments(sword);
            boolean filled = two.size() == 2;
            boolean ok = filled && pairOk(two);
            Map.Entry<Enchantment, Integer> first = two.isEmpty() ? null : two.entrySet().iterator().next();
            boolean kept = filled;
            for (int i = 0; i < 12 && filled; i++) {
                MagicGacha.reroll(p, sword, false, new boolean[]{true, false});
                Map<Enchantment, Integer> now = EnchantmentHelper.getEnchantments(sword);
                Map.Entry<Enchantment, Integer> f = now.entrySet().iterator().next();
                kept &= f.getKey() == first.getKey() && f.getValue().equals(first.getValue());
                ok &= pairOk(now);
            }
            int scrolls = p.getInventory().countItem(MagicRegistry.SCROLL.get());
            MagicConfig.Ench refused = filled ? MagicGacha.reroll(p, sword, false, new boolean[]{true, true}) : null;
            boolean refusedOk = refused == null && p.getInventory().countItem(MagicRegistry.SCROLL.get()) == scrolls;
            SelfTest.check("3.96.0 FB-1 with two slots a locked slot stays and only the other is rerolled; the two are never the same or incompatible; locking both is refused (no scroll used)",
                    filled && kept && ok && refusedOk, "filled=" + filled + " kept=" + kept + " pair=" + ok + " bothLocked=" + refusedOk + " · " + names(EnchantmentHelper.getEnchantments(sword)));
            Enchant2.revoke(p.getUUID());
            ItemStack one = new ItemStack(Items.DIAMOND_SWORD);
            for (int i = 0; i < 20 && EnchantmentHelper.getEnchantments(one).isEmpty(); i++) MagicGacha.reroll(p, one, false, new boolean[]{true, false});
            SelfTest.check("3.96.0 FB-1 a player not named keeps one enchant slot (a reroll gives one enchantment, locks are ignored)",
                    !Enchant2.has(p) && EnchantmentHelper.getEnchantments(one).size() == 1, names(EnchantmentHelper.getEnchantments(one)));
        } finally {
            Enchant2.revoke(p.getUUID());
        }
    }

    private static boolean pairOk(Map<Enchantment, Integer> m) {
        List<Enchantment> l = new ArrayList<>(m.keySet());
        return l.size() < 2 || (l.get(0) != l.get(1) && l.get(0).isCompatibleWith(l.get(1)));
    }

    private static String names(Map<Enchantment, Integer> m) {
        StringBuilder b = new StringBuilder();
        m.forEach((e, lv) -> b.append(e.getFullname(lv).getString()).append(", "));
        return b.toString();
    }
}
