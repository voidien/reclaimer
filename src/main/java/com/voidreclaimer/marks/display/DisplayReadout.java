package com.voidreclaimer.marks.display;

import com.voidreclaimer.marks.ProgramPanel;
import com.voidreclaimer.marks.ar.ArGroup;
import com.voidreclaimer.marks.ar.ArLimits;
import com.voidreclaimer.marks.ar.ArShape;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import javax.annotation.Nullable;

/**
 * The text of {@code /vrclient ar} and {@code /vrclient ar pick} ({@code ar-debug}; docs/debug-commands.md): what a client holds of the
 * {@code world} and {@code hud} displays, by computer and layer, against the limits, and what the eye ray meets among the world's objects.
 * The GameTests print the same lines when a client's copy and the server's scene differ. Pure: the caller hands over what it holds.
 */
public final class DisplayReadout {
    private DisplayReadout() {}

    /**
     * The world display: a line for all of it, then a line a computer (its layers, objects and triangles against {@code limits}, and
     * how long since its last change, from {@code changed}, by game time, and {@code now}) and, when {@code layers}, a line each of its
     * layers (frame, place, shown, its objects by kind and how many take look and click events).
     */
    public static List<String> world(Map<Integer, Map<String, ArGroup>> computers, Map<Integer, Long> changed, long now, ArLimits limits,
            boolean layers) {
        List<String> out = new ArrayList<>();
        int layerCount = computers.values().stream().mapToInt(Map::size).sum();
        int objects = computers.values().stream().flatMap(groups -> groups.values().stream()).mapToInt(group -> group.shapes().size()).sum();
        if (computers.isEmpty()) {
            out.add("world: nothing held");
            return out;
        }
        out.add("world: " + computers.size() + (computers.size() == 1 ? " computer, " : " computers, ") + layerCount
                + (layerCount == 1 ? " layer, " : " layers, ") + objects + (objects == 1 ? " object" : " objects"));
        for (Map.Entry<Integer, Map<String, ArGroup>> computer : computers.entrySet()) {
            Map<String, ArGroup> groups = computer.getValue();
            int shapes = groups.values().stream().mapToInt(group -> group.shapes().size()).sum();
            int triangles = groups.values().stream().mapToInt(ArGroup::triangles).sum();
            Long at = changed.get(computer.getKey());
            String when = at == null ? "no change seen" : "changed " + (now - at) + " ticks ago (tick " + at + ")";
            out.add("#" + computer.getKey() + ": layers " + groups.size() + "/" + limits.groups() + ", objects " + shapes + "/" + limits.shapes()
                    + ", triangles " + triangles + "/" + limits.triangles() + ", " + when);
            if (layers) {
                for (Map.Entry<String, ArGroup> layer : groups.entrySet()) {
                    out.add("  " + layer.getKey() + ": " + layer(layer.getValue()));
                }
            }
        }
        return out;
    }

    /** One layer: its frame, place, shown or hidden, and its objects by kind, with how many are {@code interact}. */
    static String layer(ArGroup group) {
        Map<String, Integer> kinds = new TreeMap<>();
        int interact = 0;
        for (ArShape shape : group.shapes().values()) {
            kinds.merge(shape.form().kind().id(), 1, Integer::sum);
            interact += shape.interact() ? 1 : 0;
        }
        StringBuilder line = new StringBuilder(frame(group)).append(" at ").append(number(group.x())).append(' ')
                .append(number(group.y())).append(' ').append(number(group.z()));
        line.append(group.shown() ? ", shown, " : ", hidden, ").append(group.shapes().size()).append(group.shapes().size() == 1 ? " object" : " objects");
        if (!kinds.isEmpty()) {
            StringBuilder parts = new StringBuilder();
            kinds.forEach((kind, count) -> parts.append(parts.isEmpty() ? "" : ", ").append(kind).append(' ').append(count));
            line.append(" (").append(parts).append(')');
        }
        return line.append(", ").append(interact).append(" interact").toString();
    }

    /** The frame as a program names it: {@code world}, {@code body}, {@code head} or {@code vessel <id>}. */
    static String frame(ArGroup group) {
        return switch (group.frame()) {
            case WORLD -> "world";
            case PLAYER -> group.anchor().id();
            case VESSEL -> group.vessel() == null ? "vessel (its own)" : "vessel " + group.vessel();
        };
    }

    /** The HUD display: a line for all of it against the limits, then a line a computer's panel. */
    public static List<String> hud(List<ProgramPanel> panels, int mostLines, int mostGauges) {
        List<String> out = new ArrayList<>();
        if (panels.isEmpty()) {
            out.add("hud: nothing held");
            return out;
        }
        int lines = panels.stream().mapToInt(panel -> panel.lines().size()).sum();
        int gauges = panels.stream().mapToInt(panel -> panel.gauges().size()).sum();
        out.add("hud: " + panels.size() + (panels.size() == 1 ? " panel, " : " panels, ") + "lines " + lines + "/" + mostLines + ", gauges "
                + gauges + "/" + mostGauges);
        for (ProgramPanel panel : panels) {
            out.add("#" + panel.computer() + " \"" + panel.title() + "\": " + count(panel.lines().size(), "line") + ", "
                    + count(panel.gauges().size(), "gauge") + (panel.feed() == ProgramPanel.NO_FEED ? "" : ", feed camera " + panel.feed()));
        }
        return out;
    }

    /**
     * The nearest object of the world display on the eye ray, interactive or not: its computer, layer, id and kind, how far, whether it
     * takes look and click events and is seen through blocks, and whether the block looked at stands nearer.
     */
    public record Probe(int computer, String layer, String id, String kind, double distance, boolean interact, boolean through,
            boolean behindBlock) {}

    /**
     * {@code /vrclient ar pick}: {@code nearest} (null for nothing within {@code reach} blocks) and why the picker would or would not
     * take it, then what the picker looks at now and the last look it sent, each {@code "#computer layer/id"} or null.
     */
    public static List<String> pick(@Nullable Probe nearest, double reach, @Nullable String looked, @Nullable String sent) {
        List<String> out = new ArrayList<>();
        if (nearest == null) {
            out.add("pick: no object on the look within " + number(reach) + " blocks");
        } else {
            out.add("pick: #" + nearest.computer() + " " + nearest.layer() + "/" + nearest.id() + " (" + nearest.kind() + ") at "
                    + String.format(Locale.ROOT, "%.2f", nearest.distance()) + " blocks, interact " + yes(nearest.interact()) + ", through "
                    + yes(nearest.through()));
            if (!nearest.interact()) {
                out.add("  no events: it was put without interact = true");
            } else if (nearest.behindBlock()) {
                out.add("  no events: the block looked at is nearer, and it is not through = true");
            } else {
                out.add("  takes look and click events");
            }
        }
        out.add("picker: looks at " + (looked == null ? "nothing" : looked) + "; last look sent " + (sent == null ? "none" : sent));
        return out;
    }

    /** How the picker and the readout name an object: {@code "#computer layer/id"}. */
    public static String name(int computer, String layer, String id) {
        return "#" + computer + " " + layer + "/" + id;
    }

    private static String count(int count, String what) {
        return count + " " + what + (count == 1 ? "" : "s");
    }

    private static String yes(boolean value) {
        return value ? "yes" : "no";
    }

    private static String number(double value) {
        return value == Math.rint(value) && Math.abs(value) < 1e15 ? Long.toString((long) value) : String.format(Locale.ROOT, "%.2f", value);
    }
}
