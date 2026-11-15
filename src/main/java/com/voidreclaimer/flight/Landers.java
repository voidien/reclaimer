package com.voidreclaimer.flight;

import com.voidreclaimer.api.body.FlightStats;
import com.voidreclaimer.api.body.ModuleStats;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.body.BodyData;
import com.voidreclaimer.body.Parts;
import com.voidreclaimer.body.Wear;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * A Landing Module's work: always on, and it needs no power. It stops vanilla's fall damage, and as a body nears the ground it holds the fall
 * down, so the ground is met slower than a crash. Flight runs on the client, so the brake does too; only a slower body comes of it.
 */
public final class Landers {
    private Landers() {}

    /** The body's Landing Module, if a section that still works holds one; the one that brakes highest counts. */
    @Nullable
    public static ModuleStats.Lander of(Player player) {
        BodyData body = Bodies.data(player);
        ModuleStats.Lander best = null;
        for (Map.Entry<BodyData.Mount, ItemStack> entry : body.modules().entrySet()) {
            ModuleStats module = Parts.module(entry.getValue());
            if (module != null && module.lander().isPresent() && Wear.effect(body, entry.getKey()) > 0f
                    && (best == null || module.lander().get().brakeHeight() > best.brakeHeight())) {
                best = module.lander().get();
            }
        }
        return best;
    }

    /** The fastest a body may fall {@code height} blocks up, in blocks a tick: {@code top} at the brake height and up, easing to the touchdown speed at the ground. */
    public static double fastestFall(double height, ModuleStats.Lander lander, double top) {
        double touchdown = lander.touchdownSpeed() / FlightStats.TICKS_PER_SECOND;
        return touchdown + Math.max(0.0, top - touchdown) * Mth.clamp(height / lander.brakeHeight(), 0.0, 1.0);
    }

    /**
     * {@code velocity} with the fall held to what the ground under the body allows. Only where there is weight: in zero-G nothing is
     * falling. The fall is along the weight's own down ({@link ThrusterFlight#down}), so in a Gravity Generator's field pulling toward a
     * wall the brake holds the fall toward that wall (held bodies, plan step 2.9).
     */
    public static Vec3 brake(Player player, Vec3 velocity, double top, double weight) {
        Vec3 down = ThrusterFlight.down(player);
        if (weight <= 0.0 || velocity.dot(down) <= 0.0) {
            return velocity;
        }
        ModuleStats.Lander lander = of(player);
        if (lander == null) {
            return velocity;
        }
        return holdFall(velocity, down, fastestFall(heightAboveGround(player, down, lander.brakeHeight()), lander, top));
    }

    /** {@code velocity} with its share along {@code down}, a unit vector, no faster than {@code limit}; the rest of it is left alone. */
    public static Vec3 holdFall(Vec3 velocity, Vec3 down, double limit) {
        double falling = velocity.dot(down);
        return falling > limit ? velocity.subtract(down.scale(falling - limit)) : velocity;
    }

    /** How far {@code box}'s face toward {@code down}, a unit vector, is from its middle: half its height straight down. */
    public static double reachToward(AABB box, Vec3 down) {
        return (Math.abs(down.x) * box.getXsize() + Math.abs(down.y) * box.getYsize() + Math.abs(down.z) * box.getZsize()) / 2.0;
    }

    /** Clear air from the body's face toward {@code down}, along it from under its middle, up to {@code reach}. A ship's deck and water count as ground. */
    private static double heightAboveGround(Player player, Vec3 down, double reach) {
        AABB box = player.getBoundingBox();
        Vec3 from = box.getCenter().add(down.scale(reachToward(box, down)));
        BlockHitResult hit = player.level().clip(new ClipContext(from, from.add(down.scale(reach)), ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, player));
        return hit.getType() == HitResult.Type.MISS ? reach : from.distanceTo(hit.getLocation());
    }
}
