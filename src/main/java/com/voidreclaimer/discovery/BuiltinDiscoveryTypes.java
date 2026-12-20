package com.voidreclaimer.discovery;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.VoidReclaimerRegistries;
import com.voidreclaimer.api.discovery.DiscoveryType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** The mod's own kinds of discovery. */
public final class BuiltinDiscoveryTypes {
    public static final DeferredRegister<DiscoveryType> TYPES = DeferredRegister.create(VoidReclaimerRegistries.DISCOVERY_TYPE, VoidReclaimer.MOD_ID);

    /** Only a line to the players who may see it, as it starts. */
    public static final DeferredHolder<DiscoveryType, DiscoveryType> NOTICE = TYPES.register("notice", () -> new DiscoveryType(NoticeDiscovery.CODEC));

    /** A small wreck drifting slowly past, built and lifted into a Sable body once a player comes near its path ({@link RogueWreckDiscovery}). */
    public static final DeferredHolder<DiscoveryType, DiscoveryType> ROGUE_WRECK = TYPES.register("rogue_wreck", () -> new DiscoveryType(RogueWreckDiscovery.CODEC));

    /** A dust cloud that thickens for a while, then thins again ({@code discovery/bloom}). */
    public static final DeferredHolder<DiscoveryType, DiscoveryType> CLOUD_BLOOM = TYPES.register("cloud_bloom",
            () -> new DiscoveryType(com.voidreclaimer.discovery.bloom.CloudBloomDiscovery.CODEC));

    private BuiltinDiscoveryTypes() {}
}
