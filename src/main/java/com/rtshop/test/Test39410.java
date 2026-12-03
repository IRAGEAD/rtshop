package com.rtshop.test;

import com.rtshop.shop.RecipeSolver;
import java.util.List;
import com.rtshop.shop.ShopLoader;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraftforge.common.util.FakePlayer;

/**
 * 3.94.10 자체 점검 (BC-1, 사용자 12-03 12:30 "작업이 완료되면 farmer's delight - Brewin and Chewin 모드를 넣었을 때 문제가 발생하지 않는지 확인해줘."):
 * Brewin' And Chewin' 은 Create 가 있으면 쓰는 조합법(create:emptying — 우유 양동이를 비우면 빈 양동이)을 자기 이름으로 더한다.
 * 이 모드팩은 Create 의 조합법을 막아 그 기계(배수구)를 만들 수 없는데, 값 계산이 이 조합법으로 빈 양동이 원가를 2 G 로 셈해
 * 양동이로 만드는 도구 매입가가 1/3 로, 우유 · 물 양동이가 드는 요리 값이 몇 배로 뛰었다. 막은 모드의 기계 '종류'면 조합법 이름과 상관없이 뺀다.
 * B&C 를 넣은 모드팩 시험과 넣지 않은 시험의 값이 같은지는 CI 가 비교한다 (v5-next60-bc).
 */
final class Test39410 {
    private Test39410() {
    }

    static void run(MinecraftServer server, ServerLevel level, FakePlayer a) {
        SelfTest.section("3.94.10 (12-03 12:30 BC-1: adding Brewin' And Chewin' must not move RT Shop prices)");
        Test389.step("machine routes", Test39410::machineRoutes);
        Test389.step("keg recipes", Test39410::kegRecipes);
        Test389.step("cheese wedges", Test39410::splitPieces);
        Test389.step("keg drinks in the shop", Test39410::kegShop);
    }

    private static com.google.gson.JsonObject json(String s) {
        return com.google.gson.JsonParser.parseString(s).getAsJsonObject();
    }

    /** 3.94.10 (BC-1, 고른 것 「팔 수 있게」): 술통 발효 · 따르기 조합법을 값 계산이 읽는다 (액체 1,000 mB = 가짜 품목 1 개). */
    private static void kegRecipes() {
        RecipeSolver.Config cfg = com.rtshop.shop.PricingConfig.get().solverConfig();
        List<RecipeSolver.Recipe> beer = RecipeSolver.parse("brewinandchewin:fermenting/beer_from_water", json("{\"type\":\"brewinandchewin:fermenting\","
                + "\"basefluid\":{\"count\":1000,\"fluid\":\"minecraft:water\"},\"ingredients\":[{\"item\":\"minecraft:wheat\"},{\"item\":\"minecraft:wheat_seeds\"},"
                + "{\"item\":\"minecraft:brown_mushroom\"}],\"result\":{\"count\":1000,\"fluid\":\"brewinandchewin:beer\"}}"), cfg);
        List<RecipeSolver.Recipe> grog = RecipeSolver.parse("brewinandchewin:fermenting/egg_grog_from_milk", json("{\"type\":\"brewinandchewin:fermenting\","
                + "\"basefluid\":{\"count\":1000,\"fluid\":\"minecraft:milk\"},\"ingredients\":[{\"tag\":\"forge:eggs\"}],\"result\":{\"count\":1000,\"fluid\":\"brewinandchewin:egg_grog\"}}"), cfg);
        List<RecipeSolver.Recipe> mead = RecipeSolver.parse("brewinandchewin:fermenting/mead_from_honey", json("{\"type\":\"brewinandchewin:fermenting\","
                + "\"basefluid\":{\"count\":1000,\"fluid\":\"brewinandchewin:honey\"},\"ingredients\":[{\"item\":\"minecraft:wheat\"}],\"result\":{\"count\":1000,\"fluid\":\"brewinandchewin:mead\"}}"), cfg);
        List<RecipeSolver.Recipe> stout = RecipeSolver.parse("brewinandchewin:fermenting/steel_toe_stout", json("{\"type\":\"brewinandchewin:fermenting\","
                + "\"basefluid\":{\"count\":1000,\"fluid\":\"brewinandchewin:strongroot_ale\"},\"ingredients\":[{\"item\":\"minecraft:iron_ingot\"}],\"result\":{\"count\":1000,\"fluid\":\"brewinandchewin:steel_toe_stout\"}}"), cfg);
        List<RecipeSolver.Recipe> pour = RecipeSolver.parse("brewinandchewin:pouring/beer", json("{\"type\":\"brewinandchewin:keg_pouring\",\"amount\":250,"
                + "\"filling\":true,\"fluid\":\"brewinandchewin:beer\",\"output\":{\"item\":\"brewinandchewin:beer\"},\"strict\":false}"), cfg);
        List<RecipeSolver.Recipe> milk = RecipeSolver.parse("brewinandchewin:pouring/milk_bottle", json("{\"type\":\"brewinandchewin:keg_pouring\",\"amount\":250,"
                + "\"filling\":true,\"fluid\":\"minecraft:milk\",\"output\":{\"item\":\"farmersdelight:milk_bottle\"}}"), cfg);
        List<RecipeSolver.Recipe> wheel = RecipeSolver.parse("brewinandchewin:pouring/unripe_flaxen_cheese_wheel", json("{\"type\":\"brewinandchewin:keg_pouring\",\"amount\":1000,"
                + "\"container\":{\"item\":\"minecraft:honeycomb\"},\"filling\":false,\"fluid\":\"brewinandchewin:flaxen_cheese\",\"output\":{\"item\":\"brewinandchewin:unripe_flaxen_cheese_wheel\"}}"), cfg);
        boolean beerOk = beer.size() == 1 && beer.get(0).outputs.size() == 1 && beer.get(0).outputs.get(0).item.equals(RecipeSolver.FLUID + "brewinandchewin:beer")
                && Math.abs(beer.get(0).outputs.get(0).count - 1) < 1e-9 && beer.get(0).ingredients.size() == 3;   // 물은 공짜
        boolean grogOk = grog.size() == 1 && grog.get(0).ingredients.size() == 2 && grog.get(0).ingredients.get(1).alts.contains("minecraft:milk_bucket");
        boolean meadOk = mead.size() == 1 && mead.get(0).ingredients.size() == 2 && mead.get(0).ingredients.get(1).alts.contains("minecraft:honey_bottle")
                && Math.abs(mead.get(0).ingredients.get(1).count - 4) < 1e-9;
        boolean stoutOk = stout.size() == 1 && stout.get(0).ingredients.size() == 2 && stout.get(0).ingredients.get(1).alts.contains(RecipeSolver.FLUID + "brewinandchewin:strongroot_ale");
        boolean pourOk = pour.size() == 1 && pour.get(0).containerFromOutput && pour.get(0).ingredients.size() == 1
                && pour.get(0).ingredients.get(0).alts.contains(RecipeSolver.FLUID + "brewinandchewin:beer") && Math.abs(pour.get(0).ingredients.get(0).count - 0.25) < 1e-9;
        boolean wheelOk = wheel.size() == 1 && !wheel.get(0).containerFromOutput && wheel.get(0).ingredients.size() == 2;
        SelfTest.check("3.94.10 BC-1 the price calculator reads Brewin' And Chewin' kegs: fermenting (ingredients + base fluid -> 1,000 mB of drink, water is free, milk counts a milk bucket, "
                        + "honey four honey bottles, an older drink its own fluid) and pouring (250 mB + the tankard -> one drink); pouring water, milk or honey back into bottles sets no price",
                beerOk && grogOk && meadOk && stoutOk && pourOk && milk.isEmpty() && wheelOk,
                "beer " + beerOk + " grog " + grogOk + " mead " + meadOk + " stout " + stoutOk + " pour " + pourOk + " milk " + milk.size() + " wheel " + wheelOk);
        // 이미 돌던 서버의 food.json 에 술통 술 규칙(auto)을 한 번만 덧붙인다 (APPENDED food+food_bnc@1)
        int first = -1, again = -1;
        boolean present = false;
        try {
            java.nio.file.Path tmp = java.nio.file.Files.createTempFile("rtshop-food", ".json");
            java.nio.file.Files.writeString(tmp, "{\"auto\":[{\"match\":{\"recipeTypes\":[\"kaleidoscope_tavern:barrel\"]},\"category\":\"drink\"}],\"items\":[]}");
            first = ShopLoader.appendItems(tmp, "food_bnc");
            again = ShopLoader.appendItems(tmp, "food_bnc");
            present = java.nio.file.Files.readString(tmp).contains("brewinandchewin:keg_pouring") && java.nio.file.Files.readString(tmp).contains("kaleidoscope_tavern:barrel");
            java.nio.file.Files.deleteIfExists(tmp);
        } catch (Exception ex) {
            present = false;
        }
        SelfTest.check("3.94.10 BC-1 an existing food merchant file gets the keg-drink rule once (the tavern rule stays), a new one has it already",
                first == 1 && again == 0 && present, "first " + first + " again " + again + " present " + present);
        // 옛 pricing.json 옮기기: 술통 마진 · 수고비 · B&C 꿀이 없으면 더하고, 있으면 그대로
        com.google.gson.JsonObject old = json("{\"margins\":{\"kaleidoscope_tavern:barrel\":0.05},\"labor\":{\"kaleidoscope_tavern:barrel\":20.0},\"fluidCosts\":{\"minecraft:milk\":\"minecraft:milk_bucket*1\"}}");
        com.google.gson.JsonObject mine = json("{\"margins\":{\"brewinandchewin:fermenting\":0.3},\"labor\":{\"brewinandchewin:fermenting\":5.0},\"fluidCosts\":{\"brewinandchewin:honey\":\"minecraft:honey_bottle*2\"}}");
        int added = com.rtshop.shop.PricingConfig.migrateKeg(old), kept = com.rtshop.shop.PricingConfig.migrateKeg(mine);
        com.rtshop.shop.PricingConfig pc = com.rtshop.shop.PricingConfig.get();
        SelfTest.check("3.94.10 BC-1 a keg brew earns what a barrel-aged drink does (5% and 20 G a batch of four), an older pricing.json gets the keg and the honey added once, numbers the operator set stay",
                added == 3 && kept == 0 && Math.abs(old.getAsJsonObject("labor").get("brewinandchewin:fermenting").getAsDouble() - 20.0) < 1e-9
                        && Math.abs(mine.getAsJsonObject("labor").get("brewinandchewin:fermenting").getAsDouble() - 5.0) < 1e-9
                        && Math.abs(pc.margins.getOrDefault("brewinandchewin:fermenting", -1.0) - 0.05) < 1e-9 && Math.abs(pc.labor.getOrDefault("brewinandchewin:fermenting", -1.0) - 20.0) < 1e-9
                        && "minecraft:honey_bottle*4".equals(pc.fluidCosts.get("brewinandchewin:honey")),
                "added " + added + " kept " + kept + " live " + pc.margins.get("brewinandchewin:fermenting") + " / " + pc.labor.get("brewinandchewin:fermenting") + " honey " + pc.fluidCosts.get("brewinandchewin:honey"));
    }

    /** 3.94.10 (BC-1, 고른 것 「한 덩이의 1/4 로」): 자동으로 올린 재료가 상점 물건을 나눈 것이면 사는 값 = 덩이 ÷ 개수. */
    private static void splitPieces() {
        java.util.Map<String, ShopLoader.Price> prices = new java.util.HashMap<>();
        ShopLoader.Price whole = new ShopLoader.Price();
        whole.stack = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.MELON);
        whole.price = 20;
        whole.buyableSomewhere = true;
        ShopLoader.Price piece = new ShopLoader.Price();
        piece.stack = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.MELON_SLICE);
        piece.price = 44;
        piece.autoIngredient = true;
        ShopLoader.Price other = new ShopLoader.Price();
        other.stack = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.PUMPKIN_SEEDS);
        other.price = 44;   // 자동으로 올리지 않은 것은 그대로
        prices.put("whole", whole);
        prices.put("piece", piece);
        prices.put("other", other);
        com.rtshop.shop.RecipeScan.Scan scan = new com.rtshop.shop.RecipeScan.Scan();
        RecipeSolver.Recipe cut = recipe("test:cutting/melon", "farmersdelight:cutting", "minecraft:melon_slice");
        cut.outputs.clear();
        cut.outputs.add(new RecipeSolver.Out("minecraft:melon_slice", 4));
        RecipeSolver.Ing in = new RecipeSolver.Ing();
        in.alts.add("minecraft:melon");
        cut.ingredients.add(in);
        RecipeSolver.Recipe seeds = recipe("test:seeds", "minecraft:crafting_shapeless", "minecraft:pumpkin_seeds");
        seeds.outputs.clear();
        seeds.outputs.add(new RecipeSolver.Out("minecraft:pumpkin_seeds", 4));
        RecipeSolver.Ing pin = new RecipeSolver.Ing();
        pin.alts.add("minecraft:melon");
        seeds.ingredients.add(pin);
        scan.recipes.add(cut);
        scan.recipes.add(seeds);
        List<String> changed = ShopLoader.applySplitPiecesForTest(prices, scan);
        SelfTest.check("3.94.10 BC-1 (chosen: a quarter of the wheel) a cheese wedge listed automatically costs a quarter of the wheel it is cut from (20 G -> 5 G, it was 44 G); things the shops list themselves keep their price",
                piece.price == 5 && other.price == 44 && whole.price == 20 && changed.size() == 1, changed + " piece " + piece.price + " other " + other.price);
    }

    /** 모드팩 + Brewin' And Chewin' 에서만: 술통 술이 식품 상인 「음료·주류」에 오르고, 재료를 모두 사서 빚어 팔아도 한 잔에 0 ~ 60 G 남는다 (술집 술과 비슷). */
    private static void kegShop() {
        String name = "3.94.10 BC-1 (only with Brewin' And Chewin') the keg drinks sell at the food merchant like the tavern's, and brewing them from bought ingredients leaves 0 to 60 G a drink";
        net.minecraft.world.item.Item beer = net.minecraftforge.registries.ForgeRegistries.ITEMS.getValue(new net.minecraft.resources.ResourceLocation("brewinandchewin:beer"));
        ShopLoader.Loaded loaded = com.rtshop.shop.ShopServer.loaded();
        if (beer == null || beer == net.minecraft.world.item.Items.AIR || loaded == null) {
            SelfTest.check(name, true, "(Brewin' And Chewin' not present)");
            return;
        }
        java.util.Map<String, Double> best = new java.util.TreeMap<>();
        for (com.rtshop.shop.ShopData d : loaded.shops.values()) {
            for (com.rtshop.shop.ShopData.Entry e : d.entries) {
                net.minecraft.resources.ResourceLocation rl = net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(e.stack.getItem());
                if (rl == null || !rl.getNamespace().equals("brewinandchewin") || !e.sellable || e.sellUnit <= 0 || e.stack.hasTag()) continue;
                if (!(e.stack.getItem() instanceof net.minecraft.world.item.Item) || !e.stack.isEdible()) continue;
                best.merge(rl.getPath(), e.sellUnit, Math::max);
            }
        }
        java.util.Map<String, ShopLoader.BuyRoute> routes = ShopLoader.buyRoutes(loaded);
        double restaurantNow = 1 + com.rtshop.shop.Restaurant.config().bonus;
        List<String> rows = new java.util.ArrayList<>();
        int drinks = 0;
        double max = -1e9, min = 1e9;
        for (java.util.Map.Entry<String, Double> e : best.entrySet()) {
            ShopLoader.BuyRoute br = routes.get("brewinandchewin:" + e.getKey());
            if (br == null || br.cost() < 0.005 || br.type() == null || !br.type().equals("brewinandchewin:keg_pouring")) continue;
            double gain = e.getValue() / restaurantNow - br.cost();
            drinks++;
            max = Math.max(max, gain);
            min = Math.min(min, gain);
            rows.add(String.format(java.util.Locale.ROOT, "%s %.0f-%.0f=%+.0f", e.getKey(), e.getValue(), br.cost(), gain));
        }
        SelfTest.check(name, drinks >= 8 && min > -1 && max < 60, "drinks " + drinks + " gain " + Math.round(min) + " to " + Math.round(max) + " | " + rows);
    }

    private static RecipeSolver.Recipe recipe(String id, String type, String out) {
        RecipeSolver.Recipe r = new RecipeSolver.Recipe();
        r.id = id;
        r.type = type;
        r.outputs.add(new RecipeSolver.Out(out, 1));
        return r;
    }

    private static void machineRoutes() {
        boolean createBanned = ShopLoader.machineBannedForTest("create:emptying");
        RecipeSolver.Recipe drain = recipe("brewinandchewin:emptying/create/milk_bucket", "create:emptying", "minecraft:bucket");
        RecipeSolver.Recipe keg = recipe("brewinandchewin:fermenting/beer", "brewinandchewin:fermenting", "brewinandchewin:beer");
        RecipeSolver.Recipe vanilla = recipe("minecraft:bucket", "minecraft:crafting_shaped", "minecraft:bucket");
        RecipeSolver.Recipe ownThing = recipe("othermod:milling/flour", "create:milling", "create:wheat_flour");
        SelfTest.check("3.94.10 BC-1 a recipe another mod adds for a machine of a blocked mod (Brewin' And Chewin's create:emptying: milk bucket -> empty bucket) does not set prices, "
                        + "the keg's own recipes and vanilla ones still do, and one that makes the blocked mod's own thing is kept to price it",
                !createBanned || (ShopLoader.foreignBannedRouteForTest(drain) && !ShopLoader.foreignBannedRouteForTest(keg)
                        && !ShopLoader.foreignBannedRouteForTest(vanilla) && !ShopLoader.foreignBannedRouteForTest(ownThing)),
                "create blocked " + createBanned + " · drain " + ShopLoader.foreignBannedRouteForTest(drain) + " · keg " + ShopLoader.foreignBannedRouteForTest(keg)
                        + " · vanilla " + ShopLoader.foreignBannedRouteForTest(vanilla) + " · own " + ShopLoader.foreignBannedRouteForTest(ownThing));
    }
}
