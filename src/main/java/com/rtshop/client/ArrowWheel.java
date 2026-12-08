package com.rtshop.client;

import com.rtshop.RtShop;
import com.rtshop.arrow.ArrowPick;
import com.rtshop.net.ShopNet;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.List;

/**
 * 4.0.0 화살 바꾸기 (사용자 12-08 15:07 · 15:16 「화살 변경은 화살 바퀴로」, 시안 q1 나):
 * 활 · 쇠뇌를 들고 화살 바퀴 키(처음 Z)를 — 짧게 톡 = 다음 화살 (Shift 와 함께 = 앞 화살), 꾹(0.25초) = 바퀴가 열림 → 가리키고 떼면 바뀜.
 * 고른 것은 화면 쪽(ArrowPick.clientKey — 당기는 모습 · 표시)과 서버(/rtshop arrow pick — 실제로 나가는 화살 · 접속을 끊어도 기억)에 함께 적는다.
 * 16:22 「조작키도 변경할 수 있게」: 바퀴 키 말고도 「다음 화살」 · 「앞 화살」 · 「분열 화살 가로/세로 바꾸기」 키 (처음엔 비어 있음, 조작 설정의 RT Shop 칸).
 */
@Mod.EventBusSubscriber(modid = RtShop.MODID, value = Dist.CLIENT)
public final class ArrowWheel {
    private ArrowWheel() {
    }

    /** 이만큼(틱) 누르고 있으면 바퀴를 연다 (그보다 짧으면 「톡」). */
    public static final int HOLD_TICKS = 5;
    private static boolean wasDown;
    private static int held;
    private static boolean opened;
    /** 점검용: 고른 횟수. */
    public static volatile int chosenForTest;

    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent event) {
        try {
            onTick$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("ArrowWheel.onTick", rtshop$t);
        }
    }

    private static void onTick$safe(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.screen != null) {
            wasDown = false;
            held = 0;
            opened = false;
            while (ClientModEvents.ARROW_KEY.consumeClick()) {
                // 화면이 열려 있는 동안 눌린 것은 버린다
            }
            drain();
            return;
        }
        boolean down = ClientModEvents.ARROW_KEY.isDown();
        if (down && !wasDown) {
            held = 0;
            opened = false;
        }
        if (down) {
            held++;
            if (held >= HOLD_TICKS && !opened) {
                opened = true;
                open(mc);
            }
        }
        if (!down && wasDown && !opened) {
            tap(mc, Screen.hasShiftDown() ? -1 : 1);
        }
        wasDown = down;
        while (ClientModEvents.ARROW_KEY.consumeClick()) {
            // 누른 횟수는 쓰지 않는다 (누르고 있는 동안을 본다)
        }
        while (ClientModEvents.NEXT_ARROW_KEY.consumeClick()) tap(mc, 1);
        while (ClientModEvents.PREV_ARROW_KEY.consumeClick()) tap(mc, -1);
        while (ClientModEvents.SPLIT_KEY.consumeClick()) toggleSplit(mc);
    }

    private static void drain() {
        for (net.minecraft.client.KeyMapping k : new net.minecraft.client.KeyMapping[]{ClientModEvents.NEXT_ARROW_KEY, ClientModEvents.PREV_ARROW_KEY, ClientModEvents.SPLIT_KEY}) {
            while (k.consumeClick()) {
                // 화면이 열려 있는 동안 눌린 것은 버린다
            }
        }
    }

    /**
     * 분열 화살 가로/세로 키: 지금 분열 화살이면 방향을 바꾸고, 아니면 분열 화살로 (마지막에 쓴 방향 — ClientConfig.arrowSplitVertical).
     * 가방에 분열 화살이 없으면 알림만.
     */
    static void toggleSplit(Minecraft mc) {
        ItemStack weapon = ArrowHud.weapon(mc.player);
        if (weapon.isEmpty()) return;
        List<ArrowPick.Choice> list = ArrowPick.choices(mc.player, weapon);
        String split = RtShop.MODID + ":" + com.rtshop.arrow.ArrowKind.SPLIT.itemId();
        boolean have = false;
        for (ArrowPick.Choice c : list) have |= c.key().equals(split);
        if (!have) {
            mc.player.displayClientMessage(Component.translatable("rtshop.arrow.no_split"), true);
            return;
        }
        String cur = current(mc.player, weapon, list);
        boolean vertical = ArrowPick.base(cur).equals(split) ? !ArrowPick.vertical(cur) : ClientConfig.get().arrowSplitVertical;
        choose(vertical ? split + ArrowPick.VERTICAL : split, list);
    }

    /** 지금 쏘게 될 것의 열쇠 (고른 것이 목록에 있으면 그것, 아니면 활이 지금 고를 화살). */
    static String current(Player p, ItemStack weapon, List<ArrowPick.Choice> list) {
        String k = ArrowPick.clientKey == null ? "" : ArrowPick.clientKey;
        for (ArrowPick.Choice c : list) if (c.key().equals(k)) return k;
        String cur = ArrowPick.keyOf(p.getProjectile(weapon));
        for (ArrowPick.Choice c : list) if (c.key().equals(cur)) return cur;
        return "";
    }

    /** 짧게 톡: 다음(+1) · 앞(−1) 화살로. */
    static void tap(Minecraft mc, int dir) {
        ItemStack weapon = ArrowHud.weapon(mc.player);
        if (weapon.isEmpty()) return;   // 활이 없으면 조용히 (다른 모드와 키가 겹쳐도 귀찮지 않게)
        List<ArrowPick.Choice> list = ArrowPick.choices(mc.player, weapon);
        if (list.isEmpty()) {
            mc.player.displayClientMessage(Component.translatable("rtshop.arrow.wheel_empty"), true);
            return;
        }
        choose(ArrowPick.cycle(list, current(mc.player, weapon, list), dir), list);
    }

    static void open(Minecraft mc) {
        ItemStack weapon = ArrowHud.weapon(mc.player);
        if (weapon.isEmpty()) {
            mc.player.displayClientMessage(Component.translatable("rtshop.arrow.no_weapon"), true);
            return;
        }
        List<ArrowPick.Choice> list = ArrowPick.choices(mc.player, weapon);
        if (list.isEmpty()) {
            mc.player.displayClientMessage(Component.translatable("rtshop.arrow.wheel_empty"), true);
            return;
        }
        mc.setScreen(new ArrowWheelScreen(list, current(mc.player, weapon, list)));
    }

    /** 고름: 화면 쪽에 바로 적고 서버에 알린다 (RT Shop 서버일 때만), 표시에 이름 · 앞뒤를 잠깐. */
    public static void choose(String key, List<ArrowPick.Choice> list) {
        Minecraft mc = Minecraft.getInstance();
        if (key == null || key.isEmpty()) return;
        String before = ArrowPick.clientKey;
        ArrowPick.clientKey = key;
        try {
            if (mc.getConnection() != null && ShopNet.CHANNEL.isRemotePresent(mc.getConnection().getConnection())) {
                ClientCmd.send("rtshop arrow pick " + key);
            }
        } catch (Throwable ignored) {
        }
        ArrowHud.switched(list, key);
        if (ArrowPick.base(key).equals(RtShop.MODID + ":" + com.rtshop.arrow.ArrowKind.SPLIT.itemId())) {   // 분열 화살의 방향을 기억 (가로/세로 키가 다음에 씀)
            boolean v = ArrowPick.vertical(key);
            if (ClientConfig.get().arrowSplitVertical != v) {
                ClientConfig.get().arrowSplitVertical = v;
                ClientConfig.get().save();
            }
        }
        if (!key.equals(before)) mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK.value(), 1.75F, 0.22F));
        chosenForTest++;
    }

    // ------------------------------------------------------------------ 점검용

    /** 키를 누르지 않고 「톡」(dir +1 다음 · −1 앞). */
    public static void tapForTest(int dir) {
        tap(Minecraft.getInstance(), dir);
    }

    /** 키를 누르지 않고 분열 화살 가로/세로 키를 누른 것처럼. */
    public static void toggleSplitForTest() {
        toggleSplit(Minecraft.getInstance());
    }

    /** 키를 누르지 않고 바퀴를 연다 (떼었다고 보지 않음 — 닫기는 commitForTest · onClose). */
    public static ArrowWheelScreen openForTest() {
        ArrowWheelScreen.holdForTest = true;
        open(Minecraft.getInstance());
        return Minecraft.getInstance().screen instanceof ArrowWheelScreen w ? w : null;
    }
}
