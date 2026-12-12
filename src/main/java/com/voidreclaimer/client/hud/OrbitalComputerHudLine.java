package com.voidreclaimer.client.hud;

import com.voidreclaimer.client.screen.Kit;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;

/**
 * The Orbital Computer's panel in the warning band over the body's cluster (docs/design/plans.md, "The Orbital Computer", PR (3)), right over
 * the black hole row ({@link BlackHoleHudLine}): a cyan title, then the readout's rows ({@link OrbitalComputerLines}) and, red, its
 * warning. Shown while {@link ClientOrbit} reads an orbit: the upgrade works in the body, flying in a black hole's reach or a big
 * rock's natural gravity.
 */
public final class OrbitalComputerHudLine {
    private static final int COLOR_TITLE = Kit.CYAN & 0xFFFFFF;
    private static final int COLOR_ROW = Kit.TEXT & 0xFFFFFF;
    private static final int COLOR_WARNING = Kit.CRITICAL & 0xFFFFFF;

    private OrbitalComputerHudLine() {}

    /** Adds the panel's rows to the band, lowest first as the band takes them. */
    static void pieces(Player player, int room, List<HudPiece> out) {
        ClientOrbit.Reading reading = ClientOrbit.get(player);
        if (reading == null) {
            return;
        }
        List<Component> warning = OrbitalComputerLines.warning(reading.readout(), reading.aroundRock());
        if (!warning.isEmpty()) {
            out.add(HudPiece.fitted(room, COLOR_WARNING, false, warning.toArray(Component[]::new)));
        }
        // A body's top here, raised in a big rock's field (Handling.of); a vessel's top is not modelled, so it gets none.
        double top = reading.ship() ? Double.NaN : com.voidreclaimer.flight.Handling.of(player).maxSpeed() * com.voidreclaimer.api.body.FlightStats.TICKS_PER_SECOND;
        List<List<Component>> rows = OrbitalComputerLines.rows(reading.readout(), reading.burnTime(), reading.fallsIn(), reading.aroundRock(), top);
        for (int i = rows.size() - 1; i >= 0; i--) {
            out.add(HudPiece.fitted(room, COLOR_ROW, false, rows.get(i).toArray(Component[]::new)));
        }
        out.add(HudPiece.fitted(room, COLOR_TITLE, false, OrbitalComputerLines.title(reading.ship()).toArray(Component[]::new)));
    }
}
