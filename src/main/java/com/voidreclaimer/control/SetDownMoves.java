package com.voidreclaimer.control;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.voidreclaimer.VoidReclaimer;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * A level's moves of blocks with ids, each from one place to the next as its ship was set down ({@link SetDowns}), saved with the level: a
 * player away over a server's restart comes back to their pins too. The newest {@link #MOST} are kept, oldest first; a row that can't be
 * read is left out. A build from before this file never looks at it.
 */
final class SetDownMoves extends SavedData {
    /** Moves kept, the newest: only blocks something refers to have an id, so a world makes few. */
    static final int MOST = 4096;
    /** Moves followed one after the other: docked to a station, and that one set down. */
    static final int STEPS = 8;

    private static final String NAME = VoidReclaimer.MOD_ID + "_set_downs";
    private static final SavedData.Factory<SetDownMoves> FACTORY = new SavedData.Factory<>(SetDownMoves::new, SetDownMoves::load, null);

    private record From(UUID id, BlockPos place) {}

    private record Row(UUID id, BlockPos from, BlockPos to) {
        static final Codec<Row> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                UUIDUtil.CODEC.fieldOf("id").forGetter(Row::id),
                BlockPos.CODEC.fieldOf("from").forGetter(Row::from),
                BlockPos.CODEC.fieldOf("to").forGetter(Row::to)
        ).apply(instance, Row::new));
    }

    private final Map<From, BlockPos> to = new LinkedHashMap<>();

    static SetDownMoves of(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(FACTORY, NAME);
    }

    /** The level's moves if it has any, saved or made this session; null if not, without making them. */
    @Nullable
    static SetDownMoves existing(ServerLevel level) {
        return level.getDataStorage().get(FACTORY, NAME);
    }

    void put(UUID id, BlockPos was, BlockPos now) {
        From from = new From(id, was.immutable());
        to.remove(from);
        to.put(from, now.immutable());
        if (to.size() > MOST) {
            to.remove(to.keySet().iterator().next());
        }
        setDirty();
    }

    /** Where the block {@code id} went from {@code place}, its later moves followed too; null when it was never noted there. */
    @Nullable
    BlockPos follow(UUID id, BlockPos place) {
        BlockPos at = null;
        BlockPos next = to.get(new From(id, place));
        for (int step = 0; next != null && step < STEPS; step++) {
            at = next;
            next = to.get(new From(id, at));
        }
        return at;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        List<Row> rows = to.entrySet().stream().map(move -> new Row(move.getKey().id(), move.getKey().place(), move.getValue())).toList();
        tag.put("moves", Row.CODEC.listOf().encodeStart(NbtOps.INSTANCE, rows).getOrThrow());
        return tag;
    }

    static SetDownMoves load(CompoundTag tag, HolderLookup.Provider registries) {
        SetDownMoves moves = new SetDownMoves();
        if (tag.contains("moves")) {
            Row.CODEC.listOf().parse(NbtOps.INSTANCE, tag.get("moves"))
                    .resultOrPartial(error -> VoidReclaimer.LOGGER.warn("Some of the saved set-down moves can't be read: {}", error))
                    .ifPresent(rows -> rows.forEach(row -> moves.put(row.id(), row.from(), row.to())));
        }
        moves.setDirty(false);
        return moves;
    }
}
