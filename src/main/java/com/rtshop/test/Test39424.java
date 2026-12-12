package com.rtshop.test;

import com.rtshop.land.LandManager;
import com.rtshop.land.ZoneCreatures;
import com.rtshop.quest.QuestDef;
import com.rtshop.quest.QuestManager;
import com.rtshop.story.Vanguard;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Ravager;
import net.minecraft.world.entity.monster.Vindicator;
import net.minecraft.world.item.AxeItem;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 3.94.24 자체 점검 — RQ-2 (사용자 12-06 23:57 "퀘스트를 받으면 선두 무리가 나타나게 해줘."):
 * 「종이 울리면」(story_1_24)을 진행 중이면 남은 처치 수만큼(파괴수 1 · 변명자 4) 선두 무리가 나타나고, 그 몹은 주인이 적히고 저절로 사라지지 않으며,
 * 마을은 그 몹을 남겨 두지 않고, 퀘스트가 끝나면 치우고, 서버를 다시 켠 뒤 남은 것은 불러올 때 지운다.
 */
final class Test39424 {
    private Test39424() {
    }

    static void run(MinecraftServer server, ServerLevel level, FakePlayer a) {
        String quest = "story_1_24";
        QuestDef q = QuestManager.loaded().quests.get(quest);
        if (q == null) {
            SelfTest.check("3.94.24 RQ-2 the quest 'When the Bell Rings' (story_1_24) exists", false, "missing");
            return;
        }
        int[] before = QuestManager.progressOf(a).active.get(quest);
        // 4.9.6: 불러내는 목표가 모든 퀘스트로 넓어졌다 — 이 점검 동안은 시험용 플레이어의 다른 진행 중 퀘스트를 잠깐 치운다
        Map<String, int[]> others = new LinkedHashMap<>(QuestManager.progressOf(a).active);
        others.remove(quest);
        QuestManager.progressOf(a).active.keySet().removeAll(others.keySet());
        try {
            QuestManager.progressOf(a).active.remove(quest);
            Map<String, Integer> none = Vanguard.need(a);
            QuestManager.progressOf(a).active.put(quest, new int[q.objectives.size()]);
            Map<String, Integer> all = new LinkedHashMap<>(Vanguard.need(a));
            int[] pr = QuestManager.progressOf(a).active.get(quest);
            for (int i = 0; i < q.objectives.size(); i++) {
                QuestDef.Objective o = q.objectives.get(i);
                if ("minecraft:ravager".equals(o.target)) pr[i] = 1;
                if ("minecraft:vindicator".equals(o.target)) pr[i] = 3;
            }
            Map<String, Integer> left = new LinkedHashMap<>(Vanguard.need(a));
            for (int i = 0; i < q.objectives.size(); i++) pr[i] = q.objectives.get(i).count;
            Map<String, Integer> done = Vanguard.need(a);
            SelfTest.check("3.94.24 RQ-2 while 'When the Bell Rings' is in progress the vanguard is what is still left to defeat: 1 Ravager and 4 Vindicators at first, "
                            + "1 Vindicator after the Ravager and three of them fell, nothing once all are counted or when the quest is not taken",
                    none.isEmpty() && Integer.valueOf(1).equals(all.get("minecraft:ravager")) && Integer.valueOf(4).equals(all.get("minecraft:vindicator")) && all.size() == 2
                            && left.size() == 1 && Integer.valueOf(1).equals(left.get("minecraft:vindicator")) && done.isEmpty(),
                    none + " " + all + " " + left + " " + done);

            // 불러내기: 시험 자리(마을 밖)에 그대로 세워 본다 — 자리 고르기(findBase)는 지형에 달려 있어 여기서는 규칙만 본다
            BlockPos base = a.blockPosition().offset(5, 0, 0);
            if (LandManager.inCastleZone(level, base)) {
                SelfTest.info("3.94.24 RQ-2: the test spot is inside the town zone — spawning is not checked here");
            } else {
                Vanguard.dismiss(a.getUUID());
                int spawnedBefore = Vanguard.spawned;
                List<Mob> made = Vanguard.spawnAt(level, a, base, all);
                int ravagers = 0, vindicators = 0, axes = 0, marked = 0, lasting = 0, keptByTown = 0;
                for (Mob m : made) {
                    if (m instanceof Ravager) ravagers++;
                    if (m instanceof Vindicator) {
                        vindicators++;
                        if (m.getMainHandItem().getItem() instanceof AxeItem) axes++;
                    }
                    if (a.getUUID().toString().equals(m.getPersistentData().getString(Vanguard.KEY)) && Vanguard.isVanguard(m)) marked++;
                    if (m.isPersistenceRequired()) lasting++;
                    if (ZoneCreatures.keep(m)) keptByTown++;
                }
                int aliveNow = Vanguard.alive(a.getUUID());
                SelfTest.check("3.94.24 RQ-2 the vanguard that is called: 1 Ravager and 4 Vindicators (each with an axe), marked as this player's, they do not despawn on their own, "
                                + "and the town does not keep them (a raider that chases you into Vestalia is still removed)",
                        made.size() == 5 && ravagers == 1 && vindicators == 4 && axes == 4 && marked == 5 && lasting == 5 && keptByTown == 0 && aliveNow == 5
                                && Vanguard.spawned == spawnedBefore + 5,
                        made.size() + " r" + ravagers + " v" + vindicators + " axes " + axes + " marked " + marked + " lasting " + lasting + " kept " + keptByTown + " alive " + aliveNow);
                int gone = Vanguard.dismiss(a.getUUID());
                boolean allRemoved = true;
                for (Mob m : made) allRemoved &= m.isRemoved();
                SelfTest.check("3.94.24 RQ-2 when the quest ends (or the player leaves) the vanguard is cleared away", gone == made.size() && allRemoved && Vanguard.alive(a.getUUID()) == 0,
                        gone + " " + allRemoved);
            }

            // 매초 도는 흐름 그대로 (Vanguard.update): 마을 밖 땅 위에 서 있으면 곁에 나타나고, 또 돌려도 겹쳐 부르지 않고, 다 잡은 것으로 치면 치운다.
            // 시험용 플레이어는 청크를 불러오지 않고 땅 위에 서 있지도 않으므로: 둘레 청크를 불러오고, 발밑 땅 위로 옮긴다 (땅이 없는 세계면 동쪽에 돌 바닥을 잠깐 깐다).
            net.minecraft.world.Difficulty keepDifficulty = level.getDifficulty();
            double ax = a.getX(), ay = a.getY(), az = a.getZ();
            java.util.Map<BlockPos, net.minecraft.world.level.block.state.BlockState> pad = new java.util.LinkedHashMap<>();
            try {
                if (keepDifficulty == net.minecraft.world.Difficulty.PEACEFUL) server.setDifficulty(net.minecraft.world.Difficulty.NORMAL, true);
                for (int i = 0; i < q.objectives.size(); i++) pr[i] = 0;
                Vanguard.dismiss(a.getUUID());
                Vanguard.resetForTest(a.getUUID());
                BlockPos here = a.blockPosition();
                for (int cx = -2; cx <= 2; cx++) for (int cz = -2; cz <= 2; cz++) level.getChunk((here.getX() >> 4) + cx, (here.getZ() >> 4) + cz);
                BlockPos top = level.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, here);
                boolean ground = level.getBlockState(top.below()).isFaceSturdy(level, top.below(), net.minecraft.core.Direction.UP);
                if (ground) {
                    a.setPos(ax, top.getY(), az);
                } else {
                    BlockPos c = here.offset(18, -1, 0);
                    for (int dx = -3; dx <= 3; dx++) {
                        for (int dz = -3; dz <= 3; dz++) {
                            for (int dy = 0; dy <= 4; dy++) {
                                BlockPos b = c.offset(dx, dy, dz);
                                pad.put(b, level.getBlockState(b));
                                level.setBlock(b, dy == 0 ? net.minecraft.world.level.block.Blocks.STONE.defaultBlockState() : net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
                            }
                        }
                    }
                }
                here = a.blockPosition();
                BlockPos found = Vanguard.findBase(level, a);
                boolean open = level.dimension() == net.minecraft.world.level.Level.OVERWORLD && !LandManager.inCastleZone(level, here) && LandManager.landAt(level, here) == null
                        && level.canSeeSky(here.above()) && !a.isCreative() && !a.isSpectator();
                if (found == null || !open) {
                    SelfTest.info("3.94.24 RQ-2: the every-second flow is not checked here (no room for the vanguard around the test player — ground " + ground + ", open " + open
                            + ": " + Vanguard.explain(level, a) + ")");
                } else {
                    double east = found.getX() + 0.5 - a.getX(), flat = Math.sqrt(east * east + Math.pow(found.getZ() + 0.5 - a.getZ(), 2));
                    Vanguard.update(a);
                    int first = Vanguard.alive(a.getUUID());
                    Vanguard.update(a);
                    int again = Vanguard.alive(a.getUUID());
                    for (int i = 0; i < q.objectives.size(); i++) pr[i] = q.objectives.get(i).count;
                    Vanguard.update(a);
                    int after = Vanguard.alive(a.getUUID());
                    SelfTest.check("3.94.24 RQ-2 the every-second flow: standing on open ground outside the town with the quest in progress, the vanguard of five appears 14 to 22 blocks away "
                                    + "(no second group while it lives), and once everything is counted it is cleared away",
                            first == 5 && again == 5 && after == 0 && flat >= 12 && flat <= 24, first + " " + again + " " + after + " at " + String.format(java.util.Locale.ROOT, "%.1f", flat)
                                    + " blocks (east " + String.format(java.util.Locale.ROOT, "%.1f", east) + ", ground " + ground + ")");
                }
            } finally {
                Vanguard.dismiss(a.getUUID());
                Vanguard.resetForTest(a.getUUID());
                for (java.util.Map.Entry<BlockPos, net.minecraft.world.level.block.state.BlockState> e : pad.entrySet()) level.setBlock(e.getKey(), e.getValue(), 3);
                a.setPos(ax, ay, az);
                if (keepDifficulty != level.getDifficulty()) server.setDifficulty(keepDifficulty, true);
            }

            // 서버가 꺼졌다 켜져 남은 것: 청크와 함께 불러올 때 지운다. 새로 들어오는 것 · 표시 없는 것은 그대로
            Vindicator orphan = EntityType.VINDICATOR.create(level), fresh = EntityType.VINDICATOR.create(level), plain = EntityType.VINDICATOR.create(level);
            if (orphan == null || fresh == null || plain == null) {
                SelfTest.check("3.94.24 RQ-2 left-over vanguard after a restart (test mobs could not be made)", false, "null");
            } else {
                try {
                    orphan.getPersistentData().putString(Vanguard.KEY, a.getUUID().toString());
                    fresh.getPersistentData().putString(Vanguard.KEY, a.getUUID().toString());
                    int orphansBefore = Vanguard.orphans;
                    EntityJoinLevelEvent fromDisk = new EntityJoinLevelEvent(orphan, level, true), newly = new EntityJoinLevelEvent(fresh, level, false),
                            other = new EntityJoinLevelEvent(plain, level, true);
                    Vanguard.onJoin(fromDisk);
                    Vanguard.onJoin(newly);
                    Vanguard.onJoin(other);
                    SelfTest.check("3.94.24 RQ-2 a vanguard raider left in the world by a restart is removed when its chunk loads; a newly called one and ordinary raiders are untouched",
                            fromDisk.isCanceled() && !newly.isCanceled() && !other.isCanceled() && Vanguard.orphans == orphansBefore + 1,
                            fromDisk.isCanceled() + " " + newly.isCanceled() + " " + other.isCanceled());
                } finally {
                    orphan.discard();
                    fresh.discard();
                    plain.discard();
                }
            }
        } finally {
            Vanguard.dismiss(a.getUUID());
            if (before == null) QuestManager.progressOf(a).active.remove(quest);
            else QuestManager.progressOf(a).active.put(quest, before);
            QuestManager.progressOf(a).active.putAll(others);
        }
    }
}
