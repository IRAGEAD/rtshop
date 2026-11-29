package com.rtshop.test;

import com.rtshop.enhance.ModEnhance;
import com.rtshop.rank.LeaderboardBlock;
import com.rtshop.rank.LeaderboardBlockEntity;
import com.rtshop.rank.Ranks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.util.FakePlayer;

import java.util.UUID;

import static com.rtshop.test.SelfTest.check;

/**
 * 3.90 자체 점검: M-22 리더보드 「불씨의 비석」 + 사용자 11-29 17:45 요청 (P-1 ~ P-5).
 */
final class Test390 {
    private Test390() {
    }

    static void run(MinecraftServer server, ServerLevel level, FakePlayer a, FakePlayer b, int gx, int y, int gz) {
        SelfTest.section("3.90 (the Ember Stone leaderboard; 11-29 17:45 requests)");
        Test389.step("ember stone leaderboard", () -> leaderboard(server, level, gx, y, gz));
    }

    // ------------------------------------------------------------------ M-22 리더보드 블록

    private static void leaderboard(MinecraftServer server, ServerLevel level, int gx, int y, int gz) {
        BlockPos main = new BlockPos(gx + 2, Math.min(level.getMaxBuildHeight() - 8, y + 48), gz + 2);
        BlockState base = ModEnhance.LEADERBOARD.get().defaultBlockState();
        UUID fake = UUID.fromString("00000390-0000-4000-8000-000000000390");
        try {
            for (Direction facing : new Direction[]{Direction.SOUTH, Direction.EAST}) {
                for (int i = 0; i < LeaderboardBlock.PARTS; i++) level.setBlock(LeaderboardBlock.partPos(main, facing, i), Blocks.AIR.defaultBlockState(), 3);
                LeaderboardBlock.place(level, main, facing, base);
                int parts = 0, entities = 0, shapes = 0;
                for (int i = 0; i < LeaderboardBlock.PARTS; i++) {
                    BlockPos p = LeaderboardBlock.partPos(main, facing, i);
                    BlockState s = level.getBlockState(p);
                    if (s.is(ModEnhance.LEADERBOARD.get()) && s.getValue(LeaderboardBlock.PART) == i && LeaderboardBlock.mainPos(p, s).equals(main)) parts++;
                    if (level.getBlockEntity(p) instanceof LeaderboardBlockEntity) entities++;
                    if (!s.getShape(level, p).isEmpty() && s.getShape(level, p).bounds().getYsize() <= 1.0001) shapes++;
                }
                BlockPos right = main.relative(LeaderboardBlock.right(facing));
                check("3.90 M-22 the Ember Stone stands as six cells (2 wide to the viewer's right, 3 tall) with one block entity in its first cell, facing " + facing,
                        parts == 6 && entities == 1 && shapes == 6 && level.getBlockEntity(main) instanceof LeaderboardBlockEntity
                                && level.getBlockState(right).is(ModEnhance.LEADERBOARD.get()) && level.getLightEmission(main) == 10,
                        parts + " " + entities + " " + shapes + " light=" + level.getLightEmission(main));
                if (facing == Direction.SOUTH) {
                    // 순위: 이번 주 총 수익 1위를 하나 넣고, 비석이 그것을 모아 화면으로 보낼 꾸러미에 싣는지
                    Ranks.Rec rec = new Ranks.Rec();
                    rec.name = "T390_First";
                    rec.week.put(Ranks.EARNED, 9_000_000_000L);
                    Ranks.data(server).recs.put(fake, rec);
                    String json = Ranks.boardJson(server);
                    LeaderboardBlockEntity be = (LeaderboardBlockEntity) level.getBlockEntity(main);
                    boolean changed = be != null && be.refresh();
                    boolean same = be != null && !be.refresh();
                    CompoundTag tag = be == null ? new CompoundTag() : be.getUpdateTag();
                    LeaderboardBlockEntity copy = new LeaderboardBlockEntity(main, level.getBlockState(main));
                    copy.load(tag);
                    boolean cats = copy.cats.size() == 3 && copy.cats.get(0).id.equals(Ranks.EARNED) && copy.cats.get(1).id.equals(Ranks.KILLS) && copy.cats.get(2).id.equals(Ranks.BOSSES);
                    boolean top = cats && !copy.cats.get(0).rows.isEmpty() && copy.cats.get(0).rows.get(0).name.equals("T390_First")
                            && copy.cats.get(0).rows.get(0).value == 9_000_000_000L && copy.cats.get(0).rows.size() <= Ranks.BOARD_ROWS;
                    check("3.90 M-22 the Ember Stone gathers this week's top five for total earnings, monster kills and boss kills, sends them to the screen only when they change, "
                                    + "and cycles every 10 seconds", changed && same && top && copy.seconds == 10 && be.boardForTest().equals(json),
                            changed + " " + same + " " + cats + " " + (json.length() > 160 ? json.substring(0, 160) : json));
                }
                // 어느 칸을 치우든 여섯 칸이 모두 사라진다
                level.setBlock(LeaderboardBlock.partPos(main, facing, 4), Blocks.AIR.defaultBlockState(), 3);
                int left = 0;
                for (int i = 0; i < LeaderboardBlock.PARTS; i++) if (level.getBlockState(LeaderboardBlock.partPos(main, facing, i)).is(ModEnhance.LEADERBOARD.get())) left++;
                check("3.90 M-22 removing any cell of the Ember Stone removes all six, facing " + facing, left == 0, left);
            }
            check("3.90 M-22 the Ember Stone is never listed in an NPC shop", com.rtshop.rules.ItemPolicy.NEVER_IN_SHOP.contains("rtshop:leaderboard"));
        } finally {
            Ranks.data(server).recs.remove(fake);
            for (Direction facing : new Direction[]{Direction.SOUTH, Direction.EAST}) {
                for (int i = 0; i < LeaderboardBlock.PARTS; i++) level.setBlock(LeaderboardBlock.partPos(main, facing, i), Blocks.AIR.defaultBlockState(), 3);
            }
        }
    }
}
