package com.voidreclaimer.gametest.ships;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.gametest.HeldDecks;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.ship.jump.JumpDriveBlockEntity;
import com.voidreclaimer.ship.jump.JumpDrives;
import com.voidreclaimer.space.ModDimensions;
import java.util.List;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Quaterniond;

/** The Jump Drive's charge (jump drive PR 3; the Jump Drive page, rows {@code n1119l-jump-*}): taken at a capped rate, kept, pooled per vessel. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class JumpDriveGameTests {
    private static final BlockPos DRIVES = new BlockPos(555_000, 230, 0);

    private JumpDriveGameTests() {}

    /**
     * Two drives on a deck pool their charge and a drive in the world off it is a pool of its own; a drive takes at most its charge rate in
     * a tick from every source together, gives none back, spends no more than it holds and keeps its charge through a save.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aDriveChargesAtItsRateKeepsItAndTheDrivesAboardOneVesselPool(GameTestHelper helper) {
        ServerLevel space = helper.getLevel().getServer().getLevel(ModDimensions.DEEP_SPACE);
        BlockPos alone = DRIVES.offset(0, 0, 9);
        TestAreas.inEntityTickingArea(helper, space, DRIVES, 3, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, DRIVES, 2, new Quaterniond(), (level, top) -> {
                level.setBlock(top.offset(-1, 0, 0), ModBlocks.JUMP_DRIVE.get().defaultBlockState(), 3);
                level.setBlock(top.offset(1, 0, 0), ModBlocks.JUMP_DRIVE.get().defaultBlockState(), 3);
            });
            space.setBlock(alone, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
            space.setBlock(alone, ModBlocks.JUMP_DRIVE.get().defaultBlockState(), 3);
            helper.runAfterDelay(5, () -> {
                List<JumpDriveBlockEntity> aboard = JumpDrives.aboard(space, deck.ship());
                helper.assertTrue(aboard.size() == 2, "the deck carries " + aboard.size() + " drives, not 2");
                JumpDriveBlockEntity first = aboard.get(0);
                JumpDriveBlockEntity second = aboard.get(1);
                long rate = Config.JUMP_CHARGE_RATE.get();

                IEnergyStorage cable = space.getCapability(Capabilities.EnergyStorage.BLOCK, first.getBlockPos(), Direction.UP);
                IEnergyStorage other = space.getCapability(Capabilities.EnergyStorage.BLOCK, first.getBlockPos(), Direction.NORTH);
                helper.assertTrue(cable != null && other != null, "a drive offers no Forge Energy to a cable");
                int took = cable.receiveEnergy(Integer.MAX_VALUE, false);
                int tookAgain = other.receiveEnergy(Integer.MAX_VALUE, false);
                helper.assertTrue(took == rate && tookAgain == 0, String.format(Locale.ROOT,
                        "in one tick a drive took %d and then %d more, not %d in all", took, tookAgain, rate));
                helper.assertTrue(cable.extractEnergy(Integer.MAX_VALUE, false) == 0 && !cable.canExtract() && first.stored() == rate,
                        "a cable drained the drive: it holds " + first.stored());
                second.energy().receiveEnergy(Integer.MAX_VALUE, false);

                JumpDrives.Pool pool = JumpDrives.pool(space, first.getBlockPos());
                long buffer = Config.JUMP_BUFFER.get();
                helper.assertTrue(pool.drives() == 2 && pool.stored() == 2 * rate && pool.capacity() == 2 * buffer, "the deck's pool is " + pool);
                JumpDriveBlockEntity lone = (JumpDriveBlockEntity) space.getBlockEntity(alone);
                JumpDrives.Pool own = JumpDrives.pool(space, alone);
                helper.assertTrue(lone != null && own.drives() == 1 && own.stored() == 0 && own.capacity() == buffer, "a drive off the deck pools as " + own);

                helper.runAfterDelay(1, () -> {
                    int nextTick = cable.receiveEnergy(Integer.MAX_VALUE, false);
                    helper.assertTrue(nextTick == rate && first.stored() == 2 * rate, "the next tick it took " + nextTick + " and holds " + first.stored());
                    helper.assertTrue(first.spend(10 * rate) == 2 * rate && first.stored() == 0, "it spent more than it held: " + first.stored());
                    second.energy().receiveEnergy(Integer.MAX_VALUE, false);
                    long held = second.stored();
                    java.util.UUID owner = java.util.UUID.fromString("5a1e0000-0000-4000-8000-00000000c0de");
                    second.setOwner(owner);
                    CompoundTag saved = second.saveWithFullMetadata(space.registryAccess());
                    JumpDriveBlockEntity loaded = new JumpDriveBlockEntity(second.getBlockPos(), second.getBlockState());
                    loaded.loadWithComponents(saved, space.registryAccess());
                    helper.assertTrue(held == 2 * rate && loaded.stored() == held, "a save kept " + loaded.stored() + " of " + held);
                    helper.assertTrue(loaded.owner().equals(java.util.Optional.of(owner)), "a save kept the owner as " + loaded.owner());
                    JumpDriveBlockEntity unowned = new JumpDriveBlockEntity(first.getBlockPos(), first.getBlockState());
                    unowned.loadWithComponents(first.saveWithFullMetadata(space.registryAccess()), space.registryAccess());
                    helper.assertTrue(unowned.owner().isEmpty(), "a drive no one placed loaded with an owner: " + unowned.owner());
                    space.removeBlock(alone, false);
                    deck.remove(space);
                    helper.succeed();
                });
            });
        });
    }
}
