package com.voidreclaimer.debug;

import com.voidreclaimer.VoidReclaimer;
import net.minecraft.server.MinecraftServer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStartingEvent;

/**
 * A LAN check aid for the test clients, whose accounts have no real session: with {@code -Dvoid_reclaimer.lanOffline=true} (the test
 * client's {@code -PlanOffline}, which {@code tools/client-test/quick.sh start} passes), a world the client hosts lets players in without
 * checking their accounts, as the dedicated test server does ({@code online-mode=false}). Without it, a LAN game checks them as vanilla
 * does, and a test client's second player meets "Invalid session". Never on a dedicated server, which reads its own
 * {@code server.properties}.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class LanOffline {
    public static final String PROPERTY = "void_reclaimer.lanOffline";

    private LanOffline() {
    }

    /** Whether a server starting now skips the account check: a client's own world, and only with the property set. */
    static boolean applies(boolean dedicated, boolean property) {
        return property && !dedicated;
    }

    @SubscribeEvent
    static void onServerStarting(ServerStartingEvent event) {
        MinecraftServer server = event.getServer();
        if (applies(server.isDedicatedServer(), Boolean.getBoolean(PROPERTY))) {
            server.setUsesAuthentication(false);
            VoidReclaimer.LOGGER.warn("-D{}: this world, opened to LAN, lets players in without checking their accounts", PROPERTY);
        }
    }
}
