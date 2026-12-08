package com.rtshop.test;

import com.rtshop.party.BossScale;
import com.rtshop.party.PartyConfig;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 3.94.22 자체 점검:
 * BN-1 (사용자 12-06 21:36 "엔더 드래곤과 뒤틀린 워든 모두 보통으로 변경해줘."): 엔더 드래곤 · 뒤틀린 워든의 체력 배율 0.75 (400 → 300 · 500 → 375) · 주는 피해 0.65.
 * 옛 파일에는 그 칸이 없을 때만 한 번 적고 (운영자가 적어 둔 값은 그대로), 위더의 값(3.94.21)은 그대로.
 */
final class Test39422 {
    private Test39422() {
    }

    static void run(MinecraftServer server, ServerLevel level, FakePlayer a) {
        PartyConfig fresh = PartyConfig.fresh();
        boolean defaults = true;
        for (String id : PartyConfig.TUNED_3_94_22) {
            defaults &= Double.valueOf(0.75).equals(fresh.bossHealthMul.get(id)) && Double.valueOf(0.65).equals(fresh.bossDamageMul.get(id));
        }
        SelfTest.check("3.94.22 BN-1 the Ender Dragon and the Twisted Warden get the same 'medium' the user chose for the Wither: health ×0.75 (400 → 300, 500 → 375), "
                        + "damage dealt ×0.65; the Wither keeps ×0.5 / ×0.65",
                defaults && PartyConfig.TUNED_3_94_22.contains("minecraft:ender_dragon") && PartyConfig.TUNED_3_94_22.contains("ydtwo:twisted_warden")
                        && Double.valueOf(0.5).equals(fresh.bossHealthMul.get("minecraft:wither")) && Double.valueOf(0.65).equals(fresh.bossDamageMul.get("minecraft:wither"))
                        && fresh.toJson().get("bossTuneVersion").getAsInt() == PartyConfig.BOSS_TUNE_VERSION,
                fresh.bossDamageMul + " " + fresh.bossHealthMul.get("minecraft:ender_dragon"));

        // 옛 파일: 3.94.20 (판 0, 위더 0.75) · 3.94.21 (판 1, 위더 0.5 + 피해 칸에 위더만) · 운영자가 드래곤을 직접 적어 둔 파일
        Map<String, Double> h0 = new LinkedHashMap<>(Map.of("minecraft:wither", 0.75)), d0 = new LinkedHashMap<>(PartyConfig.defaultBossDamageMul());
        PartyConfig.upgradeTune(h0, d0, 0);
        Map<String, Double> h1 = new LinkedHashMap<>(Map.of("minecraft:wither", 0.5)), d1 = new LinkedHashMap<>(Map.of("minecraft:wither", 0.65));
        PartyConfig.upgradeTune(h1, d1, 1);
        Map<String, Double> hOp = new LinkedHashMap<>(Map.of("minecraft:wither", 0.9, "minecraft:ender_dragon", 1.5)), dOp = new LinkedHashMap<>(Map.of("minecraft:ender_dragon", 1.0));
        PartyConfig.upgradeTune(hOp, dOp, 1);
        Map<String, Double> h2 = new LinkedHashMap<>(Map.of("minecraft:wither", 0.5)), d2 = new LinkedHashMap<>();
        PartyConfig.upgradeTune(h2, d2, 2);
        SelfTest.check("3.94.22 BN-1 an older party.json gets the two bosses once (from 3.94.20: also the Wither 0.75 → 0.5; from 3.94.21: only the two new ones); "
                        + "what the operator wrote stays, and a 3.94.22 file only gets what 3.94.23 added (the Wroughtnaut's damage)",
                h0.get("minecraft:wither") == 0.5 && h0.get("minecraft:ender_dragon") == 0.75 && h0.get("ydtwo:twisted_warden") == 0.75 && d0.get("ydtwo:twisted_warden") == 0.65
                        && h1.get("minecraft:wither") == 0.5 && h1.get("minecraft:ender_dragon") == 0.75 && d1.get("minecraft:ender_dragon") == 0.65 && d1.get("ydtwo:twisted_warden") == 0.65
                        && hOp.get("minecraft:wither") == 0.9 && hOp.get("minecraft:ender_dragon") == 1.5 && dOp.get("minecraft:ender_dragon") == 1.0 && hOp.get("ydtwo:twisted_warden") == 0.75
                        && h2.size() == 1 + PartyConfig.WORLD_BOSSES.size() && d2.size() == 1 && d2.get(PartyConfig.WROUGHTNAUT) == 0.65,
                h0 + " " + d0 + " | " + h1 + " " + d1 + " | " + hOp + " " + dOp + " | " + h2 + " " + d2);

        PartyConfig c = PartyConfig.get();
        Map<String, Double> keepH = new LinkedHashMap<>(c.bossHealthMul), keepD = new LinkedHashMap<>(c.bossDamageMul);
        EnderDragon dragon = EntityType.ENDER_DRAGON.create(level);
        ResourceLocation twId = new ResourceLocation("ydtwo", "twisted_warden");
        Entity twisted = ForgeRegistries.ENTITY_TYPES.containsKey(twId) ? ForgeRegistries.ENTITY_TYPES.getValue(twId).create(level) : null;
        try {
            for (String id : PartyConfig.TUNED_3_94_22) {
                c.bossHealthMul.put(id, 0.75);
                c.bossDamageMul.put(id, 0.65);
            }
            if (dragon == null) {
                SelfTest.check("3.94.22 BN-1 the Ender Dragon's hits (a test dragon could not be made)", false, "null");
            } else {
                float dive = hit(a, level.damageSources().mobAttack(dragon), 22F);
                float nova = hit(a, level.damageSources().mobAttack(dragon), 30F);
                LivingHurtEvent onDragon = new LivingHurtEvent(dragon, level.damageSources().magic(), 9F);
                BossScale.onHurt(onDragon);
                SelfTest.check("3.94.22 BN-1 the Ender Dragon: what it deals lands at 65% (dive 22 → 14.3, nova 30 → 19.5) and a 9-damage hit on it lands as 12 (×0.75 health)",
                        Math.abs(dive - 14.3F) < 1e-3 && Math.abs(nova - 19.5F) < 1e-3 && Math.abs(onDragon.getAmount() - 12F) < 1e-3
                                && BossScale.bossMul(dragon) == 0.75 && BossScale.dealtMul(dragon) == 0.65,
                        dive + " " + nova + " " + onDragon.getAmount());
            }
            if (twisted instanceof LivingEntity tw) {
                float slam = hit(a, level.damageSources().mobAttack(tw), 20F);
                LivingHurtEvent onTw = new LivingHurtEvent(tw, level.damageSources().magic(), 9F);
                BossScale.onHurt(onTw);
                SelfTest.check("3.94.22 BN-1 the Twisted Warden (this pack has it): a 20 hit lands as 13, and a 9-damage hit on it lands as 12",
                        Math.abs(slam - 13F) < 1e-3 && Math.abs(onTw.getAmount() - 12F) < 1e-3 && BossScale.bossMul(tw) == 0.75 && BossScale.dealtMul(tw) == 0.65,
                        slam + " " + onTw.getAmount());
            } else {
                SelfTest.info("3.94.22 BN-1: no Twisted Warden in this environment (ydtwo is not installed) — its entries are checked by id only");
            }
        } finally {
            c.bossHealthMul.clear();
            c.bossHealthMul.putAll(keepH);
            c.bossDamageMul.clear();
            c.bossDamageMul.putAll(keepD);
            if (dragon != null) dragon.discard();
            if (twisted != null) twisted.discard();
        }
    }

    private static float hit(FakePlayer victim, net.minecraft.world.damagesource.DamageSource source, float amount) {
        LivingHurtEvent e = new LivingHurtEvent(victim, source, amount);
        BossScale.onHurt(e);
        return e.getAmount();
    }
}
