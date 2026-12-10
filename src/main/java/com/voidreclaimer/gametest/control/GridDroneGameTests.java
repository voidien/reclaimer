package com.voidreclaimer.gametest.control;

import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.body.BuiltinBodies;
import com.voidreclaimer.control.GridDrones;
import com.voidreclaimer.control.Grids;
import com.voidreclaimer.debug.GridReadout;
import com.voidreclaimer.gametest.HeldDecks;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestGrids;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.gametest.ships.AeronauticsGameTests;
import com.voidreclaimer.helper.DroneIndex;
import com.voidreclaimer.helper.HelperDrone;
import com.voidreclaimer.helper.HelperLinks;
import com.voidreclaimer.link.BodyHost;
import com.voidreclaimer.link.HostRole;
import com.voidreclaimer.network.GridDronesPayload;
import com.voidreclaimer.ship.Aboard;
import com.voidreclaimer.ship.Ships;
import com.voidreclaimer.space.ModDimensions;
import com.voidreclaimer.space.hold.Holds;
import dev.ryanhcode.sable.sublevel.SubLevel;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Grid part 3 ({@code control/GridDrones}): the helper drones linked to a grid, whoever owns them, a LAN guest's included; one not loaded
 * as not loaded at its last place; never a shell. On the {@link TestGrids} deck, a player held on it and Sable counting it on no ship.
 */
@GameTestHolder(AeronauticsGameTests.NAMESPACE)
@PrefixGameTestTemplate(false)
public final class GridDroneGameTests {
    private GridDroneGameTests() {}

    private static ServerLevel space(GameTestHelper helper) {
        return helper.getLevel().getServer().getLevel(ModDimensions.DEEP_SPACE);
    }

    @FunctionalInterface
    private interface Body {
        void run(ServerLevel space, TestGrids.Grid grid, ServerPlayer player, BlockPos chest, List<HelperDrone> made);
    }

    /**
     * Builds the deck at {@code pos} with a player held on it, then runs {@code body} with Sable counting the player as on no ship, the
     * deck's chest (in the ship's plot) at hand; tidies up the drones {@code body} made, their index rows too.
     */
    private static void onTheDeck(GameTestHelper helper, BlockPos pos, Body body) {
        ServerLevel space = space(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            TestGrids.Grid grid = TestGrids.build(space, pos);
            helper.runAfterDelay(5, () -> {
                Vec3 at = grid.deck().world(grid.deck().local(1.0, 0.0, 1.0));
                ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, at.x, at.y, at.z);
                List<HelperDrone> made = new ArrayList<>();
                Function<Player, SubLevel> sables = Aboard.trackedBy;
                try {
                    Holds.hold(player, grid.deck().ship(), Direction.UP, HeldDecks.PULL);
                    Aboard.trackedBy = who -> who == player ? null : sables.apply(who);
                    BlockPos chest = null;
                    for (BlockEntity entity : Ships.entitiesOf(space, grid.deck().ship())) {
                        if (entity instanceof ChestBlockEntity) {
                            chest = entity.getBlockPos();
                        }
                    }
                    helper.assertTrue(chest != null, "the deck has no chest");
                    helper.assertTrue(Grids.of(player) != null && Grids.of(player).ship() == grid.deck().ship(), "the player is not on the deck's grid");
                    body.run(space, grid, player, chest, made);
                } finally {
                    Aboard.trackedBy = sables;
                    for (HelperDrone drone : made) {
                        DroneIndex.forget(space.getServer(), drone.getUUID(), drone.linkEpoch());
                        if (!drone.isRemoved()) {
                            drone.discard();
                        }
                    }
                    Holds.release(player);
                    TestPlayers.remove(player);
                    grid.remove(space);
                }
                helper.succeed();
            });
        });
    }

    private static Optional<GridDronesPayload.Drone> listed(GridDronesPayload answer, HelperDrone drone) {
        return answer.drones().stream().filter(found -> found.id().equals(drone.getUUID())).findFirst();
    }

    /**
     * A drone linked to the deck's chest is on the deck's grid, loaded, with its owner and the link that put it there; one linked elsewhere
     * is not; a LAN guest's drone linked to the deck is, with the guest as its owner; a shell standing on the deck is never read as a
     * drone. {@code debug grid} names them in and out.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void everyDroneLinkedToTheDeckIsOnItsGridAGuestsIncluded(GameTestHelper helper) {
        BlockPos pos = new BlockPos(911_000, 230, 3_000);
        onTheDeck(helper, pos, (space, grid, player, chest, made) -> {
            ServerPlayer guest = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 12, pos.getZ() + 0.5);
            BodyHost shell = null;
            try {
                BlockPos world = pos.offset(10, 0, 0);
                Vec3 near = Vec3.atCenterOf(pos.offset(0, 6, 6));
                HelperDrone in = HelperDrone.spawn(space, near, new HelperLinks(Optional.of(world), Optional.of(chest)), player.getUUID());
                HelperDrone out = HelperDrone.spawn(space, near.add(2, 0, 0), new HelperLinks(Optional.of(world), Optional.of(pos.offset(12, 0, 0))), player.getUUID());
                HelperDrone guests = HelperDrone.spawn(space, near.add(-2, 0, 0), new HelperLinks(Optional.of(chest), Optional.of(world)), guest.getUUID());
                made.addAll(List.of(in, out, guests));
                shell = BodyHost.spawn(space, grid.deck().world(grid.deck().local(-1.0, 0.0, -1.0)), HostRole.SHELL, Bodies.preset(BuiltinBodies.MECH), player.getUUID());

                GridDronesPayload answer = GridDrones.payload(player);
                GridDronesPayload.Drone mine = listed(answer, in).orElse(null);
                helper.assertTrue(mine != null, "a drone linked to the deck's chest is not on the deck's grid: " + answer);
                helper.assertTrue(mine.loaded() && mine.owner().equals(Optional.of(player.getGameProfile().getName())),
                        "the drone on the grid is not loaded or not its owner's: " + mine);
                helper.assertTrue(mine.links().equals(List.of(new GridDronesPayload.Link("source", world, false), new GridDronesPayload.Link("destination", chest, true))),
                        "the drone's links are not its source out and its destination in: " + mine.links());
                helper.assertTrue(listed(answer, out).isEmpty(), "a drone linked elsewhere is on the deck's grid");
                GridDronesPayload.Drone theirs = listed(answer, guests).orElse(null);
                helper.assertTrue(theirs != null && theirs.owner().equals(Optional.of(guest.getGameProfile().getName())),
                        "a LAN guest's drone linked to the deck is not on its grid under the guest: " + theirs);
                UUID shellId = shell.getUUID();
                helper.assertTrue(answer.drones().stream().noneMatch(found -> found.id().equals(shellId)), "a shell on the deck is listed as a drone");
                helper.assertTrue(answer.drones().size() == 2, "the deck lists " + answer.drones().size() + " drones, not 2: " + answer);

                List<String> lines = GridReadout.lines(player);
                String id = in.getUUID().toString().substring(0, 8);
                String outId = out.getUUID().toString().substring(0, 8);
                helper.assertTrue(lines.stream().anyMatch(line -> line.startsWith("  in: drone " + id) && line.contains("by destination")),
                        "debug grid does not name the drone in by its destination: " + lines);
                helper.assertTrue(lines.stream().anyMatch(line -> line.startsWith("  out: drone " + outId)), "debug grid does not name the drone out: " + lines);
            } finally {
                if (shell != null && !shell.isRemoved()) {
                    shell.discard();
                }
                TestPlayers.remove(guest);
            }
        });
    }

    /**
     * A drone that is not loaded, its row still in the index, is listed as not loaded at its last place, with no distance or signal, and
     * the read loads no chunk: not the far chunk its mine point names.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void anUnloadedDroneIsListedAsNotLoadedAtItsLastPlaceAndLoadsNothing(GameTestHelper helper) {
        BlockPos pos = new BlockPos(912_000, 230, 3_000);
        onTheDeck(helper, pos, (space, grid, player, chest, made) -> {
            BlockPos far = pos.offset(640, 0, 640);
            ChunkPos farChunk = new ChunkPos(far);
            helper.assertTrue(!space.hasChunk(farChunk.x, farChunk.z), "the far chunk is loaded before the read");
            HelperDrone drone = HelperDrone.spawn(space, Vec3.atCenterOf(pos.offset(0, 6, 6)),
                    new HelperLinks(Optional.empty(), Optional.of(chest), Optional.of(far)), player.getUUID());
            made.add(drone);
            // A plain discard keeps the drone's row (helper/CLAUDE.md), as a drone in a chunk not loaded has one.
            drone.discard();
            DroneIndex.Row row = DroneIndex.of(space.getServer()).row(drone.getUUID()).orElse(null);
            helper.assertTrue(row != null, "the discarded drone has no row");
            GridDronesPayload.Drone listed = listed(GridDrones.payload(player), drone).orElse(null);
            helper.assertTrue(listed != null, "a drone not loaded, linked to the deck's chest, is not on the deck's grid");
            helper.assertTrue(!listed.loaded() && listed.status().equals(GridDronesPayload.NOT_LOADED) && listed.distance() < 0 && listed.signal() < 0,
                    "the drone not loaded is listed as loaded: " + listed);
            helper.assertTrue(listed.place().pos().equals(BlockPos.containing(row.place())) && listed.place().dimension().equals(row.dimension()),
                    "the drone not loaded is at " + listed.place() + ", not its last place " + row.place());
            helper.assertTrue(!space.hasChunk(farChunk.x, farChunk.z), "reading the drones loaded the far chunk its mine point names");
        });
    }

    /** A small deck with a chest on its top, assembled as a ship, and the chest's place in the ship's plot. */
    private static HeldDecks.Deck deckWithChest(ServerLevel space, BlockPos pos) {
        return HeldDecks.build(space, pos, 2, new org.joml.Quaterniond(), (level, top) -> {
            level.setBlock(top, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
            level.setBlock(top, net.minecraft.world.level.block.Blocks.CHEST.defaultBlockState(), 3);
        });
    }

    private static BlockPos chestOn(HeldDecks.Deck deck) {
        return BlockPos.containing(deck.local(0.0, 0.5, 0.0));
    }

    /**
     * A loaded drone linked to a chest on a ship that is gone is not listed on the new ship that took the gone one's plot, though its link
     * names a chest of the new ship's plot (review M2, {@code Ships.sameShipAt}); a drone linked to the new ship's chest is. A batch of its
     * own, for the plot.
     */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "grid_drones_reused_plot")
    public static void aDroneLinkedToAGoneShipIsNotOnTheShipThatTookItsPlot(GameTestHelper helper) {
        BlockPos pos = new BlockPos(918_000, 230, 3_000);
        BlockPos second = pos.north(14);
        ServerLevel space = space(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 4, () -> {
            HeldDecks.Deck first = deckWithChest(space, pos);
            BlockPos onShip = chestOn(first);
            BlockPos world = pos.east(7);
            HelperDrone old = HelperDrone.spawn(space, Vec3.atCenterOf(world.above(2)), HelperLinks.EMPTY, null);
            old.assign(new HelperLinks(Optional.of(onShip), Optional.of(world)));
            helper.assertTrue(old.linkShip(onShip).isPresent(), "the link's ship was not kept when the link was made");
            first.remove(space);
            HeldDecks.Deck next = deckWithChest(space, second);
            HelperDrone fresh = null;
            try {
                if (!chestOn(next).equals(onShip)) {
                    helper.fail("the second deck did not take the first one's plot, so this checks nothing: " + chestOn(next) + " for " + onShip);
                }
                fresh = HelperDrone.spawn(space, Vec3.atCenterOf(world.above(4)), HelperLinks.EMPTY, null);
                fresh.assign(new HelperLinks(Optional.of(chestOn(next)), Optional.of(world)));
                List<UUID> listed = GridDrones.of(new Grids.GridRef(space, next.ship())).drones().stream().map(found -> found.row().drone()).toList();
                helper.assertTrue(listed.contains(fresh.getUUID()), "a drone linked to the new ship's chest is not on its grid: " + listed);
                helper.assertTrue(!listed.contains(old.getUUID()), "a drone linked to the gone ship is on the grid of the ship that took its plot");
            } finally {
                for (HelperDrone drone : java.util.Arrays.asList(old, fresh)) {
                    if (drone != null) {
                        DroneIndex.forget(space.getServer(), drone.getUUID(), drone.linkEpoch());
                        drone.discard();
                    }
                }
                next.remove(space);
            }
            helper.succeed();
        });
    }
}
