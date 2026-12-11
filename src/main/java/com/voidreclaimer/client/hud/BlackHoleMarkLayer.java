package com.voidreclaimer.client.hud;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.client.ClientResets;
import com.voidreclaimer.client.input.ModKeyMappings;
import com.voidreclaimer.debug.FrameCost;
import com.voidreclaimer.network.KnownBlackHolesPayload;
import com.voidreclaimer.space.ModDimensions;
import java.util.List;
import java.util.function.ToIntFunction;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/**
 * The black holes found in deep space, shown there only (black holes Phase 3, {@link KnownBlackHolesPayload}): a disc in a ring on or at the edge of the
 * screen for each, the nearest few labelled with how far off they are. Found black holes are known for good, so nothing blinds these
 * marks, not even an ion storm; {@link ModKeyMappings#TOGGLE_BLACK_HOLE_MARKS} hides and shows them. Drawn by {@link MarkLayer}.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID, value = Dist.CLIENT)
public final class BlackHoleMarkLayer implements MarkSource {
    /** The marks' lilac, shared by the Signal Map and the Probe Launcher's chart. */
    public static final int COLOUR = 0xFFCE93D8;
    static final int LABELLED = 3;

    private static volatile KnownBlackHolesPayload known = KnownBlackHolesPayload.NONE;
    /** Hidden by the key; stays as it is until the key is pressed again or the game closes. */
    private static boolean hidden;
    private static final MarkLayer LAYER = new MarkLayer(new BlackHoleMarkLayer());

    static {
        ClientResets.register("black hole marks", () -> known.holes().size(), () -> known = KnownBlackHolesPayload.NONE);
    }

    private BlackHoleMarkLayer() {}

    /** Installed as {@link KnownBlackHolesPayload#clientHandler}. */
    public static void onKnown(KnownBlackHolesPayload payload) {
        known = payload;
    }

    /** What the server last said: deep space's found black holes, and whether this player is there. */
    public static KnownBlackHolesPayload known() {
        return known;
    }

    /** Whether the key has hidden the marks. */
    public static boolean hidden() {
        return hidden;
    }

    public static void render(GuiGraphics graphics, DeltaTracker deltaTracker) {
        LAYER.render(graphics, deltaTracker);
    }

    /**
     * Not hidden by the key, with black holes found and the player in deep space: by the server's word and the client's own level too, since
     * that word comes once a second, so through a portal it lags by up to that.
     */
    @Override
    public boolean shown(Minecraft mc, Player player) {
        return shown(hidden, known, mc.level.dimension().equals(ModDimensions.DEEP_SPACE));
    }

    /** Whether marks show: not {@code hidden}, with black holes {@code told} of, and the player there and in deep space by its own level. */
    static boolean shown(boolean hidden, KnownBlackHolesPayload told, boolean deepSpace) {
        return !hidden && told.here() && !told.holes().isEmpty() && deepSpace;
    }

    @Override
    public List<Mark> marks(Minecraft mc, Player player, Vec3 eyes, Font font) {
        return marksOf(known.holes(), eyes, font::width);
    }

    /** {@code holes} as black-hole marks in {@link #COLOUR}, nearest first, the nearest {@link #LABELLED} labelled with how far off they are. */
    static List<Mark> marksOf(List<KnownBlackHolesPayload.Known> holes, Vec3 eyes, ToIntFunction<Component> width) {
        return MarkLayer.nearestFirst(holes, eyes, LABELLED, KnownBlackHolesPayload.Known::centre, MarkerShape.BLACK_HOLE,
                hole -> COLOUR, (hole, distance) -> Component.translatable("hud.void_reclaimer.black_hole_mark", distance), width);
    }

    @SubscribeEvent
    static void onClientTick(ClientTickEvent.Post event) {
        long started = FrameCost.start();
        clientTick(event);
        FrameCost.end(FrameCost.BLACK_HOLE_MARK_TICK, started);
    }

    private static void clientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        while (ModKeyMappings.TOGGLE_BLACK_HOLE_MARKS.consumeClick()) {
            if (mc.player != null && mc.screen == null) {
                hidden = !hidden;
                mc.player.displayClientMessage(Component.translatable(hidden ? "message.void_reclaimer.black_hole_marks_hidden" : "message.void_reclaimer.black_hole_marks_shown"), true);
            }
        }
    }
}
