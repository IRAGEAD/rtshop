package com.rtshop.client;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.rtshop.RtShop;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.nbt.TagParser;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.List;

/**
 * 4.5.0 경매 알림 쪽지: 오른쪽 위에 잠깐 뜨는 쪽지, 많아야 넷.
 * 밀림 (붉은 띠 · [다시 입찰]) · 낙찰! (초록 · [낙찰함]) · 팔림 (금빛 — 수수료 뺀 금액) · 유찰 (회색 · [낙찰함]). 채팅 창을 열면 단추를 누를 수 있다.
 * 채팅에도 늘 한 줄 (서버 Auction.note), 접속하지 않은 동안 생긴 일은 다음 접속 때 모아서.
 * <p>
 * 4.5.1 (사용자 12-10 16:40 「경매 알림을 작게 해주고, 설정할 수 있게」): 한 줄짜리 작은 쪽지. HUD 편집 창에서 사람마다
 * 보임/숨김 (숨기면 채팅 줄만) · 크기 셋 (작게 · 보통 · 크게 — 글꼴이 GUI 배율마다 따로 있어 늘이지 않고 글꼴 크기를 바꿈) · 자리 (끌기) · 보이는 시간 (3 · 6 · 10 · 20초).
 * 설정은 config/rtshop/client.json 의 auctionNotes*.
 */
@Mod.EventBusSubscriber(modid = RtShop.MODID, value = Dist.CLIENT)
public final class AuctionNotes {
    private AuctionNotes() {
    }

    private record Note(String kind, ItemStack item, long price, String other, long net, long lot, double fee, long at) {
    }

    private static final List<Note> NOTES = new ArrayList<>();
    private static final List<int[]> BUTTONS = new ArrayList<>();   // {x, y, w, h, index}
    /** 크기마다 {쪽지 너비, 쪽지 높이, 아이템 그림, 단추 높이}. */
    private static final int[][] DIMS = {{168, 13, 10, 10}, {204, 16, 12, 12}, {244, 20, 16, 14}};
    private static final int GAP = 2;
    public static volatile int receivedForTest, clicksForTest, previewsForTest;
    public static volatile boolean frozenForTest;

    public static void receive(String json) {
        try {
            JsonObject o = JsonParser.parseString(json).getAsJsonObject();
            receivedForTest++;
            if (!ClientConfig.get().auctionNotesEnabled) return;   // 숨김: 채팅 줄만 (서버가 늘 보냄)
            ItemStack it;
            try {
                it = ItemStack.of(TagParser.parseTag(o.get("item").getAsString()));
            } catch (Exception e) {
                it = ItemStack.EMPTY;
            }
            NOTES.add(0, new Note(o.get("kind").getAsString(), it, o.get("price").getAsLong(), o.get("other").getAsString(), o.get("net").getAsLong(),
                    o.get("lot").getAsLong(), o.has("fee") ? o.get("fee").getAsDouble() : 5, System.currentTimeMillis()));
            while (NOTES.size() > 4) NOTES.remove(NOTES.size() - 1);
        } catch (Exception e) {
            com.rtshop.util.Safe.report("AuctionNotes.receive", e);
        }
    }

    public static int countForTest() {
        return NOTES.size();
    }

    public static void clearForTest() {
        NOTES.clear();
        frozenForTest = false;
    }

    private static String tr(String key, Object... args) {
        return HudLang.tr(HudLang.storyCode(), key, args);
    }

    private static int size() {
        return Math.max(0, Math.min(2, ClientConfig.get().auctionNotesSize));
    }

    private static CleanFont.Size font(int size) {
        return size == 0 ? CleanFont.Size.SMALL : size == 1 ? CleanFont.Size.BODY : CleanFont.Size.BIG;
    }

    /** 쪽지 n 개가 차지하는 자리 {x, y, w, h} — 처음 자리는 오른쪽 위, 옮겨 두었으면 그 자리 (화면 비율). */
    public static int[] bounds(int w, int h, int n) {
        ClientConfig c = ClientConfig.get();
        int[] d = DIMS[size()];
        int cw = Math.min(d[0], Math.max(60, w - 12));
        int total = Math.max(1, n) * d[1] + Math.max(0, n - 1) * GAP;
        int x = c.auctionNotesX >= 0 ? (int) Math.round(c.auctionNotesX * w) : w - cw - 6;
        int y = c.auctionNotesY >= 0 ? (int) Math.round(c.auctionNotesY * h) : 6;
        x = Math.max(0, Math.min(w - cw, x));
        y = Math.max(0, Math.min(Math.max(0, h - total), y));
        return new int[]{x, y, cw, total};
    }

    /** HUD 편집 창의 자리: 보기 쪽지 둘. */
    public static int[] previewBounds(int w, int h) {
        return bounds(w, h, 2);
    }

    public static void render(GuiGraphics g, int w, int h) {
        Minecraft mc = Minecraft.getInstance();
        BUTTONS.clear();
        if (NOTES.isEmpty() || mc.options.hideGui) return;
        ClientConfig c = ClientConfig.get();
        if (!c.auctionNotesEnabled) {
            NOTES.clear();
            return;
        }
        if (mc.screen instanceof HudEditScreen) return;   // 편집 창은 보기 쪽지를 그림
        long now = System.currentTimeMillis(), show = Math.max(3, c.auctionNotesSeconds) * 1000L;
        if (!frozenForTest) NOTES.removeIf(n -> now - n.at > show);
        if (NOTES.isEmpty()) return;
        int[] b = bounds(w, h, NOTES.size());
        // 4.5.1: 오른쪽의 다른 표시 (Gold · PvP 상자 — 아이템 그림을 깊이 있게 그림) 에 가리지 않게 위로 띄움
        g.pose().pushPose();
        g.pose().translate(0, 0, 400);
        try {
            drawCards(g, mc.font, NOTES, b[0], b[1], b[2], mc.screen instanceof ChatScreen, true);
        } finally {
            g.pose().popPose();
        }
    }

    /** HUD 편집 창의 보기 쪽지 (낙찰 · 밀림). */
    public static void drawPreview(GuiGraphics g, int[] b) {
        previewsForTest++;
        long now = System.currentTimeMillis();
        List<Note> sample = List.of(
                new Note("won", new ItemStack(Items.DIAMOND_SWORD), 41_500, "", 0, -1, 5, now),
                new Note("outbid", new ItemStack(Items.NETHERITE_INGOT), 13_300, "Rowan", 0, 2, 5, now));
        drawCards(g, Minecraft.getInstance().font, sample, b[0], b[1], b[2], false, false);
    }

    private static void drawCards(GuiGraphics g, Font font, List<Note> notes, int x, int y0, int cw, boolean chat, boolean live) {
        int size = size();
        int[] d = DIMS[size];
        int ch = d[1], icon = d[2], bh = d[3];
        CleanFont.Size fs = font(size);
        float lineH = font.lineHeight * (size == 0 ? 0.8F : size == 1 ? 1.0F : 1.2F);
        int y = y0;
        for (int i = 0; i < notes.size(); i++) {
            Note n = notes.get(i);
            int edge = switch (n.kind) {
                case "outbid" -> 0xFFC83A2A;
                case "won" -> 0xFF4AB04A;
                case "sold" -> 0xFFE8C060;
                default -> 0xFF8A8A8A;
            };
            g.fill(x, y, x + cw, y + ch, 0xE81C140E);
            g.fill(x, y, x + cw, y + 1, 0x998A6A3A);
            g.fill(x, y + ch - 1, x + cw, y + ch, 0x998A6A3A);
            g.fill(x + cw - 1, y, x + cw, y + ch, 0x998A6A3A);
            g.fill(x, y, x + 2, y + ch, edge);
            int tx = x + 5;
            if (!n.item.isEmpty()) {
                float sc = icon / 16F;
                g.pose().pushPose();
                g.pose().translate(x + 4, y + (ch - icon) / 2F, 0);
                g.pose().scale(sc, sc, 1);
                AuctionScreen.icon(g, font, n.item, 0, 0);   // 4.5.2: 모르는 보스의 재료는 물음표
                g.pose().popPose();
                tx = x + 4 + icon + 3;
            }
            String name = n.item.isEmpty() ? "" : n.item.getHoverName().getString() + (n.item.getCount() > 1 ? " ×" + n.item.getCount() : "");
            String head = tr("rtshop.auction.note_head_" + n.kind), line = switch (n.kind) {
                case "outbid" -> tr("rtshop.auction.note_line_outbid", name, Ui.num(n.price), n.other);
                case "won" -> tr("rtshop.auction.note_line_won", name, Ui.num(n.price));
                case "sold" -> tr("rtshop.auction.note_line_sold", name, Ui.num(n.price), fmt(n.fee), Ui.num(n.net));
                default -> tr("rtshop.auction.note_line_expired", name);
            };
            String btn = switch (n.kind) {
                case "outbid" -> n.lot > 0 ? tr("rtshop.auction.rebid") : "";
                case "sold" -> "";
                default -> tr("rtshop.auction.box");
            };
            int bw = btn.isEmpty() ? 0 : Math.round(CleanFont.width(font, btn, fs, false)) + 8;
            float ty = y + (ch - lineH) / 2F + (size == 0 ? 0.5F : 1F);
            int headColor = "outbid".equals(n.kind) ? 0xFFFF8A7A : "won".equals(n.kind) ? 0xFF9BE08B : "sold".equals(n.kind) ? 0xFFFAD678 : 0xFFC8C8C8;
            float hw = CleanFont.width(font, head, fs, true);
            CleanFont.draw(g, font, head, tx, ty, headColor, fs, true, 0xAA000000);
            float room = x + cw - (bw > 0 ? bw + 6 : 4) - (tx + hw + 4);
            if (room > 8) CleanFont.draw(g, font, CleanFont.clip(font, line, room, fs, false), tx + hw + 4, ty, 0xFFE6DCC8, fs, false, 0xAA000000);
            if (bw > 0) {
                int bx = x + cw - bw - 3, by = y + (ch - bh) / 2;
                g.fill(bx, by, bx + bw, by + bh, chat ? 0xFF6A4A1E : 0xFF4A3418);
                g.fill(bx, by, bx + bw, by + 1, 0xFFE8C060);
                g.fill(bx, by + bh - 1, bx + bw, by + bh, 0xFFA07830);
                g.fill(bx, by, bx + 1, by + bh, 0xFFE8C060);
                g.fill(bx + bw - 1, by, bx + bw, by + bh, 0xFFA07830);
                CleanFont.drawCentered(g, font, btn, bx + bw / 2F, by + (bh - lineH) / 2F + (size == 0 ? 0.5F : 1F), 0xFFFFF0C8, fs, false, 0);
                if (live) BUTTONS.add(new int[]{bx, by, bw, bh, i});
            }
            y += ch + GAP;
        }
    }

    private static String fmt(double v) {
        return v == Math.rint(v) ? String.valueOf((int) v) : String.valueOf(v);
    }

    public static boolean click(double mx, double my) {
        for (int[] b : BUTTONS) {
            if (mx >= b[0] && mx <= b[0] + b[2] && my >= b[1] && my <= b[1] + b[3] && b[4] < NOTES.size()) {
                Note n = NOTES.remove(b[4]);
                clicksForTest++;
                ClientCmd.send("outbid".equals(n.kind) && n.lot > 0 ? "rtshop auction open lot " + n.lot : "rtshop auction open box");
                return true;
            }
        }
        return false;
    }

    @SubscribeEvent
    public static void onMouse(ScreenEvent.MouseButtonPressed.Pre event) {
        try {
            onMouse$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("AuctionNotes.onMouse", rtshop$t);
        }
    }

    private static void onMouse$safe(ScreenEvent.MouseButtonPressed.Pre event) {
        if (event.getScreen() instanceof ChatScreen && event.getButton() == 0 && click(event.getMouseX(), event.getMouseY())) event.setCanceled(true);
    }
}
