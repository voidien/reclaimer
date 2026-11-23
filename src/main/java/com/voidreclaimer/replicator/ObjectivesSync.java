package com.voidreclaimer.replicator;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.dust.DustKinds;
import com.voidreclaimer.network.ObjectivesPayload;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Sends each player their next objectives ({@link Objectives}) when they change: after each milestone check, about once a second, and
 * afresh after a login. An idle player is sent nothing.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class ObjectivesSync {
    /** What each player was last sent, as a hash of the panel's text and its bars to the percent. */
    private static final Map<UUID, Integer> SENT = new ConcurrentHashMap<>();

    private ObjectivesSync() {}

    /** The player's objectives now, as the panel shows them. */
    public static List<ObjectivesPayload.Entry> of(ServerPlayer player) {
        var access = player.registryAccess();
        MilestoneProgress.Names names = new MilestoneProgress.Names() {
            @Override
            public Component dustKind(ResourceLocation kind) {
                return DustKinds.name(access, kind);
            }

            @Override
            public Component item(ResourceLocation item) {
                return BuiltInRegistries.ITEM.get(item).getDescription();
            }

            @Override
            public Component dimension(ResourceLocation dimension) {
                return Component.translatable("dimension." + dimension.getNamespace() + "." + dimension.getPath());
            }
        };
        var context = Replicator.context(player, Replicator.data(player));
        return Objectives.next(Milestones.all(access), context, names, Objectives.SHOWN, com.voidreclaimer.dyson.DysonSphereData.of(player.serverLevel())).stream()
                .map(objective -> new ObjectivesPayload.Entry(Milestones.title(access, objective.key()), Milestones.hint(access, objective.key()),
                        objective.share(), objective.line()))
                .toList();
    }

    /** Sends {@code player} their objectives if they differ from what they were last sent. */
    public static void send(ServerPlayer player) {
        List<ObjectivesPayload.Entry> objectives = of(player);
        int shown = 1;
        for (ObjectivesPayload.Entry entry : objectives) {
            shown = 31 * shown + (entry.title().getString() + "|" + entry.line().getString()).hashCode();
            shown = 31 * shown + Math.round(entry.share() * 100f);
        }
        Integer before = SENT.put(player.getUUID(), shown);
        if (before == null || before != shown) {
            PacketDistributor.sendToPlayer(player, new ObjectivesPayload(objectives));
        }
    }

    /** A login starts afresh, so the client gets its objectives at the next check. */
    @SubscribeEvent
    static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        SENT.remove(event.getEntity().getUUID());
    }
}
