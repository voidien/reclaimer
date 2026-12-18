package com.voidreclaimer.marks;

import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * One computer's panel on its player's HUD (docs/design/ui.md, "HUD Link", the {@code hud-link-cc} PR): its title, its text lines and its
 * gauges, each kept by the index the program gave it and shown in that order, gaps closed. Drawn by the HUD in its own style; never saved.
 * Pure.
 *
 * @param computer the computer's id
 * @param title    the computer's label, plain; empty for none, when the HUD names it "Computer #id"
 * @param lines    its text lines, by index
 * @param gauges   its gauges, by index
 * @param feed     the Hull Camera whose picture it shows under its gauges ({@code cam-display-feed}), or {@link #NO_FEED}
 */
public record ProgramPanel(int computer, String title, List<Line> lines, List<Gauge> gauges, int feed) {
    /** The longest line a program shows, in characters: a Holo Projector's. The HUD cuts it shorter where its room ends. */
    public static final int LONGEST_LINE = 48;
    /** The longest gauge label, in characters. */
    public static final int LONGEST_LABEL = 24;
    /** The longest title, in characters: a computer's label is cut here. */
    public static final int LONGEST_TITLE = 32;
    /** The most lines or gauges one panel can hold: past the highest {@code cc.hudLines} and {@code cc.hudGauges} allow. */
    public static final int MOST_ROWS = 64;
    /** A line or gauge with no colour of its own: the HUD's text colour, or its cyan for a gauge. */
    public static final int NO_COLOUR = -1;
    /** A panel showing no camera feed: a camera's id is never 0 ({@code CameraRules.NO_ID}). */
    public static final int NO_FEED = 0;

    /** One line: its index from 1, its plain text and its colour 0xRRGGBB or {@link #NO_COLOUR}. */
    public record Line(int index, String text, int colour) {
        public Line {
            text = Waypoint.clean(text, LONGEST_LINE);
            colour = colour < 0 ? NO_COLOUR : colour & 0xFFFFFF;
        }
    }

    /** One gauge: its index from 1, its plain label, its value from 0 to 1 and its colour 0xRRGGBB or {@link #NO_COLOUR}. */
    public record Gauge(int index, String label, float value, int colour) {
        public Gauge {
            label = Waypoint.clean(label, LONGEST_LABEL);
            value = Float.isNaN(value) ? 0f : Math.clamp(value, 0f, 1f);
            colour = colour < 0 ? NO_COLOUR : colour & 0xFFFFFF;
        }
    }

    private static final StreamCodec<ByteBuf, Line> LINE = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, Line::index,
            ByteBufCodecs.stringUtf8(LONGEST_LINE * 2), Line::text,
            ByteBufCodecs.INT, Line::colour,
            Line::new);
    private static final StreamCodec<ByteBuf, Gauge> GAUGE = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, Gauge::index,
            ByteBufCodecs.stringUtf8(LONGEST_LABEL * 2), Gauge::label,
            ByteBufCodecs.FLOAT, Gauge::value,
            ByteBufCodecs.INT, Gauge::colour,
            Gauge::new);

    /** To the player's client: at most {@link #MOST_ROWS} lines and gauges, the first by index, so a packet stays bounded. */
    public static final StreamCodec<ByteBuf, ProgramPanel> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, ProgramPanel::computer,
            ByteBufCodecs.stringUtf8(LONGEST_TITLE * 2), ProgramPanel::title,
            LINE.apply(ByteBufCodecs.list(MOST_ROWS)), panel -> first(panel.lines()),
            GAUGE.apply(ByteBufCodecs.list(MOST_ROWS)), panel -> first(panel.gauges()),
            ByteBufCodecs.VAR_INT, ProgramPanel::feed,
            ProgramPanel::new);

    public ProgramPanel {
        title = Waypoint.clean(title, LONGEST_TITLE);
        lines = lines.stream().sorted(Comparator.comparingInt(Line::index)).toList();
        gauges = gauges.stream().sorted(Comparator.comparingInt(Gauge::index)).toList();
        feed = Math.max(feed, NO_FEED);
    }

    /** A panel with no feed. */
    public ProgramPanel(int computer, String title, List<Line> lines, List<Gauge> gauges) {
        this(computer, title, lines, gauges, NO_FEED);
    }

    /** An empty panel for the computer {@code computer} titled {@code title}. */
    public static ProgramPanel empty(int computer, String title) {
        return new ProgramPanel(computer, title, List.of(), List.of());
    }

    public boolean isEmpty() {
        return lines.isEmpty() && gauges.isEmpty() && feed == NO_FEED;
    }

    public ProgramPanel titled(String newTitle) {
        return new ProgramPanel(computer, newTitle, lines, gauges, feed);
    }

    /** With line {@code index} set to {@code line}, or taken away for null. */
    public ProgramPanel withLine(int index, @Nullable Line line) {
        List<Line> next = new ArrayList<>(lines.stream().filter(old -> old.index() != index).toList());
        if (line != null) {
            next.add(line);
        }
        return new ProgramPanel(computer, title, next, gauges, feed);
    }

    /** With gauge {@code index} set to {@code gauge}, or taken away for null. */
    public ProgramPanel withGauge(int index, @Nullable Gauge gauge) {
        List<Gauge> next = new ArrayList<>(gauges.stream().filter(old -> old.index() != index).toList());
        if (gauge != null) {
            next.add(gauge);
        }
        return new ProgramPanel(computer, title, lines, next, feed);
    }

    /** Showing camera {@code camera}'s feed, or none for {@link #NO_FEED}. */
    public ProgramPanel withFeed(int camera) {
        return new ProgramPanel(computer, title, lines, gauges, camera);
    }

    /** Whether line {@code index} is set. */
    public boolean hasLine(int index) {
        return lines.stream().anyMatch(line -> line.index() == index);
    }

    /** Whether gauge {@code index} is set. */
    public boolean hasGauge(int index) {
        return gauges.stream().anyMatch(gauge -> gauge.index() == index);
    }

    private static <T> List<T> first(List<T> list) {
        return list.size() <= MOST_ROWS ? list : list.subList(0, MOST_ROWS);
    }
}
