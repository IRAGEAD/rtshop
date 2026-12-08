package com.rtshop.test;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraftforge.common.util.FakePlayer;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * 4.1.1 자체 점검 — 스킬 트리 화면을 매끈하게 (사용자 12-08 19:12 「글자나 아이콘을 픽셀 모양이 아닌 깔끔한 선으로」, 글꼴 「프리텐다드」):
 * 글꼴 파일 (줄여 이름을 바꾼 RTShop Clean + OFL) · 크기 셋 × 굵기 둘 × GUI 크기 1 ~ 6 의 글꼴 정의 · 직업 선 아이콘 아홉.
 * 화면에 실제로 매끈하게 찍히는지는 화면 시험 (410_skill_tree · CleanFont.loadedForTest).
 */
final class Test411 {
    private Test411() {
    }

    static final String[] JOBS = {"swordsman", "warrior", "tank", "archer", "mage", "farmer", "fisher", "miner", "cook"};

    static void run(MinecraftServer server, ServerLevel level, FakePlayer a) {
        SelfTest.section("4.1.1 (12-08: smooth skill tree — RTShop Clean font · line icons)");
        Test389.step("4.1.1 smooth skill tree files", Test411::files);
    }

    private static InputStream res(String path) {
        return Test411.class.getResourceAsStream(path);
    }

    private static void files() {
        List<String> missing = new ArrayList<>();
        for (String f : new String[]{"rtshop_clean_regular.ttf", "rtshop_clean_bold.ttf"}) {
            try (InputStream in = res("/assets/rtshop/font/" + f)) {
                if (in == null || in.readAllBytes().length < 50_000) missing.add(f);
            } catch (Exception e) {
                missing.add(f);
            }
        }
        String ofl = "";
        try (InputStream in = res("/assets/rtshop/font/rtshop_clean_OFL.txt")) {
            ofl = in == null ? "" : new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (Exception ignored) {
        }
        boolean license = ofl.contains("RTShop Clean") && ofl.contains("Modified Version") && ofl.contains("SIL OPEN FONT LICENSE");
        int fonts = 0;
        boolean shape = true;
        for (String size : new String[]{"big", "body", "small"}) {
            for (String w : new String[]{"r", "b"}) {
                for (int s = 1; s <= 6; s++) {
                    String path = "/assets/rtshop/font/clean/" + size + "_" + w + "_" + s + ".json";
                    try (InputStream in = res(path)) {
                        if (in == null) {
                            missing.add(path);
                            continue;
                        }
                        JsonObject o = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
                        JsonObject p = o.getAsJsonArray("providers").get(0).getAsJsonObject();
                        shape &= "ttf".equals(p.get("type").getAsString()) && Math.abs(p.get("oversample").getAsDouble() - s) < 1e-6
                                && ("rtshop:rtshop_clean_" + ("b".equals(w) ? "bold" : "regular") + ".ttf").equals(p.get("file").getAsString())
                                && o.getAsJsonArray("providers").size() == 4;
                        fonts++;
                    } catch (Exception e) {
                        missing.add(path + " " + e);
                    }
                }
            }
        }
        for (String job : JOBS) {
            try (InputStream in = res("/assets/rtshop/textures/gui/skills/" + job + ".png")) {
                if (in == null) missing.add(job + ".png");
            } catch (Exception e) {
                missing.add(job + ".png");
            }
        }
        SelfTest.check("4.1.1 the skill tree's smooth font (Pretendard subset renamed RTShop Clean, with its OFL) has 36 definitions (big · body · small × regular · bold × GUI scale 1 ~ 6, "
                        + "glyphs made at the GUI scale, other letters from the game font) and the nine line icons are there",
                missing.isEmpty() && license && fonts == 36 && shape, "missing=" + missing + " license=" + license + " fonts=" + fonts + " shape=" + shape);
    }
}
