package com.voidreclaimer.client.debug;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.body.FlightStats;
import com.voidreclaimer.client.ClientResets;
import com.voidreclaimer.debug.FrameCost;
import com.voidreclaimer.energy.Energy;
import com.voidreclaimer.energy.EnergyData;
import com.voidreclaimer.flight.FlightInput;
import com.voidreclaimer.flight.FlightPhysics;
import com.voidreclaimer.flight.Handling;
import com.voidreclaimer.flight.ThrusterFlight;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.space.hold.Hold;
import com.voidreclaimer.space.hold.Holds;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/**
 * The hold-lift readout ({@code /vrclient holdlift}, row n1220c-idea-hold-lift-readout; debug only, read only): a panel at the right of
 * the HUD, its numbers gathered once a second from what this client has (the hold it was told of, the body's handling, the field's pull,
 * the synced energy, the keys), worded by {@link HoldLift}. It sends nothing to the server and changes nothing. Off until asked; it stays
 * on across worlds until {@code /vrclient holdlift off}.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID, value = Dist.CLIENT)
public final class HoldLiftOverlay {
    public static final ResourceLocation ID = VoidReclaimer.id("hold_lift_overlay");
    private static final int TEXT = 0xFFE0E0E0;
    private static final int VERDICT = 0xFFFFD060;
    private static final int BACK = 0x90000000;
    /** Space's thrust alone, as the flight controller sends it. */
    private static final FlightInput SPACE = FlightInput.of(false, false, false, false, true, false);

    private static boolean on;
    private static List<String> lines = List.of();
    /** Where the body was and its energy at the start of this second, and the ticks since. */
    @Nullable
    private static Vec3 from;
    private static float energyFrom;
    private static int ticks;
    /** The last way out seen, so a body that flew out of the pull still says how fast it went on along it. */
    @Nullable
    private static Vec3 lastOut;

    static {
        ClientResets.register("hold-lift readout", () -> from == null ? 0 : 1, HoldLiftOverlay::clear);
    }

    private HoldLiftOverlay() {}

    /** {@code /vrclient holdlift [on|off]}: with no word, turns it the other way. */
    public static LiteralArgumentBuilder<CommandSourceStack> command() {
        return Commands.literal("holdlift").executes(c -> set(c.getSource(), !on))
                .then(Commands.literal("on").executes(c -> set(c.getSource(), true)))
                .then(Commands.literal("off").executes(c -> set(c.getSource(), false)));
    }

    private static int set(CommandSourceStack source, boolean value) {
        on = value;
        clear();
        source.sendSuccess(() -> Component.literal("Hold-lift readout " + (value ? "on" : "off")), false);
        return 1;
    }

    private static void clear() {
        from = null;
        lastOut = null;
        ticks = 0;
        lines = List.of();
    }

    @SubscribeEvent
    static void onClientTick(ClientTickEvent.Post event) {
        long started = FrameCost.start();
        Minecraft mc = Minecraft.getInstance();
        if (on && mc.player != null && !mc.isPaused()) {
            tick(mc, mc.player);
        }
        FrameCost.end(FrameCost.HOLD_LIFT_TICK, started);
    }

    private static void tick(Minecraft mc, LocalPlayer player) {
        EnergyData energy = player.getData(ModAttachments.ENERGY);
        Vec3 now = out(player);
        if (now != null) {
            lastOut = now;
        }
        if (from == null) {
            from = player.position();
            energyFrom = energy.energy();
            ticks = 0;
            lines = HoldLift.lines(reading(mc, player, energy, Double.NaN, Double.NaN));
            return;
        }
        ticks++;
        if (ticks < (int) HoldLift.TICKS) {
            return;
        }
        Vec3 out = lastOut;
        double speedOut = out == null ? Double.NaN : player.position().subtract(from).dot(out) * HoldLift.TICKS / ticks;
        lines = HoldLift.lines(reading(mc, player, energy, speedOut, HoldLift.perSecond(energyFrom, energy.energy(), ticks)));
        from = player.position();
        energyFrom = energy.energy();
        ticks = 0;
    }

    /** The way out, a unit vector in the world: against the pull a flyer feels here, else the hold's exact up; null with neither. */
    @Nullable
    private static Vec3 out(LocalPlayer player) {
        if (ThrusterFlight.weight(player) > 0.0) {
            return ThrusterFlight.down(player).scale(-1.0);
        }
        Hold hold = Holds.of(player);
        var pose = hold == null ? null : Holds.pose(player.level(), hold.ship);
        if (pose == null) {
            return null;
        }
        org.joml.Vector3d up = pose.orientation().transform(new org.joml.Vector3d(hold.exactUp.x, hold.exactUp.y, hold.exactUp.z));
        return new Vec3(up.x, up.y, up.z).normalize();
    }

    private static HoldLift.Reading reading(Minecraft mc, LocalPlayer player, EnergyData energy, double speedOut, double energyPerSecond) {
        Hold hold = Holds.of(player);
        FlightStats stats = Handling.of(player);
        double weight = ThrusterFlight.weight(player);
        Vec3 out = out(player);
        Vec3 thrust = ThrusterFlight.thrust(player, SPACE);
        boolean powered = Energy.canPowerSystems(player);
        boolean dampener = player.getData(ModAttachments.FLIGHT_SETTINGS).dampener();
        double net = out == null ? 0.0
                : HoldLift.netOut(thrust, powered, dampener, stats, weight, ThrusterFlight.down(player), FlightPhysics.sideShare(SPACE), out);
        Options keys = mc.options;
        String frame = hold == null ? null : Holds.isWorld(hold.ship) ? "the rock" : "a vessel";
        return new HoldLift.Reading(frame, hold == null ? Double.NaN : hold.pull, weight, stats.acceleration(), stats.sideAcceleration(),
                out == null ? Double.NaN : HoldLift.along(thrust, out), net, speedOut, energy.energy(), energy.capacity(), energyPerSecond,
                energy.lowPower(), ThrusterFlight.switchedOff(player), player.getData(ModAttachments.FLIGHT_INPUT).engaged(),
                ThrusterFlight.isActive(player), dampener, keys.keyJump.isDown(),
                HoldLift.keys(keys.keyJump.isDown(), keys.keyUp.isDown(), keys.keyLeft.isDown(), keys.keyDown.isDown(), keys.keyRight.isDown(),
                        keys.keyShift.isDown(), keys.keySprint.isDown()));
    }

    public static void render(GuiGraphics graphics, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        List<String> shown = lines;
        if (!on || mc.player == null || mc.options.hideGui || shown.isEmpty()) {
            return;
        }
        Font font = mc.font;
        int width = 0;
        for (String line : shown) {
            width = Math.max(width, font.width(line));
        }
        int height = shown.size() * 10 + 6;
        // The top left, clear of the HUD's top line and the hint card in the middle.
        int x = 6;
        int y = 6;
        graphics.fill(x - 3, y - 3, x + width + 3, y + height - 3, BACK);
        for (int i = 0; i < shown.size(); i++) {
            graphics.drawString(font, shown.get(i), x, y + i * 10, i == shown.size() - 1 ? VERDICT : TEXT);
        }
    }
}
