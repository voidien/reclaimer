package com.voidreclaimer.debug;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.core.BlockPos;

/**
 * {@code /void_reclaimer debug propulsion}: the Create Propulsion thrusters a Helm took (i100, {@code ship/PropulsionThrusters}) and has not
 * given back. A Helm that is broken or unloaded while it flies keeps them on its saved list, deaf to their redstone until it gives them back,
 * and nothing showed that list. Pure, so the wording can be tested; {@code PropulsionThrusters.rows} reads the world.
 */
public final class PropulsionReadout {
    private PropulsionReadout() {}

    /** Where a listed thruster stands now. */
    public enum State {
        /** Its chunk is loaded and a Propulsion thruster that pushes is there. */
        THERE("there"),
        /** Its chunk is not loaded, so the Helm cannot give it back yet. */
        UNLOADED("its chunk is not loaded"),
        /** Its chunk is loaded and no thruster that pushes is there (broken, merged into a multiblock, or another block). */
        GONE("gone");

        private final String words;

        State(String words) {
            this.words = words;
        }

        String words() {
            return words;
        }
    }

    /**
     * One thruster on a Helm's list: its place from the Helm in the Helm's own frame and in the level, where it stands now, the mode and
     * digital input the Helm will give back, and (when it is there) the mode and input it has now.
     */
    public record Row(BlockPos offset, BlockPos at, State state, String oldMode, float oldInput, String nowMode, float nowInput) {}

    /** The readout of {@code rows}, the Helm's list in order; the numbers are the indexes {@code forget} takes. */
    public static List<String> lines(List<Row> rows) {
        List<String> lines = new ArrayList<>();
        if (rows.isEmpty()) {
            lines.add("This Helm has taken no Propulsion thrusters");
            return lines;
        }
        lines.add("This Helm has taken " + rows.size() + " Propulsion thruster" + (rows.size() == 1 ? "" : "s")
                + " and not given " + (rows.size() == 1 ? "it" : "them") + " back");
        for (int i = 0; i < rows.size(); i++) {
            Row row = rows.get(i);
            String now = row.state() == State.THERE ? "now " + row.nowMode() + " at " + percent(row.nowInput()) : row.state().words();
            lines.add("  " + i + ": " + place(row.at()) + " (" + place(row.offset()) + " from the Helm), " + now
                    + "; gives back " + row.oldMode() + " at " + percent(row.oldInput()));
        }
        lines.add("A Helm that is not flying gives each back as soon as its chunk is loaded; `forget` drops one now (a flying Helm takes it again).");
        return lines;
    }

    /** What {@code forget} did: how many it gave back to their old mode and how many it only dropped from the list (unloaded or gone). */
    public static String forgot(int gaveBack, int dropped) {
        if (gaveBack + dropped == 0) {
            return "Nothing on the list to forget";
        }
        return "Gave " + gaveBack + " back to its old mode and forgot " + dropped + " more (unloaded or gone: Propulsion loads each as NORMAL)";
    }

    private static String place(BlockPos pos) {
        return pos.getX() + " " + pos.getY() + " " + pos.getZ();
    }

    private static String percent(float input) {
        return String.format(Locale.ROOT, "%d%%", Math.round(input * 100f));
    }
}
