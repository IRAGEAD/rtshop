package com.rtshop.rank;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * 리더보드 「불씨의 비석」 (3.90, M-22 — 시안 tools/gen_leaderboard_mock6.py): 가로 2칸 · 높이 3칸 · 두께 1칸.
 * 블록 하나를 놓으면 나머지 다섯 칸이 함께 생기고, 어느 칸을 부수든 모두 사라진다 (떨어지는 것은 하나).
 * part = 칸 번호 (가로 0~1 + 2 × 높이 0~2, 앞에서 볼 때 왼쪽 아래가 0). 0번 칸에만 블록 엔티티가 있고 그 칸이 비석 전체를 그린다.
 * 우클릭하면 주간 순위 창이 열린다.
 */
public class LeaderboardBlock extends BaseEntityBlock {
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    public static final int WIDE = 2, HIGH = 3, PARTS = WIDE * HIGH;
    public static final IntegerProperty PART = IntegerProperty.create("part", 0, PARTS - 1);

    /** 비석의 모양 (비석 전체의 자리 값, 블록 단위: x = 앞에서 볼 때 오른쪽, z = 앞쪽). LeaderboardRenderer 가 같은 값으로 그린다. */
    public static final double STEP1_H = 0.20, STEP2_X = 0.13, STEP2_Z = 0.12, STEP2_TOP = 0.44, BAND = 0.035,
            SLAB_X0 = 0.21, SLAB_X1 = 1.79, SLAB_Y0 = STEP2_TOP + BAND, SLAB_Y1 = 2.95, SLAB_Z0 = 0.30, SLAB_Z1 = 0.70, CHAMFER = 0.16;

    private static final VoxelShape[] SHAPES = new VoxelShape[4 * PARTS];

    public LeaderboardBlock(Properties p) {
        super(p);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(PART, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(FACING, PART);
    }

    /** 앞에서 볼 때 오른쪽. */
    public static Direction right(Direction facing) {
        return facing.getCounterClockWise();
    }

    public static BlockPos partPos(BlockPos main, Direction facing, int part) {
        return main.relative(right(facing), part % WIDE).above(part / WIDE);
    }

    public static BlockPos mainPos(BlockPos pos, BlockState state) {
        int part = state.getValue(PART);
        return pos.relative(right(state.getValue(FACING)), -(part % WIDE)).below(part / WIDE);
    }

    /** 여섯 칸을 한꺼번에 놓는다 (명령 · 점검용, 자리가 비어 있는지는 보지 않는다). */
    public static void place(Level level, BlockPos main, Direction facing, BlockState base) {
        for (int i = PARTS - 1; i >= 0; i--) {
            level.setBlock(partPos(main, facing, i), base.setValue(FACING, facing).setValue(PART, i), 3);
        }
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        Direction facing = ctx.getHorizontalDirection().getOpposite();
        BlockPos main = ctx.getClickedPos();
        Level level = ctx.getLevel();
        for (int i = 1; i < PARTS; i++) {
            BlockPos p = partPos(main, facing, i);
            if (p.getY() >= level.getMaxBuildHeight() || !level.getBlockState(p).canBeReplaced(ctx)) return null;
        }
        return defaultBlockState().setValue(FACING, facing).setValue(PART, 0);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (level.isClientSide || state.getValue(PART) != 0) return;
        Direction facing = state.getValue(FACING);
        for (int i = 1; i < PARTS; i++) level.setBlock(partPos(pos, facing, i), state.setValue(PART, i), 3);
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState now, boolean moving) {
        if (!state.is(now.getBlock())) {
            Direction facing = state.getValue(FACING);
            BlockPos main = mainPos(pos, state);
            for (int i = 0; i < PARTS; i++) {
                BlockPos p = partPos(main, facing, i);
                if (p.equals(pos)) continue;
                BlockState s = level.getBlockState(p);
                if (s.is(this) && s.getValue(FACING) == facing && s.getValue(PART) == i) level.setBlock(p, Blocks.AIR.defaultBlockState(), 35);
            }
        }
        super.onRemove(state, level, pos, now, moving);
    }

    @Override
    @SuppressWarnings("deprecation")
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        try {
            return use$safe(state, level, pos, player, hand, hit);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("LeaderboardBlock.use", rtshop$t);
            return InteractionResult.PASS;
        }
    }

    private InteractionResult use$safe(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (!level.isClientSide && player instanceof ServerPlayer sp) Ranks.openRanks(sp);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.ENTITYBLOCK_ANIMATED;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(PART) == 0 ? new LeaderboardBlockEntity(pos, state) : null;
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide || state.getValue(PART) != 0) return null;
        return createTickerHelper(type, com.rtshop.enhance.ModEnhance.LEADERBOARD_BE.get(), LeaderboardBlockEntity::serverTick);
    }

    @Override
    @SuppressWarnings("deprecation")
    public BlockState rotate(BlockState state, Rotation rot) {
        return state;   // 여러 칸짜리라 구조물 회전으로 돌리지 않는다
    }

    @Override
    @SuppressWarnings("deprecation")
    public BlockState mirror(BlockState state, Mirror mirror) {
        return state;
    }

    @Override
    @SuppressWarnings("deprecation")
    public boolean isPathfindable(BlockState state, BlockGetter level, BlockPos pos, PathComputationType type) {
        return false;
    }

    @Override
    @SuppressWarnings("deprecation")
    public float getShadeBrightness(BlockState state, BlockGetter level, BlockPos pos) {
        return 1.0F;
    }

    @Override
    public boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) {
        return true;
    }

    @Override
    @SuppressWarnings("deprecation")
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        int idx = state.getValue(FACING).get2DDataValue() * PARTS + state.getValue(PART);
        VoxelShape s = SHAPES[idx];
        if (s == null) SHAPES[idx] = s = shape(state.getValue(FACING), state.getValue(PART));
        return s;
    }

    /** 그 칸에 걸치는 비석의 부분 (받침 두 단 + 판). */
    static VoxelShape shape(Direction facing, int part) {
        int col = part % WIDE, row = part / WIDE;
        double[][] boxes = {
                {0, 0, 0, WIDE, STEP1_H, 1},
                {STEP2_X, STEP1_H, STEP2_Z, WIDE - STEP2_X, SLAB_Y0, 1 - STEP2_Z},
                {SLAB_X0, SLAB_Y0, SLAB_Z0, SLAB_X1, SLAB_Y1 - CHAMFER, SLAB_Z1},
                {SLAB_X0 + CHAMFER, SLAB_Y1 - CHAMFER, SLAB_Z0, SLAB_X1 - CHAMFER, SLAB_Y1, SLAB_Z1}};
        VoxelShape out = Shapes.empty();
        for (double[] b : boxes) {
            double x0 = Math.max(b[0], col) - col, x1 = Math.min(b[3], col + 1) - col;
            double y0 = Math.max(b[1], row) - row, y1 = Math.min(b[4], row + 1) - row;
            if (x1 - x0 < 1e-6 || y1 - y0 < 1e-6) continue;
            double z0 = b[2], z1 = b[5];
            double ax0, ax1, az0, az1;   // 세계의 x · z (칸 안)
            switch (facing) {
                case SOUTH -> { ax0 = x0; ax1 = x1; az0 = z0; az1 = z1; }
                case NORTH -> { ax0 = 1 - x1; ax1 = 1 - x0; az0 = 1 - z1; az1 = 1 - z0; }
                case EAST -> { ax0 = z0; ax1 = z1; az0 = 1 - x1; az1 = 1 - x0; }
                default -> { ax0 = 1 - z1; ax1 = 1 - z0; az0 = x0; az1 = x1; }
            }
            out = Shapes.or(out, Shapes.box(ax0, y0, az0, ax1, y1, az1));
        }
        return out.isEmpty() ? Shapes.box(0.4, 0, 0.4, 0.6, 0.1, 0.6) : out;
    }
}
