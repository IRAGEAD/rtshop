package com.rtshop.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.rtshop.RtShop;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Marker;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import static com.rtshop.client.ClientSelfTest.check;
import static com.rtshop.client.ClientSelfTest.onServer;
import static com.rtshop.client.ClientSelfTest.shot;

/**
 * 3.96.0 (SH-1 · SH-2) 점검: 닫힌 방(천장이 발밑 2칸 위) 안에서 카메라가 옮겨 가는 순간의 프레임을 하나하나 잰다 (FlashWatch).
 * 사용자가 본 「작업대를 누를 때 · 이야기 연출이 나올 때 화면이 한순간 하늘색」을 같은 조건으로 — 카메라가 천장 위로 튀면 지붕 너머의 하늘이 보인다.
 * <ol>
 * <li>비교: 예전 방식(눈높이 0 인 표식을 카메라로, 눈높이 맞추기 끔) — 하늘빛이 잡히는지 (잰 값만 적는다)</li>
 * <li>대화 카메라(TalkCam) 시작 · 돌아오기, 보스 등장 카메라(BossCam), 작업대(Cinematic Interactions 가 있으면 그 장면) — 하늘빛이 없어야 한다</li>
 * </ol>
 * 셰이더 사진 단계(ClientShaderTest, Photon)와 보통 화면 점검(ClientSelfTest2)이 함께 쓴다 (tag 로 사진 · 결과 이름을 나눈다).
 */
final class ClientCamTest {
    private ClientCamTest() {
    }

    private static volatile BlockPos room, table, home;
    private static volatile int villager = -1, zombie = -1;
    private static int talkReturns;
    private static long portraits;
    private static Marker control;
    /** 방 안에서는 하늘이 보이지 않는다: 이보다 많으면 「하늘빛 프레임」. */
    static final double FLASH = 0.30;

    private static void waitTicks(int n) {
        ClientSelfTest.wait = n;
    }

    private static boolean noFlash(String name) {
        double[] r = FlashWatch.result(name);
        return r[1] >= 0 && r[1] < FLASH;
    }

    static List<Consumer<Minecraft>> steps(String tag) {
        List<Consumer<Minecraft>> out = new ArrayList<>();
        // 닫힌 방: 바닥 · 벽 · 천장(발밑 2칸 위, 두께 1)은 돌, 천장에 발광석 넷. 지붕 위는 비워 둔다 (튀어 오른 카메라에는 하늘이 보이게)
        out.add(mc -> {
            onServer(mc, sp -> {
                // 공중(지금 자리의 40칸 위)에 닫힌 방을 짓는다 — 다른 점검이 쓰는 땅을 건드리지 않게. 끝나면 허물고 돌아온다
                home = sp.blockPosition().immutable();
                BlockPos p = home.above(40);
                net.minecraft.server.level.ServerLevel l = sp.serverLevel();
                for (BlockPos q : BlockPos.betweenClosed(p.offset(-6, 3, -6), p.offset(6, 9, 6))) {
                    if (!l.getBlockState(q).isAir()) l.setBlockAndUpdate(q, Blocks.AIR.defaultBlockState());
                }
                for (BlockPos q : BlockPos.betweenClosed(p.offset(-4, -1, -4), p.offset(4, 2, 4))) {
                    int dx = q.getX() - p.getX(), dy = q.getY() - p.getY(), dz = q.getZ() - p.getZ();
                    boolean shell = dy == -1 || dy == 2 || Math.abs(dx) == 4 || Math.abs(dz) == 4;
                    BlockState st = shell ? Blocks.STONE.defaultBlockState() : Blocks.AIR.defaultBlockState();
                    if (dy == 2 && Math.abs(dx) == 2 && Math.abs(dz) == 2) st = Blocks.GLOWSTONE.defaultBlockState();
                    l.setBlockAndUpdate(q, st);
                }
                room = p.immutable();
                table = p.offset(0, 0, 2);
                l.setBlockAndUpdate(table, Blocks.CRAFTING_TABLE.defaultBlockState());
                for (Entity e : l.getEntities((Entity) null, sp.getBoundingBox().inflate(12), e -> e.getTags().contains("rtshop_camtest"))) e.discard();
                net.minecraft.world.entity.npc.Villager v = EntityType.VILLAGER.create(l);
                if (v != null) {
                    v.moveTo(p.getX() + 0.5, p.getY(), p.getZ() - 2.5, 0F, 0F);
                    v.setYHeadRot(0F);
                    v.setYBodyRot(0F);
                    v.setNoAi(true);
                    v.setInvulnerable(true);
                    v.setSilent(true);
                    v.addTag("rtshop_camtest");
                    l.addFreshEntity(v);
                    villager = v.getId();
                }
                net.minecraft.world.entity.monster.Zombie z = EntityType.ZOMBIE.create(l);
                if (z != null) {
                    z.moveTo(p.getX() + 3.0, p.getY(), p.getZ() + 0.5, 90F, 0F);
                    z.setNoAi(true);
                    z.setInvulnerable(true);
                    z.setSilent(true);
                    z.setPersistenceRequired();
                    z.addTag("rtshop_camtest");
                    l.addFreshEntity(z);
                    zombie = z.getId();
                }
                l.setDayTime(6000);
                sp.connection.teleport(p.getX() + 0.5, p.getY(), p.getZ() + 0.5, 180F, 0F);
            });
            mc.setScreen(null);
            waitTicks(70);
        });
        // 1. 비교 — 예전 방식: 눈높이 0 인 표식을 플레이어의 눈 자리에 두고 카메라로 (눈높이 맞추기 끔) → 처음 몇 틱 동안 카메라가 천장 위로
        out.add(mc -> {
            if (mc.player == null || mc.level == null) return;
            CameraEye.disabledForTest = true;
            control = new Marker(EntityType.MARKER, mc.level);
            Vec3 eye = mc.player.getEyePosition();
            control.setPos(eye.x, eye.y, eye.z);
            control.xo = eye.x;
            control.yo = eye.y;
            control.zo = eye.z;
            control.xOld = eye.x;
            control.yOld = eye.y;
            control.zOld = eye.z;
            control.setYRot(180F);
            control.yRotO = 180F;
            FlashWatch.arm(tag + "_old_marker", 1500);
            mc.setCameraEntity(control);
            waitTicks(35);
        });
        out.add(mc -> {
            FlashWatch.stop();
            if (mc.player != null) mc.setCameraEntity(mc.player);
            CameraEye.disabledForTest = false;
            waitTicks(30);
        });
        // 2. 같은 표식이지만 눈높이 맞추기(CameraEye)를 켠 채로 — 다른 모드가 카메라 엔티티를 바꿀 때의 모습
        out.add(mc -> {
            if (mc.player == null || control == null) return;
            Vec3 eye = mc.player.getEyePosition();
            control.setPos(eye.x, eye.y, eye.z);
            control.xo = eye.x;
            control.yo = eye.y;
            control.zo = eye.z;
            FlashWatch.arm(tag + "_marker_snap", 1500);
            mc.setCameraEntity(control);
            waitTicks(35);
        });
        out.add(mc -> {
            FlashWatch.stop();
            if (mc.player != null) mc.setCameraEntity(mc.player);
            double[] old = FlashWatch.result(tag + "_old_marker");
            check("(info) 3.96.0 SH-2 " + tag + ": the old way (a zero-eye marker as camera) — what the frame watch sees inside a closed room",
                    true, FlashWatch.text(tag + "_old_marker") + " · eye fields " + CameraEye.stateForTest);
            check("3.96.0 SH-2 " + tag + ": switching the camera to another entity keeps its height (the eye-height catch-up is skipped), so no sky frame shows through the ceiling",
                    noFlash(tag + "_marker_snap") && CameraEye.verifiedForTest(),
                    FlashWatch.text(tag + "_marker_snap") + " · old " + Math.round(old[1] * 100) + "% · " + CameraEye.stateForTest + " · snaps " + CameraEye.snapsForTest);
            talkReturns = TalkCam.returnsForTest;
            waitTicks(20);
        });
        // 3. 대화 카메라: 북쪽의 주민과 이야기
        out.add(mc -> {
            if (villager < 0) return;
            JsonObject o = new JsonObject();
            o.addProperty("npc", "camtest");
            o.addProperty("entity", villager);
            o.addProperty("name", "시험 주민");
            o.addProperty("mode", "talk");
            o.addProperty("greet", "카메라 시험입니다. 천장이 낮은 방에서도 하늘이 보이면 안 됩니다.");
            o.add("topics", new JsonArray());
            o.addProperty("look", "");
            FlashWatch.arm(tag + "_talkcam", 2600);
            DialogueScreen.open(o);
            waitTicks(55);
        });
        out.add(mc -> {
            boolean cam = TalkCam.active() && mc.getCameraEntity() instanceof CamMarker && mc.screen instanceof DialogueScreen ds && ds.stageModeForTest() == TalkStage.CAMERA;
            FlashWatch.stop();
            check("3.96.0 SH-1 " + tag + ": the talk camera turns to the villager in a low room without a sky frame (eye height kept, eased in)",
                    cam && noFlash(tag + "_talkcam"), "cam=" + cam + " · " + FlashWatch.text(tag + "_talkcam") + " · at " + TalkCam.lastForTest);
            shot(mc, "158_" + tag + "_talkcam");
            FlashWatch.arm(tag + "_talkcam_back", 2200);
            mc.setScreen(null);
            waitTicks(48);
        });
        out.add(mc -> {
            FlashWatch.stop();
            boolean back = mc.getCameraEntity() == mc.player && !TalkCam.active() && TalkCam.returnsForTest > talkReturns;
            check("3.96.0 SH-1 " + tag + ": closing the talk eases the camera back to the player's eyes without a sky frame",
                    back && noFlash(tag + "_talkcam_back"), "back=" + back + " returns=" + (TalkCam.returnsForTest - talkReturns) + " · " + FlashWatch.text(tag + "_talkcam_back"));
            waitTicks(10);
        });
        // 3-1. 「나 · 만화 칸」: 모습이 있는 사람 셋이 말하는 장면 + 내 대답 (카메라 없이 칸으로)
        out.add(mc -> {
            JsonObject o = new JsonObject();
            o.addProperty("npc", "camtest");
            o.addProperty("entity", villager);
            o.addProperty("name", "에르윈");
            o.addProperty("mode", "scene");
            JsonArray lines = new JsonArray();
            lines.add("에르윈: 둘 다 들었지? 이번엔 셋이 함께 간다.");
            lines.add("아델: 기록은 내가 맡을게요.");
            lines.add("브람: 길은 내가 연다.");
            lines.add("▷ 알겠어요. 제가 앞장설게요.");
            o.add("lines", lines);
            o.add("topics", new JsonArray());
            o.addProperty("look", "erwin");
            JsonArray looks = new JsonArray();
            for (String[] l : new String[][]{{"아델", "adel"}, {"브람", "bram"}}) {
                JsonArray pair = new JsonArray();
                pair.add(l[0]);
                pair.add(l[1]);
                looks.add(pair);
            }
            o.add("looks", looks);
            portraits = NpcLookClient.portraitsForTest;
            DialogueScreen.open(o);
            waitTicks(20);
        });
        out.add(mc -> {
            boolean panels = mc.screen instanceof DialogueScreen ds && ds.stageModeForTest() == TalkStage.PANELS && !TalkCam.active();
            long drawn = NpcLookClient.portraitsForTest - portraits;
            check("3.96.0 FB-1 " + tag + ": a scene where several people speak is shown as comic panels (one person a panel, the speaker brighter), not the talk camera",
                    panels && drawn > 0 && TalkStage.panelsDrawnForTest > 0, "panels=" + panels + " portraits drawn " + drawn + " · cast " + TalkStage.lastCastForTest);
            shot(mc, "158_" + tag + "_panels");
            mc.setScreen(null);
            // 「가 · 초상」: 멀리서 하는 보고
            JsonObject o = new JsonObject();
            o.addProperty("npc", "camtest");
            o.addProperty("entity", -2);
            o.addProperty("name", "에르윈");
            o.addProperty("mode", "talk");
            o.addProperty("greet", "먼 길이었군. 보고를 듣겠네.");
            o.add("topics", new JsonArray());
            o.addProperty("look", "erwin");
            o.addProperty("remote", true);
            portraits = NpcLookClient.portraitsForTest;
            DialogueScreen.open(o);
            waitTicks(20);
        });
        out.add(mc -> {
            boolean portrait = mc.screen instanceof DialogueScreen ds && ds.stageModeForTest() == TalkStage.PORTRAIT && !TalkCam.active();
            long drawn = NpcLookClient.portraitsForTest - portraits;
            check("3.96.0 FB-1 " + tag + ": a report from afar shows the speaker's front portrait above the box (no camera)",
                    portrait && drawn > 0, "portrait=" + portrait + " drawn " + drawn);
            shot(mc, "158_" + tag + "_portrait");
            mc.setScreen(null);
            waitTicks(10);
        });
        // 4. 보스 등장 카메라 (동쪽의 좀비)
        out.add(mc -> {
            if (zombie < 0) return;
            FlashWatch.arm(tag + "_bosscam", 4200);
            BossCam.start(zombie, 3.6F, "orbit");
            waitTicks(90);
        });
        out.add(mc -> {
            FlashWatch.stop();
            boolean started = BossCam.startsForTest > 0;
            check("3.96.0 SH-2 " + tag + ": the boss intro camera starts and ends in a low room without a sky frame",
                    started && noFlash(tag + "_bosscam"), FlashWatch.text(tag + "_bosscam"));
            BossCam.stop();
            if (mc.player != null && mc.getCameraEntity() != mc.player) mc.setCameraEntity(mc.player);
            onServer(mc, sp -> {
                if (room != null) sp.connection.teleport(room.getX() + 0.5, room.getY(), room.getZ() + 0.5, 0F, 35F);
            });
            waitTicks(20);
        });
        // 5. 작업대 (모드팩에서는 Cinematic Interactions 의 장면 카메라)
        out.add(mc -> {
            if (table == null || mc.player == null || mc.gameMode == null) return;
            FlashWatch.arm(tag + "_craft", 3600);
            mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND,
                    new BlockHitResult(Vec3.atCenterOf(table).add(0, 0.5, 0), Direction.UP, table, false));
            waitTicks(76);
        });
        out.add(mc -> {
            FlashWatch.stop();
            String what = (mc.screen == null ? "no screen" : mc.screen.getClass().getName()) + " · camera " + (mc.getCameraEntity() == null ? "null" : mc.getCameraEntity().getClass().getName());
            RtShop.LOGGER.info("[rtshop-clienttest] crafting table scene: {}", what);
            check("3.96.0 SH-2 " + tag + ": right-clicking a crafting table in a low room shows no sky frame (the block scene camera of the pack, if any)",
                    noFlash(tag + "_craft"), FlashWatch.text(tag + "_craft") + " · " + what);
            shot(mc, "158_" + tag + "_craft");
            FlashWatch.arm(tag + "_craft_back", 2600);
            if (mc.player != null) mc.player.closeContainer();
            mc.setScreen(null);
            waitTicks(56);
        });
        out.add(mc -> {
            FlashWatch.stop();
            check("3.96.0 SH-2 " + tag + ": leaving the crafting table shows no sky frame",
                    noFlash(tag + "_craft_back"), FlashWatch.text(tag + "_craft_back") + " · camera " + (mc.getCameraEntity() == mc.player ? "player" : String.valueOf(mc.getCameraEntity())));
            onServer(mc, sp -> {
                for (Entity e : sp.serverLevel().getEntities((Entity) null, sp.getBoundingBox().inflate(16), e -> e.getTags().contains("rtshop_camtest"))) e.discard();
                if (room != null) {
                    for (BlockPos q : BlockPos.betweenClosed(room.offset(-4, -1, -4), room.offset(4, 2, 4))) {
                        if (!sp.serverLevel().getBlockState(q).isAir()) sp.serverLevel().setBlockAndUpdate(q, Blocks.AIR.defaultBlockState());
                    }
                }
                if (home != null) sp.connection.teleport(home.getX() + 0.5, home.getY(), home.getZ() + 0.5, sp.getYRot(), 0F);
            });
            waitTicks(20);
        });
        return out;
    }
}
