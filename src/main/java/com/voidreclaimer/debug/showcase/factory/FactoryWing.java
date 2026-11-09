package com.voidreclaimer.debug.showcase.factory;

import com.voidreclaimer.debug.showcase.Exhibit;
import java.util.List;

/** The showcase's exhibits of the factory, listed in docs/showcase/factory.md. Its own list, so its builders touch no other file. */
public final class FactoryWing {
    private static final List<Exhibit> EXHIBITS = List.of(
            Machines.electrolyzer(),
            Machines.spinner(),
            new CloudSiphonExhibit(),
            Machines.heater(),
            Machines.quantumReceiver(),
            new FabricatorExhibit(),
            new RailgunExhibit(),
            new HoloExhibit(),
            Machines.press(),
            Machines.fan(),
            Machines.mixer(),
            Machines.heatedMixer(),
            Machines.compactor(),
            Machines.millstone(),
            Machines.crusher(),
            Machines.deployer(),
            new AssemblyExhibit(),
            new SolarExhibit(),
            new SteamTurbineExhibit());

    private FactoryWing() {}

    public static List<Exhibit> exhibits() {
        return EXHIBITS;
    }
}
