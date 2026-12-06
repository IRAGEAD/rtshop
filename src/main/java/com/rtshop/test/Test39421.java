package com.rtshop.test;

import com.google.gson.JsonObject;
import com.rtshop.party.BossScale;
import com.rtshop.party.PartyConfig;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.projectile.WitherSkull;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.entity.living.LivingHurtEvent;

/**
 * 3.94.21 자체 점검:
 * WN-1 (사용자 12-06 20:16 "1장의 첫 보스인 위더를 너프시켜줘. 지금 너무 강해서 클리어를 한 사람이 아예 없어." → 고른 「나. 보통」):
 * 위더의 체력 배율 0.75 → 0.5 (혼자 300), 위더가 플레이어에게 주는 피해 ×0.65 — 돌진 · 해골 · 해골 폭발 · 레이저 모두 (때린 이가 위더인 피해),
 * 때린 이가 없는 피해(불 · 시듦) · 다른 몹 · 레이드 보스는 그대로. 옛 기본값(0.75) 그대로인 파일만 옮긴다.
 */
final class Test39421 {
    private Test39421() {
    }

    static void run(MinecraftServer server, ServerLevel level, FakePlayer a) {
        PartyConfig fresh = PartyConfig.fresh();
        JsonObject json = fresh.toJson();
        SelfTest.check("3.94.21 WN-1 the Wither's defaults the user chose: health ×0.5 (600 → 300 alone, was ×0.75 = 450) and the damage it deals ×0.65 (−35%); "
                        + "party.json has the new bossDamageMul and bossTuneVersion entries",
                Double.valueOf(0.5).equals(fresh.bossHealthMul.get("minecraft:wither")) && Double.valueOf(0.65).equals(fresh.bossDamageMul.get("minecraft:wither"))
                        && fresh.bossDamageMul.size() == 1 && json.has("bossDamageMul") && json.getAsJsonObject("bossDamageMul").get("minecraft:wither").getAsDouble() == 0.65
                        && json.get("bossTuneVersion").getAsInt() == PartyConfig.BOSS_TUNE_VERSION && PartyConfig.BOSS_TUNE_VERSION == 1,
                fresh.bossHealthMul.get("minecraft:wither") + " " + fresh.bossDamageMul);
        SelfTest.check("3.94.21 WN-1 only a file that still has the old default (0.75) is moved to 0.5 — a value the operator set stays",
                PartyConfig.upgradeWitherHealth(0.75) == 0.5 && PartyConfig.upgradeWitherHealth(0.6) == 0.6 && PartyConfig.upgradeWitherHealth(1.0) == 1.0
                        && PartyConfig.upgradeWitherHealth(0.5) == 0.5);

        PartyConfig c = PartyConfig.get();
        Double beforeDeal = c.bossDamageMul.put("minecraft:wither", 0.65);
        WitherBoss wither = EntityType.WITHER.create(level);
        Zombie zombie = EntityType.ZOMBIE.create(level);
        WitherBoss raid = EntityType.WITHER.create(level);
        if (wither == null || zombie == null || raid == null) {
            SelfTest.check("3.94.21 WN-1 the Wither's hits on a player (test mobs could not be made)", false, "null");
            return;
        }
        try {
            wither.setPos(a.getX(), a.getY() + 6, a.getZ());
            WitherSkull skull = new WitherSkull(level, wither, 0, -1, 0);
            WitherSkull loose = new WitherSkull(EntityType.WITHER_SKULL, level);
            loose.setOwner(wither);
            float charge = hit(a, level.damageSources().mobAttack(wither), 30F);
            float skullHit = hit(a, level.damageSources().witherSkull(skull, wither), 16F);
            float blast = hit(a, level.damageSources().explosion(skull, wither), 18F);
            float laser = hit(a, level.damageSources().indirectMagic(wither, wither), 3F);
            float ownerOnly = hit(a, level.damageSources().witherSkull(loose, null), 16F);
            SelfTest.check("3.94.21 WN-1 what the Wither deals to a player lands at 65%: charge 30 → 19.5, skull 16 → 10.4, skull blast 18 → 11.7, laser 3 → 1.95 "
                            + "(also when only the skull's owner is known)",
                    near(charge, 19.5F) && near(skullHit, 10.4F) && near(blast, 11.7F) && near(laser, 1.95F) && near(ownerOnly, 10.4F),
                    charge + " " + skullHit + " " + blast + " " + laser + " " + ownerOnly);
            float fire = hit(a, level.damageSources().onFire(), 4F);
            float withering = hit(a, level.damageSources().wither(), 2F);
            float byZombie = hit(a, level.damageSources().mobAttack(zombie), 10F);
            raid.addTag(com.rtshop.raid.Raid.BOSS_TAG);
            float byRaid = hit(a, level.damageSources().mobAttack(raid), 10F);
            SelfTest.check("3.94.21 WN-1 damage with no attacker (fire, the wither effect), other mobs and raid bosses are untouched",
                    fire == 4F && withering == 2F && byZombie == 10F && byRaid == 10F && BossScale.dealtMul(zombie) == 1.0 && BossScale.dealtMul(raid) == 1.0
                            && BossScale.dealtMul(wither) == 0.65, fire + " " + withering + " " + byZombie + " " + byRaid);
            // 인원 보정의 공격력(기본 0)과 곱해진다
            double keep = c.bossDamagePerMember;
            WitherBoss four = EntityType.WITHER.create(level);
            try {
                c.bossDamagePerMember = 0.05;
                if (four != null) BossScale.apply(four, 4, null);
                float scaled = four == null ? -1F : hit(a, level.damageSources().mobAttack(four), 20F);
                SelfTest.check("3.94.21 WN-1 the per-boss damage multiplier multiplies with the party damage scaling (4 fighters at +5% each: 20 × 1.15 × 0.65 = 14.95)",
                        near(scaled, 14.95F), scaled);
            } finally {
                c.bossDamagePerMember = keep;
                if (four != null) four.discard();
            }
            c.bossDamageMul.remove("minecraft:wither");
            float off = hit(a, level.damageSources().mobAttack(wither), 30F);
            SelfTest.check("3.94.21 WN-1 with the entry removed from party.json the Wither hits as the mod made it (30)", off == 30F, off);
        } finally {
            if (beforeDeal == null) c.bossDamageMul.remove("minecraft:wither");
            else c.bossDamageMul.put("minecraft:wither", beforeDeal);
            wither.discard();
            zombie.discard();
            raid.discard();
        }
    }

    private static float hit(FakePlayer victim, net.minecraft.world.damagesource.DamageSource source, float amount) {
        LivingHurtEvent e = new LivingHurtEvent(victim, source, amount);
        BossScale.onHurt(e);
        return e.getAmount();
    }

    private static boolean near(float a, float b) {
        return Math.abs(a - b) < 1e-3F;
    }
}
