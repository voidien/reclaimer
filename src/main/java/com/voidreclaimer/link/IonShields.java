package com.voidreclaimer.link;

import com.voidreclaimer.api.body.ModuleStats;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.body.BodyData;
import com.voidreclaimer.body.Parts;
import com.voidreclaimer.body.Wear;
import java.util.Map;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** Ion Shielding on a body: what it keeps off the link to that body in an ion storm. */
public final class IonShields {
    private IonShields() {}

    /** How much of a storm's signal loss {@code player}'s body stops, 0 to 1: the best module on a section that still works. */
    public static double of(Player player) {
        BodyData body = Bodies.data(player);
        double best = 0.0;
        for (Map.Entry<BodyData.Mount, ItemStack> entry : body.modules().entrySet()) {
            ModuleStats module = Parts.module(entry.getValue());
            if (module != null && module.ionShield().isPresent() && Wear.efficiency(Wear.condition(body.section(entry.getKey().socket()))) > 0f) {
                best = Math.max(best, module.ionShield().get().share());
            }
        }
        return best;
    }
}
