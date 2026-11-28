package com.rtshop.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.rtshop.net.QuestHudPacket;
import com.rtshop.quest.QuestManager;
import net.minecraft.network.chat.Component;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 3.85 (사용자 11-29 M-5 "퀘스트 위치가 맵에 뜨도록"): 퀘스트 HUD 가 가리키는 자리(돌아갈 NPC · 말을 걸 사람 · 찾아갈 곳 · 나타난 흔적,
 * 그리고 다음 퀘스트를 주는 사람)를 지도 모드(Diorama)의 「퀘스트」 폴더에 웨이포인트로 넣는다. 퀘스트가 끝나거나 자리가 바뀌면 함께 바뀐다.
 * client.json 의 questMapMarks=false 면 넣지 않는다 (이미 넣은 것은 뺀다). Diorama 가 없으면 아무 일도 하지 않는다.
 */
public final class QuestMapMarks {
    private QuestMapMarks() {
    }

    /** 지금 지도에 넣어 둔 퀘스트 표시: id ("quest:<퀘스트>" · "quest:next") → 이름 · 자리. 바뀐 것만 다시 보낸다. */
    private static final Map<String, String> MARKED = new HashMap<>();
    /** 점검용: 지금 있어야 할 표시 수 · 마지막에 새로 보낸 수 · 뺀 수 · 폴더. */
    public static volatile int lastMarksForTest, lastSentForTest, lastGoneForTest;
    public static volatile String lastFolderForTest = "";
    /** 퀘스트 표시의 색 (금빛). */
    public static final int COLOR = 0xF2C14E;

    public static String folder() {
        return Component.translatable("rtshop.mapmark.quest_folder").getString();
    }

    public static synchronized void update(List<QuestHudPacket.Entry> list) {
        String folder = folder();
        MapMarkClient.questFolder = folder;
        JsonArray marks = new JsonArray();
        Map<String, String> now = new HashMap<>();
        if (ClientConfig.get().questMapMarks) {
            for (QuestHudPacket.Entry e : list) {
                String id = e.id();
                if (id == null || id.equals(QuestManager.ATTEND_ID) || id.equals(QuestManager.BOUNTY_ID)) continue;   // 퀘스트가 아닌 알림
                String[] w = e.where() == null ? new String[0] : e.where().split(";");
                if (w.length < 4) continue;
                boolean next = id.startsWith(QuestManager.NEXT_ID);
                String key = next ? "quest:next" : "quest:" + id;
                if (now.containsKey(key)) continue;
                String title = e.title() == null ? "" : e.title();
                String name = next ? Component.translatable("rtshop.mapmark.quest_next", title).getString() : title;
                if (name.length() > 48) name = name.substring(0, 48);
                try {
                    int x = (int) Math.floor(Double.parseDouble(w[1])), y = (int) Math.floor(Double.parseDouble(w[2])), z = (int) Math.floor(Double.parseDouble(w[3]));
                    String sig = name + "|" + w[0] + "|" + x + "|" + y + "|" + z;
                    now.put(key, sig);
                    if (sig.equals(MARKED.get(key))) continue;   // 이미 넣은 그대로
                    JsonObject m = new JsonObject();
                    m.addProperty("id", key);
                    m.addProperty("name", name);
                    m.addProperty("dim", w[0]);
                    m.addProperty("x", x);
                    m.addProperty("y", y);
                    m.addProperty("z", z);
                    m.addProperty("color", COLOR);
                    marks.add(m);
                } catch (NumberFormatException ignored) {
                }
            }
        }
        JsonArray gone = new JsonArray();
        for (String old : MARKED.keySet()) if (!now.containsKey(old)) gone.add(old);
        MARKED.clear();
        MARKED.putAll(now);
        lastMarksForTest = now.size();
        lastSentForTest = marks.size();
        lastGoneForTest = gone.size();
        lastFolderForTest = folder;
        if (marks.isEmpty() && gone.isEmpty()) return;
        JsonObject o = new JsonObject();
        o.addProperty("folder", folder);
        o.addProperty("force", true);   // 퀘스트 표시는 플레이어가 지웠어도 그 자리가 바뀌거나 다시 들어오면 다시 넣는다
        o.add("marks", marks);
        o.add("gone", gone);
        MapMarkClient.queue(o);
    }

    /** 세계를 나갔다: 다음에 들어올 때 처음부터 (지도 모드의 기록은 세계마다 따로). */
    public static synchronized void reset() {
        MARKED.clear();
    }
}
