package com.voidreclaimer.space.hold;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.UUID;
import net.minecraft.core.Direction;
import net.minecraft.core.UUIDUtil;
import net.minecraft.world.phys.Vec3;

/**
 * A held body's hold as it saves with the body (plan step 1.9): its ship, its up there, the pull, and where its feet are and how fast it
 * moves in the ship's coordinates. A body loaded with one, or one whose ship unloads under it, waits where it is for the ship
 * ({@link Holds}), then is held again at these feet wherever the ship is by then. It is the body's own: nothing else reads it.
 *
 * @param fall         how far it had fallen along down since it last stood, for the sound of its landing
 * @param leavePosted  a {@code BodyHoldEvent.Leave} was posted when its ship went (a hold of the rule's own whose ship unloaded under it):
 *                     an {@code Enter} is posted when it is held again, and none of its leaving is posted twice
 * @param exactUp      up exactly ({@link Hold#exactUp}), a unit vector; a save from before it was kept, or one with no length, loads
 *                     {@code up}'s axis
 * @param yaw          a big body's yaw in its frame ({@link Hold#yaw}); NaN, and not written, for a body of one box
 */
public record SavedHold(UUID ship, Direction up, double pull, Vec3 feet, Vec3 velocity, boolean grounded, boolean byRule, double fall,
        boolean leavePosted, Vec3 exactUp, float yaw) {
    public SavedHold {
        exactUp = HoldRule.unitOr(exactUp, up);
        // A yaw that is no number of degrees (a save edited by hand) is none: the body is held as one box.
        yaw = Float.isFinite(yaw) ? yaw : Float.NaN;
    }

    /** A hold straight along its face {@code up}, as every plane field's is. */
    public SavedHold(UUID ship, Direction up, double pull, Vec3 feet, Vec3 velocity, boolean grounded, boolean byRule, double fall,
            boolean leavePosted) {
        this(ship, up, pull, feet, velocity, grounded, byRule, fall, leavePosted, HoldRule.axis(up));
    }

    /** A hold of a body of one box, which has no yaw of its own in the frame. */
    public SavedHold(UUID ship, Direction up, double pull, Vec3 feet, Vec3 velocity, boolean grounded, boolean byRule, double fall,
            boolean leavePosted, Vec3 exactUp) {
        this(ship, up, pull, feet, velocity, grounded, byRule, fall, leavePosted, exactUp, Float.NaN);
    }

    public static final Codec<SavedHold> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            UUIDUtil.CODEC.fieldOf("ship").forGetter(SavedHold::ship),
            Direction.CODEC.fieldOf("up").forGetter(SavedHold::up),
            Codec.DOUBLE.fieldOf("pull").forGetter(SavedHold::pull),
            Vec3.CODEC.fieldOf("feet").forGetter(SavedHold::feet),
            Vec3.CODEC.optionalFieldOf("velocity", Vec3.ZERO).forGetter(SavedHold::velocity),
            Codec.BOOL.optionalFieldOf("grounded", false).forGetter(SavedHold::grounded),
            Codec.BOOL.optionalFieldOf("by_rule", true).forGetter(SavedHold::byRule),
            Codec.DOUBLE.optionalFieldOf("fall", 0.0).forGetter(SavedHold::fall),
            Codec.BOOL.optionalFieldOf("leave_posted", false).forGetter(SavedHold::leavePosted),
            // Absent in a save from before 3.2, or unreadable: the compact constructor gives it up's axis.
            Vec3.CODEC.lenientOptionalFieldOf("exact_up", Vec3.ZERO).forGetter(SavedHold::exactUp),
            // A big body's only: absent for a body of one box, and in a save from before big bodies were held.
            Codec.FLOAT.lenientOptionalFieldOf("yaw", Float.NaN).forGetter(SavedHold::yaw)).apply(instance, SavedHold::new));

    /** Ticks a body waits for a ship that isn't loaded, before it gives up and floats free: a ship near a loaded body loads in far less. */
    public static final int WAIT_UNLOADED = 600;
    /**
     * Ticks a body of the rule's own, held again, keeps its hold while no field reaches it, for the ship's field to come back: a generator
     * is back within a tick or two. Then the rule lets it go as it lets any body go, lifted clear of the deck.
     */
    public static final int WAIT_FIELD = 40;

    /** What a waiting body does this tick. */
    public enum Step {
        /** Stays where it is, still. */
        WAIT,
        /** Is held again at its saved feet. */
        RESUME,
        /** Forgets the hold and floats free where it is. */
        DROP
    }

    /** What is saved of {@code hold} now, while it is held. */
    public static SavedHold of(Hold hold) {
        return of(hold, false);
    }

    /** What is saved of {@code hold} now; {@code leavePosted} when its leaving has just been posted. */
    public static SavedHold of(Hold hold, boolean leavePosted) {
        return new SavedHold(hold.ship, hold.up, hold.pull, hold.feet, hold.velocity, hold.grounded, hold.byRule, hold.localFall, leavePosted,
                hold.exactUp, hold.yaw);
    }

    /**
     * One tick of a waiting body. A ship that is gone (removed, not just unloaded) drops it at once, and so does its having moved away from
     * where it waits (a player's own flying, a push): it is no longer where the ship left it. A ship not loaded is waited for
     * {@link #WAIT_UNLOADED} ticks. A ship that is loaded takes it again at once; the rule then keeps it {@link #WAIT_FIELD} ticks for the
     * ship's field to reach it ({@link Holds#decide}).
     *
     * @param waited ticks waited so far
     */
    public static Step step(boolean gone, boolean loaded, boolean moved, int waited) {
        if (gone || moved) {
            return Step.DROP;
        }
        if (!loaded) {
            return waited < WAIT_UNLOADED ? Step.WAIT : Step.DROP;
        }
        return Step.RESUME;
    }
}
