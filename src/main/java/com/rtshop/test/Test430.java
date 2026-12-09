package com.rtshop.test;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.rtshop.growth.GrowthData;
import com.rtshop.growth.PromoAbilities;
import com.rtshop.growth.PromoSkills;
import com.rtshop.growth.Promotion;
import com.rtshop.growth.TrialFighter;
import com.rtshop.growth.TrialGuardian;
import com.rtshop.growth.TrialHunter;
import com.rtshop.growth.TrialRoom;
import com.rtshop.growth.TrialSorcerer;
import com.rtshop.growth.TrialWandItem;
import com.rtshop.item.ModItems;
import com.rtshop.job.JobConfig;
import com.rtshop.job.JobData;
import com.rtshop.job.Jobs;
import com.rtshop.quest.QuestData;
import com.rtshop.quest.QuestDef;
import com.rtshop.quest.QuestManager;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.monster.Evoker;
import net.minecraft.world.entity.monster.Skeleton;
import net.minecraft.world.entity.monster.Vex;
import net.minecraft.world.entity.monster.Vindicator;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.DyeableLeatherItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingEntityUseItemEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.living.ShieldBlockEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * 4.3.0 자체 점검 — 다른 네 직업의 전직 (사용자 12-09 낮 답: 시련 L 파이터 「맞으며 몰아치기」 · M 가디언 「밀려나지 않기」 · N 헌터 「드러나는 과녁」 ·
 * O 소서러 「보호막 깨기」, 수치 R · S · T · U 「보통」, 의뢰 V 「이 짜임대로」, 소서러 주문 W 「시련이 주는 주문」 — 넷 모두 「공허의 원형 투기장」).
 */
final class Test430 {
    private Test430() {
    }

    private static final int X = 3700, Y = 250, Z = 3490;
    /** 투기장 반지름 (TrialArena.A — 그 꾸러미 밖에서는 보이지 않아 여기 적음). */
    private static final int A = 12;

    static void run(MinecraftServer server, ServerLevel level, FakePlayer a) {
        SelfTest.section("4.3.0 (12-09: promotions of the other four jobs — Fighter · Guardian · Hunter · Sorcerer trials in the Void Arena, their commissions and abilities)");
        level.getChunkAt(new BlockPos(X, Y, Z));
        Promotion.fakeForTest = true;
        Promotion.trialAnywhereForTest = true;
        TrialRoom.testOverworld = true;
        BlockPos c0 = TrialRoom.center(server, 0);
        for (int dx = -16; dx <= 16; dx += 16) for (int dz = -16; dz <= 16; dz += 16) server.overworld().setChunkForced((c0.getX() + dx) >> 4, (c0.getZ() + dz) >> 4, true);
        try {
            Test389.step("4.3.0 promotion data", Test430::data);
            Test389.step("4.3.0 Fighter trial", () -> fighter(server, level));
            Test389.step("4.3.0 Guardian trial", () -> guardian(server, level));
            Test389.step("4.3.0 Hunter trial", () -> hunter(server, level));
            Test389.step("4.3.0 Sorcerer trial", () -> sorcerer(server, level));
            Test389.step("4.3.0 second trials", () -> second(server, level));
            Test389.step("4.3.0 commissions", () -> commissions(server, level));
            Test389.step("4.3.0 warrior and tank abilities", () -> melee(server, level));
            Test389.step("4.3.0 archer and mage abilities", () -> ranged(server, level));
        } finally {
            TrialRoom.clearForTest(server);
            PromoSkills.partyForTest.clear();
            com.rtshop.party.Party.clearForTest(server);
            Promotion.fakeForTest = false;
            Promotion.trialAnywhereForTest = false;
            TrialRoom.testOverworld = false;
            for (int dx = -16; dx <= 16; dx += 16) for (int dz = -16; dz <= 16; dz += 16) server.overworld().setChunkForced((c0.getX() + dx) >> 4, (c0.getZ() + dz) >> 4, false);
            for (Entity e : level.getEntitiesOfClass(Entity.class, new AABB(X - 12, Y - 6, Z - 12, X + 12, Y + 6, Z + 12), e -> e instanceof Zombie || e instanceof Arrow)) e.discard();
        }
    }

    // ------------------------------------------------------------------ 도움

    private static FakePlayer player(MinecraftServer server, ServerLevel level, String name, String job) {
        FakePlayer p = Test398.fresh(level, name);
        GrowthData.get(server).remove(p.getUUID());
        GrowthData.get(server).setDirty();
        setJob(server, p, job);
        QuestData.Progress pr = QuestManager.progressOf(p);
        pr.flags.removeIf(f -> f.startsWith("promo") || f.startsWith("story_ch"));
        for (String j : Promotion.COMBAT) {
            for (String st : new String[]{"1", "2a", "2b"}) {
                pr.active.remove(Promotion.questId(j, st));
                pr.completed.remove(Promotion.questId(j, st));
            }
        }
        PromoSkills.forget(p.getUUID());
        PromoAbilities.forget(p.getUUID());
        p.getPersistentData().remove("rtshop_trial_stash");
        p.getInventory().clearContent();
        p.setPos(X + 0.5, Y, Z + 0.5);
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD));
        Jobs.applyAttributes(p);
        p.setHealth(p.getMaxHealth());
        TrialRoom.addTestPlayer(p);
        return p;
    }

    private static void setJob(MinecraftServer server, FakePlayer p, String combat) {
        JobData.Entry e = JobData.get(server).of(p.getUUID());
        e.set(JobConfig.COMBAT, combat, 0);
        e.set(JobConfig.LIFE, "", 0);
        JobData.get(server).setDirty();
        Jobs.applyAttributes(p);
    }

    /** 전직한 것으로 (1 · 2a · 2b). */
    private static void promote(FakePlayer p, String job, String stage) {
        QuestManager.setFlag(p, Promotion.flag(job, "1"), true);
        if (!"1".equals(stage)) QuestManager.setFlag(p, Promotion.flag(job, stage), true);
        Jobs.applyAttributes(p);
    }

    /** 그 의뢰를 받을 수 있게 (장 · 앞 전직) 하고 받는다. */
    private static Promotion.Result take(FakePlayer p, String job, String st) {
        QuestManager.setFlag(p, "story_ch2_done", true);
        if (!"1".equals(st)) {
            QuestManager.setFlag(p, "story_ch4_done", true);
            QuestManager.setFlag(p, Promotion.flag(job, "1"), true);
            Jobs.applyAttributes(p);
        }
        return Promotion.take(p, job, st);
    }

    private static String codes = "";

    /** 의뢰를 받고 시련 말고 다른 목표를 채운 뒤, 재료 하나로 시련의 문 — 들어간 시련 (못 들어가면 null). */
    private static TrialRoom.Session enter(FakePlayer p, String job, String st) {
        Promotion.Result took = QuestManager.isActive(p, Promotion.questId(job, st)) ? new Promotion.Result(true, "active") : take(p, job, st);
        QuestDef q = quest(Promotion.questId(job, st));
        int[] pg = QuestManager.progressOf(p, Promotion.questId(job, st));
        if (q != null && pg != null) pg[0] = q.objectives.get(0).count;
        p.getInventory().add(new ItemStack(material("1".equals(st) ? 1 : 2), 1));
        Promotion.Result in = Promotion.trial(p, job);
        codes = took.code() + " / " + in.code();
        return TrialRoom.of(p);
    }

    private static QuestDef quest(String id) {
        return QuestManager.loaded().quests.get(id);
    }

    private static String card(JsonObject v, int i, String field) {
        if (!v.has("cards")) return "-";
        JsonArray cs = v.getAsJsonArray("cards");
        return i < cs.size() ? cs.get(i).getAsJsonObject().get(field).getAsString() : "-";
    }

    private static int count(FakePlayer p, Item item) {
        int n = 0;
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
            ItemStack s = p.getInventory().getItem(i);
            if (s.is(item)) n += s.getCount();
        }
        return n;
    }

    private static boolean trialGear(FakePlayer p) {
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
            ItemStack s = p.getInventory().getItem(i);
            if (s.hasTag() && s.getTag().getBoolean("rtshop_trial_gear")) return true;
        }
        return false;
    }

    private static Item material(int stage) {
        return ForgeRegistries.ITEMS.getValue(new ResourceLocation(Promotion.materials(stage).get(0)));
    }

    /** 이벤트에만 쓰는 몹 (세상에 넣지 않음). */
    private static Zombie mob(ServerLevel level) {
        Zombie z = EntityType.ZOMBIE.create(level);
        z.moveTo(X + 3, Y, Z + 3, 0, 0);
        z.setNoAi(true);
        return z;
    }

    /** 세상에 세운 몹 (둘레 피해를 볼 때 — 높이 300, 떨어지지 않게). */
    private static Zombie placed(ServerLevel level, double x, double z, List<Entity> spawned) {
        Zombie m = EntityType.ZOMBIE.create(level);
        m.moveTo(x, 300, z, 0, 0);
        m.setNoAi(true);
        m.setNoGravity(true);
        m.setSilent(true);
        level.addFreshEntity(m);
        spawned.add(m);
        return m;
    }

    /** 몹이 사람을 때림 (가짜 플레이어는 진짜로 맞지 않아 이벤트로) — 남은 피해. */
    private static float hit(FakePlayer p, LivingEntity mob, float amount) {
        LivingHurtEvent e = new LivingHurtEvent(p, mob.damageSources().mobAttack(mob), amount);
        MinecraftForge.EVENT_BUS.post(e);
        return e.getAmount();
    }

    /** 사람이 몹을 때림 — 남은 피해. */
    private static float strike(FakePlayer p, LivingEntity mob, float amount) {
        LivingHurtEvent e = new LivingHurtEvent(mob, p.damageSources().playerAttack(p), amount);
        MinecraftForge.EVENT_BUS.post(e);
        return e.getAmount();
    }

    /** 시련관이 그 사람에게 피해를 줬다 (맞은 뒤의 이벤트 — 투지가 쌓임). */
    private static void damaged(FakePlayer p, LivingEntity by, float amount) {
        MinecraftForge.EVENT_BUS.post(new LivingDamageEvent(p, by.damageSources().mobAttack(by), amount));
    }

    /** 시련관을 진짜로 친다 (맞은 뒤 무적을 없애고). */
    private static void swing(FakePlayer p, LivingEntity m, float amount) {
        m.invulnerableTime = 0;
        m.hurt(p.damageSources().playerAttack(p), amount);
    }

    private static Arrow arrow(FakePlayer p, boolean crit) {
        Arrow a = new Arrow(p.level(), p);
        a.setCritArrow(crit);
        return a;
    }

    /** 그 화살이 맞았다. */
    private static void shoot(LivingEntity m, Arrow a, FakePlayer p, float amount) {
        m.invulnerableTime = 0;
        m.hurt(m.damageSources().arrow(a, p), amount);
    }

    /** 시련 주문이 맞았다 (피해는 주문이 정함). */
    private static void spell(LivingEntity m, FakePlayer p, TrialWandItem.Spell sp) {
        Arrow a = new Arrow(p.level(), p);
        a.getPersistentData().putString(TrialWandItem.SPELL_TAG, sp.id);
        m.invulnerableTime = 0;
        m.hurt(m.damageSources().arrow(a, p), 1F);
    }

    private static double fromCenter(Entity e, BlockPos c) {
        double dx = e.getX() - (c.getX() + 0.5), dz = e.getZ() - (c.getZ() + 0.5);
        return Math.sqrt(dx * dx + dz * dz);
    }

    /** 둥근 투기장 (4.4.2 부터 직업마다 다른 공간 — TrialArena.Theme): 꽉 찬 바닥 · 북쪽 끝의 문 · 가장자리의 보이지 않는 벽 · 비운 하늘 (마당 안에 가림막 없음),
     *  가디언만 반지름 9 의 빛나는 고리 (금빛 등불). */
    private static boolean arena(Level room, BlockPos c, boolean ring) {
        return room.getBlockState(c).isCollisionShapeFullBlock(room, c) && room.getBlockState(c.offset(0, 1, -A)).is(net.minecraft.tags.BlockTags.DOORS)
                && room.getBlockState(c.offset(13, 1, 0)).is(Blocks.BARRIER) && room.getBlockState(c.offset(10, 5, 6)).isAir()
                && room.getBlockState(c.offset(3, 3, 3)).isAir() && room.getBlockState(c.offset(9, 0, 0)).is(com.rtshop.growth.TrialArena.RING_LAMP) == ring;
    }

    private static void face(FakePlayer p, Entity m) {
        float yaw = (float) (Math.toDegrees(Math.atan2(m.getZ() - p.getZ(), m.getX() - p.getX())) - 90.0);
        p.setYRot(yaw);
        p.setYHeadRot(yaw);
        p.setXRot(0F);
    }

    // ------------------------------------------------------------------ 고른 수치 · 의뢰 파일

    private static void data() {
        String[][] want = {
                {"warrior", "1", "*", "50", "axe,blunt"}, {"warrior", "2a", "*", "50", "low"}, {"warrior", "2b", PromoSkills.MULTI_HIT, "200", ""},
                {"tank", "1", PromoSkills.SHIELD_BLOCK, "100", ""}, {"tank", "2a", PromoSkills.HURT_BLOCK, "100", ""}, {"tank", "2b", PromoSkills.MELEE_BLOCK, "200", ""},
                {"archer", "1", "*", "50", "bow,crossbow"}, {"archer", "2a", "*", "100", "far"}, {"archer", "2b", "*", "300", "bow,crossbow"},
                {"mage", "1", "*", "50", "magic"}, {"mage", "2a", "*", "150", "magic"}, {"mage", "2b", PromoSkills.SPELL_CAST, "400", ""}};
        StringBuilder bad = new StringBuilder();
        for (String[] w : want) {
            String job = w[0], st = w[1];
            QuestDef q = quest(Promotion.questId(job, st));
            int stage = "1".equals(st) ? 1 : 2;
            boolean ok = q != null && q.objectives.size() == 2 && w[2].equals(q.objectives.get(0).target) && q.objectives.get(0).count == Integer.parseInt(w[3])
                    && w[4].equals(q.objectives.get(0).with == null ? "" : q.objectives.get(0).with) && q.objectives.get(1).type == QuestDef.Type.FLAG
                    && q.objectives.get(1).target.equals(Promotion.trialFlag(job, stage)) && q.requiresFlags.contains("job:" + job)
                    && q.requiresFlags.contains(stage == 1 ? "story_ch2_done" : "story_ch4_done") && (stage == 1 || q.requiresFlags.contains(Promotion.flag(job, "1")))
                    && (stage == 1 || q.blockedByFlags.contains("promo_branch:" + job + ":" + ("2a".equals(st) ? "b" : "a")))
                    && (stage == 1 ? "job" : "promo").equals(q.giver);
            if (!ok) bad.append(job).append(' ').append(st).append(q == null ? " missing" : " " + q.objectives.get(0).target + "/" + q.objectives.get(0).count + "/" + q.objectives.get(0).with).append(" · ");
        }
        boolean trials = TrialFighter.HP[0] == 200F && TrialFighter.HP[1] == 400F && TrialFighter.HIT[0] == 3F && TrialFighter.HIT[1] == 4F && TrialFighter.STACKS == 5
                && TrialFighter.STACK_TICKS == 120 && TrialFighter.DAZE == 60 && TrialFighter.HEAL == 6F
                && TrialGuardian.HP[0] == 200F && TrialGuardian.HP[1] == 400F && TrialGuardian.CHARGE[0] == 6F && TrialGuardian.CHARGE[1] == 9F
                && TrialGuardian.WIND[0] == 20 && TrialGuardian.WIND[1] == 16 && TrialGuardian.PUSHES_LOSE == 3 && TrialGuardian.DAZE == 60
                && TrialHunter.HP[0] == 160F && TrialHunter.HP[1] == 320F && TrialHunter.SHOT[0] == 4F && TrialHunter.SHOT[1] == 6F && TrialHunter.WIND[0] == 30
                && TrialHunter.WIND[1] == 20 && TrialHunter.DAZE == 40 && TrialHunter.IDLE_MIN == 100 && TrialHunter.IDLE_MAX == 140
                && TrialSorcerer.HP[0] == 160F && TrialSorcerer.HP[1] == 320F && TrialSorcerer.SHIELD[0] == 40F && TrialSorcerer.SHIELD[1] == 80F
                && TrialSorcerer.ORB[0] == 3F && TrialSorcerer.ORB[1] == 5F && TrialSorcerer.START_MANA == 30F && TrialSorcerer.SPIRIT_MANA == 10F && TrialSorcerer.MANA_MAX == 100F
                && TrialSorcerer.SPIRITS == 4 && TrialWandItem.Spell.ARCANE.mana == 8F && TrialWandItem.Spell.ARCANE.damage == 4F && TrialWandItem.Spell.FIRE.mana == 15F
                && TrialWandItem.Spell.FIRE.damage == 7F && TrialWandItem.Spell.ICE.mana == 20F && TrialWandItem.Spell.ICE.damage == 9F && TrialRoom.NEED_PARRIES == 3;
        boolean skills = PromoSkills.FURY_MAX == 5 && PromoSkills.FURY_TICKS == 120 && PromoSkills.FURY_STEP == 0.04 && PromoSkills.BERSERK_LINE == 0.5
                && PromoSkills.BERSERK_MUL == 1.20 && PromoSkills.BERSERK_LEECH == 0.10 && PromoSkills.SPLASH == 0.40 && PromoSkills.SPLASH_RANGE == 2.0
                && PromoSkills.STOUT_TICKS == 60 && PromoSkills.STOUT_CUT == 0.15 && PromoSkills.PALADIN_HEAL == 1F && PromoSkills.AURA_RANGE == 6.0 && PromoSkills.AURA_CUT == 0.10
                && PromoSkills.FULL_DRAW == 20 && PromoSkills.FOCUS_HOLD == 20 && PromoSkills.FOCUS_MUL == 1.20 && PromoSkills.HEADSHOT == 1.25 && PromoSkills.RANGER_DRAW == 0.15
                && PromoSkills.MANA_BACK == 0.05 && Promotion.RANGER_SAVE == 0.15 && Promotion.SENTINEL_REFLECT == 0.15 && Promotion.ARCHMAGE_POWER == 0.20
                && Promotion.ARCHMAGE_SLOW == 0.10 && Promotion.SAGE_MANA == 0.20 && Promotion.SAGE_FAST == 0.15;
        boolean ready = Promotion.READY.equals(Set.of(Promotion.COMBAT)) && Promotion.NAMES.size() == 15;
        for (String j : Promotion.COMBAT) ready &= ("rtshop.promo." + j + ".1").equals(Promotion.titleKey(j, 1, "")) && ("rtshop.promo." + j + ".2b").equals(Promotion.titleKey(j, 2, "b"));
        SelfTest.check("4.3.0 the chosen numbers are in: twelve commissions (Fighter 50 axe · blunt kills / Berserker 50 kills under half health / Destroyer 200 multi-hits, "
                        + "Guardian 100 shield blocks / Paladin 100 hurt blocks / Sentinel 200 melee blocks, Hunter 50 bow kills / Sniper 100 kills from 20 blocks / Ranger 300 bow kills, "
                        + "Sorcerer 50 spell kills / Archmage 150 / Sage 400 casts — each with its trial), the four trials (giant 200 / 400 · fists 3 / 4 · 5 grit stacks; "
                        + "warden 200 / 400 · charge 6 / 9 · lose at 3 pushes; hunter 160 / 320 · shots 4 / 6 · draw 1.5 / 1 s; sage 160 / 320 · shield 40 / 80 · orbs 3 / 5 · "
                        + "trial mana 30 → 100 · spells 8 / 15 / 20 mana for 4 / 7 / 9), the twelve abilities, and all five jobs ready",
                bad.length() == 0 && trials && skills && ready, "commissions " + (bad.length() == 0 ? "ok" : bad) + " · trials " + trials + " · abilities " + skills + " · ready " + ready);
    }

    // ------------------------------------------------------------------ 파이터: 분노의 거인 (맞으며 몰아치기)

    private static void fighter(MinecraftServer server, ServerLevel level) {
        String job = "warrior";
        FakePlayer p = player(server, level, "t430_fighter", job);
        QuestManager.setFlag(p, "story_ch2_done", true);
        String offer = card(Promotion.view(p, "", false), 0, "state");
        p.getInventory().add(new ItemStack(Items.APPLE, 3));
        TrialRoom.Session s = enter(p, job, "1");
        LivingEntity m = s == null ? null : TrialRoom.masterForTest(server, s);
        BlockPos c = TrialRoom.center(server, s == null ? 0 : s.slot);
        Level room = TrialRoom.levelForTest(server);
        boolean arena = arena(room, c, false);
        boolean entered = s != null && m instanceof IronGolem && m.getMaxHealth() == TrialFighter.HP[0] && m.getTags().contains(TrialRoom.MASTER_TAG)
                && p.getMainHandItem().is(Items.IRON_AXE) && p.getMainHandItem().getEnchantmentLevel(Enchantments.SHARPNESS) == 2
                && p.getItemBySlot(EquipmentSlot.CHEST).is(Items.IRON_CHESTPLATE) && count(p, Items.APPLE) == 0 && Math.abs(p.getZ() - (c.getZ() - 6.5)) < 0.01
                && Math.abs(p.getX() - (c.getX() + 0.5)) < 0.01;
        SelfTest.check("4.3.0 after Chapter 2 a warrior's card offers the Fighter commission; with its goal met and a Chapter 2 boss material, [Trial Gate] opens the round arena "
                        + "(4.4.2: the Giant's Forge — a flat yard with nothing to hide behind, the door at the north end, invisible walls) against the Raging Giant (200 health) in iron trial gear (Sharpness II axe)",
                "offer".equals(offer) && entered && arena, "card " + offer + " · " + codes + " · entered " + entered + " · arena " + arena
                        + (m == null ? "" : " · master " + m.getType().getDescriptionId() + " " + m.getMaxHealth()) + " · hand " + p.getMainHandItem().getItem());
        if (s == null || m == null) return;

        // 투지: 거인에게 맞을 때마다 1겹 (다른 것에게 맞은 것은 아님) — 5겹 전에는 쳐도 갑옷이 깨지지 않음
        float hp0 = m.getHealth();
        swing(p, m, 1F);
        boolean noBreak = s.parries == 0 && m.getHealth() < hp0;
        for (int i = 0; i < 4; i++) damaged(p, m, 2F);
        int four = s.stacks;
        damaged(p, mob(level), 2F);
        int notGiant = s.stacks;
        damaged(p, m, 2F);
        int five = s.stacks;
        p.setHealth(10F);
        swing(p, m, 1F);
        boolean broke = s.parries == 1 && s.phase == TrialRoom.DAZED && s.stacks == 0 && p.getHealth() > 10F + TrialFighter.HEAL / 2;
        float dazed = strike(p, m, 4F);
        s.phase = TrialRoom.IDLE;
        float plain = strike(p, m, 4F);
        double ratio = plain > 0 ? dazed / plain : 0;
        SelfTest.check("4.3.0 Fighter trial: each blow from the giant adds a stack of grit (blows from others do not), striking before five stacks only hurts; "
                        + "striking with five breaks its armour (stacks spent, the giant staggers and takes double damage, the fighter gets 6 health back)",
                noBreak && four == 4 && notGiant == 4 && five == TrialFighter.STACKS && broke && Math.abs(ratio - TrialRoom.STAGGER_MUL) < 0.15,
                "no break " + noBreak + " · stacks " + four + " / " + notGiant + " / " + five + " · broke " + broke + " (health " + p.getHealth() + ") · dazed x" + ratio);

        // 6초 맞지 않으면 투지가 사라짐 · 세 번 깨기 전에는 쓰러지지 않음
        s.stacks = 3;
        s.stackUntil = TrialRoom.nowForTest() - 1;
        TrialRoom.tickForTest(server, 1);
        boolean faded = s.stacks == 0;
        swing(p, m, 1000F);
        boolean held = m.isAlive() && m.getHealth() <= 1.01F && TrialRoom.of(p) != null;
        for (int round = 0; round < 2; round++) {
            s.phase = TrialRoom.IDLE;
            for (int i = 0; i < TrialFighter.STACKS; i++) damaged(p, m, 2F);
            swing(p, m, round == 0 ? 1F : 1000F);   // 셋째 깨기 — 체력 1 에 묶여 있던 거인은 그 도끼에 쓰러진다
        }
        boolean won = !m.isAlive() && TrialRoom.of(p) == null && QuestManager.hasFlag(p, Promotion.trialFlag(job, 1)) && count(p, Items.APPLE) == 3 && !trialGear(p)
                && count(p, material(1)) == 0;
        String ready = card(Promotion.view(p, "", false), 0, "state");
        int points = GrowthData.get(server).of(p.getUUID()).points;
        Promotion.Result fin = Promotion.finish(p, job);
        boolean promoted = fin.ok() && Promotion.stage(p, job) == 1 && GrowthData.get(server).of(p.getUUID()).points == points + 3 && "warrior.1".equals(Promotion.currentKey(p));
        SelfTest.check("4.3.0 grit fades after 6 s without a blow; the giant cannot fall before 3 armour breaks; the third break's blow fells it — the trial is won, "
                        + "the bag comes back, and [Promote] makes a Fighter (+3 points)",
                faded && held && won && "ready".equals(ready) && promoted,
                "faded " + faded + " · held " + held + " · won " + won + " · card " + ready + " · finish " + fin.code() + " · stage " + Promotion.stage(p, job)
                        + " · key " + Promotion.currentKey(p));
    }

    // ------------------------------------------------------------------ 가디언: 철의 파수꾼 (밀려나지 않기)

    private static void guardian(MinecraftServer server, ServerLevel level) {
        String job = "tank";
        FakePlayer p = player(server, level, "t430_guardian", job);
        TrialRoom.Session s = enter(p, job, "1");
        LivingEntity m = s == null ? null : TrialRoom.masterForTest(server, s);
        BlockPos c = TrialRoom.center(server, s == null ? 0 : s.slot);
        Level room = TrialRoom.levelForTest(server);
        boolean arena = arena(room, c, true);
        boolean entered = s != null && m instanceof Vindicator && m.getMaxHealth() == TrialGuardian.HP[0] && m.getMainHandItem().getAttributeModifiers(EquipmentSlot.MAINHAND).isEmpty()
                && p.getMainHandItem().is(Items.IRON_SWORD) && p.getMainHandItem().getEnchantmentLevel(Enchantments.SHARPNESS) == 1 && p.getOffhandItem().is(Items.SHIELD)
                && p.getItemBySlot(EquipmentSlot.CHEST).is(Items.IRON_CHESTPLATE);
        SelfTest.check("4.3.0 Guardian trial: the arena (4.4.2: the Gate Courtyard) gets a glowing ring (radius 9, golden lamps) on the floor; the Iron Warden (200 health, its axe for show) faces a tank in iron trial gear "
                        + "with a shield", entered && arena, codes + " · entered " + entered + " · arena " + arena + (m == null ? "" : " · master " + m.getType().getDescriptionId()));
        if (s == null || m == null) return;

        // 막기: 방패를 들고 그쪽을 보면 「막기」 (비틀거림), 돌아서 있으면 막지 못함
        face(p, m);
        p.startUsingItem(InteractionHand.OFF_HAND);
        boolean raised = TrialGuardian.blockingForTest(p, m.getX(), m.getZ());
        int b0 = TrialGuardian.blocksForTest;
        TrialGuardian.impactForTest(server, s, p);
        boolean blocked = s.parries == 1 && s.phase == TrialRoom.DAZED && TrialGuardian.blocksForTest == b0 + 1;
        p.setYRot(p.getYRot() + 180F);
        p.setYHeadRot(p.getYRot());
        boolean turned = !TrialGuardian.blockingForTest(p, m.getX(), m.getZ());
        p.stopUsingItem();
        boolean lowered = !TrialGuardian.blockingForTest(p, m.getX(), m.getZ());
        SelfTest.check("4.3.0 Guardian trial: a raised shield facing the charge blocks it (the warden staggers); turned away or with the shield lowered it does not block",
                raised && blocked && turned && lowered, "raised " + raised + " · blocked " + blocked + " (" + s.parries + ", phase " + s.phase + ") · turned " + turned + " · lowered " + lowered);

        // 못 막으면 밀려남 — 고리 안에 남으면 괜찮고, 고리 밖이면 하나, 세 번째에 짐 (재료는 잃고 다시 도전)
        s.phase = TrialRoom.IDLE;
        s.phaseEnd = TrialRoom.nowForTest() + 10000;
        int pu0 = TrialGuardian.pushesForTest;
        TrialGuardian.impactForTest(server, s, p);
        TrialRoom.tickForTest(server, TrialGuardian.CHECK_AFTER + 1);
        boolean stayed = s.misses == 0 && TrialGuardian.pushesForTest == pu0 + 1 && !s.pushCheck;
        boolean two = false;
        for (int i = 1; i <= 3 && TrialRoom.of(p) != null; i++) {
            p.setPos(c.getX() + 0.5, c.getY() + 1, c.getZ() - 6.5);
            s.phase = TrialRoom.IDLE;
            s.phaseEnd = TrialRoom.nowForTest() + 10000;
            TrialGuardian.impactForTest(server, s, p);
            p.setPos(c.getX() + 0.5 + 11, c.getY() + 1, c.getZ() + 0.5);   // 고리 (반지름 9) 밖으로 밀려났다
            TrialRoom.tickForTest(server, TrialGuardian.CHECK_AFTER + 1);
            if (i == 2) two = s.misses == 2 && TrialRoom.of(p) == s;
        }
        boolean lost = TrialRoom.of(p) == null && !QuestManager.hasFlag(p, Promotion.trialFlag(job, 1)) && !trialGear(p) && Promotion.trialDue(p, job) == 1
                && count(p, material(1)) == 0 && Math.abs(p.getX() - (X + 0.5)) < 0.01;
        SelfTest.check("4.3.0 Guardian trial: an unblocked charge throws the tank back — staying inside the ring costs nothing, each push out of the ring counts, "
                        + "and the third loses the trial (bag and place back, the material spent, the trial can be tried again)",
                stayed && two && lost, "stayed " + stayed + " · two " + two + " · lost " + lost + " · at " + (int) p.getX() + "," + (int) p.getZ());

        // 이기기: 막기 3번 + 쓰러뜨리기 → 가디언
        p.getInventory().add(new ItemStack(material(1), 1));
        Promotion.Result in = Promotion.trial(p, job);
        s = TrialRoom.of(p);
        m = s == null ? null : TrialRoom.masterForTest(server, s);
        if (s == null || m == null) {
            SelfTest.check("4.3.0 Guardian trial can be tried again", false, in.code());
            return;
        }
        face(p, m);
        p.startUsingItem(InteractionHand.OFF_HAND);
        for (int i = 0; i < 3; i++) TrialGuardian.impactForTest(server, s, p);
        p.stopUsingItem();
        swing(p, m, 10000F);
        boolean won = !m.isAlive() && TrialRoom.of(p) == null && QuestManager.hasFlag(p, Promotion.trialFlag(job, 1));
        Promotion.Result fin = Promotion.finish(p, job);
        SelfTest.check("4.3.0 Guardian trial: three blocks and then bringing the warden down wins; [Promote] makes a Guardian",
                won && fin.ok() && "tank.1".equals(Promotion.currentKey(p)), "won " + won + " · finish " + fin.code() + " · key " + Promotion.currentKey(p));
    }

    // ------------------------------------------------------------------ 헌터: 바람의 사냥꾼 (드러나는 과녁)

    private static void hunter(MinecraftServer server, ServerLevel level) {
        String job = "archer";
        FakePlayer p = player(server, level, "t430_hunter", job);
        TrialRoom.Session s = enter(p, job, "1");
        LivingEntity m = s == null ? null : TrialRoom.masterForTest(server, s);
        BlockPos c = TrialRoom.center(server, s == null ? 0 : s.slot);
        boolean entered = s != null && m instanceof Skeleton && m.getMaxHealth() == TrialHunter.HP[0] && m.getMainHandItem().is(Items.BOW) && m.getOffhandItem().is(Items.SHIELD)
                && p.getMainHandItem().is(Items.BOW) && p.getMainHandItem().getEnchantmentLevel(Enchantments.POWER_ARROWS) == 2 && count(p, Items.ARROW) == 64
                && p.getItemBySlot(EquipmentSlot.CHEST).is(Items.LEATHER_CHESTPLATE) && arena(TrialRoom.levelForTest(server), c, false);
        if (s == null || m == null) {
            SelfTest.check("4.3.0 Hunter trial: the Wind Hunter (160 health, bow and shield) against an archer with a Power II bow and 64 arrows", false, codes);
            return;
        }
        // 달리는 동안: 마당 둘레 (반지름 10) 를 돌며 모든 공격을 방패로 막음
        s.phase = TrialRoom.IDLE;
        s.phaseEnd = TrialRoom.nowForTest() + 10000;
        TrialRoom.tickForTest(server, 10);
        double r = fromCenter(m, c);
        float h0 = m.getHealth();
        swing(p, m, 5F);
        shoot(m, arrow(p, true), p, 5F);
        boolean shielded = m.getHealth() == h0 && s.parries == 0;
        SelfTest.check("4.3.0 Hunter trial: the Wind Hunter (160 health, bow and shield) runs around the yard (radius 10) blocking every blow and arrow with its shield; "
                        + "the archer gets a Power II bow, 64 arrows and leather armour",
                entered && Math.abs(r - TrialHunter.R) < 0.05 && shielded, "entered " + entered + " · circle r " + r + " · shielded " + shielded + " (health " + m.getHealth() + ")");

        // 활을 당기는 틈: 보통 화살은 그냥 맞고, 끝까지 당긴 화살 (치명) 은 「맞히기」 → 비틀거림
        s.phase = TrialRoom.WIND;
        s.phaseEnd = TrialRoom.nowForTest() + TrialHunter.WIND[0];
        shoot(m, arrow(p, false), p, 5F);
        boolean plainHit = m.getHealth() < h0 && s.parries == 0 && s.phase == TrialRoom.WIND;
        shoot(m, arrow(p, true), p, 5F);
        boolean mark = s.parries == 1 && s.phase == TrialRoom.DAZED;
        // 사냥꾼의 화살은 4 (2차 6)
        Arrow shot = new Arrow(m.level(), m);
        shot.getPersistentData().putBoolean(TrialHunter.SHOT_TAG, true);
        LivingHurtEvent he = new LivingHurtEvent(p, m.damageSources().arrow(shot, m), 20F);
        MinecraftForge.EVENT_BUS.post(he);
        SelfTest.check("4.3.0 Hunter trial: while it stops to draw, a plain arrow only hurts it, a fully drawn (critical) arrow hits the target — it staggers; its own arrows deal 4",
                plainHit && mark && Math.abs(he.getAmount() - TrialHunter.SHOT[0]) < 1e-3, "plain " + plainHit + " · mark " + mark + " · its arrow " + he.getAmount());

        for (int i = 0; i < 2; i++) {
            s.phase = TrialRoom.WIND;
            s.phaseEnd = TrialRoom.nowForTest() + TrialHunter.WIND[0];
            shoot(m, arrow(p, true), p, 5F);
        }
        swing(p, m, 10000F);
        boolean won = !m.isAlive() && TrialRoom.of(p) == null && QuestManager.hasFlag(p, Promotion.trialFlag(job, 1)) && count(p, Items.ARROW) == 0;
        Promotion.Result fin = Promotion.finish(p, job);
        SelfTest.check("4.3.0 Hunter trial: three target hits and then bringing it down wins (the trial arrows go with the trial gear); [Promote] makes a Hunter",
                won && fin.ok() && "archer.1".equals(Promotion.currentKey(p)), "won " + won + " · finish " + fin.code() + " · key " + Promotion.currentKey(p));
    }

    // ------------------------------------------------------------------ 소서러: 별의 현자 (보호막 깨기)

    private static void sorcerer(MinecraftServer server, ServerLevel level) {
        String job = "mage";
        FakePlayer p = player(server, level, "t430_sorcerer", job);
        TrialRoom.Session s = enter(p, job, "1");
        LivingEntity m = s == null ? null : TrialRoom.masterForTest(server, s);
        ItemStack chest = p.getItemBySlot(EquipmentSlot.CHEST);
        boolean entered = s != null && m instanceof Evoker && m.getMaxHealth() == TrialSorcerer.HP[0] && s.shield == TrialSorcerer.SHIELD[0] && s.mana == TrialSorcerer.START_MANA
                && count(p, ModItems.TRIAL_WAND_ARCANE.get()) == 1 && count(p, ModItems.TRIAL_WAND_FIRE.get()) == 1 && count(p, ModItems.TRIAL_WAND_ICE.get()) == 1
                && chest.is(Items.LEATHER_CHESTPLATE) && ((DyeableLeatherItem) Items.LEATHER_CHESTPLATE).getColor(chest) == 0x5B3A8C;
        if (s == null || m == null) {
            SelfTest.check("4.3.0 Sorcerer trial: the Star Sage behind a 40-point shield, three trial wands and 30 trial mana", false, codes);
            return;
        }
        // 보호막: 칼은 막히고, 시련 주문만 깎는다 (마법 화살 4 · 불꽃 화살 7 · 얼음 창 9 + 느려짐) — 현자의 체력은 그대로
        float h0 = m.getHealth();
        swing(p, m, 5F);
        boolean turned = m.getHealth() == h0 && s.shield == TrialSorcerer.SHIELD[0];
        spell(m, p, TrialWandItem.Spell.ARCANE);
        float a1 = s.shield;
        spell(m, p, TrialWandItem.Spell.FIRE);
        float a2 = s.shield;
        spell(m, p, TrialWandItem.Spell.ICE);
        float a3 = s.shield;
        boolean worn = Math.abs(a1 - 36F) < 1e-3 && Math.abs(a2 - 29F) < 1e-3 && Math.abs(a3 - 20F) < 1e-3 && m.getHealth() == h0 && m.hasEffect(MobEffects.MOVEMENT_SLOWDOWN);
        SelfTest.check("4.3.0 Sorcerer trial: the Star Sage (160 health) stands behind a 40-point shield that only trial spells wear down (arcane bolt 4, fire bolt 7, ice lance 9 and slows); "
                        + "a sword blow is turned away; the mage gets three trial wands, a purple robe and 30 trial mana",
                entered && turned && worn, "entered " + entered + " · turned " + turned + " · shield 40 → " + a1 + " → " + a2 + " → " + a3 + " · health " + m.getHealth());

        // 주문 쓰기: 시련 마나를 쓰고 (지팡이마다 재사용 시간), 모자라면 쓰지 못함
        int casts = TrialWandItem.castsForTest;
        boolean cast = TrialWandItem.cast(p, TrialWandItem.Spell.ARCANE) && Math.abs(s.mana - (TrialSorcerer.START_MANA - 8F)) < 1e-3
                && TrialWandItem.castsForTest == casts + 1 && p.getCooldowns().isOnCooldown(ModItems.TRIAL_WAND_ARCANE.get());
        s.mana = 5F;
        boolean dry = !TrialWandItem.cast(p, TrialWandItem.Spell.ICE) && s.mana == 5F;
        for (Entity e : p.level().getEntitiesOfClass(Entity.class, p.getBoundingBox().inflate(8), e -> TrialWandItem.spellOf(e) != null)) e.discard();
        // 별빛 정령을 시련 주문으로 잡으면 마나 +10 (칼로 잡으면 없음)
        s.mana = 50F;
        int mana0 = TrialSorcerer.manaForTest;
        Vex spirit = spirit(m, s);
        spell(spirit, p, TrialWandItem.Spell.ARCANE);
        boolean refill = !spirit.isAlive() && Math.abs(s.mana - 60F) < 1e-3 && TrialSorcerer.manaForTest == mana0 + 1 && !s.adds.contains(spirit.getUUID());
        Vex other = spirit(m, s);
        other.invulnerableTime = 0;
        other.hurt(p.damageSources().playerAttack(p), 100F);
        boolean noRefill = !other.isAlive() && Math.abs(s.mana - 60F) < 1e-3;
        float before = s.mana;
        s.phase = TrialRoom.IDLE;
        TrialRoom.tickForTest(server, 40);
        boolean regen = Math.abs(s.mana - (before + 40 * TrialSorcerer.REGEN)) < 0.01;
        SelfTest.check("4.3.0 Sorcerer trial: casting spends trial mana (8 / 15 / 20, each wand its own cooldown) and fails without enough; a star spirit brought down by a trial spell "
                        + "gives 10 mana back (not by the sword); trial mana refills 0.5 a second",
                cast && dry && refill && noRefill && regen, "cast " + cast + " · dry " + dry + " · refill " + refill + " · sword " + noRefill + " · regen " + before + " → " + s.mana);

        // 깨기: 보호막이 다하면 비틀거리며 두 배로 맞고, 비틀거림이 끝나면 보호막이 다시
        s.shield = 3F;
        spell(m, p, TrialWandItem.Spell.ARCANE);
        boolean broke = s.parries == 1 && s.phase == TrialRoom.DAZED && s.shield == 0F;
        float h1 = m.getHealth();
        spell(m, p, TrialWandItem.Spell.ARCANE);
        float dmg = h1 - m.getHealth();
        s.phaseEnd = TrialRoom.nowForTest();
        TrialRoom.tickForTest(server, 1);
        boolean back = s.phase == TrialRoom.IDLE && s.shield == s.shieldMax && s.shieldMax == TrialSorcerer.SHIELD[0];
        SelfTest.check("4.3.0 Sorcerer trial: when the shield runs out the sage staggers and takes double damage (an arcane bolt deals 8), then puts the shield back up",
                broke && Math.abs(dmg - 8F) < 0.01 && back, "broke " + broke + " · dazed damage " + dmg + " · back " + back + " (" + s.shield + " / " + s.shieldMax + ")");

        // 이기기: 보호막 깨기 3번 + 쓰러뜨리기 → 소서러 (지팡이는 사라지고, 시련 밖에서는 쓰지 못함)
        s.parries = 2;
        s.shield = 3F;
        spell(m, p, TrialWandItem.Spell.ARCANE);
        swing(p, m, 10000F);
        boolean won = !m.isAlive() && TrialRoom.of(p) == null && QuestManager.hasFlag(p, Promotion.trialFlag(job, 1)) && count(p, ModItems.TRIAL_WAND_ARCANE.get()) == 0;
        boolean outside = !TrialWandItem.cast(p, TrialWandItem.Spell.ARCANE);
        Promotion.Result fin = Promotion.finish(p, job);
        SelfTest.check("4.3.0 Sorcerer trial: the third shield break and bringing the sage down wins; the trial wands vanish and do nothing outside the trial; [Promote] makes a Sorcerer",
                won && outside && fin.ok() && "mage.1".equals(Promotion.currentKey(p)), "won " + won + " · outside " + outside + " · finish " + fin.code() + " · key " + Promotion.currentKey(p));
    }

    /** 현자가 부른 별빛 정령 (세상에 넣지 않고 그 시련의 것으로만 적음 — 같은 틱의 청크라 보이지 않을 수 있어). */
    private static Vex spirit(LivingEntity m, TrialRoom.Session s) {
        Vex v = EntityType.VEX.create(m.level());
        v.moveTo(m.getX() + 2, m.getY() + 1.5, m.getZ(), 0, 0);
        v.getAttribute(Attributes.MAX_HEALTH).setBaseValue(4.0);
        v.setHealth(4F);
        v.addTag(TrialRoom.ADD_TAG);
        s.adds.add(v.getUUID());
        return v;
    }

    // ------------------------------------------------------------------ 2차 시련 (더 어렵게)

    private static void second(MinecraftServer server, ServerLevel level) {
        StringBuilder out = new StringBuilder();
        boolean all = true;
        for (String job : new String[]{"warrior", "tank", "archer", "mage"}) {
            FakePlayer p = player(server, level, "t430_two_" + job, job);
            TrialRoom.Session s = enter(p, job, "2a");
            LivingEntity m = s == null ? null : TrialRoom.masterForTest(server, s);
            boolean ok = s != null && s.stage == 2 && m != null;
            if (ok) {
                switch (job) {
                    case "warrior" -> ok = m.getMaxHealth() == TrialFighter.HP[1] && p.getMainHandItem().is(Items.DIAMOND_AXE)
                            && p.getMainHandItem().getEnchantmentLevel(Enchantments.SHARPNESS) == 3 && p.getItemBySlot(EquipmentSlot.CHEST).is(Items.DIAMOND_CHESTPLATE);
                    case "tank" -> ok = m.getMaxHealth() == TrialGuardian.HP[1] && p.getMainHandItem().is(Items.DIAMOND_SWORD)
                            && p.getMainHandItem().getEnchantmentLevel(Enchantments.SHARPNESS) == 2 && p.getOffhandItem().is(Items.SHIELD);
                    case "archer" -> ok = m.getMaxHealth() == TrialHunter.HP[1] && p.getMainHandItem().getEnchantmentLevel(Enchantments.POWER_ARROWS) == 4
                            && p.getItemBySlot(EquipmentSlot.CHEST).is(Items.CHAINMAIL_CHESTPLATE);
                    default -> ok = m.getMaxHealth() == TrialSorcerer.HP[1] && s.shield == TrialSorcerer.SHIELD[1] && p.getItemBySlot(EquipmentSlot.CHEST).is(Items.CHAINMAIL_CHESTPLATE);
                }
            }
            boolean left = TrialRoom.leave(p) && TrialRoom.of(p) == null && !trialGear(p);
            all &= ok && left;
            out.append(job).append(' ').append(ok).append('/').append(left).append(m == null ? " (" + codes + ")" : " " + m.getMaxHealth()).append(" · ");
        }
        SelfTest.check("4.3.0 the second trials (after Chapter 4, for the chosen path) are harder: 400 / 400 / 320 / 320 health, diamond (fighter · guardian) or chainmail "
                        + "(hunter · sorcerer) trial gear, Sharpness III axe · Sharpness II sword · Power IV bow, an 80-point shield; the door (leave) gives the bag back",
                all, out.toString());
    }

    // ------------------------------------------------------------------ 의뢰의 셈

    private static void commissions(MinecraftServer server, ServerLevel level) {
        Zombie z = mob(level);
        // 파이터: 도끼 · 둔기로 잡은 몹 / 버서커: 체력이 반 아래일 때 / 디스트로이어: 한 번에 둘 이상
        FakePlayer w1 = player(server, level, "t430_c_w1", "warrior");
        take(w1, "warrior", "1");
        int[] g1 = QuestManager.progressOf(w1, Promotion.questId("warrior", "1"));
        QuestManager.onKill(w1, z, w1.damageSources().playerAttack(w1));
        int bySword = g1 == null ? -1 : g1[0];
        w1.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_AXE));
        QuestManager.onKill(w1, z, w1.damageSources().playerAttack(w1));
        int byAxe = g1 == null ? -1 : g1[0];
        FakePlayer w2 = player(server, level, "t430_c_w2a", "warrior");
        take(w2, "warrior", "2a");
        int[] g2 = QuestManager.progressOf(w2, Promotion.questId("warrior", "2a"));
        QuestManager.onKill(w2, z, w2.damageSources().playerAttack(w2));
        int healthy = g2 == null ? -1 : g2[0];
        w2.setHealth(w2.getMaxHealth() * 0.4F);
        QuestManager.onKill(w2, z, w2.damageSources().playerAttack(w2));
        int low = g2 == null ? -1 : g2[0];
        FakePlayer w3 = player(server, level, "t430_c_w2b", "warrior");
        take(w3, "warrior", "2b");
        int[] g3 = QuestManager.progressOf(w3, Promotion.questId("warrior", "2b"));
        strike(w3, mob(level), 4F);
        int one = g3 == null ? -1 : g3[0];
        strike(w3, mob(level), 4F);
        int twoMobs = g3 == null ? -1 : g3[0];
        strike(w3, mob(level), 4F);
        int sameBlow = g3 == null ? -1 : g3[0];
        SelfTest.check("4.3.0 warrior commissions count: Fighter = kills with an axe or blunt weapon (not a sword), Berserker = kills under half health, "
                        + "Destroyer = blows that hit two or more mobs at once (one per blow)",
                bySword == 0 && byAxe == 1 && healthy == 0 && low == 1 && one == 0 && twoMobs == 1 && sameBlow == 1,
                "sword " + bySword + " axe " + byAxe + " · healthy " + healthy + " low " + low + " · one " + one + " two " + twoMobs + " three " + sameBlow);

        // 가디언: 방패로 막기 / 팔라딘: 다친 채로 / 센티넬: 몹의 근접 공격
        Arrow from = new Arrow(level, z);
        FakePlayer t1 = player(server, level, "t430_c_t1", "tank");
        take(t1, "tank", "1");
        int[] h1 = QuestManager.progressOf(t1, Promotion.questId("tank", "1"));
        PromoSkills.onShieldBlock(new ShieldBlockEvent(t1, z.damageSources().arrow(from, z), 4F));
        int blocks = h1 == null ? -1 : h1[0];
        FakePlayer t2 = player(server, level, "t430_c_t2a", "tank");
        take(t2, "tank", "2a");
        t2.setHealth(t2.getMaxHealth());   // 가디언의 최대 체력 +2 가 든 뒤에 가득 (첫 판은 체력이 그대로라 「다친 채」로 셈)
        int[] h2 = QuestManager.progressOf(t2, Promotion.questId("tank", "2a"));
        PromoSkills.onShieldBlock(new ShieldBlockEvent(t2, z.damageSources().mobAttack(z), 4F));
        int whole = h2 == null ? -1 : h2[0];
        t2.setHealth(t2.getMaxHealth() - 3F);
        PromoSkills.onShieldBlock(new ShieldBlockEvent(t2, z.damageSources().mobAttack(z), 4F));
        int hurt = h2 == null ? -1 : h2[0];
        FakePlayer t3 = player(server, level, "t430_c_t2b", "tank");
        take(t3, "tank", "2b");
        int[] h3 = QuestManager.progressOf(t3, Promotion.questId("tank", "2b"));
        PromoSkills.onShieldBlock(new ShieldBlockEvent(t3, z.damageSources().arrow(from, z), 4F));
        int arrowBlock = h3 == null ? -1 : h3[0];
        PromoSkills.onShieldBlock(new ShieldBlockEvent(t3, z.damageSources().mobAttack(z), 4F));
        int melee = h3 == null ? -1 : h3[0];
        SelfTest.check("4.3.0 tank commissions count: Guardian = any shield block, Paladin = blocks while wounded (not at full health), Sentinel = blocked melee attacks (not arrows)",
                blocks == 1 && whole == 0 && hurt == 1 && arrowBlock == 0 && melee == 1,
                "blocks " + blocks + " · whole " + whole + " hurt " + hurt + " · arrow " + arrowBlock + " melee " + melee);

        // 헌터 · 레인저: 활 · 석궁으로 / 스나이퍼: 20칸 밖에서 쏴서
        FakePlayer a1 = player(server, level, "t430_c_a1", "archer");
        take(a1, "archer", "1");
        int[] k1 = QuestManager.progressOf(a1, Promotion.questId("archer", "1"));
        QuestManager.onKill(a1, z, a1.damageSources().playerAttack(a1));
        int meleeKill = k1 == null ? -1 : k1[0];
        QuestManager.onKill(a1, z, z.damageSources().arrow(new Arrow(level, a1), a1));
        int bowKill = k1 == null ? -1 : k1[0];
        FakePlayer a2 = player(server, level, "t430_c_a2a", "archer");
        take(a2, "archer", "2a");
        int[] k2 = QuestManager.progressOf(a2, Promotion.questId("archer", "2a"));
        Zombie near = mob(level), far = mob(level);
        near.moveTo(X + 10.5, Y, Z + 0.5, 0, 0);
        far.moveTo(X + 25.5, Y, Z + 0.5, 0, 0);
        QuestManager.onKill(a2, near, near.damageSources().arrow(new Arrow(level, a2), a2));
        int at10 = k2 == null ? -1 : k2[0];
        QuestManager.onKill(a2, far, far.damageSources().arrow(new Arrow(level, a2), a2));
        int at25 = k2 == null ? -1 : k2[0];
        FakePlayer a3 = player(server, level, "t430_c_a2b", "archer");
        take(a3, "archer", "2b");
        int[] k3 = QuestManager.progressOf(a3, Promotion.questId("archer", "2b"));
        QuestManager.onKill(a3, z, z.damageSources().arrow(new Arrow(level, a3), a3));
        int ranger = k3 == null ? -1 : k3[0];
        SelfTest.check("4.3.0 archer commissions count: Hunter and Ranger = kills with a bow or crossbow (not melee), Sniper = kills shot from 20 blocks or more (not 10)",
                meleeKill == 0 && bowKill == 1 && at10 == 0 && at25 == 1 && ranger == 1,
                "melee " + meleeKill + " bow " + bowKill + " · at 10 " + at10 + " at 25 " + at25 + " · ranger " + ranger);

        // 소서러 · 아크메이지: 주문으로 / 세이지: 주문 쓰기 (Iron's Spells 의 시전 이벤트)
        FakePlayer m1 = player(server, level, "t430_c_m1", "mage");
        take(m1, "mage", "1");
        int[] s1 = QuestManager.progressOf(m1, Promotion.questId("mage", "1"));
        QuestManager.onKill(m1, z, m1.damageSources().playerAttack(m1));
        int swordKill = s1 == null ? -1 : s1[0];
        QuestManager.onKill(m1, z, m1.damageSources().indirectMagic(m1, m1));
        int spellKill = s1 == null ? -1 : s1[0];
        FakePlayer m2 = player(server, level, "t430_c_m2a", "mage");
        take(m2, "mage", "2a");
        int[] s2 = QuestManager.progressOf(m2, Promotion.questId("mage", "2a"));
        QuestManager.onKill(m2, z, m2.damageSources().indirectMagic(m2, m2));
        int arch = s2 == null ? -1 : s2[0];
        FakePlayer m3 = player(server, level, "t430_c_m2b", "mage");
        take(m3, "mage", "2b");
        int[] s3 = QuestManager.progressOf(m3, Promotion.questId("mage", "2b"));
        boolean bumped = PromoSkills.bump(m3, Promotion.questId("mage", "2b"), PromoSkills.SPELL_CAST);
        int sage = s3 == null ? -1 : s3[0];
        boolean irons = ModList.get().isLoaded("irons_spellbooks");
        SelfTest.check("4.3.0 mage commissions count: Sorcerer and Archmage = kills by spells (not the sword), Sage = spells cast (Iron's Spells cast event hooked "
                        + "when that mod is here)",
                swordKill == 0 && spellKill == 1 && arch == 1 && bumped && sage == 1 && PromoSkills.hookedForTest() == irons,
                "sword " + swordKill + " spell " + spellKill + " · archmage " + arch + " · sage " + sage + " · hooked " + PromoSkills.hookedForTest() + " (Iron's " + irons + ")");

        // 받는 순서: 의뢰마다 그 직업 · 그 장 · 앞 전직 (다른 직업의 의뢰는 받지 못함)
        FakePlayer x = player(server, level, "t430_c_x", "tank");
        QuestManager.setFlag(x, "story_ch2_done", true);
        Promotion.Result notMine = Promotion.take(x, "archer", "1");
        boolean tooEarly = !QuestManager.isAvailable(x, quest(Promotion.questId("tank", "2a")));
        Promotion.Result mine = Promotion.take(x, "tank", "1");
        SelfTest.check("4.3.0 a commission is only for its own job (a tank cannot take the Hunter's) and the second ones wait for Chapter 4 and the first promotion",
                !notMine.ok() && tooEarly && mine.ok(), "other job " + notMine.code() + " · 2a early " + tooEarly + " · own " + mine.code());
    }

    // ------------------------------------------------------------------ 전사 · 탱커의 능력

    private static void melee(MinecraftServer server, ServerLevel level) {
        // 파이터 「투지」: 맞을 때마다 1겹 (최대 5) · 겹마다 공격력 +4% — 파이터가 아니게 되면 사라짐
        FakePlayer f = player(server, level, "t430_fury", "warrior");
        promote(f, "warrior", "1");
        Zombie z = mob(level);
        double base = f.getAttributeValue(Attributes.ATTACK_DAMAGE);
        for (int i = 0; i < 3; i++) hit(f, z, 2F);
        int three = PromoSkills.furyForTest(f);
        double at3 = f.getAttributeValue(Attributes.ATTACK_DAMAGE) / base;
        for (int i = 0; i < 4; i++) hit(f, z, 2F);
        int capped = PromoSkills.furyForTest(f);
        double at5 = f.getAttributeValue(Attributes.ATTACK_DAMAGE) / base;
        QuestManager.setFlag(f, Promotion.flag("warrior", "1"), false);
        PromoSkills.onPlayerTick(new TickEvent.PlayerTickEvent(TickEvent.Phase.END, f));
        int gone = PromoSkills.furyForTest(f);
        double after = f.getAttributeValue(Attributes.ATTACK_DAMAGE) / base;
        SelfTest.check("4.3.0 Fighter 'Grit': each hit taken adds a stack (+4% attack damage each, up to 5 = +20%); the stacks go when no longer a Fighter",
                three == 3 && Math.abs(at3 - 1.12) < 1e-6 && capped == PromoSkills.FURY_MAX && Math.abs(at5 - 1.20) < 1e-6 && gone == 0 && Math.abs(after - 1.0) < 1e-6,
                "stacks " + three + " → " + capped + " → " + gone + " · damage x" + at3 + " · x" + at5 + " · x" + after);

        // 버서커 「피의 광기」: 체력이 반 아래면 피해 +20% · 준 피해의 10% 흡혈
        FakePlayer b = player(server, level, "t430_berserk", "warrior");
        promote(b, "warrior", "2a");
        b.setHealth(b.getMaxHealth() * 0.6F);
        float hpHigh = b.getHealth();
        float high = strike(b, z, 10F);
        float healedHigh = b.getHealth() - hpHigh;
        b.setHealth(b.getMaxHealth() * 0.4F);
        float hpLow = b.getHealth();
        float lowDmg = strike(b, z, 10F);
        float healed = b.getHealth() - hpLow;
        SelfTest.check("4.3.0 Berserker 'Blood Frenzy': below half health blows deal +20% and heal 10% of that damage (1.2 for a 10 blow; nothing above half)",
                high > 0 && Math.abs(lowDmg / high - 1.2) < 0.01 && Math.abs(healed - 1.2F) < 0.25F && Math.abs(healedHigh) < 1e-4,
                "above half " + high + " (healed " + healedHigh + ") · below " + lowDmg + " · healed " + healed);

        // 디스트로이어 「대지 가르기」: 도끼 · 둔기로 치면 둘레 2칸의 다른 몹에게 그 피해의 40% (검은 아님)
        FakePlayer d = player(server, level, "t430_destroy", "warrior");
        promote(d, "warrior", "2b");
        List<Entity> spawned = new ArrayList<>();
        // 늘 실려 있는 처음 자리의 청크에 세운다 (이 틱에 막 실은 청크의 몹은 아직 둘레 찾기에 「보이지」 않음 — 첫 판)
        BlockPos sp = level.getSharedSpawnPos();
        double bx = sp.getX() - 19.5, bz = sp.getZ() - 19.5;
        Zombie victim = placed(level, bx, bz, spawned), side = placed(level, bx + 1.2, bz, spawned), away = placed(level, bx + 6, bz, spawned);
        int sp0 = PromoSkills.splashesForTest;
        float sideHp = side.getHealth(), awayHp = away.getHealth();
        strike(d, victim, 10F);
        boolean withSword = PromoSkills.splashesForTest == sp0;
        d.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_AXE));
        strike(d, victim, 10F);
        boolean splash = PromoSkills.splashesForTest == sp0 + 1 && side.getHealth() < sideHp && away.getHealth() == awayHp && victim.getHealth() == victim.getMaxHealth();
        for (Entity e : spawned) e.discard();
        SelfTest.check("4.3.0 Destroyer 'Earthsplitter': an axe blow also deals 40% to other mobs within 2 blocks (not farther, not with a sword)",
                withSword && splash, "sword " + withSword + " · side " + sideHp + " → " + side.getHealth() + " · away " + away.getHealth() + " · splashes " + (PromoSkills.splashesForTest - sp0));

        // 가디언 「굳건한 방패」: 막으면 3초 동안 받는 피해 −15% · 밀려나지 않음
        FakePlayer g = player(server, level, "t430_stout", "tank");
        promote(g, "tank", "1");
        float before = hit(g, z, 10F);
        double kb0 = g.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE);
        PromoSkills.onShieldBlock(new ShieldBlockEvent(g, z.damageSources().mobAttack(z), 4F));
        float stout = hit(g, z, 10F);
        double kb1 = g.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE);
        SelfTest.check("4.3.0 Guardian 'Steadfast Shield': after a shield block the tank takes 15% less damage and cannot be knocked back (3 s)",
                PromoSkills.stoutForTest(g) && before > 0 && Math.abs(stout / before - 0.85) < 0.01 && kb1 >= 1.0 && kb1 > kb0,
                "on " + PromoSkills.stoutForTest(g) + " · damage " + before + " → " + stout + " · knockback resistance " + kb0 + " → " + kb1);

        // 팔라딘 「수호의 빛」: 막을 때 체력 1 (초당 한 번) · 둘레 6칸의 파티원이 받는 피해 −10%
        FakePlayer pal = player(server, level, "t430_paladin", "tank");
        promote(pal, "tank", "2a");
        pal.setHealth(10F);
        PromoSkills.onShieldBlock(new ShieldBlockEvent(pal, z.damageSources().mobAttack(z), 4F));
        float once = pal.getHealth();
        PromoSkills.onShieldBlock(new ShieldBlockEvent(pal, z.damageSources().mobAttack(z), 4F));
        float twice = pal.getHealth();
        FakePlayer mate = player(server, level, "t430_mate", "archer");
        float alone = hit(mate, z, 10F);
        com.rtshop.party.Party.createForTest(pal, mate);
        PromoSkills.partyForTest.add(pal);
        PromoSkills.partyForTest.add(mate);
        pal.setPos(X + 3.5, Y, Z + 0.5);
        float guarded = hit(mate, z, 10F);
        pal.setPos(X + 12.5, Y, Z + 0.5);
        float tooFar = hit(mate, z, 10F);
        PromoSkills.partyForTest.clear();
        SelfTest.check("4.3.0 Paladin 'Guardian Light': a shield block heals 1 (once a second); party members within 6 blocks of the paladin take 10% less damage (not farther away)",
                Math.abs(once - 11F) < 1e-3 && Math.abs(twice - 11F) < 1e-3 && alone > 0 && Math.abs(guarded / alone - 0.9) < 0.01 && Math.abs(tooFar - alone) < 1e-3,
                "heal " + once + " / " + twice + " · mate " + alone + " → " + guarded + " (far " + tooFar + ")");

        // 센티넬 「강철 성벽」: 방패 반사 5% → 20% · 막는 동안 느려지지 않음 (클라이언트가 아는 전직 열쇠)
        FakePlayer sen = player(server, level, "t430_sentinel", "tank");
        double reflect0 = Jobs.stat(sen, "shieldReflect");
        promote(sen, "tank", "2b");
        double reflect = Jobs.stat(sen, "shieldReflect");
        SelfTest.check("4.3.0 Sentinel 'Iron Bulwark': shield reflection rises by 15 points (5% → 20%), and the client learns the 'tank.2b' key that keeps a blocking Sentinel at full speed",
                Math.abs(reflect - reflect0 - Promotion.SENTINEL_REFLECT) < 1e-9 && "tank.2b".equals(Promotion.currentKey(sen)),
                "reflect " + reflect0 + " → " + reflect + " · key " + Promotion.currentKey(sen));
    }

    // ------------------------------------------------------------------ 궁수 · 마법사의 능력

    private static void ranged(MinecraftServer server, ServerLevel level) {
        // 헌터 「집중」: 끝까지 당긴 채 1초 더 → 그 화살은 반드시 치명 + 피해 +20% (덜 머물면 보통 화살)
        FakePlayer h = player(server, level, "t430_focus", "archer");
        promote(h, "archer", "1");
        ItemStack bow = new ItemStack(Items.BOW);
        h.setItemInHand(InteractionHand.MAIN_HAND, bow);
        int use = bow.getUseDuration();
        int f0 = PromoSkills.focusedForTest;
        int extraHunter = 0;
        for (int i = 1; i <= PromoSkills.FULL_DRAW + PromoSkills.FOCUS_HOLD; i++) {
            LivingEntityUseItemEvent.Tick e = new LivingEntityUseItemEvent.Tick(h, bow, use - i);
            PromoSkills.onUseTick(e);
            extraHunter += (use - i) - e.getDuration();
        }
        PromoSkills.onUseStop(new LivingEntityUseItemEvent.Stop(h, bow, use - PromoSkills.FULL_DRAW - PromoSkills.FOCUS_HOLD));
        Arrow fa = new Arrow(level, h);
        double base = fa.getBaseDamage();
        PromoSkills.onArrow(new EntityJoinLevelEvent(fa, level));
        boolean focused = fa.isCritArrow() && Math.abs(fa.getBaseDamage() - base * PromoSkills.FOCUS_MUL) < 1e-9 && PromoSkills.focusedForTest == f0 + 1;
        for (int i = 1; i <= PromoSkills.FULL_DRAW + 5; i++) PromoSkills.onUseTick(new LivingEntityUseItemEvent.Tick(h, bow, use - i));
        PromoSkills.onUseStop(new LivingEntityUseItemEvent.Stop(h, bow, use - PromoSkills.FULL_DRAW - 5));
        Arrow quick = new Arrow(level, h);
        PromoSkills.onArrow(new EntityJoinLevelEvent(quick, level));
        boolean plain = !quick.isCritArrow() && Math.abs(quick.getBaseDamage() - base) < 1e-9;
        SelfTest.check("4.3.0 Hunter 'Focus': an arrow released after holding a full draw one more second is always critical and deals +20%; a shorter hold gives a plain arrow",
                focused && plain && extraHunter == 0, "focused " + focused + " (" + fa.getBaseDamage() + ") · plain " + plain + " · hunter draw changed " + extraHunter);

        // 스나이퍼 「한 발」: 거리 보너스 2배 · 머리에 맞히면 +25%
        FakePlayer sn = player(server, level, "t430_sniper", "archer");
        double dist0 = Jobs.stat(sn, "distanceBonus");
        promote(sn, "archer", "2a");
        Zombie z = mob(level);
        Arrow head = new Arrow(level, sn);
        head.setPos(z.getX(), z.getEyeY(), z.getZ());
        Arrow body = new Arrow(level, sn);
        body.setPos(z.getX(), z.getY() + 0.5, z.getZ());
        LivingHurtEvent hh = new LivingHurtEvent(z, z.damageSources().arrow(head, sn), 10F);
        MinecraftForge.EVENT_BUS.post(hh);
        LivingHurtEvent bb = new LivingHurtEvent(z, z.damageSources().arrow(body, sn), 10F);
        MinecraftForge.EVENT_BUS.post(bb);
        SelfTest.check("4.3.0 Sniper 'One Shot': the long-range bonus doubles (15% → 30% at full range) and an arrow to the head deals +25% more than one to the body",
                dist0 > 0 && Math.abs(Jobs.stat(sn, "distanceBonus") - dist0 * 2) < 1e-9 && bb.getAmount() > 0 && Math.abs(hh.getAmount() / bb.getAmount() - PromoSkills.HEADSHOT) < 0.01,
                "distance " + dist0 + " → " + Jobs.stat(sn, "distanceBonus") + " · head " + hh.getAmount() + " body " + bb.getAmount());

        // 레인저 「연사」: 당기는 시간 −15% · 화살 아끼기 +15%
        FakePlayer rg = player(server, level, "t430_ranger", "archer");
        double save0 = Jobs.stat(rg, "arrowSave");
        promote(rg, "archer", "2b");
        ItemStack bow2 = new ItemStack(Items.BOW);
        rg.setItemInHand(InteractionHand.MAIN_HAND, bow2);
        int extra = 0;
        for (int i = 0; i < 100; i++) {
            LivingEntityUseItemEvent.Tick e = new LivingEntityUseItemEvent.Tick(rg, bow2, use - i);
            PromoSkills.onUseTick(e);
            extra += (use - i) - e.getDuration();
        }
        SelfTest.check("4.3.0 Ranger 'Rapid Fire': drawing goes about 15% quicker (17 or so extra draw ticks in 100) and arrow saving rises by 15 points",
                extra >= 16 && extra <= 18 && Math.abs(Jobs.stat(rg, "arrowSave") - save0 - Promotion.RANGER_SAVE) < 1e-9,
                "extra draw " + extra + " / 100 · saving " + save0 + " → " + Jobs.stat(rg, "arrowSave"));

        // 소서러 「마나 순환」: 주문으로 잡으면 최대 마나의 5% (초당 한 번) · 칼로 잡으면 없음
        FakePlayer mg = player(server, level, "t430_mana", "mage");
        promote(mg, "mage", "1");
        int m0 = PromoSkills.manaBacksForTest;
        PromoSkills.onDeath(new LivingDeathEvent(mob(level), mg.damageSources().playerAttack(mg)));
        int bySword = PromoSkills.manaBacksForTest - m0;
        PromoSkills.onDeath(new LivingDeathEvent(mob(level), mg.damageSources().indirectMagic(mg, mg)));
        int bySpell = PromoSkills.manaBacksForTest - m0;
        PromoSkills.onDeath(new LivingDeathEvent(mob(level), mg.damageSources().indirectMagic(mg, mg)));
        int sameSecond = PromoSkills.manaBacksForTest - m0;
        boolean irons = ModList.get().isLoaded("irons_spellbooks");
        SelfTest.check("4.3.0 Sorcerer 'Mana Cycle': a mob brought down by a spell gives mana back (once a second; not for a sword kill) — Iron's Spells mana when that mod is here",
                bySword == 0 && bySpell == 1 && sameSecond == 1 && PromoSkills.addMana(mg, PromoSkills.MANA_BACK) == irons,
                "sword " + bySword + " · spell " + bySpell + " · same second " + sameSecond + " · Iron's " + irons);

        // 아크메이지 「대주문」 · 세이지 「흐름」: 주문 위력 · 최대 마나 · 재사용 시간
        FakePlayer am = player(server, level, "t430_archmage", "mage");
        double power0 = Jobs.stat(am, "spellPower"), mana0 = Jobs.stat(am, "maxMana"), cd0 = Jobs.stat(am, "spellCooldown");
        promote(am, "mage", "2a");
        boolean arch = Math.abs(Jobs.stat(am, "spellPower") - power0 - Promotion.ARCHMAGE_POWER) < 1e-9 && Math.abs(Jobs.stat(am, "spellCooldown") - cd0 + Promotion.ARCHMAGE_SLOW) < 1e-9
                && Math.abs(Jobs.stat(am, "maxMana") - mana0) < 1e-9;
        FakePlayer sg = player(server, level, "t430_sage", "mage");
        promote(sg, "mage", "2b");
        boolean sage = Math.abs(Jobs.stat(sg, "maxMana") - mana0 - Promotion.SAGE_MANA) < 1e-9 && Math.abs(Jobs.stat(sg, "spellCooldown") - cd0 - Promotion.SAGE_FAST) < 1e-9
                && Math.abs(Jobs.stat(sg, "spellPower") - power0) < 1e-9;
        setJob(server, sg, "archer");
        boolean onlyMage = Math.abs(Jobs.stat(sg, "maxMana")) < 1e-9 && Math.abs(Jobs.stat(sg, "spellCooldown")) < 1e-9;
        SelfTest.check("4.3.0 Archmage 'Grand Spell' = +20% spell power and 10% longer cooldowns; Sage 'Flow' = +20% max mana and 15% shorter cooldowns (only while a mage)",
                arch && sage && onlyMage, "archmage " + arch + " (" + Jobs.stat(am, "spellPower") + ", cd " + Jobs.stat(am, "spellCooldown") + ") · sage " + sage
                        + " · as an archer " + Jobs.stat(sg, "maxMana") + " / " + Jobs.stat(sg, "spellCooldown"));
    }
}
