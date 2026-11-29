package com.voidreclaimer.space;

import net.minecraft.world.phys.Vec3;

/**
 * The catch-up path's oracle: the game's own pull ({@link OrbitMath#pull}, nothing past the reach) stepped by velocity Verlet at a
 * thousandth of a second, finding the edge, the reach and a height limit for itself as the steps cross them. Slow and plain, for tests.
 */
final class StepOracle {
    private StepOracle() {}

    record End(OrbitPath.Fate fate, double time, Vec3 at) {}

    static End run(OrbitPath.Hole hole, OrbitMath.Flight start, double seconds, double maxY) {
        double dt = 1e-3;
        Vec3 x = start.at();
        Vec3 v = start.velocity();
        Vec3 a = OrbitMath.pull(hole.centre(), x, hole.gm(), hole.reach(), 1.0);
        boolean left = x.distanceTo(hole.centre()) > hole.reach();
        double t = 0;
        while (t < seconds) {
            double step = Math.min(dt, seconds - t);
            Vec3 next = x.add(v.scale(step)).add(a.scale(step * step / 2));
            double before = x.distanceTo(hole.centre());
            double after = next.distanceTo(hole.centre());
            if (after <= hole.edge()) {
                double share = (before - hole.edge()) / (before - after);
                return new End(OrbitPath.Fate.LOST, t + share * step, x.add(next.subtract(x).scale(share)));
            }
            if (next.y > maxY) {
                double share = (maxY - x.y) / (next.y - x.y);
                return new End(OrbitPath.Fate.CLIPPED, t + share * step, x.add(next.subtract(x).scale(share)));
            }
            if (!left && after > hole.reach()) {
                left = true;
            }
            Vec3 an = OrbitMath.pull(hole.centre(), next, hole.gm(), hole.reach(), 1.0);
            v = v.add(a.add(an).scale(step / 2));
            a = an;
            x = next;
            t += step;
        }
        return new End(left ? OrbitPath.Fate.LEFT : OrbitPath.Fate.ON, seconds, x);
    }
}
