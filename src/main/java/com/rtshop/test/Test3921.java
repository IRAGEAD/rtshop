package com.rtshop.test;

import com.rtshop.quest.QuestDef;
import com.rtshop.quest.QuestManager;
import com.rtshop.rules.MobRules;
import com.rtshop.story.StagedStructures;
import com.rtshop.story.StoryLockCheck;
import com.rtshop.story.StorySeals;
import com.rtshop.story.StructureRarity;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.MobSpawnSettings;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import static com.rtshop.test.SelfTest.check;

/**
 * 3.92.1 자체 점검 (사용자 12-01 06:34 ~ 06:38):
 * M-1 저절로 생기면 안 되는 생물이 바이옴의 스폰 목록에서 빠졌는가, R-1 이야기 잠금이 조용히 꺼져 있으면 알리는가 ·
 * 결계의 표식이 그 보스 · 그 자리의 걸음보다 앞에서 주어지는가 (선행 사슬로). M-2 · M-3 은 SelfTest 의 스킬라 · 뽑기 점검.
 */
final class Test3921 {
    private Test3921() {
    }

    static void run(MinecraftServer server, net.minecraft.server.level.ServerLevel level, FakePlayer a, int gx, int y, int gz) {
        SelfTest.section("3.92.1 (12-01: M-1 no wild pets in any biome's spawn list, R-1 story locks never fail silently)");
        Test389.step("pet creatures are gone from every biome's spawn list", () -> biomes(server));
        Test389.step("a strict no-wild creature that joins the world untamed is removed", () -> strict(level, a, gx, y, gz));
        Test389.step("tamed creatures and pets may be in the castle zone", () -> castlePets(level, a, gx, y, gz));
        Test389.step("vanilla story bosses are tied to the story", () -> vanillaBosses(server, level, a, gx, y, gz));
        Test389.step("Iron's Spells structures are switched off", Test3921::irons);
        Test389.step("story locks that are off or unearned are reported", () -> lockCheck(server, a));
        Test389.step("every seal flag comes before its boss and its place", Test3921::order);
        Test389.step("walks that work at a sealed place are led there", () -> placeWalks(a));
        Test389.step("the list of items that chests and mobs really give is written", () -> lootList(level));
    }

    // ------------------------------------------------------------------ M-1

    private static void biomes(MinecraftServer server) {
        Set<String> want = new TreeSet<>();
        MobRules.Config mr = MobRules.get();
        for (ResourceLocation id : ForgeRegistries.ENTITY_TYPES.getKeys()) {
            if (mr.noNaturalSpawn.contains(id.toString()) || mr.noNaturalSpawn.contains(id.getNamespace() + ":*")) want.add(id.toString());
        }
        want.add("minecraft:wolf");
        Set<String> left = new TreeSet<>();
        int biomes = 0, entries = 0;
        var reg = server.registryAccess().registryOrThrow(Registries.BIOME);
        for (Biome b : reg) {
            biomes++;
            for (MobCategory cat : MobCategory.values()) {
                for (MobSpawnSettings.SpawnerData sd : b.getMobSettings().getMobs(cat).unwrap()) {
                    entries++;
                    ResourceLocation id = ForgeRegistries.ENTITY_TYPES.getKey(sd.type);
                    if (id != null && (StructureRarity.NO_WILD.contains(id.toString()) || MobRules.noNaturalSpawn(sd.type))) left.add(id + " in " + reg.getKey(b));
                }
            }
        }
        boolean hamsters = true;
        for (String id : want) if (id.startsWith("adorablehamsterpets:")) hamsters &= StructureRarity.NO_WILD.contains(id) && MobRules.noNaturalSpawn(ForgeRegistries.ENTITY_TYPES.getValue(new ResourceLocation(id)));
        SelfTest.info("3.92.1 M-1 creatures taken out of the biome spawn lists (" + StructureRarity.NO_WILD.size() + "): " + String.join(", ", StructureRarity.NO_WILD)
                + " — " + biomes + " biomes, " + entries + " spawn entries left");
        check("3.92.1 M-1 no biome's spawn list holds a creature that must not spawn on its own (the hamster mod's, the pet mods', wolves, cats, parrots) — and cows are still there",
                StructureRarity.NO_WILD.containsAll(want) && left.isEmpty() && hamsters && biomes > 0 && entries > 0 && !MobRules.noNaturalSpawn(EntityType.COW)
                        && !StructureRarity.NO_WILD.contains("minecraft:cow"), StructureRarity.NO_WILD.size() + " left=" + new ArrayList<>(left).subList(0, Math.min(6, left.size())));
    }

    // ------------------------------------------------------------------ M-1: 모드가 제 소환기로 직접 넣는 야생 (스폰 이벤트를 거치지 않는 길)

    private static void strict(net.minecraft.server.level.ServerLevel level, FakePlayer a, int gx, int y, int gz) {
        MobRules.Config c = MobRules.get();
        boolean def = MobRules.fresh().strictNoWild.contains("adorablehamsterpets:*");
        boolean had = c.strictNoWild.contains("minecraft:wolf");
        if (!had) c.strictNoWild.add("minecraft:wolf");
        List<net.minecraft.world.entity.Entity> made = new ArrayList<>();
        MobRules.strictSweep(0);   // 3.94.2: 앞의 점검이 남긴 것부터 비운다 (이제 펫 뽑기의 생물이 모두 이 규칙을 탄다)
        try {
            // 모드의 소환기가 하는 대로: 만들어서 그냥 세계에 넣는다 (스폰 이벤트 없음)
            net.minecraft.world.entity.animal.Wolf wild = EntityType.WOLF.create(level), pet = EntityType.WOLF.create(level), egg = EntityType.WOLF.create(level),
                    gacha = EntityType.WOLF.create(level), late = EntityType.WOLF.create(level);
            int i = 0;
            for (net.minecraft.world.entity.animal.Wolf w : List.of(wild, pet, egg, gacha, late)) {
                w.moveTo(gx + 0.5 + i++, y + 2, gz + 0.5, 0F, 0F);
                made.add(w);
            }
            pet.tame(a);
            net.minecraftforge.event.ForgeEventFactory.onFinalizeSpawn(egg, level, level.getCurrentDifficultyAt(egg.blockPosition()), net.minecraft.world.entity.MobSpawnType.SPAWN_EGG, null, null);
            gacha.addTag(com.rtshop.item.PetSummonItem.PET_TAG);
            for (net.minecraft.world.entity.Entity w : made) level.addFreshEntity(w);
            late.tame(a);   // 넣은 뒤에 주인을 적는 모드
            int before = MobRules.strictBlockedForTest;
            int early = MobRules.strictSweep(1_000_000);   // 아직 때가 안 됨
            int gone = MobRules.strictSweep(0);
            boolean cows = !MobRules.strict(EntityType.COW);
            check("3.92.1 M-1 a strict no-wild creature put straight into the world (a mod's own spawner, no spawn event) is removed a moment later; tamed, late-tamed, spawn-egg and gacha ones stay (default list: the hamster mod)",
                    def && early == 0 && gone == 1 && MobRules.strictBlockedForTest == before + 1 && wild.isRemoved() && !pet.isRemoved() && !egg.isRemoved() && !gacha.isRemoved()
                            && !late.isRemoved() && cows,
                    def + " " + early + " " + gone + " " + wild.isRemoved() + " " + pet.isRemoved() + " " + egg.isRemoved() + " " + gacha.isRemoved() + " " + late.isRemoved());
        } finally {
            for (net.minecraft.world.entity.Entity w : made) w.discard();
            if (!had) c.strictNoWild.remove("minecraft:wolf");
        }
    }

    // ------------------------------------------------------------------ P-1: 성 영역의 펫

    /** 제 방식으로 길들인 모드 생물 흉내: OwnableEntity 도 말도 아니지만 isTamed() 가 있다. */
    public static final class OddPet extends net.minecraft.world.entity.animal.Cow {
        public boolean tamed;

        public OddPet(net.minecraft.world.level.Level level) {
            super(EntityType.COW, level);
        }

        public boolean isTamed() {
            return tamed;
        }
    }

    private static void castlePets(net.minecraft.server.level.ServerLevel level, FakePlayer a, int gx, int y, int gz) {
        net.minecraft.world.entity.animal.Wolf wolf = EntityType.WOLF.create(level);
        net.minecraft.world.entity.animal.Cow cow = EntityType.COW.create(level);
        net.minecraft.world.entity.animal.horse.Horse horse = EntityType.HORSE.create(level), wildHorse = EntityType.HORSE.create(level);
        OddPet odd = new OddPet(level), oddWild = new OddPet(level);
        odd.tamed = true;
        horse.setTamed(true);
        boolean pool = MobRules.petPool().contains("minecraft:wolf");
        // 자리와 상관없이 그 생물만 보고: 펫 목록의 생물(주인 표시가 없어도) · 길들인 말 · 제 방식으로 길들인 모드 생물은 남고, 소 · 길들이지 않은 말은 아니다
        check("3.92.1 P-1 in the castle zone pets stay: creatures of the pet draw and pet mods even without an owner mark, tamed horses, and mod creatures tamed in their own way; a plain cow or an untamed horse does not",
                pool && com.rtshop.land.ZoneCreatures.keep(wolf) && com.rtshop.land.ZoneCreatures.keep(horse) && com.rtshop.land.ZoneCreatures.keep(odd)
                        && !com.rtshop.land.ZoneCreatures.keep(cow) && !com.rtshop.land.ZoneCreatures.keep(wildHorse) && !com.rtshop.land.ZoneCreatures.keep(oddWild)
                        && com.rtshop.land.ZoneCreatures.tamedSomehow(odd) && !com.rtshop.land.ZoneCreatures.tamedSomehow(cow),
                pool + " wolf " + com.rtshop.land.ZoneCreatures.keep(wolf) + " horse " + com.rtshop.land.ZoneCreatures.keep(horse) + " odd " + com.rtshop.land.ZoneCreatures.keep(odd)
                        + " cow " + com.rtshop.land.ZoneCreatures.keep(cow) + " wildHorse " + com.rtshop.land.ZoneCreatures.keep(wildHorse) + " oddWild " + com.rtshop.land.ZoneCreatures.keep(oddWild));
    }

    // ------------------------------------------------------------------ D-1: 상자 · 몹 드랍으로 나오는 아이템 목록

    private static void lootList(net.minecraft.server.level.ServerLevel level) {
        int[] n;
        long t0 = System.currentTimeMillis();
        try {
            n = com.rtshop.rules.LootRules.exportItems(level, 150);
        } catch (Throwable t) {
            check("3.92.1 D-1 config/rtshop/export/loot_items.txt lists what wild chests, mobs and bosses really give", false, t.toString());
            return;
        }
        java.nio.file.Path f = net.minecraftforge.fml.loading.FMLPaths.CONFIGDIR.get().resolve("rtshop").resolve("export").resolve("loot_items.txt");
        boolean ok = false;
        // 끝에서 끝까지: 다른 모드의 수정자가 뒤에 더한 것까지 포함해, 상자에서 나온 것 가운데 금지된 것이 하나도 없어야 한다
        List<String> leaked = new ArrayList<>();
        try {
            List<String> lines = java.nio.file.Files.readAllLines(f);
            ok = lines.size() > 20;
            boolean inChests = false;
            for (String l : lines) {
                if (l.startsWith("## 1.")) inChests = true;
                else if (l.startsWith("## 2.")) inChests = false;
                int cut = l.indexOf(" — ");
                if (!inChests || cut <= 0 || l.startsWith("#")) continue;
                ResourceLocation id = ResourceLocation.tryParse(l.substring(0, cut));
                net.minecraft.world.item.Item it = id == null ? null : ForgeRegistries.ITEMS.getValue(id);
                if (it == null || it == net.minecraft.world.item.Items.AIR) continue;
                net.minecraft.world.item.ItemStack st = new net.minecraft.world.item.ItemStack(it);
                if (com.rtshop.rules.ItemPolicy.chestBanned(st) || com.rtshop.rules.ItemPolicy.lootBanned(st, false)) leaked.add(id.toString());
            }
        } catch (Throwable ignored) {
        }
        check("3.92.1 D-1 config/rtshop/export/loot_items.txt lists what wild chests, mobs and bosses really give — and nothing banned comes out of a wild chest, even what other mods' loot modifiers add (our rules run last)",
                ok && leaked.isEmpty() && n[0] > 10 && n[1] > 10,
                n[0] + " chest items, " + n[1] + " mob items, " + n[2] + " boss items in " + (System.currentTimeMillis() - t0) + " ms; leaked " + leaked.size() + " " + leaked.subList(0, Math.min(12, leaked.size())));
    }

    // ------------------------------------------------------------------ R-1: 1장의 바닐라 보스 (위더 · 워든 · 엔드)

    private static void vanillaBosses(MinecraftServer server, net.minecraft.server.level.ServerLevel level, FakePlayer a, int gx, int y, int gz) {
        StorySeals c = StorySeals.get();
        StorySeals.Seal wither = c.seals.get("wither"), warden = c.seals.get("warden"), end = c.seals.get("end");
        boolean force = StorySeals.forceActiveForTest;
        StorySeals.forceActiveForTest = true;
        try {
            if (wither == null || warden == null || end == null) {
                check("3.92.1 R-1 the wither, the warden and the End are tied to the story", false, "missing seal");
                return;
            }
            QuestManager.reset(a);
            com.rtshop.party.Party.clearForTest(server);
            boolean shape = wither.byQuest && wither.noSummon && warden.byQuest && warden.noSummon && end.byQuest && end.dimension.equals("minecraft:the_end")
                    && StorySeals.questsOf(wither).contains("story_1_21") && StorySeals.questsOf(warden).contains("story_1_34") && StorySeals.questsOf(end).contains("story_1_37")
                    && StorySeals.ofEntity(EntityType.WITHER.create(level)) == wither && StorySeals.ofEntity(EntityType.WARDEN.create(level)) == warden;
            boolean shut = !StorySeals.passes(a, wither) && !StorySeals.passes(a, warden) && !StorySeals.passes(a, end);
            // 엔드: 그리로 가라는 걸음(1_37)을 받으면 열린다 — 그 앞 걸음까지 끝낸 것으로는 열리지 않는다
            int gate0 = StorySeals.gateBlockedForTest;
            net.minecraftforge.event.entity.EntityTravelToDimensionEvent go = new net.minecraftforge.event.entity.EntityTravelToDimensionEvent(a, net.minecraft.world.level.Level.END);
            StorySeals.onTravel(go);
            net.minecraftforge.event.entity.EntityTravelToDimensionEvent nether = new net.minecraftforge.event.entity.EntityTravelToDimensionEvent(a, net.minecraft.world.level.Level.OVERWORLD);
            StorySeals.onTravel(nether);   // 3.92.2 부터 지옥도 잠긴다 — 잠기지 않은 차원(오버월드)은 그대로
            boolean gate = go.isCanceled() && !nether.isCanceled() && StorySeals.gateBlockedForTest == gate0 + 1;
            QuestManager.forceCompleteChain(a, "story_1_20");
            boolean after20 = !StorySeals.passes(a, wither) && !StorySeals.passes(a, end);
            boolean took21 = QuestManager.accept(a, "story_1_21", QuestManager.loaded().quests.get("story_1_21").giver);
            boolean witherOpen = took21 && StorySeals.passes(a, wither) && !StorySeals.passes(a, warden) && !StorySeals.passes(a, end);
            QuestManager.forceCompleteChain(a, "story_1_36");
            boolean took37 = QuestManager.accept(a, "story_1_37", QuestManager.loaded().quests.get("story_1_37").giver);
            net.minecraftforge.event.entity.EntityTravelToDimensionEvent go2 = new net.minecraftforge.event.entity.EntityTravelToDimensionEvent(a, net.minecraft.world.level.Level.END);
            StorySeals.onTravel(go2);
            boolean endOpen = took37 && StorySeals.passes(a, end) && StorySeals.passes(a, warden) && !go2.isCanceled();
            QuestManager.reset(a);
            check("3.92.1 R-1 the wither, the warden and the End are tied to the story: shut for a new player, the End portal turns them back, each opens when its own walk is taken (wither 1_21, warden 1_34, End 1_37) and not before",
                    shape && shut && gate && after20 && witherOpen && endOpen,
                    shape + " " + shut + " " + gate + " " + after20 + " " + took21 + "/" + witherOpen + " " + took37 + "/" + endOpen);
            // 옛 seals.json 에도 들어간다 (없는 결계는 이름으로 채운다) · 다른 차원(나선 비경 등)의 같은 몹은 건드리지 않는다
            check("3.92.1 R-1 the three seals are in the defaults (an installed seals.json gets missing seals by name), 30 seals in all (3.92.2 adds four)",
                    StorySeals.defaults().keySet().containsAll(List.of("wither", "warden", "end")) && StorySeals.defaults().size() == 30, StorySeals.defaults().size());
        } finally {
            StorySeals.forceActiveForTest = force;
            QuestManager.reset(a);
        }
    }

    private static void irons() {
        StructureRarity d = StructureRarity.load();
        StructureRarity up = StructureRarity.upgradedForTest(List.of("spmovesets"), 3), same = StructureRarity.upgradedForTest(List.of("spmovesets"), 4);
        boolean loaded = net.minecraftforge.fml.ModList.get().isLoaded("irons_spellbooks");
        long off = StructureRarity.LAST.entrySet().stream().filter(e -> e.getKey().startsWith("irons_spellbooks:") && "off".equals(e.getValue())).count();
        SelfTest.info("3.92.1 R-1 Iron's Spells structure sets switched off: " + off);
        check("3.92.1 R-1 Iron's Spells structures (the bosses outside the story) are switched off; an older structures.json gets the line once" + (loaded ? "" : " [mod not installed here]"),
                d.off.contains("irons_spellbooks") && up.off.contains("irons_spellbooks") && !same.off.contains("irons_spellbooks") && (!loaded || off >= 5), d.off + " off sets=" + off);
    }

    // ------------------------------------------------------------------ R-1: 조용히 꺼진 잠금

    private static void lockCheck(MinecraftServer server, FakePlayer a) {
        boolean force = StorySeals.forceActiveForTest;
        StorySeals.forceActiveForTest = false;
        try {
            // 모드가 없는 기본 시험에서도 돌도록: 본편에서 바닐라 건축물로 보내는 첫 걸음을 찾아 그 건축물을 잠깐 목록에 넣는다
            String walk = null, place = null;
            for (QuestDef q : QuestManager.loaded().quests.values()) {
                if (!q.id.startsWith("story_")) continue;
                for (QuestDef.Objective ob : q.objectives) {
                    if (walk == null && ob.type == QuestDef.Type.STRUCTURE && ob.target.startsWith("minecraft:") && !ob.target.startsWith("minecraft:#")
                            && !StagedStructures.get().structures.containsKey(ob.target)) {
                        walk = q.id;
                        place = ob.target;
                    }
                }
            }
            if (walk == null) {
                check("3.92.1 R-1 story locks never fail silently (no vanilla story place found to test with)", false);
                return;
            }
            String other = "cataclysm:burning_arena";
            StagedStructures.get().structures.put(place, "");
            QuestManager.reset(a);
            StagedStructures.resetForTest(server);
            List<String[]> clean = StoryLockCheck.problems(server);
            // ① 누구도 진행하지 않았는데 풀린 곳 (unlock all 을 쓴 월드)
            StagedStructures.unlock(server, place, null);
            StagedStructures.unlock(server, other, null);
            List<String> free = StagedStructures.unearned(server);
            List<String[]> warned = StoryLockCheck.problems(server);
            // ② 진행해서 풀린 곳은 따지지 않는다
            QuestManager.forceCompleteChain(a, walk);
            List<String> afterWalk = StagedStructures.unearned(server);
            int relocked = StagedStructures.relock(server);
            boolean back = StagedStructures.blocks(other) && !StagedStructures.blocks(place) && StagedStructures.unearned(server).isEmpty();
            QuestManager.reset(a);
            StagedStructures.resetForTest(server);
            // ③ 꺼 둔 설정
            StagedStructures.get().enabled = false;
            StorySeals.get().enabled = false;
            List<String[]> off = StoryLockCheck.problems(server);
            StagedStructures.get().enabled = true;
            StorySeals.get().enabled = true;
            StagedStructures.get().structures.remove(place);
            StagedStructures.recompute(server);
            check("3.92.1 R-1 story locks never fail silently: nothing is reported on a healthy world; structures unlocked without anyone's progress, a disabled staged list and disabled seals are each reported; /rtshop staged relock locks the unearned ones only",
                    clean.isEmpty() && free.size() == 2 && warned.size() == 1 && warned.get(0)[0].contains("relock") && warned.get(0)[1].contains("relock")
                            && afterWalk.size() == 1 && afterWalk.get(0).equals(other) && relocked == 1 && back && off.size() == 2
                            && StoryLockCheck.problems(server).isEmpty(),
                    walk + " " + place + " " + clean.size() + " " + free + " " + warned.size() + " " + afterWalk + " " + relocked + " " + back + " " + off.size());
        } finally {
            StorySeals.forceActiveForTest = force;
            StagedStructures.get().enabled = true;
            StorySeals.get().enabled = true;
            StagedStructures.get().structures.keySet().removeIf(k -> !StagedStructures.defaults().structures.containsKey(k) && k.startsWith("minecraft:"));
            QuestManager.reset(a);
            StagedStructures.resetForTest(server);
        }
    }

    // ------------------------------------------------------------------ R-1: 표식은 그 보스 · 그 자리의 걸음보다 앞에서 (선행 사슬로)

    private static Set<String> ancestors(String id, Map<String, Set<String>> memo) {
        Set<String> s = memo.get(id);
        if (s != null) return s;
        s = new HashSet<>();
        memo.put(id, s);
        QuestDef q = QuestManager.loaded().quests.get(id);
        if (q != null) {
            for (String r : q.requires) {
                s.add(r);
                s.addAll(ancestors(r, memo));
            }
        }
        return s;
    }

    /**
     * 3.92.1 에서 찾은 막다른 길: 4장의 「못 자국」(4_02a) 같은 걸음은 구조물 목표 없이 결계가 걸린 건축물 안을 살펴보라고 하고, 표식은 뒤 걸음(4_04)에서야 받는다 —
     * 결계가 밀어내 끝낼 수 없었다. 그 자리에서 할 일(목표의 @자리)이 있는 걸음을 받은 사람은 그 자리로 보낸 것으로 친다.
     */
    private static void placeWalks(FakePlayer a) {
        boolean force = StorySeals.forceActiveForTest;
        StorySeals.forceActiveForTest = true;
        try {
            // 모드가 없어도: 1_17 은 지옥 요새의 막사를 살펴보라고만 한다 (구조물 목표 없음)
            QuestManager.reset(a);
            boolean before = !QuestManager.questLeadsTo(a, "minecraft:fortress");
            QuestManager.forceCompleteChain(a, "story_1_16");
            boolean took = QuestManager.accept(a, "story_1_17", QuestManager.loaded().quests.get("story_1_17").giver);
            boolean led = took && QuestManager.questLeadsTo(a, "minecraft:fortress") && !QuestManager.questLeadsTo(a, "minecraft:stronghold");
            // 모드팩에서: 4_03 (식은 화로 — 4.8.0 전에는 4_02a 망치걸이) 를 받은 사람은 영혼 대장간(네더라이트 괴수의 자리)에서 밀려나지 않는다 — 표식은 아직 없고, 싸울 수도 없다
            String detail = before + " " + took + " " + led;
            boolean ch4 = true;
            StorySeals.Seal mon = StorySeals.get().seals.get("netherite_monstrosity");
            if (net.minecraftforge.fml.ModList.get().isLoaded("cataclysm") && mon != null) {
                QuestManager.reset(a);
                com.rtshop.party.Party.clearForTest(a.server);
                QuestManager.forceCompleteChain(a, "story_4_02");
                boolean took4 = QuestManager.accept(a, "story_4_03", QuestManager.loaded().quests.get("story_4_03").giver);
                ch4 = took4 && StorySeals.ledTo(a, mon) && !StorySeals.passes(a, mon) && !StorySeals.ledTo(a, StorySeals.get().seals.get("ignis"));
                detail += " ch4 " + took4 + "/" + ch4;
            }
            QuestManager.reset(a);
            check("3.92.1 R-1 a walk that only has things to do at a sealed place (no 'go there' goal, flag not yet given — chapter 4's 4_03 and the like) still counts as leading there, so the seal does not push the player out",
                    before && led && ch4, detail);
        } finally {
            StorySeals.forceActiveForTest = force;
            QuestManager.reset(a);
        }
    }

    private static void order() {
        Map<String, Set<String>> memo = new HashMap<>();
        Map<String, List<String>> grants = new HashMap<>();
        for (QuestDef q : QuestManager.loaded().quests.values()) for (String f : q.rewardFlags) grants.computeIfAbsent(f, k -> new ArrayList<>()).add(q.id);
        List<String> bad = new ArrayList<>();
        int fights = 0, visits = 0;
        for (StorySeals.Seal s : StorySeals.get().seals.values()) {
            List<String> from = grants.get(s.flag);
            if (from == null) continue;   // 퀘스트가 아닌 길로 얻는 표식(스킬라의 단서) · 그 모드가 없는 결계
            for (QuestDef q : QuestManager.loaded().quests.values()) {
                boolean kills = false, here = false, leads = false;
                for (QuestDef.Objective ob : q.objectives) {
                    kills |= ob.type == QuestDef.Type.KILL && s.bosses.contains(ob.target);
                    here |= s.structures.contains(ob.target) || s.structures.contains(ob.at);
                    leads |= ob.type == QuestDef.Type.STRUCTURE && s.structures.contains(ob.target) || s.structures.contains(ob.at);   // 그 자리에서 할 일이 있으면 그 걸음이 보낸 것 (questLeadsTo)
                }
                if (!kills && !here) continue;
                boolean before = false;
                Set<String> anc = ancestors(q.id, memo);
                for (String g : from) before |= anc.contains(g);
                if (kills) {
                    fights++;
                    if (!before) bad.add(q.id + " fights " + s.id + " before " + s.flag);
                }
                if (here) {
                    visits++;
                    if (!before && !leads) bad.add(q.id + " works at " + s.id + "'s place without the flag or a lead there");
                }
            }
        }
        // 본편은 한 줄이다: 표식 · 모드 조건이 없고, 줄기에서 벗어난 걸음은 다른 걸음을 막지 않는다
        int story = 0;
        List<String> roots = new ArrayList<>();
        for (QuestDef q : QuestManager.loaded().quests.values()) {
            if (!q.id.startsWith("story_")) continue;
            story++;
            if (!q.requiresFlags.isEmpty() || !q.blockedByFlags.isEmpty() || !q.mod.isEmpty()) bad.add(q.id + " has a flag or mod condition on the main line");
            for (String r : q.requires) if (!QuestManager.loaded().quests.containsKey(r)) bad.add(q.id + " requires a missing quest " + r);
            if (q.requires.isEmpty()) roots.add(q.id);
        }
        if (roots.size() != 1) bad.add("the main story has " + roots.size() + " first steps " + roots);
        check("3.92.1 R-1 every quest that fights a sealed boss or works at a sealed place comes after the quest that grants the seal's flag (or itself leads there), and the main story is one unbroken line",
                bad.isEmpty() && story > 150, "fights=" + fights + " visits=" + visits + " story=" + story + " " + bad);
    }
}
