package com.rtshop.test;

import com.rtshop.land.LandData;
import com.rtshop.land.LandManager;
import com.rtshop.rules.LootRules;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import static com.rtshop.test.SelfTest.check;

/**
 * 3.94.2 자체 점검 (사용자 12-02 00:02 SP-1 "rough diamond를 diamond grinder에서 가공하는 방법이 막힌 이유를 찾아줘. 그리고 다시 허용하는 방법도"):
 * 모드팩에서 거친 다이아몬드를 다이아몬드 숫돌에 실제로 써 본다 — 토지 밖 / 남의 토지 / 운영자가 /rtshop plot use 로 풀어 준 뒤 / 주인.
 * 결과(12-02): 가공을 막는 규칙은 없고 토지 보호가 숫돌 사용을 막는 것이었다 — 숫돌을 풀어 주면 된다 (손에 든 아이템 사용 규칙과는 무관).
 * CP-1 (01:12): 조사대 나침반이 다녀온 곳을 퀘스트가 끝날 때까지 다시 가리키는가.
 */
final class Test3942 {
    private Test3942() {
    }

    static void run(MinecraftServer server, ServerLevel level, FakePlayer a) {
        SelfTest.section("3.94.2 (12-02: polishing on an opened grindstone, the survey compass points to visited places)");
        Test389.step("rough diamonds are polished on a diamond grindstone", () -> polish(server, level, a));
        Test389.step("the survey compass keeps pointing to a visited place until the quest is done", () -> compass(level, a));
        Test389.step("creatures kept from spawning are also removed when they are already in the world", () -> otters(level, a));
    }

    /** CP-1 (사용자 12-02 01:12 "퀘스트를 완료하지 않았으면 조사대 나침반이 위치를 계속해서 알려주게"). */
    private static void compass(ServerLevel level, FakePlayer a) {
        com.rtshop.quest.QuestManager.reset(a);
        com.rtshop.quest.QuestDef q = com.rtshop.quest.QuestDef.parse(com.google.gson.JsonParser.parseString(
                "{\"id\":\"t_compass3942\",\"giver\":\"quest_guide\",\"objectives\":[{\"type\":\"STRUCTURE\",\"target\":\"minecraft:stronghold\",\"text\":\"Hold\"},"
                        + "{\"type\":\"KILL\",\"target\":\"minecraft:zombie\",\"count\":3}],\"reward\":{\"gold\":1}}").getAsJsonObject());
        com.rtshop.quest.QuestManager.loaded().quests.put(q.id, q);
        double x = a.getX(), y = a.getY(), z = a.getZ();
        ItemStack held = a.getMainHandItem();
        Item compass = com.rtshop.item.ModItems.SURVEY_COMPASS.get();
        try {
            boolean took = com.rtshop.quest.QuestManager.accept(a, q.id, "quest_guide");
            String[] first = com.rtshop.item.SurveyCompassItem.pickTarget(a);
            // 그곳에 다녀왔다 (목표는 찼지만 퀘스트는 아직 끝나지 않았다)
            int[] pg = com.rtshop.quest.QuestManager.progressOf(a, q.id);
            if (pg != null) pg[0] = 1;
            com.rtshop.quest.QuestManager.rememberFound(a, q.id, 0);
            net.minecraft.nbt.CompoundTag place = com.rtshop.quest.QuestManager.foundPlace(a, q.id, 0);
            String[] again = com.rtshop.item.SurveyCompassItem.pickTarget(a);
            a.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(compass));
            a.getCooldowns().removeCooldown(compass);
            compass.use(level, a, InteractionHand.MAIN_HAND);
            String here = com.rtshop.item.SurveyCompassItem.lastKeyForTest;
            a.moveTo(x + 400, y, z, 0F, 0F);   // 멀리 떨어져서 다시 쓴다
            a.getCooldowns().removeCooldown(compass);
            compass.use(level, a, InteractionHand.MAIN_HAND);
            String far = com.rtshop.item.SurveyCompassItem.lastKeyForTest;
            a.moveTo(x, y, z, 0F, 0F);
            // 퀘스트를 그만두면(끝내면) 더는 가리키지 않는다
            com.rtshop.quest.QuestManager.abandon(a, q.id);
            String[] after = com.rtshop.item.SurveyCompassItem.pickTarget(a);
            boolean ok = took && first != null && "".equals(first[2]) && again != null && "1".equals(again[2]) && q.id.equals(again[3]) && "0".equals(again[4])
                    && place != null && place.getInt("x") == net.minecraft.util.Mth.floor(x) && "item.rtshop.survey_compass.again_here".equals(here)
                    && far.startsWith("item.rtshop.survey_compass.again") && !far.endsWith("_here") && !far.endsWith("_dim") && after == null;
            check("3.94.2 CP-1 the survey compass keeps pointing to a place already visited while its quest is not finished (the spot is remembered when the objective is met), "
                            + "and stops once the quest is over",
                    ok, "took " + took + " first " + (first == null ? "null" : first[2].isEmpty()) + " again " + (again == null ? "null" : again[2]) + " place " + place + " here " + here
                            + " far " + far + " after " + (after == null));
        } finally {
            a.moveTo(x, y, z, 0F, 0F);
            a.setItemInHand(InteractionHand.MAIN_HAND, held);
            a.getCooldowns().removeCooldown(compass);
            com.rtshop.quest.QuestManager.loaded().quests.remove(q.id);
            com.rtshop.quest.QuestManager.reset(a);
        }
    }

    /** OT-1 (사용자 12-02 01:24 "수달과 같은 동물들이 야생에서 아예 나오지 않도록"): 저절로 생기지 않게 한 생물은 이미 세계에 있던 것도 불러올 때 지운다. */
    private static void otters(ServerLevel level, FakePlayer a) {
        com.rtshop.rules.MobRules.Config c = com.rtshop.rules.MobRules.get();
        boolean def = com.rtshop.rules.MobRules.fresh().strictAllNoNatural;
        boolean was = c.strictAllNoNatural, hadCat = c.noNaturalSpawn.contains("minecraft:cat");
        List<net.minecraft.world.entity.Entity> made = new ArrayList<>();
        try {
            c.strictAllNoNatural = true;
            if (!hadCat) c.noNaturalSpawn.add("minecraft:cat");
            com.rtshop.rules.MobRules.strictSweep(0);
            net.minecraft.world.entity.EntityType<net.minecraft.world.entity.animal.Cat> C = net.minecraft.world.entity.EntityType.CAT;
            net.minecraft.world.entity.animal.Cat wild = C.create(level), pet = C.create(level), named = C.create(level);
            BlockPos at = a.blockPosition();
            int i = 0;
            for (net.minecraft.world.entity.animal.Cat k : List.of(wild, pet, named)) {
                k.moveTo(at.getX() + 30.5 + 20 * i++, at.getY() + 2, at.getZ() + 0.5, 0F, 0F);
                made.add(k);
            }
            pet.tame(a);
            named.setCustomName(net.minecraft.network.chat.Component.literal("Tom"));
            boolean strict = com.rtshop.rules.MobRules.strict(C) && !com.rtshop.rules.MobRules.strict(net.minecraft.world.entity.EntityType.COW);
            // 저장돼 있던 것을 불러오는 길
            for (net.minecraft.world.entity.Entity k : made) {
                com.rtshop.rules.MobRules.onStrictJoin(new net.minecraftforge.event.entity.EntityJoinLevelEvent(k, level, true));
            }
            int gone = com.rtshop.rules.MobRules.strictSweep(0);
            c.strictAllNoNatural = false;
            boolean off = !com.rtshop.rules.MobRules.strict(C) || c.strictNoWild.contains("minecraft:cat") || c.strictNoWild.contains("minecraft:*");
            check("3.94.2 OT-1 a creature that is kept from spawning on its own (the pet mods' animals, the pet gacha's creatures) is also removed when a wild one is already in the world "
                            + "and gets loaded; tamed and named ones stay; mob_rules.json strictAllNoNatural turns it off",
                    def && strict && gone == 1 && wild.isRemoved() && !pet.isRemoved() && !named.isRemoved() && off,
                    "default " + def + " strict " + strict + " gone " + gone + " wild " + wild.isRemoved() + " pet kept " + !pet.isRemoved() + " named kept " + !named.isRemoved() + " off " + off);
        } finally {
            c.strictAllNoNatural = was;
            if (!hadCat) c.noNaturalSpawn.remove("minecraft:cat");
            for (net.minecraft.world.entity.Entity k : made) k.discard();
        }

        // 모드팩: 진짜 수달 (Critters and Companions)
        net.minecraft.world.entity.EntityType<?> otter = ForgeRegistries.ENTITY_TYPES.getValue(new ResourceLocation("crittersandcompanions:otter"));
        String name = "3.94.2 OT-1 the real otter (only in the pack): a wild one loaded with the world is removed, a tamed one stays";
        if (otter == null || !ForgeRegistries.ENTITY_TYPES.containsKey(new ResourceLocation("crittersandcompanions:otter"))) {
            check(name, true, "(Critters and Companions not present)");
            return;
        }
        List<net.minecraft.world.entity.Entity> real = new ArrayList<>();
        String detail = "";
        boolean ok = false;
        try {
            // 그 모드의 생물이 모두 이 규칙을 타는가
            List<String> not = new ArrayList<>();
            int kinds = 0;
            for (net.minecraft.world.entity.EntityType<?> t : ForgeRegistries.ENTITY_TYPES) {
                ResourceLocation id = ForgeRegistries.ENTITY_TYPES.getKey(t);
                if (id == null || !id.getNamespace().equals("crittersandcompanions")) continue;
                net.minecraft.world.entity.Entity e = t.create(level);
                if (e instanceof net.minecraft.world.entity.Mob) {
                    kinds++;
                    if (!com.rtshop.rules.MobRules.strict(t)) not.add(id.getPath());
                }
                if (e != null) e.discard();
            }
            com.rtshop.rules.MobRules.strictSweep(0);
            BlockPos at = a.blockPosition();
            net.minecraft.world.entity.Entity wild = otter.create(level), fresh = otter.create(level), pet = otter.create(level);
            wild.moveTo(at.getX() + 26.5, at.getY() + 2, at.getZ() + 6.5, 0F, 0F);
            fresh.moveTo(at.getX() + 26.5, at.getY() + 2, at.getZ() + 10.5, 0F, 0F);
            pet.moveTo(at.getX() + 26.5, at.getY() + 2, at.getZ() + 40.5, 0F, 0F);
            real.addAll(List.of(wild, fresh, pet));
            boolean tamed = false;
            if (pet instanceof net.minecraft.world.entity.TamableAnimal t) {
                t.tame(a);
                tamed = true;
            }
            level.addFreshEntity(fresh);
            level.addFreshEntity(pet);
            com.rtshop.rules.MobRules.onStrictJoin(new net.minecraftforge.event.entity.EntityJoinLevelEvent(wild, level, true));
            int gone = com.rtshop.rules.MobRules.strictSweep(0);
            ok = not.isEmpty() && kinds > 0 && wild.isRemoved() && fresh.isRemoved() && (!tamed || !pet.isRemoved());
            detail = kinds + " kinds, not strict " + not + " | wild " + wild.isRemoved() + " fresh " + fresh.isRemoved() + " tamed " + tamed + " pet kept " + !pet.isRemoved() + " gone " + gone;
        } catch (Throwable t) {
            detail += " | " + t;
        } finally {
            for (net.minecraft.world.entity.Entity e : real) e.discard();
        }
        check(name, ok, detail);
    }

    private static FakePlayer other(ServerLevel level) {
        java.util.UUID id = java.util.UUID.nameUUIDFromBytes("rtshop:rtshop_test_use3942".getBytes(java.nio.charset.StandardCharsets.UTF_8));
        FakePlayer p = FakePlayerFactory.get(level, new com.mojang.authlib.GameProfile(id, "rtshop_test_use3942"));
        p.getInventory().clearContent();
        return p;
    }

    private static LandData.Land land(MinecraftServer server, ServerLevel level, FakePlayer owner, BlockPos at) {
        LandData data = LandData.get(server);
        LandData.Land l = data.createLand(owner.getUUID(), owner.getGameProfile().getName());
        LandData.Claim c = new LandData.Claim();
        c.dim = LandManager.dim(level);
        c.type = "land";
        c.x0 = at.getX() - 3;
        c.z0 = at.getZ() - 3;
        c.x1 = at.getX() + 3;
        c.z1 = at.getZ() + 3;
        c.y0 = at.getY() - 4;
        c.y1 = at.getY() + 8;
        data.addClaim(l, c);
        return l;
    }

    /** 거친 다이아몬드를 들고 숫돌을 눌러 본다: "결과 | 손에 남은 수 | 새로 생긴 것". 갈렸으면 앞에 OK. */
    private static String tryPolish(ServerLevel level, FakePlayer p, BlockPos pos, Item rough, boolean sneak) {
        AABB box = new AABB(pos).inflate(5);
        for (ItemEntity e : level.getEntitiesOfClass(ItemEntity.class, box)) e.discard();
        p.getInventory().clearContent();
        p.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 1.5, 180F, 0F);
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(rough, 8));
        p.setShiftKeyDown(sneak);
        String res;
        try {
            InteractionResult r = p.gameMode.useItemOn(p, level, p.getMainHandItem(), InteractionHand.MAIN_HAND,
                    new BlockHitResult(Vec3.atCenterOf(pos), Direction.SOUTH, pos, false));
            res = String.valueOf(r);
        } catch (Throwable t) {
            res = "error " + t;
        }
        p.setShiftKeyDown(false);
        int left = 0;
        Map<String, Integer> got = new TreeMap<>();
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
            ItemStack s = p.getInventory().getItem(i);
            if (s.isEmpty()) continue;
            if (s.is(rough)) left += s.getCount();
            else got.merge(String.valueOf(ForgeRegistries.ITEMS.getKey(s.getItem())), s.getCount(), Integer::sum);
        }
        for (ItemEntity e : level.getEntitiesOfClass(ItemEntity.class, box)) {
            got.merge(String.valueOf(ForgeRegistries.ITEMS.getKey(e.getItem().getItem())), e.getItem().getCount(), Integer::sum);
            e.discard();
        }
        p.getInventory().clearContent();
        boolean polished = left < 8 && !got.isEmpty();
        return (polished ? "OK " : "-- ") + res + " left " + left + " got " + got;
    }

    private static void polish(MinecraftServer server, ServerLevel level, FakePlayer a) {
        Block grind = ForgeRegistries.BLOCKS.getValue(new ResourceLocation("spelunkery:diamond_grindstone"));
        Item rough = ForgeRegistries.ITEMS.getValue(new ResourceLocation("spelunkery:rough_diamond"));
        String name = "3.94.2 SP-1 the real thing (only in the pack): a rough diamond held against Spelunkery's diamond grindstone is polished outside any land and on someone's land once the operator "
                + "opened the grindstone; before it is opened a visitor cannot";
        if (grind == null || grind == Blocks.AIR || rough == null || rough == Items.AIR) {
            check(name, true, "(Spelunkery not present)");
            return;
        }
        FakePlayer p = other(level);
        LandData data = LandData.get(server);
        String dim = LandManager.dim(level);
        BlockPos wild = a.blockPosition().offset(320, 3, 300), home = a.blockPosition().offset(300, 3, 320);
        List<String> out = new ArrayList<>();
        LandData.Land l = null;
        boolean okWild = false, okShut = false, okOpen = false, okOwner = false;
        try {
            for (BlockPos pos : List.of(wild, home)) {
                level.setBlock(pos.below(), Blocks.STONE.defaultBlockState(), 2);
                level.setBlock(pos, grind.defaultBlockState(), 3);
            }
            // 전리품 표가 주는 것 (우리 규칙을 켠 채 / 끈 채)
            ResourceLocation table = new ResourceLocation("spelunkery:gameplay/diamond_grindstone_polishing/rough_diamond");
            Map<String, LootRules.Stat> rolled = LootRules.sampleGather(level, table, 40, false);
            LootRules.gatherOff = true;
            Map<String, LootRules.Stat> raw;
            try {
                raw = LootRules.sampleGather(level, table, 40, false);
            } finally {
                LootRules.gatherOff = false;
            }
            out.add("table " + rolled.keySet() + " raw " + raw.keySet());
            String w = tryPolish(level, p, wild, rough, false);
            if (!w.startsWith("OK")) w += " / sneaking: " + tryPolish(level, p, wild, rough, true);
            okWild = w.contains("OK ");
            boolean sneak = !w.startsWith("OK") && okWild;
            out.add("wild " + w);
            l = land(server, level, a, home);
            String shut = tryPolish(level, p, home, rough, sneak);
            okShut = !shut.startsWith("OK");
            out.add("shut " + shut);
            data.setUsable(dim, home, true);
            String open = tryPolish(level, p, home, rough, sneak);
            okOpen = open.startsWith("OK");
            out.add("opened " + open);
            String own = tryPolish(level, a, home, rough, sneak);
            okOwner = own.startsWith("OK");
            out.add("owner " + own);
            a.getInventory().clearContent();
        } catch (Throwable t) {
            out.add("error " + t);
        } finally {
            data.setUsable(dim, home, false);
            for (BlockPos pos : List.of(wild, home)) {
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
                level.setBlock(pos.below(), Blocks.AIR.defaultBlockState(), 2);
            }
            if (l != null) data.removeLand(l);
        }
        check(name, okWild && okShut && okOpen && okOwner, "wild " + okWild + " shut " + okShut + " opened " + okOpen + " owner " + okOwner + " | " + String.join(" | ", out));
    }
}
