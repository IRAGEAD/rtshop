package com.rtshop.client;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.util.IdentityHashMap;
import java.util.Map;

/**
 * 4.10.8 (사용자 12-18 19:56 「모드 갑옷의 텍스처가 깨져서 보라색/검은색 사각형으로 보이는 문제를 해결해줘.」):
 * RPG Series (Paladins · Wizards · Archers · Rogues · Armory) 의 갑옷은 Armor Model API (armor_model_api) 가 제 3D 모형으로 그린다 — 바닐라의 갑옷 그리기를
 * 가로채서 그리므로, 플레이어를 제 뼈대로 다시 그리는 Epic Fight 는 그 모형을 모른다. Epic Fight 는 바닐라 모양의 갑옷에
 * `<모드>:textures/models/armor/<재료>_layer_1.png` 를 입히려 하는데 그런 그림은 없어서 (클라이언트 로그: paladins:textures/models/armor/netherite_prior_robe_layer_1.png)
 * 전투 모드에서 보라/검정 사각형이 된다.
 * <p>
 * Epic Fight 는 Forge 의 갑옷 갈고리 (ForgeHooksClient.getArmorModel · getArmorTexture) 로 모형과 그림을 묻고, 바닐라 것이 아닌 HumanoidModel 을 받으면 그 상자들을
 * 제 뼈대에 맞는 모형으로 구워 쓴다. Armor Model API 의 모형 (GeoArmorModel) 은 HumanoidModel 이므로, 그 갈고리의 답으로 이 갑옷의 3D 모형과 제 그림을 돌려준다
 * (mixin/GeoArmorHooksMixin). 바닐라 쪽은 Armor Model API 가 먼저 가로채므로 달라지지 않는다. 모드가 없으면 아무것도 하지 않는다 (리플렉션).
 */
public final class GeoArmorBridge {
    private GeoArmorBridge() {
    }

    private static boolean tried, ok;
    private static Method rendererOf, configOf, textureOf, modelIdOf, templateOf, generationOf, applySlot;
    private static Constructor<?> modelNew;

    private static final Object NONE = new Object();
    /** 아이템 → 이 조각만 보이게 한 모형 (HumanoidModel) 또는 NONE. */
    private static final Map<Item, Object> MODELS = new IdentityHashMap<>();
    private static final Map<Item, Object> TEXTURES = new IdentityHashMap<>();
    private static int seenGeneration = Integer.MIN_VALUE;
    private static long negativeUntil;

    /** 점검용: 갈고리에 모형 · 그림을 돌려준 횟수. */
    public static volatile int modelsGiven, texturesGiven;

    private static boolean init() {
        if (tried) return ok;
        tried = true;
        try {
            Class<?> renderers = Class.forName("net.rpg_foundation.armor_api.client.ArmorRenderers");
            Class<?> renderer = Class.forName("net.rpg_foundation.armor_api.client.GeoArmorRenderer");
            Class<?> config = Class.forName("net.rpg_foundation.armor_api.client.GeoArmorRenderer$Config");
            Class<?> cache = Class.forName("net.rpg_foundation.armor_api.client.GeoModelCache");
            Class<?> model = Class.forName("net.rpg_foundation.armor_api.client.model.GeoArmorModel");
            rendererOf = renderers.getMethod("get", Item.class);
            configOf = renderer.getMethod("config");
            textureOf = config.getMethod("texture");
            modelIdOf = config.getMethod("modelId");
            templateOf = cache.getMethod("get", ResourceLocation.class);
            generationOf = cache.getMethod("generation");
            modelNew = model.getConstructor(net.minecraft.client.model.geom.ModelPart.class);
            applySlot = model.getMethod("applySlotVisibility", EquipmentSlot.class);
            ok = HumanoidModel.class.isAssignableFrom(model);
        } catch (Throwable t) {
            ok = false;   // Armor Model API 가 없거나 달라졌다: Epic Fight 의 원래 동작 그대로
        }
        return ok;
    }

    /** 자원을 다시 읽었으면 (모형이 새로 구워짐) 버리고, 「아님」 으로 적어 둔 것은 5초마다 다시 본다 (늦게 등록되는 갑옷). */
    private static void refresh() throws Exception {
        int gen = (Integer) generationOf.invoke(null);
        long now = System.nanoTime();
        if (gen != seenGeneration) {
            seenGeneration = gen;
            MODELS.clear();
            TEXTURES.clear();
        } else if (now > negativeUntil) {
            MODELS.values().removeIf(v -> v == NONE);
            TEXTURES.values().removeIf(v -> v == NONE);
        }
        if (now > negativeUntil) negativeUntil = now + 5_000_000_000L;
    }

    /** 이 갑옷이 Armor Model API 의 것이면 그 3D 모형 (이 조각의 부위만 보이게 한 것), 아니면 null. 그리는 스레드에서만. */
    public static HumanoidModel<?> model(ItemStack stack, EquipmentSlot slot) {
        if (stack == null || stack.isEmpty() || !init()) return null;
        try {
            refresh();
            Item item = stack.getItem();
            Object m = MODELS.get(item);
            if (m == null) {
                m = build(item, slot);
                MODELS.put(item, m == null ? NONE : m);
            }
            if (m == null || m == NONE) return null;
            modelsGiven++;
            return (HumanoidModel<?>) m;
        } catch (Throwable t) {
            return null;
        }
    }

    private static Object build(Item item, EquipmentSlot slot) throws Exception {
        Object renderer = rendererOf.invoke(null, item);
        if (renderer == null) return null;
        Object template = templateOf.invoke(null, modelIdOf.invoke(configOf.invoke(renderer)));
        if (!(template instanceof LayerDefinition def)) return null;
        // Armor Model API 가 쓰는 모형과 따로 하나 굽는다 — 그쪽 것은 그릴 때마다 자세와 보이는 부위가 바뀐다
        Object model = modelNew.newInstance(def.bakeRoot());
        EquipmentSlot own = item instanceof ArmorItem a ? a.getEquipmentSlot() : slot;
        applySlot.invoke(model, own);
        return model;
    }

    /** 이 갑옷이 Armor Model API 의 것이면 그 모형에 입히는 그림의 자리 (예: paladins:textures/armor/netherite_prior_robe.png), 아니면 null. */
    public static String texture(ItemStack stack) {
        if (stack == null || stack.isEmpty() || !init()) return null;
        try {
            refresh();
            Item item = stack.getItem();
            Object t = TEXTURES.get(item);
            if (t == null) {
                Object renderer = rendererOf.invoke(null, item);
                Object tex = renderer == null ? null : textureOf.invoke(configOf.invoke(renderer));
                t = tex == null ? NONE : tex.toString();
                TEXTURES.put(item, t);
            }
            if (t == NONE) return null;
            texturesGiven++;
            return (String) t;
        } catch (Throwable e) {
            return null;
        }
    }
}
