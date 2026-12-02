package com.rtshop.petition;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.rtshop.RtShop;
import com.rtshop.story.StoryText;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 민원 (3.60): 플레이어가 운영자에게 글을 남기고, 운영자가 답하고 종결한다.
 * <ul>
 * <li>플레이어: 시청 서기 하루(NPC 열쇠 attendance)에게 말을 걸어 [민원] → 창(client/PetitionScreen)에서 분류를 고르고 글을 써 접수, 내 민원과 답변 보기.
 *     명령: /rtshop report list · /rtshop report cancel &lt;번호&gt; (3.60 의 write 는 하루에게 가라는 안내로 바뀜)</li>
 * <li>운영자: /rtshop report all [done|분류] · answer &lt;번호&gt; &lt;글&gt; · close &lt;번호&gt; · delete &lt;번호&gt; · tp &lt;번호&gt;</li>
 * <li>분류: bug(버그·오류) · idea(건의) · player(신고) · land(토지·거래) · etc(기타)</li>
 * </ul>
 * 접수한 자리(차원·좌표)가 함께 적힌다. 새 민원은 접속 중인 운영자에게, 답변·종결은 그 플레이어에게 알린다 (없으면 다음 접속 때).
 * 저장: 월드 데이터 rtshop_petitions. 운영자 명령은 다른 운영자 기능처럼 크리에이티브·관전에서만 된다 (util/Perm).
 */
@Mod.EventBusSubscriber(modid = RtShop.MODID)
public final class Petitions {
    private Petitions() {
    }

    /** 기본값: 글의 최대 길이, 한 사람이 열어 둘 수 있는 민원 수, 다음 접수까지의 간격(초), 남겨 두는 종결 민원 수 (3.71: config/rtshop/petitions.json 으로 바꿀 수 있다). */
    public static final int MAX_LEN = 300, MAX_OPEN = 5, COOLDOWN_SEC = 30, KEEP_CLOSED = 300;

    /** 3.71: config/rtshop/petitions.json. 고친 뒤 /rtshop report reload. */
    public static final class Config {
        public int maxLength = MAX_LEN, maxOpen = MAX_OPEN, cooldownSeconds = COOLDOWN_SEC, keepClosed = KEEP_CLOSED;
        /** 시청 서기 곁으로 치는 거리 (칸). */
        public double clerkRange = 12.0;
        /** 새 민원을 접속 중인 운영자에게 알린다. */
        public boolean notifyOps = true;
    }

    private static Config config;

    public static synchronized Config cfg() {
        if (config == null) config = loadConfig();
        return config;
    }

    public static synchronized void reloadConfig() {
        config = loadConfig();
    }

    /** 점검용: 설정을 바로 바꾼다 (null = 파일에서 다시). */
    public static synchronized void forTestConfig(Config c) {
        config = c;
    }

    private static java.nio.file.Path configFile() {
        return net.minecraftforge.fml.loading.FMLPaths.CONFIGDIR.get().resolve("rtshop").resolve("petitions.json");
    }

    private static Config loadConfig() {
        Config c = new Config();
        java.nio.file.Path f = configFile();
        try {
            if (java.nio.file.Files.exists(f)) {
                com.google.gson.JsonObject o = com.google.gson.JsonParser.parseString(java.nio.file.Files.readString(f, java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
                if (o.has("maxLength")) c.maxLength = Math.max(20, Math.min(1000, o.get("maxLength").getAsInt()));
                if (o.has("maxOpen")) c.maxOpen = Math.max(1, Math.min(50, o.get("maxOpen").getAsInt()));
                if (o.has("cooldownSeconds")) c.cooldownSeconds = Math.max(0, Math.min(3600, o.get("cooldownSeconds").getAsInt()));
                if (o.has("keepClosed")) c.keepClosed = Math.max(10, Math.min(5000, o.get("keepClosed").getAsInt()));
                if (o.has("clerkRange")) c.clerkRange = Math.max(2.0, Math.min(64.0, o.get("clerkRange").getAsDouble()));
                if (o.has("notifyOps")) c.notifyOps = o.get("notifyOps").getAsBoolean();
                return c;
            }
            if (Boolean.getBoolean("rtshop.selftest") || Boolean.getBoolean("rtshop.clienttest")) return c;
            java.nio.file.Files.createDirectories(f.getParent());
            com.google.gson.JsonObject o = new com.google.gson.JsonObject();
            o.addProperty("_help", "민원: maxLength = 글의 최대 글자 수 (20~1000), maxOpen = 한 사람이 처리 전으로 열어 둘 수 있는 민원 수, cooldownSeconds = 다음 접수까지 기다리는 초, "
                    + "keepClosed = 남겨 두는 종결 민원 수 (넘으면 오래된 것부터 지움), clerkRange = 시청 서기 곁으로 치는 거리(칸), notifyOps = 새 민원을 접속 중인 운영자에게 알림. "
                    + "고친 뒤 /rtshop report reload. 운영자 창: /rtshop report admin (크리에이티브·관전의 OP).");
            o.addProperty("maxLength", c.maxLength);
            o.addProperty("maxOpen", c.maxOpen);
            o.addProperty("cooldownSeconds", c.cooldownSeconds);
            o.addProperty("keepClosed", c.keepClosed);
            o.addProperty("clerkRange", c.clerkRange);
            o.addProperty("notifyOps", c.notifyOps);
            java.nio.file.Files.writeString(f, new com.google.gson.GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create().toJson(o), java.nio.charset.StandardCharsets.UTF_8);
        } catch (Exception ex) {
            RtShop.LOGGER.warn("[rtshop] petitions.json 을 읽지 못했습니다: {}", ex.toString());
        }
        return c;
    }
    public static final int OPEN = 0, ANSWERED = 1, CLOSED = 2;
    /** file 의 실패 값. */
    public static final int ERR_EMPTY = -1, ERR_LONG = -2, ERR_MANY = -3, ERR_SOON = -4;
    /** 분류 (저장되는 이름). 화면의 이름은 언어 파일 rtshop.petition.cat.<이름>. */
    public static final List<String> CATS = List.of("bug", "idea", "player", "land", "etc");
    private static final String[] CAT_KO = {"버그·오류", "건의", "신고", "토지·거래", "기타"}, CAT_EN = {"bug", "suggestion", "player report", "land/trade", "other"};
    /** 민원 창구가 되는 NPC 의 열쇠 (시청 서기 하루) 와, 창구로 치는 거리. */
    public static final String CLERK = "attendance";
    public static final double CLERK_RANGE = 12.0;
    /** 운영자 창에 보내는 민원 수의 한도 (새 것부터). */
    public static final int ADMIN_LIST_MAX = 400;

    public static String catName(boolean en, String cat) {
        int i = CATS.indexOf(cat);
        if (i < 0) i = CATS.size() - 1;
        return en ? CAT_EN[i] : CAT_KO[i];
    }

    /** 시청 서기가 곁에 있는가 (민원 창은 서기 앞에서만 열리고 접수된다). */
    public static boolean nearClerk(ServerPlayer p) {
        try {
            return !p.level().getEntities(p, p.getBoundingBox().inflate(cfg().clerkRange), e -> CLERK.equals(com.rtshop.quest.QuestManager.npcKey(e))).isEmpty();
        } catch (Throwable t) {
            return false;
        }
    }

    private static final Map<UUID, Long> LAST = new HashMap<>();
    private static final DateTimeFormatter WHEN = DateTimeFormatter.ofPattern("MM-dd HH:mm").withZone(ZoneId.systemDefault());

    public static final class Entry {
        public int id, state, x, y, z;
        public UUID player;
        public String name = "", text = "", dim = "", answer = "", answeredBy = "", cat = "etc";
        public long time, answeredAt;
        /** 답변·종결을 그 플레이어가 보았는가 (접속해 있지 않을 때 달린 답은 다음 접속 때 알린다). */
        public boolean seen = true;

        CompoundTag save() {
            CompoundTag t = new CompoundTag();
            t.putInt("id", id);
            t.putInt("state", state);
            t.putInt("x", x);
            t.putInt("y", y);
            t.putInt("z", z);
            t.putUUID("player", player);
            t.putString("name", name);
            t.putString("text", text);
            t.putString("dim", dim);
            t.putString("cat", cat);
            t.putString("answer", answer);
            t.putString("answeredBy", answeredBy);
            t.putLong("time", time);
            t.putLong("answeredAt", answeredAt);
            t.putBoolean("seen", seen);
            return t;
        }

        static Entry load(CompoundTag t) {
            Entry e = new Entry();
            e.id = t.getInt("id");
            e.state = t.getInt("state");
            e.x = t.getInt("x");
            e.y = t.getInt("y");
            e.z = t.getInt("z");
            e.player = t.getUUID("player");
            e.name = t.getString("name");
            e.text = t.getString("text");
            e.dim = t.getString("dim");
            e.cat = CATS.contains(t.getString("cat")) ? t.getString("cat") : "etc";
            e.answer = t.getString("answer");
            e.answeredBy = t.getString("answeredBy");
            e.time = t.getLong("time");
            e.answeredAt = t.getLong("answeredAt");
            e.seen = t.getBoolean("seen");
            return e;
        }
    }

    public static final class Data extends SavedData {
        public final List<Entry> list = new ArrayList<>();
        int next = 1;

        public static Data load(CompoundTag t) {
            Data d = new Data();
            d.next = Math.max(1, t.getInt("next"));
            ListTag l = t.getList("list", Tag.TAG_COMPOUND);
            for (int i = 0; i < l.size(); i++) {
                try {
                    d.list.add(Entry.load(l.getCompound(i)));
                } catch (Exception ex) {
                    RtShop.LOGGER.warn("[rtshop] 민원 한 건을 읽지 못했습니다: {}", ex.toString());
                }
            }
            return d;
        }

        @Override
        public CompoundTag save(CompoundTag t) {
            t.putInt("next", next);
            ListTag l = new ListTag();
            for (Entry e : list) l.add(e.save());
            t.put("list", l);
            return t;
        }
    }

    public static Data data(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(Data::load, Data::new, "rtshop_petitions");
    }

    public static Entry find(MinecraftServer server, int id) {
        for (Entry e : data(server).list) if (e.id == id) return e;
        return null;
    }

    public static int openCount(MinecraftServer server) {
        int n = 0;
        for (Entry e : data(server).list) if (e.state == OPEN) n++;
        return n;
    }

    /** 글을 다듬는다: 앞뒤 공백을 떼고 줄바꿈·겹친 공백을 한 칸으로. */
    public static String clean(String s) {
        return s == null ? "" : s.replaceAll("\\s+", " ").trim();
    }

    // ------------------------------------------------------------------ 하는 일

    /** 민원을 접수한다. 번호(1 이상)를 돌려주고, 안 되면 ERR_* (0 보다 작다). */
    public static int file(ServerPlayer p, String raw) {
        return file(p, "etc", raw);
    }

    public static int file(ServerPlayer p, String cat, String raw) {
        String text = clean(raw);
        Config c = cfg();
        if (text.isEmpty()) return ERR_EMPTY;
        if (text.length() > c.maxLength) return ERR_LONG;
        Data d = data(p.server);
        int mine = 0;
        for (Entry e : d.list) if (e.state == OPEN && p.getUUID().equals(e.player)) mine++;
        if (mine >= c.maxOpen) return ERR_MANY;
        long now = System.currentTimeMillis();
        Long last = LAST.get(p.getUUID());
        if (last != null && now - last < c.cooldownSeconds * 1000L) return ERR_SOON;
        LAST.put(p.getUUID(), now);
        Entry e = new Entry();
        e.id = d.next++;
        e.player = p.getUUID();
        e.name = p.getGameProfile().getName();
        e.text = text;
        e.cat = CATS.contains(cat) ? cat : "etc";
        e.time = now;
        e.dim = p.level().dimension().location().toString();
        e.x = p.blockPosition().getX();
        e.y = p.blockPosition().getY();
        e.z = p.blockPosition().getZ();
        d.list.add(e);
        d.setDirty();
        if (c.notifyOps) {
            for (ServerPlayer op : p.server.getPlayerList().getPlayers()) {
                if (op == p || !op.hasPermissions(2)) continue;
                op.sendSystemMessage(Component.literal(StoryText.pick(op, "[민원] 새 민원 #" + e.id + " [" + catName(false, e.cat) + "] (" + e.name + "): ", "[Report] New report #" + e.id + " [" + catName(true, e.cat) + "] (" + e.name + "): ") + e.text)
                        .withStyle(ChatFormatting.GOLD).append(button(op, "창", "window", "/rtshop report admin", true)).append(button(op, "목록", "list", "/rtshop report all", true)));
            }
        }
        return e.id;
    }

    /** 운영자가 답한다 (상태: 답변함). 그 플레이어가 접속해 있으면 바로 알린다. */
    public static boolean answer(MinecraftServer server, int id, String by, String raw) {
        Entry e = find(server, id);
        String text = clean(raw);
        if (e == null || text.isEmpty()) return false;
        e.answer = text.length() > cfg().maxLength ? text.substring(0, cfg().maxLength) : text;
        e.answeredBy = by == null ? "" : by;
        e.answeredAt = System.currentTimeMillis();
        if (e.state == OPEN) e.state = ANSWERED;
        tell(server, e);
        data(server).setDirty();
        return true;
    }

    /** 종결한다 (답 없이도 된다). */
    public static boolean close(MinecraftServer server, int id) {
        Entry e = find(server, id);
        if (e == null || e.state == CLOSED) return false;
        e.state = CLOSED;
        tell(server, e);
        Data d = data(server);
        int closed = 0;
        for (Entry x : d.list) if (x.state == CLOSED) closed++;
        for (int i = 0; closed > cfg().keepClosed && i < d.list.size(); ) {
            if (d.list.get(i).state == CLOSED && d.list.get(i) != e) {
                d.list.remove(i);
                closed--;
            } else {
                i++;
            }
        }
        d.setDirty();
        return true;
    }

    /** 낸 사람이 스스로 거둔다 (아직 답이 없는 것만). */
    public static boolean cancel(ServerPlayer p, int id) {
        Entry e = find(p.server, id);
        if (e == null || !p.getUUID().equals(e.player) || e.state != OPEN) return false;
        data(p.server).list.remove(e);
        data(p.server).setDirty();
        return true;
    }

    public static boolean delete(MinecraftServer server, int id) {
        Entry e = find(server, id);
        if (e == null) return false;
        data(server).list.remove(e);
        data(server).setDirty();
        return true;
    }

    /** 답변·종결을 그 플레이어에게 알린다. 접속해 있지 않으면 다음 접속 때 (seen = false). */
    private static void tell(MinecraftServer server, Entry e) {
        ServerPlayer p = server.getPlayerList().getPlayer(e.player);
        if (p == null) {
            e.seen = false;
            return;
        }
        e.seen = true;
        p.sendSystemMessage(line(p, e, false));
    }

    public static void forTestReset(MinecraftServer server) {
        LAST.clear();
        Data d = data(server);
        d.list.clear();
        d.setDirty();
    }

    public static void forTestNoCooldown() {
        LAST.clear();
    }

    // ------------------------------------------------------------------ 보이는 글

    private static String stateName(boolean en, int state) {
        return state == OPEN ? (en ? "open" : "접수됨") : state == ANSWERED ? (en ? "answered" : "답변함") : (en ? "closed" : "종결");
    }

    private static MutableComponent button(ServerPlayer to, String ko, String en, String command, boolean run) {
        return Component.literal(" [" + StoryText.pick(to, ko, en) + "]").withStyle(s -> s.withColor(ChatFormatting.AQUA)
                .withClickEvent(new ClickEvent(run ? ClickEvent.Action.RUN_COMMAND : ClickEvent.Action.SUGGEST_COMMAND, command))
                .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Component.literal(command))));
    }

    /** 민원 한 건을 한두 줄로: "#3 [답변함] 11-26 17:51 이름 (자리): 글" + 답변. to 가 없으면(콘솔) 한국어, 단추 없음. */
    public static MutableComponent line(ServerPlayer to, Entry e, boolean forOp) {
        boolean en = to != null && StoryText.en(to);
        ChatFormatting color = e.state == OPEN ? ChatFormatting.YELLOW : e.state == ANSWERED ? ChatFormatting.GREEN : ChatFormatting.GRAY;
        String head = (en ? "[Report] #" : "[민원] #") + e.id + " [" + catName(en, e.cat) + "] [" + stateName(en, e.state) + "] " + WHEN.format(Instant.ofEpochMilli(e.time));
        if (forOp) head += " " + e.name + " (" + e.dim.replace("minecraft:", "") + " " + e.x + ", " + e.y + ", " + e.z + ")";
        MutableComponent out = Component.literal(head + ": ").withStyle(color).append(Component.literal(e.text).withStyle(ChatFormatting.WHITE));
        if (!e.answer.isEmpty()) {
            out.append(Component.literal("\n  └ " + (en ? "Answer" : "답변") + (e.answeredBy.isEmpty() ? "" : " (" + e.answeredBy + ")") + ": ").withStyle(ChatFormatting.GREEN))
                    .append(Component.literal(e.answer).withStyle(ChatFormatting.WHITE));
        }
        if (to != null && forOp) {
            if (e.state != CLOSED) {
                out.append(button(to, "답변", "answer", "/rtshop report answer " + e.id + " ", false));
                out.append(button(to, "종결", "close", "/rtshop report close " + e.id, true));
            }
            out.append(button(to, "이동", "go", "/rtshop report tp " + e.id, true));
        } else if (to != null && e.state == OPEN) {
            out.append(button(to, "거두기", "withdraw", "/rtshop report cancel " + e.id, false));
        }
        return out;
    }

    // ------------------------------------------------------------------ 창 (시청 서기 하루)

    /** 민원 창에 보낼 내용: 분류 목록, 한도, 내 민원(새 것이 위), 알림 한 줄. 운영자(크리에이티브·관전의 OP)에게는 모든 민원도 (3.71). */
    public static com.google.gson.JsonObject view(ServerPlayer p, String msg, boolean filed) {
        return view(p, msg, filed, -1);
    }

    /** tab: 창이 열 탭 (-1 = 그대로, 2 = 운영). */
    public static com.google.gson.JsonObject view(ServerPlayer p, String msg, boolean filed, int tab) {
        com.google.gson.JsonObject o = new com.google.gson.JsonObject();
        o.addProperty("max", cfg().maxLength);
        o.addProperty("maxOpen", cfg().maxOpen);
        if (tab >= 0) o.addProperty("tab", tab);
        boolean op = com.rtshop.util.Perm.op(p);
        o.addProperty("op", op);
        if (op) {
            com.google.gson.JsonArray all = new com.google.gson.JsonArray();
            List<Entry> list = data(p.server).list;
            for (int i = list.size() - 1; i >= 0 && all.size() < ADMIN_LIST_MAX; i--) {
                Entry e = list.get(i);
                com.google.gson.JsonObject j = new com.google.gson.JsonObject();
                j.addProperty("id", e.id);
                j.addProperty("cat", e.cat);
                j.addProperty("state", e.state);
                j.addProperty("when", WHEN.format(Instant.ofEpochMilli(e.time)));
                j.addProperty("name", e.name);
                j.addProperty("where", e.dim.replace("minecraft:", "") + " " + e.x + ", " + e.y + ", " + e.z);
                j.addProperty("text", e.text);
                j.addProperty("answer", e.answer);
                j.addProperty("by", e.answeredBy);
                all.add(j);
            }
            o.add("all", all);
            o.addProperty("waiting", openCount(p.server));
        }
        com.google.gson.JsonArray cats = new com.google.gson.JsonArray();
        for (String c : CATS) cats.add(c);
        o.add("cats", cats);
        com.google.gson.JsonArray mine = new com.google.gson.JsonArray();
        List<Entry> all = data(p.server).list;
        int open = 0;
        for (int i = all.size() - 1; i >= 0; i--) {
            Entry e = all.get(i);
            if (!p.getUUID().equals(e.player)) continue;
            if (e.state == OPEN) open++;
            com.google.gson.JsonObject j = new com.google.gson.JsonObject();
            j.addProperty("id", e.id);
            j.addProperty("cat", e.cat);
            j.addProperty("state", e.state);
            j.addProperty("when", WHEN.format(Instant.ofEpochMilli(e.time)));
            j.addProperty("text", e.text);
            j.addProperty("answer", e.answer);
            j.addProperty("by", e.answeredBy);
            mine.add(j);
        }
        o.add("mine", mine);
        o.addProperty("open", open);
        o.addProperty("msg", msg == null ? "" : msg);
        o.addProperty("filed", filed);
        return o;
    }

    public static void open(ServerPlayer p, String msg, boolean filed) {
        open(p, msg, filed, -1);
    }

    public static void open(ServerPlayer p, String msg, boolean filed, int tab) {
        com.rtshop.net.ShopNet.CHANNEL.send(net.minecraftforge.network.PacketDistributor.PLAYER.with(() -> p),
                new com.rtshop.net.StoryPacket(com.rtshop.net.StoryPacket.PETITIONS, view(p, msg, filed, tab).toString()));
    }

    /** 점검용: 마지막으로 운영자 창에서 한 일의 결과. */
    public static String lastAdminForTest = "";

    /** 실패 값을 그 사람의 말로. */
    public static String errorText(ServerPlayer p, int r) {
        if (r == ERR_EMPTY) return StoryText.pick(p, "내용이 비어 있습니다.", "The report is empty.");
        Config c = cfg();
        if (r == ERR_LONG) return StoryText.pick(p, "글이 너무 깁니다 (" + c.maxLength + "자까지).", "That is too long (up to " + c.maxLength + " characters).");
        if (r == ERR_MANY) return StoryText.pick(p, "처리를 기다리는 민원이 이미 " + c.maxOpen + "건 있습니다. 답을 받거나 거둔 뒤에 접수해 주세요.",
                "You already have " + c.maxOpen + " open reports. Wait for an answer or withdraw one first.");
        if (r == ERR_SOON) return StoryText.pick(p, "방금 접수했습니다. " + c.cooldownSeconds + "초 뒤에 다시 해 주세요.", "You just filed one. Try again in " + c.cooldownSeconds + " seconds.");
        return "";
    }

    /**
     * 창에서 온 일: 0 = 접수(arg = 분류 번호), 1 = 거두기(arg = 민원 번호), 2 = 다시 보기 — 서기 곁에서만.
     * 3.71 운영자(크리에이티브·관전의 OP)는 어디서나: 3 = 답변(arg = 번호, text = 답) · 4 = 종결 · 5 = 지우기 · 6 = 그 자리로 이동 · 7 = 운영 탭 다시 보기.
     */
    public static void fromScreen(ServerPlayer p, int action, int arg, String text) {
        if (action >= 3) {
            admin(p, action, arg, text);
            return;
        }
        if (!nearClerk(p)) {
            p.sendSystemMessage(Component.literal(StoryText.pick(p, "[민원] 시청 서기 하루 곁에서만 접수할 수 있습니다.", "[Report] Reports are filed at Haru the Town Clerk's desk.")).withStyle(ChatFormatting.YELLOW));
            return;
        }
        if (action == 0) {
            int r = file(p, arg >= 0 && arg < CATS.size() ? CATS.get(arg) : "etc", text);
            if (r > 0) open(p, StoryText.pick(p, "#" + r + " 접수했습니다. 답이 달리면 알려 드립니다.", "#" + r + " filed. You will be told when it is answered."), true);
            else open(p, errorText(p, r), false);
        } else if (action == 1) {
            boolean ok = cancel(p, arg);
            open(p, ok ? StoryText.pick(p, "#" + arg + " 을(를) 거뒀습니다.", "#" + arg + " withdrawn.")
                    : StoryText.pick(p, "거둘 수 없습니다: 이미 답이 달렸습니다.", "That cannot be withdrawn: it already has an answer."), false);
        } else {
            open(p, "", false);
        }
    }

    private static void admin(ServerPlayer p, int action, int arg, String text) {
        if (!com.rtshop.util.Perm.op(p)) {
            lastAdminForTest = "denied";
            p.sendSystemMessage(Component.translatable(p.hasPermissions(2) ? "rtshop.perm.survival_op" : "rtshop.petition.admin_only").withStyle(ChatFormatting.YELLOW));
            return;
        }
        String msg;
        boolean ok;
        switch (action) {
            case 3 -> {
                ok = answer(p.server, arg, p.getGameProfile().getName(), text);
                msg = ok ? StoryText.pick(p, "#" + arg + " 에 답했습니다. 끝났으면 [종결].", "Answered #" + arg + ". [Close] it when it is settled.")
                        : StoryText.pick(p, "답할 수 없습니다: 그 민원이 없거나 답이 비어 있습니다.", "Cannot answer: no such report, or the answer is empty.");
            }
            case 4 -> {
                ok = close(p.server, arg);
                msg = ok ? StoryText.pick(p, "#" + arg + " 을(를) 종결했습니다.", "#" + arg + " closed.") : StoryText.pick(p, "그 민원이 없거나 이미 종결했습니다.", "No such report, or it is already closed.");
            }
            case 5 -> {
                ok = delete(p.server, arg);
                msg = ok ? StoryText.pick(p, "#" + arg + " 을(를) 지웠습니다.", "#" + arg + " deleted.") : StoryText.pick(p, "그 번호의 민원이 없습니다.", "There is no report with that number.");
            }
            case 6 -> {
                Entry e = find(p.server, arg);
                ResourceLocation dim = e == null ? null : ResourceLocation.tryParse(e.dim);
                ServerLevel level = dim == null ? null : p.server.getLevel(ResourceKey.create(Registries.DIMENSION, dim));
                ok = level != null;
                if (ok) {
                    p.closeContainer();
                    p.teleportTo(level, e.x + 0.5, e.y, e.z + 0.5, p.getYRot(), p.getXRot());
                    lastAdminForTest = "tp " + arg;
                    return;   // 창은 닫힌다 (그 자리를 보러 간다)
                }
                msg = StoryText.pick(p, "그 민원이 접수된 자리를 찾을 수 없습니다.", "The place that report was filed at cannot be found.");
            }
            default -> {
                ok = true;
                msg = "";
            }
        }
        lastAdminForTest = action + " " + arg + " " + ok;
        open(p, msg, false, 2);
    }

    // ------------------------------------------------------------------ 접속할 때

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        try {
            onLogin$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("Petitions.onLogin", rtshop$t);
        }
    }

    private static void onLogin$safe(PlayerEvent.PlayerLoggedInEvent event) {
        try {
            if (!(event.getEntity() instanceof ServerPlayer p)) return;
            Data d = data(p.server);
            boolean dirty = false;
            for (Entry e : d.list) {
                if (!e.seen && p.getUUID().equals(e.player)) {
                    p.sendSystemMessage(line(p, e, false));
                    e.seen = true;
                    dirty = true;
                }
            }
            if (dirty) d.setDirty();
            int open = openCount(p.server);
            if (open > 0 && p.hasPermissions(2)) {
                p.sendSystemMessage(Component.literal(StoryText.pick(p, "[민원] 처리를 기다리는 민원이 " + open + "건 있습니다.", "[Report] " + open + " report(s) are waiting for an answer."))
                        .withStyle(ChatFormatting.GOLD).append(button(p, "창", "window", "/rtshop report admin", true)).append(button(p, "목록", "list", "/rtshop report all", true)));
            }
        } catch (Throwable t) {
            RtShop.LOGGER.warn("[rtshop] 민원 알림 실패: {}", t.toString());
        }
    }

    // ------------------------------------------------------------------ 명령

    private static void say(CommandContext<CommandSourceStack> ctx, String ko, String en) {
        ctx.getSource().sendSuccess(() -> Component.literal(StoryText.pick(ctx.getSource(), ko, en)), false);
    }

    private static int fail(CommandContext<CommandSourceStack> ctx, String ko, String en) {
        ctx.getSource().sendFailure(Component.literal(StoryText.pick(ctx.getSource(), ko, en)));
        return 0;
    }

    private static int help(CommandContext<CommandSourceStack> ctx) {
        say(ctx, "[민원] 운영자에게 글을 남깁니다 (버그 · 건의 · 신고 · 토지나 거래 문제 등).\n"
                        + "  접수: 시청 서기 하루에게 말을 걸어 [민원] 을 고릅니다 (" + cfg().maxLength + "자까지, 처리 전 민원은 " + cfg().maxOpen + "건까지, 접수한 자리가 함께 적힘)\n"
                        + "  /rtshop report list  : 내 민원과 답변 보기\n"
                        + "  /rtshop report cancel <번호>  : 아직 답이 없는 내 민원 거두기",
                "[Report] Leave a note for the operators (bugs, suggestions, player reports, land or trade trouble).\n"
                        + "  To file one: talk to Haru the Town Clerk and choose [Reports] (up to " + cfg().maxLength + " characters, " + cfg().maxOpen + " open at a time; where you stand is recorded)\n"
                        + "  /rtshop report list  : your reports and their answers\n"
                        + "  /rtshop report cancel <number>  : withdraw one of yours that has no answer yet");
        if (ctx.getSource().hasPermission(2)) {
            say(ctx, "  (운영자) /rtshop report admin (창) · all [done|bug|idea|player|land|etc] · answer <번호> <글> · close <번호> · delete <번호> · tp <번호> · reload",
                    "  (operators) /rtshop report admin (window) · all [done|bug|idea|player|land|etc] · answer <number> <text> · close <number> · delete <number> · tp <number> · reload");
        }
        return 1;
    }

    /** 3.61: 접수는 시청 서기의 창에서 한다. 명령으로는 길을 알려 주기만 한다 (서기 곁이면 창을 연다). */
    private static int write(CommandContext<CommandSourceStack> ctx) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer p = ctx.getSource().getPlayerOrException();
        if (nearClerk(p)) {
            open(p, "", false);
            return 1;
        }
        return fail(ctx, "민원은 시청 서기 하루에게 말을 걸어 [민원] 에서 접수합니다. (내 민원 보기: /rtshop report list)",
                "Reports are filed with Haru the Town Clerk: talk to him and choose [Reports]. (Your reports: /rtshop report list)");
    }

    private static int mine(CommandContext<CommandSourceStack> ctx) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer p = ctx.getSource().getPlayerOrException();
        int n = 0;
        for (Entry e : data(p.server).list) {
            if (!p.getUUID().equals(e.player)) continue;
            Entry shown = e;
            ctx.getSource().sendSuccess(() -> line(p, shown, false), false);
            n++;
        }
        if (n == 0) say(ctx, "[민원] 접수한 민원이 없습니다. 시청 서기 하루에게 말을 걸어 접수합니다.", "[Report] You have no reports. Talk to Haru the Town Clerk to file one.");
        return n;
    }

    private static int all(CommandContext<CommandSourceStack> ctx, boolean done) {
        return all(ctx, done, null);
    }

    private static int all(CommandContext<CommandSourceStack> ctx, boolean done, String cat) {
        ServerPlayer to = ctx.getSource().getEntity() instanceof ServerPlayer sp ? sp : null;
        int n = 0;
        for (Entry e : data(ctx.getSource().getServer()).list) {
            if ((e.state == CLOSED) != done || (cat != null && !cat.equals(e.cat))) continue;
            Entry shown = e;
            ctx.getSource().sendSuccess(() -> line(to, shown, true), false);
            n++;
        }
        if (n == 0) {
            say(ctx, done ? "[민원] 종결한 민원이 없습니다." : "[민원] 처리를 기다리는 민원이 없습니다. (종결한 것: /rtshop report all done)",
                    done ? "[Report] No closed reports." : "[Report] Nothing is waiting. (Closed ones: /rtshop report all done)");
        }
        return n;
    }

    private static int tp(CommandContext<CommandSourceStack> ctx) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer p = ctx.getSource().getPlayerOrException();
        Entry e = find(p.server, IntegerArgumentType.getInteger(ctx, "id"));
        if (e == null) return fail(ctx, "그 번호의 민원이 없습니다.", "There is no report with that number.");
        ResourceLocation dim = ResourceLocation.tryParse(e.dim);
        ServerLevel level = dim == null ? null : p.server.getLevel(ResourceKey.create(Registries.DIMENSION, dim));
        if (level == null) return fail(ctx, "그 민원이 접수된 차원을 찾을 수 없습니다: " + e.dim, "The dimension that report was filed in cannot be found: " + e.dim);
        p.teleportTo(level, e.x + 0.5, e.y, e.z + 0.5, p.getYRot(), p.getXRot());
        return 1;
    }

    @SubscribeEvent
    public static void onCommands(RegisterCommandsEvent event) {
        try {
            onCommands$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("Petitions.onCommands", rtshop$t);
        }
    }

    private static void onCommands$safe(RegisterCommandsEvent event) {
        LiteralArgumentBuilder<CommandSourceStack> report = Commands.literal("report")
                .executes(Petitions::help)
                .then(Commands.literal("write").executes(Petitions::write).then(Commands.argument("text", StringArgumentType.greedyString()).executes(Petitions::write)))
                .then(Commands.literal("open").executes(Petitions::write))
                .then(Commands.literal("list").executes(Petitions::mine))
                .then(Commands.literal("cancel").then(Commands.argument("id", IntegerArgumentType.integer(1)).executes(ctx -> {
                    ServerPlayer p = ctx.getSource().getPlayerOrException();
                    int id = IntegerArgumentType.getInteger(ctx, "id");
                    if (!cancel(p, id)) return fail(ctx, "거둘 수 없습니다: 내 민원이 아니거나 이미 답이 달렸습니다.", "That cannot be withdrawn: it is not yours, or it already has an answer.");
                    say(ctx, "[민원] #" + id + " 을(를) 거뒀습니다.", "[Report] #" + id + " withdrawn.");
                    return 1;
                })))
                .then(Commands.literal("all").requires(s -> s.hasPermission(2)).executes(ctx -> all(ctx, false))
                        .then(Commands.literal("done").executes(ctx -> all(ctx, true)))
                        .then(Commands.literal("bug").executes(ctx -> all(ctx, false, "bug")))
                        .then(Commands.literal("idea").executes(ctx -> all(ctx, false, "idea")))
                        .then(Commands.literal("player").executes(ctx -> all(ctx, false, "player")))
                        .then(Commands.literal("land").executes(ctx -> all(ctx, false, "land")))
                        .then(Commands.literal("etc").executes(ctx -> all(ctx, false, "etc"))))
                .then(Commands.literal("answer").requires(s -> s.hasPermission(2)).then(Commands.argument("id", IntegerArgumentType.integer(1))
                        .then(Commands.argument("text", StringArgumentType.greedyString()).executes(ctx -> {
                            int id = IntegerArgumentType.getInteger(ctx, "id");
                            if (!answer(ctx.getSource().getServer(), id, ctx.getSource().getTextName(), StringArgumentType.getString(ctx, "text")))
                                return fail(ctx, "그 번호의 민원이 없거나 답이 비어 있습니다.", "There is no report with that number, or the answer is empty.");
                            say(ctx, "[민원] #" + id + " 에 답했습니다. (끝났으면 /rtshop report close " + id + ")", "[Report] Answered #" + id + ". (When it is settled: /rtshop report close " + id + ")");
                            return 1;
                        }))))
                .then(Commands.literal("close").requires(s -> s.hasPermission(2)).then(Commands.argument("id", IntegerArgumentType.integer(1)).executes(ctx -> {
                    int id = IntegerArgumentType.getInteger(ctx, "id");
                    if (!close(ctx.getSource().getServer(), id)) return fail(ctx, "그 번호의 민원이 없거나 이미 종결했습니다.", "There is no report with that number, or it is already closed.");
                    say(ctx, "[민원] #" + id + " 을(를) 종결했습니다.", "[Report] #" + id + " closed.");
                    return 1;
                })))
                .then(Commands.literal("delete").requires(s -> s.hasPermission(2)).then(Commands.argument("id", IntegerArgumentType.integer(1)).executes(ctx -> {
                    int id = IntegerArgumentType.getInteger(ctx, "id");
                    if (!delete(ctx.getSource().getServer(), id)) return fail(ctx, "그 번호의 민원이 없습니다.", "There is no report with that number.");
                    say(ctx, "[민원] #" + id + " 을(를) 지웠습니다.", "[Report] #" + id + " deleted.");
                    return 1;
                })))
                .then(Commands.literal("tp").requires(s -> s.hasPermission(2)).then(Commands.argument("id", IntegerArgumentType.integer(1)).executes(Petitions::tp)))
                .then(Commands.literal("admin").requires(s -> s.hasPermission(2)).executes(ctx -> {
                    ServerPlayer p = ctx.getSource().getPlayerOrException();
                    open(p, "", false, 2);
                    return 1;
                }))
                .then(Commands.literal("reload").requires(s -> s.hasPermission(2)).executes(ctx -> {
                    reloadConfig();
                    Config c = cfg();
                    say(ctx, "[민원] 설정을 다시 읽었습니다: " + c.maxLength + "자 · " + c.maxOpen + "건 · " + c.cooldownSeconds + "초 · 종결 " + c.keepClosed + "건 보관 · 창구 " + c.clerkRange + "칸",
                            "[Report] Settings reloaded: " + c.maxLength + " chars · " + c.maxOpen + " open · " + c.cooldownSeconds + " s · keep " + c.keepClosed + " closed · desk " + c.clerkRange + " blocks");
                    return 1;
                }));
        event.getDispatcher().register(Commands.literal("rtshop").then(report));
    }
}
