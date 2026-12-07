package com.rtshop.test;

import com.google.gson.JsonParser;
import com.mojang.authlib.GameProfile;
import com.rtshop.economy.Economy;
import com.rtshop.net.QuestHudPacket;
import com.rtshop.quest.NpcPlaces;
import com.rtshop.quest.QuestDef;
import com.rtshop.quest.QuestManager;
import com.rtshop.quest.QuestView;
import com.rtshop.shop.MagicShop;
import com.rtshop.shop.ShopData;
import com.rtshop.shop.ShopServer;
import com.rtshop.story.Dialogue;
import com.rtshop.story.SherdPity;
import com.rtshop.story.StoryText;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.event.entity.living.LivingDropsEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.registries.ForgeRegistries;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static com.rtshop.test.SelfTest.check;
import static com.rtshop.test.SelfTest.info;

/**
 * 3.85 자체 점검 (docs/requests_261129.txt 의 퀘스트 쪽 M-5 · 6 · 7 · 14 · 32 · 33 · 40 · 41 · 43 · 52, 엘리스의 마법 상점 M-18 · 46 · 48 · 60).
 * Iron's Spells 가 있어야 하는 줄(마법 상점의 품목 · 주문서 · 주문 쓰는 몹)은 모드팩 시험에서만 본다.
 */
final class Test385 {
    private Test385() {
    }

    static void run(MinecraftServer server, ServerLevel level, FakePlayer a, FakePlayer b, int gx, int y, int gz) {
        SelfTest.section("3.85 (11-29 requests: quests and the magic shop)");
        step("quest priority", () -> priority(level));
        step("job quest hiding", () -> jobHiding(server, level));
        step("quest places", () -> places(server, level));
        step("progress shift", () -> progressShift(level));
        step("quest texts", Test385::texts);
        step("sherds", () -> sherds(server, level, gx, y, gz));
        step("magic shop", () -> magicShop(server, level));
        step("caster scrolls", () -> casterScrolls(level));
    }

    interface Body {
        void run() throws Exception;
    }

    private static void step(String name, Body body) {
        try {
            body.run();
        } catch (Throwable t) {
            check("3.85 " + name + " ran without an error", false, t.toString());
            com.rtshop.RtShop.LOGGER.error("[rtshop-selftest] 3.85 {} crashed", name, t);
        }
    }

    private static FakePlayer fresh(ServerLevel level, String name) {
        UUID id = UUID.nameUUIDFromBytes(("rtshop:" + name).getBytes(StandardCharsets.UTF_8));
        FakePlayer p = FakePlayerFactory.get(level, new GameProfile(id, name));
        p.getInventory().clearContent();
        QuestManager.reset(p);
        com.rtshop.job.JobData.get(level.getServer()).clear(p.getUUID());
        return p;
    }

    private static void activate(FakePlayer p, String questId) {
        QuestDef q = QuestManager.loaded().quests.get(questId);
        if (q != null) QuestManager.progressOf(p).active.put(questId, new int[q.objectives.size()]);
    }

    private static List<String> ids(List<QuestHudPacket.Entry> l) {
        List<String> out = new ArrayList<>();
        for (QuestHudPacket.Entry e : l) out.add(e.id());
        return out;
    }

    // ------------------------------------------------------------------ M-14 · M-40: 우선순위

    private static void priority(ServerLevel level) {
        var q = QuestManager.loaded().quests;
        check("3.85 M-14: quest priority goes main story → tutorial → job quests → others",
                QuestManager.priorityClass(q.get("story_1_01")) == 0 && QuestManager.priorityClass(q.get("tutorial_2")) == 1
                        && QuestManager.priorityClass(q.get("job_cook_2")) == 2 && QuestManager.PRIORITY.compare(q.get("story_1_01"), q.get("job_cook_2")) < 0
                        && QuestManager.PRIORITY.compare(q.get("tutorial_1"), q.get("tutorial_2")) < 0);
        FakePlayer p = fresh(level, "t385_prio");
        // 받은 순서와 거꾸로: 직업 → 처음 안내 → 이야기
        activate(p, "job_cook_2");
        activate(p, "tutorial_2");
        activate(p, "story_1_01");
        List<String> hud = new ArrayList<>(ids(QuestManager.hudEntries(p)));
        hud.retainAll(List.of("job_cook_2", "tutorial_2", "story_1_01"));
        check("3.85 M-40: the quest HUD lists active quests by priority, not by the order they were taken",
                hud.equals(List.of("story_1_01", "tutorial_2", "job_cook_2")), hud);
        List<String> journal = new ArrayList<>();
        for (QuestView v : QuestManager.journalViews(p)) if (v.state() != QuestView.AVAILABLE) journal.add(v.id());
        journal.retainAll(List.of("job_cook_2", "tutorial_2", "story_1_01"));
        check("3.85 M-40: the journal lists active quests by priority too", journal.equals(List.of("story_1_01", "tutorial_2", "job_cook_2")), journal);
        QuestManager.reset(p);
    }

    // ------------------------------------------------------------------ M-6 · M-41: 다른 직업의 선행 퀘스트는 보이지 않는다

    private static boolean offered(FakePlayer p, String npc, String quest) {
        for (QuestView v : QuestManager.viewsFor(p, npc)) if (v.id().equals(quest) && v.state() == QuestView.AVAILABLE) return true;
        return false;
    }

    private static boolean inJournal(FakePlayer p, String quest) {
        for (QuestView v : QuestManager.journalViews(p)) if (v.id().equals(quest) && v.state() == QuestView.AVAILABLE) return true;
        return false;
    }

    private static void jobHiding(MinecraftServer server, ServerLevel level) {
        FakePlayer p = fresh(level, "t385_jobs");
        check("3.85 M-41: before choosing, the job guide offers every job's first quest",
                offered(p, "job", "job_swordsman_1") && offered(p, "job", "job_warrior_1") && offered(p, "job", "job_cook_1"));
        boolean took = QuestManager.accept(p, "job_swordsman_1", "job");
        check("3.85 M-41: after taking a combat job quest, other combat jobs' first quests are hidden at the job guide and in the journal",
                took && !offered(p, "job", "job_warrior_1") && !offered(p, "job", "job_mage_1") && !inJournal(p, "job_warrior_1"),
                took + " warrior " + offered(p, "job", "job_warrior_1"));
        check("3.85 M-41: life jobs are another slot and stay offered", offered(p, "job", "job_cook_1") && inJournal(p, "job_cook_1"));
        QuestManager.abandon(p, "job_swordsman_1");
        check("3.85 M-41: abandoning it brings the other combat jobs back", offered(p, "job", "job_warrior_1"));
        QuestManager.reset(p);
    }

    // ------------------------------------------------------------------ M-5 · M-32 · M-33: 퀘스트 위치

    private static String whereOf(FakePlayer p, String quest) {
        for (QuestHudPacket.Entry e : QuestManager.hudEntries(p)) if (e.id().equals(quest)) return e.where();
        return null;
    }

    private static void places(MinecraftServer server, ServerLevel level) throws Exception {
        String farmer = NpcPlaces.where(server, "shop_farmer"), smith = NpcPlaces.where(server, "shop_blacksmith");
        NpcPlaces np = NpcPlaces.get(server);
        if (farmer.isEmpty()) np.put("shop_farmer", "minecraft:overworld", 11, 70, 22);
        if (smith.isEmpty()) np.put("shop_blacksmith", "minecraft:overworld", 33, 70, 44);
        FakePlayer p = fresh(level, "t385_places");
        QuestManager.setCompletedForTest(p, "tutorial_1", true);
        check("3.85 M-32: 'First Harvest' is accepted", QuestManager.accept(p, "tutorial_2", "quest_guide"));
        String w = whereOf(p, "tutorial_2");
        check("3.85 M-32: while doing 'First Harvest', the quest HUD (and so the map) points at the crop merchant",
                w != null && w.equals(NpcPlaces.where(server, "shop_farmer")), w);
        QuestManager.onTalk(p, "shop_farmer");
        p.getInventory().add(new ItemStack(Items.WHEAT, 8));
        check("3.85 M-32: after talking to the crop merchant, 8 wheat finishes it", QuestManager.turnIn(p, "tutorial_2", "quest_guide", -1));
        check("3.85 M-33: 'First Hunt' is accepted", QuestManager.accept(p, "tutorial_3", "quest_guide"));
        w = whereOf(p, "tutorial_3");
        check("3.85 M-33: the first kill quest points at the equipment merchant (to get a weapon) first",
                w != null && w.equals(NpcPlaces.where(server, "shop_blacksmith")), w);
        QuestManager.reset(p);

        // 찾아갈 곳(VISIT)만 남은 퀘스트: 그 자리
        QuestDef visit = QuestDef.parse(JsonParser.parseString("{\"id\":\"t385_visit\",\"title\":\"t385\",\"giver\":\"quest_guide\","
                + "\"objectives\":[{\"type\":\"VISIT\",\"target\":\"minecraft:overworld\",\"x\":120,\"y\":65,\"z\":-340,\"radius\":4}]}").getAsJsonObject());
        QuestManager.loaded().quests.put(visit.id, visit);
        try {
            activate(p, visit.id);
            w = whereOf(p, visit.id);
            check("3.85 M-5: a quest whose next step is a place to visit shows that place on the HUD and map", "minecraft:overworld;120;65;-340".equals(w), w);
        } finally {
            QuestManager.loaded().quests.remove(visit.id);
            QuestManager.reset(p);
        }
    }

    // ------------------------------------------------------------------ 앞에 끼운 목표: 하던 사람의 진행을 밀어 맞춘다

    private static void progressShift(ServerLevel level) {
        FakePlayer p = fresh(level, "t385_shift");
        QuestDef t3 = QuestManager.loaded().quests.get("tutorial_3");
        check("3.85: 'First Hunt' now starts with talking to the equipment merchant (marked as an objective put in front)",
                t3 != null && t3.prepended == 1 && t3.objectives.get(0).type == QuestDef.Type.TALK && "shop_blacksmith".equals(t3.objectives.get(0).target)
                        && t3.objectives.get(1).type == QuestDef.Type.KILL);
        QuestDef t2 = QuestManager.loaded().quests.get("tutorial_2");
        check("3.85: 'First Harvest' now starts with talking to the crop merchant",
                t2 != null && t2.prepended == 1 && "shop_farmer".equals(t2.objectives.get(0).target) && t2.objectives.get(1).type == QuestDef.Type.DELIVER);
        // 3.84 에서 「첫 사냥」을 하던 사람: 진행 배열 [처치 3]
        QuestManager.progressOf(p).active.put("tutorial_3", new int[]{3});
        QuestManager.fitProgress(p);
        int[] pg = QuestManager.progressOf(p, "tutorial_3");
        check("3.85: someone mid-quest from the old version keeps their kills on the kill goal (not on the new talk goal)",
                pg != null && pg.length == 2 && pg[0] == 0 && pg[1] == 3, pg == null ? null : java.util.Arrays.toString(pg));
        QuestManager.reset(p);
    }

    // ------------------------------------------------------------------ M-7 · M-43: 대사

    private static String intro(String id) {
        QuestDef q = QuestManager.loaded().quests.get(id);
        return q == null ? "" : q.intro + "\n" + q.progress;
    }

    private static void texts() {
        String sword = intro("job_swordsman_2"), axe = intro("job_warrior_2"), shield = intro("job_tank_2"), bow = intro("job_archer_2"),
                wand = intro("job_mage_6"), spatula = intro("job_cook_3"), lid = intro("job_cook_6");
        check("3.85 M-7: job quests no longer teach recipes that are blocked (tachi · double axe · kite shield · longbow · novice wand) — they say the equipment merchant sells them",
                sword.contains("장비 상인") && !sword.contains("철검 1개와") && axe.contains("장비 상인") && !axe.contains("막대기 3개로")
                        && shield.contains("장비 상인") && !shield.contains("가죽 1개로") && bow.contains("장비 상인") && !bow.contains("뼈 1개")
                        && wand.contains("장비 상인") && !wand.contains("석탄 1개와"));
        check("3.85 M-7: the cook's spatula and pot lid (blocked recipes) are bought from the food merchant instead",
                spatula.contains("제가 팔아요") && !spatula.contains("철 조각·막대기") && lid.contains("저한테서 사")   /* 3.94.25 (JQ-2): 대사로 다듬어 「저한테서 사면 돼요」 */ && !lid.contains("벽돌 1개와"));
        check("3.85 M-43: the cook's bread quest says the restaurant's cooking tools are free to use", intro("job_cook_2").contains("식당"));
        boolean en = StoryText.hasEnglish(QuestManager.loaded().quests.get("tutorial_2").intro) && StoryText.hasEnglish(QuestManager.loaded().quests.get("job_swordsman_2").intro)
                && StoryText.hasEnglish(QuestManager.loaded().quests.get("job_cook_2").intro) && StoryText.hasEnglish("상점:마법 상점");
        check("3.85: the changed quest texts and the magic shop names have English", en);
    }

    // ------------------------------------------------------------------ M-52: 도기 조각

    private static int sherdsIn(List<ItemStack> l) {
        int n = 0;
        for (ItemStack s : l) if (s.is(ItemTags.DECORATED_POT_SHERDS)) n += s.getCount();
        return n;
    }

    private static void sherds(MinecraftServer server, ServerLevel level, int gx, int y, int gz) {
        FakePlayer p = fresh(level, "t385_sherd");
        p.setPos(gx + 0.5, y, gz + 0.5);
        LootTable common = server.getLootData().getLootTable(new ResourceLocation("minecraft", "archaeology/trail_ruins_common"));
        LootParams params = new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(new BlockPos(gx, y, gz)))
                .withLuck(0).withParameter(LootContextParams.THIS_ENTITY, p).create(LootContextParamSets.CHEST);
        double old = SherdPity.testRoll;
        try {
            SherdPity.testRoll = 0.99;
            int before = 0;
            for (int i = 0; i < 6; i++) before += sherdsIn(common.getRandomItems(params));
            check("3.85 M-52: without a sherd quest, brushing a trail ruin's common gravel gives no sherds (as in vanilla)", before == 0, before);
            activate(p, "story_1_03");
            check("3.85 M-52: the trail ruins quest wants a sherd", SherdPity.wanted(p));
            SherdPity.resetForTest(p);
            int[] got = new int[4];
            for (int i = 0; i < 4; i++) got[i] = sherdsIn(common.getRandomItems(params));
            check("3.85 M-52: during the quest, at the latest the 4th brushing without a sherd gives one (the 1st–3rd may miss)",
                    got[0] == 0 && got[1] == 0 && got[2] == 0 && got[3] == 1 && SherdPity.missesForTest(p) == 0, java.util.Arrays.toString(got));
            SherdPity.testRoll = 0;
            int lucky = sherdsIn(common.getRandomItems(params));
            check("3.85 M-52: and any brushing may give one (25%)", lucky == 1, lucky);
            p.getInventory().add(new ItemStack(Items.HEART_POTTERY_SHERD));
            check("3.85 M-52: holding a sherd already, it brushes as usual", !SherdPity.wanted(p) && sherdsIn(common.getRandomItems(params)) == 0);
        } finally {
            SherdPity.testRoll = old;
            QuestManager.reset(p);
        }
    }

    // ------------------------------------------------------------------ M-18 · M-46 · M-48 · M-60: 엘리스의 마법 상점

    private static void magicShop(MinecraftServer server, ServerLevel level) {
        boolean irons = ModList.get().isLoaded("irons_spellbooks");
        ShopData d = ShopServer.shops().get(MagicShop.ID);
        if (!irons) {
            check("3.85: without Iron's Spells the magic shop has nothing and Elise offers no shop",
                    !ShopServer.ready(MagicShop.ID) && Dialogue.mainAction("quest_archmage") == null, d == null ? "no shop" : d.entries.size() + " entries");
            return;
        }
        check("3.85 M-48: Elise the archmage opens the magic shop from her dialogue",
                ShopServer.ready(MagicShop.ID) && "rtshop.talk.main.magic".equals(Dialogue.mainAction("quest_archmage")), Dialogue.mainAction("quest_archmage"));
        if (d == null) return;
        int inks = 0, books = 0, scrolls = 0, scrollNbt = 0;
        StringBuilder bookPrices = new StringBuilder(), inkPrices = new StringBuilder();
        int idxBook = -1, idxScroll = -1, idxInk = -1;
        for (int i = 0; i < d.entries.size(); i++) {
            ShopData.Entry e = d.entries.get(i);
            String id = String.valueOf(ForgeRegistries.ITEMS.getKey(e.stack.getItem()));
            switch (e.category) {
                case "ink" -> {
                    inks++;
                    inkPrices.append(id.replace("irons_spellbooks:", "")).append('=').append(e.price).append(' ');
                    if (idxInk < 0) idxInk = i;
                }
                case "book" -> {
                    books++;
                    bookPrices.append(id.replace("irons_spellbooks:", "")).append('=').append(e.price).append(' ');
                    if (idxBook < 0) idxBook = i;
                }
                case "scroll" -> {
                    scrolls++;
                    CompoundTag t = e.stack.getTag();
                    if (MagicShop.SCROLL_ITEM.equals(id) && t != null && t.toString().contains("irons_spellbooks:")) scrollNbt++;
                    if (idxScroll < 0) idxScroll = i;
                }
                default -> {
                }
            }
        }
        info("3.85 magic shop: inks " + inkPrices + "| books " + bookPrices + "| scrolls " + scrolls);
        check("3.85 M-18: the magic shop sells all five ink grades (epic · legendary very expensive)", inks == 5 && inkPrices.toString().contains("legendary_ink=300000")
                && inkPrices.toString().contains("epic_ink=60000"), inkPrices);
        check("3.85 M-46: it sells the five basic spell books (copper · iron · gold · diamond · netherite), each priced from its recipe ×1.5", books == 5, bookPrices);
        check("3.85 M-60: it sells low-grade scrolls, one per spell, each carrying its spell", scrolls >= 10 && scrollNbt == scrolls, scrolls + " scrolls, " + scrollNbt + " with a spell");
        check("3.85 M-46: books and scrolls are for mages only, inks for everyone",
                "mage".equals(d.catJobs.get("book")) && "mage".equals(d.catJobs.get("scroll")) && !d.catJobs.containsKey("ink"), d.catJobs);

        FakePlayer p = fresh(level, "t385_magic");
        check("3.85 M-46: a non-mage sees the book and scroll tabs locked", ShopServer.lockedCategories(p, d).equals(List.of("book", "scroll")), ShopServer.lockedCategories(p, d));
        if (idxBook >= 0 && idxInk >= 0) {
            final net.minecraft.world.item.Item bookItem = d.entries.get(idxBook).stack.getItem();
            Economy.setWallet(p, 10_000_000);
            ShopServer.openShop(p, MagicShop.ID, -1);
            ShopServer.handleTransaction(p, MagicShop.ID, d.version, idxBook, false, 1, 0);
            long afterBook = Economy.wallet(p);
            ShopServer.handleTransaction(p, MagicShop.ID, d.version, idxInk, false, 1, 0);
            check("3.85 M-46: a non-mage cannot buy a spell book (no money taken), but can buy ink",
                    afterBook == 10_000_000 && Economy.wallet(p) == 10_000_000 - d.entries.get(idxInk).price
                            && SelfTestHelper.count(p, s -> s.is(bookItem)) == 0, afterBook + " / " + Economy.wallet(p));
            com.rtshop.job.Jobs.force(p, "combat", "mage");
            check("3.85 M-46: a mage has nothing locked", ShopServer.lockedCategories(p, d).isEmpty());
            long before = Economy.wallet(p);
            ShopServer.handleTransaction(p, MagicShop.ID, d.version, idxBook, false, 1, 0);
            boolean bookOk = before - Economy.wallet(p) == d.entries.get(idxBook).price && SelfTestHelper.count(p, s -> s.is(bookItem)) == 1;
            boolean scrollOk = true;
            if (idxScroll >= 0) {
                before = Economy.wallet(p);
                ShopServer.handleTransaction(p, MagicShop.ID, d.version, idxScroll, false, 1, 0);
                ItemStack want = d.entries.get(idxScroll).stack;
                scrollOk = before - Economy.wallet(p) == d.entries.get(idxScroll).price && SelfTestHelper.count(p, s -> ItemStack.isSameItemSameTags(s, want)) == 1;
            }
            check("3.85 M-46 · M-60: a mage buys a spell book and a scroll (the scroll keeps its spell)", bookOk && scrollOk, bookOk + " " + scrollOk);
        }
        com.rtshop.job.JobData.get(server).clear(p.getUUID());
        p.getInventory().clearContent();
    }

    // ------------------------------------------------------------------ M-60: 주문 쓰는 몹의 주문서

    private static void casterScrolls(ServerLevel level) {
        FakePlayer p = fresh(level, "t385_caster");
        LivingEntity zombie = EntityType.ZOMBIE.create(level);
        double old = MagicShop.testRoll;
        try {
            MagicShop.testRoll = 0;
            check("3.85 M-60: an ordinary monster never drops a scroll", MagicShop.casterDrop(zombie, p) == null);
            if (!ModList.get().isLoaded("irons_spellbooks")) return;
            LivingEntity caster = null;
            for (String id : new String[]{"irons_spellbooks:pyromancer", "irons_spellbooks:cryomancer", "irons_spellbooks:necromancer", "irons_spellbooks:archevoker",
                    "irons_spellbooks:cultist", "irons_spellbooks:apothecarist", "irons_spellbooks:priest"}) {
                EntityType<?> t = ForgeRegistries.ENTITY_TYPES.getValue(new ResourceLocation(id));
                Entity e = t == null ? null : t.create(level);
                if (e instanceof LivingEntity le && MagicShop.caster(le)) {
                    caster = le;
                    break;
                }
            }
            check("3.85 M-60: Iron's Spells casters are recognised", caster != null);
            if (caster == null) return;
            caster.setPos(p.getX(), p.getY(), p.getZ());
            ItemEntity drop = MagicShop.casterDrop(caster, p);
            check("3.85 M-60: a spell-casting mob killed by a player can drop a low-grade scroll",
                    drop != null && MagicShop.SCROLL_ITEM.equals(String.valueOf(ForgeRegistries.ITEMS.getKey(drop.getItem().getItem()))) && drop.getItem().hasTag());
            MagicShop.testRoll = 0.99;
            check("3.85 M-60: … only at a low chance (" + Math.round(MagicShop.casterDropChance * 100) + "%)", MagicShop.casterDrop(caster, p) == null && MagicShop.casterDropChance <= 0.1);
            MagicShop.testRoll = 0;
            check("3.85 M-60: … and not when no player killed it", MagicShop.casterDrop(caster, null) == null);
            // 드롭 정리(모드 아이템 빼기) 뒤에 붙으므로 실제 드롭에 남는다
            List<ItemEntity> drops = new ArrayList<>();
            LivingDropsEvent ev = new LivingDropsEvent(caster, level.damageSources().playerAttack(p), drops, 0, true);
            com.rtshop.rules.MobRules.onDrops(ev);
            boolean kept = false;
            for (ItemEntity ie : ev.getDrops()) if (MagicShop.SCROLL_ITEM.equals(String.valueOf(ForgeRegistries.ITEMS.getKey(ie.getItem().getItem())))) kept = true;
            check("3.85 M-60: the scroll survives the mob drop clean-up", kept, ev.getDrops().size());
        } finally {
            MagicShop.testRoll = old;
        }
    }

    /** 인벤토리 세기 (Test384 와 같은 방식). */
    static final class SelfTestHelper {
        static int count(FakePlayer p, java.util.function.Predicate<ItemStack> what) {
            int n = 0;
            for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
                ItemStack s = p.getInventory().getItem(i);
                if (!s.isEmpty() && what.test(s)) n += s.getCount();
            }
            return n;
        }
    }
}
