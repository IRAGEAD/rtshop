package com.rtshop.test;

import com.google.gson.JsonParser;
import com.mojang.authlib.GameProfile;
import com.rtshop.pvp.PetGuard;
import com.rtshop.quest.QuestDef;
import com.rtshop.quest.QuestManager;
import com.rtshop.raid.RaidConfig;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.fml.ModList;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

import static com.rtshop.test.SelfTest.check;

/**
 * 3.86 자체 점검 (docs/requests_261129.txt 의 M-21 · M-31 · M-50 · M-53 · M-57 · M-58 · M-63).
 * M-58(농경지의 물 메우기)은 SelfTest 의 「buying a farmland lot …」 점검에, M-53(? 로 가린 품목)은 화면 점검에 있다.
 */
final class Test386 {
    private Test386() {
    }

    static void run(MinecraftServer server, ServerLevel level, FakePlayer a, FakePlayer b, int gx, int y, int gz) {
        SelfTest.section("3.86 (11-29 requests: pets, skill books, raid picture, casino chips)");
        step("pets", () -> pets(level, gx, y, gz));
        step("late rewards", () -> lateRewards(level));
        step("raid art", Test386::raidArt);
        step("casino chips", () -> Test386Casino.run(server, level));
    }

    interface Body {
        void run() throws Exception;
    }

    static void step(String name, Body body) {
        try {
            body.run();
        } catch (Throwable t) {
            check("3.86 " + name + " ran without an error", false, t.toString());
            com.rtshop.RtShop.LOGGER.error("[rtshop-selftest] 3.86 {} crashed", name, t);
        }
    }

    static FakePlayer fresh(ServerLevel level, String name) {
        UUID id = UUID.nameUUIDFromBytes(("rtshop:" + name).getBytes(StandardCharsets.UTF_8));
        FakePlayer p = FakePlayerFactory.get(level, new GameProfile(id, name));
        p.getInventory().clearContent();
        QuestManager.reset(p);
        return p;
    }

    static int count(FakePlayer p, java.util.function.Predicate<ItemStack> what) {
        int n = 0;
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
            ItemStack s = p.getInventory().getItem(i);
            if (!s.isEmpty() && what.test(s)) n += s.getCount();
        }
        return n;
    }

    // ------------------------------------------------------------------ M-63: 펫

    private static void pets(ServerLevel level, int gx, int y, int gz) {
        FakePlayer owner = fresh(level, "t386_owner"), other = fresh(level, "t386_other");
        Wolf wolf = EntityType.WOLF.create(level);
        Wolf wild = EntityType.WOLF.create(level);
        Zombie zombie = EntityType.ZOMBIE.create(level);
        if (wolf == null || wild == null || zombie == null) {
            check("3.86 M-63 test animals could be made", false);
            return;
        }
        wolf.setPos(gx + 0.5, y + 1, gz + 0.5);
        wolf.tame(owner);
        check("3.86 M-63 a tamed animal with an owner is a pet; a wild animal and a monster are not",
                PetGuard.pet(wolf) && !PetGuard.pet(wild) && !PetGuard.pet(zombie));
        check("3.86 M-63 someone else can't hit a pet whose owner is away (or not in PvP); the owner may",
                "rtshop.pet.protected".equals(PetGuard.denyReason(other, wolf)) && PetGuard.denyReason(owner, wolf) == null, PetGuard.denyReason(other, wolf));
        // 남의 손에 죽으려 하면: 죽지 않고 빈사 상태
        wolf.setHealth(0.0F);
        LivingDeathEvent death = new LivingDeathEvent(wolf, level.damageSources().playerAttack(other));
        PetGuard.onDeath(death);
        check("3.86 M-63 a pet killed by another player doesn't die: it is downed (1 health, held in place, can't be hit for a while)",
                death.isCanceled() && wolf.getHealth() >= 1.0F && PetGuard.downed(wolf) && wolf.isOrderedToSit()
                        && wolf.hasEffect(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN)
                        && "rtshop.pet.downed_hit".equals(PetGuard.denyReason(other, wolf)),
                death.isCanceled() + " hp " + wolf.getHealth() + " downed " + PetGuard.downed(wolf));
        Wolf mine = EntityType.WOLF.create(level);
        if (mine != null) {
            mine.tame(owner);
            mine.setHealth(0.0F);
            LivingDeathEvent own = new LivingDeathEvent(mine, level.damageSources().playerAttack(owner));
            PetGuard.onDeath(own);
            check("3.86 M-63 the owner's own blow is not stopped (vanilla)", !own.isCanceled());
        }
    }

    // ------------------------------------------------------------------ M-21: 늦게 생긴 보상 (스킬북)

    private static void lateRewards(ServerLevel level) {
        FakePlayer p = fresh(level, "t386_late");
        QuestDef q = QuestDef.parse(JsonParser.parseString("{\"id\":\"t386_late\",\"title\":\"t386\",\"giver\":\"quest_guide\","
                + "\"reward\":{\"items\":[{\"item\":\"minecraft:iron_sword\",\"nbt\":\"{Damage:5}\",\"count\":1,\"late\":true}]}}").getAsJsonObject());
        QuestManager.loaded().quests.put(q.id, q);
        try {
            QuestManager.setCompletedForTest(p, q.id, true);
            int first = QuestManager.grantLateRewards(p);
            int second = QuestManager.grantLateRewards(p);
            ItemStack got = ItemStack.EMPTY;
            for (int i = 0; i < p.getInventory().getContainerSize(); i++) if (p.getInventory().getItem(i).is(Items.IRON_SWORD)) got = p.getInventory().getItem(i);
            check("3.86 M-21 a reward added after someone finished the quest is given once at their next login, with its NBT",
                    first == 1 && second == 0 && got.getDamageValue() == 5, first + " " + second + " dmg " + got.getDamageValue());
            check("3.86 M-21 a reward line keeps its NBT in the quest file and on screen", "minecraft:iron_sword{Damage:5}".equals(q.rewardItems.get(0).spec())
                    && q.toJson().toString().contains("\"late\":true"));
        } finally {
            QuestManager.loaded().quests.remove(q.id);
            QuestManager.reset(p);
        }
        boolean ef = ModList.get().isLoaded("epicfight");
        QuestDef roll = QuestManager.loaded().quests.get("job_swordsman_4"), guard = QuestManager.loaded().quests.get("job_tank_4");
        if (!ef) {
            check("3.86 M-21 without Epic Fight the job quests give no skill book", roll != null && roll.rewardItems.isEmpty() && guard != null && guard.rewardItems.isEmpty());
            return;
        }
        boolean ok = roll != null && guard != null && !roll.rewardItems.isEmpty() && !guard.rewardItems.isEmpty()
                && roll.rewardItems.get(0).nbt.contains("epicfight:roll") && guard.rewardItems.get(0).nbt.contains("epicfight:guard");
        check("3.86 M-21 the swordsman's dodge lesson gives a Roll skill book and the guard lessons a Guard skill book", ok);
        FakePlayer s = fresh(level, "t386_sword");
        try {
            QuestManager.setCompletedForTest(s, "job_swordsman_4", true);
            QuestManager.grantLateRewards(s);
            int books = count(s, st -> st.hasTag() && "epicfight:roll".equals(st.getTag().getString("skill")));
            check("3.86 M-21 someone who finished that quest before gets the Roll skill book once", books == 1 && QuestManager.grantLateRewards(s) == 0, books);
        } finally {
            QuestManager.reset(s);
            s.getInventory().clearContent();
        }
    }

    // ------------------------------------------------------------------ M-31: 레이드 입장 화면의 그림

    private static void raidArt() {
        RaidConfig c = RaidConfig.fresh();
        boolean lord = RaidConfig.ART_LORD.equals(c.artPath());
        c.boss = "cataclysm:the_harbinger";
        boolean altar = RaidConfig.ART_ALTAR.equals(c.artPath());
        c.art = "rtshop:textures/gui/raid_lord.png";
        boolean chosen = RaidConfig.ART_LORD.equals(c.artPath());
        check("3.86 M-31 the raid entry picture is the fire lord only for Ignis, a boss-free altar for any other boss, or what raid.json's art names",
                lord && altar && chosen && RaidConfig.parse(c.toJson()).art.equals(c.art));
    }
}
