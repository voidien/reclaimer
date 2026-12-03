package com.voidreclaimer.api.event;

import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.ICancellableEvent;

/**
 * Remote control, on the game bus and the server side: a player linking to a shell, hopping to another, and coming back from one. A
 * link to one of the player's own helper drones (drone takeover) fires the same events, with the drone's id as the shell's, and
 * {@link #isDrone()} says which it is.
 */
public abstract class ShellLinkEvent extends Event {
    private final ServerPlayer player;
    private final UUID shell;
    private final boolean drone;

    protected ShellLinkEvent(ServerPlayer player, UUID shell) {
        this(player, shell, false);
    }

    protected ShellLinkEvent(ServerPlayer player, UUID shell, boolean drone) {
        this.player = player;
        this.shell = shell;
        this.drone = drone;
    }

    public ServerPlayer getPlayer() {
        return player;
    }

    /** The shell's id, the same through every link: a helper drone's id when the body flown is a drone's. */
    public UUID getShell() {
        return shell;
    }

    /**
     * Whether the body is one of the player's helper drones (drone takeover), not a shell: for a {@link Hopped}, the body hopped to
     * ({@link Hopped#isLeftDrone()} for the one left). Since 2026-11-19 (the owner's idea n1117e-link-event-drone); an event made with a
     * constructor without it says false.
     */
    public boolean isDrone() {
        return drone;
    }

    /** Before anything changes, for a link and for a hop alike. Cancel to refuse it: nothing moves, and it ends {@code CANCELLED}. */
    public static class Pre extends ShellLinkEvent implements ICancellableEvent {
        public Pre(ServerPlayer player, UUID shell) {
            super(player, shell);
        }

        public Pre(ServerPlayer player, UUID shell, boolean drone) {
            super(player, shell, drone);
        }
    }

    /**
     * After the player is in the shell and that is saved. The player may have been in another shell already: a {@link Hopped} is a
     * Started too, so Started and {@link Ended} do not pair one to one by shell. A link that hops from A to B and then wakes fires
     * Started(A), Hopped(B) and Ended(B), with no Ended for A: a listener that marks a shell taken on Started frees the one in
     * {@link Hopped#getLeft()} on a hop.
     */
    public static class Started extends ShellLinkEvent {
        public Started(ServerPlayer player, UUID shell) {
            super(player, shell);
        }

        public Started(ServerPlayer player, UUID shell, boolean drone) {
            super(player, shell, drone);
        }
    }

    /**
     * After the player went straight from one body to another without waking (a hop, from a seat at a station) and that is saved. Either
     * may be a shell or one of the player's helper drones (drone takeover). It is a {@link Started} for the new body, so a listener that
     * follows which body the player is in needs nothing more. No {@link Ended} is fired for the body left behind, because the player did
     * not come back to the main body: that body is back in the world where it was, a shell dormant, a drone at its job again.
     *
     * <p>Also fired, since 2026-12-03, when the body flown is lost while the main body in the link can't be read: the player goes on in
     * a new starter shell ({@link #getShell()}, a new id), and the body left ({@link #getLeft()}) is a wreck, or gone for good, as for an
     * {@link Ended} with {@link Reason#BODY_LOST}; no Ended is fired, as the player is still linked. {@link #isLost()} says it is this
     * move, and {@link #isLeftGone()} whether the body left is gone for good. No {@link Pre} is fired for it: a loss can't be refused.
     */
    public static class Hopped extends Started {
        private final UUID left;
        private final boolean leftDrone;
        private final boolean lost;
        private final boolean leftGone;

        public Hopped(ServerPlayer player, UUID shell, UUID left) {
            this(player, shell, false, left, false);
        }

        public Hopped(ServerPlayer player, UUID shell, boolean drone, UUID left, boolean leftDrone) {
            this(player, shell, drone, left, leftDrone, false, false);
        }

        /**
         * With {@code lost}: the body left was lost while the main body in the link can't be read, and the new shell is a new starter
         * shell; {@code leftGone}: that body is gone for good, not a wreck. Since 2026-12-03.
         */
        public Hopped(ServerPlayer player, UUID shell, boolean drone, UUID left, boolean leftDrone, boolean lost, boolean leftGone) {
            super(player, shell, drone);
            this.left = left;
            this.leftDrone = leftDrone;
            this.lost = lost;
            this.leftGone = leftGone;
        }

        /**
         * Whether the body left was lost, not hopped from: the main body in the link can't be read, so the player went on in a new starter
         * shell, and the body left is a wreck or gone for good ({@link #isLeftGone()}). False for a hop, and for an event made with a
         * constructor without it (since 2026-12-03).
         */
        public boolean isLost() {
            return lost;
        }

        /**
         * Whether the body left is gone for good, with no wreck and nothing it carried left ({@link #isLost()} by what is in
         * {@code #void_reclaimer:leaves_no_wreck}, a black hole's edge), as {@link Ended#isGone()} says for an end. False for a hop, and for
         * an event made with a constructor without it (since 2026-12-03).
         */
        public boolean isLeftGone() {
            return leftGone;
        }

        /** The shell or drone the player left, the same id as ever. */
        public UUID getLeft() {
            return left;
        }

        /** Whether the body left ({@link #getLeft()}) is one of the player's helper drones, back at its job, not a dormant shell. */
        public boolean isLeftDrone() {
            return leftDrone;
        }
    }

    /** After the player is back in the main body and that is saved. It cannot be cancelled: a player must always be able to come home. */
    public static class Ended extends ShellLinkEvent {
        private final Reason reason;
        private final boolean gone;

        public Ended(ServerPlayer player, UUID shell, Reason reason) {
            this(player, shell, reason, false);
        }

        public Ended(ServerPlayer player, UUID shell, Reason reason, boolean gone) {
            this(player, shell, reason, gone, false);
        }

        public Ended(ServerPlayer player, UUID shell, Reason reason, boolean gone, boolean drone) {
            super(player, shell, drone);
            this.reason = reason;
            this.gone = gone;
        }

        public Reason getReason() {
            return reason;
        }

        /**
         * Whether the shell is gone for good, with no wreck and nothing it carried left ({@link Reason#BODY_LOST} by what is in
         * {@code #void_reclaimer:leaves_no_wreck}, a black hole's edge); false when it is a wreck, or was left whole.
         */
        public boolean isGone() {
            return gone;
        }
    }

    /** Why a link ended. */
    public enum Reason {
        /** The player chose to, or a command did. */
        LEFT,
        /** The seat's signal stopped reaching the shell. */
        SIGNAL_LOST,
        /**
         * The shell was destroyed around the player, and is a wreck now; or gone for good, with no wreck, when what destroyed it is in
         * {@code #void_reclaimer:leaves_no_wreck} (a black hole's edge): its owner's list then marks it gone.
         */
        BODY_LOST
    }
}
