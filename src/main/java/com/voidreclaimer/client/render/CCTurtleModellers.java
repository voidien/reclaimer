package com.voidreclaimer.client.render;

import com.voidreclaimer.compat.cc.DustCollectorTurtleUpgrade;
import com.voidreclaimer.compat.cc.FuelledToolUpgrade;
import com.voidreclaimer.compat.cc.ProspectorTurtleUpgrade;
import com.voidreclaimer.compat.cc.SalvageTurtleUpgrade;
import dan200.computercraft.api.client.turtle.RegisterTurtleModellersEvent;
import dan200.computercraft.api.client.turtle.TurtleUpgradeModeller;
import net.neoforged.bus.api.IEventBus;

/**
 * How CC: Tweaked draws our turtle upgrade types on a turtle's side. CC draws a type with no modeller as nothing, so each of ours gets one here:
 * a fuelled tool is drawn as CC draws its own tools, the item held flat, and so is the Ore Prospector. Only reached from {@code VoidReclaimerClient} when CC is loaded, so no CC
 * class is named without it.
 */
public final class CCTurtleModellers {
    private CCTurtleModellers() {}

    public static void register(IEventBus modBus) {
        modBus.addListener(CCTurtleModellers::onRegister);
    }

    private static void onRegister(RegisterTurtleModellersEvent event) {
        event.register(FuelledToolUpgrade.TYPE, TurtleUpgradeModeller.flatItem());
        event.register(ProspectorTurtleUpgrade.TYPE, TurtleUpgradeModeller.flatItem());
        event.register(SalvageTurtleUpgrade.TYPE, TurtleUpgradeModeller.flatItem());
        event.register(DustCollectorTurtleUpgrade.TYPE, TurtleUpgradeModeller.flatItem());
    }
}
