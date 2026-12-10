package com.voidreclaimer.network;

import com.voidreclaimer.VoidReclaimer;
import io.netty.buffer.ByteBuf;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Server to client: the helper drones linked to the grid the player is on (Grid part 3, {@code control/GridDrones}), sent beside every
 * {@link ControlRowsPayload} answer to an {@link AskControlRowsPayload}. A payload of its own, so the rows' codec keeps its shape (the
 * owner's answer {@code cp-protocol}: new payload types where possible). Every drone whose links point into the grid is listed, whoever owns
 * it, a LAN guest's included; one not loaded now at its last place (the owner's answer {@code cp-drones}). A player on no grid, or a
 * spectator, is sent {@link #NONE}, so the tab drops the drones of a grid it has left.
 *
 * @param drones the drones, loaded ones first, each group in the index's order
 * @param cut    how many more the cap ({@link #MOST}) left out
 */
public record GridDronesPayload(List<Drone> drones, int cut) implements CustomPacketPayload {
    public static final Type<GridDronesPayload> TYPE = new Type<>(VoidReclaimer.id("grid_drones"));
    /** The most drones one answer holds: a grid's own cap ({@code GridRows.CAP}). */
    public static final int MOST = 256;
    /** The most characters of an owner's name. */
    public static final int OWNER_CHARS = 32;
    /** The most characters of a status or a next stop's word. */
    public static final int WORD_CHARS = 32;
    /** The most links a drone has: source, destination, mine point, collect point, repair pad, watch pad. */
    public static final int MOST_LINKS = 6;
    /** A drone not loaded now: its {@link Drone#status}. */
    public static final String NOT_LOADED = "not_loaded";
    /** The answer off any grid. */
    public static final GridDronesPayload NONE = new GridDronesPayload(List.of(), 0);

    /**
     * One link of a drone.
     *
     * @param kind {@code source}, {@code destination}, {@code mine}, {@code collect}, {@code repair} or {@code watch}
     * @param pos  the block it names, in the drone's dimension (a ship's block in the ship's plot)
     * @param here whether it points into this grid
     */
    public record Link(String kind, BlockPos pos, boolean here) {
        public static final StreamCodec<ByteBuf, Link> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.stringUtf8(WORD_CHARS), Link::kind,
                BlockPos.STREAM_CODEC, Link::pos,
                ByteBufCodecs.BOOL, Link::here,
                Link::new);
    }

    /**
     * One drone.
     *
     * @param id       the drone's entity id
     * @param owner    its owner's name, when it has an owner (a name the server does not know is the first 8 characters of the id)
     * @param place    where it is now, or, not loaded, where it was last
     * @param distance blocks from the player's body, or -1 in another dimension or not loaded
     * @param status   its mark's word ({@code helper/HelperStatus} in lower case: {@code working}, {@code ship_gone}...), or {@link #NOT_LOADED}
     * @param nextStop how its next stop can be reached ({@code helper/ShipLink.Reach} in lower case), empty when it is not loaded
     * @param signal   the network's signal at it, 0 to 1, or -1 where the network does not reach it or it is not loaded
     * @param links    its links, at most {@link #MOST_LINKS}, those into this grid marked
     */
    public record Drone(UUID id, Optional<String> owner, GlobalPos place, double distance, String status, String nextStop, float signal, List<Link> links) {
        private static final StreamCodec<ByteBuf, Optional<String>> OWNER_CODEC = ByteBufCodecs.optional(ByteBufCodecs.stringUtf8(OWNER_CHARS));
        private static final StreamCodec<ByteBuf, String> WORD_CODEC = ByteBufCodecs.stringUtf8(WORD_CHARS);
        private static final StreamCodec<ByteBuf, List<Link>> LINKS_CODEC = Link.STREAM_CODEC.apply(ByteBufCodecs.list(MOST_LINKS));
        /** Written by hand: eight fields, more than a composite codec takes. */
        public static final StreamCodec<ByteBuf, Drone> STREAM_CODEC = StreamCodec.of((buf, drone) -> {
            UUIDUtil.STREAM_CODEC.encode(buf, drone.id());
            OWNER_CODEC.encode(buf, drone.owner());
            GlobalPos.STREAM_CODEC.encode(buf, drone.place());
            ByteBufCodecs.DOUBLE.encode(buf, drone.distance());
            WORD_CODEC.encode(buf, drone.status());
            WORD_CODEC.encode(buf, drone.nextStop());
            ByteBufCodecs.FLOAT.encode(buf, drone.signal());
            LINKS_CODEC.encode(buf, drone.links());
        }, buf -> new Drone(UUIDUtil.STREAM_CODEC.decode(buf), OWNER_CODEC.decode(buf), GlobalPos.STREAM_CODEC.decode(buf),
                ByteBufCodecs.DOUBLE.decode(buf), WORD_CODEC.decode(buf), WORD_CODEC.decode(buf), ByteBufCodecs.FLOAT.decode(buf),
                LINKS_CODEC.decode(buf)));

        public Drone {
            links = List.copyOf(links);
        }

        /** Whether it is loaded now. */
        public boolean loaded() {
            return !status.equals(NOT_LOADED);
        }
    }

    public static final StreamCodec<ByteBuf, GridDronesPayload> STREAM_CODEC = StreamCodec.composite(
            Drone.STREAM_CODEC.apply(ByteBufCodecs.list(MOST)), GridDronesPayload::drones,
            ByteBufCodecs.VAR_INT, GridDronesPayload::cut,
            GridDronesPayload::new);

    public GridDronesPayload {
        drones = List.copyOf(drones);
        if (cut < 0) {
            throw new IllegalArgumentException("a drone list cut " + cut + " drones");
        }
    }

    /** Client-side receiver, installed by the client entrypoint. Keeps this common class free of client-only references. */
    public static volatile Consumer<GridDronesPayload> clientHandler = payload -> {};

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    static void handle(GridDronesPayload payload, IPayloadContext context) {
        clientHandler.accept(payload);
    }
}
