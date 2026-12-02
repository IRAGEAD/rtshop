package com.rtshop.test;

import com.rtshop.shop.PricingConfig;
import com.rtshop.shop.ShopLoader;
import com.rtshop.shop.ShopServer;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.fml.loading.FMLPaths;
import net.minecraftforge.registries.ForgeRegistries;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static com.rtshop.test.SelfTest.check;

/**
 * 3.94.7 자체 점검 (사용자 12-02 23:06 "철 주괴 하나를 npc에게 팔았을 때 75gold이지만, 철 곡괭이를 제작하여 팔았을 때에는 452gold를 줘서 이윤이 두배 이상 남는 문제가 있어.
 * 이런 종류의 모든 문제를 해결해줘" → 고른 것 「재료 값과 같게」 · 「음식은 그대로」):
 * CP-1 — 음식이 아닌 제작품은 그 재료를 그냥 팔 때 받는 값의 합보다 비싸게 사 주지 않는다.
 */
final class Test3947 {
    private Test3947() {
    }

    static void run(MinecraftServer server, ServerLevel level, FakePlayer a) {
        SelfTest.section("3.94.7 (12-02: CP-1 — a crafted thing sells for what its materials sell for, food is left alone; 12-03: LB-2 — changing casino chips is not earnings)");
        Test389.step("craft cap", () -> cap(server));
        Test389.step("casino chips are not earnings", () -> casino(server, level));
    }

    private static ShopLoader.Price plain(ShopLoader.Loaded l, Item item) {
        return l.prices.get(ShopLoader.key(new ItemStack(item)));
    }

    private static double sell(ShopLoader.Price p, double ratio) {
        return p.sellUnit >= 0 ? p.sellUnit : p.price * ratio;
    }

    private static void cap(MinecraftServer server) throws Exception {
        ShopLoader.Loaded l = ShopServer.reload(server);
        PricingConfig pc = PricingConfig.get();
        double ratio = pc.sellRatio > 0 ? pc.sellRatio : 0.5;
        ShopLoader.Price ingot = plain(l, Items.IRON_INGOT), pick = plain(l, Items.IRON_PICKAXE), sword = plain(l, Items.IRON_SWORD),
                stick = plain(l, Items.STICK), bread = plain(l, Items.BREAD), wheat = plain(l, Items.WHEAT), diamond = plain(l, Items.DIAMOND),
                dpick = plain(l, Items.DIAMOND_PICKAXE);
        check("3.94.7 CP-1 the price table has iron ingots, the iron pickaxe and the iron sword, and the craft cap is on by default with no margin",
                ingot != null && pick != null && sword != null && pc.craftCap && pc.craftMargin == 0.0);
        if (ingot == null || pick == null || sword == null) return;
        // 재료의 값: NPC 가 사 주면 그 매입가, 사 주지 않는 것(막대기)은 상점가 × ratio
        double ingotSell = sell(ingot, ratio), stickSell = stick == null ? 0 : stick.sellableSomewhere ? sell(stick, ratio) : stick.price * ratio;
        boolean vanilla = !net.minecraftforge.fml.ModList.get().isLoaded("farmersdelight");   // 모드가 있으면 더 싼 조합법이 기준이 될 수 있다
        double[] was = ShopLoader.lastCraftCapForTest.get("minecraft:iron_pickaxe");
        check("3.94.7 CP-1 the iron pickaxe sells for three ingots' sell value and two sticks (it used to sell for what the ingots cost in the shop — twice as much), "
                        + "the shop price is still at least twice that, and an ingot still sells for its usual share",
                pick.sellUnit <= 3 * ingotSell + 2 * stickSell + 0.02 && pick.sellUnit >= ingotSell
                        && (!vanilla || Math.abs(pick.sellUnit - (3 * ingotSell + 2 * stickSell)) < 0.02) && was != null && was[0] >= 3.0 * ingot.price - 1.0e-6 && Math.abs(was[1] - pick.sellUnit) < 1.0e-6
                        && pick.price >= 2 * pick.sellUnit - 1.0e-6 && Math.abs(ingotSell - ingot.price * ratio) < 1.0e-6
                        && !ShopLoader.lastCraftCapForTest.containsKey("minecraft:iron_ingot"),
                pick.sellUnit + " = 3×" + ingotSell + " + 2×" + stickSell + " (was " + (was == null ? null : was[0]) + ", shop " + pick.price + ")");
        check("3.94.7 CP-1 the iron sword likewise (two ingots and a stick)", sword.sellUnit <= 2 * ingotSell + stickSell + 0.02 && sword.sellUnit >= ingotSell
                && (!vanilla || Math.abs(sword.sellUnit - (2 * ingotSell + stickSell)) < 0.02), sword.sellUnit);
        if (diamond != null && dpick != null) {
            check("3.94.7 CP-1 the diamond pickaxe sells for three diamonds' sell value and two sticks", dpick.sellUnit <= 3 * sell(diamond, ratio) + 2 * stickSell + 0.02
                    && (!vanilla || Math.abs(dpick.sellUnit - (3 * sell(diamond, ratio) + 2 * stickSell)) < 0.02),
                    dpick.sellUnit + " vs 3×" + sell(diamond, ratio));
        }
        // 어느 조합법으로 만들든: 남은 것이 없어야 한다
        List<String> left = ShopLoader.craftCapLeft(l);
        check("3.94.7 CP-1 no crafted non-food item is bought for more than the sell value of its materials, whichever recipe makes it (" + ShopLoader.lastCraftCapForTest.size() + " lowered)",
                left.isEmpty() && !ShopLoader.lastCraftCapForTest.isEmpty(), left.size() + " " + left.subList(0, Math.min(8, left.size())));
        // 음식 · 올린 것 · 직접 적은 매입가는 건드리지 않는다
        List<String> wrong = new ArrayList<>();
        for (var e : ShopLoader.lastCraftCapForTest.entrySet()) {
            Item it = ForgeRegistries.ITEMS.getValue(new net.minecraft.resources.ResourceLocation(e.getKey()));
            ShopLoader.Price p = it == null ? null : plain(l, it);
            if (p == null || it.isEdible() || p.dynamicFood || p.fixedSell || p.anchor || (p.basis.isEmpty() && !p.sellCapped) || e.getValue()[1] > e.getValue()[0] || e.getValue()[1] <= 0) wrong.add(e.getKey());
        }
        check("3.94.7 CP-1 only non-food items whose sell price came from a recipe were lowered: no hand-written sell price, no reference mineral (ingots, diamonds, coal), "
                        + "no base material bought at half its shop price (cinnabar); none was raised or set to nothing",
                wrong.isEmpty() && !ShopLoader.lastCraftCapForTest.containsKey("minecraft:diamond") && !ShopLoader.lastCraftCapForTest.containsKey("minecraft:coal")
                        && !ShopLoader.lastCraftCapForTest.containsKey("minecraft:netherite_ingot") && !ShopLoader.lastCraftCapForTest.containsKey("spelunkery:cinnabar"), wrong);
        SelfTest.info("craft cap left alone (reference minerals and hand-written sell prices that still sell above their materials): " + ShopLoader.craftCapExempt(l));
        if (bread != null && wheat != null) {
            check("3.94.7 CP-1 food is left alone: bread still sells for at least what its bought ingredients cost",
                    bread.sellUnit >= wheat.price * 0.9 && !ShopLoader.lastCraftCapForTest.containsKey("minecraft:bread"), bread.sellUnit + " wheat " + wheat.price);
        }
        // 내보내기 파일
        ShopLoader.export(l);
        Path f = FMLPaths.CONFIGDIR.get().resolve("rtshop").resolve("export").resolve("craft_cap.txt");
        String txt = Files.exists(f) ? Files.readString(f, StandardCharsets.UTF_8) : "";
        check("3.94.7 CP-1 /rtshop export writes craft_cap.txt with every lowered item", txt.contains("minecraft:iron_pickaxe ")
                && txt.lines().filter(x -> !x.startsWith("#") && !x.startsWith("- ") && !x.isBlank()).count() == ShopLoader.lastCraftCapForTest.size(), txt.length());
        SelfTest.info("craft cap: " + ShopLoader.lastCraftCapForTest.size() + " items lowered; biggest: "
                + ShopLoader.lastCraftCapLines.subList(0, Math.min(6, ShopLoader.lastCraftCapLines.size())));
        // 끄면 예전 값, 수고비를 주면 그만큼
        double on = pick.sellUnit;
        try {
            pc.craftCap = false;
            ShopLoader.Loaded off = ShopLoader.loadAll(server);
            ShopLoader.Price p0 = plain(off, Items.IRON_PICKAXE);
            pc.craftCap = true;
            pc.craftMargin = 0.10;
            ShopLoader.Loaded m = ShopLoader.loadAll(server);
            ShopLoader.Price p1 = plain(m, Items.IRON_PICKAXE);
            check("3.94.7 CP-1 craftCap false gives the old price back (the ingots' shop price), and craftMargin 0.10 pays ten percent for the work",
                    p0 != null && p0.sellUnit >= 3.0 * ingot.price - 1.0e-6 && p1 != null && Math.abs(p1.sellUnit - on * 1.10) < 0.05,
                    (p0 == null ? null : p0.sellUnit) + " " + (p1 == null ? null : p1.sellUnit) + " on=" + on);
        } finally {
            pc.craftCap = true;
            pc.craftMargin = 0.0;
            ShopServer.reload(server);
        }
        ShopLoader.Price again = plain(ShopServer.loaded(), Items.IRON_PICKAXE);
        check("3.94.7 CP-1 after the reload the cap is back", again != null && Math.abs(again.sellUnit - on) < 1.0e-6, again == null ? null : again.sellUnit);
    }

    private static long earned(MinecraftServer server, FakePlayer p) {
        for (com.rtshop.rank.Ranks.Row r : com.rtshop.rank.Ranks.ranking(server, com.rtshop.rank.Ranks.EARNED)) {
            if (r.id().equals(p.getUUID())) return r.value();
        }
        return 0;
    }

    /** LB-2 (사용자 12-03 01:19): 카지노 칩을 Gold 로 바꾼 것은 리더보드의 「번 Gold」에 들어가지 않는다. 보통 물건을 판 것은 들어간다. */
    private static void casino(MinecraftServer server, ServerLevel level) {
        com.rtshop.shop.ShopData seller = ShopServer.shops().get("gacha_shop"), exchange = ShopServer.shops().get("casino_exchange"), smith = ShopServer.shops().get("blacksmith");
        ItemStack chip = new ItemStack(com.rtshop.item.ModItems.CASINO_CHIP.get());
        ItemStack iron = new ItemStack(Items.IRON_INGOT);
        int si = seller == null ? -1 : seller.findSellEntry(chip), ei = exchange == null ? -1 : exchange.findSellEntry(chip), bi = smith == null ? -1 : smith.findSellEntry(iron);
        check("3.94.7 LB-2 the casino exchange and the Ticket Seller take chips, the Equipment Merchant takes iron ingots", si >= 0 && ei >= 0 && bi >= 0, si + " " + ei + " " + bi);
        if (si < 0 || ei < 0 || bi < 0) return;
        FakePlayer p = Test386.fresh(level, "t3947_chips");
        try {
            com.rtshop.economy.Economy.setWallet(p, 10_000);
            p.getInventory().add(new ItemStack(com.rtshop.item.ModItems.CASINO_CHIP.get(), 5));
            long e0 = earned(server, p);
            ShopServer.openShop(p, "casino_exchange", -1);
            ShopServer.handleTransaction(p, "casino_exchange", exchange.version, ei, true, 3, exchange.variantKey(exchange.entries.get(ei), chip));
            long w1 = com.rtshop.economy.Economy.wallet(p), e1 = earned(server, p);
            ShopServer.openShop(p, "gacha_shop", -1);
            ShopServer.handleTransaction(p, "gacha_shop", seller.version, si, true, 2, seller.variantKey(seller.entries.get(si), chip));
            long w2 = com.rtshop.economy.Economy.wallet(p), e2 = earned(server, p);
            p.getInventory().add(new ItemStack(Items.IRON_INGOT, 4));
            ShopServer.openShop(p, "blacksmith", -1);
            ShopServer.handleTransaction(p, "blacksmith", smith.version, bi, true, 4, smith.variantKey(smith.entries.get(bi), iron));
            long w3 = com.rtshop.economy.Economy.wallet(p), e3 = earned(server, p);
            check("3.94.7 LB-2 changing casino chips into Gold pays as before (900 G each, at the exchange and at the Ticket Seller) but adds nothing to the leaderboard's earned Gold; "
                            + "selling iron ingots still counts in full",
                    w1 == 10_000 + 2_700 && e1 == e0 && w2 == w1 + 1_800 && e2 == e0 && w3 > w2 && e3 - e2 == w3 - w2
                            && ShopServer.exchangeOnly(exchange, exchange.entries.get(ei)) && !ShopServer.exchangeOnly(smith, smith.entries.get(bi)),
                    "wallet " + w1 + " " + w2 + " " + w3 + " earned " + e0 + " " + e1 + " " + e2 + " " + e3);
        } finally {
            p.getInventory().clearContent();
        }
    }
}
