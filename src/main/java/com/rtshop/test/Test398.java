package com.rtshop.test;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.authlib.GameProfile;
import com.rtshop.economy.Economy;
import com.rtshop.quest.QuestDef;
import com.rtshop.quest.QuestManager;
import com.rtshop.shop.Commissions;
import com.rtshop.shop.Pricing;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.registries.ForgeRegistries;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * 3.98.0 자체 점검 — 장비 의뢰 (EC-4, 사용자 12-07 22:08 「추천대로」: A 나 · B 수수료 20% · C 재료 초안):
 * 묶음 · 의뢰 사슬 퀘스트 · 열리는 때 · 의뢰를 넘기면 고를 권리 · 수수료 · 이미 받은 장비 · 다시 의뢰(사슬 뒤 · 재료 + 수수료) · 창의 내용 · 직업 추천.
 * 이 모드팩이 아닌 시험 세계에는 묶음의 장비(wom 등)가 없어 바닐라 장비 갈래를 잠깐 더해 시험한다.
 */
final class Test398 {
    private Test398() {
    }

    static final String SWORD = "minecraft:iron_sword", CHEST = "minecraft:iron_chestplate", BOW = "minecraft:bow", DIAMOND = "minecraft:diamond_sword";
    static final List<String> CH4 = List.of("commission_ch4_1", "commission_ch4_2", "commission_ch4_3", "commission_ch4_4", "commission_ch4_5");
    static final List<String> CH5 = List.of("commission_ch5_1", "commission_ch5_2");

    static void run(MinecraftServer server, ServerLevel level, FakePlayer a) {
        SelfTest.section("3.98.0 (12-07: gear commissions — each of Bram's orders gives a pick from the chapter's bundle for a 20% fee, then 'order again' for materials + fee)");
        FakePlayer p = fresh(level, "t398_commission");
        Commissions.Bundle ch4 = Commissions.bundle("ch4"), ch5 = Commissions.bundle("ch5");
        Commissions.Group g4 = group(SWORD, CHEST, BOW), g5 = group(DIAMOND);
        if (ch4 != null) ch4.groups.add(g4);
        if (ch5 != null) ch5.groups.add(g5);
        try {
            Test389.step("3.98.0 bundles and orders", () -> bundles(p));
            if (ch4 == null || ch5 == null) return;
            Test389.step("3.98.0 opening", () -> opening(p));
            Test389.step("3.98.0 pick", () -> pick(p));
            Test389.step("3.98.0 order again", () -> again(p, ch4));
            Test389.step("3.98.0 view and fit", () -> view(p));
        } finally {
            if (ch4 != null) ch4.groups.remove(g4);
            if (ch5 != null) ch5.groups.remove(g5);
            reset(p);
            p.getInventory().clearContent();
            Economy.setWallet(p, 0);
        }
    }

    private static FakePlayer fresh(ServerLevel level, String name) {
        UUID id = UUID.nameUUIDFromBytes(("rtshop:" + name).getBytes(StandardCharsets.UTF_8));
        FakePlayer p = FakePlayerFactory.get(level, new GameProfile(id, name));
        p.getInventory().clearContent();
        reset(p);
        return p;
    }

    private static void reset(FakePlayer p) {
        Commissions.clearForTest(p);
        List<String> all = new ArrayList<>(CH4);
        all.addAll(CH5);
        all.add("story_4_01");
        all.add("story_4_04");
        all.add("story_5_01");
        for (String q : all) {
            QuestManager.setCompletedForTest(p, q, false);
            QuestManager.progressOf(p).active.remove(q);
        }
    }

    private static Commissions.Group group(String... ids) {
        Commissions.Group g = new Commissions.Group();
        g.name.ko = "시험 장비";
        g.name.en = "Test gear";
        g.items = new ArrayList<>(List.of(ids));
        return g;
    }

    private static Item item(String id) {
        ResourceLocation rl = ResourceLocation.tryParse(id.split(",")[0].trim());
        return rl == null || !ForgeRegistries.ITEMS.containsKey(rl) ? null : ForgeRegistries.ITEMS.getValue(rl);
    }

    private static void give(FakePlayer p, String target, int count) {
        Item it = item(target);
        if (it != null) p.getInventory().add(new ItemStack(it, count));
    }

    private static long expectFee(String id) {
        Item it = item(id);
        long price = Commissions.shopPrice(it);
        if (price <= 0) price = Pricing.gear(new ItemStack(it));
        return (long) Math.ceil(price * Commissions.config().feePct / 100.0 - 1.0e-9);
    }

    // ------------------------------------------------------------------ 묶음 · 의뢰 사슬

    private static void bundles(FakePlayer p) {
        Commissions.Config d = Commissions.defaults();
        Commissions.Bundle b4 = null, b5 = null;
        for (Commissions.Bundle b : d.bundles) {
            if ("ch4".equals(b.id)) b4 = b;
            if ("ch5".equals(b.id)) b5 = b;
        }
        SelfTest.check("3.98.0 EC-4 two bundles come with the mod — Chapter 4 (opens with story_4_01) and the Finale (story_5_01) — with a 20% fee",
                b4 != null && b5 != null && b4.chapter == 4 && b5.chapter == 5 && b4.opens.equals(List.of("story_4_01")) && b5.opens.equals(List.of("story_5_01")) && d.feePct == 20,
                d.bundles.size() + " bundles · fee " + d.feePct);
        if (b4 == null || b5 == null) return;
        StringBuilder bad = new StringBuilder();
        int orders = 0, optional = 0;
        for (Commissions.Bundle b : List.of(b4, b5)) {
            String prev = null;
            for (Commissions.Order o : b.orders) {
                QuestDef q = QuestManager.loaded().quests.get(o.quest);
                if (q == null) {
                    bad.append(o.quest).append(" missing; ");
                    continue;
                }
                orders++;
                if (o.optional) optional++;
                if (!Commissions.NPC.equals(q.giver)) bad.append(o.quest).append(" giver ").append(q.giver).append("; ");
                // 앞 의뢰 + 이야기에서 그 보스의 결계를 푸는 퀘스트 (스킬라는 숨은 이야기의 끝)
                boolean story = false;
                for (String r : q.requires) story |= r.startsWith("story_") || r.startsWith("hidden_");
                if ((prev != null && !q.requires.contains(prev)) || !story) bad.append(o.quest).append(" requires ").append(q.requires).append("; ");
                if (q.objectives.isEmpty()) bad.append(o.quest).append(" has no objectives here; ");
                prev = o.quest;
            }
            for (String k : b.lore.keySet()) {
                boolean in = false;
                for (Commissions.Group g : b.groups) in |= g.items.contains(k);
                if (!in) bad.append(b.id).append(" lore for ").append(k).append(" not in the bundle; ");
            }
        }
        SelfTest.check("3.98.0 EC-4 the order chains are quests from Bram (5 in Chapter 4, 1 + Scylla's optional one in the Finale), each needing the one before and the story quest that opens the way to its boss, "
                + "and every lore line belongs to an item of its bundle", orders == 7 && optional == 1 && bad.length() == 0, orders + " orders · " + optional + " optional · " + bad);
        int total = 0, here = 0;
        for (Commissions.Bundle b : List.of(b4, b5)) {
            for (Commissions.Group g : b.groups) total += g.items.size();
            here += b.items().size();
        }
        SelfTest.info("3.98.0 commission gear in this pack: " + here + "/" + total);
        if (ModList.get().isLoaded("wom") && ModList.get().isLoaded("irons_spellbooks")) {
            StringBuilder miss = new StringBuilder();
            for (Commissions.Bundle b : List.of(b4, b5)) {
                for (Commissions.Group g : b.groups) for (String id : g.items) if (item(id) == null) miss.append(id).append(' ');
                for (Commissions.Mat m : b.again) {
                    if (!QuestDef.modOk(m.mod)) continue;
                    for (String part : m.item.split(",")) if (item(part) == null) miss.append(part).append(' ');
                }
            }
            SelfTest.check("3.98.0 EC-4 in the modpack every commission item and 'order again' material exists (no typo in the item IDs)",
                    here == total && miss.length() == 0, here + "/" + total + " · missing " + miss);
        }
    }

    // ------------------------------------------------------------------ 열리는 때

    private static JsonObject bundleOf(JsonObject view, String id) {
        if (view == null) return null;
        for (JsonElement e : view.getAsJsonArray("bundles")) if (e.getAsJsonObject().get("id").getAsString().equals(id)) return e.getAsJsonObject();
        return null;
    }

    private static void opening(FakePlayer p) {
        Commissions.showShelf(p, null);
        JsonObject v0 = Commissions.lastViewForTest;
        boolean closed = !Commissions.offers(p, Commissions.NPC) && v0 != null && v0.getAsJsonArray("bundles").size() == 0;
        QuestManager.progressOf(p).active.put("story_4_01", new int[8]);
        Commissions.showShelf(p, null);
        JsonObject v1 = Commissions.lastViewForTest;
        JsonObject b1 = bundleOf(v1, "ch4");
        String st0 = b1 == null || b1.getAsJsonArray("chain").size() == 0 ? "?" : b1.getAsJsonArray("chain").get(0).getAsJsonObject().get("state").getAsString();
        SelfTest.check("3.98.0 EC-4 Bram offers [Gear commissions] only once Chapter 4 has begun (story_4_01 taken), shows only the opened bundle, and other NPCs never offer it",
                closed && Commissions.offers(p, Commissions.NPC) && !Commissions.offers(p, "shop_farmer") && v1.getAsJsonArray("bundles").size() == 1 && b1 != null
                        && b1.getAsJsonArray("chain").size() == 5 && "todo".equals(st0),
                "closed " + closed + " · bundles " + (v1 == null ? "-" : v1.getAsJsonArray("bundles").size()) + " · first order " + st0);
        QuestManager.progressOf(p).active.remove("story_4_01");
        QuestManager.setCompletedForTest(p, "story_4_01", true);
        Commissions.showShelf(p, null);
        JsonObject b2 = bundleOf(Commissions.lastViewForTest, "ch4");
        String st1 = b2 == null ? "?" : b2.getAsJsonArray("chain").get(0).getAsJsonObject().get("state").getAsString();
        QuestManager.setCompletedForTest(p, "story_4_04", true);
        Commissions.showShelf(p, null);
        JsonObject b3 = bundleOf(Commissions.lastViewForTest, "ch4");
        String st2 = b3 == null ? "?" : b3.getAsJsonArray("chain").get(0).getAsJsonObject().get("state").getAsString();
        SelfTest.check("3.98.0 EC-4 the first order waits until the story opens the way to its boss (story_4_04 grants the Netherite Monstrosity's seal), then the shelf marks it as the next one",
                "todo".equals(st1) && "next".equals(st2), st1 + " → " + st2);
    }

    // ------------------------------------------------------------------ 고르기

    private static void pick(FakePlayer p) {
        String r0 = Commissions.pick(p, "ch4", SWORD);
        String rUnknown = Commissions.pick(p, "ch4", "minecraft:stick");
        String rClosed = Commissions.pick(p, "ch5", DIAMOND);
        SelfTest.check("3.98.0 EC-4 without a finished order there is nothing to pick; unknown gear and unopened bundles are refused",
                "no_pick".equals(r0) && "unknown".equals(rUnknown) && "closed".equals(rClosed), r0 + " · " + rUnknown + " · " + rClosed);
        // 의뢰 하나를 실제로 넘긴다 (퀘스트의 목표를 채우고 브람에게)
        QuestDef q1 = QuestManager.loaded().quests.get(CH4.get(0));
        int[] pg = new int[q1.objectives.size()];
        for (int i = 0; i < q1.objectives.size(); i++) {
            QuestDef.Objective ob = q1.objectives.get(i);
            if (ob.type == QuestDef.Type.DELIVER) give(p, ob.target, ob.count);
            else pg[i] = ob.count;
        }
        QuestManager.progressOf(p).active.put(q1.id, pg);
        int given0 = Commissions.picksGivenForTest;
        boolean turned = QuestManager.turnIn(p, q1.id, Commissions.NPC, -1);
        int left = 0;
        for (QuestDef.Objective ob : q1.objectives) if (ob.type == QuestDef.Type.DELIVER) left += QuestManager.countItems(p, ob.target);
        SelfTest.check("3.98.0 EC-4 handing Bram an order (its boss + materials) takes the materials and gives one pick in that chapter's bundle",
                turned && Commissions.picks(p, "ch4") == 1 && Commissions.picksGivenForTest == given0 + 1 && left == 0 && QuestManager.isCompleted(p, q1.id),
                "turned " + turned + " · picks " + Commissions.picks(p, "ch4") + " · materials left " + left);
        Commissions.orderDone(p, "story_4_01");
        boolean noExtra = Commissions.picks(p, "ch4") == 1;
        long fee = Commissions.fee(SWORD);
        Economy.setWallet(p, fee - 1);
        String rGold = Commissions.pick(p, "ch4", SWORD);
        Economy.setWallet(p, fee + 500);
        String rOk = Commissions.pick(p, "ch4", SWORD);
        int swords = QuestManager.countItems(p, SWORD);
        String rAgain = Commissions.pick(p, "ch4", SWORD);
        SelfTest.check("3.98.0 EC-4 picking costs the fee (20% of the cheapest shop price, rounded up) — short of gold is refused — then gives the gear once and uses up the pick; "
                        + "the same gear can't be picked again, and quests that aren't orders give no pick",
                fee > 0 && fee == expectFee(SWORD) && "gold".equals(rGold) && "ok".equals(rOk) && Economy.wallet(p) == 500 && swords == 1
                        && Commissions.got(p, "ch4").contains(SWORD) && Commissions.picks(p, "ch4") == 0 && "got".equals(rAgain) && noExtra,
                "fee " + fee + " (want " + expectFee(SWORD) + ", shop " + Commissions.shopPrice(Items.IRON_SWORD) + ") · " + rGold + " · " + rOk + " · wallet " + Economy.wallet(p)
                        + " · swords " + swords + " · " + rAgain + " · picks " + Commissions.picks(p, "ch4"));
    }

    // ------------------------------------------------------------------ 다시 의뢰

    private static void again(FakePlayer p, Commissions.Bundle ch4) {
        String rChain = Commissions.again(p, "ch4", CHEST);
        for (String q : CH4) QuestManager.setCompletedForTest(p, q, true);
        boolean done = Commissions.chainDone(p, ch4);
        long fee = Commissions.fee(CHEST);
        Economy.setWallet(p, fee + 100);
        String rMats = Commissions.again(p, "ch4", CHEST);
        List<String> mats = new ArrayList<>();
        for (Commissions.Mat m : ch4.again) {
            if (!QuestDef.modOk(m.mod)) continue;
            give(p, m.item, m.count);
            mats.add(m.item);
        }
        String rOk = Commissions.again(p, "ch4", CHEST);
        int left = 0;
        for (String m : mats) left += QuestManager.countItems(p, m);
        String rGot = Commissions.again(p, "ch4", SWORD);
        SelfTest.check("3.98.0 EC-4 'order again' waits until the whole chain is done, needs the materials (boss material · netherite ingots · rare gems where those mods exist), "
                        + "takes them with the fee and gives the gear — but never gear already received",
                "chain".equals(rChain) && done && "mats".equals(rMats) && "ok".equals(rOk) && left == 0 && Economy.wallet(p) == 100
                        && Commissions.got(p, "ch4").contains(CHEST) && QuestManager.countItems(p, CHEST) == 1 && "got".equals(rGot) && !mats.isEmpty(),
                rChain + " · done " + done + " · " + rMats + " · " + rOk + " · mats " + mats + " left " + left + " · wallet " + Economy.wallet(p) + " · " + rGot);
    }

    // ------------------------------------------------------------------ 창의 내용 · 직업 추천

    private static JsonObject item(JsonObject bundle, String id) {
        if (bundle == null) return null;
        for (JsonElement g : bundle.getAsJsonArray("groups")) {
            for (JsonElement e : g.getAsJsonObject().getAsJsonArray("items")) if (e.getAsJsonObject().get("id").getAsString().equals(id)) return e.getAsJsonObject();
        }
        return null;
    }

    private static void view(FakePlayer p) {
        Commissions.showShelf(p, null);
        JsonObject v = Commissions.lastViewForTest;
        JsonObject b = bundleOf(v, "ch4");
        JsonObject sw = item(b, SWORD), bow = item(b, BOW);
        JsonArray ag = b == null ? new JsonArray() : b.getAsJsonArray("again");
        boolean againOk = ag.size() > 0;
        for (JsonElement e : ag) againOk &= e.getAsJsonObject().has("count") && e.getAsJsonObject().has("have");
        SelfTest.check("3.98.0 EC-4 the shelf's data lists each item with its fee, received ✓ and the 'order again' materials, and marks the chain finished",
                b != null && sw != null && bow != null && sw.get("got").getAsBoolean() && !bow.get("got").getAsBoolean() && bow.get("fee").getAsLong() == Commissions.fee(BOW)
                        && b.get("chainDone").getAsBoolean() && b.get("picks").getAsInt() == 0 && againOk && v.has("wallet") && v.get("feePct").getAsInt() == 20,
                v == null ? "no view" : v.toString().length() > 400 ? v.toString().substring(0, 400) : v.toString());
        // 종장 묶음이 열리고 그 의뢰를 넘기면 창이 그 묶음부터 보인다
        QuestManager.setCompletedForTest(p, "story_5_01", true);
        Commissions.orderDone(p, CH5.get(0));
        Commissions.showShelf(p, null);
        JsonObject v2 = Commissions.lastViewForTest;
        SelfTest.check("3.98.0 EC-4 when the Finale opens both bundles are on the shelf, and the window opens at the bundle that has a pick waiting",
                v2 != null && v2.getAsJsonArray("bundles").size() == 2 && "ch5".equals(v2.has("focus") ? v2.get("focus").getAsString() : "") && Commissions.picks(p, "ch5") == 1,
                v2 == null ? "-" : v2.getAsJsonArray("bundles").size() + " · focus " + (v2.has("focus") ? v2.get("focus").getAsString() : "-"));
        ItemStack sword = new ItemStack(Items.IRON_SWORD), axe = new ItemStack(Items.IRON_AXE), chest = new ItemStack(Items.IRON_CHESTPLATE),
                shield = new ItemStack(Items.SHIELD), bowS = new ItemStack(Items.BOW), cross = new ItemStack(Items.CROSSBOW);
        boolean fit = Commissions.recommended("swordsman", sword) && Commissions.recommended("warrior", axe) && Commissions.recommended("tank", chest)
                && Commissions.recommended("tank", shield) && Commissions.recommended("archer", bowS) && Commissions.recommended("archer", cross)
                && !Commissions.recommended("archer", sword) && !Commissions.recommended("mage", sword) && !Commissions.recommended("", sword) && !Commissions.recommended("swordsman", chest);
        SelfTest.check("3.98.0 EC-4 the shelf's 'fits my job' mark follows the combat job (Swordsman swords · Warrior axes · Tank armour and shields · Archer bows and crossbows · Mage staffs)",
                fit, "sword " + Commissions.recommended("swordsman", sword) + " axe " + Commissions.recommended("warrior", axe) + " chest " + Commissions.recommended("tank", chest)
                        + " shield " + Commissions.recommended("tank", shield) + " bow " + Commissions.recommended("archer", bowS) + " crossbow " + Commissions.recommended("archer", cross));
    }
}
