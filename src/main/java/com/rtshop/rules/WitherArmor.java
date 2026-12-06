package com.rtshop.rules;

import com.rtshop.party.PartyConfig;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;

/**
 * 3.94.23 (BN-2, 사용자 12-06 22:45 "모두 네 추천대로 진행해줘." — 위더 마지막 단계의 투사체 면역은 「절반만 받게」):
 * 모드팩의 Wither: Reincarnated 는 WitherBoss.hurt 를 처음(HEAD)에서 통째로 바꿔, 위더가 갑옷 상태(체력 1/3 이하)면 직접 닿은 것이 투사체인 피해를
 * 모두 튕긴다 (화살 · 쇠뇌뿐 아니라 주문 투사체도 — 궁수 · 마법사는 마지막 1/3 을 깎을 수 없었다). 그 판정은 Forge 이벤트가 불리기 전이라 이벤트로는 못 고친다.
 * <p>하는 일 (mixin.WitherArmorMixin, 그 모드보다 먼저 돌게 priority 900):
 * ① hurt 의 처음: 플레이어의 투사체이고 위더가 갑옷 상태면 「이번 한 번」 표시를 한다.
 * ② isPowered 의 끝: 표시가 있으면 한 번만 false 를 돌려준다 → 그 모드(또는 바닐라)의 "갑옷 상태면 튕김" 판정을 지나간다.
 * ③ 그렇게 들어온 피해는 LivingHurtEvent (BossScale.onHurt) 에서 몫(party.json witherProjectileShare, 기본 0.5)만큼만.
 * 몫이 0 이면 아무것도 하지 않는다 (그 모드 그대로). 서버 쪽 위더만 (표시는 개체 자체로 견줘 화면 쪽 개체와 섞이지 않는다).
 */
public final class WitherArmor {
    private WitherArmor() {
    }

    private static WitherBoss passFor;
    private static DamageSource passSource;
    private static DamageSource openSource;
    /** 세는 것 (자체 점검 · 진단). */
    public static int opened;

    public static double share() {
        return PartyConfig.get().witherProjectileShare;
    }

    /** hurt 의 처음. */
    public static void onHurtHead(WitherBoss wither, DamageSource source) {
        passFor = null;
        passSource = null;
        if (wither == null || source == null || wither.level().isClientSide() || share() <= 0) return;
        if (!(source.getDirectEntity() instanceof Projectile) || !(source.getEntity() instanceof Player)) return;
        if (wither.getInvulnerableTicks() > 0 || !wither.isPowered()) return;
        passFor = wither;
        passSource = source;
    }

    /** isPowered 의 끝: 방금 표시한 위더면 한 번만 "갑옷 상태가 아님"으로. */
    public static boolean consumePass(WitherBoss wither) {
        if (passFor == null || passFor != wither) return false;
        passFor = null;
        openSource = passSource;
        passSource = null;
        opened++;
        return true;
    }

    /** LivingHurtEvent: 갑옷을 지나온 그 투사체의 피해면 몫만. */
    public static float scale(DamageSource source, float amount) {
        if (openSource == null) return amount;
        if (openSource != source) {
            openSource = null;   // 다른 피해가 먼저 왔다 (지나온 것이 무적 시간 등에 막힘) — 표시를 남기지 않는다
            return amount;
        }
        openSource = null;
        double s = share();
        return s >= 1 ? amount : (float) (amount * s);
    }
}
