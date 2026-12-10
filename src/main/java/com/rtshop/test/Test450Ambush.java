package com.rtshop.test;

import com.mojang.authlib.GameProfile;
import com.rtshop.economy.Economy;
import com.rtshop.item.ModItems;
import com.rtshop.quest.QuestManager;
import com.rtshop.rules.TownSpawn;
import com.rtshop.world.Ambush;
import com.rtshop.world.AmbushChestItem;
import com.rtshop.world.AmbushConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.event.entity.living.ShieldBlockEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * 4.5.0 자체 점검 — 기습 습격 (6단계, 사용자 12-10 13:21 「추천대로 하되 발생은 랜덤」 · 13:24 「빈도를 더 줄여줘」 → 90 ~ 210분 무작위, 마을 / 들판 반반,
 * 보상 「나 · 보통」). 설정 · 장 · 대장 체력 · 판돈 나누기 · 전리품 상자, 멀리 띄운 돌 바닥에서 들판 기습 세 파를 끝까지 (처치 · 피해 · 지킴 · 대장 · 판돈 · 상자),
 * 시간 초과, 마을 습격 (종 곁 · [합류] · 아무도 없으면 접음), 받지 않기 · 보스 곁, 접속하지 않은 사람의 상자. 화면 (보스 줄 · 시상대) 은 ClientSelfTest2.
 */
final class Test450Ambush {
    private Test450Ambush() {
    }

    static final int X = -30000 - 16 * 256, Z = -26000 - 1024, Y = 300, R = 36;

    static void run(MinecraftServer server, ServerLevel level) {
        SelfTest.section("4.5.0 (12-10: the ambush — random every 90-210 min, town raid or field ambush, three waves, contribution pot, podium)");
        AmbushConfig keep = AmbushConfig.get();
        TownSpawn.Config townKeep = TownSpawn.get();
        boolean pausedKeep = Ambush.pausedForTest;
        Ambush.pausedForTest = true;
        Ambush.stop(server);
        List<BlockPos> floor = new ArrayList<>();
        FakePlayer a = fresh(level, "t450_ash_a"), b = fresh(level, "t450_ash_b"), c = fresh(level, "t450_ash_c");
        try {
            numbers();
            for (int cx = (X - R - 1) >> 4; cx <= (X + R + 1) >> 4; cx++) for (int cz = (Z - R - 1) >> 4; cz <= (Z + R + 1) >> 4; cz++) level.getChunk(cx, cz);
            for (int dx = -R; dx <= R; dx++) {
                for (int dz = -R; dz <= R; dz++) {
                    BlockPos p = new BlockPos(X + dx, Y, Z + dz);
                    level.setBlock(p, Blocks.STONE.defaultBlockState(), 2);
                    floor.add(p);
                }
            }
            for (FakePlayer f : List.of(a, b, c)) Ambush.addTestPlayer(f);
            field(server, level, a, b);
            timeout(server, level, a);
            town(server, level, a, b, c);
            later(server, a);
        } finally {
            Ambush.stop(server);
            Ambush.clearTestPlayers();
            AmbushConfig.setForTest(keep);
            TownSpawn.setForTest(townKeep);
            Ambush.pausedForTest = pausedKeep;
            for (Entity e : level.getEntitiesOfClass(Entity.class, new AABB(X - 90, Y - 40, Z - 90, X + 90, Y + 40, Z + 90), e -> e.getTags().contains(Ambush.TAG))) e.discard();
            for (BlockPos p : floor) level.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
            for (FakePlayer f : List.of(a, b, c)) {
                QuestManager.reset(f);
                f.getInventory().clearContent();
            }
        }
    }

    private static FakePlayer fresh(ServerLevel level, String name) {
        UUID id = UUID.nameUUIDFromBytes(("rtshop:" + name).getBytes(StandardCharsets.UTF_8));
        FakePlayer p = FakePlayerFactory.get(level, new GameProfile(id, name));
        p.getInventory().clearContent();
        QuestManager.reset(p);
        p.setHealth(p.getMaxHealth());
        return p;
    }

    // ------------------------------------------------------------------ 수치

    private static void numbers() {
        AmbushConfig d = AmbushConfig.fresh(), back = AmbushConfig.roundTripForTest(d);
        boolean defaults = d.enabled && d.minMinutes == 90 && d.maxMinutes == 210 && d.townChance == 0.5 && d.poolPerPlayer == 3000
                && d.chapterMul.length == 5 && d.chapterMul[0] == 0.7 && d.chapterMul[1] == 0.85 && d.chapterMul[2] == 1 && d.chapterMul[3] == 1.2 && d.chapterMul[4] == 1.4
                && d.captainHp[0] == 80 && d.captainHp[1] == 160 && d.captainHp[2] == 170 && d.captainHp[3] == 230 && d.captainHp[4] == 260 && d.captainHpPerExtra == 0.6
                && d.chests[0] == 2 && d.chests[1] == 1 && d.chests[2] == 1 && d.timeLimitSeconds == 360 && d.minShareOfAverage == 0.10
                && d.chestMidTicket == 40 && d.chestGems == 30 && d.chestBossMaterial == 20 && d.chestGuard == 8 && d.chestHighTicket == 2
                && back.maxMinutes == 210 && back.chapterMul[4] == 1.4 && back.chests[0] == 2 && back.townRadius == d.townRadius;
        net.minecraft.util.RandomSource r = net.minecraft.util.RandomSource.create(450);
        double lo = 1e9, hi = 0, sum = 0;
        for (int i = 0; i < 400; i++) {
            double m = Ambush.rollDelay(d, r) / 1200.0;
            lo = Math.min(lo, m);
            hi = Math.max(hi, m);
            sum += m;
        }
        double mean = sum / 400;
        SelfTest.check("4.5.0 ambush settings (ambush.json): the next ambush comes after a random 90-210 minutes of play (mean about 2.5 h), town or field half and half, "
                        + "pot 3,000 G a fighter × chapter 0.7 · 0.85 · 1 · 1.2 · 1.4, captain HP 80 · 160 · 170 · 230 · 260 (+60% a person), chests 2 · 1 · 1",
                defaults && lo >= 90 && hi <= 210 && mean > 140 && mean < 160, String.format("%.1f-%.1f min · mean %.1f", lo, hi, mean));

        boolean med = Ambush.median(List.of(1)) == 1 && Ambush.median(List.of(1, 3)) == 1 && Ambush.median(List.of(1, 2, 5)) == 2 && Ambush.median(List.of(5, 5, 1, 1)) == 1
                && Ambush.median(List.of()) == 1;
        double h1 = Ambush.captainHp(d, 1, 1), h2 = Ambush.captainHp(d, 2, 3), h5 = Ambush.captainHp(d, 5, 12);
        SelfTest.check("4.5.0 the chapter is the middle of the fighters' chapters (lower middle, so one far-ahead player does not make it too hard), "
                        + "and the captain has about a third of that chapter's boss (1 person in ch.1 = 80, 3 in ch.2 = 352, 12 in the finale = 1,976)",
                med && h1 == 80 && Math.abs(h2 - 352) < 1e-6 && Math.abs(h5 - 1976) < 1e-6, h1 + " · " + h2 + " · " + h5);

        long[] g = Ambush.split(10000, new double[]{70, 20, 9.9, 0.1}, 0.10);
        long sum4 = g[0] + g[1] + g[2] + g[3];
        long[] solo = Ambush.split(2100, new double[]{5}, 0.10);
        long pot = Ambush.pool(d, 3, 2);
        SelfTest.check("4.5.0 the pot is shared by contribution: whoever fought at all gets at least 10% of the average share, the rest is split by score, "
                        + "nothing is lost to rounding, and one fighter alone takes it all (3 fighters in ch.2 = 7,650 G)",
                sum4 == 10000 && g[3] == 250 && g[0] > g[1] && g[1] > g[2] && g[2] > g[3] && solo[0] == 2100 && pot == 7650,
                java.util.Arrays.toString(g) + " · solo " + solo[0] + " · pot " + pot);

        boolean bands = AmbushChestItem.band(d, 0) == 0 && AmbushChestItem.band(d, 0.39) == 0 && AmbushChestItem.band(d, 0.41) == 1 && AmbushChestItem.band(d, 0.69) == 1
                && AmbushChestItem.band(d, 0.71) == 2 && AmbushChestItem.band(d, 0.89) == 2 && AmbushChestItem.band(d, 0.91) == 3 && AmbushChestItem.band(d, 0.979) == 3
                && AmbushChestItem.band(d, 0.99) == 4;
        AmbushConfig.setForTest(d);
        List<ItemStack> mid = AmbushChestItem.roll(2, 0.2, r), gems = AmbushChestItem.roll(2, 0.5, r), boss1 = AmbushChestItem.roll(1, 0.8, r),
                guard = AmbushChestItem.roll(3, 0.95, r), high = AmbushChestItem.roll(4, 0.995, r);
        String midId = id(mid), bossId = id(boss1), highId = id(high);
        boolean items = mid.size() == 1 && midId.matches("rtshop:gacha_ticket_(accessory_|pet_)?mid") && gems.size() == 2 && boss1.size() == 1
                && (bossId.equals("minecraft:nether_star") || bossId.equals("minecraft:netherite_upgrade_smithing_template") || bossId.equals("irons_spellbooks:dragonskin"))
                && guard.size() == 1 && guard.get(0).is(ModItems.GUARD_DAMAGE.get()) && highId.matches("rtshop:gacha_ticket_(accessory_|pet_)?high");
        SelfTest.check("4.5.0 the ambush spoils chest draws one: mid ticket 40% · two gems (common + fine) 30% · that chapter's boss material 20% · "
                        + "enhance guard 8% · high ticket 2% (ticket kind at random)",
                bands && items, midId + " · " + id(gems) + " · " + bossId + " · " + id(guard) + " · " + highId);
        // 4.5.2 (사용자 12-10 20:24 「스포 방지」): 보스 재료는 여는 사람이 싸워 봤거나 잡은 보스의 것만 — 그 장에 없으면 앞 장, 하나도 없으면 보석 둘
        List<ItemStack> k1 = AmbushChestItem.roll(1, 0.8, r, b -> b.equals("minecraft:wither")),
                k2 = AmbushChestItem.roll(2, 0.8, r, b -> b.equals("minecraft:wither")), none = AmbushChestItem.roll(1, 0.8, r, b -> false);
        String k2Want = AmbushChestItem.chapterModsPresent(2) ? "minecraft:nether_star" : "minecraft:diamond_block";   // 2장 보스 모드가 없으면 예전처럼 대신 쓰는 것
        SelfTest.check("4.5.2 a spoils chest's boss material only comes from a boss its opener has met or beaten (the chapter's own first, then earlier chapters; "
                        + "knowing none gives two gems instead)",
                id(k1).equals("minecraft:nether_star") && id(k2).equals(k2Want) && none.size() == 2,
                id(k1) + " · ch.2 knowing only the Wither " + id(k2) + " (want " + k2Want + ") · knowing none " + id(none));
    }

    private static String id(List<ItemStack> l) {
        StringBuilder s = new StringBuilder();
        for (ItemStack st : l) {
            if (s.length() > 0) s.append('+');
            s.append(net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(st.getItem()));
        }
        return s.toString();
    }

    private static AmbushConfig cfg() {
        AmbushConfig c = AmbushConfig.fresh();
        c.fieldWarnSeconds = 1;
        c.townWarnSeconds = 5;
        return c;
    }

    private static List<LivingEntity> mobs(ServerLevel level, Ambush.Horde ev, int wave) {
        List<LivingEntity> out = new ArrayList<>();
        for (UUID id : ev.mobs) {
            if (level.getEntity(id) instanceof LivingEntity l && l.isAlive() && l.getPersistentData().getInt("rtshop_ambush_wave") == wave) out.add(l);
        }
        return out;
    }

    // ------------------------------------------------------------------ 들판 기습 세 파

    private static void field(MinecraftServer server, ServerLevel level, FakePlayer a, FakePlayer b) {
        AmbushConfig c = cfg();
        c.captainHp = new double[]{400, 160, 170, 230, 260};   // 대장의 받는 피해 나누기 (최대 체력 250 위) 를 보려고
        AmbushConfig.setForTest(c);
        a.moveTo(X + 0.5, Y + 1, Z + 0.5, 0, 0);
        b.moveTo(X + 2.5, Y + 1, Z + 0.5, 0, 0);
        boolean eligible = Ambush.eligible(a, true);
        Ambush.setOptOut(a, true);
        boolean refused = !Ambush.eligible(a, true) && Ambush.eligible(a, false);
        Ambush.setOptOut(a, false);
        Zombie big = EntityType.ZOMBIE.create(level);
        boolean nearBoss = false;
        if (big != null) {
            big.moveTo(X + 10.5, Y + 1, Z + 0.5, 0, 0);
            big.getAttribute(Attributes.MAX_HEALTH).setBaseValue(400);
            big.setNoAi(true);
            level.addFreshEntity(big);
            nearBoss = !Ambush.eligible(a, true);
            big.discard();
        }
        SelfTest.check("4.5.0 a field ambush may fall on a player out in the overworld, but not on one who switched it off (/rtshop ambush optout) "
                + "or who is near a boss", eligible && refused && nearBoss && Ambush.eligible(a, true), eligible + "/" + refused + "/" + nearBoss);

        long walletA = Economy.wallet(a), walletB = Economy.wallet(b);
        Ambush.Horde ev = Ambush.start(server, Ambush.Kind.FIELD, a);
        boolean started = ev != null && ev.phase == Ambush.Phase.WARN && a.getUUID().equals(ev.target) && Ambush.current() == ev
                && Ambush.start(server, Ambush.Kind.FIELD, b) == null;
        if (ev == null) {
            SelfTest.check("4.5.0 a field ambush starts beside the chosen player", false, "null");
            return;
        }
        long now = ev.warnUntil + (20 - ev.warnUntil % 20) % 20;
        Ambush.tickForTest(server, now);
        List<LivingEntity> w1 = mobs(level, ev, 1);
        boolean ring = !w1.isEmpty();
        for (LivingEntity m : w1) {
            double d = Math.sqrt(m.distanceToSqr(X + 0.5, m.getY(), Z + 0.5));
            ring &= d >= 12.5 && d <= 23.5 && m.getType() == EntityType.PILLAGER && m.getTags().contains(Ambush.TAG);
        }
        SelfTest.check("4.5.0 wave 1: 4 + 2 × fighters pillagers (here 8) stand in a ring 14-22 blocks around the player; the chapter is the fighters' middle (ch.1)",
                started && ev.phase == Ambush.Phase.WAVE && ev.wave == 1 && w1.size() == 8 && ring && ev.chapter == 1 && ev.people == 2,
                started + " · wave " + ev.wave + " · " + w1.size() + " mobs · ring " + ring + " · ch " + ev.chapter + " · people " + ev.people);

        // 첫 파: A 가 여섯 · B 가 둘을 잡음 → 다음 틱에 둘째 파
        for (int i = 0; i < w1.size(); i++) {
            FakePlayer k = i < 6 ? a : b;
            w1.get(i).hurt(k.damageSources().playerAttack(k), 1000F);
        }
        Ambush.Contrib ka = ev.contrib.get(a.getUUID()), kb = ev.contrib.get(b.getUUID());
        boolean counted = ka != null && kb != null && ka.kills == 6 && kb.kills == 2 && ka.damage > 100 && kb.damage > 30;
        now += 20;
        Ambush.tickForTest(server, now);
        List<LivingEntity> w2 = mobs(level, ev, 2);
        int vind = 0;
        for (LivingEntity m : w2) if (m.getType() == EntityType.VINDICATOR) vind++;
        SelfTest.check("4.5.0 kills and damage count for whoever dealt them, and when a wave is down to a quarter the next comes (wave 2: 4 vindicators + 4 pillagers)",
                counted && ev.wave == 2 && w2.size() == 8 && vind == 4,
                (ka == null ? "-" : ka.kills + "/" + Math.round(ka.damage)) + " · " + (kb == null ? "-" : kb.kills + "/" + Math.round(kb.damage)) + " · wave " + ev.wave + " · " + w2.size() + " (" + vind + " vind)");

        // 지킴: B 가 방패로 막은 피해
        if (!w2.isEmpty()) Ambush.onShield(new ShieldBlockEvent(b, b.damageSources().mobAttack(w2.get(0)), 6F));
        double guard = kb == null ? 0 : kb.guard;
        for (LivingEntity m : w2) m.hurt(b.damageSources().playerAttack(b), 1000F);
        now += 20;
        Ambush.tickForTest(server, now);
        List<LivingEntity> w3 = mobs(level, ev, 3);
        LivingEntity cap = null;
        for (LivingEntity m : w3) if (m.getTags().contains(Ambush.CAPTAIN)) cap = m;
        double target = Ambush.captainHp(c, 1, 2);
        boolean captain = cap != null && Math.abs(cap.getMaxHealth() - Ambush.CAPTAIN_MAX) < 0.01 && cap.hasEffect(MobEffects.GLOWING) && cap.hasCustomName()
                && cap.getMaxHealth() < 300 && w3.size() == 5;
        // 대장: 받는 피해를 (목표 체력 ÷ 250) 로 나누고, 기여는 나누기 전 그대로
        double before = ka == null ? 0 : ka.damage;
        float hp0 = cap == null ? 0 : cap.getHealth();
        if (cap != null) cap.hurt(a.damageSources().playerAttack(a), 100F);
        double took = cap == null ? 0 : hp0 - cap.getHealth(), credited = (ka == null ? 0 : ka.damage) - before;
        SelfTest.check("4.5.0 wave 3: the glowing Ashen Horde Captain (+4 guards) — its max health stays under the boss line (250) and the rest of its "
                        + "health (here 640) comes from dividing the damage it takes, while contribution counts the full hit; blocked damage counts as guarding",
                captain && took > 1 && took <= 100 * Ambush.CAPTAIN_MAX / target + 0.01 && Math.abs(credited - took * target / Ambush.CAPTAIN_MAX) < 0.5
                        && Math.abs(guard - 6) < 0.01,
                (cap == null ? "no captain" : "max " + cap.getMaxHealth()) + " · took " + String.format("%.1f", took) + " · credited " + String.format("%.1f", credited)
                        + " · guard " + guard + " · " + w3.size() + " in wave 3");

        // 대장을 A 가 쓰러뜨림 → 다음 틱에 막음 · 판돈 · 상자
        for (LivingEntity m : w3) if (m != cap) m.hurt(b.damageSources().playerAttack(b), 1000F);
        if (cap != null) cap.hurt(a.damageSources().playerAttack(a), 100000F);
        now += 20;
        Ambush.tickForTest(server, now);
        Ambush.Horde done = Ambush.lastForTest;
        long ga = Economy.wallet(a) - walletA, gb = Economy.wallet(b) - walletB;
        int ca = chests(a), cb = chests(b);
        long pool = Ambush.pool(c, 2, 1);
        boolean cleared = level.getEntitiesOfClass(Entity.class, new AABB(X - 60, Y - 20, Z - 60, X + 60, Y + 20, Z + 60), e -> e.isAlive() && e.getTags().contains(Ambush.TAG)).isEmpty();   // 쓰러진 몹은 죽는 모습(1초) 뒤에 사라짐
        String sent = Ambush.lastSentForTest;
        SelfTest.check("4.5.0 bringing down the captain wins: the pot (2 fighters in ch.1 = 4,200 G) is split by contribution (the captain's slayer first), "
                        + "1st gets 2 spoils chests and 2nd 1, the horde vanishes and both get the podium",
                done == ev && ev.phase == Ambush.Phase.WON && Ambush.current() == null && ga + gb == pool && pool == 4200 && ga > gb && gb > 0
                        && ca == 2 && cb == 1 && cleared && sent.contains("\"won\":true") && sent.contains("t450_ash_a"),
                "gold " + ga + " + " + gb + " = " + (ga + gb) + " / " + pool + " · chests " + ca + "/" + cb + " · cleared " + cleared);

        // 상자 열기
        ItemStack chest = null;
        for (int i = 0; i < a.getInventory().getContainerSize(); i++) if (a.getInventory().getItem(i).is(ModItems.AMBUSH_CHEST.get())) chest = a.getInventory().getItem(i);
        int opened0 = AmbushChestItem.openedForTest, count0 = chest == null ? 0 : chest.getCount();
        List<ItemStack> got = chest == null ? List.of() : AmbushChestItem.open(a, chest);
        SelfTest.check("4.5.0 opening a spoils chest (right-click) uses one and hands over what it draws", chest != null && AmbushChestItem.openedForTest == opened0 + 1
                && chest.getCount() == count0 - 1 && !got.isEmpty() && AmbushChestItem.chapter(chest) == 1, id(got));
    }

    private static int chests(FakePlayer p) {
        int n = 0;
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
            ItemStack s = p.getInventory().getItem(i);
            if (s.is(ModItems.AMBUSH_CHEST.get())) n += s.getCount();
        }
        return n;
    }

    // ------------------------------------------------------------------ 시간 초과

    private static void timeout(MinecraftServer server, ServerLevel level, FakePlayer a) {
        AmbushConfig c = cfg();
        AmbushConfig.setForTest(c);
        a.getInventory().clearContent();
        a.moveTo(X + 0.5, Y + 1, Z + 0.5, 0, 0);
        long wallet = Economy.wallet(a);
        Ambush.Horde ev = Ambush.start(server, Ambush.Kind.FIELD, a);
        if (ev == null) {
            SelfTest.check("4.5.0 a second field ambush starts", false);
            return;
        }
        long now = ev.warnUntil + (20 - ev.warnUntil % 20) % 20;
        Ambush.tickForTest(server, now);
        List<LivingEntity> w1 = mobs(level, ev, 1);
        if (!w1.isEmpty()) w1.get(0).hurt(a.damageSources().playerAttack(a), 1000F);
        Ambush.tickForTest(server, ev.firstWaveAt + c.timeLimitSeconds * 20L + 20);
        boolean cleared = level.getEntitiesOfClass(Entity.class, new AABB(X - 60, Y - 20, Z - 60, X + 60, Y + 20, Z + 60), e -> e.isAlive() && e.getTags().contains(Ambush.TAG)).isEmpty();   // 쓰러진 몹은 죽는 모습(1초) 뒤에 사라짐
        SelfTest.check("4.5.0 if the captain is not down within 6 minutes the horde scatters: no reward and no other penalty",
                Ambush.lastForTest == ev && ev.phase == Ambush.Phase.FAILED && "time".equals(ev.endReason) && Economy.wallet(a) == wallet && chests(a) == 0
                        && Ambush.current() == null && cleared && Ambush.lastSentForTest.contains("\"won\":false"),
                ev.phase + " " + ev.endReason + " · cleared " + cleared);
    }

    // ------------------------------------------------------------------ 마을 습격

    private static void town(MinecraftServer server, ServerLevel level, FakePlayer a, FakePlayer b, FakePlayer far) {
        AmbushConfig c = cfg();
        AmbushConfig.setForTest(c);
        TownSpawn.Config t = TownSpawn.fresh();
        t.set = true;
        t.dim = "minecraft:overworld";
        t.x = X + 0.5;
        t.y = Y + 1;
        t.z = Z + 0.5;
        TownSpawn.setForTest(t);
        a.moveTo(X + 0.5, Y + 1, Z + 0.5, 0, 0);
        b.moveTo(X + 3.5, Y + 1, Z + 0.5, 0, 0);
        far.moveTo(X + 3000.5, Y + 1, Z + 0.5, 0, 0);
        boolean noField = !Ambush.eligible(a, true);
        Ambush.Horde ev = Ambush.start(server, Ambush.Kind.TOWN, null);
        if (ev == null) {
            SelfTest.check("4.5.0 a town raid starts when someone is in town", false, "null");
            return;
        }
        // [합류]: 마을 밖의 사람은 마을로 한 번 (바로), 이미 마을에 있는 사람은 그대로
        String j1 = Ambush.join(far).getString(), j2 = Ambush.join(far).getString(), j3 = Ambush.join(a).getString();
        // 가짜 플레이어는 순간이동을 받지 않으므로 (귀환권 시험과 같이) 보낼 자리로 본다 — 옮기는 것은 귀환권과 같은 TownSpawn.send
        TownSpawn.Arrival to = TownSpawn.townPoint(server);
        boolean came = j1.equals(net.minecraft.network.chat.Component.translatable("rtshop.ambush.joined_town").getString()) && ev.teleported.contains(far.getUUID())
                && to != null && Math.abs(to.x() - (X + 0.5)) < 0.01 && Math.abs(to.z() - (Z + 0.5)) < 0.01;
        far.moveTo(X + 3000.5, Y + 1, Z + 0.5, 0, 0);
        long now = ev.warnUntil + (20 - ev.warnUntil % 20) % 20;
        Ambush.tickForTest(server, now);
        List<LivingEntity> w1 = mobs(level, ev, 1);
        double mean = 0;
        for (LivingEntity m : w1) mean += Math.atan2(m.getZ() - (Z + 0.5), m.getX() - (X + 0.5));
        boolean gate = !w1.isEmpty();
        for (LivingEntity m : w1) {
            double ang = Math.atan2(m.getZ() - (Z + 0.5), m.getX() - (X + 0.5));
            double diff = Math.abs(Math.atan2(Math.sin(ang - ev.gateAngle), Math.cos(ang - ev.gateAngle)));
            double d = Math.sqrt(m.distanceToSqr(X + 0.5, m.getY(), Z + 0.5));
            gate &= diff <= Math.toRadians(41) && d >= 18.5 && d <= 35.5;
        }
        // 종 곁: 무리가 32칸 안에 있으면 1초마다 「지킴」 2
        for (LivingEntity m : w1) m.teleportTo(X + 20.5, Y + 1, Z + 0.5);
        Ambush.Contrib before = Ambush.contribForTest(a);
        double bell0 = before == null ? 0 : before.bell;
        now += 20;
        Ambush.tickForTest(server, now);
        Ambush.Contrib after = ev.contrib.get(a.getUUID());
        double bell = after == null ? 0 : after.bell - bell0;
        SelfTest.check("4.5.0 town raid: the bell rings, then the horde comes from one side (the 'gate', within ±40°, 20-34 blocks out); [Join] takes someone "
                        + "far away straight to town once, and standing by the bell while the horde presses on counts as guarding; no field ambush starts inside town",
                noField && w1.size() == 8 && gate && came && !j1.equals(j2) && j3.equals(net.minecraft.network.chat.Component.translatable("rtshop.ambush.already_town").getString())
                        && Math.abs(bell - c.bellPerSecond) < 0.01,
                "noField " + noField + " · " + w1.size() + " mobs · gate " + gate + " · came " + came + " · bell +" + bell + " · " + j1 + " / " + j2 + " / " + j3);
        Ambush.stop(server);
        boolean stopped = Ambush.current() == null && "stop".equals(ev.endReason);

        // 마을에 아무도 없게 되면 접음
        Ambush.Horde ev2 = Ambush.start(server, Ambush.Kind.TOWN, null);
        a.moveTo(X + 3000.5, Y + 1, Z + 0.5, 0, 0);
        b.moveTo(X + 3000.5, Y + 1, Z + 0.5, 0, 0);
        if (ev2 != null) Ambush.tickForTest(server, ev2.warnUntil + 20);
        boolean folded = ev2 != null && Ambush.current() == null && "cancel".equals(ev2.endReason) && ev2.mobs.isEmpty();
        Ambush.Horde ev3 = Ambush.start(server, Ambush.Kind.TOWN, null);
        SelfTest.check("4.5.0 a town raid with no one left in town folds before the first wave (and none starts when the town is empty)",
                stopped && folded && ev3 == null, stopped + "/" + folded + "/" + (ev3 == null));
        if (ev3 != null) Ambush.stop(server);
    }

    // ------------------------------------------------------------------ 접속하지 않은 사람의 상자

    private static void later(MinecraftServer server, FakePlayer a) {
        a.getInventory().clearContent();
        Ambush.Data d = Ambush.Data.get(server);
        d.chests.put(a.getUUID(), new ArrayList<>(List.of(2, 2)));
        Ambush.onLogin(new PlayerEvent.PlayerLoggedInEvent(a));
        int n = chests(a);
        ItemStack first = null;
        for (int i = 0; i < a.getInventory().getContainerSize(); i++) if (a.getInventory().getItem(i).is(ModItems.AMBUSH_CHEST.get())) first = a.getInventory().getItem(i);
        SelfTest.check("4.5.0 spoils chests won while offline are handed over at the next login (Gold went to the bank at once)",
                n == 2 && first != null && AmbushChestItem.chapter(first) == 2 && !d.chests.containsKey(a.getUUID()), n + " chests");
        a.getInventory().clearContent();
    }
}
