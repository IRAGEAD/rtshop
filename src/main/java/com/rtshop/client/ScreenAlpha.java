package com.rtshop.client;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.rtshop.RtShop;
import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.opengl.GL11;

/**
 * 4.9.6 (사용자 12-12 20:16 「대화 연출에서 photon 셰이더를 키면 이렇게 돼」 — 수산물 상인과의 대화 카메라에서 화면 가운데가 통째로 남색,
 * 「전체적으로 셰이더와 충돌하는 연출이 많은 것 같은데, 문제가 절대 발생하지 않게 해줘」).
 * <p>
 * 사진을 재어 보니 남색 (8,9,17) 은 정확히 RT Shop 의 띠가 그려지지 않은 칸이었고, 띠가 있는 칸은 띠의 투명도만큼만 세계가 보였다 —
 * 화면의 색이 아니라 <b>알파(불투명도)</b> 를 따라 세계가 보였다는 뜻이다. 셰이더(Oculus + Photon)는 세계를 그린 뒤 화면의 알파를 비워 둔다.
 * 평소에는 바닐라 HUD 의 비네트(화면 가장자리 어둡게)가 화면 전체의 알파를 채워 아무 일도 없지만, RT Shop 의 연출 (대화 카메라 · 이야기 장면 ·
 * 보스 등장 · 뽑기 · 강화 대성공 · 마법 다가가기) 은 HUD 를 통째로 꺼서 비네트도 빠진다 → 알파가 빈 칸이 하늘빛(낮) · 남색(밤) 으로 보였다.
 * 예전부터 말씀하신 「하늘색 화면」 도 같은 까닭으로 보인다. CI 의 사진은 색(RGB)만 읽어 드러나지 않았다.
 * <p>
 * → 프레임 끝(창에 옮기기 바로 전, 모든 화면 그리기 뒤)에 화면의 알파만 1 로 채운다 — 색은 건드리지 않는다 (glColorMask 로 알파만 열고 glClear).
 * 지운 색(clear color)은 되돌려 놓는다. 반투명한 창 · 띠 (기본 섞기는 알파를 그 그림의 알파로 바꾼다) 와 F1 · 빠른 그래픽 (비네트 없음) 도 같은 일이
 * 날 수 있어 세계가 있는 동안 매 프레임 채운다 (client.json 의 screenAlphaEveryFrame = false 면 RT Shop 연출 · 창이 있을 때만).
 * 바닐라의 창에 옮기기 (blitToScreen) 와 스크린샷은 알파를 읽지 않으므로 셰이더가 없을 때는 아무것도 바뀌지 않는다.
 */
@Mod.EventBusSubscriber(modid = RtShop.MODID, value = Dist.CLIENT)
public final class ScreenAlpha {
    private ScreenAlpha() {
    }

    /** 이번 프레임에 RT Shop 이 HUD 를 껐다 (ClientEvents.onGuiPre) — 그 프레임 끝에 알파를 채운다. */
    static volatile boolean hudHidden;
    /** 점검용: 채운 횟수 · 다음 채움 바로 전과 뒤에 알파가 덜 찬 칸의 비율 (0 ~ 1, 4칸마다 잰다) · 그때 색의 합 (채움이 색을 바꾸지 않았는가). */
    public static volatile int fillsForTest;
    public static volatile boolean probeNextForTest;
    public static volatile double lowBeforeForTest = -1, lowAfterForTest = -1;
    public static volatile long rgbBeforeForTest, rgbAfterForTest;

    /** 매 프레임 채우는가 (client.json screenAlphaEveryFrame, 기본 true). */
    static boolean everyFrame() {
        try {
            return ClientConfig.get().screenAlphaEveryFrame;
        } catch (Throwable t) {
            return true;
        }
    }

    /** RT Shop 의 연출이나 창이 화면에 있는가. */
    static boolean needed(Minecraft mc) {
        return TalkCam.active() || BossCam.active() || Cinematic.active() || ClientEvents.hideHud()
                || (mc.screen != null && mc.screen.getClass().getName().startsWith("com.rtshop."));
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onRenderTick(TickEvent.RenderTickEvent event) {
        try {
            onRenderTick$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("ScreenAlpha.onRenderTick", rtshop$t);
        }
    }

    private static void onRenderTick$safe(TickEvent.RenderTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        boolean need = hudHidden || everyFrame() || needed(mc);
        hudHidden = false;
        if (!need || mc.level == null) return;
        boolean probe = probeNextForTest;
        if (probe) {
            long[] s = stats(mc);
            lowBeforeForTest = s[0] / 10000.0;
            rgbBeforeForTest = s[1];
        }
        fill(mc);
        if (probe) {
            long[] s = stats(mc);
            lowAfterForTest = s[0] / 10000.0;
            rgbAfterForTest = s[1];
            probeNextForTest = false;
        }
    }

    /** 화면(주 렌더 타깃)의 알파만 1 로 채운다. 색 · 깊이는 그대로. */
    public static void fill(Minecraft mc) {
        RenderSystem.assertOnRenderThread();
        RenderTarget t = mc.getMainRenderTarget();
        t.bindWrite(false);
        float[] keep = new float[4];
        GL11.glGetFloatv(GL11.GL_COLOR_CLEAR_VALUE, keep);
        RenderSystem.disableScissor();
        RenderSystem.colorMask(false, false, false, true);
        RenderSystem.clearColor(0F, 0F, 0F, 1F);
        RenderSystem.clear(GL11.GL_COLOR_BUFFER_BIT, Minecraft.ON_OSX);
        RenderSystem.colorMask(true, true, true, true);
        RenderSystem.clearColor(keep[0], keep[1], keep[2], keep[3]);
        fillsForTest++;
    }

    /** 점검용: {알파가 250 아래인 칸의 비율 × 10000, 색의 합} (가로 · 세로 4칸마다). */
    static long[] stats(Minecraft mc) {
        RenderTarget t = mc.getMainRenderTarget();
        try (NativeImage img = new NativeImage(t.width, t.height, false)) {
            RenderSystem.bindTexture(t.getColorTextureId());
            img.downloadTexture(0, false);
            long low = 0, n = 0, rgb = 7;
            for (int y = 0; y < img.getHeight(); y += 4) {
                for (int x = 0; x < img.getWidth(); x += 4) {
                    int c = img.getPixelRGBA(x, y);
                    if (((c >>> 24) & 0xFF) < 250) low++;
                    n++;
                    rgb = rgb * 31 + (c & 0xFFFFFF);
                }
            }
            return new long[]{n == 0 ? 0 : low * 10000 / n, rgb};
        } catch (Throwable e) {
            RtShop.LOGGER.warn("[rtshop] screen alpha probe: {}", e.toString());
            return new long[]{-10000, 0};
        }
    }
}
