package com.rtshop.compat;

import net.minecraftforge.fml.ModList;

/**
 * 3.90.1 (P-17, 사용자 11-30 02:13 "nightfall 모드의 야마토의 궁극기 연출이 nightfall enhance로 인해 끊기는 문제"):
 * Nightfall(efn 3.4.2) 은 Nightfall Enhance(efn_enhance)가 설치되어 있으면 야마토의 궁극기(차원참 · 절)를 스스로 줄인다 —
 * <ul>
 *   <li>JudgmentCutEndSkill.executeOnServer: 동작(DMC5_V_JC)을 1.55 초 지난 곳에서 시작한다 (playAnimationSynchronized(…, -1.55F); 없으면 0.1F = 처음부터).</li>
 *   <li>DMC_V_JC_Client.prev: 연출 카메라(CameraEvents.SetAnim(EFNAnimations.DMC, …))를 틀지 않는다.</li>
 * </ul>
 * 두 곳 모두 ModList.isLoaded("efn_enhance") 로 갈린다. 그 물음에만 "없다"고 답해서 원래의 연출(처음부터 + 카메라)을 되살린다
 * (mixin/NightfallJceSkillMixin · NightfallJceCameraMixin). world_rules.json 의 nightfallFullUltimate 로 끈다. Nightfall 이 없으면 아무 일도 없다.
 */
public final class NightfallUlt {
    private NightfallUlt() {
    }

    /** 그 두 곳에서 되물은 횟수 (점검용). */
    public static volatile int askedForTest;

    public static boolean on() {
        try {
            return com.rtshop.rules.WorldRules.get().nightfallFullUltimate;
        } catch (Throwable t) {
            return true;
        }
    }

    /** 야마토 궁극기의 두 갈림에서 쓰는 답: Nightfall Enhance 는 "없다" (켜져 있을 때), 나머지는 그대로. */
    public static boolean loaded(ModList list, String id) {
        if ("efn_enhance".equals(id) && on()) {
            askedForTest++;
            return false;
        }
        return list != null && list.isLoaded(id);
    }
}
