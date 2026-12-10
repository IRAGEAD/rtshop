package com.rtshop.client;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.rtshop.RtShop;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * 4.5.0 기습 습격의 화면 표시 (사용자 12-10 13:21 고른 「다 · 보스 줄형」, docs/design/w6/raid_1_hud.png):
 * 위 가운데 = 무리의 남은 힘 줄 (「잿빛 무리 — 2파 · 남은 힘 46%」 · 남은 시간) + 한 줄 순위 (「나 23% · 2위 · 1위 Aria_K 30%」).
 * 처음 알림은 그 아래 오른쪽의 쪽지 (어디 · 몇 칸 · 어느 쪽 + [합류]) — 채팅 창을 열면 [합류] 를 누를 수 있다. 서버 world.Ambush.hud (StoryPacket AMBUSH).
 */
@Mod.EventBusSubscriber(modid = RtShop.MODID, value = Dist.CLIENT)
public final class AmbushHud {
    private AmbushHud() {
    }

    private static JsonObject data;
    private static long gotAt;
    /** [합류] 단추의 자리 (화면 좌표, 없으면 w = 0). */
    private static int jx, jy, jw, jh;
    /** 점검용. */
    public static volatile int rendersForTest, joinsForTest;
    public static volatile boolean frozenForTest;
    private static final int SHADOW = 0xAA000000;

    public static void receive(String json) {
        if (frozenForTest) return;
        try {
            JsonObject o = JsonParser.parseString(json).getAsJsonObject();
            data = o.has("on") && o.get("on").getAsBoolean() ? o : null;
            gotAt = System.currentTimeMillis();
        } catch (Exception e) {
            data = null;
        }
    }

    public static boolean on() {
        return data != null;
    }

    /** 점검용: 화면 시험이 세운 모습을 그대로 둔다. */
    public static void showForTest(JsonObject o) {
        data = o;
        gotAt = System.currentTimeMillis();
        frozenForTest = true;
    }

    public static void hideForTest() {
        data = null;
        frozenForTest = false;
    }

    private static String s(String k, String d) {
        return data.has(k) ? data.get(k).getAsString() : d;
    }

    private static double n(String k) {
        return data.has(k) ? data.get(k).getAsDouble() : 0;
    }

    private static boolean b(String k) {
        return data.has(k) && data.get(k).getAsBoolean();
    }

    private static String tr(String key, Object... args) {
        return HudLang.tr(HudLang.storyCode(), key, args);
    }

    private static String clock(long secs) {
        return (secs / 60) + ":" + String.format("%02d", secs % 60);
    }

    public static void render(GuiGraphics g, int w, int h) {
        Minecraft mc = Minecraft.getInstance();
        JsonObject d = data;
        jw = 0;
        if (d == null || mc.options.hideGui || mc.player == null) return;
        if (!frozenForTest && System.currentTimeMillis() - gotAt > 5000) {   // 서버가 더 보내지 않으면 (끊김) 지운다
            data = null;
            return;
        }
        rendersForTest++;
        Font font = mc.font;
        // 4.5.1: 바닐라 보스 줄 너비쯤 — 오른쪽 위 지도 (다른 모드) 와 겹치지 않게
        int bw = Math.min(200, Math.round(w * 0.42F)), bx = (w - bw) / 2, y = 5;
        boolean bar = b("bar"), card = b("card"), warn = "warn".equals(s("phase", "wave"));
        long secs = (long) n("secs");
        if (bar) {
            String title = warn ? tr("town".equals(s("kind", "field")) ? "rtshop.ambush.hud.warn_town" : "rtshop.ambush.hud.warn_field")
                    : tr("rtshop.ambush.hud.bar", (int) n("wave"), Math.round(n("left") * 100));
            String time = clock(secs);
            float tw = CleanFont.width(font, title, CleanFont.Size.BODY, true), cw = CleanFont.width(font, time, CleanFont.Size.BODY, true);
            float tx = w / 2F - (tw + 10 + cw) / 2;
            CleanFont.draw(g, font, title, tx, y, 0xFFF5ECDC, CleanFont.Size.BODY, true, SHADOW);
            CleanFont.draw(g, font, time, tx + tw + 10, y, warn || secs > 60 ? 0xFFF5ECDC : 0xFFFF7A6A, CleanFont.Size.BODY, true, SHADOW);
            int by = y + 11;
            g.fill(bx - 1, by - 1, bx + bw + 1, by + 6, 0xFF1A0C0A);
            g.fill(bx, by, bx + bw, by + 5, 0xFF3C1414);
            int fw = Math.round(bw * (float) Math.max(0, Math.min(1, warn ? 1 : n("left"))));
            g.fill(bx, by, bx + fw, by + 5, warn ? 0xFF8A4A3A : 0xFFD63A2C);
            g.fill(bx, by, bx + fw, by + 1, warn ? 0xFFA86A5A : 0xFFF06A5A);
            y = by + 9;
            if (!warn) {
                int rank = (int) n("rank");
                String me = rank > 0 ? tr("rtshop.ambush.hud.me", Math.round(n("me") * 100), rank) : tr("rtshop.ambush.hud.me_none");
                String top = data.has("top") ? tr("rtshop.ambush.hud.top", s("top", ""), Math.round(n("topPct") * 100)) : "";
                float mw = CleanFont.width(font, me, CleanFont.Size.SMALL, true), ow = top.isEmpty() ? 0 : CleanFont.width(font, top, CleanFont.Size.SMALL, true);
                float lx = w / 2F - (mw + (top.isEmpty() ? 0 : 16 + ow)) / 2;
                CleanFont.draw(g, font, me, lx, y, 0xFFFAD678, CleanFont.Size.SMALL, true, SHADOW);
                if (!top.isEmpty()) CleanFont.draw(g, font, top, lx + mw + 16, y, 0xFFE8C878, CleanFont.Size.SMALL, true, SHADOW);
                y += 11;
            }
            y += 3;
        }
        if (card) drawCard(g, font, mc, bar ? bx + bw : (w + 180) / 2, y);
    }

    /** 쪽지: 어디 · 몇 칸 · 어느 쪽 + [합류]. right = 오른쪽 끝. */
    private static void drawCard(GuiGraphics g, Font font, Minecraft mc, int right, int y) {
        boolean town = "town".equals(s("kind", "field")), you = b("you");
        String head = town ? tr("rtshop.ambush.hud.card_town") : you ? tr("rtshop.ambush.hud.card_you")
                : tr("rtshop.ambush.hud.card_field", tr("rtshop.dir." + (int) n("place")));
        String where;
        if (!mc.player.level().dimension().location().toString().equals(s("dim", ""))) where = tr("rtshop.ambush.hud.where_dim");
        else {
            double dx = n("x") - mc.player.getX(), dz = n("z") - mc.player.getZ();
            int dist = (int) Math.round(Math.sqrt(dx * dx + dz * dz));
            int idx = Math.floorMod((int) Math.round(Math.toDegrees(Math.atan2(-dx, dz)) / 45.0), 8);
            where = dist < 24 ? tr("rtshop.ambush.hud.here") : tr("rtshop.ambush.hud.where", dist, tr("rtshop.dir." + idx));
        }
        boolean showJoin = !you && !(town && mc.player.distanceToSqr(n("x"), mc.player.getY(), n("z")) < 40 * 40) && !b("joined");
        String join = tr("rtshop.ambush.hud.join");
        float hw = CleanFont.width(font, head, CleanFont.Size.BODY, true), ww = CleanFont.width(font, where, CleanFont.Size.SMALL, true);
        int btnW = showJoin ? Math.round(CleanFont.width(font, join, CleanFont.Size.BODY, true)) + 14 : 0;
        int cw = Math.round(Math.max(hw + 16, ww + 16)) + 14 + (showJoin ? btnW + 8 : 0), ch = 26;
        int x = right - cw;
        g.fill(x, y, x + cw, y + ch, 0xE01A120C);
        g.fill(x, y, x + cw, y + 1, 0xFFC8A050);
        g.fill(x, y + ch - 1, x + cw, y + ch, 0xFFC8A050);
        g.fill(x, y, x + 1, y + ch, 0xFFC8A050);
        g.fill(x + cw - 1, y, x + cw, y + ch, 0xFFC8A050);
        // 엇갈린 두 칼
        int ix = x + 6, iy = y + 4;
        for (int i = 0; i < 8; i++) {
            g.fill(ix + i, iy + i, ix + i + 1, iy + i + 1, 0xFFE8C878);
            g.fill(ix + 7 - i, iy + i, ix + 8 - i, iy + i + 1, 0xFFE8C878);
        }
        CleanFont.draw(g, font, head, x + 18, y + 3, 0xFFFAD678, CleanFont.Size.BODY, true, SHADOW);
        CleanFont.draw(g, font, where, x + 18, y + 15, 0xFFE6DCC8, CleanFont.Size.SMALL, true, SHADOW);
        if (showJoin) {
            int bx = x + cw - btnW - 6, by = y + 5, bh = ch - 10;
            boolean chat = mc.screen instanceof ChatScreen;
            g.fill(bx, by, bx + btnW, by + bh, chat ? 0xFF6A4A1E : 0xFF4A3418);
            g.fill(bx, by, bx + btnW, by + 1, 0xFFE8C060);
            g.fill(bx, by + bh - 1, bx + btnW, by + bh, 0xFFA07830);
            g.fill(bx, by, bx + 1, by + bh, 0xFFE8C060);
            g.fill(bx + btnW - 1, by, bx + btnW, by + bh, 0xFFA07830);
            CleanFont.drawCentered(g, font, join, bx + btnW / 2F, by + 3, 0xFFFFF0C8, CleanFont.Size.BODY, true, SHADOW);
            jx = bx;
            jy = by;
            jw = btnW;
            jh = bh;
            if (!chat) {
                String hint = tr("rtshop.ambush.hud.join_hint");
                CleanFont.drawRight(g, font, hint, x + cw, y + ch + 2, 0xCCE6DCC8, CleanFont.Size.SMALL, true, SHADOW);
            }
        }
    }

    /** 채팅 창을 연 채로 [합류] 를 누르면 서버에 알린다. */
    public static boolean click(double mx, double my) {
        if (data == null || jw <= 0 || mx < jx || mx > jx + jw || my < jy || my > jy + jh) return false;
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
        ClientCmd.send("rtshop ambush join");
        joinsForTest++;
        return true;
    }

    @SubscribeEvent
    public static void onMouse(ScreenEvent.MouseButtonPressed.Pre event) {
        try {
            onMouse$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("AmbushHud.onMouse", rtshop$t);
        }
    }

    private static void onMouse$safe(ScreenEvent.MouseButtonPressed.Pre event) {
        if (event.getScreen() instanceof ChatScreen && event.getButton() == 0 && click(event.getMouseX(), event.getMouseY())) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onClientTick(net.minecraftforge.event.TickEvent.ClientTickEvent event) {
        try {
            onClientTick$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("AmbushHud.onClientTick", rtshop$t);
        }
    }

    private static void onClientTick$safe(net.minecraftforge.event.TickEvent.ClientTickEvent event) {
        if (event.phase == net.minecraftforge.event.TickEvent.Phase.END) AmbushResultScreen.tickPending();
    }

    /** 점검용: [합류] 단추의 가운데 (없으면 null). */
    public static int[] joinButtonForTest() {
        return jw <= 0 ? null : new int[]{jx + jw / 2, jy + jh / 2};
    }
}
