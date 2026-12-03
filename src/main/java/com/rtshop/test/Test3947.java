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
        Test389.step("mod food values", () -> modFood(server, level));
        Test389.step("cook prices", () -> cookPrices(server));
        Test389.step("connection diary", () -> netDiary(server, level));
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
            // 3.94.8 (EC-1): 상점 값의 절반에 사는 기본 재료(화살 · 염료 · 폭죽)도 이제 내린다 — basis 가 비어 있어도 된다
            // 3.94.8: 기준 광물도 광물이 아닌 재료로 만드는 길로는 내린다 (숯 ← 음식을 태운 숯 덩이) — 주괴 · 다이아 · 석탄 · 네더라이트는 아래에서 따로 본다
            if (p == null || it.isEdible() || p.dynamicFood || p.fixedSell || e.getValue()[1] > e.getValue()[0] || e.getValue()[1] <= 0) wrong.add(e.getKey());
        }
        check("3.94.7 CP-1 only non-food items were lowered: no hand-written sell price, no reference mineral (ingots, diamonds, coal), "
                        + "not cinnabar (its sell price was decided; 3.94.8 EC-1 lowers other base materials bought at half price — arrows, dyes); none was raised or set to nothing",
                wrong.isEmpty() && !ShopLoader.lastCraftCapForTest.containsKey("minecraft:diamond") && !ShopLoader.lastCraftCapForTest.containsKey("minecraft:coal")
                        && !ShopLoader.lastCraftCapForTest.containsKey("minecraft:iron_ingot") && !ShopLoader.lastCraftCapForTest.containsKey("minecraft:gold_ingot")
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
            // 3.94.9: 시험 세계의 씨앗이 돌 때마다 달라, 물 위에 다른 모드의 지형 · 건물 블록이 생기면 눈길이 그 블록에 막혔다 → 위 다섯 칸을 비운다
            for (int dy = 1; dy <= 5; dy++) level.setBlock(pos.above(dy), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2);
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

    private static float satOf(net.minecraft.world.food.FoodProperties f) {
        return f.getNutrition() * f.getSaturationModifier() * 2F;
    }

    /**
     * CK-4 (사용자 12-03 01:53 · 01:57 → 고른 것 「30% 낮춤」): Farmer's Delight · Kaleidoscope Cookery 음식은 허기 칸 · 포만감이 원래의 70%,
     * 요리사 표식 +15% 는 그 위에, 양산 음식은 양산 규칙만 (겹쳐 줄이지 않음), 값을 매기는 쪽(먹는 이 없음)은 원래 값. 화면 쪽으로 가는 패킷도 같은 값을 싣는다.
     */
    private static void modFood(MinecraftServer server, ServerLevel level) {
        com.rtshop.rules.FoodRules.Config fresh = com.rtshop.rules.FoodRules.fresh();
        boolean defaults = Math.abs(fresh.modFactor - 0.7) < 1e-9 && Math.abs(fresh.modSaturationFactor - 0.7) < 1e-9
                && fresh.modFoods.contains("farmersdelight") && fresh.modFoods.contains("kaleidoscope_cookery") && fresh.version == 5
                && Math.abs(fresh.chefBonus - 0.15) < 1e-9;
        FakePlayer p = Test386.fresh(level, "t3947_food");
        String lifeWas = com.rtshop.job.Jobs.entry(p).life;
        StringBuilder sb = new StringBuilder();
        boolean ok = true;
        try {
            com.rtshop.job.Jobs.force(p, "life", "");
            // 기본 시험에서도: 바닐라(minecraft)를 잠깐 모드 음식으로 — 스테이크는 70% · 70%, 빵(양산 음식)은 양산 규칙만
            com.rtshop.rules.FoodRules.Config c = com.rtshop.rules.FoodRules.fresh();
            c.modFoods.clear();
            c.modFoods.add("minecraft");
            com.rtshop.rules.FoodRules.setForTest(c);
            for (Item it : new Item[]{Items.COOKED_BEEF, Items.BREAD}) {
                net.minecraft.world.food.FoodProperties base = it.getFoodProperties();
                net.minecraft.world.food.FoodProperties now = com.rtshop.rules.FoodScale.scale(it, new ItemStack(it), p, base);
                boolean staple = it == Items.BREAD;
                int wantN = (int) Math.max(1, Math.round(base.getNutrition() * 0.7));
                float wantS = satOf(base) * (staple ? 0.5F : 0.7F);
                ok &= now.getNutrition() == wantN && Math.abs(satOf(now) - wantS) < 0.01F;
                sb.append(ForgeRegistries.ITEMS.getKey(it).getPath()).append(' ').append(base.getNutrition()).append('/').append(satOf(base)).append("→")
                        .append(now.getNutrition()).append('/').append(String.format(java.util.Locale.ROOT, "%.2f", satOf(now))).append("; ");
            }
            // 요리사가 만든 스테이크: 70% 위에 +15%
            ItemStack chef = new ItemStack(Items.COOKED_BEEF);
            com.rtshop.job.CookMade.mark(chef, "t");
            net.minecraft.world.food.FoodProperties cf = com.rtshop.rules.FoodScale.scale(Items.COOKED_BEEF, chef, p, Items.COOKED_BEEF.getFoodProperties());
            int n70 = (int) Math.max(1, Math.round(8 * 0.7));
            boolean chefOk = !com.rtshop.job.CookMade.is(chef) || cf.getNutrition() == n70 + (int) Math.max(1, Math.round(n70 * 0.15));
            sb.append("chef steak ").append(cf.getNutrition()).append("; ");
            // 값을 매기는 쪽(먹는 이 없음)은 원래 값
            boolean priceSide = new ItemStack(Items.COOKED_BEEF).getFoodProperties(null).getNutrition() == 8;
            com.rtshop.rules.FoodRules.setForTest(com.rtshop.rules.FoodRules.fresh());
            // 모드팩: 실제 두 모드의 음식
            int modChecked = 0;
            for (net.minecraft.resources.ResourceLocation id : ForgeRegistries.ITEMS.getKeys()) {
                if (modChecked >= 6) break;
                if (!id.getNamespace().equals("farmersdelight") && !id.getNamespace().equals("kaleidoscope_cookery")) continue;
                Item it = ForgeRegistries.ITEMS.getValue(id);
                net.minecraft.world.food.FoodProperties base = it == null ? null : it.getFoodProperties();
                if (base == null || base.getNutrition() < 2) continue;
                net.minecraft.world.food.FoodProperties now = com.rtshop.rules.FoodScale.scale(it, new ItemStack(it), p, base);
                int wantN = (int) Math.max(1, Math.round(base.getNutrition() * 0.7));
                boolean one = now.getNutrition() == wantN && Math.abs(satOf(now) - satOf(base) * 0.7F) < 0.01F;
                ok &= one;
                modChecked++;
                // 실제로 먹는 길: mixin 이 닿으면 줄어 있고, 그 모드가 음식 값 메서드를 스스로 덮었으면 원래 값 (먹은 뒤 FoodRules.onEat 가 덜어 냄)
                net.minecraft.world.food.FoodProperties real = new ItemStack(it).getFoodProperties(p);
                String path = real == null ? "none" : real.getNutrition() == wantN ? "mixin" : real.getNutrition() == base.getNutrition() ? "after-eating" : "other " + real.getNutrition();
                ok &= real != null && !path.startsWith("other");
                sb.append(id).append(' ').append(base.getNutrition()).append("→").append(now.getNutrition()).append(' ').append(path).append(one ? "" : " NO").append("; ");
            }
            // 화면 쪽으로 가는 패킷: 쓰고 읽고 다시 쓰면 같은 바이트
            com.rtshop.net.JobSyncPacket pk = new com.rtshop.net.JobSyncPacket(1.0, "a", List.of("x"), "b", List.of(), false, 0.2, true, 0.7, List.of("minecraft:bread"), false, 0.6, 1.3, 0.6)
                    .chef(true, 0.15, 1.5).saturation(0.5).modFood(0.7, 0.7, List.of("farmersdelight", "kaleidoscope_cookery"));
            net.minecraft.network.FriendlyByteBuf b1 = new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
            com.rtshop.net.JobSyncPacket.encode(pk, b1);
            byte[] one = new byte[b1.readableBytes()];
            b1.getBytes(0, one);
            com.rtshop.net.JobSyncPacket back = com.rtshop.net.JobSyncPacket.decode(b1);
            boolean consumed = b1.readableBytes() == 0;
            net.minecraft.network.FriendlyByteBuf b2 = new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
            com.rtshop.net.JobSyncPacket.encode(back, b2);
            byte[] two = new byte[b2.readableBytes()];
            b2.getBytes(0, two);
            boolean packet = consumed && java.util.Arrays.equals(one, two);
            check("3.94.7 CK-4 Farmer's Delight and Kaleidoscope Cookery food fills 70% of its hunger and 70% of its saturation (a cook-made dish still adds +15% on top), "
                            + "mass-produced staples keep only their own rule, pricing still sees the original values, and the client gets the same rule",
                    defaults && ok && chefOk && priceSide && packet && (modChecked > 0 || !net.minecraftforge.fml.ModList.get().isLoaded("farmersdelight")),
                    "defaults " + defaults + " " + sb + "chef " + chefOk + " price " + priceSide + " packet " + packet + " (" + one.length + " bytes) mod items " + modChecked);
        } finally {
            com.rtshop.rules.FoodRules.reload();
            com.rtshop.job.Jobs.force(p, "life", lifeWas == null ? "" : lifeWas);
        }
    }

    private static com.rtshop.shop.RecipeSolver.Recipe rec(String id, String type, String out, double n, Object... ings) {
        com.rtshop.shop.RecipeSolver.Recipe r = new com.rtshop.shop.RecipeSolver.Recipe();
        r.id = id;
        r.type = type;
        r.outputs.add(new com.rtshop.shop.RecipeSolver.Out(out, n));
        for (int i = 0; i + 1 < ings.length; i += 2) {
            com.rtshop.shop.RecipeSolver.Ing g = new com.rtshop.shop.RecipeSolver.Ing();
            g.alts.add((String) ings[i]);
            g.count = ((Number) ings[i + 1]).doubleValue();
            r.ingredients.add(g);
        }
        return r;
    }

    private static double sellOf(ShopLoader.Loaded l, Item item) {
        ShopLoader.Price p = plain(l, item);
        if (p == null) return -1;
        return p.sellableSomewhere && p.sellUnit >= 0 ? p.sellUnit : p.price * 0.5;
    }

    /**
     * CK-5 (사용자 12-03 02:39 → 고른 것 「보통 재료 기준」 · 「+35% · 상한 100 · 식당 +10%」) · GA-5 (02:03 → 「조합대로 만드는 음식 전부」):
     * ① 음식 조합법의 재료 칸은 상점에서 바로 사는 후보가 있으면 그 가운데서만 (가짜 조합법: 소고기 80 → 도마 → 내장 3개, 스튜 = 고기 태그 + 당근 20 → 100, 끄면 46.67)
     * ② 요리사 +35% · 한 개 상한 100 G · 식당 +10%, 옛 기본값 파일은 옮김 ③ 황금 사과 · 황금 당근은 재료를 그냥 판 값의 합 ④ (모드팩) 소고기 스튜는 소고기를 그대로 넣는 값으로.
     */
    private static void cookPrices(MinecraftServer server) {
        // ① 보통 재료 기준 (가짜 조합법이라 기본 시험에서도 돈다)
        com.rtshop.shop.RecipeSolver.Env env = new com.rtshop.shop.RecipeSolver.Env() {
            public java.util.Collection<String> tagItems(String tag) {
                return tag.equals("t3947:meats") ? List.of("minecraft:beef", "t3947:offal") : List.of();
            }

            public String remainder(String item) {
                return null;
            }

            public boolean exists(String item) {
                return true;
            }

            public double estimate(String item) {
                return 1;
            }
        };
        com.rtshop.shop.RecipeSolver.Recipe chop = rec("t3947:chop", "kaleidoscope_cookery:chopping_board", "t3947:offal", 3, "minecraft:beef", 1);
        com.rtshop.shop.RecipeSolver.Recipe stew = rec("t3947:stew", "farmersdelight:cooking", "minecraft:rabbit_stew", 1, "#t3947:meats", 1, "minecraft:carrot", 1);
        java.util.Map<String, Double> sup = new java.util.HashMap<>(java.util.Map.of("minecraft:beef", 80.0, "minecraft:carrot", 20.0));
        com.rtshop.shop.RecipeSolver.Config cfg = new com.rtshop.shop.RecipeSolver.Config();
        Object[] was = com.rtshop.shop.RecipeSolver.typicalForTest();
        double on, off;
        try {
            com.rtshop.shop.RecipeSolver.setTypical(id -> id.equals("minecraft:rabbit_stew"), java.util.Set.of("minecraft:beef", "minecraft:carrot"));
            // 요리의 하한은 손질한 재료를 직접 손질하는 값으로 센다 (purchaseCostsMin — 가장 싼 길이 여기서 나왔다)
            on = com.rtshop.shop.RecipeSolver.purchaseCostsMin(sup, List.of(chop, stew), env, cfg, id -> true).getOrDefault("minecraft:rabbit_stew", -1.0);
            com.rtshop.shop.RecipeSolver.setTypical(null, java.util.Set.of());
            off = com.rtshop.shop.RecipeSolver.purchaseCostsMin(sup, List.of(chop, stew), env, cfg, id -> true).getOrDefault("minecraft:rabbit_stew", -1.0);
        } finally {
            com.rtshop.shop.RecipeSolver.restoreTypicalForTest(was);
        }
        PricingConfig pc = PricingConfig.get();
        check("3.94.7 CK-5 a dish is costed with the usual ingredients: when a recipe slot can take something the shops sell, only those count "
                        + "(stew with beef 80 + carrot 20 = 100, not 46.67 through chopping the beef into three), and it is on by default",
                Math.abs(on - 100) < 1e-6 && Math.abs(off - (80.0 / 3 + 20)) < 1e-6 && pc.typicalIngredients && was[0] != null,
                "on " + on + " off " + off + " typical " + pc.typicalIngredients + " active " + (was[0] != null));
        // ② 요리사 몫
        com.rtshop.job.JobConfig jc = com.rtshop.job.JobConfig.get();
        double dishSell = jc.job("cook").param("dishSell", 0);
        com.rtshop.shop.Restaurant.Config rc = com.rtshop.shop.Restaurant.config();
        com.google.gson.JsonObject oldJobs = jc.toJson();
        for (com.google.gson.JsonElement je : oldJobs.getAsJsonArray("jobs")) {
            com.google.gson.JsonObject jo = je.getAsJsonObject();
            if (jo.get("id").getAsString().equals("cook")) jo.getAsJsonObject("params").addProperty("dishSell", 0.20);
        }
        com.rtshop.job.JobConfig up = com.rtshop.job.JobConfig.fromJson(oldJobs);
        int moved = up.upgradeParams(3);
        for (com.google.gson.JsonElement je : oldJobs.getAsJsonArray("jobs")) {
            com.google.gson.JsonObject jo = je.getAsJsonObject();
            if (jo.get("id").getAsString().equals("cook")) jo.getAsJsonObject("params").addProperty("dishSell", 0.25);
        }
        com.rtshop.job.JobConfig edited = com.rtshop.job.JobConfig.fromJson(oldJobs);
        edited.upgradeParams(3);
        // 옛 pricing.json · restaurant.json (옛 기본값) 을 읽으면 새 값으로 — 진짜 파일을 잠깐 바꿨다가 되돌린다
        Path dir = FMLPaths.CONFIGDIR.get().resolve("rtshop");
        Path pj = dir.resolve("pricing.json"), rj = dir.resolve("restaurant.json");
        double movedCap = -1, movedBonus = -1;
        boolean wroteKeys = false;
        String keepP = null, keepR = null;
        try {
            keepP = Files.exists(pj) ? Files.readString(pj, StandardCharsets.UTF_8) : null;
            keepR = Files.exists(rj) ? Files.readString(rj, StandardCharsets.UTF_8) : null;
            if (keepP != null && keepR != null) {
                com.google.gson.JsonObject po = com.google.gson.JsonParser.parseString(keepP).getAsJsonObject();
                po.addProperty("version", 4);
                po.addProperty("dishBonusCap", 50.0);
                po.remove("instantSellCap");
                po.remove("typicalIngredients");
                Files.writeString(pj, po.toString(), StandardCharsets.UTF_8);
                movedCap = PricingConfig.reload().dishBonusCap;
                String after = Files.readString(pj, StandardCharsets.UTF_8);
                wroteKeys = after.contains("instantSellCap") && after.contains("typicalIngredients");
                com.google.gson.JsonObject ro = com.google.gson.JsonParser.parseString(keepR).getAsJsonObject();
                ro.addProperty("configVersion", 3);
                ro.addProperty("bonus", 0.05);
                Files.writeString(rj, ro.toString(), StandardCharsets.UTF_8);
                movedBonus = com.rtshop.shop.Restaurant.reloadConfig().bonus;
            }
        } catch (Throwable t) {
            SelfTest.info("cook prices: config move check failed: " + t);
        } finally {
            try {
                if (keepP != null) Files.writeString(pj, keepP, StandardCharsets.UTF_8);
                if (keepR != null) Files.writeString(rj, keepR, StandardCharsets.UTF_8);
            } catch (Throwable ignored) {
            }
            PricingConfig.reload();
            com.rtshop.shop.Restaurant.reloadConfig();
        }
        pc = PricingConfig.get();
        check("3.94.7 CK-5 the cook sells hand-cooked dishes for +45% (3.94.8 CK-6, was 35%; at most 100 G an item) and the restaurant adds 10%; older files with the old defaults "
                        + "(20%, 50 G, 5%) move to the new numbers, a value the server changed stays",
                Math.abs(dishSell - 0.45) < 1e-9 && Math.abs(pc.dishBonusCap - 100) < 1e-9 && Math.abs(com.rtshop.shop.Restaurant.config().bonus - 0.10) < 1e-9
                        && moved >= 1 && Math.abs(up.job("cook").param("dishSell", 0) - 0.45) < 1e-9 && Math.abs(edited.job("cook").param("dishSell", 0) - 0.25) < 1e-9
                        && Math.abs(movedCap - 100) < 1e-9 && wroteKeys && Math.abs(movedBonus - 0.10) < 1e-9
                        && Math.abs(ShopServer.dishBonus(400, 0.35) - 100) < 1e-9 && Math.abs(ShopServer.dishBonus(100, 0.35) - 35) < 1e-9,
                "dishSell " + dishSell + " cap " + pc.dishBonusCap + " restaurant " + com.rtshop.shop.Restaurant.config().bonus + " moved " + moved + "/" + up.job("cook").param("dishSell", 0)
                        + " edited " + edited.job("cook").param("dishSell", 0) + " file cap " + movedCap + " keys " + wroteKeys + " file bonus " + movedBonus);
        // ③ 조합대 음식: 재료를 그냥 판 값의 합
        ShopLoader.Loaded l = ShopServer.loaded();
        StringBuilder sb = new StringBuilder();
        boolean ga = pc.instantSellCap;
        Object[][] cases = {{Items.GOLDEN_APPLE, Items.GOLD_INGOT, 8, Items.APPLE}, {Items.GOLDEN_CARROT, Items.GOLD_NUGGET, 8, Items.CARROT}};
        int seen = 0;
        for (Object[] c : cases) {
            ShopLoader.Price p = plain(l, (Item) c[0]);
            double a = sellOf(l, (Item) c[1]), b = sellOf(l, (Item) c[3]);
            if (p == null || !p.sellableSomewhere || a < 0 || b < 0) continue;
            seen++;
            double want = a * ((Integer) c[2]) + b;
            boolean one = p.sellUnit <= want + 0.5 && p.instant && (p.explicitPrice || p.price <= Math.ceil(want * Math.max(pc.foodBuyMultiplier, 2.0)) + 2)
                    && !ShopLoader.handCooked(l, p.stack);
            ga &= one;
            sb.append(ForgeRegistries.ITEMS.getKey((Item) c[0]).getPath()).append(" sell ").append(Math.round(p.sellUnit * 10) / 10.0).append(" (materials ")
                    .append(Math.round(want * 10) / 10.0).append(") price ").append(p.price).append(one ? "" : " NO").append("; ");
        }
        ShopLoader.Price apple = plain(l, Items.GOLDEN_APPLE);
        boolean listed = apple == null || ShopLoader.lastInstantCapForTest.containsKey("minecraft:golden_apple") || apple.sellUnit <= sellOf(l, Items.GOLD_INGOT) * 8 + sellOf(l, Items.APPLE) + 0.5;
        check("3.94.7 GA-5 food crafted at a table (golden apple, golden carrot) is bought back for what its ingredients sell for, and its shop price follows (twice that); "
                        + "no cook bonus on it",
                ga && seen > 0 && listed, sb + "capped " + ShopLoader.lastInstantCapForTest.size());
        // ④ 모드팩: 소고기 스튜는 소고기를 그대로 넣는 값으로 (Kaleidoscope 의 내장 길 대신)
        Item stewItem = ForgeRegistries.ITEMS.getValue(new net.minecraft.resources.ResourceLocation("farmersdelight:beef_stew"));
        if (stewItem != null && stewItem != Items.AIR) {
            ShopLoader.Price ps = plain(l, stewItem), beef = plain(l, Items.BEEF), carrot = plain(l, Items.CARROT), potato = plain(l, Items.POTATO);
            double whole = beef == null || carrot == null || potato == null ? -1 : beef.price + carrot.price + potato.price;
            boolean ok = ps != null && whole > 0 && ps.purchaseNeed >= whole * 0.99 && ps.sellUnit + 0.01 >= ps.purchaseNeed * (1 + pc.handCookedMargin);
            check("3.94.7 CK-5 (pack) beef stew is costed with a whole beef (beef + carrot + potato from the shops), not with offal from chopping the beef",
                    ok, ps == null ? "no price" : "need " + ps.purchaseNeed + " sell " + ps.sellUnit + " whole " + whole + " basis " + ps.basis + " | " + ShopLoader.floorDebug(l, "farmersdelight:beef_stew"));
        }
    }

    /**
     * DC-6 (사용자 12-03 02:12 "서버에서 대부분이 자주 튕기는 현상이 계속해서 발생하는데, 이 원인도 알아봐줘"):
     * ① 화면 단추의 명령은 패킷으로 (RT Shop 명령만, 한 사람 1초에 20번까지) — 채팅 도배 검사에 걸리지 않게
     * ② 서버가 2초 넘게 멈추면 그동안의 스택을 찍어 logs/rtshop-lag.log 에 (어느 모드 · 어디서) ③ 나간 까닭 · 핑 · 직전 틱을 logs/rtshop-disconnects.log 에, /rtshop netlog 로 묶어 봄
     * ④ 레이드 구역은 서버가 켜질 때 미리 지어 둔다 (처음 들어갈 때 멈추지 않게).
     */
    private static void netDiary(MinecraftServer server, ServerLevel level) throws Exception {
        boolean allow = com.rtshop.net.UiCommandPacket.allowed("rtshop quest") && com.rtshop.net.UiCommandPacket.allowed("/bounty board 5")
                && com.rtshop.net.UiCommandPacket.allowed("pvp") && !com.rtshop.net.UiCommandPacket.allowed("op someone")
                && !com.rtshop.net.UiCommandPacket.allowed("gamemode creative") && !com.rtshop.net.UiCommandPacket.allowed("rtshopx")
                && !com.rtshop.net.UiCommandPacket.allowed("rtshop a\nop b");
        FakePlayer p = Test386.fresh(level, "t3947_ui");
        int ok = 0, refused = 0;
        for (int i = 0; i < 25; i++) {
            if (com.rtshop.net.UiCommandPacket.run(p, "rtshop storylang ko_kr")) ok++;
            else refused++;
        }
        boolean denied = !com.rtshop.net.UiCommandPacket.run(p, "gamemode creative");
        check("3.94.7 DC-6 the RT Shop screens send their commands as a packet: only RT Shop commands are taken, run as that player, at most 20 a second — "
                        + "so clicking through dialogue no longer counts toward vanilla's chat-spam kick",
                allow && ok == com.rtshop.net.UiCommandPacket.PER_SECOND && refused == 25 - com.rtshop.net.UiCommandPacket.PER_SECOND && denied,
                "allow " + allow + " ok " + ok + " refused " + refused + " denied " + denied);
        // 멈춤 기록: 서버 스레드를 2.7초 붙잡았다가 박자를 친다
        boolean wasActive = com.rtshop.stats.NetWatch.activeForTest();
        com.rtshop.stats.NetWatch.setActiveForTest(true);
        int before = com.rtshop.stats.NetWatch.spikesForTest().size();
        try {
            com.rtshop.stats.NetWatch.beatForTest();
            Thread.sleep(2700);
            com.rtshop.stats.NetWatch.beatForTest();
        } finally {
            com.rtshop.stats.NetWatch.setActiveForTest(wasActive);
        }
        List<com.rtshop.stats.NetWatch.Spike> sp = com.rtshop.stats.NetWatch.spikesForTest();
        com.rtshop.stats.NetWatch.Spike last = sp.isEmpty() ? null : sp.get(sp.size() - 1);
        boolean stall = sp.size() == before + 1 && last != null && last.ms() >= 2600 && String.join("\n", last.stack()).contains("Test3947");
        Path lag = FMLPaths.GAMEDIR.get().resolve(com.rtshop.stats.NetWatch.LAG_FILE);
        boolean lagFile = Files.exists(lag) && Files.readString(lag, StandardCharsets.UTF_8).contains("Test3947");
        check("3.94.7 DC-6 when the server stalls for more than 2 seconds the stack is sampled and the stall is written to logs/rtshop-lag.log with the busiest place",
                stall && lagFile, last == null ? "no spike" : last.ms() + "ms " + last.mod() + " · " + last.where() + " stack " + last.stack().size() + " file " + lagFile);
        // 나감 기록
        com.rtshop.stats.NetWatch.Gone g = com.rtshop.stats.NetWatch.note("t3947_gone", "Timed out", 140, 3, 42);
        List<String> lines = com.rtshop.stats.NetWatch.summary(server.createCommandSourceStack());
        Path disc = FMLPaths.GAMEDIR.get().resolve(com.rtshop.stats.NetWatch.DISC_FILE);
        boolean discFile = Files.exists(disc) && Files.readString(disc, StandardCharsets.UTF_8).contains("t3947_gone");
        boolean kinds = com.rtshop.stats.NetWatch.kind("Timed out").equals("시간 초과") && com.rtshop.stats.NetWatch.kind("Kicked for spamming").equals("도배로 추방")
                && com.rtshop.stats.NetWatch.kind("Disconnected").equals("직접 나감")
                && com.rtshop.stats.NetWatch.kind("Internal Exception: io.netty.handler.codec.DecoderException: x").equals("패킷 오류");
        check("3.94.7 DC-6 each disconnect is written with its reason, ping and the longest recent tick (logs/rtshop-disconnects.log), and /rtshop netlog sums them up by reason",
                g != null && discFile && kinds && lines.size() >= 3 && String.join("\n", lines).contains("t3947_gone"), lines.toString());
        // 레이드 구역은 켜질 때 미리
        check("3.94.7 DC-6 the raid arena is checked and built when the server starts (not when the first player walks in)",
                !com.rtshop.raid.RaidConfig.get().enabled || com.rtshop.raid.Raid.prebuiltMsForTest >= 0 && com.rtshop.raid.Raid.prebuiltOkForTest,
                com.rtshop.raid.Raid.prebuiltMsForTest + "ms ok " + com.rtshop.raid.Raid.prebuiltOkForTest);
    }
}
