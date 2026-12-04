package com.voidreclaimer.gametest;

import com.simibubi.create.content.kinetics.motor.CreativeMotorBlockEntity;
import com.voidreclaimer.VoidReclaimer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;

/**
 * A rig is a machine setup that a test runs for real and a Ponder scene can show. There is one file for both: the structure
 * {@code assets/void_reclaimer/ponder/<name>.nbt}, written from its layout by {@code tools/ponder_structures.py}. A test places it in
 * deep space, where a player builds, and a creative motor drives it, so Create's own network and machines do the work.
 */
public final class Rigs {
    private Rigs() {}

    /** Places a Ponder structure with its lowest corner at {@code corner} ({@link com.voidreclaimer.debug.PonderStructures}). */
    public static void place(ServerLevel level, BlockPos corner, String name) {
        com.voidreclaimer.debug.PonderStructures.place(level, corner, name);
    }

    /** Sets a rig's creative motor turning. It starts at 16 RPM. */
    public static void turn(ServerLevel level, BlockPos motor, int rpm) {
        ((CreativeMotorBlockEntity) level.getBlockEntity(motor)).generatedSpeed.setValue(rpm);
    }

    /** Every recipe of a type that we ship, in a fixed order. */
    public static List<RecipeHolder<?>> recipes(ServerLevel level, RecipeType<?> type) {
        return level.getRecipeManager().getRecipes().stream()
                .filter(holder -> holder.value().getType() == type && holder.id().getNamespace().equals(VoidReclaimer.MOD_ID))
                .sorted(Comparator.comparing(holder -> holder.id().toString()))
                .toList();
    }

    /**
     * Runs one job after another on a rig, each with {@code limit} ticks to finish, then ends the test with every failure at once, so
     * one broken recipe doesn't hide the next.
     *
     * @param start  sets a job going
     * @param result null while it runs, then an empty text if it worked or what went wrong
     * @param clear  empties the rig for the next job, whatever happened
     */
    public static <T> void runAll(GameTestHelper helper, List<T> jobs, int limit, Function<T, String> name, Consumer<T> start, Function<T, String> result, Consumer<T> clear) {
        helper.assertTrue(!jobs.isEmpty(), "no jobs for this rig");
        step(helper, jobs, 0, 0, limit, name, start, result, clear, new ArrayList<>());
    }

    private static <T> void step(GameTestHelper helper, List<T> jobs, int index, int ticks, int limit, Function<T, String> name, Consumer<T> start,
                                 Function<T, String> result, Consumer<T> clear, List<String> problems) {
        if (index == jobs.size()) {
            helper.assertTrue(problems.isEmpty(), problems.size() + " of " + jobs.size() + " failed:\n" + String.join("\n", problems));
            helper.succeed();
            return;
        }
        T job = jobs.get(index);
        if (ticks == 0) {
            start.accept(job);
        }
        String outcome = result.apply(job);
        if (outcome == null && ticks < limit) {
            helper.runAfterDelay(1, () -> step(helper, jobs, index, ticks + 1, limit, name, start, result, clear, problems));
            return;
        }
        if (outcome == null) {
            problems.add(name.apply(job) + ": nothing after " + limit + " ticks");
        } else if (!outcome.isEmpty()) {
            problems.add(name.apply(job) + ": " + outcome);
        }
        clear.accept(job);
        helper.runAfterDelay(1, () -> step(helper, jobs, index + 1, 0, limit, name, start, result, clear, problems));
    }
}
