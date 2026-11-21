package com.voidreclaimer.ship.jump;

import com.voidreclaimer.ship.Ships;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerLevel;

/**
 * The Jump Drives that jump together (jump drive PR 3): every drive aboard one vessel, whose charge is pooled for its jump (the Jump Drive
 * page, row {@code n1119l-jump-charge}). A drive in the world, on no vessel, is a pool of one.
 */
public final class JumpDrives {
    private JumpDrives() {}

    /** What the drives of one vessel hold together, in FE. */
    public record Pool(int drives, long stored, long capacity) {
        /** No drives: what a list read from no vessel shows. */
        public static final Pool NONE = new Pool(0, 0L, 0L);
        public static final StreamCodec<ByteBuf, Pool> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Pool::drives,
                ByteBufCodecs.VAR_LONG, Pool::stored,
                ByteBufCodecs.VAR_LONG, Pool::capacity,
                Pool::new);
    }

    /** The drives aboard the vessel the block at {@code pos} is part of, in a fixed order; just the one at {@code pos} off a vessel. */
    public static List<JumpDriveBlockEntity> with(ServerLevel level, BlockPos pos) {
        ServerSubLevel ship = Ships.shipAt(level, pos);
        if (ship == null) {
            return level.getBlockEntity(pos) instanceof JumpDriveBlockEntity drive ? List.of(drive) : List.of();
        }
        return aboard(level, ship);
    }

    /** Every drive aboard {@code ship} whose chunk is loaded, in a fixed order. */
    public static List<JumpDriveBlockEntity> aboard(ServerLevel level, ServerSubLevel ship) {
        List<JumpDriveBlockEntity> out = new ArrayList<>();
        for (BlockPos pos : Ships.blocksOf(level, ship)) {
            if (level.getBlockEntity(pos) instanceof JumpDriveBlockEntity drive) {
                out.add(drive);
            }
        }
        out.sort(Comparator.comparingLong(drive -> drive.getBlockPos().asLong()));
        return out;
    }

    /** The pooled charge of the drives that jump with the one at {@code pos}. */
    public static Pool pool(ServerLevel level, BlockPos pos) {
        return poolOf(with(level, pos));
    }

    /** The pooled charge of the drives aboard {@code ship}. */
    public static Pool pool(ServerLevel level, ServerSubLevel ship) {
        return poolOf(aboard(level, ship));
    }

    private static Pool poolOf(List<JumpDriveBlockEntity> drives) {
        long stored = 0L;
        long capacity = 0L;
        for (JumpDriveBlockEntity drive : drives) {
            stored = saturatedAdd(stored, drive.stored());
            capacity = saturatedAdd(capacity, drive.capacity());
        }
        return new Pool(drives.size(), stored, capacity);
    }

    private static long saturatedAdd(long a, long b) {
        long sum = a + b;
        return ((a ^ sum) & (b ^ sum)) < 0 ? Long.MAX_VALUE : sum;
    }
}
