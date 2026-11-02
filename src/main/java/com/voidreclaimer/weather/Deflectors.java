package com.voidreclaimer.weather;

import com.voidreclaimer.api.body.ModuleStats;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.body.BodyData;
import com.voidreclaimer.body.Parts;
import com.voidreclaimer.body.Wear;
import com.voidreclaimer.energy.Energy;
import com.voidreclaimer.registry.ModAttachments;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** A Deflector's work: a rock that reaches a body costs energy instead of health, for as long as there is energy to pay. */
public final class Deflectors {
    private Deflectors() {}

    /** The cheapest Deflector on a section that still works, if the body has one. */
    @Nullable
    public static ModuleStats.Deflector of(Player player) {
        BodyData body = Bodies.data(player);
        ModuleStats.Deflector best = null;
        for (Map.Entry<BodyData.Mount, ItemStack> entry : body.modules().entrySet()) {
            ModuleStats module = Parts.module(entry.getValue());
            if (module != null && module.deflector().isPresent() && Wear.efficiency(Wear.condition(body.section(entry.getKey().socket()))) > 0f
                    && (best == null || module.deflector().get().energyPerRock() < best.energyPerRock())) {
                best = module.deflector().get();
            }
        }
        return best;
    }

    /** Whether {@code player}'s Deflector stops a rock, which it pays for here. */
    public static boolean stops(ServerPlayer player) {
        ModuleStats.Deflector deflector = of(player);
        if (deflector == null || !Energy.canPowerSystems(player) || player.getData(ModAttachments.ENERGY).energy() < deflector.energyPerRock()) {
            return false;
        }
        Energy.consume(player, deflector.energyPerRock());
        return true;
    }
}
