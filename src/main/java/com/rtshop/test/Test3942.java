package com.rtshop.test;

import com.rtshop.land.LandData;
import com.rtshop.land.LandEvents;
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
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import static com.rtshop.test.SelfTest.check;

/**
 * 3.94.2 자체 점검 (사용자 12-02 00:02 SP-1 "rough diamond를 diamond grinder에서 가공하는 방법이 막힌 이유를 찾아줘. 그리고 다시 허용하는 방법도"):
 * 운영자가 /rtshop plot use 로 풀어 준 블록에는 손에 든 것을 쓰는 것도 되는가 (놓거나 붓거나 불을 붙이는 것은 여전히 막히는가),
 * 모드팩에서는 거친 다이아몬드를 다이아몬드 숫돌에 실제로 써 본다 — 토지 밖 / 남의 토지 / 풀어 준 뒤(옛 규칙 · 새 규칙).
 */
final class Test3942 {
    private Test3942() {
    }

    static void run(MinecraftServer server, ServerLevel level, FakePlayer a) {
        SelfTest.section("3.94.2 (12-02: a hand-held item used on a block the operator opened)");
        Test389.step("items can be used on an opened block", () -> opened(server, level, a));
        Test389.step("rough diamonds are polished on a diamond grindstone", () -> polish(server, level, a));
        Test389.step("the survey compass keeps pointing to a visited place until the quest is done", () -> compass(level, a));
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

    /** {취소됨, 블록 사용 막힘, 아이템 사용 막힘} */
    private static boolean[] click(FakePlayer p, BlockPos pos, ItemStack hand) {
        p.setItemInHand(InteractionHand.MAIN_HAND, hand);
        PlayerInteractEvent.RightClickBlock ev = new PlayerInteractEvent.RightClickBlock(p, InteractionHand.MAIN_HAND, pos,
                new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false));
        LandEvents.onRightClickBlock(ev);
        p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        return new boolean[]{ev.isCanceled(), ev.getUseBlock() == Event.Result.DENY, ev.getUseItem() == Event.Result.DENY};
    }

    private static void opened(MinecraftServer server, ServerLevel level, FakePlayer a) {
        FakePlayer p = other(level);
        LandData data = LandData.get(server);
        String dim = LandManager.dim(level);
        BlockPos pos = a.blockPosition().offset(300, 3, 300);
        LandData.Land l = land(server, level, a, pos);
        level.setBlock(pos.below(), Blocks.STONE.defaultBlockState(), 2);
        level.setBlock(pos, Blocks.GRINDSTONE.defaultBlockState(), 2);
        try {
            boolean[] shut = click(p, pos, new ItemStack(Items.STICK));
            data.setUsable(dim, pos, true);
            boolean[] stick = click(p, pos, new ItemStack(Items.STICK)), block = click(p, pos, new ItemStack(Items.COBBLESTONE)), bucket = click(p, pos, new ItemStack(Items.WATER_BUCKET)),
                    flint = click(p, pos, new ItemStack(Items.FLINT_AND_STEEL)), egg = click(p, pos, new ItemStack(Items.COW_SPAWN_EGG)), bare = click(p, pos, ItemStack.EMPTY);
            boolean[] next = click(p, pos.east(), new ItemStack(Items.STICK));   // 풀어 준 자리 바로 옆은 그대로 막힌다
            LandEvents.usableItemUseOffForTest = true;
            boolean[] old;
            try {
                old = click(p, pos, new ItemStack(Items.STICK));
            } finally {
                LandEvents.usableItemUseOffForTest = false;
            }
            boolean[] owner = click(a, pos, new ItemStack(Items.COBBLESTONE));
            boolean ok = (shut[0] || (shut[1] && shut[2]))
                    && !stick[0] && !stick[1] && !stick[2] && !bare[0] && !bare[1]
                    && block[2] && bucket[2] && flint[2] && egg[2] && !block[1]
                    && (next[0] || next[2]) && old[2] && !owner[0] && !owner[1] && !owner[2];
            check("3.94.2 SP-1 on a block the operator opened (/rtshop plot use) a visitor may also use what is in the hand on it (polishing on a grindstone) — "
                            + "but placing blocks, pouring buckets, lighting fires and spawn eggs stay denied, and the block next to it stays shut",
                    ok, "shut " + java.util.Arrays.toString(shut) + " stick " + java.util.Arrays.toString(stick) + " block " + java.util.Arrays.toString(block) + " bucket "
                            + java.util.Arrays.toString(bucket) + " flint " + java.util.Arrays.toString(flint) + " egg " + java.util.Arrays.toString(egg) + " next " + java.util.Arrays.toString(next)
                            + " old " + java.util.Arrays.toString(old) + " owner " + java.util.Arrays.toString(owner));
        } finally {
            data.setUsable(dim, pos, false);
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
            level.setBlock(pos.below(), Blocks.AIR.defaultBlockState(), 2);
            data.removeLand(l);
        }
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
        boolean okWild = false, okShut = false, okOpen = false, okOld = false, okOwner = false;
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
            LandEvents.usableItemUseOffForTest = true;
            String old;
            try {
                old = tryPolish(level, p, home, rough, sneak);
            } finally {
                LandEvents.usableItemUseOffForTest = false;
            }
            okOld = old.startsWith("OK");
            out.add("opened, old rule " + old);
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
            LandEvents.usableItemUseOffForTest = false;
            data.setUsable(dim, home, false);
            for (BlockPos pos : List.of(wild, home)) {
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
                level.setBlock(pos.below(), Blocks.AIR.defaultBlockState(), 2);
            }
            if (l != null) data.removeLand(l);
        }
        check(name, okWild && okShut && okOpen && okOwner, "wild " + okWild + " shut " + okShut + " openedOld " + okOld + " opened " + okOpen + " owner " + okOwner + " | " + String.join(" | ", out));
    }
}
