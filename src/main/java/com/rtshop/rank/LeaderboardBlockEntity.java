package com.rtshop.rank;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

import java.util.ArrayList;
import java.util.List;

/**
 * 불씨의 비석의 블록 엔티티 (0번 칸에만): 서버가 5초마다 이번 주 순위(종목마다 위에서 다섯)를 모아, 바뀌었으면 둘레의 화면으로 보낸다.
 * 세계 파일에는 적지 않는다 (서버가 켜질 때마다 다시 모은다).
 */
public class LeaderboardBlockEntity extends BlockEntity {
    public static final class Row {
        public final String name;
        public final long value;

        Row(String name, long value) {
            this.name = name;
            this.value = value;
        }
    }

    public static final class Cat {
        public String id = "";
        public final List<Row> rows = new ArrayList<>();
    }

    /** 서버가 보낸 그대로: {"sec":10,"cats":[{"id":"earned","rows":[["이름",123],…]},…]} */
    private String board = "";
    /** 화면이 그릴 것 (board 를 푼 것). */
    public final List<Cat> cats = new ArrayList<>();
    public int seconds = 10;

    public LeaderboardBlockEntity(BlockPos pos, BlockState state) {
        super(com.rtshop.enhance.ModEnhance.LEADERBOARD_BE.get(), pos, state);
    }

    public String boardForTest() {
        return board;
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, LeaderboardBlockEntity be) {
        if (level.getServer() == null) return;
        if (!be.board.isEmpty() && (level.getGameTime() + (pos.asLong() & 63)) % 100 != 0) return;
        be.refresh();
    }

    /** 순위를 다시 모아, 바뀌었으면 화면으로 보낸다. 바뀌었으면 true. */
    public boolean refresh() {
        if (level == null || level.getServer() == null) return false;
        String now = Ranks.boardJson(level.getServer());
        if (now.equals(board)) return false;
        setBoard(now);
        level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 2);
        return true;
    }

    private void setBoard(String json) {
        board = json == null ? "" : json;
        cats.clear();
        seconds = 10;
        if (board.isEmpty()) return;
        try {
            JsonObject o = JsonParser.parseString(board).getAsJsonObject();
            if (o.has("sec")) seconds = Math.max(3, Math.min(600, o.get("sec").getAsInt()));
            for (JsonElement e : o.getAsJsonArray("cats")) {
                JsonObject c = e.getAsJsonObject();
                Cat cat = new Cat();
                cat.id = c.get("id").getAsString();
                for (JsonElement r : c.getAsJsonArray("rows")) {
                    JsonArray a = r.getAsJsonArray();
                    cat.rows.add(new Row(a.get(0).getAsString(), a.get(1).getAsLong()));
                }
                cats.add(cat);
            }
        } catch (Exception ex) {
            cats.clear();
        }
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        if (tag.contains("board")) setBoard(tag.getString("board"));
    }

    @Override
    public CompoundTag getUpdateTag() {
        CompoundTag t = super.getUpdateTag();
        t.putString("board", board);
        return t;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public AABB getRenderBoundingBox() {
        return new AABB(worldPosition).inflate(3.0, 4.0, 3.0);
    }
}
