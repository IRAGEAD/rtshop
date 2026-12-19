/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  com.mojang.blaze3d.vertex.PoseStack
 *  com.mojang.blaze3d.vertex.VertexConsumer
 *  com.mojang.math.Axis
 *  net.minecraft.client.model.BookModel
 *  net.minecraft.client.model.geom.ModelLayers
 *  net.minecraft.client.renderer.MultiBufferSource
 *  net.minecraft.client.renderer.RenderType
 *  net.minecraft.client.renderer.blockentity.BlockEntityRenderer
 *  net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider$Context
 *  net.minecraft.client.resources.model.Material
 *  net.minecraft.resources.ResourceLocation
 *  net.minecraft.util.Mth
 *  net.minecraft.world.inventory.InventoryMenu
 */
package net.spell_engine.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.model.BookModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.resources.model.Material;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.inventory.InventoryMenu;
import net.spell_engine.spellbinding.SpellBindingBlockEntity;

public class SpellBindingBlockEntityRenderer
implements BlockEntityRenderer<SpellBindingBlockEntity> {
    public static final Material BOOK_TEXTURE = new Material(InventoryMenu.f_39692_, new ResourceLocation("spell_engine", "entity/spell_binding_book"));
    private final BookModel book;

    public SpellBindingBlockEntityRenderer(BlockEntityRendererProvider.Context ctx) {
        this.book = new BookModel(ctx.m_173582_(ModelLayers.f_171271_));
    }

    public void render(SpellBindingBlockEntity blockEntity, float f, PoseStack matrixStack, MultiBufferSource vertexConsumerProvider, int i, int j) {
        float h;
        matrixStack.m_85836_();
        matrixStack.m_85837_(0.5, 0.75, 0.5);
        float g = (float)blockEntity.ticks + f;
        matrixStack.m_252880_(0.0f, 0.1f + Mth.m_14031_((float)(g * 0.1f)) * 0.01f, 0.0f);
        for (h = blockEntity.bookRotation - blockEntity.lastBookRotation; h >= (float)Math.PI; h -= (float)Math.PI * 2) {
        }
        while (h < (float)(-Math.PI)) {
            h += (float)Math.PI * 2;
        }
        float k = blockEntity.lastBookRotation + h * f;
        matrixStack.m_252781_(Axis.f_252436_.m_252961_(-k));
        matrixStack.m_252781_(Axis.f_252403_.m_252977_(80.0f));
        float l = Mth.m_14179_((float)f, (float)blockEntity.pageAngle, (float)blockEntity.nextPageAngle);
        float m = Mth.m_14187_((float)(l + 0.25f)) * 1.6f - 0.3f;
        float n = Mth.m_14187_((float)(l + 0.75f)) * 1.6f - 0.3f;
        float o = Mth.m_14179_((float)f, (float)blockEntity.pageTurningSpeed, (float)blockEntity.nextPageTurningSpeed);
        this.book.m_102292_(g, Mth.m_14036_((float)m, (float)0.0f, (float)1.0f), Mth.m_14036_((float)n, (float)0.0f, (float)1.0f), o);
        VertexConsumer vertexConsumer = BOOK_TEXTURE.m_119194_(vertexConsumerProvider, RenderType::m_110446_);
        this.book.m_102316_(matrixStack, vertexConsumer, i, j, 1.0f, 1.0f, 1.0f, 1.0f);
        matrixStack.m_85849_();
    }
}

