package com.rtshop.test;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.rtshop.compat.BomdRules;
import com.rtshop.party.BossCredit;
import com.rtshop.party.BossScale;
import com.rtshop.party.PartyConfig;
import com.rtshop.rules.MobRules;
import com.rtshop.story.BossIntros;
import com.rtshop.story.StoryArena;
import com.rtshop.story.StoryConfig;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.entity.living.LivingHurtEvent;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import static com.rtshop.test.SelfTest.check;

/**
 * 3.90.4 자체 점검 (사용자 11-30 09:38): Q-1 보스별 체력 배율 · Q-2 인원이 많으면 낮아지는 처치 인정 기준 · Q-3 끝난 싸움도 표를 쓰는 재도전권 ·
 * Q-4 인원별 보정 수치 · Q-5 월드 보스(보정 · 등장 연출 · 순위 · 처치 알림).
 */
final class Test3904 {
    private Test3904() {
    }

    static void run(MinecraftServer server, ServerLevel level, FakePlayer a, FakePlayer b, int gx, int y, int gz) {
        SelfTest.section("3.90.4 (11-30 09:38 requests: boss health, kill credit, retry ticket, world bosses)");
        Test389.step("kill credit share by party size", () -> credit(server, level, a, b, gx, y, gz));
        Test389.step("per-boss health multiplier", () -> healthMul(level, a, gx, y, gz));
        Test389.step("bosses never grow unkillable: ceiling and heal scaling", () -> safety(level, a, gx, y, gz));
        Test389.step("retry ticket is spent on a finished fight", Test3904::retry);
        Test389.step("world bosses: scaling, entrance, announcement", () -> worldBosses(server, level, a, gx, y, gz));
    }

    // ------------------------------------------------------------------ Q-2 처치 인정 기준

    private static boolean qualifies(MinecraftServer server, ServerLevel level, FakePlayer a, FakePlayer b, int fighters, double pa, double pb, int gx, int y, int gz) {
        Zombie boss = EntityType.ZOMBIE.create(level);
        if (boss == null) return false;
        try {
            boss.moveTo(gx + 0.5, y + 6, gz + 0.5, 0F, 0F);
            BossScale.apply(boss, fighters, null);
            BossCredit.record(boss, a, (float) (boss.getMaxHealth() * pa / 100.0));
            BossCredit.record(boss, b, (float) (boss.getMaxHealth() * pb / 100.0));
            List<ServerPlayer> q = BossCredit.qualified(boss, server);
            return q.contains(a) && !q.contains(b) && BossCredit.fighters(boss) == Math.max(2, fighters);
        } finally {
            BossCredit.forget(boss);
            boss.discard();
        }
    }

    private static void credit(MinecraftServer server, ServerLevel level, FakePlayer a, FakePlayer b, int gx, int y, int gz) {
        PartyConfig c = PartyConfig.get();
        check("3.90.4 Q-2 the kill-credit share drops with more fighters: the smaller of 10% and half a fair share (1-5 fighters 10%, 6 = 8.33%, 8 = 6.25%, 12 = 4.17%)",
                c.bossCreditPercent == 10.0 && c.bossCreditFairShare == 0.5 && BossCredit.creditPercent(1) == 10.0 && BossCredit.creditPercent(4) == 10.0 && BossCredit.creditPercent(5) == 10.0
                        && Math.abs(BossCredit.creditPercent(6) - 8.3333) < 1e-3 && Math.abs(BossCredit.creditPercent(8) - 6.25) < 1e-9
                        && Math.abs(BossCredit.creditPercent(12) - 4.1667) < 1e-3,
                BossCredit.creditPercent(4) + " " + BossCredit.creditPercent(6) + " " + BossCredit.creditPercent(8) + " " + BossCredit.creditPercent(12));
        boolean addA = !com.rtshop.raid.Raid.TEST_PLAYERS.contains(a), addB = !com.rtshop.raid.Raid.TEST_PLAYERS.contains(b);
        if (addA) com.rtshop.raid.Raid.TEST_PLAYERS.add(a);
        if (addB) com.rtshop.raid.Raid.TEST_PLAYERS.add(b);
        double keep = c.bossCreditFairShare;
        try {
            boolean four = qualifies(server, level, a, b, 4, 11, 9, gx, y, gz);
            boolean eight = qualifies(server, level, a, b, 8, 7, 6, gx, y, gz);
            boolean twelve = qualifies(server, level, a, b, 12, 4.5, 4, gx, y, gz);
            c.bossCreditFairShare = 0;
            boolean off = qualifies(server, level, a, b, 12, 11, 9, gx, y, gz) && BossCredit.creditPercent(12) == 10.0;
            check("3.90.4 Q-2 with 4 fighters 11% counts and 9% does not; with 8 fighters 7% counts and 6% does not; with 12 fighters 4.5% counts and 4% does not "
                    + "(bossCreditFairShare 0 turns it off: 10% for everyone)", four && eight && twelve && off, four + " " + eight + " " + twelve + " " + off);
        } finally {
            c.bossCreditFairShare = keep;
            if (addA) com.rtshop.raid.Raid.TEST_PLAYERS.remove(a);
            if (addB) com.rtshop.raid.Raid.TEST_PLAYERS.remove(b);
        }
    }

    // ------------------------------------------------------------------ Q-1 보스별 체력 배율

    private static void healthMul(ServerLevel level, FakePlayer a, int gx, int y, int gz) {
        PartyConfig c = PartyConfig.get();
        Zombie half = EntityType.ZOMBIE.create(level), four = EntityType.ZOMBIE.create(level), raid = EntityType.ZOMBIE.create(level);
        if (half == null || four == null || raid == null) return;
        Double before = c.bossHealthMul.put("minecraft:zombie", 0.5);
        try {
            LivingHurtEvent hitHalf = new LivingHurtEvent(half, level.damageSources().magic(), 10F);
            BossScale.onHurt(hitHalf);
            BossScale.apply(four, 4, null);
            LivingHurtEvent hitFour = new LivingHurtEvent(four, level.damageSources().magic(), 10F);
            BossScale.onHurt(hitFour);
            raid.addTag(com.rtshop.raid.Raid.BOSS_TAG);
            LivingHurtEvent hitRaid = new LivingHurtEvent(raid, level.damageSources().magic(), 10F);
            BossScale.onHurt(hitRaid);
            double expectFour = 10.0 / (BossScale.healthMul(4) * 0.5);
            c.bossHealthMul.remove("minecraft:zombie");
            LivingHurtEvent hitPlain = new LivingHurtEvent(half, level.damageSources().magic(), 10F);
            BossScale.onHurt(hitPlain);
            check("3.90.4 Q-1 a boss with a health multiplier in party.json (bossHealthMul) takes its hits divided by it — 0.5 = half the health, also alone; "
                            + "it multiplies with the party scaling; raid bosses and unlisted mobs are untouched",
                    Math.abs(hitHalf.getAmount() - 20F) < 1e-4 && Math.abs(hitFour.getAmount() - expectFour) < 1e-3 && hitRaid.getAmount() == 10F && hitPlain.getAmount() == 10F
                            && BossScale.bossMul(raid) == 1.0,
                    hitHalf.getAmount() + " " + hitFour.getAmount() + " (" + expectFour + ") " + hitRaid.getAmount() + " " + hitPlain.getAmount());
            // 사용자가 표를 보고 정한 기본값: 선장 카스 300 → 240 (×0.8) · 위더 600 → 450 (×0.75), 나머지는 그대로
            java.util.Map<String, Double> def = PartyConfig.fresh().bossHealthMul;
            net.minecraft.world.entity.boss.wither.WitherBoss wither = EntityType.WITHER.create(level);
            float witherHit = -1F;
            double witherMul = -1;
            if (wither != null) {
                try {
                    LivingHurtEvent hitWither = new LivingHurtEvent(wither, level.damageSources().magic(), 9F);
                    BossScale.onHurt(hitWither);
                    witherHit = hitWither.getAmount();
                    witherMul = BossScale.bossMul(wither);
                } finally {
                    wither.discard();
                }
            }
            boolean chapters = def.size() == 2 + PartyConfig.TUNED_3_94_22.size() + PartyConfig.CHAPTER2_BOSSES.size() + PartyConfig.CHAPTER3_BOSSES.size() + PartyConfig.CHAPTER4_BOSSES.size() + 1
                    + PartyConfig.WORLD_BOSSES.size()
                    && PartyConfig.CHAPTER2_BOSSES.size() == 8 && PartyConfig.CHAPTER3_BOSSES.size() == 2 && PartyConfig.CHAPTER4_BOSSES.size() == 6;
            // 3.94.23 (BN-2): 방어가 높은 두 보스는 낮춤 — 애쉬로드 ×1.2 · 시로크 ×1.5
            for (String id : PartyConfig.CHAPTER2_BOSSES) {
                double want = id.equals(PartyConfig.ASHLORD) ? 1.2 : id.equals(PartyConfig.SIROK) ? 1.5 : 2.0;
                chapters &= Double.valueOf(want).equals(def.get(id));
            }
            for (String id : PartyConfig.CHAPTER3_BOSSES) chapters &= Double.valueOf(2.5).equals(def.get(id));
            for (String id : PartyConfig.CHAPTER4_BOSSES) chapters &= Double.valueOf(1.5).equals(def.get(id));   // 4.1.2: 1.3 → 1.5
            for (String id : PartyConfig.WORLD_BOSSES) chapters &= Double.valueOf(1.2).equals(def.get(id));      // 4.1.2: 월드 보스 ×1.2
            boolean untouched = true;
            for (String id : List.of("minecraft:warden", "minecraft:elder_guardian", "illusioner:illusioner", "cataclysm:scylla", "block_factorys_bosses:kraken")) {
                untouched &= !def.containsKey(id);
            }
            check("3.90.4 Q-1 the values the user chose from the boss health table: Captain Kas (the Night Lich) ×0.8 = 300 → 240, the Wither ×0.5 = 600 → 300 (3.94.21 WN-1, was ×0.75 — a 9-damage hit lands as 18)",
                    Double.valueOf(0.8).equals(def.get(BomdRules.LICH)) && Double.valueOf(0.5).equals(def.get("minecraft:wither")) && c.bossHealthMul.equals(def)
                            && witherMul == 0.5 && Math.abs(witherHit - 18F) < 1e-3, c.bossHealthMul + " " + witherMul + " " + witherHit);
            check("3.90.4 Q-6 later chapters' bosses last longer: chapter 2 ×2 (since 3.94.23 the Infernal Dragon ×1.2 and the Sandworm ×1.5), chapter 3 ×2.5 (not the Kraken — armour 20), "
                            + "chapter 4 ×1.5 and Ignis ×1.9 and the three world bosses ×1.2 (4.1.2, were ×1.3 · ×1.6 · ×1); "
                            + "the Warden, the Elder Guardian, the Illusioner and Scylla are unchanged (the Ender Dragon and the Twisted Warden: ×0.75 since 3.94.22 BN-1)",
                    chapters && untouched && Double.valueOf(1.9).equals(def.get("cataclysm:ignis")), def);
        } finally {
            if (before == null) c.bossHealthMul.remove("minecraft:zombie");
            else c.bossHealthMul.put("minecraft:zombie", before);
            half.discard();
            four.discard();
            raid.discard();
        }
    }

    // ------------------------------------------------------------------ Q-7 잡을 수 없을 만큼 강해지지 않게

    private static void safety(ServerLevel level, FakePlayer a, int gx, int y, int gz) {
        PartyConfig c = PartyConfig.get();
        Zombie twelve = EntityType.ZOMBIE.create(level), four = EntityType.ZOMBIE.create(level), weak = EntityType.ZOMBIE.create(level);
        if (twelve == null || four == null || weak == null) return;
        Double before = c.bossHealthMul.put("minecraft:zombie", 2.5);
        double keepCap = c.bossHealthMulCap;
        try {
            BossScale.apply(twelve, 12, null);
            BossScale.apply(four, 4, null);
            double product = BossScale.healthMul(12) * 2.5, capped = BossScale.totalMul(twelve), below = BossScale.totalMul(four);
            LivingHurtEvent hit = new LivingHurtEvent(twelve, level.damageSources().magic(), 10F);
            BossScale.onHurt(hit);
            c.bossHealthMulCap = 0;
            double uncapped = BossScale.totalMul(twelve);
            c.bossHealthMulCap = keepCap;
            check("3.90.4 Q-7 the health multiplier has a ceiling (party.json bossHealthMulCap, 20): a ×2.5 boss fought by twelve would be ×24.5 (3.94.15: +80% a fighter) "
                            + "and is held at ×20 (a 10-damage hit lands as 0.5), four fighters stay at the chosen ×8.5, and 0 removes the ceiling",
                    keepCap == 20.0 && Math.abs(product - 24.5) < 1e-9 && capped == 20.0 && Math.abs(below - 8.5) < 1e-9 && Math.abs(hit.getAmount() - 0.5F) < 1e-4
                            && Math.abs(uncapped - 24.5) < 1e-9, product + " " + capped + " " + below + " " + hit.getAmount() + " " + uncapped);
            net.minecraftforge.event.entity.living.LivingHealEvent healBoss = new net.minecraftforge.event.entity.living.LivingHealEvent(four, 8.5F);
            BossScale.onHeal(healBoss);
            c.bossHealthMul.put("minecraft:zombie", 0.5);
            net.minecraftforge.event.entity.living.LivingHealEvent healWeak = new net.minecraftforge.event.entity.living.LivingHealEvent(weak, 4F);
            BossScale.onHeal(healWeak);
            net.minecraftforge.event.entity.living.LivingHealEvent healPlayer = new net.minecraftforge.event.entity.living.LivingHealEvent(a, 4F);
            BossScale.onHeal(healPlayer);
            check("3.90.4 Q-7 a boss whose health is multiplied heals by that much less (8.5 healed on a ×8.5 boss counts as 1), so a boss that regenerates or drains "
                            + "cannot outheal a big party; bosses at ×1 or less and players heal as before",
                    c.bossHealScale && Math.abs(healBoss.getAmount() - 1F) < 1e-4 && healWeak.getAmount() == 4F && healPlayer.getAmount() == 4F,
                    healBoss.getAmount() + " " + healWeak.getAmount() + " " + healPlayer.getAmount());
        } finally {
            c.bossHealthMulCap = keepCap;
            if (before == null) c.bossHealthMul.remove("minecraft:zombie");
            else c.bossHealthMul.put("minecraft:zombie", before);
            twelve.discard();
            four.discard();
            weak.discard();
        }
    }

    // ------------------------------------------------------------------ Q-3 재도전권

    private static void retry() {
        StoryArena.reload();
        JsonObject old = JsonParser.parseString("{\"retryMinutes\":10,\"retryFreeWhenOver\":true}").getAsJsonObject();
        JsonObject kept = JsonParser.parseString("{\"retryMinutes\":10,\"retryFreeWhenOver\":true,\"retryVersion\":2}").getAsJsonObject();
        JsonObject before390 = JsonParser.parseString("{\"partyRange\":16}").getAsJsonObject();
        boolean flipped = StoryArena.retryUpgrade(old) && !old.get("retryFreeWhenOver").getAsBoolean() && old.get("retryVersion").getAsInt() == StoryArena.RETRY_VERSION;
        boolean left = !StoryArena.retryUpgrade(kept) && kept.get("retryFreeWhenOver").getAsBoolean() && !StoryArena.retryUpgrade(before390);
        check("3.90.4 Q-3 reopening a finished Memory Gate fight with the Boss Retry Ticket spends the ticket (retryFreeWhenOver false); "
                        + "a story_arenas.json from 3.90.0-3.90.3 is switched once, and an operator's later choice is kept",
                !StoryArena.retryFreeWhenOver && flipped && left, StoryArena.retryFreeWhenOver + " " + flipped + " " + left);
    }

    // ------------------------------------------------------------------ Q-5 월드 보스

    private static void worldBosses(MinecraftServer server, ServerLevel level, FakePlayer a, int gx, int y, int gz) {
        Set<String> fresh = PartyConfig.fresh().bosses;
        Set<String> from390 = new LinkedHashSet<>(List.of("minecraft:wither", BomdRules.LICH));
        boolean up = PartyConfig.upgradeBosses(from390, true, true, 390);
        Set<String> current = new LinkedHashSet<>(List.of("minecraft:wither"));
        boolean noUp = !PartyConfig.upgradeBosses(current, true, true, PartyConfig.BOSSES_ADDED);
        java.util.Map<String, StoryConfig.Intro> intros = StoryConfig.defaults();
        boolean listed = true, intro = true, cams = true, named = true;
        for (String id : BomdRules.OTHER_BOSSES) {
            listed &= fresh.contains(id) && from390.contains(id) && !current.contains(id);
            StoryConfig.Intro in = intros.get(id);
            intro &= in != null && !in.name.isEmpty() && !in.epithet.isEmpty() && in.lore.size() >= 3 && StoryConfig.get().intros.containsKey(id);
            cams &= !"orbit".equals(BossIntros.camOf(id));
            named &= BomdRules.WORLD_BOSS_NAMES.containsKey(id);
        }
        check("3.90.4 Q-5 the three world bosses (obsidilith, gauntlet, void blossom) are on the party's boss list — scaled by fighters, kill credit, the 「bosses」 ranking — "
                        + "also in a party.json from 3.90 (added once); each has an entrance (its own camera move), a title and a story",
                up && noUp && listed && intro && cams && named, up + " " + noUp + " " + listed + " " + intro + " " + cams + " " + named);
        Zombie stand = EntityType.ZOMBIE.create(level);
        if (stand != null) {
            try {
                stand.moveTo(gx + 0.5, y + 6, gz + 0.5, 0F, 0F);
                net.minecraft.network.chat.Component msg = BomdRules.slainMessage(stand, List.of(a));
                String text = msg == null ? "" : msg.getContents().toString();
                int n = BomdRules.announcedForTest;
                boolean first = BomdRules.announce(stand, List.of(a)), second = BomdRules.announce(stand, List.of(a));
                boolean nobody = BomdRules.slainMessage(stand, List.of()) == null;
                check("3.90.4 Q-5 when a world boss falls the whole server is told once, with the names of those who earned the kill (bomd.json: announceKill)",
                        text.contains("rtshop.worldboss.slain") && first && !second && nobody && BomdRules.announcedForTest == n + 1 && BomdRules.get().announceKill,
                        text.length() > 120 ? text.substring(0, 120) : text);
            } finally {
                stand.discard();
            }
        }
        if (!BomdRules.loaded()) return;
        StringBuilder sb = new StringBuilder();
        boolean ok = true;
        for (String id : BomdRules.OTHER_BOSSES) {
            EntityType<?> type = net.minecraftforge.registries.ForgeRegistries.ENTITY_TYPES.getValue(net.minecraft.resources.ResourceLocation.tryParse(id));
            net.minecraft.world.entity.Entity e = type == null ? null : type.create(level);
            if (!(e instanceof LivingEntity l)) {
                ok = false;
                sb.append(id).append("=missing ");
                continue;
            }
            try {
                boolean good = PartyConfig.get().bosses.contains(id) && BossCredit.isBoss(l) && BossScale.isScaled(l) && MobRules.boss(l) && BomdRules.worldBoss(l)
                        && BossScale.apply(l, 3, null) && BossScale.members(l) == 3;
                ok &= good;
                sb.append(id).append('=').append(good).append(" hp ").append(l.getMaxHealth()).append(' ');
            } finally {
                e.discard();
            }
        }
        check("3.90.4 Q-5 in the pack the three world bosses count as bosses: fighters are counted on them (health and attack scale like a story boss)", ok, sb.toString().trim());
    }
}
