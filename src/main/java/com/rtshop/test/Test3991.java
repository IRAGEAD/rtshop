package com.rtshop.test;

import com.rtshop.shop.TravelMerchant;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraftforge.common.util.FakePlayer;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * 3.99.1 자체 점검 — 이동 상인의 값 = 마을 값 + 20% (12-08 사용자 요청, 그 전 + 30%).
 * 기본값 · 설정 판 2 로 올릴 때 옛 기본값 30 그대로인 파일만 20 으로 (운영자가 바꾼 값은 그대로). 상점의 실제 값은 Test396 이 지금 설정으로 확인한다.
 */
final class Test3991 {
    private Test3991() {
    }

    static void run(MinecraftServer server, ServerLevel level, FakePlayer a) {
        SelfTest.section("3.99.1 (12-08: the traveling merchant sells at the town price + 20%)");
        Test389.step("3.99.1 traveling merchant markup", Test3991::markup);
    }

    private static void markup() throws Exception {
        int def = new TravelMerchant.Config().markupPct;
        Path f = TravelMerchant.file();
        String before = Files.exists(f) ? Files.readString(f, StandardCharsets.UTF_8) : null;
        int fromOld = -1, fromCustom = -1;
        String disk = "";
        try {
            Files.createDirectories(f.getParent());
            Files.writeString(f, "{\"version\": 1, \"markupPct\": 30}", StandardCharsets.UTF_8);
            TravelMerchant.reload();
            fromOld = TravelMerchant.config().markupPct;
            disk = Files.readString(f, StandardCharsets.UTF_8);
            Files.writeString(f, "{\"version\": 1, \"markupPct\": 45}", StandardCharsets.UTF_8);
            TravelMerchant.reload();
            fromCustom = TravelMerchant.config().markupPct;
        } finally {
            if (before != null) Files.writeString(f, before, StandardCharsets.UTF_8);
            else Files.deleteIfExists(f);
            TravelMerchant.reload();
        }
        SelfTest.check("3.99.1 the traveling merchant's markup is 20% by default; a server's settings still at the old default 30% move to 20% (written back as version 2), an operator's own value stays",
                def == 20 && TravelMerchant.VERSION == 2 && fromOld == 20 && disk.contains("\"version\": 2") && disk.contains("\"markupPct\": 20") && fromCustom == 45
                        && TravelMerchant.config().markupPct == 20,
                "default " + def + " · old 30 → " + fromOld + " · custom 45 → " + fromCustom + " · now " + TravelMerchant.config().markupPct);
    }
}
