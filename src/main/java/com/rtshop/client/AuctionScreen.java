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

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 4.5.0 경매장 (사용자 12-10 13:21 고른 「가 · 목록형」, docs/design/w6/auction_1_screen.png): 위 = 갈래 (모두 · 무기 · 갑옷 · 재료 · 내 경매 · 낙찰함),
 * 왼쪽 = 물건 줄 (이름 · 판 사람 · 현재가 · 즉시 구매가 · 남은 시간 · 입찰 수), 오른쪽 = 고른 물건의 입찰 판 (내 입찰 · +5% · +10% · [입찰] · [즉시 구매]) ·
 * [+ 내 물건 올리기] (가방에서 고르고 시작가 · 즉시 구매가 · 기간). 낙찰함에서 받기. 단추는 명령으로 (/rtshop auction …), 서버가 새 내용을 보내면 그대로 바뀐다.
 */
public class AuctionScreen extends Screen {
    private static final String[] TABS = {"all", "weapon", "armor", "material", "mine", "box"};
    private static final int ROW = 26;
    private JsonObject data;
    private long gotAt, serverNow;
    private String tab = "all";
    private long sel;
    private int scroll;
    private boolean posting;
    private int postSlot = -1, postHours = -1;
    private EditBox bidBox, startBox, buyoutBox;
    private int fx, fy, W, H, listW;
    private final Map<String, ItemStack> stacks = new HashMap<>();
    private int refreshTicks;
    /** 점검용 */
    public static volatile int opensForTest, rendersForTest;
    /** 점검용: 물음표로 그린 수 (모르는 보스의 재료). */
    public static volatile int maskedDrawnForTest;

    /**
     * 4.5.2 (사용자 12-10 20:51 「가 · 가려 보이기」): 서버가 모르는 보스의 재료를 표 (AuctionSpoil.TAG) 를 단 종이로 보내면, 아이콘 대신 물음표 칸을 그린다.
     * 경매장 · 서버 경매 화면 · 알림 쪽지가 함께 쓴다.
     */
    public static void icon(GuiGraphics g, net.minecraft.client.gui.Font font, ItemStack s, int x, int y) {
        if (!com.rtshop.auction.AuctionSpoil.masked(s)) {
            g.renderItem(s, x, y);
            return;
        }
        maskedDrawnForTest++;
        g.fill(x + 1, y + 1, x + 15, y + 15, 0xFF2C2038);
        g.fill(x + 1, y + 1, x + 15, y + 2, 0xFF9A7AC8);
        g.fill(x + 1, y + 14, x + 15, y + 15, 0xFF5A4478);
        g.fill(x + 1, y + 1, x + 2, y + 15, 0xFF9A7AC8);
        g.fill(x + 14, y + 1, x + 15, y + 15, 0xFF5A4478);
        g.drawString(font, "?", x + 8 - font.width("?") / 2, y + 4, 0xFFF0E0FF, true);
    }
    public static volatile String lastCommandForTest = "";

    public AuctionScreen(JsonObject o) {
        super(Component.translatable("rtshop.auction.title"));
        set(o);
    }

    public static void receive(String json) {
        try {
            JsonObject o = JsonParser.parseString(json).getAsJsonObject();
            Minecraft mc = Minecraft.getInstance();
            if (mc.screen instanceof AuctionScreen s) s.set(o);
            else {
                opensForTest++;
                mc.setScreen(new AuctionScreen(o));
            }
        } catch (Exception e) {
            com.rtshop.util.Safe.report("AuctionScreen.receive", e);
        }
    }

    private void set(JsonObject o) {
        data = o;
        gotAt = System.currentTimeMillis();
        serverNow = o.has("now") ? o.get("now").getAsLong() : gotAt;
        String t = o.has("tab") ? o.get("tab").getAsString() : "all";
        if (o.has("focus") && o.get("focus").getAsLong() > 0) {
            sel = o.get("focus").getAsLong();
            tab = "all";
            posting = false;
        } else if (!t.equals("all") || tab == null) tab = t;
        if ("mine".equals(t) && posting && o.has("lots")) posting = false;   // 올리기를 마치면 내 경매로
        if (sel != 0 && lot(sel) == null) sel = 0;
        if (bidBox != null && sel != 0) bidBox.setValue(Long.toString(minBid(lot(sel))));
    }

    static String tr(String key, Object... args) {
        return HudLang.tr(HudLang.storyCode(), key, args);
    }

    private ItemStack stack(String nbt) {
        if (nbt == null || nbt.isEmpty()) return ItemStack.EMPTY;
        return stacks.computeIfAbsent(nbt, k -> {
            try {
                return ItemStack.of(TagParser.parseTag(k));
            } catch (Exception e) {
                return ItemStack.EMPTY;
            }
        });
    }

    private JsonObject lot(long id) {
        if (data == null || !data.has("lots")) return null;
        for (JsonElement e : data.getAsJsonArray("lots")) if (e.getAsJsonObject().get("id").getAsLong() == id) return e.getAsJsonObject();
        return null;
    }

    private List<JsonObject> rows() {
        List<JsonObject> out = new ArrayList<>();
        if (data == null) return out;
        if ("box".equals(tab)) {
            for (JsonElement e : data.getAsJsonArray("box")) out.add(e.getAsJsonObject());
            return out;
        }
        for (JsonElement e : data.getAsJsonArray("lots")) {
            JsonObject l = e.getAsJsonObject();
            boolean mine = l.get("mine").getAsBoolean();
            if ("mine".equals(tab) ? !mine : !"all".equals(tab) && !tab.equals(l.get("cat").getAsString())) continue;
            out.add(l);
        }
        return out;
    }

    private long minBid(JsonObject l) {
        return l == null ? 0 : l.get("next").getAsLong();
    }

    private long left(JsonObject l) {
        long now = serverNow + (System.currentTimeMillis() - gotAt);
        return Math.max(0, l.get("ends").getAsLong() - now);
    }

    private static String time(long ms) {
        long s = ms / 1000;
        if (s >= 3600) return tr("rtshop.auction.left_h", s / 3600, (s % 3600) / 60);
        if (s >= 600) return tr("rtshop.auction.left_m", s / 60);
        return tr("rtshop.auction.left_ms", s / 60, s % 60);
    }

    private static long num(EditBox b) {
        try {
            return Long.parseLong(b.getValue().replace(",", "").trim());
        } catch (Exception e) {
            return 0;
        }
    }

    private void cmd(String c) {
        lastCommandForTest = c;
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
        ClientCmd.send(c);
    }

    @Override
    protected void init() {
        W = Math.min(440, width - 16);
        H = Math.min(262, height - 16);
        fx = (width - W) / 2;
        fy = (height - H) / 2;
        listW = Math.round(W * 0.62F);
        int px = fx + listW + 14, pw = W - listW - 22;
        bidBox = new EditBox(font, px + 4, fy + 120, pw - 8, 14, Component.empty());
        bidBox.setFilter(s -> s.matches("[0-9,]*"));
        bidBox.setMaxLength(13);
        startBox = new EditBox(font, px + 64, fy + 150, pw - 68, 12, Component.empty());
        startBox.setFilter(s -> s.matches("[0-9,]*"));
        buyoutBox = new EditBox(font, px + 64, fy + 166, pw - 68, 12, Component.empty());
        buyoutBox.setFilter(s -> s.matches("[0-9,]*"));
        addRenderableWidget(bidBox);
        addRenderableWidget(startBox);
        addRenderableWidget(buyoutBox);
        if (sel != 0) bidBox.setValue(Long.toString(minBid(lot(sel))));
        boxesVisible();
    }

    private void boxesVisible() {
        JsonObject l = sel == 0 ? null : lot(sel);
        boolean canBid = !posting && l != null && !l.get("mine").getAsBoolean() && !"box".equals(tab);
        bidBox.visible = canBid;
        startBox.visible = buyoutBox.visible = posting && postSlot >= 0;
    }

    @Override
    public void tick() {
        super.tick();
        if (++refreshTicks % 100 == 0) ClientCmd.send("rtshop auction open " + tab);   // 5초마다 새로 (다른 사람의 입찰 · 남은 시간)
        boxesVisible();
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float partial) {
        rendersForTest++;
        renderBackground(g);
        g.fill(fx, fy, fx + W, fy + H, 0xF21C140E);
        frame(g, fx, fy, W, H, 0xFFC8A050);
        frame(g, fx + 3, fy + 3, W - 6, H - 6, 0xFF5A4424);
        CleanFont.draw(g, font, tr("rtshop.auction.title"), fx + 10, fy + 9, 0xFFFAD678, CleanFont.Size.BIG, true, 0xAA000000);
        // 갈래
        int tx = fx + 66;
        for (String t : TABS) {
            String label = tr("rtshop.auction.tab." + t);
            if ("mine".equals(t) && data != null) label += " " + data.get("mineCount").getAsInt() + "/" + data.getAsJsonObject("cfg").get("max").getAsInt();
            if ("box".equals(t) && data != null && data.getAsJsonArray("box").size() > 0) label += " " + data.getAsJsonArray("box").size();
            int tw = Math.round(CleanFont.width(font, label, CleanFont.Size.SMALL, true)) + 10;
            boolean on = t.equals(tab), hov = Ui.inside(mx, my, tx, fy + 8, tw, 14);
            g.fill(tx, fy + 8, tx + tw, fy + 22, on ? 0xFF8A6430 : hov ? 0xFF4E3A20 : 0xFF33261A);
            CleanFont.drawCentered(g, font, label, tx + tw / 2F, fy + 11, on ? 0xFFFFF0C8 : 0xFFD8C8A8, CleanFont.Size.SMALL, true, 0xAA000000);
            tx += tw + 3;
        }
        drawList(g, mx, my);
        drawPanel(g, mx, my);
        super.render(g, mx, my, partial);
        // 물건 설명 (아이콘 위)
        ItemStack hover = hovered(mx, my);
        if (!hover.isEmpty()) g.renderTooltip(font, hover, mx, my);
    }

    private static void frame(GuiGraphics g, int x, int y, int w, int h, int c) {
        g.fill(x, y, x + w, y + 1, c);
        g.fill(x, y + h - 1, x + w, y + h, c);
        g.fill(x, y, x + 1, y + h, c);
        g.fill(x + w - 1, y, x + w, y + h, c);
    }

    private int listTop() {
        return fy + 40;
    }

    private int visibleRows() {
        return Math.max(1, (fy + H - 10 - listTop()) / (ROW + 2));
    }

    private void drawList(GuiGraphics g, int mx, int my) {
        int x = fx + 8, y0 = fy + 28;
        boolean box = "box".equals(tab);
        if (!box) {
            CleanFont.draw(g, font, tr("rtshop.auction.col_item"), x + 4, y0, 0xFFE8C878, CleanFont.Size.SMALL, true, 0);
            CleanFont.draw(g, font, tr("rtshop.auction.col_price"), x + listW * 0.52F, y0, 0xFFE8C878, CleanFont.Size.SMALL, true, 0);
            CleanFont.drawRight(g, font, tr("rtshop.auction.col_left"), x + listW - 6, y0, 0xFFE8C878, CleanFont.Size.SMALL, true, 0);
        } else if (data != null && data.getAsJsonArray("box").size() > 0) {
            int bw = 70, bx = x + listW - bw - 4;
            boolean h = Ui.inside(mx, my, bx, y0 - 3, bw, 13);
            g.fill(bx, y0 - 3, bx + bw, y0 + 10, h ? 0xFF7A5A26 : 0xFF4A3418);
            frame(g, bx, y0 - 3, bw, 13, 0xFFE8C060);
            CleanFont.drawCentered(g, font, tr("rtshop.auction.claim_all"), bx + bw / 2F, y0 - 1, 0xFFFFF0C8, CleanFont.Size.SMALL, true, 0);
        }
        List<JsonObject> rows = rows();
        int n = visibleRows();
        scroll = Math.max(0, Math.min(scroll, Math.max(0, rows.size() - n)));
        if (rows.isEmpty()) {
            CleanFont.drawCentered(g, font, tr(box ? "rtshop.auction.box_empty" : "mine".equals(tab) ? "rtshop.auction.mine_empty" : "rtshop.auction.empty"),
                    x + listW / 2F, listTop() + 40, 0xFFB8A888, CleanFont.Size.BODY, true, 0);
            return;
        }
        for (int i = 0; i < n && scroll + i < rows.size(); i++) {
            JsonObject r = rows.get(scroll + i);
            int y = listTop() + i * (ROW + 2);
            if (box) drawBoxRow(g, r, x, y, mx, my);
            else drawLotRow(g, r, x, y, mx, my);
        }
        if (rows.size() > n) {
            int sh = fy + H - 10 - listTop(), th = Math.max(10, sh * n / rows.size()), ty = listTop() + (sh - th) * scroll / Math.max(1, rows.size() - n);
            g.fill(x + listW + 1, listTop(), x + listW + 3, listTop() + sh, 0x40FFFFFF);
            g.fill(x + listW + 1, ty, x + listW + 3, ty + th, 0xFFC8A050);
        }
    }

    private void drawLotRow(GuiGraphics g, JsonObject l, int x, int y, int mx, int my) {
        long id = l.get("id").getAsLong();
        boolean on = id == sel, hov = Ui.inside(mx, my, x, y, listW, ROW);
        g.fill(x, y, x + listW, y + ROW, on ? 0xFF6A4A22 : hov ? 0xFF3E2E1C : 0xFF2A2016);
        if (on) frame(g, x, y, listW, ROW, 0xFFE8C060);
        ItemStack s = stack(l.get("item").getAsString());
        icon(g, font, s, x + 4, y + 5);
        String name = s.getHoverName().getString() + (s.getCount() > 1 ? " ×" + s.getCount() : "");
        CleanFont.draw(g, font, Ui.clip(font, name, Math.round(listW * 0.52F) - 30), x + 24, y + 3, 0xFFF5ECDC, CleanFont.Size.BODY, true, 0);
        String seller = l.get("mine").getAsBoolean() ? tr("rtshop.auction.me") : l.get("seller").getAsString();
        CleanFont.draw(g, font, Ui.clip(font, seller, Math.round(listW * 0.5F) - 30), x + 24, y + 15, 0xFFB0A088, CleanFont.Size.SMALL, true, 0);
        long price = l.get("price").getAsLong(), start = l.get("start").getAsLong(), buy = l.get("buyout").getAsLong();
        float px = x + listW * 0.52F;
        CleanFont.draw(g, font, Ui.num(price > 0 ? price : start) + " G", px, y + 3, l.get("top").getAsBoolean() ? 0xFF8CE68C : 0xFFFAD678, CleanFont.Size.BODY, true, 0);
        CleanFont.draw(g, font, buy > 0 ? tr("rtshop.auction.buyout_short", Ui.num(buy)) : tr("rtshop.auction.no_buyout_short"), px, y + 15, 0xFFB0A088, CleanFont.Size.SMALL, true, 0);
        long left = left(l);
        CleanFont.drawRight(g, font, time(left), x + listW - 6, y + 3, left < 3_600_000L ? 0xFFFF7A6A : 0xFFE6DCC8, CleanFont.Size.BODY, true, 0);
        CleanFont.drawRight(g, font, tr("rtshop.auction.bids", l.get("bids").getAsInt()), x + listW - 6, y + 15, 0xFFB0A088, CleanFont.Size.SMALL, true, 0);
    }

    private void drawBoxRow(GuiGraphics g, JsonObject b, int x, int y, int mx, int my) {
        g.fill(x, y, x + listW, y + ROW, 0xFF2A2016);
        String kind = b.get("kind").getAsString();
        ItemStack s = b.has("item") ? stack(b.get("item").getAsString()) : b.has("ref") ? stack(b.get("ref").getAsString()) : ItemStack.EMPTY;
        if (!s.isEmpty()) icon(g, font, s, x + 4, y + 5);
        String name = s.isEmpty() ? "" : s.getHoverName().getString() + (s.getCount() > 1 ? " ×" + s.getCount() : "");
        String head = tr("rtshop.auction.box_" + kind);
        CleanFont.draw(g, font, Ui.clip(font, head + " — " + name, listW - 100), x + 24, y + 3, 0xFFF5ECDC, CleanFont.Size.BODY, true, 0);
        String sub = switch (kind) {
            case "sold" -> tr("rtshop.auction.box_sold_sub", Ui.num(b.get("price").getAsLong()), Ui.num(b.get("gold").getAsLong()));
            case "won", "server" -> tr("rtshop.auction.box_won_sub", Ui.num(b.get("price").getAsLong()));
            default -> tr("rtshop.auction.box_back_sub");
        };
        CleanFont.draw(g, font, Ui.clip(font, sub, listW - 100), x + 24, y + 15, 0xFFB0A088, CleanFont.Size.SMALL, true, 0);
        int bw = 44, bx = x + listW - bw - 6, by = y + 6;
        boolean h = Ui.inside(mx, my, bx, by, bw, 14);
        g.fill(bx, by, bx + bw, by + 14, h ? 0xFF7A5A26 : 0xFF4A3418);
        frame(g, bx, by, bw, 14, 0xFFE8C060);
        CleanFont.drawCentered(g, font, tr("rtshop.auction.claim"), bx + bw / 2F, by + 3, 0xFFFFF0C8, CleanFont.Size.SMALL, true, 0);
    }

    private int px() {
        return fx + listW + 14;
    }

    private int pw() {
        return W - listW - 22;
    }

    private void drawPanel(GuiGraphics g, int mx, int my) {
        int x = px(), w = pw(), y = fy + 28, h = H - 36;
        g.fill(x, y, x + w, y + h, 0xFF241A12);
        if (posting) {
            drawPost(g, mx, my, x, y, w, h);
            return;
        }
        JsonObject l = sel == 0 || "box".equals(tab) ? null : lot(sel);
        if (l == null) {
            CleanFont.drawCentered(g, font, tr("rtshop.auction.pick"), x + w / 2F, y + 50, 0xFFB8A888, CleanFont.Size.SMALL, true, 0);
        } else {
            ItemStack s = stack(l.get("item").getAsString());
            g.pose().pushPose();
            g.pose().translate(x + w / 2F - 16, y + 8, 0);
            g.pose().scale(2F, 2F, 1F);
            icon(g, font, s, 0, 0);
            g.renderItemDecorations(font, s, 0, 0);
            g.pose().popPose();
            CleanFont.drawCentered(g, font, Ui.clip(font, s.getHoverName().getString(), w - 8), x + w / 2F, y + 46, 0xFFF5ECDC, CleanFont.Size.BODY, true, 0);
            long price = l.get("price").getAsLong();
            CleanFont.draw(g, font, tr("rtshop.auction.now_price"), x + 6, y + 62, 0xFFD8C8A8, CleanFont.Size.SMALL, true, 0);
            CleanFont.drawRight(g, font, Ui.num(price > 0 ? price : l.get("start").getAsLong()) + " G", x + w - 6, y + 61, 0xFFFAD678, CleanFont.Size.BODY, true, 0);
            String who = price > 0 ? (l.get("top").getAsBoolean() ? tr("rtshop.auction.top_me") : tr("rtshop.auction.top_who", l.get("bidder").getAsString())) : tr("rtshop.auction.no_bids");
            CleanFont.draw(g, font, Ui.clip(font, who, w - 12), x + 6, y + 74, l.get("top").getAsBoolean() ? 0xFF8CE68C : 0xFFB0A088, CleanFont.Size.SMALL, true, 0);
            if (l.get("mine").getAsBoolean()) {
                boolean canCancel = l.get("bids").getAsInt() == 0;
                if (canCancel) button(g, mx, my, x + 6, y + 92, w - 12, 16, tr("rtshop.auction.cancel"), true);
                else CleanFont.draw(g, font, tr("rtshop.auction.cannot_cancel"), x + 6, y + 94, 0xFFB0A088, CleanFont.Size.SMALL, true, 0);
            } else {
                CleanFont.draw(g, font, tr("rtshop.auction.my_bid"), x + 6, y + 82, 0xFFD8C8A8, CleanFont.Size.SMALL, true, 0);
                int hw = (w - 16) / 2;
                button(g, mx, my, x + 6, y + 110, hw, 13, "+5%", true);
                button(g, mx, my, x + 10 + hw, y + 110, hw, 13, "+10%", true);
                button(g, mx, my, x + 6, y + 128, w - 12, 18, tr("rtshop.auction.bid"), true);
                long buy = l.get("buyout").getAsLong();
                if (buy > 0) button(g, mx, my, x + 6, y + 150, w - 12, 14, tr("rtshop.auction.buy_now", Ui.num(buy)), true);
                CleanFont.draw(g, font, Ui.clip(font, tr("rtshop.auction.snipe_note", data.getAsJsonObject("cfg").get("snipe").getAsInt() / 60), w - 10), x + 6, y + 170,
                        0xFFB0A088, CleanFont.Size.SMALL, true, 0);
            }
        }
        CleanFont.draw(g, font, tr("rtshop.auction.wallet", Ui.num(data == null ? 0 : data.get("wallet").getAsLong())), x + 6, y + h - 40, 0xFFE6DCC8, CleanFont.Size.SMALL, true, 0);
        button(g, mx, my, x + 6, y + h - 24, w - 12, 18, tr("rtshop.auction.post_open"), true);
    }

    private void drawPost(GuiGraphics g, int mx, int my, int x, int y, int w, int h) {
        CleanFont.draw(g, font, tr("rtshop.auction.post_pick"), x + 6, y + 4, 0xFFFAD678, CleanFont.Size.SMALL, true, 0);
        Minecraft mc = Minecraft.getInstance();
        int cell = Math.min(16, (w - 12) / 9), gx = x + (w - cell * 9) / 2, gy = y + 16;
        for (int i = 0; i < 36 && mc.player != null; i++) {
            int slot = i < 27 ? i + 9 : i - 27;   // 위 세 줄 = 가방, 맨 아래 = 핫바
            int cx = gx + (i % 9) * cell, cy = gy + (i / 9) * cell + (i >= 27 ? 3 : 0);
            ItemStack s = mc.player.getInventory().items.get(slot);
            g.fill(cx, cy, cx + cell - 1, cy + cell - 1, slot == postSlot ? 0xFF8A6430 : 0xFF33261A);
            if (!s.isEmpty()) {
                g.pose().pushPose();
                g.pose().translate(cx, cy, 0);
                float k = (cell - 1) / 16F;
                g.pose().scale(k, k, 1);
                g.renderItem(s, 0, 0);
                g.renderItemDecorations(font, s, 0, 0);
                g.pose().popPose();
            }
        }
        int iy = gy + 4 * cell + 8;
        if (postSlot < 0) {
            CleanFont.draw(g, font, tr("rtshop.auction.post_hint"), x + 6, iy, 0xFFB0A088, CleanFont.Size.SMALL, true, 0);
        } else {
            JsonObject cfg = data.getAsJsonObject("cfg");
            startBox.setY(iy);
            buyoutBox.setY(iy + 16);
            CleanFont.draw(g, font, tr("rtshop.auction.start"), x + 6, iy + 2, 0xFFD8C8A8, CleanFont.Size.SMALL, true, 0);
            CleanFont.draw(g, font, tr("rtshop.auction.buyout"), x + 6, iy + 18, 0xFFD8C8A8, CleanFont.Size.SMALL, true, 0);
            JsonArray du = cfg.getAsJsonArray("durations");
            int bw = (w - 12 - (du.size() - 1) * 3) / Math.max(1, du.size());
            for (int i = 0; i < du.size(); i++) {
                int hrs = du.get(i).getAsInt();
                button(g, mx, my, x + 6 + i * (bw + 3), iy + 34, bw, 13, tr("rtshop.auction.hours", hrs), postHours == hrs);
            }
            long start = num(startBox);
            long fee = Math.max((long) Math.ceil(cfg.get("minFee").getAsDouble()), (long) Math.ceil(start * cfg.get("feePct").getAsDouble() / 100.0));
            CleanFont.draw(g, font, Ui.clip(font, tr("rtshop.auction.fee", Ui.num(fee), fmt(cfg.get("salePct").getAsDouble())), w - 10), x + 6, iy + 52, 0xFFB0A088,
                    CleanFont.Size.SMALL, true, 0);
            button(g, mx, my, x + 6, y + h - 44, w - 12, 16, tr("rtshop.auction.post"), postHours > 0 && start > 0);
        }
        button(g, mx, my, x + 6, y + h - 24, w - 12, 16, tr("rtshop.auction.post_back"), true);
    }

    private static String fmt(double v) {
        return v == Math.rint(v) ? String.valueOf((int) v) : String.valueOf(v);
    }

    private void button(GuiGraphics g, int mx, int my, int x, int y, int w, int h, String label, boolean on) {
        boolean hov = Ui.inside(mx, my, x, y, w, h);
        g.fill(x, y, x + w, y + h, on ? (hov ? 0xFF8A6430 : 0xFF5A4020) : 0xFF33261A);
        frame(g, x, y, w, h, on ? 0xFFE8C060 : 0xFF6A5030);
        CleanFont.drawCentered(g, font, Ui.clip(font, label, w - 4), x + w / 2F, y + (h - 8) / 2F, on ? 0xFFFFF0C8 : 0xFFA89878, CleanFont.Size.SMALL, true, 0);
    }

    private ItemStack hovered(int mx, int my) {
        if (posting) {
            Minecraft mc = Minecraft.getInstance();
            int x = px(), w = pw(), cell = Math.min(16, (w - 12) / 9), gx = x + (w - cell * 9) / 2, gy = fy + 28 + 16;
            for (int i = 0; i < 36 && mc.player != null; i++) {
                int slot = i < 27 ? i + 9 : i - 27;
                int cx = gx + (i % 9) * cell, cy = gy + (i / 9) * cell + (i >= 27 ? 3 : 0);
                if (Ui.inside(mx, my, cx, cy, cell - 1, cell - 1)) return mc.player.getInventory().items.get(slot);
            }
        }
        List<JsonObject> rows = rows();
        int x = fx + 8;
        for (int i = 0; i < visibleRows() && scroll + i < rows.size(); i++) {
            int y = listTop() + i * (ROW + 2);
            if (Ui.inside(mx, my, x + 4, y + 5, 16, 16)) {
                JsonObject r = rows.get(scroll + i);
                return r.has("item") ? stack(r.get("item").getAsString()) : r.has("ref") ? stack(r.get("ref").getAsString()) : ItemStack.EMPTY;
            }
        }
        return ItemStack.EMPTY;
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double delta) {
        scroll = Math.max(0, scroll - (int) Math.signum(delta));
        return true;
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (super.mouseClicked(mx, my, button)) return true;
        if (button != 0 || data == null) return false;
        // 갈래
        int tx = fx + 66;
        for (String t : TABS) {
            String label = tr("rtshop.auction.tab." + t);
            if ("mine".equals(t)) label += " " + data.get("mineCount").getAsInt() + "/" + data.getAsJsonObject("cfg").get("max").getAsInt();
            if ("box".equals(t) && data.getAsJsonArray("box").size() > 0) label += " " + data.getAsJsonArray("box").size();
            int tw = Math.round(CleanFont.width(font, label, CleanFont.Size.SMALL, true)) + 10;
            if (Ui.inside(mx, my, tx, fy + 8, tw, 14)) {
                tab = t;
                scroll = 0;
                posting = false;
                if ("box".equals(t)) sel = 0;
                return true;
            }
            tx += tw + 3;
        }
        int x = fx + 8;
        List<JsonObject> rows = rows();
        if ("box".equals(tab) && !rows.isEmpty() && Ui.inside(mx, my, x + listW - 74, fy + 25, 70, 13)) {
            cmd("rtshop auction claim");
            return true;
        }
        for (int i = 0; i < visibleRows() && scroll + i < rows.size(); i++) {
            int y = listTop() + i * (ROW + 2);
            JsonObject r = rows.get(scroll + i);
            if ("box".equals(tab)) {
                if (Ui.inside(mx, my, x + listW - 50, y + 6, 44, 14)) {
                    cmd("rtshop auction claim " + r.get("i").getAsInt());
                    return true;
                }
            } else if (Ui.inside(mx, my, x, y, listW, ROW)) {
                sel = r.get("id").getAsLong();
                posting = false;
                bidBox.setValue(Long.toString(minBid(r)));
                Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
                return true;
            }
        }
        return panelClick(mx, my);
    }

    private boolean panelClick(double mx, double my) {
        int x = px(), w = pw(), y = fy + 28, h = H - 36;
        if (posting) {
            Minecraft mc = Minecraft.getInstance();
            int cell = Math.min(16, (w - 12) / 9), gx = x + (w - cell * 9) / 2, gy = y + 16;
            for (int i = 0; i < 36 && mc.player != null; i++) {
                int slot = i < 27 ? i + 9 : i - 27;
                int cx = gx + (i % 9) * cell, cy = gy + (i / 9) * cell + (i >= 27 ? 3 : 0);
                if (Ui.inside(mx, my, cx, cy, cell - 1, cell - 1) && !mc.player.getInventory().items.get(slot).isEmpty()) {
                    postSlot = slot;
                    if (postHours < 0) postHours = data.getAsJsonObject("cfg").getAsJsonArray("durations").get(0).getAsInt();
                    boxesVisible();
                    return true;
                }
            }
            if (postSlot >= 0) {
                int iy = gy + 4 * cell + 8;
                JsonArray du = data.getAsJsonObject("cfg").getAsJsonArray("durations");
                int bw = (w - 12 - (du.size() - 1) * 3) / Math.max(1, du.size());
                for (int i = 0; i < du.size(); i++) {
                    if (Ui.inside(mx, my, x + 6 + i * (bw + 3), iy + 34, bw, 13)) {
                        postHours = du.get(i).getAsInt();
                        return true;
                    }
                }
                if (Ui.inside(mx, my, x + 6, y + h - 44, w - 12, 16) && postHours > 0 && num(startBox) > 0) {
                    cmd("rtshop auction post " + postSlot + " " + num(startBox) + " " + num(buyoutBox) + " " + postHours);
                    postSlot = -1;
                    startBox.setValue("");
                    buyoutBox.setValue("");
                    tab = "mine";
                    return true;
                }
            }
            if (Ui.inside(mx, my, x + 6, y + h - 24, w - 12, 16)) {
                posting = false;
                postSlot = -1;
                boxesVisible();
                return true;
            }
            return false;
        }
        if (Ui.inside(mx, my, x + 6, y + h - 24, w - 12, 18)) {
            posting = true;
            postSlot = -1;
            boxesVisible();
            return true;
        }
        JsonObject l = sel == 0 || "box".equals(tab) ? null : lot(sel);
        if (l == null) return false;
        long id = l.get("id").getAsLong();
        if (l.get("mine").getAsBoolean()) {
            if (l.get("bids").getAsInt() == 0 && Ui.inside(mx, my, x + 6, y + 92, w - 12, 16)) {
                cmd("rtshop auction cancel " + id);
                return true;
            }
            return false;
        }
        int hw = (w - 16) / 2;
        long base = Math.max(minBid(l), l.get("price").getAsLong());
        if (Ui.inside(mx, my, x + 6, y + 110, hw, 13)) {
            bidBox.setValue(Long.toString(Math.max(minBid(l), (long) Math.ceil(base * 1.05))));
            return true;
        }
        if (Ui.inside(mx, my, x + 10 + hw, y + 110, hw, 13)) {
            bidBox.setValue(Long.toString(Math.max(minBid(l), (long) Math.ceil(base * 1.10))));
            return true;
        }
        if (Ui.inside(mx, my, x + 6, y + 128, w - 12, 18)) {
            cmd("rtshop auction bid " + id + " " + num(bidBox));
            return true;
        }
        if (l.get("buyout").getAsLong() > 0 && Ui.inside(mx, my, x + 6, y + 150, w - 12, 14)) {
            cmd("rtshop auction buy " + id);
            return true;
        }
        return false;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    // ------------------------------------------------------------------ 점검용

    public int rowsForTest() {
        return rows().size();
    }

    public void tabForTest(String t) {
        tab = t;
        posting = false;
        scroll = 0;
    }

    public void selectForTest(long id) {
        sel = id;
        posting = false;
        JsonObject l = lot(id);
        if (l != null && bidBox != null) bidBox.setValue(Long.toString(minBid(l)));
    }

    public void postingForTest(int slot) {
        posting = true;
        postSlot = slot;
        postHours = 6;
        if (startBox != null) startBox.setValue("1200");
        if (buyoutBox != null) buyoutBox.setValue("2000");
        boxesVisible();
    }

    public String bidValueForTest() {
        return bidBox == null ? "" : bidBox.getValue();
    }
}
