package com.voidreclaimer.link;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.body.ModuleKind;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.network.WreckFinderPayload;
import com.voidreclaimer.registry.ModTags;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * A Wreck Finder: a sensor that marks a player's wrecks and shells on the HUD, the ones in this level, wherever they are. The list says where
 * each was last seen, and one that is loaded says for itself, so a drifting wreck is marked where it has got to.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class WreckFinder {
    private static final int EVERY_TICKS = 20;

    /** One mark: where it is, and whether it is a wreck rather than a shell. */
    public record Mark(Vec3 at, boolean wreck) {}

    private WreckFinder() {}

    /** Whether a sensor slot holds an item tagged {@code #void_reclaimer:modules/wreck_finder} (both sides). */
    public static boolean has(Player player) {
        return Bodies.data(player).hasInstalled(ModuleKind.SENSOR, stack -> stack.is(ModTags.WRECK_FINDER_MODULES));
    }

    /** What {@code player} can see marked here. The shell they are in is them. */
    public static List<Mark> marks(ServerPlayer player) {
        LinkState state = Links.state(player);
        ServerLevel level = player.serverLevel();
        List<Mark> marks = new ArrayList<>();
        for (LinkState.KnownShell known : state.shells()) {
            boolean flown = state.link().filter(link -> link.shell().equals(known.shell())).isPresent();
            if (!known.gone() && !flown && known.at().dimension() == level.dimension()) {
                Vec3 at = level.getEntity(known.shell()) instanceof BodyHost host ? host.position() : known.at().position();
                marks.add(new Mark(at, known.wrecked()));
            }
        }
        return marks;
    }

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        if (event.getServer().getTickCount() % EVERY_TICKS == 0) {
            for (ServerPlayer player : event.getServer().getPlayerList().getPlayers()) {
                if (has(player)) {
                    PacketDistributor.sendToPlayer(player, new WreckFinderPayload(marks(player)));
                }
            }
        }
    }
}
