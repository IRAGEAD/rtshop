package com.rtshop.test;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.rtshop.economy.Economy;
import com.rtshop.growth.Growth;
import com.rtshop.growth.GrowthData;
import com.rtshop.growth.SkillTrees;
import com.rtshop.job.JobConfig;
import com.rtshop.job.JobData;
import com.rtshop.job.Jobs;
import com.rtshop.shop.ShopLoader;
import com.rtshop.shop.ShopServer;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.util.FakePlayer;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 4.1.0 자체 점검 — 4단계 성장 (사용자 12-08 답 A 나 · B 나 · C 가 · 트리 「보통」 · 1점 「300 + 30」):
 * 생활 직업 레벨 (곡선 · 경험치 · Lv 30 에 1.5배 · 레벨마다 1점) · 스킬 트리 (아홉 · 32점 · 차례 · 레벨 문 · 끝 칸) · 효과 (패시브 · 속성 · 직업 무기) ·
 * 마크 경험치로 사기 · 직업 안내인 앞 되돌리기 · 저장 · 일마다의 경험치 (광부 실크 터치 · 놓은 광석 · 어부 · 요리사 손요리만) · 명령 · 글.
 */
final class Test410 {
    private Test410() {
    }

    static void run(MinecraftServer server, ServerLevel level, FakePlayer a) {
        SelfTest.section("4.1.0 (12-08: growth — life job levels · skill trees · skill points)");
        Growth.fakeForTest = true;
        try {
            Test389.step("4.1.0 curve and trees", Test410::curve);
            Test389.step("4.1.0 job XP and levels", () -> levels(server, level));
            Test389.step("4.1.0 learning rules", () -> rules(server, level));
            Test389.step("4.1.0 tree effects", () -> effects(server, level));
            Test389.step("4.1.0 buying points with experience", () -> buying(server, level));
            Test389.step("4.1.0 reset at the job guide", () -> reset(server, level));
            Test389.step("4.1.0 XP from the work", () -> work(server, level));
            Test389.step("4.1.0 screen data, commands, text", () -> screen(server, level));
        } finally {
            Growth.fakeForTest = false;
        }
    }

    private static FakePlayer player(MinecraftServer server, ServerLevel level, String name, String combat, String life) {
        FakePlayer p = Test398.fresh(level, name);
        GrowthData.get(server).remove(p.getUUID());
        JobData.Entry e = JobData.get(server).of(p.getUUID());
        e.set(JobConfig.COMBAT, combat, 0);
        e.set(JobConfig.LIFE, life, 0);
        JobData.get(server).setDirty();
        p.setExperienceLevels(0);
        p.setExperiencePoints(0);
        Jobs.applyAttributes(p);
        return p;
    }

    private static void points(MinecraftServer server, FakePlayer p, int n) {
        GrowthData d = GrowthData.get(server);
        d.of(p.getUUID()).points = n;
        d.setDirty();
    }

    private static boolean near(double a, double b) {
        return Math.abs(a - b) < 1e-6;
    }

    // ------------------------------------------------------------------ 곡선 · 나무

    private static void curve() {
        int total = Growth.total(30);
        SelfTest.check("4.1.0 life job levels go Lv 1 → 30 (Lv 1→2 takes 14 XP, Lv 29→30 about 1,600, about 20,000 in all ≈ 40 hours of that job) and the values grow evenly to ×1.5 at Lv 30",
                Growth.need(1) == 14 && Growth.need(29) > 1500 && Growth.need(29) < 1700 && Growth.need(30) == 0 && total > 19000 && total < 21000
                        && near(Growth.levelMul(1), 1.0) && near(Growth.levelMul(30), 1.5) && near(Growth.levelMul(15), 1.0 + 0.5 * 14 / 29),
                "need(1)=" + Growth.need(1) + " need(29)=" + Growth.need(29) + " total=" + total);
        Map<String, SkillTrees.Tree> all = SkillTrees.all();
        boolean shape = all.size() == 9;
        StringBuilder bad = new StringBuilder();
        for (SkillTrees.Tree t : all.values()) {
            boolean ok = t.nodes().size() == 16 && SkillTrees.fullCost(t) == 32 && t.colors().length == 3;
            for (SkillTrees.Node n : t.nodes()) {
                ok &= !n.effects().isEmpty();
                if (t.life()) ok &= n.level() == (n.capstone() ? 25 : new int[]{1, 5, 10, 15, 20}[n.tier()]);
                else ok &= n.level() == 1;
            }
            ok &= t.life() == Growth.lifeJob(t.job());
            if (!ok) bad.append(t.job()).append(' ');
            shape &= ok;
        }
        SkillTrees.Tree sw = SkillTrees.of("swordsman"), fa = SkillTrees.of("farmer");
        double crit = 0, star = 0;
        for (SkillTrees.Node n : sw.nodes()) crit += n.effects().getOrDefault("critDamage", 0.0);
        for (SkillTrees.Node n : fa.nodes()) star += n.effects().getOrDefault("starUp", 0.0);
        SelfTest.check("4.1.0 nine skill trees (five combat · four life), each 3 branches × 5 + a capstone = 32 points; life nodes open at Lv 1 · 5 · 10 · 15 · 20, capstone Lv 25; "
                        + "strength 「보통」: swordsman crit damage +10% → +53%, farmer star chance +35% → about +77% with Lv 30",
                shape && near(crit, 0.43) && near(0.35 * 1.5 + star, 0.775) && SkillTrees.of("forger") == null,
                "bad=" + bad + " crit+" + crit + " star+" + star);
    }

    // ------------------------------------------------------------------ 경험치 · 레벨

    private static void levels(MinecraftServer server, ServerLevel level) {
        FakePlayer p = player(server, level, "t410_farmer", "", "farmer");
        GrowthData.Entry g = GrowthData.get(server).of(p.getUUID());
        int up = Growth.gain(p, "farmer", 14);
        boolean first = up == 1 && g.level("farmer") == 2 && g.xp("farmer") == 0 && g.points == 1;
        boolean other = Growth.gain(p, "fisher", 50) == -1 && g.level("fisher") == 1;
        Growth.gain(p, "farmer", 0.5);
        Growth.gain(p, "farmer", 0.5);
        boolean fraction = g.xp("farmer") == 1;
        Growth.fakeForTest = false;
        boolean machine = Growth.gain(p, "farmer", 100) == -1;
        Growth.fakeForTest = true;
        int many = Growth.addXp(p, "farmer", Growth.total(30), false);
        boolean top = g.level("farmer") == 30 && g.xp("farmer") == 0 && many == 28 && g.points == 29 && Growth.gain(p, "farmer", 500) == 0;
        SelfTest.check("4.1.0 job XP goes only to the current life job (not to machines/fake players), fractions carry over, every level up gives 1 skill point, Lv 30 is the top",
                first && other && fraction && machine && top,
                "first=" + first + " other=" + other + " fraction=" + fraction + " machine=" + machine + " top=" + top + " many=" + many + " pts=" + g.points);
        // 레벨 배율: 생활 직업의 좋은 수치만 (전투 직업 · 나쁜 수치 · 그대로의 수치는 그대로)
        double starLv1, starLv30, harvest30;
        Growth.setLevel(p, "farmer", 1);
        starLv1 = Jobs.stat(p, "starUp");
        Growth.setLevel(p, "farmer", 30);
        starLv30 = Jobs.stat(p, "starUp");
        harvest30 = Jobs.stat(p, "extraHarvest");
        FakePlayer f = player(server, level, "t410_forger", "swordsman", "forger");
        Growth.setLevel(f, "forger", 30);
        Growth.setLevel(f, "swordsman", 30);
        boolean forger = near(Jobs.stat(f, "forgeSkill"), 0.15 * 1.5) && near(Jobs.stat(f, "forgeDaily"), 3) && near(Jobs.stat(f, "critDamage"), 0.10);
        SelfTest.check("4.1.0 a farmer at Lv 30 has star chance +52.5% and extra harvest +30% (×1.5); the forger's skill ×1.5 but still 3 a day; combat jobs have no level bonus",
                near(starLv1, 0.35) && near(starLv30, 0.525) && near(harvest30, 0.30) && forger,
                starLv1 + " → " + starLv30 + " / " + harvest30 + " forger=" + forger);
    }

    // ------------------------------------------------------------------ 찍기 규칙

    private static void rules(MinecraftServer server, ServerLevel level) {
        FakePlayer p = player(server, level, "t410_rules", "warrior", "farmer");
        GrowthData.Entry g = GrowthData.get(server).of(p.getUUID());
        points(server, p, 0);
        int noPoints = Growth.take(p, "farmer", "a1").code();
        points(server, p, 40);
        int skip = Growth.take(p, "farmer", "a2").code();
        boolean a1 = Growth.take(p, "farmer", "a1").ok() && g.points == 39;
        int again = Growth.take(p, "farmer", "a1").code();
        int lv = Growth.take(p, "farmer", "a2").code();
        Growth.setLevel(p, "farmer", 5);
        boolean a2 = Growth.take(p, "farmer", "a2").ok() && g.points == 38;
        int notJob = Growth.take(p, "swordsman", "a1").code();
        int noTree = Growth.take(p, "forger", "a1").code();
        int unknown = Growth.take(p, "farmer", "z9").code();
        int capEarly = Growth.take(p, "farmer", "cap").code();
        SelfTest.check("4.1.0 learning: points needed, bottom node first, life nodes need the job level (2nd = Lv 5), only the current jobs' trees, no double learning, the capstone after all three branches",
                noPoints == Growth.NO_POINTS && skip == Growth.NEED_PREV && a1 && again == Growth.ALREADY && lv == Growth.NEED_LEVEL && a2
                        && notJob == Growth.NOT_JOB && noTree == Growth.NO_TREE && unknown == Growth.UNKNOWN && capEarly == Growth.NEED_BRANCHES,
                noPoints + " " + skip + " " + a1 + " " + again + " " + lv + " " + a2 + " " + notJob + " " + noTree + " " + unknown + " " + capEarly);
        // 끝 칸: 세 갈래를 다 찍고 Lv 25
        Growth.setLevel(p, "farmer", 24);
        points(server, p, 100);
        boolean all = true;
        for (SkillTrees.Node n : SkillTrees.of("farmer").nodes()) {
            if (n.capstone() || g.has("farmer", n.id())) continue;
            if (n.level() > 24) Growth.setLevel(p, "farmer", 30);
            all &= Growth.take(p, "farmer", n.id()).ok();
        }
        Growth.setLevel(p, "farmer", 24);
        int capLv = Growth.take(p, "farmer", "cap").code();
        Growth.setLevel(p, "farmer", 25);
        boolean cap = Growth.take(p, "farmer", "cap").ok();
        int spent = 100 - g.points + 2;   // a1 · a2 는 앞에서 (1 + 1)
        // 전투 직업은 레벨 문이 없다
        points(server, p, 32);
        boolean combat = true;
        for (SkillTrees.Node n : SkillTrees.of("warrior").nodes()) {
            if (!n.capstone()) combat &= Growth.take(p, "warrior", n.id()).ok();
        }
        combat &= Growth.take(p, "warrior", "cap").ok() && g.points == 0 && g.taken("warrior").size() == 16;
        SelfTest.check("4.1.0 a whole life tree costs 32 points and its capstone needs Lv 25; a combat tree has no level gate",
                all && capLv == Growth.NEED_LEVEL && cap && spent == 32 && combat, "all=" + all + " capLv=" + capLv + " cap=" + cap + " spent=" + spent + " combat=" + combat);
    }

    // ------------------------------------------------------------------ 효과

    private static void effects(MinecraftServer server, ServerLevel level) {
        FakePlayer s = player(server, level, "t410_sword", "swordsman", "");
        s.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        points(server, s, 32);
        double speed0 = s.getAttributeValue(Attributes.ATTACK_SPEED);
        boolean took = Growth.take(s, "swordsman", "a1").ok() && Growth.take(s, "swordsman", "b1").ok();
        double crit = Jobs.stat(s, "critDamage");
        double speed1 = s.getAttributeValue(Attributes.ATTACK_SPEED);
        JobConfig.JobDef eff = Growth.effective(s, JobConfig.get().job("swordsman"));
        String desc = String.join("|", JobConfig.get().describe(eff, 0.1));
        SelfTest.check("4.1.0 learned nodes add to the job values at once: swordsman Edge 1 → sword crit damage +14%, Flow 1 → attack speed +3% (attribute), and the job tag in the bag shows the new values",
                took && near(crit, 0.14) && near(speed1, speed0 * 1.03) && desc.contains("검 치명타 피해 +14%") && desc.contains("공격 속도 +3%"),
                "crit=" + crit + " speed " + speed0 + " → " + speed1 + " desc=" + desc);
        FakePlayer t = player(server, level, "t410_tank", "tank", "");
        points(server, t, 32);
        double hp0 = t.getMaxHealth();
        boolean roots = true;
        for (int i = 1; i <= 5; i++) roots &= Growth.take(t, "tank", "c" + i).ok();
        double armor = t.getAttributeValue(Attributes.ARMOR), hp1 = t.getMaxHealth();
        double kb = Jobs.stat(t, "knockbackResist");
        SelfTest.check("4.1.0 tank Roots 1 ~ 5: max health +2 (one heart), knockback resistance +15%, armor +2",
                roots && near(armor, 2) && near(hp1 - hp0, 2) && near(kb, 0.35), "armor=" + armor + " hp " + hp0 + " → " + hp1 + " kb=" + kb);
        FakePlayer w = player(server, level, "t410_warrior", "warrior", "");
        points(server, w, 32);
        double axe0 = Jobs.weapon(w, "axe")[0], dagger0 = Jobs.weapon(w, "dagger")[0];
        boolean might = Growth.take(w, "warrior", "a1").ok() && Growth.take(w, "warrior", "a2").ok();
        double axe1 = Jobs.weapon(w, "axe")[0], dagger1 = Jobs.weapon(w, "dagger")[0];
        SelfTest.check("4.1.0 warrior Might adds to the weapons that suit the job only (axe +10% → +14%), not to the weak ones (dagger stays -10%)",
                might && near(axe0, 0.10) && near(axe1, 0.14) && near(dagger0, -0.10) && near(dagger1, -0.10), axe0 + " → " + axe1 + " / " + dagger0 + " → " + dagger1);
        // 다른 직업으로 바꾸면 그 나무는 듣지 않는다 (남아 있다)
        JobData.get(server).of(s.getUUID()).set(JobConfig.COMBAT, "archer", 0);
        Jobs.applyAttributes(s);
        double critOff = Jobs.stat(s, "critDamage"), speedOff = s.getAttributeValue(Attributes.ATTACK_SPEED);
        boolean kept = GrowthData.get(server).of(s.getUUID()).has("swordsman", "a1");
        JobData.get(server).of(s.getUUID()).set(JobConfig.COMBAT, "swordsman", 0);
        Jobs.applyAttributes(s);
        boolean back = near(Jobs.stat(s, "critDamage"), 0.14);
        SelfTest.check("4.1.0 a tree only works while you have that job: change to archer and the swordsman nodes stop (but stay learned), come back and they work again",
                near(critOff, 0) && near(speedOff, speed0) && kept && back, "critOff=" + critOff + " speedOff=" + speedOff + " kept=" + kept + " back=" + back);
    }

    // ------------------------------------------------------------------ 사기

    private static void buying(MinecraftServer server, ServerLevel level) {
        FakePlayer p = player(server, level, "t410_buyer", "swordsman", "farmer");
        GrowthData.Entry g = GrowthData.get(server).of(p.getUUID());
        Growth.setXpPoints(p, 1395);
        boolean lv30 = p.experienceLevel == 30 && Growth.xpPoints(p) == 1395;
        Growth.Result r1 = Growth.buy(p, 1);
        boolean one = r1.ok() && g.points == 1 && g.bought == 1 && Growth.xpPoints(p) == 1095 && Growth.pointCost(g.bought) == 330;
        Growth.Result r5 = Growth.buy(p, 5);
        boolean three = r5.ok() && g.points == 4 && g.bought == 4 && Growth.xpPoints(p) == 15;
        Growth.Result r0 = Growth.buy(p, 1);
        boolean none = !r0.ok() && g.points == 4 && Growth.xpPoints(p) == 15;
        SelfTest.check("4.1.0 skill points bought with experience: 300, then +30 each (330 · 360 · 390 …); asking for 5 with 1,095 buys the 3 that fit, then it refuses",
                lv30 && one && three && none, "lv30=" + lv30 + " one=" + one + " three=" + three + " none=" + none + " xp=" + Growth.xpPoints(p) + " lv=" + p.experienceLevel);
        boolean math = true;
        for (int pts : new int[]{0, 7, 352, 353, 1507, 1508, 9999}) {
            Growth.setXpPoints(p, pts);
            math &= Growth.xpPoints(p) == pts;
        }
        SelfTest.check("4.1.0 experience points are counted from the level and bar (not totalExperience, which enchanting does not lower) and set back exactly", math);
    }

    // ------------------------------------------------------------------ 되돌리기

    private static void reset(MinecraftServer server, ServerLevel level) {
        FakePlayer p = player(server, level, "t410_reset", "swordsman", "farmer");
        GrowthData.Entry g = GrowthData.get(server).of(p.getUUID());
        points(server, p, 10);
        Growth.take(p, "swordsman", "a1");
        Growth.take(p, "swordsman", "a2");
        Growth.take(p, "swordsman", "a3");
        Economy.setWallet(p, 25_000);
        Jobs.open(p, -1);
        int away = Growth.reset(p, "swordsman").code();
        BlockPos sp = level.getSharedSpawnPos();
        p.moveTo(sp.getX() + 0.5, sp.getY() + 1, sp.getZ() + 0.5);
        Villager npc = Jobs.spawnNpc(level, new Vec3(sp.getX() + 1.5, sp.getY() + 1, sp.getZ() + 0.5), 0);
        try {
            Jobs.open(p, npc == null ? -1 : npc.getId());
            boolean atNpc = Jobs.nearNpc(p);
            Economy.setWallet(p, 5_000);
            int poor = Growth.reset(p, "swordsman").code();
            Economy.setWallet(p, 25_000);
            Growth.Result r = Growth.reset(p, "swordsman");
            boolean done = r.ok() && g.taken("swordsman").isEmpty() && g.points == 10 && Economy.wallet(p) == 15_000 && near(Jobs.stat(p, "critDamage"), 0.10);
            int empty = Growth.reset(p, "swordsman").code();
            SelfTest.check("4.1.0 a tree is reset only at the job guide for 10,000 G: every point comes back and the effects end",
                    away == Growth.NOT_JOB && atNpc && poor == Growth.NO_POINTS && done && empty == Growth.UNKNOWN,
                    "away=" + away + " atNpc=" + atNpc + " poor=" + poor + " done=" + done + " pts=" + g.points + " wallet=" + Economy.wallet(p) + " empty=" + empty);
        } finally {
            if (npc != null) npc.discard();
            Jobs.open(p, -1);
        }
        // 저장
        Growth.setLevel(p, "fisher", 7);
        g.taken("farmer").add("a1");
        GrowthData.get(server).markPlaced("t410|1|2|3");
        GrowthData copy = GrowthData.get(server).roundTripForTest();
        GrowthData.Entry c = copy.of(p.getUUID());
        boolean saved = c.level("fisher") == 7 && c.points == g.points && c.has("farmer", "a1") && copy.takePlaced("t410|1|2|3") && !copy.takePlaced("t410|1|2|3");
        GrowthData.get(server).takePlaced("t410|1|2|3");
        g.taken("farmer").remove("a1");
        SelfTest.check("4.1.0 levels, points, learned nodes and placed-ore marks survive a save (world/data/rtshop_growth.dat), and the player wipe moves that file too",
                saved && com.rtshop.rules.PlayerWipe.RT_FILES.contains("rtshop_growth"), "saved=" + saved);
    }

    // ------------------------------------------------------------------ 일마다의 경험치

    private static void work(MinecraftServer server, ServerLevel level) {
        boolean ores = Growth.oreXp(Blocks.COAL_ORE.defaultBlockState()) == 1 && Growth.oreXp(Blocks.IRON_ORE.defaultBlockState()) == 2
                && Growth.oreXp(Blocks.DEEPSLATE_DIAMOND_ORE.defaultBlockState()) == 6 && Growth.oreXp(Blocks.ANCIENT_DEBRIS.defaultBlockState()) == 10
                && Growth.oreXp(Blocks.STONE.defaultBlockState()) == 0;
        FakePlayer m = player(server, level, "t410_miner", "", "miner");
        GrowthData.Entry g = GrowthData.get(server).of(m.getUUID());
        m.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND_PICKAXE));
        int dia = Growth.mined(m, Blocks.DIAMOND_ORE.defaultBlockState(), false, null, null);
        int placed = Growth.mined(m, Blocks.DIAMOND_ORE.defaultBlockState(), true, null, null);
        ItemStack silk = new ItemStack(Items.DIAMOND_PICKAXE);
        silk.enchant(Enchantments.SILK_TOUCH, 1);
        m.setItemInHand(InteractionHand.MAIN_HAND, silk);
        int silky = Growth.mined(m, Blocks.DIAMOND_ORE.defaultBlockState(), false, null, null);
        boolean mineXp = dia == 6 && placed == 0 && silky == 0 && g.xp("miner") == 6;
        GrowthData.get(server).markPlaced("t410|9|9|9");
        boolean track = GrowthData.get(server).takePlaced("t410|9|9|9") && !GrowthData.get(server).takePlaced("t410|9|9|9");
        SelfTest.check("4.1.0 miner XP by ore (coal 1 · iron 2 · diamond 6 · ancient debris 10), none with Silk Touch or for ore a player placed (so placing and mining debris again gives nothing)",
                ores && mineXp && track, "ores=" + ores + " dia=" + dia + " placed=" + placed + " silk=" + silky + " xp=" + g.xp("miner") + " track=" + track);
        // 어부
        ItemStack golden = new ItemStack(Items.COD);
        CompoundTag info = new CompoundTag();
        info.putString("rarity", "golden");
        golden.getOrCreateTag().put(com.rtshop.shop.ShopData.FISH_INFO_TAG, info);
        ItemStack heavy = new ItemStack(Items.SALMON);
        CompoundTag hi = new CompoundTag();
        hi.putFloat("percentile", 0);
        heavy.getOrCreateTag().put(com.rtshop.shop.ShopData.FISH_INFO_TAG, hi);
        boolean fish = near(Growth.fishXp(new ItemStack(Items.COD)), 3) && near(Growth.fishXp(golden), 20) && near(Growth.fishXp(heavy), 8)
                && near(Growth.fishXp(new ItemStack(Items.STICK)), 1);
        FakePlayer f = player(server, level, "t410_fisher", "", "fisher");
        Growth.fished(f, List.of(new ItemStack(Items.COD), golden));
        boolean fished = GrowthData.get(server).of(f.getUUID()).xp("fisher") == 9 && GrowthData.get(server).of(f.getUUID()).level("fisher") == 2;
        SelfTest.check("4.1.0 fisher XP per catch: fish 3 (heavier up to 8), golden fish 20, anything else 1",
                fish && fished, "fish=" + fish + " fished=" + fished + " xp=" + GrowthData.get(server).of(f.getUUID()).xp("fisher"));
        // 요리사: 손으로 만든 요리만 (조합대로 바로 만드는 음식 · 상점 물건으로 화로가 만드는 음식은 0 — 요리사 판매 보너스와 같은 기준)
        ShopLoader.Loaded l = ShopServer.loaded();
        boolean consistent = true;
        ItemStack dish = null, table = null;
        StringBuilder seen = new StringBuilder();
        for (ShopLoader.Price pr : l.prices.values()) {
            if (pr.stack == null || pr.stack.isEmpty() || !pr.stack.isEdible()) continue;
            int x = Growth.cookXp(pr.stack);
            boolean hand = ShopLoader.handCooked(l, pr.stack);
            consistent &= (x > 0) == hand && x <= 15;
            if (hand && dish == null) dish = pr.stack.copyWithCount(1);
            if (pr.instant && table == null) table = pr.stack.copyWithCount(1);
        }
        seen.append("dish=").append(dish == null ? "-" : dish.getItem() + "×" + Growth.cookXp(dish)).append(" table=").append(table == null ? "-" : table.getItem() + "×" + Growth.cookXp(table));
        FakePlayer c = player(server, level, "t410_cook", "", "cook");
        int each = dish == null ? 0 : Growth.cookXp(dish);
        if (dish != null) Growth.made(c, dish, 3);
        GrowthData.Entry cg = GrowthData.get(server).of(c.getUUID());
        int cookGot = Growth.total(cg.level("cook")) + cg.xp("cook");
        FakePlayer notCook = player(server, level, "t410_notcook", "", "farmer");
        if (dish != null) Growth.made(notCook, dish, 3);
        boolean others = GrowthData.get(server).of(notCook.getUUID()).xp("cook") == 0 && Growth.cookXp(new ItemStack(Items.STICK)) == 0
                && (table == null || Growth.cookXp(table) == 0);
        SelfTest.check("4.1.0 cook XP only for hand-cooked dishes (pricier = more, 1 ~ 15 each; crafting-table food and furnace food from shop goods give none — same rule as the cook's sale bonus), only while a cook",
                consistent && (dish == null || each >= 1) && cookGot == each * 3 && others, seen + " got=" + cookGot + " each=" + each + " others=" + others);
        // 농부
        FakePlayer fa = player(server, level, "t410_farm2", "", "farmer");
        Growth.farmed(fa, 2);
        Growth.farmed(fa, 0);
        SelfTest.check("4.1.0 farmer XP: 1 + the best star for each grown crop", GrowthData.get(server).of(fa.getUUID()).xp("farmer") == 4,
                "xp=" + GrowthData.get(server).of(fa.getUUID()).xp("farmer"));
    }

    // ------------------------------------------------------------------ 화면 · 명령 · 글

    private static void screen(MinecraftServer server, ServerLevel level) {
        FakePlayer p = player(server, level, "t410_view", "archer", "miner");
        points(server, p, 3);
        Growth.take(p, "archer", "b1");
        JsonObject v = Growth.view(p, "", false);
        JsonArray trees = v.getAsJsonArray("trees");
        boolean shape = trees.size() == 9 && v.get("points").getAsInt() == 2 && v.get("focus").getAsString().equals("archer") && v.get("cost").getAsInt() == 300
                && v.getAsJsonObject("levels").has("miner") && v.getAsJsonObject("levels").has("investigator") && !v.getAsJsonObject("levels").has("archer");
        boolean marked = false;
        for (JsonElement e : trees) {
            JsonObject t = e.getAsJsonObject();
            if (!t.get("job").getAsString().equals("archer")) continue;
            for (JsonElement n : t.getAsJsonArray("nodes")) {
                JsonObject o = n.getAsJsonObject();
                if (o.get("id").getAsString().equals("b1")) marked = o.get("taken").getAsBoolean() && o.getAsJsonObject("fx").has("arrowSave");
            }
        }
        var root = server.getCommands().getDispatcher().getRoot().getChild("rtshop");
        boolean cmds = root != null && root.getChild("skills") != null && root.getChild("skills").getChild("take") != null && root.getChild("skills").getChild("buy") != null
                && root.getChild("skills").getChild("reset") != null && root.getChild("growth") != null;
        boolean ui = com.rtshop.net.UiCommandPacket.allowed("rtshop skills take archer b2");
        SelfTest.check("4.1.0 the skill tree screen gets all nine trees, points, the next point's price, life job levels and learned nodes; /rtshop skills (take · buy · reset) and the OP /rtshop growth exist",
                shape && marked && cmds && ui, "shape=" + shape + " marked=" + marked + " cmds=" + cmds + " ui=" + ui);
        // 글: 갈래 · 끝 칸 이름과 효과 글 (한국어 · 영어)
        List<String> missing = new ArrayList<>();
        JsonObject ko = lang("ko_kr"), en = lang("en_us");
        Set<String> keys = new java.util.TreeSet<>();
        for (SkillTrees.Tree t : SkillTrees.all().values()) {
            for (int b = 0; b < 3; b++) keys.add("rtshop.growth." + t.job() + ".b" + b);
            keys.add("rtshop.growth." + t.job() + ".cap");
            for (SkillTrees.Node n : t.nodes()) {
                for (String k : n.effects().keySet()) {
                    keys.add("rtshop.growth.fx." + k);
                    keys.add("rtshop.growth.fxl." + k);
                }
            }
        }
        keys.add("key.rtshop.skills");
        keys.add("rtshop.job.btn_skills");
        for (String k : keys) {
            if (ko == null || !ko.has(k)) missing.add("ko:" + k);
            if (en == null || !en.has(k)) missing.add("en:" + k);
        }
        boolean desc = true;
        for (String k : new String[]{"attackSpeed", "armor", "jobWeaponDamage", "jobXp"}) {
            desc &= !JobConfig.paramLine(k, 0.05, 0.1, null)[1].startsWith(k) && !JobConfig.paramLine(k, 0.05, 0.1, null, true)[1].startsWith(k);
        }
        JobConfig cfg = JobConfig.fromJson(JobConfig.get().toJson());
        boolean config = cfg.growthPointBase == 300 && cfg.growthPointStep == 30 && cfg.growthResetCost == 10000 && near(cfg.growthXpRate, 1.0);
        SelfTest.check("4.1.0 every branch, capstone and effect has Korean and English text; the new values (attack speed · armor · job weapon damage · job XP) have job-tag lines; "
                        + "jobs.json keeps growthPointBase 300 · growthPointStep 30 · growthResetCost 10,000 · growthXpRate 1",
                missing.isEmpty() && desc && config, "missing=" + missing + " desc=" + desc + " config=" + config);
    }

    private static JsonObject lang(String name) {
        try (var in = Test410.class.getResourceAsStream("/assets/rtshop/lang/" + name + ".json")) {
            return in == null ? null : JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
        } catch (Exception e) {
            return null;
        }
    }
}
