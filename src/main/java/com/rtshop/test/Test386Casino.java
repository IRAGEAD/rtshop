package com.rtshop.test;

import com.rtshop.economy.Economy;
import com.rtshop.item.ModItems;
import com.rtshop.shop.ShopData;
import com.rtshop.shop.ShopServer;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.fml.ModList;

import static com.rtshop.test.SelfTest.check;

/** 3.86 (사용자 11-29 M-50 "티켓 판매원이 카지노 칩을 판매하도록" · M-57 "카지노의 환전소(카지노 칩 -> 골드)추가"). */
final class Test386Casino {
    private Test386Casino() {
    }

    private static int index(ShopData d) {
        if (d == null) return -1;
        for (int i = 0; i < d.entries.size(); i++) if (d.entries.get(i).stack.is(ModItems.CASINO_CHIP.get())) return i;
        return -1;
    }

    static void run(MinecraftServer server, ServerLevel level) throws Exception {
        ShopData seller = ShopServer.shops().get("gacha_shop"), exchange = ShopServer.shops().get("casino_exchange");
        int si = index(seller), ei = index(exchange);
        check("3.86 M-50 the Ticket Seller sells casino chips at 1,000 G and buys them back at 900 G (10% fee)",
                si >= 0 && seller.entries.get(si).price == 1000 && seller.entries.get(si).buyable && Math.abs(seller.entries.get(si).sellUnit - 900) < 1e-6,
                si < 0 ? "no chip" : seller.entries.get(si).price + " / " + seller.entries.get(si).sellUnit);
        check("3.86 M-57 the casino exchange only buys chips (900 G each)", ei >= 0 && !exchange.entries.get(ei).buyable && exchange.entries.get(ei).sellable
                && Math.abs(exchange.entries.get(ei).sellUnit - 900) < 1e-6, ei);
        if (si < 0 || ei < 0) return;
        FakePlayer p = Test386.fresh(level, "t386_chips");
        try {
            Economy.setWallet(p, 10_000);
            ShopServer.openShop(p, "gacha_shop", -1);
            ShopServer.handleTransaction(p, "gacha_shop", seller.version, si, false, 3, 0);
            long afterBuy = Economy.wallet(p);
            int chips = Test386.count(p, s -> s.is(ModItems.CASINO_CHIP.get()));
            ShopServer.openShop(p, "casino_exchange", -1);
            ItemStack one = new ItemStack(ModItems.CASINO_CHIP.get());
            ShopServer.handleTransaction(p, "casino_exchange", exchange.version, ei, true, 3, exchange.variantKey(exchange.entries.get(ei), one));
            check("3.86 M-50 · M-57 buying 3 chips costs 3,000 G and changing them back pays 2,700 G",
                    afterBuy == 7_000 && chips == 3 && Economy.wallet(p) == 9_700 && Test386.count(p, s -> s.is(ModItems.CASINO_CHIP.get())) == 0,
                    afterBuy + " " + chips + " " + Economy.wallet(p));
        } finally {
            p.getInventory().clearContent();
        }
        if (!ModList.get().isLoaded("roulettecasino")) return;
        Class<?> bets = Class.forName("fr.minevegas.casino.CasinoBets");
        java.lang.reflect.Method accepts = bets.getMethod("accepts", ItemStack.class);
        boolean chip = (Boolean) accepts.invoke(null, new ItemStack(ModItems.CASINO_CHIP.get()));
        boolean diamond = (Boolean) accepts.invoke(null, new ItemStack(Items.DIAMOND));
        boolean iron = (Boolean) accepts.invoke(null, new ItemStack(Items.IRON_INGOT));
        check("3.86 M-50 the casino games take only casino chips as bets (not diamonds or ingots)", chip && !diamond && !iron, chip + " " + diamond + " " + iron);
    }
}
