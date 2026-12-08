package com.voidreclaimer.client.debug;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.client.ClientResets;
import com.voidreclaimer.client.input.ModKeyMappings;
import com.voidreclaimer.debug.FrameCost;
import com.voidreclaimer.registry.ModAttachments;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/**
 * {@code /vrclient inputs [seconds]}: the control input of the last seconds ({@link ControlHistory}), in chat and the log ({@code [inputs]}).
 * Each client tick with a world open and the game not paused, it keeps the movement and flight keys held, the flight input the body was
 * given and the view's yaw, pitch and roll. Read only and client only: it sends nothing and changes nothing. Emptied on leaving a world.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID, value = Dist.CLIENT)
public final class ControlHistoryClient {
    /** How many seconds are kept. */
    public static final int SECONDS = 10;
    private static final ControlHistory HISTORY = new ControlHistory(SECONDS * 20);

    static {
        ClientResets.register("control input history", HISTORY::size, HISTORY::clear);
    }

    private ControlHistoryClient() {}

    @SubscribeEvent
    static void onClientTick(ClientTickEvent.Post event) {
        long started = FrameCost.start();
        record();
        FrameCost.end(FrameCost.CONTROL_HISTORY_TICK, started);
    }

    private static void record() {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null || mc.isPaused()) {
            return;
        }
        Options o = mc.options;
        int keys = bit(o.keyUp.isDown(), ControlHistory.FORWARD) | bit(o.keyDown.isDown(), ControlHistory.BACK)
                | bit(o.keyLeft.isDown(), ControlHistory.LEFT) | bit(o.keyRight.isDown(), ControlHistory.RIGHT)
                | bit(o.keyJump.isDown(), ControlHistory.JUMP) | bit(o.keyShift.isDown(), ControlHistory.SNEAK)
                | bit(o.keySprint.isDown(), ControlHistory.SPRINT) | bit(ModKeyMappings.FLY_ROLL_LEFT.isDown(), ControlHistory.ROLL_LEFT)
                | bit(ModKeyMappings.FLY_ROLL_RIGHT.isDown(), ControlHistory.ROLL_RIGHT)
                | bit(ModKeyMappings.FLY_FREE_LOOK.isDown(), ControlHistory.FREE_LOOK) | bit(mc.screen != null, ControlHistory.SCREEN);
        HISTORY.record(mc.level.getGameTime(), keys, player.getData(ModAttachments.FLIGHT_INPUT).bits(), player.getYRot(), player.getXRot(),
                player.getData(ModAttachments.FLIGHT_ROLL));
    }

    private static int bit(boolean on, int bit) {
        return on ? bit : 0;
    }

    public static LiteralArgumentBuilder<CommandSourceStack> command() {
        return Commands.literal("inputs").executes(c -> dump(c, SECONDS))
                .then(Commands.argument("seconds", IntegerArgumentType.integer(1, SECONDS)).executes(c -> dump(c, IntegerArgumentType.getInteger(c, "seconds"))));
    }

    private static int dump(CommandContext<CommandSourceStack> c, int seconds) {
        List<String> lines = HISTORY.lines(seconds * 20);
        for (String line : lines) {
            c.getSource().sendSuccess(() -> Component.literal(line), false);
            VoidReclaimer.LOGGER.info("[inputs] {}", line);
        }
        return HISTORY.size();
    }
}
