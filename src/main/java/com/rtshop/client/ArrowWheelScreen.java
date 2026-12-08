package com.rtshop.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.rtshop.RtShop;
import com.rtshop.arrow.ArrowKind;
import com.rtshop.arrow.ArrowPick;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import java.util.List;

/**
 * 4.0.0 화살 바퀴 (시안 q1 나): 조준점 둘레에 가방의 화살 종류가 칸으로 펼쳐짐 (많으면 두 겹 · 세 겹).
 * 마우스로 가리키고 키를 떼면 바뀜 · 클릭해도 됨 · 가운데에서 떼거나 ESC 면 그대로. 분열 화살은 「가로」 · 「세로」 두 칸.
 * 열린 동안 시점은 멈춘다 (화면이 마우스를 놓아 줌).
 */
public class ArrowWheelScreen extends Screen {
    private final List<ArrowPick.Choice> list;
    private final String now;
    private float[][] pos = new float[0][];
    private int hover = -1;
    private final long openedAt = Util.getMillis();
    private boolean done;
    /** 점검용: 키를 누르고 있지 않아도 닫지 않는다. */
    public static volatile boolean holdForTest;

    /** 한 칸의 크기 · 가운데에서 이만큼 안이면 아무것도 고르지 않음. */
    static final int SLOT = 24, DEAD = 18;

    public ArrowWheelScreen(List<ArrowPick.Choice> list, String now) {
        super(Component.translatable("rtshop.arrow.wheel_title"));
        this.list = list;
        this.now = now == null ? "" : now;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    protected void init() {
        layout();
    }

    /** 겹마다 칸 사이가 비슷하도록: 첫 겹 반지름 58 에 10칸, 바깥으로 36씩 늘며 16 · 22칸. */
    private void layout() {
        int n = list.size();
        pos = new float[n][2];
        float cx = width / 2F, cy = height / 2F;
        int idx = 0, ring = 0;
        while (idx < n) {
            int cap = 10 + ring * 6;
            int in = Math.min(cap, n - idx);
            float radius = 58 + ring * 36;
            double off = ring % 2 == 1 ? Math.PI / in : 0;
            for (int i = 0; i < in; i++) {
                double ang = -Math.PI / 2 + 2 * Math.PI * i / in + off;
                pos[idx][0] = cx + (float) Math.cos(ang) * radius;
                pos[idx][1] = cy + (float) Math.sin(ang) * radius;
                idx++;
            }
            ring++;
        }
    }

    private float outer() {
        float cx = width / 2F, cy = height / 2F, m = 58;
        for (float[] p : pos) m = Math.max(m, (float) Math.hypot(p[0] - cx, p[1] - cy));
        return m;
    }

    private int pick(double mx, double my) {
        float cx = width / 2F, cy = height / 2F;
        if (Math.hypot(mx - cx, my - cy) < DEAD) return -1;
        int best = -1;
        double bd = Double.MAX_VALUE;
        for (int i = 0; i < pos.length; i++) {
            double d = Math.hypot(mx - pos[i][0], my - pos[i][1]);
            if (d < bd) {
                bd = d;
                best = i;
            }
        }
        return best;
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float partial) {
        if (!forcedHover) hover = pick(mx, my);
        Font font = this.font;
        float cx = width / 2F, cy = height / 2F;
        float open = Math.min(1F, (Util.getMillis() - openedAt) / 120F);
        float o = Fx2D.easeOut(open);
        // 은은한 둥근 그늘 (세상은 보이게)
        Fx2D.begin(g, false);
        Fx2D.glow(cx, cy, outer() + 40, Fx2D.rgba(0x000000, 0.42F * o), Fx2D.rgba(0x000000, 0F));
        Fx2D.end();
        String splitKey = RtShop.MODID + ":" + ArrowKind.SPLIT.itemId();
        for (int i = 0; i < pos.length; i++) {
            ArrowPick.Choice c = list.get(i);
            boolean sel = i == hover, cur = c.key().equals(now);
            float px = cx + (pos[i][0] - cx) * (0.6F + 0.4F * o), py = cy + (pos[i][1] - cy) * (0.6F + 0.4F * o);
            float sc = sel ? 1.14F : 1F;
            int half = Math.round(SLOT * sc / 2F);
            int x0 = Math.round(px) - half, y0 = Math.round(py) - half, x1 = x0 + half * 2, y1 = y0 + half * 2;
            if (sel) {
                Fx2D.begin(g, true);
                Fx2D.glow(px, py, half + 9, Fx2D.rgba(0xFFD27A, 0.35F), 0);
                Fx2D.end();
            }
            int border = sel ? 0xFFF6DC96 : cur ? 0xFF9CCB8E : 0xFF6E5B38;
            int t = sel ? 2 : 1;
            g.fill(x0 - t, y0 - t, x1 + t, y1 + t, border);
            g.fill(x0, y0, x1, y1, sel ? 0xF0402C16 : 0xDC17120D);
            g.fill(x0, y0, x1, y0 + 1, sel ? 0x50FFF0C0 : 0x22FFFFFF);
            ArrowHud.item(g, c.icon(), px, py, sc, 1F);
            float cd = Minecraft.getInstance().player == null ? 0F : Minecraft.getInstance().player.getCooldowns().getCooldownPercent(c.icon().getItem(), partial);
            if (cd > 0F) g.fill(x0, y1 - Math.round(cd * (y1 - y0)), x1, y1, 0x70FFFFFF);   // 재사용 대기 (최초의 불꽃): 남은 만큼 흰 막
            String n = Integer.toString(c.count());
            int col = c.count() < 8 ? 0xFFFFA640 : 0xFFFFFFFF;
            g.pose().pushPose();
            g.pose().translate(0, 0, 200);
            ArrowHud.outlined(g, font, n, x1 - font.width(n) - 1, y1 - 9, col, 255);
            if (ArrowPick.base(c.key()).equals(splitKey)) {
                g.pose().pushPose();
                g.pose().translate(x0 + 2, y0 + 2, 0);
                ArrowHud.splitMark(g, ArrowPick.vertical(c.key()), 255);
                g.pose().popPose();
            }
            if (cur) {
                String nowLabel = Component.translatable("rtshop.arrow.now").getString();
                g.pose().pushPose();
                g.pose().translate(px, y0 - 7 - t, 0);
                g.pose().scale(0.75F, 0.75F, 1F);
                ArrowHud.outlined(g, font, nowLabel, -font.width(nowLabel) / 2, 0, 0xFFB8F0A8, 255);
                g.pose().popPose();
            }
            g.pose().popPose();
        }
        // 가운데: 가리킨 것(없으면 지금 것)의 이름 · 개수 (분열은 가로/세로)
        int show = hover >= 0 ? hover : indexOf(now);
        if (show >= 0) {
            ArrowPick.Choice c = list.get(show);
            String name = c.icon().getHoverName().getString();
            String sub = Component.translatable("rtshop.arrow.count", c.count()).getString();
            if (ArrowPick.base(c.key()).equals(splitKey)) {
                sub = Component.translatable(ArrowPick.vertical(c.key()) ? "rtshop.arrow.split_v" : "rtshop.arrow.split_h").getString() + " · " + sub;
            }
            int maxW = Math.round(2 * (58 - SLOT / 2F - 6));
            name = Ui.clip(font, name, maxW);
            sub = Ui.clip(font, sub, maxW);
            // 쓰는 법은 상자 안 셋째 줄에 작게 (바퀴 아래에 두면 체력 줄 · 채팅과 겹침 — 화면 시험 400_arrow_wheel)
            String hint = Ui.clip(font, Component.translatable("rtshop.arrow.wheel_hint", ClientModEvents.ARROW_KEY.getTranslatedKeyMessage()).getString(), Math.round(maxW / 0.7F));
            int w = Math.max(Math.max(RaidText.w(font, name, RaidText.SANS), font.width(sub)), Math.round(font.width(hint) * 0.7F)) + 12;
            int bx = Math.round(cx - w / 2F), by = Math.round(cy - 17);
            g.pose().pushPose();
            g.pose().translate(0, 0, 210);
            g.fill(bx, by, bx + w, by + 34, hover >= 0 ? 0xE01C150E : 0xB01C150E);
            g.fill(bx, by, bx + w, by + 1, 0x60E8C77A);
            g.fill(bx, by + 33, bx + w, by + 34, 0x60E8C77A);
            RaidText.center(g, font, name, RaidText.SANS, Math.round(cx), by + 4, hover >= 0 ? 0xFFFFE6A8 : 0xFFF2E6C8);
            g.drawCenteredString(font, sub, Math.round(cx), by + 15, 0xFFCFC3A6);
            g.pose().pushPose();
            g.pose().translate(cx, by + 26, 0);
            g.pose().scale(0.7F, 0.7F, 1F);
            g.drawCenteredString(font, hint, 0, 0, 0xFFA89A7E);
            g.pose().popPose();
            // 가리킨 칸 쪽으로 점선 (상자 가장자리에서 칸 앞까지)
            if (hover >= 0) {
                float dx = pos[hover][0] - cx, dy = pos[hover][1] - cy, len = (float) Math.hypot(dx, dy);
                if (len > 1F) {
                    float ux = dx / len, uy = dy / len;
                    float edge = Math.min(Math.abs(ux) < 1e-3F ? 999F : (w / 2F) / Math.abs(ux), Math.abs(uy) < 1e-3F ? 999F : 17F / Math.abs(uy));
                    for (int k = 0; k < 5; k++) {
                        float t = edge + 3 + k * 5;
                        if (t > len - SLOT / 2F - 3) break;
                        int ax = Math.round(cx + ux * t), ay = Math.round(cy + uy * t);
                        g.fill(ax, ay, ax + 1, ay + 1, (220 - k * 35) << 24 | 0xF6DC96);
                    }
                }
            }
            g.pose().popPose();
        }
    }

    private int indexOf(String key) {
        for (int i = 0; i < list.size(); i++) if (list.get(i).key().equals(key)) return i;
        return -1;
    }

    /** 고른 것을 적고 닫는다 (가운데면 그대로 닫음). */
    private void commit() {
        if (done) return;
        done = true;
        if (hover >= 0 && hover < list.size()) ArrowWheel.choose(list.get(hover).key(), list);
        onClose();
    }

    @Override
    public void mouseMoved(double mx, double my) {
        forcedHover = false;
        hover = pick(mx, my);
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (ClientModEvents.ARROW_KEY.matchesMouse(button)) return true;   // 바퀴 키가 마우스 단추면 떼는 때 고른다
        if (button == 0) {
            hover = pick(mx, my);
            commit();
            return true;
        }
        if (button == 1) {
            onClose();
            return true;
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        if (ClientModEvents.ARROW_KEY.matchesMouse(button)) {
            commit();
            return true;
        }
        return super.mouseReleased(mx, my, button);
    }

    @Override
    public boolean keyReleased(int key, int scan, int mods) {
        if (ClientModEvents.ARROW_KEY.matches(key, scan)) {
            commit();
            return true;
        }
        return super.keyReleased(key, scan, mods);
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (ClientModEvents.ARROW_KEY.matches(key, scan)) return true;   // 누르고 있는 동안 반복 입력은 무시
        return super.keyPressed(key, scan, mods);
    }

    /** 떼는 것을 놓쳤을 때(화면이 열리는 그 순간에 뗌 등): 키가 더는 눌려 있지 않으면 고르고 닫는다. */
    @Override
    public void tick() {
        if (holdForTest || done || Util.getMillis() - openedAt < 60) return;
        if (!physicallyDown()) commit();
    }

    static boolean physicallyDown() {
        InputConstants.Key k = ClientModEvents.ARROW_KEY.getKey();
        long win = Minecraft.getInstance().getWindow().getWindow();
        if (k.getType() == InputConstants.Type.KEYSYM) return k.getValue() != InputConstants.UNKNOWN.getValue() && InputConstants.isKeyDown(win, k.getValue());
        if (k.getType() == InputConstants.Type.MOUSE) return GLFW.glfwGetMouseButton(win, k.getValue()) == GLFW.GLFW_PRESS;
        return true;
    }

    @Override
    public void removed() {
        super.removed();
        holdForTest = false;
    }

    // ------------------------------------------------------------------ 점검용

    private boolean forcedHover;

    public void hoverForTest(int i) {
        hover = i;
        forcedHover = true;
    }

    public int hoverOf(String key) {
        return indexOf(key);
    }

    public int sizeForTest() {
        return list.size();
    }

    public void commitForTest() {
        commit();
    }
}
