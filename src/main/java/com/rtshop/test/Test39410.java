package com.rtshop.test;

import com.rtshop.shop.RecipeSolver;
import java.util.List;
import com.rtshop.shop.ShopLoader;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraftforge.common.util.FakePlayer;

/**
 * 3.94.10 자체 점검 (BC-1, 사용자 12-03 12:30 "작업이 완료되면 farmer's delight - Brewin and Chewin 모드를 넣었을 때 문제가 발생하지 않는지 확인해줘."):
 * Brewin' And Chewin' 은 Create 가 있으면 쓰는 조합법(create:emptying — 우유 양동이를 비우면 빈 양동이)을 자기 이름으로 더한다.
 * 이 모드팩은 Create 의 조합법을 막아 그 기계(배수구)를 만들 수 없는데, 값 계산이 이 조합법으로 빈 양동이 원가를 2 G 로 셈해
 * 양동이로 만드는 도구 매입가가 1/3 로, 우유 · 물 양동이가 드는 요리 값이 몇 배로 뛰었다. 막은 모드의 기계 '종류'면 조합법 이름과 상관없이 뺀다.
 * B&C 를 넣은 모드팩 시험과 넣지 않은 시험의 값이 같은지는 CI 가 비교한다 (v5-next60-bc).
 */
final class Test39410 {
    private Test39410() {
    }

    static void run(MinecraftServer server, ServerLevel level, FakePlayer a) {
        SelfTest.section("3.94.10 (12-03 12:30 BC-1: adding Brewin' And Chewin' must not move RT Shop prices · 15:44 MT-1: riding and leading your own mounts in the town)");
        Test389.step("machine routes", Test39410::machineRoutes);
        Test389.step("keg recipes", Test39410::kegRecipes);
        Test389.step("cheese wedges", Test39410::splitPieces);
        Test389.step("keg drinks in the shop", Test39410::kegShop);
        Test389.step("mounts in the town", () -> mounts(server, level));
    }

    private static boolean useBlocked(FakePlayer p, net.minecraft.world.entity.Entity e) {
        net.minecraftforge.event.entity.player.PlayerInteractEvent.EntityInteract ev =
                new net.minecraftforge.event.entity.player.PlayerInteractEvent.EntityInteract(p, net.minecraft.world.InteractionHand.MAIN_HAND, e);
        com.rtshop.land.LandEvents.onEntityInteract(ev);
        return ev.isCanceled();
    }

    private static boolean hitBlocked(FakePlayer p, net.minecraft.world.entity.Entity e) {
        net.minecraftforge.event.entity.player.AttackEntityEvent ev = new net.minecraftforge.event.entity.player.AttackEntityEvent(p, e);
        com.rtshop.land.LandEvents.onAttack(ev);
        return ev.isCanceled();
    }

    /** 울타리 오른쪽 클릭이 막혔는가 (이벤트 취소 또는 블록 쓰기 거부). */
    private static boolean fenceBlocked(FakePlayer p, net.minecraft.core.BlockPos pos) {
        net.minecraftforge.event.entity.player.PlayerInteractEvent.RightClickBlock ev = new net.minecraftforge.event.entity.player.PlayerInteractEvent.RightClickBlock(
                p, net.minecraft.world.InteractionHand.MAIN_HAND, pos,
                new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(pos), net.minecraft.core.Direction.UP, pos, false));
        com.rtshop.land.LandEvents.onRightClickBlock(ev);
        return ev.isCanceled() || ev.getUseBlock() == net.minecraftforge.eventbus.api.Event.Result.DENY;
    }

    /**
     * 3.94.10 (MT-1, 사용자 12-03 15:44 "마을 내에서 말이나 펫과 같은 탈것들을 타거나 끌고갈 수 없는 문제도 해결해줘"): 마을(공용 구역)에서
     * 내 말에 올라타고 끈을 매고, 끌고 온 말을 울타리에 묶었다가 다시 푼다. 남의 펫 · 주인 없는 마을 생물(이름표) · 남이 묶은 매듭은 그대로 막힌다.
     * 펫 뽑기의 모든 펫이 부른 사람의 것으로 알아보이는지도 (새로 부른 것은 표시로, 3.94.10 전에 부른 것은 그 모드의 주인 자료로).
     */
    private static void mounts(MinecraftServer server, ServerLevel level) {
        com.rtshop.land.LandData data = com.rtshop.land.LandData.get(server);
        int before = data.castleInstalled;
        net.minecraft.core.BlockPos base = new net.minecraft.core.BlockPos(-24360, 70, -5414);
        net.minecraft.core.BlockPos fence = base.offset(4, 0, 0), fence2 = base.offset(4, 0, 2), fence3 = base.offset(4, 0, -2);
        FakePlayer a = Test386.fresh(level, "t39410_ride_a"), b = Test386.fresh(level, "t39410_ride_b");
        List<net.minecraft.world.entity.Entity> made = new java.util.ArrayList<>();
        data.castleInstalled = com.rtshop.land.CastlePlots.VERSION;
        try {
            for (int dx = -2; dx <= 6; dx++) {
                for (int dz = -3; dz <= 3; dz++) {
                    level.setBlock(base.offset(dx, -1, dz), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 2);
                    for (int dy = 0; dy <= 3; dy++) level.setBlock(base.offset(dx, dy, dz), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2);
                }
            }
            for (net.minecraft.core.BlockPos f : new net.minecraft.core.BlockPos[]{fence, fence2, fence3}) {
                level.setBlock(f, net.minecraft.world.level.block.Blocks.OAK_FENCE.defaultBlockState(), 2);
            }
            boolean zone = true;
            for (net.minecraft.core.BlockPos q : new net.minecraft.core.BlockPos[]{base, base.offset(2, 0, 0), fence, fence2, fence3}) {
                com.rtshop.land.LandData.Land z = com.rtshop.land.LandManager.guardAt(level, q);
                zone &= z == com.rtshop.land.LandManager.ZONE && com.rtshop.land.LandManager.perms(a, z) == 0 && com.rtshop.land.LandManager.perms(b, z) == 0;
            }
            a.setPos(base.getX() + 0.5, base.getY(), base.getZ() - 1.5);
            b.setPos(base.getX() + 1.5, base.getY(), base.getZ() - 1.5);
            net.minecraft.world.entity.animal.horse.Horse horse = net.minecraft.world.entity.EntityType.HORSE.create(level);
            net.minecraft.world.entity.animal.Wolf wolf = net.minecraft.world.entity.EntityType.WOLF.create(level);
            net.minecraft.world.entity.animal.Cow deco = net.minecraft.world.entity.EntityType.COW.create(level);
            net.minecraft.world.entity.animal.Cow marked = net.minecraft.world.entity.EntityType.COW.create(level);
            if (horse == null || wolf == null || deco == null || marked == null) {
                SelfTest.check("3.94.10 MT-1 mounts in the town (test animals could not be made)", false, "null");
                return;
            }
            horse.setTamed(true);
            horse.setOwnerUUID(a.getUUID());   // a 의 말
            wolf.setTame(true);
            wolf.setOwnerUUID(b.getUUID());    // b 의 펫
            deco.setCustomName(net.minecraft.network.chat.Component.literal("t39410 town cow"));   // 주인 없는 마을 장식 생물
            marked.getPersistentData().putUUID(com.rtshop.land.Mounts.OWNER_KEY, a.getUUID());   // 뽑기로 부른 a 의 펫 (그 모드가 주인을 제 방식으로 적은 것)
            int i = 0;
            for (net.minecraft.world.entity.Mob m : List.of(horse, wolf, deco, marked)) {
                m.moveTo(base.getX() + 0.5 + i, base.getY(), base.getZ() + 0.5, 0F, 0F);
                m.setPersistenceRequired();
                level.addFreshEntity(m);
                made.add(m);
                i++;
            }
            // ① 손대기: 내 것은 되고(말 · 표시된 펫), 남의 펫 · 주인 없는 마을 생물은 막힘
            boolean own = !useBlocked(a, horse) && !useBlocked(a, marked) && !useBlocked(b, wolf);
            boolean others = useBlocked(b, horse) && useBlocked(a, wolf) && useBlocked(a, deco) && useBlocked(b, deco) && useBlocked(b, marked)
                    && hitBlocked(a, horse) && hitBlocked(b, horse);
            // ② 실제로 올라타기 (빈손 오른쪽 클릭) — 남은 못 탐
            a.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, net.minecraft.world.item.ItemStack.EMPTY);
            b.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, net.minecraft.world.item.ItemStack.EMPTY);
            b.interactOn(horse, net.minecraft.world.InteractionHand.MAIN_HAND);
            boolean bRode = b.getVehicle() == horse;
            b.stopRiding();
            a.interactOn(horse, net.minecraft.world.InteractionHand.MAIN_HAND);
            boolean rode = a.getVehicle() == horse;
            a.stopRiding();
            // ③ 끈 매기 (끈을 들고 오른쪽 클릭) — 길들이지 않은 소(주인 없음)도 마을 밖에서 끈에 매어 함께 끌고 들어왔다
            a.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.LEAD));
            a.interactOn(horse, net.minecraft.world.InteractionHand.MAIN_HAND);
            boolean leashed = horse.getLeashHolder() == a;
            a.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, net.minecraft.world.item.ItemStack.EMPTY);
            net.minecraft.world.entity.animal.Cow led = net.minecraft.world.entity.EntityType.COW.create(level);
            if (led != null) {
                led.moveTo(base.getX() + 2.5, base.getY(), base.getZ() - 2.5, 0F, 0F);
                led.setPersistenceRequired();
                level.addFreshEntity(led);
                made.add(led);
                led.setLeashedTo(a, true);
            }
            // 길들이지 않은 소의 끈은 마을에서 풀 수 없다 (풀리면 마을이 곧 지운다) — 내 말은 됨
            boolean ledGuard = led != null && useBlocked(a, led) && !useBlocked(a, horse);
            // ④ 마을 울타리에 묶기: 끄는 것이 없는 b 는 막히고, 말 · 소를 끄는 a 는 됨 → 매듭에 a 가 적힘
            boolean bFence = fenceBlocked(b, fence);
            boolean aFence = !fenceBlocked(a, fence);
            net.minecraft.world.item.LeadItem.bindPlayerMobs(a, level, fence);   // 블록 쓰기가 허락되면 울타리가 하는 일
            int tagged = com.rtshop.land.Mounts.tick();
            net.minecraft.world.entity.decoration.LeashFenceKnotEntity knot = com.rtshop.land.Mounts.knotAt(level, fence);
            if (knot != null) made.add(knot);
            boolean tied = knot != null && horse.getLeashHolder() == knot && led != null && led.getLeashHolder() == knot && tagged == 1
                    && knot.getTags().contains(com.rtshop.land.Mounts.KNOT_TAG + a.getUUID());
            // ⑤ 남이 묶은 매듭: b 는 풀지도 때리지도, 제 펫을 덧묶지도 못함. a 는 됨
            wolf.setLeashedTo(b, true);
            boolean bJoin = fenceBlocked(b, fence);
            boolean knotGuard = knot != null && useBlocked(b, knot) && hitBlocked(b, knot) && bJoin;
            wolf.dropLeash(true, false);
            // ⑥ a 가 매듭을 오른쪽 클릭 → 풀리고 말 · 소가 다시 a 의 끈에 (끈이 떨어져 소가 놓이면 마을이 지운다)
            if (knot != null) a.interactOn(knot, net.minecraft.world.InteractionHand.MAIN_HAND);
            boolean untied = knot != null && knot.isRemoved() && horse.getLeashHolder() == a && led != null && led.getLeashHolder() == a && led.isAlive();
            // ⑥-2 다시 묶고 이번에는 매듭을 때려서 풂 — 같은 결과
            com.rtshop.land.Mounts.tieToFence(a, level, fence);
            net.minecraft.world.item.LeadItem.bindPlayerMobs(a, level, fence);
            com.rtshop.land.Mounts.tick();
            net.minecraft.world.entity.decoration.LeashFenceKnotEntity knot2 = com.rtshop.land.Mounts.knotAt(level, fence);
            if (knot2 != null) made.add(knot2);
            boolean hitUntie = knot2 != null && hitBlocked(a, knot2) && knot2.isRemoved() && horse.getLeashHolder() == a && led != null && led.getLeashHolder() == a;
            // ⑦ 묶은 사람이 적히지 않은 매듭(3.94.10 전 · 운영자가 묶은 것): 묶인 생물이 모두 내 것이면 내 것, 빈 매듭은 누구 것도 아님
            net.minecraft.world.entity.decoration.LeashFenceKnotEntity old = net.minecraft.world.entity.decoration.LeashFenceKnotEntity.getOrCreateKnot(level, fence2);
            net.minecraft.world.entity.decoration.LeashFenceKnotEntity empty = net.minecraft.world.entity.decoration.LeashFenceKnotEntity.getOrCreateKnot(level, fence3);
            made.add(old);
            made.add(empty);
            horse.setLeashedTo(old, true);
            boolean oldKnot = com.rtshop.land.Mounts.knotMine(a, old) && !com.rtshop.land.Mounts.knotMine(b, old)
                    && !com.rtshop.land.Mounts.knotMine(a, empty) && !com.rtshop.land.Mounts.knotMine(b, empty);
            horse.dropLeash(true, false);
            if (led != null) led.dropLeash(true, false);
            SelfTest.check("3.94.10 MT-1 · MT-2 (12-03 15:44 · 16:00) in the town your own horse or pet can be ridden (empty hand) and leashed, a tamed horse (with an untamed cow led along) "
                            + "can be tied to a town fence and untied again by a right click or a hit — the animals go back on your lead instead of being let loose (the town removes a loose cow); "
                            + "someone else's pet, a town animal nobody owns (name tag), unleashing the untamed cow in the town and a knot someone else tied stay refused",
                    zone && own && others && !bRode && rode && leashed && ledGuard && bFence && aFence && tied && knotGuard && untied && hitUntie && oldKnot,
                    "zone " + zone + " own " + own + " others " + others + " b rode " + bRode + " rode " + rode + " leashed " + leashed + " cow kept on lead " + ledGuard
                            + " fence b " + bFence + " a " + aFence + " tied " + tied + " (tagged " + tagged + ") knot guard " + knotGuard + " (b join " + bJoin + ") untied " + untied
                            + " hit " + hitUntie + " old knot " + oldKnot);
            // ⑧ 배 · 수레 · 안장 얹은 돼지: 놓은 사람 · 처음 탄 사람의 것 — 마을에서 다시 타고, 배 · 수레는 부숴서 거둔다. 남은 못 탐. 마을이 지우지 않음
            a.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.OAK_BOAT));
            net.minecraft.world.entity.vehicle.Boat boat = net.minecraft.world.entity.EntityType.BOAT.create(level);
            net.minecraft.world.entity.animal.Pig pig = net.minecraft.world.entity.EntityType.PIG.create(level);
            net.minecraft.world.entity.vehicle.Minecart cart = net.minecraft.world.entity.EntityType.MINECART.create(level);
            boolean vehicles = false;
            String vdetail = "null";
            if (boat != null && pig != null && cart != null) {
                boat.moveTo(base.getX() + 0.5, base.getY(), base.getZ() - 2.5, 0F, 0F);
                pig.moveTo(base.getX() + 4.5, base.getY(), base.getZ() + 2.5, 0F, 0F);
                cart.moveTo(base.getX() - 1.5, base.getY(), base.getZ() + 2.5, 0F, 0F);
                pig.setPersistenceRequired();
                level.addFreshEntity(boat);
                level.addFreshEntity(pig);
                level.addFreshEntity(cart);
                made.add(boat);
                made.add(pig);
                made.add(cart);
                boolean placed = com.rtshop.land.Mounts.claimNearest(boat, List.of(b, a)) && a.getUUID().equals(com.rtshop.land.Mounts.ownerOf(boat));
                a.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, net.minecraft.world.item.ItemStack.EMPTY);
                boolean boatUse = !useBlocked(a, boat) && useBlocked(b, boat) && !hitBlocked(a, boat) && hitBlocked(b, boat);
                a.interactOn(boat, net.minecraft.world.InteractionHand.MAIN_HAND);
                boolean boarded = a.getVehicle() == boat;
                a.stopRiding();
                a.startRiding(pig, true);   // 바깥에서 안장 얹은 돼지를 타고 들어옴 (탈 때 주인으로 적힘)
                a.stopRiding();
                boolean pigMine = a.getUUID().equals(com.rtshop.land.Mounts.ownerOf(pig)) && !useBlocked(a, pig) && useBlocked(b, pig) && hitBlocked(a, pig)
                        && com.rtshop.land.ZoneCreatures.keep(pig);
                // 아무도 놓지 않은 수레(마을 장식): 누구도 못 탐. 마을에서 누구나 쓰도록 정한 목록에 그 종류를 적으면 됨 (카지노 · 의자 모드의 엔티티)
                boolean cartGuard = useBlocked(a, cart) && useBlocked(b, cart);
                List<String> usable = com.rtshop.land.LandConfig.get().castleZoneUsable;
                usable.add("minecraft:minecart");
                boolean cartUsable;
                try {
                    cartUsable = !useBlocked(b, cart) && hitBlocked(b, cart);
                } finally {
                    usable.remove("minecraft:minecart");
                }
                vehicles = placed && boatUse && boarded && pigMine && cartGuard && cartUsable && !com.rtshop.land.Mounts.vehicleLike(pig) && com.rtshop.land.Mounts.vehicleLike(cart);
                vdetail = "boat placed " + placed + " use " + boatUse + " boarded " + boarded + " | pig " + pigMine + " | cart guard " + cartGuard + " usable-list " + cartUsable;
            }
            // ⑧-2 이야기 동료(이사벨 등): 마을에서 누구나 말을 걸 수 있다 (NPC 처럼)
            com.rtshop.story.CompanionEntity comp = com.rtshop.story.Companions.TYPE.get().create(level);
            boolean companion = false;
            if (comp != null) {
                comp.moveTo(base.getX() + 5.5, base.getY(), base.getZ() - 2.5, 0F, 0F);
                level.addFreshEntity(comp);
                made.add(comp);
                companion = !useBlocked(a, comp) && !useBlocked(b, comp);
            }
            vehicles &= companion;
            vdetail += " | companion talk " + companion;
            SelfTest.check("3.94.10 MT-2 a boat or cart you place and a mount nobody owned that you rode (saddled pig, strider, camel) are yours: you board them again in the town and may break "
                            + "your boat or cart to take it back; others may not; the town keeps the pig; a town cart nobody placed stays protected unless its kind is on the town's usable list; "
                            + "anyone may talk to a story companion in the town",
                    vehicles, vdetail);
            // ⑨ 펫 뽑기의 모든 펫: 부른 사람의 것 (새로 부른 것은 표시로, 표시가 없는 3.94.10 전 펫은 그 모드의 주인 자료로)
            com.rtshop.gacha.GachaConfig c = com.rtshop.gacha.GachaConfig.get();
            List<String> newFails = new java.util.ArrayList<>(), oldFails = new java.util.ArrayList<>(), firstTouch = new java.util.ArrayList<>();
            int tested = 0;
            for (com.rtshop.gacha.GachaConfig.Entry e : c.pool("pet")) {
                if (com.rtshop.gacha.Gacha.isShardEntry(e)) continue;
                net.minecraft.world.item.ItemStack st = com.rtshop.gacha.Gacha.stackOf(e, "pet");
                net.minecraft.world.entity.Entity pet = com.rtshop.item.PetSummonItem.summon(a, st, net.minecraft.world.phys.Vec3.atBottomCenterOf(base.offset(1, 0, -2)));
                if (pet == null) continue;
                made.add(pet);
                tested++;
                if (!com.rtshop.land.Mounts.mine(a, pet) || com.rtshop.land.Mounts.mine(b, pet) || useBlocked(a, pet) || !useBlocked(b, pet)) newFails.add(e.entity);
                pet.getPersistentData().remove(com.rtshop.land.Mounts.OWNER_KEY);
                if (!a.getUUID().equals(com.rtshop.land.Mounts.ownerOf(pet))) {
                    // 3.94.10 전에 부른 펫인데 그 모드의 주인 자료를 못 읽음 → 먼저 손댄 사람(a)의 것이 되고, 그다음 b 는 막힘
                    if (firstTouch.size() < 2) SelfTest.info("3.94.10 MT-1 owner hints for " + e.entity + ": " + com.rtshop.land.Mounts.ownerHints(pet));
                    firstTouch.add(e.entity);
                    if (useBlocked(a, pet) || !useBlocked(b, pet)) oldFails.add(e.entity);
                }
                pet.discard();
            }
            // 3.94.10 전에 부른 펫(표시 없음)도 마을에서 주인이 탈 수 있어야 한다 — 사용자의 지금 펫이 타지는지가 이 요청의 뜻
            SelfTest.check("3.94.10 MT-1 every pet from the pet gacha counts as the summoner's own in the town, also those summoned before 3.94.10 (" + tested + " pets; "
                            + firstTouch.size() + " old ones whose mod keeps no owner become the first toucher's)",
                    newFails.isEmpty() && oldFails.isEmpty(), "new " + newFails + " | before 3.94.10 " + oldFails + " | first touch " + firstTouch);
        } finally {
            a.stopRiding();
            b.stopRiding();
            for (net.minecraft.world.entity.Entity e : made) {
                if (e != null && !e.isRemoved()) e.discard();
            }
            com.rtshop.land.Mounts.clearRuntime();
            data.castleInstalled = before;
        }
    }

    private static com.google.gson.JsonObject json(String s) {
        return com.google.gson.JsonParser.parseString(s).getAsJsonObject();
    }

    /** 3.94.10 (BC-1, 고른 것 「팔 수 있게」): 술통 발효 · 따르기 조합법을 값 계산이 읽는다 (액체 1,000 mB = 가짜 품목 1 개). */
    private static void kegRecipes() {
        RecipeSolver.Config cfg = com.rtshop.shop.PricingConfig.get().solverConfig();
        List<RecipeSolver.Recipe> beer = RecipeSolver.parse("brewinandchewin:fermenting/beer_from_water", json("{\"type\":\"brewinandchewin:fermenting\","
                + "\"basefluid\":{\"count\":1000,\"fluid\":\"minecraft:water\"},\"ingredients\":[{\"item\":\"minecraft:wheat\"},{\"item\":\"minecraft:wheat_seeds\"},"
                + "{\"item\":\"minecraft:brown_mushroom\"}],\"result\":{\"count\":1000,\"fluid\":\"brewinandchewin:beer\"}}"), cfg);
        List<RecipeSolver.Recipe> grog = RecipeSolver.parse("brewinandchewin:fermenting/egg_grog_from_milk", json("{\"type\":\"brewinandchewin:fermenting\","
                + "\"basefluid\":{\"count\":1000,\"fluid\":\"minecraft:milk\"},\"ingredients\":[{\"tag\":\"forge:eggs\"}],\"result\":{\"count\":1000,\"fluid\":\"brewinandchewin:egg_grog\"}}"), cfg);
        List<RecipeSolver.Recipe> mead = RecipeSolver.parse("brewinandchewin:fermenting/mead_from_honey", json("{\"type\":\"brewinandchewin:fermenting\","
                + "\"basefluid\":{\"count\":1000,\"fluid\":\"brewinandchewin:honey\"},\"ingredients\":[{\"item\":\"minecraft:wheat\"}],\"result\":{\"count\":1000,\"fluid\":\"brewinandchewin:mead\"}}"), cfg);
        List<RecipeSolver.Recipe> stout = RecipeSolver.parse("brewinandchewin:fermenting/steel_toe_stout", json("{\"type\":\"brewinandchewin:fermenting\","
                + "\"basefluid\":{\"count\":1000,\"fluid\":\"brewinandchewin:strongroot_ale\"},\"ingredients\":[{\"item\":\"minecraft:iron_ingot\"}],\"result\":{\"count\":1000,\"fluid\":\"brewinandchewin:steel_toe_stout\"}}"), cfg);
        List<RecipeSolver.Recipe> pour = RecipeSolver.parse("brewinandchewin:pouring/beer", json("{\"type\":\"brewinandchewin:keg_pouring\",\"amount\":250,"
                + "\"filling\":true,\"fluid\":\"brewinandchewin:beer\",\"output\":{\"item\":\"brewinandchewin:beer\"},\"strict\":false}"), cfg);
        List<RecipeSolver.Recipe> milk = RecipeSolver.parse("brewinandchewin:pouring/milk_bottle", json("{\"type\":\"brewinandchewin:keg_pouring\",\"amount\":250,"
                + "\"filling\":true,\"fluid\":\"minecraft:milk\",\"output\":{\"item\":\"farmersdelight:milk_bottle\"}}"), cfg);
        List<RecipeSolver.Recipe> wheel = RecipeSolver.parse("brewinandchewin:pouring/unripe_flaxen_cheese_wheel", json("{\"type\":\"brewinandchewin:keg_pouring\",\"amount\":1000,"
                + "\"container\":{\"item\":\"minecraft:honeycomb\"},\"filling\":false,\"fluid\":\"brewinandchewin:flaxen_cheese\",\"output\":{\"item\":\"brewinandchewin:unripe_flaxen_cheese_wheel\"}}"), cfg);
        boolean beerOk = beer.size() == 1 && beer.get(0).outputs.size() == 1 && beer.get(0).outputs.get(0).item.equals(RecipeSolver.FLUID + "brewinandchewin:beer")
                && Math.abs(beer.get(0).outputs.get(0).count - 1) < 1e-9 && beer.get(0).ingredients.size() == 3;   // 물은 공짜
        boolean grogOk = grog.size() == 1 && grog.get(0).ingredients.size() == 2 && grog.get(0).ingredients.get(1).alts.contains("minecraft:milk_bucket");
        boolean meadOk = mead.size() == 1 && mead.get(0).ingredients.size() == 2 && mead.get(0).ingredients.get(1).alts.contains("minecraft:honey_bottle")
                && Math.abs(mead.get(0).ingredients.get(1).count - 4) < 1e-9;
        boolean stoutOk = stout.size() == 1 && stout.get(0).ingredients.size() == 2 && stout.get(0).ingredients.get(1).alts.contains(RecipeSolver.FLUID + "brewinandchewin:strongroot_ale");
        boolean pourOk = pour.size() == 1 && pour.get(0).containerFromOutput && pour.get(0).ingredients.size() == 1
                && pour.get(0).ingredients.get(0).alts.contains(RecipeSolver.FLUID + "brewinandchewin:beer") && Math.abs(pour.get(0).ingredients.get(0).count - 0.25) < 1e-9;
        boolean wheelOk = wheel.size() == 1 && !wheel.get(0).containerFromOutput && wheel.get(0).ingredients.size() == 2;
        // 우유 담기: 읽어 두되(경제 점검이 게임에서 병만 재료로 다시 읽지 않게) 우유 액체를 만드는 길이 없어 값이 정해지지 않는다
        boolean milkRead = milk.size() == 1 && milk.get(0).containerFromOutput && milk.get(0).ingredients.size() == 1
                && milk.get(0).ingredients.get(0).alts.contains(RecipeSolver.FLUID + "minecraft:milk");
        List<RecipeSolver.Recipe> all = new java.util.ArrayList<>();
        for (List<RecipeSolver.Recipe> l : List.of(beer, grog, mead, stout, pour, milk, wheel)) all.addAll(l);
        boolean milkMade = false;
        for (RecipeSolver.Recipe r : all) for (RecipeSolver.Out o : r.outputs) if (o.item.equals(RecipeSolver.FLUID + "minecraft:milk")) milkMade = true;
        RecipeSolver.Env env = new RecipeSolver.Env() {
            @Override
            public java.util.Collection<String> tagItems(String tagId) {
                return List.of();
            }

            @Override
            public String remainder(String itemId) {
                return null;
            }

            @Override
            public boolean exists(String itemId) {
                return !itemId.startsWith(RecipeSolver.FLUID);
            }

            @Override
            public double estimate(String itemId) {
                return 1;
            }
        };
        java.util.Map<String, Double> costs = RecipeSolver.purchaseCosts(java.util.Map.of("minecraft:glass_bottle", 1.0, "minecraft:milk_bucket", 450.0), milk, env, cfg);
        boolean milkPriced = costs.containsKey("farmersdelight:milk_bottle");
        SelfTest.check("3.94.10 BC-1 the price calculator reads Brewin' And Chewin' kegs: fermenting (ingredients + base fluid -> 1,000 mB of drink, water is free, milk counts a milk bucket, "
                        + "honey four honey bottles, an older drink its own fluid) and pouring (250 mB + the tankard -> one drink); pouring water, milk or honey back into bottles is read "
                        + "with its fluid, which nothing makes, so it sets no price (the economy audit no longer reads it again from the game with only the bottle: empty bucket 450 -> milk bucket 451 G)",
                beerOk && grogOk && meadOk && stoutOk && pourOk && milkRead && !milkMade && !milkPriced && wheelOk,
                "beer " + beerOk + " grog " + grogOk + " mead " + meadOk + " stout " + stoutOk + " pour " + pourOk + " milk read " + milkRead + " made " + milkMade
                        + " priced " + milkPriced + " wheel " + wheelOk);
        // 이미 돌던 서버의 food.json 에 술통 술 규칙(auto)을 한 번만 덧붙인다 (APPENDED food+food_bnc@1)
        int first = -1, again = -1;
        boolean present = false;
        try {
            java.nio.file.Path tmp = java.nio.file.Files.createTempFile("rtshop-food", ".json");
            java.nio.file.Files.writeString(tmp, "{\"auto\":[{\"match\":{\"recipeTypes\":[\"kaleidoscope_tavern:barrel\"]},\"category\":\"drink\"}],\"items\":[]}");
            first = ShopLoader.appendItems(tmp, "food_bnc");
            again = ShopLoader.appendItems(tmp, "food_bnc");
            present = java.nio.file.Files.readString(tmp).contains("brewinandchewin:keg_pouring") && java.nio.file.Files.readString(tmp).contains("kaleidoscope_tavern:barrel");
            java.nio.file.Files.deleteIfExists(tmp);
        } catch (Exception ex) {
            present = false;
        }
        // 3.94.13 (BC-2): 조각에 규칙이 넷 (술통 술 · 술통 음식 · 퐁뒤 냄비 · 그 밖의 B&C 음식) — 한 번에 넷, 두 번째는 0
        SelfTest.check("3.94.10 BC-1 an existing food merchant file gets the keg-drink rule once (the tavern rule stays), a new one has it already (3.94.13 BC-2: and the three B&C food rules)",
                first == 4 && again == 0 && present, "first " + first + " again " + again + " present " + present);
        // 옛 pricing.json 옮기기: 술통 마진 · 수고비 · B&C 꿀이 없으면 더하고, 있으면 그대로
        com.google.gson.JsonObject old = json("{\"margins\":{\"kaleidoscope_tavern:barrel\":0.05},\"labor\":{\"kaleidoscope_tavern:barrel\":20.0},\"fluidCosts\":{\"minecraft:milk\":\"minecraft:milk_bucket*1\"}}");
        com.google.gson.JsonObject mine = json("{\"margins\":{\"brewinandchewin:fermenting\":0.3},\"labor\":{\"brewinandchewin:fermenting\":5.0},\"fluidCosts\":{\"brewinandchewin:honey\":\"minecraft:honey_bottle*2\"}}");
        int added = com.rtshop.shop.PricingConfig.migrateKeg(old), kept = com.rtshop.shop.PricingConfig.migrateKeg(mine);
        com.rtshop.shop.PricingConfig pc = com.rtshop.shop.PricingConfig.get();
        SelfTest.check("3.94.10 BC-1 a keg brew earns what a barrel-aged drink does (5% and 30 G a batch of four — 20 G until 3.94.25 CK-6), an older pricing.json gets the keg and the honey added once, numbers the operator set stay",
                added == 3 && kept == 0 && Math.abs(old.getAsJsonObject("labor").get("brewinandchewin:fermenting").getAsDouble() - 30.0) < 1e-9
                        && Math.abs(mine.getAsJsonObject("labor").get("brewinandchewin:fermenting").getAsDouble() - 5.0) < 1e-9
                        && Math.abs(pc.margins.getOrDefault("brewinandchewin:fermenting", -1.0) - 0.05) < 1e-9 && Math.abs(pc.labor.getOrDefault("brewinandchewin:fermenting", -1.0) - 30.0) < 1e-9
                        && "minecraft:honey_bottle*4".equals(pc.fluidCosts.get("brewinandchewin:honey")),
                "added " + added + " kept " + kept + " live " + pc.margins.get("brewinandchewin:fermenting") + " / " + pc.labor.get("brewinandchewin:fermenting") + " honey " + pc.fluidCosts.get("brewinandchewin:honey"));
    }

    /** 3.94.10 (BC-1, 고른 것 「한 덩이의 1/4 로」): 자동으로 올린 재료가 상점 물건을 나눈 것이면 사는 값 = 덩이 ÷ 개수. */
    private static void splitPieces() {
        java.util.Map<String, ShopLoader.Price> prices = new java.util.HashMap<>();
        ShopLoader.Price whole = new ShopLoader.Price();
        whole.stack = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.MELON);
        whole.price = 20;
        whole.buyableSomewhere = true;
        ShopLoader.Price piece = new ShopLoader.Price();
        piece.stack = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.MELON_SLICE);
        piece.price = 44;
        piece.autoIngredient = true;
        ShopLoader.Price other = new ShopLoader.Price();
        other.stack = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.PUMPKIN_SEEDS);
        other.price = 44;   // 자동으로 올리지 않은 것은 그대로
        piece.sellUnit = 5;   // 원가로 정한 되파는 값 (치즈 조각 원가 5 G) — 새 사는 값 5 G 의 절반(2.5)을 넘으면 안 된다
        prices.put("whole", whole);
        prices.put("piece", piece);
        prices.put("other", other);
        com.rtshop.shop.RecipeScan.Scan scan = new com.rtshop.shop.RecipeScan.Scan();
        RecipeSolver.Recipe cut = recipe("test:cutting/melon", "farmersdelight:cutting", "minecraft:melon_slice");
        cut.outputs.clear();
        cut.outputs.add(new RecipeSolver.Out("minecraft:melon_slice", 4));
        RecipeSolver.Ing in = new RecipeSolver.Ing();
        in.alts.add("minecraft:melon");
        cut.ingredients.add(in);
        RecipeSolver.Recipe seeds = recipe("test:seeds", "minecraft:crafting_shapeless", "minecraft:pumpkin_seeds");
        seeds.outputs.clear();
        seeds.outputs.add(new RecipeSolver.Out("minecraft:pumpkin_seeds", 4));
        RecipeSolver.Ing pin = new RecipeSolver.Ing();
        pin.alts.add("minecraft:melon");
        seeds.ingredients.add(pin);
        scan.recipes.add(cut);
        scan.recipes.add(seeds);
        List<String> changed = ShopLoader.applySplitPiecesForTest(prices, scan);
        SelfTest.check("3.94.10 BC-1 (chosen: a quarter of the wheel) a cheese wedge listed automatically costs a quarter of the wheel it is cut from (20 G -> 5 G, it was 44 G) "
                        + "and is bought back for at most half of that (2.5 G); things the shops list themselves keep their price",
                piece.price == 5 && piece.sellUnit <= 2.5 + 1e-9 && other.price == 44 && whole.price == 20 && changed.size() == 1,
                changed + " piece " + piece.price + " / " + piece.sellUnit + " other " + other.price);
    }

    /** 모드팩 + Brewin' And Chewin' 에서만: 술통 술이 식품 상인 「음료·주류」에 오르고, 재료를 모두 사서 빚어 팔아도 한 잔에 0 ~ 60 G 남는다 (술집 술과 비슷). */
    private static void kegShop() {
        String name = "3.94.10 BC-1 (only with Brewin' And Chewin') the keg drinks sell at the food merchant like the tavern's, and brewing them leaves 0 to 60 G a drink "
                + "(from bought ingredients, or from what the ingredients sell for when no shop sells one — wheat seeds)";
        net.minecraft.world.item.Item beer = net.minecraftforge.registries.ForgeRegistries.ITEMS.getValue(new net.minecraft.resources.ResourceLocation("brewinandchewin:beer"));
        ShopLoader.Loaded loaded = com.rtshop.shop.ShopServer.loaded();
        if (beer == null || beer == net.minecraft.world.item.Items.AIR || loaded == null) {
            SelfTest.check(name, true, "(Brewin' And Chewin' not present)");
            return;
        }
        java.util.Map<String, Double> best = new java.util.TreeMap<>();
        for (com.rtshop.shop.ShopData d : loaded.shops.values()) {
            for (com.rtshop.shop.ShopData.Entry e : d.entries) {
                net.minecraft.resources.ResourceLocation rl = net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(e.stack.getItem());
                if (rl == null || !rl.getNamespace().equals("brewinandchewin") || !e.sellable || e.sellUnit <= 0 || e.stack.hasTag()) continue;
                if (!(e.stack.getItem() instanceof net.minecraft.world.item.Item) || !e.stack.isEdible()) continue;
                best.merge(rl.getPath(), e.sellUnit, Math::max);
            }
        }
        java.util.Map<String, ShopLoader.BuyRoute> routes = ShopLoader.buyRoutes(loaded);
        // 재료를 모두 상점에서 살 수 있으면 그 사는 값, 아니면(밀 씨앗처럼 상점이 그냥 팔지 않는 재료) 값 계산의 원가(재료를 팔 때 받는 값)로 본다
        java.util.Map<String, ShopLoader.Price> priceById = new java.util.HashMap<>();
        for (ShopLoader.Price p : loaded.prices.values()) {
            if (p.stack == null || p.stack.hasTag()) continue;
            net.minecraft.resources.ResourceLocation rl = net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(p.stack.getItem());
            if (rl != null) priceById.putIfAbsent(rl.toString(), p);
        }
        double restaurantNow = 1 + com.rtshop.shop.Restaurant.config().bonus;
        List<String> rows = new java.util.ArrayList<>();
        int drinks = 0, bought = 0;
        double max = -1e9, min = 1e9;
        for (java.util.Map.Entry<String, Double> e : best.entrySet()) {
            String id = "brewinandchewin:" + e.getKey();
            ShopLoader.BuyRoute br = routes.get(id);
            double cost;
            if (br != null && br.cost() >= 0.005 && "brewinandchewin:keg_pouring".equals(br.type())) {
                cost = br.cost();
                bought++;
            } else {
                ShopLoader.Price p = priceById.get(id);
                if (p == null || p.cost < 0.005 || p.basis == null || !p.basis.startsWith("brewinandchewin:pouring/")) continue;
                cost = p.cost;
            }
            double gain = e.getValue() / restaurantNow - cost;
            drinks++;
            max = Math.max(max, gain);
            min = Math.min(min, gain);
            rows.add(String.format(java.util.Locale.ROOT, "%s %.0f-%.0f=%+.0f", e.getKey(), e.getValue(), cost, gain));
        }
        SelfTest.check(name, drinks >= 12 && bought >= 3 && min > -1 && max < 60,
                "drinks " + drinks + " (all bought " + bought + ") gain " + Math.round(min) + " to " + Math.round(max) + " | " + rows);
    }

    private static RecipeSolver.Recipe recipe(String id, String type, String out) {
        RecipeSolver.Recipe r = new RecipeSolver.Recipe();
        r.id = id;
        r.type = type;
        r.outputs.add(new RecipeSolver.Out(out, 1));
        return r;
    }

    private static void machineRoutes() {
        boolean createBanned = ShopLoader.machineBannedForTest("create:emptying");
        RecipeSolver.Recipe drain = recipe("brewinandchewin:emptying/create/milk_bucket", "create:emptying", "minecraft:bucket");
        RecipeSolver.Recipe keg = recipe("brewinandchewin:fermenting/beer", "brewinandchewin:fermenting", "brewinandchewin:beer");
        RecipeSolver.Recipe vanilla = recipe("minecraft:bucket", "minecraft:crafting_shaped", "minecraft:bucket");
        RecipeSolver.Recipe ownThing = recipe("othermod:milling/flour", "create:milling", "create:wheat_flour");
        SelfTest.check("3.94.10 BC-1 a recipe another mod adds for a machine of a blocked mod (Brewin' And Chewin's create:emptying: milk bucket -> empty bucket) does not set prices, "
                        + "the keg's own recipes and vanilla ones still do, and one that makes the blocked mod's own thing is kept to price it",
                !createBanned || (ShopLoader.foreignBannedRouteForTest(drain) && !ShopLoader.foreignBannedRouteForTest(keg)
                        && !ShopLoader.foreignBannedRouteForTest(vanilla) && !ShopLoader.foreignBannedRouteForTest(ownThing)),
                "create blocked " + createBanned + " · drain " + ShopLoader.foreignBannedRouteForTest(drain) + " · keg " + ShopLoader.foreignBannedRouteForTest(keg)
                        + " · vanilla " + ShopLoader.foreignBannedRouteForTest(vanilla) + " · own " + ShopLoader.foreignBannedRouteForTest(ownThing));
    }
}
