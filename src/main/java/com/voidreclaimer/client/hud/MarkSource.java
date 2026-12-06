package com.voidreclaimer.client.hud;

import java.util.List;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import javax.annotation.Nullable;

/**
 * What one HUD marker layer marks this tick, drawn by {@link MarkLayer} (docs/design/ui.md, "Marker layers"): each mark's world point,
 * shape, colour and label. {@link #marks} is asked at most once a client tick; {@link #at} once a frame, for a mark that moves between
 * ticks (one on a moving ship).
 */
interface MarkSource {
    /** The marks to draw, nearest first, the ones with no label after (see {@link MarkLayer#nearestFirst}); worked out once a tick. */
    List<Mark> marks(Minecraft mc, Player player, Vec3 eyes, Font font);

    /** Where {@code mark} is this frame: where it was on the tick, unless the source follows something that moves. */
    default Vec3 at(Mark mark, DeltaTracker deltaTracker) {
        return mark.at();
    }

    /** One mark: where it is, how it is drawn, and its label and the label's width, or no label. */
    record Mark(Vec3 at, MarkerShape shape, int colour, @Nullable Component label, int labelWidth) {}
}
