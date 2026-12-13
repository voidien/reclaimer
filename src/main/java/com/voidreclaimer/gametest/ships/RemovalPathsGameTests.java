package com.voidreclaimer.gametest.ships;

import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.ships.RemovalPaths.Path;
import com.voidreclaimer.gametest.ships.RemovalPaths.Subject;
import com.voidreclaimer.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Item-holding blocks taken through every removal by one call ({@link RemovalPaths}): each item they held ends up exactly once, wherever it
 * went, and what a body broke or salvaged in zero-G lies at rest. A Spinner is not salvageable, so salvage is skipped for it by name; a
 * body's break (and salvage, of the locker) tosses what a Relic Locker or a Spinner held (known issue removal-paths-helper, named where
 * it passes); an Uplink Seat
 * (salvageable in the GameTest pack) goes through all six, its shields at rest.
 */
@GameTestHolder(AeronauticsGameTests.NAMESPACE)
@PrefixGameTestTemplate(false)
public final class RemovalPathsGameTests {
    private RemovalPathsGameTests() {}

    private static final String NOT_SALVAGEABLE = "not in #void_reclaimer:salvageable";
    /** Known issue: a body's break or salvage in zero-G leaves the block's loot at rest but tosses what it held, dropped from its onRemove. */
    private static final String TOSSED = "removal-paths-helper";

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aRelicLockerKeepsEveryItemOnceThroughEveryRemoval(GameTestHelper helper) {
        BlockPos pos = new BlockPos(936_000, 200, 3_000);
        TestAreas.inLoadedArea(helper, pos, 3, () -> RemovalPaths.run(helper, pos,
                Subject.of("relic locker", () -> ModBlocks.RELIC_LOCKER.get().defaultBlockState(), entity -> {
                    ((Container) entity).setItem(0, new ItemStack(Items.DIAMOND, 3));
                    ((Container) entity).setItem(5, new ItemStack(Items.EMERALD, 2));
                }).tossed(Path.PLAYER_BREAK, TOSSED).tossed(Path.SALVAGE, TOSSED)));
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void anUplinkSeatKeepsEveryShieldOnceThroughEveryRemoval(GameTestHelper helper) {
        BlockPos pos = new BlockPos(937_000, 200, 3_000);
        TestAreas.inLoadedArea(helper, pos, 3, () -> RemovalPaths.run(helper, pos,
                Subject.of("uplink seat", () -> ModBlocks.UPLINK_SEAT.get().defaultBlockState(), entity -> {
                    var registries = entity.getLevel().registryAccess();
                    CompoundTag shields = new CompoundTag();
                    shields.put("ion_shield", new ItemStack(Items.DIAMOND).save(registries));
                    ListTag kept = new ListTag();
                    kept.add(new ItemStack(Items.EMERALD, 2).save(registries));
                    shields.put("kept_ion_shields", kept);
                    entity.loadCustomOnly(shields, registries);
                })));
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aSpinnerKeepsEveryItemOnceThroughEveryRemoval(GameTestHelper helper) {
        BlockPos pos = new BlockPos(938_000, 200, 3_000);
        TestAreas.inLoadedArea(helper, pos, 3, () -> RemovalPaths.run(helper, pos,
                Subject.of("spinner", () -> ModBlocks.SPINNER.get().defaultBlockState(),
                        entity -> ((com.voidreclaimer.machine.HoldsItems) entity).inventory().setStackInSlot(0, new ItemStack(Items.IRON_NUGGET, 5)))
                        .skip(Path.SALVAGE, NOT_SALVAGEABLE).tossed(Path.PLAYER_BREAK, TOSSED)));
    }
}
