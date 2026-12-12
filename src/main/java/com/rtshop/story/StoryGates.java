package com.rtshop.story;

import com.rtshop.quest.QuestManager;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;

/**
 * 장비 상인의 진열대를 이야기로 연다: 희귀(RARE) 장비는 1장, 서사(EPIC) 장비는 2장을 마쳐야 살 수 있다.
 * 그 장을 끝내는 퀘스트가 없는 서버(이야기 퀘스트를 지운 서버)에서는 막지 않는다.
 */
public final class StoryGates {
    private StoryGates() {
    }

    public static boolean enabled = true;
    /** 점검용: 가짜 플레이어에게도 적용한다. 평소의 자동 점검(상점 구매 등)은 가짜 플레이어로 돌기 때문에 꺼 둔다. */
    public static boolean applyToFakeForTest;

    static boolean gear(ItemStack s) {
        return s.isDamageableItem() || s.getItem() instanceof ArmorItem;
    }

    /** 막혀 있으면 "1장"/"2장", 아니면 null. */
    public static String lockedChapter(ServerPlayer p, ItemStack s) {
        if (!enabled || p.isCreative() || s.isEmpty()) return null;
        if (p instanceof net.minecraftforge.common.util.FakePlayer && !applyToFakeForTest) return null;
        // 3.84: 무기 뽑기 티켓은 1장을 마친 뒤에 산다 (무기 뽑기가 1장 뒤에 열리므로)
        if (com.rtshop.gacha.Gacha.weaponTicket(s) && com.rtshop.gacha.GachaConfig.get().weaponAfterChapter1 && !passed(p, "story_ch1_done", "story_1_41")) return "1장";
        // 4.0.0: 효과 화살 · 물약 화살은 그 단계부터 (EffectArrows.gates — 4.9.6: 장비와 같은 단계, 1장 중반 포함)
        String arrow = com.rtshop.arrow.EffectArrows.lockFor(p, s);
        if (arrow != null) return arrow;
        if (!gear(s)) return null;
        Rarity r = s.getRarity();
        // 3판: 1장이 위더·워든·엔더 드래곤까지 이어지므로 희귀는 '세 끝'을 떠날 때, 영웅은 1장을 마치면
        if (r == Rarity.EPIC && !passed(p, "story_ch1_done", "story_1_41")) return "1장";
        if (r == Rarity.RARE && !passed(p, "ch1_three_ends", "story_1_14")) return "1장 중반";
        return null;
    }

    /** 장 이름("1장" · "1장 중반")을 보는 사람의 언어로 (언어 파일의 rtshop.gate.*). 모르는 이름은 그대로. */
    public static net.minecraft.network.chat.Component chapterName(String lock) {
        if ("1장".equals(lock)) return net.minecraft.network.chat.Component.translatable("rtshop.gate.ch1");
        if ("1장 중반".equals(lock)) return net.minecraft.network.chat.Component.translatable("rtshop.gate.ch1_mid");
        if ("2장".equals(lock)) return net.minecraft.network.chat.Component.translatable("rtshop.gate.ch2");
        if ("3장".equals(lock)) return net.minecraft.network.chat.Component.translatable("rtshop.gate.ch3");
        return net.minecraft.network.chat.Component.literal(lock == null ? "" : lock);
    }

    /** 클라이언트에 잠금 상태를 알려 준다 (상점 진열대에 "1장 후" 표시). 접속·퀘스트 완료·다시 읽기 때. */
    public static void sync(ServerPlayer p) {
        if (p instanceof net.minecraftforge.common.util.FakePlayer || p.connection == null) return;
        com.google.gson.JsonObject o = new com.google.gson.JsonObject();
        String rare = enabled && !passed(p, "ch1_three_ends", "story_1_14") ? "1장 중반" : "";
        String epic = enabled && !passed(p, "story_ch1_done", "story_1_41") ? "1장" : "";
        o.addProperty("rare", rare);
        o.addProperty("epic", epic);
        o.addProperty("weaponGacha", com.rtshop.gacha.GachaConfig.get().weaponAfterChapter1 && !p.isCreative() && !chapter1Done(p) ? "1장" : "");
        // 4.0.0: 장으로 잠근 화살 (열쇠 → "1장" 같은 잠금 이름, 열렸으면 "")
        com.google.gson.JsonObject items = new com.google.gson.JsonObject();
        for (java.util.Map.Entry<String, String> g : com.rtshop.arrow.EffectArrows.gates().entrySet()) {
            boolean open = !enabled || p.isCreative() || com.rtshop.arrow.EffectArrows.open(p, g.getValue());
            items.addProperty(g.getKey(), open ? "" : g.getValue());
        }
        o.add("items", items);
        com.rtshop.net.ShopNet.CHANNEL.send(net.minecraftforge.network.PacketDistributor.PLAYER.with(() -> p),
                new com.rtshop.net.StoryPacket(com.rtshop.net.StoryPacket.GATE, o.toString()));
    }

    /** 3.99.2: 2장을 마쳤는가 (= 3장부터, 2장 마지막 퀘스트 story_2_26 이 없는 서버는 마친 것으로 본다). 무한 인챈트가 열리는 때. */
    public static boolean chapter2Done(ServerPlayer p) {
        return passed(p, "story_ch2_done", "story_2_26");
    }

    /** 4.0.0: n 장을 마쳤는가 (1 ~ 4, 그 장의 마지막 퀘스트가 없는 서버는 마친 것으로 본다). 0 이하는 언제나 참. */
    public static boolean chapterDone(ServerPlayer p, int n) {
        return switch (n) {
            case 1 -> passed(p, "story_ch1_done", "story_1_41");
            case 2 -> passed(p, "story_ch2_done", "story_2_26");
            case 3 -> passed(p, "story_ch3_done", "story_3_39");
            case 4 -> passed(p, "story_ch4_done", "story_4_29");
            default -> n <= 0;
        };
    }

    /** 4.9.6: 1장 중반 (세 끝을 떠날 때 — 희귀 장비가 열리는 때) 을 지났는가 (그 퀘스트가 없는 서버는 지난 것으로 본다). 1장을 마쳤으면 당연히 참. */
    public static boolean midChapter1Done(ServerPlayer p) {
        return passed(p, "ch1_three_ends", "story_1_14") || passed(p, "story_ch1_done", "story_1_41");
    }

    /** 1장을 마쳤는가 (1장 마지막 퀘스트가 없는 서버는 마친 것으로 본다). */
    public static boolean chapter1Done(ServerPlayer p) {
        return !enabled || passed(p, "story_ch1_done", "story_1_41");
    }

    static boolean passed(ServerPlayer p, String flag, String questId) {
        return !QuestManager.loaded().quests.containsKey(questId) || QuestManager.hasFlag(p, flag);
    }
}
