package com.rtshop.growth;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.Vec3;

/**
 * 4.3.0 「공허의 원형 투기장」 (시안 g5 가 — 12-09 00:46 「블레이드는 옛 수련장」, 나머지 넷은 이 방): 반지름 12 의 둥근 돌 마당, 둘레에 부서진 기둥 다섯 · 불화로,
 * 북쪽 끝의 문 (오른쪽 클릭하면 그만둠), 마당 가장자리의 보이지 않는 벽 (밀려나도 떨어지지 않게), 하늘의 보이지 않는 빛.
 * 가디언 시련은 반지름 9 에 빛나는 고리 (바다 랜턴) — 그 밖으로 밀려나면 셈.
 */
final class TrialArena {
    private TrialArena() {
    }

    static final int A = 12;
    static final double RING = 9.0;

    static void build(ServerLevel level, BlockPos c, boolean ring) {
        BlockState air = Blocks.AIR.defaultBlockState(), floor = Blocks.SMOOTH_STONE.defaultBlockState(), band = Blocks.STONE_BRICKS.defaultBlockState(),
                core = Blocks.POLISHED_ANDESITE.defaultBlockState(), rim = Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState(),
                glow = Blocks.SEA_LANTERN.defaultBlockState(), under = Blocks.DEEPSLATE_TILES.defaultBlockState(), wall = Blocks.BARRIER.defaultBlockState();
        for (int dx = -A - 2; dx <= A + 2; dx++) {
            for (int dz = -A - 2; dz <= A + 2; dz++) {
                double r = Math.sqrt(dx * dx + dz * dz);
                if (r > A + 1.5) continue;
                BlockState f;
                if (r > A + 0.5) f = rim;
                else if (ring && r >= RING - 0.5 && r < RING + 0.5) f = glow;
                else if (r < 2.5) f = core;
                else if (r >= 4 && r < 4.7 || r >= 7.4 && r < 8.1 || r >= 10.6 && r < 11.3) f = band;
                else f = floor;
                level.setBlock(c.offset(dx, 0, dz), f, 2);
                level.setBlock(c.offset(dx, -1, dz), under, 2);
                for (int y = 1; y <= 10; y++) level.setBlock(c.offset(dx, y, dz), r > A + 0.5 && y <= 4 ? wall : air, 2);
            }
        }
        // 부서진 기둥 (북쪽 = 문 자리는 비움) · 둘 위에 불화로
        int[][] posts = {{30, 4}, {90, 5}, {150, 3}, {210, 5}, {330, 3}};
        for (int i = 0; i < posts.length; i++) {
            double a = Math.toRadians(posts[i][0]);
            int px = (int) Math.round(Math.cos(a) * (A - 0.5)), pz = (int) Math.round(Math.sin(a) * (A - 0.5));
            int h = posts[i][1];
            for (int y = 1; y <= h; y++) {
                level.setBlock(c.offset(px, y, pz), (y + i) % 3 == 0 ? Blocks.CRACKED_STONE_BRICKS.defaultBlockState() : Blocks.CHISELED_STONE_BRICKS.defaultBlockState(), 2);
            }
            if (i == 0 || i == 3) level.setBlock(c.offset(px, h + 1, pz), Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, true), 2);
            else level.setBlock(c.offset(px, h + 1, pz), Blocks.STONE_BRICK_SLAB.defaultBlockState(), 2);
        }
        // 북쪽 끝의 문
        level.setBlock(c.offset(0, 1, -A), Blocks.SPRUCE_DOOR.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH)
                .setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.LOWER), 2);
        level.setBlock(c.offset(0, 2, -A), Blocks.SPRUCE_DOOR.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH)
                .setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.UPPER), 2);
        // 보이지 않는 빛 (기억의 차원은 어둡다)
        BlockState light = Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, 15);
        for (int dx = -9; dx <= 9; dx += 6) for (int dz = -9; dz <= 9; dz += 6) level.setBlock(c.offset(dx, 7, dz), light, 2);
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
