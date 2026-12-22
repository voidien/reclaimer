package com.voidreclaimer.gametest.debug;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.body.BodyData;
import com.voidreclaimer.debug.UnmodelledFit;
import com.voidreclaimer.gametest.TestBodies;
import com.voidreclaimer.gametest.TestCommands;
import com.voidreclaimer.gametest.TestPlayers;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** {@code body fit <player> unmodelled next|all} ({@code debug.UnmodelledFit}) on a leviathan full of modules. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class UnmodelledFitGameTests {
    private UnmodelledFitGameTests() {}

    /** Whether the two bodies hold the same module on every mount (an emptied mount counts as none). */
    private static boolean sameModules(BodyData a, BodyData b) {
        Set<BodyData.Mount> mounts = new HashSet<>(a.modules().keySet());
        mounts.addAll(b.modules().keySet());
        return mounts.stream().allMatch(mount -> ItemStack.matches(a.module(mount), b.module(mount)));
    }

    /** The test player as the command's source, a game master: {@code @s} is it. */
    private static net.minecraft.commands.CommandSourceStack as(ServerPlayer player) {
        return player.createCommandSourceStack().withPermission(net.minecraft.commands.Commands.LEVEL_GAMEMASTERS);
    }

    /** The unmodelled modules on the body, by path. */
    private static Set<String> unmodelledOn(BodyData body, List<ResourceLocation> ids) {
        Set<String> on = new HashSet<>();
        for (ItemStack stack : body.modules().values()) {
            ResourceLocation id = BuiltInRegistries.ITEM.getKey(stack.getItem());
            if (!stack.isEmpty() && ids.contains(id)) {
                on.add(id.getPath());
            }
        }
        return on;
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public static void allFitsTheUnmodelledModulesItNames(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 1_657_000.5, 80, 0.5);
        try {
            List<ResourceLocation> ids = UnmodelledFit.unmodelled();
            helper.assertTrue(!ids.isEmpty(), "no module without a model was found: is the art drop in, or the read broken?");
            Bodies.store(player, TestBodies.of(helper, TestBodies.LEVIATHAN, true));
            List<String> lines = TestCommands.run(as(player), "void_reclaimer body fit @s unmodelled all");
            helper.assertTrue(!lines.isEmpty() && lines.get(0).startsWith("Fitted "), "all said " + lines);
            Set<String> on = unmodelledOn(Bodies.data(player), ids);
            helper.assertTrue(on.size() > 5, "only " + on + " are on the leviathan after all: " + lines);
            for (String path : on) {
                helper.assertTrue(lines.get(0).contains(path + " on "), path + " is on the body but all did not name it: " + lines);
            }
            int named = lines.get(0).substring(lines.get(0).indexOf(": ") + 2).split(", ").length;
            helper.assertTrue(named == on.size(), "all named " + named + " fitted but " + on.size() + " are on the body: " + lines);
            helper.succeed();
        } finally {
            TestPlayers.remove(player);
        }
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public static void nextStepsThroughOneAtATimeAndPutsTheBodyBack(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 1_658_000.5, 80, 0.5);
        try {
            List<ResourceLocation> ids = UnmodelledFit.unmodelled();
            Bodies.store(player, TestBodies.of(helper, TestBodies.LEVIATHAN, true));
            BodyData start = Bodies.data(player);
            Set<String> startOn = unmodelledOn(start, ids);
            String command = "void_reclaimer body fit @s unmodelled next";
            int lastAt = -1;
            int fitted = 0;
            String first = null;
            for (int step = 0; step <= ids.size() + 1; step++) {
                List<String> lines = TestCommands.run(as(player), command);
                String last = lines.get(lines.size() - 1);
                if (last.startsWith("Done:")) {
                    helper.assertTrue(fitted > 5, "next was done after only " + fitted + " modules");
                    helper.assertTrue(sameModules(start, Bodies.data(player)), "the body was not put back as it was once next was done");
                    List<String> again = TestCommands.run(as(player), command);
                    helper.assertTrue(again.get(again.size() - 1).startsWith("Fitted " + first + " on "),
                            "after done next did not start again from " + first + ": " + again);
                    helper.succeed();
                    return;
                }
                helper.assertTrue(last.startsWith("Fitted "), "next said " + lines);
                String path = last.substring("Fitted ".length(), last.indexOf(" on "));
                int at = ids.indexOf(VoidReclaimer.id(path));
                helper.assertTrue(at > lastAt, "next fitted " + path + " after the " + (lastAt + 1) + "th: not in order");
                lastAt = at;
                if (first == null) {
                    first = path;
                }
                fitted++;
                Set<String> on = unmodelledOn(Bodies.data(player), ids);
                on.removeAll(startOn);
                helper.assertTrue(on.equals(Set.of(path)) || startOn.contains(path) && on.isEmpty(),
                        "after next fitted " + path + " the body holds " + on + " it did not hold before");
            }
            helper.fail("next never said it was done in " + (ids.size() + 2) + " steps");
        } finally {
            TestPlayers.remove(player);
        }
    }
}
