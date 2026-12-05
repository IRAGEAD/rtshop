package com.rtshop.test;

import com.rtshop.item.ModItems;
import com.rtshop.story.Codex;
import com.rtshop.story.Guide;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.util.FakePlayer;

import java.util.UUID;

/**
 * 3.94.17 자체 점검:
 * SN-1 (사용자 12-05 16:29 "첫 1회 이후에도 게임에 참가할 때 마다 조사 수첩이 새로 인벤토리에 지급되는 오류를 수정해줘"):
 * 받은 기록을 몸(ForgeData) 대신 세계 장부(rtshop_codex)에 — 죽거나 엔드에서 나와 몸의 표시가 지워져도 다시 주지 않는다.
 */
final class Test39417 {
    private Test39417() {
    }

    static void run(MinecraftServer server, ServerLevel level, FakePlayer a) {
        SelfTest.section("3.94.17 (12-05 16:29 SN-1: the field notebook is given once, not on every join)");
        Test389.step("notebook once", () -> once(a));
        Test389.step("notebook ledger", Test39417::ledger);
    }

    private static void clearBooks(FakePlayer a) {
        for (int i = 0; i < a.getInventory().getContainerSize(); i++) {
            if (a.getInventory().getItem(i).is(ModItems.SURVEY_NOTEBOOK.get())) a.getInventory().setItem(i, ItemStack.EMPTY);
        }
    }

    private static void once(FakePlayer a) {
        ItemStack book = new ItemStack(ModItems.SURVEY_NOTEBOOK.get());
        clearBooks(a);
        Guide.forgetNotebookForTest(a);
        boolean first = Guide.giveNotebook(a) && a.getInventory().contains(book);
        // 수첩을 상자에 넣어 두고 (가방에 없음), 죽어서 되살아나거나 엔드에서 나오면 몸의 표시(ForgeData)는 새 몸으로 옮겨지지 않는다
        clearBooks(a);
        a.getPersistentData().remove(Guide.NOTEBOOK_TAG);
        boolean again = Guide.giveNotebook(a);
        boolean none = !a.getInventory().contains(book);
        boolean third = Guide.giveNotebook(a);
        SelfTest.check("3.94.17 SN-1 the field notebook is given on the first join only — after a death (the mark on the body is gone) and with the notebook "
                        + "left in a chest, joining again gives no new one",
                first && !again && none && !third, first + " " + again + " " + none + " " + third);
        clearBooks(a);
    }

    private static void ledger() {
        UUID old = UUID.randomUUID(), fresh = UUID.randomUUID(), told = UUID.randomUUID();
        CompoundTag t = new CompoundTag();
        ListTag ps = new ListTag();
        CompoundTag c1 = new CompoundTag();
        c1.putUUID("id", old);
        c1.putBoolean("guide", true);   // 3.94.16 이전 저장: 안내서를 받은 사람 = 3.75 부터 들어올 때 수첩도 받았다
        ps.add(c1);
        CompoundTag c2 = new CompoundTag();
        c2.putUUID("id", fresh);
        c2.putBoolean("guide", false);
        ps.add(c2);
        CompoundTag c3 = new CompoundTag();
        c3.putUUID("id", told);
        c3.putBoolean("guide", true);
        c3.putBoolean("notebook", false);
        ps.add(c3);
        t.put("players", ps);
        Codex.Data d = Codex.Data.load(t);
        boolean migrated = d.of(old).notebookGiven && !d.of(fresh).notebookGiven && !d.of(told).notebookGiven;
        Codex.Data e = new Codex.Data();
        e.of(fresh).notebookGiven = true;
        boolean kept = Codex.Data.load(e.save(new CompoundTag())).of(fresh).notebookGiven;
        SelfTest.check("3.94.17 SN-1 the ledger keeps who got the notebook across saves, and players from older saves who got the guidebook count as having it "
                        + "(so nobody gets one more on the first join after the update)",
                migrated && kept, migrated + " " + kept);
    }
}
