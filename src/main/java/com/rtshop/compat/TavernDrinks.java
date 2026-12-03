package com.rtshop.compat;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.rtshop.RtShop;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.ForgeMod;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingChangeTargetEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingEntityUseItemEvent;
import net.minecraftforge.event.entity.living.LivingHealEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.loading.FMLPaths;
import net.minecraftforge.registries.ForgeRegistries;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * 3.94.12 (CT-1, 사용자 12-03 21:38 "칵테일들의 효과도 조정해줘." · 22:00 "악용도 막고, 지금 칵테일들의 효과가 너무 높은 것 같아서 효과도 조정" ·
 * 22:40 「② 시간 1/6 + 센 것 약하게」 · 음파 피해 「한 번에 20 까지」): Kaleidoscope Tavern 칵테일 조정. config/rtshop/drinks.json 으로 고친다.
 * <ul>
 * <li>시간: 이름 있는 칵테일의 효과 시간(모드의 datamap/drink_effect, <b>초</b> 단위)을 RT Shop 내장 데이터팩(맨 위)이 덮는다 — 화이트 레이디 60→10분,
 *     에메랄드 45→7분 30초, 모히토 · 블러디 메리 · 알리움 가든 30→5분, 그래스호퍼 15→2분 30초, 놋쇠 심장 · 뎁스 차지 5분→50초.
 *     칵테일 설명(툴팁)도 서버가 보내 주는 표를 따른다.</li>
 * <li>섞어 만든 칵테일(시그니처): 마실 때 술 3병 합에 붙은 ×1.2 를 빼고(mixedBonus) 효과마다 mixedMaxSeconds(5분)까지. 잔 · 병에 적힌 값은 그대로 두고
 *     마시는 순간에만 줄이며, 설명에는 줄인 값을 보여 준다 (client/TavernDrinksClient).</li>
 * <li>에메랄드(긴 팔): 블록 손 거리 +3 → +2, 공격 거리 +3 → +1. 블러디 메리: 처치 회복이 잡은 몹 최대 체력의 1/3 → 1/10, 한 번에 4 까지.
 *     그래스호퍼(풀숲 은신): 보스는 속지 않는다.</li>
 * <li>악용 막기: 놋쇠 심장 · 뎁스 차지(타는 열기)는 부수기 이벤트 없이 블록을 없애 땅 보호를 지나쳤다 → 앞의 부술 돌 가운데 하나라도 그 사람이 부술 수 없는 자리면
 *     그 틱에는 달리기를 잠깐 끄고 다시 켠다. 갓파더(정점)로 레이드 · 기억의 문 · 비경을 빠져나가지 못한다(같은 틱에 제자리로). 스컬크 스페셜(비명 공격)은
 *     한 번에 20 까지, 플레이어와 NPC 에게는 닿지 않고 밀려나지도 않는다. 스크루드라이버(뒤집기)는 이미 이름이 있던 몹 · NPC · 동료 · 펫 · 보스의 이름을 그대로 두고,
 *     새로 붙은 "Grumm" 은 진짜 이름으로 치지 않는다(마을 청소 · 야생 금지 생물 정리에서 빠지지 않음).</li>
 * </ul>
 * Kaleidoscope Tavern 이 없으면 아무것도 하지 않는다 (모드의 클래스는 이름으로만 본다).
 */
@Mod.EventBusSubscriber(modid = RtShop.MODID)
public final class TavernDrinks {
    private TavernDrinks() {
    }

    public static final String NS = "kaleidoscope_tavern";
    public static final ResourceLocation ZENITH = rl("zenith"), SHRIEK = rl("shriek_attack"), UPSIDE = rl("upside_down"), ARDENT = rl("ardent_heat"),
            BLOODY = rl("bloody_mary"), STEALTH = rl("grass_stealth"), LONG_REACH = rl("long_reach");
    public static final ResourceLocation SIGNATURE = rl("signature_cocktail");
    public static final TagKey<Block> ARDENT_BREAKABLE = TagKey.create(Registries.BLOCK, rl("ardent_heat_breakable"));
    public static final String GRUMM_KEY = "rtshop_grumm";
    public static final String PACK_ID = "rtshop_drinks";

    private static ResourceLocation rl(String p) {
        return new ResourceLocation(NS, p);
    }

    // ------------------------------------------------------------------ 설정

    public static final class Config {
        public String _help = "Kaleidoscope Tavern 칵테일 조정 (RT Shop 3.94.12). cocktailSeconds: 이름 있는 칵테일의 효과 시간(초) — 바꾸면 서버를 다시 켤 때 적용. "
                + "mixedMaxSeconds · mixedBonus: 섞어 만든 칵테일의 효과마다 최대 시간(초) · 술을 합칠 때의 덤(모드 기본 1.2). longReachBlock · longReachAttack: 에메랄드의 손 거리 · 공격 거리 덤. "
                + "bloodyMaryFraction · bloodyMaryMax: 처치 회복(잡은 몹 최대 체력의 비율 · 한 번에 최대). shriekMaxDamage: 비명 공격 한 번의 최대 피해.";
        public int version = 1;
        public boolean enabled = true;
        public Map<String, Integer> cocktailSeconds = defaultSeconds();
        public int mixedMaxSeconds = 300;
        public double mixedBonus = 1.0;
        public double longReachBlock = 2.0;
        public double longReachAttack = 1.0;
        public double bloodyMaryFraction = 0.1;
        public double bloodyMaryMax = 4.0;
        public boolean stealthBossesIgnore = true;
        public double shriekMaxDamage = 20.0;
        public boolean shriekSparesPlayersAndNpcs = true;
        public boolean ardentHeatRespectsLand = true;
        public boolean zenithBlockedInArenas = true;
        public boolean upsideDownKeepsNames = true;
    }

    /** 사용자 12-03 22:40 「② 시간 1/6」: 모드 기본값(초)의 1/6. */
    public static Map<String, Integer> defaultSeconds() {
        Map<String, Integer> m = new LinkedHashMap<>();
        m.put(NS + ":white_lady", 600);      // 3600
        m.put(NS + ":emerald", 450);         // 2700
        m.put(NS + ":mojito", 300);          // 1800
        m.put(NS + ":bloody_mary", 300);     // 1800
        m.put(NS + ":allium_garden", 300);   // 1800
        m.put(NS + ":grasshopper", 150);     // 900
        m.put(NS + ":brass_heart", 50);      // 300
        m.put(NS + ":depth_charge", 50);     // 300
        return m;
    }

    private static volatile Config config;

    public static Config get() {
        Config c = config;
        if (c == null) {
            synchronized (TavernDrinks.class) {
                if (config == null) config = load();
                c = config;
            }
        }
        return c;
    }

    static Path file() {
        return FMLPaths.CONFIGDIR.get().resolve("rtshop").resolve("drinks.json");
    }

    private static Config load() {
        Path p = file();
        Config c = null;
        try {
            if (Files.exists(p)) c = new GsonBuilder().create().fromJson(Files.readString(p, StandardCharsets.UTF_8), Config.class);
        } catch (Throwable t) {
            RtShop.LOGGER.warn("[rtshop] drinks.json 을 읽지 못해 기본값을 씁니다: {}", t.toString());
        }
        boolean write = c == null;
        if (c == null) c = new Config();
        if (c.cocktailSeconds == null) {
            c.cocktailSeconds = defaultSeconds();
            write = true;
        }
        if (write) {
            try {
                Files.createDirectories(p.getParent());
                Files.writeString(p, new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create().toJson(c), StandardCharsets.UTF_8);
            } catch (Throwable ignored) {
            }
        }
        return c;
    }

    public static void setForTest(Config c) {
        config = c;
    }

    private static boolean on() {
        return ModList.get() != null && ModList.get().isLoaded(NS) && get().enabled;
    }

    static MobEffect effect(ResourceLocation id) {
        return ForgeRegistries.MOB_EFFECTS.getValue(id);
    }

    // ------------------------------------------------------------------ ① 시간: 내장 데이터팩

    static Path packDir() {
        return FMLPaths.CONFIGDIR.get().resolve("rtshop").resolve("generated").resolve(PACK_ID);
    }

    /** 이름 있는 칵테일의 drink_effect 를 덮는 파일을 만든다 (만든 수). 모드 파일 안의 원본을 읽어 시간만 바꾼다. */
    public static int buildPack() {
        Config c = get();
        Path root = packDir();
        try {
            deleteTree(root.resolve("data"));
            if (!c.enabled || !ModList.get().isLoaded(NS)) return 0;
            var info = ModList.get().getModFileById(NS);
            if (info == null) return 0;
            int n = 0;
            for (Map.Entry<String, Integer> e : c.cocktailSeconds.entrySet()) {
                ResourceLocation id = ResourceLocation.tryParse(e.getKey());
                if (id == null || e.getValue() == null || e.getValue() <= 0) continue;
                Path src = info.getFile().findResource("data", id.getNamespace(), "datamap", "drink_effect", id.getPath() + ".json");
                if (src == null || !Files.exists(src)) continue;
                JsonObject o = JsonParser.parseString(Files.readString(src, StandardCharsets.UTF_8)).getAsJsonObject();
                if (!setSeconds(o, e.getValue())) continue;
                Path dest = root.resolve("data").resolve(id.getNamespace()).resolve("datamap").resolve("drink_effect").resolve(id.getPath() + ".json");
                Files.createDirectories(dest.getParent());
                Files.writeString(dest, o.toString(), StandardCharsets.UTF_8);
                n++;
            }
            Files.createDirectories(root);
            Files.writeString(root.resolve("pack.mcmeta"), "{\"pack\":{\"pack_format\":15,\"description\":\"RT Shop: 칵테일 효과 시간\"}}", StandardCharsets.UTF_8);
            builtCount = n;
            RtShop.LOGGER.info("[rtshop] 칵테일 {}종의 효과 시간을 config/rtshop/drinks.json 대로 맞췄습니다 (내장 데이터팩 {}).", n, PACK_ID);
            return n;
        } catch (Throwable t) {
            RtShop.LOGGER.warn("[rtshop] 칵테일 시간 데이터팩을 만들지 못했습니다: {}", t.toString());
            return 0;
        }
    }

    public static volatile int builtCount = -1;

    /** drink_effect JSON 의 효과 시간(초)을 바꾼다: 시간 있는 효과 가운데 가장 긴 것이 seconds 가 되게 비율로 (즉시 효과 0 은 그대로). */
    public static boolean setSeconds(JsonObject o, int seconds) {
        if (!o.has("effects") || !o.get("effects").isJsonArray()) return false;
        JsonArray levels = o.getAsJsonArray("effects");
        int max = 0;
        for (JsonElement lv : levels) {
            if (!lv.isJsonArray()) continue;
            for (JsonElement en : lv.getAsJsonArray()) {
                if (en.isJsonObject() && en.getAsJsonObject().has("duration")) max = Math.max(max, en.getAsJsonObject().get("duration").getAsInt());
            }
        }
        if (max <= 0) return false;
        double k = seconds / (double) max;
        for (JsonElement lv : levels) {
            if (!lv.isJsonArray()) continue;
            for (JsonElement en : lv.getAsJsonArray()) {
                if (!en.isJsonObject() || !en.getAsJsonObject().has("duration")) continue;
                int d = en.getAsJsonObject().get("duration").getAsInt();
                if (d > 0) en.getAsJsonObject().addProperty("duration", Math.max(1, (int) Math.round(d * k)));
            }
        }
        return true;
    }

    private static void deleteTree(Path p) {
        try {
            if (!Files.exists(p)) return;
            try (var s = Files.walk(p)) {
                s.sorted(Comparator.reverseOrder()).forEach(q -> {
                    try {
                        Files.deleteIfExists(q);
                    } catch (Throwable ignored) {
                    }
                });
            }
        } catch (Throwable ignored) {
        }
    }

    // ------------------------------------------------------------------ ③ 에메랄드 (긴 팔)

    /** 긴 팔 효과의 손 거리 · 공격 거리 덤을 설정값으로 (같은 UUID 로 바꿔 끼워, 효과가 끝날 때 그대로 빠진다). 양쪽(서버 · 게임)에서 켤 때 한 번. */
    public static String applyReach() {
        try {
            Config c = get();
            MobEffect fx = effect(LONG_REACH);
            if (fx == null || !c.enabled) return "no effect";
            Map<Attribute, AttributeModifier> m = fx.getAttributeModifiers();
            String a = replace(m, ForgeMod.BLOCK_REACH.get(), c.longReachBlock), b = replace(m, ForgeMod.ENTITY_REACH.get(), c.longReachAttack);
            return "block " + a + " attack " + b;
        } catch (Throwable t) {
            RtShop.LOGGER.warn("[rtshop] 긴 팔 효과를 고치지 못했습니다: {}", t.toString());
            return "error " + t;
        }
    }

    private static String replace(Map<Attribute, AttributeModifier> m, Attribute a, double amount) {
        AttributeModifier old = m.get(a);
        if (old == null) return "missing";
        if (old.getAmount() != amount) m.put(a, new AttributeModifier(old.getId(), old.getName(), amount, old.getOperation()));
        return String.valueOf(m.get(a).getAmount());
    }

    // ------------------------------------------------------------------ 마실 것이 줄 효과

    private static java.lang.reflect.Field tableField;
    private static boolean tableTried;

    /** 이 마실 것이 줄 효과들: 섞은 칵테일은 병의 Effects, 이름 있는 칵테일은 모드의 표(첫 단계). Kaleidoscope Tavern 것이 아니면 빈 것. */
    public static Set<ResourceLocation> effectsOf(ItemStack st) {
        Set<ResourceLocation> out = new HashSet<>();
        if (st == null || st.isEmpty()) return out;
        ResourceLocation id = ForgeRegistries.ITEMS.getKey(st.getItem());
        if (id == null || !NS.equals(id.getNamespace())) return out;
        CompoundTag tag = st.getTag();
        if (tag != null && tag.contains("Effects", Tag.TAG_LIST)) {
            for (Tag t : tag.getList("Effects", Tag.TAG_COMPOUND)) {
                ResourceLocation e = ResourceLocation.tryParse(((CompoundTag) t).getString("effect"));
                if (e != null) out.add(e);
            }
        }
        out.addAll(tableEffects(st.getItem(), id));
        return out;
    }

    private static Set<ResourceLocation> tableEffects(Item item, ResourceLocation id) {
        Set<ResourceLocation> out = new HashSet<>();
        try {
            if (!tableTried) {
                tableTried = true;
                tableField = Class.forName("com.github.ysbbbbbb.kaleidoscopetavern.datamap.resources.DrinkEffectDataReloadListener").getField("INSTANCE");
            }
            if (tableField != null) {
                Object data = ((Map<?, ?>) tableField.get(null)).get(item);
                if (data == null) return out;
                List<?> levels = (List<?>) data.getClass().getMethod("effects").invoke(data);
                if (levels.isEmpty()) return out;
                for (Object entry : (List<?>) levels.get(0)) {
                    Object fx = entry.getClass().getMethod("effect").invoke(entry);
                    if (fx instanceof MobEffect me) {
                        ResourceLocation r = ForgeRegistries.MOB_EFFECTS.getKey(me);
                        if (r != null) out.add(r);
                    }
                }
                return out;
            }
        } catch (Throwable ignored) {
        }
        switch (id.getPath()) {
            case "godfather" -> out.add(ZENITH);
            case "sculk_special" -> out.add(SHRIEK);
            case "screwdriver" -> out.add(UPSIDE);
            default -> {
            }
        }
        return out;
    }

    public static boolean isSignature(ItemStack st) {
        return st != null && !st.isEmpty() && SIGNATURE.equals(ForgeRegistries.ITEMS.getKey(st.getItem()));
    }

    private static float mergeBonus = -1;

    /** 모드가 섞을 때 곱하는 값 (CocktailEffectHelper.EFFECT_MERGE_MULTIPLIER, 못 읽으면 1.2). */
    static float modMergeBonus() {
        if (mergeBonus < 0) {
            mergeBonus = 1.2F;
            try {
                mergeBonus = Class.forName("com.github.ysbbbbbb.kaleidoscopetavern.util.CocktailEffectHelper").getField("EFFECT_MERGE_MULTIPLIER").getFloat(null);
            } catch (Throwable ignored) {
            }
        }
        return mergeBonus;
    }

    /** 섞은 칵테일의 효과 줄 (effect · 초 · 단계 · 확률). adjusted 면 마실 때 실제로 받는 값 (덤을 빼고 최대 시간까지). */
    public record Fx(ResourceLocation effect, int seconds, int amplifier, float probability) {
    }

    public static List<Fx> signatureEffects(ItemStack st, boolean adjusted) {
        List<Fx> out = new ArrayList<>();
        CompoundTag tag = st.getTag();
        if (tag == null || !tag.contains("Effects", Tag.TAG_LIST)) return out;
        for (Tag t : tag.getList("Effects", Tag.TAG_COMPOUND)) {
            CompoundTag e = (CompoundTag) t;
            ResourceLocation id = ResourceLocation.tryParse(e.getString("effect"));
            if (id == null) continue;
            int sec = e.getInt("duration");
            if (adjusted) sec = adjustSeconds(sec);
            out.add(new Fx(id, sec, e.getInt("amplifier"), e.contains("probability") ? e.getFloat("probability") : 1.0F));
        }
        return out;
    }

    /** 섞은 칵테일 한 효과의 시간(초): 모드가 붙인 덤을 빼고 설정의 덤을 붙여 최대 시간까지. 즉시 효과(0)는 그대로. */
    public static int adjustSeconds(int stored) {
        if (stored <= 0) return stored;
        Config c = get();
        if (!c.enabled) return stored;
        int sec = (int) Math.round(stored / (double) modMergeBonus() * c.mixedBonus);
        if (c.mixedMaxSeconds > 0) sec = Math.min(sec, c.mixedMaxSeconds);
        return Math.max(1, sec);
    }

    // ------------------------------------------------------------------ 마시는 순간 (남은 1틱 → 같은 틱에 효과 · Finish)

    /** 지금 마시는 한 모금의 앞뒤 (서버 스레드에서 한 틱 안). */
    static final class Sip {
        ServerPlayer player;
        ItemStack stack;
        Tag oldEffects;
        boolean shriek;
        final List<Object[]> spared = new ArrayList<>();
        final Map<Mob, Object[]> names = new LinkedHashMap<>();
        double[] back;
        ServerLevel backLevel;
        boolean hadHunger;
    }

    static Sip sip;

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onUseTick(LivingEntityUseItemEvent.Tick event) {
        try {
            onUseTick$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("TavernDrinks.onUseTick", rtshop$t);
        }
    }

    private static void onUseTick$safe(LivingEntityUseItemEvent.Tick event) {
        if (event.getDuration() != 1 || !(event.getEntity() instanceof ServerPlayer sp) || event.isCanceled() || !on()) return;
        ItemStack st = event.getItem();
        Set<ResourceLocation> fx = effectsOf(st);
        if (fx.isEmpty() && !isSignature(st)) return;
        finishSip();
        Config c = get();
        Sip s = new Sip();
        s.player = sp;
        s.stack = st;
        // 섞은 칵테일: 이번 한 모금만 줄인 값으로 (병에 적힌 값은 Finish 에서 되돌린다)
        if (isSignature(st) && st.getTag() != null && st.getTag().contains("Effects", Tag.TAG_LIST)) {
            ListTag list = st.getTag().getList("Effects", Tag.TAG_COMPOUND);
            s.oldEffects = list.copy();
            for (Tag t : list) {
                CompoundTag e = (CompoundTag) t;
                e.putInt("duration", adjustSeconds(e.getInt("duration")));
            }
        }
        if (fx.contains(SHRIEK)) {
            s.shriek = true;
            if (c.shriekSparesPlayersAndNpcs) {
                for (LivingEntity e : sp.level().getEntitiesOfClass(LivingEntity.class, sp.getBoundingBox().inflate(34), x -> x != sp && spared(x))) {
                    s.spared.add(new Object[]{e, e.getDeltaMovement(), e.hurtMarked});
                }
            }
        }
        if (fx.contains(UPSIDE) && c.upsideDownKeepsNames) {
            for (Mob m : sp.level().getEntitiesOfClass(Mob.class, sp.getBoundingBox().inflate(18))) {
                s.names.put(m, new Object[]{m.getCustomName(), m.isCustomNameVisible()});
            }
        }
        if (fx.contains(ZENITH) && c.zenithBlockedInArenas && noEscape(sp)) {
            s.back = new double[]{sp.getX(), sp.getY(), sp.getZ(), sp.getYRot(), sp.getXRot()};
            s.backLevel = sp.serverLevel();
            s.hadHunger = sp.hasEffect(MobEffects.HUNGER);
        }
        sip = s;
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onUseFinish(LivingEntityUseItemEvent.Finish event) {
        try {
            onUseFinish$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("TavernDrinks.onUseFinish", rtshop$t);
        }
    }

    private static void onUseFinish$safe(LivingEntityUseItemEvent.Finish event) {
        if (sip != null && sip.player == event.getEntity()) finishSip();
    }

    @SubscribeEvent
    public static void onUseStop(LivingEntityUseItemEvent.Stop event) {
        try {
            onUseStop$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("TavernDrinks.onUseStop", rtshop$t);
        }
    }

    private static void onUseStop$safe(LivingEntityUseItemEvent.Stop event) {
        if (sip != null && sip.player == event.getEntity()) finishSip();
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        try {
            onServerTick$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("TavernDrinks.onServerTick", rtshop$t);
        }
    }

    private static void onServerTick$safe(TickEvent.ServerTickEvent event) {
        if (event.phase == TickEvent.Phase.END && sip != null) finishSip();
    }

    /** 한 모금이 끝났다: 병의 값 되돌리기 · 밀려난 사람 되돌리기 · 이름 되돌리기 · 갓파더로 옮겨졌으면 제자리로. */
    static void finishSip() {
        Sip s = sip;
        sip = null;
        if (s == null) return;
        try {
            if (s.oldEffects != null && s.stack.getTag() != null) s.stack.getTag().put("Effects", s.oldEffects);
        } catch (Throwable ignored) {
        }
        for (Object[] o : s.spared) {
            LivingEntity e = (LivingEntity) o[0];
            if (!e.isAlive()) continue;
            e.setDeltaMovement((Vec3) o[1]);
            e.hurtMarked = (Boolean) o[2];
        }
        for (Map.Entry<Mob, Object[]> en : s.names.entrySet()) {
            Mob m = en.getKey();
            Component before = (Component) en.getValue()[0];
            Component now = m.getCustomName();
            if (!m.isAlive() || now == null || !"Grumm".equals(now.getString()) || now.equals(before)) continue;
            if (before != null || keepUnflipped(m)) {
                m.setCustomName(before);
                m.setCustomNameVisible((Boolean) en.getValue()[1]);
            } else {
                m.getPersistentData().putBoolean(GRUMM_KEY, true);
            }
        }
        if (s.back != null && s.player.isAlive()) {
            ServerPlayer sp = s.player;
            boolean moved = sp.level() != s.backLevel || sp.position().distanceToSqr(s.back[0], s.back[1], s.back[2]) > 0.01;
            if (moved) {
                sp.teleportTo(s.backLevel, s.back[0], s.back[1], s.back[2], (float) s.back[3], (float) s.back[4]);
                if (sp.level() == s.backLevel) sp.moveTo(s.back[0], s.back[1], s.back[2], (float) s.back[3], (float) s.back[4]);   // 연결이 옮기지 않는 가짜 플레이어도
                sp.fallDistance = 0;
                if (!s.hadHunger) sp.removeEffect(MobEffects.HUNGER);
                com.rtshop.notice.Notice.send(sp, Component.translatable("rtshop.drink.zenith_denied").withStyle(ChatFormatting.RED), true);
                zenithBlocked++;
            }
        }
    }

    public static int zenithBlocked;

    /** 레이드 · 기억의 문 · 비경 (갓파더로 빠져나가면 안 되는 곳). */
    public static boolean noEscape(ServerPlayer sp) {
        try {
            if (com.rtshop.raid.Raid.inArena(sp)) return true;
        } catch (Throwable ignored) {
        }
        String dim = com.rtshop.pvp.Pvp.dim(sp.level());
        return sp.level().dimension() == com.rtshop.story.StoryArena.DIM || dim.equals(com.rtshop.rules.WorldRules.ABYSS_DIM);
    }

    /** 비명 공격이 닿지 않는 이: 다른 플레이어 · NPC · 동료. */
    static boolean spared(Entity e) {
        return e instanceof Player || com.rtshop.shop.ShopServer.isNpc(e) || e instanceof com.rtshop.story.CompanionEntity;
    }

    /** 뒤집기로 이름이 바뀌면 안 되는 몹: NPC · 동료 · 보스 · 주인 있는 펫과 탈것. */
    static boolean keepUnflipped(Mob m) {
        if (com.rtshop.shop.ShopServer.isNpc(m) || m instanceof com.rtshop.story.CompanionEntity) return true;
        if (m instanceof OwnableEntity o && o.getOwnerUUID() != null) return true;
        if (m instanceof AbstractHorse h && (h.isTamed() || h.getOwnerUUID() != null)) return true;
        try {
            if (com.rtshop.land.Mounts.claimed(m) || com.rtshop.rules.MobRules.boss(m)) return true;
        } catch (Throwable ignored) {
        }
        return false;
    }

    /** 이 생물의 이름은 스크루드라이버가 붙인 "Grumm" 뿐인가 (진짜 이름으로 치지 않는다). */
    public static boolean grummOnly(Entity e) {
        return e != null && e.hasCustomName() && e.getPersistentData().getBoolean(GRUMM_KEY) && e.getCustomName() != null && "Grumm".equals(e.getCustomName().getString());
    }

    // ------------------------------------------------------------------ 스컬크 스페셜 (비명 공격)

    private static boolean shriekHit(net.minecraft.world.damagesource.DamageSource src) {
        Sip s = sip;
        return s != null && s.shriek && src.is(DamageTypes.SONIC_BOOM) && src.getEntity() == s.player;
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onAttack(LivingAttackEvent event) {
        try {
            onAttack$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("TavernDrinks.onAttack", rtshop$t);
        }
    }

    private static void onAttack$safe(LivingAttackEvent event) {
        if (!shriekHit(event.getSource())) return;
        if (get().shriekSparesPlayersAndNpcs && spared(event.getEntity())) event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onHurt(LivingHurtEvent event) {
        try {
            onHurt$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("TavernDrinks.onHurt", rtshop$t);
        }
    }

    private static void onHurt$safe(LivingHurtEvent event) {
        if (!shriekHit(event.getSource())) return;
        double cap = get().shriekMaxDamage;
        if (cap > 0 && event.getAmount() > cap) event.setAmount((float) cap);
    }

    // ------------------------------------------------------------------ 블러디 메리

    private static LivingEntity bloodyKiller;
    private static float bloodyModAmount, bloodyWant;

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onDeathFirst(LivingDeathEvent event) {
        try {
            onDeathFirst$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("TavernDrinks.onDeathFirst", rtshop$t);
        }
    }

    private static void onDeathFirst$safe(LivingDeathEvent event) {
        bloodyKiller = null;
        LivingEntity target = event.getEntity();
        if (target.level().isClientSide || !on()) return;
        if (!(event.getSource().getEntity() instanceof LivingEntity k) || k == target) return;
        MobEffect bm = effect(BLOODY);
        if (bm == null || !k.hasEffect(bm)) return;
        float mod = (float) Math.floor(target.getMaxHealth() / 3.0F);
        if (mod <= 0) return;
        Config c = get();
        bloodyKiller = k;
        bloodyModAmount = mod;
        bloodyWant = (float) Math.min(c.bloodyMaryMax, Math.floor(target.getMaxHealth() * c.bloodyMaryFraction));
    }

    @SubscribeEvent(priority = EventPriority.LOWEST, receiveCanceled = true)
    public static void onDeathLast(LivingDeathEvent event) {
        try {
            onDeathLast$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("TavernDrinks.onDeathLast", rtshop$t);
        }
    }

    private static void onDeathLast$safe(LivingDeathEvent event) {
        bloodyKiller = null;
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onHeal(LivingHealEvent event) {
        try {
            onHeal$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("TavernDrinks.onHeal", rtshop$t);
        }
    }

    private static void onHeal$safe(LivingHealEvent event) {
        if (bloodyKiller == null || event.getEntity() != bloodyKiller || Math.abs(event.getAmount() - bloodyModAmount) > 0.01F) return;
        bloodyKiller = null;
        if (bloodyWant <= 0) event.setCanceled(true);
        else event.setAmount(bloodyWant);
    }

    // ------------------------------------------------------------------ 그래스호퍼 (풀숲 은신)

    @SubscribeEvent
    public static void onTarget(LivingChangeTargetEvent event) {
        try {
            onTarget$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("TavernDrinks.onTarget", rtshop$t);
        }
    }

    private static void onTarget$safe(LivingChangeTargetEvent event) {
        if (event.getNewTarget() != null || !(event.getEntity() instanceof Mob mob) || mob.level().isClientSide) return;
        if (!(mob.getTarget() instanceof Player p) || !p.isShiftKeyDown() || !on() || !get().stealthBossesIgnore) return;
        MobEffect st = effect(STEALTH);
        if (st == null || !p.hasEffect(st) || !com.rtshop.rules.MobRules.boss(mob)) return;
        boolean fromStealth = StackWalker.getInstance().walk(f -> f.anyMatch(x -> x.getClassName().endsWith(".GrassStealthEffect")));
        if (fromStealth) event.setCanceled(true);
    }

    /**
     * 모드는 은신한 사람을 목표로 잡는 것 자체도 막는다 (ChangeTargetEvent: 새 목표가 풀숲 은신 + 웅크림 + 풀숲 안이면 취소).
     * 보스에게는 그 취소를 되돌린다 — 모드와 같은 조건일 때만 (다른 까닭의 취소는 그대로).
     */
    @SubscribeEvent(priority = EventPriority.LOWEST, receiveCanceled = true)
    public static void onTargetLast(LivingChangeTargetEvent event) {
        try {
            onTargetLast$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("TavernDrinks.onTargetLast", rtshop$t);
        }
    }

    private static void onTargetLast$safe(LivingChangeTargetEvent event) {
        if (!event.isCanceled() || !(event.getNewTarget() instanceof Player p) || !(event.getEntity() instanceof Mob mob) || mob.level().isClientSide) return;
        if (!p.isShiftKeyDown() || !on() || !get().stealthBossesIgnore) return;
        MobEffect st = effect(STEALTH);
        if (st == null || !p.hasEffect(st) || !inStealthPlant(p) || !com.rtshop.rules.MobRules.boss(mob)) return;
        event.setCanceled(false);
        stealthBossKept++;
    }

    public static int stealthBossKept;
    public static final TagKey<Block> STEALTH_PLANTS = TagKey.create(Registries.BLOCK, rl("grass_stealth_plants"));

    /** 모드의 GrassStealthEffect.notInGrassStealthPlant 의 반대 (발 · 머리 자리 가운데 하나가 은신 풀숲 · 다 자란 작물). */
    static boolean inStealthPlant(LivingEntity e) {
        BlockPos pos = e.blockPosition();
        for (BlockPos q : new BlockPos[]{pos, pos.above()}) {
            BlockState s = e.level().getBlockState(q);
            if (s.getBlock() instanceof net.minecraft.world.level.block.CropBlock crop ? crop.isMaxAge(s) : s.is(STEALTH_PLANTS)) return true;
        }
        return false;
    }

    // ------------------------------------------------------------------ 놋쇠 심장 · 뎁스 차지 (타는 열기)

    private static final Set<UUID> SPRINT_OFF = new HashSet<>();
    private static final Map<UUID, Long> ARDENT_MSG = new HashMap<>();
    public static int ardentStopped;

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        try {
            onPlayerTick$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("TavernDrinks.onPlayerTick", rtshop$t);
        }
    }

    private static void onPlayerTick$safe(TickEvent.PlayerTickEvent event) {
        if (!(event.player instanceof ServerPlayer sp)) return;
        if (event.phase == TickEvent.Phase.START) {
            if (!sp.isSprinting() || !on() || !get().ardentHeatRespectsLand) return;
            MobEffect ah = effect(ARDENT);
            if (ah == null || !sp.hasEffect(ah) || ardentAllowed(sp)) return;
            sp.setSprinting(false);
            SPRINT_OFF.add(sp.getUUID());
            ardentStopped++;
            long now = sp.level().getGameTime();
            Long last = ARDENT_MSG.get(sp.getUUID());
            if (last == null || now - last >= 40 || now < last) {
                ARDENT_MSG.put(sp.getUUID(), now);
                com.rtshop.notice.Notice.send(sp, Component.translatable("rtshop.drink.ardent_denied").withStyle(ChatFormatting.RED), true);
            }
        } else if (SPRINT_OFF.remove(sp.getUUID())) {
            sp.setSprinting(true);
        }
    }

    /** 타는 열기가 지금 앞의 3×3(높이 3)을 부숴도 되는가: 부술 돌이 하나라도 이 사람이 부술 수 없는 자리에 있으면 false (모드와 같은 자리를 본다). */
    public static boolean ardentAllowed(ServerPlayer sp) {
        ServerLevel level = sp.serverLevel();
        Direction facing = sp.getDirection();
        BlockPos center = sp.blockPosition().relative(facing);
        boolean noBreak = noEscape(sp);
        for (int dy = 0; dy <= 2; dy++) {
            for (int d = -1; d <= 1; d++) {
                BlockPos pos = facing.getAxis() == Direction.Axis.Z ? center.offset(d, dy, 0) : center.offset(0, dy, d);
                BlockState st = level.getBlockState(pos);
                if (!st.is(ARDENT_BREAKABLE)) continue;
                if (noBreak || com.rtshop.raid.Raid.inArena(level, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5)) return false;
                if (!com.rtshop.land.LandEvents.mayBreakQuietly(sp, level, pos)) return false;
                if (sp.blockActionRestricted(level, pos, sp.gameMode.getGameModeForPlayer()) || !level.mayInteract(sp, pos)) return false;
            }
        }
        return true;
    }

    // ------------------------------------------------------------------ 켤 때 (모드 버스)

    @Mod.EventBusSubscriber(modid = RtShop.MODID, bus = Mod.EventBusSubscriber.Bus.MOD)
    public static final class Setup {
        private Setup() {
        }

        @SubscribeEvent
        public static void onPacks(net.minecraftforge.event.AddPackFindersEvent event) {
            if (event.getPackType() != net.minecraft.server.packs.PackType.SERVER_DATA) return;
            if (buildPack() <= 0) return;
            Path root = packDir();
            net.minecraft.server.packs.repository.Pack pack = net.minecraft.server.packs.repository.Pack.readMetaAndCreate(PACK_ID, Component.literal("RT Shop 칵테일"), true,
                    id -> new net.minecraft.server.packs.PathPackResources(id, root, true), net.minecraft.server.packs.PackType.SERVER_DATA,
                    net.minecraft.server.packs.repository.Pack.Position.TOP, net.minecraft.server.packs.repository.PackSource.BUILT_IN);
            if (pack != null) event.addRepositorySource(consumer -> consumer.accept(pack));
        }

        @SubscribeEvent
        public static void onCommonSetup(net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent event) {
            event.enqueueWork(() -> {
                if (ModList.get().isLoaded(NS)) RtShop.LOGGER.info("[rtshop] 긴 팔(에메랄드) 효과: {}", applyReach());
            });
        }
    }
}
