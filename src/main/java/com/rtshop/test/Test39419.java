package com.rtshop.test;

import com.mojang.authlib.GameProfile;
import com.rtshop.gacha.Gacha;
import com.rtshop.gacha.GachaConfig;
import com.rtshop.item.PetStore;
import com.rtshop.item.PetSummonItem;
import com.rtshop.land.Mounts;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.entity.animal.horse.Donkey;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.registries.ForgeRegistries;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * 3.94.19 자체 점검:
 * PT-2 (사용자 12-06 09:23 "펫 넣어 두기 기능을 만들어줘."): 웅크린 채 종이를 들고 내 펫을 우클릭하면 펫 소환권에 들어가고,
 * 그 소환권을 쓰면 같은 펫(이름 · 체력 · 무늬 · 장비 · 펫 가방)이 그대로 나온다. 남의 펫 · 야생 동물 · 누가 탄 펫 · 빈사 펫은 그대로.
 */
final class Test39419 {
    private Test39419() {
    }

    static void run(MinecraftServer server, ServerLevel level, FakePlayer a) {
        SelfTest.section("3.94.19 (12-06 09:23 PT-2: put your own pet back into a Pet Summon with paper and bring the same pet back)");
        Test389.step("store and bring back", () -> vanilla(level, a));
        Test389.step("every gacha pet", () -> pool(level, a));
    }

    /** 가방에서 넣어 둔 펫 소환권을 꺼낸다 (없으면 빈 것). */
    private static ItemStack take(FakePlayer p) {
        Inventory inv = p.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack s = inv.getItem(i);
            if (PetSummonItem.stored(s)) {
                inv.setItem(i, ItemStack.EMPTY);
                return s;
            }
        }
        return ItemStack.EMPTY;
    }

    /** 웅크리고 종이를 든 채 우클릭 (실제 상호작용 경로 — Forge 이벤트를 거친다). */
    private static InteractionResult sneakPaper(FakePlayer p, Entity e, int paper) {
        p.setShiftKeyDown(true);
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.PAPER, paper));
        return p.interactOn(e, InteractionHand.MAIN_HAND);
    }

    private static int paper(FakePlayer p) {
        ItemStack s = p.getMainHandItem();
        return s.is(Items.PAPER) ? s.getCount() : 0;
    }

    private static String keys(List<Component> tip) {
        StringBuilder sb = new StringBuilder();
        for (Component c : tip) {
            if (c.getContents() instanceof TranslatableContents tc) {
                sb.append(tc.getKey());
                for (Object o : tc.getArgs()) sb.append('|').append(o instanceof Component cc ? cc.getString() : String.valueOf(o));
                sb.append('\n');
            }
        }
        return sb.toString();
    }

    private static String describe(Entity e) {
        if (e == null) return "null";
        return ForgeRegistries.ENTITY_TYPES.getKey(e.getType()) + " alive=" + e.isAlive() + " removed=" + e.isRemoved() + " owner=" + Mounts.ownerOf(e)
                + " name=" + e.getName().getString();
    }

    private static String hierarchy(Entity e) {
        StringBuilder sb = new StringBuilder();
        for (Class<?> c = e.getClass(); c != null && c != Object.class; c = c.getSuperclass()) {
            if (sb.length() > 0) sb.append(" < ");
            sb.append(c.getSimpleName());
        }
        sb.append(" · ownable=").append(e instanceof net.minecraft.world.entity.OwnableEntity)
                .append(" · inventoryScreen=").append(e instanceof net.minecraft.world.entity.HasCustomInventoryScreen);
        return sb.toString();
    }

    private static void vanilla(ServerLevel level, FakePlayer a) {
        BlockPos at = level.getSharedSpawnPos().above(8);
        level.getChunkAt(at);
        Vec3 v = Vec3.atBottomCenterOf(at);
        FakePlayer b = FakePlayerFactory.get(level, new GameProfile(UUID.nameUUIDFromBytes("rtshop-selftest-pt2-b".getBytes(StandardCharsets.UTF_8)), "rtshop_pt2_b"));
        List<Entity> made = new ArrayList<>();
        int max = PetStore.maxBytes;
        try {
            a.getInventory().clearContent();
            b.getInventory().clearContent();
            // 1. 이름 · 다친 몸 · 목걸이 색이 있는 내 늑대를 넣어 둔다
            Wolf w = EntityType.WOLF.create(level);
            w.moveTo(v.x, v.y, v.z, 0, 0);
            w.tame(a);
            w.setCustomName(Component.literal("바둑이"));
            w.setCollarColor(DyeColor.LIME);
            level.addFreshEntity(w);
            made.add(w);
            w.setHealth(7f);
            UUID wid = w.getUUID();
            int before = PetStore.storedForTest;
            InteractionResult r = sneakPaper(a, w, 3);
            int left = paper(a);
            ItemStack t1 = take(a);
            Component cn = PetSummonItem.storedCustomName(t1);
            SelfTest.check("3.94.19 PT-2 sneak + right-click my wolf holding paper puts it into a Pet Summon: the wolf is gone, one sheet of paper is spent "
                            + "and the bag holds a ticket with the wolf's data under its name",
                    r.consumesAction() && w.isRemoved() && left == 2 && PetStore.storedForTest == before + 1 && PetSummonItem.stored(t1)
                            && "minecraft:wolf".equals(PetSummonItem.entityOf(t1)) && cn != null && cn.getString().equals("바둑이"),
                    r + " removed=" + w.isRemoved() + " paper=" + left + " ticket=" + t1.getTag());
            List<Component> tip = new ArrayList<>();
            t1.getItem().appendHoverText(t1, level, tip, TooltipFlag.NORMAL);
            String k = keys(tip);
            SelfTest.check("3.94.19 PT-2 the stored ticket tells which pet is inside, its health (7 / 20) and how to bring it back, and every ticket tells how to store",
                    k.contains("item.rtshop.pet_summon.stored|바둑이") && k.contains("item.rtshop.pet_summon.stored_health|7|20")
                            && k.contains("item.rtshop.pet_summon.stored_tip") && k.contains("item.rtshop.pet_summon.store_tip"), k);

            // 2. 소환권을 땅에 쓰면 같은 늑대가 그대로
            a.setShiftKeyDown(false);
            a.setItemInHand(InteractionHand.MAIN_HAND, t1);
            PetSummonItem.lastForTest = null;
            BlockPos ground = at.below();
            InteractionResult ur = t1.getItem().useOn(new UseOnContext(a, InteractionHand.MAIN_HAND,
                    new BlockHitResult(Vec3.atCenterOf(ground), Direction.UP, ground, false)));
            Entity back = PetSummonItem.lastForTest;
            if (back != null) made.add(back);
            boolean same = back instanceof Wolf bw0 && bw0.isAlive() && !bw0.isRemoved()
                    && bw0.getCustomName() != null && "바둑이".equals(bw0.getCustomName().getString())
                    && Math.abs(bw0.getHealth() - 7f) < 0.01 && bw0.getCollarColor() == DyeColor.LIME && a.getUUID().equals(bw0.getOwnerUUID())
                    && bw0.getTags().contains(PetSummonItem.PET_TAG) && !bw0.isOrderedToSit() && bw0.getUUID().equals(wid);
            SelfTest.check("3.94.19 PT-2 using the ticket brings the same wolf back (name, 7 health, lime collar, owner, same UUID, standing) and uses the ticket up",
                    ur.consumesAction() && same && a.getMainHandItem().isEmpty(), ur + " " + describe(back) + " hand=" + a.getMainHandItem()
                            + (back instanceof Wolf x ? " hp=" + x.getHealth() + " collar=" + x.getCollarColor() + " tag=" + x.getTags().contains(PetSummonItem.PET_TAG)
                            + " sit=" + x.isOrderedToSit() + " sameUuid=" + x.getUUID().equals(wid) : ""));
            if (!(back instanceof Wolf bw)) {
                return;
            }

            // 3. 웅크리지 않으면 · 남의 펫 · 야생 동물은 그대로 (종이도 그대로)
            a.setShiftKeyDown(false);
            a.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.PAPER, 2));
            a.interactOn(bw, InteractionHand.MAIN_HAND);
            boolean notSneak = !bw.isRemoved() && paper(a) == 2;
            bw.setOrderedToSit(false);
            sneakPaper(b, bw, 1);
            boolean other = !bw.isRemoved() && paper(b) == 1 && take(b).isEmpty();
            Cow cow = EntityType.COW.create(level);
            cow.moveTo(v.x, v.y, v.z, 0, 0);
            sneakPaper(a, cow, 2);
            boolean wild = !cow.isRemoved() && paper(a) == 2 && take(a).isEmpty();
            SelfTest.check("3.94.19 PT-2 nothing is stored without sneaking, by someone who is not the owner, or from a wild animal — and no paper is spent",
                    notSneak && other && wild, "notSneak=" + notSneak + " other=" + other + " wild=" + wild);

            // 4. 누가 탄 당나귀는 그대로, 내리면 안장 · 상자 · 다이아몬드째 넣고 꺼낸다
            Donkey d = EntityType.DONKEY.create(level);
            d.moveTo(v.x + 2, v.y, v.z, 0, 0);
            level.addFreshEntity(d);
            made.add(d);
            d.tameWithName(a);
            d.getSlot(400).set(new ItemStack(Items.SADDLE));
            d.getSlot(499).set(new ItemStack(Items.CHEST));
            d.getSlot(500).set(new ItemStack(Items.DIAMOND, 3));
            b.startRiding(d, true);
            sneakPaper(a, d, 2);
            boolean ridden = !d.isRemoved() && paper(a) == 2;
            b.stopRiding();
            sneakPaper(a, d, 2);
            ItemStack t2 = take(a);
            Entity back2 = t2.isEmpty() ? null : PetSummonItem.summon(a, t2, v);
            if (back2 != null) made.add(back2);
            boolean goods = back2 instanceof Donkey bd && bd.hasChest() && bd.isSaddled() && bd.getSlot(500).get().is(Items.DIAMOND)
                    && bd.getSlot(500).get().getCount() == 3 && a.getUUID().equals(bd.getOwnerUUID());
            SelfTest.check("3.94.19 PT-2 a donkey someone is riding is not stored; once free it is stored and comes back with its saddle, its chest "
                            + "and the 3 diamonds inside, still mine",
                    ridden && d.isRemoved() && goods, "ridden=" + ridden + " stored=" + d.isRemoved() + " back=" + describe(back2));

            // 5. 끈에 묶인 펫: 끈은 그 자리에 떨어지고, 남에게 준 소환권은 받은 사람의 펫으로
            bw.setLeashedTo(a, true);
            BlockPos wp = bw.blockPosition();
            sneakPaper(a, bw, 2);
            ItemStack t3 = take(a);
            List<ItemEntity> leads = level.getEntitiesOfClass(ItemEntity.class, new AABB(wp).inflate(4), ie -> ie.getItem().is(Items.LEAD));
            boolean leash = bw.isRemoved() && !t3.isEmpty() && !leads.isEmpty() && !t3.getTag().getCompound(PetSummonItem.STORED).contains("Leash");
            leads.forEach(Entity::discard);
            Entity back3 = t3.isEmpty() ? null : PetSummonItem.summon(b, t3, v);
            if (back3 != null) made.add(back3);
            boolean traded = back3 instanceof Wolf tw0 && b.getUUID().equals(tw0.getOwnerUUID())
                    && b.getUUID().equals(tw0.getPersistentData().getUUID(Mounts.OWNER_KEY));
            SelfTest.check("3.94.19 PT-2 storing a leashed pet drops the lead where it stood (the ticket keeps no leash); a ticket given to someone else "
                            + "brings the pet back as theirs",
                    leash && traded, "leash=" + leash + " leads=" + leads.size() + " back=" + describe(back3));

            // 6. 소환권에 담기에 너무 큰 펫 · 빈사 상태의 펫은 그대로
            if (back3 instanceof Wolf tw) {
                PetStore.maxBytes = 10;
                sneakPaper(b, tw, 1);
                boolean big = !tw.isRemoved() && paper(b) == 1 && take(b).isEmpty();
                PetStore.maxBytes = max;
                com.rtshop.pvp.PetGuard.down(tw, 30);
                sneakPaper(b, tw, 1);
                boolean downed = !tw.isRemoved() && paper(b) == 1 && take(b).isEmpty();
                tw.getPersistentData().remove(com.rtshop.pvp.PetGuard.DOWN_TAG);
                SelfTest.check("3.94.19 PT-2 a pet too big for a ticket, or a downed pet (PvP pet guard), stays out and keeps the paper",
                        big && downed, "big=" + big + " downed=" + downed);
            }

            // 7. 마법으로 불러낸 탈것은 펫이 아니다 (아이언의 주문서가 있는 모드팩에서)
            EntityType<?> summonedHorse = null;
            for (EntityType<?> t : ForgeRegistries.ENTITY_TYPES) {
                ResourceLocation id = ForgeRegistries.ENTITY_TYPES.getKey(t);
                if (id != null && id.getNamespace().equals("irons_spellbooks") && (id.getPath().contains("horse") || id.getPath().contains("steed"))) {
                    summonedHorse = t;
                    break;
                }
            }
            if (summonedHorse == null) {
                SelfTest.info("3.94.19 PT-2 no spell-summoned horse (irons_spellbooks …horse / …steed) in this pack — spell summons are refused by their mod name anyway");
            } else {
                Entity sh = summonedHorse.create(level);
                if (sh instanceof AbstractHorse h) h.tameWithName(a);
                boolean notPet = sh != null && PetStore.check(a, sh) == PetStore.Check.NOT_PET;
                SelfTest.check("3.94.19 PT-2 a horse summoned by a spell (" + ForgeRegistries.ENTITY_TYPES.getKey(summonedHorse) + ") can't be put into a ticket",
                        notPet, describe(sh));
                if (sh != null) sh.discard();
            }
        } finally {
            PetStore.maxBytes = max;
            a.setShiftKeyDown(false);
            b.setShiftKeyDown(false);
            b.stopRiding();
            for (Entity e : made) {
                if (!e.isRemoved()) e.discard();
            }
            a.getInventory().clearContent();
            b.getInventory().clearContent();
        }
    }

    private static void pool(ServerLevel level, FakePlayer a) {
        BlockPos at = level.getSharedSpawnPos().above(8);
        level.getChunkAt(at);
        Vec3 v = Vec3.atBottomCenterOf(at);
        List<String> fails = new ArrayList<>();
        String fantasy = null;
        int tested = 0;
        a.getInventory().clearContent();
        try {
            for (GachaConfig.Entry e : GachaConfig.get().pool("pet")) {
                if (Gacha.isShardEntry(e)) {
                    continue;
                }
                Entity pet = PetSummonItem.summon(a, Gacha.stackOf(e, "pet"), v);
                if (pet == null) {
                    fails.add(e.entity + " (not summoned)");
                    continue;
                }
                tested++;
                if (fantasy == null && e.entity.startsWith("fantasy:")) fantasy = e.entity + ": " + hierarchy(pet);
                sneakPaper(a, pet, 1);
                ItemStack t = take(a);
                if (!pet.isRemoved() || t.isEmpty()) {
                    fails.add(e.entity + " (not stored: " + PetStore.check(a, pet) + ")");
                    pet.discard();
                    continue;
                }
                Entity back = PetSummonItem.summon(a, t, v);
                if (back == null || back.getType() != pet.getType() || !back.isAlive() || !a.getUUID().equals(Mounts.ownerOf(back))) {
                    fails.add(e.entity + " (came back as " + describe(back) + ")");
                }
                if (back != null) back.discard();
            }
        } finally {
            a.setShiftKeyDown(false);
            a.getInventory().clearContent();
        }
        SelfTest.check("3.94.19 PT-2 every pet in the gacha can be put into a Pet Summon with paper and comes back as the same kind, still mine ("
                + tested + " pets)", tested > 0 && fails.isEmpty(), fails);
        if (fantasy != null) SelfTest.info("3.94.19 PT-2 Fantasy Mounts class line — " + fantasy);
    }
}
