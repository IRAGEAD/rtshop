package com.rtshop.client;

import com.rtshop.RtShop;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Set;

/**
 * 3.91.2 (V-3, 사용자 11-30 "맨손으로 블럭이 캐지지 않는 오류" — 도구로는 캐짐 · 맨손은 팔도 안 휘두름 · 채광 모드로 바꿔도 그대로 · 모두가 겪음).
 *
 * Epic Fight 20.14 는 손에 든 것이 '전투 선호 아이템'(ClientConfig.combatPreferredItems, 설정의 Item Preferences)이면
 * 블록을 향한 좌클릭을 팔 휘두름 없이 취소한다 (ControlEngine.Events.interactionEvent — 전투 · 채광 모드와 상관없이,
 * 그 블록을 빨리 캐는 도구(파괴 속도 > 1)만 예외). 아이템을 자동으로 나눌 때 무기 능력(WeaponCapability)이 있으면 전투 쪽에 넣는데,
 * 빈손(minecraft:air)도 주먹이 무기 능력이면 전투 쪽으로 들어가 버린다 → 맨손으로는 어떤 블록도 칠 수 없다.
 *
 * 그래서 빈손은 언제나 '채굴 선호' 쪽에 둔다. 그 목록은 사람마다의 설정이라, 접속한 뒤 주기적으로 바로잡는다 (설정을 다시 읽으면 목록이 새로 만들어지므로).
 * client.json 의 efBareHandMining 로 끌 수 있다.
 */
@Mod.EventBusSubscriber(modid = RtShop.MODID, value = Dist.CLIENT)
public final class EfBareHand {
    private EfBareHand() {
    }

    /** 점검용: 마지막 결과 — no-ef(모드 없음) · not-loaded(목록이 아직 빔) · moved(전투 쪽에서 뺌) · clean(이미 괜찮음) · off · error … */
    public static volatile String stateForTest = "";
    /** 점검용: 한 번이라도 빈손이 전투 쪽에 들어 있었는가. */
    public static volatile boolean wasCombatForTest;
    private static boolean missing;
    private static int tick;

    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent event) {
        try {
            onTick$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("EfBareHand.onTick", rtshop$t);
        }
    }

    private static void onTick$safe(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END || missing) return;
        if (tick++ % 40 != 0) return;
        try {
            if (!ClientConfig.get().efBareHandMining) {
                stateForTest = "off";
                return;
            }
            fix();
        } catch (Throwable t) {
            stateForTest = "error " + t;
        }
    }

    @SuppressWarnings("unchecked")
    private static Set<Item> set(String name) throws Exception {
        Field f = Class.forName("yesman.epicfight.config.ClientConfig").getDeclaredField(name);
        f.setAccessible(true);
        return (Set<Item>) f.get(null);
    }

    /** 빈손을 전투 선호에서 빼고 채굴 선호에 넣는다. 목록이 아직 채워지지 않았으면 건드리지 않는다 (비어 있어야 그 모드가 처음에 자동으로 나눈다). */
    public static String fix() {
        try {
            Set<Item> combat = set("combatPreferredItems"), mining = set("miningPreferredItems");
            if (combat == null || mining == null || (combat.isEmpty() && mining.isEmpty())) return stateForTest = "not-loaded";
            boolean had = combat.remove(Items.AIR);
            if (had) wasCombatForTest = true;
            if (!mining.contains(Items.AIR)) mining.add(Items.AIR);
            return stateForTest = had ? "moved" : "clean";
        } catch (ClassNotFoundException | NoSuchFieldException e) {
            missing = true;
            return stateForTest = "no-ef";
        } catch (Throwable t) {
            return stateForTest = "error " + t;
        }
    }

    /** 점검용: 지금 빈손이 전투 선호 쪽에 있는가 (모드가 없으면 false). */
    public static boolean airIsCombat() {
        try {
            Set<Item> combat = set("combatPreferredItems");
            return combat != null && combat.contains(Items.AIR);
        } catch (Throwable t) {
            return false;
        }
    }

    /** 점검용: 그 모드가 빈손을 자동으로 나누면 어느 쪽인가 — "combat" · "mining" · "?" (모드가 없거나 물어볼 수 없음). */
    public static String judgeAirForTest() {
        try {
            Method m = Class.forName("yesman.epicfight.client.gui.screen.config.ItemsPreferenceScreen").getDeclaredMethod("judgeItemPreference", Item.class);
            m.setAccessible(true);
            return Boolean.TRUE.equals(m.invoke(null, Items.AIR)) ? "combat" : "mining";
        } catch (Throwable t) {
            return "? " + t.getClass().getSimpleName();
        }
    }

    /** 점검용: 두 목록의 크기. */
    public static String sizesForTest() {
        try {
            return set("combatPreferredItems").size() + "/" + set("miningPreferredItems").size();
        } catch (Throwable t) {
            return "?";
        }
    }
}
