package com.voidreclaimer.gametest.debug;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.debug.DebugReadout;
import com.voidreclaimer.gametest.HeldDecks;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Photo mode's debug facts, on real blocks and entities in deep space. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class DebugReadoutGameTests {
    private DebugReadoutGameTests() {}

    private static final Vec3 ALONG_X = new Vec3(1, 0, 0);

    private static void clear(ServerLevel level, BlockPos from, int length) {
        for (int i = 0; i <= length; i++) {
            level.setBlockAndUpdate(from.offset(i, 0, 0), Blocks.AIR.defaultBlockState());
        }
        level.getEntitiesOfClass(Entity.class, new AABB(from).inflate(length + 2.0), e -> !(e instanceof net.minecraft.world.entity.player.Player))
                .forEach(Entity::discard);
    }

    /**
     * {@code debug use} clicks a block as the player would: with a block in hand a plain use throws the lever, and a sneaking one leaves
     * the lever alone and places the block against it, on the face toward the player.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void debugUseClicksABlockSneakingOrNot(GameTestHelper helper) {
        BlockPos pos = new BlockPos(199_700, 80, 0);
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inLoadedArea(helper, pos, 3, () -> {
            BlockPos lever = pos.above();
            space.setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState());
            space.setBlockAndUpdate(lever, Blocks.LEVER.defaultBlockState()
                    .setValue(net.minecraft.world.level.block.LeverBlock.FACE, net.minecraft.world.level.block.state.properties.AttachFace.FLOOR));
            // East of the lever and level with it, so the face clicked is the east one.
            net.minecraft.server.level.ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, lever.getX() + 3.5, lever.getY() - 1.0, lever.getZ() + 0.5);
            try {
                player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(Items.COBBLESTONE, 2));
                var source = player.createCommandSourceStack().withPermission(net.minecraft.commands.Commands.LEVEL_GAMEMASTERS).withSuppressedOutput();
                String at = lever.getX() + " " + lever.getY() + " " + lever.getZ();
                player.server.getCommands().performPrefixedCommand(source, "void_reclaimer debug use " + at);
                helper.assertTrue(space.getBlockState(lever).getValue(net.minecraft.world.level.block.LeverBlock.POWERED), "a plain debug use did not throw the lever");
                helper.assertTrue(space.getBlockState(lever.east()).isAir(), "a plain debug use placed the block in hand");
                player.server.getCommands().performPrefixedCommand(source, "void_reclaimer debug use " + at + " sneak");
                helper.assertTrue(space.getBlockState(lever).getValue(net.minecraft.world.level.block.LeverBlock.POWERED), "a sneaking debug use threw the lever back");
                helper.assertTrue(space.getBlockState(lever.east()).is(Blocks.COBBLESTONE), "a sneaking debug use did not place the block against the lever's east face: "
                        + space.getBlockState(lever.east()));
                helper.assertTrue(!player.isShiftKeyDown(), "debug use left the player sneaking");
                helper.succeed();
            } finally {
                TestPlayers.remove(player);
            }
        });
    }

    /**
     * {@code debug held} reads a held pig's hold (its ship, face and standing, that it walks, one box, and what it means to do: its
     * speed, push and jump) and says a free one isn't held; the same hold given a big body's yaw reads as parked at it.
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "hold_bodies_on")
    public static void debugHeldReadsAHold(GameTestHelper helper) {
        BlockPos pos = new BlockPos(324_800, 230, 3_000);
        ServerLevel space = TestPlayers.deepSpace(helper);
        com.voidreclaimer.Config.HOLD_BODIES.set(true);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 2, new org.joml.Quaterniond(),
                    (level, top) -> HeldDecks.generatorOn(level, top, BlockPos.ZERO, 8));
            helper.runAfterDelay(5, () -> {
                Entity held = EntityType.PIG.create(space);
                Vec3 at = deck.world(deck.local(1.5, 0.5, 1.5));
                held.moveTo(at.x, at.y, at.z);
                space.addFreshEntity(held);
                Entity free = EntityType.PIG.create(space);
                free.moveTo(at.x + 30, at.y, at.z);
                space.addFreshEntity(free);
                // Why the rule takes or leaves each, read before any pass has run on them (debug-held-why-not): one just set down in the
                // field, which the next pass takes, and one there that rides a boat, which none may take.
                Entity coming = EntityType.PIG.create(space);
                Vec3 there = deck.world(deck.local(-1.5, 0.5, -1.5));
                coming.moveTo(there.x, there.y, there.z);
                space.addFreshEntity(coming);
                Entity boat = EntityType.BOAT.create(space);
                boat.moveTo(there.x, there.y, there.z + 3.0);
                space.addFreshEntity(boat);
                Entity rider = EntityType.PIG.create(space);
                rider.moveTo(there.x, there.y, there.z + 3.0);
                space.addFreshEntity(rider);
                rider.startRiding(boat, true);
                String comingWhy = notTaken(coming);
                String riderWhy = notTaken(rider);
                coming.discard();
                rider.discard();
                boat.discard();
                helper.runAfterDelay(40, () -> {
                    // What it means to do, set just before the read so no tick of its own changes it (n1119c-debug-held-wish).
                    net.minecraft.world.entity.Mob mob = (net.minecraft.world.entity.Mob) held;
                    mob.setSpeed(0.25f);
                    mob.zza = 0.5f;
                    mob.xxa = -0.25f;
                    mob.setJumping(true);
                    List<String> heldLines = com.voidreclaimer.space.hold.HoldReadout.lines(held);
                    List<String> freeLines = com.voidreclaimer.space.hold.HoldReadout.lines(free);
                    VoidReclaimer.LOGGER.info("debug held: {} / {}", heldLines, freeLines);
                    // The same hold as a big body's, parked at a yaw, reads so (p1116-debug-batch); put back before it is released.
                    com.voidreclaimer.space.hold.Hold hold = com.voidreclaimer.space.hold.Holds.of(held);
                    String parked = "";
                    if (hold != null) {
                        hold.yaw = 30f;
                        parked = String.join(" | ", com.voidreclaimer.space.hold.HoldReadout.lines(held));
                        hold.yaw = Float.NaN;
                    }
                    String name = deck.ship().getName();
                    com.voidreclaimer.Config.HOLD_BODIES.set(com.voidreclaimer.Config.HOLD_BODIES.getDefault());
                    com.voidreclaimer.space.hold.Holds.release(held);
                    held.discard();
                    free.discard();
                    deck.remove(space);
                    String all = String.join(" | ", heldLines);
                    helper.assertTrue(all.contains("held by " + name) && all.contains("face up") && all.contains("standing yes"),
                            "debug held did not read the pig's hold: " + heldLines);
                    helper.assertTrue(all.contains("walks: a body of one box, not parked"), "debug held did not say the pig walks: " + heldLines);
                    helper.assertTrue(all.contains("wants: speed 0.250, forward 0.50, sideways -0.25, jumping yes"),
                            "debug held did not say what the held pig means to do: " + heldLines);
                    helper.assertTrue(parked.contains("parked: a big body, yaw 30.0 in its frame"), "debug held did not read a big body's parked yaw: " + parked);
                    helper.assertTrue(freeLines.size() == 2 && freeLines.get(0).endsWith("not held") && freeLines.get(1).equals("  not taken: no field reaches it"),
                            "debug held did not say the free pig isn't held, and why: " + freeLines);
                    helper.assertTrue(comingWhy != null && comingWhy.startsWith("  not taken: a field takes it on the next pass: " + name + ", face up, pull "),
                            "debug held did not say the field takes the pig set down in it: " + comingWhy);
                    helper.assertTrue("  not taken: no field may take it: it rides something".equals(riderWhy), "debug held on the pig in a boat: " + riderWhy);
                    helper.succeed();
                });
            });
        });
    }

    /**
     * {@code debug held waiting} lists a pig waiting for a ship that isn't loaded and how long it has, {@code debug held} says the same
     * of it, {@code debug held forget} ends its wait, and a carried pig's readout names what carries it.
     */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "debug_held_waiting")
    public static void debugHeldListsTheWaitingAndNamesWhatCarries(GameTestHelper helper) {
        BlockPos pos = new BlockPos(325_000, 230, 3_000);
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            net.minecraft.world.entity.Mob pig = EntityType.PIG.create(space);
            pig.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 0f, 0f);
            pig.goalSelector.removeAllGoals(goal -> true);
            java.util.UUID ship = new java.util.UUID(24L, 24L);
            pig.setData(com.voidreclaimer.registry.ModAttachments.SAVED_HOLD, new com.voidreclaimer.space.hold.SavedHold(ship,
                    net.minecraft.core.Direction.UP, 0.08, Vec3.ZERO, Vec3.ZERO, true, true, 0.0, false));
            space.addFreshEntity(pig);
            helper.runAfterDelay(10, () -> {
                List<String> list = com.voidreclaimer.space.hold.HoldReadout.waiting(space);
                List<String> own = com.voidreclaimer.space.hold.HoldReadout.lines(pig);
                boolean forgot = com.voidreclaimer.space.hold.Holds.forgetWait(pig);
                boolean again = com.voidreclaimer.space.hold.Holds.forgetWait(pig);
                List<String> after = com.voidreclaimer.space.hold.HoldReadout.waiting(space);
                boolean kept = pig.hasData(com.voidreclaimer.registry.ModAttachments.SAVED_HOLD);
                pig.getPersistentData().putBoolean(com.voidreclaimer.api.CarriedEntities.FLAG, true);
                List<String> carried = com.voidreclaimer.space.hold.HoldReadout.lines(pig);
                VoidReclaimer.LOGGER.info("debug held waiting: {} / {} / {} / {}", list, own, after, carried);
                pig.discard();
                String mine = list.stream().filter(line -> line.contains(ship.toString())).findFirst().orElse("");
                java.util.regex.Matcher waited = java.util.regex.Pattern.compile("waited (\\d+) ticks, gives up in (\\d+)").matcher(mine);
                helper.assertTrue(waited.find(), "debug held waiting did not list the pig: " + list);
                int ticks = Integer.parseInt(waited.group(1));
                helper.assertTrue(ticks >= 5 && ticks <= 12 && ticks + Integer.parseInt(waited.group(2)) == com.voidreclaimer.space.hold.SavedHold.WAIT_UNLOADED,
                        "after 10 ticks the list says: " + mine);
                helper.assertTrue(own.size() == 1 && own.get(0).contains("waits for ship " + ship) && own.get(0).contains("waited " + ticks + " ticks"),
                        "debug held did not say how long the pig has waited: " + own);
                helper.assertTrue(forgot && !again && !kept, "debug held forget: forgot " + forgot + ", twice " + again + ", saved hold kept " + kept);
                helper.assertTrue(after.stream().noneMatch(line -> line.contains(ship.toString())), "a forgotten pig is still listed: " + after);
                helper.assertTrue(carried.size() == 2 && carried.get(0).contains("not held; carried by flag " + com.voidreclaimer.api.CarriedEntities.FLAG)
                        && carried.get(1).equals("  not taken: no field may take it: another mod carries it (flag " + com.voidreclaimer.api.CarriedEntities.FLAG + ")"),
                        "debug held did not name what carries the pig: " + carried);
                helper.succeed();
            });
        });
    }

    /**
     * {@code debug charge} fills a Gravity Generator in the world and one aboard a deck, whose block is in the deck's plot far from where
     * it flies, and says which was aboard; one out of reach is left as it was.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void debugChargeFillsTheBlocksNearInTheWorldAndAboard(GameTestHelper helper) {
        BlockPos pos = new BlockPos(324_600, 230, 3_000);
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 2, new org.joml.Quaterniond(),
                    (level, top) -> level.setBlockAndUpdate(top, com.voidreclaimer.registry.ModBlocks.GRAVITY_GENERATOR.get().defaultBlockState()));
            BlockPos inWorld = BlockPos.containing(deck.world(deck.local(0.0, 3.0, 0.0)));
            BlockPos farAway = inWorld.offset(20, 0, 0);
            space.setBlockAndUpdate(inWorld, com.voidreclaimer.registry.ModBlocks.GRAVITY_GENERATOR.get().defaultBlockState());
            space.setBlockAndUpdate(farAway, com.voidreclaimer.registry.ModBlocks.GRAVITY_GENERATOR.get().defaultBlockState());
            helper.runAfterDelay(5, () -> {
                var aboard = HeldDecks.generatorAboard(space, deck);
                var charged = com.voidreclaimer.debug.DebugCharge.near(space, Vec3.atCenterOf(inWorld), 8);
                List<String> lines = com.voidreclaimer.debug.DebugCharge.lines(charged, 8, 12);
                VoidReclaimer.LOGGER.info("debug charge: {}", lines);
                var world = (com.voidreclaimer.station.GravityGeneratorBlockEntity) space.getBlockEntity(inWorld);
                var far = (com.voidreclaimer.station.GravityGeneratorBlockEntity) space.getBlockEntity(farAway);
                boolean aboardFull = aboard != null && aboard.energy().getEnergyStored() == aboard.energyCapacity();
                boolean worldFull = world.energy().getEnergyStored() == world.energyCapacity();
                boolean farEmpty = far.energy().getEnergyStored() == 0;
                boolean saysAboard = charged.stream().anyMatch(c -> c.aboard() && aboard != null && c.pos().equals(aboard.getBlockPos()));
                space.setBlockAndUpdate(inWorld, Blocks.AIR.defaultBlockState());
                space.setBlockAndUpdate(farAway, Blocks.AIR.defaultBlockState());
                deck.remove(space);
                helper.assertTrue(worldFull && aboardFull && farEmpty && saysAboard && charged.size() == 2, "debug charge did not fill the two near generators only: " + lines);
                helper.succeed();
            });
        });
    }

    /** {@code debug charge} fills a Jump Drive at once, though it takes only its charge rate a tick from any source. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void debugChargeFillsAJumpDriveAtOnce(GameTestHelper helper) {
        BlockPos pos = new BlockPos(324_600, 230, 3_400);
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            space.setBlockAndUpdate(pos, com.voidreclaimer.registry.ModBlocks.JUMP_DRIVE.get().defaultBlockState());
            var drive = (com.voidreclaimer.ship.jump.JumpDriveBlockEntity) space.getBlockEntity(pos);
            List<String> lines = com.voidreclaimer.debug.DebugCharge.lines(com.voidreclaimer.debug.DebugCharge.near(space, Vec3.atCenterOf(pos), 8), 8, 12);
            long stored = drive.stored();
            long capacity = drive.capacity();
            space.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
            helper.assertTrue(capacity > drive.chargeRate() && stored == capacity, "the Jump Drive holds " + stored + " of " + capacity + " FE: " + lines);
            helper.succeed();
        });
    }

    /** {@code debug sit} takes the Helm nearest the player, whichever of two ships in reach that is. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void debugSitTakesTheNearestHelm(GameTestHelper helper) {
        BlockPos pos = new BlockPos(324_600, 230, 3_800);
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 3, () -> {
            java.util.function.BiConsumer<ServerLevel, BlockPos> helm = (level, top) -> level.setBlockAndUpdate(top,
                    com.voidreclaimer.registry.ModBlocks.HELM.get().defaultBlockState());
            HeldDecks.Deck one = HeldDecks.build(space, pos, 2, new org.joml.Quaterniond(), helm);
            HeldDecks.Deck two = HeldDecks.build(space, pos.offset(24, 0, 0), 2, new org.joml.Quaterniond(), helm);
            helper.runAfterDelay(5, () -> {
                List<String> wrong = new java.util.ArrayList<>();
                for (HeldDecks.Deck near : List.of(one, two)) {
                    Vec3 beside = near.world(near.local(0.0, 4.0, 0.0));
                    net.minecraft.server.level.ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, beside.x, beside.y, beside.z);
                    boolean sat = com.voidreclaimer.ship.HelmSeats.sitNearest(player, 64.0);
                    boolean right = player.getVehicle() instanceof com.voidreclaimer.ship.HelmSeat seat
                            && com.voidreclaimer.ship.Ships.shipAt(space, seat.helmPos()) == near.ship();
                    if (!sat || !right) {
                        wrong.add((near == one ? "beside the first ship: " : "beside the second ship: ") + (sat ? "at the other's Helm" : "no Helm found"));
                    }
                    player.stopRiding();
                    TestPlayers.remove(player);
                }
                one.remove(space);
                two.remove(space);
                helper.assertTrue(wrong.isEmpty(), "debug sit took the wrong Helm: " + wrong);
                helper.succeed();
            });
        });
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void theReadoutNamesTheFirstBlockAlongTheViewWithItsContents(GameTestHelper helper) {
        BlockPos origin = new BlockPos(93_000, 300, 0);
        TestAreas.inLoadedArea(helper, origin, 12, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            clear(space, origin, 10);
            BlockPos chestPos = origin.offset(5, 0, 0);
            space.setBlockAndUpdate(chestPos, Blocks.CHEST.defaultBlockState());
            ((ChestBlockEntity) space.getBlockEntity(chestPos)).setItem(0, new ItemStack(Items.STONE, 3));
            space.setBlockAndUpdate(origin.offset(8, 0, 0), Blocks.STONE.defaultBlockState());

            Vec3 eye = Vec3.atCenterOf(origin);
            DebugReadout.Target target = DebugReadout.target(space, eye, ALONG_X);
            helper.assertTrue(chestPos.equals(target.pos()), "the first block along the view, not the one behind it: " + target.pos());
            List<String> lines = DebugReadout.lines(space, eye, ALONG_X, null);
            helper.assertTrue(lines.get(0).startsWith("Block minecraft:chest at "), lines.get(0));
            helper.assertTrue(lines.contains("  items 1 of 27 slots used"), "the inventory: " + lines);
            // A growing chest says how many of its slots are open.
            BlockPos corePos = origin.offset(5, 3, 0);
            space.setBlockAndUpdate(corePos, com.voidreclaimer.registry.ModBlocks.STATION_CORE.get().defaultBlockState());
            ((net.minecraft.world.Container) space.getBlockEntity(corePos)).setItem(1, new ItemStack(Items.STONE, 3));
            List<String> grown = DebugReadout.lines(space, Vec3.atCenterOf(origin.above(3)), ALONG_X, null);
            ((net.minecraft.world.Clearable) space.getBlockEntity(corePos)).clearContent();
            space.removeBlock(corePos, false);
            helper.assertTrue(grown.contains("  items 1 of 16 open slots used, 512 in all"), "a growing chest's inventory: " + grown);
            helper.assertTrue(lines.stream().anyMatch(line -> line.startsWith("  data ") && line.contains("minecraft:stone")),
                    "the saved data, read from the server's block entity: " + lines);
            helper.assertTrue(lines.stream().anyMatch(line -> line.startsWith("Place void_reclaimer:deep_space")), "the place: " + lines);
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void anEntityInFrontOfABlockIsWhatTheReadoutSees(GameTestHelper helper) {
        BlockPos origin = new BlockPos(93_100, 300, 0);
        TestAreas.inEntityTickingArea(helper, origin, 12, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            clear(space, origin, 10);
            space.setBlockAndUpdate(origin.offset(8, 0, 0), Blocks.STONE.defaultBlockState());
            Entity stand = EntityType.ARMOR_STAND.create(space);
            stand.setNoGravity(true);
            stand.setPos(origin.getX() + 4.5, origin.getY() - 0.4, origin.getZ() + 0.5);
            space.addFreshEntity(stand);
            Vec3 eye = Vec3.atCenterOf(origin);
            DebugReadout.Target target = DebugReadout.target(space, eye, ALONG_X);
            helper.assertTrue(target.entity() == stand, "the armour stand is nearer than the stone: " + target);
            List<String> lines = DebugReadout.lines(space, eye, ALONG_X, null);
            helper.assertTrue(lines.get(0).startsWith("Entity minecraft:armor_stand"), lines.get(0));
            stand.discard();
            helper.succeed();
        });
    }

    /**
     * Looking down at a ship's deck: the block is read with its ship and its real distance, and an entity between the eye and the deck is
     * still found. A ship's block is hit in its plot, far from the world; the distance was millions and the entity search spanned to the
     * plot, which Sable refused.
     */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aShipsBlockIsReadWhereTheShipIs(GameTestHelper helper) {
        BlockPos origin = new BlockPos(93_400, 300, 0);
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inEntityTickingArea(helper, space, origin, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, origin, 3, new org.joml.Quaterniond(), (level, top) -> {});
            helper.runAfterDelay(5, () -> {
                Vec3 eye = deck.world(deck.local(0.25, 4.0, 0.25));
                Vec3 down = new Vec3(0, -1, 0);
                DebugReadout.Target target = DebugReadout.target(space, eye, down);
                helper.assertTrue(target.pos() != null && com.voidreclaimer.ship.Ships.shipAt(space, target.pos()) == deck.ship(),
                        "the deck's block, in its plot: " + target);
                helper.assertTrue(Math.abs(target.distance() - 4.0) <= 0.05, "the deck is 4 below the eye, not " + target.distance());
                List<String> lines = DebugReadout.lines(space, eye, down, null);
                helper.assertTrue(lines.get(0).contains(" on ship " + deck.ship().getName() + " (4.0 away)"), lines.get(0));
                Entity stand = EntityType.ARMOR_STAND.create(space);
                stand.setNoGravity(true);
                stand.setPos(eye.x, eye.y - 3.0, eye.z);
                space.addFreshEntity(stand);
                DebugReadout.Target seen = DebugReadout.target(space, eye, down);
                stand.discard();
                deck.remove(space);
                helper.assertTrue(seen.entity() == stand, "the armour stand between the eye and the deck: " + seen);
                helper.succeed();
            });
        });
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void emptySpaceSaysSoAndStillDescribesThePlace(GameTestHelper helper) {
        BlockPos origin = new BlockPos(93_200, 300, 0);
        TestAreas.inLoadedArea(helper, origin, 12, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            Vec3 eye = Vec3.atCenterOf(origin);
            DebugReadout.Target target = DebugReadout.target(space, eye, new Vec3(0, 1, 0));
            helper.assertTrue(target.pos() == null && target.entity() == null, "nothing above: " + target);
            List<String> lines = DebugReadout.lines(space, eye, new Vec3(0, 1, 0), null);
            helper.assertTrue(lines.get(0).startsWith("Nothing within "), lines.get(0));
            helper.assertTrue(lines.size() > 2, "the place's lines still come: " + lines);
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void theLogisticsOverlayShowsADronesJobRouteAndHeading(GameTestHelper helper) {
        BlockPos origin = new BlockPos(93_300, 300, 0);
        TestAreas.inEntityTickingArea(helper, origin, 12, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            clear(space, origin, 10);
            BlockPos from = origin.offset(2, 0, 0);
            BlockPos to = origin.offset(8, 0, 0);
            space.setBlockAndUpdate(from, Blocks.CHEST.defaultBlockState());
            space.setBlockAndUpdate(to, Blocks.CHEST.defaultBlockState());
            var drone = com.voidreclaimer.helper.HelperDrone.spawn(space, Vec3.atCenterOf(origin.above(3)),
                    new com.voidreclaimer.helper.HelperLinks(java.util.Optional.of(from), java.util.Optional.of(to)), null);
            helper.runAfterDelay(3, () -> {
                var shapes = new com.voidreclaimer.debug.DebugShapes();
                var facts = new java.util.ArrayList<String>();
                com.voidreclaimer.debug.LogisticsOverlay.add(space, Vec3.atCenterOf(origin), 32.0, shapes, facts);
                helper.assertTrue(facts.stream().anyMatch(fact -> fact.startsWith("Drone ferrying, ")), "the job: " + facts);
                helper.assertTrue(shapes.lines().stream().anyMatch(line -> line.colour() == com.voidreclaimer.debug.LogisticsOverlay.ROUTE
                        && line.from().equals(Vec3.atCenterOf(from)) && line.to().equals(Vec3.atCenterOf(to))), "the route between its chests");
                helper.assertTrue(shapes.lines().stream().anyMatch(line -> line.colour() == com.voidreclaimer.debug.LogisticsOverlay.HEADING), "where it is heading");
                drone.discard();
                helper.succeed();
            });
        });
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void theLogisticsOverlayListsAStoppedMachine(GameTestHelper helper) {
        BlockPos origin = new BlockPos(93_400, 300, 600);
        TestAreas.inLoadedArea(helper, origin, 4, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            space.setBlockAndUpdate(origin, com.simibubi.create.AllBlocks.SHAFT.get().defaultBlockState());
            var shapes = new com.voidreclaimer.debug.DebugShapes();
            var facts = new java.util.ArrayList<String>();
            com.voidreclaimer.debug.LogisticsOverlay.add(space, Vec3.atCenterOf(origin), 32.0, shapes, facts);
            helper.assertTrue(facts.contains("Machine at " + origin.toShortString() + ": 0 rpm"), "the stopped shaft: " + facts);
            helper.assertTrue(shapes.texts().stream().anyMatch(text -> text.colour() == com.voidreclaimer.debug.LogisticsOverlay.STOPPED), "no label");
            helper.succeed();
        });
    }

    /** {@code debug held}'s "not taken" line for {@code entity}, or null. */
    private static String notTaken(Entity entity) {
        return com.voidreclaimer.space.hold.HoldReadout.lines(entity).stream().filter(line -> line.startsWith("  not taken: ")).findFirst().orElse(null);
    }

    /**
     * {@code debug held} says when a held body's feet are in a ladder in its frame, and whether it climbs it (known issue L38): a pig held
     * to the world's blocks with its up the world's climbs a ladder facing west, held with its up east the same ladder lies flat on a wall
     * of its frame and it does not, and off the ladder the readout has no ladder line.
     */
    @GameTest(template = "empty", timeoutTicks = 100, batch = "debug_held_ladder")
    public static void debugHeldSaysWhetherABodyClimbsTheLadderAtItsFeet(GameTestHelper helper) {
        BlockPos pos = new BlockPos(494_000, 230, 3_000);
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            space.setBlock(pos.east(), Blocks.IRON_BLOCK.defaultBlockState(), 3);
            space.setBlock(pos, Blocks.LADDER.defaultBlockState().setValue(net.minecraft.world.level.block.LadderBlock.FACING, net.minecraft.core.Direction.WEST), 3);
            net.minecraft.world.entity.Mob pig = EntityType.PIG.create(space);
            pig.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 0f, 0f);
            pig.goalSelector.removeAllGoals(goal -> true);
            space.addFreshEntity(pig);
            helper.runAfterDelay(2, () -> {
                String upright = ladderLine(pig, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, net.minecraft.core.Direction.UP);
                String flat = ladderLine(pig, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, net.minecraft.core.Direction.EAST);
                String off = ladderLine(pig, pos.getX() - 1.5, pos.getY(), pos.getZ() + 0.5, net.minecraft.core.Direction.UP);
                VoidReclaimer.LOGGER.info("debug held ladder: {} / {} / {}", upright, flat, off);
                pig.discard();
                space.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                space.setBlock(pos.east(), Blocks.AIR.defaultBlockState(), 3);
                String at = "minecraft:ladder at " + pos.getX() + " " + pos.getY() + " " + pos.getZ() + ", facing west: ";
                helper.assertTrue(upright != null && upright.endsWith(at + "it climbs it"), "held upright on the ladder: " + upright);
                helper.assertTrue(flat != null && flat.endsWith(at + "no climb: it lies flat on a floor or ceiling of its frame (up is east)"),
                        "held with its up east on the ladder: " + flat);
                helper.assertTrue(off == null, "off the ladder: " + off);
                helper.succeed();
            });
        });
    }

    /** Holds {@code entity} to the world's blocks at {@code x y z} with its up {@code up}, and gives its readout's ladder line, or null. */
    private static String ladderLine(Entity entity, double x, double y, double z, net.minecraft.core.Direction up) {
        entity.moveTo(x, y, z, 0f, 0f);
        com.voidreclaimer.space.hold.Holds.holdInWorld(entity, up, 0.08, com.voidreclaimer.space.hold.HoldRule.axis(up));
        String line = com.voidreclaimer.space.hold.HoldReadout.lines(entity).stream().filter(text -> text.startsWith("  on a ladder in its frame: "))
                .findFirst().orElse(null);
        com.voidreclaimer.space.hold.Holds.release(entity);
        return line;
    }

    /**
     * A crash report names the build (n1201c-debug-commit): the mod adds one line to FML's crash report callables, read by the crash
     * report's system details; a GameTest run, from the classes folders, says "dev" as its commit.
     */
    @GameTest(template = "empty")
    public static void aCrashReportNamesTheBuild(GameTestHelper helper) {
        List<net.neoforged.fml.ISystemReportExtender> lines = net.neoforged.fml.CrashReportCallables.allCrashCallables().stream()
                .filter(one -> com.voidreclaimer.BuildStamp.CRASH_LABEL.equals(one.getLabel())).toList();
        helper.assertTrue(lines.size() == 1, "a crash report has " + lines.size() + " lines labelled " + com.voidreclaimer.BuildStamp.CRASH_LABEL);
        String version = net.neoforged.fml.ModList.get().getModContainerById(VoidReclaimer.MOD_ID).orElseThrow().getModInfo().getVersion().toString();
        String said = lines.get(0).get();
        helper.assertTrue(lines.get(0).isActive() && said.equals(com.voidreclaimer.BuildStamp.crashLine(version, com.voidreclaimer.BuildStamp.DEV)),
                "a crash report's build line says \"" + said + "\", not version " + version + " and commit " + com.voidreclaimer.BuildStamp.DEV);
        helper.succeed();
    }
}
