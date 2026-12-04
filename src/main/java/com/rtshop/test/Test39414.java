package com.rtshop.test;

import com.google.gson.JsonParser;
import com.rtshop.compat.EfNanGuard;
import com.rtshop.rules.RecipeRules;
import com.rtshop.shop.ShopServer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraftforge.fml.ModList;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 3.94.14 자체 점검 — CR-1 (사용자 12-04 23:21 멈춤 기록):
 * ① 상점 저장 · /rtshop reload 가 조합법을 접속한 모든 게임에 두 번 다시 보내 (PlayerList.reloadResources ×2) 모든 게임이 JEI 를 두 번 처음부터 다시 켰다
 *    (11~15초 멈춤 5번) → 조합법이 실제로 바뀐 때만, 한 번만 보낸다.
 * ② Epic Fight 의 애니메이션 시간 찾기(이진 찾기 while)가 시간이 NaN 이면 끝나지 않아 게임이 영원히 멈췄다 (23:18) → 믹스인으로 NaN · 무한을 0 으로.
 */
final class Test39414 {
    private Test39414() {
    }

    static void run(MinecraftServer server) {
        SelfTest.section("3.94.14 (12-04 23:21 CR-1: shop reloads resend the recipes only when they changed, and once; Epic Fight's NaN animation time no longer loops forever)");
        Test389.step("recipe comparison", () -> compare(server));
        Test389.step("shop reload sends recipes only on change", () -> reloads(server));
        Test389.step("Epic Fight NaN time guard", Test39414::efNan);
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
