package com.voidreclaimer.debug.showcase.blocks;

import com.voidreclaimer.debug.showcase.Exhibit;
import com.voidreclaimer.debug.showcase.Supplies;
import com.voidreclaimer.debug.showcase.blocks.BlockCategories.Gallery;
import com.voidreclaimer.registry.ModItems;
import java.util.List;
import net.minecraft.world.item.Items;

/** The showcase's exhibits of the blocks hall, listed in docs/showcase/blocks.md. Its own list, so its builders touch no other file. */
public final class BlocksWing {
    private BlocksWing() {}

    public static List<Exhibit> exhibits() {
        return List.of(
                new BlockGallery("blocks_hull", 0, Gallery.HULL, List.of(
                        "Hull blocks: every plate grade and paint as",
                        "block, slab and stairs, then windows, grating,",
                        "frames, a door, hatches and lights.",
                        "Doors and hatches open by hand or redstone:",
                        "try the lever from the chest.",
                        "Lamps and strips shine on Forge Energy: set",
                        "the creative energy block against one."),
                        level -> List.of(Supplies.creativeEnergy(1), Supplies.of(Items.LEVER, 4), Supplies.of(Items.REDSTONE, 32))),
                new BlockGallery("blocks_asteroid", 1, Gallery.ASTEROID, List.of(
                        "Asteroid rock: the four base rocks, the four",
                        "rich ones, then every stone, ice and snow.",
                        "Fit the Mechanical Drill from the chest as a",
                        "tool and drill them for dust."),
                        level -> List.of(Supplies.of(ModItems.MECHANICAL_DRILL.get(), 1))),
                new BlockGallery("blocks_ores", 2, Gallery.ORES, List.of(
                        "Every asteroid ore.",
                        "Fit the Ore Prospector from the chest as a",
                        "sensor to find their veins out in the field."),
                        level -> List.of(Supplies.of(ModItems.ORE_PROSPECTOR.get(), 1))),
                new BlockGallery("blocks_machines", 3, Gallery.MACHINES, List.of(
                        "Every machine and device block, alone and",
                        "idle. Station Core and Relay hang in glow",
                        "item frames: placed, a core joins the station",
                        "list and a relay the relay list.",
                        "The Factory and Ships wings show them at work."),
                        level -> List.of()),
                new BlockGallery("blocks_earth", 4, Gallery.EARTH, List.of(
                        "Earth's blocks: slag, portal frame, airship",
                        "parts, the Terraforming Spire and the stones",
                        "of the Monolith and the Pylon.",
                        "Data Monolith and Shield Pylon hang in glow",
                        "item frames: placed, each registers itself",
                        "and draws its ghost."),
                        level -> List.of()),
                new BlockGallery("blocks_relic", 5, Gallery.RELIC, List.of(
                        "Relic blocks: what old wrecks are built of.",
                        "The Salvage Tool from the chest breaks them",
                        "for dust. The Cutting Torch, an old part a",
                        "wreck teaches, cuts the rock around them:",
                        "fit it as a tool."),
                        level -> List.of(Supplies.of(ModItems.CUTTING_TORCH.get(), 1), Supplies.of(ModItems.SALVAGE_TOOL.get(), 1))),
                new BlockGallery("blocks_other", 6, Gallery.OTHER, List.of(
                        "Everything else: scaffold, the tether anchor,",
                        "the old Mass Driver parts, and any block",
                        "newer than this hall's sorting."),
                        level -> List.of()),
                new ItemsArchive(),
                new FluidsExhibit());
    }
}
