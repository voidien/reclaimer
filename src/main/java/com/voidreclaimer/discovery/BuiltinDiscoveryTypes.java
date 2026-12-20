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

    private BuiltinDiscoveryTypes() {}
}
