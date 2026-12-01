package com.rtshop.test;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.rtshop.shop.ShopData;
import com.rtshop.shop.ShopLoader;
import com.rtshop.shop.ShopServer;
import com.rtshop.shop.ShopUnlocks;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.registries.ForgeRegistries;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static com.rtshop.test.SelfTest.check;

/**
 * 3.94.3 자체 점검 (사용자 12-02 02:44 SU-1 "거친 진사와 거친 청금석도 장비 상인의 상품에 추가하고, 다른 광물들과 같이 64개씩 똑같이 납품하는 형식으로"):
 * 덧붙이는 조각 파일이 사용자가 고른 값(240 G · 48 G, 매입가는 절반)으로 광물 칸에 들어 있는가, 모드팩에서는 장비 상인이 실제로 그 값에 사고팔며
 * 한 묶음(64개)을 납품해야 살 수 있는가 — 실제로 64개를 팔아 열어 본다.
 */
final class Test3943 {
    private Test3943() {
    }

    static void run(MinecraftServer server, ServerLevel level, FakePlayer a) {
        SelfTest.section("3.94.3 (12-02: rough cinnabar and rough lazurite at the Equipment Merchant)");
        Test389.step("the Equipment Merchant deals in rough cinnabar and rough lazurite", () -> rough(a));
    }

    private static void rough(FakePlayer a) {
        // 조각 파일과 설치 표시
        boolean frag = false;
        String fragInfo = "";
        try (InputStream in = ShopLoader.class.getResourceAsStream("/rtshop_defaults/blacksmith_rough.json")) {
            JsonObject o = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
            JsonArray items = o.getAsJsonArray("items");
            int ok = 0;
            for (int i = 0; i < items.size(); i++) {
                JsonObject it = items.get(i).getAsJsonObject();
                String id = it.get("item").getAsString();
                int price = it.get("price").getAsInt();
                double sell = it.get("sellPrice").getAsDouble();
                fragInfo += id + "=" + price + "/" + sell + " ";
                if ("mineral".equals(it.get("category").getAsString())
                        && (id.equals("spelunkery:rough_cinnabar") && price == 240 && sell == 120 || id.equals("spelunkery:rough_lazurite") && price == 48 && sell == 24)) ok++;
            }
            frag = ok == 2 && items.size() == 2;
        } catch (Throwable t) {
            fragInfo = t.toString();
        }
        boolean marked = Arrays.asList(ShopLoader.APPENDED).contains("blacksmith+blacksmith_rough@1");
        ShopUnlocks.Config uc = ShopUnlocks.config();
        check("3.94.3 SU-1 the piece appended to the Equipment Merchant lists rough cinnabar at 240 G (bought back at 120) and rough lazurite at 48 G (24) in the minerals — "
                        + "the category that must be delivered by the stack before it can be bought",
                frag && marked && uc.stackCategories.contains("mineral") && uc.stackAmount == 0, fragInfo + " marked " + marked + " stack " + uc.stackCategories + " " + uc.stackAmount);

        // 모드팩: 진짜 상점
        Item cin = ForgeRegistries.ITEMS.getValue(new ResourceLocation("spelunkery:rough_cinnabar")), laz = ForgeRegistries.ITEMS.getValue(new ResourceLocation("spelunkery:rough_lazurite"));
        String name = "3.94.3 SU-1 the real shop (only in the pack): the Equipment Merchant sells and buys both at the chosen prices, a visitor cannot buy before delivering a stack, "
                + "and selling 64 opens it";
        if (cin == null || cin == Items.AIR || laz == null || laz == Items.AIR) {
            check(name, true, "(Spelunkery not present)");
            return;
        }
        ShopData d = ShopServer.loaded() == null ? null : ShopServer.loaded().shops.get("blacksmith");
        List<String> out = new ArrayList<>();
        boolean ok = d != null;
        int cinIdx = -1;
        if (d != null) {
            for (Object[] w : new Object[][]{{cin, 240, 120.0}, {laz, 48, 24.0}}) {
                int idx = -1;
                for (int i = 0; i < d.entries.size(); i++) if (d.entries.get(i).stack.is((Item) w[0])) idx = i;
                if (idx < 0) {
                    ok = false;
                    out.add(ForgeRegistries.ITEMS.getKey((Item) w[0]) + " missing");
                    continue;
                }
                ShopData.Entry e = d.entries.get(idx);
                if (w[0] == cin) cinIdx = idx;
                boolean good = e.price == (Integer) w[1] && Math.abs(e.sellUnit - (Double) w[2]) < 0.01 && e.buyable && e.sellable && "mineral".equals(e.category)
                        && ShopUnlocks.kind(d, e) == ShopUnlocks.Kind.STACK && ShopUnlocks.need(e) == 64;
                if (!good) ok = false;
                out.add(ForgeRegistries.ITEMS.getKey((Item) w[0]) + " " + e.price + "/" + e.sellUnit + " " + e.category + " buy " + e.buyable + " sell " + e.sellable + " "
                        + ShopUnlocks.kind(d, e) + " need " + ShopUnlocks.need(e));
            }
        }
        // 64개를 실제로 납품해 연다
        if (ok && cinIdx >= 0) {
            ShopUnlocks.Data data = ShopUnlocks.data(a.server);
            data.forget(a.getUUID());
            a.getInventory().clearContent();
            try {
                ShopData.Entry e = d.entries.get(cinIdx);
                boolean lockedBefore = ShopUnlocks.locksFor(a, d).containsKey(cinIdx);
                long first = ShopUnlocks.delivering(a, d, e, 40);
                boolean half = ShopUnlocks.onSold(a, d, e, 40) && ShopUnlocks.locksFor(a, d).containsKey(cinIdx);
                long rest = ShopUnlocks.delivering(a, d, e, 40);   // 남은 24개만 납품으로 친다
                ShopUnlocks.onSold(a, d, e, 24);
                boolean open = !ShopUnlocks.locksFor(a, d).containsKey(cinIdx);
                if (!(lockedBefore && first == 40 && half && rest == 24 && open)) ok = false;
                out.add("locked " + lockedBefore + " first " + first + " half " + half + " rest " + rest + " open " + open);
            } finally {
                data.forget(a.getUUID());
                a.getInventory().clearContent();
            }
        }
        check(name, ok, String.join(" | ", out));
    }
}
