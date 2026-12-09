package com.rtshop.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.rtshop.RtShop;
import com.rtshop.arrow.ArrowKind;
import com.rtshop.arrow.EffectArrowItem;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.ItemOverrides;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ModelEvent;
import net.minecraftforge.client.model.BakedModelWrapper;
import net.minecraftforge.client.model.data.ModelData;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/**
 * 4.4.0 활을 당길 때 · 쇠뇌에 걸었을 때 그 화살의 그림 (사용자 12-09 16:08 「장전할 때 … 제대로 표시」).
 * 바닐라 활 · 쇠뇌 모델은 그대로 두고 (다른 모드 · 리소스 팩과 다투지 않게 JSON 을 덮어쓰지 않음), 구워진 모델을 감싸 그 화살의 「덧그림」 을 얹는다:
 * 당기는 세 단계 (바닐라와 같은 셈 — 0.65 · 0.9) 마다 item/arrow_overlay/bow_<단계>_<종류>, 걸어 둔 쇠뇌는 crossbow_<종류>.
 * 덧그림은 바닐라 그림에서 화살이 그려진 칸에만 그 화살의 색을 칠한 것 (tools/gen_arrow_tex440.py — 바닐라 그림 자체는 넣지 않음).
 * 어떤 화살인지: 나는 가방에서 (바퀴로 고른 것 먼저), 남은 서버가 알려 준 것 (StuckArrows DRAW), 쇠뇌는 걸린 화살 (아이템에 적혀 있어 누구나 앎).
 */
@Mod.EventBusSubscriber(modid = RtShop.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class BowArrowModels {
    private BowArrowModels() {
    }

    static final String[] BOW = {"bow_0", "bow_1", "bow_2"};

    static ResourceLocation overlay(String what, ArrowKind k) {
        return new ResourceLocation(RtShop.MODID, "item/arrow_overlay/" + what + "_" + k.id);
    }

    @SubscribeEvent
    public static void registerAdditional(ModelEvent.RegisterAdditional event) {
        try {
            for (ArrowKind k : ArrowKind.values()) {
                for (String w : BOW) event.register(overlay(w, k));
                event.register(overlay("crossbow", k));
            }
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("BowArrowModels.registerAdditional", rtshop$t);
        }
    }

    @SubscribeEvent
    public static void modify(ModelEvent.ModifyBakingResult event) {
        try {
            modify$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("BowArrowModels.modify", rtshop$t);
        }
    }

    private static void modify$safe(ModelEvent.ModifyBakingResult event) {
        Map<ResourceLocation, BakedModel> models = event.getModels();
        Map<String, BakedModel> overlays = new HashMap<>();
        for (ArrowKind k : ArrowKind.values()) {
            for (String w : BOW) put(overlays, models, w, k);
            put(overlays, models, "crossbow", k);
        }
        wrap(models, new ModelResourceLocation(new ResourceLocation("minecraft", "bow"), "inventory"), true, overlays);
        wrap(models, new ModelResourceLocation(new ResourceLocation("minecraft", "crossbow"), "inventory"), false, overlays);
        wrappedForTest = overlays.size();
    }

    private static void put(Map<String, BakedModel> overlays, Map<ResourceLocation, BakedModel> models, String w, ArrowKind k) {
        BakedModel m = models.get(overlay(w, k));
        if (m != null) overlays.put(w + "_" + k.id, m);
    }

    private static void wrap(Map<ResourceLocation, BakedModel> models, ModelResourceLocation key, boolean bow, Map<String, BakedModel> overlays) {
        BakedModel base = models.get(key);
        if (base == null || base instanceof Wrapped) return;
        models.put(key, new Wrapped(base, bow, overlays));
    }

    /** 시험용: 덧그림 모델 수 (스물 × 넷 = 80 이어야 함). */
    public static volatile int wrappedForTest;

    /** 시험용: 이 아이템 · 들고 있는 것이면 덧그림이 얹힌 모델인가. */
    public static boolean overlaidForTest(BakedModel resolved) {
        return resolved instanceof Composite;
    }

    // ------------------------------------------------------------------

    static final class Wrapped extends BakedModelWrapper<BakedModel> {
        private final Overrides overrides;

        Wrapped(BakedModel base, boolean bow, Map<String, BakedModel> overlays) {
            super(base);
            overrides = new Overrides(base.getOverrides(), bow, overlays);
        }

        @Override
        public ItemOverrides getOverrides() {
            return overrides;
        }
    }

    static final class Overrides extends ItemOverrides {
        private final ItemOverrides base;
        private final boolean bow;
        private final Map<String, BakedModel> overlays;
        private final Map<BakedModel, Map<BakedModel, Composite>> cache = new IdentityHashMap<>();

        Overrides(ItemOverrides base, boolean bow, Map<String, BakedModel> overlays) {
            super();
            this.base = base;
            this.bow = bow;
            this.overlays = overlays;
        }

        @Nullable
        @Override
        public BakedModel resolve(BakedModel model, ItemStack stack, @Nullable ClientLevel level, @Nullable LivingEntity entity, int seed) {
            BakedModel r = base.resolve(model, stack, level, entity, seed);
            if (r == null) return null;
            try {
                String key = key(stack, entity);
                if (key == null) return r;
                BakedModel over = overlays.get(key);
                if (over == null) return r;
                synchronized (cache) {
                    return cache.computeIfAbsent(r, k -> new IdentityHashMap<>()).computeIfAbsent(over, o -> new Composite(r, o));
                }
            } catch (Throwable t) {
                return r;
            }
        }

        private String key(ItemStack stack, @Nullable LivingEntity entity) {
            if (bow) {
                if (entity == null || !entity.isUsingItem() || entity.getUseItem() != stack) return null;
                ArrowKind k = ArrowLooks.drawing(entity, stack);
                if (k == null) return null;
                float pull = (stack.getUseDuration() - entity.getUseItemRemainingTicks()) / 20.0F;
                return (pull >= 0.9F ? "bow_2" : pull >= 0.65F ? "bow_1" : "bow_0") + "_" + k.id;
            }
            CompoundTag tag = stack.getTag();
            if (tag == null || !tag.getBoolean("Charged")) return null;
            ListTag list = tag.getList("ChargedProjectiles", 10);
            if (list.isEmpty()) return null;
            ItemStack ammo = ItemStack.of(list.getCompound(0));
            return ammo.getItem() instanceof EffectArrowItem ei ? "crossbow_" + ei.kind.id : null;
        }
    }

    /** 바닐라 (당기는 단계의) 모델 + 덧그림: 덧그림의 면을 뒤에 붙여 같은 깊이에서 위로 그려지게 (바닐라 여러 겹 아이템과 같은 방식). */
    static final class Composite extends BakedModelWrapper<BakedModel> {
        private final BakedModel overlay;

        Composite(BakedModel base, BakedModel overlay) {
            super(base);
            this.overlay = overlay;
        }

        @Override
        public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource rand) {
            return join(originalModel.getQuads(state, side, rand), overlay.getQuads(state, side, rand));
        }

        @Override
        public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource rand, ModelData data, @Nullable RenderType type) {
            return join(originalModel.getQuads(state, side, rand, data, type), overlay.getQuads(state, side, rand, data, type));
        }

        private static List<BakedQuad> join(List<BakedQuad> a, List<BakedQuad> b) {
            if (b.isEmpty()) return a;
            List<BakedQuad> out = new ArrayList<>(a.size() + b.size());
            out.addAll(a);
            out.addAll(b);
            return out;
        }

        @Override
        public List<BakedModel> getRenderPasses(ItemStack stack, boolean fabulous) {
            return List.of(this);
        }

        @Override
        public BakedModel applyTransform(ItemDisplayContext ctx, PoseStack pose, boolean leftHand) {
            originalModel.applyTransform(ctx, pose, leftHand);
            return this;
        }

        @Override
        public ItemOverrides getOverrides() {
            return ItemOverrides.EMPTY;
        }
    }
}
