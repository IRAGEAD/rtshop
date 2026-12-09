package com.rtshop.job;

import com.rtshop.RtShop;
import com.rtshop.economy.Economy;
import com.rtshop.economy.EconomyConfig;
import com.rtshop.net.JobOpenPacket;
import com.rtshop.net.ResultPacket;
import com.rtshop.net.ShopNet;
import com.rtshop.quest.QuestDef;
import com.rtshop.quest.QuestManager;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.VillagerData;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.entity.npc.VillagerType;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * 직업: 전투 직업 1개 + 생활 직업 1개. 고르는 즉시 패시브가 적용된다.
 * 처음 고를 때는 무료, 바꿀 때는 Gold 를 내고 바로 바뀌며, 바꾼 뒤에는 정해진 시간 동안 그 칸을 다시 바꿀 수 없다.
 */
@Mod.EventBusSubscriber(modid = RtShop.MODID)
public final class Jobs {
    private Jobs() {
    }

    public static final String NPC_TAG = "rtshop_job";
    /** 점검용: 시계를 앞으로 돌린다 (쿨타임 확인). */
    public static long testClockOffset = 0;

    public static long now() {
        return System.currentTimeMillis() + testClockOffset;
    }

    private static final Map<UUID, Integer> SESSIONS = new HashMap<>();

    // ------------------------------------------------------------------ 조회

    public static JobData.Entry entry(ServerPlayer p) {
        return JobData.get(p.server).of(p.getUUID());
    }

    public static boolean has(ServerPlayer p, String jobId) {
        JobData.Entry e = entry(p);
        return jobId.equals(e.combat) || jobId.equals(e.life);
    }

    /** 지금 가진 두 직업(전투·생활)의 이 패시브 수치 합. */
    public static double stat(ServerPlayer p, String key) {
        if (p == null) {
            return 0;
        }
        JobConfig cfg = JobConfig.get();
        JobData.Entry e = entry(p);
        double v = 0;
        JobConfig.JobDef c = cfg.job(e.combat);
        if (c != null) {
            v += c.param(key, 0);
        }
        JobConfig.JobDef l = cfg.job(e.life);
        if (l != null) {
            v += l.param(key, 0);
        }
        // 4.1.0: 생활 직업 레벨 (Lv 30 에 좋은 수치 1.5배) + 두 직업의 스킬 트리에서 찍은 칸
        v += com.rtshop.growth.Growth.bonus(p, key, e.combat, e.life);
        v += com.rtshop.growth.Promotion.bonus(p, key, e.combat);   // 4.2.0: 전직 보상 (체력 · 2차 무기 피해) · 소드마스터 치명 피해
        return v;
    }

    /** 전투 직업의 무기 상성: {피해 증감, 공격 속도 증감}. 전투 직업이 없으면 0. */
    public static double[] weapon(ServerPlayer p, String type) {
        JobConfig cfg = JobConfig.get();
        JobConfig.JobDef c = cfg.job(entry(p).combat);
        if (c == null || WeaponTypes.PREMIUM.equals(type) || WeaponTypes.VANILLA.equals(type)) { // 뽑기의 고급 무기 · 바닐라 무기(3.84)는 직업의 보정도 불이익도 받지 않는다
            return new double[]{0, 0};
        }
        double dmg = c.weaponDamage(type);
        if (dmg > 0) dmg += stat(p, "jobWeaponDamage");   // 4.1.0 스킬 트리: 직업에 맞는 무기(상성이 좋은 것)의 피해
        return new double[]{dmg, c.weaponSpeed(type)};
    }

    /** 이 직업의 패시브 수치. 그 직업이 아니면 0. */
    public static double param(ServerPlayer p, String jobId, String key) {
        if (p == null || !has(p, jobId)) {
            return 0;
        }
        JobConfig.JobDef d = JobConfig.get().job(jobId);
        return d == null ? 0 : d.param(key, 0);
    }

    /** 이 표식을 보상으로 주는 퀘스트. 없으면 null. */
    public static QuestDef questGiving(String flag) {
        if (flag == null || flag.isEmpty()) {
            return null;
        }
        for (QuestDef q : QuestManager.loaded().quests.values()) {
            if (q.rewardFlags.contains(flag)) {
                return q;
            }
            for (QuestDef.Choice c : q.choices) {
                if (c.flags.contains(flag)) {
                    return q;
                }
            }
        }
        return null;
    }

    /** 퀘스트 줄기 이름 ("검사 선행 퀘스트 (4/4)" -> "검사 선행 퀘스트"), 없으면 제목. */
    public static String chainName(QuestDef q) {
        if (q.chain == null || q.chain.isEmpty()) {
            return q.title;
        }
        return q.chain.replaceAll("\\s*\\(\\d+/\\d+\\)\\s*$", "");
    }

    public static boolean unlocked(ServerPlayer p, JobConfig.JobDef d) {
        if (d.unlockFlag == null || d.unlockFlag.isEmpty() || QuestManager.hasFlag(p, d.unlockFlag)) {
            return true;
        }
        return questGiving(d.unlockFlag) == null && !d.hidden; // 아직 선행 퀘스트가 없는 직업은 바로 고를 수 있다
    }

    /** 이 칸을 지금 바꿀 수 있을 때까지 남은 시간(ms). 0 이면 바로 가능. */
    public static long cooldownLeft(ServerPlayer p, String slot) {
        JobData.Entry e = entry(p);
        long at = e.changedAt(slot);
        if (at <= 0 || e.get(slot).isEmpty() && e.last(slot).isEmpty()) {   // 3.84: 내려놓은 뒤 다른 직업을 고르는 것도 바꾸기
            return 0;
        }
        return Math.max(0, at + JobConfig.get().cooldownMillis(slot) - now());
    }

    /** 남은 시간을 보는 사람의 언어로 (언어 파일의 rtshop.job.dur_*). */
    public static Component durationText(long ms) {
        long min = (ms + 59_999) / 60_000;
        long h = min / 60;
        long m = min % 60;
        if (h >= 24) return Component.translatable("rtshop.job.dur_days", h / 24, h % 24);
        return h > 0 ? Component.translatable("rtshop.job.dur_hours", h, m) : Component.translatable("rtshop.job.dur_minutes", m);
    }

    public static String duration(long ms) {
        long min = (ms + 59_999) / 60_000;
        long h = min / 60;
        long m = min % 60;
        if (h >= 24) {
            return (h / 24) + "일 " + (h % 24) + "시간";
        }
        return h > 0 ? h + "시간 " + m + "분" : m + "분";
    }

    // ------------------------------------------------------------------ 고르기 / 바꾸기

    public record Result(boolean ok, Component message) {
    }

    public static Result choose(ServerPlayer p, String jobId) {
        JobConfig cfg = JobConfig.get();
        JobConfig.JobDef d = cfg.job(jobId);
        if (d == null) {
            return new Result(false, Component.translatable("rtshop.job.unknown", jobId));
        }
        if (!unlocked(p, d)) {
            QuestDef q = questGiving(d.unlockFlag);
            return new Result(false, q == null ? Component.translatable("rtshop.job.locked", com.rtshop.story.StoryText.t(p, d.name))
                    : Component.translatable("rtshop.job.locked_quest", com.rtshop.story.StoryText.t(p, d.name), com.rtshop.story.StoryText.t(p, chainName(q))));
        }
        JobData data = JobData.get(p.server);
        JobData.Entry e = data.of(p.getUUID());
        String current = e.get(d.slot);
        if (jobId.equals(current)) {
            return new Result(false, Component.translatable("rtshop.job.already", com.rtshop.story.StoryText.t(p, d.name)));
        }
        // 3.76.0: 히든 직업은 서버에 정해진 수만 (기본 2명). 누군가 그만두면 자리가 난다.
        if (d.hidden && cfg.hiddenJobCap > 0 && data.count(d.slot, jobId, p.getUUID()) >= cfg.hiddenJobCap) {
            return new Result(false, Component.translatable("rtshop.job.hidden_full", com.rtshop.story.StoryText.t(p, d.name), cfg.hiddenJobCap));
        }
        String last = e.last(d.slot);
        if (current.isEmpty() && (last.isEmpty() || last.equals(jobId))) {
            // 처음 고르기 (무료), 또는 3.84: 내려놓은 직업으로 돌아오기 (무료, 바꾼 시각은 그대로)
            e.set(d.slot, jobId, last.isEmpty() ? 0 : e.changedAt(d.slot));
            e.setLast(d.slot, "");
            data.dirty();
            applyAttributes(p);
            RtShop.LOGGER.info("[rtshop] {} 이(가) 직업 '{}' 을(를) 골랐습니다", p.getGameProfile().getName(), d.name);
            com.rtshop.land.StarterPlots.check(p);
            return new Result(true, Component.translatable("rtshop.job.chosen", com.rtshop.story.StoryText.t(p, d.name)));
        }
        long left = cooldownLeft(p, d.slot);
        if (left > 0) {
            return new Result(false, Component.translatable("rtshop.job.cooldown", durationText(left)));
        }
        long cost = cfg.cost(d.slot);
        if (Economy.wallet(p) < cost) {
            return new Result(false, Component.translatable("rtshop.job.no_money", String.format("%,d", cost)));
        }
        Economy.addWallet(p, -cost);
        com.rtshop.rank.Ranks.spent(p, cost);
        if (current.isEmpty()) current = last;   // 3.84: 내려놓은 직업에서 다른 직업으로
        JobConfig.JobDef old = cfg.job(current);
        e.set(d.slot, jobId, now());
        e.setLast(d.slot, "");
        data.dirty();
        applyAttributes(p);
        com.rtshop.land.StarterPlots.check(p);
        RtShop.LOGGER.info("[rtshop] {} 이(가) 직업을 '{}' -> '{}' 로 바꿨습니다 ({} G)", p.getGameProfile().getName(),
                old == null ? current : old.name, d.name, cost);
        return new Result(true, Component.translatable("rtshop.job.changed", old == null ? current : com.rtshop.story.StoryText.t(p, old.name), com.rtshop.story.StoryText.t(p, d.name),
                String.format("%,d", cost), durationText(cfg.cooldownMillis(d.slot))));
    }

    /**
     * 3.84 (사용자 11-29 "직업 내려놓기가 불가능한 오류도 수정해줘"): 지금 직업을 내려놓는다 — 무료, 언제든. 버프 · 디버프가 바로 사라지고,
     * 다른 직업의 선행 퀘스트를 받을 수 있게 된다. 같은 직업으로 돌아오는 것은 무료, 다른 직업을 고르면 바꾸기와 같다 (값 · 대기 시간).
     */
    public static Result resign(ServerPlayer p, String slot) {
        if (!JobConfig.COMBAT.equals(slot) && !JobConfig.LIFE.equals(slot)) {
            return new Result(false, Component.translatable("rtshop.job.unknown", slot));
        }
        JobData data = JobData.get(p.server);
        JobData.Entry e = data.of(p.getUUID());
        String current = e.get(slot);
        if (current.isEmpty()) {
            return new Result(false, Component.translatable("rtshop.job.resign_none"));
        }
        JobConfig.JobDef d = JobConfig.get().job(current);
        e.set(slot, "", e.changedAt(slot));
        e.setLast(slot, current);
        data.dirty();
        applyAttributes(p);
        com.rtshop.land.StarterPlots.check(p);
        String name = d == null ? current : com.rtshop.story.StoryText.t(p, d.name);
        RtShop.LOGGER.info("[rtshop] {} 이(가) 직업 '{}' 을(를) 내려놓았습니다", p.getGameProfile().getName(), name);
        return new Result(true, Component.translatable("rtshop.job.resigned", name, String.format("%,d", JobConfig.get().cost(slot))));
    }

    /** 관리자용: 비용·쿨타임·해금과 상관없이 바로 정한다. 빈 문자열이면 그 칸을 비운다. */
    public static void force(ServerPlayer p, String slot, String jobId) {
        JobData data = JobData.get(p.server);
        data.of(p.getUUID()).set(slot, jobId, 0);
        data.of(p.getUUID()).setLast(slot, "");
        data.dirty();
        applyAttributes(p);
        com.rtshop.land.StarterPlots.check(p);
    }

    public static void resetCooldowns(ServerPlayer p) {
        JobData data = JobData.get(p.server);
        JobData.Entry e = data.of(p.getUUID());
        e.combatChangedAt = 0;
        e.lifeChangedAt = 0;
        data.dirty();
    }

    // ------------------------------------------------------------------ 화면

    public static JobOpenPacket view(ServerPlayer p, boolean atNpc) {
        JobConfig cfg = JobConfig.get();
        JobData.Entry e = entry(p);
        List<JobOpenPacket.JobView> list = new ArrayList<>();
        for (JobConfig.JobDef d : cfg.jobs.values()) {
            boolean open = unlocked(p, d);
            if (d.hidden && !open) {
                continue;
            }
            int state = d.id.equals(e.get(d.slot)) ? JobOpenPacket.CURRENT : (open ? JobOpenPacket.AVAILABLE : JobOpenPacket.LOCKED);
            String lock = "";
            if (!open) {
                QuestDef q = questGiving(d.unlockFlag);
                lock = q == null ? "" : com.rtshop.story.StoryText.t(p, chainName(q));
            }
            list.add(new JobOpenPacket.JobView(d.id, d.slot, com.rtshop.growth.Promotion.displayName(p, d.id, com.rtshop.story.StoryText.t(p, d.name)), d.icon, cfg.describe(d, com.rtshop.shop.PricingConfig.get().handCookedMargin, p), state, lock));
        }
        return new JobOpenPacket(atNpc, e.combat, e.life, cooldownLeft(p, JobConfig.COMBAT), cooldownLeft(p, JobConfig.LIFE),
                cfg.changeCostCombat, cfg.changeCostLife, cfg.cooldownHoursCombat, cfg.cooldownHoursLife, list, e.combatLast, e.lifeLast);
    }

    public static void open(ServerPlayer p, int npcEntityId) {
        if (npcEntityId >= 0) {
            SESSIONS.put(p.getUUID(), npcEntityId);
        } else {
            SESSIONS.remove(p.getUUID());
        }
        Economy.sync(p);
        com.rtshop.growth.Growth.sync(p);   // 4.1.0: 직업 화면의 레벨 · 스킬 포인트
        ShopNet.CHANNEL.send(PacketDistributor.PLAYER.with(() -> p), view(p, npcEntityId >= 0));
    }

    /** 직업 안내인 앞인가 (안내인에게서 연 직업 화면 · 4.1.0 스킬 트리 되돌리기). */
    public static boolean nearNpc(ServerPlayer p) {
        Integer id = SESSIONS.get(p.getUUID());
        if (id == null) {
            return false;
        }
        Entity e = p.level().getEntity(id);
        double r = EconomyConfig.get().npcRange;
        return e != null && e.isAlive() && e.getTags().contains(NPC_TAG) && e.distanceToSqr(p) <= r * r;
    }

    /** 화면에서 직업을 내려놓을 때 보내는 이름의 머리 (JobChoosePacket 을 같이 쓴다). */
    public static final String RESIGN = "!resign:";

    /** 화면에서 '이 직업 선택'을 눌렀을 때 (3.84: "!resign:칸" 이면 그 칸의 직업을 내려놓기). */
    public static void handleChoose(ServerPlayer p, String jobId) {
        Result r;
        if (!nearNpc(p)) {
            r = new Result(false, Component.translatable("rtshop.job.need_npc", com.rtshop.story.StoryText.t(p, JobConfig.get().npcName)));
        } else if (jobId.startsWith(RESIGN)) {
            r = resign(p, jobId.substring(RESIGN.length()));
        } else {
            r = choose(p, jobId);
        }
        ShopNet.CHANNEL.send(PacketDistributor.PLAYER.with(() -> p), view(p, nearNpc(p)));
        ShopNet.CHANNEL.send(PacketDistributor.PLAYER.with(() -> p), new ResultPacket(r.message(), r.ok()));
    }

    public static Villager spawnNpc(ServerLevel level, Vec3 pos, float yaw) {
        Villager v = EntityType.VILLAGER.create(level);
        if (v == null) {
            return null;
        }
        v.moveTo(pos.x, pos.y, pos.z, yaw, 0.0F);
        v.setYHeadRot(yaw);   // 3.61: 몸과 머리도 그쪽을 보게 (moveTo 는 yRot 만 바꿔, 화면에서는 늘 남쪽을 보고 섰다)
        v.setYBodyRot(yaw);
        v.setNoAi(true);
        v.setInvulnerable(true);
        v.setSilent(true);
        v.setPersistenceRequired();
        v.addTag(NPC_TAG);
        v.setCustomName(Component.literal(JobConfig.get().npcName));
        v.setCustomNameVisible(true);
        v.setVillagerData(new VillagerData(VillagerType.PLAINS, VillagerProfession.ARMORER, 5));
        level.addFreshEntity(v);
        return v;
    }

    // ------------------------------------------------------------------ 능력치 패시브 (속성 수정치)

    private static final UUID SWORD_SPEED = UUID.fromString("6f1d2a40-5b1e-4c7e-9d3a-1a2b3c4d5e01");
    private static final UUID WARRIOR_HP = UUID.fromString("6f1d2a40-5b1e-4c7e-9d3a-1a2b3c4d5e02");
    private static final UUID TANK_KB = UUID.fromString("6f1d2a40-5b1e-4c7e-9d3a-1a2b3c4d5e03");
    private static final UUID MAGE_MANA = UUID.fromString("6f1d2a40-5b1e-4c7e-9d3a-1a2b3c4d5e04");
    private static final UUID MAGE_POWER = UUID.fromString("6f1d2a40-5b1e-4c7e-9d3a-1a2b3c4d5e05");
    private static final UUID MOVE_SPEED = UUID.fromString("6f1d2a40-5b1e-4c7e-9d3a-1a2b3c4d5e06");
    /** 3.84 (M-47): 마법사가 아닌 직업의 주문 위력 · 시전 시간 · 재사용 대기 · (Spell Engine) 서두름. */
    private static final UUID NONMAGE_POWER = UUID.fromString("6f1d2a40-5b1e-4c7e-9d3a-1a2b3c4d5e07");
    private static final UUID NONMAGE_CAST = UUID.fromString("6f1d2a40-5b1e-4c7e-9d3a-1a2b3c4d5e08");
    private static final UUID NONMAGE_COOLDOWN = UUID.fromString("6f1d2a40-5b1e-4c7e-9d3a-1a2b3c4d5e09");
    private static final UUID NONMAGE_HASTE = UUID.fromString("6f1d2a40-5b1e-4c7e-9d3a-1a2b3c4d5e0a");
    /** 3.84 (M-64): 지팡이를 들지 않고 쓰는 주문의 위력 (모든 직업). */
    private static final UUID NOSTAFF_POWER = UUID.fromString("6f1d2a40-5b1e-4c7e-9d3a-1a2b3c4d5e0b");
    /** 4.1.0 스킬 트리: 공격 속도 · 방어력. */
    private static final UUID GROWTH_ATTACK_SPEED = UUID.fromString("6f1d2a40-5b1e-4c7e-9d3a-1a2b3c4d5e0c");
    private static final UUID GROWTH_ARMOR = UUID.fromString("6f1d2a40-5b1e-4c7e-9d3a-1a2b3c4d5e0d");
    /** 4.3.0 전직 (아크메이지 재사용 +10% · 세이지 −15%): Iron's 재사용 줄이기 (+ = 빨라짐). */
    private static final UUID PROMO_COOLDOWN = UUID.fromString("6f1d2a40-5b1e-4c7e-9d3a-1a2b3c4d5e11");
    private static final Set<String> SPELL_SCHOOLS = Set.of("arcane", "fire", "frost", "healing", "lightning", "soul", "air");

    /** 지팡이를 들었는가 (주 손 · 다른 손). 3.84 (M-64): 들지 않고 쓰는 주문은 위력이 낮다 (SpellItems). */
    public static boolean staffHeld(net.minecraft.world.entity.player.Player p) {
        return p != null && (SpellItems.staff(p.getMainHandItem()) || SpellItems.staff(p.getOffhandItem()));
    }

    /** 이 사람이 쓰는 주문의 위력 배수 (마법사 보너스는 빼고): 마법사가 아니면 nonMagePower, 지팡이가 없으면 noStaffPower 를 곱한다. 설명 · 점검용. */
    public static double spellPenalty(ServerPlayer p) {
        JobConfig cfg = JobConfig.get();
        return (has(p, MagicLock.MAGE) ? 1 : cfg.nonMagePower) * (staffHeld(p) ? 1 : cfg.noStaffPower);
    }

    private static void modifier(ServerPlayer p, Attribute attr, UUID id, String name, double amount, AttributeModifier.Operation op) {
        if (attr == null) {
            return;
        }
        AttributeInstance inst = p.getAttribute(attr);
        if (inst == null) {
            return;
        }
        AttributeModifier cur = inst.getModifier(id);
        if (amount == 0) {
            if (cur != null) {
                inst.removeModifier(id);
            }
            return;
        }
        if (cur != null && cur.getAmount() == amount && cur.getOperation() == op) {
            return;
        }
        if (cur != null) {
            inst.removeModifier(id);
        }
        inst.addTransientModifier(new AttributeModifier(id, "rtshop job: " + name, amount, op));
    }

    private static Attribute attribute(String id) {
        ResourceLocation rl = ResourceLocation.tryParse(id);
        return rl == null ? null : ForgeRegistries.ATTRIBUTES.getValue(rl);
    }

    /** 직업에 따른 능력치 수정치를 맞춘다 (없는 직업의 수정치는 지운다). 0.5초마다, 그리고 직업을 바꿀 때 부른다. */
    public static void applyAttributes(ServerPlayer p) {
        JobConfig cfg = JobConfig.get();
        String type = cfg.weaponType(p.getMainHandItem());
        double speed = cfg.isMelee(type) ? weapon(p, type)[1] : 0;
        modifier(p, Attributes.ATTACK_SPEED, SWORD_SPEED, "weapon speed", speed, AttributeModifier.Operation.MULTIPLY_TOTAL);
        double hp = stat(p, "maxHealth");
        modifier(p, Attributes.MAX_HEALTH, WARRIOR_HP, "max health", hp, AttributeModifier.Operation.ADDITION);
        if (p.getHealth() > p.getMaxHealth()) {
            p.setHealth(p.getMaxHealth());
        }
        modifier(p, Attributes.MOVEMENT_SPEED, MOVE_SPEED, "move speed", stat(p, "moveSpeed"), AttributeModifier.Operation.MULTIPLY_TOTAL);
        modifier(p, Attributes.KNOCKBACK_RESISTANCE, TANK_KB, "knockback", stat(p, "knockbackResist"), AttributeModifier.Operation.ADDITION);
        modifier(p, Attributes.ATTACK_SPEED, GROWTH_ATTACK_SPEED, "skill attack speed", stat(p, "attackSpeed"), AttributeModifier.Operation.MULTIPLY_TOTAL);
        modifier(p, Attributes.ARMOR, GROWTH_ARMOR, "skill armor", stat(p, "armor"), AttributeModifier.Operation.ADDITION);
        modifier(p, attribute("irons_spellbooks:max_mana"), MAGE_MANA, "mage", stat(p, "maxMana"), AttributeModifier.Operation.MULTIPLY_TOTAL);
        double power = stat(p, "spellPower");
        modifier(p, attribute("irons_spellbooks:spell_power"), MAGE_POWER, "mage", power, AttributeModifier.Operation.MULTIPLY_TOTAL);
        for (String school : SPELL_SCHOOLS) {
            modifier(p, attribute("spell_power:" + school), MAGE_POWER, "mage", power, AttributeModifier.Operation.MULTIPLY_TOTAL);
        }
        // 3.84 (사용자 11-29, M-47 · M-64): 마법사가 아니면 주문 위력 60% · 시전 · 재사용 1.3배, 지팡이를 들지 않으면 위력 60% (모든 직업). 둘 다면 곱한다 (36%)
        boolean mage = has(p, MagicLock.MAGE);
        double nonMage = mage ? 0 : cfg.nonMagePower - 1;
        double noStaff = staffHeld(p) ? 0 : cfg.noStaffPower - 1;
        double slow = mage ? 0 : cfg.nonMageCastTime - 1;          // Iron's: 실제 시간 = 기본 × (2 − 값) → 값 −0.3 = 1.3배
        double haste = mage ? 0 : 1.0 / cfg.nonMageCastTime - 1;   // Spell Engine: 시간 = 기본 ÷ 서두름 → 서두름 ×(1/1.3)
        Attribute ironPower = attribute("irons_spellbooks:spell_power");
        modifier(p, ironPower, NONMAGE_POWER, "non-mage", nonMage, AttributeModifier.Operation.MULTIPLY_TOTAL);
        modifier(p, ironPower, NOSTAFF_POWER, "no staff", noStaff, AttributeModifier.Operation.MULTIPLY_TOTAL);
        for (String school : SPELL_SCHOOLS) {
            Attribute a = attribute("spell_power:" + school);
            modifier(p, a, NONMAGE_POWER, "non-mage", nonMage, AttributeModifier.Operation.MULTIPLY_TOTAL);
            modifier(p, a, NOSTAFF_POWER, "no staff", noStaff, AttributeModifier.Operation.MULTIPLY_TOTAL);
        }
        modifier(p, attribute("irons_spellbooks:cast_time_reduction"), NONMAGE_CAST, "non-mage", -slow, AttributeModifier.Operation.ADDITION);
        modifier(p, attribute("irons_spellbooks:cooldown_reduction"), NONMAGE_COOLDOWN, "non-mage", -slow, AttributeModifier.Operation.ADDITION);
        modifier(p, attribute("irons_spellbooks:cooldown_reduction"), PROMO_COOLDOWN, "promotion", stat(p, "spellCooldown"), AttributeModifier.Operation.ADDITION);
        com.rtshop.growth.Promotion.syncIfChanged(p);
        modifier(p, attribute("spell_power:haste"), NONMAGE_HASTE, "non-mage", haste, AttributeModifier.Operation.MULTIPLY_TOTAL);
        // 채굴 속도는 클라이언트도 알아야 블록이 빨리 깨진다
        // 지금 직업의 이름과 패시브 설명도 함께 보낸다 (가방 창의 직업 딱지)
        double mine = stat(p, "mineSpeed");
        JobData.Entry je = entry(p);
        // 4.1.0: 가방의 직업 딱지에는 레벨 · 스킬 트리를 더한 지금 그대로의 수치
        JobConfig.JobDef cd = com.rtshop.growth.Growth.effective(p, cfg.jobs.get(je.combat)), ld = com.rtshop.growth.Growth.effective(p, cfg.jobs.get(je.life));
        double margin = com.rtshop.shop.PricingConfig.get().handCookedMargin;
        List<String> cDesc = cd == null ? List.of() : cfg.describe(cd, margin, p), lDesc = ld == null ? List.of() : cfg.describe(ld, margin, p);
        boolean spellLocked = !MagicLock.canCast(p);
        // 3.84: 음식 설명이 실제와 같게 — 요리사 보너스 · 양산 음식 규칙도 함께 보낸다 (rules/FoodScale)
        double foodBonus = stat(p, "foodBonus");
        com.rtshop.rules.FoodRules.Config fr = com.rtshop.rules.FoodRules.get();
        List<String> foodItems = List.copyOf(fr.items);
        String combatName = cd == null ? "" : com.rtshop.growth.Promotion.displayName(p, je.combat, com.rtshop.story.StoryText.t(p, cd.name));   // 4.2.1: 전직 이름
        String lifeName = ld == null ? "" : com.rtshop.growth.Promotion.displayName(p, je.life, com.rtshop.story.StoryText.t(p, ld.name));   // 4.3.1: 「장인 농부」
        String key = mine + "|" + combatName + cDesc + "|" + lifeName + lDesc + "|" + spellLocked
                + "|" + foodBonus + "|" + fr.enabled + "|" + fr.factor + "|" + fr.saturationFactor + "|" + foodItems
                + "|" + mage + "|" + cfg.nonMagePower + "|" + cfg.nonMageCastTime + "|" + cfg.noStaffPower
                + "|" + fr.chefMark + "|" + fr.chefBonus + "|" + fr.chefEffectTime + "|" + fr.modFactor + "|" + fr.modSaturationFactor + "|" + fr.modFoods;
        if (!key.equals(SENT_MINE.get(p.getUUID()))) {
            SENT_MINE.put(p.getUUID(), key);
            if (p.connection != null) {
                ShopNet.CHANNEL.send(PacketDistributor.PLAYER.with(() -> p),
                        new com.rtshop.net.JobSyncPacket(mine, combatName, cDesc, lifeName, lDesc, spellLocked,
                                foodBonus, fr.enabled, fr.factor, foodItems, mage, cfg.nonMagePower, cfg.nonMageCastTime, cfg.noStaffPower)
                                .chef(fr.chefMark, fr.chefBonus, fr.chefEffectTime).saturation(fr.saturationFactor)
                                .modFood(fr.modFactor, fr.modSaturationFactor, fr.modFoods));
            }
        }
    }

    private static final Map<UUID, String> SENT_MINE = new HashMap<>();

    // ------------------------------------------------------------------ 이벤트

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        try {
            onPlayerTick$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("Jobs.onPlayerTick", rtshop$t);
        }
    }

    private static void onPlayerTick$safe(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || event.side.isClient() || !(event.player instanceof ServerPlayer sp)) {
            return;
        }
        if (sp.tickCount % 10 == 0) {
            applyAttributes(sp);
        }
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        try {
            onLogin$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("Jobs.onLogin", rtshop$t);
        }
    }

    private static void onLogin$safe(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) {
            applyAttributes(sp);
        }
    }

    /** 3.84: 손에 든 것이 바뀌면 바로 맞춘다 (지팡이를 들고 놓을 때 주문 위력 · 무기 보정이 0.5초를 기다리지 않게). */
    @SubscribeEvent
    public static void onEquipment(net.minecraftforge.event.entity.living.LivingEquipmentChangeEvent event) {
        try {
            onEquipment$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("Jobs.onEquipment", rtshop$t);
        }
    }

    private static void onEquipment$safe(net.minecraftforge.event.entity.living.LivingEquipmentChangeEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp && !(sp instanceof net.minecraftforge.common.util.FakePlayer) && event.getSlot().getType() == net.minecraft.world.entity.EquipmentSlot.Type.HAND) {
            applyAttributes(sp);
        }
    }

    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        try {
            onRespawn$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("Jobs.onRespawn", rtshop$t);
        }
    }

    private static void onRespawn$safe(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) {
            applyAttributes(sp);
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        try {
            onLogout$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("Jobs.onLogout", rtshop$t);
        }
    }

    private static void onLogout$safe(PlayerEvent.PlayerLoggedOutEvent event) {
        SESSIONS.remove(event.getEntity().getUUID());
        SENT_MINE.remove(event.getEntity().getUUID());
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onEntityInteract(PlayerInteractEvent.EntityInteract event) {
        try {
            onEntityInteract$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("Jobs.onEntityInteract", rtshop$t);
        }
    }

    private static void onEntityInteract$safe(PlayerInteractEvent.EntityInteract event) {
        if (event.getLevel().isClientSide() || !event.getTarget().getTags().contains(NPC_TAG)) {
            return;
        }
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        if (event.getHand() == InteractionHand.MAIN_HAND && event.getEntity() instanceof ServerPlayer sp) {
            open(sp, event.getTarget().getId());
        }
    }

    /** 다른 곳(ShopServer.isNpc 등)에서 쓰는 NPC 판별. */
    public static boolean isNpc(Entity e) {
        return e.getTags().contains(NPC_TAG);
    }

    /** ShopServer 가 쓰는 종류 이름: "job". */
    public static String npcKey() {
        return "job";
    }
}
