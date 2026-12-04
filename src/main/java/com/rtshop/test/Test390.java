package com.rtshop.test;

import com.rtshop.compat.BomdRules;
import com.rtshop.enhance.ModEnhance;
import com.rtshop.item.ModItems;
import com.rtshop.party.BossCredit;
import com.rtshop.party.BossScale;
import com.rtshop.party.PartyConfig;
import com.rtshop.quest.QuestDef;
import com.rtshop.quest.QuestManager;
import com.rtshop.rank.LeaderboardBlock;
import com.rtshop.rank.LeaderboardBlockEntity;
import com.rtshop.rank.Ranks;
import com.rtshop.rules.ItemPolicy;
import com.rtshop.shop.ShopData;
import com.rtshop.shop.ShopServer;
import com.rtshop.story.BossRetry;
import com.rtshop.story.StoryArena;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.util.FakePlayer;

import java.util.UUID;

import static com.rtshop.test.SelfTest.check;

/**
 * 3.90 자체 점검: M-22 리더보드 「불씨의 비석」 + 사용자 11-29 17:45 요청 (P-1 ~ P-5).
 */
final class Test390 {
    private Test390() {
    }

    static void run(MinecraftServer server, ServerLevel level, FakePlayer a, FakePlayer b, int gx, int y, int gz) {
        SelfTest.section("3.90 (the Ember Stone leaderboard; 11-29 17:45 requests)");
        Test389.step("ember stone leaderboard", () -> leaderboard(server, level, gx, y, gz));
        Test389.step("captain kas is the night lich", () -> bomd(server, level, a, gx, y, gz));
        Test389.step("boss scaling by fighters", () -> scaling(server, level, a, b, gx, y, gz));
        Test389.step("boss retry ticket", () -> retry(server, level, a, b, gx, y, gz));
        Test389.step("party window and pings", () -> party(server, level, a, b));
        Test389.step("gear you must craft can be crafted", () -> craftGate(server));
        Test389.step("editing one price in the shop editor", () -> editorPrice(server));
        Test389.step("mass-produced food: saturation only", () -> stapleSaturation(server));
        Test389.step("weapon gauges kept across a weapon switch (names)", Test390::gaugeNames);
        Test389.step("enhanced gathering tools", () -> gatherTools(server));
        Test389.step("Nightfall: Yamato's ultimate with Nightfall Enhance", Test390::yamatoUltimate);
        Test389.step("PvP damage rules", () -> pvpBalance(server));
    }

    // ------------------------------------------------------------------ P-8 납품 해금의 「직접 만들어야 하는 장비」는 만들 수 있어야 한다

    private static void craftGate(MinecraftServer server) {
        if (com.rtshop.shop.ShopServer.loaded() == null) return;
        java.util.Collection<com.rtshop.shop.ShopData> shops = com.rtshop.shop.ShopServer.loaded().shops.values();
        com.rtshop.shop.ShopUnlocks.setConfigForTest(new com.rtshop.shop.ShopUnlocks.Config());
        try {
            java.util.Set<net.minecraft.world.item.Item> gated = com.rtshop.shop.ShopUnlocks.craftGated(shops);
            com.rtshop.shop.ShopUnlocks.Config off = new com.rtshop.shop.ShopUnlocks.Config();
            off.craftRecipesOpen = false;
            com.rtshop.shop.ShopUnlocks.setConfigForTest(off);
            int offSize = com.rtshop.shop.ShopUnlocks.craftGated(shops).size();
            com.rtshop.shop.ShopUnlocks.setConfigForTest(new com.rtshop.shop.ShopUnlocks.Config());
            check("3.90 P-8 the gear the Equipment Merchant only sells after you craft and deliver one is collected (iron sword among it); shop_unlocks.json craftRecipesOpen=false leaves the old recipe rules alone",
                    gated.contains(net.minecraft.world.item.Items.IRON_SWORD) && !gated.contains(net.minecraft.world.item.Items.IRON_INGOT) && offSize == 0, gated.size() + " off=" + offSize);
            com.rtshop.shop.ShopUnlocks.Config d390 = new com.rtshop.shop.ShopUnlocks.Config();
            check("3.90 P-8 the Wandering Magician armour is not a wand (its name only contains 'wand'): it is left out of the craft-and-deliver gear, real wands and staffs stay in",
                    com.rtshop.shop.ShopUnlocks.matches(d390.craftExclude, "irons_spellbooks:wandering_magician_helmet", "armor")
                            && !com.rtshop.shop.ShopUnlocks.matches(d390.craftExclude, "irons_spellbooks:hither_thither_wand", "weapon")
                            && !com.rtshop.shop.ShopUnlocks.matches(d390.craftExclude, "wizards:wand_novice", "weapon")
                            && com.rtshop.shop.ShopUnlocks.matches(d390.craftItems, "irons_spellbooks:graybeard_staff", "weapon") && com.rtshop.shop.ShopUnlocks.FILE_VERSION == 2,
                    d390.craftExclude.toString());
            // 게임에 실제로 걸린 것: 그 장비들 가운데 만들 수 없는 것이 (원래 조합법이 없는 것 말고는) 없어야 한다
            java.util.Set<net.minecraft.world.item.Item> live = com.rtshop.rules.ItemPolicy.craftGatedForTest();
            int opened = 0, stillBanned = 0, craftable = 0, noWay = 0, deadEnd = 0;
            StringBuilder bad = new StringBuilder();
            for (net.minecraft.world.item.Item it : live) {
                net.minecraft.resources.ResourceLocation id = net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(it);
                if (id == null) continue;
                boolean priced = com.rtshop.rules.ItemPolicy.recipeBannedForPricing(null, id), banned = com.rtshop.rules.ItemPolicy.recipeBanned(null, id);
                if (priced && !banned) opened++;
                if (banned) {
                    String why = com.rtshop.rules.ItemPolicy.recipeReason(null, id);
                    if (!"ban".equals(why) && !"extreme".equals(why)) {
                        stillBanned++;
                        if (bad.length() < 200) bad.append(id).append('=').append(why).append(' ');
                    }
                }
                if (com.rtshop.shop.ShopUnlocks.craftable(server, it)) craftable++;
                else if (com.rtshop.shop.ShopUnlocks.noWay(server, it)) noWay++;                                   // 만들 수도 구할 수도 없음 → 잠그지 않는다
                else if (com.rtshop.rules.ItemPolicy.lootBanned(new net.minecraft.world.item.ItemStack(it), false)) deadEnd++;   // 있으면 안 되는 것: 잠겼는데 구할 길이 없음
            }
            boolean tridentStays = !com.rtshop.shop.ShopUnlocks.noWay(server, net.minecraft.world.item.Items.TRIDENT) && !com.rtshop.shop.ShopUnlocks.noWay(server, net.minecraft.world.item.Items.IRON_SWORD);
            check("3.90 P-8 gear that can be neither crafted nor found (no recipe, and kept out of loot) is not locked at all, so nothing stays locked for ever; a trident (found on mobs) still opens by delivering one",
                    deadEnd == 0 && tridentStays, "noWay=" + noWay + " deadEnd=" + deadEnd + " trident=" + tridentStays);
            boolean pack = net.minecraftforge.fml.ModList.get().isLoaded("epicfight") && net.minecraftforge.fml.ModList.get().isLoaded("wizards");
            net.minecraft.world.item.Item tachi = net.minecraftforge.registries.ForgeRegistries.ITEMS.getValue(new net.minecraft.resources.ResourceLocation("epicfight", "iron_tachi"));
            net.minecraft.world.item.Item wand = net.minecraftforge.registries.ForgeRegistries.ITEMS.getValue(new net.minecraft.resources.ResourceLocation("wizards", "wand_novice"));
            boolean packOk = !pack || (opened >= 20 && live.contains(tachi) && live.contains(wand)
                    && com.rtshop.shop.ShopUnlocks.craftable(server, tachi) && com.rtshop.shop.ShopUnlocks.craftable(server, wand));
            check("3.90 P-8 that gear is left out of the 'staffs, listed gear and mod gear can't be crafted' rules, so it can really be crafted (in the pack: Epic Fight base weapons and the mage staffs and wands); "
                            + "prices still see those recipes as before, so no shop price moves",
                    live.contains(net.minecraft.world.item.Items.IRON_SWORD) && stillBanned == 0 && packOk && com.rtshop.shop.ShopUnlocks.craftable(server, net.minecraft.world.item.Items.IRON_SWORD),
                    "gated=" + live.size() + " opened=" + opened + " craftable=" + craftable + " stillBanned=" + stillBanned + " " + bad + " pack=" + pack);
        } finally {
            com.rtshop.shop.ShopUnlocks.setConfigForTest(null);
        }
    }

    // ------------------------------------------------------------------ P-19 (3.90.3) PvP 전용 피해 규칙 (몹에게 주는 피해는 그대로)

    private static FakePlayer fake(ServerLevel level, String name) {
        return net.minecraftforge.common.util.FakePlayerFactory.get(level,
                new com.mojang.authlib.GameProfile(java.util.UUID.nameUUIDFromBytes(("rtshop:" + name).getBytes(java.nio.charset.StandardCharsets.UTF_8)), name));
    }

    /** 이 무기를 손에 든 것처럼 공격력 속성을 맞추고 f 를 돌린 뒤 되돌린다. */
    private static float holding(FakePlayer a, net.minecraft.world.item.ItemStack weapon, java.util.function.Supplier<Float> f) {
        net.minecraft.world.item.ItemStack was = a.getMainHandItem().copy();
        com.google.common.collect.Multimap<net.minecraft.world.entity.ai.attributes.Attribute, net.minecraft.world.entity.ai.attributes.AttributeModifier> mods =
                weapon.getAttributeModifiers(net.minecraft.world.entity.EquipmentSlot.MAINHAND);
        a.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, weapon);
        a.getAttributes().addTransientAttributeModifiers(mods);
        try {
            return f.get();
        } finally {
            a.getAttributes().removeAttributeModifiers(mods);
            a.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, was);
        }
    }

    private static void pvpBalance(MinecraftServer server) {
        ServerLevel level = server.overworld();
        com.rtshop.pvp.PvpConfig c = com.rtshop.pvp.PvpConfig.get();
        com.rtshop.pvp.PvpConfig d = new com.rtshop.pvp.PvpConfig();
        // 규칙의 셈: 철 검(공격력 속성 6, r = 1) 70%, 최상급 +11 (속성 27, r = 4.5) 은 철 검의 약 2.1배, 네더라이트 검 +0 (속성 8) 은 약 1.15배
        double iron = com.rtshop.pvp.PvpBalance.factor(1.0, d) * 6.0, top = com.rtshop.pvp.PvpBalance.factor(27.0 / 6.0, d) * 27.0, neth = com.rtshop.pvp.PvpBalance.factor(8.0 / 6.0, d) * 8.0;
        boolean math = d.balance && Math.abs(d.balanceGapExponent - 0.5) < 1e-9 && Math.abs(d.balanceDamageScale - 0.7) < 1e-9 && Math.abs(d.balanceHitCapPct - 50) < 1e-9
                && Math.abs(d.balanceReferenceAttack - 6.0) < 1e-9 && Math.abs(iron - 4.2) < 1e-6 && top / iron > 1.9 && top / iron < 2.2 && neth / iron > 1.1 && neth / iron < 1.2
                && com.rtshop.pvp.PvpBalance.capped(30F, 20F, d) == 10F && com.rtshop.pvp.PvpBalance.capped(5F, 20F, d) == 5F;
        check("3.90.3 P-19 player-versus-player damage has its own rules: 70% overall, the gap between weapons is squeezed (the best weapon at +11 hits about twice an iron sword instead of four times, "
                        + "a plain netherite sword about 1.15 times) and one hit never takes more than half of the target's maximum health",
                math, "iron " + iron + " top " + top + " (x" + String.format(java.util.Locale.ROOT, "%.2f", top / iron) + ") netherite x" + String.format(java.util.Locale.ROOT, "%.3f", neth / iron));
        // 실제 피해 길: 플레이어 → 플레이어만 바뀌고, 플레이어 → 몹은 그대로
        FakePlayer a = fake(level, "rt_pvp3903a"), b = fake(level, "rt_pvp3903b");
        net.minecraft.world.entity.monster.Zombie mob = net.minecraft.world.entity.EntityType.ZOMBIE.create(level);
        boolean was = c.balance, wasOn = c.enabled;
        try {
            c.balance = true;
            c.enabled = true;
            net.minecraft.world.damagesource.DamageSource src = level.damageSources().playerAttack(a);
            net.minecraft.world.item.ItemStack ironSword = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.IRON_SWORD);
            net.minecraft.world.item.ItemStack best = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.NETHERITE_SWORD);
            com.rtshop.enhance.Enhance.setLevel(best, 11);
            float pIron = holding(a, ironSword, () -> net.minecraftforge.common.ForgeHooks.onLivingHurt(b, src, 10F));
            float pBest = holding(a, best, () -> net.minecraftforge.common.ForgeHooks.onLivingHurt(b, src, 10F));
            float mIron = holding(a, ironSword, () -> net.minecraftforge.common.ForgeHooks.onLivingHurt(mob, src, 10F));
            float mBest = holding(a, best, () -> net.minecraftforge.common.ForgeHooks.onLivingHurt(mob, src, 10F));
            double rBest = holding(a, best, () -> (float) com.rtshop.pvp.PvpBalance.power(a, src, c));
            double wantRatio = com.rtshop.pvp.PvpBalance.factor(rBest, c) / com.rtshop.pvp.PvpBalance.factor(1.0, c);
            float capped = net.minecraftforge.common.ForgeHooks.onLivingDamage(b, src, 30F), mobHit = net.minecraftforge.common.ForgeHooks.onLivingDamage(mob, src, 30F);
            c.balance = false;
            float off = holding(a, best, () -> net.minecraftforge.common.ForgeHooks.onLivingHurt(b, src, 10F));
            check("3.90.3 P-19 the rules only touch damage a player deals to a player (the same blow against a mob is unchanged, RPG damage stays as it was); "
                            + "a +11 netherite sword's blow is cut more than an iron sword's, the cap holds at half the target's health, and pvp.json balance=false switches it all off",
                    Math.abs(pIron - 7F) < 0.05F && pIron > 0 && Math.abs(pBest / pIron - wantRatio) < 0.02 && pBest < pIron && Math.abs(mIron - mBest) < 1e-4 && mIron >= 9.99F
                            && capped <= b.getMaxHealth() * 0.5F + 1e-4 && mobHit >= 29.99F && Math.abs(off - mBest) < 1e-4,
                    "pvp iron " + pIron + " best " + pBest + " (r " + rBest + ", want x" + wantRatio + ") | mob iron " + mIron + " best " + mBest + " | cap 30 → " + capped + " of " + b.getMaxHealth()
                            + ", mob " + mobHit + " | off " + off);
        } catch (Throwable t) {
            check("3.90.3 P-19 the PvP damage check ran", false, t.toString());
        } finally {
            c.balance = was;
            c.enabled = wasOn;
            if (mob != null) mob.discard();
        }
    }

    // ------------------------------------------------------------------ P-18 (3.90.2) 월드 보스의 보상 한 벌

    private static void worldBossReward(MinecraftServer server, ServerLevel level, FakePlayer a, int gx, int y, int gz) {
        BomdRules.Config c = new BomdRules.Config();
        java.util.List<net.minecraft.world.item.ItemStack> made = new java.util.ArrayList<>();
        try {
            java.util.List<net.minecraft.world.item.ItemStack> lucky = BomdRules.reward(server, c, level.getRandom(), 0.0), unlucky = BomdRules.reward(server, c, level.getRandom(), 0.99);
            made.addAll(lucky);
            made.addAll(unlucky);
            long gold = 0, ledger = 0;
            int rare = 0, nether = 0, guards = 0, guardsUnlucky = 0;
            java.util.List<String> rareIds = com.rtshop.enhance.EnhanceConfig.get().groups.getOrDefault("gem_rare", java.util.List.of()),
                    netherIds = com.rtshop.enhance.EnhanceConfig.get().groups.getOrDefault("gem_nether", java.util.List.of());
            for (net.minecraft.world.item.ItemStack s : lucky) {
                String id = String.valueOf(net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(s.getItem()));
                if (s.getItem() == com.rtshop.item.ModItems.GOLD_CHECK.get()) {
                    gold += com.rtshop.item.CheckItem.amount(s);
                    java.util.UUID cid = com.rtshop.item.CheckItem.id(s);
                    ledger += cid == null ? 0 : com.rtshop.economy.EconomyData.get(server).checkAmount(cid);
                }
                if (rareIds.contains(id)) rare += s.getCount();
                if (netherIds.contains(id)) nether += s.getCount();
                if (id.equals("rtshop:enhance_guard_full")) guards += s.getCount();
            }
            for (net.minecraft.world.item.ItemStack s : unlucky) {
                if (String.valueOf(net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(s.getItem())).equals("rtshop:enhance_guard_full")) guardsUnlucky += s.getCount();
            }
            boolean gemsHere = net.minecraftforge.fml.ModList.get().isLoaded("miningmaster");
            check("3.90.2 P-18 a world boss's reward is one set: a 30,000 G cheque (on the server's ledger, so it can be cashed), one rare gem and two nether gems (when the gem mod is there), "
                            + "and an Enhance Ward on a 30% roll",
                    gold == 30000 && ledger == 30000 && guards == 1 && guardsUnlucky == 0 && (gemsHere ? rare == 1 && nether == 2 : rare == 0 && nether == 0)
                            && Math.abs(c.rewardGuardChance - 0.3) < 1e-9,
                    "gold " + gold + " ledger " + ledger + " rare " + rare + " nether " + nether + " ward lucky " + guards + " unlucky " + guardsUnlucky + " gems mod " + gemsHere);
            // 쓰러진 자리에 한 벌만 (같은 보스로 두 번 불러도 한 번)
            net.minecraft.world.entity.monster.Zombie stand = net.minecraft.world.entity.EntityType.ZOMBIE.create(level);
            stand.moveTo(gx + 0.5, y + 8, gz + 0.5, 0F, 0F);
            int first = BomdRules.dropReward(stand, 0.0), second = BomdRules.dropReward(stand, 0.0);
            java.util.List<net.minecraft.world.entity.item.ItemEntity> on = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                    new net.minecraft.world.phys.AABB(gx - 2, y + 4, gz - 2, gx + 3, y + 12, gz + 3));
            int found = 0;
            for (net.minecraft.world.entity.item.ItemEntity it : on) {
                made.add(it.getItem());
                found++;
                it.discard();
            }
            boolean bossOnly = BomdRules.worldBoss(stand);
            stand.discard();
            check("3.90.2 P-18 the reward drops where the boss fell, once per boss (one set for whoever picks it up), and only the three world bosses count as one",
                    first == (gemsHere ? 5 : 2) && second == 0 && found == first && !bossOnly, "dropped " + first + " then " + second + " found " + found + " zombie is boss " + bossOnly);
        } catch (Throwable t) {
            check("3.90.2 P-18 the world boss reward check ran", false, t.toString());
        } finally {
            // 시험으로 만든 수표는 장부에서 지운다
            for (net.minecraft.world.item.ItemStack s : made) {
                java.util.UUID cid = s.getItem() == com.rtshop.item.ModItems.GOLD_CHECK.get() ? com.rtshop.item.CheckItem.id(s) : null;
                if (cid != null) com.rtshop.economy.EconomyData.get(server).setCheck(cid, 0);
            }
        }
    }

    // ------------------------------------------------------------------ P-17 (3.90.1) Nightfall 의 야마토 궁극기: Nightfall Enhance 가 있어도 연출을 줄이지 않는다

    private static boolean merged(String cls, String handler) {
        try {
            for (java.lang.reflect.Method m : Class.forName(cls).getDeclaredMethods()) {
                if (m.getName().contains(handler)) return true;
            }
        } catch (Throwable ignored) {
        }
        return false;
    }

    private static void yamatoUltimate() {
        net.minecraftforge.fml.ModList mods = net.minecraftforge.fml.ModList.get();
        com.rtshop.rules.WorldRules rules = com.rtshop.rules.WorldRules.get();
        boolean was = rules.nightfallFullUltimate;
        try {
            rules.nightfallFullUltimate = true;
            boolean hidden = !com.rtshop.compat.NightfallUlt.loaded(mods, "efn_enhance"), others = com.rtshop.compat.NightfallUlt.loaded(mods, "forge")
                    && com.rtshop.compat.NightfallUlt.loaded(mods, "efn") == mods.isLoaded("efn");
            rules.nightfallFullUltimate = false;
            boolean off = com.rtshop.compat.NightfallUlt.loaded(mods, "efn_enhance") == mods.isLoaded("efn_enhance");
            // Nightfall 이 있으면: 궁극기 기술(JudgmentCutEndSkill.executeOnServer)의 그 물음이 우리 답으로 바뀌어 있다
            boolean efn = mods.isLoaded("efn");
            boolean skill = !efn || merged("com.hm.efn.skill.arts.JudgmentCutEndSkill", "rtshop$fullUltimate");
            check("3.90.1 P-17 Nightfall's Yamato ultimate is not shortened because Nightfall Enhance is installed: where Nightfall asks 'is efn_enhance loaded?' "
                            + "for that skill the answer is no (so the move plays from its start, with its camera), other mods are answered as they are, "
                            + "and world_rules.json nightfallFullUltimate=false leaves Nightfall alone",
                    hidden && others && off && skill, "hidden " + hidden + " others " + others + " off " + off + " | efn " + efn + " enhance " + mods.isLoaded("efn_enhance") + " skill hook " + skill);
        } finally {
            rules.nightfallFullUltimate = was;
        }
    }

    // ------------------------------------------------------------------ P-16 (3.90.1) 강화한 채집 도구: 채굴 속도 · 내구도 절약

    private static double attack(net.minecraft.world.item.ItemStack s) {
        double v = 0;
        for (net.minecraft.world.entity.ai.attributes.AttributeModifier m : s.getAttributeModifiers(net.minecraft.world.entity.EquipmentSlot.MAINHAND)
                .get(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE)) v += m.getAmount();
        return v;
    }

    private static net.minecraft.world.item.ItemStack enhanced(net.minecraft.world.item.Item it, int lv) {
        net.minecraft.world.item.ItemStack s = new net.minecraft.world.item.ItemStack(it);
        if (lv > 0) com.rtshop.enhance.Enhance.setLevel(s, lv);
        return s;
    }

    private static void gatherTools(MinecraftServer server) {
        net.minecraft.server.level.ServerLevel level = server.overworld();
        net.minecraftforge.common.util.FakePlayer p = net.minecraftforge.common.util.FakePlayerFactory.get(level,
                new com.mojang.authlib.GameProfile(java.util.UUID.nameUUIDFromBytes("rtshop_test_tool3901".getBytes(java.nio.charset.StandardCharsets.UTF_8)), "rt_tool3901"));
        net.minecraft.world.item.ItemStack handWas = p.getMainHandItem().copy();
        com.rtshop.enhance.EnhanceConfig cfg = com.rtshop.enhance.EnhanceConfig.get();
        try {
            net.minecraft.world.item.Item pick = net.minecraft.world.item.Items.IRON_PICKAXE, axe = net.minecraft.world.item.Items.IRON_AXE, sword = net.minecraft.world.item.Items.IRON_SWORD;
            com.rtshop.enhance.Enhance.Kind kp = com.rtshop.enhance.Enhance.kind(new net.minecraft.world.item.ItemStack(pick)),
                    ks = com.rtshop.enhance.Enhance.kind(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.IRON_SHOVEL)),
                    kh = com.rtshop.enhance.Enhance.kind(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.IRON_HOE)),
                    ka = com.rtshop.enhance.Enhance.kind(new net.minecraft.world.item.ItemStack(axe)),
                    kw = com.rtshop.enhance.Enhance.kind(new net.minecraft.world.item.ItemStack(sword));
            boolean kinds = kp == com.rtshop.enhance.Enhance.Kind.TOOL && ks == com.rtshop.enhance.Enhance.Kind.TOOL && kh == com.rtshop.enhance.Enhance.Kind.TOOL
                    && ka == com.rtshop.enhance.Enhance.Kind.WEAPON && kw == com.rtshop.enhance.Enhance.Kind.WEAPON;
            // 공격력: 곡괭이는 강화해도 그대로, 도끼 · 검은 오른다
            double p0 = attack(enhanced(pick, 0)), p8 = attack(enhanced(pick, 8)), a0 = attack(enhanced(axe, 0)), a8 = attack(enhanced(axe, 8));
            boolean atk = Math.abs(p8 - p0) < 1e-6 && a8 > a0 + 0.5;
            // 채굴 속도: +8 = +40% (무기와 같은 표) — 그 도구가 잘 캐는 블록에만
            net.minecraft.world.level.block.state.BlockState stone = net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(),
                    dirt = net.minecraft.world.level.block.Blocks.DIRT.defaultBlockState(), log = net.minecraft.world.level.block.Blocks.OAK_LOG.defaultBlockState();
            double want = 1 + com.rtshop.enhance.Enhance.bonusPct(cfg, com.rtshop.enhance.Enhance.Kind.TOOL, 8) / 100.0;
            net.minecraft.core.BlockPos at = p.blockPosition();
            p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, enhanced(pick, 0));
            float s0 = p.getDigSpeed(stone, at), d0 = p.getDigSpeed(dirt, at);
            p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, enhanced(pick, 8));
            float s8 = p.getDigSpeed(stone, at), d8 = p.getDigSpeed(dirt, at);
            p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, enhanced(axe, 0));
            float l0 = p.getDigSpeed(log, at);
            p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, enhanced(axe, 8));
            float l8 = p.getDigSpeed(log, at);
            p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, enhanced(sword, 0));
            float w0 = p.getDigSpeed(stone, at);
            p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, enhanced(sword, 8));
            float w8 = p.getDigSpeed(stone, at);
            boolean speed = s0 > 0 && Math.abs(s8 / s0 - want) < 0.01 && Math.abs(d8 - d0) < 1e-4 && Math.abs(l8 / l0 - want) < 0.01 && Math.abs(w8 - w0) < 1e-4
                    && Math.abs(want - 1.40) < 1e-6;
            check("3.90.1 P-16 pickaxes, shovels and hoes are gathering tools: enhancing them raises mining speed by the weapons' table (+8 = +40%) on the blocks they mine well, "
                            + "not their attack; an axe keeps its attack bonus and also chops faster; a sword mines no faster",
                    kinds && atk && speed,
                    "kinds " + kp + " " + ks + " " + kh + " " + ka + " " + kw + " | attack pick " + p0 + "→" + p8 + " axe " + a0 + "→" + a8
                            + " | stone " + s0 + "→" + s8 + " dirt " + d0 + "→" + d8 + " log " + l0 + "→" + l8 + " sword " + w0 + "→" + w8 + " want x" + want);
            // 내구도 절약: +11 = 50% — 굴림이 맞으면 그 블록으로 닳은 것이 되돌아온다, 아니면 닳는다. 강화하지 않은 도구 · 맞지 않는 블록은 그대로
            double save11 = com.rtshop.enhance.EnhanceTool.savePct(cfg, enhanced(pick, 11)), save0 = com.rtshop.enhance.EnhanceTool.savePct(cfg, enhanced(pick, 0)),
                    saveSword = com.rtshop.enhance.EnhanceTool.savePct(cfg, enhanced(sword, 11)), saveAxe = com.rtshop.enhance.EnhanceTool.savePct(cfg, enhanced(axe, 11));
            int[] after = new int[3];
            double[] rolls = {0.0, 0.99, 0.0};
            net.minecraft.world.level.block.state.BlockState[] blocks = {stone, stone, dirt};
            for (int i = 0; i < 3; i++) {
                net.minecraft.world.item.ItemStack tool = enhanced(pick, 11);
                tool.setDamageValue(5);
                p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, tool);
                com.rtshop.enhance.EnhanceTool.rollForTest = rolls[i];
                com.rtshop.enhance.EnhanceTool.onBreak(new net.minecraftforge.event.level.BlockEvent.BreakEvent(level, at, blocks[i], p));
                tool.setDamageValue(6);   // 블록을 캐면서 닳았다
                com.rtshop.enhance.EnhanceTool.settle();
                after[i] = tool.getDamageValue();
            }
            check("3.90.1 P-16 an enhanced gathering tool sometimes does not wear when it mines (chance = half its speed bonus: +11 = 50%, axes too, swords never): "
                            + "a lucky roll gives the point of durability back, an unlucky one does not, and a block the tool is not meant for never does",
                    Math.abs(save11 - 50) < 1e-6 && save0 == 0 && saveSword == 0 && Math.abs(saveAxe - 50) < 1e-6 && after[0] == 5 && after[1] == 6 && after[2] == 6,
                    "save +11 " + save11 + " +0 " + save0 + " sword " + saveSword + " axe " + saveAxe + " | damage 5→6→ lucky " + after[0] + " unlucky " + after[1] + " dirt " + after[2]);
        } catch (Throwable t) {
            check("3.90.1 P-16 the gathering tool check ran", false, t.toString());
        } finally {
            com.rtshop.enhance.EnhanceTool.rollForTest = null;
            p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, handWas);
        }
    }

    // ------------------------------------------------------------------ P-14 (3.90.1) 무기를 바꿔 들어도 남는 게이지 · 스택 칸

    private static void gaugeNames() {
        String[] keep = {"scythe_blood_power", "stack", "stacks", "lunar_eclipse_stack", "power", "combo", "strenght", "stage", "cycle", "current_puncture_chance", "combo_counter"};
        String[] drop = {"charge_ticks", "cooldown", "cooldown_1", "murasama_zansetsu_timer", "last_active", "key1_press_timer", "target_id", "entity_id", "buff_end_tick",
                "darkness_portal_timer", "saved_elapsed_time", "vengence_duration", "tick_record", "weapon_guard_restore_tick", "jump_count", "melody_index", ""};
        StringBuilder bad = new StringBuilder();
        for (String k : keep) if (!com.rtshop.compat.EfStacks.keeps(k)) bad.append("should keep ").append(k).append("; ");
        for (String k : drop) if (com.rtshop.compat.EfStacks.keeps(k)) bad.append("should drop ").append(k).append("; ");
        boolean ef = net.minecraftforge.fml.ModList.get().isLoaded("epicfight");
        check("3.90.1 P-14 a weapon's own gauge and stack slots (Crimson Moon's blood power, Weapons of Miracles' stacks ...) are the ones remembered across a weapon switch; "
                        + "timers, cooldowns, key presses and targets are not; the skill-data access is ready when Epic Fight is installed",
                bad.length() == 0 && com.rtshop.compat.EfStacks.dataReady() == ef, bad + " ef " + ef + " ready " + com.rtshop.compat.EfStacks.dataReady() + " " + com.rtshop.compat.EfStacks.dataFailure);
    }

    // ------------------------------------------------------------------ P-12 (3.90.1) 양산 음식: 허기 칸 70% 그대로, 포만감만 원래의 50%

    private static void stapleSaturation(MinecraftServer server) {
        net.minecraft.server.level.ServerLevel level = server.overworld();
        net.minecraftforge.common.util.FakePlayer p = net.minecraftforge.common.util.FakePlayerFactory.get(level,
                new com.mojang.authlib.GameProfile(java.util.UUID.nameUUIDFromBytes("rtshop_test_food3901".getBytes(java.nio.charset.StandardCharsets.UTF_8)), "rt_food3901"));
        String lifeWas = com.rtshop.job.Jobs.entry(p).life;
        com.rtshop.rules.FoodRules.Config cfg = com.rtshop.rules.FoodRules.fresh();
        com.rtshop.rules.FoodRules.setForTest(cfg);
        try {
            com.rtshop.job.Jobs.force(p, "life", "");
            net.minecraft.world.item.Item[] items = {net.minecraft.world.item.Items.BREAD, net.minecraft.world.item.Items.BAKED_POTATO, net.minecraft.world.item.Items.COOKIE,
                    net.minecraft.world.item.Items.CARROT, net.minecraft.world.item.Items.COOKED_BEEF};
            StringBuilder sb = new StringBuilder();
            boolean ok = cfg.version >= 4 && Math.abs(cfg.factor - 0.7) < 1e-9 && Math.abs(cfg.saturationFactor - 0.5) < 1e-9;
            for (net.minecraft.world.item.Item it : items) {
                net.minecraft.world.food.FoodProperties base = it.getFoodProperties();
                net.minecraft.world.food.FoodProperties now = com.rtshop.rules.FoodScale.scale(it, new net.minecraft.world.item.ItemStack(it), p, base);
                float sat0 = base.getNutrition() * base.getSaturationModifier() * 2F, sat1 = now.getNutrition() * now.getSaturationModifier() * 2F;
                boolean staple = it != net.minecraft.world.item.Items.COOKED_BEEF;
                int wantN = staple ? (int) Math.max(1, Math.round(base.getNutrition() * 0.7)) : base.getNutrition();
                float wantSat = staple ? sat0 * 0.5F : sat0;
                ok &= now.getNutrition() == wantN && Math.abs(sat1 - wantSat) < 0.01F;
                sb.append(net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(it).getPath()).append(' ').append(base.getNutrition()).append('/').append(sat0)
                        .append("→").append(now.getNutrition()).append('/').append(String.format(java.util.Locale.ROOT, "%.2f", sat1)).append("; ");
            }
            // 실제로 먹었을 때 (Player.eat 이 부르는 그대로): 빵 = 허기 4 · 포만감 3.0
            p.getFoodData().setFoodLevel(0);
            p.getFoodData().setSaturation(0);
            net.minecraft.world.item.ItemStack bread = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.BREAD);
            p.getFoodData().eat(net.minecraft.world.item.Items.BREAD, bread, p);
            net.minecraftforge.event.ForgeEventFactory.onItemUseFinish(p, bread.copy(), 0, net.minecraft.world.item.ItemStack.EMPTY);
            int ateN = p.getFoodData().getFoodLevel();
            float ateS = p.getFoodData().getSaturationLevel();
            check("3.90.1 P-12 mass-produced food keeps its hunger (70% of the original, as before) and only its saturation is halved (50% of the original): "
                            + "bread 5/6.0 -> 4/3.0, baked potato 5/6.0 -> 4/3.0; steak is untouched; eating a bread really gives 4 hunger and 3.0 saturation",
                    ok && (!com.rtshop.rules.FoodScale.mixed() || (ateN == 4 && Math.abs(ateS - 3.0F) < 0.01F)),
                    sb + "ate bread → " + ateN + "/" + ateS + " mixin " + com.rtshop.rules.FoodScale.mixed());
        } catch (Throwable t) {
            check("3.90.1 P-12 the mass-produced food check ran", false, t.toString());
        } finally {
            com.rtshop.job.Jobs.force(p, "life", lifeWas == null ? "" : lifeWas);
            com.rtshop.rules.FoodRules.reload();
        }
    }

    // ------------------------------------------------------------------ P-11 (3.90.1) 상점 편집기에서 값 하나를 고치면

    /** 상점|아이템 → {사는 값, 매입가(1/100 G)} */
    private static java.util.Map<String, long[]> allPrices() {
        java.util.Map<String, long[]> out = new java.util.TreeMap<>();
        for (com.rtshop.shop.ShopData d : com.rtshop.shop.ShopServer.shops().values()) {
            for (com.rtshop.shop.ShopData.Entry e : d.entries) {
                net.minecraft.resources.ResourceLocation id = net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(e.stack.getItem());
                if (id == null) continue;
                // 내구도가 있는 물건은 꼬리표에 Damage 만 붙어 있다 — 그것은 보통 물건으로 본다
                net.minecraft.nbt.CompoundTag tag = e.stack.getTag();
                boolean plain = com.rtshop.shop.ShopLoader.isPlain(e.stack);
                out.put(d.id + "|" + id + (plain ? "" : "|" + tag), new long[]{e.price, Math.round(e.sellUnit * 100)});
            }
        }
        return out;
    }

    /** 편집기가 보내는 것과 같은 글: 그 품목의 값을 바꾸고 (자동 상품이면 직접 항목으로 옮김), exact 를 붙이거나 안 붙인다. */
    private static String edited(String shop, String item, int price, boolean exact) throws Exception {
        String content = com.rtshop.shop.ShopEditor.withAutoForTest(shop);
        com.google.gson.JsonObject o = com.google.gson.JsonParser.parseString(content).getAsJsonObject();
        com.google.gson.JsonObject hit = null;
        for (String arr : new String[]{"items", "_auto"}) {
            if (!o.has(arr)) continue;
            for (com.google.gson.JsonElement el : o.getAsJsonArray(arr)) {
                if (el.isJsonObject() && item.equals(el.getAsJsonObject().get("item").getAsString())) hit = el.getAsJsonObject();
            }
            if (hit != null && arr.equals("_auto")) {
                o.getAsJsonArray("_auto").remove(hit);
                hit.remove("_auto");
                o.getAsJsonArray("items").add(hit);
            }
            if (hit != null) break;
        }
        if (hit == null) return null;
        hit.addProperty("price", (double) price);
        if (exact) hit.addProperty("exact", true);
        return o.toString();
    }

    /** 고친 품목 말고 달라진 것: {개수, 사는 값이 5배가 된 것의 개수} + 보기 몇 개. */
    private static int[] diff(java.util.Map<String, long[]> before, java.util.Map<String, long[]> now, String skipItem, StringBuilder sample) {
        int changed = 0, five = 0;
        for (java.util.Map.Entry<String, long[]> e : before.entrySet()) {
            if (e.getKey().endsWith("|" + skipItem) || e.getKey().contains("|" + skipItem + "|")) continue;
            long[] n = now.get(e.getKey());
            if (n != null && n[0] == e.getValue()[0] && n[1] == e.getValue()[1]) continue;
            changed++;
            if (n != null && n[0] >= e.getValue()[0] * 4.5 && n[0] <= e.getValue()[0] * 5.5) five++;
            if (sample.length() < 260) {
                sample.append(e.getKey()).append(' ').append(e.getValue()[0]).append('/').append(e.getValue()[1] / 100.0)
                        .append("→").append(n == null ? "없음" : n[0] + "/" + n[1] / 100.0).append("; ");
            }
        }
        for (String k : now.keySet()) {
            if (!before.containsKey(k)) changed++;
        }
        return new int[]{changed, five};
    }

    private static void editorPrice(MinecraftServer server) {
        String shop = "blacksmith", item = "minecraft:diamond_sword";
        if (!com.rtshop.shop.ShopServer.shops().containsKey(shop)) return;
        java.nio.file.Path file = com.rtshop.shop.ShopLoader.dir().resolve(shop + ".json");
        byte[] keep;
        try {
            keep = java.nio.file.Files.readAllBytes(file);
        } catch (Exception e) {
            check("3.90.1 P-11 the shop file can be read for the editor check", false, e.toString());
            return;
        }
        try {
            java.util.Map<String, long[]> before = allPrices();
            long[] was = before.get(shop + "|" + item);
            if (was == null) {
                check("3.90.1 P-11 the Equipment Merchant sells a diamond sword (needed for the editor check)", false, "not sold");
                return;
            }
            // 예전 방식 (exact 없이 저장) — 사용자가 본 일을 다시 해 본다: 화면에 보이던 값을 조금만 고쳐 저장하면 무엇이 얼마나 바뀌는가
            StringBuilder old = new StringBuilder();
            for (String probe : new String[]{item, "minecraft:iron_sword", "minecraft:netherite_sword"}) {
                long[] w = before.get(shop + "|" + probe);
                if (w == null) continue;
                int typedOld = (int) w[0] + 100;
                String oldWay = edited(shop, probe, typedOld, false);
                if (oldWay == null) continue;
                com.rtshop.shop.ShopEditor.save(server, shop, oldWay);
                java.util.Map<String, long[]> mid = allPrices();
                StringBuilder sm = new StringBuilder();
                int[] df = diff(before, mid, probe, sm);
                long[] got = mid.get(shop + "|" + probe);
                old.append(probe).append(" shown ").append(w[0]).append(" typed ").append(typedOld).append(" → sold for ").append(got == null ? -1 : got[0])
                        .append(" (x").append(String.format(java.util.Locale.ROOT, "%.2f", (got == null ? 0 : got[0]) / (double) typedOld)).append("), buy-back ")
                        .append(w[1] / 100.0).append("→").append(got == null ? -1 : got[1] / 100.0)
                        .append(", other items changed ").append(df[0]).append(" (x5: ").append(df[1]).append(") ").append(sm).append(" || ");
                java.nio.file.Files.write(file, keep);
                com.rtshop.shop.ShopServer.reload(server);
            }
            SelfTest.info("P-11 the old way (a price typed in the editor was saved without \"exact\"): " + old);
            // 지금 방식 (편집기가 exact 를 붙임): 적은 값 그대로, 그 품목의 매입가도 다른 품목도 그대로
            int typed = (int) was[0] + 1000;
            com.rtshop.shop.ShopEditor.save(server, shop, edited(shop, item, typed, true));
            java.util.Map<String, long[]> after = allPrices();
            StringBuilder list = new StringBuilder();
            int[] df = diff(before, after, item, list);
            long[] got = after.get(shop + "|" + item);
            check("3.90.1 P-11 a price typed in the in-game shop editor is the price the shop charges (saved as exact: the weapon and gear mark-up is not multiplied onto it again), "
                            + "its buy-back price stays, and no other item's price moves",
                    got != null && got[0] == typed && got[1] == was[1] && df[0] == 0,
                    "diamond sword " + was[0] + " typed " + typed + " → " + (got == null ? "gone" : got[0] + " buy-back " + was[1] / 100.0 + "→" + got[1] / 100.0)
                            + ", others changed " + df[0] + " " + list + "| the old way: " + old);
            // 매입가보다 싸게 적어도 (P-13): 적은 값 그대로 팔고, 그 물건의 매입가만 적은 값까지 내린다 (사서 되파는 돈벌이가 되지 않게) — 다른 품목은 그대로
            java.nio.file.Files.write(file, keep);
            int low = Math.max(1, (int) (was[1] / 100) / 2);
            com.rtshop.shop.ShopEditor.save(server, shop, edited(shop, item, low, true));
            java.util.Map<String, long[]> lowMap = allPrices();
            long[] cheap = lowMap.get(shop + "|" + item);
            StringBuilder lowList = new StringBuilder();
            int[] lowDf = diff(before, lowMap, item, lowList);
            check("3.90.1 P-13 a typed price is charged exactly even below what the shop used to pay for the item: the price is the typed one and only that item's buy-back price "
                            + "comes down to it (no buy-and-sell-back profit), nothing else moves",
                    cheap != null && cheap[0] == low && cheap[1] <= low * 100L && lowDf[0] == 0,
                    "typed " + low + " → " + (cheap == null ? "gone" : cheap[0] + ", buy-back " + was[1] / 100.0 + "→" + cheap[1] / 100.0) + ", others changed " + lowDf[0] + " " + lowList);
        } catch (Exception e) {
            check("3.90.1 P-11 the editor check ran", false, e.toString());
        } finally {
            try {
                java.nio.file.Files.write(file, keep);
                java.nio.file.Files.deleteIfExists(file.resolveSibling(shop + ".json.bak"));
            } catch (Exception ignored) {
            }
            com.rtshop.shop.ShopServer.reload(server);
        }
    }

    // ------------------------------------------------------------------ M-36 파티 화면 · 핑 (서버 쪽)

    private static void party(MinecraftServer server, ServerLevel level, FakePlayer a, FakePlayer b) {
        PartyConfig c = PartyConfig.get();
        com.rtshop.party.Party.Group g = com.rtshop.party.Party.createForTest(a, b);
        try {
            com.google.gson.JsonObject view = com.rtshop.party.Party.view(server, g);
            com.google.gson.JsonObject m0 = view.getAsJsonArray("members").get(0).getAsJsonObject(), m1 = view.getAsJsonArray("members").get(1).getAsJsonObject();
            check("3.90 M-36 the party sent to the screen carries each member's own colour (their place in the party) and whether outlines and pings are on",
                    view.getAsJsonArray("members").size() == 2 && m0.get("color").getAsInt() == 0 && m1.get("color").getAsInt() == 1
                            && view.get("outlines").getAsBoolean() && view.get("pings").getAsBoolean() && c.outlines && c.pings && c.pingSeconds == 8 && c.pingBurst == 2 && c.pingWindowSeconds == 3,
                    view.toString().length() > 200 ? view.toString().substring(0, 200) : view.toString());
            com.google.gson.JsonObject screen = com.rtshop.party.Party.screenView(a);
            check("3.90 M-36 the party window gets my party, whether I lead it, and the list of players who can be invited",
                    screen.get("screen").getAsBoolean() && screen.get("mine").getAsBoolean() && screen.get("leading").getAsBoolean() && screen.has("online")
                            && screen.getAsJsonArray("members").get(0).getAsJsonObject().has("jobs") && !com.rtshop.party.Party.screenView(b).get("leading").getAsBoolean());
            // 핑: 네 가지, 3초에 2번까지, 너무 먼 곳 · 모르는 종류는 안 됨, 끄면 안 됨
            com.rtshop.party.Party.clearPingsForTest();
            int go = com.rtshop.party.Party.ping(a, "go", a.getX() + 5, a.getY(), a.getZ(), -1, false);
            String json = com.rtshop.party.Party.pingJsonForTest;
            int danger = com.rtshop.party.Party.ping(a, "danger", a.getX() + 5, a.getY(), a.getZ(), -1, true);
            int third = com.rtshop.party.Party.ping(a, "help", a.getX() + 5, a.getY(), a.getZ(), -1, false);
            com.rtshop.party.Party.clearPingsForTest();
            int far = com.rtshop.party.Party.ping(a, "loot", a.getX() + 400, a.getY(), a.getZ(), -1, false);
            int unknown = com.rtshop.party.Party.ping(a, "dance", a.getX() + 5, a.getY(), a.getZ(), -1, false);
            c.pings = false;
            int off = com.rtshop.party.Party.ping(a, "go", a.getX() + 5, a.getY(), a.getZ(), -1, false);
            c.pings = true;
            check("3.90 M-36 pings: four kinds (here, danger, help, loot) go to the party in the same world; at most 2 in 3 seconds, not farther than 128 blocks, and party.json can turn them off",
                    go == 0 && danger == 0 && third == 2 && far == 3 && unknown == 4 && off == 1 && json.contains("\"kind\":\"go\"") && json.contains("\"sec\":8")
                            && com.rtshop.party.Party.PING_KINDS.size() == 4, go + " " + danger + " " + third + " " + far + " " + unknown + " " + off + " " + json);
            // 대상 핑: 생물을 찍으면 그 생물의 번호가 실린다
            net.minecraft.world.entity.monster.Zombie z = net.minecraft.world.entity.EntityType.ZOMBIE.create(level);
            if (z != null) {
                z.setNoAi(true);
                z.moveTo(a.getX() + 2, a.getY(), a.getZ(), 0F, 0F);
                level.addFreshEntity(z);
                com.rtshop.party.Party.clearPingsForTest();
                int target = com.rtshop.party.Party.ping(a, "danger", 0, 0, 0, z.getId(), false);
                check("3.90 M-36 a ping on a creature follows that creature (its id is sent, the spot is taken from where it stands)",
                        target == 0 && com.rtshop.party.Party.pingJsonForTest.contains("\"entity\":" + z.getId()), com.rtshop.party.Party.pingJsonForTest);
                z.discard();
            }
            // 화면의 단추: 나가기 → 만들기
            com.rtshop.party.Party.handleAction(a, new com.rtshop.net.PartyActionPacket(com.rtshop.net.PartyActionPacket.LEAVE, ""));
            boolean left = com.rtshop.party.Party.of(server, a.getUUID()) == null;
            com.rtshop.party.Party.handleAction(a, new com.rtshop.net.PartyActionPacket(com.rtshop.net.PartyActionPacket.CREATE, ""));
            boolean made = com.rtshop.party.Party.of(server, a.getUUID()) != null;
            check("3.90 M-36 the party window's buttons do what the commands did (leave, create)", left && made, left + " " + made);
        } finally {
            c.pings = true;
            com.rtshop.party.Party.clearPingsForTest();
            com.rtshop.party.Party.clearForTest(server);
        }
    }

    // ------------------------------------------------------------------ P-1 ~ P-3 선장 카스 = Night Lich, BOMD 의 나머지는 막음

    private static com.google.gson.JsonObject without(com.google.gson.JsonObject o, String... drop) {
        for (String k : new String[]{"shopBan", "gachaBan", "lootBan", "blockDropBan", "recipeBan", "recipeBanMods"}) {
            com.google.gson.JsonArray keep = new com.google.gson.JsonArray();
            if (o.has(k)) {
                for (com.google.gson.JsonElement e : o.getAsJsonArray(k)) {
                    if (!java.util.Arrays.asList(drop).contains(e.getAsString())) keep.add(e.getAsString());
                }
            }
            o.add(k, keep);
        }
        return o;
    }

    private static void bomd(MinecraftServer server, ServerLevel level, FakePlayer a, int gx, int y, int gz) throws Exception {
        String mod = BomdRules.MOD;
        boolean has = BomdRules.loaded();
        ItemPolicy.Config d = ItemPolicy.Config.defaults();
        check("3.90 P-3 by default nothing from Bosses of Mass Destruction can be bought, drawn, crafted, looted or dropped (item_policy.json version 10)",
                ItemPolicy.Config.VERSION >= 10 && d.shopBan.contains(mod + ":*") && d.gachaBan.contains(mod + ":*") && d.lootBan.contains(mod + ":*")
                        && d.blockDropBan.contains(mod + ":*") && d.recipeBan.contains(mod + ":*") && d.recipeBanMods.contains(mod));
        com.google.gson.JsonObject old = without(d.toJson(), mod + ":*", mod);
        old.addProperty("version", 9);
        ItemPolicy.Config up = ItemPolicy.Config.fromJson(old);
        check("3.90 P-3 an item_policy.json of version 9 gets the Bosses of Mass Destruction bans added (and keeps its other lines)",
                up.recipeBanMods.contains(mod) && up.recipeBan.contains(mod + ":*") && up.lootBan.contains(mod + ":*") && up.shopBan.contains(mod + ":*")
                        && up.lootBan.size() == d.lootBan.size(), up.lootBan.size() + " / " + d.lootBan.size());
        // 3.90.2 (P-18): 리치의 탑만 끄고, 나머지 셋(월드 보스의 건축물)은 간격 5배 — 3.90.0 의 파일(모드째 끔)은 그렇게 고쳐진다
        com.rtshop.story.StructureRarity sr = com.rtshop.story.StructureRarity.load();
        com.rtshop.story.StructureRarity up3 = com.rtshop.story.StructureRarity.upgradedForTest(java.util.List.of("spmovesets", mod), 2);
        com.rtshop.story.StructureRarity kept = com.rtshop.story.StructureRarity.upgradedForTest(java.util.List.of("spmovesets"), 2);
        boolean five = true;
        for (String set : com.rtshop.story.StructureRarity.BOMD_WORLD_BOSS_SETS) {
            five &= Double.valueOf(5.0).equals(sr.sets.get(set)) && Double.valueOf(5.0).equals(up3.sets.get(set)) && !kept.sets.containsKey(set);
        }
        check("3.90.2 P-18 of the mod's structures only the lich tower stays switched off; the obsidilith altar, the gauntlet arena and the void blossom cavern "
                        + "are five times as far apart (about 1/25 as common); a structures.json from 3.90.0 is changed over once, one where the operator removed that line is left alone",
                !sr.off.contains(mod) && sr.off.contains(com.rtshop.story.StructureRarity.BOMD_LICH_TOWER) && five
                        && !up3.off.contains(mod) && up3.off.contains(com.rtshop.story.StructureRarity.BOMD_LICH_TOWER) && up3.off.contains("spmovesets")
                        && !kept.off.contains(com.rtshop.story.StructureRarity.BOMD_LICH_TOWER),
                sr.off + " " + sr.sets + " | upgraded " + up3.off + " " + up3.sets + " | kept " + kept.off + " " + kept.sets);
        BomdRules.Config oldCfg = BomdRules.upgradedForTest("{\"lichOnlyInStory\":true,\"noOtherBosses\":true,\"noSoulStar\":true,\"noEternalNight\":true}");
        BomdRules.Config nowCfg = BomdRules.upgradedForTest("{\"version\":2,\"noOtherBosses\":true}");
        check("3.90.2 P-18 a bomd.json from 3.90.0 lets the other three bosses back into the world once (they are wild world bosses now); the lich and the Soul Star stay as they were, "
                        + "and an operator's later choice is kept",
                !oldCfg.noOtherBosses && oldCfg.lichOnlyInStory && oldCfg.noSoulStar && oldCfg.version == BomdRules.VERSION && nowCfg.noOtherBosses
                        && !BomdRules.get().noOtherBosses && BomdRules.get().worldBossReward,
                oldCfg.noOtherBosses + " " + oldCfg.version + " / " + nowCfg.noOtherBosses + " / now " + BomdRules.get().noOtherBosses);
        worldBossReward(server, level, a, gx, y, gz);
        QuestDef kas = QuestManager.loaded().quests.get("story_1_29");
        String target = kas == null || kas.objectives.size() != 1 ? "?" : kas.objectives.get(0).target;
        check("3.90 P-1 the chapter 1 quest 「Captain Kas」 asks for the Night Lich when the mod is there (the evoker without it), and the lich has a Memory Gate arena and counts as a boss",
                target.equals(has ? BomdRules.LICH : "minecraft:evoker") && StoryArena.specs().containsKey(BomdRules.LICH)
                        && PartyConfig.fresh().bosses.contains(BomdRules.LICH) && StoryArena.supports(BomdRules.LICH) == has, target + " mod=" + has);
        String applied = BomdRules.apply();
        if (!has) {
            check("3.90 P-2 without the mod the Bosses of Mass Destruction rules do nothing", applied.equals("absent"), applied);
            return;
        }
        // ---- 모드가 있을 때
        Object cfg = Class.forName("com.cerbon.bosses_of_mass_destruction.entity.BMDEntities").getField("mobConfig").get(null);
        Object lichCfg = cfg.getClass().getField("lichConfig").get(cfg);
        Object summon = lichCfg.getClass().getField("summonMechanic").get(lichCfg);
        check("3.90 P-2 the mod no longer drops a Soul Star for every 50 undead killed, and a fighting lich no longer locks the world's time to night",
                applied.startsWith("ok") && !summon.getClass().getField("isEnabled").getBoolean(summon) && !lichCfg.getClass().getField("eternalNighttime").getBoolean(lichCfg), applied);
        int recipes = 0, items = 0;
        for (net.minecraft.world.item.crafting.Recipe<?> r : server.getRecipeManager().getRecipes()) {
            net.minecraft.resources.ResourceLocation out = net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(r.getResultItem(server.registryAccess()).getItem());
            if (r.getId().getNamespace().equals(mod) || out != null && out.getNamespace().equals(mod)) recipes++;
        }
        for (net.minecraft.world.item.Item it : net.minecraftforge.registries.ForgeRegistries.ITEMS) {
            net.minecraft.resources.ResourceLocation id = net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(it);
            if (id != null && id.getNamespace().equals(mod)) items++;
        }
        check("3.90 P-3 none of the mod's seven recipes is left in the game (nothing of the mod is needed for the story)", recipes == 0 && items > 0, recipes + " recipes, " + items + " items");
        java.util.Map<String, String> last = com.rtshop.story.StructureRarity.LAST;
        check("3.90.2 P-18 in the generated data pack the lich tower is off and the other three sets are spread five times wider (obsidilith 64 → 320, gauntlet 32 → 160, void blossom 64 → 320 chunks)",
                "off".equals(last.get(mod + ":lich_tower")) && "64 → 320".equals(last.get(mod + ":obsidilith_arena")) && "32 → 160".equals(last.get(mod + ":gauntlet_arena"))
                        && "64 → 320".equals(last.get(mod + ":void_blossom")), last);
        // 3.90.2 (P-18): 리치 + 영혼의 별은 세계에 들어오지 못하고, 나머지 셋(월드 보스)은 들어온다
        StringBuilder entered = new StringBuilder();
        java.util.List<String> ids = new java.util.ArrayList<>(BomdRules.OTHER_BOSSES);
        ids.add(BomdRules.LICH);
        for (String id : ids) {
            net.minecraft.world.entity.EntityType<?> type = net.minecraftforge.registries.ForgeRegistries.ENTITY_TYPES.getValue(net.minecraft.resources.ResourceLocation.tryParse(id));
            net.minecraft.world.entity.Entity e = type == null ? null : type.create(level);
            if (e == null) {
                entered.append(id).append("=missing ");
                continue;
            }
            e.moveTo(gx + 0.5, y + 6, gz + 0.5, 0F, 0F);
            boolean in = level.addFreshEntity(e) && level.getEntity(e.getUUID()) != null;
            if (in) entered.append(id).append(' ');
            e.discard();
        }
        net.minecraft.world.item.Item star = net.minecraftforge.registries.ForgeRegistries.ITEMS.getValue(net.minecraft.resources.ResourceLocation.tryParse(BomdRules.SOUL_STAR));
        net.minecraft.world.entity.item.ItemEntity drop = new net.minecraft.world.entity.item.ItemEntity(level, gx + 0.5, y + 6, gz + 0.5, new net.minecraft.world.item.ItemStack(star));
        boolean starIn = level.addFreshEntity(drop) && level.getEntity(drop.getUUID()) != null;
        drop.discard();
        String es = entered.toString();
        check("3.90.2 P-18 the obsidilith, the gauntlet and the void blossom can enter the world again (wild world bosses, called the mod's own way); "
                        + "a lich outside the Memory Gate still cannot, and a Soul Star still cannot be dropped",
                es.contains(BomdRules.OTHER_BOSSES.get(0)) && es.contains(BomdRules.OTHER_BOSSES.get(1)) && es.contains(BomdRules.OTHER_BOSSES.get(2)) && !es.contains(BomdRules.LICH)
                        && !es.contains("missing") && !starIn && star != net.minecraft.world.item.Items.AIR, entered + " star=" + starIn);
        // 기억의 문: 리치가 「선장 카스」로 서고, 혜성의 폭발이 바닥을 뚫지 않는다
        StoryArena.reload();
        StoryArena.testOverworld = true;
        StoryArena.addTestPlayer(a);
        try {
            a.setPos(gx + 0.5, y + 1, gz + 0.5);
            boolean in = StoryArena.enter(a, BomdRules.LICH, true);
            StoryArena.wake(a);
            StoryArena.forceTick(server, StoryArena.WAKE_TICKS + 10);
            net.minecraft.world.entity.LivingEntity boss = StoryArena.bossForTest(server, 0);
            String name = boss == null || boss.getCustomName() == null ? "" : boss.getCustomName().getContents().toString();
            BlockPos c = StoryArena.center(server, 0);
            ServerLevel al = StoryArena.level(server);
            BlockPos floor = c.offset(6, 0, 0);
            net.minecraft.world.level.block.state.BlockState before = al.getBlockState(floor);
            al.explode(null, floor.getX() + 0.5, floor.getY() + 1.2, floor.getZ() + 0.5, 4.0F, net.minecraft.world.level.Level.ExplosionInteraction.TNT);
            boolean floorKept = !before.isAir() && al.getBlockState(floor) == before;
            check("3.90 P-1 in the Memory Gate the Night Lich stands as 「Captain Kas」 (boss bar name, counted for the party), and explosions there do not break the arena",
                    in && boss != null && boss.isAlive() && BossCredit.id(boss).equals(BomdRules.LICH) && name.contains("rtshop.boss.kas") && boss.getTags().contains(StoryArena.BOSS_TAG)
                            && BossScale.members(boss) == 1 && floorKept, in + " " + boss + " name=" + name + " floor=" + floorKept);
            if (boss != null) boss.discard();
        } finally {
            StoryArena.clearForTest(server);
            StoryArena.testOverworld = false;
        }
    }

    // ------------------------------------------------------------------ P-5 함께 싸우는 사람 수에 따른 보스 보정

    private static void scaling(MinecraftServer server, ServerLevel level, FakePlayer a, FakePlayer b, int gx, int y, int gz) {
        PartyConfig c = PartyConfig.get();
        check("3.90 P-5 · 3.94.15 BM-1 from the second fighter on, each one adds 80% boss health and no boss attack (alone: unchanged; 4 = ×3.4 / ×1; 12 = ×9.8 / ×1) — "
                        + "each fighter's share of the health is less than alone and shrinks with more fighters (2 = 90%, 12 ≈ 82%)",
                c.bossScale && c.bossHealthPerMember == 0.8 && c.bossDamagePerMember == 0.0 && c.bossScaleRadius == 64 && BossScale.healthMul(1) == 1.0 && BossScale.damageMul(1) == 1.0
                        && Math.abs(BossScale.healthMul(4) - 3.4) < 1e-9 && Math.abs(BossScale.damageMul(4) - 1.0) < 1e-9
                        && Math.abs(BossScale.healthMul(12) - 9.8) < 1e-9 && Math.abs(BossScale.damageMul(12) - 1.0) < 1e-9
                        && BossScale.healthMul(2) / 2 < 1.0 && BossScale.healthMul(12) / 12 < BossScale.healthMul(2) / 2
                        && PartyConfig.upgradeScale(0.5) == 0.8 && PartyConfig.upgradeScale(1.2) == 0.8 && PartyConfig.upgradeScale(1.0) == 1.0,
                BossScale.healthMul(4) + " " + BossScale.damageMul(4) + " " + BossScale.healthMul(12) + " " + BossScale.damageMul(12));
        net.minecraft.world.entity.monster.Zombie solo = net.minecraft.world.entity.EntityType.ZOMBIE.create(level), four = net.minecraft.world.entity.EntityType.ZOMBIE.create(level);
        if (solo == null || four == null) return;
        try {
            solo.moveTo(gx + 0.5, y + 6, gz + 0.5, 0F, 0F);
            four.moveTo(gx + 1.5, y + 6, gz + 0.5, 0F, 0F);
            solo.setNoAi(true);
            four.setNoAi(true);
            boolean first = BossScale.apply(four, 4, null), again = BossScale.apply(four, 9, null);
            BossScale.apply(solo, 1, null);
            net.minecraftforge.event.entity.living.LivingHurtEvent hitFour = new net.minecraftforge.event.entity.living.LivingHurtEvent(four, level.damageSources().magic(), 10F);
            net.minecraftforge.event.entity.living.LivingHurtEvent hitSolo = new net.minecraftforge.event.entity.living.LivingHurtEvent(solo, level.damageSources().magic(), 10F);
            BossScale.onHurt(hitFour);
            BossScale.onHurt(hitSolo);
            net.minecraftforge.event.entity.living.LivingHurtEvent byFour = new net.minecraftforge.event.entity.living.LivingHurtEvent(a, level.damageSources().mobAttack(four), 10F);
            net.minecraftforge.event.entity.living.LivingHurtEvent bySolo = new net.minecraftforge.event.entity.living.LivingHurtEvent(a, level.damageSources().mobAttack(solo), 10F);
            BossScale.onHurt(byFour);
            BossScale.onHurt(bySolo);
            check("3.90 P-5 · 3.94.15 BM-1 the count is written on the boss once: a boss fought by four takes 1/3.4 of each hit and hits no harder, a boss fought alone is unchanged",
                    first && !again && BossScale.members(four) == 4 && BossScale.members(solo) == 1 && Math.abs(hitFour.getAmount() - 10F / 3.4F) < 1e-4 && hitSolo.getAmount() == 10F
                            && Math.abs(byFour.getAmount() - 10F) < 1e-4 && bySolo.getAmount() == 10F,
                    BossScale.members(four) + " " + hitFour.getAmount() + " " + hitSolo.getAmount() + " " + byFour.getAmount() + " " + bySolo.getAmount());
            // 레이드 보스 · 보스가 아닌 몹은 세지 않는다
            net.minecraft.world.entity.monster.Zombie plain = net.minecraft.world.entity.EntityType.ZOMBIE.create(level);
            if (plain != null) {
                net.minecraftforge.event.entity.living.LivingHurtEvent hitPlain = new net.minecraftforge.event.entity.living.LivingHurtEvent(plain, level.damageSources().playerAttack(a), 10F);
                BossScale.onHurt(hitPlain);
                plain.addTag(com.rtshop.raid.Raid.BOSS_TAG);
                check("3.90 P-5 ordinary mobs are never counted, and raid bosses keep the raid's own multipliers",
                        hitPlain.getAmount() == 10F && BossScale.members(plain) == 0 && !BossScale.apply(plain, 5, null) && !BossScale.isScaled(plain), hitPlain.getAmount());
                plain.discard();
            }
            // 세계의 보스: 처음 맞을 때 센다 (가짜 플레이어는 접속자가 아니라 혼자로 센다)
            net.minecraft.world.entity.monster.Zombie world = net.minecraft.world.entity.EntityType.ZOMBIE.create(level);
            if (world != null) {
                world.addTag(StoryArena.BOSS_TAG);
                world.moveTo(gx + 0.5, y + 6, gz + 0.5, 0F, 0F);
                net.minecraftforge.event.entity.living.LivingHurtEvent hitWorld = new net.minecraftforge.event.entity.living.LivingHurtEvent(world, level.damageSources().playerAttack(a), 10F);
                BossScale.onHurt(hitWorld);
                check("3.90 P-5 a boss outside the Memory Gate is counted at its first hit (the hitter and party members within 64 blocks)",
                        BossScale.members(world) == 1 && hitWorld.getAmount() == 10F && BossScale.fighters(a, world).size() == 1, BossScale.members(world) + " " + hitWorld.getAmount());
                world.discard();
            }
        } finally {
            solo.discard();
            four.discard();
        }
    }

    // ------------------------------------------------------------------ P-4 보스 재도전권

    private static void retry(MinecraftServer server, ServerLevel level, FakePlayer a, FakePlayer b, int gx, int y, int gz) {
        ShopData general = ShopServer.shops().get("general");
        int idx = -1;
        if (general != null) for (int i = 0; i < general.entries.size(); i++) if (general.entries.get(i).stack.is(ModItems.BOSS_RETRY.get())) idx = i;
        check("3.90 P-4 the general store sells the Boss Retry Ticket for 15,000 G and does not buy it back",
                idx >= 0 && general.entries.get(idx).price == 15000 && general.entries.get(idx).buyable && !general.entries.get(idx).sellable
                        && StoryArena.retryMinutes == 10 && !StoryArena.retryFreeWhenOver, idx < 0 ? "missing" : general.entries.get(idx).price);
        BossRetry.clear(a);
        BossRetry.clear(b);
        boolean none = BossRetry.use(a) == BossRetry.FAILED && BossRetry.secondsLeft(a) == 0;
        // 세계의 보스: 좀비를 보스 목록에 잠깐 넣고, 그 곁에서 쓰러진 것으로 적는다
        PartyConfig c = PartyConfig.get();
        BlockPos ground = level.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, new BlockPos(gx, 0, gz));
        a.setPos(gx + 0.5, ground.getY(), gz + 0.5);
        boolean noBoss = !BossRetry.record(a, null);   // 곁에 이야기 보스가 없으면 적지 않는다 (좀비를 보스 목록에 넣기 전)
        boolean added = c.bosses.add("minecraft:zombie");
        net.minecraft.world.entity.monster.Zombie z = net.minecraft.world.entity.EntityType.ZOMBIE.create(level);
        try {
            if (z != null) {
                z.setNoAi(true);
                z.moveTo(gx + 2.5, ground.getY(), gz + 0.5, 0F, 0F);
                level.addFreshEntity(z);
            }
            boolean recorded = z != null && BossRetry.record(a, level.damageSources().mobAttack(z)) && !BossRetry.recordOf(a).getBoolean("arena")
                    && BossRetry.recordOf(a).getString("boss").equals("minecraft:zombie") && BossRetry.secondsLeft(a) > 590;
            a.setPos(gx + 300.5, ground.getY() + 60, gz + 0.5);
            int used = BossRetry.use(a);
            boolean back = Math.abs(a.getX() - (gx + 0.5)) < 12 && Math.abs(a.getZ() - (gz + 0.5)) < 12 && Math.abs(a.getY() - ground.getY()) < 10
                    && !level.getBlockState(a.blockPosition().below()).getCollisionShape(level, a.blockPosition().below()).isEmpty();
            check("3.90 P-4 without a recent fall to a story boss the ticket cannot be used; after falling next to a boss it brings the player back to a safe spot there, once",
                    none && noBoss && recorded && used == BossRetry.USED && back && BossRetry.recordOf(a).isEmpty() && BossRetry.use(a) == BossRetry.FAILED,
                    none + " " + noBoss + " " + recorded + " " + used + " " + a.position());
            // 10분이 지나면 못 쓴다
            if (z != null) BossRetry.record(a, level.damageSources().mobAttack(z));
            BossRetry.clockSkewForTest = 11 * 60_000L;
            boolean expired = BossRetry.secondsLeft(a) == 0 && BossRetry.use(a) == BossRetry.FAILED;
            BossRetry.clockSkewForTest = 0L;
            check("3.90 P-4 the ticket only works within 10 minutes of the fall (story_arenas.json: retryMinutes)", expired && BossRetry.secondsLeft(a) > 0, BossRetry.secondsLeft(a));
            BossRetry.clear(a);
        } finally {
            BossRetry.clockSkewForTest = 0L;
            if (added) c.bosses.remove("minecraft:zombie");
            if (z != null) z.discard();
        }
        // 기억의 문: 파티가 아직 싸우는 중이면 다시 합류한다
        StoryArena.reload();
        StoryArena.testOverworld = true;
        StoryArena.addTestPlayer(a);
        StoryArena.addTestPlayer(b);
        try {
            a.setPos(gx + 0.5, y + 1, gz + 0.5);
            b.setPos(gx + 1.5, y + 1, gz + 0.5);
            boolean in = StoryArena.enter(a, "minecraft:evoker", true);
            StoryArena.Session s = StoryArena.session(0);
            if (s != null && !s.members.contains(b.getUUID())) s.members.add(b.getUUID());
            BlockPos c0 = StoryArena.center(server, 0);
            b.setPos(c0.getX() + 3.5, c0.getY() + 1, c0.getZ() + 0.5);
            StoryArena.wake(a);
            StoryArena.forceTick(server, StoryArena.WAKE_TICKS + 10);
            boolean rec = s != null && BossRetry.record(b, null) && BossRetry.recordOf(b).getBoolean("arena") && BossRetry.recordOf(b).getInt("slot") == 0;
            boolean insideRefused = BossRetry.use(b) == BossRetry.FAILED;   // 아직 안에 있다
            b.setPos(gx + 1.5, y + 1, gz + 0.5);                            // 쓰러져 밖으로 나갔다
            StoryArena.forceTick(server, 2);
            boolean stillOn = s != null && s.state == StoryArena.FIGHT;
            int used = BossRetry.use(b);
            boolean rejoined = s != null && StoryArena.inSlot(b, s) && BossRetry.recordOf(b).isEmpty();
            check("3.90 P-4 a party member who fell in a Memory Gate fight rejoins it with the ticket while the party is still fighting (not from inside)",
                    in && rec && insideRefused && stillOn && used == BossRetry.USED && rejoined, in + " " + rec + " " + insideRefused + " " + stillOn + " " + used + " " + rejoined);
            // 끝난 보스전: 그 보스를 잡는 퀘스트가 없으면 다시 열지 않고 표도 쓰지 않는다
            BossRetry.record(b, null);
            StoryArena.clearForTest(server);
            StoryArena.addTestPlayer(b);
            b.setPos(gx + 1.5, y + 1, gz + 0.5);
            check("3.90 P-4 when the Memory Gate fight is over and the player has no quest for that boss, nothing opens and the ticket is kept",
                    BossRetry.use(b) == BossRetry.FAILED && StoryArena.sessionsForTest().isEmpty());
        } finally {
            BossRetry.clear(a);
            BossRetry.clear(b);
            StoryArena.clearForTest(server);
            StoryArena.testOverworld = false;
        }
    }

    // ------------------------------------------------------------------ M-22 리더보드 블록

    private static void leaderboard(MinecraftServer server, ServerLevel level, int gx, int y, int gz) {
        BlockPos main = new BlockPos(gx + 2, Math.min(level.getMaxBuildHeight() - 8, y + 48), gz + 2);
        BlockState base = ModEnhance.LEADERBOARD.get().defaultBlockState();
        UUID fake = UUID.fromString("00000390-0000-4000-8000-000000000390");
        try {
            for (Direction facing : new Direction[]{Direction.SOUTH, Direction.EAST}) {
                for (int i = 0; i < LeaderboardBlock.PARTS; i++) level.setBlock(LeaderboardBlock.partPos(main, facing, i), Blocks.AIR.defaultBlockState(), 3);
                LeaderboardBlock.place(level, main, facing, base);
                int parts = 0, entities = 0, shapes = 0;
                for (int i = 0; i < LeaderboardBlock.PARTS; i++) {
                    BlockPos p = LeaderboardBlock.partPos(main, facing, i);
                    BlockState s = level.getBlockState(p);
                    if (s.is(ModEnhance.LEADERBOARD.get()) && s.getValue(LeaderboardBlock.PART) == i && LeaderboardBlock.mainPos(p, s).equals(main)) parts++;
                    if (level.getBlockEntity(p) instanceof LeaderboardBlockEntity) entities++;
                    if (!s.getShape(level, p).isEmpty() && s.getShape(level, p).bounds().getYsize() <= 1.0001) shapes++;
                }
                BlockPos right = main.relative(LeaderboardBlock.right(facing));
                check("3.90 M-22 the Ember Stone stands as six cells (2 wide to the viewer's right, 3 tall) with one block entity in its first cell, facing " + facing,
                        parts == 6 && entities == 1 && shapes == 6 && level.getBlockEntity(main) instanceof LeaderboardBlockEntity
                                && level.getBlockState(right).is(ModEnhance.LEADERBOARD.get()) && level.getLightEmission(main) == 10,
                        parts + " " + entities + " " + shapes + " light=" + level.getLightEmission(main));
                if (facing == Direction.SOUTH) {
                    // 순위: 이번 주 총 수익 1위를 하나 넣고, 비석이 그것을 모아 화면으로 보낼 꾸러미에 싣는지
                    Ranks.Rec rec = new Ranks.Rec();
                    rec.name = "T390_First";
                    rec.week.put(Ranks.EARNED, 9_000_000_000L);
                    Ranks.data(server).recs.put(fake, rec);
                    String json = Ranks.boardJson(server);
                    LeaderboardBlockEntity be = (LeaderboardBlockEntity) level.getBlockEntity(main);
                    boolean changed = be != null && be.refresh();
                    boolean same = be != null && !be.refresh();
                    CompoundTag tag = be == null ? new CompoundTag() : be.getUpdateTag();
                    LeaderboardBlockEntity copy = new LeaderboardBlockEntity(main, level.getBlockState(main));
                    copy.load(tag);
                    boolean cats = copy.cats.size() == 3 && copy.cats.get(0).id.equals(Ranks.EARNED) && copy.cats.get(1).id.equals(Ranks.KILLS) && copy.cats.get(2).id.equals(Ranks.BOSSES);
                    boolean top = cats && !copy.cats.get(0).rows.isEmpty() && copy.cats.get(0).rows.get(0).name.equals("T390_First")
                            && copy.cats.get(0).rows.get(0).value == 9_000_000_000L && copy.cats.get(0).rows.size() <= Ranks.BOARD_ROWS;
                    check("3.90 M-22 the Ember Stone gathers this week's top five for total earnings, monster kills and boss kills, sends them to the screen only when they change, "
                                    + "and cycles every 10 seconds", changed && same && top && copy.seconds == 10 && be.boardForTest().equals(json),
                            changed + " " + same + " " + cats + " " + (json.length() > 160 ? json.substring(0, 160) : json));
                }
                // 어느 칸을 치우든 여섯 칸이 모두 사라진다
                level.setBlock(LeaderboardBlock.partPos(main, facing, 4), Blocks.AIR.defaultBlockState(), 3);
                int left = 0;
                for (int i = 0; i < LeaderboardBlock.PARTS; i++) if (level.getBlockState(LeaderboardBlock.partPos(main, facing, i)).is(ModEnhance.LEADERBOARD.get())) left++;
                check("3.90 M-22 removing any cell of the Ember Stone removes all six, facing " + facing, left == 0, left);
            }
            check("3.90 M-22 the Ember Stone is never listed in an NPC shop", com.rtshop.rules.ItemPolicy.NEVER_IN_SHOP.contains("rtshop:leaderboard"));
        } finally {
            Ranks.data(server).recs.remove(fake);
            for (Direction facing : new Direction[]{Direction.SOUTH, Direction.EAST}) {
                for (int i = 0; i < LeaderboardBlock.PARTS; i++) level.setBlock(LeaderboardBlock.partPos(main, facing, i), Blocks.AIR.defaultBlockState(), 3);
            }
        }
    }
}
