package com.voidreclaimer.display;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.registry.ModCodecs;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/**
 * What a Holo Projector shows. Immutable: every change makes a new value, so a projector can tell whether anything changed.
 * The last writer wins: a program's text switches to {@link Mode#TEXT}, choosing a source switches to {@link Mode#READOUT}.
 * The modes are a registry, {@code void_reclaimer:holo_mode} ({@link HoloModes}); this record only keeps the id.
 *
 * @param lines     up to {@link #MAX_LINES} lines; trailing blank lines are dropped
 * @param color     colour of lines that have none of their own, 0xRRGGBB
 * @param mode      what the projector is showing, an id in {@code void_reclaimer:holo_mode} (an unknown id is kept)
 * @param source    the readout kind (registry id; an unknown id is kept and shows nothing)
 * @param scale     size of the picture, {@link #MIN_SCALE} to {@link #MAX_SCALE}
 * @param height    blocks from the top of the projector to the picture, 0 to {@link #MAX_HEIGHT}
 * @param billboard whether the picture turns to the viewer
 * @param subject   what {@link Mode#MODEL} shows, a GeckoLib model id, which globe {@link Mode#GLOBE} shows, or {@link #NETWORK} for a
 *                  {@link Mode#MAP} of relays and {@link #CONTACTS} for one of a Vessel Sensor's contacts, not of blocks; unused by the others
 * @param progress  what a globe shows, from the server; see {@link HoloGlobes}
 */
public record HoloDisplay(List<Line> lines, int color, ResourceLocation mode, ResourceLocation source, float scale, float height, boolean billboard, String subject, HoloGlobes.Progress progress) {
    /** The {@code subject} of a map of the relays. */
    public static final String NETWORK = "network";
    /** The {@code subject} of a map of what a Vessel Sensor sees. */
    public static final String CONTACTS = "contacts";
    public static final int MAX_LINES = 8;
    public static final int MAX_CHARS = 48;
    public static final int DEFAULT_COLOR = 0x7FDFFF;
    /** A line with this colour uses the display's. */
    public static final int NO_COLOR = -1;
    public static final float MIN_SCALE = 0.25f;
    public static final float MAX_SCALE = 4f;
    public static final float MAX_HEIGHT = 4f;
    public static final ResourceLocation DEFAULT_SOURCE = VoidReclaimer.id("clock");
    public static final HoloDisplay EMPTY = new HoloDisplay(List.of(), DEFAULT_COLOR, Mode.TEXT, DEFAULT_SOURCE, 1f, 0.5f, true, "", HoloGlobes.Progress.NONE);

    /**
     * The built-in modes' ids. Saves before the registry wrote them bare ({@code "text"}), which reads as ours, so they keep
     * their meaning.
     */
    public static final class Mode {
        public static final ResourceLocation TEXT = VoidReclaimer.id("text");
        public static final ResourceLocation READOUT = VoidReclaimer.id("readout");
        public static final ResourceLocation MODEL = VoidReclaimer.id("model");
        public static final ResourceLocation BODY = VoidReclaimer.id("body");
        public static final ResourceLocation GLOBE = VoidReclaimer.id("globe");
        public static final ResourceLocation SHIP = VoidReclaimer.id("ship");
        public static final ResourceLocation MAP = VoidReclaimer.id("map");
        /** What computers beside it drew through the {@code display} global (display-holo). */
        public static final ResourceLocation SCENE = VoidReclaimer.id("scene");

        private Mode() {}
    }

    /** One line of text and its colour ({@link #NO_COLOR} for the display's). */
    public record Line(String text, int color) {
        public static final Line BLANK = new Line("", NO_COLOR);
        public static final Codec<Line> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.STRING.optionalFieldOf("text", "").forGetter(Line::text),
                Codec.INT.optionalFieldOf("color", NO_COLOR).forGetter(Line::color)
        ).apply(instance, Line::new));

        public Line {
            text = HoloText.clean(text);
            color = color < 0 ? NO_COLOR : color & 0xFFFFFF;
        }
    }

    public static final Codec<HoloDisplay> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Line.CODEC.listOf().lenientOptionalFieldOf("lines", List.of()).forGetter(HoloDisplay::lines),
            Codec.INT.optionalFieldOf("color", DEFAULT_COLOR).forGetter(HoloDisplay::color),
            ModCodecs.ID.lenientOptionalFieldOf("mode", Mode.TEXT).forGetter(HoloDisplay::mode),
            ModCodecs.ID.lenientOptionalFieldOf("source", DEFAULT_SOURCE).forGetter(HoloDisplay::source),
            Codec.FLOAT.optionalFieldOf("scale", 1f).forGetter(HoloDisplay::scale),
            Codec.FLOAT.optionalFieldOf("height", 0.5f).forGetter(HoloDisplay::height),
            Codec.BOOL.optionalFieldOf("billboard", true).forGetter(HoloDisplay::billboard),
            Codec.STRING.optionalFieldOf("subject", "").forGetter(HoloDisplay::subject),
            HoloGlobes.Progress.CODEC.lenientOptionalFieldOf("progress", HoloGlobes.Progress.NONE).forGetter(HoloDisplay::progress)
    ).apply(instance, HoloDisplay::new));

    public HoloDisplay {
        lines = trim(lines);
        color &= 0xFFFFFF;
        scale = Mth.clamp(scale, MIN_SCALE, MAX_SCALE);
        height = Mth.clamp(height, 0f, MAX_HEIGHT);
    }

    private static List<Line> trim(List<Line> lines) {
        int end = Math.min(lines.size(), MAX_LINES);
        while (end > 0 && lines.get(end - 1).text().isEmpty()) {
            end--;
        }
        return List.copyOf(lines.subList(0, end));
    }

    /** Whether a line number (from 0) is one a projector can hold. */
    public static boolean fits(int index) {
        return index >= 0 && index < MAX_LINES;
    }

    /** The text of a line, empty past the last one. */
    public String text(int index) {
        return index >= 0 && index < lines.size() ? lines.get(index).text() : "";
    }

    /** Whether it shows this mode. */
    public boolean shows(ResourceLocation id) {
        return mode.equals(id);
    }

    /** The mode's name for a program: the bare path for ours ({@code "text"}), the whole id for an addon's. */
    public String modeName() {
        return mode.getNamespace().equals(VoidReclaimer.MOD_ID) ? mode.getPath() : mode.toString();
    }

    public List<String> texts() {
        return lines.stream().map(Line::text).toList();
    }

    /**
     * With one line written, as text; a line beyond the cap changes nothing.
     *
     * @param keepLines whether the lines shown stay, the shown mode's {@code keepsWrittenLines} (text keeps them, a
     *                  readout's are dropped first)
     */
    public HoloDisplay withLine(int index, String text, int lineColor, boolean keepLines) {
        if (!fits(index)) {
            return this;
        }
        List<Line> next = new ArrayList<>(keepLines ? lines : List.of());
        while (next.size() <= index) {
            next.add(Line.BLANK);
        }
        next.set(index, new Line(text, lineColor));
        return new HoloDisplay(next, color, Mode.TEXT, source, scale, height, billboard, subject, progress);
    }

    /** With all the text replaced. */
    public HoloDisplay withTexts(List<String> texts) {
        return new HoloDisplay(texts.stream().map(text -> new Line(text, NO_COLOR)).toList(), color, Mode.TEXT, source, scale, height, billboard, subject, progress);
    }

    /** The same picture with other lines: for a client's own message, nothing saved. */
    public HoloDisplay withLines(List<String> texts) {
        return withReadoutLines(texts);
    }

    /** With the readout's newest lines; the mode stays what it was. */
    public HoloDisplay withReadoutLines(List<String> texts) {
        return new HoloDisplay(texts.stream().map(text -> new Line(text, NO_COLOR)).toList(), color, mode, source, scale, height, billboard, subject, progress);
    }

    public HoloDisplay withColor(int value) {
        return new HoloDisplay(lines, value, mode, source, scale, height, billboard, subject, progress);
    }

    /** Showing a readout from now on. */
    public HoloDisplay withSource(ResourceLocation id) {
        return new HoloDisplay(lines, color, Mode.READOUT, id, scale, height, billboard, subject, progress);
    }

    /** Showing any mode from now on, with its own setting (empty for none) and no lines: for an addon's mode. */
    public HoloDisplay withMode(ResourceLocation id, String setting) {
        return new HoloDisplay(List.of(), color, id, source, scale, height, billboard, setting, progress);
    }

    /** Showing a GeckoLib model from now on. The server cannot tell whether it exists: a client without it says so. */
    public HoloDisplay withModel(ResourceLocation id) {
        return new HoloDisplay(List.of(), color, Mode.MODEL, source, scale, height, billboard, id.toString(), progress);
    }

    /** Showing the viewer's own body from now on. */
    public HoloDisplay withBody() {
        return new HoloDisplay(List.of(), color, Mode.BODY, source, scale, height, billboard, "", progress);
    }

    /** Showing a miniature of a ship from now on: the one the projector stands on, or the nearest. */
    public HoloDisplay withShip() {
        return new HoloDisplay(List.of(), color, Mode.SHIP, source, scale, height, billboard, "", progress);
    }

    /** Showing a top-down map of the blocks around the projector from now on. */
    public HoloDisplay withMap() {
        return new HoloDisplay(List.of(), color, Mode.MAP, source, scale, height, billboard, "", progress);
    }

    /** Showing a map of this level's relays from now on. */
    public HoloDisplay withNetworkMap() {
        return new HoloDisplay(List.of(), color, Mode.MAP, source, scale, height, billboard, NETWORK, progress);
    }

    /** Whether this is a map of the relays. */
    public boolean showsNetwork() {
        return mode.equals(Mode.MAP) && NETWORK.equals(subject);
    }

    /** Showing a map of the vessels the nearest Vessel Sensor sees from now on. */
    public HoloDisplay withContactMap() {
        return new HoloDisplay(List.of(), color, Mode.MAP, source, scale, height, billboard, CONTACTS, progress);
    }

    /** Whether this is a map of a Vessel Sensor's contacts. */
    public boolean showsContacts() {
        return mode.equals(Mode.MAP) && CONTACTS.equals(subject);
    }

    /**
     * Whether the client marks what moves about (bodies, helper drones, every ship it knows) on top of this map, as on the block and relay
     * maps. A contact map takes none: it shows only the vessels its sensor reaches and can pay to see, and the client knows of more.
     */
    public boolean takesClientDots() {
        return mode.equals(Mode.MAP) && !showsContacts();
    }

    /** Showing one of {@link HoloGlobes#NAMES} from now on. */
    public HoloDisplay withGlobe(String globe) {
        return new HoloDisplay(List.of(), color, Mode.GLOBE, source, scale, height, billboard, globe, progress);
    }

    /** With a globe's newest progress; the mode stays what it was. */
    public HoloDisplay withProgress(HoloGlobes.Progress value) {
        return new HoloDisplay(lines, color, mode, source, scale, height, billboard, subject, value);
    }

    public HoloDisplay withScale(float value) {
        return new HoloDisplay(lines, color, mode, source, value, height, billboard, subject, progress);
    }

    public HoloDisplay withHeight(float value) {
        return new HoloDisplay(lines, color, mode, source, scale, value, billboard, subject, progress);
    }

    public HoloDisplay withBillboard(boolean value) {
        return new HoloDisplay(lines, color, mode, source, scale, height, value, subject, progress);
    }
}
