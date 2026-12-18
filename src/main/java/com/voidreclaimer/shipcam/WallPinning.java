package com.voidreclaimer.shipcam;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.body.HudLinks;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModDataComponents;
import com.voidreclaimer.ship.Ships;
import com.voidreclaimer.space.hold.Holds;
import dev.ryanhcode.sable.sublevel.SubLevel;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * The server side of the Feed Card's wall panels ({@code cam-card-wall}, ship cameras PR 10; {@link WallPins}): the card used on a block's
 * face by a player whose body draws AR (the HUD Link Mk II, {@link HudLinks#drawsAr}) pins its camera's feed there, in the frame of the
 * vessel the block is on (or the world's), its top edge as a Video Screen placed there would have it ({@link ScreenPlane#hanging}); used
 * sneaking on a face that has a pin it takes that pin down ({@link FeedCardItem#useOn}). At most {@link Config#CAMERA_WALL_PINS} a player.
 *
 * <p>About once a second ({@link #EVERY}) a player's pins on vessels are looked at, and one whose vessel is gone is dropped ({@link #gone}):
 * its plot is a removed ship's ({@link Ships#removedPlot}; an unloaded ship's plot keeps it), or another ship has its plot now. A pin in
 * the world, or whose dimension is not loaded, stays. Loads nothing. Server thread only.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class WallPinning {
    /** Ticks between looks at a player's pins for vessels that are gone. */
    public static final int EVERY = 20;

    private WallPinning() {}

    @SubscribeEvent
    static void onPlayerTick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player && player.tickCount % EVERY == 0) {
            dropGone(player);
        }
    }

    /** What a use of the card on a face would do, worked out on both sides alike, so the client's answer to the click is the server's. */
    public enum Use {
        /** Pins the card's camera there (or changes the pin there to it, or finds it there already, or finds the player full). */
        PIN,
        /** Takes down the pin there: sneaking, on a face that has one. */
        TAKE_DOWN,
        /** Says the card needs a camera first: a Mk II, not sneaking, an unlinked card. */
        LINK_FIRST,
        /** Says pinning needs a Mk II: a linked card, not sneaking, no Mk II. */
        NEEDS_MK2,
        /** Nothing: the click goes on (sneaking where there is no pin clears the card, as in the air; an unlinked card with no Mk II). */
        PASS
    }

    /** What a use does: pure. */
    public static Use use(boolean sneaking, boolean pinThere, boolean drawsAr, boolean linked) {
        if (sneaking) {
            return pinThere ? Use.TAKE_DOWN : Use.PASS;
        }
        if (!linked) {
            return drawsAr ? Use.LINK_FIRST : Use.PASS;
        }
        return drawsAr ? Use.PIN : Use.NEEDS_MK2;
    }

    /** What a use of {@code card} by {@code player} on {@code face} of the block at {@code pos} does, on either side. */
    public static Use use(Player player, ItemStack card, Level level, BlockPos pos, Direction face) {
        CameraLink link = card.get(ModDataComponents.CAMERA_LINK.get());
        boolean pinThere = player.getData(ModAttachments.WALL_PINS).at(GlobalPos.of(level.dimension(), pos), face) != null;
        return use(com.voidreclaimer.flight.FlightSneakUse.sneaking(player), pinThere, HudLinks.drawsAr(player), link != null && link.linked());
    }

    /** Does {@code use} on the server and says what it did to the player; nothing for {@link Use#PASS}. */
    public static void act(Use use, ServerPlayer player, ItemStack card, ServerLevel level, BlockPos pos, Direction face) {
        Component said = switch (use) {
            case PIN -> pin(player, card.get(ModDataComponents.CAMERA_LINK.get()).camera(), level, pos, face);
            case TAKE_DOWN -> takeDown(player, GlobalPos.of(level.dimension(), pos), face);
            case LINK_FIRST -> Component.translatable("message.void_reclaimer.feed_card.screen_empty").withStyle(ChatFormatting.GRAY);
            case NEEDS_MK2 -> Component.translatable("message.void_reclaimer.feed_card.pin_needs_mk2").withStyle(ChatFormatting.GRAY);
            case PASS -> null;
        };
        if (said != null) {
            player.displayClientMessage(said, true);
        }
    }

    /**
     * Pins camera {@code camera} on {@code face} of the block at {@code pos} for {@code player}, and what to tell them: a new pin, the pin
     * there changed to it, the same one there already, or refused at the cap.
     */
    public static Component pin(ServerPlayer player, int camera, ServerLevel level, BlockPos pos, Direction face) {
        SubLevel ship = Ships.shipAt(level, pos);
        WallPins.Pin pin = new WallPins.Pin(GlobalPos.of(level.dimension(), pos), face, up(player, ship, face), camera,
                Optional.ofNullable(ship).map(SubLevel::getUniqueId));
        WallPins.Pinned done = player.getData(ModAttachments.WALL_PINS).with(pin, Config.CAMERA_WALL_PINS.get());
        if (done.outcome() == WallPins.Outcome.PINNED || done.outcome() == WallPins.Outcome.CHANGED) {
            player.setData(ModAttachments.WALL_PINS, done.after());
        }
        return switch (done.outcome()) {
            case PINNED -> Component.translatable("message.void_reclaimer.feed_card.pinned", camera).withStyle(ChatFormatting.AQUA);
            case CHANGED -> Component.translatable("message.void_reclaimer.feed_card.pin_changed", camera).withStyle(ChatFormatting.AQUA);
            case SAME -> Component.translatable("message.void_reclaimer.feed_card.pin_same", camera).withStyle(ChatFormatting.AQUA);
            case FULL -> Component.translatable("message.void_reclaimer.feed_card.pins_full", Config.CAMERA_WALL_PINS.get())
                    .withStyle(ChatFormatting.GRAY);
        };
    }

    /** Takes down {@code player}'s pin on {@code face} of the block at {@code place}, and what to tell them. */
    public static Component takeDown(ServerPlayer player, GlobalPos place, Direction face) {
        WallPins pins = player.getData(ModAttachments.WALL_PINS);
        WallPins.Pin pin = pins.at(place, face);
        if (pin == null) {
            return Component.translatable("message.void_reclaimer.feed_card.no_pin").withStyle(ChatFormatting.GRAY);
        }
        player.setData(ModAttachments.WALL_PINS, pins.without(place, face));
        return Component.translatable("message.void_reclaimer.feed_card.unpinned", pin.camera()).withStyle(ChatFormatting.AQUA);
    }

    /**
     * The way a panel pinned on {@code face} has its top edge, for {@code player} pinning it on a block of {@code ship} (null: the world),
     * in that frame: as a Video Screen placed there by the player would hang ({@link ScreenPlane#hanging}): the frame's up on a wall, on a
     * floor the far edge as the player looks, on a ceiling the near one.
     */
    static Direction up(Player player, @Nullable SubLevel ship, Direction face) {
        Vec3 view = VideoScreenBlock.inFrame(ship, player.getViewVector(1.0f));
        Vec3 viewTop = VideoScreenBlock.inFrame(ship, VideoScreenBlock.viewTopInWorld(player));
        Vec3 worldUp = Holds.worldUp(player);
        Direction frameUp = worldUp == null ? Direction.UP : Direction.getNearest(VideoScreenBlock.inFrame(ship, worldUp));
        ScreenPlane.Hanging hanging = ScreenPlane.hanging(face, view, frameUp, viewTop);
        return ScreenPlane.up(hanging.face(), hanging.facing());
    }

    /** Drops {@code player}'s pins whose vessel is gone ({@link #gone}); saves (and so sends) only when one went. */
    public static void dropGone(ServerPlayer player) {
        WallPins pins = player.getData(ModAttachments.WALL_PINS);
        if (pins.pins().isEmpty()) {
            return;
        }
        WallPins kept = pins.keeping(pin -> !gone(player.server, pin));
        if (kept != pins) {
            player.setData(ModAttachments.WALL_PINS, kept);
        }
    }

    /**
     * Whether {@code pin}'s vessel is gone: its plot is a removed ship's ({@link Ships#removedPlot}), or another ship is at its place now.
     * Never for a pin in the world, one in a dimension not loaded, or one whose vessel only unloaded.
     */
    public static boolean gone(MinecraftServer server, WallPins.Pin pin) {
        if (pin.vessel().isEmpty()) {
            return false;
        }
        ServerLevel level = server.getLevel(pin.place().dimension());
        if (level == null) {
            return false;
        }
        BlockPos pos = pin.place().pos();
        if (Ships.removedPlot(level, pos)) {
            return true;
        }
        SubLevel now = Ships.shipAt(level, pos);
        return now != null && !now.getUniqueId().equals(pin.vessel().get());
    }

    /** Why {@code pin} would stay or go now, for {@code debug wallpins}: read-only. */
    public static String state(MinecraftServer server, WallPins.Pin pin) {
        if (pin.vessel().isEmpty()) {
            return "in the world: stays";
        }
        ServerLevel level = server.getLevel(pin.place().dimension());
        if (level == null) {
            return "its dimension is not loaded: stays";
        }
        BlockPos pos = pin.place().pos();
        if (Ships.removedPlot(level, pos)) {
            return "its vessel was removed: would drop";
        }
        SubLevel now = Ships.shipAt(level, pos);
        if (now == null) {
            return "its vessel is not loaded: stays";
        }
        return now.getUniqueId().equals(pin.vessel().get()) ? "its vessel is here: stays" : "another vessel has its plot: would drop";
    }
}
