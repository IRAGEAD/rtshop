package com.rtshop.test;

import com.rtshop.quest.QuestManager;
import com.rtshop.story.StorySeals;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.entity.EntityTravelToDimensionEvent;

import java.util.List;

import static com.rtshop.test.SelfTest.check;

/**
 * 3.92.2 자체 점검 (사용자 12-01 10:04 G-1 "네더, 엔드, 고대 도시 등은 관련 퀘스트를 받아야만 진입"):
 * 지옥 차원과 큰 던전 셋(고대 도시 · 요새 · 바다 신전)은 그리로 보내는 걸음을 받아야 열리는가, 미는 것으로 안 나가는 곳에서는 밖으로 돌려보내는가.
 */
final class Test3922 {
    private Test3922() {
    }

    static void run(MinecraftServer server, ServerLevel level, FakePlayer a, int gx, int y, int gz) {
        SelfTest.section("3.92.2 (12-01: G-1 the Nether and the big dungeons open only with their quest)");
        Test389.step("the Nether and the big dungeons open with their own walk", () -> gates(server, a));
        Test389.step("a player inside a sealed place is sent back out", () -> sendBack(a, gx, y, gz));
    }

    private static void gates(MinecraftServer server, FakePlayer a) {
        StorySeals c = StorySeals.get();
        StorySeals.Seal nether = c.seals.get("nether"), city = c.seals.get("ancient_city"), hold = c.seals.get("stronghold"), mon = c.seals.get("monument"), end = c.seals.get("end");
        boolean force = StorySeals.forceActiveForTest;
        StorySeals.forceActiveForTest = true;
        try {
            if (nether == null || city == null || hold == null || mon == null || end == null) {
                check("3.92.2 G-1 the Nether, the ancient city, the stronghold and the ocean monument are tied to their quests", false, "missing seal");
                return;
            }
            QuestManager.reset(a);
            com.rtshop.party.Party.clearForTest(server);
            boolean shape = nether.byQuest && nether.dimension.equals("minecraft:the_nether") && StorySeals.questsOf(nether).contains("story_1_14")
                    && city.byQuest && city.structures.contains("minecraft:ancient_city") && StorySeals.questsOf(city).contains("story_1_31")
                    && hold.byQuest && hold.structures.contains("minecraft:stronghold") && StorySeals.questsOf(hold).contains("story_1_36")
                    && mon.byQuest && mon.structures.contains("minecraft:monument") && StorySeals.questsOf(mon).contains("story_2_24j")
                    && StorySeals.active(nether) && StorySeals.active(city) && StorySeals.active(hold) && StorySeals.active(mon);
            boolean shut = !StorySeals.passes(a, nether) && !StorySeals.passes(a, city) && !StorySeals.passes(a, hold) && !StorySeals.passes(a, mon);
            EntityTravelToDimensionEvent go = new EntityTravelToDimensionEvent(a, Level.NETHER);
            StorySeals.onTravel(go);
            // 지옥: 1_14 를 받으면 열린다 (그 앞까지 끝낸 것으로는 안 열린다). 고대 도시 · 요새 · 엔드는 아직
            QuestManager.forceCompleteChain(a, "story_1_13");
            boolean before14 = !StorySeals.passes(a, nether);
            boolean took14 = QuestManager.accept(a, "story_1_14", QuestManager.loaded().quests.get("story_1_14").giver);
            EntityTravelToDimensionEvent go2 = new EntityTravelToDimensionEvent(a, Level.NETHER);
            StorySeals.onTravel(go2);
            boolean netherOpen = took14 && StorySeals.passes(a, nether) && !go2.isCanceled() && !StorySeals.passes(a, city) && !StorySeals.passes(a, hold) && !StorySeals.passes(a, end);
            // 고대 도시: 1_31, 요새: 1_36
            QuestManager.forceCompleteChain(a, "story_1_30");
            boolean took31 = QuestManager.accept(a, "story_1_31", QuestManager.loaded().quests.get("story_1_31").giver);
            boolean cityOpen = took31 && StorySeals.passes(a, city) && !StorySeals.passes(a, hold) && !StorySeals.passes(a, mon);
            QuestManager.forceCompleteChain(a, "story_1_35");
            boolean took36 = QuestManager.accept(a, "story_1_36", QuestManager.loaded().quests.get("story_1_36").giver);
            boolean holdOpen = took36 && StorySeals.passes(a, hold) && !StorySeals.passes(a, end) && !StorySeals.passes(a, mon);
            // 바다 신전: 그리로 보내는 2장의 걸음을 끝내면
            String monWalk = "story_2_24j";
            QuestManager.forceCompleteChain(a, "story_2_24i");
            boolean monBefore = !StorySeals.passes(a, mon);
            boolean took24j = QuestManager.accept(a, monWalk, QuestManager.loaded().quests.get(monWalk).giver);
            boolean monOpen = monBefore && took24j && StorySeals.passes(a, mon);
            QuestManager.reset(a);
            check("3.92.2 G-1 the Nether (1_14), the ancient city (1_31), the stronghold (1_36) and the ocean monument (2_24j) open only when the walk that leads there is taken; a new player is turned back at the Nether portal",
                    shape && shut && go.isCanceled() && before14 && netherOpen && cityOpen && holdOpen && monOpen,
                    shape + " " + shut + " " + go.isCanceled() + " " + before14 + " " + took14 + "/" + netherOpen + " " + took31 + "/" + cityOpen + " " + took36 + "/" + holdOpen + " " + monWalk + "/" + monOpen);
            check("3.92.2 G-1 the four new seals are in the defaults (30 in all) and none of them hides a structure from world generation",
                    StorySeals.defaults().size() == 30 && StorySeals.defaults().keySet().containsAll(List.of("nether", "ancient_city", "stronghold", "monument"))
                            && !com.rtshop.story.StagedStructures.defaults().structures.containsKey("minecraft:ancient_city")
                            && !com.rtshop.story.StagedStructures.defaults().structures.containsKey("minecraft:stronghold"), StorySeals.defaults().size());
        } finally {
            StorySeals.forceActiveForTest = force;
            QuestManager.reset(a);
        }
    }

    /** 미는 것으로 안 나가는 곳(땅속 · 물속): 세 번째부터 결계 밖에 서 있던 마지막 자리로 돌려보낸다. */
    private static void sendBack(FakePlayer a, int gx, int y, int gz) {
        StorySeals.Seal s = StorySeals.get().seals.get("ancient_city");
        double x0 = a.getX(), y0 = a.getY(), z0 = a.getZ();
        try {
            a.setPos(gx + 0.5, y + 1, gz + 0.5);
            a.setOnGround(true);
            StorySeals.noteOutside(a);
            BoundingBox box = new BoundingBox(gx + 40, y - 20, gz + 40, gx + 120, y + 20, gz + 120);
            a.setPos(gx + 80.5, y, gz + 80.5);   // 구조물 한가운데
            int before = StorySeals.sentBackForTest;
            boolean first = StorySeals.eject(a, box, s), second = StorySeals.eject(a, box, s);
            boolean stillIn = box.isInside(BlockPos.containing(a.getX(), a.getY(), a.getZ()));
            boolean third = StorySeals.eject(a, box, s);
            boolean out = !box.isInside(BlockPos.containing(a.getX(), a.getY(), a.getZ())) && Math.abs(a.getX() - (gx + 0.5)) < 0.01 && Math.abs(a.getZ() - (gz + 0.5)) < 0.01;
            // 돌아갈 자리가 결계 안이면(안에서 접속한 사람) 돌려보내지 않고 밀기만 한다
            a.setPos(gx + 80.5, y, gz + 80.5);
            a.setOnGround(true);
            StorySeals.noteOutside(a);
            boolean none = !StorySeals.eject(a, box, s) && !StorySeals.eject(a, box, s) && !StorySeals.eject(a, box, s) && !StorySeals.eject(a, box, s);
            check("3.92.2 G-1 where pushing cannot get a player out (underground, underwater) the third second sends them back to where they last stood outside; never to a spot inside",
                    s != null && !first && !second && stillIn && third && out && StorySeals.sentBackForTest == before + 1 && none,
                    first + " " + second + " " + stillIn + " " + third + " " + out + " " + none);
        } finally {
            a.setPos(x0, y0, z0);
            a.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
        }
    }
}
