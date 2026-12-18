package com.voidreclaimer.debug;

import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.shipcam.WallPinning;
import com.voidreclaimer.shipcam.WallPins;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/**
 * {@code debug wallpins [player]} ({@code cam-card-wall}, ship cameras PR 10): each of a player's camera panels pinned on walls
 * ({@link WallPins}) as the server holds it (its camera, dimension, block and face, its top edge, its vessel) and whether the once-a-second
 * look ({@link WallPinning#gone}) would keep it now and why. Read-only: it saves, sends and loads nothing.
 */
public final class WallPinsReadout {
    private WallPinsReadout() {}

    /** Runs it for {@code player}, saying each line to {@code source}. Returns the number of pins. */
    public static int command(CommandSourceStack source, ServerPlayer player) {
        lines(player).forEach(line -> source.sendSuccess(() -> Component.literal(line), false));
        return player.getData(ModAttachments.WALL_PINS).pins().size();
    }

    /** The readout's lines: a header, then one line a pin, numbered from 1 in the saved order. */
    public static List<String> lines(ServerPlayer player) {
        WallPins pins = player.getData(ModAttachments.WALL_PINS);
        String name = player.getGameProfile().getName();
        String unread = pins.unread().isEmpty() ? "" : ", and " + pins.unread().size() + " that can't be read (kept as saved, never sent, taking no room)";
        List<String> lines = new ArrayList<>();
        if (pins.pins().isEmpty()) {
            lines.add(name + " has no pinned camera panels" + unread + ".");
            return lines;
        }
        lines.add(name + "'s pinned camera panels: " + pins.pins().size() + unread);
        for (int i = 0; i < pins.pins().size(); i++) {
            WallPins.Pin pin = pins.pins().get(i);
            BlockPos pos = pin.place().pos();
            lines.add("  " + (i + 1) + ". camera " + pin.camera() + " on the " + pin.face().getSerializedName() + " face of " + pos.getX() + " "
                    + pos.getY() + " " + pos.getZ() + " in " + pin.place().dimension().location() + ", top " + pin.up().getSerializedName()
                    + ", " + pin.vessel().map(id -> "vessel " + id).orElse("the world's frame") + ": " + WallPinning.state(player.server, pin));
        }
        return lines;
    }
}
