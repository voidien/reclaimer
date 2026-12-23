package com.voidreclaimer.gametest.ships;

import static com.voidreclaimer.gametest.ships.AeronauticsGameTests.clearArea;
import static com.voidreclaimer.gametest.ships.AeronauticsGameTests.command;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.body.BuiltinBodies;
import com.voidreclaimer.earth.AtmosphericPortals;
import com.voidreclaimer.earth.PortalTravel;
import com.voidreclaimer.earth.RuinedEarth;
import com.voidreclaimer.earth.SettleHold;
import com.voidreclaimer.earth.ShipPortalTravel;
import com.voidreclaimer.flight.GForceMeter;
import com.voidreclaimer.gametest.HeldDecks;
import com.voidreclaimer.gametest.RestartTests;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.gametest.WarmRuns;
import com.voidreclaimer.helper.ChargingPads;
import com.voidreclaimer.helper.HelperDrone;
import com.voidreclaimer.helper.HelperLinks;
import com.voidreclaimer.helper.HelperStatus;
import com.voidreclaimer.link.BodyHost;
import com.voidreclaimer.link.BodyUplink;
import com.voidreclaimer.link.Crossings;
import com.voidreclaimer.link.HostRole;
import com.voidreclaimer.link.LinkState;
import com.voidreclaimer.link.Links;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.registry.ModItems;
import com.voidreclaimer.space.ModDimensions;
import com.voidreclaimer.space.hold.Holds;
import com.voidreclaimer.station.StationAssembly;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.companion.math.Pose3dc;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Quaterniond;
import org.joml.Vector3d;

/**
 * Parked bodies and Helper Drones aboard a ship that goes through the Atmospheric Portal go with it ({@code earth/PortalRiders}). Each test
 * has a batch of its own: every ship lands before the one gate on Earth. The frame stands across Z, so the hull is laid a quarter turn round.
 */
@GameTestHolder(AeronauticsGameTests.NAMESPACE)
@PrefixGameTestTemplate(false)
public final class PortalRiderGameTests {
    private PortalRiderGameTests() {}

    /**
     * A deck five long (along X) and three wide a block short of the pane, about to go west through it: an emerald and a lapis block in its middle
     * row mark where a rider stands, and at its corners stand a chest of eight diamonds, one of eight iron ingots and an empty barrel.
     */
    private record Rig(MinecraftServer server, ServerLevel space, ServerLevel earth, BlockPos origin, BlockPos built, String name, ServerSubLevel ship) {
        BlockPos chest() {
            return blockWith(space, ship, Items.DIAMOND);
        }

        BlockPos irons() {
            return blockWith(space, ship, Items.IRON_INGOT);
        }

        BlockPos barrel() {
            return ShipPortalGameTests.blockOf(space, ship, Blocks.BARREL);
        }

        /** Where one stands on the deck's {@code marker} block, in the world. */
        Vec3 on(Block marker) {
            return stood(space, ship, marker);
        }

        BodyHost shell(Block marker, UUID owner) {
            return BodyHost.spawn(space, on(marker), HostRole.SHELL, Bodies.preset(BuiltinBodies.DRONE), owner);
        }

        void push() {
            RigidBodyHandle.of(ship).addLinearAndAngularVelocity(new Vector3d(-4, 0, 0), new Vector3d());
        }

        ServerSubLevel arrived(ServerLevel level) {
            return StationGameTests.shipNamed(level, name);
        }

        /** Takes away the ships, the frame, and every drone, shell and item near either end. */
        void clean() {
            open = null;
            for (ServerLevel level : List.of(space, earth)) {
                ServerSubLevel left = arrived(level);
                if (left != null) {
                    SubLevelContainer.getContainer(level).removeSubLevel(left, SubLevelRemovalReason.REMOVED);
                }
                AABB near = new AABB(level == space ? origin : gate()).inflate(60);
                level.getEntities((Entity) null, near, e -> e instanceof HelperDrone || e instanceof BodyHost || e instanceof ItemEntity).forEach(Entity::discard);
            }
            ShipPortalGameTests.takeDownFrame(server, space, origin, Direction.SOUTH);
        }

        BlockPos gate() {
            return earth.getData(ModAttachments.PORTAL_LINKS).gate().map(gate -> BlockPos.containing(gate.rect().centerBottom()))
                    .orElse(new BlockPos(0, 80, PortalTravel.GATE_Z));
        }
    }

    /** The rig of the test that runs now, until it is cleaned: a failed one's ship would stand before the gate and stop the next test's. */
    @javax.annotation.Nullable
    private static Rig open;

    static {
        WarmRuns.onBegin(() -> open = null);
    }

    private static void cleanUp() {
        SettleHold.setExtra(0);
        if (open != null) {
            open.clean();
        }
    }

    @AfterBatch(batch = "portal_riders_both")
    public static void cleanBoth(ServerLevel level) {
        cleanUp();
    }

    @AfterBatch(batch = "portal_riders_stay")
    public static void cleanStay(ServerLevel level) {
        cleanUp();
    }

    @AfterBatch(batch = "portal_riders_loose")
    public static void cleanLoose(ServerLevel level) {
        cleanUp();
    }

    @AfterBatch(batch = "portal_riders_pane")
    public static void cleanPane(ServerLevel level) {
        cleanUp();
    }

    @AfterBatch(batch = "portal_riders_uplink")
    public static void cleanUplink(ServerLevel level) {
        cleanUp();
    }

    @AfterBatch(batch = "portal_riders_turned")
    public static void cleanTurned(ServerLevel level) {
        cleanUp();
    }

    private static Vec3 stood(ServerLevel level, ServerSubLevel ship, Block marker) {
        return ship.logicalPose().transformPosition(Vec3.atBottomCenterOf(ShipPortalGameTests.blockOf(level, ship, marker).above()));
    }

    private static BlockPos blockWith(ServerLevel level, ServerSubLevel ship, Item item) {
        return StationAssembly.blocksOf(level, ship).stream().filter(pos -> level.getBlockEntity(pos) instanceof Container box && box.countItem(item) > 0)
                .findFirst().orElseThrow();
    }

    private static int count(ServerLevel level, BlockPos pos, Item item) {
        return level.getBlockEntity(pos) instanceof Container box ? box.countItem(item) : 0;
    }

    private static void rig(GameTestHelper helper, int x, Consumer<Rig> then) {
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        ServerLevel earth = server.getLevel(RuinedEarth.DIMENSION);
        BlockPos origin = new BlockPos(x, 200, 3_000);
        BlockPos gate = new BlockPos(0, 80, PortalTravel.GATE_Z);
        ShipPortalGameTests.force(earth, gate);
        ShipPortalGameTests.force(space, origin);
        BlockPos built = origin.east(4).above(1).south(ShipPortalGameTests.WIDTH / 2);
        helper.runAfterDelay(5, () -> ShipPortalGameTests.whenLoaded(helper, earth, gate, 200, () -> whenTicking(helper, earth, List.of(gate, gate.south(8)), 200, () ->
                whenTicking(helper, space, List.of(origin, built), 200, () -> {
            clearArea(server, space, origin);
            clearArea(server, space, built);
            ShipPortalGameTests.clearLooseHull(earth);
            ShipPortalGameTests.buildFrame(space, origin, Direction.SOUTH);
            helper.assertTrue(AtmosphericPortals.tryLight(space, origin.below()), "the frame across Z did not light");
            for (BlockPos pos : BlockPos.betweenClosed(built.offset(-2, 0, -1), built.offset(2, 0, 1))) {
                space.setBlock(pos, Blocks.STONE.defaultBlockState(), 3);
            }
            space.setBlock(built.south(), Blocks.EMERALD_BLOCK.defaultBlockState(), 3);
            space.setBlock(built.north(), Blocks.LAPIS_BLOCK.defaultBlockState(), 3);
            chest(space, built.offset(2, 1, -1), Items.DIAMOND);
            chest(space, built.offset(2, 1, 1), Items.IRON_INGOT);
            space.setBlock(built.offset(-2, 1, -1), Blocks.BARREL.defaultBlockState(), 3);
            command(server, space, built, "sable assemble connected " + built.getX() + " " + built.getY() + " " + built.getZ());
            helper.runAfterDelay(2, () -> {
                AeronauticsGameTests.nameShip(server, space, built);
                String name = "vr_test_" + built.getX();
                ServerSubLevel ship = StationGameTests.shipNamed(space, name);
                helper.assertTrue(ship != null, "no ship");
                open = new Rig(server, space, earth, origin, built, name, ship);
                then.accept(open);
            });
        }))));
    }

    /** Runs {@code then} once entities tick at each of {@code spots}: before that a held shell or a drone stays where it is as its ship moves on. */
    private static void whenTicking(GameTestHelper helper, ServerLevel level, List<BlockPos> spots, int budget, Runnable then) {
        if (spots.stream().allMatch(level::isPositionEntityTicking)) {
            then.run();
        } else if (budget <= 0) {
            helper.fail("no entity ticks at " + spots + " in " + level.dimension().location());
        } else {
            helper.runAfterDelay(1, () -> whenTicking(helper, level, spots, budget - 1, then));
        }
    }

    private static void chest(ServerLevel level, BlockPos pos, Item item) {
        level.setBlock(pos, Blocks.CHEST.defaultBlockState(), 3);
        ((Container) level.getBlockEntity(pos)).setItem(0, new ItemStack(item, 8));
    }

    private static ServerPlayer owner(GameTestHelper helper, Rig rig) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, rig.origin().getX() + 30.5, rig.origin().getY(), rig.origin().getZ() + 0.5);
        player.setData(ModAttachments.LINK, LinkState.NONE);
        return player;
    }

    private static ListTag diamonds(ServerLevel level) {
        CompoundTag stack = (CompoundTag) new ItemStack(Items.DIAMOND, 3).save(level.registryAccess());
        stack.putByte("Slot", (byte) 0);
        ListTag items = new ListTag();
        items.add(stack);
        return items;
    }

    /** What is wrong with where {@code id} is after a crossing into {@code to}: it is there once, at {@code epoch}, and its owner's row says so. */
    private static String only(ServerPlayer owner, UUID id, ServerLevel from, ServerLevel to, long epoch, String what) {
        LinkState.KnownShell row = Links.state(owner).known(id).orElse(null);
        Entity here = to.getEntity(id);
        StringBuilder wrong = new StringBuilder();
        if (from.getEntity(id) != null) {
            wrong.append(what).append(" is still in ").append(from.dimension().location()).append("; ");
        }
        if (here == null) {
            wrong.append(what).append(" is not in ").append(to.dimension().location()).append("; ");
        } else if ((here instanceof HelperDrone drone ? drone.linkEpoch() : ((BodyHost) here).epoch()) != epoch) {
            wrong.append(what).append(" has not link number ").append(epoch).append("; ");
        }
        if (row == null || row.epoch() != epoch || row.at().dimension() != to.dimension() || row.wrecked() || row.gone()
                || here != null && row.at().position().distanceTo(here.position()) > 12.0) {
            wrong.append("the owner's row of ").append(what).append(" is ").append(row).append("; ");
        }
        if (Links.state(owner).outbox(id).filter(outbox -> outbox.epoch() == epoch && outbox.at().dimension() == to.dimension()).isEmpty()) {
            wrong.append("no crash-safe copy of ").append(what).append("; ");
        }
        return wrong.toString();
    }

    private static String near(Entity entity, Vec3 spot, double within, String what) {
        return entity == null || entity.position().distanceTo(spot) <= within ? "" : what + " is at " + entity.position() + ", not " + spot + "; ";
    }

    private static void move(ServerSubLevel ship, Vec3 to) {
        RigidBodyHandle.of(ship).teleport(new Vector3d(to.x, to.y, to.z), new Quaterniond(ship.logicalPose().orientation()));
    }

    /**
     * There and back. A held shell, a loose one, a drone at work between two boxes aboard and one with a link left in deep space go to
     * Earth with their ship: each on its spot, once, with what it holds. The first drone works on aboard; the other keeps its spot over the
     * deck as the ship flies on, saved and loaded on the way, and works again once the ship has brought it back.
     */
    @GameTest(template = "empty", timeoutTicks = 900, batch = "portal_riders_both")
    public static void shellsAndDronesAboardCrossWithTheShipBothWays(GameTestHelper helper) {
        rig(helper, 1_643_000, rig -> {
            ServerPlayer player = owner(helper, rig);
            ServerLevel space = rig.space(), earth = rig.earth();
            BlockPos outside = rig.origin().offset(6, 1, -5);
            space.setBlock(outside, Blocks.CHEST.defaultBlockState(), 3);
            ((Container) space.getBlockEntity(outside)).clearContent();
            BodyHost held = rig.shell(Blocks.EMERALD_BLOCK, player.getUUID());
            held.setItems(diamonds(space));
            Holds.hold(held, rig.ship(), Direction.UP, HeldDecks.PULL);
            BodyHost loose = rig.shell(Blocks.LAPIS_BLOCK, player.getUUID());
            Vec3 over = rig.on(Blocks.EMERALD_BLOCK).add(0.0, 1.3, -1.0);
            HelperDrone worker = HelperDrone.spawn(space, over, new HelperLinks(Optional.of(rig.chest()), Optional.of(rig.barrel())), player.getUUID());
            HelperDrone parted = HelperDrone.spawn(space, over.add(1.0, 0.0, 0.0), new HelperLinks(Optional.of(rig.irons()), Optional.of(outside)), player.getUUID());
            // Off the hull, and with no power, so that it does not fly aboard before the ship goes: it stays in deep space.
            HelperDrone away = HelperDrone.spawn(space, over.add(0.0, 12.0, 0.0), new HelperLinks(Optional.of(rig.chest()), Optional.of(rig.barrel())), player.getUUID());
            away.setBattery(0f);
            UUID heldId = held.getUUID(), looseId = loose.getUUID(), workerId = worker.getUUID(), partedId = parted.getUUID(), awayId = away.getUUID();
            float heldYaw = held.getYRot();
            rig.push();
            Vec3[] waits = new Vec3[1];
            Vec3[] start = new Vec3[1];
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(rig.arrived(earth) != null, "the ship has not crossed"))
                    .thenExecute(() -> {
                        String wrong = only(player, heldId, space, earth, 1, "the held shell") + only(player, looseId, space, earth, 1, "the loose shell")
                                + only(player, workerId, space, earth, 1, "the drone at work") + only(player, partedId, space, earth, 1, "the drone with a link left behind")
                                + near(earth.getEntity(heldId), stood(earth, rig.arrived(earth), Blocks.EMERALD_BLOCK), 1.0, "the held shell")
                                + near(earth.getEntity(looseId), stood(earth, rig.arrived(earth), Blocks.LAPIS_BLOCK), 1.5, "the loose shell");
                        helper.assertTrue(wrong.isEmpty(), wrong);
                    })
                    .thenIdle(6)
                    .thenExecute(() -> {
                        ServerSubLevel out = rig.arrived(earth);
                        // First: the later steps run even when a check here fails, and a null would hide that check's words.
                        waits[0] = out.logicalPose().transformPositionInverse(earth.getEntity(partedId).position());
                        BodyHost there = (BodyHost) earth.getEntity(heldId);
                        HelperDrone works = (HelperDrone) earth.getEntity(workerId);
                        String wrong = near(there, stood(earth, out, Blocks.EMERALD_BLOCK), 0.6, "the shell carried by its ship");
                        helper.assertTrue(wrong.isEmpty(), wrong);
                        helper.assertTrue(there.items().equals(diamonds(earth)), "the shell came through with " + there.items());
                        float turned = Math.abs(net.minecraft.util.Mth.wrapDegrees(there.getYRot() - heldYaw));
                        helper.assertTrue(Math.abs(turned - 90f) < 5f, "the shell did not turn with its hull: " + heldYaw + " to " + there.getYRot());
                        HelperLinks links = works.linksWithShips();
                        helper.assertTrue(links.source().map(earth::getBlockState).filter(s -> s.is(Blocks.CHEST)).isPresent()
                                && links.destination().map(earth::getBlockState).filter(s -> s.is(Blocks.BARREL)).isPresent()
                                && links.ships().values().stream().allMatch(out.getUniqueId()::equals) && links.ships().size() == 2,
                                "the drone's links are not the ship's boxes: " + links);
                    })
                    .thenWaitUntil(() -> helper.assertTrue(count(earth, ((HelperDrone) earth.getEntity(workerId)).links().destination().orElseThrow(), Items.DIAMOND) > 0,
                            "the drone does not work on aboard: " + ((HelperDrone) earth.getEntity(workerId)).mark()))
                    .thenExecute(() -> {
                        helper.assertTrue(space.getEntity(awayId) == away && away.mark() == HelperStatus.SHIP_GONE, "left in deep space, the drone away at work says "
                                + away.mark() + ", and there is " + space.getEntity(awayId));
                        HelperDrone waiting = (HelperDrone) earth.getEntity(partedId);
                        helper.assertTrue(waiting.mark() == HelperStatus.LINKS_AWAY, "the drone with a link left behind says " + waiting.mark());
                        HelperDrone loaded = HelperDrone.restore(earth, new LinkState.Place(earth.dimension(), waiting.position(), 0f, 0f), partedId,
                                waiting.linkEpoch(), waiting.saveWithoutId(new CompoundTag())).orElseThrow();
                        // Low, with a pad to charge at in range: it must not leave its ship for it.
                        loaded.setBattery(0.05f);
                        earth.getData(ModAttachments.CHARGING_PADS).put(rig.gate().above(40),
                                new ChargingPads.Seen(Vec3.atCenterOf(rig.gate().above(40)), earth.getGameTime()));
                        start[0] = rig.arrived(earth).logicalPose().transformPosition(waits[0]);
                        RigidBodyHandle.of(rig.arrived(earth)).addLinearAndAngularVelocity(new Vector3d(0, 8, 6), new Vector3d());
                    })
                    .thenIdle(20)
                    .thenExecute(() -> {
                        Pose3dc pose = rig.arrived(earth).logicalPose();
                        Vec3 spot = pose.transformPosition(waits[0]);
                        Vec3 drone = earth.getEntity(partedId).position();
                        helper.assertTrue(spot.distanceTo(start[0]) > 4.0, "the ship flew only from " + start[0] + " to " + spot);
                        // A tick of the ship's flight at most, as it may have moved since the drone's tick.
                        helper.assertTrue(drone.distanceTo(spot) < 1.0, "its ship flew on without the drone whose links are away: it is at " + drone
                                + ", its spot over the deck at " + spot);
                        helper.assertTrue(((HelperDrone) earth.getEntity(partedId)).mark() == HelperStatus.LINKS_AWAY,
                                "low, aboard, the drone says " + ((HelperDrone) earth.getEntity(partedId)).mark());
                        earth.getData(ModAttachments.CHARGING_PADS).remove(rig.gate().above(40));
                        ((HelperDrone) earth.getEntity(partedId)).setBattery(1f);
                    })
                    // Past the ship's cooldown after a crossing.
                    .thenIdle(110)
                    .thenExecute(() -> {
                        // Set close before the gate again, its shells and its worker put back on it, and shoved north: the drone with its links away comes by itself.
                        ServerSubLevel out = rig.arrived(earth);
                        // No flight, as a jump's move: 10 blocks in a tick would break a drone.
                        GForceMeter.carried(earth, new AABB(rig.gate()).inflate(60));
                        move(out, Vec3.atBottomCenterOf(rig.gate().above(3)).add(0.0, 0.0, 3.6));
                    })
                    .thenIdle(1)
                    .thenExecute(() -> {
                        ServerSubLevel out = rig.arrived(earth);
                        put(earth.getEntity(heldId), stood(earth, out, Blocks.EMERALD_BLOCK));
                        put(earth.getEntity(looseId), stood(earth, out, Blocks.LAPIS_BLOCK));
                        put(earth.getEntity(workerId), stood(earth, out, Blocks.EMERALD_BLOCK).add(0.0, 2.0, 0.0));
                        RigidBodyHandle.of(out).addLinearAndAngularVelocity(new Vector3d(0, 0, -10), new Vector3d());
                    })
                    .thenWaitUntil(() -> helper.assertTrue(rig.arrived(space) != null, "the ship has not come back"))
                    .thenExecute(() -> {
                        String wrong = only(player, heldId, earth, space, 2, "the held shell") + only(player, looseId, earth, space, 2, "the loose shell")
                                + only(player, workerId, earth, space, 2, "the drone at work") + only(player, partedId, earth, space, 2, "the drone with a link left behind")
                                + near(space.getEntity(heldId), stood(space, rig.arrived(space), Blocks.EMERALD_BLOCK), 1.5, "the held shell");
                        helper.assertTrue(wrong.isEmpty(), wrong);
                        helper.assertTrue(((BodyHost) space.getEntity(heldId)).items().equals(diamonds(space)), "the shell came back with " + ((BodyHost) space.getEntity(heldId)).items());
                    })
                    // Its velocity is given back two ticks after it lands: stopped after that, so the drone can reach it.
                    .thenIdle(5)
                    .thenExecute(() -> RigidBodyHandle.of(rig.arrived(space)).addLinearAndAngularVelocity(
                            RigidBodyHandle.of(rig.arrived(space)).getLinearVelocity(new Vector3d()).negate(), new Vector3d()))
                    .thenWaitUntil(() -> helper.assertTrue(count(space, outside, Items.IRON_INGOT) > 0,
                            "back in deep space, the drone does not work again: " + ((HelperDrone) space.getEntity(partedId)).mark()))
                    .thenWaitUntil(() -> {
                        HelperLinks links = away.linksWithShips();
                        UUID back = rig.arrived(space).getUniqueId();
                        helper.assertTrue(links.source().map(space::getBlockState).filter(s -> s.is(Blocks.CHEST)).isPresent()
                                && links.destination().map(space::getBlockState).filter(s -> s.is(Blocks.BARREL)).isPresent()
                                && links.ships().size() == 2 && links.ships().values().stream().allMatch(back::equals) && away.mark() != HelperStatus.SHIP_GONE,
                                "the drone that was away does not find its ship again: it says " + away.mark() + ", its links " + links + ", the ship is " + back);
                    })
                    .thenExecute(() -> {
                        space.removeBlock(outside, false);
                        rig.clean();
                        TestPlayers.remove(player);
                    })
                    .thenSucceed();
        });
    }

    /** One tick of the test below: what the drone felt, how high its ship is and whether that has its true lie yet. */
    private record Felt(long time, double g, double height, boolean turned) {}

    /** Ticks a busy server turns an arrived ship late in the test below: by then its riders' speed is read. */
    private static final int LATE_TURN = 3;

    /** A ship that lies askew is turned to its true lie some ticks after it lands, at once: its riders go with it and feel nothing of that.
     * The rider here is a drone waiting at its empty barrel, the hull's highest block, as far above it as it works from. */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "portal_riders_turned")
    public static void ridersOfAShipThatLiesAskewFeelNoCrashAsItIsTurned(GameTestHelper helper) {
        rig(helper, 1_650_000, rig -> {
            ServerPlayer player = owner(helper, rig);
            ServerLevel space = rig.space(), earth = rig.earth();
            Vector3d middle = new Vector3d(rig.ship().logicalPose().position());
            RigidBodyHandle.of(rig.ship()).teleport(middle.add(3.0, 0.0, 0.0), new Quaterniond().rotateY(Math.toRadians(35)));
            UUID[] ids = new UUID[1];
            Vec3[] spot = new Vec3[1];
            List<Felt> felt = new ArrayList<>();
            Quaterniond landed = new Quaterniond();
            SettleHold.setExtra(LATE_TURN);
            helper.startSequence()
                    .thenIdle(2)
                    .thenExecute(() -> {
                        Vec3 at = rig.ship().logicalPose().transformPosition(Vec3.atBottomCenterOf(rig.barrel().above()).add(0.0, 2.2, 0.0));
                        HelperDrone drone = HelperDrone.spawn(space, at, new HelperLinks(Optional.of(rig.barrel()), Optional.of(rig.origin().offset(6, 1, -5))), player.getUUID());
                        ids[0] = drone.getUUID();
                        rig.push();
                    })
                    .thenWaitUntil(() -> helper.assertTrue(rig.arrived(earth) != null, "the ship has not crossed"))
                    .thenExecute(() -> {
                        helper.assertTrue(earth.getEntity(ids[0]) instanceof HelperDrone, "the drone did not cross");
                        spot[0] = earth.getEntity(ids[0]).position();
                    })
                    // Each tick by itself: some ticks after the turn the hull falls on the ground, and its riders do feel that.
                    .thenExecuteFor(12, () -> {
                        Entity drone = earth.getEntity(ids[0]);
                        helper.assertTrue(drone != null, "the drone broke as its ship was turned, after " + felt);
                        Quaterniond lie = new Quaterniond(rig.arrived(earth).logicalPose().orientation());
                        if (felt.isEmpty()) {
                            landed.set(lie);
                        }
                        if (felt.isEmpty() || felt.getLast().time() != earth.getGameTime()) {
                            felt.add(new Felt(earth.getGameTime(), GForceMeter.track(drone).reading(), rig.arrived(earth).logicalPose().position().y(),
                                    Math.abs(lie.dot(landed)) < 0.99));
                        }
                    })
                    .thenExecute(() -> {
                        Entity drone = earth.getEntity(ids[0]);
                        helper.assertTrue(drone != null, "the drone broke as its ship was turned");
                        helper.assertTrue(drone.position().distanceTo(spot[0]) > 0.8, "the ship was not turned: the drone went only from " + spot[0] + " to " + drone.position());
                        helper.assertTrue(drone.tickCount >= LATE_TURN + 6, "the drone ticked only " + drone.tickCount + " times, so it felt nothing at all");
                        VoidReclaimer.LOGGER.info("[portal riders] what the drone felt tick by tick: {}", felt);
                        int turn = felt.indexOf(felt.stream().filter(Felt::turned).findFirst().orElse(null));
                        helper.assertTrue(turn > 0 && turn + 2 < felt.size(), "the hull was not seen turned late: " + felt);
                        double most = felt.subList(turn, turn + 3).stream().mapToDouble(Felt::g).max().orElseThrow();
                        helper.assertTrue(most < 5.0, "the drone felt " + most + " g as its ship was turned: " + felt);
                        rig.clean();
                        TestPlayers.remove(player);
                    })
                    .thenSucceed();
        });
    }

    private static void put(Entity entity, Vec3 at) {
        entity.moveTo(at.x, at.y, at.z, entity.getYRot(), entity.getXRot());
        entity.setDeltaMovement(Vec3.ZERO);
    }

    /**
     * A shell whose owner is away, a drone with no owner, one too big for the way down and a wreck stay in deep space, whole, as does a drone ten blocks
     * off the hull; the crew and the owners are told how many stayed of the first three.
     */
    @GameTest(template = "empty", timeoutTicks = 600, batch = "portal_riders_stay")
    public static void whatCannotCrossStaysAndItsOwnerIsTold(GameTestHelper helper) {
        rig(helper, 1_644_000, rig -> {
            ServerPlayer player = owner(helper, rig);
            ServerLevel space = rig.space(), earth = rig.earth();
            BodyHost away = rig.shell(Blocks.EMERALD_BLOCK, new UUID(0x7E57L, 0xA3A7L));
            HelperDrone nobodys = HelperDrone.spawn(space, rig.on(Blocks.LAPIS_BLOCK).add(0.0, 0.5, 0.0), HelperLinks.EMPTY, null);
            BodyHost big = BodyHost.spawn(space, rig.on(Blocks.LAPIS_BLOCK).add(0.0, 0.2, 0.0), HostRole.SHELL, Bodies.preset(BuiltinBodies.COLOSSUS), player.getUUID());
            BodyHost wreck = BodyHost.spawn(space, rig.on(Blocks.EMERALD_BLOCK), HostRole.WRECK, Bodies.preset(BuiltinBodies.DRONE), player.getUUID());
            HelperDrone far = HelperDrone.spawn(space, rig.on(Blocks.LAPIS_BLOCK).add(0.0, 10.0, 0.0), HelperLinks.EMPTY, player.getUUID());
            List<Entity> stay = List.of(away, nobodys, big, wreck, far);
            var chat = TestPlayers.recordPackets(player, ClientboundSystemChatPacket.class);
            rig.push();
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(rig.arrived(earth) != null, "the ship has not crossed"))
                    .thenIdle(4)
                    .thenExecute(() -> {
                        for (Entity entity : stay) {
                            helper.assertTrue(space.getEntity(entity.getUUID()) == entity && !entity.isRemoved() && earth.getEntity(entity.getUUID()) == null,
                                    stay.indexOf(entity) + " (" + entity + ") did not stay in deep space");
                        }
                        List<TranslatableContents> told = chat.stream().map(packet -> ((ClientboundSystemChatPacket) packet).content().getContents())
                                .filter(TranslatableContents.class::isInstance).map(TranslatableContents.class::cast)
                                .filter(words -> words.getKey().startsWith("message.void_reclaimer.ship_portal.left_aboard")).toList();
                        helper.assertTrue(told.size() == 1 && told.get(0).getArgs().length == 1 && told.get(0).getArgs()[0].equals(3), "the owner was told " + told);
                        rig.clean();
                        TestPlayers.remove(player);
                    })
                    .thenSucceed();
        });
    }

    /** Aboard a ship the far side can't assemble, a shell and a drone go too: the shell clear of the loose blocks, the drone's links at the blocks in the world. */
    @GameTest(template = "empty", timeoutTicks = 600, batch = "portal_riders_loose")
    public static void aLooseHullStillBringsItsShellAndDrone(GameTestHelper helper) {
        rig(helper, 1_645_000, rig -> {
            ServerPlayer player = owner(helper, rig);
            ServerLevel space = rig.space(), earth = rig.earth();
            BodyHost shell = rig.shell(Blocks.EMERALD_BLOCK, player.getUUID());
            // Held, or it would fall behind its block in the ticks before the ship crosses.
            Holds.hold(shell, rig.ship(), Direction.UP, HeldDecks.PULL);
            HelperDrone drone = HelperDrone.spawn(space, rig.on(Blocks.LAPIS_BLOCK).add(0.0, 1.0, 0.0),
                    new HelperLinks(Optional.of(rig.chest()), Optional.of(rig.barrel())), player.getUUID());
            UUID shellId = shell.getUUID(), droneId = drone.getUUID();
            ShipPortalTravel.UNASSEMBLED_FOR_TESTS.add(rig.name());
            rig.push();
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(earth.getEntity(droneId) != null || rig.arrived(space) == null, "the ship has not crossed"))
                    .thenIdle(3)
                    .thenExecute(() -> {
                        ShipPortalTravel.UNASSEMBLED_FOR_TESTS.remove(rig.name());
                        String wrong = only(player, shellId, space, earth, 1, "the shell") + only(player, droneId, space, earth, 1, "the drone");
                        helper.assertTrue(wrong.isEmpty(), wrong);
                        BodyHost there = (BodyHost) earth.getEntity(shellId);
                        BlockPos base = rig.gate();
                        String emeralds = BlockPos.betweenClosedStream(base.offset(-6, 1, 1), base.offset(6, 8, 20))
                                .filter(pos -> earth.getBlockState(pos).is(Blocks.EMERALD_BLOCK)).map(BlockPos::toShortString).toList().toString();
                        helper.assertTrue(earth.getBlockState(BlockPos.containing(there.position().subtract(0.0, 0.5, 0.0))).is(Blocks.EMERALD_BLOCK),
                                "the shell is not on its emerald block: " + there.position() + ", the emerald at " + emeralds);
                        helper.assertTrue(earth.noCollision(there, there.getBoundingBox()), "the shell is in the loose hull: " + there.getBoundingBox());
                        HelperLinks links = ((HelperDrone) earth.getEntity(droneId)).linksWithShips();
                        helper.assertTrue(links.source().map(earth::getBlockState).filter(s -> s.is(Blocks.CHEST)).isPresent()
                                && links.destination().map(earth::getBlockState).filter(s -> s.is(Blocks.BARREL)).isPresent() && links.ships().isEmpty(),
                                "the drone's links are not the loose boxes: " + links);
                    })
                    .thenExecute(() -> {
                        BlockPos base = rig.gate();
                        for (BlockPos pos : BlockPos.betweenClosed(base.offset(-6, 1, 1), base.offset(6, 8, 20))) {
                            var state = earth.getBlockState(pos);
                            if (earth.getBlockEntity(pos) instanceof Container box) {
                                box.clearContent();
                            }
                            if (state.is(Blocks.STONE) || state.is(Blocks.CHEST) || state.is(Blocks.BARREL) || state.is(Blocks.EMERALD_BLOCK) || state.is(Blocks.LAPIS_BLOCK)) {
                                earth.removeBlock(pos, false);
                            }
                        }
                        rig.clean();
                        TestPlayers.remove(player);
                    })
                    .thenSucceed();
        });
    }

    /** A drone in the pane is left to the ship it is aboard while that ship passes through, and is sent on alone when it is not, or the drone is aboard none. */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "portal_riders_pane")
    public static void aPaneLeavesADroneToItsShipPassingThrough(GameTestHelper helper) {
        rig(helper, 1_646_000, rig -> {
            ServerPlayer player = owner(helper, rig);
            ServerLevel space = rig.space();
            HelperDrone aboard = HelperDrone.spawn(space, rig.on(Blocks.LAPIS_BLOCK).add(0.0, 0.5, 0.0), HelperLinks.EMPTY, player.getUUID());
            HelperDrone nobodys = HelperDrone.spawn(space, rig.on(Blocks.EMERALD_BLOCK).add(0.0, 0.5, 0.0), HelperLinks.EMPTY, null);
            HelperDrone free = HelperDrone.spawn(space, rig.on(Blocks.LAPIS_BLOCK).add(0.0, 8.0, 0.0), HelperLinks.EMPTY, player.getUUID());
            BlockPos pane = rig.origin().south(1).above(1);
            var lit = space.getBlockState(pane);
            boolean still = sent(space, pane, aboard);
            rig.push();
            boolean kept = !sent(space, pane, aboard);
            boolean alone = sent(space, pane, free) && sent(space, pane, nobodys);
            rig.clean();
            TestPlayers.remove(player);
            helper.assertTrue(lit.is(ModBlocks.ATMOSPHERIC_PORTAL.get()), "no pane to be in");
            helper.assertTrue(still, "the pane kept a drone for a ship that is not passing through");
            helper.assertTrue(kept, "the pane sent a drone on alone ahead of its ship");
            helper.assertTrue(alone, "the pane kept a drone that does not go with the ship");
            helper.succeed();
        });
    }

    private static boolean sent(ServerLevel level, BlockPos pane, Entity entity) {
        entity.portalProcess = null;
        level.getBlockState(pane).entityInside(level, pane, entity);
        boolean sent = entity.portalProcess != null;
        entity.portalProcess = null;
        return sent;
    }

    /** A main body its player left on the deck through its own Uplink is aboard the ship on the far side, shown there and facing with the hull, and wakes there. */
    @GameTest(template = "empty", timeoutTicks = 900, batch = "portal_riders_uplink")
    public static void aBodyLeftAboardThroughItsUplinkCrossesWithTheShip(GameTestHelper helper) {
        rig(helper, 1_647_000, rig -> {
            ServerLevel space = rig.space(), earth = rig.earth();
            Vec3 left = rig.on(Blocks.EMERALD_BLOCK);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, left.x, left.y, left.z);
            player.setData(ModAttachments.LINK, LinkState.NONE);
            Bodies.store(player, Bodies.preset(BuiltinBodies.MECH));
            var mount = Bodies.view(player).mounts().stream().filter(each -> each.kind() == com.voidreclaimer.api.body.ModuleKind.UTILITY).findFirst().orElseThrow();
            Bodies.store(player, Bodies.view(player).data().withModule(mount, new ItemStack(ModItems.UPLINK_MODULE.get())));
            UUID shell = BodyHost.spawn(space, left.add(25.0, 0.0, 0.0), HostRole.SHELL, Bodies.preset(BuiltinBodies.DRONE), player.getUUID()).getUUID();
            Holds.hold(player, rig.ship(), Direction.UP, HeldDecks.PULL);
            float[] yaw = new float[1];
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(!BodyUplink.onMovingShip(player), "the parked ship counted as moving"))
                    .thenExecute(() -> helper.assertTrue(BodyUplink.connect(player, shell), "the Uplink refused"))
                    .thenWaitUntil(() -> helper.assertTrue(Links.state(player).link().flatMap(LinkState.Link::aboard).flatMap(LinkState.Aboard::facing).isPresent(),
                            "no link aboard"))
                    .thenIdle(3)
                    .thenExecute(() -> {
                        yaw[0] = Links.state(player).link().orElseThrow().from().yaw();
                        rig.push();
                    })
                    .thenWaitUntil(() -> helper.assertTrue(rig.arrived(earth) != null, "the ship has not crossed"))
                    .thenIdle(5)
                    .thenExecute(() -> {
                        LinkState.Link link = Links.state(player).link().orElse(null);
                        helper.assertTrue(link != null, "the link ended as the ship crossed");
                        Vec3 spot = stood(earth, rig.arrived(earth), Blocks.EMERALD_BLOCK);
                        helper.assertTrue(link.from().dimension() == RuinedEarth.DIMENSION && link.from().position().distanceTo(spot) < 1.0,
                                "the body left aboard is at " + link.from() + ", its spot on the ship at " + spot);
                        helper.assertTrue(link.aboard().filter(on -> on.ship().equals(rig.arrived(earth).getUniqueId())).isPresent(), "it is aboard " + link.aboard());
                        float turned = Math.abs(net.minecraft.util.Mth.wrapDegrees(link.from().yaw() - yaw[0]));
                        helper.assertTrue(Math.abs(turned - 90f) < 5f, "the body did not turn with its hull: " + yaw[0] + " to " + link.from().yaw());
                    })
                    .thenWaitUntil(() -> helper.assertTrue(earth.getEntitiesOfClass(BodyHost.class, new AABB(rig.gate()).inflate(40),
                            host -> host.role() == HostRole.MIRROR).size() == 1, "the body is not shown on the far side"))
                    .thenExecute(() -> {
                        helper.assertTrue(space.getEntitiesOfClass(BodyHost.class, new AABB(rig.origin()).inflate(20), host -> host.role() == HostRole.MIRROR).isEmpty(),
                                "the body is still shown in deep space");
                        helper.assertTrue(Links.wake(player) == Links.Result.WOKEN, "it did not wake");
                        ServerPlayer now = rig.server().getPlayerList().getPlayer(player.getUUID());
                        helper.assertTrue(now.level() == earth && now.position().distanceTo(stood(earth, rig.arrived(earth), Blocks.EMERALD_BLOCK)) < 3.0,
                                "it woke in " + now.level().dimension().location() + " at " + now.position());
                        rig.clean();
                        now.setData(ModAttachments.LINK, LinkState.NONE);
                        TestPlayers.remove(now);
                    })
                    .thenSucceed();
        });
    }

    /** The crash-safe copy of a shell follows it once it is out of that copy's chunk, so a crash later does not build a second one where the ship was. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aShellsCrashSafeCopyFollowsIt(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_648_000, 200, 3_000);
        ServerLevel space = helper.getLevel().getServer().getLevel(ModDimensions.DEEP_SPACE);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
            player.setData(ModAttachments.LINK, LinkState.NONE);
            BodyHost shell = BodyHost.spawn(space, player.position().add(0.0, 0.0, 3.0), HostRole.SHELL, Bodies.preset(BuiltinBodies.DRONE), player.getUUID());
            shell.setCustomName(net.minecraft.network.chat.Component.literal("Spare"));
            Vec3 first = shell.position().add(0.0, 2.0, 0.0);
            BodyHost now = Crossings.take(shell, space, new LinkState.Place(space.dimension(), first, 0f, 0f)).orElseThrow();
            helper.assertTrue(shell.isRemoved() && space.getEntity(now.getUUID()) == now && now.getUUID().equals(shell.getUUID()), "the shell was not made again once");
            helper.assertTrue(now.getCustomName() != null && now.getCustomName().getString().equals("Spare"), "the shell lost its name");
            Vec3 second = first.add(20.0, 0.0, 0.0);
            now.setPos(second);
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(Links.state(player).outbox(now.getUUID())
                            .filter(outbox -> outbox.at().position().distanceTo(second) < 1.0).isPresent(), "the copy is at "
                            + Links.state(player).outbox(now.getUUID()).map(LinkState.Outbox::at) + ", the shell at " + now.position()))
                    .thenExecute(() -> {
                        now.discard();
                        player.setData(ModAttachments.LINK, LinkState.NONE);
                        TestPlayers.remove(player);
                    })
                    .thenSucceed();
        });
    }

    private static final UUID CRASH_OWNER = new UUID(0x7E57L, 0xF0A7L);
    private static final int CRASH_X = 1_649_000;

    /** A crash right after a crossing, with the old copies on the disk and nothing of the far side's saved: the shell and the drone are on Earth, once. */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void ridersThroughThePortalOutliveACrashBeforeRestart(GameTestHelper helper) {
        rig(helper, CRASH_X, rig -> {
            ServerLevel space = rig.space(), earth = rig.earth();
            ServerPlayer player = TestPlayers.joinAs(helper, CRASH_OWNER);
            player.setData(ModAttachments.LINK, LinkState.NONE);
            player.teleportTo(space, rig.origin().getX() + 30.5, rig.origin().getY(), rig.origin().getZ() + 0.5, 0f, 0f);
            BodyHost shell = rig.shell(Blocks.EMERALD_BLOCK, CRASH_OWNER);
            shell.setItems(diamonds(space));
            HelperDrone drone = HelperDrone.spawn(space, rig.on(Blocks.LAPIS_BLOCK).add(0.0, 0.5, 0.0), HelperLinks.EMPTY, CRASH_OWNER);
            drone.setCarried(new ItemStack(Items.COBBLESTONE, 5));
            UUID shellId = shell.getUUID(), droneId = drone.getUUID();
            space.save(null, true, false);
            rig.push();
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(earth.getEntity(shellId) != null && earth.getEntity(droneId) != null, "they have not crossed"))
                    .thenExecute(RestartTests::crash);
        });
    }

    @GameTest(template = "empty", timeoutTicks = 600)
    public static void ridersThroughThePortalOutliveACrashAfterRestart(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        ServerLevel earth = server.getLevel(RuinedEarth.DIMENSION);
        BlockPos origin = new BlockPos(CRASH_X, 200, 3_000);
        ServerPlayer player = TestPlayers.joinAs(helper, CRASH_OWNER);
        List<LinkState.Outbox> kept = Links.state(player).outboxes();
        helper.assertTrue(kept.size() == 2, "the player's file holds " + kept.size() + " crash-safe copies");
        ShipPortalGameTests.force(space, origin);
        kept.forEach(outbox -> ShipPortalGameTests.force(earth, BlockPos.containing(outbox.at().position())));
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(kept.stream().allMatch(outbox -> earth.getEntity(outbox.shell()) != null), "the shell or the drone is lost"))
                .thenWaitUntil(() -> helper.assertTrue(space.isPositionEntityTicking(origin), "deep space is not up yet"))
                .thenIdle(60)
                .thenExecute(() -> {
                    for (LinkState.Outbox outbox : kept) {
                        Entity there = earth.getEntity(outbox.shell());
                        helper.assertTrue(there != null && space.getEntity(outbox.shell()) == null, outbox.shell() + " is on Earth: " + there + ", in deep space: " + space.getEntity(outbox.shell()));
                        boolean whole = there instanceof HelperDrone drone ? drone.carried().is(Items.COBBLESTONE) && drone.carried().getCount() == 5
                                : ((BodyHost) there).items().equals(diamonds(earth));
                        helper.assertTrue(whole, there + " came back without what it held");
                    }
                    helper.succeed();
                });
    }
}
