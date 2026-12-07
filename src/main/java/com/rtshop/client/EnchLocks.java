package com.rtshop.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.util.ArrayList;
import java.util.List;

/**
 * 3.96.0 (FB-1 메모 14): 인챈트 두 칸 (OP 가 지정한 사람) — 룬 제단 위 장비의 칸마다 고정. 1 · 2 키로 고정 / 풀기 (2D 창과 Cinematic 장면이 함께 쓴다).
 * 제단 위 장비가 바뀌면 고정은 풀린다. 재설정을 보낼 때 {"lock":[1칸, 2칸]} 을 함께 보낸다.
 */
public final class EnchLocks {
    private EnchLocks() {
    }

    static final boolean[] LOCK = new boolean[2];
    static int slots = 1;
    static String item = "";
    static List<String> names = new ArrayList<>();

    /** 서버가 보낸 창 내용으로 (칸 수 · 제단 위 장비 · 그 인챈트). */
    static void view(JsonObject o) {
        if (o == null) return;
        slots = o.has("enchSlots") ? o.get("enchSlots").getAsInt() : 1;
        String held = o.has("held") ? o.get("held").getAsString() : "";
        List<String> now = new ArrayList<>();
        if (o.has("altarEnch") && o.get("altarEnch").isJsonArray()) for (JsonElement e : o.getAsJsonArray("altarEnch")) now.add(e.getAsString());
        if (!held.equals(item)) {
            LOCK[0] = false;
            LOCK[1] = false;
        }
        item = held;
        names = now;
        for (int i = 0; i < 2; i++) if (i >= names.size()) LOCK[i] = false;
    }

    public static boolean two() {
        return slots >= 2;
    }

    /** i 칸(0 · 1)의 고정을 바꾼다. 바꿨으면 true. */
    public static boolean toggle(int i) {
        if (!two() || i < 0 || i > 1 || i >= names.size()) return false;
        LOCK[i] = !LOCK[i];
        if (LOCK[0] && LOCK[1]) LOCK[1 - i] = false;   // 둘 다 고정하면 다시 뽑을 것이 없다
        return true;
    }

    public static boolean locked(int i) {
        return i >= 0 && i < 2 && LOCK[i];
    }

    /** 재설정에 실어 보낼 것 ("" = 고정 없음). */
    static String arg() {
        if (!two() || (!LOCK[0] && !LOCK[1])) return "";
        JsonObject a = new JsonObject();
        JsonArray l = new JsonArray();
        l.add(LOCK[0]);
        l.add(LOCK[1]);
        a.add("lock", l);
        return a.toString();
    }

    /** 패널에 쓸 한 줄: "1: [고정] 날카로움 V   2: 약탈 III". */
    static String line(String lockWord, String empty) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < 2; i++) {
            if (i > 0) b.append("   ");
            b.append(i + 1).append(": ");
            if (LOCK[i]) b.append("[").append(lockWord).append("] ");
            b.append(i < names.size() ? names.get(i) : empty);
        }
        return b.toString();
    }
}
