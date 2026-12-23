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
     * {@code mark} as it is drawn this frame, seen from {@code eyes}, before {@link #at}: the tick's by default. A mark whose look follows
     * the camera changes here (the prograde mark turns to retrograde, at the opposite point, while the way it marks is behind the camera).
     */
    default Mark frame(Mark mark, Vec3 eyes, DeltaTracker deltaTracker) {
        return mark;
    }

    /**
     * Whether the layer's marks stand apart from the frame's other marks: each moved along its row off those drawn before it, taking its
     * spot, and handed to the label placer. False for a mark drawn exactly where it points, over whatever is there, as the prograde mark
     * is; its label, if it has one, goes to the placer all the same. Both are kept out of the HUD's pieces.
     */
    default boolean apart() {
        return true;
    }

    /**
     * One mark: where it is, how it is drawn, its label and the label's width, or no label, the colour of a one-pixel ring round it
     * ({@link MarkerShape#drawOutlined}), or {@link #NO_OUTLINE}, and its colour while pinned at the screen's edge (its own colour, but
     * for a mark that dims there).
     */
    record Mark(Vec3 at, MarkerShape shape, int colour, @Nullable Component label, int labelWidth, int outline, int edgeColour) {
        /** No ring round the mark: the shape alone. */
        static final int NO_OUTLINE = 0;

        Mark(Vec3 at, MarkerShape shape, int colour, @Nullable Component label, int labelWidth, int outline) {
            this(at, shape, colour, label, labelWidth, outline, colour);
        }

        Mark(Vec3 at, MarkerShape shape, int colour, @Nullable Component label, int labelWidth) {
            this(at, shape, colour, label, labelWidth, NO_OUTLINE);
        }

        /** Its colour where it is drawn: on the screen, or pinned at the edge. */
        int colour(boolean onScreen) {
            return onScreen ? colour : edgeColour;
        }

        boolean outlined() {
            return outline != NO_OUTLINE;
        }
    }
}
