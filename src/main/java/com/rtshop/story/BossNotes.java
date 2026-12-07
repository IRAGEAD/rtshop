package com.rtshop.story;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.rtshop.RtShop;
import com.rtshop.quest.QuestDef;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.fml.loading.FMLPaths;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 3.95.0 (FB-1, 메모 25 "보스에 대한 힌트가 지금보다 더 필요 — 퀘스트를 주는 npc 가 보스에 대해 좀 더 말해줄 필요성"): 이야기 보스의 공략 메모.
 * 이야기 글과 따로 두어 이야기를 다시 써도 남는다. config/rtshop/boss_notes.json (엔티티 ID → {ko, en}), 기본값은 rtshop_defaults/boss_notes.json.
 * 그 보스를 잡는 퀘스트의 대화 끝에 「공략」 쪽으로, 의뢰서에 한 칸으로 보인다 (QuestView.note).
 */
public final class BossNotes {
    private BossNotes() {
    }

    /** 엔티티 ID → {한국어, 영어}. */
    private static volatile Map<String, String[]> notes = null;

    public static Path path() {
        return FMLPaths.CONFIGDIR.get().resolve("rtshop").resolve("boss_notes.json");
    }

    private static JsonObject bundled() {
        try (InputStream in = BossNotes.class.getResourceAsStream("/rtshop_defaults/boss_notes.json")) {
            if (in != null) return JsonParser.parseString(new String(in.readAllBytes(), StandardCharsets.UTF_8)).getAsJsonObject();
        } catch (Exception e) {
            RtShop.LOGGER.warn("[rtshop] 기본 보스 공략 메모를 읽지 못했습니다: {}", e.toString());
        }
        return new JsonObject();
    }

    /** 다시 읽는다 (/rtshop reload). 파일이 없으면 기본값을 깔고, 판이 오르면 새 보스만 더한다 (고친 메모는 그대로). */
    public static synchronized void reload() {
        Map<String, String[]> out = new LinkedHashMap<>();
        JsonObject def = bundled();
        try {
            Path p = path();
            JsonObject o;
            if (Files.exists(p)) {
                o = JsonParser.parseString(Files.readString(p, StandardCharsets.UTF_8)).getAsJsonObject();
                int ver = o.has("version") ? o.get("version").getAsInt() : 0;
                int dv = def.has("version") ? def.get("version").getAsInt() : 0;
                if (ver < dv && def.has("notes")) {
                    JsonObject on = o.has("notes") && o.get("notes").isJsonObject() ? o.getAsJsonObject("notes") : new JsonObject();
                    for (Map.Entry<String, JsonElement> e : def.getAsJsonObject("notes").entrySet()) {
                        if (!on.has(e.getKey())) on.add(e.getKey(), e.getValue().deepCopy());
                    }
                    o.add("notes", on);
                    o.addProperty("version", dv);
                    Files.writeString(p, new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create().toJson(o), StandardCharsets.UTF_8);
                }
            } else {
                o = def;
                Files.createDirectories(p.getParent());
                Files.writeString(p, new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create().toJson(def), StandardCharsets.UTF_8);
            }
            if (o.has("notes") && o.get("notes").isJsonObject()) {
                for (Map.Entry<String, JsonElement> e : o.getAsJsonObject("notes").entrySet()) {
                    if (!e.getValue().isJsonObject()) continue;
                    JsonObject n = e.getValue().getAsJsonObject();
                    String ko = n.has("ko") ? n.get("ko").getAsString().trim() : "";
                    String en = n.has("en") ? n.get("en").getAsString().trim() : ko;
                    if (!ko.isEmpty()) out.put(e.getKey().trim(), new String[]{ko, en.isEmpty() ? ko : en});
                }
            }
        } catch (Exception e) {
            RtShop.LOGGER.warn("[rtshop] boss_notes.json 을 읽지 못했습니다 (기본값을 씁니다): {}", e.toString());
            if (def.has("notes")) {
                for (Map.Entry<String, JsonElement> en : def.getAsJsonObject("notes").entrySet()) {
                    JsonObject n = en.getValue().getAsJsonObject();
                    out.put(en.getKey(), new String[]{n.get("ko").getAsString(), n.get("en").getAsString()});
                }
            }
        }
        notes = out;
    }

    public static Map<String, String[]> all() {
        if (notes == null) reload();
        return notes;
    }

    /** 이 퀘스트가 잡게 하는 보스의 공략 메모 (그 사람의 이야기 언어로), 없으면 "". */
    public static String forQuest(ServerPlayer p, QuestDef q) {
        if (q == null) return "";
        try {
            Map<String, String[]> m = all();
            for (QuestDef.Objective ob : q.objectives) {
                if (ob.type != QuestDef.Type.KILL || ob.target == null) continue;
                String[] n = m.get(ob.target);
                if (n != null) return p == null ? n[0] : StoryText.pick(p, n[0], n[1]);
            }
        } catch (Throwable t) {
            RtShop.LOGGER.debug("[rtshop] boss note", t);
        }
        return "";
    }
}
