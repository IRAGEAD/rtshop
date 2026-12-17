package com.rtshop.rules;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.rtshop.RtShop;
import com.rtshop.party.BossCredit;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.EnchantedBookItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.TridentItem;
import net.minecraftforge.common.Tags;
import net.minecraftforge.event.entity.living.LivingDropsEvent;
import net.minecraftforge.event.entity.living.MobSpawnEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.loading.FMLPaths;
import net.minecraftforge.registries.ForgeRegistries;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * 몹 규칙 (config/rtshop/mob_rules.json).
 * <ul>
 * <li><b>자연 스폰 줄이기</b>: 바닐라 몹이 아닌 모드 몹은 자연 스폰의 일부만 남긴다 (기본 20% = 약 80% 감소). 이름에 따라 따로 정할 수 있다
 *     (기본: lycanth 10%). 보스, 이름에 hollow 가 들어가는 몹(기사), 구조물 안의 스폰, 스포너·소환·이야기 연출의 스폰은 건드리지 않는다.</li>
 * <li><b>몬스터 수 상한</b> (3.87): 한 사람 둘레에 저절로 생기는 몬스터 수의 상한을 바닐라 값(70) × monsterCapScale (기본 0.8 = 56) 로.</li>
 * <li><b>드랍 정리</b>: 보스가 아닌 몹은 무기, 스킬북, 인챈트 북·인챈트 걸린 장비, 모드 아이템을 떨어뜨리지 않는다.
 *     퀘스트가 건네 달라고 하는 아이템과 keepItems 에 적은 것은 남긴다.</li>
 * </ul>
 */
@Mod.EventBusSubscriber(modid = RtShop.MODID)
public final class MobRules {
    private MobRules() {
    }

    public static final class Config {
        public boolean spawnEnabled = true;
        /** 모드 몹의 자연 스폰 가운데 남기는 비율 (0~1). */
        public double modMobKeep = 0.2;
        /** 이름(ID 또는 영어 이름)에 이 글이 들어가면 그 비율을 쓴다. */
        public final Map<String, Double> keepByName = new LinkedHashMap<>();
        /** 이름에 이 글이 들어가는 몹은 줄이지 않는다. */
        public final List<String> spawnExempt = new ArrayList<>();
        /** 이 모드의 몹은 줄이지 않는다. */
        public final List<String> spawnExemptMods = new ArrayList<>();
        /**
         * 3.90.5 (R-1): 곁(questMobRadius 칸)에 그 몹을 잡는 퀘스트를 진행 중인 사람이 있으면 그 몹의 자연 스폰은 줄이지 않는다.
         * 모드 몹을 80% 줄이면(일부는 95%) 그로틀 · 나가 · 랜턴 · 폴리아스 · 아귀처럼 건축물 밖에서 잡아야 하는 퀘스트가 그만큼 오래 걸리기 때문.
         */
        public boolean questMobsFull = true;
        public int questMobRadius = 128;
        public boolean dropsEnabled = true;
        public boolean removeWeapons = true, removeSkillBooks = true, removeEnchanted = true, removeModItems = true;
        /**
         * 3.93.0 (사용자 12-01 "모든 스킬북과 인챈트북을 보스 드랍에서도 제거"): 보스도 인챈트 북 · Epic Fight 스킬북은 떨어뜨리지 않는다.
         * 보스의 다른 전리품(제 무기 · 재료)은 그대로. 플레이어가 떨어뜨려 몹이 주운 것은 지우지 않는다.
         */
        public boolean bossNoBooks = true;
        /**
         * 3.94.5 (DK-1, 사용자 12-02 11:17 "dead king의 두루마리는 제거"): 보스도 떨어뜨리지 않는 물건 — Iron's Spells 의 주문 두루마리 (보스 Dead King 이 떨어뜨린다).
         * 주문서는 마법 상점 · 마법 뽑기 · 주문 쓰는 몹의 낮은 등급 드랍(RT Shop 의 규칙)으로만 얻는다. bossNoBooks 가 꺼져 있으면 이 목록도 쓰지 않는다.
         */
        public final List<String> bossBanItems = new ArrayList<>(List.of("irons_spellbooks:scroll"));
        /** 남겨 두는 아이템(ID) 또는 모드("모드ID:*"). */
        public final List<String> keepItems = new ArrayList<>();
        /** 최대 체력이 이 값 이상이면 보스로 친다 (0 = 쓰지 않음). */
        public double bossHealth = 300;
        public final List<String> extraBosses = new ArrayList<>();
        /** 3.81: 세계에 아예 나오지 않는 몹 (ID 또는 "모드ID:*") — 생기려는 순간 막고, 저장돼 있던 것도 불러올 때 지운다. */
        public final List<String> neverSpawn = new ArrayList<>();
        /**
         * 3.84 (사용자 11-29 "펫 모드의 생물들 자연 스폰 금지"): 저절로(자연 · 지형이 만들어질 때 · 구조물 · 무리) 생기지 않는 몹 (ID 또는 "모드ID:*").
         * 뽑기로 부른 펫(스폰 알 방식) · 새끼 낳기 · 명령어 · 스폰 알은 그대로. 이미 세계에 있는 것은 남는다.
         */
        public final List<String> noNaturalSpawn = new ArrayList<>();
        /**
         * 3.92.0 (L-2, 사용자 11-30 "펫 뽑기에 포함된 모든 생물들이 스폰되지 않게"): 펫 뽑기 목록(gacha.json 의 pet)에 든 생물은 모두 저절로 생기지 않는다
         * — 늑대 · 고양이 · 앵무새 · 시바견 · 폭스하운드 같은 바닐라/다른 모드의 생물도. 목록이 바뀌면 따라 바뀐다. 뽑기로 부른 펫 · 새끼 · 스폰 알 · 명령어는 그대로.
         */
        public boolean petPoolNoNaturalSpawn = true;
        /**
         * 3.92.1 (M-1, 사용자 12-01 "adorable hamster 모드의 모든 생물들의 야생 스폰을 막고"): 여기 적은 모드의 생물은 **어느 길로도** 야생으로 세계에 들어오지 못한다.
         * 햄스터 모드는 바이옴 스폰 말고도 제 소환기(CaveHamsterSpawner)로 동굴에 햄스터를 직접 넣는데, 그 길은 스폰 이벤트를 거치지 않아 noNaturalSpawn 이 막지 못했다.
         * 세계에 들어오는 순간(3.94.1 부터는 저장된 것을 불러올 때도)에 본다 — 남는 것: 주인이 있는 것 · 길들인 것 · 기르는 것 곁에서 태어난 새끼 · RT Shop 이 부른 것(뽑기 펫) ·
         * 스폰 알 · 명령어 · 이름표 붙인 것 · 줄에 묶인 것 · AI 를 끈 것(장식). 3.94.1 앞에는 야생의 새끼와 지형이 만들어질 때 들어온 것이 남았다.
         */
        public final List<String> strictNoWild = new ArrayList<>(List.of("adorablehamsterpets:*"));
        /**
         * 3.94.2 (OT-1, 사용자 12-02 01:24 "수달과 같은 동물들이 야생에서 아예 나오지 않도록"): true 면 저절로 생기지 않게 한 생물 전부(noNaturalSpawn 의 펫 모드 생물 +
         * 펫 뽑기 목록의 생물)를 strictNoWild 처럼 다룬다 — 스폰을 막는 것만으로는 이미 만들어진 지형 · 옮겨 온 지형에 저장돼 있던 것과 지형 생성 때 들어온 것이 남았다.
         * 세계에 들어오는(불러오는) 순간 주인 없는 야생의 것을 지운다. 남는 것은 strictNoWild 와 같다 (기르는 것 · 뽑기 펫 · 스폰 알 · 양동이 · 이름표 · 줄 …).
         */
        public boolean strictAllNoNatural = true;
        /**
         * 3.87 (사용자 11-29 10:10 "마인크래프트 기본 몹들의 스폰률을 살짝 하향"): 한 사람 둘레에 저절로 생기는 몬스터 수 상한의 배율 (1 = 바닐라 70마리, 0.8 = 56마리).
         * 몬스터 칸은 스폰 시도가 남아돌아 늘 상한까지 차므로, 몹마다 확률로 막는 것으로는 둘레의 수가 거의 줄지 않는다 → 상한을 낮춘다.
         * 모드 몹은 이미 modMobKeep 으로 드물어 둘레의 몬스터는 거의 바닐라 몹이다 (모드 몹도 같은 상한을 쓰므로 함께 조금 줄어든다).
         */
        public double monsterCapScale = 0.8;
        /**
         * 3.94.14 (WS-1, 사용자 12-05 00:37 "위더 스켈레톤 처치 시 위더 스켈레톤 머리의 드랍률을 10%정도로 올려줘"): 플레이어가 잡은 위더 스켈레톤이
         * 머리를 떨어뜨릴 확률 (바닐라 0.025) + 약탈 한 단계마다 witherSkullLooting (바닐라 0.01). 바닐라가 머리를 떨어뜨리지 않았을 때만 모자란 만큼 한 번 더 굴려
         * 모두 합쳐 이 확률이 된다 (충전된 크리퍼 · 다른 모드로 떨어진 머리는 그대로). 0.025 이하면 바닐라 그대로.
         */
        public double witherSkullChance = 0.10;
        public double witherSkullLooting = 0.01;

        public JsonObject toJson() {
            JsonObject o = new JsonObject();
            o.addProperty("_설명", "몹 규칙. spawn: 모드 몹(바닐라가 아닌 몹)의 자연 스폰 가운데 modMobKeep 만큼만 남긴다 (0.2 = 약 80% 감소). keepByName: 이름(ID 나 영어 이름)에 그 글이 들어가는 몹의 비율. "
                    + "exempt: 이름에 그 글이 들어가면 줄이지 않는다. exemptMods: 줄이지 않는 모드. 보스·구조물 안·스포너·소환은 언제나 그대로. "
                    + "(3.84: hollow 60%, 난폭한 심연꾼 deepling_brute 5%) "
                    + "questMobsFull (3.90.5): 곁(questMobRadius 칸)에 그 몹을 잡는 퀘스트를 진행 중인 사람이 있으면 그 몹은 줄이지 않는다. "
                    + "drops: 보스가 아닌 몹의 드랍에서 무기·스킬북·인챈트·모드 아이템을 뺀다. bossBanItems (3.94.5): 보스의 드랍에서도 빼는 그 밖의 물건 (기본: Iron's Spells 의 주문 두루마리). bossNoBooks (3.93): 보스의 드랍에서도 인챈트 북과 Epic Fight 스킬북은 뺀다. keepItems: 남길 아이템 ID 또는 '모드ID:*'. 퀘스트가 건네 달라는 아이템은 자동으로 남는다. "
                    + "bossHealth: 최대 체력이 이 이상이면 보스로 본다. extraBosses: 보스로 볼 몹 ID. "
                    + "neverSpawn: 세계에 아예 나오지 않게 할 몹 ID 또는 '모드ID:*' (기본: spmovesets 의 밤 상인 칸딜과 그 수레). "
                    + "noNaturalSpawn (3.84): 저절로는 생기지 않는 몹 — 펫 모드의 생물 (뽑기 펫 · 새끼 · 스폰 알 · 명령어는 그대로). "
                    + "strictNoWild (3.92.1) · strictAllNoNatural (3.94.2): strictNoWild 의 생물과, strictAllNoNatural 이 true 면 noNaturalSpawn · 펫 뽑기의 생물 전부는 이미 세계에 있던 야생의 것도 불러올 때 지운다 (기르는 것 · 뽑기 펫 · 스폰 알 · 양동이로 옮긴 것 · 이름표 붙인 것 · 줄에 묶인 것 · 기르는 것 곁의 새끼는 남음). "
                    + "spawn.monsterCapScale (3.87): 한 사람 둘레에 저절로 생기는 몬스터 수 상한의 배율 (1 = 바닐라 70마리, 0.8 = 56마리 — 바닐라 몹이 약 20% 덜 보임). "
                    + "drops.witherSkullChance · witherSkullLooting (3.94.14): 플레이어가 잡은 위더 스켈레톤이 머리를 떨어뜨릴 확률 + 약탈 한 단계마다 더하는 것 (바닐라 0.025 · 0.01, 기본 0.10 · 0.01). 고친 뒤 /rtshop reload.");
            JsonObject s = new JsonObject();
            s.addProperty("enabled", spawnEnabled);
            s.addProperty("modMobKeep", modMobKeep);
            s.addProperty("monsterCapScale", monsterCapScale);
            JsonObject kb = new JsonObject();
            keepByName.forEach(kb::addProperty);
            s.add("keepByName", kb);
            s.add("exempt", arr(spawnExempt));
            s.add("exemptMods", arr(spawnExemptMods));
            s.addProperty("questMobsFull", questMobsFull);
            s.addProperty("questMobRadius", questMobRadius);
            o.add("spawn", s);
            JsonObject d = new JsonObject();
            d.addProperty("enabled", dropsEnabled);
            d.addProperty("removeWeapons", removeWeapons);
            d.addProperty("removeSkillBooks", removeSkillBooks);
            d.addProperty("removeEnchanted", removeEnchanted);
            d.addProperty("removeModItems", removeModItems);
            d.addProperty("bossNoBooks", bossNoBooks);
            d.add("bossBanItems", arr(bossBanItems));
            d.add("keepItems", arr(keepItems));
            d.addProperty("witherSkullChance", witherSkullChance);
            d.addProperty("witherSkullLooting", witherSkullLooting);
            o.add("drops", d);
            o.addProperty("bossHealth", bossHealth);
            o.add("extraBosses", arr(extraBosses));
            o.add("neverSpawn", arr(neverSpawn));
            o.add("noNaturalSpawn", arr(noNaturalSpawn));
            o.addProperty("petPoolNoNaturalSpawn", petPoolNoNaturalSpawn);
            o.add("strictNoWild", arr(strictNoWild));
            o.addProperty("strictAllNoNatural", strictAllNoNatural);
            return o;
        }
    }

    private static JsonArray arr(List<String> l) {
        JsonArray a = new JsonArray();
        l.forEach(a::add);
        return a;
    }

    private static void list(JsonObject o, String k, List<String> into) {
        if (!o.has(k) || !o.get(k).isJsonArray()) return;
        into.clear();
        o.getAsJsonArray(k).forEach(e -> into.add(e.getAsString()));
    }

    /** 3.84: 펫 모드 — 햄스터, Critters and Companions, 작은 용, Fantasy Mounts 의 탈것(뽑기의 펫 묶음에 오르는 생물). */
    public static final List<String> PET_MODS_384 = List.of("adorablehamsterpets:*", "crittersandcompanions:*", "rpg_companions_tiny_dragons:*",
            "fantasy:*", "fantasymounts:*");

    public static Config fresh() {
        Config c = new Config();
        c.keepByName.put("lycanth", 0.1);
        // 3.84 (사용자 11-29 "hollow 스폰률 조금 줄이기" → 60%, "난폭한 심연꾼의 스폰률 낮추기" → 5%): 예전에는 hollow 를 줄이지 않았다 (spawnExempt)
        c.keepByName.put("hollow", 0.6);
        c.keepByName.put("deepling_brute", 0.05);
        c.keepItems.add("rtshop:*");
        c.neverSpawn.add("spmovesets:vendedor_nocturno");   // 3.81: 밤 상인 칸딜 (사용자 11-28 16:18 "spmovesets 모드의 상인이 스폰되지 않게")
        c.neverSpawn.add("spmovesets:carro_vendedor");      // 그 수레 (수레가 먼저 들어가야 상인이 오므로 수레만 막아도 오지 않음)
        c.noNaturalSpawn.addAll(PET_MODS_384);
        return c;
    }

    private static Config config;

    public static Path path() {
        return FMLPaths.CONFIGDIR.get().resolve("rtshop").resolve("mob_rules.json");
    }

    public static synchronized Config get() {
        if (config == null) config = load();
        return config;
    }

    public static synchronized void reload() {
        config = load();
        questItems = null;
    }

    public static synchronized void setForTest(Config c) {
        config = c;
        questItems = null;
    }

    private static Config load() {
        Config c = fresh();
        Path p = path();
        try {
            if (Files.exists(p)) {
                JsonObject o = JsonParser.parseString(Files.readString(p, StandardCharsets.UTF_8)).getAsJsonObject();
                if (o.has("spawn")) {
                    JsonObject s = o.getAsJsonObject("spawn");
                    if (s.has("enabled")) c.spawnEnabled = s.get("enabled").getAsBoolean();
                    if (s.has("modMobKeep")) c.modMobKeep = Math.max(0, Math.min(1, s.get("modMobKeep").getAsDouble()));
                    if (s.has("monsterCapScale")) c.monsterCapScale = Math.max(0.1, Math.min(2, s.get("monsterCapScale").getAsDouble()));
                    if (s.has("keepByName")) {
                        c.keepByName.clear();
                        s.getAsJsonObject("keepByName").entrySet().forEach(e -> c.keepByName.put(e.getKey().toLowerCase(Locale.ROOT), Math.max(0, Math.min(1, e.getValue().getAsDouble()))));
                    }
                    list(s, "exempt", c.spawnExempt);
                    list(s, "exemptMods", c.spawnExemptMods);
                    if (s.has("questMobsFull")) c.questMobsFull = s.get("questMobsFull").getAsBoolean();
                    if (s.has("questMobRadius")) c.questMobRadius = Math.max(16, Math.min(512, s.get("questMobRadius").getAsInt()));
                }
                if (o.has("drops")) {
                    JsonObject d = o.getAsJsonObject("drops");
                    if (d.has("enabled")) c.dropsEnabled = d.get("enabled").getAsBoolean();
                    if (d.has("removeWeapons")) c.removeWeapons = d.get("removeWeapons").getAsBoolean();
                    if (d.has("removeSkillBooks")) c.removeSkillBooks = d.get("removeSkillBooks").getAsBoolean();
                    if (d.has("removeEnchanted")) c.removeEnchanted = d.get("removeEnchanted").getAsBoolean();
                    if (d.has("removeModItems")) c.removeModItems = d.get("removeModItems").getAsBoolean();
                    if (d.has("bossNoBooks")) c.bossNoBooks = d.get("bossNoBooks").getAsBoolean();
                    list(d, "bossBanItems", c.bossBanItems);
                    list(d, "keepItems", c.keepItems);
                    if (d.has("witherSkullChance")) c.witherSkullChance = Math.max(0, Math.min(1, d.get("witherSkullChance").getAsDouble()));
                    if (d.has("witherSkullLooting")) c.witherSkullLooting = Math.max(0, Math.min(1, d.get("witherSkullLooting").getAsDouble()));
                }
                if (o.has("bossHealth")) c.bossHealth = Math.max(0, o.get("bossHealth").getAsDouble());
                list(o, "extraBosses", c.extraBosses);
                list(o, "neverSpawn", c.neverSpawn);
                list(o, "noNaturalSpawn", c.noNaturalSpawn);
                if (o.has("petPoolNoNaturalSpawn")) c.petPoolNoNaturalSpawn = o.get("petPoolNoNaturalSpawn").getAsBoolean();
                if (o.has("strictNoWild")) {
                    c.strictNoWild.clear();
                    list(o, "strictNoWild", c.strictNoWild);
                }
                if (o.has("strictAllNoNatural")) c.strictAllNoNatural = o.get("strictAllNoNatural").getAsBoolean();
                if (!o.has("noNaturalSpawn")) {
                    // 3.84 앞의 파일: hollow 는 줄이지 않던 것(exempt)에서 빼고 60% 로, 난폭한 심연꾼은 5% 로 (운영자가 적은 다른 줄은 그대로)
                    c.spawnExempt.removeIf(x -> x.trim().equalsIgnoreCase("hollow"));
                    c.keepByName.putIfAbsent("hollow", 0.6);
                    c.keepByName.putIfAbsent("deepling_brute", 0.05);
                }
                boolean noCap = !o.has("spawn") || !o.getAsJsonObject("spawn").has("monsterCapScale");
                if (!o.has("neverSpawn") || !o.has("noNaturalSpawn") || noCap || !o.has("petPoolNoNaturalSpawn") || !o.has("strictNoWild") || !o.has("strictAllNoNatural")
                        || !(o.has("drops") && o.getAsJsonObject("drops").has("bossBanItems"))
                        || !(o.has("drops") && o.getAsJsonObject("drops").has("witherSkullChance"))) {
                    // 3.81 앞의 파일: 기본 neverSpawn 을 더해 다시 쓴다 (다른 값은 읽은 그대로). 3.84 앞의 파일: 기본 noNaturalSpawn 도. 3.87 앞의 파일: monsterCapScale 칸
                    Files.writeString(p, new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create().toJson(c.toJson()), StandardCharsets.UTF_8);
                }
            } else {
                Files.createDirectories(p.getParent());
                Files.writeString(p, new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create().toJson(c.toJson()), StandardCharsets.UTF_8);
            }
        } catch (Exception e) {
            RtShop.LOGGER.error("[rtshop] mob_rules.json 을 읽지 못했습니다: {}", e.getMessage());
        }
        applyMonsterCap(c.monsterCapScale);
        return c;
    }

    // ------------------------------------------------------------------ 몬스터 수 상한 (3.87)

    /** MobCategory 의 상한 칸 (이름 대신: 모든 칸에서 getMaxInstancesPerChunk 와 값이 같은 int 칸). */
    private static java.lang.reflect.Field maxField;
    /** 처음 읽은 몬스터 상한 (바닐라 70). */
    private static int baseMonsterMax = -1;

    /** 몬스터 칸의 상한을 처음 값 × scale 로 바꾸고, 바뀐 상한을 돌려준다 (못 바꾸면 -1). 바닐라의 둘레 상한 계산(LocalMobCapCalculator)도 이 값을 쓴다. */
    public static synchronized int applyMonsterCap(double scale) {
        try {
            if (maxField == null) {
                for (java.lang.reflect.Field f : net.minecraft.world.entity.MobCategory.class.getDeclaredFields()) {
                    if (java.lang.reflect.Modifier.isStatic(f.getModifiers()) || f.getType() != int.class) continue;
                    f.setAccessible(true);
                    boolean same = true;
                    for (net.minecraft.world.entity.MobCategory mc : net.minecraft.world.entity.MobCategory.values()) {
                        if (f.getInt(mc) != mc.getMaxInstancesPerChunk()) {
                            same = false;
                            break;
                        }
                    }
                    if (same) {
                        maxField = f;
                        break;
                    }
                }
                if (maxField == null) {
                    RtShop.LOGGER.warn("[rtshop] 몬스터 수 상한 칸을 찾지 못해 바꾸지 않습니다");
                    return -1;
                }
                baseMonsterMax = net.minecraft.world.entity.MobCategory.MONSTER.getMaxInstancesPerChunk();
            }
            int want = Math.max(1, (int) Math.round(baseMonsterMax * scale));
            if (net.minecraft.world.entity.MobCategory.MONSTER.getMaxInstancesPerChunk() != want) {
                maxField.setInt(net.minecraft.world.entity.MobCategory.MONSTER, want);
                RtShop.LOGGER.info("[rtshop] 몬스터 수 상한 {} → {} (mob_rules.json 의 spawn.monsterCapScale {})", baseMonsterMax,
                        net.minecraft.world.entity.MobCategory.MONSTER.getMaxInstancesPerChunk(), scale);
            }
            return net.minecraft.world.entity.MobCategory.MONSTER.getMaxInstancesPerChunk();
        } catch (Throwable t) {
            RtShop.LOGGER.warn("[rtshop] 몬스터 수 상한을 바꾸지 못했습니다: {}", t.toString());
            return -1;
        }
    }

    // ------------------------------------------------------------------ 아예 나오지 않는 몹 (3.81)

    /** 이 몹은 저절로 생기지 않는가 (mob_rules.json 의 noNaturalSpawn, 3.84). */
    public static boolean noNaturalSpawn(EntityType<?> type) {
        List<String> l = get().noNaturalSpawn;
        ResourceLocation id = ForgeRegistries.ENTITY_TYPES.getKey(type);
        if (id == null) return false;
        if (l.contains(id.toString()) || l.contains(id.getNamespace() + ":*")) return true;
        return get().petPoolNoNaturalSpawn && petPool().contains(id.toString());
    }

    /** 점검용: strictNoWild 로 막은 수. */
    public static int strictBlockedForTest;
    public static final String SPAWN_OK = "rtshop_spawn_ok";

    public static boolean strict(EntityType<?> type) {
        Config c = get();
        List<String> l = c.strictNoWild;
        ResourceLocation id = ForgeRegistries.ENTITY_TYPES.getKey(type);
        if (id == null) return false;
        if (!l.isEmpty() && (l.contains(id.toString()) || l.contains(id.getNamespace() + ":*"))) return true;
        return c.strictAllNoNatural && noNaturalSpawn(type);   // 3.94.2 (OT-1): 저절로 생기지 않게 한 생물 전부
    }

    /** 이 생물은 야생이 아닌 길로 왔는가 (strictNoWild 가 들여보내는 것). */
    public static boolean strictAllowed(net.minecraft.world.entity.Mob m) {
        if (m.getPersistentData().getBoolean(SPAWN_OK) || m.hasCustomName() && !com.rtshop.compat.TavernDrinks.grummOnly(m) || m.isNoAi() || m.isPassenger() || m.isVehicle() || m.isLeashed()) return true;
        if (m instanceof net.minecraft.world.entity.animal.Bucketable b && b.fromBucket()) return true;   // 양동이로 옮겨 풀어 준 것
        for (String t : m.getTags()) if (t.startsWith("rtshop")) return true;
        if (strictOwned(m)) return true;
        // 3.94.1 (HS-1): 새끼라고 그냥 두지 않는다 (야생의 새끼가 그대로 자랐다) — 주인 있는 같은 종 곁에서 태어난 새끼만 남기고, 다 커서도 남도록 표시한다
        if (m.isBaby() && nearOwned(m)) {
            m.getPersistentData().putBoolean(SPAWN_OK, true);
            return true;
        }
        return false;
    }

    private static boolean strictOwned(net.minecraft.world.entity.Mob m) {
        if (m instanceof net.minecraft.world.entity.OwnableEntity o && o.getOwnerUUID() != null) return true;
        return m instanceof net.minecraft.world.entity.TamableAnimal t && t.isTame();
    }

    private static boolean nearOwned(net.minecraft.world.entity.Mob m) {
        try {
            return !m.level().getEntitiesOfClass(net.minecraft.world.entity.Mob.class, m.getBoundingBox().inflate(12),
                    x -> x != m && x.isAlive() && x.getType() == m.getType() && strictOwned(x)).isEmpty();
        } catch (Throwable t) {
            return true;   // 알 수 없으면 지우지 않는다
        }
    }

    /** 3.94.1 (HS-1): 사람이 기르는 것끼리 낳은 새끼는 야생이 아니다 (그 모드가 새끼를 주인 없이 태어나게 해 두었어도). */
    @SubscribeEvent
    public static void onStrictBaby(net.minecraftforge.event.entity.living.BabyEntitySpawnEvent event) {
        try {
            onStrictBaby$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("MobRules.onStrictBaby", rtshop$t);
        }
    }

    private static void onStrictBaby$safe(net.minecraftforge.event.entity.living.BabyEntitySpawnEvent event) {
        try {
            net.minecraft.world.entity.AgeableMob child = event.getChild();
            if (child == null || !strict(child.getType())) return;
            if (event.getCausedByPlayer() != null || strictOwned(event.getParentA()) || strictOwned(event.getParentB())) child.getPersistentData().putBoolean(SPAWN_OK, true);
        } catch (Throwable ignored) {
        }
    }

    private static final List<net.minecraft.world.entity.Mob> STRICT_PENDING = new java.util.concurrent.CopyOnWriteArrayList<>();

    /**
     * 3.92.1 (M-1): strictNoWild 의 생물이 세계에 새로 들어오는 순간.
     * 3.94.1 (HS-1, 사용자 12-01 23:15 "햄스터도 아직 그대로 스폰돼. 제대로 막아줘"): 저장돼 있던 것을 불러올 때도 본다 — 지형이 만들어질 때 모드가 넣은 것은
     * 「디스크에서 불러온 것」으로 들어오고(addWorldGenChunkEntities), 3.92.1 앞에 이미 생겨 있던 야생의 것 · 옮겨 온 지형에 들어 있던 것도 그렇다.
     * TamableAnimal 이 아니어도 Mob 이면 본다 (그 모드의 숨바꼭질 · 던지기용 보조 엔티티는 Mob 이 아니라 건드리지 않는다).
     * 그 자리에서 막지 않고 잠깐(5틱) 뒤에 다시 본다 — 그 모드가 펫을 다시 만들어 내면서(던졌다 받기 · 어깨에서 내려놓기 · 숨바꼭질) 주인을 조금 늦게 적어도
     * 사람의 펫이 사라지지 않게. 그때도 주인이 없고 야생이면 지운다 (떨어뜨리는 것 없이).
     */
    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onStrictJoin(net.minecraftforge.event.entity.EntityJoinLevelEvent event) {
        try {
            onStrictJoin$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("MobRules.onStrictJoin", rtshop$t);
        }
    }

    private static void onStrictJoin$safe(net.minecraftforge.event.entity.EntityJoinLevelEvent event) {
        try {
            // 3.94.2 (OT-1): 동물(Animal)만이 아니라 물속 생물(잉어 · 문어 …)도 — 햄스터 모드의 숨바꼭질 · 던지기용 보조 엔티티는 Mob 이 아니라 여전히 건드리지 않는다
            if (event.getLevel().isClientSide() || !(event.getEntity() instanceof net.minecraft.world.entity.Mob m)) return;
            if (!strict(m.getType()) || strictAllowed(m)) return;
            STRICT_PENDING.add(m);
        } catch (Throwable ignored) {
        }
    }

    @SubscribeEvent
    public static void onStrictTick(net.minecraftforge.event.TickEvent.ServerTickEvent event) {
        try {
            onStrictTick$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("MobRules.onStrictTick", rtshop$t);
        }
    }

    private static void onStrictTick$safe(net.minecraftforge.event.TickEvent.ServerTickEvent event) {
        if (event.phase != net.minecraftforge.event.TickEvent.Phase.END || STRICT_PENDING.isEmpty()) return;
        strictSweep(5);
    }

    /** 기다리던 것 가운데 minAge 틱이 지난 것을 다시 보고, 여전히 야생이면 지운다. 지운 수. */
    public static int strictSweep(int minAge) {
        int n = 0;
        for (net.minecraft.world.entity.Mob m : STRICT_PENDING) {
            try {
                if (m.isAlive() && !m.isRemoved() && m.tickCount < minAge) continue;
                STRICT_PENDING.remove(m);
                if (!m.isAlive() || m.isRemoved() || !strict(m.getType()) || strictAllowed(m)) continue;
                m.ejectPassengers();
                m.discard();
                strictBlockedForTest++;
                n++;
            } catch (Throwable t) {
                STRICT_PENDING.remove(m);
            }
        }
        return n;
    }

    private static volatile java.util.Set<String> petPool = java.util.Set.of();
    private static volatile Object petPoolOf;
    private static volatile int petPoolSize = -1;

    /** 3.92.0 (L-2): 펫 뽑기 목록에 든 생물의 ID (뽑기 설정이 바뀌면 다시 센다). */
    public static java.util.Set<String> petPool() {
        try {
            com.rtshop.gacha.GachaConfig g = com.rtshop.gacha.GachaConfig.get();
            List<com.rtshop.gacha.GachaConfig.Entry> pool = g.pool("pet");
            if (g != petPoolOf || pool.size() != petPoolSize) {
                java.util.Set<String> ids = new java.util.HashSet<>();
                for (com.rtshop.gacha.GachaConfig.Entry e : new ArrayList<>(pool)) if (e.entity != null && !e.entity.isBlank()) ids.add(e.entity.trim());
                petPool = ids;
                petPoolOf = g;
                petPoolSize = pool.size();
            }
        } catch (Throwable ignored) {
        }
        return petPool;
    }

    /** 저절로 생기는 방식인가 (자연 · 지형이 만들어질 때 · 구조물 · 무리 · 순찰 · 행사). */
    public static boolean naturalWay(MobSpawnType t) {
        return t == MobSpawnType.NATURAL || t == MobSpawnType.CHUNK_GENERATION || t == MobSpawnType.STRUCTURE || t == MobSpawnType.PATROL
                || t == MobSpawnType.EVENT || t == MobSpawnType.REINFORCEMENT || t == MobSpawnType.JOCKEY;
    }

    /** 점검용: noNaturalSpawn 으로 막은 수. */
    public static int petSpawnBlockedForTest;

    /** 이 몹은 세계에 들어오지 못하는가 (mob_rules.json 의 neverSpawn). */
    public static boolean neverSpawn(EntityType<?> type) {
        List<String> l = get().neverSpawn;
        if (l.isEmpty()) return false;
        ResourceLocation id = ForgeRegistries.ENTITY_TYPES.getKey(type);
        return id != null && (l.contains(id.toString()) || l.contains(id.getNamespace() + ":*"));
    }

    private static final java.util.Set<String> NEVER_LOGGED = java.util.concurrent.ConcurrentHashMap.newKeySet();
    /** 점검용: 막은 수. */
    public static volatile int neverBlockedForTest;

    /** 생기려는 순간(소환 · 자연 스폰 · 모드의 등장) 막고, 저장돼 있던 것은 청크를 불러올 때 넣지 않아 지워진다. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onJoin(net.minecraftforge.event.entity.EntityJoinLevelEvent event) {
        try {
            onJoin$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("MobRules.onJoin", rtshop$t);
        }
    }

    private static void onJoin$safe(net.minecraftforge.event.entity.EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide() || !neverSpawn(event.getEntity().getType())) return;
        event.setCanceled(true);
        neverBlockedForTest++;
        String id = String.valueOf(ForgeRegistries.ENTITY_TYPES.getKey(event.getEntity().getType()));
        if (NEVER_LOGGED.add(id)) {
            RtShop.LOGGER.info("[rtshop] {} 은(는) mob_rules.json 의 neverSpawn 이라 세계에 넣지 않습니다 ({})", id,
                    event.loadedFromDisk() ? "저장돼 있던 것을 지움" : "새로 생기려던 것");
        }
    }

    // ------------------------------------------------------------------ 보스인가

    public static boolean boss(Entity e) {
        if (!(e instanceof LivingEntity l)) return false;
        if (BossCredit.isBoss(l) || l.getType().is(Tags.EntityTypes.BOSSES)) return true;
        Config c = get();
        if (c.extraBosses.contains(BossCredit.id(l))) return true;
        return c.bossHealth > 0 && l.getMaxHealth() >= c.bossHealth;
    }

    // ------------------------------------------------------------------ 자연 스폰

    /** 이 종류의 몹이 자연 스폰될 때 남는 비율 (1 = 그대로). */
    public static double keepChance(EntityType<?> type) {
        Config c = get();
        ResourceLocation id = ForgeRegistries.ENTITY_TYPES.getKey(type);
        if (!c.spawnEnabled || id == null || id.getNamespace().equals("minecraft") || id.getNamespace().equals(RtShop.MODID)) return 1;
        if (c.spawnExemptMods.contains(id.getNamespace())) return 1;
        String name = (id + " " + type.getDescription().getString()).toLowerCase(Locale.ROOT);
        for (String ex : c.spawnExempt) if (!ex.isBlank() && name.contains(ex.toLowerCase(Locale.ROOT))) return 1;
        if (type.is(Tags.EntityTypes.BOSSES) || com.rtshop.party.PartyConfig.get().bosses.contains(id.toString())
                || com.rtshop.party.PartyConfig.get().arenaBosses.contains(id.toString()) || c.extraBosses.contains(id.toString())) return 1;
        for (Map.Entry<String, Double> e : c.keepByName.entrySet()) if (name.contains(e.getKey())) return e.getValue();
        return c.modMobKeep;
    }

    /** 점검용: "이 사람이 이 몹을 잡는 퀘스트를 진행 중인가" 를 바꿔 끼운다. */
    public static java.util.function.BiPredicate<net.minecraft.server.level.ServerPlayer, String> questWantsHook = com.rtshop.story.StoryArena::questWants;

    /** 3.90.5: 이 몹 곁(questMobRadius 칸)에 그것을 잡는 퀘스트(KILL 목표)를 진행 중인 사람이 있는가. */
    public static boolean questWanted(Entity e, java.util.Collection<? extends net.minecraft.server.level.ServerPlayer> players) {
        Config c = get();
        if (!c.questMobsFull || players == null || players.isEmpty()) return false;
        String id = BossCredit.id(e);
        double r = c.questMobRadius;
        for (net.minecraft.server.level.ServerPlayer p : players) {
            if (p.isSpectator() || p.level() != e.level() || p.distanceToSqr(e) > r * r) continue;
            if (questWantsHook.test(p, id)) return true;
        }
        return false;
    }

    /** 점검용: 굴림을 정한다 (음수 = 진짜 무작위). */
    public static double testRoll = -1;

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onSpawn(MobSpawnEvent.FinalizeSpawn event) {
        try {
            onSpawn$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("MobRules.onSpawn", rtshop$t);
        }
    }

    private static void onSpawn$safe(MobSpawnEvent.FinalizeSpawn event) {
        try {
            MobSpawnType t = event.getSpawnType();
            if (!naturalWay(t) && strict(event.getEntity().getType())) event.getEntity().getPersistentData().putBoolean(SPAWN_OK, true);   // 3.92.1: 스폰 알 · 명령어 · 번식 …
            if (naturalWay(t) && noNaturalSpawn(event.getEntity().getType())) {   // 3.84: 펫 모드의 생물은 저절로 생기지 않는다
                event.setSpawnCancelled(true);
                petSpawnBlockedForTest++;
                return;
            }
            if (t != MobSpawnType.NATURAL && t != MobSpawnType.CHUNK_GENERATION && t != MobSpawnType.REINFORCEMENT) return;
            double keep = keepChance(event.getEntity().getType());
            if (keep >= 1) return;
            if (event.getLevel() instanceof ServerLevel sl && sl.structureManager().hasAnyStructureAt(event.getEntity().blockPosition())) return; // 구조물 안은 그대로
            if (event.getLevel() instanceof ServerLevel ql && questWanted(event.getEntity(), ql.players())) return; // 3.90.5: 곁의 누군가가 퀘스트로 잡아야 하는 몹은 그대로
            double r = testRoll >= 0 ? testRoll : event.getEntity().getRandom().nextDouble();
            if (r >= keep) {
                event.setSpawnCancelled(true);
            }
        } catch (Throwable ignored) {
        }
    }

    // ------------------------------------------------------------------ 드랍

    private static Set<String> questItems;
    private static Object questItemsOf;

    /** 3.92.0: 퀘스트가 건네 달라고 하는 아이템인가 (야생의 상자 규칙도 본다). */
    public static boolean questItem(String itemId) {
        return questItems().contains(itemId);
    }

    /** 퀘스트가 건네 달라고 하는 아이템 (몹이 떨어뜨려도 남겨 둔다). 퀘스트를 다시 읽으면 다시 센다 (3.92.0). */
    private static synchronized Set<String> questItems() {
        Object now = com.rtshop.quest.QuestManager.loaded();
        if (questItems == null || questItemsOf != now) {
            questItemsOf = now;
            Set<String> out = new HashSet<>();
            try {
                for (com.rtshop.quest.QuestDef q : com.rtshop.quest.QuestManager.loaded().quests.values()) {
                    for (com.rtshop.quest.QuestDef.Objective ob : q.objectives) {
                        if (ob.type == com.rtshop.quest.QuestDef.Type.DELIVER && !ob.target.startsWith("#")) out.add(ob.target);
                    }
                }
            } catch (Throwable ignored) {
            }
            questItems = out;
        }
        return questItems;
    }

    private static boolean weapon(ItemStack s) {
        return s.getItem() instanceof SwordItem || s.getItem() instanceof net.minecraft.world.item.AxeItem || s.getItem() instanceof BowItem || s.getItem() instanceof CrossbowItem || s.getItem() instanceof TridentItem
                || com.rtshop.compat.EfWeapons.capability(s) != null && !(s.getItem() instanceof net.minecraft.world.item.DiggerItem) && !s.isEdible()
                && s.getMaxStackSize() == 1 && !(s.getItem() instanceof net.minecraft.world.item.ArmorItem) && !(s.getItem() instanceof net.minecraft.world.item.ShieldItem);
    }

    /** 3.93.0: 보스도 떨어뜨리지 않는 책인가 (인챈트 북 · Epic Fight 스킬북). drops.bossNoBooks 가 꺼져 있으면 언제나 false. */
    public static boolean bossBook(ItemStack s) {
        if (s.isEmpty() || !get().bossNoBooks) return false;
        if (s.getItem() instanceof EnchantedBookItem) return true;
        ResourceLocation id = ForgeRegistries.ITEMS.getKey(s.getItem());
        if (id == null) return false;
        if (id.toString().equals(com.rtshop.magic.MagicSkills.BOOK)) return true;
        List<String> ban = get().bossBanItems;   // 3.94.5 (DK-1): 주문 두루마리
        return ban.contains(id.toString()) || ban.contains(id.getNamespace() + ":*");
    }

    /** 보스가 아닌 몹이 이 물건을 떨어뜨려도 되는가. */
    public static boolean dropAllowed(ItemStack s) {
        Config c = get();
        if (s.isEmpty() || !c.dropsEnabled) return true;
        ResourceLocation id = ForgeRegistries.ITEMS.getKey(s.getItem());
        if (id == null) return true;
        if (c.keepItems.contains(id.toString()) || c.keepItems.contains(id.getNamespace() + ":*")) return true;
        if (ItemPolicy.lootSpared(s)) return true; // 자연 드랍으로 주기로 한 것 (잉크)
        if (c.removeSkillBooks && id.toString().equals(com.rtshop.magic.MagicSkills.BOOK)) return false;
        if (c.removeEnchanted && (s.getItem() instanceof EnchantedBookItem || s.isEnchanted())) return false;
        if (c.removeWeapons && weapon(s)) return false;
        // 모드 아이템: 퀘스트가 건네 달라는 재료만은 남긴다 (무기·인챈트 물건은 퀘스트에 쓰여도 몹이 떨어뜨리지 않는다)
        if (c.removeModItems && !id.getNamespace().equals("minecraft")) return questItems().contains(id.toString());
        return true;
    }

    /** 몹이 주워서 들고 있던 물건 (플레이어가 떨어뜨린 것): 죽을 때 반드시 떨어지는 것이므로 지우지 않는다. */
    private static final Map<Entity, List<ItemStack>> PICKED = new java.util.WeakHashMap<>();

    /** 주운 물건의 목록: 떨어질 확률이 100% 를 넘게 적힌 칸(몹이 주운 것의 표시)의 물건들. */
    public static List<ItemStack> pickedUp(net.minecraft.world.entity.Mob m) {
        List<ItemStack> out = new ArrayList<>();
        try {
            net.minecraft.nbt.CompoundTag tag = m.saveWithoutId(new net.minecraft.nbt.CompoundTag());
            net.minecraft.nbt.ListTag hands = tag.getList("HandDropChances", net.minecraft.nbt.Tag.TAG_FLOAT), armor = tag.getList("ArmorDropChances", net.minecraft.nbt.Tag.TAG_FLOAT);
            net.minecraft.world.entity.EquipmentSlot[] hs = {net.minecraft.world.entity.EquipmentSlot.MAINHAND, net.minecraft.world.entity.EquipmentSlot.OFFHAND};
            net.minecraft.world.entity.EquipmentSlot[] as = {net.minecraft.world.entity.EquipmentSlot.FEET, net.minecraft.world.entity.EquipmentSlot.LEGS,
                    net.minecraft.world.entity.EquipmentSlot.CHEST, net.minecraft.world.entity.EquipmentSlot.HEAD};
            for (int i = 0; i < hs.length && i < hands.size(); i++) if (hands.getFloat(i) > 1F && !m.getItemBySlot(hs[i]).isEmpty()) out.add(m.getItemBySlot(hs[i]).copy());
            for (int i = 0; i < as.length && i < armor.size(); i++) if (armor.getFloat(i) > 1F && !m.getItemBySlot(as[i]).isEmpty()) out.add(m.getItemBySlot(as[i]).copy());
        } catch (Throwable ignored) {
        }
        return out;
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDeath(net.minecraftforge.event.entity.living.LivingDeathEvent event) {
        try {
            onDeath$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("MobRules.onDeath", rtshop$t);
        }
    }

    private static void onDeath$safe(net.minecraftforge.event.entity.living.LivingDeathEvent event) {
        if (event.getEntity() instanceof net.minecraft.world.entity.Mob m && !m.level().isClientSide() && get().dropsEnabled) {
            List<ItemStack> held = pickedUp(m);
            if (!held.isEmpty()) {
                synchronized (PICKED) {
                    PICKED.put(m, held);
                }
            }
        }
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onDrops(LivingDropsEvent event) {
        try {
            onDrops$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("MobRules.onDrops", rtshop$t);
        }
    }

    private static void onDrops$safe(LivingDropsEvent event) {
        net.minecraft.world.entity.item.ItemEntity scroll = null;
        try {
            LivingEntity e0 = event.getEntity();
            if (!e0.level().isClientSide() && !(e0 instanceof Player) && !com.rtshop.shop.NpcGuard.isNpc(e0)) {
                // 3.85 (사용자 11-29 M-60 → 추천): 주문 쓰는 몹은 낮은 확률로 낮은 등급 주문서 (아래 드롭 정리 뒤에 더한다)
                scroll = com.rtshop.shop.MagicShop.casterDrop(e0, event.getSource().getEntity());
            }
        } catch (Throwable ignored) {
        }
        try {
            dropsCleanup(event);
        } finally {
            if (scroll != null) event.getDrops().add(scroll);
        }
        try {
            witherSkull(event);
        } catch (Throwable ignored) {
        }
    }

    // ------------------------------------------------------------------ 3.94.14 (WS-1) 위더 스켈레톤 머리

    /** 바닐라 전리품표 (minecraft:entities/wither_skeleton): 플레이어가 잡으면 2.5% + 약탈 한 단계마다 1%. */
    public static final double VANILLA_SKULL = 0.025, VANILLA_SKULL_LOOTING = 0.01;
    /** 점검용: 0 이상이면 굴림 대신 이 값. */
    public static double skullRollForTest = -1;
    public static int witherSkullsAdded;

    /** 바닐라가 머리를 떨어뜨리지 않았을 때 더 굴릴 확률 — 모두 합쳐 target 이 되게: vanilla + (1 − vanilla) × p = target. */
    public static double witherSkullExtra(double target, double vanilla) {
        if (target <= vanilla || vanilla >= 1) return 0;
        return Math.min(1, (target - vanilla) / (1 - vanilla));
    }

    /** 플레이어가 잡은(바닐라와 같게: 최근에 플레이어에게 맞은) 위더 스켈레톤: 머리가 아직 없으면 모자란 확률만큼 한 번 더 굴려 하나 더한다. */
    public static void witherSkull(LivingDropsEvent event) {
        LivingEntity e = event.getEntity();
        if (e.level().isClientSide() || e.getType() != EntityType.WITHER_SKELETON || !event.isRecentlyHit()) return;
        if (!e.level().getGameRules().getBoolean(net.minecraft.world.level.GameRules.RULE_DOMOBLOOT)) return;
        Config c = get();
        int looting = Math.max(0, event.getLootingLevel());
        double vanilla = Math.min(1, VANILLA_SKULL + VANILLA_SKULL_LOOTING * looting);
        double extra = witherSkullExtra(Math.min(1, c.witherSkullChance + c.witherSkullLooting * looting), vanilla);
        if (extra <= 0) return;
        for (net.minecraft.world.entity.item.ItemEntity d : event.getDrops()) {
            if (d.getItem().is(net.minecraft.world.item.Items.WITHER_SKELETON_SKULL)) return;   // 이미 떨어짐 (바닐라 · 크리퍼 · 다른 모드)
        }
        double roll = skullRollForTest >= 0 ? skullRollForTest : e.getRandom().nextDouble();
        if (roll >= extra) return;
        net.minecraft.world.entity.item.ItemEntity it = new net.minecraft.world.entity.item.ItemEntity(e.level(), e.getX(), e.getY(), e.getZ(),
                new ItemStack(net.minecraft.world.item.Items.WITHER_SKELETON_SKULL));
        it.setDefaultPickUpDelay();
        event.getDrops().add(it);
        witherSkullsAdded++;
    }

    /** 점검용: 보스의 드랍에서 뺀 책의 수. */
    public static int bossBooksRemovedForTest;

    /** 4.10.6: 보스가 떨어뜨리는 것 가운데 인챈트가 붙은 장비는 인챈트만 뗀다 (보스가 주운 사람의 물건 · RT Shop 의 물건 · lootAllow 는 그대로). 뗀 수. */
    public static int bossEnchantStrip(java.util.Collection<net.minecraft.world.entity.item.ItemEntity> drops, List<ItemStack> picked) {
        ItemPolicy.Config c = ItemPolicy.get();
        if (!c.enabled || !c.noEnchantedSources) return 0;
        int n = 0;
        for (net.minecraft.world.entity.item.ItemEntity d : drops) {
            ItemStack st = d.getItem();
            if (!st.isEnchanted() || ItemPolicy.lootKeepsEnchant(st) || picked.stream().anyMatch(h -> ItemStack.isSameItemSameTags(h, st))) continue;
            ItemStack plain = st.copy();
            LootRules.stripEnchant(plain);
            d.setItem(plain);
            n++;
        }
        return n;
    }

    private static void dropsCleanup(LivingDropsEvent event) {
        try {
            LivingEntity e = event.getEntity();
            if (e.level().isClientSide() || e instanceof Player || com.rtshop.shop.NpcGuard.isNpc(e)) return;
            boolean isBoss = boss(e);
            try {
                ItemPolicy.mobDrops(e, isBoss, event.getSource().getEntity(), event.getDrops());
            } catch (Throwable ignored) {
            }
            // 3.65.0: 터무니없이 센 장비(Arcane Vortex 등)는 보스가 코드로 직접 떨어뜨려도 뺀다 (전리품표가 아닌 길)
            event.getDrops().removeIf(d -> ItemPolicy.extreme(d.getItem()));
            // 3.68.1: 전리품 금지 목록의 물건(Better Nether 등)은 몹이 전리품표가 아닌 코드로 떨어뜨려도 뺀다. 몹이 주운 물건(플레이어의 것)은 그대로.
            List<ItemStack> picked0;
            synchronized (PICKED) {
                picked0 = PICKED.get(e);
            }
            final List<ItemStack> pickedNow = picked0 == null ? List.of() : picked0;
            event.getDrops().removeIf(d -> ItemPolicy.lootListed(d.getItem()) && pickedNow.stream().noneMatch(h -> ItemStack.isSameItemSameTags(h, d.getItem())));
            // 3.93.0: 보스도 인챈트 북 · 스킬북은 떨어뜨리지 않는다 (전리품표든 코드든). 몹이 주운 물건(플레이어의 것)은 그대로.
            if (isBoss) {
                int before = event.getDrops().size();
                event.getDrops().removeIf(d -> bossBook(d.getItem()) && pickedNow.stream().noneMatch(h -> ItemStack.isSameItemSameTags(h, d.getItem())));
                bossBooksRemovedForTest += before - event.getDrops().size();
            }
            if (isBoss) bossEnchantStrip(event.getDrops(), pickedNow);   // 4.10.6: 보스가 코드로 떨어뜨리는 장비도 인챈트는 떼고 준다
            if (!get().dropsEnabled || isBoss) return;
            List<ItemStack> held;
            synchronized (PICKED) {
                held = PICKED.remove(e);
            }
            final List<ItemStack> mine = held == null ? List.of() : held;
            event.getDrops().removeIf(d -> !dropAllowed(d.getItem()) && mine.stream().noneMatch(h -> ItemStack.isSameItemSameTags(h, d.getItem())));
        } catch (Throwable ignored) {
        }
    }
}
