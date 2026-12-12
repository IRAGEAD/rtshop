package com.rtshop.util;

import com.rtshop.RtShop;

/**
 * 4.9.4 (사용자 12-12 「지금 발생한 문제들과 같은 오류들이 더 있는지 확인하고, 앞으로 이런 오류들이 절대 발생하지 않도록」):
 * 모드팩 18 의 니코 크래시는 어떤 모드에 든 믹스인이 바닐라 코드와 맞지 않았는데, 그 클래스가 처음 불릴 때(우클릭)에야 드러났다.
 * CI 의 모드팩 시험에서만 (-Drtshop.mixinaudit=true) 시험이 끝난 뒤 모든 믹스인 대상을 한꺼번에 불러, 숨어 있는 깨진 믹스인을 로그에 드러낸다
 * (CI 가 「Injection error」 같은 줄을 모아 logs/mixin-audit.txt 로).
 */
public final class MixinAudit {
    private MixinAudit() {
    }

    public static void runIfAsked(String side) {
        if (!Boolean.getBoolean("rtshop.mixinaudit")) return;
        long t0 = System.currentTimeMillis();
        RtShop.LOGGER.info("[rtshop-audit] {}: loading every mixin target to find broken injections", side);
        try {
            org.spongepowered.asm.mixin.MixinEnvironment.getCurrentEnvironment().audit();
        } catch (Throwable t) {
            RtShop.LOGGER.warn("[rtshop-audit] {}: the audit stopped: {}", side, t.toString());
        }
        RtShop.LOGGER.info("[rtshop-audit] {}: done in {} ms", side, System.currentTimeMillis() - t0);
    }
}
