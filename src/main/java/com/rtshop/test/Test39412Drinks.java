package com.rtshop.test;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.rtshop.compat.TavernDrinks;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.ForgeMod;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingEntityUseItemEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 3.94.12 CT-1 점검 (사용자 12-03 21:38 "칵테일들의 효과도 조정해줘." · 22:40 「② 시간 1/6 + 센 것 약하게」 · 음파 피해 「한 번에 20 까지」).
 * 규칙(모드 없이)과, Kaleidoscope Tavern 이 있을 때 실제 칵테일을 마셔 보는 것(마시기 직전 1틱 이벤트 → 모드의 finishUsingItem → Finish 이벤트).
 */
final class Test39412Drinks {
    private Test39412Drinks() {
    }

    static final String NS = TavernDrinks.NS;
    /** 스폰 가까이(늘 불러와 있는 청크 · 스폰 보호 16칸 밖)의 빈 하늘: 모드의 효과가 범위 안 생물을 찾으므로. */
    static BlockPos near(ServerLevel level, int dy) {
        return level.getSharedSpawnPos().offset(40, dy, 40);
    }

    static void run(MinecraftServer server, ServerLevel level) {
        Test389.step("cocktail rules", () -> rules(level));
        if (!ModList.get().isLoaded(NS)) {
            SelfTest.check("3.94.12 CT-1 (only with Kaleidoscope Tavern) cocktails in the pack", true, "(Kaleidoscope Tavern not present)");
            return;
        }
        Test389.step("cocktail times and reach", Test39412Drinks::times);
        Test389.step("bloody mary", () -> bloody(level));
        Test389.step("sculk special", () -> shriek(level));
        Test389.step("screwdriver", () -> screwdriver(level));
        Test389.step("godfather", () -> godfather(server));
        Test389.step("mixed cocktail", () -> mixed(level));
        Test389.step("ardent heat", () -> ardent(server, level));
        Test389.step("grasshopper", () -> stealth(level));
    }

    // ------------------------------------------------------------------ 모드 없이

    private static void rules(ServerLevel level) {
        JsonObject one = JsonParser.parseString("{\"item\":\"x:y\",\"effects\":[[{\"effect\":\"x:a\",\"duration\":3600,\"amplifier\":0,\"probability\":1.0}]]}").getAsJsonObject();
        boolean set = TavernDrinks.setSeconds(one, 600) && one.getAsJsonArray("effects").get(0).getAsJsonArray().get(0).getAsJsonObject().get("duration").getAsInt() == 600;
        JsonObject two = JsonParser.parseString("{\"effects\":[[{\"duration\":0},{\"duration\":300}],[{\"duration\":150}]]}").getAsJsonObject();
        boolean scaled = TavernDrinks.setSeconds(two, 50)
                && two.getAsJsonArray("effects").get(0).getAsJsonArray().get(0).getAsJsonObject().get("duration").getAsInt() == 0
                && two.getAsJsonArray("effects").get(0).getAsJsonArray().get(1).getAsJsonObject().get("duration").getAsInt() == 50
                && two.getAsJsonArray("effects").get(1).getAsJsonArray().get(0).getAsJsonObject().get("duration").getAsInt() == 25;
        Map<String, Integer> d = TavernDrinks.defaultSeconds();
        boolean defaults = d.size() == 8 && d.get(NS + ":white_lady") == 600 && d.get(NS + ":emerald") == 450 && d.get(NS + ":mojito") == 300
                && d.get(NS + ":bloody_mary") == 300 && d.get(NS + ":allium_garden") == 300 && d.get(NS + ":grasshopper") == 150
                && d.get(NS + ":brass_heart") == 50 && d.get(NS + ":depth_charge") == 50;
        TavernDrinks.Config c = TavernDrinks.get();
        boolean strengths = c.mixedMaxSeconds == 300 && c.mixedBonus == 1.0 && c.longReachBlock == 2.0 && c.longReachAttack == 1.0 && c.bloodyMaryFraction == 0.1
                && c.bloodyMaryMax == 4.0 && c.shriekMaxDamage == 20.0 && c.stealthBossesIgnore;
        // 섞은 칵테일: 모드가 붙인 ×1.2 를 빼고 5분까지
        boolean mixed = TavernDrinks.adjustSeconds(1944) == 300 && TavernDrinks.adjustSeconds(120) == 100 && TavernDrinks.adjustSeconds(0) == 0;
        // 스크루드라이버의 "Grumm" 은 이름으로 치지 않는다 (마을 청소)
        Zombie z = EntityType.ZOMBIE.create(level);
        boolean grumm = false;
        if (z != null) {
            z.setCustomName(Component.literal("Grumm"));
            z.getPersistentData().putBoolean(TavernDrinks.GRUMM_KEY, true);
            boolean a = TavernDrinks.grummOnly(z) && !com.rtshop.land.ZoneCreatures.keep(z);
            z.setCustomName(Component.literal("Bob"));
            boolean b = !TavernDrinks.grummOnly(z) && com.rtshop.land.ZoneCreatures.keep(z);
            grumm = a && b;
            z.discard();
        }
        SelfTest.check("3.94.12 CT-1 cocktail rules: a cocktail's time is set from drinks.json (the longest timed effect gets the seconds, others keep their share, "
                        + "instant ones stay 0), the defaults are the chosen 1/6 times and weaker strengths, a mixed cocktail drops the mod's x1.2 and stops at 5 minutes, "
                        + "and a \"Grumm\" name from the screwdriver doesn't count as a name for the town clean-up",
                set && scaled && defaults && strengths && mixed && grumm,
                "set " + set + " scaled " + scaled + " defaults " + defaults + " strengths " + strengths + " mixed " + mixed + " grumm " + grumm);
    }

    // ------------------------------------------------------------------ 모드팩

    private static Item item(String path) {
        return ForgeRegistries.ITEMS.getValue(new ResourceLocation(NS, path));
    }

    private static MobEffect fx(String path) {
        return ForgeRegistries.MOB_EFFECTS.getValue(new ResourceLocation(NS, path));
    }

    /** 모드의 표에서 그 칵테일의 첫 효과 시간(초) (못 읽으면 -1). */
    private static int tableSeconds(String path) {
        try {
            Map<?, ?> m = (Map<?, ?>) Class.forName("com.github.ysbbbbbb.kaleidoscopetavern.datamap.resources.DrinkEffectDataReloadListener").getField("INSTANCE").get(null);
            Object data = m.get(item(path));
            if (data == null) return -1;
            List<?> levels = (List<?>) data.getClass().getMethod("effects").invoke(data);
            Object entry = ((List<?>) levels.get(0)).get(0);
            return (Integer) entry.getClass().getMethod("duration").invoke(entry);
        } catch (Throwable t) {
            return -2;
        }
    }

    private static void times() {
        Map<String, Integer> got = new LinkedHashMap<>();
        boolean ok = true;
        for (Map.Entry<String, Integer> e : TavernDrinks.defaultSeconds().entrySet()) {
            String path = e.getKey().substring(e.getKey().indexOf(':') + 1);
            int s = tableSeconds(path);
            got.put(path, s);
            ok &= s == e.getValue();
        }
        int nether = tableSeconds("nether_special"), mystery = tableSeconds("mystery_cocktail");
        boolean kept = nether == 90 && mystery == 180;
        MobEffect reach = fx("long_reach");
        String reachInfo = "-";
        boolean reachOk = false;
        if (reach != null) {
            AttributeModifier b = reach.getAttributeModifiers().get(ForgeMod.BLOCK_REACH.get()), a = reach.getAttributeModifiers().get(ForgeMod.ENTITY_REACH.get());
            reachOk = b != null && a != null && b.getAmount() == 2.0 && a.getAmount() == 1.0;
            reachInfo = (b == null ? "?" : b.getAmount()) + "/" + (a == null ? "?" : a.getAmount());
        }
        SelfTest.check("3.94.12 CT-1 (with Kaleidoscope Tavern) the cocktails' effect times are the chosen 1/6 (White Lady 10 min, Emerald 7:30, Mojito · Bloody Mary · "
                        + "Allium Garden 5 min, Grasshopper 2:30, Brass Heart · Depth Charge 50 s) through RT Shop's built-in data pack, Nether Special and Mystery stay, "
                        + "and Emerald's long reach gives +2 block reach and +1 attack reach",
                ok && kept && reachOk && TavernDrinks.builtCount == 8,
                "times " + got + " nether " + nether + " mystery " + mystery + " reach " + reachInfo + " pack files " + TavernDrinks.builtCount);
    }

    /** 실제로 한 모금: 마시기 직전 1틱 이벤트 → 모드의 finishUsingItem → Finish 이벤트 (서버가 마실 때와 같은 차례). */
    private static ItemStack drink(FakePlayer p, ItemStack st, Runnable instead) {
        p.setItemInHand(InteractionHand.MAIN_HAND, st);
        MinecraftForge.EVENT_BUS.post(new LivingEntityUseItemEvent.Tick(p, st, 1));
        ItemStack copy = st.copy();
        ItemStack result = st;
        if (instead != null) instead.run();
        else result = st.finishUsingItem(p.level(), p);
        MinecraftForge.EVENT_BUS.post(new LivingEntityUseItemEvent.Finish(p, copy, 0, result));
        return result;
    }

    private static FakePlayer at(ServerLevel level, String name, Vec3 pos, float yRot) {
        FakePlayer p = Test386.fresh(level, name);
        p.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        p.removeAllEffects();
        p.moveTo(pos.x, pos.y, pos.z, yRot, 0);
        p.setDeltaMovement(Vec3.ZERO);
        p.setShiftKeyDown(false);
        p.setSprinting(false);
        return p;
    }

    private static <T extends Mob> T spawn(ServerLevel level, EntityType<T> type, Vec3 pos, float maxHealth) {
        T m = type.create(level);
        if (m == null) return null;
        m.moveTo(pos.x, pos.y, pos.z, 0, 0);
        m.setNoAi(true);
        if (maxHealth > 0) {
            m.getAttribute(Attributes.MAX_HEALTH).setBaseValue(maxHealth);
            m.setHealth(maxHealth);
        }
        level.addFreshEntity(m);
        return m;
    }

    private static void bloody(ServerLevel level) {
        Vec3 base = Vec3.atBottomCenterOf(near(level, 40));
        FakePlayer p = at(level, "t39412_bloody", base, 0);
        List<Mob> made = new ArrayList<>();
        float h0 = 0, h1 = 0, h2 = 0;
        try {
            p.setHealth(1);
            p.addEffect(new MobEffectInstance(fx("bloody_mary"), 600, 0));
            Zombie z = spawn(level, EntityType.ZOMBIE, base.add(3, 0, 0), 20);
            Zombie g = spawn(level, EntityType.ZOMBIE, base.add(-3, 0, 0), 100);
            made.add(z);
            made.add(g);
            h0 = p.getHealth();
            z.hurt(level.damageSources().playerAttack(p), 1000);
            h1 = p.getHealth();
            g.hurt(level.damageSources().playerAttack(p), 1000);
            h2 = p.getHealth();
        } finally {
            for (Mob m : made) if (m != null) m.discard();
            p.removeAllEffects();
            p.setHealth(p.getMaxHealth());
        }
        SelfTest.check("3.94.12 CT-1 (with Kaleidoscope Tavern) Bloody Mary heals a tenth of the slain one's max health, at most 4 a kill "
                        + "(a zombie of 20 → 2, one of 100 → 4 instead of 33)",
                Math.abs(h1 - h0 - 2) < 0.01 && Math.abs(h2 - h1 - 4) < 0.01, "health " + h0 + " → " + h1 + " → " + h2);
    }

    private static void shriek(ServerLevel level) {
        Vec3 base = Vec3.atBottomCenterOf(near(level, 50));
        FakePlayer p = at(level, "t39412_shriek", base, -90), q = at(level, "t39412_spared", base.add(8, 0, 0), 90);
        List<Mob> made = new ArrayList<>();
        float zBefore = 0, zAfter = 0, vBefore = 0, vAfter = 0;
        Vec3 qBefore = Vec3.ZERO, qAfter = Vec3.ZERO;
        boolean drank = false;
        try {
            p.getAttribute(Attributes.MAX_HEALTH).setBaseValue(40);
            p.setHealth(40);
            q.setDeltaMovement(new Vec3(0.01, 0, 0));
            qBefore = q.getDeltaMovement();
            Zombie z = spawn(level, EntityType.ZOMBIE, base.add(4, 0, 0), 100);
            Villager v = spawn(level, EntityType.VILLAGER, base.add(12, 0, 0), 20);
            made.add(z);
            made.add(v);
            v.addTag(com.rtshop.shop.ShopServer.SHOP_TAG_PREFIX + "food");
            zBefore = z.getHealth();
            vBefore = v.getHealth();
            Item it = item("sculk_special");
            drank = it != null && TavernDrinks.effectsOf(new ItemStack(it)).contains(TavernDrinks.SHRIEK);
            drink(p, new ItemStack(it, 2), null);
            zAfter = z.getHealth();
            vAfter = v.getHealth();
            qAfter = q.getDeltaMovement();
        } finally {
            for (Mob m : made) if (m != null) m.discard();
            p.getAttribute(Attributes.MAX_HEALTH).setBaseValue(20);
            p.setHealth(20);
        }
        float dealt = zBefore - zAfter;
        SelfTest.check("3.94.12 CT-1 (with Kaleidoscope Tavern) Sculk Special's shriek (the drinker's health x1.2 = 48 here) deals at most 20 a hit, "
                        + "and does not hurt or push other players or NPCs",
                drank && dealt > 0 && dealt <= 20.01F && vAfter == vBefore && qAfter.equals(qBefore),
                "detected " + drank + " zombie took " + dealt + " npc " + vBefore + "→" + vAfter + " player push " + qBefore + "→" + qAfter);
    }

    private static void screwdriver(ServerLevel level) {
        Vec3 base = Vec3.atBottomCenterOf(near(level, 60));
        FakePlayer p = at(level, "t39412_screw", base, 0);
        List<Mob> made = new ArrayList<>();
        String info = "-";
        boolean ok = false;
        try {
            Zombie z = spawn(level, EntityType.ZOMBIE, base.add(3, 0, 0), 0);
            Villager npc = spawn(level, EntityType.VILLAGER, base.add(-3, 0, 0), 0);
            Wolf w = spawn(level, EntityType.WOLF, base.add(0, 0, 3), 0);
            IronGolem g = spawn(level, EntityType.IRON_GOLEM, base.add(0, 0, -3), 0);
            made.add(z);
            made.add(npc);
            made.add(w);
            made.add(g);
            npc.addTag(com.rtshop.shop.ShopServer.SHOP_TAG_PREFIX + "food");
            npc.setCustomName(Component.literal("Test NPC"));
            npc.setCustomNameVisible(true);
            w.tame(p);
            g.setCustomName(Component.literal("Bob"));
            drink(p, new ItemStack(item("screwdriver"), 2), null);
            String zn = z.getCustomName() == null ? null : z.getCustomName().getString();
            ok = "Grumm".equals(zn) && TavernDrinks.grummOnly(z) && !com.rtshop.land.ZoneCreatures.keep(z)
                    && npc.getCustomName() != null && "Test NPC".equals(npc.getCustomName().getString()) && npc.isCustomNameVisible()
                    && w.getCustomName() == null && g.getCustomName() != null && "Bob".equals(g.getCustomName().getString());
            info = "zombie " + zn + " npc " + (npc.getCustomName() == null ? null : npc.getCustomName().getString()) + " wolf " + w.getCustomName()
                    + " golem " + (g.getCustomName() == null ? null : g.getCustomName().getString());
        } finally {
            for (Mob m : made) if (m != null) m.discard();
        }
        SelfTest.check("3.94.12 CT-1 (with Kaleidoscope Tavern) the Screwdriver turns wild mobs upside down (\"Grumm\") without making that count as a name "
                        + "for the town clean-up, and leaves NPCs, pets and mobs that already had a name as they were", ok, info);
    }

    private static void godfather(MinecraftServer server) {
        ServerLevel arena = com.rtshop.raid.Raid.arenaLevel(server);
        com.rtshop.raid.RaidConfig rc = com.rtshop.raid.RaidConfig.get();
        Vec3 in = new Vec3(rc.arenaX + 3.5, rc.arenaY + 1, rc.arenaZ + 3.5);
        FakePlayer p = at(arena, "t39412_godfather", in, 0);
        boolean detected = TavernDrinks.effectsOf(new ItemStack(item("godfather"))).contains(TavernDrinks.ZENITH);
        boolean inArena = TavernDrinks.noEscape(p);
        int before = TavernDrinks.zenithBlocked;
        // 모드의 정점은 가짜 플레이어를 옮기지 못하므로(가짜 연결) 순간이동은 흉내 낸다: 한 모금 사이에 위로 옮겨지면 같은 틱에 제자리로
        drink(p, new ItemStack(item("godfather"), 2), () -> p.moveTo(in.x, in.y + 30, in.z, 0, 0));
        boolean back = p.position().distanceToSqr(in) < 0.01 && TavernDrinks.zenithBlocked == before + 1;
        FakePlayer w = at(arena.getServer().overworld(), "t39412_godfather_wild", Vec3.atBottomCenterOf(near(arena.getServer().overworld(), 70)), 0);
        boolean wildFree = !TavernDrinks.noEscape(w);
        SelfTest.check("3.94.12 CT-1 (with Kaleidoscope Tavern) the Godfather's jump to the surface can't be used to leave a raid "
                        + "(nor a Memory Gate or the Abyss): the drinker is put back on the spot in the same tick; outside those places it works as before",
                detected && inArena && back && wildFree, "detected " + detected + " in arena " + inArena + " put back " + back + " at " + p.position() + " wild free " + wildFree);
    }

    private static void mixed(ServerLevel level) {
        FakePlayer p = at(level, "t39412_mixed", Vec3.atBottomCenterOf(near(level, 75)), 0);
        ItemStack st = new ItemStack(ForgeRegistries.ITEMS.getValue(TavernDrinks.SIGNATURE), 2);
        ListTag list = new ListTag();
        list.add(entry("minecraft:strength", 1944, 1));
        list.add(entry("minecraft:speed", 120, 0));
        st.getOrCreateTag().put("Effects", list);
        int str = 0, spd = 0, keptA = 0, keptB = 0;
        try {
            drink(p, st, null);
            MobEffectInstance a = p.getEffect(MobEffects.DAMAGE_BOOST), b = p.getEffect(MobEffects.MOVEMENT_SPEED);
            str = a == null ? -1 : a.getDuration();
            spd = b == null ? -1 : b.getDuration();
            ListTag after = st.getTag() == null ? new ListTag() : st.getTag().getList("Effects", 10);
            keptA = after.size() > 0 ? after.getCompound(0).getInt("duration") : -1;
            keptB = after.size() > 1 ? after.getCompound(1).getInt("duration") : -1;
        } finally {
            p.removeAllEffects();
        }
        SelfTest.check("3.94.12 CT-1 (with Kaleidoscope Tavern) a mixed (signature) cocktail gives its effects without the x1.2 merge bonus and at most 5 minutes each "
                        + "(Strength II 32:24 → 5:00, Speed 2:00 → 1:40), while the bottle keeps what is written on it",
                Math.abs(str - 6000) <= 1 && Math.abs(spd - 2000) <= 1 && keptA == 1944 && keptB == 120,
                "strength " + str + " speed " + spd + " bottle " + keptA + "/" + keptB);
    }

    private static CompoundTag entry(String effect, int seconds, int amp) {
        CompoundTag t = new CompoundTag();
        t.putString("effect", effect);
        t.putInt("duration", seconds);
        t.putInt("amplifier", amp);
        t.putFloat("probability", 1.0F);
        return t;
    }

    private static void ardent(MinecraftServer server, ServerLevel level) {
        com.rtshop.land.LandData data = com.rtshop.land.LandData.get(server);
        int before = data.castleInstalled;
        MobEffect heat = fx("ardent_heat");
        BlockPos townFeet = new BlockPos(-24360, 71, -5420), wildFeet = near(level, 80);
        Map<BlockPos, BlockState> saved = new LinkedHashMap<>();
        boolean townKept = false, townSprint = false, wildBroken = false, wildSprint = false, zone = false, wild = false;
        try {
            data.castleInstalled = com.rtshop.land.CastlePlots.VERSION;
            try {
                zone = com.rtshop.land.LandManager.guardAt(level, townFeet.east()) == com.rtshop.land.LandManager.ZONE;
                boolean[] r = heatRun(level, heat, "t39412_heat_town", townFeet, saved);
                townKept = r[0];
                townSprint = r[1];
            } finally {
                data.castleInstalled = before;
            }
            wild = com.rtshop.land.LandManager.guardAt(level, wildFeet.east()) == null;
            boolean[] r = heatRun(level, heat, "t39412_heat_wild", wildFeet, saved);
            wildBroken = !r[0];
            wildSprint = r[1];
        } finally {
            List<Map.Entry<BlockPos, BlockState>> l = new ArrayList<>(saved.entrySet());
            for (int i = l.size() - 1; i >= 0; i--) level.setBlock(l.get(i).getKey(), l.get(i).getValue(), 2);
            data.castleInstalled = before;
        }
        SelfTest.check("3.94.12 CT-1 (with Kaleidoscope Tavern) Brass Heart · Depth Charge (Ardent Heat) can't break stone in the town or on land the player may not "
                        + "break (the sprint is held back for that tick and given back), while in the wild it still breaks stone",
                zone && wild && townKept && townSprint && wildBroken && wildSprint,
                "zone " + zone + " wild spot " + wild + " town kept " + townKept + " sprint back " + townSprint + " wild broken " + wildBroken + " sprint " + wildSprint);
    }

    /** 동쪽을 보고 달리는 사람 앞 3×3 의 가운데에 돌 하나: [돌이 남았나, 달리기가 그대로인가]. */
    private static boolean[] heatRun(ServerLevel level, MobEffect heat, String name, BlockPos feet, Map<BlockPos, BlockState> saved) {
        FakePlayer p = at(level, name, Vec3.atBottomCenterOf(feet), -90);
        BlockPos center = feet.east();
        for (int dy = 0; dy <= 2; dy++) {
            for (int d = -1; d <= 1; d++) {
                BlockPos q = center.offset(0, dy, d);
                saved.putIfAbsent(q.immutable(), level.getBlockState(q));
                level.setBlock(q, Blocks.AIR.defaultBlockState(), 2);
            }
        }
        level.setBlock(center, Blocks.STONE.defaultBlockState(), 2);
        p.addEffect(new MobEffectInstance(heat, 1000, 0));
        p.setSprinting(true);
        MinecraftForge.EVENT_BUS.post(new TickEvent.PlayerTickEvent(TickEvent.Phase.START, p));
        heat.applyEffectTick(p, 0);
        MinecraftForge.EVENT_BUS.post(new TickEvent.PlayerTickEvent(TickEvent.Phase.END, p));
        boolean kept = level.getBlockState(center).is(Blocks.STONE), sprint = p.isSprinting();
        p.removeAllEffects();
        p.setSprinting(false);
        return new boolean[]{kept, sprint};
    }

    private static void stealth(ServerLevel level) {
        BlockPos feet = near(level, 90);
        Vec3 base = Vec3.atBottomCenterOf(feet);
        FakePlayer p = at(level, "t39412_stealth", base, 0);
        BlockState old = level.getBlockState(feet);
        List<Mob> made = new ArrayList<>();
        boolean bossKept = false, plainLost = false, isBoss = false, bossTook = false, plainRefused = false;
        try {
            level.setBlock(feet, Blocks.GRASS.defaultBlockState(), 2);
            p.setShiftKeyDown(true);
            p.addEffect(new MobEffectInstance(fx("grass_stealth"), 600, 0));
            Zombie boss = spawn(level, EntityType.ZOMBIE, base.add(5, 0, 0), 400), plain = spawn(level, EntityType.ZOMBIE, base.add(-5, 0, 0), 20);
            made.add(boss);
            made.add(plain);
            isBoss = com.rtshop.rules.MobRules.boss(boss) && !com.rtshop.rules.MobRules.boss(plain);
            // 모드는 은신한 사람을 목표로 잡는 것부터 막는다: 보통 몹은 못 잡고, 보스는 잡는다
            boss.setTarget(p);
            plain.setTarget(p);
            bossTook = boss.getTarget() == p;
            plainRefused = plain.getTarget() == null;
            // 이미 목표로 잡힌 뒤에는 은신 효과가 목표를 풀어 준다: 보통 몹은 풀리고 보스는 그대로
            plain.setNoAi(true);
            p.setShiftKeyDown(false);
            plain.setTarget(p);
            p.setShiftKeyDown(true);
            fx("grass_stealth").applyEffectTick(p, 0);
            bossKept = boss.getTarget() == p;
            plainLost = plain.getTarget() == null;
        } finally {
            for (Mob m : made) if (m != null) m.discard();
            level.setBlock(feet, old, 2);
            p.removeAllEffects();
            p.setShiftKeyDown(false);
        }
        SelfTest.check("3.94.12 CT-1 (with Kaleidoscope Tavern) Grasshopper's hiding in the grass still keeps ordinary mobs from targeting you and makes them lose you, "
                        + "but a boss can still target you and keeps its target",
                isBoss && bossTook && plainRefused && bossKept && plainLost,
                "boss " + isBoss + " boss took target " + bossTook + " plain refused " + plainRefused + " boss kept target " + bossKept + " plain lost target " + plainLost);
    }
}
