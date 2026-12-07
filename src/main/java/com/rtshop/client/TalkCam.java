package com.rtshop.client;

import com.rtshop.RtShop;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * 3.96.0 (FB-1 2단계 「다 · 대화 카메라」, 사용자 12-07 「일상 대화는 다」): 곁의 NPC 와 이야기하는 동안 카메라가 플레이어의 어깨 너머로 그 사람의 얼굴을 비춘다.
 * 보스 등장 카메라(BossCam)와 같은 방법 — 화면 쪽에만 있는 표식 엔티티(CamMarker)를 카메라로 쓴다 (세계에는 넣지 않는다). 벽이 가리면 벽 앞까지만.
 * 대화 화면이 닫히면 잠깐 기다렸다가(같은 사람과의 다음 대화 화면이 이어서 열리면 그대로) 플레이어의 눈으로 부드럽게 돌아온다.
 * 대화 상자의 「연출」 단추로 사람마다 끈다 (client.json 의 talkStage — auto 카메라 · nocam 카메라 없이 · off).
 * <p>
 * 셰이더 (SH-1, 사용자 12-07 「특히 photon 셰이더」): 카메라를 바꾸는 순간 · 돌아오는 순간 시점이 튀지 않게 — 표식의 눈높이를 플레이어와 같게(CamMarker),
 * 3인칭이면 잠시 1인칭, 자리와 바라보는 방향을 함께 부드럽게 옮기고(시작 650 ms · 돌아오기 450 ms), 카메라가 플레이어의 몸 · 물 · 벽 속에 들어가지 않게 한다.
 * Photon 의 TAA · 모션 블러는 한 프레임에 크게 바뀌는 시점을 번지게 그린다.
 */
@Mod.EventBusSubscriber(modid = RtShop.MODID, value = Dist.CLIENT)
public final class TalkCam {
    private TalkCam() {
    }

    /** 이보다 먼 NPC 는 비추지 않는다 (그때는 초상). */
    static final double MAX_DISTANCE = 10.0;
    /** 플레이어의 눈에서 그 자리로 옮겨 가는 시간 · 돌아오는 시간 (밀리초). */
    static final float EASE_MS = 650F, RETURN_MS = 450F;

    private static CamMarker cam;
    private static int npcId = -1;
    private static long startAt, releaseAt, returnAt;
    private static Vec3 from = Vec3.ZERO, back = Vec3.ZERO;
    private static float fromYaw, fromPitch, backYaw, backPitch, lastYaw, lastPitch;
    private static Vec3 last = Vec3.ZERO;
    /** 점검용: 시작한 횟수 · 마지막 카메라 자리 · 부드럽게 돌아온 횟수. */
    public static int startsForTest, returnsForTest;
    public static Vec3 lastForTest = Vec3.ZERO;

    public static boolean active() {
        return cam != null;
    }

    public static boolean returningForTest() {
        return returnAt > 0;
    }

    public static int npcForTest() {
        return npcId;
    }

    /** 대화 화면이 열릴 때. 그 NPC 가 곁에 없거나 다른 연출(보스 등장)이 돌고 있으면 false — 그때는 초상으로. */
    public static boolean start(int entityId) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || entityId < 0 || BossCam.active() || Cinematic.active()) return false;
        Entity npc = mc.level.getEntity(entityId);
        if (npc == null || !npc.isAlive() || npc == mc.player || npc.distanceTo(mc.player) > MAX_DISTANCE) return false;
        releaseAt = 0;
        if (cam != null && npcId == entityId) {   // 같은 사람과 이어지는 대화: 카메라 그대로 (돌아오던 중이면 다시 그 사람에게)
            if (returnAt > 0) {
                returnAt = 0;
                from = last;
                fromYaw = lastYaw;
                fromPitch = lastPitch;
                startAt = System.currentTimeMillis();
            }
            return true;
        }
        stop();
        if (mc.getCameraEntity() != mc.player) return false;   // 다른 모드의 연출이 카메라를 쥐고 있다
        cam = CamMarker.create(mc.level);
        npcId = entityId;
        startAt = System.currentTimeMillis();
        from = mc.player.getEyePosition();
        fromYaw = mc.player.getYRot();
        fromPitch = mc.player.getXRot();
        startsForTest++;
        if (!place(0F)) {
            cam = null;
            npcId = -1;
            return false;
        }
        cam.take();
        return true;
    }

    /** 대화 화면이 닫힐 때: 곧 이어지는 대화 화면이 없으면 플레이어의 눈으로 돌아온다. */
    public static void release() {
        if (cam != null && returnAt == 0) releaseAt = System.currentTimeMillis() + 250L;
    }

    /** 바로 플레이어의 눈으로 (맞았을 때 · 다른 연출이 시작될 때). */
    public static void stop() {
        if (cam != null) cam.giveBack();
        cam = null;
        npcId = -1;
        releaseAt = 0;
        returnAt = 0;
    }

    private static float ease(float v) {
        float c = Mth.clamp(v, 0F, 1F);
        return c * c * (3F - 2F * c);
    }

    /** 카메라 자리: NPC 의 앞(플레이어 쪽) 2.9칸, 옆으로 0.85칸, 눈높이 — 플레이어의 어깨 너머로 NPC 의 얼굴을 본다. NPC 가 없으면 false. */
    private static boolean place(float t) {
        Minecraft mc = Minecraft.getInstance();
        if (cam == null || mc.level == null || mc.player == null) return false;
        Entity npc = mc.level.getEntity(npcId);
        if (npc == null || !npc.isAlive()) return false;
        Vec3 eye = npc.getEyePosition();
        Vec3 to = new Vec3(mc.player.getX() - npc.getX(), 0, mc.player.getZ() - npc.getZ());
        if (to.lengthSqr() < 0.04) to = Vec3.directionFromRotation(0, npc.getYRot());
        to = new Vec3(to.x, 0, to.z).normalize();
        Vec3 side = new Vec3(to.z, 0, -to.x);
        Vec3 look = eye.add(0, -0.12, 0).add(side.scale(0.12));
        Vec3 pos = eye.add(to.scale(2.9)).add(side.scale(0.85)).add(0, 0.08, 0);
        // 플레이어의 몸 속이면 옆 · 위로 비킨다 (머리가 화면을 가리지 않게)
        AABB body = mc.player.getBoundingBox().inflate(0.3);
        if (body.contains(pos)) pos = pos.add(side.scale(0.6));
        if (body.contains(pos)) pos = pos.add(0, 0.55, 0);
        pos = clip(mc, look, pos, eye, to);
        // 물 속이면 물 위로 (NPC 의 눈이 물 밖일 때 — 셰이더의 물속 빛깔이 화면을 덮지 않게)
        if (!wet(mc, eye)) {
            for (int i = 0; i < 6 && wet(mc, pos); i++) pos = pos.add(0, 0.3, 0);
        }
        float[] aim = aim(pos, look);
        float k = ease(t);
        Vec3 p = lerp(from, pos, k);
        float yaw = fromYaw + Mth.wrapDegrees(aim[0] - fromYaw) * k, pitch = Mth.lerp(k, fromPitch, aim[1]);
        if (returnAt > 0) {   // 돌아오는 중: 지금 자리에서 플레이어의 눈 · 바라보는 쪽으로
            float r = ease((System.currentTimeMillis() - returnAt) / RETURN_MS);
            Vec3 home = mc.player.getEyePosition();
            p = lerp(back, home, r);
            yaw = backYaw + Mth.wrapDegrees(mc.player.getYRot() - backYaw) * r;
            pitch = Mth.lerp(r, backPitch, mc.player.getXRot());
        }
        cam.put(p.x, p.y, p.z, yaw, pitch);
        last = p;
        lastYaw = yaw;
        lastPitch = pitch;
        lastForTest = p;
        return true;
    }

    /** 벽이 가리면 벽 앞까지만. */
    private static Vec3 clip(Minecraft mc, Vec3 look, Vec3 pos, Vec3 eye, Vec3 to) {
        BlockHitResult hit = mc.level.clip(new ClipContext(look, pos, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, cam));
        if (hit.getType() == HitResult.Type.MISS) return pos;
        Vec3 back = look.subtract(hit.getLocation());
        double len = back.length();
        return len > 0.6 ? hit.getLocation().add(back.scale(0.35 / len)) : eye.add(to.scale(0.9));
    }

    private static boolean wet(Minecraft mc, Vec3 v) {
        return !mc.level.getFluidState(BlockPos.containing(v)).isEmpty();
    }

    private static float[] aim(Vec3 pos, Vec3 look) {
        double dx = look.x - pos.x, dy = look.y - pos.y, dz = look.z - pos.z;
        float yaw = (float) (Mth.atan2(dz, dx) * (180.0 / Math.PI)) - 90F;
        float pitch = (float) -(Mth.atan2(dy, Math.sqrt(dx * dx + dz * dz)) * (180.0 / Math.PI));
        return new float[]{yaw, pitch};
    }

    private static Vec3 lerp(Vec3 a, Vec3 b, float k) {
        return new Vec3(Mth.lerp(k, a.x, b.x), Mth.lerp(k, a.y, b.y), Mth.lerp(k, a.z, b.z));
    }

    /** 카메라가 플레이어 밖에 있는 동안 내 머리 위에 내 이름표가 뜨지 않게. */
    @SubscribeEvent
    public static void onNameTag(net.minecraftforge.client.event.RenderNameTagEvent event) {
        try {
            onNameTag$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("TalkCam.onNameTag", rtshop$t);
        }
    }

    private static void onNameTag$safe(net.minecraftforge.client.event.RenderNameTagEvent event) {
        if (cam != null && event.getEntity() == Minecraft.getInstance().player) event.setResult(net.minecraftforge.eventbus.api.Event.Result.DENY);
    }

    @SubscribeEvent
    public static void onRenderTick(TickEvent.RenderTickEvent event) {
        try {
            onRenderTick$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("TalkCam.onRenderTick", rtshop$t);
        }
    }

    private static void onRenderTick$safe(TickEvent.RenderTickEvent event) {
        if (event.phase != TickEvent.Phase.START || cam == null) return;
        try {
            Minecraft mc = Minecraft.getInstance();
            long now = System.currentTimeMillis();
            boolean talking = mc.screen instanceof DialogueScreen || mc.screen instanceof QuestTalkScreen;
            if (releaseAt > 0 && now >= releaseAt && !talking && returnAt == 0) {
                // 플레이어의 눈으로 부드럽게 돌아오기 시작
                releaseAt = 0;
                returnAt = now;
                back = last;
                backYaw = lastYaw;
                backPitch = lastPitch;
                returnsForTest++;
            }
            if (returnAt > 0 && now - returnAt >= RETURN_MS) {
                stop();
                return;
            }
            Entity npc = mc.level == null ? null : mc.level.getEntity(npcId);
            if (mc.level == null || mc.player == null || npc == null || npc.distanceTo(mc.player) > MAX_DISTANCE + 6 || mc.getCameraEntity() != cam
                    || mc.player.hurtTime > 0 || BossCam.active() || Cinematic.active() || !place((now - startAt) / EASE_MS)) {
                stop();
            }
        } catch (Throwable ex) {
            try {
                stop();
            } catch (Throwable ignored) {
                cam = null;
                npcId = -1;
            }
        }
    }
}
