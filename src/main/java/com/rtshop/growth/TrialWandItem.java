package com.rtshop.growth;

import com.rtshop.item.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.SmallFireball;
import net.minecraft.world.entity.projectile.Snowball;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.registries.RegistryObject;

import javax.annotation.Nullable;
import java.util.List;

/**
 * 4.3.0 소서러 시련의 지팡이 셋 (사용자 12-09 낮 W 「시련이 주는 주문 — 불꽃 화살 · 얼음 창 · 마법 화살, 모두 같은 조건」).
 * 시련 안에서만 쓰고 (시련 장비 — 끝나면 사라짐), 시련 마나 (TrialRoom.Session.mana)를 쓴다. 주문의 피해는 TrialRoom.onHurt 가 정한다.
 */
public class TrialWandItem extends Item {
    public enum Spell {
        ARCANE("arcane", 8F, 10, 4F), FIRE("fire", 15F, 20, 7F), ICE("ice", 20F, 30, 9F);

        public final String id;
        public final float mana, damage;
        public final int cooldown;

        Spell(String id, float mana, int cooldown, float damage) {
            this.id = id;
            this.mana = mana;
            this.cooldown = cooldown;
            this.damage = damage;
        }
    }

    public static final String SPELL_TAG = "rtshop_trial_spell";
    public static final RegistryObject<Item> ARCANE = ModItems.TRIAL_WAND_ARCANE, FIRE = ModItems.TRIAL_WAND_FIRE, ICE = ModItems.TRIAL_WAND_ICE;

    private final Spell spell;

    public TrialWandItem(Spell spell, Properties props) {
        super(props);
        this.spell = spell;
    }

    public Spell spell() {
        return spell;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        try {
            return use$safe(level, player, hand);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("TrialWandItem.use", rtshop$t);
            return InteractionResultHolder.pass(player.getItemInHand(hand));
        }
    }

    private InteractionResultHolder<ItemStack> use$safe(Level level, Player player, InteractionHand hand) {
        ItemStack st = player.getItemInHand(hand);
        if (level.isClientSide) return InteractionResultHolder.success(st);
        if (!(player instanceof ServerPlayer sp)) return InteractionResultHolder.pass(st);
        return cast(sp, spell) ? InteractionResultHolder.success(st) : InteractionResultHolder.fail(st);
    }

    /** 주문 하나를 쏜다 (시련 안 · 마나가 있으면). */
    public static boolean cast(ServerPlayer sp, Spell spell) {
        TrialRoom.Session s = TrialRoom.of(sp);
        if (s == null) {
            com.rtshop.notice.Notice.send(sp, Component.translatable("rtshop.trial.wand_outside").withStyle(ChatFormatting.GRAY), true);
            return false;
        }
        if (s.mana < spell.mana) {
            com.rtshop.notice.Notice.send(sp, Component.translatable("rtshop.trial.no_mana").withStyle(ChatFormatting.YELLOW), true);
            return false;
        }
        s.mana -= spell.mana;
        Item item = spell == Spell.ARCANE ? ARCANE.get() : spell == Spell.FIRE ? FIRE.get() : ICE.get();
        sp.getCooldowns().addCooldown(item, spell.cooldown);
        ServerLevel level = sp.serverLevel();
        Vec3 look = sp.getLookAngle();
        Projectile pr;
        switch (spell) {
            case FIRE -> {
                SmallFireball f = new SmallFireball(level, sp, look.x, look.y, look.z);
                f.setPos(sp.getX() + look.x, sp.getEyeY() - 0.1 + look.y, sp.getZ() + look.z);
                pr = f;
            }
            case ICE -> {
                Snowball sb = new Snowball(level, sp);
                sb.shootFromRotation(sp, sp.getXRot(), sp.getYRot(), 0F, 2.2F, 0.3F);
                pr = sb;
            }
            default -> {
                Arrow a = new Arrow(level, sp);
                a.setNoGravity(true);
                a.shootFromRotation(sp, sp.getXRot(), sp.getYRot(), 0F, 3.0F, 0.3F);
                a.pickup = AbstractArrow.Pickup.DISALLOWED;
                pr = a;
            }
        }
        pr.getPersistentData().putString(SPELL_TAG, spell.id);
        level.addFreshEntity(pr);
        level.playSound(null, sp.blockPosition(), spell == Spell.FIRE ? SoundEvents.BLAZE_SHOOT : spell == Spell.ICE ? SoundEvents.GLASS_PLACE : SoundEvents.ILLUSIONER_CAST_SPELL,
                SoundSource.PLAYERS, 0.8F, 1.3F);
        TrialRoom.hudNow(sp, s, level);
        castsForTest++;
        return true;
    }

    public static int castsForTest;

    /** 이 피해가 시련 주문인가 (그렇다면 어느 주문). */
    @Nullable
    public static Spell spellOf(DamageSource src) {
        Entity d = src == null ? null : src.getDirectEntity();
        return d == null ? null : spellOf(d);
    }

    @Nullable
    public static Spell spellOf(Entity projectile) {
        String id = projectile.getPersistentData().getString(SPELL_TAG);
        if (id.isEmpty()) return null;
        for (Spell s : Spell.values()) if (s.id.equals(id)) return s;
        return null;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tip, TooltipFlag flag) {
        tip.add(Component.translatable("item.rtshop.trial_wand.tip", Math.round(spell.damage), Math.round(spell.mana)).withStyle(ChatFormatting.LIGHT_PURPLE));
        tip.add(Component.translatable("item.rtshop.trial_wand.tip2").withStyle(ChatFormatting.DARK_GRAY));
    }
}
