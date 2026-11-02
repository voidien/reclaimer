package com.voidreclaimer.earth;

import com.voidreclaimer.VoidReclaimer;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.LevelEvent;

/** There are no enemies in this game. Healed ground is vanilla plains, and plains has monsters on its list: on Earth none are called on. */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class EarthPeace {
    private EarthPeace() {}

    @SubscribeEvent
    static void onPotentialSpawns(LevelEvent.PotentialSpawns event) {
        if (event.getMobCategory() == MobCategory.MONSTER && event.getLevel() instanceof Level level && RuinedEarth.is(level)) {
            event.setCanceled(true);
        }
    }
}
