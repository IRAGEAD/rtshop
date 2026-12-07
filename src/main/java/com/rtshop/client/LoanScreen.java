package com.rtshop.client;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.rtshop.RtShop;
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
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.List;

/**
 * 3.99.1 대여 장비 고르기 — 사용자가 고른 시안 「가 · 대여 진열대」 (docs/design/l1/l1_1_shelf.png, 장비 의뢰의 진열대와 같은 짜임).
 * 왼쪽: 직업마다 한 줄 (내 직업 줄이 맨 위 · 금빛), 칸마다 후보 장비 (초록 점 = 고르지 않으면 빌려주는 내 직업 추천 · 금테 = 지금 빌린 것).
 * 오른쪽: 고른 장비의 능력치(지금 내 장비와 견줌) · 대여 규칙. 아래: [이것으로 빌리기] · [지금 것 그대로].
 * 퀘스트를 받을 때 서버가 보낸다 — 다른 창(대화 등)이 열려 있으면 그 창이 닫힌 뒤에 연다. 고르면 서버가 바꿔 주고 창이 닫힌다.
 */
@Mod.EventBusSubscriber(modid = RtShop.MODID, value = Dist.CLIENT)
public class LoanScreen extends Screen {
    private static final int W = 344, H = 226, SLOT = 20;

    private JsonObject data;
    private final List<JsonObject> rows = new ArrayList<>();
    private String item = "";
    private int fx, fy;
    /** 다른 창이 닫히기를 기다리는 내용. */
    private static JsonObject pending;
    private static int pendingAge;
    /** 점검용 */
    public static int rendersForTest, slotsDrawnForTest, deferredForTest;
    public static String lastCommandForTest = "";
    public static JsonObject lastViewForTest;

    public LoanScreen(JsonObject o) {
        super(Component.translatable("rtshop.loan.choose.title"));
        set(o);
    }

    public static void open(JsonObject o) {
        lastViewForTest = o;
        Minecraft mc = Minecraft.getInstance();
        if (o.has("chosen") && o.get("chosen").getAsBoolean()) {   // 방금 골랐다 — 창을 닫는다
            pending = null;
            if (mc.screen instanceof LoanScreen) mc.setScreen(null);
            return;
        }
        if (mc.screen instanceof LoanScreen l) l.set(o);
        else if (mc.screen != null || Cinematic.active()) {
            pending = o;   // 퀘스트를 받는 대화 · 장면이 끝난 뒤에
            pendingAge = 0;
            deferredForTest++;
        } else mc.setScreen(new LoanScreen(o));
    }

    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent e) {
        try {
            onTick$safe(e);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("LoanScreen.onTick", rtshop$t);
        }
    }

    private static void onTick$safe(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END || pending == null) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            pending = null;
            return;
        }
        if (++pendingAge > 20 * 60 * 5) {   // 고를 수 있는 때(5분)가 지났다
            pending = null;
            return;
        }
        if (mc.screen == null && !Cinematic.active()) {
            JsonObject o = pending;
            pending = null;
            mc.setScreen(new LoanScreen(o));
        }
    }

    private void set(JsonObject o) {
        data = o;
        rows.clear();
        for (JsonElement e : o.getAsJsonArray("rows")) rows.add(e.getAsJsonObject());
        if (item.isEmpty() || find(item) == null) item = now().isEmpty() ? firstRec() : now();
    }

    private String now() {
        return data.has("now") ? data.get("now").getAsString() : "";
    }

    private JsonObject find(String id) {
        for (JsonObject r : rows) for (JsonElement e : r.getAsJsonArray("items")) if (e.getAsJsonObject().get("id").getAsString().equals(id)) return e.getAsJsonObject();
        return null;
    }

    private String firstRec() {
        String first = "";
        for (JsonObject r : rows) {
            for (JsonElement e : r.getAsJsonArray("items")) {
                JsonObject it = e.getAsJsonObject();
                if (first.isEmpty()) first = it.get("id").getAsString();
                if (it.get("rec").getAsBoolean()) return it.get("id").getAsString();
            }
        }
        return first;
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

    private int listX() {
        return fx + 10;
    }

    private int listY() {
        return fy + 46;
    }

    private int detailX() {
        return fx + 112;
    }

    private int detailW() {
        return W - 112 - 10;
    }

    /** 장비 칸 자리 {x, y} 와 ID (차례대로). */
    private List<int[]> slotPos(List<String> ids) {
        List<int[]> out = new ArrayList<>();
        for (int r = 0; r < rows.size(); r++) {
            int y = listY() + 4 + r * (SLOT + 7), i = 0;
            for (JsonElement e : rows.get(r).getAsJsonArray("items")) {
                ids.add(e.getAsJsonObject().get("id").getAsString());
                out.add(new int[]{listX() + 44 + i * (SLOT + 3), y});
                i++;
            }
        }
        return out;
    }

    private int[] chooseBtn() {
        return new int[]{detailX() + 8, fy + H - 28, 104, 18};
    }

    private int[] keepBtn() {
        return new int[]{detailX() + 116, fy + H - 28, detailW() - 124, 18};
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
        String sub = Component.translatable("rtshop.loan.choose.sub", data.get("title").getAsString()).getString();
        Ui.scaledText(g, font, Ui.clip(font, sub, (int) ((W - 20) / 0.8F)), fx + 10, fy + 28, 0.8F, Ui.C_CREAM, false);
        String job = data.has("job") ? data.get("job").getAsString() : "";
        String mineName = "";
        for (JsonObject r : rows) if (r.get("mine").getAsBoolean()) mineName = r.get("name").getAsString();
        String jl = job.isEmpty() || mineName.isEmpty() ? Component.translatable("rtshop.loan.choose.nojob").getString()
                : Component.translatable("rtshop.loan.choose.job", mineName).getString();
        Ui.scaledText(g, font, jl, fx + 10, fy + 37, 0.7F, 0xFFC8B48A, false);
        // 왼쪽: 직업마다 한 줄
        int lx = listX(), ly = listY(), lh = fy + H - 8 - ly;
        Ui.bevel(g, lx, ly, 96, lh, Ui.C_WOOD_DARK, Ui.C_WOOD, Ui.C_SHADOW);
        for (int r = 0; r < rows.size(); r++) {
            JsonObject row = rows.get(r);
            boolean mine = row.get("mine").getAsBoolean();
            int y = ly + 4 + r * (SLOT + 7);
            Ui.scaledText(g, font, Ui.clip(font, row.get("name").getAsString(), 50), lx + 5, y + 6, 0.8F, mine ? Ui.C_GOLD : Ui.C_CREAM, false);
        }
        List<String> ids = new ArrayList<>();
        List<int[]> pos = slotPos(ids);
        ItemStack hover = ItemStack.EMPTY;
        for (int i = 0; i < ids.size(); i++) {
            int[] p = pos.get(i);
            String id = ids.get(i);
            JsonObject it = find(id);
            ItemStack s = CommissionScreen.stack(id);
            boolean on = id.equals(item), h = Ui.inside(mx, my, p[0], p[1], SLOT - 2, SLOT - 2), lent = id.equals(now());
            g.fill(p[0], p[1], p[0] + SLOT - 2, p[1] + SLOT - 2, on ? 0xFF8A6430 : h ? 0xFF5E4426 : 0xFF2A1A0C);
            int edge = on ? Ui.C_GOLD : lent ? 0xFF8FD18A : 0;
            if (edge != 0) {
                g.fill(p[0] - 1, p[1] - 1, p[0] + SLOT - 1, p[1], edge);
                g.fill(p[0] - 1, p[1] + SLOT - 2, p[0] + SLOT - 1, p[1] + SLOT - 1, edge);
                g.fill(p[0] - 1, p[1], p[0], p[1] + SLOT - 2, edge);
                g.fill(p[0] + SLOT - 2, p[1], p[0] + SLOT - 1, p[1] + SLOT - 2, edge);
            }
            g.renderItem(s, p[0] + 1, p[1] + 1);
            slotsDrawnForTest++;
            if (it != null && it.get("rec").getAsBoolean()) {
                g.pose().pushPose();
                g.pose().translate(0, 0, 200);
                g.fill(p[0] + SLOT - 6, p[1] + 1, p[0] + SLOT - 3, p[1] + 4, 0xFF5EC86A);
                g.pose().popPose();
            }
            if (h) hover = s;
        }
        drawDetail(g, mx, my);
        super.render(g, mx, my, partial);
        if (!hover.isEmpty()) g.renderTooltip(font, hover, mx, my);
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
        int dx = detailX(), dy = listY(), dw = detailW(), dh = fy + H - 34 - dy;
        Ui.bevel(g, dx, dy, dw, dh, Ui.C_PARCH, Ui.C_PARCH_HI, Ui.C_PARCH_SHADE);
        JsonObject it = find(item);
        if (it != null) {
            ItemStack s = CommissionScreen.stack(item);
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
            int by = dy + 27, bx = tx;
            if (it.get("rec").getAsBoolean()) {
                String rec = Component.translatable("rtshop.loan.choose.rec").getString();
                g.fill(bx, by, bx + font.width(rec) + 6, by + 10, 0xFF3F7A3A);
                g.drawString(font, rec, bx + 3, by + 1, 0xFFF0F0E0, false);
                bx += font.width(rec) + 9;
            }
            if (item.equals(now())) {
                String nowS = Component.translatable("rtshop.loan.choose.now").getString();
                g.fill(bx, by, bx + font.width(nowS) + 6, by + 10, 0xFF7A5A1A);
                g.drawString(font, nowS, bx + 3, by + 1, 0xFFF8E8C0, false);
            }
            // 능력치 (지금 내 장비와 견줌)
            int y = dy + 48;
            EquipmentSlot slot = LivingEntity.getEquipmentSlotForItem(s);
            ItemStack mine = minecraft.player == null ? ItemStack.EMPTY : minecraft.player.getItemBySlot(slot);
            if (com.rtshop.quest.LoanGear.is(mine) && data.get("quest").getAsString().equals(com.rtshop.quest.LoanGear.questOf(mine))) mine = ItemStack.EMPTY;   // 지금 빌린 것과는 견주지 않는다
            if (slot.getType() == EquipmentSlot.Type.ARMOR) {
                stat(g, dx + 8, y, "rtshop.commission.stat_armor", sum(s, slot, Attributes.ARMOR), sum(mine, slot, Attributes.ARMOR));
                stat(g, dx + 8, y + 10, "rtshop.commission.stat_tough", sum(s, slot, Attributes.ARMOR_TOUGHNESS), sum(mine, slot, Attributes.ARMOR_TOUGHNESS));
            } else if (s.getItem() instanceof net.minecraft.world.item.ProjectileWeaponItem && sum(s, slot, Attributes.ATTACK_DAMAGE) == 0
                    || s.canPerformAction(net.minecraftforge.common.ToolActions.SHIELD_BLOCK) && sum(s, slot, Attributes.ATTACK_DAMAGE) == 0) {
                for (FormattedCharSequence line : font.split(Component.translatable("rtshop.commission.stat_ranged"), dw - 16)) {
                    g.drawString(font, line, dx + 8, y, Ui.C_INK_SOFT, false);
                    y += 10;
                }
                y = dy + 48;
            } else {
                stat(g, dx + 8, y, "rtshop.commission.stat_attack", 1 + sum(s, slot, Attributes.ATTACK_DAMAGE), 1 + sum(mine, slot, Attributes.ATTACK_DAMAGE));
                stat(g, dx + 8, y + 10, "rtshop.commission.stat_speed", 4 + sum(s, slot, Attributes.ATTACK_SPEED), 4 + sum(mine, slot, Attributes.ATTACK_SPEED));
            }
            // 대여 규칙
            int ry = y + 26;
            String[] lines = {Component.translatable("rtshop.loan.choose.rule_zone", data.has("zone") ? data.get("zone").getAsInt() : 48).getString(),
                    Component.translatable("rtshop.loan.choose.rule_back").getString(),
                    Component.translatable("start".equals(data.get("mode").getAsString()) ? "rtshop.loan.choose.later" : "rtshop.loan.choose.like").getString()};
            for (int i = 0; i < lines.length; i++) {
                for (FormattedCharSequence line : font.split(Component.literal("· " + lines[i]), (int) ((dw - 16) / 0.75F))) {
                    if (ry > dy + dh - 9) break;
                    g.pose().pushPose();
                    g.pose().translate(dx + 8, ry, 0);
                    g.pose().scale(0.75F, 0.75F, 1F);
                    g.drawString(font, line, 0, 0, i == 2 ? 0xFF7A4A10 : Ui.C_INK, false);
                    g.pose().popPose();
                    ry += 8;
                }
            }
        }
        int[] a = chooseBtn(), k = keepBtn();
        boolean can = it != null && !item.equals(now());
        Ui.button(g, font, a[0], a[1], a[2], a[3], Component.translatable("rtshop.loan.choose.btn").getString(), can && Ui.inside(mx, my, a[0], a[1], a[2], a[3]), can);
        Ui.button(g, font, k[0], k[1], k[2], k[3], Ui.clip(font, Component.translatable("rtshop.loan.choose.keep").getString(), k[2] - 6), Ui.inside(mx, my, k[0], k[1], k[2], k[3]), true);
    }

    private void stat(GuiGraphics g, int x, int y, String key, double now, double mine) {
        g.drawString(font, Component.translatable(key).getString(), x, y, Ui.C_INK_SOFT, false);
        g.drawString(font, Ui.num(Math.round(now * 100) / 100.0), x + 52, y, Ui.C_INK, false);
        double d = Math.round((now - mine) * 100) / 100.0;
        if (Math.abs(d) > 1e-6) g.drawString(font, (d > 0 ? "▲ " : "▼ ") + Ui.num(Math.abs(d)), x + 82, y, d > 0 ? 0xFF2F7A2A : 0xFFA02C1E, false);
        Ui.scaledText(g, font, Component.translatable("rtshop.commission.stat_now", Ui.num(Math.round(mine * 100) / 100.0)).getString(), x + 124, y + 1, 0.75F, Ui.C_INK_SOFT, false);
    }

    // ------------------------------------------------------------------ 누르기

    private void click() {
        if (minecraft != null) minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
    }

    private void send(String cmd) {
        lastCommandForTest = cmd;
        if (minecraft != null && minecraft.player != null) ClientCmd.send(cmd);
    }

    /** 점검용: 이 장비를 골라 [이것으로 빌리기] 를 누른다. */
    public boolean chooseForTest(String id) {
        if (find(id) == null || id.equals(now())) return false;
        item = id;
        send("rtshop loan choose " + data.get("quest").getAsString() + " " + id);
        return true;
    }

    public List<String> idsForTest() {
        List<String> ids = new ArrayList<>();
        slotPos(ids);
        return ids;
    }

    public String selectedForTest() {
        return item;
    }

    public static boolean pendingForTest() {
        return pending != null;
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (button != 0) return super.mouseClicked(mx, my, button);
        List<String> ids = new ArrayList<>();
        List<int[]> pos = slotPos(ids);
        for (int i = 0; i < ids.size(); i++) {
            int[] p = pos.get(i);
            if (Ui.inside(mx, my, p[0], p[1], SLOT - 2, SLOT - 2)) {
                item = ids.get(i);
                click();
                return true;
            }
        }
        int[] a = chooseBtn(), k = keepBtn();
        if (Ui.inside(mx, my, k[0], k[1], k[2], k[3])) {
            click();
            onClose();
            return true;
        }
        if (Ui.inside(mx, my, a[0], a[1], a[2], a[3])) {
            if (find(item) != null && !item.equals(now())) {
                click();
                send("rtshop loan choose " + data.get("quest").getAsString() + " " + item);
            }
            return true;
        }
        return super.mouseClicked(mx, my, button);
    }
}
