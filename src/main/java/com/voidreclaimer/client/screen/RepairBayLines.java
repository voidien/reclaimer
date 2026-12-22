package com.voidreclaimer.client.screen;

import com.voidreclaimer.helper.RepairWork;
import com.voidreclaimer.station.RepairBayBlockEntity.Status;
import com.voidreclaimer.station.RepairBayView;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

/**
 * What a Repair Bay's screen says (crash plan PR 11, bay-look), chosen from its {@link RepairBayView} and kept apart from the drawing so a
 * unit test reads it: the status strip's mark and word, the FRAME pane's two lines (its size, or why it is not formed and where the gap is),
 * the VESSEL pane's (the one held, its copy and how to leave, or why none is) and the WORK pane's (repairing, what it waits for and how to
 * give it that, or done; and what it put back and mended). Each line is drawn in its own colour.
 */
public final class RepairBayLines {
    static final String KEY = "screen.void_reclaimer.repair_bay.";

    /** One line of a pane: its text and colour, and the whole of it when a name in it was cut to fit ({@code null} when not). */
    public record Line(Component text, int colour, @javax.annotation.Nullable Component whole) {
        public Line(Component text, int colour) {
            this(text, colour, null);
        }
    }

    private RepairBayLines() {}

    /** The status strip's mark: ✓ formed and holding or ready, ▲ crowded, one inside too fast or part not loaded, a dim ■ let go, a red ■ not formed. */
    public static StatusStrip.State state(RepairBayView view) {
        if (view.tooFast()) {
            return StatusStrip.WARNING;
        }
        return switch (view.status()) {
            case FORMED, HOLDING, WORKING, DONE -> StatusStrip.RUNNING;
            case CROWDED, UNLOADED, SHORT -> StatusStrip.WARNING;
            case LET_GO -> StatusStrip.OFF;
            case OPEN, TOO_SMALL, TOO_BIG, ON_SHIP -> StatusStrip.STOPPED;
        };
    }

    /** The status strip's word. */
    public static Component word(RepairBayView view) {
        return Component.translatable(KEY + "strip." + (view.tooFast() ? "too_fast" : name(view.status())));
    }

    /** The FRAME pane's two lines. */
    public static List<Line> frame(RepairBayView view) {
        Status status = view.status();
        return switch (status) {
            case FORMED, HOLDING, WORKING, SHORT, DONE, CROWDED, LET_GO -> List.of(size(view), dim("frame.closed"));
            case UNLOADED -> view.formed() ? List.of(size(view), dim("frame.unloaded_formed"))
                    : List.of(new Line(Component.translatable(KEY + "frame.unloaded"), Kit.CAUTION), dim("frame.unloaded_open"));
            case OPEN -> {
                BlockPos at = view.at();
                yield at == null ? List.of(dim("frame.nowhere"), dim("frame.nowhere_how"))
                        : List.of(new Line(Component.translatable(KEY + "frame.gap", at.getX(), at.getY(), at.getZ()), Kit.CRITICAL), dim("frame.gap_how"));
            }
            case TOO_SMALL -> List.of(new Line(Component.translatable(KEY + "frame.too_small", com.voidreclaimer.station.BayShape.MIN_SIDE), Kit.CRITICAL),
                    dim("frame.too_small_how"));
            case TOO_BIG -> List.of(new Line(Component.translatable(KEY + "frame.too_big", view.maxSide()), Kit.CRITICAL), dim("frame.too_big_how"));
            case ON_SHIP -> List.of(new Line(Component.translatable(KEY + "frame.on_ship"), Kit.CRITICAL), dim("frame.on_ship_how"));
        };
    }

    /**
     * The VESSEL pane's lines: the held vessel by name, its copy's blocks when it has one (bay-copy) and how to leave; or why none is held.
     * A long name is cut with "..." to {@code nameRoom} px as {@code width} measures it, so the line's own words stay ({@code nameRoom}:
     * the pane's room less the line's words with no name).
     */
    public static List<Line> vessel(RepairBayView view, java.util.function.ToIntFunction<String> width, int nameRoom) {
        return switch (view.status()) {
            case HOLDING, WORKING, SHORT -> {
                Line held = view.vessel().isEmpty() ? new Line(Component.translatable(KEY + "vessel.held_unnamed"), Kit.OK)
                        : held(view.vessel(), width, nameRoom);
                int copy = view.work().copy();
                Line how = dim(view.helmless() ? "vessel.held_no_helm" : "vessel.held_how");
                yield copy < 0 ? List.of(held, how)
                        : List.of(held, new Line(copy == 1 ? Component.translatable(KEY + "vessel.copy_one")
                                : Component.translatable(KEY + "vessel.copy", copy), Kit.TEXT), how);
            }
            case DONE -> List.of(new Line(Component.translatable(KEY + "vessel.done"), Kit.OK), dim("vessel.let_go_how"));
            case FORMED -> view.tooFast() ? List.of(new Line(Component.translatable(KEY + "vessel.too_fast"), Kit.CAUTION), dim("vessel.too_fast_how"))
                    : List.of(new Line(Component.translatable(KEY + "vessel.none"), Kit.TEXT), dim("vessel.none_how"));
            case CROWDED -> List.of(new Line(Component.translatable(KEY + "vessel.crowded", view.inside()), Kit.CAUTION), dim("vessel.crowded_how"));
            case LET_GO -> List.of(new Line(Component.translatable(KEY + "vessel.let_go"), Kit.TEXT), dim("vessel.let_go_how"));
            // Kept formed while part of the frame is not loaded, but it holds nothing until it can look again.
            case UNLOADED -> List.of(dim("vessel.unloaded"));
            default -> List.of(dim("vessel.not_formed"));
        };
    }

    /**
     * The WORK pane's lines (crash plan PR 8, bay-work): what the work does, and what it has put back and mended. While it waits, what it
     * lacks and how to give it that, in the action bar's words made short: Forge Energy for a block, dust of a kind or an item, named by
     * {@code names} and, when long, cut to the room {@code nameRoom} gives a name in the line of that key (the pane's room less the line's
     * own words). Not formed, or holding none, it says so.
     */
    public static List<Line> work(RepairBayView view, java.util.function.ToIntFunction<String> width, java.util.function.ToIntFunction<String> nameRoom,
            java.util.function.Function<RepairWork.Lack, Component> names) {
        RepairBayView.Work work = view.work();
        Line counts = new Line(Component.translatable(KEY + "work.counts", work.filled(), work.mended()), Kit.TEXT);
        Line cost = new Line(Component.translatable(KEY + "work.cost", work.feCost()), Kit.DIM);
        return switch (view.status()) {
            case WORKING -> List.of(new Line(Component.translatable(KEY + "work.working"), Kit.OK), cost, counts);
            case HOLDING -> List.of(new Line(Component.translatable(KEY + "work.checking"), Kit.TEXT), cost, counts);
            case SHORT -> {
                if (work.feShort() > 0) {
                    yield List.of(new Line(Component.translatable(KEY + "work.short_energy", work.feShort()), Kit.CAUTION), dim("work.short_energy_how"),
                            counts);
                }
                RepairWork.Lack lack = work.lack();
                if (lack == null) {
                    yield List.of(new Line(Component.translatable(KEY + "work.short_nothing"), Kit.CAUTION), dim("work.short_nothing_how"), counts);
                }
                String key = lack.dust() ? "work.short_dust" : "work.short_item";
                yield List.of(named(key, names.apply(lack), width, nameRoom.applyAsInt(key)), dim(key + "_how"), counts);
            }
            case DONE -> List.of(new Line(Component.translatable(KEY + "work.done"), Kit.OK), counts);
            default -> view.formed() ? List.of(dim("work.idle"), cost) : List.of(dim("work.not_formed"));
        };
    }

    /** A line of {@code key} naming {@code name} in amber, the name cut to {@code room}. */
    private static Line named(String key, Component name, java.util.function.ToIntFunction<String> width, int room) {
        Component whole = Component.translatable(KEY + key, name);
        String shown = CutLines.fit(width, name.getString(), room);
        return shown.equals(name.getString()) ? new Line(whole, Kit.CAUTION) : new Line(Component.translatable(KEY + key, shown), Kit.CAUTION, whole);
    }

    private static Line held(String name, java.util.function.ToIntFunction<String> width, int nameRoom) {
        String shown = CutLines.fit(width, name, nameRoom);
        Component whole = Component.translatable(KEY + "vessel.held", name);
        return shown.equals(name) ? new Line(whole, Kit.OK) : new Line(Component.translatable(KEY + "vessel.held", shown), Kit.OK, whole);
    }

    private static Line size(RepairBayView view) {
        return new Line(Component.translatable(KEY + "frame.size", view.sizeX(), view.sizeY(), view.sizeZ()), Kit.TEXT);
    }

    private static Line dim(String key) {
        return new Line(Component.translatable(KEY + key), Kit.DIM);
    }

    /** A status's name as its keys have it. */
    static String name(Status status) {
        return status.name().toLowerCase(java.util.Locale.ROOT);
    }
}
