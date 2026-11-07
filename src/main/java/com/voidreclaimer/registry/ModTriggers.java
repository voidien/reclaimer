package com.voidreclaimer.registry;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.replicator.MilestoneTrigger;
import java.util.function.Supplier;
import net.minecraft.advancements.CriterionTrigger;
import net.minecraft.core.registries.Registries;
import net.neoforged.neoforge.registries.DeferredRegister;

/** The mod's advancement criterion triggers (docs/design/extension-points.md). */
public final class ModTriggers {
    public static final DeferredRegister<CriterionTrigger<?>> TRIGGERS = DeferredRegister.create(Registries.TRIGGER_TYPE, VoidReclaimer.MOD_ID);

    /** {@code void_reclaimer:milestone}: a player reached a milestone, the one named by {@code milestone} or any. */
    public static final Supplier<MilestoneTrigger> MILESTONE = TRIGGERS.register("milestone", MilestoneTrigger::new);

    private ModTriggers() {}
}
