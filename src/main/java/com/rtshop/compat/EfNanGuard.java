package com.rtshop.compat;

import com.rtshop.RtShop;

/**
 * 3.94.14 (CR-1, 사용자 12-04 23:18 기록): Epic Fight 의 애니메이션 시간 찾기는 이진 찾기 while 로 되어 있는데,
 * 시간이 NaN 이면 어느 쪽 비교도 참이 아니라 끝나지 않는다 → 게임 화면이 영원히 멈춘다 (풀리지 않음, 크래시 보고서도 없음).
 * 기록: SPChangeLivingMotion → ClientAnimator.offAllLayers → ConcurrentLinkAnimation.getPoseByTime (시간 % 길이 0 = NaN)
 * → AimAnimation → AnimationClip.getPoseInTime 의 while (Epic Fight 20.14.17, 최신 20.15.2 에도 그대로).
 * 믹스인(EfClipNanGuardMixin · EfSheetNanGuardMixin)이 그 두 찾기에 들어가는 시간을 여기서 거른다: NaN · 무한이면 0.
 */
public final class EfNanGuard {
    private EfNanGuard() {
    }

    /** 고친 횟수 (점검용). */
    public static volatile int fixed;

    public static float time(float t) {
        if (Float.isFinite(t)) return t;
        int n = ++fixed;
        if (n == 1 || n % 1000 == 0) {
            RtShop.LOGGER.warn("[rtshop] Epic Fight 애니메이션 시간이 숫자가 아니라({}) 0 으로 바꿨습니다 — 그대로 두면 게임이 영원히 멈춥니다 ({}번째)", t, n);
        }
        return 0.0F;
    }
}
