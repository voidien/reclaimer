package com.voidreclaimer.marks;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiPredicate;
import javax.annotation.Nullable;

/**
 * One player's program panels ({@link ProgramPanel}, docs/design/ui.md, "HUD Link"): one panel a computer, stacked in the order the
 * computers first drew, and the limits they share. {@code cc.hudLines} lines and {@code cc.hudGauges} gauges is the total over all of
 * the player's computers, not each one's: a new line past it is refused, a line already there may always change. Each panel keeps the boot
 * of its computer it was drawn in ({@code ComputerBoots}); a draw from a later boot starts the panel afresh, so nothing a computer drew
 * before it rebooted stays. Pure; kept by {@link ProgramHud} on the server thread.
 */
public final class ProgramPanels {
    /** Refusals, as a program reads them. */
    public static final String NO_SUCH_LINE = "no_such_line";
    public static final String NO_SUCH_GAUGE = "no_such_gauge";
    public static final String TOO_MANY_LINES = "too_many_lines";
    public static final String TOO_MANY_GAUGES = "too_many_gauges";

    /** A computer's panel and the boot it was drawn in. */
    private record Drawn(long boot, ProgramPanel panel) {}

    private final Map<Integer, Drawn> byComputer = new LinkedHashMap<>();

    /** The panels, in the order they stack. */
    public List<ProgramPanel> panels() {
        return byComputer.values().stream().map(Drawn::panel).toList();
    }

    public boolean isEmpty() {
        return byComputer.isEmpty();
    }

    /** Lines shown over all the computers. */
    public int lines() {
        return byComputer.values().stream().mapToInt(drawn -> drawn.panel().lines().size()).sum();
    }

    /** Gauges shown over all the computers. */
    public int gauges() {
        return byComputer.values().stream().mapToInt(drawn -> drawn.panel().gauges().size()).sum();
    }

    /** The ids of the computers with a panel. */
    public List<Integer> computers() {
        return List.copyOf(byComputer.keySet());
    }

    /**
     * Sets line {@code index} (from 1 to {@code most}) of computer {@code computer}'s panel to {@code text}, or takes it away for null; the
     * panel is titled {@code title}. Null when done, or why not: {@link #NO_SUCH_LINE} for an index out of range, {@link #TOO_MANY_LINES}
     * for a new line when the player's computers show {@code most} already.
     */
    public @Nullable String setLine(int computer, long boot, String title, int index, @Nullable String text, int colour, int most) {
        if (index < 1 || index > most) {
            return NO_SUCH_LINE;
        }
        ProgramPanel panel = current(computer, boot, title);
        if (text != null && !panel.hasLine(index) && lines() - stale(computer, boot).lines().size() >= most) {
            return TOO_MANY_LINES;
        }
        put(computer, boot, panel.withLine(index, text == null ? null : new ProgramPanel.Line(index, text, colour)));
        return null;
    }

    /**
     * Replaces every line of computer {@code computer}'s panel with {@code texts}, numbered from 1, each in {@code colour}: refused whole
     * ({@link #TOO_MANY_LINES}) when the player's computers would show more than {@code most} with them.
     */
    public @Nullable String setLines(int computer, long boot, String title, List<String> texts, int colour, int most) {
        ProgramPanel panel = current(computer, boot, title);
        int others = lines() - stale(computer, boot).lines().size() - panel.lines().size();
        if (others + texts.size() > most) {
            return TOO_MANY_LINES;
        }
        List<ProgramPanel.Line> next = new ArrayList<>();
        for (int i = 0; i < texts.size(); i++) {
            next.add(new ProgramPanel.Line(i + 1, texts.get(i), colour));
        }
        put(computer, boot, panel.withLines(next));
        return null;
    }

    /** As {@link #setLine}, for gauge {@code index} with its label and value; {@link #NO_SUCH_GAUGE} or {@link #TOO_MANY_GAUGES}. */
    public @Nullable String setGauge(int computer, long boot, String title, int index, @Nullable String label, float value, int colour, int most) {
        if (index < 1 || index > most) {
            return NO_SUCH_GAUGE;
        }
        ProgramPanel panel = current(computer, boot, title);
        if (label != null && !panel.hasGauge(index) && gauges() - stale(computer, boot).gauges().size() >= most) {
            return TOO_MANY_GAUGES;
        }
        put(computer, boot, panel.withGauge(index, label == null ? null : new ProgramPanel.Gauge(index, label, value, colour)));
        return null;
    }

    /** Takes computer {@code computer}'s panel away; whether it had one. */
    public boolean clear(int computer) {
        return byComputer.remove(computer) != null;
    }

    /** Takes away every panel whose computer and boot {@code gone} says are gone; whether any went. */
    public boolean dropIf(BiPredicate<Integer, Long> gone) {
        return byComputer.entrySet().removeIf(entry -> gone.test(entry.getKey(), entry.getValue().boot()));
    }

    /** The computer's panel to draw on in boot {@code boot}: its own, retitled, or an empty one when it has none from this boot. */
    private ProgramPanel current(int computer, long boot, String title) {
        Drawn drawn = byComputer.get(computer);
        return drawn == null || drawn.boot() != boot ? ProgramPanel.empty(computer, title) : drawn.panel().titled(title);
    }

    /** What the computer drew in an earlier boot, which a draw now replaces: counted out of the totals. */
    private ProgramPanel stale(int computer, long boot) {
        Drawn drawn = byComputer.get(computer);
        return drawn == null || drawn.boot() == boot ? ProgramPanel.empty(computer, "") : drawn.panel();
    }

    private void put(int computer, long boot, ProgramPanel panel) {
        if (panel.isEmpty()) {
            byComputer.remove(computer);
        } else {
            byComputer.put(computer, new Drawn(boot, panel));
        }
    }
}
