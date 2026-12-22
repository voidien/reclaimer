package com.voidreclaimer.gametest.control;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.helper.Ferry;
import com.voidreclaimer.helper.HelperDrone;
import com.voidreclaimer.helper.HelperDroneItem;
import com.voidreclaimer.helper.HelperLinks;
import com.voidreclaimer.helper.HelperStatus;
import com.voidreclaimer.launch.LaunchComplex;
import com.voidreclaimer.launch.LaunchControllerBlockEntity;
import com.voidreclaimer.launch.LaunchPad;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.registry.ModDataComponents;
import com.voidreclaimer.registry.ModItems;
import com.voidreclaimer.registry.ModMaterials;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;

/** Helper drones ferrying items. Each test has its own chunk; drones tick on their own once the chunk ticks entities. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class HelperDroneGameTests {
    private HelperDroneGameTests() {}

    private static final int Y = 80;

    /** A fresh, empty chest: the world persists between runs, and setting a chest over a chest keeps the old contents. */
    private static ChestBlockEntity chest(ServerLevel level, BlockPos pos) {
        level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
        level.setBlock(pos, Blocks.CHEST.defaultBlockState(), 3);
        return (ChestBlockEntity) level.getBlockEntity(pos);
    }

    private static int count(ServerLevel level, BlockPos pos, net.minecraft.world.item.Item item) {
        IItemHandler handler = level.getCapability(Capabilities.ItemHandler.BLOCK, pos, null);
        int total = 0;
        for (int i = 0; handler != null && i < handler.getSlots(); i++) {
            ItemStack stack = handler.getStackInSlot(i);
            if (stack.is(item)) {
                total += stack.getCount();
            }
        }
        return total;
    }

    private static void removeDrones(ServerLevel level, BlockPos around) {
        level.getEntitiesOfClass(HelperDrone.class, new AABB(around).inflate(40)).forEach(HelperDrone::discard);
        level.getEntitiesOfClass(ItemEntity.class, new AABB(around).inflate(40)).forEach(ItemEntity::discard);
    }

    /**
     * A drone reads an inventory only in a loaded chunk: one in a chunk that is not loaded is none, and looking does not load the chunk,
     * which reading the block would do, or generate it (helper/CLAUDE.md).
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aDroneReadsNoInventoryInAChunkThatIsNotLoaded(GameTestHelper helper) {
        BlockPos pos = new BlockPos(90_900, Y, 0);
        TestAreas.inLoadedArea(helper, pos, 1, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            chest(level, pos);
            helper.assertTrue(HelperDrone.inventoryAt(level, pos) != null, "a chest in a loaded chunk is no inventory");
            // Far from every other test, so nothing else holds its chunk.
            BlockPos far = new BlockPos(90_900, Y, 56_000);
            int chunkX = far.getX() >> 4;
            int chunkZ = far.getZ() >> 4;
            helper.assertFalse(level.getChunkSource().hasChunk(chunkX, chunkZ), "the far chunk was loaded before the drone looked");
            helper.assertTrue(HelperDrone.inventoryAt(level, far) == null, "a chunk that is not loaded has an inventory");
            helper.assertFalse(level.getChunkSource().hasChunk(chunkX, chunkZ), "looking for an inventory loaded the chunk");
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 900)
    public static void aDroneFerriesItemsBetweenTwoChests(GameTestHelper helper) {
        BlockPos pos = new BlockPos(90_000, Y, 0);
        TestAreas.inEntityTickingArea(helper, pos, 4, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            removeDrones(level, pos);
            BlockPos a = pos, b = pos.east(6);
            chest(level, a).setItem(0, new ItemStack(Items.STONE, 20));
            chest(level, b);
            HelperDrone drone = HelperDrone.spawn(level, Vec3.atCenterOf(pos.east(3)).add(0, 2, 0), HelperLinks.EMPTY.withSource(a).withDestination(b), null);
            helper.assertTrue(drone.phase() == Ferry.Phase.TO_SOURCE, "a linked drone starts for its source: " + drone.phase());
            // 6 blocks each way at 0.35 blocks a tick, 16 then 4 stones: two round trips take well under 200 ticks.
            helper.runAfterDelay(200, () -> {
                helper.assertTrue(count(level, b, Items.STONE) == 20, "stones delivered: " + count(level, b, Items.STONE));
                helper.assertTrue(count(level, a, Items.STONE) == 0, "stones left behind: " + count(level, a, Items.STONE));
                helper.assertTrue(drone.carried().isEmpty(), "the drone kept " + drone.carried());
                helper.assertTrue(drone.phase() == Ferry.Phase.WAITING || drone.phase() == Ferry.Phase.TO_SOURCE, "after the job: " + drone.phase());
                removeDrones(level, pos);
                helper.succeed();
            });
        });
    }

    /**
     * A drone ferries into a Station Anchor's chest and out of it: it reaches the chest through the Anchor's item capability, as a
     * hopper does (the Anchor's chest, A2). An Anchor in the world has its starting slots, and 20 stones fit one.
     */
    @GameTest(template = "empty", timeoutTicks = 900)
    public static void aDroneFerriesIntoAndOutOfAStationAnchorsChest(GameTestHelper helper) {
        BlockPos pos = new BlockPos(90_300, Y, 0);
        TestAreas.inEntityTickingArea(helper, pos, 4, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            removeDrones(level, pos);
            BlockPos a = pos, anchor = pos.east(6), c = pos.east(12);
            chest(level, a).setItem(0, new ItemStack(Items.STONE, 20));
            level.setBlock(anchor, Blocks.AIR.defaultBlockState(), 3);
            level.setBlock(anchor, com.voidreclaimer.registry.ModBlocks.STATION_ANCHOR.get().defaultBlockState(), 3);
            chest(level, c);
            HelperDrone in = HelperDrone.spawn(level, Vec3.atCenterOf(pos.east(3)).add(0, 2, 0), HelperLinks.EMPTY.withSource(a).withDestination(anchor), null);
            // 6 blocks each way at 0.35 blocks a tick, 16 then 4 stones: two round trips take well under 200 ticks.
            helper.runAfterDelay(200, () -> {
                int delivered = count(level, anchor, Items.STONE);
                int behind = count(level, a, Items.STONE);
                in.discard();
                HelperDrone out = HelperDrone.spawn(level, Vec3.atCenterOf(pos.east(9)).add(0, 2, 0), HelperLinks.EMPTY.withSource(anchor).withDestination(c), null);
                helper.runAfterDelay(200, () -> {
                    int fetched = count(level, c, Items.STONE);
                    int left = count(level, anchor, Items.STONE);
                    boolean empty = out.carried().isEmpty();
                    removeDrones(level, pos);
                    level.setBlock(anchor, Blocks.AIR.defaultBlockState(), 3);
                    removeDrones(level, pos);
                    String facts = "into the Anchor " + delivered + " (left in the chest " + behind + "), out to the chest " + fetched + " (left in the Anchor " + left
                            + ", the drone empty " + empty + ")";
                    helper.assertTrue(delivered == 20 && behind == 0, "a drone did not fill the Anchor's chest: " + facts);
                    helper.assertTrue(fetched == 20 && left == 0 && empty, "a drone did not empty the Anchor's chest: " + facts);
                    helper.succeed();
                });
            });
        });
    }

    @GameTest(template = "empty", timeoutTicks = 900)
    public static void aDroneWithoutBothLinksIdlesWhereItIs(GameTestHelper helper) {
        BlockPos pos = new BlockPos(90_100, Y, 0);
        TestAreas.inEntityTickingArea(helper, pos, 4, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            removeDrones(level, pos);
            chest(level, pos).setItem(0, new ItemStack(Items.STONE, 5));
            Vec3 where = Vec3.atCenterOf(pos.east(3)).add(0, 2, 0);
            HelperDrone drone = HelperDrone.spawn(level, where, HelperLinks.EMPTY.withSource(pos), null);
            helper.assertTrue(drone.phase() == Ferry.Phase.IDLE, "half-linked drone: " + drone.phase());
            helper.runAfterDelay(40, () -> {
                helper.assertTrue(drone.position().distanceTo(where) < 0.01, "an idle drone moved to " + drone.position());
                helper.assertTrue(count(level, pos, Items.STONE) == 5, "an idle drone took stones");
                removeDrones(level, pos);
                helper.succeed();
            });
        });
    }

    /**
     * i118: a carried stack that can't be read (a gone mod's item) is kept as saved and written back as it was. The drone counts as
     * loaded, so it takes nothing from its source; taken back as an item the stack rides on it, and set down again the drone carries it.
     * Once it reads, it is an item again.
     */
    @GameTest(template = "empty", timeoutTicks = 900)
    public static void aCargoThatCannotBeReadIsKeptAsSaved(GameTestHelper helper) {
        BlockPos pos = new BlockPos(90_800, Y, 0);
        TestAreas.inEntityTickingArea(helper, pos, 4, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            removeDrones(level, pos);
            BlockPos a = pos, b = pos.east(6);
            chest(level, a).setItem(0, new ItemStack(Items.STONE, 20));
            chest(level, b);
            net.minecraft.nbt.CompoundTag gone = com.voidreclaimer.debug.UnreadReadout.unreadableItem(false);
            HelperDrone drone = HelperDrone.spawn(level, Vec3.atCenterOf(pos.east(3)).add(0, 2, 0), HelperLinks.EMPTY.withSource(a).withDestination(b), null);
            net.minecraft.nbt.CompoundTag saved = drone.saveWithoutId(new net.minecraft.nbt.CompoundTag());
            saved.put("carried", gone.copy());
            drone.load(saved);
            helper.assertTrue(drone.carried().isEmpty() && drone.unreadCargo().filter(gone::equals).isPresent(),
                    "it read as " + drone.carried() + " and " + drone.unreadCargo());
            net.minecraft.nbt.CompoundTag again = drone.saveWithoutId(new net.minecraft.nbt.CompoundTag());
            helper.assertTrue(gone.equals(again.getCompound("carried")), "it was written back as " + again.get("carried"));
            // 6 blocks each way at 0.35 blocks a tick: a drone that took from its source would have done it well inside 200 ticks.
            helper.runAfterDelay(200, () -> {
                helper.assertTrue(count(level, a, Items.STONE) == 20, "it took " + (20 - count(level, a, Items.STONE)) + " stones beside what it can't read");
                helper.assertTrue(drone.unreadCargo().filter(gone::equals).isPresent(), "it lost what it can't read: " + drone.unreadCargo());
                ItemStack item = drone.toItem();
                var cargo = item.get(ModDataComponents.HELPER_CARGO.get());
                helper.assertTrue(cargo != null && gone.equals(cargo.copyTag()), "its item holds " + cargo);
                removeDrones(level, pos);
                ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 4, pos.getZ() + 0.5);
                player.setShiftKeyDown(false);
                player.setItemInHand(InteractionHand.MAIN_HAND, item);
                item.use(level, player, InteractionHand.MAIN_HAND);
                var set = level.getEntitiesOfClass(HelperDrone.class, new AABB(player.blockPosition()).inflate(8));
                helper.assertTrue(set.size() == 1 && set.get(0).unreadCargo().filter(gone::equals).isPresent(),
                        "set down, it carries " + set.stream().map(each -> each.unreadCargo().toString()).toList());
                set.get(0).setCargo((net.minecraft.nbt.CompoundTag) new ItemStack(Items.STONE, 3).save(level.registryAccess()));
                helper.assertTrue(set.get(0).carried().is(Items.STONE) && set.get(0).carried().getCount() == 3 && set.get(0).unreadCargo().isEmpty(),
                        "a stack that reads came back as " + set.get(0).carried());
                removeDrones(level, pos);
                player.discard();
                helper.succeed();
            });
        });
    }

    /**
     * The owner's answer of 2026-11-13: links are positions, so links made in another dimension are not used here. A new link starts the job
     * over (and says so), links with no dimension (saved before it) are taken as this one's, and a drone item whose links are in another
     * dimension is not released.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void linksInAnotherDimensionAreDroppedByALinkAndNeverReleased(GameTestHelper helper) {
        BlockPos pos = new BlockPos(90_950, Y, 0);
        TestAreas.inEntityTickingArea(helper, pos, 4, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            removeDrones(level, pos);
            BlockPos a = pos, b = pos.east(3);
            chest(level, a);
            chest(level, b);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY(), pos.getZ() + 3.5);
            player.setShiftKeyDown(true);
            // A source made in another dimension: a chest here starts over as the source, in this dimension.
            ItemStack item = new ItemStack(ModItems.HELPER_DRONE.get());
            item.set(ModDataComponents.HELPER_LINKS.get(), HelperLinks.EMPTY.withSource(pos.south(9)).madeIn(net.minecraft.world.level.Level.OVERWORLD));
            player.setItemInHand(InteractionHand.MAIN_HAND, item);
            useOn(level, player, item, a);
            HelperLinks links = HelperDroneItem.links(item);
            helper.assertTrue(links.source().equals(Optional.of(a)) && links.destination().isEmpty(), "the other dimension's source stayed: " + links);
            helper.assertTrue(links.dimension().equals(Optional.of(com.voidreclaimer.space.ModDimensions.DEEP_SPACE)), "no dimension was kept: " + links);
            // Then a chest in the same dimension is its destination.
            useOn(level, player, item, b);
            links = HelperDroneItem.links(item);
            helper.assertTrue(links.complete() && links.destination().equals(Optional.of(b)), "the destination was not set: " + links);
            // Links saved before the dimension was kept have none: they are taken as this one's, and a link gives them one.
            item.set(ModDataComponents.HELPER_LINKS.get(), HelperLinks.EMPTY.withSource(a));
            useOn(level, player, item, b);
            links = HelperDroneItem.links(item);
            helper.assertTrue(links.complete() && links.dimension().equals(Optional.of(com.voidreclaimer.space.ModDimensions.DEEP_SPACE)), "an old link was not taken: " + links);
            // Complete links made in another dimension: not released here, and the item is kept.
            player.setShiftKeyDown(false);
            item.set(ModDataComponents.HELPER_LINKS.get(), HelperLinks.EMPTY.withSource(a).withDestination(b).madeIn(net.minecraft.world.level.Level.OVERWORLD));
            item.getItem().use(level, player, InteractionHand.MAIN_HAND);
            helper.assertTrue(level.getEntitiesOfClass(HelperDrone.class, new AABB(pos).inflate(40)).isEmpty(), "a drone with links in another dimension was released");
            helper.assertTrue(item.getCount() == 1, "the item was spent");
            // The same links made here are released, and spend the item.
            item.set(ModDataComponents.HELPER_LINKS.get(), HelperLinks.EMPTY.withSource(a).withDestination(b).madeIn(com.voidreclaimer.space.ModDimensions.DEEP_SPACE));
            item.getItem().use(level, player, InteractionHand.MAIN_HAND);
            helper.assertTrue(level.getEntitiesOfClass(HelperDrone.class, new AABB(pos).inflate(40)).size() == 1, "the drone was not released");
            helper.assertTrue(item.isEmpty(), "the item was kept");
            removeDrones(level, pos);
            player.discard();
            helper.succeed();
        });
    }

    /**
     * One press links one block, however long it is held: the client uses the block again every 4 ticks, which made a chest the source and
     * the destination both, and started the job over on a destination. A new press on the source keeps it the source alone; a new press on
     * a block of a finished pair starts over with it, as before.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aHeldPressLinksABlockOnceAndNeverToItself(GameTestHelper helper) {
        BlockPos pos = new BlockPos(91_450, Y, 0);
        TestAreas.inEntityTickingArea(helper, pos, 4, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            BlockPos a = pos, b = pos.east(3);
            chest(level, a);
            chest(level, b);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY(), pos.getZ() + 3.5);
            player.setShiftKeyDown(true);
            ItemStack item = new ItemStack(ModItems.HELPER_DRONE.get());
            player.setItemInHand(InteractionHand.MAIN_HAND, item);
            HelperLinks sourceOnly = HelperLinks.EMPTY.withSource(a).madeIn(com.voidreclaimer.space.ModDimensions.DEEP_SPACE);
            HelperLinks pair = sourceOnly.withDestination(b);
            for (int held = 0; held <= 12; held += 4) {
                helper.runAfterDelay(held, () -> {
                    useOn(level, player, item, a);
                    helper.assertTrue(HelperDroneItem.links(item).equals(sourceOnly), "a press held on the source linked " + HelperDroneItem.links(item));
                });
                helper.runAfterDelay(60 + held, () -> {
                    useOn(level, player, item, b);
                    helper.assertTrue(HelperDroneItem.links(item).equals(pair), "a press held on the destination linked " + HelperDroneItem.links(item));
                });
            }
            helper.runAfterDelay(40, () -> {
                useOn(level, player, item, a);
                helper.assertTrue(HelperDroneItem.links(item).equals(sourceOnly), "a second press on the source linked " + HelperDroneItem.links(item));
            });
            helper.runAfterDelay(100, () -> {
                useOn(level, player, item, b);
                HelperLinks links = HelperDroneItem.links(item);
                helper.assertTrue(links.source().equals(Optional.of(b)) && links.destination().isEmpty(), "a new press on a finished pair linked " + links);
                player.discard();
                helper.succeed();
            });
        });
    }

    /**
     * The press that takes a drone back links nothing while it is held: the item lands in the empty hand that took it, and the same press
     * used it in the air 4 ticks later, which made a ferry a collector where the player stood. A new press sets the collect point.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aPressHeldAfterTakingADroneBackKeepsItsLinks(GameTestHelper helper) {
        BlockPos pos = new BlockPos(91_500, Y, 0);
        TestAreas.inEntityTickingArea(helper, pos, 4, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            removeDrones(level, pos);
            chest(level, pos.north(2));
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
            HelperLinks links = HelperLinks.EMPTY.withSource(pos.north(2)).withDestination(pos.south(2)).madeIn(com.voidreclaimer.space.ModDimensions.DEEP_SPACE);
            HelperDrone drone = HelperDrone.spawn(level, Vec3.atCenterOf(pos.east(1)), links, player.getUUID());
            player.getInventory().clearContent();
            player.setShiftKeyDown(true);
            drone.interact(player, InteractionHand.MAIN_HAND);
            ItemStack item = player.getMainHandItem();
            helper.assertTrue(item.is(ModItems.HELPER_DRONE.get()) && HelperDroneItem.links(item).equals(links), "the hand that took the drone back holds " + item);
            for (int held = 4; held <= 12; held += 4) {
                helper.runAfterDelay(held, () -> {
                    item.getItem().use(level, player, InteractionHand.MAIN_HAND);
                    helper.assertTrue(HelperDroneItem.links(item).equals(links), "the held press, in the air, linked " + HelperDroneItem.links(item));
                });
            }
            helper.runAfterDelay(16, () -> {
                useOn(level, player, item, pos.north(2));
                helper.assertTrue(HelperDroneItem.links(item).equals(links), "the held press, on a chest, linked " + HelperDroneItem.links(item));
            });
            helper.runAfterDelay(40, () -> {
                item.getItem().use(level, player, InteractionHand.MAIN_HAND);
                helper.assertTrue(HelperDroneItem.links(item).collecting(), "a new press in the air set no collect point: " + HelperDroneItem.links(item));
                player.discard();
                helper.succeed();
            });
        });
    }

    private static void useOn(ServerLevel level, net.minecraft.world.entity.player.Player player, ItemStack item, BlockPos on) {
        HelperDroneItem drone = (HelperDroneItem) item.getItem();
        drone.useOn(new net.minecraft.world.item.context.UseOnContext(level, player, InteractionHand.MAIN_HAND, item,
                new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(on), Direction.UP, on, false)));
    }

    /** The drones that {@code around} holds, after a release: the one a test is looking at. */
    private static HelperDrone onlyDrone(GameTestHelper helper, ServerLevel level, BlockPos around) {
        var drones = level.getEntitiesOfClass(HelperDrone.class, new AABB(around).inflate(40));
        helper.assertTrue(drones.size() == 1, "expected one released drone, found " + drones.size());
        return drones.get(0);
    }

    /**
     * The Known Issue Calls page, 2026-11-19 ({@code n1118g-drone-deployer}): a drone a Create Deployer releases belongs to whoever placed
     * the Deployer, and when the Deployer does not know who that was, to the nearest real player. A player who is not the placer stands
     * nearer than anyone else, so a drone given to the nearest player instead of the placer fails the first release.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aDroneACreateDeployerReleasesIsItsPlacersElseTheNearestPlayers(GameTestHelper helper) {
        BlockPos pos = new BlockPos(91_200, Y, 0);
        TestAreas.inEntityTickingArea(helper, pos, 4, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            removeDrones(level, pos);
            ServerPlayer near = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
            java.util.UUID placer = java.util.UUID.randomUUID();
            BlockPos on = pos.south(2);

            ItemStack item = new ItemStack(ModItems.HELPER_DRONE.get());
            useOn(level, new com.simibubi.create.content.kinetics.deployer.DeployerFakePlayer(level, placer), item, on);
            helper.assertTrue(item.isEmpty(), "the Deployer's drone item was kept");
            HelperDrone placed = onlyDrone(helper, level, pos);
            helper.assertTrue(placer.equals(placed.owner()), "a Deployer that knows its placer released a drone owned by " + placed.owner());
            removeDrones(level, pos);

            item = new ItemStack(ModItems.HELPER_DRONE.get());
            useOn(level, new com.simibubi.create.content.kinetics.deployer.DeployerFakePlayer(level, null), item, on);
            HelperDrone unowned = onlyDrone(helper, level, pos);
            helper.assertTrue(near.getUUID().equals(unowned.owner()),
                    "a Deployer with no placer released a drone owned by " + unowned.owner() + ", not the nearest player " + near.getUUID());
            removeDrones(level, pos);

            item = new ItemStack(ModItems.HELPER_DRONE.get());
            useOn(level, near, item, on);
            helper.assertTrue(near.getUUID().equals(onlyDrone(helper, level, pos).owner()), "a player's own drone was not theirs");
            removeDrones(level, pos);
            near.discard();
            helper.succeed();
        });
    }

    /**
     * A flying body never sneaks: Shift is its down thruster. With thrust down held, the drone's item links and sets its collect point as
     * a sneaking use does, a container clicked with it is not opened, and an empty hand takes a released drone back (n1126e-sneak-key-in-flight).
     */
    @GameTest(template = "empty", timeoutTicks = 900)
    public static void aFlyingBodyHoldingThrustDownGivesTheDronesSneakingUses(GameTestHelper helper) {
        BlockPos pos = new BlockPos(90_850, Y, 0);
        TestAreas.inEntityTickingArea(helper, pos, 4, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            removeDrones(level, pos);
            BlockPos box = pos.north(2);
            chest(level, box);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
            ItemStack item = new ItemStack(ModItems.HELPER_DRONE.get());
            helper.assertTrue(item.is(com.voidreclaimer.registry.ModTags.SNEAK_USE_ITEMS), "the Helper Drone is not in the item tag #void_reclaimer:sneak_use");
            player.setItemInHand(InteractionHand.MAIN_HAND, item);
            player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
            player.setShiftKeyDown(false);
            var down = com.voidreclaimer.flight.FlightInput.of(false, false, false, false, false, true);
            var hit = new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(box).add(0, 0.5, 0), Direction.UP, box, false);
            // No key held: the chest opens, as a plain click on a container does.
            player.gameMode.useItemOn(player, level, item, InteractionHand.MAIN_HAND, hit);
            boolean plainOpened = player.containerMenu != player.inventoryMenu;
            player.closeContainer();
            // Thrust down held: the chest is the drone's source, and stays shut.
            player.setData(com.voidreclaimer.registry.ModAttachments.FLIGHT_INPUT, down);
            player.gameMode.useItemOn(player, level, item, InteractionHand.MAIN_HAND, hit);
            boolean heldOpened = player.containerMenu != player.inventoryMenu;
            player.closeContainer();
            Optional<BlockPos> source = HelperDroneItem.links(item).source();
            // In the air: the collect point, and no drone released.
            player.gameMode.useItem(player, level, item, InteractionHand.MAIN_HAND);
            boolean collecting = HelperDroneItem.links(item).collecting();
            int released = level.getEntitiesOfClass(HelperDrone.class, new AABB(pos).inflate(10)).size();
            int inHand = player.getMainHandItem().getCount();
            // A released drone: an empty hand with no key reads it, with thrust down takes it back.
            HelperDrone drone = HelperDrone.spawn(level, Vec3.atCenterOf(pos.east(1)), HelperLinks.EMPTY, player.getUUID());
            boolean handUsable = drone.usedByHand(player);
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            player.setData(com.voidreclaimer.registry.ModAttachments.FLIGHT_INPUT, com.voidreclaimer.flight.FlightInput.NONE);
            drone.interact(player, InteractionHand.MAIN_HAND);
            boolean plainTook = drone.isRemoved();
            player.setData(com.voidreclaimer.registry.ModAttachments.FLIGHT_INPUT, down);
            drone.interact(player, InteractionHand.MAIN_HAND);
            boolean heldTook = drone.isRemoved();
            player.setData(com.voidreclaimer.registry.ModAttachments.FLIGHT_INPUT, com.voidreclaimer.flight.FlightInput.NONE);
            level.setBlock(box, Blocks.AIR.defaultBlockState(), 3);
            removeDrones(level, pos);
            TestPlayers.remove(player);
            helper.assertTrue(plainOpened, "with no key held, a click with the drone item did not open the chest");
            helper.assertTrue(!heldOpened, "thrust down held, a click with the drone item opened the chest");
            helper.assertTrue(source.isPresent() && source.get().equals(box), "thrust down held, the chest is not the drone's source: " + source);
            helper.assertTrue(collecting, "thrust down held, a use in the air set no collect point");
            helper.assertTrue(released == 0 && inHand == 1, "thrust down held, a use in the air released the drone: " + released + " out, " + inHand + " in hand");
            helper.assertTrue(handUsable, "a click on a drone is not the hand's (HandUsable): the active tool would take it");
            helper.assertTrue(!plainTook, "with no key held an empty hand took the drone back");
            helper.assertTrue(heldTook, "thrust down held, an empty hand did not take the drone back");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 900)
    public static void sneakUseTakesTheDroneBackAsAnItemWithItsLinks(GameTestHelper helper) {
        BlockPos pos = new BlockPos(90_200, Y, 0);
        TestAreas.inEntityTickingArea(helper, pos, 4, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            removeDrones(level, pos);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
            HelperLinks links = HelperLinks.EMPTY.withSource(pos.north(2)).withDestination(pos.south(2));
            HelperDrone drone = HelperDrone.spawn(level, Vec3.atCenterOf(pos.east(1)), links, player.getUUID());
            drone.setCarried(new ItemStack(Items.STONE, 3));
            player.setShiftKeyDown(true);
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            drone.interact(player, InteractionHand.MAIN_HAND);
            helper.assertTrue(drone.isRemoved(), "the drone stayed");
            ItemStack item = ItemStack.EMPTY;
            for (ItemStack stack : player.getInventory().items) {
                if (stack.is(ModItems.HELPER_DRONE.get())) {
                    item = stack;
                }
            }
            helper.assertTrue(!item.isEmpty(), "no drone item in the inventory");
            helper.assertTrue(links.equals(HelperDroneItem.links(item)), "links lost: " + item.get(ModDataComponents.HELPER_LINKS.get()));
            boolean dropped = !level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(3), e -> e.getItem().is(Items.STONE)).isEmpty();
            helper.assertTrue(dropped, "the carried stones were not dropped");
            removeDrones(level, pos);
            player.discard();
            helper.succeed();
        });
    }

    /**
     * UI 6.2: a drone's links and the word over it reach the client through its synced data. A ferry with nothing to take works, then
     * waits; a half-linked drone is idle.
     */
    @GameTest(template = "empty", timeoutTicks = 900)
    public static void aDronesLinksAndMarkAreSynced(GameTestHelper helper) {
        BlockPos pos = new BlockPos(90_700, Y, 0);
        TestAreas.inEntityTickingArea(helper, pos, 4, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            removeDrones(level, pos);
            BlockPos a = pos, b = pos.east(6);
            chest(level, a);
            chest(level, b);
            HelperLinks links = HelperLinks.EMPTY.withSource(a).withDestination(b);
            HelperDrone drone = HelperDrone.spawn(level, Vec3.atCenterOf(pos.east(3)).add(0, 2, 0), links, null);
            HelperLinks half = HelperLinks.EMPTY.withMine(pos.north(3));
            HelperDrone idle = HelperDrone.spawn(level, Vec3.atCenterOf(pos.west(3)).add(0, 2, 0), half, null);
            helper.assertTrue(links.equals(drone.syncedLinks()), "synced links: " + drone.syncedLinks());
            helper.assertTrue(half.equals(idle.syncedLinks()), "a miner's synced links: " + idle.syncedLinks());
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(drone.mark() == HelperStatus.WORKING, "a linked drone on its way: " + drone.mark()))
                    .thenExecute(() -> helper.assertTrue(idle.mark() == HelperStatus.IDLE, "a half-linked drone: " + idle.mark()))
                    // i165: low enough to go and charge, with nowhere in reach to do it, it says so while it works.
                    .thenExecute(() -> drone.setBattery(Config.HELPER_HOME_BELOW.get().floatValue() - 0.02f))
                    .thenWaitUntil(() -> helper.assertTrue(drone.mark() == HelperStatus.WORKING_LOW, "a low drone at work: " + drone.mark()))
                    .thenWaitUntil(() -> helper.assertTrue(drone.mark() == HelperStatus.WAITING, "nothing to take: " + drone.mark() + ", " + drone.phase()))
                    .thenExecute(() -> removeDrones(level, pos))
                    .thenSucceed();
        });
    }

    /** The launch complex takes payloads from a drone like any inventory: the fourth helper job, carrying to the launcher. */
    @GameTest(template = "empty", timeoutTicks = 900)
    public static void aDroneCarriesPayloadsToTheLaunchController(GameTestHelper helper) {
        // Chunk-local x 8 facing south keeps the 15 x 15 pad in one chunk. Far from aDroneFerriesIntoAndOutOfAStationAnchorsChest, whose
        // third chest stood at 90_312: this pad's clearing and drone sweep took that test's chest and drone when the two ran side by side.
        BlockPos controllerPos = new BlockPos(91_752, Y, 0);
        TestAreas.inEntityTickingArea(helper, controllerPos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            removeDrones(level, controllerPos);
            Direction facing = Direction.SOUTH;
            for (int across = -LaunchPad.HALF; across <= LaunchPad.HALF; across++) {
                for (int forward = 0; forward < LaunchPad.SIZE; forward++) {
                    level.setBlock(LaunchPad.cell(controllerPos, facing, across, forward), Blocks.AIR.defaultBlockState(), 3);
                }
            }
            level.setBlock(controllerPos, ModBlocks.LAUNCH_CONTROLLER.get().defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, facing), 3);
            for (BlockPos cell : LaunchPad.ring(controllerPos, facing)) {
                level.setBlock(cell, ModBlocks.SCAFFOLD.get().defaultBlockState(), 3);
            }
            LaunchControllerBlockEntity controller = (LaunchControllerBlockEntity) level.getBlockEntity(controllerPos);
            helper.assertTrue(LaunchComplex.assemble(controller) == LaunchComplex.Result.ASSEMBLED, "complex not assembled");
            // The chest stays in the pad's (entity-ticking) chunk, just west of the ring: a drone in a chunk that does not
            // tick entities stops.
            BlockPos source = controllerPos.west(8).south(2);
            chest(level, source).setItem(0, new ItemStack(ModMaterials.DYSON_SWARM_SATELLITE_PAYLOAD.get(), 2));
            HelperDrone drone = HelperDrone.spawn(level, Vec3.atCenterOf(controllerPos).add(0, 2, 0),
                    new HelperLinks(Optional.of(source), Optional.of(controllerPos)), null);
            helper.runAfterDelay(120, () -> {
                helper.assertTrue(controller.inventory().getStackInSlot(0).getCount() + controller.inventory().getStackInSlot(1).getCount() == 2,
                        "payloads in the controller: " + controller.inventory().getStackInSlot(0) + " " + controller.inventory().getStackInSlot(1));
                helper.assertTrue(count(level, source, ModMaterials.DYSON_SWARM_SATELLITE_PAYLOAD.get()) == 0, "payloads left in the chest");
                drone.discard();
                controller.inventory().setStackInSlot(0, ItemStack.EMPTY);
                controller.inventory().setStackInSlot(1, ItemStack.EMPTY);
                LaunchComplex.disassemble(controller);
                removeDrones(level, controllerPos);
                helper.succeed();
            });
        });
    }
}
