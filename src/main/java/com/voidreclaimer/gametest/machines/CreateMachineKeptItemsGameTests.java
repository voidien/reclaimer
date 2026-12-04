package com.voidreclaimer.gametest.machines;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.gametest.KeptHandlerChecks;
import com.voidreclaimer.gametest.KeptHandlerChecks.Slots;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.machine.CloudSiphonBlockEntity;
import com.voidreclaimer.machine.HeaterBlockEntity;
import com.voidreclaimer.machine.PayloadChamberBlockEntity;
import com.voidreclaimer.machine.SpinnerBlockEntity;
import com.voidreclaimer.machine.SteamTurbineBlockEntity;
import com.voidreclaimer.registry.ModBlocks;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.ItemStackHandler;

/**
 * n1201a-x-machine-unread, the last five: the Cloud Siphon, the Spinner, the Steam Turbine, the Heater and the Payload Chamber keep a saved
 * stack they can't read whole (a gone mod's item, or one with a gone mod's component) as saved, and their item carries it when they break
 * ({@link KeptHandlerChecks#check}). The Spinner's and the Steam Turbine's slots keep their places: a stack saved for a slot it can't have
 * is kept, never moved into the other.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public class CreateMachineKeptItemsGameTests {
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aCloudSiphonKeepsWhatItsSlotsCantRead(GameTestHelper helper) {
        KeptHandlerChecks.check(helper, new BlockPos(660_000, 80, 0), ModBlocks.CLOUD_SIPHON.get().defaultBlockState(), true, List.of(
                new Slots("inventory", be -> ((CloudSiphonBlockEntity) be).inventory())));
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aSpinnerKeepsWhatItsSlotsCantRead(GameTestHelper helper) {
        KeptHandlerChecks.check(helper, new BlockPos(661_000, 80, 0), ModBlocks.SPINNER.get().defaultBlockState(), true, List.of(
                new Slots("inventory", be -> ((SpinnerBlockEntity) be).inventory())));
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aSteamTurbineKeepsWhatItsSlotsCantRead(GameTestHelper helper) {
        KeptHandlerChecks.check(helper, new BlockPos(662_000, 80, 0), ModBlocks.STEAM_TURBINE.get().defaultBlockState(), true, List.of(
                new Slots("inventory", be -> ((SteamTurbineBlockEntity) be).inventory())));
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aHeaterKeepsWhatItsFuelSlotCantRead(GameTestHelper helper) {
        KeptHandlerChecks.check(helper, new BlockPos(663_000, 80, 0), ModBlocks.HEATER.get().defaultBlockState(), true, List.of(
                new Slots("fuel", be -> ((HeaterBlockEntity) be).fuel())));
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aPayloadChamberKeepsWhatItsSlotsCantRead(GameTestHelper helper) {
        KeptHandlerChecks.check(helper, new BlockPos(664_000, 80, 0), ModBlocks.PAYLOAD_CHAMBER.get().defaultBlockState(), true, List.of(
                new Slots("inventory", be -> ((PayloadChamberBlockEntity) be).inventory())));
    }

    /** A Spinner saved with two stacks for its input: the second is kept as saved, never moved into its output, and drops when it breaks. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aSpinnerKeepsAStackWithNoRoomInItsOwnSlot(GameTestHelper helper) {
        keptInItsPlace(helper, new BlockPos(665_000, 80, 0), ModBlocks.SPINNER.get().defaultBlockState(), be -> ((SpinnerBlockEntity) be).inventory(), 0);
    }

    /** A Steam Turbine saved with two stacks for its fuel: the second is kept as saved, never moved into its ice slot, and drops when it breaks. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aSteamTurbineKeepsAStackWithNoRoomInItsOwnSlot(GameTestHelper helper) {
        keptInItsPlace(helper, new BlockPos(666_000, 80, 0), ModBlocks.STEAM_TURBINE.get().defaultBlockState(),
                be -> ((SteamTurbineBlockEntity) be).inventory(), SteamTurbineBlockEntity.FUEL);
    }

    /**
     * {@code state}'s two slots saved with a coal for {@code slot} twice: the first goes in, the second is kept as saved with its slot and
     * written back, the other slot stays empty, it counts as keeping nothing it can't read ({@code KeepsUnread.keepsAny}), and broken, the
     * block drops both.
     */
    private static void keptInItsPlace(GameTestHelper helper, BlockPos pos, BlockState state, java.util.function.Function<BlockEntity, ItemStackHandler> slots,
                                       int slot) {
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            HolderLookup.Provider registries = level.registryAccess();
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            level.setBlock(pos, state, 3);
            BlockEntity be = level.getBlockEntity(pos);
            ListTag items = new ListTag();
            for (int i = 0; i < 2; i++) {
                CompoundTag coal = (CompoundTag) new ItemStack(Items.COAL).save(registries);
                coal.putInt("Slot", slot);
                items.add(coal);
            }
            CompoundTag inventory = new CompoundTag();
            inventory.put("Items", items);
            inventory.putInt("Size", 2);
            CompoundTag saved = new CompoundTag();
            saved.put("inventory", inventory);
            be.loadCustomOnly(saved, registries);
            ItemStackHandler handler = slots.apply(be);
            helper.assertTrue(handler.getStackInSlot(slot).is(Items.COAL) && handler.getStackInSlot(1 - slot).isEmpty(),
                    "saved with two coal for slot " + slot + ", the slots read as " + List.of(handler.getStackInSlot(0), handler.getStackInSlot(1)));
            ListTag written = be.saveCustomOnly(registries).getCompound("inventory").getList("Items", Tag.TAG_COMPOUND);
            helper.assertTrue(written.size() == 2 && written.getCompound(1).getInt("Slot") == slot, "the slots were written back as " + written);
            // It keeps nothing it can't read: a Salvage Tool may take it apart, and blown up it drops by the explosion's chance alone.
            helper.assertTrue(!com.voidreclaimer.registry.KeepsUnread.keepsAny(be), "keeping only a stack it can read, the block counts as keeping one it can't");
            level.destroyBlock(pos, true);
            List<ItemEntity> dropped = level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(3.0));
            int coal = dropped.stream().filter(entity -> entity.getItem().is(Items.COAL)).mapToInt(entity -> entity.getItem().getCount()).sum();
            dropped.forEach(net.minecraft.world.entity.Entity::discard);
            helper.assertTrue(coal == 2, "broken, the block dropped " + coal + " coal");
            helper.succeed();
        });
    }
}
