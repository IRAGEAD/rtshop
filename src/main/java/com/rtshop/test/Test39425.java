package com.rtshop.test;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.rtshop.economy.EconomyConfig;
import com.rtshop.rules.DeathPenalty;
import com.rtshop.rules.RangedBalance;
import com.rtshop.rules.RepairRules;
import com.rtshop.shop.PricingConfig;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.AnvilUpdateEvent;
import net.minecraftforge.registries.ForgeRegistries;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 3.94.25 자체 점검 (사용자 12-07 14:29 "키, 클릭이 없는 나머지 도움말은 자연스러운 대사 형식으로 하고, 칵테일 수입은 상향, 데스 페널티 명령어와 부활 후유증 세기 설정도 만들기,
 * 루비 쇠뇌 2종의 수리 재료를 다른 재료로 바꿔줘."):
 * CK-6 통 수고비 20 → 30 G (옛 기본값일 때만 옮김) · RP-2 모루에서 다른 재료로 고치기 (ranged.json 의 repair — 루비 쇠뇌는 화염 루비) ·
 * DP-4 부활 후유증 세기 설정과 /rtshop death 명령어 · JQ-2 직업 퀘스트의 [모드:say] 줄 (화면 쪽 그리기는 ClientSelfTest).
 */
final class Test39425 {
    private Test39425() {
    }

    static void run(MinecraftServer server, ServerLevel level, FakePlayer a) {
        SelfTest.section("3.94.25 (12-07: barrel fee 30 G, ruby crossbows repaired with fire rubies, /rtshop death and the sickness strength, mod-only speech lines in the job quests)");
        Test389.step("3.94.25 barrel fee", Test39425::barrel);
        Test389.step("3.94.25 anvil repair material", () -> repair(level, a));
        Test389.step("3.94.25 death penalty command", () -> death(server, level));
        Test389.step("3.94.25 job quest speech lines", Test39425::sayLines);
    }

    // ------------------------------------------------------------------ CK-6

    private static void barrel() {
        String b = "kaleidoscope_tavern:barrel", k = PricingConfig.KEG;
        JsonObject old = JsonParser.parseString("{\"labor\":{\"" + b + "\":20.0,\"" + k + "\":20.0,\"kaleidoscope_tavern:shaker\":40.0,\"kaleidoscope_cookery:teapot\":20.0}}").getAsJsonObject();
        JsonObject mine = JsonParser.parseString("{\"labor\":{\"" + b + "\":25.0,\"" + k + "\":5.0}}").getAsJsonObject();
        int moved = PricingConfig.migrateBarrelFee(old), kept = PricingConfig.migrateBarrelFee(mine), again = PricingConfig.migrateBarrelFee(old);
        PricingConfig pc = PricingConfig.get();
        JsonObject ol = old.getAsJsonObject("labor"), ml = mine.getAsJsonObject("labor");
        SelfTest.check("3.94.25 CK-6 the barrel (and keg) fee is 30 G a batch now (was 20): a pricing.json still holding 20 is moved once (file version 11), the shaker 40 and the teapot 20 "
                        + "stay, numbers the operator set stay, the margin is still 5%",
                PricingConfig.BARREL_LABOR == 30.0 && PricingConfig.BARREL_MARGIN == 0.05 && PricingConfig.FILE_VERSION >= 11 && moved == 2 && kept == 0 && again == 0
                        && ol.get(b).getAsDouble() == 30.0 && ol.get(k).getAsDouble() == 30.0 && ol.get("kaleidoscope_tavern:shaker").getAsDouble() == 40.0
                        && ol.get("kaleidoscope_cookery:teapot").getAsDouble() == 20.0 && ml.get(b).getAsDouble() == 25.0 && ml.get(k).getAsDouble() == 5.0
                        && Math.abs(pc.labor.getOrDefault(b, -1.0) - 30.0) < 1e-9 && Math.abs(pc.labor.getOrDefault(k, -1.0) - 30.0) < 1e-9
                        && Math.abs(pc.margins.getOrDefault(b, -1.0) - 0.05) < 1e-9 && Math.abs(pc.labor.getOrDefault("kaleidoscope_tavern:shaker", -1.0) - 40.0) < 1e-9,
                "moved " + moved + " kept " + kept + " again " + again + " live " + pc.labor.get(b) + " / " + pc.labor.get(k) + " file " + old);
    }

    // ------------------------------------------------------------------ RP-2

    private static void repair(ServerLevel level, FakePlayer a) {
        RangedBalance.Config fresh = new RangedBalance.Config();
        SelfTest.check("3.94.25 RP-2 the two ruby crossbows are repaired with a Mining Master fire ruby by default (the mod's own material, the nether ruby, cannot be had in this pack) "
                        + "and ranged.json carries the 'repair' list",
                "miningmaster:fire_ruby".equals(fresh.repair.get("archers:ruby_rapid_crossbow")) && "miningmaster:fire_ruby".equals(fresh.repair.get("archers:ruby_heavy_crossbow"))
                        && fresh.repair.size() == 2 + RangedBalance.REPAIR_4103.size() && fresh.damage.size() == RangedBalance.DEFAULTS.size(), fresh.repair);   // 4.10.3: + Iron's Spells 39
        RangedBalance.Config c = RangedBalance.get();
        Map<String, String> keep = new LinkedHashMap<>(c.repair);
        try {
            c.repair.clear();
            c.repair.put("minecraft:crossbow", "minecraft:emerald");
            c.repair.put("minecraft:bow", "no_such_mod:thing");
            ItemStack bow = new ItemStack(Items.CROSSBOW);
            int max = bow.getMaxDamage(), quarter = max / 4;
            bow.setDamageValue(max - 10);
            boolean mat = RepairRules.materialFor(bow) == Items.EMERALD && RepairRules.materialFor(new ItemStack(Items.BOW)) == null
                    && RepairRules.materialFor(new ItemStack(Items.IRON_SWORD)) == null && RepairRules.materialFor(ItemStack.EMPTY) == null;
            // 재료 하나 = 1/4, 셋이면 3/4, 다섯을 넣어도 넷까지만 쓴다
            RepairRules.Result one = RepairRules.repair(bow, new ItemStack(Items.EMERALD, 1), "", 0);
            RepairRules.Result five = RepairRules.repair(bow, new ItemStack(Items.EMERALD, 5), "", 3);
            RepairRules.Result full = RepairRules.repair(new ItemStack(Items.CROSSBOW), new ItemStack(Items.EMERALD, 5), "", 0);
            RepairRules.Result named = RepairRules.repair(bow, new ItemStack(Items.EMERALD, 1), "Old Faithful", 0);
            boolean math = one != null && one.used() == 1 && one.cost() == 1 && one.output().getDamageValue() == max - 10 - quarter && one.output().getBaseRepairCost() == 1
                    && five != null && five.used() == 4 && five.cost() == 7 && five.output().getDamageValue() == 0 && full == null
                    && named != null && named.cost() == 2 && "Old Faithful".equals(named.output().getHoverName().getString()) && bow.getDamageValue() == max - 10;
            // 이벤트 버스로: 정한 재료만 결과를 낸다, 다른 재료 · 멀쩡한 물건은 바닐라에 맡긴다, 40 레벨 이상이면 안 됨
            AnvilUpdateEvent ok = new AnvilUpdateEvent(bow, new ItemStack(Items.EMERALD, 2), "", 0, a);
            MinecraftForge.EVENT_BUS.post(ok);
            AnvilUpdateEvent other = new AnvilUpdateEvent(bow, new ItemStack(Items.DIAMOND, 2), "", 0, a);
            MinecraftForge.EVENT_BUS.post(other);
            AnvilUpdateEvent whole = new AnvilUpdateEvent(new ItemStack(Items.CROSSBOW), new ItemStack(Items.EMERALD, 2), "", 0, a);
            MinecraftForge.EVENT_BUS.post(whole);
            AnvilUpdateEvent dear = new AnvilUpdateEvent(bow, new ItemStack(Items.EMERALD, 2), "", 39, a);
            MinecraftForge.EVENT_BUS.post(dear);
            boolean bus = !ok.isCanceled() && !ok.getOutput().isEmpty() && ok.getOutput().getDamageValue() == max - 10 - 2 * quarter && ok.getCost() == 2 && ok.getMaterialCost() == 2
                    && other.getOutput().isEmpty() && whole.getOutput().isEmpty() && dear.getOutput().isEmpty() == !a.getAbilities().instabuild;
            // 진짜 모루 창: 결과 칸에 고친 물건이 놓인다
            int menuDamage = -1, menuCost = -1;
            try {
                AnvilMenu menu = new AnvilMenu(0, a.getInventory(), ContainerLevelAccess.create(level, a.blockPosition()));
                menu.getSlot(0).set(bow.copy());
                menu.getSlot(1).set(new ItemStack(Items.EMERALD, 3));
                ItemStack res = menu.getSlot(2).getItem();
                menuDamage = res.isEmpty() ? -1 : res.getDamageValue();
                menuCost = menu.getCost();
                menu.getSlot(0).set(ItemStack.EMPTY);
                menu.getSlot(1).set(ItemStack.EMPTY);
            } catch (Throwable t) {
                menuDamage = -2;
                com.rtshop.RtShop.LOGGER.error("[rtshop-selftest] 3.94.25 anvil menu", t);
            }
            SelfTest.check("3.94.25 RP-2 an item with a repair material set in ranged.json is repaired on the anvil the vanilla way: a quarter of its durability a piece, one level a piece "
                            + "(+1 for a new name), the next repair costs more, never past full, 40 levels or more is refused; other materials and undamaged items are left to vanilla; "
                            + "a real anvil window shows the repaired item",
                    mat && math && bus && menuDamage == max - 10 - 3 * quarter && menuCost == 3,
                    "mat " + mat + " math " + math + " bus " + bus + " (" + ok.getOutput() + " cost " + ok.getCost() + "/" + ok.getMaterialCost() + ") menu " + menuDamage + " cost " + menuCost
                            + " | one " + show(one) + " five " + show(five) + " named " + show(named));
        } finally {
            c.repair.clear();
            c.repair.putAll(keep);
        }
        // 모드팩: 진짜 루비 쇠뇌와 화염 루비
        Item heavy = ForgeRegistries.ITEMS.getValue(new ResourceLocation("archers", "ruby_heavy_crossbow")), rapid = ForgeRegistries.ITEMS.getValue(new ResourceLocation("archers", "ruby_rapid_crossbow"));
        Item ruby = ForgeRegistries.ITEMS.getValue(new ResourceLocation("miningmaster", "fire_ruby"));
        String name = "3.94.25 RP-2 (only in the pack) both Archers ruby crossbows take a fire ruby on the anvil: one ruby gives back a quarter of the durability";
        if (heavy == null || heavy == Items.AIR || rapid == null || rapid == Items.AIR || ruby == null || ruby == Items.AIR) {
            SelfTest.check(name, true, "(Archers ruby crossbows or Mining Master not present)");
            return;
        }
        StringBuilder detail = new StringBuilder();
        boolean all = true;
        for (Item it : new Item[]{heavy, rapid}) {
            ItemStack s = new ItemStack(it);
            int max = s.getMaxDamage();
            s.setDamageValue(max - 1);
            AnvilUpdateEvent ev = new AnvilUpdateEvent(s, new ItemStack(ruby, 1), "", 0, a);
            MinecraftForge.EVENT_BUS.post(ev);
            boolean good = RepairRules.materialFor(s) == ruby && !ev.getOutput().isEmpty() && ev.getOutput().getDamageValue() == max - 1 - max / 4 && ev.getMaterialCost() == 1 && ev.getCost() == 1;
            all &= good;
            detail.append(ForgeRegistries.ITEMS.getKey(it)).append(" max ").append(max).append(" → ").append(ev.getOutput().isEmpty() ? "none" : String.valueOf(ev.getOutput().getDamageValue())).append("  ");
        }
        SelfTest.check(name, all, detail.toString());
    }

    private static String show(RepairRules.Result r) {
        return r == null ? "null" : r.output().getDamageValue() + "/" + r.cost() + "/" + r.used();
    }

    // ------------------------------------------------------------------ DP-4

    private static void death(MinecraftServer server, ServerLevel level) throws Exception {
        EconomyConfig c = EconomyConfig.get();
        double keepMin = c.deathLossMinPercent, keepMax = c.deathLossMaxPercent, keepH = c.revivalHealthCutPercent, keepS = c.revivalSpeedCutPercent;
        boolean keepCheck = c.checkDeathLoss, keepSick = c.revivalSickness;
        int keepSec = c.revivalSicknessSeconds;
        boolean defaults = keepH == 30.0 && keepS == 20.0 && Math.abs(DeathPenalty.healthCut() - 0.30) < 1e-9 && Math.abs(DeathPenalty.speedCut() - 0.20) < 1e-9;
        FakePlayer p = Test386.fresh(level, "t39425_dead");
        net.minecraft.commands.CommandSourceStack src = server.createCommandSourceStack().withSuppressedOutput();
        try {
            p.removeAllEffects();
            p.setHealth(p.getMaxHealth());
            double hp0 = p.getMaxHealth(), sp0 = p.getAttributeValue(Attributes.MOVEMENT_SPEED);
            // 세기를 바꾼 뒤 걸리면 그 세기로
            int r1 = server.getCommands().performPrefixedCommand(src, "rtshop death strength 50 10");
            DeathPenalty.apply(p);
            double hp1 = p.getMaxHealth(), sp1 = p.getAttributeValue(Attributes.MOVEMENT_SPEED);
            // 앓는 중에 바꾸면 바로 새 세기로 (FakePlayer 는 접속자 목록에 없어 직접 부른다)
            server.getCommands().performPrefixedCommand(src, "rtshop death strength 0 25.5");
            boolean refreshed = DeathPenalty.refresh(p);
            double hp2 = p.getMaxHealth(), sp2 = p.getAttributeValue(Attributes.MOVEMENT_SPEED);
            MobEffectInstance in = p.getEffect(DeathPenalty.SICKNESS.get());
            p.removeEffect(DeathPenalty.SICKNESS.get());
            double hp3 = p.getMaxHealth(), sp3 = p.getAttributeValue(Attributes.MOVEMENT_SPEED);
            SelfTest.check("3.94.25 DP-4 the Revival Sickness strength comes from economy.json (default 30% health, 20% speed): set to 50/10 it halves max health and takes a tenth of the speed, "
                            + "changed while someone is sick it is re-applied at once, and curing gives everything back",
                    defaults && r1 > 0 && in != null && Math.abs(hp1 - hp0 * 0.5) < 1e-6 && Math.abs(sp1 - sp0 * 0.9) < 1e-6 && refreshed && Math.abs(hp2 - hp0) < 1e-6
                            && Math.abs(sp2 - sp0 * 0.745) < 1e-6 && Math.abs(hp3 - hp0) < 1e-6 && Math.abs(sp3 - sp0) < 1e-6,
                    "defaults " + defaults + " r1 " + r1 + " hp " + hp0 + "→" + hp1 + "→" + hp2 + "→" + hp3 + " speed " + sp0 + "→" + sp1 + "→" + sp2 + "→" + sp3);

            // 명령어: 값이 바로 바뀌고 파일에 적힌다, 틀린 값은 거절
            int a1 = server.getCommands().performPrefixedCommand(src, "rtshop death loss 2.5 12");
            int a2 = server.getCommands().performPrefixedCommand(src, "rtshop death check false");
            int a3 = server.getCommands().performPrefixedCommand(src, "rtshop death sickness false");
            int a4 = server.getCommands().performPrefixedCommand(src, "rtshop death time 90");
            int a5 = server.getCommands().performPrefixedCommand(src, "rtshop death strength 40 15");
            int show = server.getCommands().performPrefixedCommand(src, "rtshop death");
            boolean set = c.deathLossMinPercent == 2.5 && c.deathLossMaxPercent == 12.0 && !c.checkDeathLoss && !c.revivalSickness && c.revivalSicknessSeconds == 90
                    && c.revivalHealthCutPercent == 40.0 && c.revivalSpeedCutPercent == 15.0;
            JsonObject file = JsonParser.parseString(Files.readString(EconomyConfig.path(), StandardCharsets.UTF_8)).getAsJsonObject();
            boolean saved = file.get("deathLossMinPercent").getAsDouble() == 2.5 && file.get("deathLossMaxPercent").getAsDouble() == 12.0 && !file.get("checkDeathLoss").getAsBoolean()
                    && !file.get("revivalSickness").getAsBoolean() && file.get("revivalSicknessSeconds").getAsInt() == 90 && file.get("revivalHealthCutPercent").getAsDouble() == 40.0
                    && file.get("revivalSpeedCutPercent").getAsDouble() == 15.0 && file.get("configVersion").getAsInt() == 6;
            // 다시 읽어도 같은 값 (서버를 다시 켠 것과 같다)
            EconomyConfig re = EconomyConfig.reload();
            boolean reread = re.deathLossMinPercent == 2.5 && re.revivalSicknessSeconds == 90 && re.revivalHealthCutPercent == 40.0 && re.revivalSpeedCutPercent == 15.0 && !re.revivalSickness;
            c = re;
            int bad1 = server.getCommands().performPrefixedCommand(src, "rtshop death loss 30 10");
            int bad2 = server.getCommands().performPrefixedCommand(src, "rtshop death strength 95 10");
            int bad3 = server.getCommands().performPrefixedCommand(src, "rtshop death time 5");
            boolean refused = bad1 == 0 && bad2 == 0 && bad3 == 0 && re.deathLossMinPercent == 2.5 && re.revivalHealthCutPercent == 40.0 && re.revivalSicknessSeconds == 90
                    && !DeathPenalty.setLoss(30, 10) && !DeathPenalty.setLoss(-1, 10);
            // 관리자만
            FakePlayer guest = Test386.fresh(level, "t39425_guest");
            int denied = server.getCommands().performPrefixedCommand(guest.createCommandSourceStack().withSuppressedOutput(), "rtshop death strength 10 10");
            SelfTest.check("3.94.25 DP-4 /rtshop death (operators only) shows the death penalty and changes it in the game — loss <min> <max>, check, sickness, time, strength — "
                            + "each change is live at once and written to economy.json (file version 6), a reload reads the same values, values out of range are refused",
                    a1 > 0 && a2 > 0 && a3 > 0 && a4 > 0 && a5 > 0 && show > 0 && set && saved && reread && refused && denied == 0 && re.revivalHealthCutPercent == 40.0,
                    "runs " + a1 + a2 + a3 + a4 + a5 + show + " set " + set + " saved " + saved + " reread " + reread + " refused " + refused + " (" + bad1 + bad2 + bad3 + ") denied " + denied);
        } finally {
            EconomyConfig now = EconomyConfig.get();
            now.deathLossMinPercent = keepMin;
            now.deathLossMaxPercent = keepMax;
            now.checkDeathLoss = keepCheck;
            now.revivalSickness = keepSick;
            now.revivalSicknessSeconds = keepSec;
            now.revivalHealthCutPercent = keepH;
            now.revivalSpeedCutPercent = keepS;
            now.save();
            p.removeAllEffects();
        }
    }

    // ------------------------------------------------------------------ JQ-2

    private static void sayLines() throws Exception {
        int say = 0, tips = 0, bare = 0, quests = 0;
        String mage4 = null;
        StringBuilder bad = new StringBuilder();
        try (java.io.InputStream in = com.rtshop.quest.QuestManager.class.getResourceAsStream("/rtshop_defaults/quests/job_quests.json")) {
            JsonObject root = JsonParser.parseString(new String(in.readAllBytes(), StandardCharsets.UTF_8)).getAsJsonObject();
            for (com.google.gson.JsonElement e : root.getAsJsonArray("quests")) {
                JsonObject o = e.getAsJsonObject();
                boolean had = false;
                if (o.get("id").getAsString().equals("job_mage_4")) mage4 = o.get("intro").getAsString();
                for (String f : new String[]{"intro", "progress"}) {
                    if (!o.has(f)) continue;
                    boolean tipSeen = false;
                    for (String line : o.get(f).getAsString().split("\n", -1)) {
                        java.util.regex.Matcher m = java.util.regex.Pattern.compile("^\\[([a-z0-9_.\\-]+)(:say)?]\\s*(.*)$").matcher(line);
                        if (!m.matches()) continue;
                        boolean operation = m.group(3).contains("{key:") || m.group(3).contains("클릭");
                        if (m.group(2) != null) {
                            say++;
                            had = true;
                            // 대사 줄에는 키 · 클릭이 없고, 조작 도움말보다 앞에 온다
                            if (operation || tipSeen) bad.append(o.get("id").getAsString()).append(':').append(f).append(' ');
                        } else {
                            tips++;
                            tipSeen = true;
                            if (!operation) {
                                bare++;
                                bad.append(o.get("id").getAsString()).append(':').append(f).append("(tip) ");
                            }
                        }
                    }
                }
                if (had) quests++;
            }
        }
        SelfTest.check("3.94.25 JQ-2 in the job quests every mod line without a key or a click is the master's own speech now ([mod:say], 16 quests), it comes before the operation tips, "
                        + "and the tips that stay ([mod]) all name a key or a click",
                quests == 16 && say == 40 && bare == 0 && tips > 0 && bad.length() == 0, "quests " + quests + " say " + say + " tips " + tips + " bare " + bare + " bad " + bad);
        // 영어 표에도 같은 줄 머리로
        String en = mage4 == null ? null : com.rtshop.story.StoryText.tl("en_us", mage4);
        SelfTest.check("3.94.25 JQ-2 the English job quest text keeps the same line heads (the speech line of the inscription table quest)",
                mage4 != null && mage4.contains("\n[irons_spellbooks:say] ") && en != null && en.contains("\n[irons_spellbooks:say] An inscription table"), en);
    }
}
