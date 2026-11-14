package com.voidreclaimer.earth;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.ship.motion.ShipKinematics;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import org.joml.Vector3d;

/**
 * Earth's air holds a vessel back only as much as it is thick (the owner's answer of 2026-11-14, i041): a ruined planet's thin air less,
 * a healed one's fully, as the pressure goes ({@link EarthAir}). Sable's drag is one number a dimension, {@code universal_drag} in its
 * {@code dimension_physics} files, and it takes that share of a vessel's speed each second whatever the air or the vessel's mass. So after
 * each physics step, a step of {@code ShipLayer} after dust clouds' drag, a moving vessel over Earth is given back what thin air would
 * not have taken ({@link EarthAtmosphere#dragGiveBack}). Its spin is left as Sable's drag leaves it (not measured). The number is read
 * from the same files Sable reads, so a datapack that changes Earth's drag changes this with it; until they are read, or if the file that
 * wins has none, nothing is given back. A still vessel is left alone, as the wind leaves it, so a landed one sleeps.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class EarthDrag {
    /** The folder under {@code data/<namespace>/} Sable reads each dimension's physics from. */
    static final String FOLDER = "dimension_physics";

    /** Earth's drag a second from those files; 0 until they are read. Written on a reload, read on the server thread. */
    private static volatile double drag;

    private EarthDrag() {}

    /** Earth's full-air drag, the share of a vessel's speed Sable takes each second; 0 until the data is read. */
    public static double drag() {
        return drag;
    }

    /** Earth's drag in its air as it is now: the full-air drag times the air's share of its full pressure. */
    public static double dragNow(ServerLevel level) {
        return drag * EarthAir.share(level);
    }

    /** One physics step of {@code seconds} for {@code ship}: over Earth, a moving vessel gets back what thin air would not have taken. */
    public static void giveBack(ServerLevel level, ServerSubLevel ship, RigidBodyHandle handle, double seconds) {
        double full = drag;
        if (full <= 0.0 || !level.dimension().equals(RuinedEarth.DIMENSION)) {
            return;
        }
        double keep = EarthAtmosphere.dragGiveBack(full, EarthAir.share(level), seconds);
        if (keep == 1.0) {
            return;
        }
        Vector3d linear = handle.getLinearVelocity(new Vector3d());
        if (linear.lengthSquared() < ShipKinematics.HELD_SPEED * ShipKinematics.HELD_SPEED) {
            return;
        }
        handle.addLinearAndAngularVelocity(linear.mul(keep - 1.0), new Vector3d());
    }

    /**
     * The drag a second {@code files} give {@code dimension}: the file naming it with the highest {@code priority} decides, and between
     * files of the same priority the lower drag, so that no more is ever given back than Sable could have taken. A winning file with no
     * {@code universal_drag}, or one that is not a number of 0 or more, gives 0: nothing given back. Pure.
     */
    static double pick(Iterable<JsonElement> files, ResourceLocation dimension) {
        double bestPriority = Double.NEGATIVE_INFINITY;
        double best = 0.0;
        boolean found = false;
        for (JsonElement file : files) {
            if (!(file instanceof JsonObject json) || !dimension.equals(id(json.get("dimension")))) {
                continue;
            }
            double priority = number(json.get("priority"), 0.0);
            double value = number(json.get("universal_drag"), 0.0);
            if (!(value >= 0.0) || Double.isInfinite(value)) {
                value = 0.0;
            }
            if (!found || priority > bestPriority) {
                bestPriority = priority;
                best = value;
                found = true;
            } else if (priority == bestPriority) {
                best = Math.min(best, value);
            }
        }
        return best;
    }

    private static ResourceLocation id(JsonElement element) {
        return element instanceof JsonPrimitive primitive && primitive.isString() ? ResourceLocation.tryParse(primitive.getAsString()) : null;
    }

    private static double number(JsonElement element, double otherwise) {
        return element instanceof JsonPrimitive primitive && primitive.isNumber() ? primitive.getAsDouble() : otherwise;
    }

    @SubscribeEvent
    static void onAddReloadListeners(AddReloadListenerEvent event) {
        event.addListener(new Reader());
    }

    /** Reads Earth's drag from the {@code dimension_physics} files on every data load. */
    private static final class Reader extends SimpleJsonResourceReloadListener {
        Reader() {
            super(new Gson(), FOLDER);
        }

        @Override
        protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager manager, ProfilerFiller profiler) {
            drag = pick(files.values(), RuinedEarth.DIMENSION.location());
        }
    }
}
