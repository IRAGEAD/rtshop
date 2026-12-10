package com.rtshop.test;

import com.rtshop.arrow.ArrowEvents;
import com.rtshop.arrow.ArrowKind;
import com.rtshop.arrow.ArrowMine;
import com.rtshop.arrow.EffectArrow;
import com.rtshop.arrow.EffectArrows;
import com.rtshop.arrow.ScatterPellet;
import com.rtshop.arrow.StuckArrows;
import com.rtshop.party.PartyConfig;
import com.rtshop.quest.QuestManager;
import com.rtshop.story.StoryGates;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.CombatRules;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.ForgeEventFactory;
import net.minecraftforge.event.PlayLevelSoundEvent;
import net.minecraftforge.eventbus.api.EventPriority;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

/**
 * 4.4.0 자체 점검 — 새 화살 넷 (사용자 12-09 16:08 ~ 17:36 답).
 * <ul>
 *   <li>로켓 추진: 끝까지 당겨 쏜 것만 · 0.5초 뒤 점화 · 1.5초에 걸쳐 4배 (천천히 붙다 빨라짐) · 점화 뒤 3초 곧게 · 가장 빠를 때 피해 ×2 · 꿰뚫음 셋 ·
 *       방어 25% 무시 · 보스 ×0.75 · 맞은 것에 따른 소리 (48칸) · 멀리서 맞히면 쏜 사람에게 알림 · 서버가 움직이지 않는 곳에서 꺼짐 · 다시 불러오면 다 탄 것.</li>
 *   <li>지뢰: 바닥 · 벽 아래 바닥에 묻힘 · 1초 뒤부터 · 밟은 적 14 · 둘레 2.5칸 7 · 나 · 동물은 아님 · 보스 절반 · 한 사람 넷까지 · 3분 · 바닥이 없어지면 사라짐.</li>
 *   <li>도탄: 두 번 튕김 (85%) · 그 뒤 꽂힘. 산탄: 여덟 알 12° · 한 알 30% · 18칸 · 몹마다 한 번 밀침 + 느림 II 1초 · 보스는 안 밀리고 절반.</li>
 *   <li>폭발 화살 · 지뢰가 터지는 소리 64칸 (크기 4) · 몸에 꽂힌 화살의 차례 · 남이 당기는 화살 알림 · 새 화살이 열리는 장.</li>
 * </ul>
 * 몹을 찾는 일 (화살이 맞힐 것 · 지뢰를 밟은 것) 은 오래전부터 움직이는 곳이어야 하므로 처음 자리 둘레 하늘 높이에서 한다.
 * 최초의 불꽃의 창작 모드 시험 (12-09 17:48) 은 Test400Flame.
 */
final class Test440 {
    private Test440() {
    }

    /** 서버에서 난 소리 (이름 · 크기) 를 듣는다. */
    private static final class Ear {
        private final List<String> heard = new CopyOnWriteArrayList<>();
        private final Consumer<PlayLevelSoundEvent.AtPosition> pos = e -> add(e);
        private final Consumer<PlayLevelSoundEvent.AtEntity> ent = e -> add(e);

        private void add(PlayLevelSoundEvent e) {
            if (e.getSound() != null) heard.add(e.getSound().value().getLocation() + "@" + e.getNewVolume());
        }

        void on() {
            MinecraftForge.EVENT_BUS.addListener(EventPriority.LOWEST, true, PlayLevelSoundEvent.AtPosition.class, pos);
            MinecraftForge.EVENT_BUS.addListener(EventPriority.LOWEST, true, PlayLevelSoundEvent.AtEntity.class, ent);
        }

        void off() {
            MinecraftForge.EVENT_BUS.unregister(pos);
            MinecraftForge.EVENT_BUS.unregister(ent);
        }

        void clear() {
            heard.clear();
        }

        boolean has(String id, float volume) {
            for (String h : heard) {
                int at = h.lastIndexOf('@');
                if (h.substring(0, at).equals(id) && Math.abs(Float.parseFloat(h.substring(at + 1)) - volume) < 1e-3) return true;
            }
            return false;
        }

        @Override
        public String toString() {
            return heard.toString();
        }
    }

    static void run(MinecraftServer server, ServerLevel level) {
        SelfTest.section("4.4.0 (12-09: rocket · mine · ricochet · scatter arrows · louder blasts · stuck and drawn arrow looks)");
        BlockPos sp = level.getSharedSpawnPos();
        int y = Math.min(level.getMaxBuildHeight() - 30, 290);
        Vec3 base = new Vec3(sp.getX() + 40.5, y + 0.5, sp.getZ() - 60.5);
        FakePlayer p = Test398.fresh(level, "t440_archer");
        List<Entity> spawned = new ArrayList<>();
        List<BlockPos> placed = new ArrayList<>();
        Ear ear = new Ear();
        ear.on();
        try {
            Test389.step("4.4.0 arrow gates", () -> gates(level));
            Test389.step("4.4.0 rocket flight", () -> rocketFlight(level, p, base, spawned, ear));
            Test389.step("4.4.0 rocket hits", () -> rocketHits(level, p, base.add(0, 0, 14), spawned, placed, ear));
            Test389.step("4.4.0 mine", () -> mine(level, p, BlockPos.containing(base.add(0, 0, 40)), spawned, placed, ear));
            Test389.step("4.4.0 ricochet", () -> ricochet(level, p, BlockPos.containing(base.add(0, 0, 56)), spawned, placed));
            Test389.step("4.4.0 scatter", () -> scatter(level, p, base.add(0, 0, 66), spawned));
            Test389.step("4.4.0 blast sound", () -> blast(level, p, base.add(0, 0, 90), spawned, ear));
            Test389.step("4.4.0 stuck and drawn arrows", () -> looks(p));
        } finally {
            ear.off();
            for (Entity e : spawned) if (!e.isRemoved()) e.discard();
            for (Entity e : level.getEntitiesOfClass(Entity.class, new AABB(base, base).inflate(40, 20, 120),
                    e -> e instanceof AbstractArrow || e instanceof ArrowMine || e instanceof ItemEntity)) e.discard();
            for (BlockPos b : placed) level.setBlock(b, Blocks.AIR.defaultBlockState(), 2);
            p.getInventory().clearContent();
            p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            p.setArrowCount(0);
            StuckArrows.reconcileForTest(p);
        }
    }

    private static <T extends Mob> T target(ServerLevel level, EntityType<T> type, double x, double y, double z, List<Entity> spawned) {
        T m = type.create(level);
        m.moveTo(x, y, z, 0, 0);
        m.setNoAi(true);
        m.setNoGravity(true);
        m.setSilent(true);
        m.getAttribute(Attributes.MAX_HEALTH).setBaseValue(500);
        m.setHealth(500);
        level.addFreshEntity(m);
        spawned.add(m);
        return m;
    }

    private static float lost(LivingEntity e) {
        return 500F - e.getHealth();
    }

    private static void block(ServerLevel level, BlockPos b, net.minecraft.world.level.block.Block what, List<BlockPos> placed) {
        level.setBlock(b, what.defaultBlockState(), 2);
        placed.add(b.immutable());
    }

    // ------------------------------------------------------------------ 새 화살이 열리는 장

    private static void gates(ServerLevel level) {
        FakePlayer g = Test398.fresh(level, "t440_newcomer");
        boolean keep = StoryGates.applyToFakeForTest;
        String[] flags = {"story_ch1_done", "story_ch2_done", "story_ch3_done"};
        try {
            StoryGates.applyToFakeForTest = true;
            for (String f : flags) QuestManager.setFlag(g, f, false);
            String ric = StoryGates.lockedChapter(g, new ItemStack(EffectArrows.item(ArrowKind.RICOCHET)));
            String mine = StoryGates.lockedChapter(g, new ItemStack(EffectArrows.item(ArrowKind.MINE)));
            String scat = StoryGates.lockedChapter(g, new ItemStack(EffectArrows.item(ArrowKind.SCATTER)));
            String rock = StoryGates.lockedChapter(g, new ItemStack(EffectArrows.item(ArrowKind.ROCKET)));
            QuestManager.setFlag(g, "story_ch1_done", true);
            QuestManager.setFlag(g, "story_ch2_done", true);
            String mine2 = StoryGates.lockedChapter(g, new ItemStack(EffectArrows.item(ArrowKind.MINE)));
            String rock2 = StoryGates.lockedChapter(g, new ItemStack(EffectArrows.item(ArrowKind.ROCKET)));
            SelfTest.check("4.4.0 the shop opens the new arrows by chapter: ricochet after Chapter 1, mine and scatter after Chapter 2, rocket after Chapter 3",
                    "1장".equals(ric) && "2장".equals(mine) && "2장".equals(scat) && "3장".equals(rock) && mine2 == null && "3장".equals(rock2),
                    ric + " " + mine + " " + scat + " " + rock + " → after ch2: " + mine2 + " " + rock2);
        } finally {
            StoryGates.applyToFakeForTest = keep;
            for (String f : flags) QuestManager.setFlag(g, f, false);
        }
    }

    // ------------------------------------------------------------------ 로켓 추진

    /** 로켓을 at 에서 +X 로 쏜다 (3.0 = 끝까지 당긴 활의 빠르기). */
    private static EffectArrow rocket(ServerLevel level, FakePlayer p, Vec3 at, boolean crit, List<Entity> spawned) {
        EffectArrow a = new EffectArrow(level, p, ArrowKind.ROCKET);
        a.setPos(at.x, at.y, at.z);
        a.setDeltaMovement(new Vec3(3.0, 0, 0));
        a.setCritArrow(crit);
        a.setBaseDamage(2.0);
        level.addFreshEntity(a);
        spawned.add(a);
        return a;
    }

    /** 한 틱 — 곧게 빨리 날아가므로 매 틱 자리를 at 으로 되돌린다 (늘 움직이는 곳 안에서, 같은 자리에서 앞으로). */
    private static void step(EffectArrow a, Vec3 at) {
        a.setPos(at.x, at.y, at.z);
        a.tick();
    }

    /** 가장 빠를 때 (점화 뒤 1.5초를 넘김) 까지 날린 로켓 — 치명 화살의 무작위 피해가 섞이지 않게 무장한 뒤 치명을 끈다. */
    private static EffectArrow topRocket(ServerLevel level, FakePlayer p, Vec3 at, List<Entity> spawned) {
        EffectArrow a = rocket(level, p, at, true, spawned);
        step(a, at);
        a.setCritArrow(false);
        for (int t = 2; t <= 41; t++) step(a, at);
        return a;
    }

    /** 점화 뒤 burn 틱의 빠르기 (rocketBefore 와 같은 식): 쏜 빠르기 v0, 점화할 때 ign 에서 4배까지 1.5초에 (1 − (1 − u)²). */
    private static double ramp(double v0, double ign, int burn) {
        double max = Math.min(ArrowKind.ROCKET_MAX_SPEED, v0 * ArrowKind.ROCKET_MAX_MUL);
        double u = Math.min(1.0, burn / (double) ArrowKind.ROCKET_RAMP);
        return ign + (max - ign) * (1 - (1 - u) * (1 - u));
    }

    private static void rocketFlight(ServerLevel level, FakePlayer p, Vec3 at, List<Entity> spawned, Ear ear) {
        p.moveTo(at.x - 2, at.y, at.z);
        int ign0 = EffectArrow.ignitedForTest;
        ear.clear();
        EffectArrow a = rocket(level, p, at, true, spawned);
        double[] speed = new double[72];
        byte[] state = new byte[72];
        int ignAt10 = -1, ignAt11 = -1;
        boolean noGravity = false, straight = true;
        for (int t = 1; t <= 71 && !a.isRemoved(); t++) {
            step(a, at);
            Vec3 v = a.getDeltaMovement();
            speed[t] = v.length();
            state[t] = a.rocketState();
            if (t == 1) noGravity = a.isNoGravity();
            if (t == 10) ignAt10 = EffectArrow.ignitedForTest;
            if (t == 11) ignAt11 = EffectArrow.ignitedForTest;
            if (t >= 2 && t <= 70 && Math.abs(v.y) > 1e-6) straight = false;
        }
        double drag = 0.99, v0 = 3.0, ign = v0 * Math.pow(drag, 10);
        boolean armed = state[1] == EffectArrow.ROCKET_ARMED && noGravity && Math.abs(a.rocketV0() - v0) < 1e-3;
        boolean waits = state[10] == EffectArrow.ROCKET_ARMED && ignAt10 == ign0 && Math.abs(speed[10] - ign) < 0.02;
        boolean lit = state[11] == EffectArrow.ROCKET_BURNING && ignAt11 == ign0 + 1 && ear.has("rtshop:arrow.rocket.ignite", (float) (ArrowKind.ROCKET_HEAR / 16.0));
        boolean ramps = Math.abs(speed[11] - ramp(v0, ign, 1) * drag) < 0.02 && Math.abs(speed[25] - ramp(v0, ign, 15) * drag) < 0.02
                && Math.abs(speed[40] - 12.0 * drag) < 0.02 && Math.abs(speed[70] - 12.0 * drag) < 0.02;
        boolean gentle = ramp(v0, ign, 5) < 6.0 && speed[15] < speed[25] && speed[25] < speed[40];   // 0.25초 뒤에도 가장 빠를 때의 절반이 안 됨 (천천히 붙다 빨라짐)
        // 4.4.0 (18:17 답 「가」): 힘 (피해 ×2 · 꿰뚫음 · 방어 무시) 은 빠르기가 절반쯤 오르면 가득 — 쏜 뒤 약 1초 · 78칸 (전에는 2초 · 300칸)
        int full = -1;
        double went = 0;
        for (int t = 1; t <= 70; t++) {
            double cmd = speed[t] / drag;
            went += cmd;
            if (full < 0 && EffectArrow.rocketPower(cmd, v0) >= 1.0) {
                full = t;
                break;
            }
        }
        boolean early = full >= 17 && full <= 21 && went >= 60 && went <= 85;
        boolean spent = state[70] == EffectArrow.ROCKET_BURNING && state[71] == EffectArrow.ROCKET_SPENT && !a.isNoGravity()
                && ear.has("rtshop:arrow.rocket.fizzle", (float) (ArrowKind.ROCKET_HIT_HEAR / 16.0));
        SelfTest.check("4.4.0 rocket arrow (full draw): no gravity from the shot, ignites after 0.5 s (a 96-block whoosh), then takes 1.5 s to reach 4 × the shot's speed "
                        + "(slow at first) and flies straight until 3 s after ignition, then falls like an arrow; its full power (× 2) comes about 1 s and 78 blocks after the shot",
                armed && waits && lit && ramps && gentle && straight && spent && early,
                armed + " " + waits + " " + lit + " " + ramps + " " + gentle + " " + straight + " " + spent + " " + early + String.format(" · speed t10 %.3f t11 %.3f t25 %.3f t40 %.3f t70 %.3f",
                        speed[10], speed[11], speed[25], speed[40], speed[70]) + String.format(" · full power at tick %d, %.1f blocks", full, went) + " · " + ear);
        // 끝까지 당기지 않았으면 (치명 아님) 보통 화살
        EffectArrow weak = rocket(level, p, at.add(0, 3, 0), false, spawned);
        int ign1 = EffectArrow.ignitedForTest;
        for (int t = 1; t <= 15 && !weak.isRemoved(); t++) step(weak, at.add(0, 3, 0));
        boolean plain = weak.rocketState() == EffectArrow.ROCKET_NONE && EffectArrow.ignitedForTest == ign1 && weak.getDeltaMovement().y < -0.3;
        // 서버가 움직이지 않는 곳으로 날아가면 「피식」 꺼져 사라짐 (공중에 멈춰 있지 않게)
        int fz = EffectArrow.fizzledForTest;
        EffectArrow far = new EffectArrow(level, p, ArrowKind.ROCKET);
        BlockPos spawn = level.getSharedSpawnPos();
        far.setPos(spawn.getX() + 30000.5, at.y, spawn.getZ() + 30000.5);
        far.setDeltaMovement(new Vec3(3.0, 0, 0));
        far.setCritArrow(true);
        far.tick();
        boolean fizzles = far.isRemoved() && EffectArrow.fizzledForTest == fz + 1;
        // 세계를 다시 불러온 로켓은 다 탄 것으로 (공중에서 갑자기 날아가지 않게)
        EffectArrow b = rocket(level, p, at.add(0, 6, 0), true, spawned);
        for (int t = 1; t <= 20; t++) step(b, at.add(0, 6, 0));
        CompoundTag tag = new CompoundTag();
        b.saveWithoutId(tag);
        EffectArrow re = new EffectArrow(EffectArrows.EFFECT_ARROW.get(), level);
        re.load(tag);
        boolean reload = b.rocketState() == EffectArrow.ROCKET_BURNING && re.kind() == ArrowKind.ROCKET && re.rocketState() == EffectArrow.ROCKET_SPENT && !re.isNoGravity();
        SelfTest.check("4.4.0 rocket arrow: not fully drawn it is a plain arrow (no ignition, gravity); flying into a place the server doesn't move it fizzles out; reloaded from a save it is burnt out",
                plain && fizzles && reload, plain + " " + fizzles + " " + reload + " · weak " + weak.rocketState() + " " + weak.getDeltaMovement());
    }

    private static void rocketHits(ServerLevel level, FakePlayer p, Vec3 at, List<Entity> spawned, List<BlockPos> placed, Ear ear) {
        // 몹: 가장 빠를 때 피해 ×2 (끝까지 당긴 보통 화살 6 → 12) · 몸에 맞는 소리 (가장 셈) · 가까이 있으면 알림 없음
        p.moveTo(at.x - 2, at.y, at.z);
        EffectArrow a = topRocket(level, p, at, spawned);
        Mob pig = target(level, EntityType.PIG, at.x + 5, at.y - 0.45, at.z, spawned);
        int conf = EffectArrow.confirmedForTest;
        ear.clear();
        step(a, at);
        boolean pigOk = Math.abs(lost(pig) - 12F) < 1e-3 && "flesh_3".equals(EffectArrow.lastRocketHitForTest)
                && ear.has("rtshop:arrow.rocket.hit_flesh_3", (float) (ArrowKind.ROCKET_HIT_HEAR / 16.0)) && EffectArrow.confirmedForTest == conf;
        // 꿰뚫음: 가장 빠를 때 셋까지 (넷째는 무사)
        Vec3 at2 = at.add(0, 0, 3);
        EffectArrow b = topRocket(level, p, at2, spawned);
        Mob[] row = new Mob[4];
        for (int i = 0; i < 4; i++) row[i] = target(level, EntityType.PIG, at2.x + 2 + 2 * i, at2.y - 0.45, at2.z, spawned);
        step(b, at2);
        int hit = 0;
        for (Mob m : row) if (lost(m) > 0) hit++;
        boolean pierce = hit == 3 && lost(row[3]) == 0 && Math.abs(lost(row[2]) - 12F) < 1e-3;
        // 보스 × 0.75 (12 → 9) — 파티 설정의 보스 목록에 잠깐 넣은 소
        String cow = "minecraft:cow";
        boolean added = PartyConfig.get().bosses.add(cow);
        float bossLost;
        try {
            Vec3 at3 = at.add(0, 0, 6);
            EffectArrow c = topRocket(level, p, at3, spawned);
            Mob boss = target(level, EntityType.COW, at3.x + 5, at3.y - 0.7, at3.z, spawned);
            step(c, at3);
            bossLost = lost(boss);
        } finally {
            if (added) PartyConfig.get().bosses.remove(cow);
        }
        // 방어 10 인 좀비: 가장 빠를 때 방어를 75% 만 셈
        Vec3 at4 = at.add(0, 0, 9);
        EffectArrow d = topRocket(level, p, at4, spawned);
        Mob zombie = target(level, EntityType.ZOMBIE, at4.x + 5, at4.y - 0.975, at4.z, spawned);
        zombie.getAttribute(Attributes.ARMOR).setBaseValue(10);
        step(d, at4);
        float keepArmor = (float) (1 - ArrowKind.ROCKET_ARMOR_IGNORE);
        float expect = CombatRules.getDamageAfterAbsorb(ArrowEvents.armorScaled(12F, 10F, 0F, keepArmor), 10F, 0F);
        float plain = CombatRules.getDamageAfterAbsorb(12F, 10F, 0F);
        boolean armor = ArrowKind.ROCKET_ARMOR_IGNORE == 0.35 && Math.abs(lost(zombie) - expect) < 0.02F && lost(zombie) > plain + 1F && ArrowEvents.armorScaled(12F, 0F, 0F, keepArmor) == 12F
                && ArrowEvents.armorScaled(12F, 10F, 0F, 1F) == 12F;
        SelfTest.check("4.4.0 rocket arrow at top speed: twice the damage of a fully drawn arrow (6 → 12) with the flesh hit sound, through up to three targets (the fourth is spared), "
                        + "bosses take × 0.75 (9) and armor counts only 65 % (35 % ignored)",
                pigOk && pierce && Math.abs(bossLost - 9F) < 1e-3 && armor,
                pigOk + " · pig −" + lost(pig) + " " + EffectArrow.lastRocketHitForTest + " · pierce " + hit + " (4th −" + lost(row[3]) + ") · boss −" + bossLost
                        + " · armor −" + lost(zombie) + " (expect " + expect + ", plain " + plain + ")");
        // 4.4.0 (18:17 답 「가」): 점화 뒤 0.55초 (쏜 뒤 약 1초) 면 벌써 ×2 (12) · 점화 직후 (점화 뒤 3틱) 는 힘을 따라 (6 × 1.38 → 9)
        Vec3 at7 = at.add(0, 0, 18);
        EffectArrow mid = rocket(level, p, at7, true, spawned);
        step(mid, at7);
        mid.setCritArrow(false);
        for (int t = 2; t <= 20; t++) step(mid, at7);
        Mob pm = target(level, EntityType.PIG, at7.x + 5, at7.y - 0.45, at7.z, spawned);
        step(mid, at7);
        Vec3 at8 = at.add(0, 0, 21);
        EffectArrow young = rocket(level, p, at8, true, spawned);
        step(young, at8);
        young.setCritArrow(false);
        for (int t = 2; t <= 12; t++) step(young, at8);
        Mob py = target(level, EntityType.PIG, at8.x + 3, at8.y - 0.45, at8.z, spawned);
        step(young, at8);
        double ign = 3.0 * Math.pow(0.99, 10);
        float youngExpect = (float) Math.ceil(6.0 * (1 + EffectArrow.rocketPower(ramp(3.0, ign, 3), 3.0)) - 1e-6);
        boolean early = Math.abs(lost(pm) - 12F) < 1e-3 && Math.abs(lost(py) - youngExpect) < 1e-3 && youngExpect > 6F && youngExpect < 12F;
        SelfTest.check("4.4.0 rocket arrow: already × 2 (12) about 1 s after the shot (half-way up to top speed), and in between it grows with its power (just after ignition 6 → "
                        + (int) youngExpect + ")", early, "1 s −" + lost(pm) + " · just lit −" + lost(py) + " (expect " + youngExpect + ")");
        // 블록: 재질마다 소리 · 꽂히면 남은 불을 뿜다 꺼짐
        Vec3 at5 = at.add(0, 0, 12);
        BlockPos wall = BlockPos.containing(at5.x + 6, at5.y, at5.z);
        EffectArrow w = topRocket(level, p, at5, spawned);
        block(level, wall, Blocks.STONE, placed);
        ear.clear();
        step(w, at5);
        boolean wallOk = w.stuck() && w.rocketState() == EffectArrow.ROCKET_SPENT && "stone_3".equals(EffectArrow.lastRocketHitForTest)
                && ear.has("rtshop:arrow.rocket.hit_stone_3", (float) (ArrowKind.ROCKET_HIT_HEAR / 16.0)) && ear.has("rtshop:arrow.rocket.sputter", (float) (ArrowKind.ROCKET_HIT_HEAR / 16.0));
        BlockPos m = wall.above(3);
        int[] got = new int[7];
        net.minecraft.world.level.block.Block[] kinds = {Blocks.OAK_PLANKS, Blocks.STONE, Blocks.IRON_BLOCK, Blocks.DIRT, Blocks.SAND, Blocks.WHITE_WOOL, Blocks.GLASS};
        for (int i = 0; i < kinds.length; i++) {
            block(level, m, kinds[i], placed);
            got[i] = EffectArrow.material(level, m, null);
        }
        boolean blocks = got[0] == 1 && got[1] == 2 && got[2] == 3 && got[3] == 4 && got[4] == 4 && got[5] == 4 && got[6] == 2;
        boolean mobs = EffectArrow.material(EntityType.PIG.create(level)) == 0 && EffectArrow.material(EntityType.IRON_GOLEM.create(level)) == 3
                && EffectArrow.material(EntityType.SLIME.create(level)) == 4;
        // 멀리서 (48칸 밖) 맞히면 쏜 사람에게 작은 알림
        Vec3 at6 = at.add(0, 0, 15);
        p.moveTo(at6.x - 60, at6.y, at6.z);
        EffectArrow f = topRocket(level, p, at6, spawned);
        Mob far = target(level, EntityType.PIG, at6.x + 5, at6.y - 0.45, at6.z, spawned);
        int conf2 = EffectArrow.confirmedForTest;
        step(f, at6);
        boolean confirm = lost(far) > 0 && EffectArrow.confirmedForTest == conf2 + 1;
        p.moveTo(at.x - 2, at.y, at.z);
        SelfTest.check("4.4.0 rocket arrow hit sounds by what it hits (flesh · wood · stone · metal · soft) and strength; stuck in a block it sputters out; "
                        + "a hit more than 48 blocks away is confirmed to the shooter",
                wallOk && blocks && mobs && confirm,
                wallOk + " " + EffectArrow.lastRocketHitForTest + " · blocks " + java.util.Arrays.toString(got) + " · mobs " + mobs + " · confirm " + confirm);
    }

    // ------------------------------------------------------------------ 지뢰

    private static void mine(ServerLevel level, FakePlayer p, BlockPos m0, List<Entity> spawned, List<BlockPos> placed, Ear ear) {
        p.moveTo(m0.getX() - 20, m0.getY(), m0.getZ());
        for (int dx = -5; dx <= 5; dx++) for (int dz = -5; dz <= 5; dz++) block(level, m0.offset(dx, -1, dz), Blocks.STONE, placed);
        // 묻을 자리: 바닥 윗면은 그 자리 · 위가 막혔으면 안 됨 · 벽이면 그 아래 4칸 안의 바닥 · 바닥이 없으면 안 됨
        BlockHitResult top = new BlockHitResult(new Vec3(m0.getX() + 0.3, m0.getY(), m0.getZ() + 0.6), Direction.UP, m0.below(), false);
        Vec3 s1 = EffectArrow.mineSpot(level, top);
        block(level, m0, Blocks.STONE, placed);
        Vec3 s2 = EffectArrow.mineSpot(level, top);
        level.setBlock(m0, Blocks.AIR.defaultBlockState(), 2);
        BlockPos w = m0.offset(3, 1, 0);
        block(level, w, Blocks.STONE, placed);
        Vec3 s3 = EffectArrow.mineSpot(level, new BlockHitResult(new Vec3(w.getX(), w.getY() + 0.5, w.getZ() + 0.5), Direction.WEST, w, false));
        BlockPos hi = m0.offset(-3, 6, 0);
        block(level, hi, Blocks.STONE, placed);
        Vec3 s4 = EffectArrow.mineSpot(level, new BlockHitResult(new Vec3(hi.getX() + 1, hi.getY() + 0.5, hi.getZ() + 0.5), Direction.EAST, hi, false));
        boolean spots = s1 != null && Math.abs(s1.x - (m0.getX() + 0.3)) < 1e-6 && Math.abs(s1.y - m0.getY()) < 1e-6 && Math.abs(s1.z - (m0.getZ() + 0.6)) < 1e-6
                && s2 == null && s3 != null && Math.abs(s3.y - m0.getY()) < 1e-6 && Math.abs(s3.x - (w.getX() - 0.3)) < 1e-6 && s4 == null;
        // 쏘아 묻기 (블록은 그대로)
        EffectArrow ma = new EffectArrow(level, p, ArrowKind.MINE);
        ma.setPos(m0.getX() + 0.5, m0.getY() + 2.5, m0.getZ() + 0.5);
        ma.setDeltaMovement(new Vec3(0, -2, 0));
        ma.setCritArrow(false);
        level.addFreshEntity(ma);
        spawned.add(ma);
        for (int i = 0; i < 6 && !ma.isRemoved(); i++) ma.tick();
        List<ArrowMine> found = level.getEntitiesOfClass(ArrowMine.class, new AABB(m0).inflate(1.5));
        spawned.addAll(found);
        ArrowMine mine = found.isEmpty() ? null : found.get(0);
        boolean buried = ma.isRemoved() && found.size() == 1 && mine != null && Math.abs(mine.getY() - m0.getY()) < 1e-6 && Math.abs(mine.getX() - (m0.getX() + 0.5)) < 0.05
                && Math.abs(mine.getZ() - (m0.getZ() + 0.5)) < 0.05 && p.getUUID().equals(mine.owner()) && level.getBlockState(m0.below()).is(Blocks.STONE);
        SelfTest.check("4.4.0 mine arrow: buried where it hits the ground (not under a block), from a wall onto the floor up to 4 below, nowhere without a floor; the blocks stay as they are",
                spots && buried, spots + " " + buried + " · " + s1 + " " + s2 + " " + s3 + " " + s4 + " · mines " + found.size());
        if (mine == null) return;
        // 1초 뒤부터: 밟은 적 14 · 둘레 2.5칸 안의 적 7 · 동물 · 멀리 있는 것은 무사 · 「쾅」 64칸
        Mob step = target(level, EntityType.SPIDER, mine.getX(), mine.getY(), mine.getZ(), spawned);
        Mob near = target(level, EntityType.SPIDER, mine.getX() + 2.0, mine.getY(), mine.getZ(), spawned);
        Mob away = target(level, EntityType.SPIDER, mine.getX() - 3.6, mine.getY(), mine.getZ(), spawned);
        Mob pig = target(level, EntityType.PIG, mine.getX(), mine.getY(), mine.getZ() + 1.5, spawned);
        int blown = ArrowMine.blownForTest;
        mine.tick();
        boolean waits = !mine.isRemoved() && !mine.armed() && lost(step) == 0 && ArrowMine.blownForTest == blown;
        mine.setAgeForTest(ArrowKind.MINE_ARM - 1);
        ear.clear();
        mine.tick();
        boolean blew = mine.isRemoved() && ArrowMine.blownForTest == blown + 1 && Math.abs(lost(step) - 14F) < 1e-3 && Math.abs(lost(near) - 7F) < 1e-3
                && lost(away) == 0 && lost(pig) == 0 && ear.has("minecraft:entity.generic.explode", ArrowKind.BLAST_SOUND_VOLUME)
                && level.getBlockState(m0.below()).is(Blocks.STONE);
        // 누구에게 터지나: 적 · 나를 노리는 몹은 예, 나 · 동물은 아님
        ArrowMine probe = new ArrowMine(level, new Vec3(m0.getX() + 0.5, m0.getY(), m0.getZ() + 0.5), p);
        Mob wolf = EntityType.WOLF.create(level);
        wolf.setTarget(p);
        boolean who = probe.target(level, EntityType.SPIDER.create(level)) && probe.target(level, wolf) && !probe.target(level, p)
                && !probe.target(level, EntityType.PIG.create(level)) && !probe.target(level, EntityType.WOLF.create(level));
        // 보스는 절반 (7) 이고 밀리지 않음 — 파티 설정의 보스 목록에 잠깐 넣은 좀비
        String zid = "minecraft:zombie";
        boolean added = PartyConfig.get().bosses.add(zid);
        float bossLost;
        double bossPush;
        try {
            ArrowMine bm = new ArrowMine(level, new Vec3(m0.getX() + 0.5, m0.getY(), m0.getZ() - 2.5), p);
            level.addFreshEntity(bm);
            spawned.add(bm);
            Mob bz = target(level, EntityType.ZOMBIE, bm.getX(), bm.getY(), bm.getZ(), spawned);
            bz.getAttribute(Attributes.ARMOR).setBaseValue(0);
            bm.setAgeForTest(ArrowKind.MINE_ARM);
            bm.tick();
            bossLost = lost(bz);
            bossPush = bz.getDeltaMovement().length();
        } finally {
            if (added) PartyConfig.get().bosses.remove(zid);
        }
        SelfTest.check("4.4.0 mine: armed after 1 s, an enemy stepping on it takes 14 and enemies within 2.5 blocks 7 (animals · the owner never set it off), "
                        + "bosses take half without being pushed, the blast is heard 64 blocks away and blocks stay",
                waits && blew && who && Math.abs(bossLost - 7F) < 1e-3 && bossPush < 1e-6,
                waits + " " + blew + " " + who + " · step −" + lost(step) + " near −" + lost(near) + " away −" + lost(away) + " pig −" + lost(pig)
                        + " · boss −" + bossLost + " push " + bossPush);
        // 한 사람 넷까지 (다섯째를 묻으면 가장 오래된 것이 사라짐) · 3분 · 바닥이 없어지면 사라짐
        UUID me = p.getUUID();
        int before = ArrowMine.countForTest(me);
        List<ArrowMine> five = new ArrayList<>();
        long now = level.getGameTime();
        for (int i = 0; i < 5; i++) {
            ArrowMine mm = new ArrowMine(level, new Vec3(m0.getX() - 3 + 1.5 * i, m0.getY(), m0.getZ() + 3.5), p);
            mm.setPlacedAtForTest(now + i);
            level.addFreshEntity(mm);
            spawned.add(mm);
            five.add(mm);
        }
        for (ArrowMine mm : five) mm.tick();
        int count = ArrowMine.countForTest(me);
        for (ArrowMine mm : five) if (!mm.isRemoved()) mm.tick();
        boolean four = before == 0 && count == ArrowKind.MINE_MAX && five.get(0).isRemoved() && five.subList(1, 5).stream().noneMatch(Entity::isRemoved);
        ArrowMine old = five.get(1);
        old.setAgeForTest(ArrowKind.MINE_LIFE);
        old.tick();
        ArrowMine fl = five.get(2);
        BlockPos under = BlockPos.containing(fl.getX(), fl.getY() - 0.05, fl.getZ());
        level.setBlock(under, Blocks.AIR.defaultBlockState(), 2);
        fl.setAgeForTest(9);
        fl.tick();
        boolean life = old.isRemoved() && ArrowKind.MINE_LIFE == 3600 && fl.isRemoved() && !five.get(3).isRemoved() && ArrowMine.countForTest(me) == 2;
        SelfTest.check("4.4.0 mine: up to four per person (a fifth makes the oldest crumble), each lasts 3 minutes, and one whose floor is gone disappears",
                four && life, four + " " + life + " · before " + before + " · count " + count + " → " + ArrowMine.countForTest(me));
    }

    // ------------------------------------------------------------------ 도탄

    private static void ricochet(ServerLevel level, FakePlayer p, BlockPos r0, List<Entity> spawned, List<BlockPos> placed) {
        for (int yy = -5; yy <= 1; yy++) {
            for (int dz = -1; dz <= 1; dz++) {
                block(level, r0.offset(3, yy, dz), Blocks.STONE, placed);
                block(level, r0.offset(-3, yy, dz), Blocks.STONE, placed);
            }
        }
        EffectArrow a = new EffectArrow(level, p, ArrowKind.RICOCHET);
        a.setPos(r0.getX() + 0.5, r0.getY() + 0.5, r0.getZ() + 0.5);
        a.setDeltaMovement(new Vec3(2.0, 0, 0));
        a.setCritArrow(false);
        level.addFreshEntity(a);
        spawned.add(a);
        int b0 = EffectArrow.bouncedForTest;
        double ratio = -1;
        boolean back = false;
        int ticks = 0;
        for (int i = 0; i < 40 && !a.isRemoved() && !a.stuck(); i++) {
            Vec3 vb = a.getDeltaMovement();
            int bb = EffectArrow.bouncedForTest;
            a.tick();
            ticks++;
            if (EffectArrow.bouncedForTest == bb + 1 && ratio < 0) {
                // 4.5.2: 튕긴 틱은 그 자리에 머물고 (방향만), 다음 틱에 튕긴 빠르기로 — 실을 빠르기로 잰다
                Vec3 out = a.pendingBounceForTest() != null ? a.pendingBounceForTest() : a.getDeltaMovement();
                ratio = out.length() / vb.length();
                back = out.x < 0;
            }
        }
        boolean ok = EffectArrow.bouncedForTest == b0 + 2 && a.stuck() && a.bouncesLeft() == 0 && ratio > 0.80 && ratio < 0.88 && back
                && ArrowKind.RICOCHET_BOUNCES == 2 && ArrowKind.RICOCHET_KEEP == 0.85;
        SelfTest.check("4.4.0 ricochet arrow: bounces off walls twice (mirrored, keeping 85 % of its speed each time), then sticks like an arrow",
                ok, "bounces " + (EffectArrow.bouncedForTest - b0) + " · stuck " + a.stuck() + " · left " + a.bouncesLeft() + String.format(" · speed × %.3f", ratio)
                        + " · back " + back + " · ticks " + ticks);

        // 4.5.2 (사용자 12-10 17:49 「도탄 화살의 판정도 이상한 것 같아」): 튕긴 바로 앞 (첫 틱 거리 안) 의 몹도 맞음 — 전에는 튕긴 틱의 남은 움직임을
        // 바닐라가 맞음 · 막힘을 살피지 않고 옮겨 지나쳤음. 비스듬히 벽에 맞혀, 들어오는 길에는 없고 튕겨 나가는 길 1칸 앞에 선 좀비
        net.minecraft.world.entity.monster.Zombie z = new net.minecraft.world.entity.monster.Zombie(level);
        z.moveTo(r0.getX() + 2.0, r0.getY(), r0.getZ() + 2.25, 0, 0);
        z.setNoAi(true);
        z.setSilent(true);
        level.addFreshEntity(z);
        spawned.add(z);
        float hp0 = z.getHealth();
        EffectArrow b = new EffectArrow(level, p, ArrowKind.RICOCHET);
        b.setPos(r0.getX() + 0.5, r0.getY() + 0.6, r0.getZ() + 0.5);
        b.setDeltaMovement(new Vec3(2.0, 0, 1.0));
        b.setNoGravity(true);
        b.setCritArrow(false);
        level.addFreshEntity(b);
        spawned.add(b);
        int bounceTick = -1, hitTick = -1;
        for (int i = 0; i < 12 && !b.isRemoved() && !b.stuck(); i++) {
            int bb = EffectArrow.bouncedForTest;
            b.tick();
            if (EffectArrow.bouncedForTest > bb && bounceTick < 0) bounceTick = i;
            if (z.getHealth() < hp0 && hitTick < 0) hitTick = i;
        }
        // 튕긴 도탄은 쏜 사람을 맞히지 않음 (되돌아와도) · 튕기기 전에는 바닐라 그대로
        boolean spareOwner = !b.canHitForTest(p);
        SelfTest.check("4.5.2 ricochet arrow: a mob standing right on the path out of a bounce is hit (the move after a bounce is checked like any other), "
                        + "and a bounced ricochet never hits its shooter",
                bounceTick >= 0 && hitTick > bounceTick && hitTick <= bounceTick + 2 && z.getHealth() < hp0 && spareOwner,
                "bounce at tick " + bounceTick + " · hit at tick " + hitTick + " · zombie " + hp0 + " → " + z.getHealth() + " · spares owner " + spareOwner);
    }

    // ------------------------------------------------------------------ 산탄

    private static EffectArrow scatterShot(ServerLevel level, FakePlayer p, Vec3 at, List<Entity> spawned) {
        EffectArrow a = new EffectArrow(level, p, ArrowKind.SCATTER);
        a.setPos(at.x, at.y, at.z);
        a.setDeltaMovement(new Vec3(3.0, 0, 0));
        a.setCritArrow(false);
        a.setBaseDamage(2.0);
        level.addFreshEntity(a);
        spawned.add(a);
        a.tick();
        return a;
    }

    private static List<ScatterPellet> pellets(ServerLevel level, Vec3 at, List<Entity> spawned) {
        List<ScatterPellet> l = level.getEntitiesOfClass(ScatterPellet.class, new AABB(at, at).inflate(6));
        spawned.addAll(l);
        return l;
    }

    private static void scatter(ServerLevel level, FakePlayer p, Vec3 s0, List<Entity> spawned) {
        // 여덟 알이 12° 안으로 (한 알 30%) · 18칸 밖에서 사라짐
        p.moveTo(s0.x - 1, s0.y, s0.z);
        int sc0 = EffectArrow.scatteredForTest;
        EffectArrow a = scatterShot(level, p, s0, spawned);
        List<ScatterPellet> ps = pellets(level, s0, spawned);
        Vec3 dir = new Vec3(3.0 * 0.99, -0.05, 0).normalize();
        double maxAng = 0;
        Set<Long> dirs = new HashSet<>();
        boolean dmg = true;
        for (ScatterPellet q : ps) {
            Vec3 v = q.getDeltaMovement();
            maxAng = Math.max(maxAng, Math.toDegrees(Math.acos(Math.max(-1, Math.min(1, v.normalize().dot(dir))))));
            dirs.add(Math.round(v.normalize().y * 200) * 1000 + Math.round(v.normalize().z * 200));
            dmg &= Math.abs(q.getBaseDamage() - 2.0 * ArrowKind.SCATTER_DAMAGE) < 1e-6 && Math.abs(v.length() - 3.0 * 0.99) < 0.01;
        }
        Vec3 burst = new Vec3(s0.x + 3, s0.y, s0.z);
        double far = 0;
        for (int t = 0; t < 14; t++) {
            for (ScatterPellet q : ps) {
                if (q.isRemoved()) continue;
                q.tick();
                if (!q.isRemoved()) far = Math.max(far, q.position().distanceTo(burst));
            }
        }
        boolean gone = ps.stream().allMatch(Entity::isRemoved);
        boolean burstOk = a.isRemoved() && EffectArrow.scatteredForTest == sc0 + 1 && ps.size() == ArrowKind.SCATTER_PELLETS && maxAng <= ArrowKind.SCATTER_CONE / 2.0 + 0.05
                && dirs.size() >= 5 && dmg && gone && far <= ArrowKind.SCATTER_RANGE + 0.01 && far > 14;
        SelfTest.check("4.4.0 scatter arrow: right after the shot it bursts into eight pellets within 12° (30 % damage each) that fade beyond 18 blocks",
                burstOk, "pellets " + ps.size() + String.format(" · widest %.2f°", maxAng) + " · directions " + dirs.size() + " · damage/speed " + dmg
                        + String.format(" · reach %.2f", far) + " · gone " + gone);
        // 몹: 여러 알이 무적을 무시하고 들어가고, 한 번만 크게 밀리며 (조금 뜸) 느림 II 1초
        Vec3 s1 = s0.add(0, 0, 6);
        p.moveTo(s1.x - 1, s1.y, s1.z);
        Mob pig = target(level, EntityType.PIG, s1.x + 4, s1.y - 0.45, s1.z, spawned);
        int push0 = ScatterPellet.pushedForTest;
        scatterShot(level, p, s1, spawned);
        List<ScatterPellet> ps2 = pellets(level, s1, spawned);
        for (int t = 0; t < 4; t++) for (ScatterPellet q : ps2) if (!q.isRemoved()) q.tick();
        MobEffectInstance slow = pig.getEffect(MobEffects.MOVEMENT_SLOWDOWN);
        Vec3 pv = pig.getDeltaMovement();
        boolean mob = ScatterPellet.pushedForTest == push0 + 1 && lost(pig) >= 10F && slow != null && slow.getAmplifier() == ArrowKind.SCATTER_SLOW_AMP
                && slow.getDuration() == ArrowKind.SCATTER_SLOW_TICKS && Math.abs(pv.y - ArrowKind.SCATTER_LIFT) < 0.02 && pv.x > 0.6;
        // 보스: 밀리지 않고 느려지지 않으며 한 알 피해 절반 (2 → 1)
        String cow = "minecraft:cow";
        boolean added = PartyConfig.get().bosses.add(cow);
        float bossLost;
        boolean bossCalm;
        try {
            Vec3 s2 = s0.add(0, 0, 12);
            p.moveTo(s2.x - 1, s2.y, s2.z);
            Mob boss = target(level, EntityType.COW, s2.x + 4, s2.y - 0.7, s2.z, spawned);
            int push1 = ScatterPellet.pushedForTest;
            scatterShot(level, p, s2, spawned);
            List<ScatterPellet> ps3 = pellets(level, s2, spawned);
            for (int t = 0; t < 4; t++) for (ScatterPellet q : ps3) if (!q.isRemoved()) q.tick();
            bossLost = lost(boss);
            bossCalm = ScatterPellet.pushedForTest == push1 && boss.getEffect(MobEffects.MOVEMENT_SLOWDOWN) == null && Math.abs(boss.getDeltaMovement().y) < 1e-6;
        } finally {
            if (added) PartyConfig.get().bosses.remove(cow);
        }
        boolean bossOk = bossCalm && bossLost >= 5F && bossLost <= 8F && Math.abs(bossLost - Math.round(bossLost)) < 1e-3;
        SelfTest.check("4.4.0 scatter pellets ignore a mob's short invulnerability, push it hard once per shot (lifting it a little) with Slowness II for 1 s; "
                        + "bosses aren't pushed or slowed and take half",
                mob && bossOk, mob + " " + bossOk + " · pig −" + lost(pig) + " slow " + slow + " push " + pv + " · boss −" + bossLost + " calm " + bossCalm);
    }

    // ------------------------------------------------------------------ 폭발 화살 소리

    private static void blast(ServerLevel level, FakePlayer p, Vec3 b0, List<Entity> spawned, Ear ear) {
        p.moveTo(b0.x - 1, b0.y, b0.z);
        Mob pig = target(level, EntityType.PIG, b0.x + 3, b0.y - 0.45, b0.z, spawned);
        EffectArrow a = new EffectArrow(level, p, ArrowKind.BLAST);
        a.setPos(b0.x, b0.y, b0.z);
        a.setDeltaMovement(new Vec3(2.0, 0, 0));
        a.setCritArrow(false);
        level.addFreshEntity(a);
        spawned.add(a);
        ear.clear();
        for (int i = 0; i < 5 && !a.isRemoved(); i++) a.tick();
        boolean ok = a.isRemoved() && lost(pig) > 0 && ArrowKind.BLAST_SOUND_VOLUME == 4.0F && ear.has("minecraft:entity.generic.explode", 4.0F);
        SelfTest.check("4.4.0 blast arrow: the explosion is heard up to 64 blocks away (volume 4, like TNT — 16 before)", ok, a.isRemoved() + " · pig −" + lost(pig) + " · " + ear);
    }

    // ------------------------------------------------------------------ 몸에 꽂힌 화살 · 당기는 화살

    private static void looks(FakePlayer p) {
        UUID id = p.getUUID();
        p.setArrowCount(0);
        StuckArrows.reconcileForTest(p);
        p.setArrowCount(1);
        StuckArrows.hitForTest(p, ArrowKind.ROCKET);
        boolean c1 = StuckArrows.reconcileForTest(p);
        List<Integer> l1 = StuckArrows.listForTest(id);
        p.setArrowCount(2);
        StuckArrows.reconcileForTest(p);
        List<Integer> l2 = StuckArrows.listForTest(id);
        boolean same = !StuckArrows.reconcileForTest(p);
        p.setArrowCount(1);
        StuckArrows.reconcileForTest(p);
        List<Integer> l3 = StuckArrows.listForTest(id);
        p.setArrowCount(0);
        StuckArrows.reconcileForTest(p);
        List<Integer> l4 = StuckArrows.listForTest(id);
        int r = ArrowKind.ROCKET.ordinal();
        boolean stuck = c1 && l1.equals(List.of(r)) && l2.equals(List.of(r, -1)) && same && l3.equals(List.of(r)) && l4.isEmpty();
        SelfTest.check("4.4.0 arrows stuck in a player's body: which effect arrow each one is, in order (the newest falls out first), is remembered and sent to those watching",
                stuck, c1 + " " + l1 + " → " + l2 + " · same " + same + " → " + l3 + " → " + l4);
        // 활을 당기기 시작하면 쥔 화살을 보는 사람들에게 (화면 쪽이 활에 그 화살 그림을 덧그림) — 멈추면 지움, 보통 화살은 보내지 않음
        p.getInventory().clearContent();
        ItemStack bow = new ItemStack(Items.BOW);
        p.setItemInHand(InteractionHand.MAIN_HAND, bow);
        p.getInventory().setItem(9, new ItemStack(EffectArrows.item(ArrowKind.SCATTER), 8));
        ForgeEventFactory.onItemUseStart(p, bow, 72000);
        Integer d1 = StuckArrows.drawingForTest(id);
        ForgeEventFactory.onUseItemStop(p, bow, 71990);
        Integer d2 = StuckArrows.drawingForTest(id);
        p.getInventory().setItem(9, new ItemStack(Items.ARROW, 8));
        ForgeEventFactory.onItemUseStart(p, bow, 72000);
        Integer d3 = StuckArrows.drawingForTest(id);
        ForgeEventFactory.onUseItemStop(p, bow, 71990);
        boolean draw = d1 != null && d1 == ArrowKind.SCATTER.ordinal() && d2 == null && d3 == null;
        SelfTest.check("4.4.0 drawing a bow with an effect arrow tells those watching which arrow it is (their screen draws it on the bow); stopping clears it; plain arrows send nothing",
                draw, d1 + " → " + d2 + " · plain " + d3);
    }
}
