package com.rtshop.test;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.rtshop.growth.GrowthData;
import com.rtshop.growth.PromoAbilities;
import com.rtshop.growth.Promotion;
import com.rtshop.growth.TrialRoom;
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
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.common.ForgeHooks;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.CriticalHitEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.Arrays;
import java.util.Set;

/**
 * 4.2.0 자체 점검 — 전직 (사용자 12-09 답: 이름 「서양 판타지 결」 · 능력 「이 짜임대로 · 보통」 · 보상 「1차 3점 + 체력 2 / 2차 5점 + 체력 2 · 피해 5%」 ·
 * 화면 「두 장의 카드」 · 이기는 조건 「튕겨내기 몇 번 + 쓰러뜨리기」 · 시련 「보통」 · 의뢰 「보통」 · 다른 직업 「기다림」, 00:46 「블레이드 시련의 방은 옛 수련장」).
 * 검사 줄: 블레이드 → 소드마스터 · 듀얼리스트.
 */
final class Test420 {
    private Test420() {
    }

    private static final int X = 3600, Y = 250, Z = 3490;
    private static final String SW = "swordsman";

    static void run(MinecraftServer server, ServerLevel level, FakePlayer a) {
        SelfTest.section("4.2.0 (12-09: promotions — Blade → Sword Master / Duelist, the Old Dojo trial)");
        level.getChunkAt(new BlockPos(X, Y, Z));
        Promotion.fakeForTest = true;
        Promotion.trialAnywhereForTest = true;
        TrialRoom.testOverworld = true;
        BlockPos c0 = TrialRoom.center(server, 0);
        for (int dx = -16; dx <= 16; dx += 16) for (int dz = -16; dz <= 16; dz += 16) server.overworld().setChunkForced((c0.getX() + dx) >> 4, (c0.getZ() + dz) >> 4, true);
        try {
            Test389.step("4.2.0 promotion data", Test420::data);
            Test389.step("4.2.0 commission and trial", () -> commission(server, level));
            Test389.step("4.2.0 Blade parry", () -> blade(level));
            Test389.step("4.2.0 Sword Master", () -> master(server, level));
            Test389.step("4.2.0 Duelist", () -> duelist(server, level));
        } finally {
            TrialRoom.clearForTest(server);
            Promotion.fakeForTest = false;
            Promotion.trialAnywhereForTest = false;
            TrialRoom.testOverworld = false;
            for (int dx = -16; dx <= 16; dx += 16) for (int dz = -16; dz <= 16; dz += 16) server.overworld().setChunkForced((c0.getX() + dx) >> 4, (c0.getZ() + dz) >> 4, false);
        }
    }

    // ------------------------------------------------------------------ 도움

    private static FakePlayer player(MinecraftServer server, ServerLevel level, String name) {
        FakePlayer p = Test398.fresh(level, name);
        GrowthData.get(server).remove(p.getUUID());
        GrowthData.get(server).setDirty();
        setJob(server, p, SW);
        QuestData.Progress pr = QuestManager.progressOf(p);
        pr.flags.removeIf(f -> f.startsWith("promo") || f.startsWith("story_ch"));
        for (String st : new String[]{"1", "2a", "2b"}) {
            pr.active.remove(Promotion.questId(SW, st));
            pr.completed.remove(Promotion.questId(SW, st));
        }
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

    private static QuestDef quest(String id) {
        return QuestManager.loaded().quests.get(id);
    }

    private static String card(JsonObject v, int i, String field) {
        if (!v.has("cards")) return "-";
        JsonArray cs = v.getAsJsonArray("cards");
        return i < cs.size() ? cs.get(i).getAsJsonObject().get(field).getAsString() : "-";
    }

    private static int cards(JsonObject v) {
        return v.has("cards") ? v.getAsJsonArray("cards").size() : 0;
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

    /** 시련관을 진짜로 친다 (맞은 뒤 무적을 없애고). */
    private static void swing(FakePlayer p, LivingEntity m, float amount) {
        m.invulnerableTime = 0;
        m.hurt(p.damageSources().playerAttack(p), amount);
    }

    // ------------------------------------------------------------------ 고른 수치 · 의뢰 파일

    private static void data() {
        QuestDef q1 = quest("promo_swordsman_1"), qa = quest("promo_swordsman_2a"), qb = quest("promo_swordsman_2b");
        boolean quests = q1 != null && qa != null && qb != null
                && q1.objectives.size() == 2 && q1.objectives.get(0).count == 50 && "sword".equals(q1.objectives.get(0).with)
                && q1.objectives.get(1).target.equals(Promotion.trialFlag(SW, 1)) && q1.requiresFlags.containsAll(Set.of("story_ch2_done", "job:swordsman"))
                && qa.objectives.get(0).count == 100 && "crit".equals(qa.objectives.get(0).with) && qa.objectives.get(1).target.equals(Promotion.trialFlag(SW, 2))
                && qb.objectives.get(0).count == 300 && PromoAbilities.COMBO_TARGET.equals(qb.objectives.get(0).target) && qb.objectives.get(1).target.equals(Promotion.trialFlag(SW, 2))
                && qa.requiresFlags.containsAll(Set.of("story_ch4_done", "promo:swordsman:1")) && qb.requiresFlags.containsAll(Set.of("story_ch4_done", "promo:swordsman:1"))
                && qa.blockedByFlags.contains("promo_branch:swordsman:b") && qb.blockedByFlags.contains("promo_branch:swordsman:a")
                && "job".equals(q1.giver) && "promo".equals(qa.giver) && "promo".equals(qb.giver);
        boolean nums = Arrays.equals(Promotion.POINTS, new int[]{0, 3, 5}) && Promotion.HP_EACH == 2.0 && Promotion.WEAPON_AT_2 == 0.05 && Promotion.SWORD_MASTER_CRIT == 0.25
                && TrialRoom.NEED_PARRIES == 3 && TrialRoom.MASTER_HP[0] == 200F && TrialRoom.MASTER_HP[1] == 400F && TrialRoom.BIG_HIT[0] == 8F && TrialRoom.BIG_HIT[1] == 12F
                && TrialRoom.WINDUP[0] == 20 && TrialRoom.WINDUP[1] == 16 && TrialRoom.WINDOW[0] == 9 && TrialRoom.WINDOW[1] == 7 && TrialRoom.STAGGER == 60 && TrialRoom.STAGGER_MUL == 2F
                && PromoAbilities.PARRY_TICKS == 5 && PromoAbilities.PARRY_CUT == 0.60 && PromoAbilities.COUNTER_MUL == 1.40 && PromoAbilities.DAZE_TICKS == 20
                && PromoAbilities.CHAIN_TICKS == 30 && PromoAbilities.COMBO_SPEED == 0.05 && PromoAbilities.COMBO_MAX == 5 && PromoAbilities.COMBO_TICKS == 60
                && Promotion.READY.equals(Set.of(SW)) && Promotion.COMBAT.length == 5 && !Promotion.materials(1).isEmpty() && !Promotion.materials(2).isEmpty();
        SelfTest.check("4.2.0 the chosen numbers are in: commissions (50 sword kills · 100 critical kills / 300 follow-up hits, each with its trial), rewards (3 · 5 points, +2 health each, "
                        + "+5% job weapon damage at the second), Blade parry (0.25 s · −60% · 1 s daze · +40% counter), Sword Master (+25% crit damage · 1.5 s follow-up crit), "
                        + "Duelist (+5% attack speed per hit, 5 stacks, 3 s), trial (3 parries · 200 / 400 health · window 0.45 / 0.35 s · big hit 8 / 12), only the swordsman ready",
                quests && nums, "quests " + quests + " · numbers " + nums + " · materials " + Promotion.materials(1) + " / " + Promotion.materials(2));
    }

    // ------------------------------------------------------------------ 1차: 의뢰 → 시련 (지고 · 이기고) → 전직

    private static void commission(MinecraftServer server, ServerLevel level) {
        FakePlayer p = player(server, level, "t420_blade");
        String q1id = Promotion.questId(SW, "1");
        QuestDef q1 = quest(q1id);
        boolean lockedBefore = !QuestManager.isAvailable(p, q1) && "locked".equals(card(Promotion.view(p, "", false), 0, "state"));
        QuestManager.setFlag(p, "story_ch2_done", true);
        boolean open = QuestManager.isAvailable(p, q1);
        setJob(server, p, "warrior");
        Promotion.Result other = Promotion.take(p, "warrior", "1");
        String hint = QuestManager.lockedHint(p, "job");
        boolean otherWaits = !QuestManager.isAvailable(p, q1) && !other.ok() && "rtshop.promo.err.building".equals(other.code())
                && "building".equals(card(Promotion.view(p, "", false), 0, "state")) && !hint.contains("블레이드") && !hint.contains("Blade");
        setJob(server, p, SW);
        String offer = card(Promotion.view(p, "", false), 0, "state");
        Promotion.Result took = Promotion.take(p, SW, "1");
        boolean active = took.ok() && QuestManager.isActive(p, q1id) && "active".equals(card(Promotion.view(p, "", false), 0, "state"));
        SelfTest.check("4.2.0 the Blade commission opens after Chapter 2 for a swordsman only (a warrior's card says its trial room is still being built — 4.3.0), and the card's button takes it",
                lockedBefore && open && otherWaits && "offer".equals(offer) && active,
                "locked " + lockedBefore + " · open " + open + " · warrior " + other.code() + " " + otherWaits + " (hint '" + hint + "') · card " + offer + " · took " + took.code() + " " + active);

        // 검으로 잡은 몹만 센다
        int[] pg = QuestManager.progressOf(p, q1id);
        Zombie z = mob(level);
        QuestManager.onKill(p, z, p.damageSources().playerAttack(p));
        int bySword = pg == null ? -1 : pg[0];
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_AXE));
        QuestManager.onKill(p, z, p.damageSources().playerAttack(p));
        int byAxe = pg == null ? -1 : pg[0];
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD));
        Promotion.Result early = Promotion.trial(p, SW);
        if (pg != null) pg[0] = 50;
        int due = Promotion.trialDue(p, SW);
        String trialCard = card(Promotion.view(p, "", false), 0, "state");
        Promotion.Result noMat = Promotion.trial(p, SW);
        SelfTest.check("4.2.0 the commission counts kills made with a sword (not an axe); after 50 the card turns to [Trial Gate], which first needs one Chapter 2 boss material",
                bySword == 1 && byAxe == 1 && !early.ok() && "rtshop.promo.err.not_due".equals(early.code()) && due == 1 && "trial".equals(trialCard)
                        && !noMat.ok() && "rtshop.promo.err.material".equals(noMat.code()),
                "sword " + bySword + " axe " + byAxe + " · early " + early.code() + " · due " + due + " · card " + trialCard + " · no material " + noMat.code());

        // 들어가기
        Item mat = material(1);
        p.getInventory().clearContent();
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD));   // 먼저 (손의 칸에 재료를 덮어쓰지 않게 — 첫 판은 재료가 사라졌다)
        p.getInventory().add(new ItemStack(mat, 2));
        p.getInventory().add(new ItemStack(Items.APPLE, 7));
        p.setPos(X + 0.5, Y, Z + 0.5);
        float hpBefore = p.getHealth();
        Promotion.Result in = Promotion.trial(p, SW);
        TrialRoom.Session s = TrialRoom.of(p);
        LivingEntity m = s == null ? null : TrialRoom.masterForTest(server, s);
        BlockPos c = TrialRoom.center(server, s == null ? 0 : s.slot);
        Level room = TrialRoom.levelForTest(server);
        boolean entered = in.ok() && s != null && m != null && m.getMaxHealth() == TrialRoom.MASTER_HP[0] && TrialRoom.stashedForTest(p)
                && p.getMainHandItem().is(Items.IRON_SWORD) && p.getMainHandItem().getEnchantmentLevel(Enchantments.SHARPNESS) == 2
                && p.getItemBySlot(EquipmentSlot.CHEST).is(Items.IRON_CHESTPLATE) && count(p, Items.APPLE) == 0 && count(p, mat) == 0
                && Math.abs(p.getX() - (c.getX() + 0.5)) < 0.01 && p.getY() > c.getY();
        boolean dojo = room.getBlockState(c).is(Blocks.SPRUCE_PLANKS) && room.getBlockState(c.offset(0, 4, 8)).is(Blocks.RED_WALL_BANNER)
                && room.getBlockState(c.offset(0, 1, -9)).is(Blocks.SPRUCE_DOOR) && room.getBlockState(c.offset(0, 7, 0)).is(Blocks.DARK_OAK_PLANKS)
                && room.getBlockState(c.offset(0, 5, 0)).is(Blocks.LANTERN);
        boolean plainBlade = m != null && m.getMainHandItem().getAttributeModifiers(EquipmentSlot.MAINHAND).isEmpty()
                && m.getAttribute(Attributes.ATTACK_DAMAGE).getBaseValue() == TrialRoom.SWING[0] && m.getTags().contains(TrialRoom.MASTER_TAG);
        SelfTest.check("4.2.0 [Trial Gate] takes one material, keeps the bag (given back later) and sends the swordsman into the Old Dojo (spruce floor, red banners, door, lanterns) "
                        + "with trial gear (iron sword Sharpness II, iron armour) against the Shadow of the Blade (200 health; its sword is for show — plain swings stay 3)",
                entered && dojo && plainBlade, "in " + in.code() + " · entered " + entered + " · dojo " + dojo + " · blade " + plainBlade
                        + (m == null ? "" : " · master " + m.getMaxHealth() + " dmg " + m.getAttribute(Attributes.ATTACK_DAMAGE).getValue()));
        if (s == null || m == null) return;

        // 큰 공격 예고 중에는 보통 공격을 막고, 예고가 끝나면 가까이 있는 사람에게 큰 공격
        TrialRoom.windForTest(s, false);
        LivingAttackEvent wa = new LivingAttackEvent(p, m.damageSources().mobAttack(m), 3F);
        MinecraftForge.EVENT_BUS.post(wa);
        s.phase = TrialRoom.IDLE;
        LivingAttackEvent ia = new LivingAttackEvent(p, m.damageSources().mobAttack(m), 3F);
        MinecraftForge.EVENT_BUS.post(ia);
        double px = p.getX(), py = p.getY(), pz = p.getZ();
        p.setPos(m.getX(), m.getY(), m.getZ() - 2);
        int bigBefore = TrialRoom.bigHitsForTest;
        TrialRoom.windForTest(s, false);
        TrialRoom.tickForTest(server, TrialRoom.WINDUP[0] + 1);
        boolean big = TrialRoom.bigHitsForTest == bigBefore + 1 && s.phase == TrialRoom.IDLE;
        p.setPos(px, py, pz);
        SelfTest.check("4.2.0 the master's plain swings are held back while it winds up, and an unparried wind-up ends in the big hit on a player within reach",
                wa.isCanceled() && !ia.isCanceled() && big, "wind " + wa.isCanceled() + " · idle " + ia.isCanceled() + " · big " + big + " phase " + s.phase);

        // 지기: 치명 피해 → 죽지 않고 진다, 가방 · 자리 · 체력을 돌려받고 재료 하나를 잃음
        LivingDamageEvent lethal = new LivingDamageEvent(p, m.damageSources().mobAttack(m), 1000F);
        MinecraftForge.EVENT_BUS.post(lethal);
        boolean lost = lethal.isCanceled() && TrialRoom.of(p) == null && !TrialRoom.stashedForTest(p) && count(p, Items.APPLE) == 7 && count(p, mat) == 1 && !trialGear(p)
                && !QuestManager.hasFlag(p, Promotion.trialFlag(SW, 1)) && !m.isAlive() && Math.abs(p.getX() - (X + 0.5)) < 0.01 && Math.abs(p.getZ() - (Z + 0.5)) < 0.01
                && p.getHealth() == hpBefore && Promotion.trialDue(p, SW) == 1;
        SelfTest.check("4.2.0 a lethal blow in the trial does not kill: the trial is lost, the bag, place and health come back, the material is spent and the trial can be tried again",
                lost, "canceled " + lethal.isCanceled() + " · apples " + count(p, Items.APPLE) + " · material " + count(p, mat) + " · gear " + trialGear(p)
                        + " · at " + (int) p.getX() + "," + (int) p.getZ() + " · hp " + p.getHealth() + "/" + hpBefore);

        // 이기기: 튕겨내기 3번 + 쓰러뜨리기 (서버가 시련 중에 꺼져 저장된 옛 시련관은 불러올 때 지워짐 — 새로 세운 것은 그대로)
        ServerLevel rl = TrialRoom.level(server);
        net.minecraft.world.entity.monster.WitherSkeleton stray = EntityType.WITHER_SKELETON.create(rl);
        stray.moveTo(c.getX() + 2.5, c.getY() + 1, c.getZ() + 2.5, 0, 0);
        stray.addTag(TrialRoom.MASTER_TAG);
        net.minecraftforge.event.entity.EntityJoinLevelEvent fromDisk = new net.minecraftforge.event.entity.EntityJoinLevelEvent(stray, rl, true);
        TrialRoom.onJoin(fromDisk);
        net.minecraftforge.event.entity.EntityJoinLevelEvent fresh = new net.minecraftforge.event.entity.EntityJoinLevelEvent(stray, rl, false);
        TrialRoom.onJoin(fresh);
        Promotion.Result in2 = Promotion.trial(p, SW);
        s = TrialRoom.of(p);
        m = s == null ? null : TrialRoom.masterForTest(server, s);
        SelfTest.check("4.2.0 a second try enters the trial again; a master saved from a server stop is dropped when its chunk loads (a freshly placed one is not)",
                in2.ok() && s != null && m != null && fromDisk.isCanceled() && !fresh.isCanceled(), in2.code() + " · stray dropped " + fromDisk.isCanceled() + " · fresh kept " + !fresh.isCanceled());
        if (s == null || m == null) return;
        TrialRoom.windForTest(s, false);
        swing(p, m, 1F);
        boolean tooEarly = s.parries == 0 && s.phase == TrialRoom.WIND;
        TrialRoom.windForTest(s, true);
        swing(p, m, 1F);
        boolean parried = s.parries == 1 && s.phase == TrialRoom.DAZED;
        float dazed = strike(p, m, 4F);
        s.phase = TrialRoom.IDLE;
        float plain = strike(p, m, 4F);
        s.phase = TrialRoom.DAZED;
        double ratio = plain > 0 ? dazed / plain : 0;
        s.phase = TrialRoom.IDLE;
        swing(p, m, 1000F);
        boolean held = m.isAlive() && m.getHealth() > 0 && m.getHealth() <= 1.01F && TrialRoom.of(p) != null;
        SelfTest.check("4.2.0 hitting the master in the last 0.45 s of its wind-up parries it (not earlier), the dazed master takes double damage, and before 3 parries it cannot drop below 1 health",
                tooEarly && parried && Math.abs(ratio - TrialRoom.STAGGER_MUL) < 0.15 && held,
                "early " + tooEarly + " · parried " + parried + " · dazed x" + ratio + " · held " + held + " hp " + m.getHealth());
        TrialRoom.windForTest(s, true);
        swing(p, m, 1F);
        boolean two = s.parries == 2 && m.isAlive() && m.getHealth() <= 1.01F;
        int killsBefore = QuestManager.progressOf(p, q1id) == null ? -1 : QuestManager.progressOf(p, q1id)[0];
        TrialRoom.windForTest(s, true);
        swing(p, m, 1F);   // 셋째 튕겨내기 — 체력 1 에 묶여 있던 그림자는 그 칼에 쓰러진다
        boolean won = two && s.parries == TrialRoom.NEED_PARRIES && !m.isAlive() && TrialRoom.of(p) == null && QuestManager.hasFlag(p, Promotion.trialFlag(SW, 1))
                && !TrialRoom.stashedForTest(p) && count(p, Items.APPLE) == 7 && count(p, mat) == 0 && !trialGear(p) && Promotion.trialDue(p, SW) == 0;
        String ready = card(Promotion.view(p, "", false), 0, "state");
        SelfTest.check("4.2.0 the third parry's blow fells the master held at 1 health: the trial is won (its mark set, bag back, the master gives no kill credit) and the card offers [Promote]",
                won && "ready".equals(ready) && QuestManager.progressOf(p, q1id)[0] == killsBefore,
                "two " + two + " · won " + won + " · card " + ready + " · apples " + count(p, Items.APPLE) + " material " + count(p, mat));

        // 전직하기: 포인트 3 · 최대 체력 +2
        int points = GrowthData.get(server).of(p.getUUID()).points;
        float maxBefore = p.getMaxHealth();
        Promotion.Result fin = Promotion.finish(p, SW);
        boolean promoted = fin.ok() && Promotion.stage(p, SW) == 1 && QuestManager.isCompleted(p, q1id) && GrowthData.get(server).of(p.getUUID()).points == points + 3
                && Math.abs(p.getMaxHealth() - maxBefore - 2F) < 1e-3 && Promotion.bonus(p, "jobWeaponDamage", SW) == 0 && "rtshop.promo.swordsman.1".equals(Promotion.titleKey(SW, 1, ""))
                && "done".equals(card(Promotion.view(p, "", true), 0, "state"));
        // 다른 전투 직업이면 그 보상은 들지 않음 (직업마다)
        setJob(server, p, "warrior");
        boolean perJob = Promotion.bonus(p, "maxHealth", "warrior") == 0 && Promotion.stage(p, SW) == 1;
        setJob(server, p, SW);
        SelfTest.check("4.2.0 [Promote] turns the finished commission in: Blade, 3 skill points and +2 max health (only while a swordsman)",
                promoted && perJob, "finish " + fin.code() + " · stage " + Promotion.stage(p, SW) + " · points " + GrowthData.get(server).of(p.getUUID()).points + " (was " + points + ")"
                        + " · max health " + maxBefore + " → " + p.getMaxHealth() + " · per job " + perJob);
    }

    // ------------------------------------------------------------------ 블레이드 「튕겨내기」

    private static void blade(ServerLevel level) {
        FakePlayer p = player(level.getServer(), level, "t420_parry");
        Zombie z1 = mob(level), z2 = mob(level);
        QuestManager.setFlag(p, Promotion.flag(SW, "1"), true);
        int before = PromoAbilities.parriesForTest;
        float base = hit(p, z1, 10F);
        PromoAbilities.swingForTest(p);
        float parried = hit(p, z1, 10F);
        boolean dazed = z1.hasEffect(MobEffects.MOVEMENT_SLOWDOWN);
        float again = hit(p, z1, 10F);
        boolean once = PromoAbilities.parriesForTest == before + 1;
        float other = strike(p, z2, 10F);
        float counter = strike(p, z1, 10F);
        float after = strike(p, z1, 10F);
        QuestManager.setFlag(p, Promotion.flag(SW, "1"), false);
        PromoAbilities.swingForTest(p);
        float plainSwordsman = hit(p, z2, 10F);
        boolean ok = base > 0 && Math.abs(parried / base - (1 - PromoAbilities.PARRY_CUT)) < 0.02 && dazed && Math.abs(again - base) < 1e-3 && once
                && other > 0 && Math.abs(counter / other - PromoAbilities.COUNTER_MUL) < 0.02 && Math.abs(after - other) < 1e-3 && Math.abs(plainSwordsman - base) < 1e-3;
        SelfTest.check("4.2.0 Blade parry: a melee hit taken within 0.25 s of a sword swing loses 60% and dazes the mob, one parry per swing; "
                        + "the parried mob takes +40% from the next blow only; a swordsman not yet promoted does not parry",
                ok, "base " + base + " · parried " + parried + " · dazed " + dazed + " · again " + again + " · once " + once
                        + " · counter " + counter + " vs " + other + " then " + after + " · unpromoted " + plainSwordsman);
    }

    // ------------------------------------------------------------------ 소드마스터 「일섬」 · 2a 의뢰 (치명타로 잡기)

    private static void master(MinecraftServer server, ServerLevel level) {
        FakePlayer q = player(server, level, "t420_crit");
        QuestManager.setFlag(q, "story_ch2_done", true);
        QuestManager.setFlag(q, Promotion.flag(SW, "1"), true);
        Jobs.applyAttributes(q);   // 블레이드의 체력 +2 를 먼저 (2차의 +2 만 견주게)
        JsonObject before4 = Promotion.view(q, "", false);
        boolean lockedTill4 = cards(before4) == 2 && "locked".equals(card(before4, 0, "state")) && "locked".equals(card(before4, 1, "state"));
        QuestManager.setFlag(q, "story_ch4_done", true);
        JsonObject two = Promotion.view(q, "", false);
        boolean twoCards = cards(two) == 2 && "2a".equals(card(two, 0, "id")) && "2b".equals(card(two, 1, "id"))
                && "offer".equals(card(two, 0, "state")) && "offer".equals(card(two, 1, "state"));
        boolean cardsOnly = QuestManager.journalViews(q).stream().noneMatch(v -> v.id().startsWith("promo_swordsman_2"));   // 수첩의 '받을 수 있음'에는 없음
        Promotion.Result ta = Promotion.take(q, SW, "2a");
        Promotion.Result tb = Promotion.take(q, SW, "2b");
        JsonObject one = Promotion.view(q, "", false);
        boolean chosen = ta.ok() && !tb.ok() && "a".equals(Promotion.branch(q, SW)) && cards(one) == 1 && "2a".equals(card(one, 0, "id")) && "active".equals(card(one, 0, "state"));
        int[] pg = QuestManager.progressOf(q, Promotion.questId(SW, "2a"));
        Zombie z = mob(level);
        QuestManager.onKill(q, z, q.damageSources().playerAttack(q));
        int plain = pg == null ? -1 : pg[0];
        PromoAbilities.critForTest(q);
        QuestManager.onKill(q, z, q.damageSources().playerAttack(q));
        int crit = pg == null ? -1 : pg[0];
        SelfTest.check("4.2.0 after Chapter 4 a Blade sees two cards (Sword Master · Duelist); taking one path locks the other, and the Sword Master commission counts only critical kills",
                lockedTill4 && twoCards && cardsOnly && chosen && plain == 0 && crit == 1,
                "before ch4 " + lockedTill4 + " · cards " + twoCards + " (not in the journal " + cardsOnly + ") · chose a " + ta.code() + " / b " + tb.code() + " " + chosen
                        + " · kills " + plain + " → " + crit);

        // 2차 시련 (400 · 다이아 장비) → 전직하기: 포인트 5 · 체력 +2 · 직업 무기 피해 +5% · 치명 피해 +25%
        if (pg != null) pg[0] = 100;
        Item mat = material(2);
        q.getInventory().add(new ItemStack(mat, 1));
        Promotion.Result in = Promotion.trial(q, SW);
        TrialRoom.Session s = TrialRoom.of(q);
        LivingEntity m = s == null ? null : TrialRoom.masterForTest(server, s);
        boolean second = in.ok() && s != null && s.stage == 2 && m != null && m.getMaxHealth() == TrialRoom.MASTER_HP[1]
                && q.getMainHandItem().is(Items.DIAMOND_SWORD) && q.getMainHandItem().getEnchantmentLevel(Enchantments.SHARPNESS) == 3
                && q.getItemBySlot(EquipmentSlot.CHEST).is(Items.DIAMOND_CHESTPLATE);
        if (s != null && m != null) {
            s.parries = TrialRoom.NEED_PARRIES;
            swing(q, m, 10000F);
        }
        int points = GrowthData.get(server).of(q.getUUID()).points;
        float maxBefore = q.getMaxHealth();
        Promotion.Result fin = Promotion.finish(q, SW);
        boolean promoted = fin.ok() && Promotion.stage(q, SW) == 2 && "a".equals(Promotion.branch(q, SW)) && GrowthData.get(server).of(q.getUUID()).points == points + 5
                && Math.abs(q.getMaxHealth() - maxBefore - 2F) < 1e-3 && Promotion.bonus(q, "maxHealth", SW) == 4.0 && Promotion.bonus(q, "jobWeaponDamage", SW) == 0.05
                && Promotion.bonus(q, "critDamage", SW) == 0.25;
        SelfTest.check("4.2.0 the second trial is harder (400 health, diamond trial gear); winning it and promoting gives Sword Master, 5 points, +2 more health, +5% job weapon damage and +25% crit damage",
                second && promoted, "second " + second + " (" + in.code() + ") · finish " + fin.code() + " · stage " + Promotion.stage(q, SW) + Promotion.branch(q, SW)
                        + " · points +" + (GrowthData.get(server).of(q.getUUID()).points - points) + " · health " + maxBefore + " → " + q.getMaxHealth());

        // 일섬: 치명타 뒤 1.5초 안의 다음 한 번도 치명 (이어지는 것은 한 번). 치명 피해 +25% 는 직업 무기 보정이라 바닐라 검으로 볼 때는 그 규칙을 잠깐 끔
        JobConfig jc = JobConfig.get();
        boolean vanWas = jc.vanillaNoWeaponPassives;
        jc.vanillaNoWeaponPassives = false;
        int chains = PromoAbilities.chainsForTest;
        CriticalHitEvent natural = ForgeHooks.getCriticalHit(q, z, true, 1.5F);
        CriticalHitEvent follow = ForgeHooks.getCriticalHit(q, z, false, 1.0F);
        CriticalHitEvent third = ForgeHooks.getCriticalHit(q, z, false, 1.0F);
        boolean chain = natural != null && follow != null && third == null && PromoAbilities.chainsForTest == chains + 1 && follow.getDamageModifier() >= 1.5F - 1e-4
                && natural.getDamageModifier() >= 1.5F * (1F + (float) Promotion.SWORD_MASTER_CRIT) - 1e-3;
        // 블레이드 (1차만) 는 잇지 않는다
        QuestManager.setFlag(q, Promotion.flag(SW, "2a"), false);
        ForgeHooks.getCriticalHit(q, z, true, 1.5F);
        CriticalHitEvent blade = ForgeHooks.getCriticalHit(q, z, false, 1.0F);
        QuestManager.setFlag(q, Promotion.flag(SW, "2a"), true);
        jc.vanillaNoWeaponPassives = vanWas;
        SelfTest.check("4.2.0 Sword Master: after a critical hit the next blow within 1.5 s is critical too (once — it does not chain on), crits deal +25% more; a Blade does not get this",
                chain && blade == null, "natural " + (natural == null ? "-" : natural.getDamageModifier()) + " · follow " + (follow == null ? "-" : follow.getDamageModifier())
                        + " · third " + (third != null) + " · blade " + (blade != null));
    }

    // ------------------------------------------------------------------ 듀얼리스트 「연격」 · 2b 의뢰 (이어 때리기) · 시련 중에 접속이 끊김

    private static void duelist(MinecraftServer server, ServerLevel level) {
        FakePlayer q = player(server, level, "t420_combo");
        QuestManager.setFlag(q, "story_ch2_done", true);
        QuestManager.setFlag(q, "story_ch4_done", true);
        QuestManager.setFlag(q, Promotion.flag(SW, "1"), true);
        Jobs.applyAttributes(q);
        Promotion.Result tb = Promotion.take(q, SW, "2b");
        int[] pg = QuestManager.progressOf(q, Promotion.questId(SW, "2b"));
        Zombie a = mob(level), b = mob(level);
        for (int i = 0; i < 4; i++) strike(q, a, 2F);
        int counted = pg == null ? -1 : pg[0];
        strike(q, b, 2F);
        strike(q, a, 2F);
        int switched = pg == null ? -1 : pg[0];
        q.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_AXE));
        strike(q, a, 2F);
        strike(q, a, 2F);
        int byAxe = pg == null ? -1 : pg[0];
        q.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD));
        boolean noSpeedYet = PromoAbilities.stacksForTest(q) == 0;
        SelfTest.check("4.2.0 the Duelist commission counts follow-up sword hits on the same mob within 3 s (the first hit only starts a chain, switching mobs starts over, an axe does not count); "
                        + "no speed before the promotion",
                tb.ok() && "b".equals(Promotion.branch(q, SW)) && counted == 3 && switched == 3 && byAxe == 3 && noSpeedYet,
                "took " + tb.code() + " · counted " + counted + " · after switching " + switched + " · with an axe " + byAxe);

        // 시련 중에 게임을 나갔다 → 진 것으로 끝나고 (나가는 사람은 옮기지 않음) 다음 접속에 가방 · 자리를 돌려받음
        if (pg != null) pg[0] = 300;
        Item mat = material(2);
        q.getInventory().add(new ItemStack(mat, 2));
        q.getInventory().add(new ItemStack(Items.BREAD, 5));
        Promotion.Result in = Promotion.trial(q, SW);
        TrialRoom.Session s = TrialRoom.of(q);
        LivingEntity m = s == null ? null : TrialRoom.masterForTest(server, s);
        TrialRoom.onLogout(new PlayerEvent.PlayerLoggedOutEvent(q));
        boolean kept = s != null && TrialRoom.of(q) == null && TrialRoom.stashedForTest(q) && trialGear(q) && (m == null || !m.isAlive());
        TrialRoom.onLogin(new PlayerEvent.PlayerLoggedInEvent(q));
        boolean back = in.ok() && kept && !TrialRoom.stashedForTest(q) && count(q, Items.BREAD) == 5 && count(q, mat) == 1 && !trialGear(q)
                && Math.abs(q.getX() - (X + 0.5)) < 0.01 && Math.abs(q.getZ() - (Z + 0.5)) < 0.01;
        SelfTest.check("4.2.0 leaving the game during a trial loses it (the master is cleared, the bag stays kept), and the next login gives the bag and place back",
                back && !QuestManager.hasFlag(q, Promotion.trialFlag(SW, 2)), "in " + in.code() + " · kept " + kept + " · bread " + count(q, Items.BREAD) + " · material " + count(q, mat)
                        + " · gear " + trialGear(q));

        // 이겨서 듀얼리스트
        QuestManager.setFlag(q, Promotion.trialFlag(SW, 2), true);
        Promotion.Result fin = Promotion.finish(q, SW);
        boolean duelist = fin.ok() && Promotion.stage(q, SW) == 2 && "b".equals(Promotion.branch(q, SW)) && Promotion.bonus(q, "critDamage", SW) == 0
                && Promotion.bonus(q, "jobWeaponDamage", SW) == 0.05 && Promotion.titleKey(SW, 2, "b").equals("rtshop.promo.swordsman.2b");
        Zombie c = mob(level), d = mob(level);
        double speed0 = q.getAttributeValue(Attributes.ATTACK_SPEED);
        for (int i = 0; i < 7; i++) strike(q, c, 2F);
        int stacks = PromoAbilities.stacksForTest(q);
        double speed5 = q.getAttributeValue(Attributes.ATTACK_SPEED);
        strike(q, d, 2F);
        int reset = PromoAbilities.stacksForTest(q);
        double speedR = q.getAttributeValue(Attributes.ATTACK_SPEED);
        SelfTest.check("4.2.0 Duelist: each follow-up hit on the same mob adds +5% attack speed up to 5 stacks (+25%); hitting another mob starts over",
                duelist && stacks == PromoAbilities.COMBO_MAX && Math.abs(speed5 / speed0 - 1.25) < 1e-6 && reset == 0 && Math.abs(speedR - speed0) < 1e-9,
                "promoted " + fin.code() + " " + duelist + " · stacks " + stacks + " · speed " + speed0 + " → " + speed5 + " → " + speedR);
    }
}
