package com.rtshop.test;

import com.rtshop.economy.Economy;
import com.rtshop.shop.PricingConfig;
import com.rtshop.shop.Restaurant;
import com.rtshop.shop.ShopData;
import com.rtshop.shop.ShopLoader;
import com.rtshop.shop.ShopServer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 3.94.13 자체 점검.
 * CK-7 (사용자 12-04 11:17 "요리사가 아직도 적자가 나는 것 같은데" · 11:41 "재료를 모두 상인에게서 구매해서 판매할 때 기준으로 이익이 나는 것이 맞아?"):
 * ① 「요리사만 본전」 — 조합대 음식을 요리사가 식당에 팔면 재료를 모두 상인에게서 산 값 (광물로 만드는 황금 사과 · 당근 · 샐러드는 그대로)
 * ② 「제값으로」 — 잔치 한 접시 = 블록 ÷ 접시 수 + 그릇, 실패한 요리 1 G, 애벌레 = 상추.
 * BC-2 (12-04 11:36 "brewin' and chewin' 모드의 음식들이 상인들에게서 구매와 판매가 모두 막혀 있어"): B&C 음식은 모두 상인이 사 준다.
 */
final class Test39413 {
    private Test39413() {
    }

    static void run(MinecraftServer server, ServerLevel level, FakePlayer a) {
        SelfTest.section("3.94.13 (12-04 11:17 · 11:41 CK-7: a cook breaks even on table-crafted food; feast servings, failed dishes and caterpillars at their real price)");
        Test389.step("cook break-even prices", () -> evenPrices(server));
        Test389.step("cook break-even sale", () -> evenSale(server, a));
        Test389.step("cook profit list", Test39413::profitList);
        Test389.step("feast servings and fixed prices", Test39413::fixedPrices);
        Test389.step("pricing.json keys", Test39413::config);
        SelfTest.section("3.94.13 (12-04 11:36 BC-2: every Brewin' And Chewin' food can be sold to the merchants)");
        Test389.step("B&C foods in the shops", () -> bnc(server, a));
    }

    private static ShopLoader.Price price(ShopLoader.Loaded l, Item item) {
        return item == null ? null : l.prices.get(ShopLoader.key(new ItemStack(item)));
    }

    private static Item item(String id) {
        ResourceLocation rl = ResourceLocation.tryParse(id);
        Item it = rl == null ? null : ForgeRegistries.ITEMS.getValue(rl);
        return it == null || it == Items.AIR ? null : it;
    }

    /** 가장 싸게 사는 값 (어느 상점이든), 살 수 없으면 -1. */
    private static double buy(ShopLoader.Loaded l, Item item) {
        double best = -1;
        for (ShopData d : l.shops.values()) {
            for (ShopData.Entry e : d.entries) {
                if (e.buyable && e.price > 0 && e.stack.is(item) && !e.stack.hasTag() && (best < 0 || e.price < best)) best = e.price;
            }
        }
        return best;
    }

    /** 그냥 팔 때 받는 값 (가격표의 매입가), 모르면 -1. */
    private static double sell(ShopLoader.Loaded l, Item item) {
        ShopLoader.Price p = price(l, item);
        if (p == null) return -1;
        return p.sellableSomewhere && p.sellUnit >= 0 ? p.sellUnit : p.price * 0.5;
    }

    private static int index(ShopData d, Item item) {
        for (int i = 0; i < d.entries.size(); i++) {
            if (d.entries.get(i).stack.is(item) && !d.entries.get(i).stack.hasTag()) return i;
        }
        return -1;
    }

    // ------------------------------------------------------------------ ① 요리사 본전

    private static void evenPrices(MinecraftServer server) {
        ShopLoader.Loaded l = ShopServer.loaded();
        ShopData rest = ShopServer.shops().get(Restaurant.ID), food = ShopServer.shops().get("food");
        PricingConfig pc = PricingConfig.get();
        if (rest == null || food == null) {
            SelfTest.check("3.94.13 CK-7 the restaurant and the food merchant exist", false, rest + " " + food);
            return;
        }
        int even = 0;
        List<String> bad = new ArrayList<>();
        for (ShopData.Entry e : rest.entries) {
            double ce = ShopLoader.cookEven(l, e.stack);
            if (!e.cookEven) {
                if (ce > e.sellUnit + 1e-6) bad.add(ShopLoader.itemId(e.stack) + " not marked");
                continue;
            }
            even++;
            int fi = index(food, e.stack.getItem());
            double foodSell = fi < 0 ? -1 : food.entries.get(fi).sellUnit;
            // 식당 매입가 = 본전 값, 식당 판매가는 그보다 비싸고, 식품 상인(누구에게나)은 그대로 재료를 그냥 판 값 (본전보다 낮다)
            if (Math.abs(e.sellUnit - ce) > 1e-6 || e.price <= ce || (fi >= 0 && foodSell >= ce)) {
                bad.add(String.format(Locale.ROOT, "%s rest %.2f/%d even %.2f food %.2f", ShopLoader.itemId(e.stack), e.sellUnit, e.price, ce, foodSell));
            }
        }
        SelfTest.check("3.94.13 CK-7 ① table-crafted food pays a cook at the restaurant what its ingredients cost at the merchants (restaurant price above it, "
                        + "the food merchant still pays what the ingredients sell for)",
                !pc.cookEvenCrafting || (even > 0 && bad.isEmpty()), even + " table foods " + (bad.isEmpty() ? "" : bad.subList(0, Math.min(6, bad.size()))));
        // 케이크로 직접 셈: 우유 양동이 3 (빈 양동이는 되판다) + 설탕 2 + 달걀 1 + 밀 3
        ShopLoader.Price cake = price(l, Items.CAKE);
        double milk = buy(l, Items.MILK_BUCKET), bucket = sell(l, Items.BUCKET), sugar = buy(l, Items.SUGAR), egg = buy(l, Items.EGG), wheat = buy(l, Items.WHEAT);
        if (cake != null && cake.cookEven > 0 && milk > 0 && bucket >= 0 && sugar > 0 && egg > 0 && wheat > 0) {
            double want = 3 * (milk - bucket) + 2 * sugar + egg + 3 * wheat;
            SelfTest.check("3.94.13 CK-7 ① a cake: 3 milk buckets (the empty buckets sold back) + 2 sugar + an egg + 3 wheat bought at the merchants = what a cook gets for it",
                    cake.cookEven <= want + 0.5 && cake.cookEven >= want * 0.75 - 0.5,
                    String.format(Locale.ROOT, "even %.2f want %.2f (milk %.0f bucket %.0f sugar %.0f egg %.0f wheat %.0f) sell %.2f", cake.cookEven, want, milk, bucket, sugar, egg, wheat, cake.sellUnit));
        } else {
            SelfTest.info("3.94.13 CK-7 cake cross-check skipped: cake " + (cake == null ? "null" : cake.cookEven) + " milk " + milk + " sugar " + sugar + " egg " + egg + " wheat " + wheat);
        }
        // 금으로 만드는 음식은 그대로 (사용자 「황금 사과 · 당근 · 샐러드는 그대로」)
        StringBuilder gold = new StringBuilder();
        boolean goldOk = true;
        for (String id : new String[]{"minecraft:golden_apple", "minecraft:golden_carrot", "kaleidoscope_cookery:golden_salad"}) {
            ShopLoader.Price p = price(l, item(id));
            if (p == null || !p.sellableSomewhere) continue;
            goldOk &= p.cookEven <= 0;
            gold.append(id).append(' ').append(p.cookEven).append(ShopLoader.lastCookEvenMineral.contains(id) ? " (mineral)" : "").append("; ");
        }
        SelfTest.check("3.94.13 CK-7 ① food made from gold (golden apple, golden carrot, golden salad) keeps paying what its ingredients sell for, even to a cook",
                goldOk, gold.toString());
        // 칭호 '단골 할인'을 받는 사람은 그만큼 덜 (할인받아 산 재료 값과 같게) · 직업 · 칭호 보너스 없음
        ShopData.Entry any = null;
        for (ShopData.Entry e : rest.entries) {
            if (e.cookEven) {
                any = e;
                break;
            }
        }
        if (any != null) {
            double u = any.sellUnit;
            SelfTest.check("3.94.13 CK-7 ① the break-even price gets no job or title bonus, and a buyer's title discount comes off it (bought 2% cheaper, sold 2% cheaper)",
                    Math.abs(ShopServer.sellUnitWith(l, any, u, 0.2, 0.2, 0.45, 2.0) - u) < 1e-9 && Math.abs(ShopServer.sellUnitWith(l, any, u, 0, 0, 0.45, 2.0, 2.0) - u * 0.98) < 1e-9,
                    ShopLoader.itemId(any.stack) + " " + u);
        }
    }

    private static void evenSale(MinecraftServer server, FakePlayer a) {
        ShopLoader.Loaded l = ShopServer.loaded();
        ShopData rest = ShopServer.shops().get(Restaurant.ID), food = ShopServer.shops().get("food");
        if (rest == null || food == null) return;
        int idx = -1;
        for (int i = 0; i < rest.entries.size(); i++) {
            ShopData.Entry e = rest.entries.get(i);
            if (e.cookEven && e.sellUnit >= 1 && e.stack.getMaxStackSize() >= 4) {
                idx = i;
                break;
            }
        }
        if (idx < 0) {
            SelfTest.check("3.94.13 CK-7 ① a cook sells table-crafted food to the restaurant at the break-even price", !PricingConfig.get().cookEvenCrafting, "no stackable table food");
            return;
        }
        ShopData.Entry dish = rest.entries.get(idx);
        String lifeBefore = com.rtshop.job.Jobs.entry(a).life;
        try {
            com.rtshop.job.Jobs.force(a, com.rtshop.job.JobConfig.LIFE, "cook");
            a.getInventory().clearContent();
            ItemStack give = dish.stack.copy();
            give.setCount(4);
            a.getInventory().add(give);
            Economy.setWallet(a, 0);
            ShopServer.openShop(a, Restaurant.ID, -1);
            long key = rest.variantKey(dish, dish.stack);
            ShopServer.handleTransaction(a, Restaurant.ID, rest.version, idx, true, 4, key);
            long want = ShopData.revenue(dish.sellUnit, 4);
            long got = Economy.wallet(a);
            int fi = index(food, dish.stack.getItem());
            long atFood = fi < 0 ? -1 : ShopData.revenue(ShopServer.sellUnit(a, food.entries.get(fi), food.entries.get(fi).sellUnit), 4);
            SelfTest.check("3.94.13 CK-7 ① a cook selling 4 table-crafted foods to the restaurant gets what their ingredients cost at the merchants (the food merchant pays less)",
                    got == want && want > 0 && (atFood < 0 || atFood < want), ShopLoader.itemId(dish.stack) + " got " + got + " want " + want + " food merchant " + atFood);
        } finally {
            a.getInventory().clearContent();
            com.rtshop.job.Jobs.force(a, com.rtshop.job.JobConfig.LIFE, lifeBefore == null ? "" : lifeBefore);
            Economy.setWallet(a, 0);
        }
    }

    /** 요리사가 재료를 모두 상인에게서 사서 만들어 식당에 팔 때 — 조리 도구 · 화로 · 조합대(본전) · 잔치 한 접시 모두 손해가 없다. */
    private static void profitList() {
        ShopLoader.Loaded l = ShopServer.loaded();
        List<ShopLoader.CookProfit> rows = ShopLoader.cookProfit(l);
        Map<String, int[]> kinds = new LinkedHashMap<>();
        List<String> loss = new ArrayList<>();
        List<String> notEven = new ArrayList<>();
        for (ShopLoader.CookProfit r : rows) {
            int[] c = kinds.computeIfAbsent(r.kind(), k -> new int[2]);
            c[0]++;
            if (r.guarded() && r.gets() + 0.01 < r.cost()) {
                c[1]++;
                loss.add(String.format(Locale.ROOT, "%s %s %.2f<%.2f (%s)", r.kind(), r.item(), r.gets(), r.cost(), r.basis()));
            }
            // 본전: 손해는 위에서 본다. 넘치게 주는 것은 알리기만 (본전 값은 경제 점검과 같은 셈이라, 가장 싼 길보다 조금 높을 수 있다 — 돈이 불어나는 길은 경제 점검이 본다)
            if (r.kind().equals(ShopLoader.KIND_EVEN) && r.cost() > 0 && r.gets() > r.cost() * 1.01 + 0.05) notEven.add(r.item() + " " + r.gets() + "/" + r.cost());
        }
        StringBuilder sum = new StringBuilder();
        kinds.forEach((k, v) -> sum.append(k).append(' ').append(v[0]).append(v[1] > 0 ? " (loss " + v[1] + ")" : "").append("; "));
        for (ShopLoader.CookProfit r : rows) {
            if (r.guarded() && r.gets() + 0.01 < r.cost()) SelfTest.info("3.94.13 CK-7 route " + ShopLoader.cookCostDiag(l, r.item()) + " | stuffed " + ShopLoader.cookCostDiag(l, "kaleidoscope_cookery:stuffed_dough_food"));
        }
        SelfTest.info("3.94.13 CK-7 cook profit: " + sum);
        SelfTest.check("3.94.13 CK-7 (11:41) a cook who buys every ingredient at the merchants and sells to the restaurant never loses: cooking-tool dishes, furnace food (its cheapest route), "
                        + "table-crafted food (break-even) and feast servings",
                !rows.isEmpty() && loss.isEmpty(),
                sum + (loss.isEmpty() ? "" : " LOSS " + loss.subList(0, Math.min(8, loss.size()))) + (notEven.isEmpty() ? "" : " NOT EVEN " + notEven.subList(0, Math.min(5, notEven.size()))));
        List<String> lines = ShopLoader.cookProfitLines(l);
        SelfTest.check("3.94.13 CK-7 /rtshop export writes the list (cook_profit.txt: kind, ingredients bought, what a cook gets, profit)",
                lines.size() >= rows.size() + 3 && lines.get(0).startsWith("# "), lines.size() + " lines for " + rows.size());
    }

    // ------------------------------------------------------------------ ② 제값으로

    private static void fixedPrices() {
        ShopLoader.Loaded l = ShopServer.loaded();
        PricingConfig pc = PricingConfig.get();
        ShopData rest = ShopServer.shops().get(Restaurant.ID);
        // 잔치 한 접시 (Farmer's Delight)
        if (ModList.get().isLoaded("farmersdelight") && pc.feastServingPricing) {
            StringBuilder sb = new StringBuilder();
            boolean ok = true;
            int n = 0;
            for (String id : new String[]{"farmersdelight:roast_chicken", "farmersdelight:honey_glazed_ham", "farmersdelight:shepherds_pie", "farmersdelight:stuffed_pumpkin"}) {
                Item it = item(id);
                ShopLoader.Price p = price(l, it);
                if (p == null || !p.sellableSomewhere) continue;
                n++;
                double[] f = ShopLoader.lastFeastForTest.get(id);
                boolean one = f != null && Math.abs(p.sellUnit - f[3]) < 1e-6 && p.sellUnit < 150 - 1e-6 && !ShopLoader.handCooked(l, p.stack);
                if (one && rest != null) {
                    int ri = index(rest, it);
                    one = ri < 0 || Math.abs(rest.entries.get(ri).sellUnit - (p.cookEven > 0 ? p.cookEven : p.sellUnit)) < 1e-6;
                }
                ok &= one;
                sb.append(id.substring(id.indexOf(':') + 1)).append(' ').append(String.format(Locale.ROOT, "%.2f", p.sellUnit))
                        .append(f == null ? " (not a serving)" : String.format(Locale.ROOT, " = %.2f / %.0f + %.2f", f[0], f[1], f[2])).append(one ? "" : " NO").append("; ");
            }
            SelfTest.check("3.94.13 CK-7 ② a feast serving (roast chicken, honey glazed ham, shepherd's pie, stuffed pumpkin) is worth the feast block divided by its servings plus the bowl, "
                    + "not the 150 G placeholder (one block was worth 660 G as four plates)", ok && n > 0, sb.toString());
        } else {
            SelfTest.check("3.94.13 CK-7 ② feast servings (Farmer's Delight not present)", true, "(skipped)");
        }
        if (ModList.get().isLoaded("kaleidoscope_cookery")) {
            ShopLoader.Price dark = price(l, item("kaleidoscope_cookery:dark_cuisine")), stir = price(l, item("kaleidoscope_cookery:suspicious_stir_fry"));
            ShopLoader.Price cat = price(l, item("kaleidoscope_cookery:caterpillar")), lettuce = price(l, item("kaleidoscope_cookery:lettuce"));
            ShopLoader.Price fried = price(l, item("kaleidoscope_cookery:fried_caterpillar"));
            boolean failOk = (dark == null || Math.abs(dark.sellUnit - 1) < 1e-9) && (stir == null || Math.abs(stir.sellUnit - 1) < 1e-9) && (dark != null || stir != null);
            double ls = lettuce == null ? -1 : lettuce.sellUnit >= 0 ? lettuce.sellUnit : lettuce.price * 0.5;
            boolean catOk = cat == null || lettuce == null || Math.abs(cat.sellUnit - ls) < 1e-6;
            boolean friedOk = fried == null || fried.cost < 0 || fried.cost < 250;
            SelfTest.check("3.94.13 CK-7 ② a failed dish (dark cuisine, suspicious stir-fry) sells for 1 G, a caterpillar for what a lettuce does (it falls from lettuce), "
                            + "and a dish made with caterpillars is priced from that (fried caterpillars were 1,090 G)",
                    failOk && catOk && friedOk, String.format(Locale.ROOT, "dark %s stir %s caterpillar %s lettuce %.2f fried cost %s",
                            dark == null ? "-" : dark.sellUnit, stir == null ? "-" : stir.sellUnit, cat == null ? "-" : cat.sellUnit, ls, fried == null ? "-" : fried.cost));
        } else {
            SelfTest.check("3.94.13 CK-7 ② failed dishes and caterpillars (Kaleidoscope Cookery not present)", true, "(skipped)");
        }
    }

    private static void config() {
        com.google.gson.JsonObject old = com.google.gson.JsonParser.parseString("{\"version\":7,\"cookEvenCrafting\":false,\"priceSameAs\":{\"a:b\":\"c:d\"}}").getAsJsonObject();
        PricingConfig.writeCk7(old, new PricingConfig());
        PricingConfig pc = PricingConfig.get();
        SelfTest.check("3.94.13 CK-7 pricing.json (8th edition) gets cookEvenCrafting, priceSameAs (caterpillar = lettuce), failedDishes, feastServingPricing and feastServings "
                        + "added once — values the server wrote stay",
                !old.get("cookEvenCrafting").getAsBoolean() && old.getAsJsonObject("priceSameAs").has("a:b") && old.getAsJsonObject("priceSameAs").size() == 1
                        && old.has("failedDishes") && old.has("feastServingPricing") && old.getAsJsonObject("feastServings").has("brewinandchewin:fiery_fondue_pot")
                        && PricingConfig.FILE_VERSION >= 8 && "kaleidoscope_cookery:lettuce".equals(pc.priceSameAs.get("kaleidoscope_cookery:caterpillar"))
                        && pc.failedDishes.contains("kaleidoscope_cookery:dark_cuisine") && pc.feastServings.containsKey("brewinandchewin:fiery_fondue_pot"),
                old.toString());
    }

    // ------------------------------------------------------------------ BC-2

    private static void bnc(MinecraftServer server, FakePlayer a) {
        String name = "3.94.13 BC-2 every Brewin' And Chewin' food (drinks, keg-fermented kimchi · jerky · pickles · kippers · fudge, pot dishes, pizza and quiche slices, "
                + "the sandwich, fondue) is bought by a merchant — selling one actually pays; cheese is sold as an ingredient";
        if (!ModList.get().isLoaded("brewinandchewin")) {
            SelfTest.check(name, true, "(Brewin' And Chewin' not present)");
            return;
        }
        ShopLoader.Loaded l = ShopServer.loaded();
        List<String> missing = new ArrayList<>(), failed = new ArrayList<>();
        int sold = 0, foods = 0;
        try {
            for (Item it : ForgeRegistries.ITEMS) {
                ResourceLocation rl = ForgeRegistries.ITEMS.getKey(it);
                if (rl == null || !rl.getNamespace().equals("brewinandchewin") || !it.isEdible()) continue;
                foods++;
                ItemStack one = new ItemStack(it);
                ShopData at = null;
                int idx = -1;
                double best = 0;
                for (ShopData d : l.shops.values()) {
                    if (Restaurant.is(d)) continue;   // 식당은 요리사만 — 누구나 파는 상인으로 본다
                    int i = d.findSellEntry(one);
                    if (i < 0 || !d.entries.get(i).sellable || d.entries.get(i).sellUnit <= 0) continue;
                    if (d.entries.get(i).sellUnit > best) {
                        best = d.entries.get(i).sellUnit;
                        at = d;
                        idx = i;
                    }
                }
                if (at == null) {
                    missing.add(rl.getPath());
                    continue;
                }
                a.getInventory().clearContent();
                a.getInventory().add(one.copy());
                Economy.setWallet(a, 0);
                ShopServer.openShop(a, at.id, -1);
                ShopServer.handleTransaction(a, at.id, at.version, idx, true, 1, at.variantKey(at.entries.get(idx), one));
                if (Economy.wallet(a) > 0 && a.getInventory().countItem(it) == 0) sold++;
                else failed.add(rl.getPath() + "@" + at.id + " " + Economy.wallet(a));
            }
        } finally {
            a.getInventory().clearContent();
            Economy.setWallet(a, 0);
        }
        ShopData food = ShopServer.shops().get("food");
        Item wheel = item("brewinandchewin:flaxen_cheese_wheel"), wedge = item("brewinandchewin:flaxen_cheese_wedge");
        boolean cheese = food != null && ((wheel != null && index(food, wheel) >= 0 && food.entries.get(index(food, wheel)).buyable)
                || (wedge != null && index(food, wedge) >= 0 && food.entries.get(index(food, wedge)).buyable));
        double[] fondue = ShopLoader.lastFeastForTest.get("brewinandchewin:fiery_fondue");
        SelfTest.check(name, foods > 0 && missing.isEmpty() && failed.isEmpty() && cheese && (fondue != null || !PricingConfig.get().feastServingPricing),
                foods + " foods, sold " + sold + (missing.isEmpty() ? "" : " NOT LISTED " + missing) + (failed.isEmpty() ? "" : " NOT SOLD " + failed)
                        + " cheese " + cheese + " fondue " + (fondue == null ? "-" : String.format(Locale.ROOT, "%.2f/%.0f+%.2f=%.2f", fondue[0], fondue[1], fondue[2], fondue[3])));
    }
}
