package com.rtshop.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 3.96.0 (FB-1 2단계 연출 — 메모 7 · 18 · 20 · 32 · 34, 사용자 12-07 21:2x "가, 나, 다를 적절히 함께 사용.
 * 멀리서 하는 보고는 가, 여럿이 말하는 큰 장면은 나, 일상 대화는 다와 같이 하는 형식 등으로."): 대화 상자 위쪽의 연출. 두 대화 화면(DialogueScreen ·
 * QuestTalkScreen)이 함께 쓴다.
 * <ul>
 * <li><b>가 · 초상</b> (PORTRAIT): 말하는 사람의 앞모습(그 NPC 의 실제 모습 — 그림 파일 없이 NpcLookClient.drawGui)이 대화 상자 위에 선다.
 *     둘이면 왼쪽 · 오른쪽, 셋이면 가운데도. 듣는 쪽은 어둡게, 말하는 쪽은 조금 커지고 말하는 동안 고개를 끄덕인다. 멀리서 하는 보고 · 곁에 그 NPC 가 없을 때.</li>
 * <li><b>나 · 만화 칸</b> (PANELS): 모습이 있는 NPC 가 둘 이상 말하는 장면 — 화면 위가 한 사람 한 칸으로 나뉘고, 말하는 칸이 커지며 금빛 테, 나머지는 어둡게.
 *     내가 대답을 고르는 장면이면 내 칸도 (대답을 고를 때 밝아짐).</li>
 * <li><b>다 · 대화 카메라</b> (CAMERA): 곁(10칸 안)의 NPC 와 이야기할 때 — 카메라가 어깨 너머로 그 사람을 비추고(TalkCam), 위아래 검은 띠 + 아래 띠에 자막.</li>
 * </ul>
 * 사람마다 대화 상자의 「연출」 단추로 바꾼다 (client.json 의 talkStage: auto 자동 · nocam 카메라 없이 · off 끔).
 */
public final class TalkStage {
    public static final int OFF = 0, PORTRAIT = 1, PANELS = 2, CAMERA = 3;
    public static final String[] SETTINGS = {"auto", "nocam", "off"};
    /** 「내 칸」을 가리키는 이름 (줄의 말하는 사람과 겹치지 않게). */
    public static final String ME = "\u0000me";
    /** 듣는 사람의 밝기. */
    static final float DIM = 0.42F;

    private final String mainName;
    private final int entity;
    private final boolean remote;
    /** 이름 → 모습 (모습을 아는 사람). */
    private final Map<String, String> looks = new LinkedHashMap<>();
    /** 이 대화에 나오는 사람 (나오는 차례, 모습이 있는 사람만, 셋까지). */
    private final List<String> cast = new ArrayList<>();
    private List<String> lastSpeakers = List.of();
    private boolean withMe;
    private int mode = OFF;
    /** 사람마다 {밝기, 강조 0~1} — 말하는 사람이 바뀌면 부드럽게 바뀐다. */
    private final Map<String, float[]> anim = new HashMap<>();
    private long lastFrame;

    /** 점검용 */
    public static int lastModeForTest = -1, drawsForTest, panelsDrawnForTest, meDrawnForTest;
    public static String lastCastForTest = "";

    public TalkStage(String mainName, String mainLook, int entity, boolean remote, List<String[]> others) {
        this.mainName = mainName == null ? "" : mainName;
        this.entity = entity;
        this.remote = remote;
        if (mainLook != null && !mainLook.isEmpty() && !this.mainName.isEmpty()) looks.put(this.mainName, mainLook);
        if (others != null) {
            for (String[] o : others) {
                if (o != null && o.length >= 2 && o[0] != null && o[1] != null && !o[0].isEmpty() && !o[1].isEmpty()) looks.putIfAbsent(o[0], o[1]);
            }
        }
    }

    // ------------------------------------------------------------------ 설정

    public static String setting() {
        String s = ClientConfig.get().talkStage;
        for (String k : SETTINGS) if (k.equals(s)) return k;
        return "auto";
    }

    /** 「연출」 단추를 눌렀다: 다음 설정으로 (저장). */
    public static void cycleSetting() {
        String now = setting();
        int i = 0;
        for (int k = 0; k < SETTINGS.length; k++) if (SETTINGS[k].equals(now)) i = k;
        ClientConfig c = ClientConfig.get();
        c.talkStage = SETTINGS[(i + 1) % SETTINGS.length];
        c.save();
    }

    public static String labelKey() {
        return "rtshop.talk.stage." + setting();
    }

    // ------------------------------------------------------------------ 고르기

    public int mode() {
        return mode;
    }

    public boolean cinematic() {
        return mode == CAMERA;
    }

    /** 이 이름의 모습 (모르면 ""). */
    public String lookOf(String name) {
        return looks.getOrDefault(name, "");
    }

    /**
     * 이 대화의 줄에 나오는 말하는 사람들로 연출을 고른다 (줄이 바뀔 때마다 — 처음 · 이야기 주제 · 퀘스트를 고를 때). hasReply = 내가 대답을 고르는 줄이 있다.
     * 멀리서 → 초상, 모습이 있는 NPC 가 둘 이상 → 만화 칸, 곁의 NPC → 대화 카메라 (안 되면 초상).
     */
    public void setup(List<String> speakers, boolean hasReply) {
        lastSpeakers = speakers == null ? List.of() : new ArrayList<>(speakers);
        withMe = hasReply;
        cast.clear();
        for (String s : lastSpeakers) {
            if (s == null || s.isEmpty() || cast.contains(s) || !NpcLookClient.hasLook(looks.get(s))) continue;
            cast.add(s);
            if (cast.size() >= 3) break;
        }
        // 말하는 줄이 없어도(인사 · 고르기만) 이 NPC 의 모습은 세운다
        if (cast.isEmpty() && NpcLookClient.hasLook(looks.get(mainName))) cast.add(mainName);
        String set = setting();
        int m;
        if ("off".equals(set)) m = OFF;
        else if (remote) m = cast.isEmpty() ? OFF : PORTRAIT;
        else if (cast.size() >= 2) m = PANELS;
        else if ("auto".equals(set) && TalkCam.start(entity)) m = CAMERA;
        else m = cast.isEmpty() ? OFF : PORTRAIT;
        if (m != CAMERA && TalkCam.active()) TalkCam.stop();
        mode = m;
        lastModeForTest = m;
        lastCastForTest = String.join(",", cast) + (withMe ? ",me" : "");
    }

    /** 설정을 바꾼 뒤 · 화면을 다시 열 때: 같은 줄들로 다시 고른다. */
    public void refresh() {
        setup(lastSpeakers, withMe);
    }

    /** 화면이 (다시) 열릴 때: 대화 카메라면 카메라를 이어 간다 (앞 화면이 닫히며 놓으려던 것을 붙잡음). */
    public void resume() {
        if (mode == CAMERA && !TalkCam.start(entity)) refresh();
    }

    /** 화면이 닫힐 때: 곧 이어지는 대화 화면이 없으면 카메라를 플레이어의 눈으로. */
    public void close() {
        if (TalkCam.active()) TalkCam.release();
    }

    // ------------------------------------------------------------------ 그리기

    /** 대화 카메라의 위 검은 띠 높이. */
    public static int barTop(int sh) {
        return Math.max(14, (int) (sh * 0.085F));
    }

    /**
     * 4.9.5 (사용자 12-12 14:50 「상호작용 시 화면 위아래에 나오는 검은 띠를 투명도를 조절하든가 해서 자연스럽게」 — 시안 나 「반투명 + 부드러운 끝」):
     * 위 띠는 반투명 (위 약 59% → 띠 끝 약 47%) 이고 그 아래로 부드럽게 사라진다 (예전: 95% 불투명한 검정).
     */
    public static void topBar(GuiGraphics g, int sw, int sh) {
        int top = barTop(sh), fade = Math.max(6, (int) (sh * 0.04F));
        g.fillGradient(0, 0, sw, top, 0x96000000, 0x78000000);
        g.fillGradient(0, top, sw, top + fade, 0x78000000, 0x00000000);
    }

    /** 4.9.5: 아래 자막 띠 — 위쪽은 투명하게 시작해 글자 쪽으로 어두워진다 (최대 약 77%, 예전: 95% 불투명한 검정). bandTop = 이름 줄 바로 위. */
    public static void subtitleBand(GuiGraphics g, int sw, int sh, int bandTop) {
        int fade = Math.max(20, (int) (sh * 0.1F));
        g.fillGradient(0, bandTop - fade, sw, bandTop + 5, 0x00000000, 0x8C000000);
        g.fillGradient(0, bandTop + 5, sw, sh, 0x8C000000, 0xC4000000);
    }

    /**
     * 대화 상자 · 단추보다 먼저 그린다 (모습은 깊이 150 근처 — 대화 상자는 그 위(+300)에 그려야 한다).
     * (bx, by, bw) = 대화 상자의 자리, speaker = 지금 말하는 사람 (ME = 내가 대답을 고르는 중), talking = 글자가 써지는 중.
     */
    public void draw(GuiGraphics g, Font font, int sw, int sh, int bx, int by, int bw, String speaker, boolean talking) {
        // 4.9.4: 대화 도중 카메라가 꺼졌으면(자리를 쓸 수 없게 됨 · 다른 모드가 옮김) 초상으로 — 위 검은 띠만 남은 플레이어 시점이 되지 않게
        if (mode == CAMERA && !TalkCam.active()) {
            mode = cast.isEmpty() ? OFF : PORTRAIT;
            lastModeForTest = mode;
        }
        if (mode == OFF) return;
        long now = System.currentTimeMillis();
        float dt = lastFrame == 0 ? 1F : Mth.clamp((now - lastFrame) / 160F, 0.02F, 1F);
        lastFrame = now;
        drawsForTest++;
        try {
            switch (mode) {
                case PORTRAIT -> portraits(g, sh, bx, by, bw, speaker, talking, dt);
                case PANELS -> panels(g, font, sh, bx, by, bw, speaker, talking, dt);
                case CAMERA -> topBar(g, sw, sh);
                default -> {
                }
            }
        } catch (Throwable t) {
            // 그리다 오류가 나면 이 대화에서는 연출 없이 (대화는 이어진다)
            com.rtshop.RtShop.LOGGER.warn("[rtshop] 대화 연출을 그리지 못해 이 대화에서는 끕니다: {}", t.toString());
            mode = OFF;
        }
    }

    private float[] anim(String name, boolean on, float dt) {
        float[] a = anim.computeIfAbsent(name, k -> new float[]{on ? 1F : DIM, on ? 1F : 0F});
        a[0] += ((on ? 1F : DIM) - a[0]) * dt;
        a[1] += ((on ? 1F : 0F) - a[1]) * dt;
        return a;
    }

    private boolean speaking(String name, String speaker) {
        // 혼자 서 있으면 도움말 · 알림 줄에서도 밝게 (깜빡이지 않게)
        return name.equals(speaker) || (cast.size() == 1 && !withMe && !cast.contains(speaker));
    }

    /** 가 · 초상: 대화 상자 위에 허리 위가 보이게 선다 (다리는 대화 상자 뒤). */
    private void portraits(GuiGraphics g, int sh, int bx, int by, int bw, String speaker, boolean talking, float dt) {
        int n = cast.size();
        if (n == 0) return;
        float h = Mth.clamp(sh * 0.42F, 84F, 160F);
        float foot = by + h * 0.34F;
        for (int i = 0; i < n; i++) {
            String name = cast.get(i);
            boolean on = speaking(name, speaker);
            float[] a = anim(name, on, dt);
            float cx, yaw;
            if (n == 1) {
                cx = bx + bw * 0.2F;
                yaw = 16F;
            } else if (i == 0) {
                cx = bx + bw * 0.18F;
                yaw = 20F;
            } else if (i == n - 1) {
                cx = bx + bw * 0.82F;
                yaw = -20F;
            } else {
                cx = bx + bw * 0.5F;
                yaw = 0F;
            }
            NpcLookClient.drawGui(g, looks.get(name), cx, foot, h * (1F + 0.06F * a[1]), yaw, a[0], on && talking);
        }
    }

    /** 나 · 만화 칸: 대화 상자 위를 사람 수만큼 칸으로 나눈다 (말하는 칸이 커지고 금빛 테). */
    private void panels(GuiGraphics g, Font font, int sh, int bx, int by, int bw, String speaker, boolean talking, float dt) {
        List<String> who = new ArrayList<>(cast);
        if (withMe) who.add(ME);
        int n = who.size();
        if (n == 0) return;
        int bottom = by - 16;
        int top = Math.max(6, bottom - (int) Mth.clamp(sh * 0.5F, 80F, 170F));
        int ph = bottom - top;
        if (ph < 48) {   // 화면이 너무 낮으면 초상으로
            portraits(g, sh, bx, by, bw, speaker, talking, dt);
            return;
        }
        int gap = 6;
        int pw = (bw - gap * (n - 1)) / n;
        // 말하는 칸을 마지막에 (커진 칸이 옆 칸 위로)
        List<Integer> order = new ArrayList<>();
        for (int i = 0; i < n; i++) if (!who.get(i).equals(speaker)) order.add(i);
        for (int i = 0; i < n; i++) if (who.get(i).equals(speaker)) order.add(i);
        for (int i : order) {
            String name = who.get(i);
            boolean on = name.equals(speaker);
            float[] a = anim(name, on, dt);
            int grow = Math.round(4 * a[1]);
            int x0 = bx + i * (pw + gap) - grow, x1 = bx + i * (pw + gap) + pw + grow;
            int y0 = top - grow, y1 = bottom + grow;
            g.pose().pushPose();
            g.pose().translate(0, 0, on ? 40 : 0);
            g.fillGradient(x0, y0, x1, y1, shade(0xFF34507A, a[0]), shade(0xFF1E2A1A, a[0]));
            g.fill(x0, y1 - (y1 - y0) / 4, x1, y1, shade(0x553A5A2A, a[0]));
            g.pose().popPose();
            float fh = ph * 1.3F;
            float foot = y1 + fh * 0.32F;
            g.enableScissor(x0 + 1, y0 + 1, x1 - 1, y1 - 1);
            try {
                if (ME.equals(name)) {
                    drawMe(g, (x0 + x1) / 2F, foot, fh);
                    if (a[0] < 0.99F) {   // 내 모습은 빛깔을 바꿀 수 없어 어두운 막을 덮는다
                        g.pose().pushPose();
                        g.pose().translate(0, 0, 220);
                        g.fill(x0, y0, x1, y1, ((int) ((1F - a[0]) * 200) << 24));
                        g.pose().popPose();
                    }
                } else {
                    NpcLookClient.drawGui(g, looks.get(name), (x0 + x1) / 2F, foot, fh, 0F, a[0], on && talking);
                }
            } finally {
                g.disableScissor();
            }
            g.pose().pushPose();
            g.pose().translate(0, 0, 300 + (on ? 40 : 0));
            int border = on ? 0xFFF0D080 : 0xFF6B5A3A;
            int bwid = on ? 2 : 1;
            g.fill(x0, y0, x1, y0 + bwid, border);
            g.fill(x0, y1 - bwid, x1, y1, border);
            g.fill(x0, y0, x0 + bwid, y1, border);
            g.fill(x1 - bwid, y0, x1, y1, border);
            String label = ME.equals(name) ? meName() : name;
            float s = on ? 0.8F : 0.7F;
            Ui.scaledText(g, font, label, x0 + 5, y1 - 11, s, on ? 0xFFFFF0C8 : 0xAAE8DCC0, true);
            g.pose().popPose();
            panelsDrawnForTest++;
        }
    }

    private static String meName() {
        Player p = Minecraft.getInstance().player;
        return p == null ? "" : p.getName().getString();
    }

    /** 내 칸: 플레이어를 앞모습으로 (다른 모드가 바꾼 모델이 아닌 원래 모델 — MobPortrait 와 같은 방법). 각은 그린 뒤 되돌린다. */
    private static void drawMe(GuiGraphics g, float x, float foot, float height) {
        Player p = Minecraft.getInstance().player;
        if (p == null) return;
        float body = p.yBodyRot, yRot = p.getYRot(), xRot = p.getXRot(), headO = p.yHeadRotO, head = p.yHeadRot;
        try {
            p.yBodyRot = 180F;
            p.setYRot(180F);
            p.setXRot(0F);
            p.yHeadRot = 180F;
            p.yHeadRotO = 180F;
            MobPortrait.renderFront(g, x, foot, height / 1.8F, p);
            meDrawnForTest++;
        } finally {
            p.yBodyRot = body;
            p.setYRot(yRot);
            p.setXRot(xRot);
            p.yHeadRotO = headO;
            p.yHeadRot = head;
        }
    }

    /** 빛깔에 밝기를 곱한다 (투명도는 그대로). */
    private static int shade(int argb, float k) {
        int a = argb >>> 24;
        int r = (int) (((argb >> 16) & 255) * k), gg = (int) (((argb >> 8) & 255) * k), b = (int) ((argb & 255) * k);
        return a << 24 | r << 16 | gg << 8 | b;
    }
}
