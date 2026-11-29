package com.rtshop.shop;

import com.rtshop.RtShop;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.registries.ForgeRegistries;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;

/**
 * 3.85 (사용자 11-29 M-18 · M-46 · M-48 · M-60): 대마법사 엘리스의 마법 상점 (상점 ID magic, 기본 파일 rtshop_defaults/magic.json).
 * <ul>
 * <li>잉크 다섯 등급 · 기본 마법서(구리 · 철 · 금 · 다이아몬드 · 네더라이트)는 상점 파일의 items 에 적는다 (마법서는 autoMarkup 1.5 = 자동 값의 1.5배).</li>
 * <li>주문서(Iron's Spells 의 scroll)는 상점 파일의 "scrolls" 설정대로 여기서 만든다: 가장 낮은 등급(일반)에서 쓸 수 있는 주문마다 한 장, 그 등급의 가장 낮은 단계로.</li>
 * <li>마법서 · 주문서 구분은 categories 의 "job": "mage" 로 마법사만 산다 (ShopServer).</li>
 * <li>주문을 쓰는 몹(Iron's Spells 의 AbstractSpellCastingMob)을 플레이어가 잡으면 casterDropChance 의 확률로 낮은 등급 주문서 한 장 (MobRules.onDrops).</li>
 * </ul>
 * Iron's Spells 는 컴파일 때 없으므로 모두 리플렉션으로 부른다. 모드가 없으면 주문서는 0장, 드롭도 없다.
 */
public final class MagicShop {
    private MagicShop() {
    }

    public static final String ID = "magic";
    public static final String SCROLL_ITEM = "irons_spellbooks:scroll";
    private static final String CASTER_CLASS = "io.redspace.ironsspellbooks.entity.mobs.abstract_spell_casting_mob.AbstractSpellCastingMob";

    /** 마지막으로 상점에 올린 주문서 (몹 드롭이 여기서 고른다). */
    private static volatile List<ItemStack> lastScrolls = List.of();
    /** 주문 쓰는 몹이 주문서를 떨어뜨리는 확률 (상점 파일 scrolls.casterDropChance). */
    public static volatile double casterDropChance = 0.05;
    /** 점검용: 굴림을 정한다 (음수 = 진짜 무작위) · 마지막에 만든 주문서 수 · 마지막 오류. */
    public static double testRoll = -1;
    public static volatile int lastScrollCountForTest;
    public static volatile String errorForTest = "";
    private static Class<?> casterClass;
    private static boolean casterLooked;

    /**
     * 이 등급(0 일반 · 1 고급 · 2 희귀 · 3 영웅 · 4 전설)에서 쓸 수 있는 주문의 주문서 (그 등급의 가장 낮은 단계). mods 가 비어 있지 않으면 그 모드의 주문만.
     * 쓸 수 없게 꺼 둔 주문 · 배워야 하는 주문(옛 지식) · 주문 제작대에서 만들 수 없는 주문은 뺀다.
     */
    public static List<ItemStack> scrolls(int rarity, Collection<String> mods) {
        List<ItemStack> out = new ArrayList<>();
        ResourceLocation sid = ResourceLocation.tryParse(SCROLL_ITEM);
        Item scroll = sid == null || !ForgeRegistries.ITEMS.containsKey(sid) ? null : ForgeRegistries.ITEMS.getValue(sid);
        if (scroll == null || scroll == Items.AIR) {
            lastScrollCountForTest = 0;
            return out;
        }
        try {
            Class<?> reg = Class.forName("io.redspace.ironsspellbooks.api.registry.SpellRegistry");
            Class<?> abs = Class.forName("io.redspace.ironsspellbooks.api.spells.AbstractSpell");
            Class<?> isc = Class.forName("io.redspace.ironsspellbooks.api.spells.ISpellContainer");
            Class<?> rarityEnum = Class.forName("io.redspace.ironsspellbooks.api.spells.SpellRarity");
            Object sup = reg.getField("REGISTRY").get(null);
            Object registry = ((java.util.function.Supplier<?>) sup).get();
            Collection<?> all = ((net.minecraftforge.registries.IForgeRegistry<?>) registry).getValues();
            Object[] rarities = rarityEnum.getEnumConstants();
            int r = Math.max(0, Math.min(rarities.length - 1, rarity));
            Object rar = rarities[r];
            Method resource = abs.getMethod("getSpellResource");
            Method enabled = abs.getMethod("isEnabled");
            Method minRarity = abs.getMethod("getMinRarity");
            Method maxRarity = abs.getMethod("getMaxRarity");
            Method minLevelFor = abs.getMethod("getMinLevelForRarity", rarityEnum);
            Method learning = abs.getMethod("requiresLearning");
            Method crafting = abs.getMethod("allowCrafting");
            Method create = isc.getMethod("createScrollContainer", abs, int.class, ItemStack.class);
            Method set = isc.getMethod("set", ItemStack.class, isc);
            List<Object[]> picked = new ArrayList<>();
            for (Object sp : all) {
                try {
                    ResourceLocation id = (ResourceLocation) resource.invoke(sp);
                    if (id == null || id.getPath().equals("none")) continue;
                    if (mods != null && !mods.isEmpty() && !mods.contains(id.getNamespace())) continue;
                    if (!(Boolean) enabled.invoke(sp) || (Boolean) learning.invoke(sp) || !(Boolean) crafting.invoke(sp)) continue;
                    if ((Integer) minRarity.invoke(sp) > r || (Integer) maxRarity.invoke(sp) < r) continue;
                    int level = (Integer) minLevelFor.invoke(sp, rar);
                    if (level < 1) continue;
                    picked.add(new Object[]{id.toString(), sp, level});
                } catch (Throwable ignored) {
                    // 주문 하나가 이상해도 나머지는 올린다
                }
            }
            picked.sort(Comparator.comparing(o -> (String) o[0]));
            for (Object[] o : picked) {
                ItemStack st = new ItemStack(scroll);
                Object c = create.invoke(null, o[1], (Integer) o[2], st);
                set.invoke(null, st, c);
                out.add(st);
            }
        } catch (Throwable t) {
            errorForTest = t.toString();
            RtShop.LOGGER.warn("[rtshop] Iron's Spells 의 주문서를 만들지 못했습니다: {}", t.toString());
        }
        lastScrollCountForTest = out.size();
        return out;
    }

    /**
     * 3.87 (M-27 마법사 선행 퀘스트의 보상): 주문 하나의 두루마리 (그 주문이 나오는 가장 낮은 등급의 가장 낮은 단계). 못 만들면 빈 것.
     * 퀘스트 보상 "irons_spellbooks:scroll{spell:\"주문ID\"}" 을 QuestManager 가 이것으로 바꾼다.
     */
    public static ItemStack scrollOf(String spellId) {
        ResourceLocation sid = ResourceLocation.tryParse(SCROLL_ITEM);
        ResourceLocation want = ResourceLocation.tryParse(spellId == null ? "" : spellId);
        Item scroll = sid == null || !ForgeRegistries.ITEMS.containsKey(sid) ? null : ForgeRegistries.ITEMS.getValue(sid);
        if (scroll == null || scroll == Items.AIR || want == null) return ItemStack.EMPTY;
        try {
            Class<?> reg = Class.forName("io.redspace.ironsspellbooks.api.registry.SpellRegistry");
            Class<?> abs = Class.forName("io.redspace.ironsspellbooks.api.spells.AbstractSpell");
            Class<?> isc = Class.forName("io.redspace.ironsspellbooks.api.spells.ISpellContainer");
            Class<?> rarityEnum = Class.forName("io.redspace.ironsspellbooks.api.spells.SpellRarity");
            Object registry = ((java.util.function.Supplier<?>) reg.getField("REGISTRY").get(null)).get();
            Object sp = ((net.minecraftforge.registries.IForgeRegistry<?>) registry).getValue(want);
            if (sp == null) return ItemStack.EMPTY;
            int minR = (Integer) abs.getMethod("getMinRarity").invoke(sp);
            Object[] rarities = rarityEnum.getEnumConstants();
            Object rar = rarities[Math.max(0, Math.min(rarities.length - 1, minR))];
            int level = Math.max(1, (Integer) abs.getMethod("getMinLevelForRarity", rarityEnum).invoke(sp, rar));
            ItemStack st = new ItemStack(scroll);
            Object c = isc.getMethod("createScrollContainer", abs, int.class, ItemStack.class).invoke(null, sp, level, st);
            isc.getMethod("set", ItemStack.class, isc).invoke(null, st, c);
            return st;
        } catch (Throwable t) {
            errorForTest = t.toString();
            return ItemStack.EMPTY;
        }
    }

    /** 상점에 올린 주문서를 기억해 둔다 (몹 드롭용). */
    static void remember(List<ItemStack> list) {
        List<ItemStack> copy = new ArrayList<>();
        for (ItemStack s : list) copy.add(s.copy());
        lastScrolls = List.copyOf(copy);
    }

    public static List<ItemStack> lastScrolls() {
        return lastScrolls;
    }

    /** Iron's Spells 의 주문 쓰는 몹인가 (드래곤 같은 다른 모드의 보스는 아니다). */
    public static boolean caster(Entity e) {
        if (e == null) return false;
        if (!casterLooked) {
            casterLooked = true;
            try {
                casterClass = Class.forName(CASTER_CLASS);
            } catch (Throwable ignored) {
                casterClass = null;
            }
        }
        return casterClass != null && casterClass.isInstance(e);
    }

    /**
     * 3.85 (M-60): 플레이어가 주문 쓰는 몹을 잡았다 — casterDropChance 의 확률로 낮은 등급 주문서 한 장 (떨어뜨릴 것, 없으면 null).
     * 드롭 정리(모드 아이템 빼기) 뒤에 더하므로 MobRules 가 부른 자리에서 그대로 떨어진다.
     */
    public static ItemEntity casterDrop(LivingEntity dead, Object killer) {
        if (dead == null || !(killer instanceof Player) || dead.level().isClientSide() || !caster(dead)) return null;
        List<ItemStack> pool = lastScrolls;
        if (pool.isEmpty() || casterDropChance <= 0) return null;
        double roll = testRoll >= 0 ? testRoll : dead.getRandom().nextDouble();
        if (roll >= casterDropChance) return null;
        ItemStack pick = pool.get(dead.getRandom().nextInt(pool.size())).copy();
        return new ItemEntity(dead.level(), dead.getX(), dead.getY() + 0.3, dead.getZ(), pick);
    }
}
