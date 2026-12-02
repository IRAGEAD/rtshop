package com.rtshop.rules;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.rtshop.RtShop;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.CakeBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraftforge.event.entity.living.LivingEntityUseItemEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.loading.FMLPaths;
import net.minecraftforge.registries.ForgeRegistries;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * 양산 음식 규칙 (config/rtshop/food_rules.json, 3.50): 빵·케이크·쿠키처럼 밭과 화로만으로 쉽게 쌓아 둘 수 있는 음식은 배고픔이 적게 찬다.
 * 목록(items)에 적힌 음식만 줄어든다. 요리사가 조리 도구로 만드는 요리는 목록에 없으니 그대로다 — 요리사의 요리가 값어치를 갖게 하려는 규칙이다.
 */
@Mod.EventBusSubscriber(modid = RtShop.MODID)
public final class FoodRules {
    private FoodRules() {
    }

    public static final class Config {
        public boolean enabled = true;
        /** 채워지는 배고픔·포만감의 비율. 3.84 (사용자 11-29 "양산 가능한 음식이 채워주는 배고픔 수치를 30% 감소시키기"): 0.5 → 0.7. */
        public double factor = 0.7;
        /**
         * 3.90.1 (P-12, 사용자 11-30 01:21 "배고픔을 유지한 채로 채워지는 허기짐만 절반" → 답 「가 · 포만감만 절반」):
         * 양산 음식의 포만감(숨은 수치)은 원래의 이 배만 찬다. 허기 칸(factor)과 따로 센다.
         */
        public double saturationFactor = 0.5;
        /**
         * 3.94.7 (CK-4, 사용자 12-03 01:53 "요리사가 만드는 요리의 배고픔과 허기 수치도 조금 낮춰줘" · 01:57 "farmer's delight, kaleidoscope 모드 자체 음식의
         * 허기/포만감을 줄이는 쪽으로" → 고른 것 「30% 낮춤」): modFoods 에 적은 모드의 음식은 허기 칸이 원래의 modFactor 배(적어도 1칸),
         * 포만감이 원래의 modSaturationFactor 배. 요리사 표식 보너스(chefBonus)는 그 위에 그대로. items 의 양산 음식은 양산 규칙만 (겹쳐 줄이지 않음).
         */
        public double modFactor = 0.7;
        public double modSaturationFactor = 0.7;
        public final List<String> modFoods = new ArrayList<>(List.of("farmersdelight", "kaleidoscope_cookery"));
        /** 파일의 판. 2 (3.84): 옛 기본값 0.5 를 0.7 로. 3 (3.87): 요리사가 만든 음식(chef*)을 더함. 4 (3.90.1): saturationFactor 를 더함. 5 (3.94.7): 두 모드 음식(mod*). */
        public int version = 5;
        public final List<String> items = new ArrayList<>();
        /**
         * 3.87 (사용자 11-29 M-24 · M-61, 답 "추천대로"): 요리사 직업을 가진 사람이 만든 음식에 표시를 붙이고, 누가 먹든 배고픔 · 포만감 +chefBonus,
         * 음식 효과 시간 ×chefEffectTime. 요리사 패시브(먹을 때 +20%)는 이 음식에만 붙는다.
         */
        public boolean chefMark = true;
        public double chefBonus = 0.15;
        public double chefEffectTime = 1.5;
        /** 표시를 붙이는 직업 ID. */
        public String chefJob = "cook";

        public JsonObject toJson() {
            JsonObject o = new JsonObject();
            o.addProperty("_설명", "양산 음식: items 에 적은 음식은 배고픔(허기 칸)이 원래의 factor 배 (0.7 = 70%, 적어도 1칸), "
                    + "포만감(숨은 수치 — 허기 칸이 줄기 시작하는 것을 늦춤)이 원래의 saturationFactor 배만 찬다 (0.5 = 절반). "
                    + "목록에 없는 음식(요리사가 조리 도구로 만드는 요리)은 그대로다. 케이크(minecraft:cake)는 조각마다 적용된다. "
                    + "chefMark: 요리사(chefJob)가 만든 음식에 이름 표시를 붙이고, 그 음식은 누가 먹든 배고픔 · 포만감 +chefBonus(0.15 = 15%), "
                    + "음식 효과 시간 × chefEffectTime. 요리사 패시브(먹을 때 보너스)는 표시가 붙은 음식에만. 고친 뒤 /rtshop reload.");
            o.addProperty("version", version);
            o.addProperty("enabled", enabled);
            o.addProperty("factor", factor);
            o.addProperty("saturationFactor", saturationFactor);
            JsonArray a = new JsonArray();
            items.forEach(a::add);
            o.add("items", a);
            o.addProperty("chefMark", chefMark);
            o.addProperty("chefBonus", chefBonus);
            o.addProperty("chefEffectTime", chefEffectTime);
            o.addProperty("chefJob", chefJob);
            o.addProperty("_모드음식_설명", MOD_HELP);
            o.addProperty("modFactor", modFactor);
            o.addProperty("modSaturationFactor", modSaturationFactor);
            JsonArray m = new JsonArray();
            modFoods.forEach(m::add);
            o.add("modFoods", m);
            return o;
        }
    }

    static final String MOD_HELP = "모드 음식 (3.94.7): modFoods 에 적은 모드(기본 Farmer's Delight · Kaleidoscope Cookery)의 음식은 허기 칸이 원래의 modFactor 배 (0.7 = 70%, 적어도 1칸), "
            + "포만감이 원래의 modSaturationFactor 배만 찬다. 요리사가 만든 음식의 +chefBonus 는 그 위에 그대로. items 의 양산 음식은 양산 규칙만 받는다 (겹쳐 줄이지 않음). "
            + "끄려면 modFactor 와 modSaturationFactor 를 1 로, 또는 modFoods 를 [] 로. 고친 뒤 /rtshop reload.";

    public static Config fresh() {
        Config c = new Config();
        for (String s : new String[]{"bread", "cake", "cookie", "pumpkin_pie", "baked_potato", "dried_kelp", "melon_slice", "sweet_berries", "glow_berries",
                "apple", "carrot", "potato", "beetroot"}) {
            c.items.add("minecraft:" + s);
        }
        return c;
    }

    private static Config config;

    public static Path path() {
        return FMLPaths.CONFIGDIR.get().resolve("rtshop").resolve("food_rules.json");
    }

    public static synchronized Config get() {
        if (config == null) config = load();
        return config;
    }

    public static synchronized void reload() {
        config = load();
    }

    public static synchronized void setForTest(Config c) {
        config = c;
    }

    private static Config load() {
        Config c = fresh();
        Path p = path();
        try {
            if (Files.exists(p)) {
                JsonObject o = JsonParser.parseString(Files.readString(p, StandardCharsets.UTF_8)).getAsJsonObject();
                if (o.has("enabled")) c.enabled = o.get("enabled").getAsBoolean();
                if (o.has("factor")) c.factor = Math.max(0, Math.min(1, o.get("factor").getAsDouble()));
                if (o.has("saturationFactor")) c.saturationFactor = Math.max(0, Math.min(1, o.get("saturationFactor").getAsDouble()));
                if (o.has("items") && o.get("items").isJsonArray()) {
                    c.items.clear();
                    o.getAsJsonArray("items").forEach(e -> c.items.add(e.getAsString()));
                }
                if (o.has("chefMark")) c.chefMark = o.get("chefMark").getAsBoolean();
                if (o.has("chefBonus")) c.chefBonus = Math.max(0, Math.min(5, o.get("chefBonus").getAsDouble()));
                if (o.has("chefEffectTime")) c.chefEffectTime = Math.max(1, Math.min(10, o.get("chefEffectTime").getAsDouble()));
                if (o.has("chefJob")) c.chefJob = o.get("chefJob").getAsString().trim();
                if (o.has("modFactor")) c.modFactor = Math.max(0, Math.min(1, o.get("modFactor").getAsDouble()));
                if (o.has("modSaturationFactor")) c.modSaturationFactor = Math.max(0, Math.min(1, o.get("modSaturationFactor").getAsDouble()));
                if (o.has("modFoods") && o.get("modFoods").isJsonArray()) {
                    c.modFoods.clear();
                    o.getAsJsonArray("modFoods").forEach(e -> c.modFoods.add(e.getAsString().trim()));
                }
                int v = o.has("version") ? o.get("version").getAsInt() : 1;
                if (v < 5) {   // 3.84: 옛 기본값(절반)이면 70% 로, 운영자가 고친 값은 그대로. 3.87: 요리사 음식 항목. 3.90.1: 포만감 배수(saturationFactor, 없으면 0.5)를 더해 다시 쓴다
                    if (v < 2 && Math.abs(c.factor - 0.5) < 1e-9) c.factor = 0.7;
                    c.version = 5;   // 3.94.7: 모드 음식(modFactor · modSaturationFactor · modFoods)은 파일에 없으면 기본값(30% 낮춤)으로 적는다
                    Files.writeString(p, new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create().toJson(c.toJson()), StandardCharsets.UTF_8);
                    RtShop.LOGGER.info("[rtshop] food_rules.json 을 새 판으로 고쳤습니다: 양산 음식은 허기 칸이 원래의 {}%, 포만감이 원래의 {}% 만 찹니다, 요리사 음식 +{}% · 효과 시간 ×{}.",
                            Math.round(c.factor * 100), Math.round(c.saturationFactor * 100), Math.round(c.chefBonus * 100), c.chefEffectTime);
                }
            } else {
                Files.createDirectories(p.getParent());
                Files.writeString(p, new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create().toJson(c.toJson()), StandardCharsets.UTF_8);
            }
        } catch (Exception e) {
            RtShop.LOGGER.error("[rtshop] food_rules.json 을 읽지 못했습니다: {}", e.getMessage());
        }
        return c;
    }

    /**
     * 3.94.7 (CK-4): 이 음식에 걸리는 줄임 {허기 배수, 포만감 배수} — 양산 음식(items)이면 factor · saturationFactor, 모드 음식(modFoods)이면 modFactor · modSaturationFactor,
     * 아니면 null. enabled false 면 언제나 null.
     */
    public static double[] rule(ItemStack s) {
        Config c = get();
        if (!c.enabled || s == null || s.isEmpty()) return null;
        ResourceLocation id = ForgeRegistries.ITEMS.getKey(s.getItem());
        if (id == null) return null;
        if (c.items.contains(id.toString())) return c.factor >= 1 && c.saturationFactor >= 1 ? null : new double[]{c.factor, c.saturationFactor};
        if (c.modFoods.contains(id.getNamespace())) return c.modFactor >= 1 && c.modSaturationFactor >= 1 ? null : new double[]{c.modFactor, c.modSaturationFactor};
        return null;
    }

    /** 이 음식이 양산 음식으로 줄어드는가. */
    public static boolean weak(ItemStack s) {
        Config c = get();
        if (!c.enabled || s.isEmpty() || (c.factor >= 1 && c.saturationFactor >= 1)) return false;
        ResourceLocation id = ForgeRegistries.ITEMS.getKey(s.getItem());
        return id != null && c.items.contains(id.toString());
    }

    /** 원래 nutrition 칸이 찰 음식에서 덜어 낼 칸 수 (적어도 1칸은 차게 둔다). */
    public static int cut(int nutrition) {
        if (get().factor >= 1) return 0;
        int keep = (int) Math.max(1, Math.round(nutrition * get().factor));
        return Math.max(0, nutrition - keep);
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onEat(LivingEntityUseItemEvent.Finish event) {
        try {
            onEat$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("FoodRules.onEat", rtshop$t);
        }
    }

    private static void onEat$safe(LivingEntityUseItemEvent.Finish event) {
        try {
            if (!(event.getEntity() instanceof ServerPlayer sp)) return;
            ItemStack used = event.getItem();
            FoodProperties food = used.getFoodProperties(sp);
            double[] r = rule(used);   // 3.94.7 (CK-4): 양산 음식 또는 모드 음식
            if (food == null || r == null) return;
            if (FoodScale.mixed()) {
                // 3.84: 음식 값 자체가 줄어 있다 (먹는 순간 · 설명이 같은 값). 3.94.7: 단 음식 값 메서드를 스스로 덮은 모드 음식은 mixin 이 닿지 않으므로,
                // 먹은 값이 원래 값 그대로일 때만 여기서 덜어 낸다
                FoodProperties base = used.getItem().getFoodProperties();
                if (base == null || food.getNutrition() != base.getNutrition() || Math.abs(food.getSaturationModifier() - base.getSaturationModifier()) > 1e-6) return;
            }
            int n0 = food.getNutrition();
            int less = r[0] >= 1 ? 0 : Math.max(0, n0 - (int) Math.max(1, Math.round(n0 * r[0])));
            // 방금 먹어서 찬 것에서 덜어 낸다 (3.90.1: 포만감은 원래의 saturationFactor 배만 남긴다)
            var fd = sp.getFoodData();
            if (less > 0) fd.setFoodLevel(Math.max(0, fd.getFoodLevel() - less));
            float satGain = food.getNutrition() * food.getSaturationModifier() * 2F;
            fd.setSaturation(Math.max(0F, Math.min(fd.getFoodLevel(), fd.getSaturationLevel() - satGain * (float) (1 - r[1]))));
        } catch (Throwable ignored) {
        }
    }

    /** 케이크: 한 조각이 2칸 대신 줄어든 만큼만 찬다. 서버가 직접 한 조각을 먹인다. */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onCake(PlayerInteractEvent.RightClickBlock event) {
        try {
            onCake$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("FoodRules.onCake", rtshop$t);
        }
    }

    private static void onCake$safe(PlayerInteractEvent.RightClickBlock event) {
        try {
            if (event.getLevel().isClientSide() || !(event.getEntity() instanceof ServerPlayer sp)) return;
            BlockState st = event.getLevel().getBlockState(event.getPos());
            if (!(st.getBlock() instanceof CakeBlock) || !st.hasProperty(CakeBlock.BITES)) return;
            if (!weak(new ItemStack(st.getBlock().asItem())) || (cut(2) <= 0 && get().saturationFactor >= 1)) return;
            if (sp.getItemInHand(event.getHand()).is(net.minecraft.tags.ItemTags.CANDLES)) return; // 초를 꽂는 것은 그대로
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.SUCCESS);
            if (!sp.canEat(false)) return;
            sp.awardStat(Stats.EAT_CAKE_SLICE);
            int slice = Math.max(1, 2 - cut(2));
            sp.getFoodData().eat(slice, (float) (0.1 * 2 * get().saturationFactor / slice));   // 포만감 = 원래 한 조각(2 × 0.1 × 2)의 saturationFactor 배
            int bites = st.getValue(CakeBlock.BITES);
            event.getLevel().gameEvent(sp, GameEvent.EAT, event.getPos());
            if (bites < 6) {
                event.getLevel().setBlock(event.getPos(), st.setValue(CakeBlock.BITES, bites + 1), 3);
            } else {
                event.getLevel().removeBlock(event.getPos(), false);
                event.getLevel().gameEvent(sp, GameEvent.BLOCK_DESTROY, event.getPos());
            }
        } catch (Throwable ignored) {
        }
    }
}
