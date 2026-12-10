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
 * 중급 뽑기권 40% · 보석 둘 (흔한 · 고운) 30% · 그 장 보스 재료 하나 20% (4.5.2: 여는 사람이 싸워 봤거나 잡은 보스의 것만 — 없으면 앞 장, 그래도 없으면 보석 둘) ·
 * 강화 보호권 8% · 고급 뽑기권 2% (ambush.json 의 chest).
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
    /**
     * 4.5.2 (사용자 12-10 20:24 「스포 방지를 위해 이미 전투해 봤거나 처치한 적이 있는 보스의 것만」): 재료마다 그 보스 (BOSS 와 같은 자리, 장비 의뢰의 글과 같음).
     * 상자를 여는 사람이 그 보스를 마주쳤거나 (도감 — 가까이에서 보면 적힘) 쓰러뜨린 (도감 · 레이드 처치 기록) 것만 나옴. 그 장에 없으면 그 앞 장, 하나도 없으면 보석 둘.
     */
    static final String[][][] BOSS_OF = {
            {{"minecraft:wither"}, {"minecraft:warden", "ydtwo:twisted_warden"}, {"minecraft:ender_dragon"}},
            {{"block_factorys_bosses:underworld_knight"}, {"block_factorys_bosses:sandworm"}, {"mowziesmobs:frostmaw"}, {"block_factorys_bosses:yeti"},
                    {"block_factorys_bosses:infernal_dragon"}},
            {{"aquamirae:maze_mother"}, {"fdbosses:chesed"}, {"block_factorys_bosses:kraken"}, {"fdbosses:malkuth"}, {"aquamirae:captain_cornelia"}, {"fdbosses:geburah"}},
            {{"cataclysm:netherite_monstrosity"}, {"cataclysm:ancient_remnant"}, {"cataclysm:the_harbinger"}, {"cataclysm:ender_guardian"}, {"cataclysm:maledictus"}},
            {{"cataclysm:ignis"}, {"cataclysm:scylla"}}};

    /** 4.5.2 (사용자 12-10 20:51 「가 · 가려 보이기」): 이 아이템이 장별 보스 재료 표에 있으면 그 보스들 (없으면 null) — 경매의 스포 가림 (AuctionSpoil) 이 쓴다. */
    public static String[] bossesOf(String itemId) {
        for (int ch = 0; ch < BOSS.length; ch++) {
            for (int i = 0; i < BOSS[ch].length; i++) if (BOSS[ch][i].equals(itemId)) return BOSS_OF[ch][i];
        }
        return null;
    }

    /** 이 사람이 이 보스를 마주쳤거나 쓰러뜨렸는가 (도감 · 레이드 처치 기록). */
    public static boolean knows(ServerPlayer p, String bossId) {
        try {
            if (com.rtshop.story.Codex.state(com.rtshop.story.Codex.rec(p), bossId) > 0) return true;
        } catch (Throwable ignored) {
        }
        try {
            return com.rtshop.raid.Raid.bossKills(p, bossId) > 0;
        } catch (Throwable ignored) {
            return false;
        }
    }

    /** 그 장의 보스 재료가 이 게임에 하나라도 있는가 (모드가 들어 있는가). */
    public static boolean chapterModsPresent(int chapter) {
        int ch = Math.max(1, Math.min(5, chapter));
        for (String id : BOSS[ch - 1]) if (item(id) != null) return true;
        return false;
    }

    /** 보스 재료 하나: 그 장부터 앞 장으로, 이 게임에 있고 아는 보스의 것 가운데. 없으면 빈 것. */
    static ItemStack bossMaterial(int chapter, java.util.function.Predicate<String> known, RandomSource r) {
        for (int ch = Math.max(1, Math.min(5, chapter)); ch >= 1; ch--) {
            List<Item> have = new ArrayList<>();
            for (int i = 0; i < BOSS[ch - 1].length; i++) {
                Item it = item(BOSS[ch - 1][i]);
                if (it == null) continue;
                boolean ok = false;
                for (String b : BOSS_OF[ch - 1][i]) ok |= known.test(b);
                if (ok) have.add(it);
            }
            if (!have.isEmpty()) return new ItemStack(have.get(r.nextInt(have.size())));
        }
        return ItemStack.EMPTY;
    }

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

    /** 상자 하나에서 나오는 것 (보스를 가리지 않음 — 점검용). */
    public static List<ItemStack> roll(int chapter, double x, RandomSource r) {
        return roll(chapter, x, r, b -> true);
    }

    /** 상자 하나에서 나오는 것. known = 여는 사람이 아는 보스 (4.5.2). */
    public static List<ItemStack> roll(int chapter, double x, RandomSource r, java.util.function.Predicate<String> known) {
        AmbushConfig c = AmbushConfig.get();
        List<ItemStack> out = new ArrayList<>();
        int ch = Math.max(1, Math.min(5, chapter));
        int band = band(c, x);
        ItemStack boss = band == 2 ? bossMaterial(ch, known, r) : ItemStack.EMPTY;
        if (band == 2 && boss.isEmpty()) {
            boolean anyMod = false;
            for (String id : BOSS[ch - 1]) anyMod |= item(id) != null;
            if (!anyMod) boss = pick(BOSS[ch - 1], FALLBACK[ch - 1], r);   // 그 장의 보스 모드가 없음 — 예전처럼 대신 쓰는 것
            if (boss.isEmpty()) band = 1;   // 아는 보스가 없음 — 스포 없이 보석 둘로
        }
        switch (band) {
            case 1 -> {
                out.add(gem("gem_common", "minecraft:emerald", r));
                out.add(gem("gem_fine", "minecraft:diamond", r));
            }
            case 2 -> out.add(boss);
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
        List<ItemStack> got = roll(chapter(stack), sp.getRandom().nextDouble(), sp.getRandom(), b -> knows(sp, b));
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
