package com.voidreclaimer.dyson;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.earth.RuinedEarth;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.space.ModDimensions;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Keeps Ruined Earth's copy of the Dyson numbers ({@link ModAttachments#EARTH_DYSON_SKY}) the same as deep space's, once a second, so a
 * client on Earth, which has no deep-space level, draws the swarm as it is now: a player who joins on Earth sees it at once, and a launch made
 * while they are there shows within a second (the owner's answer n1208g-earth-sky-sync, 2026-12-08; before, the sky drew the swarm as last
 * seen in deep space). It looks instead of being told by every writer, so a new writer of the deep-space numbers needs nothing here.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class EarthDysonSky {
    /** How often the copy is compared, in server ticks. */
    static final int EVERY = 20;

    private EarthDysonSky() {}

    @SubscribeEvent
    static void onTick(ServerTickEvent.Post event) {
        if (event.getServer().getTickCount() % EVERY == 0) {
            mirror(event.getServer());
        }
    }

    /** Copies deep space's Dyson numbers to Ruined Earth when they differ (a changed copy is synced to the clients there); returns whether it did. */
    public static boolean mirror(MinecraftServer server) {
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        ServerLevel earth = server.getLevel(RuinedEarth.DIMENSION);
        if (space == null || earth == null) {
            return false;
        }
        DysonSphereData now = space.getData(ModAttachments.DYSON_SPHERE);
        if (now.equals(earth.getData(ModAttachments.EARTH_DYSON_SKY))) {
            return false;
        }
        earth.setData(ModAttachments.EARTH_DYSON_SKY, now);
        return true;
    }
}
