package com.rtshop.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.nbt.TagParser;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;

import java.util.HashMap;
import java.util.Map;

/**
 * 4.5.0 서버 경매 화면 (「다 · 경매대형」, docs/design/w6/auction_1_screen.png 의 셋째): 붉은 휘장 · 경매인 · 받침대 위의 물건 · 현재가 · 최고 입찰 ·
 * 남은 시간 고리 (「하나 · 둘 ·」) · [+1,000] [+5,000] [직접] · 다음 물건 · 입찰 기록. 서버 ServerAuction (StoryPacket AUCTION_LIVE, 1초마다).
 */
public class AuctionStageScreen extends Screen {
    private static final int W = 300, H = 236;
    private JsonObject data;
    private long gotAt;
    private int fx, fy;
    private EditBox custom;
    private final Map<String, ItemStack> stacks = new HashMap<>();
    public static volatile int opensForTest, rendersForTest;
    /**
     * 4.10.11 (사용자 12-19 21:02 「서버 경매 창을 중간에 닫을 수 있게 해줘.」): 직접 닫은 때 (ms). 서버가 그만 보내기 전에 오고 있던 상태가 창을 다시 열지 않게,
     * 닫고 잠깐 (CLOSE_GUARD_MS) 은 받은 것으로 창을 열지 않는다.
     */
    private static volatile long closedAt;
    public static final long CLOSE_GUARD_MS = 2500;
    /** 서버가 경매를 끝내 닫는 중인가 (그때는 「나간다」 를 보내지 않는다). */
    private boolean byServer;
    public static volatile String lastCommandForTest = "";

    public AuctionStageScreen(JsonObject o) {
        super(Component.translatable("rtshop.auction.server"));
        data = o;
        gotAt = System.currentTimeMillis();
    }

    public static void receive(String json) {
        try {
            JsonObject o = JsonParser.parseString(json).getAsJsonObject();
            Minecraft mc = Minecraft.getInstance();
            boolean on = o.has("on") && o.get("on").getAsBoolean();
            if (mc.screen instanceof AuctionStageScreen s) {
                if (!on) {
                    s.byServer = true;
                    s.onClose();
                } else {
                    s.data = o;
                    s.gotAt = System.currentTimeMillis();
                }
            } else if (on) {
                // 4.10.11: 방금 직접 닫았으면 열지 않는다 (서버가 그만 보내기 전의 상태). 다른 화면을 보고 있을 때도 끼어들지 않는다 — 그 화면을 닫으면 다음 상태에 열린다.
                if (System.currentTimeMillis() - closedAt < CLOSE_GUARD_MS || mc.screen != null) return;
                opensForTest++;
                mc.setScreen(new AuctionStageScreen(o));
            }
        } catch (Exception e) {
            com.rtshop.util.Safe.report("AuctionStageScreen.receive", e);
        }
    }

    private static String tr(String key, Object... args) {
        return HudLang.tr(HudLang.storyCode(), key, args);
    }

    private ItemStack stack(String nbt) {
        return stacks.computeIfAbsent(nbt, k -> {
            try {
                return ItemStack.of(TagParser.parseTag(k));
            } catch (Exception e) {
                return ItemStack.EMPTY;
            }
        });
    }

    @Override
    protected void init() {
        fx = (width - W) / 2;
        fy = (height - H) / 2;
        custom = new EditBox(font, fx + W / 2 + 24, fy + 178, 70, 14, Component.empty());
        custom.setFilter(s -> s.matches("[0-9,]*"));
        custom.setMaxLength(12);
        custom.visible = false;
        addRenderableWidget(custom);
    }

    private double left() {
        double l = data.has("left") ? data.get("left").getAsDouble() : 0;
        return Math.max(0, l - (System.currentTimeMillis() - gotAt) / 1000.0);
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float partial) {
        rendersForTest++;
        renderBackground(g);
        g.fill(fx, fy, fx + W, fy + H, 0xF21A1410);
        g.fill(fx, fy, fx + W, fy + 1, 0xFFC8A050);
        g.fill(fx, fy + H - 1, fx + W, fy + H, 0xFFC8A050);
        g.fill(fx, fy, fx + 1, fy + H, 0xFFC8A050);
        g.fill(fx + W - 1, fy, fx + W, fy + H, 0xFFC8A050);
        // 붉은 휘장
        for (int i = 0; i < 7; i++) {
            int cx = fx + 8 + i * 42;
            g.fill(cx, fy + 6, cx + 20, fy + 44, 0xFF7A1C1C);
            g.fill(cx + 20, fy + 6, cx + 42, fy + 44, 0xFF5A1212);
        }
        String title = tr("rtshop.auction.stage_title", data.get("idx").getAsInt(), data.get("total").getAsInt());
        CleanFont.drawCentered(g, font, title, fx + W / 2F, fy + 12, 0xFFFAD678, CleanFont.Size.BODY, true, 0xAA000000);
        // 4.10.11: 닫기 (✕) — Esc 와 같다
        boolean overClose = Ui.inside(mx, my, fx + W - 17, fy + 3, 14, 14);
        g.fill(fx + W - 16, fy + 4, fx + W - 4, fy + 16, overClose ? 0xFFB03030 : 0xCC2A1410);
        g.drawString(font, "x", fx + W - 12, fy + 6, overClose ? 0xFFFFFFFF : 0xFFFAD678, false);
        // 경매인
        int ax = fx + 34, ay = fy + 72;
        g.fill(ax + 6, ay, ax + 18, ay + 10, 0xFFE0B890);        // 얼굴
        g.fill(ax + 6, ay - 3, ax + 18, ay, 0xFFF0F0F0);          // 흰 머리
        g.fill(ax + 9, ay + 4, ax + 11, ay + 6, 0xFF3A3A8A);
        g.fill(ax + 13, ay + 4, ax + 15, ay + 6, 0xFF3A3A8A);
        g.fill(ax + 2, ay + 10, ax + 22, ay + 34, 0xFF4A2A6A);    // 보랏빛 옷
        g.fill(ax - 4, ay + 34, ax + 28, ay + 48, 0xFF6A4424);    // 연단
        CleanFont.drawCentered(g, font, tr("rtshop.auction.auctioneer"), ax + 12, ay + 52, 0xFFD8C8A8, CleanFont.Size.SMALL, true, 0);
        // 받침대 위의 물건
        ItemStack s = stack(data.get("item").getAsString());
        int cx = fx + W / 2;
        g.fill(cx - 24, fy + 96, cx + 24, fy + 120, 0xFF5A5A5E);
        g.fill(cx - 32, fy + 118, cx + 32, fy + 124, 0xFF3A3A3E);
        g.pose().pushPose();
        g.pose().translate(cx - 16, fy + 62, 0);
        g.pose().scale(2F, 2F, 1F);
        AuctionScreen.icon(g, font, s, 0, 0);   // 4.5.2: 모르는 보스의 재료는 물음표
        g.renderItemDecorations(font, s, 0, 0);
        g.pose().popPose();
        CleanFont.drawCentered(g, font, s.getHoverName().getString() + (s.getCount() > 1 ? " ×" + s.getCount() : ""), cx, fy + 130, 0xFFF5ECDC, CleanFont.Size.BODY, true, 0);
        long price = data.get("price").getAsLong();
        CleanFont.drawCentered(g, font, price > 0 ? tr("rtshop.auction.stage_price", Ui.num(price)) : tr("rtshop.auction.stage_start", Ui.num(data.get("start").getAsLong())),
                cx, fy + 144, 0xFFFAD678, CleanFont.Size.BODY, true, 0);
        String top = data.get("top").getAsString();
        if (!top.isEmpty()) CleanFont.drawCentered(g, font, data.get("topMe").getAsBoolean() ? tr("rtshop.auction.top_me") : tr("rtshop.auction.top_who", top),
                cx, fy + 158, data.get("topMe").getAsBoolean() ? 0xFF8CE68C : 0xFFD8C8A8, CleanFont.Size.SMALL, true, 0);
        // 남은 시간 고리
        double left = left(), total = Math.max(1, data.get("lotSecs").getAsDouble());
        int rx = fx + W - 52, ry = fy + 84, r = 22;
        ring(g, rx, ry, r, 0xFF3A2A20, 1.0);
        ring(g, rx, ry, r, left < 10 ? 0xFFE04A3A : 0xFFE8C060, Math.min(1, left / total));
        String clock = (int) left / 60 + ":" + String.format("%02d", (int) left % 60);
        CleanFont.drawCentered(g, font, clock, rx, ry - 4, 0xFFF5ECDC, CleanFont.Size.BODY, true, 0);
        String count = left < 3 ? tr("rtshop.auction.count3") : left < 6 ? tr("rtshop.auction.count2") : left < 9 ? tr("rtshop.auction.count1") : "";
        CleanFont.drawCentered(g, font, count, rx, ry + r + 6, 0xFFE8C878, CleanFont.Size.SMALL, true, 0);
        // 단추
        int by = fy + 176;
        button(g, mx, my, cx - 140, by, 56, 18, "+1,000");
        button(g, mx, my, cx - 80, by, 56, 18, "+5,000");
        button(g, mx, my, cx - 20, by, 40, 18, tr("rtshop.auction.stage_custom"));
        if (custom.visible) button(g, mx, my, cx + 98, by, 44, 18, tr("rtshop.auction.bid"));
        CleanFont.draw(g, font, tr("rtshop.auction.wallet", Ui.num(data.get("wallet").getAsLong())), fx + 10, fy + 200, 0xFFB0A088, CleanFont.Size.SMALL, true, 0);
        // 다음 물건 · 입찰 기록
        StringBuilder next = new StringBuilder();
        for (JsonElement e : data.getAsJsonArray("next")) {
            ItemStack n = stack(e.getAsString());
            if (next.length() > 0) next.append(" · ");
            next.append(n.getHoverName().getString()).append(n.getCount() > 1 ? " ×" + n.getCount() : "");
        }
        if (next.length() > 0) CleanFont.draw(g, font, Ui.clip(font, tr("rtshop.auction.stage_next", next), W - 20), fx + 10, fy + 212, 0xFFB0A088, CleanFont.Size.SMALL, true, 0);
        StringBuilder log = new StringBuilder();
        JsonArray la = data.getAsJsonArray("log");
        for (int i = 0; i < la.size() && i < 4; i++) {
            JsonArray x = la.get(i).getAsJsonArray();
            if (log.length() > 0) log.append(" · ");
            log.append(x.get(0).getAsString()).append(' ').append(Ui.num(x.get(1).getAsLong()));
        }
        if (log.length() > 0) CleanFont.draw(g, font, Ui.clip(font, tr("rtshop.auction.stage_log", log), W - 20), fx + 10, fy + 223, 0xFFB0A088, CleanFont.Size.SMALL, true, 0);
        super.render(g, mx, my, partial);
        if (Ui.inside(mx, my, cx - 16, fy + 62, 32, 32) && !s.isEmpty()) g.renderTooltip(font, s, mx, my);
    }

    private static void ring(GuiGraphics g, int cx, int cy, int r, int color, double frac) {
        int steps = 96;
        for (int i = 0; i < steps * frac; i++) {
            double a = -Math.PI / 2 + 2 * Math.PI * i / steps;
            for (int t = 0; t < 4; t++) {
                int x = (int) Math.round(cx + Math.cos(a) * (r - t)), y = (int) Math.round(cy + Math.sin(a) * (r - t));
                g.fill(x, y, x + 1, y + 1, color);
            }
        }
    }

    private void button(GuiGraphics g, int mx, int my, int x, int y, int w, int h, String label) {
        boolean hov = Ui.inside(mx, my, x, y, w, h);
        g.fill(x, y, x + w, y + h, hov ? 0xFF8A6430 : 0xFF4A3418);
        g.fill(x, y, x + w, y + 1, 0xFFE8C060);
        g.fill(x, y + h - 1, x + w, y + h, 0xFFA07830);
        g.fill(x, y, x + 1, y + h, 0xFFE8C060);
        g.fill(x + w - 1, y, x + w, y + h, 0xFFA07830);
        CleanFont.drawCentered(g, font, label, x + w / 2F, y + (h - 8) / 2F, 0xFFFFF0C8, CleanFont.Size.SMALL, true, 0);
    }

    private void bid(long amount) {
        lastCommandForTest = "rtshop auction livebid " + amount;
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
        ClientCmd.send(lastCommandForTest);
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (super.mouseClicked(mx, my, button)) return true;
        if (button != 0 || data == null) return false;
        if (Ui.inside(mx, my, fx + W - 17, fy + 3, 14, 14)) {
            // 4.10.11: ✕ — 창을 닫는다
            Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
            onClose();
            return true;
        }
        int cx = fx + W / 2, by = fy + 176;
        long base = Math.max(data.get("price").getAsLong(), data.get("start").getAsLong());
        long min = data.get("min").getAsLong();
        if (Ui.inside(mx, my, cx - 140, by, 56, 18)) {
            bid(Math.max(min, data.get("price").getAsLong() > 0 ? base + 1000 : base));
            return true;
        }
        if (Ui.inside(mx, my, cx - 80, by, 56, 18)) {
            bid(Math.max(min, data.get("price").getAsLong() > 0 ? base + 5000 : base + 4000));
            return true;
        }
        if (Ui.inside(mx, my, cx - 20, by, 40, 18)) {
            custom.visible = !custom.visible;
            if (custom.visible) custom.setValue(Long.toString(min));
            return true;
        }
        if (custom.visible && Ui.inside(mx, my, cx + 98, by, 44, 18)) {
            try {
                bid(Long.parseLong(custom.getValue().replace(",", "").trim()));
            } catch (NumberFormatException ignored) {
            }
            return true;
        }
        return false;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    /**
     * 4.10.11: Esc 나 ✕ 로 닫으면 서버에 「그만 본다」 고 알린다 (`/rtshop auction leave`) — 알리지 않으면 1초 뒤의 상태가 창을 다시 열었다.
     * 경매는 계속되고 낸 입찰도 그대로다. 채팅의 [다시 보기] 나 `/rtshop auction live` 로 다시 연다.
     */
    @Override
    public void onClose() {
        if (!byServer) {
            closedAt = System.currentTimeMillis();
            lastCommandForTest = "rtshop auction leave";
            ClientCmd.send(lastCommandForTest);
        }
        super.onClose();
    }

    /** 점검용: 「방금 닫음」 을 잊는다. */
    public static void forgetCloseForTest() {
        closedAt = 0;
    }

    /** 점검용: +1,000 단추를 누른다. */
    public void plusForTest() {
        mouseClicked(fx + W / 2 - 112, fy + 180, 0);
    }
}
