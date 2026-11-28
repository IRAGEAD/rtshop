package com.rtshop.story;

import com.rtshop.quest.QuestDef;
import com.rtshop.quest.QuestManager;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 3.85 (사용자 11-29 M-52 "흔적 유적에서 도기 조각을 찾아 납품하는 퀘스트에서 흔적 유적 하나의 자갈을 모두 뒤져도 도기 조각이 나오지 않을 경우의 문제를 해결"):
 * 도기 조각을 건네 달라는 퀘스트(1장 「흙 속의 잉크 점」 등)를 하는 중이고 아직 모자라면, 수상한 자갈 · 모래를 붓으로 털 때
 * 도기 조각이 나오지 않은 횟수를 센다. 매번 CHANCE 의 확률로, 늦어도 PITY 번째에는 그곳(흔적 유적 · 사막 피라미드 · 우물 · 바다 유적)의 도기 조각 하나가 대신 나온다.
 * 퀘스트가 없거나 이미 넉넉하면 원래 고고학 전리품 그대로.
 */
public final class SherdPity {
    private SherdPity() {
    }

    /** 도기 조각이 나오지 않은 털기 횟수 (사람마다). 서버를 다시 켜면 처음부터. */
    private static final Map<UUID, Integer> MISSES = new ConcurrentHashMap<>();
    /** 털 때마다 도기 조각으로 바꾸는 확률. */
    public static final double CHANCE = 0.25;
    /** 이만큼 연달아 나오지 않으면 다음에는 반드시 (넷째 털기에는 꼭). */
    public static final int PITY = 3;
    public static final String TAG = "#minecraft:decorated_pot_sherds";
    /** 점검용: 굴림을 정한다 (음수 = 진짜 무작위). */
    public static double testRoll = -1;

    private static final String[] TRAIL = {"burn", "danger", "friend", "heart", "heartbreak", "howl", "sheaf"};
    private static final String[] PYRAMID = {"archer", "miner", "prize", "skull"};
    private static final String[] WELL = {"arms_up", "brewer"};
    private static final String[] OCEAN_COLD = {"blade", "explorer", "mourner", "plenty"};
    private static final String[] OCEAN_WARM = {"angler", "shelter", "snort"};

    /** 고고학 전리품표(archaeology/*)를 털었다: 필요하면 도기 조각으로 바꾼다. LootRules 가 부른다. */
    public static void apply(ObjectArrayList<ItemStack> loot, LootContext ctx) {
        ResourceLocation table = ctx.getQueriedLootTableId();
        if (table == null || !table.getPath().startsWith("archaeology/")) return;
        if (!(ctx.getParamOrNull(LootContextParams.THIS_ENTITY) instanceof ServerPlayer p)) return;
        if (!wanted(p)) {
            MISSES.remove(p.getUUID());
            return;
        }
        boolean got = false;
        for (ItemStack s : loot) {
            if (s.is(ItemTags.DECORATED_POT_SHERDS)) got = true;
        }
        if (got) {
            MISSES.remove(p.getUUID());
            return;
        }
        int miss = MISSES.getOrDefault(p.getUUID(), 0);
        double roll = testRoll >= 0 ? testRoll : ctx.getRandom().nextDouble();
        if (miss < PITY && roll >= CHANCE) {
            MISSES.put(p.getUUID(), miss + 1);
            return;
        }
        Item sherd = pick(table.getPath(), ctx.getRandom().nextInt(64));
        if (sherd == null) return;
        loot.clear();
        loot.add(new ItemStack(sherd));
        MISSES.remove(p.getUUID());
    }

    /** 진행 중인 퀘스트가 도기 조각을 더 건네 달라고 하는가. */
    public static boolean wanted(ServerPlayer p) {
        for (QuestDef q : QuestManager.activeQuests(p)) {
            for (QuestDef.Objective ob : q.objectives) {
                if (ob.type != QuestDef.Type.DELIVER || !QuestDef.modOk(ob.mod)) continue;
                if (!sherdTarget(ob.target)) continue;
                if (QuestManager.countItems(p, ob.target) < ob.count) return true;
            }
        }
        return false;
    }

    private static boolean sherdTarget(String target) {
        if (target == null) return false;
        if (target.equals(TAG)) return true;
        return !target.startsWith("#") && target.endsWith("_pottery_sherd");
    }

    /** 그곳의 도기 조각 하나 (없는 것은 건너뛴다). */
    static Item pick(String path, int r) {
        String[] set = path.contains("desert_pyramid") ? PYRAMID : path.contains("desert_well") ? WELL
                : path.contains("ocean_ruin_cold") ? OCEAN_COLD : path.contains("ocean_ruin_warm") ? OCEAN_WARM : TRAIL;
        List<Item> ok = new ArrayList<>();
        for (String n : set) {
            Item i = ForgeRegistries.ITEMS.getValue(new ResourceLocation("minecraft", n + "_pottery_sherd"));
            if (i != null && i != Items.AIR) ok.add(i);
        }
        return ok.isEmpty() ? null : ok.get(Math.floorMod(r, ok.size()));
    }

    /** 점검용: 이 사람의 연달아 나오지 않은 횟수. */
    public static int missesForTest(ServerPlayer p) {
        return MISSES.getOrDefault(p.getUUID(), 0);
    }

    public static void resetForTest(ServerPlayer p) {
        MISSES.remove(p.getUUID());
    }
}
