package com.voidreclaimer.hull;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.DyeColor;

/**
 * What a {@link MarkingBlock} shows (the owner's answers n1225d-marks, 2026-12-25): one of a fixed set, each with its texture under
 * {@code block/marking/}, made by {@code tools/art/markings/make_markings.py}. Its name is what is saved, sent and used by a script, so none may
 * change. Drawn as if on a floor with its top to the north; {@code arms} are the sides its line runs out of there, by {@link #NORTH} and on.
 *
 * @param line what a line joins: only one of the same family; "" for what is no line
 * @param flips whether a mirror turns it round; letters and signs stay readable
 */
public record Marking(String name, Group group, String line, int arms, boolean flips) {
    /** The parts of the wheel, in its order. */
    public enum Group {
        LINES, ARROWS, NUMBERS, LETTERS, SIGNS, LANDING;

        public String nameKey() {
            return "marking_group.void_reclaimer." + name().toLowerCase(Locale.ROOT);
        }

        public List<Marking> markings() {
            return BY_GROUP.get(this);
        }
    }

    /** The sides of a marking as it lies on a floor, clockwise from its top: a bit each. */
    public static final int NORTH = 1;
    public static final int EAST = 2;
    public static final int SOUTH = 4;
    public static final int WEST = 8;

    private static final Map<String, Marking> ALL = new LinkedHashMap<>();
    private static final Map<Group, List<Marking>> BY_GROUP = new EnumMap<>(Group.class);

    public static final Marking LINE = line("line", "single", EAST | WEST);
    public static final Marking DASHED_LINE = line("dashed_line", "single", EAST | WEST);
    public static final Marking LINE_CORNER = line("line_corner", "single", EAST | SOUTH);
    public static final Marking LINE_TEE = line("line_tee", "single", EAST | SOUTH | WEST);
    public static final Marking LINE_CROSS = line("line_cross", "single", NORTH | EAST | SOUTH | WEST);
    public static final Marking DOUBLE_LINE = line("double_line", "double", EAST | WEST);
    public static final Marking DOUBLE_CORNER = line("double_corner", "double", EAST | SOUTH);
    public static final Marking HAZARD_STRIPES = line("hazard_stripes", "hazard", EAST | WEST);
    public static final Marking HAZARD_CORNER = line("hazard_corner", "hazard", EAST | SOUTH);
    public static final Marking ARROW = add("arrow", Group.ARROWS, true);
    public static final Marking LANDING_CIRCLE;

    static {
        for (String name : List.of("arrow_right", "arrow_left", "arrow_both_ways", "chevrons")) {
            add(name, Group.ARROWS, true);
        }
        for (char c = '0'; c <= '9'; c++) {
            add(String.valueOf(c), Group.NUMBERS, false);
        }
        for (char c = 'a'; c <= 'z'; c++) {
            add(String.valueOf(c), Group.LETTERS, false);
        }
        for (String name : List.of("caution", "high_voltage", "radiation", "fire", "moving_parts")) {
            add(name, Group.SIGNS, false);
        }
        LANDING_CIRCLE = add("landing_circle", Group.LANDING, true);
    }

    private static Marking line(String name, String family, int arms) {
        return add(new Marking(name, Group.LINES, family, arms, true));
    }

    private static Marking add(String name, Group group, boolean flips) {
        return add(new Marking(name, group, "", 0, flips));
    }

    private static Marking add(Marking marking) {
        ALL.put(marking.name, marking);
        BY_GROUP.computeIfAbsent(marking.group, group -> new ArrayList<>()).add(marking);
        return marking;
    }

    public static List<Marking> all() {
        return List.copyOf(ALL.values());
    }

    /** Every name, in the wheel's order. */
    public static Collection<String> names() {
        return Collections.unmodifiableSet(ALL.keySet());
    }

    /** The one of this name; null for none. */
    @Nullable
    public static Marking of(String name) {
        return ALL.get(name);
    }

    /** Whether a dye colours it: a warning sign stays yellow and black. */
    public boolean dyed() {
        return group != Group.SIGNS;
    }

    /** Its colour until it is dyed. */
    public DyeColor plain() {
        return line.equals("hazard") ? DyeColor.YELLOW : DyeColor.WHITE;
    }

    /** A line that is the same after half a turn, with two arms across from each other. */
    public boolean straight() {
        return arms == (EAST | WEST);
    }

    /** Its texture; a landing circle's is of the circle {@code wide} blocks across that it is a part of. */
    public String texture(int wide) {
        return "block/marking/" + name + (this == LANDING_CIRCLE ? "_" + wide : "");
    }

    public Component title() {
        return switch (group) {
            case NUMBERS -> Component.translatable("marking.void_reclaimer.number", name);
            case LETTERS -> Component.translatable("marking.void_reclaimer.letter", name.toUpperCase(Locale.ROOT));
            default -> Component.translatable("marking.void_reclaimer." + name);
        };
    }

    /** {@code sides}, a bit each, after {@code turn} quarter turns clockwise. */
    public static int turned(int sides, int turn) {
        int by = turn & 3;
        return (sides << by | sides >> 4 - by) & 15;
    }

    /** The sides its line runs out of once it lies turned, and flipped left to right before that. */
    public int arms(int turn, boolean flipped) {
        int sides = flipped && flips ? arms & (NORTH | SOUTH) | (arms & EAST) << 2 | (arms & WEST) >> 2 : arms;
        return turned(sides, turn);
    }

    /** The turn a player who looks along {@code look} puts it on {@code facing} with, none beside it: a line on a floor or ceiling runs the way they look. */
    int asked(Direction facing, Direction look) {
        if (facing.getAxis().isHorizontal()) {
            return OnFace.turnTo(facing, Direction.UP);
        }
        int turn = OnFace.turnTo(facing, facing == Direction.UP ? look : look.getOpposite());
        return straight() ? turn + 1 & 3 : turn;
    }

    /**
     * How it goes in beside lines it can join: turned so that it meets as many of them as it can, and as {@code asked} where that leaves a choice.
     *
     * @param open the sides on which a line of its family runs up to it
     */
    public int join(int asked, int open) {
        int best = asked & 3;
        for (int more = 1; more < 4; more++) {
            int turn = asked + more & 3;
            if (Integer.bitCount(arms(turn, false) & open) > Integer.bitCount(arms(best, false) & open)) {
                best = turn;
            }
        }
        return best;
    }
}
