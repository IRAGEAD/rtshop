package com.rtshop.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.rtshop.RtShop;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.io.File;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 3.96.0 (SH-2) 점검용: 정한 시간 동안 프레임마다 화면을 읽어 「하늘빛 칸」의 몫을 잰다 (64×36 점). 사용자가 본 「한순간 화면이 하늘색」을 사람 대신 잡는다.
 * 가장 하늘빛이 많았던 프레임은 screenshots/flash_&lt;이름&gt;.png 로 남긴다. 점검(ClientCamTest)에서만 켠다.
 */
@Mod.EventBusSubscriber(modid = RtShop.MODID, value = Dist.CLIENT)
public final class FlashWatch {
    private FlashWatch() {
    }

    private static String label = "";
    private static long until;
    private static int frames, maxAt;
    private static double base, max;
    private static NativeImage worst;
    /** 이름 → {처음, 가장 많을 때, 프레임 수, 가장 많았던 프레임}. */
    static final Map<String, double[]> RESULTS = new LinkedHashMap<>();

    static void arm(String name, long ms) {
        finish();
        label = name;
        frames = 0;
        maxAt = -1;
        max = 0;
        base = read(null);
        until = System.currentTimeMillis() + ms;
    }

    static boolean armed() {
        return until > 0;
    }

    static double[] result(String name) {
        return RESULTS.getOrDefault(name, new double[]{-1, -1, 0, -1});
    }

    static String text(String name) {
        double[] r = result(name);
        return name + " base " + pct(r[0]) + " max " + pct(r[1]) + " frames " + (int) r[2] + " worst#" + (int) r[3];
    }

    private static String pct(double v) {
        return v < 0 ? "?" : Math.round(v * 100) + "%";
    }

    /** 지금 화면(마지막 프레임)의 하늘빛 몫. keep 에 담으면 그 그림을 남긴다 (아니면 닫는다). */
    private static double read(NativeImage[] keep) {
        Minecraft mc = Minecraft.getInstance();
        NativeImage img = null;
        try {
            img = Screenshot.takeScreenshot(mc.getMainRenderTarget());
            int w = img.getWidth(), h = img.getHeight(), sky = 0, n = 0;
            for (int y = 0; y < 36; y++) {
                for (int x = 0; x < 64; x++) {
                    int c = img.getPixelRGBA(x * w / 64 + w / 128, y * h / 36 + h / 72);
                    int r = c & 0xFF, g = (c >> 8) & 0xFF, b = (c >> 16) & 0xFF;
                    n++;
                    if (b >= 150 && b >= r + 25 && g >= 110 && b >= g - 10) sky++;
                }
            }
            if (keep != null) {
                keep[0] = img;
                img = null;
            }
            return n == 0 ? 0 : sky / (double) n;
        } catch (Throwable t) {
            return -1;
        } finally {
            if (img != null) img.close();
        }
    }

    private static void finish() {
        if (until == 0) return;
        until = 0;
        RESULTS.put(label, new double[]{base, max, frames, maxAt});
        RtShop.LOGGER.info("[rtshop-clienttest] flash watch {}", text(label));
        if (worst != null) {
            try {
                File dir = new File(Minecraft.getInstance().gameDirectory, "screenshots");
                dir.mkdirs();
                worst.writeToFile(new File(dir, "flash_" + label + ".png"));
            } catch (Throwable t) {
                RtShop.LOGGER.warn("[rtshop-clienttest] flash picture: {}", t.toString());
            } finally {
                worst.close();
                worst = null;
            }
        }
    }

    /** 점검이 끝날 때 (시간이 남아 있어도) 결과를 적는다. */
    static void stop() {
        finish();
    }

    @SubscribeEvent
    public static void onRender(TickEvent.RenderTickEvent event) {
        try {
            onRender$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("FlashWatch.onRender", rtshop$t);
        }
    }

    private static void onRender$safe(TickEvent.RenderTickEvent event) {
        if (event.phase != TickEvent.Phase.END || until == 0) return;
        if (System.currentTimeMillis() > until) {
            finish();
            return;
        }
        NativeImage[] keep = new NativeImage[1];
        double f = read(keep);
        if (f > max || worst == null) {
            if (f > max) {
                max = f;
                maxAt = frames;
            }
            if (worst != null) worst.close();
            worst = keep[0];
        } else if (keep[0] != null) {
            keep[0].close();
        }
        frames++;
    }
}
