/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  net.minecraft.core.BlockPos
 *  net.minecraft.core.Direction
 *  net.minecraft.core.Direction$Axis
 *  net.minecraft.core.Vec3i
 *  net.minecraft.world.item.context.BlockPlaceContext
 *  net.minecraft.world.level.Level
 *  net.minecraft.world.level.block.HorizontalDirectionalBlock
 *  net.minecraft.world.level.block.SlabBlock
 *  net.minecraft.world.level.block.state.BlockState
 *  net.minecraft.world.level.block.state.properties.BlockStateProperties
 *  net.minecraft.world.level.block.state.properties.DirectionProperty
 *  net.minecraft.world.level.block.state.properties.Property
 *  net.minecraft.world.level.block.state.properties.SlabType
 */
package com.pla.spiral_abyss.block;

import com.pla.spiral_abyss.block.AbyssGateActivationBlock;
import com.pla.spiral_abyss.block.AbyssGateCurveBlock;
import com.pla.spiral_abyss.block.AbyssGateSlabBlock;
import com.pla.spiral_abyss.init.BlockInit;
import com.pla.spiral_abyss.world.AbyssPortalFrame;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.block.state.properties.SlabType;

final class GatePlacement {
    private GatePlacement() {
    }

    static BlockState align(BlockPlaceContext context, BlockState manual) {
        BlockState fallback;
        if (context.m_43723_() == null || context.m_7078_()) {
            return manual;
        }
        BlockPos pos = context.m_8083_();
        BlockState best = fallback = manual.m_60734_() instanceof AbyssGateSlabBlock ? (BlockState)manual.m_61124_(AbyssGateSlabBlock.AXIS, (Comparable)context.m_8125_().m_122427_().m_122434_()) : manual;
        int bestScore = 0;
        for (Direction normal : new Direction[]{Direction.SOUTH, Direction.EAST}) {
            double side = normal.m_122434_() == Direction.Axis.Z ? context.m_43723_().m_20189_() - ((double)pos.m_123343_() + 0.5) : context.m_43723_().m_20185_() - ((double)pos.m_123341_() + 0.5);
            Direction front = side < 0.0 || side == 0.0 && context.m_8125_() == normal ? normal.m_122424_() : normal;
            AbyssPortalFrame layout = new AbyssPortalFrame(BlockPos.f_121853_, front);
            for (int y = 0; y <= 5; ++y) {
                for (int x = -2; x <= 2; ++x) {
                    BlockState target = GatePlacement.piece(layout, x, y);
                    if (target == null || !target.m_60713_(manual.m_60734_())) continue;
                    AbyssPortalFrame frame = new AbyssPortalFrame(pos.m_121996_((Vec3i)layout.at(x, y)), front);
                    int score = GatePlacement.matchNeighbors(context.m_43725_(), frame, x, y);
                    if (score == 0) continue;
                    if ((score = score * 3 + GatePlacement.orientationMatches(fallback, target)) > bestScore) {
                        bestScore = score;
                        best = target;
                        continue;
                    }
                    if (score != bestScore || best.equals(target)) continue;
                    best = fallback;
                }
            }
        }
        if (manual.m_61138_((Property)BlockStateProperties.f_61362_)) {
            best = (BlockState)best.m_61124_((Property)BlockStateProperties.f_61362_, (Comparable)((Boolean)manual.m_61143_((Property)BlockStateProperties.f_61362_)));
        }
        return best;
    }

    private static BlockState piece(AbyssPortalFrame frame, int x, int y) {
        if (x == 0 && y == 5) {
            return (BlockState)((AbyssGateActivationBlock)((Object)BlockInit.ABYSS_GATE_ACTIVATE_BLOCK.get())).m_49966_().m_61124_((Property)AbyssGateActivationBlock.f_54117_, (Comparable)frame.front());
        }
        return frame.expectedFrameState(x, y);
    }

    private static int matchNeighbors(Level level, AbyssPortalFrame frame, int placedX, int placedY) {
        int pieces = 0;
        int orientation = 0;
        boolean nearby = false;
        for (int y = 0; y <= 5; ++y) {
            for (int x = -2; x <= 2; ++x) {
                BlockState actual;
                BlockPos pos;
                BlockState expected;
                if (x == placedX && y == placedY || (expected = GatePlacement.piece(frame, x, y)) == null || !level.m_46805_(pos = frame.at(x, y)) || !(actual = level.m_8055_(pos)).m_60713_(expected.m_60734_()) || actual.m_61138_((Property)SlabBlock.f_56353_) && actual.m_61143_((Property)SlabBlock.f_56353_) == SlabType.DOUBLE) continue;
                ++pieces;
                orientation += GatePlacement.orientationMatches(actual, expected);
                nearby |= Math.abs(x - placedX) <= 1 && Math.abs(y - placedY) <= 1 || y == placedY && Math.abs(x - placedX) == 2;
            }
        }
        return nearby ? pieces * 32 + orientation : 0;
    }

    private static int orientationMatches(BlockState actual, BlockState expected) {
        int match;
        if (actual.m_60734_() instanceof AbyssGateSlabBlock) {
            return (actual.m_61143_(AbyssGateSlabBlock.AXIS) == expected.m_61143_(AbyssGateSlabBlock.AXIS) ? 1 : 0) + (actual.m_61143_((Property)SlabBlock.f_56353_) == expected.m_61143_((Property)SlabBlock.f_56353_) ? 1 : 0);
        }
        DirectionProperty facing = HorizontalDirectionalBlock.f_54117_;
        if (actual.m_60734_() instanceof AbyssGateActivationBlock) {
            return ((Direction)actual.m_61143_((Property)facing)).m_122434_() == ((Direction)expected.m_61143_((Property)facing)).m_122434_() ? 1 : 0;
        }
        int n = match = actual.m_61143_((Property)facing) == expected.m_61143_((Property)facing) ? 1 : 0;
        if (actual.m_60734_() instanceof AbyssGateCurveBlock && actual.m_61143_(AbyssGateCurveBlock.HALF) == expected.m_61143_(AbyssGateCurveBlock.HALF)) {
            ++match;
        }
        return match;
    }
}

