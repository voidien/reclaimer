package com.voidreclaimer.link;

import io.netty.buffer.ByteBuf;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * One line of the picker.
 *
 * @param shell     the shell's entity id
 * @param number    its place on the player's list, from 1, which stays as it is when another shell goes
 * @param dimension where it was last seen
 * @param distance  blocks from the player, or -1 in another dimension
 * @param status    {@code ready}, {@code out_of_range}, {@code wreck} or {@code old_copy}
 * @param strength  the signal there, 0 to 1
 * @param drone     whether it is one of the player's helper drones, not a shell (drone takeover): listed and numbered among the shells
 *                  (the owner's answer {@code n1117g-drone-numbers}), never a wreck or an old copy
 */
public record ShellRow(UUID shell, int number, String dimension, double distance, String status, float strength, boolean drone) {
    /** How many rows the Uplink Seat's picker shows on a page; past it, a More button pages on. */
    public static final int ON_A_PAGE = 8;
    public static final String READY = "ready";
    public static final String OUT_OF_RANGE = "out_of_range";
    public static final String WRECK = "wreck";
    /** The shell was not where the list said, and an older copy stands refused: see {@link ShellRecovery}. */
    public static final String OLD_COPY = "old_copy";
    private static final int NOT_HERE = -1;

    /** Seven fields, one more than {@link StreamCodec#composite} takes, so written out by hand in the same order. */
    public static final StreamCodec<ByteBuf, ShellRow> STREAM_CODEC = StreamCodec.of((buffer, row) -> {
        UUIDUtil.STREAM_CODEC.encode(buffer, row.shell());
        ByteBufCodecs.VAR_INT.encode(buffer, row.number());
        ByteBufCodecs.STRING_UTF8.encode(buffer, row.dimension());
        ByteBufCodecs.DOUBLE.encode(buffer, row.distance());
        ByteBufCodecs.STRING_UTF8.encode(buffer, row.status());
        ByteBufCodecs.FLOAT.encode(buffer, row.strength());
        ByteBufCodecs.BOOL.encode(buffer, row.drone());
    }, buffer -> new ShellRow(UUIDUtil.STREAM_CODEC.decode(buffer), ByteBufCodecs.VAR_INT.decode(buffer), ByteBufCodecs.STRING_UTF8.decode(buffer),
            ByteBufCodecs.DOUBLE.decode(buffer), ByteBufCodecs.STRING_UTF8.decode(buffer), ByteBufCodecs.FLOAT.decode(buffer), ByteBufCodecs.BOOL.decode(buffer)));

    /** A shell's row. */
    public ShellRow(UUID shell, int number, String dimension, double distance, String status, float strength) {
        this(shell, number, dimension, distance, status, strength, false);
    }

    static ShellRow of(LinkState.KnownShell known, int number, LinkState.Place here, RelayGraph.Reading reading) {
        boolean sameDimension = known.at().dimension() == here.dimension();
        String status = known.wrecked() ? WRECK : known.recoverable() ? OLD_COPY : reading.reachable() ? READY : OUT_OF_RANGE;
        return new ShellRow(known.shell(), number, known.at().dimension().location().toString(),
                sameDimension ? known.at().position().distanceTo(here.position()) : NOT_HERE, status, (float) reading.strength(), known.drone());
    }

    public boolean ready() {
        return READY.equals(status);
    }

    public boolean recoverable() {
        return OLD_COPY.equals(status);
    }

    public boolean sameDimension() {
        return distance != NOT_HERE;
    }
}
