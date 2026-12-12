package com.rtshop.test;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.rtshop.npc.NpcLooks;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.decoration.ArmorStand;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * 4.9.3 자체 점검 — 12-12 아침 「새로운 이름들은 기존의 이름들과 겹치지 않게 새롭게 정해주고, 창 밖의 사람 모습은 새로 추천해줘」 ·
 * 「레아의 이름도 리아와 너무 겹치는 느낌이 있어서 변경해줘」:
 * 레아 → 힐데 · 할아버지 게르트 → 지크문트 · 원장 마르타 → 바바라 (식료품 상인 마르타는 그대로) · 어머니 아라 → 나래 · 첫 이름 너울 → 도담 · 물마루 곶 → 물보라 곶.
 * 창 앞의 사람 = 새 시안 3 「안개처럼 바랜」 (12-12 09:35 사용자), 마을 창밖에 서는 모습 (WindowFigure 의 갑옷 거치대) 에도 같은 모습.
 */
final class Test493 {
    private Test493() {
    }

    private static final Pattern OLD_KO = Pattern.compile("레아|게르트|너울|물마루|(?<![가-힣])아라");
    private static final Pattern OLD_EN = Pattern.compile("\\b(Lea|Gert|Ara|Neoul|Mulmaru)\\b");

    static void run(MinecraftServer server, ServerLevel level) {
        SelfTest.section("4.9.3 (12-12 morning: new names that don't echo old ones — Hilde, Siegmund, Barbara, Narae, Dodam, Mulbora Cape — and the window person's new look)");
        ServerPlayer p = server.getPlayerList().getPlayers().isEmpty() ? null : server.getPlayerList().getPlayers().get(0);
        names();
        english();
        nameplate(level);
        figure(level, p);
    }

    private static void names() {
        List<String> story = strings("/rtshop_defaults/quests/story.json"), talk = strings("/rtshop_defaults/dialogue.json"), books = strings("/rtshop_defaults/readables.json");
        List<String> oldStory = matching(story, OLD_KO), oldTalk = matching(talk, OLD_KO), oldBooks = matching(books, OLD_KO);
        String all = String.join("\n", story) + String.join("\n", talk) + String.join("\n", books);
        boolean npc = story.contains("조사대원 힐데") && !story.contains("조사대원 레아");
        boolean cape = all.contains("물보라 곶") && all.contains("끝 집 나래의 아이") && all.contains("이 아이의 이름은 도담입니다") && all.contains("수도회 전령 기사 지크문트");
        boolean meaning = all.contains("곶의 말로 탈 없이 잘 자라라는 뜻이래요") && all.contains("곶의 말로 바위에 부서지는 파도 물방울이래요")
                && !all.contains("먼바다의 큰 물결") && !all.contains("파도 꼭대기");
        boolean matron = books.contains("바바라") && !books.contains("마르타") && talk.stream().anyMatch(s -> s.contains("마르타 씨네 빵"));   // 식료품 상인 마르타는 그대로
        SelfTest.check("4.9.3 the new names are everywhere in the story, talk and books (Hilde, Siegmund, Narae, Dodam, Mulbora Cape) and none of the old ones is left; "
                        + "the matron's letters are signed Barbara while the food merchant Martha keeps her name; Dodam and Mulbora are explained in the cape's tongue",
                oldStory.isEmpty() && oldTalk.isEmpty() && oldBooks.isEmpty() && npc && cape && meaning && matron,
                "old " + oldStory.size() + "/" + oldTalk.size() + "/" + oldBooks.size() + (oldStory.isEmpty() ? "" : " e.g. " + clip(oldStory.get(0)))
                        + (oldTalk.isEmpty() ? "" : " e.g. " + clip(oldTalk.get(0))) + " npc " + npc + " cape " + cape + " meaning " + meaning + " matron " + matron);
    }

    private static void english() {
        com.google.gson.JsonObject en;
        try (InputStream in = Test493.class.getResourceAsStream("/rtshop_defaults/story_lang/en_us.json")) {
            en = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
        } catch (Exception ex) {
            SelfTest.check("4.9.3 English names", false, ex.toString());
            return;
        }
        List<String> story = strings("/rtshop_defaults/quests/story.json");
        story.addAll(strings("/rtshop_defaults/readables.json"));
        int missing = 0, stale = 0;
        String staleEx = "", missEx = "";
        for (String ko : story) {
            if (ko.chars().noneMatch(c -> c >= 0xAC00 && c <= 0xD7A3)) continue;
            JsonElement e = en.get(ko);
            if (e == null || !e.isJsonPrimitive()) {
                if (missing++ == 0) missEx = clip(ko);
                continue;
            }
            if (OLD_EN.matcher(e.getAsString()).find() && stale++ == 0) staleEx = clip(e.getAsString());
        }
        String npc = en.has("조사대원 힐데") ? en.get("조사대원 힐데").getAsString() : "";
        SelfTest.check("4.9.3 every story and book line still has its English, in which the new names are used (Hilde, Siegmund, Narae, Dodam, Mulbora) and no old one",
                missing == 0 && stale == 0 && npc.contains("Hilde") && en.has("바바라") && "Barbara".equals(en.get("바바라").getAsString()),
                "missing " + missing + " " + missEx + " · old names " + stale + " " + staleEx + " · npc " + npc);
    }

    private static void nameplate(ServerLevel level) {
        ArmorStand a = EntityType.ARMOR_STAND.create(level), b = EntityType.ARMOR_STAND.create(level);
        if (a == null || b == null) {
            SelfTest.check("4.9.3 old nameplates", false, "no stand");
            return;
        }
        a.addTag(com.rtshop.quest.QuestManager.QUEST_TAG_PREFIX + "lea");
        a.setCustomName(Component.literal("조사대원 레아"));
        b.addTag(com.rtshop.quest.QuestManager.QUEST_TAG_PREFIX + "lea");
        b.setCustomName(Component.literal("우리 서버의 레아"));   // 서버 주인이 직접 붙인 이름은 그대로
        com.rtshop.shop.NpcNames.refresh(a);
        com.rtshop.shop.NpcNames.refresh(b);
        String na = a.getCustomName() == null ? "" : a.getCustomName().getString(), nb = b.getCustomName() == null ? "" : b.getCustomName().getString();
        SelfTest.check("4.9.3 a story NPC already standing in a world with the old default name is renamed (조사대원 레아 → 조사대원 힐데), a name the owner gave by hand is kept",
                "조사대원 힐데".equals(na) && "우리 서버의 레아".equals(nb), na + " / " + nb);
    }

    private static void figure(ServerLevel level, ServerPlayer p) {
        int q = NpcLooks.quadsOf("window_mother");
        ArmorStand s = EntityType.ARMOR_STAND.create(level);
        String look = "";
        if (s != null) {
            s.addTag(com.rtshop.story.WindowFigure.TAG);
            look = NpcLooks.lookFor(p, s);   // 창밖의 사람은 사람에 따라 달라지지 않는다 (p 가 없어도 됨)
        }
        SelfTest.check("4.9.3 the window person wears the new look (window 3 'faded like mist'), and the figure that stands outside the lodging window at night "
                        + "is shown in that same look (it used to be a zombie head on a leather suit)",
                q > 60 && q < 400 && q != 142 && q != 248 && "window_mother".equals(com.rtshop.story.WindowFigure.PERSON) && "window_mother".equals(look),
                "quads " + q + " · figure look " + look);
    }

    private static List<String> strings(String path) {
        List<String> out = new ArrayList<>();
        try (InputStream in = Test493.class.getResourceAsStream(path)) {
            if (in != null) walk(JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)), out, null);
        } catch (Exception ignored) {
        }
        return out;
    }

    private static void walk(JsonElement e, List<String> out, String key) {
        if (e == null || e.isJsonNull()) return;
        if (e.isJsonPrimitive()) {
            if (e.getAsJsonPrimitive().isString() && !"en".equals(key)) out.add(e.getAsString());
        } else if (e.isJsonArray()) {
            for (JsonElement x : e.getAsJsonArray()) walk(x, out, key);
        } else {
            for (var en : e.getAsJsonObject().entrySet()) if (!en.getKey().startsWith("_")) walk(en.getValue(), out, en.getKey());
        }
    }

    private static List<String> matching(List<String> l, Pattern p) {
        List<String> out = new ArrayList<>();
        for (String s : l) if (p.matcher(s).find()) out.add(s);
        return out;
    }

    private static String clip(String s) {
        String t = s.replace('\n', ' ');
        return t.length() > 70 ? t.substring(0, 70) + "…" : t;
    }
}
