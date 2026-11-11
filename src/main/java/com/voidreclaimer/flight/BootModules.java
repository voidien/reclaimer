package com.voidreclaimer.flight;

import com.voidreclaimer.api.body.ModuleStats;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.body.BodyData;
import com.voidreclaimer.body.Wear;
import com.voidreclaimer.body.Parts;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * A Mag Boots module's work (held bodies plan step 4.2): a body without legs that carries one on a section that still works has
 * boots as a body with legs has ({@link ThrusterFlight#hasBoots}), and with its thrusters switched off they hold it to magnetic blocks as a
 * Mech's do ({@code space.hold.Holds.bootsPull}). The module itself has no state: the switch is the body's ({@link FlightSettings}).
 */
public final class BootModules {
    private BootModules() {}

    /** The body's Mag Boots module, if a section that still works holds one; the one that costs least counts. */
    @Nullable
    public static ModuleStats.MagBoots of(Player player) {
        BodyData body = Bodies.data(player);
        ModuleStats.MagBoots best = null;
        for (Map.Entry<BodyData.Mount, ItemStack> entry : body.modules().entrySet()) {
            ModuleStats module = Parts.module(entry.getValue());
            if (module != null && module.magBoots().isPresent() && Wear.efficiency(Wear.condition(body.section(entry.getKey().socket()))) > 0f
                    && (best == null || module.magBoots().get().energyFactor() < best.energyFactor())) {
                best = module.magBoots().get();
            }
        }
        return best;
    }

    /** What holding boots cost this body, as a share of {@code gravity.bootsEnergyCost}: 1 for legs, a module's own factor otherwise. */
    public static float costFactor(Player player) {
        if (ThrusterFlight.walks(player)) {
            return 1f;
        }
        ModuleStats.MagBoots boots = of(player);
        return boots == null ? 1f : boots.energyFactor();
    }
}
