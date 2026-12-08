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
        Minecraft mc = Minecraft.getInstance();
        at = mc.level == null ? 0 : mc.level.getGameTime();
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
        String pc = Component.translatable("rtshop.trial.hud.parries", parries, need).getString();
        float pw = CleanFont.width(font, pc, CleanFont.Size.BODY, true) + 12;
        g.fill(bx + bw + 6, by, Math.round(bx + bw + 6 + pw), by + 16, 0xAA0E0A08);
        CleanFont.draw(g, font, pc, bx + bw + 12, by + 3, parries >= need ? 0xFF8CE68C : 0xFFFAD678, CleanFont.Size.BODY, true, SHADOW);
        float since = frozenForTest ? 0 : (mc.level.getGameTime() - at) + mc.getFrameTime();
        float remain = left - since;
        if (phase == 1) {
            float t = Math.max(0, Math.min(1, remain / windup));
            float r1 = 14, r0 = 36, r = r1 + (r0 - r1) * t;
            boolean now = remain <= window && remain >= -1;
            Smooth.ring(g, cx, cy, r1, 1.4F, 0xC8FF5A46);
            Smooth.ring(g, cx, cy, r, now ? 2.6F : 2.0F, now ? 0xFFFFE070 : 0xFFFF5A46);
            Smooth.disc(g, cx, cy, 2.2F, 0xE6FFF0DC);
            if (now) CleanFont.drawCentered(g, font, Component.translatable("rtshop.trial.hud.now").getString(), cx, cy + r1 + 6, 0xFFFFE070, CleanFont.Size.BIG, true, SHADOW);
        } else if (phase == 2) {
            CleanFont.drawCentered(g, font, Component.translatable("rtshop.trial.hud.dazed").getString(), cx, by + 30, 0xFFF0A040, CleanFont.Size.BODY, true, SHADOW);
        }
    }
}
