package com.rtshop.test;

import com.rtshop.rules.ItemPolicy;
import com.rtshop.rules.StructureItems;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.StructureTags;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.EnchantedBookItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkStatus;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;

/**
 * 4.10.7 자체 점검 (서버) — 사용자 12-18 08:53 「지워줘.」 (이미 만들어진 땅의 건축물 안 액자 · 갑옷 거치대 · 상자의 인챈트 장비).
 * 새 땅은 4.9.7 부터 만들어질 때 지워졌고, 그 전에 만들어진 땅은 그대로였다. 땅마다 · 엔티티마다 한 번, 건축물 조각 안의 인챈트가 붙은 것만.
 */
final class Test4107 {
    private Test4107() {
    }

    static void run(ServerLevel level) {
        SelfTest.section("4.10.7 (12-18: on land that already existed, enchanted items sitting in structures — unlooted containers, item frames, armor stands — are removed once)");
        Test389.step("4.10.7 containers and entities", () -> sweep(level));
        Test389.step("4.10.7 structure pieces", () -> pieces(level));
    }

    private static ItemStack sword() {
        ItemStack s = new ItemStack(Items.DIAMOND_SWORD);
        s.enchant(Enchantments.SHARPNESS, 2);
        return s;
    }

    private static void sweep(ServerLevel level) {
        BlockPos pos = level.getSharedSpawnPos().atY(level.getMaxBuildHeight() - 6);
        var before = level.getBlockState(pos);
        try {
            level.setBlock(pos, Blocks.CHEST.defaultBlockState(), 3);
            ChestBlockEntity chest = (ChestBlockEntity) level.getBlockEntity(pos);
            chest.setItem(0, sword());
            chest.setItem(1, new ItemStack(Items.DIAMOND, 5));
            chest.setItem(2, EnchantedBookItem.createForEnchantment(new EnchantmentInstance(Enchantments.MENDING, 1)));
            chest.setItem(3, new ItemStack(Items.IRON_CHESTPLATE));
            boolean rule = StructureItems.retroRule(sword()) && !StructureItems.retroRule(new ItemStack(Items.DIAMOND_SWORD)) && StructureItems.retroRule(chest.getItem(2));
            boolean seen = StructureItems.holdsEnchanted(chest);
            // 건축물 조각 안이 아니면 (하늘 위) 땅 전체를 살펴도 그대로
            int outside = StructureItems.retroChunk(level, level.getChunkAt(pos));
            boolean kept = outside == 0 && chest.getItem(0).isEnchanted() && !chest.getItem(2).isEmpty() && !StructureItems.inPiece(level, pos);
            // 조각 안으로 판정된 보관함: 인챈트가 붙은 것만 지운다 (다이아몬드 · 보통 흉갑은 그대로)
            int cut = StructureItems.retroSweep(chest);
            boolean swept = cut == 2 && chest.getItem(0).isEmpty() && chest.getItem(2).isEmpty() && chest.getItem(1).getCount() == 5 && chest.getItem(3).is(Items.IRON_CHESTPLATE)
                    && !StructureItems.holdsEnchanted(chest);
            // 전리품 표가 걸린 보관함은 보지 않는다 (열 때 규칙이 적용된다)
            chest.setItem(0, sword());
            chest.setLootTable(new net.minecraft.resources.ResourceLocation("minecraft", "chests/simple_dungeon"), 1L);
            boolean lootSkipped = !StructureItems.holdsEnchanted(chest);
            chest.setLootTable(null, 0L);
            chest.clearContent();
            // 갑옷 거치대: 인챈트가 붙은 것만 벗긴다, 한 번 본 것은 표시가 남는다
            ArmorStand stand = EntityType.ARMOR_STAND.create(level);
            ItemStack helm = new ItemStack(Items.DIAMOND_HELMET);
            helm.enchant(Enchantments.ALL_DAMAGE_PROTECTION, 3);
            stand.setItemSlot(EquipmentSlot.HEAD, helm);
            stand.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
            boolean standSeen = StructureItems.holdsEnchanted(stand) && !StructureItems.swept(stand);
            int cut2 = StructureItems.retroSweep(stand);
            StructureItems.markSwept(stand);
            boolean standOk = standSeen && cut2 == 1 && stand.getItemBySlot(EquipmentSlot.HEAD).isEmpty() && stand.getItemBySlot(EquipmentSlot.CHEST).is(Items.IRON_CHESTPLATE) && StructureItems.swept(stand);
            // 살핀 땅 적어 두기: 저장하고 다시 읽어도 남는다
            long key = new ChunkPos(29_999, 29_999).toLong();
            StructureItems.Sweep data = StructureItems.Sweep.get(level);
            data.mark(key);
            boolean marked = data.done.contains(key) && StructureItems.Sweep.load(data.save(new CompoundTag())).done.contains(key);
            data.done.remove(key);
            data.setDirty();
            ItemPolicy.Config d = ItemPolicy.Config.defaults();
            SelfTest.check("4.10.7 on land that already existed, a container without a loot table loses only its enchanted items (books and gear) when it sits in a structure piece and keeps them elsewhere, "
                            + "an armor stand loses only enchanted gear and is marked so it is never checked again, and swept chunks are remembered",
                    rule && seen && kept && swept && lootSkipped && standOk && marked && d.sweepOldStructures && ItemPolicy.Config.VERSION >= 19,
                    "rule=" + rule + " seen=" + seen + " kept=" + kept + " swept=" + swept + " cut=" + cut + " loot=" + lootSkipped + " stand=" + standOk + " marked=" + marked);
        } finally {
            try {
                if (level.getBlockEntity(pos) instanceof ChestBlockEntity c) c.clearContent();
            } catch (Throwable ignored) {
            }
            level.setBlock(pos, before, 3);
        }
    }

    /** 가까운 건축물 (마을 · 폐광 · 무너진 차원문 · 사막 피라미드 가운데 먼저 찾아지는 것) 의 조각 안 · 밖을 판정해 본다. 건축물이 하나도 없는 세계면 건너뛴다. */
    private static void pieces(ServerLevel level) {
        String detail = "no structure nearby";
        boolean ok = true;
        try {
            var reg = level.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.STRUCTURE);
            com.mojang.datafixers.util.Pair<BlockPos, net.minecraft.core.Holder<net.minecraft.world.level.levelgen.structure.Structure>> found = null;
            for (var tag : java.util.List.of(StructureTags.VILLAGE, StructureTags.MINESHAFT, StructureTags.RUINED_PORTAL)) {
                var set = reg.getTag(tag).orElse(null);
                if (set == null || set.size() == 0) continue;
                found = level.getChunkSource().getGenerator().findNearestMapStructure(level, set, level.getSharedSpawnPos(), 16, false);
                if (found != null) break;
            }
            if (found != null) {
                BlockPos at = found.getFirst();
                ChunkAccess start = level.getChunk(at.getX() >> 4, at.getZ() >> 4, ChunkStatus.STRUCTURE_STARTS);
                StructureStart s = start.getStartForStructure(found.getSecond().value());
                BlockPos in = null;
                if (s != null && s.isValid()) {
                    for (StructurePiece piece : s.getPieces()) {
                        BoundingBox b = piece.getBoundingBox();
                        in = b.getCenter();
                        break;
                    }
                }
                if (in != null) {
                    boolean inside = StructureItems.inPiece(level, in);
                    boolean above = StructureItems.inPiece(level, in.atY(level.getMaxBuildHeight() + 64));
                    ok = inside && !above;
                    detail = found.getSecond().unwrapKey().map(k -> k.location().toString()).orElse("?") + " piece at " + in.toShortString() + " inside=" + inside + " far above=" + above;
                } else {
                    detail = "start without pieces at " + at.toShortString();
                }
            }
        } catch (Throwable t) {
            ok = false;
            detail = t.toString();
        }
        SelfTest.check("4.10.7 a spot is in a structure only inside one of its pieces: the middle of a piece of the nearest structure is, the sky far above it is not", ok, detail);
    }
}
