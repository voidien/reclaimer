package com.voidreclaimer.gametest;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.body.BuiltinBodies;
import com.voidreclaimer.link.BodyHost;
import com.voidreclaimer.link.HostRole;
import com.voidreclaimer.link.RelayList;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.ship.jump.JumpMarks;
import com.voidreclaimer.ship.jump.JumpPlaces;
import com.voidreclaimer.ship.jump.JumpVisits;
import com.voidreclaimer.space.ModDimensions;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The jump drive's places that make themselves known (jump drive PR 2c): a station or a Relay, once a body of yours has been near. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class JumpKnownGameTests {
    private JumpKnownGameTests() {}

    private static final BlockPos KNOWN = new BlockPos(553_000, 230, 0);

    private static Optional<JumpPlaces.Known> known(ServerPlayer player, UUID id) {
        return JumpMarks.of(player).known().stream().filter(place -> place.id().equals(id)).findFirst();
    }

    /**
     * A Relay 40 blocks from the player becomes known at the next look and one 200 blocks off does not, until a shell of the player's is
     * beside it; a known Relay that moves is where the list last saw it, though no body is near it now.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aRelayNearAnyBodyOfYoursBecomesKnownAndOneFarDoesNot(GameTestHelper helper) {
        ServerLevel space = helper.getLevel().getServer().getLevel(ModDimensions.DEEP_SPACE);
        BlockPos farPos = KNOWN.offset(200, 0, 0);
        NaniteGameTests.inEntityTickingArea(helper, space, KNOWN, 3, () -> NaniteGameTests.inEntityTickingArea(helper, space, farPos, 3, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, KNOWN.getX() + 0.5, KNOWN.getY(), KNOWN.getZ() + 0.5);
            player.setData(ModAttachments.JUMP_PLACES, JumpPlaces.EMPTY);
            UUID nearId = UUID.randomUUID();
            UUID farId = UUID.randomUUID();
            Vec3 near = player.position().add(40.0, 0.0, 0.0);
            Vec3 far = Vec3.atCenterOf(farPos);
            space.setData(ModAttachments.RELAYS, space.getData(ModAttachments.RELAYS).with(new RelayList.Entry(nearId, BlockPos.containing(near), near, false, Optional.empty()))
                    .with(new RelayList.Entry(farId, farPos, far, false, Optional.empty())));
            BodyHost shell = null;
            try {
                JumpVisits.look(space);
                helper.assertTrue(known(player, nearId).filter(place -> place.kind().equals(JumpVisits.RELAY) && place.lastSeen().equals(near)
                        && place.dimension().equals(space.dimension())).isPresent(), "the Relay 40 blocks off is not known: " + JumpMarks.of(player));
                helper.assertTrue(known(player, farId).isEmpty(), "the Relay 200 blocks off is known with no body near it");

                shell = BodyHost.spawn(space, far.add(5.0, 0.0, 0.0), HostRole.SHELL, Bodies.preset(BuiltinBodies.DRONE), player.getUUID());
                JumpVisits.look(space);
                helper.assertTrue(known(player, farId).isPresent(), "a shell of the player's beside the far Relay did not make it known");

                Vec3 moved = near.add(0.0, 0.0, 500.0);
                space.setData(ModAttachments.RELAYS, space.getData(ModAttachments.RELAYS).with(new RelayList.Entry(nearId, BlockPos.containing(moved), moved, false, Optional.empty())));
                JumpVisits.look(space);
                helper.assertTrue(known(player, nearId).filter(place -> place.lastSeen().equals(moved)).isPresent(),
                        "a known Relay that moved is not where the list saw it: " + known(player, nearId));
                helper.assertTrue(JumpMarks.of(player).known().size() == 2, "a place is known twice: " + JumpMarks.of(player));
                helper.succeed();
            } finally {
                if (shell != null) {
                    shell.discard();
                }
                space.setData(ModAttachments.RELAYS, space.getData(ModAttachments.RELAYS).without(nearId).without(farId));
                TestPlayers.remove(player);
            }
        }));
    }
}
