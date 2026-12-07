package com.rtshop.shop;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.rtshop.RtShop;
import com.rtshop.economy.Economy;
import com.rtshop.net.ShopNet;
import com.rtshop.net.StoryPacket;
import com.rtshop.notice.Notice;
import com.rtshop.quest.QuestDef;
import com.rtshop.quest.QuestManager;
import com.rtshop.story.StoryText;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.loading.FMLPaths;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.registries.ForgeRegistries;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 3.98.0 <b>장비 의뢰</b> (EC-4, 사용자 12-07 22:08 「추천대로」 — docs/plan_gear_1207.md 2절 · 고른 것 A 나 · B 20% · C 초안):
 * <ul>
 * <li>대장장이 브람(shop_blacksmith)이 장마다 장비 묶음을 맡는다. 그 장의 이야기를 시작하면(opens 퀘스트를 받거나 끝냄) 묶음이 보인다.</li>
 * <li>묶음마다 의뢰 사슬(퀘스트 — 그 장 보스 처치 + 보스 재료 · 네더라이트 주괴 · 희귀 보석 납품). 하나 끝낼 때마다 묶음에서 장비 하나를 고를 권리를 얻는다.</li>
 * <li>고를 때 그 장비 상점 값의 feePct %(20%)를 수수료로 낸다. 이미 받은 장비는 다시 고를 수 없다.</li>
 * <li>사슬이 끝나면 「다시 의뢰」: 재료(again) + 수수료로 남은 장비를 하나씩.</li>
 * <li>돈으로 사는 길은 그대로 (장비 상인).</li>
 * </ul>
 * 설정 config/rtshop/commissions.json (기본 rtshop_defaults/commissions.json — tools/gen_commissions.py), 퀘스트 quests/commissions.json.
 * 플레이어 기록은 PlayerPersisted 의 rtshop_commission {picks: 묶음 → 고를 수 있는 수, got: 묶음 → 받은 장비 ID}.
 */
@Mod.EventBusSubscriber(modid = RtShop.MODID)
public final class Commissions {
    private Commissions() {
    }

    public static final String NPC = "shop_blacksmith";
    static final String DATA = "rtshop_commission", PICKS = "picks", GOT = "got";
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

    public static final class Text {
        public String ko = "", en = "";

        String pick(ServerPlayer p) {
            return StoryText.pick(p, ko, en == null || en.isEmpty() ? ko : en);
        }
    }

    public static final class Group {
        public Text name = new Text();
        public List<String> items = new ArrayList<>();
    }

    public static final class Order {
        public String quest = "";
        public boolean optional;
    }

    public static final class Mat {
        /** 아이템 ID, 「가,나」 = 그 가운데 아무거나 (퀘스트의 납품과 같은 꼴). */
        public String item = "";
        public int count = 1;
        /** "" = 늘, "모드" = 그 모드가 있을 때만, "!모드" = 없을 때만. */
        public String mod = "";
        public Text name;
    }

    public static final class Bundle {
        public String id = "";
        public int chapter;
        public Text title = new Text();
        public List<String> opens = new ArrayList<>();
        public List<Group> groups = new ArrayList<>();
        public Map<String, Text> lore = new LinkedHashMap<>();
        public List<Order> orders = new ArrayList<>();
        public List<Mat> again = new ArrayList<>();

        /** 이 묶음의 장비 (이 모드팩에 있는 것만, 묶음의 차례대로). */
        public List<String> items() {
            List<String> out = new ArrayList<>();
            for (Group g : groups) for (String id : g.items) if (item(id) != null && !out.contains(id)) out.add(id);
            return out;
        }
    }

    public static final class Config {
        public String _help = "";
        public int version = 1;
        public int feePct = 20;
        public List<Bundle> bundles = new ArrayList<>();
    }

    private static Config config;

    public static Path file() {
        return FMLPaths.CONFIGDIR.get().resolve("rtshop").resolve("commissions.json");
    }

    /** 모드에 든 기본 묶음. */
    public static Config defaults() {
        try (InputStream in = Commissions.class.getResourceAsStream("/rtshop_defaults/commissions.json")) {
            if (in != null) return GSON.fromJson(new String(in.readAllBytes(), StandardCharsets.UTF_8), Config.class);
        } catch (Exception e) {
            RtShop.LOGGER.warn("[rtshop] 기본 장비 의뢰 묶음을 읽지 못했습니다: {}", e.toString());
        }
        return new Config();
    }

    public static synchronized Config config() {
        if (config == null) {
            Config c = null;
            Path f = file();
            try {
                if (Files.exists(f)) c = GSON.fromJson(Files.readString(f, StandardCharsets.UTF_8), Config.class);
            } catch (Exception e) {
                RtShop.LOGGER.warn("[rtshop] commissions.json 을 읽지 못해 기본값을 씁니다: {}", e.toString());
            }
            Config d = defaults();
            boolean write = c == null;
            if (c == null) c = d;
            else if (c.version < d.version) {   // 판이 오른 기본값: 운영자가 더한 묶음은 그대로, 같은 id 는 새 판으로
                Map<String, Bundle> mine = new LinkedHashMap<>();
                for (Bundle b : c.bundles) mine.put(b.id, b);
                for (Bundle b : d.bundles) mine.put(b.id, b);
                c.bundles = new ArrayList<>(mine.values());
                c.version = d.version;
                c._help = d._help;
                write = true;
            }
            if (c.bundles == null) c.bundles = new ArrayList<>();
            c.bundles.sort(java.util.Comparator.comparingInt(b -> b.chapter));   // 3.99.0: 판을 올려 붙인 묶음도 장 차례대로 (창의 단추 차례)
            c.feePct = Math.max(0, Math.min(100, c.feePct));
            if (write) {
                try {
                    Files.createDirectories(f.getParent());
                    Files.writeString(f, GSON.toJson(c), StandardCharsets.UTF_8);
                } catch (Exception e) {
                    RtShop.LOGGER.warn("[rtshop] commissions.json 을 쓰지 못했습니다: {}", e.toString());
                }
            }
            config = c;
        }
        return config;
    }

    public static synchronized void reload() {
        config = null;
    }

    public static Bundle bundle(String id) {
        for (Bundle b : config().bundles) if (b.id.equals(id)) return b;
        return null;
    }

    /** 이 퀘스트가 의뢰 사슬의 하나면 그 묶음 (아니면 null). */
    public static Bundle bundleOfQuest(String questId) {
        if (questId == null) return null;
        for (Bundle b : config().bundles) for (Order o : b.orders) if (questId.equals(o.quest)) return b;
        return null;
    }

    static Item item(String id) {
        ResourceLocation rl = ResourceLocation.tryParse(id == null ? "" : id.trim());
        if (rl == null || !ForgeRegistries.ITEMS.containsKey(rl)) return null;
        Item it = ForgeRegistries.ITEMS.getValue(rl);
        return it == null || it == net.minecraft.world.item.Items.AIR ? null : it;
    }

    static boolean modOk(String mod) {
        return QuestDef.modOk(mod == null ? "" : mod);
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

    public static int picks(ServerPlayer p, String bundle) {
        return data(p).getCompound(PICKS).getInt(bundle);
    }

    static void setPicks(ServerPlayer p, String bundle, int n) {
        CompoundTag d = data(p);
        CompoundTag c = d.getCompound(PICKS);
        if (n <= 0) c.remove(bundle);
        else c.putInt(bundle, n);
        d.put(PICKS, c);
    }

    public static List<String> got(ServerPlayer p, String bundle) {
        List<String> out = new ArrayList<>();
        for (Tag t : data(p).getCompound(GOT).getList(bundle, Tag.TAG_STRING)) out.add(t.getAsString());
        return out;
    }

    static void addGot(ServerPlayer p, String bundle, String item) {
        CompoundTag d = data(p);
        CompoundTag g = d.getCompound(GOT);
        ListTag l = g.getList(bundle, Tag.TAG_STRING);
        l.add(StringTag.valueOf(item));
        g.put(bundle, l);
        d.put(GOT, g);
    }

    /** 점검용: 기록을 지운다. */
    public static void clearForTest(ServerPlayer p) {
        CompoundTag root = p.getPersistentData();
        CompoundTag per = root.getCompound(Player.PERSISTED_NBT_TAG);
        per.remove(DATA);
        root.put(Player.PERSISTED_NBT_TAG, per);
    }

    // ------------------------------------------------------------------ 상태

    /** 이 묶음이 보이는가 (그 장의 이야기를 시작했음 — opens 퀘스트를 받았거나 끝냄). */
    public static boolean open(ServerPlayer p, Bundle b) {
        if (b == null) return false;
        if (b.opens.isEmpty()) return true;
        for (String q : b.opens) if (QuestManager.isActive(p, q) || QuestManager.isCompleted(p, q)) return true;
        return false;
    }

    /** 사슬이 끝났는가 (선택 의뢰가 아닌 의뢰를 모두 끝냄 — 이 모드팩에 없는 퀘스트는 빼고). */
    public static boolean chainDone(ServerPlayer p, Bundle b) {
        boolean any = false;
        for (Order o : b.orders) {
            if (o.optional || !QuestManager.loaded().quests.containsKey(o.quest)) continue;
            any = true;
            if (!QuestManager.isCompleted(p, o.quest)) return false;
        }
        return any;
    }

    /** 장비의 수수료: 마을 상점 가운데 가장 싼 사는 값(꾸밈 없는 품목)의 feePct % (팔지 않는 장비는 장비 값 공식으로). */
    public static long fee(String itemId) {
        Item it = item(itemId);
        if (it == null) return 0;
        long price = shopPrice(it);
        if (price <= 0) {
            try {
                price = Pricing.gear(new ItemStack(it));
            } catch (Throwable t) {
                price = 0;
            }
        }
        return (long) Math.ceil(price * config().feePct / 100.0 - 1.0e-9);
    }

    public static long shopPrice(Item it) {
        ShopData.Entry e = shopEntry(it);
        return e == null ? -1 : e.price;
    }

    /**
     * 그 장비를 파는 마을 상점의 품목 (이동 상인 빼고, 가장 싼 것). 꾸밈 없는 품목을 먼저 보고, 없으면 꾸밈이 붙은 품목
     * (3.99.0: 아이언 스펠북의 마법검처럼 주문이 새겨진 채로 파는 장비 — 그 값과 그 모습 그대로).
     */
    public static ShopData.Entry shopEntry(Item it) {
        ShopData.Entry plain = null, tagged = null;
        try {
            for (ShopData d : ShopServer.shops().values()) {
                if (d == null || TravelMerchant.ID.equals(d.id)) continue;
                for (ShopData.Entry e : d.entries) {
                    if (!e.buyable || e.price <= 0 || e.stack.isEmpty() || e.stack.getItem() != it) continue;
                    if (!e.stack.hasTag()) {
                        if (plain == null || e.price < plain.price) plain = e;
                    } else if (tagged == null || e.price < tagged.price) tagged = e;
                }
            }
        } catch (Throwable ignored) {
        }
        return plain != null ? plain : tagged;
    }

    /** 의뢰로 줄 장비 한 개: 상점이 파는 모습 그대로 (없으면 아이템의 기본 모습 — 모드가 기본으로 넣는 주문 · 데이터 포함). */
    public static ItemStack stackFor(Item it) {
        ShopData.Entry e = shopEntry(it);
        if (e != null) return e.stack.copyWithCount(1);
        try {
            return it.getDefaultInstance();
        } catch (Throwable t) {
            return new ItemStack(it);
        }
    }

    /** 다시 의뢰의 재료 (이 모드팩에 맞는 것만): {아이템 꼴, 수, 가진 수}. */
    static List<Object[]> againNeeds(ServerPlayer p, Bundle b) {
        List<Object[]> out = new ArrayList<>();
        for (Mat m : b.again) {
            if (!modOk(m.mod)) continue;
            out.add(new Object[]{m, m.count, QuestManager.countItems(p, m.item)});
        }
        return out;
    }

    // ------------------------------------------------------------------ 의뢰를 끝냈을 때 (QuestManager.turnIn)

    public static int picksGivenForTest, pickedForTest;

    /**
     * 의뢰 사슬의 퀘스트를 넘겼다: 고를 권리 하나. 넘기는 대화(브람의 마치는 말)를 가리지 않도록 창은 바로 열지 않고,
     * 채팅의 [진열대 보기] 나 브람의 [장비 의뢰] 로 연다.
     */
    public static void orderDone(ServerPlayer p, String questId) {
        Bundle b = bundleOfQuest(questId);
        if (b == null) return;
        setPicks(p, b.id, picks(p, b.id) + 1);
        picksGivenForTest++;
        Component link = Component.translatable("rtshop.commission.open_link").withStyle(st -> st.withColor(ChatFormatting.GREEN).withUnderlined(true)
                .withClickEvent(new net.minecraft.network.chat.ClickEvent(net.minecraft.network.chat.ClickEvent.Action.RUN_COMMAND, "/rtshop commission open " + b.id)));
        QuestDef q = QuestManager.loaded().quests.get(questId);
        String title = q == null ? b.title.pick(p) : StoryText.t(p, q.title);
        Notice.send(p, Component.translatable("rtshop.commission.pick_ready", title).withStyle(ChatFormatting.GOLD).append(" ").append(link));
    }

    // ------------------------------------------------------------------ 고르기 · 다시 의뢰

    /** 결과 (점검용 열쇠): ok · closed · no_pick · got · unknown · gold · mats · chain. */
    public static String lastResultForTest = "";

    /** 고를 권리로 장비를 받는다 (수수료를 냄). */
    public static String pick(ServerPlayer p, String bundleId, String itemId) {
        return take(p, bundleId, itemId, false);
    }

    /** 사슬이 끝난 뒤: 재료 + 수수료로 남은 장비를 받는다. */
    public static String again(ServerPlayer p, String bundleId, String itemId) {
        return take(p, bundleId, itemId, true);
    }

    private static String take(ServerPlayer p, String bundleId, String itemId, boolean again) {
        Bundle b = bundle(bundleId);
        String r = check(p, b, itemId, again);
        lastResultForTest = r;
        if (!"ok".equals(r)) {
            Notice.send(p, Component.translatable("rtshop.commission.no_" + r).withStyle(ChatFormatting.RED));
            return r;
        }
        long fee = fee(itemId);
        if (again) {
            for (Object[] n : againNeeds(p, b)) QuestManager.takeItems(p, ((Mat) n[0]).item, (Integer) n[1]);
        } else {
            setPicks(p, b.id, picks(p, b.id) - 1);
        }
        if (fee > 0) {
            Economy.addWallet(p, -fee);
            com.rtshop.rank.Ranks.spent(p, fee);
        }
        ItemStack s = stackFor(item(itemId));   // 3.99.0: 상점이 파는 모습 그대로 (마법검의 새겨진 주문 등)
        addGot(p, b.id, itemId);
        pickedForTest++;
        Component name = s.getHoverName();
        if (!p.getInventory().add(s)) p.drop(s, false);
        p.getInventory().setChanged();
        Notice.send(p, Component.translatable(again ? "rtshop.commission.got_again" : "rtshop.commission.got", name, String.format("%,d", fee)).withStyle(ChatFormatting.GOLD));
        String said = lore(p, b, itemId);
        if (!said.isEmpty()) com.rtshop.story.Dialogue.hear(p, said);
        showShelf(p, b.id);
        return r;
    }

    static String check(ServerPlayer p, Bundle b, String itemId, boolean again) {
        if (b == null || !b.items().contains(itemId)) return "unknown";
        if (!open(p, b)) return "closed";
        if (got(p, b.id).contains(itemId)) return "got";
        if (again) {
            if (!chainDone(p, b)) return "chain";
            for (Object[] n : againNeeds(p, b)) if ((Integer) n[2] < (Integer) n[1]) return "mats";
        } else if (picks(p, b.id) <= 0) return "no_pick";
        if (Economy.wallet(p) < fee(itemId)) return "gold";
        return "ok";
    }

    static String lore(ServerPlayer p, Bundle b, String itemId) {
        Text t = b.lore.get(itemId);
        return t == null ? "" : t.pick(p);
    }

    // ------------------------------------------------------------------ 창

    /** 고르는 창의 내용. focus = 먼저 보일 묶음 (없으면 고를 것이 있는 묶음 · 가장 뒤의 장). */
    public static JsonObject view(ServerPlayer p, String focus) {
        JsonObject o = new JsonObject();
        JsonArray arr = new JsonArray();
        String pickFocus = null, last = null;
        java.util.Set<String> seen = com.rtshop.quest.LoanGear.seen(p);
        String job = com.rtshop.quest.LoanGear.job(p);
        for (Bundle b : config().bundles) {
            if (!open(p, b)) continue;
            JsonObject x = new JsonObject();
            x.addProperty("id", b.id);
            x.addProperty("chapter", b.chapter);
            x.addProperty("title", b.title.pick(p));
            int picks = picks(p, b.id);
            boolean done = chainDone(p, b);
            x.addProperty("picks", picks);
            x.addProperty("chainDone", done);
            JsonArray chain = new JsonArray();
            boolean nowSet = false;
            for (Order od : b.orders) {
                QuestDef q = QuestManager.loaded().quests.get(od.quest);
                if (q == null) continue;
                JsonObject c = new JsonObject();
                c.addProperty("title", StoryText.t(p, q.title));
                String st = QuestManager.isCompleted(p, q.id) ? "done" : QuestManager.isActive(p, q.id) ? "now" : "todo";
                if ("todo".equals(st) && !nowSet && !od.optional && QuestManager.isAvailable(p, q)) st = "next";
                if (!"done".equals(st) && !od.optional) nowSet = true;
                c.addProperty("state", st);
                c.addProperty("optional", od.optional);
                chain.add(c);
            }
            x.add("chain", chain);
            List<String> gotList = got(p, b.id);
            JsonArray groups = new JsonArray();
            for (Group g : b.groups) {
                JsonObject gj = new JsonObject();
                gj.addProperty("name", g.name.pick(p));
                JsonArray items = new JsonArray();
                for (String id : g.items) {
                    Item it = item(id);
                    if (it == null) continue;
                    JsonObject ij = new JsonObject();
                    ij.addProperty("id", id);
                    ij.addProperty("fee", fee(id));
                    long price = shopPrice(it);
                    ij.addProperty("price", price);
                    ij.addProperty("got", gotList.contains(id));
                    ij.addProperty("seen", seen.contains(id));
                    ij.addProperty("rec", recommended(job, new ItemStack(it)));
                    ij.addProperty("lore", lore(p, b, id));
                    items.add(ij);
                }
                if (items.size() == 0) continue;
                gj.add("items", items);
                groups.add(gj);
            }
            x.add("groups", groups);
            JsonArray again = new JsonArray();
            for (Object[] n : againNeeds(p, b)) {
                Mat m = (Mat) n[0];
                JsonObject a = new JsonObject();
                a.addProperty("item", m.item);
                a.addProperty("count", (Integer) n[1]);
                a.addProperty("have", (Integer) n[2]);
                if (m.name != null) a.addProperty("name", m.name.pick(p));
                again.add(a);
            }
            x.add("again", again);
            arr.add(x);
            if (picks > 0 && pickFocus == null) pickFocus = b.id;
            last = b.id;
        }
        o.add("bundles", arr);
        String f = focus != null && !focus.isEmpty() ? focus : pickFocus != null ? pickFocus : last;
        if (f != null) o.addProperty("focus", f);
        o.addProperty("wallet", Economy.wallet(p));
        o.addProperty("feePct", config().feePct);
        o.addProperty("job", job);
        return o;
    }

    /** 전투 직업에 맞는 장비인가 (창의 「추천」): 검사 검 · 단검 / 전사 도끼 · 둔기 · 창 / 탱커 갑옷 · 방패 / 궁수 활 · 쇠뇌 / 마법사 지팡이. */
    public static boolean recommended(String job, ItemStack s) {
        if (job == null || job.isEmpty() || s == null || s.isEmpty()) return false;
        String t;
        try {
            t = com.rtshop.job.JobConfig.get().baseWeaponType(s);
        } catch (Throwable e) {
            t = "";
        }
        boolean armor = net.minecraft.world.entity.LivingEntity.getEquipmentSlotForItem(s).getType() == net.minecraft.world.entity.EquipmentSlot.Type.ARMOR;
        return switch (job) {
            case "swordsman" -> "sword".equals(t) || "dagger".equals(t);
            case "warrior" -> "axe".equals(t) || "blunt".equals(t) || "spear".equals(t);
            case "tank" -> armor || s.canPerformAction(net.minecraftforge.common.ToolActions.SHIELD_BLOCK);
            case "archer" -> "bow".equals(t) || "crossbow".equals(t);
            case "mage" -> "staff".equals(t);
            default -> false;
        };
    }

    public static JsonObject lastViewForTest;

    /** 고르는 창을 연다 (열린 묶음이 없으면 알림만). */
    public static void showShelf(ServerPlayer p, String focus) {
        JsonObject v = view(p, focus);
        lastViewForTest = v;
        if (v.getAsJsonArray("bundles").size() == 0) {
            Notice.send(p, Component.translatable("rtshop.commission.none").withStyle(ChatFormatting.GRAY));
            return;
        }
        if (p instanceof FakePlayer || p.connection == null) return;
        ShopNet.CHANNEL.send(PacketDistributor.PLAYER.with(() -> p), new StoryPacket(StoryPacket.COMMISSION, v.toString()));
    }

    /** 대화 상자에 [장비 의뢰] 를 보일지 (브람이고 열린 묶음이 있음). */
    public static boolean offers(ServerPlayer p, String npcKey) {
        if (!NPC.equals(npcKey)) return false;
        for (Bundle b : config().bundles) if (open(p, b)) return true;
        return false;
    }

    // ------------------------------------------------------------------ 명령어 (창의 단추가 보낸다)

    @SubscribeEvent
    public static void onCommands(RegisterCommandsEvent event) {
        try {
            onCommands$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("Commissions.onCommands", rtshop$t);
        }
    }

    private static void onCommands$safe(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("rtshop").then(Commands.literal("commission")
                .then(Commands.literal("open").executes(ctx -> {
                    showShelf(ctx.getSource().getPlayerOrException(), null);
                    return 1;
                }).then(Commands.argument("bundle", StringArgumentType.word()).executes(ctx -> {
                    showShelf(ctx.getSource().getPlayerOrException(), StringArgumentType.getString(ctx, "bundle"));
                    return 1;
                })))
                .then(Commands.literal("pick").then(Commands.argument("bundle", StringArgumentType.word())
                        .then(Commands.argument("item", StringArgumentType.greedyString()).executes(ctx ->
                                "ok".equals(pick(ctx.getSource().getPlayerOrException(), StringArgumentType.getString(ctx, "bundle"),
                                        StringArgumentType.getString(ctx, "item").trim())) ? 1 : 0))))
                .then(Commands.literal("again").then(Commands.argument("bundle", StringArgumentType.word())
                        .then(Commands.argument("item", StringArgumentType.greedyString()).executes(ctx ->
                                "ok".equals(again(ctx.getSource().getPlayerOrException(), StringArgumentType.getString(ctx, "bundle"),
                                        StringArgumentType.getString(ctx, "item").trim())) ? 1 : 0))))
                // OP: 고를 권리 더하기 · 기록 지우기
                .then(Commands.literal("give").requires(s -> s.hasPermission(2)).then(Commands.argument("player", EntityArgument.player())
                        .then(Commands.argument("bundle", StringArgumentType.word()).then(Commands.argument("n", IntegerArgumentType.integer(1, 50)).executes(ctx -> {
                            ServerPlayer t = EntityArgument.getPlayer(ctx, "player");
                            String bid = StringArgumentType.getString(ctx, "bundle");
                            if (bundle(bid) == null) {
                                ctx.getSource().sendFailure(Component.translatable("rtshop.commission.no_unknown"));
                                return 0;
                            }
                            setPicks(t, bid, picks(t, bid) + IntegerArgumentType.getInteger(ctx, "n"));
                            ctx.getSource().sendSuccess(() -> Component.translatable("rtshop.commission.cmd_given", t.getDisplayName(), bid, picks(t, bid)), true);
                            return 1;
                        })))))
                .then(Commands.literal("reset").requires(s -> s.hasPermission(2)).then(Commands.argument("player", EntityArgument.player()).executes(ctx -> {
                    ServerPlayer t = EntityArgument.getPlayer(ctx, "player");
                    clearForTest(t);
                    ctx.getSource().sendSuccess(() -> Component.translatable("rtshop.commission.cmd_reset", t.getDisplayName()), true);
                    return 1;
                })))));
    }
}
