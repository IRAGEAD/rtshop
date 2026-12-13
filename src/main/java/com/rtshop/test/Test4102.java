package com.rtshop.test;

import com.mojang.authlib.GameProfile;
import com.rtshop.story.StoryArena;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.event.entity.living.LivingDestroyBlockEvent;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

/**
 * 4.10.2 자체 점검 (서버) — 사용자 12-14 02:06 「선장 카스, 위더와 같은 보스들이 기억의 문 공간의 구역 너머로 탈출해서 플레이어들이 공격하지 못하고
 * 일방적으로 당하는 일이 빈번하게 발생」: 보스가 벽 밖 · 천장 위 · 바닥 아래로 나가면 곧바로 벽 안쪽으로 되돌리고, 부서진 바닥 · 벽은 1초 안에 메우며,
 * 구역에서는 몹이 블록을 부수지 못한다.
 */
final class Test4102 {
    private Test4102() {
    }

    static void run(MinecraftServer server, ServerLevel level) {
        SelfTest.section("4.10.2 (12-14: Memory Gate bosses cannot stay outside the arena — past the wall, above the ceiling or under the floor)");
        Test389.step("4.10.2 pull-back rule", Test4102::rule);
        Test389.step("4.10.2 arena fight", () -> fight(server, level));
    }

    private static double dist(double[] p, BlockPos c) {
        double dx = p[0] - (c.getX() + 0.5), dz = p[2] - (c.getZ() + 0.5);
        return Math.sqrt(dx * dx + dz * dz);
    }

    private static void rule() {
        StoryArena.Spec spec = StoryArena.defaults().get("minecraft:wither");
        BlockPos c = new BlockPos(0, 100, 0);
        int R = spec.radius, H = spec.height;
        double cx = 0.5, cz = 0.5, floor = c.getY() + 1, roof = c.getY() + H + 1;
        boolean insideOk = StoryArena.pullBack(c, spec, cx, floor, cz, 0.45, 3.5) == null
                && StoryArena.pullBack(c, spec, cx + R - 1, floor, cz, 0.45, 3.5) == null          // 벽 곁
                && StoryArena.pullBack(c, spec, cx + 6, floor + 12, cz - 9, 0.45, 3.5) == null;    // 안에서 날고 있음
        double[] near = StoryArena.pullBack(c, spec, cx + R + 3, floor + 4, cz, 0.45, 3.5);         // 벽 바로 밖
        double[] slack = StoryArena.pullBack(c, spec, cx - (R + 10) * 0.7071, floor, cz - (R + 10) * 0.7071, 0.45, 3.5);   // 전에는 그대로 두던 거리
        double[] above = StoryArena.pullBack(c, spec, cx + 4, roof + 6, cz, 0.45, 3.5);             // 천장 위
        double[] below = StoryArena.pullBack(c, spec, cx + 4, floor - 8, cz, 0.45, 3.5);            // 바닥 아래
        boolean nearOk = near != null && dist(near, c) <= R - 2 && near[0] > cx && Math.abs(near[1] - (floor + 4)) < 1e-9;   // 같은 방향 · 같은 높이
        boolean slackOk = slack != null && dist(slack, c) <= R - 2 && slack[0] < cx && slack[2] < cz;
        boolean aboveOk = above != null && above[1] + 3.5 <= roof && above[1] >= floor && Math.abs(above[0] - (cx + 4)) < 1e-9;
        boolean belowOk = below != null && Math.abs(below[1] - floor) < 1e-9;
        SelfTest.check("4.10.2 a boss just past the arena wall, above its ceiling or under its floor is put back inside the wall on the same side "
                        + "(before, only one more than 12 blocks past the wall or 20 above the ceiling was moved, so a flying or teleporting boss could sit outside and shoot)",
                insideOk && nearOk && slackOk && aboveOk && belowOk, insideOk + " " + nearOk + " " + slackOk + " " + aboveOk + " " + belowOk);
    }

    private static void fight(MinecraftServer server, ServerLevel level) {
        UUID id = UUID.nameUUIDFromBytes("rtshop:t4102".getBytes(StandardCharsets.UTF_8));
        FakePlayer a = FakePlayerFactory.get(level, new GameProfile(id, "t4102"));
        StoryArena.reload();
        StoryArena.testOverworld = true;
        StoryArena.addTestPlayer(a);
        try {
            BlockPos sp = level.getSharedSpawnPos();
            a.setPos(sp.getX() + 0.5, sp.getY() + 1, sp.getZ() + 0.5);
            boolean in = StoryArena.enter(a, "minecraft:evoker", true);
            StoryArena.Session s = StoryArena.sessionOfMember(a);
            if (!in || s == null) {
                SelfTest.check("4.10.2 a Memory Gate fight opens for the test", false, in + " " + s);
                return;
            }
            StoryArena.wake(a);
            StoryArena.forceTick(server, StoryArena.WAKE_TICKS + 10);
            LivingEntity boss = StoryArena.bossForTest(server, s.slot);
            if (boss == null || s.state != StoryArena.FIGHT) {
                SelfTest.check("4.10.2 the boss stands in the Memory Gate fight", false, boss + " state " + s.state);
                return;
            }
            if (boss instanceof Mob m) m.setNoAi(true);
            BlockPos c = StoryArena.center(server, s.slot);
            int R = s.spec.radius, H = s.spec.height;
            double cx = c.getX() + 0.5, cz = c.getZ() + 0.5, floor = c.getY() + 1, roof = c.getY() + H + 1;
            int before = StoryArena.pulledBackForTest;
            // ① 벽 바로 밖 (전에는 12칸까지 그대로)
            boss.teleportTo(cx + R + 5, floor + 1, cz);
            StoryArena.forceTick(server, 1);
            double d1 = Math.sqrt((boss.getX() - cx) * (boss.getX() - cx) + (boss.getZ() - cz) * (boss.getZ() - cz));
            boolean wall = d1 <= R - 1 && boss.getX() > cx;
            // ② 천장 위
            boss.teleportTo(cx + 3, roof + 5, cz);
            StoryArena.forceTick(server, 1);
            boolean ceiling = boss.getY() + boss.getBbHeight() <= roof + 0.5 && boss.getY() >= floor - 0.01;
            // ③ 바닥 아래
            boss.teleportTo(cx + 3, floor - 7, cz);
            StoryArena.forceTick(server, 1);
            boolean under = boss.getY() >= floor - 0.01;
            int pulled = StoryArena.pulledBackForTest - before;
            // ④ 안에 있으면 건드리지 않는다
            boss.teleportTo(cx + 5, floor, cz + 2);
            StoryArena.forceTick(server, 3);
            boolean left = StoryArena.pulledBackForTest - before == pulled && Math.abs(boss.getX() - (cx + 5)) < 0.01 && Math.abs(boss.getZ() - (cz + 2)) < 0.01;
            SelfTest.check("4.10.2 in a Memory Gate fight a boss moved just past the wall, above the ceiling or under the floor is back inside on the next tick, "
                            + "and a boss that is inside is left where it is",
                    wall && ceiling && under && pulled == 3 && left && s.state == StoryArena.FIGHT,
                    "wall " + wall + " (d " + d1 + " of R " + R + ") · ceiling " + ceiling + " · under " + under + " · pulled " + pulled + " · left " + left + " · state " + s.state);

            // ⑤ 벽 · 바닥에 난 구멍은 1초 안에 메워지고, 몹은 구역의 블록을 부수지 못한다
            BlockPos wallAt = c.offset(R + 1, 2, 0), floorAt = c.offset(4, 0, 0), roofAt = c.offset(2, H + 1, 2);
            BlockState w0 = level.getBlockState(wallAt), f0 = level.getBlockState(floorAt), r0 = level.getBlockState(roofAt);
            level.setBlock(wallAt, Blocks.AIR.defaultBlockState(), 2);
            level.setBlock(floorAt, Blocks.AIR.defaultBlockState(), 2);
            level.setBlock(roofAt, Blocks.AIR.defaultBlockState(), 2);
            BlockPos insideAt = c.offset(6, 1, 0);   // 안쪽에 놓인 것 (보스의 얼음 · 불) 은 그대로 둔다
            level.setBlock(insideAt, Blocks.ICE.defaultBlockState(), 2);
            StoryArena.forceTick(server, 21);
            boolean mended = !w0.isAir() && !f0.isAir() && !r0.isAir() && level.getBlockState(wallAt) == w0 && level.getBlockState(floorAt) == f0
                    && level.getBlockState(roofAt) == r0;
            boolean insideKept = level.getBlockState(insideAt).is(Blocks.ICE);
            boolean cancelled = MinecraftForge.EVENT_BUS.post(new LivingDestroyBlockEvent(boss, wallAt, w0));
            SelfTest.check("4.10.2 a hole in the arena's wall, floor or ceiling is mended within a second while the fight goes on (blocks inside the arena are left alone), "
                            + "and mobs cannot break blocks there (the Wither breaks the blocks around it when hurt)",
                    mended && insideKept && cancelled && s.state == StoryArena.FIGHT,
                    "mended " + mended + " (" + w0.getBlock() + " · " + f0.getBlock() + " · " + r0.getBlock() + ") · inside kept " + insideKept + " · break cancelled " + cancelled);
        } finally {
            StoryArena.clearForTest(server);
            StoryArena.testOverworld = false;
        }
    }
}
