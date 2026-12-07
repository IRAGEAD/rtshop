package com.rtshop.story;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.rtshop.RtShop;
import net.minecraftforge.fml.loading.FMLPaths;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/** 이야기 시스템 설정 (config/rtshop/story_systems.json): 용 소환식, 룬 제단 잠금. */
public final class StorySystems {
    private StorySystems() {
    }

    /** 허공의 용은 처음부터 잠들어 있고, 출구 받침대의 의식으로 불러낸다. */
    public static boolean dragonRite = true;
    /** 이 표식이 있는 사람만 룬 제단(별빛 수정 구체)을 쓸 수 있다. "" = 누구나. */
    public static String altarLockFlag = "story_ch1_done";
    /**
     * 3.95.0 (FB-1, 사용자 12-07 「보고 · 다음 의뢰만 어디서나」): "report" = 목표를 채운 퀘스트의 보고 · 앞 퀘스트에 이어지는 다음 의뢰를 어디서나
     * (마을의 다른 사람에게 말을 거는 목표는 찾아가서), "off" = 예전처럼 찾아가서.
     */
    public static String remoteTalk = "report";
    /** 3.95.0 (FB-1): remoteTalk 의 기본값 (사용자가 고른 「보고 · 다음 의뢰만 어디서나」). */
    public static final String REMOTE_DEFAULT = "report";

    /** remoteTalk 값 다듬기: "off" 만 끔, 그 밖은 모두 기본값. */
    public static String normRemote(String s) {
        return s != null && "off".equalsIgnoreCase(s.trim()) ? "off" : REMOTE_DEFAULT;
    }
    private static boolean loaded;

    public static Path path() {
        return FMLPaths.CONFIGDIR.get().resolve("rtshop").resolve("story_systems.json");
    }

    public static synchronized void load() {
        loaded = true;
        try {
            Path p = path();
            if (Files.exists(p)) {
                JsonObject o = JsonParser.parseString(Files.readString(p, StandardCharsets.UTF_8)).getAsJsonObject();
                if (o.has("dragonRite")) dragonRite = o.get("dragonRite").getAsBoolean();
                if (o.has("altarLockFlag")) altarLockFlag = o.get("altarLockFlag").getAsString().trim();
                if (o.has("remoteTalk")) remoteTalk = normRemote(o.get("remoteTalk").getAsString());
                if (!o.has("remoteTalk")) {   // 3.95.0: 새 칸을 파일에 적는다
                    o.addProperty("remoteTalk", remoteTalk);
                    o.addProperty("_remoteTalk", "3.95.0: report = 보고와 다음 의뢰를 어디서나 (목표를 채우면 조용할 때 대화가 열림) · off = 찾아가서 보고");
                    if (!o.has("version")) o.addProperty("version", 2);
                    Files.writeString(p, new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create().toJson(o), StandardCharsets.UTF_8);
                }
                // 3.34: 룬 제단은 1장을 끝내면 열린다. 예전 기본값(비어 있음)으로 만들어진 파일은 한 번 새 기본값으로 올린다 (그 뒤로는 고친 대로 둔다)
                if (!o.has("version")) {
                    if (altarLockFlag.isEmpty()) altarLockFlag = "story_ch1_done";
                    o.addProperty("altarLockFlag", altarLockFlag);
                    o.addProperty("version", 2);
                    Files.writeString(p, new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create().toJson(o), StandardCharsets.UTF_8);
                }
            } else {
                JsonObject o = new JsonObject();
                o.addProperty("_help", "이야기 시스템 설정. dragonRite: true 면 허공(엔드)의 용이 처음부터 잠들어 있고, 출구 받침대 네 모서리에 수정을 놓는 의식으로 불러낸다 "
                        + "(파티마다 다시 부를 수 있다). altarLockFlag: 이 표식을 가진 사람만 룬 제단(별빛 수정 구체)을 쓸 수 있다. 비우면 누구나. 고친 뒤 /rtshop reload.");
                o.addProperty("dragonRite", dragonRite);
                o.addProperty("altarLockFlag", altarLockFlag);
                o.addProperty("remoteTalk", remoteTalk);
                o.addProperty("_remoteTalk", "3.95.0: report = 보고와 다음 의뢰를 어디서나 (목표를 채우면 조용할 때 대화가 열림) · off = 찾아가서 보고");
                o.addProperty("version", 2);
                Files.createDirectories(p.getParent());
                Files.writeString(p, new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create().toJson(o), StandardCharsets.UTF_8);
            }
        } catch (Exception e) {
            RtShop.LOGGER.warn("[rtshop] story_systems.json 을 읽지 못했습니다: {}", e.getMessage());
        }
    }

    public static void ensure() {
        if (!loaded) load();
    }
}
