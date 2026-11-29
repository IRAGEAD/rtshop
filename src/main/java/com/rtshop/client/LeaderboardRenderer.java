package com.rtshop.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.rtshop.RtShop;
import com.rtshop.rank.LeaderboardBlock;
import com.rtshop.rank.LeaderboardBlockEntity;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

import java.util.List;

/**
 * 리더보드 「불씨의 비석」 (3.90, M-22 — 시안 tools/gen_leaderboard_mock6.py, 그림 tools/gen_leaderboard_art.py):
 * 현무암 두 단 받침과 금띠, 윗모서리를 깎은 흑요석 판(금 상감 · 불꽃 문장 · 순위 메달은 그림에 구워 둠), 그 위에 게임이 쓰는 글씨
 * (금박 제목 · 타오르는 이름과 기록 · 「불이 기억하는 이름들」), 숨 쉬듯 밝아지는 틈의 불씨, 떠오르는 불티.
 * 종목은 정한 시간(기본 10초)마다 바뀌고, 바뀔 때 이름이 불티로 흩어졌다가 새 이름이 타오르며 떠오른다.
 * 자리 값(그림의 픽셀)은 gen_leaderboard_art.py 의 상수와 같아야 한다.
 * <p>3.90.1 (사용자 11-29 23:58, Photon): 셰이더는 RenderType.eyes 를 "스스로 빛나는 불투명 단계"로 그려서 빛 그림의 검은 바탕이 그대로 칠해졌다 —
 * 앞면의 금 상감 · 문장 · 2 ~ 5위 메달이 덮여 까만 판에 틈의 불씨와 1위 메달만 보였다 (강화 모루 3.75 와 같은 일). 셰이더가 켜져 있으면 빛은
 * 바탕을 투명하게 한 그림(…_sh.png)을 반투명 단계(RenderType.text)로 그린다. 셰이더가 없으면 전과 같다.
 */
public class LeaderboardRenderer implements BlockEntityRenderer<LeaderboardBlockEntity> {
    private static ResourceLocation tex(String n) {
        return new ResourceLocation(RtShop.MODID, "textures/block/leaderboard/" + n + ".png");
    }

    static final ResourceLocation FACE = tex("face"), FACE_GLOW = tex("face_glow"), BACK = tex("back"), BACK_GLOW = tex("back_glow"),
            OBSIDIAN = tex("obsidian"), BASALT = tex("basalt"), GOLD_TEX = tex("gold"), BASE_CRACKS = tex("base_cracks"), BASE_GLOW = tex("base_glow"),
            SPARK = tex("spark"), DOT = tex("dot"),
            FACE_GLOW_SH = tex("face_glow_sh"), BACK_GLOW_SH = tex("back_glow_sh"), BASE_GLOW_SH = tex("base_glow_sh"), SPARK_SH = tex("spark_sh");
    /** 앞면 그림의 크기와 자리 (픽셀). */
    static final float FW = 408F, FH = 640F, TITLE_Y = 110F, ROW0 = 196F, ROW_STEP = 68F, NAME_X = 96F, VALUE_X = 350F, MOTTO_Y = 552F, DOTS_Y = 588F;
    static final float X0 = (float) LeaderboardBlock.SLAB_X0, X1 = (float) LeaderboardBlock.SLAB_X1, Y0 = (float) LeaderboardBlock.SLAB_Y0,
            Y1 = (float) LeaderboardBlock.SLAB_Y1, Z0 = (float) LeaderboardBlock.SLAB_Z0, Z1 = (float) LeaderboardBlock.SLAB_Z1, CH = (float) LeaderboardBlock.CHAMFER;
    private static final int FULL_BRIGHT = 0xF000F0;
    /** 종목이 바뀔 때: 흩어지는 시간 · 타오르는 시간 (틱). */
    static final float OUT_TICKS = 18F, IN_TICKS = 14F;
    private static final int GOLD = 0xECC054, GOLD_SHADOW = 0x281A08;
    /** 점검용: 그린 횟수 · 마지막에 그린 줄 수 · 제목 · 글씨의 투명도. */
    public static long drawnForTest;
    public static int rowsForTest;
    public static String titleForTest = "";
    public static float alphaForTest = 1F;
    /** 점검용: 빛을 셰이더용(반투명 단계)으로 그린 횟수 · 더하기 섞기(eyes)로 그린 횟수 — 셰이더가 켜져 있으면 뒤의 것은 늘지 않아야 한다. */
    public static long shaderGlowForTest, eyesGlowForTest;
    /** 점검용: 종목이 바뀌는 순간을 붙잡아 둔다 ({번호, 투명도, 타오름, 불티}, null 이면 시간대로). */
    public static volatile float[] phaseForTest;

    private final Font font;

    public LeaderboardRenderer(BlockEntityRendererProvider.Context ctx) {
        this.font = ctx.getFont();
    }

    /** 종목 id → 기록 글 (Gold 종목은 「1,234 G」). */
    public static String value(String cat, long v) {
        String n = String.format(java.util.Locale.ROOT, "%,d", v);
        return "earned".equals(cat) || "spent".equals(cat) || "gold".equals(cat) ? n + " G" : n;
    }

    /** 지금 보여 줄 종목 번호와 글씨의 상태: {번호, 투명도, 타오름(0~1), 불티(-1 = 없음, 0~1)}. */
    public static float[] phase(long gameTime, float partial, int seconds, int cats) {
        if (cats <= 0) return new float[]{0F, 1F, 0F, -1F};
        int cyc = Math.max(60, seconds * 20);
        int idx = (int) ((gameTime / cyc) % cats);
        float ph = (gameTime % cyc) + partial;
        float alpha = 1F, flare = 0F, burst = -1F;
        if (cats > 1) {
            if (ph > cyc - OUT_TICKS) {
                float k = Mth.clamp((ph - (cyc - OUT_TICKS)) / OUT_TICKS, 0F, 1F);
                alpha = 1F - k;
                burst = k * 0.6F;
            } else if (ph < IN_TICKS) {
                float k = Mth.clamp(ph / IN_TICKS, 0F, 1F);
                alpha = k;
                flare = 1F - k;
                burst = 0.6F + k * 0.4F;
            }
        }
        return new float[]{idx, alpha, flare, burst};
    }

    @Override
    public void render(LeaderboardBlockEntity be, float partial, PoseStack ps, MultiBufferSource buf, int light, int overlay) {
        Level level = be.getLevel();
        BlockState st = be.getBlockState();
        if (level == null || !(st.getBlock() instanceof LeaderboardBlock)) return;
        Direction facing = st.getValue(LeaderboardBlock.FACING);
        BlockPos pos = be.getBlockPos();
        int lit = LevelRenderer.getLightColor(level, pos.above().relative(facing));
        long gt = level.getGameTime();
        float time = (gt % 240000L) + partial;
        // 셰이더가 켜져 있으면 빛은 반투명 단계로 (바탕이 투명한 그림, 블록 빛 15 · 그 자리의 하늘빛 — 빛은 셰이더가 비춘다)
        boolean sh = ShaderState.on();
        int glowLight = sh ? LightTexture.pack(15, level.getBrightness(LightLayer.SKY, pos.above().relative(facing))) : FULL_BRIGHT;
        ps.pushPose();
        ps.translate(0.5, 0, 0.5);
        ps.mulPose(Axis.YP.rotationDegrees(-facing.toYRot()));
        ps.translate(-0.5, 0, -0.5);

        // ---- 받침 두 단 + 금띠
        float s1 = (float) LeaderboardBlock.STEP1_H, band = (float) LeaderboardBlock.BAND, s2x = (float) LeaderboardBlock.STEP2_X, s2z = (float) LeaderboardBlock.STEP2_Z;
        VertexConsumer bas = buf.getBuffer(RenderType.entityCutoutNoCull(BASALT));
        box(ps, bas, 0F, 0F, 0F, 2F, s1, 1F, lit);
        box(ps, bas, s2x, s1, s2z, 2F - s2x, Y0, 1F - s2z, lit);
        // 금띠는 각 단의 윗변을 두르는 얇은 띠 (윗면은 돌 그대로)
        VertexConsumer gold = buf.getBuffer(RenderType.entityCutoutNoCull(GOLD_TEX));
        float e = 0.004F;
        goldBand(ps, gold, -e, s1 - band, -e, 2F + e, s1, 1F + e, lit);
        goldBand(ps, gold, s2x - e, Y0 - band, s2z - e, 2F - s2x + e, Y0, 1F - s2z + e, lit);
        // 받침 앞면의 갈라진 틈 (위 절반 = 윗단, 아래 절반 = 아랫단)
        VertexConsumer cr = buf.getBuffer(RenderType.entityCutoutNoCull(BASE_CRACKS));
        quad(ps, cr, 0F, 0F, 2F, s1 - band, 1.002F, 0F, 1F, 1F, 0.5F, 255, 255, 255, 255, lit, false);
        quad(ps, cr, s2x, s1, 2F - s2x, Y0 - band, 1F - s2z + 0.002F, 0.065F, 0.5F, 0.935F, 0F, 255, 255, 255, 255, lit, false);

        // ---- 흑요석 판: 옆 · 위 · 깎은 모서리 · 앞 · 뒤
        VertexConsumer obs = buf.getBuffer(RenderType.entityCutoutNoCull(OBSIDIAN));
        Matrix4f m = ps.last().pose();
        Matrix3f n = ps.last().normal();
        float yc = Y1 - CH, d = 0.70710678F;
        v(obs, m, n, X0, Y0, Z0, Z0, -Y0, lit, -1, 0, 0); v(obs, m, n, X0, Y0, Z1, Z1, -Y0, lit, -1, 0, 0); v(obs, m, n, X0, yc, Z1, Z1, -yc, lit, -1, 0, 0); v(obs, m, n, X0, yc, Z0, Z0, -yc, lit, -1, 0, 0);
        v(obs, m, n, X1, Y0, Z1, Z1, -Y0, lit, 1, 0, 0); v(obs, m, n, X1, Y0, Z0, Z0, -Y0, lit, 1, 0, 0); v(obs, m, n, X1, yc, Z0, Z0, -yc, lit, 1, 0, 0); v(obs, m, n, X1, yc, Z1, Z1, -yc, lit, 1, 0, 0);
        v(obs, m, n, X0 + CH, Y1, Z0, X0 + CH, Z0, lit, 0, 1, 0); v(obs, m, n, X0 + CH, Y1, Z1, X0 + CH, Z1, lit, 0, 1, 0); v(obs, m, n, X1 - CH, Y1, Z1, X1 - CH, Z1, lit, 0, 1, 0); v(obs, m, n, X1 - CH, Y1, Z0, X1 - CH, Z0, lit, 0, 1, 0);
        v(obs, m, n, X0, yc, Z0, 0F, Z0, lit, -d, d, 0); v(obs, m, n, X0, yc, Z1, 0F, Z1, lit, -d, d, 0); v(obs, m, n, X0 + CH, Y1, Z1, CH * 1.414F, Z1, lit, -d, d, 0); v(obs, m, n, X0 + CH, Y1, Z0, CH * 1.414F, Z0, lit, -d, d, 0);
        v(obs, m, n, X1, yc, Z1, 0F, Z1, lit, d, d, 0); v(obs, m, n, X1, yc, Z0, 0F, Z0, lit, d, d, 0); v(obs, m, n, X1 - CH, Y1, Z0, CH * 1.414F, Z0, lit, d, d, 0); v(obs, m, n, X1 - CH, Y1, Z1, CH * 1.414F, Z1, lit, d, d, 0);
        quad(ps, buf.getBuffer(RenderType.entityCutoutNoCull(FACE)), X0, Y0, X1, Y1, Z1, 0F, 1F, 1F, 0F, 255, 255, 255, 255, lit, false);
        quad(ps, buf.getBuffer(RenderType.entityCutoutNoCull(BACK)), X0, Y0, X1, Y1, Z0, 1F, 1F, 0F, 0F, 255, 255, 255, 255, lit, true);

        // ---- 종목 · 글씨
        List<LeaderboardBlockEntity.Cat> cats = be.cats;
        float[] forced = phaseForTest;
        float[] ph = forced != null && forced.length == 4 ? forced : phase(gt, partial, be.seconds, cats.size());
        int idx = (int) ph[0];
        float alpha = ph[1], flare = ph[2], burst = ph[3];
        int rows = 0;
        String title = "";
        if (!cats.isEmpty()) {
            LeaderboardBlockEntity.Cat cat = cats.get(Math.min(idx, cats.size() - 1));
            title = I18n.get("rtshop.board.title", I18n.get("rtshop.rank.cat." + cat.id));
            text(ps, buf, title, FW / 2F, TITLE_Y, 30F, 0, FW - 100F, GOLD, 0, GOLD_SHADOW, 0.25F + 0.75F * alpha, 0F);
            for (int i = 0; i < 5; i++) {
                boolean first = i == 0;
                float y = ROW0 + ROW_STEP * i;
                int core = first ? 0xFFF6D6 : 0xFFC880, rim = first ? 0xFFB040 : 0xEC6822;
                if (i < cat.rows.size()) {
                    LeaderboardBlockEntity.Row r = cat.rows.get(i);
                    String val = value(cat.id, r.value);
                    float vs = first ? 26F : 23F;
                    float vw = width(val, vs);
                    text(ps, buf, val, VALUE_X, y, vs, 1, 160F, core, rim, 0x060408, alpha, flare);
                    text(ps, buf, r.name, NAME_X, y, first ? 33F : 27F, -1, Math.max(60F, VALUE_X - Math.min(vw, 160F) - NAME_X - 12F), core, rim, 0x060408, alpha, flare);
                    rows++;
                } else {
                    text(ps, buf, "—", NAME_X, y, 22F, -1, 60F, 0x8A6A3A, 0, 0x060408, 0.8F * alpha, 0F);
                }
            }
            // 종목 점: 지금 종목에 불씨
            int nc = cats.size();
            float dotPx = 12F;
            VertexConsumer dots = buf.getBuffer(RenderType.entityCutoutNoCull(DOT));
            for (int j = 0; j < nc; j++) {
                float cx = px(FW / 2F + (j - (nc - 1) / 2F) * 19F), cy = py(DOTS_Y), h = dotPx / 2F / FW * (X1 - X0);
                quad(ps, dots, cx - h, cy - h, cx + h, cy + h, Z1 + 0.002F, 0F, 1F, 1F, 0F, 255, 255, 255, 255, lit, false);
            }
            VertexConsumer sp = buf.getBuffer(glowType(sh, SPARK, SPARK_SH));
            float cx = px(FW / 2F + (idx - (nc - 1) / 2F) * 19F), cy = py(DOTS_Y), h = 8F / FW * (X1 - X0);
            int g = Mth.clamp(Math.round(255F * (0.35F + 0.65F * alpha)), 0, 255);
            glow(ps, sp, cx - h, cy - h, cx + h, cy + h, Z1 + 0.006F, 0F, 1F, 1F, 0F, g, glowLight, false, sh);
        }
        text(ps, buf, I18n.get("rtshop.board.motto"), FW / 2F, MOTTO_Y, 20F, 0, 170F, GOLD, 0, GOLD_SHADOW, 1F, 0F);

        // ---- 빛: 틈의 불씨와 보석 (4초에 한 번 숨 쉬듯), 받침의 틈
        float breath = 0.62F + 0.38F * Mth.sin(time * (Mth.TWO_PI / 80F));
        int bc = Mth.clamp(Math.round(255F * breath), 0, 255);
        glow(ps, buf.getBuffer(glowType(sh, FACE_GLOW, FACE_GLOW_SH)), X0, Y0, X1, Y1, Z1 + 0.003F, 0F, 1F, 1F, 0F, bc, glowLight, false, sh);
        glow(ps, buf.getBuffer(glowType(sh, BACK_GLOW, BACK_GLOW_SH)), X0, Y0, X1, Y1, Z0 - 0.003F, 1F, 1F, 0F, 0F, bc, glowLight, true, sh);
        VertexConsumer bg = buf.getBuffer(glowType(sh, BASE_GLOW, BASE_GLOW_SH));
        glow(ps, bg, 0F, 0F, 2F, s1 - band, 1.004F, 0F, 1F, 1F, 0.5F, bc, glowLight, false, sh);
        glow(ps, bg, s2x, s1, 2F - s2x, Y0 - band, 1F - s2z + 0.004F, 0.065F, 0.5F, 0.935F, 0F, bc, glowLight, false, sh);

        // ---- 불티: 둘레에서 천천히 떠오르는 것 + 종목이 바뀔 때 이름에서 흩어지는 것
        VertexConsumer sparks = buf.getBuffer(glowType(sh, SPARK, SPARK_SH));
        for (int j = 0; j < 14; j++) {
            float h1 = hash(j * 31 + 7), h2 = hash(j * 57 + 13), h3 = hash(j * 91 + 29);
            float period = 70F + 90F * h1;
            float t = ((time + h2 * 400F) % period) / period;
            float x = X0 - 0.14F + h3 * (X1 - X0 + 0.28F) + Mth.sin(time * 0.045F + j * 1.7F) * 0.035F;
            float y = Y0 + 0.1F + t * (Y1 - Y0 + 0.25F) * (0.45F + 0.55F * h1);
            float size = (0.016F + 0.018F * h2) * (1F - 0.5F * t);
            int c = Mth.clamp(Math.round(255F * Mth.sin(t * Mth.PI) * (0.55F + 0.45F * breath)), 0, 255);
            boolean back = (j & 1) == 1;
            float z = back ? Z0 - 0.05F - 0.06F * h3 : Z1 + 0.05F + 0.06F * h3;
            if (c > 4) {
                glow(ps, sparks, x - size, y - size, x + size, y + size, z, 0F, 1F, 1F, 0F, c, glowLight, false, sh);
                glow(ps, sparks, x - size, y - size, x + size, y + size, z, 0F, 1F, 1F, 0F, c, glowLight, true, sh);
            }
        }
        if (burst >= 0F && !cats.isEmpty()) {
            for (int j = 0; j < 46; j++) {
                float h1 = hash(j * 17 + 3), h2 = hash(j * 43 + 11), h3 = hash(j * 71 + 5);
                float sx = NAME_X - 10F + h1 * (VALUE_X - NAME_X + 10F), sy = ROW0 - 18F + h2 * (ROW_STEP * 4F + 36F);
                float b = Mth.clamp(burst * (0.7F + 0.6F * h3), 0F, 1F);
                float x = px(sx + (h3 - 0.5F) * 70F * b), y = py(sy - b * (30F + 90F * h1));
                float size = (2.2F + 3.4F * h2) / FW * (X1 - X0) * (1F - 0.6F * b);
                int c = Mth.clamp(Math.round(255F * Mth.sin(Mth.clamp(b * 1.15F, 0F, 1F) * Mth.PI)), 0, 255);
                if (c > 4) glow(ps, sparks, x - size, y - size, x + size, y + size, Z1 + 0.02F + 0.02F * h3, 0F, 1F, 1F, 0F, c, glowLight, false, sh);
            }
        }
        ps.popPose();
        if (sh) shaderGlowForTest++;
        else eyesGlowForTest++;
        drawnForTest++;
        rowsForTest = rows;
        titleForTest = title;
        alphaForTest = alpha;
    }

    private static float hash(int i) {
        int x = i * 0x9E3779B9;
        x ^= x >>> 15;
        x *= 0x85EBCA6B;
        x ^= x >>> 13;
        return (x & 0xFFFF) / 65535F;
    }

    /** 앞면 그림의 픽셀 → 비석의 자리. */
    private static float px(float x) {
        return X0 + x / FW * (X1 - X0);
    }

    private static float py(float y) {
        return Y1 - y / FH * (Y1 - Y0);
    }

    private static final float FONT_EM = 9.4F;

    private Component styled(String s) {
        return RaidText.c(s, RaidText.SERIF);
    }

    /** 글씨 크기 size(그림의 픽셀)로 썼을 때의 너비 (그림의 픽셀). */
    private float width(String s, float size) {
        return font.width(styled(s)) * size / FONT_EM;
    }

    /**
     * 비석 앞면의 글씨. x · y = 그림의 픽셀 (y 는 글줄의 가운데), size = 글씨 크기, align = -1 왼쪽 · 0 가운데 · 1 오른쪽, maxW 를 넘으면 줄여 쓴다.
     * rim 이 0 이 아니면 타오르는 글씨 (어두운 홈 → 주황 테 → 밝은 속), 0 이면 금박 새김 (그림자 → 금).
     */
    private void text(PoseStack ps, MultiBufferSource buf, String s, float x, float y, float size, int align, float maxW, int core, int rim, int shadow, float alpha, float flare) {
        int a = Mth.clamp(Math.round(alpha * 255F), 0, 255);
        if (a < 8 || s == null || s.isEmpty()) return;
        Component c = styled(s);
        float w = font.width(c);
        float scalePx = size / FONT_EM;
        if (w * scalePx > maxW && w > 0) scalePx = maxW / w;
        float sc = scalePx / FW * (X1 - X0);
        float left = align < 0 ? 0F : align == 0 ? -w / 2F : -w;
        ps.pushPose();
        ps.translate(px(x), py(y), Z1 + 0.006F);
        ps.scale(sc, -sc, sc);
        float top = -4.6F, step = 0.004F / sc;
        int af = a << 24;
        draw(ps, buf, c, left + 0.7F, top + 0.7F, af | shadow, 0F);
        if (rim != 0) {
            float o = 0.42F + 0.55F * flare;
            int ra = Mth.clamp(Math.round(a * 0.85F), 8, 255) << 24;
            draw(ps, buf, c, left - o, top, ra | rim, step);
            draw(ps, buf, c, left + o, top, ra | rim, step);
            draw(ps, buf, c, left, top - o, ra | rim, step);
            draw(ps, buf, c, left, top + o, ra | rim, step);
            draw(ps, buf, c, left, top, af | (flare > 0.05F ? mix(core, 0xFFFFFF, flare) : core), step * 2F);
        } else {
            draw(ps, buf, c, left, top, af | core, step);
        }
        ps.popPose();
    }

    private void draw(PoseStack ps, MultiBufferSource buf, Component c, float x, float y, int argb, float z) {
        ps.pushPose();
        ps.translate(0F, 0F, z);
        font.drawInBatch(c, x, y, argb, false, ps.last().pose(), buf, Font.DisplayMode.NORMAL, 0, FULL_BRIGHT);
        ps.popPose();
    }

    private static int mix(int a, int b, float t) {
        int r = Math.round(Mth.lerp(t, a >> 16 & 255, b >> 16 & 255)), g = Math.round(Mth.lerp(t, a >> 8 & 255, b >> 8 & 255)), bl = Math.round(Mth.lerp(t, a & 255, b & 255));
        return r << 16 | g << 8 | bl;
    }

    private static void v(VertexConsumer vc, Matrix4f m, Matrix3f n, float x, float y, float z, float u, float tv, int light, float nx, float ny, float nz) {
        vc.vertex(m, x, y, z).color(255, 255, 255, 255).uv(u, tv).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(n, nx, ny, nz).endVertex();
    }

    /** 돌 상자 (무늬는 칸마다 한 번씩 되풀이). 바닥면은 그리지 않는다. */
    private static void box(PoseStack ps, VertexConsumer vc, float x0, float y0, float z0, float x1, float y1, float z1, int light) {
        Matrix4f m = ps.last().pose();
        Matrix3f n = ps.last().normal();
        v(vc, m, n, x0, y0, z1, x0, -y0, light, 0, 0, 1); v(vc, m, n, x1, y0, z1, x1, -y0, light, 0, 0, 1); v(vc, m, n, x1, y1, z1, x1, -y1, light, 0, 0, 1); v(vc, m, n, x0, y1, z1, x0, -y1, light, 0, 0, 1);
        v(vc, m, n, x1, y0, z0, x1, -y0, light, 0, 0, -1); v(vc, m, n, x0, y0, z0, x0, -y0, light, 0, 0, -1); v(vc, m, n, x0, y1, z0, x0, -y1, light, 0, 0, -1); v(vc, m, n, x1, y1, z0, x1, -y1, light, 0, 0, -1);
        v(vc, m, n, x0, y0, z0, z0, -y0, light, -1, 0, 0); v(vc, m, n, x0, y0, z1, z1, -y0, light, -1, 0, 0); v(vc, m, n, x0, y1, z1, z1, -y1, light, -1, 0, 0); v(vc, m, n, x0, y1, z0, z0, -y1, light, -1, 0, 0);
        v(vc, m, n, x1, y0, z1, z1, -y0, light, 1, 0, 0); v(vc, m, n, x1, y0, z0, z0, -y0, light, 1, 0, 0); v(vc, m, n, x1, y1, z0, z0, -y1, light, 1, 0, 0); v(vc, m, n, x1, y1, z1, z1, -y1, light, 1, 0, 0);
        v(vc, m, n, x0, y1, z1, x0, z1, light, 0, 1, 0); v(vc, m, n, x1, y1, z1, x1, z1, light, 0, 1, 0); v(vc, m, n, x1, y1, z0, x1, z0, light, 0, 1, 0); v(vc, m, n, x0, y1, z0, x0, z0, light, 0, 1, 0);
    }

    /** 금띠: 네 옆면만 (그림의 위 = 밝음 → 아래 = 짙음). 윗면 · 아랫면은 없다. */
    private static void goldBand(PoseStack ps, VertexConsumer vc, float x0, float y0, float z0, float x1, float y1, float z1, int light) {
        Matrix4f m = ps.last().pose();
        Matrix3f n = ps.last().normal();
        v(vc, m, n, x0, y0, z1, 0, 1, light, 0, 0, 1); v(vc, m, n, x1, y0, z1, 1, 1, light, 0, 0, 1); v(vc, m, n, x1, y1, z1, 1, 0, light, 0, 0, 1); v(vc, m, n, x0, y1, z1, 0, 0, light, 0, 0, 1);
        v(vc, m, n, x1, y0, z0, 0, 1, light, 0, 0, -1); v(vc, m, n, x0, y0, z0, 1, 1, light, 0, 0, -1); v(vc, m, n, x0, y1, z0, 1, 0, light, 0, 0, -1); v(vc, m, n, x1, y1, z0, 0, 0, light, 0, 0, -1);
        v(vc, m, n, x0, y0, z0, 0, 1, light, -1, 0, 0); v(vc, m, n, x0, y0, z1, 1, 1, light, -1, 0, 0); v(vc, m, n, x0, y1, z1, 1, 0, light, -1, 0, 0); v(vc, m, n, x0, y1, z0, 0, 0, light, -1, 0, 0);
        v(vc, m, n, x1, y0, z1, 0, 1, light, 1, 0, 0); v(vc, m, n, x1, y0, z0, 1, 1, light, 1, 0, 0); v(vc, m, n, x1, y1, z0, 1, 0, light, 1, 0, 0); v(vc, m, n, x1, y1, z1, 0, 0, light, 1, 0, 0);
    }

    /** z 평면의 네모 한 장 (back = 뒤쪽을 보는 면). (u0, v0) = 왼쪽 아래, (u1, v1) = 오른쪽 위. */
    private static void quad(PoseStack ps, VertexConsumer vc, float x0, float y0, float x1, float y1, float z, float u0, float v0, float u1, float v1,
                             int r, int g, int b, int a, int light, boolean back) {
        Matrix4f m = ps.last().pose();
        Matrix3f n = ps.last().normal();
        float nz = back ? -1F : 1F;
        float[][] p = {{x0, y0, u0, v0}, {x1, y0, u1, v0}, {x1, y1, u1, v1}, {x0, y1, u0, v1}};
        for (int i = 0; i < 4; i++) {
            float[] q = p[back ? 3 - i : i];
            vc.vertex(m, q[0], q[1], z).color(r, g, b, a).uv(q[2], q[3]).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(n, 0F, 0F, nz).endVertex();
        }
    }

    /** 빛을 그리는 방식: 셰이더가 없으면 더하기 섞기(eyes, 검은 바탕 그림), 있으면 반투명 단계(text, 바탕이 투명한 그림). */
    private static RenderType glowType(boolean shader, ResourceLocation additive, ResourceLocation keyed) {
        return shader ? RenderType.text(keyed) : RenderType.eyes(additive);
    }

    /**
     * 빛 한 장 (밝기 c = 0~255). 셰이더용은 글씨와 같은 꼭짓점 꼴(자리 · 색 · 그림 자리 · 빛)이고, 투명도는 그림의 것을 그대로 두고 밝기만 빛깔로 낮춘다
     * (셰이더는 투명도 0.1 아래를 버리고, 빛을 선형으로 셈하므로 밝기는 감마를 풀어 넣는다).
     */
    private static void glow(PoseStack ps, VertexConsumer vc, float x0, float y0, float x1, float y1, float z, float u0, float v0, float u1, float v1,
                             int c, int light, boolean back, boolean shader) {
        if (!shader) {
            quad(ps, vc, x0, y0, x1, y1, z, u0, v0, u1, v1, c, c, c, 255, FULL_BRIGHT, back);
            return;
        }
        int t = Mth.clamp(Math.round(255F * (float) Math.pow(Mth.clamp(c / 255F, 0F, 1F), 1.0 / 2.2)), 0, 255);
        Matrix4f m = ps.last().pose();
        float[][] p = {{x0, y0, u0, v0}, {x1, y0, u1, v0}, {x1, y1, u1, v1}, {x0, y1, u0, v1}};
        for (int i = 0; i < 4; i++) {
            float[] q = p[back ? 3 - i : i];
            vc.vertex(m, q[0], q[1], z).color(t, t, t, 255).uv(q[2], q[3]).uv2(light).endVertex();
        }
    }

    @Override
    public boolean shouldRenderOffScreen(LeaderboardBlockEntity be) {
        return true;
    }

    @Override
    public int getViewDistance() {
        return 96;
    }
}
