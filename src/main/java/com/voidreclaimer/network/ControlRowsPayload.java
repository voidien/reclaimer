package com.voidreclaimer.network;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.control.GridRow;
import com.voidreclaimer.link.FarScreenRow;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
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
 * #MOST_ROWS}: a later section (a relay's grid, the drones) fits in that or raises it with the size test. A row carries at most {@link
 * #MOST_ROW_SETTINGS} settings and an answer at most {@link #MOST_SETTINGS} ({@code control-setting-rows}), each value's text at most
 * {@link #VALUE_BYTES} bytes ({@link #fit}).
 *
 * @param sections the sections, in the order the tab shows them
 */
public record ControlRowsPayload(List<Section> sections) implements CustomPacketPayload {
    public static final Type<ControlRowsPayload> TYPE = new Type<>(VoidReclaimer.id("control_rows"));
    /** The far screens list's section, the Remote tab folded into Control. */
    public static final ResourceLocation REMOTE = VoidReclaimer.id("remote");
    /** A section's kind: a far grid one of the player's relays reaches ({@code control/RelayGrids}), its ship loaded, named by the ship. */
    public static final ResourceLocation RELAY_GRID = VoidReclaimer.id("relay_grid");
    /** A section's kind: a far grid whose ship is not loaded, a header with no rows, named by its relay's place. */
    public static final ResourceLocation RELAY_GRID_UNLOADED = VoidReclaimer.id("relay_grid_unloaded");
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
    /** The most settings one row carries. */
    public static final int MOST_ROW_SETTINGS = 16;
    /** The most settings one answer carries, all rows together: rows past it are sent with none. */
    public static final int MOST_SETTINGS = 256;
    /** The most options a choice a row carries offers: a choice with more is left off the row. */
    public static final int MOST_OPTIONS = 8;
    /** The most characters of an option's id a row carries: a choice with a longer one is left off the row. */
    public static final int OPTION_CHARS = 32;
    /** The most bytes a setting's value text takes on the wire: a longer one is sent as {@link #VALUE_CHARS} characters of its plain text. */
    public static final int VALUE_BYTES = 128;
    /** The most characters of a value text sent plain, when the text as built took over {@link #VALUE_BYTES}. */
    public static final int VALUE_CHARS = 32;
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
     * @param settings its settings a row may show now, in row order ({@code control/Controls#settingsOf}), at most {@link #MOST_ROW_SETTINGS}
     */
    public record Row(GlobalPos place, Optional<ResourceLocation> block, ResourceLocation kind, double distance, String status, float strength,
            Optional<String> name, List<String> lines, Optional<UUID> id, List<Setting> settings) {
        private static final StreamCodec<ByteBuf, Optional<ResourceLocation>> BLOCK_CODEC = ByteBufCodecs.optional(ResourceLocation.STREAM_CODEC);
        private static final StreamCodec<ByteBuf, String> STATUS_CODEC = ByteBufCodecs.stringUtf8(STATUS_CHARS);
        private static final StreamCodec<ByteBuf, Optional<String>> NAME_CODEC = ByteBufCodecs.optional(ByteBufCodecs.stringUtf8(NAME_CHARS));
        private static final StreamCodec<ByteBuf, List<String>> LINES_CODEC = ByteBufCodecs.stringUtf8(LINE_CHARS).apply(ByteBufCodecs.list(MOST_LINES));
        private static final StreamCodec<ByteBuf, Optional<UUID>> ID_CODEC = ByteBufCodecs.optional(UUIDUtil.STREAM_CODEC);
        private static final StreamCodec<RegistryFriendlyByteBuf, List<Setting>> SETTINGS_CODEC = Setting.STREAM_CODEC.apply(ByteBufCodecs.list(MOST_ROW_SETTINGS));
        /** Written by hand: ten fields, more than a composite codec takes. */
        public static final StreamCodec<RegistryFriendlyByteBuf, Row> STREAM_CODEC = StreamCodec.of((buf, row) -> {
            GlobalPos.STREAM_CODEC.encode(buf, row.place());
            BLOCK_CODEC.encode(buf, row.block());
            ResourceLocation.STREAM_CODEC.encode(buf, row.kind());
            ByteBufCodecs.DOUBLE.encode(buf, row.distance());
            STATUS_CODEC.encode(buf, row.status());
            ByteBufCodecs.FLOAT.encode(buf, row.strength());
            NAME_CODEC.encode(buf, row.name());
            LINES_CODEC.encode(buf, row.lines());
            ID_CODEC.encode(buf, row.id());
            SETTINGS_CODEC.encode(buf, row.settings());
        }, buf -> new Row(GlobalPos.STREAM_CODEC.decode(buf), BLOCK_CODEC.decode(buf), ResourceLocation.STREAM_CODEC.decode(buf),
                ByteBufCodecs.DOUBLE.decode(buf), STATUS_CODEC.decode(buf), ByteBufCodecs.FLOAT.decode(buf), NAME_CODEC.decode(buf),
                LINES_CODEC.decode(buf), ID_CODEC.decode(buf), SETTINGS_CODEC.decode(buf)));

        public Row {
            lines = List.copyOf(lines);
            settings = List.copyOf(settings);
        }

        /**
         * A block row ({@code GridRow.BLOCK}) as the far list knows it, with no name, lines, id or settings; the {@code with} methods
         * add the rest. A new field gets a default here and a {@code with} method, so a caller that never sets it does not change.
         */
        public static Row of(GlobalPos place, Optional<ResourceLocation> block, double distance, String status, float strength) {
            return new Row(place, block, GridRow.BLOCK, distance, status, strength, Optional.empty(), List.of(), Optional.empty(), List.of());
        }

        /** {@link #of(GlobalPos, Optional, double, String, float)} from a far list row. */
        public static Row of(FarScreenRow far) {
            return of(far.place(), far.kind(), far.distance(), far.status(), far.strength());
        }

        public Row withKind(ResourceLocation kind) {
            return new Row(place, block, kind, distance, status, strength, name, lines, id, settings);
        }

        public Row withName(String name) {
            return new Row(place, block, kind, distance, status, strength, Optional.of(name), lines, id, settings);
        }

        public Row withLines(List<String> lines) {
            return new Row(place, block, kind, distance, status, strength, name, lines, id, settings);
        }

        public Row withId(Optional<UUID> id) {
            return new Row(place, block, kind, distance, status, strength, name, lines, id, settings);
        }

        public Row withSettings(List<Setting> settings) {
            return new Row(place, block, kind, distance, status, strength, name, lines, id, settings);
        }
    }

    /**
     * One setting on a row ({@code api/control/ControlSetting}), one the block shows now: a setting not shown is left off the row.
     *
     * @param id      the setting's id in {@code void_reclaimer:control_setting}, which a write names
     * @param kind    what it is, with what it is now
     * @param display what the row shows as its value, built on the server ({@link #fit}: at most {@link #VALUE_BYTES} bytes)
     * @param active  whether it can be changed now; one not active is greyed and a write to it refused
     */
    public record Setting(ResourceLocation id, Kind kind, Component display, boolean active) {
        public static final StreamCodec<RegistryFriendlyByteBuf, Setting> STREAM_CODEC = StreamCodec.composite(
                ResourceLocation.STREAM_CODEC, Setting::id,
                Kind.STREAM_CODEC, Setting::kind,
                ComponentSerialization.TRUSTED_STREAM_CODEC, Setting::display,
                ByteBufCodecs.BOOL, Setting::active,
                Setting::new);
    }

    /** A setting's kind and what it is now; the kinds are {@code ControlSetting}'s, fixed by design. */
    public sealed interface Kind {
        byte TOGGLE = 0;
        byte CHOICE = 1;
        byte SLIDER = 2;
        StreamCodec<ByteBuf, List<String>> OPTIONS_CODEC = ByteBufCodecs.stringUtf8(OPTION_CHARS).apply(ByteBufCodecs.list(MOST_OPTIONS));
        StreamCodec<ByteBuf, Kind> STREAM_CODEC = StreamCodec.of((buf, kind) -> {
            switch (kind) {
                case Toggle toggle -> {
                    buf.writeByte(TOGGLE);
                    buf.writeBoolean(toggle.on());
                }
                case Choice choice -> {
                    buf.writeByte(CHOICE);
                    OPTIONS_CODEC.encode(buf, choice.options());
                    ByteBufCodecs.VAR_INT.encode(buf, choice.chosen());
                }
                case Slider slider -> {
                    buf.writeByte(SLIDER);
                    buf.writeDouble(slider.min());
                    buf.writeDouble(slider.max());
                    buf.writeDouble(slider.step());
                    buf.writeDouble(slider.bigStep());
                    buf.writeDouble(slider.value());
                }
            }
        }, buf -> {
            byte tag = buf.readByte();
            return switch (tag) {
                case TOGGLE -> new Toggle(buf.readBoolean());
                case CHOICE -> new Choice(OPTIONS_CODEC.decode(buf), ByteBufCodecs.VAR_INT.decode(buf));
                case SLIDER -> new Slider(buf.readDouble(), buf.readDouble(), buf.readDouble(), buf.readDouble(), buf.readDouble());
                default -> throw new io.netty.handler.codec.DecoderException("no setting kind " + tag);
            };
        });

        /** On or off. */
        record Toggle(boolean on) implements Kind {}

        /**
         * One of {@code options}, in the order a row steps through them.
         *
         * @param chosen the index of the option it is now, or -1 when it is none of them (a block that has none)
         */
        record Choice(List<String> options, int chosen) implements Kind {
            public Choice {
                options = List.copyOf(options);
            }
        }

        /** A number between {@code min} and {@code max} for this block now, stepped by {@code step}, a Shift-click by {@code bigStep}. */
        record Slider(double min, double max, double step, double bigStep, double value) implements Kind {}
    }

    /**
     * {@code display} as a row sends it: itself when it takes at most {@link #VALUE_BYTES} bytes on the wire, otherwise its plain text cut to
     * {@link #VALUE_CHARS} characters, so an addon's long value text never makes the answer too big for one packet.
     */
    public static Component fit(Component display, RegistryAccess registries) {
        RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), registries);
        try {
            ComponentSerialization.TRUSTED_STREAM_CODEC.encode(buf, display);
            if (buf.readableBytes() <= VALUE_BYTES) {
                return display;
            }
        } finally {
            buf.release();
        }
        return Component.literal(cap(display.getString(), VALUE_CHARS));
    }

    /**
     * One section: what it is ({@code api/control/GridInfo}'s kinds for a grid, {@link #REMOTE} for the far list), its name when it has
     * one, its rows in the server's order, and how many rows a cap cut from it.
     */
    public record Section(ResourceLocation kind, Optional<String> name, List<Row> rows, int cut) {
        public static final StreamCodec<RegistryFriendlyByteBuf, Section> STREAM_CODEC = StreamCodec.composite(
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

    public static final StreamCodec<RegistryFriendlyByteBuf, ControlRowsPayload> STREAM_CODEC = Section.STREAM_CODEC
            .apply(ByteBufCodecs.list(MOST_SECTIONS)).map(ControlRowsPayload::new, ControlRowsPayload::sections);

    public ControlRowsPayload {
        sections = List.copyOf(sections);
        int rows = sections.stream().mapToInt(section -> section.rows().size()).sum();
        if (rows > MOST_ROWS) {
            throw new IllegalArgumentException(rows + " rows in one answer, over " + MOST_ROWS);
        }
        int settings = sections.stream().flatMap(section -> section.rows().stream()).mapToInt(row -> row.settings().size()).sum();
        if (settings > MOST_SETTINGS) {
            throw new IllegalArgumentException(settings + " settings in one answer, over " + MOST_SETTINGS);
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
