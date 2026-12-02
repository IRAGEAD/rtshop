package com.rtshop.test;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.rtshop.land.LandConfig;
import com.rtshop.land.LandManager;
import com.rtshop.land.ZoneUse;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.fml.loading.FMLPaths;
import net.minecraftforge.registries.ForgeRegistries;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static com.rtshop.test.SelfTest.check;

/**
 * 3.94.4 자체 점검 (사용자 12-02 08:59 DG-1 "다이아몬드 숫돌을 마을에서 누구나 쓰는 블록의 기본값에 추가"):
 * 기본 목록에 들어 있는가, 이미 있던 land.json 에도 한 번 덧붙는가(운영자가 고친 목록은 그대로, 나중에 지우면 다시 넣지 않는가),
 * 모드팩에서는 그 블록이 보관함으로 잡히지 않아 실제로 풀리는가.
 */
final class Test3944 {
    private Test3944() {
    }

    static void run(MinecraftServer server, ServerLevel level, FakePlayer a) {
        SelfTest.section("3.94.4 (12-02: the diamond grindstone is usable by anyone in the town)");
        Test389.step("the diamond grindstone is on the town's usable list", () -> grindstone(level, a));
    }

    private static void grindstone(ServerLevel level, FakePlayer a) throws Exception {
        ResourceLocation id = new ResourceLocation("spelunkery:diamond_grindstone");
        boolean def = LandConfig.zoneUsableDefaults().contains(id.toString()) && LandConfig.zoneUsableDefaults().containsAll(LandConfig.ZONE_USABLE_384)
                && ZoneUse.match(LandConfig.zoneUsableDefaults(), id) && !ZoneUse.match(LandConfig.zoneUsableDefaults(), new ResourceLocation("minecraft:chest"));
        Path p = FMLPaths.CONFIGDIR.get().resolve("rtshop").resolve("land.json");
        String keep = Files.exists(p) ? Files.readString(p, StandardCharsets.UTF_8) : null;
        boolean added = false, kept = false, rev = false, notAgain = false;
        try {
            if (keep != null) {
                // 3.94.3 까지의 파일: 판 표시가 없고 숫돌도 없다, 운영자가 종을 더해 두었다
                JsonObject o = JsonParser.parseString(keep).getAsJsonObject();
                o.remove("castleZoneUsableRev");
                JsonArray old = new JsonArray();
                for (String s : LandConfig.ZONE_USABLE_384) old.add(s);
                old.add("minecraft:bell");
                o.add("castleZoneUsable", old);
                Files.writeString(p, new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create().toJson(o), StandardCharsets.UTF_8);
                LandConfig c = LandConfig.reload();
                added = c.castleZoneUsable.contains(id.toString());
                kept = c.castleZoneUsable.contains("minecraft:bell") && c.castleZoneUsable.containsAll(LandConfig.ZONE_USABLE_384);
                JsonObject now = JsonParser.parseString(Files.readString(p, StandardCharsets.UTF_8)).getAsJsonObject();
                rev = now.has("castleZoneUsableRev") && now.get("castleZoneUsableRev").getAsInt() == LandConfig.ZONE_USABLE_REV
                        && now.getAsJsonArray("castleZoneUsable").toString().contains(id.toString());
                // 운영자가 나중에 숫돌을 지우면 다시 넣지 않는다
                JsonArray cut = new JsonArray();
                for (String s : c.castleZoneUsable) if (!s.equals(id.toString())) cut.add(s);
                now.add("castleZoneUsable", cut);
                Files.writeString(p, new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create().toJson(now), StandardCharsets.UTF_8);
                notAgain = !LandConfig.reload().castleZoneUsable.contains(id.toString());
            }
        } finally {
            if (keep != null) Files.writeString(p, keep, StandardCharsets.UTF_8);
            LandConfig.reload();
        }
        boolean live = LandConfig.get().castleZoneUsable.contains(id.toString());
        check("3.94.4 DG-1 Spelunkery's diamond grindstone is on the default list of blocks anyone may use in the town; a land.json written before gets it added once "
                        + "(the operator's own list is kept) and it is not put back after the operator removes it",
                def && (keep == null || (added && kept && rev && notAgain)) && live,
                "default " + def + " file " + (keep != null) + " added " + added + " kept " + kept + " rev " + rev + " notAgain " + notAgain + " live " + live);

        Block grind = ForgeRegistries.BLOCKS.getValue(id);
        String name = "3.94.4 DG-1 the real block (only in the pack): the diamond grindstone is not a storage block, so the town's list really opens it";
        if (grind == null || grind == Blocks.AIR) {
            check(name, true, "(Spelunkery not present)");
            return;
        }
        BlockPos pos = a.blockPosition().offset(340, 3, 300);
        try {
            level.setBlock(pos.below(), Blocks.STONE.defaultBlockState(), 2);
            level.setBlock(pos, grind.defaultBlockState(), 3);
            boolean storage = LandManager.isStorage(level, pos);
            boolean opens = ZoneUse.usable(level, pos, LandManager.ZONE, level.getBlockState(pos), storage);
            check(name, !storage && opens, "storage " + storage + " usable in the town " + opens);
        } finally {
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
            level.setBlock(pos.below(), Blocks.AIR.defaultBlockState(), 2);
        }
    }
}
