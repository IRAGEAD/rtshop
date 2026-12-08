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
 * 20:39 「탱커의 방패 모양도 제대로」 → 시안 g4 「다 · 히터 방패 + 반쪽 채움」 (tools/skill_icons.py shield): 그림의 칸으로 모양을 확인.
 */
final class Test411 {
    private Test411() {
    }

    static final String[] JOBS = {"swordsman", "warrior", "tank", "archer", "mage", "farmer", "fisher", "miner", "cook"};

    static void run(MinecraftServer server, ServerLevel level, FakePlayer a) {
        SelfTest.section("4.1.1 (12-08: smooth skill tree — RTShop Clean font · line icons)");
        Test389.step("4.1.1 smooth skill tree files", Test411::files);
        Test389.step("4.1.1 tank shield icon", Test411::shield);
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

    /** 탱커 아이콘 = 히터 방패 (위 y 9.5 · 옆 x 12.5 / 51.5 · 아래 끝 (32, 57.5)) + 안쪽의 오른쪽 반을 칠함. 예전 방패(위 13 · 아래 끝 54 · 가운데 세로줄)와 칸으로 가른다. */
    private static void shield() {
        String why;
        boolean ok;
        try (InputStream in = res("/assets/rtshop/textures/gui/skills/tank.png")) {
            java.awt.image.BufferedImage im = in == null ? null : javax.imageio.ImageIO.read(in);
            if (im == null) {
                ok = false;
                why = "no tank.png";
            } else {
                int fill = im.getRGB(40, 28) >>> 24, hollow = im.getRGB(22, 28) >>> 24, side = im.getRGB(12, 22) >>> 24,
                        top = im.getRGB(32, 9) >>> 24, tip = im.getRGB(32, 57) >>> 24, middle = im.getRGB(32, 36) >>> 24;
                ok = im.getWidth() == 64 && fill > 200 && hollow < 40 && side > 150 && top > 150 && tip > 100;
                why = "size " + im.getWidth() + " right half " + fill + " left half " + hollow + " side " + side + " top " + top + " tip " + tip + " middle " + middle;
            }
        } catch (Exception e) {
            ok = false;
            why = e.toString();
        }
        SelfTest.check("4.1.1 the tank's icon is a proper heater shield (straight top, sides bulging out to a sharp point) with its right half filled — the user's pick 「다」 of mock g4",
                ok, why);
    }
}
