package com.voidreclaimer.api;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;

/**
 * Entities another mod is carrying right now, such as a body riding a tube. While one is, Void Reclaimer keeps its hands off: thruster
 * flight and the server's speed and overlap checks stand down, and no vessel's field takes it into a frame (one that is held is let go).
 *
 * <p>Two ways to say an entity is carried, on both sides (the client flies a player itself):
 * <ul>
 *   <li>Set the persistent-data boolean {@link #FLAG} on it ({@code entity.getPersistentData()}), and sync it to the clients that see it.
 *       Nothing to compile against, so a datapack script (KubeJS) can do it too.</li>
 *   <li>Register a test with {@link #register}, once, during mod construction or common setup. It is asked on both sides, often (every
 *       tick for a flying player and for each body a field reaches), so it must be cheap. One that throws counts as no, and is logged once.</li>
 * </ul>
 * Built in: Create: Hypertubes' trip flag (docs/design/ships-and-stations.md, "Hypertubes").
 */
public final class CarriedEntities {
    /** A persistent-data boolean meaning another mod is carrying this entity. */
    public static final String FLAG = "void_reclaimer_carried";

    private static final Map<ResourceLocation, Predicate<Entity>> TESTS = new ConcurrentHashMap<>();
    private static final java.util.Set<ResourceLocation> BROKEN = ConcurrentHashMap.newKeySet();

    private CarriedEntities() {}

    /**
     * Adds a test, under an id of the registering mod's namespace. A second test under the same id replaces the first.
     *
     * @throws NullPointerException if either is null
     */
    public static void register(ResourceLocation id, Predicate<Entity> carried) {
        TESTS.put(java.util.Objects.requireNonNull(id, "id"), java.util.Objects.requireNonNull(carried, "carried"));
    }

    /** Whether another mod is carrying {@code entity}: its {@link #FLAG} is set, or a registered test says so. */
    public static boolean isCarried(Entity entity) {
        return carriedBy(entity) != null;
    }

    /**
     * What says {@code entity} is carried, for debugging: {@code "flag void_reclaimer_carried"}, or the id of the first registered test
     * that says so; null when nothing carries it.
     */
    @javax.annotation.Nullable
    public static String carriedBy(Entity entity) {
        if (entity.getPersistentData().getBoolean(FLAG)) {
            return "flag " + FLAG;
        }
        for (Map.Entry<ResourceLocation, Predicate<Entity>> test : TESTS.entrySet()) {
            try {
                if (test.getValue().test(entity)) {
                    return test.getKey().toString();
                }
            } catch (RuntimeException broken) {
                // A broken test costs only itself: it says no, and is logged once.
                if (BROKEN.add(test.getKey())) {
                    org.slf4j.LoggerFactory.getLogger(CarriedEntities.class).error("Carried-entity test {} threw; it counts as not carried", test.getKey(), broken);
                }
            }
        }
        return null;
    }

    /** The ids of the registered tests, for debugging. */
    public static java.util.Set<ResourceLocation> registered() {
        return java.util.Set.copyOf(TESTS.keySet());
    }
}
