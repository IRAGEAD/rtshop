package com.rtshop.job;

import com.google.gson.JsonObject;
import com.rtshop.RtShop;
import net.minecraft.ChatFormatting;
import net.minecraft.core.NonNullList;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.ShapelessRecipe;
import net.minecraft.world.level.Level;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import javax.annotation.Nullable;
import java.lang.reflect.Field;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 3.87 (사용자 11-29 M-23 · M-65): 요리사의 물약 — 체력 · 마나 · 공격 × 즉시 · 지속.
 * 3.88 (사용자 11-29 12:27 · 12:30 N-13 ~ N-16 "kaleidoscope cookery 모드의 방식대로 · 재료비를 올려서 가격을 수 배 이상 · 이동 속도 증가 포션도"): 여덟 가지.
 * <ul>
 *   <li>회복 물약: 바로 ♥5 · 지속 회복 물약: 30초 동안 ♥15</li>
 *   <li>마나 물약: 바로 마나 80 · 지속 마나 물약: 30초 동안 마나 300 (Iron's Spells 마나)</li>
 *   <li>힘의 물약: 1분 동안 공격력 +20% · 지속 힘의 물약: 5분 동안 공격력 +30%</li>
 *   <li>신속의 물약: 90초 동안 이동 속도 +25% · 지속 신속의 물약: 5분 동안 이동 속도 +35% (새로)</li>
 * </ul>
 * 만드는 법: Kaleidoscope Cookery 의 육수 냄비에 물을 붓고 재료를 넣어 끓인 뒤(즉시형 30초 · 지속형 60초) 유리병으로 뜬다 (data/rtshop/recipes/cook_potion_*_stockpot.json).
 * 요리사가 아니면 이상한 물약이 떠진다 (요리사 선행 퀘스트에서 그 물약을 만들라는 목표가 있으면 그때는 제대로). 그 모드가 없을 때만 조합대 조합법(rtshop:job_shapeless, 요리사만).
 * 식품 상인의 「물약」 구분에 들어가고, 요리사가 식당 주인에게 팔면 식당 메뉴에 오른다 (Restaurant).
 */
public final class CookPotions {
    private CookPotions() {
    }

    public static final DeferredRegister<MobEffect> EFFECTS = DeferredRegister.create(ForgeRegistries.MOB_EFFECTS, RtShop.MODID);
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, RtShop.MODID);
    public static final DeferredRegister<RecipeSerializer<?>> SERIALIZERS = DeferredRegister.create(ForgeRegistries.RECIPE_SERIALIZERS, RtShop.MODID);

    // ------------------------------------------------------------------ 수치 (사용자가 고른 값)

    /** 회복 물약: 바로 채우는 체력 (10 = ♥5). */
    public static final float HEAL_NOW = 10F;
    /** 지속 회복 물약: 초마다 1 × 30초 = 30 (♥15). */
    public static final float HEAL_PER_SECOND = 1.0F;
    public static final int HEAL_TICKS = 30 * 20;
    /** 마나 물약 80, 지속 마나 물약: 초마다 10 × 30초 = 300. */
    public static final float MANA_NOW = 80F, MANA_PER_SECOND = 10F;
    public static final int MANA_TICKS = 30 * 20;
    /** 힘의 물약: 공격력 +20% (1분) · 지속 힘의 물약: +30% (5분). MULTIPLY_TOTAL, 단계(0 · 1)마다 따로 정한 값. */
    public static final double MIGHT_BONUS_NOW = 0.20, MIGHT_BONUS_LONG = 0.30;
    public static final int MIGHT_NOW_TICKS = 60 * 20, MIGHT_LONG_TICKS = 300 * 20;
    /** 신속의 물약: 이동 속도 +25% (90초) · 지속 신속의 물약: +35% (5분). */
    public static final double SWIFT_BONUS_NOW = 0.25, SWIFT_BONUS_LONG = 0.35;
    public static final int SWIFT_NOW_TICKS = 90 * 20, SWIFT_LONG_TICKS = 300 * 20;
    /** 육수 냄비에서 끓는 시간 (틱): 즉시형 30초 · 지속형 60초. */
    public static final int BREW_NOW_TICKS = 30 * 20, BREW_LONG_TICKS = 60 * 20;

    // ------------------------------------------------------------------ 효과

    /** 지속 회복: 1초마다 체력을 조금씩. */
    public static final class Mending extends MobEffect {
        public Mending() {
            super(MobEffectCategory.BENEFICIAL, 0xE8505B);
        }

        @Override
        public void applyEffectTick(LivingEntity e, int amp) {
            if (e.getHealth() < e.getMaxHealth()) e.heal(HEAL_PER_SECOND * (amp + 1));
        }

        @Override
        public boolean isDurationEffectTick(int duration, int amp) {
            return duration % 20 == 0;
        }
    }

    /** 지속 마나: 1초마다 마나를 조금씩 (Iron's Spells 가 없으면 아무 일도 없음). */
    public static final class ManaFlow extends MobEffect {
        public ManaFlow() {
            super(MobEffectCategory.BENEFICIAL, 0x4F7BE8);
        }

        @Override
        public void applyEffectTick(LivingEntity e, int amp) {
            if (e instanceof ServerPlayer sp) com.rtshop.compat.SpellMana.restore(sp, MANA_PER_SECOND * (amp + 1));
        }

        @Override
        public boolean isDurationEffectTick(int duration, int amp) {
            return duration % 20 == 0;
        }
    }

    /** 단계마다 따로 정한 값을 주는 효과 (0단계 = 즉시형 물약, 1단계 = 지속형): 힘 · 신속. */
    public static class Tiered extends MobEffect {
        private final double now, lasting;

        public Tiered(int color, double now, double lasting) {
            super(MobEffectCategory.BENEFICIAL, color);
            this.now = now;
            this.lasting = lasting;
        }

        @Override
        public double getAttributeModifierValue(int amp, AttributeModifier mod) {
            return amp <= 0 ? now : lasting;
        }
    }

    /** 힘: 공격력 +20% (0단계) · +30% (1단계). */
    public static final class Might extends Tiered {
        public Might() {
            super(0xE89A3C, MIGHT_BONUS_NOW, MIGHT_BONUS_LONG);
        }
    }

    /** 신속: 이동 속도 +25% (0단계) · +35% (1단계). */
    public static final class Swiftness extends Tiered {
        public Swiftness() {
            super(0x3FC8A8, SWIFT_BONUS_NOW, SWIFT_BONUS_LONG);
        }
    }

    public static final RegistryObject<MobEffect> MENDING = EFFECTS.register("cook_mending", Mending::new);
    public static final RegistryObject<MobEffect> MANA_FLOW = EFFECTS.register("cook_mana_flow", ManaFlow::new);
    public static final RegistryObject<MobEffect> MIGHT = EFFECTS.register("cook_might", () -> new Might()
            .addAttributeModifier(Attributes.ATTACK_DAMAGE, "6b1f4c2e-8a3d-4f6e-9c21-87d4e5a3b187", MIGHT_BONUS_NOW, AttributeModifier.Operation.MULTIPLY_TOTAL));
    public static final RegistryObject<MobEffect> SWIFTNESS = EFFECTS.register("cook_swiftness", () -> new Swiftness()
            .addAttributeModifier(Attributes.MOVEMENT_SPEED, "a4c2e8f1-3b7d-4e9a-8c16-5d2f7b9e1a64", SWIFT_BONUS_NOW, AttributeModifier.Operation.MULTIPLY_TOTAL));

    // ------------------------------------------------------------------ 물약 아이템

    public enum Kind {HEALTH, MANA, MIGHT, SWIFT}

    public static final class PotionItem extends Item {
        public final Kind kind;
        public final boolean lasting;

        public PotionItem(Kind kind, boolean lasting) {
            super(new Item.Properties().stacksTo(16).rarity(lasting ? Rarity.UNCOMMON : Rarity.COMMON));
            this.kind = kind;
            this.lasting = lasting;
        }

        @Override
        public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
            try {
                return finishUsingItem$safe(stack, level, entity);
            } catch (Throwable rtshop$t) {
                com.rtshop.util.Safe.report("CookPotions.finishUsingItem", rtshop$t);
                return stack;
            }
        }

        private ItemStack finishUsingItem$safe(ItemStack stack, Level level, LivingEntity entity) {
            if (!level.isClientSide) drink(entity, kind, lasting);
            if (entity instanceof ServerPlayer sp) sp.awardStat(Stats.ITEM_USED.get(this));
            if (entity instanceof Player pl && !pl.getAbilities().instabuild) {
                stack.shrink(1);
                ItemStack bottle = new ItemStack(Items.GLASS_BOTTLE);
                if (stack.isEmpty()) return bottle;
                if (!pl.getInventory().add(bottle)) pl.drop(bottle, false);
            }
            return stack;
        }

        @Override
        public int getUseDuration(ItemStack stack) {
            return 32;
        }

        @Override
        public UseAnim getUseAnimation(ItemStack stack) {
            return UseAnim.DRINK;
        }

        @Override
        public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            try {
                return use$safe(level, player, hand);
            } catch (Throwable rtshop$t) {
                com.rtshop.util.Safe.report("CookPotions.use", rtshop$t);
                return InteractionResultHolder.pass(player.getItemInHand(hand));
            }
        }

        private InteractionResultHolder<ItemStack> use$safe(Level level, Player player, InteractionHand hand) {
            return ItemUtils.startUsingInstantly(level, player, hand);
        }

        @Override
        public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tip, TooltipFlag flag) {
            String k = "item.rtshop.cook_potion." + kind.name().toLowerCase(java.util.Locale.ROOT) + (lasting ? ".lasting" : ".now");
            tip.add(Component.translatable(k).withStyle(ChatFormatting.BLUE));
            tip.add(Component.translatable("item.rtshop.cook_potion.made").withStyle(ChatFormatting.GRAY));
        }
    }

    /** 마신 효과. */
    public static void drink(LivingEntity e, Kind kind, boolean lasting) {
        switch (kind) {
            case HEALTH -> {
                if (lasting) e.addEffect(new MobEffectInstance(MENDING.get(), HEAL_TICKS, 0));
                else e.heal(HEAL_NOW);
            }
            case MANA -> {
                if (lasting) e.addEffect(new MobEffectInstance(MANA_FLOW.get(), MANA_TICKS, 0));
                else if (e instanceof ServerPlayer sp) com.rtshop.compat.SpellMana.restore(sp, MANA_NOW);
            }
            case MIGHT -> e.addEffect(new MobEffectInstance(MIGHT.get(), lasting ? MIGHT_LONG_TICKS : MIGHT_NOW_TICKS, lasting ? 1 : 0));
            case SWIFT -> e.addEffect(new MobEffectInstance(SWIFTNESS.get(), lasting ? SWIFT_LONG_TICKS : SWIFT_NOW_TICKS, lasting ? 1 : 0));
        }
    }

    public static final RegistryObject<Item> HEALTH = ITEMS.register("cook_potion_health", () -> new PotionItem(Kind.HEALTH, false));
    public static final RegistryObject<Item> HEALTH_LASTING = ITEMS.register("cook_potion_health_lasting", () -> new PotionItem(Kind.HEALTH, true));
    public static final RegistryObject<Item> MANA = ITEMS.register("cook_potion_mana", () -> new PotionItem(Kind.MANA, false));
    public static final RegistryObject<Item> MANA_LASTING = ITEMS.register("cook_potion_mana_lasting", () -> new PotionItem(Kind.MANA, true));
    public static final RegistryObject<Item> MIGHT_NOW = ITEMS.register("cook_potion_might", () -> new PotionItem(Kind.MIGHT, false));
    public static final RegistryObject<Item> MIGHT_LASTING = ITEMS.register("cook_potion_might_lasting", () -> new PotionItem(Kind.MIGHT, true));
    public static final RegistryObject<Item> SWIFT_NOW = ITEMS.register("cook_potion_swift", () -> new PotionItem(Kind.SWIFT, false));
    public static final RegistryObject<Item> SWIFT_LASTING = ITEMS.register("cook_potion_swift_lasting", () -> new PotionItem(Kind.SWIFT, true));

    public static List<RegistryObject<Item>> all() {
        return List.of(HEALTH, HEALTH_LASTING, MANA, MANA_LASTING, MIGHT_NOW, MIGHT_LASTING, SWIFT_NOW, SWIFT_LASTING);
    }

    /** 요리사의 물약인가. */
    public static boolean is(ItemStack s) {
        return s != null && !s.isEmpty() && s.getItem() instanceof PotionItem;
    }

    // ------------------------------------------------------------------ 직업 조합법

    /** 조합대 조합법 + 이 직업만 (rtshop:job_shapeless, JSON 에 "job"). */
    public static final class JobShapeless extends ShapelessRecipe {
        public final String job;

        public JobShapeless(ResourceLocation id, String group, net.minecraft.world.item.crafting.CraftingBookCategory cat, ItemStack result,
                            NonNullList<Ingredient> ings, String job) {
            super(id, group, cat, result, ings);
            this.job = job == null ? "" : job;
        }

        @Override
        public boolean matches(CraftingContainer inv, Level level) {
            if (!super.matches(inv, level)) return false;
            if (level.isClientSide || job.isEmpty()) return true;   // 화면 쪽은 서버가 정한 결과를 받는다
            Player p = crafter(inv);
            ItemStack out = getResultItem(level.registryAccess());
            if (p instanceof ServerPlayer sp && allowed(sp, job, out)) return true;
            if (p instanceof ServerPlayer sp) refuse(sp, job);
            return false;
        }

        @Override
        public RecipeSerializer<?> getSerializer() {
            return JOB_SHAPELESS.get();
        }
    }

    public static final class JobShapelessSerializer implements RecipeSerializer<JobShapeless> {
        @Override
        public JobShapeless fromJson(ResourceLocation id, JsonObject json) {
            ShapelessRecipe base = RecipeSerializer.SHAPELESS_RECIPE.fromJson(id, json);
            return new JobShapeless(id, base.getGroup(), base.category(), base.getResultItem(RegistryAccess.EMPTY), base.getIngredients(),
                    GsonHelper.getAsString(json, "job", ""));
        }

        @Override
        public JobShapeless fromNetwork(ResourceLocation id, FriendlyByteBuf buf) {
            ShapelessRecipe base = RecipeSerializer.SHAPELESS_RECIPE.fromNetwork(id, buf);
            String job = buf.readUtf(64);
            return new JobShapeless(id, base.getGroup(), base.category(), base.getResultItem(RegistryAccess.EMPTY), base.getIngredients(), job);
        }

        @Override
        public void toNetwork(FriendlyByteBuf buf, JobShapeless r) {
            RecipeSerializer.SHAPELESS_RECIPE.toNetwork(buf, r);
            buf.writeUtf(r.job, 64);
        }
    }

    public static final RegistryObject<RecipeSerializer<JobShapeless>> JOB_SHAPELESS = SERIALIZERS.register("job_shapeless", JobShapelessSerializer::new);

    /** 이 사람이 이 직업 조합법을 쓸 수 있는가: 그 직업이거나, 그것을 만들라는 퀘스트 목표가 남았거나. */
    public static boolean allowed(ServerPlayer p, String job, ItemStack out) {
        if (Jobs.has(p, job) || p.isCreative()) return true;
        ItemStack one = out.copyWithCount(1);
        return com.rtshop.quest.QuestManager.wantsMade(p, one);
    }

    private static final Map<UUID, Long> LAST_REFUSE = new ConcurrentHashMap<>();

    private static void refuse(ServerPlayer p, String job) {
        long now = p.level().getGameTime();
        Long last = LAST_REFUSE.get(p.getUUID());
        if (last != null && now - last < 60 && now >= last) return;
        LAST_REFUSE.put(p.getUUID(), now);
        JobConfig.JobDef d = JobConfig.get().jobs.get(job);
        String name = d == null ? job : com.rtshop.story.StoryText.t(p, d.name);
        p.displayClientMessage(Component.translatable("rtshop.cook.job_recipe", name).withStyle(ChatFormatting.RED), true);
    }

    // ------------------------------------------------------------------ 조합하는 사람 찾기 (리플렉션 — 이름 대신 필드의 종류로)

    private static final Map<Class<?>, Field> MENU_FIELD = new HashMap<>(), PLAYER_FIELD = new HashMap<>();

    /** 조합 칸을 연 사람 (조합대 · 가방의 2×2 칸). 모르면 null (자동 조합기 등 — 그때는 만들 수 없다). */
    @Nullable
    public static Player crafter(CraftingContainer inv) {
        try {
            Object menu = fieldOf(inv, AbstractContainerMenu.class, MENU_FIELD);
            if (menu == null) return null;
            Object p = fieldOf(menu, Player.class, PLAYER_FIELD);
            return p instanceof Player pl ? pl : null;
        } catch (Throwable t) {
            return null;
        }
    }

    private static synchronized Object fieldOf(Object o, Class<?> type, Map<Class<?>, Field> cache) throws IllegalAccessException {
        Class<?> c = o.getClass();
        Field f = cache.get(c);
        if (f == null && !cache.containsKey(c)) {
            for (Class<?> k = c; k != null && k != Object.class && f == null; k = k.getSuperclass()) {
                for (Field x : k.getDeclaredFields()) {
                    if (!java.lang.reflect.Modifier.isStatic(x.getModifiers()) && type.isAssignableFrom(x.getType())) {
                        x.setAccessible(true);
                        f = x;
                        break;
                    }
                }
            }
            cache.put(c, f);
        }
        return f == null ? null : f.get(o);
    }

    public static void register(IEventBus bus) {
        EFFECTS.register(bus);
        ITEMS.register(bus);
        SERIALIZERS.register(bus);
    }
}
