package com.rtshop.test;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.rtshop.shop.ShopData;
import com.rtshop.shop.ShopLoader;
import com.rtshop.shop.ShopServer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraftforge.registries.ForgeRegistries;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

import static com.rtshop.test.SelfTest.check;

/**
 * 4.9.6 자체 점검 (서버) — 사용자 12-12 20:33 「wom 무기들과 같이 특수 스킬이나 능력이 있는 모드 아이템들이 가격이 너무 낮게 책정된 것 같은데,
 * 수치로만 판단하지 말고 자세하게 판단해서 다시 책정해줘」 → 21:34 「장비 값은 네 추천대로」 (제안표 가): 장비 상인의 blacksmith_special 조각.
 */
final class Test496Prices {
    private Test496Prices() {
    }

    static void run(MinecraftServer server) {
        SelfTest.section("4.9.6 (12-12 21:34: the prices of special-ability gear — the recommended table)");
        fragment();
        live();
    }

    private static JsonObject frag() {
        try (InputStream in = Test496Prices.class.getResourceAsStream("/rtshop_defaults/blacksmith_special.json")) {
            return in == null ? null : JsonParser.parseString(new String(in.readAllBytes(), StandardCharsets.UTF_8)).getAsJsonObject();
        } catch (Exception e) {
            return null;
        }
    }

    /** 이미 돌던 서버의 장비 상인 파일: 없는 품목 · 없는 빼기 줄만 한 번 덧붙이고, 주인이 이미 적어 둔 품목 (값) 은 그대로. */
    private static void fragment() {
        JsonObject f = frag();
        int items = f == null ? -1 : f.getAsJsonArray("items").size();
        int excludes = f == null ? -1 : f.getAsJsonArray("exclude").size();
        int first = -1, again = -1, solar = 0, owner = -1, tacz = 0, debug = 0;
        try {
            Path tmp = Files.createTempFile("rtshop-blacksmith", ".json");
            Files.writeString(tmp, "{\"exclude\":[\"tacz:*\"],\"items\":[{\"item\":\"wom:solar\",\"price\":12345}]}");
            first = ShopLoader.appendItems(tmp, "blacksmith_special");
            again = ShopLoader.appendItems(tmp, "blacksmith_special");
            JsonObject o = JsonParser.parseString(Files.readString(tmp, StandardCharsets.UTF_8)).getAsJsonObject();
            for (JsonElement e : o.getAsJsonArray("items")) {
                JsonObject it = e.getAsJsonObject();
                if ("wom:solar".equals(it.get("item").getAsString())) {
                    solar++;
                    owner = it.get("price").getAsInt();
                }
            }
            JsonArray ex = o.getAsJsonArray("exclude");
            for (JsonElement e : ex) {
                if ("tacz:*".equals(e.getAsString())) tacz++;
                if ("invincible:debug".equals(e.getAsString())) debug++;
            }
            Files.deleteIfExists(tmp);
        } catch (Exception ex) {
            first = -2;
        }
        check("4.9.6 special-price fragment: an existing blacksmith file gets the special-ability gear prices and the three Invincible test items in its exclude list once "
                        + "(an item the owner already listed keeps the owner's price, an exclude line already there is not doubled, a second pass adds nothing)",
                items > 0 && first == (items - 1) + excludes && again == 0 && solar == 1 && owner == 12345 && tacz == 1 && debug == 1,
                "items " + items + " excludes " + excludes + " first " + first + " again " + again + " solar " + solar + " owner " + owner + " tacz " + tacz + " debug " + debug);
    }

    /** 설치된 모드의 품목: 장비 상인의 사는 값 = 조각의 값 (장비 값 올리기를 곱하지 않음), 사 주는 값 ≤ 사는 값, 시험 아이템은 상점에 없음. */
    private static void live() {
        JsonObject f = frag();
        ShopData bs = ShopServer.shops().get("blacksmith");
        if (f == null || bs == null) {
            check("4.9.6 special-price fragment: the blacksmith shop and the fragment are loaded", false, "fragment " + (f != null) + " shop " + (bs != null));
            return;
        }
        Map<String, Integer> want = new HashMap<>();
        int present = 0;
        for (JsonElement e : f.getAsJsonArray("items")) {
            JsonObject it = e.getAsJsonObject();
            ResourceLocation rl = ResourceLocation.tryParse(it.get("item").getAsString());
            if (rl == null || !ForgeRegistries.ITEMS.containsKey(rl)) continue;
            want.put(rl.toString(), it.get("price").getAsInt());
            present++;
        }
        int matched = 0, wrong = 0, sellOver = 0, banned = 0;
        StringBuilder bad = new StringBuilder();
        for (ShopData.Entry e : bs.entries) {
            String id = ShopLoader.itemId(e.stack);
            if (id.startsWith("invincible:")) banned++;
            Integer w = want.get(id);
            if (w == null) continue;
            if (e.price == w) matched++;
            else {
                wrong++;
                if (bad.length() < 300) bad.append(id).append(' ').append(e.price).append("≠").append(w).append(", ");
            }
            if (e.sellUnit > e.price + 1e-9) sellOver++;
        }
        if (present == 0) {
            check("4.9.6 special-price fragment: without the special-ability mods nothing changes (no item of the fragment is installed)", banned == 0, "banned " + banned);
            return;
        }
        check("4.9.6 special-price fragment: every installed special-ability item sells at its decided price (" + present + " installed), the shop never buys one back for more than it sells it, "
                        + "and the Invincible test items are not sold",
                wrong == 0 && matched > 0 && sellOver == 0 && banned == 0,
                "matched " + matched + " wrong " + wrong + " sellOver " + sellOver + " banned " + banned + " " + bad);
        // 사 주는 값: 성능 값 장비는 자동 매입가 그대로 (올린 것) · 새 값의 20% 까지 (내린 것 — Jabberwocky · 철 대검 · 다이아 대검), 그 밖은 50% 까지
        ShopLoader.Loaded l = ShopServer.loaded();
        double ratio = com.rtshop.shop.PricingConfig.get().gearSellRatio;
        int perf = 0, over = 0, lowered = 0, loweredOk = 0;
        StringBuilder why = new StringBuilder();
        if (l != null) {
            for (ShopLoader.Price p : l.prices.values()) {
                if (p.stack == null || p.stack.isEmpty()) continue;
                String id = ShopLoader.itemId(p.stack);
                Integer w = want.get(id);
                if (w == null || p.price != w) continue;
                double cap = p.perfPriced && !p.fixedSell ? p.price * ratio : p.price * 0.5;
                if (p.perfPriced) perf++;
                if (p.sellUnit > cap + 0.01) {
                    over++;
                    if (why.length() < 300) why.append(id).append(' ').append(p.sellUnit).append(">").append(cap).append(", ");
                }
                if (id.equals("wom:jabberwocky") || id.equals("wom:iron_greataxe") || id.equals("wom:diamond_greataxe")) {
                    lowered++;
                    if (Math.abs(p.sellUnit - p.price * ratio) < 0.01) loweredOk++;
                }
            }
        }
        check("4.9.6 special-price fragment: the shop buys this gear back for at most " + Math.round(ratio * 100) + "% of the new price (performance-priced gear) — "
                        + "other gear at most 50%, and a lowered price (Jabberwocky · iron and diamond greataxe) brings the buy-back down to exactly " + Math.round(ratio * 100) + "% of the new price",
                l != null && over == 0 && loweredOk == lowered,
                "performance-priced " + perf + " · over " + over + " · lowered " + loweredOk + "/" + lowered + " " + why);
    }

}
