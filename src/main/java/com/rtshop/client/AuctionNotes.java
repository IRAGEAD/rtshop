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
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.List;

/**
 * 4.5.0 경매 알림 쪽지 (docs/design/w6/auction_2_notice.png — 어느 화면을 고르셔도 같음): 오른쪽 위에 잠깐 (8초) 뜨는 쪽지, 많아야 넷.
 * 밀림 (붉은 띠 · [다시 입찰]) · 낙찰! (초록 · [낙찰함]) · 팔렸습니다 (금빛 — 수수료 뺀 금액) · 유찰 (회색 · [낙찰함]). 채팅 창을 열면 단추를 누를 수 있다.
 * 채팅에도 한 줄 (서버 Auction.note), 접속하지 않은 동안 생긴 일은 다음 접속 때 모아서.
 */
@Mod.EventBusSubscriber(modid = RtShop.MODID, value = Dist.CLIENT)
public final class AuctionNotes {
    private AuctionNotes() {
    }

    private record Note(String kind, ItemStack item, long price, String other, long net, long lot, double fee, long at) {
    }

    private static final List<Note> NOTES = new ArrayList<>();
    private static final long SHOW_MS = 8000;
    private static final List<int[]> BUTTONS = new ArrayList<>();   // {x, y, w, h, index}
    public static volatile int receivedForTest, clicksForTest;
    public static volatile boolean frozenForTest;

    public static void receive(String json) {
        try {
            JsonObject o = JsonParser.parseString(json).getAsJsonObject();
            ItemStack it;
            try {
                it = ItemStack.of(TagParser.parseTag(o.get("item").getAsString()));
            } catch (Exception e) {
                it = ItemStack.EMPTY;
            }
            NOTES.add(0, new Note(o.get("kind").getAsString(), it, o.get("price").getAsLong(), o.get("other").getAsString(), o.get("net").getAsLong(),
                    o.get("lot").getAsLong(), o.has("fee") ? o.get("fee").getAsDouble() : 5, System.currentTimeMillis()));
            while (NOTES.size() > 4) NOTES.remove(NOTES.size() - 1);
            receivedForTest++;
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

    public static void render(GuiGraphics g, int w, int h) {
        Minecraft mc = Minecraft.getInstance();
        BUTTONS.clear();
        if (NOTES.isEmpty() || mc.options.hideGui) return;
        long now = System.currentTimeMillis();
        if (!frozenForTest) NOTES.removeIf(n -> now - n.at > SHOW_MS);
        Font font = mc.font;
        int cw = Math.min(220, w / 2 - 10), x = w - cw - 6, y = 6;
        boolean chat = mc.screen instanceof ChatScreen;
        // 4.5.1: 오른쪽의 다른 표시 (Gold · PvP 상자 — 아이템 그림을 깊이 있게 그림) 에 가리지 않게 위로 띄움
        g.pose().pushPose();
        g.pose().translate(0, 0, 400);
        try {
            drawCards(g, font, x, y, cw, chat);
        } finally {
            g.pose().popPose();
        }
    }

    private static void drawCards(GuiGraphics g, Font font, int x, int y, int cw, boolean chat) {
        for (int i = 0; i < NOTES.size(); i++) {
            Note n = NOTES.get(i);
            int ch = 30;
            int edge = switch (n.kind) {
                case "outbid" -> 0xFFC83A2A;
                case "won" -> 0xFF4AB04A;
                case "sold" -> 0xFFE8C060;
                default -> 0xFF8A8A8A;
            };
            g.fill(x, y, x + cw, y + ch, 0xE81C140E);
            g.fill(x, y, x + cw, y + 1, 0xFF8A6A3A);
            g.fill(x, y + ch - 1, x + cw, y + ch, 0xFF8A6A3A);
            g.fill(x + cw - 1, y, x + cw, y + ch, 0xFF8A6A3A);
            g.fill(x, y, x + 3, y + ch, edge);
            if (!n.item.isEmpty()) g.renderItem(n.item, x + 7, y + 7);
            String name = n.item.isEmpty() ? "" : n.item.getHoverName().getString() + (n.item.getCount() > 1 ? " ×" + n.item.getCount() : "");
            String head = tr("rtshop.auction.card_" + n.kind), sub = switch (n.kind) {
                case "outbid" -> tr("rtshop.auction.card_outbid_sub", name, Ui.num(n.price), n.other);
                case "won" -> tr("rtshop.auction.card_won_sub", name, Ui.num(n.price));
                case "sold" -> tr("rtshop.auction.card_sold_sub", name, Ui.num(n.price), fmt(n.fee), Ui.num(n.net));
                default -> tr("rtshop.auction.card_expired_sub", name);
            };
            String btn = switch (n.kind) {
                case "outbid" -> n.lot > 0 ? tr("rtshop.auction.rebid") : "";
                case "sold" -> "";
                default -> tr("rtshop.auction.box");
            };
            int bw = btn.isEmpty() ? 0 : Math.round(CleanFont.width(font, btn, CleanFont.Size.SMALL, true)) + 12;
            CleanFont.draw(g, font, head, x + 28, y + 4, 0xFFFAD678, CleanFont.Size.BODY, true, 0xAA000000);
            CleanFont.draw(g, font, Ui.clip(font, sub, cw - 34 - bw), x + 28, y + 17, 0xFFE6DCC8, CleanFont.Size.SMALL, true, 0xAA000000);
            if (bw > 0) {
                int bx = x + cw - bw - 6, by = y + 8;
                g.fill(bx, by, bx + bw, by + 14, chat ? 0xFF6A4A1E : 0xFF4A3418);
                g.fill(bx, by, bx + bw, by + 1, 0xFFE8C060);
                g.fill(bx, by + 13, bx + bw, by + 14, 0xFFA07830);
                g.fill(bx, by, bx + 1, by + 14, 0xFFE8C060);
                g.fill(bx + bw - 1, by, bx + bw, by + 14, 0xFFA07830);
                CleanFont.drawCentered(g, font, btn, bx + bw / 2F, by + 3, 0xFFFFF0C8, CleanFont.Size.SMALL, true, 0);
                BUTTONS.add(new int[]{bx, by, bw, 14, i});
            }
            y += ch + 4;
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
