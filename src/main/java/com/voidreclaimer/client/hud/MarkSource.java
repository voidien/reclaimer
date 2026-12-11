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

    /**
     * Whether the layer shows at all this frame, asked before its marks: false hides it at once, between ticks too (an ion storm, the
     * sensor taken out). The base's own checks (the GUI, a level, a player camera) come first.
     */
    default boolean shown(Minecraft mc, Player player) {
        return true;
    }

    /** Where {@code mark} is this frame: where it was on the tick, unless the source follows something that moves. */
    default Vec3 at(Mark mark, DeltaTracker deltaTracker) {
        return mark.at();
    }

    /**
     * One mark: where it is, how it is drawn, its label and the label's width, or no label, and the colour of a one-pixel ring round it
     * ({@link MarkerShape#drawOutlined}), or {@link #NO_OUTLINE}.
     */
    record Mark(Vec3 at, MarkerShape shape, int colour, @Nullable Component label, int labelWidth, int outline) {
        /** No ring round the mark: the shape alone. */
        static final int NO_OUTLINE = 0;

        Mark(Vec3 at, MarkerShape shape, int colour, @Nullable Component label, int labelWidth) {
            this(at, shape, colour, label, labelWidth, NO_OUTLINE);
        }

        boolean outlined() {
            return outline != NO_OUTLINE;
        }
    }
}
