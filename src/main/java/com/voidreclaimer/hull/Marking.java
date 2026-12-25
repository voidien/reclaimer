package com.voidreclaimer.hull;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.VoidReclaimerRegistries;
import com.voidreclaimer.api.hull.MarkingDesign;
import com.voidreclaimer.api.hull.MarkingGroup;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.DyeColor;

/**
 * What a {@link MarkingBlock} shows (the owner's answers n1225d-marks, 2026-12-25): an entry of the datapack registry {@code void_reclaimer:marking}
 * and its id. The 56 of ours are {@link #BUILT_IN}, written as data; their textures under {@code block/marking/} are made by
 * {@code tools/art/markings/make_markings.py}. The id is what is saved, sent and used by a script, so none may change. Two of one id are equal only while
 * their design is, so compare with {@code equals}, never {@code ==}.
 */
public record Marking(ResourceLocation id, MarkingDesign design) {
    public static final int NORTH = MarkingDesign.NORTH;
    public static final int EAST = MarkingDesign.EAST;
    public static final int SOUTH = MarkingDesign.SOUTH;
    public static final int WEST = MarkingDesign.WEST;

    /** Ours, by name, in the wheel's order: what datagen writes. A world's own list is its registry's ({@link #all}). */
    public static final Map<String, Marking> BUILT_IN;
    public static final Marking LINE;

    static {
        Map<String, Marking> ours = new LinkedHashMap<>();
        line(ours, "line", "single", EAST | WEST);
        line(ours, "dashed_line", "single", EAST | WEST);
        line(ours, "line_corner", "single", EAST | SOUTH);
        line(ours, "line_tee", "single", EAST | SOUTH | WEST);
        line(ours, "line_cross", "single", NORTH | EAST | SOUTH | WEST);
        line(ours, "double_line", "double", EAST | WEST);
        line(ours, "double_corner", "double", EAST | SOUTH);
        line(ours, "hazard_stripes", "hazard", EAST | WEST);
        line(ours, "hazard_corner", "hazard", EAST | SOUTH);
        for (String name : List.of("arrow", "arrow_right", "arrow_left", "arrow_both_ways", "chevrons")) {
            add(ours, name, MarkingDesign.of(MarkingGroup.ARROWS, ours.size(), true));
        }
        for (char c = '0'; c <= '9'; c++) {
            add(ours, String.valueOf(c), MarkingDesign.of(MarkingGroup.NUMBERS, ours.size(), false));
        }
        for (char c = 'a'; c <= 'z'; c++) {
            add(ours, String.valueOf(c), MarkingDesign.of(MarkingGroup.LETTERS, ours.size(), false));
        }
        for (String name : List.of("caution", "high_voltage", "radiation", "fire", "moving_parts")) {
            // A warning sign stays yellow and black.
            add(ours, name, new MarkingDesign(MarkingGroup.SIGNS, ours.size(), Optional.empty(), Optional.empty(), "", 0, false, false, DyeColor.WHITE, false));
        }
        add(ours, "landing_circle", new MarkingDesign(MarkingGroup.LANDING, ours.size(), Optional.empty(), Optional.empty(), "", 0, true, true, DyeColor.WHITE, true));
        BUILT_IN = Collections.unmodifiableMap(ours);
        LINE = ours.get("line");
    }

    private static void line(Map<String, Marking> ours, String name, String family, int arms) {
        add(ours, name, new MarkingDesign(MarkingGroup.LINES, ours.size(), Optional.empty(), Optional.empty(), family, arms, true, true,
                family.equals("hazard") ? DyeColor.YELLOW : DyeColor.WHITE, false));
    }

    private static void add(Map<String, Marking> ours, String name, MarkingDesign design) {
        ours.put(name, new Marking(VoidReclaimer.id(name), design));
    }

    /** Every marking of a world, by its place on the wheel. */
    public static List<Marking> all(HolderLookup.Provider registries) {
        return registries.lookup(VoidReclaimerRegistries.MARKING).map(list -> list.listElements().map(each -> new Marking(each.key().location(), each.value()))
                .sorted(Comparator.comparing((Marking each) -> each.design.group()).thenComparing(each -> each.design.order()).thenComparing(Marking::id)).toList()).orElse(List.of());
    }

    /** Those of {@code group}, by their place in it. */
    public static List<Marking> in(HolderLookup.Provider registries, MarkingGroup group) {
        return all(registries).stream().filter(each -> each.group() == group).toList();
    }

    /** Every name, in the wheel's order. */
    public static List<String> names(HolderLookup.Provider registries) {
        return all(registries).stream().map(Marking::name).toList();
    }

    /** The one of this name, a bare one ours; null for none. */
    @Nullable
    public static Marking of(HolderLookup.Provider registries, String name) {
        ResourceLocation id = name.indexOf(':') < 0 ? ResourceLocation.tryBuild(VoidReclaimer.MOD_ID, name) : ResourceLocation.tryParse(name);
        return id == null ? null : of(registries, id);
    }

    @Nullable
    public static Marking of(HolderLookup.Provider registries, ResourceLocation id) {
        return registries.lookup(VoidReclaimerRegistries.MARKING).flatMap(list -> list.get(ResourceKey.create(VoidReclaimerRegistries.MARKING, id)))
                .map(each -> new Marking(id, each.value())).orElse(null);
    }

    /** What a marking is until another is picked, and what one of no known name looks like: the plain line, as this world has it. */
    public static Marking plainLine(HolderLookup.Provider registries) {
        Marking line = of(registries, LINE.id);
        return line == null ? LINE : line;
    }

    /** What it is saved as and what a script calls it: ours by the bare name, as before the list was data. */
    public String name() {
        return id.getNamespace().equals(VoidReclaimer.MOD_ID) ? id.getPath() : id.toString();
    }

    public MarkingGroup group() {
        return design.group();
    }

    /** What a line joins: only one of the same family; "" for what is no line. */
    public String line() {
        return design.line();
    }

    public boolean flips() {
        return design.flips();
    }

    /** Whether those laid in a square make one big one. */
    public boolean circle() {
        return design.circle();
    }

    /** Whether a dye colours it. */
    public boolean dyed() {
        return design.dyed();
    }

    /** Its colour until it is dyed. */
    public DyeColor plain() {
        return design.color();
    }

    /** A line that is the same after half a turn, with two arms across from each other. */
    public boolean straight() {
        return design.arms() == (EAST | WEST);
    }

    /** Its texture; a landing circle's is of the circle {@code wide} blocks across that it is a part of. */
    public ResourceLocation texture(int wide) {
        ResourceLocation base = design.texture().orElseGet(() -> id.withPrefix("block/marking/"));
        return circle() ? base.withSuffix("_" + wide) : base;
    }

    public Component title() {
        return design.name().orElseGet(() -> Component.translatable("marking." + id.getNamespace() + "." + id.getPath()));
    }

    /** {@code sides}, a bit each, after {@code turn} quarter turns clockwise. */
    public static int turned(int sides, int turn) {
        int by = turn & 3;
        return (sides << by | sides >> 4 - by) & 15;
    }

    /** The sides its line runs out of once it lies turned, and flipped left to right before that. */
    public int arms(int turn, boolean flipped) {
        int arms = design.arms();
        int sides = flipped && flips() ? arms & (NORTH | SOUTH) | (arms & EAST) << 2 | (arms & WEST) >> 2 : arms;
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
