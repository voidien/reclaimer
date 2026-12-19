package com.voidreclaimer.debug;

import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.body.BodyData;
import com.voidreclaimer.body.BodyRules;
import com.voidreclaimer.body.BodyView;
import com.voidreclaimer.body.BuiltinBodies;
import com.voidreclaimer.body.Parts;
import com.voidreclaimer.link.BodyHost;
import com.voidreclaimer.link.BodyUplink;
import com.voidreclaimer.link.LinkState;
import com.voidreclaimer.link.Links;
import com.voidreclaimer.registry.ModItems;
import com.voidreclaimer.space.hold.Hold;
import com.voidreclaimer.space.hold.Holds;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.Locale;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;

/**
 * {@code scene orbit aboard [radius] wake} (backlog n1201f-orbit-aboard-wake): the wake onto a fast deck in one command. The player stands
 * held on the chosen deck while every deck is still at rest and no test black hole pulls; a Mech shell of theirs is set at the view above,
 * and the body leaves through its own Uplink ({@link BodyUplink#connect}, which a moving deck refuses), so the link keeps the body's spot on
 * the deck. Then the pull is set and the decks sent round, the body's mirror riding the deck, and {@link #WAKE_AFTER_TICKS} ticks later
 * the player is woken by the real wake ({@link Links#requestWake}) onto the deck as it goes round. Only existing code is called: nothing
 * here changes how a link, a ride or a wake works.
 */
public final class OrbitWake {
    /** Ticks from the decks going round to the wake: five seconds, the 30 deck about two fifths of a lap round from where the body was left. */
    public static final int WAKE_AFTER_TICKS = 100;

    /**
     * The field's radius on the wake's deck: an Uplink fits only a Ship-size body, which parks only with every corner of its boxes in the
     * field, and a Frigate is 17 blocks across; the next deck round is over 70 blocks off.
     */
    public static final int FIELD = 24;

    /** The scene's waits for one player: a build again takes their place. */
    private record Key(UUID player) {}

    private OrbitWake() {}

    /**
     * Runs the wake on {@code deck}, the player stood on it already ({@code OrbitScene.standAboard}); {@code go} sets the pull and sends the
     * decks round. Any step that cannot be done says why and still sends the decks round, so the plain scene is left.
     */
    static void start(ServerLevel level, ServerSubLevel deck, ServerPlayer player, TestScenes.View view, Runnable go) {
        Hold hold = Holds.of(player);
        if (hold == null || !hold.ship.equals(deck.getUniqueId())) {
            say(player, "Not held on " + deck.getName() + ", so no body is left there and no wake follows: the decks go round without it", ChatFormatting.RED);
            go.run();
            return;
        }
        String fitted = uplink(player);
        if (!BodyUplink.has(player)) {
            say(player, fitted, ChatFormatting.RED);
            go.run();
            return;
        }
        if (fitted != null) {
            say(player, fitted, ChatFormatting.GRAY);
        }
        BodyHost shell = BodyHost.shellAt(level, view.at(), Bodies.preset(BuiltinBodies.MECH), player.getUUID(), UUID.randomUUID());
        shell.addTag(OrbitScene.SHELL_TAG);
        Links.landed(shell);
        UUID id = shell.getUUID();
        if (!BodyUplink.connect(player, id)) {
            say(player, "Your Uplink refused to leave the body on " + deck.getName() + " (said above): the decks go round without it", ChatFormatting.RED);
            go.run();
            return;
        }
        Key key = new Key(player.getUUID());
        SceneArrival.whenLoaded(key, () -> deck.isRemoved() || player.hasDisconnected() || Links.state(player).linked(), () -> {
            if (deck.isRemoved() || player.hasDisconnected()) {
                return;
            }
            go.run();
            if (!leftOn(player, deck)) {
                say(player, "The link from your Uplink was not made from " + deck.getName() + ": the decks go round, and no wake follows", ChatFormatting.RED);
                return;
            }
            say(player, String.format(Locale.ROOT, "Left your body on %s through its own Uplink, for a Mech shell at the view: the decks go round now, "
                    + "your body riding its deck, and you wake on it in %d s", deck.getName(), WAKE_AFTER_TICKS / 20), ChatFormatting.RESET);
            long at = level.getGameTime();
            SceneArrival.whenLoaded(key, () -> deck.isRemoved() || player.hasDisconnected() || level.getGameTime() - at >= WAKE_AFTER_TICKS, () -> {
                if (deck.isRemoved() || player.hasDisconnected() || !leftOn(player, deck)) {
                    return;
                }
                UUID worn = Links.state(player).link().map(LinkState.Link::shell).orElse(id);
                Links.requestWake(player, result -> {
                    // The shell goes back in the world at the view: tagged, so building again takes it away as it does the scene's others.
                    Entity back = level.getEntity(worn);
                    if (back != null) {
                        back.addTag(OrbitScene.SHELL_TAG);
                    }
                    Hold now = Holds.of(player);
                    boolean onDeck = now != null && now.ship.equals(deck.getUniqueId());
                    say(player, "Woke (" + result.name() + ") " + (onDeck ? "held on " + deck.getName() + " as it goes round"
                            : "not held on " + deck.getName() + (now == null ? "" : " (held on another ship)") + ": debug held says why"),
                            onDeck ? ChatFormatting.RESET : ChatFormatting.RED);
                });
            }, () -> {});
        }, () -> say(player, "The link from your Uplink was not made after " + SceneArrival.MOST_TICKS / 20 + " seconds", ChatFormatting.GOLD));
    }

    /** Whether {@code player} is linked from their own Uplink with the body left on {@code deck}. */
    public static boolean leftOn(ServerPlayer player, ServerSubLevel deck) {
        return Links.state(player).link().filter(link -> link.seat().filter(player.getUUID()::equals).isPresent())
                .flatMap(LinkState.Link::aboard).filter(aboard -> aboard.ship().equals(deck.getUniqueId())).isPresent();
    }

    /**
     * Fits an Uplink module made from nothing in the first empty mount of its kind that takes it, by the Body tab's rules, when the body has
     * no working one; a mount with a module in it is never emptied. Returns what to say: null when one was there already.
     */
    @Nullable
    static String uplink(ServerPlayer player) {
        if (BodyUplink.has(player)) {
            return null;
        }
        ItemStack stack = new ItemStack(ModItems.UPLINK_MODULE.get());
        var module = Parts.module(stack);
        BodyView view = Bodies.view(player);
        BodyRules.Check last = null;
        for (BodyData.Mount mount : view.mounts()) {
            if (module == null || mount.kind() != module.kind() || !view.data().module(mount).isEmpty()) {
                continue;
            }
            last = BodyRules.canInstallModule(view, mount, stack);
            if (last == BodyRules.Check.OK) {
                Bodies.store(player, view.data().withModule(mount, stack));
                return "Fitted an Uplink module, made from nothing, in " + mount;
            }
        }
        return "No Uplink module fits your body" + (last == null ? " (no empty utility mount)" : " (" + last + ")")
                + ": try body preset @s ship, then the scene again";
    }

    private static void say(ServerPlayer player, String text, ChatFormatting colour) {
        player.sendSystemMessage(Component.literal(text).withStyle(colour));
    }
}
