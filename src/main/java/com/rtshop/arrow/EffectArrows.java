package com.rtshop.arrow;

import com.rtshop.RtShop;
import com.rtshop.item.ModItems;
import net.minecraft.core.Position;
import net.minecraft.core.dispenser.AbstractProjectileDispenseBehavior;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionUtils;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 4.0.0 효과 화살 (사용자 12-08 메모 46 · 14:35 답 「그림 = 나 · 머리 모양」 · 「종류를 더 · 값을 잘 조정」): 등록 · 장 잠금 · 디스펜서.
 * 아이템은 ModItems.ITEMS 에 (RT Shop 창작 탭에 저절로), 엔티티는 하나(rtshop:effect_arrow)에 종류를 실음.
 */
public final class EffectArrows {
    private EffectArrows() {
    }

    public static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, RtShop.MODID);
    public static final RegistryObject<EntityType<EffectArrow>> EFFECT_ARROW = ENTITIES.register("effect_arrow",
            () -> EntityType.Builder.<EffectArrow>of(EffectArrow::new, MobCategory.MISC).sized(0.5F, 0.5F).clientTrackingRange(6).updateInterval(20)
                    .build(RtShop.MODID + ":effect_arrow"));   // 4.4.0: 64 → 96칸 (로켓의 날아가는 소리가 들리는 거리만큼 화면 쪽이 화살을 앎)
    /** 4.4.0 지뢰 화살이 묻은 지뢰 (바닥의 납작한 엔티티). */
    public static final RegistryObject<EntityType<ArrowMine>> ARROW_MINE = ENTITIES.register("arrow_mine",
            () -> EntityType.Builder.<ArrowMine>of(ArrowMine::new, MobCategory.MISC).sized(0.6F, 0.1F).clientTrackingRange(4).updateInterval(20)
                    .build(RtShop.MODID + ":arrow_mine"));
    /** 4.4.0 산탄 화살의 한 알. */
    public static final RegistryObject<EntityType<ScatterPellet>> SCATTER_PELLET = ENTITIES.register("scatter_pellet",
            () -> EntityType.Builder.<ScatterPellet>of(ScatterPellet::new, MobCategory.MISC).sized(0.2F, 0.2F).clientTrackingRange(4).updateInterval(20)
                    .build(RtShop.MODID + ":scatter_pellet"));
    /** 4.0.0 최초의 불꽃 (숨은 이야기 「최초의 불꽃」으로 한 사람에 한 발 — FirstFlame). */
    public static final RegistryObject<EntityType<FirstFlameArrow>> FIRST_FLAME_ARROW = ENTITIES.register("first_flame_arrow",
            () -> EntityType.Builder.<FirstFlameArrow>of(FirstFlameArrow::new, MobCategory.MISC).sized(0.5F, 0.5F).clientTrackingRange(8).updateInterval(2)
                    .build(RtShop.MODID + ":first_flame_arrow"));
    public static final RegistryObject<Item> FIRST_FLAME = ModItems.ITEMS.register("first_flame_arrow",
            () -> new FirstFlameArrowItem(new Item.Properties().stacksTo(1).rarity(net.minecraft.world.item.Rarity.EPIC).fireResistant()));
    private static final Map<ArrowKind, RegistryObject<Item>> ITEMS = new EnumMap<>(ArrowKind.class);

    static {
        for (ArrowKind k : ArrowKind.values()) {
            ITEMS.put(k, ModItems.ITEMS.register(k.itemId(), () -> new EffectArrowItem(k, new Item.Properties())));
        }
    }

    /** 분열 화살이 곁으로 낸 화살 표시 (줍지 못함 · 시험에서 셈). */
    public static final String SPLIT_CHILD = "rtshop_split_child";
    /** 표식이 끝나는 게임 시간 (엔티티의 persistent data). */
    public static final String MARK_KEY = "rtshop_mark_until";

    public static void register(IEventBus bus) {
        ENTITIES.register(bus);
    }

    public static Item item(ArrowKind k) {
        return ITEMS.get(k).get();
    }

    /** 공통 설정 때: 디스펜서가 효과 화살을 쏜다 (주인이 없으니 조명 화살은 횃불을 세우지 않는다). */
    public static void registerDispensers() {
        for (ArrowKind k : ArrowKind.values()) {
            DispenserBlock.registerBehavior(item(k), new AbstractProjectileDispenseBehavior() {
                @Override
                protected Projectile getProjectile(Level level, Position pos, ItemStack stack) {
                    EffectArrow a = new EffectArrow(level, pos.x(), pos.y(), pos.z(), k);
                    a.pickup = AbstractArrow.Pickup.ALLOWED;
                    return a;
                }
            });
        }
    }

    /** 보스 · 플레이어: 서리는 짧게, 속박은 느림 II 1초. */
    public static boolean tough(LivingEntity e) {
        return e instanceof Player || com.rtshop.party.BossCredit.isBoss(e) || e.getType().is(net.minecraftforge.common.Tags.EntityTypes.BOSSES);
    }

    public static void mark(LivingEntity e, int ticks) {
        e.getPersistentData().putLong(MARK_KEY, e.level().getGameTime() + ticks);
    }

    public static boolean marked(LivingEntity e) {
        return e.getPersistentData().getLong(MARK_KEY) > e.level().getGameTime();
    }

    // ------------------------------------------------------------------ 장 잠금 (상점)

    /**
     * 4.9.6 (사용자 12-12 20:30 「화살 구매도 다른 장비들처럼 단계적으로 해금되게」 — 고른 안 「장비 단계에 맞추기」):
     * 잠금 이름은 장비와 같은 단계 — 「1장 중반」 (희귀 장비와 같이, 세 끝을 떠날 때) · 「1장」 (1장을 마치면, 영웅 장비와 같이) · 「2장」 · 「3장」 (그 장을 마치면).
     * 처음부터는 일반 · 조명 · 바람 화살만. 만들기는 언제나 (조합법은 그대로).
     */
    public static final String MID1 = "1장 중반";

    /** 상점에서 장으로 잠그는 화살의 열쇠: 효과 화살은 아이템 ID, 물약 화살은 "minecraft:tipped_arrow#물약", 분광 화살. 그 밖은 null. */
    public static String gateKey(ItemStack s) {
        if (s.isEmpty()) return null;
        if (s.getItem() instanceof EffectArrowItem) {
            ResourceLocation rl = ForgeRegistries.ITEMS.getKey(s.getItem());
            return rl == null ? null : rl.toString();
        }
        if (s.is(Items.TIPPED_ARROW)) {
            ResourceLocation rl = ForgeRegistries.POTIONS.getKey(PotionUtils.getPotion(s));
            return rl == null ? null : "minecraft:tipped_arrow#" + rl.getPath();
        }
        if (s.is(Items.SPECTRAL_ARROW)) return "minecraft:spectral_arrow";
        return null;
    }

    /** 효과 화살의 잠금 이름 (null = 처음부터): 불꽃 · 서리는 1장 중반, 장 n (2 ~ 4) 은 (n-1)장을 마친 뒤. */
    public static String lockName(ArrowKind k) {
        if (k == ArrowKind.FIRE || k == ArrowKind.FROST) return MID1;
        return k.chapter > 1 ? (k.chapter - 1) + "장" : null;
    }

    /** 열쇠마다 잠금 이름 (그 단계를 지나야 장비 상인이 판다 — 처음부터 파는 것은 빠짐). */
    public static Map<String, String> gates() {
        Map<String, String> m = new LinkedHashMap<>();
        for (ArrowKind k : ArrowKind.values()) {
            String lock = lockName(k);
            if (lock != null) m.put(RtShop.MODID + ":" + k.itemId(), lock);
        }
        m.put("minecraft:spectral_arrow", MID1);
        // 물약 화살: 독 · 느림 · 나약함은 1장 중반, 치유 · 고통은 1장을 마친 뒤 (한 발에 피해 6 — 1장 보스전이 너무 쉬워짐)
        for (net.minecraft.world.item.alchemy.Potion pt : new net.minecraft.world.item.alchemy.Potion[]{Potions.POISON, Potions.LONG_POISON, Potions.STRONG_POISON,
                Potions.SLOWNESS, Potions.LONG_SLOWNESS, Potions.STRONG_SLOWNESS, Potions.WEAKNESS, Potions.LONG_WEAKNESS}) {
            ResourceLocation rl = ForgeRegistries.POTIONS.getKey(pt);
            if (rl != null) m.put("minecraft:tipped_arrow#" + rl.getPath(), MID1);
        }
        for (net.minecraft.world.item.alchemy.Potion pt : new net.minecraft.world.item.alchemy.Potion[]{Potions.HEALING, Potions.STRONG_HEALING, Potions.HARMING, Potions.STRONG_HARMING}) {
            ResourceLocation rl = ForgeRegistries.POTIONS.getKey(pt);
            if (rl != null) m.put("minecraft:tipped_arrow#" + rl.getPath(), "1장");
        }
        return m;
    }

    /** 이 사람이 이 단계를 지났는가 (잠금 이름: "1장 중반" · "1장" · "2장" · "3장", 비었으면 열림). */
    public static boolean open(ServerPlayer p, String lock) {
        if (lock == null || lock.isEmpty()) return true;
        if (MID1.equals(lock)) return com.rtshop.story.StoryGates.midChapter1Done(p);
        int at = lock.indexOf('장');
        try {
            return at <= 0 || com.rtshop.story.StoryGates.chapterDone(p, Integer.parseInt(lock.substring(0, at).trim()));
        } catch (NumberFormatException e) {
            return true;
        }
    }

    /** 이 사람에게 이 화살이 잠겨 있으면 잠금 이름 ("1장 중반" · "1장" · "2장" · "3장" — 그 단계를 지나야 열림), 아니면 null. */
    public static String lockFor(ServerPlayer p, ItemStack s) {
        String key = gateKey(s);
        if (key == null) return null;
        String lock = gates().get(key);
        return lock == null || open(p, lock) ? null : lock;
    }
}
