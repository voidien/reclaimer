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

/**
 * {@code body fit <player> modules next|all} ({@code debug.UnmodelledFit}) on a full leviathan body. {@code unmodelled} is the same code over the
 * modules with no model, a list that empties as the art comes in, so the tests go through every module.
 */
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

    /** The modules of {@code ids} on the body, by path. */
    private static Set<String> picksOn(BodyData body, List<ResourceLocation> ids) {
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
    public static void allFitsTheModulesItNames(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 1_657_000.5, 80, 0.5);
        try {
            List<ResourceLocation> ids = UnmodelledFit.modules();
            helper.assertTrue(ids.size() > 40, "found only " + ids.size() + " modules of ours: is the read broken?");
            Bodies.store(player, TestBodies.of(helper, TestBodies.LEVIATHAN, true));
            Set<String> startOn = picksOn(Bodies.data(player), ids);
            List<String> lines = TestCommands.run(as(player), "void_reclaimer body fit @s modules all");
            helper.assertTrue(!lines.isEmpty() && lines.get(0).startsWith("Fitted "), "all said " + lines);
            Set<String> on = picksOn(Bodies.data(player), ids);
            Set<String> named = new HashSet<>();
            for (String one : lines.get(0).substring(lines.get(0).indexOf(": ") + 2).split(", ")) {
                helper.assertTrue(named.add(one.substring(0, one.indexOf(" on "))), "all named " + one + " twice: " + lines);
            }
            helper.assertTrue(named.size() > 5 && on.containsAll(named), "all named " + named + " but the leviathan holds " + on);
            on.removeAll(named);
            helper.assertTrue(startOn.containsAll(on), "all fitted some it did not name: " + on + " are on the body, " + startOn + " were before");
            helper.succeed();
        } finally {
            TestPlayers.remove(player);
        }
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public static void nextStepsThroughOneAtATimeAndPutsTheBodyBack(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 1_658_000.5, 80, 0.5);
        try {
            List<ResourceLocation> ids = UnmodelledFit.modules();
            Bodies.store(player, TestBodies.of(helper, TestBodies.LEVIATHAN, true));
            BodyData start = Bodies.data(player);
            Set<String> startOn = picksOn(start, ids);
            String command = "void_reclaimer body fit @s modules next";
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
                    UnmodelledFit.Picks other = new UnmodelledFit.Picks("test picks", List.of(VoidReclaimer.id("dust_sensor")));
                    List<String> fresh = UnmodelledFit.next(player, other);
                    helper.assertTrue(fresh.get(fresh.size() - 1).startsWith("Fitted dust_sensor on "),
                            "next over other picks did not start from their first: " + fresh);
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
                Set<String> on = picksOn(Bodies.data(player), ids);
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
