package com.voidreclaimer.api.dust;

import org.jetbrains.annotations.Nullable;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.capabilities.BlockCapability;

/**
 * Where a block offers its dust to a Fabricator: register a {@link DustSource} for a block entity with
 * {@code RegisterCapabilitiesEvent#registerBlockEntity} (or, for a block without one, {@code registerBlock}) under {@link #BLOCK}, as for
 * any block capability. A Fabricator looks for one on the blocks touching it and, on a ship or station, on every block entity aboard it:
 * a block with no block entity is found only while it touches the Fabricator, never aboard a ship, so give a tank a block entity.
 * A Powered Press draws its Metallic dust from one touching it, and from no other, aboard a ship too.
 *
 * <p>The side asked is the face that touches the Fabricator, or {@code null} aboard a ship, where the whole store is meant and no
 * face restriction applies: a provider that offers nothing for a null side is never found aboard. A source is told apart from another by
 * the position of its block, not by object equality, so a provider may build a new object for each lookup; two lookups of one block
 * must reach the same store.
 */
public final class DustSources {
    /** The block capability a dust-holding block offers; the side asked is the face that touches the Fabricator, or null aboard a ship. */
    public static final BlockCapability<DustSource, @Nullable Direction> BLOCK =
            BlockCapability.createSided(ResourceLocation.fromNamespaceAndPath("void_reclaimer", "dust_source"), DustSource.class);

    private DustSources() {}
}
