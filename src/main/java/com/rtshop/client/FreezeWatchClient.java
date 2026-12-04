package com.rtshop.client;

import com.rtshop.RtShop;
import com.rtshop.stats.FreezeWatch;
import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * 3.94.12 (CR-1): 게임 멈춤 기록기({@link FreezeWatch})의 화면 쪽 갈고리. 프레임 · 틱마다 박자를 치고, 1초마다 멈췄을 때 적을 게임 상태
 * (월드 · 위치 · 화면 · 창 · FPS · 보기 거리 · 셰이더)와 그래픽 카드를 미리 적어 둔다 (멈춘 뒤에는 화면 스레드가 아무것도 못 하므로).
 */
@Mod.EventBusSubscriber(modid = RtShop.MODID, value = Dist.CLIENT)
public final class FreezeWatchClient {
    private FreezeWatchClient() {
    }

    private static int ticks;

    @SubscribeEvent
    public static void onRender(TickEvent.RenderTickEvent event) {
        try {
            onRender$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("FreezeWatchClient.onRender", rtshop$t);
        }
    }

    private static void onRender$safe(TickEvent.RenderTickEvent event) {
        FreezeWatch.beat();
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        try {
            onClientTick$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("FreezeWatchClient.onClientTick", rtshop$t);
        }
    }

    /** 3.94.14 (CR-1): 이번 실행에서 서버가 조합법을 보내 온 횟수 · 마지막 시각 (받을 때마다 JEI 가 처음부터 다시 켜진다 — 멈춤 기록에 함께 적음). */
    public static volatile int recipeUpdates;
    public static volatile long lastRecipeUpdateMs;

    @SubscribeEvent
    public static void onRecipes(net.minecraftforge.client.event.RecipesUpdatedEvent event) {
        try {
            onRecipes$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("FreezeWatchClient.onRecipes", rtshop$t);
        }
    }

    private static void onRecipes$safe(net.minecraftforge.client.event.RecipesUpdatedEvent event) {
        recipeUpdates++;
        lastRecipeUpdateMs = System.currentTimeMillis();
    }

    private static void onClientTick$safe(TickEvent.ClientTickEvent event) {
        FreezeWatch.beat();
        if (event.phase != TickEvent.Phase.END) return;
        if (FreezeWatch.gpu.isEmpty()) FreezeWatch.gpu = gpu();
        if (++ticks % 20 == 0) FreezeWatch.state = describe(Minecraft.getInstance());
    }

    static String gpu() {
        try {
            return com.mojang.blaze3d.platform.GlUtil.getRenderer() + " · " + com.mojang.blaze3d.platform.GlUtil.getVendor() + " · OpenGL "
                    + com.mojang.blaze3d.platform.GlUtil.getOpenGLVersion();
        } catch (Throwable t) {
            return "?";
        }
    }

    static String describe(Minecraft mc) {
        StringBuilder sb = new StringBuilder();
        try {
            if (mc.level == null) {
                sb.append("월드 밖");
            } else {
                sb.append(mc.isLocalServer() ? "싱글" : "서버 접속").append(" · ").append(mc.level.dimension().location());
                if (mc.player != null) sb.append(" · 위치 ").append(mc.player.blockPosition().toShortString());
                sb.append(" · 보이는 개체 ").append(mc.level.getEntityCount());
            }
            sb.append(" · 화면 ").append(mc.screen == null ? "없음" : mc.screen.getClass().getSimpleName());
            if (mc.getOverlay() != null) sb.append(" · 덮개 ").append(mc.getOverlay().getClass().getSimpleName());
            var w = mc.getWindow();
            sb.append(" · ").append(w.isFullscreen() ? "전체 화면" : "창").append(' ').append(w.getWidth()).append('x').append(w.getHeight());
            sb.append(" · FPS ").append(mc.getFps());
            sb.append(" · 보기 거리 ").append(mc.options.renderDistance().get());
            sb.append(" · 셰이더 ").append(shader());
            if (recipeUpdates > 0) {
                sb.append(" · 조합법 받음 ").append(recipeUpdates).append("번 (마지막 ")
                        .append(java.time.LocalTime.ofInstant(java.time.Instant.ofEpochMilli(lastRecipeUpdateMs), java.time.ZoneId.systemDefault())
                                .withNano(0)).append(')');
            }
        } catch (Throwable t) {
            sb.append(" (상태 읽기 실패 ").append(t.getClass().getSimpleName()).append(')');
        }
        return sb.toString();
    }

    private static Object irisApi;
    private static java.lang.reflect.Method inUse, packName;
    private static boolean shaderTried;

    /** Oculus(Iris) 가 있으면 셰이더가 켜졌는지와 팩 이름. */
    static String shader() {
        if (!shaderTried) {
            shaderTried = true;
            try {
                Class<?> c = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
                irisApi = c.getMethod("getInstance").invoke(null);
                inUse = c.getMethod("isShaderPackInUse");
            } catch (Throwable ignored) {
            }
            for (String n : new String[]{"net.irisshaders.iris.Iris", "net.coderbot.iris.Iris"}) {
                try {
                    packName = Class.forName(n).getMethod("getCurrentPackName");
                    break;
                } catch (Throwable ignored) {
                }
            }
        }
        if (inUse == null) return "모드 없음";
        try {
            boolean on = Boolean.TRUE.equals(inUse.invoke(irisApi));
            if (!on) return "꺼짐";
            Object name = packName == null ? null : packName.invoke(null);
            return "켜짐" + (name == null ? "" : " (" + name + ")");
        } catch (Throwable t) {
            return "?";
        }
    }
}
