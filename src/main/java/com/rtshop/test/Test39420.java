package com.rtshop.test;

import com.rtshop.land.CastlePlots;
import com.rtshop.land.LandData;
import com.rtshop.land.LandManager;
import com.rtshop.land.Mounts;
import com.rtshop.land.ZoneCreatures;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.animal.horse.Horse;
import net.minecraft.world.entity.monster.hoglin.Hoglin;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.entity.living.BabyEntitySpawnEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * 3.94.20 자체 점검:
 * BR-1 (사용자 12-06 11:48 "마을 안에서 동물을 교배시켜서 나온 생물이 사라지지 않게 해줘."): 마을 공용 구역에서 내 말 둘을 교배하면 망아지가 남고
 * (교배 표시 · 먹인 사람의 것 · 길들이기는 바닐라 그대로), 먹인 사람은 마을에서 끌고 갈 수 있다. 교배가 아닌 새끼 · 야생 부모 · 몬스터의 새끼는 그대로.
 * OP-1 (11:54 "내 공격에는 내 말, 펫 등이 데미지를 입지 않도록 해줘."): 내 칼 · 화살 · 주문은 내 늑대 · 말 · 교배한 망아지 · 뽑기 탈것에 들어가지 않고,
 * 교배한 소(가축) · 야생 늑대 · 내 공격이 아닌 피해는 그대로. pvp.json ownPetSafe=false 면 끈다.
 */
final class Test39420 {
    private Test39420() {
    }

    static void run(MinecraftServer server, ServerLevel level, FakePlayer a) {
        SelfTest.section("3.94.20 (12-06 11:48 BR-1: young born from breeding in the town stay · 11:54 OP-1: my attacks don't hurt my own pets and mounts)");
        Test389.step("bred young in the town", () -> town(server, level));
        Test389.step("who gets the bred mark", () -> marks(level));
        Test389.step("my attacks and my own pets", () -> own(level));
    }

    private static String describe(Entity e) {
        if (e == null) return "null";
        return e.getType().toShortString() + " alive=" + e.isAlive() + " removed=" + e.isRemoved() + " tags=" + e.getTags() + " owner=" + Mounts.ownerOf(e);
    }

    /** 땅 보호가 이 사람의 이 생물 다루기를 막는가 (Test39410 과 같은 길). */
    private static boolean useBlocked(FakePlayer p, Entity e) {
        PlayerInteractEvent.EntityInteract ev = new PlayerInteractEvent.EntityInteract(p, InteractionHand.MAIN_HAND, e);
        com.rtshop.land.LandEvents.onEntityInteract(ev);
        return ev.isCanceled();
    }

    private static void town(MinecraftServer server, ServerLevel level) {
        LandData data = LandData.get(server);
        int before = data.castleInstalled;
        BlockPos base = new BlockPos(-24360, 70, -5424);
        FakePlayer a = Test386.fresh(level, "t39420_breed_a"), b = Test386.fresh(level, "t39420_breed_b");
        List<Entity> made = new ArrayList<>();
        data.castleInstalled = CastlePlots.VERSION;
        try {
            for (int dx = -2; dx <= 6; dx++) {
                for (int dz = -3; dz <= 3; dz++) {
                    level.setBlock(base.offset(dx, -1, dz), Blocks.STONE.defaultBlockState(), 2);
                    for (int dy = 0; dy <= 3; dy++) level.setBlock(base.offset(dx, dy, dz), Blocks.AIR.defaultBlockState(), 2);
                }
            }
            boolean zone = LandManager.inCastleZone(level, base) && LandManager.guardAt(level, base) == LandManager.ZONE;
            Horse h1 = EntityType.HORSE.create(level), h2 = EntityType.HORSE.create(level);
            if (h1 == null || h2 == null) {
                SelfTest.check("3.94.20 BR-1 bred young in the town (test horses could not be made)", false, "null");
                return;
            }
            int i = 0;
            for (Horse h : List.of(h1, h2)) {
                h.setTamed(true);
                h.setOwnerUUID(a.getUUID());   // a 의 말 (마을 공용 구역에서 a 가 먹이를 줄 수 있는 것)
                h.moveTo(base.getX() + 0.5 + i, base.getY(), base.getZ() + 0.5, 0F, 0F);
                h.setPersistenceRequired();
                level.addFreshEntity(h);
                made.add(h);
                i += 2;
            }
            Set<UUID> old = new HashSet<>();
            for (Horse h : level.getEntitiesOfClass(Horse.class, new AABB(base).inflate(10))) old.add(h.getUUID());
            h1.setInLove(a);
            h2.setInLove(a);
            int bred = ZoneCreatures.bredForTest;
            h1.spawnChildFromBreeding(level, h2);   // 바닐라 교배 그대로 (Forge 의 BabyEntitySpawnEvent → 세계에 들어옴 → 마을 규칙)
            List<Horse> foals = level.getEntitiesOfClass(Horse.class, new AABB(base).inflate(10), x -> x.isBaby() && !old.contains(x.getUUID()));
            made.addAll(foals);
            Horse foal = foals.isEmpty() ? null : foals.get(0);
            boolean kept = foal != null && foal.isAlive() && !foal.isRemoved() && foal.getTags().contains(ZoneCreatures.BRED_TAG)
                    && a.getUUID().equals(Mounts.ownerOf(foal)) && !foal.isTamed() && ZoneCreatures.bredForTest == bred + 1
                    && !ZoneCreatures.unwanted(level, foal) && ZoneCreatures.sweep(level, List.of(foal)) == 0 && !foal.isRemoved();
            SelfTest.check("3.94.20 BR-1 two of my horses bred in the town's public zone: the foal is born and stays (marked as bred, counted as the feeder's, "
                    + "still untamed like vanilla) and the town's sweep keeps it", zone && kept, "zone=" + zone + " foal=" + describe(foal));
            boolean aUse = foal != null && !useBlocked(a, foal), bUse = foal != null && useBlocked(b, foal);
            SelfTest.check("3.94.20 BR-1 in the town the feeder can lead the foal away (it counts as theirs); someone else still can't touch it",
                    aUse && bUse, "a=" + aUse + " b=" + bUse);
            Cow calf = EntityType.COW.create(level);
            boolean blocked = true;
            if (calf != null) {
                calf.setBaby(true);
                calf.moveTo(base.getX() + 4.5, base.getY(), base.getZ() + 0.5, 0F, 0F);
                boolean added = level.addFreshEntity(calf);
                if (added) made.add(calf);
                blocked = !added || calf.isRemoved() || ZoneCreatures.unwanted(level, calf);
            }
            SelfTest.check("3.94.20 BR-1 a baby that was not born from breeding still can't come into the town's public zone (the town rule stays)", blocked,
                    describe(calf));
        } finally {
            for (Entity e : made) if (!e.isRemoved()) e.discard();
            for (ExperienceOrb o : level.getEntitiesOfClass(ExperienceOrb.class, new AABB(base).inflate(10))) o.discard();
            data.castleInstalled = before;
        }
    }

    private static void marks(ServerLevel level) {
        FakePlayer a = Test386.fresh(level, "t39420_breed_a");
        Cow c1 = EntityType.COW.create(level), c2 = EntityType.COW.create(level), wildCalf = EntityType.COW.create(level);
        Cow n1 = EntityType.COW.create(level), n2 = EntityType.COW.create(level), namedCalf = EntityType.COW.create(level);
        Cow f1 = EntityType.COW.create(level), f2 = EntityType.COW.create(level), fedCalf = EntityType.COW.create(level);
        Hoglin g1 = EntityType.HOGLIN.create(level), g2 = EntityType.HOGLIN.create(level), hoglet = EntityType.HOGLIN.create(level);
        if (c1 == null || n1 == null || f1 == null || g1 == null) {
            SelfTest.check("3.94.20 BR-1 who gets the bred mark (test animals could not be made)", false, "null");
            return;
        }
        // 기르지 않은 소끼리 (먹인 사람 없음): 표시 없음
        ZoneCreatures.onBred(new BabyEntitySpawnEvent(c1, c2, wildCalf));
        boolean wild = !wildCalf.getTags().contains(ZoneCreatures.BRED_TAG) && !wildCalf.getPersistentData().hasUUID(Mounts.OWNER_KEY);
        // 이름표를 붙인 마을 소 (먹인 사람 없음): 표시만, 주인은 없음
        n1.setCustomName(Component.literal("t39420 town cow"));
        ZoneCreatures.onBred(new BabyEntitySpawnEvent(n1, n2, namedCalf));
        boolean named = namedCalf.getTags().contains(ZoneCreatures.BRED_TAG) && !namedCalf.getPersistentData().hasUUID(Mounts.OWNER_KEY);
        // a 가 먹이를 준 소: 표시 + a 의 것 (먹인 사람이 지금 없어도 부모의 LoveCause 로)
        f1.setInLove(a);
        ZoneCreatures.onBred(new BabyEntitySpawnEvent(f1, f2, fedCalf));
        boolean fed = fedCalf.getTags().contains(ZoneCreatures.BRED_TAG) && fedCalf.getPersistentData().hasUUID(Mounts.OWNER_KEY)
                && a.getUUID().equals(fedCalf.getPersistentData().getUUID(Mounts.OWNER_KEY));
        // a 가 먹이를 준 호글린: 몬스터라 표시 없음 (마을은 그대로 지운다)
        g1.setInLove(a);
        ZoneCreatures.onBred(new BabyEntitySpawnEvent(g1, g2, hoglet));
        boolean monster = !hoglet.getTags().contains(ZoneCreatures.BRED_TAG);
        SelfTest.check("3.94.20 BR-1 who gets the bred mark: young of animals someone fed (theirs, even if they left) and of town-kept parents (a name tag) are marked; "
                        + "young of two wild animals and of monsters (hoglins) are not",
                wild && named && fed && monster, "wild=" + wild + " named=" + named + " fed=" + fed + " monster=" + monster);
    }

    private static void own(ServerLevel level) {
        FakePlayer a = Test386.fresh(level, "t39420_own_a");
        BlockPos at = level.getSharedSpawnPos().above(8);
        level.getChunkAt(at);
        List<Entity> made = new ArrayList<>();
        com.rtshop.pvp.PvpConfig cfg = com.rtshop.pvp.PvpConfig.get();
        boolean was = cfg.ownPetSafe;
        try {
            cfg.ownPetSafe = true;
            net.minecraft.world.entity.animal.Wolf wolf = EntityType.WOLF.create(level), wild = EntityType.WOLF.create(level);
            Horse horse = EntityType.HORSE.create(level), foal = EntityType.HORSE.create(level);
            net.minecraft.world.entity.animal.Pig mount = EntityType.PIG.create(level);
            Cow cow = EntityType.COW.create(level);
            if (wolf == null || wild == null || horse == null || foal == null || mount == null || cow == null) {
                SelfTest.check("3.94.20 OP-1 my attacks and my own pets (test animals could not be made)", false, "null");
                return;
            }
            wolf.tame(a);
            horse.setTamed(true);
            horse.setOwnerUUID(a.getUUID());
            foal.setBaby(true);
            foal.addTag(ZoneCreatures.BRED_TAG);
            foal.getPersistentData().putUUID(Mounts.OWNER_KEY, a.getUUID());   // 교배로 a 의 것이 된 망아지 (아직 길들지 않음)
            mount.addTag(com.rtshop.item.PetSummonItem.PET_TAG);
            mount.getPersistentData().putUUID(Mounts.OWNER_KEY, a.getUUID());  // 펫 소환권으로 부른 a 의 탈것 (주인을 그 모드가 제 방식으로 적는 것과 같게)
            cow.addTag(ZoneCreatures.BRED_TAG);
            cow.getPersistentData().putUUID(Mounts.OWNER_KEY, a.getUUID());   // 교배로 a 의 것이 된 가축
            int i = 0;
            for (net.minecraft.world.entity.Mob m : List.of(wolf, wild, horse, foal, mount, cow)) {
                m.moveTo(at.getX() + 0.5 + i, at.getY(), at.getZ() + 0.5, 0F, 0F);
                m.setPersistenceRequired();
                level.addFreshEntity(m);
                made.add(m);
                i += 2;
            }
            net.minecraft.world.damagesource.DamageSources ds = level.damageSources();
            net.minecraft.world.entity.projectile.Arrow arrow = new net.minecraft.world.entity.projectile.Arrow(level, a);
            int before = com.rtshop.pvp.PetGuard.ownBlockedForTest;
            boolean melee = !wolf.hurt(ds.playerAttack(a), 4f) && !horse.hurt(ds.playerAttack(a), 4f) && !foal.hurt(ds.playerAttack(a), 4f)
                    && !mount.hurt(ds.playerAttack(a), 4f);
            boolean shot = !wolf.hurt(ds.arrow(arrow, a), 4f) && !horse.hurt(ds.arrow(arrow, a), 4f);
            boolean magic = !wolf.hurt(ds.indirectMagic(a, a), 4f);
            boolean full = wolf.getHealth() == wolf.getMaxHealth() && horse.getHealth() == horse.getMaxHealth() && foal.getHealth() == foal.getMaxHealth()
                    && mount.getHealth() == mount.getMaxHealth();
            SelfTest.check("3.94.20 OP-1 my sword, arrows and spells don't hurt my wolf, my horse, the foal I bred or my gacha mount",
                    melee && shot && magic && full && com.rtshop.pvp.PetGuard.ownBlockedForTest >= before + 7,
                    "melee=" + melee + " shot=" + shot + " magic=" + magic + " full=" + full + " blocked=" + (com.rtshop.pvp.PetGuard.ownBlockedForTest - before));
            boolean cowHit = cow.hurt(ds.playerAttack(a), 2f) && cow.getHealth() < cow.getMaxHealth();
            boolean wildHit = wild.hurt(ds.playerAttack(a), 2f);
            boolean envHit = wolf.hurt(ds.generic(), 1f);
            SelfTest.check("3.94.20 OP-1 livestock I bred (a cow) can still be slaughtered, a wild wolf can be hit, and harm that is not my attack still hurts my wolf",
                    cowHit && wildHit && envHit, "cow=" + cowHit + " wild=" + wildHit + " env=" + envHit);
            cfg.ownPetSafe = false;
            boolean off = horse.hurt(ds.playerAttack(a), 1f);
            SelfTest.check("3.94.20 OP-1 pvp.json ownPetSafe=false turns it off (my horse can be hit again), and the file is version 4 with the switch",
                    off && cfg.version >= 4 && cfg.toJson().has("ownPetSafe"), "off=" + off + " version=" + cfg.version);
        } finally {
            cfg.ownPetSafe = was;
            for (Entity e : made) if (!e.isRemoved()) e.discard();
        }
    }
}
