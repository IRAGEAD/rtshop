package com.rtshop.test;

import com.rtshop.arrow.ArrowClouds;
import com.rtshop.arrow.ArrowKind;
import com.rtshop.arrow.EffectArrow;
import com.rtshop.arrow.EffectArrows;
import com.rtshop.shop.ShopLoader;
import com.rtshop.shop.ShopServer;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.util.FakePlayer;

import java.util.ArrayList;
import java.util.List;

/**
 * 4.1.2 자체 점검 — 분열 화살 조준 자동 (사용자 12-09 「조준한 곳에 맞춰 자동」 · 「폭 ±1.5칸 · 곁 35% · 35 G」) ·
 * 분열 곁 화살 · 화살비 여섯 발은 몹이 맞은 뒤의 무적을 무시 (「몇몇 공격만 무시」 → 「분열 곁 화살 + 화살비 여섯 발」 · 「보스는 무시하되 피해 절반」,
 * 화살비 한 발 40% · 60 G — 「화살비 한 발의 피해가 너무 약해지지 않도록」).
 */
final class Test412 {
    private Test412() {
    }

    private static final int X = 3400, Y = 250, Z = 3490;

    static void run(MinecraftServer server, ServerLevel level, FakePlayer a) {
        SelfTest.section("4.1.2 (12-09: split arrow aims itself · side arrows and volley ignore a mob's hit cooldown, half on bosses)");
        for (int dx = 0; dx <= 48; dx += 16) level.getChunkAt(new BlockPos(X + dx, Y, Z));   // 화살이 날아가는 길의 청크 모두 (첫 판은 X + 16 이 없어 곁 화살이 안 보였다)
        FakePlayer p = Test398.fresh(level, "t412_archer");
        List<Entity> spawned = new ArrayList<>();
        try {
            Test389.step("4.1.2 split aim", () -> aim(level, p));
            Test389.step("4.1.2 hit cooldown", () -> cooldown(level, p, spawned));
            Test389.step("4.1.2 prices", Test412::prices);
            Test389.step("4.1.2 later bosses", Test412::bosses);
        } finally {
            for (Entity e : spawned) if (e.isAlive()) e.discard();
            ArrowClouds.clearForTest();
            for (Entity e : level.getEntitiesOfClass(Entity.class, new AABB(X - 10, Y - 10, Z - 10, X + 50, Y + 20, Z + 20), e -> e instanceof AbstractArrow)) e.discard();
        }
    }

    private static List<AbstractArrow> kids(ServerLevel level) {   // 4.4.0: 곁 화살은 분열 화살 그림의 EffectArrow
        return level.getEntitiesOfClass(AbstractArrow.class, new AABB(X - 2, Y - 2, Z - 8, X + 45, Y + 8, Z + 8), ar -> ar.getPersistentData().getBoolean(EffectArrows.SPLIT_CHILD));
    }

    private static void aim(ServerLevel level, FakePlayer p) {
        double w = ArrowKind.SPLIT_WIDTH / Math.tan(Math.toRadians(ArrowKind.SPLIT_ANGLE));   // 약 10.67칸
        EffectArrow t = new EffectArrow(level, p, ArrowKind.SPLIT);
        t.aimAt(20);
        double far = t.splitAtForTest();
        t.aimAt(8);
        double near = t.splitAtForTest();
        t.aimAt(-1);
        double none = t.splitAtForTest();
        boolean dist = Math.abs(far - (20 - w)) < 1e-6 && near == ArrowKind.SPLIT_MIN && none < 0;
        boolean ang = Math.abs(EffectArrow.splitAngle(w) - ArrowKind.SPLIT_ANGLE) < 1e-3 && Math.abs(EffectArrow.splitAngle(5) - Math.toDegrees(Math.atan(0.3))) < 1e-3
                && EffectArrow.splitAngle(1) == ArrowKind.SPLIT_MAX_ANGLE && EffectArrow.splitAngle(-1) == ArrowKind.SPLIT_ANGLE;
        // 날려 보기: 25칸 앞을 겨눈 화살 (중력 없이 +X) — 약 14.3칸 날아간 뒤 갈라지고, 곁 두 발은 조준점에서 1.5칸 벌어지는 각도
        Vec3 start = new Vec3(X, Y + 3, Z);
        EffectArrow sa = new EffectArrow(level, p, ArrowKind.SPLIT);
        sa.setPos(start.x, start.y, start.z);
        sa.setNoGravity(true);
        sa.setDeltaMovement(new Vec3(1.0, 0, 0));
        level.addFreshEntity(sa);
        sa.aimAt(25);
        int splitTick = -1;
        double at = -1;
        for (int i = 0; i < 40 && sa.isAlive(); i++) {
            sa.tick();
            List<AbstractArrow> k = kids(level);
            if (!k.isEmpty()) {
                splitTick = i;
                at = k.get(0).position().distanceTo(start);
                break;
            }
        }
        List<AbstractArrow> k = kids(level);
        double spread = -1;
        boolean sides = k.size() == 2;
        for (AbstractArrow ar : k) {
            Vec3 v = ar.getDeltaMovement();
            double s = (25 - at) * Math.abs(v.z) / Math.max(1e-6, Math.abs(v.x));
            spread = spread < 0 ? s : Math.min(spread, s);
            sides &= Math.abs(ar.getBaseDamage() - sa.getBaseDamage() * ArrowKind.SPLIT_SIDE_DAMAGE) < 1e-6;
        }
        SelfTest.check("4.1.2 a split arrow measures how far the spot it was aimed at is and splits about 10.7 blocks short of it, so its two side arrows (35% damage) "
                        + "are 1.5 blocks out there (at least 3 blocks after the bow, wider when the spot is close; with nothing aimed at it splits right away as before)",
                dist && ang && sides && at > 25 - w - 1.5 && at < 25 - w + 1.5 && Math.abs(spread - ArrowKind.SPLIT_WIDTH) < 0.15,
                "far " + far + " near " + near + " none " + none + " angles " + ang + " · split after " + at + " (tick " + splitTick + ") sides " + k.size() + " " + sides
                        + " · out at the aim " + spread);
        for (AbstractArrow ar : k) ar.discard();
        sa.discard();
    }

    private static <T extends Mob> T target(ServerLevel level, EntityType<T> type, double x, double y, double z, List<Entity> spawned) {
        T m = type.create(level);
        m.moveTo(x, y, z, 0, 0);
        m.setNoAi(true);
        m.setNoGravity(true);
        m.setSilent(true);
        m.getAttribute(Attributes.MAX_HEALTH).setBaseValue(500);
        m.setHealth(500);
        level.addFreshEntity(m);
        spawned.add(m);
        return m;
    }

    private static Arrow arrow(ServerLevel level, FakePlayer p, String tag, List<Entity> spawned) {
        Arrow a = new Arrow(level, p);
        if (tag != null) a.getPersistentData().putBoolean(tag, true);
        spawned.add(a);
        return a;
    }

    /** 맞은 뒤 무적(0.5초) 안에: 보통 화살 6 → 곁 화살 2.1 · 화살비 2.4 가 그대로 들어감, 그 뒤 약한 보통 화살은 여전히 막힘. 보스는 곁 화살 · 화살비가 절반. */
    private static void cooldown(ServerLevel level, FakePlayer p, List<Entity> spawned) {
        Mob mob = target(level, EntityType.PIG, X, Y, Z + 8, spawned);
        Arrow main = arrow(level, p, null, spawned), side = arrow(level, p, EffectArrows.SPLIT_CHILD, spawned), rain = arrow(level, p, ArrowClouds.VOLLEY_CHILD, spawned),
                plain = arrow(level, p, null, spawned);
        mob.hurt(level.damageSources().arrow(main, p), 6F);
        float h1 = mob.getHealth();
        boolean sideHit = mob.hurt(level.damageSources().arrow(side, p), 2.1F);
        float h2 = mob.getHealth();
        boolean rainHit = mob.hurt(level.damageSources().arrow(rain, p), 2.4F);
        float h3 = mob.getHealth();
        boolean plainHit = mob.hurt(level.damageSources().arrow(plain, p), 1.0F);
        float h4 = mob.getHealth();
        boolean mobOk = Math.abs(500 - h1 - 6F) < 1e-3 && sideHit && Math.abs(h1 - h2 - 2.1F) < 1e-3 && rainHit && Math.abs(h2 - h3 - 2.4F) < 1e-3 && !plainHit && h4 == h3;
        // 보스: 파티 설정의 보스 목록에 잠깐 넣은 몹 (소)
        String cow = "minecraft:cow";
        boolean added = com.rtshop.party.PartyConfig.get().bosses.add(cow);
        boolean bossOk;
        String bossWhy;
        try {
            Mob boss = target(level, EntityType.COW, X + 3, Y, Z + 8, spawned);
            boss.hurt(level.damageSources().arrow(main, p), 6F);
            float b1 = boss.getHealth();
            boss.hurt(level.damageSources().arrow(side, p), 2.1F);
            float b2 = boss.getHealth();
            boss.hurt(level.damageSources().arrow(rain, p), 2.4F);
            float b3 = boss.getHealth();
            bossOk = com.rtshop.arrow.ArrowEvents.boss(boss) && !com.rtshop.arrow.ArrowEvents.boss(mob) && Math.abs(b1 - b2 - 2.1F * 0.5F) < 1e-3 && Math.abs(b2 - b3 - 2.4F * 0.5F) < 1e-3;
            bossWhy = "boss −" + (500 - b1) + " −" + (b1 - b2) + " −" + (b2 - b3);
        } finally {
            if (added) com.rtshop.party.PartyConfig.get().bosses.remove(cow);
        }
        SelfTest.check("4.1.2 split side arrows and volley arrows ignore a mob's short invulnerability after a hit (both land right after a normal arrow, a weak normal arrow is still "
                        + "blocked), and on bosses they deal half",
                mobOk && bossOk && ArrowKind.VOLLEY_DAMAGE == 0.55 && ArrowKind.MULTI_BOSS_MUL == 0.5,
                "mob −" + (500 - h1) + " −" + (h1 - h2) + " (" + sideHit + ") −" + (h2 - h3) + " (" + rainHit + ") plain " + plainHit + " · " + bossWhy);
    }

    private static void prices() {
        ShopLoader.Price split = ShopServer.loaded().prices.get("rtshop:split_arrow"), volley = ShopServer.loaded().prices.get("rtshop:volley_arrow");
        boolean marks = java.util.Arrays.asList(ShopLoader.REPRICED).contains("blacksmith:rtshop:split_arrow=30>35@1")
                && java.util.Arrays.asList(ShopLoader.REPRICED).contains("blacksmith:rtshop:volley_arrow=50>60@1");
        // 4.4.0: 화살비는 24발 · 반경 4.5 로 커지며 85 G (60 → 85, 사용자 12-09 17:36) — 4.1.2 의 값 고침 표식(50>60)은 그대로 남는다
        SelfTest.check("4.1.2 the split arrow costs 35 G (30 before) and the volley arrow 60 G (50 before, 85 G from 4.4.0); shops still at the old default are repriced once",
                split != null && split.price == 35 && volley != null && volley.price == 85 && marks,
                "split " + (split == null ? "?" : split.price) + " · volley " + (volley == null ? "?" : volley.price) + " · marks " + marks);
    }

    /** 견주기 안 「가」 (사용자 12-09): 4장 ×1.5 · 이그니스 ×1.9 · 월드 보스 ×1.2 — 옛 기본값 그대로인 파일만 옮기고, 운영자가 적은 값은 그대로. */
    private static void bosses() {
        com.rtshop.party.PartyConfig fresh = com.rtshop.party.PartyConfig.fresh();
        boolean defaults = Double.valueOf(1.9).equals(fresh.bossHealthMul.get(com.rtshop.party.PartyConfig.IGNIS));
        for (String id : com.rtshop.party.PartyConfig.CHAPTER4_BOSSES) defaults &= Double.valueOf(1.5).equals(fresh.bossHealthMul.get(id));
        for (String id : com.rtshop.party.PartyConfig.WORLD_BOSSES) defaults &= Double.valueOf(1.2).equals(fresh.bossHealthMul.get(id));
        java.util.Map<String, Double> old = new java.util.LinkedHashMap<>(), op = new java.util.LinkedHashMap<>();
        for (String id : com.rtshop.party.PartyConfig.CHAPTER4_BOSSES) old.put(id, 1.3);
        old.put(com.rtshop.party.PartyConfig.IGNIS, 1.6);
        old.put(com.rtshop.party.PartyConfig.WORLD_BOSSES.get(0), 2.0);   // 운영자가 적어 둔 값
        String first4 = com.rtshop.party.PartyConfig.CHAPTER4_BOSSES.get(0);
        op.put(first4, 1.0);
        op.put(com.rtshop.party.PartyConfig.IGNIS, 2.5);
        com.rtshop.party.PartyConfig.upgradeTune(old, new java.util.LinkedHashMap<>(), 3);
        com.rtshop.party.PartyConfig.upgradeTune(op, new java.util.LinkedHashMap<>(), 3);
        boolean moved = old.get(com.rtshop.party.PartyConfig.IGNIS) == 1.9 && old.get(com.rtshop.party.PartyConfig.WORLD_BOSSES.get(0)) == 2.0
                && old.get(com.rtshop.party.PartyConfig.WORLD_BOSSES.get(1)) == 1.2 && old.get(com.rtshop.party.PartyConfig.WORLD_BOSSES.get(2)) == 1.2;
        for (String id : com.rtshop.party.PartyConfig.CHAPTER4_BOSSES) moved &= old.get(id) == 1.5;
        boolean kept = op.get(first4) == 1.0 && op.get(com.rtshop.party.PartyConfig.IGNIS) == 2.5;
        SelfTest.check("4.1.2 later bosses last a little longer to keep up with skill trees and promotions (user's pick 「가」): chapter 4 ×1.3 → ×1.5, Ignis ×1.6 → ×1.9, "
                        + "the three world bosses ×1.2; an older party.json at the old defaults is moved once, the operator's own values stay",
                defaults && moved && kept && com.rtshop.party.PartyConfig.BOSS_TUNE_VERSION == 4, "defaults " + defaults + " · " + old + " | " + op);
    }
}
