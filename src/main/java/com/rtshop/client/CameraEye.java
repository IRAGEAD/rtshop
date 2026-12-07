package com.rtshop.client;

import com.rtshop.RtShop;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Pose;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.List;

/**
 * 3.96.0 (SH-2, 사용자 12-07 「작업대 등의 블럭들과 상호작용할 때와 스토리 연출이 나올 때 화면이 잠깐동안 하늘색으로 변하는 오류」):
 * 카메라 엔티티가 바뀌는 순간, 바닐라 카메라의 눈높이 따라오기(틱마다 반씩)를 건너뛰고 새 엔티티의 눈높이로 바로 맞춘다.
 * 따라오는 동안 카메라가 정한 자리보다 높이(또는 낮게) 있어 천장 · 벽 속에 들어가면, 블록 사이의 면은 그려지지 않으므로 그 너머의 하늘(빈 곳의 빛깔)만
 * 보이는 프레임이 생긴다. 이 모드의 연출(CamMarker)뿐 아니라 다른 모드가 카메라 엔티티를 바꿀 때도 같게 — 프레임마다 바뀌었는지 본다.
 * Camera 의 눈높이 칸은 비공개라 리플렉션으로: 이름(개발 환경) 또는 「바닐라 이름(f_숫자_)을 가진 float 칸 가운데 마지막 둘」 —
 * 모드가 믹스인으로 더한 float 칸(모드팩에서는 값 6.0 인 칸이 끝에 붙어 있었다)은 이 꼴의 이름이 아니라 빠진다. 그래도 맞지 않으면 서 있을 때
 * 값이 눈높이와 같은 칸 둘을 다시 고른다. 플레이어가 서 있을 때 그 값이 눈높이와 맞는 것을 확인한 뒤에만 고친다 (맞지 않으면 아무것도 하지 않는다).
 */
@Mod.EventBusSubscriber(modid = RtShop.MODID, value = Dist.CLIENT)
public final class CameraEye {
    private CameraEye() {
    }

    private static Field eyeF, eyeOldF;
    /** 값으로 다시 고를 때 볼 칸들 (실제 게임: 바닐라 이름의 float 칸, 개발 환경: 모든 float 칸). */
    private static final List<Field> CANDIDATES = new ArrayList<>();
    private static boolean looked, verified, broken;
    private static int standTicks, mismatch, okTicks, repicks;
    private static Entity lastCam;
    /** 점검용 (끄면 예전처럼 눈높이를 따라오게 둔다 — 비교 점검) */
    public static boolean disabledForTest;
    public static int snapsForTest;
    public static String stateForTest = "";

    private static void find() {
        if (looked) return;
        looked = true;
        try {
            List<Field> floats = new ArrayList<>(), vanilla = new ArrayList<>();
            for (Field f : Camera.class.getDeclaredFields()) {
                if (f.getType() != float.class || Modifier.isStatic(f.getModifiers())) continue;
                floats.add(f);
                String n = f.getName();
                if (n.equals("eyeHeight")) eyeF = f;
                if (n.equals("eyeHeightOld")) eyeOldF = f;
                if (n.matches("f_\\d+_")) vanilla.add(f);   // 실제 게임의 바닐라 칸 (믹스인이 더한 칸은 이 꼴이 아니다)
            }
            if ((eyeF == null || eyeOldF == null) && vanilla.size() >= 2) {   // 실제 게임: 바닐라 칸의 선언 차례 (xRot · yRot · eyeHeight · eyeHeightOld) 의 마지막 둘
                eyeF = vanilla.get(vanilla.size() - 2);
                eyeOldF = vanilla.get(vanilla.size() - 1);
            }
            CANDIDATES.addAll(vanilla.isEmpty() ? floats : vanilla);
            for (Field f : CANDIDATES) f.setAccessible(true);
            if (eyeF == null || eyeOldF == null) {
                if (CANDIDATES.size() < 2) {
                    broken = true;
                    stateForTest = "no fields (" + floats.size() + " floats)";
                    return;
                }
                eyeF = CANDIDATES.get(CANDIDATES.size() - 2);
                eyeOldF = CANDIDATES.get(CANDIDATES.size() - 1);
            }
            eyeF.setAccessible(true);
            eyeOldF.setAccessible(true);
            stateForTest = "found " + eyeF.getName() + "/" + eyeOldF.getName() + " of " + floats.size() + " floats (" + vanilla.size() + " vanilla)";
        } catch (Throwable t) {
            broken = true;
            stateForTest = "error " + t;
        }
    }

    /** 카메라의 눈높이를 이 엔티티의 눈높이로 바로 맞춘다 (확인된 뒤에만). 맞췄으면 true. */
    public static boolean snap(Entity e) {
        find();
        if (broken || !verified || e == null || disabledForTest) return false;
        try {
            Camera cam = Minecraft.getInstance().gameRenderer.getMainCamera();
            float h = e.getEyeHeight();
            eyeF.setFloat(cam, h);
            eyeOldF.setFloat(cam, h);
            snapsForTest++;
            return true;
        } catch (Throwable t) {
            broken = true;
            stateForTest = "snap error " + t;
            return false;
        }
    }

    public static boolean verifiedForTest() {
        return verified;
    }

    /** 플레이어가 가만히 서 있는 동안: 고를 칸의 값이 정말 눈높이인지 확인한다. */
    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        try {
            onClientTick$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("CameraEye.onClientTick", rtshop$t);
        }
    }

    private static void onClientTick$safe(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END || verified || broken) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) return;
        find();
        if (broken) return;
        Camera cam = mc.gameRenderer.getMainCamera();
        if (cam.getEntity() != mc.player || mc.player.getPose() != Pose.STANDING) {
            standTicks = 0;
            return;
        }
        if (++standTicks < 10) return;
        try {
            float want = mc.player.getEyeHeight(), a = eyeF.getFloat(cam), b = eyeOldF.getFloat(cam);
            if (Math.abs(a - want) < 0.01F && Math.abs(b - want) < 0.01F) {
                if (++okTicks < 3) return;   // 몇 틱 이어서 맞아야
                verified = true;
                stateForTest = "verified " + eyeF.getName() + "/" + eyeOldF.getName() + " = " + want + (repicks > 0 ? " (picked by value)" : "");
                RtShop.LOGGER.info("[rtshop] 카메라 눈높이 칸 확인: {} / {}", eyeF.getName(), eyeOldF.getName());
            } else {
                okTicks = 0;
                // 값이 눈높이와 같은 칸이 꼭 둘이면 그 둘로 다시 고른다 (다음 틱들에도 맞아야 확인됨)
                List<Field> same = new ArrayList<>();
                for (Field f : CANDIDATES) if (Math.abs(f.getFloat(cam) - want) < 0.01F) same.add(f);
                if (same.size() == 2 && (same.get(0) != eyeF || same.get(1) != eyeOldF)) {
                    eyeF = same.get(0);
                    eyeOldF = same.get(1);
                    repicks++;
                }
                if (++mismatch > 200) {
                    broken = true;   // 다른 칸을 골랐다 — 손대지 않는다
                    stateForTest = "mismatch " + a + "/" + b + " vs " + want + " (" + same.size() + " fields match)";
                    RtShop.LOGGER.info("[rtshop] 카메라 눈높이 칸을 찾지 못해 눈높이 맞추기를 쓰지 않습니다 ({})", stateForTest);
                }
            }
        } catch (Throwable t) {
            broken = true;
            stateForTest = "verify error " + t;
        }
    }

    /** 프레임마다: 카메라 엔티티가 바뀌었으면 (어느 모드가 바꿨든) 눈높이를 바로 맞춘다. */
    @SubscribeEvent
    public static void onRenderTick(TickEvent.RenderTickEvent event) {
        try {
            onRenderTick$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("CameraEye.onRenderTick", rtshop$t);
        }
    }

    private static void onRenderTick$safe(TickEvent.RenderTickEvent event) {
        if (event.phase != TickEvent.Phase.START) return;
        Minecraft mc = Minecraft.getInstance();
        Entity now = mc.getCameraEntity();
        if (now == lastCam) return;
        Entity before = lastCam;
        lastCam = now;
        if (before != null && now != null && mc.level != null) snap(now);
    }
}
