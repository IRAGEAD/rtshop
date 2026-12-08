package com.rtshop.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;

import java.util.List;

/**
 * 4.1.1 매끈한 글꼴 (사용자 12-08 19:12 「글자나 아이콘을 픽셀 모양이 아닌 깔끔한 선으로」, 글꼴 답 「프리텐다드」 — 줄여 이름을 바꾼 「RTShop Clean」).
 * 글꼴은 크기(BIG 9.5 · BODY 8 · SMALL 6.5 em) · 굵기 · GUI 크기(1 ~ 6)마다 따로 있다 (assets/rtshop/font/clean/&lt;크기&gt;_&lt;r|b&gt;_&lt;배율&gt;.json):
 * 글자 그림을 GUI 크기와 같은 배율로 만들어 화면 픽셀과 1:1 로 찍어야 흐리거나 들쭉날쭉하지 않다. 그리는 자리도 화면 픽셀에 맞춘다.
 * 없는 글자는 게임 기본 글꼴로 (tools/gen_skill_font.py).
 */
public final class CleanFont {
    private CleanFont() {
    }

    public enum Size {
        BIG("big"), BODY("body"), SMALL("small");
        final String key;

        Size(String key) {
            this.key = key;
        }
    }

    private static final ResourceLocation[][][] IDS = new ResourceLocation[3][2][7];

    /** 지금 GUI 크기 (1 ~ 6). */
    public static int scale() {
        Minecraft mc = Minecraft.getInstance();
        return mc.getWindow() == null ? 2 : Mth.clamp((int) Math.round(mc.getWindow().getGuiScale()), 1, 6);
    }

    public static ResourceLocation id(Size size, boolean bold) {
        int s = scale();
        ResourceLocation[] row = IDS[size.ordinal()][bold ? 1 : 0];
        if (row[s] == null) row[s] = new ResourceLocation(com.rtshop.RtShop.MODID, "clean/" + size.key + "_" + (bold ? "b" : "r") + "_" + s);
        return row[s];
    }

    public static MutableComponent of(String s, Size size, boolean bold) {
        ResourceLocation f = id(size, bold);
        return Component.literal(s == null ? "" : s).withStyle(st -> st.withFont(f));
    }

    /** 이 글자 덩이를 이 글꼴로 (말풍선 등). */
    public static MutableComponent of(Component c, Size size, boolean bold) {
        return of(c.getString(), size, bold);
    }

    public static float width(Font font, String s, Size size, boolean bold) {
        return font.getSplitter().stringWidth(of(s, size, bold));
    }

    /** 폭에 맞게 줄이고 줄임표. */
    public static String clip(Font font, String s, float max, Size size, boolean bold) {
        if (s == null || max <= 0) return "";
        if (width(font, s, size, bold) <= max) return s;
        int lo = 0, hi = s.length();
        while (lo < hi) {
            int mid = (lo + hi + 1) / 2;
            if (width(font, s.substring(0, mid) + "…", size, bold) <= max) lo = mid;
            else hi = mid - 1;
        }
        return s.substring(0, lo) + "…";
    }

    public static List<FormattedCharSequence> split(Font font, String s, int width, Size size, boolean bold) {
        return font.split(of(s, size, bold), Math.max(1, width));
    }

    /** 화면 픽셀에 맞춘 자리. */
    public static float snap(float v) {
        float sc = scale();
        return Math.round(v * sc) / sc;
    }

    /** 왼쪽 위가 (x, y) 인 글. shadow = 그림자 색 (0 이면 없음, 화면 1 픽셀 아래 오른쪽). */
    public static void draw(GuiGraphics g, Font font, String s, float x, float y, int color, Size size, boolean bold, int shadow) {
        drawSeq(g, font, of(s, size, bold).getVisualOrderText(), x, y, color, shadow);
    }

    public static void drawSeq(GuiGraphics g, Font font, FormattedCharSequence seq, float x, float y, int color, int shadow) {
        float px = snap(x), py = snap(y);
        if (shadow != 0) {
            float d = 1F / scale();
            put(g, font, seq, px + d, py + d, shadow);
        }
        put(g, font, seq, px, py, color);
    }

    private static void put(GuiGraphics g, Font font, FormattedCharSequence seq, float x, float y, int color) {
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.drawString(font, seq, 0, 0, color, false);
        g.pose().popPose();
    }

    public static void drawRight(GuiGraphics g, Font font, String s, float right, float y, int color, Size size, boolean bold, int shadow) {
        draw(g, font, s, right - width(font, s, size, bold), y, color, size, bold, shadow);
    }

    public static void drawCentered(GuiGraphics g, Font font, String s, float cx, float y, int color, Size size, boolean bold, int shadow) {
        draw(g, font, s, cx - width(font, s, size, bold) / 2F, y, color, size, bold, shadow);
    }

    /** 이 글꼴들이 실제로 읽혔는가 (점검: 게임 기본 글꼴과 폭이 다르면 읽힌 것). */
    public static boolean loadedForTest(Font font) {
        String s = "스킬 트리 · 치명 피해 +6%";
        return Math.abs(width(font, s, Size.BODY, false) - font.getSplitter().stringWidth(Component.literal(s))) > 0.5F;
    }
}
