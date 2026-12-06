package com.rtshop.item;

import com.rtshop.RtShop;
import com.rtshop.land.Mounts;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.items.ItemHandlerHelper;
import net.minecraftforge.registries.ForgeRegistries;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.util.Locale;
import java.util.UUID;

/**
 * 3.94.19 (PT-2, 사용자 12-06 09:16 "펫을 보관하거나 보이지 않게 하는 방법이 있어?" → 09:23 "펫 넣어 두기 기능을 만들어줘."):
 * 웅크린 채 종이를 들고 내 펫을 우클릭하면 그 펫이 펫 소환권에 들어가 가방으로 온다 (종이 한 장이 소환권이 된다, 가방이 차면 발밑에).
 * 그 소환권을 쓰면 같은 펫이 그대로 나온다 ({@link PetSummonItem#restore}).
 * <ul>
 *   <li>빈 손으로 웅크려 우클릭하는 것은 쓰지 않는다: 햄스터(Adorable Hamster Pets)의 볼주머니, 탈것 · 용 모드의 가방이 이미 쓴다.
 *       종이로 하는 펫의 동작은 없어 겹치지 않는다.</li>
 *   <li>펫 = 길들인 동물(TamableAnimal) · 길들인 말 종류 · 펫 소환권으로 부른 것(Fantasy Mounts 의 탈것 등). 주인이 나인 것만.</li>
 *   <li>마법으로 불러낸 것(아이언의 주문서 · 이름에 summon)은 넣지 않는다 — 시간이 지나면 사라질 것이 소환권으로 남는다.</li>
 *   <li>누가 타고 있으면 · 빈사 상태(PvP 의 펫 보호)면 넣지 않는다. 묶은 끈은 그 자리에 떨어지고, 펫이 태운 생물은 내린다.</li>
 * </ul>
 */
@Mod.EventBusSubscriber(modid = RtShop.MODID)
public final class PetStore {
    private PetStore() {
    }

    /** 넣어 둘 때 드는 것: 종이 한 장이 펫 소환권이 된다. */
    public static boolean storeItem(ItemStack s) {
        return s.is(Items.PAPER);
    }

    /** 소환권 하나에 담는 펫 자료의 크기 한도 (바이트) — 펫 가방이 아주 무거우면 막는다 (가방 화면 · 패킷이 너무 커지지 않게). 점검에서 바꾼다. */
    public static int maxBytes = 1_000_000;

    /** 점검용: 넣어 둔 수. */
    public static volatile int storedForTest;

    public enum Check { OK, NOT_PET, NOT_YOURS, RIDDEN, DOWNED }

    /** 저장 자료에서 빼는 것: 자리 · 움직임 · 끈 · 태운 것 (다시 부르는 자리에서 새로). */
    private static final String[] DROP_KEYS = {"Pos", "Motion", "Rotation", "FallDistance", "Fire", "Air", "OnGround", "PortalCooldown",
            "Passengers", "Leash", "SleepingX", "SleepingY", "SleepingZ"};

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onEntityInteract(PlayerInteractEvent.EntityInteract event) {
        try {
            onEntityInteract$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("PetStore.onEntityInteract", rtshop$t);
        }
    }

    private static void onEntityInteract$safe(PlayerInteractEvent.EntityInteract event) {
        Player p = event.getEntity();
        if (!p.isShiftKeyDown() || !storeItem(event.getItemStack())) {
            return;
        }
        Entity target = event.getTarget();
        if (event.getLevel().isClientSide()) {
            // 화면 쪽: 주인을 아는 펫(길들인 동물 · 말)이면 펫의 다른 동작을 미리 하지 않는다 (넣어 두기는 서버가 한다)
            if (target instanceof OwnableEntity o && p.getUUID().equals(o.getOwnerUUID())) {
                event.setCanceled(true);
                event.setCancellationResult(InteractionResult.SUCCESS);
            }
            return;
        }
        if (!(p instanceof ServerPlayer sp)) {
            return;
        }
        Check c = check(sp, target);
        if (c == Check.NOT_PET) {
            return;   // 펫이 아닌 생물: 종이로 하던 일 그대로
        }
        event.setCanceled(true);
        if (c != Check.OK) {
            event.setCancellationResult(InteractionResult.FAIL);
            String why = c == Check.NOT_YOURS ? "rtshop.pet.not_yours" : c == Check.DOWNED ? "rtshop.pet.store_downed" : "rtshop.pet.ridden";
            com.rtshop.notice.Notice.send(sp, Component.translatable(why).withStyle(ChatFormatting.RED));
            return;
        }
        ItemStack ticket = store(sp, (Mob) target, event.getItemStack());
        event.setCancellationResult(ticket.isEmpty() ? InteractionResult.FAIL : InteractionResult.SUCCESS);
    }

    /** 이 사람이 이 생물을 넣어 둘 수 있는가. */
    public static Check check(ServerPlayer p, Entity e) {
        if (!(e instanceof Mob m) || !m.isAlive() || m.isRemoved() || !pet(m) || summoned(m)) {
            return Check.NOT_PET;
        }
        UUID o = Mounts.ownerOf(m);
        // 주인을 모르는 3.94.10 전의 뽑기 펫은 탈 때처럼 먼저 손댄 사람의 것으로 적힌다 (Mounts.mine)
        boolean mine = o != null ? o.equals(p.getUUID()) : Mounts.mine(p, m);
        if (!mine) {
            return Check.NOT_YOURS;
        }
        if (m.getVehicle() instanceof Player) {
            return Check.RIDDEN;
        }
        for (Entity x : m.getPassengers()) {
            if (x instanceof Player) {
                return Check.RIDDEN;
            }
        }
        // 빈사 상태(pvp/PetGuard)는 서버 틱으로 적혀 있어 담았다 꺼내면 어긋난다 — 일어난 뒤에
        if (com.rtshop.pvp.PetGuard.downed(m)) {
            return Check.DOWNED;
        }
        return Check.OK;
    }

    /** 펫인가: 펫 소환권으로 부른 것, 길들인 동물, 길들인 말 종류. */
    public static boolean pet(Mob m) {
        if (m.getTags().contains(PetSummonItem.PET_TAG)) {
            return true;
        }
        if (m instanceof TamableAnimal t) {
            return t.isTame();
        }
        return m instanceof AbstractHorse h && h.isTamed();
    }

    /** 마법으로 불러낸 것인가 (아이언의 주문서의 것, 종류 이름 · 클래스 이름에 summon). */
    public static boolean summoned(Entity e) {
        ResourceLocation id = ForgeRegistries.ENTITY_TYPES.getKey(e.getType());
        if (id != null && (id.getNamespace().equals("irons_spellbooks") || id.getPath().contains("summon"))) {
            return true;
        }
        for (Class<?> c = e.getClass(); c != null && c != Entity.class; c = c.getSuperclass()) {
            if (c.getSimpleName().toLowerCase(Locale.ROOT).contains("summon")) {
                return true;
            }
            for (Class<?> i : c.getInterfaces()) {
                if (i.getSimpleName().toLowerCase(Locale.ROOT).contains("summon")) {
                    return true;
                }
            }
        }
        return false;
    }

    /** NBT 의 크기 (바이트). */
    static int bytes(CompoundTag t) {
        try {
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            NbtIo.write(t, new DataOutputStream(bo));
            return bo.size();
        } catch (Exception e) {
            return Integer.MAX_VALUE;
        }
    }

    /**
     * 펫을 소환권에 담아 가방에 넣는다 (가방이 차면 발밑에). 종이 한 장을 쓴다 (창작 모드는 그대로).
     * 담은 소환권의 사본 (실패하면 빈 것 — 펫은 그대로 남는다).
     */
    public static ItemStack store(ServerPlayer p, Mob m, ItemStack paper) {
        ServerLevel level = p.serverLevel();
        CompoundTag data = new CompoundTag();
        if (!m.saveAsPassenger(data) || !data.contains("id", Tag.TAG_STRING)) {
            com.rtshop.notice.Notice.send(p, Component.translatable("rtshop.pet.store_fail").withStyle(ChatFormatting.RED));
            return ItemStack.EMPTY;
        }
        for (String k : DROP_KEYS) {
            data.remove(k);
        }
        if (bytes(data) > maxBytes) {
            com.rtshop.notice.Notice.send(p, Component.translatable("rtshop.pet.too_big").withStyle(ChatFormatting.RED));
            return ItemStack.EMPTY;
        }
        if (m.isLeashed()) {
            m.dropLeash(true, !p.getAbilities().instabuild);   // 묶은 끈은 그 자리에
        }
        m.ejectPassengers();
        m.stopRiding();
        ItemStack ticket = new ItemStack(ModItems.PET_SUMMON.get());
        CompoundTag t = ticket.getOrCreateTag();
        t.putString("entity", data.getString("id"));
        t.put(PetSummonItem.STORED, data);
        t.putUUID(PetSummonItem.STORED_BY, p.getUUID());
        Component name = m.getDisplayName();
        double x = m.getX(), y = m.getY() + m.getBbHeight() / 2, z = m.getZ();
        float w = m.getBbWidth() / 2, h = m.getBbHeight() / 3;
        m.discard();   // 죽는 것이 아니다: 떨어뜨리는 것 없이 사라진다 (가진 것은 소환권 안에)
        if (!p.getAbilities().instabuild) {
            paper.shrink(1);
        }
        ItemStack out = ticket.copy();
        try {
            ItemHandlerHelper.giveItemToPlayer(p, ticket);
        } catch (Throwable ex) {
            p.drop(ticket, false);   // 펫은 이미 사라졌다: 소환권은 반드시 남긴다
        }
        level.sendParticles(ParticleTypes.POOF, x, y, z, 12, w, h, w, 0.02);
        level.playSound(null, x, y, z, SoundEvents.BUNDLE_INSERT, SoundSource.PLAYERS, 1f, 1f);
        com.rtshop.notice.Notice.send(p, Component.translatable("rtshop.pet.stored", name).withStyle(ChatFormatting.GREEN));
        storedForTest++;
        return out;
    }
}
