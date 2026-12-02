package com.rtshop.test;

import com.rtshop.economy.EconomyConfig;
import com.rtshop.rules.DeathPenalty;
import com.rtshop.shop.ShopData;
import com.rtshop.shop.ShopServer;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.entity.player.PlayerEvent;

import static com.rtshop.test.SelfTest.check;

/**
 * 3.88 자체 점검 (사용자 11-29 14:20: 데스 페널티 「다」 + 부활 회복약, 경제 A 가 · B 나 · C 가 · D, 물약 개편, 배경 음악).
 */
final class Test388 {
    private Test388() {
    }

    static void run(MinecraftServer server, ServerLevel level, FakePlayer a, FakePlayer b, int gx, int y, int gz) {
        SelfTest.section("3.88 (11-29 requests: death penalty and revival remedy, economy A-D, potions, dragon music, starter field)");
        step("death penalty", () -> deathPenalty(level));
        step("economy A-D", Test388::economy);
        step("potions", () -> potions(server, level));
        step("dragon music", () -> dragonMusic(level));
        step("starter field at the farmer quests", () -> starterQuest(server, level, a, gx, y, gz));
    }

    // ------------------------------------------------------------------ N-21 초보 농지는 농부 선행 퀘스트를 시작할 때 (사용자 11-29 15:50)

    private static void starterQuest(MinecraftServer server, ServerLevel level, FakePlayer a, int gx, int y, int gz) {
        com.rtshop.land.LandConfig lc = com.rtshop.land.LandConfig.get();
        String job = lc.starterPlotJob, group = lc.starterPlotGroup;
        String q1 = "job_" + job + "_1";
        String other = null;
        for (com.rtshop.job.JobConfig.JobDef d : com.rtshop.job.JobConfig.get().jobs.values()) {
            if (com.rtshop.job.JobConfig.LIFE.equals(d.slot) && !d.id.equals(job) && !d.hidden) {
                other = d.id;
                break;
            }
        }
        if (job.isEmpty() || group.isEmpty() || other == null || com.rtshop.quest.QuestManager.loaded().quests.get(q1) == null) {
            check("3.88 N-21 the starter field setting and the farmer quest line are there", false, job + " / " + group + " / " + other);
            return;
        }
        com.rtshop.land.LandData data = com.rtshop.land.LandData.get(server);
        boolean givenBefore = data.starterGiven(a.getUUID()), revokeBefore = lc.starterPlotReturnWhenJobLost;
        lc.starterPlotReturnWhenJobLost = true;
        com.rtshop.quest.QuestManager.reset(a);
        com.rtshop.job.Jobs.force(a, com.rtshop.job.JobConfig.LIFE, "");
        data.setStarterGiven(a.getUUID(), false);
        com.rtshop.land.LandData.Land plot = data.createPlot("시험 초보 농지 388", 0);
        plot.group = group;
        com.rtshop.land.LandData.Claim c = new com.rtshop.land.LandData.Claim();
        c.dim = com.rtshop.land.LandManager.dim(level);
        c.type = "plot";
        c.x0 = gx + 3001;
        c.z0 = gz + 3001;
        c.x1 = c.x0 + 7;
        c.z1 = c.z0 + 7;
        c.y0 = level.getMinBuildHeight();
        c.y1 = level.getMaxBuildHeight() - 1;
        data.addClaim(plot, c);
        try {
            boolean before = owned(data, a, group) == 0 && !com.rtshop.land.StarterPlots.eligible(a);
            boolean accepted = com.rtshop.quest.QuestManager.accept(a, q1, null);
            int afterAccept = owned(data, a, group);
            boolean notFarmerYet = !com.rtshop.job.Jobs.has(a, job);
            boolean eligible = com.rtshop.land.StarterPlots.eligible(a);
            check("3.88 N-21 a player gets the free starter field the moment they take the first farmer quest (not when they become a farmer at the end)",
                    before && accepted && afterAccept == 1 && notFarmerYet && eligible && data.starterGiven(a.getUUID()),
                    before + " " + accepted + " " + afterAccept + " " + notFarmerYet + " " + eligible);
            // 잠시 그만두기 · 다시 받기: 회수하지 않고, 두 번째 농지도 주지 않는다
            com.rtshop.quest.QuestManager.abandon(a, q1);
            com.rtshop.land.StarterPlots.check(a);
            int paused = owned(data, a, group);
            boolean again = com.rtshop.quest.QuestManager.accept(a, q1, null);
            int resumed = owned(data, a, group);
            check("3.88 N-21 pausing the farmer quests keeps the starter field, and taking them up again gives no second one",
                    paused == 1 && again && resumed == 1, paused + " " + again + " " + resumed);
            // 다른 생활 직업을 고르면 (농부의 길을 떠나면) 회수해 다음 초보에게 돌린다 — 한 사람당 한 번이라 다시 받지 못한다
            com.rtshop.job.Jobs.force(a, com.rtshop.job.JobConfig.LIFE, other);
            int otherJob = owned(data, a, group);
            boolean back = plot.forSale() || owned(data, a, group) == 0;
            com.rtshop.job.Jobs.force(a, com.rtshop.job.JobConfig.LIFE, "");
            int onceOnly = owned(data, a, group);
            check("3.88 N-21 taking another life job takes the starter field back for the next new farmer, and it is still one per player",
                    otherJob == 0 && back && onceOnly == 0 && com.rtshop.land.StarterPlots.eligible(a), otherJob + " " + back + " " + onceOnly + " (" + other + ")");
        } finally {
            com.rtshop.quest.QuestManager.reset(a);
            com.rtshop.job.Jobs.force(a, com.rtshop.job.JobConfig.LIFE, "");
            for (com.rtshop.land.LandData.Land l : new java.util.ArrayList<>(data.landsOf(a.getUUID()))) {
                if (l.plot && group.equals(l.group)) com.rtshop.land.PlotManager.resetToSale(data, l);
            }
            data.removeLand(plot);
            data.setStarterGiven(a.getUUID(), givenBefore);
            lc.starterPlotReturnWhenJobLost = revokeBefore;
        }
    }

    private static int owned(com.rtshop.land.LandData data, FakePlayer a, String group) {
        int n = 0;
        for (com.rtshop.land.LandData.Land l : data.landsOf(a.getUUID())) {
            if (l.plot && group.equals(l.group)) n++;
        }
        return n;
    }

    // ------------------------------------------------------------------ N-20 1장 엔더 드래곤 보스전 음악 (사용자 11-29 15:42)

    private static void dragonMusic(ServerLevel level) {
        com.rtshop.story.BossMusic.Config c = com.rtshop.story.BossMusic.fresh();
        String tracks = c.trackOf("minecraft:ender_dragon", 0) + "," + c.trackOf("minecraft:ender_dragon", 1) + "," + c.trackOf("minecraft:ender_dragon", 2)
                + "," + c.trackOf("minecraft:ender_dragon", 7) + "," + c.trackOf("minecraft:zombie", 1);
        net.minecraft.world.entity.monster.Zombie z = net.minecraft.world.entity.EntityType.ZOMBIE.create(level);
        StringBuilder ph = new StringBuilder();
        if (z != null) {
            float max = z.getMaxHealth();
            for (float f : new float[]{1.0F, 0.7F, 0.6F, 0.34F, 0.3F, 1.0F}) {
                z.setHealth(max * f);
                ph.append(com.rtshop.story.BossMusic.phaseOf(z, c.phaseHealth));
            }
            com.rtshop.story.BossMusic.forgetForTest(z);
            z.discard();
        }
        // 예전 boss_music.json (단계 곡이 없음): 기본 단계 곡(용)이 들어간다
        com.google.gson.JsonObject old = com.google.gson.JsonParser.parseString("{\"tracks\":{\"*\":\"boss\"}}").getAsJsonObject();
        com.rtshop.story.BossMusic.Config fromOld = com.rtshop.story.BossMusic.fromJsonForTest(old);
        // 고친 파일 (단계 곡을 바꿈)
        com.google.gson.JsonObject edited = com.google.gson.JsonParser.parseString(
                "{\"phases\":{\"minecraft:ender_dragon\":[\"a\",\"b\"]},\"phaseHealth\":[0.25,0.5],\"dragonRange\":999}").getAsJsonObject();
        com.rtshop.story.BossMusic.Config fromEdited = com.rtshop.story.BossMusic.fromJsonForTest(edited);
        // Ender Dragon Plus 가 있으면(모드팩): 강화된 용의 단계를 읽을 수 있다 (만든 용은 세계에 넣지 않는다)
        if (net.minecraftforge.fml.ModList.get().isLoaded("enderdragonplus")) {
            net.minecraft.world.entity.boss.enderdragon.EnderDragon dragon = net.minecraft.world.entity.EntityType.ENDER_DRAGON.create(level);
            int st = dragon == null ? -9 : com.rtshop.story.BossMusic.edpStage(dragon);
            check("3.88 N-20 with Ender Dragon Plus the music follows that mod's own dragon stages (read without an error: -1 = not an enhanced dragon, 0 = stage one)",
                    st == -1 || st == 0, String.valueOf(st));
            if (dragon != null) dragon.discard();
        }
        check("3.88 N-20 the chapter 1 Ender Dragon fight has a track per phase (1 The Dragon's Sorrow, 2 The Ancient Unleashed, 3 A Star Without a Name) by the dragon's health "
                        + "(2/3 and 1/3), never going back a phase when crystals heal it; an older boss_music.json gets these phases, an edited one keeps its own",
                tracks.equals("dragon_1,dragon_2,dragon_3,dragon_3,boss") && ph.toString().equals("001122")
                        && fromOld.phases.get("minecraft:ender_dragon") != null && fromOld.phases.get("minecraft:ender_dragon").size() == 3
                        && fromEdited.trackOf("minecraft:ender_dragon", 2).equals("b") && fromEdited.phaseHealth.get(0) == 0.5 && fromEdited.dragonRange == 256
                        && c.dragonRange == 160,
                tracks + " phases " + ph + " old " + fromOld.phases + " edited " + fromEdited.phases + " " + fromEdited.phaseHealth + " " + fromEdited.dragonRange);
    }

    // ------------------------------------------------------------------ N-13 ~ N-16 물약 개편

    private static void potions(MinecraftServer server, ServerLevel level) {
        // 육수 냄비에서 뜬 물약: 요리사(또는 퀘스트)면 그대로, 아니면 이상한 물약
        FakePlayer cook = Test386.fresh(level, "t388_brewer"), other = Test386.fresh(level, "t388_passerby"), quester = Test386.fresh(level, "t388_learner");
        com.rtshop.job.JobData.get(server).clear(other.getUUID());
        com.rtshop.job.JobData.get(server).clear(quester.getUUID());
        com.rtshop.job.JobData.get(server).of(cook.getUUID()).set(com.rtshop.job.JobConfig.LIFE, "cook", 0);
        com.rtshop.quest.QuestDef q = Test387.install("{\"id\":\"t388_brew\",\"title\":\"t\",\"giver\":\"quest_guide\",\"objectives\":[{\"type\":\"CRAFT\",\"target\":\"rtshop:cook_potion_swift\"}]}");
        try {
            com.rtshop.quest.QuestManager.accept(quester, q.id, null);
            int spoiled0 = com.rtshop.job.PotionBrew.spoiledForTest;
            String[] got = new String[3];
            FakePlayer[] who = {cook, other, quester};
            for (int i = 0; i < 3; i++) {
                FakePlayer p = who[i];
                p.getInventory().clearContent();
                java.util.Map<net.minecraft.world.item.Item, Integer> before = com.rtshop.job.PotionBrew.counts(p);
                p.getInventory().add(new ItemStack(com.rtshop.job.CookPotions.SWIFT_NOW.get()));
                com.rtshop.job.PotionBrew.brewed(p, before, com.rtshop.job.PotionBrew.counts(p));
                int tonic = Test386.count(p, st -> st.is(com.rtshop.job.CookPotions.SWIFT_NOW.get()));
                int awkward = Test386.count(p, st -> st.is(Items.POTION)
                        && net.minecraft.world.item.alchemy.PotionUtils.getPotion(st) == net.minecraft.world.item.alchemy.Potions.AWKWARD);
                got[i] = tonic + "/" + awkward;
            }
            boolean questCounted = com.rtshop.quest.QuestManager.objectivesDone(quester, q.id);
            check("3.88 N-13 a tonic scooped from the stockpot stays a tonic for a cook (or someone whose cook quest asks for it, which counts it); anyone else gets an Awkward Potion",
                    got[0].equals("1/0") && got[1].equals("0/1") && got[2].equals("1/0") && com.rtshop.job.PotionBrew.spoiledForTest == spoiled0 + 1 && questCounted,
                    java.util.Arrays.toString(got) + " quest=" + questCounted);
        } finally {
            com.rtshop.quest.QuestManager.loaded().quests.remove(q.id);
            com.rtshop.quest.QuestManager.reset(quester);
            com.rtshop.job.JobData.get(server).clear(cook.getUUID());
        }
        // 육수 냄비 블록 알아보기 (KC 가 있을 때)
        if (net.minecraftforge.fml.ModList.get().isLoaded("kaleidoscope_cookery")) {
            net.minecraft.world.level.block.Block pot = net.minecraftforge.registries.ForgeRegistries.BLOCKS.getValue(new net.minecraft.resources.ResourceLocation("kaleidoscope_cookery", "stockpot"));
            check("3.88 N-13 Kaleidoscope Cookery's stockpot is the block the tonics are brewed in", pot != null && pot != net.minecraft.world.level.block.Blocks.AIR
                    && com.rtshop.job.PotionBrew.brewBlock(pot.defaultBlockState()) && !com.rtshop.job.PotionBrew.brewBlock(net.minecraft.world.level.block.Blocks.FURNACE.defaultBlockState()),
                    String.valueOf(pot));
        }
        // 식품 상인의 물약 구분에 여덟 가지, 값은 재료비로 (수 배 이상)
        com.rtshop.shop.ShopData food = ShopServer.shops().get("food");
        StringBuilder sb = new StringBuilder();
        int n = 0;
        double minSell = Double.MAX_VALUE;
        if (food != null) for (com.rtshop.shop.ShopData.Entry e : food.entries) {
            if (!com.rtshop.job.CookPotions.is(e.stack)) continue;
            n++;
            minSell = Math.min(minSell, e.sellUnit);
            sb.append(com.rtshop.shop.ShopLoader.itemId(e.stack).replace("rtshop:cook_potion_", "")).append('=').append(Math.round(e.sellUnit)).append(' ');
        }
        check("3.88 N-13 · N-15 the food merchant's Tonics section has all eight, each bought back for a few hundred G or more (was 40–300 G)", n == 8 && minSell >= 250, sb.toString());
    }

    static void step(String name, Test386.Body body) {
        try {
            body.run();
        } catch (Throwable t) {
            check("3.88 " + name + " ran without an error", false, t.toString());
            com.rtshop.RtShop.LOGGER.error("[rtshop-selftest] 3.88 {} crashed", name, t);
        }
    }

    // ------------------------------------------------------------------ 경제 A 가 · B 나 · C 가 · D (사용자 11-29 14:20)

    private static void economy() {
        com.rtshop.shop.PricingConfig pc = com.rtshop.shop.PricingConfig.get();
        // A 가: 사는 값보다 직접 손질하는 값이 싸면 그 값으로 (가짜 조리법 셋: 밀 → 반죽, 반죽 2 + 달걀 → 파이)
        com.rtshop.shop.RecipeSolver.Env env = new com.rtshop.shop.RecipeSolver.Env() {
            public java.util.Collection<String> tagItems(String tag) {
                return java.util.List.of();
            }

            public String remainder(String item) {
                return null;
            }

            public boolean exists(String item) {
                return true;
            }

            public double estimate(String item) {
                return 1;
            }
        };
        com.rtshop.shop.RecipeSolver.Recipe dough = recipe("t388:dough_r", "minecraft:crafting_shapeless", "t388:dough", 1, "t388:wheat", 1);
        com.rtshop.shop.RecipeSolver.Recipe pie = recipe("t388:pie_r", "kaleidoscope_cookery:pot", "t388:pie", 1, "t388:dough", 2, "t388:egg", 1);
        java.util.Map<String, Double> sup = new java.util.HashMap<>(java.util.Map.of("t388:wheat", 10.0, "t388:egg", 5.0, "t388:dough", 60.0));
        com.rtshop.shop.RecipeSolver.Config cfg = new com.rtshop.shop.RecipeSolver.Config();
        java.util.Map<String, Double> shop = com.rtshop.shop.RecipeSolver.purchaseCosts(sup, java.util.List.of(dough, pie), env, cfg);
        java.util.Map<String, Double> real = com.rtshop.shop.RecipeSolver.purchaseCostsMin(sup, java.util.List.of(dough, pie), env, cfg,
                id -> !id.equals("t388:wheat") && !id.equals("t388:egg"));
        check("3.88 economy A: a dish is costed with prepared ingredients at what it costs to prepare them yourself, when that is cheaper than buying them (dough 60 → 10, pie 125 → 25)",
                pc.trueIntermediateCost && Math.abs(shop.get("t388:dough") - 60) < 1e-6 && Math.abs(shop.get("t388:pie") - 125) < 1e-6
                        && Math.abs(real.get("t388:dough") - 10) < 1e-6 && Math.abs(real.get("t388:pie") - 25) < 1e-6 && Math.abs(real.get("t388:wheat") - 10) < 1e-6,
                "shop " + shop + " / real " + real);
        // B 나: 요리사 보너스는 한 개에 50 G 까지
        double was = pc.dishBonusCap;
        double b1 = com.rtshop.shop.ShopServer.dishBonus(100, 0.2), b2 = com.rtshop.shop.ShopServer.dishBonus(1000, 0.2);
        pc.dishBonusCap = -1;
        double b3 = com.rtshop.shop.ShopServer.dishBonus(1000, 0.2);
        pc.dishBonusCap = was;
        check("3.88 economy B: the cook's bonus on hand-cooked dishes has a cap an item (3.94.7 CK-5: 50 → 100 G; at 20%: 100 G dish +20 G, 1,000 G dish +100 G; a negative dishBonusCap removes the cap)",
                Math.abs(was - 100) < 1e-9 && Math.abs(b1 - 20) < 1e-9 && Math.abs(b2 - 100) < 1e-9 && Math.abs(b3 - 200) < 1e-9, b1 + " " + b2 + " " + b3);
        // C 가: 조합대로 바로 만드는 음식은 재료비 그대로 (마진 · 요리사 보너스 · 식당 덧값 없음)
        com.rtshop.shop.ShopLoader.Loaded L = ShopServer.loaded();
        com.rtshop.shop.ShopLoader.Price carrot = L.prices.get("minecraft:golden_carrot"), bread = L.prices.get("minecraft:bread");
        com.rtshop.shop.Restaurant.Config rc = com.rtshop.shop.Restaurant.config();
        StringBuilder why = new StringBuilder();
        boolean ok = pc.instantAtCost;
        for (com.rtshop.shop.ShopLoader.Price p : new com.rtshop.shop.ShopLoader.Price[]{carrot, bread}) {
            if (p == null || !p.sellableSomewhere) continue;
            String id = com.rtshop.shop.ShopLoader.itemId(p.stack);
            boolean baked = L.bakeCapped.contains(id);
            why.append(id).append(" instant=").append(p.instant).append(" sell=").append(p.sellUnit).append(" need=").append(p.purchaseNeed)
                    .append(" hand=").append(com.rtshop.shop.ShopLoader.handCooked(L, p.stack)).append(" baked=").append(baked).append(" | ");
            if (baked) continue;   // 반죽을 구울 수 있으면(요리 모드) 3.87 의 굽기 상한이 정한다
            com.rtshop.shop.ShopLoader.Price wheat = L.prices.get("minecraft:wheat");
            if (p == bread && !p.instant && wheat != null && p.purchaseNeed > 0 && p.purchaseNeed + 1e-6 < 3 * wheat.price) continue;   // 반죽 길이 더 싸면 조합대 빵이 아니다 (경제 A)
            // 3.94.7 (GA-5): 조합대 음식은 재료를 그냥 판 값까지 — 재료를 사는 값(purchaseNeed) 이하
            ok &= p.instant && !com.rtshop.shop.ShopLoader.handCooked(L, p.stack) && p.sellUnit <= p.purchaseNeed + 0.01
                    && Math.abs(com.rtshop.shop.Restaurant.bonusFor(L, p.stack, rc) - 1.0) < 1e-9;
        }
        check("3.88 economy C: food crafted straight at a table (golden carrot, bread from 3 wheat) is bought back at no more than its ingredient cost (3.94.7 GA-5: what the ingredients sell for) — no hand-made margin, no cook bonus, no restaurant extra",
                ok && (carrot != null || bread != null), why.toString());
        // D: KC 양갈비 · 소 내장 · 고기 조각 구이 — 같은 값이면 굽기 길이 잡혀 굽기 상한 (KC 가 있을 때만)
        if (net.minecraftforge.fml.ModList.get().isLoaded("kaleidoscope_cookery")) {
            java.util.Map<String, com.rtshop.shop.ShopLoader.BuyRoute> routes = com.rtshop.shop.ShopLoader.buyRoutes(L);
            StringBuilder d = new StringBuilder();
            boolean dOk = true;
            for (String id : java.util.List.of("kaleidoscope_cookery:cooked_lamb_chops", "kaleidoscope_cookery:cooked_cow_offal", "kaleidoscope_cookery:cooked_cut_small_meats")) {
                com.rtshop.shop.ShopLoader.Price p = L.prices.get(id);
                com.rtshop.shop.ShopLoader.BuyRoute r = routes.get(id);
                if (p == null || r == null) continue;
                boolean bake = r.type().equals("minecraft:campfire_cooking") || r.type().equals("minecraft:smelting") || r.type().equals("minecraft:smoking");
                dOk &= bake && p.sellUnit <= r.cost() * (1 + pc.bakeMargin) + 0.01;
                d.append(id.substring(id.indexOf(':') + 1)).append(' ').append(Math.round(p.sellUnit * 100) / 100.0).append('/').append(Math.round(r.cost() * 100) / 100.0)
                        .append(' ').append(r.type()).append(" | ");
            }
            check("3.88 economy D: Kaleidoscope's grilled lamb chops, cow offal and small meats are bought back for at most their cheapest grilling route +10% (they were 59 G against a 26.67 G cost)",
                    dOk && d.length() > 0, d.toString());
            // A 가 (모드팩): KC 미트볼 구이 — 날 미트볼의 식당 값(176)이 아니라 직접 빚는 값으로
            com.rtshop.shop.ShopLoader.Price meat = L.prices.get("kaleidoscope_cookery:cooked_meatball");
            if (meat != null) {
                // 3.94.7 (CK-5 보통 재료 기준): 날 미트볼을 보통 고기(상점의 생고기)로 빚는 값이라 예전(손질한 고기 조각)보다 오른다 — 메뉴 값(176) 기준(약 194)보다는 낮게
                check("3.88 economy A: Kaleidoscope's cooked meatball is priced from making the raw meatball yourself (was 176 G from the raw meatball's menu price)",
                        meat.sellUnit < 150, meat.sellUnit + " basis " + meat.basis);
            }
        }
    }

    private static com.rtshop.shop.RecipeSolver.Recipe recipe(String id, String type, String out, double n, Object... ings) {
        com.rtshop.shop.RecipeSolver.Recipe r = new com.rtshop.shop.RecipeSolver.Recipe();
        r.id = id;
        r.type = type;
        r.outputs.add(new com.rtshop.shop.RecipeSolver.Out(out, n));
        for (int i = 0; i + 1 < ings.length; i += 2) {
            com.rtshop.shop.RecipeSolver.Ing g = new com.rtshop.shop.RecipeSolver.Ing();
            g.alts.add((String) ings[i]);
            g.count = ((Number) ings[i + 1]).doubleValue();
            r.ingredients.add(g);
        }
        return r;
    }

    // ------------------------------------------------------------------ N-17 데스 페널티 「다」

    private static void deathPenalty(ServerLevel level) {
        FakePlayer p = Test386.fresh(level, "t388_dead");
        p.removeAllEffects();
        p.setHealth(p.getMaxHealth());
        double hp0 = p.getMaxHealth(), sp0 = p.getAttributeValue(Attributes.MOVEMENT_SPEED);
        // 쓰러질 때 적어 둔 표시가 있으면, 다시 일어날 때 후유증 (엔드에서 돌아오는 것은 죽음이 아니다)
        CompoundTag keep = p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        keep.putBoolean("rtshopReviveSick", true);
        p.getPersistentData().put(Player.PERSISTED_NBT_TAG, keep);
        DeathPenalty.onRespawn(new PlayerEvent.PlayerRespawnEvent(p, true));
        boolean endSkip = !p.hasEffect(DeathPenalty.SICKNESS.get());
        DeathPenalty.onRespawn(new PlayerEvent.PlayerRespawnEvent(p, false));
        MobEffectInstance in = p.getEffect(DeathPenalty.SICKNESS.get());
        double hp1 = p.getMaxHealth(), sp1 = p.getAttributeValue(Attributes.MOVEMENT_SPEED);
        boolean flagGone = !p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).getBoolean("rtshopReviveSick");
        check("3.88 N-17 after falling you rise with 5 minutes of Revival Sickness: max health −30%, speed −20%, health no higher than the new max (not when coming back from the End)",
                endSkip && in != null && in.getDuration() == 300 * 20 && Math.abs(hp1 - hp0 * 0.7) < 1e-6 && Math.abs(sp1 - sp0 * 0.8) < 1e-6
                        && p.getHealth() <= hp1 + 1e-6 && flagGone && EconomyConfig.get().revivalSickness && EconomyConfig.get().revivalSicknessSeconds == 300,
                "endSkip=" + endSkip + " effect=" + in + " hp " + hp0 + "→" + hp1 + " (" + p.getHealth() + ") speed " + sp0 + "→" + sp1 + " flagGone=" + flagGone);
        // 우유로는 낫지 않는다
        boolean milkProof = in != null && in.getCurativeItems().isEmpty();
        // 부활 회복약: 마시면 낫고 빈 병이 남는다
        ItemStack rem = new ItemStack(DeathPenalty.REMEDY.get(), 2);
        int bottles0 = Test386.count(p, s -> s.is(Items.GLASS_BOTTLE));
        rem.getItem().finishUsingItem(rem, level, p);
        boolean cured = !p.hasEffect(DeathPenalty.SICKNESS.get()) && Math.abs(p.getMaxHealth() - hp0) < 1e-6
                && Math.abs(p.getAttributeValue(Attributes.MOVEMENT_SPEED) - sp0) < 1e-6 && rem.getCount() == 1
                && Test386.count(p, s -> s.is(Items.GLASS_BOTTLE)) == bottles0 + 1;
        // 후유증이 없으면 마셔지지 않는다
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(DeathPenalty.REMEDY.get()));
        InteractionResult res = DeathPenalty.REMEDY.get().use(level, p, InteractionHand.MAIN_HAND).getResult();
        p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        // 설정으로 끈다
        EconomyConfig c = EconomyConfig.get();
        boolean counts = DeathPenalty.counts(p);
        c.revivalSickness = false;
        boolean off = !DeathPenalty.counts(p);
        c.revivalSickness = true;
        check("3.88 N-17 milk does not cure it; the Revival Remedy does (leaving an empty bottle) and cannot be drunk without the sickness; economy.json can turn the penalty off",
                milkProof && cured && res == InteractionResult.FAIL && counts && off,
                "milk=" + milkProof + " cured=" + cured + " use=" + res + " counts=" + counts + " off=" + off);
        // 잡화점: 5,000 G, 되사지 않음
        ShopData general = ShopServer.shops().get("general");
        long price = -1;
        boolean sellable = true;
        if (general != null) for (ShopData.Entry e : general.entries) {
            if (e.stack.is(DeathPenalty.REMEDY.get())) {
                price = e.price;
                sellable = e.sellable;
            }
        }
        check("3.88 N-17 the general store sells the Revival Remedy for 5,000 G (the same as the home ticket and castle pass) and does not buy it back",
                price == 5000 && !sellable, price + " sellable=" + sellable);
    }
}
