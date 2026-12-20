package com.voidreclaimer.discovery;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.VoidReclaimerRegistries;
import com.voidreclaimer.api.discovery.DiscoveryType;
import com.voidreclaimer.discovery.comet.CometDiscovery;
import com.voidreclaimer.discovery.shower.RockShowerDiscovery;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** The mod's own kinds of discovery. */
public final class BuiltinDiscoveryTypes {
    public static final DeferredRegister<DiscoveryType> TYPES = DeferredRegister.create(VoidReclaimerRegistries.DISCOVERY_TYPE, VoidReclaimer.MOD_ID);

    /** Only a line to the players who may see it, as it starts. */
    public static final DeferredHolder<DiscoveryType, DiscoveryType> NOTICE = TYPES.register("notice", () -> new DiscoveryType(NoticeDiscovery.CODEC));

    /** A comet: an ice head on a straight pass, made as a player comes near ({@code discovery/comet/CometDiscovery}). */
    public static final DeferredHolder<DiscoveryType, DiscoveryType> COMET = TYPES.register("comet", () -> new DiscoveryType(CometDiscovery.CODEC));

    /** A rock shower: small rocks of stone and ore drifting past side by side ({@code discovery/shower/RockShowerDiscovery}). */
    public static final DeferredHolder<DiscoveryType, DiscoveryType> ROCK_SHOWER = TYPES.register("rock_shower", () -> new DiscoveryType(RockShowerDiscovery.CODEC));

    private BuiltinDiscoveryTypes() {}
}
