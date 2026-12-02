package com.rtshop.rules;

import com.rtshop.RtShop;
import com.rtshop.story.StoryText;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * 3.93.2 (사용자 12-01 15:40 RV-1 "오류가 발생할 만한 시스템이나 부분들을 … 검토" 에서 찾은 것):
 * 마을에 하나뿐인 것(강화 모루 · 룬 제단 · 나선 비경의 문)과 마을의 기준 자리는 **월드가 아니라 config 폴더**(world_rules.json · town_spawn.json)에 좌표로 적힌다.
 * 월드를 새로 만들면 옛 월드의 좌표가 그대로 남아, 새로 놓은 모루 · 제단이 「마을에 있는 하나뿐입니다」로 거절되고(운영자가 here 명령어를 쳐야 풀렸다),
 * 귀환권 · 침대 없는 죽음이 옛 좌표(땅속이나 허공일 수 있다)로 보낸다.
 * 서버가 켜질 때 한 번 본다: 정해 둔 자리에 그 블록이 없으면 지정을 푼다(다음에 운영자가 놓는 것이 새로 정해진다), 기준 자리가 블록 속이거나 발밑이 비었으면 운영자에게 알린다(고치지는 않는다).
 */
@Mod.EventBusSubscriber(modid = RtShop.MODID)
public final class WorldCheck {
    private WorldCheck() {
    }

    /** 운영자에게 알릴 것 {한국어, 영어}. */
    private static final List<String[]> NOTES = new CopyOnWriteArrayList<>();

    public static List<String[]> notes() {
        return NOTES;
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onStarted(ServerStartedEvent event) {
        try {
            onStarted$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("WorldCheck.onStarted", rtshop$t);
        }
    }

    private static void onStarted$safe(ServerStartedEvent event) {
        if (Boolean.getBoolean("rtshop.selftest") || Boolean.getBoolean("rtshop.clienttest")) return;   // 점검은 직접 부른다
        try {
            run(event.getServer());
        } catch (Throwable t) {
            RtShop.LOGGER.warn("[rtshop] 월드 점검을 하지 못했습니다: {}", t.toString());
        }
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        try {
            onLogin$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("WorldCheck.onLogin", rtshop$t);
        }
    }

    private static void onLogin$safe(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || NOTES.isEmpty() || !com.rtshop.util.Perm.op(p)) return;
        for (String[] n : NOTES) p.sendSystemMessage(Component.literal("[RT Shop] ⚠ " + n[StoryText.en(p) ? 1 : 0]).withStyle(ChatFormatting.YELLOW));
    }

    private static void note(String ko, String en) {
        NOTES.add(new String[]{ko, en});
        RtShop.LOGGER.warn("[rtshop] 월드 점검: {}", ko);
    }

    public static List<String[]> run(MinecraftServer server) {
        NOTES.clear();
        WorldRules w = WorldRules.get();
        boolean changed = false;
        if (w.anvilSet && !blockAt(server, w.anvilDim, w.anvilX, w.anvilY, w.anvilZ, WorldRules.ANVIL_KEY)) {
            String at = w.anvilX + " " + w.anvilY + " " + w.anvilZ;
            w.anvilSet = false;
            changed = true;
            note("강화 모루로 정해 둔 자리(" + at + ")에 모루가 없어 지정을 풀었습니다 (월드를 새로 만들었거나 모루를 치운 경우). 운영자가 새로 놓는 모루가 마을의 모루가 됩니다.",
                    "No Enhancement Anvil stands at the chosen spot (" + at + "), so the choice was cleared (a new world, or the anvil was removed). The next anvil an operator places becomes the town's anvil.");
        }
        if (w.altarSet && !blockAt(server, w.altarDim, w.altarX, w.altarY, w.altarZ, WorldRules.ALTAR_KEY)) {
            String at = w.altarX + " " + w.altarY + " " + w.altarZ;
            w.altarSet = false;
            changed = true;
            note("룬 제단으로 정해 둔 자리(" + at + ")에 제단이 없어 지정을 풀었습니다 (월드를 새로 만들었거나 제단을 치운 경우). 운영자가 새로 놓는 제단이 마을의 제단이 됩니다.",
                    "No Rune Altar stands at the chosen spot (" + at + "), so the choice was cleared (a new world, or the altar was removed). The next altar an operator places becomes the town's altar.");
        }
        if (w.abyssPortalSet && AbyssGate.modPresent() && !gateNear(server, w)) {
            String at = w.abyssPortalX + " " + w.abyssPortalY + " " + w.abyssPortalZ;
            w.abyssPortalSet = false;
            changed = true;
            note("나선 비경의 문으로 정해 둔 자리(" + at + ") 둘레에 문이 없어 지정을 풀었습니다. 문을 세울 자리를 바라보고 /rtshop abyss portal build 를 쳐 주세요.",
                    "No Spiral Abyss portal stands around the chosen spot (" + at + "), so the choice was cleared. Face the place for the portal and use /rtshop abyss portal build.");
        }
        if (changed) WorldRules.save(w);
        spot(TownSpawn.townPoint(server), "town", "마을의 기준 자리(귀환권 · 침대 없는 죽음이 보내는 곳)", "The town spawn (where return tickets and bedless deaths send players)", "/rtshop spawn set");
        spot(TownSpawn.arrival(server), "set", "처음 들어온 사람의 도착 자리", "The arrival spot for newcomers", "/rtshop spawn arrival set");
        return NOTES;
    }

    private static void spot(TownSpawn.Arrival a, String kind, String ko, String en, String cmd) {
        if (a == null || !kind.equals(a.kind())) return;   // 운영자가 직접 정한 자리만 본다 (부두는 지면 높이로 계산된다)
        try {
            if (!unsafe(a.level(), a.x(), a.y(), a.z())) return;
        } catch (Throwable t) {
            return;
        }
        String at = (int) Math.floor(a.x()) + " " + (int) Math.floor(a.y()) + " " + (int) Math.floor(a.z());
        note(ko + " (" + at + ") 가 블록 속이거나 발밑이 비어 있습니다. 월드를 새로 만들었다면 새 자리에 서서 " + cmd + " 로 다시 정해 주세요.",
                en + " (" + at + ") is inside blocks or has nothing underfoot. If this is a new world, stand at the new place and use " + cmd + ".");
    }

    /** 그 자리에 서면 블록에 끼이거나(발 · 머리 칸이 모두 막힘) 발밑 여덟 칸이 비어 있는가. 그 청크를 한 번 읽는다. */
    public static boolean unsafe(ServerLevel l, double x, double y, double z) {
        BlockPos p = BlockPos.containing(x, y, z);
        l.getChunk(p.getX() >> 4, p.getZ() >> 4);
        boolean stuck = solid(l, p) && solid(l, p.above());
        boolean floor = false;
        for (int i = 0; i <= 8 && !floor; i++) floor = solid(l, p.below(i)) || !l.getFluidState(p.below(i)).isEmpty();
        return stuck || !floor;
    }

    private static boolean solid(ServerLevel l, BlockPos p) {
        BlockState s = l.getBlockState(p);
        return !s.isAir() && !s.getCollisionShape(l, p).isEmpty();
    }

    private static ServerLevel level(MinecraftServer server, String dim) {
        ResourceLocation rl = ResourceLocation.tryParse(dim == null ? "" : dim);
        return rl == null ? null : server.getLevel(ResourceKey.create(Registries.DIMENSION, rl));
    }

    /** 그 자리에 그 블록이 있는가 (청크를 읽어서 본다). 차원이 없으면 없는 것. */
    static boolean blockAt(MinecraftServer server, String dim, int x, int y, int z, String key) {
        ServerLevel l = level(server, dim);
        if (l == null) return false;
        l.getChunk(x >> 4, z >> 4);
        ResourceLocation id = ForgeRegistries.BLOCKS.getKey(l.getBlockState(new BlockPos(x, y, z)).getBlock());
        return id != null && id.toString().equals(key);
    }

    /** 정해 둔 자리의 입장 반경 안에 여는 블록이 하나라도 있는가 (/rtshop abyss portal here 는 문에서 떨어진 자리를 적을 수 있다). */
    static boolean gateNear(MinecraftServer server, WorldRules w) {
        ServerLevel l = level(server, w.abyssPortalDim);
        if (l == null) return false;
        int r = Math.max(AbyssGate.FIND, Math.min(48, w.abyssPortalRadius));
        for (int cx = (w.abyssPortalX - r) >> 4; cx <= (w.abyssPortalX + r) >> 4; cx++)
            for (int cz = (w.abyssPortalZ - r) >> 4; cz <= (w.abyssPortalZ + r) >> 4; cz++) l.getChunk(cx, cz);
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        int y0 = Math.max(l.getMinBuildHeight(), w.abyssPortalY - r), y1 = Math.min(l.getMaxBuildHeight() - 1, w.abyssPortalY + r);
        for (int x = w.abyssPortalX - r; x <= w.abyssPortalX + r; x++)
            for (int z = w.abyssPortalZ - r; z <= w.abyssPortalZ + r; z++)
                for (int y = y0; y <= y1; y++) if (AbyssGate.activator(l.getBlockState(m.set(x, y, z)))) return true;
        return false;
    }
}
