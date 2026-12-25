package com.voidreclaimer.gametest.api;

import com.simibubi.create.AllDataComponents;
import com.simibubi.create.AllItems;
import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.blueprint.BlueprintPrinterBlockEntity;
import com.voidreclaimer.fabricator.FabricatorBlockEntity;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.link.IonShieldable;
import com.voidreclaimer.railgun.RailgunEnd;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.registry.SavedStacks;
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
            // Entries that hold nothing are let go, not kept: an empty tag, air, a count of none.
            more.add(moreEntry(302, new CompoundTag()));
            more.add(moreEntry(303, gone("minecraft:air")));
            CompoundTag none = gone("minecraft:stick");
            none.putInt("count", 0);
            more.add(moreEntry(304, none));
            tag.put("more_items", more);
            be.loadCustomOnly(tag, registries);
            Container core = (Container) be;
            helper.assertTrue(core.getItem(301).is(Items.APPLE) && core.getItem(300).isEmpty(), "the far slots read as " + core.getItem(300) + ", " + core.getItem(301));
            ListTag savedMore = be.saveCustomOnly(registries).getList("more_items", Tag.TAG_COMPOUND);
            helper.assertTrue(ids(savedMore, entry -> entry.getCompound("item")).equals(List.of("minecraft:apple", "gone_mod:far"))
                    && savedMore.getCompound(1).getInt("slot") == 300, "the far slots were written back as " + savedMore);
            // The stack it can't read in slot 300, with the two of the plain slots (0 to 255).
            saysItKeeps(helper, be, registries, 3);
        });
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aRelicLockerKeepsWhatItCantRead(GameTestHelper helper) {
        container(helper, new BlockPos(411_000, 80, 0), ModBlocks.RELIC_LOCKER.get().defaultBlockState(), be -> (Container) be, null);
    }

    /**
     * A locker given a loot table after it kept what it can't read (L134): saved, it writes the loot table and what it kept, not its
     * readable slots (as vanilla); loaded, it keeps them (not an air entry put beside them), through a second save; once the loot table is gone (as rolling it does), they are
     * written after its slots as before.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aRelicLockerGivenALootTableKeepsWhatItCantRead(GameTestHelper helper) {
        BlockPos pos = new BlockPos(411_000, 80, 2_000);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            HolderLookup.Provider registries = level.registryAccess();
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            level.setBlock(pos, ModBlocks.RELIC_LOCKER.get().defaultBlockState(), 3);
            var locker = (net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity) level.getBlockEntity(pos);
            locker.loadCustomOnly(plainSaved(registries), registries);
            locker.setLootTable(net.minecraft.world.level.storage.loot.BuiltInLootTables.EMPTY, 7L);
            CompoundTag saved = locker.saveCustomOnly(registries);
            List<String> keptIds = List.of("gone_mod:part", "minecraft:iron_pickaxe");
            helper.assertTrue(saved.contains("LootTable") && ids(saved.getList("Items", Tag.TAG_COMPOUND), entry -> entry).equals(keptIds),
                    "a locker given a loot table saved " + saved);
            // An entry that holds nothing (air, written by hand) is not kept.
            saved.getList("Items", Tag.TAG_COMPOUND).add(slotted(gone("minecraft:air"), 5));
            locker.loadCustomOnly(saved, registries);
            CompoundTag again = locker.saveCustomOnly(registries);
            helper.assertTrue(locker.getLootTable() != null && ids(again.getList("Items", Tag.TAG_COMPOUND), entry -> entry).equals(keptIds),
                    "loaded beside its loot table, the locker saved " + again);
            locker.setLootTable(null);
            locker.setItem(0, new ItemStack(Items.APPLE));
            ListTag rolled = locker.saveCustomOnly(registries).getList("Items", Tag.TAG_COMPOUND);
            helper.assertTrue(ids(rolled, entry -> entry).equals(List.of("minecraft:apple", "gone_mod:part", "minecraft:iron_pickaxe"))
                            && rolled.getCompound(2).getCompound("components").contains("gone_mod:affix"),
                    "its loot table gone, the locker saved " + rolled);
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aRailgunCrateKeepsWhatItCantRead(GameTestHelper helper) {
        container(helper, new BlockPos(412_000, 80, 0), ModBlocks.CARGO_RAILGUN.get().defaultBlockState(), be -> ((RailgunEnd) be).crate(), null);
    }

    /** The pattern's ghosts: one that can't be read is kept until its cell is laid again, and the pattern runs no recipe meanwhile. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aFabricatorPatternKeepsWhatItCantRead(GameTestHelper helper) {
        BlockPos pos = new BlockPos(413_000, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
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
            // The client is sent the cells it can read and how many are kept, never the kept ones, which it would log at every update.
            CompoundTag update = fabricator.getUpdateTag(registries);
            FabricatorBlockEntity seen = new FabricatorBlockEntity(pos, fabricator.getBlockState());
            seen.loadCustomOnly(update, registries);
            helper.assertTrue(ids(update.getCompound("pattern").getList("Items", Tag.TAG_COMPOUND), entry -> entry).equals(List.of("minecraft:oak_planks", "minecraft:oak_planks"))
                    && seen.keepsPatternCells(), "the client was sent " + update.getCompound("pattern") + ", kept " + update.getInt("pattern_kept"));
            ListTag saved = fabricator.saveCustomOnly(registries).getCompound("pattern").getList("Items", Tag.TAG_COMPOUND);
            helper.assertTrue(ids(saved, entry -> entry).equals(List.of("minecraft:oak_planks", "minecraft:oak_planks", "gone_mod:ghost"))
                    && saved.getCompound(2).getByte("Slot") == 7, "the pattern was written back as " + saved);
            fabricator.setPattern(7, ItemStack.EMPTY);
            ListTag emptied = fabricator.saveCustomOnly(registries).getCompound("pattern").getList("Items", Tag.TAG_COMPOUND);
            helper.assertTrue(ids(emptied, entry -> entry).equals(List.of("minecraft:oak_planks", "minecraft:oak_planks")) && fabricator.patternRecipe() != null,
                    "emptying the cell left " + emptied + ", recipe " + fabricator.patternRecipe());
            // A ghost whose cell is taken stays kept rather than move to another cell, which would lay out another recipe.
            CompoundTag twice = new CompoundTag();
            ListTag both = new ListTag();
            both.add(slotted(new ItemStack(Items.OAK_PLANKS).save(registries), 1));
            both.add(slotted(new ItemStack(Items.OAK_PLANKS).save(registries), 4));
            both.add(slotted(new ItemStack(Items.STICK).save(registries), 4));
            twice.put("Items", both);
            CompoundTag doubled = new CompoundTag();
            doubled.put("pattern", twice);
            fabricator.loadCustomOnly(doubled, registries);
            helper.assertTrue(fabricator.pattern().stream().noneMatch(cell -> cell.is(Items.STICK)) && fabricator.keepsPatternCells(),
                    "a ghost whose cell was taken read as " + fabricator.pattern());
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            helper.succeed();
        });
    }

    /**
     * The Blueprint Printer's schematic: one with a gone mod's component is kept as saved and written back whole; the printer takes no other
     * meanwhile and says it can't read it. The client is told only that one is kept, never the kept schematic, which it could not read and
     * would log at every update. Its mod back, it reads again.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aBlueprintPrinterKeepsASchematicItCantRead(GameTestHelper helper) {
        BlockPos pos = new BlockPos(420_000, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            HolderLookup.Provider registries = level.registryAccess();
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            level.setBlock(pos, ModBlocks.BLUEPRINT_PRINTER.get().defaultBlockState(), 3);
            BlueprintPrinterBlockEntity printer = (BlueprintPrinterBlockEntity) level.getBlockEntity(pos);
            CompoundTag tag = new CompoundTag();
            tag.put("schematic", goneComponent("create:schematic"));
            tag.putInt("energy", 500);
            printer.loadCustomOnly(tag, registries);
            helper.assertTrue(printer.keepsUnread() && printer.schematic().isEmpty(), "a schematic with a gone mod's component read as " + printer.schematic());
            ItemStack deployed = new ItemStack(AllItems.SCHEMATIC.get());
            deployed.set(AllDataComponents.SCHEMATIC_FILE, "kept_test.nbt");
            deployed.set(AllDataComponents.SCHEMATIC_OWNER, "vr_kept_test");
            deployed.set(AllDataComponents.SCHEMATIC_ANCHOR, pos.above(4));
            deployed.set(AllDataComponents.SCHEMATIC_DEPLOYED, true);
            helper.assertTrue(printer.insert(deployed.copy()) == null && printer.schematic().isEmpty(), "it took another schematic over the one it keeps");
            CompoundTag saved = printer.saveCustomOnly(registries);
            helper.assertTrue(saved.getCompound("schematic").getString("id").equals("create:schematic")
                    && saved.getCompound("schematic").getCompound("components").contains("gone_mod:affix") && saved.getInt("energy") == 500,
                    "the kept schematic was written back as " + saved);
            CompoundTag update = printer.getUpdateTag(registries);
            BlueprintPrinterBlockEntity seen = new BlueprintPrinterBlockEntity(pos, printer.getBlockState());
            seen.loadCustomOnly(update, registries);
            helper.assertTrue(!update.contains("schematic") && seen.keepsUnread() && seen.schematic().isEmpty(),
                    "the client was sent " + update.get("schematic") + ", and keeps one: " + seen.keepsUnread());
            helper.runAfterDelay(Config.PRINTER_TICKS.get() + 1, () -> {
                helper.assertTrue(printer.status() == BlueprintPrinterBlockEntity.Status.UNREADABLE, "keeping one it can't read, it reads " + printer.status());
                // Its mod back, the same entry reads, and the printer holds it.
                CompoundTag back = new CompoundTag();
                back.put("schematic", deployed.save(registries));
                printer.loadCustomOnly(back, registries);
                CompoundTag readUpdate = printer.getUpdateTag(registries);
                helper.assertTrue(!printer.keepsUnread() && printer.schematic().has(AllDataComponents.SCHEMATIC_DEPLOYED) && !readUpdate.contains("schematic_kept"),
                        "a schematic that can be read came back as " + printer.schematic() + ", still kept: " + printer.keepsUnread());
                printer.clearContent();
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                helper.succeed();
            });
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

    /**
     * A locker saved full keeps a stack it had no room for; broken, it drops that one with the rest and loses only what can't be read. Emptied
     * first, as Sable empties a block it has copied into a ship, it drops nothing it kept: the copy has it.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aBrokenLockerDropsWhatItKeptThatCanBeRead(GameTestHelper helper) {
        brokenFull(helper, new BlockPos(416_000, 80, 0), ModBlocks.RELIC_LOCKER.get().defaultBlockState(), 18, 1, registries -> {
            ListTag items = sticks(registries, 18);
            items.add(slotted(new ItemStack(Items.DIAMOND).save(registries), 0));
            items.add(slotted(gone("gone_mod:part"), 1));
            CompoundTag full = new CompoundTag();
            full.put("Items", items);
            return full;
        });
    }

    /** The same for a Station Core, whose slots past 256 are saved apart: a stack kept there drops too. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aBrokenStationCoreDropsWhatItKeptThatCanBeRead(GameTestHelper helper) {
        brokenFull(helper, new BlockPos(419_000, 80, 0), ModBlocks.STATION_CORE.get().defaultBlockState(), 512, 2, registries -> {
            CompoundTag full = new CompoundTag();
            ListTag plain = sticks(registries, 256);
            plain.add(slotted(gone("gone_mod:near"), 5));
            full.put("Items", plain);
            ListTag more = new ListTag();
            for (int slot = 256; slot < 512; slot++) {
                more.add(moreEntry(slot, new ItemStack(Items.STICK).save(registries)));
            }
            more.add(moreEntry(300, new ItemStack(Items.DIAMOND).save(registries)));
            more.add(moreEntry(301, gone("gone_mod:part")));
            full.put("more_items", more);
            return full;
        });
    }

    /**
     * A block saved full keeps a stack it had no room for; broken, it drops that one with the rest, and its own item carries the {@code unread}
     * stacks it can't read (L134). Emptied first, as Sable empties a block it has copied into a ship, it drops nothing it kept and its item
     * carries nothing: the copy has it.
     */
    private static void brokenFull(GameTestHelper helper, BlockPos pos, BlockState state, int slots, int unread,
                                   Function<HolderLookup.Provider, CompoundTag> saved) {
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            HolderLookup.Provider registries = level.registryAccess();
            CompoundTag full = saved.apply(registries);
            for (boolean emptied : new boolean[] {false, true}) {
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                dropped(level, pos).forEach(net.minecraft.world.entity.Entity::discard);
                level.setBlock(pos, state, 3);
                BlockEntity be = level.getBlockEntity(pos);
                be.loadCustomOnly(full, registries);
                if (emptied) {
                    ((net.minecraft.world.Clearable) be).clearContent();
                }
                level.destroyBlock(pos, true);
                List<net.minecraft.world.entity.item.ItemEntity> dropped = dropped(level, pos);
                int sticks = count(dropped, Items.STICK);
                int diamonds = count(dropped, Items.DIAMOND);
                helper.assertTrue(emptied ? sticks == 0 && diamonds == 0 : sticks == slots && diamonds == 1,
                        (emptied ? "emptied first, " : "") + "the broken block dropped " + sticks + " sticks and " + diamonds + " diamonds");
                List<ItemStack> own = dropped.stream().map(net.minecraft.world.entity.item.ItemEntity::getItem).filter(stack -> stack.is(state.getBlock().asItem())).toList();
                int carried = own.stream().mapToInt(SavedStacks::carriedUnread).sum();
                helper.assertTrue(own.size() == 1 && carried == (emptied ? 0 : unread),
                        (emptied ? "emptied first, " : "") + "the broken block's own item (" + own.size() + ") carries " + carried + " of " + unread + " it can't read");
                dropped.forEach(net.minecraft.world.entity.Entity::discard);
            }
            helper.succeed();
        });
    }

    private static ListTag sticks(HolderLookup.Provider registries, int slots) {
        ListTag items = new ListTag();
        for (int slot = 0; slot < slots; slot++) {
            items.add(slotted(new ItemStack(Items.STICK).save(registries), slot));
        }
        return items;
    }

    /**
     * n1201a-x-machine-unread: a Station Anchor's chest, saved as its item handler saves it (a size, each stack with an int slot), keeps a gone
     * mod's item and an item with a gone mod's component as saved, writes them back after its own stacks, shows them to {@code debug
     * unreadable}, and keeps them through a second save and load with an apple put into one's slot meanwhile; a diamond saved for a taken
     * slot goes into the first free one. Saved under a larger limit ({@code Size} 256, a gold ingot in slot 200), the chest stays at its own
     * 128 slots and the gold goes into a free one.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aStationAnchorKeepsWhatItsChestCantRead(GameTestHelper helper) {
        BlockPos pos = new BlockPos(469_000, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            HolderLookup.Provider registries = level.registryAccess();
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            level.setBlock(pos, ModBlocks.STATION_ANCHOR.get().defaultBlockState(), 3);
            BlockEntity be = level.getBlockEntity(pos);
            var chest = ((com.voidreclaimer.station.StationAnchorBlockEntity) be).chest();
            be.loadCustomOnly(anchorSaved(registries), registries);
            helper.assertTrue(chest.getStackInSlot(0).is(Items.STICK) && chest.getStackInSlot(1).isEmpty() && chest.getStackInSlot(2).isEmpty()
                    && chest.getStackInSlot(3).is(Items.DIAMOND), "the chest read as " + List.of(chest.getStackInSlot(0), chest.getStackInSlot(1),
                    chest.getStackInSlot(2), chest.getStackInSlot(3)));
            helper.assertTrue(chest.getSlots() == com.voidreclaimer.station.StationAnchorBlockEntity.CHEST_LIMIT && chest.getStackInSlot(4).is(Items.GOLD_INGOT),
                    "saved under a 256-slot limit, the chest read as " + chest.getSlots() + " slots, slot 4 " + chest.getStackInSlot(4));
            CompoundTag saved = be.saveCustomOnly(registries).getCompound("chest");
            ListTag items = saved.getList("Items", Tag.TAG_COMPOUND);
            helper.assertTrue(ids(items, entry -> entry).equals(List.of("minecraft:stick", "minecraft:diamond", "minecraft:gold_ingot", "gone_mod:part", "minecraft:iron_pickaxe"))
                    && saved.getInt("Size") == com.voidreclaimer.station.StationAnchorBlockEntity.CHEST_LIMIT, "the chest was written back as " + saved);
            helper.assertTrue(items.getCompound(4).getCompound("components").contains("gone_mod:affix") && items.getCompound(4).getInt("Slot") == 2
                    && items.getCompound(3).getInt("Slot") == 1, "what the chest can't read wasn't kept whole, as saved: " + saved);

            var lists = com.voidreclaimer.debug.DebugUnreadable.read(level, pos);
            helper.assertTrue(lists != null && lists.size() == 1 && lists.get(0).key().equals("chest") && lists.get(0).entries().size() == 2
                    && lists.get(0).entries().get(0).slot() == 1 && "item unknown".equals(lists.get(0).entries().get(0).why()),
                    "debug unreadable read the anchor as " + lists);

            saysItKeeps(helper, be, registries, 2);

            chest.setStackInSlot(1, new ItemStack(Items.APPLE));
            be.loadCustomOnly(be.saveCustomOnly(registries), registries);
            ListTag twice = be.saveCustomOnly(registries).getCompound("chest").getList("Items", Tag.TAG_COMPOUND);
            helper.assertTrue(chest.getStackInSlot(1).is(Items.APPLE) && ids(twice, entry -> entry).equals(
                    List.of("minecraft:stick", "minecraft:apple", "minecraft:diamond", "minecraft:gold_ingot", "gone_mod:part", "minecraft:iron_pickaxe")),
                    "an item put into a kept item's slot, saved and loaded, left " + twice);
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            helper.succeed();
        });
    }

    /** A Station Anchor saved full: broken, it drops its 128 sticks and the diamond it had no room for, and its item carries the part. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aBrokenStationAnchorDropsWhatItKeptThatCanBeRead(GameTestHelper helper) {
        int slots = com.voidreclaimer.station.StationAnchorBlockEntity.CHEST_LIMIT;
        brokenFull(helper, new BlockPos(469_000, 80, 3_000), ModBlocks.STATION_ANCHOR.get().defaultBlockState(), slots, 1, registries -> {
            ListTag items = sticks(registries, slots);
            items.add(slotted(new ItemStack(Items.DIAMOND).save(registries), 0));
            items.add(slotted(gone("gone_mod:part"), 1));
            CompoundTag chest = new CompoundTag();
            chest.put("Items", items);
            chest.putInt("Size", slots);
            CompoundTag full = new CompoundTag();
            full.put("chest", chest);
            return full;
        });
    }

    /** The same anchor's item carries what its chest can't read, and set down, the anchor keeps it again. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aStationAnchorItemCarriesWhatItsChestCantReadAndSetDownKeepsIt(GameTestHelper helper) {
        carriedAndSetDown(helper, new BlockPos(469_000, 80, 6_000), ModBlocks.STATION_ANCHOR.get().defaultBlockState(), KeptItemsGameTests::anchorSaved,
                List.of("gone_mod:part", "minecraft:iron_pickaxe"), tag -> ids(tag.getList("chest", Tag.TAG_COMPOUND), entry -> entry),
                tag -> ids(tag.getCompound("chest").getList("Items", Tag.TAG_COMPOUND), entry -> entry));
    }

    /**
     * A Station Anchor's save: its chest as its handler saves it, with {@link #plainSaved}'s four stacks under int slots, made under a larger
     * limit ({@code Size} 256) with a gold ingot in slot 200.
     */
    private static CompoundTag anchorSaved(HolderLookup.Provider registries) {
        ListTag items = new ListTag();
        for (Tag entry : plainSaved(registries).getList("Items", Tag.TAG_COMPOUND)) {
            CompoundTag stack = ((CompoundTag) entry).copy();
            stack.putInt("Slot", stack.getByte("Slot"));
            items.add(stack);
        }
        CompoundTag gold = (CompoundTag) new ItemStack(Items.GOLD_INGOT).save(registries);
        gold.putInt("Slot", 200);
        items.add(gold);
        CompoundTag chest = new CompoundTag();
        chest.put("Items", items);
        chest.putInt("Size", 256);
        CompoundTag tag = new CompoundTag();
        tag.put("chest", chest);
        return tag;
    }

    /** A relay's kept shields that can be read drop with it; and the client is never sent what it keeps. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aBrokenRelayDropsAKeptShieldThatCanBeRead(GameTestHelper helper) {
        BlockPos pos = new BlockPos(417_000, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            HolderLookup.Provider registries = level.registryAccess();
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            dropped(level, pos).forEach(net.minecraft.world.entity.Entity::discard);
            level.setBlock(pos, ModBlocks.RELAY.get().defaultBlockState(), 3);
            BlockEntity be = level.getBlockEntity(pos);
            CompoundTag tag = new CompoundTag();
            tag.put("ion_shield", new ItemStack(Items.DIAMOND).save(registries));
            ListTag kept = new ListTag();
            kept.add(new ItemStack(Items.EMERALD).save(registries));
            kept.add(goneComponent("minecraft:iron_ingot"));
            tag.put("kept_ion_shields", kept);
            be.loadCustomOnly(tag, registries);
            helper.assertTrue(be.saveCustomOnly(registries).getList("kept_ion_shields", Tag.TAG_COMPOUND).size() == 2
                    && !be.getUpdateTag(registries).contains("kept_ion_shields"), "kept " + be.saveCustomOnly(registries) + ", sent " + be.getUpdateTag(registries));
            level.destroyBlock(pos, true);
            List<net.minecraft.world.entity.item.ItemEntity> dropped = dropped(level, pos);
            helper.assertTrue(count(dropped, Items.DIAMOND) == 1 && count(dropped, Items.EMERALD) == 1 && count(dropped, Items.IRON_INGOT) == 0,
                    "the broken relay dropped " + dropped.stream().map(item -> item.getItem().toString()).toList());
            // The one it can read drops and is not carried too (the review): its item carries only the one it can't.
            own(helper, level, pos, ModBlocks.RELAY.get().defaultBlockState(), List.of("minecraft:iron_ingot"), KeptItemsGameTests::shieldIds, "broken by the world");
            dropped.forEach(net.minecraft.world.entity.Entity::discard);
            helper.succeed();
        });
    }

    /** An Uplink Seat breaks as a Link Relay does (both drop as they go, {@code IonShields.dropAsItGoes}): a kept shield that can be read drops, one that can't goes with its item. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aBrokenUplinkSeatDropsAKeptShieldThatCanBeRead(GameTestHelper helper) {
        BlockPos pos = new BlockPos(448_000, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            HolderLookup.Provider registries = level.registryAccess();
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            dropped(level, pos).forEach(net.minecraft.world.entity.Entity::discard);
            level.setBlock(pos, ModBlocks.UPLINK_SEAT.get().defaultBlockState(), 3);
            BlockEntity be = level.getBlockEntity(pos);
            CompoundTag tag = new CompoundTag();
            tag.put("ion_shield", new ItemStack(Items.DIAMOND).save(registries));
            ListTag kept = new ListTag();
            kept.add(new ItemStack(Items.EMERALD).save(registries));
            kept.add(goneComponent("minecraft:iron_ingot"));
            tag.put("kept_ion_shields", kept);
            be.loadCustomOnly(tag, registries);
            helper.assertTrue(be.saveCustomOnly(registries).getList("kept_ion_shields", Tag.TAG_COMPOUND).size() == 2,
                    "the seat kept " + be.saveCustomOnly(registries));
            level.destroyBlock(pos, true);
            List<net.minecraft.world.entity.item.ItemEntity> dropped = dropped(level, pos);
            helper.assertTrue(count(dropped, Items.DIAMOND) == 1 && count(dropped, Items.EMERALD) == 1 && count(dropped, Items.IRON_INGOT) == 0,
                    "the broken seat dropped " + dropped.stream().map(item -> item.getItem().toString()).toList());
            own(helper, level, pos, ModBlocks.UPLINK_SEAT.get().defaultBlockState(), List.of("minecraft:iron_ingot"), KeptItemsGameTests::shieldIds, "broken by the world");
            dropped.forEach(net.minecraft.world.entity.Entity::discard);
            helper.succeed();
        });
    }

    /**
     * salvage-keeps-kept: a Relay or an Uplink Seat removed with no loot rolled (a creative break, another mod's {@code removeBlock}) still
     * drops its fitted shield and the kept one it can read, as a container drops its contents; emptied first, as a ship empties a block it
     * copies aboard ({@link net.minecraft.world.Clearable}), it drops nothing.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aRelayRemovedWithNoLootStillDropsItsShields(GameTestHelper helper) {
        removedWithNoLoot(helper, new BlockPos(477_500, 80, 0), ModBlocks.RELAY.get().defaultBlockState());
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void anUplinkSeatRemovedWithNoLootStillDropsItsShields(GameTestHelper helper) {
        removedWithNoLoot(helper, new BlockPos(478_500, 80, 0), ModBlocks.UPLINK_SEAT.get().defaultBlockState());
    }

    private static void removedWithNoLoot(GameTestHelper helper, BlockPos pos, BlockState state) {
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            HolderLookup.Provider registries = level.registryAccess();
            for (boolean emptied : new boolean[] {false, true}) {
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                dropped(level, pos).forEach(net.minecraft.world.entity.Entity::discard);
                level.setBlock(pos, state, 3);
                BlockEntity be = level.getBlockEntity(pos);
                CompoundTag tag = new CompoundTag();
                tag.put("ion_shield", new ItemStack(Items.DIAMOND).save(registries));
                ListTag kept = new ListTag();
                kept.add(new ItemStack(Items.EMERALD).save(registries));
                tag.put("kept_ion_shields", kept);
                be.loadCustomOnly(tag, registries);
                if (emptied) {
                    ((net.minecraft.world.Clearable) be).clearContent();
                }
                level.removeBlock(pos, false);
                List<net.minecraft.world.entity.item.ItemEntity> dropped = dropped(level, pos);
                helper.assertTrue(emptied ? dropped.isEmpty() : count(dropped, Items.DIAMOND) == 1 && count(dropped, Items.EMERALD) == 1 && dropped.size() == 2,
                        state.getBlock().getName().getString() + (emptied ? ", emptied first," : "") + " removed with no loot dropped "
                                + dropped.stream().map(item -> item.getItem().toString()).toList());
                dropped.forEach(net.minecraft.world.entity.Entity::discard);
            }
            helper.succeed();
        });
    }

    /**
     * L134: a Station Core broken by a player (its contents drop before its loot is rolled) leaves an item that carries the stacks it could
     * not read, near and far slots both; set down from that item, a core keeps them again; broken by the world (its loot first), its item
     * carries them again, once each.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aStationCoreItemCarriesWhatItCantReadAndSetDownKeepsIt(GameTestHelper helper) {
        carriedAndSetDown(helper, new BlockPos(452_000, 80, 0), ModBlocks.STATION_CORE.get().defaultBlockState(), registries -> {
            CompoundTag tag = plainSaved(registries);
            ListTag more = new ListTag();
            more.add(moreEntry(300, gone("gone_mod:far")));
            more.add(moreEntry(301, new ItemStack(Items.APPLE).save(registries)));
            tag.put("more_items", more);
            return tag;
        }, List.of("gone_mod:part", "minecraft:iron_pickaxe", "gone_mod:far"));
    }

    /**
     * {@code debug unreadable}: a Station Core keeping a plain stack and a far one it can't read lists each, with why, and its item carries
     * the same; a stone is not a block that keeps any (the owner's answer n1128q-debug-unreadable-block).
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void debugUnreadableListsWhatABlockKeepsAndWhatItsItemCarries(GameTestHelper helper) {
        BlockPos pos = new BlockPos(474_000, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            HolderLookup.Provider registries = level.registryAccess();
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            level.setBlock(pos, ModBlocks.STATION_CORE.get().defaultBlockState(), 3);
            BlockEntity be = level.getBlockEntity(pos);
            CompoundTag tag = plainSaved(registries);
            ListTag more = new ListTag();
            more.add(moreEntry(300, gone("gone_mod:far")));
            tag.put("more_items", more);
            be.loadCustomOnly(tag, registries);
            var lists = com.voidreclaimer.debug.DebugUnreadable.read(level, pos);
            String read = String.valueOf(lists);
            helper.assertTrue(lists != null && lists.size() == 2, "the core's lists read as " + read);
            var plain = lists.get(0).entries();
            helper.assertTrue(plain.size() == 2 && plain.get(0).id().equals("gone_mod:part") && plain.get(0).slot() == 1
                    && "item unknown".equals(plain.get(0).why()) && plain.get(1).id().equals("minecraft:iron_pickaxe")
                    && "components gone_mod:affix".equals(plain.get(1).why()), "the plain list read as " + read);
            var far = lists.get(1).entries();
            helper.assertTrue(lists.get(1).key().equals("more_items") && far.size() == 1 && far.get(0).id().equals("gone_mod:far")
                    && far.get(0).slot() == 300 && "item unknown".equals(far.get(0).why()), "the far list read as " + read);

            ItemStack item = new ItemStack(ModBlocks.STATION_CORE.get());
            item.applyComponents(be.collectComponents());
            var carried = com.voidreclaimer.debug.DebugUnreadable.carried(level, item);
            helper.assertTrue(carried.size() == 2 && carried.get(0).key().equals("Items") && carried.get(0).entries().size() == 2
                    && carried.get(1).entries().size() == 1 && carried.get(1).entries().get(0).id().equals("gone_mod:far")
                    && carried.get(1).entries().get(0).why() != null, "its item carries " + carried);

            level.setBlock(pos.above(), Blocks.STONE.defaultBlockState(), 3);
            helper.assertTrue(com.voidreclaimer.debug.DebugUnreadable.read(level, pos.above()) == null, "a stone read as keeping something");
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            level.setBlock(pos.above(), Blocks.AIR.defaultBlockState(), 3);
            helper.succeed();
        });
    }

    /**
     * L134: blown up by an explosion that leaves next to nothing (a radius of a million: one in a million of what it breaks survives), a
     * Station Core that keeps stacks it can't read still drops its own item, carrying them, and spills what it can read as before; one that
     * keeps none drops by the explosion's chance, so nothing of its own here (the loot condition {@code void_reclaimer:keeps_unread}).
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aBlownUpStationCoreStillDropsItsItemCarryingWhatItCantRead(GameTestHelper helper) {
        BlockPos pos = new BlockPos(474_000, 80, 3_000);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            HolderLookup.Provider registries = level.registryAccess();
            BlockState state = ModBlocks.STATION_CORE.get().defaultBlockState();
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            dropped(level, pos).forEach(net.minecraft.world.entity.Entity::discard);
            level.setBlock(pos, state, 3);
            level.getBlockEntity(pos).loadCustomOnly(plainSaved(registries), registries);
            List<ItemStack> loot = blownUp(level, pos, state);
            helper.assertTrue(level.getBlockState(pos).isAir(), "the explosion left the core standing");
            List<ItemStack> own = loot.stream().filter(stack -> stack.is(state.getBlock().asItem())).toList();
            helper.assertTrue(own.size() == 1, "blown up, the core keeping what it can't read dropped " + own.size() + " of its own items: " + loot);
            var carried = own.get(0).get(com.voidreclaimer.registry.ModDataComponents.KEPT_UNREAD.get());
            List<String> ids = slotIds(carried == null ? new CompoundTag() : carried.copyTag());
            helper.assertTrue(ids.equals(List.of("gone_mod:part", "minecraft:iron_pickaxe")), "its item carries " + ids);
            List<net.minecraft.world.entity.item.ItemEntity> spilled = dropped(level, pos);
            helper.assertTrue(count(spilled, Items.STICK) == 1 && count(spilled, Items.DIAMOND) == 1,
                    "what it could read did not spill: " + spilled.stream().map(net.minecraft.world.entity.item.ItemEntity::getItem).toList());
            spilled.forEach(net.minecraft.world.entity.Entity::discard);

            level.setBlock(pos, state, 3);
            List<ItemStack> plain = blownUp(level, pos, state);
            helper.assertTrue(plain.stream().noneMatch(stack -> stack.is(state.getBlock().asItem())),
                    "a core keeping nothing it can't read beat the explosion's chance of one in a million: " + plain);
            dropped(level, pos).forEach(net.minecraft.world.entity.Entity::discard);
            helper.succeed();
        });
    }

    /** The loot an explosion of a radius of a million rolls for the block at {@code pos}, as one does for each block it breaks. */
    private static List<ItemStack> blownUp(ServerLevel level, BlockPos pos, BlockState state) {
        net.minecraft.world.level.Explosion explosion = new net.minecraft.world.level.Explosion(level, null, pos.getX() + 0.5, pos.getY() + 0.5,
                pos.getZ() + 0.5, 1_000_000f, false, net.minecraft.world.level.Explosion.BlockInteraction.DESTROY_WITH_DECAY);
        List<ItemStack> loot = new ArrayList<>();
        state.onExplosionHit(level, pos, explosion, (stack, at) -> loot.add(stack));
        return loot;
    }

    /** The same for a Relic Locker. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aRelicLockerItemCarriesWhatItCantReadAndSetDownKeepsIt(GameTestHelper helper) {
        carriedAndSetDown(helper, new BlockPos(453_000, 80, 0), ModBlocks.RELIC_LOCKER.get().defaultBlockState(), KeptItemsGameTests::plainSaved,
                List.of("gone_mod:part", "minecraft:iron_pickaxe"));
    }

    /** The same for a Crew Locker, and so for the Medicine Cabinet and the Cargo Crate, which hold in the same block entity. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aCrewLockerItemCarriesWhatItCantReadAndSetDownKeepsIt(GameTestHelper helper) {
        carriedAndSetDown(helper, new BlockPos(1_905_000, 80, 0), ModBlocks.CREW_LOCKER.get().defaultBlockState(), KeptItemsGameTests::plainSaved,
                List.of("gone_mod:part", "minecraft:iron_pickaxe"));
    }

    /** The same for a Wall Shelf, whose list is its handler's: int slots. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aWallShelfItemCarriesWhatItCantReadAndSetDownKeepsIt(GameTestHelper helper) {
        carriedAndSetDown(helper, new BlockPos(1_737_000, 80, 9_000), ModBlocks.WALL_SHELF.get().defaultBlockState(), registries -> {
            CompoundTag tag = new CompoundTag();
            tag.put("shown", anchorSaved(registries).getCompound("chest"));
            return tag;
        }, List.of("gone_mod:part", "minecraft:iron_pickaxe"), tag -> ids(tag.getList("shown", Tag.TAG_COMPOUND), entry -> entry),
                tag -> ids(tag.getCompound("shown").getList("Items", Tag.TAG_COMPOUND), entry -> entry));
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aCrewLockerKeepsWhatItCantRead(GameTestHelper helper) {
        container(helper, new BlockPos(1_906_000, 80, 0), ModBlocks.CREW_LOCKER.get().defaultBlockState(), be -> (Container) be, null);
    }

    /**
     * The same for a locker whose loot table was not yet rolled, its kept stacks saved beside it (L134): broken, it rolls the loot once and
     * drops what it can read, and its item carries the two it can't.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aRelicLockerWithALootTableBrokenCarriesWhatItCantRead(GameTestHelper helper) {
        carriedAndSetDown(helper, new BlockPos(453_000, 80, 2_000), ModBlocks.RELIC_LOCKER.get().defaultBlockState(), registries -> {
            CompoundTag tag = plainSaved(registries);
            tag.putString("LootTable", "minecraft:empty");
            return tag;
        }, List.of("gone_mod:part", "minecraft:iron_pickaxe"));
    }

    /**
     * A Matter Extractor keeps what it can't read (known issue extractor-output-unread): an output stack and a waiting one with a gone mod's
     * part are kept as saved and written back; broken, the stacks it can read drop and its one item carries the two it can't.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aBrokenMatterExtractorDropsWhatItCanReadAndItsItemCarriesTheRest(GameTestHelper helper) {
        BlockPos pos = new BlockPos(462_000, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            HolderLookup.Provider registries = level.registryAccess();
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            dropped(level, pos).forEach(net.minecraft.world.entity.Entity::discard);
            BlockState state = ModBlocks.MATTER_EXTRACTOR.get().defaultBlockState();
            level.setBlock(pos, state, 3);
            BlockEntity be = level.getBlockEntity(pos);
            be.loadCustomOnly(extractorSaved(registries), registries);
            CompoundTag saved = be.saveCustomOnly(registries);
            helper.assertTrue(extractorIds(saved).equals(List.of("minecraft:diamond", "gone_mod:part", "minecraft:gold_ingot", "minecraft:iron_ingot")),
                    "loaded and saved again, the extractor holds " + saved);
            helper.assertTrue(saved.getCompound("output").getList("Items", Tag.TAG_COMPOUND).stream().map(CompoundTag.class::cast)
                            .anyMatch(entry -> entry.getString("id").equals("gone_mod:part") && entry.getInt("Slot") == 1),
                    "saved again, the part the extractor can't read is not in its own slot 1: " + saved);
            level.destroyBlock(pos, true);
            List<net.minecraft.world.entity.item.ItemEntity> dropped = dropped(level, pos);
            helper.assertTrue(count(dropped, Items.DIAMOND) == 1 && count(dropped, Items.GOLD_INGOT) == 1 && count(dropped, Items.IRON_INGOT) == 0,
                    "the broken extractor dropped " + dropped.stream().map(item -> item.getItem().toString()).toList());
            own(helper, level, pos, state, List.of("gone_mod:part", "minecraft:iron_ingot"), KeptItemsGameTests::extractorIds, "broken by the world");
            dropped.forEach(net.minecraft.world.entity.Entity::discard);
            helper.succeed();
        });
    }

    /** The same extractor's item carries what it can't read, and set down, the extractor keeps it again, its output's and what waited. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aMatterExtractorItemCarriesWhatItCantReadAndSetDownKeepsIt(GameTestHelper helper) {
        carriedAndSetDown(helper, new BlockPos(462_000, 80, 3_000), ModBlocks.MATTER_EXTRACTOR.get().defaultBlockState(), KeptItemsGameTests::extractorSaved,
                List.of("gone_mod:part", "minecraft:iron_ingot"), KeptItemsGameTests::extractorIds, KeptItemsGameTests::extractorIds);
    }

    /**
     * An extractor saved with its output full and a stack it can read with no room (its mod back while the output filled, here with a
     * damaged size of 0): that stack waits, where pipes and the screen see it, rather than being kept unseen.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aMatterExtractorSavedFullLetsAStackWithNoRoomWait(GameTestHelper helper) {
        BlockPos pos = new BlockPos(462_000, 80, 6_000);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            HolderLookup.Provider registries = level.registryAccess();
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            dropped(level, pos).forEach(net.minecraft.world.entity.Entity::discard);
            level.setBlock(pos, ModBlocks.MATTER_EXTRACTOR.get().defaultBlockState(), 3);
            ListTag items = new ListTag();
            for (int slot = 0; slot < 9; slot++) {
                CompoundTag stick = slotted(new ItemStack(Items.STICK).save(registries), 0);
                stick.putInt("Slot", slot);
                items.add(stick);
            }
            CompoundTag diamond = slotted(new ItemStack(Items.DIAMOND).save(registries), 0);
            diamond.putInt("Slot", 4);
            items.add(diamond);
            CompoundTag output = new CompoundTag();
            output.put("Items", items);
            output.putInt("Size", 0);
            CompoundTag full = new CompoundTag();
            full.put("output", output);
            com.voidreclaimer.blackhole.MatterExtractorBlockEntity be = (com.voidreclaimer.blackhole.MatterExtractorBlockEntity) level.getBlockEntity(pos);
            be.loadCustomOnly(full, registries);
            List<ItemStack> waiting = be.waiting();
            int sticks = 0;
            for (int slot = 0; slot < be.inventory().getSlots(); slot++) {
                sticks += be.inventory().getStackInSlot(slot).is(Items.STICK) ? 1 : 0;
            }
            helper.assertTrue(sticks == 9 && waiting.size() == 1 && waiting.get(0).is(Items.DIAMOND),
                    "loaded full, the extractor has " + sticks + " sticks in its output and " + waiting + " waiting, not the diamond");
            helper.assertTrue(!com.voidreclaimer.registry.KeepsUnread.keepsAny(be), "loaded full, the extractor keeps a stack it can read as saved");
            level.destroyBlock(pos, true);
            List<net.minecraft.world.entity.item.ItemEntity> dropped = dropped(level, pos);
            helper.assertTrue(count(dropped, Items.STICK) == 9 && count(dropped, Items.DIAMOND) == 1,
                    "the broken extractor dropped " + dropped.stream().map(item -> item.getItem().toString()).toList());
            dropped.forEach(net.minecraft.world.entity.Entity::discard);
            helper.succeed();
        });
    }

    /**
     * An extractor whose item carried a stack its mod has since come back for (set down from it, not yet saved and loaded): broken by the
     * world, that stack drops, as the item carries only what can't be read.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aBrokenMatterExtractorDropsAKeptStackItCanNowRead(GameTestHelper helper) {
        BlockPos pos = new BlockPos(462_000, 80, 9_000);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            HolderLookup.Provider registries = level.registryAccess();
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            dropped(level, pos).forEach(net.minecraft.world.entity.Entity::discard);
            BlockState state = ModBlocks.MATTER_EXTRACTOR.get().defaultBlockState();
            level.setBlock(pos, state, 3);
            CompoundTag diamond = slotted(new ItemStack(Items.DIAMOND).save(registries), 0);
            diamond.putInt("Slot", 0);
            ListTag kept = new ListTag();
            kept.add(diamond);
            CompoundTag carried = new CompoundTag();
            carried.put("output", kept);
            ItemStack item = new ItemStack(state.getBlock());
            item.set(com.voidreclaimer.registry.ModDataComponents.KEPT_UNREAD.get(), net.minecraft.world.item.component.CustomData.of(carried));
            level.getBlockEntity(pos).applyComponentsFromItemStack(item);
            level.destroyBlock(pos, true);
            List<net.minecraft.world.entity.item.ItemEntity> dropped = dropped(level, pos);
            helper.assertTrue(count(dropped, Items.DIAMOND) == 1, "the broken extractor dropped "
                    + dropped.stream().map(entity -> entity.getItem().toString()).toList() + ", not the diamond it kept and can read");
            List<ItemStack> own = dropped.stream().map(net.minecraft.world.entity.item.ItemEntity::getItem).filter(stack -> stack.is(state.getBlock().asItem())).toList();
            helper.assertTrue(own.size() == 1 && SavedStacks.carriedUnread(own.get(0)) == 0, "the broken extractor's own item carries what it can read: " + own);
            dropped.forEach(net.minecraft.world.entity.Entity::discard);
            helper.succeed();
        });
    }

    /** An extractor's save: a diamond and a gone mod's part in its output, a gold ingot and an iron one with a gone mod's component waiting. */
    private static CompoundTag extractorSaved(HolderLookup.Provider registries) {
        ListTag items = new ListTag();
        CompoundTag diamond = slotted(new ItemStack(Items.DIAMOND).save(registries), 0);
        diamond.putInt("Slot", 0);
        items.add(diamond);
        CompoundTag part = gone("gone_mod:part");
        part.putInt("Slot", 1);
        items.add(part);
        CompoundTag output = new CompoundTag();
        output.put("Items", items);
        output.putInt("Size", 9);
        ListTag waiting = new ListTag();
        waiting.add(new ItemStack(Items.GOLD_INGOT).save(registries));
        waiting.add(goneComponent("minecraft:iron_ingot"));
        CompoundTag tag = new CompoundTag();
        tag.put("output", output);
        tag.put("waiting", waiting);
        return tag;
    }

    /** The ids of a Matter Extractor's output, then of what waits, as saved or as its item carries them. */
    private static List<String> extractorIds(CompoundTag tag) {
        CompoundTag output = tag.getCompound("output");
        List<String> ids = new ArrayList<>(ids(output.contains("Items") ? output.getList("Items", Tag.TAG_COMPOUND) : tag.getList("output", Tag.TAG_COMPOUND),
                entry -> entry));
        ids.addAll(ids(tag.getList("waiting", Tag.TAG_COMPOUND), entry -> entry));
        return ids;
    }

    /** L134, part 2: a Link Relay's item carries the ion shield it kept and could not read, and set down, the relay keeps it again. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aRelayItemCarriesAShieldItCantReadAndSetDownKeepsIt(GameTestHelper helper) {
        carriedAndSetDown(helper, new BlockPos(455_000, 80, 0), ModBlocks.RELAY.get().defaultBlockState(), KeptItemsGameTests::goneShield,
                List.of("minecraft:iron_ingot"), KeptItemsGameTests::shieldIds, KeptItemsGameTests::shieldIds);
    }

    /** The same for an Uplink Seat. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void anUplinkSeatItemCarriesAShieldItCantReadAndSetDownKeepsIt(GameTestHelper helper) {
        carriedAndSetDown(helper, new BlockPos(456_000, 80, 0), ModBlocks.UPLINK_SEAT.get().defaultBlockState(), KeptItemsGameTests::goneShield,
                List.of("minecraft:iron_ingot"), KeptItemsGameTests::shieldIds, KeptItemsGameTests::shieldIds);
    }

    /** The same for a Suit Rack: a module of a gone mod, with the mount it was worn on. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aSuitRackItemCarriesAModuleItCantReadAndSetDownKeepsIt(GameTestHelper helper) {
        carriedAndSetDown(helper, new BlockPos(1_730_000, 80, 0), ModBlocks.SUIT_RACK.get().defaultBlockState(), registries -> {
            CompoundTag mount = new CompoundTag();
            mount.putString("socket", "core");
            mount.putString("kind", "thruster");
            mount.putInt("index", 0);
            CompoundTag gone = new CompoundTag();
            gone.put("mount", mount);
            gone.put("item", gone("gone_mod:part"));
            ListTag set = new ListTag();
            set.add(gone);
            CompoundTag tag = new CompoundTag();
            tag.put("set", set);
            return tag;
        }, List.of("gone_mod:part"), tag -> ids(tag.getList("set", Tag.TAG_COMPOUND), entry -> entry.getCompound("item")), tag -> ids(tag.getList("set", Tag.TAG_COMPOUND), entry -> entry.getCompound("item")));
    }

    /** The same for a Blueprint Printer and the schematic it kept: it holds one, saved under {@code schematic}, so set down it holds that one. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aBlueprintPrinterItemCarriesASchematicItCantReadAndSetDownKeepsIt(GameTestHelper helper) {
        carriedAndSetDown(helper, new BlockPos(457_000, 80, 0), ModBlocks.BLUEPRINT_PRINTER.get().defaultBlockState(), registries -> {
            CompoundTag tag = new CompoundTag();
            tag.put("schematic", goneComponent("create:schematic"));
            return tag;
        }, List.of("create:schematic"), carried -> ids(carried.getList("schematic", Tag.TAG_COMPOUND), entry -> entry),
                saved -> saved.contains("schematic") ? List.of(saved.getCompound("schematic").getString("id")) : List.of());
    }

    /**
     * The same for a Blueprint Printer whose saved schematic is not a compound (a save hand-edited, or written by another version): its item
     * carries that tag too, and set down the printer keeps it as it was saved (kept-unread-helper-2, 2026-11-30: it was lost).
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aBlueprintPrinterItemCarriesASavedSchematicThatIsNotACompound(GameTestHelper helper) {
        carriedAndSetDown(helper, new BlockPos(459_000, 80, 0), ModBlocks.BLUEPRINT_PRINTER.get().defaultBlockState(), registries -> {
            CompoundTag tag = new CompoundTag();
            tag.put("schematic", net.minecraft.nbt.StringTag.valueOf("a schematic from another version"));
            return tag;
        }, List.of("a schematic from another version"), carried -> valuesOf(carried.getList("schematic", Tag.TAG_COMPOUND)),
                saved -> saved.get("schematic") instanceof net.minecraft.nbt.StringTag text ? List.of(text.getAsString()) : List.of());
    }

    /** Each entry of a carried list read as text: an entry of one value as that value (a tag that is not a compound, wrapped), else whole. */
    private static List<String> valuesOf(ListTag list) {
        List<String> values = new ArrayList<>();
        for (int i = 0; i < list.size(); i++) {
            CompoundTag entry = list.getCompound(i);
            values.add(entry.size() == 1 ? entry.get(entry.getAllKeys().iterator().next()).getAsString() : entry.toString());
        }
        return values;
    }

    /** A shield slot holding an upgrade with a gone mod's component: loaded, it is kept beside an empty slot. */
    private static CompoundTag goneShield(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        tag.put("ion_shield", goneComponent("minecraft:iron_ingot"));
        return tag;
    }

    private static void carriedAndSetDown(GameTestHelper helper, BlockPos pos, BlockState state, Function<HolderLookup.Provider, CompoundTag> saved,
                                          List<String> unread) {
        carriedAndSetDown(helper, pos, state, saved, unread, KeptItemsGameTests::slotIds, KeptItemsGameTests::slotIds);
    }

    /** The ids of a Station Core's or Relic Locker's lists, near slots then far, as saved or as its item carries them. */
    private static List<String> slotIds(CompoundTag tag) {
        List<String> ids = new ArrayList<>(ids(tag.getList("Items", Tag.TAG_COMPOUND), entry -> entry));
        ids.addAll(ids(tag.getList("more_items", Tag.TAG_COMPOUND), entry -> entry.getCompound("item")));
        return ids;
    }

    /** The ids of the ion shields a Link Relay or an Uplink Seat keeps, as saved or as its item carries them. */
    private static List<String> shieldIds(CompoundTag tag) {
        return ids(tag.getList("kept_ion_shields", Tag.TAG_COMPOUND), entry -> entry);
    }

    /**
     * {@code saved} loaded into {@code state}, broken by a player: its one item carries {@code unread} ({@code carriedIds} reads its
     * {@code kept_unread}); set down from it, the block keeps them ({@code heldIds} reads its saved data); broken again by the world, its item
     * carries them again, once each.
     */
    private static void carriedAndSetDown(GameTestHelper helper, BlockPos pos, BlockState state, Function<HolderLookup.Provider, CompoundTag> saved,
                                          List<String> unread, Function<CompoundTag, List<String>> carriedIds, Function<CompoundTag, List<String>> heldIds) {
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            HolderLookup.Provider registries = level.registryAccess();
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            dropped(level, pos).forEach(net.minecraft.world.entity.Entity::discard);
            level.setBlock(pos, state, 3);
            level.getBlockEntity(pos).loadCustomOnly(saved.apply(registries), registries);
            net.minecraft.server.level.ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 2.0, pos.getZ() + 0.5);
            player.getInventory().clearContent();
            helper.assertTrue(player.gameMode.destroyBlock(pos) && level.getBlockState(pos).isAir(), "the player did not break the block");
            ItemStack item = own(helper, level, pos, state, unread, carriedIds, "broken by a player");
            dropped(level, pos).forEach(net.minecraft.world.entity.Entity::discard);
            TestPlayers.remove(player);

            net.minecraft.world.phys.BlockHitResult at = new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(pos),
                    net.minecraft.core.Direction.UP, pos, false);
            helper.assertTrue(((net.minecraft.world.item.BlockItem) item.getItem()).place(new net.minecraft.world.item.context.BlockPlaceContext(level, null,
                    net.minecraft.world.InteractionHand.MAIN_HAND, item.copy(), at)).consumesAction() && level.getBlockState(pos).is(state.getBlock()), "the item was not set down");
            List<String> held = heldIds.apply(level.getBlockEntity(pos).saveCustomOnly(registries));
            helper.assertTrue(held.equals(unread), "set down, the block keeps " + held + ", not " + unread);

            level.destroyBlock(pos, true);
            own(helper, level, pos, state, unread, carriedIds, "broken again by the world");
            dropped(level, pos).forEach(net.minecraft.world.entity.Entity::discard);
            helper.succeed();
        });
    }

    /** The broken block's one item, which must carry {@code unread} (by id, once each) and nothing else of what it kept. */
    private static ItemStack own(GameTestHelper helper, ServerLevel level, BlockPos pos, BlockState state, List<String> unread,
                                 Function<CompoundTag, List<String>> carriedIds, String how) {
        List<ItemStack> own = dropped(level, pos).stream().map(net.minecraft.world.entity.item.ItemEntity::getItem).filter(stack -> stack.is(state.getBlock().asItem())).toList();
        helper.assertTrue(own.size() == 1, how + ", the block dropped " + own.size() + " of its own items");
        var carried = own.get(0).get(com.voidreclaimer.registry.ModDataComponents.KEPT_UNREAD.get());
        CompoundTag tag = carried == null ? new CompoundTag() : carried.copyTag();
        List<String> ids = carriedIds.apply(tag);
        helper.assertTrue(ids.equals(unread) && SavedStacks.carriedUnread(own.get(0)) == unread.size(), how + ", its item carries " + tag + ", not " + unread);
        return own.get(0);
    }

    /**
     * L134, the review: a print (the Swarm's refill, a nanite schematic print) places a block without the paying item's components, so an
     * item that carries what its block could not read is never paid as a plain one: with a plain one also there, the plain one pays;
     * with only the carrying one, nothing does.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aPrintNeverPaysWithAnItemThatCarriesWhatItCantRead(GameTestHelper helper) {
        BlockPos pos = new BlockPos(454_000, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            net.minecraft.server.level.ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
            ItemStack carrying = new ItemStack(ModBlocks.STATION_CORE.get());
            CompoundTag part = new CompoundTag();
            part.putString("id", "gone_mod:part");
            part.putByte("Slot", (byte) 3);
            ListTag items = new ListTag();
            items.add(part);
            CompoundTag carried = new CompoundTag();
            carried.put("Items", items);
            carrying.set(com.voidreclaimer.registry.ModDataComponents.KEPT_UNREAD.get(), net.minecraft.world.item.component.CustomData.of(carried));
            var needs = com.simibubi.create.content.schematics.requirement.ItemRequirement.of(ModBlocks.STATION_CORE.get().defaultBlockState(), null);
            player.getInventory().clearContent();
            player.getInventory().setItem(0, carrying);
            player.getInventory().setItem(1, new ItemStack(ModBlocks.STATION_CORE.get()));
            List<com.voidreclaimer.nanite.SchematicPrint.Paid> paid = com.voidreclaimer.nanite.SchematicPrint.pay(player, needs, false);
            helper.assertTrue(paid != null && paid.size() == 1 && !SavedStacks.carriesUnread(paid.get(0).stack()), "the print paid with " + paid);
            helper.assertTrue(SavedStacks.carriedUnread(player.getInventory().getItem(0)) == 1 && player.getInventory().getItem(1).isEmpty(),
                    "the print did not take the plain core and leave the carrying one: " + player.getInventory().getItem(0) + ", " + player.getInventory().getItem(1));
            helper.assertTrue(com.voidreclaimer.nanite.SchematicPrint.pay(player, needs, true) == null, "with only the carrying core, a print still found one to pay with");
            TestPlayers.remove(player);
            helper.succeed();
        });
    }

    /**
     * L134, part 2's review: a Blueprint Printer pays for a block from the storage beside it, and places it without the paying item's
     * components, so it never takes an item that carries what its block could not read: with a plain one also there, the plain one pays;
     * with only the carrying one, nothing does.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aPrinterNeverPaysWithAnItemThatCarriesWhatItCantRead(GameTestHelper helper) {
        ItemStack carrying = new ItemStack(ModBlocks.RELAY.get());
        ListTag shields = new ListTag();
        shields.add(goneComponent("minecraft:iron_ingot"));
        CompoundTag carried = new CompoundTag();
        carried.put("kept_ion_shields", shields);
        carrying.set(com.voidreclaimer.registry.ModDataComponents.KEPT_UNREAD.get(), net.minecraft.world.item.component.CustomData.of(carried));
        var needs = com.simibubi.create.content.schematics.requirement.ItemRequirement.of(ModBlocks.RELAY.get().defaultBlockState(), null);
        net.neoforged.neoforge.items.ItemStackHandler storage = new net.neoforged.neoforge.items.ItemStackHandler(2);
        storage.setStackInSlot(0, carrying);
        storage.setStackInSlot(1, new ItemStack(ModBlocks.RELAY.get()));
        List<ItemStack> takes = BlueprintPrinterBlockEntity.wouldTake(List.of(storage), needs);
        helper.assertTrue(takes != null && takes.size() == 1 && takes.get(0).is(ModBlocks.RELAY.get().asItem()) && !SavedStacks.carriesUnread(takes.get(0)),
                "the printer would pay with " + takes);
        storage.setStackInSlot(1, ItemStack.EMPTY);
        helper.assertTrue(BlueprintPrinterBlockEntity.wouldTake(List.of(storage), needs) == null, "with only the carrying relay, the printer still found one to pay with");
        helper.succeed();
    }

    /**
     * The owner's answers of 2026-11-28 ({@code n1128q-print-keeps-components}, {@code n1128q-pays-as-plain}): a print places a block
     * without the paying item's components, so an item that carries contents is never paid as a plain one: an Electrolyzer holding its
     * tanks in a nanite print (the Swarm's refill pays the same way), and a Dust Tank holding its dust at the Blueprint Printer. With a plain
     * one also there, the plain one pays; with only the full one, nothing does.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aPrintNeverPaysWithAnItemThatCarriesItsContents(GameTestHelper helper) {
        BlockPos pos = new BlockPos(475_000, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            net.minecraft.server.level.ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
            ItemStack full = new ItemStack(ModBlocks.ELECTROLYZER.get());
            full.set(com.voidreclaimer.registry.ModDataComponents.TANKS.get(), List.of(
                    new net.neoforged.neoforge.fluids.FluidStack(net.minecraft.world.level.material.Fluids.WATER, 4000)));
            var needs = com.simibubi.create.content.schematics.requirement.ItemRequirement.of(ModBlocks.ELECTROLYZER.get().defaultBlockState(), null);
            player.getInventory().clearContent();
            player.getInventory().setItem(0, full);
            player.getInventory().setItem(1, new ItemStack(ModBlocks.ELECTROLYZER.get()));
            List<com.voidreclaimer.nanite.SchematicPrint.Paid> paid = com.voidreclaimer.nanite.SchematicPrint.pay(player, needs, false);
            helper.assertTrue(paid != null && paid.size() == 1 && SavedStacks.paysAsPlain(paid.get(0).stack()), "the print paid with " + paid);
            helper.assertTrue(player.getInventory().getItem(0).has(com.voidreclaimer.registry.ModDataComponents.TANKS.get()) && player.getInventory().getItem(1).isEmpty(),
                    "the print did not take the plain Electrolyzer and leave the full one: " + player.getInventory().getItem(0) + ", " + player.getInventory().getItem(1));
            helper.assertTrue(com.voidreclaimer.nanite.SchematicPrint.pay(player, needs, true) == null, "with only the full Electrolyzer, a print still found one to pay with");
            TestPlayers.remove(player);

            ItemStack dusty = new ItemStack(ModBlocks.DUST_TANK.get());
            dusty.set(com.voidreclaimer.registry.ModDataComponents.HELD_DUST.get(), com.voidreclaimer.dust.DustData.of(40, 0, 0, 0));
            var tank = com.simibubi.create.content.schematics.requirement.ItemRequirement.of(ModBlocks.DUST_TANK.get().defaultBlockState(), null);
            net.neoforged.neoforge.items.ItemStackHandler storage = new net.neoforged.neoforge.items.ItemStackHandler(2);
            storage.setStackInSlot(0, dusty);
            storage.setStackInSlot(1, new ItemStack(ModBlocks.DUST_TANK.get()));
            List<ItemStack> takes = BlueprintPrinterBlockEntity.wouldTake(List.of(storage), tank);
            helper.assertTrue(takes != null && takes.size() == 1 && SavedStacks.paysAsPlain(takes.get(0)), "the printer would pay with " + takes);
            storage.setStackInSlot(1, ItemStack.EMPTY);
            helper.assertTrue(BlueprintPrinterBlockEntity.wouldTake(List.of(storage), tank) == null, "with only the dusty tank, the printer still found one to pay with");
            helper.succeed();
        });
    }

    /**
     * Known issue kept-unread-other-keys: a Relic Locker set down from an item that carries, beside its own list, a key it has no list for
     * (a later version's, an addon's) keeps that key: in its components, saved with it, and its item carries it again when it breaks.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aLockerSetDownKeepsAKeyItHasNoListForAndItsItemCarriesItAgain(GameTestHelper helper) {
        BlockPos pos = new BlockPos(468_000, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            HolderLookup.Provider registries = level.registryAccess();
            BlockState state = ModBlocks.RELIC_LOCKER.get().defaultBlockState();
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            dropped(level, pos).forEach(net.minecraft.world.entity.Entity::discard);
            level.setBlock(pos, state, 3);
            ListTag own = new ListTag();
            own.add(slotted(gone("gone_mod:part"), 0));
            ListTag other = new ListTag();
            other.add(gone("gone_mod:plate"));
            CompoundTag carried = new CompoundTag();
            carried.put("Items", own);
            carried.put("kept_by_a_later_version", other);
            ItemStack item = new ItemStack(state.getBlock());
            item.set(com.voidreclaimer.registry.ModDataComponents.KEPT_UNREAD.get(), net.minecraft.world.item.component.CustomData.of(carried));
            level.getBlockEntity(pos).applyComponentsFromItemStack(item);
            List<String> untaken = com.voidreclaimer.debug.DebugUnreadable.untaken(level, pos).stream()
                    .map(list -> list.key() + " " + list.entries().size()).toList();
            helper.assertTrue(untaken.equals(List.of("kept_by_a_later_version 1")), "set down, the locker leaves untaken " + untaken);

            // Saved whole and loaded again into a new block entity, as a chunk is.
            CompoundTag saved = level.getBlockEntity(pos).saveWithFullMetadata(registries);
            level.removeBlockEntity(pos);
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            level.setBlock(pos, state, 3);
            level.getBlockEntity(pos).loadWithComponents(saved, registries);
            var carries = level.getBlockEntity(pos).collectComponents().get(com.voidreclaimer.registry.ModDataComponents.KEPT_UNREAD.get());
            CompoundTag tag = carries == null ? new CompoundTag() : carries.copyTag();
            helper.assertTrue(ids(tag.getList("Items", Tag.TAG_COMPOUND), entry -> entry).equals(List.of("gone_mod:part"))
                            && ids(tag.getList("kept_by_a_later_version", Tag.TAG_COMPOUND), entry -> entry).equals(List.of("gone_mod:plate")),
                    "saved and loaded again, the locker's item would carry " + tag);

            level.destroyBlock(pos, true);
            List<ItemStack> items = dropped(level, pos).stream().map(net.minecraft.world.entity.item.ItemEntity::getItem)
                    .filter(stack -> stack.is(state.getBlock().asItem())).toList();
            var again = items.size() == 1 ? items.get(0).get(com.voidreclaimer.registry.ModDataComponents.KEPT_UNREAD.get()) : null;
            CompoundTag broken = again == null ? new CompoundTag() : again.copyTag();
            helper.assertTrue(broken.getAllKeys().equals(java.util.Set.of("Items", "kept_by_a_later_version"))
                            && ids(broken.getList("kept_by_a_later_version", Tag.TAG_COMPOUND), entry -> entry).equals(List.of("gone_mod:plate")),
                    "broken, the locker dropped " + items.size() + " of its items, carrying " + broken);
            dropped(level, pos).forEach(net.minecraft.world.entity.Entity::discard);
            helper.succeed();
        });
    }

    /**
     * L134, part 2's review: a printer set down already keeping a schematic it can't read takes none from its item, which keeps its own
     * carried one among the block's components; broken, its item carries both, the item's first, not only the printer's, and a key the
     * printer has no list for stays on it as the item carried it (the kept-unread-helper review).
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aPrinterKeepingASchematicCarriesItsItemsOneOnToo(GameTestHelper helper) {
        BlockPos pos = new BlockPos(458_000, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            HolderLookup.Provider registries = level.registryAccess();
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            level.setBlock(pos, ModBlocks.BLUEPRINT_PRINTER.get().defaultBlockState(), 3);
            BlueprintPrinterBlockEntity printer = (BlueprintPrinterBlockEntity) level.getBlockEntity(pos);
            CompoundTag tag = new CompoundTag();
            tag.put("schematic", goneComponent("create:schematic"));
            printer.loadCustomOnly(tag, registries);
            ItemStack item = new ItemStack(ModBlocks.BLUEPRINT_PRINTER.get());
            ListTag one = new ListTag();
            one.add(goneComponent("create:schematic_and_quill"));
            CompoundTag carried = new CompoundTag();
            carried.put("schematic", one);
            ListTag other = new ListTag();
            other.add(goneComponent("gone_mod:part"));
            carried.put("kept_by_a_later_version", other);
            item.set(com.voidreclaimer.registry.ModDataComponents.KEPT_UNREAD.get(), net.minecraft.world.item.component.CustomData.of(carried));
            printer.applyComponentsFromItemStack(item);
            List<String> untaken = com.voidreclaimer.debug.DebugUnreadable.untaken(level, pos).stream()
                    .map(list -> list.key() + " " + list.entries().size()).toList();
            helper.assertTrue(untaken.equals(List.of("kept_by_a_later_version 1", "schematic 1")), "debug unreadable reads as untaken " + untaken);
            var carries = printer.collectComponents().get(com.voidreclaimer.registry.ModDataComponents.KEPT_UNREAD.get());
            List<String> ids = carries == null ? List.of() : ids(carries.copyTag().getList("schematic", Tag.TAG_COMPOUND), entry -> entry);
            helper.assertTrue(ids.equals(List.of("create:schematic", "create:schematic_and_quill")), "the printer's item would carry " + ids);
            List<String> rest = carries == null ? List.of() : ids(carries.copyTag().getList("kept_by_a_later_version", Tag.TAG_COMPOUND), entry -> entry);
            helper.assertTrue(rest.equals(List.of("gone_mod:part")), "the printer's item would carry, of a key it has no list for, " + rest);
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            dropped(level, pos).forEach(net.minecraft.world.entity.Entity::discard);
            helper.succeed();
        });
    }

    /** A railgun taken out of the world sends what it kept, as saved, with the rest of its crate; launching sends only what it can read. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aBrokenRailgunSendsWhatItKeptInItsCrate(GameTestHelper helper) {
        BlockPos pos = new BlockPos(418_000, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            HolderLookup.Provider registries = level.registryAccess();
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            level.setBlock(pos, ModBlocks.CARGO_RAILGUN.get().defaultBlockState(), 3);
            level.getBlockEntity(pos).loadCustomOnly(plainSaved(registries), registries);
            java.util.Set<java.util.UUID> before = new java.util.HashSet<>(com.voidreclaimer.railgun.RailgunFlights.of(level).stream()
                    .map(com.voidreclaimer.railgun.RailgunFlight::id).toList());
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            List<com.voidreclaimer.railgun.RailgunFlight> spilled = com.voidreclaimer.railgun.RailgunFlights.of(level).stream()
                    .filter(flight -> !before.contains(flight.id())).toList();
            spilled.forEach(flight -> com.voidreclaimer.railgun.RailgunFlights.forget(level, flight.id()));
            helper.assertTrue(spilled.size() == 1, "the broken railgun sent " + spilled.size() + " crates");
            List<CompoundTag> stacks = spilled.get(0).stacks();
            ListTag sent = new ListTag();
            sent.addAll(stacks);
            helper.assertTrue(ids(sent, entry -> entry).equals(List.of("minecraft:stick", "minecraft:diamond", "gone_mod:part", "minecraft:iron_pickaxe"))
                    && stacks.get(3).getCompound("components").contains("gone_mod:affix") && stacks.stream().noneMatch(stack -> stack.contains("Slot")),
                    "the broken railgun's crate holds " + stacks);
            helper.succeed();
        });
    }

    private static List<net.minecraft.world.entity.item.ItemEntity> dropped(ServerLevel level, BlockPos pos) {
        return level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(pos).inflate(3.0));
    }

    private static int count(List<net.minecraft.world.entity.item.ItemEntity> dropped, net.minecraft.world.item.Item item) {
        return dropped.stream().filter(entity -> entity.getItem().is(item)).mapToInt(entity -> entity.getItem().getCount()).sum();
    }

    private static void ionShield(GameTestHelper helper, BlockPos pos, BlockState state) {
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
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
            // The Uplink Seat has no goggle lines to say it in.
            if (be instanceof com.voidreclaimer.machine.MachineGoggles.Readout) {
                saysItKeeps(helper, be, registries, 1);
            }
            // Read again (its mod back) with the slot empty, a kept shield goes in.
            CompoundTag back = new CompoundTag();
            ListTag readable = new ListTag();
            readable.add(new ItemStack(Items.EMERALD).save(registries));
            back.put("kept_ion_shields", readable);
            be.loadCustomOnly(back, registries);
            helper.assertTrue(holder.ionShield().is(Items.EMERALD) && !be.saveCustomOnly(registries).contains("kept_ion_shields"),
                    "a kept shield that can be read didn't come back: " + be.saveCustomOnly(registries));
            if (be instanceof com.voidreclaimer.machine.MachineGoggles.Readout readout) {
                helper.assertTrue(keptLine(readout) == null, "keeping none, its goggles say " + keptLine(readout) + " kept");
            }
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
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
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

    /**
     * {@code be} keeps {@code count} stacks it can't read: its lines say so on the server, and its update tag tells a client how many and
     * sends none of them (the client could not read them and would log them at every update).
     */
    private static void saysItKeeps(GameTestHelper helper, BlockEntity be, HolderLookup.Provider registries, int count) {
        Object said = keptLine((com.voidreclaimer.machine.MachineGoggles.Readout) be);
        helper.assertTrue(Integer.valueOf(count).equals(said), "keeping " + count + ", its goggles say " + said + " kept");
        CompoundTag update = be.getUpdateTag(registries);
        CompoundTag told = update.contains("goggles") ? update.getCompound("goggles") : update;
        helper.assertTrue(told.getInt("unread") == count && !update.toString().contains("gone_mod"), "keeping " + count + ", the client is sent " + update);
    }

    /** The number in the line that says how many stacks are kept for a missing mod, or null with no such line. */
    @javax.annotation.Nullable
    private static Object keptLine(com.voidreclaimer.machine.MachineGoggles.Readout readout) {
        List<net.minecraft.network.chat.Component> lines = new ArrayList<>();
        readout.addMachineLines(lines);
        return lines.stream().map(net.minecraft.network.chat.Component::getContents)
                .filter(line -> line instanceof net.minecraft.network.chat.contents.TranslatableContents said && said.getKey().equals("goggles.void_reclaimer.fabricator.unread"))
                .map(line -> ((net.minecraft.network.chat.contents.TranslatableContents) line).getArgs()[0]).findFirst().orElse(null);
    }

    private interface More {
        void check(BlockEntity be, HolderLookup.Provider registries);
    }

    public static CompoundTag plainSaved(HolderLookup.Provider registries) {
        ListTag items = new ListTag();
        items.add(slotted(new ItemStack(Items.STICK).save(registries), 0));
        items.add(slotted(gone("gone_mod:part"), 1));
        items.add(slotted(goneComponent("minecraft:iron_pickaxe"), 2));
        items.add(slotted(new ItemStack(Items.DIAMOND).save(registries), 0));
        CompoundTag tag = new CompoundTag();
        tag.put("Items", items);
        return tag;
    }

    public static CompoundTag slotted(Tag item, int slot) {
        CompoundTag entry = ((CompoundTag) item).copy();
        entry.putByte("Slot", (byte) slot);
        return entry;
    }

    public static CompoundTag moreEntry(int slot, Tag item) {
        CompoundTag entry = new CompoundTag();
        entry.putInt("slot", slot);
        entry.put("item", item);
        return entry;
    }

    public static CompoundTag gone(String id) {
        CompoundTag item = new CompoundTag();
        item.putString("id", id);
        item.putInt("count", 1);
        return item;
    }

    public static CompoundTag goneComponent(String id) {
        CompoundTag item = gone(id);
        CompoundTag components = new CompoundTag();
        components.putInt("gone_mod:affix", 1);
        item.put("components", components);
        return item;
    }

    public static List<String> ids(ListTag list, Function<CompoundTag, CompoundTag> stackOf) {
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
