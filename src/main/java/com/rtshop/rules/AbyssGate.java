package com.rtshop.rules;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * 3.93.0 (사용자 12-01 SA-1 "spiral abyss 포탈 설치 시 「이 포탈을 마을의 하나뿐인 …」 식의 문구가 나옴" — 그런데 문은 열리지 않음):
 * 나선 비경의 문은 그 모드(Spiral Abyss)가 **여는 블록을 놓는 순간에만**, 문틀이 한 칸도 틀리지 않았을 때만 연다
 * (그 모드의 AbyssPortalFrame.validFrame — 가로 5 · 세로 6, 조각마다 방향 · 위아래까지 정해져 있다). 틀 모양을 알려 주던 그 모드의 일지 창은
 * 3.84 부터 꺼 두었으므로(noAbyssJournal) 손으로는 맞추기 어렵다 → 운영자 명령어 {@code /rtshop abyss portal build} 가 틀을 맞춰 짓거나 고쳐서 연다.
 *
 * 그 모드의 클래스를 직접 부르지 않는다 (없어도 켜져야 한다): 블록은 이름으로 찾고, 속성은 글자로 맞춘다.
 * 문을 여는 것은 여는 블록의 {@code setPlacedBy}(바닐라 메서드, 그 모드가 덮어씀)를 불러서 그 모드가 스스로 하게 한다.
 */
public final class AbyssGate {
    private AbyssGate() {
    }

    public static final String HORIZONTAL = "spiral_abyss:abyss_gate_horizontal", CURVE = "spiral_abyss:abyss_gate_curve",
            VERTICAL = "spiral_abyss:abyss_gate_vertical", PORTAL = "spiral_abyss:abyss_portal";
    /** 여는 블록은 바닥 줄에서 다섯 칸 위 (그 모드의 TOP). */
    public static final int TOP = 5;
    /** 명령어가 곁의 문을 찾는 거리. */
    public static final int FIND = 8;

    public enum Result {OPENED, NO_MOD, NOT_OVERWORLD, BLOCKED, TOO_HIGH, FAILED}

    static Block block(String id) {
        try {
            ResourceLocation rl = new ResourceLocation(id);
            if (!ForgeRegistries.BLOCKS.containsKey(rl)) return null;
            Block b = ForgeRegistries.BLOCKS.getValue(rl);
            return b == null || b == Blocks.AIR ? null : b;
        } catch (Throwable t) {
            return null;
        }
    }

    public static boolean modPresent() {
        return block(WorldRules.ABYSS_KEY) != null && block(HORIZONTAL) != null && block(CURVE) != null && block(VERTICAL) != null && block(PORTAL) != null;
    }

    static boolean is(BlockState s, String id) {
        ResourceLocation rl = ForgeRegistries.BLOCKS.getKey(s.getBlock());
        return rl != null && rl.toString().equals(id);
    }

    public static boolean activator(BlockState s) {
        return is(s, WorldRules.ABYSS_KEY);
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    static BlockState with(BlockState s, String name, String value) {
        Property prop = s.getBlock().getStateDefinition().getProperty(name);
        if (prop == null) return s;
        Optional<?> v = prop.getValue(value);
        return v.isPresent() ? s.setValue(prop, (Comparable) v.get()) : s;
    }

    static String value(BlockState s, String name) {
        Property<?> prop = s.getBlock().getStateDefinition().getProperty(name);
        return prop == null ? "" : String.valueOf(s.getValue(prop)).toLowerCase(java.util.Locale.ROOT);
    }

    /** 여는 블록이 바라보는 쪽 (문은 그 방향과 직각으로 선다). 못 읽으면 null. */
    static Direction front(BlockState activator) {
        Direction d = Direction.byName(value(activator, "facing"));
        return d == null || d.getAxis().isVertical() ? null : d;
    }

    static Direction.Axis axisOf(Direction front) {
        return front.getAxis() == Direction.Axis.X ? Direction.Axis.Z : Direction.Axis.X;
    }

    static BlockPos at(BlockPos base, Direction.Axis axis, int across, int up) {
        return base.offset(axis == Direction.Axis.X ? across : 0, up, axis == Direction.Axis.Z ? across : 0);
    }

    /** 문 안쪽 (가로 3 · 세로 4): 비어 있어야 열린다. */
    public static List<BlockPos> opening(BlockPos base, Direction.Axis axis) {
        List<BlockPos> out = new ArrayList<>(12);
        for (int y = 1; y < TOP; y++) for (int x = -1; x <= 1; x++) out.add(at(base, axis, x, y));
        return out;
    }

    /** 문틀의 그 칸에 있어야 하는 블록 (그 모드의 expectedFrameState 와 같은 규칙). 정해지지 않은 칸은 null. */
    static BlockState expected(Direction.Axis axis, int x, int y) {
        if ((y == 0 || (y == TOP && x != 0)) && Math.abs(x) <= 1) {
            Block b = block(HORIZONTAL);
            if (b == null) return null;
            boolean bottom = (y == 0) == (x == 0);
            return with(with(b.defaultBlockState(), "axis", axis.getName()), "type", bottom ? "bottom" : "top");
        }
        if ((y == 1 || y == TOP - 1) && Math.abs(x) == 2) {
            Block b = block(CURVE);
            if (b == null) return null;
            Direction inward = axis == Direction.Axis.X ? Direction.WEST : Direction.NORTH;
            if (x < 0) inward = inward.getOpposite();
            return with(with(b.defaultBlockState(), "facing", inward.getName()), "half", y == 1 ? "top" : "bottom");
        }
        if (y >= 2 && y < TOP - 1 && Math.abs(x) == 2) {
            Block b = block(VERTICAL);
            if (b == null) return null;
            Direction outward = axis == Direction.Axis.X ? Direction.EAST : Direction.SOUTH;
            if (x < 0) outward = outward.getOpposite();
            return with(b.defaultBlockState(), "facing", outward.getName());
        }
        return null;
    }

    /** 이 여는 블록의 문이 지금 열려 있는가 (켜져 있고 안쪽 열두 칸이 모두 문). */
    public static boolean open(Level level, BlockPos activatorPos) {
        try {
            BlockState st = level.getBlockState(activatorPos);
            if (!activator(st) || !"true".equals(value(st, "active"))) return false;
            Direction front = front(st);
            if (front == null) return false;
            for (BlockPos p : opening(activatorPos.below(TOP), axisOf(front))) if (!is(level.getBlockState(p), PORTAL)) return false;
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    /** 곁(FIND 칸)의 여는 블록 가운데 가장 가까운 것. 없으면 null. */
    public static BlockPos nearest(Level level, BlockPos around) {
        BlockPos best = null;
        double bestD = Double.MAX_VALUE;
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        for (int dx = -FIND; dx <= FIND; dx++) {
            for (int dz = -FIND; dz <= FIND; dz++) {
                for (int dy = -2; dy <= FIND + 2; dy++) {
                    m.set(around.getX() + dx, around.getY() + dy, around.getZ() + dz);
                    if (!level.isLoaded(m) || !activator(level.getBlockState(m))) continue;
                    double d = m.distSqr(around);
                    if (d < bestD) {
                        bestD = d;
                        best = m.immutable();
                    }
                }
            }
        }
        return best;
    }

    /**
     * 이미 놓인 여는 블록의 문틀을 맞추고 연다: 틀의 열여섯 칸을 제 모양으로 고쳐 놓고, 안쪽의 문이 아닌 것을 치우고, 여는 블록을 다시 "놓은" 것으로 한다.
     */
    public static Result repair(ServerLevel level, BlockPos activatorPos, ServerPlayer by) {
        if (!modPresent()) return Result.NO_MOD;
        if (!level.dimension().equals(Level.OVERWORLD)) return Result.NOT_OVERWORLD;   // 그 모드는 오버월드의 문만 연다
        BlockState st = level.getBlockState(activatorPos);
        Direction front = activator(st) ? front(st) : null;
        if (front == null) return Result.FAILED;
        if (open(level, activatorPos)) return Result.OPENED;
        Direction.Axis axis = axisOf(front);
        BlockPos base = activatorPos.below(TOP);
        if (base.getY() < level.getMinBuildHeight()) return Result.TOO_HIGH;
        frame(level, base, axis);
        for (BlockPos p : opening(base, axis)) {
            BlockState cur = level.getBlockState(p);
            if (!cur.isAir() && !is(cur, PORTAL)) level.setBlock(p, Blocks.AIR.defaultBlockState(), 3);
        }
        return light(level, activatorPos, by);
    }

    /**
     * 새 문을 짓고 연다: {@code base} = 바닥 줄의 가운데, {@code front} = 여는 블록이 바라볼 쪽(문을 보는 사람 쪽).
     * 바닥 줄은 그 자리의 땅을 갈아 끼우고, 그 위(틀 · 안쪽)는 비어 있어야 한다 (풀 · 눈처럼 부딪히지 않는 것은 치운다).
     */
    public static Result build(ServerLevel level, BlockPos base, Direction front, ServerPlayer by) {
        if (!modPresent()) return Result.NO_MOD;
        if (!level.dimension().equals(Level.OVERWORLD)) return Result.NOT_OVERWORLD;
        if (front == null || front.getAxis().isVertical()) return Result.FAILED;
        Direction.Axis axis = axisOf(front);
        if (base.getY() < level.getMinBuildHeight() || base.getY() + TOP >= level.getMaxBuildHeight()) return Result.TOO_HIGH;
        for (int y = 1; y <= TOP; y++) {
            for (int x = -2; x <= 2; x++) {
                BlockPos p = at(base, axis, x, y);
                BlockState cur = level.getBlockState(p);
                if (!cur.isAir() && !cur.getCollisionShape(level, p).isEmpty()) return Result.BLOCKED;
            }
        }
        for (int y = 1; y <= TOP; y++) {
            for (int x = -2; x <= 2; x++) {
                BlockPos p = at(base, axis, x, y);
                if (!level.getBlockState(p).isAir()) level.setBlock(p, Blocks.AIR.defaultBlockState(), 3);
            }
        }
        frame(level, base, axis);
        BlockPos top = base.above(TOP);
        Block act = block(WorldRules.ABYSS_KEY);
        level.setBlock(top, with(act.defaultBlockState(), "facing", front.getName()), 3);
        return light(level, top, by);
    }

    /** 점검용: 여는 블록의 상태 (그 모드가 없으면 공기). */
    public static BlockState activatorStateForTest(Direction front) {
        Block act = block(WorldRules.ABYSS_KEY);
        return act == null ? Blocks.AIR.defaultBlockState() : with(act.defaultBlockState(), "facing", front.getName());
    }

    /** 점검용: 여는 블록 없이 틀만 세운다. */
    public static void frameForTest(ServerLevel level, BlockPos base, Direction.Axis axis) {
        frame(level, base, axis);
    }

    private static void frame(ServerLevel level, BlockPos base, Direction.Axis axis) {
        for (int y = 0; y <= TOP; y++) {
            for (int x = -2; x <= 2; x++) {
                BlockState want = expected(axis, x, y);
                if (want == null) continue;
                BlockPos p = at(base, axis, x, y);
                if (!level.getBlockState(p).equals(want)) level.setBlock(p, want, 3);
            }
        }
    }

    /** 여는 블록을 방금 놓은 것으로 해서 그 모드가 문을 열게 한다. */
    private static Result light(ServerLevel level, BlockPos activatorPos, ServerPlayer by) {
        try {
            BlockState st = level.getBlockState(activatorPos);
            if (!activator(st)) return Result.FAILED;
            st.getBlock().setPlacedBy(level, activatorPos, st, by, new ItemStack(st.getBlock()));
        } catch (Throwable t) {
            com.rtshop.RtShop.LOGGER.warn("[rtshop] 나선 비경의 문을 열지 못했습니다: {}", t.toString());
            return Result.FAILED;
        }
        return open(level, activatorPos) ? Result.OPENED : Result.FAILED;
    }
}
