package com.voidreclaimer.hull;

import java.util.concurrent.atomic.AtomicLong;
import javax.annotation.Nullable;
import net.neoforged.neoforge.client.model.data.ModelProperty;

/**
 * Where a Sliding Hatch's panel is drawn on the client (the owner's answer of 2026-12-01, row n1201d-perf-hatch-mesh): in the chunk
 * mesh, culled and batched like any block, while its door is shut and still; by its block entity renderer while the door moves or
 * stands open. A section's mesh is built off the main thread and comes on screen a frame or more after it is asked for, so the hand-off
 * waits for it both ways. Going in, the renderer goes on drawing the shut panel over the mesh's (the same quads, so nothing shows) until
 * a mesh built with the panel is surely on screen. Coming out, when a mesh with the panel may still be on screen, the renderer holds the
 * panel where it is until a mesh built without it is, and only then lets it slide, so no frame shows the panel missing or twice; the
 * slide then runs that much behind the door's own clock ({@link #drawnElapsed}), never more than {@link #MOST_HOLD_TICKS}.
 *
 * <p>Each change of side is a new hand-off, counted by {@code epoch}: odd while the panel is in the mesh. A mesh build reads the
 * hand-off it was asked for ({@link Snapshot}) and says so with the frame it read it at ({@link Snapshot#built}, from the build's own
 * thread); a build of an older hand-off says nothing. Pure, so the hand-off is unit tested; only the client changes it, on its main
 * thread, but a server's block entity has one too, never used.
 */
public final class HatchMesh {
    /** The model data a hatch's block model reads: what it is asked to draw in the mesh. */
    public static final ModelProperty<Snapshot> PROPERTY = new ModelProperty<>();
    /**
     * Frames from a mesh build reading a hatch to that mesh surely being drawn: the build runs on a worker during one frame, and is
     * uploaded at the start of the next frame after it ends, before the world is drawn. One frame more for a build that runs long.
     */
    public static final int SETTLE_FRAMES = 3;
    /** The longest a panel leaving the mesh is held where it is while its section's new mesh is built, in ticks; then it slides anyway. */
    public static final int MOST_HOLD_TICKS = 10;
    private static final long NOTHING_BUILT = pack(-1, 0);

    private boolean meshed;
    private int epoch;
    /** The newest hand-off a mesh build read, and the frame it read it at, packed; written by the builds' threads. */
    private final AtomicLong built = new AtomicLong(NOTHING_BUILT);
    /** Whether the panel is held where it is until a mesh without it is on screen. */
    private boolean holding;
    private long holdSince;
    /** Ticks the drawn slide runs behind the door's own: how long it was held. */
    private float lag;

    /** What a mesh build reads: whether the panel is in the mesh, and which hand-off it belongs to. */
    public record Snapshot(HatchMesh mesh, int epoch) {
        /** Whether the mesh draws the panel. */
        public boolean inMesh() {
            return (epoch & 1) == 1;
        }

        /** A mesh build read this at frame {@code frame}. Any thread. */
        public void built(int frame) {
            mesh.built(epoch, frame);
        }
    }

    private static long pack(int epoch, int frame) {
        return ((long) epoch << 32) | (frame & 0xFFFFFFFFL);
    }

    private static int epochOf(long packed) {
        return (int) (packed >> 32);
    }

    private static int frameOf(long packed) {
        return (int) packed;
    }

    /**
     * Whether a hatch's block model draws the panel when asked with {@code asked} (null: asked with no word from the hatch, by a level that
     * keeps no model data, so nothing). A mesh build ({@code building}: it asks for a chunk layer, which the block-breaking overlay does
     * not) says it read it, at frame {@code frame}.
     */
    public static boolean meshDraws(@Nullable Snapshot asked, boolean building, int frame) {
        if (asked == null) {
            return false;
        }
        if (building) {
            asked.built(frame);
        }
        return asked.inMesh();
    }

    /** What a mesh build asked for now reads. */
    public Snapshot snapshot() {
        return new Snapshot(this, epoch);
    }

    /** Whether the panel is in the chunk mesh, or on its way there. */
    public boolean meshed() {
        return meshed;
    }

    /** Whether the panel is held where it is, waiting for a mesh without it. */
    public boolean holding() {
        return holding;
    }

    void built(int epoch, int frame) {
        long next = pack(epoch, frame);
        while (true) {
            long last = built.get();
            // Only a newer hand-off: a second build of the same one is no earlier, and an older one's is out of date.
            if (epochOf(last) >= epoch || built.compareAndSet(last, next)) {
                return;
            }
        }
    }

    /** Whether a mesh built for the present hand-off is surely on screen at frame {@code frame}. */
    public boolean settled(int frame) {
        long last = built.get();
        return epochOf(last) == epoch && frame - frameOf(last) >= SETTLE_FRAMES;
    }

    /**
     * Frames at {@code frame} since a mesh build read the present hand-off, or -1 if none has yet. Read only, for {@code /vrclient
     * hatches}.
     */
    public int framesSinceBuilt(int frame) {
        long last = built.get();
        return epochOf(last) == epoch ? frame - frameOf(last) : -1;
    }

    /** Whether the renderer draws nothing at frame {@code frame}: the panel is in a mesh surely on screen. */
    public boolean hidden(int frame) {
        return meshed && settled(frame);
    }

    /**
     * The door came to rest shut: the panel goes into the mesh. Returns whether it changed, so that the hatch's section is built again;
     * the renderer goes on drawing it until that mesh is on screen ({@link #hidden}).
     */
    public boolean enter() {
        if (meshed) {
            return false;
        }
        meshed = true;
        epoch++;
        holding = false;
        lag = 0f;
        return true;
    }

    /**
     * The server sent the door's motion at tick {@code tick}; {@code stillShut} is whether it is shut and still by it. A door that set off
     * takes its panel out of the mesh, and holds it where it is if a mesh with it was built; returns whether it changed, so that the
     * section is built again. A door already out of the mesh follows the new motion on its own clock.
     */
    public boolean leave(boolean stillShut, long tick) {
        if (!meshed) {
            lag = 0f;
            return false;
        }
        if (stillShut) {
            return false;
        }
        // A mesh may hold the panel only if a build read it in: never one (a renderer that does not read model data), nothing to wait for.
        holding = epochOf(built.get()) == epoch;
        holdSince = tick;
        meshed = false;
        epoch++;
        lag = 0f;
        return true;
    }

    /** Ticks since the panel was held, at tick {@code tick} plus {@code partial}. */
    public float sinceHold(long tick, float partial) {
        return (float) (tick - holdSince) + partial;
    }

    /**
     * How far along its slide to draw the panel, {@code elapsed} ticks after its door set off by the door's own clock, {@code sinceHold}
     * ticks after it was held, at frame {@code frame}: at the start while it is held; once a mesh without it is on screen, or after
     * {@link #MOST_HOLD_TICKS}, the slide starts from there and runs that much behind, never more than {@link #MOST_HOLD_TICKS}: a door
     * that set off while no one drew it (behind the camera) is drawn as far along as that when it is first seen, not from the start.
     */
    public float drawnElapsed(float elapsed, float sinceHold, int frame) {
        if (holding) {
            if (!settled(frame) && sinceHold < MOST_HOLD_TICKS) {
                return 0f;
            }
            holding = false;
            lag = Math.min(MOST_HOLD_TICKS, Math.max(0f, elapsed));
        }
        return elapsed - lag;
    }
}
