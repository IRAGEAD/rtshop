package com.rtshop.growth;

import com.rtshop.RtShop;
import com.rtshop.quest.QuestManager;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.items.ItemHandlerHelper;
import net.minecraftforge.registries.ForgeRegistries;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 4.3.1 전직 주문서 (사용자 12-09 낮 답 P 「1차 전직 때 — 이미 전직한 사람은 다음 접속 때」, 계획 plan_growth_1208.md 「그 직업에 맞는 RPG 시리즈 주문책 하나」):
 * 검사 → 로그 & 워리어의 로그 주문서 · 전사 → 같은 모드의 워리어 주문서 · 탱커 → 팔라딘 주문서 · 궁수 → 아처스의 주문서 · 마법사 → 위자드의 비전 주문서.
 * 그 모드의 아이템 가운데 이름에 spell_book 이 든 것을 찾아 (판마다 이름 꼴이 달라서) 직업의 낱말이 든 것을 고른다. 모드가 없으면 주지 않고, 표식도 남기지 않는다
 * (나중에 모드를 넣으면 다음 접속에 받음). 받은 표식 = 퀘스트 표식 {@code promo_book:<직업>} — 직업마다 한 번.
 */
@Mod.EventBusSubscriber(modid = RtShop.MODID)
public final class PromoBooks {
    private PromoBooks() {
    }

    /** 직업 → {모드, 고를 낱말}. */
    public static final Map<String, String[]> BOOKS = Map.of(
            "swordsman", new String[]{"rogues", "rogue"},
            "warrior", new String[]{"rogues", "warrior"},
            "tank", new String[]{"paladins", "paladin"},
            "archer", new String[]{"archers", "archer"},
            "mage", new String[]{"wizards", "arcane"});

    public static String flag(String job) {
        return "promo_book:" + job;
    }

    private static final Map<String, Item> FOUND = new HashMap<>();
    private static boolean scanned;
    /** 점검용: 모드가 없어도 이 아이템을 주문서로 (null = 쓰지 않음). */
    public static Item bookForTest;

    /** 그 직업의 주문서 (그 모드가 없으면 null). */
    @Nullable
    public static Item book(String job) {
        if (bookForTest != null) return bookForTest;
        if (!scanned) scan();
        return FOUND.get(job);
    }

    /** 그 직업의 주문서 ID (점검 · 안내용, 없으면 ""). */
    public static String bookId(String job) {
        Item it = book(job);
        ResourceLocation id = it == null ? null : ForgeRegistries.ITEMS.getKey(it);
        return id == null ? "" : id.toString();
    }

    /** 점검 · 안내용: 그 모드의 아이템 가운데 이름에 book 이 든 것 (주문서를 못 찾았을 때 무엇이 있는지 보려고). */
    public static List<String> candidates(String ns) {
        List<String> out = new ArrayList<>();
        for (ResourceLocation id : ForgeRegistries.ITEMS.getKeys()) {
            if (id.getNamespace().equals(ns) && id.getPath().contains("book")) out.add(id.toString());
        }
        out.sort(String::compareTo);
        return out;
    }

    private static synchronized void scan() {
        if (scanned) return;
        for (Map.Entry<String, String[]> e : BOOKS.entrySet()) {
            String ns = e.getValue()[0], word = e.getValue()[1];
            List<ResourceLocation> books = new ArrayList<>();
            for (ResourceLocation id : ForgeRegistries.ITEMS.getKeys()) {
                String path = id.getPath();
                if (id.getNamespace().equals(ns) && (path.contains("spell_book") || path.contains("spellbook"))) books.add(id);
            }
            books.sort((a, b) -> a.toString().compareTo(b.toString()));
            ResourceLocation pick = null;
            for (ResourceLocation id : books) {
                if (id.getPath().contains(word)) {
                    pick = id;
                    break;
                }
            }
            if (pick == null && !books.isEmpty() && !"rogues".equals(ns)) pick = books.get(0);   // 로그 & 워리어는 둘이라 낱말로만
            Item it = pick == null ? null : ForgeRegistries.ITEMS.getValue(pick);
            if (it != null) FOUND.put(e.getKey(), it);
        }
        scanned = true;
        RtShop.LOGGER.info("[rtshop] 전직 주문서: {}", FOUND.isEmpty() ? "(RPG 시리즈 모드 없음)" : FOUND.toString());
    }

    /** 1차 전직을 마쳤고 아직 그 직업의 주문서를 받지 않았으면 준다 (가방이 차면 발밑에). 준 것 또는 빈 것. */
    public static ItemStack give(ServerPlayer p, String job) {
        if (p == null || p instanceof FakePlayer && !Promotion.fakeForTest || !Promotion.combat(job)) return ItemStack.EMPTY;
        if (Promotion.stage(p, job) < 1 || QuestManager.hasFlag(p, flag(job))) return ItemStack.EMPTY;
        Item it = book(job);
        if (it == null) return ItemStack.EMPTY;
        ItemStack s = new ItemStack(it);
        ItemStack shown = s.copy();
        QuestManager.setFlag(p, flag(job), true);
        ItemHandlerHelper.giveItemToPlayer(p, s);
        com.rtshop.notice.Notice.send(p, Component.translatable("rtshop.promo.book", shown.getHoverName(), Promotion.title(p, job)).withStyle(ChatFormatting.LIGHT_PURPLE), false);
        return shown;
    }

    /** 이미 전직한 사람 (4.2.x 의 블레이드 등): 접속할 때 받지 않은 주문서를 준다. */
    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        try {
            onLogin$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("PromoBooks.onLogin", rtshop$t);
        }
    }

    private static void onLogin$safe(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p)) return;
        for (String job : Promotion.COMBAT) give(p, job);
    }
}
