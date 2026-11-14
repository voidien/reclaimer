package com.voidreclaimer.api.body;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.voidreclaimer.api.VoidReclaimerRegistries;
import com.voidreclaimer.registry.ModCodecs;
import io.netty.buffer.ByteBuf;
import java.util.Map;
import java.util.Optional;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;

/**
 * A body module (the {@code void_reclaimer:module} data component, a default component on module items). Modules go
 * into the mounts sections offer. A kind has the spec it expects; a utility module does what the specs it carries say.
 *
 * @param kind    which mounts it goes in
 * @param tier    the body's core must be at least this tier (a core's own tier is what it allows)
 * @param mass    adds to body mass
 * @param minSize smallest size class that can carry it, if any
 * @param utility what a utility module does, each spec on its own key beside the others in the data, as before the split
 * <p>A codec's group holds sixteen fields at most. The utility specs have a group of their own ({@link Utility}), so the next
 * one goes there, and the data's shape stays flat: {@code "mag_boots": {...}} sits beside {@code "kind"}.
 */
public record ModuleStats(ModuleKind kind, int tier, float mass, Optional<ResourceKey<SizeClass>> minSize,
                          Optional<Core> core, Optional<Thruster> thruster, Optional<Storage> storage,
                          Optional<Collector> collector, Optional<Plating> plating, Utility utility) {
    public static final Codec<ModuleStats> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            ModuleKind.CODEC.fieldOf("kind").forGetter(ModuleStats::kind),
            Codec.INT.optionalFieldOf("tier", 1).forGetter(ModuleStats::tier),
            Codec.FLOAT.optionalFieldOf("mass", 0f).forGetter(ModuleStats::mass),
            ModCodecs.key(VoidReclaimerRegistries.SIZE_CLASS).optionalFieldOf("min_size").forGetter(ModuleStats::minSize),
            Core.CODEC.optionalFieldOf("core").forGetter(ModuleStats::core),
            Thruster.CODEC.optionalFieldOf("thruster").forGetter(ModuleStats::thruster),
            Storage.CODEC.optionalFieldOf("storage").forGetter(ModuleStats::storage),
            Collector.CODEC.optionalFieldOf("collector").forGetter(ModuleStats::collector),
            Plating.CODEC.optionalFieldOf("plating").forGetter(ModuleStats::plating),
            Utility.CODEC.forGetter(ModuleStats::utility)
    ).apply(instance, ModuleStats::new));

    /**
     * What a utility module does: the specs it carries, none, one or several. Its codec is a map codec, so each spec is a key of the
     * module itself and no data changes. It has room for nine more.
     */
    public record Utility(Optional<Afterburner> afterburner, Optional<Lander> lander, Optional<Deflector> deflector, Optional<AirFilter> airFilter,
                          Optional<IonShield> ionShield, Optional<Stabiliser> stabiliser, Optional<MagBoots> magBoots) {
        public static final Utility NONE = new Utility(Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty());
        public static final com.mojang.serialization.MapCodec<Utility> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                Afterburner.CODEC.optionalFieldOf("afterburner").forGetter(Utility::afterburner),
                Lander.CODEC.optionalFieldOf("lander").forGetter(Utility::lander),
                Deflector.CODEC.optionalFieldOf("deflector").forGetter(Utility::deflector),
                AirFilter.CODEC.optionalFieldOf("air_filter").forGetter(Utility::airFilter),
                IonShield.CODEC.optionalFieldOf("ion_shield").forGetter(Utility::ionShield),
                Stabiliser.CODEC.optionalFieldOf("stabiliser").forGetter(Utility::stabiliser),
                MagBoots.CODEC.optionalFieldOf("mag_boots").forGetter(Utility::magBoots)
        ).apply(instance, Utility::new));

        public static Utility of(Afterburner spec) {
            return new Utility(Optional.of(spec), NONE.lander, NONE.deflector, NONE.airFilter, NONE.ionShield, NONE.stabiliser, NONE.magBoots);
        }

        public static Utility of(Lander spec) {
            return new Utility(NONE.afterburner, Optional.of(spec), NONE.deflector, NONE.airFilter, NONE.ionShield, NONE.stabiliser, NONE.magBoots);
        }

        public static Utility of(Deflector spec) {
            return new Utility(NONE.afterburner, NONE.lander, Optional.of(spec), NONE.airFilter, NONE.ionShield, NONE.stabiliser, NONE.magBoots);
        }

        public static Utility of(AirFilter spec) {
            return new Utility(NONE.afterburner, NONE.lander, NONE.deflector, Optional.of(spec), NONE.ionShield, NONE.stabiliser, NONE.magBoots);
        }

        public static Utility of(IonShield spec) {
            return new Utility(NONE.afterburner, NONE.lander, NONE.deflector, NONE.airFilter, Optional.of(spec), NONE.stabiliser, NONE.magBoots);
        }

        public static Utility of(Stabiliser spec) {
            return new Utility(NONE.afterburner, NONE.lander, NONE.deflector, NONE.airFilter, NONE.ionShield, Optional.of(spec), NONE.magBoots);
        }

        public static Utility of(MagBoots spec) {
            return new Utility(NONE.afterburner, NONE.lander, NONE.deflector, NONE.airFilter, NONE.ionShield, NONE.stabiliser, Optional.of(spec));
        }
    }

    public Optional<Afterburner> afterburner() {
        return utility.afterburner();
    }

    public Optional<Lander> lander() {
        return utility.lander();
    }

    public Optional<Deflector> deflector() {
        return utility.deflector();
    }

    public Optional<AirFilter> airFilter() {
        return utility.airFilter();
    }

    public Optional<IonShield> ionShield() {
        return utility.ionShield();
    }

    public Optional<Stabiliser> stabiliser() {
        return utility.stabiliser();
    }

    public Optional<MagBoots> magBoots() {
        return utility.magBoots();
    }

    public static final StreamCodec<ByteBuf, ModuleStats> STREAM_CODEC = ByteBufCodecs.fromCodec(CODEC);

    public static ModuleStats simple(ModuleKind kind, int tier, float mass) {
        return new ModuleStats(kind, tier, mass, Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty(), Utility.NONE);
    }

    public static ModuleStats core(int tier, float mass, Core core) {
        return new ModuleStats(ModuleKind.CORE, tier, mass, Optional.empty(), Optional.of(core), Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty(), Utility.NONE);
    }

    public static ModuleStats thruster(int tier, float mass, Optional<ResourceKey<SizeClass>> minSize, Thruster thruster) {
        return new ModuleStats(ModuleKind.THRUSTER, tier, mass, minSize, Optional.empty(), Optional.of(thruster), Optional.empty(), Optional.empty(), Optional.empty(), Utility.NONE);
    }

    public static ModuleStats storage(int tier, float mass, Storage storage) {
        return new ModuleStats(ModuleKind.STORAGE, tier, mass, Optional.empty(), Optional.empty(), Optional.empty(), Optional.of(storage), Optional.empty(), Optional.empty(), Utility.NONE);
    }

    /** A utility module that adds dust or inventory storage, like a storage pod but in a utility mount. */
    public static ModuleStats utility(int tier, float mass, Storage storage) {
        return new ModuleStats(ModuleKind.UTILITY, tier, mass, Optional.empty(), Optional.empty(), Optional.empty(), Optional.of(storage), Optional.empty(), Optional.empty(), Utility.NONE);
    }

    /** A utility module that armours the body. */
    public static ModuleStats utility(int tier, float mass, Plating plating) {
        return new ModuleStats(ModuleKind.UTILITY, tier, mass, Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty(), Optional.of(plating), Utility.NONE);
    }

    /** This module with its numbers multiplied, for an artifact. */
    public ModuleStats scaled(float massBy, float energyBy, float solarBy, float thrustBy, float topSpeedBy, float storageBy) {
        return new ModuleStats(kind, tier, mass * massBy, minSize,
                core.map(c -> new Core(c.energyCapacity() * energyBy, c.solarRate() * solarBy, c.dysonSolar())),
                thruster.map(t -> new Thruster(t.thrust() * thrustBy, t.brake(), t.topSpeed() * topSpeedBy, t.sideBrake(), t.sideThrust())),
                storage.map(s -> new Storage(Math.round(s.rows() * storageBy), s.dustCapacity() * storageBy)),
                collector, plating, utility);
    }

    /** This module, for a body of at least {@code size}. */
    public ModuleStats withMinSize(ResourceKey<SizeClass> size) {
        return new ModuleStats(kind, tier, mass, Optional.of(size), core, thruster, storage, collector, plating, utility);
    }

    /** A utility module that burns for a higher top speed while the sprint key is held. */
    public static ModuleStats utility(int tier, float mass, Afterburner afterburner) {
        return new ModuleStats(ModuleKind.UTILITY, tier, mass, Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty(), Utility.of(afterburner));
    }

    /** A utility module that brings a body down: always on, and it needs no power. */
    public static ModuleStats utility(int tier, float mass, Lander lander) {
        return new ModuleStats(ModuleKind.UTILITY, tier, mass, Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty(), Utility.of(lander));
    }

    /** A utility module that stops small rocks for energy. */
    public static ModuleStats utility(int tier, float mass, Optional<ResourceKey<SizeClass>> minSize, Deflector deflector) {
        return new ModuleStats(ModuleKind.UTILITY, tier, mass, minSize, Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty(), Utility.of(deflector));
    }

    /** A utility module that keeps bad air out while it has filters to burn. */
    public static ModuleStats utility(int tier, float mass, AirFilter airFilter) {
        return new ModuleStats(ModuleKind.UTILITY, tier, mass, Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty(), Utility.of(airFilter));
    }

    /** A utility module that keeps an ion storm off the link to its body. */
    public static ModuleStats utility(int tier, float mass, IonShield ionShield) {
        return new ModuleStats(ModuleKind.UTILITY, tier, mass, Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty(), Utility.of(ionShield));
    }

    /** A utility module that helps a big body turn. */
    public static ModuleStats utility(int tier, float mass, Optional<ResourceKey<SizeClass>> minSize, Stabiliser stabiliser) {
        return new ModuleStats(ModuleKind.UTILITY, tier, mass, minSize, Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty(), Utility.of(stabiliser));
    }

    /** A utility module that holds a body with its thrusters switched off to magnetic blocks. */
    public static ModuleStats utility(int tier, float mass, MagBoots magBoots) {
        return new ModuleStats(ModuleKind.UTILITY, tier, mass, Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty(), Utility.of(magBoots));
    }

    public static ModuleStats collector(int tier, float mass, Collector collector) {
        return new ModuleStats(ModuleKind.TOOL, tier, mass, Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty(), Optional.of(collector), Optional.empty(), Utility.NONE);
    }

    /**
     * @param energyCapacity energy capacity
     * @param solarRate      sunlight charge multiplier
     * @param dysonSolar     what each tier of the Dyson Sphere adds to that multiplier, as a share of it
     */
    public record Core(float energyCapacity, float solarRate, float dysonSolar) {
        public static final Codec<Core> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.FLOAT.fieldOf("energy_capacity").forGetter(Core::energyCapacity),
                Codec.FLOAT.optionalFieldOf("solar_rate", 1f).forGetter(Core::solarRate),
                Codec.FLOAT.optionalFieldOf("dyson_solar", 0f).forGetter(Core::dysonSolar)
        ).apply(instance, Core::new));

        public Core(float energyCapacity, float solarRate) {
            this(energyCapacity, solarRate, 0f);
        }
    }

    /**
     * @param thrust   force (blocks/tick² per unit mass); thrusters add up
     * @param brake    inertial dampener force; adds up
     * @param topSpeed top speed in blocks per second; the best thruster sets it
     * @param sideBrake  extra dampener force on drift off the nose while thrust is held; adds up
     * @param sideThrust extra force on the side and vertical keys; adds up
     */
    public record Thruster(float thrust, float brake, float topSpeed, float sideBrake, float sideThrust) {
        public static final Codec<Thruster> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.FLOAT.fieldOf("thrust").forGetter(Thruster::thrust),
                Codec.FLOAT.optionalFieldOf("brake", 0f).forGetter(Thruster::brake),
                Codec.FLOAT.fieldOf("top_speed").forGetter(Thruster::topSpeed),
                Codec.FLOAT.optionalFieldOf("side_brake", 0f).forGetter(Thruster::sideBrake),
                Codec.FLOAT.optionalFieldOf("side_thrust", 0f).forGetter(Thruster::sideThrust)
        ).apply(instance, Thruster::new));

        public Thruster(float thrust, float brake, float topSpeed) {
            this(thrust, brake, topSpeed, 0f, 0f);
        }
    }

    /**
     * @param rows         extra main-inventory rows
     * @param dustCapacity extra storage per dust kind
     */
    public record Storage(int rows, float dustCapacity) {
        public static final Codec<Storage> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.INT.optionalFieldOf("rows", 0).forGetter(Storage::rows),
                Codec.FLOAT.optionalFieldOf("dust_capacity", 0f).forGetter(Storage::dustCapacity)
        ).apply(instance, Storage::new));
    }

    /**
     * A raw-item collector: while the module is installed and the body is powered, dust gathered in a cloud also
     * produces raw items of the cloud's kind.
     *
     * @param yield           items produced per unit of dust gathered (the Replicator makes 0.5 per dust)
     * @param energyPerSecond energy used per second spent inside a cloud
     * @param outputs         item produced for each dust kind id; a kind with no entry produces nothing
     */
    public record Collector(float yield, float energyPerSecond, Map<ResourceLocation, ResourceLocation> outputs) {
        public static final Codec<Collector> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.FLOAT.optionalFieldOf("yield", 1f).forGetter(Collector::yield),
                Codec.FLOAT.optionalFieldOf("energy_per_second", 1f).forGetter(Collector::energyPerSecond),
                Codec.unboundedMap(ModCodecs.ID, ModCodecs.ID).fieldOf("outputs").forGetter(Collector::outputs)
        ).apply(instance, Collector::new));

        public Collector {
            outputs = Map.copyOf(outputs);
        }
    }

    /**
     * @param health adds to the body's health, like a section's, and fades with its own wear times the wear of the section holding
     *               it
     */
    public record Plating(float health) {
        public static final Codec<Plating> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.FLOAT.fieldOf("health").forGetter(Plating::health)
        ).apply(instance, Plating::new));
    }

    /**
     * @param speedFactor     top speed is multiplied by this during a burn
     * @param burnSeconds     the longest a burn lasts
     * @param cooldownSeconds how long a full burn takes to cool down; a shorter burn cools in its share of this
     * @param energyPerSecond energy used per second of burn
     */
    public record Afterburner(float speedFactor, float burnSeconds, float cooldownSeconds, float energyPerSecond) {
        public static final Codec<Afterburner> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.FLOAT.fieldOf("speed_factor").forGetter(Afterburner::speedFactor),
                Codec.FLOAT.fieldOf("burn_seconds").forGetter(Afterburner::burnSeconds),
                Codec.FLOAT.fieldOf("cooldown_seconds").forGetter(Afterburner::cooldownSeconds),
                Codec.FLOAT.optionalFieldOf("energy_per_second", 0f).forGetter(Afterburner::energyPerSecond)
        ).apply(instance, Afterburner::new));
    }

    /**
     * Takes a body's falls: vanilla's fall damage stops, and near the ground its fall is held down to a speed that is no crash.
     *
     * @param brakeHeight    how far above the ground the brake starts, in blocks
     * @param touchdownSpeed how fast the body meets the ground, in blocks per second
     */
    public record Lander(float brakeHeight, float touchdownSpeed) {
        public static final Codec<Lander> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.FLOAT.fieldOf("brake_height").forGetter(Lander::brakeHeight),
                Codec.FLOAT.fieldOf("touchdown_speed").forGetter(Lander::touchdownSpeed)
        ).apply(instance, Lander::new));
    }

    /**
     * Stops debris rocks before they reach the body, and drops when there is no energy to pay for the next one.
     *
     * @param energyPerRock energy each rock costs
     */
    public record Deflector(float energyPerRock) {
        public static final Codec<Deflector> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.FLOAT.fieldOf("energy_per_rock").forGetter(Deflector::energyPerRock)
        ).apply(instance, Deflector::new));
    }

    /**
     * Keeps kinds of weather off a body entirely, burning an item tagged {@code #void_reclaimer:air_filters} from its inventory for
     * every so long it is exposed.
     *
     * @param weather        the kinds of weather it stops
     * @param secondsPerItem how long one item lasts in the open
     */
    public record AirFilter(java.util.List<ResourceLocation> weather, int secondsPerItem) {
        public static final Codec<AirFilter> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                ModCodecs.ID.listOf().fieldOf("weather").forGetter(AirFilter::weather),
                Codec.INT.fieldOf("seconds_per_item").forGetter(AirFilter::secondsPerItem)
        ).apply(instance, AirFilter::new));
    }

    /**
     * Keeps an ion storm off a link to the body it is on: the storm thins the signal less, or not at all.
     *
     * @param share how much of a storm's signal loss it stops, 0 to 1
     */
    public record IonShield(float share) {
        public static final Codec<IonShield> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.floatRange(0f, 1f).fieldOf("share").forGetter(IonShield::share)
        ).apply(instance, IonShield::new));
    }

    /**
     * Helps a body turn, as a section's own turn rate does.
     *
     * @param turnRate  adds to the body's turn rate, and fades with its own wear times the wear of the section holding it
     * @param rollSpeed degrees a second it adds to the roll of a body that turns freely (a Drone, a Mech), fading the same way; a big
     *                  body rolls as it turns, so there only the turn rate counts
     */
    public record Stabiliser(float turnRate, float rollSpeed) {
        public static final Codec<Stabiliser> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.FLOAT.fieldOf("turn_rate").forGetter(Stabiliser::turnRate),
                Codec.FLOAT.optionalFieldOf("roll_speed", 0f).forGetter(Stabiliser::rollSpeed)
        ).apply(instance, Stabiliser::new));

        public Stabiliser(float turnRate) {
            this(turnRate, 0f);
        }
    }

    /**
     * Mag Boots for a body without legs: it gets the thruster switch a body with legs has, and with its thrusters off it is held to a
     * block tagged {@code #void_reclaimer:magnetic} under it where no field holds it.
     *
     * @param energyFactor multiplies the energy holding boots use ({@code gravity.bootsEnergyCost}); a body with legs pays the plain cost
     */
    public record MagBoots(float energyFactor) {
        public static final Codec<MagBoots> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.floatRange(0f, 1000f).optionalFieldOf("energy_factor", 1f).forGetter(MagBoots::energyFactor)
        ).apply(instance, MagBoots::new));
    }
}
