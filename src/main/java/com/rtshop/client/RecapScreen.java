package com.rtshop.client;

import com.rtshop.RtShop;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 4.9.5 「다시 쓴 연대기」 화면 (시안 나 — story.Recap 이 장마다의 상태를 보낸다): 왼쪽 장 목록 (지나온 장만 열림) · 가운데 그 장의 바뀐 줄거리 · 오른쪽 만난 사람의 얼굴 카드.
 * 글은 lang 의 rtshop.recap.* (tools/gen_recap.py), 이야기 언어 (HudLang.storyCode) 로 보인다. 자동으로 열 때 다른 창이 열려 있으면 그 창이 닫힌 뒤에 연다.
 */
@Mod.EventBusSubscriber(modid = RtShop.MODID, value = Dist.CLIENT)
public final class RecapScreen extends Screen {
    private static final int CREAM = 0xFFF6ECD4, PAPER = 0xFFFAF3E2, BROWN = 0xFF5C402A, GOLD = 0xFFB08447, INK = 0xFF42301E, SUB = 0xFF786046, LINE = 0xFFCEBE9E;
    /** 장마다 만난 사람 (이름 열쇠 · 모습). */
    static final Map<String, List<String[]>> PEOPLE = Map.of(
            "c1", List.<String[]>of(new String[]{"nico", "nico"}, new String[]{"hilde", "lea"}),
            "c4", List.<String[]>of(new String[]{"siegmund", ""}));

    private final boolean auto, old;
    private final List<String> ids;
    private final int[] states;
    private int sel, scroll, maxScroll;

    /** 자동으로 열려다 미룬 것 (다른 창이 열려 있었음). */
    private static RecapScreen pending;
    /** 점검용 */
    public static int drawsForTest, portraitsForTest, opensForTest;
    public static RecapScreen lastForTest;

    private RecapScreen(boolean auto, boolean old, List<String> ids, int[] states) {
        super(Component.literal("Recap"));
        this.auto = auto;
        this.old = old;
        this.ids = new ArrayList<>(ids);
        this.states = states.clone();
        // 처음 고른 장: 예전 판으로 지나온 첫 장 → 지나온 첫 장 → 첫 장
        sel = 0;
        int firstDone = -1;
        for (int i = 0; i < this.states.length; i++) {
            if (this.states[i] == 3) {
                sel = i;
                firstDone = -2;
                break;
            }
            if (this.states[i] == 2 && firstDone == -1) firstDone = i;
        }
        if (firstDone >= 0) sel = firstDone;
    }

    public static void open(boolean auto, boolean old, List<String> ids, int[] states) {
        Minecraft mc = Minecraft.getInstance();
        RecapScreen s = new RecapScreen(auto, old, ids, states);
        lastForTest = s;
        opensForTest++;
        if (auto && mc.screen != null) {
            pending = s;
            return;
        }
        mc.setScreen(s);
    }

    public int selectedForTest() {
        return sel;
    }

    private static String tl(String key, Object... args) {
        return HudLang.tr(HudLang.storyCode(), key, args);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private int pw() {
        return Math.min(width - 16, 520);
    }

    private int ph() {
        return Math.min(height - 16, 300);
    }

    private int px() {
        return (width - pw()) / 2;
    }

    private int py() {
        return (height - ph()) / 2;
    }

    private int listX() {
        return px() + 8;
    }

    private int listY() {
        return py() + 40;
    }

    private static final int LIST_W = 104, ROW_H = 30, PEOPLE_W = 150;

    private int textX() {
        return listX() + LIST_W + 10;
    }

    private int textW() {
        return pw() - LIST_W - PEOPLE_W - 36;
    }

    private int peopleX() {
        return px() + pw() - PEOPLE_W - 8;
    }

    private boolean inClose(double mx, double my) {
        String c = tl("rtshop.recap.close");
        int cw = font.width(c) + 12;
        return mx >= px() + pw() - cw - 6 && mx < px() + pw() - 6 && my >= py() + 4 && my < py() + 20;
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (inClose(mx, my)) {
            onClose();
            return true;
        }
        for (int i = 0; i < ids.size(); i++) {
            int y = listY() + i * (ROW_H + 4);
            if (mx >= listX() && mx < listX() + LIST_W && my >= y && my < y + ROW_H) {
                sel = i;
                scroll = 0;
                return true;
            }
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double delta) {
        scroll = Mth.clamp(scroll - (int) Math.signum(delta), 0, Math.max(0, maxScroll));
        return true;
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float partial) {
        drawsForTest++;
        g.fillGradient(0, 0, width, height, 0x90000000, 0xB0000000);
        int px = px(), py = py(), pw = pw(), ph = ph();
        // 판 · 제목 띠
        g.fill(px - 1, py - 1, px + pw + 1, py + ph + 1, GOLD);
        g.fill(px, py, px + pw, py + ph, CREAM);
        g.fill(px, py, px + pw, py + 24, BROWN);
        // 장 목록 · 카드의 바탕 (모습보다 먼저)
        for (int i = 0; i < ids.size(); i++) {
            int y = listY() + i * (ROW_H + 4);
            int st = i < states.length ? states[i] : 0;
            boolean on = i == sel;
            g.fill(listX(), y, listX() + LIST_W, y + ROW_H, on ? 0xFFE8D2A8 : st == 0 ? 0xFFE2DCCE : 0xFFF2E8D2);
            int edge = on ? 0xFFC47E3C : LINE;
            g.fill(listX(), y, listX() + LIST_W, y + 1, edge);
            g.fill(listX(), y + ROW_H - 1, listX() + LIST_W, y + ROW_H, edge);
            g.fill(listX(), y, listX() + 1, y + ROW_H, edge);
            g.fill(listX() + LIST_W - 1, y, listX() + LIST_W, y + ROW_H, edge);
        }
        String part = sel < ids.size() ? ids.get(sel) : "";
        boolean open = sel < states.length && states[sel] >= 2;
        List<String[]> people = open ? PEOPLE.getOrDefault(part, List.of()) : List.of();
        int cardH = 86;
        for (int i = 0; i < people.size(); i++) {
            int cy = py + 52 + i * (cardH + 6);
            if (cy + cardH > py + ph - 20) break;
            g.fill(peopleX(), cy, peopleX() + PEOPLE_W, cy + cardH, PAPER);
            g.fill(peopleX(), cy, peopleX() + PEOPLE_W, cy + 1, LINE);
            g.fill(peopleX(), cy + cardH - 1, peopleX() + PEOPLE_W, cy + cardH, LINE);
            String look = people.get(i)[1];
            if (!look.isEmpty() && NpcLookClient.drawGui(g, look, peopleX() + 26, cy + cardH - 6, 70F, 18F, 1F, false)) portraitsForTest++;
            else g.fill(peopleX() + 14, cy + 30, peopleX() + 38, cy + 54, 0xFF7A2A20);   // 모습이 없는 사람: 봉랍 같은 표시
        }
        // 글은 모습 위 (+300)
        g.pose().pushPose();
        g.pose().translate(0, 0, 300);
        g.drawString(font, tl("rtshop.recap.title"), px + 10, py + 8, 0xFFFAF0D6, false);
        String close = tl("rtshop.recap.close");
        g.drawString(font, close, px + pw - font.width(close) - 12, py + 8, 0xFFFAF0D6, false);
        Ui.scaledText(g, font, tl(old ? "rtshop.recap.sub_old" : "rtshop.recap.sub"), px + 10, py + 29, 0.75F, SUB, false);
        for (int i = 0; i < ids.size(); i++) {
            int y = listY() + i * (ROW_H + 4);
            int st = i < states.length ? states[i] : 0;
            g.drawString(font, font.plainSubstrByWidth(tl("rtshop.recap.short." + ids.get(i)), LIST_W - 10), listX() + 6, y + 5, st == 0 ? 0xFF968C80 : INK, false);
            Ui.scaledText(g, font, tl("rtshop.recap.state." + st), listX() + 6, y + 18, 0.68F, st == 3 ? 0xFFB0602A : st == 0 ? 0xFFA09888 : SUB, false);
        }
        // 가운데: 그 장의 줄거리 (지나온 장만)
        int tx = textX(), tw = textW(), ty = py + 44;
        g.drawString(font, font.plainSubstrByWidth(tl("rtshop.recap.part." + part), tw), tx, ty, BROWN, false);
        ty += 16;
        List<FormattedCharSequence> lines;
        if (open) {
            lines = new ArrayList<>(font.split(Component.literal(tl("rtshop.recap.text." + part)), tw));
            if (states[sel] == 3) {
                lines.add(FormattedCharSequence.EMPTY);
                lines.addAll(font.split(Component.literal(tl("rtshop.recap.note_old")), tw));
            }
        } else {
            lines = font.split(Component.literal(tl(sel < states.length && states[sel] == 1 ? "rtshop.recap.progress" : "rtshop.recap.locked")), tw);
        }
        int rows = Math.max(1, (py + ph - 22 - ty) / 10);
        maxScroll = Math.max(0, lines.size() - rows);
        scroll = Mth.clamp(scroll, 0, maxScroll);
        for (int i = 0; i < rows && i + scroll < lines.size(); i++) g.drawString(font, lines.get(i + scroll), tx, ty + i * 10, open ? INK : SUB, false);
        if (maxScroll > 0) Ui.scaledText(g, font, (scroll < maxScroll ? "▼ " : "▲ ") + (scroll + 1) + "/" + (maxScroll + 1), tx + tw - 30, py + ph - 18, 0.7F, SUB, false);
        // 오른쪽: 만난 사람
        g.drawString(font, tl("rtshop.recap.people"), peopleX(), py + 40, BROWN, false);
        if (open && people.isEmpty()) {
            List<FormattedCharSequence> none = font.split(Component.literal(tl("rtshop.recap.no_people")), PEOPLE_W);
            for (int i = 0; i < none.size(); i++) g.drawString(font, none.get(i), peopleX(), py + 56 + i * 10, SUB, false);
        }
        for (int i = 0; i < people.size(); i++) {
            int cy = py + 52 + i * (cardH + 6);
            if (cy + cardH > py + ph - 20) break;
            String k = people.get(i)[0];
            int cx = peopleX() + 52, cw = PEOPLE_W - 56;
            g.drawString(font, tl("rtshop.recap.person." + k + ".name"), cx, cy + 6, INK, false);
            List<FormattedCharSequence> role = font.split(Component.literal(tl("rtshop.recap.person." + k + ".role")), (int) (cw / 0.72F));
            int yy = cy + 18;
            for (FormattedCharSequence r : role) {
                g.pose().pushPose();
                g.pose().translate(cx, yy, 0);
                g.pose().scale(0.72F, 0.72F, 1F);
                g.drawString(font, r, 0, 0, SUB, false);
                g.pose().popPose();
                yy += 7;
            }
            List<FormattedCharSequence> text = font.split(Component.literal(tl("rtshop.recap.person." + k + ".text")), (int) (cw / 0.72F));
            yy += 2;
            for (FormattedCharSequence t : text) {
                if (yy > cy + cardH - 8) break;
                g.pose().pushPose();
                g.pose().translate(cx, yy, 0);
                g.pose().scale(0.72F, 0.72F, 1F);
                g.drawString(font, t, 0, 0, INK, false);
                g.pose().popPose();
                yy += 7;
            }
        }
        String reopen = tl("rtshop.recap.reopen");
        Ui.scaledText(g, font, reopen, px + pw / 2F - font.width(reopen) * 0.36F, py + ph - 12, 0.72F, SUB, false);
        g.pose().popPose();
        super.render(g, mx, my, partial);
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        try {
            onClientTick$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("RecapScreen.onClientTick", rtshop$t);
        }
    }

    private static void onClientTick$safe(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END || pending == null) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.screen != null) return;
        RecapScreen s = pending;
        pending = null;
        mc.setScreen(s);
    }
}
