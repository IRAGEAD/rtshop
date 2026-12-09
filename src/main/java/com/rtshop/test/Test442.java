package com.rtshop.test;

import com.rtshop.growth.TrialArena;
import com.rtshop.growth.TrialRoom;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BannerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.WallSide;

import java.util.Arrays;
import java.util.function.Predicate;

/**
 * 4.4.2 자체 점검 — 직업마다 어울리는 시련 공간 (사용자 12-09 17:04 요청 · 17:32 답: 파이터 「거인의 대장간」 · 가디언 「성문 앞 마당」 · 헌터 「숲속 빈터」 ·
 * 소서러 「별 관측탑」, 넷 모두 시안 「가」). 한 자리에 네 공간을 차례로 세우며 (숲 → 옛 수련장 → 대장간 → 성문 → 관측탑 → 관측탑) 본다:
 * 싸우는 마당은 그대로 (꽉 찬 바닥 · 그 위 빈 하늘 · 보이지 않는 벽 · 북쪽 문 · 가디언의 고리 · 헌터의 길), 테마마다의 꾸밈, 앞 공간이 남지 않음, 같은 모습으로 다시 세워짐,
 * 하늘 알갱이 (대장간 불티 · 숲 반딧불이 · 관측탑 별빛 — 성문은 조용히). 화면 쪽 (알갱이의 모습 · 공간 사진) 은 ClientSelfTest2.
 */
final class Test442 {
    private Test442() {
    }

    private static final int OUT = TrialArena.OUT;

    static void run(MinecraftServer server, ServerLevel level) {
        SelfTest.section("4.4.2 (12-09: themed trial spaces — the Giant's Forge · the Gate Courtyard · the Forest Clearing · the Star Observatory)");
        int[] seen = TrialArena.ambientForTest.clone();
        SelfTest.check("4.4.2 during the 4.3.0 trials the real trial clock scattered each space's sky glow (fireflies in the forest, starlight at the observatory) "
                        + "and the gate courtyard stayed quiet",
                seen[TrialArena.Theme.FOREST.ordinal()] > 0 && seen[TrialArena.Theme.OBSERVATORY.ordinal()] > 0 && seen[TrialArena.Theme.GATE.ordinal()] == 0,
                Arrays.toString(seen));

        ServerLevel room = server.getLevel(com.rtshop.story.StoryArena.DIM);
        BlockPos c;
        if (room != null) c = new BlockPos(12 * 256, 100, 4096);
        else {
            room = level;
            c = new BlockPos(-30000 - 12 * 256, 290, -26000);
        }
        room.getChunkAt(c);
        final ServerLevel r = room;

        // ---------------------------------------------------------------- 숲속 빈터 (헌터)
        StringBuilder ms = new StringBuilder();
        long slowest = 0;
        TrialArena.build(r, c, TrialArena.Theme.FOREST);
        slowest = Math.max(slowest, TrialArena.lastBuildNanosForTest / 1_000_000);
        ms.append("forest ").append(TrialArena.lastBuildNanosForTest / 1_000_000).append(" ms");
        String yard = common(r, c, TrialArena.Theme.FOREST);
        int logs = count(r, c, s -> s.is(BlockTags.LOGS)), leaves = count(r, c, s -> s.is(BlockTags.LEAVES));
        int over = leavesOverYard(r, c);
        int plants = count(r, c, s -> s.is(Blocks.FERN) || s.is(Blocks.GRASS) || s.is(Blocks.LARGE_FERN) || s.is(Blocks.TALL_GRASS) || s.is(Blocks.MOSS_CARPET)
                || s.is(Blocks.BROWN_MUSHROOM) || s.is(Blocks.RED_MUSHROOM));
        int lichen = count(r, c, s -> s.is(Blocks.GLOW_LICHEN)), track = 0, trackCells = 0;
        for (int dx = -12; dx <= 12; dx++) {
            for (int dz = -12; dz <= 12; dz++) {
                if (!TrialArena.trackCell(Math.sqrt(dx * dx + dz * dz))) continue;
                trackCells++;
                BlockState s = r.getBlockState(c.offset(dx, 0, dz));
                if (s.is(Blocks.COARSE_DIRT) || s.is(Blocks.ROOTED_DIRT)) track++;
            }
        }
        SelfTest.check("4.4.2 Hunter → the Forest Clearing: the yard stays as it was (solid flat floor, empty sky above it, the invisible wall, the north door), a grass floor with "
                        + "a dirt track where the hunter runs (radius 10), tall oaks and spruces all around whose leaves never hang over the yard, ferns · mushrooms · grass and "
                        + "glowing lichen on the trunks",
                "0/0/0/0".equals(yard) && logs >= 200 && leaves >= 1500 && over == 0 && plants >= 60 && lichen >= 4 && track == trackCells && trackCells > 50,
                "yard (holes/things/walls/ring) " + yard + " · logs " + logs + " · leaves " + leaves + " (over the yard " + over + ") · plants " + plants + " · lichen " + lichen
                        + " · track " + track + "/" + trackCells + " · " + ms);

        // ---------------------------------------------------------------- 옛 수련장 (블레이드) 도 먼저 비운다
        TrialRoom.build(r, c);
        int leftLeaves = count(r, c, s -> s.is(BlockTags.LEAVES)), leftSpruce = count(r, c, s -> s.is(Blocks.SPRUCE_LOG) || s.is(Blocks.OAK_LOG));
        SelfTest.check("4.4.2 the swordsman's Old Dojo built on a slot the forest used first clears the whole space (no leftover trees or leaves around it)",
                leftLeaves == 0 && leftSpruce == 0 && r.getBlockState(c).is(Blocks.SPRUCE_PLANKS), "leaves " + leftLeaves + " · logs " + leftSpruce + " · centre " + r.getBlockState(c));

        // ---------------------------------------------------------------- 거인의 대장간 (파이터)
        TrialArena.build(r, c, TrialArena.Theme.FORGE);
        slowest = Math.max(slowest, TrialArena.lastBuildNanosForTest / 1_000_000);
        ms.append(" · forge ").append(TrialArena.lastBuildNanosForTest / 1_000_000).append(" ms");
        yard = common(r, c, TrialArena.Theme.FORGE);
        int furnaces = count(r, c, s -> s.is(Blocks.BLAST_FURNACE) && s.getValue(BlockStateProperties.LIT));
        int anvils = count(r, c, s -> s.is(Blocks.ANVIL)), cauldrons = count(r, c, s -> s.is(Blocks.LAVA_CAULDRON));
        int smoke = count(r, c, s -> s.is(Blocks.CAMPFIRE) && s.getValue(BlockStateProperties.LIT) && s.getValue(BlockStateProperties.SIGNAL_FIRE));
        int chains = count(r, c, s -> s.is(Blocks.CHAIN)), seams = 0;
        for (int dx = -12; dx <= 12; dx++) for (int dz = -12; dz <= 12; dz++) if (r.getBlockState(c.offset(dx, 0, dz)).is(Blocks.SHROOMLIGHT)) seams++;
        int[] lava = lava(r, c);
        int dojo = count(r, c, s -> s.is(Blocks.WHITE_WOOL) || s.is(Blocks.SPRUCE_PLANKS));
        SelfTest.check("4.4.2 Fighter → the Giant's Forge: the yard stays as it was; black stone floor with glowing orange seams like rays; six lit blast furnaces "
                        + "(twelve furnace mouths, chimney smoke), three anvils with lava quench cauldrons, three cranes with hanging chains, and a lava field outside "
                        + "that is fully walled in (no lava can flow anywhere) — nothing of the dojo left",
                "0/0/0/0".equals(yard) && furnaces == 12 && anvils == 3 && cauldrons == 3 && smoke == 6 && chains >= 30 && seams >= 60 && lava[0] >= 150 && lava[1] == 0 && dojo == 0,
                "yard " + yard + " · furnaces " + furnaces + " · anvils " + anvils + " · cauldrons " + cauldrons + " · smoke " + smoke + " · chains " + chains + " · seams " + seams
                        + " · lava " + lava[0] + " (leaks " + lava[1] + ") · dojo left " + dojo + " · " + ms);

        // ---------------------------------------------------------------- 성문 앞 마당 (가디언)
        TrialArena.build(r, c, TrialArena.Theme.GATE);
        slowest = Math.max(slowest, TrialArena.lastBuildNanosForTest / 1_000_000);
        ms.append(" · gate ").append(TrialArena.lastBuildNanosForTest / 1_000_000).append(" ms");
        yard = common(r, c, TrialArena.Theme.GATE);
        int ring = 0, ringCells = 0;
        for (int dx = -12; dx <= 12; dx++) {
            for (int dz = -12; dz <= 12; dz++) {
                if (!TrialArena.ringCell(Math.sqrt(dx * dx + dz * dz))) continue;
                ringCells++;
                if (r.getBlockState(c.offset(dx, 0, dz)).is(TrialArena.RING_LAMP)) ring++;
            }
        }
        int[] banners = banners(r, c);
        int bars = count(r, c, s -> s.is(Blocks.IRON_BARS));
        BlockState mid = r.getBlockState(c.offset(0, 3, -15));
        boolean joined = mid.is(Blocks.IRON_BARS) && mid.getValue(BlockStateProperties.EAST) && mid.getValue(BlockStateProperties.WEST);
        int torches = count(r, c, s -> s.is(Blocks.WALL_TORCH)), lanterns = count(r, c, s -> s.is(Blocks.LANTERN));
        int leftLava = count(r, c, s -> s.getFluidState().is(FluidTags.LAVA)) + count(r, c, s -> s.is(Blocks.BLAST_FURNACE));
        SelfTest.check("4.4.2 Guardian → the Gate Courtyard: the yard stays as it was and its ring (radius 9) is a full line of golden lamps; stone-brick yard with a cross road, "
                        + "a crenellated castle wall with four corner towers, blue shield banners (gold lozenge and border), a lowered iron portcullis in the north gate, "
                        + "torches and lanterns — no lava or furnaces left",
                "0/0/0/0".equals(yard) && ring == ringCells && ringCells > 40 && banners[0] >= 8 && banners[1] == banners[0] && bars == 25 && joined && torches == 8
                        && lanterns >= 12 && leftLava == 0,
                "yard " + yard + " · ring " + ring + "/" + ringCells + " · banners " + banners[0] + " (patterned " + banners[1] + ") · bars " + bars + " joined " + joined
                        + " · torches " + torches + " · lanterns " + lanterns + " · lava/furnaces left " + leftLava + " · " + ms);

        // ---------------------------------------------------------------- 별 관측탑 (소서러)
        TrialArena.build(r, c, TrialArena.Theme.OBSERVATORY);
        slowest = Math.max(slowest, TrialArena.lastBuildNanosForTest / 1_000_000);
        ms.append(" · observatory ").append(TrialArena.lastBuildNanosForTest / 1_000_000).append(" ms");
        yard = common(r, c, TrialArena.Theme.OBSERVATORY);
        int stars = 0, lines = 0, lit = 0;
        for (int dx = -12; dx <= 12; dx++) {
            for (int dz = -12; dz <= 12; dz++) {
                BlockState s = r.getBlockState(c.offset(dx, 0, dz));
                if (s.is(Blocks.SEA_LANTERN) && TrialArena.starCell(dx, dz)) stars++;
                if (s.is(Blocks.LIGHT_BLUE_STAINED_GLASS) && TrialArena.lineCell(dx, dz)) {
                    lines++;
                    if (r.getBlockState(c.offset(dx, -1, dz)).is(Blocks.SEA_LANTERN)) lit++;
                }
            }
        }
        int crowns = count(r, c, s -> s.is(Blocks.AMETHYST_CLUSTER)), copper = count(r, c, s -> s.is(Blocks.WAXED_OXIDIZED_CUT_COPPER));
        boolean arch = r.getBlockState(c.offset(0, 6, -14)).is(Blocks.AMETHYST_BLOCK) && r.getBlockState(c.offset(0, 5, -14)).is(Blocks.SOUL_LANTERN);
        boolean lens = r.getBlockState(c.offset(22, 8, 0)).is(Blocks.LIGHT_BLUE_STAINED_GLASS) && r.getBlockState(c.offset(19, 5, 0)).is(Blocks.WAXED_CUT_COPPER);
        int body = 0, windows = 0, railing = 0;
        for (int dx = -15; dx <= 15; dx++) {
            for (int dz = -15; dz <= 15; dz++) {
                for (int y = -TrialArena.DEEP; y <= -2; y++) {
                    BlockState s = r.getBlockState(c.offset(dx, y, dz));
                    if (s.is(Blocks.DEEPSLATE_BRICKS)) body++;
                    if (s.is(Blocks.LIGHT_BLUE_STAINED_GLASS)) windows++;
                }
                BlockState w = r.getBlockState(c.offset(dx, 1, dz));
                if (w.is(Blocks.POLISHED_DEEPSLATE_WALL) && (w.getValue(BlockStateProperties.EAST_WALL) != WallSide.NONE || w.getValue(BlockStateProperties.WEST_WALL) != WallSide.NONE
                        || w.getValue(BlockStateProperties.NORTH_WALL) != WallSide.NONE || w.getValue(BlockStateProperties.SOUTH_WALL) != WallSide.NONE)) railing++;
            }
        }
        int[] leftBanners = banners(r, c);
        SelfTest.check("4.4.2 Sorcerer → the Star Observatory: the yard stays as it was; a dark stone floor with a glowing constellation (ten sea-lantern stars, light-blue glass "
                        + "lines lit from below), a balcony railing outside the wall, five oxidised copper pillars crowned with amethyst and an entrance arch behind the north door, "
                        + "a big copper telescope with a lens, and the tower's body below with glowing blue windows — no banners left",
                "0/0/0/0".equals(yard) && stars == TrialArena.starCountForTest() && lines == TrialArena.lineCountForTest() && lit == lines && lines > 20 && crowns == 6
                        && copper == 40 && arch && lens && body >= 500 && windows >= 8 && railing >= 40 && leftBanners[0] == 0,
                "yard " + yard + " · stars " + stars + "/" + TrialArena.starCountForTest() + " · lines " + lines + "/" + TrialArena.lineCountForTest() + " (lit " + lit + ") · crowns "
                        + crowns + " · copper " + copper + " · arch " + arch + " · telescope " + lens + " · body " + body + " · windows " + windows + " · railing " + railing
                        + " · banners left " + leftBanners[0] + " · " + ms);

        // ---------------------------------------------------------------- 다시 세우면 같은 모습 · 걸린 시간
        long h1 = shape(r, c);
        TrialArena.build(r, c, TrialArena.Theme.OBSERVATORY);
        long h2 = shape(r, c);
        long again = TrialArena.lastBuildNanosForTest / 1_000_000;
        slowest = Math.max(slowest, again);
        SelfTest.check("4.4.2 a space is built the same way every time (same blocks on a rebuild) and quickly (every build under 5 s, even with its clearing)",
                h1 == h2 && slowest < 5000, "shape " + h1 + " vs " + h2 + " · " + ms + " · rebuild " + again + " ms · slowest " + slowest + " ms");

        // ---------------------------------------------------------------- 하늘 알갱이 (테마마다 200 틱)
        int[] got = new int[TrialArena.Theme.values().length];
        for (TrialArena.Theme t : TrialArena.Theme.values()) {
            int before = TrialArena.ambientForTest[t.ordinal()];
            for (long now = 0; now < 200; now++) TrialArena.ambient(r, c, t, now);
            got[t.ordinal()] = TrialArena.ambientForTest[t.ordinal()] - before;
        }
        SelfTest.check("4.4.2 the sky glow over 10 seconds: the forge sends up embers (lava field · furnace mouths · over the yard), the forest fireflies (among the trees · "
                        + "low over the grass), the observatory starlight (sky · the floor's stars · a falling star); the gate courtyard stays quiet",
                got[TrialArena.Theme.FORGE.ordinal()] >= 150 && got[TrialArena.Theme.FOREST.ordinal()] >= 80 && got[TrialArena.Theme.OBSERVATORY.ordinal()] >= 110
                        && got[TrialArena.Theme.GATE.ordinal()] == 0, Arrays.toString(got));
    }

    // ------------------------------------------------------------------ 도움

    /** 싸우는 마당이 그대로인가: 바닥에 빈 칸 · 마당 위의 무엇 · 벽이 빠진 칸 · 고리가 어긋난 칸 (모두 0 이어야 함). */
    private static String common(ServerLevel r, BlockPos c, TrialArena.Theme t) {
        int holes = 0, things = 0, walls = 0, ring = 0;
        for (int dx = -14; dx <= 14; dx++) {
            for (int dz = -14; dz <= 14; dz++) {
                double rr = Math.sqrt(dx * dx + dz * dz);
                if (rr > TrialArena.A + 1.5) continue;
                BlockPos f = c.offset(dx, 0, dz);
                BlockState fs = r.getBlockState(f);
                if (!fs.isCollisionShapeFullBlock(r, f)) holes++;
                if (rr <= TrialArena.A + 0.5) {
                    if (fs.is(TrialArena.RING_LAMP) != (t == TrialArena.Theme.GATE && TrialArena.ringCell(rr))) ring++;
                    for (int y = 1; y <= TrialArena.TOP; y++) {
                        BlockState s = r.getBlockState(c.offset(dx, y, dz));
                        if (s.isAir()) continue;
                        boolean door = dx == 0 && dz == -TrialArena.A && y <= 2 && s.is(BlockTags.DOORS);
                        boolean light = y == 7 && s.is(Blocks.LIGHT);
                        if (!door && !light) things++;
                    }
                } else {
                    for (int y = 1; y <= 4; y++) if (!r.getBlockState(c.offset(dx, y, dz)).is(Blocks.BARRIER)) walls++;
                }
            }
        }
        return holes + "/" + things + "/" + walls + "/" + ring;
    }

    private static int count(ServerLevel r, BlockPos c, Predicate<BlockState> f) {
        int n = 0;
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        for (int dx = -OUT - 2; dx <= OUT + 2; dx++) {
            for (int dz = -OUT - 2; dz <= OUT + 2; dz++) {
                for (int y = -TrialArena.DEEP; y <= TrialArena.TOP; y++) {
                    m.set(c.getX() + dx, c.getY() + y, c.getZ() + dz);
                    if (f.test(r.getBlockState(m))) n++;
                }
            }
        }
        return n;
    }

    /** 마당 위로 드리운 잎 (반지름 13 안). */
    private static int leavesOverYard(ServerLevel r, BlockPos c) {
        int n = 0;
        for (int dx = -13; dx <= 13; dx++) {
            for (int dz = -13; dz <= 13; dz++) {
                if (dx * dx + dz * dz >= 13 * 13) continue;
                for (int y = 1; y <= TrialArena.TOP; y++) if (r.getBlockState(c.offset(dx, y, dz)).is(BlockTags.LEAVES)) n++;
            }
        }
        return n;
    }

    /** [용암 칸 수, 흘러나갈 수 있는 곳] — 용암 칸의 옆 넷 · 아래가 모두 용암이거나 꽉 찬 블록이어야 한다. */
    private static int[] lava(ServerLevel r, BlockPos c) {
        int n = 0, leak = 0;
        for (int dx = -OUT - 1; dx <= OUT + 1; dx++) {
            for (int dz = -OUT - 1; dz <= OUT + 1; dz++) {
                BlockPos p = c.offset(dx, 0, dz);
                if (!r.getBlockState(p).getFluidState().is(FluidTags.LAVA)) continue;
                n++;
                for (Direction d : new Direction[]{Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST, Direction.DOWN}) {
                    BlockPos q = p.relative(d);
                    BlockState s = r.getBlockState(q);
                    if (!s.getFluidState().is(FluidTags.LAVA) && !s.isCollisionShapeFullBlock(r, q)) leak++;
                }
            }
        }
        return new int[]{n, leak};
    }

    /** [푸른 깃발 수, 무늬 (금빛 마름모 · 테두리) 가 있는 것]. */
    private static int[] banners(ServerLevel r, BlockPos c) {
        int n = 0, pat = 0;
        for (int dx = -OUT - 1; dx <= OUT + 1; dx++) {
            for (int dz = -OUT - 1; dz <= OUT + 1; dz++) {
                for (int y = 1; y <= 12; y++) {
                    BlockPos p = c.offset(dx, y, dz);
                    if (!r.getBlockState(p).is(Blocks.BLUE_WALL_BANNER)) continue;
                    n++;
                    if (r.getBlockEntity(p) instanceof BannerBlockEntity be && be.saveWithoutMetadata().getList("Patterns", 10).size() == 2) pat++;
                }
            }
        }
        return new int[]{n, pat};
    }

    /** 통 안의 모습 (블록 번호 · 자리) 을 한 수로. */
    private static long shape(ServerLevel r, BlockPos c) {
        long h = 1;
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        for (int dx = -OUT - 2; dx <= OUT + 2; dx++) {
            for (int dz = -OUT - 2; dz <= OUT + 2; dz++) {
                for (int y = -TrialArena.DEEP; y <= TrialArena.TOP; y++) {
                    m.set(c.getX() + dx, c.getY() + y, c.getZ() + dz);
                    h = h * 31 + Block.getId(r.getBlockState(m));
                }
            }
        }
        return h;
    }
}
