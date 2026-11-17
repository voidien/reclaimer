package com.voidreclaimer.link;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.body.ModuleKind;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.energy.Energy;
import com.voidreclaimer.network.WreckFinderPayload;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModTags;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * A Wreck Finder: a sensor that marks a player's wrecks and shells on the HUD, the ones in this level, wherever they are, and the home body
 * while they fly a shell. The list says where each was last seen, and one that is loaded says for itself, so a drifting wreck is marked where
 * it has got to.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class WreckFinder {
    private static final int EVERY_TICKS = 20;

    /** One mark: where it is, and whether it is a wreck, or the home body, rather than a shell. */
    public record Mark(Vec3 at, boolean wreck, boolean home) {}

    private WreckFinder() {}

    /** Whether a sensor slot holds an item tagged {@code #void_reclaimer:modules/wreck_finder} (both sides). */
    public static boolean has(Player player) {
        return Bodies.data(player).hasInstalled(ModuleKind.SENSOR, stack -> stack.is(ModTags.WRECK_FINDER_MODULES));
    }

    /**
     * What {@code player} can see marked here: nothing in low power. The shell they are in is them, and the wreck the death marker points at has
     * its mark already.
     */
    public static List<Mark> marks(ServerPlayer player) {
        if (!Energy.canPowerSystems(player)) {
            return List.of();
        }
        LinkState state = Links.state(player);
        ServerLevel level = player.serverLevel();
        List<Mark> marks = new ArrayList<>();
        Optional<UUID> marked = player.getData(ModAttachments.DEATH_MARKER).wreck();
        for (LinkState.KnownShell known : state.shells()) {
            boolean flown = state.link().filter(link -> link.shell().equals(known.shell())).isPresent();
            if (!known.gone() && !known.drone() && !flown && !marked.filter(known.shell()::equals).isPresent() && known.at().dimension() == level.dimension()) {
                Vec3 at = level.getEntity(known.shell()) instanceof BodyHost host ? host.position() : known.at().position();
                marks.add(new Mark(at, known.wrecked(), false));
            }
        }
        state.link().map(LinkState.Link::from).filter(home -> home.dimension() == level.dimension())
                .ifPresent(home -> marks.add(new Mark(home.position(), false, true)));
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
