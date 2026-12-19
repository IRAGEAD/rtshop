/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  net.minecraft.core.BlockPos
 *  net.minecraft.util.Mth
 *  net.minecraft.util.RandomSource
 *  net.minecraft.world.entity.player.Player
 *  net.minecraft.world.level.Level
 *  net.minecraft.world.level.LightLayer
 *  net.minecraft.world.level.block.Block
 *  net.minecraft.world.level.block.entity.BlockEntity
 *  net.minecraft.world.level.block.entity.BlockEntityType
 *  net.minecraft.world.level.block.entity.BlockEntityType$Builder
 *  net.minecraft.world.level.block.state.BlockState
 */
package net.spell_engine.spellbinding;

import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.spell_engine.spellbinding.SpellBindingBlock;

public class SpellBindingBlockEntity
extends BlockEntity {
    public static BlockEntityType<SpellBindingBlockEntity> ENTITY_TYPE = BlockEntityType.Builder.m_155273_(SpellBindingBlockEntity::new, (Block[])new Block[]{SpellBindingBlock.INSTANCE}).m_58966_(null);
    public int ticks;
    public float nextPageAngle;
    public float pageAngle;
    public float flipRandom;
    public float flipTurn;
    public float nextPageTurningSpeed;
    public float pageTurningSpeed;
    public float bookRotation;
    public float lastBookRotation;
    public float targetBookRotation;
    private static final RandomSource RANDOM = RandomSource.m_216327_();
    private boolean blockLightChecked = false;

    public SpellBindingBlockEntity(BlockPos pos, BlockState state) {
        super(ENTITY_TYPE, pos, state);
    }

    public static void serverTick(Level world, BlockPos pos, BlockState state, SpellBindingBlockEntity blockEntity) {
        if (blockEntity.blockLightChecked) {
            return;
        }
        blockEntity.blockLightChecked = true;
        if (world.m_45517_(LightLayer.BLOCK, pos) < state.m_60791_()) {
            world.m_7726_().m_7827_().m_7174_(pos);
        }
    }

    public static void tick(Level world, BlockPos pos, BlockState state, SpellBindingBlockEntity blockEntity) {
        float g;
        blockEntity.pageTurningSpeed = blockEntity.nextPageTurningSpeed;
        blockEntity.lastBookRotation = blockEntity.bookRotation;
        Player playerEntity = world.m_45924_((double)pos.m_123341_() + 0.5, (double)pos.m_123342_() + 0.5, (double)pos.m_123343_() + 0.5, 3.0, false);
        if (playerEntity != null) {
            double d = playerEntity.m_20185_() - ((double)pos.m_123341_() + 0.5);
            double e = playerEntity.m_20189_() - ((double)pos.m_123343_() + 0.5);
            blockEntity.targetBookRotation = (float)Mth.m_14136_((double)e, (double)d);
            blockEntity.nextPageTurningSpeed += 0.1f;
            if (blockEntity.nextPageTurningSpeed < 0.5f || RANDOM.m_188503_(40) == 0) {
                float f = blockEntity.flipRandom;
                do {
                    blockEntity.flipRandom += (float)(RANDOM.m_188503_(4) - RANDOM.m_188503_(4));
                } while (f == blockEntity.flipRandom);
            }
        } else {
            blockEntity.targetBookRotation += 0.02f;
            blockEntity.nextPageTurningSpeed -= 0.1f;
        }
        while (blockEntity.bookRotation >= (float)Math.PI) {
            blockEntity.bookRotation -= (float)Math.PI * 2;
        }
        while (blockEntity.bookRotation < (float)(-Math.PI)) {
            blockEntity.bookRotation += (float)Math.PI * 2;
        }
        while (blockEntity.targetBookRotation >= (float)Math.PI) {
            blockEntity.targetBookRotation -= (float)Math.PI * 2;
        }
        while (blockEntity.targetBookRotation < (float)(-Math.PI)) {
            blockEntity.targetBookRotation += (float)Math.PI * 2;
        }
        for (g = blockEntity.targetBookRotation - blockEntity.bookRotation; g >= (float)Math.PI; g -= (float)Math.PI * 2) {
        }
        while (g < (float)(-Math.PI)) {
            g += (float)Math.PI * 2;
        }
        blockEntity.bookRotation += g * 0.4f;
        blockEntity.nextPageTurningSpeed = Mth.m_14036_((float)blockEntity.nextPageTurningSpeed, (float)0.0f, (float)1.0f);
        ++blockEntity.ticks;
        blockEntity.pageAngle = blockEntity.nextPageAngle;
        float h = (blockEntity.flipRandom - blockEntity.nextPageAngle) * 0.4f;
        float i = 0.2f;
        h = Mth.m_14036_((float)h, (float)-0.2f, (float)0.2f);
        blockEntity.flipTurn += (h - blockEntity.flipTurn) * 0.9f;
        blockEntity.nextPageAngle += blockEntity.flipTurn;
    }
}

