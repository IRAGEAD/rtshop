package com.rtshop.test;

import com.rtshop.economy.Economy;
import com.rtshop.farm.FarmConfig;
import com.rtshop.farm.FarmEvents;
import com.rtshop.farm.Farmland;
import com.rtshop.farm.SeedRules;
import com.rtshop.land.LandConfig;
import com.rtshop.land.LandData;
import com.rtshop.land.LandManager;
import com.rtshop.land.PlotManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.FarmBlock;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.util.FakePlayer;

import java.util.ArrayList;
import java.util.List;

/**
 * 4.0.0 농부 땅 (사용자 12-08 14:35 「구획 2개까지 + 씨앗은 농경지에만」 · 「둘째 구획부터 값 2배씩」).
 * 앞선 점검들은 옛 규칙으로 돌고(PlotManager.oldRulesForTest · Farmland.exemptForTest), 여기서만 새 규칙을 켜고 본다.
 */
final class Test400Land {
    private Test400Land() {
    }

    private static String key(Component c) {
        return c != null && c.getContents() instanceof TranslatableContents tc ? tc.getKey() : String.valueOf(c);
    }

    static void run(MinecraftServer server, ServerLevel level) {
        LandConfig dl = new LandConfig();
        FarmConfig df = new FarmConfig();
        SelfTest.check("4.0.0 farmland defaults: at most 2 bought plots per player, each bought plot doubles the next price, crops only on farmland",
                dl.plotMaxPerPlayer == 2 && dl.plotPriceGrowth == 2.0 && df.seedsOnlyOnFarmland,
                dl.plotMaxPerPlayer + " · ×" + dl.plotPriceGrowth + " · " + df.seedsOnlyOnFarmland);
        boolean oldRules = PlotManager.oldRulesForTest, exempt = Farmland.exemptForTest;
        LandConfig cfg = LandConfig.get();
        int keepMax = cfg.plotMaxPerPlayer;
        double keepGrowth = cfg.plotPriceGrowth;
        boolean keepOnly = FarmConfig.get().seedsOnlyOnFarmland;
        LandData data = LandData.get(server);
        List<LandData.Land> made = new ArrayList<>();
        FakePlayer p = Test398.fresh(level, "t400_farmer");
        try {
            PlotManager.oldRulesForTest = false;
            Farmland.exemptForTest = false;
            cfg.plotMaxPerPlayer = 2;
            cfg.plotPriceGrowth = 2.0;
            FarmConfig.get().seedsOnlyOnFarmland = true;
            List<LandData.Land> mine = new ArrayList<>();
            for (LandData.Land l : data.lands()) if (l.owner.equals(p.getUUID())) mine.add(l);
            mine.forEach(data::removeLand);
            int X = 3300, Z = 3300, Y = 120;
            LandData.Land[] lots = new LandData.Land[3];
            for (int i = 0; i < 3; i++) {
                lots[i] = plot(level, data, "t400 밭 " + (i + 1), 10_000, X + i * 10, Z, Y);
                made.add(lots[i]);
            }
            LandData.Land starter = plot(level, data, "t400 초보", 0, X + 40, Z, Y);
            starter.group = "starter";
            made.add(starter);
            LandData.Land shop = plot(level, data, "t400 가판대", 7_500, X + 50, Z, Y);
            shop.shopLot = true;
            made.add(shop);
            // 초보 농지를 이미 받은 사람 (돈 없이 묶음으로 받은 것은 세지 않는다)
            starter.owner = p.getUUID();
            starter.ownerName = p.getGameProfile().getName();
            Economy.setWallet(p, 1_000_000);
            long price1 = PlotManager.priceFor(p, lots[0]);
            boolean b1 = PlotManager.buyLand(p, lots[0]);
            long wallet1 = Economy.wallet(p);
            long price2 = PlotManager.priceFor(p, lots[1]);
            boolean b2 = PlotManager.buyLand(p, lots[1]);
            long wallet2 = Economy.wallet(p);
            String third = key(PlotManager.cannotBuy(p, lots[2]));
            boolean b3 = PlotManager.buyLand(p, lots[2]);
            SelfTest.check("4.0.0 the first plot costs its price, the second twice its price, a third is refused (\"at most 2\") — the starter field does not count",
                    b1 && b2 && !b3 && price1 == 10_000 && price2 == 20_000 && wallet1 == 990_000 && wallet2 == 970_000 && lots[1].paid == 20_000
                            && "rtshop.plot.limit".equals(third) && lots[2].forSale() && PlotManager.plotsBought(data, p.getUUID()) == 2,
                    b1 + " " + b2 + " " + b3 + " · " + price1 + " / " + price2 + " · " + wallet1 + " / " + wallet2 + " · " + third);
            String shopWhy = key(PlotManager.cannotBuy(p, shop));
            SelfTest.check("4.0.0 shop lots are counted apart: with 2 plots you can still buy a shop lot, at its own price",
                    PlotManager.cannotBuy(p, shop) == null && PlotManager.priceFor(p, shop) == 7_500, shopWhy);
            com.google.gson.JsonObject listed = com.rtshop.land.PlotBrowser.list(p);
            com.google.gson.JsonObject cap = listed.getAsJsonObject("plotCap");
            long shown = -1;
            for (com.google.gson.JsonElement el : listed.getAsJsonArray("plots")) {
                com.google.gson.JsonObject o = el.getAsJsonObject();
                if (o.get("id").getAsInt() == lots[2].id) shown = o.get("price").getAsLong();
            }
            SelfTest.check("4.0.0 the land merchant's window shows my price (third plot ×4 = 40,000 G) and my plot count 2 / 2",
                    shown == 40_000 && cap != null && cap.get("bought").getAsInt() == 2 && cap.get("max").getAsInt() == 2 && cap.get("growth").getAsDouble() == 2.0,
                    shown + " · " + cap);

            // ---- 씨앗은 농경지에만
            BlockPos wild = new BlockPos(X + 70, Y, Z);
            prepareSoil(level, wild);
            BlockPos inPlot = new BlockPos(X + 2, Y, Z + 2);   // 산 구획 lots[0] 안
            prepareSoil(level, inPlot);
            boolean ruleWild = !Farmland.canPlant(p, level, wild.above()), ruleIn = Farmland.canPlant(p, level, inPlot.above());
            ItemStack seeds = SeedRules.license(new ItemStack(Items.WHEAT_SEEDS, 4));
            p.setItemInHand(InteractionHand.MAIN_HAND, seeds);
            p.setPos(wild.getX() + 0.5, wild.getY() + 1, wild.getZ() + 2.5);
            plantOn(p, wild);
            boolean wildEmpty = level.getBlockState(wild.above()).isAir() && p.getMainHandItem().getCount() == 4;
            p.setPos(inPlot.getX() + 0.5, inPlot.getY() + 1, inPlot.getZ() + 2.5);
            plantOn(p, inPlot);
            boolean plotPlanted = level.getBlockState(inPlot.above()).is(Blocks.WHEAT) && p.getMainHandItem().getCount() == 3;
            SelfTest.check("4.0.0 shop seeds can't be planted in the wild (seed kept, nothing placed) but can on my own plot",
                    ruleWild && ruleIn && wildEmpty && plotPlanted,
                    ruleWild + " " + ruleIn + " · wild " + level.getBlockState(wild.above()) + " · plot " + level.getBlockState(inPlot.above()) + " · seeds " + p.getMainHandItem().getCount());
            // 들판에 이미 자란 작물: 거두면 다시 심지 않는다 (씨앗도 쓰지 않음), 구획에서는 다시 심는다
            level.setBlock(wild.above(), Blocks.WHEAT.defaultBlockState().setValue(CropBlock.AGE, 7), 3);
            com.rtshop.farm.CropData.get(level).mark(com.rtshop.farm.CropData.dim(level), wild.above());
            boolean reWild = FarmEvents.harvestOne(p, level, wild.above(), level.getBlockState(wild.above()), ItemStack.EMPTY);
            int afterWild = p.getMainHandItem().getCount();
            level.setBlock(inPlot.above(), Blocks.WHEAT.defaultBlockState().setValue(CropBlock.AGE, 7), 3);
            boolean reIn = FarmEvents.harvestOne(p, level, inPlot.above(), level.getBlockState(inPlot.above()), ItemStack.EMPTY);
            SelfTest.check("4.0.0 a ripe crop already growing in the wild is harvested but not replanted (no seed used); on a plot it is replanted",
                    !reWild && level.getBlockState(wild.above()).isAir() && afterWild == 3 && reIn && level.getBlockState(inPlot.above()).is(Blocks.WHEAT)
                            && p.getMainHandItem().getCount() == 2,
                    reWild + " " + afterWild + " · " + reIn + " " + p.getMainHandItem().getCount());
            boolean creative = !Farmland.applies(new FakePlayerCreative(level).get());
            FarmConfig.get().seedsOnlyOnFarmland = false;
            boolean off = Farmland.canPlant(p, level, wild.above());
            SelfTest.check("4.0.0 the farmland rule doesn't apply in creative mode or when farming.json turns it off (seedsOnlyOnFarmland)", creative && off);
        } finally {
            PlotManager.oldRulesForTest = oldRules;
            Farmland.exemptForTest = exempt;
            cfg.plotMaxPerPlayer = keepMax;
            cfg.plotPriceGrowth = keepGrowth;
            FarmConfig.get().seedsOnlyOnFarmland = keepOnly;
            for (LandData.Land l : made) data.removeLand(l);
            p.getInventory().clearContent();
        }
    }

    /** 창작 모드의 가짜 플레이어 (규칙이 걸리지 않는지 보려고). */
    private static final class FakePlayerCreative {
        private final FakePlayer p;

        FakePlayerCreative(ServerLevel level) {
            p = Test398.fresh(level, "t400_creative");
            p.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
        }

        FakePlayer get() {
            return p;
        }
    }

    private static LandData.Land plot(ServerLevel level, LandData data, String name, long price, int x, int z, int y) {
        LandData.Land l = data.createPlot(name, price);
        LandData.Claim c = new LandData.Claim();
        c.dim = LandManager.dim(level);
        c.type = "plot";
        c.x0 = x;
        c.z0 = z;
        c.x1 = x + 7;
        c.z1 = z + 7;
        c.y0 = y - 4;
        c.y1 = level.getMaxBuildHeight() - 1;
        data.addClaim(l, c);
        l.cleared = true;
        return l;
    }

    /** 젖은 경작지 한 칸과 그 위 빈칸 (하늘까지 비움 — 빛이 모자라 밀이 뽑히지 않게). */
    private static void prepareSoil(ServerLevel level, BlockPos soil) {
        int top = Math.max(soil.getY() + 8, level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE, soil.getX(), soil.getZ()));
        for (int y = top; y > soil.getY(); y--) level.setBlock(new BlockPos(soil.getX(), y, soil.getZ()), Blocks.AIR.defaultBlockState(), 2);
        level.setBlock(soil.below(), Blocks.STONE.defaultBlockState(), 2);
        level.setBlock(soil, Blocks.FARMLAND.defaultBlockState().setValue(FarmBlock.MOISTURE, 7), 2);
    }

    private static void plantOn(FakePlayer p, BlockPos soil) {
        p.getMainHandItem().useOn(new UseOnContext(p, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(soil).add(0, 0.5, 0), Direction.UP, soil, false)));
    }
}
