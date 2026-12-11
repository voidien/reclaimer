package com.voidreclaimer.compat.cc;

import com.voidreclaimer.api.body.FlightStats;
import com.voidreclaimer.blackhole.BlackHoles;
import com.voidreclaimer.blackhole.OrbitalComputer;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.body.BodyData;
import com.voidreclaimer.dust.DustData;
import com.voidreclaimer.dust.DustField;
import com.voidreclaimer.dust.DustKinds;
import com.voidreclaimer.energy.Energy;
import com.voidreclaimer.flight.FlightTracker;
import com.voidreclaimer.flight.Handling;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.ship.Ships;
import com.voidreclaimer.space.OrbitPlot;
import dan200.computercraft.api.lua.LuaException;
import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.lua.MethodResult;
import dan200.computercraft.api.peripheral.IPeripheral;
import dan200.computercraft.api.pocket.AbstractPocketUpgrade;
import dan200.computercraft.api.pocket.IPocketAccess;
import dan200.computercraft.api.upgrades.UpgradeType;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * The cortex (CC track, item 9) as a pocket computer upgrade: a pocket computer that carries the Cortex gets a peripheral on its back whose
 * functions read the body that holds the computer, the AI's own: its energy, its dust, where it is, the dust cloud around it and what it is
 * made of (its size and mass, and what is fitted to it). Readings only: nothing here reaches flight input or changes the body (the item's own rule). The upgrade is the Cortex item, listed
 * in the datapack entry {@code computercraft/pocket_upgrade/cortex.json}; its type is registered with CC's own registry of pocket upgrade
 * types ({@link CCCompat#registerUpgradeTypes}). The holder is whoever carries the computer, a body only when that is a player: the same
 * computer on a lectern, dropped, or in a block, reads the error {@code "The cortex is not held by a body"}.
 */
public final class CortexPocketUpgrade extends AbstractPocketUpgrade {
    public static final UpgradeType<CortexPocketUpgrade> TYPE = UpgradeType.simpleWithCustomItem(CortexPocketUpgrade::new);

    CortexPocketUpgrade(ItemStack stack) {
        super("upgrade.void_reclaimer.cortex.adjective", stack);
    }

    @Override
    public UpgradeType<CortexPocketUpgrade> getType() {
        return TYPE;
    }

    @Nullable
    @Override
    public IPeripheral createPeripheral(IPocketAccess access) {
        return new Peripheral(access);
    }

    /** The peripheral a pocket computer with the upgrade has on its back. */
    public static final class Peripheral implements IPeripheral {
        private final IPocketAccess access;

        Peripheral(IPocketAccess access) {
            this.access = access;
        }

        @Override
        public String getType() {
            return "void_reclaimer:cortex";
        }

        @Override
        public boolean equals(@Nullable IPeripheral other) {
            return other instanceof Peripheral peripheral && peripheral.access == access;
        }

        /** The body that holds the computer, or the error that none does. */
        private ServerPlayer body() throws LuaException {
            Entity holder = access.getEntity();
            if (holder instanceof ServerPlayer player) {
                return player;
            }
            throw new LuaException("The cortex is not held by a body");
        }

        /** Whether a body holds the computer now: the other functions give the error {@code "The cortex is not held by a body"} when none does. */
        @LuaFunction(mainThread = true)
        public final boolean isHeld() {
            return access.getEntity() instanceof ServerPlayer;
        }

        /** The body's energy: {@code energy}, {@code capacity}, {@code fraction} (0 to 1) and {@code lowPower}. */
        @LuaFunction(mainThread = true)
        public final Map<String, Object> getEnergy() throws LuaException {
            return CortexReadings.energy(body().getData(ModAttachments.ENERGY));
        }

        /**
         * The dust the body holds: {@code kinds} (each kind's id to how much, 0 for one it holds none of), {@code total} and {@code capacity}
         * (the most one kind can hold).
         */
        @LuaFunction(mainThread = true)
        public final Map<String, Object> getDust() throws LuaException {
            ServerPlayer player = body();
            DustData held = player.getData(ModAttachments.DUST);
            Set<ResourceLocation> kinds = new LinkedHashSet<>();
            DustKinds.all(player.registryAccess()).forEach(entry -> kinds.add(entry.id()));
            kinds.addAll(held.amounts().keySet());
            List<ResourceLocation> order = DustKinds.ordered(player.registryAccess(), kinds);
            return CortexReadings.dust(held, order, DustData.capacity(player));
        }

        /**
         * Where the body is in the world, {@code x}, {@code y}, {@code z}: on a vessel the vessel's place in the world. Nothing (nil) in a
         * vessel's plot with no vessel loaded there.
         */
        @LuaFunction(mainThread = true)
        public final Map<String, Object> getPosition() throws LuaException {
            Vec3 at = worldPosition(body());
            return at == null ? null : CortexReadings.position(at);
        }

        /**
         * The dust cloud around the body, as the Sky Sensor tells it: {@code inside}, and when it is, {@code kind} and {@code density}
         * (0 to 1). Outside deep space, or in a vessel's plot with no vessel, the body is outside every cloud.
         */
        @LuaFunction(mainThread = true)
        public final Map<String, Object> getCloud() throws LuaException {
            ServerPlayer player = body();
            Vec3 at = worldPosition(player);
            DustField field = at == null ? null : DustField.of(player.level());
            return SkyReadings.cloud(field == null ? DustField.Sample.NONE : field.sample(at));
        }

        /**
         * What the body is made of: {@code size}, {@code scale}, {@code mass} and {@code massBudget} with {@code overloaded},
         * {@code coreTier}, {@code maxHealth}, {@code energyCapacity}, {@code dustCapacity}, {@code slots}, and its flight,
         * {@code maxSpeed} (blocks a second) and {@code acceleration} (blocks a second, each second); and {@code docked}, the size class of
         * the body docked in it as its core, only while one is (the modular body).
         */
        @LuaFunction(mainThread = true)
        public final Map<String, Object> getBody() throws LuaException {
            ServerPlayer player = body();
            BodyData docked = Bodies.data(player).docked();
            return CortexReadings.body(Bodies.stats(player),
                    docked == null ? null : Bodies.preview(docked, player.registryAccess()).stats().size().location());
        }

        /**
         * The dimension's weather, as the Sky Sensor tells it: {@code state} ({@code "calm"}, {@code "warning"} or {@code "active"}), and
         * when there is some, its {@code id}, {@code strength} (0 to 1) and {@code secondsLeft} (to its start while it warns, to its end
         * once it is here). The same table a Sky Sensor's {@code getWeather()} gives, for the dimension the body is in.
         */
        @LuaFunction(mainThread = true)
        public final Map<String, Object> getWeather() throws LuaException {
            return SkyReadings.weather(SkyReadings.weatherOf(body().level()));
        }

        /**
         * What is fitted to the body, by item id: {@code coreSocket}, {@code sections} (each socket's id to its section's item), {@code modules}
         * (a list of {@code {socket, kind, index, item}}, an empty mount left out) and {@code activeTool}. Which parts there are, not what they do.
         */
        @LuaFunction(mainThread = true)
        public final Map<String, Object> getParts() throws LuaException {
            BodyData data = body().getData(ModAttachments.BODY);
            Map<String, ResourceLocation> sections = new LinkedHashMap<>();
            data.sections().forEach((socket, stack) -> {
                if (!stack.isEmpty()) {
                    sections.put(socket, BuiltInRegistries.ITEM.getKey(stack.getItem()));
                }
            });
            Map<BodyData.Mount, ResourceLocation> modules = new LinkedHashMap<>();
            data.modules().forEach((mount, stack) -> {
                if (!stack.isEmpty()) {
                    modules.put(mount, BuiltInRegistries.ITEM.getKey(stack.getItem()));
                }
            });
            return CortexReadings.parts(data.coreSocket(), sections, modules, data.activeTool());
        }

        /**
         * The gravity on the body (IDEA-004, row {@code n1207a-gravity-readout}): {@code x}, {@code y}, {@code z} along the world's axes and
         * {@code value} its length, in shares of normal gravity, and {@code sources}, each {@code {kind, from, x, y, z, value}} with
         * {@code kind} one of {@code "field"}, {@code "asteroid"}, {@code "spin"}, {@code "black_hole"} and {@code "boots"}, {@code from}
         * the id of the vessel it comes from ({@code ""} for none). All 0 and no sources where nothing pulls.
         */
        @LuaFunction(mainThread = true)
        public final Map<String, Object> getGravity() throws LuaException {
            return CortexReadings.gravity(com.voidreclaimer.space.GravityAt.on(body()));
        }

        /**
         * The body's orbit round the black hole that pulls it, as its Orbital Computer reads it (the owner's answer n1211b-orb-cc): with
         * a module carrying the Orbital Computer fitted ({@code api.blackhole.OrbitalComputerUpgrade}), power for its systems, and the
         * body within the pull of a black hole it has found (the nearest such), the table {@link OrbitReadings#computer} gives. Else nil
         * and why: {@code "no_orbital_computer"}, {@code "low_power"}, {@code "nowhere"} (in a vessel's plot with no vessel loaded there)
         * or {@code "no_black_hole"}. The body's velocity is the server's, how far it went a tick over the last few ticks (a ship's
         * carrying included), and its place the middle of its box in the world in the middle of those ticks, where that speed belongs; its
         * thrust its handling's acceleration now.
         */
        @LuaFunction(mainThread = true)
        public final MethodResult getOrbit() throws LuaException {
            ServerPlayer player = body();
            if (!OrbitalComputer.fitted(player)) {
                return MethodResult.of(null, "no_orbital_computer");
            }
            if (!Energy.canPowerSystems(player)) {
                return MethodResult.of(null, "low_power");
            }
            ServerLevel level = player.serverLevel();
            // The speed is an average over the last few ticks, so it is paired with where the body was in the middle of them (its box's
            // middle, the feet's place then plus the box's offset now), not where it is now: on a curve the two differ by its turn.
            FlightTracker tracker = player.getData(ModAttachments.FLIGHT_TRACKER);
            Vec3 boxOffset = player.getBoundingBox().getCenter().subtract(player.position());
            Vec3 then = tracker.motionMiddle();
            Vec3 middle = (then == null ? player.position() : then).add(boxOffset);
            Vec3 at = Ships.inWorld(level, BlockPos.containing(middle), middle);
            if (at == null) {
                return MethodResult.of(null, "nowhere");
            }
            BlackHoles.Hole pulling = null;
            double nearest = Double.POSITIVE_INFINITY;
            for (BlackHoles.Hole hole : BlackHoles.foundHoles(level)) {
                double distance = hole.centre().distanceTo(at);
                if (distance <= hole.reach() && distance < nearest && hole.strength() > 0) {
                    pulling = hole;
                    nearest = distance;
                }
            }
            if (pulling == null) {
                return MethodResult.of(null, "no_black_hole");
            }
            Vec3 velocity = tracker.motion().scale(FlightStats.TICKS_PER_SECOND);
            double thrust = Handling.of(player).acceleration() * FlightStats.TICKS_PER_SECOND * FlightStats.TICKS_PER_SECOND;
            OrbitPlot.Readout readout = OrbitPlot.readout(new OrbitPlot.Hole(pulling.centre(), pulling.strength(), pulling.edge(), pulling.reach()),
                    at, velocity, thrust);
            return MethodResult.of(OrbitReadings.computer(pulling.kindId().toString(), pulling.centre(), pulling.edge(), pulling.reach(), nearest,
                    readout));
        }

        @Nullable
        private static Vec3 worldPosition(ServerPlayer player) {
            ServerLevel level = player.serverLevel();
            return Ships.inWorld(level, BlockPos.containing(player.position()), player.position());
        }
    }
}
