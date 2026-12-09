package com.rtshop.test;

import com.rtshop.farm.FarmConfig;
import com.rtshop.farm.FarmEvents;
import com.rtshop.farm.Farmland;
import com.rtshop.farm.SeedRules;
import com.rtshop.growth.Growth;
import com.rtshop.growth.GrowthData;
import com.rtshop.growth.LifeMastery;
import com.rtshop.growth.PromoBooks;
import com.rtshop.growth.Promotion;
import com.rtshop.job.CookMade;
import com.rtshop.job.JobConfig;
import com.rtshop.job.JobData;
import com.rtshop.job.Jobs;
import com.rtshop.quest.QuestData;
import com.rtshop.quest.QuestDef;
import com.rtshop.quest.QuestManager;
import com.mojang.datafixers.util.Pair;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.fml.ModList;

import java.util.Map;

/**
 * 4.3.1 자체 점검 — 전직 주문서 (사용자 12-09 낮 답 P 「1차 전직 때 · 이미 전직한 사람은 다음 접속 때」) ·
 * 생활 직업의 끝 솜씨 (Q: 농부 「풍년의 낫」 · 어부 「바다의 눈」 · 광부 「한 번에 캐기」 · 요리사 「잔칫상」) · 「장인」 이름.
 */
final class Test431 {
    private Test431() {
    }

    private static final int X = 3760, Y = 200, Z = 3490;

    static void run(MinecraftServer server, ServerLevel level, FakePlayer a) {
        SelfTest.section("4.3.1 (12-09: promotion spell books · life-job capstones at Lv 30 — Bountiful Sickle · Eye of the Sea · One Swing · Feast)");
        for (int dx = -16; dx <= 16; dx += 16) for (int dz = -16; dz <= 16; dz += 16) level.getChunkAt(new BlockPos(X + dx, Y, Z + dz));
        Promotion.fakeForTest = true;
        Promotion.trialAnywhereForTest = true;
        LifeMastery.fakeForTest = true;
        boolean exempt = Farmland.exemptForTest;
        try {
            Test389.step("4.3.1 spell books", () -> books(server, level));
            Test389.step("4.3.1 master names", () -> names(server, level));
            Test389.step("4.3.1 Bountiful Sickle", () -> farmer(server, level));
            Test389.step("4.3.1 Eye of the Sea", () -> fisher(server, level));
            Test389.step("4.3.1 One Swing", () -> miner(server, level));
            Test389.step("4.3.1 Feast", () -> cook(server, level));
        } finally {
            PromoBooks.bookForTest = null;
            Promotion.fakeForTest = false;
            Promotion.trialAnywhereForTest = false;
            LifeMastery.fakeForTest = false;
            Farmland.exemptForTest = exempt;
            for (Entity e : level.getEntitiesOfClass(Entity.class, new AABB(X - 20, Y - 10, Z - 20, X + 20, Y + 10, Z + 20),
                    e -> e instanceof ItemEntity || e instanceof ExperienceOrb)) e.discard();
        }
    }

    // ------------------------------------------------------------------ 도움

    private static FakePlayer player(MinecraftServer server, ServerLevel level, String name, String combat, String life) {
        FakePlayer p = Test398.fresh(level, name);
        GrowthData.get(server).remove(p.getUUID());
        GrowthData.get(server).setDirty();
        JobData.Entry e = JobData.get(server).of(p.getUUID());
        e.set(JobConfig.COMBAT, combat, 0);
        e.set(JobConfig.LIFE, life, 0);
        JobData.get(server).setDirty();
        QuestData.Progress pr = QuestManager.progressOf(p);
        pr.flags.removeIf(f -> f.startsWith("promo") || f.startsWith("story_ch"));
        for (String j : Promotion.COMBAT) {
            for (String st : new String[]{"1", "2a", "2b"}) {
                pr.active.remove(Promotion.questId(j, st));
                pr.completed.remove(Promotion.questId(j, st));
            }
        }
        p.getInventory().clearContent();
        p.setShiftKeyDown(false);
        p.setPos(X + 0.5, Y + 1, Z + 0.5);
        Jobs.applyAttributes(p);
        p.setHealth(p.getMaxHealth());
        return p;
    }

    private static int count(FakePlayer p, Item item) {
        int n = 0;
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
            ItemStack s = p.getInventory().getItem(i);
            if (s.is(item)) n += s.getCount();
        }
        return n;
    }

    // ------------------------------------------------------------------ 전직 주문서

    private static void books(MinecraftServer server, ServerLevel level) {
        // 모드가 있는 판 (모드팩): 직업마다 그 모드의 주문 묶음으로 Spell Engine 주문서를 만든다
        StringBuilder found = new StringBuilder();
        boolean modsOk = true;
        for (Map.Entry<String, String[]> e : PromoBooks.BOOKS.entrySet()) {
            String ns = e.getValue()[0], pool = e.getValue()[1];
            ItemStack book = PromoBooks.make(e.getKey());
            net.minecraft.resources.ResourceLocation id = book.isEmpty() ? null : net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(book.getItem());
            String nbt = book.hasTag() ? book.getTag().toString() : "";
            found.append(e.getKey()).append('=').append(id == null ? "-" : id + (nbt.contains(pool) ? " (" + pool + ")" : " " + nbt)).append(' ');
            if (ModList.get().isLoaded(ns) && ModList.get().isLoaded("spell_engine")) modsOk &= PromoBooks.BOOK_ITEM.equals(id) && nbt.contains(pool);
            else modsOk &= book.isEmpty();
        }
        SelfTest.check("4.3.1 each combat job's RPG Series spell book is made when its mod is here (Spell Engine spell book bound to Rogue · Warrior · Paladin · Archer · Arcane), none without the mod",
                modsOk, found.toString().trim());

        // 그 판에 모드가 없어도 규칙을 보도록 바닐라 책을 주문서로
        PromoBooks.bookForTest = Items.ENCHANTED_BOOK;
        FakePlayer blade = player(server, level, "t431_blade", "swordsman", "");
        QuestManager.setFlag(blade, Promotion.flag("swordsman", "1"), true);
        PromoBooks.onLogin(new PlayerEvent.PlayerLoggedInEvent(blade));
        int first = count(blade, Items.ENCHANTED_BOOK);
        PromoBooks.onLogin(new PlayerEvent.PlayerLoggedInEvent(blade));
        int again = count(blade, Items.ENCHANTED_BOOK);
        boolean marked = QuestManager.hasFlag(blade, PromoBooks.flag("swordsman")) && !QuestManager.hasFlag(blade, PromoBooks.flag("warrior"));
        FakePlayer plain = player(server, level, "t431_plain", "warrior", "");
        PromoBooks.onLogin(new PlayerEvent.PlayerLoggedInEvent(plain));
        int none = count(plain, Items.ENCHANTED_BOOK);
        SelfTest.check("4.3.1 someone promoted before the books existed (a Blade) gets the spell book at the next login, only once; someone not promoted gets none",
                first == 1 && again == 1 && marked && none == 0, "first " + first + " · again " + again + " · marked " + marked + " · unpromoted " + none);

        // 1차 전직을 마치는 그때 (전직하기)
        FakePlayer f = player(server, level, "t431_fighter", "warrior", "");
        QuestManager.setFlag(f, "story_ch2_done", true);
        Promotion.Result took = Promotion.take(f, "warrior", "1");
        QuestDef q = QuestManager.loaded().quests.get(Promotion.questId("warrior", "1"));
        int[] pg = QuestManager.progressOf(f, Promotion.questId("warrior", "1"));
        if (q != null && pg != null) pg[0] = q.objectives.get(0).count;
        QuestManager.setFlag(f, Promotion.trialFlag("warrior", 1), true);
        Promotion.Result fin = Promotion.finish(f, "warrior");
        SelfTest.check("4.3.1 finishing the first promotion ([Promote]) hands over the job's spell book right away",
                took.ok() && fin.ok() && Promotion.stage(f, "warrior") == 1 && count(f, Items.ENCHANTED_BOOK) == 1 && QuestManager.hasFlag(f, PromoBooks.flag("warrior")),
                took.code() + " · " + fin.code() + " · books " + count(f, Items.ENCHANTED_BOOK));
        PromoBooks.bookForTest = null;
    }

    // ------------------------------------------------------------------ 장인 이름 · 설명

    private static void names(MinecraftServer server, ServerLevel level) {
        FakePlayer p = player(server, level, "t431_names", "", "farmer");
        String before = Promotion.displayName(p, "farmer", "농부");
        Growth.setLevel(p, "farmer", Growth.MAX_LEVEL);
        String after = Promotion.displayName(p, "farmer", "농부");
        boolean forger = Promotion.displayName(p, "forger", "위조자").equals("위조자");
        boolean desc = false;
        JobConfig.JobDef d = JobConfig.get().job("farmer");
        if (d != null) for (String line : JobConfig.get().describe(d, 0, p)) desc |= line.contains("풍년의 낫");
        SelfTest.check("4.3.1 a life job at Lv 30 is shown as 'Master' (장인 농부) in the job window, badge and skill tree, and the job's description names its capstone",
                before.equals("농부") && after.equals("장인 농부") && forger && desc, before + " → " + after + " · forger " + forger + " · description " + desc);
    }

    // ------------------------------------------------------------------ 농부 「풍년의 낫」

    private static void farmer(MinecraftServer server, ServerLevel level) {
        Farmland.exemptForTest = true;   // 이 시험은 들판에서 (농경지 규칙은 4.0.0 시험이 봄)
        BlockPos c = new BlockPos(X, Y, Z);
        int harvested = run(server, level, c, true, false);
        int unmastered = run(server, level, c, false, false);
        int sneaking = run(server, level, c, true, true);
        SelfTest.check("4.3.1 Bountiful Sickle: a Lv 30 farmer's right-click harvest also reaps the ripe crops in the 3×3 around (replanted with a shop seed each, not the one 2 blocks out); "
                        + "below Lv 30 or while sneaking only the one crop",
                harvested == 9 && unmastered == 1 && sneaking == 1, "master " + harvested + " · Lv 29 " + unmastered + " · sneaking " + sneaking);
    }

    /** 3×3 + 바깥 하나에 다 자란 밀을 심고 가운데를 오른쪽 클릭 — 다시 심긴 (나이 0) 칸의 수. */
    private static int run(MinecraftServer server, ServerLevel level, BlockPos c, boolean master, boolean sneak) {
        FakePlayer p = player(server, level, "t431_farmer", "", "farmer");
        Growth.setLevel(p, "farmer", master ? Growth.MAX_LEVEL : Growth.MAX_LEVEL - 1);
        p.getInventory().setItem(9, SeedRules.license(new ItemStack(Items.WHEAT_SEEDS, 16)));   // 손은 비워 둔다 (씨앗을 든 채 웅크리면 심기 — 첫 판)
        p.getInventory().selected = 0;
        p.setShiftKeyDown(sneak);
        BlockPos far = c.offset(2, 0, 0);
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                BlockPos at = c.offset(dx, 0, dz);
                level.setBlock(at.above(), Blocks.AIR.defaultBlockState(), 3);
                level.setBlock(at, Blocks.FARMLAND.defaultBlockState(), 3);
            }
        }
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) level.setBlock(c.offset(dx, 1, dz), Blocks.WHEAT.defaultBlockState().setValue(CropBlock.AGE, 7), 3);
        level.setBlock(far.above(), Blocks.WHEAT.defaultBlockState().setValue(CropBlock.AGE, 7), 3);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(c.above()), Direction.UP, c.above(), false);
        FarmEvents.onRightClickCrop(new PlayerInteractEvent.RightClickBlock(p, InteractionHand.MAIN_HAND, c.above(), hit));
        int young = 0;
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                var st = level.getBlockState(c.offset(dx, 1, dz));
                if (st.is(Blocks.WHEAT) && st.getValue(CropBlock.AGE) == 0) young++;
            }
        }
        boolean farKept = level.getBlockState(far.above()).is(Blocks.WHEAT) && level.getBlockState(far.above()).getValue(CropBlock.AGE) == 7;
        p.setShiftKeyDown(false);
        return farKept ? young : -young;
    }

    // ------------------------------------------------------------------ 어부 「바다의 눈」

    private static void fisher(MinecraftServer server, ServerLevel level) {
        FakePlayer p = player(server, level, "t431_fisher", "", "fisher");
        Growth.setLevel(p, "fisher", Growth.MAX_LEVEL);
        FishingHook h = new FishingHook(p, level, 0, 0);
        boolean fields = LifeMastery.fishFields();
        LifeMastery.setWaitForTest(h, 300, 0);
        for (int i = 0; i < 100; i++) LifeMastery.seaEye(p, h);
        int lured = 300 - LifeMastery.luredForTest(h);
        LifeMastery.setWaitForTest(h, 0, 50);
        for (int i = 0; i < 30; i++) LifeMastery.seaEye(p, h);
        int hooked = 50 - LifeMastery.hookedForTest(h);
        LifeMastery.setWaitForTest(h, 0, 2);
        for (int i = 0; i < 30; i++) LifeMastery.seaEye(p, h);
        int floor = LifeMastery.hookedForTest(h);
        boolean master = LifeMastery.master(p, "fisher");
        Growth.setLevel(p, "fisher", Growth.MAX_LEVEL - 1);
        boolean notYet = !LifeMastery.master(p, "fisher");
        h.discard();
        p.fishing = null;
        SelfTest.check("4.3.1 Eye of the Sea: for a Lv 30 fisher the wait for a bite runs 1/0.7 times as fast (about 43 extra ticks per 100 while waiting, 13 per 30 while a fish comes), "
                        + "never skipping the moment of the bite; below Lv 30 nothing changes",
                fields && master && notYet && lured >= 42 && lured <= 43 && hooked >= 12 && hooked <= 13 && floor == 1,
                "fields " + fields + " · waiting −" + lured + " · coming −" + hooked + " · floor " + floor + " · master " + master + " · Lv 29 " + notYet);
    }

    // ------------------------------------------------------------------ 광부 「한 번에 캐기」

    private static void miner(MinecraftServer server, ServerLevel level) {
        int all = dig(server, level, true, false, Items.DIAMOND_PICKAXE);
        int notMaster = dig(server, level, false, false, Items.DIAMOND_PICKAXE);
        int sneak = dig(server, level, true, true, Items.DIAMOND_PICKAXE);
        int wrongTool = dig(server, level, true, false, Items.WOODEN_PICKAXE);
        SelfTest.check("4.3.1 One Swing: a Lv 30 miner breaking iron ore also mines the connected iron (deepslate iron too), 8 blocks in all (not the gold beside it), "
                        + "each wearing the pickaxe; below Lv 30, sneaking or with a tool that can't mine it, only the one block",
                all == 8 && notMaster == 1 && sneak == 1 && wrongTool <= 1, "master " + all + " · Lv 29 " + notMaster + " · sneaking " + sneak + " · wooden " + wrongTool);
    }

    /** 철 광석 열 개 (넷은 심층암) 가 한 줄로 붙고 옆에 금 광석 — 첫 칸을 캐면 사라진 철의 수 (금이 사라졌거나 도구가 그만큼 닳지 않았으면 음수). */
    private static int dig(MinecraftServer server, ServerLevel level, boolean master, boolean sneak, Item tool) {
        FakePlayer p = player(server, level, "t431_miner", "", "miner");
        Growth.setLevel(p, "miner", master ? Growth.MAX_LEVEL : Growth.MAX_LEVEL - 1);
        ItemStack pick = new ItemStack(tool);
        p.setItemInHand(InteractionHand.MAIN_HAND, pick);
        p.setShiftKeyDown(sneak);
        BlockPos o = new BlockPos(X + 8, Y + 4, Z + 8);
        for (int dx = -1; dx <= 11; dx++) for (int dy = -1; dy <= 1; dy++) for (int dz = -1; dz <= 1; dz++) level.setBlock(o.offset(dx, dy, dz), Blocks.AIR.defaultBlockState(), 3);
        for (int i = 0; i < 10; i++) level.setBlock(o.offset(i, 0, 0), (i >= 3 && i < 7 ? Blocks.DEEPSLATE_IRON_ORE : Blocks.IRON_ORE).defaultBlockState(), 3);
        level.setBlock(o.offset(0, 1, 0), Blocks.GOLD_ORE.defaultBlockState(), 3);
        int veins = LifeMastery.veinForTest;
        p.gameMode.destroyBlock(o);
        int gone = 0;
        for (int i = 0; i < 10; i++) if (level.getBlockState(o.offset(i, 0, 0)).isAir()) gone++;
        boolean gold = level.getBlockState(o.offset(0, 1, 0)).is(Blocks.GOLD_ORE);
        int worn = pick.getDamageValue();
        boolean wore = tool != Items.DIAMOND_PICKAXE || worn == gone && LifeMastery.veinForTest - veins == gone - 1;
        p.setShiftKeyDown(false);
        for (Entity e : level.getEntitiesOfClass(Entity.class, new AABB(o).inflate(16), e -> e instanceof ItemEntity || e instanceof ExperienceOrb)) e.discard();
        return gold && wore ? gone : -gone;
    }

    // ------------------------------------------------------------------ 요리사 「잔칫상」

    private static void cook(MinecraftServer server, ServerLevel level) {
        FakePlayer chef = player(server, level, "t431_chef", "", "cook");
        Growth.setLevel(chef, "cook", Growth.MAX_LEVEL);
        ItemStack feast = new ItemStack(Items.GOLDEN_APPLE);
        CookMade.onMade(chef, feast, true);
        FakePlayer plainChef = player(server, level, "t431_chef2", "", "cook");
        Growth.setLevel(plainChef, "cook", Growth.MAX_LEVEL - 1);
        ItemStack usual = new ItemStack(Items.GOLDEN_APPLE);
        CookMade.onMade(plainChef, usual, true);
        FakePlayer eater = player(server, level, "t431_eater", "", "farmer");
        FoodProperties base = Items.GOLDEN_APPLE.getFoodProperties();
        FoodProperties fu = com.rtshop.rules.FoodScale.scale(Items.GOLDEN_APPLE, usual, eater, base), ff = com.rtshop.rules.FoodScale.scale(Items.GOLDEN_APPLE, feast, eater, base);
        int b = regen(base), u = regen(fu), f = regen(ff);
        boolean marks = CookMade.is(feast) && CookMade.feast(feast) && CookMade.is(usual) && !CookMade.feast(usual);
        boolean sameFood = fu != null && ff != null && fu.getNutrition() == ff.getNutrition() && fu.getSaturationModifier() == ff.getSaturationModifier();
        SelfTest.check("4.3.1 Feast: dishes made by a Lv 30 cook carry the feast mark and their food effects last twice as long for anyone (a regular cook's dish 1.5 times); hunger and saturation stay the chef's",
                marks && b > 0 && u == Math.round(b * com.rtshop.rules.FoodRules.get().chefEffectTime)
                        && f == Math.round(b * Math.max(LifeMastery.FEAST_TIME, com.rtshop.rules.FoodRules.get().chefEffectTime)) && sameFood, "marks " + marks + " · regeneration " + b + " / chef " + u + " / feast " + f + " · same food " + sameFood);
    }

    private static int regen(FoodProperties fp) {
        if (fp == null) return -1;
        for (Pair<MobEffectInstance, Float> e : fp.getEffects()) {
            if (e.getFirst().getEffect() == net.minecraft.world.effect.MobEffects.REGENERATION) return e.getFirst().getDuration();
        }
        return -1;
    }
}
