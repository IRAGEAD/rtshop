package com.rtshop.test;

import com.google.gson.JsonParser;
import com.rtshop.job.CookMade;
import com.rtshop.job.CookPotions;
import com.rtshop.job.JobConfig;
import com.rtshop.quest.QuestActs;
import com.rtshop.quest.QuestDef;
import com.rtshop.quest.QuestManager;
import com.rtshop.rules.FoodScale;
import com.rtshop.shop.Restaurant;
import com.rtshop.shop.ShopData;
import com.rtshop.shop.ShopServer;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.fml.ModList;

import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static com.rtshop.test.SelfTest.check;

/**
 * 3.87 자체 점검 (docs/requests_261129.txt 의 M-23 · M-65 요리사의 물약, M-24 · M-61 요리사가 만든 음식, M-27 · M-49 · M-44 직업 선행 퀘스트).
 */
final class Test387 {
    private Test387() {
    }

    static void run(MinecraftServer server, ServerLevel level, FakePlayer a, FakePlayer b, int gx, int y, int gz) {
        SelfTest.section("3.87 (11-29 requests: cook potions, cook-made food, job quests you do rather than hand in)");
        step("quest file", Test387::questFile);
        step("acts", () -> acts(server, level, gx, y, gz));
        step("kill with", () -> killWith(level));
        step("cook food", () -> cookFood(server, level));
        step("potions", () -> potions(server, level, gx, y, gz));
        step("restaurant", () -> restaurant(server));
        step("tickets and prices (11-29 09:51)", () -> rules0951(server, level));
        step("monster cap (11-29 10:10)", Test387::monsterCap);
    }

    /** N-10 (사용자 11-29 10:10 "마인크래프트 기본 몹들의 스폰률을 살짝 하향"): 둘레의 몬스터 수 상한 70 → 56. */
    private static void monsterCap() {
        com.rtshop.rules.MobRules.Config c = com.rtshop.rules.MobRules.get();
        int now = net.minecraft.world.entity.MobCategory.MONSTER.getMaxInstancesPerChunk();
        int full = com.rtshop.rules.MobRules.applyMonsterCap(1.0);
        int back = com.rtshop.rules.MobRules.applyMonsterCap(c.monsterCapScale);
        check("3.87 N-10 fewer vanilla monsters around each player: the monster cap is 80% of vanilla (70 → 56), other mob kinds unchanged, and monsterCapScale 1 puts it back",
                Math.abs(c.monsterCapScale - 0.8) < 1e-9 && now == 56 && full == 70 && back == 56
                        && net.minecraft.world.entity.MobCategory.CREATURE.getMaxInstancesPerChunk() == 10
                        && net.minecraft.world.entity.MobCategory.AMBIENT.getMaxInstancesPerChunk() == 15,
                c.monsterCapScale + " now=" + now + " full=" + full + " back=" + back);
    }

    static void step(String name, Test386.Body body) {
        try {
            body.run();
        } catch (Throwable t) {
            check("3.87 " + name + " ran without an error", false, t.toString());
            com.rtshop.RtShop.LOGGER.error("[rtshop-selftest] 3.87 {} crashed", name, t);
        }
    }

    static void setJob(MinecraftServer server, FakePlayer p, String slot, String job) {
        com.rtshop.job.JobData.get(server).of(p.getUUID()).set(slot, job, 0);
    }

    static QuestDef install(String json) {
        QuestDef q = QuestDef.parse(JsonParser.parseString(json).getAsJsonObject());
        QuestManager.loaded().quests.put(q.id, q);
        return q;
    }

    // ------------------------------------------------------------------ M-27 · M-49: 직업 선행 퀘스트 파일

    private static void questFile() {
        StringBuilder bad = new StringBuilder();
        for (String j : List.of("swordsman", "warrior", "tank", "archer", "mage", "farmer", "fisher", "miner", "cook")) {
            Set<QuestDef.Type> types = EnumSet.noneOf(QuestDef.Type.class);
            int deliver = 0, kill = 0;
            for (int i = 1; i <= 7; i++) {
                QuestDef q = QuestManager.loaded().quests.get("job_" + j + "_" + i);
                if (q == null) {
                    bad.append("job_").append(j).append('_').append(i).append(" missing; ");
                    continue;
                }
                if (q.objectives.isEmpty()) bad.append(q.id).append(" has no goal; ");
                for (QuestDef.Objective ob : q.objectives) {
                    types.add(ob.type);
                    if (ob.type == QuestDef.Type.DELIVER) deliver++;
                    if (ob.type == QuestDef.Type.KILL) kill++;
                }
            }
            if (deliver > 0 || types.size() < 3 || kill > 5) bad.append(j).append(' ').append(types).append(" deliver ").append(deliver).append(" kill ").append(kill).append("; ");
        }
        check("3.87 M-27 · M-49 every job's 7-step quest chain has you do the job: no item hand-ins, at least 3 kinds of goals, at most 5 kill goals",
                bad.length() == 0, bad.toString());
        QuestDef q = QuestDef.parse(JsonParser.parseString("{\"id\":\"t387_parse\",\"title\":\"t\",\"giver\":\"quest_guide\",\"objectives\":["
                + "{\"type\":\"KILL\",\"target\":\"*@sword\"},{\"type\":\"SELL\",\"target\":\"*@restaurant\",\"count\":2},{\"type\":\"ENDURE\",\"target\":\"*\",\"count\":9}]}").getAsJsonObject());
        QuestDef back = QuestDef.parse(q.toJson());
        check("3.87 new goal kinds read and write: kill with a weapon (\"*@sword\"), sell at a shop (\"*@restaurant\"), endure",
                q.objectives.get(0).with.equals("sword") && q.objectives.get(0).target.equals("*") && q.objectives.get(1).at.equals("restaurant")
                        && q.objectives.get(1).target.equals("*") && back.objectives.get(0).with.equals("sword") && back.objectives.get(1).at.equals("restaurant")
                        && back.objectives.get(2).type == QuestDef.Type.ENDURE && back.objectives.get(2).count == 9,
                q.toJson().toString());
        QuestDef cook5 = QuestManager.loaded().quests.get("job_cook_5");
        boolean sells = cook5 != null && cook5.objectives.stream().anyMatch(o -> o.type == QuestDef.Type.SELL && "restaurant".equals(o.at));
        check("3.87 M-44 the cook quest has you sell your dishes to the restaurant owner", sells);
    }

    // ------------------------------------------------------------------ 해 보는 목표

    private static void acts(MinecraftServer server, ServerLevel level, int gx, int y, int gz) {
        FakePlayer p = Test386.fresh(level, "t387_acts");
        com.rtshop.job.JobData.get(server).clear(p.getUUID());
        QuestDef q = install("{\"id\":\"t387_acts\",\"title\":\"t\",\"giver\":\"quest_guide\",\"objectives\":["
                + "{\"type\":\"CRAFT\",\"target\":\"minecraft:bread\",\"count\":3},"
                + "{\"type\":\"BUY\",\"target\":\"weapon:sword\",\"at\":\"blacksmith\"},"
                + "{\"type\":\"SELL\",\"target\":\"*\",\"at\":\"restaurant\",\"count\":2},"
                + "{\"type\":\"HARVEST\",\"target\":\"minecraft:wheat\",\"count\":2},"
                + "{\"type\":\"MINE\",\"target\":\"#forge:ores/coal\",\"count\":2},"
                + "{\"type\":\"FISH\",\"target\":\"#minecraft:fishes\",\"count\":2},"
                + "{\"type\":\"CAST\",\"target\":\"*\"},"
                + "{\"type\":\"ENDURE\",\"target\":\"*\",\"count\":5}]}");
        try {
            boolean accepted = QuestManager.accept(p, q.id, null);
            ShopData rest = ShopServer.shops().get(Restaurant.ID);
            boolean lockedBefore = false, openDuring = false;
            if (rest != null) {
                openDuring = Restaurant.viewFor(p, rest).sellLockNote.isEmpty();
            }
            int roomBefore = QuestManager.sellRoom(p, Restaurant.ID, new ItemStack(Items.BREAD));
            // 만들기: 조합대에서 빵 3개 (제작 이벤트)
            net.minecraftforge.common.MinecraftForge.EVENT_BUS.post(new net.minecraftforge.event.entity.player.PlayerEvent.ItemCraftedEvent(p,
                    new ItemStack(Items.BREAD, 3), new net.minecraft.world.SimpleContainer(9)));
            // 사기: 다른 상점 · 검이 아닌 것은 세지 않는다
            QuestActs.traded(p, "general", new ItemStack(Items.IRON_SWORD), 1, false);
            QuestActs.traded(p, "blacksmith", new ItemStack(Items.IRON_AXE), 1, false);
            int[] mid = QuestManager.progressOf(p, q.id);
            boolean buyStrict = mid != null && mid[1] == 0;
            QuestActs.traded(p, "blacksmith", new ItemStack(Items.IRON_SWORD), 1, false);
            // 팔기: 식당 주인에게 2개
            QuestActs.traded(p, Restaurant.ID, new ItemStack(Items.BREAD), 2, true);
            int roomAfter = QuestManager.sellRoom(p, Restaurant.ID, new ItemStack(Items.BREAD));
            if (rest != null) lockedBefore = !Restaurant.viewFor(p, rest).sellLockNote.isEmpty();
            // 거두기: 덜 자란 밀은 세지 않는다
            BlockState young = Blocks.WHEAT.defaultBlockState();
            BlockState ripe = Blocks.WHEAT.defaultBlockState().setValue(CropBlock.AGE, 7);
            boolean ripeRule = QuestActs.ripe(ripe) && !QuestActs.ripe(young);
            QuestActs.harvested(p, ripe);
            QuestActs.harvested(p, ripe);
            // 캐기: 부수기 이벤트 (석탄 광석 2, 돌 1 은 세지 않음)
            BlockPos pos = new BlockPos(gx + 3, y + 40, gz + 3);
            QuestActs.onBreak(new BlockEvent.BreakEvent(level, pos, Blocks.COAL_ORE.defaultBlockState(), p));
            QuestActs.onBreak(new BlockEvent.BreakEvent(level, pos, Blocks.STONE.defaultBlockState(), p));
            QuestActs.onBreak(new BlockEvent.BreakEvent(level, pos, Blocks.DEEPSLATE_COAL_ORE.defaultBlockState(), p));
            // 낚기 · 주문 · 버티기
            QuestActs.fished(p, new ItemStack(Items.COD, 2));
            QuestActs.cast(p, "irons_spellbooks:firebolt");
            QuestActs.endured(p, 2.5F);
            QuestActs.endured(p, 2.0F);
            int[] pg = QuestManager.progressOf(p, q.id);
            String got = pg == null ? "null" : java.util.Arrays.toString(pg);
            check("3.87 new goals fill from what you do: make 3, buy a sword at the Equipment Merchant, sell 2 to the restaurant owner, harvest 2, mine 2 coal ore, catch 2 fish, cast 1, endure 5",
                    accepted && pg != null && pg.length == 8 && pg[0] == 3 && pg[1] == 1 && pg[2] == 2 && pg[3] == 2 && pg[4] == 2 && pg[5] == 2 && pg[6] == 1 && pg[7] == 5
                            && QuestManager.objectivesDone(p, q.id), accepted + " " + got);
            check("3.87 buying the wrong thing or at the wrong shop doesn't count; only ripe crops count", buyStrict && ripeRule, mid == null ? "null" : java.util.Arrays.toString(mid));
            check("3.87 M-44 someone on the cook quest may sell that many dishes to the restaurant owner (the sell tab opens), then it closes again",
                    rest == null || (openDuring && roomBefore == 2 && roomAfter == 0 && lockedBefore), openDuring + " " + roomBefore + " " + roomAfter + " " + lockedBefore);
        } finally {
            QuestManager.loaded().quests.remove(q.id);
            QuestManager.reset(p);
        }
    }

    // ------------------------------------------------------------------ 처치의 무기 조건

    private static void killWith(ServerLevel level) {
        FakePlayer p = Test386.fresh(level, "t387_with");
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD));
        DamageSource melee = p.damageSources().playerAttack(p);
        Arrow arrow = new Arrow(level, p);
        DamageSource shot = p.damageSources().arrow(arrow, p);
        DamageSource magic = p.damageSources().indirectMagic(p, p);
        boolean sword = QuestActs.withOk(p, melee, "sword") && !QuestActs.withOk(p, melee, "axe") && QuestActs.withOk(p, melee, "axe,sword");
        boolean bow = QuestActs.withOk(p, shot, "bow,crossbow") && !QuestActs.withOk(p, shot, "sword");
        boolean spell = QuestActs.withOk(p, magic, "magic") && !QuestActs.withOk(p, melee, "magic");
        boolean shieldBefore = QuestActs.withOk(p, melee, "shield");
        p.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.SHIELD));
        boolean shield = !shieldBefore && QuestActs.withOk(p, melee, "shield");
        check("3.87 kill goals can ask for a weapon: sword by hand, arrows for bow/crossbow, spell damage for magic, a shield held",
                sword && bow && spell && shield, sword + " " + bow + " " + spell + " " + shield);
        boolean targets = QuestManager.itemTarget(new ItemStack(Items.IRON_SWORD), "weapon:sword") && !QuestManager.itemTarget(new ItemStack(Items.IRON_AXE), "weapon:sword")
                && QuestManager.itemTarget(new ItemStack(Items.SHIELD), "weapon:shield") && QuestManager.itemTarget(new ItemStack(Items.IRON_AXE), "minecraft:iron_sword,minecraft:iron_axe")
                && QuestManager.itemTarget(new ItemStack(Items.COD), "*");
        check("3.87 item goals can name a weapon kind (weapon:sword), a shield, or several items", targets);
        QuestDef q = install("{\"id\":\"t387_kill\",\"title\":\"t\",\"giver\":\"quest_guide\",\"objectives\":[{\"type\":\"KILL\",\"target\":\"minecraft:zombie\",\"with\":\"sword\",\"count\":3}]}");
        Zombie z = EntityType.ZOMBIE.create(level);
        try {
            QuestManager.accept(p, q.id, null);
            QuestManager.onKill(p, z, melee);       // 검으로
            QuestManager.onKill(p, z);              // 누가 어떻게 잡았는지 모름 (파티 몫) → 세지 않음
            p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_AXE));
            QuestManager.onKill(p, z, p.damageSources().playerAttack(p));   // 도끼로 → 세지 않음
            int[] pg = QuestManager.progressOf(p, q.id);
            check("3.87 a 'with a sword' kill goal counts only sword kills you make yourself", pg != null && pg[0] == 1, pg == null ? "null" : java.util.Arrays.toString(pg));
        } finally {
            QuestManager.loaded().quests.remove(q.id);
            QuestManager.reset(p);
            if (z != null) z.discard();
        }
    }

    // ------------------------------------------------------------------ M-24 · M-61: 요리사가 만든 음식

    private static int count(FakePlayer p, Item item, boolean chef) {
        int n = 0;
        for (ItemStack s : p.getInventory().items) if (!s.isEmpty() && s.is(item) && CookMade.is(s) == chef) n += s.getCount();
        return n;
    }

    private static void cookFood(MinecraftServer server, ServerLevel level) {
        FakePlayer cook = Test386.fresh(level, "t387_cook"), eater = Test386.fresh(level, "t387_eater");
        com.rtshop.job.JobData.get(server).clear(eater.getUUID());
        setJob(server, cook, JobConfig.LIFE, "cook");
        try {
            ItemStack bread = new ItemStack(Items.BREAD);
            CookMade.onMade(cook, bread, true);
            ItemStack bread2 = new ItemStack(Items.BREAD);
            CookMade.onMade(eater, bread2, true);
            check("3.87 M-24 food a cook makes carries the cook's name; food anyone else makes doesn't",
                    CookMade.is(bread) && CookMade.chef(bread).equals(cook.getGameProfile().getName()) && !CookMade.is(bread2), bread.getTag() + " / " + bread2.getTag());
            // Shift+클릭으로 만든 빵 3개 (이미 가방에 표시 없는 빵 5개가 있었다)
            cook.getInventory().add(new ItemStack(Items.BREAD, 5));
            CookMade.onMade(cook, new ItemStack(Items.BREAD, 3), false);
            check("3.87 M-24 shift-clicked food gets the mark too (as many as were made)", count(cook, Items.BREAD, true) == 3 && count(cook, Items.BREAD, false) == 2,
                    count(cook, Items.BREAD, true) + " marked, " + count(cook, Items.BREAD, false) + " plain");
            // 요리 기구에서 받은 음식: 앞뒤를 비교해 늘어난 만큼
            cook.getInventory().clearContent();
            Map<Item, Integer> before = CookMade.counts(cook);
            cook.getInventory().add(new ItemStack(Items.COOKED_BEEF, 2));
            CookMade.gained(cook, before, CookMade.counts(cook));
            check("3.87 M-24 food that comes out of a cooking tool (before/after) gets the mark", count(cook, Items.COOKED_BEEF, true) == 2, String.valueOf(count(cook, Items.COOKED_BEEF, true)));
            // 배고픔: 스테이크 8칸 — 아무나 표시 없음 8, 표시 있음 8+1(15%), 요리사가 먹으면 표시 있음 8+3(15%+20%), 요리사도 표시 없으면 8
            ItemStack plain = new ItemStack(Items.COOKED_BEEF), chef = new ItemStack(Items.COOKED_BEEF);
            CookMade.mark(chef, "t");
            FoodProperties base = Items.COOKED_BEEF.getFoodProperties();
            int ePlain = FoodScale.scale(Items.COOKED_BEEF, plain, eater, base).getNutrition();
            int eChef = FoodScale.scale(Items.COOKED_BEEF, chef, eater, base).getNutrition();
            int cPlain = FoodScale.scale(Items.COOKED_BEEF, plain, cook, base).getNutrition();
            int cChef = FoodScale.scale(Items.COOKED_BEEF, chef, cook, base).getNutrition();
            check("3.87 M-24 · M-61 cook-made food fills +15% for anyone, and the cook's +20% passive only applies to cook-made food",
                    ePlain == 8 && eChef == 9 && cPlain == 8 && cChef == 11, ePlain + " " + eChef + " " + cPlain + " " + cChef);
            ItemStack apple = new ItemStack(Items.GOLDEN_APPLE);
            CookMade.mark(apple, "t");
            FoodProperties gp = FoodScale.scale(Items.GOLDEN_APPLE, apple, eater, Items.GOLDEN_APPLE.getFoodProperties());
            int regen = 0, absorb = 0;
            for (com.mojang.datafixers.util.Pair<MobEffectInstance, Float> e : gp.getEffects()) {
                if (e.getFirst().getEffect() == net.minecraft.world.effect.MobEffects.REGENERATION) regen = e.getFirst().getDuration();
                if (e.getFirst().getEffect() == net.minecraft.world.effect.MobEffects.ABSORPTION) absorb = e.getFirst().getDuration();
            }
            check("3.87 M-61 cook-made food's effects last 50% longer (golden apple: regeneration 5 s → 7.5 s, absorption 2 min → 3 min)",
                    regen == 150 && absorb == 3600, regen + " " + absorb);
            boolean real = !FoodScale.mixed() || chef.getFoodProperties(eater).getNutrition() == 9;
            check("3.87 M-24 what eating actually fills is the same number (item food value with the mark)", real, String.valueOf(chef.getFoodProperties(eater)));
        } finally {
            com.rtshop.job.JobData.get(server).clear(cook.getUUID());
        }
    }

    // ------------------------------------------------------------------ M-23 · M-65: 요리사의 물약

    private static ItemStack craft(FakePlayer p, ServerLevel level, BlockPos pos, Item... ings) {
        CraftingMenu menu = new CraftingMenu(87, p.getInventory(), ContainerLevelAccess.create(level, pos));
        for (int i = 0; i < ings.length; i++) menu.getSlot(1 + i).set(new ItemStack(ings[i]));
        menu.slotsChanged(menu.getSlot(1).container);
        ItemStack out = menu.getSlot(0).getItem().copy();
        for (int i = 1; i <= 9; i++) menu.getSlot(i).set(ItemStack.EMPTY);
        return out;
    }

    private static void potions(MinecraftServer server, ServerLevel level, int gx, int y, int gz) {
        StringBuilder reg = new StringBuilder();
        for (var ro : CookPotions.all()) {
            ResourceLocation id = net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(ro.get());
            if (id == null || !id.getNamespace().equals("rtshop")) reg.append(ro.getId()).append(' ');
        }
        // 3.88 (N-13 ~ N-16): 여덟 가지 (신속 둘 더), 수치를 올림
        check("3.87 · 3.88 the eight cook potions are in the game (health, mana, might, swiftness × quick and lasting)",
                reg.length() == 0 && CookPotions.all().size() == 8, reg.toString());
        FakePlayer p = Test386.fresh(level, "t387_drink");
        p.removeAllEffects();
        p.setHealth(5F);
        CookPotions.drink(p, CookPotions.Kind.HEALTH, false);
        float h = p.getHealth();
        CookPotions.drink(p, CookPotions.Kind.HEALTH, true);
        MobEffectInstance mend = p.getEffect(CookPotions.MENDING.get());
        check("3.88 N-14 healing tonic heals ♥5 at once; the lasting one heals ♥15 over 30 seconds", Math.abs(h - 15F) < 0.01 && mend != null && mend.getDuration() == 600
                        && Math.abs(CookPotions.HEAL_PER_SECOND * 30 - 30F) < 1e-6,
                h + " " + (mend == null ? "none" : mend.getDuration()));
        p.removeAllEffects();
        double atk0 = p.getAttributeValue(Attributes.ATTACK_DAMAGE);
        CookPotions.drink(p, CookPotions.Kind.MIGHT, false);
        double atk1 = p.getAttributeValue(Attributes.ATTACK_DAMAGE);
        MobEffectInstance m1 = p.getEffect(CookPotions.MIGHT.get());
        p.removeAllEffects();
        CookPotions.drink(p, CookPotions.Kind.MIGHT, true);
        double atk2 = p.getAttributeValue(Attributes.ATTACK_DAMAGE);
        MobEffectInstance m2 = p.getEffect(CookPotions.MIGHT.get());
        p.removeAllEffects();
        check("3.88 N-14 tonic of might: attack +20% for 1 min; the lasting one +30% for 5 min",
                Math.abs(atk1 - atk0 * 1.20) < 1e-6 && Math.abs(atk2 - atk0 * 1.30) < 1e-6 && m1 != null && m1.getDuration() == 1200 && m2 != null && m2.getDuration() == 6000,
                atk0 + " → " + atk1 + " / " + atk2);
        double sp0 = p.getAttributeValue(Attributes.MOVEMENT_SPEED);
        CookPotions.drink(p, CookPotions.Kind.SWIFT, false);
        double sp1 = p.getAttributeValue(Attributes.MOVEMENT_SPEED);
        MobEffectInstance s1 = p.getEffect(CookPotions.SWIFTNESS.get());
        p.removeAllEffects();
        CookPotions.drink(p, CookPotions.Kind.SWIFT, true);
        double sp2 = p.getAttributeValue(Attributes.MOVEMENT_SPEED);
        MobEffectInstance s2 = p.getEffect(CookPotions.SWIFTNESS.get());
        p.removeAllEffects();
        check("3.88 N-16 new tonic of swiftness: move speed +25% for 90 s; the lasting one +35% for 5 min",
                Math.abs(sp1 - sp0 * 1.25) < 1e-6 && Math.abs(sp2 - sp0 * 1.35) < 1e-6 && s1 != null && s1.getDuration() == 1800 && s2 != null && s2.getDuration() == 6000,
                sp0 + " → " + sp1 + " / " + sp2);
        if (ModList.get().isLoaded("irons_spellbooks")) {
            com.rtshop.compat.SpellMana.setManaForTest(p, 0F);
            CookPotions.drink(p, CookPotions.Kind.MANA, false);
            float mana = com.rtshop.compat.SpellMana.mana(p);
            CookPotions.drink(p, CookPotions.Kind.MANA, true);
            MobEffectInstance flow = p.getEffect(CookPotions.MANA_FLOW.get());
            check("3.88 N-14 mana tonic gives 80 mana at once; the lasting one gives 300 mana over 30 seconds", Math.abs(mana - 80F) < 0.01 && flow != null && flow.getDuration() == 600,
                    mana + " " + (flow == null ? "none" : flow.getDuration()));
            p.removeAllEffects();
        } else {
            float r = com.rtshop.compat.SpellMana.restore(p, 30F);
            check("3.87 M-65 without Iron's Spells the mana tonic does nothing (no error)", r < 0, String.valueOf(r));
        }
        // 3.88 N-13: Kaleidoscope Cookery 가 있으면 육수 냄비 조리법(유리병으로 뜸)만, 없으면 요리사만 쓰는 조합대 조리법
        boolean kc = ModList.get().isLoaded("kaleidoscope_cookery");
        var table = server.getRecipeManager().byKey(new ResourceLocation("rtshop", "cook_potion_health")).orElse(null);
        var pot = server.getRecipeManager().byKey(new ResourceLocation("rtshop", "cook_potion_health_stockpot")).orElse(null);
        int pots = 0, tables = 0;
        for (var ro : CookPotions.all()) {
            String path = ro.getId().getPath();
            if (server.getRecipeManager().byKey(new ResourceLocation("rtshop", path + "_stockpot")).isPresent()) pots++;
            if (server.getRecipeManager().byKey(new ResourceLocation("rtshop", path)).isPresent()) tables++;
        }
        check("3.88 N-13 the potions are brewed in Kaleidoscope's stockpot when that mod is there (no crafting-table recipe then); without it, a crafting-table recipe only a cook may use",
                kc ? pot != null && String.valueOf(net.minecraftforge.registries.ForgeRegistries.RECIPE_SERIALIZERS.getKey(pot.getSerializer())).startsWith("kaleidoscope_cookery:stockpot")
                        && table == null && pots == 8 && tables == 0
                        : table instanceof CookPotions.JobShapeless js && "cook".equals(js.job) && pot == null && tables == 8 && pots == 0,
                "kc=" + kc + " pot=" + pot + " table=" + table + " pots=" + pots + " tables=" + tables);
        if (kc) return;
        FakePlayer cook = Test386.fresh(level, "t387_brewer"), other = Test386.fresh(level, "t387_notcook");
        com.rtshop.job.JobData.get(server).clear(other.getUUID());
        setJob(server, cook, JobConfig.LIFE, "cook");
        BlockPos pos = new BlockPos(gx, y, gz);
        QuestDef q = install("{\"id\":\"t387_brew\",\"title\":\"t\",\"giver\":\"quest_guide\",\"objectives\":[{\"type\":\"CRAFT\",\"target\":\"rtshop:cook_potion_health\"}]}");
        Item[] ings = {Items.GLASS_BOTTLE, Items.GLISTERING_MELON_SLICE, Items.APPLE, Items.SWEET_BERRIES, Items.SWEET_BERRIES, Items.HONEY_BOTTLE};
        try {
            ItemStack byCook = craft(cook, level, pos, ings);
            ItemStack byOther = craft(other, level, pos, ings);
            QuestManager.accept(other, q.id, null);
            ItemStack byQuest = craft(other, level, pos, ings);
            check("3.87 M-65 only a cook can craft the potions (or someone whose cook quest asks for one) — crafting table only without Kaleidoscope Cookery",
                    byCook.is(CookPotions.HEALTH.get()) && byOther.isEmpty() && byQuest.is(CookPotions.HEALTH.get()), byCook + " / " + byOther + " / " + byQuest);
        } finally {
            QuestManager.loaded().quests.remove(q.id);
            QuestManager.reset(other);
            com.rtshop.job.JobData.get(server).clear(cook.getUUID());
        }
    }

    // ------------------------------------------------------------------ 요청 (11-29 09:51): 표 · 값 · 주문 벌칙 · 굽기 음식

    private static void rules0951(MinecraftServer server, ServerLevel level) throws Exception {
        // N-1: 성 이동권 값 = 귀가권과 같게 (잡화점)
        ShopData general = ShopServer.shops().get("general");
        long pass = -1, home = -1;
        if (general != null) for (ShopData.Entry e : general.entries) {
            if (e.stack.is(com.rtshop.item.ModItems.CASTLE_PASS.get())) pass = e.price;
            if (e.stack.is(com.rtshop.item.ModItems.HOME_TICKET.get())) home = e.price;
        }
        check("3.87 N-1 the castle pass now costs about what the home ticket does (5,000 G)", pass == 5000 && home == 5000, pass + " / " + home);
        // N-3: 쿨타임 10분 (옛 기본값 30초 · 20분을 가진 파일은 10분으로, 고친 값은 그대로)
        com.rtshop.rules.TownSpawn.Config t = com.rtshop.rules.TownSpawn.fresh();
        java.lang.reflect.Method fj = com.rtshop.rules.TownSpawn.Config.class.getDeclaredMethod("fromJson", com.google.gson.JsonObject.class);
        fj.setAccessible(true);
        com.google.gson.JsonObject old = new com.google.gson.JsonObject();
        old.addProperty("version", 4);
        old.addProperty("castleCooldownSeconds", 30);
        old.addProperty("homeCooldownMinutes", 20);
        com.rtshop.rules.TownSpawn.Config moved = (com.rtshop.rules.TownSpawn.Config) fj.invoke(null, old);
        old.addProperty("castleCooldownSeconds", 45);
        com.rtshop.rules.TownSpawn.Config edited = (com.rtshop.rules.TownSpawn.Config) fj.invoke(null, old);
        check("3.87 N-3 both tickets wait 10 minutes (a file with the old defaults 30 s · 20 min moves to 10 min, an edited value stays)",
                t.castleCooldownSeconds == 600 && t.homeCooldownMinutes == 10 && moved.castleCooldownSeconds == 600 && moved.homeCooldownMinutes == 10
                        && edited.castleCooldownSeconds == 45,
                t.castleCooldownSeconds + " " + t.homeCooldownMinutes + " / " + moved.castleCooldownSeconds + " " + moved.homeCooldownMinutes + " / " + edited.castleCooldownSeconds);
        // N-4: 하루 10장씩, 따로 센다, 다음 날 다시 10장
        FakePlayer p = Test386.fresh(level, "t387_daily");
        com.rtshop.rules.TownSpawn.Config live = com.rtshop.rules.TownSpawn.get();
        String was = com.rtshop.rules.TownSpawn.testDay;
        com.rtshop.rules.TownSpawn.setForTest(com.rtshop.rules.TownSpawn.fresh());
        com.rtshop.rules.TownSpawn.testDay = "2099-01-01";
        try {
            ItemStack cp = new ItemStack(com.rtshop.item.ModItems.CASTLE_PASS.get()), ht = new ItemStack(com.rtshop.item.ModItems.HOME_TICKET.get());
            int c0 = com.rtshop.rules.TownSpawn.dailyLeft(p, cp), h0 = com.rtshop.rules.TownSpawn.dailyLeft(p, ht);
            com.rtshop.rules.TownSpawn.bought(p, cp, 10);
            com.rtshop.rules.TownSpawn.bought(p, ht, 3);
            int c1 = com.rtshop.rules.TownSpawn.dailyLeft(p, cp), h1 = com.rtshop.rules.TownSpawn.dailyLeft(p, ht);
            com.rtshop.rules.TownSpawn.testDay = "2099-01-02";
            int c2 = com.rtshop.rules.TownSpawn.dailyLeft(p, cp);
            check("3.87 N-4 each ticket can be bought 10 a day, counted separately, and the count resets the next day",
                    c0 == 10 && h0 == 10 && c1 == 0 && h1 == 7 && c2 == 10, c0 + " " + h0 + " → " + c1 + " " + h1 + " → next day " + c2);
        } finally {
            com.rtshop.rules.TownSpawn.testDay = was;
            com.rtshop.rules.TownSpawn.setForTest(live);
        }
        // N-7: 전투 직업의 옛 주문 벌칙이 없다 (새 기본값 · 옛 기본값을 가진 파일은 지움, 운영자가 고친 값은 그대로)
        JobConfig fresh = new JobConfig();
        java.lang.reflect.Method defs = JobConfig.class.getDeclaredMethod("defaults");
        defs.setAccessible(true);
        defs.invoke(fresh);
        StringBuilder left = new StringBuilder();
        for (JobConfig.JobDef d : fresh.jobs.values()) if (d.weapons.containsKey("magic")) left.append(d.id).append(' ');
        fresh.jobs.get("swordsman").weapons.put("magic", new double[]{-0.15, 0});
        fresh.jobs.get("warrior").weapons.put("magic", new double[]{-0.25, 0});
        int n = fresh.upgradeParams(2);
        check("3.87 N-7 combat jobs have no spell penalty of their own any more (a non-mage casts at the chosen 60%); an old default is removed, an edited one kept",
                left.length() == 0 && !fresh.jobs.get("swordsman").weapons.containsKey("magic") && fresh.jobs.get("warrior").weapons.containsKey("magic") && n == 1,
                "left=" + left + " n=" + n);
        // N-8: 엘리스의 구리 마법서 600 G · 일반 등급 주문서 2,500 G (설치된 파일도 옛 기본값이면 고침)
        java.nio.file.Path tmp = java.nio.file.Files.createTempFile("t387_magic", ".json");
        try {
            java.nio.file.Files.writeString(tmp, "{\"items\":[{\"item\":\"irons_spellbooks:copper_spell_book\",\"price\":2000,\"category\":\"book\",\"autoMarkup\":1.5},"
                    + "{\"item\":\"irons_spellbooks:iron_spell_book\",\"price\":4000,\"autoMarkup\":1.5}],\"scrolls\":{\"price\":2000}}");
            boolean changed = com.rtshop.shop.ShopLoader.migrateMagicPrices(tmp);
            String after = java.nio.file.Files.readString(tmp);
            com.google.gson.JsonObject j = JsonParser.parseString(after).getAsJsonObject();
            com.google.gson.JsonObject copper = j.getAsJsonArray("items").get(0).getAsJsonObject(), iron = j.getAsJsonArray("items").get(1).getAsJsonObject();
            boolean ok = changed && copper.get("price").getAsInt() == 300 && !copper.has("autoMarkup") && iron.has("autoMarkup")
                    && j.getAsJsonObject("scrolls").get("price").getAsInt() == 2500;
            check("3.87 N-8 an installed magic shop file gets the copper spell book at price 300 (gear raise ×2 → 600 G) and the common scrolls at 2,500 G (the other books unchanged)", ok, after);
        } finally {
            java.nio.file.Files.deleteIfExists(tmp);
        }
        ShopData magic = ShopServer.shops().get(com.rtshop.shop.MagicShop.ID);
        if (magic != null && ModList.get().isLoaded("irons_spellbooks")) {
            long copper = -1, scroll = -1;
            for (ShopData.Entry e : magic.entries) {
                ResourceLocation id = net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(e.stack.getItem());
                if (id != null && id.toString().equals("irons_spellbooks:copper_spell_book")) copper = e.price;
                if ("scroll".equals(e.category)) scroll = e.price;
            }
            check("3.87 N-8 in the magic shop: copper spell book 600 G, common scrolls 2,500 G", copper == 600 && scroll == 2500, copper + " / " + scroll);
        }
        // N-6 (M-67 ① 가): 굽기로 끝나는 음식의 매입가 — 마지막 계산 기록(lastBakeCapForTest)은 안이 맞는지만 보고,
        // 상한은 지금 가격표에서 바로 확인한다 (다른 점검이 상점을 다시 읽으면 기록이 비므로)
        StringBuilder bad = new StringBuilder();
        for (Map.Entry<String, double[]> e : com.rtshop.shop.ShopLoader.lastBakeCapForTest.entrySet()) {
            double[] v = e.getValue();
            if (!(v[1] < v[0] && v[1] + 1e-6 >= v[2] && v[1] <= v[2] * 1.15 + 0.01)) bad.append(e.getKey()).append(java.util.Arrays.toString(v)).append(' ');
        }
        com.rtshop.shop.ShopLoader.Loaded L = ShopServer.loaded();
        Map<String, com.rtshop.shop.ShopLoader.BuyRoute> routes = com.rtshop.shop.ShopLoader.buyRoutes(L);
        Set<String> bakeTypes = Set.of("minecraft:smelting", "minecraft:smoking", "minecraft:blasting", "minecraft:campfire_cooking");
        double ratio = com.rtshop.shop.PricingConfig.get().sellRatio > 0 ? com.rtshop.shop.PricingConfig.get().sellRatio : 0.5;
        int baked = 0;
        java.util.List<String> over = new java.util.ArrayList<>(), sample = new java.util.ArrayList<>();
        for (com.rtshop.shop.ShopLoader.Price pr : L.prices.values()) {
            if (pr.fixedSell || !pr.sellableSomewhere || pr.rawStock || pr.stack.hasTag() || !pr.stack.isEdible()) continue;
            ResourceLocation rid = net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(pr.stack.getItem());
            com.rtshop.shop.ShopLoader.BuyRoute br = rid == null ? null : routes.get(rid.toString());
            if (br == null || br.cost() <= 0 || !bakeTypes.contains(br.type())) continue;
            baked++;
            double sell = pr.sellUnit >= 0 ? pr.sellUnit : pr.price * ratio;
            double limit = Math.max(br.cost() * 1.10, pr.purchaseNeed) + 0.5;
            if (sample.size() < 6) sample.add(rid.getPath() + " " + Math.round(sell) + "/" + Math.round(br.cost()));
            if (sell > limit) over.add(rid + " " + Math.round(sell) + ">" + Math.round(limit) + " (" + br.recipe() + ")");
        }
        boolean fd = ModList.get().isLoaded("farmersdelight");
        com.rtshop.RtShop.LOGGER.info("[rtshop-selftest] 3.87 bake cap: last {} capped, {} foods end in baking now: {}", com.rtshop.shop.ShopLoader.lastBakeCapForTest.size(), baked, sample);
        if (fd) {
            // 밀 3 + 달걀 1 (126 G) → 반죽 3 → 빵 3: 빵 한 개 재료비 42 G → 약 46 G (전에는 132 G). 반죽의 상점가를 올려 둔 것에 속지 않는지
            com.rtshop.shop.ShopLoader.Price bp = L.prices.get("minecraft:bread");
            double bs = bp == null ? -1 : (bp.sellUnit >= 0 ? bp.sellUnit : bp.price * ratio);
            check("3.87 N-6 bread made from Farmer's Delight dough is bought back for its dough cost +10% (about 46 G, was 132 G) — a raised dough shop price does not hide the cheap way",
                    bp != null && bs > 0 && bs <= 55,
                    bs + " capped " + com.rtshop.shop.ShopLoader.lastBakeCapForTest.get("minecraft:bread") + " raised " + L.raisedIntermediates);
        }
        check("3.87 N-6 food whose cheapest way ends in a furnace, smoker or campfire is bought back for at most that cost (+10% when prepared first, or what a protected recipe costs)",
                bad.length() == 0 && over.isEmpty() && (!fd || baked > 0),
                "baked=" + baked + " " + sample + " over=" + over.subList(0, Math.min(8, over.size())) + " " + bad);
    }

    // ------------------------------------------------------------------ M-23 · M-65: 식당 메뉴로

    private static void restaurant(MinecraftServer server) {
        ShopData rest = ShopServer.shops().get(Restaurant.ID), food = ShopServer.shops().get("food");
        boolean cat = Restaurant.config().categories.contains("potion");
        int inRest = 0, inFood = 0, buyableFood = 0;
        long price = 0;
        if (rest != null) for (ShopData.Entry e : rest.entries) if (e.stack.getItem() instanceof CookPotions.PotionItem) {
            inRest++;
            price = Math.max(price, e.price);
        }
        if (food != null) for (ShopData.Entry e : food.entries) if (e.stack.getItem() instanceof CookPotions.PotionItem) {
            inFood++;
            if (e.buyable) buyableFood++;
        }
        check("3.87 M-23 · M-65 the cook potions are in the food shop's Tonics section (bought from you only) and go on the restaurant menu once a cook sells one",
                cat && inRest == CookPotions.all().size() && inFood == CookPotions.all().size() && buyableFood == 0 && price > 0,   // 3.88: 여덟 가지
                cat + " rest " + inRest + " food " + inFood + " buyable " + buyableFood + " max price " + price);
        if (ModList.get().isLoaded("irons_spellbooks")) {
            ItemStack scroll = com.rtshop.shop.MagicShop.scrollOf("irons_spellbooks:firebolt");
            check("3.87 the mage quest's Firebolt scroll reward can be made", !scroll.isEmpty() && scroll.hasTag(), scroll + " " + scroll.getTag() + " " + com.rtshop.shop.MagicShop.errorForTest);
        }
    }
}
