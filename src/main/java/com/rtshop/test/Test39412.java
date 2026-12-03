package com.rtshop.test;

import com.rtshop.land.LandConfig;
import com.rtshop.land.LandEvents;
import com.rtshop.land.ZoneUse;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.List;

/**
 * 3.94.12 자체 점검 (TP-3, 사용자 12-03 21:03 "그런데 tackle box가 마을에 깔리지 않아."):
 * Starcatcher 의 태클 박스는 기본 tackle_box 와 염색한 16색 tackle_box_(색 이름) 이 따로 있는데, 3.94.7 의 목록 줄 "starcatcher:*tackle_box" 는 기본 것만 맞았다.
 * 새 줄 "starcatcher:tackle_box*" 는 17 가지 모두(배는 아님), 옛 land.json 의 줄은 켤 때 한 번 바뀐다.
 */
final class Test39412 {
    private Test39412() {
    }

    static final String[] COLORS = {"white", "lime", "orange", "red", "gray", "light_gray", "black", "brown", "yellow", "pink", "magenta", "purple", "blue",
            "light_blue", "cyan", "green"};

    static void run(MinecraftServer server, ServerLevel level, FakePlayer a) {
        SelfTest.section("3.94.12 (12-03 21:03 TP-3: dyed tackle boxes can be placed in the town too)");
        Test389.step("tackle box rule", Test39412::rule);
        Test389.step("tackle boxes in the pack", () -> pack(server, level));
    }

    private static void rule() {
        List<String> live = LandConfig.get().castleZonePlaceable;
        boolean all = ZoneUse.match(live, new ResourceLocation("starcatcher:tackle_box"));
        for (String c : COLORS) all &= ZoneUse.match(live, new ResourceLocation("starcatcher:tackle_box_" + c));
        boolean boats = false;
        for (String w : new String[]{"oak", "spruce", "birch", "jungle", "acacia", "cherry", "dark_oak", "mangrove", "bamboo"}) {
            boats |= ZoneUse.match(live, new ResourceLocation("starcatcher:" + w + "_tackle_box_boat"));
        }
        List<String> old = new ArrayList<>(List.of("kaleidoscope_tavern:*", LandConfig.TACKLE_BOXES_394_7, "minecraft:lantern"));
        boolean moved = LandConfig.migrateTackleBoxes(old) && old.equals(List.of("kaleidoscope_tavern:*", LandConfig.TACKLE_BOXES, "minecraft:lantern"));
        List<String> both = new ArrayList<>(List.of(LandConfig.TACKLE_BOXES_394_7, LandConfig.TACKLE_BOXES));
        boolean dedup = LandConfig.migrateTackleBoxes(both) && both.equals(List.of(LandConfig.TACKLE_BOXES));
        List<String> mine = new ArrayList<>(List.of("minecraft:lantern"));
        boolean kept = !LandConfig.migrateTackleBoxes(mine) && mine.equals(List.of("minecraft:lantern"));
        SelfTest.check("3.94.12 TP-3 the town placing list matches the plain tackle box and all 16 dyed ones but not the tackle box boats; an older land.json's "
                        + "\"starcatcher:*tackle_box\" line becomes \"starcatcher:tackle_box*\" once (other lines stay as the operator left them)",
                all && !boats && moved && dedup && kept, "all " + all + " boats " + boats + " moved " + old + " dedup " + both + " kept " + kept);
    }

    /** 모드팩(Starcatcher 가 있을 때): 등록된 태클 박스가 모두 목록에 맞고, 염색한 것을 마을 빈 칸에 실제로 놓을 수 있고 놓은 사람만 집는다. */
    private static void pack(MinecraftServer server, ServerLevel level) {
        String name = "3.94.12 TP-3 (only with Starcatcher) every tackle box the mod registers can be placed in the town, a dyed one really goes down on an empty spot "
                + "and only the one who placed it can pick it up";
        Item red = ForgeRegistries.ITEMS.getValue(new ResourceLocation("starcatcher:tackle_box_red"));
        if (red == null || red == Items.AIR || !(red instanceof BlockItem rb)) {
            SelfTest.check(name, true, "(Starcatcher's dyed tackle boxes not present)");
            return;
        }
        List<String> bad = new ArrayList<>();
        int n = 0;
        for (Item it : ForgeRegistries.ITEMS) {
            ResourceLocation id = ForgeRegistries.ITEMS.getKey(it);
            if (id == null || !id.getNamespace().equals("starcatcher") || !id.getPath().startsWith("tackle_box")) continue;
            n++;
            boolean ok = LandEvents.zonePlaceItem(new ItemStack(it)) && (!(it instanceof BlockItem bi) || LandEvents.zonePlaceBlock(bi.getBlock().defaultBlockState()));
            if (!ok) bad.add(id.getPath());
        }
        com.rtshop.land.LandData data = com.rtshop.land.LandData.get(server);
        int before = data.castleInstalled;
        BlockPos pos = new BlockPos(-24356, 70, -5418);
        FakePlayer p = Test386.fresh(level, "t39412_place"), q = Test386.fresh(level, "t39412_other");
        com.rtshop.land.ZonePlaced zp = com.rtshop.land.ZonePlaced.get(server);
        data.castleInstalled = com.rtshop.land.CastlePlots.VERSION;
        boolean placed = false, owned = false, otherBreak = false;
        try {
            level.setBlock(pos.below(), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 2);
            level.setBlock(pos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2);
            zp.forget(level, pos);
            boolean zone = com.rtshop.land.LandManager.guardAt(level, pos) == com.rtshop.land.LandManager.ZONE;
            net.minecraftforge.common.util.BlockSnapshot snap = net.minecraftforge.common.util.BlockSnapshot.create(level.dimension(), level, pos);
            level.setBlock(pos, rb.getBlock().defaultBlockState(), 2);
            net.minecraftforge.event.level.BlockEvent.EntityPlaceEvent ev = new net.minecraftforge.event.level.BlockEvent.EntityPlaceEvent(snap,
                    net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), p);
            net.minecraftforge.common.MinecraftForge.EVENT_BUS.post(ev);
            placed = zone && !ev.isCanceled() && level.getBlockState(pos).is(rb.getBlock());
            owned = zp.ownedBy(level, pos, p.getUUID());
            net.minecraftforge.event.level.BlockEvent.BreakEvent br = new net.minecraftforge.event.level.BlockEvent.BreakEvent(level, pos, level.getBlockState(pos), q);
            net.minecraftforge.common.MinecraftForge.EVENT_BUS.post(br);
            otherBreak = br.isCanceled();
        } finally {
            level.setBlock(pos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2);
            zp.forget(level, pos);
            data.castleInstalled = before;
        }
        SelfTest.check(name, n >= 17 && bad.isEmpty() && placed && owned && otherBreak,
                "tackle boxes " + n + " not placeable " + bad + " placed " + placed + " owned " + owned + " other can't break " + otherBreak);
    }
}
