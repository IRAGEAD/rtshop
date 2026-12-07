package com.rtshop.client;

import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Marker;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.level.Level;

/**
 * 3.96.0 (SH-1 · SH-2, 사용자 12-07 「대화 카메라가 셰이더와 충돌하지 않고」 · 「연출이 나올 때 화면이 잠깐 하늘색」): 연출 카메라(대화 카메라 · 보스 등장 카메라)가 쓰는 표식 엔티티.
 * <ul>
 * <li><b>눈높이를 플레이어와 같게</b>: 바닐라 카메라는 카메라 엔티티의 눈높이를 틱마다 반씩 따라간다. 예전 표식(눈높이 0)으로 바꾸면 처음 몇 틱 동안 카메라가
 *     정한 자리보다 1.6칸 위(천장 · 벽 속)에 있다가 내려왔고, 플레이어로 돌아올 때는 발밑에서 눈높이로 올라왔다 — 벽 속에 들어간 프레임은 블록 사이의 면이
 *     그려지지 않아 하늘(빈 곳의 빛깔)만 보이고, 셰이더(Photon)의 TAA · 모션 블러는 그 순간을 번지게 그렸다. 눈높이가 같으면 바꾸는 순간에도 높이가 그대로다.
 *     표식의 자리는 「카메라가 있을 곳 − 눈높이」 (place 에서 {@link #eye()} 를 뺀다).</li>
 * <li><b>3인칭이면 잠시 1인칭</b>: 바닐라는 3인칭일 때 카메라 엔티티에서 4칸 뒤로 카메라를 뺀다 — 연출 동안만 1인칭으로 두고 끝나면 되돌린다.</li>
 * </ul>
 */
public final class CamMarker extends Marker {
    private static float nextEye = 1.62F;
    private final float eye;
    private CameraType restore;

    private CamMarker(Level level) {
        super(EntityType.MARKER, level);
        this.eye = nextEye;
    }

    /** 플레이어의 지금 눈높이를 가진 표식 (세계에는 넣지 않는다). */
    public static CamMarker create(Level level) {
        Minecraft mc = Minecraft.getInstance();
        nextEye = mc.player != null ? Math.max(0.1F, mc.player.getEyeHeight()) : 1.62F;
        return new CamMarker(level);
    }

    @Override
    protected float getEyeHeight(Pose pose, EntityDimensions dims) {
        // 부모의 생성자가 부를 때는 아직 eye 가 비어 있다 → 만들 때 정한 값
        return eye > 0F ? eye : nextEye;
    }

    public float eye() {
        return eye;
    }

    /** 이 표식을 카메라로 쓰기 시작한다 (3인칭이면 연출 동안만 1인칭). */
    public void take() {
        Minecraft mc = Minecraft.getInstance();
        CameraType t = mc.options.getCameraType();
        if (!t.isFirstPerson()) {
            restore = t;
            mc.options.setCameraType(CameraType.FIRST_PERSON);
        }
        mc.setCameraEntity(this);
        CameraEye.snap(this);
    }

    /** 카메라를 플레이어에게 돌려준다 (이 표식이 카메라였을 때만), 3인칭이었으면 되돌린다. */
    public void giveBack() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && mc.getCameraEntity() == this) {
            mc.setCameraEntity(mc.player);
            CameraEye.snap(mc.player);
        }
        if (restore != null) {
            mc.options.setCameraType(restore);
            restore = null;
        }
    }

    /** 카메라가 (x, y, z) 에 오도록 표식을 둔다 (눈높이만큼 아래) · 바라보는 각도. 지난 프레임 값도 같게 (프레임 사이 섞기에서 튀지 않게). */
    public void put(double x, double y, double z, float yaw, float pitch) {
        double fy = y - eye;
        setPos(x, fy, z);
        xo = x;
        yo = fy;
        zo = z;
        xOld = x;
        yOld = fy;
        zOld = z;
        setYRot(yaw);
        setXRot(pitch);
        yRotO = yaw;
        xRotO = pitch;
    }
}
