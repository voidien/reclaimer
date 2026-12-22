package com.voidreclaimer.earth;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.flight.Landers;
import com.voidreclaimer.flight.ThrusterFlight;
import com.voidreclaimer.network.EngageThrustersPayload;
import com.voidreclaimer.replicator.Replicator;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * The short line a walking body (the Mech) is shown the moment it is through the portal over Ruined Earth: "Hold Space to engage your
 * thrusters" (the owner's answer of 2026-11-23, row {@code n1123m-arrival-names-space}). It falls from the arrival height and has
 * seconds, and the long arrival line is three rows of chat. It is a vanilla subtitle under an empty title, in the middle of the screen:
 * the chat's rows lie over the left half of the action bar and of the HUD's own red line ({@code FlightHudLayer}, "FALLING: SPACE FOR
 * THRUSTERS"), which says the same for the rest of the fall, so nothing is repeated from here. A subtitle is drawn twice the font's
 * size, about 254 px for these words with Space bound, so it fits the narrowest GUI, 320 wide. A body with a Landing Module is not
 * told: the module brings it down.
 *
 * <p>On a body's first arrival over Earth its thrusters are engaged for it (the owner's answer of 2026-12-21, row
 * {@code n1220d-earth-first-fall}: the 12-20 playthrough's Mech fell to its death in 5 s while the arrival's chat was still being read), and
 * the subtitle says so and names the key for next time. Only the client keeps a body's flight input, so the server sends it
 * {@link EngageThrustersPayload}; it goes out from the dimension-changed event, which comes after the change has synced the body's
 * attachments: the arrival's callback comes before, and a client told there would still hold the body it had before the change.
 *
 * <p>A body that comes back to the game off the ground over Earth has them engaged too (the owner's answer of 2026-12-21, row
 * {@code n1221j-earth-rejoin-thrusters}): the engaged state is the client's alone and not saved, so a Mech left hovering fell to its
 * death. One that left standing on the ground comes back walking. It is shown nothing: the HUD reads its thrusters.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class EngageHint {
    /** Bodies told on arrival whose thrusters are engaged once the change is done; not saved (an arrival is one tick). */
    private static final Set<UUID> ENGAGE_AFTER_THE_CHANGE = ConcurrentHashMap.newKeySet();

    private EngageHint() {}

    /** Whether a body told on arrival has its thrusters engaged for it: on its first arrival over Earth only. */
    static boolean engagesForIt(boolean told, boolean firstVisit) {
        return told && firstVisit;
    }

    /**
     * Whether a body that logs in has its thrusters engaged for it: over Earth, off the ground, and one a first arrival would engage
     * ({@code told}, {@link #onArrival(boolean, boolean)}).
     */
    static boolean engagesOnRejoin(boolean overEarth, boolean onGround, boolean told) {
        return overEarth && !onGround && told;
    }

    /** Whether Earth is missing from the dimensions this player has been in: its first arrival, asked before the arrival notes it. */
    static boolean firstVisit(List<ResourceLocation> visited) {
        return !visited.contains(RuinedEarth.DIMENSION.location());
    }

    /** Whether a body just through the portal is told: one that walks until its thrusters are engaged, with nothing to take the fall. */
    static boolean onArrival(boolean canEngage, boolean lander) {
        return canEngage && !lander;
    }

    /**
     * Whether this body, just arrived over Earth, is told. Its last input is from the far side of the portal, so whether it had engaged
     * there is not asked. Only the arrival calls this, so the level is not asked either.
     */
    public static boolean onArrival(Player player) {
        return onArrival(ThrusterFlight.canEngage(player), Landers.of(player) != null);
    }

    /** The line, naming the key the player has bound to jump. */
    public static Component line() {
        return Component.translatable("title.void_reclaimer.engage.subtitle", Component.keybind("key.jump"));
    }

    /** The line on a first arrival, whose thrusters are engaged for it: it says so and names the key for next time. */
    public static Component firstLine() {
        return Component.translatable("title.void_reclaimer.engage.first_subtitle", Component.keybind("key.jump"));
    }

    /**
     * On arrival over Earth, from the dimension change's callback: before the change notes Earth among the dimensions visited, so a
     * first arrival reads as one.
     */
    public static void tell(ServerPlayer player) {
        tell(player, firstVisit(Replicator.data(player).dimensionsVisited()));
    }

    /**
     * Shows {@code player} the line if it is one to be told ({@link #onArrival(Player)}), in the vanilla title's default times; on a
     * first visit the line that says its thrusters are engaged, and they are once the dimension change is done.
     */
    public static void tell(ServerPlayer player, boolean firstVisit) {
        boolean told = onArrival(player);
        if (!told) {
            return;
        }
        boolean engage = engagesForIt(told, firstVisit);
        player.connection.send(new ClientboundSetSubtitleTextPacket(engage ? firstLine() : line()));
        player.connection.send(new ClientboundSetTitleTextPacket(Component.empty()));
        if (engage) {
            ENGAGE_AFTER_THE_CHANGE.add(player.getUUID());
        }
    }

    @SubscribeEvent
    static void onChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && ENGAGE_AFTER_THE_CHANGE.remove(player.getUUID())) {
            PacketDistributor.sendToPlayer(player, EngageThrustersPayload.INSTANCE);
        }
    }

    /**
     * The login event comes after the body's attachments are synced and after a saved vehicle is mounted; last of its listeners, so it
     * reads where the others leave the body. Whether it stands on the ground is what its player file says.
     */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && engagesOnRejoin(RuinedEarth.is(player.level()), player.onGround(), onArrival(player))) {
            PacketDistributor.sendToPlayer(player, EngageThrustersPayload.INSTANCE);
        }
    }

    @SubscribeEvent
    static void onLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        ENGAGE_AFTER_THE_CHANGE.remove(event.getEntity().getUUID());
    }
}
