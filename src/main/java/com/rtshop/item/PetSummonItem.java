package com.rtshop.item;

import com.rtshop.gacha.Gacha;
import com.rtshop.land.Mounts;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.registries.ForgeRegistries;

import javax.annotation.Nullable;
import java.util.List;
import java.util.UUID;

/**
 * 펫 소환권: 쓰면 그 자리에 펫이 나에게 길들여진 채로 나타난다. NBT "entity" = 엔티티 ID.
 * 3.94.19 (PT-2, 사용자 12-06 09:23 "펫 넣어 두기 기능을 만들어줘."): 웅크린 채 종이를 들고 내 펫을 우클릭하면 그 펫이 소환권에 들어간다 ({@link PetStore}).
 * 넣어 둔 소환권은 {@link #STORED} 에 펫의 저장 자료를 가지고, 쓰면 같은 펫(이름 · 체력 · 장비 · 펫 가방 · 효과)이 그대로 나온다.
 */
public class PetSummonItem extends Item {
    public PetSummonItem(Properties props) {
        super(props);
    }

    public static String entityOf(ItemStack s) {
        return s.hasTag() ? s.getTag().getString("entity") : "";
    }

    /** 3.94.19 (PT-2): 넣어 둔 펫의 저장 자료 (엔티티 NBT, "id" 포함). */
    public static final String STORED = "stored_pet";
    /** 3.94.19 (PT-2): 펫을 넣어 둔 사람 — 다른 사람이 이 소환권을 쓰면 그 모드의 주인도 새로 정한다. */
    public static final String STORED_BY = "stored_by";

    /** 펫을 넣어 둔 소환권인가. */
    public static boolean stored(ItemStack s) {
        return s.hasTag() && s.getTag().contains(STORED, Tag.TAG_COMPOUND);
    }

    /** 넣어 둔 펫의 이름표 이름 (없으면 null). */
    @Nullable
    public static Component storedCustomName(ItemStack s) {
        if (!stored(s)) return null;
        CompoundTag d = s.getTag().getCompound(STORED);
        if (!d.contains("CustomName", Tag.TAG_STRING)) return null;
        try {
            return Component.Serializer.fromJson(d.getString("CustomName"));
        } catch (Exception e) {
            return null;
        }
    }

    /** 저장 자료의 최대 체력 (속성의 기본값과 수정치로, 모르면 0). */
    static float maxHealth(CompoundTag d) {
        ListTag attrs = d.getList("Attributes", Tag.TAG_COMPOUND);
        for (int i = 0; i < attrs.size(); i++) {
            CompoundTag a = attrs.getCompound(i);
            if (!"minecraft:generic.max_health".equals(a.getString("Name"))) continue;
            double base = a.getDouble("Base"), add = 0, mulBase = 0, mulTotal = 1;
            ListTag mods = a.getList("Modifiers", Tag.TAG_COMPOUND);
            for (int j = 0; j < mods.size(); j++) {
                CompoundTag m = mods.getCompound(j);
                double v = m.getDouble("Amount");
                switch (m.getInt("Operation")) {
                    case 0 -> add += v;
                    case 1 -> mulBase += v;
                    default -> mulTotal *= 1 + v;
                }
            }
            double withAdd = base + add;
            return (float) ((withAdd + withAdd * mulBase) * mulTotal);
        }
        return 0;
    }

    private static String num(float v) {
        float r = Math.round(v * 10) / 10f;
        return r == (int) r ? String.valueOf((int) r) : String.valueOf(r);
    }

    @Override
    public Component getName(ItemStack stack) {
        String id = entityOf(stack);
        if (id.isEmpty()) {
            return super.getName(stack);
        }
        Component custom = storedCustomName(stack);
        return Component.translatable("item.rtshop.pet_summon.named", custom != null ? custom : Gacha.petName(id));
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return true;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tip, TooltipFlag flag) {
        if (stored(stack)) {
            CompoundTag d = stack.getTag().getCompound(STORED);
            Component type = Gacha.petName(entityOf(stack));
            Component custom = storedCustomName(stack);
            Component who = custom == null ? type : Component.empty().append(custom).append(" (").append(type).append(")");
            tip.add(Component.translatable("item.rtshop.pet_summon.stored", who).withStyle(ChatFormatting.GOLD));
            if (d.contains("Health", Tag.TAG_ANY_NUMERIC)) {
                float hp = d.getFloat("Health"), max = Math.max(maxHealth(d), hp);
                if (max > 0) tip.add(Component.translatable("item.rtshop.pet_summon.stored_health", num(hp), num(max)).withStyle(ChatFormatting.GRAY));
            }
            tip.add(Component.translatable("item.rtshop.pet_summon.stored_tip").withStyle(ChatFormatting.GRAY));
        } else {
            tip.add(Component.translatable("item.rtshop.pet_summon.tip").withStyle(ChatFormatting.GRAY));
        }
        tip.add(Component.translatable("item.rtshop.pet_summon.store_tip").withStyle(ChatFormatting.DARK_GRAY));
    }

    /** 펫을 소환해 주인으로 길들인다. 성공하면 그 엔티티, 실패하면 null. */
    /** 3.84: 뽑기로 부른 펫에 붙이는 태그. */
    public static final String PET_TAG = "rtshop_pet";

    /** 점검용: 마지막으로 소환권으로 부른 펫. */
    public static volatile Entity lastForTest;

    public static Entity summon(ServerPlayer p, ItemStack stack, Vec3 at) {
        if (stored(stack)) {
            return restore(p, stack, at);   // 3.94.19 (PT-2): 넣어 둔 펫은 그대로
        }
        EntityType<?> type = ForgeRegistries.ENTITY_TYPES.getValue(ResourceLocation.tryParse(entityOf(stack)));
        if (type == null || !(p.level() instanceof ServerLevel level)) {
            return null;
        }
        Entity e = type.create(level);
        if (e == null) {
            return null;
        }
        e.moveTo(at.x, at.y, at.z, p.getYRot() + 180, 0);
        e.addTag(PET_TAG);   // 3.84: 뽑기로 부른 펫 — 마을의 생물 금지(land/ZoneCreatures)에서 빠진다
        // 3.94.10 (MT-1): 부른 사람을 적어 둔다 — 그 모드가 주인을 제 방식으로 적어도 마을 · 남의 땅에서 내 펫으로 알아보고 타거나 끌 수 있게 (land/Mounts)
        e.getPersistentData().putUUID(com.rtshop.land.Mounts.OWNER_KEY, p.getUUID());
        if (e instanceof Mob m) {
            m.finalizeSpawn(level, level.getCurrentDifficultyAt(BlockPos.containing(at)), MobSpawnType.SPAWN_EGG, null, null);
            m.setPersistenceRequired();
        }
        if (e instanceof TamableAnimal t) {
            t.tame(p);
            t.setOrderedToSit(false);
        }
        level.addFreshEntityWithPassengers(e);
        if (!(e instanceof TamableAnimal)) {
            tameOther(e, p);
        }
        return e;
    }

    /**
     * 3.94.19 (PT-2): 넣어 둔 펫을 다시 부른다. 저장 자료를 그대로 읽으므로 이름 · 체력 · 무늬 · 장비 · 펫 가방 · 효과가 그대로다
     * (새로 부를 때처럼 finalizeSpawn 을 하지 않는다 — 무늬 · 장비를 새로 뽑지 않게).
     * 서 있게 하고, 소환권을 남에게 받았으면 부른 사람을 새 주인으로 길들인다. 같은 펫이 이미 세계에 있으면(창작 모드로 복사한 소환권) 새 UUID.
     */
    public static Entity restore(ServerPlayer p, ItemStack stack, Vec3 at) {
        if (!(p.level() instanceof ServerLevel level)) {
            return null;
        }
        CompoundTag data = stack.getTag().getCompound(STORED).copy();
        if (!data.contains("id", Tag.TAG_STRING)) {
            data.putString("id", entityOf(stack));
        }
        Entity e = EntityType.create(data, level).orElse(null);
        if (e == null) {
            return null;
        }
        e.moveTo(at.x, at.y, at.z, p.getYRot() + 180, 0);
        e.setDeltaMovement(Vec3.ZERO);
        e.fallDistance = 0;
        e.clearFire();
        e.addTag(PET_TAG);
        e.getPersistentData().putUUID(Mounts.OWNER_KEY, p.getUUID());
        boolean sameOwner = stack.getTag().hasUUID(STORED_BY) && p.getUUID().equals(stack.getTag().getUUID(STORED_BY));
        if (e instanceof Mob m) {
            m.setPersistenceRequired();
        }
        if (e instanceof TamableAnimal t) {
            if (!p.getUUID().equals(t.getOwnerUUID())) {
                t.tame(p);
            }
            t.setOrderedToSit(false);
            t.setInSittingPose(false);
        } else if (e instanceof AbstractHorse h && !p.getUUID().equals(h.getOwnerUUID())) {
            h.tameWithName(p);
        }
        // 체력은 넣어 둘 때 그대로 — 바닐라 늑대는 불러올 때 길들임(setTame)이 체력을 20 으로 채운다 (넣었다 꺼내 다 낫지 않게)
        if (e instanceof LivingEntity le && data.contains("Health", Tag.TAG_ANY_NUMERIC) && data.getFloat("Health") > 0) {
            le.setHealth(Math.min(data.getFloat("Health"), le.getMaxHealth()));
        }
        if (level.getEntity(e.getUUID()) != null) {
            e.setUUID(UUID.randomUUID());
        }
        if (!level.addFreshEntity(e)) {
            e.setUUID(UUID.randomUUID());
            if (!level.addFreshEntity(e)) {
                return null;
            }
        }
        try {   // 세계에 나온 뒤에는 무슨 일이 있어도 펫을 돌려준다 (소환권이 남아 펫이 둘이 되지 않게)
            if (!(e instanceof TamableAnimal) && !(e instanceof AbstractHorse) && !sameOwner) {
                tameOther(e, p);
            }
            level.sendParticles(ParticleTypes.POOF, e.getX(), e.getY() + e.getBbHeight() / 2, e.getZ(), 12,
                    e.getBbWidth() / 2, e.getBbHeight() / 3, e.getBbWidth() / 2, 0.02);
            level.playSound(null, e.getX(), e.getY(), e.getZ(), SoundEvents.BUNDLE_DROP_CONTENTS, SoundSource.PLAYERS, 1f, 1f);
        } catch (Throwable t) {
            com.rtshop.RtShop.LOGGER.warn("[rtshop] 넣어 둔 펫 {} 을(를) 꺼낸 뒤 마무리하지 못했습니다: {}", e.getType(), t.toString());
        }
        return e;
    }

    /** 탈것 (말 종류, Fantasy Mounts 의 FantasyBeast 등): 그 모드의 길들이기 메서드를 찾아 부른다. */
    public static boolean tameOther(Entity e, ServerPlayer p) {
        if (e instanceof net.minecraft.world.entity.animal.horse.AbstractHorse h) {
            h.tameWithName(p);
            return true;
        }
        for (String name : new String[]{"tameBy", "tameWithName", "setTamedBy", "tame", "giveTo"}) {
            for (java.lang.reflect.Method m : e.getClass().getMethods()) {
                if (m.getName().equals(name) && m.getParameterCount() == 1
                        && m.getParameterTypes()[0].isAssignableFrom(ServerPlayer.class)) {
                    try {
                        m.invoke(e, p);
                        return true;
                    } catch (Exception ex) {
                        com.rtshop.RtShop.LOGGER.warn("[rtshop] {} 을(를) 길들이지 못했습니다: {}", e.getType(), ex.toString());
                    }
                }
            }
        }
        return false;
    }

    private static InteractionResult use(ServerPlayer p, ItemStack stack, Vec3 at) {
        boolean back = stored(stack);
        Entity e = summon(p, stack, at);
        if (e == null) {
            com.rtshop.notice.Notice.send(p, Component.translatable("rtshop.gacha.pet_fail").withStyle(ChatFormatting.RED));
            return InteractionResult.FAIL;
        }
        if (!p.getAbilities().instabuild) {
            stack.shrink(1);   // 펫이 나왔으면 먼저 소환권을 쓴다
        }
        lastForTest = e;
        com.rtshop.notice.Notice.send(p, Component.translatable(back ? "rtshop.pet.returned" : "rtshop.gacha.pet_summoned", e.getDisplayName())
                .withStyle(ChatFormatting.GREEN));
        return InteractionResult.CONSUME;
    }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        try {
            return useOn$safe(ctx);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("PetSummonItem.useOn", rtshop$t);
            return InteractionResult.PASS;
        }
    }

    private InteractionResult useOn$safe(UseOnContext ctx) {
        if (ctx.getLevel().isClientSide() || !(ctx.getPlayer() instanceof ServerPlayer sp)) {
            return InteractionResult.SUCCESS;
        }
        BlockPos pos = ctx.getClickedPos().relative(ctx.getClickedFace());
        return use(sp, ctx.getItemInHand(), Vec3.atBottomCenterOf(pos));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        try {
            return use$safe(level, player, hand);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("PetSummonItem.use", rtshop$t);
            return InteractionResultHolder.pass(player.getItemInHand(hand));
        }
    }

    private InteractionResultHolder<ItemStack> use$safe(Level level, Player player, InteractionHand hand) {
        ItemStack s = player.getItemInHand(hand);
        if (level.isClientSide() || !(player instanceof ServerPlayer sp)) {
            return InteractionResultHolder.success(s);
        }
        Vec3 at = sp.position().add(sp.getLookAngle().multiply(1.5, 0, 1.5));
        InteractionResult r = use(sp, s, at);
        return r == InteractionResult.FAIL ? InteractionResultHolder.fail(s) : InteractionResultHolder.consume(s);
    }
}
