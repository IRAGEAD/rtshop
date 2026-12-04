package com.rtshop.test;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.rtshop.compat.EfNanGuard;
import com.rtshop.rules.MobRules;
import com.rtshop.rules.RecipeRules;
import com.rtshop.shop.ShopServer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.entity.living.LivingDropsEvent;
import net.minecraftforge.fml.ModList;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 3.94.14 자체 점검 — CR-1 (사용자 12-04 23:21 멈춤 기록):
 * ① 상점 저장 · /rtshop reload 가 조합법을 접속한 모든 게임에 두 번 다시 보내 (PlayerList.reloadResources ×2) 모든 게임이 JEI 를 두 번 처음부터 다시 켰다
 *    (11~15초 멈춤 5번) → 조합법이 실제로 바뀐 때만, 한 번만 보낸다.
 * ② Epic Fight 의 애니메이션 시간 찾기(이진 찾기 while)가 시간이 NaN 이면 끝나지 않아 게임이 영원히 멈췄다 (23:18) → 믹스인으로 NaN · 무한을 0 으로.
 * WS-1 (12-05 00:37 "위더 스켈레톤 처치 시 위더 스켈레톤 머리의 드랍률을 10%정도로 올려줘"): 플레이어가 잡으면 10% (+약탈 한 단계마다 1%).
 */
final class Test39414 {
    private Test39414() {
    }

    static void run(MinecraftServer server, ServerLevel level, FakePlayer a) {
        SelfTest.section("3.94.14 (12-04 23:21 CR-1: shop reloads resend the recipes only when they changed, and once; Epic Fight's NaN animation time no longer loops forever)");
        Test389.step("recipe comparison", () -> compare(server));
        Test389.step("shop reload sends recipes only on change", () -> reloads(server));
        Test389.step("Epic Fight NaN time guard", Test39414::efNan);
        SelfTest.section("3.94.14 (12-05 00:37 WS-1: a wither skeleton killed by a player drops its skull 10% of the time, +1% per Looting level)");
        Test389.step("wither skeleton skull", () -> witherSkull(level, a));
    }

    // ------------------------------------------------------------------ WS-1 위더 스켈레톤 머리

    private static List<ItemEntity> drops(ServerLevel level, boolean skull) {
        List<ItemEntity> d = new ArrayList<>();
        d.add(new ItemEntity(level, 0, 100, 0, new ItemStack(Items.BONE)));
        if (skull) d.add(new ItemEntity(level, 0, 100, 0, new ItemStack(Items.WITHER_SKELETON_SKULL)));
        return d;
    }

    private static long skulls(List<ItemEntity> d) {
        return d.stream().filter(x -> x.getItem().is(Items.WITHER_SKELETON_SKULL)).count();
    }

    private static void witherSkull(ServerLevel level, FakePlayer a) {
        MobRules.Config c = MobRules.get();
        double keepChance = c.witherSkullChance, keepLooting = c.witherSkullLooting;
        double keepRoll = MobRules.skullRollForTest;
        Mob ws = EntityType.WITHER_SKELETON.create(level), sk = EntityType.SKELETON.create(level);
        try {
            c.witherSkullChance = 0.10;
            c.witherSkullLooting = 0.01;
            // 모두 합쳐 10% (+1%/약탈): 바닐라 2.5% + 떨어지지 않았을 때 7.69%
            StringBuilder sum = new StringBuilder();
            boolean mathOk = true;
            for (int L = 0; L <= 3; L++) {
                double v = MobRules.VANILLA_SKULL + MobRules.VANILLA_SKULL_LOOTING * L, t = 0.10 + 0.01 * L;
                double p = MobRules.witherSkullExtra(t, v), total = v + (1 - v) * p;
                mathOk &= Math.abs(total - t) < 1e-9;
                sum.append(String.format(Locale.ROOT, "L%d %.4f→%.4f ", L, p, total));
            }
            SelfTest.check("3.94.14 WS-1 the extra roll tops the vanilla 2.5% (+1%/Looting) up to exactly 10% (+1%/Looting) in all (Looting 0–3)", mathOk, sum.toString().trim());

            DamageSource byPlayer = level.damageSources().playerAttack(a);
            MobRules.skullRollForTest = 0.0;
            List<ItemEntity> d1 = drops(level, false);
            MobRules.onDrops(new LivingDropsEvent(ws, byPlayer, d1, 0, true));
            List<ItemEntity> d2 = drops(level, true);
            MobRules.onDrops(new LivingDropsEvent(ws, byPlayer, d2, 0, true));
            List<ItemEntity> d3 = drops(level, false);
            MobRules.onDrops(new LivingDropsEvent(ws, level.damageSources().generic(), d3, 0, false));
            List<ItemEntity> d4 = drops(level, false);
            MobRules.onDrops(new LivingDropsEvent(sk, byPlayer, d4, 0, true));
            MobRules.skullRollForTest = 0.5;
            List<ItemEntity> d5 = drops(level, false);
            MobRules.onDrops(new LivingDropsEvent(ws, byPlayer, d5, 0, true));
            SelfTest.check("3.94.14 WS-1 a won roll adds one skull to a player's wither skeleton kill; none when vanilla already dropped one, when no player hit it, "
                            + "for an ordinary skeleton, or when the roll is lost",
                    skulls(d1) == 1 && skulls(d2) == 1 && skulls(d3) == 0 && skulls(d4) == 0 && skulls(d5) == 0,
                    skulls(d1) + " " + skulls(d2) + " " + skulls(d3) + " " + skulls(d4) + " " + skulls(d5));

            // 굴림 4만 번 (씨앗을 정해 늘 같게): 바닐라를 흉내 내 2.5% 에 머리를 먼저 넣고, 그다음 RT Shop 이 굴린다 → 모두 합쳐 약 10%
            java.util.Random rnd = new java.util.Random(39414);
            ItemEntity vanillaSkull = new ItemEntity(level, 0, 100, 0, new ItemStack(Items.WITHER_SKELETON_SKULL));
            int n = 40000, got = 0, gotL3 = 0;
            for (int i = 0; i < n; i++) {
                List<ItemEntity> d = new ArrayList<>();
                if (rnd.nextDouble() < MobRules.VANILLA_SKULL) d.add(vanillaSkull);
                MobRules.skullRollForTest = rnd.nextDouble();
                MobRules.witherSkull(new LivingDropsEvent(ws, byPlayer, d, 0, true));
                if (skulls(d) > 0) got++;
                List<ItemEntity> e = new ArrayList<>();
                if (rnd.nextDouble() < MobRules.VANILLA_SKULL + 3 * MobRules.VANILLA_SKULL_LOOTING) e.add(vanillaSkull);
                MobRules.skullRollForTest = rnd.nextDouble();
                MobRules.witherSkull(new LivingDropsEvent(ws, byPlayer, e, 3, true));
                if (skulls(e) > 0) gotL3++;
            }
            double rate = got / (double) n, rateL3 = gotL3 / (double) n;
            SelfTest.check("3.94.14 WS-1 over 40,000 simulated player kills the skull drops about 10% of the time (Looting III about 13%)",
                    Math.abs(rate - 0.10) < 0.007 && Math.abs(rateL3 - 0.13) < 0.008,
                    String.format(Locale.ROOT, "%.2f%% · Looting III %.2f%%", rate * 100, rateL3 * 100));

            c.witherSkullChance = MobRules.VANILLA_SKULL;
            MobRules.skullRollForTest = 0.0;
            List<ItemEntity> d6 = drops(level, false);
            MobRules.onDrops(new LivingDropsEvent(ws, byPlayer, d6, 0, true));
            SelfTest.check("3.94.14 WS-1 witherSkullChance 0.025 (vanilla) adds nothing", skulls(d6) == 0, skulls(d6));
            JsonObject j = new MobRules.Config().toJson().getAsJsonObject("drops");
            SelfTest.check("3.94.14 WS-1 mob_rules.json has drops.witherSkullChance 0.1 and witherSkullLooting 0.01 by default",
                    j.has("witherSkullChance") && Math.abs(j.get("witherSkullChance").getAsDouble() - 0.10) < 1e-9
                            && Math.abs(j.get("witherSkullLooting").getAsDouble() - 0.01) < 1e-9, j);
        } finally {
            c.witherSkullChance = keepChance;
            c.witherSkullLooting = keepLooting;
            MobRules.skullRollForTest = keepRoll;
            if (ws != null) ws.discard();
            if (sk != null) sk.discard();
        }
    }

    private static final String BREAD = "{\"type\":\"minecraft:crafting_shaped\",\"pattern\":[\"DDD\",\" S \"],"
            + "\"key\":{\"D\":{\"item\":\"minecraft:dirt\"},\"S\":{\"item\":\"minecraft:stick\"}},\"result\":{\"item\":\"minecraft:bread\",\"count\":%d}}";

    private static RecipeRules.Rules copy() {
        return RecipeRules.Rules.fromJson(RecipeRules.get().toJson());
    }

    /** 같은 규칙을 다시 걸면 "그대로", 직접 만든 조합법은 새 객체라도 내용이 같으면 그대로, 내용 · 개수가 바뀌면 다름. */
    private static void compare(MinecraftServer server) throws Exception {
        RecipeRules.Rules keep = copy();
        ResourceLocation target = present(server);
        try {
            RecipeRules.apply(server, RecipeRules.get());   // 앞선 시험들이 남긴 상태를 한 번 맞춘다
            Map<ResourceLocation, Recipe<?>> before = RecipeRules.snapshot(server);
            RecipeRules.apply(server, RecipeRules.get());
            String same = RecipeRules.difference(before, RecipeRules.snapshot(server));

            RecipeRules.Rules r = copy();
            r.custom.put("rtshop:test39414/bread", JsonParser.parseString(String.format(BREAD, 3)).getAsJsonObject());
            RecipeRules.apply(server, r);
            Map<ResourceLocation, Recipe<?>> a = RecipeRules.snapshot(server);
            RecipeRules.apply(server, r);
            Map<ResourceLocation, Recipe<?>> b = RecipeRules.snapshot(server);
            Recipe<?> ra = a.get(new ResourceLocation("rtshop:test39414/bread")), rb = b.get(new ResourceLocation("rtshop:test39414/bread"));
            String customSame = RecipeRules.difference(a, b);

            RecipeRules.Rules r4 = copy();
            r4.custom.put("rtshop:test39414/bread", JsonParser.parseString(String.format(BREAD, 4)).getAsJsonObject());
            RecipeRules.apply(server, r4);
            String customChanged = RecipeRules.difference(b, RecipeRules.snapshot(server));

            RecipeRules.Rules off = copy();
            off.disabled.add(target.toString());
            RecipeRules.apply(server, off);
            String blocked = RecipeRules.difference(before, RecipeRules.snapshot(server));

            RecipeRules.apply(server, keep);
            String back = RecipeRules.difference(before, RecipeRules.snapshot(server));

            SelfTest.check("3.94.14 CR-1 applying the same recipe rules again changes nothing the players would receive (so nothing is sent)", same == null, same);
            SelfTest.check("3.94.14 CR-1 a hand-made recipe built again (a new object each time) counts as the same when its content is the same",
                    ra != null && rb != null && ra != rb && customSame == null, (ra != null && rb != null && ra != rb) + " " + customSame);
            SelfTest.check("3.94.14 CR-1 changing a hand-made recipe (bread ×3 → ×4) or blocking one (" + target + ") counts as a change",
                    customChanged != null && customChanged.contains("test39414/bread") && blocked != null,
                    customChanged + " · " + blocked);
            SelfTest.check("3.94.14 CR-1 putting the rules back gives exactly the recipes from before", back == null, back);
        } finally {
            RecipeRules.apply(server, keep);
        }
    }

    /** 지금 서버에 있는 조합법 하나 (막아 볼 것): TNT, 없으면 제작대 · 막대기. */
    private static ResourceLocation present(MinecraftServer server) {
        for (String id : new String[]{"minecraft:tnt", "minecraft:crafting_table", "minecraft:stick", "minecraft:torch"}) {
            ResourceLocation rl = new ResourceLocation(id);
            if (server.getRecipeManager().byKey(rl).isPresent()) return rl;
        }
        return server.getRecipeManager().getRecipes().iterator().next().getId();
    }

    private static int[] counts() {
        return new int[]{RecipeRules.syncSkipped, RecipeRules.syncChanged, RecipeRules.syncSent};
    }

    /** ShopServer.reload: 조합법이 그대로면 보내지 않음(한 번 판단), 바뀌면 한 번. */
    private static void reloads(MinecraftServer server) throws Exception {
        RecipeRules.Rules keep = copy();
        ResourceLocation target = present(server);
        try {
            ShopServer.reload(server);   // 앞선 시험들이 남긴 상태를 한 번 맞춘다
            int[] c0 = counts();
            ShopServer.reload(server);
            int[] c1 = counts();
            String why1 = RecipeRules.lastSyncReason;
            SelfTest.check("3.94.14 CR-1 reloading the shops (shop editor save · /rtshop reload) with no recipe change decides once and sends nothing "
                            + "(before: the recipes went to every player twice, and each game restarted JEI twice — 11–15 s frozen)",
                    c1[0] - c0[0] == 1 && c1[1] - c0[1] == 0, "skipped " + (c1[0] - c0[0]) + " changed " + (c1[1] - c0[1]) + " · " + why1);

            RecipeRules.Rules off = copy();
            off.disabled.add(target.toString());
            RecipeRules.save(off);
            ShopServer.reload(server);
            int[] c2 = counts();
            String why2 = RecipeRules.lastSyncReason;
            boolean gone = server.getRecipeManager().byKey(target).isEmpty();
            SelfTest.check("3.94.14 CR-1 when the recipe rules did change (" + target + " blocked), the shops' reload counts one change (sent once to the players online)",
                    c2[1] - c1[1] == 1 && c2[0] - c1[0] == 0 && gone, "changed " + (c2[1] - c1[1]) + " skipped " + (c2[0] - c1[0]) + " gone " + gone + " · " + why2);
        } finally {
            RecipeRules.save(keep);
            ShopServer.reload(server);
        }
        SelfTest.check("3.94.14 CR-1 after putting the recipe rules back, " + target + " can be made again", server.getRecipeManager().byKey(target).isPresent());
    }

    /** Epic Fight 가 있으면: 시간 NaN 으로 두 찾기를 부르면 곧바로 돌아온다 (전에는 끝나지 않는 반복). */
    private static void efNan() throws Exception {
        if (!ModList.get().isLoaded("epicfight")) {
            SelfTest.info("3.94.14 Epic Fight is not in this test pack — its NaN guard is checked in the full pack");
            return;
        }
        Class<?> clipC = Class.forName("yesman.epicfight.api.animation.AnimationClip");
        var ctor = clipC.getDeclaredConstructor();
        ctor.setAccessible(true);
        Object clip = ctor.newInstance();
        java.lang.reflect.Field baked = clipC.getDeclaredField("bakedTimes");
        baked.setAccessible(true);
        baked.set(clip, new float[]{0.0F, 0.25F, 0.5F, 0.75F, 1.0F});
        java.lang.reflect.Method pose = clipC.getDeclaredMethod("getPoseInTime", float.class);
        pose.setAccessible(true);
        int before = EfNanGuard.fixed;
        String clipRes = within(() -> pose.invoke(clip, Float.NaN), "rtshop-test-ef-clip");
        int afterClip = EfNanGuard.fixed;

        String sheetRes;
        try {
            Class<?> kf = Class.forName("yesman.epicfight.api.animation.Keyframe");
            Class<?> jt = Class.forName("yesman.epicfight.api.animation.JointTransform");
            Object empty = jt.getMethod("empty").invoke(null);
            var kc = kf.getConstructor(float.class, jt);
            List<Object> keys = new ArrayList<>();
            for (float f : new float[]{0.0F, 0.25F, 0.5F, 0.75F, 1.0F}) keys.add(kc.newInstance(f, empty));
            Class<?> ts = Class.forName("yesman.epicfight.api.animation.TransformSheet");
            Object sheet = ts.getConstructor(List.class).newInstance(keys);
            java.lang.reflect.Method info = ts.getDeclaredMethod("getInterpolationInfo", float.class);
            info.setAccessible(true);
            sheetRes = within(() -> info.invoke(sheet, Float.NaN), "rtshop-test-ef-sheet");
        } catch (Throwable t) {
            sheetRes = "could not build a TransformSheet: " + t;
        }
        SelfTest.check("3.94.14 CR-1 Epic Fight's AnimationClip.getPoseInTime with a NaN time returns at once (before: an endless loop that froze the game for good — "
                        + "the user's 12-04 23:18 freeze), and the guard counted it",
                "ok".equals(clipRes) && afterClip > before, clipRes + " · fixed " + (afterClip - before));
        SelfTest.check("3.94.14 CR-1 Epic Fight's TransformSheet.getInterpolationInfo (the same kind of search) with a NaN time returns at once", "ok".equals(sheetRes), sheetRes);
        SelfTest.check("3.94.14 CR-1 an ordinary animation time goes through the guard unchanged", EfNanGuard.time(0.5F) == 0.5F && EfNanGuard.time(-0.25F) == -0.25F);
    }

    private interface Call {
        Object call() throws Throwable;
    }

    /** 다른 스레드에서 부르고 3초 안에 끝나는지 (끝나지 않으면 그 스레드는 버린다: 데몬). */
    private static String within(Call c, String name) throws InterruptedException {
        String[] res = {"did not return within 3 s (endless loop)"};
        Thread t = new Thread(() -> {
            try {
                c.call();
                res[0] = "ok";
            } catch (Throwable e) {
                Throwable cause = e instanceof java.lang.reflect.InvocationTargetException ite && ite.getCause() != null ? ite.getCause() : e;
                res[0] = "threw " + cause;
            }
        }, name);
        t.setDaemon(true);
        t.start();
        t.join(3000);
        return res[0];
    }
}
