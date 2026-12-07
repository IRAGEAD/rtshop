package com.rtshop.test;

import com.mojang.authlib.GameProfile;
import com.rtshop.enhance.Enhance;
import com.rtshop.magic.MagicConfig;
import com.rtshop.magic.MagicGacha;
import com.rtshop.quest.LoanGear;
import com.rtshop.quest.QuestDef;
import com.rtshop.quest.QuestManager;
import com.rtshop.shop.ShopData;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.event.AnvilUpdateEvent;
import net.minecraftforge.event.entity.living.LivingDropsEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.registries.ForgeRegistries;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 3.97.0 자체 점검 — 대여 장비 (EC-4, 사용자 12-07 「장비 의뢰 · 대여 장비 … 네 추천대로」, docs/plan_gear_1207.md 3절):
 * 다섯 퀘스트 × 다섯 직업 표 · 빌려주기 · 보스 구역 밖에서 철 장비 정도 · 버리기 · 상자 · 작업대 칸 · 쓰러짐 · 팔기 · 강화 · 인챈트 · 모루 · 납품 ·
 * 남이 가진 것 · 끝낼 때 돌려받기 · 접속할 때 다시 빌려주기.
 */
final class Test397 {
    private Test397() {
    }

    static final String Q1 = "story_1_21", Q3 = "story_3_32";

    static void run(MinecraftServer server, ServerLevel level, FakePlayer a) {
        SelfTest.section("3.97.0 (12-07: loaned gear for the five big boss quests — full strength only in the boss zone, bound, returned at the end)");
        LoanGear.allowFakeForTest(true);
        FakePlayer p = fresh(level, "t397_loan"), q = fresh(level, "t397_other");
        LoanGear.PLAYERS_FOR_TEST.put(p.getUUID(), p);
        LoanGear.PLAYERS_FOR_TEST.put(q.getUUID(), q);
        p.moveTo(a.getX(), a.getY(), a.getZ());
        q.moveTo(a.getX(), a.getY(), a.getZ());
        try {
            Test389.step("3.97.0 loan table", () -> table(p));
            Test389.step("3.97.0 lend and weaken", () -> lend(level, p));
            Test389.step("3.97.0 bound", () -> bound(level, p, q));
            Test389.step("3.97.0 return", () -> giveBack(p));
        } finally {
            for (FakePlayer f : List.of(p, q)) {
                QuestManager.progressOf(f).active.remove(Q1);
                QuestManager.progressOf(f).active.remove(Q3);
                LoanGear.clearForTest(f);
                f.getInventory().clearContent();
            }
            LoanGear.TARGET_FOR_TEST.clear();
            LoanGear.PLAYERS_FOR_TEST.clear();
            LoanGear.allowFakeForTest(false);
        }
    }

    private static FakePlayer fresh(ServerLevel level, String name) {
        UUID id = UUID.nameUUIDFromBytes(("rtshop:" + name).getBytes(StandardCharsets.UTF_8));
        FakePlayer p = FakePlayerFactory.get(level, new GameProfile(id, name));
        p.getInventory().clearContent();
        LoanGear.clearForTest(p);
        return p;
    }

    private static Item first(List<String> ids) {
        for (String id : ids) {
            net.minecraft.resources.ResourceLocation rl = net.minecraft.resources.ResourceLocation.tryParse(id);
            if (rl != null && ForgeRegistries.ITEMS.containsKey(rl)) return ForgeRegistries.ITEMS.getValue(rl);
        }
        return null;
    }

    // ------------------------------------------------------------------ 표

    private static void table(FakePlayer p) {
        Map<String, Map<String, List<String>>> t = LoanGear.config().quests;
        int rows = 0, picked = 0, firsts = 0, quests = 0;
        StringBuilder bad = new StringBuilder();
        StringBuilder chosen = new StringBuilder();
        for (String qid : List.of("story_1_21", "story_2_18b", "story_3_32", "story_4_05", "story_5_08")) {
            Map<String, List<String>> row = t.get(qid);
            if (row == null) continue;
            quests++;
            if (QuestManager.loaded().quests.get(qid) == null) bad.append(qid).append(" missing quest; ");
            for (String job : LoanGear.JOBS) {
                List<String> ids = row.get(job);
                if (ids == null || ids.isEmpty()) {
                    bad.append(qid).append('/').append(job).append(" empty; ");
                    continue;
                }
                rows++;
                Item want = first(ids), got = LoanGear.pick(qid, job);
                if (got != null && got == want) picked++;
                else bad.append(qid).append('/').append(job).append(" → ").append(got).append(" (want ").append(want).append("); ");
                if (want != null && ids.get(0).equals(String.valueOf(ForgeRegistries.ITEMS.getKey(want)))) firsts++;
                chosen.append(qid.substring(6)).append('/').append(job, 0, 2).append('=').append(got == null ? "-" : String.valueOf(ForgeRegistries.ITEMS.getKey(got))).append(' ');
            }
        }
        SelfTest.check("3.97.0 EC-4 the loan table covers the five big boss quests (1장 위더 · 2장 애쉬로드 · 3장 코르넬리아 · 4장 네더라이트 괴수 · 종장 이그니스) × five combat jobs, "
                        + "each lending the first item of its list that exists here (vanilla gear at the end of every list)",
                quests == 5 && rows == 25 && picked == 25 && LoanGear.pick(Q1, "") == LoanGear.pick(Q1, "swordsman"), rows + " rows · " + picked + " picked · " + bad);
        SelfTest.info("3.97.0 loans here: " + chosen);
        boolean pack = ModList.get().isLoaded("wom") && ModList.get().isLoaded("irons_spellbooks") && ModList.get().isLoaded("arsenal")
                && ModList.get().isLoaded("miningmaster") && ModList.get().isLoaded("paladins") && ModList.get().isLoaded("archers") && ModList.get().isLoaded("wizards");
        if (pack) {
            SelfTest.check("3.97.0 EC-4 in the modpack every loan is the planned gear (the first item of each list exists — no typo in the item IDs)",
                    firsts == 25, firsts + "/25 · " + chosen);
        }
        QuestDef w = QuestManager.loaded().quests.get(Q1);
        QuestDef other = QuestManager.loaded().quests.get("story_1_29");
        SelfTest.check("3.97.0 EC-4 the quest card says the quest lends gear (and quests that don't lend say nothing)",
                w != null && LoanGear.lends(Q1) && !LoanGear.note(p, w, false).isEmpty() && (other == null || LoanGear.note(p, other, false).isEmpty()),
                w == null ? "no quest" : LoanGear.note(p, w, false));
    }

    // ------------------------------------------------------------------ 빌려주기 · 보스 구역 밖에서는 약함

    private static double sum(ItemStack s, EquipmentSlot slot, net.minecraft.world.entity.ai.attributes.Attribute a) {
        double n = 0;
        for (AttributeModifier m : s.getAttributeModifiers(slot).get(a)) {
            if (m.getOperation() == AttributeModifier.Operation.ADDITION) n += m.getAmount();
        }
        return n;
    }

    private static ItemStack loanIn(FakePlayer p) {
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
            if (LoanGear.is(p.getInventory().getItem(i))) return p.getInventory().getItem(i);
        }
        return ItemStack.EMPTY;
    }

    /** 대여 장비를 주 손(고른 칸)으로. */
    private static void toHand(FakePlayer p) {
        int sel = p.getInventory().selected;
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
            if (i == sel || !LoanGear.is(p.getInventory().getItem(i))) continue;
            ItemStack l = p.getInventory().getItem(i);
            p.getInventory().setItem(i, p.getInventory().getItem(sel));
            p.getInventory().setItem(sel, l);
            break;
        }
    }

    /**
     * 손에 쥔 장비가 몸에 더하는 공격력 (장비의 마지막 능력치 — 이벤트 뒤에 다른 모드가 정한 것까지 — 와 대여 장비의 보정을 함께 건 값 − 아무것도 안 걸었을 때).
     * 가짜 플레이어는 틱이 돌지 않아 장비 능력치를 손으로 건다.
     */
    private static double effective(FakePlayer p) {
        ItemStack held = p.getMainHandItem();
        com.google.common.collect.Multimap<net.minecraft.world.entity.ai.attributes.Attribute, AttributeModifier> mods = held.getAttributeModifiers(EquipmentSlot.MAINHAND);
        LoanGear.clearCompensationForTest(p);
        p.getAttributes().removeAttributeModifiers(mods);
        double base = p.getAttributeValue(Attributes.ATTACK_DAMAGE);
        p.getAttributes().addTransientAttributeModifiers(mods);
        LoanGear.compensate(p);
        double v = p.getAttributeValue(Attributes.ATTACK_DAMAGE);
        p.getAttributes().removeAttributeModifiers(mods);
        LoanGear.clearCompensationForTest(p);
        return v - base;
    }

    private static int loans(FakePlayer p) {
        int n = 0;
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) if (LoanGear.is(p.getInventory().getItem(i))) n++;
        return n;
    }

    private static void lend(ServerLevel level, FakePlayer p) {
        QuestDef w = QuestManager.loaded().quests.get(Q1);
        if (w == null) {
            SelfTest.check("3.97.0 the loan quest exists", false, Q1);
            return;
        }
        QuestManager.progressOf(p).active.put(Q1, new int[w.objectives.size()]);
        ItemStack shown = LoanGear.questStarted(p, w);
        ItemStack s = loanIn(p);
        Item want = LoanGear.pick(Q1, LoanGear.job(p));
        boolean named = s.hasCustomHoverName() && s.getHoverName().getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents tc && tc.getKey().equals("rtshop.loan.name");
        SelfTest.check("3.97.0 EC-4 taking the quest lends the gear: marked as a loan of this quest and player, named 「대여 · …」, never wears out",
                !shown.isEmpty() && s.is(want) && Q1.equals(LoanGear.questOf(s)) && named && s.getTag().getBoolean("Unbreakable") && LoanGear.lent(p, Q1),
                s + " · " + s.getTag());
        // 보스 구역: 점검에서는 갑옷 거치대를 그 퀘스트의 보스로 본다 (마을 안 점검 자리에는 몬스터가 서지 못할 수 있다)
        LoanGear.TARGET_FOR_TEST.put(Q1, "minecraft:armor_stand");
        toHand(p);
        LoanGear.check(p);
        s = loanIn(p);
        boolean weakOut = LoanGear.weak(s);
        double dmgOut = sum(s, EquipmentSlot.MAINHAND, Attributes.ATTACK_DAMAGE);
        double effOut = effective(p);
        net.minecraft.world.entity.decoration.ArmorStand z = EntityType.ARMOR_STAND.create(level);
        double dmgIn = -1, effIn = -1;
        boolean strongIn = false;
        if (z != null) {
            z.moveTo(p.getX() + 3, p.getY(), p.getZ());
            z.setNoGravity(true);
            level.addFreshEntity(z);
            LoanGear.check(p);
            strongIn = !LoanGear.weak(loanIn(p));
            dmgIn = sum(loanIn(p), EquipmentSlot.MAINHAND, Attributes.ATTACK_DAMAGE);
            effIn = effective(p);
            z.discard();
        }
        LoanGear.check(p);
        boolean weakAgain = LoanGear.weak(loanIn(p));
        double natural = sum(new ItemStack(want), EquipmentSlot.MAINHAND, Attributes.ATTACK_DAMAGE);
        double cap = LoanGear.config().weakAttack;
        SelfTest.check("3.97.0 EC-4 choice D: the loan is at full strength only in the boss zone (near that quest's boss) — outside, the attack it adds to the player is at most an iron sword's",
                weakOut && strongIn && weakAgain && Math.abs(effIn - natural) < 1e-6 && effOut <= cap + 1e-6 && (natural <= cap || effOut < natural),
                "player +" + effOut + " out / +" + effIn + " in · item " + dmgOut + " / " + dmgIn + " · natural " + natural + " · cap " + cap + " · flags " + weakOut + "/" + strongIn + "/" + weakAgain);
        LoanGear.clearCompensationForTest(p);
        // 갑옷 (탱커의 3장 대여는 갑옷): 철 갑옷 정도 · 방어 강도와 밀치기 저항은 빠짐
        ItemStack chest = new ItemStack(Items.NETHERITE_CHESTPLATE);
        chest.getOrCreateTag().put(LoanGear.TAG, new net.minecraft.nbt.CompoundTag());
        chest.getTag().getCompound(LoanGear.TAG).putBoolean("w", true);
        double armor = sum(chest, EquipmentSlot.CHEST, Attributes.ARMOR), tough = sum(chest, EquipmentSlot.CHEST, Attributes.ARMOR_TOUGHNESS),
                kb = sum(chest, EquipmentSlot.CHEST, Attributes.KNOCKBACK_RESISTANCE);
        SelfTest.check("3.97.0 EC-4 a loaned chestplate outside the boss zone guards like iron (6) without toughness or knockback resistance",
                Math.abs(armor - LoanGear.config().weakArmor[2]) < 1e-6 && tough == 0 && kb == 0, armor + " / " + tough + " / " + kb);
    }

    // ------------------------------------------------------------------ 묶임

    private static void bound(ServerLevel level, FakePlayer p, FakePlayer q) {
        ItemStack s = loanIn(p);
        if (s.isEmpty()) {
            SelfTest.check("3.97.0 a loan to test with", false, "none");
            return;
        }
        // 버리기
        ItemStack held = s.copy();
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) if (LoanGear.is(p.getInventory().getItem(i))) p.getInventory().setItem(i, ItemStack.EMPTY);
        ItemEntity dropped = p.drop(held, false);
        SelfTest.check("3.97.0 EC-4 a loan can't be dropped (Q · throwing it out of a window) — it comes back to the bag",
                dropped == null && loans(p) == 1, dropped + " · " + loans(p));
        // 땅에 떨어지려는 것 (다른 길)
        ItemStack onGround = loanIn(p).copy();
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) if (LoanGear.is(p.getInventory().getItem(i))) p.getInventory().setItem(i, ItemStack.EMPTY);
        ItemEntity ie = new ItemEntity(level, p.getX(), p.getY(), p.getZ(), onGround);
        boolean added = level.addFreshEntity(ie);
        SelfTest.check("3.97.0 EC-4 a loan never lies on the ground by any other path either (it goes to its owner instead)",
                !added && loans(p) == 1, added + " · " + loans(p));
        // 상자에 넣기
        SimpleContainer box = new SimpleContainer(27);
        ChestMenu chestMenu = ChestMenu.threeRows(9701, p.getInventory(), box);
        LoanGear.guard(p, chestMenu);
        chestMenu.broadcastChanges();
        int slot = -1;
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) if (LoanGear.is(p.getInventory().getItem(i))) slot = i;
        ItemStack moving = p.getInventory().getItem(slot).copy();
        p.getInventory().setItem(slot, ItemStack.EMPTY);
        chestMenu.getSlot(0).set(moving);
        chestMenu.broadcastChanges();
        SelfTest.check("3.97.0 EC-4 a loan put into a chest comes straight back to the bag (the same tick — before a hopper could move it)",
                box.getItem(0).isEmpty() && loans(p) == 1, box.getItem(0) + " · " + loans(p));
        // 작업대 칸 (가방의 2×2)
        LoanGear.guard(p, p.inventoryMenu);
        p.inventoryMenu.broadcastChanges();
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) if (LoanGear.is(p.getInventory().getItem(i))) slot = i;
        moving = p.getInventory().getItem(slot).copy();
        p.getInventory().setItem(slot, ItemStack.EMPTY);
        p.inventoryMenu.getSlot(1).set(moving);
        p.inventoryMenu.broadcastChanges();
        SelfTest.check("3.97.0 EC-4 a loan can't be used as a crafting ingredient (taken out of the crafting grid at once)",
                p.inventoryMenu.getSlot(1).getItem().isEmpty() && loans(p) == 1, p.inventoryMenu.getSlot(1).getItem() + " · " + loans(p));
        // 쓰러짐
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) if (LoanGear.is(p.getInventory().getItem(i))) slot = i;
        ItemStack lost = p.getInventory().getItem(slot).copy();
        p.getInventory().setItem(slot, ItemStack.EMPTY);
        List<ItemEntity> drops = new ArrayList<>();
        drops.add(new ItemEntity(level, p.getX(), p.getY(), p.getZ(), lost));
        drops.add(new ItemEntity(level, p.getX(), p.getY(), p.getZ(), new ItemStack(Items.DIRT)));
        LivingDropsEvent de = new LivingDropsEvent(p, level.damageSources().generic(), drops, 0, false);
        LoanGear.onDrops(de);
        int kept = LoanGear.keptForTest(p);
        LoanGear.restoreKeptForTest(p);
        SelfTest.check("3.97.0 EC-4 a loan isn't dropped on death: held and given back when you stand up again (other drops fall as usual)",
                drops.size() == 1 && kept == 1 && loans(p) == 1 && LoanGear.keptForTest(p) == 0, drops.size() + " drops · kept " + kept + " · " + loans(p));
        // 팔기 · 강화 · 인챈트 · 모루 · 납품
        ItemStack loan = loanIn(p);
        ItemStack plain = new ItemStack(loan.getItem());
        ShopData.Entry e = new ShopData.Entry(plain.copy(), 100, 50, "weapon", false, true, true, false);
        ShopData d = new ShopData("t397", 1, "t", "장비 상인", "", List.of(), List.of(e), new double[]{1, 1, 1}, 1, 0, 1, 1);
        boolean noSell = d.findSellEntry(loan) == -1 && d.findSellEntry(plain) == 0;
        boolean noEnhance = !Enhance.enhanceable(loan) && Enhance.enhanceable(plain);
        boolean noEnchant = !MagicGacha.rerollable(MagicConfig.get(), loan);
        AnvilUpdateEvent av = new AnvilUpdateEvent(loan.copy(), new ItemStack(Items.NETHERITE_INGOT), "x", 0, p);
        LoanGear.onAnvil(av);
        String target = String.valueOf(ForgeRegistries.ITEMS.getKey(loan.getItem()));
        boolean noDeliver = QuestManager.countItems(p, target) == 0;
        SelfTest.check("3.97.0 EC-4 a loan can't be sold (shops · the player shop), enhanced, rerolled at the rune altar, worked on an anvil or handed in for a delivery",
                noSell && noEnhance && noEnchant && av.isCanceled() && noDeliver,
                "sell " + noSell + " · enhance " + noEnhance + " · altar " + noEnchant + " · anvil " + av.isCanceled() + " · deliver " + noDeliver);
        // 액자에 걸기 (대여 장비를 손에 들고 — 가방 어디에 있든 꺼내 주 손으로)
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) if (LoanGear.is(p.getInventory().getItem(i))) slot = i;
        ItemStack inHand = p.getInventory().getItem(slot).copy();
        p.getInventory().setItem(slot, ItemStack.EMPTY);
        p.setItemInHand(InteractionHand.MAIN_HAND, inHand);
        ItemFrame frame = new ItemFrame(level, BlockPos.containing(p.position()).above(2), net.minecraft.core.Direction.NORTH);
        PlayerInteractEvent.EntityInteract ei = new PlayerInteractEvent.EntityInteract(p, InteractionHand.MAIN_HAND, frame);
        LoanGear.onEntityInteract(ei);
        SelfTest.check("3.97.0 EC-4 a loan can't be hung in an item frame or put on an armor stand",
                ei.isCanceled() && frame.getItem().isEmpty(), ei.isCanceled() + " · " + frame.getItem());
        // 남이 가진 대여 장비 → 주인에게
        ItemStack theirs = p.getMainHandItem().copy();
        p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        q.getInventory().add(theirs);
        LoanGear.check(q);
        SelfTest.check("3.97.0 EC-4 a loan that ends up with someone else goes back to its owner within a second",
                loans(q) == 0 && loans(p) == 1, loans(q) + " · " + loans(p));
    }

    // ------------------------------------------------------------------ 돌려받기 · 다시 빌려주기

    private static void giveBack(FakePlayer p) {
        QuestDef w = QuestManager.loaded().quests.get(Q1);
        if (w == null) return;
        Item it = loanIn(p).getItem();
        int before = LoanGear.returnedForTest;
        QuestManager.progressOf(p).active.remove(Q1);
        LoanGear.questEnded(p, Q1, true);
        SelfTest.check("3.97.0 EC-4 finishing the quest takes the loan back and remembers it (for the coming gear commissions: \"you can earn this\")",
                loans(p) == 0 && !LoanGear.lent(p, Q1) && LoanGear.returnedForTest == before + 1 && LoanGear.seen(p).contains(String.valueOf(ForgeRegistries.ITEMS.getKey(it))),
                loans(p) + " · " + LoanGear.seen(p));
        // 다른 길로 끝난 대여(명령으로 끝냄 등)도 1초 점검에서 돌려받는다
        QuestManager.progressOf(p).active.put(Q1, new int[w.objectives.size()]);
        LoanGear.issue(p, w);
        QuestManager.progressOf(p).active.remove(Q1);
        LoanGear.check(p);
        SelfTest.check("3.97.0 EC-4 a loan whose quest ended some other way (an admin command) is taken back by the next check",
                loans(p) == 0 && !LoanGear.lent(p, Q1), String.valueOf(loans(p)));
        // 접속할 때: 진행 중인데 장비가 없으면(3.97.0 전에 받은 퀘스트 · 잃은 것) 새로 빌려주고, 옛 번호의 장비는 거둔다
        QuestManager.progressOf(p).active.put(Q1, new int[w.objectives.size()]);
        LoanGear.issue(p, w);
        ItemStack old = loanIn(p).copy();
        long oldSid = LoanGear.sidForTest(p, Q1);
        p.getInventory().clearContent();
        int n = LoanGear.login(p);
        long newSid = LoanGear.sidForTest(p, Q1);
        p.getInventory().add(old);
        LoanGear.check(p);
        SelfTest.check("3.97.0 EC-4 logging in with a loan quest but no loaned gear (taken before 3.97.0, or lost) lends it again — an older copy turning up is collected",
                n == 1 && newSid != oldSid && loans(p) == 1 && LoanGear.sidForTest(p, Q1) == newSid, n + " · " + loans(p));
        // 그만두면 돌려받는다
        QuestManager.progressOf(p).active.remove(Q1);
        LoanGear.questEnded(p, Q1, false);
        SelfTest.check("3.97.0 EC-4 giving up the quest takes the loan back too", loans(p) == 0 && !LoanGear.lent(p, Q1), String.valueOf(loans(p)));
    }
}
