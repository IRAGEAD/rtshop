package com.rtshop.client;

import com.rtshop.RtShop;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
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
 * <p>
 * 4.9.4 (사용자 12-12 「카메라 연출이 photon 셰이더와 충돌해서 하늘색 화면이 또 발생」 · 「상호작용 할 동안에는 풀리지 않도록」 · 「같은 오류가 절대 발생하지 않도록」):
 * <ul>
 * <li>카메라를 둘 자리를 쓰기 전에 확인한다 — 블록 속(둘레 0.2칸 안에 모양이 있는 블록, 유리 포함) · 그 자리에서 NPC 의 얼굴이 가려짐 · NPC 에 너무 가까움(1.2칸)
 *     가운데 하나라도 걸리면 카메라를 쓰지 않고 초상으로 (은행 창구 유리 · 좁은 통로 · 낮은 천장). 블록 속에 들어간 카메라는 블록 사이의 면이 그려지지 않아
 *     그 너머의 하늘빛만 보인다 — 셰이더(Photon)에서는 하늘빛 안개로 화면이 덮였다.</li>
 * <li>플레이어의 눈에서 그 자리로 가는 길이 벽을 지나면 부드럽게 옮기지 않고 바로 그 자리로 (지나가는 동안 벽 속 프레임이 생기지 않게). 돌아올 때도 같다.</li>
 * <li>그린 뒤의 실제 카메라 자리를 본다 (ViewportEvent): 다른 모드가 카메라를 옮겼거나(0.75칸 넘게) 블록 속이면 3프레임 안에 끄고 초상으로,
 *     그 사람과의 이번 상호작용 동안은 다시 켜지 않는다.</li>
 * <li>대화에서 그 NPC 의 창(은행 · 상점 · 직업 · 퀘스트 등)으로 넘어가도 카메라는 그대로 — 창이 모두 닫힌 뒤에 돌아온다.</li>
 * <li>카메라의 길(벽 앞까지 · 얼굴이 보이는가 · 옮겨 가는 길 · 돌아오는 길)은 「블록 속」 과 같은 모양으로 본다 — 보이는 모양, 없으면 부딪는 모양.
 *     유리 · 판유리는 보이는 모양이 비어 있어 예전 방식(VISUAL)으로는 그냥 지나가, 카메라가 창구 유리 너머 · 유리 속으로 들어갈 수 있었다.
 *     옮겨 가는 · 돌아오는 도중의 자리가 블록에 닿으면 그 사이 프레임은 건너뛴다 (모드팩 시험에서 찾음).</li>
 * </ul>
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
    /** 4.9.4: 카메라를 쓰지 않은 까닭 (점검 · 기록용) · 바로 옮긴 횟수 · 실제 자리가 어긋나 끈 횟수. */
    public static String lastRefusalForTest = "";
    public static int cutsForTest, movedStopsForTest;
    /** 이 둘레 안에 모양이 있는 블록이 있으면 「블록 속」 (카메라의 가까운 면 + 여유). */
    static final double CLEARANCE = 0.2;
    /** NPC 의 얼굴에서 이보다 가까우면 쓰지 않는다. */
    static final double MIN_DISTANCE = 1.2;
    /** 이번 상호작용 동안 카메라를 쓰지 않을 NPC (실제 카메라가 어긋났던 사람) — 창이 모두 닫히고 1초 뒤에 풀린다. */
    private static int deniedNpc = -1;
    private static long noScreenSince;
    private static int badFrames;
    private static boolean warnedMoved;

    public static boolean active() {
        return cam != null;
    }

    public static boolean returningForTest() {
        return returnAt > 0;
    }

    public static int npcForTest() {
        return npcId;
    }

    public static int deniedForTest() {
        return deniedNpc;
    }

    /** 대화 화면이 열릴 때. 그 NPC 가 곁에 없거나 다른 연출(보스 등장)이 돌고 있으면 false — 그때는 초상으로. */
    public static boolean start(int entityId) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || entityId < 0 || BossCam.active() || Cinematic.active()) return false;
        Entity npc = mc.level.getEntity(entityId);
        if (npc == null || !npc.isAlive() || npc == mc.player || npc.distanceTo(mc.player) > MAX_DISTANCE) return false;
        lastRefusalForTest = "";
        if (entityId == deniedNpc) {
            lastRefusalForTest = "denied (camera was moved or buried earlier in this interaction)";
            return false;
        }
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
        badFrames = 0;
        Vec3 spot = spot(mc, npc);
        if (spot == null) {
            cam = null;
            npcId = -1;
            return false;
        }
        // 플레이어의 눈에서 그 자리로 가는 길이 벽 · 블록을 지나면 부드럽게 옮기지 않고 바로 그 자리에서 시작한다
        if (!clear(mc, from, spot)) {
            float[] aim = aim(spot, look(npc, mc));
            from = spot;
            fromYaw = aim[0];
            fromPitch = aim[1];
            cutsForTest++;
        }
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

    /** NPC 의 얼굴 쪽 바라볼 점 (눈 조금 아래, 플레이어 쪽 옆으로 조금). */
    private static Vec3 look(Entity npc, Minecraft mc) {
        Vec3 to = toward(npc, mc);
        Vec3 side = new Vec3(to.z, 0, -to.x);
        return npc.getEyePosition().add(0, -0.12, 0).add(side.scale(0.12));
    }

    /** NPC 에서 플레이어 쪽 (수평, 길이 1). */
    private static Vec3 toward(Entity npc, Minecraft mc) {
        Vec3 to = new Vec3(mc.player.getX() - npc.getX(), 0, mc.player.getZ() - npc.getZ());
        if (to.lengthSqr() < 0.04) to = Vec3.directionFromRotation(0, npc.getYRot());
        return new Vec3(to.x, 0, to.z).normalize();
    }

    /**
     * 카메라 자리: NPC 의 앞(플레이어 쪽) 2.9칸, 옆으로 0.85칸, 눈높이 — 플레이어의 어깨 너머로 NPC 의 얼굴을 본다.
     * 쓸 수 없는 자리(블록 속 · 얼굴이 가려짐 · 너무 가까움)면 null — 그때는 초상으로.
     */
    private static Vec3 spot(Minecraft mc, Entity npc) {
        Vec3 eye = npc.getEyePosition();
        Vec3 to = toward(npc, mc);
        Vec3 side = new Vec3(to.z, 0, -to.x);
        Vec3 look = look(npc, mc);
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
        if (pos.distanceTo(eye) < MIN_DISTANCE) {
            lastRefusalForTest = "too close to the face (" + String.format("%.2f", pos.distanceTo(eye)) + ")";
            return null;
        }
        if (inside(mc.level, pos, CLEARANCE)) {
            lastRefusalForTest = "inside a block at " + BlockPos.containing(pos).toShortString();
            return null;
        }
        if (!clear(mc, pos, look)) {
            lastRefusalForTest = "the face is hidden from " + BlockPos.containing(pos).toShortString();
            return null;
        }
        return pos;
    }

    /** 이 자리 둘레(r칸 정육면체의 가운데 · 꼭짓점 여덟)에 모양이 있는 블록(유리 · 판유리 포함)이 있는가. */
    public static boolean inside(net.minecraft.world.level.Level lv, Vec3 v, double r) {
        if (lv == null) return false;
        if (solidAt(lv, v)) return true;
        for (int sx = -1; sx <= 1; sx += 2) {
            for (int sy = -1; sy <= 1; sy += 2) {
                for (int sz = -1; sz <= 1; sz += 2) {
                    if (solidAt(lv, v.add(sx * r, sy * r, sz * r))) return true;
                }
            }
        }
        return false;
    }

    private static boolean solidAt(net.minecraft.world.level.Level lv, Vec3 v) {
        BlockPos bp = BlockPos.containing(v);
        net.minecraft.world.level.block.state.BlockState st = lv.getBlockState(bp);
        if (st.isAir()) return false;
        net.minecraft.world.phys.shapes.VoxelShape shape = st.getVisualShape(lv, bp, net.minecraft.world.phys.shapes.CollisionContext.empty());
        if (shape.isEmpty()) shape = st.getCollisionShape(lv, bp);
        if (shape.isEmpty()) return false;
        for (AABB b : shape.toAabbs()) {
            if (b.move(bp).inflate(1.0E-4).contains(v)) return true;
        }
        return false;
    }

    /** a 에서 b 까지 블록이 가리지 않는가 (「블록 속」 과 같은 모양 — 유리 · 판유리도 가린다, 물은 무시). */
    private static boolean clear(Minecraft mc, Vec3 a, Vec3 b) {
        if (a.distanceToSqr(b) < 1.0E-6) return true;
        return hit(mc.level, a, b) == null;
    }

    /** 점검용: 카메라가 a 에서 b 로 지나갈 수 있는가. */
    public static boolean clearForTest(Vec3 a, Vec3 b) {
        Minecraft mc = Minecraft.getInstance();
        return mc.level != null && clear(mc, a, b);
    }

    /**
     * 4.9.4: a 에서 b 로 가는 길에 처음 닿는 블록 (없으면 null). 모양은 solidAt 과 같다 — 보이는 모양, 비어 있으면 부딪는 모양.
     * ClipContext.Block.VISUAL 은 유리 · 판유리 (보이는 모양이 빈 블록) 를 그냥 지나간다.
     */
    private static BlockHitResult hit(net.minecraft.world.level.Level lv, Vec3 a, Vec3 b) {
        return net.minecraft.world.level.BlockGetter.traverseBlocks(a, b, lv, (level, bp) -> {
            net.minecraft.world.level.block.state.BlockState st = level.getBlockState(bp);
            if (st.isAir()) return null;
            net.minecraft.world.phys.shapes.VoxelShape shape = st.getVisualShape(level, bp, net.minecraft.world.phys.shapes.CollisionContext.empty());
            if (shape.isEmpty()) shape = st.getCollisionShape(level, bp);
            return shape.isEmpty() ? null : shape.clip(a, b, bp);
        }, level -> null);
    }

    /** 그 자리로 카메라를 옮긴다 (t = 시작한 뒤 지난 몫). 쓸 수 없는 자리 · NPC 가 없으면 false. */
    private static boolean place(float t) {
        Minecraft mc = Minecraft.getInstance();
        if (cam == null || mc.level == null || mc.player == null) return false;
        Entity npc = mc.level.getEntity(npcId);
        if (npc == null || !npc.isAlive()) return false;
        Vec3 pos;
        if (returnAt > 0) {
            pos = last;   // 돌아오는 중에는 자리를 다시 고르지 않는다
        } else {
            pos = spot(mc, npc);
            if (pos == null) return false;
        }
        Vec3 look = look(npc, mc);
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
            // 4.9.4: 돌아오는 도중의 자리가 블록에 닿으면 남은 프레임은 건너뛰고 바로 눈으로 (false → 부른 쪽이 stop)
            if (r < 1F && inside(mc.level, p, 0.1)) {
                cutsForTest++;
                return false;
            }
        } else if (k < 1F && inside(mc.level, p, 0.1)) {
            // 4.9.4: 옮겨 가는 도중의 자리가 블록에 닿으면 그 사이 프레임은 건너뛰고 바로 그 자리로
            from = pos;
            fromYaw = aim[0];
            fromPitch = aim[1];
            p = pos;
            yaw = aim[0];
            pitch = aim[1];
            cutsForTest++;
        }
        cam.put(p.x, p.y, p.z, yaw, pitch);
        last = p;
        lastYaw = yaw;
        lastPitch = pitch;
        lastForTest = p;
        return true;
    }

    /** 벽이 가리면 벽 앞까지만 (유리 · 판유리도 벽). */
    private static Vec3 clip(Minecraft mc, Vec3 look, Vec3 pos, Vec3 eye, Vec3 to) {
        BlockHitResult hit = hit(mc.level, look, pos);
        if (hit == null) return pos;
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
        if (event.phase != TickEvent.Phase.START) return;
        Minecraft mcNow = Minecraft.getInstance();
        long tNow = System.currentTimeMillis();
        // 이번 상호작용 동안 막아 둔 NPC: 창이 모두 닫히고 1초가 지나면 푼다
        if (mcNow.screen != null) noScreenSince = 0;
        else if (noScreenSince == 0) noScreenSince = tNow;
        if (deniedNpc >= 0 && cam == null && noScreenSince > 0 && tNow - noScreenSince > 1000L) deniedNpc = -1;
        if (cam == null) return;
        try {
            Minecraft mc = Minecraft.getInstance();
            long now = System.currentTimeMillis();
            // 4.9.4: 대화 화면뿐 아니라 그 NPC 의 창(은행 · 상점 · 직업 · 퀘스트 등)이 열려 있는 동안에도 카메라를 그대로 둔다
            boolean talking = mc.screen != null;
            if (releaseAt > 0 && now >= releaseAt && !talking && returnAt == 0) {
                if (mc.player != null && !clear(mc, last, mc.player.getEyePosition())) {
                    // 돌아가는 길이 벽을 지나면 부드럽게 옮기지 않고 바로 플레이어의 눈으로
                    cutsForTest++;
                    stop();
                    return;
                }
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

    /** 4.9.4: 그린 뒤의 실제 카메라 자리 — 다른 모드가 옮겼거나 블록 속이면 3프레임 안에 끈다. */
    @SubscribeEvent
    public static void onCamera(net.minecraftforge.client.event.ViewportEvent.ComputeCameraAngles event) {
        try {
            onCamera$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("TalkCam.onCamera", rtshop$t);
        }
    }

    private static void onCamera$safe(net.minecraftforge.client.event.ViewportEvent.ComputeCameraAngles event) {
        Minecraft mc = Minecraft.getInstance();
        if (cam == null || returnAt > 0 || mc.getCameraEntity() != cam || mc.level == null) return;
        checkActual(event.getCamera().getPosition());
    }

    /** 실제 카메라 자리를 본다 (점검에서도 부른다). 끄면 true. */
    public static boolean checkActual(Vec3 actual) {
        Minecraft mc = Minecraft.getInstance();
        if (cam == null || actual == null || mc.level == null) return false;
        double off = actual.distanceTo(last);
        boolean bad = off > 0.75 || inside(mc.level, actual, 0.12);
        badFrames = bad ? badFrames + 1 : 0;
        if (badFrames < 3) return false;
        lastRefusalForTest = off > 0.75 ? "the camera was moved " + String.format("%.2f", off) + " blocks by something else" : "the camera ended inside a block";
        if (!warnedMoved) {
            warnedMoved = true;
            RtShop.LOGGER.warn("[rtshop] 대화 카메라를 끄고 초상으로 바꿉니다: {} (실제 {} · 정한 자리 {})", lastRefusalForTest, actual, last);
        }
        movedStopsForTest++;
        deniedNpc = npcId;
        badFrames = 0;
        stop();
        return true;
    }
}
