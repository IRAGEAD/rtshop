package com.rtshop.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

import java.util.ArrayList;
import java.util.List;

/**
 * 4.2.0 전직 화면 (사용자 12-09 답 J 「가 · 두 장의 카드」, 시안 g6_1): 가운데 큰 카드 — 아이콘 · 이름 · 갈래 결 · 능력 · 의뢰의 목표 · 단추.
 * 전직 전이면 1차 카드 하나, 1차 뒤 2차 갈래를 고르기 전이면 두 장 ([이 길로] — 나중에 바꿀 수 없음), 고른 뒤 · 2차 뒤면 그 카드 하나, 전직했을 때는 축하.
 * 서버 Promotion.view (StoryPacket PROMO). 단추는 /rtshop promo take · trial.
 */
public class PromotionScreen extends Screen {
    private JsonObject data;
    private final List<Card> cards = new ArrayList<>();
    private static final int SHADOW = 0x66000000, PARCH = 0xFFE2CEA0, PARCH_EDGE = 0xFF785A32, INK = 0xFF3A2814, DIM = 0xFF6E5638;
    private static final int[] BRANCH = {0xFFD66050, 0xFF6096DC};

    private record Card(String id, String key, String state, List<String[]> goals) {
    }

    public PromotionScreen(JsonObject data) {
        super(Component.translatable("rtshop.promo.title"));
        update(data);
    }

    public static void receive(String json) {
        JsonObject o = JsonParser.parseString(json).getAsJsonObject();
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen instanceof PromotionScreen s) s.update(o);
        else mc.setScreen(new PromotionScreen(o));
    }

    public static PromotionScreen current() {
        return Minecraft.getInstance().screen instanceof PromotionScreen s ? s : null;
    }

    public void update(JsonObject o) {
        this.data = o;
        cards.clear();
        if (o.has("cards")) {
            for (JsonElement e : o.getAsJsonArray("cards")) {
                JsonObject c = e.getAsJsonObject();
                List<String[]> goals = new ArrayList<>();
                if (c.has("goals")) {
                    for (JsonElement ge : c.getAsJsonArray("goals")) {
                        JsonObject g = ge.getAsJsonObject();
                        goals.add(new String[]{g.get("text").getAsString(), g.get("n").getAsString(), g.get("of").getAsString()});
                    }
                }
                cards.add(new Card(c.get("id").getAsString(), c.get("key").getAsString(), c.get("state").getAsString(), goals));
            }
        }
    }

    private String job() {
        return data != null && data.has("job") ? data.get("job").getAsString() : "";
    }

    private boolean flag(String k) {
        return data != null && data.has(k) && data.get(k).getAsBoolean();
    }

    private int num(String k) {
        return data != null && data.has(k) ? data.get(k).getAsInt() : 0;
    }

    private boolean ceremony() {
        return flag("ceremony");
    }

    // ------------------------------------------------------------------ 배치

    private int cardW() {
        return cards.size() >= 2 ? 150 : 170;
    }

    private int cardH() {
        return Math.min(200, this.height - 44);
    }

    private int cardX(int i) {
        int w = cardW(), gap = 24, total = cards.size() * w + (cards.size() - 1) * gap;
        return (this.width - total) / 2 + i * (w + gap);
    }

    private int cardY() {
        return 36;
    }

    private int[] buttonBox(int i) {
        int x = cardX(i), w = cardW(), y = cardY() + cardH() - 26;
        return new int[]{x + w / 2 - 50, y, 100, 18};
    }

    // ------------------------------------------------------------------ 그리기

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        this.renderBackground(g);
        String head, sub;
        String jobName = data != null && data.has("jobName") ? data.get("jobName").getAsString() : "";
        int stage = num("stage");
        if (data == null || flag("none")) {
            head = Component.translatable("rtshop.promo.title").getString();
            sub = Component.translatable("rtshop.promo.none").getString();
        } else if (ceremony()) {
            head = Component.translatable("rtshop.promo.ceremony").getString();
            sub = Component.translatable("rtshop.promo.ceremony_sub", jobName).getString();
        } else if (stage == 1 && cards.size() >= 2) {
            head = Component.translatable("rtshop.promo.head2").getString();
            sub = Component.translatable("rtshop.promo.sub2", Component.translatable("rtshop.promo." + job() + ".1")).getString();
        } else {
            head = Component.translatable("rtshop.promo.head", jobName).getString();
            sub = Component.translatable(stage >= 2 ? "rtshop.promo.sub_done" : "rtshop.promo.sub1").getString();
        }
        CleanFont.drawCentered(g, this.font, head, this.width / 2F, 8, 0xFFF6E2B4, CleanFont.Size.BIG, true, 0xAA000000);
        CleanFont.drawCentered(g, this.font, sub, this.width / 2F, 21, 0xFFDCD2BE, CleanFont.Size.SMALL, false, 0xAA000000);
        for (int i = 0; i < cards.size(); i++) drawCard(g, i, mx, my);
        super.render(g, mx, my, pt);
    }

    private int accent(Card c) {
        if (c.id.equals("2a")) return BRANCH[0];
        if (c.id.equals("2b")) return BRANCH[1];
        return Ui.C_GOLD;
    }

    private void drawCard(GuiGraphics g, int i, int mx, int my) {
        Card c = cards.get(i);
        int x = cardX(i), y = cardY(), w = cardW(), h = cardH();
        int acc = accent(c);
        g.fill(x - 1, y - 1, x + w + 1, y + h + 1, PARCH_EDGE);
        g.fill(x, y, x + w, y + h, PARCH);
        g.fill(x + 3, y + 3, x + w - 3, y + 4, acc);
        g.fill(x + 3, y + h - 4, x + w - 3, y + h - 3, acc);
        float cx = x + w / 2F;
        // 아이콘 동그라미
        Smooth.disc(g, cx, y + 26, 18, 0xFF2E2014);
        Smooth.ring(g, cx, y + 26, 18 - 0.75F, 1.5F, ceremony() ? Ui.C_GOLD : acc);
        Smooth.icon(g, Smooth.jobIcon(job()), cx - 11, y + 15, 22, ceremony() ? Ui.C_GOLD : acc | 0xFF000000);
        float ty = y + 50;
        CleanFont.drawCentered(g, this.font, Component.translatable(c.key).getString(), cx, ty, INK, CleanFont.Size.BIG, true, 0);
        ty += 13;
        CleanFont.drawCentered(g, this.font, Component.translatable(c.key + ".tag").getString(), cx, ty, acc, CleanFont.Size.SMALL, true, 0);
        ty += 11;
        String ab = Component.translatable(c.key + ".ability").getString();
        CleanFont.drawCentered(g, this.font, "「" + ab + "」", cx, ty, INK, CleanFont.Size.BODY, true, 0);
        ty += 11;
        for (FormattedCharSequence line : CleanFont.split(this.font, Component.translatable(c.key + ".desc").getString(), w - 16, CleanFont.Size.SMALL, false)) {
            CleanFont.drawSeq(g, this.font, line, x + 8, ty, DIM, 0);
            ty += 8.5F;
        }
        ty += 3;
        // 의뢰의 목표
        if (!c.goals.isEmpty() && !c.state.equals("locked") && !c.state.equals("building")) {
            for (String[] goal : c.goals) {
                boolean done = c.state.equals("done") || Integer.parseInt(goal[1]) >= Integer.parseInt(goal[2]);
                String line = (done ? "✓ " : "• ") + goal[0] + ("1".equals(goal[2]) ? "" : "  " + goal[1] + " / " + goal[2]);
                for (FormattedCharSequence l : CleanFont.split(this.font, line, w - 16, CleanFont.Size.SMALL, false)) {
                    CleanFont.drawSeq(g, this.font, l, x + 8, ty, done ? 0xFF4E7A3A : INK, 0);
                    ty += 8.5F;
                }
            }
        }
        // 아래: 단추 또는 까닭
        int[] b = buttonBox(i);
        String label = buttonLabel(c);
        if (label != null) {
            boolean enabled = buttonEnabled(c);
            Ui.button(g, this.font, b[0], b[1], b[2], b[3], "", Ui.inside(mx, my, b[0], b[1], b[2], b[3]) && enabled, enabled);
            CleanFont.drawCentered(g, this.font, label, b[0] + b[2] / 2F, b[1] + 4.2F, enabled ? 0xFFF6E6C8 : 0xFF9A8C78, CleanFont.Size.BODY, true, SHADOW);
        }
        String why = reason(c);
        if (why != null) {
            CleanFont.drawCentered(g, this.font, why, cx, b[1] + (label != null ? 21 : 5), c.state.equals("done") ? 0xFF4E7A3A : 0xFF8A5A3A, CleanFont.Size.SMALL, true, 0);
        }
    }

    private String buttonLabel(Card c) {
        if (ceremony()) return Component.translatable("rtshop.promo.btn_ok").getString();
        return switch (c.state) {
            case "offer" -> Component.translatable(c.id.equals("1") ? "rtshop.promo.btn_take" : "rtshop.promo.btn_branch").getString();
            case "trial" -> Component.translatable("rtshop.promo.btn_trial").getString();
            case "ready" -> Component.translatable("rtshop.promo.btn_finish").getString();
            default -> null;
        };
    }

    private boolean buttonEnabled(Card c) {
        if (ceremony()) return true;
        if (c.state.equals("trial")) return flag("atNpc") && flag("hasMaterial") && flag("current");
        if (c.state.equals("ready")) return flag("atNpc") && flag("current");
        return c.state.equals("offer") && flag("current");
    }

    private String reason(Card c) {
        if (ceremony()) return null;
        int stage = c.id.startsWith("2") ? 2 : 1;
        return switch (c.state) {
            case "locked" -> Component.translatable(stage == 1 ? "rtshop.promo.need_ch2" : num("stage") >= 1 && !flag("ch4") ? "rtshop.promo.need_ch4" : "rtshop.promo.locked").getString();
            case "building" -> Component.translatable("rtshop.promo.building").getString();
            case "active" -> Component.translatable("rtshop.promo.active").getString();
            case "done" -> Component.translatable("rtshop.promo.done_card").getString();
            case "missing" -> Component.translatable("rtshop.promo.missing").getString();
            case "trial" -> !flag("atNpc") ? Component.translatable("rtshop.promo.err.need_npc").getString()
                    : !flag("hasMaterial") ? Component.translatable("rtshop.promo.err.material").getString() : null;
            case "ready" -> !flag("atNpc") ? Component.translatable("rtshop.promo.err.need_npc").getString() : Component.translatable("rtshop.promo.ready").getString();
            default -> !flag("current") ? Component.translatable("rtshop.promo.err.not_job").getString() : null;
        };
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (button == 0) {
            for (int i = 0; i < cards.size(); i++) {
                Card c = cards.get(i);
                int[] b = buttonBox(i);
                if (buttonLabel(c) != null && buttonEnabled(c) && Ui.inside(mx, my, b[0], b[1], b[2], b[3])) {
                    click(c);
                    return true;
                }
            }
        }
        return super.mouseClicked(mx, my, button);
    }

    private void click(Card c) {
        if (ceremony()) {
            onClose();
            return;
        }
        if (c.state.equals("offer")) ClientCmd.send("rtshop promo take " + c.id);
        else if (c.state.equals("trial")) {
            ClientCmd.send("rtshop promo trial");
            onClose();
        } else if (c.state.equals("ready")) ClientCmd.send("rtshop promo finish");   // 축하 화면이 이 화면을 바꾼다
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    // ------------------------------------------------------------------ 점검용

    public boolean ceremonyForTest() {
        return ceremony();
    }

    public int cardsForTest() {
        return cards.size();
    }

    public String stateForTest(int i) {
        return i < cards.size() ? cards.get(i).state : "";
    }

    public String idForTest(int i) {
        return i < cards.size() ? cards.get(i).id : "";
    }

    public boolean clickForTest(int i) {
        if (i >= cards.size() || buttonLabel(cards.get(i)) == null || !buttonEnabled(cards.get(i))) return false;
        click(cards.get(i));
        return true;
    }
}
