package com.voidreclaimer.network;

import com.voidreclaimer.VoidReclaimer;
import io.netty.buffer.ByteBuf;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Server to client: the Control tab's rows, the answer to {@link AskControlRowsPayload} (the owner's answer {@code cp-protocol}: a payload
 * of its own, so the far screens list's {@link FarScreenListPayload} keeps its codec). The rows come in sections, each a header (what it
 * is, and its name when it has one) and its rows: the grid the player is on first, when it has one ({@code control/Grids}), then the far
 * screens list, {@link #REMOTE}, which a living player is always sent, empty or not. A spectator is sent no section at all ({@link
 * #EMPTY}), so the tab can tell it apart from a player with nothing listed.
 *
 * <p>Every list and string has a cap its codec holds, so an answer at the caps stays far under the 1 MB a clientbound payload may take
 * ({@code EveryPayloadRoundTripsTest}). A section's rows are at most {@link #MOST_SECTION_ROWS}, and all sections together at most {@link
 * #MOST_ROWS}: a later section (a relay's grid, the drones) fits in that or raises it with the size test.
 *
 * @param sections the sections, in the order the tab shows them
 */
public record ControlRowsPayload(List<Section> sections) implements CustomPacketPayload {
    public static final Type<ControlRowsPayload> TYPE = new Type<>(VoidReclaimer.id("control_rows"));
    /** The far screens list's section, the Remote tab folded into Control. */
    public static final ResourceLocation REMOTE = VoidReclaimer.id("remote");
    /** The most sections one answer holds. */
    public static final int MOST_SECTIONS = 16;
    /** The most rows one section holds: a grid's cap ({@code GridRows.CAP}) and the far list's ({@code FarScreens.MOST}). */
    public static final int MOST_SECTION_ROWS = 256;
    /** The most rows one answer holds, all sections together: a grid's and the far list's, each full. */
    public static final int MOST_ROWS = 512;
    /** The most characters of a section's name (a ship's or station's). */
    public static final int TITLE_CHARS = 64;
    /** The most characters of a row's name (the owner's answer: a block's name is at most 32). */
    public static final int NAME_CHARS = 32;
    /** The most lines of state a row holds. */
    public static final int MOST_LINES = 8;
    /** The most characters of one line of state. */
    public static final int LINE_CHARS = 48;
    /** The most characters of a row's status ({@code ready}, {@code out_of_reach}, {@code not_loaded}). */
    public static final int STATUS_CHARS = 32;
    /** The answer a spectator gets: no section. */
    public static final ControlRowsPayload EMPTY = new ControlRowsPayload(List.of());

    /**
     * One row: a block, where it is and whether the network reaches it from the body now, as the far list reads it ({@code
     * link/FarMenus#row}).
     *
     * @param place    where the block is
     * @param block    its block's id, or empty when not known yet (a far list row not yet seen)
     * @param kind     what the row is ({@code api/control/GridRow}'s kind): {@code void_reclaimer:block} for a block of ours (the census's rows and every
     *                 far list row), which a write from afar may go to, or an addon's own id for a row a {@code GridGatherEvent} listener
     *                 added, which is shown and never written to ({@code control/ControlReach})
     * @param distance blocks from the body, or -1 in another dimension or where it is not loaded
     * @param status   {@code ready}, {@code out_of_reach} or {@code not_loaded} ({@code link/FarScreenRow})
     * @param strength the signal there, 0 to 1
     * @param name     the block's own name, when it has one; empty until the rows carry names
     * @param lines    its state, at most {@link #MOST_LINES} of {@link #LINE_CHARS} characters; empty until the rows carry state
     * @param id       the block's stable id ({@code control/BlockIdentity}), only when its block entity already has one: reading the rows
     *                 never gives one ({@code control-rows-ids})
     */
    public record Row(GlobalPos place, Optional<ResourceLocation> block, ResourceLocation kind, double distance, String status, float strength,
            Optional<String> name, List<String> lines, Optional<UUID> id) {
        private static final StreamCodec<ByteBuf, Optional<ResourceLocation>> BLOCK_CODEC = ByteBufCodecs.optional(ResourceLocation.STREAM_CODEC);
        private static final StreamCodec<ByteBuf, String> STATUS_CODEC = ByteBufCodecs.stringUtf8(STATUS_CHARS);
        private static final StreamCodec<ByteBuf, Optional<String>> NAME_CODEC = ByteBufCodecs.optional(ByteBufCodecs.stringUtf8(NAME_CHARS));
        private static final StreamCodec<ByteBuf, List<String>> LINES_CODEC = ByteBufCodecs.stringUtf8(LINE_CHARS).apply(ByteBufCodecs.list(MOST_LINES));
        private static final StreamCodec<ByteBuf, Optional<UUID>> ID_CODEC = ByteBufCodecs.optional(UUIDUtil.STREAM_CODEC);
        /** Written by hand: nine fields, more than a composite codec takes. */
        public static final StreamCodec<ByteBuf, Row> STREAM_CODEC = StreamCodec.of((buf, row) -> {
            GlobalPos.STREAM_CODEC.encode(buf, row.place());
            BLOCK_CODEC.encode(buf, row.block());
            ResourceLocation.STREAM_CODEC.encode(buf, row.kind());
            ByteBufCodecs.DOUBLE.encode(buf, row.distance());
            STATUS_CODEC.encode(buf, row.status());
            ByteBufCodecs.FLOAT.encode(buf, row.strength());
            NAME_CODEC.encode(buf, row.name());
            LINES_CODEC.encode(buf, row.lines());
            ID_CODEC.encode(buf, row.id());
        }, buf -> new Row(GlobalPos.STREAM_CODEC.decode(buf), BLOCK_CODEC.decode(buf), ResourceLocation.STREAM_CODEC.decode(buf),
                ByteBufCodecs.DOUBLE.decode(buf), STATUS_CODEC.decode(buf), ByteBufCodecs.FLOAT.decode(buf), NAME_CODEC.decode(buf),
                LINES_CODEC.decode(buf), ID_CODEC.decode(buf)));

        public Row {
            lines = List.copyOf(lines);
        }
    }

    /**
     * One section: what it is ({@code api/control/GridInfo}'s kinds for a grid, {@link #REMOTE} for the far list), its name when it has
     * one, its rows in the server's order, and how many rows a cap cut from it.
     */
    public record Section(ResourceLocation kind, Optional<String> name, List<Row> rows, int cut) {
        public static final StreamCodec<ByteBuf, Section> STREAM_CODEC = StreamCodec.composite(
                ResourceLocation.STREAM_CODEC, Section::kind,
                ByteBufCodecs.optional(ByteBufCodecs.stringUtf8(TITLE_CHARS)), Section::name,
                Row.STREAM_CODEC.apply(ByteBufCodecs.list(MOST_SECTION_ROWS)), Section::rows,
                ByteBufCodecs.VAR_INT, Section::cut,
                Section::new);

        public Section {
            rows = List.copyOf(rows);
            if (cut < 0) {
                throw new IllegalArgumentException("a section cut " + cut + " rows");
            }
        }
    }

    public static final StreamCodec<ByteBuf, ControlRowsPayload> STREAM_CODEC = Section.STREAM_CODEC
            .apply(ByteBufCodecs.list(MOST_SECTIONS)).map(ControlRowsPayload::new, ControlRowsPayload::sections);

    public ControlRowsPayload {
        sections = List.copyOf(sections);
        int rows = sections.stream().mapToInt(section -> section.rows().size()).sum();
        if (rows > MOST_ROWS) {
            throw new IllegalArgumentException(rows + " rows in one answer, over " + MOST_ROWS);
        }
    }

    /**
     * {@code text} cut to at most {@code most} characters, never between the two halves of a character outside the Basic Multilingual
     * Plane, so a long name is sent cut rather than failing its codec.
     */
    public static String cap(String text, int most) {
        if (text.length() <= most) {
            return text;
        }
        int end = Character.isHighSurrogate(text.charAt(most - 1)) ? most - 1 : most;
        return text.substring(0, end);
    }

    /** Client-side receiver, installed by the client entrypoint. Keeps this common class free of client-only references. */
    public static volatile Consumer<ControlRowsPayload> clientHandler = payload -> {};

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    static void handle(ControlRowsPayload payload, IPayloadContext context) {
        clientHandler.accept(payload);
    }
}
