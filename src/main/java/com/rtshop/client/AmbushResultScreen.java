package com.rtshop.client;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.PlayerFaceRenderer;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * 4.5.0 기습 습격의 결과 창 (사용자 12-10 13:21 고른 「나 · 시상대」, docs/design/w6/raid_2_result.png):
 * 1 · 2 · 3위가 단 위에 (가운데 1위 · 왼쪽 2위 · 오른쪽 3위 — 그 사람의 모습, 곁에 없으면 얼굴), 아래에 몫 (%) · Gold · 전리품 상자, 4위부터는 아래 줄.
 * 보상은 서버가 이미 건넸다 — [받기] 는 창을 닫을 뿐. 다른 창이 열려 있으면 그 창이 닫힌 뒤에 연다.
 */
public class AmbushResultScreen extends Screen {
    private static final int W = 340, H = 236;
    private final JsonObject data;
    private final List<JsonObject> rows = new ArrayList<>();
    private int fx, fy;
    /** 점검용 */
    public static volatile int opensForTest;
    public static volatile JsonObject lastForTest;
    private static JsonObject pending;

    public AmbushResultScreen(JsonObject o) {
        super(Component.translatable("rtshop.ambush.result.title"));
        data = o;
        if (o.has("rows")) for (JsonElement e : o.getAsJsonArray("rows")) rows.add(e.getAsJsonObject());
    }

    public static void receive(String json) {
        try {
            JsonObject o = JsonParser.parseString(json).getAsJsonObject();
            lastForTest = o;
            Minecraft mc = Minecraft.getInstance();
            if (mc.screen == null) open(o);
            else pending = o;
        } catch (Exception e) {
            com.rtshop.util.Safe.report("AmbushResultScreen.receive", e);
        }
    }

    public static void open(JsonObject o) {
        opensForTest++;
        Minecraft.getInstance().setScreen(new AmbushResultScreen(o));
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(
                o.has("won") && o.get("won").getAsBoolean() ? SoundEvents.UI_TOAST_CHALLENGE_COMPLETE : SoundEvents.UI_TOAST_OUT, 1.0F));
    }

    /** 다른 창이 닫힌 뒤 (ClientEvents 의 틱에서). */
    public static void tickPending() {
        Minecraft mc = Minecraft.getInstance();
        if (pending != null && mc.screen == null && mc.player != null) {
            JsonObject o = pending;
            pending = null;
            open(o);
        }
    }

    private static String tr(String key, Object... args) {
        return HudLang.tr(HudLang.storyCode(), key, args);
    }

    private boolean won() {
        return data.has("won") && data.get("won").getAsBoolean();
    }

    private boolean me(JsonObject r) {
        Minecraft mc = Minecraft.getInstance();
        return mc.player != null && r.has("id") && r.get("id").getAsString().equals(mc.player.getUUID().toString());
    }

    @Override
    protected void init() {
        fx = (width - W) / 2;
        fy = (height - H) / 2;
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float partial) {
        renderBackground(g);
        g.fill(fx, fy, fx + W, fy + H, 0xF01C140E);
        frame(g, fx, fy, W, H, 0xFFC8A050);
        frame(g, fx + 3, fy + 3, W - 6, H - 6, 0xFF6A5028);
        boolean won = won();
        String title = tr(won ? "rtshop.ambush.result.won" : "rtshop.ambush.result.failed");
        CleanFont.drawCentered(g, font, title, fx + W / 2F, fy + 10, won ? 0xFFFAD678 : 0xFFC8BCA8, CleanFont.Size.BIG, true, 0xAA000000);
        int ch = data.has("chapter") ? data.get("chapter").getAsInt() : 1;
        String chapter = ch >= 5 ? tr("rtshop.ambush.final_chapter") : tr("rtshop.ambush.chapter_n", ch);
        long secs = data.has("secs") ? data.get("secs").getAsLong() : 0;
        String info = won ? tr("rtshop.ambush.result.info", chapter, Ui.num(data.has("pool") ? data.get("pool").getAsLong() : 0), secs / 60, secs % 60)
                : tr("rtshop.ambush.result.why_" + (data.has("why") && !data.get("why").getAsString().isEmpty() ? data.get("why").getAsString() : "time"));
        CleanFont.drawCentered(g, font, info, fx + W / 2F, fy + 26, 0xFFD8C8A8, CleanFont.Size.SMALL, true, 0xAA000000);
        if (rows.isEmpty()) {
            CleanFont.drawCentered(g, font, tr("rtshop.ambush.result.none"), fx + W / 2F, fy + 100, 0xFFE6DCC8, CleanFont.Size.BODY, true, 0xAA000000);
        } else if (won) {
            podium(g, mx, my);
        } else {
            list(g, 0, fy + 48);
        }
        // [받기]
        int bw = 70, bh = 16, bx = fx + (W - bw) / 2, by = fy + H - bh - 8;
        boolean hover = Ui.inside(mx, my, bx, by, bw, bh);
        g.fill(bx, by, bx + bw, by + bh, hover ? 0xFF7A5A26 : 0xFF4A3418);
        frame(g, bx, by, bw, bh, 0xFFE8C060);
        CleanFont.drawCentered(g, font, tr(won ? "rtshop.ambush.result.take" : "rtshop.ambush.result.close"), bx + bw / 2F, by + 4, 0xFFFFF0C8, CleanFont.Size.BODY, true, 0xAA000000);
        super.render(g, mx, my, partial);
    }

    private static void frame(GuiGraphics g, int x, int y, int w, int h, int c) {
        g.fill(x, y, x + w, y + 1, c);
        g.fill(x, y + h - 1, x + w, y + h, c);
        g.fill(x, y, x + 1, y + h, c);
        g.fill(x + w - 1, y, x + w, y + h, c);
    }

    /** 1 · 2 · 3위 단 (가운데 1위가 가장 높음) + 4위부터 아래 줄. */
    private void podium(GuiGraphics g, int mx, int my) {
        int[] order = {1, 0, 2};           // 왼쪽 2위 · 가운데 1위 · 오른쪽 3위
        int[] heights = {34, 46, 26};
        int[] colors = {0xFFB8BCC4, 0xFFC8A040, 0xFFB07A50};
        int colW = 90, gap = 8, base = fy + 150;
        int x0 = fx + (W - (3 * colW + 2 * gap)) / 2;
        for (int k = 0; k < 3; k++) {
            int rank = order[k];
            if (rank >= rows.size()) continue;
            JsonObject r = rows.get(rank);
            int cx = x0 + k * (colW + gap);
            int ph = heights[k], top = base - ph;
            g.fill(cx + 8, top, cx + colW - 8, base, colors[k]);
            g.fill(cx + 8, top, cx + colW - 8, top + 3, brighter(colors[k]));
            CleanFont.drawCentered(g, font, String.valueOf(rank + 1), cx + colW / 2F, top + ph / 2F - 5, 0xFFFFFFFF, CleanFont.Size.BIG, true, 0xAA000000);
            figure(g, r, cx + colW / 2, top - 2, mx, my);
            String name = r.has("name") ? r.get("name").getAsString() : "?";
            if (me(r)) name = tr("rtshop.ambush.result.me", name);
            CleanFont.drawCentered(g, font, Ui.clip(font, name, colW + 4), cx + colW / 2F, base + 4, me(r) ? 0xFFFAD678 : 0xFFF5ECDC, CleanFont.Size.BODY, true, 0xAA000000);
            String sub = tr("rtshop.ambush.result.row", Math.round(r.get("pct").getAsDouble() * 100), Ui.num(r.get("gold").getAsLong()));
            CleanFont.drawCentered(g, font, sub, cx + colW / 2F, base + 16, 0xFFE8C878, CleanFont.Size.SMALL, true, 0xAA000000);
            int chests = r.has("chests") ? r.get("chests").getAsInt() : 0;
            if (chests > 0) {
                ItemStack st = new ItemStack(com.rtshop.item.ModItems.AMBUSH_CHEST.get(), chests);
                int ix = cx + colW / 2 - 8;
                g.renderItem(st, ix, base + 27);
                g.renderItemDecorations(font, st, ix, base + 27);
            }
        }
        list(g, 3, base + 46);
    }

    /** from 위부터 아래로 한 줄씩 (많아야 5줄). */
    private void list(GuiGraphics g, int from, int y) {
        int x = fx + 34, right = fx + W - 34;
        for (int i = from; i < rows.size() && i < from + 5; i++) {
            JsonObject r = rows.get(i);
            String name = (i + 1) + "  " + (r.has("name") ? r.get("name").getAsString() : "?");
            if (me(r)) name = (i + 1) + "  " + tr("rtshop.ambush.result.me", r.get("name").getAsString());
            CleanFont.draw(g, font, Ui.clip(font, name, 150), x, y, me(r) ? 0xFFFAD678 : 0xFFE6DCC8, CleanFont.Size.SMALL, true, 0xAA000000);
            String v = tr("rtshop.ambush.result.row", Math.round(r.get("pct").getAsDouble() * 100), Ui.num(r.get("gold").getAsLong()));
            CleanFont.drawRight(g, font, v, right, y, 0xFFE8C878, CleanFont.Size.SMALL, true, 0xAA000000);
            y += 11;
        }
    }

    /** 그 사람의 모습 (곁에 있으면 몸 그대로, 없으면 얼굴). */
    private void figure(GuiGraphics g, JsonObject r, int cx, int feet, int mx, int my) {
        Minecraft mc = Minecraft.getInstance();
        UUID id;
        try {
            id = UUID.fromString(r.get("id").getAsString());
        } catch (Exception e) {
            return;
        }
        Player p = mc.level == null ? null : mc.level.getPlayerByUUID(id);
        if (p != null) {
            try {
                InventoryScreen.renderEntityInInventoryFollowsMouse(g, cx, feet, 22, cx - mx, feet - 40 - my, p);
                figuresForTest++;
                return;
            } catch (Throwable ignored) {
            }
        }
        PlayerInfo info = mc.getConnection() == null ? null : mc.getConnection().getPlayerInfo(id);
        ResourceLocation skin = info != null ? info.getSkinLocation() : DefaultPlayerSkin.getDefaultSkin(id);
        PlayerFaceRenderer.draw(g, skin, cx - 12, feet - 26, 24);
        facesForTest++;
    }

    public static volatile int figuresForTest, facesForTest;

    private static int brighter(int c) {
        int r = Math.min(255, ((c >> 16) & 0xFF) + 40), gg = Math.min(255, ((c >> 8) & 0xFF) + 40), b = Math.min(255, (c & 0xFF) + 40);
        return 0xFF000000 | (r << 16) | (gg << 8) | b;
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        int bw = 70, bh = 16, bx = fx + (W - bw) / 2, by = fy + H - bh - 8;
        if (button == 0 && Ui.inside(mx, my, bx, by, bw, bh)) {
            Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
            onClose();
            return true;
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    /** 점검용: 결과 줄 수. */
    public int rowsForTest() {
        return rows.size();
    }
}
