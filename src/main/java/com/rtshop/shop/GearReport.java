package com.rtshop.shop;

import com.rtshop.RtShop;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ProjectileWeaponItem;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.fml.loading.FMLPaths;
import net.minecraftforge.registries.ForgeRegistries;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;

/**
 * 3.94.15 (BW-1 · GP-1 · GP-2, 사용자 12-05 03:42 "활들의 밸런스들을 맞춰줘" · "전체적인 무기나 장비들의 가격 밸런스도 제대로 맞춰줘"
 * · 03:43 "제작이 막혀있는 무기나 장비들은 가격 책정 기준을 … 성능에 따라"): 무기 · 장비의 값과 성능을 나란히 적는다.
 * <ul>
 * <li>config/rtshop/export/gear.tsv — 상점 · 뽑기에 오른 무기 · 방어구 · 활 · 방패 · 도구: 값 · 원가 · 지금 만들 수 있는가 · 공격력 · 공격 속도 · 방어 · 단단함 · 내구도 · 그 밖의 능력치.</li>
 * <li>config/rtshop/export/bows.tsv — 활 · 쇠뇌를 당기는 시간을 바꿔 가며 실제로 쏘아, 나간 화살의 기본 피해 · 속도 · 맞힐 때의 피해(올림(속도 × 기본 피해))를 잰다.</li>
 * </ul>
 */
public final class GearReport {
    private GearReport() {
    }

    public static int lastRows, lastBows;
    /** 점검용: 바닐라 활을 완전히 당겼을 때 (피해, 당긴 틱). */
    public static int[] lastVanillaBow = {-1, -1};
    /** 점검용: 활 ID → {다 당겼을 때 기본 피해 × 속도, 맞힌 피해, 다 당긴 틱}. */
    public static final Map<String, double[]> lastFull = new java.util.concurrent.ConcurrentHashMap<>();

    static final int[] DRAW_TICKS = {5, 10, 15, 20, 25, 30, 40, 60, 100};

    static String id(Item item) {
        ResourceLocation rl = ForgeRegistries.ITEMS.getKey(item);
        return rl == null ? "?" : rl.toString();
    }

    static String kind(ItemStack s) {
        if (Pricing.isClass(s, "armor")) return "armor";
        if (Pricing.isClass(s, "ranged") || isBowLike(s)) return "ranged";
        if (Pricing.isClass(s, "shield")) return "shield";
        if (Pricing.isClass(s, "weapon")) return "weapon";
        if (Pricing.isClass(s, "tool") || Pricing.isClass(s, "hoe") || Pricing.isClass(s, "fishing_rod")) return "tool";
        try {
            if (com.rtshop.rules.ItemPolicy.staff(s.getItem())) return "staff";
        } catch (Throwable ignored) {
        }
        return null;
    }

    static boolean isBowLike(ItemStack s) {
        if (s.getItem() instanceof ProjectileWeaponItem) return true;
        try {
            UseAnim a = s.getUseAnimation();
            return a == UseAnim.BOW || a == UseAnim.CROSSBOW;
        } catch (Throwable t) {
            return false;
        }
    }

    static String attrName(Attribute a) {
        ResourceLocation rl = BuiltInRegistries.ATTRIBUTE.getKey(a);
        return rl == null ? a.getDescriptionId() : rl.toString();
    }

    /** 이 칸에 들었을 때의 능력치: 덧셈(ADDITION)은 합, 곱셈은 "×" 로 따로. */
    static Map<String, String> attrs(ItemStack s, EquipmentSlot slot) {
        Map<String, Double> add = new TreeMap<>();
        Map<String, String> out = new LinkedHashMap<>();
        try {
            for (Map.Entry<Attribute, AttributeModifier> e : s.getAttributeModifiers(slot).entries()) {
                String n = attrName(e.getKey());
                AttributeModifier m = e.getValue();
                if (m.getOperation() == AttributeModifier.Operation.ADDITION) add.merge(n, m.getAmount(), Double::sum);
                else out.merge(n + (m.getOperation() == AttributeModifier.Operation.MULTIPLY_BASE ? "×b" : "×t"),
                        String.format(Locale.ROOT, "%+.3f", m.getAmount()), (x, y) -> x + "," + y);
            }
        } catch (Throwable t) {
            out.put("error", t.toString());
        }
        Map<String, String> res = new LinkedHashMap<>();
        for (Map.Entry<String, Double> e : add.entrySet()) res.put(e.getKey(), String.format(Locale.ROOT, "%.3f", e.getValue()));
        res.putAll(out);
        return res;
    }

    static double num(Map<String, String> a, Attribute attr) {
        String v = a.get(attrName(attr));
        try {
            return v == null ? 0 : Double.parseDouble(v);
        } catch (Exception e) {
            return 0;
        }
    }

    /** 상점 · 뽑기에 오른 장비의 값과 성능 · 활을 쏘아 잰 것을 내보낸다. 활 재기는 shooter 가 있을 때만. */
    public static void write(ShopLoader.Loaded l, MinecraftServer server, ServerLevel level, Player shooter) throws Exception {
        Path dir = FMLPaths.CONFIGDIR.get().resolve("rtshop").resolve("export");
        Files.createDirectories(dir);
        // 어디에 올랐나
        Map<String, ItemStack> stacks = new TreeMap<>();
        Map<String, Set<String>> shops = new LinkedHashMap<>();
        Map<String, int[]> buy = new LinkedHashMap<>();
        Map<String, Double> sell = new LinkedHashMap<>();
        Map<String, String> cat = new LinkedHashMap<>();
        if (l != null) {
            for (ShopData d : l.shops.values()) {
                for (ShopData.Entry e : d.entries) {
                    String k = kind(e.stack);
                    if (k == null) continue;
                    String id = id(e.stack.getItem());
                    stacks.putIfAbsent(id, new ItemStack(e.stack.getItem()));
                    shops.computeIfAbsent(id, x -> new LinkedHashSet<>()).add(d.id);
                    if (e.buyable) buy.merge(id, new int[]{e.price}, (x, y) -> x[0] <= y[0] ? x : y);
                    if (e.sellable) sell.merge(id, e.sellUnit, Math::max);
                    cat.putIfAbsent(id, e.category);
                }
            }
        }
        Map<String, Set<String>> gacha = new LinkedHashMap<>();
        try {
            com.rtshop.gacha.GachaConfig gc = com.rtshop.gacha.GachaConfig.get();
            for (Map.Entry<String, List<com.rtshop.gacha.GachaConfig.Entry>> p : gc.pools.entrySet()) {
                for (com.rtshop.gacha.GachaConfig.Entry e : p.getValue()) {
                    if (e.item == null || e.item.isBlank()) continue;
                    Item it = ForgeRegistries.ITEMS.getValue(new ResourceLocation(e.item));
                    if (it == null || it == Items.AIR) continue;
                    ItemStack s = new ItemStack(it);
                    if (kind(s) == null) continue;
                    stacks.putIfAbsent(e.item, s);
                    gacha.computeIfAbsent(e.item, x -> new LinkedHashSet<>()).add(p.getKey() + ":" + e.grade);
                }
            }
        } catch (Throwable t) {
            RtShop.LOGGER.warn("[rtshop] gear.tsv: 뽑기 목록을 읽지 못했습니다: {}", t.toString());
        }
        // 지금 만들 수 있는 것 (게임에 걸린 조합법의 결과물)
        Set<Item> craftable = new HashSet<>();
        if (server != null) {
            for (Recipe<?> r : server.getRecipeManager().getRecipes()) {
                try {
                    ItemStack out = r.getResultItem(server.registryAccess());
                    if (out != null && !out.isEmpty()) craftable.add(out.getItem());
                } catch (Throwable ignored) {
                }
            }
        }
        StringBuilder sb = new StringBuilder();
        sb.append("# 3.94.15 무기 · 장비의 값과 성능 (BW-1 · GP-1 · GP-2). craft: open = 지금 만들 수 있음, blocked:<까닭> = 조합법이 막힘, none = 조합법 없음\n");
        sb.append("# hit = 1 + 공격력 덧셈, spd = 4 + 공격 속도 덧셈, dps = hit × spd, formula = Pricing.gear (능력치 공식)\n");
        sb.append("# perf = 3.94.15 (GP-2) 성능 단계로 매긴 사는 값 (모드 배수 전) · perfBefore = 그 전의 값 · perfBasis = 성능 → 단계\n");
        sb.append("id\tmod\tkind\tcategory\tshops\tbuy\tsell\tcost\tbasis\tgacha\tcraft\trarity\tdurability\tfireRes\thit\tspd\tdps\tslot\tarmor\ttough\tkbres\tweaponType\tformula\tattrs\tperf\tperfBefore\tperfBasis\n");
        int rows = 0;
        for (Map.Entry<String, ItemStack> en : stacks.entrySet()) {
            String id = en.getKey();
            ItemStack s = en.getValue();
            Item item = s.getItem();
            String kind = kind(s);
            ShopLoader.Price p = l == null ? null : l.prices.get(ShopLoader.key(s));
            if (p == null && l != null) {
                // 상점이 꼬리표를 붙여 파는 것 (Iron's Spellbooks 의 주문 칸 등) — 같은 아이템의 값
                for (ShopLoader.Price q : l.prices.values()) {
                    if (!q.stack.isEmpty() && q.stack.getItem() == item && q.buyableSomewhere) {
                        p = q;
                        break;
                    }
                }
            }
            String craft;
            if (craftable.contains(item)) craft = "open";
            else {
                String why = null;
                try {
                    why = com.rtshop.rules.ItemPolicy.recipeReason(null, ForgeRegistries.ITEMS.getKey(item), false);
                } catch (Throwable ignored) {
                }
                craft = why != null ? "blocked:" + why : (p != null && p.cost >= 0 ? "blocked:other" : "none");
            }
            EquipmentSlot slot = item instanceof ArmorItem a ? a.getEquipmentSlot() : EquipmentSlot.MAINHAND;
            Map<String, String> at = attrs(s, slot);
            double hit = 1 + num(at, Attributes.ATTACK_DAMAGE), spd = 4 + num(at, Attributes.ATTACK_SPEED);
            String wt = "";
            try {
                wt = com.rtshop.job.JobConfig.get().baseWeaponType(s);
            } catch (Throwable ignored) {
            }
            StringBuilder ax = new StringBuilder();
            for (Map.Entry<String, String> e : at.entrySet()) {
                String n = e.getKey();
                if (n.equals(attrName(Attributes.ATTACK_DAMAGE)) || n.equals(attrName(Attributes.ATTACK_SPEED)) || n.equals(attrName(Attributes.ARMOR))
                        || n.equals(attrName(Attributes.ARMOR_TOUGHNESS)) || n.equals(attrName(Attributes.KNOCKBACK_RESISTANCE))) continue;
                if (ax.length() > 0) ax.append(' ');
                ax.append(n).append('=').append(e.getValue());
            }
            String rarity;
            try {
                rarity = s.getRarity().name().toLowerCase(Locale.ROOT);
            } catch (Throwable t) {
                rarity = "?";
            }
            int formula;
            try {
                formula = Pricing.gear(s);
            } catch (Throwable t) {
                formula = -1;
            }
            int[] b = buy.get(id);
            sb.append(String.join("\t", id, id.substring(0, Math.max(0, id.indexOf(':'))), kind, String.valueOf(cat.getOrDefault(id, "")),
                    String.join(",", shops.getOrDefault(id, Set.of())), b == null ? "-" : String.valueOf(b[0]),
                    sell.containsKey(id) ? String.format(Locale.ROOT, "%.2f", sell.get(id)) : "-",
                    p != null && p.cost >= 0 ? String.format(Locale.ROOT, "%.2f", p.cost) : "-", p == null || p.basis == null ? "" : p.basis.replace('\t', ' '),
                    String.join(",", gacha.getOrDefault(id, Set.of())), craft, rarity, String.valueOf(s.getMaxDamage()), String.valueOf(item.isFireResistant()),
                    String.format(Locale.ROOT, "%.2f", hit), String.format(Locale.ROOT, "%.2f", spd), String.format(Locale.ROOT, "%.2f", hit * spd),
                    slot.getName(), String.format(Locale.ROOT, "%.2f", num(at, Attributes.ARMOR)), String.format(Locale.ROOT, "%.2f", num(at, Attributes.ARMOR_TOUGHNESS)),
                    String.format(Locale.ROOT, "%.3f", num(at, Attributes.KNOCKBACK_RESISTANCE)), wt, String.valueOf(formula), ax.toString(),
                    p != null && p.perfPriced && l != null ? String.valueOf(l.perfPrices.getOrDefault(ShopLoader.key(p.stack), p.price)) : "-",
                    p != null && p.perfPriced ? String.valueOf(p.perfBefore) : "-", p != null && p.perfPriced ? p.perfBasis : "")).append('\n');
            rows++;
        }
        Files.writeString(dir.resolve("gear.tsv"), sb.toString(), StandardCharsets.UTF_8);
        lastRows = rows;
        if (shooter != null && level != null) {
            writeBows(dir, level, shooter, stacks, shops, buy, gacha);
        }
    }

    /** 활 · 쇠뇌: 모든 아이템 가운데 활 모양으로 쓰는 것을 당기는 시간마다 쏘아 잰다. */
    static void writeBows(Path dir, ServerLevel level, Player shooter, Map<String, ItemStack> listed, Map<String, Set<String>> shops,
                          Map<String, int[]> buy, Map<String, Set<String>> gacha) throws Exception {
        lastFull.clear();
        StringBuilder sb = new StringBuilder();
        sb.append("# 3.94.15 (BW-1) 활 · 쇠뇌를 당기는 틱마다 실제로 쏘아 잰 것 (든 활의 능력치를 쏘는 사람에게 걸고): 틱:맞힌 피해/셈한 피해(기본×속도, *=치명)\n");
        sb.append("# 맞힌 피해 = 방어 0 인 표적(체력 1000)에 화살을 맞혀 줄어든 체력 (치명은 끄고), 셈한 피해 = 올림(속도 × 기본 피해)\n");
        sb.append("id\tmod\tclass\tanim\tuseDuration\tlisted\tbuy\tgacha\tfullTicks\tmaxDmg\tdmgPerSec\tprojectile\tshots\tattrs\terror\n");
        int n = 0;
        for (Item item : ForgeRegistries.ITEMS) {
            ItemStack proto = new ItemStack(item);
            if (proto.isEmpty() || !isBowLike(proto)) continue;
            String id = id(item);
            String anim;
            int dur;
            try {
                anim = proto.getUseAnimation().name().toLowerCase(Locale.ROOT);
                dur = proto.getUseDuration();
            } catch (Throwable t) {
                anim = "?";
                dur = 72000;
            }
            boolean cross = item instanceof CrossbowItem || "crossbow".equals(anim);
            StringBuilder shots = new StringBuilder();
            String projectile = "";
            String err = "";
            int best = -1, bestTicks = -1;
            double[] prod = new double[DRAW_TICKS.length];
            double[] hits = new double[DRAW_TICKS.length];
            java.util.Arrays.fill(hits, -1);
            double maxProd = 0;
            for (int ti = 0; ti < DRAW_TICKS.length; ti++) {
                int t = DRAW_TICKS[ti];
                try {
                    Shot sh = shoot(level, shooter, proto.copy(), dur, t, cross);
                    if (shots.length() > 0) shots.append(' ');
                    if (sh == null) {
                        shots.append(t).append(":-");
                        continue;
                    }
                    projectile = sh.projectile;
                    shots.append(t).append(':').append(sh.hit >= 0 ? String.format(Locale.ROOT, "%.1f", sh.hit) : "?").append('/').append(sh.dmg).append('(')
                            .append(String.format(Locale.ROOT, "%.2f×%.2f", sh.base, sh.speed)).append(sh.crit ? "*" : "").append(')');
                    // 다 당겼는지는 이어지는 값(기본 피해 × 속도)으로 본다 — 맞힌 피해는 올림이라 6 · 7 로 흔들린다. 기본 피해가 없는 것만 맞힌 피해로
                    prod[ti] = sh.base * sh.speed > 0 ? sh.base * sh.speed : Math.max(0, sh.hit);
                    hits[ti] = sh.hit;
                    maxProd = Math.max(maxProd, prod[ti]);
                } catch (Throwable e) {
                    err = e.toString().replace('\t', ' ');
                }
            }
            // 다 당긴 때 = 기본 피해 × 속도가 가장 큰 값의 97% 에 처음 닿는 틱 (화살 속도에 작은 흔들림이 있어 올림한 피해는 6 · 7 로 오간다)
            double fullProd = -1;
            for (int ti = 0; ti < DRAW_TICKS.length && maxProd > 0; ti++) {
                if (prod[ti] >= 0.97 * maxProd) {
                    bestTicks = DRAW_TICKS[ti];
                    fullProd = prod[ti];
                    best = hits[ti] >= 0 ? (int) Math.round(hits[ti]) : (int) Math.ceil(prod[ti] - 1.0e-6);
                    break;
                }
            }
            if (item == Items.BOW) lastVanillaBow = new int[]{best, bestTicks};
            lastFull.put(id, new double[]{fullProd, best, bestTicks});
            Map<String, String> at = attrs(proto, EquipmentSlot.MAINHAND);
            StringBuilder ax = new StringBuilder();
            for (Map.Entry<String, String> e : at.entrySet()) {
                if (ax.length() > 0) ax.append(' ');
                ax.append(e.getKey()).append('=').append(e.getValue());
            }
            int[] b = buy.get(id);
            double perSec = best > 0 && bestTicks > 0 ? best / (bestTicks / 20.0) : 0;
            sb.append(String.join("\t", id, id.substring(0, Math.max(0, id.indexOf(':'))), item.getClass().getName(), anim, String.valueOf(dur),
                    String.join(",", shops.getOrDefault(id, Set.of())), b == null ? "-" : String.valueOf(b[0]), String.join(",", gacha.getOrDefault(id, Set.of())),
                    String.valueOf(bestTicks), String.valueOf(best), String.format(Locale.ROOT, "%.2f", perSec), projectile, shots.toString(), ax.toString(), err)).append('\n');
            n++;
        }
        shooter.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        shooter.getInventory().setItem(9, ItemStack.EMPTY);
        shooter.getInventory().setItem(10, ItemStack.EMPTY);
        Files.writeString(dir.resolve("bows.tsv"), sb.toString(), StandardCharsets.UTF_8);
        lastBows = n;
    }

    record Shot(String projectile, double base, double speed, int dmg, boolean crit, double hit) {
    }

    private static java.lang.reflect.Method onHitEntity;

    /** AbstractArrow 가 맞혔을 때의 메서드 (이름 대신 모양으로 찾는다: EntityHitResult 하나를 받고 돌려주는 것이 없음). */
    static java.lang.reflect.Method onHitEntity() {
        if (onHitEntity != null) return onHitEntity;
        for (Class<?> c = AbstractArrow.class; c != null && c != Object.class; c = c.getSuperclass()) {
            for (java.lang.reflect.Method m : c.getDeclaredMethods()) {
                Class<?>[] ps = m.getParameterTypes();
                if (ps.length == 1 && ps[0] == net.minecraft.world.phys.EntityHitResult.class && m.getReturnType() == void.class) {
                    m.setAccessible(true);
                    return onHitEntity = m;
                }
            }
        }
        return null;
    }

    /** 방어 0 · 체력 1000 인 표적(돼지)에 이 화살을 맞혀 줄어든 체력. 잴 수 없으면 -1. */
    static double hitDamage(ServerLevel level, AbstractArrow aa) {
        try {
            java.lang.reflect.Method m = onHitEntity();
            if (m == null) return -1;
            net.minecraft.world.entity.animal.Pig pig = net.minecraft.world.entity.EntityType.PIG.create(level);
            if (pig == null) return -1;
            try {
                pig.moveTo(aa.getX(), aa.getY(), aa.getZ() + 1.5, 0F, 0F);
                pig.setNoAi(true);
                net.minecraft.world.entity.ai.attributes.AttributeInstance mh = pig.getAttribute(Attributes.MAX_HEALTH);
                if (mh != null) mh.setBaseValue(1000.0);
                pig.setHealth(1000F);
                pig.invulnerableTime = 0;
                aa.setCritArrow(false);
                m.invoke(aa, new net.minecraft.world.phys.EntityHitResult(pig));
                return 1000.0 - pig.getHealth();
            } finally {
                pig.discard();
            }
        } catch (Throwable t) {
            return -1;
        }
    }

    /** 한 번 쏜다: ticks 만큼 당겼다 놓는다 (쇠뇌는 그만큼 감은 뒤 쏜다). 나간 것이 없으면 null. */
    static Shot shoot(ServerLevel level, Player shooter, ItemStack bow, int dur, int ticks, boolean cross) {
        // 쏘는 사람의 움직임이 화살에 더해진다 — 앞선 시험의 폭발 등으로 밀려 있으면 화살이 몇 배로 빨라 보인다 (BW-1 조사에서 6배)
        shooter.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
        shooter.setOnGround(true);
        shooter.fallDistance = 0;
        shooter.setItemInHand(InteractionHand.MAIN_HAND, bow);
        shooter.getInventory().setItem(9, new ItemStack(Items.ARROW, 64));
        shooter.getInventory().setItem(10, new ItemStack(Items.ARROW, 64));
        AABB box = shooter.getBoundingBox().inflate(32);
        Set<UUID> before = new HashSet<>();
        for (Entity e : level.getEntities(shooter, box)) before.add(e.getUUID());
        try {
            // 게임에서처럼 든 활의 능력치(활 모드의 피해 · 당기는 시간 · 속도 등)를 쏘는 사람에게 건다
            shooter.getAttributes().addTransientAttributeModifiers(bow.getAttributeModifiers(EquipmentSlot.MAINHAND));
        } catch (Throwable ignored) {
        }
        try {
            shooter.startUsingItem(InteractionHand.MAIN_HAND);
        } catch (Throwable ignored) {
        }
        ItemStack held = shooter.getMainHandItem();
        held.getItem().releaseUsing(held, level, shooter, dur - ticks);
        try {
            shooter.stopUsingItem();
        } catch (Throwable ignored) {
        }
        if (cross) {
            ItemStack h = shooter.getMainHandItem();
            if (h.getItem() instanceof CrossbowItem && CrossbowItem.isCharged(h)) h.getItem().use(level, shooter, InteractionHand.MAIN_HAND);
            else if (!(h.getItem() instanceof CrossbowItem)) h.getItem().use(level, shooter, InteractionHand.MAIN_HAND);
        }
        try {
            shooter.getAttributes().removeAttributeModifiers(bow.getAttributeModifiers(EquipmentSlot.MAINHAND));
        } catch (Throwable ignored) {
        }
        Shot best = null;
        List<Entity> fresh = new ArrayList<>();
        for (Entity e : level.getEntities(shooter, box)) {
            if (!before.contains(e.getUUID())) fresh.add(e);
        }
        for (Entity e : fresh) {
            if (e instanceof AbstractArrow aa) {
                double sp = aa.getDeltaMovement().length();
                int dmg = (int) Math.ceil(Math.max(0, Math.min(2.147483647E9D, sp * aa.getBaseDamage())));
                boolean crit = aa.isCritArrow();
                double base = aa.getBaseDamage();
                double hit = hitDamage(level, aa);
                Shot s = new Shot(e.getClass().getSimpleName(), base, sp, dmg, crit, hit);
                if (best == null || (s.hit >= 0 ? s.hit : s.dmg) > (best.hit >= 0 ? best.hit : best.dmg)) best = s;
            } else if (e instanceof Projectile pr && best == null) {
                best = new Shot(e.getClass().getSimpleName(), 0, pr.getDeltaMovement().length(), 0, false, -1);
            }
            e.discard();
        }
        return best;
    }
}
