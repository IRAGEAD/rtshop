package com.rtshop.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 4.1.0 스킬 트리 화면 (사용자 12-08 답 C 「가 · 나무 그림」, 시안 docs/design/g1/g1_1_tree.png):
 * 아래 뿌리(직업)에서 세 갈래가 위로 자라고, 맨 위에서 끝 칸으로 모인다. 칸을 누르면 오른쪽에 설명 · [찍기].
 * 위의 그림 칸(직업 아홉)으로 나무를 바꿔 보고, 지금 직업의 나무에만 찍는다. 마크 경험치로 1점 사기, 직업 안내인 앞에서 되돌리기.
 * 서버가 보내는 내용(StoryPacket SKILLS)으로만 그린다 — 찍기 · 사기 · 되돌리기는 /rtshop skills … 명령 (ClientCmd).
 */
public class SkillTreeScreen extends Screen {
    record Node(String id, int branch, int tier, int cost, int level, Map<String, Double> fx, boolean taken) {
        boolean capstone() {
            return tier == 5;
        }
    }

    record Tree(String job, String name, String icon, boolean life, int[] colors, List<Node> nodes) {
        Node node(String id) {
            for (Node n : nodes) if (n.id().equals(id)) return n;
            return null;
        }
    }

    private static final int TAB = 22;
    private static final int R = 7;

    private JsonObject data;
    private final List<Tree> trees = new ArrayList<>();
    private String job = "";
    private String selected;
    private Component status;
    private boolean statusOk;
    private int statusTicks;
    private boolean resetArmed;
    private int ticks;
    private int fx, fy, W, H;

    public SkillTreeScreen(JsonObject data) {
        super(Component.translatable("rtshop.growth.title"));
        update(data);
    }

    /** 서버가 보낸 것: 레벨만이면 쌓아 두고, refresh 면 열린 화면만 새로 고치고, 아니면 연다. */
    public static void receive(String json) {
        JsonObject o;
        try {
            o = JsonParser.parseString(json).getAsJsonObject();
        } catch (RuntimeException e) {
            return;
        }
        ClientGrowth.receive(o);
        if (o.has("levelsOnly")) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen instanceof SkillTreeScreen s) {
            s.update(o);
        } else if (!o.has("refresh") || !o.get("refresh").getAsBoolean()) {
            mc.setScreen(new SkillTreeScreen(o));
        }
    }

    public void update(JsonObject o) {
        this.data = o;
        trees.clear();
        for (JsonElement e : o.getAsJsonArray("trees")) {
            JsonObject t = e.getAsJsonObject();
            JsonArray ca = t.getAsJsonArray("colors");
            int[] colors = new int[ca.size()];
            for (int i = 0; i < colors.length; i++) colors[i] = ca.get(i).getAsInt();
            List<Node> nodes = new ArrayList<>();
            for (JsonElement ne : t.getAsJsonArray("nodes")) {
                JsonObject n = ne.getAsJsonObject();
                Map<String, Double> fx = new LinkedHashMap<>();
                for (Map.Entry<String, JsonElement> f : n.getAsJsonObject("fx").entrySet()) fx.put(f.getKey(), f.getValue().getAsDouble());
                nodes.add(new Node(n.get("id").getAsString(), n.get("b").getAsInt(), n.get("t").getAsInt(), n.get("cost").getAsInt(), n.get("lv").getAsInt(), fx,
                        n.get("taken").getAsBoolean()));
            }
            trees.add(new Tree(t.get("job").getAsString(), t.get("name").getAsString(), t.get("icon").getAsString(), t.get("life").getAsBoolean(), colors, nodes));
        }
        String focus = o.has("focus") ? o.get("focus").getAsString() : "";
        if (tree(job) == null || (focus != null && !focus.isEmpty() && !o.get("refresh").getAsBoolean())) job = focus;
        if (tree(job) == null && !trees.isEmpty()) job = trees.get(0).job();
        if (selected != null && tree(job) != null && tree(job).node(selected) == null) selected = null;
        resetArmed = false;
    }

    public void showResult(Component msg, boolean ok) {
        status = msg;
        statusOk = ok;
        statusTicks = 160;
    }

    private Tree tree(String id) {
        for (Tree t : trees) if (t.job().equals(id)) return t;
        return null;
    }

    private int points() {
        return data.get("points").getAsInt();
    }

    private boolean current(String id) {
        return id.equals(data.get("combat").getAsString()) || id.equals(data.get("life").getAsString());
    }

    private int[] level(String id) {
        return ClientGrowth.level(id);
    }

    // ------------------------------------------------------------------ 자리

    @Override
    protected void init() {
        W = Math.min(this.width - 8, 470);
        H = Math.min(this.height - 8, 272);
        fx = (this.width - W) / 2;
        fy = (this.height - H) / 2;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void tick() {
        ticks++;
        if (statusTicks > 0 && --statusTicks == 0) status = null;
    }

    private int infoW() {
        return Math.max(130, Math.min(160, W * 34 / 100));
    }

    private int treeX() {
        return fx + 6;
    }

    private int treeY() {
        return fy + 50;
    }

    private int treeW() {
        return W - 18 - infoW();
    }

    private int treeH() {
        return H - 50 - 7;
    }

    private int infoX() {
        return treeX() + treeW() + 6;
    }

    /** 갈래 b 의 x (가운데 갈래가 뿌리 위). 왼쪽은 레벨 자, 칸 이름은 칸 오른쪽에 (오른쪽 끝 갈래의 이름 자리 78). */
    private int colX(int b) {
        int ruler = 36;
        int gap = Math.max(40, (treeW() - ruler - 78) / 2);
        return treeX() + ruler + b * gap;
    }

    private int rootY() {
        return treeY() + treeH() - 16;
    }

    /** 칸 t (0 ~ 4) 의 y, 끝 칸은 5. */
    private int rowY(int t) {
        int top = treeY() + 26, bottom = rootY() - 30;
        if (t >= 5) return top;
        return bottom - (bottom - top - 26) * t / 4;
    }

    private int nodeX(Node n) {
        return n.capstone() ? colX(1) : colX(n.branch());
    }

    private int nodeY(Node n) {
        return rowY(n.tier());
    }

    // ------------------------------------------------------------------ 상태

    /** 0 찍음 · 1 지금 찍을 수 있음 · 2 앞 칸 · 레벨이 모자람 · 3 점수만 모자람 · 4 지금 직업이 아님. */
    private int state(Tree t, Node n) {
        if (n.taken()) return 0;
        if (!current(t.job())) return 4;
        if (n.capstone()) {
            for (Node x : t.nodes()) if (!x.capstone() && !x.taken()) return 2;
        } else if (n.tier() > 0) {
            Node prev = t.node(n.id().charAt(0) + Integer.toString(n.tier()));
            if (prev == null || !prev.taken()) return 2;
        }
        if (t.life() && level(t.job())[0] < n.level()) return 2;
        return points() >= n.cost() ? 1 : 3;
    }

    // ------------------------------------------------------------------ 글

    private static boolean flat(String key) {
        return key.equals("maxHealth") || key.equals("armor");
    }

    /** 효과 값을 글로 ("+4%", "+2", 받는 피해는 "-2%"). */
    public static String value(String key, double v) {
        double shown = key.equals("damageTaken") ? -v : v;
        String sign = shown >= 0 ? "+" : "-";
        double a = Math.abs(shown);
        if (flat(key)) return sign + (a == Math.rint(a) ? Long.toString(Math.round(a)) : String.format(Locale.ROOT, "%.1f", a));
        double pct = a * 100;
        return sign + (Math.abs(pct - Math.rint(pct)) < 1e-6 ? Long.toString(Math.round(pct)) : String.format(Locale.ROOT, "%.1f", pct)) + "%";
    }

    public static String shortText(String key, double v) {
        return Component.translatable("rtshop.growth.fx." + key, value(key, v)).getString();
    }

    public static String longText(String key, double v) {
        return Component.translatable("rtshop.growth.fxl." + key, value(key, v)).getString();
    }

    private String label(Tree t, Node n) {
        if (n.capstone()) return Component.translatable("rtshop.growth." + t.job() + ".cap").getString();
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<String, Double> e : n.fx().entrySet()) {
            if (sb.length() > 0) sb.append(" · ");
            sb.append(shortText(e.getKey(), e.getValue()));
        }
        return sb.toString();
    }

    private static int argb(int rgb, int alpha) {
        return (alpha << 24) | (rgb & 0xFFFFFF);
    }

    private static int dim(int rgb, float f) {
        int r = (int) (((rgb >> 16) & 255) * f), gg = (int) (((rgb >> 8) & 255) * f), b = (int) ((rgb & 255) * f);
        return (r << 16) | (gg << 8) | b;
    }

    // ------------------------------------------------------------------ 그리기 도우미 (4.1.1: 매끈하게 — 사용자 12-08 19:12)

    private static final CleanFont.Size BIG = CleanFont.Size.BIG, BODY = CleanFont.Size.BODY, SMALL = CleanFont.Size.SMALL;
    private static final int SHADOW = 0xAA000000;

    private static void disc(GuiGraphics g, float cx, float cy, float r, int color) {
        Smooth.disc(g, cx, cy, r, color);
    }

    /** 고리: 바깥 반지름 r, 굵기 th (4.1.0 과 같은 자리). */
    private static void ring(GuiGraphics g, float cx, float cy, float r, float th, int color) {
        Smooth.ring(g, cx, cy, r - th / 2F, th, color);
    }

    private static void line(GuiGraphics g, float x0, float y0, float x1, float y1, float w, int color) {
        Smooth.line(g, x0, y0, x1, y1, w, color);
    }

    private static void diamond(GuiGraphics g, float cx, float cy, float r, int color) {
        Smooth.diamond(g, cx, cy, r, color);
    }

    private void text(GuiGraphics g, String str, float x, float y, int color, CleanFont.Size size, boolean bold) {
        CleanFont.draw(g, this.font, str, x, y, color, size, bold, 0);
    }

    private String clip(String str, float room, CleanFont.Size size, boolean bold) {
        return CleanFont.clip(this.font, str, room, size, bold);
    }

    /** 가죽 단추 그림은 그대로, 글자만 매끈하게. */
    private void button(GuiGraphics g, int x, int y, int w, int h, String label, boolean hover, boolean enabled) {
        Ui.button(g, this.font, x, y, w, h, "", hover, enabled);
        String l = clip(label, w - 8, BODY, false);
        int col = !enabled ? 0xFFB8A888 : hover ? 0xFFF2E4C4 : 0xFFE2D3B2;
        CleanFont.drawCentered(g, this.font, l, x + w / 2F, y + (h - 8) / 2F - 0.8F, col, BODY, false, 0);
    }

    /** 여러 줄 (폭 width) — 그린 줄 수. */
    private int lines(GuiGraphics g, String str, float x, float y, int width, int color, CleanFont.Size size, boolean bold, int max) {
        List<FormattedCharSequence> ls = CleanFont.split(this.font, str, width, size, bold);
        int n = Math.min(max, ls.size());
        for (int i = 0; i < n; i++) CleanFont.drawSeq(g, this.font, ls.get(i), x, y + i * 10, color, 0);
        return n;
    }

    // ------------------------------------------------------------------ 그리기

    @Override
    public void render(GuiGraphics g, int mx, int my, float partial) {
        this.renderBackground(g);
        Ui.woodFrame(g, fx, fy, W, H);
        Ui.titleBand(g, fx + 5, fy + 4, fx + W - 5, fy + 23);
        g.fill(fx + 5, fy + 22, fx + W - 5, fy + 23, Ui.C_GOLD_DARK);
        Tree t = tree(job);
        String title = t == null ? this.title.getString() : Component.translatable("rtshop.growth.title_job", t.name()).getString();
        CleanFont.draw(g, this.font, title, fx + 10, fy + 7, Ui.C_GOLD, BIG, true, SHADOW);
        // 오른쪽 위: 남은 스킬 포인트 · 마크 경험치 · 사기
        int bw = 54;
        int bx = fx + W - 10 - bw;
        int cost = data.get("cost").getAsInt(), xp = data.get("xp").getAsInt();
        boolean canBuy = xp >= cost || (Minecraft.getInstance().player != null && Minecraft.getInstance().player.getAbilities().instabuild);
        button(g, bx, fy + 6, bw, 14, Component.translatable("rtshop.growth.buy").getString(), Ui.inside(mx, my, bx, fy + 6, bw, 14), canBuy);
        String pts = Component.translatable("rtshop.growth.points", points()).getString();
        String xpl = Component.translatable("rtshop.growth.xp_line", Ui.num(xp), Ui.num(cost)).getString();
        int right = bx - 6;
        CleanFont.drawRight(g, this.font, pts, right, fy + 5, Ui.C_GOLD, BODY, true, SHADOW);
        CleanFont.drawRight(g, this.font, xpl, right, fy + 14.2F, Ui.C_CREAM, SMALL, false, 0);

        renderTabs(g, mx, my);
        renderTree(g, mx, my, t);
        renderInfo(g, mx, my, t);
        super.render(g, mx, my, partial);
        renderHover(g, mx, my, t);
    }

    private int tabX(int i) {
        int lifeGap = 0;
        for (int k = 0; k < i && k < trees.size(); k++) if (k > 0 && trees.get(k).life() != trees.get(k - 1).life()) lifeGap = 6;
        if (i < trees.size() && i > 0 && trees.get(i).life() != trees.get(i - 1).life()) lifeGap = 6;
        return fx + 8 + i * (TAB + 2) + lifeGap;
    }

    private void renderTabs(GuiGraphics g, int mx, int my) {
        int y = fy + 27;
        for (int i = 0; i < trees.size(); i++) {
            Tree t = trees.get(i);
            int x = tabX(i);
            boolean sel = t.job().equals(job), hover = Ui.inside(mx, my, x, y, TAB, 20);
            Ui.bevel(g, x, y, TAB, 20, sel ? Ui.C_PARCH : hover ? Ui.C_PARCH_DARK : Ui.C_PARCH_SHADE, Ui.C_PARCH_HI, Ui.C_SHADOW);
            Smooth.icon(g, Smooth.jobIcon(t.job()), x + 3, y + 2, 16, sel ? 0xFF3A2814 : 0xFF5A4630);   // 4.1.1: 아이템 그림 대신 선 아이콘
            if (current(t.job())) g.fill(x + 3, y + 17, x + TAB - 3, y + 19, 0xFF3FA34D);   // 지금 직업: 초록 밑줄
        }
        // 나무 그림 칸 오른쪽: 이 나무의 레벨 (생활) · 찍은 칸
        Tree t = tree(job);
        if (t == null) return;
        int x = tabX(trees.size() - 1) + TAB + 8;
        int spent = 0, full = 0, count = 0;
        for (Node n : t.nodes()) {
            full += n.cost();
            if (n.taken()) {
                spent += n.cost();
                count++;
            }
        }
        String a = t.life() ? levelText(t) : Component.translatable(current(t.job()) ? "rtshop.growth.current_job" : "rtshop.growth.not_current").getString();
        String b = Component.translatable("rtshop.growth.count", count, t.nodes().size(), spent, full).getString();
        int room = fx + W - 10 - x;
        text(g, clip(a, room, SMALL, false), x, y + 1, Ui.C_CREAM, SMALL, false);
        text(g, clip(b, room, SMALL, false), x, y + 10, Ui.C_PARCH_SHADE, SMALL, false);
    }

    private String levelText(Tree t) {
        int[] lv = level(t.job());
        return lv[0] >= 30 ? Component.translatable("rtshop.growth.level_max_line", t.name(), lv[0]).getString()
                : Component.translatable("rtshop.growth.level_line", t.name(), lv[0], Ui.num(lv[1]), Ui.num(lv[2])).getString();
    }

    private void renderTree(GuiGraphics g, int mx, int my, Tree t) {
        int x0 = treeX(), y0 = treeY(), w = treeW(), h = treeH();
        g.fill(x0, y0, x0 + w, y0 + h, 0xFF1E1610);
        g.fill(x0, y0, x0 + w, y0 + 1, 0xFF0C0804);
        g.fill(x0, y0, x0 + 1, y0 + h, 0xFF0C0804);
        g.fill(x0, y0 + h - 1, x0 + w, y0 + h, 0xFF5A4630);
        g.fill(x0 + w - 1, y0, x0 + w, y0 + h, 0xFF5A4630);
        if (t == null) return;
        int rootX = colX(1), rootY = rootY();
        // 생활 직업: 왼쪽에 레벨 자 (Lv 1 · 5 · 10 · 15 · 20 · 25)
        if (t.life()) {
            int lv = level(t.job())[0];
            for (int tier = 0; tier <= 5; tier++) {
                int need = tier == 5 ? 25 : new int[]{1, 5, 10, 15, 20}[tier];
                String s = Component.translatable("rtshop.growth.tier_lv", need).getString();
                text(g, s, x0 + 5, rowY(tier) - 4.3F, lv >= need ? 0xFFD8C08A : 0xFF6A5A48, SMALL, false);
            }
        }
        // 선: 뿌리 → 갈래의 첫 칸, 갈래 안, 갈래 끝 → 끝 칸
        for (Node n : t.nodes()) {
            int c = n.capstone() ? Ui.C_GOLD : t.colors()[n.branch()];
            int col = n.taken() ? argb(c, 255) : 0xFF4A3C2E;
            if (n.capstone()) {
                for (int b = 0; b < 3; b++) {
                    Node top = t.node((char) ('a' + b) + "5");
                    int lc = top != null && top.taken() ? argb(dim(t.colors()[b], 0.8F), 255) : 0xFF4A3C2E;
                    line(g, colX(b), rowY(4) - R, nodeX(n), nodeY(n) + R, 1.1F, lc);
                }
            } else if (n.tier() == 0) {
                line(g, rootX, rootY - 10, nodeX(n), nodeY(n) + R, 1.8F, col);
            } else {
                line(g, nodeX(n), nodeY(n) + R, nodeX(n), rowY(n.tier() - 1) - R, 1.8F, col);
            }
        }
        // 뿌리 (직업)
        disc(g, rootX, rootY, 11, 0xFF3A2A18);
        ring(g, rootX, rootY, 11, 1, Ui.C_GOLD);
        Smooth.icon(g, Smooth.jobIcon(t.job()), rootX - 7.5F, rootY - 7.5F, 15, Ui.C_GOLD);
        // 갈래 이름 (첫 칸 아래)
        for (int b = 0; b < 3; b++) {
            String s = Component.translatable("rtshop.growth." + t.job() + ".b" + b).getString();
            float sw = CleanFont.width(this.font, s, BODY, true);
            int ly = rowY(0) + R + 3;
            g.fill((int) Math.floor(colX(b) - sw / 2 - 3), ly - 2, (int) Math.ceil(colX(b) + sw / 2 + 3), ly + 9, 0xFF1E1610);   // 선이 글자를 가리지 않게 (12-08 화면 시험: 가운데 갈래 이름이 뿌리 선에 묻힘)
            CleanFont.drawCentered(g, this.font, s, colX(b), ly - 0.8F, argb(t.colors()[b], 255), BODY, true, 0);
        }
        // 칸
        for (Node n : t.nodes()) {
            int st = state(t, n);
            int cx = nodeX(n), cy = nodeY(n);
            int c = n.capstone() ? 0xE8B84A : t.colors()[n.branch()];
            boolean sel = n.id().equals(selected);
            boolean hover = Math.abs(mx - cx) <= R + 1 && Math.abs(my - cy) <= R + 1;
            if (n.capstone()) {
                int r = R + 3;
                if (sel) diamond(g, cx, cy, r + 3, 0xFFF6EBCB);
                diamond(g, cx, cy, r + 1, st == 0 ? 0xFFE8B84A : st == 1 ? pulse(c) : 0xFF6A5A48);
                diamond(g, cx, cy, r - 1, st == 0 ? argb(c, 255) : 0xFF2A2018);
            } else {
                if (sel) ring(g, cx, cy, R + 3, 1, 0xFFF6EBCB);
                if (st == 0) {
                    disc(g, cx, cy, R, argb(c, 255));
                    ring(g, cx, cy, R, 1, 0xFFF0D898);
                } else {
                    disc(g, cx, cy, R, 0xFF2A2018);
                    ring(g, cx, cy, R, 1, st == 1 ? pulse(c) : st == 3 ? argb(dim(c, 0.6F), 255) : 0xFF5A4A3A);
                    if (st == 1) ring(g, cx, cy, R + 2, 1, argb(c, 90 + (int) (60 * Math.sin(ticks * 0.25))));
                }
            }
            if (hover && !sel) ring(g, cx, cy, n.capstone() ? R + 5 : R + 2, 1, 0x80FFFFFF);
            // 이름 (칸 오른쪽, 끝 칸은 위)
            String s = label(t, n);
            int tc = st == 0 ? 0xFFEFE2C2 : st == 1 ? 0xFFD8C8A4 : 0xFF8A7A62;
            if (n.capstone()) {
                int room = treeW() - 20;
                CleanFont.drawCentered(g, this.font, clip(s, room, BODY, true), cx, cy - R - 15, st == 0 ? 0xFFE8B84A : 0xFFB8A070, BODY, true, 0);
            } else {
                int room = (n.branch() < 2 ? colX(n.branch() + 1) - 12 : treeX() + treeW() - 4) - (cx + R + 3);
                text(g, clip(s, room, SMALL, false), cx + R + 3, cy - 4.3F, tc, SMALL, false);
            }
        }
        // 설명 줄 (맨 아래 왼쪽)
        String legend = Component.translatable("rtshop.growth.legend").getString();
        text(g, clip(legend, colX(1) - 16 - x0 - 6, SMALL, false), x0 + 5, y0 + h - 11, 0xFF8A7A62, SMALL, false);
    }

    private int pulse(int rgb) {
        float f = 0.75F + 0.25F * (float) Math.sin(ticks * 0.25);
        return argb(dim(rgb, Mth.clamp(f, 0.5F, 1F)), 255);
    }

    private int resetBtnY() {
        return treeY() + treeH() - 18;
    }

    private void renderInfo(GuiGraphics g, int mx, int my, Tree t) {
        int x = infoX(), y0 = treeY(), w = infoW(), h = treeH();
        Ui.bevel(g, x, y0, w, h, Ui.C_PARCH, Ui.C_PARCH_HI, Ui.C_PARCH_SHADE);
        if (t == null) return;
        int y = y0 + 6;
        Node n = selected == null ? null : t.node(selected);
        if (n == null) {
            y += 10 * lines(g, Component.translatable("rtshop.growth.pick_node").getString(), x + 7, y - 0.8F, w - 14, Ui.C_INK_SOFT, BODY, false, 6);
        } else {
            int c = n.capstone() ? 0x8A5E14 : dim(t.colors()[n.branch()], 0.55F);
            String head = n.capstone() ? Component.translatable("rtshop.growth." + t.job() + ".cap").getString()
                    : Component.translatable("rtshop.growth." + t.job() + ".b" + n.branch()).getString() + " " + (n.tier() + 1);
            text(g, clip(head, w - 14, BODY, true), x + 7, y - 0.8F, argb(c, 255), BODY, true);
            y += 12;
            for (Map.Entry<String, Double> e : n.fx().entrySet()) {
                y += 10 * lines(g, "▲ " + longText(e.getKey(), e.getValue()), x + 7, y - 0.8F, w - 14, Ui.C_GREEN, BODY, false, 4);
            }
            y += 3;
            int st = state(t, n);
            List<String> req = new ArrayList<>();
            req.add(Component.translatable("rtshop.growth.cost", n.cost()).getString());
            if (n.capstone()) req.add(Component.translatable("rtshop.growth.req_all").getString());
            else if (n.tier() > 0) req.add(Component.translatable("rtshop.growth.req_prev").getString());
            if (t.life()) req.add(Component.translatable("rtshop.growth.req_level", t.name(), n.level()).getString());
            for (String r : req) {
                y += 10 * lines(g, "• " + r, x + 7, y - 0.8F, w - 14, Ui.C_INK_SOFT, BODY, false, 3);
            }
            if (st == 4) {
                y += 10 * lines(g, Component.translatable("rtshop.growth.not_current").getString(), x + 7, y - 0.8F, w - 14, Ui.C_RED, BODY, false, 3);
            }
            int by = y + 4;   // 12-08 화면 시험: 고정 자리(위에서 118)면 생활 직업의 알림 · 레벨 보너스 줄과 겹쳤다 → 설명 바로 아래
            String lab = st == 0 ? Component.translatable("rtshop.growth.taken_mark").getString() : Component.translatable("rtshop.growth.take").getString();
            button(g, x + w - 66, by, 60, 16, lab, Ui.inside(mx, my, x + w - 66, by, 60, 16), st == 1);
            takeY = by;
        }
        // 생활 직업: 레벨 보너스
        int ly = resetBtnY() - 32;
        if (t.life()) {
            int[] lv = level(t.job());
            double mul = 1.0 + 0.5 * (Math.max(1, Math.min(30, lv[0])) - 1) / 29.0;
            String s = Component.translatable("rtshop.growth.level_mul", String.format(Locale.ROOT, "%.2f", mul)).getString();
            lines(g, s, x + 7, ly - 0.8F, w - 14, Ui.C_INK_SOFT, BODY, false, 2);
        }
        // 결과 알림
        if (status != null) {
            List<FormattedCharSequence> ls = CleanFont.split(this.font, status.getString(), w - 14, BODY, false);
            int sy = ly - 10 * Math.min(2, ls.size()) - 2;
            for (int i = 0; i < Math.min(2, ls.size()); i++) {
                CleanFont.drawSeq(g, this.font, ls.get(i), x + 7, sy + i * 10 - 0.8F, statusOk ? Ui.C_GREEN : Ui.C_RED, 0);
            }
        }
        // 되돌리기
        boolean any = false;
        for (Node k : t.nodes()) any |= k.taken();
        boolean atNpc = data.get("atNpc").getAsBoolean();
        long resetCost = data.get("resetCost").getAsLong();
        if (atNpc) {
            String lab = resetArmed ? Component.translatable("rtshop.growth.reset_again").getString()
                    : Component.translatable("rtshop.growth.reset", Ui.num(resetCost)).getString();
            boolean en = any && ClientEconomy.wallet >= resetCost;
            button(g, x + 6, resetBtnY(), w - 12, 15, lab, Ui.inside(mx, my, x + 6, resetBtnY(), w - 12, 15), en);
        } else {
            String s = Component.translatable("rtshop.growth.reset_where", Ui.num(resetCost)).getString();
            lines(g, s, x + 7, resetBtnY() - 4.8F, w - 14, Ui.C_INK_SOFT, BODY, false, 2);
        }
    }

    private int takeY = -1000;

    /** 말풍선도 매끈한 글꼴로. */
    private Component tip(String str, int color) {
        return CleanFont.of(str, BODY, false).withStyle(st -> st.withColor(color & 0xFFFFFF));
    }

    private void renderHover(GuiGraphics g, int mx, int my, Tree t) {
        for (int i = 0; i < trees.size(); i++) {
            int x = tabX(i), y = fy + 27;
            if (Ui.inside(mx, my, x, y, TAB, 20)) {
                Tree k = trees.get(i);
                List<Component> tip = new ArrayList<>();
                tip.add(tip(k.name(), 0xFFFFFF));
                if (current(k.job())) tip.add(tip(Component.translatable("rtshop.growth.current_job").getString(), 0x55FF55));
                if (k.life()) tip.add(tip(levelText(k), 0xAAAAAA));
                g.renderComponentTooltip(this.font, tip, mx, my);
                return;
            }
        }
        if (t == null) return;
        Node n = hit(t, mx, my);
        if (n != null && !n.id().equals(selected)) {
            List<Component> tip = new ArrayList<>();
            tip.add(tip(n.capstone() ? Component.translatable("rtshop.growth." + t.job() + ".cap").getString()
                    : Component.translatable("rtshop.growth." + t.job() + ".b" + n.branch()).getString() + " " + (n.tier() + 1), 0xFFFFFF));
            for (Map.Entry<String, Double> e : n.fx().entrySet()) tip.add(tip(longText(e.getKey(), e.getValue()), 0x55FF55));
            tip.add(tip(Component.translatable("rtshop.growth.cost", n.cost()).getString(), 0xAAAAAA));
            g.renderComponentTooltip(this.font, tip, mx, my);
        }
    }

    private Node hit(Tree t, double mx, double my) {
        for (Node n : t.nodes()) {
            int r = n.capstone() ? R + 4 : R + 2;
            if (Math.abs(mx - nodeX(n)) <= r && Math.abs(my - nodeY(n)) <= r) return n;
        }
        return null;
    }

    // ------------------------------------------------------------------ 누르기

    private void click() {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK.value(), 1.0F));
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (button != 0) return super.mouseClicked(mx, my, button);
        for (int i = 0; i < trees.size(); i++) {
            if (Ui.inside(mx, my, tabX(i), fy + 27, TAB, 20)) {
                if (!trees.get(i).job().equals(job)) {
                    job = trees.get(i).job();
                    selected = null;
                    resetArmed = false;
                    click();
                }
                return true;
            }
        }
        int bw = 54, bx = fx + W - 10 - bw;
        if (Ui.inside(mx, my, bx, fy + 6, bw, 14)) {
            click();
            ClientCmd.send("rtshop skills buy");
            return true;
        }
        Tree t = tree(job);
        if (t == null) return super.mouseClicked(mx, my, button);
        Node n = hit(t, mx, my);
        if (n != null) {
            selected = n.id();
            click();
            return true;
        }
        int x = infoX(), w = infoW();
        Node sel = selected == null ? null : t.node(selected);
        if (sel != null && Ui.inside(mx, my, x + w - 66, takeY, 60, 16) && state(t, sel) == 1) {
            click();
            ClientCmd.send("rtshop skills take " + t.job() + " " + sel.id());
            return true;
        }
        if (data.get("atNpc").getAsBoolean() && Ui.inside(mx, my, x + 6, resetBtnY(), w - 12, 15)) {
            boolean any = false;
            for (Node k : t.nodes()) any |= k.taken();
            if (any) {
                click();
                if (!resetArmed) {
                    resetArmed = true;
                } else {
                    resetArmed = false;
                    ClientCmd.send("rtshop skills reset " + t.job());
                }
            }
            return true;
        }
        return super.mouseClicked(mx, my, button);
    }

    // ------------------------------------------------------------------ 점검용

    public static SkillTreeScreen current() {
        return Minecraft.getInstance().screen instanceof SkillTreeScreen s ? s : null;
    }

    public String jobForTest() {
        return job;
    }

    public int pointsForTest() {
        return data == null ? -1 : points();
    }

    public boolean takenForTest(String jobId, String node) {
        Tree t = tree(jobId);
        Node n = t == null ? null : t.node(node);
        return n != null && n.taken();
    }

    public void selectForTest(String jobId, String node) {
        job = jobId;
        selected = node;
    }

    /** 고른 칸의 [찍기] 를 누른 것처럼. 눌렀으면 true. */
    public boolean takeForTest() {
        Tree t = tree(job);
        Node n = t == null || selected == null ? null : t.node(selected);
        if (n == null || state(t, n) != 1) return false;
        ClientCmd.send("rtshop skills take " + t.job() + " " + n.id());
        return true;
    }

    public int stateForTest(String node) {
        Tree t = tree(job);
        Node n = t == null ? null : t.node(node);
        return n == null ? -1 : state(t, n);
    }

    /** 칸 하나의 화면 자리 (점검: 마우스 누르기). */
    public int[] nodePosForTest(String node) {
        Tree t = tree(job);
        Node n = t == null ? null : t.node(node);
        return n == null ? null : new int[]{nodeX(n), nodeY(n)};
    }
}
