package com.rtshop.client;

import com.rtshop.arrow.FirstFlameArrow;
import net.minecraft.client.renderer.entity.ArrowRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;

/** 4.0.0 날아가는 최초의 불꽃: 흰 금빛 화살 그림을 늘 밝게 (밤 · 동굴에서도 빛나 보이게). 꼬리 불티는 엔티티가 그린다. */
public class FirstFlameRenderer extends ArrowRenderer<FirstFlameArrow> {
    private static final ResourceLocation TEX = new ResourceLocation(com.rtshop.RtShop.MODID, "textures/entity/arrow/first_flame.png");

    public FirstFlameRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
    }

    @Override
    public ResourceLocation getTextureLocation(FirstFlameArrow e) {
        return TEX;
    }

    @Override
    protected int getBlockLightLevel(FirstFlameArrow e, BlockPos pos) {
        return 15;
    }
}
