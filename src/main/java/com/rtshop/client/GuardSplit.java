package com.rtshop.client;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;

/**
 * 4.10.0 (사용자 12-13 12:18 「방패로 막기와 가드/패링의 조작키를 분리할 수 있도록 해줘」):
 * Epic Fight 의 가드 키 (조작 설정 → Epic Fight 전투 → Guard, 기본 오른쪽 클릭) 는 바꿀 수 있지만, Epic Fight 는 주 손이나 보조 손에 방패가 있으면
 * 가드 요청을 아예 보내지 않는다 (ControlEngine.maybeGuard — 같은 오른쪽 클릭으로 바닐라 방패 막기와 겹치지 않게 하려는 것).
 * 그래서 가드 키를 다른 키로 옮겨도 방패를 든 동안에는 가드 · 패링이 되지 않았다.
 * <p>가드 키가 「사용」 (오른쪽 클릭 — 방패 막기) 과 **다른 키**에 묶여 있을 때만 그 제한을 푼다 (mixin.EfGuardShieldMixin):
 * 오른쪽 클릭 = 방패 막기 (바닐라), 가드 키 = 무기로 가드 · 패링 (Epic Fight). 두 키가 같으면 Epic Fight 그대로.
 * 끄기: config/rtshop/client.json 의 guardWithShield = false.
 */
public final class GuardSplit {
    private GuardSplit() {
    }

    public static final String GUARD_KEY = "key.epicfight.guard";
    /** 점검용: 방패를 들었는데도 가드를 허락한 횟수 · 방패 때문에 (Epic Fight 대로) 막은 횟수. */
    public static volatile int allowedForTest, blockedForTest;
    private static KeyMapping guard;

    /** Epic Fight 의 가드 키 (없으면 null — Epic Fight 가 없거나 옛 판). */
    public static KeyMapping guardKey() {
        KeyMapping g = guard;
        if (g != null) return g;
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.options == null) return null;
        for (KeyMapping k : mc.options.keyMappings) {
            if (GUARD_KEY.equals(k.getName())) {
                guard = k;
                return k;
            }
        }
        return null;
    }

    /** 가드 키가 「사용」 키와 다른 키에 묶여 있는가 (그리고 이 기능이 켜져 있는가). */
    public static boolean active() {
        try {
            if (!ClientConfig.get().guardWithShield) return false;
            Minecraft mc = Minecraft.getInstance();
            KeyMapping g = guardKey();
            if (mc == null || g == null || g.isUnbound()) return false;
            return !g.getKey().equals(mc.options.keyUse.getKey());
        } catch (Throwable t) {
            return false;
        }
    }

    /**
     * Epic Fight 의 「방패를 들었는가」 검사 자리 (ShieldItem.class.isAssignableFrom(든 것의 클래스)) 를 대신한다:
     * 방패이고 가드 키가 따로 묶여 있으면 「방패 아님」 으로 답해 가드를 보내게 한다.
     */
    public static boolean shieldBlocks(Class<?> shield, Class<?> held) {
        boolean is = shield.isAssignableFrom(held);
        if (!is) return false;
        if (active()) {
            allowedForTest++;
            return false;
        }
        blockedForTest++;
        return true;
    }
}
