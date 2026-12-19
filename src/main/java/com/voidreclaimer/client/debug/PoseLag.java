package com.voidreclaimer.client.debug;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.client.ClientResets;
import com.voidreclaimer.debug.FrameCost;
import dev.ryanhcode.sable.companion.math.Pose3d;
import dev.ryanhcode.sable.companion.math.Pose3dc;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/**
 * {@code /vrclient poselag <ticks>} (the backlog's n1201f-vrclient-poselag): holds this client's copy of every ship's pose back that
 * many ticks, so what a slow link does to bodies held on a moving deck (the 30 deck) shows on any deck in a test client. The client
 * takes a ship's pose once a tick, where Sable's client sub-level sets its logical pose from its snapshot interpolator
 * ({@code ClientSubLevelPoseLagMixin}); everything on this client then reads the late pose: drawing, held bodies, collision. The server,
 * what crosses the network and the save are untouched. Off (0) by default, at most {@link #CAP}; leaving a world turns it off.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID, value = Dist.CLIENT)
public final class PoseLag {
    /** The most ticks the command takes: two seconds. */
    public static final int CAP = 40;

    private static final PoseLagBuffer<Object, Pose3dc> LAG = new PoseLagBuffer<>(CAP, Pose3d::new);

    static {
        ClientResets.register("ship poses held back (/vrclient poselag)", LAG::ships, () -> LAG.setTicks(0));
    }

    private PoseLag() {}

    /** Called by the mixin with each ship's new logical pose this tick; the pose it takes instead. */
    public static Pose3dc delayed(Object ship, Pose3dc newest) {
        return LAG.delayed(ship, newest);
    }

    @SubscribeEvent
    static void onClientTick(ClientTickEvent.Post event) {
        long started = FrameCost.start();
        // Paused, no ship ticks: dropping them all would jump each to its newest pose on the way out.
        if (LAG.ticks() > 0 && !net.minecraft.client.Minecraft.getInstance().isPaused()) {
            LAG.dropUnseen();
        }
        FrameCost.end(FrameCost.POSE_LAG_TICK, started);
    }

    public static LiteralArgumentBuilder<CommandSourceStack> command() {
        return Commands.literal("poselag").executes(c -> say(c.getSource()))
                .then(Commands.argument("ticks", IntegerArgumentType.integer(0, CAP))
                        .executes(c -> set(c.getSource(), IntegerArgumentType.getInteger(c, "ticks"))));
    }

    private static int set(CommandSourceStack source, int ticks) {
        LAG.setTicks(ticks);
        return say(source);
    }

    private static int say(CommandSourceStack source) {
        int ticks = LAG.ticks();
        String line = ticks == 0 ? "Ship poses: on time (pose lag off)"
                : "Ship poses: held back " + ticks + " ticks on this client only (" + LAG.ships() + " ships). /vrclient poselag 0 turns it off";
        source.sendSuccess(() -> Component.literal(line), false);
        return ticks;
    }
}
