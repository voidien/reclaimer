package com.voidreclaimer.gametest;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.earth.EarthRestoration;
import com.voidreclaimer.earth.RuinedEarth;
import com.voidreclaimer.earth.SectorMap;
import com.voidreclaimer.earth.Sectors;
import com.voidreclaimer.link.RelayPower;
import com.voidreclaimer.monolith.MonolithBlock;
import com.voidreclaimer.monolith.MonolithBlockEntity;
import com.voidreclaimer.monolith.Monoliths;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The Data Monolith. The sector map is one value for the whole test world, so these tests run in a batch of their own and leave it as they found
 * it. Sectors in use here: 5, 6, 9 and 10.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class MonolithGameTests {
    private static final String BATCH = "monolith";
    private static final int HEALED = 5;
    private static final int RUINED = 6;
    private static final int Y = 220;

    private MonolithGameTests() {}

    private static ServerLevel earth(GameTestHelper helper) {
        return helper.getLevel().getServer().getLevel(RuinedEarth.DIMENSION);
    }

    /** A spot in {@code sector}, {@code east} blocks along it. */
    private static BlockPos spot(int sector, int east) {
        return new BlockPos(Sectors.minX(sector) + 64 + east, Y, Sectors.minZ(sector) + 64);
    }

    /** The two sectors loaded, the first healed and the second not, and the map and the blocks put back afterwards. */
    private static void onEarth(GameTestHelper helper, java.util.function.Consumer<ServerLevel> body) {
        ServerLevel earth = earth(helper);
        SpireGameTests.forceChunks(earth, spot(HEALED, 0), 2, true);
        SpireGameTests.forceChunks(earth, spot(RUINED, 0), 2, true);
        helper.runAfterDelay(5, () -> {
            SectorMap before = SectorMap.of(earth);
            EarthRestoration.set(earth, new SectorMap(1 << HEALED));
            try {
                earth.setBlock(spot(HEALED, 0), Blocks.AIR.defaultBlockState(), 3);
                earth.setBlock(spot(HEALED, 8), Blocks.AIR.defaultBlockState(), 3);
                earth.setBlock(spot(RUINED, 0), Blocks.AIR.defaultBlockState(), 3);
                body.accept(earth);
            } finally {
                earth.setBlock(spot(HEALED, 0), Blocks.AIR.defaultBlockState(), 3);
                earth.setBlock(spot(HEALED, 8), Blocks.AIR.defaultBlockState(), 3);
                EarthRestoration.set(earth, before);
                SpireGameTests.forceChunks(earth, spot(HEALED, 0), 2, false);
                SpireGameTests.forceChunks(earth, spot(RUINED, 0), 2, false);
            }
        });
    }

    private static void place(ServerLevel level, ServerPlayer player, BlockPos pos) {
        ItemStack stack = new ItemStack(ModItems.DATA_MONOLITH.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        BlockPlaceContext context = new BlockPlaceContext(level, player, InteractionHand.MAIN_HAND, stack, new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false));
        ((BlockItem) stack.getItem()).place(context);
    }

    @GameTest(template = "empty", timeoutTicks = 200, batch = BATCH)
    public static void aMonolithStandsOnHealedGroundOneToASector(GameTestHelper helper) {
        onEarth(helper, earth -> {
            ServerPlayer player = TestPlayers.survivalOnRuinedEarth(helper, spot(HEALED, 0).getX() + 0.5, Y + 2, spot(HEALED, 0).getZ() + 0.5);
            try {
                place(earth, player, spot(RUINED, 0));
                helper.assertTrue(earth.getBlockState(spot(RUINED, 0)).isAir(), "it stood on ruined ground");

                place(earth, player, spot(HEALED, 0));
                helper.assertTrue(earth.getBlockState(spot(HEALED, 0)).is(ModBlocks.DATA_MONOLITH.get()), "it would not stand on healed ground");
                helper.assertTrue(Monoliths.in(earth, HEALED).isPresent(), "the list did not hear of it");

                place(earth, player, spot(HEALED, 8));
                helper.assertTrue(earth.getBlockState(spot(HEALED, 8)).isAir(), "a second one stood in the sector");

                // Gone, it gives the sector back.
                earth.setBlock(spot(HEALED, 0), Blocks.AIR.defaultBlockState(), 3);
                helper.assertTrue(Monoliths.in(earth, HEALED).isEmpty(), "the list kept one that has gone");
                place(earth, player, spot(HEALED, 8));
                helper.assertTrue(earth.getBlockState(spot(HEALED, 8)).is(ModBlocks.DATA_MONOLITH.get()), "the sector stayed taken");
                helper.succeed();
            } finally {
                TestPlayers.remove(player);
            }
        });
    }

    /** Nowhere but Earth, though space has coordinates that fall inside a sector. */
    @GameTest(template = "empty", timeoutTicks = 200, batch = BATCH)
    public static void aMonolithStandsOnlyOnEarth(GameTestHelper helper) {
        BlockPos pos = spot(HEALED, 0);
        NaniteGameTests.inLoadedArea(helper, pos, 1, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            SectorMap before = SectorMap.of(earth(helper));
            EarthRestoration.set(earth(helper), new SectorMap(1 << HEALED));
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 3, pos.getZ() + 0.5);
            try {
                place(space, player, pos);
                helper.assertTrue(space.getBlockState(pos).isAir(), "it stood in deep space");
                helper.succeed();
            } finally {
                EarthRestoration.set(earth(helper), before);
                TestPlayers.remove(player);
            }
        });
    }

    @GameTest(template = "empty", timeoutTicks = 300, batch = BATCH)
    public static void aMonolithRunsOnForgeEnergyAndGoesDark(GameTestHelper helper) {
        ServerLevel earth = earth(helper);
        BlockPos pos = spot(9, 0);
        SpireGameTests.forceChunks(earth, pos, 2, true);
        helper.runAfterDelay(5, () -> {
            earth.setBlock(pos, ModBlocks.DATA_MONOLITH.get().defaultBlockState(), 3);
            MonolithBlockEntity monolith = (MonolithBlockEntity) earth.getBlockEntity(pos);
            int perTick = Config.MONOLITH_FE_PER_TICK.get();
            var energy = earth.getCapability(Capabilities.EnergyStorage.BLOCK, pos, null);
            helper.assertTrue(energy != null, "no energy capability");
            helper.assertTrue(energy.extractEnergy(10, false) == 0, "energy came out");
            energy.receiveEnergy(perTick * (RelayPower.RESTART_TICKS + 3), false);
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(earth.getBlockState(pos).getValue(MonolithBlock.LIT), "it stayed dark with power: " + monolith.storedEnergy()))
                    .thenWaitUntil(() -> helper.assertFalse(earth.getBlockState(pos).getValue(MonolithBlock.LIT), "it stayed lit with no power: " + monolith.storedEnergy()))
                    .thenExecute(() -> {
                        earth.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                        SpireGameTests.forceChunks(earth, pos, 2, false);
                    })
                    .thenSucceed();
        });
    }

    /** A funnel can empty the slots and nothing can fill them, and they last through a save. */
    @GameTest(template = "empty", timeoutTicks = 200, batch = BATCH)
    public static void tributesComeOutAndNothingGoesIn(GameTestHelper helper) {
        ServerLevel earth = earth(helper);
        BlockPos pos = spot(10, 0);
        SpireGameTests.forceChunks(earth, pos, 2, true);
        helper.runAfterDelay(5, () -> {
            earth.setBlock(pos, ModBlocks.DATA_MONOLITH.get().defaultBlockState(), 3);
            MonolithBlockEntity monolith = (MonolithBlockEntity) earth.getBlockEntity(pos);
            monolith.tributes().setStackInSlot(0, new ItemStack(Items.WHEAT, 5));

            var saved = monolith.saveWithoutMetadata(earth.registryAccess());
            MonolithBlockEntity loaded = new MonolithBlockEntity(pos, earth.getBlockState(pos));
            loaded.loadWithComponents(saved, earth.registryAccess());
            helper.assertTrue(loaded.tributes().getStackInSlot(0).getCount() == 5, "the slots did not last a save");

            var slots = earth.getCapability(Capabilities.ItemHandler.BLOCK, pos, null);
            helper.assertTrue(slots != null && slots.getSlots() == MonolithBlockEntity.SLOTS, "no slots to empty");
            ItemStack left = slots.insertItem(1, new ItemStack(Items.STONE, 3), false);
            helper.assertTrue(left.getCount() == 3 && monolith.tributes().getStackInSlot(1).isEmpty(), "something went in");
            helper.assertTrue(slots.extractItem(0, 5, false).getCount() == 5, "a funnel could not take the tribute");
            earth.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            SpireGameTests.forceChunks(earth, pos, 2, false);
            helper.succeed();
        });
    }
}
