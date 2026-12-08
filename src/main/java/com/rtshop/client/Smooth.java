package com.rtshop.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix4f;

/**
 * 4.1.1 매끈한 모양 (사용자 12-08 19:12 「픽셀 모양이 아닌 깔끔한 선으로」): 원 · 고리 · 선 · 마름모를 GUI 칸이 아니라 화면 픽셀 단위로,
 * 가장자리 1 화면 픽셀을 투명하게 흐려(가장자리 부드럽게) 삼각형으로 그린다. 선 아이콘(64×64 흰 그림)은 부드럽게 줄여(선형 거르기) 색을 입혀 그린다.
 * 그리기 전에 GuiGraphics 에 쌓인 것을 먼저 내보내(flush) 차례를 지킨다.
 */
public final class Smooth {
    private Smooth() {
    }

    /** 화면 1 픽셀의 GUI 길이. */
    private static float px() {
        Minecraft mc = Minecraft.getInstance();
        double s = mc.getWindow() == null ? 2 : mc.getWindow().getGuiScale();
        return (float) (1.0 / Math.max(1.0, s));
    }

    private static BufferBuilder begin(GuiGraphics g) {
        g.flush();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableDepthTest();   // 그린 차례대로 (깊이를 쓰지 않아 뒤에 그리는 글자도 가리지 않음)
        RenderSystem.disableCull();        // 12-08 화면 시험: 화면 좌표(아래로 +y)라 시계 방향 삼각형이 뒷면으로 버려져 원 속 · 선이 비었다
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        BufferBuilder b = Tesselator.getInstance().getBuilder();
        b.begin(VertexFormat.Mode.TRIANGLES, DefaultVertexFormat.POSITION_COLOR);
        return b;
    }

    private static void end(BufferBuilder b) {
        BufferUploader.drawWithShader(b.end());
        RenderSystem.enableCull();
        RenderSystem.enableDepthTest();
    }

    private static void v(BufferBuilder b, Matrix4f m, float x, float y, int argb, float alphaMul) {
        int a = Math.round(((argb >>> 24) & 255) * alphaMul);
        b.vertex(m, x, y, 0).color((argb >> 16) & 255, (argb >> 8) & 255, argb & 255, a).endVertex();
    }

    private static void tri(BufferBuilder b, Matrix4f m, float x0, float y0, float a0, float x1, float y1, float a1, float x2, float y2, float a2, int argb) {
        v(b, m, x0, y0, argb, a0);
        v(b, m, x1, y1, argb, a1);
        v(b, m, x2, y2, argb, a2);
    }

    /** 두 원(반지름 r0 · r1) 사이의 띠: 안쪽 투명도 a0, 바깥 a1. */
    private static void band(BufferBuilder b, Matrix4f m, float cx, float cy, float r0, float r1, float a0, float a1, int argb, int n) {
        if (r1 <= r0 || (a0 <= 0 && a1 <= 0)) return;
        for (int i = 0; i < n; i++) {
            double t0 = Math.PI * 2 * i / n, t1 = Math.PI * 2 * (i + 1) / n;
            float c0 = (float) Math.cos(t0), s0 = (float) Math.sin(t0), c1 = (float) Math.cos(t1), s1 = (float) Math.sin(t1);
            tri(b, m, cx + c0 * r0, cy + s0 * r0, a0, cx + c1 * r0, cy + s1 * r0, a0, cx + c1 * r1, cy + s1 * r1, a1, argb);
            tri(b, m, cx + c0 * r0, cy + s0 * r0, a0, cx + c1 * r1, cy + s1 * r1, a1, cx + c0 * r1, cy + s0 * r1, a1, argb);
        }
    }

    private static int segments(float r) {
        Minecraft mc = Minecraft.getInstance();
        double s = mc.getWindow() == null ? 2 : mc.getWindow().getGuiScale();
        return Math.max(24, Math.min(160, (int) Math.ceil(r * s * 1.6)));
    }

    /** 꽉 찬 원. */
    public static void disc(GuiGraphics g, float cx, float cy, float r, int argb) {
        float h = px() / 2;
        Matrix4f m = g.pose().last().pose();
        BufferBuilder b = begin(g);
        int n = segments(r);
        float ri = Math.max(0, r - h);
        for (int i = 0; i < n; i++) {
            double t0 = Math.PI * 2 * i / n, t1 = Math.PI * 2 * (i + 1) / n;
            tri(b, m, cx, cy, 1, cx + (float) Math.cos(t0) * ri, cy + (float) Math.sin(t0) * ri, 1, cx + (float) Math.cos(t1) * ri, cy + (float) Math.sin(t1) * ri, 1, argb);
        }
        band(b, m, cx, cy, ri, r + h, 1, 0, argb, n);
        end(b);
    }

    /** 고리 (반지름 r 에 굵기 w). 화면 1 픽셀보다 가늘면 그만큼 옅게. */
    public static void ring(GuiGraphics g, float cx, float cy, float r, float w, int argb) {
        float p = px(), h = p / 2;
        Matrix4f m = g.pose().last().pose();
        BufferBuilder b = begin(g);
        int n = segments(r + w);
        float a = Math.min(1F, w / p);
        float inner = r - w / 2, outer = r + w / 2;
        if (outer - inner <= p) {
            float mid = r;
            band(b, m, cx, cy, Math.max(0, mid - p), mid, 0, a, argb, n);
            band(b, m, cx, cy, mid, mid + p, a, 0, argb, n);
        } else {
            band(b, m, cx, cy, Math.max(0, inner - h), inner + h, 0, 1, argb, n);
            band(b, m, cx, cy, inner + h, outer - h, 1, 1, argb, n);
            band(b, m, cx, cy, outer - h, outer + h, 1, 0, argb, n);
        }
        end(b);
    }

    /** 굵기 w 의 곧은 선 (양옆을 부드럽게, 끝은 그대로 — 끝은 보통 칸 밑에 숨는다). */
    public static void line(GuiGraphics g, float x0, float y0, float x1, float y1, float w, int argb) {
        float dx = x1 - x0, dy = y1 - y0, len = (float) Math.sqrt(dx * dx + dy * dy);
        if (len < 1e-4) return;
        float nx = -dy / len, ny = dx / len;
        float p = px(), h = p / 2;
        float a = Math.min(1F, w / p);
        float core = Math.max(0, w / 2 - h), out = Math.max(w / 2 + h, h * 2);
        Matrix4f m = g.pose().last().pose();
        BufferBuilder b = begin(g);
        if (core > 0) quad(b, m, x0, y0, x1, y1, nx, ny, -core, core, 1, 1, argb);
        quad(b, m, x0, y0, x1, y1, nx, ny, core, out, a, 0, argb);
        quad(b, m, x0, y0, x1, y1, nx, ny, -out, -core, 0, a, argb);
        end(b);
    }

    /** 선을 따라 옆으로 d0 ~ d1 만큼의 띠 (투명도 a0 → a1). */
    private static void quad(BufferBuilder b, Matrix4f m, float x0, float y0, float x1, float y1, float nx, float ny, float d0, float d1, float a0, float a1, int argb) {
        float ax = x0 + nx * d0, ay = y0 + ny * d0, bx = x1 + nx * d0, by = y1 + ny * d0;
        float cx = x1 + nx * d1, cy = y1 + ny * d1, ex = x0 + nx * d1, ey = y0 + ny * d1;
        tri(b, m, ax, ay, a0, bx, by, a0, cx, cy, a1, argb);
        tri(b, m, ax, ay, a0, cx, cy, a1, ex, ey, a1, argb);
    }

    /** 꽉 찬 마름모 (가운데 cx, cy · 반지름 r). */
    public static void diamond(GuiGraphics g, float cx, float cy, float r, int argb) {
        float h = px() * 0.7071F;   // 비스듬한 변이라 꼭짓점을 √½ 픽셀만큼
        float ri = Math.max(0, r - h), ro = r + h;
        float[] dx = {0, 1, 0, -1}, dy = {-1, 0, 1, 0};
        Matrix4f m = g.pose().last().pose();
        BufferBuilder b = begin(g);
        for (int i = 0; i < 4; i++) {
            int j = (i + 1) % 4;
            tri(b, m, cx, cy, 1, cx + dx[i] * ri, cy + dy[i] * ri, 1, cx + dx[j] * ri, cy + dy[j] * ri, 1, argb);
            float ix = cx + dx[i] * ri, iy = cy + dy[i] * ri, jx = cx + dx[j] * ri, jy = cy + dy[j] * ri;
            float ox = cx + dx[i] * ro, oy = cy + dy[i] * ro, px2 = cx + dx[j] * ro, py2 = cy + dy[j] * ro;
            tri(b, m, ix, iy, 1, jx, jy, 1, px2, py2, 0, argb);
            tri(b, m, ix, iy, 1, px2, py2, 0, ox, oy, 0, argb);
        }
        end(b);
    }

    /** 선 아이콘 (64×64 흰 그림, assets/rtshop/textures/gui/skills) 을 (x, y) 에 size 칸으로, 색을 입혀. */
    public static void icon(GuiGraphics g, ResourceLocation tex, float x, float y, float size, int argb) {
        g.flush();
        AbstractTexture t = Minecraft.getInstance().getTextureManager().getTexture(tex);
        t.setFilter(true, false);   // 줄일 때 부드럽게 (게임의 그림은 보통 가장 가까운 칸 — 픽셀 모양)
        RenderSystem.enableBlend();
        RenderSystem.setShaderColor(((argb >> 16) & 255) / 255F, ((argb >> 8) & 255) / 255F, (argb & 255) / 255F, ((argb >>> 24) & 255) / 255F);
        g.pose().pushPose();
        g.pose().translate(CleanFont.snap(x), CleanFont.snap(y), 0);
        g.pose().scale(size / 64F, size / 64F, 1F);
        g.blit(tex, 0, 0, 0, 0, 64, 64, 64, 64);
        g.pose().popPose();
        g.flush();
        RenderSystem.setShaderColor(1F, 1F, 1F, 1F);
    }

    public static ResourceLocation jobIcon(String job) {
        return new ResourceLocation(com.rtshop.RtShop.MODID, "textures/gui/skills/" + job + ".png");
    }
}
