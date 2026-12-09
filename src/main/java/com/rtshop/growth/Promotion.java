package com.rtshop.growth;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.rtshop.job.JobConfig;
import com.rtshop.job.Jobs;
import com.rtshop.net.ShopNet;
import com.rtshop.net.StoryPacket;
import com.rtshop.quest.QuestDef;
import com.rtshop.quest.QuestManager;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * 4.2.0 전직 (사용자 12-08 「다 · 두 번 (2장 · 4장 뒤) + 2차에서 갈래를 둘 중 하나」 · 12-09 0시 답: 이름 「나 · 서양 판타지 결」 · 능력 「이 짜임대로 · 보통」 ·
 * 보상 「1차 3점 + 체력 2 / 2차 5점 + 체력 2 · 피해 5%」 · 의뢰 「보통」 · 화면 「가 · 두 장의 카드」 · 블레이드 시련 방 「옛 수련장」 · 다른 넷은 「4.3.0 에 제 시련과 함께」).
 * <p>
 * 전직 단계는 퀘스트 표식으로 센다 (따로 저장하지 않음): {@code promo:<직업>:1} · {@code promo:<직업>:2a|2b}. 의뢰는 quests/promotions.json —
 * 1차 {@code promo_<직업>_1} (직업 안내인), 2차 {@code promo_<직업>_2a|2b} (전직 화면의 카드 [이 길로] 로만 받음). 의뢰의 마지막 목표 = 시련 표식
 * {@code promo_trial_<직업>_<단계>} (TrialRoom 이 이기면 줌). 이름 · 능력 글은 언어 파일 rtshop.promo.*.
 */
public final class Promotion {
    private Promotion() {
    }

    public static final String[] COMBAT = {"swordsman", "warrior", "tank", "archer", "mage"};
    /** 4.2.0 에 시련 방이 있는 직업 (나머지는 4.3.0 — 고른 답 K 「기다림」). */
    public static final Set<String> READY = Set.of("swordsman", "warrior", "tank", "archer", "mage");   // 4.3.0: 다섯 모두
    /** 전직 보상 (고른 답): 1차 = 스킬 포인트 3 + 최대 체력 2, 2차 = 포인트 5 + 최대 체력 2 · 그 직업 무기 피해 +5% (직업마다, 영구). */
    public static final int[] POINTS = {0, 3, 5};
    public static final double HP_EACH = 2.0, WEAPON_AT_2 = 0.05;
    /** 소드마스터 「일섬」 치명 피해 +25% (보통). 연쇄 치명은 PromoAbilities. */
    public static final double SWORD_MASTER_CRIT = 0.25;
    /** 4.3.0 갈래 수치 (보통). */
    public static final double RANGER_SAVE = 0.15, SENTINEL_REFLECT = 0.15, ARCHMAGE_POWER = 0.20, ARCHMAGE_SLOW = 0.10, SAGE_MANA = 0.20, SAGE_FAST = 0.15;

    public static boolean combat(String job) {
        for (String j : COMBAT) if (j.equals(job)) return true;
        return false;
    }

    public static String flag(String job, String stage) {
        return "promo:" + job + ":" + stage;
    }

    public static String trialFlag(String job, int stage) {
        return "promo_trial_" + job + "_" + stage;
    }

    public static String questId(String job, String stage) {
        return "promo_" + job + "_" + stage;
    }

    /** 0 = 전직 전, 1 = 1차, 2 = 2차 (갈래는 branch). */
    public static int stage(ServerPlayer p, String job) {
        if (p == null || job == null || job.isEmpty()) return 0;
        if (QuestManager.hasFlag(p, flag(job, "2a")) || QuestManager.hasFlag(p, flag(job, "2b"))) return 2;
        return QuestManager.hasFlag(p, flag(job, "1")) ? 1 : 0;
    }

    /** 2차 갈래: "a" · "b" (2차를 끝냈거나 그 의뢰를 받은 갈래), 없으면 "". */
    public static String branch(ServerPlayer p, String job) {
        if (QuestManager.hasFlag(p, flag(job, "2a")) || QuestManager.hasFlag(p, "promo_branch:" + job + ":a")) return "a";
        if (QuestManager.hasFlag(p, flag(job, "2b")) || QuestManager.hasFlag(p, "promo_branch:" + job + ":b")) return "b";
        return "";
    }

    /** 이름의 언어 키 (단계 0 이면 null — 직업의 원래 이름). */
    public static String titleKey(String job, int stage, String branch) {
        if (stage <= 0) return null;
        return "rtshop.promo." + job + "." + (stage == 1 ? "1" : "2" + (branch.isEmpty() ? "a" : branch));
    }

    /** 전직 이름 (한국어 원문 — StoryText 로 그 사람의 언어로, 영어는 story_lang build.py 의 EXTRA). 언어 파일 rtshop.promo.<직업>.<단계> 와 같은 이름. */
    public static final java.util.Map<String, String> NAMES = java.util.Map.ofEntries(
            java.util.Map.entry("swordsman.1", "블레이드"), java.util.Map.entry("swordsman.2a", "소드마스터"), java.util.Map.entry("swordsman.2b", "듀얼리스트"),
            java.util.Map.entry("warrior.1", "파이터"), java.util.Map.entry("warrior.2a", "버서커"), java.util.Map.entry("warrior.2b", "디스트로이어"),
            java.util.Map.entry("tank.1", "가디언"), java.util.Map.entry("tank.2a", "팔라딘"), java.util.Map.entry("tank.2b", "센티넬"),
            java.util.Map.entry("archer.1", "헌터"), java.util.Map.entry("archer.2a", "스나이퍼"), java.util.Map.entry("archer.2b", "레인저"),
            java.util.Map.entry("mage.1", "소서러"), java.util.Map.entry("mage.2a", "아크메이지"), java.util.Map.entry("mage.2b", "세이지"));

    /** 4.2.1: 화면에 쓰는 직업 이름 — 전직했으면 「블레이드 (검사)」, 아니면 원래 이름 그대로 (직업 화면 · 가방의 직업 딱지 · 스킬 트리). */
    public static String displayName(ServerPlayer p, String job, String base) {
        if (p == null || job == null) return base;
        if (!combat(job)) return LifeMastery.displayName(p, job, base);   // 4.3.1: 생활 직업 Lv 30 = 「장인 농부」
        int s = stage(p, job);
        if (s <= 0) return base;
        String br = branch(p, job);
        String ko = NAMES.get(job + "." + (s == 1 ? "1" : "2" + (br.isEmpty() ? "a" : br)));
        if (ko == null) return base;
        return com.rtshop.story.StoryText.t(p, ko) + " (" + base + ")";
    }

    /** 이 사람의 그 직업 이름 (전직했으면 전직 이름). */
    public static Component title(ServerPlayer p, String job) {
        String key = titleKey(job, stage(p, job), branch(p, job));
        if (key != null) return Component.translatable(key);
        JobConfig.JobDef d = JobConfig.get().jobs.get(job);
        return Component.literal(d == null ? job : com.rtshop.story.StoryText.t(p, d.name));
    }

    /** 이 사람의 지금 전투 직업이 소드마스터인가 등 (단계 · 갈래). */
    public static boolean is(ServerPlayer p, String job, int stage, String branch) {
        if (p == null || p instanceof FakePlayer && !fakeForTest) return false;
        String now = Jobs.entry(p).combat;
        if (!job.equals(now)) return false;
        int s = stage(p, job);
        if (s < stage) return false;
        return branch == null || branch.isEmpty() || branch.equals(branch(p, job));
    }

    /** 4.3.0: 지금 전투 직업의 전직 「tank.2b」 꼴 (없으면 "") — 클라이언트가 아는 몫 (센티넬은 막는 동안 느려지지 않음). */
    public static String currentKey(ServerPlayer p) {
        String job = Jobs.entry(p).combat;
        if (job == null || job.isEmpty() || !combat(job)) return "";
        int s = stage(p, job);
        if (s <= 0) return "";
        String br = branch(p, job);
        return job + "." + (s == 1 ? "1" : "2" + (br.isEmpty() ? "a" : br));
    }

    private static final java.util.Map<java.util.UUID, String> SENT = new java.util.HashMap<>();

    /** 능력치를 다시 매길 때 (Jobs.applyAttributes) 전직 열쇠가 바뀌었으면 알려 준다. */
    public static void syncIfChanged(ServerPlayer p) {
        if (p instanceof FakePlayer || p.connection == null) return;
        String k = currentKey(p);
        if (k.equals(SENT.get(p.getUUID()))) return;
        SENT.put(p.getUUID(), k);
        Growth.sync(p);
    }

    /** 점검용: 가짜 플레이어도 전직 능력을 받는다. */
    public static boolean fakeForTest;

    /**
     * Jobs.stat 에 더하는 전직 수치 — 지금 전투 직업의 것만: 1차 · 2차 최대 체력 +2 씩, 2차 직업 무기 피해 +5%, 소드마스터 치명 피해 +25%.
     * (체력 · 무기 피해는 고른 보상 「영구 능력치」 — 그 직업일 때 든다.)
     */
    public static double bonus(ServerPlayer p, String key, String combat) {
        if (combat == null || combat.isEmpty() || !combat(combat)) return 0;
        int s = stage(p, combat);
        if (s <= 0) return 0;
        double v = 0;
        if ("maxHealth".equals(key)) v += HP_EACH * s;
        if ("jobWeaponDamage".equals(key) && s >= 2) v += WEAPON_AT_2;
        if ("critDamage".equals(key) && s >= 2 && "swordsman".equals(combat) && "a".equals(branch(p, combat))) v += SWORD_MASTER_CRIT;
        // 4.3.0 (plan_promotion_1208.md 8절 「보통」): 스나이퍼 거리 보너스 2배 · 레인저 화살 아끼기 +15% · 센티넬 방패 반사 5% → 20% ·
        // 아크메이지 주문 위력 +20% · 재사용 +10% / 세이지 최대 마나 +20% · 재사용 −15%
        if (s >= 2) {
            String br = branch(p, combat);
            if ("archer".equals(combat) && "a".equals(br) && "distanceBonus".equals(key)) {
                JobConfig.JobDef d = JobConfig.get().jobs.get("archer");
                v += d == null ? 0.15 : d.param("distanceBonus", 0.15);
            }
            if ("archer".equals(combat) && "b".equals(br) && "arrowSave".equals(key)) v += RANGER_SAVE;
            if ("tank".equals(combat) && "b".equals(br) && "shieldReflect".equals(key)) v += SENTINEL_REFLECT;
            if ("mage".equals(combat) && "a".equals(br) && "spellPower".equals(key)) v += ARCHMAGE_POWER;
            if ("mage".equals(combat) && "b".equals(br) && "maxMana".equals(key)) v += SAGE_MANA;
            if ("mage".equals(combat) && "spellCooldown".equals(key)) v += "a".equals(br) ? -ARCHMAGE_SLOW : SAGE_FAST;
        }
        return v;
    }

    // ------------------------------------------------------------------ 의뢰 · 화면

    /** 퀘스트를 끝냈다 (QuestManager.turnIn 끝): 전직 의뢰면 포인트를 주고 능력치를 고친 뒤 축하 화면. */
    public static void questDone(ServerPlayer p, QuestDef q) {
        if (q == null || !q.id.startsWith("promo_")) return;
        String rest = q.id.substring("promo_".length());
        int us = rest.lastIndexOf('_');
        if (us <= 0) return;
        String job = rest.substring(0, us), st = rest.substring(us + 1);
        int stage = st.startsWith("2") ? 2 : 1;
        GrowthData d = GrowthData.get(p.server);
        d.of(p.getUUID()).points += POINTS[stage];
        d.setDirty();
        Jobs.applyAttributes(p);
        Growth.sync(p);
        send(p, view(p, job, true));
        com.rtshop.notice.Notice.send(p, Component.translatable("rtshop.promo.done", title(p, job), POINTS[stage]).withStyle(net.minecraft.ChatFormatting.GOLD), false);
        if (stage == 1) PromoBooks.give(p, job);   // 4.3.1: 1차 전직 = RPG 시리즈 주문서 하나
    }

    /** 시련 재료 (들어갈 때 하나를 가져감): 1차 = 2장 보스 재료, 2차 = 4장 보스 재료. 그 모드가 없으면 대신 다이아몬드 블록 · 네더라이트 주괴. */
    public static final String[] MATERIAL_1 = {"block_factorys_bosses:knight_sword", "block_factorys_bosses:sandworm_gauntlet", "mowziesmobs:ice_crystal",
            "block_factorys_bosses:ice_gauntlet", "block_factorys_bosses:dragon_bone"};
    public static final String[] MATERIAL_2 = {"cataclysm:monstrous_horn", "cataclysm:ancient_metal_block", "cataclysm:witherite_block",
            "cataclysm:gauntlet_of_guard", "cataclysm:cursium_ingot"};
    public static final String FALLBACK_1 = "minecraft:diamond_block", FALLBACK_2 = "minecraft:netherite_ingot";

    /** 그 단계의 시련 재료로 쓰이는 아이템 ID 들 (이 게임에 있는 것만, 하나도 없으면 대신 쓰는 것). */
    public static List<String> materials(int stage) {
        List<String> out = new ArrayList<>();
        for (String id : stage >= 2 ? MATERIAL_2 : MATERIAL_1) {
            if (ForgeRegistries.ITEMS.containsKey(new net.minecraft.resources.ResourceLocation(id))) out.add(id);
        }
        if (out.isEmpty()) out.add(stage >= 2 ? FALLBACK_2 : FALLBACK_1);
        return out;
    }

    /** 가방에서 그 단계의 시련 재료 칸 (없으면 −1). */
    public static int materialSlot(ServerPlayer p, int stage) {
        List<String> ids = materials(stage);
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
            ItemStack s = p.getInventory().getItem(i);
            if (s.isEmpty()) continue;
            net.minecraft.resources.ResourceLocation rl = ForgeRegistries.ITEMS.getKey(s.getItem());
            if (rl != null && ids.contains(rl.toString())) return i;
        }
        return -1;
    }

    /** 지금 시련을 볼 차례인 단계 (그 의뢰를 받았고 시련 말고 다른 목표를 모두 채움), 없으면 0. */
    public static int trialDue(ServerPlayer p, String job) {
        for (String st : new String[]{"1", "2a", "2b"}) {
            String id = questId(job, st);
            if (!QuestManager.isActive(p, id)) continue;
            QuestDef q = QuestManager.loaded().quests.get(id);
            int[] pg = QuestManager.progressOf(p, id);
            if (q == null || pg == null) continue;
            int stage = st.startsWith("2") ? 2 : 1;
            boolean rest = true;
            for (int i = 0; i < q.objectives.size() && i < pg.length; i++) {
                QuestDef.Objective ob = q.objectives.get(i);
                if (ob.type == QuestDef.Type.FLAG && ob.target.equals(trialFlag(job, stage))) continue;
                rest &= pg[i] >= ob.count;
            }
            if (rest && !QuestManager.hasFlag(p, trialFlag(job, stage))) return stage;
        }
        return 0;
    }

    /** 전직 화면의 자료: 지금 전투 직업 (focus 가 있으면 그 직업)의 단계 · 카드들. */
    public static JsonObject view(ServerPlayer p, String focus, boolean ceremony) {
        String job = focus != null && combat(focus) ? focus : Jobs.entry(p).combat;
        JsonObject o = new JsonObject();
        o.addProperty("job", job == null ? "" : job);
        o.addProperty("ceremony", ceremony);
        if (job == null || job.isEmpty() || !combat(job)) {
            o.addProperty("none", true);
            return o;
        }
        JobConfig.JobDef d = JobConfig.get().jobs.get(job);
        int s = stage(p, job);
        String br = branch(p, job);
        o.addProperty("jobName", d == null ? job : com.rtshop.story.StoryText.t(p, d.name));
        o.addProperty("stage", s);
        o.addProperty("branch", br);
        o.addProperty("ready", READY.contains(job));
        o.addProperty("ch2", com.rtshop.story.StoryGates.chapterDone(p, 2));
        o.addProperty("ch4", com.rtshop.story.StoryGates.chapterDone(p, 4));
        o.addProperty("atNpc", Jobs.nearNpc(p) || trialAnywhereForTest);
        o.addProperty("current", job.equals(Jobs.entry(p).combat));
        int due = trialDue(p, job);
        o.addProperty("trialDue", due);
        o.addProperty("hasMaterial", due > 0 && materialSlot(p, due) >= 0);
        JsonArray cards = new JsonArray();
        if (s == 0 || (ceremony && s == 1)) {
            cards.add(card(p, job, "1"));
        } else if (s == 1 && br.isEmpty()) {
            cards.add(card(p, job, "2a"));
            cards.add(card(p, job, "2b"));
        } else {
            cards.add(card(p, job, s >= 2 ? "2" + br : "2" + br));
        }
        o.add("cards", cards);
        return o;
    }

    private static JsonObject card(ServerPlayer p, String job, String st) {
        JsonObject c = new JsonObject();
        c.addProperty("id", st);
        c.addProperty("key", "rtshop.promo." + job + "." + st);
        String qid = questId(job, st);
        QuestDef q = QuestManager.loaded().quests.get(qid);
        String state;
        int stage = st.startsWith("2") ? 2 : 1;
        if (QuestManager.hasFlag(p, flag(job, st))) state = "done";
        else if (QuestManager.isActive(p, qid)) state = trialDue(p, job) == stage ? "trial" : QuestManager.objectivesDone(p, qid) ? "ready" : "active";
        else if (!READY.contains(job)) state = "building";
        else if (q == null) state = "missing";
        else if (!(stage == 1 ? com.rtshop.story.StoryGates.chapterDone(p, 2) : com.rtshop.story.StoryGates.chapterDone(p, 4))) state = "locked";
        else if (QuestManager.isAvailable(p, q)) state = "offer";
        else state = "locked";
        c.addProperty("state", state);
        JsonArray prog = new JsonArray();
        int[] pg = QuestManager.isActive(p, qid) ? QuestManager.progressOf(p, qid) : null;
        if (q != null) {
            for (int i = 0; i < q.objectives.size(); i++) {
                QuestDef.Objective ob = q.objectives.get(i);
                JsonObject g = new JsonObject();
                g.addProperty("text", com.rtshop.story.StoryText.t(p, ob.text));
                g.addProperty("n", pg != null && i < pg.length ? Math.min(pg[i], ob.count) : state.equals("done") ? ob.count : 0);
                g.addProperty("of", ob.count);
                prog.add(g);
            }
        }
        c.add("goals", prog);
        return c;
    }

    public static void send(ServerPlayer p, JsonObject o) {
        if (p.connection == null || p instanceof FakePlayer) return;
        ShopNet.CHANNEL.send(PacketDistributor.PLAYER.with(() -> p), new StoryPacket(StoryPacket.PROMO, o.toString()));
    }

    public static void open(ServerPlayer p, String focus) {
        send(p, view(p, focus, false));
    }

    public record Result(boolean ok, String code) {
    }

    /** 카드의 [의뢰 받기] · [이 길로]: 1 · 2a · 2b 의뢰를 받는다 (2차 갈래는 대화에 안 나와 여기서만). */
    public static Result take(ServerPlayer p, String job, String st) {
        if (!combat(job) || !(st.equals("1") || st.equals("2a") || st.equals("2b"))) return new Result(false, "rtshop.promo.err.unknown");
        if (!job.equals(Jobs.entry(p).combat)) return new Result(false, "rtshop.promo.err.not_job");
        if (!READY.contains(job)) return new Result(false, "rtshop.promo.err.building");
        boolean ok = QuestManager.accept(p, questId(job, st), null);
        if (ok && st.startsWith("2")) QuestManager.setFlag(p, "promo_branch:" + job + ":" + st.substring(1), true);   // 갈래는 나중에 바꿀 수 없음
        return new Result(ok, ok ? "rtshop.promo.taken" : "rtshop.promo.err.cannot");
    }

    /** [시련의 문]: 직업 안내인 앞에서, 시련 차례이고 재료가 있으면 시련 방으로. */
    public static Result trial(ServerPlayer p, String job) {
        int due = trialDue(p, job);
        if (due <= 0) return new Result(false, "rtshop.promo.err.not_due");
        if (!job.equals(Jobs.entry(p).combat)) return new Result(false, "rtshop.promo.err.not_job");
        if (!Jobs.nearNpc(p) && !trialAnywhereForTest) return new Result(false, "rtshop.promo.err.need_npc");
        int slot = materialSlot(p, due);
        if (slot < 0) return new Result(false, "rtshop.promo.err.material");
        String why = TrialRoom.cannotEnter(p, job, due);
        if (why != null) return new Result(false, why);
        p.getInventory().removeItem(slot, 1);
        boolean in = TrialRoom.enter(p, job, due);
        return new Result(in, in ? "rtshop.promo.trial_in" : "rtshop.promo.err.cannot");
    }

    /** 점검용: 직업 안내인 앞이 아니어도 시련에 들어간다. */
    public static boolean trialAnywhereForTest;

    /** [전직하기]: 시련까지 모든 목표를 채운 의뢰를 직업 안내인 앞에서 끝낸다 (대화의 완료와 같음 — 축하 화면은 questDone). */
    public static Result finish(ServerPlayer p, String job) {
        if (!combat(job) || !job.equals(Jobs.entry(p).combat)) return new Result(false, "rtshop.promo.err.not_job");
        if (!Jobs.nearNpc(p) && !trialAnywhereForTest) return new Result(false, "rtshop.promo.err.need_npc");
        QuestManager.checkVisits(p);   // 표식 목표 (시련) 를 지금 채운다 — 늘 도는 확인을 기다리지 않게
        for (String st : new String[]{"1", "2a", "2b"}) {
            String id = questId(job, st);
            if (QuestManager.isActive(p, id) && QuestManager.objectivesDone(p, id)) {
                boolean ok = QuestManager.turnIn(p, id, null, -1);
                return new Result(ok, ok ? "rtshop.promo.finished" : "rtshop.promo.err.cannot");
            }
        }
        return new Result(false, "rtshop.promo.err.not_ready");
    }

    /** 명령 /rtshop promo [view|take <1|2a|2b>|trial|leave] — 전직 화면의 단추가 부른다. */
    public static int command(ServerPlayer p, String action, String arg) {
        String job = Jobs.entry(p).combat;
        Result r = switch (action) {
            case "take" -> take(p, job, arg == null ? "" : arg);
            case "trial" -> trial(p, job);
            case "finish" -> finish(p, job);
            case "leave" -> new Result(TrialRoom.leave(p), "rtshop.trial.left");
            default -> null;
        };
        if (r != null) {
            com.rtshop.notice.Notice.send(p, Component.translatable(r.code()).withStyle(r.ok() ? net.minecraft.ChatFormatting.GREEN : net.minecraft.ChatFormatting.RED), false);
        }
        if (!"leave".equals(action) && !(r != null && r.ok() && ("trial".equals(action) || "finish".equals(action)))) open(p, job);
        return r == null || r.ok() ? 1 : 0;
    }
}
