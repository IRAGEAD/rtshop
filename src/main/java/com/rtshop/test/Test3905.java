package com.rtshop.test;

import com.rtshop.compat.BomdRules;
import com.rtshop.economy.Economy;
import com.rtshop.party.PartyConfig;
import com.rtshop.raid.Raid;
import com.rtshop.rules.DeathPenalty;
import com.rtshop.rules.MobRules;
import com.rtshop.story.BossRetry;
import com.rtshop.story.StoryArena;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.entity.living.LivingDeathEvent;

import java.util.List;

import static com.rtshop.test.SelfTest.check;

/**
 * 3.90.5 자체 점검 (사용자 11-30 11:41 "전체적인 스토리와 진행 방식, 퀘스트, 시스템 등에 문제가 없는지 확인 … 수정" — 전체 점검 R-1 에서 찾은 것):
 * 이야기 보스전에서 쓰러지면 Gold 를 잃지 않는 범위 · 월드 보스가 레이드 해금과 스킬라 단서에 끼지 않음 · 퀘스트가 잡으라는 모드 몹의 스폰.
 */
final class Test3905 {
    private Test3905() {
    }

    static void run(MinecraftServer server, ServerLevel level, FakePlayer a, FakePlayer b, int gx, int y, int gz) {
        SelfTest.section("3.90.5 (11-30 11:41 full review: story-boss deaths, world-boss side effects, quest mobs)");
        Test389.step("falling in a story boss fight keeps Gold", () -> storyDeath(server, level, a, gx, y, gz));
        Test389.step("world bosses stay out of the raid unlock", Test3905::worldBossSideEffects);
        Test389.step("mobs a quest asks for are not thinned next to that player", () -> questMobs(level, a, gx, y, gz));
    }

    // ------------------------------------------------------------------ 이야기 보스전의 죽음

    private static void storyDeath(MinecraftServer server, ServerLevel level, FakePlayer a, int gx, int y, int gz) {
        PartyConfig c = PartyConfig.get();
        BlockPos ground = level.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, new BlockPos(gx, 0, gz));
        a.setPos(gx + 0.5, ground.getY(), gz + 0.5);
        boolean aloneBefore = !BossRetry.inStoryFight(a, null) && DeathPenalty.counts(a) == com.rtshop.economy.EconomyConfig.get().revivalSickness;
        long keep = Economy.wallet(a);
        boolean added = c.bosses.add("minecraft:zombie");
        Zombie z = EntityType.ZOMBIE.create(level);
        try {
            // 세계에 서 있는 이야기 보스 (결계가 없는 보스 — 좀비를 보스 목록에 잠깐 넣음) 곁에서 쓰러짐
            if (z != null) {
                z.setNoAi(true);
                z.moveTo(gx + 2.5, ground.getY(), gz + 0.5, 0F, 0F);
                level.addFreshEntity(z);
            }
            boolean near = z != null && BossRetry.inStoryFight(a, level.damageSources().mobAttack(z)) && !DeathPenalty.counts(a);
            Economy.setWallet(a, 10_000);
            Economy.onDeath(new LivingDeathEvent(a, level.damageSources().magic()));
            boolean keptNear = Economy.wallet(a) == 10_000;
            if (z != null) z.discard();
            if (added) c.bosses.remove("minecraft:zombie");
            added = false;
            // 곁에 보스가 없으면 전처럼 잃는다
            Economy.setWallet(a, 10_000);
            Economy.onDeath(new LivingDeathEvent(a, level.damageSources().magic()));
            boolean lostAlone = Economy.wallet(a) < 10_000 && !BossRetry.inStoryFight(a, null);
            check("3.90.5 falling next to a story boss in the world keeps your Gold and brings no Revival Sickness — also for bosses without a seal "
                            + "(Kas, the Wither, the Warden, the Ender Dragon, the Bosses'Rise five: before, only the 15 sealed bosses counted); with no boss around Gold is lost as before",
                    aloneBefore && near && keptNear && lostAlone, aloneBefore + " " + near + " " + keptNear + " " + lostAlone + " wallet " + Economy.wallet(a));
        } finally {
            if (z != null) z.discard();
            if (added) c.bosses.remove("minecraft:zombie");
            Economy.setWallet(a, keep);
        }
        // 기억의 문 안: 보스가 깨어나기 전이어도 (곁에 보스가 없어도) 잃지 않는다
        StoryArena.reload();
        StoryArena.testOverworld = true;
        StoryArena.addTestPlayer(a);
        long keep2 = Economy.wallet(a);
        try {
            a.setPos(gx + 0.5, y + 1, gz + 0.5);
            boolean in = StoryArena.enter(a, "minecraft:evoker", true);
            boolean member = StoryArena.sessionOfMember(a) != null;
            Economy.setWallet(a, 10_000);
            Economy.onDeath(new LivingDeathEvent(a, level.damageSources().fall()));
            boolean kept = Economy.wallet(a) == 10_000;
            check("3.90.5 inside a Memory Gate fight a fall keeps your Gold and brings no Revival Sickness, even before the boss wakes (the guidebook always said so; "
                            + "before, it held only near a sealed boss that was already awake)",
                    in && member && BossRetry.inStoryFight(a, null) && !DeathPenalty.counts(a) && kept, in + " " + member + " " + kept);
        } finally {
            Economy.setWallet(a, keep2);
            StoryArena.clearForTest(server);
            StoryArena.testOverworld = false;
        }
        // 야생의 월드 보스는 이야기 보스가 아니다: 곁에서 쓰러지면 전처럼 잃는다 (모드팩에서만 세워 볼 수 있다)
        if (!BomdRules.loaded()) return;
        EntityType<?> type = net.minecraftforge.registries.ForgeRegistries.ENTITY_TYPES.getValue(net.minecraft.resources.ResourceLocation.tryParse(BomdRules.OTHER_BOSSES.get(0)));
        net.minecraft.world.entity.Entity wb = type == null ? null : type.create(level);
        if (wb instanceof net.minecraft.world.entity.LivingEntity l) {
            try {
                if (l instanceof net.minecraft.world.entity.Mob m) m.setNoAi(true);
                a.setPos(gx + 0.5, ground.getY(), gz + 0.5);
                l.moveTo(gx + 3.5, ground.getY(), gz + 0.5, 0F, 0F);
                boolean inWorld = level.addFreshEntity(l);
                boolean seenByTicket = BossRetry.bossNear(a, null) == l;
                check("3.90.5 a wild world boss is not a story boss: falling next to it loses Gold as before (the Boss Retry Ticket still brings you back to it)",
                        inWorld && seenByTicket && !BossRetry.inStoryFight(a, null), inWorld + " " + seenByTicket);
            } finally {
                l.discard();
            }
        } else if (wb != null) {
            wb.discard();
        }
    }

    // ------------------------------------------------------------------ 월드 보스의 부작용

    private static void worldBossSideEffects() {
        boolean none = true;
        for (String id : BomdRules.OTHER_BOSSES) none &= !Raid.countsAsFirstBoss(id) && PartyConfig.get().bosses.contains(id);
        check("3.90.5 killing a wild world boss does not count as the 「first boss」 that opens the raid NPCs (a story boss such as Captain Kas or the Wither still does)",
                none && Raid.countsAsFirstBoss(BomdRules.LICH) && Raid.countsAsFirstBoss("minecraft:wither"), none);
    }

    // ------------------------------------------------------------------ 퀘스트가 잡으라는 몹

    private static void questMobs(ServerLevel level, FakePlayer a, int gx, int y, int gz) {
        MobRules.Config c = MobRules.get();
        Zombie z = EntityType.ZOMBIE.create(level);
        if (z == null) return;
        java.util.function.BiPredicate<net.minecraft.server.level.ServerPlayer, String> keep = MobRules.questWantsHook;
        boolean keepFull = c.questMobsFull;
        try {
            a.setPos(gx + 0.5, y + 1, gz + 0.5);
            z.moveTo(gx + 20.5, y + 1, gz + 0.5, 0F, 0F);
            MobRules.questWantsHook = (p, id) -> p == a && id.equals("minecraft:zombie");
            boolean wanted = MobRules.questWanted(z, List.of(a));
            MobRules.questWantsHook = (p, id) -> false;
            boolean notWanted = !MobRules.questWanted(z, List.of(a));
            MobRules.questWantsHook = (p, id) -> true;
            z.moveTo(gx + 20.5 + c.questMobRadius + 40, y + 1, gz + 0.5, 0F, 0F);
            boolean far = !MobRules.questWanted(z, List.of(a));
            z.moveTo(gx + 20.5, y + 1, gz + 0.5, 0F, 0F);
            c.questMobsFull = false;
            boolean off = !MobRules.questWanted(z, List.of(a));
            check("3.90.5 a mod mob a nearby player's quest asks to slay keeps its full natural spawn rate (mob_rules.json spawn.questMobsFull, 128 blocks) — "
                            + "not for mobs no quest asks for, not far from that player, and not when switched off",
                    keepFull && c.questMobRadius == 128 && wanted && notWanted && far && off, wanted + " " + notWanted + " " + far + " " + off);
        } finally {
            MobRules.questWantsHook = keep;
            c.questMobsFull = keepFull;
            z.discard();
        }
    }
}
