package com.voidreclaimer.debug.showcase;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class BuildQueueTest {
    private static final BuildQueue.ChunkRef CHUNK = new BuildQueue.ChunkRef("void_reclaimer:deep_space", 3, -4);

    /** A world whose chunks load when told, and whose clock the test moves. */
    private static final class FakeWorld implements BuildQueue.World {
        final Set<BuildQueue.ChunkRef> loaded = new HashSet<>();
        final List<String> holds = new ArrayList<>();
        long nanos;

        @Override
        public boolean loaded(BuildQueue.ChunkRef chunk) {
            return loaded.contains(chunk);
        }

        @Override
        public boolean entityTicking(BuildQueue.ChunkRef chunk) {
            return loaded.contains(chunk);
        }

        @Override
        public void hold(BuildQueue.ChunkRef chunk, int radius) {
            holds.add(chunk.x() + "," + chunk.z() + " r" + radius);
        }

        @Override
        public long nanoTime() {
            return nanos;
        }
    }

    private static final class Log implements BuildQueue.Listener {
        final List<String> lines = new ArrayList<>();

        @Override
        public void done(String job, long ticks) {
            lines.add("done " + job + " " + ticks);
        }

        @Override
        public void failed(String job, String step, RuntimeException error) {
            lines.add("failed " + job + " at " + step + ": " + error.getMessage());
        }
    }

    /** A step that places {@code count} blocks, one budget unit each, and records each tick it worked. */
    private static BuildQueue.Step blocks(int count, List<Long> ticks) {
        return new BuildQueue.Step() {
            int placed;

            @Override
            public BuildQueue.Result run(BuildQueue.Context context) {
                ticks.add(context.gameTime());
                while (placed < count) {
                    if (!context.left()) {
                        return BuildQueue.Result.MORE;
                    }
                    placed++;
                    context.spend(1);
                }
                return BuildQueue.Result.DONE;
            }
        };
    }

    private static BuildQueue.Step action(List<String> log, String what) {
        return context -> {
            log.add(what + "@" + context.gameTime());
            return BuildQueue.Result.END_TICK;
        };
    }

    @Test
    void nothingIsBuiltBeforeItsChunksLoadAndSettle() {
        FakeWorld world = new FakeWorld();
        Log log = new Log();
        List<String> order = new ArrayList<>();
        BuildQueue queue = new BuildQueue();
        queue.add(new BuildQueue.Job("a", List.of(BuildQueue.waitForChunks(Set.of(CHUNK), false), action(order, "built")), Set.of(CHUNK), 1, log));
        for (long t = 0; t < 3; t++) {
            queue.tick(world, t);
        }
        assertTrue(order.isEmpty(), "built before its chunk loaded: " + order);
        world.loaded.add(CHUNK);
        for (long t = 3; t < 20; t++) {
            queue.tick(world, t);
        }
        assertEquals(List.of("built@" + (3 + BuildQueue.SETTLE_TICKS)), order, "built " + BuildQueue.SETTLE_TICKS + " ticks after the chunk loaded");
        assertEquals("done a " + (3 + BuildQueue.SETTLE_TICKS), log.lines.get(0));
    }

    @Test
    void aBigStepIsSpreadOverTicksByTheBudget() {
        FakeWorld world = new FakeWorld();
        List<Long> ticks = new ArrayList<>();
        BuildQueue queue = new BuildQueue();
        queue.add(new BuildQueue.Job("big", List.of(blocks(BuildQueue.MAX_OPS * 2 + 10, ticks)), Set.of(), 1, new Log()));
        for (long t = 0; t < 5; t++) {
            queue.tick(world, t);
        }
        assertEquals(List.of(0L, 1L, 2L), ticks, "two full budgets and a bit take three ticks");
        assertTrue(queue.idle());
    }

    @Test
    void anActionRunsAloneInItsTickSoTwoAssembliesNeverShareOne() {
        FakeWorld world = new FakeWorld();
        List<String> order = new ArrayList<>();
        List<Long> blockTicks = new ArrayList<>();
        BuildQueue queue = new BuildQueue();
        queue.add(new BuildQueue.Job("ships", List.of(blocks(10, blockTicks), action(order, "assemble one"), action(order, "assemble two"),
                blocks(10, blockTicks)), Set.of(), 1, new Log()));
        for (long t = 0; t < 5; t++) {
            queue.tick(world, t);
        }
        assertEquals(List.of("assemble one@0", "assemble two@1"), order);
        assertEquals(List.of(0L, 2L), blockTicks, "nothing more runs in an action's tick");
    }

    @Test
    void chunksAreHeldAgainWhileAJobRunsAndJobsGoOneAfterAnother() {
        FakeWorld world = new FakeWorld();
        Log log = new Log();
        BuildQueue queue = new BuildQueue();
        queue.add(new BuildQueue.Job("slow", List.of(BuildQueue.waitTicks(45)), Set.of(CHUNK), 2, log));
        queue.add(new BuildQueue.Job("next", List.of(BuildQueue.waitTicks(1)), Set.of(), 1, log));
        for (long t = 0; t < 60; t++) {
            queue.tick(world, t);
        }
        assertEquals(List.of("3,-4 r2", "3,-4 r2", "3,-4 r2"), world.holds, "held at 0, 20 and 40");
        assertEquals("done slow 45", log.lines.get(0));
        assertEquals("next", log.lines.get(1).split(" ")[1]);
    }

    @Test
    void aFailingStepEndsOnlyItsJobAndCancelDropsEverything() {
        FakeWorld world = new FakeWorld();
        Log log = new Log();
        List<String> order = new ArrayList<>();
        BuildQueue queue = new BuildQueue();
        BuildQueue.Step broken = context -> {
            throw new IllegalStateException("no block");
        };
        queue.add(new BuildQueue.Job("bad", List.of(broken, action(order, "never")), Set.of(), 1, log));
        queue.add(new BuildQueue.Job("good", List.of(action(order, "good")), Set.of(), 1, log));
        for (long t = 0; t < 4; t++) {
            queue.tick(world, t);
        }
        assertTrue(log.lines.get(0).startsWith("failed bad"), log.lines.toString());
        assertEquals(List.of("good@1"), order);
        queue.add(new BuildQueue.Job("dropped", List.of(BuildQueue.waitTicks(10)), Set.of(), 1, log));
        queue.tick(world, 5);
        assertFalse(queue.idle());
        queue.cancel();
        assertTrue(queue.idle());
    }

    @Test
    void theTimeBudgetStopsATickEvenWithOpsLeft() {
        FakeWorld world = new FakeWorld();
        List<Long> ticks = new ArrayList<>();
        BuildQueue queue = new BuildQueue();
        BuildQueue.Step slow = new BuildQueue.Step() {
            int done;

            @Override
            public BuildQueue.Result run(BuildQueue.Context context) {
                ticks.add(context.gameTime());
                while (done < 3) {
                    if (!context.left()) {
                        return BuildQueue.Result.MORE;
                    }
                    world.nanos += BuildQueue.MAX_NANOS;
                    done++;
                }
                return BuildQueue.Result.DONE;
            }
        };
        queue.add(new BuildQueue.Job("slow", List.of(slow), Set.of(), 1, new Log()));
        for (long t = 0; t < 5; t++) {
            queue.tick(world, t);
        }
        assertEquals(List.of(0L, 1L, 2L), ticks, "one 15 ms piece a tick");
    }
}
