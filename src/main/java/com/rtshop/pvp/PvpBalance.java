package com.rtshop.pvp;

import com.rtshop.RtShop;
import com.rtshop.enhance.Enhance;
import com.rtshop.enhance.EnhanceConfig;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * 3.90.3 (P-19, 사용자 11-30 03:03 "모든 무기들의 성능을 rpg 밸런스와 pvp 밸런스를 생각해서 조정 … 등급마다 성능의 차이는 있지만 … 압도적이여선 안돼.
 * rpg 데미지와 pvp의 데미지가 각각 다르게 적용되게"): 플레이어가 플레이어에게 주는 피해만 따로 다룬다. 몹에게 주는 피해(RPG)는 그대로 (답 「가 · 그대로」).
 * <ul>
 *   <li><b>격차 압축</b> (답 「나 · 약 2배까지」): 공격자의 무기 힘을 기준 무기(철 검, 공격력 속성 6 = 기본 1 + 무기 5)와 견준 배수 r 에서 r^gapExponent 만 인정한다 (0.5 = 제곱근).
 *       최상급 무기 +11 (r ≈ 4.5) → 약 2.1배, 네더라이트 검 +0 (r ≈ 1.33) → 약 1.15배. 근접은 공격력 속성(무기 + 강화 + 직업 보정)으로,
 *       화살 · 총알 · 주문처럼 손에서 떠난 것은 든 무기의 강화 보너스로 r 을 잰다 (원거리 · 마법 무기의 기본 성능은 속성으로 드러나지 않는다).</li>
 *   <li><b>전체 배율</b> (답 「가 · 70%」): 그 위에 × damageScale.</li>
 *   <li><b>한 방 상한</b> (답 「가 · 최대 체력의 50%」): 방어구까지 거친 마지막 피해가 맞는 사람 최대 체력의 hitCapPct % 를 넘지 않는다.</li>
 * </ul>
 * 근접 · 화살 · 주문 · Epic Fight 기술 · 소환수 / 펫이 준 피해 모두 (Pvp.attackerOf). 설정은 pvp.json 의 balance* (기본 켜짐).
 */
@Mod.EventBusSubscriber(modid = RtShop.MODID)
public final class PvpBalance {
    private PvpBalance() {
    }

    public static volatile int scaledForTest, cappedForTest;

    /** 무기 힘의 배수 r 에서 PvP 가 인정하는 배수 (r^k). 기준보다 약한 무기는 올려 주되 1.5배까지만. */
    public static double admitted(double r, double k) {
        if (!(r > 0)) return 1;
        return Math.pow(r, Math.max(0, Math.min(1, k)));
    }

    /** 피해에 곱하는 수: (r^k / r) × 전체 배율. r ≤ 0 이면 전체 배율만. */
    public static double factor(double r, PvpConfig c) {
        double f = r > 0 ? Math.min(1.5, admitted(r, c.balanceGapExponent) / r) : 1;
        return f * Math.max(0, c.balanceDamageScale);
    }

    /** 한 방 상한을 적용한 피해. */
    public static float capped(float amount, float maxHealth, PvpConfig c) {
        if (c.balanceHitCapPct <= 0 || c.balanceHitCapPct >= 100 || maxHealth <= 0) return amount;
        return Math.min(amount, (float) (maxHealth * c.balanceHitCapPct / 100.0));
    }

    /** 공격자의 무기 힘 배수 r: 근접(직접 때림) = 공격력 속성 / 기준, 그 밖(화살 · 주문 등) = 1 + 든 무기의 강화 보너스. */
    public static double power(ServerPlayer attacker, DamageSource source, PvpConfig c) {
        try {
            if (source.getDirectEntity() == attacker) {
                double atk = attacker.getAttributeValue(Attributes.ATTACK_DAMAGE);
                return c.balanceReferenceAttack > 0 ? atk / c.balanceReferenceAttack : 1;
            }
            ItemStack held = attacker.getMainHandItem();
            int lv = Enhance.level(held);
            Enhance.Kind kind = Enhance.kind(held);
            if (lv > 0 && (kind == Enhance.Kind.RANGED || kind == Enhance.Kind.MAGIC)) {
                return 1 + Enhance.bonusPct(EnhanceConfig.get(), kind, lv) / 100.0;
            }
        } catch (Throwable ignored) {
        }
        return 1;
    }

    /** 이 피해는 플레이어가 다른 플레이어에게 준 것인가 (공격자, 아니면 null). */
    private static ServerPlayer pvpAttacker(net.minecraft.world.entity.LivingEntity victim, DamageSource source) {
        if (!(victim instanceof ServerPlayer v) || victim.level().isClientSide()) return null;
        MinecraftServer server = v.getServer();
        ServerPlayer a = server == null ? null : Pvp.attackerOf(source, server);
        return a == null || a == v ? null : a;
    }

    /** 방어구를 거치기 전: 격차 압축 × 전체 배율. 다른 모드 · 직업 · 강화가 다 곱한 뒤의 값에 건다. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onHurt(LivingHurtEvent event) {
        try {
            onHurt$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("PvpBalance.onHurt", rtshop$t);
        }
    }

    private static void onHurt$safe(LivingHurtEvent event) {
        try {
            PvpConfig c = PvpConfig.get();
            if (!c.enabled || !c.balance || event.isCanceled() || event.getAmount() <= 0) return;
            ServerPlayer a = pvpAttacker(event.getEntity(), event.getSource());
            if (a == null) return;
            double f = factor(power(a, event.getSource(), c), c);
            if (Math.abs(f - 1) < 1e-6) return;
            event.setAmount((float) (event.getAmount() * f));
            scaledForTest++;
        } catch (Throwable ignored) {
        }
    }

    /** 방어구 · 보호 효과를 거친 뒤: 한 방 상한. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDamage(LivingDamageEvent event) {
        try {
            onDamage$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("PvpBalance.onDamage", rtshop$t);
        }
    }

    private static void onDamage$safe(LivingDamageEvent event) {
        try {
            PvpConfig c = PvpConfig.get();
            if (!c.enabled || !c.balance || event.isCanceled() || event.getAmount() <= 0) return;
            if (pvpAttacker(event.getEntity(), event.getSource()) == null) return;
            float cap = capped(event.getAmount(), event.getEntity().getMaxHealth(), c);
            if (cap < event.getAmount()) {
                event.setAmount(cap);
                cappedForTest++;
            }
        } catch (Throwable ignored) {
        }
    }
}
