package com.rtshop.enhance;

import com.rtshop.RtShop;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.List;

/**
 * 3.90.1 (P-16, 사용자 11-30 02:03 "곡갱이와 같은 채집 도구는 강화했을 때 채굴속도 증가와 같이 채집과 관련한 수치가 오르도록"):
 * 강화한 채집 도구의 효과. 답(02:1x): 채굴 속도 = 무기와 같은 표(weaponBonus), 곡괭이 · 삽 · 괭이는 공격력 보너스 대신 채굴 속도,
 * 도끼는 공격력 + 벌목 속도, 그리고 내구도 절약(닳지 않을 확률 = 속도 % × toolSaveRatio).
 * <ul>
 *   <li>채굴 속도: 그 도구가 잘 캐는 블록(도구의 캐는 속도 &gt; 1)에만 — 화면 쪽도 같은 값으로 셈해야 깨지는 모습이 맞는다 (단계는 아이템 꼬리표에 있다).</li>
 *   <li>내구도 절약: 블록을 캔 그 틱의 끝에, 굴림이 맞았으면 그 블록으로 닳은 만큼을 되돌린다 (부서진 도구는 되돌리지 못한다).</li>
 * </ul>
 */
@Mod.EventBusSubscriber(modid = RtShop.MODID)
public final class EnhanceTool {
    private EnhanceTool() {
    }

    /** 시험용: 정해 두면 내구도 절약의 굴림값(0 ~ 1). */
    public static volatile Double rollForTest = null;
    public static volatile int savedForTest;

    /** 강화하면 채집 수치가 오르는 물건인가: 채집 도구(곡괭이 · 삽 · 괭이 등) 또는 도끼. */
    public static boolean gathers(ItemStack s) {
        if (s == null || s.isEmpty()) return false;
        Enhance.Kind k = Enhance.kind(s);
        return k == Enhance.Kind.TOOL || (k == Enhance.Kind.WEAPON && s.getItem() instanceof AxeItem);
    }

    /** 이 도구의 채굴(채집) 속도 보너스 % (강화하지 않았거나 채집 도구가 아니면 0). */
    public static double speedPct(EnhanceConfig cfg, ItemStack s) {
        int lv = s == null || s.isEmpty() ? 0 : Enhance.level(s);
        if (lv <= 0 || !gathers(s)) return 0;
        return Enhance.bonusPct(cfg, Enhance.Kind.TOOL, lv);
    }

    /** 내구도가 닳지 않을 확률 % (속도 % × toolSaveRatio, 최대 90). */
    public static double savePct(EnhanceConfig cfg, ItemStack s) {
        return Math.max(0, Math.min(90, speedPct(cfg, s) * Math.max(0, cfg.toolSaveRatio)));
    }

    /** 단계만으로: 속도 % 와 절약 % (설명 · 강화 창). */
    public static double speedPct(EnhanceConfig cfg, int lv) {
        return lv <= 0 ? 0 : Enhance.bonusPct(cfg, Enhance.Kind.TOOL, lv);
    }

    public static double savePct(EnhanceConfig cfg, int lv) {
        return Math.max(0, Math.min(90, speedPct(cfg, lv) * Math.max(0, cfg.toolSaveRatio)));
    }

    /** 이 도구가 잘 캐는 블록인가. */
    private static boolean suits(ItemStack s, BlockState state) {
        try {
            return state != null && s.getDestroySpeed(state) > 1.0F;
        } catch (Throwable t) {
            return false;
        }
    }

    /** 캐는 속도에 곱하는 수 (1 = 그대로). */
    public static float speedFactor(Player player, BlockState state) {
        ItemStack s = player.getMainHandItem();
        if (s.isEmpty() || Enhance.level(s) <= 0) return 1F;
        EnhanceConfig cfg = player.level().isClientSide ? EnhanceConfig.client() : EnhanceConfig.get();
        double pct = speedPct(cfg, s);
        return pct > 0 && suits(s, state) ? (float) (1.0 + pct / 100.0) : 1F;
    }

    @SubscribeEvent
    public static void onBreakSpeed(PlayerEvent.BreakSpeed event) {
        try {
            onBreakSpeed$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("EnhanceTool.onBreakSpeed", rtshop$t);
        }
    }

    private static void onBreakSpeed$safe(PlayerEvent.BreakSpeed event) {
        try {
            float f = speedFactor(event.getEntity(), event.getState());
            if (f != 1F) event.setNewSpeed(event.getNewSpeed() * f);
        } catch (Throwable ignored) {
        }
    }

    private record Pending(ServerPlayer player, ItemStack stack, int damage) {
    }

    private static final List<Pending> PENDING = new ArrayList<>();

    /** 블록을 캔다 (닳기 직전): 굴림이 맞으면 이 틱의 끝에 닳은 만큼을 되돌리게 적어 둔다. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onBreak(BlockEvent.BreakEvent event) {
        try {
            onBreak$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("EnhanceTool.onBreak", rtshop$t);
        }
    }

    private static void onBreak$safe(BlockEvent.BreakEvent event) {
        try {
            if (event.isCanceled() || !(event.getPlayer() instanceof ServerPlayer sp) || sp.isCreative()) return;
            ItemStack s = sp.getMainHandItem();
            if (s.isEmpty() || !s.isDamageableItem() || Enhance.level(s) <= 0) return;
            double save = savePct(EnhanceConfig.get(), s);
            if (save <= 0 || !suits(s, event.getState())) return;
            double roll = rollForTest != null ? rollForTest : sp.getRandom().nextDouble();
            if (roll * 100.0 >= save) return;
            synchronized (PENDING) {
                PENDING.add(new Pending(sp, s, s.getDamageValue()));
            }
        } catch (Throwable ignored) {
        }
    }

    /** 적어 둔 것을 되돌린다 (시험에서도 부른다). */
    public static void settle() {
        List<Pending> list;
        synchronized (PENDING) {
            if (PENDING.isEmpty()) return;
            list = new ArrayList<>(PENDING);
            PENDING.clear();
        }
        for (Pending p : list) {
            try {
                // 같은 물건(같은 칸의 그 도구)이 그대로 손에 있고, 그사이 닳았을 때만
                if (p.stack.isEmpty() || p.player.getMainHandItem() != p.stack) continue;
                if (p.stack.getDamageValue() > p.damage) {
                    p.stack.setDamageValue(p.damage);
                    savedForTest++;
                }
            } catch (Throwable ignored) {
            }
        }
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        try {
            onServerTick$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("EnhanceTool.onServerTick", rtshop$t);
        }
    }

    private static void onServerTick$safe(TickEvent.ServerTickEvent event) {
        if (event.phase == TickEvent.Phase.END) settle();
    }
}
