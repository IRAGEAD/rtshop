package com.rtshop.test;

import com.google.gson.JsonObject;
import com.rtshop.party.BossScale;
import com.rtshop.party.PartyConfig;
import com.rtshop.rules.WitherArmor;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 3.94.23 자체 점검 (사용자 12-06 22:45 "모두 네 추천대로 진행해줘." · 22:46 "강철의 기사 피해도 줄여줘."):
 * BN-2 ① 애쉬로드 ×1.2 · 시로크 ×1.5 (옛 기본값 2.0 일 때만 옮김) ② 대격변 보스 8종의 인원 보정 절반 (bossMemberScale)
 * ④ 갑옷 상태의 위더가 플레이어의 투사체를 절반만 받음 (witherProjectileShare · WitherArmorMixin), BN-3 강철의 기사가 주는 피해 ×0.65.
 */
final class Test39423 {
    private Test39423() {
    }

    static void run(MinecraftServer server, ServerLevel level, FakePlayer a) {
        PartyConfig fresh = PartyConfig.fresh();
        JsonObject json = fresh.toJson();
        boolean eight = fresh.bossMemberScale.size() == 8;
        for (String id : PartyConfig.DPS_CAPPED_BOSSES) eight &= Double.valueOf(0.5).equals(fresh.bossMemberScale.get(id));
        SelfTest.check("3.94.23 BN-2/BN-3 the defaults the user asked for: the Infernal Dragon ×1.2 and the Sandworm ×1.5 health (were ×2), the eight Cataclysm bosses with a "
                        + "damage-per-second cap get half the party scaling, the armoured Wither takes half from players' projectiles, the Wroughtnaut deals ×0.65",
                Double.valueOf(1.2).equals(fresh.bossHealthMul.get(PartyConfig.ASHLORD)) && Double.valueOf(1.5).equals(fresh.bossHealthMul.get(PartyConfig.SIROK)) && eight
                        && fresh.witherProjectileShare == 0.5 && Double.valueOf(0.65).equals(fresh.bossDamageMul.get(PartyConfig.WROUGHTNAUT))
                        && Double.valueOf(2.0).equals(fresh.bossHealthMul.get(PartyConfig.WROUGHTNAUT)) && json.has("bossMemberScale") && json.has("witherProjectileShare")
                        && json.get("bossTuneVersion").getAsInt() == PartyConfig.BOSS_TUNE_VERSION,
                fresh.bossHealthMul.get(PartyConfig.ASHLORD) + " " + fresh.bossHealthMul.get(PartyConfig.SIROK) + " " + fresh.bossMemberScale + " " + fresh.bossDamageMul);

        Map<String, Double> h = new LinkedHashMap<>(Map.of(PartyConfig.ASHLORD, 2.0, PartyConfig.SIROK, 2.0, "mowziesmobs:frostmaw", 2.0)), d = new LinkedHashMap<>();
        PartyConfig.upgradeTune(h, d, 2);
        Map<String, Double> hOp = new LinkedHashMap<>(Map.of(PartyConfig.ASHLORD, 3.0, PartyConfig.SIROK, 1.0)), dOp = new LinkedHashMap<>(Map.of(PartyConfig.WROUGHTNAUT, 1.0));
        PartyConfig.upgradeTune(hOp, dOp, 2);
        Map<String, Double> h3 = new LinkedHashMap<>(Map.of(PartyConfig.ASHLORD, 2.0)), d3 = new LinkedHashMap<>();
        PartyConfig.upgradeTune(h3, d3, 3);
        SelfTest.check("3.94.23 BN-2/BN-3 an older party.json: only the old default (×2) of the two bosses is moved and the Wroughtnaut's damage is added once; "
                        + "the operator's own values stay; a file already at this version is left alone",
                h.get(PartyConfig.ASHLORD) == 1.2 && h.get(PartyConfig.SIROK) == 1.5 && h.get("mowziesmobs:frostmaw") == 2.0 && d.get(PartyConfig.WROUGHTNAUT) == 0.65
                        && hOp.get(PartyConfig.ASHLORD) == 3.0 && hOp.get(PartyConfig.SIROK) == 1.0 && dOp.get(PartyConfig.WROUGHTNAUT) == 1.0
                        && h3.get(PartyConfig.ASHLORD) == 2.0 && d3.isEmpty(), h + " " + d + " | " + hOp + " " + dOp + " | " + h3 + " " + d3);

        PartyConfig c = PartyConfig.get();
        Map<String, Double> keepM = new LinkedHashMap<>(c.bossMemberScale), keepD = new LinkedHashMap<>(c.bossDamageMul);
        double keepShare = c.witherProjectileShare;
        Zombie half = EntityType.ZOMBIE.create(level), plain = EntityType.ZOMBIE.create(level), none = EntityType.ZOMBIE.create(level);
        try {
            if (half == null || plain == null || none == null) {
                SelfTest.check("3.94.23 BN-2 party scaling per boss (test mobs could not be made)", false, "null");
            } else {
                c.bossMemberScale.remove("minecraft:zombie");
                BossScale.apply(plain, 4, null);
                double mPlain = BossScale.totalMul(plain);
                c.bossMemberScale.put("minecraft:zombie", 0.5);
                BossScale.apply(half, 4, null);
                double mHalf = BossScale.totalMul(half), twelve = BossScale.healthMul(half, 12);
                LivingHurtEvent hit = new LivingHurtEvent(half, level.damageSources().magic(), 11F);
                BossScale.onHurt(hit);
                c.bossMemberScale.put("minecraft:zombie", 0.0);
                BossScale.apply(none, 4, null);
                double mNone = BossScale.totalMul(none);
                SelfTest.check("3.94.23 BN-2 a boss with half the party scaling: four fighters make it ×2.2 instead of ×3.4 (an 11-damage hit lands as 5), twelve ×5.4 instead of ×9.8; "
                                + "0 = no party scaling for that boss; other bosses keep +80% a fighter",
                        Math.abs(mPlain - 3.4) < 1e-9 && Math.abs(mHalf - 2.2) < 1e-9 && Math.abs(twelve - 5.4) < 1e-9 && Math.abs(hit.getAmount() - 5F) < 1e-3 && mNone == 1.0
                                && Math.abs(BossScale.healthMul(4) - 3.4) < 1e-9,
                        mPlain + " " + mHalf + " " + twelve + " " + hit.getAmount() + " " + mNone);
            }
            c.bossMemberScale.clear();
            c.bossMemberScale.putAll(keepM);

            // 강철의 기사 (모드팩에만 있다)
            c.bossDamageMul.put(PartyConfig.WROUGHTNAUT, 0.65);
            ResourceLocation wnId = new ResourceLocation(PartyConfig.WROUGHTNAUT);
            Entity wn = ForgeRegistries.ENTITY_TYPES.containsKey(wnId) ? ForgeRegistries.ENTITY_TYPES.getValue(wnId).create(level) : null;
            if (wn instanceof LivingEntity knight) {
                try {
                    float swing = dealt(a, level.damageSources().mobAttack(knight), 30F), slam = dealt(a, level.damageSources().mobAttack(knight), 45F);
                    SelfTest.check("3.94.23 BN-3 the Ferrous Wroughtnaut (this pack has it): its 30 swing lands as 19.5 and its 45 overhead slam as 29.25",
                            Math.abs(swing - 19.5F) < 1e-3 && Math.abs(slam - 29.25F) < 1e-3, swing + " " + slam);
                } finally {
                    knight.discard();
                }
            } else {
                SelfTest.info("3.94.23 BN-3: no Ferrous Wroughtnaut in this environment (Mowzie's Mobs is not installed) — its entry is checked by id only");
            }
            witherArmor(level, a, c);
        } finally {
            c.bossMemberScale.clear();
            c.bossMemberScale.putAll(keepM);
            c.bossDamageMul.clear();
            c.bossDamageMul.putAll(keepD);
            c.witherProjectileShare = keepShare;
            if (half != null) half.discard();
            if (plain != null) plain.discard();
            if (none != null) none.discard();
        }
    }

    /** BN-2 ④: 갑옷 상태의 위더에게 플레이어의 화살 — 몫 0.5 면 들어가고(절반), 0 이면 튕기고, 1 이면 온전히. 근접은 늘 그대로. */
    private static void witherArmor(ServerLevel level, FakePlayer a, PartyConfig c) {
        WitherBoss wither = EntityType.WITHER.create(level);
        if (wither == null) {
            SelfTest.check("3.94.23 BN-2 the armoured Wither and projectiles (a test Wither could not be made)", false, "null");
            return;
        }
        try {
            wither.setPos(a.getX(), a.getY() + 4, a.getZ());
            wither.setInvulnerableTicks(0);
            wither.setHealth(wither.getMaxHealth() * 0.2F);
            String how = "at once";
            if (!wither.isPowered()) {
                // Wither: Reincarnated 는 갑옷 상태를 틱(aiStep)에서 정한다
                try {
                    wither.aiStep();
                    how = "after a tick";
                } catch (Throwable t) {
                    how = "tick failed: " + t.getClass().getSimpleName();
                }
                wither.setInvulnerableTicks(0);
                wither.setHealth(wither.getMaxHealth() * 0.2F);
            }
            if (!wither.isPowered()) {
                SelfTest.check("3.94.23 BN-2 the test Wither is armoured at 20% health (needed to check the projectile rule)", false, how);
                return;
            }
            int openedBefore = WitherArmor.opened;
            c.witherProjectileShare = 0.0;
            float tookClosed = shoot(level, a, wither);
            boolean closedKept = WitherArmor.opened == openedBefore;
            c.witherProjectileShare = 0.5;
            float tookHalf = shoot(level, a, wither);
            c.witherProjectileShare = 1.0;
            float tookFull = shoot(level, a, wither);
            wither.invulnerableTime = 0;
            float before = wither.getHealth();
            boolean meleeHit = wither.hurt(level.damageSources().playerAttack(a), 10F);
            float tookMelee = before - wither.getHealth();
            boolean stillArmoured = wither.isPowered();
            SelfTest.check("3.94.23 BN-2 the armoured Wither (last phase): with the share at 0 a player's arrow bounces off as before; at 0.5 it lands for half of what it lands for at 1; "
                            + "a sword hit lands the same as ever, and the Wither stays armoured for everything else",
                    tookClosed == 0F && closedKept && tookHalf > 0F && tookFull > tookHalf * 1.8F && tookFull < tookHalf * 2.2F && meleeHit
                            && Math.abs(tookMelee - tookFull) < 0.6F && stillArmoured && WitherArmor.opened == openedBefore + 2,
                    "armoured " + how + " · closed " + tookClosed + " half " + tookHalf + " full " + tookFull + " melee " + tookMelee + " opened +" + (WitherArmor.opened - openedBefore));
        } finally {
            wither.discard();
        }
    }

    private static float shoot(ServerLevel level, FakePlayer a, WitherBoss wither) {
        Arrow arrow = new Arrow(level, a);
        try {
            wither.invulnerableTime = 0;
            float before = wither.getHealth();
            boolean hurt = wither.hurt(level.damageSources().arrow(arrow, a), 10F);
            float took = before - wither.getHealth();
            return hurt ? took : 0F;
        } finally {
            arrow.discard();
        }
    }

    private static float dealt(FakePlayer victim, DamageSource source, float amount) {
        LivingHurtEvent e = new LivingHurtEvent(victim, source, amount);
        BossScale.onHurt(e);
        return e.getAmount();
    }
}
