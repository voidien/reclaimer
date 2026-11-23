package com.voidreclaimer.debug;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.voidreclaimer.body.Bodies;
import java.util.Locale;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

/**
 * A body's step and walking pace as numbers ({@code /void_reclaimer debug walk}, idea n1120z-debug-walk): a size class may give its body
 * a step and a pace of its own ({@link Bodies}, "walking"), and the client takes the pace back out of the view's widening
 * ({@code client/camera/PaceFov}), so a wrong step, pace or view width shows here and in the client's debug facts as a number, not by eye.
 * Reads only.
 */
public final class WalkReadout {
    private WalkReadout() {}

    public static LiteralArgumentBuilder<CommandSourceStack> node() {
        return Commands.literal("walk")
                .executes(ctx -> show(ctx.getSource(), ctx.getSource().getPlayerOrException()))
                .then(Commands.argument("player", EntityArgument.player())
                        .executes(ctx -> show(ctx.getSource(), EntityArgument.getPlayer(ctx, "player"))));
    }

    private static int show(CommandSourceStack source, LivingEntity body) {
        String line = line(body);
        source.sendSuccess(() -> Component.literal(line), false);
        return 1;
    }

    /** The server's line for this body: its size class, its step against a player's, its pace and the walking speed with and without it. */
    public static String line(LivingEntity body) {
        AttributeInstance step = body.getAttribute(Attributes.STEP_HEIGHT);
        AttributeInstance speed = body.getAttribute(Attributes.MOVEMENT_SPEED);
        AttributeModifier pace = speed == null ? null : speed.getModifier(Bodies.PACE);
        return line(Bodies.stats(body).size().location().toString(), step == null ? 0.0 : step.getValue(), step == null ? 0.0 : step.getBaseValue(),
                pace == null ? 1.0 : 1.0 + pace.amount(), speed == null ? 0.0 : speed.getValue());
    }

    /** {@link #line(LivingEntity)} from its numbers: {@code step} and {@code ownStep} in blocks, {@code pace} in times, {@code speed} the attribute's value. */
    public static String line(String size, double step, double ownStep, double pace, double speed) {
        return String.format(Locale.ROOT, "Walk: %s, step %.2f blocks (%.2f without its size class), pace x%.2f, walking speed %.4f (%.4f without the pace)",
                size, step, ownStep, pace, speed, pace > 0.0 ? speed / pace : speed);
    }

    /**
     * The client's line for the view's widening as the pace's listener last saw it: {@code before} is the modifier with the pace still in
     * it, {@code after} with its share taken off, {@code pace} the pace in times (1 or less when the body has none) and {@code scale} the
     * FOV Effects setting, 0 to 1.
     */
    public static String viewLine(float before, float after, float pace, double scale) {
        if (pace <= 0f || pace == 1f) {
            return "Client: view width: no pace to take off";
        }
        return String.format(Locale.ROOT, "Client: view width x%.3f (x%.3f before the pace x%.2f came off; FOV Effects %.0f%%)", after, before, pace, scale * 100.0);
    }
}
