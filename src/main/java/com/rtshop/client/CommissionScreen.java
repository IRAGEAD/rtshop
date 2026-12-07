package com.rtshop.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.List;

/**
 * 3.98.0 장비 의뢰 — 고르는 창 (사용자에게 보인 시안 「가 · 진열대 (목록 + 자세히)」, docs/design/c1/c1_1_shelf.png).
 * 위: 묶음(장) 단추 · 의뢰 사슬의 진행. 왼쪽: 갈래별 선반에 묶음의 장비 (★ 빌려 써 본 장비 · 추천 = 내 전투 직업 · ✓ 이미 받음).
 * 오른쪽: 고른 장비의 능력치(지금 내 장비와 견줌) · 수수료 · 브람이 말하는 내력. 아래: [이것으로 · 수수료] 또는 사슬이 끝난 뒤 [다시 의뢰 · 수수료].
 * 단추는 명령으로 보낸다 (/rtshop commission pick · again) — 서버가 새 내용을 보내면 창이 그대로 바뀐다.
 */
public class CommissionScreen extends Screen {
    private static final int W = 360, H = 232, SLOT = 20, PER_ROW = 6, LEFT_W = 6 * SLOT + 16;

    private JsonObject data;
    private final List<JsonObject> bundles = new ArrayList<>();
    private int sel;
    private String item = "";
    private int fx, fy;
    /** 점검용 */
    public static int rendersForTest, slotsDrawnForTest;
    public static String lastCommandForTest = "";
    public static JsonObject lastViewForTest;

    public CommissionScreen(JsonObject o) {
        super(Component.translatable("rtshop.commission.title"));
        set(o);
    }

    public static void open(JsonObject o) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen instanceof CommissionScreen c) c.set(o);
        else mc.setScreen(new CommissionScreen(o));
    }

    private void set(JsonObject o) {
        String keepBundle = bundles.isEmpty() ? null : bundles.get(sel).get("id").getAsString();
        data = o;
        bundles.clear();
        for (JsonElement e : o.getAsJsonArray("bundles")) bundles.add(e.getAsJsonObject());
        String want = keepBundle != null ? keepBundle : o.has("focus") ? o.get("focus").getAsString() : null;
        sel = 0;
        for (int i = 0; i < bundles.size(); i++) if (bundles.get(i).get("id").getAsString().equals(want)) sel = i;
        if (item.isEmpty() || find(item) == null || got(find(item))) item = firstChoice();
        lastViewForTest = o;
    }

    private JsonObject cur() {
        return bundles.isEmpty() ? null : bundles.get(sel);
    }

    private JsonObject find(String id) {
        JsonObject b = cur();
        if (b == null) return null;
        for (JsonElement g : b.getAsJsonArray("groups")) {
            for (JsonElement e : g.getAsJsonObject().getAsJsonArray("items")) {
                if (e.getAsJsonObject().get("id").getAsString().equals(id)) return e.getAsJsonObject();
            }
        }
        return null;
    }

    private static boolean got(JsonObject it) {
        return it != null && it.has("got") && it.get("got").getAsBoolean();
    }

    /** 처음 보일 장비: 받지 않은 것 가운데 내 직업에 맞는 것, 없으면 받지 않은 첫 것. */
    private String firstChoice() {
        JsonObject b = cur();
        if (b == null) return "";
        String any = "", first = "", rec = "";
        for (JsonElement g : b.getAsJsonArray("groups")) {
            for (JsonElement e : g.getAsJsonObject().getAsJsonArray("items")) {
                JsonObject it = e.getAsJsonObject();
                String id = it.get("id").getAsString();
                if (any.isEmpty()) any = id;
                if (got(it)) continue;
                if (first.isEmpty()) first = id;
                if (rec.isEmpty() && rec(it)) rec = id;
            }
        }
        return !rec.isEmpty() ? rec : !first.isEmpty() ? first : any;
    }

    static ItemStack stack(String id) {
        ResourceLocation rl = ResourceLocation.tryParse(id);
        Item it = rl == null ? null : ForgeRegistries.ITEMS.getValue(rl);
        return it == null ? ItemStack.EMPTY : new ItemStack(it);
    }

    /** 내 전투 직업에 맞는 장비인가 (서버가 정해 보냄 — Commissions.recommended). */
    static boolean rec(JsonObject it) {
        return it != null && it.has("rec") && it.get("rec").getAsBoolean();
    }

    @Override
    protected void init() {
        fx = (width - W) / 2;
        fy = (height - H) / 2;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    // ------------------------------------------------------------------ 자리

    private int topY() {
        return fy + 28;
    }

    private int shelfX() {
        return fx + 8;
    }

    private int shelfY() {
        return topY() + 30;
    }

    private int detailX() {
        return shelfX() + LEFT_W + 6;
    }

    private int detailW() {
        return W - LEFT_W - 22;
    }

    /** 장비 칸 자리 {x, y} (차례대로), 갈래 머리 줄 자리는 heads 에. */
    private List<int[]> slotPos(List<String> ids, List<int[]> heads, List<String> headNames) {
        List<int[]> out = new ArrayList<>();
        JsonObject b = cur();
        if (b == null) return out;
        int x0 = shelfX() + 8, y = shelfY() + 5;
        for (JsonElement g : b.getAsJsonArray("groups")) {
            JsonObject gj = g.getAsJsonObject();
            heads.add(new int[]{x0, y});
            headNames.add(gj.get("name").getAsString());
            y += 10;
            int i = 0;
            for (JsonElement e : gj.getAsJsonArray("items")) {
                ids.add(e.getAsJsonObject().get("id").getAsString());
                out.add(new int[]{x0 + (i % PER_ROW) * SLOT, y + (i / PER_ROW) * SLOT});
                i++;
            }
            y += ((i + PER_ROW - 1) / PER_ROW) * SLOT + 4;
        }
        return out;
    }

    /** 아래 단추 {x, y, w, h}. */
    private int[] actionBtn() {
        return new int[]{detailX() + 8, fy + H - 30, detailW() - 16 - 58, 18};
    }

    private int[] closeBtn() {
        return new int[]{detailX() + detailW() - 8 - 54, fy + H - 30, 54, 18};
    }

    // ------------------------------------------------------------------ 그리기

    @Override
    public void render(GuiGraphics g, int mx, int my, float partial) {
        renderBackground(g);
        rendersForTest++;
        Ui.woodFrame(g, fx, fy, W, H);
        Ui.titleBand(g, fx + 5, fy + 4, fx + W - 5, fy + 23);
        g.fill(fx + 5, fy + 22, fx + W - 5, fy + 23, Ui.C_GOLD_DARK);
        String t = title.getString();
        g.drawString(font, t, fx + (W - font.width(t)) / 2, fy + 9, Ui.C_GOLD, true);
        String wallet = Ui.num(data.has("wallet") ? data.get("wallet").getAsLong() : 0) + " G";
        Ui.scaledText(g, font, wallet, fx + W - 12 - font.width(wallet) * 0.8F, fy + 10, 0.8F, Ui.C_CREAM, false);
        JsonObject b = cur();
        if (b == null) {
            super.render(g, mx, my, partial);
            return;
        }
        // 묶음 단추 (장이 둘 이상 열렸으면)
        int ty = topY();
        int bx = fx + 8;
        for (int i = 0; i < bundles.size(); i++) {
            JsonObject x = bundles.get(i);
            String label = Component.translatable(x.get("chapter").getAsInt() >= 5 ? "rtshop.commission.finale" : "rtshop.commission.chapter", x.get("chapter").getAsInt()).getString();
            int bw = font.width(label) + 14;
            boolean on = i == sel;
            Ui.button(g, font, bx, ty, bw, 14, (on ? "▸ " : "") + label, Ui.inside(mx, my, bx, ty, bw, 14), true);
            bx += bw + 3;
        }
        // 묶음 이름과 의뢰 사슬
        String bt = b.get("title").getAsString();
        g.drawString(font, Ui.clip(font, bt, 150), fx + 10, ty + 17, Ui.C_GOLD, false);
        drawChain(g, b, fx + W - 12, ty + 2);
        // 왼쪽: 선반
        int sx = shelfX(), sy = shelfY(), sh = fy + H - 8 - sy;
        Ui.bevel(g, sx, sy, LEFT_W, sh, Ui.C_WOOD_DARK, Ui.C_WOOD, Ui.C_SHADOW);
        List<String> ids = new ArrayList<>();
        List<int[]> heads = new ArrayList<>();
        List<String> names = new ArrayList<>();
        List<int[]> pos = slotPos(ids, heads, names);
        for (int i = 0; i < heads.size(); i++) Ui.scaledText(g, font, names.get(i), heads.get(i)[0], heads.get(i)[1], 0.75F, Ui.C_GOLD, false);
        ItemStack hover = ItemStack.EMPTY;
        for (int i = 0; i < ids.size(); i++) {
            int[] p = pos.get(i);
            JsonObject it = find(ids.get(i));
            ItemStack s = stack(ids.get(i));
            boolean on = ids.get(i).equals(item), h = Ui.inside(mx, my, p[0], p[1], SLOT - 2, SLOT - 2);
            g.fill(p[0], p[1], p[0] + SLOT - 2, p[1] + SLOT - 2, on ? 0xFF8A6430 : h ? 0xFF5E4426 : 0xFF2A1A0C);
            g.fill(p[0], p[1] + SLOT - 3, p[0] + SLOT - 2, p[1] + SLOT - 2, 0xFF6B4A24);
            if (on) {
                g.fill(p[0] - 1, p[1] - 1, p[0] + SLOT - 1, p[1], Ui.C_GOLD);
                g.fill(p[0] - 1, p[1] + SLOT - 2, p[0] + SLOT - 1, p[1] + SLOT - 1, Ui.C_GOLD);
                g.fill(p[0] - 1, p[1], p[0], p[1] + SLOT - 2, Ui.C_GOLD);
                g.fill(p[0] + SLOT - 2, p[1], p[0] + SLOT - 1, p[1] + SLOT - 2, Ui.C_GOLD);
            }
            g.renderItem(s, p[0] + 1, p[1] + 1);
            slotsDrawnForTest++;
            g.pose().pushPose();
            g.pose().translate(0, 0, 200);
            if (got(it)) {
                g.fill(p[0], p[1], p[0] + SLOT - 2, p[1] + SLOT - 2, 0x99000000);
                g.drawString(font, "✓", p[0] + SLOT - 9, p[1] + SLOT - 11, 0xFF8FD18A, true);
            }
            if (it != null && it.has("seen") && it.get("seen").getAsBoolean()) g.drawString(font, "★", p[0], p[1] - 1, 0xFFFFE08A, true);
            if (rec(it) && !got(it)) g.fill(p[0] + SLOT - 6, p[1] + 1, p[0] + SLOT - 3, p[1] + 4, 0xFF5EC86A);
            g.pose().popPose();
            if (h) hover = s;
        }
        Ui.scaledText(g, font, Ui.clip(font, Component.translatable("rtshop.commission.legend").getString(), (int) ((LEFT_W - 12) / 0.62F)), sx + 6, fy + H - 18, 0.62F, 0xFFC8B48A, false);
        // 오른쪽: 자세히
        drawDetail(g, mx, my);
        super.render(g, mx, my, partial);
        if (!hover.isEmpty()) g.renderTooltip(font, hover, mx, my);
    }

    private void drawChain(GuiGraphics g, JsonObject b, int right, int y) {
        JsonArray chain = b.getAsJsonArray("chain");
        int n = chain.size();
        if (n == 0) return;
        int step = 22, x = right - n * step;
        for (int i = 0; i < n; i++) {
            JsonObject c = chain.get(i).getAsJsonObject();
            String st = c.get("state").getAsString();
            boolean opt = c.has("optional") && c.get("optional").getAsBoolean();
            int cx = x + i * step + step / 2;
            if (i < n - 1) g.fill(cx + 5, y + 5, cx + step - 5, y + 6, "done".equals(st) ? Ui.C_GOLD : 0xFF5A4630);
            int col = "done".equals(st) ? 0xFF6FCB6A : "now".equals(st) || "next".equals(st) ? Ui.C_GOLD : 0xFF8A7A66;
            g.fill(cx - 5, y, cx + 5, y + 11, 0xFF20140A);
            g.fill(cx - 5, y, cx + 5, y + 1, col);
            g.fill(cx - 5, y + 10, cx + 5, y + 11, col);
            g.fill(cx - 5, y, cx - 4, y + 11, col);
            g.fill(cx + 4, y, cx + 5, y + 11, col);
            String mark = "done".equals(st) ? "✓" : opt ? "?" : String.valueOf(i + 1);
            g.drawString(font, mark, cx - font.width(mark) / 2, y + 2, col, false);
        }
        // 지금 의뢰의 이름
        String now = "";
        for (int i = 0; i < n; i++) {
            JsonObject c = chain.get(i).getAsJsonObject();
            String st = c.get("state").getAsString();
            if ("now".equals(st) || "next".equals(st)) {
                now = Component.translatable("now".equals(st) ? "rtshop.commission.chain_now" : "rtshop.commission.chain_next", c.get("title").getAsString()).getString();
                break;
            }
        }
        if (b.has("chainDone") && b.get("chainDone").getAsBoolean()) now = Component.translatable("rtshop.commission.chain_done").getString();
        if (!now.isEmpty()) Ui.scaledText(g, font, Ui.clip(font, now, (int) ((n * step + 40) / 0.75F)), right - font.width(now) * 0.75F, y + 15, 0.75F, Ui.C_CREAM, false);
    }

    private static double sum(ItemStack s, EquipmentSlot slot, Attribute a) {
        double n = 0;
        try {
            for (AttributeModifier m : s.getAttributeModifiers(slot).get(a)) if (m.getOperation() == AttributeModifier.Operation.ADDITION) n += m.getAmount();
        } catch (Throwable ignored) {
        }
        return n;
    }

    private void drawDetail(GuiGraphics g, int mx, int my) {
        int dx = detailX(), dy = shelfY(), dw = detailW(), dh = fy + H - 44 - dy;
        Ui.bevel(g, dx, dy, dw, dh, Ui.C_PARCH, Ui.C_PARCH_HI, Ui.C_PARCH_SHADE);
        JsonObject b = cur();
        JsonObject it = find(item);
        if (b == null || it == null) {
            g.drawString(font, Component.translatable("rtshop.commission.pick_one").getString(), dx + 8, dy + 8, Ui.C_INK_SOFT, false);
            drawButtons(g, mx, my, null);
            return;
        }
        ItemStack s = stack(item);
        // 큰 그림
        g.fill(dx + 6, dy + 6, dx + 42, dy + 42, 0x40000000);
        g.pose().pushPose();
        g.pose().translate(dx + 8, dy + 8, 0);
        g.pose().scale(2F, 2F, 1F);
        g.renderItem(s, 0, 0);
        g.pose().popPose();
        int tx = dx + 48;
        g.drawString(font, Ui.clip(font, s.getHoverName().getString(), dw - 54), tx, dy + 7, 0xFF2C4A7A, false);
        ResourceLocation rl = ForgeRegistries.ITEMS.getKey(s.getItem());
        String mod = rl == null ? "" : net.minecraftforge.fml.ModList.get().getModContainerById(rl.getNamespace())
                .map(c -> c.getModInfo().getDisplayName()).orElse(rl.getNamespace());
        Ui.scaledText(g, font, Ui.clip(font, mod, (int) ((dw - 54) / 0.75F)), tx, dy + 18, 0.75F, Ui.C_INK_SOFT, false);
        int y = dy + 26;
        if (rec(it)) {
            String rec = Component.translatable("rtshop.commission.recommended").getString();
            g.fill(tx, y, tx + font.width(rec) + 6, y + 10, 0xFF3F7A3A);
            g.drawString(font, rec, tx + 3, y + 1, 0xFFF0F0E0, false);
            y += 12;
        }
        if (it.has("seen") && it.get("seen").getAsBoolean()) {
            Ui.scaledText(g, font, "★ " + Component.translatable("rtshop.commission.seen").getString(), tx, y, 0.75F, 0xFF8A6A1A, false);
        }
        // 능력치 (지금 내 장비와 견줌)
        y = dy + 48;
        EquipmentSlot slot = LivingEntity.getEquipmentSlotForItem(s);
        ItemStack mine = minecraft.player == null ? ItemStack.EMPTY : minecraft.player.getItemBySlot(slot);
        if (slot.getType() == EquipmentSlot.Type.ARMOR) {
            stat(g, dx + 8, y, "rtshop.commission.stat_armor", sum(s, slot, Attributes.ARMOR), sum(mine, slot, Attributes.ARMOR));
            stat(g, dx + 8, y + 10, "rtshop.commission.stat_tough", sum(s, slot, Attributes.ARMOR_TOUGHNESS), sum(mine, slot, Attributes.ARMOR_TOUGHNESS));
        } else if (s.getItem() instanceof net.minecraft.world.item.ProjectileWeaponItem && sum(s, slot, Attributes.ATTACK_DAMAGE) == 0) {
            // 활 · 쇠뇌: 근접 공격력은 뜻이 없다 — 자세한 능력치는 칸의 툴팁으로
            for (FormattedCharSequence line : font.split(Component.translatable("rtshop.commission.stat_ranged"), dw - 16)) {
                g.drawString(font, line, dx + 8, y, Ui.C_INK_SOFT, false);
                y += 10;
            }
            y = dy + 48;
        } else {
            stat(g, dx + 8, y, "rtshop.commission.stat_attack", 1 + sum(s, slot, Attributes.ATTACK_DAMAGE), 1 + sum(mine, slot, Attributes.ATTACK_DAMAGE));
            stat(g, dx + 8, y + 10, "rtshop.commission.stat_speed", 4 + sum(s, slot, Attributes.ATTACK_SPEED), 4 + sum(mine, slot, Attributes.ATTACK_SPEED));
        }
        // 수수료
        long fee = it.get("fee").getAsLong(), price = it.has("price") ? it.get("price").getAsLong() : 0;
        String feeLine = price > 0
                ? Component.translatable("rtshop.commission.fee_line", Ui.num(fee), Ui.compact(price), data.get("feePct").getAsInt()).getString()
                : Component.translatable("rtshop.commission.fee_only", Ui.num(fee)).getString();
        g.drawString(font, Ui.clip(font, feeLine, dw - 16), dx + 8, y + 23, 0xFF7A4A10, false);
        // 내력
        String lore = it.has("lore") ? it.get("lore").getAsString() : "";
        int ly = y + 36;
        if (!lore.isEmpty()) {
            Ui.scaledText(g, font, Component.translatable("rtshop.commission.lore_head").getString(), dx + 8, ly, 0.75F, Ui.C_INK_SOFT, false);
            ly += 9;
            for (FormattedCharSequence line : font.split(Component.literal("「" + lore + "」"), (int) ((dw - 16) / 0.8F))) {
                if (ly > dy + dh - 10) break;
                g.pose().pushPose();
                g.pose().translate(dx + 8, ly, 0);
                g.pose().scale(0.8F, 0.8F, 1F);
                g.drawString(font, line, 0, 0, Ui.C_INK, false);
                g.pose().popPose();
                ly += 8;
            }
        }
        drawButtons(g, mx, my, it);
    }

    private void stat(GuiGraphics g, int x, int y, String key, double now, double mine) {
        g.drawString(font, Component.translatable(key).getString(), x, y, Ui.C_INK_SOFT, false);
        String v = Ui.num(Math.round(now * 100) / 100.0);
        g.drawString(font, v, x + 52, y, Ui.C_INK, false);
        double d = Math.round((now - mine) * 100) / 100.0;
        if (Math.abs(d) > 1e-6) {
            String dv = (d > 0 ? "▲ " : "▼ ") + Ui.num(Math.abs(d));
            g.drawString(font, dv, x + 82, y, d > 0 ? 0xFF2F7A2A : 0xFFA02C1E, false);
        }
        Ui.scaledText(g, font, Component.translatable("rtshop.commission.stat_now", Ui.num(Math.round(mine * 100) / 100.0)).getString(), x + 124, y + 1, 0.75F, Ui.C_INK_SOFT, false);
    }

    /** 지금 누를 수 있는 일: "pick" · "again" · "" (아무것도). */
    String action(JsonObject it) {
        JsonObject b = cur();
        if (b == null || it == null || got(it)) return "";
        if (b.get("picks").getAsInt() > 0) return "pick";
        if (b.get("chainDone").getAsBoolean()) return "again";
        return "";
    }

    private boolean againReady() {
        JsonObject b = cur();
        if (b == null) return false;
        for (JsonElement e : b.getAsJsonArray("again")) {
            JsonObject a = e.getAsJsonObject();
            if (a.get("have").getAsInt() < a.get("count").getAsInt()) return false;
        }
        return true;
    }

    private void drawButtons(GuiGraphics g, int mx, int my, JsonObject it) {
        int[] a = actionBtn(), c = closeBtn();
        String act = action(it);
        JsonObject b = cur();
        long fee = it == null ? 0 : it.get("fee").getAsLong();
        long wallet = data.has("wallet") ? data.get("wallet").getAsLong() : 0;
        if ("pick".equals(act)) {
            boolean ok = wallet >= fee;
            Ui.button(g, font, a[0], a[1], a[2], a[3], Component.translatable("rtshop.commission.btn_pick", Ui.num(fee)).getString(), ok && Ui.inside(mx, my, a[0], a[1], a[2], a[3]), ok);
            String left = Component.translatable("rtshop.commission.picks_left", b.get("picks").getAsInt()).getString();
            Ui.scaledText(g, font, left, a[0], a[1] - 9, 0.75F, Ui.C_INK_SOFT, false);
        } else if ("again".equals(act)) {
            boolean ok = wallet >= fee && againReady();
            Ui.button(g, font, a[0], a[1], a[2], a[3], Component.translatable("rtshop.commission.btn_again", Ui.num(fee)).getString(), ok && Ui.inside(mx, my, a[0], a[1], a[2], a[3]), ok);
            Ui.scaledText(g, font, Ui.clip(font, againLine(), (int) ((detailW() - 16) / 0.7F)), a[0], a[1] - 9, 0.7F, againReady() ? Ui.C_GREEN : Ui.C_RED, false);
        } else if (it != null && got(it)) {
            Ui.scaledText(g, font, Component.translatable("rtshop.commission.already").getString(), a[0], a[1] + 5, 0.8F, Ui.C_INK_SOFT, false);
        } else if (b != null) {
            Ui.scaledText(g, font, Ui.clip(font, Component.translatable("rtshop.commission.need_order").getString(), (int) ((a[2]) / 0.75F)), a[0], a[1] + 5, 0.75F, Ui.C_INK_SOFT, false);
        }
        Ui.button(g, font, c[0], c[1], c[2], c[3], Component.translatable("rtshop.commission.close").getString(), Ui.inside(mx, my, c[0], c[1], c[2], c[3]), true);
    }

    /** 다시 의뢰의 재료 줄: 「재료: 네더라이트 주괴 2/2 · 희귀 보석 0/1 …」. */
    private String againLine() {
        JsonObject b = cur();
        StringBuilder sb = new StringBuilder(Component.translatable("rtshop.commission.again_mats").getString());
        boolean first = true;
        for (JsonElement e : b.getAsJsonArray("again")) {
            JsonObject a = e.getAsJsonObject();
            String name = a.has("name") ? a.get("name").getAsString() : stack(a.get("item").getAsString().split(",")[0]).getHoverName().getString();
            sb.append(first ? " " : " · ").append(name).append(' ').append(a.get("have").getAsInt()).append('/').append(a.get("count").getAsInt());
            first = false;
        }
        return sb.toString();
    }

    // ------------------------------------------------------------------ 누르기

    private void click() {
        if (minecraft != null) minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
    }

    private void send(String cmd) {
        lastCommandForTest = cmd;
        if (minecraft != null && minecraft.player != null) ClientCmd.send(cmd);
    }

    /** 점검용: 지금 고른 장비로 아래 단추를 누른다. */
    public boolean pressActionForTest() {
        String act = action(find(item));
        if (act.isEmpty()) return false;
        send("rtshop commission " + act + " " + cur().get("id").getAsString() + " " + item);
        return true;
    }

    public String selectedForTest() {
        return item;
    }

    public String actionForTest() {
        return action(find(item));
    }

    public void selectForTest(String id) {
        if (find(id) != null) item = id;
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (button != 0) return super.mouseClicked(mx, my, button);
        JsonObject b = cur();
        // 묶음 단추
        int bx = fx + 8;
        for (int i = 0; i < bundles.size(); i++) {
            JsonObject x = bundles.get(i);
            String label = Component.translatable(x.get("chapter").getAsInt() >= 5 ? "rtshop.commission.finale" : "rtshop.commission.chapter", x.get("chapter").getAsInt()).getString();
            int bw = font.width(label) + 14;
            if (Ui.inside(mx, my, bx, topY(), bw, 14)) {
                if (i != sel) {
                    sel = i;
                    item = firstChoice();
                    click();
                }
                return true;
            }
            bx += bw + 3;
        }
        // 장비 칸
        List<String> ids = new ArrayList<>();
        List<int[]> pos = slotPos(ids, new ArrayList<>(), new ArrayList<>());
        for (int i = 0; i < ids.size(); i++) {
            int[] p = pos.get(i);
            if (Ui.inside(mx, my, p[0], p[1], SLOT - 2, SLOT - 2)) {
                item = ids.get(i);
                click();
                return true;
            }
        }
        int[] a = actionBtn(), c = closeBtn();
        if (Ui.inside(mx, my, c[0], c[1], c[2], c[3])) {
            click();
            onClose();
            return true;
        }
        if (b != null && Ui.inside(mx, my, a[0], a[1], a[2], a[3])) {
            JsonObject it = find(item);
            String act = action(it);
            long fee = it == null ? 0 : it.get("fee").getAsLong();
            long wallet = data.has("wallet") ? data.get("wallet").getAsLong() : 0;
            if (!act.isEmpty() && wallet >= fee && (!"again".equals(act) || againReady())) {
                click();
                send("rtshop commission " + act + " " + b.get("id").getAsString() + " " + item);
            }
            return true;
        }
        return super.mouseClicked(mx, my, button);
    }
}
