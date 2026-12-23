package com.voidreclaimer.space.hold;

import java.util.UUID;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

/**
 * A body held in a ship's frame: where its feet are and how fast it moves, in the ship's own coordinates, and which way is up there.
 * Saved with the body as a {@link SavedHold} (plan step 1.9), and taken again from it once the ship is back. The diagnostics are what
 * the spike measures.
 */
public final class Hold {
    public final UUID ship;
    public final Direction up;
    /**
     * Up exactly, a unit vector in the ship's coordinates (plan step 3.2): {@link #up}'s axis on a plane field, away from the centre on a
     * point field, so it turns smoothly as the body goes round. Set by the hold rule each tick ({@link Holds#decide}), saved, and sent to
     * the players who see the body. Where it is off {@link #up}'s axis the body moves by it (plan step 3.2c, {@code Holds.moveUp}); its
     * box, eyes and draw still go by {@link #up} (plan step 3.2d).
     */
    public Vec3 exactUp;
    /** The pull toward the surface, in blocks per tick squared. */
    public double pull;
    /** The feet, in the ship's plot coordinates. */
    public Vec3 feet;
    /** The speed relative to the ship, in its plot coordinates, blocks per tick. */
    public Vec3 velocity = Vec3.ZERO;
    public boolean grounded;
    /**
     * The face it stands on, a unit vector in the ship's coordinates, while it stands with its up off its face's axis (plan step 3.2c):
     * it is pressed onto that face, so it doesn't slide off a deck that leans under it. Null otherwise. Not saved: the next move finds it.
     */
    @javax.annotation.Nullable
    Vec3 ground;
    /**
     * The up its box was last moved with: the face's axis after a move on it, and off it the up its box turns to {@link #exactUp} from
     * as there is room ({@code Holds.turnBox}). Null for a new hold, whose box is taken as at its exact up. Not saved.
     */
    @javax.annotation.Nullable
    Vec3 sweptUp;
    /**
     * The up {@link #look} is measured about ({@code Holds.lookBasis}): the up its box stood along when the look was last carried
     * ({@code Holds.carryLook}). Null until then: the face's axis. Not saved, as the look isn't.
     */
    @javax.annotation.Nullable
    Vec3 lookUp;
    /** The up its box stood along ({@code Holds.boxUp}) as its last tick began: frames between ticks are drawn from it to the up now. Not saved. */
    @javax.annotation.Nullable
    Vec3 boxUpBefore;
    /**
     * The body's own tick count ({@code Entity.tickCount}) {@link #boxUpBefore} was noted at: a body whose tick didn't run this tick is
     * drawn at its up now. Not the level's game time: a client ticks its entities before its level's time moves on, so every frame would
     * have read as a tick behind and drawn the up a tick at a time (camcheck asteroid-lap, known issue L226).
     */
    long boxUpTick = Long.MIN_VALUE;
    /**
     * The up the hold before this one was drawn to when the body went over to this face ({@code Holds.keepLook}), at the body's own tick
     * {@link #edgeUpTick}: that tick's frames still lean to it, and the next tick's start from it, so the view never steps back at an edge
     * (known issue L226). Drawing only: no box or eye goes by it. Null for a hold with none before it. Not saved.
     */
    @javax.annotation.Nullable
    Vec3 edgeUp;
    long edgeUpTick = Long.MIN_VALUE;
    /** A held item or orb the frame has moved this tick: its own move is skipped until the tick ends. */
    boolean movedThisTick;
    /**
     * Its Mag Boots are what holds it this tick, no field ({@code Holds.bootsPull}): set by the rule each tick on the server, which tells
     * the clients when it changes ({@code HeldStatePayload}). Not saved.
     */
    public boolean boots;
    /**
     * Its ship's spin is what holds it this tick, no field and no boots ({@code Holds.spinPulls}): set and told as {@link #boots} is. Only
     * a hold with this mark takes its up from the spin ({@code Holds.refreshUp}). Not saved.
     */
    public boolean spin;
    /**
     * The pull its own client was last told ({@code Holds.sync} to the body itself, {@code Holds.syncMark}). A held player moves itself in
     * its frame by that pull, so the rule tells it again once the pull in a frame that stays has moved {@code Holds.PULL_TOLD_STEP} from
     * it. Server side, not saved.
     */
    double toldPull;
    /**
     * The ups its client claimed its box turned to, with its moves, since it was taken: within {@link HoldRule#MOST_SWEPT_OFF} of the
     * server's exact up, over it (refused where its box turns), and the widest a finite one was, in degrees. For {@code debug held}, to
     * see whether 20 degrees is enough near a point field's middle. Not saved.
     */
    public int upsWithin;
    public int upsOver;
    public double widestUp;

    /** Counts one claimed up of a move ({@link #upsWithin}); a move with none counts nothing. */
    void noteClaimedUp(@javax.annotation.Nullable Vec3 claimed) {
        if (claimed == null) {
            return;
        }
        if (HoldRule.takesUp(claimed, exactUp)) {
            upsWithin++;
        } else {
            upsOver++;
        }
        double length = claimed.length() * exactUp.length();
        if (Double.isFinite(length) && length > 0.0) {
            widestUp = Math.max(widestUp, Math.toDegrees(Math.acos(Math.max(-1.0, Math.min(1.0, claimed.dot(exactUp) / length)))));
        }
    }

    /** Taken by the hold rule ({@link Holds#decide}), which also lets it go; a test's hold is its own to end. */
    public boolean byRule;
    /**
     * A big body's yaw in its frame, in Minecraft's degrees about its face's up ({@link BigBoxes#turn}): fixed when it is taken, the way
     * it pointed then, since a big body aboard is parked and rides (the owner's answer of 2026-11-10). Its hit boxes stand by it
     * ({@link BigBoxes#stand}). NaN for a body of one box, which has none.
     */
    public float yaw = Float.NaN;

    /**
     * A parked big body's last sweep that moved it nowhere, its probe for the ground and its push out of the world's blocks: each answered
     * again while nothing it read changes ({@link RestSweep}), null otherwise. Not saved.
     */
    @javax.annotation.Nullable
    RestSweep rest;
    @javax.annotation.Nullable
    RestSweep restProbe;
    @javax.annotation.Nullable
    RestSweep restPush;
    /**
     * For {@code debug held} only, observed and never read by a sweep (not saved): why its last sweep made anew left it with no rest
     * ({@code Holds.NO_REST_}), and why its last rest ended ({@code RestSweep.ENDED_}, null before one ended) and on which game tick.
     */
    String noRest = Holds.NO_REST_YET;
    @javax.annotation.Nullable
    String restEnded;
    long restEndedAt;
    /** For {@code debug held} only, like {@link #restEnded}: the section whose change ended its last rest, null where none did. */
    @javax.annotation.Nullable
    RestSweep.Woke restWoke;
    /**
     * For {@code debug held} only, like {@link #restEnded} (n1127d-debug-held-outside-push): the knocks it took from outside its own walk
     * since it was taken (a push, a mod's or a mixin's speed, an explosion: what {@code Holds.knocked} folds into its frame), the last and
     * the largest, in its frame's coordinates, and the game tick of each. Noted only where a knock is folded in, so nothing per tick.
     */
    int knocks;
    Vec3 lastKnock = Vec3.ZERO;
    long lastKnockAt;
    Vec3 largestKnock = Vec3.ZERO;
    long largestKnockAt;

    /** Notes a knock of {@code inFrame} on game tick {@code tick}, for {@code debug held}. */
    void noteKnock(Vec3 inFrame, long tick) {
        knocks++;
        lastKnock = inFrame;
        lastKnockAt = tick;
        if (inFrame.lengthSqr() >= largestKnock.lengthSqr()) {
            largestKnock = inFrame;
            largestKnockAt = tick;
        }
    }
    /** A parked big body's boxes as last built, given back while nothing they are built from changes ({@link KeptBoxes}). Not saved. */
    final KeptBoxes boxes = new KeptBoxes();
    /**
     * A test's twin: this hold sweeps anew every time and builds a parked big body's boxes anew every time, as every hold did before
     * {@link RestSweep} and {@link KeptBoxes}, for a test to set beside one that rests.
     */
    public boolean neverRests;
    /**
     * For a test that counts a rest's answers over fixed ticks: every rest runs {@code RestSweep.RECHECK} answers, none shortened by the
     * body's slot ({@code RestSweep.slottedLimit}), so where its safety sweeps fall does not change with the id the test's body was given.
     */
    public boolean restsInStep;

    /** Whether this is a big body's hold: it moves by its several hit boxes, parked, and never walks. */
    public boolean big() {
        return !Float.isNaN(yaw);
    }
    /**
     * Ticks the rule still keeps this hold while no field reaches it: set when it is taken again from a {@link SavedHold}, for the ship's
     * field to come back (its generator loading after the ship), and spent by {@link Holds#decide}. Not saved.
     */
    int fieldGrace;
    /**
     * The ship's turn when a held mob's or shell's yaw last followed it ({@link Holds#turnWithFrame}), so on a deck that spins about its
     * up the body turns with it; null until its first tick in this hold. A player's yaw comes from its look instead. Not saved.
     */
    @javax.annotation.Nullable
    org.joml.Quaterniond lastTurn;
    /** The way a held player last walked, across up in the ship's coordinates: it stands in while the player looks straight along up. */
    @javax.annotation.Nullable
    public Vec3 forward;
    /**
     * Where a held player looks in the frame, about up (plan step 2.2), once its own client has turned it, or has measured the view it had
     * by a crossing's word ({@link #lookFrom}, {@link CrewLook}); null until then, and always for a body no client turns. Its world yaw and
     * pitch are set from this through the ship's pose ({@link Holds#face}).
     */
    @javax.annotation.Nullable
    public FrameLook.Angles look;
    /**
     * On its own client: the ship's orientation a crossing's exact turn started from, heard while this hold had no look
     * ({@code HeldStatePayload.lookFrom}), kept until its next tick measures the player's view by it ({@link CrewLook#take}); null
     * otherwise. Not saved, and never set on a real player's server copy.
     */
    @javax.annotation.Nullable
    org.joml.Quaterniond lookFrom;
    /** A walk across up, blocks per tick in the ship's coordinates, or zero: while it is set the body moves so, and grips otherwise. */
    public Vec3 walk = Vec3.ZERO;
    /** How far it has fallen along down since it last stood, and how far it has walked, for its steps' sounds. */
    double localFall;
    /** The game tick it was first found off the ground since it last stood, or -1 while it stands: a landing is no faster than the pull over that time. */
    long airSince = -1L;
    /**
     * How fast the body was going down its frame when this hold took it, in blocks a tick: all of a landing that pushes the deck, since
     * what the field adds after that pulls the deck up as hard as it pulls the body down. Under 0 until a player's first claim tells;
     * 0 once it has stood, and for a hold read from a save.
     */
    double enteredDown;
    /**
     * The velocity this hold brought in, in the frame's coordinates, blocks a tick ({@link BroughtIn}): the body's speed as the hold took
     * it, or, taken again on the frame it left under two seconds before, what that hold brought in and what changed since. Its part along
     * down is {@link #enteredDown}. Null for a player's hold until its first claim tells; zero once it has stood, and for a hold read from
     * a save.
     */
    @javax.annotation.Nullable
    Vec3 brought = Vec3.ZERO;
    /** {@link #enteredDown}, for a test to read. */
    public double enteredDown() {
        return enteredDown;
    }

    /** {@link #brought}, for a test to read. */
    @javax.annotation.Nullable
    public Vec3 brought() {
        return brought;
    }

    /** {@link #ground}, for a test to read. */
    @javax.annotation.Nullable
    public Vec3 ground() {
        return ground;
    }

    /** The hold this one goes on from ({@link BroughtIn#earlier}), or null: a player's first claim needs it. */
    @javax.annotation.Nullable
    BroughtIn.Ended earlier;
    /**
     * When this hold began, by its level's game time (the clock {@link BroughtIn} counts in) and by the server's own tick count (the one
     * {@link ServerPlaced} counts in; {@link ServerPlaced#NEVER} on a client), whether its word to the body's own client went out marked
     * as the server's placing, whether it was resumed from a save, and whether what it brought in was a parked twin's ({@link #broughtAs}).
     * For {@code debug held} only ({@link HoldReadout#brought}, {@link HoldReadout#placed}): private, set only by {@link #started} and
     * {@link #broughtAs}, read only by the readout, and neither saved nor sent.
     */
    private long startedTime;
    private long startedTick = ServerPlaced.NEVER;
    private boolean startedPlaced;
    private boolean resumed;
    private boolean broughtFromTwin;

    /** This hold began at game time {@code time} and server tick {@code tick}, its word marked {@code placed}, {@code resumed} from a save. */
    void started(long time, long tick, boolean placed, boolean resumed) {
        startedTime = time;
        startedTick = tick;
        startedPlaced = placed;
        this.resumed = resumed;
    }

    long startedTime() {
        return startedTime;
    }

    long startedTick() {
        return startedTick;
    }

    boolean startedPlaced() {
        return startedPlaced;
    }

    boolean resumed() {
        return resumed;
    }

    /**
     * A body taken in the place of the parked {@code like} ({@link Holds#parkInPlaceOf}) brings in what that one brought, not the speed
     * the field has given it since, which pulled the deck as hard: its landing pushes the deck by that alone ({@link BroughtIn}). Noted,
     * so {@code debug held} says whose it is and not the hold this one may have gone on from.
     */
    void broughtAs(Hold like) {
        brought = like.brought == null ? Vec3.ZERO : like.brought;
        enteredDown = Math.max(0.0, like.enteredDown);
        broughtFromTwin = true;
    }

    /** Whether what this hold brought in is a parked twin's ({@link #broughtAs}). */
    boolean broughtFromTwin() {
        return broughtFromTwin;
    }
    /** How fast a mob was really going down its frame as its last move began, in blocks a tick: the server moves it itself. */
    double sweptDown = Double.MAX_VALUE;
    double walked;
    double nextStep = 1.0;
    /** The speed it was last given in the world: anything that changes it after (a knock, a push) is added to its speed in the frame. */
    Vec3 writtenSpeed = Vec3.ZERO;
    /** Where it was first placed in the world in the last tick it was placed, and when: its real speed, which leaving the frame keeps. */
    Vec3 lastWorld;
    /** Its feet, in the frame's coordinates, at that placing: the frame's own carry is measured at them ({@link #frameCarry}). */
    Vec3 lastFeet;
    long placedTick = Long.MIN_VALUE;
    Vec3 worldSpeed = Vec3.ZERO;
    /** How far the frame alone carried its feet in the world last tick, its own walk left out: a let-go's grace is bounded by it. */
    Vec3 frameCarry = Vec3.ZERO;
    /**
     * The ship whose deck a body held in the world's frame stood on after its last move, and that ship's pose then, or null: at its next
     * tick it is carried as the deck moved under its feet since ({@code Holds.rideDeck}; the owner's answer of 2026-11-28,
     * {@code n1128f-world-hold-on-deck}). Not saved: a body loaded on a moving deck rides it from its second tick.
     */
    UUID deck;
    dev.ryanhcode.sable.companion.math.Pose3d deckPose;
    /** How far its deck carried it in its last tick, in blocks: a body that leaves the deck into the air keeps it ({@link #inherited}). */
    Vec3 deckCarry = Vec3.ZERO;
    /**
     * The deck's speed a body held in the world's frame kept on leaving it into the air, in blocks a tick: carried on each tick apart from
     * its own speed, so neither friction nor the air's drag takes it, until it lands (on a deck it is the deck's again; on the world's
     * floor it is its own, for friction to stop) or a world wall stops it ({@code Holds.rideDeck}).
     */
    Vec3 inherited = Vec3.ZERO;
    /** It came onto a deck in its last tick: at its next, the deck's carry is taken off its speed, which from then on is over the deck. */
    boolean deckArrived;
    /** A held player's moving still to spend, in blocks, and the tick it was last topped up (Holds.acceptMove). */
    double banked = Holds.MOST_BANKED;
    long bankedTick;
    /**
     * The most speed along its up that any move claim since the rule last ran ({@code Holds.decide}) told of, negative infinity for none: a
     * jump is one claim's, and the claims that come bunched after it in the same tick would hide it in {@link #velocity}, which each one
     * replaces (the Mag Boots' jump check, {@code Holds.bootsPull}). Not saved.
     */
    double risen = Double.NEGATIVE_INFINITY;
    /**
     * A held player's moves taken since the G-force meter last asked ({@link Holds#takeMoves}): its client sends one a tick, and a tick that
     * took none or several (a server hitch bunches them) moved it by no real speed.
     */
    int moves;
    /** How many of a held player's moves the server has taken short and sent back: a desync meter for the debug readout. */
    public int corrections;

    /** The furthest it was from where the frame puts it: after its own tick, after its level's tick, and after the server's tick. */
    public double driftAfterTick;
    public double driftAfterLevel;
    public double driftAfterServer;
    /** Ticks Sable said it was tracking the body, and ticks Sable had given it a speed of its own to inherit. */
    public int trackedTicks;
    public int inheritedTicks;
    public int ticks;

    Hold(UUID ship, Direction up, double pull, Vec3 feet) {
        this.ship = ship;
        this.up = up;
        this.pull = pull;
        this.feet = feet;
        this.exactUp = upVector();
    }

    /** A unit vector along up, in the ship's coordinates. */
    public Vec3 upVector() {
        return new Vec3(up.getStepX(), up.getStepY(), up.getStepZ());
    }

    /** Its real speed in the world last tick, the frame's motion included. */
    public Vec3 worldSpeed() {
        return worldSpeed;
    }
}
