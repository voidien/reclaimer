package com.voidreclaimer.api.dust;

import org.jetbrains.annotations.Nullable;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.capabilities.BlockCapability;

/**
 * Where a block offers its dust to a Fabricator: register a {@link DustSource} for a block or block entity with
 * {@code RegisterCapabilitiesEvent#registerBlockEntity} (or {@code registerBlock}) under {@link #BLOCK}, as for any block capability.
 * A Fabricator looks for one on the blocks touching it and, on a ship or station, on every block entity aboard it.
 */
public final class DustSources {
    /** The block capability a dust-holding block offers; the side asked is the face that touches the Fabricator, or null aboard a ship. */
    public static final BlockCapability<DustSource, @Nullable Direction> BLOCK =
            BlockCapability.createSided(ResourceLocation.fromNamespaceAndPath("void_reclaimer", "dust_source"), DustSource.class);

    private DustSources() {}
}
