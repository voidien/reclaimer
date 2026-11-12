package com.voidreclaimer.body;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.body.ModuleKind;
import com.voidreclaimer.api.event.SystemOnlineEvent;
import com.voidreclaimer.registry.ModAttachments;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Keeps each player's {@link OnlineSystems}, on the server (docs/design/ui.md, "Systems online"): about once a second, the body's frame
 * size class and its sensors that are not in the log yet go into it, the first time ever. A body that already had them when this came in
 * logs them all at its first look. The HUD's boot itself is the client's, and plays as before.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class SystemsLog {
    static final int CHECK_TICKS = 20;

    private SystemsLog() {}

    @SubscribeEvent
    static void onPlayerTick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player && !player.isSpectator() && player.tickCount > 0
                && player.tickCount % CHECK_TICKS == 0) {
            check(player);
        }
    }

    /**
     * One look: logs the body's frame and sensors not logged yet, at the game time of the look, sends the log to the player when it grew, and fires a
     * {@link SystemOnlineEvent} for each new one.
     */
    public static void check(ServerPlayer player) {
        OnlineSystems log = data(player);
        OnlineSystems after = log.after(Bodies.stats(player).size().location(), sensors(Bodies.data(player)), player.serverLevel().getGameTime());
        if (after != log) {
            player.setData(ModAttachments.ONLINE_SYSTEMS, after);
            player.syncData(ModAttachments.ONLINE_SYSTEMS);
            for (OnlineSystems.Entry entry : after.online().subList(log.online().size(), after.online().size())) {
                NeoForge.EVENT_BUS.post(new SystemOnlineEvent(player, entry.kind(), entry.id()));
            }
        }
    }

    public static OnlineSystems data(ServerPlayer player) {
        return player.getData(ModAttachments.ONLINE_SYSTEMS);
    }

    /** The ids of the sensors fitted to {@code body}, in the order the body lists its mounts, as the HUD's boot reads them. */
    static List<ResourceLocation> sensors(BodyData body) {
        List<ResourceLocation> out = new ArrayList<>();
        for (Map.Entry<BodyData.Mount, ItemStack> module : body.modules().entrySet()) {
            if (module.getKey().kind() == ModuleKind.SENSOR && !module.getValue().isEmpty()) {
                out.add(BuiltInRegistries.ITEM.getKey(module.getValue().getItem()));
            }
        }
        return out;
    }
}
