package com.rtshop.test;

import com.rtshop.util.Safe;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.fml.loading.FMLPaths;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static com.rtshop.test.SelfTest.check;

/**
 * 3.94.6 자체 점검 (사용자 12-02 14:04 "모드팩의 그 어느 부분에서도 오류가 나오지 않도록 전체적인 검토"):
 * SG-1 안전망 — RT Shop 의 이벤트 처리기 · 패킷 처리에서 난 예외는 게임을 멈추지 않고 적힌다.
 * 그리고 이 점검 전체(1200여 개)가 도는 동안 안전망이 막은 오류가 하나도 없어야 한다 (안전망이 오류를 숨기지 않게).
 */
final class Test3946 {
    private Test3946() {
    }

    static void run(MinecraftServer server, ServerLevel level, FakePlayer a) {
        SelfTest.section("3.94.6 (12-02: the safety net — a handler that throws is written down and the game goes on; nothing threw during this whole test)");
        Test389.step("nothing threw so far", Test3946::clean);
        Test389.step("the safety net", Test3946::net);
    }

    private static void clean() {
        List<String> ls = Safe.lines();
        check("3.94.6 SG-1 no RT Shop event handler or packet task threw during the whole self-test (the safety net caught nothing)", Safe.total() == 0, ls);
    }

    private static void net() {
        int before = Safe.total();
        Safe.report("selftest.example", new IllegalStateException("made up by the self-test"));
        Safe.report("selftest.example", new IllegalStateException("made up by the self-test"));
        boolean[] ran = {false};
        Runnable r = Safe.task("selftest.task", () -> {
            ran[0] = true;
            throw new NullPointerException("made up by the self-test");
        });
        boolean threw = false;
        try {
            r.run();
        } catch (Throwable t) {
            threw = true;
        }
        Integer ex = Safe.counts().get("selftest.example"), tk = Safe.counts().get("selftest.task");
        String file = "";
        try {
            Path f = FMLPaths.GAMEDIR.get().resolve(Safe.FILE);
            if (Files.exists(f)) file = Files.readString(f, StandardCharsets.UTF_8);
        } catch (Throwable ignored) {
        }
        boolean written = file.contains("selftest.example") && file.contains("IllegalStateException") && file.contains("selftest.task");
        boolean listed = Safe.lines().stream().anyMatch(l -> l.startsWith("selftest.example ×2"));
        check("3.94.6 SG-1 the safety net: a reported error is counted per place (2 and 1), a wrapped task that throws does not throw outward, "
                        + "the first one is written to " + Safe.FILE + " with its stack, and /rtshop errors lists it",
                Safe.total() == before + 3 && ex != null && ex == 2 && tk != null && tk == 1 && ran[0] && !threw && written && listed,
                (Safe.total() - before) + " " + ex + " " + tk + " " + ran[0] + " " + threw + " " + written + " " + listed);
        boolean cmd = false;
        try {
            var d = net.minecraftforge.server.ServerLifecycleHooks.getCurrentServer().getCommands().getDispatcher();
            var root = d.getRoot().getChild("rtshop");
            cmd = root != null && root.getChild("errors") != null;
        } catch (Throwable ignored) {
        }
        check("3.94.6 SG-1 the /rtshop errors command exists", cmd);
        Safe.clearForTest();
        check("3.94.6 SG-1 the made-up errors are cleared again", Safe.total() == 0 && Safe.lines().isEmpty());
    }
}
