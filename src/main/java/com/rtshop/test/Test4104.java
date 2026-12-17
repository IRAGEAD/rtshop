package com.rtshop.test;

import com.rtshop.rank.Ranks;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * 4.10.4 자체 점검 (서버) — 사용자 12-17 19:47 「랭킹 보상이 랭킹에 들지 못한 사람에게도 지급되고, 두번씩 지급되는 문제가 생겼어.」
 * 서버의 rtshop_ranks.dat: 11-28 뒤로 접속하지 않은 D0UTS 가 「보유 Gold」 3위로 두 주 연속 10,000 G 를 받아 둠 (gold:3:10000 × 2).
 * 보유 Gold 는 주마다 비우는 기록이 아니라 마지막으로 본 값이라, 오래 들어오지 않은 사람도 매주 순위에 남았다 → 이번 주에 들어온 사람만 넣는다.
 */
final class Test4104 {
    private Test4104() {
    }

    static void run(MinecraftServer server) {
        SelfTest.section("4.10.4 (12-17: the held-Gold weekly ranking only counts players who joined that week, so an absent player is not paid week after week)");
        Test389.step("4.10.4 held gold needs a visit this week", () -> heldGold(server));
        Test389.step("4.10.4 removing the absent player's rewards", () -> forfeit(server));
    }

    private static UUID id(String s) {
        return UUID.nameUUIDFromBytes(("t4104_" + s).getBytes(StandardCharsets.UTF_8));
    }

    private static Ranks.Rec rec(String name, long gold, boolean active) {
        Ranks.Rec r = new Ranks.Rec();
        r.name = name;
        r.goldSeen = gold;
        r.goldActive = active;
        return r;
    }

    private static void heldGold(MinecraftServer server) {
        if (!Ranks.on(Ranks.GOLD)) {
            SelfTest.check("4.10.4 the held-Gold category is on in the test pack", false, "off");
            return;
        }
        Ranks.Data d = Ranks.data(server);
        UUID gone = id("gone"), a = id("a"), b = id("b"), c = id("c");
        Ranks.Rec rg = rec("t4104_gone", 4_000_000_000_000L, false);   // 가장 많지만 이번 주에 들어오지 않음 (D0UTS 처럼)
        Ranks.Rec ra = rec("t4104_a", 3_000_000_000_000L, true);
        Ranks.Rec rb = rec("t4104_b", 2_000_000_000_000L, true);
        Ranks.Rec rc = rec("t4104_c", 1_000_000_000_000L, true);
        d.recs.put(gone, rg);
        d.recs.put(a, ra);
        d.recs.put(b, rb);
        d.recs.put(c, rc);
        try {
            List<Ranks.Row> before = Ranks.ranking(server, Ranks.GOLD);
            boolean shown = before.stream().noneMatch(r -> r.id().equals(gone)) && !before.isEmpty() && before.get(0).id().equals(a);
            // 저장: 이번 주에 들어온 표시가 파일에 남는다
            CompoundTag t = d.save(new CompoundTag());
            boolean saved = false, savedGone = false;
            ListTag ps = t.getList("players", Tag.TAG_COMPOUND);
            for (int i = 0; i < ps.size(); i++) {
                CompoundTag pc = ps.getCompound(i);
                if (pc.getUUID("id").equals(a)) saved = pc.getBoolean("gact");
                if (pc.getUUID("id").equals(gone)) savedGone = pc.getBoolean("gact");
            }
            Ranks.settle(server);
            List<Ranks.Row> last = d.last.getOrDefault(Ranks.GOLD, List.of());
            boolean goneUnpaid = rg.pendingNotes.stream().noneMatch(n -> n.startsWith(Ranks.GOLD + ":")) && last.stream().noneMatch(r -> r.id().equals(gone));
            boolean aPaid = ra.pendingNotes.stream().anyMatch(n -> n.startsWith(Ranks.GOLD + ":1:")) && !last.isEmpty() && last.get(0).id().equals(a);
            boolean bPaid = rb.pendingNotes.stream().anyMatch(n -> n.startsWith(Ranks.GOLD + ":2:"));
            // 마감 뒤: 아무도 다시 들어오지 않았으면 다음 주 보유 Gold 순위는 비어 있다 (지난주에 받은 사람도 또 받지 않음)
            boolean reset = !ra.goldActive && !rb.goldActive && !rc.goldActive && Ranks.ranking(server, Ranks.GOLD).stream().noneMatch(r -> r.id().equals(a) || r.id().equals(b) || r.id().equals(c));
            long paidA = ra.pendingGold;
            Ranks.settle(server);   // 바로 한 번 더 마감해도 (들어온 사람 없음) 같은 사람에게 두 번 나가지 않는다
            boolean once = ra.pendingGold == paidA && rg.pendingGold == 0;
            List<String> notes = new ArrayList<>(ra.pendingNotes);
            SelfTest.check("4.10.4 the held-Gold weekly ranking and its reward leave out a player who did not join that week, pay the ones who did, and do not pay again at the next settle",
                    shown && saved && !savedGone && goneUnpaid && aPaid && bPaid && reset && once,
                    "shown=" + shown + " saved=" + saved + "/" + savedGone + " goneUnpaid=" + goneUnpaid + " a=" + aPaid + " b=" + bPaid + " reset=" + reset + " once=" + once + " " + notes);
        } finally {
            d.recs.remove(gone);
            d.recs.remove(a);
            d.recs.remove(b);
            d.recs.remove(c);
            d.setDirty();
        }
    }

    /** 사용자 12-17 20:15 「지워줘.」: D0UTS 의 받지 않은 20,000 G 는 서버 파일에서 본 그대로일 때만 한 번 지우고, OP 명령으로 누구든 이름으로 지운다. */
    private static void forfeit(MinecraftServer server) {
        Ranks.Data d = Ranks.data(server);
        Ranks.Rec saved = d.recs.get(Ranks.FIX4104_ID);
        UUID other = id("other");
        try {
            Ranks.Rec r = rec("t4104_d0uts", 21_386L, false);
            r.pendingGold = 20_000L;
            r.pendingNotes.add(Ranks.GOLD + ":3:10000");
            r.pendingNotes.add(Ranks.GOLD + ":3:10000");
            d.recs.put(Ranks.FIX4104_ID, r);
            long removed = Ranks.fix4104ForTest(server);
            boolean cleared = removed == 20_000L && r.pendingGold == 0 && r.pendingNotes.isEmpty();
            // 그 사이에 달라졌으면 (예: 다른 보상이 더 붙음) 건드리지 않는다
            Ranks.Rec changed = rec("t4104_d0uts", 21_386L, true);
            changed.pendingGold = 70_000L;
            changed.pendingNotes.add(Ranks.GOLD + ":3:10000");
            changed.pendingNotes.add(Ranks.GOLD + ":3:10000");
            changed.pendingNotes.add(Ranks.KILLS + ":1:50000");
            d.recs.put(Ranks.FIX4104_ID, changed);
            boolean kept = Ranks.fix4104ForTest(server) == 0 && changed.pendingGold == 70_000L && changed.pendingNotes.size() == 3;
            // OP 명령 /rtshop rank forfeit <이름> (접속하지 않은 사람도, 이름의 대소문자 무관)
            Ranks.Rec o = rec("T4104_Other", 5L, false);
            o.pendingGold = 35_000L;
            o.pendingTickets = 1;
            o.pendingNotes.add(Ranks.KILLS + ":1:ticket1");
            d.recs.put(other, o);
            long f = Ranks.forfeit(server, "t4104_other");
            boolean byName = f == 35_001L && o.pendingGold == 0 && o.pendingTickets == 0 && o.pendingNotes.isEmpty() && Ranks.forfeit(server, "t4104_nobody_here") == -1;
            SelfTest.check("4.10.4 the absent player's unclaimed 20,000 G is removed once only when it is exactly what was on the server, and an OP can remove anyone's unclaimed rewards by name",
                    cleared && kept && byName, "cleared=" + cleared + " kept=" + kept + " byName=" + byName + " f=" + f);
        } finally {
            if (saved != null) d.recs.put(Ranks.FIX4104_ID, saved);
            else d.recs.remove(Ranks.FIX4104_ID);
            d.recs.remove(other);
            d.setDirty();
        }
    }
}
