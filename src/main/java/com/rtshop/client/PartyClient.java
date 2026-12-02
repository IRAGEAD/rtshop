package com.rtshop.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.rtshop.RtShop;
import com.rtshop.net.PartyActionPacket;
import com.rtshop.net.ShopNet;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;
import org.joml.Vector4f;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * 3.90 (M-36) 파티의 화면 쪽: 서버가 보낸 파티(파티원 · 자리 · 직업 · 고유 색), 파티 화면의 자료, 핑.
 * <ul>
 * <li>윤곽 「나」: 파티원은 사람마다 고유 색의 테두리로, 벽 너머도 보인다 (게임의 발광 윤곽을 화면에서만 켠다 — mixin/PartyGlowMixin).</li>
 * <li>핑 「다」: 키를 짧게 누르면 「여기로」, 꾹 누르면 네 가지(여기로 · 위험 · 도와줘 · 전리품)에서 고른다 (바라보는 방향을 움직여 고름).
 *     생물을 보고 찍으면 그 생물을 따라다니고 윤곽이 생기며, 상자 · 광석 같은 블록은 테두리가 빛난다.</li>
 * </ul>
 */
@Mod.EventBusSubscriber(modid = RtShop.MODID, value = Dist.CLIENT)
public final class PartyClient {
    private PartyClient() {
    }

    /** 파티원의 고유 색 (파티 안의 순서대로, 12명까지 서로 다르다). HUD 의 띠 · 윤곽 · 핑이 같은 색을 쓴다. */
    public static final int[] COLORS = {0xFFC454, 0x6EC8FF, 0x96E882, 0xF082BE, 0xBE96FF, 0xFF965A, 0x5AE0D0, 0xE0E060, 0xFF7070, 0x90A0FF, 0xD0D0D0, 0xFFB0E0};
    public static final String[] KINDS = {"go", "danger", "help", "loot"};
    /** 종류의 색: 여기로 = 찍은 사람의 색(0), 위험 빨강, 도와줘 초록, 전리품 금빛. */
    private static final int[] KIND_COLORS = {0, 0xFF5040, 0x60D070, 0xF6DC96};

    public static final class Member {
        public UUID id;
        public String name = "?", dim = "", jobs = "";
        public boolean leader, online, down;
        public float hp, max = 20;
        public double x, y, z;
        public boolean hasPos;
        public int color, eid = -1;
    }

    public static final class Ping {
        public String from = "", kind = "go", dim = "";
        public int color, entity = -1;
        public double x, y, z;
        public boolean block;
        public long born, until;
    }

    public static volatile List<Member> members = List.of();
    public static volatile int maxMembers = 12;
    public static volatile boolean outlinesAllowed = true, pingsAllowed = true;
    /** 파티 화면의 자료 (서버가 마지막으로 보낸 것). */
    public static volatile JsonObject screen = new JsonObject();
    public static volatile long screenAt;
    public static final List<Ping> PINGS = new CopyOnWriteArrayList<>();
    /** mixin 이 방금 물어본 생물의 윤곽 색 (-1 = 없음): 바로 뒤에 게임이 윤곽 색을 정할 때 이 값으로 바꾼다. */
    public static volatile int pendingOutline = -1;
    /** 점검용. */
    public static volatile int pingsShownForTest, outlineAskedForTest, pingsSentForTest;

    public static int color(int index) {
        return COLORS[Math.floorMod(index, COLORS.length)];
    }

    public static int kindColor(Ping p) {
        int k = java.util.Arrays.asList(KINDS).indexOf(p.kind);
        return k <= 0 ? color(p.color) : KIND_COLORS[k];
    }

    public static String L(String ko, String en) {
        return HudLang.storyEn() ? en : ko;
    }

    public static String kindName(String kind) {
        return switch (kind) {
            case "danger" -> L("위험", "Danger");
            case "help" -> L("도와줘", "Help");
            case "loot" -> L("전리품", "Loot");
            default -> L("여기로", "Here");
        };
    }

    // ------------------------------------------------------------------ 서버가 보낸 것

    public static void accept(String json) {
        try {
            JsonObject o = JsonParser.parseString(json).getAsJsonObject();
            if (o.has("ping")) {
                addPing(o.getAsJsonObject("ping"));
                return;
            }
            List<Member> list = new ArrayList<>();
            if (o.has("members")) {
                JsonArray arr = o.getAsJsonArray("members");
                for (JsonElement e : arr) {
                    JsonObject m = e.getAsJsonObject();
                    Member x = new Member();
                    x.id = UUID.fromString(m.get("id").getAsString());
                    x.name = m.get("name").getAsString();
                    x.leader = m.get("leader").getAsBoolean();
                    x.online = m.get("online").getAsBoolean();
                    x.hp = m.get("hp").getAsFloat();
                    x.max = Math.max(1, m.get("max").getAsFloat());
                    x.dim = m.has("dim") ? m.get("dim").getAsString() : "";
                    x.color = m.has("color") ? m.get("color").getAsInt() : list.size();
                    x.down = m.has("down") && m.get("down").getAsBoolean();
                    x.eid = m.has("eid") ? m.get("eid").getAsInt() : -1;
                    x.jobs = m.has("jobs") ? m.get("jobs").getAsString() : "";
                    if (m.has("x")) {
                        x.x = m.get("x").getAsDouble();
                        x.y = m.get("y").getAsDouble();
                        x.z = m.get("z").getAsDouble();
                        x.hasPos = true;
                    }
                    list.add(x);
                }
            }
            members = list;
            if (o.has("max")) maxMembers = o.get("max").getAsInt();
            if (o.has("outlines")) outlinesAllowed = o.get("outlines").getAsBoolean();
            if (o.has("pings")) pingsAllowed = o.get("pings").getAsBoolean();
            if (o.has("screen")) {
                screen = o;
                screenAt = System.currentTimeMillis();
                Minecraft mc = Minecraft.getInstance();
                if (o.has("open") && mc.player != null && mc.screen == null) mc.setScreen(new PartyScreen());
            }
        } catch (Exception e) {
            members = List.of();
        }
    }

    public static void clear() {
        members = List.of();
        screen = new JsonObject();
        PINGS.clear();
        pendingOutline = -1;
    }

    public static void send(int action, String arg) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.getConnection() != null) ShopNet.CHANNEL.sendToServer(new PartyActionPacket(action, arg));
    }

    public static Member me() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return null;
        for (Member m : members) if (m.id.equals(mc.player.getUUID())) return m;
        return null;
    }

    // ------------------------------------------------------------------ 윤곽

    /** 이 생물에 그릴 윤곽의 색 (없으면 -1): 파티원(나 빼고) 또는 핑이 찍힌 생물. */
    public static int outlineColor(Entity e) {
        outlineAskedForTest++;
        Minecraft mc = Minecraft.getInstance();
        if (e == null || mc.player == null || e == mc.player) return -1;
        ClientConfig cfg = ClientConfig.get();
        if (cfg.partyOutlines && outlinesAllowed && e instanceof Player) {
            UUID id = e.getUUID();
            for (Member m : members) if (m.online && m.id.equals(id)) return color(m.color);
        }
        if (cfg.partyPings && !PINGS.isEmpty()) {
            long now = System.currentTimeMillis();
            for (Ping p : PINGS) if (p.entity == e.getId() && now < p.until) return kindColor(p);
        }
        return -1;
    }

    /** 점검용: 연결(mixin)이 마지막으로 물어본 생물 · 마지막으로 윤곽을 켠 생물과 색 · 그때. */
    public static volatile int lastAskedId = -1, lastOutlinedId = -1, lastOutlinedColor = -1, probeId = -1;
    public static volatile long lastOutlinedAt;
    public static final List<String> PROBE_CALLERS = new CopyOnWriteArrayList<>();

    /**
     * mixin 이 부르는 곳: 이 생물의 윤곽 색을 정해 pendingOutline 에 적고 돌려준다 (없으면 -1).
     * 게임은 생물마다 "윤곽을 그릴까 → 색 정하기"를 잇달아 하므로, 색을 정하는 쪽(PartyGlowColorMixin)이 이 값을 쓴다.
     */
    public static int hook(Entity e) {
        int c = outlineColor(e);
        pendingOutline = c;
        if (e != null) {
            lastAskedId = e.getId();
            if (c >= 0) {
                lastOutlinedId = e.getId();
                lastOutlinedColor = c;
                lastOutlinedAt = System.currentTimeMillis();
            }
            if (probeId == e.getId() && PROBE_CALLERS.size() < 4) {   // 점검용: 누가 물었는가 (모드팩에서 다른 모드와 엮이는 모습을 보려고)
                StackTraceElement[] st = Thread.currentThread().getStackTrace();
                StringBuilder sb = new StringBuilder();
                for (int i = 2; i < Math.min(st.length, 7); i++) sb.append(st[i].getClassName().substring(st[i].getClassName().lastIndexOf('.') + 1)).append('.').append(st[i].getMethodName()).append(' ');
                String line = sb.toString().trim();
                if (!PROBE_CALLERS.contains(line)) PROBE_CALLERS.add(line);
            }
        }
        return c;
    }

    // ------------------------------------------------------------------ 핑

    static void addPing(JsonObject j) {
        Ping p = new Ping();
        p.from = j.get("from").getAsString();
        p.kind = j.get("kind").getAsString();
        p.color = j.get("color").getAsInt();
        p.x = j.get("x").getAsDouble();
        p.y = j.get("y").getAsDouble();
        p.z = j.get("z").getAsDouble();
        p.entity = j.get("entity").getAsInt();
        p.block = j.get("block").getAsBoolean();
        p.dim = j.get("dim").getAsString();
        p.born = System.currentTimeMillis();
        p.until = p.born + Math.max(2, j.get("sec").getAsInt()) * 1000L;
        addPing(p, true);
    }

    public static void addPing(Ping p, boolean sound) {
        PINGS.removeIf(o -> o.from.equals(p.from) && o.kind.equals(p.kind));   // 같은 사람의 같은 종류는 새 것으로 바꾼다
        PINGS.add(p);
        if (!sound || !ClientConfig.get().partyPings) return;
        Minecraft mc = Minecraft.getInstance();
        float pitch = switch (p.kind) {
            case "danger" -> 0.6F;
            case "help" -> 0.9F;
            case "loot" -> 1.6F;
            default -> 1.25F;
        };
        mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.EXPERIENCE_ORB_PICKUP, pitch));
    }

    private static boolean wasDown, wheel;
    private static long pressedAt;
    private static float yaw0, pitch0;
    private static double tx, ty, tz;
    private static int tEntity = -1;
    private static boolean tBlock, tHit;
    /** 바퀴에서 고른 칸 (-1 = 아직 가운데). */
    public static volatile int wheelPick = -1;
    public static volatile boolean wheelOpen;

    /** 바라보는 곳을 잰다: 생물 → 그 생물, 블록 → 그 자리 (상자 · 광석이면 블록 핑). 아무것도 없으면 false. */
    private static boolean aim(Minecraft mc) {
        Entity cam = mc.getCameraEntity();
        if (cam == null || mc.level == null) return false;
        double range = 128;
        Vec3 eye = cam.getEyePosition(1F), look = cam.getViewVector(1F), end = eye.add(look.scale(range));
        BlockHitResult bh = mc.level.clip(new ClipContext(eye, end, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, cam));
        double max = bh.getType() == HitResult.Type.MISS ? range : bh.getLocation().distanceTo(eye);
        Vec3 to = eye.add(look.scale(max));
        EntityHitResult eh = ProjectileUtil.getEntityHitResult(cam, eye, to, cam.getBoundingBox().expandTowards(look.scale(max)).inflate(1.0),
                e -> !e.isSpectator() && e.isPickable() && e instanceof LivingEntity, max * max);
        tEntity = -1;
        tBlock = false;
        if (eh != null) {
            Entity e = eh.getEntity();
            tEntity = e.getId();
            tx = e.getX();
            ty = e.getY() + e.getBbHeight() + 0.4;
            tz = e.getZ();
            return true;
        }
        if (bh.getType() == HitResult.Type.MISS) return false;
        BlockPos bp = bh.getBlockPos();
        BlockState st = mc.level.getBlockState(bp);
        if (st.hasBlockEntity() || st.is(net.minecraftforge.common.Tags.Blocks.ORES)) {
            tBlock = true;
            tx = bp.getX() + 0.5;
            ty = bp.getY() + 0.5;
            tz = bp.getZ() + 0.5;
        } else {
            tx = bh.getLocation().x;
            ty = bh.getLocation().y;
            tz = bh.getLocation().z;
        }
        return true;
    }

    private static void sendPing(String kind) {
        Minecraft mc = Minecraft.getInstance();
        if (!tHit || mc.getConnection() == null) return;
        ShopNet.CHANNEL.sendToServer(new PartyActionPacket(PartyActionPacket.PING, kind, tx, ty, tz, tEntity, tBlock));
        pingsSentForTest++;
    }

    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent event) {
        try {
            onTick$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("PartyClient.onTick", rtshop$t);
        }
    }

    private static void onTick$safe(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            wasDown = false;
            wheelOpen = false;
            return;
        }
        while (ClientModEvents.PARTY_KEY.consumeClick()) {
            if (mc.screen == null) {
                mc.setScreen(new PartyScreen());
                send(PartyActionPacket.OPEN, "");
            }
        }
        long now = System.currentTimeMillis();
        if (!PINGS.isEmpty()) PINGS.removeIf(p -> now >= p.until);
        boolean can = mc.screen == null && ClientConfig.get().partyPings && pingsAllowed;
        boolean down = can && ClientModEvents.PING_KEY.isDown();
        if (down && !wasDown) {
            pressedAt = now;
            wheel = false;
            wheelPick = -1;
            tHit = aim(mc);
            yaw0 = mc.player.getYRot();
            pitch0 = mc.player.getXRot();
        }
        if (down && !wheel && now - pressedAt > 220L) wheel = true;
        if (down && wheel) {
            float dx = net.minecraft.util.Mth.wrapDegrees(mc.player.getYRot() - yaw0), dy = mc.player.getXRot() - pitch0;
            if (dx * dx + dy * dy < 3F * 3F) wheelPick = -1;
            else if (Math.abs(dx) > Math.abs(dy)) wheelPick = dx > 0 ? 1 : 3;   // 오른쪽 = 위험, 왼쪽 = 전리품
            else wheelPick = dy < 0 ? 0 : 2;                                    // 위 = 여기로, 아래 = 도와줘
        }
        if (!down && wasDown) {
            if (!wheel) sendPing("go");
            else if (wheelPick >= 0) sendPing(KINDS[wheelPick]);
            wheel = false;
        }
        wheelOpen = down && wheel || wheelForced;
        wasDown = down;
        while (ClientModEvents.PING_KEY.consumeClick()) {
            // 누른 횟수는 쓰지 않는다 (누르고 있는 동안을 본다)
        }
    }

    // ------------------------------------------------------------------ 세계의 자리 → 화면의 자리

    private static Matrix4f proj, view;
    private static Vec3 camPos = Vec3.ZERO;

    @SubscribeEvent
    public static void onLevel(RenderLevelStageEvent event) {
        try {
            onLevel$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("PartyClient.onLevel", rtshop$t);
        }
    }

    private static void onLevel$safe(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES) return;
        proj = new Matrix4f(event.getProjectionMatrix());
        view = new Matrix4f(event.getPoseStack().last().pose());
        camPos = event.getCamera().getPosition();
        // 블록 핑: 그 블록의 테두리
        Minecraft mc = Minecraft.getInstance();
        if (PINGS.isEmpty() || mc.level == null || !ClientConfig.get().partyPings) return;
        String dim = mc.level.dimension().location().toString();
        MultiBufferSource.BufferSource buf = mc.renderBuffers().bufferSource();
        PoseStack ps = event.getPoseStack();
        boolean any = false;
        for (Ping p : PINGS) {
            if (!p.block || !p.dim.equals(dim)) continue;
            int c = kindColor(p);
            BlockPos bp = BlockPos.containing(p.x, p.y, p.z);
            ps.pushPose();
            ps.translate(bp.getX() - camPos.x, bp.getY() - camPos.y, bp.getZ() - camPos.z);
            float pulse = 0.75F + 0.25F * (float) Math.sin((System.currentTimeMillis() - p.born) / 180.0);
            LevelRenderer.renderLineBox(ps, buf.getBuffer(RenderType.lines()), new AABB(-0.02, -0.02, -0.02, 1.02, 1.02, 1.02),
                    (c >> 16 & 255) / 255F, (c >> 8 & 255) / 255F, (c & 255) / 255F, pulse);
            ps.popPose();
            any = true;
        }
        if (any) buf.endBatch(RenderType.lines());
    }

    /** 화면의 자리 {x, y, 앞에 있는가(1/0)}. 아직 그린 적이 없으면 null. */
    static float[] project(double x, double y, double z, int sw, int sh) {
        if (proj == null || view == null) return null;
        Vector4f v = new Vector4f((float) (x - camPos.x), (float) (y - camPos.y), (float) (z - camPos.z), 1F);
        v.mul(view);
        v.mul(proj);
        boolean front = v.w > 0.05F;
        float w = front ? v.w : Math.max(0.05F, -v.w);
        float nx = v.x / w, ny = v.y / w;
        if (!front) {   // 뒤에 있으면 반대쪽 가장자리로
            nx = -nx;
            ny = -ny;
        }
        return new float[]{(nx * 0.5F + 0.5F) * sw, (1F - (ny * 0.5F + 0.5F)) * sh, front ? 1F : 0F};
    }

    // ------------------------------------------------------------------ 핑 그리기 (HUD 층)

    private static void diamond(GuiGraphics g, float cx, float cy, float r, int fill, int edge) {
        g.pose().pushPose();
        g.pose().translate(cx, cy, 0);
        g.pose().mulPose(Axis.ZP.rotationDegrees(45F));
        int h = Math.round(r * 0.72F);
        g.fill(-h - 1, -h - 1, h + 1, h + 1, edge);
        g.fill(-h, -h, h, h, fill);
        g.pose().popPose();
    }

    private static String glyph(String kind) {
        return switch (kind) {
            case "danger" -> "!";
            case "help" -> "+";
            case "loot" -> "◆";
            default -> "▼";
        };
    }

    public static void render(GuiGraphics g, int sw, int sh) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || mc.options.hideGui) return;
        if (wheelOpen) wheel(g, sw, sh);
        if (PINGS.isEmpty() || !ClientConfig.get().partyPings) return;
        String dim = mc.level.dimension().location().toString();
        long now = System.currentTimeMillis();
        int shown = 0;
        for (Ping p : PINGS) {
            if (!p.dim.equals(dim) || now >= p.until) continue;
            double x = p.x, y = p.y, z = p.z;
            String target = "";
            if (p.entity >= 0) {
                Entity e = mc.level.getEntity(p.entity);
                if (e != null) {
                    x = e.getX();
                    y = e.getY() + e.getBbHeight() + 0.4;
                    z = e.getZ();
                    target = e.getDisplayName().getString();
                }
            } else if (p.block) {
                target = mc.level.getBlockState(BlockPos.containing(p.x, p.y, p.z)).getBlock().getName().getString();
                y += 0.9;
            }
            float[] s = project(x, y, z, sw, sh);
            if (s == null) continue;
            int col = kindColor(p);
            float age = (now - p.born) / 1000F, left = (p.until - now) / 1000F;
            float alpha = Math.min(1F, Math.min(age * 5F, left * 2F));
            int a = Math.max(8, Math.round(alpha * 255F)) << 24;
            int margin = 18;
            boolean inside = s[2] > 0.5F && s[0] >= margin && s[0] <= sw - margin && s[1] >= margin && s[1] <= sh - margin;
            float px = s[0], py = s[1];
            if (!inside) {   // 화면 밖: 가장자리에 붙이고 방향을 가리킨다
                float cx = sw / 2F, cy = sh / 2F, dx = px - cx, dy = py - cy;
                float len = (float) Math.max(1e-3, Math.sqrt(dx * dx + dy * dy));
                float k = Math.min((cx - margin) / Math.max(1e-3F, Math.abs(dx)), (cy - margin) / Math.max(1e-3F, Math.abs(dy)));
                px = cx + dx * k;
                py = cy + dy * k;
                g.pose().pushPose();
                g.pose().translate(px + dx / len * 10F, py + dy / len * 10F, 0);
                g.pose().mulPose(Axis.ZP.rotation((float) Math.atan2(dy, dx)));
                g.fill(-3, -1, 3, 1, a | col);
                g.fill(1, -3, 3, 3, a | col);
                g.pose().popPose();
            }
            float pop = age < 0.25F ? 1.6F - age * 2.4F : 1F;
            g.pose().pushPose();
            g.pose().translate(0, 0, 120);
            diamond(g, px, py, 7F * pop, a | 0x221710, a | col);
            String gl = glyph(p.kind);
            g.drawString(mc.font, gl, Math.round(px - mc.font.width(gl) / 2F), Math.round(py - 4), a | col, false);
            if (inside) g.fill(Math.round(px), Math.round(py + 7), Math.round(px) + 1, Math.round(py + 15), (Math.round(alpha * 190F) << 24) | col);
            String label = target.isEmpty() ? p.from : p.from + " · " + target;
            int lw = RaidText.w(mc.font, label, RaidText.SANS);
            int lx = Math.round(Math.max(2, Math.min(sw - lw - 2, px - lw / 2F))), ly = Math.round(Math.max(2, py - 19));
            g.fill(lx - 2, ly - 1, lx + lw + 2, ly + 9, (Math.round(alpha * 150F) << 24));
            RaidText.draw(g, mc.font, label, RaidText.SANS, lx, ly, a | 0xF2E6C8);
            int dist = (int) Math.round(Math.sqrt(mc.player.distanceToSqr(x, y, z)));
            String d = dist + (HudLang.storyEn() ? "m" : "칸");
            int dw = RaidText.w(mc.font, d, RaidText.SANS);
            RaidText.draw(g, mc.font, d, RaidText.SANS, Math.round(Math.max(2, Math.min(sw - dw - 2, px - dw / 2F))), Math.round(Math.min(sh - 10, py + (inside ? 16 : 9))), a | col);
            g.pose().popPose();
            shown++;
        }
        pingsShownForTest = shown;
    }

    /** 꾹 눌렀을 때의 바퀴: 위 여기로 · 오른쪽 위험 · 아래 도와줘 · 왼쪽 전리품. 바라보는 방향을 움직여 고르고 키를 떼면 찍힌다. */
    public static void wheel(GuiGraphics g, int sw, int sh) {
        Minecraft mc = Minecraft.getInstance();
        int cx = sw / 2, cy = sh / 2, w = 52, h = 16, r = 30;
        int[][] at = {{cx - w / 2, cy - r - h}, {cx + r - 8, cy - h / 2}, {cx - w / 2, cy + r}, {cx - r - w + 8, cy - h / 2}};
        Member me = me();
        g.pose().pushPose();
        g.pose().translate(0, 0, 130);
        for (int i = 0; i < 4; i++) {
            boolean sel = wheelPick == i;
            int col = i == 0 ? color(me == null ? 0 : me.color) : KIND_COLORS[i];
            int x = at[i][0], y = at[i][1];
            g.fill(x - 1, y - 1, x + w + 1, y + h + 1, sel ? 0xFFF6DC96 : 0xFF785824);
            g.fill(x, y, x + w, y + h, sel ? 0xF046321E : 0xE622170F);
            diamond(g, x + 9, y + h / 2F, 5F, 0xFF221710, 0xFF000000 | col);
            RaidText.draw(g, mc.font, kindName(KINDS[i]), RaidText.SANS, x + 18, y + 5, sel ? 0xFFFFFFFF : 0xFFF2E6C8);
        }
        g.pose().popPose();
    }

    /** 점검용: 바퀴를 연 것처럼 보인다. */
    public static void wheelForTest(boolean open, int pick) {
        wheelForced = open;
        wheelOpen = open;
        wheelPick = pick;
    }

    /** 점검용: 키를 누르지 않아도 바퀴를 열어 둔다. */
    private static volatile boolean wheelForced;
}
