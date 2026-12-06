package com.rtshop.party;

import com.rtshop.RtShop;
import com.rtshop.pvp.Pvp;
import com.rtshop.story.StoryArena;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/**
 * 3.90 (사용자 11-29 17:45 "파티와 함께 보스전을 진행할 경우 파티원의 수에 따라 보스의 능력치 수치가 조정되게" → 18:03 「나」):
 * 함께 싸우는 사람이 둘 이상이면 둘째 사람부터 한 명마다 보스의 체력 +120% · 공격력 +5% (party.json bossHealthPerMember · bossDamagePerMember).
 * (3.90 은 체력 +50% 였다 — 한 사람 몫이 2명 75% · 12명 54% 라 여럿일수록 쉬워서, 3.90.4 Q-4 에서 사용자가 「라 · +120%」 를 고름: 2명 110% · 4명 115% · 12명 118%.)
 * 혼자면 그대로. 인원은 한 번만 센다 — 기억의 문 보스는 깨어날 때 그 구역에 있는 사람, 세계의 보스는 처음 맞을 때 때린 사람의 파티원 가운데
 * bossScaleRadius(64칸) 안에 있는 사람. 센 수는 보스에 적어 둔다 (TAG).
 * 체력 배율은 최대 체력을 늘리는 대신 "받는 피해를 그만큼 줄이는" 방식으로 건다 (게임의 최대 체력 한도 1024 에 걸리지 않게 — 레이드와 같은 방식).
 * 공격력 배율은 그 보스가(쏜 것 · 터뜨린 것도) 플레이어에게 주는 피해에 곱한다. 레이드 보스는 레이드의 배율만 쓴다.
 * <p>3.90.4 (Q-1): 보스별 체력 배율(party.json bossHealthMul)도 같은 자리에서 건다 — 받는 피해 ÷ (인원 배율 × 보스별 배율). 혼자여도 걸린다.
 * (Q-5) 월드 보스 셋(옵시딜리스 · 지옥의 건틀릿 · 공허의 꽃)도 보스 목록에 들어 인원별 보정을 받는다.
 */
@Mod.EventBusSubscriber(modid = RtShop.MODID)
public final class BossScale {
    private BossScale() {
    }

    public static final String TAG = "rtshop_party_scale";

    public static double healthMul(int members) {
        return 1.0 + Math.max(0, members - 1) * PartyConfig.get().bossHealthPerMember;
    }

    /** 3.94.23 (BN-2): 보스별 인원 보정의 몫 (party.json bossMemberScale, 없으면 1). */
    public static double memberScale(Entity boss) {
        java.util.Map<String, Double> m = PartyConfig.get().bossMemberScale;
        if (boss == null || m.isEmpty()) return 1.0;
        Double v = m.get(BossCredit.id(boss));
        return v == null || v < 0 ? 1.0 : v;
    }

    /** 3.94.23 (BN-2): 이 보스의 인원 배율 = 1 + (인원 − 1) × bossHealthPerMember × 그 보스의 몫. */
    public static double healthMul(Entity boss, int members) {
        return 1.0 + Math.max(0, members - 1) * PartyConfig.get().bossHealthPerMember * memberScale(boss);
    }

    public static double damageMul(int members) {
        return 1.0 + Math.max(0, members - 1) * PartyConfig.get().bossDamagePerMember;
    }

    /**
     * 3.90.4 (Q-1): 보스별 체력 배율 (party.json bossHealthMul, 없으면 1). 레이드 보스는 레이드의 배율만 쓴다.
     */
    public static double bossMul(Entity boss) {
        java.util.Map<String, Double> m = PartyConfig.get().bossHealthMul;
        if (m.isEmpty() || boss.getTags().contains(com.rtshop.raid.Raid.BOSS_TAG)) return 1.0;
        Double v = m.get(BossCredit.id(boss));
        return v == null || v <= 0 ? 1.0 : v;
    }

    /**
     * 3.94.21 (WN-1): 보스별 「주는 피해」 배율 (party.json bossDamageMul, 없으면 1). 레이드 보스는 그대로.
     */
    public static double dealtMul(Entity boss) {
        java.util.Map<String, Double> m = PartyConfig.get().bossDamageMul;
        if (m.isEmpty() || boss.getTags().contains(com.rtshop.raid.Raid.BOSS_TAG)) return 1.0;
        Double v = m.get(BossCredit.id(boss));
        return v == null || v <= 0 ? 1.0 : v;
    }

    /** 3.94.21 (WN-1): 이 피해를 준 것 — 때린 이, 없으면 쏜 것의 주인(해골 · 화살), 그것도 없으면 직접 닿은 것. */
    public static Entity dealer(net.minecraft.world.damagesource.DamageSource source) {
        Entity attacker = source.getEntity();
        if (attacker != null) return attacker;
        Entity direct = source.getDirectEntity();
        if (direct instanceof net.minecraft.world.entity.projectile.Projectile pr && pr.getOwner() != null) return pr.getOwner();
        return direct;
    }

    /**
     * 이 보스가 받는 피해를 나누는 수 = 인원 배율 × 보스별 배율, 천장(party.json bossHealthMulCap)까지.
     * 3.90.4 (Q-7, 사용자 "처치가 불가능할 정도로 강하게 하진 말아줘"): 두 배율이 곱해져 끝없이 커지지 않게 천장을 둔다 (기본 20, 0 = 없음).
     */
    public static double totalMul(Entity boss) {
        int n = members(boss);
        double mul = (n > 1 ? healthMul(boss, n) : 1.0) * bossMul(boss);
        double cap = PartyConfig.get().bossHealthMulCap;
        return cap > 0 && mul > cap ? cap : mul;
    }

    /**
     * 3.90.4 (Q-7): 배율이 1 보다 큰 보스의 회복은 배율로 나눈다. 체력을 "받는 피해 ÷ 배율" 로 늘리기 때문에, 그대로 두면 보스가 스스로 채우는 양이
     * 배율만큼 세져서(12명 = 14배) 깎는 것보다 빨리 찰 수 있다 — 흡혈 · 재생하는 보스가 잡히지 않는 일을 막는다. 배율이 1 이하면 그대로.
     */
    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onHeal(net.minecraftforge.event.entity.living.LivingHealEvent event) {
        try {
            onHeal$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("BossScale.onHeal", rtshop$t);
        }
    }

    private static void onHeal$safe(net.minecraftforge.event.entity.living.LivingHealEvent event) {
        LivingEntity e = event.getEntity();
        if (e.level().isClientSide() || e instanceof Player || event.getAmount() <= 0 || !PartyConfig.get().bossHealScale) return;
        try {
            double mul = totalMul(e);
            if (mul > 1.0) event.setAmount((float) (event.getAmount() / mul));
        } catch (Throwable t) {
            RtShop.LOGGER.debug("[rtshop] boss heal scale", t);
        }
    }

    /** 이 보스에 적힌 인원 (아직 세지 않았으면 0). */
    public static int members(Entity boss) {
        return boss.getPersistentData().getInt(TAG);
    }

    /** 인원을 적는다 (한 번만). 둘 이상이면 함께 있는 사람들에게 알린다. 새로 적었으면 true. */
    public static boolean apply(LivingEntity boss, int members, Collection<ServerPlayer> tell) {
        if (boss.getPersistentData().contains(TAG) || boss.getTags().contains(com.rtshop.raid.Raid.BOSS_TAG)) return false;
        PartyConfig c = PartyConfig.get();
        int n = Math.max(1, Math.min(Math.max(1, c.maxMembers), members));
        if (!c.bossScale) n = 1;
        boss.getPersistentData().putInt(TAG, n);
        if (n > 1 && tell != null) {
            Component msg = scaledMessage(boss, n);
            for (ServerPlayer p : tell) com.rtshop.notice.Notice.send(p, msg, false);
        }
        return true;
    }

    private static String percent(double mul) {
        return String.valueOf(Math.round((mul - 1.0) * 100.0));
    }

    /** 인원을 셌을 때 함께 있는 사람들에게 알리는 말. 3.94.15 (BM-1): 공격력 보정이 없으면(기본) 체력과 한 사람이 깎을 몫만 — "보스가 강해졌습니다" 대신. */
    public static Component scaledMessage(int n) {
        return (damageMul(n) > 1.0 + 1.0e-9
                ? Component.translatable("rtshop.party.boss_scaled", n, percent(healthMul(n)), percent(damageMul(n)))
                : Component.translatable("rtshop.party.boss_scaled_hp", n, percent(healthMul(n)), share(n))).withStyle(ChatFormatting.GOLD);
    }

    /** 3.94.23 (BN-2): 그 보스의 인원 보정(몫을 곱한 것)으로 알린다 — 대격변 보스는 4명이면 「+120%」. */
    public static Component scaledMessage(Entity boss, int n) {
        double hm = healthMul(boss, n);
        String share = String.valueOf(Math.round(hm / Math.max(1, n) * 100.0));
        return (damageMul(n) > 1.0 + 1.0e-9
                ? Component.translatable("rtshop.party.boss_scaled", n, percent(hm), percent(damageMul(n)))
                : Component.translatable("rtshop.party.boss_scaled_hp", n, percent(hm), share)).withStyle(ChatFormatting.GOLD);
    }

    /** 3.94.15 (BM-1): 한 사람이 깎아야 하는 몫 (%) = 인원 배율 ÷ 인원 × 100 (보스별 배율은 혼자일 때도 같으니 빼고). */
    public static String share(int members) {
        int n = Math.max(1, members);
        return String.valueOf(Math.round(healthMul(n) / n * 100.0));
    }

    /** 세계의 보스를 처음 때렸을 때: 때린 사람과, 같은 파티에서 곁(bossScaleRadius)에 있는 사람. */
    public static List<ServerPlayer> fighters(ServerPlayer hitter, LivingEntity boss) {
        List<ServerPlayer> out = new ArrayList<>();
        out.add(hitter);
        MinecraftServer server = hitter.getServer();
        Party.Group g = server == null ? null : Party.of(server, hitter.getUUID());
        if (g == null) return out;
        double r = PartyConfig.get().bossScaleRadius;
        for (ServerPlayer m : Party.online(server, g)) {
            if (m != hitter && m.level() == boss.level() && m.isAlive() && !m.isSpectator() && m.distanceToSqr(boss) <= r * r) out.add(m);
        }
        return out;
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onHurt(LivingHurtEvent event) {
        try {
            onHurt$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("BossScale.onHurt", rtshop$t);
        }
    }

    private static void onHurt$safe(LivingHurtEvent event) {
        LivingEntity victim = event.getEntity();
        if (victim.level().isClientSide() || event.getAmount() <= 0) return;
        try {
            if (!(victim instanceof Player)) {
                // 보스가 맞았다: 아직 세지 않았으면 센다 (기억의 문 밖의 보스), 적힌 인원만큼 받는 피해를 줄인다
                int n = members(victim);
                if (n == 0 && PartyConfig.get().bossScale && isScaled(victim)) {
                    MinecraftServer server = victim.getServer();
                    ServerPlayer p = server == null ? null : Pvp.attackerOf(event.getSource(), server);
                    if (p != null) {
                        StoryArena.Session s = StoryArena.sessionOf(victim);
                        List<ServerPlayer> who = s != null ? StoryArena.fighters(server, s) : fighters(p, victim);
                        apply(victim, who.size(), who);
                        n = members(victim);
                    }
                }
                // 3.94.23 (BN-2): 갑옷 상태의 위더가 받아들인 플레이어의 투사체는 정해 둔 몫만 (rules.WitherArmor)
                float open = com.rtshop.rules.WitherArmor.scale(event.getSource(), event.getAmount());
                if (open != event.getAmount()) event.setAmount(open);
                double mul = totalMul(victim);
                if (mul != 1.0) event.setAmount((float) (event.getAmount() / mul));
                return;
            }
            // 플레이어가 맞았다: 때린 것이 인원이 적힌 보스면 (그 보스가 쏜 것 · 터뜨린 것도) 피해를 올린다
            // 3.94.21 (WN-1): 보스별 「주는 피해」 배율도 같은 자리에서 (혼자여도 걸린다)
            Entity attacker = dealer(event.getSource());
            if (attacker != null && attacker != victim) {
                int n = members(attacker);
                double mul = (n > 1 ? damageMul(n) : 1.0) * dealtMul(attacker);
                if (mul != 1.0) event.setAmount((float) (event.getAmount() * mul));
            }
        } catch (Throwable t) {
            RtShop.LOGGER.debug("[rtshop] boss scale", t);
        }
    }

    /** 인원 보정을 받는 보스인가: 파티의 보스 목록 · 기억의 문 보스 (레이드 보스는 뺌). */
    public static boolean isScaled(LivingEntity e) {
        if (e.getTags().contains(com.rtshop.raid.Raid.BOSS_TAG)) return false;
        return BossCredit.isBoss(e) || e.getTags().contains(StoryArena.BOSS_TAG);
    }
}
