package com.rtshop.test;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.authlib.GameProfile;
import com.rtshop.item.ModItems;
import com.rtshop.quest.QuestData;
import com.rtshop.quest.QuestDef;
import com.rtshop.quest.QuestManager;
import com.rtshop.story.CompanionEntity;
import com.rtshop.story.Companions;
import com.rtshop.story.Readables;
import com.rtshop.story.StoryText;
import com.rtshop.story.WindowFigure;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.common.util.FakePlayerFactory;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 4.5.0 자체 점검 — 5단계 이야기 (사용자 12-10 13:21 「추천대로」: 숨은 사연 「가 · 지워진 마을의 아이」, 서장 · 1장을 주인공 중심으로 다시 씀).
 * 이야기 자료 (합쳐진 퀘스트 · 줄기 번호 · 기억 고르기 대답 · 영어판), 이름 자리표 {name}, 진행도 옮기기 (story_v13), 나무 패 · 원장의 편지,
 * 호위 · 구출 (목적지에 닿기 · 쓰러지면 · 너무 떨어지면), 숙소 창 앞의 시든 사람. 화면 쪽 (틀린 대답 · 이어지는 장면) 은 ClientSelfTest2.
 */
final class Test450 {
    private Test450() {
    }

    static final List<String> MERGED = List.of("story_1_05", "story_1_09", "story_1_12", "story_1_15", "story_1_22", "story_1_32", "story_1_38");

    static void run(MinecraftServer server, ServerLevel level) {
        SelfTest.section("4.5.0 (12-10: story stage 5 — the prologue and chapter 1 rewritten around the hero: Nico · Lea · the lodging window · escorts · a name written again)");
        data();
        FakePlayer p = fresh(level, "t450_hero");
        try {
            names(p);
            migration(p);
            items(p);
            escort(level, p);
            window(server, level, p);
        } finally {
            WindowFigure.clearForTest(p);
            QuestManager.reset(p);
            p.getInventory().clearContent();
        }
    }

    private static FakePlayer fresh(ServerLevel level, String name) {
        UUID id = UUID.nameUUIDFromBytes(("rtshop:" + name).getBytes(StandardCharsets.UTF_8));
        FakePlayer p = FakePlayerFactory.get(level, new GameProfile(id, name));
        p.getInventory().clearContent();
        QuestManager.reset(p);
        return p;
    }

    // ------------------------------------------------------------------ 이야기 자료

    private static void data() {
        Map<String, QuestDef> qs = QuestManager.loaded().quests;
        List<String> still = new ArrayList<>();
        for (String id : MERGED) if (qs.containsKey(id)) still.add(id);
        List<String> badReq = new ArrayList<>();
        Map<String, List<Integer>> chains = new TreeMap<>();
        Map<String, Integer> totals = new HashMap<>();
        Pattern num = Pattern.compile("^(.*) \\((\\d+)/(\\d+)\\)$");
        int ch01 = 0;
        for (QuestDef q : qs.values()) {
            for (String r : q.requires) if (!qs.containsKey(r)) badReq.add(q.id + "→" + r);
            if (!q.id.startsWith("story_0_") && !q.id.startsWith("story_1_")) continue;
            ch01++;
            Matcher m = num.matcher(q.chain == null ? "" : q.chain);
            if (!m.matches()) {
                badReq.add(q.id + " chain '" + q.chain + "'");
                continue;
            }
            chains.computeIfAbsent(m.group(1), k -> new ArrayList<>()).add(Integer.parseInt(m.group(2)));
            totals.merge(m.group(1), Integer.parseInt(m.group(3)), Math::max);
        }
        StringBuilder chainInfo = new StringBuilder();
        boolean numbered = true;
        for (Map.Entry<String, List<Integer>> e : chains.entrySet()) {
            List<Integer> got = new ArrayList<>(e.getValue());
            got.sort(Integer::compare);
            int n = totals.get(e.getKey());
            boolean ok = got.size() == n;
            for (int i = 0; ok && i < n; i++) ok = got.get(i) == i + 1;
            numbered &= ok;
            chainInfo.append(e.getKey()).append(' ').append(got.size()).append('/').append(n).append(ok ? "" : " ✗").append(" · ");
        }
        QuestDef nico = qs.get("story_1_23a");
        SelfTest.check("4.5.0 the rewritten prologue · chapter 1 is in place: the merged quests are gone (their goals live on in the quests before them), "
                        + "'Write His Name Down' sits after 'What Was It Called', every chain is numbered 1..n without gaps and every 'requires' points at a real quest",
                still.isEmpty() && badReq.isEmpty() && numbered && ch01 == 38 && nico != null && nico.requires.contains("story_1_23")
                        && "1장 잿불의 서약 (33/33)".equals(qs.get("story_1_42") == null ? "" : qs.get("story_1_42").chain),
                "left " + still + " · bad " + badReq + " · " + chainInfo + "quests " + ch01);

        // 기억 고르기: 대답 줄의 선택지마다 맞는 것이 하나 이상, 틀린 것 (✗) 에는 상대의 말 (⇒이름: 말) 이 붙는다
        int replies = 0, wrong = 0;
        List<String> bad = new ArrayList<>();
        for (QuestDef q : qs.values()) {
            for (QuestDef.Objective ob : q.objectives) {
                if (ob.lines == null) continue;
                for (JsonElement e : ob.lines) {
                    if (!e.isJsonPrimitive()) continue;
                    String s = e.getAsString();
                    if (!s.startsWith("▷")) continue;
                    replies++;
                    int right = 0;
                    for (String opt : s.substring(1).trim().split(" ‖ ")) {
                        opt = opt.trim();
                        if (!opt.startsWith("✗")) {
                            right++;
                            if (opt.contains("⇒")) bad.add(q.id + ": right answer with a reaction");
                            continue;
                        }
                        wrong++;
                        int at = opt.indexOf("⇒");
                        String says = at < 0 ? "" : opt.substring(at + 1);
                        if (at < 2 || says.indexOf(": ") <= 0) bad.add(q.id + ": " + opt);
                    }
                    if (right == 0) bad.add(q.id + ": no right answer in " + s);
                }
            }
        }
        JsonArray quiz = null;
        if (nico != null) for (QuestDef.Objective ob : nico.objectives) if (ob.lines != null) quiz = ob.lines;
        int nicoWrong = 0;
        if (quiz != null) for (JsonElement e : quiz) if (e.isJsonPrimitive() && e.getAsString().startsWith("▷")) nicoWrong += e.getAsString().split("✗", -1).length - 1;
        SelfTest.check("4.5.0 memory choices are well formed: every reply line keeps at least one true answer, and every false one (✗) carries the reaction "
                        + "that is spoken before asking again (Nico's three questions offer 6 false memories)",
                bad.isEmpty() && nicoWrong == 6 && wrong >= 6, replies + " reply lines · " + wrong + " false · Nico " + nicoWrong + " · " + bad);

        // 영어판: 서장 · 1장의 모든 글 (대사 · 장면 · 대답 · 동행의 말) 과 니코 · 레아의 인사
        List<String> missing = new ArrayList<>();
        for (QuestDef q : qs.values()) {
            if (!q.id.startsWith("story_0_") && !q.id.startsWith("story_1_")) continue;
            englishOf(q.toJson(), q.id, missing);
        }
        for (String npc : List.of("nico", "lea")) {
            QuestManager.NpcDef n = QuestManager.loaded().npcs.get(npc);
            if (n == null) missing.add("npc " + npc);
            else {
                if (!StoryText.hasEnglish(n.name)) missing.add(n.name);
                if (!StoryText.hasEnglish(n.greeting)) missing.add(n.greeting);
            }
        }
        SelfTest.check("4.5.0 the English story table covers every line of the rewritten prologue and chapter 1 (and Nico's and Lea's greetings)",
                missing.isEmpty(), missing.size() + " missing " + (missing.size() > 4 ? missing.subList(0, 4) : missing));

        // 호위 퀘스트: 동행은 갇힌 사람을 찾은 흔적 (companion.after) 뒤에 나타나고, 마지막 목표가 데리고 나오기
        StringBuilder esc = new StringBuilder();
        boolean escorts = true;
        for (String id : List.of("story_1_10", "story_1_17")) {
            QuestDef q = qs.get(id);
            boolean ok = q != null && q.companion != null && !q.objectives.isEmpty() && q.objectives.get(q.objectives.size() - 1).type == QuestDef.Type.ESCORT;
            String after = ok && q.companion.has("after") ? q.companion.get("after").getAsString() : "";
            boolean found = false;
            if (ok) for (QuestDef.Objective ob : q.objectives) if (ob.type == QuestDef.Type.INSPECT && ob.target.equals(after)) found = true;
            escorts &= ok && found;
            esc.append(id).append(ok ? " escort " + q.objectives.get(q.objectives.size() - 1).target : " ✗").append(" after ").append(after).append(found ? "" : " ✗").append(" · ");
        }
        SelfTest.check("4.5.0 the two rescues (Felix from the igloo, Lea from the fortress) end with an escort goal, and the one to escort appears only after "
                + "the trace where they are found", escorts, esc);
    }

    /** 한국어가 섞인 모든 글이 영어 표에 있는가 (자리표 {name} 은 그대로 둔 채로 찾는다). */
    private static void englishOf(JsonElement e, String where, List<String> missing) {
        if (e == null) return;
        if (e.isJsonObject()) {
            for (Map.Entry<String, JsonElement> en : e.getAsJsonObject().entrySet()) {
                String k = en.getKey();
                if (k.startsWith("_") || k.equals("id") || k.equals("requires") || k.equals("flags") || k.equals("giver") || k.equals("turnIn")
                        || k.equals("target") || k.equals("item") || k.equals("npc") || k.equals("at") || k.equals("after") || k.equals("use")) continue;
                englishOf(en.getValue(), where, missing);
            }
        } else if (e.isJsonArray()) {
            for (JsonElement x : e.getAsJsonArray()) englishOf(x, where, missing);
        } else if (e.isJsonPrimitive() && e.getAsJsonPrimitive().isString()) {
            String s = e.getAsString();
            boolean hangul = false;
            for (int i = 0; i < s.length() && !hangul; i++) hangul = s.charAt(i) >= 0xAC00 && s.charAt(i) <= 0xD7A3;
            if (hangul && !StoryText.hasEnglish(s)) missing.add(where + ": " + (s.length() > 30 ? s.substring(0, 30) + "…" : s));
        }
    }

    // ------------------------------------------------------------------ {name}

    private static void names(FakePlayer p) {
        String me = p.getGameProfile().getName();
        String ko = StoryText.t(p, "{name}! 밥은 먹었어? 나는 두 번 먹었어.");
        QuestDef q = QuestManager.loaded().quests.get("story_0_01");
        JsonObject scene = q == null || q.sceneAccept == null ? null : StoryText.json(p, q.sceneAccept).getAsJsonObject();
        String deck = scene != null && scene.has("then") ? scene.getAsJsonObject("then").get("text").getAsString() : "";
        StoryText.setLang(p, "en_us");
        String en = StoryText.t(p, "{name}! 밥은 먹었어? 나는 두 번 먹었어.");
        JsonObject sceneEn = q == null || q.sceneAccept == null ? null : StoryText.json(p, q.sceneAccept).getAsJsonObject();
        String deckEn = sceneEn != null && sceneEn.has("then") ? sceneEn.getAsJsonObject("then").get("text").getAsString() : "";
        StoryText.setLang(p, "");
        String plain = StoryText.t(p, "기록관 이사벨");
        SelfTest.check("4.5.0 {name} in story text becomes the player's own name, in Korean and in English (Nico's greeting, the deck scene of 'The Eye of the Storm' "
                        + "chained after the prologue title), and text without it is left alone",
                ko.equals(me + "! 밥은 먹었어? 나는 두 번 먹었어.") && en.equals(me + "! Have you eaten? I've eaten twice.")
                        && deck.contains("\"" + me + "! 저기 봐") && !deck.contains("{name}") && deckEn.contains("\"" + me + "! Look") && deckEn.contains("Nico")
                        && plain.equals("기록관 이사벨"),
                ko + " | " + en + " | " + (deck.length() > 60 ? deck.substring(0, 60) : deck));
        Map<String, String> who = new HashMap<>();
        for (String[] l : com.rtshop.npc.NpcLooks.speakerLooks(p, List.of("니코: 밥 먹었어?", "레아: …또 너야.", "장로 에르윈: 수업 전에 하나 묻지.", "기록관 이사벨: 첫째.")))
            who.put(l[0], l[1]);
        SelfTest.check("4.5.0 short speaker names in story lines find their person's look (\"니코: …\" → Nico, \"레아: …\" → Lea, \"장로 에르윈: …\" → the Elder), "
                        + "full names still first",
                "nico".equals(who.get("니코")) && "lea".equals(who.get("레아")) && "erwin".equals(who.get("장로 에르윈")) && "isabel".equals(who.get("기록관 이사벨")), who);
    }

    // ------------------------------------------------------------------ 진행도 옮기기 (story_v13)

    private static void migration(FakePlayer p) {
        Item token = ModItems.WOODEN_TOKEN.get(), letter = ModItems.MATRON_LETTER.get();
        // 가: 옛 1장 한가운데 — 이글루 퀘스트를 하던 중 (목표 셋), 합쳐진 「찢긴 지도」 도 받아 둔 사람
        QuestManager.reset(p);
        p.getInventory().clearContent();
        QuestData.Progress pr = QuestManager.progressOf(p);
        for (String id : List.of("story_0_01", "story_0_02", "story_0_02b", "story_0_03", "story_1_01", "story_1_02", "story_1_03", "story_1_04", "story_1_05",
                "story_1_06", "story_1_07", "story_1_08", "story_1_09")) pr.completed.add(id);
        pr.active.put("story_1_10", new int[]{1, 1, 0});
        pr.active.put("story_1_12", new int[]{0});
        boolean did = QuestManager.migrateStory13(p), again = QuestManager.migrateStory13(p);
        int[] igloo = pr.active.get("story_1_10");
        boolean merged = !pr.active.containsKey("story_1_12");
        boolean grown = igloo != null && igloo.length == 4 && igloo[0] == 1 && igloo[1] == 1 && igloo[2] == 0 && igloo[3] == 0;
        boolean notYet = !pr.completed.contains("story_1_23a");
        int tokens = countOf(p, token), letters = countOf(p, letter);
        SelfTest.check("4.5.0 moving an old save onto the rewritten story (once): a merged quest in hand is put down, a quest that only gained goals keeps its "
                        + "progress (the igloo now ends with walking Felix out), the wooden token and the Matron's letter are handed over, and nothing is skipped ahead",
                did && !again && merged && grown && notYet && tokens == 1 && letters == 1 && QuestManager.hasFlag(p, "story_v13"),
                did + "/" + again + " · merged " + merged + " · igloo " + java.util.Arrays.toString(igloo) + " · token " + tokens + " letter " + letters);

        // 나: 앞자리가 바뀐 퀘스트 (요새의 해독제 → 레아 구출) 는 처음부터, 나무 패를 이미 가진 사람에게 둘째를 주지 않음
        QuestManager.reset(p);
        p.getInventory().clearContent();
        p.getInventory().add(new ItemStack(token));
        pr = QuestManager.progressOf(p);
        for (String id : List.of("story_0_01", "story_0_02", "story_0_02b", "story_0_03")) pr.completed.add(id);
        pr.active.put("story_1_17", new int[]{1, 5, 0});
        QuestManager.migrateStory13(p);
        int[] fort = pr.active.get("story_1_17");
        boolean restarted = fort != null && fort.length == 4 && fort[0] == 0 && fort[1] == 0 && fort[2] == 0 && fort[3] == 0;
        int tokens2 = countOf(p, token), letters2 = countOf(p, letter);
        // 다: 「이름을 적어 주세요」 를 이미 지나온 사람 (뒤의 퀘스트를 받았거나 1장을 끝낸 사람) 은 끝낸 것으로 — 그 장면의 표식도 함께
        QuestManager.reset(p);
        pr = QuestManager.progressOf(p);
        pr.completed.add("story_1_23");
        pr.active.put("story_1_24", new int[]{0});
        QuestManager.migrateStory13(p);
        boolean past = pr.completed.contains("story_1_23a") && QuestManager.hasFlag(p, "ch1_nico_named");
        QuestManager.reset(p);
        pr = QuestManager.progressOf(p);
        pr.completed.add("story_1_23");
        QuestManager.migrateStory13(p);
        boolean waits = !pr.completed.contains("story_1_23a") && !pr.active.containsKey("story_1_23a");
        SelfTest.check("4.5.0 a quest whose first goals changed starts over (Lea's rescue in the fortress), the token is not given twice, and 'Write His Name Down' "
                        + "counts as done only for those already past it (others meet it next)",
                restarted && tokens2 == 1 && letters2 == 0 && past && waits,
                java.util.Arrays.toString(fort) + " · token " + tokens2 + " letter " + letters2 + " · past " + past + " · waits " + waits);
        QuestManager.reset(p);
        p.getInventory().clearContent();
    }

    private static int countOf(FakePlayer p, Item item) {
        int n = 0;
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
            ItemStack st = p.getInventory().getItem(i);
            if (st.is(item)) n += st.getCount();
        }
        return n;
    }

    // ------------------------------------------------------------------ 나무 패 · 원장의 편지

    private static void items(FakePlayer p) {
        QuestManager.reset(p);
        String me = p.getGameProfile().getName();
        JsonObject before = Readables.build(p, "rtshop:matron_letter");
        int pagesBefore = before == null ? -1 : before.getAsJsonArray("pages").size();
        String emptyText = before == null ? "" : before.getAsJsonArray("pages").get(0).getAsJsonObject().get("text").getAsString();
        QuestManager.forceComplete(p, "story_1_04");
        JsonObject one = Readables.build(p, "rtshop:matron_letter");
        QuestManager.setFlag(p, "ch1_letter_boat", true);
        JsonObject two = Readables.build(p, "rtshop:matron_letter");
        JsonObject shown = two == null ? null : StoryText.json(p, two).getAsJsonObject();
        String first = shown == null ? "" : shown.getAsJsonArray("pages").get(0).getAsJsonObject().get("text").getAsString();
        String reply = shown == null || shown.getAsJsonArray("pages").size() < 2 ? "" : shown.getAsJsonArray("pages").get(1).getAsJsonObject().get("by").getAsString();
        JsonObject tok = Readables.build(p, "rtshop:wooden_token");
        SelfTest.check("4.5.0 the Matron's letter reads nothing before dinner at the restaurant, then her first letter (addressed to Nico and to you, by name), "
                        + "then the line you added to Nico's reply; the wooden token reads its fishhook-and-wave page",
                pagesBefore == 1 && emptyText.contains("아직") && one != null && one.getAsJsonArray("pages").size() == 1 && two != null
                        && two.getAsJsonArray("pages").size() == 2 && first.startsWith("니코, 그리고 " + me + "에게.") && reply.equals(me)
                        && tok != null && tok.getAsJsonArray("pages").size() >= 1 && Readables.has("rtshop:wooden_token"),
                pagesBefore + " → " + (one == null ? -1 : one.getAsJsonArray("pages").size()) + " → " + (two == null ? -1 : two.getAsJsonArray("pages").size())
                        + " · " + (first.length() > 24 ? first.substring(0, 24) : first) + " · by " + reply);
        QuestManager.reset(p);
    }

    // ------------------------------------------------------------------ 호위 · 구출

    private static void escort(ServerLevel level, FakePlayer p) {
        QuestManager.reset(p);
        QuestManager.NpcDef n = new QuestManager.NpcDef();
        n.id = "t450_wren";
        n.name = "Wren";
        QuestManager.loaded().npcs.put(n.id, n);
        QuestDef q = QuestDef.parse(JsonParser.parseString("{\"id\":\"t450_escort\",\"giver\":\"quest_guide\",\"objectives\":["
                + "{\"type\":\"INSPECT\",\"target\":\"t450_cell\"},{\"type\":\"ESCORT\",\"target\":\"far:20\",\"text\":\"Wren — out (20)\"}],"
                + "\"companion\":{\"npc\":\"t450_wren\",\"style\":\"none\",\"after\":\"t450_cell\",\"lines\":{\"arrive\":[\"Go.\"],\"lost\":[\"Lost.\"],\"low\":[\"Ow.\"]}},"
                + "\"reward\":{\"gold\":1}}").getAsJsonObject());
        QuestManager.loaded().quests.put(q.id, q);
        double x0 = p.getX(), y0 = p.getY(), z0 = p.getZ();
        List<CompanionEntity> made = new ArrayList<>();
        try {
            boolean took = QuestManager.accept(p, q.id, "quest_guide");
            QuestDef back = QuestDef.parse(q.toJson());
            boolean saved = back != null && back.objectives.get(1).type == QuestDef.Type.ESCORT && back.objectives.get(1).target.equals("far:20");
            Companions.updateForTest(p);
            boolean waitsForCell = Companions.of(p, q.id) == null;
            int[] pg = QuestManager.progressOf(p, q.id);
            if (pg != null) pg[0] = 1;   // 갇힌 자리를 찾았다
            Companions.updateForTest(p);
            CompanionEntity c = Companions.of(p, q.id);
            if (c != null) made.add(c);
            boolean escorting = c != null && c.escortForTest();
            int arrived0 = Companions.escortsArrivedForTest;
            QuestManager.checkVisits(p);
            boolean notYet = pg != null && pg[1] == 0;
            boolean reached = false;
            if (c != null) {
                c.setNoGravity(true);
                p.moveTo(x0 + 24, y0, z0, 0, 0);
                c.moveTo(x0 + 23, y0, z0, 0, 0);
                QuestManager.checkVisits(p);
                reached = pg[1] == 1 && Companions.escortsArrivedForTest == arrived0 + 1 && !c.escortForTest();
            }
            SelfTest.check("4.5.0 escort: the one to rescue appears only after their trace is found, walks with you (no teleporting to your side), and the goal "
                            + "is met once they are far enough out, still standing and still beside you",
                    took && saved && waitsForCell && escorting && notYet && reached,
                    took + "/" + saved + "/" + waitsForCell + "/" + escorting + "/" + notYet + "/" + reached);

            // 쓰러지면: 처음 자리로 돌아가고 (호위 목표는 그대로), 다시 그 자리에 가면 또 나타난다
            QuestManager.abandon(p, q.id);
            if (c != null && !c.isRemoved()) c.discard();
            QuestManager.reset(p);
            p.moveTo(x0, y0, z0, 0, 0);
            QuestManager.accept(p, q.id, "quest_guide");
            int[] pg2 = QuestManager.progressOf(p, q.id);
            if (pg2 != null) pg2[0] = 1;
            Companions.updateForTest(p);
            CompanionEntity c2 = Companions.of(p, q.id);
            if (c2 != null) made.add(c2);
            int failed0 = Companions.escortsFailedForTest;
            if (c2 != null) c2.hurt(level.damageSources().generic(), 10000F);
            boolean fellBack = c2 != null && c2.isRemoved() && Companions.of(p, q.id) == null && Companions.escortsFailedForTest == failed0 + 1
                    && pg2 != null && pg2[1] == 0;
            Companions.updateForTest(p);
            CompanionEntity c3 = Companions.of(p, q.id);
            if (c3 != null) made.add(c3);
            boolean again = c3 != null && c3 != c2 && c3.escortForTest();
            // 너무 멀리 떨어지면 (48칸): 역시 처음 자리로
            boolean leftBehind = false;
            if (c3 != null) {
                c3.setNoGravity(true);
                p.moveTo(x0 + 60, y0, z0, 0, 0);
                int failed1 = Companions.escortsFailedForTest;
                for (int i = 0; i < 45 && !c3.isRemoved(); i++) {
                    c3.tickCount++;
                    c3.tick();
                }
                leftBehind = c3.isRemoved() && Companions.escortsFailedForTest == failed1 + 1 && pg2 != null && pg2[1] == 0;
            }
            SelfTest.check("4.5.0 escort: if the one you lead falls, or you run more than 48 blocks ahead, they go back to where you found them "
                            + "(no penalty, the goal stays open) and appear again when you return",
                    fellBack && again && leftBehind, fellBack + "/" + again + "/" + leftBehind);

            // 마을까지 데려가기: 목적지 "town" 은 마을 안
            com.rtshop.rules.TownSpawn.Arrival town = com.rtshop.rules.TownSpawn.townPoint(level.getServer());
            if (town != null && town.level() == level) {
                p.moveTo(town.x(), town.y(), town.z(), 0, 0);
                boolean inTown = QuestManager.atStructure(p, "town");
                p.moveTo(town.x() + 5000, town.y(), town.z(), 0, 0);
                boolean outside = !QuestManager.atStructure(p, "town");
                SelfTest.check("4.5.0 a story place can be 'town' (Nico in the corner of the restaurant, escorts that end in town)", inTown && outside,
                        inTown + "/" + outside);
            }
        } finally {
            for (CompanionEntity c : made) if (!c.isRemoved()) c.discard();
            QuestManager.abandon(p, q.id);
            QuestManager.loaded().quests.remove(q.id);
            QuestManager.loaded().npcs.remove(n.id);
            p.moveTo(x0, y0, z0, 0, 0);
            QuestManager.reset(p);
        }
    }

    // ------------------------------------------------------------------ 숙소 창 앞의 시든 사람

    private static void window(MinecraftServer server, ServerLevel level, FakePlayer p) {
        QuestManager.reset(p);
        WindowFigure.clearForTest(p);
        long time0 = level.getDayTime();
        double x0 = p.getX(), y0 = p.getY(), z0 = p.getZ();
        BlockPos spawn = level.getSharedSpawnPos();
        // 시험 자리: 멀리 높은 곳에 33×33 돌 바닥 (모습이 12 ~ 16칸 떨어진 땅 위에 서므로)
        int X = -30000 - 15 * 256, Z = -26000 - 512, Y = 300;
        List<BlockPos> floor = new ArrayList<>();
        try {
            for (int cx = (X - 17) >> 4; cx <= (X + 17) >> 4; cx++) for (int cz = (Z - 17) >> 4; cz <= (Z + 17) >> 4; cz++) level.getChunk(cx, cz);
            for (int dx = -16; dx <= 16; dx++) {
                for (int dz = -16; dz <= 16; dz++) {
                    BlockPos b = new BlockPos(X + dx, Y, Z + dz);
                    level.setBlock(b, Blocks.STONE.defaultBlockState(), 2);
                    floor.add(b);
                }
            }
            level.setDayTime(18000);
            p.moveTo(spawn.getX() + 0.5, spawn.getY() + 1, spawn.getZ() + 0.5, 0, 0);
            boolean town = com.rtshop.rules.TownSpawn.inTown(p);
            boolean notBefore = !WindowFigure.eligibleForTest(p);
            QuestManager.forceComplete(p, "story_1_06");
            boolean night = Math.floorMod(level.getDayTime(), 24000L) == 18000;
            boolean eligible = WindowFigure.eligibleForTest(p);
            QuestManager.setFlag(p, WindowFigure.REST_FLAG, true);
            boolean rested = !WindowFigure.eligibleForTest(p);
            QuestManager.setFlag(p, WindowFigure.REST_FLAG, false);

            p.moveTo(X + 0.5, Y + 1, Z + 0.5, 0, 0);
            int shown0 = WindowFigure.shownForTest, hummed0 = WindowFigure.hummedForTest, gone0 = WindowFigure.vanishedForTest;
            boolean showed = WindowFigure.show(p);
            Entity e = WindowFigure.liveForTest(p);
            double d = e == null ? -1 : Math.sqrt(e.distanceToSqr(p.getX(), e.getY(), p.getZ()));
            boolean looks = e instanceof ArmorStand s && s.getTags().contains(WindowFigure.TAG) && s.isInvisible() && s.isInvulnerable() && s.isNoGravity()
                    && s.getItemBySlot(EquipmentSlot.HEAD).is(Items.ZOMBIE_HEAD) && s.getItemBySlot(EquipmentSlot.CHEST).is(Items.LEATHER_CHESTPLATE)
                    && d >= 11.5 && d <= 16.8;
            p.moveTo(spawn.getX() + 0.5, spawn.getY() + 1, spawn.getZ() + 0.5, 0, 0);
            boolean onceANight = !WindowFigure.eligibleForTest(p);
            p.moveTo(X + 0.5, Y + 1, Z + 0.5, 0, 0);
            WindowFigure.tickForTest(p);
            boolean farQuiet = WindowFigure.hummedForTest == hummed0 && WindowFigure.liveForTest(p) == e;
            boolean hummed = false, vanished = false;
            if (e != null) {
                p.moveTo(e.getX() + 3, Y + 1, e.getZ(), 0, 0);
                WindowFigure.tickForTest(p);
                hummed = WindowFigure.hummedForTest == hummed0 + 1;
                for (int i = 0; i < 60 && WindowFigure.liveForTest(p) != null; i++) WindowFigure.tickForTest(p);
                vanished = e.isRemoved() && WindowFigure.liveForTest(p) == null && WindowFigure.vanishedForTest == gone0 + 1;
            }
            SelfTest.check("4.5.0 the withered figure at the window: only after 'I Don't Know' (story_1_06), at night, in town, once a night and never after it is "
                            + "laid to rest; it stands 12-16 blocks away (an invisible stand with a withered head and faded leather), and when you come near "
                            + "it lets the wordless tune slip and scatters",
                    notBefore && night && (eligible || !town) && rested && showed && looks && onceANight && farQuiet && hummed && vanished
                            && WindowFigure.shownForTest == shown0 + 1,
                    "town " + town + " · before " + notBefore + " · night " + night + " · eligible " + eligible + " · rest " + rested + " · shown " + showed
                            + " · looks " + looks + " (" + String.format("%.1f", d) + ") · once " + onceANight + " · quiet " + farQuiet + " · hum " + hummed
                            + " · gone " + vanished);

            // 90초가 지나면 · 날이 밝으면: 조용히 사라진다 (가락 없이)
            WindowFigure.clearForTest(p);
            p.moveTo(X + 0.5, Y + 1, Z + 0.5, 0, 0);
            WindowFigure.show(p);
            Entity late = WindowFigure.liveForTest(p);
            WindowFigure.ageForTest(p, 90 * 20 + 1);
            WindowFigure.tickForTest(p);
            boolean timedOut = late != null && late.isRemoved() && WindowFigure.liveForTest(p) == null;
            WindowFigure.clearForTest(p);
            WindowFigure.show(p);
            Entity dawn = WindowFigure.liveForTest(p);
            level.setDayTime(1000);
            WindowFigure.tickForTest(p);
            boolean morning = dawn != null && dawn.isRemoved() && WindowFigure.liveForTest(p) == null;
            SelfTest.check("4.5.0 the figure leaves quietly after 90 seconds or at daybreak", timedOut && morning && WindowFigure.hummedForTest == hummed0 + 1,
                    timedOut + "/" + morning);
        } finally {
            WindowFigure.clearForTest(p);
            level.setDayTime(time0);
            for (BlockPos b : floor) level.setBlock(b, Blocks.AIR.defaultBlockState(), 2);
            p.moveTo(x0, y0, z0, 0, 0);
        }
    }
}
