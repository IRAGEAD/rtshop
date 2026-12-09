package com.rtshop.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.util.HashMap;
import java.util.Map;

/** 4.1.0: 서버가 보낸 생활 직업 레벨 · 스킬 포인트 (직업 화면 · 스킬 트리 화면이 읽는다). */
public final class ClientGrowth {
    private ClientGrowth() {
    }

    private static final Map<String, int[]> LEVELS = new HashMap<>();
    public static int points;
    /** 4.3.0: 지금 전투 직업의 전직 (「tank.2b」 꼴, 없으면 ""). */
    public static volatile String promo = "";

    public static void receive(JsonObject o) {
        if (o.has("points")) points = o.get("points").getAsInt();
        if (o.has("promo")) promo = o.get("promo").getAsString();
        if (o.has("levels") && o.get("levels").isJsonObject()) {
            LEVELS.clear();
            for (Map.Entry<String, JsonElement> e : o.getAsJsonObject("levels").entrySet()) {
                JsonArray a = e.getValue().getAsJsonArray();
                LEVELS.put(e.getKey(), new int[]{a.get(0).getAsInt(), a.get(1).getAsInt(), a.get(2).getAsInt()});
            }
        }
    }

    /** {레벨, 경험치, 다음 레벨까지}. 모르면 Lv 1. */
    public static int[] level(String job) {
        int[] v = LEVELS.get(job);
        return v == null ? new int[]{1, 0, 14} : v;
    }

    public static boolean known(String job) {
        return LEVELS.containsKey(job);
    }
}
