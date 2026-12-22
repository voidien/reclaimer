package com.voidreclaimer.gametest.cc;

import com.simibubi.create.AllItems;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.filtering.FilteringBehaviour;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.compat.cc.CCCompat;
import com.voidreclaimer.compat.cc.StorageLabelPeripheral;
import com.voidreclaimer.fabricator.StorageLabelBlockEntity;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.gametest.api.KeptItemsGameTests;
import com.voidreclaimer.registry.ModBlocks;
import dan200.computercraft.api.lua.LuaException;
import java.util.Arrays;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The Storage Label for a computer: it reads any label, sets and clears a plain item and the overflow mark, and leaves a real filter be. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class CCStorageLabelGameTests {
    private CCStorageLabelGameTests() {}

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aComputerReadsAndSetsALabel(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_616_000, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            level.setBlock(pos, ModBlocks.STORAGE_LABEL.get().defaultBlockState(), 3);
            StorageLabelBlockEntity label = (StorageLabelBlockEntity) level.getBlockEntity(pos);
            StorageLabelPeripheral lua = (StorageLabelPeripheral) CCCompat.Sources.all().stream().filter(StorageLabelPeripheral.class::isInstance).findFirst().orElseThrow();
            var found = CCPeripheralGameTests.Lookup.whole(level, pos);
            helper.assertTrue(found.methods.containsAll(java.util.List.of("getFilter", "setFilter", "clearFilter", "isOverflow", "setOverflow")), "a computer finds " + found.methods + " on a label");
            try {
                helper.assertTrue(shown(lua, label) == null && !lua.isOverflow(label), "a blank label reads " + shown(lua, label));
                helper.assertTrue(lua.setFilter(label, "minecraft:iron_ingot"), "a plain item was refused");
                helper.assertTrue(label.filter().is(net.minecraft.world.item.Items.IRON_INGOT)
                        && shown(lua, label).equals(Map.of("name", "minecraft:iron_ingot", "displayName", "Iron Ingot", "filterItem", false)), "iron reads " + shown(lua, label));
                lua.setOverflow(label, true);
                helper.assertTrue(lua.isOverflow(label) && label.filter().is(net.minecraft.world.item.Items.IRON_INGOT), "the overflow mark: " + lua.isOverflow(label) + ", " + label.filter());
                lua.setOverflow(label, false);
                helper.assertTrue(!lua.isOverflow(label), "the overflow mark stays");
                for (String bad : new String[] {"minecraft:no_such_item", "not an id", "minecraft:air", "create:filter"}) {
                    helper.assertTrue(refused(lua, label, bad) && label.filter().is(net.minecraft.world.item.Items.IRON_INGOT), "'" + bad + "' was taken: " + label.filter());
                }
                helper.assertTrue(lua.clearFilter(label) && label.filter().isEmpty(), "cleared, it shows " + label.filter());

                BlockEntityBehaviour.get(label, FilteringBehaviour.TYPE).setFilter(new ItemStack(AllItems.FILTER.get()));
                helper.assertTrue(Boolean.TRUE.equals(shown(lua, label).get("filterItem")) && "create:filter".equals(shown(lua, label).get("name")), "a List Filter reads " + shown(lua, label));
                helper.assertTrue(!lua.setFilter(label, "minecraft:iron_ingot") && !lua.clearFilter(label) && label.filter().is(AllItems.FILTER.get()),
                        "a computer replaced a real filter: " + label.filter());
            } catch (LuaException e) {
                helper.fail("refused: " + e.getMessage());
            }
            label.clearContent();
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            helper.succeed();
        });
    }

    /**
     * A computer clears a label whose plain item can't be read, and it is blank then, and stays blank once another item was set and cleared. One
     * that keeps a filter item it can't read is not cleared, before or after a plain item is set over it: it would not be blank.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aComputerClearsAGhostItCantReadAndNotAFilter(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_705_000, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            StorageLabelPeripheral lua = new StorageLabelPeripheral();
            for (String kept : new String[] {"minecraft:iron_ingot", "create:filter"}) {
                boolean ghost = kept.startsWith("minecraft");
                for (boolean setFirst : new boolean[] {false, true}) {
                    level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                    level.setBlock(pos, ModBlocks.STORAGE_LABEL.get().defaultBlockState(), 3);
                    StorageLabelBlockEntity label = (StorageLabelBlockEntity) level.getBlockEntity(pos);
                    var saved = label.saveWithoutMetadata(level.registryAccess());
                    saved.put("Filter", KeptItemsGameTests.goneComponent(kept));
                    label.loadWithComponents(saved, level.registryAccess());
                    helper.assertTrue(label.filterUnread() && "[null, unread]".equals(Arrays.toString(lua.getFilter(label).getResult())), kept + " with a gone mod's data on it was read: " + label.filter());
                    boolean set = !setFirst || label.setPlain(new ItemStack(net.minecraft.world.item.Items.GOLD_INGOT));
                    boolean cleared = lua.clearFilter(label);
                    helper.assertTrue(set && cleared == ghost && label.isBlank() == ghost && label.filter().isEmpty() == (ghost || !setFirst)
                            && (!ghost || "[null]".equals(Arrays.toString(lua.getFilter(label).getResult()))),
                            kept + (setFirst ? ", then gold" : "") + ": set " + set + ", cleared " + cleared + ", blank " + label.isBlank() + ", shows " + label.filter());
                    label.clearContent();
                }
            }
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            helper.succeed();
        });
    }

    /** The table a computer is given for what the label shows, or null. */
    @SuppressWarnings("unchecked")
    private static Map<String, Object> shown(StorageLabelPeripheral lua, StorageLabelBlockEntity label) {
        return (Map<String, Object>) lua.getFilter(label).getResult()[0];
    }

    private static boolean refused(StorageLabelPeripheral lua, StorageLabelBlockEntity label, String item) {
        try {
            lua.setFilter(label, item);
            return false;
        } catch (LuaException e) {
            return true;
        }
    }
}
