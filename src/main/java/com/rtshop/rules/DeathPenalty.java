package com.rtshop.rules;

import com.rtshop.RtShop;
import com.rtshop.economy.EconomyConfig;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;

/**
 * 3.88 데스 페널티 (사용자 11-29 13:08 N-17 "은행에 돈을 입금해 놓고 죽음을 이동 용도로 남용하는 것을 막기 위한", 14:20 "다"):
 * <ul>
 * <li>쓰러졌다가 다시 일어나면 5분 동안 「부활 후유증」: 최대 체력 −30% · 이동 속도 −20%. 우유로는 낫지 않는다.</li>
 * <li>이야기의 보스와 싸우다 쓰러진 경우는 뺀다 (Gold 를 잃지 않는 경우와 같다). 레이드 안에서는 원래 죽지 않는다 (관전 상태).</li>
 * <li>잡화 상인이 「부활 회복약」을 판다 (5,000 G, 귀가권 · 성 이동권과 같은 값 — 죽어서 돌아온 뒤 약을 사 먹는 것이 표보다 싸지 않게): 마시면 후유증이 바로 낫는다.</li>
 * </ul>
 * 설정: economy.json 의 revivalSickness · revivalSicknessSeconds.
 */
@Mod.EventBusSubscriber(modid = RtShop.MODID)
public final class DeathPenalty {
    private DeathPenalty() {
    }

    public static final DeferredRegister<MobEffect> EFFECTS = DeferredRegister.create(ForgeRegistries.MOB_EFFECTS, RtShop.MODID);
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, RtShop.MODID);

    /** 최대 체력 −30% · 이동 속도 −20% (곱하기). */
    public static final double HEALTH_CUT = 0.30, SPEED_CUT = 0.20;
    /** 다시 일어날 때 후유증을 줄지 적어 두는 자리 (PlayerPersisted 안: 다시 태어날 때 새 몸으로 옮겨진다). */
    static final String TAG = "rtshopReviveSick";

    /** 부활 후유증: 해로운 효과, 우유로는 낫지 않는다. */
    public static final class Sickness extends MobEffect {
        public Sickness() {
            super(MobEffectCategory.HARMFUL, 0x5B4A66);
        }

        @Override
        public List<ItemStack> getCurativeItems() {
            return new ArrayList<>();
        }
    }

    public static final RegistryObject<MobEffect> SICKNESS = EFFECTS.register("revival_sickness", () -> new Sickness()
            .addAttributeModifier(Attributes.MAX_HEALTH, "c3d1a7e2-5b4f-4a8e-9f61-2d7b8e4c3a91", -HEALTH_CUT, AttributeModifier.Operation.MULTIPLY_TOTAL)
            .addAttributeModifier(Attributes.MOVEMENT_SPEED, "e8a2b6d4-1c3f-4e7a-8b59-6f2d9c1a4e73", -SPEED_CUT, AttributeModifier.Operation.MULTIPLY_TOTAL));

    /** 부활 회복약: 마시면 부활 후유증이 바로 낫는다. 후유증이 없으면 마셔지지 않는다. */
    public static final class Remedy extends Item {
        public Remedy() {
            super(new Item.Properties().stacksTo(16).rarity(Rarity.UNCOMMON));
        }

        @Override
        public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            try {
                return use$safe(level, player, hand);
            } catch (Throwable rtshop$t) {
                com.rtshop.util.Safe.report("DeathPenalty.use", rtshop$t);
                return InteractionResultHolder.pass(player.getItemInHand(hand));
            }
        }

        private InteractionResultHolder<ItemStack> use$safe(Level level, Player player, InteractionHand hand) {
            if (!player.hasEffect(SICKNESS.get())) {
                if (!level.isClientSide) player.displayClientMessage(Component.translatable("rtshop.revival.not_sick").withStyle(ChatFormatting.GRAY), true);
                return InteractionResultHolder.fail(player.getItemInHand(hand));
            }
            return ItemUtils.startUsingInstantly(level, player, hand);
        }

        @Override
        public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
            try {
                return finishUsingItem$safe(stack, level, entity);
            } catch (Throwable rtshop$t) {
                com.rtshop.util.Safe.report("DeathPenalty.finishUsingItem", rtshop$t);
                return stack;
            }
        }

        private ItemStack finishUsingItem$safe(ItemStack stack, Level level, LivingEntity entity) {
            if (!level.isClientSide && entity.hasEffect(SICKNESS.get())) {
                entity.removeEffect(SICKNESS.get());
                level.playSound(null, entity.getX(), entity.getY(), entity.getZ(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.4F, 1.6F);
                if (entity instanceof ServerPlayer sp) {
                    com.rtshop.notice.Notice.send(sp, Component.translatable("rtshop.revival.cured").withStyle(ChatFormatting.GREEN));
                    curedForTest++;
                }
            }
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
        public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tip, TooltipFlag flag) {
            tip.add(Component.translatable("item.rtshop.revival_remedy.tip").withStyle(ChatFormatting.BLUE));
            tip.add(Component.translatable("item.rtshop.revival_remedy.tip2", Math.round(HEALTH_CUT * 100), Math.round(SPEED_CUT * 100))
                    .withStyle(ChatFormatting.GRAY));
        }
    }

    public static final RegistryObject<Item> REMEDY = ITEMS.register("revival_remedy", Remedy::new);

    public static int curedForTest, appliedForTest;

    public static void register(IEventBus bus) {
        EFFECTS.register(bus);
        ITEMS.register(bus);
    }

    /** 이 죽음에 후유증을 줄 것인가: 설정이 켜져 있고, 이야기 보스전이 아니다. */
    public static boolean counts(ServerPlayer sp) {
        return EconomyConfig.get().revivalSickness && !com.rtshop.story.BossRetry.inStoryFight(sp, null);
    }

    /** 쓰러질 때: 후유증을 줄지 적어 둔다 (다른 모드가 죽음을 막으면 여기까지 오지 않는다). */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDeath(LivingDeathEvent e) {
        try {
            onDeath$safe(e);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("DeathPenalty.onDeath", rtshop$t);
        }
    }

    private static void onDeath$safe(LivingDeathEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer sp) || sp instanceof FakePlayer) return;
        if (!counts(sp)) return;
        CompoundTag keep = sp.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        keep.putBoolean(TAG, true);
        sp.getPersistentData().put(Player.PERSISTED_NBT_TAG, keep);
    }

    /** 다시 일어날 때: 적어 둔 것이 있으면 후유증. (엔드에서 돌아오는 것은 죽음이 아니다) */
    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent e) {
        try {
            onRespawn$safe(e);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("DeathPenalty.onRespawn", rtshop$t);
        }
    }

    private static void onRespawn$safe(PlayerEvent.PlayerRespawnEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer sp) || e.isEndConquered()) return;
        CompoundTag keep = sp.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        if (!keep.getBoolean(TAG)) return;
        keep.remove(TAG);
        sp.getPersistentData().put(Player.PERSISTED_NBT_TAG, keep);
        apply(sp);
    }

    /** 후유증을 준다 (시험에서도 부른다). */
    public static void apply(ServerPlayer sp) {
        int sec = EconomyConfig.get().revivalSicknessSeconds;
        sp.addEffect(new MobEffectInstance(SICKNESS.get(), sec * 20, 0, false, true, true));
        if (sp.getHealth() > sp.getMaxHealth()) sp.setHealth(sp.getMaxHealth());
        appliedForTest++;
        Component time = sec % 60 == 0 ? Component.translatable("rtshop.revival.minutes", sec / 60) : Component.translatable("rtshop.revival.seconds", sec);   // 화면 쪽에서 옮긴다
        com.rtshop.notice.Notice.send(sp, Component.translatable("rtshop.revival.sick", time, Math.round(HEALTH_CUT * 100), Math.round(SPEED_CUT * 100))
                .withStyle(ChatFormatting.RED));
    }
}
