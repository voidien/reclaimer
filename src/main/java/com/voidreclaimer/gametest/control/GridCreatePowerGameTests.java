package com.voidreclaimer.gametest.control;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.kinetics.belt.item.BeltConnectorItem;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.control.GridCensus;
import com.voidreclaimer.datagen.ModBlockTagsProvider;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestGrids;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.ship.Ships;
import java.util.Set;
import java.util.TreeSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Create's plain power parts take no row of the Control Panel's grid (the owner's answer {@code n1203s-grid-hide-create-power}): on the
 * {@link TestGrids} deck, a gearbox and a belt aboard are hidden and a clutch, which has a redstone state, is listed. Every id the
 * datagen list names is a real Create block in {@code #void_reclaimer:control_panel_hidden}: the entries are optional, so a misspelled
 * one would load as nothing without a word.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class GridCreatePowerGameTests {
    private GridCreatePowerGameTests() {}

    private static final ResourceLocation GEARBOX = ResourceLocation.fromNamespaceAndPath("create", "gearbox");
    private static final ResourceLocation BELT = ResourceLocation.fromNamespaceAndPath("create", "belt");
    private static final ResourceLocation CLUTCH = ResourceLocation.fromNamespaceAndPath("create", "clutch");

    /** The test deck with a gearbox, a two-block belt and a clutch on its top hides the gearbox and the belt and lists the clutch. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aDecksGearboxAndBeltAreHiddenAndItsClutchListed(GameTestHelper helper) {
        for (String carrier : ModBlockTagsProvider.CREATE_POWER_CARRIERS) {
            ResourceLocation id = ResourceLocation.fromNamespaceAndPath("create", carrier);
            Block block = BuiltInRegistries.BLOCK.getOptional(id).orElse(null);
            helper.assertTrue(block != null, "the hidden list names " + id + ", which Create does not register");
            helper.assertTrue(block.defaultBlockState().is(ModBlocks.CONTROL_PANEL_HIDDEN), id + " is not in #void_reclaimer:control_panel_hidden");
        }
        helper.assertFalse(AllBlocks.CLUTCH.getDefaultState().is(ModBlocks.CONTROL_PANEL_HIDDEN), "the clutch, which has a redstone state, is hidden");
        BlockPos pos = new BlockPos(771_000, 230, 3_000);
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            TestGrids.Grid grid = TestGrids.build(space, pos, (level, top) -> {
                level.setBlock(top.offset(-2, 0, 2), AllBlocks.GEARBOX.getDefaultState(), 3);
                level.setBlock(top.offset(2, 0, 0), AllBlocks.CLUTCH.getDefaultState(), 3);
                // A belt along z on the deck's west edge, between two shafts across it, as a player's belt connector lays one.
                var shaft = AllBlocks.SHAFT.getDefaultState().setValue(BlockStateProperties.AXIS, Direction.Axis.X);
                level.setBlock(top.offset(-TestGrids.HALF, 0, -1), shaft, 3);
                level.setBlock(top.offset(-TestGrids.HALF, 0, 1), shaft, 3);
                BeltConnectorItem.createBelts(level, top.offset(-TestGrids.HALF, 0, -1), top.offset(-TestGrids.HALF, 0, 1));
            });
            helper.runAfterDelay(5, () -> {
                try {
                    Set<ResourceLocation> aboard = new TreeSet<>();
                    Ships.entitiesOf(space, grid.deck().ship()).forEach(entity -> aboard.add(BuiltInRegistries.BLOCK.getKey(entity.getBlockState().getBlock())));
                    helper.assertTrue(aboard.contains(GEARBOX) && aboard.contains(BELT) && aboard.contains(CLUTCH),
                            "the deck does not carry a gearbox, a belt and a clutch with their block entities: " + aboard);
                    GridCensus.Look look = GridCensus.of(space, grid.deck().ship(), 0);
                    Set<ResourceLocation> listed = new TreeSet<>();
                    for (var row : look.rows().rows()) {
                        listed.add(row.block());
                    }
                    helper.assertTrue(listed.contains(CLUTCH), "the deck's grid does not list its clutch: " + listed);
                    helper.assertFalse(listed.contains(GEARBOX), "the deck's grid lists its gearbox: " + listed);
                    helper.assertFalse(listed.contains(BELT), "the deck's grid lists its belt: " + listed);
                } finally {
                    grid.remove(space);
                }
                helper.succeed();
            });
        });
    }
}
