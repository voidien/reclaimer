package com.voidreclaimer.flight;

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
            if (module != null && module.lander().isPresent() && Wear.efficiency(Wear.condition(body.section(entry.getKey().socket()))) > 0f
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

    /** {@code velocity} with the fall held to what the ground under the body allows. Only where there is weight: in zero-G nothing is falling. */
    public static Vec3 brake(Player player, Vec3 velocity, double top, double weight) {
        if (weight <= 0.0 || velocity.y >= 0.0) {
            return velocity;
        }
        ModuleStats.Lander lander = of(player);
        if (lander == null) {
            return velocity;
        }
        double limit = fastestFall(heightAboveGround(player, lander.brakeHeight()), lander, top);
        return -velocity.y > limit ? new Vec3(velocity.x, -limit, velocity.z) : velocity;
    }

    /** Clear air under the body's middle, up to {@code reach}. A ship's deck and water count as ground. */
    private static double heightAboveGround(Player player, double reach) {
        AABB box = player.getBoundingBox();
        Vec3 from = new Vec3(box.getCenter().x, box.minY, box.getCenter().z);
        BlockHitResult hit = player.level().clip(new ClipContext(from, from.subtract(0.0, reach, 0.0), ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, player));
        return hit.getType() == HitResult.Type.MISS ? reach : from.y - hit.getLocation().y;
    }
}
