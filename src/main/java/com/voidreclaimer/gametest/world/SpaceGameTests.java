package com.voidreclaimer.gametest.world;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.gametest.HeldDecks;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.space.ModDimensions;
import com.voidreclaimer.space.SpawnHandler;
import com.voidreclaimer.space.ZeroGravity;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Phase 1: deep space, spawn, dimension lock, zero gravity, void boundary. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class SpaceGameTests {
    private SpaceGameTests() {}

    @GameTest(template = "empty", timeoutTicks = 120)
    public static void zeroGravityHoldsEntitiesAndBlocks(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlockPos origin = new BlockPos(10_000, 64, 0);
        space.setChunkForced(origin.getX() >> 4, origin.getZ() >> 4, true);
        // Place things once the forced chunk is fully ticking, as it would be around a player.
        helper.runAfterDelay(5, () -> {
            // The game test world persists between runs; start from a clean area.
            space.getEntitiesOfClass(Entity.class, new AABB(origin).inflate(16)).forEach(Entity::discard);
            space.setBlock(origin, Blocks.SAND.defaultBlockState(), 3);
            space.setBlock(origin.east(2), Blocks.ANVIL.defaultBlockState(), 3);
            ItemEntity item = new ItemEntity(space, origin.getX() + 4.5, origin.getY(), origin.getZ() + 0.5, new ItemStack(Items.STONE));
            item.setDeltaMovement(Vec3.ZERO);
            space.addFreshEntity(item);
            ArmorStand stand = new ArmorStand(EntityType.ARMOR_STAND, space);
            stand.moveTo(origin.getX() + 6.5, origin.getY(), origin.getZ() + 0.5);
            space.addFreshEntity(stand);

            helper.runAfterDelay(60, () -> {
                try {
                    helper.assertTrue(space.getBlockState(origin).is(Blocks.SAND), "sand fell in zero-G");
                    helper.assertTrue(space.getBlockState(origin.east(2)).is(Blocks.ANVIL), "anvil fell in zero-G");
                    helper.assertTrue(space.getEntitiesOfClass(FallingBlockEntity.class, new AABB(origin).inflate(8)).isEmpty(),
                            "a gravity block detached into a falling block entity");
                    helper.assertTrue(item.isNoGravity() && item.getTags().contains(ZeroGravity.NO_GRAVITY_TAG), "item not zero-G");
                    helper.assertTrue(Math.abs(item.getY() - origin.getY()) < 0.01, "item moved vertically: " + item.getY());
                    helper.assertTrue(stand.getAttributeValue(Attributes.GRAVITY) == 0.0, "armor stand gravity not 0");
                    helper.assertTrue(Math.abs(stand.getY() - origin.getY()) < 0.01, "armor stand moved vertically");
                    helper.succeed();
                } finally {
                    item.discard();
                    stand.discard();
                    space.setBlock(origin, Blocks.AIR.defaultBlockState(), 3);
                    space.setBlock(origin.east(2), Blocks.AIR.defaultBlockState(), 3);
                    space.setChunkForced(origin.getX() >> 4, origin.getZ() >> 4, false);
                }
            });
        });
    }

    /**
     * A stalactite whose roof goes stays where it hangs in zero gravity, as sand does: pointed dripstone is no falling block, so
     * {@code PointedDripstoneMixin} stops its own fall. Outside zero-G, in the overworld, the same stalactite still falls.
     */
    @GameTest(template = "empty", timeoutTicks = 120)
    public static void aStalactiteStaysWhenItsRoofGoesInZeroG(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlockPos roof = new BlockPos(10_000, 64, 48);
        BlockPos home = new BlockPos(1, 3, 1);
        space.setChunkForced(roof.getX() >> 4, roof.getZ() >> 4, true);
        helper.runAfterDelay(5, () -> {
            space.getEntitiesOfClass(Entity.class, new AABB(roof).inflate(8)).forEach(Entity::discard);
            hangStalactite(space, roof);
            hangStalactite(helper.getLevel(), helper.absolutePos(home));
            helper.runAfterDelay(5, () -> {
                space.setBlock(roof, Blocks.AIR.defaultBlockState(), 3);
                helper.setBlock(home, Blocks.AIR);
                helper.runAfterDelay(20, () -> {
                    try {
                        helper.assertTrue(ZeroGravity.isZeroG(space, roof.below()), "the stalactite's spot in deep space is not zero-G");
                        helper.assertTrue(space.getBlockState(roof.below()).is(Blocks.POINTED_DRIPSTONE),
                                "a stalactite fell in zero-G: " + space.getBlockState(roof.below()));
                        helper.assertTrue(space.getEntitiesOfClass(FallingBlockEntity.class, new AABB(roof).inflate(8)).isEmpty(),
                                "a stalactite detached into a falling block entity in zero-G");
                        helper.assertTrue(!helper.getBlockState(home.below()).is(Blocks.POINTED_DRIPSTONE),
                                "a stalactite outside zero-G did not fall when its roof went");
                        VoidReclaimer.LOGGER.info("DRIPSTONE zero-G: hung on {}; overworld: {}", space.getBlockState(roof.below()),
                                helper.getBlockState(home.below()));
                        helper.succeed();
                    } finally {
                        space.getEntitiesOfClass(Entity.class, new AABB(roof).inflate(8)).forEach(Entity::discard);
                        space.setBlock(roof.below(), Blocks.AIR.defaultBlockState(), 3);
                        space.setChunkForced(roof.getX() >> 4, roof.getZ() >> 4, false);
                    }
                });
            });
        });
    }

    /** A stone roof at {@code roof} with one pointed dripstone hanging under it. */
    private static void hangStalactite(ServerLevel level, BlockPos roof) {
        level.setBlock(roof, Blocks.STONE.defaultBlockState(), 3);
        level.setBlock(roof.below(), Blocks.POINTED_DRIPSTONE.defaultBlockState()
                .setValue(net.minecraft.world.level.block.PointedDripstoneBlock.TIP_DIRECTION, net.minecraft.core.Direction.DOWN), 3);
    }

    /**
     * A block let loose by something other than a falling block's own tick stays where it starts in zero gravity ({@code HeldFalling},
     * 2026-11-28): scaffolding with nothing to stand on, which lets itself go as a falling block entity, and a block let go of through
     * {@code FallingBlockEntity.fall}, as Create's Potato Cannon and a mod's own falling block do. The scaffolding put back does not tick
     * again and again; in the overworld the same scaffolding still falls.
     */
    @GameTest(template = "empty", timeoutTicks = 120)
    public static void aBlockLetLooseByAnyMeansStaysInZeroG(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlockPos spot = new BlockPos(10_000, 64, 96);
        BlockPos home = new BlockPos(1, 3, 1);
        space.setChunkForced(spot.getX() >> 4, spot.getZ() >> 4, true);
        helper.runAfterDelay(5, () -> {
            space.getEntitiesOfClass(Entity.class, new AABB(spot).inflate(8)).forEach(Entity::discard);
            space.setBlock(spot, Blocks.SCAFFOLDING.defaultBlockState(), 3);
            helper.setBlock(home, Blocks.SCAFFOLDING);
            space.setBlock(spot.east(2), Blocks.STONE.defaultBlockState(), 3);
            FallingBlockEntity.fall(space, spot.east(2), Blocks.STONE.defaultBlockState());
            helper.runAfterDelay(20, () -> {
                try {
                    helper.assertTrue(ZeroGravity.isZeroG(space, spot), "the spot in deep space is not zero-G");
                    helper.assertTrue(space.getBlockState(spot).is(Blocks.SCAFFOLDING),
                            "scaffolding with nothing to stand on came loose in zero-G: " + space.getBlockState(spot));
                    helper.assertTrue(space.getBlockState(spot.east(2)).is(Blocks.STONE),
                            "a block let go of through FallingBlockEntity.fall did not stay in zero-G: " + space.getBlockState(spot.east(2)));
                    helper.assertTrue(space.getEntitiesOfClass(FallingBlockEntity.class, new AABB(spot).inflate(8)).isEmpty(),
                            "a falling block entity drifts in zero-G");
                    helper.assertTrue(!space.getBlockTicks().hasScheduledTick(spot, Blocks.SCAFFOLDING),
                            "the scaffolding put back ticks again and again");
                    helper.assertTrue(!helper.getBlockState(home).is(Blocks.SCAFFOLDING),
                            "scaffolding with nothing to stand on did not fall in the overworld");
                    helper.succeed();
                } finally {
                    space.getEntitiesOfClass(Entity.class, new AABB(spot).inflate(8)).forEach(Entity::discard);
                    space.setBlock(spot, Blocks.AIR.defaultBlockState(), 3);
                    space.setBlock(spot.east(2), Blocks.AIR.defaultBlockState(), 3);
                    space.setChunkForced(spot.getX() >> 4, spot.getZ() >> 4, false);
                }
            });
        });
    }

    /**
     * A falling block let loose where a block already is goes in the free spot beside it nearest the entity, in zero gravity
     * (falling-block-spot, 2026-12-01): a falling block summoned into stone drifted off before and dropped as an item 30 seconds later.
     * Its middle is a little east of the stone's, so east is nearest; below, the first side in the game's order, stays empty.
     */
    @GameTest(template = "empty", timeoutTicks = 120)
    public static void aBlockLetLooseIntoATakenSpotGoesBesideIt(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlockPos spot = new BlockPos(10_000, 64, 144);
        space.setChunkForced(spot.getX() >> 4, spot.getZ() >> 4, true);
        helper.runAfterDelay(5, () -> {
            space.getEntitiesOfClass(Entity.class, new AABB(spot).inflate(8)).forEach(Entity::discard);
            clearAround(space, spot);
            space.setBlock(spot, Blocks.STONE.defaultBlockState(), 3);
            space.addFreshEntity(looseBlock(space, Blocks.GRAVEL.defaultBlockState(), new Vec3(spot.getX() + 0.8, spot.getY(), spot.getZ() + 0.5)));
            helper.runAfterDelay(10, () -> {
                try {
                    helper.assertTrue(ZeroGravity.isZeroG(space, spot), "the spot in deep space is not zero-G");
                    helper.assertTrue(space.getBlockState(spot).is(Blocks.STONE), "the stone in the taken spot is gone: " + space.getBlockState(spot));
                    helper.assertTrue(space.getBlockState(spot.east()).is(Blocks.GRAVEL),
                            "a falling block let loose into a taken spot was not put in the free spot nearest it, east: " + space.getBlockState(spot.east())
                                    + ", below " + space.getBlockState(spot.below()));
                    for (net.minecraft.core.Direction side : net.minecraft.core.Direction.values()) {
                        helper.assertTrue(side == net.minecraft.core.Direction.EAST || space.getBlockState(spot.relative(side)).isAir(),
                                "the falling block was put " + side + " of the taken spot as well: " + space.getBlockState(spot.relative(side)));
                    }
                    helper.assertTrue(space.getEntitiesOfClass(FallingBlockEntity.class, new AABB(spot).inflate(8)).isEmpty(),
                            "a falling block entity let loose into a taken spot drifts in zero-G");
                    helper.succeed();
                } finally {
                    space.getEntitiesOfClass(Entity.class, new AABB(spot).inflate(8)).forEach(Entity::discard);
                    clearAround(space, spot);
                    space.setBlock(spot, Blocks.AIR.defaultBlockState(), 3);
                    space.setChunkForced(spot.getX() >> 4, spot.getZ() >> 4, false);
                }
            });
        });
    }

    /**
     * A falling block read from disk in zero gravity is put back as its block too (falling-block-spot, 2026-12-01), on the level's next
     * tick rather than as it is read, when its chunk may not be whole yet. {@code ServerLevel.addLegacyChunkEntities} adds it the way a
     * chunk's saved entities are added, so NeoForge says it was loaded from disk.
     */
    @GameTest(template = "empty", timeoutTicks = 120)
    public static void aLooseBlockReadFromDiskIsPutBackInZeroG(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlockPos spot = new BlockPos(10_000, 64, 192);
        space.setChunkForced(spot.getX() >> 4, spot.getZ() >> 4, true);
        helper.runAfterDelay(5, () -> {
            space.getEntitiesOfClass(Entity.class, new AABB(spot).inflate(8)).forEach(Entity::discard);
            space.setBlock(spot, Blocks.AIR.defaultBlockState(), 3);
            FallingBlockEntity falling = looseBlock(space, Blocks.GRAVEL.defaultBlockState(), Vec3.atBottomCenterOf(spot));
            space.addLegacyChunkEntities(java.util.stream.Stream.of(falling));
            helper.runAfterDelay(10, () -> {
                try {
                    helper.assertTrue(ZeroGravity.isZeroG(space, spot), "the spot in deep space is not zero-G");
                    helper.assertTrue(space.getBlockState(spot).is(Blocks.GRAVEL),
                            "a falling block read from disk in zero-G was not put back: " + space.getBlockState(spot));
                    helper.assertTrue(falling.isRemoved() && space.getEntitiesOfClass(FallingBlockEntity.class, new AABB(spot).inflate(8)).isEmpty(),
                            "a falling block entity read from disk drifts in zero-G");
                    helper.succeed();
                } finally {
                    space.getEntitiesOfClass(Entity.class, new AABB(spot).inflate(8)).forEach(Entity::discard);
                    space.setBlock(spot, Blocks.AIR.defaultBlockState(), 3);
                    space.setChunkForced(spot.getX() >> 4, spot.getZ() >> 4, false);
                }
            });
        });
    }

    /** A falling block entity carrying {@code state} at {@code at}, made from its saved form as {@code /summon} makes one, not yet added. */
    private static FallingBlockEntity looseBlock(ServerLevel level, BlockState state, Vec3 at) {
        net.minecraft.nbt.CompoundTag tag = new net.minecraft.nbt.CompoundTag();
        tag.putString("id", "minecraft:falling_block");
        tag.put("BlockState", net.minecraft.nbt.NbtUtils.writeBlockState(state));
        tag.putInt("Time", 1);
        FallingBlockEntity falling = (FallingBlockEntity) EntityType.create(tag, level).orElseThrow();
        falling.setPos(at);
        return falling;
    }

    private static void clearAround(ServerLevel level, BlockPos spot) {
        for (net.minecraft.core.Direction side : net.minecraft.core.Direction.values()) {
            level.setBlock(spot.relative(side), Blocks.AIR.defaultBlockState(), 3);
        }
    }

    /**
     * A block let loose aboard a ship in zero gravity goes back on the ship, not into the world where its hull is (2026-11-28): Sable moves
     * a falling block entity out of a ship's plot as it is added, before {@code HeldFalling} sees it, so the block was put back in the
     * world, inside the turned hull. The deck is turned so the plot and the world differ on every axis.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aBlockLetLooseAboardAShipStaysOnTheShip(GameTestHelper helper) {
        BlockPos pos = new BlockPos(338_400, 230, 6_400);
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 3, new org.joml.Quaterniond().rotateZ(Math.toRadians(30)).rotateX(Math.toRadians(20)), (level, top) -> {});
            helper.runAfterDelay(5, () -> {
                BlockPos aboard = BlockPos.containing(deck.local(1.0, 0.5, 1.0));
                space.setBlock(aboard, Blocks.STONE.defaultBlockState(), 3);
                Vec3 world = deck.world(Vec3.atCenterOf(aboard));
                FallingBlockEntity.fall(space, aboard, Blocks.STONE.defaultBlockState());
                helper.runAfterDelay(5, () -> {
                    BlockState onShip = space.getBlockState(aboard);
                    BlockState inWorld = space.getBlockState(BlockPos.containing(world));
                    boolean drifting = !space.getEntitiesOfClass(FallingBlockEntity.class, new AABB(BlockPos.containing(world)).inflate(4)).isEmpty();
                    space.getEntitiesOfClass(FallingBlockEntity.class, new AABB(BlockPos.containing(world)).inflate(4)).forEach(Entity::discard);
                    space.setBlock(BlockPos.containing(world), Blocks.AIR.defaultBlockState(), 3);
                    deck.remove(space);
                    helper.assertTrue(onShip.is(Blocks.STONE), "a block let loose aboard the ship is not on it: " + onShip + ", in the world " + inWorld);
                    helper.assertTrue(!inWorld.is(Blocks.STONE), "a block let loose aboard the ship was put back in the world, inside its hull");
                    helper.assertTrue(!drifting, "a falling block entity drifts by the ship");
                    helper.succeed();
                });
            });
        });
    }

    /**
     * The storm of Create: Advanced Electricity blows nowhere in deep space ({@link com.voidreclaimer.space.StormInSpace}, replay
     * finding 69): the addon itself counts deep space as a level with weather, which is why its wind once reached flying bodies there.
     */
    @GameTest(template = "empty")
    public static void theAddonsStormBlowsNowhereInDeepSpace(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        helper.assertTrue(de.nightstudio.light_bulb_addon_create_crafts_and__addions.weather.Storm.hasWeather(space),
                "the addon no longer counts deep space as a level with weather: StormInSpace and its two mixins are not needed any more");
        helper.assertFalse(com.voidreclaimer.space.StormInSpace.blows(space, true), "the addon's storm blows in deep space");
        helper.assertTrue(com.voidreclaimer.space.StormInSpace.blows(helper.getLevel(), true), "no storm blows in the overworld, where the addon says one does");
        helper.assertFalse(com.voidreclaimer.space.StormInSpace.blows(helper.getLevel(), false), "a storm blows where the addon says none does");
        helper.succeed();
    }

    /**
     * A wind turbine of the addon finds no wind in deep space and finds some in the overworld (n1127a-wind-turbines-in-space): two real
     * turbines, each ticked by its own level for two of its once-a-second sums.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void theAddonsTurbinesFindNoWindInDeepSpace(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlockPos out = new BlockPos(692_000, 80, 0);
        net.minecraft.world.level.block.Block turbine = net.minecraft.core.registries.BuiltInRegistries.BLOCK
                .get(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("light_bulb_addon_create_crafts_and__addions", "wind_turbine_small"));
        helper.assertTrue(turbine != net.minecraft.world.level.block.Blocks.AIR, "the addon's small wind turbine is gone from the block registry");
        TestAreas.inLoadedArea(helper, out, 6, () -> {
            space.setBlock(out, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
            space.setBlock(out, turbine.defaultBlockState(), 3);
            BlockPos home = helper.absolutePos(new BlockPos(1, 2, 1));
            helper.getLevel().setBlock(home, turbine.defaultBlockState(), 3);
            helper.runAfterDelay(45, () -> {
                var here = (de.nightstudio.light_bulb_addon_create_crafts_and__addions.blockentity.WindTurbineBlockEntity) helper.getLevel().getBlockEntity(home);
                var there = (de.nightstudio.light_bulb_addon_create_crafts_and__addions.blockentity.WindTurbineBlockEntity) space.getBlockEntity(out);
                helper.assertTrue(here != null && there != null, "a turbine set by its block has no block entity");
                float atHome = here.getWind();
                float inSpace = there.getWind();
                helper.getLevel().setBlock(home, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
                space.setBlock(out, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
                helper.assertTrue(atHome > 0f, "the overworld's turbine found no wind (" + atHome + "): the addon's own sum is not running, so the test proves nothing");
                helper.assertTrue(inSpace == 0f, "a turbine in deep space found wind " + inSpace);
                helper.assertFalse(com.voidreclaimer.space.StormInSpace.wind(space), "deep space has wind for turbines");
                helper.assertTrue(com.voidreclaimer.space.StormInSpace.wind(helper.getLevel()), "the overworld has no wind for turbines");
                helper.succeed();
            });
        });
    }

    /**
     * A wind turbine of the addon used with an empty hand says why it stands still in deep space (no-wind-says-why): our line, that there is
     * no wind there, on the action bar. On ruined Earth, where it finds wind, the addon's own line stands.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aTurbineInDeepSpaceSaysThereIsNoWind(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        ServerLevel earth = helper.getLevel().getServer().getLevel(com.voidreclaimer.earth.RuinedEarth.DIMENSION);
        BlockPos out = new BlockPos(692_100, 80, 0);
        BlockPos down = new BlockPos(352, 90, 72);
        net.minecraft.world.level.block.Block turbine = net.minecraft.core.registries.BuiltInRegistries.BLOCK
                .get(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("light_bulb_addon_create_crafts_and__addions", "wind_turbine_small"));
        helper.assertTrue(turbine != net.minecraft.world.level.block.Blocks.AIR, "the addon's small wind turbine is gone from the block registry");
        TestAreas.inLoadedArea(helper, out, 6, () -> {
            ServerPlayer flier = TestPlayers.survivalInDeepSpace(helper, out.getX() + 0.5, out.getY() + 1.5, out.getZ() + 2.5);
            ServerPlayer walker = TestPlayers.survivalOnRuinedEarth(helper, down.getX() + 0.5, down.getY() + 1.5, down.getZ() + 2.5);
            List<net.minecraft.network.protocol.Packet<?>> toldFlier = TestPlayers.recordPackets(flier, net.minecraft.network.protocol.game.ClientboundSystemChatPacket.class);
            List<net.minecraft.network.protocol.Packet<?>> toldWalker = TestPlayers.recordPackets(walker, net.minecraft.network.protocol.game.ClientboundSystemChatPacket.class);
            try {
                space.setBlock(out, turbine.defaultBlockState(), 3);
                earth.setBlock(down, turbine.defaultBlockState(), 3);
                for (ServerPlayer player : new ServerPlayer[] {flier, walker}) {
                    BlockPos at = player == flier ? out : down;
                    player.gameMode.useItemOn(player, player.serverLevel(), ItemStack.EMPTY, net.minecraft.world.InteractionHand.MAIN_HAND,
                            new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(at), net.minecraft.core.Direction.UP, at, false));
                }
                helper.assertTrue(toldFlier.size() == 1 && key(toldFlier.get(0)).equals("message.void_reclaimer.wind_turbine.no_wind"),
                        "the turbine in deep space told its user " + keys(toldFlier));
                helper.assertTrue(toldWalker.size() == 1 && key(toldWalker.get(0)).startsWith("message.light_bulb_addon_create_crafts_and__addions.wind."),
                        "the turbine on ruined Earth told its user " + keys(toldWalker) + ", not the addon's own line");
                helper.succeed();
            } finally {
                space.setBlock(out, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
                earth.setBlock(down, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
                TestPlayers.remove(flier);
                TestPlayers.remove(walker);
            }
        });
    }

    /** The key of an action-bar line, or what the packet was when it is no such line. */
    private static String key(net.minecraft.network.protocol.Packet<?> packet) {
        return packet instanceof net.minecraft.network.protocol.game.ClientboundSystemChatPacket line && line.overlay()
                && line.content().getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents told ? told.getKey() : String.valueOf(packet);
    }

    private static List<String> keys(List<net.minecraft.network.protocol.Packet<?>> packets) {
        return packets.stream().map(SpaceGameTests::key).toList();
    }

    @GameTest(template = "empty")
    public static void gravityStillWorksInOverworld(GameTestHelper helper) {
        ArmorStand stand = helper.spawn(EntityType.ARMOR_STAND, 1, 2, 1);
        helper.assertTrue(stand.getAttributeValue(Attributes.GRAVITY) > 0.0, "overworld armor stand has no gravity");
        ItemEntity item = helper.spawnItem(Items.STONE, 1, 2, 1);
        helper.assertFalse(item.isNoGravity(), "overworld item is zero-G");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void voidBoundaryPushesBack(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        int x = 11_000;
        space.setChunkForced(x >> 4, 0, true);
        double bottom = space.getMinBuildHeight() + 5;
        double top = space.getMaxBuildHeight() - 5;
        Entity low = spawnFloatingItem(space, x + 0.5, bottom, 0.5);
        Entity high = spawnFloatingItem(space, x + 2.5, top, 0.5);
        helper.runAfterDelay(100, () -> {
            try {
                helper.assertTrue(!low.isRemoved() && low.getY() > bottom + 5, "bottom item not pushed up: " + low.getY());
                helper.assertTrue(!high.isRemoved() && high.getY() < top - 5, "top item not pushed down: " + high.getY());
                helper.succeed();
            } finally {
                low.discard();
                high.discard();
                space.setChunkForced(x >> 4, 0, false);
            }
        });
    }

    @GameTest(template = "empty")
    public static void survivalLoginMovesToDeepSpaceSpawn(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.join(helper);
        try {
            player.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
            helper.assertTrue(player.level().dimension() == Level.OVERWORLD, "precondition: player starts in the overworld");
            NeoForge.EVENT_BUS.post(new PlayerEvent.PlayerLoggedInEvent(player));
            assertAtDeepSpaceSpawn(helper, player);
            helper.succeed();
        } finally {
            TestPlayers.remove(player);
        }
    }

    @GameTest(template = "empty")
    public static void creativeLoginMayStayInOverworld(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.join(helper);
        try {
            helper.assertTrue(player.isCreative(), "game test players join in creative");
            helper.assertTrue(player.level().dimension() == Level.OVERWORLD, "creative player was moved");
            helper.succeed();
        } finally {
            TestPlayers.remove(player);
        }
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void switchingToSurvivalInOverworldMovesToDeepSpace(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.join(helper);
        player.setGameMode(GameType.SURVIVAL);
        helper.succeedWhen(() -> {
            helper.assertTrue(player.level().dimension() == ModDimensions.DEEP_SPACE, "not moved yet");
            TestPlayers.remove(player);
        });
    }

    @GameTest(template = "empty")
    public static void respawnIgnoresOverworldSpawnPoint(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 12_000.5, 80, 0.5);
        ServerPlayer respawned = null;
        try {
            player.setRespawnPosition(Level.OVERWORLD, new BlockPos(0, 100, 0), 0f, true, false);
            respawned = player.server.getPlayerList().respawn(player, false, Entity.RemovalReason.KILLED);
            assertAtDeepSpaceSpawn(helper, respawned);
            helper.assertTrue(respawned.getAttributeValue(Attributes.GRAVITY) == 0.0, "respawned player has gravity");
            helper.succeed();
        } finally {
            TestPlayers.remove(respawned != null ? respawned : player);
        }
    }

    @GameTest(template = "empty")
    public static void dimensionLockBlocksSurvivalButNotCreative(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 13_000.5, 80, 0.5);
        try {
            ServerLevel overworld = player.server.overworld();
            player.teleportTo(overworld, 0.5, 100, 0.5, 0f, 0f);
            helper.assertTrue(player.level().dimension() == ModDimensions.DEEP_SPACE, "survival player reached the overworld");
            player.teleportTo(player.server.getLevel(Level.NETHER), 0.5, 100, 0.5, 0f, 0f);
            helper.assertTrue(player.level().dimension() == ModDimensions.DEEP_SPACE, "survival player reached the nether");

            player.gameMode.changeGameModeForPlayer(GameType.CREATIVE);
            player.teleportTo(overworld, 0.5, 100, 0.5, 0f, 0f);
            helper.assertTrue(player.level().dimension() == Level.OVERWORLD, "creative player was blocked");
            helper.succeed();
        } finally {
            TestPlayers.remove(player);
        }
    }

    /**
     * At the spawn, or at one of the places round it that {@link com.voidreclaimer.space.SpawnSpread} gives when another player
     * stands there (another test's player may): the spawn's height, and whole steps of the spread off it, within its rings.
     */
    private static void assertAtDeepSpaceSpawn(GameTestHelper helper, ServerPlayer player) {
        helper.assertTrue(player.level().dimension() == ModDimensions.DEEP_SPACE, "player not in deep space: " + player.level().dimension());
        Vec3 spawn = SpawnHandler.spawnPosition();
        helper.assertTrue(onSpawnRings(player.position(), spawn, Config.SPAWN_SPREAD.get()),
                "player at " + player.position() + ", expected spawn " + spawn + " or a place round it (config y=" + Config.SPAWN_Y.get() + ")");
    }

    private static boolean onSpawnRings(Vec3 at, Vec3 spawn, double spread) {
        if (at.distanceTo(spawn) < 0.01) {
            return true;
        }
        if (spread <= 0.0 || Math.abs(at.y - spawn.y) > 0.01) {
            return false;
        }
        double stepsX = (at.x - spawn.x) / spread;
        double stepsZ = (at.z - spawn.z) / spread;
        return Math.abs(stepsX - Math.rint(stepsX)) < 0.01 && Math.abs(stepsZ - Math.rint(stepsZ)) < 0.01
                && Math.max(Math.abs(Math.rint(stepsX)), Math.abs(Math.rint(stepsZ))) <= com.voidreclaimer.space.SpawnSpread.RINGS;
    }

    /**
     * Two players arriving at the spawn never start inside each other (the owner's answer {@code n1211w-q-mp-spawn-spread}): two
     * survival logins in the Overworld both go to deep space, on the spawn's rings, at least the spread apart.
     */
    @GameTest(template = "empty")
    public static void twoPlayersArrivingAtTheSpawnStandApart(GameTestHelper helper) {
        ServerPlayer first = TestPlayers.join(helper);
        ServerPlayer second = TestPlayers.join(helper);
        try {
            for (ServerPlayer player : java.util.List.of(first, second)) {
                player.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
                NeoForge.EVENT_BUS.post(new PlayerEvent.PlayerLoggedInEvent(player));
                assertAtDeepSpaceSpawn(helper, player);
            }
            double apart = first.position().distanceTo(second.position());
            double spread = Config.SPAWN_SPREAD.get();
            helper.assertTrue(Config.SPAWN_SPREAD.getDefault() == 8.0,
                    "the spread's default is 8 blocks (the owner's answer n1211w-q-spawn-spread-config), not " + Config.SPAWN_SPREAD.getDefault());
            helper.assertTrue(apart >= spread - 0.01, "the two arrivals stand " + apart + " blocks apart, under the spread of " + spread);
            helper.succeed();
        } finally {
            TestPlayers.remove(first);
            TestPlayers.remove(second);
        }
    }

    /**
     * No snow settles and no water freezes in deep space, high up while it rains, where the height had made it cold enough for both
     * (mixin/DeepSpaceFrostMixin). The weather's own tick is called on a rock's top and on open water, as the level's chunk tick does.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void noSnowSettlesAndNoWaterFreezesHighInDeepSpace(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlockPos rock = new BlockPos(346_200, 2_000, 11_000);
        BlockPos water = rock.east(3);
        TestAreas.inEntityTickingArea(helper, space, rock, 6, () -> {
            space.setBlock(rock, com.voidreclaimer.registry.ModBlocks.ASTEROID_SILICATE.get().defaultBlockState(), 3);
            space.setBlock(water, Blocks.WATER.defaultBlockState(), 3);
            helper.assertTrue(space.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, rock).equals(rock.above()),
                    "something stands over the test rock");
            helper.assertTrue(space.getBiome(rock.above()).value().shouldSnow(space, rock.above()) && space.getBiome(water).value().shouldFreeze(space, water),
                    "deep space is not cold enough at y 2000 for snow and ice: the test shows nothing");
            float rain = space.getRainLevel(1.0F);
            space.setRainLevel(1.0F);
            try {
                for (int i = 0; i < 20; i++) {
                    space.tickPrecipitation(rock);
                    space.tickPrecipitation(water);
                }
                helper.assertTrue(space.isRaining(), "it was not raining in deep space for the test");
            } finally {
                space.setRainLevel(rain);
            }
            boolean snow = space.getBlockState(rock.above()).is(Blocks.SNOW);
            boolean ice = space.getBlockState(water).is(Blocks.ICE);
            space.setBlock(rock, Blocks.AIR.defaultBlockState(), 3);
            space.setBlock(rock.above(), Blocks.AIR.defaultBlockState(), 3);
            space.setBlock(water, Blocks.AIR.defaultBlockState(), 3);
            helper.assertFalse(snow, "snow settled on a rock high in deep space");
            helper.assertFalse(ice, "open water froze high in deep space");
            helper.succeed();
        });
    }

    private static Entity spawnFloatingItem(ServerLevel level, double x, double y, double z) {
        ItemEntity item = new ItemEntity(level, x, y, z, new ItemStack(Items.DIRT));
        item.setDeltaMovement(Vec3.ZERO);
        item.setNeverPickUp();
        item.setUnlimitedLifetime();
        level.addFreshEntity(item);
        return item;
    }
}
