package com.voidreclaimer.link;

import io.netty.buffer.ByteBuf;
import java.util.Optional;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;

/**
 * One line of the far screens list (far machine screens, PR 3), as the server tells it to the client: what the machine is and where, and
 * whether its screen can be opened from where the body is now.
 *
 * @param place    where the machine is
 * @param kind     its block's id as last seen ({@link FarScreens.Row#kind}), or empty when not known yet
 * @param distance blocks from the body to the machine, or -1 in another dimension or where it is not loaded
 * @param status   {@code ready}, {@code out_of_reach} or {@code not_loaded}
 * @param strength the signal there, 0 to 1
 */
public record FarScreenRow(GlobalPos place, Optional<ResourceLocation> kind, double distance, String status, float strength) {
    public static final String READY = "ready";
    public static final String OUT_OF_REACH = "out_of_reach";
    /** Its dimension is not loaded, or it stands aboard a ship that is not: no place in the world to read the network at. */
    public static final String NOT_LOADED = "not_loaded";
    public static final double NOT_HERE = -1.0;

    public static final StreamCodec<ByteBuf, FarScreenRow> STREAM_CODEC = StreamCodec.composite(
            GlobalPos.STREAM_CODEC, FarScreenRow::place,
            ByteBufCodecs.optional(ResourceLocation.STREAM_CODEC), FarScreenRow::kind,
            ByteBufCodecs.DOUBLE, FarScreenRow::distance,
            ByteBufCodecs.STRING_UTF8, FarScreenRow::status,
            ByteBufCodecs.FLOAT, FarScreenRow::strength,
            FarScreenRow::new);

    public boolean ready() {
        return READY.equals(status);
    }

    /**
     * This row as the Control tab shows a block of the grid the player is in, a ship they are aboard or a world station's (rows
     * {@code n1211w-idea-cp-reach-aboard}, {@code n1212b-q-station-reach}): in reach at
     * full signal whatever the relays say, as the body is on it; a row {@code not_loaded} stays so.
     */
    public FarScreenRow aboard() {
        return NOT_LOADED.equals(status) ? this : new FarScreenRow(place, kind, distance, READY, 1f);
    }

    public boolean sameDimension() {
        return distance != NOT_HERE;
    }
}
