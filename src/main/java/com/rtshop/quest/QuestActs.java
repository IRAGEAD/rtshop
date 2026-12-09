package com.rtshop.quest;

import com.rtshop.RtShop;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.ToolActions;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.ShieldBlockEvent;
import net.minecraftforge.event.entity.player.ItemFishedEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

import java.lang.reflect.Method;
import java.util.Locale;

/**
 * 3.87 (사용자 11-29 M-27 "직업 선행 퀘스트 - 반복되는 납품 형식이 아닌 그 직업을 체험할 수 있는 형식으로", M-49 "몹 처치나 아이템 제출 방식이
 * 지나치게 반복되지 않도록"): 해 보는 목표(만들기 · 사기 · 팔기 · 거두기 · 캐기 · 낚기 · 주문 · 버티기)와 처치 목표의 무기 조건을 채운다.
 * 진행은 QuestManager.bump 로 (퀘스트를 받은 뒤에 한 것만).
 */
@Mod.EventBusSubscriber(modid = RtShop.MODID)
public final class QuestActs {
    private QuestActs() {
    }

    // ------------------------------------------------------------------ 만들기

    /** 조합대 · 작업대 칸에서 꺼낸 것 (한 번 만들 때마다). */
    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onCrafted(PlayerEvent.ItemCraftedEvent event) {
        try {
            onCrafted$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("QuestActs.onCrafted", rtshop$t);
        }
    }

    private static void onCrafted$safe(PlayerEvent.ItemCraftedEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer sp) || event.getCrafting().isEmpty()) return;
        com.rtshop.job.CookMade.onMade(sp, event.getCrafting(), event.getEntity().containerMenu.getCarried() == event.getCrafting());
        made(sp, event.getCrafting(), event.getCrafting().getCount());
    }

    /** 화로 · 훈연기 · 용광로의 결과 칸에서 꺼낸 것. */
    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onSmelted(PlayerEvent.ItemSmeltedEvent event) {
        try {
            onSmelted$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("QuestActs.onSmelted", rtshop$t);
        }
    }

    private static void onSmelted$safe(PlayerEvent.ItemSmeltedEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer sp) || event.getSmelting().isEmpty()) return;
        com.rtshop.job.CookMade.onMade(sp, event.getSmelting(), event.getEntity().containerMenu.getCarried() == event.getSmelting());
        made(sp, event.getSmelting(), event.getSmelting().getCount());
        com.rtshop.growth.Growth.made(sp, event.getSmelting(), event.getSmelting().getCount());   // 4.1.0: 요리사 직업 경험치 (조합대는 빼고 — 손요리가 아님)
    }

    /** 만들기 목표를 채운다 (요리 모드 기구에서 받은 음식도 CookMade 가 여기로 보낸다). */
    public static void made(ServerPlayer sp, ItemStack stack, int count) {
        if (count <= 0 || stack.isEmpty()) return;
        ItemStack one = stack.copyWithCount(1);
        QuestManager.bump(sp, QuestDef.Type.CRAFT, ob -> QuestManager.itemTarget(one, ob.target), count);
    }

    // ------------------------------------------------------------------ 상점

    /** 상점에서 사거나(sell=false) 팔았다(sell=true). ShopServer 가 부른다. */
    public static void traded(ServerPlayer sp, String shopId, ItemStack stack, int count, boolean sell) {
        if (count <= 0 || stack.isEmpty()) return;
        ItemStack one = stack.copyWithCount(1);
        QuestManager.bump(sp, sell ? QuestDef.Type.SELL : QuestDef.Type.BUY,
                ob -> (ob.at.isEmpty() || ob.at.equals(shopId)) && QuestManager.itemTarget(one, ob.target), count);
    }

    // ------------------------------------------------------------------ 거두기 · 캐기

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onBreak(BlockEvent.BreakEvent event) {
        try {
            onBreak$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("QuestActs.onBreak", rtshop$t);
        }
    }

    private static void onBreak$safe(BlockEvent.BreakEvent event) {
        if (event.isCanceled() || !(event.getPlayer() instanceof ServerPlayer sp) || sp.isCreative()) return;
        BlockState state = event.getState();
        if (ripe(state)) harvested(sp, state);
        QuestManager.bump(sp, QuestDef.Type.MINE, ob -> blockTarget(state, ob.target), 1);
    }

    /** 다 자란 작물을 거뒀다 (부수기 · 오른쪽 클릭 수확 FarmEvents.harvestOne). */
    public static void harvested(ServerPlayer sp, BlockState state) {
        QuestManager.bump(sp, QuestDef.Type.HARVEST, ob -> "*".equals(ob.target) || blockTarget(state, ob.target), 1);
    }

    /** 거둘 때가 된 작물인가: 다 자란 작물 · 네더 사마귀 · 코코아, 그리고 수박 · 호박 블록. */
    public static boolean ripe(BlockState state) {
        return com.rtshop.farm.FarmEvents.harvestable(state) || state.getBlock() instanceof net.minecraft.world.level.block.StemGrownBlock;
    }

    public static boolean blockTarget(BlockState state, String target) {
        if (target == null || target.isEmpty()) return false;
        if ("*".equals(target)) return true;
        if (target.startsWith("#")) {
            return state.is(TagKey.create(Registries.BLOCK, new ResourceLocation(target.substring(1))));
        }
        ResourceLocation id = ForgeRegistries.BLOCKS.getKey(state.getBlock());
        return id != null && id.toString().equals(target);
    }

    // ------------------------------------------------------------------ 낚기

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onFished(ItemFishedEvent event) {
        try {
            onFished$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("QuestActs.onFished", rtshop$t);
        }
    }

    private static void onFished$safe(ItemFishedEvent event) {
        if (event.isCanceled() || !(event.getEntity() instanceof ServerPlayer sp)) return;
        for (ItemStack s : event.getDrops()) fished(sp, s);
    }

    public static void fished(ServerPlayer sp, ItemStack s) {
        if (s.isEmpty()) return;
        ItemStack one = s.copyWithCount(1);
        QuestManager.bump(sp, QuestDef.Type.FISH, ob -> QuestManager.itemTarget(one, ob.target), s.getCount());
    }

    // ------------------------------------------------------------------ 주문

    /** 주문을 하나 썼다 (Iron's Spells 의 SpellOnCastEvent, RPG 시리즈는 SpellMana 가 부른다). spell: 주문 ID ("" = 모름). */
    public static void cast(ServerPlayer sp, String spell) {
        String id = spell == null ? "" : spell;
        QuestManager.bump(sp, QuestDef.Type.CAST, ob -> "*".equals(ob.target) || ob.target.equals(id), 1);
    }

    private static boolean ironsHooked;

    /** Iron's Spells 가 있으면 SpellOnCastEvent 를 듣는다 (리플렉션 — 모드가 없어도 돌아간다). */
    @SuppressWarnings("unchecked")
    public static synchronized void hookIrons() {
        if (ironsHooked) return;
        try {
            Class<?> c = Class.forName("io.redspace.ironsspellbooks.api.events.SpellOnCastEvent");
            Method getEntity = c.getMethod("getEntity");
            Method getSpell = null;
            for (String n : new String[]{"getSpellId", "getSpell"}) {
                try {
                    getSpell = c.getMethod(n);
                    break;
                } catch (NoSuchMethodException ignored) {
                }
            }
            final Method spellM = getSpell;
            MinecraftForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, (Class<Event>) c, ev -> {
                try {
                    if (ev.isCancelable() && ev.isCanceled()) return;
                    Object who = getEntity.invoke(ev);
                    if (!(who instanceof ServerPlayer sp)) return;
                    String id = "";
                    if (spellM != null) {
                        Object s = spellM.invoke(ev);
                        if (s != null) {
                            try {
                                id = String.valueOf(s.getClass().getMethod("getSpellId").invoke(s));
                            } catch (Throwable t) {
                                id = String.valueOf(s);
                            }
                        }
                    }
                    cast(sp, id);
                } catch (Throwable ignored) {
                    // 판이 다르면 세지 않는다
                }
            });
            ironsHooked = true;
            RtShop.LOGGER.info("[rtshop] 퀘스트의 주문 목표: Iron's Spells 주문을 셉니다");
        } catch (Throwable t) {
            // Iron's Spells 없음
        }
    }

    public static boolean ironsHookedForTest() {
        return ironsHooked;
    }

    // ------------------------------------------------------------------ 버티기

    /** 방패로 막았다 (막은 피해만큼). */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onShield(ShieldBlockEvent event) {
        try {
            onShield$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("QuestActs.onShield", rtshop$t);
        }
    }

    private static void onShield$safe(ShieldBlockEvent event) {
        if (event.isCanceled() || !(event.getEntity() instanceof ServerPlayer sp)) return;
        if (!(event.getDamageSource().getEntity() instanceof Enemy)) return;
        endured(sp, event.getBlockedDamage());
    }

    /** 방패를 든 채 몬스터에게 맞았다 (받은 피해만큼 — Epic Fight 의 막기처럼 바닐라 막기를 거치지 않는 것도 센다). */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onHurt(LivingDamageEvent event) {
        try {
            onHurt$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("QuestActs.onHurt", rtshop$t);
        }
    }

    private static void onHurt$safe(LivingDamageEvent event) {
        if (event.isCanceled() || !(event.getEntity() instanceof ServerPlayer sp)) return;
        if (!(event.getSource().getEntity() instanceof Enemy) || !holdsShield(sp)) return;
        endured(sp, event.getAmount());
    }

    public static void endured(ServerPlayer sp, float amount) {
        int n = (int) Math.ceil(Math.max(0, amount) - 1.0e-4);
        if (n > 0) QuestManager.bump(sp, QuestDef.Type.ENDURE, ob -> true, n);
    }

    public static boolean holdsShield(ServerPlayer sp) {
        return shield(sp.getMainHandItem()) || shield(sp.getOffhandItem());
    }

    private static boolean shield(ItemStack s) {
        return !s.isEmpty() && s.canPerformAction(ToolActions.SHIELD_BLOCK);
    }

    // ------------------------------------------------------------------ 처치의 무기 조건

    /**
     * 처치 목표의 무기 조건 with 에 맞는가. 무기 종류는 직업 설정의 무기 분류(JobConfig.baseWeaponType)로 본다.
     * 근접 무기는 직접 때린 것만, 활 · 석궁은 화살로 잡은 것도, magic 은 주문 피해, ranged 는 투사체, shield 는 방패를 든 채.
     */
    public static boolean withOk(ServerPlayer p, DamageSource src, String with) {
        return withOk(p, src, with, null);
    }

    /** 4.3.0: low = 그 사람의 체력이 반 아래 (버서커 의뢰) · far = 20칸 밖에서 쏜 것 (스나이퍼 의뢰, victim 이 있어야). */
    public static boolean withOk(ServerPlayer p, DamageSource src, String with, net.minecraft.world.entity.LivingEntity victim) {
        if (with == null || with.isBlank()) return true;
        if (src == null) return false;
        Entity direct = src.getDirectEntity();
        boolean byHand = direct == p;
        String held;
        try {
            held = com.rtshop.job.JobConfig.get().baseWeaponType(p.getMainHandItem());
        } catch (Throwable t) {
            held = "";
        }
        for (String raw : with.split(",")) {
            String w = raw.trim().toLowerCase(Locale.ROOT);
            if (w.isEmpty()) continue;
            switch (w) {
                case "magic", "spell" -> {
                    if (com.rtshop.job.WeaponTypes.isMagic(src)) return true;
                }
                case "crit" -> {
                    // 4.2.0: 치명타로 잡았다 (이번 틱에 치명타를 냄 — 소드마스터 전직 의뢰)
                    if (direct == p && com.rtshop.growth.PromoAbilities.critNow(p)) return true;
                }
                case "low" -> {
                    // 4.3.0: 체력이 반 아래일 때 (버서커 전직 의뢰)
                    if (p.getHealth() <= p.getMaxHealth() * 0.5F) return true;
                }
                case "far" -> {
                    // 4.3.0: 20칸 밖에서 쏴서 (스나이퍼 전직 의뢰)
                    if (victim != null && direct instanceof Projectile pr && pr.getOwner() == p && p.distanceTo(victim) >= 20.0F) return true;
                }
                case "ranged" -> {
                    if (direct instanceof Projectile pr && pr.getOwner() == p) return true;
                }
                case "shield" -> {
                    if (holdsShield(p)) return true;
                }
                case "bow", "crossbow" -> {
                    // 화살은 활 · 석궁으로만 쏜다 (쏜 뒤에 무기를 바꿔 들었어도 센다)
                    if (direct instanceof AbstractArrow ar && ar.getOwner() == p) return true;
                    if (!byHand && direct instanceof Projectile pr && pr.getOwner() == p && w.equals(held)) return true;
                }
                case "staff" -> {
                    if (w.equals(held) && (byHand || com.rtshop.job.WeaponTypes.isMagic(src))) return true;
                }
                default -> {
                    if (byHand && w.equals(held)) return true;
                }
            }
        }
        return false;
    }

    @SubscribeEvent
    public static void onStarting(net.minecraftforge.event.server.ServerStartingEvent event) {
        try {
            onStarting$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("QuestActs.onStarting", rtshop$t);
        }
    }

    private static void onStarting$safe(net.minecraftforge.event.server.ServerStartingEvent event) {
        hookIrons();
    }
}
