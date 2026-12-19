package com.rtshop.compat;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import java.lang.reflect.Method;

/**
 * 4.10.10 (사용자 12-19 19:00 「starcatcher의 오늘의 물고기 시스템을 상점가에도 적용해줘.」):
 * Starcatcher 5 의 「오늘의 물고기」 — 게임 속 밤마다 한 종을 뽑아 그날 더 잘 물리고 황금이 잘 나오게 하며, Selling Bin 값에는 10배를 곱한다.
 * RT Shop 의 물고기 매입가에도 곱할 수 있게 그 종인지 묻는다 (shop/ShopData.fishDayFactor). Starcatcher 에 기대어 컴파일하지 않으므로 리플렉션으로 부른다 —
 * Starcatcher 가 없거나 5 보다 옛 판이면 (그 기능이 없다) 늘 false.
 * FishOfTheDay.is(Level, ItemStack) 은 level 이 null 이면 클라이언트에서는 서버가 알려 준 값, 서버에서는 돌고 있는 서버의 값을 쓴다 — 양쪽에서 같은 답.
 */
public final class FishDay {
    private FishDay() {
    }

    private static boolean tried;
    private static Method isMethod, keyMethod;
    /** 점검용: 이것이 null 이 아니면 Starcatcher 를 부르지 않고 이 아이템을 오늘의 물고기로 본다. */
    public static volatile ResourceLocation forTest;

    private static synchronized void init() {
        if (tried) return;
        tried = true;
        try {
            Class<?> c = Class.forName("com.wdiscute.starcatcher.fish.FishOfTheDay");
            isMethod = c.getMethod("is", Level.class, ItemStack.class);
            try {
                keyMethod = c.getMethod("getKey", Level.class);
            } catch (Throwable ignored) {
                keyMethod = null;
            }
        } catch (Throwable t) {
            isMethod = null;   // Starcatcher 가 없거나 옛 판
        }
    }

    /** Starcatcher 에 오늘의 물고기 기능이 있는가 (5.x). */
    public static boolean available() {
        init();
        return isMethod != null;
    }

    /** 이 아이템이 오늘의 물고기인가. */
    public static boolean is(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return false;
        ResourceLocation t = forTest;
        if (t != null) return t.equals(net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(stack.getItem()));
        init();
        if (isMethod == null) return false;
        try {
            return Boolean.TRUE.equals(isMethod.invoke(null, (Level) null, stack));
        } catch (Throwable t2) {
            return false;
        }
    }

    /** 오늘의 물고기의 이름 (Starcatcher 의 물고기 등록 이름 — 점검 · 로그용). 없으면 "". */
    public static String key() {
        init();
        if (keyMethod == null) return "";
        try {
            Object k = keyMethod.invoke(null, (Level) null);
            return k == null ? "" : k.toString();
        } catch (Throwable t) {
            return "";
        }
    }
}
