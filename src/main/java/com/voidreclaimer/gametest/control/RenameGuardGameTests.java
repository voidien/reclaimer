package com.voidreclaimer.gametest.control;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.control.BlockNames;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.registry.ModBlocks;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** A block in {@code #void_reclaimer:control_panel_no_rename} keeps its own name, whoever asks (rename-guard-tag, the owner's answer cp-rename-guard). */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class RenameGuardGameTests {
    private RenameGuardGameTests() {}

    private static final BlockPos SPOT = new BlockPos(792_000, 80, 0);

    private static String key(Component refusal) {
        return refusal == null ? "none" : refusal.getContents() instanceof TranslatableContents translatable ? translatable.getKey() : refusal.getString();
    }

    /**
     * The GameTest pack puts the vanilla barrel in the tag: a named barrel's rename, and the empty name that would clear it, are refused
     * with "That block keeps its own name", and it keeps its name; a chest beside it, not in the tag, takes a rename.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aBlockADatapackGuardsKeepsItsNameAndAnotherRenames(GameTestHelper helper) {
        TestAreas.inLoadedArea(helper, SPOT, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            BlockPos barrelPos = SPOT.offset(2, 0, 0);
            BlockPos chestPos = SPOT.offset(4, 0, 0);
            try {
                helper.assertTrue(Blocks.BARREL.defaultBlockState().is(ModBlocks.CONTROL_PANEL_NO_RENAME), "the GameTest pack does not tag the barrel");
                helper.assertFalse(Blocks.CHEST.defaultBlockState().is(ModBlocks.CONTROL_PANEL_NO_RENAME), "the chest is tagged no_rename");
                level.setBlock(barrelPos, Blocks.BARREL.defaultBlockState(), 3);
                level.setBlock(chestPos, Blocks.CHEST.defaultBlockState(), 3);
                BlockEntity barrel = level.getBlockEntity(barrelPos);
                BlockEntity chest = level.getBlockEntity(chestPos);
                // Named as a placed named barrel would be: the name its item carried.
                barrel.applyComponents(DataComponentMap.EMPTY, DataComponentPatch.builder().set(DataComponents.CUSTOM_NAME, Component.literal("Grain")).build());
                helper.assertTrue("Grain".equals(BlockNames.name(barrel)), "the barrel was not named Grain to start: " + BlockNames.name(barrel));

                String refusal = key(BlockNames.refusal(barrel));
                helper.assertTrue(BlockNames.NO_RENAME.equals(refusal), "the barrel's refusal is " + refusal + ", want " + BlockNames.NO_RENAME);
                for (String asked : List.of("Seed", "")) {
                    helper.assertFalse(BlockNames.rename(barrel, asked, null), "the barrel's rename to '" + asked + "' was let through");
                    helper.assertTrue("Grain".equals(BlockNames.name(barrel)), "the barrel's name is " + BlockNames.name(barrel) + " after a refused rename to '" + asked + "'");
                }

                helper.assertTrue(BlockNames.refusal(chest) == null, "the chest is refused: " + key(BlockNames.refusal(chest)));
                helper.assertTrue(BlockNames.rename(chest, "Vault", null), "the chest's rename was refused");
                helper.assertTrue("Vault".equals(BlockNames.name(chest)), "the chest's name is " + BlockNames.name(chest) + ", not Vault");
                helper.succeed();
            } finally {
                level.setBlock(barrelPos, Blocks.AIR.defaultBlockState(), 3);
                level.setBlock(chestPos, Blocks.AIR.defaultBlockState(), 3);
            }
        });
    }
}
