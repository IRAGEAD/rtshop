package com.rtshop.client;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

/**
 * 4.2.0 직업 시련 화면 표시 (시안 g5): 위 가운데 = 시련관 이름 · 체력 줄 · 튕겨내기 횟수, 큰 공격 예고 중에는 조준점 둘레에 좁혀지는 고리
 * (고리가 안쪽 과녁에 닿는 틈 = 튕겨내기 — 그때 「지금!」), 비틀거리는 동안은 「두 배로 맞습니다」. 서버 TrialRoom.hud (StoryPacket TRIAL).
 */
public final class TrialHud {
    private TrialHud() {
    }

    private static boolean on;
    private static String job = "swordsman";
    private static float hp, max = 1;
    private static int parries, need = 3, phase, windup = 20, window = 9, left;
    // 4.3.0 다른 직업의 시련: 셈의 이름 · 투지 겹 · 밀려난 수 · 보호막 줄 · 시련 마나 · 고리의 말
    private static String label = "rtshop.trial.hud.parries", pipsKey = "", missesKey = "", barKey = "", ringKey = "";
    private static int pips = -1, pipsMax = 0, misses = -1, missesMax = 0, manaNow = -1;
    private static float bar = -1, mana = -1;
    private static long at;
    private static final int SHADOW = 0xAA000000;

    public static void receive(String json) {
        if (frozenForTest) return;   // 화면 시험이 세운 모습을 찍는 동안은 서버 표시를 받지 않음
        JsonObject o = JsonParser.parseString(json).getAsJsonObject();
        on = o.has("on") && o.get("on").getAsBoolean();
        if (!on) return;
        job = o.has("job") ? o.get("job").getAsString() : "swordsman";
        hp = o.get("hp").getAsFloat();
        max = Math.max(1, o.get("max").getAsFloat());
        parries = o.get("parries").getAsInt();
        need = o.get("need").getAsInt();
        phase = o.get("phase").getAsInt();
        left = o.get("left").getAsInt();
        windup = Math.max(1, o.get("windup").getAsInt());
        window = o.get("window").getAsInt();
        label = o.has("label") ? o.get("label").getAsString() : "rtshop.trial.hud.parries";
        pips = o.has("pips") ? o.get("pips").getAsInt() : -1;
        pipsMax = o.has("pipsMax") ? o.get("pipsMax").getAsInt() : 0;
        pipsKey = o.has("pipsKey") ? o.get("pipsKey").getAsString() : "";
        misses = o.has("misses") ? o.get("misses").getAsInt() : -1;
        missesMax = o.has("missesMax") ? o.get("missesMax").getAsInt() : 0;
        missesKey = o.has("missesKey") ? o.get("missesKey").getAsString() : "";
        bar = o.has("bar") ? o.get("bar").getAsFloat() : -1;
        barKey = o.has("barKey") ? o.get("barKey").getAsString() : "";
        mana = o.has("mana") ? o.get("mana").getAsFloat() : -1;
        manaNow = o.has("manaNow") ? o.get("manaNow").getAsInt() : -1;
        ringKey = o.has("ringKey") ? o.get("ringKey").getAsString() : "";
        Minecraft mc = Minecraft.getInstance();
        at = mc.level == null ? 0 : mc.level.getGameTime();
    }

    /** 점검용: 다른 직업의 시련 모습 (투지 겹 · 보호막 · 마나 · 밀려남). */
    public static void showKindForTest(String forJob, String lab, int ph, int leftTicks, int done, int pipsNow, float barNow, float manaNow2, int missesNow) {
        showForTest(ph, leftTicks, done);
        job = forJob;
        label = lab;
        pips = pipsNow;
        pipsMax = pipsNow >= 0 ? 5 : 0;
        pipsKey = pipsNow >= 0 ? "rtshop.trial.hud.fury" : "";
        bar = barNow;
        barKey = barNow >= 0 ? "rtshop.trial.hud.shield" : "";
        mana = manaNow2;
        manaNow = manaNow2 >= 0 ? Math.round(manaNow2 * 100) : -1;
        misses = missesNow;
        missesMax = missesNow >= 0 ? 2 : 0;
        missesKey = missesNow >= 0 ? "rtshop.trial.hud.pushed" : "";
        ringKey = "tank".equals(forJob) ? "rtshop.trial.hud.guard" : "";
        windup = 20;
        window = "archer".equals(forJob) || "tank".equals(forJob) ? 20 : 9;
    }

    public static String labelForTest() {
        return label;
    }

    public static boolean on() {
        return on;
    }

    /** 점검용: 화면 시험에서 예고 중인 모습을 세운다. */
    public static void showForTest(int ph, int leftTicks, int parriesNow) {
        on = true;
        job = "swordsman";
        hp = 140;
        max = 200;
        parries = parriesNow;
        need = 3;
        phase = ph;
        left = leftTicks;
        windup = 20;
        window = 9;
        label = "rtshop.trial.hud.parries";
        pips = misses = manaNow = -1;
        bar = mana = -1;
        ringKey = "";
        Minecraft mc = Minecraft.getInstance();
        at = mc.level == null ? 0 : mc.level.getGameTime();
        frozenForTest = true;
    }

    public static void hideForTest() {
        on = false;
        frozenForTest = false;
    }

    private static boolean frozenForTest;

    public static void render(GuiGraphics g, int w, int h) {
        Minecraft mc = Minecraft.getInstance();
        if (!on || mc.options.hideGui || mc.level == null) return;
        Font font = mc.font;
        float cx = w / 2F, cy = h / 2F;
        // 위 가운데: 이름 · 체력 줄
        int bw = 180, bx = (w - bw) / 2, by = 6;
        g.fill(bx, by, bx + bw, by + 24, 0xAA0E0A08);
        String name = Component.translatable("rtshop.trial.hud.name", Component.translatable("rtshop.trial.master." + job)).getString();
        CleanFont.drawCentered(g, font, name, cx, by + 2.5F, 0xFFF5ECDC, CleanFont.Size.BODY, true, SHADOW);
        g.fill(bx + 8, by + 15, bx + bw - 8, by + 20, 0xFF3C1414);
        int fillW = Math.round((bw - 16) * Math.max(0, Math.min(1, hp / max)));
        g.fill(bx + 8, by + 15, bx + 8 + fillW, by + 20, phase == 2 ? 0xFFF0A040 : 0xFFD64034);
        // 오른쪽: 튕겨내기 횟수
        String pc = Component.translatable(label, parries, need).getString();
        float pw = CleanFont.width(font, pc, CleanFont.Size.BODY, true) + 12;
        g.fill(bx + bw + 6, by, Math.round(bx + bw + 6 + pw), by + 16, 0xAA0E0A08);
        CleanFont.draw(g, font, pc, bx + bw + 12, by + 3, parries >= need ? 0xFF8CE68C : 0xFFFAD678, CleanFont.Size.BODY, true, SHADOW);
        // 4.3.0 덧붙임: 투지 겹 · 밀려난 수 (오른쪽, 셈 아래) · 보호막 줄 · 시련 마나 (위 줄 아래)
        int ry = by + 19;
        if (pips >= 0 && pipsMax > 0) {
            String pk = Component.translatable(pipsKey).getString();
            float kw = CleanFont.width(font, pk, CleanFont.Size.SMALL, true);
            int w2 = Math.round(kw) + 8 + pipsMax * 9 + 6;
            g.fill(bx + bw + 6, ry, bx + bw + 6 + w2, ry + 13, 0xAA0E0A08);
            CleanFont.draw(g, font, pk, bx + bw + 11, ry + 3, 0xFFF5ECDC, CleanFont.Size.SMALL, true, SHADOW);
            int px = Math.round(bx + bw + 11 + kw + 4);
            for (int i = 0; i < pipsMax; i++) g.fill(px + i * 9, ry + 3, px + i * 9 + 7, ry + 10, i < pips ? (pips >= pipsMax ? 0xFFFFD25A : 0xFFFF823C) : 0xFF3C2C24);
            ry += 15;
        }
        if (misses >= 0 && missesMax > 0) {
            String mk = Component.translatable(missesKey, misses, missesMax).getString();
            float mw = CleanFont.width(font, mk, CleanFont.Size.SMALL, true) + 10;
            g.fill(bx + bw + 6, ry, Math.round(bx + bw + 6 + mw), ry + 13, 0xAA0E0A08);
            CleanFont.draw(g, font, mk, bx + bw + 11, ry + 3, misses > 0 ? 0xFFFF7A5A : 0xFFDCD2BE, CleanFont.Size.SMALL, true, SHADOW);
        }
        int ly = by + 27;
        if (bar >= 0) {
            String bk = Component.translatable(barKey).getString();
            g.fill(bx, ly, bx + bw, ly + 12, 0xAA0E0A08);
            CleanFont.draw(g, font, bk, bx + 6, ly + 2.5F, 0xFFB4D2FF, CleanFont.Size.SMALL, true, SHADOW);
            int x0 = bx + 50, x1 = bx + bw - 8;
            g.fill(x0, ly + 4, x1, ly + 8, 0xFF1E2A3C);
            g.fill(x0, ly + 4, x0 + Math.round((x1 - x0) * Math.max(0, Math.min(1, bar))), ly + 8, 0xFF78B4FF);
            ly += 14;
        }
        if (mana >= 0) {
            String mk = Component.translatable("rtshop.trial.hud.mana", Math.max(0, manaNow)).getString();
            g.fill(bx, ly, bx + bw, ly + 12, 0xAA0E0A08);
            CleanFont.draw(g, font, mk, bx + 6, ly + 2.5F, 0xFFC8A0FF, CleanFont.Size.SMALL, true, SHADOW);
            int x0 = bx + 50, x1 = bx + bw - 8;
            g.fill(x0, ly + 4, x1, ly + 8, 0xFF281E3C);
            g.fill(x0, ly + 4, x0 + Math.round((x1 - x0) * Math.max(0, Math.min(1, mana))), ly + 8, 0xFFA064F0);
        }
        float since = frozenForTest ? 0 : (mc.level.getGameTime() - at) + mc.getFrameTime();
        float remain = left - since;
        if (phase == 1) {
            float t = Math.max(0, Math.min(1, remain / windup));
            float r1 = 14, r0 = 36, r = r1 + (r0 - r1) * t;
            boolean now = remain <= window && remain >= -1;
            Smooth.ring(g, cx, cy, r1, 1.4F, 0xC8FF5A46);
            Smooth.ring(g, cx, cy, r, now ? 2.6F : 2.0F, now ? 0xFFFFE070 : 0xFFFF5A46);
            Smooth.disc(g, cx, cy, 2.2F, 0xE6FFF0DC);
            if (now) CleanFont.drawCentered(g, font, Component.translatable(ringKey.isEmpty() ? "rtshop.trial.hud.now" : ringKey).getString(), cx, cy + r1 + 6, 0xFFFFE070, CleanFont.Size.BIG, true, SHADOW);
        } else if (phase == 2) {
            CleanFont.drawCentered(g, font, Component.translatable("rtshop.trial.hud.dazed").getString(), cx, by + 30 + (bar >= 0 ? 14 : 0) + (mana >= 0 ? 14 : 0), 0xFFF0A040, CleanFont.Size.BODY, true, SHADOW);
        }
    }
}
