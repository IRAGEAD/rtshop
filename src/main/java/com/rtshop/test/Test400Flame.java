package com.rtshop.test;

import com.rtshop.arrow.ArrowKind;
import com.rtshop.arrow.ArrowPick;
import com.rtshop.arrow.EffectArrow;
import com.rtshop.arrow.EffectArrows;
import com.rtshop.arrow.FirstFlame;
import com.rtshop.arrow.FirstFlameArrow;
import com.rtshop.quest.QuestDef;
import com.rtshop.quest.QuestManager;
import com.rtshop.shop.ShopServer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ArrowItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.util.FakePlayer;

import java.util.ArrayList;
import java.util.List;

/**
 * 4.0.0 최초의 불꽃을 담은 화살 (사용자 12-08 15:30 · 15:31 · 15:41 답): 등록 · 숨은 이야기 네 걸음 · 한 사람에 한 발(묶임 · 잃으면 다시) ·
 * 고를 때만 나감 · 피해 ×3 (언데드 ×1.5 더) · 낙인 초당 3 (불 면역도) · 파문 8 · 돌아옴 · 재사용 대기 10초.
 */
final class Test400Flame {
    private Test400Flame() {
    }

    private static final int X = 3400, Y = 250, Z = 3520;

    static void run(MinecraftServer server, ServerLevel level) {
        FakePlayer p = Test398.fresh(level, "t400_flame");
        FakePlayer other = Test398.fresh(level, "t400_flame_other");
        List<Entity> spawned = new ArrayList<>();
        try {
            registry(level);
            story();
            binding(p, other);
            choosing(p, other);
            shooting(level, p, spawned);
        } finally {
            for (Entity e : spawned) if (e.isAlive()) e.discard();
            for (Entity e : level.getEntitiesOfClass(Entity.class, new AABB(X - 10, Y - 10, Z - 10, X + 20, Y + 20, Z + 60),
                    e -> e instanceof AbstractArrow || e instanceof ItemEntity)) e.discard();
            FirstFlame.clearForTest();
            for (FakePlayer f : new FakePlayer[]{p, other}) {
                QuestManager.setFlag(f, FirstFlame.FLAG, false);
                FirstFlame.resetForTest(f);
                ArrowPick.set(f, "");
                f.getCooldowns().removeCooldown(EffectArrows.FIRST_FLAME.get());
                f.getInventory().clearContent();
                f.getEnderChestInventory().clearContent();
            }
        }
    }

    private static Item ff() {
        return EffectArrows.FIRST_FLAME.get();
    }

    private static void registry(ServerLevel level) {
        ItemStack s = new ItemStack(ff());
        boolean dmg = level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolder(FirstFlame.DAMAGE).isPresent();
        boolean noShop = ShopServer.loaded().prices.get(FirstFlame.ITEM_ID) == null;
        boolean noRecipe = true;
        for (var r : level.getServer().getRecipeManager().getRecipes()) {
            if (r.getResultItem(level.registryAccess()).is(ff())) noRecipe = false;
        }
        SelfTest.check("4.0.0 First Flame: one arrow item (in #minecraft:arrows, stacks to 1, epic, glinting, fireproof), its own flying entity and death message type, "
                        + "and no shop price or recipe (only the hidden story gives it)",
                s.is(ItemTags.ARROWS) && s.getMaxStackSize() == 1 && s.getRarity() == Rarity.EPIC && s.hasFoil() && ff().isFireResistant()
                        && EffectArrows.FIRST_FLAME_ARROW.get() != null && dmg && noShop && noRecipe,
                s.getMaxStackSize() + " " + s.getRarity() + " foil " + s.hasFoil() + " · damage type " + dmg + " · shop " + !noShop + " · recipe " + !noRecipe);
    }

    private static void story() {
        QuestManager.Loaded l = QuestManager.loaded();
        QuestDef q1 = l.quests.get("hidden_flame_1"), q2 = l.quests.get("hidden_flame_2"), q3 = l.quests.get("hidden_flame_3"), q4 = l.quests.get("hidden_flame_4");
        boolean ok = q1 != null && q2 != null && q3 != null && q4 != null;
        StringBuilder why = new StringBuilder();
        if (ok) {
            boolean boss = false, pay = false;
            for (QuestDef.Objective o : q1.objectives) boss |= o.type == QuestDef.Type.KILL && (o.target.equals("cataclysm:ignis") || o.target.equals("minecraft:wither"));
            for (QuestDef.Objective o : q3.objectives) pay |= o.type == QuestDef.Type.PAY && o.count == 100000;
            ok = q1.requires.contains("story_5_12") && q2.requires.contains("hidden_flame_1") && q3.requires.contains("hidden_flame_2") && q4.requires.contains("hidden_flame_3")
                    && "shop_blacksmith".equals(q3.giver) && q4.rewardFlags.contains(FirstFlame.FLAG) && boss && pay;
            why.append(q1.requires).append(' ').append(q3.giver).append(' ').append(q4.rewardFlags).append(" boss ").append(boss).append(" pay ").append(pay);
        }
        SelfTest.check("4.0.0 First Flame: the hidden story opens after the Finale in four steps — put Ignis to sleep again (the seventh day), a vessel for the spark (Isabel), "
                + "the arrowhead from Bram (100,000 G), and the empty line (Isabel hands over the arrow)", ok, why.toString());
    }

    private static int count(FakePlayer p) {
        int n = 0;
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) if (FirstFlame.is(p.getInventory().getItem(i))) n += p.getInventory().getItem(i).getCount();
        return n;
    }

    private static int slotOf(FakePlayer p) {
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) if (FirstFlame.is(p.getInventory().getItem(i))) return i;
        return -1;
    }

    private static void binding(FakePlayer p, FakePlayer other) {
        boolean none = !FirstFlame.check(p) && count(p) == 0;
        QuestManager.setFlag(p, FirstFlame.FLAG, true);
        boolean given = FirstFlame.check(p);
        String id = FirstFlame.currentId(p);
        ItemStack mine = p.getInventory().getItem(Math.max(0, slotOf(p)));
        boolean once = !FirstFlame.check(p) && count(p) == 1;
        SelfTest.check("4.0.0 First Flame: nothing before the story's last step; with its mark the arrow is put in your hand (your name and its number on it), and only one",
                none && given && once && !id.isEmpty() && p.getUUID().equals(FirstFlame.ownerOf(mine)) && id.equals(FirstFlame.idOf(mine)),
                none + " " + given + " " + once + " · " + id + " · " + FirstFlame.ownerOf(mine));
        // 버리기: 손을 떠나지 않음
        int slot = slotOf(p);
        ItemStack out = p.getInventory().removeItem(slot, 1);
        ItemEntity dropped = p.drop(out, false);
        boolean kept = dropped == null && count(p) == 1;
        // 남의 손에 들어간 것 · 옛 번호의 것은 재로
        int faded = FirstFlame.fadedForTest;
        other.getInventory().setItem(3, p.getInventory().getItem(slotOf(p)).copy());
        FirstFlame.check(other);
        ItemStack stale = p.getInventory().getItem(slotOf(p)).copy();
        stale.getOrCreateTagElement("rtshop_ff").putString("id", "old-number");
        p.getInventory().setItem(30, stale);
        FirstFlame.check(p);
        boolean ash = count(other) == 0 && count(p) == 1 && FirstFlame.idOf(p.getInventory().getItem(slotOf(p))).equals(id) && FirstFlame.fadedForTest == faded + 2;
        SelfTest.check("4.0.0 First Flame is bound: it can't be thrown away, and a copy in someone else's bag or with an old number crumbles to ash",
                kept && ash, kept + " · other " + count(other) + " · mine " + count(p) + " · faded " + (FirstFlame.fadedForTest - faded));
        // 엔더 상자에 둔 것은 그대로 · 잃으면 새 번호로 다시
        ItemStack held = p.getInventory().removeItem(slotOf(p), 1);
        p.getEnderChestInventory().setItem(0, held);
        boolean stays = !FirstFlame.check(p) && count(p) == 0 && FirstFlame.is(p.getEnderChestInventory().getItem(0));
        p.getEnderChestInventory().clearContent();
        boolean back = FirstFlame.check(p) && count(p) == 1 && !FirstFlame.currentId(p).equals(id);
        SelfTest.check("4.0.0 First Flame: kept in your ender chest it stays put; lost (death · a chest · someone else) it soon comes back to your hand with a new number",
                stays && back, stays + " · " + back + " · " + id + " → " + FirstFlame.currentId(p));
    }

    private static void choosing(FakePlayer p, FakePlayer other) {
        ItemStack bow = new ItemStack(Items.BOW), crossbow = new ItemStack(Items.CROSSBOW);
        p.getInventory().setItem(20, new ItemStack(Items.ARROW, 16));   // 가방에서 불꽃 화살(앞 칸)보다 뒤
        ArrowPick.set(p, "");
        ItemStack notChosen = p.getProjectile(bow);
        ArrowPick.set(p, FirstFlame.ITEM_ID);
        ItemStack chosen = p.getProjectile(bow);
        ItemStack cross = p.getProjectile(crossbow);
        List<ArrowPick.Choice> wheel = ArrowPick.choices(p, bow);
        boolean last = !wheel.isEmpty() && wheel.get(wheel.size() - 1).key().equals(FirstFlame.ITEM_ID);
        boolean noCross = ArrowPick.choices(p, crossbow).stream().noneMatch(c -> c.key().equals(FirstFlame.ITEM_ID));
        other.getInventory().setItem(0, p.getInventory().getItem(slotOf(p)).copy());
        boolean notTheirs = ArrowPick.choices(other, bow).stream().noneMatch(c -> c.key().equals(FirstFlame.ITEM_ID));
        other.getInventory().clearContent();
        SelfTest.check("4.0.0 First Flame flies only when chosen in the arrow wheel (else the bow takes other arrows), only from a bow, and shows in the wheel (last) only to its owner",
                notChosen.is(Items.ARROW) && FirstFlame.is(chosen) && cross.is(Items.ARROW) && last && noCross && notTheirs,
                notChosen + " · " + chosen + " · crossbow " + cross + " · last " + last + " · " + noCross + " · " + notTheirs);
    }

    // ------------------------------------------------------------------ 쏘아 보기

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

    private static Vec3 mid(LivingEntity e) {
        return e.position().add(0, e.getBbHeight() * 0.5, 0);
    }

    private static AbstractArrow fly(ServerLevel level, AbstractArrow a, Vec3 at) {
        a.setPos(at.x - 2.5, at.y, at.z);
        a.setDeltaMovement(new Vec3(2.0, 0, 0));
        a.setCritArrow(false);
        level.addFreshEntity(a);
        for (int i = 0; i < 6 && a.isAlive(); i++) a.tick();
        return a;
    }

    private static void shooting(ServerLevel level, FakePlayer p, List<Entity> spawned) {
        level.getChunkAt(new BlockPos(X, Y, Z));
        level.getChunkAt(new BlockPos(X, Y, Z + 40));
        for (int x = X - 4; x <= X + 8; x++) {
            for (int z = Z - 2; z <= Z + 44; z++) {
                for (int y = Y - 1; y <= Y + 3; y++) {
                    BlockPos bp = new BlockPos(x, y, z);
                    if (!level.getBlockState(bp).isAir()) level.setBlock(bp, Blocks.AIR.defaultBlockState(), 2);
                }
            }
        }
        p.setPos(X - 6, Y, Z - 6);
        String id = FirstFlame.currentId(p);
        // 쏘면: 재사용 대기 10초 · 날아가 있는 동안 (고른 것이어도 그동안은 다른 화살로)
        ItemStack ffStack = p.getInventory().getItem(slotOf(p));
        AbstractArrow made = ((ArrowItem) ffStack.getItem()).createArrow(level, ffStack, p);
        boolean cooling = p.getCooldowns().isOnCooldown(ff()) && made instanceof FirstFlameArrow fa && id.equals(fa.flameId());
        ItemStack during = p.getProjectile(new ItemStack(Items.BOW));
        SelfTest.check("4.0.0 First Flame: loosing it starts a 10 s cooldown, and meanwhile the bow shoots other arrows even though it is chosen",
                cooling && during.is(Items.ARROW), cooling + " · " + during);
        p.getCooldowns().removeCooldown(ff());
        // 피해 ×3 (돼지, 효과 없는 조명 화살과 견줌) · 파문 8 (곁 1.5칸) · 멀리(5칸)는 그대로 · 낙인
        p.getInventory().removeItem(slotOf(p), 1);   // 쏘아서 가방에서 빠진 것처럼
        LivingEntity pigA = target(level, EntityType.PIG, X, Y, Z, spawned);
        LivingEntity pigB = target(level, EntityType.PIG, X, Y, Z + 6, spawned);
        LivingEntity near = target(level, EntityType.PIG, X + 1.5, Y, Z + 7, spawned);
        LivingEntity far = target(level, EntityType.PIG, X + 5, Y, Z + 6, spawned);
        fly(level, new EffectArrow(level, p, ArrowKind.TORCH), mid(pigA));
        int returned = FirstFlame.returnedForTest;
        fly(level, new FirstFlameArrow(level, p, id), mid(pigB));
        float plain = 500 - pigA.getHealth(), flame = 500 - pigB.getHealth(), ripple = 500 - near.getHealth();
        boolean home = FirstFlame.returnedForTest == returned + 1 && count(p) == 1 && id.equals(FirstFlame.idOf(p.getInventory().getItem(slotOf(p))));
        SelfTest.check("4.0.0 First Flame hits for ×3 (against an arrow without a damage effect), its ripple deals 8 to one 1.5 blocks away but not one 5 blocks away, "
                        + "and it comes back to your bag as a spark (same number)",
                plain > 0 && flame / plain > 2.9F && flame / plain < 3.1F && ripple > 7.5F && ripple < 8.5F && far.getHealth() == 500 && home,
                plain + " → " + flame + " · ripple " + ripple + " · far " + (500 - far.getHealth()) + " · home " + home);
        // 낙인: 1초마다 3 — 불에 면역인 블레이즈에게도
        LivingEntity blaze = target(level, EntityType.BLAZE, X, Y, Z + 14, spawned);
        fly(level, new FirstFlameArrow(level, p, id), mid(blaze));
        float afterHit = blaze.getHealth(), pigBefore = pigB.getHealth();
        boolean branded = FirstFlame.brandedForTest(blaze) && FirstFlame.brandedForTest(pigB);
        FirstFlame.tickForTest(20);
        float brand = afterHit - blaze.getHealth(), pigBrand = pigBefore - pigB.getHealth();
        FirstFlame.tickForTest(100);
        boolean over = !FirstFlame.brandedForTest(blaze);
        SelfTest.check("4.0.0 First Flame's brand burns 3 every second for 5 s — even a fire-immune blaze — and then ends",
                branded && Math.abs(brand - 3F) < 0.01F && Math.abs(pigBrand - 3F) < 0.01F && over, branded + " · blaze " + brand + " · pig " + pigBrand + " · ended " + over);
        // 언데드 ×1.5 더 (허스크: 조명 화살의 4.5 배)
        LivingEntity h1 = target(level, EntityType.HUSK, X, Y, Z + 20, spawned);
        LivingEntity h2 = target(level, EntityType.HUSK, X, Y, Z + 26, spawned);
        fly(level, new EffectArrow(level, p, ArrowKind.TORCH), mid(h1));
        fly(level, new FirstFlameArrow(level, p, id), mid(h2));
        float hp = 500 - h1.getHealth(), hf = 500 - h2.getHealth();
        SelfTest.check("4.0.0 First Flame deals another ×1.5 to the undead (×4.5 against a husk)", hp > 0 && hf / hp > 4.3F && hf / hp < 4.7F, hp + " → " + hf);
        // 블록에 꽂혀도 · 3초 날아도 돌아옴, 옛 번호의 화살은 그냥 사라짐
        p.getInventory().removeItem(slotOf(p), 1);
        BlockPos wall = new BlockPos(X + 2, Y, Z + 32);
        level.setBlock(wall, Blocks.STONE.defaultBlockState(), 3);
        AbstractArrow wa = fly(level, new FirstFlameArrow(level, p, id), Vec3.atCenterOf(wall).add(-0.5, 0, 0));
        boolean wallHome = !wa.isAlive() && count(p) == 1;
        p.getInventory().removeItem(slotOf(p), 1);
        FirstFlameArrow air = new FirstFlameArrow(level, p, id);
        air.setPos(X, Y + 2, Z + 38);
        air.setDeltaMovement(new Vec3(0, 0, 0.05));
        level.addFreshEntity(air);
        for (int i = 0; i < FirstFlame.RETURN_AFTER + 2 && air.isAlive(); i++) air.tick();
        boolean airHome = !air.isAlive() && count(p) == 1;
        FirstFlameArrow old = new FirstFlameArrow(level, p, "old-number");
        old.setPos(X, Y + 2, Z + 40);
        level.addFreshEntity(old);
        for (int i = 0; i < FirstFlame.RETURN_AFTER + 2 && old.isAlive(); i++) old.tick();
        boolean oldGone = !old.isAlive() && count(p) == 1;
        SelfTest.check("4.0.0 First Flame comes back after sticking in a wall or after 3 s in the air; an arrow with an old number just vanishes",
                wallHome && airHome && oldGone, wallHome + " · " + airHome + " · " + oldGone);
    }
}
