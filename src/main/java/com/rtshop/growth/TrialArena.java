package com.rtshop.growth;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.DyeColor;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.MultifaceBlock;
import net.minecraft.world.level.block.entity.BannerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * 4.3.0 「공허의 원형 투기장」 (시안 g5 가 — 12-09 00:46 「블레이드는 옛 수련장」, 나머지 넷은 이 방): 반지름 12 의 둥근 돌 마당, 북쪽 끝의 문 (오른쪽 클릭하면 그만둠),
 * 마당 가장자리의 보이지 않는 벽 (밀려나도 떨어지지 않게), 하늘의 보이지 않는 빛. 가디언 시련은 반지름 9 에 빛나는 고리 — 그 밖으로 밀려나면 셈.
 * <p>
 * 4.4.2 직업마다 어울리는 시련 공간 (사용자 12-09 17:04 「검사를 제외한 시련 넷도 직업과 잘 어울리는 테마의 시련 공간을」 · 17:32 답 — 넷 모두 시안 「가」, docs/design/t5):
 * 파이터 「거인의 대장간」 · 가디언 「성문 앞 마당」 · 헌터 「숲속 빈터」 · 소서러 「별 관측탑」.
 * 싸우는 마당 (반지름 12 의 평평한 바닥 · 그 위의 빈 하늘) · 가디언의 반지름 9 고리 · 헌터가 도는 반지름 10 · 둘레의 보이지 않는 벽 (반지름 12.5 ~ 13.5, 높이 4) ·
 * 북쪽 문 · 하늘의 보이지 않는 빛은 그대로 — 꾸밈은 바닥 무늬 · 둘레 · 마당 밖 (반지름 13.5 ~ 22.4) · 하늘 알갱이 (TrialFx) 만 (늘 지킬 규칙: 시련의 어려움이 바뀌지 않게).
 * 마당 안에는 기둥 · 나무 같은 가림막을 두지 않는다 (4.3.0 의 가장자리 부서진 기둥도 마당 밖 꾸밈으로 옮김). 꾸미는 칸은 모두 B.deco 를 거쳐 마당 · 벽을 건드리지 못한다.
 * 한 자리 (slot) 를 여러 시련이 번갈아 쓰므로 세우기 전에 꾸밈이 닿는 통 전체 (반지름 22.5 · 높이 -14 ~ 18) 를 비운다 (clear — 옛 수련장도).
 */
public final class TrialArena {
    private TrialArena() {
    }

    public static final int A = 12;
    public static final double RING = 9.0;
    /** 꾸밈이 닿는 끝 (가로 반지름) · 위 · 아래. */
    public static final int OUT = 21, TOP = 18, DEEP = 14;

    /** 4.4.2 시련 공간의 테마. */
    public enum Theme {
        FORGE("forge"), GATE("gate"), FOREST("forest"), OBSERVATORY("observatory");

        public final String id;

        Theme(String id) {
            this.id = id;
        }
    }

    /** 점검용: 세운 횟수 · 마지막으로 세우는 데 걸린 시간 · 테마마다 뿌린 하늘 알갱이 수. */
    public static int builtForTest;
    public static long lastBuildNanosForTest;
    public static final int[] ambientForTest = new int[Theme.values().length];

    // ------------------------------------------------------------------ 세우기

    /** 다른 시련 (다른 테마 · 옛 수련장) 이 쓰던 자리일 수 있다 — 꾸밈이 닿는 통을 먼저 비운다. */
    public static void clear(ServerLevel level, BlockPos c) {
        BlockState air = Blocks.AIR.defaultBlockState();
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        double lim = (OUT + 1.5) * (OUT + 1.5);
        for (int dx = -OUT - 2; dx <= OUT + 2; dx++) {
            for (int dz = -OUT - 2; dz <= OUT + 2; dz++) {
                if (dx * dx + dz * dz > lim) continue;
                for (int y = -DEEP; y <= TOP; y++) {
                    m.set(c.getX() + dx, c.getY() + y, c.getZ() + dz);
                    if (!level.getBlockState(m).isAir()) level.setBlock(m, air, 2 | 16);
                }
            }
        }
    }

    public static void build(ServerLevel level, BlockPos c, Theme theme) {
        long t0 = System.nanoTime();
        clear(level, c);
        B b = new B(level, c);
        BlockState wall = Blocks.BARRIER.defaultBlockState();
        for (int dx = -A - 2; dx <= A + 2; dx++) {
            for (int dz = -A - 2; dz <= A + 2; dz++) {
                double r = rad(dx, dz);
                if (r > A + 1.5) continue;
                boolean rim = r > A + 0.5;
                b.base(dx, 0, dz, rim ? rim(theme, dx, dz) : floor(theme, dx, dz, r));
                b.base(dx, -1, dz, under(theme, dx, dz));
                if (rim) for (int y = 1; y <= 4; y++) b.base(dx, y, dz, wall);
            }
        }
        switch (theme) {
            case FORGE -> forge(b);
            case GATE -> gate(b);
            case FOREST -> forest(b);
            default -> observatory(b);
        }
        // 북쪽 끝의 문 (자리로만 알아봄 — TrialRoom.door)
        Block door = switch (theme) {
            case FORGE -> Blocks.IRON_DOOR;
            case GATE -> Blocks.DARK_OAK_DOOR;
            case OBSERVATORY -> Blocks.WARPED_DOOR;
            default -> Blocks.SPRUCE_DOOR;
        };
        b.base(0, 1, -A, door.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH)
                .setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.LOWER));
        b.base(0, 2, -A, door.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH)
                .setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.UPPER));
        // 보이지 않는 빛 (기억의 차원은 어둡다 — 4.3.0 그대로, 싸움이 보이는 밝기는 테마와 상관없이 같게)
        BlockState light = Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, 15);
        for (int dx = -9; dx <= 9; dx += 6) for (int dz = -9; dz <= 9; dz += 6) b.base(dx, 7, dz, light);
        b.finish();
        builtForTest++;
        lastBuildNanosForTest = System.nanoTime() - t0;
    }

    /** 놓는 일꾼: base = 마당 · 둘레 · 벽 (4.3.0 짜임), deco = 꾸밈 (마당 · 벽 · 비우는 통 밖은 건드리지 못함), shaped = 이웃에 맞춰 모양을 다시 (쇠창살 · 담). */
    private static final class B {
        final ServerLevel level;
        final BlockPos c;
        final List<BlockPos> shaped = new ArrayList<>();

        B(ServerLevel level, BlockPos c) {
            this.level = level;
            this.c = c;
        }

        void base(int dx, int y, int dz, BlockState s) {
            level.setBlock(c.offset(dx, y, dz), s, 2);
        }

        boolean deco(int dx, int y, int dz, BlockState s) {
            if (!decoOk(dx, y, dz)) return false;
            level.setBlock(c.offset(dx, y, dz), s, 2);
            return true;
        }

        void shaped(int dx, int y, int dz, BlockState s) {
            if (deco(dx, y, dz, s)) shaped.add(c.offset(dx, y, dz));
        }

        /** 잎: 마당 위로 드리우지 않게 (반지름 13 안은 건너뜀) · 다른 것 (줄기) 을 덮지 않게. */
        void leaf(int dx, int y, int dz, BlockState s) {
            if (rad(dx, dz) < 13.0 || !at(dx, y, dz).isAir()) return;
            deco(dx, y, dz, s);
        }

        BlockState at(int dx, int y, int dz) {
            return level.getBlockState(c.offset(dx, y, dz));
        }

        void finish() {
            for (BlockPos p : shaped) level.setBlock(p, Block.updateFromNeighbourShapes(level.getBlockState(p), level, p), 2);
        }
    }

    /** 꾸밈이 놓일 수 있는 칸인가 (싸우는 마당 · 그 위 하늘 · 바닥 · 둘레 · 보이지 않는 벽은 안 됨). */
    public static boolean decoOk(int dx, int y, int dz) {
        double r = rad(dx, dz);
        if (r > OUT + 1.4 || y < -DEEP || y > TOP) return false;
        if (y >= -1 && y <= 0 && r <= A + 1.5) return false;
        if (y >= 1 && r <= A + 0.5) return false;
        return !(y >= 1 && y <= 4 && r <= A + 1.5);
    }

    static double rad(int dx, int dz) {
        return Math.sqrt(dx * dx + dz * dz);
    }

    /** 각도 (도, 0 = 동쪽 · 90 = 남쪽 · 270 = 북쪽 = 문). */
    static double ang(int dx, int dz) {
        double a = Math.toDegrees(Math.atan2(dz, dx));
        return a < 0 ? a + 360 : a;
    }

    /** 칸마다 정해진 0 ~ 1 (세울 때마다 같은 모습). */
    static double h(int x, int z, int salt) {
        long v = x * 0x9E3779B97F4A7C15L ^ z * 0xC2B2AE3D27D4EB4FL ^ (salt + 1L) * 0x165667B19E3779F9L;
        v = (v ^ (v >>> 31)) * 0xBF58476D1CE4E5B9L;
        v = (v ^ (v >>> 27)) * 0x94D049BB133111EBL;
        v ^= v >>> 31;
        return (v >>> 11) * 0x1.0p-53;
    }

    static int px(double deg, double rr) {
        return (int) Math.round(Math.cos(Math.toRadians(deg)) * rr);
    }

    static int pz(double deg, double rr) {
        return (int) Math.round(Math.sin(Math.toRadians(deg)) * rr);
    }

    /** 그 자리에서 가운데를 보는 쪽 (동서남북 중 가까운 쪽). */
    static Direction inward(int x, int z) {
        if (Math.abs(x) >= Math.abs(z)) return x > 0 ? Direction.WEST : Direction.EAST;
        return z > 0 ? Direction.NORTH : Direction.SOUTH;
    }

    /** 꾸밈 하나의 자리: f = 가운데 쪽으로 몇 칸 (음수 = 바깥), s = 옆으로 몇 칸. */
    private record Frame(int x, int z, Direction fwd, Direction right) {
        int wx(int f, int s) {
            return x + fwd.getStepX() * f + right.getStepX() * s;
        }

        int wz(int f, int s) {
            return z + fwd.getStepZ() * f + right.getStepZ() * s;
        }
    }

    private static Frame frame(double deg, double rr) {
        int x = px(deg, rr), z = pz(deg, rr);
        Direction f = inward(x, z);
        return new Frame(x, z, f, f.getClockWise());
    }

    /** 가운데에서 뻗은 빛살 (n 갈래) 위의 칸인가 — 한 칸 너비. */
    static boolean ray(int dx, int dz, int n) {
        for (int i = 0; i < n; i++) {
            double a = Math.PI * 2 * i / n, cs = Math.cos(a), sn = Math.sin(a);
            if (dx * cs + dz * sn > 0 && Math.abs(-dx * sn + dz * cs) < 0.5) return true;
        }
        return false;
    }

    private static BlockState st(Block b) {
        return b.defaultBlockState();
    }

    // ------------------------------------------------------------------ 바닥 · 둘레 · 그 아래

    /** 가디언의 고리 (반지름 9) — 금빛 등불 줄. */
    public static final Block RING_LAMP = Blocks.OCHRE_FROGLIGHT;

    public static boolean ringCell(double r) {
        return r >= RING - 0.5 && r < RING + 0.5;
    }

    /** 헌터가 도는 길 (반지름 10). */
    public static boolean trackCell(double r) {
        return r >= TrialHunter.R - 0.5 && r < TrialHunter.R + 0.6;
    }

    /** 별 관측탑 바닥의 별자리 (별 = 바다 랜턴, 줄 = 빛나는 하늘색 유리 — 아래에 바다 랜턴). */
    static final int[][] STARS = {{3, -5}, {6, -2}, {8, 3}, {2, 6}, {-4, 5}, {-7, 1}, {-5, -6}, {0, -9}, {9, -6}, {-9, -4}};
    private static final java.util.Set<Integer> STAR_SET = new java.util.HashSet<>(), LINE_SET = new java.util.HashSet<>();

    static {
        for (int[] s : STARS) STAR_SET.add(key(s[0], s[1]));
        int[][] loop = {{3, -5}, {6, -2}, {8, 3}, {2, 6}, {-4, 5}, {-7, 1}, {-5, -6}, {3, -5}};
        for (int i = 0; i + 1 < loop.length; i++) {
            for (int k = 0; k <= 20; k++) {
                double t = k / 20.0;
                int x = (int) Math.round(loop[i][0] + (loop[i + 1][0] - loop[i][0]) * t), z = (int) Math.round(loop[i][1] + (loop[i + 1][1] - loop[i][1]) * t);
                if (!STAR_SET.contains(key(x, z))) LINE_SET.add(key(x, z));
            }
        }
    }

    private static int key(int x, int z) {
        return (x + 64) * 256 + (z + 64);
    }

    public static boolean starCell(int dx, int dz) {
        return STAR_SET.contains(key(dx, dz));
    }

    public static boolean lineCell(int dx, int dz) {
        return LINE_SET.contains(key(dx, dz));
    }

    public static int starCountForTest() {
        return STAR_SET.size();
    }

    public static int lineCountForTest() {
        return LINE_SET.size();
    }

    static BlockState floor(Theme t, int dx, int dz, double r) {
        double h = h(dx, dz, 1);
        switch (t) {
            case FORGE -> {
                // 검은 돌 바닥에 빛살처럼 뻗은 주황빛 이음매 (빛나는 버섯불) · 가운데는 쇠 모루 무늬
                if (r < 2.5) return st(((dx + dz) & 1) == 0 ? Blocks.IRON_BLOCK : Blocks.SMOOTH_BASALT);
                if (r > 6.6 && r < 7.4 || r > 3.5 && ray(dx, dz, 8)) return st(Blocks.SHROOMLIGHT);
                return st(Math.floorMod(Math.floorDiv(dx, 2) + Math.floorDiv(dz, 2), 2) == 0 ? Blocks.POLISHED_BLACKSTONE_BRICKS : Blocks.BLACKSTONE);
            }
            case GATE -> {
                // 돌벽돌 마당 · 십자 길 · 고리는 금빛 등불 줄
                if (ringCell(r)) return st(RING_LAMP);
                if (r < 1.5) return st(Blocks.CHISELED_STONE_BRICKS);
                if (Math.abs(dx) <= 1 || Math.abs(dz) <= 1) return st(h < 0.15 ? Blocks.MOSSY_COBBLESTONE : Blocks.COBBLESTONE);
                return st(h < 0.1 ? Blocks.CRACKED_STONE_BRICKS : h < 0.17 ? Blocks.MOSSY_STONE_BRICKS : Blocks.STONE_BRICKS);
            }
            case FOREST -> {
                // 풀밭 · 사냥꾼이 도는 반지름 10 에 흙길
                if (trackCell(r)) return st(h < 0.6 ? Blocks.COARSE_DIRT : Blocks.ROOTED_DIRT);
                return st(h < 0.04 ? Blocks.PODZOL : Blocks.GRASS_BLOCK);   // 흙길이 또렷하게 — 마당 안의 흙 얼룩은 적게
            }
            default -> {
                // 짙은 돌 바닥에 빛나는 별자리 무늬
                if (starCell(dx, dz)) return st(Blocks.SEA_LANTERN);
                if (lineCell(dx, dz)) return st(Blocks.LIGHT_BLUE_STAINED_GLASS);
                return st(((dx + dz) & 1) == 0 ? Blocks.POLISHED_DEEPSLATE : Blocks.DEEPSLATE_TILES);
            }
        }
    }

    static BlockState rim(Theme t, int dx, int dz) {
        double h = h(dx, dz, 2);
        return switch (t) {
            case FORGE -> st(Blocks.POLISHED_BASALT);
            case GATE -> st(h < 0.2 ? Blocks.MOSSY_STONE_BRICKS : Blocks.STONE_BRICKS);
            case FOREST -> st(h < 0.45 ? Blocks.MOSS_BLOCK : Blocks.GRASS_BLOCK);
            default -> st(Blocks.DEEPSLATE_BRICKS);
        };
    }

    static BlockState under(Theme t, int dx, int dz) {
        return switch (t) {
            case FORGE -> st(Blocks.BLACKSTONE);
            case GATE -> st(Blocks.STONE);
            case FOREST -> st(Blocks.DIRT);
            default -> st(lineCell(dx, dz) ? Blocks.SEA_LANTERN : Blocks.DEEPSLATE);
        };
    }

    // ------------------------------------------------------------------ 파이터 「거인의 대장간」

    static final double[] FURNACES = {20, 80, 140, 200, 260, 320}, ANVILS = {50, 170, 290}, GANTRIES = {110, 230, 350};
    static final double FURNACE_R = 15, ANVIL_R = 14.5, GANTRY_R = 16;

    /** 둘레에 용광로 여섯 · 모루 셋 · 사슬을 매단 기중기 셋, 밖은 용암 웅덩이 (현무암 섬 · 기둥, 바깥 가장자리는 거친 현무암 — 용암이 흘러넘치지 않게 둘러쌈). */
    private static void forge(B b) {
        BlockState lava = st(Blocks.LAVA), basalt = st(Blocks.BASALT), black = st(Blocks.BLACKSTONE), magma = st(Blocks.MAGMA_BLOCK);
        for (int dx = -OUT - 1; dx <= OUT + 1; dx++) {
            for (int dz = -OUT - 1; dz <= OUT + 1; dz++) {
                double r = rad(dx, dz);
                if (r <= A + 1.5 || r > OUT) continue;
                double h = h(dx, dz, 3);
                b.deco(dx, -1, dz, black);
                if (r <= 16.5) {
                    b.deco(dx, 0, dz, h < 0.1 ? magma : st(h < 0.45 ? Blocks.POLISHED_BLACKSTONE : Blocks.BLACKSTONE));
                } else if (r <= 19.5) {
                    if (h < 0.16) {
                        b.deco(dx, 0, dz, basalt);
                        if (h < 0.06) for (int y = 1, n = 1 + (int) (h(dx, dz, 4) * 4); y <= n; y++) b.deco(dx, y, dz, basalt);
                    } else b.deco(dx, 0, dz, h < 0.22 ? magma : lava);
                } else {
                    b.deco(dx, 0, dz, basalt);
                    for (int y = 1, n = (int) (h(dx, dz, 5) * 3.2); y <= n; y++) b.deco(dx, y, dz, ((y + dx) & 1) == 0 ? basalt : black);
                }
            }
        }
        for (double a : FURNACES) furnace(b, frame(a, FURNACE_R));
        for (double a : ANVILS) anvil(b, frame(a, ANVIL_R));
        for (double a : GANTRIES) gantry(b, frame(a, GANTRY_R));
    }

    /** 용광로: 검은 벽돌 3 × 2, 앞에 불이 켜진 용광로 둘 (가운데를 봄), 뒤에 굴뚝 · 맨 위 모닥불 (긴 연기). */
    private static void furnace(B b, Frame f) {
        BlockState br = st(Blocks.POLISHED_BLACKSTONE_BRICKS);
        BlockState fur = st(Blocks.BLAST_FURNACE).setValue(BlockStateProperties.HORIZONTAL_FACING, f.fwd()).setValue(BlockStateProperties.LIT, true);
        for (int y = 1; y <= 4; y++) {
            for (int s = -1; s <= 1; s++) {
                for (int k = -1; k <= 0; k++) {
                    if (y == 4 && s != 0) continue;
                    b.deco(f.wx(k, s), y, f.wz(k, s), k == 0 && s == 0 && y <= 2 ? fur : br);
                }
            }
        }
        for (int y = 5; y <= 7; y++) b.deco(f.wx(-1, 0), y, f.wz(-1, 0), br);
        b.deco(f.wx(-1, 0), 8, f.wz(-1, 0), st(Blocks.CAMPFIRE).setValue(CampfireBlock.LIT, true).setValue(CampfireBlock.SIGNAL_FIRE, true));
    }

    /** 모루 자리: 모루 · 용암 가마솥 (담금질) · 숫돌 · 뒤에 쇠 더미와 사슬 등불. */
    private static void anvil(B b, Frame f) {
        b.deco(f.wx(0, 0), 1, f.wz(0, 0), st(Blocks.ANVIL).setValue(BlockStateProperties.HORIZONTAL_FACING, f.right()));
        b.deco(f.wx(0, -1), 1, f.wz(0, -1), st(Blocks.LAVA_CAULDRON));
        b.deco(f.wx(0, 1), 1, f.wz(0, 1), st(Blocks.GRINDSTONE).setValue(BlockStateProperties.ATTACH_FACE, AttachFace.FLOOR)
                .setValue(BlockStateProperties.HORIZONTAL_FACING, f.fwd()));
        b.deco(f.wx(-1, 0), 1, f.wz(-1, 0), st(Blocks.IRON_BLOCK));
        b.deco(f.wx(-1, 0), 2, f.wz(-1, 0), st(Blocks.CHAIN));
        b.deco(f.wx(-1, 0), 3, f.wz(-1, 0), st(Blocks.LANTERN));
    }

    /** 기중기: 높은 기둥 · 마당 쪽으로 뻗은 팔 · 길이가 다른 사슬 셋 (가운데 것 끝에 등불). */
    private static void gantry(B b, Frame f) {
        BlockState post = st(Blocks.POLISHED_BLACKSTONE), beam = st(Blocks.POLISHED_BLACKSTONE_BRICKS), chain = st(Blocks.CHAIN);
        for (int y = 1; y <= 9; y++) b.deco(f.wx(0, 0), y, f.wz(0, 0), post);
        int[] len = {0, 3, 5, 2};
        for (int k = 1; k <= 3; k++) {
            b.deco(f.wx(k, 0), 9, f.wz(k, 0), beam);
            for (int y = 8; y > 8 - len[k]; y--) b.deco(f.wx(k, 0), y, f.wz(k, 0), chain);
        }
        b.deco(f.wx(2, 0), 8 - len[2], f.wz(2, 0), st(Blocks.LANTERN).setValue(BlockStateProperties.HANGING, true));
    }

    // ------------------------------------------------------------------ 가디언 「성문 앞 마당」

    static final double[] TOWERS = {45, 135, 225, 315}, BANNERS = {0, 90, 180};
    static final double TOWER_R = 16.4, TOWER_SIZE = 2.6;

    /** 성벽의 꼭대기 높이 (성문 위는 높게). */
    static int wallTop(int dx, int dz) {
        return dz < 0 && Math.abs(dx) <= 4 ? 9 : 7;
    }

    /** 둘레는 성가퀴가 있는 성벽 (두 칸 두께) · 네 모퉁이 탑 · 푸른 방패 깃발, 북쪽에 내린 쇠창살 성문 (뒤에 닫힌 나무 문). */
    private static void gate(B b) {
        for (int dx = -17; dx <= 17; dx++) {
            for (int dz = -17; dz <= 17; dz++) {
                double r = rad(dx, dz);
                if (r <= A + 1.5 || r > 16.5) continue;
                b.deco(dx, -1, dz, st(Blocks.STONE));
                if (r <= 14.5) {
                    b.deco(dx, 0, dz, st(Blocks.STONE_BRICKS));
                    continue;
                }
                int top = wallTop(dx, dz);
                for (int y = 0; y <= top; y++) b.deco(dx, y, dz, wallBlock(dx, y, dz));
                int idx = (int) Math.floor(Math.toRadians(ang(dx, dz)) * 16.0);
                if (r > 15.5 && (idx & 1) == 0) b.deco(dx, top + 1, dz, st(Blocks.STONE_BRICKS));
            }
        }
        // 성문: 안쪽 겹은 내린 쇠창살, 바깥 겹은 닫힌 나무 문
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -17; dz <= -14; dz++) {
                double r = rad(dx, dz);
                if (r <= 14.5 || r > 16.5) continue;
                for (int y = 1; y <= 5; y++) {
                    if (r <= 15.5) b.shaped(dx, y, dz, st(Blocks.IRON_BARS));
                    else b.deco(dx, y, dz, st(Blocks.DARK_OAK_PLANKS));
                }
            }
        }
        // 성문 양옆 등불
        b.deco(-3, 1, -14, st(Blocks.LANTERN));
        b.deco(3, 1, -14, st(Blocks.LANTERN));
        // 네 모퉁이 탑
        for (double a : TOWERS) tower(b, a);
        // 푸른 방패 깃발 (동 · 남 · 서, 성문 위)
        for (double a : BANNERS) {
            int x = px(a, 14), z = pz(a, 14);
            banner(b, x, 5, z, inward(x, z));
        }
        banner(b, 0, 7, -14, Direction.SOUTH);
        // 성벽 위 등불 · 안쪽 벽의 횃불
        for (double a = 15; a < 360; a += 30) {
            if (Math.abs(a - 270) < 20) continue;
            boolean nearTower = false;
            for (double t : TOWERS) nearTower |= Math.abs(a - t) < 12;
            if (nearTower) continue;
            int x = px(a, 14.9), z = pz(a, 14.9);
            if (rad(x, z) > 14.5 && rad(x, z) <= 15.5) b.deco(x, wallTop(x, z) + 1, z, st(Blocks.LANTERN));
        }
        for (double a : new double[]{20, 70, 110, 160, 200, 250, 290, 340}) {
            int x = px(a, 14.2), z = pz(a, 14.2);
            Direction d = inward(x, z);
            if (rad(x, z) > 14.5) continue;
            if (b.at(x - d.getStepX(), 3, z - d.getStepZ()).isAir() || !b.at(x, 3, z).isAir()) continue;
            b.deco(x, 3, z, st(Blocks.WALL_TORCH).setValue(BlockStateProperties.HORIZONTAL_FACING, d));
        }
    }

    private static BlockState wallBlock(int dx, int y, int dz) {
        double h = h(dx * 31 + y, dz, 6);
        return st(h < 0.08 ? Blocks.CRACKED_STONE_BRICKS : h < 0.16 ? Blocks.MOSSY_STONE_BRICKS : Blocks.STONE_BRICKS);
    }

    private static void tower(B b, double a) {
        double cx = Math.cos(Math.toRadians(a)) * TOWER_R, cz = Math.sin(Math.toRadians(a)) * TOWER_R;
        for (int dx = (int) Math.floor(cx - 3); dx <= (int) Math.ceil(cx + 3); dx++) {
            for (int dz = (int) Math.floor(cz - 3); dz <= (int) Math.ceil(cz + 3); dz++) {
                double d = Math.hypot(dx - cx, dz - cz);
                if (d > TOWER_SIZE || rad(dx, dz) <= A + 1.5) continue;
                b.deco(dx, -1, dz, st(Blocks.STONE));
                for (int y = 0; y <= 11; y++) b.deco(dx, y, dz, wallBlock(dx, y, dz));
                if (d > 1.6 && ((dx + dz) & 1) == 0) b.deco(dx, 12, dz, st(Blocks.STONE_BRICKS));
            }
        }
        int tx = (int) Math.round(cx), tz = (int) Math.round(cz);
        b.deco(tx, 12, tz, st(Blocks.LANTERN));
        // 가운데 쪽 벽면의 깃발 (성벽 꼭대기 (7) 위 — 그 아래는 성벽과 붙어 있음)
        Direction in = inward(tx, tz);
        int x = tx, z = tz;
        for (int i = 0; i < 5 && Math.hypot(x - cx, z - cz) <= TOWER_SIZE; i++) {
            x += in.getStepX();
            z += in.getStepZ();
        }
        banner(b, x, 9, z, in);
    }

    /** 푸른 방패 깃발 (금빛 마름모 · 금빛 테두리) — 뒤 칸이 벽일 때만. */
    private static void banner(B b, int x, int y, int z, Direction facing) {
        if (b.at(x - facing.getStepX(), y, z - facing.getStepZ()).isAir() || !b.at(x, y, z).isAir()) return;
        if (!b.deco(x, y, z, st(Blocks.BLUE_WALL_BANNER).setValue(BlockStateProperties.HORIZONTAL_FACING, facing))) return;
        if (b.level.getBlockEntity(b.c.offset(x, y, z)) instanceof BannerBlockEntity be) {
            CompoundTag t = new CompoundTag();
            ListTag pats = new ListTag();
            pats.add(pattern("mr", DyeColor.YELLOW));
            pats.add(pattern("bo", DyeColor.YELLOW));
            t.put("Patterns", pats);
            be.load(t);
            be.setChanged();
        }
    }

    private static CompoundTag pattern(String id, DyeColor color) {
        CompoundTag p = new CompoundTag();
        p.putString("Pattern", id);
        p.putInt("Color", color.getId());
        return p;
    }

    // ------------------------------------------------------------------ 헌터 「숲속 빈터」

    /** 둘레는 키 큰 참나무 · 가문비 숲 (잎은 마당 위로 드리우지 않음), 고사리 · 버섯 · 풀 · 쓰러진 통나무 · 줄기의 빛 이끼. */
    private static void forest(B b) {
        for (int dx = -OUT - 1; dx <= OUT + 1; dx++) {
            for (int dz = -OUT - 1; dz <= OUT + 1; dz++) {
                double r = rad(dx, dz);
                if (r <= A + 1.5 || r > OUT + 1) continue;
                double h = h(dx, dz, 7);
                b.deco(dx, -1, dz, st(Blocks.DIRT));
                b.deco(dx, 0, dz, st(h < 0.2 ? Blocks.PODZOL : h < 0.27 ? Blocks.COARSE_DIRT : h < 0.35 ? Blocks.MOSS_BLOCK : Blocks.GRASS_BLOCK));
            }
        }
        // 나무: 안쪽 줄 (15 그루 · 참나무와 가문비 번갈아) · 바깥 줄 (18 그루 · 거의 가문비)
        for (int i = 0; i < 15; i++) {
            double a = i * 24 + (h(i, 0, 8) - 0.5) * 10, rr = 15.6 + (h(i, 1, 8) - 0.5) * 1.2;
            int x = px(a, rr), z = pz(a, rr);
            tree(b, x, z, i % 2 == 1, i);
            if (i % 2 == 0) lichen(b, x, z);
        }
        for (int i = 0; i < 18; i++) {
            double a = i * 20 + 10 + (h(i, 2, 8) - 0.5) * 8, rr = 18.6 + (h(i, 3, 8) - 0.5) * 1.2;
            tree(b, px(a, rr), pz(a, rr), h(i, 4, 8) > 0.25, 100 + i);
        }
        fallen(b, 40, 14.6);
        fallen(b, 160, 14.6);
        fallen(b, 300, 14.6);
        // 풀 · 고사리 · 버섯 · 꽃
        for (int dx = -OUT - 1; dx <= OUT + 1; dx++) {
            for (int dz = -OUT - 1; dz <= OUT + 1; dz++) {
                double r = rad(dx, dz);
                if (r <= A + 1.5 || r > OUT + 1 || !b.at(dx, 1, dz).isAir()) continue;
                BlockState g = b.at(dx, 0, dz);
                double h = h(dx, dz, 9);
                boolean up = b.at(dx, 2, dz).isAir();
                if (g.is(Blocks.PODZOL)) {
                    if (h < 0.1) b.deco(dx, 1, dz, st(Blocks.BROWN_MUSHROOM));
                    else if (h < 0.16) b.deco(dx, 1, dz, st(Blocks.RED_MUSHROOM));
                    else if (h < 0.42) b.deco(dx, 1, dz, st(Blocks.FERN));
                } else if (g.is(Blocks.MOSS_BLOCK)) {
                    if (h < 0.5) b.deco(dx, 1, dz, st(Blocks.MOSS_CARPET));
                } else if (g.is(Blocks.GRASS_BLOCK) || g.is(Blocks.COARSE_DIRT)) {
                    if (h < 0.16) b.deco(dx, 1, dz, st(Blocks.FERN));
                    else if (h < 0.3) b.deco(dx, 1, dz, st(Blocks.GRASS));
                    else if (h < 0.35 && up) twoHigh(b, dx, dz, Blocks.LARGE_FERN);
                    else if (h < 0.38 && up) twoHigh(b, dx, dz, Blocks.TALL_GRASS);
                    else if (h < 0.395) b.deco(dx, 1, dz, st(Blocks.LILY_OF_THE_VALLEY));
                    else if (h < 0.41) b.deco(dx, 1, dz, st(Blocks.SWEET_BERRY_BUSH).setValue(BlockStateProperties.AGE_3, 3));
                }
            }
        }
    }

    private static void twoHigh(B b, int dx, int dz, Block plant) {
        if (!decoOk(dx, 1, dz) || !decoOk(dx, 2, dz)) return;
        b.deco(dx, 1, dz, st(plant).setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.LOWER));
        b.deco(dx, 2, dz, st(plant).setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.UPPER));
    }

    /** 키 큰 가문비 (줄기 9 ~ 13, 원뿔 잎) 또는 참나무 (줄기 6 ~ 8, 둥근 잎). 잎은 썩지 않게. */
    private static void tree(B b, int x, int z, boolean spruce, int seed) {
        if (rad(x, z) < A + 2.5) return;
        if (spruce) {
            int top = 9 + (int) (h(seed, 3, 10) * 5);
            BlockState leaf = st(Blocks.SPRUCE_LEAVES).setValue(LeavesBlock.PERSISTENT, true);
            b.deco(x, 0, z, st(Blocks.PODZOL));
            for (int y = 1; y <= top; y++) b.deco(x, y, z, st(Blocks.SPRUCE_LOG));
            for (int y = 3; y <= top + 1; y++) {
                int k = top + 1 - y;
                int rr = k == 0 ? 0 : k % 2 == 1 ? Math.min(3, 1 + k / 3) : Math.max(1, Math.min(3, k / 3));
                for (int ox = -rr; ox <= rr; ox++) {
                    for (int oz = -rr; oz <= rr; oz++) {
                        if (ox * ox + oz * oz > rr * rr + (rr > 1 ? 1 : 0)) continue;
                        if (ox == 0 && oz == 0 && y <= top) continue;
                        b.leaf(x + ox, y, z + oz, leaf);
                    }
                }
            }
        } else {
            int top = 6 + (int) (h(seed, 4, 10) * 3);
            BlockState leaf = st(Blocks.OAK_LEAVES).setValue(LeavesBlock.PERSISTENT, true);
            for (int y = 1; y <= top; y++) b.deco(x, y, z, st(Blocks.OAK_LOG));
            for (int oy = -2; oy <= 2; oy++) {
                for (int ox = -3; ox <= 3; ox++) {
                    for (int oz = -3; oz <= 3; oz++) {
                        double d = ox * ox + oz * oz + oy * oy * 1.8;
                        if (d > 9.6 || d > 7 && h(x + ox, (top + oy) * 7 + z + oz, 11) < 0.35) continue;
                        if (ox == 0 && oz == 0 && oy <= 0) continue;
                        b.leaf(x + ox, top + oy, z + oz, leaf);
                    }
                }
            }
        }
    }

    /** 쓰러진 통나무 (이끼가 덮임). */
    private static void fallen(B b, double a, double rr) {
        Frame f = frame(a, rr);
        BlockState log = st(Blocks.OAK_LOG).setValue(BlockStateProperties.AXIS, f.right().getAxis());
        for (int s = -2; s <= 1; s++) {
            if (b.deco(f.wx(0, s), 1, f.wz(0, s), log) && s < 1 && h(f.wx(0, s), f.wz(0, s), 12) < 0.7)
                b.deco(f.wx(0, s), 2, f.wz(0, s), st(Blocks.MOSS_CARPET));
        }
    }

    /** 줄기의 마당 쪽 면에 빛 이끼 (은은한 빛). */
    private static void lichen(B b, int x, int z) {
        Direction in = inward(x, z);
        for (int y = 2; y <= 3; y++) {
            int lx = x + in.getStepX(), lz = z + in.getStepZ();
            if (b.at(lx, y, lz).isAir() && b.at(x, y, z).is(BlockTags.LOGS))
                b.deco(lx, y, lz, st(Blocks.GLOW_LICHEN).setValue(MultifaceBlock.getFaceProperty(in.getOpposite()), true));
        }
    }

    // ------------------------------------------------------------------ 소서러 「별 관측탑」

    static final double[] PILLARS = {30, 90, 150, 210, 330};
    static final double PILLAR_R = 14.6;

    /** 탑 꼭대기: 둘레 밖의 난간 받침 · 구리 기둥 다섯 (자수정 관) · 동쪽의 큰 망원경, 바닥 아래로 이어진 탑의 몸 (푸른 빛 창). */
    private static void observatory(B b) {
        BlockState bricks = st(Blocks.DEEPSLATE_BRICKS), pol = st(Blocks.POLISHED_DEEPSLATE);
        for (int dx = -16; dx <= 16; dx++) {
            for (int dz = -16; dz <= 16; dz++) {
                double r = rad(dx, dz);
                // 탑의 몸 (바닥 아래 · 두 칸 두께)
                if (r > A - 0.5 && r <= A + 1.5) {
                    boolean outer = r > A + 0.5;
                    int ai = (int) Math.round(ang(dx, dz) / 15.0);
                    for (int y = -DEEP + 1; y <= -2; y++) {
                        boolean win = (y == -5 || y == -6 || y == -10 || y == -11) && ai % 3 == 0;
                        b.deco(dx, y, dz, win ? st(outer ? Blocks.LIGHT_BLUE_STAINED_GLASS : Blocks.SEA_LANTERN) : bricks);
                    }
                }
                // 아래로 갈수록 넓어지는 탑의 발
                if (r > A - 0.5 && r <= A + 2.5) for (int y = -DEEP; y <= -DEEP + 1; y++) b.deco(dx, y, dz, bricks);
                // 둘레 밖의 받침 · 난간
                if (r > A + 1.5 && r <= 15.0) {
                    b.deco(dx, 0, dz, pol);
                    b.deco(dx, -1, dz, bricks);
                    if (r <= 14.5) b.deco(dx, -2, dz, bricks);
                    if (r > 14.2) b.shaped(dx, 1, dz, st(Blocks.POLISHED_DEEPSLATE_WALL));
                }
            }
        }
        // 구리 기둥 다섯 · 꼭대기에 자수정
        for (double a : PILLARS) {
            int x = px(a, PILLAR_R), z = pz(a, PILLAR_R);
            b.deco(x, 0, z, pol);
            for (int y = 1; y <= 6; y++) b.deco(x, y, z, st(Blocks.WAXED_OXIDIZED_CUT_COPPER));
            b.deco(x, 7, z, st(Blocks.AMETHYST_BLOCK));
            b.deco(x, 8, z, st(Blocks.AMETHYST_CLUSTER).setValue(BlockStateProperties.FACING, Direction.UP));
            for (Direction d : Direction.Plane.HORIZONTAL) b.deco(x + d.getStepX(), 7, z + d.getStepZ(), st(Blocks.LARGE_AMETHYST_BUD).setValue(BlockStateProperties.FACING, d));
        }
        // 북쪽 문 뒤의 들어오는 아치 (구리 기둥 둘 · 자수정 머릿돌 · 넋 등불) — 기둥 다섯이 비워 둔 북쪽 자리
        BlockState cu = st(Blocks.WAXED_OXIDIZED_CUT_COPPER);
        for (int y = 1; y <= 5; y++) {
            b.deco(-2, y, -14, cu);
            b.deco(2, y, -14, cu);
        }
        for (int x = -2; x <= 2; x++) b.deco(x, 6, -14, x == 0 ? st(Blocks.AMETHYST_BLOCK) : pol);
        b.deco(0, 7, -14, st(Blocks.AMETHYST_CLUSTER).setValue(BlockStateProperties.FACING, Direction.UP));
        b.deco(0, 5, -14, st(Blocks.SOUL_LANTERN).setValue(BlockStateProperties.HANGING, true));
        telescope(b);
    }

    /** 큰 망원경 (동쪽 받침 위): 구리 다리 셋 · 받침 기둥 · 하늘로 비스듬히 오르는 구리 통 (계단으로 매끈하게) · 끝의 렌즈. */
    private static void telescope(B b) {
        BlockState pol = st(Blocks.POLISHED_DEEPSLATE), bricks = st(Blocks.DEEPSLATE_BRICKS), copper = st(Blocks.WAXED_CUT_COPPER);
        for (int x = 15; x <= 19; x++) {
            for (int z = -1; z <= 1; z++) {
                b.deco(x, 0, z, pol);
                b.deco(x, -1, z, bricks);
            }
        }
        BlockState rod = st(Blocks.LIGHTNING_ROD).setValue(BlockStateProperties.FACING, Direction.UP);
        b.deco(17, 1, -1, rod);
        b.deco(17, 1, 1, rod);
        b.deco(19, 1, 0, rod);
        b.deco(18, 1, 0, st(Blocks.WAXED_COPPER_BLOCK));
        b.deco(18, 2, 0, st(Blocks.WAXED_COPPER_BLOCK));
        BlockState under = st(Blocks.WAXED_CUT_COPPER_STAIRS).setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.EAST).setValue(BlockStateProperties.HALF, Half.BOTTOM);
        BlockState over = st(Blocks.WAXED_CUT_COPPER_STAIRS).setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.WEST).setValue(BlockStateProperties.HALF, Half.TOP);
        for (int i = 0; i < 5; i++) {
            b.deco(17 + i, 3 + i, 0, copper);
            if (i > 0) b.deco(17 + i, 2 + i, 0, under);
            if (i < 4) b.deco(17 + i, 4 + i, 0, over);
        }
        b.deco(22, 8, 0, st(Blocks.LIGHT_BLUE_STAINED_GLASS));
    }

    // ------------------------------------------------------------------ 하늘 알갱이

    /** 시련 시계마다 (TrialRoom.tick): 대장간 = 용암 · 용광로 · 마당 가장자리의 불티, 숲 = 반딧불이, 관측탑 = 하늘의 별빛 · 바닥 별의 반짝임 · 가끔 별똥별. 성문은 조용히. */
    public static void ambient(ServerLevel level, BlockPos c, Theme theme, long now) {
        if (theme == null) return;
        RandomSource rnd = level.random;
        switch (theme) {
            case FORGE -> {
                if (now % 2 == 0) {
                    double a = rnd.nextDouble() * Math.PI * 2, r = 16.8 + rnd.nextDouble() * 2.6;
                    emit(level, c, theme, TrialFx.EMBER.get(), Math.cos(a) * r, 1.0, Math.sin(a) * r);
                }
                if (now % 5 == 0) {
                    Frame f = frame(FURNACES[rnd.nextInt(FURNACES.length)], FURNACE_R);
                    emit(level, c, theme, TrialFx.EMBER.get(), f.x() + f.fwd().getStepX() * 0.62, 1.3 + rnd.nextDouble() * 1.2, f.z() + f.fwd().getStepZ() * 0.62);
                }
                if (now % 5 == 0) {
                    double a = rnd.nextDouble() * Math.PI * 2, r = 10 + rnd.nextDouble() * 3;
                    emit(level, c, theme, TrialFx.EMBER.get(), Math.cos(a) * r, 3 + rnd.nextDouble() * 6, Math.sin(a) * r);
                }
            }
            case FOREST -> {
                if (now % 3 == 0) {
                    double a = rnd.nextDouble() * Math.PI * 2, r = 12.5 + rnd.nextDouble() * 8;
                    emit(level, c, theme, TrialFx.FIREFLY.get(), Math.cos(a) * r, 0.8 + rnd.nextDouble() * 4.5, Math.sin(a) * r);
                }
                if (now % 10 == 0) {
                    double a = rnd.nextDouble() * Math.PI * 2, r = 2 + rnd.nextDouble() * 9;
                    emit(level, c, theme, TrialFx.FIREFLY.get(), Math.cos(a) * r, 1.0 + rnd.nextDouble() * 2.5, Math.sin(a) * r);
                }
            }
            case OBSERVATORY -> {
                {
                    double a = rnd.nextDouble() * Math.PI * 2, r = 10 + rnd.nextDouble() * 26;
                    emit(level, c, theme, TrialFx.TWINKLE.get(), Math.cos(a) * r, 10 + rnd.nextDouble() * 20, Math.sin(a) * r);
                }
                if (now % 12 == 0) {
                    int[] s = STARS[rnd.nextInt(STARS.length)];
                    emit(level, c, theme, TrialFx.TWINKLE.get(), s[0], 1.5 + rnd.nextDouble() * 0.4, s[1]);
                }
                if (now % 140 == 37) meteor(level, c, rnd);
            }
            default -> {
            }
        }
    }

    /** 가까운 사람에게 (멀어도 보이게) 하나 — x · z 는 가운데 칸의 모서리 기준. */
    private static void emit(ServerLevel level, BlockPos c, Theme theme, ParticleOptions p, double x, double y, double z) {
        ambientForTest[theme.ordinal()]++;
        double wx = c.getX() + 0.5 + x, wy = c.getY() + y, wz = c.getZ() + 0.5 + z;
        for (ServerPlayer sp : level.players()) {
            if (sp.distanceToSqr(wx, wy, wz) < 96 * 96) level.sendParticles(sp, p, true, wx, wy, wz, 1, 0.05, 0.05, 0.05, 0.0);
        }
    }

    /** 별똥별: 멀리 높은 하늘에서 비스듬히 떨어지는 빛줄기. */
    private static void meteor(ServerLevel level, BlockPos c, RandomSource rnd) {
        double a = rnd.nextDouble() * Math.PI * 2, r = 26 + rnd.nextDouble() * 14, y = 26 + rnd.nextDouble() * 12;
        double sx = Math.cos(a) * r, sz = Math.sin(a) * r;
        double ta = a + (rnd.nextBoolean() ? 1 : -1) * (0.5 + rnd.nextDouble() * 0.4);
        double dx = Math.cos(ta) * r - sx, dz = Math.sin(ta) * r - sz, dy = -6 - rnd.nextDouble() * 6;
        double len = Math.sqrt(dx * dx + dy * dy + dz * dz);
        dx /= len;
        dy /= len;
        dz /= len;
        ambientForTest[Theme.OBSERVATORY.ordinal()]++;
        for (ServerPlayer sp : level.players()) {
            if (sp.distanceToSqr(c.getX(), c.getY(), c.getZ()) > 96 * 96) continue;
            for (int i = 0; i < 16; i++) {
                double t = i * 0.6;
                level.sendParticles(sp, ParticleTypes.END_ROD, true, c.getX() + 0.5 + sx + dx * t, c.getY() + y + dy * t, c.getZ() + 0.5 + sz + dz * t, 0, dx, dy, dz, 0.9);
            }
        }
    }

    static BlockPos door(BlockPos c) {
        return c.offset(0, 1, -A);
    }

    static Vec3 start(BlockPos c) {
        return new Vec3(c.getX() + 0.5, c.getY() + 1, c.getZ() - 6.5);
    }

    static Vec3 masterStart(BlockPos c) {
        return new Vec3(c.getX() + 0.5, c.getY() + 1, c.getZ() + 5.5);
    }

    /** 시련관의 공통 준비: 자리 · 체력 · 밀리지 않음 · 스스로 움직이지 않음 (모든 움직임은 시련이 정함). */
    static <T extends Mob> T prep(T m, BlockPos c, float hp) {
        Vec3 at = masterStart(c);
        m.moveTo(at.x, at.y, at.z, 180F, 0F);
        m.getAttribute(Attributes.MAX_HEALTH).setBaseValue(hp);
        m.setHealth(hp);
        if (m.getAttribute(Attributes.KNOCKBACK_RESISTANCE) != null) m.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1.0);
        m.setNoAi(true);
        return m;
    }

    /** 보이기만 하는 장비 (공격력 · 방어를 더하지 않음 — 빈 AttributeModifiers). */
    static ItemStack plain(Item item) {
        ItemStack s = new ItemStack(item);
        s.getOrCreateTag().put("AttributeModifiers", new ListTag());
        return s;
    }

    static void hold(Mob m, ItemStack main, ItemStack off) {
        m.setItemSlot(EquipmentSlot.MAINHAND, main);
        m.setDropChance(EquipmentSlot.MAINHAND, 0F);
        if (off != null) {
            m.setItemSlot(EquipmentSlot.OFFHAND, off);
            m.setDropChance(EquipmentSlot.OFFHAND, 0F);
        }
    }

    /** 그쪽을 바라본다. */
    static void face(Mob m, double x, double z) {
        float yaw = (float) (Math.toDegrees(Math.atan2(z - m.getZ(), x - m.getX())) - 90.0);
        m.setYRot(yaw);
        m.setYHeadRot(yaw);
        m.setYBodyRot(yaw);
    }

    /** 그쪽으로 한 걸음 (마당 안에서만, 높이는 그대로). */
    static void step(Mob m, BlockPos c, double tx, double tz, double speed) {
        double dx = tx - m.getX(), dz = tz - m.getZ(), d = Math.sqrt(dx * dx + dz * dz);
        if (d < 1e-3) return;
        double s = Math.min(speed, d);
        double nx = m.getX() + dx / d * s, nz = m.getZ() + dz / d * s;
        double cx = c.getX() + 0.5, cz = c.getZ() + 0.5, rr = Math.sqrt((nx - cx) * (nx - cx) + (nz - cz) * (nz - cz));
        if (rr > A - 1.0) {
            nx = cx + (nx - cx) / rr * (A - 1.0);
            nz = cz + (nz - cz) / rr * (A - 1.0);
        }
        m.setPos(nx, c.getY() + 1, nz);
    }

    static double flat(Entity a, double x, double z) {
        double dx = a.getX() - x, dz = a.getZ() - z;
        return Math.sqrt(dx * dx + dz * dz);
    }

    /** 가운데에서 얼마나 떨어졌나 (가로). */
    static double fromCenter(Entity e, BlockPos c) {
        return flat(e, c.getX() + 0.5, c.getZ() + 0.5);
    }

    static void dust(ServerLevel level, Entity e, net.minecraft.core.particles.ParticleOptions p, int n, double up) {
        level.sendParticles(p, e.getX(), e.getY() + up, e.getZ(), n, 0.35, 0.35, 0.35, 0.02);
    }

    static void flash(ServerLevel level, Entity e) {
        level.sendParticles(ParticleTypes.FLASH, e.getX(), e.getY() + 1.2, e.getZ(), 1, 0, 0, 0, 0);
    }

    /** 시련 장비 한 벌 (발 · 다리 · 몸 · 머리 순, TrialRoom.mark). */
    static void armor(ServerPlayer p, Item boots, Item legs, Item chest, Item helmet) {
        Item[] a = {boots, legs, chest, helmet};
        for (int i = 0; i < 4; i++) {
            ItemStack s = new ItemStack(a[i]);
            TrialRoom.mark(s);
            p.getInventory().armor.set(i, s);
        }
    }

    static void give(ServerPlayer p, int slot, ItemStack s) {
        TrialRoom.mark(s);
        p.getInventory().items.set(slot, s);
    }
}
