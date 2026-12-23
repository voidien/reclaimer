package com.voidreclaimer.client.render.body;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.registry.ModCodecs;
import java.io.Reader;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraft.util.ExtraCodecs;

/**
 * A body rig drawn as one whole model with its own bones and animations (an RD model promoted with
 * {@code --promote-as}), instead of the composed rig with sections plugged into sockets. Read from
 * {@code assets/<namespace>/body_rigs/<path>.json}, under the chassis's own id, so a datapack's or an addon's chassis has its own rig
 * ({@link BodyRigs}); a rig without a file is composed.
 *
 * @param model           the whole GeckoLib model
 * @param texture         its texture (no casing swatch or accent mask: the art is painted as is)
 * @param animations      its animation file
 * @param animationPrefix put before each name in {@code poses} to get the animation id
 * @param grounded        the model's origin is at its feet (else at its middle)
 * @param offsetY         pixels to move the model up (down when negative), in the model's own pixels, so {@code scale} counts for them too
 *                        (the probe's middle at the hitbox's)
 * @param yaw             degrees to turn the model so its front faces where the body looks (180 when the model's front is +Z)
 * @param pitches         the body also nose-dives and climbs with the look pitch (ships); else it only turns
 * @param lean            how far the model leans into its motion (a forward lean, a bank when strafing), so one flying animation
 *                        covers every direction; none by default
 * @param sockets         bones to hide, with their children, when the socket has no section ({@code socket id -> bones})
 * @param socketParts     bones to hide when the socket has no section, without their children (a neck that carries the head)
 * @param whenEmpty       bones shown only while the socket has no section, with their children ({@code socket id -> bones}): the hatch over an
 *                        empty pack socket
 * @param sectionPlaces   where a section with a model of its own ({@code geo/section}) is plugged in ({@code socket id -> bone and offset}), so a
 *                        socket can take any section of its type, an addon's too, without a bone for each in the rig. A section with no
 *                        place here is drawn by the bones of {@code sockets} alone
 * @param mounts          where modules sit: {@code rig mount name -> bone and offset}; the name is
 *                        {@code mount_<kind>_<n>} on the core socket and {@code <socket>__mount_<kind>_<n>} elsewhere
 *                        ({@link BodyLook#rigMountBone}). A mount with no entry is not drawn.
 *                        {@code <rig mount name>/<item id>} places that one module of the mount, in place of the mount's own entry: a body that
 *                        wears trim gives each trim its place this way, and one without is not drawn ({@link #place})
 * @param layers          extra animations played on top of the main one, each only moving the bones it keys: {@code layer name -> (pose key ->
 *                        animation)}, in name order (at most {@link #MAX_LAYERS}). A pose that has a layer entry is no longer played by the
 *                        main animation for {@code module_work}, so an arms-only swing can run while the body keeps flying
 * @param poses           animation per pose key ({@code idle}, {@code thrust}, {@code brake}, {@code back}, {@code strafe_left},
 *                        {@code strafe_right}, {@code walk}, {@code run}, {@code seated}, {@code idle_long}, {@code low_power}, {@code module_work});
 *                        a missing pose falls back
 *                        ({@link BodyLook#fallbacks})
 * @param scale           how big the model is drawn beside the body's own scale: everything on it goes along (its mounts and the modules on
 *                        them, its bounds, its exhaust); the body's hit box does not
 * @param looks           other rigs this chassis is drawn with from a tier of its own core on ({@link BodyRigs#look}); read only from the
 *                        chassis's own rig file, never from a look's
 * @param paint           the paint layer: a texture beside {@code texture}, of the same size and layout, transparent where nothing is painted
 *                        and neutral grey shades where paint shows. The Body tab's Colour is multiplied into it and laid over the texture
 *                        ({@link BodyTextures#coloured}); with none, the colour washes over the whole model
 * @param firstPerson     the arms the player sees in first person ({@link FirstPersonArm}); with none, the vanilla arm
 */
public record BodyRigSpec(ResourceLocation model, ResourceLocation texture, ResourceLocation animations, String animationPrefix,
                          boolean grounded, float offsetY, float yaw, boolean pitches, Lean lean, Map<String, List<String>> sockets,
                          Map<String, List<String>> socketParts, Map<String, List<String>> whenEmpty, Map<String, Mount> sectionPlaces,
                          Map<String, Mount> mounts, Map<String, String> poses,
                          Map<String, Map<String, String>> layers, float scale, List<Look> looks,
                          Optional<ResourceLocation> paint, Optional<FirstPerson> firstPerson) {
    public static final int MAX_LAYERS = 3;

    /** From a core of tier {@code minCoreTier} on, the body is drawn with {@code rig}. */
    public record Look(int minCoreTier, ResourceLocation rig) {
        public static final Codec<Look> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.INT.fieldOf("min_core_tier").forGetter(Look::minCoreTier),
                ModCodecs.ID.fieldOf("rig").forGetter(Look::rig)
        ).apply(instance, Look::new));
    }

    /**
     * A module position on a rig: the bone it follows, an offset from that bone's pivot in pixels (the same axes as the
     * pivots in the {@code .geo.json}), and a turn about the vertical axis in degrees. {@code part} names the one bone of the
     * module's model to draw, for a model with a shape for each body (the Brass Trim); none draws it whole. {@code look} is read of a section's
     * place: the ending of the model and texture to draw it with, for a pack that is clean on a clean body ({@code _mk2}).
     */
    public record Mount(String bone, List<Double> offset, float yaw, float scale, java.util.Optional<String> part, java.util.Optional<String> look) {
        public static final Codec<Mount> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.STRING.fieldOf("bone").forGetter(Mount::bone),
                Codec.DOUBLE.listOf().optionalFieldOf("offset", List.of(0.0, 0.0, 0.0)).forGetter(Mount::offset),
                Codec.FLOAT.optionalFieldOf("yaw", 0f).forGetter(Mount::yaw),
                Codec.FLOAT.optionalFieldOf("scale", 1f).forGetter(Mount::scale),
                Codec.STRING.optionalFieldOf("part").forGetter(Mount::part),
                Codec.STRING.optionalFieldOf("look").forGetter(Mount::look)
        ).apply(instance, Mount::new));

        public Mount {
            offset = offset.size() == 3 ? List.copyOf(offset) : List.of(0.0, 0.0, 0.0);
        }

        public float x() {
            return offset.get(0).floatValue();
        }

        public float y() {
            return offset.get(1).floatValue();
        }

        public float z() {
            return offset.get(2).floatValue();
        }
    }

    /**
     * Procedural lean toward the direction of motion: up to {@code pitch} degrees forward (backward when flying back) and
     * {@code roll} degrees banked toward a strafe, reached at {@code referenceSpeed} blocks per tick.
     */
    public record Lean(float pitch, float roll, float referenceSpeed) {
        public static final Lean NONE = new Lean(0f, 0f, 0.4f);
        public static final Codec<Lean> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.FLOAT.optionalFieldOf("pitch", 0f).forGetter(Lean::pitch),
                Codec.FLOAT.optionalFieldOf("roll", 0f).forGetter(Lean::roll),
                Codec.FLOAT.optionalFieldOf("reference_speed", 0.4f).forGetter(Lean::referenceSpeed)
        ).apply(instance, Lean::new));

        public Lean {
            referenceSpeed = Math.max(1.0E-3f, referenceSpeed);
        }

        public boolean isNone() {
            return pitch == 0f && roll == 0f;
        }
    }

    /**
     * What stands in the vanilla arm's place in first person: the bone of each arm, drawn with its children as the model has them at rest.
     *
     * @param scale how big, beside the vanilla arm's own pixels: at 12 pixels long it is as long as the vanilla arm
     */
    public record FirstPerson(String right, String left, float scale) {
        public static final Codec<FirstPerson> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.STRING.fieldOf("right").forGetter(FirstPerson::right),
                Codec.STRING.fieldOf("left").forGetter(FirstPerson::left),
                ExtraCodecs.POSITIVE_FLOAT.optionalFieldOf("scale", 1f).forGetter(FirstPerson::scale)
        ).apply(instance, FirstPerson::new));

        public String bone(boolean rightArm) {
            return rightArm ? right : left;
        }
    }

    /** The files a rig is drawn from. A group of its own, as the stand and the parts are: one group holds 16 fields at most. */
    private record Files(ResourceLocation model, ResourceLocation texture, ResourceLocation animations, String animationPrefix, List<Look> looks,
                         Optional<ResourceLocation> paint) {
        static final MapCodec<Files> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                ResourceLocation.CODEC.fieldOf("model").forGetter(Files::model),
                ResourceLocation.CODEC.fieldOf("texture").forGetter(Files::texture),
                ResourceLocation.CODEC.fieldOf("animations").forGetter(Files::animations),
                Codec.STRING.optionalFieldOf("animation_prefix", "").forGetter(Files::animationPrefix),
                Look.CODEC.listOf().optionalFieldOf("looks", List.of()).forGetter(Files::looks),
                ResourceLocation.CODEC.optionalFieldOf("paint").forGetter(Files::paint)
        ).apply(instance, Files::new));
    }

    /** How the model stands in the body. */
    private record Stand(boolean grounded, float offsetY, float yaw, boolean pitches, Lean lean, float scale) {
        static final MapCodec<Stand> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                Codec.BOOL.optionalFieldOf("grounded", false).forGetter(Stand::grounded),
                Codec.FLOAT.optionalFieldOf("offset_y", 0f).forGetter(Stand::offsetY),
                Codec.FLOAT.optionalFieldOf("yaw", 0f).forGetter(Stand::yaw),
                Codec.BOOL.optionalFieldOf("pitches", false).forGetter(Stand::pitches),
                Lean.CODEC.optionalFieldOf("lean", Lean.NONE).forGetter(Stand::lean),
                ExtraCodecs.POSITIVE_FLOAT.optionalFieldOf("scale", 1f).forGetter(Stand::scale)
        ).apply(instance, Stand::new));
    }

    /** What the model shows of the sections in its sockets. */
    private record Sections(Map<String, List<String>> sockets, Map<String, List<String>> socketParts, Map<String, List<String>> whenEmpty,
                            Map<String, Mount> places) {
        private static final Codec<Map<String, List<String>>> BONES = Codec.unboundedMap(Codec.STRING, Codec.STRING.listOf());
        static final MapCodec<Sections> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                BONES.optionalFieldOf("sockets", Map.of()).forGetter(Sections::sockets),
                BONES.optionalFieldOf("socket_parts", Map.of()).forGetter(Sections::socketParts),
                BONES.optionalFieldOf("when_empty", Map.of()).forGetter(Sections::whenEmpty),
                Codec.unboundedMap(Codec.STRING, Mount.CODEC).optionalFieldOf("section_places", Map.of()).forGetter(Sections::places)
        ).apply(instance, Sections::new));
    }

    public static final Codec<BodyRigSpec> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Files.CODEC.forGetter(spec -> new Files(spec.model, spec.texture, spec.animations, spec.animationPrefix, spec.looks, spec.paint)),
            Stand.CODEC.forGetter(spec -> new Stand(spec.grounded, spec.offsetY, spec.yaw, spec.pitches, spec.lean, spec.scale)),
            Sections.CODEC.forGetter(spec -> new Sections(spec.sockets, spec.socketParts, spec.whenEmpty, spec.sectionPlaces)),
            Codec.unboundedMap(Codec.STRING, Mount.CODEC).optionalFieldOf("mounts", Map.of()).forGetter(BodyRigSpec::mounts),
            Codec.unboundedMap(Codec.STRING, Codec.STRING).optionalFieldOf("poses", Map.of()).forGetter(BodyRigSpec::poses),
            Codec.unboundedMap(Codec.STRING, Codec.unboundedMap(Codec.STRING, Codec.STRING)).optionalFieldOf("layers", Map.of()).forGetter(BodyRigSpec::layers),
            FirstPerson.CODEC.optionalFieldOf("first_person").forGetter(BodyRigSpec::firstPerson)
    ).apply(instance, (files, stand, sections, mounts, poses, layers, firstPerson) -> new BodyRigSpec(files.model, files.texture, files.animations,
            files.animationPrefix, stand.grounded, stand.offsetY, stand.yaw, stand.pitches, stand.lean, sections.sockets, sections.socketParts,
            sections.whenEmpty, sections.places, mounts, poses, layers, stand.scale, files.looks, files.paint, firstPerson)));

    /** This rig without its paint layer. */
    private BodyRigSpec unpainted() {
        return new BodyRigSpec(model, texture, animations, animationPrefix, grounded, offsetY, yaw, pitches, lean, sockets, socketParts, whenEmpty,
                sectionPlaces, mounts, poses, layers, scale, looks, Optional.empty(), firstPerson);
    }

    /** How far above the feet the model's origin stands, in blocks, in a body whose box is {@code boxHeight} tall at the scale {@code bodyScale}. */
    public double originHeight(double boxHeight, double bodyScale) {
        return (grounded ? 0.0 : boxHeight / 2.0) + offsetY * scale / 16.0 * bodyScale;
    }

    /**
     * Where a module sits on the rig mount {@code mountName}: the place written for that item, else the mount's own; null when it is not drawn.
     * A cosmetic with no lights of its own (trim) is drawn only at a place written for it: a mount's own entry is the lamps'.
     */
    @Nullable
    public Mount place(String mountName, ResourceLocation item, boolean trim) {
        Mount own = mounts.get(mountName + "/" + item);
        return own != null || trim ? own : mounts.get(mountName);
    }

    /** The layers in name order, up to {@link #MAX_LAYERS}. */
    public List<Map<String, String>> layerList() {
        return layers.entrySet().stream().sorted(Map.Entry.comparingByKey()).limit(MAX_LAYERS).map(Map.Entry::getValue).toList();
    }

    /** The animation id layer {@code index} plays for a pose key, or null. */
    @Nullable
    public String layerAnimation(int index, String poseKey) {
        List<Map<String, String>> list = layerList();
        String name = index < list.size() ? list.get(index).get(poseKey) : null;
        return name == null ? null : animationPrefix + name;
    }

    /** Whether some layer plays an animation for this pose key (so the main animation leaves it alone). */
    public boolean hasLayerFor(String poseKey) {
        return layerList().stream().anyMatch(layer -> layer.containsKey(poseKey));
    }

    /** The animation id for a pose key, or null when the rig has none for it. */
    @Nullable
    public String animation(String poseKey) {
        String name = poses.get(poseKey);
        return name == null ? null : animationPrefix + name;
    }

    /** The loaded specs, by rig id: {@code mypack:tripod} for {@code assets/mypack/body_rigs/tripod.json}. */
    public static final class Loader implements ResourceManagerReloadListener {
        public static final Loader INSTANCE = new Loader();
        private static volatile Map<ResourceLocation, BodyRigSpec> specs = Map.of();

        private Loader() {}

        @Nullable
        public static BodyRigSpec get(ResourceLocation rig) {
            return specs.get(rig);
        }

        @Override
        public void onResourceManagerReload(ResourceManager resources) {
            Map<ResourceLocation, BodyRigSpec> loaded = new HashMap<>();
            resources.listResources("body_rigs", id -> id.getPath().endsWith(".json")).forEach((id, resource) -> {
                String path = id.getPath();
                ResourceLocation rig = id.withPath(path.substring("body_rigs/".length(), path.length() - ".json".length()));
                try (Reader reader = resource.openAsReader()) {
                    JsonElement json = JsonParser.parseReader(reader);
                    CODEC.parse(JsonOps.INSTANCE, json).resultOrPartial(error -> VoidReclaimer.LOGGER.warn("Bad body rig {}: {}", id, error))
                            .ifPresent(spec -> loaded.put(rig, spec));
                } catch (Exception e) {
                    VoidReclaimer.LOGGER.warn("Could not read body rig {}: {}", id, e.toString());
                }
            });
            loaded.forEach((rig, spec) -> spec.looks().stream().filter(look -> !loaded.containsKey(look.rig())).forEach(look ->
                    VoidReclaimer.LOGGER.warn("Body rig {}: its look from core tier {} names {}, which has no body_rigs file", rig, look.minCoreTier(), look.rig())));
            loaded.replaceAll((rig, spec) -> {
                if (spec.paint().isEmpty() || resources.getResource(spec.paint().get()).isPresent()) {
                    return spec;
                }
                VoidReclaimer.LOGGER.warn("Body rig {}: its paint layer {} is not there, so its colour washes over the whole model", rig, spec.paint().get());
                return spec.unpainted();
            });
            specs = Map.copyOf(loaded);
        }
    }
}
