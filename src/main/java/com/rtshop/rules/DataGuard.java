package com.rtshop.rules;

import com.google.gson.JsonParser;
import com.rtshop.RtShop;
import com.rtshop.story.StoryText;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.NbtIo;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerAboutToStartEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.loading.FMLPaths;

import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.stream.Stream;

/**
 * 3.94.6 (DG-2, 사용자 12-02 14:04 "모드팩의 그 어느 부분에서도 오류가 나오지 않도록"): RT Shop 의 기록 파일을 지킨다.
 *
 * 마인크래프트 1.20.1 은 월드의 data/*.dat 를 제자리에 바로 덮어쓴다. 쓰는 도중에 서버가 꺼지면(정전 · 강제 종료) 파일이 잘리고,
 * 다음에 켤 때 게임은 "Error loading saved data" 한 줄만 남기고 **빈 기록으로 새로 시작한다** — 소지금 · 토지 · 퀘스트 진행이 통째로 사라진다.
 *
 * ① 서버가 월드를 읽기 전(ServerAboutToStart)에 &lt;월드&gt;/data/rtshop_*.dat 를 하나씩 읽어 본다.
 *    읽히지 않으면 깨진 파일을 data/rtshop_backup/ 으로 치우고 가장 새 백업을 제자리에 되돌린다.
 * ② 읽히는 파일은 30분마다(그리고 서버가 꺼진 뒤) data/rtshop_backup/&lt;이름&gt;.1 ~ 3.dat 로 돌려 가며 베껴 둔다. 날마다 첫 사본은 따로 5일치.
 * ③ 서버가 켜지면 config/rtshop 의 *.json 을 문법만 읽어 본다. 읽히지 않는 파일은 RT Shop 이 기본값으로 대신 쓰고 있으므로 운영자에게 알린다.
 * 알릴 것은 운영자가 들어올 때 노란 글로, 그리고 /rtshop errors 에 나온다.
 */
@Mod.EventBusSubscriber(modid = RtShop.MODID)
public final class DataGuard {
    private DataGuard() {
    }

    public static final String BACKUP = "rtshop_backup";
    public static final int KEEP = 3;
    public static final int KEEP_DAYS = 5;
    private static final long EVERY_MS = 30L * 60_000L;
    /** 운영자에게 알릴 줄 {한국어, 영어}: 되돌린 기록 파일. 서버가 켜져 있는 동안 남는다. */
    private static final List<String[]> NOTES = new CopyOnWriteArrayList<>();
    /** 문법이 깨진 설정 파일 (config/rtshop 기준 경로). 고친 뒤 다시 보면 빠진다. */
    private static final List<String> BAD_CONFIG = new CopyOnWriteArrayList<>();
    private static volatile long nextAt;

    /** 압축된 NBT 로 읽히는가 (빈 파일 · 잘린 파일은 아니다). */
    public static boolean readable(Path f) {
        try {
            return Files.size(f) > 0 && NbtIo.readCompressed(f.toFile()) != null;
        } catch (Throwable t) {
            return false;
        }
    }

    private static String base(Path f) {
        String n = f.getFileName().toString();
        return n.endsWith(".dat") ? n.substring(0, n.length() - 4) : n;
    }

    /** 가장 새 것부터: 이름.1.dat … 이름.N.dat, 그다음 날짜 사본(새 날짜부터). 읽히는 첫 파일. */
    public static Path newestGood(Path bdir, String name) {
        List<Path> order = new ArrayList<>();
        for (int i = 1; i <= KEEP; i++) order.add(bdir.resolve(name + "." + i + ".dat"));
        order.addAll(days(bdir, name));
        for (Path p : order) {
            if (Files.isRegularFile(p) && readable(p)) return p;
        }
        return null;
    }

    /** 날짜 사본, 새 날짜부터. */
    private static List<Path> days(Path bdir, String name) {
        List<Path> out = new ArrayList<>();
        if (!Files.isDirectory(bdir)) return out;
        try (DirectoryStream<Path> ds = Files.newDirectoryStream(bdir, name + ".day-*.dat")) {
            for (Path p : ds) out.add(p);
        } catch (Throwable ignored) {
        }
        out.sort(Collections.reverseOrder());
        return out;
    }

    /** 읽히는 파일 하나를 백업에 돌려 넣는다. 앞의 사본과 크기 · 고친 때가 같으면 아무것도 하지 않는다. 돌려 넣었으면 true. */
    public static boolean rotate(Path f, Path bdir, LocalDate today) {
        try {
            String name = base(f);
            Path b1 = bdir.resolve(name + ".1.dat");
            if (Files.isRegularFile(b1) && Files.size(b1) == Files.size(f)
                    && Files.getLastModifiedTime(b1).toMillis() / 1000 == Files.getLastModifiedTime(f).toMillis() / 1000) {
                return false;
            }
            if (!readable(f)) return false;
            Files.createDirectories(bdir);
            for (int i = KEEP - 1; i >= 1; i--) {
                Path from = bdir.resolve(name + "." + i + ".dat");
                if (Files.isRegularFile(from)) Files.move(from, bdir.resolve(name + "." + (i + 1) + ".dat"), StandardCopyOption.REPLACE_EXISTING);
            }
            Files.copy(f, b1, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.COPY_ATTRIBUTES);
            Path day = bdir.resolve(name + ".day-" + today.format(DateTimeFormatter.BASIC_ISO_DATE) + ".dat");
            if (!Files.exists(day)) {
                Files.copy(f, day, StandardCopyOption.COPY_ATTRIBUTES);
                List<Path> ds = days(bdir, name);
                for (int i = KEEP_DAYS; i < ds.size(); i++) Files.deleteIfExists(ds.get(i));
            }
            return true;
        } catch (Throwable t) {
            RtShop.LOGGER.warn("[rtshop] 기록 파일 {} 의 백업을 만들지 못했습니다: {}", f.getFileName(), t.toString());
            return false;
        }
    }

    /**
     * data 폴더의 rtshop_*.dat 를 살핀다. restore = 서버가 월드를 읽기 전인가 (그때만 깨진 파일을 백업으로 되돌린다).
     * 돌려준 것: 사람에게 알릴 줄 {한국어, 영어}.
     */
    public static List<String[]> sweep(Path dataDir, boolean restore, LocalDateTime now) {
        List<String[]> out = new ArrayList<>();
        if (!Files.isDirectory(dataDir)) return out;
        Path bdir = dataDir.resolve(BACKUP);
        String stamp = now.format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss"));
        List<Path> files = new ArrayList<>();
        try (DirectoryStream<Path> ds = Files.newDirectoryStream(dataDir, "rtshop_*.dat")) {
            for (Path f : ds) {
                if (Files.isRegularFile(f)) files.add(f);
            }
        } catch (Throwable t) {
            RtShop.LOGGER.warn("[rtshop] 기록 폴더를 살피지 못했습니다: {}", t.toString());
            return out;
        }
        Collections.sort(files);
        if (restore) archiveStale(dataDir, bdir, files, stamp);
        for (Path f : files) {
            String name = base(f);
            try {
                if (readable(f)) {
                    rotate(f, bdir, now.toLocalDate());
                    continue;
                }
                if (!restore) continue;   // 켜져 있는 동안에는 메모리의 기록이 멀쩡하고 다음 저장이 파일을 다시 쓴다
                Path good = newestGood(bdir, name);
                Files.createDirectories(bdir);
                Path aside = bdir.resolve(name + ".broken-" + stamp + ".dat");
                Files.move(f, aside, StandardCopyOption.REPLACE_EXISTING);
                if (good != null) {
                    long mins = Math.max(0, (System.currentTimeMillis() - Files.getLastModifiedTime(good).toMillis()) / 60_000L);
                    Files.copy(good, f, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.COPY_ATTRIBUTES);
                    String age = mins < 120 ? mins + "분" : mins < 2880 ? (mins / 60) + "시간" : (mins / 1440) + "일";
                    String ageEn = mins < 120 ? mins + " minutes" : mins < 2880 ? (mins / 60) + " hours" : (mins / 1440) + " days";
                    out.add(new String[]{
                            "기록 파일 " + name + ".dat 이 깨져 있어 " + age + " 전의 백업으로 되돌렸습니다 (깨진 파일: data/" + BACKUP + "/" + aside.getFileName() + ").",
                            "The record file " + name + ".dat was damaged and has been restored from a backup made " + ageEn + " ago (the damaged file: data/" + BACKUP + "/" + aside.getFileName() + ")."});
                } else {
                    out.add(new String[]{
                            "기록 파일 " + name + ".dat 이 깨져 있는데 백업이 없습니다 — 그 기록은 빈 채로 새로 시작합니다 (깨진 파일: data/" + BACKUP + "/" + aside.getFileName() + ").",
                            "The record file " + name + ".dat was damaged and there is no backup — that record starts empty (the damaged file: data/" + BACKUP + "/" + aside.getFileName() + ")."});
                }
            } catch (Throwable t) {
                RtShop.LOGGER.warn("[rtshop] 기록 파일 {} 을(를) 살피지 못했습니다: {}", name, t.toString());
            }
        }
        return out;
    }

    /** 제자리의 파일이 없는 이름의 백업은 옛것이다 (운영자가 지웠거나 플레이어 초기화로 옮겼다) → old-시각 폴더로 치운다. 다시 살아나지 않게. */
    private static void archiveStale(Path dataDir, Path bdir, List<Path> live, String stamp) {
        if (!Files.isDirectory(bdir)) return;
        List<String> names = new ArrayList<>();
        for (Path f : live) names.add(base(f));
        try (DirectoryStream<Path> ds = Files.newDirectoryStream(bdir, "rtshop_*.dat")) {
            for (Path b : ds) {
                String n = b.getFileName().toString();
                int dot = n.indexOf('.');
                if (dot <= 0 || names.contains(n.substring(0, dot)) || n.contains(".broken-")) continue;
                Path old = bdir.resolve("old-" + stamp);
                Files.createDirectories(old);
                Files.move(b, old.resolve(n), StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (Throwable t) {
            RtShop.LOGGER.warn("[rtshop] 옛 백업을 치우지 못했습니다: {}", t.toString());
        }
    }

    /** config/rtshop 아래의 *.json 가운데 문법이 깨진 것 (export · generated 는 RT Shop 이 만드는 것이라 보지 않는다). cfg 기준 경로. */
    public static List<String> brokenConfigs(Path cfg) {
        List<String> out = new ArrayList<>();
        if (!Files.isDirectory(cfg)) return out;
        try (Stream<Path> st = Files.walk(cfg, 3)) {
            for (Path p : (Iterable<Path>) st::iterator) {
                String rel = cfg.relativize(p).toString().replace('\\', '/');
                if (!rel.endsWith(".json") || rel.startsWith("export/") || rel.startsWith("generated/") || !Files.isRegularFile(p)) continue;
                if (!parses(p)) out.add(rel);
            }
        } catch (Throwable t) {
            RtShop.LOGGER.warn("[rtshop] 설정 폴더를 살피지 못했습니다: {}", t.toString());
        }
        Collections.sort(out);
        return out;
    }

    private static boolean parses(Path p) {
        try {
            String s = Files.readString(p, StandardCharsets.UTF_8);
            if (s.isBlank()) return false;
            return !JsonParser.parseString(s).isJsonNull();
        } catch (Throwable t) {
            return false;
        }
    }

    private static Path cfgDir() {
        return FMLPaths.CONFIGDIR.get().resolve("rtshop");
    }

    /** 운영자에게 보일 줄 (되돌린 기록 + 깨진 설정). 깨진 설정은 그때 다시 읽어 보고, 고쳐졌으면 뺀다. */
    public static List<String[]> notes() {
        List<String[]> out = new ArrayList<>(NOTES);
        for (String rel : new ArrayList<>(BAD_CONFIG)) {
            if (parses(cfgDir().resolve(rel))) {
                BAD_CONFIG.remove(rel);
                continue;
            }
            out.add(new String[]{
                    "설정 파일 config/rtshop/" + rel + " 의 문법이 깨져 읽지 못했습니다 — 그 설정은 기본값으로 돌고 있습니다. 쉼표 · 괄호 · 따옴표를 고친 뒤 /rtshop reload (또는 서버를 다시 켜기).",
                    "The settings file config/rtshop/" + rel + " has broken JSON and could not be read — that setting is running on defaults. Fix the commas, brackets and quotes, then /rtshop reload (or restart)."});
        }
        return out;
    }

    /** /rtshop errors 가 다시 살펴볼 때. */
    public static void recheckConfigs() {
        BAD_CONFIG.clear();
        BAD_CONFIG.addAll(brokenConfigs(cfgDir()));
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onAboutToStart(ServerAboutToStartEvent event) {
        try {
            onAboutToStart$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("DataGuard.onAboutToStart", rtshop$t);
        }
    }

    private static void onAboutToStart$safe(ServerAboutToStartEvent event) {
        try {
            NOTES.clear();
            Path data = event.getServer().getWorldPath(LevelResource.ROOT).resolve("data");
            List<String[]> r = sweep(data, true, LocalDateTime.now());
            NOTES.addAll(r);
            for (String[] w : r) RtShop.LOGGER.error("[rtshop] {}", w[0]);
            nextAt = System.currentTimeMillis() + EVERY_MS;
        } catch (Throwable t) {
            RtShop.LOGGER.warn("[rtshop] 기록 파일을 살피지 못했습니다: {}", t.toString());
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onStarted(ServerStartedEvent event) {
        try {
            onStarted$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("DataGuard.onStarted", rtshop$t);
        }
    }

    private static void onStarted$safe(ServerStartedEvent event) {
        try {
            recheckConfigs();
            for (String rel : BAD_CONFIG) RtShop.LOGGER.error("[rtshop] 설정 파일 config/rtshop/{} 의 문법이 깨져 읽지 못했습니다 — 기본값으로 돕니다", rel);
        } catch (Throwable t) {
            RtShop.LOGGER.warn("[rtshop] 설정 파일을 살피지 못했습니다: {}", t.toString());
        }
    }

    @SubscribeEvent
    public static void onTick(TickEvent.ServerTickEvent event) {
        try {
            onTick$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("DataGuard.onTick", rtshop$t);
        }
    }

    private static void onTick$safe(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || System.currentTimeMillis() < nextAt) return;
        nextAt = System.currentTimeMillis() + EVERY_MS;
        try {
            sweep(event.getServer().getWorldPath(LevelResource.ROOT).resolve("data"), false, LocalDateTime.now());
        } catch (Throwable t) {
            RtShop.LOGGER.warn("[rtshop] 기록 파일의 백업을 만들지 못했습니다: {}", t.toString());
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onStopped(ServerStoppedEvent event) {
        try {
            onStopped$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("DataGuard.onStopped", rtshop$t);
        }
    }

    private static void onStopped$safe(ServerStoppedEvent event) {
        try {
            sweep(event.getServer().getWorldPath(LevelResource.ROOT).resolve("data"), false, LocalDateTime.now());
        } catch (Throwable t) {
            RtShop.LOGGER.warn("[rtshop] 기록 파일의 백업을 만들지 못했습니다: {}", t.toString());
        }
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        try {
            onLogin$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("DataGuard.onLogin", rtshop$t);
        }
    }

    private static void onLogin$safe(PlayerEvent.PlayerLoggedInEvent event) {
        try {
            if (!(event.getEntity() instanceof ServerPlayer p) || !p.hasPermissions(2)) return;
            for (String[] w : notes()) {
                p.sendSystemMessage(Component.literal("[RT Shop] ⚠ " + w[StoryText.en(p) ? 1 : 0]).withStyle(ChatFormatting.YELLOW));
            }
        } catch (Throwable t) {
            RtShop.LOGGER.warn("[rtshop] 기록 · 설정 알림을 보내지 못했습니다: {}", t.toString());
        }
    }

    /** 점검용. */
    public static void clearForTest() {
        NOTES.clear();
        BAD_CONFIG.clear();
    }
}
