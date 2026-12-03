package com.rtshop.test;

import com.rtshop.economy.EconomyGuards;
import com.rtshop.shop.EconomyAudit;
import com.rtshop.shop.PricingConfig;
import com.rtshop.shop.ShopData;
import com.rtshop.shop.ShopLoader;
import com.rtshop.shop.ShopServer;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.fml.loading.FMLPaths;

import java.util.List;
import java.util.Locale;

import static com.rtshop.test.SelfTest.check;

/**
 * 3.94.8 자체 점검 (사용자 12-03 08:11 "고대 잔해의 가격도 맞춰주고, 양동이의 보증금은 그대로 해줘. 이러한 문제가 다시는 발생하지 않도록 조합법과 상점가, 판매가 등을 확실하게 점검해줘."):
 * EC-1 — 고대 잔해 = 네더라이트 파편 값, 빈 양동이 보증금 450 G 그대로 (칭호 · 직업 효과 없음), 주민 '물건 → 에메랄드' 개수 하한,
 * 그리고 경제 점검(EconomyAudit)이 돈이 불어나는 길(A 되팔기 · B 사서 만들어 팔기 · C 가공해서 더 받기 · H 주민 거래 · S 판매함)을 하나도 찾지 않는다.
 */
final class Test3948 {
    private Test3948() {
    }

    static void run(MinecraftServer server, ServerLevel level, FakePlayer a) {
        SelfTest.section("3.94.8 (12-03 08:11: EC-1 — ancient debris sells like netherite scrap, the bucket deposit stays, and an economy audit finds every way to make money from nothing)");
        Test389.step("ancient debris", () -> debris(server));
        Test389.step("deposit items", () -> deposit(server));
        Test389.step("villager emerald floor", () -> emeraldFloor(server, level));
        Test389.step("economy audit", () -> audit(server));
        Test389.step("packet sizes", () -> packets(server));
    }

    /** 3.94.8 (DC-7): 가장 큰 상점 창 패킷이 바닐라 한도(서버 → 화면 1 MiB)의 75% 안인가 — 넘으면 그 상점을 여는 사람의 연결이 끊긴다. */
    private static void packets(MinecraftServer server) {
        ShopLoader.Loaded l = ShopServer.reload(server);
        int max = 0;
        String which = "-";
        for (ShopData d : l.shops.values()) {
            io.netty.buffer.ByteBuf raw = io.netty.buffer.Unpooled.buffer();
            try {
                net.minecraft.network.FriendlyByteBuf buf = new net.minecraft.network.FriendlyByteBuf(raw);
                com.rtshop.net.OpenShopPacket.encode(new com.rtshop.net.OpenShopPacket(d), buf);
                if (buf.writerIndex() > max) {
                    max = buf.writerIndex();
                    which = d.id + " (" + d.entries.size() + " items)";
                }
            } finally {
                raw.release();
            }
        }
        check("3.94.8 DC-7 the largest shop window packet stays under 75% of the 1 MiB limit (a bigger one would disconnect whoever opens that shop)",
                max > 0 && max < com.rtshop.net.ShopNet.S2C_LIMIT * 3 / 4, max + " bytes: " + which);
    }

    private static ShopLoader.Price plain(ShopLoader.Loaded l, Item item) {
        return l.prices.get(ShopLoader.key(new ItemStack(item)));
    }

    private static double sell(ShopLoader.Price p) {
        return p == null ? -1 : p.sellUnit >= 0 ? p.sellUnit : p.price * PricingConfig.get().sellRatio;
    }

    private static void debris(MinecraftServer server) {
        ShopLoader.Loaded l = ShopServer.reload(server);
        ShopLoader.Price debris = plain(l, Items.ANCIENT_DEBRIS), scrap = plain(l, Items.NETHERITE_SCRAP);
        check("3.94.8 EC-1 ancient debris sells for what netherite scrap sells for (smelting one into the other no longer pays 2.5 times)",
                debris != null && scrap != null && sell(scrap) > 0 && Math.abs(sell(debris) - sell(scrap)) < 0.01,
                String.format(Locale.ROOT, "debris %.2f (basis %s) scrap %.2f", sell(debris), debris == null ? "-" : debris.basis, sell(scrap)));
    }

    private static ShopData.Entry entry(ShopLoader.Loaded l, String shop, Item item) {
        ShopData d = l.shops.get(shop);
        if (d == null) return null;
        for (ShopData.Entry e : d.entries) {
            if (e.stack.is(item) && ShopLoader.isPlain(e.stack)) return e;
        }
        return null;
    }

    private static void deposit(MinecraftServer server) {
        ShopLoader.Loaded l = ShopServer.reload(server);
        PricingConfig pc = PricingConfig.get();
        check("3.94.8 EC-1 the deposit list (no title or job bonus) holds the three buckets by default",
                pc.noBonusItems.contains("minecraft:bucket") && pc.noBonusItems.contains("minecraft:water_bucket") && pc.noBonusItems.contains("minecraft:milk_bucket"),
                pc.noBonusItems);
        check("3.94.8 EC-1 the empty bucket deposit is still 450 G", Math.abs(sell(plain(l, Items.BUCKET)) - 450) < 1.0e-6, sell(plain(l, Items.BUCKET)));
        ShopData.Entry water = entry(l, "farmer", Items.WATER_BUCKET);
        ShopData.Entry iron = entry(l, "blacksmith", Items.IRON_INGOT);
        ShopData.Entry plainOne = null;
        for (ShopData d : l.shops.values()) {
            for (ShopData.Entry e : d.entries) {
                if (plainOne == null && e.buyable && e.price >= 100 && ShopLoader.isPlain(e.stack) && !ShopServer.noDiscount(l, e.stack)) plainOne = e;
            }
        }
        ShopData.Entry ordinary = plainOne;
        check("3.94.8 EC-1 a water bucket bought with the biggest title discount costs its full price, an ordinary thing gets the discount",
                water != null && ShopServer.discounted(water.stack, water.price, 2.0) == water.price
                        && ordinary != null && ShopServer.discounted(ordinary.stack, ordinary.price, 2.0) < ordinary.price,
                (water == null ? "no water bucket" : water.price + " -> " + ShopServer.discounted(water.stack, water.price, 2.0))
                        + (ordinary == null ? " no ordinary item" : " / " + ShopLoader.itemId(ordinary.stack) + " " + ordinary.price + " -> " + ShopServer.discounted(ordinary.stack, ordinary.price, 2.0)));
        // 고른 것 (09:40) 「그 품목엔 칭호 효과 없음」: 값은 그대로, 본전 품목과 그 재료에만 효과 없음
        ShopLoader.Price beef = plain(l, Items.BEEF), steak = plain(l, Items.COOKED_BEEF);
        check("3.94.8 EC-1 (chosen: no title effects on break-even goods) iron ingots bought for a bucket get no discount, raw beef no discount, steak no sell bonus — and no price moved",
                l.noDiscount.contains("minecraft:iron_ingot") && Math.abs(sell(plain(l, Items.BUCKET)) - 450) < 1.0e-6
                        && (beef == null || steak == null || !beef.buyableSomewhere || (l.noDiscount.contains("minecraft:beef") && l.noSellBonus.contains("minecraft:cooked_beef"))),
                "noDiscount " + l.noDiscount.size() + " " + (l.noDiscount.size() < 40 ? l.noDiscount : "") + " noSellBonus " + l.noSellBonus.size()
                        + (beef == null || steak == null ? "" : String.format(Locale.ROOT, " beef %d steak %.2f", beef.price, sell(steak))));
        check("3.94.8 EC-1 a water bucket sells back for its plain price even with every bonus, an iron ingot gets them",
                water != null && Math.abs(ShopServer.sellUnitWith(l, water, water.sellUnit, 0.5, 0.5, 0.5, 2.0) - water.sellUnit) < 1.0e-9
                        && iron != null && ShopServer.sellUnitWith(l, iron, 75, 0, 0, 0, 2.0) > 75,
                water == null ? "no water bucket" : String.valueOf(ShopServer.sellUnitWith(l, water, water.sellUnit, 0.5, 0.5, 0.5, 2.0)));
    }

    private static void emeraldFloor(MinecraftServer server, ServerLevel level) {
        ShopServer.reload(server);
        MerchantOffer o = new MerchantOffer(new ItemStack(Items.STRING, 20), new ItemStack(Items.EMERALD), 16, 2, 0.05F);
        double emerald = EconomyAudit.emeraldValueNow();
        double string = EconomyAudit.costNow(new ItemStack(Items.STRING));
        int floor = EconomyGuards.emeraldFloor(o);
        boolean buyable = string > 0 && string < Double.MAX_VALUE / 2 && emerald > 0;
        check("3.94.8 EC-1 a 'string -> emerald' trade needs enough string that buying it from a shop costs at least what the emerald sells for",
                buyable ? floor >= 1 && floor * string >= emerald - 1.0e-9 && (floor - 1) * string < emerald : floor == 0,
                String.format(Locale.ROOT, "emerald %.2f string %.2f floor %d", emerald, string, floor));
        Villager v = new Villager(EntityType.VILLAGER, level);
        MerchantOffers offers = new MerchantOffers();
        offers.add(o);
        v.setOffers(offers);
        o.setSpecialPriceDiff(-19);   // 치료한 주민: 실 20 개 → 1 개
        int before = o.getCostA().getCount();
        EconomyGuards.applyEmeraldFloors(v);
        int after = o.getCostA().getCount();
        check("3.94.8 EC-1 a cured villager's 'string -> emerald' trade is raised back to the floor when the trade window opens",
                before == 1 && (floor <= 1 ? after == 1 : after == floor), "before " + before + " after " + after + " floor " + floor);
        double pane = EconomyAudit.costNow(new ItemStack(Items.GLASS_PANE));
        MerchantOffer panes = new MerchantOffer(new ItemStack(Items.GLASS_PANE, 11), new ItemStack(Items.EMERALD), 12, 10, 0.05F);
        int pf = EconomyGuards.emeraldFloor(panes);
        check("3.94.8 EC-1 the floor also counts things you make from shop materials (glass panes cut from bought glass)",
                !(pane > 0 && pane < Double.MAX_VALUE / 2) || pf * pane >= emerald - 1.0e-9,
                String.format(Locale.ROOT, "pane %.3f floor %d emerald %.2f", pane, pf, emerald));
        MerchantOffer wheat = new MerchantOffer(new ItemStack(Items.WHEAT, 20), new ItemStack(Items.EMERALD), 16, 2, 0.05F);
        check("3.94.8 EC-1 a 'wheat -> emerald' trade keeps its discount (wheat costs more in the shop than an emerald sells for)",
                EconomyGuards.emeraldFloor(wheat) <= 1, EconomyGuards.emeraldFloor(wheat));
    }

    private static void audit(MinecraftServer server) throws Exception {
        ShopLoader.Loaded l = ShopServer.reload(server);
        EconomyAudit.Report r = EconomyAudit.run(l, server);
        EconomyAudit.write(FMLPaths.CONFIGDIR.get().resolve("rtshop").resolve("export"), r);
        List<String> bad = r.violationLines();
        SelfTest.info("3.94.8 economy audit: " + bad.size() + " to fix, " + r.allowedCount() + " allowed, " + r.millis + " ms, " + r.counts);
        for (int i = 0; i < Math.min(40, bad.size()); i++) {
            SelfTest.info("  " + bad.get(i));
        }
        check("3.94.8 EC-1 the economy audit finds no way to make money from nothing (buy-resell, buy-craft-sell, process-and-sell-for-more, villagers, selling bin)",
                bad.isEmpty(), bad.size() + " ways: " + String.join(" || ", bad.subList(0, Math.min(8, bad.size()))));
        check("3.94.8 EC-1 the audit looked at the shops and the recipes",
                r.counts.getOrDefault("A 사고팔기 쌍", 0) > 20 && r.counts.getOrDefault("B 사서 만들 수 있는 조합법", 0) > 20
                        && r.counts.getOrDefault("C 값을 아는 재료로 만드는 조합법", 0) > 20, r.counts);
        check("3.94.8 EC-1 the audit tried the villager trades", r.counts.getOrDefault("H 주민 거래 (뽑아 본 것)", 0) > 50, r.counts.get("H 주민 거래 (뽑아 본 것)"));
    }
}
