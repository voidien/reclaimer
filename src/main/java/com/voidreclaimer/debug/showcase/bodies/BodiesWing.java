package com.voidreclaimer.debug.showcase.bodies;

import com.voidreclaimer.debug.showcase.Exhibit;
import java.util.List;

/** The showcase's exhibits of bodies and remote control, listed in docs/showcase/bodies.md. Its own list, so its builders touch no other file. */
public final class BodiesWing {
    private BodiesWing() {}

    public static List<Exhibit> exhibits() {
        return List.of(ShellExhibit.drone(), ShellExhibit.mech(), ShellExhibit.ship(), ShellExhibit.shuttle(), ShellExhibit.titan(),
                new UplinkExhibit(), new RelayNetworkExhibit(), new WreckExhibit(), new PartsLockerExhibit(), RigExhibit.backupCore(),
                RigExhibit.tether(), new HelperDronesExhibit(), RigExhibit.probeLauncher());
    }
}
