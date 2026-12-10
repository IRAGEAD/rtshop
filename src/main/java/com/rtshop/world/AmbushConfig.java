package com.rtshop.world;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.rtshop.RtShop;
import net.minecraftforge.fml.loading.FMLPaths;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * config/rtshop/ambush.json : 기습 습격 (4.5.0, 6단계 — 사용자 12-10 13:21 「추천대로 하되, 기습 습격의 발생 수치는 랜덤으로」 ·
 * 13:24 「기습 습격의 빈도를 더 줄여줘」). 고르신 것: 보상 「나 · 보통」, 싸우는 동안 화면 「다 · 보스 줄형」, 결과 창 「나 · 시상대」.
 * 다음 습격까지는 그때마다 minMinutes ~ maxMinutes 사이 무작위 (서버에 사람이 있는 시간만 셈), 마을 습격 / 들판 기습도 그때마다 무작위.
 */
public final class AmbushConfig {
    public boolean enabled = true;
    /** 다음 습격까지 (분, 사람이 있는 동안만 셈): 그때마다 이 사이에서 무작위 — 90 ~ 210 (평균 약 2시간 반). */
    public double minMinutes = 90, maxMinutes = 210;
    /** 마을 습격이 될 몫 (나머지는 들판 기습). 0.5 = 반반. */
    public double townChance = 0.5;
    /** 접속한 사람이 이만큼은 있어야 시간이 흐른다. */
    public int minPlayers = 1;
    /** 첫 파가 온 뒤 이 시간 (초) 안에 대장을 쓰러뜨리지 못하면 실패 (보상 없음, 그 밖의 벌은 없음). */
    public int timeLimitSeconds = 360;
    /** 마을 습격의 알림부터 첫 파까지 (초) — 종이 울리는 동안 마을로 모인다. 들판 기습은 fieldWarnSeconds. */
    public int townWarnSeconds = 45, fieldWarnSeconds = 5;
    /** 판돈: 함께 싸운 사람 한 명마다 (Gold) × 장 배율. */
    public long poolPerPlayer = 3000;
    /** 장 배율 (1장 · 2장 · 3장 · 4장 · 종장). */
    public double[] chapterMul = {0.7, 0.85, 1.0, 1.2, 1.4};
    /** 잿빛 무리 대장의 체력 (한 사람 기준, 1장 · 2장 · 3장 · 4장 · 종장 — 그 장 보스의 약 ⅓). 사람이 늘면 한 명마다 captainHpPerExtra (+60%). */
    public double[] captainHp = {80, 160, 170, 230, 260};
    public double captainHpPerExtra = 0.6;
    /** 일반 몹의 체력 · 공격력 배율 (장마다, 기본 1 = 그대로). */
    public double[] mobHealthMul = {1, 1, 1, 1, 1};
    public double[] mobDamageMul = {1, 1, 1, 1, 1};
    /** 기여도: 피해 + 처치 × killPoints (대장은 captainKillPoints) + 지킴 + 살림 × healWeight. */
    public double killPoints = 60, captainKillPoints = 600, healWeight = 1.5;
    /** 지킴: 몸으로 받아 낸 피해의 몫 (방패로 막은 피해는 그대로 셈) · 마을 습격에서 종 곁 (bellRadius 칸) 에 머문 1초마다. */
    public double tankWeight = 0.5, bellPerSecond = 2, bellRadius = 10;
    /** 조금이라도 싸운 사람은 적어도 평균 몫의 이만큼. */
    public double minShareOfAverage = 0.10;
    /** 1 · 2 · 3위가 받는 습격 전리품 상자 수. */
    public int[] chests = {2, 1, 1};
    /** 습격 전리품 상자에서 나오는 것의 몫 (%): 중급 뽑기권 · 보석 둘 (흔한 · 고운) · 그 장 보스 재료 · 강화 보호권 · 고급 뽑기권. */
    public double chestMidTicket = 40, chestGems = 30, chestBossMaterial = 20, chestGuard = 8, chestHighTicket = 2;
    /** 습격에서 「마을」 로 보는 반지름 (마을 기준 자리에서 칸): 지키는 사람 · [합류] 로 오는 곳. 들판 기습은 이 1.5배 밖에서만. */
    public double townRadius = 80;
    /** 다른 습격 (바닐라 약탈자 습격) 이 이 시간 (분) 안에 있었으면 미룸. */
    public int otherRaidMinutes = 30;

    private static AmbushConfig cur;

    public static Path path() {
        return FMLPaths.CONFIGDIR.get().resolve("rtshop").resolve("ambush.json");
    }

    public static synchronized AmbushConfig get() {
        if (cur == null) cur = load();
        return cur;
    }

    public static synchronized void reload() {
        cur = load();
    }

    public static synchronized void setForTest(AmbushConfig c) {
        cur = c;
    }

    public static AmbushConfig fresh() {
        return new AmbushConfig();
    }

    /** 장 (1 ~ 5) 의 값. */
    public static double at(double[] a, int chapter) {
        if (a == null || a.length == 0) return 1;
        return a[Math.max(0, Math.min(a.length - 1, chapter - 1))];
    }

    private static AmbushConfig load() {
        AmbushConfig c = new AmbushConfig();
        Path p = path();
        try {
            if (Files.exists(p)) {
                JsonObject o = JsonParser.parseString(Files.readString(p, StandardCharsets.UTF_8)).getAsJsonObject();
                c.read(o);
            }
            Files.createDirectories(p.getParent());
            Files.writeString(p, new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create().toJson(c.write()), StandardCharsets.UTF_8);
        } catch (Exception e) {
            RtShop.LOGGER.warn("[rtshop] ambush.json 을 읽지 못해 기본값을 씁니다: {}", e.toString());
        }
        return c;
    }

    private static double num(JsonObject o, String k, double d) {
        try {
            return o.has(k) ? o.get(k).getAsDouble() : d;
        } catch (Exception e) {
            return d;
        }
    }

    private static double[] arr(JsonObject o, String k, double[] d) {
        if (!o.has(k) || !o.get(k).isJsonArray()) return d;
        JsonArray a = o.getAsJsonArray(k);
        if (a.size() == 0) return d;
        double[] out = new double[a.size()];
        try {
            for (int i = 0; i < a.size(); i++) out[i] = a.get(i).getAsDouble();
        } catch (Exception e) {
            return d;
        }
        return out;
    }

    void read(JsonObject o) {
        if (o.has("enabled")) enabled = o.get("enabled").getAsBoolean();
        minMinutes = Math.max(1, num(o, "minMinutes", minMinutes));
        maxMinutes = Math.max(minMinutes, num(o, "maxMinutes", maxMinutes));
        townChance = Math.max(0, Math.min(1, num(o, "townChance", townChance)));
        minPlayers = (int) Math.max(1, num(o, "minPlayers", minPlayers));
        timeLimitSeconds = (int) Math.max(60, num(o, "timeLimitSeconds", timeLimitSeconds));
        townWarnSeconds = (int) Math.max(5, num(o, "townWarnSeconds", townWarnSeconds));
        fieldWarnSeconds = (int) Math.max(1, num(o, "fieldWarnSeconds", fieldWarnSeconds));
        poolPerPlayer = (long) Math.max(0, num(o, "poolPerPlayer", poolPerPlayer));
        chapterMul = arr(o, "chapterMul", chapterMul);
        captainHp = arr(o, "captainHp", captainHp);
        captainHpPerExtra = Math.max(0, num(o, "captainHpPerExtra", captainHpPerExtra));
        mobHealthMul = arr(o, "mobHealthMul", mobHealthMul);
        mobDamageMul = arr(o, "mobDamageMul", mobDamageMul);
        killPoints = Math.max(0, num(o, "killPoints", killPoints));
        captainKillPoints = Math.max(0, num(o, "captainKillPoints", captainKillPoints));
        healWeight = Math.max(0, num(o, "healWeight", healWeight));
        tankWeight = Math.max(0, num(o, "tankWeight", tankWeight));
        bellPerSecond = Math.max(0, num(o, "bellPerSecond", bellPerSecond));
        bellRadius = Math.max(1, num(o, "bellRadius", bellRadius));
        minShareOfAverage = Math.max(0, Math.min(1, num(o, "minShareOfAverage", minShareOfAverage)));
        double[] ch = arr(o, "chests", new double[]{chests[0], chests[1], chests[2]});
        chests = new int[ch.length];
        for (int i = 0; i < ch.length; i++) chests[i] = (int) Math.max(0, ch[i]);
        if (o.has("chest") && o.get("chest").isJsonObject()) {
            JsonObject c = o.getAsJsonObject("chest");
            chestMidTicket = Math.max(0, num(c, "midTicket", chestMidTicket));
            chestGems = Math.max(0, num(c, "gems", chestGems));
            chestBossMaterial = Math.max(0, num(c, "bossMaterial", chestBossMaterial));
            chestGuard = Math.max(0, num(c, "guard", chestGuard));
            chestHighTicket = Math.max(0, num(c, "highTicket", chestHighTicket));
        }
        otherRaidMinutes = (int) Math.max(0, num(o, "otherRaidMinutes", otherRaidMinutes));
        townRadius = Math.max(16, num(o, "townRadius", townRadius));
    }

    private static JsonArray ja(double[] a) {
        JsonArray out = new JsonArray();
        for (double v : a) out.add(v);
        return out;
    }

    JsonObject write() {
        JsonObject o = new JsonObject();
        o.addProperty("_help", "기습 습격 (4.5.0). 다음 습격까지 minMinutes ~ maxMinutes 분 사이 무작위 (서버에 사람이 있는 동안만 셈) · townChance = 마을 습격의 몫 "
                + "(나머지는 들판 기습). 세 파 (약탈자 → 변명자 · 약탈자 → 잿빛 무리 대장 + 호위), 첫 파부터 timeLimitSeconds 안에 대장을 쓰러뜨리면 막음. "
                + "판돈 = poolPerPlayer × 함께 싸운 사람 수 × chapterMul (1장 ~ 종장) — 기여도 (피해 + 처치 × killPoints (대장 captainKillPoints) + 지킴 + 살림 × healWeight) 대로 나눔, "
                + "조금이라도 싸운 사람은 평균 몫의 minShareOfAverage 이상. chests = 1 · 2 · 3위의 습격 전리품 상자 수. captainHp = 대장 체력 (한 사람 기준, 한 명마다 +captainHpPerExtra). "
                + "mobHealthMul · mobDamageMul = 일반 몹의 장마다 배율 (1 = 그대로). townRadius = 습격에서 마을로 보는 반지름 (칸). /rtshop ambush start [town|field] (OP) 로 바로 열고, /rtshop ambush optout 으로 내 곁 들판 기습을 끔.");
        o.addProperty("enabled", enabled);
        o.addProperty("minMinutes", minMinutes);
        o.addProperty("maxMinutes", maxMinutes);
        o.addProperty("townChance", townChance);
        o.addProperty("minPlayers", minPlayers);
        o.addProperty("timeLimitSeconds", timeLimitSeconds);
        o.addProperty("townWarnSeconds", townWarnSeconds);
        o.addProperty("fieldWarnSeconds", fieldWarnSeconds);
        o.addProperty("poolPerPlayer", poolPerPlayer);
        o.add("chapterMul", ja(chapterMul));
        o.add("captainHp", ja(captainHp));
        o.addProperty("captainHpPerExtra", captainHpPerExtra);
        o.add("mobHealthMul", ja(mobHealthMul));
        o.add("mobDamageMul", ja(mobDamageMul));
        o.addProperty("killPoints", killPoints);
        o.addProperty("captainKillPoints", captainKillPoints);
        o.addProperty("healWeight", healWeight);
        o.addProperty("tankWeight", tankWeight);
        o.addProperty("bellPerSecond", bellPerSecond);
        o.addProperty("bellRadius", bellRadius);
        o.addProperty("minShareOfAverage", minShareOfAverage);
        JsonArray ch = new JsonArray();
        for (int v : chests) ch.add(v);
        o.add("chests", ch);
        JsonObject c = new JsonObject();
        c.addProperty("midTicket", chestMidTicket);
        c.addProperty("gems", chestGems);
        c.addProperty("bossMaterial", chestBossMaterial);
        c.addProperty("guard", chestGuard);
        c.addProperty("highTicket", chestHighTicket);
        o.add("chest", c);
        o.addProperty("otherRaidMinutes", otherRaidMinutes);
        o.addProperty("townRadius", townRadius);
        return o;
    }

    /** 점검용: JSON 으로 쓰고 다시 읽은 것. */
    public static AmbushConfig roundTripForTest(AmbushConfig c) {
        AmbushConfig back = new AmbushConfig();
        back.read(JsonParser.parseString(c.write().toString()).getAsJsonObject());
        return back;
    }
}
