package com.rtshop.test;

import com.rtshop.arrow.ArrowEvents;
import com.rtshop.arrow.ArrowKind;
import com.rtshop.arrow.EffectArrow;
import com.rtshop.arrow.EffectArrowItem;
import com.rtshop.arrow.EffectArrows;
import com.rtshop.quest.QuestManager;
import com.rtshop.shop.ShopLoader;
import com.rtshop.shop.ShopServer;
import com.rtshop.story.StoryGates;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ArrowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionUtils;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.WallTorchBlock;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.util.FakePlayer;

import java.util.ArrayList;
import java.util.List;

/**
 * 4.0.0 효과 화살 (사용자 12-08 메모 46 · 14:35 답 · 15:25 「종류 더」): 등록 · 조합법 · 상점 값 · 장 잠금 · 실제로 쏘아 본 효과 열여섯 가지.
 */
final class Test400Arrows {
    private Test400Arrows() {
    }

    /** ArrowKind 차례 (장 → 값): 조명 바람 불꽃 서리 · 물 축복 관통 연막 속박 독구름 · 분열 표식 흡혈 폭발 · 화살비 번개. */
    private static final int[] PRICE = {10, 12, 12, 12, 18, 18, 20, 20, 25, 25, 35, 30, 35, 40, 85, 60,   // 4.1.2: 분열 30 → 35 · 화살비 50 → 60 · 4.4.0: 화살비 60 → 85
            80, 55, 25, 50};   // 4.4.0: 로켓 추진 · 지뢰 · 도탄 · 산탄
    private static final int[] MADE = {4, 4, 4, 4, 4, 4, 4, 4, 4, 4, 1, 4, 4, 2, 2, 2, 1, 2, 4, 2};

    static void run(MinecraftServer server, ServerLevel level) {
        FakePlayer p = Test398.fresh(level, "t400_archer");
        registry(server, p);
        pick(level, p);
        shop();
        gates(level);
        List<Entity> spawned = new ArrayList<>();
        try {
            behaviour(level, p, spawned);
        } finally {
            for (Entity e : spawned) if (e.isAlive()) e.discard();
            com.rtshop.arrow.ArrowClouds.clearForTest();
            for (Entity e : level.getEntitiesOfClass(Entity.class, new AABB(3390, 240, 3390, 3460, 275, 3500),
                    e -> e instanceof AbstractArrow || e instanceof net.minecraft.world.entity.LightningBolt)) e.discard();
            p.getInventory().clearContent();
        }
    }

    private static void registry(MinecraftServer server, FakePlayer p) {
        StringBuilder bad = new StringBuilder();
        for (ArrowKind k : ArrowKind.values()) {
            ItemStack s = new ItemStack(EffectArrows.item(k));
            if (!(s.getItem() instanceof EffectArrowItem ei) || ei.kind != k || !s.is(ItemTags.ARROWS)) bad.append(k.id).append(":item ");
            Recipe<?> r = server.getRecipeManager().byKey(new ResourceLocation("rtshop", k.itemId())).orElse(null);
            ItemStack out = r == null ? ItemStack.EMPTY : r.getResultItem(server.registryAccess());
            if (!out.is(s.getItem()) || out.getCount() != MADE[k.ordinal()]) bad.append(k.id).append(":recipe ");
        }
        SelfTest.check("4.0.0 · 4.4.0 twenty effect arrows are registered as arrows (in #minecraft:arrows, so bows and crossbows load them) and each has its crafting recipe",
                bad.length() == 0 && ArrowKind.values().length == 20 && EffectArrows.EFFECT_ARROW.get() != null, bad.toString());
        ItemStack bow = new ItemStack(Items.BOW);
        bow.enchant(Enchantments.INFINITY_ARROWS, 1);
        boolean plainFree = ((ArrowItem) Items.ARROW).isInfinite(new ItemStack(Items.ARROW), bow, p);
        boolean effectFree = ((ArrowItem) EffectArrows.item(ArrowKind.FIRE)).isInfinite(new ItemStack(EffectArrows.item(ArrowKind.FIRE)), bow, p);
        p.getInventory().clearContent();
        p.getInventory().add(new ItemStack(EffectArrows.item(ArrowKind.STORM), 3));
        ItemStack ammo = p.getProjectile(new ItemStack(Items.BOW));
        SelfTest.check("4.0.0 a bow takes an effect arrow from the bag as ammo, and Infinity spares only plain arrows (effect arrows are used up)",
                plainFree && !effectFree && ammo.is(EffectArrows.item(ArrowKind.STORM)), plainFree + " " + effectFree + " " + ammo);
        p.getInventory().clearContent();
    }

    /** 15:07 「화살을 바꿔가면서 쏠 수 있는 시스템」 · 15:16 「화살 바퀴 · 분열 가로/세로」: 고른 화살부터 쏘기 (서버 쪽). */
    private static void pick(ServerLevel level, FakePlayer p) {
        p.getInventory().clearContent();
        com.rtshop.arrow.ArrowPick.set(p, "");
        try {
            p.getInventory().setItem(0, new ItemStack(Items.ARROW, 16));
            p.getInventory().setItem(5, new ItemStack(EffectArrows.item(ArrowKind.FIRE), 5));
            p.getInventory().setItem(9, new ItemStack(EffectArrows.item(ArrowKind.SPLIT), 3));
            p.getInventory().setItem(12, new ItemStack(EffectArrows.item(ArrowKind.FIRE), 2));
            p.getInventory().setItem(20, PotionUtils.setPotion(new ItemStack(Items.TIPPED_ARROW, 2), Potions.POISON));
            ItemStack bow = new ItemStack(Items.BOW);
            List<com.rtshop.arrow.ArrowPick.Choice> list = com.rtshop.arrow.ArrowPick.choices(p, bow);
            StringBuilder keys = new StringBuilder();
            for (com.rtshop.arrow.ArrowPick.Choice c : list) keys.append(c.key()).append('×').append(c.count()).append(' ');
            String want = "minecraft:arrow×16 minecraft:tipped_arrow#poison×2 rtshop:fire_arrow×7 rtshop:split_arrow×3 rtshop:split_arrow|v×3 ";
            SelfTest.check("4.0.0 arrow wheel: every kind of ammo in the bag gets one entry (counts added up, plain · tipped · effect arrows in chapter order) and the split arrow gets two (sideways · up/down)",
                    keys.toString().equals(want) && com.rtshop.arrow.ArrowPick.choices(p, new ItemStack(Items.STICK)).isEmpty(), keys.toString());
            String next = com.rtshop.arrow.ArrowPick.cycle(list, "rtshop:fire_arrow", 1), prev = com.rtshop.arrow.ArrowPick.cycle(list, "minecraft:arrow", -1),
                    first = com.rtshop.arrow.ArrowPick.cycle(list, "rtshop:storm_arrow", 1);
            SelfTest.check("4.0.0 arrow switching: a tap goes to the next arrow, Shift+tap to the previous (wrapping around), and an arrow no longer in the bag starts from the first",
                    "rtshop:split_arrow".equals(next) && "rtshop:split_arrow|v".equals(prev) && "minecraft:arrow".equals(first), next + " · " + prev + " · " + first);
            ItemStack vanilla = p.getProjectile(bow);
            com.rtshop.arrow.ArrowPick.set(p, "rtshop:fire_arrow");
            ItemStack fire = p.getProjectile(bow);
            com.rtshop.arrow.ArrowPick.set(p, "minecraft:tipped_arrow#poison");
            ItemStack tipped = p.getProjectile(bow);
            com.rtshop.arrow.ArrowPick.set(p, "rtshop:storm_arrow");
            ItemStack missing = p.getProjectile(bow);
            SelfTest.check("4.0.0 the chosen arrow is shot first wherever it is in the bag (tipped arrows by potion); with nothing chosen, or the chosen one used up, the bow takes arrows as before",
                    vanilla.is(Items.ARROW) && fire == p.getInventory().getItem(5) && tipped.is(Items.TIPPED_ARROW) && PotionUtils.getPotion(tipped) == Potions.POISON
                            && missing.is(Items.ARROW),
                    vanilla + " · " + fire + " · " + tipped + " · " + missing);
            com.rtshop.arrow.ArrowPick.set(p, "rtshop:split_arrow|v");
            ItemStack split = p.getProjectile(bow);
            AbstractArrow vert = ((ArrowItem) split.getItem()).createArrow(level, split, p);
            boolean saved = "rtshop:split_arrow|v".equals(p.getPersistentData().getCompound(net.minecraft.world.entity.player.Player.PERSISTED_NBT_TAG).getString("rtshop_arrow_pick"));
            com.rtshop.arrow.ArrowPick.set(p, "rtshop:split_arrow");
            AbstractArrow flat = ((ArrowItem) split.getItem()).createArrow(level, split, p);
            SelfTest.check("4.0.0 choosing 「split · up/down」 in the wheel makes the split arrows you shoot spread vertically (「split · sideways」 as before), and the choice is kept with the player",
                    split.getItem() == EffectArrows.item(ArrowKind.SPLIT) && vert instanceof EffectArrow ve && ve.vertical() && flat instanceof EffectArrow fe && !fe.vertical() && saved,
                    split + " · " + (vert instanceof EffectArrow v1 && v1.vertical()) + " · " + (flat instanceof EffectArrow v2 && v2.vertical()) + " · saved " + saved);
        } finally {
            com.rtshop.arrow.ArrowPick.set(p, "");
            p.getInventory().clearContent();
        }
    }

    private static void shop() {
        StringBuilder got = new StringBuilder();
        boolean ok = true;
        for (ArrowKind k : ArrowKind.values()) {
            ShopLoader.Price pr = ShopServer.loaded().prices.get("rtshop:" + k.itemId());
            got.append(k.id).append(' ').append(pr == null ? "?" : pr.price + (pr.sellableSomewhere ? "s" : "")).append(" · ");
            ok &= pr != null && pr.price == PRICE[k.ordinal()] && pr.buyableSomewhere && !pr.sellableSomewhere;
        }
        SelfTest.check("4.0.0 the Blacksmith sells the effect arrows at 10 / 12 / 12 / 12 / 18 / 18 / 20 / 20 / 25 / 25 / 35 / 30 / 35 / 40 / 60 / 60 G (split 35 · volley 60 since 4.1.2) and doesn't buy them back", ok, got.toString());
        String[][] tipped = {{"poison", "12"}, {"slowness", "10"}, {"weakness", "12"}, {"healing", "18"}, {"harming", "30"}};
        StringBuilder tg = new StringBuilder();
        boolean tok = true;
        for (String[] t : tipped) {
            ItemStack s = PotionUtils.setPotion(new ItemStack(Items.TIPPED_ARROW), net.minecraftforge.registries.ForgeRegistries.POTIONS.getValue(new ResourceLocation(t[0])));
            ShopLoader.Price pr = ShopServer.loaded().prices.get(ShopLoader.key(s));
            tg.append(t[0]).append(' ').append(pr == null ? "?" : String.valueOf(pr.price)).append(" · ");
            tok &= pr != null && pr.price == Integer.parseInt(t[1]) && pr.buyableSomewhere;
        }
        ShopLoader.Price sp = ShopServer.loaded().prices.get("minecraft:spectral_arrow");
        SelfTest.check("4.0.0 tipped arrows are sold too (poison 12 · slowness 10 · weakness 12 · healing 18 · harming 30 G) and the spectral arrow costs 15 G (50 before)",
                tok && sp != null && sp.price == 15 && java.util.Arrays.asList(ShopLoader.REPRICED).contains("blacksmith:minecraft:spectral_arrow=50>15@1"),
                tg + "spectral " + (sp == null ? "?" : sp.price));
    }

    private static void gates(ServerLevel level) {
        FakePlayer g = Test398.fresh(level, "t400_newcomer");
        boolean keep = StoryGates.applyToFakeForTest;
        String[] flags = {"ch1_three_ends", "story_ch1_done", "story_ch2_done", "story_ch3_done"};
        try {
            StoryGates.applyToFakeForTest = true;
            for (String f : flags) QuestManager.setFlag(g, f, false);
            String fire = StoryGates.lockedChapter(g, new ItemStack(EffectArrows.item(ArrowKind.FIRE)));
            String frost = StoryGates.lockedChapter(g, new ItemStack(EffectArrows.item(ArrowKind.FROST)));
            String torch = StoryGates.lockedChapter(g, new ItemStack(EffectArrows.item(ArrowKind.TORCH)));
            String gust = StoryGates.lockedChapter(g, new ItemStack(EffectArrows.item(ArrowKind.GUST)));
            String plain = StoryGates.lockedChapter(g, new ItemStack(Items.ARROW));
            String spectral = StoryGates.lockedChapter(g, new ItemStack(Items.SPECTRAL_ARROW));
            String poison = StoryGates.lockedChapter(g, PotionUtils.setPotion(new ItemStack(Items.TIPPED_ARROW), Potions.POISON));
            String slow = StoryGates.lockedChapter(g, PotionUtils.setPotion(new ItemStack(Items.TIPPED_ARROW), Potions.LONG_SLOWNESS));
            String weak = StoryGates.lockedChapter(g, PotionUtils.setPotion(new ItemStack(Items.TIPPED_ARROW), Potions.WEAKNESS));
            String holy = StoryGates.lockedChapter(g, new ItemStack(EffectArrows.item(ArrowKind.HOLY)));
            String ricochet = StoryGates.lockedChapter(g, new ItemStack(EffectArrows.item(ArrowKind.RICOCHET)));
            String venom = StoryGates.lockedChapter(g, new ItemStack(EffectArrows.item(ArrowKind.VENOM)));
            String harm = StoryGates.lockedChapter(g, PotionUtils.setPotion(new ItemStack(Items.TIPPED_ARROW), Potions.HARMING));
            String blast = StoryGates.lockedChapter(g, new ItemStack(EffectArrows.item(ArrowKind.BLAST)));
            String leech = StoryGates.lockedChapter(g, new ItemStack(EffectArrows.item(ArrowKind.LEECH)));
            String mine = StoryGates.lockedChapter(g, new ItemStack(EffectArrows.item(ArrowKind.MINE)));
            String storm = StoryGates.lockedChapter(g, new ItemStack(EffectArrows.item(ArrowKind.STORM)));
            String volley = StoryGates.lockedChapter(g, new ItemStack(EffectArrows.item(ArrowKind.VOLLEY)));
            String rocket = StoryGates.lockedChapter(g, new ItemStack(EffectArrows.item(ArrowKind.ROCKET)));
            boolean start = fire != null && torch == null && gust == null && plain == null;
            SelfTest.check("4.9.6 the shop opens arrows in the same steps as gear (user's pick 「장비 단계에 맞추기」): from the start only plain · torch · gust; "
                            + "fire · frost · spectral · poison · slowness · weakness at mid Chapter 1 (with rare gear); water · blessed · piercing · smoke · snare · venom · ricochet "
                            + "and healing · harming when Chapter 1 is done (with epic gear); split · marking · leech · blast · mine · scatter after Chapter 2; volley · storm · rocket after Chapter 3",
                    start && EffectArrows.MID1.equals(fire) && EffectArrows.MID1.equals(frost) && EffectArrows.MID1.equals(spectral) && EffectArrows.MID1.equals(poison)
                            && EffectArrows.MID1.equals(slow) && EffectArrows.MID1.equals(weak) && "1장".equals(holy) && "1장".equals(ricochet) && "1장".equals(venom)
                            && "1장".equals(harm) && "2장".equals(blast) && "2장".equals(leech) && "2장".equals(mine) && "3장".equals(storm) && "3장".equals(volley)
                            && "3장".equals(rocket),
                    "plain " + plain + " torch " + torch + " gust " + gust + " | fire " + fire + " frost " + frost + " spectral " + spectral + " poison " + poison
                            + " slow " + slow + " weak " + weak + " | holy " + holy + " ricochet " + ricochet + " venom " + venom + " harm " + harm
                            + " | blast " + blast + " leech " + leech + " mine " + mine + " | storm " + storm + " volley " + volley + " rocket " + rocket);
            QuestManager.setFlag(g, "ch1_three_ends", true);
            String fire2 = StoryGates.lockedChapter(g, new ItemStack(EffectArrows.item(ArrowKind.FIRE)));
            String spectral2 = StoryGates.lockedChapter(g, new ItemStack(Items.SPECTRAL_ARROW));
            String poison2 = StoryGates.lockedChapter(g, PotionUtils.setPotion(new ItemStack(Items.TIPPED_ARROW), Potions.POISON));
            String holy2 = StoryGates.lockedChapter(g, new ItemStack(EffectArrows.item(ArrowKind.HOLY)));
            QuestManager.setFlag(g, "story_ch1_done", true);
            String holy3 = StoryGates.lockedChapter(g, new ItemStack(EffectArrows.item(ArrowKind.HOLY)));
            String blast3 = StoryGates.lockedChapter(g, new ItemStack(EffectArrows.item(ArrowKind.BLAST)));
            QuestManager.setFlag(g, "ch1_three_ends", false);
            String fire4 = StoryGates.lockedChapter(g, new ItemStack(EffectArrows.item(ArrowKind.FIRE)));
            SelfTest.check("4.9.6 leaving the three ends (mid Chapter 1) opens fire · spectral · poison arrows but not blessed; finishing Chapter 1 opens blessed but not blast; "
                            + "someone who finished Chapter 1 always has the mid-Chapter-1 arrows",
                    fire2 == null && spectral2 == null && poison2 == null && "1장".equals(holy2) && holy3 == null && "2장".equals(blast3) && fire4 == null,
                    "mid: fire " + fire2 + " spectral " + spectral2 + " poison " + poison2 + " holy " + holy2 + " → ch1 done: holy " + holy3 + " blast " + blast3
                            + " · ch1 done without the mid flag: fire " + fire4);
            int mids = 0;
            for (java.util.Map.Entry<String, String> e : EffectArrows.gates().entrySet()) if (EffectArrows.MID1.equals(e.getValue())) mids++;
            SelfTest.check("4.9.6 the shop's lock list (sent to the game for the 「1장 중반」 label) has fire · frost · spectral and the long · strong poison · slowness · weakness arrows",
                    mids == 11 && EffectArrows.gates().containsKey("minecraft:spectral_arrow") && EffectArrows.gates().containsKey("minecraft:tipped_arrow#strong_poison"),
                    "mid-Chapter-1 entries " + mids + " · " + EffectArrows.gates());
        } finally {
            StoryGates.applyToFakeForTest = keep;
            for (String f : flags) QuestManager.setFlag(g, f, false);
        }
    }

    // ------------------------------------------------------------------ 쏘아 보기

    private static final int X = 3400, Y = 250, Z = 3400;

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

    /** 표적의 가운데를 향해 서쪽 2.5칸에서 +X 로 쏜다 (속도 2, 치명 없음). 맞거나 멈출 때까지 화살만 몇 틱 돌린다. */
    private static EffectArrow shoot(ServerLevel level, FakePlayer owner, ArrowKind k, Vec3 at) {
        EffectArrow a = new EffectArrow(level, owner, k);
        a.setPos(at.x - 2.5, at.y, at.z);
        a.setDeltaMovement(new Vec3(2.0, 0, 0));
        a.setCritArrow(false);
        level.addFreshEntity(a);
        for (int i = 0; i < 6 && a.isAlive(); i++) {
            a.tick();
        }
        return a;
    }

    private static Vec3 mid(LivingEntity e) {
        return e.position().add(0, e.getBbHeight() * 0.5, 0);
    }

    private static void behaviour(ServerLevel level, FakePlayer p, List<Entity> spawned) {
        level.getChunkAt(new BlockPos(X, Y, Z));
        level.getChunkAt(new BlockPos(X + 40, Y, Z + 40));
        level.getChunkAt(new BlockPos(X, Y, Z + 80));
        for (int x = X - 4; x <= X + 8; x++) {
            for (int z = Z - 1; z <= Z + 84; z++) {
                for (int y = Y - 1; y <= Y + 12; y++) {
                    BlockPos bp = new BlockPos(x, y, z);
                    if (!level.getBlockState(bp).isAir()) level.setBlock(bp, Blocks.AIR.defaultBlockState(), 2);
                }
            }
        }
        p.setPos(X - 6, Y, Z - 4);
        level.setWeatherParameters(6000, 0, false, false);   // 비가 오면 불붙은 화살이 꺼진다
        // 불꽃: 5초 동안 불
        LivingEntity pig = target(level, EntityType.PIG, X, Y, Z, spawned);
        shoot(level, p, ArrowKind.FIRE, mid(pig));
        SelfTest.check("4.0.0 fire arrow: the hit target burns", pig.getRemainingFireTicks() > 40 && pig.getHealth() < 500, pig.getRemainingFireTicks() + " · " + pig.getHealth());
        // 서리: 느림 II · 얼어 떨림 · 불이 꺼짐
        LivingEntity pig2 = target(level, EntityType.PIG, X, Y, Z + 4, spawned);
        pig2.setSecondsOnFire(10);
        shoot(level, p, ArrowKind.FROST, mid(pig2));
        MobEffectInstance slow = pig2.getEffect(MobEffects.MOVEMENT_SLOWDOWN);
        SelfTest.check("4.0.0 frost arrow: Slowness II for 3 s, the target freezes and its fire goes out",
                slow != null && slow.getAmplifier() == ArrowKind.FROST_AMP && slow.getDuration() > 40 && pig2.getTicksFrozen() >= pig2.getTicksRequiredToFreeze() && !pig2.isOnFire(),
                slow + " · frozen " + pig2.getTicksFrozen() + " · fire " + pig2.getRemainingFireTicks());
        // 축복: 언데드에게 × 1.5 (같은 속도의 조명 화살과 견줌)
        LivingEntity husk1 = target(level, EntityType.HUSK, X, Y, Z + 8, spawned);
        LivingEntity husk2 = target(level, EntityType.HUSK, X, Y, Z + 11, spawned);
        shoot(level, p, ArrowKind.TORCH, mid(husk1));
        shoot(level, p, ArrowKind.HOLY, mid(husk2));
        float plain = 500 - husk1.getHealth(), holy = 500 - husk2.getHealth();
        SelfTest.check("4.0.0 blessed arrow: 1.5 × damage to the undead (a husk, against an arrow without a damage effect)",
                plain > 0 && holy / plain > 1.4 && holy / plain < 1.6, plain + " → " + holy);
        // 관통: 세 마리를 꿰뚫음 · 방어 절반
        List<LivingEntity> row = new ArrayList<>();
        for (int i = 0; i < 3; i++) row.add(target(level, EntityType.PIG, X + i * 1.3, Y, Z + 14, spawned));
        EffectArrow pa = shoot(level, p, ArrowKind.PIERCE, mid(row.get(0)));
        for (int i = 0; i < 4 && pa.isAlive(); i++) pa.tick();
        int hitRow = 0;
        for (LivingEntity e : row) if (e.getHealth() < 500) hitRow++;
        float armored = ArrowEvents.halfArmor(10, 10, 0), bare = ArrowEvents.halfArmor(10, 0, 0);
        SelfTest.check("4.0.0 piercing arrow: goes through three targets in a row, and against armor 10 hits as if it had 5 (bare targets as before)",
                hitRow == 3 && armored > 10.5F && bare == 10F, hitRow + " hit · " + armored + " / " + bare);
        // 속박: 느림 VII 2초 (보스 · 플레이어는 짧게)
        LivingEntity pig3 = target(level, EntityType.PIG, X, Y, Z + 18, spawned);
        shoot(level, p, ArrowKind.SNARE, mid(pig3));
        MobEffectInstance snare = pig3.getEffect(MobEffects.MOVEMENT_SLOWDOWN);
        SelfTest.check("4.0.0 snare arrow: the target is rooted (Slowness VII for 2 s); bosses and players count as tough (Slowness II for 1 s)",
                snare != null && snare.getAmplifier() == ArrowKind.SNARE_AMP && snare.getDuration() > 20 && EffectArrows.tough(p) && !EffectArrows.tough(pig3), String.valueOf(snare));
        // 표식: 빛남 + 플레이어에게 받는 피해 × 1.15
        LivingEntity pig4 = target(level, EntityType.PIG, X, Y, Z + 22, spawned);
        LivingEntity pig5 = target(level, EntityType.PIG, X + 4, Y, Z + 22, spawned);   // 표식 없는 비교 대상 (모드팩의 다른 피해 보정을 빼려고)
        shoot(level, p, ArrowKind.MARK, mid(pig4));
        float before = pig4.getHealth(), before5 = pig5.getHealth();
        pig4.invulnerableTime = 0;
        pig4.hurt(level.damageSources().playerAttack(p), 10);
        pig5.hurt(level.damageSources().playerAttack(p), 10);
        float taken = before - pig4.getHealth(), plainTaken = before5 - pig5.getHealth();
        SelfTest.check("4.0.0 marking arrow: the target glows and takes 15% more damage from players (10 → 11.5, against an unmarked one)",
                pig4.hasEffect(MobEffects.GLOWING) && EffectArrows.marked(pig4) && !EffectArrows.marked(pig5) && plainTaken > 0 && Math.abs(taken / plainTaken - 1.15F) < 0.01F,
                taken + " / " + plainTaken + " · glowing " + pig4.hasEffect(MobEffects.GLOWING));
        // 폭발: 둘레에 피해 6, 쏜 사람은 무사, 멀리 있는 것은 그대로
        LivingEntity a = target(level, EntityType.PIG, X, Y, Z + 26, spawned);
        LivingEntity b = target(level, EntityType.PIG, X + 1.2, Y, Z + 27, spawned);
        LivingEntity c = target(level, EntityType.PIG, X + 5, Y, Z + 26, spawned);
        p.setPos(X - 0.5, Y, Z + 27.8);   // 폭발 반경 안, 화살 길은 비켜서
        float ph = p.getHealth();
        shoot(level, p, ArrowKind.BLAST, mid(a));
        SelfTest.check("4.0.0 blast arrow: the hit target and one beside it take the blast (6), one 5 blocks away doesn't, and the shooter standing close is spared",
                500 - a.getHealth() > 6 && 500 - b.getHealth() > 4.5F && 500 - b.getHealth() < 7.5F && c.getHealth() == 500 && p.getHealth() == ph,
                (500 - a.getHealth()) + " / " + (500 - b.getHealth()) + " / " + (500 - c.getHealth()) + " · shooter " + (ph - p.getHealth()));
        p.setPos(X - 6, Y, Z - 4);
        // 번개: 하늘이 보이면 번개(보이기만) + 둘레 피해 8 + 불
        LivingEntity d = target(level, EntityType.PIG, X, Y, Z + 32, spawned);
        LivingEntity e2 = target(level, EntityType.PIG, X + 1.0, Y, Z + 33, spawned);
        LivingEntity f = target(level, EntityType.PIG, X + 6, Y, Z + 32, spawned);
        shoot(level, p, ArrowKind.STORM, mid(d));
        boolean bolt = !level.getEntitiesOfClass(net.minecraft.world.entity.LightningBolt.class, new AABB(X - 3, Y - 3, Z + 29, X + 3, Y + 4, Z + 35)).isEmpty();
        SelfTest.check("4.0.0 storm arrow: under an open sky a (harmless-looking) bolt falls, the target and one beside it take 8 and burn, one 6 blocks away doesn't",
                bolt && 500 - d.getHealth() > 8 && 500 - e2.getHealth() > 6.5F && 500 - e2.getHealth() < 9.5F && e2.isOnFire() && f.getHealth() == 500,
                bolt + " · " + (500 - d.getHealth()) + " / " + (500 - e2.getHealth()) + " / " + (500 - f.getHealth()));
        // 분열: 쏜 뒤 1틱(약 3칸)에 곁으로 두 발 (피해 절반, 줍지 못함) — 가로
        EffectArrow sa = new EffectArrow(level, p, ArrowKind.SPLIT);
        sa.setPos(X, Y + 3, Z + 40);
        sa.setDeltaMovement(new Vec3(2.0, 0, 0));
        level.addFreshEntity(sa);
        for (int i = 0; i < 4 && sa.isAlive(); i++) sa.tick();
        List<AbstractArrow> kids = level.getEntitiesOfClass(AbstractArrow.class, new AABB(X - 2, Y, Z + 36, X + 20, Y + 6, Z + 44),
                ar -> ar.getPersistentData().getBoolean(EffectArrows.SPLIT_CHILD));
        boolean halves = !kids.isEmpty();
        double zs = 0, yHi = -9, yLo = 9;
        for (AbstractArrow k : kids) {
            halves &= Math.abs(k.getBaseDamage() - sa.getBaseDamage() * ArrowKind.SPLIT_SIDE_DAMAGE) < 1e-6 && k.pickup == AbstractArrow.Pickup.CREATIVE_ONLY
                    && k instanceof EffectArrow ek && ek.kind() == ArrowKind.SPLIT && ek.isChild();   // 4.4.0: 곁 화살도 분열 화살의 그림 (효과 없음)
            zs += Math.abs(k.getDeltaMovement().z);
            yHi = Math.max(yHi, k.getDeltaMovement().y);
            yLo = Math.min(yLo, k.getDeltaMovement().y);
        }
        double ys = yHi - yLo;
        SelfTest.check("4.0.0 split arrow: with nothing aimed at, one tick after the shot two more arrows fly beside it (sideways, 35% damage since 4.1.2, can't be picked up, "
                        + "and since 4.4.0 they look like split arrows)",
                kids.size() == 2 && halves && zs > 0.4 && ys < 0.05, kids.size() + " · " + halves + " · side " + zs + " · up/down " + ys);
        // 분열 · 세로: 바퀴에서 「세로」를 고르고 쏘면 위아래로 갈라짐
        EffectArrow va = new EffectArrow(level, p, ArrowKind.SPLIT);
        va.setVertical(true);
        va.setPos(X, Y + 3, Z + 80);
        va.setDeltaMovement(new Vec3(2.0, 0, 0));
        level.addFreshEntity(va);
        for (int i = 0; i < 4 && va.isAlive(); i++) va.tick();
        List<AbstractArrow> vk = level.getEntitiesOfClass(AbstractArrow.class, new AABB(X - 2, Y - 2, Z + 77, X + 20, Y + 9, Z + 83),
                ar -> ar.getPersistentData().getBoolean(EffectArrows.SPLIT_CHILD));
        double up = -9, down = 9, side = 0;
        for (AbstractArrow k : vk) {
            up = Math.max(up, k.getDeltaMovement().y);
            down = Math.min(down, k.getDeltaMovement().y);
            side += Math.abs(k.getDeltaMovement().z);
        }
        SelfTest.check("4.0.0 split arrow (vertical, chosen in the arrow wheel): the two side arrows spread up and down instead of left and right",
                vk.size() == 2 && up - down > 0.4 && side < 0.05, vk.size() + " · up " + up + " · down " + down + " · side " + side);
        // 조명: 벽에 꽂히면 그 면에 횃불, 화살은 사라짐
        BlockPos wall = new BlockPos(X + 2, Y, Z + 46);
        level.setBlock(wall, Blocks.STONE.defaultBlockState(), 3);
        EffectArrow ta = shoot(level, p, ArrowKind.TORCH, Vec3.atCenterOf(wall).add(-0.5, 0, 0));
        net.minecraft.world.level.block.state.BlockState torch = level.getBlockState(wall.west());
        SelfTest.check("4.0.0 torch arrow: sticking in a wall in the wild puts a torch on that face and the arrow is used up",
                torch.is(Blocks.WALL_TORCH) && torch.getValue(WallTorchBlock.FACING) == net.minecraft.core.Direction.WEST && !ta.isAlive(), torch + " · alive " + ta.isAlive());
        added(level, p, spawned);
    }

    /** 15:25 「화살 종류도 더」로 넣은 여섯 가지: 바람 · 물 · 흡혈 · 독구름 · 연막 · 화살비. */
    private static void added(ServerLevel level, FakePlayer p, List<Entity> spawned) {
        MinecraftServer server = level.getServer();
        // 바람: 같은 화살(효과 없는 조명 화살)에 맞은 것보다 +X 로 훨씬 세게 밀림
        LivingEntity g1 = target(level, EntityType.PIG, X, Y, Z + 50, spawned);
        LivingEntity g2 = target(level, EntityType.PIG, X, Y, Z + 53, spawned);
        shoot(level, p, ArrowKind.TORCH, mid(g1));
        shoot(level, p, ArrowKind.GUST, mid(g2));
        double push1 = g1.getDeltaMovement().x, push2 = g2.getDeltaMovement().x;
        SelfTest.check("4.0.0 gust arrow: the target is knocked back much harder (about 1.5 more) and lifted a little",
                g1.getHealth() < 500 && g2.getHealth() < 500 && push2 - push1 > 1.0 && g2.getDeltaMovement().y > 0.1,
                push1 + " → " + push2 + " · lift " + g2.getDeltaMovement().y);
        // 물: 불에 강한 몹(블레이즈)에게 × 1.5, 둘레의 불이 꺼짐
        LivingEntity b1 = target(level, EntityType.BLAZE, X, Y, Z + 56, spawned);
        LivingEntity b2 = target(level, EntityType.BLAZE, X, Y, Z + 59, spawned);
        LivingEntity burning = target(level, EntityType.PIG, X + 1.0, Y, Z + 59, spawned);
        burning.setSecondsOnFire(10);
        shoot(level, p, ArrowKind.TORCH, mid(b1));
        shoot(level, p, ArrowKind.DOUSE, mid(b2));
        float dry = 500 - b1.getHealth(), wet = 500 - b2.getHealth();
        SelfTest.check("4.0.0 water arrow: 1.5 × damage to a fire-proof mob (a blaze, against an arrow without a damage effect) and the fire around the hit goes out",
                dry > 0 && wet / dry > 1.4 && wet / dry < 1.6 && !burning.isOnFire(), dry + " → " + wet + " · neighbour fire " + burning.getRemainingFireTicks());
        // 흡혈: 준 피해의 20% 를 쏜 사람이 회복 (최대 3)
        LivingEntity l1 = target(level, EntityType.PIG, X, Y, Z + 62, spawned);
        p.setHealth(10);
        shoot(level, p, ArrowKind.LEECH, mid(l1));
        float dealt = 500 - l1.getHealth(), healed = p.getHealth() - 10;
        float want = Math.min(ArrowKind.LEECH_MAX, dealt * (float) ArrowKind.LEECH_SHARE);
        SelfTest.check("4.0.0 leech arrow: the shooter heals 20% of the damage dealt (at most 3 per arrow)",
                dealt > 0 && healed > 0 && Math.abs(healed - want) < Math.max(0.05F, want * 0.25F), dealt + " dealt · healed " + healed + " (want " + want + ")");
        p.setHealth(p.getMaxHealth());
        // 독구름: 맞은 자리 둘레 2.5 에 독, 멀리 있는 것은 그대로
        LivingEntity v1 = target(level, EntityType.PIG, X, Y, Z + 66, spawned);
        LivingEntity v2 = target(level, EntityType.PIG, X + 1.5, Y, Z + 66.5, spawned);
        LivingEntity v3 = target(level, EntityType.PIG, X + 5, Y, Z + 66, spawned);
        int clouds = com.rtshop.arrow.ArrowClouds.activeForTest();
        shoot(level, p, ArrowKind.VENOM, mid(v1));
        boolean cloud = com.rtshop.arrow.ArrowClouds.activeForTest() == clouds + 1;
        com.rtshop.arrow.ArrowClouds.tickForTest(server, 1);
        SelfTest.check("4.0.0 venom arrow: a poison cloud stays where it hit (radius 2.5): the target and one beside it are poisoned, one 5 blocks away isn't",
                cloud && v1.hasEffect(MobEffects.POISON) && v2.hasEffect(MobEffects.POISON) && !v3.hasEffect(MobEffects.POISON),
                cloud + " · " + v1.hasEffect(MobEffects.POISON) + " / " + v2.hasEffect(MobEffects.POISON) + " / " + v3.hasEffect(MobEffects.POISON));
        // 연막: 실명 + 쫓던 대상을 놓침
        net.minecraft.world.entity.monster.Zombie zombie = target(level, EntityType.ZOMBIE, X, Y, Z + 70, spawned);
        zombie.getAttribute(Attributes.SPAWN_REINFORCEMENTS_CHANCE).setBaseValue(0);   // 어려움에서 맞으면 부르는 지원군이 시험 밖에 남지 않게
        LivingEntity bait = target(level, EntityType.PIG, X + 5, Y, Z + 70, spawned);
        zombie.setTarget(bait);
        shoot(level, p, ArrowKind.SMOKE, mid(zombie));
        com.rtshop.arrow.ArrowClouds.tickForTest(server, 1);
        SelfTest.check("4.0.0 smoke arrow: a smoke cloud blinds those inside and mobs lose their target (one outside stays clear)",
                zombie.hasEffect(MobEffects.BLINDNESS) && zombie.getTarget() == null && !bait.hasEffect(MobEffects.BLINDNESS),
                zombie.hasEffect(MobEffects.BLINDNESS) + " · target " + zombie.getTarget() + " · outside " + bait.hasEffect(MobEffects.BLINDNESS));
        // 화살비 (4.4.0 · 4.5.2): 0.1초 뒤부터 1.5초 동안 한 발씩 다른 때에 — 앞의 몇 발은 맞은 곳 (맞힌 몹) 둘레 1칸, 나머지는 반경 안으로,
        // 한 발마다 8 ~ 22° 비스듬히 (화살비마다 바람 방향 하나 — 떨어질 자리는 그대로), 한 발 피해 VOLLEY_DAMAGE, 줍지 못함, 화살비 그림
        LivingEntity r1 = target(level, EntityType.PIG, X, Y, Z + 75, spawned);
        com.rtshop.arrow.ArrowClouds.rainedForTest = 0;
        com.rtshop.arrow.ArrowClouds.AIMS_FOR_TEST.clear();
        shoot(level, p, ArrowKind.VOLLEY, mid(r1));
        com.rtshop.arrow.ArrowClouds.tickForTest(level.getServer(), ArrowKind.VOLLEY_DELAY - 1);
        int early = com.rtshop.arrow.ArrowClouds.rainedForTest;
        com.rtshop.arrow.ArrowClouds.tickForTest(level.getServer(), 1);
        int first = com.rtshop.arrow.ArrowClouds.rainedForTest;
        java.util.Map<java.util.UUID, AbstractArrow> seen = new java.util.HashMap<>();
        int half = -1;
        for (int t = 0; t < ArrowKind.VOLLEY_WINDOW + 1; t++) {
            for (AbstractArrow ar : level.getEntitiesOfClass(AbstractArrow.class, new AABB(X - 14, Y - 2, Z + 61, X + 14, Y + 18, Z + 89),
                    a -> a.getPersistentData().getBoolean(com.rtshop.arrow.ArrowClouds.VOLLEY_CHILD))) seen.putIfAbsent(ar.getUUID(), ar);
            if (t == ArrowKind.VOLLEY_WINDOW / 2) half = com.rtshop.arrow.ArrowClouds.rainedForTest;
            com.rtshop.arrow.ArrowClouds.tickForTest(level.getServer(), 1);
        }
        boolean rainOk = !seen.isEmpty();
        int tilted = 0;
        for (AbstractArrow ar : seen.values()) {
            rainOk &= Math.abs(ar.getBaseDamage() - 2.0 * ArrowKind.VOLLEY_DAMAGE) < 1e-6 && ar.pickup == AbstractArrow.Pickup.CREATIVE_ONLY
                    && ar.getDeltaMovement().y < -1.0 && ar instanceof EffectArrow ea && ea.kind() == ArrowKind.VOLLEY && ea.isChild();
            if (ar.getDeltaMovement().horizontalDistance() > 0.2) tilted++;
        }
        // 떨군 자리: 맞은 곳 몇 발은 맞힌 돼지 둘레 1칸, 나머지는 반경 안 · 가운데도 빠지지 않음, 바깥은 비스듬히
        double far = 0, focusFar = 0, near = 99;
        int focus = 0, slant = 0;
        java.util.List<double[]> aims = new java.util.ArrayList<>(com.rtshop.arrow.ArrowClouds.AIMS_FOR_TEST);
        for (double[] a : aims) {
            double d = Math.sqrt(Math.pow(a[0] - a[4], 2) + Math.pow(a[1] - a[5], 2));
            if (a[2] > 0) {
                focus++;
                focusFar = Math.max(focusFar, d);
                near = Math.min(near, Math.sqrt(Math.pow(a[0] - r1.getX(), 2) + Math.pow(a[1] - r1.getZ(), 2)));
            } else far = Math.max(far, d);
            if (a[3] >= ArrowKind.VOLLEY_TILT_MIN - 0.01 && a[3] <= ArrowKind.VOLLEY_TILT_MAX + 0.01) slant++;
        }
        SelfTest.check("4.4.0 / 4.5.2 volley arrow: from 0.1 s after it hits, its arrows fall one by one over 1.5 s (not all at once); the first few fall on the spot "
                        + "it hit (here on the pig it hit, within 1 block) and the rest within the radius, each slanting 8-22° (one wind per volley) "
                        + "(damage share each, can't be picked up, drawn as volley arrows)",
                early == 0 && first >= 1 && first < ArrowKind.VOLLEY_COUNT && half > first && half < ArrowKind.VOLLEY_COUNT
                        && com.rtshop.arrow.ArrowClouds.rainedForTest == ArrowKind.VOLLEY_COUNT && rainOk && aims.size() == ArrowKind.VOLLEY_COUNT
                        && focus == ArrowKind.VOLLEY_FOCUS && focusFar <= ArrowKind.VOLLEY_FOCUS_RADIUS + 0.01 && near <= ArrowKind.VOLLEY_FOCUS_RADIUS + 0.3
                        && far <= ArrowKind.VOLLEY_RADIUS + 0.01 && slant >= ArrowKind.VOLLEY_COUNT * 3 / 4 && tilted >= seen.size() / 2,
                early + " early · " + first + " first · " + half + " half · " + com.rtshop.arrow.ArrowClouds.rainedForTest + " all · seen " + seen.size() + " · " + rainOk
                        + " · focus " + focus + String.format(java.util.Locale.ROOT, " within %.2f (pig %.2f)", focusFar, near)
                        + String.format(java.util.Locale.ROOT, " · far %.2f", far) + " · slanted " + slant + " · tilted in flight " + tilted + "/" + seen.size());
        for (AbstractArrow ar : seen.values()) ar.discard();
    }
}
