package com.rtshop.world;

import com.rtshop.item.ModItems;
import com.rtshop.notice.Notice;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.List;

/**
 * 4.5.0 습격 전리품 상자 (기습 습격 1 ~ 3위, 「나 · 보통」): 우클릭으로 열면 하나를 뽑는다 —
 * 중급 뽑기권 40% · 보석 둘 (흔한 · 고운) 30% · 그 장 보스 재료 하나 20% · 강화 보호권 8% · 고급 뽑기권 2% (ambush.json 의 chest).
 * 뽑기권의 갈래 (무기 · 동료 · 장신구) 는 무작위. 장은 NBT rtshop_chapter (그 습격의 장).
 */
public class AmbushChestItem extends Item {
    public static final String CHAPTER = "rtshop_chapter";

    public AmbushChestItem(Properties p) {
        super(p);
    }

    public static ItemStack stack(int chapter, int count) {
        ItemStack s = new ItemStack(ModItems.AMBUSH_CHEST.get(), Math.max(1, count));
        s.getOrCreateTag().putInt(CHAPTER, Math.max(1, Math.min(5, chapter)));
        return s;
    }

    public static int chapter(ItemStack s) {
        return s.hasTag() && s.getTag().contains(CHAPTER) ? Math.max(1, Math.min(5, s.getTag().getInt(CHAPTER))) : 1;
    }

    /** 장마다의 보스 재료 (장비 의뢰 · 전직 시련과 같은 것). 이 게임에 있는 것만 쓰고, 하나도 없으면 FALLBACK. */
    static final String[][] BOSS = {
            {"minecraft:nether_star", "minecraft:netherite_upgrade_smithing_template", "irons_spellbooks:dragonskin"},
            {"block_factorys_bosses:knight_sword", "block_factorys_bosses:sandworm_gauntlet", "mowziesmobs:ice_crystal", "block_factorys_bosses:ice_gauntlet",
                    "block_factorys_bosses:dragon_bone"},
            {"aquamirae:abyssal_amethyst", "fdbosses:lightning_core", "block_factorys_bosses:kraken_tooth", "fdbosses:fire_and_ice_core", "aquamirae:frozen_key",
                    "fdbosses:justice_core"},
            {"cataclysm:monstrous_horn", "cataclysm:ancient_metal_block", "cataclysm:witherite_block", "cataclysm:gauntlet_of_guard", "cataclysm:cursium_ingot"},
            {"cataclysm:ignitium_ingot", "cataclysm:essence_of_the_storm"}};
    static final String[] FALLBACK = {"minecraft:nether_star", "minecraft:diamond_block", "minecraft:diamond_block", "minecraft:netherite_ingot", "minecraft:netherite_ingot"};

    static Item item(String id) {
        ResourceLocation rl = ResourceLocation.tryParse(id);
        Item it = rl == null ? null : ForgeRegistries.ITEMS.getValue(rl);
        return it == null || it == Items.AIR ? null : it;
    }

    static ItemStack pick(String[] ids, String fallback, RandomSource r) {
        List<Item> have = new ArrayList<>();
        for (String id : ids) {
            Item it = item(id);
            if (it != null) have.add(it);
        }
        if (have.isEmpty()) {
            Item f = item(fallback);
            return f == null ? ItemStack.EMPTY : new ItemStack(f);
        }
        return new ItemStack(have.get(r.nextInt(have.size())));
    }

    static ItemStack gem(String group, String fallback, RandomSource r) {
        List<String> l = com.rtshop.enhance.EnhanceConfig.get().groups.get(group);
        return pick(l == null ? new String[0] : l.toArray(new String[0]), fallback, r);
    }

    static ItemStack ticket(int tier, RandomSource r) {
        int cat = r.nextInt(3);
        Item it = switch (tier) {
            case 2 -> cat == 0 ? ModItems.TICKET_HIGH.get() : cat == 1 ? ModItems.PET_TICKET_HIGH.get() : ModItems.ACC_TICKET_HIGH.get();
            default -> cat == 0 ? ModItems.TICKET_MID.get() : cat == 1 ? ModItems.PET_TICKET_MID.get() : ModItems.ACC_TICKET_MID.get();
        };
        return new ItemStack(it);
    }

    /** 어느 칸이 나오는가 (0 중급 뽑기권 · 1 보석 둘 · 2 보스 재료 · 3 강화 보호권 · 4 고급 뽑기권). x = 0 이상 1 미만. */
    public static int band(AmbushConfig c, double x) {
        double[] w = {c.chestMidTicket, c.chestGems, c.chestBossMaterial, c.chestGuard, c.chestHighTicket};
        double total = 0;
        for (double v : w) total += v;
        double t = x * total;
        for (int i = 0; i < w.length; i++) {
            if (t < w[i]) return i;
            t -= w[i];
        }
        return 0;
    }

    /** 상자 하나에서 나오는 것. */
    public static List<ItemStack> roll(int chapter, double x, RandomSource r) {
        AmbushConfig c = AmbushConfig.get();
        List<ItemStack> out = new ArrayList<>();
        int ch = Math.max(1, Math.min(5, chapter));
        switch (band(c, x)) {
            case 1 -> {
                out.add(gem("gem_common", "minecraft:emerald", r));
                out.add(gem("gem_fine", "minecraft:diamond", r));
            }
            case 2 -> out.add(pick(BOSS[ch - 1], FALLBACK[ch - 1], r));
            case 3 -> out.add(new ItemStack(ModItems.GUARD_DAMAGE.get()));
            case 4 -> out.add(ticket(2, r));
            default -> out.add(ticket(1, r));
        }
        out.removeIf(ItemStack::isEmpty);
        return out;
    }

    /** 점검용: 연 수. */
    public static volatile int openedForTest;

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        try {
            return use$safe(level, player, hand);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("AmbushChestItem.use", rtshop$t);
            return InteractionResultHolder.pass(player.getItemInHand(hand));
        }
    }

    private InteractionResultHolder<ItemStack> use$safe(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide() || !(player instanceof ServerPlayer sp)) return InteractionResultHolder.success(stack);
        open(sp, stack);
        return InteractionResultHolder.consume(stack);
    }

    /** 하나를 연다 (가방이 차면 발밑에). */
    public static List<ItemStack> open(ServerPlayer sp, ItemStack stack) {
        List<ItemStack> got = roll(chapter(stack), sp.getRandom().nextDouble(), sp.getRandom());
        if (!sp.getAbilities().instabuild) stack.shrink(1);
        net.minecraft.network.chat.MutableComponent list = Component.empty();
        for (int i = 0; i < got.size(); i++) {
            ItemStack g = got.get(i);
            if (i > 0) list.append(" · ");
            list.append(g.getHoverName().copy().withStyle(g.getRarity().color));
            ItemStack give = g.copy();
            if (!sp.getInventory().add(give) && !give.isEmpty()) sp.drop(give, false);
        }
        openedForTest++;
        sp.level().playSound(null, sp.getX(), sp.getY(), sp.getZ(), SoundEvents.CHEST_OPEN, SoundSource.PLAYERS, 0.8F, 1.1F);
        sp.level().playSound(null, sp.getX(), sp.getY(), sp.getZ(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.5F, 1.4F);
        Notice.send(sp, Component.translatable("item.rtshop.ambush_chest.opened", list).withStyle(ChatFormatting.GOLD));
        return got;
    }

    @Override
    public void appendHoverText(ItemStack stack, Level level, List<Component> tip, TooltipFlag flag) {
        AmbushConfig c = AmbushConfig.get();
        double total = c.chestMidTicket + c.chestGems + c.chestBossMaterial + c.chestGuard + c.chestHighTicket;
        int ch = chapter(stack);
        tip.add(Component.translatable("item.rtshop.ambush_chest.chapter", ch >= 5 ? Component.translatable("rtshop.ambush.final_chapter") : Component.translatable("rtshop.ambush.chapter_n", ch))
                .withStyle(ChatFormatting.GOLD));
        tip.add(Component.translatable("item.rtshop.ambush_chest.tip", pct(c.chestMidTicket, total), pct(c.chestGems, total), pct(c.chestBossMaterial, total),
                pct(c.chestGuard, total), pct(c.chestHighTicket, total)).withStyle(ChatFormatting.GRAY));
        tip.add(Component.translatable("item.rtshop.ambush_chest.use").withStyle(ChatFormatting.DARK_GRAY));
    }

    private static String pct(double v, double total) {
        double p = total > 0 ? 100 * v / total : 0;
        return p == Math.rint(p) ? String.valueOf((int) p) : String.format("%.1f", p);
    }
}
