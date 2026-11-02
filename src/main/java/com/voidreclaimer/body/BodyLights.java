package com.voidreclaimer.body;

import com.voidreclaimer.api.body.LightPattern;
import com.voidreclaimer.registry.ModDataComponents;
import java.util.Optional;
import net.minecraft.world.item.ItemStack;

/** Running Lights on a body: looks only, so wear doesn't touch them. */
public final class BodyLights {
    private BodyLights() {}

    /** How {@code body}'s accent lights blink, if a module says. */
    public static Optional<LightPattern> of(BodyData body) {
        for (ItemStack module : body.modules().values()) {
            LightPattern pattern = module.get(ModDataComponents.LIGHT_PATTERN.get());
            if (pattern != null) {
                return Optional.of(pattern);
            }
        }
        return Optional.empty();
    }
}
