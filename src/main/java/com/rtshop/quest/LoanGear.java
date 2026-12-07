package com.rtshop.quest;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.rtshop.RtShop;
import com.rtshop.notice.Notice;
import com.rtshop.story.StoryArena;
import com.rtshop.story.StoryText;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.allay.Allay;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerListener;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.AnvilUpdateEvent;
import net.minecraftforge.event.GrindstoneEvent;
import net.minecraftforge.event.ItemAttributeModifierEvent;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.item.ItemTossEvent;
import net.minecraftforge.event.entity.living.LivingDropsEvent;
import net.minecraftforge.event.entity.living.LivingEquipmentChangeEvent;
import net.minecraftforge.event.entity.player.PlayerContainerEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.loading.FMLPaths;
import net.minecraftforge.registries.ForgeRegistries;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;

/**
 * 3.97.0 <b>대여 장비</b> (EC-4, 사용자 12-07 21:44 "얻는 길 중 장비 의뢰, 대여 장비를 위주로 계획해서 알려줘", 22:08 "내가 골라야 할 것은 네 추천대로 해줘"
 * — docs/plan_gear_1207.md 3절, 고른 것: D 「나 — 그 보스 구역(기억의 문)에서만 제 힘」 · E 「돈 내고 빌리기 없음」):
 * <ul>
 * <li>장마다 큰 보스 퀘스트 하나(1장 위더 · 2장 애쉬로드 · 3장 코르넬리아 · 4장 네더라이트 괴수 · 종장 이그니스)를 받으면,
 * 그 장보다 한 단계 위의 장비 하나를 전투 직업에 맞춰 빌려준다 (메모 29 「나중에 이걸 얻어야지」).</li>
 * <li>묶임: 이름에 「대여」 · 닳지 않음 · 버리기 · 상자 같은 곳에 넣기(작업대 · 모루 · 화로 · 깔때기 …) · 팔기 · 강화 · 인챈트 · 이름 바꾸기 ·
 * 액자 · 갑옷 거치대에 걸기 막힘 · 쓰러져도 떨어지지 않음 · 남이 가지면 곧 주인에게 돌아감.</li>
 * <li>제 힘은 그 보스와 싸우는 곳에서만: 기억의 문 보스전 안, 또는 그 보스 가까이(zoneRange 칸). 밖에서는 공격력 · 방어가 철 장비 정도이고
 * 그 밖의 이로운 능력치(체력 · 주문 위력 · 원거리 피해 …)는 빠진다 (ItemAttributeModifierEvent — 장비에 적힌 「약함」 표식을 서버가 1초마다 고친다).</li>
 * <li>퀘스트를 끝내거나 그만두면 사라진다: "이 장비는 장비 상인에게서 살 수 있고, 장비 의뢰로도 얻을 수 있다" (돌려준 장비는 seen 에 적어 둔다 — 장비 의뢰 목록의 표시).</li>
 * </ul>
 * 설정 config/rtshop/loans.json — 퀘스트마다 직업별 아이템 후보 (앞에서부터 이 모드팩에 있는 첫 아이템, 전투 직업이 없으면 default).
 * 플레이어 기록은 PlayerPersisted 안의 rtshop_loans (cur 퀘스트 → 빌려준 번호 · keep 맡아 둔 장비 · seen 돌려준 장비).
 */
@Mod.EventBusSubscriber(modid = RtShop.MODID)
public final class LoanGear {
    private LoanGear() {
    }

    /** 장비에 붙는 표식 (CompoundTag). */
    public static final String TAG = "rtshop_loan";
    static final String K_QUEST = "q", K_OWNER = "o", K_SID = "s", K_WEAK = "w", K_TITLE = "t";
    static final String DATA = "rtshop_loans", CUR = "cur", KEEP = "keep", SEEN = "seen", PICK = "pick";
    /** 바닐라 무기의 공격력 · 갑옷의 방어 UUID (약해진 값도 같은 자리에 — 툴팁이 「+6 공격 피해」처럼 바닐라 꼴로 보인다). */
    static final UUID BASE_DAMAGE = UUID.fromString("CB3F55D3-645C-4F38-A497-9C13A33DB5CF");
    static final UUID[] ARMOR_IDS = {UUID.fromString("845DB27C-C624-495F-8C9F-6020A9A58B6B"), UUID.fromString("D8499B04-0E66-4726-AB29-64469D734E0D"),
            UUID.fromString("9F3D476D-C118-4544-8365-64846904B48E"), UUID.fromString("2AD3F246-FEE1-4E67-B886-69FD380BB150")};
    public static final String[] JOBS = {"swordsman", "warrior", "tank", "archer", "mage"};
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

    public static final class Config {
        public String _help = "대여 장비 (3.97.0). quests: 퀘스트 ID → 전투 직업(swordsman 검사 · warrior 전사 · tank 탱커 · archer 궁수 · mage 마법사 · default 직업 없음)마다 "
                + "아이템 후보 — 앞에서부터 이 모드팩에 있는 첫 아이템을 빌려준다. zoneRange: 기억의 문 밖에서 싸우는 보스(애쉬로드 등)는 그 보스가 이 거리 안에 있을 때 제 힘. "
                + "weakAttack · weakArmor(발 · 다리 · 몸 · 머리): 보스 구역 밖에서의 공격력 덧셈 · 방어 (철 검 +5 · 철 갑옷 2 · 5 · 6 · 2). 고친 뒤 /rtshop reload.";
        public int version = 1;
        public boolean enabled = true;
        public int zoneRange = 48;
        public double weakAttack = 5.0;
        public double[] weakArmor = {2, 5, 6, 2};
        /** 3.99.1: 고르는 창에 직업마다 보이는 후보 수 (표의 앞에서부터, 이 모드팩에 있는 것). */
        public int choicesPerJob = 2;
        public Map<String, Map<String, List<String>>> quests = defaults();
    }

    private static List<String> l(String... ids) {
        return new ArrayList<>(List.of(ids));
    }

    private static Map<String, List<String>> row(List<String> sword, List<String> warrior, List<String> tank, List<String> archer, List<String> mage) {
        Map<String, List<String>> m = new LinkedHashMap<>();
        m.put("swordsman", sword);
        m.put("warrior", warrior);
        m.put("tank", tank);
        m.put("archer", archer);
        m.put("mage", mage);
        m.put("default", new ArrayList<>(sword));
        return m;
    }

    /**
     * 기본 대여 표 (plan_gear_1207 2-2 의 묶음에서 그 장보다 한 단계 위 — 모드팩 3.95.0 의 장비 값 표 export/gear.tsv 로 고름).
     * 맨 끝은 모드가 없을 때를 위한 바닐라 장비.
     */
    public static Map<String, Map<String, List<String>>> defaults() {
        Map<String, Map<String, List<String>>> m = new LinkedHashMap<>();
        // 1장 「검은 별」(위더) → 2장 묶음: 아스널 유니크 · 루비 장비 · 아이언 스펠북 중간
        m.put("story_1_21", row(
                l("arsenal:unique_longsword_sw", "irons_spellbooks:boreal_blade", "minecraft:netherite_sword"),
                l("arsenal:unique_double_axe_1", "rogues:ruby_double_axe", "minecraft:netherite_axe"),
                l("arsenal:unique_shield_1", "paladins:ruby_kite_shield", "minecraft:shield"),
                l("archers:ruby_heavy_crossbow", "archers:ruby_rapid_crossbow", "minecraft:crossbow"),
                l("irons_spellbooks:pyrium_staff", "wizards:staff_ruby_fire", "minecraft:netherite_sword")));
        // 2장 「재가 될 때까지」(애쉬로드) → 3장 묶음: 원거리 유니크 · 스펠브레이커 · 다이아 대도끼
        m.put("story_2_18b", row(
                l("irons_spellbooks:spellbreaker", "irons_spellbooks:legionnaire_flamberge", "minecraft:netherite_sword"),
                l("wom:diamond_greataxe", "arsenal:unique_double_axe_1", "minecraft:netherite_axe"),
                l("paladins:netherite_kite_shield", "arsenal:unique_shield_1", "minecraft:shield"),
                l("arsenal:unique_longbow_1", "archers:netherite_longbow", "minecraft:bow"),
                l("wizards:staff_netherite_arcane", "paladins:netherite_holy_staff", "minecraft:netherite_sword")));
        // 3장 「얼어붙은 바다의 선장」(코르넬리아) → 4장 묶음: 헬레이저 · WoM 네더라이트 대도끼 · 에메랄드 갑옷 · 공기 공작석 활 · 오르빗
        m.put("story_3_32", row(
                l("irons_spellbooks:hellrazor", "irons_spellbooks:spellbreaker", "minecraft:netherite_sword"),
                l("wom:netherite_greataxe", "wom:diamond_greataxe", "minecraft:netherite_axe"),
                l("wom:emerald_chakra", "paladins:netherite_kite_shield", "minecraft:netherite_chestplate"),
                l("miningmaster:air_malachite_bow", "arsenal:unique_longbow_1", "minecraft:bow"),
                l("wom:orbit", "wizards:staff_netherite_arcane", "minecraft:netherite_sword")));
        // 4장 「이름 없는 아들」(네더라이트 괴수) → 종장 묶음: 사츠진 · 안티테우스 · WoM 네더라이트 갑옷
        m.put("story_4_05", row(
                l("wom:satsujin", "irons_spellbooks:hellrazor", "minecraft:netherite_sword"),
                l("wom:antitheus", "wom:netherite_greataxe", "minecraft:netherite_axe"),
                l("wom:netherite_manicle", "wom:emerald_chakra", "minecraft:netherite_chestplate"),
                l("miningmaster:air_malachite_bow", "arsenal:unique_longbow_1", "minecraft:bow"),
                l("wom:orbit", "wizards:staff_netherite_arcane", "minecraft:netherite_sword")));
        // 종장 「화염의 군주」(이그니스) → 맨 위: 재버워키
        m.put("story_5_08", row(
                l("wom:jabberwocky", "wom:satsujin", "minecraft:netherite_sword"),
                l("wom:antitheus", "wom:netherite_greataxe", "minecraft:netherite_axe"),
                l("wom:netherite_manicle", "wom:emerald_chakra", "minecraft:netherite_chestplate"),
                l("miningmaster:air_malachite_bow", "arsenal:unique_longbow_1", "minecraft:bow"),
                l("wom:orbit", "wizards:staff_netherite_arcane", "minecraft:netherite_sword")));
        return m;
    }

    private static Config config;
    /** 화면 쪽 (툴팁 · 능력치): 서버의 설정 파일을 모르므로 기본값. */
    private static final Config CLIENT = new Config();

    public static Path file() {
        return FMLPaths.CONFIGDIR.get().resolve("rtshop").resolve("loans.json");
    }

    public static synchronized Config config() {
        if (config == null) {
            Config c = null;
            Path f = file();
            try {
                if (Files.exists(f)) c = GSON.fromJson(Files.readString(f, StandardCharsets.UTF_8), Config.class);
            } catch (Exception e) {
                RtShop.LOGGER.warn("[rtshop] loans.json 을 읽지 못해 기본값을 씁니다: {}", e.toString());
            }
            boolean write = c == null;
            if (c == null) c = new Config();
            if (c.quests == null) c.quests = defaults();
            c.zoneRange = Mth.clamp(c.zoneRange, 8, 256);
            c.weakAttack = Mth.clamp(c.weakAttack, 0, 100);
            if (c.weakArmor == null || c.weakArmor.length != 4) c.weakArmor = new double[]{2, 5, 6, 2};
            c.choicesPerJob = Mth.clamp(c.choicesPerJob <= 0 ? 2 : c.choicesPerJob, 1, 6);
            if (write) {
                try {
                    Files.createDirectories(f.getParent());
                    Files.writeString(f, GSON.toJson(c), StandardCharsets.UTF_8);
                } catch (Exception e) {
                    RtShop.LOGGER.warn("[rtshop] loans.json 을 쓰지 못했습니다: {}", e.toString());
                }
            }
            config = c;
        }
        return config;
    }

    public static synchronized void reload() {
        config = null;
        TARGETS.clear();
    }

    private static Config cfg(boolean clientSide) {
        return clientSide ? CLIENT : config();
    }

    private static boolean clientSide() {
        return net.minecraftforge.fml.loading.FMLEnvironment.dist.isClient()
                && net.minecraftforge.fml.util.thread.EffectiveSide.get().isClient();
    }

    // ------------------------------------------------------------------ 장비의 표식

    public static boolean is(ItemStack s) {
        return s != null && !s.isEmpty() && s.hasTag() && s.getTag().contains(TAG, Tag.TAG_COMPOUND);
    }

    static CompoundTag tag(ItemStack s) {
        return s.getTag().getCompound(TAG);
    }

    /** 보스 구역 밖이라 힘이 줄어 있는가. */
    public static boolean weak(ItemStack s) {
        return is(s) && tag(s).getBoolean(K_WEAK);
    }

    public static String questOf(ItemStack s) {
        return is(s) ? tag(s).getString(K_QUEST) : "";
    }

    /** 툴팁에 보일 퀘스트 이름 (빌릴 때의 이야기 언어). */
    public static String titleOf(ItemStack s) {
        return is(s) ? tag(s).getString(K_TITLE) : "";
    }

    static UUID ownerOf(ItemStack s) {
        CompoundTag t = tag(s);
        return t.hasUUID(K_OWNER) ? t.getUUID(K_OWNER) : null;
    }

    // ------------------------------------------------------------------ 플레이어 기록

    static CompoundTag data(ServerPlayer p) {
        CompoundTag root = p.getPersistentData();
        CompoundTag per = root.getCompound(Player.PERSISTED_NBT_TAG);
        root.put(Player.PERSISTED_NBT_TAG, per);
        CompoundTag d = per.getCompound(DATA);
        per.put(DATA, d);
        return d;
    }

    static CompoundTag cur(ServerPlayer p) {
        CompoundTag d = data(p);
        CompoundTag c = d.getCompound(CUR);
        d.put(CUR, c);
        return c;
    }

    static ListTag keep(ServerPlayer p) {
        CompoundTag d = data(p);
        ListTag l = d.getList(KEEP, Tag.TAG_COMPOUND);
        d.put(KEEP, l);
        return l;
    }

    /** 돌려준 적이 있는 장비 (장비 의뢰 목록에 「빌려 써 본 장비」로 표시할 것). */
    public static Set<String> seen(ServerPlayer p) {
        Set<String> out = new HashSet<>();
        for (Tag t : data(p).getList(SEEN, Tag.TAG_STRING)) out.add(t.getAsString());
        return out;
    }

    private static void addSeen(ServerPlayer p, String id) {
        CompoundTag d = data(p);
        ListTag l = d.getList(SEEN, Tag.TAG_STRING);
        for (Tag t : l) if (t.getAsString().equals(id)) return;
        l.add(StringTag.valueOf(id));
        d.put(SEEN, l);
    }

    /** 이 퀘스트로 지금 빌려준 장비가 있는가 (기록 기준). */
    public static boolean lent(ServerPlayer p, String questId) {
        return cur(p).contains(questId, Tag.TAG_LONG);
    }

    // ------------------------------------------------------------------ 표

    /** 이 퀘스트는 장비를 빌려주는가. */
    public static boolean lends(String questId) {
        Config c = config();
        return c.enabled && questId != null && c.quests.containsKey(questId);
    }

    public static String job(ServerPlayer p) {
        try {
            String j = com.rtshop.job.Jobs.entry(p).combat;
            return j == null ? "" : j;
        } catch (Throwable t) {
            return "";
        }
    }

    /** 이 퀘스트 · 직업에 빌려줄 아이템 (후보 가운데 이 모드팩에 있는 첫 것, 없으면 null). */
    public static Item pick(String questId, String job) {
        Map<String, List<String>> row = config().quests.get(questId);
        if (row == null) return null;
        List<String> list = row.get(job == null || job.isEmpty() ? "default" : job);
        Item it = first(list);
        return it != null ? it : first(row.get("default"));
    }

    private static Item first(List<String> ids) {
        if (ids == null) return null;
        for (String id : ids) {
            ResourceLocation rl = ResourceLocation.tryParse(id == null ? "" : id.trim());
            if (rl != null && ForgeRegistries.ITEMS.containsKey(rl)) {
                Item it = ForgeRegistries.ITEMS.getValue(rl);
                if (it != null && it != net.minecraft.world.item.Items.AIR) return it;
            }
        }
        return null;
    }

    static String idOf(Item it) {
        ResourceLocation rl = ForgeRegistries.ITEMS.getKey(it);
        return rl == null ? "" : rl.toString();
    }

    /** 빌려줄 장비 한 벌을 만든다: 표식 · 닳지 않음 · 「대여 · 이름」. */
    static ItemStack make(ServerPlayer p, QuestDef q, Item item, long sid) {
        ItemStack s = com.rtshop.shop.Commissions.stackFor(item);   // 3.99.0: 상점이 파는 모습 그대로 (마법검 · 지팡이의 새겨진 주문)
        Component name = s.getHoverName().copy();
        CompoundTag root = s.getOrCreateTag();
        CompoundTag t = new CompoundTag();
        t.putString(K_QUEST, q.id);
        t.putUUID(K_OWNER, p.getUUID());
        t.putLong(K_SID, sid);
        t.putBoolean(K_WEAK, true);
        t.putString(K_TITLE, StoryText.t(p, q.title));
        root.put(TAG, t);
        root.putBoolean("Unbreakable", true);
        root.putInt("HideFlags", root.getInt("HideFlags") | 4);
        s.setHoverName(Component.translatable("rtshop.loan.name", name).withStyle(st -> st.withItalic(false)));
        return s;
    }

    // ------------------------------------------------------------------ 빌려주기 · 돌려받기

    /** 퀘스트를 받았을 때 (QuestManager.accept). 빌려준 장비 (빌려주지 않으면 EMPTY). */
    public static ItemStack questStarted(ServerPlayer p, QuestDef q) {
        if (q == null || !lends(q.id) || p instanceof FakePlayer && !testPlayers) return ItemStack.EMPTY;
        data(p).getCompound(PICK).remove(q.id);   // 다시 받은 퀘스트는 처음부터 고른다
        ItemStack given = issue(p, q);
        if (!given.isEmpty() && candidates(q.id, job(p)).size() > 1) {
            allow(p, q.id);   // 3.99.1: 받을 때 고르기 (그냥 닫으면 지금 것 — 내 직업 추천)
            showChoice(p, q.id, "start", false);
            Notice.send(p, Component.translatable("rtshop.loan.choose_hint").withStyle(ChatFormatting.GRAY).append(" ")
                    .append(Component.translatable("rtshop.loan.choose_link").withStyle(st -> st.withColor(ChatFormatting.GOLD).withUnderlined(true)
                            .withClickEvent(new net.minecraft.network.chat.ClickEvent(net.minecraft.network.chat.ClickEvent.Action.RUN_COMMAND, "/rtshop loan change " + q.id)))));
        }
        return given;
    }

    // ------------------------------------------------------------------ 3.99.1 고르기 (12-08 요청 「여러 장비 가운데 하나를 골라 빌리기」)
    // 고른 것: 시안 가 · 대여 진열대 · 직업마다 두 개씩 (다른 직업 것도) · 받을 때 고르고 퀘스트 중에는 마을에서 퀘스트를 준 사람에게 말을 걸어 바꾸기.

    /** 고를 수 있는 장비 하나. */
    public static final class Choice {
        public final Item item;
        public final String id, job;
        public final boolean rec;

        Choice(Item item, String job, boolean rec) {
            this.item = item;
            this.id = idOf(item);
            this.job = job;
            this.rec = rec;
        }
    }

    /** 고를 수 있는 때: 플레이어 → {퀘스트, 끝나는 서버 틱}. 퀘스트를 받을 때 · 마을에서 [대여 장비 바꾸기] 를 누를 때 열린다. */
    static final Map<UUID, Object[]> CHOOSING = new HashMap<>();
    static final int CHOOSE_TICKS = 20 * 60 * 5;
    /** 점검용: 마을 안인지를 정해 둔다 (null 이면 실제로 본다). */
    public static Boolean townForTest;
    public static com.google.gson.JsonObject lastViewForTest;
    public static int chosenForTest;

    /**
     * 이 퀘스트에서 고를 수 있는 장비: 직업마다 표의 앞에서부터 choicesPerJob 개 (이 모드팩에 있는 것). 앞 직업 줄에 이미 있는 장비는 빼고, 내 직업 줄이 맨 앞.
     * rec = 고르지 않았을 때 빌려주는 것 (내 직업의 첫 후보, 직업이 없으면 default).
     */
    public static List<Choice> candidates(String questId, String myJob) {
        List<Choice> out = new ArrayList<>();
        Map<String, List<String>> row = config().quests.get(questId);
        if (row == null) return out;
        List<String> order = new ArrayList<>();
        if (myJob != null && Arrays.asList(JOBS).contains(myJob)) order.add(myJob);
        for (String j : JOBS) if (!order.contains(j)) order.add(j);
        Item rec = pick(questId, myJob);
        Set<Item> used = new HashSet<>();
        int per = config().choicesPerJob;
        for (String j : order) {
            int n = 0;
            for (String id : row.getOrDefault(j, List.of())) {
                if (n >= per) break;
                Item it = first(List.of(id));
                if (it == null) continue;
                n++;
                if (used.add(it)) out.add(new Choice(it, j, it == rec));
            }
        }
        return out;
    }

    /** 이 사람이 이 퀘스트에서 고른 장비 (후보가 아니게 되었으면 null). */
    static Item chosenItem(ServerPlayer p, String questId) {
        String id = data(p).getCompound(PICK).getString(questId);
        if (id.isEmpty()) return null;
        for (Choice c : candidates(questId, job(p))) if (c.id.equals(id)) return c.item;
        return null;
    }

    /** 지금 이 퀘스트로 빌려 가진 장비의 ID (가방 · 손 · 갑옷 · 맡아 둔 것, 없으면 ""). */
    public static String currentId(ServerPlayer p, String questId) {
        Inventory inv = p.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack s = inv.getItem(i);
            if (valid(p, s) && questId.equals(questOf(s))) return idOf(s.getItem());
        }
        for (Tag t : keep(p)) {
            ItemStack s = ItemStack.of((CompoundTag) t);
            if (valid(p, s) && questId.equals(questOf(s))) return idOf(s.getItem());
        }
        return "";
    }

    static void allow(ServerPlayer p, String questId) {
        CHOOSING.put(p.getUUID(), new Object[]{questId, p.server.getTickCount() + CHOOSE_TICKS});
    }

    static boolean canChoose(ServerPlayer p, String questId) {
        Object[] w = CHOOSING.get(p.getUUID());
        return w != null && questId.equals(w[0]) && p.server.getTickCount() < (int) w[1];
    }

    /** 마을에서 바꿀 수 있는 곳인가: 마을 성벽 안이고 기억의 문 보스전이 아님 (보스전 도중에는 못 바꾼다). */
    static boolean townForChoice(ServerPlayer p) {
        if (townForTest != null) return townForTest;
        if (com.rtshop.story.StoryArena.sessionOfMember(p) != null) return false;
        return com.rtshop.rules.TownSpawn.inTown(p);
    }

    /** 이 NPC 가 준, 빌려주는 퀘스트 가운데 진행 중인 것 (대화의 [대여 장비 바꾸기]). 없으면 null. */
    public static String changeQuestFor(ServerPlayer p, String npcKey) {
        if (npcKey == null || !config().enabled) return null;
        for (QuestDef q : QuestManager.activeQuests(p)) if (lends(q.id) && npcKey.equals(q.giver) && lent(p, q.id)) return q.id;
        return null;
    }

    /** [대여 장비 바꾸기] · 채팅의 [대여 장비 고르기]: 고를 수 있으면 창을 연다. 결과 열쇠 ok · not_active · not_now. */
    public static String change(ServerPlayer p, String questId) {
        if (questId == null || !lends(questId) || !QuestManager.isActive(p, questId)) return "not_active";
        if (!canChoose(p, questId)) {
            if (!townForChoice(p)) return "not_now";
            allow(p, questId);
        }
        showChoice(p, questId, canChoose(p, questId) && !townForChoice(p) ? "start" : "town", false);
        return "ok";
    }

    /** 고른다: 지금 빌린 것을 거두고 고른 것을 같은 자리에. 결과 열쇠 ok · same · not_active · not_candidate · not_now. */
    public static String choose(ServerPlayer p, String questId, String itemId) {
        QuestDef q = questId == null ? null : QuestManager.loaded().quests.get(questId);
        if (q == null || !lends(questId) || !QuestManager.isActive(p, questId)) return "not_active";
        Choice c = null;
        for (Choice x : candidates(questId, job(p))) if (x.id.equals(itemId)) c = x;
        if (c == null) return "not_candidate";
        if (!canChoose(p, questId)) return "not_now";
        String now = currentId(p, questId);
        if (itemId.equals(now)) return "same";
        int slot = -1;
        Inventory inv = p.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack s = inv.getItem(i);
            if (is(s) && p.getUUID().equals(ownerOf(s)) && questId.equals(questOf(s))) {
                slot = i;
                break;
            }
        }
        CompoundTag picks = data(p).getCompound(PICK);
        picks.putString(questId, itemId);
        data(p).put(PICK, picks);
        if (!now.isEmpty()) addSeen(p, now);
        ItemStack given = issue(p, q);
        if (given.isEmpty()) return "not_candidate";
        // 같은 자리로 (가방 · 손의 칸이었고 그 칸이 비었으면)
        if (slot >= 0 && slot < 36 && inv.getItem(slot).isEmpty()) {
            for (int i = 0; i < inv.getContainerSize(); i++) {
                ItemStack s = inv.getItem(i);
                if (i != slot && is(s) && questId.equals(questOf(s)) && valid(p, s)) {
                    inv.setItem(slot, s);
                    inv.setItem(i, ItemStack.EMPTY);
                    break;
                }
            }
        }
        CHOOSING.remove(p.getUUID());
        chosenForTest++;
        check(p);
        showChoice(p, questId, "town", true);
        return "ok";
    }

    /** 고르는 창의 내용을 보낸다 (StoryPacket LOAN). chosen = 방금 고른 뒤의 답 (창이 닫힌다). */
    static void showChoice(ServerPlayer p, String questId, String mode, boolean chosen) {
        QuestDef q = QuestManager.loaded().quests.get(questId);
        if (q == null) return;
        String myJob = job(p);
        com.google.gson.JsonObject o = new com.google.gson.JsonObject();
        o.addProperty("quest", questId);
        o.addProperty("title", StoryText.t(p, q.title));
        o.addProperty("job", myJob);
        o.addProperty("now", currentId(p, questId));
        o.addProperty("mode", mode);
        o.addProperty("zone", config().zoneRange);
        o.addProperty("chosen", chosen);
        com.google.gson.JsonArray rows = new com.google.gson.JsonArray();
        Map<String, com.google.gson.JsonObject> byJob = new LinkedHashMap<>();
        for (Choice c : candidates(questId, myJob)) {
            com.google.gson.JsonObject r = byJob.get(c.job);
            if (r == null) {
                r = new com.google.gson.JsonObject();
                r.addProperty("job", c.job);
                String name = c.job;
                try {
                    com.rtshop.job.JobConfig.JobDef d = com.rtshop.job.JobConfig.get().job(c.job);
                    if (d != null) name = StoryText.t(p, d.name);
                } catch (Throwable ignored) {
                }
                r.addProperty("name", name);
                r.addProperty("mine", c.job.equals(myJob));
                r.add("items", new com.google.gson.JsonArray());
                byJob.put(c.job, r);
                rows.add(r);
            }
            com.google.gson.JsonObject it = new com.google.gson.JsonObject();
            it.addProperty("id", c.id);
            it.addProperty("rec", c.rec);
            r.getAsJsonArray("items").add(it);
        }
        o.add("rows", rows);
        lastViewForTest = o;
        if (p instanceof FakePlayer || p.connection == null) return;
        com.rtshop.net.ShopNet.CHANNEL.send(net.minecraftforge.network.PacketDistributor.PLAYER.with(() -> p), new com.rtshop.net.StoryPacket(com.rtshop.net.StoryPacket.LOAN, o.toString()));
    }

    static boolean testPlayers;

    public static void allowFakeForTest(boolean on) {
        testPlayers = on;
    }

    /** 빌려준다 (전에 빌려준 같은 퀘스트의 장비는 거두고 새 번호로). */
    public static ItemStack issue(ServerPlayer p, QuestDef q) {
        Item item = chosenItem(p, q.id);
        if (item == null) item = pick(q.id, job(p));
        if (item == null) return ItemStack.EMPTY;
        take(p, t -> q.id.equals(t.getString(K_QUEST)), false);
        long sid = p.getRandom().nextLong() & Long.MAX_VALUE;
        if (sid == 0) sid = 1;
        cur(p).putLong(q.id, sid);
        ItemStack s = make(p, q, item, sid);
        ItemStack shown = s.copy();
        Component itemName = new ItemStack(item).getHoverName();
        if (!p.getInventory().add(s)) {
            keep(p).add(s.save(new CompoundTag()));
            Notice.send(p, Component.translatable("rtshop.loan.full", itemName).withStyle(ChatFormatting.GOLD));
        } else {
            Notice.send(p, Component.translatable("rtshop.loan.given", itemName, StoryText.t(p, q.title)).withStyle(ChatFormatting.GOLD));
        }
        Notice.send(p, Component.translatable("rtshop.loan.rules").withStyle(ChatFormatting.GRAY));
        issuedForTest++;
        return shown;
    }

    public static int issuedForTest, returnedForTest, strayForTest, guardedForTest;

    /** 퀘스트가 끝났거나 그만두었을 때 (QuestManager.turnIn · abandon). */
    public static void questEnded(ServerPlayer p, String questId, boolean done) {
        if (questId == null || !cur(p).contains(questId)) return;
        List<ItemStack> back = take(p, t -> questId.equals(t.getString(K_QUEST)), true);
        cur(p).remove(questId);
        data(p).getCompound(PICK).remove(questId);
        Object[] w = CHOOSING.get(p.getUUID());
        if (w != null && questId.equals(w[0])) CHOOSING.remove(p.getUUID());
        if (back.isEmpty()) return;
        Item it = back.get(0).getItem();
        addSeen(p, idOf(it));
        returnedForTest++;
        Notice.send(p, Component.translatable(done ? "rtshop.loan.returned_done" : "rtshop.loan.returned", new ItemStack(it).getHoverName()).withStyle(ChatFormatting.GOLD));
        Notice.send(p, Component.translatable("rtshop.loan.returned_hint").withStyle(ChatFormatting.GRAY));
    }

    /**
     * 이 사람이 가진 대여 장비 가운데 표식이 맞는 것을 거둔다 (가방 · 갑옷 · 다른 손 · 손에 든 것 · 맡아 둔 것).
     * 거둔 장비들 (돌려줄 때 이름을 알리려고).
     */
    static List<ItemStack> take(ServerPlayer p, Predicate<CompoundTag> which, boolean includeOthers) {
        List<ItemStack> out = new ArrayList<>();
        Inventory inv = p.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack s = inv.getItem(i);
            if (is(s) && p.getUUID().equals(ownerOf(s)) && which.test(tag(s))) {
                out.add(s.copy());
                inv.setItem(i, ItemStack.EMPTY);
            }
        }
        ItemStack carried = p.containerMenu.getCarried();
        if (is(carried) && p.getUUID().equals(ownerOf(carried)) && which.test(tag(carried))) {
            out.add(carried.copy());
            p.containerMenu.setCarried(ItemStack.EMPTY);
        }
        ListTag k = keep(p);
        for (Iterator<Tag> it = k.iterator(); it.hasNext(); ) {
            ItemStack s = ItemStack.of((CompoundTag) it.next());
            if (!is(s) || which.test(tag(s))) {
                if (is(s)) out.add(s);
                it.remove();
            }
        }
        if (!out.isEmpty()) inv.setChanged();
        return out;
    }

    /** 이 대여 장비가 아직 주인의 것으로 유효한가 (주인이 접속해 있을 때만 알 수 있다). */
    static boolean valid(ServerPlayer owner, ItemStack s) {
        if (!is(s) || owner == null || !owner.getUUID().equals(ownerOf(s))) return false;
        CompoundTag t = tag(s);
        String q = t.getString(K_QUEST);
        CompoundTag c = cur(owner);
        return c.contains(q, Tag.TAG_LONG) && c.getLong(q) == t.getLong(K_SID) && QuestManager.isActive(owner, q);
    }

    /** 주인에게 돌려보낸다 (주인이 없거나 이미 끝난 대여면 사라진다 — 주인은 접속할 때 다시 받는다). */
    static void route(MinecraftServer server, ItemStack s, UUID owner) {
        if (server == null || owner == null) return;
        ServerPlayer o = online(server, owner);
        if (o == null || !valid(o, s)) return;
        giveBack(o, s);
    }

    /** 점검용: 가짜 플레이어는 접속자 목록에 없으므로 여기서 찾는다. */
    public static final Map<UUID, ServerPlayer> PLAYERS_FOR_TEST = new HashMap<>();

    static ServerPlayer online(MinecraftServer server, UUID id) {
        ServerPlayer o = server.getPlayerList().getPlayer(id);
        return o != null ? o : PLAYERS_FOR_TEST.get(id);
    }

    public static void restoreKeptForTest(ServerPlayer p) {
        restoreKept(p);
    }

    public static int keptForTest(ServerPlayer p) {
        return keep(p).size();
    }

    public static long sidForTest(ServerPlayer p, String questId) {
        return cur(p).getLong(questId);
    }

    /** 점검용: 이 사람의 대여 기록을 모두 지운다. */
    public static void clearForTest(ServerPlayer p) {
        CompoundTag root = p.getPersistentData();
        CompoundTag per = root.getCompound(Player.PERSISTED_NBT_TAG);
        per.remove(DATA);
        root.put(Player.PERSISTED_NBT_TAG, per);
        CHOOSING.remove(p.getUUID());
    }

    /** 주인의 가방으로 (자리가 없거나 쓰러져 있으면 맡아 두었다가 다시 일어나거나 자리가 나면). */
    static void giveBack(ServerPlayer o, ItemStack s) {
        if (s.isEmpty()) return;
        if (o.isDeadOrDying() || o.isRemoved() || !o.getInventory().add(s)) {
            if (!s.isEmpty()) keep(o).add(s.save(new CompoundTag()));
        }
        o.getInventory().setChanged();
    }

    /** 맡아 둔 장비를 가방에 다시 넣는다 (자리가 나는 만큼). */
    static void restoreKept(ServerPlayer p) {
        if (p.isDeadOrDying()) return;
        ListTag k = keep(p);
        if (k.isEmpty()) return;
        ListTag left = new ListTag();
        for (Tag t : k) {
            ItemStack s = ItemStack.of((CompoundTag) t);
            if (!valid(p, s)) continue;   // 그사이 끝난 대여
            if (!p.getInventory().add(s)) left.add(s.save(new CompoundTag()));
        }
        data(p).put(KEEP, left);
    }

    // ------------------------------------------------------------------ 보스 구역

    private static final Map<String, Set<String>> TARGETS = new HashMap<>();
    /** 점검용: 퀘스트의 보스 대신 볼 엔티티 (퀘스트 ID → 엔티티 ID). */
    public static final Map<String, String> TARGET_FOR_TEST = new HashMap<>();

    static Set<String> targets(String questId) {
        String t = TARGET_FOR_TEST.get(questId);
        if (t != null) return Set.of(t);
        return TARGETS.computeIfAbsent(questId, id -> {
            Set<String> out = new HashSet<>();
            QuestDef q = QuestManager.loaded().quests.get(id);
            if (q != null) {
                // 읽을 때 모드 조건에 맞지 않는 목표는 이미 빠져 있다 (모드가 없으면 대신 잡는 몹이 구역의 기준)
                for (QuestDef.Objective ob : q.objectives) {
                    if (ob.type == QuestDef.Type.KILL && !ob.target.isEmpty() && !ob.target.startsWith("*") && !ob.target.startsWith("#")) out.add(ob.target);
                }
            }
            return out;
        });
    }

    /** 이 퀘스트의 보스와 싸우는 곳에 있는가: 그 보스의 기억의 문 보스전 안, 또는 그 보스가 zoneRange 칸 안에 살아 있음. */
    public static boolean inZone(ServerPlayer p, String questId) {
        Set<String> ts = targets(questId);
        if (ts.isEmpty()) return false;
        StoryArena.Session s = StoryArena.sessionOfMember(p);
        if (s != null && ts.contains(s.boss)) return true;
        int r = config().zoneRange;
        AABB box = p.getBoundingBox().inflate(r);
        return !p.serverLevel().getEntitiesOfClass(LivingEntity.class, box, e -> e.isAlive() && ts.contains(entityId(e))).isEmpty();
    }

    static String entityId(Entity e) {
        ResourceLocation rl = ForgeRegistries.ENTITY_TYPES.getKey(e.getType());
        return rl == null ? "" : rl.toString();
    }

    // ------------------------------------------------------------------ 1초마다: 남의 것 · 끝난 대여 · 보스 구역

    /** 이 사람의 대여 장비를 살핀다 (점검에서도 부른다). 바뀐 「약함」 표식의 수. */
    public static int check(ServerPlayer p) {
        Inventory inv = p.getInventory();
        CompoundTag c = cur(p);
        // 다른 길(관리자 명령 · 이어서 끝내기 …)로 끝난 대여 퀘스트: 끝낼 때와 같이 돌려받는다
        for (String q : new ArrayList<>(c.getAllKeys())) {
            if (!QuestManager.isActive(p, q)) questEnded(p, q, QuestManager.isCompleted(p, q));
        }
        Map<String, Boolean> zone = new HashMap<>();
        Set<Long> sids = new HashSet<>();
        int flips = 0, stray = 0;
        boolean wornFlip = false, nowWeak = false;
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack s = inv.getItem(i);
            if (!is(s)) continue;
            UUID owner = ownerOf(s);
            if (!p.getUUID().equals(owner)) {
                inv.setItem(i, ItemStack.EMPTY);
                route(p.server, s, owner);   // 남의 대여 장비 → 주인에게
                stray++;
                continue;
            }
            CompoundTag t = tag(s);
            String q = t.getString(K_QUEST);
            long sid = t.getLong(K_SID);
            if (!c.contains(q, Tag.TAG_LONG) || c.getLong(q) != sid || !QuestManager.isActive(p, q) || !sids.add(sid)) {
                inv.setItem(i, ItemStack.EMPTY);   // 끝난 대여 · 옛 번호 · 같은 것이 둘
                stray++;
                continue;
            }
            boolean weak = !zone.computeIfAbsent(q, k -> inZone(p, k));
            if (t.getBoolean(K_WEAK) != weak) {
                t.putBoolean(K_WEAK, weak);
                flips++;
                if (i == inv.selected || i >= 36) {
                    wornFlip = true;
                    nowWeak = weak;
                }
            }
        }
        ItemStack carried = p.containerMenu.getCarried();
        if (is(carried) && !valid(p, carried)) {
            p.containerMenu.setCarried(ItemStack.EMPTY);
            route(p.server, carried, ownerOf(carried));
            stray++;
        }
        if (stray > 0) {
            strayForTest += stray;
            inv.setChanged();
            Notice.send(p, Component.translatable("rtshop.loan.stray").withStyle(ChatFormatting.GRAY), true);
        }
        if (flips > 0) inv.setChanged();
        if (wornFlip) {
            Notice.send(p, Component.translatable(nowWeak ? "rtshop.loan.zone_out" : "rtshop.loan.zone_in")
                    .withStyle(nowWeak ? ChatFormatting.RED : ChatFormatting.GREEN), true);
        }
        restoreKept(p);
        if (p.containerMenu != p.inventoryMenu) sweepMenu(p, p.containerMenu);
        sweepMenu(p, p.inventoryMenu);
        compensate(p);
        return flips;
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent e) {
        try {
            onPlayerTick$safe(e);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("LoanGear.onPlayerTick", rtshop$t);
        }
    }

    private static void onPlayerTick$safe(TickEvent.PlayerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !(e.player instanceof ServerPlayer p) || p instanceof FakePlayer) return;
        if ((p.tickCount + p.getId()) % 20 != 0) return;
        if (!has(p)) return;
        check(p);
    }

    /** 대여 기록이 있거나 대여 장비를 가졌는가 (1초 점검을 할지). */
    static boolean has(ServerPlayer p) {
        if (APPLIED.containsKey(p.getUUID())) return true;
        CompoundTag per = p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        CompoundTag d = per.getCompound(DATA);
        if (!d.getCompound(CUR).isEmpty() || !d.getList(KEEP, Tag.TAG_COMPOUND).isEmpty()) return true;
        Inventory inv = p.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) if (is(inv.getItem(i))) return true;
        return is(p.containerMenu.getCarried());
    }

    // ------------------------------------------------------------------ 상자 · 작업대 · 모루 … 에 넣기 막기

    /**
     * 창의 칸 가운데 플레이어 가방이 아닌 칸(상자 · 작업대 칸 · 모루 · 화로 · 깔때기 · 강화 모루 · 제단 …)에 든 대여 장비를 거둔다.
     * 주인이면 가방으로, 남의 것이면 주인에게.
     */
    static int sweepMenu(ServerPlayer p, AbstractContainerMenu m) {
        if (m == null) return 0;
        int n = 0;
        for (Slot slot : m.slots) {
            if (slot.container == p.getInventory()) continue;
            ItemStack s = slot.getItem();
            if (!is(s)) continue;
            ItemStack copy = s.copy();
            slot.set(ItemStack.EMPTY);
            n++;
            if (valid(p, copy)) giveBack(p, copy);
            else route(p.server, copy, ownerOf(copy));
        }
        if (n > 0) {
            guardedForTest += n;
            Notice.send(p, Component.translatable("rtshop.loan.no_store").withStyle(ChatFormatting.RED), true);
        }
        return n;
    }

    /** 창의 칸이 바뀌면 곧바로 (같은 틱, 깔때기가 옮기기 전에). */
    static final class Guard implements ContainerListener {
        final ServerPlayer p;

        Guard(ServerPlayer p) {
            this.p = p;
        }

        @Override
        public void slotChanged(AbstractContainerMenu m, int index, ItemStack s) {
            try {
                if (!is(s) || index < 0 || index >= m.slots.size()) return;
                if (m.slots.get(index).container == p.getInventory()) return;
                sweepMenu(p, m);
            } catch (Throwable t) {
                com.rtshop.util.Safe.report("LoanGear.Guard", t);
            }
        }

        @Override
        public void dataChanged(AbstractContainerMenu m, int index, int value) {
        }
    }

    /** 점검용: 창에 지킴이를 단다. */
    public static void guard(ServerPlayer p, AbstractContainerMenu m) {
        m.addSlotListener(new Guard(p));
    }

    @SubscribeEvent
    public static void onOpen(PlayerContainerEvent.Open e) {
        try {
            onOpen$safe(e);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("LoanGear.onOpen", rtshop$t);
        }
    }

    private static void onOpen$safe(PlayerContainerEvent.Open e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p instanceof FakePlayer) return;
        AbstractContainerMenu m = e.getContainer();
        sweepMenu(p, m);   // 전에 숨겨 둔 남의 것 · 끝난 대여도 이때 거둔다
        guard(p, m);
    }

    @SubscribeEvent
    public static void onClose(PlayerContainerEvent.Close e) {
        try {
            onClose$safe(e);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("LoanGear.onClose", rtshop$t);
        }
    }

    private static void onClose$safe(PlayerContainerEvent.Close e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p instanceof FakePlayer) return;
        sweepMenu(p, e.getContainer());
    }

    // ------------------------------------------------------------------ 버리기 · 땅에 떨어지기 · 쓰러짐

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onToss(ItemTossEvent e) {
        try {
            onToss$safe(e);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("LoanGear.onToss", rtshop$t);
        }
    }

    private static void onToss$safe(ItemTossEvent e) {
        ItemStack s = e.getEntity().getItem();
        if (!is(s)) return;
        e.setCanceled(true);
        if (e.getPlayer() instanceof ServerPlayer p) {
            ItemStack copy = s.copy();
            if (valid(p, copy)) giveBack(p, copy);
            else route(p.server, copy, ownerOf(copy));
            guardedForTest++;
            Notice.send(p, Component.translatable("rtshop.loan.no_drop").withStyle(ChatFormatting.RED), true);
        }
    }

    /** 어떤 길로든 땅에 떨어지려는 대여 장비는 떨어지지 않고 주인에게 (주인이 없거나 끝난 대여면 사라짐). */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onJoin(EntityJoinLevelEvent e) {
        try {
            onJoin$safe(e);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("LoanGear.onJoin", rtshop$t);
        }
    }

    private static void onJoin$safe(EntityJoinLevelEvent e) {
        if (e.getLevel().isClientSide() || !(e.getEntity() instanceof ItemEntity ie)) return;
        ItemStack s = ie.getItem();
        if (!is(s)) return;
        e.setCanceled(true);
        guardedForTest++;
        route(e.getLevel().getServer(), s.copy(), ownerOf(s));
    }

    /** 쓰러져도 떨어지지 않는다: 떨어질 것에서 빼 맡아 두고, 다시 일어나면 돌려준다. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onDrops(LivingDropsEvent e) {
        try {
            onDrops$safe(e);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("LoanGear.onDrops", rtshop$t);
        }
    }

    private static void onDrops$safe(LivingDropsEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        for (Iterator<ItemEntity> it = e.getDrops().iterator(); it.hasNext(); ) {
            ItemEntity ie = it.next();
            ItemStack s = ie.getItem();
            if (!is(s)) continue;
            it.remove();
            ie.discard();
            if (p.getUUID().equals(ownerOf(s))) keep(p).add(s.copy().save(new CompoundTag()));
            else route(p.server, s.copy(), ownerOf(s));
        }
    }

    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent e) {
        try {
            onRespawn$safe(e);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("LoanGear.onRespawn", rtshop$t);
        }
    }

    private static void onRespawn$safe(PlayerEvent.PlayerRespawnEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p instanceof FakePlayer) return;
        guard(p, p.inventoryMenu);
        restoreKept(p);
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent e) {
        try {
            onLogin$safe(e);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("LoanGear.onLogin", rtshop$t);
        }
    }

    private static void onLogin$safe(PlayerEvent.PlayerLoggedInEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p instanceof FakePlayer) return;
        guard(p, p.inventoryMenu);
        login(p);
    }

    /**
     * 접속할 때: 끝난 대여의 기록을 지우고, 진행 중인 대여 퀘스트에 장비가 없으면(3.97.0 전에 받은 퀘스트 · 잃은 장비) 새로 빌려준다.
     * 새로 빌려준 수.
     */
    public static int login(ServerPlayer p) {
        check(p);   // 끝난 대여는 먼저 돌려받는다
        Set<String> have = new HashSet<>();
        Inventory inv = p.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack s = inv.getItem(i);
            if (valid(p, s)) have.add(questOf(s));
        }
        for (Tag t : keep(p)) {
            ItemStack s = ItemStack.of((CompoundTag) t);
            if (valid(p, s)) have.add(questOf(s));
        }
        int n = 0;
        if (!config().enabled) return 0;
        for (QuestDef q : QuestManager.activeQuests(p)) {
            if (!lends(q.id) || have.contains(q.id)) continue;
            if (!issue(p, q).isEmpty()) n++;
        }
        if (n > 0) check(p);
        return n;
    }

    // ------------------------------------------------------------------ 모루 · 숫돌 · 액자 · 갑옷 거치대

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onAnvil(AnvilUpdateEvent e) {
        try {
            onAnvil$safe(e);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("LoanGear.onAnvil", rtshop$t);
        }
    }

    private static void onAnvil$safe(AnvilUpdateEvent e) {
        if (is(e.getLeft()) || is(e.getRight())) e.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onGrindstone(GrindstoneEvent.OnPlaceItem e) {
        try {
            onGrindstone$safe(e);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("LoanGear.onGrindstone", rtshop$t);
        }
    }

    private static void onGrindstone$safe(GrindstoneEvent.OnPlaceItem e) {
        if (is(e.getTopItem()) || is(e.getBottomItem())) e.setCanceled(true);
    }

    /** 액자 · 알레이처럼 물건을 받아 드는 것. */
    public static boolean holderEntity(Entity t) {
        return t instanceof ItemFrame || t instanceof ArmorStand || t instanceof Allay;
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onEntityInteract(PlayerInteractEvent.EntityInteract e) {
        try {
            onEntityInteract$safe(e);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("LoanGear.onEntityInteract", rtshop$t);
        }
    }

    private static void onEntityInteract$safe(PlayerInteractEvent.EntityInteract e) {
        if (!is(e.getItemStack()) || !holderEntity(e.getTarget())) return;
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.FAIL);
        if (e.getEntity() instanceof ServerPlayer p) Notice.send(p, Component.translatable("rtshop.loan.no_store").withStyle(ChatFormatting.RED), true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onEntityInteractAt(PlayerInteractEvent.EntityInteractSpecific e) {
        try {
            onEntityInteractAt$safe(e);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("LoanGear.onEntityInteractAt", rtshop$t);
        }
    }

    private static void onEntityInteractAt$safe(PlayerInteractEvent.EntityInteractSpecific e) {
        if (!is(e.getItemStack()) || !holderEntity(e.getTarget())) return;
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.FAIL);
    }

    // ------------------------------------------------------------------ 보스 구역 밖에서는 철 장비 정도

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onAttributes(ItemAttributeModifierEvent e) {
        try {
            onAttributes$safe(e);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("LoanGear.onAttributes", rtshop$t);
        }
    }

    private static void onAttributes$safe(ItemAttributeModifierEvent e) {
        ItemStack s = e.getItemStack();
        if (!weak(s)) return;
        weaken(e, cfg(clientSide()));
    }

    /**
     * 공격력 덧셈은 weakAttack 까지, 방어는 그 칸의 weakArmor 까지 (원래 값이 더 낮으면 그대로), 공격 속도와 불이익(음수)은 그대로,
     * 그 밖의 이로운 능력치(방어 강도 · 밀치기 저항 · 체력 · 주문 위력 · 원거리 피해 …)는 뺀다.
     */
    static void weaken(ItemAttributeModifierEvent e, Config c) {
        List<Map.Entry<Attribute, AttributeModifier>> all = new ArrayList<>(e.getModifiers().entries());
        if (all.isEmpty()) return;
        e.clearModifiers();
        double dmg = 0, armor = 0;
        boolean hasDmg = false, hasArmor = false;
        for (Map.Entry<Attribute, AttributeModifier> en : all) {
            Attribute a = en.getKey();
            AttributeModifier m = en.getValue();
            boolean add = m.getOperation() == AttributeModifier.Operation.ADDITION;
            if (a == Attributes.ATTACK_DAMAGE && add) {
                dmg += m.getAmount();
                hasDmg = true;
            } else if (a == Attributes.ARMOR && add) {
                armor += m.getAmount();
                hasArmor = true;
            } else if (a == Attributes.ATTACK_SPEED || m.getAmount() < 0) {
                e.addModifier(a, m);
            }
        }
        if (hasDmg) {
            e.addModifier(Attributes.ATTACK_DAMAGE, new AttributeModifier(BASE_DAMAGE, "rtshop_loan_weak", Math.min(dmg, c.weakAttack), AttributeModifier.Operation.ADDITION));
        }
        EquipmentSlot slot = e.getSlotType();
        if (hasArmor && slot.getType() == EquipmentSlot.Type.ARMOR) {
            int i = Mth.clamp(slot.getIndex(), 0, 3);
            e.addModifier(Attributes.ARMOR, new AttributeModifier(ARMOR_IDS[i], "rtshop_loan_weak", Math.min(armor, c.weakArmor[i]), AttributeModifier.Operation.ADDITION));
        }
    }

    // ------------------------------------------------------------------ 몸에 거는 보정 (이벤트를 거치지 않는 장비)

    /**
     * 모드팩에서는 장비의 능력치를 ItemAttributeModifierEvent 뒤에 다시 정하는 모드가 있다 (3.97.0 첫 모드팩 시험: 아스널 장검의 공격력 8 이 약함 표식에도
     * 그대로 — Fabric 쪽 아이템 API 가 ItemStack 의 능력치를 이벤트 뒤에 돌려줌). 그래서 실제로 몸에 걸리는 값(getAttributeModifiers 의 마지막 결과)을 보고,
     * 약한 대여 장비가 허용치보다 더 주는 만큼을 플레이어 쪽 능력치에서 뺀다. 이벤트가 먹는 장비(바닐라 등)는 이미 줄어 있어 뺄 것이 없다.
     * 덧셈은 넘는 만큼 빼고, 곱하기(기준)는 그 합만큼, 곱하기(전체)는 그 곱의 역수로. 공격 속도는 건드리지 않는다.
     */
    private static final Map<UUID, Map<UUID, Attribute>> APPLIED = new HashMap<>();

    static UUID compId(Attribute a, AttributeModifier.Operation op) {
        ResourceLocation rl = ForgeRegistries.ATTRIBUTES.getKey(a);
        return UUID.nameUUIDFromBytes(("rtshop:loan_weak:" + rl + ":" + op.name()).getBytes(StandardCharsets.UTF_8));
    }

    /** 약한 대여 장비 때문에 몸에 걸 보정 (능력치 → {덧셈 초과, 곱하기(기준) 합, 곱하기(전체) 곱}). */
    public static Map<Attribute, double[]> compensation(ServerPlayer p) {
        Config c = config();
        Map<Attribute, double[]> out = new HashMap<>();
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            ItemStack s = p.getItemBySlot(slot);
            if (!weak(s)) continue;
            com.google.common.collect.Multimap<Attribute, AttributeModifier> mods = s.getAttributeModifiers(slot);
            for (Attribute a : mods.keySet()) {
                if (a == Attributes.ATTACK_SPEED) continue;
                double add = 0, base = 0, total = 1;
                for (AttributeModifier m : mods.get(a)) {
                    switch (m.getOperation()) {
                        case ADDITION -> add += m.getAmount();
                        case MULTIPLY_BASE -> base += Math.max(0, m.getAmount());
                        case MULTIPLY_TOTAL -> total *= 1 + Math.max(0, m.getAmount());
                    }
                }
                double allowed = a == Attributes.ATTACK_DAMAGE && slot == EquipmentSlot.MAINHAND ? c.weakAttack
                        : a == Attributes.ARMOR && slot.getType() == EquipmentSlot.Type.ARMOR ? c.weakArmor[Mth.clamp(slot.getIndex(), 0, 3)] : 0;
                double over = Math.max(0, add - allowed);
                if (over < 1e-9 && base < 1e-9 && total <= 1 + 1e-9) continue;
                double[] v = out.computeIfAbsent(a, k -> new double[]{0, 0, 1});
                v[0] += over;
                v[1] += base;
                v[2] *= total;
            }
        }
        return out;
    }

    /** 보정을 몸에 건다 (바뀐 것만), 필요 없어진 것은 뗀다. */
    public static void compensate(ServerPlayer p) {
        Map<Attribute, double[]> want = compensation(p);
        Map<UUID, Attribute> was = APPLIED.getOrDefault(p.getUUID(), Map.of());
        Map<UUID, Attribute> now = new HashMap<>();
        for (Map.Entry<Attribute, double[]> en : want.entrySet()) {
            AttributeInstance inst = p.getAttribute(en.getKey());
            if (inst == null) continue;
            double[] v = en.getValue();
            put(inst, en.getKey(), AttributeModifier.Operation.ADDITION, -v[0], now);
            put(inst, en.getKey(), AttributeModifier.Operation.MULTIPLY_BASE, -v[1], now);
            put(inst, en.getKey(), AttributeModifier.Operation.MULTIPLY_TOTAL, v[2] > 1 ? 1 / v[2] - 1 : 0, now);
        }
        for (Map.Entry<UUID, Attribute> en : was.entrySet()) {
            if (now.containsKey(en.getKey())) continue;
            AttributeInstance inst = p.getAttribute(en.getValue());
            if (inst != null) inst.removeModifier(en.getKey());
        }
        if (now.isEmpty()) APPLIED.remove(p.getUUID());
        else APPLIED.put(p.getUUID(), now);
    }

    private static void put(AttributeInstance inst, Attribute a, AttributeModifier.Operation op, double amount, Map<UUID, Attribute> now) {
        UUID id = compId(a, op);
        AttributeModifier cur = inst.getModifier(id);
        if (Math.abs(amount) < 1e-9) {
            if (cur != null) inst.removeModifier(id);
            return;
        }
        now.put(id, a);
        if (cur != null && cur.getOperation() == op && Math.abs(cur.getAmount() - amount) < 1e-9) return;
        if (cur != null) inst.removeModifier(id);
        inst.addTransientModifier(new AttributeModifier(id, "rtshop_loan_weak", amount, op));
    }

    /** 점검용: 몸에 건 보정을 모두 뗀다. */
    public static void clearCompensationForTest(ServerPlayer p) {
        Map<UUID, Attribute> was = APPLIED.remove(p.getUUID());
        if (was == null) return;
        for (Map.Entry<UUID, Attribute> en : was.entrySet()) {
            AttributeInstance inst = p.getAttribute(en.getValue());
            if (inst != null) inst.removeModifier(en.getKey());
        }
    }

    /** 손에 쥐거나 입은 장비가 바뀌면 곧바로 (1초 점검을 기다리지 않고). */
    @SubscribeEvent
    public static void onEquipment(LivingEquipmentChangeEvent e) {
        try {
            onEquipment$safe(e);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("LoanGear.onEquipment", rtshop$t);
        }
    }

    private static void onEquipment$safe(LivingEquipmentChangeEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p instanceof FakePlayer) return;
        if (!is(e.getFrom()) && !is(e.getTo()) && !APPLIED.containsKey(p.getUUID())) return;
        compensate(p);
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent e) {
        try {
            onLogout$safe(e);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("LoanGear.onLogout", rtshop$t);
        }
    }

    private static void onLogout$safe(PlayerEvent.PlayerLoggedOutEvent e) {
        APPLIED.remove(e.getEntity().getUUID());
    }

    // ------------------------------------------------------------------ 퀘스트 창의 한 줄

    /** 의뢰서 · 공략 메모에 붙일 대여 안내 (빌려주지 않는 퀘스트면 ""). */
    public static String note(ServerPlayer p, QuestDef q, boolean active) {
        if (q == null || !lends(q.id)) return "";
        return active
                ? StoryText.pick(p, "대여 장비: 이 퀘스트 동안 빌린 장비는 보스 구역에서만 제 힘을 내고, 퀘스트를 끝내면 돌려줍니다. 바꾸려면 마을에서 퀘스트를 준 사람에게 말을 거세요.",
                "Loaned gear: the gear lent for this quest is at full strength only where you fight the boss, and goes back when you finish the quest. To change it, talk to whoever gave you the quest in town.")
                : StoryText.pick(p, "대여 장비: 이 퀘스트를 받으면 한 단계 위의 장비를 골라 빌립니다 (직업마다 두 가지 · 보스 구역에서만 제 힘).",
                "Loaned gear: taking this quest lets you choose a piece of next-chapter gear to borrow (two per job · full strength only where you fight the boss).");
    }

    // ------------------------------------------------------------------ 명령어

    @SubscribeEvent
    public static void onCommands(RegisterCommandsEvent event) {
        try {
            onCommands$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("LoanGear.onCommands", rtshop$t);
        }
    }

    private static void onCommands$safe(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("rtshop").then(Commands.literal("loan")
                .then(Commands.literal("choose").then(Commands.argument("quest", StringArgumentType.string()).then(Commands.argument("item", StringArgumentType.greedyString()).executes(ctx -> {
                    ServerPlayer p = ctx.getSource().getPlayerOrException();
                    String r = choose(p, StringArgumentType.getString(ctx, "quest"), StringArgumentType.getString(ctx, "item").trim());
                    if (!"ok".equals(r)) Notice.send(p, Component.translatable("rtshop.loan.no_" + r).withStyle(ChatFormatting.RED));
                    return "ok".equals(r) ? 1 : 0;
                }))))
                .then(Commands.literal("change").then(Commands.argument("quest", StringArgumentType.greedyString()).executes(ctx -> {
                    ServerPlayer p = ctx.getSource().getPlayerOrException();
                    String r = change(p, StringArgumentType.getString(ctx, "quest").trim());
                    if (!"ok".equals(r)) Notice.send(p, Component.translatable("rtshop.loan.no_" + r).withStyle(ChatFormatting.RED));
                    return "ok".equals(r) ? 1 : 0;
                })))
                .then(Commands.literal("give").requires(s -> s.hasPermission(2)).then(Commands.argument("player", EntityArgument.player())
                        .then(Commands.argument("quest", StringArgumentType.word()).executes(ctx -> {
                            ServerPlayer t = EntityArgument.getPlayer(ctx, "player");
                            String qid = StringArgumentType.getString(ctx, "quest");
                            QuestDef q = QuestManager.loaded().quests.get(qid);
                            if (q == null || !lends(qid) || !QuestManager.isActive(t, qid)) {
                                ctx.getSource().sendFailure(Component.translatable("rtshop.loan.cmd_no_quest", qid));
                                return 0;
                            }
                            ItemStack s = issue(t, q);
                            ctx.getSource().sendSuccess(() -> Component.translatable("rtshop.loan.cmd_given", t.getDisplayName(), s.getHoverName()), true);
                            return s.isEmpty() ? 0 : 1;
                        }))))
                .then(Commands.literal("take").requires(s -> s.hasPermission(2)).then(Commands.argument("player", EntityArgument.player()).executes(ctx -> {
                    ServerPlayer t = EntityArgument.getPlayer(ctx, "player");
                    int n = 0;
                    for (String q : new ArrayList<>(cur(t).getAllKeys())) {
                        n += take(t, x -> q.equals(x.getString(K_QUEST)), true).size();
                        cur(t).remove(q);
                    }
                    int fn = n;
                    ctx.getSource().sendSuccess(() -> Component.translatable("rtshop.loan.cmd_taken", t.getDisplayName(), fn), true);
                    return n;
                })))
                .then(Commands.literal("list").requires(s -> s.hasPermission(2)).then(Commands.argument("player", EntityArgument.player()).executes(ctx -> list(ctx.getSource(), EntityArgument.getPlayer(ctx, "player")))))));
    }

    private static int list(CommandSourceStack src, ServerPlayer t) {
        CompoundTag c = cur(t);
        if (c.isEmpty()) {
            src.sendSuccess(() -> Component.translatable("rtshop.loan.cmd_none", t.getDisplayName()), false);
            return 0;
        }
        for (String q : c.getAllKeys()) {
            Item it = pick(q, job(t));
            boolean in = inZone(t, q);
            src.sendSuccess(() -> Component.translatable("rtshop.loan.cmd_row", q, it == null ? Component.literal("-") : new ItemStack(it).getHoverName(),
                    Component.translatable(in ? "rtshop.loan.cmd_in" : "rtshop.loan.cmd_out")), false);
        }
        return c.size();
    }
}
