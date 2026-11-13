package com.voidreclaimer.gametest;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.fabricator.FabricatorBlockEntity;
import com.voidreclaimer.link.IonShieldable;
import com.voidreclaimer.railgun.RailgunEnd;
import com.voidreclaimer.registry.ModBlocks;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Extensibility rule 9 for the blocks that hold items: a saved stack that can't be read whole, an item from a mod that has gone or a known
 * item with a gone mod's component, is kept as saved and written back unchanged, never dropped or read stripped of that part. One that can be
 * read again comes back into an empty slot; one put into its slot meanwhile keeps the slot.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public class KeptItemsGameTests {
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aStationCoreKeepsWhatItCantRead(GameTestHelper helper) {
        BlockPos pos = new BlockPos(410_000, 80, 0);
        container(helper, pos, ModBlocks.STATION_CORE.get().defaultBlockState(), be -> (Container) be, (be, registries) -> {
            // A slot past the plain container's 256 is saved apart, as a slot and an item.
            CompoundTag tag = plainSaved(registries);
            ListTag more = new ListTag();
            more.add(moreEntry(300, gone("gone_mod:far")));
            more.add(moreEntry(301, new ItemStack(Items.APPLE).save(registries)));
            tag.put("more_items", more);
            be.loadCustomOnly(tag, registries);
            Container core = (Container) be;
            helper.assertTrue(core.getItem(301).is(Items.APPLE) && core.getItem(300).isEmpty(), "the far slots read as " + core.getItem(300) + ", " + core.getItem(301));
            ListTag savedMore = be.saveCustomOnly(registries).getList("more_items", Tag.TAG_COMPOUND);
            helper.assertTrue(ids(savedMore, entry -> entry.getCompound("item")).equals(List.of("minecraft:apple", "gone_mod:far"))
                    && savedMore.getCompound(1).getInt("slot") == 300, "the far slots were written back as " + savedMore);
        });
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aRelicLockerKeepsWhatItCantRead(GameTestHelper helper) {
        container(helper, new BlockPos(411_000, 80, 0), ModBlocks.RELIC_LOCKER.get().defaultBlockState(), be -> (Container) be, null);
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aRailgunCrateKeepsWhatItCantRead(GameTestHelper helper) {
        container(helper, new BlockPos(412_000, 80, 0), ModBlocks.CARGO_RAILGUN.get().defaultBlockState(), be -> ((RailgunEnd) be).crate(), null);
    }

    /** The pattern's ghosts: one that can't be read is kept until its cell is laid again, and the pattern runs no recipe meanwhile. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aFabricatorPatternKeepsWhatItCantRead(GameTestHelper helper) {
        BlockPos pos = new BlockPos(413_000, 80, 0);
        NaniteGameTests.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            HolderLookup.Provider registries = level.registryAccess();
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            level.setBlock(pos, ModBlocks.FABRICATOR.get().defaultBlockState(), 3);
            FabricatorBlockEntity fabricator = (FabricatorBlockEntity) level.getBlockEntity(pos);
            // Planks over planks make sticks; the gone cell under them would make it another recipe if it were read as empty.
            CompoundTag laid = new CompoundTag();
            ListTag items = new ListTag();
            items.add(slotted(new ItemStack(Items.OAK_PLANKS).save(registries), 1));
            items.add(slotted(new ItemStack(Items.OAK_PLANKS).save(registries), 4));
            items.add(slotted(gone("gone_mod:ghost"), 7));
            laid.put("Items", items);
            CompoundTag tag = new CompoundTag();
            tag.put("pattern", laid);
            fabricator.loadCustomOnly(tag, registries);
            helper.assertTrue(fabricator.pattern().get(4).is(Items.OAK_PLANKS) && fabricator.pattern().get(7).isEmpty(), "the pattern read as " + fabricator.pattern());
            helper.assertTrue(fabricator.patternRecipe() == null, "a pattern with a cell it can't read runs " + fabricator.patternRecipe());
            ListTag saved = fabricator.saveCustomOnly(registries).getCompound("pattern").getList("Items", Tag.TAG_COMPOUND);
            helper.assertTrue(ids(saved, entry -> entry).equals(List.of("minecraft:oak_planks", "minecraft:oak_planks", "gone_mod:ghost"))
                    && saved.getCompound(2).getByte("Slot") == 7, "the pattern was written back as " + saved);
            fabricator.setPattern(7, ItemStack.EMPTY);
            ListTag emptied = fabricator.saveCustomOnly(registries).getCompound("pattern").getList("Items", Tag.TAG_COMPOUND);
            helper.assertTrue(ids(emptied, entry -> entry).equals(List.of("minecraft:oak_planks", "minecraft:oak_planks")) && fabricator.patternRecipe() != null,
                    "emptying the cell left " + emptied + ", recipe " + fabricator.patternRecipe());
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aRelayKeepsAnIonShieldItCantRead(GameTestHelper helper) {
        ionShield(helper, new BlockPos(414_000, 80, 0), ModBlocks.RELAY.get().defaultBlockState());
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void anUplinkSeatKeepsAnIonShieldItCantRead(GameTestHelper helper) {
        ionShield(helper, new BlockPos(415_000, 80, 0), ModBlocks.UPLINK_SEAT.get().defaultBlockState());
    }

    private static void ionShield(GameTestHelper helper, BlockPos pos, BlockState state) {
        NaniteGameTests.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            HolderLookup.Provider registries = level.registryAccess();
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            level.setBlock(pos, state, 3);
            BlockEntity be = level.getBlockEntity(pos);
            IonShieldable holder = (IonShieldable) be;
            CompoundTag tag = new CompoundTag();
            tag.put("ion_shield", goneComponent("minecraft:iron_ingot"));
            be.loadCustomOnly(tag, registries);
            helper.assertTrue(holder.ionShield().isEmpty(), "a shield with a gone mod's component read as " + holder.ionShield());
            // One put in meanwhile takes the slot; the one it can't read waits beside it.
            holder.setIonShield(new ItemStack(Items.DIAMOND));
            CompoundTag saved = be.saveCustomOnly(registries);
            ListTag kept = saved.getList("kept_ion_shields", Tag.TAG_COMPOUND);
            helper.assertTrue(saved.getCompound("ion_shield").getString("id").equals("minecraft:diamond") && kept.size() == 1
                    && kept.getCompound(0).getCompound("components").contains("gone_mod:affix"), "the shields were written back as " + saved);
            be.loadCustomOnly(saved, registries);
            helper.assertTrue(holder.ionShield().is(Items.DIAMOND) && be.saveCustomOnly(registries).getList("kept_ion_shields", Tag.TAG_COMPOUND).size() == 1,
                    "a second load lost a shield: " + be.saveCustomOnly(registries));
            // Read again (its mod back) with the slot empty, a kept shield goes in.
            CompoundTag back = new CompoundTag();
            ListTag readable = new ListTag();
            readable.add(new ItemStack(Items.EMERALD).save(registries));
            back.put("kept_ion_shields", readable);
            be.loadCustomOnly(back, registries);
            helper.assertTrue(holder.ionShield().is(Items.EMERALD) && !be.saveCustomOnly(registries).contains("kept_ion_shields"),
                    "a kept shield that can be read didn't come back: " + be.saveCustomOnly(registries));
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            helper.succeed();
        });
    }

    /**
     * A container saved with a stick in slot 0, a gone mod's item in slot 1, an iron pickaxe with a gone mod's component in slot 2 and a
     * diamond, readable, saved for slot 0 too: the stick and the diamond read (the diamond into the first empty slot), the other two are kept as
     * saved and written back, and an apple put into slot 1 meanwhile keeps it through a save and a load.
     */
    private static void container(GameTestHelper helper, BlockPos pos, BlockState state, Function<BlockEntity, Container> slots, More more) {
        NaniteGameTests.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            HolderLookup.Provider registries = level.registryAccess();
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            level.setBlock(pos, state, 3);
            BlockEntity be = level.getBlockEntity(pos);
            Container container = slots.apply(be);
            be.loadCustomOnly(plainSaved(registries), registries);
            helper.assertTrue(container.getItem(0).is(Items.STICK) && container.getItem(1).isEmpty() && container.getItem(2).isEmpty()
                    && container.getItem(3).is(Items.DIAMOND), "the slots read as " + describe(container));
            ListTag saved = be.saveCustomOnly(registries).getList("Items", Tag.TAG_COMPOUND);
            helper.assertTrue(ids(saved, entry -> entry).equals(List.of("minecraft:stick", "minecraft:diamond", "gone_mod:part", "minecraft:iron_pickaxe")),
                    "the slots were written back as " + saved);
            CompoundTag pickaxe = saved.getCompound(3);
            helper.assertTrue(pickaxe.getCompound("components").contains("gone_mod:affix") && pickaxe.getByte("Slot") == 2 && saved.getCompound(2).getByte("Slot") == 1,
                    "what it can't read wasn't kept whole, as saved: " + saved);

            container.setItem(1, new ItemStack(Items.APPLE));
            CompoundTag again = be.saveCustomOnly(registries);
            be.loadCustomOnly(again, registries);
            ListTag twice = be.saveCustomOnly(registries).getList("Items", Tag.TAG_COMPOUND);
            helper.assertTrue(container.getItem(1).is(Items.APPLE)
                            && ids(twice, entry -> entry).equals(List.of("minecraft:stick", "minecraft:apple", "minecraft:diamond", "gone_mod:part", "minecraft:iron_pickaxe")),
                    "an item put into a kept item's slot, saved and loaded, left " + twice);
            if (more != null) {
                more.check(be, registries);
            }
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            helper.succeed();
        });
    }

    private interface More {
        void check(BlockEntity be, HolderLookup.Provider registries);
    }

    private static CompoundTag plainSaved(HolderLookup.Provider registries) {
        ListTag items = new ListTag();
        items.add(slotted(new ItemStack(Items.STICK).save(registries), 0));
        items.add(slotted(gone("gone_mod:part"), 1));
        items.add(slotted(goneComponent("minecraft:iron_pickaxe"), 2));
        items.add(slotted(new ItemStack(Items.DIAMOND).save(registries), 0));
        CompoundTag tag = new CompoundTag();
        tag.put("Items", items);
        return tag;
    }

    private static CompoundTag slotted(Tag item, int slot) {
        CompoundTag entry = ((CompoundTag) item).copy();
        entry.putByte("Slot", (byte) slot);
        return entry;
    }

    private static CompoundTag moreEntry(int slot, Tag item) {
        CompoundTag entry = new CompoundTag();
        entry.putInt("slot", slot);
        entry.put("item", item);
        return entry;
    }

    private static CompoundTag gone(String id) {
        CompoundTag item = new CompoundTag();
        item.putString("id", id);
        item.putInt("count", 1);
        return item;
    }

    private static CompoundTag goneComponent(String id) {
        CompoundTag item = gone(id);
        CompoundTag components = new CompoundTag();
        components.putInt("gone_mod:affix", 1);
        item.put("components", components);
        return item;
    }

    private static List<String> ids(ListTag list, Function<CompoundTag, CompoundTag> stackOf) {
        List<String> ids = new ArrayList<>();
        for (int i = 0; i < list.size(); i++) {
            ids.add(stackOf.apply(list.getCompound(i)).getString("id"));
        }
        return ids;
    }

    private static String describe(Container container) {
        List<String> shown = new ArrayList<>();
        for (int slot = 0; slot < Math.min(5, container.getContainerSize()); slot++) {
            shown.add(container.getItem(slot).toString());
        }
        return shown.toString();
    }
}
