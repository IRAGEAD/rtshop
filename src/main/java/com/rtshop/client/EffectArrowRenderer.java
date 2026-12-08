package com.rtshop.client;

import com.rtshop.arrow.ArrowKind;
import com.rtshop.arrow.EffectArrow;
import net.minecraft.client.renderer.entity.ArrowRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;

/** 4.0.0 날아가는 효과 화살: 바닐라 화살 모양에 종류마다 그림 (textures/entity/arrow/<종류>.png, tools/gen_arrow_tex.py). */
public class EffectArrowRenderer extends ArrowRenderer<EffectArrow> {
    private static final ResourceLocation[] TEX = new ResourceLocation[ArrowKind.values().length];

    static {
        for (ArrowKind k : ArrowKind.values()) {
            TEX[k.ordinal()] = new ResourceLocation(com.rtshop.RtShop.MODID, "textures/entity/arrow/" + k.id + ".png");
        }
    }

    public EffectArrowRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
    }

    @Override
    public ResourceLocation getTextureLocation(EffectArrow e) {
        return TEX[e.kind().ordinal()];
    }
}
