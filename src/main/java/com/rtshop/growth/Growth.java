package com.rtshop.growth;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.rtshop.RtShop;
import com.rtshop.economy.Economy;
import com.rtshop.job.JobConfig;
import com.rtshop.job.JobData;
import com.rtshop.job.Jobs;
import com.rtshop.net.ResultPacket;
import com.rtshop.net.ShopNet;
import com.rtshop.net.StoryPacket;
import com.rtshop.shop.ShopLoader;
import com.rtshop.shop.ShopServer;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.Tags;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.PacketDistributor;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * 4.1.0 성장 (4단계 · 사용자 12-08 답 A 나 · B 나 · C 가, 트리 세기 「보통」, 1점 값 「300 + 30」):
 * <ul>
 *   <li>생활 직업 레벨 Lv 1 ~ 30: 그 일을 하면 직업 경험치 (농부 거두기 · 광부 캐기 · 어부 낚기 · 요리사 요리 · 위조자 떠내기 · 조사관 감정).
 *       지금 생활 직업의 것만 오르고, 바꿔도 남는다. Lv 30 까지 약 20,000 (그 일만 약 40시간). 레벨마다 그 직업의 좋은 수치가 고르게 올라 Lv 30 에 1.5배.</li>
 *   <li>스킬 포인트: 생활 직업 레벨이 오를 때마다 1점 + 마크 경험치로 사기 (1점 = 300 + 30 × 지금까지 산 수).</li>
 *   <li>스킬 트리 (SkillTrees): 지금 직업(전투 · 생활)의 나무에만 찍는다. 직업 안내인 앞에서 Gold 를 내면 나무 하나를 되돌린다 (점수는 돌려받음).</li>
 * </ul>
 * 효과는 Jobs.stat 이 bonus() 를 더해 모든 패시브에 그대로 들어간다 (공격 속도 · 방어력은 Jobs.applyAttributes, 직업 무기 피해는 Jobs.weapon).
 */
@Mod.EventBusSubscriber(modid = RtShop.MODID)
public final class Growth {
    private Growth() {
    }

    public static final int MAX_LEVEL = 30;
    public static final int OK = 0, NO_TREE = 1, UNKNOWN = 2, ALREADY = 3, NOT_JOB = 4, NEED_PREV = 5, NEED_BRANCHES = 6, NEED_LEVEL = 7, NO_POINTS = 8;

    public record Result(boolean ok, int code, Component message) {
    }

    // ------------------------------------------------------------------ 레벨

    /** Lv lv 에서 다음 레벨까지 드는 직업 경험치 (Lv 30 은 0). Lv 1 → 2 = 14, Lv 29 → 30 = 1,604, 합 약 20,000. */
    public static int need(int lv) {
        if (lv < 1 || lv >= MAX_LEVEL) return 0;
        return (int) Math.round(14.3 * Math.pow(lv, 1.4));
    }

    /** Lv 1 에서 이 레벨이 되기까지의 경험치 합. */
    public static int total(int lv) {
        int t = 0;
        for (int i = 1; i < Math.min(lv, MAX_LEVEL); i++) t += need(i);
        return t;
    }

    /** 생활 직업 수치의 레벨 배율: Lv 1 = 1.0, Lv 30 = 1.5 (고르게). */
    public static double levelMul(int lv) {
        int l = Math.max(1, Math.min(MAX_LEVEL, lv));
        return 1.0 + 0.5 * (l - 1) / (MAX_LEVEL - 1);
    }

    public static GrowthData.Entry entry(ServerPlayer p) {
        return GrowthData.get(p.server).of(p.getUUID());
    }

    private static GrowthData.Entry peek(ServerPlayer p) {
        return p == null || p.server == null ? null : GrowthData.get(p.server).peek(p.getUUID());
    }

    public static int level(ServerPlayer p, String job) {
        GrowthData.Entry g = peek(p);
        return g == null ? 1 : g.level(job);
    }

    public static double levelMul(ServerPlayer p, String job) {
        return levelMul(level(p, job));
    }

    /** 생활 직업인가 (설정의 칸). */
    public static boolean lifeJob(String job) {
        JobConfig.JobDef d = job == null ? null : JobConfig.get().job(job);
        return d != null && JobConfig.LIFE.equals(d.slot);
    }

    // ------------------------------------------------------------------ Jobs.stat 의 몫

    /**
     * Jobs.stat 에 더할 몫: 지금 생활 직업의 좋은(양수 · %) 수치 × (레벨 배율 − 1) + 지금 두 직업의 나무에서 찍은 칸의 이 열쇠 합.
     * 사람이 아니거나 아직 아무것도 없으면 0 (만들지 않는다).
     */
    public static double bonus(ServerPlayer p, String key, String combat, String life) {
        GrowthData.Entry g = peek(p);
        if (g == null) return 0;
        double v = 0;
        JobConfig.JobDef l = life == null || life.isEmpty() ? null : JobConfig.get().job(life);
        if (l != null && !JobConfig.FLAT_PARAMS.contains(key)) {
            double base = l.param(key, 0);
            if (base > 0) v += base * (levelMul(g.level(life)) - 1);
        }
        v += treeSum(g, combat, key) + treeSum(g, life, key);
        return v;
    }

    /** 이 직업의 나무에서 찍은 칸의 이 열쇠 합. */
    public static double treeSum(GrowthData.Entry g, String job, String key) {
        if (g == null || job == null || job.isEmpty()) return 0;
        Set<String> taken = g.taken.get(job);
        SkillTrees.Tree t = SkillTrees.of(job);
        if (taken == null || taken.isEmpty() || t == null) return 0;
        double v = 0;
        for (String id : taken) {
            SkillTrees.Node n = t.node(id);
            if (n != null) v += n.effects().getOrDefault(key, 0.0);
        }
        return v;
    }

    /**
     * 화면 · 가방의 직업 딱지에 보일 「지금 그대로의」 직업 (레벨 배율 · 찍은 칸을 더한 수치). 직업 무기 피해는 좋은 무기 상성에 더해 보인다.
     * 레벨 · 나무가 없으면 d 그대로.
     */
    public static JobConfig.JobDef effective(ServerPlayer p, JobConfig.JobDef d) {
        GrowthData.Entry g = peek(p);
        if (d == null || g == null) return d;
        boolean life = JobConfig.LIFE.equals(d.slot);
        double mul = life ? levelMul(g.level(d.id)) : 1.0;
        Set<String> taken = g.taken.get(d.id);
        if (mul == 1.0 && (taken == null || taken.isEmpty())) return d;
        JobConfig.JobDef e = new JobConfig.JobDef();
        e.id = d.id;
        e.slot = d.slot;
        e.name = d.name;
        e.icon = d.icon;
        e.notes.addAll(d.notes);
        e.unlockFlag = d.unlockFlag;
        e.hidden = d.hidden;
        for (Map.Entry<String, Double> en : d.params.entrySet()) {
            double v = en.getValue();
            if (life && v > 0 && !JobConfig.FLAT_PARAMS.contains(en.getKey())) v *= mul;
            e.params.put(en.getKey(), v);
        }
        Map<String, Double> tree = new java.util.LinkedHashMap<>();
        SkillTrees.Tree t = SkillTrees.of(d.id);
        if (taken != null && t != null) {
            for (String id : taken) {
                SkillTrees.Node n = t.node(id);
                if (n != null) n.effects().forEach((k, v) -> tree.merge(k, v, Double::sum));
            }
        }
        double weaponUp = tree.getOrDefault("jobWeaponDamage", 0.0);
        tree.remove("jobWeaponDamage");
        tree.forEach((k, v) -> e.params.merge(k, v, Double::sum));
        for (Map.Entry<String, double[]> w : d.weapons.entrySet()) {
            double[] x = w.getValue().clone();
            if (x[0] > 0) x[0] += weaponUp;
            e.weapons.put(w.getKey(), x);
        }
        return e;
    }

    // ------------------------------------------------------------------ 직업 경험치

    /** 점검용: 가짜 플레이어도 직업 경험치를 받게 한다. */
    public static boolean fakeForTest = false;
    private static final Map<UUID, long[]> BAR = new HashMap<>();
    private static final Map<UUID, Double> FRACTION = new HashMap<>();

    /**
     * 이 직업의 경험치를 더한다 — 그 사람의 지금 생활 직업일 때만. 스킬 트리의 「배움」(jobXp)과 설정 배율을 곱한다.
     * 오른 레벨 수 (-1 = 그 직업이 아니라 주지 않음).
     */
    public static int gain(ServerPlayer p, String job, double amount) {
        if (p == null || p instanceof FakePlayer && !fakeForTest) return -1;   // 기계(가짜 플레이어 — 배치기 · 채굴기)는 받지 않는다
        if (job == null || job.isEmpty() || amount <= 0 || !job.equals(Jobs.entry(p).life)) return -1;
        double x = amount * Math.max(0, JobConfig.get().growthXpRate) * (1.0 + Math.max(0, Jobs.stat(p, "jobXp")));
        x += FRACTION.getOrDefault(p.getUUID(), 0.0);
        int whole = (int) Math.floor(x);
        FRACTION.put(p.getUUID(), x - whole);
        if (whole <= 0) return 0;
        return addXp(p, job, whole, true);
    }

    /** 경험치를 그대로 더한다 (직업 확인 없음 — OP 명령 · 점검). 오른 레벨 수. */
    public static int addXp(ServerPlayer p, String job, int xp, boolean tell) {
        GrowthData data = GrowthData.get(p.server);
        GrowthData.Entry g = data.of(p.getUUID());
        int[] lv = g.lv(job);
        if (lv[0] >= MAX_LEVEL) {
            lv[1] = 0;
            return 0;
        }
        lv[1] += Math.max(0, xp);
        int up = 0;
        while (lv[0] < MAX_LEVEL && lv[1] >= need(lv[0])) {
            lv[1] -= need(lv[0]);
            lv[0]++;
            g.points++;
            up++;
        }
        if (lv[0] >= MAX_LEVEL) lv[1] = 0;
        data.setDirty();
        if (!tell) return up;
        String name = jobName(p, job);
        if (up > 0) {
            p.sendSystemMessage(Component.translatable(lv[0] >= MAX_LEVEL ? "rtshop.growth.level_top" : "rtshop.growth.level_up", name, lv[0], up, g.points)
                    .withStyle(ChatFormatting.GOLD));
            p.level().playSound(null, p.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.6F, 1.2F);
            if (lv[0] >= MAX_LEVEL && LifeMastery.has(job)) {   // 4.3.1: 장인 · 끝 솜씨
                p.sendSystemMessage(Component.translatable("rtshop.growth.master", LifeMastery.displayName(p, job, name),
                        LifeMastery.skill(job, com.rtshop.story.StoryText.en(p))).withStyle(ChatFormatting.LIGHT_PURPLE));
                p.level().playSound(null, p.blockPosition(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 0.7F, 1.0F);
            }
            Jobs.applyAttributes(p);
            sync(p);
        }
        long now = System.currentTimeMillis();
        long[] bar = BAR.computeIfAbsent(p.getUUID(), k -> new long[]{0, 0});
        bar[1] += xp;
        if (now - bar[0] >= 250 || up > 0) {
            p.displayClientMessage(lv[0] >= MAX_LEVEL
                    ? Component.translatable("rtshop.growth.bar_max", name).withStyle(ChatFormatting.YELLOW)
                    : Component.translatable("rtshop.growth.bar", name, lv[0], String.format("%,d", lv[1]), String.format("%,d", need(lv[0])), bar[1])
                    .withStyle(ChatFormatting.YELLOW), true);
            bar[0] = now;
            bar[1] = 0;
        }
        return up;
    }

    /** OP · 점검: 레벨을 정한다 (경험치 0, 포인트는 바꾸지 않음). */
    public static void setLevel(ServerPlayer p, String job, int level) {
        GrowthData data = GrowthData.get(p.server);
        int[] lv = data.of(p.getUUID()).lv(job);
        lv[0] = Math.max(1, Math.min(MAX_LEVEL, level));
        lv[1] = 0;
        data.setDirty();
        Jobs.applyAttributes(p);
    }

    private static String jobName(ServerPlayer p, String job) {
        JobConfig.JobDef d = JobConfig.get().job(job);
        return d == null ? job : com.rtshop.story.StoryText.t(p, d.name);
    }

    // ---- 일마다 주는 양

    /** 농부: 상점 씨앗으로 기른 다 자란 작물 하나 = 1 + 가장 높은 별 (0 ~ 3). */
    public static void farmed(ServerPlayer p, int star) {
        gain(p, "farmer", 1 + Math.max(0, Math.min(3, star)));
    }

    /** 광부: 광석 블록 하나의 경험치 (실크 터치가 아닐 때). 석탄 · 구리 1, 철 · 금 · 레드스톤 · 청금석 · 석영 2, 다이아몬드 · 에메랄드 6, 고대 잔해 10, 그 밖의 광석 2. */
    public static int oreXp(BlockState state) {
        if (state == null || !state.is(Tags.Blocks.ORES)) return 0;
        if (state.is(Tags.Blocks.ORES_NETHERITE_SCRAP)) return 10;
        if (state.is(Tags.Blocks.ORES_DIAMOND) || state.is(Tags.Blocks.ORES_EMERALD)) return 6;
        if (state.is(Tags.Blocks.ORES_COAL) || state.is(Tags.Blocks.ORES_COPPER)) return 1;
        return 2;
    }

    /** 어부: 낚은 것 하나 — 금빛 20, 물고기 3 + (무거울수록, 백분위 0 = 가장 무거움 → +5), 물고기가 아닌 것 1. */
    public static double fishXp(ItemStack s) {
        if (s == null || s.isEmpty()) return 0;
        CompoundTag tag = s.getTag();
        if (tag != null && tag.contains(com.rtshop.shop.ShopData.FISH_INFO_TAG, 10)) {
            CompoundTag info = tag.getCompound(com.rtshop.shop.ShopData.FISH_INFO_TAG);
            if ("golden".equals(info.getString("rarity"))) return 20;
            double pct = Math.max(0, Math.min(100, info.getFloat("percentile")));
            return Math.max(1, 3 + (50 - pct) / 10.0);
        }
        return s.is(ItemTags.FISHES) ? 3 : 1;
    }

    /** 요리사: 손으로 만든 요리 하나 (조합대로 바로 만드는 음식은 0) — 값이 비쌀수록 많이 (√매입가 ÷ 2, 1 ~ 15). */
    public static int cookXp(ItemStack s) {
        if (s == null || s.isEmpty() || !s.isEdible()) return 0;
        ShopLoader.Loaded l = ShopServer.loaded();
        if (l == null || !ShopLoader.handCooked(l, s)) return 0;
        ShopLoader.Price pr = l.prices.get(ShopLoader.key(s));
        double v = pr == null ? 0 : pr.sellUnit > 0 ? pr.sellUnit : pr.price * 0.5;
        if (v <= 0) return 2;
        return (int) Math.max(1, Math.min(15, Math.round(Math.sqrt(v) / 2)));
    }

    /** 만든 것 (QuestActs.made — 조합대 · 화로 · 요리 모드의 결과 칸 · 요리 기구). */
    public static void made(ServerPlayer p, ItemStack stack, int count) {
        if (p == null || count <= 0 || !"cook".equals(Jobs.entry(p).life)) return;
        int each = cookXp(stack);
        if (each > 0) gain(p, "cook", (double) each * count);
    }

    /** 낚은 것들 (JobPassives.onFished). */
    public static void fished(ServerPlayer p, Iterable<ItemStack> drops) {
        if (p == null || !"fisher".equals(Jobs.entry(p).life)) return;
        double x = 0;
        for (ItemStack s : drops) x += fishXp(s);
        if (x > 0) gain(p, "fisher", x);
    }

    // ------------------------------------------------------------------ 광부: 캐기 · 놓은 광석

    private static String placeKey(LevelAccessor level, BlockPos pos) {
        String dim = level instanceof Level lv ? lv.dimension().location().toString() : "?";
        return dim + "|" + pos.getX() + "|" + pos.getY() + "|" + pos.getZ();
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onPlace(BlockEvent.EntityPlaceEvent event) {
        try {
            onPlace$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("Growth.onPlace", rtshop$t);
        }
    }

    private static void onPlace$safe(BlockEvent.EntityPlaceEvent event) {
        if (event.isCanceled() || !(event.getEntity() instanceof ServerPlayer sp) || !event.getPlacedBlock().is(Tags.Blocks.ORES)) return;
        GrowthData.get(sp.server).markPlaced(placeKey(event.getLevel(), event.getPos()));
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onBreak(BlockEvent.BreakEvent event) {
        try {
            onBreak$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("Growth.onBreak", rtshop$t);
        }
    }

    private static void onBreak$safe(BlockEvent.BreakEvent event) {
        if (event.isCanceled() || !(event.getPlayer() instanceof ServerPlayer sp)) return;
        BlockState state = event.getState();
        if (!state.is(Tags.Blocks.ORES)) return;
        boolean placed = GrowthData.get(sp.server).takePlaced(placeKey(event.getLevel(), event.getPos()));
        mined(sp, state, placed, event.getLevel(), event.getPos());
    }

    /** 광석을 캤다: 놓은 것이 아니고, 창작 모드가 아니고, 실크 터치가 아니고, 맞는 도구일 때만. 준 경험치 (점검용). */
    public static int mined(ServerPlayer sp, BlockState state, boolean placed, LevelAccessor level, BlockPos pos) {
        if (placed || sp.isCreative() || sp.isSpectator() || !"miner".equals(Jobs.entry(sp).life)) return 0;
        ItemStack tool = sp.getMainHandItem();
        if (EnchantmentHelper.getItemEnchantmentLevel(Enchantments.SILK_TOUCH, tool) > 0) return 0;
        if (level != null && pos != null && !state.canHarvestBlock(level, pos, sp)) return 0;
        int xp = oreXp(state);
        if (xp > 0) gain(sp, "miner", xp);
        return xp;
    }

    // ------------------------------------------------------------------ 스킬 포인트

    /** 다음 1점의 마크 경험치 값. */
    public static int pointCost(int bought) {
        JobConfig c = JobConfig.get();
        return (int) Math.min(Integer.MAX_VALUE, (long) c.growthPointBase + (long) c.growthPointStep * Math.max(0, bought));
    }

    /** 바닐라: 레벨 lv 이 되기까지의 경험치 점수 합. */
    public static int vanillaTotal(int lv) {
        if (lv <= 0) return 0;
        if (lv <= 16) return lv * lv + 6 * lv;
        if (lv <= 31) return (int) Math.round(2.5 * lv * lv - 40.5 * lv + 360);
        return (int) Math.min(Integer.MAX_VALUE, Math.round(4.5 * lv * lv - 162.5 * lv + 2220));
    }

    /** 바닐라: 레벨 lv 에서 다음 레벨까지의 점수. */
    public static int vanillaNeed(int lv) {
        return lv >= 30 ? 112 + (lv - 30) * 9 : lv >= 15 ? 37 + (lv - 15) * 5 : 7 + lv * 2;
    }

    /** 지금 가진 마크 경험치 점수 (레벨 + 막대로 셈 — totalExperience 는 마법 부여로 줄지 않아 믿을 수 없다). */
    public static int xpPoints(Player p) {
        return vanillaTotal(p.experienceLevel) + Math.round(p.experienceProgress * vanillaNeed(p.experienceLevel));
    }

    /** 마크 경험치를 이 점수로 맞춘다. */
    public static void setXpPoints(ServerPlayer p, int points) {
        int pts = Math.max(0, points);
        int lv = 0;
        while (lv < 21863 && vanillaTotal(lv + 1) <= pts) lv++;
        p.setExperienceLevels(lv);
        p.setExperiencePoints(pts - vanillaTotal(lv));
        p.totalExperience = pts;
    }

    /** 마크 경험치로 n 점을 산다 (모자라면 살 수 있는 만큼). */
    public static Result buy(ServerPlayer p, int n) {
        GrowthData data = GrowthData.get(p.server);
        GrowthData.Entry g = data.of(p.getUUID());
        int have = xpPoints(p);
        int got = 0;
        long spent = 0;
        for (int i = 0; i < Math.max(1, n); i++) {
            int c = pointCost(g.bought);
            if (!p.getAbilities().instabuild && have - spent < c) break;
            spent += p.getAbilities().instabuild ? 0 : c;
            g.bought++;
            g.points++;
            got++;
        }
        if (got == 0) {
            return new Result(false, NO_POINTS, Component.translatable("rtshop.growth.no_xp", String.format("%,d", pointCost(g.bought)), String.format("%,d", have)));
        }
        if (spent > 0) setXpPoints(p, (int) (have - spent));
        data.setDirty();
        return new Result(true, OK, Component.translatable("rtshop.growth.bought", String.format("%,d", spent), got, g.points));
    }

    /** 칸 하나를 찍는다. */
    public static Result take(ServerPlayer p, String job, String nodeId) {
        SkillTrees.Tree t = SkillTrees.of(job);
        if (t == null) return new Result(false, NO_TREE, Component.translatable("rtshop.growth.no_tree"));
        SkillTrees.Node n = t.node(nodeId);
        if (n == null) return new Result(false, UNKNOWN, Component.translatable("rtshop.growth.unknown"));
        JobData.Entry je = Jobs.entry(p);
        if (!job.equals(je.combat) && !job.equals(je.life)) return new Result(false, NOT_JOB, Component.translatable("rtshop.growth.not_job", jobName(p, job)));
        GrowthData data = GrowthData.get(p.server);
        GrowthData.Entry g = data.of(p.getUUID());
        if (g.has(job, n.id())) return new Result(false, ALREADY, Component.translatable("rtshop.growth.already"));
        if (n.capstone()) {
            for (SkillTrees.Node x : t.nodes()) {
                if (!x.capstone() && !g.has(job, x.id())) return new Result(false, NEED_BRANCHES, Component.translatable("rtshop.growth.need_branches"));
            }
        } else if (n.tier() > 0 && !g.has(job, prev(n))) {
            return new Result(false, NEED_PREV, Component.translatable("rtshop.growth.need_prev"));
        }
        if (t.life() && g.level(job) < n.level()) {
            return new Result(false, NEED_LEVEL, Component.translatable("rtshop.growth.need_level", jobName(p, job), n.level(), g.level(job)));
        }
        if (g.points < n.cost()) return new Result(false, NO_POINTS, Component.translatable("rtshop.growth.no_points", n.cost(), g.points));
        g.points -= n.cost();
        g.taken(job).add(n.id());
        data.setDirty();
        Jobs.applyAttributes(p);
        p.level().playSound(null, p.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.8F, 1.4F);
        return new Result(true, OK, Component.translatable("rtshop.growth.taken", g.points));
    }

    /** 같은 갈래의 앞 칸 ID ("a3" → "a2"). */
    public static String prev(SkillTrees.Node n) {
        return n.id().charAt(0) + Integer.toString(n.tier());
    }

    /** 이 나무를 되돌린다 (직업 안내인 앞, Gold). 찍은 칸의 점수를 모두 돌려받는다. */
    public static Result reset(ServerPlayer p, String job) {
        SkillTrees.Tree t = SkillTrees.of(job);
        if (t == null) return new Result(false, NO_TREE, Component.translatable("rtshop.growth.no_tree"));
        GrowthData data = GrowthData.get(p.server);
        GrowthData.Entry g = data.of(p.getUUID());
        Set<String> taken = g.taken.get(job);
        if (taken == null || taken.isEmpty()) return new Result(false, UNKNOWN, Component.translatable("rtshop.growth.reset_empty"));
        if (!Jobs.nearNpc(p)) {
            return new Result(false, NOT_JOB, Component.translatable("rtshop.growth.reset_npc", com.rtshop.story.StoryText.t(p, JobConfig.get().npcName)));
        }
        long cost = JobConfig.get().growthResetCost;
        if (Economy.wallet(p) < cost) return new Result(false, NO_POINTS, Component.translatable("rtshop.growth.reset_money", String.format("%,d", cost)));
        int back = 0;
        for (String id : taken) {
            SkillTrees.Node n = t.node(id);
            if (n != null) back += n.cost();
        }
        if (cost > 0) {
            Economy.addWallet(p, -cost);
            com.rtshop.rank.Ranks.spent(p, cost);
        }
        taken.clear();
        g.points += back;
        data.setDirty();
        Jobs.applyAttributes(p);
        RtShop.LOGGER.info("[rtshop] {} 이(가) {} 스킬 트리를 되돌렸습니다 ({} G, {}점)", p.getGameProfile().getName(), job, cost, back);
        return new Result(true, OK, Component.translatable("rtshop.growth.reset_done", jobName(p, job), String.format("%,d", cost), back));
    }

    // ------------------------------------------------------------------ 화면 · 동기화

    /** 스킬 트리 화면의 내용. refresh = 열려 있을 때만 새로 고침 (명령 결과), 아니면 연다. */
    public static JsonObject view(ServerPlayer p, String focus, boolean refresh) {
        JobConfig cfg = JobConfig.get();
        JobData.Entry je = Jobs.entry(p);
        GrowthData.Entry g = entry(p);
        JsonObject o = new JsonObject();
        o.addProperty("refresh", refresh);
        o.addProperty("points", g.points);
        o.addProperty("bought", g.bought);
        o.addProperty("cost", pointCost(g.bought));
        o.addProperty("xp", xpPoints(p));
        o.addProperty("resetCost", cfg.growthResetCost);
        o.addProperty("atNpc", Jobs.nearNpc(p));
        o.addProperty("combat", je.combat);
        o.addProperty("life", je.life);
        o.addProperty("focus", focus == null || focus.isEmpty() ? (je.combat.isEmpty() ? je.life : je.combat) : focus);
        o.add("levels", levels(p, g));
        JsonArray trees = new JsonArray();
        for (SkillTrees.Tree t : SkillTrees.all().values()) {
            JobConfig.JobDef d = cfg.job(t.job());
            if (d == null) continue;
            JsonObject j = new JsonObject();
            j.addProperty("job", t.job());
            j.addProperty("name", Promotion.displayName(p, t.job(), com.rtshop.story.StoryText.t(p, d.name)));   // 4.2.1: 전직 이름
            j.addProperty("icon", d.icon);
            j.addProperty("life", t.life());
            JsonArray col = new JsonArray();
            for (int c : t.colors()) col.add(c);
            j.add("colors", col);
            JsonArray nodes = new JsonArray();
            for (SkillTrees.Node n : t.nodes()) {
                JsonObject x = new JsonObject();
                x.addProperty("id", n.id());
                x.addProperty("b", n.branch());
                x.addProperty("t", n.tier());
                x.addProperty("cost", n.cost());
                x.addProperty("lv", n.level());
                JsonObject fx = new JsonObject();
                n.effects().forEach(fx::addProperty);
                x.add("fx", fx);
                x.addProperty("taken", g.has(t.job(), n.id()));
                nodes.add(x);
            }
            j.add("nodes", nodes);
            trees.add(j);
        }
        o.add("trees", trees);
        return o;
    }

    /** 직업마다 {레벨, 경험치, 다음까지} — 생활 직업 모두 (히든 포함). */
    private static JsonObject levels(ServerPlayer p, GrowthData.Entry g) {
        JsonObject lv = new JsonObject();
        for (JobConfig.JobDef d : JobConfig.get().jobs.values()) {
            if (!JobConfig.LIFE.equals(d.slot)) continue;
            JsonArray a = new JsonArray();
            int l = g == null ? 1 : g.level(d.id);
            a.add(l);
            a.add(g == null ? 0 : g.xp(d.id));
            a.add(need(l));
            lv.add(d.id, a);
        }
        return lv;
    }

    public static void open(ServerPlayer p, String focus) {
        com.rtshop.economy.Economy.sync(p);
        send(p, view(p, focus, false));
    }

    /** 명령의 결과: 열린 화면을 새로 고치고 알림. */
    private static void answer(ServerPlayer p, Result r, String focus) {
        send(p, view(p, focus, true));
        if (p.connection != null) ShopNet.CHANNEL.send(PacketDistributor.PLAYER.with(() -> p), new ResultPacket(r.message(), r.ok()));
    }

    /** 레벨 · 포인트만 (직업 화면 · 접속할 때). */
    public static void sync(ServerPlayer p) {
        GrowthData.Entry g = peek(p);
        JsonObject o = new JsonObject();
        o.addProperty("levelsOnly", true);
        o.addProperty("points", g == null ? 0 : g.points);
        o.addProperty("promo", Promotion.currentKey(p));   // 4.3.0
        o.add("levels", levels(p, g));
        send(p, o);
    }

    private static void send(ServerPlayer p, JsonObject o) {
        if (p.connection == null || p instanceof FakePlayer) return;
        ShopNet.CHANNEL.send(PacketDistributor.PLAYER.with(() -> p), new StoryPacket(StoryPacket.SKILLS, o.toString()));
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        try {
            onLogin$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("Growth.onLogin", rtshop$t);
        }
    }

    private static void onLogin$safe(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) sync(sp);
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        try {
            onLogout$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("Growth.onLogout", rtshop$t);
        }
    }

    private static void onLogout$safe(PlayerEvent.PlayerLoggedOutEvent event) {
        BAR.remove(event.getEntity().getUUID());
        FRACTION.remove(event.getEntity().getUUID());
    }

    // ------------------------------------------------------------------ 명령

    @SubscribeEvent
    public static void onCommands(RegisterCommandsEvent event) {
        try {
            onCommands$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("Growth.onCommands", rtshop$t);
        }
    }

    private static void onCommands$safe(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("rtshop").then(Commands.literal("skills")
                .executes(ctx -> {
                    open(ctx.getSource().getPlayerOrException(), "");
                    return 1;
                })
                .then(Commands.literal("view").then(Commands.argument("job", StringArgumentType.word()).executes(ctx -> {
                    open(ctx.getSource().getPlayerOrException(), StringArgumentType.getString(ctx, "job"));
                    return 1;
                })))
                .then(Commands.literal("take").then(Commands.argument("job", StringArgumentType.word()).then(Commands.argument("node", StringArgumentType.word())
                        .executes(ctx -> {
                            ServerPlayer p = ctx.getSource().getPlayerOrException();
                            String job = StringArgumentType.getString(ctx, "job");
                            Result r = take(p, job, StringArgumentType.getString(ctx, "node"));
                            answer(p, r, job);
                            return r.ok() ? 1 : 0;
                        }))))
                .then(Commands.literal("buy")
                        .executes(ctx -> {
                            ServerPlayer p = ctx.getSource().getPlayerOrException();
                            Result r = buy(p, 1);
                            answer(p, r, "");
                            return r.ok() ? 1 : 0;
                        })
                        .then(Commands.argument("n", IntegerArgumentType.integer(1, 100)).executes(ctx -> {
                            ServerPlayer p = ctx.getSource().getPlayerOrException();
                            Result r = buy(p, IntegerArgumentType.getInteger(ctx, "n"));
                            answer(p, r, "");
                            return r.ok() ? 1 : 0;
                        })))
                .then(Commands.literal("reset").then(Commands.argument("job", StringArgumentType.word()).executes(ctx -> {
                    ServerPlayer p = ctx.getSource().getPlayerOrException();
                    String job = StringArgumentType.getString(ctx, "job");
                    Result r = reset(p, job);
                    answer(p, r, job);
                    return r.ok() ? 1 : 0;
                })))));
        // 4.2.0 전직: /rtshop promo [view <직업> | take <1|2a|2b> | trial | leave] — 전직 화면의 단추. OP: set <플레이어> <직업> <0|1|2a|2b>
        event.getDispatcher().register(Commands.literal("rtshop").then(Commands.literal("promo")
                .executes(ctx -> {
                    Promotion.open(ctx.getSource().getPlayerOrException(), "");
                    return 1;
                })
                .then(Commands.literal("view").then(Commands.argument("job", StringArgumentType.word()).executes(ctx -> {
                    Promotion.open(ctx.getSource().getPlayerOrException(), StringArgumentType.getString(ctx, "job"));
                    return 1;
                })))
                .then(Commands.literal("take").then(Commands.argument("stage", StringArgumentType.word()).executes(ctx ->
                        Promotion.command(ctx.getSource().getPlayerOrException(), "take", StringArgumentType.getString(ctx, "stage")))))
                .then(Commands.literal("trial").executes(ctx -> Promotion.command(ctx.getSource().getPlayerOrException(), "trial", null)))
                .then(Commands.literal("finish").executes(ctx -> Promotion.command(ctx.getSource().getPlayerOrException(), "finish", null)))
                .then(Commands.literal("leave").executes(ctx -> Promotion.command(ctx.getSource().getPlayerOrException(), "leave", null)))
                .then(Commands.literal("set").requires(src -> src.hasPermission(2)).then(Commands.argument("player", EntityArgument.player())
                        .then(Commands.argument("job", StringArgumentType.word()).then(Commands.argument("stage", StringArgumentType.word()).executes(ctx -> {
                            ServerPlayer p = EntityArgument.getPlayer(ctx, "player");
                            String job = StringArgumentType.getString(ctx, "job"), st = StringArgumentType.getString(ctx, "stage");
                            for (String f : new String[]{"1", "2a", "2b"}) com.rtshop.quest.QuestManager.setFlag(p, Promotion.flag(job, f), false);
                            com.rtshop.quest.QuestManager.setFlag(p, "promo_branch:" + job + ":a", false);
                            com.rtshop.quest.QuestManager.setFlag(p, "promo_branch:" + job + ":b", false);
                            if (!st.equals("0")) com.rtshop.quest.QuestManager.setFlag(p, Promotion.flag(job, "1"), true);
                            if (st.startsWith("2")) {
                                com.rtshop.quest.QuestManager.setFlag(p, Promotion.flag(job, st), true);
                                com.rtshop.quest.QuestManager.setFlag(p, "promo_branch:" + job + ":" + st.substring(1), true);
                            }
                            com.rtshop.job.Jobs.applyAttributes(p);
                            ctx.getSource().sendSuccess(() -> Component.literal("OK"), true);
                            return 1;
                        })))))));
        // OP: 레벨 · 포인트 · 경험치 정하기 (시험 · 운영)
        event.getDispatcher().register(Commands.literal("rtshop").then(Commands.literal("growth").requires(s -> s.hasPermission(2))
                .then(Commands.literal("level").then(Commands.argument("player", EntityArgument.player()).then(Commands.argument("job", StringArgumentType.word())
                        .then(Commands.argument("level", IntegerArgumentType.integer(1, MAX_LEVEL)).executes(ctx -> {
                            ServerPlayer p = EntityArgument.getPlayer(ctx, "player");
                            setLevel(p, StringArgumentType.getString(ctx, "job"), IntegerArgumentType.getInteger(ctx, "level"));
                            sync(p);
                            ctx.getSource().sendSuccess(() -> Component.literal("OK"), true);
                            return 1;
                        })))))
                .then(Commands.literal("points").then(Commands.argument("player", EntityArgument.player())
                        .then(Commands.argument("n", IntegerArgumentType.integer(0, 100000)).executes(ctx -> {
                            ServerPlayer p = EntityArgument.getPlayer(ctx, "player");
                            GrowthData data = GrowthData.get(p.server);
                            data.of(p.getUUID()).points = IntegerArgumentType.getInteger(ctx, "n");
                            data.setDirty();
                            sync(p);
                            ctx.getSource().sendSuccess(() -> Component.literal("OK"), true);
                            return 1;
                        }))))
                .then(Commands.literal("xp").then(Commands.argument("player", EntityArgument.player()).then(Commands.argument("job", StringArgumentType.word())
                        .then(Commands.argument("amount", IntegerArgumentType.integer(1, 1_000_000)).executes(ctx -> {
                            ServerPlayer p = EntityArgument.getPlayer(ctx, "player");
                            addXp(p, StringArgumentType.getString(ctx, "job"), IntegerArgumentType.getInteger(ctx, "amount"), true);
                            ctx.getSource().sendSuccess(() -> Component.literal("OK"), true);
                            return 1;
                        })))))));
    }
}
