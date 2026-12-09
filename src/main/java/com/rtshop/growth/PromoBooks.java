package com.rtshop.growth;

import com.rtshop.RtShop;
import com.rtshop.quest.QuestManager;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Registry;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.items.ItemHandlerHelper;
import net.minecraftforge.registries.ForgeRegistries;

import java.lang.reflect.Method;
import java.util.Map;

/**
 * 4.3.1 전직 주문서 (사용자 12-09 낮 답 P 「1차 전직 때 — 이미 전직한 사람은 다음 접속 때」, 계획 plan_growth_1208.md 「그 직업에 맞는 RPG 시리즈 주문책 하나」):
 * 검사 → 로그 & 워리어의 「로그 안내서」 · 전사 → 「워리어 법전」 · 탱커 → 팔라딘의 「팔라딘 기도서」 · 궁수 → 아처스의 「궁술 교본」 · 마법사 → 위자드의 비전 주문서.
 * RPG 시리즈 3.x (Spell Engine 1.10) 의 주문서는 아이템 하나 (spell_engine:spell_book) 에 주문 묶음을 NBT 로 매긴 것이라 — 주문 묶음 태그
 * (예: archers:spell_book/archer) 로 UniversalSpellBookItem.applyFromTag 를 불러 만든다 (주문 묶음 판의 「만들기」와 같음, 반사로).
 * 그 모드가 없으면 주지 않고 표식도 남기지 않는다 (나중에 모드를 넣으면 다음 접속에 받음). 받은 표식 = 퀘스트 표식 {@code promo_book:<직업>} — 직업마다 한 번.
 */
@Mod.EventBusSubscriber(modid = RtShop.MODID)
public final class PromoBooks {
    private PromoBooks() {
    }

    /** 직업 → {모드, 주문 묶음 (spell 태그)}. */
    public static final Map<String, String[]> BOOKS = Map.of(
            "swordsman", new String[]{"rogues", "rogues:spell_book/rogue"},
            "warrior", new String[]{"rogues", "rogues:spell_book/warrior"},
            "tank", new String[]{"paladins", "paladins:spell_book/paladin"},
            "archer", new String[]{"archers", "archers:spell_book/archer"},
            "mage", new String[]{"wizards", "wizards:spell_book/arcane"});
    public static final ResourceLocation BOOK_ITEM = new ResourceLocation("spell_engine", "spell_book");

    public static String flag(String job) {
        return "promo_book:" + job;
    }

    /** 점검용: 모드가 없어도 이 아이템을 주문서로 (null = 쓰지 않음). */
    public static Item bookForTest;
    private static boolean warned;

    /** 그 직업의 주문서 하나를 만든다 (그 모드 · Spell Engine 이 없으면 빈 것). */
    public static ItemStack make(String job) {
        if (bookForTest != null) return new ItemStack(bookForTest);
        String[] b = BOOKS.get(job);
        if (b == null || !ModList.get().isLoaded(b[0]) || !ModList.get().isLoaded("spell_engine")) return ItemStack.EMPTY;
        Item book = ForgeRegistries.ITEMS.getValue(BOOK_ITEM);
        if (book == null || book == Items.AIR) return ItemStack.EMPTY;
        ItemStack s = new ItemStack(book);
        try {
            Class<?> c = Class.forName("net.spell_engine.item.UniversalSpellBookItem");
            Method m = c.getMethod("applyFromTag", ItemStack.class, TagKey.class);
            ResourceKey<Registry<Object>> spells = ResourceKey.createRegistryKey(new ResourceLocation("minecraft", "spell"));
            Object ok = m.invoke(null, s, TagKey.create(spells, new ResourceLocation(b[1])));
            return Boolean.TRUE.equals(ok) ? s : ItemStack.EMPTY;
        } catch (Throwable t) {
            if (!warned) {
                warned = true;
                RtShop.LOGGER.warn("[rtshop] 전직 주문서를 만들지 못했습니다 (Spell Engine 판이 다름?): {}", t.toString());
            }
            return ItemStack.EMPTY;
        }
    }

    /** 그 직업의 주문 묶음 ID (만들 수 있을 때만, 아니면 ""). */
    public static String bookId(String job) {
        if (make(job).isEmpty()) return "";
        String[] b = BOOKS.get(job);
        return b == null ? "" : b[1];
    }

    /** 알림에 쓰는 주문서 이름 (그 모드의 이름 — 「궁술 교본」 등). */
    private static Component name(String job, ItemStack s) {
        String[] b = BOOKS.get(job);
        if (bookForTest != null || b == null) return s.getHoverName();
        ResourceLocation pool = new ResourceLocation(b[1]);
        return Component.translatable("item." + pool.getNamespace() + "." + pool.getPath());
    }

    /** 1차 전직을 마쳤고 아직 그 직업의 주문서를 받지 않았으면 준다 (가방이 차면 발밑에). 준 것 또는 빈 것. */
    public static ItemStack give(ServerPlayer p, String job) {
        if (p == null || p instanceof FakePlayer && !Promotion.fakeForTest || !Promotion.combat(job)) return ItemStack.EMPTY;
        if (Promotion.stage(p, job) < 1 || QuestManager.hasFlag(p, flag(job))) return ItemStack.EMPTY;
        ItemStack s = make(job);
        if (s.isEmpty()) return ItemStack.EMPTY;
        ItemStack shown = s.copy();
        QuestManager.setFlag(p, flag(job), true);
        ItemHandlerHelper.giveItemToPlayer(p, s);
        com.rtshop.notice.Notice.send(p, Component.translatable("rtshop.promo.book", name(job, shown), Promotion.title(p, job)).withStyle(ChatFormatting.LIGHT_PURPLE), false);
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
