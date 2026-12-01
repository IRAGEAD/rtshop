package com.rtshop.test;

import com.rtshop.quest.QuestDef;
import com.rtshop.quest.QuestManager;
import com.rtshop.rules.ItemPolicy;
import com.rtshop.rules.LootRules;
import com.rtshop.rules.MobRules;
import com.rtshop.story.StagedStructures;
import com.rtshop.story.StorySeals;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import static com.rtshop.test.SelfTest.check;

/**
 * 3.92.0 자체 점검 (사용자 11-30 21:07 ~ 21:32):
 * B-1 · B-3 이야기 건축물의 단계별 생성이 새 월드의 첫 지형부터 걸리는가 · 모든 보스 자리에 잠금과 결계가 있는가,
 * L-1 야생의 상자 · L-2 펫 뽑기 목록의 생물 · (L-3 · L-4 는 SelfTest 의 스킬라 점검).
 */
final class Test392 {
    private Test392() {
    }

    static void run(MinecraftServer server, ServerLevel level, FakePlayer a, FakePlayer b, int gx, int y, int gz) {
        SelfTest.section("3.92.0 (11-30: B-1/B-3 staged structures and seals from the very first chunk, L-1 wild chests, L-2 pet-pool creatures)");
        Test389.step("staged structures are locked from the first chunk", () -> staged(server));
        Test389.step("every story boss place is staged and sealed", () -> audit(a));
        Test389.step("sealed summoning spots cannot be used", () -> sealedEntity(level, a, gx, y, gz));
        Test389.step("wild chests", () -> chests(server, level, a));
        Test389.step("pet-pool creatures do not spawn in the wild", Test392::pets);
        Test389.step("the spmovesets gacha shrine is gone from villages", () -> villages(server));
    }

    // ------------------------------------------------------------------ B-1 · B-3: 단계별 생성

    private static void staged(MinecraftServer server) {
        Set<String> def = StagedStructures.defaults().structures.keySet();
        List<String> old = List.of("mowziesmobs:wrought_chamber", "cataclysm:burning_arena", "minecraft:mansion", "my:own_structure");
        Set<String> up = StagedStructures.upgradedForTest(old, 1), same = StagedStructures.upgradedForTest(old, 2);
        check("3.92 B-1 the five Bosses'Rise places and the three sephirah arenas are staged too (23 structures); an old staged_structures.json gets them once and keeps its own lines",
                def.size() == 23 && def.containsAll(StagedStructures.ADDED_392) && StagedStructures.ADDED_392.size() == 8
                        && up.containsAll(StagedStructures.ADDED_392) && up.containsAll(old) && up.size() == 12 && same.size() == 4, def.size() + " " + up.size() + " " + same.size());
        // 이 서버가 켜질 때: 월드를 읽기 전에 이미 잠겨 있었는가 (새 월드의 스폰 둘레가 만들어지는 동안)
        check("3.92 B-3 while this server was starting (before the spawn area was generated) every staged structure was already locked",
                StagedStructures.preLocked >= def.size() && StagedStructures.askedWhileStarting >= 0,
                "preLocked=" + StagedStructures.preLocked + " asked=" + StagedStructures.askedWhileStarting + " blocked=" + StagedStructures.blockedWhileStarting);
        // 켜지는 동안의 잠금은 월드 데이터보다 앞선다 → 다 켜지면 풀린 목록으로 돌아간다 → 꺼지면 남지 않는다
        String id = "fdbosses:malkuth_arena";
        StagedStructures.resetForTest(server);
        boolean lockedFresh = StagedStructures.blocks(id) && StagedStructures.blocks("block_factorys_bosses:kraken_ship") && !StagedStructures.blocks("minecraft:village_plains");
        StagedStructures.unlock(server, id, null);
        boolean open = !StagedStructures.blocks(id);
        int keep = StagedStructures.preLocked;
        StagedStructures.onAboutToStart(null);
        boolean preLock = StagedStructures.blocks(id) && StagedStructures.preLocked >= def.size();
        StagedStructures.recompute(server);
        boolean back = !StagedStructures.blocks(id) && StagedStructures.blocks("fdbosses:geburah_arena");
        StagedStructures.onStopped(null);
        boolean cleared = !StagedStructures.blocks("fdbosses:geburah_arena");
        StagedStructures.preLocked = keep;
        StagedStructures.resetForTest(server);
        check("3.92 B-3 the start-up lock comes before the world's own list, gives way to it once the server is up, and does not leak into the next world",
                lockedFresh && open && preLock && back && cleared && StagedStructures.blocks(id), lockedFresh + " " + open + " " + preLock + " " + back + " " + cleared);
    }

    // ------------------------------------------------------------------ B-1: 보스 자리마다 잠금 + 결계 + 표식을 주는 걸음

    /** {결계, 표식을 주는 걸음(그 자리를 처음 찾아가는 퀘스트), 보스를 잠재우는 걸음} */
    private static final String[][] WALKS = {
            {"helvar", "story_2_06a", "story_2_06b"}, {"sirok", "story_2_09a", "story_2_09b"}, {"skor", "story_2_12", "story_2_13"},
            {"ashlord", "story_2_18a", "story_2_18b"}, {"nerakyss", "story_3_17", "story_3_20"}, {"chesed", "story_2_24c", "story_2_24f"},
            {"malkuth", "story_2_24j", "story_2_24m"}, {"geburah", "story_3_33a", "story_3_33c"}};

    private static void audit(FakePlayer a) {
        StorySeals c = StorySeals.get();
        Set<String> staged = StagedStructures.defaults().structures.keySet();
        List<String> bad = new ArrayList<>();
        List<String> order = new ArrayList<>(QuestManager.loaded().quests.keySet());
        boolean force = StorySeals.forceActiveForTest;
        StorySeals.forceActiveForTest = false;
        try {
            // 결계가 걸린 구조물은 모두 단계적으로 생기고, 결계는 모두 진짜로 켜져 있다 (표식을 주는 퀘스트가 있다)
            for (StorySeals.Seal s : StorySeals.defaults().values()) {
                if (s.byQuest) continue;   // 3.92.2: 바닐라의 큰 던전(고대 도시 등)은 생성은 그대로 두고 들어가는 것만 막는다
                for (String st : s.structures) if (!staged.contains(st)) bad.add(s.flag + ": " + st + " is not staged");
            }
            int on = 0;
            for (StorySeals.Seal s : c.seals.values()) {
                // 그 보스의 모드가 없으면 그 걸음(퀘스트)도 없어 결계가 꺼져 있다 (예: 환술사 모드가 없는 기본 시험) — 모드가 있을 때만 따진다
                String bm = s.bosses.isEmpty() ? "minecraft" : s.bosses.get(0).substring(0, s.bosses.get(0).indexOf(':'));
                if (StorySeals.active(s)) on++;
                else if (bm.equals("minecraft") || ModList.get().isLoaded(bm)) bad.add(s.id + ": the seal is off (no quest grants " + s.flag + ")");
            }
            SelfTest.info("3.92 B-1 seals that are on: " + on + " / " + c.seals.size());
            for (String[] w : WALKS) {
                StorySeals.Seal s = c.seals.get(w[0]);
                QuestDef visit = QuestManager.loaded().quests.get(w[1]), kill = QuestManager.loaded().quests.get(w[2]);
                if (s == null || visit == null || kill == null) {
                    bad.add(w[0] + ": missing seal or quest");
                    continue;
                }
                if (!visit.rewardFlags.contains(s.flag)) bad.add(w[1] + " does not grant " + s.flag);
                if (order.indexOf(w[1]) >= order.indexOf(w[2])) bad.add(w[1] + " is not before " + w[2]);
                if (s.structures.isEmpty() || s.bosses.isEmpty()) bad.add(w[0] + ": no structure or boss");
                String mod = s.bosses.get(0).substring(0, s.bosses.get(0).indexOf(':'));
                if (ModList.get().isLoaded(mod)) {   // 모드가 있을 때: 그 걸음이 정말 그 자리로 보내고, 뒤의 걸음이 정말 그 보스를 잡으라고 하는가
                    boolean leads = false, fights = false;
                    for (QuestDef.Objective ob : visit.objectives) leads |= ob.type == QuestDef.Type.STRUCTURE && s.structures.contains(ob.target);
                    for (QuestDef.Objective ob : kill.objectives) fights |= ob.type == QuestDef.Type.KILL && s.bosses.contains(ob.target);
                    if (!leads) bad.add(w[1] + " does not lead to " + s.structures);
                    if (!fights) bad.add(w[2] + " does not fight " + s.bosses.get(0));
                    for (String id : s.bosses) if (!ForgeRegistries.ENTITY_TYPES.containsKey(new ResourceLocation(id))) bad.add("no such entity " + id);
                }
            }
            check("3.92 B-1 every story boss place is staged and sealed, every seal is really on, and the walk that first leads there grants the seal's flag before the fight (23 seals)",
                    bad.isEmpty() && c.seals.size() >= 23, c.seals.size() + " " + bad);
            // 표식이 없으면 막히고, 그 자리를 찾아가는 걸음을 끝내면 열린다 · 이미 지나온 사람은 한 번 채워 준다
            StorySeals.forceActiveForTest = true;
            StorySeals.Seal mal = c.seals.get("malkuth");
            QuestManager.reset(a);
            com.rtshop.party.Party.clearForTest(a.server);
            boolean blocked = !StorySeals.passes(a, mal);
            QuestManager.forceComplete(a, "story_2_24j");
            boolean opened = StorySeals.passes(a, mal);
            QuestManager.setFlag(a, mal.flag, false);
            QuestManager.setFlag(a, "story_v12", false);
            boolean lost = !StorySeals.passes(a, mal);
            boolean migrated = QuestManager.migrateStory12(a), again = QuestManager.migrateStory12(a);
            boolean refilled = StorySeals.passes(a, mal);
            QuestManager.reset(a);
            // 그 자리로 보내는 걸음을 받은 사람은 밀려나지 않는다 (ledTo) — 다른 결계의 자리는 그대로 막힌다
            QuestManager.reset(a);
            boolean notLed = !StorySeals.ledTo(a, mal);
            QuestManager.forceCompleteChain(a, "story_2_24i");
            boolean took = QuestManager.accept(a, "story_2_24j", QuestManager.loaded().quests.get("story_2_24j").giver);
            boolean led = !ModList.get().isLoaded("fdbosses") || (took && StorySeals.ledTo(a, mal) && !StorySeals.passes(a, mal) && !StorySeals.ledTo(a, c.seals.get("geburah")));
            String ledDetail = notLed + " " + took + " " + led;
            QuestManager.reset(a);
            check("3.92 B-1 a player whose quest leads to a sealed place is not pushed out of it (still cannot fight there); other sealed places stay shut", notLed && led, ledDetail);
            // Q-1: 퀘스트 완료 명령어는 앞 단계까지 함께 끝낸다 (표식 포함)
            QuestManager.reset(a);
            int chain = QuestManager.forceCompleteChain(a, "story_2_24m");
            boolean chainOk = chain > 40 && QuestManager.isCompleted(a, "story_2_24m") && QuestManager.isCompleted(a, "story_2_24j") && QuestManager.isCompleted(a, "story_2_03")
                    && QuestManager.isCompleted(a, "story_1_01") && QuestManager.hasFlag(a, "seal_malkuth") && QuestManager.hasFlag(a, "seal_wroughtnaut") && QuestManager.hasFlag(a, "seal_helvar")
                    && !QuestManager.isCompleted(a, "story_3_33a") && !QuestManager.hasFlag(a, "seal_geburah")
                    && QuestManager.forceCompleteChain(a, "story_2_24m") == 0 && QuestManager.forceCompleteChain(a, "no_such_quest") == -1;
            QuestManager.reset(a);
            check("3.92 Q-1 the quest-complete command also completes every step before it (with their seal flags) and nothing after",
                    chainOk, chain + " " + chainOk);
            check("3.92 B-1 a new seal blocks until the walk that leads there is done; players who already walked it get the flag once (story_v12)",
                    blocked && opened && lost && migrated && !again && refilled, blocked + " " + opened + " " + lost + " " + migrated + " " + again + " " + refilled);
        } finally {
            StorySeals.forceActiveForTest = force;
        }
    }

    // ------------------------------------------------------------------ B-1: 눈을 바치는 소환 자리 (살아 있는 몹이 아닌 것)

    private static void sealedEntity(ServerLevel level, FakePlayer a, int gx, int y, int gz) {
        StorySeals.Seal s = new StorySeals.Seal();
        s.id = "t392";
        s.flag = "seal_t392";
        s.message = "t392";
        s.bosses.add("minecraft:boat");
        boolean force = StorySeals.forceActiveForTest;
        StorySeals.forceActiveForTest = true;
        StorySeals.putForTest(s);
        Entity boat = EntityType.BOAT.create(level);
        try {
            QuestManager.setFlag(a, s.flag, false);
            com.rtshop.party.Party.clearForTest(a.server);
            if (boat != null) {
                boat.moveTo(gx + 0.5, y + 2, gz + 0.5, 0F, 0F);
                level.addFreshEntity(boat);
            }
            AttackEntityEvent hit = new AttackEntityEvent(a, boat);
            StorySeals.onHitEntity(hit);
            PlayerInteractEvent.EntityInteract use = new PlayerInteractEvent.EntityInteract(a, InteractionHand.MAIN_HAND, boat);
            StorySeals.onUseEntity(use);
            boolean stopped = boat != null && StorySeals.ofEntity(boat) == s && hit.isCanceled() && use.isCanceled();
            QuestManager.setFlag(a, s.flag, true);
            AttackEntityEvent hit2 = new AttackEntityEvent(a, boat);
            StorySeals.onHitEntity(hit2);
            PlayerInteractEvent.EntityInteract use2 = new PlayerInteractEvent.EntityInteract(a, InteractionHand.MAIN_HAND, boat);
            StorySeals.onUseEntity(use2);
            boolean free = !hit2.isCanceled() && !use2.isCanceled();
            boolean spawners = StorySeals.get().seals.get("chesed").bosses.contains("fdbosses:chesed_boss_spawner")
                    && StorySeals.get().seals.get("malkuth").bosses.contains("fdbosses:malkuth_boss_spawner")
                    && StorySeals.get().seals.get("geburah").bosses.contains("fdbosses:geburah_boss_spawner");
            check("3.92 B-1 a sealed thing that is not a living mob (the sephirah summoning spots) cannot be used or hit without the flag, and can with it",
                    stopped && free && spawners, stopped + " " + free + " " + spawners);
        } finally {
            if (boat != null) boat.discard();
            QuestManager.setFlag(a, s.flag, false);
            StorySeals.removeForTest(s.id);
            StorySeals.forceActiveForTest = force;
        }
    }

    // ------------------------------------------------------------------ L-1: 야생의 상자

    private static void chests(MinecraftServer server, ServerLevel level, FakePlayer a) {
        ItemPolicy.Config d = ItemPolicy.Config.defaults();
        Item skill = ForgeRegistries.ITEMS.getValue(new ResourceLocation("epicfight:skillbook"));
        boolean rules = d.chestNoModGear && d.chestBan.contains("minecraft:enchanted_book") && d.chestBan.contains("epicfight:skillbook")
                && ItemPolicy.chestBanned(new ItemStack(Items.ENCHANTED_BOOK)) && !ItemPolicy.chestBanned(new ItemStack(Items.DIAMOND_SWORD))
                && !ItemPolicy.chestBanned(new ItemStack(Items.BOOK)) && !ItemPolicy.chestBanned(new ItemStack(Items.DIAMOND))
                && (skill == null || skill == Items.AIR || ItemPolicy.chestBanned(new ItemStack(skill)));
        // 운영자가 정한 보상 상자(나선 비경의 층 상자 rtshop_abyss:…) · 낚시 · 보상 표는 야생의 상자가 아니다
        LootParams chest0 = new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN, a.position()).create(LootContextParamSets.CHEST);
        for (String[] t : new String[][]{{"minecraft:chests/simple_dungeon", "1"}, {"fdbosses:chest/chesed_dungeon/base_chest", "1"}, {"rtshop_abyss:floor_1/chest_1", "0"},
                {"minecraft:gameplay/fishing/treasure", "0"}, {"some_mod:rewards/first_login", "0"}, {"minecraft:entities/zombie", "0"}}) {
            net.minecraft.world.level.storage.loot.LootContext lc = new net.minecraft.world.level.storage.loot.LootContext.Builder(chest0).create(null);
            lc.setQueriedLootTableId(new ResourceLocation(t[0]));
            if (LootRules.wildContainer(lc) != t[1].equals("1")) rules = false;
        }
        // 진짜 상자 전리품: 요새 도서관(인챈트 북이 가장 흔한 상자)을 40번 열어도 인챈트 북이 없다. 낚시 · 몹 드롭은 이 규칙을 타지 않는다
        LootParams chest = new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN, a.position()).create(LootContextParamSets.CHEST);
        LootTable lib = server.getLootData().getLootTable(new ResourceLocation("minecraft:chests/stronghold_library"));
        int before = LootRules.chestRemovedForTest, books = 0, items = 0;
        for (int i = 0; i < 40; i++) {
            for (ItemStack st : lib.getRandomItems(chest)) {
                items++;
                if (st.is(Items.ENCHANTED_BOOK)) books++;
            }
        }
        int removed = LootRules.chestRemovedForTest - before;
        // 모드 장비: 모드팩에서는 등록된 모드 장비(보스 아이템 포함)가 하나라도 걸리는지
        int gear = 0, modGear = 0;
        List<String> kept = new ArrayList<>();
        for (Item it : ForgeRegistries.ITEMS) {
            ResourceLocation id = ForgeRegistries.ITEMS.getKey(it);
            if (id == null || id.getNamespace().equals("minecraft") || id.getNamespace().equals("rtshop") || !ItemPolicy.gear(it)) continue;
            gear++;
            if (ItemPolicy.chestBanned(new ItemStack(it))) modGear++;
            else if (kept.size() < 8) kept.add(id.toString());
        }
        // L-6: 모드 아이템은 기본으로 막는다 — 남는 것은 퀘스트 아이템 · lootAllow · 효과 없는 음식 · 기능 없는 블록뿐
        int mod = 0, modOut = 0, wrong = 0;
        java.util.Map<String, Integer> keptByMod = new java.util.TreeMap<>();
        for (Item it : ForgeRegistries.ITEMS) {
            ResourceLocation id = ForgeRegistries.ITEMS.getKey(it);
            if (id == null || id.getNamespace().equals("minecraft") || id.getNamespace().equals("rtshop")) continue;
            mod++;
            ItemStack st = new ItemStack(it);
            if (ItemPolicy.chestBanned(st)) {
                modOut++;
            } else {
                keptByMod.merge(id.getNamespace(), 1, Integer::sum);
                if (!(MobRules.questItem(id.toString()) || ItemPolicy.lootSpared(st) || ItemPolicy.plain(it)) || ItemPolicy.gear(it)) wrong++;
            }
        }
        SelfTest.info("3.92 L-6 mod items in wild chests: " + modOut + " of " + mod + " are kept out; the rest (quest items, lootAllow, plain food and plain blocks) by mod: " + keptByMod);
        check("3.92 L-6 a mod item comes out of a wild chest only when a quest asks for it, lootAllow lists it, or it is plain food or a plain block (never gear)",
                d.chestOnlySafeModItems && d.chestKeepPlain && wrong == 0 && (mod == 0 || modOut > 0) && !ItemPolicy.plain(Items.DIAMOND_SWORD)
                        && ItemPolicy.plain(Items.BREAD) && ItemPolicy.plain(Items.STONE) && !ItemPolicy.plain(Items.CHEST) && !ItemPolicy.plain(Items.GOLDEN_APPLE),
                modOut + "/" + mod + " wrong=" + wrong);
        SelfTest.info("3.92 L-1 wild chests: " + items + " items from 40 stronghold libraries, " + removed + " removed by the chest rule, " + books + " enchanted books left; mod gear banned from chests "
                + modGear + " / " + gear + (kept.isEmpty() ? "" : " kept (lootAllow): " + kept));
        check("3.92 L-1 wild chests give no enchanted books, no Epic Fight skill books and no mod weapons or equipment (even boss items); vanilla gear and plain loot stay",
                rules && books == 0 && removed > 0 && items > 0 && modGear >= gear - kept.size() && (gear == 0 || modGear > 0),
                rules + " books=" + books + " removed=" + removed + " items=" + items + " gear=" + modGear + "/" + gear);
    }

    // ------------------------------------------------------------------ L-5: spmovesets 의 뽑기 성소 (마을에 붙는 가챠 구조물)

    private static void villages(MinecraftServer server) {
        com.google.gson.JsonObject over = com.google.gson.JsonParser.parseString("{\"type\":\"spmovesets:village\",\"biomes\":\"#minecraft:has_structure/village_desert\","
                + "\"max_distance_from_center\":80,\"project_start_to_heightmap\":\"WORLD_SURFACE_WG\",\"santuario\":\"desert\",\"size\":6,\"spawn_overrides\":{},"
                + "\"start_height\":{\"absolute\":0},\"start_pool\":\"minecraft:village/desert/town_centers\",\"step\":\"surface_structures\","
                + "\"terrain_adaptation\":\"beard_thin\",\"use_expansion_hack\":true}").getAsJsonObject();
        com.google.gson.JsonObject back = com.rtshop.story.StructureRarity.vanillaJigsaw(over, "spmovesets");
        boolean turned = back != null && back.get("type").getAsString().equals("minecraft:jigsaw") && !back.has("santuario") && back.size() == over.size() - 1
                && back.get("start_pool").getAsString().equals("minecraft:village/desert/town_centers")
                && com.rtshop.story.StructureRarity.vanillaJigsaw(over, "othermod") == null && com.rtshop.story.StructureRarity.vanillaJigsaw(back, "spmovesets") == null;
        var reg = server.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.STRUCTURE);
        List<String> notVanilla = new ArrayList<>();
        for (String v : List.of("village_desert", "village_plains", "village_savanna", "village_snowy", "village_taiga")) {
            var st = reg.get(new ResourceLocation("minecraft", v));
            if (st == null || st.getClass() != net.minecraft.world.level.levelgen.structure.structures.JigsawStructure.class) notVanilla.add(v + "=" + (st == null ? "null" : st.getClass().getName()));
        }
        boolean loaded = ModList.get().isLoaded("spmovesets");
        boolean packed = !loaded || com.rtshop.story.StructureRarity.LAST.keySet().stream().filter(k -> k.startsWith("minecraft:village_")).count() == 5;
        check("3.92 L-5 the five village structures are plain vanilla villages again (spmovesets's gacha shrine is not attached)" + (loaded ? "" : " [spmovesets not installed here]"),
                turned && notVanilla.isEmpty() && packed, turned + " " + notVanilla + " " + packed);
    }

    // ------------------------------------------------------------------ L-2: 펫 뽑기 목록의 생물

    private static void pets() {
        Set<String> pool = new LinkedHashSet<>(MobRules.petPool());
        List<String> free = new ArrayList<>();
        for (String id : pool) {
            EntityType<?> t = ForgeRegistries.ENTITY_TYPES.getValue(new ResourceLocation(id));
            if (t != null && ForgeRegistries.ENTITY_TYPES.containsKey(new ResourceLocation(id)) && !MobRules.noNaturalSpawn(t)) free.add(id);
        }
        SelfTest.info("3.92 L-2 pet-pool creatures kept from spawning on their own (" + pool.size() + "): " + String.join(", ", new ArrayList<>(pool).subList(0, Math.min(60, pool.size()))));
        check("3.92 L-2 every creature in the pet draw (wolves, cats, parrots and the mods' pets alike) no longer spawns on its own; cows and zombies still do",
                !pool.isEmpty() && free.isEmpty() && MobRules.fresh().petPoolNoNaturalSpawn
                        && !MobRules.noNaturalSpawn(EntityType.COW) && !MobRules.noNaturalSpawn(EntityType.ZOMBIE), pool.size() + " free=" + free);
    }
}
