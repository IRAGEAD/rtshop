package com.rtshop.test;

import com.rtshop.item.ModItems;
import com.rtshop.quest.QuestManager;
import com.rtshop.rules.AbyssGate;
import com.rtshop.rules.MobRules;
import com.rtshop.rules.WorldRules;
import com.rtshop.story.HiddenJobs;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.entity.living.LivingDropsEvent;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.List;

import static com.rtshop.test.SelfTest.check;

/**
 * 3.93.0 자체 점검 (사용자 12-01 11:56):
 * BD-1 보스의 드랍에서도 인챈트 북 · 스킬북이 빠지는가, SA-1 나선 비경의 문을 명령어가 틀까지 맞춰 여는가 (그 모드가 있을 때),
 * HJ-1 잃어버린 히든 직업의 도구를 스승에게서 다시 받는가.
 */
final class Test393 {
    private Test393() {
    }

    static void run(MinecraftServer server, ServerLevel level, FakePlayer a) {
        SelfTest.section("3.93.0 (12-01: boss books, the abyss gate, lost hidden-job tools)");
        Test389.step("bosses drop no enchanted books or skill books", () -> bossBooks(level, a));
        Test389.step("the abyss gate is built, repaired and reported", () -> gate(level, a));
        Test389.step("a lost hidden-job tool is handed out again", () -> tools(a));
    }

    private static void bossBooks(ServerLevel level, FakePlayer a) {
        Item skill = ForgeRegistries.ITEMS.getValue(new ResourceLocation("epicfight:skillbook"));
        boolean hasSkill = skill != null && skill != Items.AIR;
        MobRules.Config c = MobRules.get();
        boolean was = c.bossNoBooks;
        c.bossNoBooks = true;
        try {
            boolean rule = MobRules.bossBook(new ItemStack(Items.ENCHANTED_BOOK)) && !MobRules.bossBook(new ItemStack(Items.BOOK)) && !MobRules.bossBook(new ItemStack(Items.NETHER_STAR))
                    && !MobRules.bossBook(new ItemStack(Items.DIAMOND_SWORD)) && (!hasSkill || MobRules.bossBook(new ItemStack(skill)));
            LivingEntity boss = EntityType.WITHER.create(level);
            boolean isBoss = boss != null && MobRules.boss(boss);
            List<ItemEntity> drops = new ArrayList<>();
            drops.add(new ItemEntity(level, a.getX(), a.getY(), a.getZ(), new ItemStack(Items.ENCHANTED_BOOK)));
            drops.add(new ItemEntity(level, a.getX(), a.getY(), a.getZ(), new ItemStack(Items.NETHER_STAR)));
            if (hasSkill) drops.add(new ItemEntity(level, a.getX(), a.getY(), a.getZ(), new ItemStack(skill)));
            int before = MobRules.bossBooksRemovedForTest;
            if (boss != null) MobRules.onDrops(new LivingDropsEvent(boss, level.damageSources().playerAttack(a), drops, 0, true));
            boolean star = drops.stream().anyMatch(d -> d.getItem().is(Items.NETHER_STAR));
            boolean books = drops.stream().anyMatch(d -> d.getItem().is(Items.ENCHANTED_BOOK) || (hasSkill && d.getItem().is(skill)));
            int removed = MobRules.bossBooksRemovedForTest - before;
            // 꺼 두면 예전처럼 떨어진다
            c.bossNoBooks = false;
            boolean off = !MobRules.bossBook(new ItemStack(Items.ENCHANTED_BOOK));
            if (boss != null) boss.discard();
            check("3.93 BD-1 a boss drops no enchanted book and no Epic Fight skill book; its other drops stay; mob_rules.json drops.bossNoBooks turns it off",
                    rule && isBoss && star && !books && removed == (hasSkill ? 2 : 1) && off,
                    "rule " + rule + " boss " + isBoss + " star " + star + " books left " + books + " removed " + removed + " skill book in the pack " + hasSkill + " off " + off);
        } finally {
            c.bossNoBooks = was;
        }
    }

    private static void gate(ServerLevel level, FakePlayer a) {
        if (!AbyssGate.modPresent()) {
            check("3.93 SA-1 without Spiral Abyss the gate builder says so and does nothing", AbyssGate.build(level, a.blockPosition().above(40), Direction.SOUTH, a) == AbyssGate.Result.NO_MOD);
            return;
        }
        WorldRules wr0 = WorldRules.get();
        WorldRules wr = WorldRules.defaults();
        wr.abyssPortalOpOnly = false;
        WorldRules.setForTest(wr);
        double ox = a.getX(), oy = a.getY(), oz = a.getZ();
        float oyr = a.getYRot();
        BlockPos sp = level.getSharedSpawnPos();
        BlockPos base = new BlockPos(sp.getX() + 6, Math.min(level.getMaxBuildHeight() - 20, 180), sp.getZ() + 6), top = base.above(AbyssGate.TOP);
        BlockPos base2 = base.offset(0, 0, 12), top2 = base2.above(AbyssGate.TOP);   // 곁의 문을 찾는 거리(8칸)보다 멀리
        try {
            clear(level, base);
            clear(level, base2);
            // 1. 새 문 짓기
            AbyssGate.Result built = level.dimension().equals(Level.OVERWORLD) ? AbyssGate.build(level, base, Direction.SOUTH, a) : AbyssGate.Result.NOT_OVERWORLD;
            boolean open1 = AbyssGate.open(level, top);
            // 2. 틀 없이 여는 블록만 놓은 문: 열리지 않고, 그렇게 알리며, '단 하나의 문'으로 정하지 않는다 → 명령어가 고쳐서 연다
            level.setBlock(top2, AbyssGate.activatorStateForTest(Direction.SOUTH), 3);
            String bare = WorldRules.operatorPlaced(a, level, top2);
            boolean notSet = !WorldRules.get().abyssPortalSet;
            AbyssGate.Result fixed = AbyssGate.repair(level, top2, a);
            boolean open2 = AbyssGate.open(level, top2);
            // 3. 열린 문을 놓은 운영자: 처음이면 그 문으로 정한다 · 곁의 같은 문이면 말이 없다 · 다른 문이 살아 있으면 알리기만 한다 · 정해 둔 문이 사라졌으면 새 문으로
            String first = WorldRules.operatorPlaced(a, level, top);
            boolean setHere = WorldRules.get().abyssPortalSet && WorldRules.get().abyssPortalX == top.getX() && WorldRules.get().abyssPortalZ == top.getZ();
            String again = WorldRules.operatorPlaced(a, level, top2);   // 12칸 곁 = 정해 둔 문의 반경(24칸) 안
            WorldRules.get().abyssPortalRadius = 4;
            String other = WorldRules.operatorPlaced(a, level, top2);   // 반경 밖의 다른 문, 정해 둔 문은 그대로 있다
            boolean kept = WorldRules.get().abyssPortalZ == top.getZ();
            clear(level, base);                                         // 정해 둔 문을 치웠다
            String moved = WorldRules.operatorPlaced(a, level, top2);
            boolean movedTo = WorldRules.get().abyssPortalZ == top2.getZ();
            check("3.93 SA-1 /rtshop abyss portal build raises a gate the Spiral Abyss mod accepts and opens; a bare opening block is reported as not open (and is not made the one gate) and is then repaired",
                    built == AbyssGate.Result.OPENED && open1 && "unopened".equals(bare) && notSet && fixed == AbyssGate.Result.OPENED && open2,
                    "built " + built + " open " + open1 + " bare " + bare + " not set " + notSet + " repaired " + fixed + " open " + open2);
            check("3.93 SA-1 an operator's opened gate becomes the one gate; a second gate only gets a notice while the first stands, and takes over once the first is gone",
                    "set".equals(first) && setHere && "same".equals(again) && "other".equals(other) && kept && "set".equals(moved) && movedTo,
                    first + " " + setHere + " " + again + " " + other + " " + kept + " " + moved + " " + movedTo);
            // 4. 손으로 놓기: 틀이 맞으면, 여는 블록을 아이템으로 놓았을 때(Forge 의 놓기 이벤트 · RT Shop 의 보호를 모두 거쳐) 문이 열린다
            clear(level, base2);
            AbyssGate.frameForTest(level, base2, Direction.Axis.X);
            a.setYRot(180F);   // 북쪽을 본다 → 여는 블록은 남쪽(놓는 사람 쪽)을 바라본다 → 문은 동서로 선다
            a.setPos(base2.getX() + 0.5, base2.getY() + 1, base2.getZ() + 3.5);
            ItemStack act = new ItemStack(AbyssGate.activatorStateForTest(Direction.SOUTH).getBlock());
            a.setItemInHand(InteractionHand.MAIN_HAND, act);
            BlockPos side = top2.west();
            a.gameMode.useItemOn(a, level, act, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(side).add(0.5, 0, 0), Direction.EAST, side, false));
            boolean placed = AbyssGate.activator(level.getBlockState(top2));
            boolean hand = AbyssGate.open(level, top2);
            check("3.93 SA-1 with a correct frame, placing the opening block by hand opens the gate (through Forge's place event and RT Shop's guards)", placed && hand,
                    "placed " + placed + " open " + hand + " state " + level.getBlockState(top2));
        } finally {
            a.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            a.setPos(ox, oy, oz);
            a.setYRot(oyr);
            clear(level, base);
            clear(level, base2);
            WorldRules.setForTest(wr0);
            WorldRules.save(wr0);   // operatorPlaced 가 파일에 적은 시험용 문을 되돌린다
        }
    }

    /** 문이 설 자리를 비운다 (여는 블록부터: 그 모드가 안쪽의 문을 스스로 걷는다). */
    private static void clear(ServerLevel level, BlockPos base) {
        level.setBlock(base.above(AbyssGate.TOP), Blocks.AIR.defaultBlockState(), 3);
        for (int y = AbyssGate.TOP; y >= 0; y--)
            for (int x = -3; x <= 3; x++)
                for (int z = -1; z <= 1; z++) {
                    BlockPos p = base.offset(x, y, z);
                    if (!level.getBlockState(p).isAir()) level.setBlock(p, Blocks.AIR.defaultBlockState(), 3);
                }
    }

    private static void tools(FakePlayer a) {
        QuestManager.reset(a);
        a.getInventory().clearContent();
        long shift = HiddenJobs.testShiftMs;
        try {
            HiddenJobs.testShiftMs = shift + 40L * 86_400_000L;   // 앞선 점검이 남긴 '오늘 이미 받음' 표시와 겹치지 않게
            Item kit = ModItems.FORGER_KIT.get(), loupe = ModItems.APPRAISAL_LOUPE.get();
            boolean noMark = !HiddenJobs.reissue(a, "gacha") && !HiddenJobs.reissue(a, "quest_order_archivist");
            QuestManager.setFlag(a, "unlock_job_forger", true);
            boolean wrongNpc = !HiddenJobs.reissue(a, "bank") && !HiddenJobs.reissue(a, "quest_order_archivist");
            boolean got = HiddenJobs.reissue(a, "gacha") && a.getInventory().countItem(kit) == 1;
            boolean has = !HiddenJobs.reissue(a, "gacha");
            a.getInventory().clearContent();
            boolean sameDay = !HiddenJobs.reissue(a, "gacha");
            HiddenJobs.testShiftMs += 86_400_000L;
            boolean nextDay = HiddenJobs.reissue(a, "gacha") && a.getInventory().countItem(kit) == 1;
            QuestManager.setFlag(a, "unlock_job_investigator", true);
            boolean inspector = HiddenJobs.reissue(a, "quest_order_archivist") && a.getInventory().countItem(loupe) == 1;
            check("3.93 HJ-1 a hidden-job holder who lost the tool gets it again from that path's teacher (forger: the luck merchant, inspector: the archivist) — only without one, once a day, only after finishing the path",
                    noMark && wrongNpc && got && has && sameDay && nextDay && inspector,
                    "no mark " + noMark + " wrong npc " + wrongNpc + " got " + got + " has one " + has + " same day " + sameDay + " next day " + nextDay + " inspector " + inspector);
        } finally {
            HiddenJobs.testShiftMs = shift;
            a.getInventory().clearContent();
            QuestManager.reset(a);
        }
    }
}
