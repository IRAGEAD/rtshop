package com.rtshop.compat;

import com.rtshop.RtShop;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * 무기를 바꿔도 특수기의 스택(충전 횟수)이 사라지지 않게 한다 (world_rules.json 의 keepSkillStacks, 3.50).
 * Epic Fight 는 무기를 바꾸면 특수기 칸을 새로 채우면서 스택과 게이지를 0 으로 되돌린다.
 * 그래서 특수기마다 마지막 스택·게이지를 기억해 두었다가, 그 특수기가 다시 칸에 들어오면 되돌려 준다.
 * 처음 드는 특수기에는 방금 들고 있던 무기의 스택을 넘겨준다 (그 특수기의 최대 스택까지).
 * Epic Fight 를 이름으로만 건드린다 (없으면 아무 일도 하지 않는다).
 * <p>3.90.1 (P-14, 사용자 11-30 01:41 "crimson moon 과 같이 % 나 스택 등을 쌓아 특수 스킬을 사용할 수 있는 무기들은 … 다른 아이템을 들었다가 그 무기를 들어도 유지"):
 * Nightfall 의 진홍의 달(피의 힘 %) · Weapons of Miracles 의 스택처럼 특수기가 <b>자기만의 칸(SkillDataKey)</b>에 담아 두는 게이지 · 스택도 기억했다가 되돌린다.
 * 특수기 칸(WEAPON_INNATE)과 무기 패시브 칸(WEAPON_PASSIVE) 둘 다. 숫자(실수 · 정수) 칸만, 이름이 시간 · 쿨타임 · 키 입력 · 대상 같은 것은 빼고 (keeps).
 */
@Mod.EventBusSubscriber(modid = RtShop.MODID)
public final class EfStacks {
    private EfStacks() {
    }

    /** 칸 하나(특수기 칸 · 무기 패시브 칸)의 기억. */
    private static final class Slot {
        String lastId = "";
        int lastStack;
        final Map<String, float[]> saved = new HashMap<>(); // 특수기 ID -> {스택, 게이지}
        final Map<String, Map<Object, Object>> data = new HashMap<>(); // 특수기 ID -> {SkillDataKey -> 값} (3.90.1)
    }

    private static final class State {
        final Slot innate = new Slot(), passive = new Slot();
    }

    private static final Map<UUID, State> STATES = new HashMap<>();
    private static Boolean ready;
    private static Object innateSlot, passiveSlot;
    private static MethodHandle getContainer, getSkill, getStack, getResource, setStack, setResource, registryName;
    public static String failure = "";
    public static int restoredForTest;
    /** 3.90.1: 특수기의 자기 칸(SkillDataKey)을 읽고 쓰는 준비. */
    private static Boolean dataReady;
    private static MethodHandle getDataManager, dataKeySet, dataGet, dataSet;
    /** 지금 손에 든 물건이 그 기술의 주인인가를 묻는 길 (없으면 null — 그때는 늘 기억한다). */
    private static MethodHandle itemCap, capInnate, capPassive;
    private static net.minecraftforge.registries.IForgeRegistry<?> keyRegistry;
    private static final Map<Object, String> KEY_NAMES = new java.util.IdentityHashMap<>();
    public static String dataFailure = "";
    public static int restoredDataForTest;

    /**
     * 되돌릴 칸의 이름인가 (3.90.1). 게이지 · 스택 · 힘 · 단계처럼 쌓는 값은 남기고,
     * 시간 · 쿨타임 · 키 입력 · 대상 · 순간 상태처럼 되돌리면 어색한 값은 뺀다.
     */
    private static final java.util.regex.Pattern DROP = java.util.regex.Pattern.compile(
            "tick|timer|time|cooldown|press|key|(^|_)id$|entity|target|index|sector|message|distance|angle|last_|start|end|delay|result|duree|duration|record"
                    + "|buffer|input|jump|parry|guard|defense|dodge|penalty|motion|fall|hit_count|^charge_|doppelganger|style|effect|portal|vec$");

    public static boolean keeps(String keyPath) {
        return keyPath != null && !keyPath.isEmpty() && !DROP.matcher(keyPath.toLowerCase(java.util.Locale.ROOT)).find();
    }

    public static boolean dataReady() {
        if (dataReady == null) {
            try {
                if (!ready()) {
                    dataReady = false;
                    return false;
                }
                MethodHandles.Lookup look = MethodHandles.publicLookup();
                Class<?> container = Class.forName("yesman.epicfight.skill.SkillContainer");
                Class<?> manager = Class.forName("yesman.epicfight.skill.SkillDataManager");
                Class<?> key = Class.forName("yesman.epicfight.skill.SkillDataKey");
                getDataManager = look.findVirtual(container, "getDataManager", MethodType.methodType(manager));
                dataKeySet = look.findVirtual(manager, "keySet", MethodType.methodType(java.util.Set.class));
                dataGet = look.findVirtual(manager, "getDataValue", MethodType.methodType(Object.class, key));
                dataSet = look.findVirtual(manager, "setDataSync", MethodType.methodType(void.class, key, Object.class));
                Object sup = Class.forName("yesman.epicfight.skill.SkillDataKeys").getField("REGISTRY").get(null);
                Object reg = sup instanceof java.util.function.Supplier<?> sp ? sp.get() : null;
                if (!(reg instanceof net.minecraftforge.registries.IForgeRegistry<?> r)) throw new IllegalStateException("SkillDataKeys.REGISTRY");
                keyRegistry = r;
                try {
                    Class<?> cap = Class.forName("yesman.epicfight.world.capabilities.item.CapabilityItem");
                    Class<?> patch = Class.forName("yesman.epicfight.world.capabilities.entitypatch.player.PlayerPatch");
                    Class<?> skill = Class.forName("yesman.epicfight.skill.Skill");
                    itemCap = look.findStatic(Class.forName("yesman.epicfight.world.capabilities.EpicFightCapabilities"), "getItemStackCapability",
                            MethodType.methodType(cap, net.minecraft.world.item.ItemStack.class));
                    capInnate = look.findVirtual(cap, "getInnateSkill", MethodType.methodType(skill, patch, net.minecraft.world.item.ItemStack.class));
                    capPassive = look.findVirtual(cap, "getPassiveSkill", MethodType.methodType(skill));
                } catch (Throwable t) {
                    itemCap = capInnate = capPassive = null;
                    dataFailure = "holds: " + t;
                }
                dataReady = true;
            } catch (Throwable t) {
                dataFailure = String.valueOf(t);
                RtShop.LOGGER.warn("[rtshop] Epic Fight 특수기의 게이지 칸(SkillDataKey)을 읽을 준비를 하지 못했습니다 (무기를 바꾸면 그 게이지는 사라집니다): {}", t.toString());
                dataReady = false;
            }
        }
        return dataReady;
    }

    /** 칸의 등록 이름 ("efn:scythe_blood_power"). 모르면 "". */
    @SuppressWarnings({"unchecked", "rawtypes"})
    private static String keyName(Object key) {
        String n = KEY_NAMES.get(key);
        if (n == null) {
            try {
                ResourceLocation rl = ((net.minecraftforge.registries.IForgeRegistry) keyRegistry).getKey(key);
                n = rl == null ? "" : rl.toString();
            } catch (Throwable t) {
                n = "";
            }
            KEY_NAMES.put(key, n);
        }
        return n;
    }

    private static boolean keepsKey(Object key, Object value) {
        if (!(value instanceof Float) && !(value instanceof Integer)) return false;
        String n = keyName(key);
        int c = n.indexOf(':');
        return keeps(c < 0 ? n : n.substring(c + 1));
    }

    /**
     * 지금 손에 든 물건이 이 기술을 가진 무기인가. 무기를 바꾸면 Epic Fight 가 칸을 비우기 전에 그 기술이 먼저
     * "내 무기가 아니다"를 보고 게이지를 0 으로 되돌리는 일이 있다 (진홍의 달의 피의 힘 — 모드팩 시험에서 0 이 기억됐다).
     * 그 0 을 기억하지 않도록, 든 물건의 기술이 칸의 기술과 같을 때만 기억한다. 물을 길이 없으면 true.
     */
    private static boolean holds(Object patch, ServerPlayer p, Object skill, boolean passive) {
        if (itemCap == null || skill == null) return true;
        try {
            net.minecraft.world.item.ItemStack held = p.getMainHandItem();
            Object cap = (Object) itemCap.invoke(held);
            if (cap == null) return false;
            Object own = passive ? (Object) capPassive.invoke(cap) : (Object) capInnate.invoke(cap, patch, held);
            return own == skill;
        } catch (Throwable t) {
            return true;
        }
    }

    /** 이 칸에 담긴 값 가운데 기억할 것 (숫자 칸). */
    private static Map<Object, Object> snapshot(Object container) throws Throwable {
        Object dm = (Object) getDataManager.invoke(container);
        Map<Object, Object> out = new java.util.LinkedHashMap<>();
        if (dm == null) return out;
        for (Object key : new java.util.ArrayList<>((java.util.Set<?>) dataKeySet.invoke(dm))) {
            Object v = (Object) dataGet.invoke(dm, key);
            if (keepsKey(key, v)) out.put(key, v);
        }
        return out;
    }

    /** 기억해 둔 값을 되돌린다 (그 칸이 지금도 있고 값이 다를 때만). 되돌린 칸 수. */
    private static int restore(Object container, Map<Object, Object> saved) throws Throwable {
        Object dm = (Object) getDataManager.invoke(container);
        if (dm == null || saved.isEmpty()) return 0;
        java.util.Set<?> now = (java.util.Set<?>) dataKeySet.invoke(dm);
        int n = 0;
        for (Map.Entry<Object, Object> e : saved.entrySet()) {
            if (!now.contains(e.getKey())) continue;
            Object cur = (Object) dataGet.invoke(dm, e.getKey());
            if (e.getValue().equals(cur)) continue;
            dataSet.invoke(dm, e.getKey(), e.getValue());
            n++;
        }
        return n;
    }

    /** 점검용: 특수기 칸(passive=false) · 무기 패시브 칸의 "특수기ID|이름=값;…" (기억하는 칸만). */
    public static String probeData(ServerPlayer p, boolean passive) {
        try {
            if (!dataReady()) return "";
            Object patch = EfWeapons.patch(p);
            if (patch == null) return "";
            Object c = (Object) getContainer.invoke(patch, passive ? passiveSlot : innateSlot);
            if (c == null) return "";
            Object skill = (Object) getSkill.invoke(c);
            StringBuilder sb = new StringBuilder(skill == null ? "" : String.valueOf((Object) registryName.invoke(skill))).append('|');
            for (Map.Entry<Object, Object> e : snapshot(c).entrySet()) sb.append(keyName(e.getKey())).append('=').append(e.getValue()).append(';');
            return sb.toString();
        } catch (Throwable t) {
            return "!" + t;
        }
    }

    /** 점검용: 지금 든 무기의 특수기 칸에서 이름이 name 인 실수 칸을 value 로 (있으면 true). */
    public static boolean setDataForTest(ServerPlayer p, String name, float value) {
        try {
            if (!dataReady()) return false;
            Object patch = EfWeapons.patch(p);
            if (patch == null) return false;
            for (Object slot : new Object[]{innateSlot, passiveSlot}) {
                Object c = (Object) getContainer.invoke(patch, slot);
                Object dm = c == null ? null : (Object) getDataManager.invoke(c);
                if (dm == null) continue;
                for (Object key : new java.util.ArrayList<>((java.util.Set<?>) dataKeySet.invoke(dm))) {
                    if (!name.equals(keyName(key))) continue;
                    Object cur = (Object) dataGet.invoke(dm, key);
                    dataSet.invoke(dm, key, cur instanceof Integer ? (Object) Integer.valueOf((int) value) : (Object) Float.valueOf(value));
                    return true;
                }
            }
        } catch (Throwable t) {
            dataFailure = String.valueOf(t);
        }
        return false;
    }

    public static boolean ready() {
        if (ready == null) {
            try {
                if (!ModList.get().isLoaded("epicfight")) {
                    ready = false;
                    return false;
                }
                MethodHandles.Lookup look = MethodHandles.publicLookup();
                Class<?> patch = Class.forName("yesman.epicfight.world.capabilities.entitypatch.player.PlayerPatch");
                Class<?> slot = Class.forName("yesman.epicfight.skill.SkillSlot");
                Class<?> container = Class.forName("yesman.epicfight.skill.SkillContainer");
                Class<?> skill = Class.forName("yesman.epicfight.skill.Skill");
                @SuppressWarnings({"unchecked", "rawtypes"})
                Object s = Enum.valueOf((Class) Class.forName("yesman.epicfight.skill.SkillSlots"), "WEAPON_INNATE");
                innateSlot = s;
                @SuppressWarnings({"unchecked", "rawtypes"})
                Object ps = Enum.valueOf((Class) Class.forName("yesman.epicfight.skill.SkillSlots"), "WEAPON_PASSIVE");
                passiveSlot = ps;
                getContainer = look.findVirtual(patch, "getSkill", MethodType.methodType(container, slot));
                getSkill = look.findVirtual(container, "getSkill", MethodType.methodType(skill));
                getStack = look.findVirtual(container, "getStack", MethodType.methodType(int.class));
                getResource = look.findVirtual(container, "getResource", MethodType.methodType(float.class));
                setStack = look.findVirtual(skill, "setStackSynchronize", MethodType.methodType(void.class, container, int.class));
                setResource = look.findVirtual(skill, "setConsumptionSynchronize", MethodType.methodType(void.class, container, float.class));
                registryName = look.findVirtual(skill, "getRegistryName", MethodType.methodType(ResourceLocation.class));
                ready = true;
            } catch (Throwable t) {
                failure = String.valueOf(t);
                RtShop.LOGGER.warn("[rtshop] Epic Fight 의 특수기 칸을 읽을 준비를 하지 못했습니다 (무기를 바꾸면 스택이 사라집니다): {}", t.toString());
                ready = false;
            }
        }
        return ready;
    }

    /** {특수기 칸, 특수기} (없으면 null). */
    private static Object[] innate(ServerPlayer p) throws Throwable {
        Object patch = EfWeapons.patch(p);
        if (patch == null) return null;
        Object c = (Object) getContainer.invoke(patch, innateSlot);
        if (c == null) return null;
        return new Object[]{c, (Object) getSkill.invoke(c)};
    }

    /** 점검용: "특수기ID|스택|게이지" (칸이 없으면 ""). */
    public static String probe(ServerPlayer p) {
        try {
            if (!ready()) return "";
            Object[] in = innate(p);
            if (in == null) return "";
            String id = in[1] == null ? "" : String.valueOf((Object) registryName.invoke(in[1]));
            return id + "|" + (int) getStack.invoke(in[0]) + "|" + (float) getResource.invoke(in[0]);
        } catch (Throwable t) {
            return "";
        }
    }

    /** 점검용: 이 특수기의 기억을 정해 둔다. */
    public static void rememberForTest(ServerPlayer p, String skillId, int stack) {
        STATES.computeIfAbsent(p.getUUID(), k -> new State()).innate.saved.put(skillId, new float[]{stack, 0F});
    }

    public static void step(ServerPlayer p) {
        try {
            Object patch = EfWeapons.patch(p);
            if (patch == null) return;
            State st = STATES.computeIfAbsent(p.getUUID(), k -> new State());
            stepSlot(p, patch, innateSlot, st.innate, true);
            stepSlot(p, patch, passiveSlot, st.passive, false);
        } catch (Throwable ignored) {
        }
    }

    /** 칸 하나: 든 무기가 바뀌어 기술이 바뀌었으면 기억을 되돌리고, 지금 값을 기억한다. carry = 처음 드는 기술에 방금 것의 스택을 넘기는가 (특수기 칸만). */
    private static void stepSlot(ServerPlayer p, Object patch, Object slot, Slot st, boolean carry) throws Throwable {
        Object container = (Object) getContainer.invoke(patch, slot);
        if (container == null) return;
        Object skill = (Object) getSkill.invoke(container);
        String id = skill == null ? "" : String.valueOf((Object) registryName.invoke(skill));
        int stack = (int) getStack.invoke(container);
        float res = (float) getResource.invoke(container);
        boolean data = dataReady();
        if (!id.equals(st.lastId)) {
            // 기술이 바뀌었다 = 무기를 바꿨다: 기억해 둔 스택 · 게이지를 되돌린다 (처음 드는 특수기면 방금 것의 스택을 넘긴다)
            if (!id.isEmpty()) {
                float[] sv = st.saved.get(id);
                int want = sv != null ? (int) sv[0] : carry ? st.lastStack : 0;
                if (want > stack) {
                    setStack.invoke(skill, container, want);
                    restoredForTest++;
                }
                if (sv != null && sv[1] > res) setResource.invoke(skill, container, sv[1]);
                // 3.90.1 (P-14): 그 기술이 자기 칸에 담아 두는 게이지 · 스택 (진홍의 달의 피의 힘 등)
                Map<Object, Object> dv = data ? st.data.get(id) : null;
                if (dv != null) {
                    try {
                        restoredDataForTest += restore(container, dv);
                    } catch (Throwable t) {
                        dataFailure = String.valueOf(t);
                    }
                }
                stack = (int) getStack.invoke(container);
                res = (float) getResource.invoke(container);
            }
            st.lastId = id;
        }
        if (!id.isEmpty()) {
            st.saved.put(id, new float[]{stack, res});
            st.lastStack = stack;
            // 자기 칸의 값은 그 무기를 들고 있는 동안에만 기억한다 (바꿔 드는 순간 기술이 스스로 0 으로 되돌린 값을 기억하지 않게)
            if (data && holds(patch, p, skill, !carry)) {
                try {
                    st.data.put(id, snapshot(container));
                } catch (Throwable t) {
                    dataFailure = String.valueOf(t);
                }
            }
        }
    }

    @SubscribeEvent
    public static void onTick(TickEvent.PlayerTickEvent event) {
        try {
            onTick$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("EfStacks.onTick", rtshop$t);
        }
    }

    private static void onTick$safe(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || event.side.isClient()) return;
        if (event.player instanceof ServerPlayer sp && !(sp instanceof FakePlayer) && com.rtshop.rules.WorldRules.get().keepSkillStacks && ready()) step(sp);
    }

    /** 죽으면 처음부터 (되살아난 뒤에 옛 스택이 돌아오지 않게). */
    @SubscribeEvent
    public static void onClone(PlayerEvent.Clone event) {
        try {
            onClone$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("EfStacks.onClone", rtshop$t);
        }
    }

    private static void onClone$safe(PlayerEvent.Clone event) {
        if (event.isWasDeath()) STATES.remove(event.getEntity().getUUID());
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        try {
            onLogout$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("EfStacks.onLogout", rtshop$t);
        }
    }

    private static void onLogout$safe(PlayerEvent.PlayerLoggedOutEvent event) {
        STATES.remove(event.getEntity().getUUID());
    }
}
