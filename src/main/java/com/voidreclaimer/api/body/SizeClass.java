package com.voidreclaimer.api.body;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Optional;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.resources.ResourceLocation;

/**
 * A body size class (Drone, Mech, Ship). Entries live in the synced datapack registry {@code void_reclaimer:size_class};
 * the name defaults to {@code body.<ns>.size.<path>}.
 *
 * @param scale value of the vanilla {@code generic.scale} attribute for bodies of this class
 * @param rank  ordering for "at least this size" checks (modules with a minimum size); built-ins 0 (the Drone), 1 (the Diver), 2 (the Mech) and 3 (the Colossus)
 * @param speedFactor multiplies the top speed of the body's best thruster, so a big body covers ground to match its size
 * @param maxSpeed    the most any body of this class can reach, in blocks a second, however good its thrusters
 * @param parksAboard a body of this class with hit boxes of its own, its thrusters switched off in a plane gravity field it fits whole
 *                    in, is parked there: held flat on the deck, riding with it (held bodies, step 6.1b). Bodies of one box need no such
 *                    leave: they are held as anything is
 * @param stepHeight  how high a body of this class steps up as it walks, in blocks (the vanilla {@code generic.step_height}); empty keeps
 *                    the body's own (0.6, as a player's), since {@code generic.scale} does not scale a step
 * @param walkPace    times the body's walking speed (the vanilla {@code generic.movement_speed}), on the ground and on a deck: a body
 *                    many blocks tall would otherwise walk at a player's pace, which {@code generic.scale} does not change either. A rig's
 *                    {@code walk} and {@code run} are made for one speed, so a change here needs them made again
 * @param tractorMostMass the heaviest vessel a Tractor Beam on a body of this class drags; empty takes the nearest smaller class's that
 *                    sets one, then the config {@code tractorMostMass} ({@code ship/TractorBeam.mostMass})
 * @param turnsWithWeight whether a body of this class swings round slowly, the slower the heavier it is, rather than facing where its
 *                    pilot looks at once; empty goes by the rank, true from {@value #WEIGHTY_RANK} up ({@link #heavy()})
 */
public record SizeClass(double scale, int rank, Optional<Component> name, double speedFactor, double maxSpeed, double storageFactor, boolean staysInOrbit,
        boolean parksAboard, Optional<Double> stepHeight, double walkPace, Optional<Double> tractorMostMass, Optional<Boolean> turnsWithWeight) {
    public static final double DEFAULT_MAX_SPEED = 40.0;
    /** The rank a class turns with its weight from when it does not say ({@code turns_with_weight}). */
    public static final int WEIGHTY_RANK = 2;

    public static final Codec<SizeClass> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.doubleRange(0.0625, 16.0).fieldOf("scale").forGetter(SizeClass::scale),
            Codec.INT.fieldOf("rank").forGetter(SizeClass::rank),
            ComponentSerialization.CODEC.optionalFieldOf("name").forGetter(SizeClass::name),
            Codec.doubleRange(0.01, 100.0).optionalFieldOf("speed_factor", 1.0).forGetter(SizeClass::speedFactor),
            Codec.doubleRange(0.01, 150.0).optionalFieldOf("max_speed", DEFAULT_MAX_SPEED).forGetter(SizeClass::maxSpeed),
            Codec.doubleRange(0.01, 100.0).optionalFieldOf("storage_factor", 1.0).forGetter(SizeClass::storageFactor),
            Codec.BOOL.optionalFieldOf("stays_in_orbit", false).forGetter(SizeClass::staysInOrbit),
            Codec.BOOL.optionalFieldOf("parks_aboard", false).forGetter(SizeClass::parksAboard),
            Codec.doubleRange(0.0, 10.0).optionalFieldOf("step_height").forGetter(SizeClass::stepHeight),
            Codec.doubleRange(0.1, 10.0).optionalFieldOf("walk_pace", 1.0).forGetter(SizeClass::walkPace),
            Codec.doubleRange(0.0, 100_000_000.0).optionalFieldOf("tractor_most_mass").forGetter(SizeClass::tractorMostMass),
            Codec.BOOL.optionalFieldOf("turns_with_weight").forGetter(SizeClass::turnsWithWeight)
    ).apply(instance, SizeClass::new));

    public SizeClass(double scale, int rank, Optional<Component> name, double speedFactor, double maxSpeed, double storageFactor, boolean staysInOrbit,
            boolean parksAboard) {
        this(scale, rank, name, speedFactor, maxSpeed, storageFactor, staysInOrbit, parksAboard, Optional.empty(), 1.0, Optional.empty());
    }

    public SizeClass(double scale, int rank, Optional<Component> name, double speedFactor, double maxSpeed, double storageFactor, boolean staysInOrbit,
            boolean parksAboard, Optional<Double> stepHeight, double walkPace, Optional<Double> tractorMostMass) {
        this(scale, rank, name, speedFactor, maxSpeed, storageFactor, staysInOrbit, parksAboard, stepHeight, walkPace, tractorMostMass, Optional.empty());
    }

    public SizeClass(double scale, int rank) {
        this(scale, rank, 1.0);
    }

    public SizeClass(double scale, int rank, double speedFactor) {
        this(scale, rank, Optional.empty(), speedFactor, DEFAULT_MAX_SPEED, 1.0, false, false);
    }

    public SizeClass(double scale, int rank, double speedFactor, double storageFactor) {
        this(scale, rank, Optional.empty(), speedFactor, DEFAULT_MAX_SPEED, storageFactor, false, false);
    }

    public SizeClass(double scale, int rank, Optional<Component> name, double speedFactor, double maxSpeed) {
        this(scale, rank, name, speedFactor, maxSpeed, 1.0, false, false);
    }

    /** The same size, too big for a portal: a body of this size stays in orbit, and goes down only as a smaller one. */
    public SizeClass inOrbit() {
        return new SizeClass(scale, rank, name, speedFactor, maxSpeed, storageFactor, true, parksAboard, stepHeight, walkPace, tractorMostMass, turnsWithWeight);
    }

    /** The same size, parked aboard a ship when its thrusters are switched off in a field it fits in ({@code parksAboard}). */
    public SizeClass parking() {
        return new SizeClass(scale, rank, name, speedFactor, maxSpeed, storageFactor, staysInOrbit, true, stepHeight, walkPace, tractorMostMass, turnsWithWeight);
    }

    /** The same size, walking with a step of {@code step} blocks at {@code pace} times the walking speed. */
    public SizeClass walking(double step, double pace) {
        return new SizeClass(scale, rank, name, speedFactor, maxSpeed, storageFactor, staysInOrbit, parksAboard, Optional.of(step), pace, tractorMostMass, turnsWithWeight);
    }

    /** The same size, walking with the body's own step at {@code pace} times the walking speed. */
    public SizeClass pacing(double pace) {
        return new SizeClass(scale, rank, name, speedFactor, maxSpeed, storageFactor, staysInOrbit, parksAboard, stepHeight, pace, tractorMostMass, turnsWithWeight);
    }

    /** The same size, whose Tractor Beam drags vessels up to {@code mass}. */
    public SizeClass tractorPulling(double mass) {
        return new SizeClass(scale, rank, name, speedFactor, maxSpeed, storageFactor, staysInOrbit, parksAboard, stepHeight, walkPace, Optional.of(mass), turnsWithWeight);
    }

    /** The same size, turning with its weight or facing where its pilot looks at once, whatever its rank. */
    public SizeClass turningWithWeight(boolean heavy) {
        return new SizeClass(scale, rank, name, speedFactor, maxSpeed, storageFactor, staysInOrbit, parksAboard, stepHeight, walkPace, tractorMostMass,
                Optional.of(heavy));
    }

    /** Whether a body of this size turns with its weight: what the class says, else by its rank. */
    public boolean heavy() {
        return turnsWithWeight.orElse(rank >= WEIGHTY_RANK);
    }

    public Component displayName(ResourceLocation id) {
        return name.orElseGet(() -> Component.translatable("body." + id.getNamespace() + ".size." + id.getPath()));
    }
}
