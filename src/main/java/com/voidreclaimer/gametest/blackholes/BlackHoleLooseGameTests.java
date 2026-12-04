package com.voidreclaimer.gametest.blackholes;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.CarriedEntities;
import com.voidreclaimer.blackhole.BlackHoleLoose;
import com.voidreclaimer.blackhole.BlackHoles;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.body.BuiltinBodies;
import com.voidreclaimer.gametest.HeldDecks;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestEventListeners;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.helper.HelperDrone;
import com.voidreclaimer.link.BodyHost;
import com.voidreclaimer.link.HostRole;
import com.voidreclaimer.link.LinkState;
import com.voidreclaimer.link.Links;
import com.voidreclaimer.railgun.CargoCrate;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModEntities;
import com.voidreclaimer.weather.DebrisRock;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.Marker;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.Snowball;
import net.minecraft.world.entity.projectile.ThrownEgg;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * A black hole's edge takes the loose things that cross it (black holes Phase 2, {@link BlackHoleLoose}), by the black hole nearest
 * spawn. The pull's batch, as the vessels' tests ({@link BlackHoleShipGameTests}), whose sides these keep clear of: all lie below the
 * middle, the things inside on -z, the spared one on +x +z, the skipping one's path along x between them. Above the middle are the
 * vessels' skipping, jumping and moved ones.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class BlackHoleLooseGameTests {
    private BlackHoleLooseGameTests() {}

    /**
     * Loose things inside the edge are gone for good: an item, XP, a mob (killed, so its death plays out), a mob another mod keeps alive
     * (removed all the same), a helper drone (removed, not dropped as its item) and a parked shell (marked gone on its owner's list).
     * Nothing is left where they were, and a marker, which {@code #void_reclaimer:black_hole_ignores} names, is left alone.
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "black_hole_pull")
    public static void looseThingsInsideTheEdgeAreGoneForGood(GameTestHelper helper) {
        BlackHoles.Hole hole = hole(helper);
        ServerLevel space = TestPlayers.deepSpace(helper);
        double r = hole.edge();
        Vec3 p = hole.centre().add(0, -(r - 5), -8);
        helper.assertTrue(p.distanceTo(hole.centre()) < r - 2.0, "the test's spot is not inside the edge");
        TestAreas.inEntityTickingArea(helper, space, BlockPos.containing(p), 3, () -> {
            ServerPlayer owner = TestPlayers.survivalInDeepSpace(helper, 0, 0, 0);
            ItemEntity item = new ItemEntity(space, p.x, p.y, p.z, new ItemStack(Items.DIAMOND, 3), 0, 0, 0);
            space.addFreshEntity(item);
            ExperienceOrb orb = new ExperienceOrb(space, p.x + 1, p.y, p.z, 7);
            space.addFreshEntity(orb);
            Cow cow = EntityType.COW.create(space);
            cow.moveTo(p.x - 1, p.y, p.z, 0, 0);
            space.addFreshEntity(cow);
            Cow undying = EntityType.COW.create(space);
            undying.moveTo(p.x, p.y, p.z + 1, 0, 0);
            undying.addTag(TestEventListeners.UNDYING);
            space.addFreshEntity(undying);
            HelperDrone drone = new HelperDrone(ModEntities.HELPER_DRONE.get(), space);
            drone.setPos(p.x, p.y + 1, p.z);
            space.addFreshEntity(drone);
            BodyHost shell = BodyHost.spawn(space, p.add(0, -1, 0), HostRole.SHELL, Bodies.starter(), owner.getUUID());
            UUID shellId = shell.getUUID();
            Marker marker = EntityType.MARKER.create(space);
            marker.moveTo(p.x, p.y, p.z - 1, 0, 0);
            space.addFreshEntity(marker);
            List<Entity> taken = List.of(item, orb, cow, undying, drone, shell);
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(taken.stream().allMatch(Entity::isRemoved), "still there: "
                            + taken.stream().filter(entity -> !entity.isRemoved()).map(Entity::toString).collect(Collectors.joining(", "))))
                    .thenExecute(() -> {
                        try {
                            helper.assertFalse(marker.isRemoved(), "the edge took a marker, which #void_reclaimer:black_hole_ignores names");
                            helper.assertTrue(cow.getRemovalReason() == Entity.RemovalReason.KILLED, "the cow was not killed but " + cow.getRemovalReason());
                            helper.assertTrue(undying.getRemovalReason() == Entity.RemovalReason.DISCARDED, "the cow another mod keeps alive was " + undying.getRemovalReason());
                            helper.assertTrue(drone.getRemovalReason() == Entity.RemovalReason.DISCARDED, "the drone was " + drone.getRemovalReason());
                            helper.assertTrue(Links.state(owner).known(shellId).filter(LinkState.KnownShell::gone).isPresent(),
                                    "the shell's owner's list does not say it is gone: " + Links.state(owner).known(shellId));
                            AABB around = new AABB(p, p).inflate(6.0);
                            helper.assertTrue(space.getEntitiesOfClass(ItemEntity.class, around).isEmpty(), "items were left where the edge took things");
                            helper.assertTrue(space.getEntitiesOfClass(ExperienceOrb.class, around).isEmpty(), "XP was left where the edge took things");
                        } finally {
                            marker.discard();
                            owner.setData(ModAttachments.LINK, LinkState.NONE);
                            TestPlayers.remove(owner);
                        }
                        helper.succeed();
                    });
        });
    }

    /** An item that skips over the edge in one tick, its path's ends both outside, is taken: its path is what counts, as a body's. */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "black_hole_pull")
    public static void anItemThatSkipsOverTheEdgeInOneTickIsTaken(GameTestHelper helper) {
        BlackHoles.Hole hole = hole(helper);
        ServerLevel space = TestPlayers.deepSpace(helper);
        double r = hole.edge();
        // A 30-block move, under the jump rule's 32, whose ends are 2.5 blocks out.
        double half = 15.0;
        double depth = Math.sqrt((r + 2.5) * (r + 2.5) - half * half);
        helper.assertTrue(depth < r - 1.0, "the black hole is too big for a 30-block chord to pass inside its edge");
        Vec3 from = hole.centre().add(-half, -depth, 0);
        TestAreas.inEntityTickingArea(helper, space, BlockPos.containing(hole.centre().add(0, -depth, 0)), 3, () -> {
            ItemEntity item = new ItemEntity(space, from.x, from.y, from.z, new ItemStack(Items.IRON_INGOT), 0, 0, 0);
            item.setNoGravity(true);
            space.addFreshEntity(item);
            helper.startSequence()
                    .thenIdle(2)
                    .thenExecute(() -> {
                        helper.assertFalse(item.isRemoved(), "the edge took the item " + item.position().distanceTo(hole.centre()) + " blocks from the middle");
                        item.setDeltaMovement(2 * half, 0, 0);
                    })
                    .thenExecuteAfter(2, () -> {
                        boolean gone = item.isRemoved();
                        Vec3 at = item.position();
                        item.discard();
                        helper.assertTrue(gone, "the item skipped over the edge and is still there, " + at.distanceTo(hole.centre()) + " blocks from the middle");
                        helper.succeed();
                    });
        });
    }

    /** An addon that cancels the crossing keeps a loose thing at the edge, and is told of it; once it no longer does, the edge takes it. */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "black_hole_pull")
    public static void anAddonCanSpareALooseThingAtTheEdge(GameTestHelper helper) {
        BlackHoles.Hole hole = hole(helper);
        ServerLevel space = TestPlayers.deepSpace(helper);
        double r = hole.edge();
        Vec3 p = hole.centre().add(8, -(r - 5), 8);
        helper.assertTrue(p.distanceTo(hole.centre()) < r - 1.0, "the test's spot is not inside the edge");
        TestAreas.inEntityTickingArea(helper, space, BlockPos.containing(p), 3, () -> {
            ItemEntity item = new ItemEntity(space, p.x, p.y, p.z, new ItemStack(Items.GOLD_INGOT), 0, 0, 0);
            item.addTag(TestEventListeners.NO_BLACK_HOLE);
            space.addFreshEntity(item);
            helper.startSequence()
                    .thenIdle(5)
                    .thenExecute(() -> {
                        helper.assertFalse(item.isRemoved(), "the edge took an item an addon spared");
                        helper.assertTrue(item.getTags().contains(TestEventListeners.BLACK_HOLE_TOLD), "no event told of the item at the edge");
                        item.removeTag(TestEventListeners.NO_BLACK_HOLE);
                    })
                    .thenWaitUntil(() -> helper.assertTrue(item.isRemoved(), "the edge did not take the item once it was no longer spared"))
                    .thenExecute(helper::succeed);
        });
    }

    /**
     * A black hole pulls the loose things {@code #void_reclaimer:pulled_by_black_holes} names toward its middle (the owner's answer of
     * 2026-11-08: loose items and storm rocks): an item, XP, a storm rock, and a snowball, which the GameTest pack adds. An egg the tag does
     * not name and an armour stand, a living thing it does not name, stay where they were. All lie 3.5 edge radii out on -x -z, level with
     * the middle, clear of the other tests' sides.
     */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "black_hole_pull")
    public static void aBlackHolePullsTheLooseThingsItsTagNames(GameTestHelper helper) {
        BlackHoles.Hole hole = hole(helper);
        ServerLevel space = TestPlayers.deepSpace(helper);
        double out = 3.5 * hole.edge() / Math.sqrt(2.0);
        Vec3 p = hole.centre().add(-out, 0, -out);
        helper.assertTrue(p.distanceTo(hole.centre()) < hole.reach(), "the test's spot is beyond the black hole's reach");
        TestAreas.inEntityTickingArea(helper, space, BlockPos.containing(p), 3, () -> {
            ItemEntity item = new ItemEntity(space, p.x, p.y, p.z, new ItemStack(Items.DIAMOND), 0, 0, 0);
            space.addFreshEntity(item);
            ExperienceOrb orb = new ExperienceOrb(space, p.x + 2, p.y, p.z, 3);
            space.addFreshEntity(orb);
            DebrisRock rock = DebrisRock.launch(space, p.add(0, 0, 2), Vec3.ZERO);
            Snowball snowball = new Snowball(space, p.x, p.y + 2, p.z);
            snowball.setDeltaMovement(Vec3.ZERO);
            space.addFreshEntity(snowball);
            ThrownEgg egg = new ThrownEgg(space, p.x, p.y - 2, p.z);
            egg.setDeltaMovement(Vec3.ZERO);
            space.addFreshEntity(egg);
            ArmorStand stand = new ArmorStand(space, p.x - 2, p.y, p.z);
            space.addFreshEntity(stand);
            Map<Entity, Vec3> pulled = new LinkedHashMap<>();
            for (Entity entity : List.of(item, orb, rock, snowball)) {
                pulled.put(entity, entity.position());
            }
            Map<Entity, Vec3> still = new LinkedHashMap<>();
            for (Entity entity : List.<Entity>of(egg, stand)) {
                still.put(entity, entity.position());
            }
            helper.startSequence()
                    .thenIdle(30)
                    .thenExecute(() -> {
                        try {
                            pulled.forEach((entity, from) -> {
                                helper.assertFalse(entity.isRemoved(), entity + " was gone before it was looked at");
                                double fell = from.distanceTo(hole.centre()) - entity.position().distanceTo(hole.centre());
                                helper.assertTrue(fell > 1.0, "the black hole pulled " + entity + " in by " + fell + " blocks in 30 ticks");
                            });
                            still.forEach((entity, from) -> helper.assertTrue(entity.position().distanceTo(from) < 0.1,
                                    "the black hole moved " + entity + ", which its tag does not name, by " + entity.position().distanceTo(from)));
                        } finally {
                            pulled.keySet().forEach(Entity::discard);
                            still.keySet().forEach(Entity::discard);
                        }
                        helper.succeed();
                    });
        });
    }

    /**
     * An item lying on a vessel's deck is left to its vessel: the black hole pulls the vessel, and the item goes with it, not pulled a second
     * time on its own, so it stays where it lay on the deck. The deck lies 3.5 edge radii out on +x -z, level with the middle, clear of the
     * other tests' sides.
     */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "black_hole_pull")
    public static void anItemOnAVesselsDeckIsLeftToItsVessel(GameTestHelper helper) {
        BlackHoles.Hole hole = hole(helper);
        ServerLevel space = TestPlayers.deepSpace(helper);
        double out = 3.5 * hole.edge() / Math.sqrt(2.0);
        BlockPos at = BlockPos.containing(hole.centre().add(out, 0, -out));
        helper.assertTrue(Vec3.atCenterOf(at).distanceTo(hole.centre()) < hole.reach(), "the test's spot is beyond the black hole's reach");
        TestAreas.inEntityTickingArea(helper, space, at, 3, () -> {
            for (BlockPos pos : BlockPos.betweenClosed(at.offset(-2, 0, -2), at.offset(2, 0, 2))) {
                space.setBlock(pos, Blocks.IRON_BLOCK.defaultBlockState(), 2);
            }
            var gathered = SubLevelAssemblyHelper.gatherConnectedBlocks(at, space, 100, null);
            ServerSubLevel ship = SubLevelAssemblyHelper.assembleBlocks(space, at, gathered.blocks(), gathered.boundingBox());
            helper.assertTrue(ship != null, "the vessel at " + at + " was not made");
            ship.setName("vr_test_deck_item");
            Vec3 top = Vec3.atBottomCenterOf(at.above());
            ItemEntity item = new ItemEntity(space, top.x, top.y, top.z, new ItemStack(Items.EMERALD), 0, 0, 0);
            space.addFreshEntity(item);
            Vec3[] lay = new Vec3[1];
            helper.startSequence()
                    .thenIdle(5)
                    .thenExecute(() -> {
                        helper.assertTrue(Sable.HELPER.getTrackingOrVehicleSubLevel(item) == ship,
                                "Sable does not track the item on the deck: " + Sable.HELPER.getTrackingOrVehicleSubLevel(item));
                        lay[0] = ship.logicalPose().transformPositionInverse(item.position());
                    })
                    .thenIdle(30)
                    .thenExecute(() -> {
                        try {
                            helper.assertFalse(item.isRemoved(), "the item was gone before it was looked at");
                            double fell = centre(ship).subtract(Vec3.atCenterOf(at)).length();
                            double slid = ship.logicalPose().transformPositionInverse(item.position()).distanceTo(lay[0]);
                            // Measured 2026-11-14: 0.28 blocks as it is, 1.88 when the pull also takes it aboard (the deck's friction holds it back).
                            helper.assertTrue(slid < 0.75, "the item slid " + slid + " blocks across the deck in 30 ticks while the vessel fell " + fell);
                        } finally {
                            item.discard();
                            SubLevelContainer.getContainer(space).removeSubLevel(ship, SubLevelRemovalReason.REMOVED);
                        }
                        helper.succeed();
                    });
        });
    }

    /**
     * What the edge leaves alone inside it stays: a cow a player rides (the player's crossing decides for it), a body's mirror (the main
     * body is the player's), an item another mod carries ({@link CarriedEntities#FLAG}) and a railgun's Cargo Crate (named by the
     * {@code black_hole_ignores} tag). An item beside them that nothing carries is taken, so they lie inside a working edge. They lie
     * below the middle on -x +z, clear of the other tests' sides. The fifth case, one
     * in a ship's plot, is {@link #anEntityInAShipsPlotIsLeftAloneByTheEdge}: a plot lies where Sable puts it, never by a black hole a
     * test can choose, so it asks the rule itself.
     */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "black_hole_pull")
    public static void whatTheEdgeLeavesAloneIsNotTaken(GameTestHelper helper) {
        BlackHoles.Hole hole = hole(helper);
        ServerLevel space = TestPlayers.deepSpace(helper);
        double r = hole.edge();
        Vec3 p = hole.centre().add(-6, -(r - 6), 6);
        for (Vec3 spot : List.of(p, p.add(2, 0, 0), p.add(-2, 0, 0), p.add(0, 0, 2), p.add(0, 0, -2))) {
            helper.assertTrue(spot.distanceTo(hole.centre()) < r - 1.0, "a test's spot is not inside the edge, " + r + " blocks out: "
                    + spot.distanceTo(hole.centre()));
        }
        TestAreas.inEntityTickingArea(helper, space, BlockPos.containing(p), 3, () -> {
            ServerPlayer rider = TestPlayers.survivalInDeepSpace(helper, p.x, p.y, p.z);
            // Spared at the edge (an addon's cancel), so only the cow's own rule is tested.
            rider.addTag(TestEventListeners.NO_BLACK_HOLE);
            Cow mount = EntityType.COW.create(space);
            mount.moveTo(p.x, p.y, p.z, 0, 0);
            space.addFreshEntity(mount);
            helper.assertTrue(rider.startRiding(mount, true), "the test player could not ride the cow");
            BodyHost mirror = BodyHost.spawn(space, p.add(2, 0, 0), HostRole.MIRROR, Bodies.preset(BuiltinBodies.DRONE), null);
            ItemEntity carried = new ItemEntity(space, p.x - 2, p.y, p.z, new ItemStack(Items.EMERALD), 0, 0, 0);
            carried.getPersistentData().putBoolean(CarriedEntities.FLAG, true);
            space.addFreshEntity(carried);
            ItemEntity loose = new ItemEntity(space, p.x, p.y, p.z + 2, new ItemStack(Items.COAL), 0, 0, 0);
            space.addFreshEntity(loose);
            // The tag's other member that has an entity: a railgun's Cargo Crate (datagen puts it in #void_reclaimer:black_hole_ignores).
            CargoCrate crate = CargoCrate.make(space, p.add(0, 0, -2), Vec3.ZERO,
                    List.of(new ItemStack(Items.IRON_INGOT, 4).save(space.registryAccess())), UUID.randomUUID(), null);
            helper.assertTrue(crate != null, "the test's Cargo Crate was refused");
            Map<String, Entity> alone = new LinkedHashMap<>();
            alone.put("the cow a player rides", mount);
            alone.put("the body's mirror", mirror);
            alone.put("the item another mod carries", carried);
            alone.put("a railgun's Cargo Crate (the tag)", crate);
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(loose.isRemoved(), "the edge did not take the item nothing carries"))
                    .thenIdle(10)
                    .thenExecute(() -> {
                        try {
                            // Alive, not only still there: a living thing the edge kills is dying for a second before it is removed.
                            alone.forEach((what, entity) -> helper.assertTrue(entity.isAlive(), "the edge took " + what + ": "
                                    + (entity.isRemoved() ? entity.getRemovalReason() : "dying")));
                            helper.assertTrue(rider.getVehicle() == mount, "the player no longer rides the cow");
                        } finally {
                            rider.stopRiding();
                            TestPlayers.remove(rider);
                            alone.values().forEach(Entity::discard);
                        }
                        helper.succeed();
                    });
        });
    }

    private static Vec3 centre(ServerSubLevel ship) {
        var at = ship.logicalPose().position();
        return new Vec3(at.x(), at.y(), at.z());
    }

    /**
     * The edge leaves alone an entity in a ship's plot, where its place is in the ship's own coordinates, not where the world has it (known
     * issue L162: no test, as a plot lies where Sable puts it, never by a black hole a test can choose). Asked of the rule itself: an item
     * judged at a deck's spot in its plot is left alone, and the same item judged where it lies in the open is not. It lies well clear of
     * the deck, so only its place differs: nothing else of it (its type, a rider, a carrier, a vessel it is aboard) spares it.
     */
    @GameTest(template = "empty", timeoutTicks = 100, batch = "black_hole_plot")
    public static void anEntityInAShipsPlotIsLeftAloneByTheEdge(GameTestHelper helper) {
        BlockPos pos = new BlockPos(494_000, 230, 9_000);
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 2, new org.joml.Quaterniond(), (level, top) -> {});
            helper.runAfterDelay(5, () -> {
                ItemEntity item = new ItemEntity(space, pos.getX() + 12.5, pos.getY() + 1.0, pos.getZ() + 12.5, new ItemStack(Items.COAL), 0, 0, 0);
                space.addFreshEntity(item);
                boolean plot = BlackHoleLoose.leftAlone(space, item, deck.top());
                boolean open = BlackHoleLoose.leftAlone(space, item, item.position());
                boolean found = com.voidreclaimer.ship.Ships.shipAt(space, BlockPos.containing(deck.top())) == deck.ship();
                VoidReclaimer.LOGGER.info("edge plot: judged in the plot at {} left alone {}, in the open at {} left alone {}, plot's ship found {}",
                        deck.top(), plot, item.position(), open, found);
                item.discard();
                deck.remove(space);
                helper.assertTrue(found, "the deck's spot is not in its plot: " + deck.top());
                helper.assertTrue(plot, "the edge would take an item judged in a ship's plot, at " + deck.top());
                helper.assertTrue(!open, "the edge would leave alone an item in the open, at " + item.position());
                helper.succeed();
            });
        });
    }

    private static BlackHoles.Hole hole(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlackHoles.Hole hole = BlackHoles.nearest(space, new Vec3(Config.SPAWN_X.get() + 0.5, Config.SPAWN_Y.get(), Config.SPAWN_Z.get() + 0.5), 3);
        helper.assertTrue(hole != null, "no black hole within three regions of spawn");
        return hole;
    }
}
