package com.rtshop.client;

import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.PlayerFaceRenderer;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;

/**
 * 파티 표시 (3.90, M-36 — 시안 tools/gen_party_mock.py): 파티원(나 제외)의 목록. 모양은 셋 가운데 고른다 (client.json partyHudStyle, 파티 화면의 [HUD 모양]).
 * <ul>
 * <li>plate 명패형: 얼굴 · 이름 · 체력 줄과 숫자 · 방향과 거리 (한 사람 22px). 다른 파티원이 7명 이상이면 저절로 띠형으로 좁아진다.</li>
 * <li>slim 띠형: 이름 + 가는 체력 줄 (한 사람 13px).</li>
 * <li>medal 원형 문장형: 초상 둘레가 체력 고리, 판 없이 떠 있다.</li>
 * </ul>
 * 재봉 자국 · 모서리 장식 없이 짙은 갈색 판 + 가는 금 테. 파티원마다 고유 색(윤곽 · 핑과 같은 색).
 */
public final class PartyHud {
    private PartyHud() {
    }

    public static final List<String> STYLES = List.of("plate", "slim", "medal");
    static final int INK = 0xD622170F, GOLD = 0xFFD6AC54, GOLD_LO = 0xFF785824, CREAM = 0xFFF2E6C8, DIM = 0xFFA8987C, RED = 0xFFE24A3A;
    /** 점검용: 마지막에 그린 줄 수와 모양. */
    public static volatile int rowsForTest;
    public static volatile String styleForTest = "";

    /** 예전 이름 그대로: 서버가 보낸 파티를 받는다. */
    public static void set(String json) {
        if (holdForTest) return;   // 점검 중: 서버가 보내는 진짜 파티 자료가 본보기를 덮어쓰지 않게
        PartyClient.accept(json);
    }

    /** 점검용: 켜 두면 서버가 보낸 파티 자료를 받지 않는다. */
    public static volatile boolean holdForTest;

    public static int sizeForTest() {
        return PartyClient.members.size();
    }

    public static String style() {
        String s = ClientConfig.get().partyHudStyle;
        return STYLES.contains(s) ? s : "plate";
    }

    public static String styleName(String s) {
        return switch (s) {
            case "slim" -> PartyClient.L("띠형", "Slim");
            case "medal" -> PartyClient.L("원형 문장형", "Medallion");
            default -> PartyClient.L("명패형", "Nameplate");
        };
    }

    static int hpColor(float f) {
        return f > 0.5F ? 0xFF60CE70 : f > 0.25F ? 0xFFECC446 : RED;
    }

    static void panel(GuiGraphics g, int x0, int y0, int x1, int y1) {
        g.fill(x0, y0, x1, y1, GOLD);
        g.fill(x0 + 1, y0 + 1, x1 - 1, y1 - 1, 0xFF22170F);
    }

    /** 얼굴 (접속 중이면 그 사람의 스킨, 아니면 기본 스킨을 어둡게). */
    static void face(GuiGraphics g, PartyClient.Member m, int x, int y, int size, boolean dim) {
        Minecraft mc = Minecraft.getInstance();
        PlayerInfo info = mc.getConnection() == null ? null : mc.getConnection().getPlayerInfo(m.id);
        ResourceLocation skin = info != null ? info.getSkinLocation() : DefaultPlayerSkin.getDefaultSkin(m.id);
        if (dim) g.setColor(0.45F, 0.45F, 0.45F, 1F);
        PlayerFaceRenderer.draw(g, skin, x, y, size);
        if (dim) g.setColor(1F, 1F, 1F, 1F);
    }

    static void star(GuiGraphics g, int x, int y) {
        g.drawString(Minecraft.getInstance().font, "★", x, y, 0xFFF6DC96, true);
    }

    /** 나에게서 그 사람까지의 거리(칸)와, 내가 보는 방향을 기준으로 한 방향(도, 0 = 앞 · 시계 방향). 다른 차원 · 자리 모름이면 null. */
    static float[] bearing(PartyClient.Member m) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || !m.hasPos || !m.dim.equals(mc.level.dimension().location().toString())) return null;
        double dx = m.x - mc.player.getX(), dz = m.z - mc.player.getZ(), dy = m.y - mc.player.getY();
        float world = (float) Math.toDegrees(Math.atan2(-dx, dz));   // 마인크래프트의 yaw: 남쪽(+z) = 0
        return new float[]{(float) Math.sqrt(dx * dx + dy * dy + dz * dz), net.minecraft.util.Mth.wrapDegrees(world - mc.player.getYRot())};
    }

    static void arrow(GuiGraphics g, float cx, float cy, float deg, int color) {
        g.pose().pushPose();
        g.pose().translate(cx, cy, 0);
        g.pose().mulPose(Axis.ZP.rotationDegrees(deg));
        g.fill(-1, -4, 1, 3, color);
        g.fill(-2, -2, 2, -1, color);
        g.fill(-3, -1, 3, 0, color);
        g.pose().popPose();
    }

    static String dist(float d) {
        return Math.round(d) + (HudLang.storyEn() ? "m" : "칸");
    }

    static String where(PartyClient.Member m) {
        float[] b = bearing(m);
        if (b != null) return dist(b[0]);
        if (m.dim.isEmpty()) return "";
        return switch (m.dim) {
            case "minecraft:overworld" -> PartyClient.L("오버월드", "Overworld");
            case "minecraft:the_nether" -> PartyClient.L("지옥", "Nether");
            case "minecraft:the_end" -> PartyClient.L("엔드", "The End");
            case "rtshop:memory" -> PartyClient.L("기억의 문", "Memory Gate");
            default -> PartyClient.L("다른 세계", "Elsewhere");
        };
    }

    /** 그릴 사람들 (나 제외). */
    static List<PartyClient.Member> others() {
        Minecraft mc = Minecraft.getInstance();
        List<PartyClient.Member> out = new ArrayList<>();
        if (mc.player == null) return out;
        for (PartyClient.Member m : PartyClient.members) if (!m.id.equals(mc.player.getUUID())) out.add(m);
        return out;
    }

    /** 그 모양으로 그렸을 때의 크기 {너비, 높이}. */
    public static int[] size(String style, int n) {
        return switch (style) {
            case "slim" -> new int[]{84, 13 + n * 13};
            case "medal" -> new int[]{96, n * 27};
            default -> new int[]{104, 11 + n * 25};
        };
    }

    public static void render(GuiGraphics g, int sw, int sh) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui || PartyClient.members.size() <= 1 || !ClientConfig.get().partyHudEnabled
                || mc.screen instanceof HudEditScreen || mc.screen instanceof PartyScreen) return;
        ClientConfig cfg = ClientConfig.get();
        draw(g, (int) Math.round(cfg.partyHudX * sw), (int) Math.round(cfg.partyHudY * sh), sw, sh, style(), others());
    }

    /** 그 자리에 그 모양으로 그린다 (화면 밖으로 나가지 않게 당긴다). */
    public static void draw(GuiGraphics g, int x, int y, int sw, int sh, String style, List<PartyClient.Member> list) {
        int n = list.size();
        if (n == 0) return;
        if (style.equals("plate") && n >= 7) style = "slim";
        int[] sz = size(style, n);
        x = Math.max(2, Math.min(sw - sz[0] - 2, x));
        y = Math.max(2, Math.min(sh - sz[1] - 2, y));
        g.pose().pushPose();
        g.pose().translate(0, 0, 150);
        switch (style) {
            case "slim" -> slim(g, x, y, list);
            case "medal" -> medal(g, x, y, list);
            default -> plate(g, x, y, list);
        }
        g.pose().popPose();
        rowsForTest = n;
        styleForTest = style;
    }

    private static String count() {
        return PartyClient.members.size() + " / " + PartyClient.maxMembers;
    }

    // ---- 가 · 명패형
    private static void plate(GuiGraphics g, int x, int y, List<PartyClient.Member> list) {
        Minecraft mc = Minecraft.getInstance();
        RaidText.draw(g, mc.font, PartyClient.L("파티 ", "Party ") + count(), RaidText.SANS, x + 1, y, 0xFFF6DC96);
        y += 11;
        for (PartyClient.Member m : list) {
            int col = m.online ? 0xFF000000 | PartyClient.color(m.color) : 0xFF5A544C;
            g.fill(x, y, x + 104, y + 22, GOLD);
            g.fill(x + 1, y + 1, x + 103, y + 21, INK | 0xFF000000);
            g.fill(x + 1, y + 1, x + 3, y + 21, col);
            g.fill(x + 5, y + 2, x + 23, y + 20, GOLD_LO);
            face(g, m, x + 6, y + 3, 16, !m.online || m.down);
            if (m.leader) star(g, x + 3, y);
            RaidText.draw(g, mc.font, RaidText.clip(mc.font, m.name, RaidText.SANS, 58), RaidText.SANS, x + 26, y + 2, m.online ? CREAM : DIM);
            float[] b = bearing(m);
            if (!m.online) {
                RaidText.draw(g, mc.font, PartyClient.L("접속 안 함", "Offline"), RaidText.SANS, x + 26, y + 12, DIM);
            } else if (m.down) {
                RaidText.draw(g, mc.font, PartyClient.L("쓰러짐", "Down"), RaidText.SANS, x + 26, y + 12, RED);
            } else {
                float f = Math.max(0, Math.min(1, m.hp / m.max));
                g.fill(x + 26, y + 14, x + 74, y + 18, 0xFF3C1410);
                g.fill(x + 26, y + 14, x + 26 + Math.round(48 * f), y + 18, hpColor(f));
                g.fill(x + 26, y + 14, x + 26 + Math.round(48 * f), y + 15, 0x50FFFFFF);
                RaidText.draw(g, mc.font, String.valueOf(Math.round(m.hp)), RaidText.SANS, x + 77, y + 11, f > 0.25F ? CREAM : RED);
            }
            if (m.online) {
                if (b != null && !m.down) arrow(g, x + 97, y + 7, b[1], col);
                String w = where(m);
                Ui.scaledText(g, mc.font, w, x + 102 - mc.font.width(w) * 0.75F, y + 13.5F, 0.75F, DIM, false);
            }
            y += 25;
        }
    }

    // ---- 나 · 띠형
    private static void slim(GuiGraphics g, int x, int y, List<PartyClient.Member> list) {
        Minecraft mc = Minecraft.getInstance();
        int h = 13 + list.size() * 13;
        g.fill(x, y, x + 84, y + h, GOLD);
        g.fill(x + 1, y + 1, x + 83, y + h - 1, INK);
        g.fill(x + 1, y + 1, x + 83, y + h - 1, 0x40000000);
        RaidText.draw(g, mc.font, PartyClient.L("파티", "Party"), RaidText.SANS, x + 4, y + 2, 0xFFF6DC96);
        String c = count();
        Ui.scaledText(g, mc.font, c, x + 80 - mc.font.width(c) * 0.8F, y + 3, 0.8F, DIM, false);
        g.fill(x + 3, y + 11, x + 81, y + 12, GOLD_LO);
        y += 13;
        for (PartyClient.Member m : list) {
            int col = m.online ? 0xFF000000 | PartyClient.color(m.color) : 0xFF5A544C;
            g.pose().pushPose();
            g.pose().translate(x + 6, y + 5, 0);
            g.pose().mulPose(Axis.ZP.rotationDegrees(45F));
            g.fill(-2, -2, 2, 2, col);
            g.pose().popPose();
            RaidText.draw(g, mc.font, RaidText.clip(mc.font, m.name, RaidText.SANS, m.down ? 44 : 60), RaidText.SANS, x + 11, y, m.online ? CREAM : DIM);
            if (m.leader) star(g, x + 73, y);
            if (!m.online) {
                g.fill(x + 11, y + 10, x + 80, y + 12, 0xFF3C3630);
            } else if (m.down) {
                g.fill(x + 11, y + 10, x + 80, y + 12, 0xFF3C1410);
                String d = PartyClient.L("쓰러짐", "Down");
                Ui.scaledText(g, mc.font, d, x + (m.leader ? 71 : 80) - mc.font.width(d) * 0.8F, y + 1, 0.8F, RED, false);
            } else {
                float f = Math.max(0, Math.min(1, m.hp / m.max));
                g.fill(x + 11, y + 10, x + 80, y + 12, 0xFF3C1410);
                g.fill(x + 11, y + 10, x + 11 + Math.round(69 * f), y + 12, hpColor(f));
            }
            y += 13;
        }
    }

    /** 체력 고리: 가운데에서 반지름 r 인 둥근 띠를 위(12시)에서 시계 방향으로 f 만큼. */
    private static void ring(GuiGraphics g, float cx, float cy, float r, float f, int color) {
        int seg = 40;
        for (int i = 0; i < Math.round(seg * f); i++) {
            g.pose().pushPose();
            g.pose().translate(cx, cy, 0);
            g.pose().mulPose(Axis.ZP.rotationDegrees(i * 360F / seg));
            g.fill(-1, Math.round(-r) - 1, 1, Math.round(-r) + 1, color);
            g.pose().popPose();
        }
    }

    // ---- 다 · 원형 문장형
    private static void medal(GuiGraphics g, int x, int y, List<PartyClient.Member> list) {
        Minecraft mc = Minecraft.getInstance();
        for (PartyClient.Member m : list) {
            int cx = x + 12, cy = y + 13;
            int col = m.online ? 0xFF000000 | PartyClient.color(m.color) : 0xFF5A544C;
            float f = m.online && !m.down ? Math.max(0, Math.min(1, m.hp / m.max)) : 0F;
            for (int dy = -11; dy <= 11; dy++) {   // 어두운 원판
                int half = (int) Math.round(Math.sqrt(11 * 11 - dy * dy));
                g.fill(cx - half, cy + dy, cx + half, cy + dy + 1, 0xF022170F);
            }
            face(g, m, cx - 7, cy - 7, 14, !m.online || m.down);
            ring(g, cx, cy, 10F, 1F, 0xFF32160F);
            ring(g, cx, cy, 10F, f, hpColor(f));
            g.pose().pushPose();
            g.pose().translate(cx + 8, cy + 8, 0);
            g.pose().mulPose(Axis.ZP.rotationDegrees(45F));
            g.fill(-3, -3, 3, 3, 0xFF22170F);
            g.fill(-2, -2, 2, 2, col);
            g.pose().popPose();
            if (m.leader) star(g, cx - 13, cy - 14);
            g.drawString(mc.font, RaidText.c(RaidText.clip(mc.font, m.name, RaidText.SANS, 66), RaidText.SANS), x + 27, cy - 9, m.online ? CREAM : DIM, true);
            String sub;
            int sc;
            if (!m.online) {
                sub = PartyClient.L("접속 안 함", "Offline");
                sc = DIM;
            } else if (m.down) {
                sub = PartyClient.L("쓰러짐", "Down") + " · " + where(m);
                sc = RED;
            } else {
                sub = "♥ " + Math.round(m.hp) + "   " + where(m);
                sc = f > 0.25F ? CREAM : RED;
            }
            g.pose().pushPose();
            g.pose().translate(x + 27, cy + 1, 0);
            g.pose().scale(0.8F, 0.8F, 1F);
            g.drawString(mc.font, sub, 0, 0, sc, true);
            g.pose().popPose();
            y += 27;
        }
    }
}
