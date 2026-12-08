package com.rtshop.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.rtshop.RtShop;
import com.rtshop.arrow.ArrowKind;
import com.rtshop.arrow.ArrowPick;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ProjectileWeaponItem;
import net.minecraft.world.item.alchemy.PotionUtils;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.List;

/**
 * 4.0.0 지금 쏠 화살 표시 (사용자 12-08 15:23 「조준점 아래 표시를 거슬리지 않는 다른 디자인 · 위치 설정」, 15:41 「나를 바탕으로 단점을 보완 · 핫바 오른쪽은 피하기」,
 * 시안 q3): 활 · 쇠뇌를 들 때만, 핫바 왼쪽(왼손 칸보다 더 바깥)에 은은한 둥근 뒤판 + 화살 그림 + 테두리 두른 개수.
 * <ul>
 *   <li>평소: 설정한 진하기 (40 / 70 / 100 %, 처음 70)</li>
 *   <li>바꾸는 순간: 또렷 + 앞 · 다음 화살이 양옆에 흐리게 1초 + 위에 이름 1.5초</li>
 *   <li>당기는 동안: 또렷 + 금빛 고리가 당긴 만큼 (다 당기면 은은히 빛남)</li>
 *   <li>적을 때: 8발 아래 주황 · 0 이면 빨강 / 분열: ↔ 가로 · ↕ 세로 / 재사용 대기(최초의 불꽃): 남은 만큼 금빛 테</li>
 * </ul>
 * /rtshop hud 에서 끌어 옮기기 · 크기 · 평소 진하기 · 숨기기 · 처음 자리로.
 */
public final class ArrowHud {
    private ArrowHud() {
    }

    /** 뒤판 지름 (배율 1). */
    public static final int BASE = 28;
    private static long changedAt = -100000L;
    private static ItemStack prevIcon = ItemStack.EMPTY, nextIcon = ItemStack.EMPTY;
    private static float alphaNow = -1F;
    private static long lastFrame;
    /** 점검용: 마지막으로 그린 상태. */
    public static volatile String lastDrawnForTest = "";

    /** 손에 든 활 · 쇠뇌 (오른손 먼저). 없으면 빈 것. */
    public static ItemStack weapon(Player p) {
        if (p == null) return ItemStack.EMPTY;
        if (p.getMainHandItem().getItem() instanceof ProjectileWeaponItem) return p.getMainHandItem();
        if (p.getOffhandItem().getItem() instanceof ProjectileWeaponItem) return p.getOffhandItem();
        return ItemStack.EMPTY;
    }

    /** 바퀴 · 넘기기로 바꾼 뒤: 이름과 앞 · 다음을 잠깐 보인다. */
    public static void switched(List<ArrowPick.Choice> list, String key) {
        changedAt = Util.getMillis();
        prevIcon = ItemStack.EMPTY;
        nextIcon = ItemStack.EMPTY;
        int n = list.size(), at = -1;
        for (int i = 0; i < n; i++) if (list.get(i).key().equals(key)) at = i;
        if (at >= 0 && n > 1) {
            prevIcon = list.get(Math.floorMod(at - 1, n)).icon();
            nextIcon = list.get(Math.floorMod(at + 1, n)).icon();
        }
    }

    public static int size() {
        return Math.max(12, Math.round(BASE * (float) ClientConfig.get().arrowHudScale));
    }

    /** {x, y, w, h}: 처음 자리는 핫바 왼쪽 — 왼손 칸(오른손잡이면 핫바 왼쪽에 그려짐)보다 10칸 더 바깥, 핫바 가운데 높이. */
    public static int[] bounds(int sw, int sh) {
        ClientConfig c = ClientConfig.get();
        int s = size(), x, y;
        if (c.arrowHudX < 0 || c.arrowHudY < 0) {
            Minecraft mc = Minecraft.getInstance();
            boolean offLeft = mc.player == null || mc.player.getMainArm() == HumanoidArm.RIGHT;
            int left = sw / 2 - 91 - (offLeft ? 29 : 0);
            x = left - 10 - s;
            y = sh - 11 - s / 2;
        } else {
            x = (int) Math.round(c.arrowHudX * sw);
            y = (int) Math.round(c.arrowHudY * sh);
        }
        x = Math.max(0, Math.min(sw - s, x));
        y = Math.max(0, Math.min(sh - s, y));
        return new int[]{x, y, s, s};
    }

    /** 가방(왼손 + 가방)에 있는 이 열쇠의 화살 수. */
    public static int countOf(Player p, String key) {
        if (key == null || key.isEmpty()) return 0;
        int n = ArrowPick.matches(p.getOffhandItem(), key) ? p.getOffhandItem().getCount() : 0;
        for (ItemStack s : p.getInventory().items) if (ArrowPick.matches(s, key)) n += s.getCount();
        return n;
    }

    /** 열쇠에서 그림 하나 (가방에 없을 때 — 고른 것이 다 떨어졌거나 돌아오는 중). */
    static ItemStack iconFor(String key) {
        String base = ArrowPick.base(key);
        if (base.isEmpty()) return new ItemStack(Items.ARROW);
        String id = base, pot = "";
        int h = base.indexOf('#');
        if (h >= 0) {
            id = base.substring(0, h);
            pot = base.substring(h + 1);
        }
        ResourceLocation rl = ResourceLocation.tryParse(id);
        Item it = rl == null ? null : ForgeRegistries.ITEMS.getValue(rl);
        if (it == null || it == Items.AIR) return new ItemStack(Items.ARROW);
        ItemStack s = new ItemStack(it);
        if (!pot.isEmpty()) {
            ResourceLocation prl = ResourceLocation.tryParse(pot);
            var potion = prl == null ? null : ForgeRegistries.POTIONS.getValue(prl);
            if (potion != null) PotionUtils.setPotion(s, potion);
        }
        return s;
    }

    /** 분열 화살이면 1 가로 · 2 세로, 아니면 0. */
    static int splitMode(String chosen, String key) {
        if (!ArrowPick.base(key.isEmpty() ? chosen : key).equals(RtShop.MODID + ":" + ArrowKind.SPLIT.itemId())) return 0;
        return ArrowPick.vertical(chosen) && ArrowPick.base(chosen).equals(RtShop.MODID + ":" + ArrowKind.SPLIT.itemId()) ? 2 : 1;
    }

    /** 활: 당긴 힘 0~1 · 쇠뇌: 장전 0~1. 당기지 않으면 0. */
    static float drawPower(Player p) {
        if (!p.isUsingItem() || !(p.getUseItem().getItem() instanceof ProjectileWeaponItem)) return 0F;
        int t = p.getTicksUsingItem();
        if (p.getUseItem().getItem() instanceof CrossbowItem) {
            return Math.min(1F, t / (float) Math.max(1, CrossbowItem.getChargeDuration(p.getUseItem())));
        }
        return BowItem.getPowerForTime(t);
    }

    public static void render(GuiGraphics g, int sw, int sh) {
        try {
            render0(g, sw, sh);
        } catch (Throwable t) {
            Fx2D.abort();
            RenderSystem.setShaderColor(1F, 1F, 1F, 1F);
            com.rtshop.util.Safe.report("ArrowHud.render", t);
        }
    }

    private static void render0(GuiGraphics g, int sw, int sh) {
        Minecraft mc = Minecraft.getInstance();
        ClientConfig c = ClientConfig.get();
        Player p = mc.player;
        if (!c.arrowHudEnabled || mc.options.hideGui || p == null || p.isSpectator() || mc.screen instanceof HudEditScreen) {
            alphaNow = -1F;
            return;
        }
        ItemStack weapon = weapon(p);
        if (weapon.isEmpty()) {
            alphaNow = -1F;
            return;
        }
        String chosen = ArrowPick.clientKey == null ? "" : ArrowPick.clientKey;
        ItemStack ammo = p.getProjectile(weapon);
        boolean creative = p.getAbilities().instabuild;
        String key = ArrowPick.keyOf(ammo);
        int count = countOf(p, key);
        ItemStack icon = ammo.isEmpty() ? iconFor(chosen) : ammo;
        float cool = 0F;
        // 고른 화살이 재사용 대기 중이면(최초의 불꽃이 돌아오는 중) 그것을 보이고 남은 만큼 금빛 테
        if (!chosen.isEmpty()) {
            ItemStack ci = iconFor(chosen);
            float cd = p.getCooldowns().getCooldownPercent(ci.getItem(), mc.getFrameTime());
            if (cd > 0F && !ci.is(Items.ARROW)) {
                icon = ci;
                cool = cd;
                key = ArrowPick.base(chosen);
                count = countOf(p, key);
            }
        }
        boolean showCount = !(creative && count == 0) && !com.rtshop.arrow.FirstFlame.is(icon);   // 최초의 불꽃은 한 발뿐 — 수 대신 금빛 테
        long now = Util.getMillis();
        float since = (now - changedAt) / 1000F;
        float power = drawPower(p);
        float target = power > 0F || since < 1.2F ? 1F : c.arrowHudAlpha / 100F;
        if (count == 0 && !creative) target = Math.max(target, 0.9F);
        float dt = alphaNow < 0F ? 1F : Math.min(1F, (now - lastFrame) / 160F);
        alphaNow = alphaNow < 0F ? target : alphaNow + (target - alphaNow) * dt;
        lastFrame = now;
        String name = icon.getHoverName().getString();
        int split = splitMode(chosen, key);
        if (split > 0) name += " · " + Component.translatable(split == 2 ? "rtshop.arrow.split_v_short" : "rtshop.arrow.split_h_short").getString();
        int[] b = bounds(sw, sh);
        g.pose().pushPose();
        g.pose().translate(0, 0, 180);
        draw(g, b[0], b[1], b[2], icon, count, showCount, alphaNow, power, split, since, cool, name, prevIcon, nextIcon);
        g.pose().popPose();
        lastDrawnForTest = ForgeRegistries.ITEMS.getKey(icon.getItem()) + "×" + count + (split == 2 ? "|v" : split == 1 ? "|h" : "") + (cool > 0 ? " cool" : "")
                + (power > 0 ? " draw" : "") + " a" + Math.round(alphaNow * 100);
    }

    /** /rtshop hud 의 미리보기: 불꽃 화살 32발, 지금 진하기 그대로. */
    public static void drawPreview(GuiGraphics g, int[] b) {
        ItemStack s = new ItemStack(com.rtshop.arrow.EffectArrows.item(ArrowKind.FIRE));
        draw(g, b[0], b[1], b[2], s, 32, true, ClientConfig.get().arrowHudAlpha / 100F, 0F, 0, 99F, 0F, "", ItemStack.EMPTY, ItemStack.EMPTY);
    }

    static void draw(GuiGraphics g, int x, int y, int s, ItemStack icon, int count, boolean showCount, float a, float power, int split,
                     float since, float cool, String name, ItemStack prev, ItemStack next) {
        Minecraft mc = Minecraft.getInstance();
        Font font = mc.font;
        float k = s / (float) BASE;
        float cx = x + s / 2F, cy = y + s / 2F, r = s / 2F;
        long now = Util.getMillis();
        // 1) 뒤판: 가운데가 진하고 가장자리로 사라지는 둥근 그림자 (밝은 하늘 · 눈 위에서도 그림이 보이게)
        Fx2D.begin(g, false);
        Fx2D.glow(cx, cy, r, Fx2D.rgba(0x0B0907, 0.62F * a), Fx2D.rgba(0x0B0907, 0F));
        if (cool > 0F) {
            Fx2D.ring(cx, cy, r - 2.4F * k, r - 0.8F * k, Fx2D.rgba(0x000000, 0.45F), Fx2D.rgba(0x000000, 0.45F));
            Fx2D.arc(cx, cy, r - 2.4F * k, r - 0.8F * k, -90F, -90F + 360F * (1F - cool), 0xF0FFD36A, 0xF0E0A040);
        }
        Fx2D.end();
        // 2) 당기는 동안: 금빛 고리가 당긴 만큼 (다 당기면 은은한 빛)
        if (power > 0F) {
            float pulse = 0.5F + 0.5F * (float) Math.sin(now / 110.0);
            Fx2D.begin(g, true);
            Fx2D.arc(cx, cy, r - 2.2F * k, r - 0.7F * k, -90F, -90F + 360F * Math.min(1F, power), Fx2D.rgba(0xFFD878, 0.9F), Fx2D.rgba(0xFFB040, 0.6F));
            if (power >= 1F) Fx2D.glow(cx, cy, r * 1.08F, Fx2D.rgba(0xFFC860, 0.20F + 0.12F * pulse), 0);
            Fx2D.end();
        }
        // 3) 바꾼 뒤 1초: 앞 · 다음이 양옆에 흐리게
        float side = since < 0.7F ? 0.45F : since < 1.0F ? 0.45F * (1F - (since - 0.7F) / 0.3F) : 0F;
        if (side > 0.01F) {
            float sk = 0.55F * k;
            item(g, prev, cx - r - 5F * k, cy, sk, side);
            item(g, next, cx + r + 5F * k, cy, sk, side);
        }
        // 4) 화살 그림
        item(g, icon, cx, cy, k, a * (cool > 0F ? 0.55F : 1F));
        // 5) 개수: 테두리 두른 숫자 (8발 아래 주황 · 0 빨강)
        int ta = Math.round(255 * Math.max(a, count == 0 ? 0.9F : 0F));
        if (showCount && ta >= 8) {
            String n = Integer.toString(count);
            int col = count == 0 ? 0xFF5A50 : count < 8 ? 0xFFA640 : 0xFFFFFF;
            float ts = Math.max(0.75F, k);
            g.pose().pushPose();
            g.pose().translate(cx + r - 1F * k - font.width(n) * ts, cy + r - 8.5F * ts, 40);
            g.pose().scale(ts, ts, 1F);
            outlined(g, font, n, 0, 0, (ta << 24) | col, ta);
            g.pose().popPose();
        }
        // 6) 분열: ↔ 가로 · ↕ 세로 (왼쪽 위)
        if (split > 0 && ta >= 8) {
            g.pose().pushPose();
            g.pose().translate(x + 1.5F * k, y + 1.5F * k, 40);
            g.pose().scale(k, k, 1F);
            splitMark(g, split == 2, ta);
            g.pose().popPose();
        }
        // 7) 바꾼 뒤 1.5초: 위에 이름
        float na = since < 1.2F ? 1F : since < 1.5F ? 1F - (since - 1.2F) / 0.3F : 0F;
        if (na > 0.02F && name != null && !name.isEmpty()) {
            int w = RaidText.w(font, name, RaidText.SANS);
            int bx = Math.round(cx - w / 2F) - 3, by = y - 12;
            int bga = Math.round(200 * na), fa = Math.max(8, Math.round(255 * na));
            g.pose().pushPose();
            g.pose().translate(0, 0, 40);
            g.fill(bx, by, bx + w + 6, by + 11, bga << 24 | 0x15100B);
            g.fill(bx, by + 10, bx + w + 6, by + 11, Math.round(150 * na) << 24 | 0xC8A050);
            RaidText.draw(g, font, name, RaidText.SANS, bx + 3, by + 2, fa << 24 | 0xF2E6C8);
            g.pose().popPose();
        }
    }

    /** (cx, cy) 가운데에 크기 k 로 아이템 그림 (진하기 a). */
    static void item(GuiGraphics g, ItemStack s, float cx, float cy, float k, float a) {
        if (s == null || s.isEmpty() || a <= 0.01F) return;
        RenderSystem.enableBlend();
        RenderSystem.setShaderColor(1F, 1F, 1F, Math.min(1F, a));
        g.pose().pushPose();
        g.pose().translate(cx, cy, 0);
        g.pose().scale(k, k, 1F);
        g.renderItem(s, -8, -8);
        g.pose().popPose();
        g.flush();
        RenderSystem.setShaderColor(1F, 1F, 1F, 1F);
    }

    static void outlined(GuiGraphics g, Font font, String s, int x, int y, int color, int alpha) {
        int o = Math.min(255, Math.round(alpha * 0.85F)) << 24;
        for (int dx = -1; dx <= 1; dx++) {
            for (int dy = -1; dy <= 1; dy++) {
                if (dx != 0 || dy != 0) g.drawString(font, s, x + dx, y + dy, o, false);
            }
        }
        g.drawString(font, s, x, y, color, false);
    }

    /** 7×7 칸 안에 두 갈래 화살표 (어두운 테두리 + 밝은 선). */
    static void splitMark(GuiGraphics g, boolean vertical, int alpha) {
        int dark = Math.round(alpha * 0.85F) << 24, light = alpha << 24 | 0xF4E9C8;
        int[][] px = vertical
                ? new int[][]{{3, 0}, {2, 1}, {3, 1}, {4, 1}, {3, 2}, {3, 3}, {3, 4}, {2, 5}, {3, 5}, {4, 5}, {3, 6}}
                : new int[][]{{0, 3}, {1, 2}, {1, 3}, {1, 4}, {2, 3}, {3, 3}, {4, 3}, {5, 2}, {5, 3}, {5, 4}, {6, 3}};
        for (int[] q : px) g.fill(q[0] - 1, q[1] - 1, q[0] + 2, q[1] + 2, dark);
        for (int[] q : px) g.fill(q[0], q[1], q[0] + 1, q[1] + 1, light);
    }
}
