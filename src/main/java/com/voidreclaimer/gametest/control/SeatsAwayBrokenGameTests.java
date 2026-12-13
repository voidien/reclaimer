package com.voidreclaimer.gametest.control;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.body.BuiltinBodies;
import com.voidreclaimer.gametest.PlotTicks;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.link.BodyHost;
import com.voidreclaimer.link.HostRole;
import com.voidreclaimer.link.LinkState;
import com.voidreclaimer.link.Links;
import com.voidreclaimer.link.SeatCharge;
import com.voidreclaimer.link.SeatsAway;
import com.voidreclaimer.link.UplinkSeatBlockEntity;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModBlocks;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason;
import java.nio.charset.StandardCharsets;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * An Uplink Seat that goes while its player is away (known issue lost-seat-at-login-2): broken some other way than by a black hole (another
 * LAN player breaks it), it is told lost at their login, as it would have been had they been here; taken along by a ship that only moves it,
 * it is found standing again and is not ({@code SeatsAway.seatGone}, {@code SeatsAway.seatStands}).
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class SeatsAwayBrokenGameTests {
    private SeatsAwayBrokenGameTests() {}

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aSeatBrokenWhileItsPlayerIsAwayIsLostAtTheirLogin(GameTestHelper helper) {
        broken(helper, new BlockPos(837_000, 80, 0), "vr_test_seat_broken", false);
    }

    /** The same with another player online linked from the seat meanwhile: a seat whose player is away looks free. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aSeatBrokenWhileItsPlayerIsAwayAndAnotherIsLinkedFromItIsLostAtTheirLogin(GameTestHelper helper) {
        broken(helper, new BlockPos(849_000, 80, 0), "vr_test_seat_broken_guest", true);
    }

    private static void broken(GameTestHelper helper, BlockPos at, String name, boolean guest) {
        UUID id = UUID.nameUUIDFromBytes(name.getBytes(StandardCharsets.UTF_8));
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inEntityTickingArea(helper, space, at, 1, () -> {
            clear(space, at);
            space.setBlock(at, ModBlocks.UPLINK_SEAT.get().defaultBlockState(), 3);
            UUID[] shell = new UUID[1];
            SeatsAway.Line line = loggedOut(helper, space, at, id, name, shell);
            UUID[] guestShell = new UUID[1];
            ServerPlayer other = guest ? linkedFrom(helper, space, at, name + "_b", guestShell) : null;
            space.destroyBlock(at, false);
            if (other != null) {
                tidy(space, other, guestShell[0]);
            }
            Optional<SeatsAway.Line> lost = SeatsAway.of(space.getServer(), id);
            helper.assertTrue(lost.filter(SeatsAway.Line::lost).filter(found -> found.seat().equals(line.seat())).isPresent(),
                    "breaking the seat did not mark the line of the player away lost: " + lost);
            // Longer than a seat's check, so a seat that only moved would have been found again.
            helper.runAfterDelay(2 * SeatCharge.CHECK_TICKS + 10, () -> {
                Optional<SeatsAway.Line> still = SeatsAway.of(space.getServer(), id);
                ServerPlayer back = TestPlayers.joinAs(helper, id, name);
                long seatEnd = Links.state(back).link().map(LinkState.Link::seatEnd).orElse(-1L);
                Optional<SeatsAway.Line> after = SeatsAway.of(space.getServer(), id);
                tidy(space, back, shell[0]);
                helper.assertTrue(still.filter(SeatsAway.Line::lost).isPresent(), "a broken seat's mark was taken off before the login: " + still);
                helper.assertTrue(seatEnd == lost.get().lostAt(), "the link came back with its seat lost at " + seatEnd + ", not at the break, "
                        + lost.get().lostAt());
                helper.assertTrue(after.isEmpty(), "the line outlived the login: " + after);
                helper.succeed();
            });
        });
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aSeatAShipOnlyMovedWhileItsPlayerIsAwayIsNotLostAtTheirLogin(GameTestHelper helper) {
        moved(helper, new BlockPos(843_000, 80, 0), "vr_test_seat_moved", false);
    }

    /** The same with another player online linked from the seat meanwhile. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aSeatAShipOnlyMovedWhileItsPlayerIsAwayAndAnotherIsLinkedFromItIsNotLostAtTheirLogin(GameTestHelper helper) {
        moved(helper, new BlockPos(853_000, 80, 0), "vr_test_seat_moved_guest", true);
    }

    private static void moved(GameTestHelper helper, BlockPos at, String name, boolean guest) {
        UUID id = UUID.nameUUIDFromBytes(name.getBytes(StandardCharsets.UTF_8));
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inEntityTickingArea(helper, space, at, 1, () -> {
            clear(space, at);
            BlockPos deck = at.below();
            for (BlockPos pos : BlockPos.betweenClosed(deck.offset(-1, 0, -1), deck.offset(1, 0, 1))) {
                space.setBlock(pos, Blocks.IRON_BLOCK.defaultBlockState(), 2);
            }
            space.setBlock(at, ModBlocks.UPLINK_SEAT.get().defaultBlockState(), 3);
            UUID[] shell = new UUID[1];
            loggedOut(helper, space, at, id, name, shell);
            UUID[] guestShell = new UUID[1];
            ServerPlayer other = guest ? linkedFrom(helper, space, at, name + "_b", guestShell) : null;
            var gathered = SubLevelAssemblyHelper.gatherConnectedBlocks(deck, space, 100, null);
            ServerSubLevel ship = SubLevelAssemblyHelper.assembleBlocks(space, deck, gathered.blocks(), gathered.boundingBox());
            helper.assertTrue(ship != null, "the vessel was not made");
            ship.setName("vr_test_" + at.getX());
            Optional<SeatsAway.Line> moved = SeatsAway.of(space.getServer(), id);
            PlotTicks.whenAboardTicks(helper, () -> ship, 2 * SeatCharge.CHECK_TICKS + 10, () -> {
                Optional<SeatsAway.Line> still = SeatsAway.of(space.getServer(), id);
                ServerPlayer back = TestPlayers.joinAs(helper, id, name);
                long seatEnd = Links.state(back).link().map(LinkState.Link::seatEnd).orElse(-1L);
                tidy(space, back, shell[0]);
                if (other != null) {
                    tidy(space, other, guestShell[0]);
                }
                SubLevelContainer.getContainer(space).removeSubLevel(ship, SubLevelRemovalReason.REMOVED);
                helper.assertTrue(moved.filter(SeatsAway.Line::lost).isPresent(),
                        "the ship's move did not remove the seat's block, so this test proves nothing: " + moved);
                helper.assertTrue(still.filter(line -> !line.lost()).isPresent(), "the seat found standing aboard kept its mark: " + still);
                helper.assertTrue(seatEnd == 0L, "the link came back with its seat lost at " + seatEnd + ", though a ship only moved it");
                helper.succeed();
            });
        });
    }

    /** Clears the blocks round {@code at}: the GameTest world keeps them between local runs. */
    private static void clear(ServerLevel space, BlockPos at) {
        for (BlockPos pos : BlockPos.betweenClosed(at.offset(-3, -3, -3), at.offset(3, 3, 3))) {
            space.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
        }
    }

    /**
     * A player {@code name} linked to a Drone shell from the Uplink Seat at {@code seatAt}, logged out; checks the logout wrote the seat down,
     * not lost, and hands over the line and the shell's id.
     */
    private static SeatsAway.Line loggedOut(GameTestHelper helper, ServerLevel space, BlockPos seatAt, UUID id, String name, UUID[] shell) {
        UplinkSeatBlockEntity seat = (UplinkSeatBlockEntity) space.getBlockEntity(seatAt);
        ServerPlayer player = linkedFrom(helper, space, seatAt, id, name, shell);
        TestPlayers.remove(player);
        Optional<SeatsAway.Line> line = SeatsAway.of(space.getServer(), id);
        helper.assertTrue(line.filter(found -> found.seat().equals(seat.id()) && !found.lost()).isPresent(),
                "the logout did not write down the seat the player was linked from: " + line);
        return line.get();
    }

    /** {@link #linkedFrom(GameTestHelper, ServerLevel, BlockPos, UUID, String, UUID[])} for a player {@code name}, its id from the name. */
    private static ServerPlayer linkedFrom(GameTestHelper helper, ServerLevel space, BlockPos seatAt, String name, UUID[] shell) {
        return linkedFrom(helper, space, seatAt, UUID.nameUUIDFromBytes(name.getBytes(StandardCharsets.UTF_8)), name, shell);
    }

    /** A player {@code name}, online, linked to a Drone shell from the Uplink Seat at {@code seatAt}; hands over the shell's id. */
    private static ServerPlayer linkedFrom(GameTestHelper helper, ServerLevel space, BlockPos seatAt, UUID id, String name, UUID[] shell) {
        helper.assertTrue(space.getBlockEntity(seatAt) instanceof UplinkSeatBlockEntity, "no Uplink Seat");
        UplinkSeatBlockEntity seat = (UplinkSeatBlockEntity) space.getBlockEntity(seatAt);
        ServerPlayer player = TestPlayers.joinAs(helper, id, name);
        player.setData(ModAttachments.LINK, LinkState.NONE);
        player.teleportTo(space, seatAt.getX() + 0.5, seatAt.getY() + 1, seatAt.getZ() + 0.5, 0f, 0f);
        player.hasChangedDimension();
        player.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
        BodyHost body = BodyHost.spawn(space, player.position().add(0.0, 0.0, 4.0), HostRole.SHELL, Bodies.preset(BuiltinBodies.DRONE), player.getUUID());
        Bodies.store(player, Bodies.preset(BuiltinBodies.MECH));
        helper.assertTrue(Links.link(player, body) == Links.Result.LINKED, "no link");
        shell[0] = body.getUUID();
        LinkState.Link link = Links.state(player).link().orElseThrow();
        LinkState.Place from = new LinkState.Place(space.dimension(), Vec3.atBottomCenterOf(seatAt.above()), 0f, 0f);
        player.setData(ModAttachments.LINK, Links.state(player).withLink(new LinkState.Link(link.shell(), link.epoch(), link.home(), from,
                Optional.of(seat.id()), link.since(), link.shielded(), 0L, link.drone(), Optional.empty())));
        helper.assertTrue(seat.occupant().filter(player::equals).isPresent(), "the seat does not know the player linked from it");
        return player;
    }

    /** Takes away what a test left: the shell, the link and the player. */
    private static void tidy(ServerLevel space, ServerPlayer player, UUID shell) {
        Entity left = space.getEntity(shell);
        if (left != null) {
            left.discard();
        }
        player.setData(ModAttachments.LINK, LinkState.NONE);
        TestPlayers.remove(player);
    }
}
