package com.voidreclaimer.debug.showcase;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.Set;
import javax.annotation.Nullable;

/**
 * Builds the showcase a little at a time, so a big build never stalls the server: jobs one after another, each a list of steps, and
 * each tick works through steps until a budget of block operations or time is spent. A job holds its chunks while it runs, again every
 * {@link #HOLD_EVERY} ticks; its tickets run out on their own once it ends. A step may end its tick ({@link Result#END_TICK}), so two
 * ships are never assembled in one tick, nor one removed and another assembled. Pure: the world comes in through {@link World}, so it
 * can be unit tested.
 */
public final class BuildQueue {
    /** The most block operations one tick may do, and the most time it may take. */
    public static final int MAX_OPS = 4096;
    public static final long MAX_NANOS = 15_000_000L;
    /** How often a job's chunks are held again. */
    public static final int HOLD_EVERY = 20;
    /** Ticks to wait once a job's chunks are loaded: scheduled ticks set before then are dropped. */
    public static final int SETTLE_TICKS = 5;

    /** What a step says after a turn. */
    public enum Result {
        /** The budget ran out: go on next tick. */
        MORE,
        /** Waiting for something: try again next tick. */
        WAIT,
        /** Finished: go on to the next step now if there is budget. */
        DONE,
        /** Finished, but nothing more this tick. */
        END_TICK
    }

    /** A chunk of some dimension. */
    public record ChunkRef(String dimension, int x, int z) {}

    /** What the queue needs of the world. */
    public interface World {
        boolean loaded(ChunkRef chunk);

        boolean entityTicking(ChunkRef chunk);

        /** Holds a chunk (and its neighbours out to {@code radius}) loaded for a while. */
        void hold(ChunkRef chunk, int radius);

        long nanoTime();
    }

    /** One tick's turn: the world, the time, and the budget left. */
    public interface Context {
        World world();

        long gameTime();

        /** Whether there is budget for more this tick. */
        boolean left();

        /** Spends {@code ops} block operations of the budget. */
        void spend(int ops);
    }

    /** One step of a job, which keeps its own place between turns. */
    public interface Step {
        Result run(Context context);

        default String name() {
            return getClass().getSimpleName();
        }
    }

    /** Told when a job ends. */
    public interface Listener {
        void done(String job, long ticks);

        void failed(String job, String step, RuntimeException error);
    }

    /**
     * A job: its steps, the chunks it holds while it runs (entity-ticking ones when {@code radius} is 2), and who is told when it ends.
     */
    public record Job(String name, List<Step> steps, Set<ChunkRef> chunks, int radius, Listener listener) {}

    private final Deque<Job> jobs = new ArrayDeque<>();
    @Nullable
    private Job current;
    private int index;
    private long started;
    private long lastHold = Long.MIN_VALUE;

    public void add(Job job) {
        jobs.add(job);
    }

    /** Drops every job, the one under way too. */
    public void cancel() {
        jobs.clear();
        current = null;
    }

    public boolean idle() {
        return current == null && jobs.isEmpty();
    }

    /** The job under way, if any. */
    @Nullable
    public String working() {
        return current == null ? null : current.name();
    }

    /** Jobs waiting behind the one under way. */
    public int waiting() {
        return jobs.size();
    }

    /** One tick's work. */
    public void tick(World world, long gameTime) {
        if (current == null) {
            current = jobs.poll();
            if (current == null) {
                return;
            }
            index = 0;
            started = gameTime;
            lastHold = Long.MIN_VALUE;
        }
        if (lastHold == Long.MIN_VALUE || gameTime - lastHold >= HOLD_EVERY) {
            current.chunks().forEach(chunk -> world.hold(chunk, current.radius()));
            lastHold = gameTime;
        }
        Turn turn = new Turn(world, gameTime);
        Job job = current;
        while (index < job.steps().size()) {
            Step step = job.steps().get(index);
            Result result;
            try {
                result = step.run(turn);
            } catch (RuntimeException e) {
                current = null;
                job.listener().failed(job.name(), step.name(), e);
                return;
            }
            switch (result) {
                case MORE, WAIT -> {
                    return;
                }
                case END_TICK -> {
                    index++;
                    if (index >= job.steps().size()) {
                        finish(job, gameTime);
                    }
                    return;
                }
                case DONE -> {
                    index++;
                    if (!turn.left()) {
                        if (index >= job.steps().size()) {
                            finish(job, gameTime);
                        }
                        return;
                    }
                }
            }
        }
        finish(job, gameTime);
    }

    private void finish(Job job, long gameTime) {
        current = null;
        job.listener().done(job.name(), gameTime - started);
    }

    /** Waits for every chunk to be loaded (entity-ticking if {@code entities}), then {@link #SETTLE_TICKS} more. */
    public static Step waitForChunks(Set<ChunkRef> chunks, boolean entities) {
        return new Step() {
            private long readyAt = Long.MIN_VALUE;

            @Override
            public Result run(Context context) {
                if (readyAt == Long.MIN_VALUE) {
                    for (ChunkRef chunk : chunks) {
                        if (!context.world().loaded(chunk) || entities && !context.world().entityTicking(chunk)) {
                            return Result.WAIT;
                        }
                    }
                    readyAt = context.gameTime() + SETTLE_TICKS;
                }
                return context.gameTime() >= readyAt ? Result.DONE : Result.WAIT;
            }

            @Override
            public String name() {
                return "wait for chunks";
            }
        };
    }

    /** Waits {@code ticks} ticks. */
    public static Step waitTicks(int ticks) {
        return new Step() {
            private long until = Long.MIN_VALUE;

            @Override
            public Result run(Context context) {
                if (until == Long.MIN_VALUE) {
                    until = context.gameTime() + ticks;
                }
                return context.gameTime() >= until ? Result.DONE : Result.WAIT;
            }

            @Override
            public String name() {
                return "wait " + ticks + " ticks";
            }
        };
    }

    private static final class Turn implements Context {
        private final World world;
        private final long gameTime;
        private final long deadline;
        private int ops;

        Turn(World world, long gameTime) {
            this.world = world;
            this.gameTime = gameTime;
            this.deadline = world.nanoTime() + MAX_NANOS;
        }

        @Override
        public World world() {
            return world;
        }

        @Override
        public long gameTime() {
            return gameTime;
        }

        @Override
        public boolean left() {
            return ops < MAX_OPS && world.nanoTime() < deadline;
        }

        @Override
        public void spend(int ops) {
            this.ops += ops;
        }
    }
}
