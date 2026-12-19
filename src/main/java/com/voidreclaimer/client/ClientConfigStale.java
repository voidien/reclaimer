package com.voidreclaimer.client;

import com.voidreclaimer.ClientConfig;
import com.voidreclaimer.ConfigStale;
import com.voidreclaimer.VoidReclaimer;
import java.util.List;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.config.ModConfigEvent;

/**
 * {@link ConfigStale} for the client config ({@code void_reclaimer-client.toml}, backlog n1127d-client-config-snapshot): a warning in
 * the log for each option the file kept from an old default, so a HUD or a scanner that looks different on one machine shows why. Only a
 * client loads this class, and with it {@link ClientConfig}, which only {@code VoidReclaimerClient} registers. A client default that
 * changes from now on adds its old value to one of the three lists; {@code ClientConfigStaleTest} and {@code tools/config_stale_check.py}
 * hold {@code client_config_defaults.txt} against them.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID, value = Dist.CLIENT)
public final class ClientConfigStale {
    private ClientConfigStale() {}

    /** The client config's file, named in its warnings. */
    public static final String FILE = "void_reclaimer-client.toml";

    /** Every numeric client option whose default has changed, with its old default: none yet (the two opacity changes were renames). */
    public static List<ConfigStale.Changed> changed() {
        return List.of();
    }

    /** Every yes-or-no client option whose default has changed, with its old default: none yet. */
    public static List<ConfigStale.ChangedFlag> changedFlags() {
        return List.of();
    }

    /** Every named-choice client option whose default has changed, with its old default: none yet. */
    public static List<ConfigStale.ChangedEnum> changedEnums() {
        return List.of();
    }

    @SubscribeEvent
    static void onLoad(ModConfigEvent.Loading event) {
        tell(event.getConfig());
    }

    @SubscribeEvent
    static void onReload(ModConfigEvent.Reloading event) {
        tell(event.getConfig());
    }

    private static void tell(ModConfig config) {
        if (config.getSpec() != ClientConfig.SPEC) {
            return;
        }
        ConfigStale.warnAll(changed(), changedFlags(), changedEnums(), FILE);
    }
}
