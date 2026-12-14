package com.voidreclaimer.gametest.ships;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.ship.jump.JumpMarks;
import com.voidreclaimer.ship.jump.JumpPlaces;
import java.util.UUID;
import net.minecraft.commands.Commands;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The jump drive's debug commands that fill and empty a player's list of places ({@code n1120n-debug-jumpmark-at}): {@code debug jumpmarkat} marks
 * a point without going there, in any dimension, and {@code debug jumpplaces <player> clear} empties the list. Run as the real commands, since the
 * way each is read (a position, a dimension, a name that starts like the other command's words) is most of what they do.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class JumpDebugGameTests {
    private JumpDebugGameTests() {}

    /** Runs {@code void_reclaimer debug <rest>} as {@code player} with a gamemaster's permission; returns the command's result. */
    private static int run(ServerPlayer player, String rest) {
        var source = player.createCommandSourceStack().withPermission(Commands.LEVEL_GAMEMASTERS).withSuppressedOutput();
        try {
            return player.server.getCommands().getDispatcher().execute("void_reclaimer debug " + rest, source);
        } catch (CommandSyntaxException e) {
            throw new IllegalStateException("debug " + rest + " did not run: " + e.getMessage());
        }
    }

    private static ResourceKey<Level> dimension(String namespace, String path) {
        return ResourceKey.create(Registries.DIMENSION, ResourceLocation.fromNamespaceAndPath(namespace, path));
    }

    /**
     * A mark lands at the exact point named (a whole number is not moved to a block's middle), in the player's own dimension or the one named, a
     * gone mod's included, and {@code ~} is where the one who types is; a name that starts with {@code at} or {@code in} is a name; the list fills
     * to {@code jump.mostMarks} and refuses the next, though a name again still moves its mark; {@code clear} empties it, known places too.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void debugJumpmarkatMarksAnyPointInAnyDimensionAndFillsTheListAndClearEmptiesIt(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 444_000.5, 80, 0.5);
        try {
            ResourceKey<Level> space = player.level().dimension();
            helper.assertTrue(com.voidreclaimer.marks.PlayerWaypoints.of(player).list().isEmpty(), "a new player already had marks: " + JumpMarks.of(player));
            helper.assertTrue(run(player, "jumpmarkat @s 100000000 5 -7 Far") == 1, "a mark at a far point was refused");
            com.voidreclaimer.marks.Waypoint far = com.voidreclaimer.marks.PlayerWaypoints.of(player).named("Far").orElseThrow(() -> new IllegalStateException("the far mark is not there"));
            helper.assertTrue(far.at().equals(new Vec3(100_000_000, 5, -7)) && far.dimension().equals(space),
                    "the far mark is at " + far.at() + " in " + far.dimension().location() + ", not exactly 100000000 5 -7 in the player's own dimension");

            helper.assertTrue(run(player, "jumpmarkat @s in gone_mod:hollow 1 2 3 Lost Hollow") == 1, "a mark in a dimension no mod has now was refused");
            com.voidreclaimer.marks.Waypoint lost = com.voidreclaimer.marks.PlayerWaypoints.of(player).named("Lost Hollow").orElseThrow(() -> new IllegalStateException("the mark in the gone dimension is not there"));
            helper.assertTrue(lost.dimension().equals(dimension("gone_mod", "hollow")) && lost.at().equals(new Vec3(1, 2, 3)),
                    "the mark in the gone dimension reads " + lost.dimension().location() + " " + lost.at());

            helper.assertTrue(run(player, "jumpmarkat @s ~ ~10 ~ in the dark") == 1 && run(player, "jumpmarkat @s in minecraft:the_nether 0.5 64 0.5 at the dock") == 1,
                    "a name that starts like the command's own words was refused");
            Vec3 up = com.voidreclaimer.marks.PlayerWaypoints.of(player).named("in the dark").orElseThrow(() -> new IllegalStateException("the mark named 'in the dark' is not there")).at();
            helper.assertTrue(up.distanceTo(player.position().add(0, 10, 0)) < 1e-9, "~ ~10 ~ marked " + up + ", not ten above the one who typed at " + player.position());
            helper.assertTrue(com.voidreclaimer.marks.PlayerWaypoints.of(player).named("at the dock").orElseThrow().dimension().equals(Level.NETHER), "the nether mark is not in the nether");

            helper.assertTrue(run(player, "jumpmark @s at home") == 1 && com.voidreclaimer.marks.PlayerWaypoints.of(player).named("at home").orElseThrow().at().equals(JumpMarks.here(player)),
                    "the old jumpmark no longer takes a name that starts with 'at' (it marks where the player is)");

            helper.assertTrue(run(player, "jumpmarkat @s 1 1 1 § ") == 0 && com.voidreclaimer.marks.PlayerWaypoints.of(player).list().size() == 5,
                    "a name with nothing left once clean was taken, or the list changed: " + com.voidreclaimer.marks.PlayerWaypoints.of(player).list().size() + " marks");

            int most = Config.JUMP_MOST_MARKS.get();
            int made = com.voidreclaimer.marks.PlayerWaypoints.of(player).list().size();
            helper.assertTrue(made == 5 && most > made, "the test expects five marks so far and a limit above them, read " + made + " and " + most);
            for (int i = made; i < most; i++) {
                helper.assertTrue(run(player, "jumpmarkat @s " + i + " 0 0 Mark " + i) == 1, "mark " + i + " of " + most + " was refused");
            }
            helper.assertTrue(com.voidreclaimer.marks.PlayerWaypoints.of(player).list().size() == most, "the list holds " + com.voidreclaimer.marks.PlayerWaypoints.of(player).list().size() + ", not " + most);
            helper.assertTrue(run(player, "jumpmarkat @s 9 9 9 One too many") == 0 && com.voidreclaimer.marks.PlayerWaypoints.of(player).named("One too many").isEmpty()
                    && com.voidreclaimer.marks.PlayerWaypoints.of(player).list().size() == most, "a mark past the most was not refused");
            helper.assertTrue(run(player, "jumpmarkat @s 7 7 7 far") == 1 && com.voidreclaimer.marks.PlayerWaypoints.of(player).named("Far").orElseThrow().at().equals(new Vec3(7, 7, 7))
                    && com.voidreclaimer.marks.PlayerWaypoints.of(player).list().size() == most, "a name again did not move its mark at the full list");
            player.setData(ModAttachments.JUMP_PLACES, JumpMarks.of(player)
                    .withKnown(new JumpPlaces.Known(VoidReclaimer.id("station"), UUID.randomUUID(), space, "Dock", Vec3.ZERO)));
            helper.assertTrue(JumpMarks.of(player).known().size() == 1, "the made-up known place is not there");
            helper.assertTrue(run(player, "jumpplaces @s clear") == 1, "clear did not run");
            helper.assertTrue(com.voidreclaimer.marks.PlayerWaypoints.of(player).list().isEmpty() && JumpMarks.of(player).known().isEmpty(),
                    "clear left " + com.voidreclaimer.marks.PlayerWaypoints.of(player).list().size() + " marks and " + JumpMarks.of(player).known().size() + " known places");
            helper.assertTrue(run(player, "jumpmarkat @s 1 1 1 Again") == 1 && com.voidreclaimer.marks.PlayerWaypoints.of(player).list().size() == 1, "the list does not take a mark after a clear");
            helper.succeed();
        } finally {
            TestPlayers.remove(player);
        }
    }
}
