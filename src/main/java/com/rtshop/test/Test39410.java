package com.rtshop.test;

import com.rtshop.shop.RecipeSolver;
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
        SelfTest.section("3.94.10 (12-03 12:30 BC-1: adding Brewin' And Chewin' must not move RT Shop prices)");
        Test389.step("machine routes", Test39410::machineRoutes);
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
