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
 * 12-03: LB-2 칩 환전은 수익 종목에서 뺌 · TW-3 마을 물 · TP-1 · TP-2 마을에 놓기 · IG-1 이글루 도착 · CK-4 · GA-5 · CK-5 음식 · DC-6 접속 기록.
 */
final class Test3947 {
    private Test3947() {
    }

    static void run(MinecraftServer server, ServerLevel level, FakePlayer a) {
        SelfTest.section("3.94.7 (12-02: CP-1 — a crafted thing sells for what its materials sell for, food is left alone; 12-03: LB-2 — changing casino chips is not earnings, TW-3 — anyone may fill a bucket from the town's water)");
        Test389.step("craft cap", () -> cap(server));
        Test389.step("casino chips are not earnings", () -> casino(server, level));
        Test389.step("town water", () -> water(server, level));
        Test389.step("town placing", () -> place(server, level));
        Test389.step("igloo arrival", () -> igloo(server, level));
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
        com.rtshop.rank.Ranks.testFakes = true;   // 시험용 플레이어도 기록에 잡히게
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
                    w1 == 10_000 + 2_700 && e1 == e0 && w2 == w1 + 1_800 && e2 == e0 && w3 > w2 && e3 > e2 && e3 - e2 == w3 - w2
                            && ShopServer.exchangeOnly(exchange, exchange.entries.get(ei)) && !ShopServer.exchangeOnly(smith, smith.entries.get(bi)),
                    "wallet " + w1 + " " + w2 + " " + w3 + " earned " + e0 + " " + e1 + " " + e2 + " " + e3);
        } finally {
            com.rtshop.rank.Ranks.resetForTest(p);
            com.rtshop.rank.Ranks.testFakes = false;
            p.getInventory().clearContent();
        }
    }

    /** FillBucketEvent 를 쏜다: {취소됐나, ALLOW 로 물 양동이를 줬나}. */
    private static boolean[] fill(FakePlayer p, ServerLevel level, net.minecraft.core.BlockPos pos, ItemStack held) {
        p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, held);
        net.minecraft.world.phys.BlockHitResult hit = new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(pos),
                net.minecraft.core.Direction.UP, pos, false);
        net.minecraftforge.event.entity.player.FillBucketEvent ev = new net.minecraftforge.event.entity.player.FillBucketEvent(p, p.getMainHandItem(), level, hit);
        boolean canceled = net.minecraftforge.common.MinecraftForge.EVENT_BUS.post(ev);
        boolean given = !canceled && ev.getResult() == net.minecraftforge.eventbus.api.Event.Result.ALLOW && ev.getFilledBucket() != null
                && ev.getFilledBucket().is(Items.WATER_BUCKET);
        return new boolean[]{canceled, given};
    }

    /** TW-3 (사용자 12-03 01:48): 마을(성 영역)의 물은 누구나 빈 양동이로 긷는다 — 물은 줄지 않고, 붓기 · 용암 · 흐르는 물 · 마을 밖은 그대로. */
    private static void water(MinecraftServer server, ServerLevel level) {
        com.rtshop.land.LandData data = com.rtshop.land.LandData.get(server);
        com.rtshop.land.LandConfig lc = com.rtshop.land.LandConfig.get();
        int before = data.castleInstalled;
        boolean old = lc.castleZoneWater;
        net.minecraft.core.BlockPos pos = new net.minecraft.core.BlockPos(-24360, 70, -5420), lava = pos.east(3), flow = pos.west(3);
        net.minecraft.core.BlockPos out = new net.minecraft.core.BlockPos(-24650, 70, -5400);
        FakePlayer p = Test386.fresh(level, "t3947_water");
        data.castleInstalled = com.rtshop.land.CastlePlots.VERSION;
        try {
            for (net.minecraft.core.BlockPos q : new net.minecraft.core.BlockPos[]{pos, lava, flow, out}) {
                level.setBlock(q.below(), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 2);
            }
            level.setBlock(pos, net.minecraft.world.level.block.Blocks.WATER.defaultBlockState(), 2);
            level.setBlock(lava, net.minecraft.world.level.block.Blocks.LAVA.defaultBlockState(), 2);
            level.setBlock(flow, net.minecraft.world.level.block.Blocks.WATER.defaultBlockState().setValue(net.minecraft.world.level.block.LiquidBlock.LEVEL, 3), 2);
            level.setBlock(out, net.minecraft.world.level.block.Blocks.WATER.defaultBlockState(), 2);
            com.rtshop.land.LandData.Land z = com.rtshop.land.LandManager.guardAt(level, pos);
            boolean zone = z == com.rtshop.land.LandManager.ZONE && com.rtshop.land.LandManager.perms(p, z) == 0
                    && com.rtshop.land.LandEvents.zoneWater(level, pos, z) && !com.rtshop.land.LandEvents.zoneWater(level, lava, z)
                    && !com.rtshop.land.LandEvents.zoneWater(level, flow, z) && !com.rtshop.land.LandEvents.zoneWater(level, out, null)
                    && com.rtshop.land.LandManager.guardAt(level, out) == null;
            boolean[] take = fill(p, level, pos, new ItemStack(Items.BUCKET));
            boolean kept = level.getFluidState(pos).isSource();
            boolean[] pour = fill(p, level, pos.above(), new ItemStack(Items.WATER_BUCKET));
            boolean[] lavaTake = fill(p, level, lava, new ItemStack(Items.BUCKET));
            boolean[] flowTake = fill(p, level, flow, new ItemStack(Items.BUCKET));
            boolean[] outside = fill(p, level, out, new ItemStack(Items.BUCKET));
            // 겨누고 누르는 쪽 (양동이는 블록을 겨누지 않아도 쓰인다): 물 위에서 내려다보며
            p.setPos(pos.getX() + 0.5, pos.getY() + 1.2, pos.getZ() + 0.5);
            p.setXRot(90.0F);
            p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(Items.BUCKET));
            boolean aimOk = net.minecraftforge.common.ForgeHooks.onItemRightClick(p, net.minecraft.world.InteractionHand.MAIN_HAND) == null;
            lc.castleZoneWater = false;
            boolean[] off = fill(p, level, pos, new ItemStack(Items.BUCKET));
            p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(Items.BUCKET));
            boolean aimOff = net.minecraftforge.common.ForgeHooks.onItemRightClick(p, net.minecraft.world.InteractionHand.MAIN_HAND) != null;
            check("3.94.7 TW-3 in the town (castle zone, outside bought land) anyone may fill an empty bucket from a water source: the bucket is filled and the water stays; "
                            + "pouring water, taking lava and flowing water are still refused, outside the town nothing changes, and castleZoneWater false turns it off",
                    zone && !take[0] && take[1] && kept && pour[0] && lavaTake[0] && flowTake[0] && !outside[0] && !outside[1] && aimOk && off[0] && aimOff
                            && com.rtshop.land.LandEvents.waterFilled(new ItemStack(Items.BUCKET)).is(Items.WATER_BUCKET)
                            && com.rtshop.land.LandEvents.waterFilled(new ItemStack(Items.WATER_BUCKET)).isEmpty(),
                    zone + " take" + java.util.Arrays.toString(take) + " kept " + kept + " pour" + java.util.Arrays.toString(pour) + " lava" + java.util.Arrays.toString(lavaTake)
                            + " flow" + java.util.Arrays.toString(flowTake) + " out" + java.util.Arrays.toString(outside) + " aim " + aimOk + " off" + java.util.Arrays.toString(off) + " " + aimOff);
        } finally {
            lc.castleZoneWater = old;
            data.castleInstalled = before;
            for (net.minecraft.core.BlockPos q : new net.minecraft.core.BlockPos[]{pos, lava, flow, out}) {
                level.setBlock(q, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2);
                level.setBlock(q.below(), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2);
            }
            p.getInventory().clearContent();
        }
    }

    private static boolean placeEv(ServerLevel level, FakePlayer p, net.minecraft.core.BlockPos at, net.minecraft.world.level.block.state.BlockState st) {
        net.minecraftforge.common.util.BlockSnapshot snap = net.minecraftforge.common.util.BlockSnapshot.create(level.dimension(), level, at);
        level.setBlock(at, st, 2);
        net.minecraftforge.event.level.BlockEvent.EntityPlaceEvent ev = new net.minecraftforge.event.level.BlockEvent.EntityPlaceEvent(snap,
                net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), p);
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.post(ev);
        if (ev.isCanceled()) level.setBlock(at, snap.getReplacedBlock(), 2);
        return ev.isCanceled();
    }

    private static boolean breakEv(ServerLevel level, FakePlayer p, net.minecraft.core.BlockPos at) {
        net.minecraftforge.event.level.BlockEvent.BreakEvent ev = new net.minecraftforge.event.level.BlockEvent.BreakEvent(level, at, level.getBlockState(at), p);
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.post(ev);
        return ev.isCanceled();
    }

    /** 우클릭이 막혔는가 (이벤트 취소 또는 블록 쓰기 거부). */
    private static boolean clickDenied(FakePlayer p, net.minecraft.core.BlockPos at, ItemStack held) {
        p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, held);
        net.minecraft.world.phys.BlockHitResult hit = new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(at), net.minecraft.core.Direction.UP, at, false);
        var ev = net.minecraftforge.common.ForgeHooks.onRightClickBlock(p, net.minecraft.world.InteractionHand.MAIN_HAND, at, hit);
        return ev.isCanceled() || ev.getUseBlock() == net.minecraftforge.eventbus.api.Event.Result.DENY;
    }

    /**
     * TP-1 · TP-2 (사용자 12-03 02:33 "마을 내에서도 kaleidoscope tavern의 쉐이커나 병 등을 설치하여 이용할 수 있도록" · 02:40 "starcatcher 모드의 tackle box도"):
     * 마을(성 영역)의 빈 칸에 목록의 블록을 놓을 수 있고, 다시 집는 것은 놓은 사람만, 놓은 사람은 보관함이라도 연다. 다른 블록 · 장식 덮어쓰기 · 한 사람당 수는 그대로 막힌다.
     * 바닐라 블록(등불 · 통)을 목록에 잠깐 넣어 기본 시험에서도 돈다.
     */
    private static void place(MinecraftServer server, ServerLevel level) {
        com.rtshop.land.LandData data = com.rtshop.land.LandData.get(server);
        com.rtshop.land.LandConfig lc = com.rtshop.land.LandConfig.get();
        int before = data.castleInstalled;
        List<String> oldList = new ArrayList<>(lc.castleZonePlaceable);
        int oldMax = lc.castleZonePlaceMax;
        net.minecraft.core.BlockPos pos = new net.minecraft.core.BlockPos(-24360, 70, -5426), grass = pos.east(2), stone = pos.west(2), box = pos.south(2), more = pos.north(2);
        net.minecraft.core.BlockPos[] all = {pos, grass, stone, box, more};
        FakePlayer p = Test386.fresh(level, "t3947_place"), q = Test386.fresh(level, "t3947_other");
        com.rtshop.land.ZonePlaced zp = com.rtshop.land.ZonePlaced.get(server);
        data.castleInstalled = com.rtshop.land.CastlePlots.VERSION;
        try {
            // 기본 목록: Tavern 전부 · 태클 박스 (배는 아님). 모드팩에서는 그 블록이 실제로 맞는지까지
            boolean defaults = com.rtshop.land.ZoneUse.match(oldList, new net.minecraft.resources.ResourceLocation("kaleidoscope_tavern:shaker"))
                    && com.rtshop.land.ZoneUse.match(oldList, new net.minecraft.resources.ResourceLocation("kaleidoscope_tavern:empty_bottle"))
                    && com.rtshop.land.ZoneUse.match(oldList, new net.minecraft.resources.ResourceLocation("starcatcher:tackle_box"))
                    && !com.rtshop.land.ZoneUse.match(oldList, new net.minecraft.resources.ResourceLocation("starcatcher:oak_tackle_box_boat"))
                    && !com.rtshop.land.ZoneUse.match(oldList, new net.minecraft.resources.ResourceLocation("minecraft:stone"));
            StringBuilder modInfo = new StringBuilder();
            boolean modsOk = true;
            for (String id : new String[]{"kaleidoscope_tavern:shaker", "kaleidoscope_tavern:empty_bottle", "starcatcher:tackle_box"}) {
                Item it = ForgeRegistries.ITEMS.getValue(new net.minecraft.resources.ResourceLocation(id));
                if (it == null || it == Items.AIR) continue;
                boolean itemOk = com.rtshop.land.LandEvents.zonePlaceItem(new ItemStack(it));
                boolean blockOk = !(it instanceof net.minecraft.world.item.BlockItem bi) || com.rtshop.land.LandEvents.zonePlaceBlock(bi.getBlock().defaultBlockState());
                String blockId = it instanceof net.minecraft.world.item.BlockItem bi2 ? String.valueOf(ForgeRegistries.BLOCKS.getKey(bi2.getBlock())) : "-";
                modInfo.append(' ').append(id).append("→").append(blockId).append(itemOk && blockOk ? " ok" : " NO");
                modsOk &= itemOk && blockOk;
            }
            lc.castleZonePlaceable.clear();
            lc.castleZonePlaceable.add("minecraft:lantern");
            lc.castleZonePlaceable.add("minecraft:barrel");
            lc.castleZonePlaceMax = 48;
            for (net.minecraft.core.BlockPos b : all) {
                level.setBlock(b.below(), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 2);
                level.setBlock(b, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2);
                zp.forget(level, b);
            }
            level.setBlock(grass, net.minecraft.world.level.block.Blocks.GRASS.defaultBlockState(), 2);
            boolean zone = true;
            for (net.minecraft.core.BlockPos b : all) {
                var l = com.rtshop.land.LandManager.guardAt(level, b);
                zone &= l == com.rtshop.land.LandManager.ZONE && com.rtshop.land.LandManager.perms(p, l) == 0 && com.rtshop.land.LandManager.perms(q, l) == 0;
            }
            var lantern = net.minecraft.world.level.block.Blocks.LANTERN.defaultBlockState();
            // 마을 칸을 겨눠도 손에 든 등불은 쓸 수 있다 (놓기), 돌은 그대로 막힌다
            p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(Items.LANTERN));
            var ev1 = net.minecraftforge.common.ForgeHooks.onRightClickBlock(p, net.minecraft.world.InteractionHand.MAIN_HAND, stone.below(),
                    new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(stone.below()), net.minecraft.core.Direction.UP, stone.below(), false));
            boolean lanternItemOk = !ev1.isCanceled() && ev1.getUseItem() != net.minecraftforge.eventbus.api.Event.Result.DENY;
            p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(Items.STONE));
            var ev2 = net.minecraftforge.common.ForgeHooks.onRightClickBlock(p, net.minecraft.world.InteractionHand.MAIN_HAND, stone.below(),
                    new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(stone.below()), net.minecraft.core.Direction.UP, stone.below(), false));
            boolean stoneItemDenied = ev2.isCanceled() || ev2.getUseItem() == net.minecraftforge.eventbus.api.Event.Result.DENY;
            boolean placed = !placeEv(level, p, pos, lantern) && level.getBlockState(pos).is(net.minecraft.world.level.block.Blocks.LANTERN);
            boolean recorded = zp.ownedBy(level, pos, p.getUUID());
            boolean otherBreak = breakEv(level, q, pos);
            boolean ownBreak = !breakEv(level, p, pos) && !zp.ownedBy(level, pos, p.getUUID());
            boolean stoneDenied = placeEv(level, p, stone, net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
            boolean grassDenied = placeEv(level, p, grass, lantern) && level.getBlockState(grass).is(net.minecraft.world.level.block.Blocks.GRASS);
            // 보관함(통 = 태클 박스 자리): 놓은 사람은 열고, 남은 못 연다
            boolean boxPlaced = !placeEv(level, p, box, net.minecraft.world.level.block.Blocks.BARREL.defaultBlockState());
            boolean ownerOpens = !clickDenied(p, box, ItemStack.EMPTY);
            boolean otherBlocked = clickDenied(q, box, ItemStack.EMPTY);
            // 한 사람당 수: 1 이면 두 번째는 막힌다 (통 하나가 이미 있다)
            lc.castleZonePlaceMax = 1;
            boolean capDenied = placeEv(level, p, more, lantern);
            lc.castleZonePlaceMax = 0;
            boolean noCap = !placeEv(level, p, more, lantern);
            breakEv(level, p, more);
            level.setBlock(more, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2);
            // 집은 뒤의 기록은 수를 셀 때 지워진다
            level.setBlock(box, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2);
            boolean pruned = zp.count(server, p.getUUID()) == 0;
            check("3.94.7 TP-1 · TP-2 in the town (castle zone) anyone may place a listed block (default: every Kaleidoscope Tavern block and the Starcatcher tackle box, not its boats) "
                            + "on an empty spot; only the one who placed it (or an OP) can pick it up again, the placer may open it even when it is storage while others may not, "
                            + "other blocks and covering grass or flowers are still refused, and castleZonePlaceMax limits how many one person keeps",
                    defaults && modsOk && zone && lanternItemOk && stoneItemDenied && placed && recorded && otherBreak && ownBreak && stoneDenied && grassDenied
                            && boxPlaced && ownerOpens && otherBlocked && capDenied && noCap && pruned,
                    "defaults " + defaults + " mods" + modInfo + " zone " + zone + " item " + lanternItemOk + "/" + stoneItemDenied + " placed " + placed + " recorded " + recorded
                            + " otherBreak " + otherBreak + " ownBreak " + ownBreak + " stone " + stoneDenied + " grass " + grassDenied + " box " + boxPlaced + "/" + ownerOpens + "/" + otherBlocked
                            + " cap " + capDenied + "/" + noCap + " pruned " + pruned);
        } finally {
            lc.castleZonePlaceable.clear();
            lc.castleZonePlaceable.addAll(oldList);
            lc.castleZonePlaceMax = oldMax;
            data.castleInstalled = before;
            for (net.minecraft.core.BlockPos b : all) {
                level.setBlock(b, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2);
                level.setBlock(b.below(), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2);
                zp.forget(level, b);
            }
            p.getInventory().clearContent();
            q.getInventory().clearContent();
        }
    }

    /**
     * IG-1 (사용자 12-03 02:49 "1장 초반의 이글루 퀘스트가 진행되지 않는 문제" → "이글루에 가도 도착이 안 됨"): 바닐라 생성기로 이글루의 시작 정보를 만들어
     * 월드 생성처럼 청크에 적어 두고, 그 이글루 자리의 땅 위에 선 사람이 「이글루」에 도착한 것으로 쳐지는지 (40칸 떨어지면 아님) 본다.
     */
    private static void igloo(MinecraftServer server, ServerLevel level) {
        var reg = server.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.STRUCTURE);
        net.minecraft.world.level.levelgen.structure.Structure s = reg.get(new net.minecraft.resources.ResourceLocation("minecraft:igloo"));
        if (s == null) {
            check("3.94.7 IG-1 the igloo structure exists", false, "no minecraft:igloo");
            return;
        }
        var gen = level.getChunkSource().getGenerator();
        net.minecraft.world.level.ChunkPos cp = new net.minecraft.world.level.ChunkPos((level.getSharedSpawnPos().getX() >> 4) + 40, (level.getSharedSpawnPos().getZ() >> 4) - 37);
        net.minecraft.world.level.chunk.LevelChunk chunk = level.getChunk(cp.x, cp.z);
        net.minecraft.world.level.levelgen.structure.StructureStart st = null;
        for (int i = 0; i < 8 && (st == null || !st.isValid()); i++) {
            st = s.generate(server.registryAccess(), gen, gen.getBiomeSource(), level.getChunkSource().randomState(), level.getStructureManager(),
                    level.getSeed() + 31L * i, cp, 0, level, b -> true);
        }
        if (st == null || !st.isValid()) {
            check("3.94.7 IG-1 an igloo can be assembled for the test", false, "generate gave nothing");
            return;
        }
        java.util.Map<net.minecraft.world.level.levelgen.structure.Structure, net.minecraft.world.level.levelgen.structure.StructureStart> oldStarts = new java.util.HashMap<>(chunk.getAllStarts());
        // 월드 생성처럼: 시작 정보는 그 청크에, 참조는 범위가 걸치는 모든 청크에 (STRUCTURE_REFERENCES 단계와 같게)
        net.minecraft.world.level.levelgen.structure.BoundingBox box0 = st.getBoundingBox();
        java.util.Map<net.minecraft.world.level.chunk.LevelChunk, java.util.Map<net.minecraft.world.level.levelgen.structure.Structure, it.unimi.dsi.fastutil.longs.LongSet>> oldRefs = new java.util.HashMap<>();
        for (int cx = box0.minX() >> 4; cx <= box0.maxX() >> 4; cx++) {
            for (int cz = box0.minZ() >> 4; cz <= box0.maxZ() >> 4; cz++) {
                net.minecraft.world.level.chunk.LevelChunk c = level.getChunk(cx, cz);
                java.util.Map<net.minecraft.world.level.levelgen.structure.Structure, it.unimi.dsi.fastutil.longs.LongSet> copy = new java.util.HashMap<>();
                c.getAllReferences().forEach((k, v) -> copy.put(k, new it.unimi.dsi.fastutil.longs.LongOpenHashSet(v)));
                oldRefs.put(c, copy);
            }
        }
        FakePlayer p = Test386.fresh(level, "t3947_igloo");
        try {
            chunk.setStartForStructure(s, st);
            for (net.minecraft.world.level.chunk.LevelChunk c : oldRefs.keySet()) c.addReferenceForStructure(s, cp.toLong());
            net.minecraft.world.level.levelgen.structure.BoundingBox bb = st.getBoundingBox();
            int x = (bb.minX() + bb.maxX()) / 2, z = (bb.minZ() + bb.maxZ()) / 2;
            int ground = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, x, z);
            p.setPos(x + 0.5, ground, z + 0.5);
            boolean insideBox = bb.isInside(p.blockPosition());
            boolean at = com.rtshop.quest.QuestManager.atStructure(p, "minecraft:igloo");
            p.setPos(x + 2.5, ground + 30, z + 1.5);
            boolean above = com.rtshop.quest.QuestManager.atStructure(p, "minecraft:igloo");
            p.setPos(x + 40.5, ground, z + 0.5);
            boolean far = !com.rtshop.quest.QuestManager.atStructure(p, "minecraft:igloo");
            SelfTest.info("igloo box " + bb + " pieces " + st.getPieces().size() + ", ground at the igloo y=" + ground + ", box holds a player on the ground: " + insideBox);
            check("3.94.7 IG-1 standing at an igloo counts as arriving there (vanilla keeps the igloo's box at the height-90 placeholder, so the box alone missed players "
                            + "standing in the igloo); 40 blocks away does not count",
                    at && above && far, "at " + at + " above " + above + " far " + far + " box " + bb + " ground " + ground);
        } finally {
            chunk.setAllStarts(oldStarts);
            oldRefs.forEach((c, m) -> c.setAllReferences(m));
        }
    }
}
