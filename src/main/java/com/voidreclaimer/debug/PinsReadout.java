package com.voidreclaimer.debug;

import com.voidreclaimer.control.LoadedNow;
import com.voidreclaimer.marks.HudMarks;
import com.voidreclaimer.marks.HudPins;
import com.voidreclaimer.marks.PinPlaces;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.ship.Ships;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;

/**
 * {@code debug pins [player]} (Control Panel plan PR 50): each of a player's HUD pins as the server holds it (in the world or in a ship's
 * plot, its stable id, kind, last world point, the point last sent to the client, whether it is among the {@link HudMarks#MOST_PINS} that
 * show) and what the once-a-second resolve would make of it now: found where, dropped and why, or not read now and why. Read-only: it saves
 * nothing, sends nothing, gives no block an id and loads no chunk ({@link HudPins#readNow}).
 */
public final class PinsReadout {
    private PinsReadout() {}

    /** Runs it for {@code player}, saying each line to {@code source}. Returns the number of pins. */
    public static int command(CommandSourceStack source, ServerPlayer player) {
        lines(player).forEach(line -> source.sendSuccess(() -> Component.literal(line), false));
        return player.getData(ModAttachments.HUD_MARKS).pins().size();
    }

    /** The readout's lines: a header, then two lines a pin, numbered from 1 in the saved order. */
    public static List<String> lines(ServerPlayer player) {
        HudMarks marks = player.getData(ModAttachments.HUD_MARKS);
        String name = player.getGameProfile().getName();
        List<String> lines = new ArrayList<>();
        String unread = marks.unread().isEmpty() ? "" : ", and " + marks.unread().size() + " that can't be read (kept as saved, never sent, taking no room)";
        if (marks.pins().isEmpty()) {
            lines.add(name + " has no HUD pins" + unread + ".");
            return lines;
        }
        lines.add(name + "'s HUD pins: " + marks.pins().size() + " (the first " + HudMarks.MOST_PINS + " show)" + unread);
        for (int i = 0; i < marks.pins().size(); i++) {
            HudMarks.Pin pin = marks.pins().get(i);
            lines.add("  " + (i + 1) + ". " + held(player, pin) + (i < HudMarks.MOST_PINS ? "" : ", past the " + HudMarks.MOST_PINS + " shown"));
            lines.add("     now: " + now(player, pin));
        }
        return lines;
    }

    /** The pin as saved: where, its id, kind and last world point, and the point last sent for it. */
    private static String held(ServerPlayer player, HudMarks.Pin pin) {
        GlobalPos place = pin.place();
        ServerLevel level = player.server.getLevel(place.dimension());
        String where = level == null || !Ships.inPlots(level, place.pos()) ? "world" : "plot (" + ship(level, place.pos()) + ")";
        Optional<Vec3> sent = PinPlaces.sentAt(player, place);
        return where + " " + place.dimension().location() + " " + pos(place.pos())
                + ", " + pin.id().map(id -> "id " + id).orElse("no id")
                + ", " + pin.kind().map(kind -> "kind " + kind).orElse("no kind")
                + ", last world point " + pin.lastWorld().map(PinsReadout::point).orElse("none")
                + ", sent " + sent.map(PinsReadout::point).orElse("nothing");
    }

    private static String ship(ServerLevel level, BlockPos pos) {
        if (Ships.shipAt(level, pos) != null) {
            return "ship " + Ships.idAt(level, pos) + ", loaded";
        }
        return Ships.removedPlot(level, pos) ? "its ship was removed" : "its ship is not loaded";
    }

    /** What the resolve would make of the pin now ({@link HudPins#readNow}), and why. */
    private static String now(ServerPlayer player, HudMarks.Pin pin) {
        ServerLevel level = player.server.getLevel(pin.place().dimension());
        Optional<HudMarks.Pin> now = HudPins.readNow(player, pin);
        if (now.isEmpty()) {
            return "would drop: " + whyDropped(level, pin);
        }
        if (now.get() == pin) {
            return "not read now: " + whyNotRead(level, pin);
        }
        HudMarks.Pin found = now.get();
        if (!LoadedNow.loaded(level, found.place().pos())) {
            return "its ship was set down, the block now at " + pos(found.place().pos()) + ", a chunk not loaded now";
        }
        return "found at " + pos(found.place().pos()) + ", world point " + found.lastWorld().map(PinsReadout::point).orElse("none")
                + ", " + found.id().map(id -> "id " + id).orElse("no id (none given here; the resolve gives one if its block can hold one)")
                + (found.place().equals(pin.place()) ? "" : ", moved from " + pos(pin.place().pos()));
    }

    private static String whyDropped(ServerLevel level, HudMarks.Pin pin) {
        BlockPos pos = pin.place().pos();
        if (Ships.removedPlot(level, pos)) {
            return "its ship was removed";
        }
        if (pin.id().isPresent()) {
            return "no holder of its id at its place or round the point it is looked for from (last sent, else saved), both in loaded chunks";
        }
        BlockEntity at = LoadedNow.blockEntity(level, pos);
        return at == null || at.isRemoved() ? "no block entity at its place"
                : "another block stands there: " + BuiltInRegistries.BLOCK.getKey(at.getBlockState().getBlock());
    }

    private static String whyNotRead(ServerLevel level, HudMarks.Pin pin) {
        if (level == null) {
            return "its dimension is not here";
        }
        if (pin.id().isPresent()) {
            return "its id was not found, and its place or the point it is looked for from is in a chunk not loaded";
        }
        return "its chunk is not loaded";
    }

    private static String pos(BlockPos pos) {
        return pos.getX() + " " + pos.getY() + " " + pos.getZ();
    }

    private static String point(Vec3 point) {
        return String.format(Locale.ROOT, "%.1f %.1f %.1f", point.x, point.y, point.z);
    }
}
