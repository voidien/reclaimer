package com.voidreclaimer.gametest.ships;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.compat.cc.HelmPeripheral;
import com.voidreclaimer.body.HudLinks;
import com.voidreclaimer.gametest.HeldDecks;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.network.ShipBalancePayload;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.registry.ModItems;
import com.voidreclaimer.ship.ChemicalThrusterBlock;
import com.voidreclaimer.ship.HelmBlockEntity;
import com.voidreclaimer.ship.PropulsionThrusters;
import com.voidreclaimer.ship.Ships;
import com.voidreclaimer.ship.balance.BalanceSync;
import com.voidreclaimer.ship.balance.BlockMass;
import com.voidreclaimer.ship.balance.ShipBalance;
import com.voidreclaimer.ship.balance.ShipBalances;
import com.voidreclaimer.ship.motion.ShipHistory;
import com.voidreclaimer.space.ModDimensions;
import dev.propulsionteam.propulsionsimulated.content.thruster.AbstractThrusterBlockEntity;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Quaterniond;
import org.joml.Vector3dc;

/**
 * The Mk II's balance view on the server ({@code ship/balance}, docs/design/ui.md, "The balance view"): a real ship's mass, centre of
 * mass and thruster lines as {@link ShipBalances} reads them, and who {@link BalanceSync} sends them to.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ShipBalanceGameTests {
    private static final BlockPos EDGE = new BlockPos(108_400, 230, 6_100);
    private static final BlockPos MIDDLE = new BlockPos(108_400, 230, 6_400);
    private static final BlockPos OVER = new BlockPos(108_800, 230, 6_100);
    private static final BlockPos PROPULSION = new BlockPos(108_800, 230, 6_400);
    private static final BlockPos HELM = new BlockPos(109_200, 230, 6_100);
    private static final BlockPos WEIGH = new BlockPos(109_200, 230, 6_400);

    private ShipBalanceGameTests() {}

    /**
     * Two decks, each with one Chemical Thruster: on the first it stands at the deck's edge pushing along the deck, so its line passes
     * well beside the centre of mass, and reads off centre; on the second it stands in the middle pushing up through the centre, and
     * doesn't. The mass is Sable's, the world's centre the ship layer's, and the centre in the ship's blocks sits where the decks put it.
     */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "ship_balance")
    public static void anOffCentreThrusterReadsOffCentreAndACentredOneDoesNot(GameTestHelper helper) {
        BlockPos edgePos = EDGE;
        BlockPos middlePos = MIDDLE;
        ServerLevel space = helper.getLevel().getServer().getLevel(ModDimensions.DEEP_SPACE);
        TestAreas.inEntityTickingArea(helper, space, edgePos, 1, () -> TestAreas.inEntityTickingArea(helper, space, middlePos, 1, () -> {
            // Facing north, a thruster pushes south (+z); facing down, it pushes up.
            HeldDecks.Deck edge = HeldDecks.build(space, edgePos, 2, new Quaterniond(),
                    (level, top) -> level.setBlock(top.east(2), thruster(Direction.NORTH), 3));
            HeldDecks.Deck middle = HeldDecks.build(space, middlePos, 2, new Quaterniond(),
                    (level, top) -> level.setBlock(top, thruster(Direction.DOWN), 3));
            helper.runAfterDelay(20, () -> {
                ShipBalance off = ShipBalances.read(space, edge.ship());
                ShipBalance on = ShipBalances.read(space, middle.ship());
                helper.assertTrue(off != null && on != null, "no balance read: Sable has no mass for a deck");
                String facts = facts(off) + " | " + facts(on);
                VoidReclaimer.LOGGER.info("SHIPBALANCE {}", facts);
                checkCommon(helper, space, edge, off, facts);
                checkCommon(helper, space, middle, on, facts);

                ShipBalance.Thruster beside = off.thrusters().get(0);
                helper.assertTrue(beside.push().distanceTo(new Vec3(0, 0, 1)) < 1.0e-9, "the edge thruster does not push along +z: " + facts);
                // By hand: the line runs along z through the thruster's middle, so the miss is the gap in x and y.
                Vec3 at = Vec3.atCenterOf(beside.pos());
                double byHand = Math.hypot(at.x - off.centreLocal().x, at.y - off.centreLocal().y);
                helper.assertTrue(Math.abs(beside.miss() - byHand) < 1.0e-6, "the edge thruster's miss is wrong: " + facts);
                helper.assertTrue(beside.offCentre() && off.anyOffCentre(), "the edge thruster does not read off centre: " + facts);
                // Its weight pulls the centre toward it along +x, but not as far as the thruster itself.
                helper.assertTrue(off.centreLocal().x > edge.top().x + 1.0e-3 && off.centreLocal().x < edge.top().x + 2.0,
                        "the edge deck's centre is not drawn toward its thruster: " + facts);

                ShipBalance.Thruster through = on.thrusters().get(0);
                helper.assertTrue(through.push().distanceTo(new Vec3(0, 1, 0)) < 1.0e-9, "the middle thruster does not push up: " + facts);
                helper.assertTrue(through.miss() < 0.05 && !through.offCentre() && !on.anyOffCentre(), "the middle thruster reads off centre: " + facts);
                // A symmetric deck: its centre lies on the middle column, between the deck's middle and the thruster's.
                Vec3 centre = on.centreLocal();
                helper.assertTrue(Math.abs(centre.x - middle.top().x) < 1.0e-3 && Math.abs(centre.z - middle.top().z) < 1.0e-3
                        && centre.y > middle.top().y - 0.5 && centre.y < middle.top().y + 0.5, "the middle deck's centre is not on its middle column: " + facts);
                helper.assertTrue(on.mass() < off.mass() + 1.0e-6 && on.mass() > off.mass() - 1.0e-6, "two decks of the same blocks weigh differently: " + facts);

                edge.remove(space);
                middle.remove(space);
                helper.succeed();
            });
        }));
    }

    /**
     * Over a deck: a player with the view on and the Mk II in their core is sent the deck's balance; one with the Mk II and the view off,
     * and one with the view on and no Mk II, are sent nothing; a fourth with both, far above the deck looking away, is sent "no ship". The
     * view turned off, the first is sent nothing more.
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "ship_balance")
    public static void onlyAPlayerWithTheViewOnAndAMk2IsSentTheBalance(GameTestHelper helper) {
        BlockPos pos = OVER;
        ServerLevel space = helper.getLevel().getServer().getLevel(ModDimensions.DEEP_SPACE);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 2, new Quaterniond(), (level, top) -> level.setBlock(top, thruster(Direction.DOWN), 3));
            UUID id = deck.ship().getUniqueId();
            ServerPlayer viewer = over(helper, deck, 1.0, 1.0, 90f, true);
            ServerPlayer viewOff = over(helper, deck, -1.0, 1.0, 90f, true);
            ServerPlayer noMk2 = over(helper, deck, 1.0, -1.0, 90f, false);
            ServerPlayer lookingAway = over(helper, deck, 0.0, 0.0, -90f, true);
            lookingAway.teleportTo(space, pos.getX() + 0.5, pos.getY() + 12.0, pos.getZ() + 0.5, 0f, -90f);
            List<ServerPlayer> players = List.of(viewer, viewOff, noMk2, lookingAway);
            TestPlayers.Recorder toViewer = TestPlayers.record(viewer, ShipBalancePayload.TYPE);
            TestPlayers.Recorder toViewOff = TestPlayers.record(viewOff, ShipBalancePayload.TYPE);
            TestPlayers.Recorder toNoMk2 = TestPlayers.record(noMk2, ShipBalancePayload.TYPE);
            TestPlayers.Recorder toAway = TestPlayers.record(lookingAway, ShipBalancePayload.TYPE);
            BalanceSync.view(viewer, true);
            BalanceSync.view(noMk2, true);
            BalanceSync.view(lookingAway, true);
            helper.startSequence()
                    .thenIdle(20)
                    .thenWaitUntil(toViewer.untilLastSent(helper, ShipBalancePayload.class, 60, "the deck's balance",
                            sent -> sent.balance().map(balance -> balance.ship().equals(id) && balance.thrusters().size() == 1).orElse(false)))
                    .thenWaitUntil(toAway.untilLastSent(helper, ShipBalancePayload.class, 60, "no ship", sent -> sent.balance().isEmpty()))
                    .thenIdle(3 * BalanceSync.EVERY_TICKS)
                    .thenExecute(() -> {
                        String sends = String.format(Locale.ROOT, "sent to the viewer %d, view off %d, no Mk II %d, looking away %d", toViewer.count(ShipBalancePayload.class),
                                toViewOff.count(ShipBalancePayload.class), toNoMk2.count(ShipBalancePayload.class), toAway.count(ShipBalancePayload.class));
                        helper.assertTrue(toViewOff.count(ShipBalancePayload.class) == 0, "a player with the view off was sent a balance: " + sends);
                        helper.assertTrue(toNoMk2.count(ShipBalancePayload.class) == 0, "a player with no Mk II was sent a balance: " + sends);
                        helper.assertTrue(toViewer.count(ShipBalancePayload.class) >= 3, "the viewer is not sent the balance a few times a second: " + sends);
                        BalanceSync.view(viewer, false);
                        toViewer.clear();
                    })
                    .thenIdle(3 * BalanceSync.EVERY_TICKS)
                    .thenExecute(() -> {
                        helper.assertTrue(toViewer.count(ShipBalancePayload.class) == 0, "the viewer was sent a balance after turning the view off: "
                                + toViewer.count(ShipBalancePayload.class));
                        players.forEach(player -> {
                            BalanceSync.view(player, false);
                            TestPlayers.remove(player);
                        });
                        deck.remove(space);
                    })
                    .thenSucceed();
        });
    }

    /**
     * Create Propulsion's thrusters in the balance, set on a deck's plot as a player builds on a ship: a single Creative Thruster facing
     * north and a 2-cube of them facing up, which Propulsion makes one multiblock with its controller at the cube's lowest corner. Both
     * are listed once, pushing the way Propulsion pushes them; the cube's line runs through the cube's middle, not its corner block's.
     * The read changes nothing: each stays in {@code NORMAL} mode with its input, no Helm's stamp and no full force learned.
     * The Helm steers by the same points ({@link HelmBlockEntity#modelOf}).
     */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "ship_balance")
    public static void propulsionThrustersAreReadFromTheirCubesMiddleAndLeftAsTheyWere(GameTestHelper helper) {
        ServerLevel space = helper.getLevel().getServer().getLevel(ModDimensions.DEEP_SPACE);
        TestAreas.inEntityTickingArea(helper, space, PROPULSION, 1, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, PROPULSION, 2, new Quaterniond(), (level, top) -> {});
            BlockPos base = BlockPos.containing(deck.top());
            BlockPos single = base.offset(-2, 0, -2);
            helper.runAfterDelay(5, () -> {
                space.setBlock(single, creative(Direction.NORTH), 3);
                for (BlockPos part : BlockPos.betweenClosed(base, base.offset(1, 1, 1))) {
                    space.setBlock(part, creative(Direction.UP), 3);
                }
                helper.runAfterDelay(20, () -> {
                    if (!(space.getBlockEntity(base) instanceof AbstractThrusterBlockEntity cube) || !cube.isController() || cube.width != 2
                            || !(space.getBlockEntity(single) instanceof AbstractThrusterBlockEntity lone)) {
                        helper.fail("the test's thrusters did not form: " + space.getBlockEntity(base) + " at " + base.toShortString()
                                + (space.getBlockEntity(base) instanceof AbstractThrusterBlockEntity t ? ", width " + t.width + ", controller " + t.isController() : ""));
                        return;
                    }
                    String before = state(space, cube) + "; " + state(space, lone);
                    ShipBalance balance = ShipBalances.read(space, deck.ship());
                    String after = state(space, cube) + "; " + state(space, lone);
                    String facts = facts(balance) + " | before " + before + ", after " + after;
                    VoidReclaimer.LOGGER.info("SHIPBALANCE propulsion {}", facts);
                    helper.assertTrue(balance != null && balance.thrusters().size() == 2, "not two thrusters listed: " + facts);
                    ShipBalance.Thruster ofCube = balance.thrusters().stream().filter(t -> t.pos().equals(base)).findFirst().orElse(null);
                    ShipBalance.Thruster ofLone = balance.thrusters().stream().filter(t -> t.pos().equals(single)).findFirst().orElse(null);
                    helper.assertTrue(ofCube != null && ofLone != null, "the cube's controller or the single thruster is not listed: " + facts);
                    helper.assertTrue(ofCube.push().distanceTo(unit(cube.getThrustDirectionLocal())) < 1.0e-9
                            && ofLone.push().distanceTo(unit(lone.getThrustDirectionLocal())) < 1.0e-9, "a push is not the way Propulsion pushes: " + facts);
                    helper.assertTrue(Math.abs(ofCube.push().y) > 0.99 && Math.abs(ofLone.push().z) > 0.99, "the pushes are not along the facings' axes: " + facts);
                    Vec3 middle = Vec3.atLowerCornerOf(base).add(1.0, 1.0, 1.0);
                    helper.assertTrue(ofCube.at().distanceTo(middle) < 1.0e-9 && ofLone.at().distanceTo(Vec3.atCenterOf(single)) < 1.0e-9,
                            "a line does not start at its thruster's middle (the cube's " + middle + "): " + facts);
                    helper.assertTrue(Math.abs(ofCube.miss() - ShipBalance.miss(balance.centreLocal(), middle, ofCube.push())) < 1.0e-9,
                            "the cube's miss is not measured from its middle: " + facts);
                    helper.assertTrue(before.equals(after) && after.contains("mode NORMAL") && !after.contains("stamped") && !after.contains("learning"),
                            "the read changed a thruster: " + facts);
                    // The Helm steers by the same points: its lever arms run from the cube's middle too (it was the corner block's).
                    Vector3dc cubeAt = HelmBlockEntity.modelOf(PropulsionThrusters.asFlown(cube)).at();
                    Vector3dc loneAt = HelmBlockEntity.modelOf(PropulsionThrusters.asFlown(lone)).at();
                    helper.assertTrue(new Vec3(cubeAt.x(), cubeAt.y(), cubeAt.z()).distanceTo(middle) < 1.0e-9
                                    && new Vec3(loneAt.x(), loneAt.y(), loneAt.z()).distanceTo(Vec3.atCenterOf(single)) < 1.0e-9,
                            "the Helm counts a thruster's push from " + cubeAt + " and " + loneAt + ", not its cube's middle " + middle + ": " + facts);
                    deck.remove(space);
                    helper.succeed();
                });
            });
        });
    }

    /**
     * A Helm's computer reads its ship's balance ({@link HelmPeripheral#getBalance}, {@code balance-cc}): a deck with the Helm in the middle,
     * two thrusters pushing south from 2 blocks east and west and two pushing up from 2 blocks north and south. Each thruster misses the
     * centre on its own (off centre, amber); the up pair's combined line runs through the centre (not red), and the south pair's, on top
     * of the deck, passes over it (red). The table is the read's, field by field. A Helm on no ship reads nil.
     */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "ship_balance")
    public static void aHelmsComputerReadsItsShipsBalanceAndItsRedLines(GameTestHelper helper) {
        BlockPos pos = HELM;
        ServerLevel space = helper.getLevel().getServer().getLevel(ModDimensions.DEEP_SPACE);
        TestAreas.inEntityTickingArea(helper, space, pos, 1, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 2, new Quaterniond(), (level, top) -> {
                level.setBlock(top, ModBlocks.HELM.get().defaultBlockState(), 3);
                level.setBlock(top.east(2), thruster(Direction.NORTH), 3);
                level.setBlock(top.west(2), thruster(Direction.NORTH), 3);
                level.setBlock(top.north(2), thruster(Direction.DOWN), 3);
                level.setBlock(top.south(2), thruster(Direction.DOWN), 3);
            });
            BlockPos alone = pos.above(8);
            space.setBlock(alone, ModBlocks.HELM.get().defaultBlockState(), 3);
            helper.runAfterDelay(20, () -> {
                HelmPeripheral lua = new HelmPeripheral();
                Map<String, Object> none = lua.getBalance((HelmBlockEntity) space.getBlockEntity(alone));
                space.removeBlock(alone, false);
                BlockPos helmPos = BlockPos.containing(deck.top().add(0, 0.5, 0));
                if (!(space.getBlockEntity(helmPos) instanceof HelmBlockEntity helm)) {
                    deck.remove(space);
                    helper.fail("no Helm aboard the deck at " + helmPos.toShortString());
                    return;
                }
                Map<String, Object> table = lua.getBalance(helm);
                ShipBalance read = ShipBalances.read(space, deck.ship());
                String facts = facts(read) + " | table " + table;
                VoidReclaimer.LOGGER.info("SHIPBALANCE helm {}", facts);
                helper.assertTrue(none == null, "a Helm on no ship read a balance: " + none);
                helper.assertTrue(table != null && read != null, "no balance read for the deck: " + facts);
                helper.assertTrue(deck.ship().getUniqueId().toString().equals(table.get("ship")) && table.get("mass") instanceof Double mass
                        && mass == read.mass() && mass > 0.0, "the ship or mass is not the read's: " + facts);
                helper.assertTrue(point(table.get("centre"), read.centreLocal()) && point(table.get("centreWorld"), read.centreWorld()),
                        "the centres are not the read's: " + facts);
                List<?> thrusters = (List<?>) table.get("thrusters");
                helper.assertTrue(thrusters.size() == 4, "not four thrusters listed: " + facts);
                for (int i = 0; i < thrusters.size(); i++) {
                    Map<?, ?> row = (Map<?, ?>) thrusters.get(i);
                    ShipBalance.Thruster thruster = read.thrusters().get(i);
                    BlockPos block = thruster.pos();
                    helper.assertTrue(Map.of("x", block.getX(), "y", block.getY(), "z", block.getZ()).equals(row.get("pos"))
                                    && space.getBlockState(block).is(ModBlocks.CHEMICAL_THRUSTER.get()) && point(row.get("at"), thruster.at())
                                    && point(row.get("push"), thruster.push()) && Double.valueOf(thruster.miss()).equals(row.get("miss")),
                            "thruster " + (i + 1) + " is not the read's thruster on its block: " + facts);
                    helper.assertTrue(Boolean.TRUE.equals(row.get("offCentre")) && thruster.miss() > 1.5,
                            "thruster " + (i + 1) + ", 2 blocks out, does not read off centre: " + facts);
                }
                Map<String, Map<?, ?>> ways = new java.util.HashMap<>();
                for (Object row : (List<?>) table.get("combined")) {
                    ways.put((String) ((Map<?, ?>) row).get("way"), (Map<?, ?>) row);
                }
                helper.assertTrue(ways.keySet().equals(java.util.Set.of("up", "south")), "the combined ways are not up and south: " + facts);
                Map<?, ?> up = ways.get("up");
                Map<?, ?> south = ways.get("south");
                helper.assertTrue(up.get("miss") instanceof Double upMiss && upMiss < 0.05 && Boolean.FALSE.equals(up.get("offCentre")),
                        "the balanced up pair's combined line is red or misses: " + facts);
                // By hand: the south pair's line runs along z through the deck's middle column at the thrusters' height.
                Vec3 at = Vec3.atCenterOf(read.thrusters().get(0).pos());
                double byHand = Math.hypot(deck.top().x - read.centreLocal().x, at.y - read.centreLocal().y);
                helper.assertTrue(south.get("miss") instanceof Double southMiss && Math.abs(southMiss - byHand) < 1.0e-6 && byHand > ShipBalance.OFF_CENTRE
                        && Boolean.TRUE.equals(south.get("offCentre")), "the south pair's line over the centre is not red (" + byHand + " by hand): " + facts);
                deck.remove(space);
                helper.succeed();
            });
        });
    }

    private static boolean point(Object table, Vec3 expected) {
        return table instanceof Map<?, ?> at && at.get("x") instanceof Double x && at.get("y") instanceof Double y && at.get("z") instanceof Double z
                && new Vec3(x, y, z).distanceTo(expected) < 1.0e-9;
    }

    /**
     * The advanced tooltip's mass ({@link BlockMass#of}, the {@code mass-tooltip} line) is the mass Sable's tracker gives a ship of that
     * one block: stone, an iron block and a light alloy hull slab (half its block), each made a ship on its own.
     */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "ship_balance")
    public static void aBlocksTooltipMassIsWhatSableWeighsItsShipAt(GameTestHelper helper) {
        ServerLevel space = helper.getLevel().getServer().getLevel(ModDimensions.DEEP_SPACE);
        List<net.minecraft.world.level.block.state.BlockState> states = List.of(net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(),
                net.minecraft.world.level.block.Blocks.IRON_BLOCK.defaultBlockState(),
                ModBlocks.HULL.get(com.voidreclaimer.hull.HullGrade.LIGHT_ALLOY.name()).slab().get().defaultBlockState());
        TestAreas.inEntityTickingArea(helper, space, WEIGH, 3, () -> {
            List<dev.ryanhcode.sable.sublevel.ServerSubLevel> ships = new java.util.ArrayList<>();
            for (int i = 0; i < states.size(); i++) {
                BlockPos at = WEIGH.offset(i * 8 - 8, 0, 0);
                space.setBlock(at, states.get(i), 2);
                var gathered = dev.ryanhcode.sable.api.SubLevelAssemblyHelper.gatherConnectedBlocks(at, space, 10, null);
                ships.add(dev.ryanhcode.sable.api.SubLevelAssemblyHelper.assembleBlocks(space, at, gathered.blocks(), gathered.boundingBox()));
            }
            helper.runAfterDelay(5, () -> {
                StringBuilder seen = new StringBuilder();
                boolean same = true;
                for (int i = 0; i < states.size(); i++) {
                    double tooltip = BlockMass.of(states.get(i));
                    double sable = ships.get(i) == null ? Double.NaN : ships.get(i).getMassTracker().getMass();
                    seen.append(states.get(i)).append(": tooltip ").append(tooltip).append(", Sable's ship ").append(sable).append("; ");
                    same &= Math.abs(tooltip - sable) < 1.0e-6;
                }
                double stone = BlockMass.of(states.get(0));
                double slab = BlockMass.of(states.get(2));
                ships.stream().filter(java.util.Objects::nonNull).forEach(ship ->
                        dev.ryanhcode.sable.api.sublevel.SubLevelContainer.getContainer(space).removeSubLevel(ship, dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason.REMOVED));
                VoidReclaimer.LOGGER.info("MASSTIP: {}", seen);
                helper.assertTrue(same, "the tooltip's mass is not Sable's: " + seen);
                helper.assertTrue(stone > 0.0 && Math.abs(slab - stone) > 1.0e-6, "the blocks should weigh apart: " + seen);
                helper.succeed();
            });
        });
    }

    /** Nobody's view stays on into another batch, and no deck stays loaded, even after a failure. */
    @AfterBatch(batch = "ship_balance")
    public static void afterBalance(ServerLevel level) {
        level.getServer().getPlayerList().getPlayers().forEach(player -> BalanceSync.view(player, false));
        ServerLevel space = level.getServer().getLevel(ModDimensions.DEEP_SPACE);
        for (BlockPos pos : List.of(EDGE, MIDDLE, OVER, PROPULSION, HELM, WEIGH)) {
            HeldDecks.removeShipsNear(space, pos, 12.0);
        }
    }

    private static net.minecraft.world.level.block.state.BlockState thruster(Direction facing) {
        return ModBlocks.CHEMICAL_THRUSTER.get().defaultBlockState().setValue(ChemicalThrusterBlock.FACING, facing);
    }

    private static net.minecraft.world.level.block.state.BlockState creative(Direction facing) {
        return net.minecraft.core.registries.BuiltInRegistries.BLOCK.get(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("createpropulsion", "creative_thruster"))
                .defaultBlockState().setValue(net.minecraft.world.level.block.DirectionalBlock.FACING, facing);
    }

    private static Vec3 unit(org.joml.Vector3d way) {
        return new Vec3(way.x, way.y, way.z).normalize();
    }

    /** A Propulsion thruster's mode, input, Helm stamp and whether a full force is being learned, as Propulsion saves the first two. */
    private static String state(ServerLevel space, AbstractThrusterBlockEntity thruster) {
        var saved = thruster.saveWithoutMetadata(space.registryAccess());
        long flown = ((PropulsionThrusters.Stamped) thruster).void_reclaimer$flownAt();
        return String.format(Locale.ROOT, "mode %s input %.3f%s%s", AbstractThrusterBlockEntity.ControlMode.values()[saved.getInt("ControlMode")],
                saved.getFloat("DigitalInput"), flown == PropulsionThrusters.NOT_TAKEN ? "" : " stamped " + flown,
                PropulsionThrusters.learning(thruster) ? " learning" : "");
    }

    /** A survival player half a block over {@code deck} at ({@code x}, {@code z}) from its middle, pitched {@code pitch}, with a Mk II if asked. */
    private static ServerPlayer over(GameTestHelper helper, HeldDecks.Deck deck, double x, double z, float pitch, boolean mk2) {
        Vec3 at = deck.world(deck.local(x, 0.5, z));
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, at.x, at.y, at.z);
        player.setXRot(pitch);
        if (mk2) {
            helper.assertTrue(HudLinks.fit(player, new ItemStack(ModItems.HUD_LINK_MK2.get())) == HudLinks.Fit.OK, "the test player's core took no Mk II");
        }
        return player;
    }

    /** What every balance read must hold: Sable's mass, the ship layer's world centre, and one thruster, at the thruster block aboard. */
    private static void checkCommon(GameTestHelper helper, ServerLevel space, HeldDecks.Deck deck, ShipBalance balance, String facts) {
        var tracker = deck.ship().getMassTracker();
        helper.assertTrue(balance.ship().equals(deck.ship().getUniqueId()), "the balance names another ship: " + facts);
        helper.assertTrue(balance.mass() > 0.0 && balance.mass() == tracker.getMass(), "the mass is not Sable's: " + facts);
        helper.assertTrue(balance.centreWorld().distanceTo(ShipHistory.centreOfMass(deck.ship())) < 1.0e-6, "the world's centre is not the ship layer's: " + facts);
        helper.assertTrue(balance.centreWorld().distanceTo(deck.world(balance.centreLocal())) < 1.0e-6, "the two centres are not one point: " + facts);
        helper.assertTrue(balance.thrusters().size() == 1, "not one thruster read: " + facts);
        BlockPos pos = balance.thrusters().get(0).pos();
        helper.assertTrue(Ships.shipAt(space, pos) == deck.ship() && space.getBlockState(pos).is(ModBlocks.CHEMICAL_THRUSTER.get()),
                "the thruster's place is not its block in the ship's own coordinates: " + facts);
    }

    private static String facts(ShipBalance balance) {
        if (balance == null) {
            return "none";
        }
        StringBuilder out = new StringBuilder(String.format(Locale.ROOT, "mass %.2f, centre %s (world %s)", balance.mass(), balance.centreLocal(),
                balance.centreWorld()));
        for (ShipBalance.Thruster thruster : balance.thrusters()) {
            out.append(String.format(Locale.ROOT, "; thruster at %s from %s pushing %s, miss %.3f%s", thruster.pos().toShortString(), thruster.at(), thruster.push(), thruster.miss(),
                    thruster.offCentre() ? " (off centre)" : ""));
        }
        return out.toString();
    }
}
