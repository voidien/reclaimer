package com.voidreclaimer.client.hud;

import com.voidreclaimer.marks.ProgramPanel;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import java.util.function.ToIntFunction;

/**
 * Where the program panels go ({@link ProgramPanelsLayer}): one column against the screen's right edge, each computer's panel on its own
 * plate, its title over its lines and then its gauges, the panels stacked downward in the order the server sends them, {@link #GAP} apart.
 * Every panel is as wide as the widest row over them all, from {@link #NARROWEST} to the room given (the whole room when a panel shows a
 * camera feed, its picture under its gauges, the column's width at 16 by 9); a longer row is cut with "...". Rows
 * that would pass the room's bottom are left out, and the last row placed then says "..." in place of its own text, so a cut never passes
 * for the end. Pure, so it is tested without a game.
 */
public final class ProgramPanelsLayout {
    /** A text row, as the HUD's rows. */
    static final int ROW = HudPiece.ROW;
    /** A gauge: its label row and a 3 px bar under it. */
    static final int GAUGE_ROW = ROW + 4;
    static final int BAR = 3;
    /** Between two panels' plates. */
    static final int GAP = 2 * HudPlate.PAD + 2;
    static final int NARROWEST = 60;
    static final String CUT = "...";
    /** Over a feed's picture, inside its row. */
    static final int FEED_GAP = 2;

    /** What a row is: a feed is the camera picture under a panel's gauges ({@code cam-display-feed}). */
    enum Kind { TITLE, LINE, GAUGE, FEED }

    /**
     * One row placed.
     *
     * @param kind   what it is
     * @param y      its top
     * @param text   its text, cut to the width; a gauge's label
     * @param colour its colour from its program, or {@link ProgramPanel#NO_COLOUR}
     * @param value  a gauge's value, 0 to 1
     * @param camera a feed's camera id, else {@link ProgramPanel#NO_FEED}
     * @param height how tall it is: {@link #ROW}, {@link #GAUGE_ROW}, or a feed's {@link #FEED_GAP} and picture
     */
    record Row(Kind kind, int y, String text, int colour, float value, int camera, int height) {
        Row(Kind kind, int y, String text, int colour, float value) {
            this(kind, y, text, colour, value, ProgramPanel.NO_FEED, kind == Kind.GAUGE ? GAUGE_ROW : ROW);
        }
    }

    /** One panel's plate, from {@code top} to {@code bottom}. */
    record Plate(int top, int bottom) {}

    /** The rows and plates, and the column's width. */
    record Placed(int width, List<Row> rows, List<Plate> plates, boolean cut) {
        static final Placed NONE = new Placed(0, List.of(), List.of(), false);
    }

    private ProgramPanelsLayout() {}

    /** A gauge's value as its row shows it: "82%". */
    static String percent(float value) {
        return Math.round(value * 100) + "%";
    }

    /** A feed's picture height for a column {@code width} wide: the camera's 16 by 9. */
    static int pictureHigh(int width) {
        return Math.round(width * 9 / 16f);
    }

    /**
     * Places {@code panels} from {@code top} down to {@code bottom}, at most {@code room} wide, with {@code width} measuring text and
     * {@code title} naming each panel.
     */
    static Placed place(List<ProgramPanel> panels, Function<ProgramPanel, String> title, ToIntFunction<String> width, int top, int bottom, int room) {
        if (panels.isEmpty() || room <= 0) {
            return Placed.NONE;
        }
        int widest = NARROWEST;
        for (ProgramPanel panel : panels) {
            widest = Math.max(widest, width.applyAsInt(title.apply(panel)));
            for (ProgramPanel.Line line : panel.lines()) {
                widest = Math.max(widest, width.applyAsInt(line.text()));
            }
            for (ProgramPanel.Gauge gauge : panel.gauges()) {
                widest = Math.max(widest, width.applyAsInt(gauge.label() + " 100%"));
            }
        }
        // A feed's picture takes the whole room, as big as the column may be.
        boolean anyFeed = panels.stream().anyMatch(panel -> panel.feed() != ProgramPanel.NO_FEED);
        int columnWidth = anyFeed ? room : Math.min(room, widest);
        List<Row> rows = new ArrayList<>();
        List<Plate> plates = new ArrayList<>();
        int y = top;
        boolean cut = false;
        for (ProgramPanel panel : panels) {
            List<Row> own = new ArrayList<>();
            own.add(new Row(Kind.TITLE, 0, title.apply(panel), ProgramPanel.NO_COLOUR, 0f));
            for (ProgramPanel.Line line : panel.lines()) {
                own.add(new Row(Kind.LINE, 0, line.text(), line.colour(), 0f));
            }
            for (ProgramPanel.Gauge gauge : panel.gauges()) {
                own.add(new Row(Kind.GAUGE, 0, gauge.label(), gauge.colour(), gauge.value()));
            }
            if (panel.feed() != ProgramPanel.NO_FEED) {
                own.add(new Row(Kind.FEED, 0, "", ProgramPanel.NO_COLOUR, 0f, panel.feed(), FEED_GAP + pictureHigh(columnWidth)));
            }
            int panelTop = y;
            int placed = 0;
            for (Row row : own) {
                int height = row.height();
                if (y + height > bottom) {
                    cut = true;
                    break;
                }
                int labelRoom = row.kind() == Kind.GAUGE ? columnWidth - width.applyAsInt(" " + percent(row.value())) : columnWidth;
                rows.add(new Row(row.kind(), y, fit(row.text(), labelRoom, width), row.colour(), row.value(), row.camera(), height));
                y += height;
                placed++;
            }
            if (placed > 0) {
                plates.add(new Plate(panelTop, y - 1));
            }
            if (cut) {
                break;
            }
            y += GAP;
        }
        if (cut && !rows.isEmpty()) {
            Row last = rows.removeLast();
            rows.add(new Row(Kind.LINE, last.y(), CUT, ProgramPanel.NO_COLOUR, 0f));
            if ((last.kind() == Kind.GAUGE || last.kind() == Kind.FEED) && !plates.isEmpty()) {
                Plate plate = plates.removeLast();
                plates.add(new Plate(plate.top(), last.y() + ROW - 1));
            }
        }
        return new Placed(columnWidth, List.copyOf(rows), List.copyOf(plates), cut);
    }

    /** {@code text} cut with "..." to {@code room} wide; whole when it fits. */
    static String fit(String text, int room, ToIntFunction<String> width) {
        if (width.applyAsInt(text) <= room) {
            return text;
        }
        int end = text.length();
        while (end > 0 && width.applyAsInt(text.substring(0, end).stripTrailing() + CUT) > room) {
            end--;
        }
        return text.substring(0, end).stripTrailing() + CUT;
    }
}
